/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.transfer;

import java.io.*;
import java.net.*;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import java.util.function.Consumer;
import javax.net.ssl.SSLServerSocketFactory;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Minimal same-origin HTTP/1.1 server: one request per socket, bounded workers/headers/body. */
public final class LanHttpServer implements AutoCloseable {
    public static final long MAX_UPLOAD = 256L * 1024 * 1024;
    public interface Handler { void handle(Request request, OutputStream output) throws Exception; }
    public static final class Request {
        public final String method, path, query, authority;
        public final Map<String, String> headers;
        public final long length;
        public final InputStream body;
        Request(String method, String target, String authority, Map<String, String> headers, long length, InputStream body) {
            this.method = method; int mark = target.indexOf('?'); path = mark < 0 ? target : target.substring(0, mark);
            query = mark < 0 ? "" : target.substring(mark + 1); this.authority = authority;
            this.headers = headers; this.length = length; this.body = body;
        }
        public String text(int max) throws IOException {
            if (length > max) throw new IOException("Тело запроса слишком велико");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(); byte[] block = new byte[4096]; long remaining = length;
            while (remaining > 0) {
                int count = body.read(block, 0, (int) Math.min(block.length, remaining));
                if (count < 0) throw new EOFException("Передача оборвана"); bytes.write(block, 0, count); remaining -= count;
            }
            return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
        }
        public String token() { String auth = headers.get("authorization"); return auth != null && auth.startsWith("Bearer ") ? auth.substring(7) : ""; }
    }
    static final long MAX_DRIVE_BYTES = 1L << 32;
    private final boolean drive;
    private final Handler handler;
    private final Consumer<DriveStage> stages;
    private final Thread listener;
    private final ServerSocket server;
    private final Set<Socket> clients = ConcurrentHashMap.newKeySet();
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(8), r -> new Thread(r, "natro-lan-http"), new ThreadPoolExecutor.AbortPolicy());
    private volatile boolean closed;
    private final ScheduledExecutorService deadlines = Executors.newSingleThreadScheduledExecutor(r -> new Thread(r, "natro-lan-deadline"));
    public LanHttpServer(int port, Handler handler) throws IOException {
        this(port, handler, null);
    }
    // The native protocol is available ONLY on a separate, encrypted listener.
    LanHttpServer(int port, Handler handler, SSLServerSocketFactory tls) throws IOException {
        this(port, handler, tls, ignored -> {});
    }
    LanHttpServer(int port, Handler handler, SSLServerSocketFactory tls, Consumer<DriveStage> stages) throws IOException {
        this.stages = stages;
        this.handler = handler;
        drive = tls != null;
        server = drive ? tls.createServerSocket() : new ServerSocket();
        try {
            if (drive) DriveTls.configure((SSLServerSocket) server);
            server.setReuseAddress(true);
            server.bind(drive ? new InetSocketAddress(InetAddress.getByAddress(new byte[4]), port)
                              : new InetSocketAddress(port));
            listener = new Thread(this::accept, "natro-lan-listener");
            listener.start();
        } catch (IOException | RuntimeException error) {
            server.close(); throw error;
        }
    }
    public int port() { return server.getLocalPort(); }
    boolean serving() { return !closed && !server.isClosed() && listener.isAlive(); }
    private void stage(DriveStage stage) {
        if (drive && !closed) stages.accept(stage);
    }
    private void accept() {
        while (!closed) {
            Socket socket;
            try { socket = server.accept(); }
            catch (IOException | RuntimeException stopped) {
                stage(DriveStage.LISTENER_FAILED);
                close();
                return;
            }
            // A failed client setup (including a reset during the certificate probe)
            // must not take the listening socket down with it.
            try {
                socket.setSoTimeout(20_000);
                if (!local(socket.getInetAddress()) || !local(socket.getLocalAddress())
                        || drive && (!(socket.getInetAddress() instanceof Inet4Address)
                        || !(socket.getLocalAddress() instanceof Inet4Address))) {
                    stage(DriveStage.LOCAL_ONLY);
                } else {
                    clients.add(socket);
                    if (!closed) {
                        stage(DriveStage.ACCEPTED);
                        workers.execute(() -> serve(socket));
                        continue;
                    }
                }
            } catch (RejectedExecutionException busy) {
                stage(DriveStage.BUSY);
            } catch (IOException | RuntimeException dropped) {
                stage(DriveStage.CLIENT_FAILED);
            }
            clients.remove(socket);
            try { socket.close(); } catch (IOException ignored) {}
        }
    }
    public static boolean local(InetAddress address) {
        byte[] bytes = address.getAddress();
        return address.isLoopbackAddress() || address.isSiteLocalAddress() || address.isLinkLocalAddress()
                || bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc;
    }
    private void serve(Socket socket) {
        ScheduledFuture<?> deadline = null;
        DriveStage failure = DriveStage.TLS_INCOMPLETE;
        try (Socket owned = socket) {
            if (closed) return;
            java.util.concurrent.atomic.AtomicLong activity=new java.util.concurrent.atomic.AtomicLong(System.nanoTime());
            deadline = deadlines.scheduleWithFixedDelay(() -> {
                if(System.nanoTime()-activity.get()>TimeUnit.MINUTES.toNanos(5))try { socket.close(); } catch (IOException ignored) {}
            },30,30,TimeUnit.SECONDS);
            if (drive) {
                // The first iPhone probe intentionally cancels after seeing the
                // certificate. An incomplete handshake alone is not a bad PIN.
                ((SSLSocket) owned).startHandshake();
                stage(DriveStage.TLS_READY);
                failure = DriveStage.NO_REQUEST;
            }
            InputStream input = new BufferedInputStream(owned.getInputStream());
            OutputStream output = new FilterOutputStream(owned.getOutputStream()) {
                @Override public void write(byte[] b,int off,int len)throws IOException{out.write(b,off,len);activity.set(System.nanoTime());}
                @Override public void write(int b)throws IOException{out.write(b);activity.set(System.nanoTime());}
            };
            String line = line(input, 4096); String[] start = line.split(" ", -1);
            failure = DriveStage.HTTP_REJECTED;
            if (start.length != 3 || !start[2].equals("HTTP/1.1") || !start[1].startsWith("/") || start[1].startsWith("//"))
                throw new IOException("Некорректный HTTP запрос");
            Map<String, String> headers = new HashMap<>(); int bytes = line.length();
            while (!(line = line(input, 8192)).isEmpty()) {
                bytes += line.length(); if (bytes > 16384) throw new IOException("Заголовок слишком велик");
                int colon = line.indexOf(':'); if (colon < 1) throw new IOException("Некорректный заголовок");
                String key = line.substring(0, colon).toLowerCase(Locale.ROOT), value = line.substring(colon + 1).trim();
                if (!key.matches("[a-z0-9!#$%&'*+.^_`|~-]+")) throw new IOException("Некорректный заголовок");
                if (headers.put(key, value) != null) throw new IOException("Повтор заголовка");
            }
            String address = socket.getLocalAddress().getHostAddress();
            String authority = (address.contains(":") ? "[" + address + "]" : address) + ":" + server.getLocalPort();
            if (!authority.equalsIgnoreCase(headers.get("host"))) { stage(DriveStage.HTTP_REJECTED); respond(output, 403, "text/plain", "Недопустимый Host"); return; }
            String origin = headers.get("origin");
            if (drive && (origin != null || !"1".equals(headers.get("x-natro-drive"))
                    || !start[1].startsWith("/v1/") || start[1].contains("?") || headers.containsKey("cookie"))) {
                stage(DriveStage.HTTP_REJECTED); respond(output, 403, "text/plain", "Доступ запрещён"); return;
            }
            if (!drive && origin != null && !origin.equalsIgnoreCase("http://" + authority)) { respond(output, 403, "text/plain", "Другой Origin запрещён"); return; }
            if (headers.containsKey("transfer-encoding")) throw new IOException("Нужен Content-Length");
            long length = Long.parseLong(headers.getOrDefault("content-length", "0"));
            if (drive) {
                if (length < 0 || length > MAX_DRIVE_BYTES) { stage(DriveStage.HTTP_REJECTED); respond(output, 413, "application/json", "{}"); return; }
                boolean post = start[0].equals("POST");
                if (post ? !headers.containsKey("content-length") : !start[0].equals("GET") || length != 0) {
                    stage(DriveStage.HTTP_REJECTED); respond(output, 400, "application/json", "{}"); return;
                }
                if ("100-continue".equalsIgnoreCase(headers.get("expect"))) {
                    output.write("HTTP/1.1 100 Continue\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                    output.flush();
                }
                failure = DriveStage.RESPONSE_INTERRUPTED;
                handler.handle(new Request(start[0], start[1], authority, headers, length, input), output);
                return;
            }
            if (length < 0 || length > MAX_UPLOAD) { respond(output, 413, "text/plain", "Лимит файла — 256 МиБ"); return; }
            if (!start[0].equals("GET") && (!start[0].equals("POST") || !"1".equals(headers.get("x-natro-client")) || origin == null)) {
                respond(output, 403, "text/plain", "Недопустимый запрос"); return;
            }
            handler.handle(new Request(start[0], start[1], authority, headers, length, input), output);
        } catch (Exception interrupted) {
            stage(failure == DriveStage.TLS_INCOMPLETE && interrupted instanceof SocketTimeoutException
                    ? DriveStage.TLS_TIMEOUT : failure);
        }
        finally { if (deadline != null) deadline.cancel(false); clients.remove(socket); }
    }
    private static String line(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(); int value;
        while ((value = input.read()) != -1) {
            if (value == '\n') return new String(bytes.toByteArray(), StandardCharsets.US_ASCII).replaceFirst("\r$", "");
            if (bytes.size() >= limit || value == 0) throw new IOException("Некорректный HTTP заголовок"); bytes.write(value);
        }
        throw new EOFException();
    }
    public static void respond(OutputStream output, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8); header(output, status, type + "; charset=utf-8", bytes.length, null); output.write(bytes); output.flush();
    }
    public static void header(OutputStream output, int status, String type, long length, String disposition) throws IOException {
        header(output,status,type,length,disposition,"");
    }
    static void header(OutputStream output,int status,String type,long length,String disposition,String extra)throws IOException {
        String headers = "HTTP/1.1 " + status + " " + (status == 200 ? "OK" : "Error") + "\r\nContent-Type: " + type
                + "\r\nContent-Length: " + length + "\r\nConnection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff"
                + "\r\nX-Frame-Options: DENY\r\nReferrer-Policy: no-referrer\r\nContent-Security-Policy: default-src 'self'; script-src 'self'; style-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'"
                + (disposition == null ? "" : "\r\nContent-Disposition: " + disposition) + extra + "\r\n\r\n";
        output.write(headers.getBytes(StandardCharsets.US_ASCII));
    }
    @Override public void close() {
        closed = true; try { server.close(); } catch (IOException ignored) {}
        cancelConnections(); workers.shutdownNow(); deadlines.shutdownNow();
    }
    public void cancelConnections() {
        for (Socket socket : clients) try { socket.close(); } catch (IOException ignored) {}
    }
}
