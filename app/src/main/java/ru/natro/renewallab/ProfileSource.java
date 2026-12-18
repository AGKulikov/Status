package ru.natro.renewallab;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.HttpsURLConnection;

/** Fetches one untrusted candidate. Only Trial can approve its use for Natro Test. */
final class ProfileSource {
    private static final String TYPE="application/octet-stream";
    private static final int LIMIT_MS=60000;
    private final AtomicReference<HttpsURLConnection> active=new AtomicReference<>();
    private final long deadline;
    private volatile boolean cancelled;
    private volatile byte[] body;

    private ProfileSource(int millis) {
        deadline=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(millis);
    }

    static void validate(String host,String token) throws IOException {
        if(host==null || host.length()>253 || token==null || !token.matches("[a-f0-9]{32}"))
            throw new IOException();
        String[] labels=host.split("[.]",-1);
        if(labels.length<2 || !labels[labels.length-1].matches("[a-z]{2,63}"))
            throw new IOException();
        for(String label:labels)
            if(!label.matches("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")) throw new IOException();
    }

    static byte[] fetch(String host,String token) throws IOException {
        return fetch(host,token,LIMIT_MS);
    }

    // A socket timeout alone cannot bound DNS, a trickling header or a slow body.
    static byte[] fetch(String host,String token,int millis) throws IOException {
        validate(host,token);
        if(millis<1 || millis>LIMIT_MS || Thread.currentThread().isInterrupted()) throw new IOException();
        ProfileSource source=new ProfileSource(millis);
        FutureTask<Void> work=new FutureTask<>(() -> { source.download(host,token); return null; });
        try {
            daemon(work);
            work.get(source.deadline-System.nanoTime(),TimeUnit.NANOSECONDS);
            source.checkTime();
            return source.body;
        } catch(InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch(ExecutionException | TimeoutException | RuntimeException | IOException e) {
            // Network exceptions may contain the origin, headers or server text.
        }
        source.cancelled=true;
        work.cancel(true);
        source.erase();
        HttpsURLConnection connection=source.active.getAndSet(null);
        // Some implementations block in disconnect() while reading headers.
        if(connection!=null) daemon(() -> {
            try { connection.disconnect(); } catch(RuntimeException ignored) {}
        });
        throw new IOException();
    }

    private static void daemon(Runnable task) {
        Thread thread=new Thread(task,"Renewal profile source");
        thread.setDaemon(true);
        thread.start();
    }

    private void checkTime() throws IOException {
        if(cancelled || Thread.currentThread().isInterrupted() || System.nanoTime()-deadline>=0)
            throw new IOException();
    }

    private void erase() {
        byte[] value=body;
        if(value!=null) Arrays.fill(value,(byte)0);
    }

    private void download(String host,String token) throws IOException {
        URL url=new URL("https://"+host+"/v1/natro-test");
        HttpsURLConnection connection=(HttpsURLConnection)url.openConnection();
        active.set(connection);
        try {
            connection.setConnectTimeout(6000);
            connection.setReadTimeout(50000);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(0);
            connection.setRequestProperty("Authorization","Bearer "+token);
            connection.setRequestProperty("Accept",TYPE);
            connection.setRequestProperty("Accept-Encoding","identity");
            connection.setRequestProperty("Cache-Control","no-store");
            checkTime();
            connection.getOutputStream().close();
            checkTime();
            if(connection.getResponseCode()!=200 ||
                    !url.toExternalForm().equals(connection.getURL().toExternalForm()))
                throw new IOException();
            int length=length(connection.getHeaderFields());
            checkTime();
            try(InputStream input=new FilterInputStream(connection.getInputStream()) {
                private int remaining=length;
                @Override public int read(byte[] b,int off,int count) throws IOException {
                    checkTime();
                    int n=super.read(b,off,Math.min(count,remaining+1));
                    checkTime();
                    if(n>remaining) throw new IOException();
                    if(n>0) remaining-=n;
                    return n;
                }
            }) {
                body=Trial.load(input);
                if(body.length!=length) throw new IOException();
            }
        } finally {
            if(cancelled) erase();
            if(active.compareAndSet(connection,null)) connection.disconnect();
        }
    }

    private static int length(Map<String,List<String>> headers) throws IOException {
        String size=null, type=null;
        for(Map.Entry<String,List<String>> header:headers.entrySet()) {
            String name=header.getKey();
            if("Transfer-Encoding".equalsIgnoreCase(name) || "Content-Encoding".equalsIgnoreCase(name))
                throw new IOException();
            if("Content-Length".equalsIgnoreCase(name)) {
                if(size!=null || header.getValue().size()!=1) throw new IOException();
                size=header.getValue().get(0);
            } else if("Content-Type".equalsIgnoreCase(name)) {
                if(type!=null || header.getValue().size()!=1) throw new IOException();
                type=header.getValue().get(0);
            }
        }
        if(!TYPE.equalsIgnoreCase(type) || size==null || !size.matches("[1-9][0-9]{0,6}"))
            throw new IOException();
        int length=Integer.parseInt(size);
        if(length<2 || length>Trial.MAX) throw new IOException();
        return length;
    }
}
