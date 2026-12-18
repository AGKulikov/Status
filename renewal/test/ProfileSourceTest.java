package ru.natro.renewallab;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.security.cert.Certificate;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLHandshakeException;

/** Standalone JVM only. A fake handler replaces both HTTP schemes before any request. */
public final class ProfileSourceTest {
    private static final String HOST="renew-1.example.test";
    private static final String TOKEN="0123456789abcdef0123456789abcdef";
    private static final String TYPE="application/octet-stream";
    private static Fake fake;
    private static int checks;
    private static void check(boolean ok) {
        if(!ok) throw new AssertionError("ProfileSource check "+(checks+1));
        checks++;
    }
    private interface Action { void run() throws IOException; }
    private static void reject(Action action) {
        try { action.run(); throw new AssertionError("accepted bad source"); }
        catch(IOException error) {
            check(error.getMessage()==null && error.getCause()==null && error.getSuppressed().length==0);
        }
    }

    private static final class Fake extends HttpsURLConnection {
        final Map<String,List<String>> headers=new LinkedHashMap<>();
        final ByteArrayOutputStream output=new ByteArrayOutputStream();
        final CountDownLatch waiting=new CountDownLatch(1);
        final CountDownLatch disconnected=new CountDownLatch(1);
        int opens, posts, codes, streams;
        int status=200;
        boolean tlsError, runtimeError, stalledHeader;
        InputStream input=new ByteArrayInputStream(new byte[]{0x30,1});
        Fake() throws Exception {
            super(new URL("https://unused.invalid"));
            headers.put(null,Collections.singletonList("HTTP/1.1 200 OK"));
            header("Content-Type",TYPE);
            header("Content-Length","2");
        }
        void header(String key,String... values) { headers.put(key,Arrays.asList(values)); }
        void opened(URL target) { opens++; url=target; }
        int fixed() { return fixedContentLength; }
        @Override public OutputStream getOutputStream() throws IOException {
            posts++;
            if(tlsError) throw new SSLHandshakeException(HOST);
            return output;
        }
        @Override public int getResponseCode() {
            codes++;
            if(runtimeError) throw new IllegalStateException(TOKEN);
            if(stalledHeader) {
                // Model a blocked socket read that only disconnect() releases.
                waiting.countDown();
                while(disconnected.getCount()>0) {
                    try { if(!disconnected.await(4,TimeUnit.SECONDS)) return 500; }
                    catch(InterruptedException ignored) {}
                }
            }
            return status;
        }
        @Override public Map<String,List<String>> getHeaderFields() { return headers; }
        @Override public InputStream getInputStream() { streams++; return input; }
        @Override public void connect() {}
        @Override public void disconnect() { disconnected.countDown(); }
        @Override public boolean usingProxy() { return false; }
        @Override public String getCipherSuite() { return null; }
        @Override public Certificate[] getLocalCertificates() { return null; }
        @Override public Certificate[] getServerCertificates() { return null; }
    }

    private static void validate() throws Exception {
        fake=new Fake();
        String label=String.join("",Collections.nCopies(63,"a"));
        String max=label+"."+label+"."+label+"."+label.substring(2);
        ProfileSource.validate(max,TOKEN);
        ProfileSource.validate("a.1-a.example.test",TOKEN);
        for(String host:new String[]{null,"","localhost","1","host.","host.c",".test","a..test",
                "-a.test","a-.test","a_b.test","a.9","127.0.0.1","0177.1","0x7f.0x01","[::1]",
                "https://"+HOST,HOST+":443","x@"+HOST,HOST+"/","a?b.test","a#b.test","A.test",
                "a\\b.test","a%2eb.test","а.test","a\u3002test",HOST+"\n"," "+HOST,label+"a.test",max+"x"})
            reject(() -> ProfileSource.fetch(host,TOKEN));
        for(String key:new String[]{null,"",TOKEN.substring(1),TOKEN+"a",TOKEN.toUpperCase(),
                TOKEN.substring(1)+"g",TOKEN.substring(1)+" ",TOKEN+"\r\nX: bad"})
            reject(() -> ProfileSource.fetch(HOST,key));
        Thread.currentThread().interrupt();
        reject(() -> ProfileSource.fetch(HOST,TOKEN));
        check(Thread.interrupted());
        check(fake.opens==0);
    }

    private static void accepted() throws Exception {
        fake=new Fake();
        check(Arrays.equals(ProfileSource.fetch(HOST,TOKEN),new byte[]{0x30,1}));
        check(fake.getURL().toExternalForm().equals("https://"+HOST+"/v1/natro-test"));
        check(fake.opens==1 && fake.posts==1 && fake.codes==1 && fake.streams==1);
        check(fake.disconnected.getCount()==0);
        check(fake.getRequestMethod().equals("POST") && fake.getDoOutput());
        check(fake.fixed()==0 && fake.output.size()==0);
        check(("Bearer "+TOKEN).equals(fake.getRequestProperty("Authorization")));
        check(TYPE.equals(fake.getRequestProperty("Accept")));
        check("identity".equals(fake.getRequestProperty("Accept-Encoding")));
        check("no-store".equals(fake.getRequestProperty("Cache-Control")));
        check(!fake.getInstanceFollowRedirects() && !fake.getUseCaches());
        check(fake.getConnectTimeout()==6000 && fake.getReadTimeout()==50000);
        check(fake.getHostnameVerifier()==HttpsURLConnection.getDefaultHostnameVerifier());
        check(fake.getSSLSocketFactory()==HttpsURLConnection.getDefaultSSLSocketFactory());
        fake=new Fake();
        byte[] large=new byte[Trial.MAX];
        large[0]=0x30;
        fake.input=new ByteArrayInputStream(large);
        fake.headers.clear();
        fake.header("content-type","APPLICATION/OCTET-STREAM");
        fake.header("content-length",String.valueOf(large.length));
        check(Arrays.equals(ProfileSource.fetch(HOST,TOKEN),large));
    }

    private static void refused(boolean bodyOpened) {
        reject(() -> ProfileSource.fetch(HOST,TOKEN));
        check(fake.opens==1 && fake.posts==1 && fake.codes<=1 && fake.disconnected.getCount()==0);
        check(fake.streams==(bodyOpened ? 1 : 0));
    }

    private static void errors() throws Exception {
        for(int status:new int[]{-1,201,204,206,301,302,303,304,307,308,400,401,403,408,429,500,503}) {
            fake=new Fake();
            fake.status=status;
            fake.header("Location","https://third.example.test/");
            refused(false);
        }
        for(String length:new String[]{"","0","1","+2","-2","2, 2","2 ","1048577","4294967298","99999999999999999999"}) {
            fake=new Fake(); fake.header("Content-Length",length); refused(false);
        }
        for(String key:new String[]{"Content-Length","Content-Type"}) {
            fake=new Fake(); fake.headers.remove(key); refused(false);
        }
        fake=new Fake(); fake.header("Content-Length","2","2"); refused(false);
        fake=new Fake(); fake.header("content-length","3"); refused(false);
        fake=new Fake(); fake.header("Content-Type",TYPE,"text/html"); refused(false);
        fake=new Fake(); fake.header("Content-Type",TYPE+"; charset=utf-8"); refused(false);
        fake=new Fake(); fake.header("Content-Encoding","gzip"); refused(false);
        fake=new Fake(); fake.header("Transfer-Encoding","chunked"); refused(false);
        fake=new Fake(); fake.tlsError=true; refused(false);
        fake=new Fake(); fake.runtimeError=true; refused(false);
        fake=new Fake(); fake.header("Content-Length","3"); refused(true);
        fake=new Fake(); fake.input=new ByteArrayInputStream(new byte[]{0x30,1,2}); refused(true);
        fake=new Fake(); fake.input=new ByteArrayInputStream(new byte[]{0x31,1}); refused(true);
        fake=new Fake(); fake.input=new InputStream() {
            @Override public int read() throws IOException { throw new IOException(TOKEN); }
            @Override public void close() throws IOException { throw new IOException(HOST); }
        };
        refused(true);
    }

    private static void bounded() throws Exception {
        for(boolean header:new boolean[]{true,false}) {
            fake=new Fake();
            fake.stalledHeader=header;
            fake.header("Content-Length","4096");
            fake.input=new InputStream() {
                @Override public int read() { throw new AssertionError(); }
                @Override public int read(byte[] b,int off,int len) {
                    try { Thread.sleep(10); } catch(InterruptedException ignored) {}
                    b[off]=0x30;
                    return 1;
                }
            };
            long start=System.nanoTime();
            reject(() -> ProfileSource.fetch(HOST,TOKEN,350));
            check(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)<2500);
            check(fake.disconnected.await(1,TimeUnit.SECONDS));
            check(fake.opens==1 && fake.posts==1 && fake.codes==1);
            check(fake.streams==(header ? 0 : 1));
        }
        fake=new Fake();
        fake.stalledHeader=true;
        boolean[] cancelled={false};
        Thread caller=new Thread(() -> {
            try { ProfileSource.fetch(HOST,TOKEN); }
            catch(IOException ignored) { cancelled[0]=Thread.currentThread().isInterrupted(); }
        });
        caller.start();
        check(fake.waiting.await(2,TimeUnit.SECONDS));
        caller.interrupt();
        caller.join(2000);
        check(!caller.isAlive() && cancelled[0]);
        check(fake.disconnected.await(1,TimeUnit.SECONDS) && fake.posts==1 && fake.streams==0);
    }

    public static void main(String[] args) throws Exception {
        URL.setURLStreamHandlerFactory(scheme -> {
            if(!scheme.equals("https") && !scheme.equals("http")) return null;
            return new URLStreamHandler() {
                @Override protected URLConnection openConnection(URL url) {
                    fake.opened(url);
                    return fake;
                }
            };
        });
        validate();
        accepted();
        errors();
        bounded();
        System.out.println("ProfileSourceTest: "+checks+" checks, simulated HTTPS only");
    }
}
