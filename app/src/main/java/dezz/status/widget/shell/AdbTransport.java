/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package dezz.status.widget.shell;

import android.content.Context;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.Nullable;

import dezz.status.widget.qnx.QnxSsh;
import dezz.status.widget.qnx.QnxSshProfile;
import com.tananaev.adblib.AdbAuthenticationFailedException;
import com.tananaev.adblib.AdbBase64;
import com.tananaev.adblib.AdbConnection;
import com.tananaev.adblib.AdbCrypto;
import com.tananaev.adblib.AdbStream;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.ByteArrayOutputStream;
import java.net.BindException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.SocketTimeoutException;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Shell transport over the ADB protocol (adblib).
 * <p>
 * Encapsulates all ADB-specific concerns: the RSA key pair (lazily generated
 * once and cached for the app's lifetime), Base64 encoder, and the handshake.
 * Ported from the stealth project — same head units, same protocol.
 */
public class AdbTransport implements ShellTransport {
    private static final String TAG = "AdbTransport";
    private static final int CONNECT_TIMEOUT_MS = 1000;
    /**
     * Bound on the ADB handshake (CNXN/AUTH exchange). Without this, adblib waits
     * {@code Long.MAX_VALUE} — a port that accepts TCP but doesn't speak ADB
     * (Telnet banner, HTTP, etc.) would otherwise hang the probe thread forever.
     */
    private static final int HANDSHAKE_TIMEOUT_MS = 10000;
    private static final String KEY_FILE_PREFIX = "adb_key";

    private static final AdbBase64 ADB_BASE64 = data -> Base64.encodeToString(data, Base64.DEFAULT);

    /** Shared key pair — generated once, reused across all AdbTransport instances. */
    private static volatile AdbCrypto sharedCrypto;

    private final Socket socket;
    private final AdbConnection connection;
    private final String host;
    private final int port;

    private final Context appContext;
    private final String evidenceSource;

    /** An allowlisted route label, never the address, port, or command output. */
    public String evidenceSource() { return evidenceSource; }

    private AdbTransport(Context context, Socket socket, AdbConnection connection, String host, int port,
                         @Nullable LocalAdbEndpoint local) {
        this.evidenceSource = local == null ? "none" : local.source;
        this.appContext = context.getApplicationContext();
        this.socket = socket;
        this.connection = connection;
        this.host = host;
        this.port = port;
    }

    /**
     * Connect to ADB on the given host and port and perform the ADB handshake.
     * The RSA key pair is loaded or generated on first call and cached.
     */
    public static AdbTransport connect(Context context, String host, int port) throws Exception {
        return connect(context, host, port, ignored -> {});
    }

    /** Publishes the socket before connect so an owning console can cancel AUTH as well as I/O. */
    public static AdbTransport connect(Context context, String host, int port,
                                       Consumer<Socket> socketSink) throws Exception {
        return open(context, host, port, socketSink, true);
    }

    /** Only the user-facing ADB console may request first-time key approval from Android. */
    public static AdbTransport connectInteractive(Context context, String host, int port,
                                                   Consumer<Socket> socketSink) throws Exception {
        return open(context, host, port, socketSink, false);
    }

    private static AdbTransport open(Context context, String host, int port,
                                     Consumer<Socket> socketSink, boolean knownKeyOnly) throws Exception {
        return openWithKey(context, host, port, socketSink, knownKeyOnly, getOrCreateCrypto(context), null);
    }

    /** Only fixed reason codes cross into the diagnostic journal. */
    public static final class EvidenceUnavailable extends IOException {
        public final String reason;
        EvidenceUnavailable(String reason) { super(reason); this.reason = reason; }
    }

    /** Background evidence uses one known, device-local endpoint and the existing key only. */
    public static AdbTransport connectSavedLocal(Context context) throws EvidenceUnavailable {
        LocalAdbEndpoint endpoint;
        try {
            endpoint = LocalAdbEndpoint.select(PrivilegedShell.lastSuccessfulEndpoint(),
                    () -> new ConnectionStorage(context).load(), LocalAdbEndpoint::onDevice);
        } catch (EvidenceUnavailable unavailable) {
            throw unavailable;
        } catch (IOException | SecurityException unavailable) {
            throw new EvidenceUnavailable("interfaces_unavailable");
        } catch (RuntimeException unavailable) {
            throw new EvidenceUnavailable("endpoint_read_failed");
        }
        AdbCrypto crypto = sharedCrypto;
        if (crypto == null) {
            try {
                File dir = context.createDeviceProtectedStorageContext().getFilesDir();
                if (dir == null) throw new EvidenceUnavailable("key_unreadable");
                File key = new File(dir, KEY_FILE_PREFIX);
                File pub = new File(dir, KEY_FILE_PREFIX + ".pub");
                if (!key.isFile() || !pub.isFile()) throw new EvidenceUnavailable("key_missing");
                crypto = AdbCrypto.loadAdbKeyPair(ADB_BASE64, key, pub);
            } catch (EvidenceUnavailable unavailable) {
                throw unavailable;
            } catch (Exception unreadable) {
                throw new EvidenceUnavailable("key_unreadable");
            }
        }
        try {
            // The diagnostic socket uses the pinned InetAddress. Keep the assigned IP out of describe().
            return openWithKey(context, "local", endpoint.port, ignored -> {}, true, crypto, endpoint);
        } catch (EvidenceUnavailable unavailable) {
            throw unavailable;
        } catch (BindException unavailable) {
            throw new EvidenceUnavailable("bind_failed");
        } catch (ConnectException unavailable) {
            throw new EvidenceUnavailable("connect_failed");
        } catch (SocketTimeoutException unavailable) {
            throw new EvidenceUnavailable("timeout");
        } catch (AdbAuthenticationFailedException denied) {
            throw new EvidenceUnavailable("key_rejected");
        } catch (Exception unavailable) {
            throw new EvidenceUnavailable("handshake_failed");
        }
    }

    private static AdbTransport openWithKey(Context context, String host, int port,
                                            Consumer<Socket> socketSink, boolean knownKeyOnly,
                                            AdbCrypto crypto, @Nullable LocalAdbEndpoint local) throws Exception {
        Socket socket = local == null ? new Socket() : new Socket(Proxy.NO_PROXY);
        socketSink.accept(socket);
        AdbConnection connection = null;
        try {
            if (local == null) socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
            else local.connect(socket, LocalAdbEndpoint::onDevice, CONNECT_TIMEOUT_MS);
            connection = AdbConnection.create(socket, crypto);
            if (!connection.connectWithKey(HANDSHAKE_TIMEOUT_MS, TimeUnit.MILLISECONDS, knownKeyOnly)) {
                if (local != null) throw new EvidenceUnavailable("handshake_timeout");
                throw new IOException("ADB handshake timeout");
            }
            return new AdbTransport(context, socket, connection, host, port, local);
        } catch (Exception e) {
            if (connection != null) {
                try { connection.close(); } catch (Exception ignored) {}
            }
            try { socket.close(); } catch (Exception ignored) {}
            throw e;
        }
    }

    @Override
    public String describe() {
        return "ADB " + ShellTransport.formatHostPort(host, port);
    }

    // ── Safe probe (no adblib) ────────────────────────────────────────

    /** ADB protocol command codes (little-endian on the wire). */
    private static final int ADB_CMD_CNXN = 0x4e584e43; // "CNXN"
    private static final int ADB_CMD_AUTH = 0x48545541; // "AUTH"
    private static final int ADB_HEADER_LEN = 24;
    private static final int PROBE_READ_TIMEOUT_MS = 2000;

    /**
     * Manual ADB handshake check that does NOT use adblib. Used during port discovery
     * where the peer's identity is unknown.
     * <p>
     * Why not adblib? Its {@code parseAdbMessage} blindly does
     * {@code new byte[header.payloadLength]} on whatever the peer sends. A non-ADB
     * peer (Telnet banner, HTTP, random TCP service) makes the parser interpret
     * garbage as a huge {@code payloadLength} and the {@link OutOfMemoryError} kills
     * the entire process — adblib's connection thread catches {@code Exception}, not
     * {@code Throwable}, so the OOM propagates uncaught.
     * <p>
     * This implementation reads exactly {@value #ADB_HEADER_LEN} bytes and checks the
     * ADB header invariant {@code magic == command ^ 0xFFFFFFFF}.
     *
     * @return true iff the peer responded with a valid ADB CNXN or AUTH header.
     */
    public static boolean probe(String host, int port) {
        return probe(host, port, null);
    }

    /**
     * Variant of {@link #probe(String, int)} that publishes the underlying {@link Socket} to
     * {@code socketSink} as soon as it's constructed. The caller can then close the socket
     * externally (e.g. when a sibling probe has already succeeded) to unblock the slow
     * {@code Socket.connect}/{@code read} calls that {@code Thread.interrupt()} doesn't reach.
     * The probe still closes the socket itself in its own finally — registering with the sink
     * is purely additive.
     */
    public static boolean probe(String host, int port, @Nullable Consumer<Socket> socketSink) {
        Socket socket = new Socket();
        if (socketSink != null) {
            socketSink.accept(socket);
        }
        try {
            socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
            socket.setSoTimeout(PROBE_READ_TIMEOUT_MS);

            byte[] banner = "host::\0".getBytes(StandardCharsets.US_ASCII);
            ByteBuffer hdr = ByteBuffer.allocate(ADB_HEADER_LEN + banner.length)
                    .order(ByteOrder.LITTLE_ENDIAN);
            hdr.putInt(ADB_CMD_CNXN);
            hdr.putInt(0x01000000);                  // version
            hdr.putInt(4096);                        // maxData
            hdr.putInt(banner.length);
            int checksum = 0;
            for (byte b : banner) checksum += b & 0xFF;
            hdr.putInt(checksum);
            hdr.putInt(ADB_CMD_CNXN ^ 0xFFFFFFFF);   // magic
            hdr.put(banner);

            OutputStream out = socket.getOutputStream();
            out.write(hdr.array());
            out.flush();

            byte[] resp = new byte[ADB_HEADER_LEN];
            InputStream in = socket.getInputStream();
            int total = 0;
            while (total < ADB_HEADER_LEN) {
                int n = in.read(resp, total, ADB_HEADER_LEN - total);
                if (n < 0) return false;
                total += n;
            }

            ByteBuffer rb = ByteBuffer.wrap(resp).order(ByteOrder.LITTLE_ENDIAN);
            int respCommand = rb.getInt();
            rb.position(20);
            int respMagic = rb.getInt();

            if (respMagic != (respCommand ^ 0xFFFFFFFF)) return false;
            int payloadLength = rb.getInt(12);
            if (payloadLength < 0 || payloadLength > 4096) return false;
            if (respCommand == ADB_CMD_AUTH)
                return rb.getInt(4) == 1 && rb.getInt(8) == 0 && payloadLength == 20;
            // A daemon configured without AUTH is already ready after CNXN.
            return respCommand == ADB_CMD_CNXN && rb.getInt(8) > 0;
        } catch (Exception e) {
            return false;
        } finally {
            try { socket.close(); } catch (Exception ignored) {}
        }
    }

    @Override
    public String exec(String command) throws Exception {
        // adblib's AdbStream.read() returns one payload at a time (max 4 KiB). For small
        // outputs like `appops set ...` one read is enough, but anything larger gets
        // truncated. Loop until the remote closes the stream (read() returns null) and
        // concatenate so the public exec() contract — "the trimmed command output" —
        // actually holds.
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        execRaw(command, chunk -> buffer.write(chunk, 0, chunk.length), 15_000L);
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8).trim();
    }

    @Override
    public void close() {
        // Closing TCP first releases blocked reads before adblib joins its connection thread.
        try { socket.close(); } catch (Exception ignored) {}
        try { connection.close(); } catch (Exception ignored) {}
    }

    /** Bounded consumers own buffering and cancellation; a missing exit marker is not success. */
    public void execRaw(String command, Consumer<byte[]> consumer) throws Exception {
        execRaw(command, consumer, 60_000L);
    }

    /** Zero permits a deliberately long-lived bridge; OPEN is always bounded separately. */
    public void execRaw(String command, Consumer<byte[]> consumer, long timeoutMs) throws Exception {
        byte[] script = AdbShellCommand.encode(command);
        // adblib 1.3 generateOpen allocates String.length()+1 bytes, not UTF-8 length.
        // Keeping OPEN ASCII and short also avoids the daemon's OPEN payload limit.
        try (AdbOperationDeadline deadline = new AdbOperationDeadline(socket, timeoutMs, "shell")) {
        AdbStream stream = openBounded(AdbShellCommand.SERVICE);
        try {
            AdbShellCommand.send(script, connection.getMaxData(), stream::write);
            drain(stream, consumer);
        } finally {
            try { stream.close(); } catch (Exception ignored) {}
        }
        }
    }

    private AdbStream openBounded(String service) throws Exception {
        try (AdbOperationDeadline deadline = new AdbOperationDeadline(socket, 10_000L, "open")) {
            return connection.open(service);
        }
    }

    private QnxSsh openQnx(QnxSshProfile profile) throws Exception {
        if (profile == null) return null;
        try (AdbOperationDeadline deadline = new AdbOperationDeadline(socket, 15_000L, "qnx-ssh-auth")) {
            return QnxSsh.connect(new AdbSshProxy(this::openBounded), profile.user, profile.pin, QnxSshProfile.clientKey());
        }
    }

    /** Check the server, the client key and the forwarded service without requesting files. */
    public void verifyQnx(QnxSshProfile profile) throws Exception {
        try (QnxSsh ssh = openQnx(profile)) {
            qnxStage(ssh, dezz.status.widget.diagnostics.QnxFileReader::verifyGreeting);
        }
    }

    public void collectQnx(dezz.status.widget.diagnostics.QnxFileReader.Receiver receiver) throws Exception {
        try (QnxSsh ssh = openQnx(QnxSshProfile.loadOptional(appContext))) {
            qnxStage(ssh, reader -> reader.collectInventory(receiver));
            for (String path : dezz.status.widget.diagnostics.QnxFileReader.TARGETS) {
                receiver.diagnostic(path, "stage=connect\npath=" + path + "\n");
                qnxStage(ssh, reader -> reader.collectSingle(path, receiver));
            }
            qnxStage(ssh, reader -> reader.collectLogs(receiver));
            qnxStage(ssh, reader -> reader.collectProcesses(receiver));
        }
    }

    public void collectQnxFull(dezz.status.widget.diagnostics.QnxFileReader.Receiver receiver) throws Exception {
        try (QnxSsh ssh = openQnx(QnxSshProfile.loadOptional(appContext))) {
            qnxStage(ssh, reader -> reader.collectInventory(receiver));
            qnxStage(ssh, reader -> reader.collectTree(receiver));
            qnxStage(ssh, reader -> reader.collectLogs(receiver));
            qnxStage(ssh, reader -> reader.collectProcesses(receiver));
        }
    }

    private interface QnxStep { void run(dezz.status.widget.diagnostics.QnxFileReader reader) throws Exception; }
    private void qnxStage(QnxSsh ssh, QnxStep step) throws Exception {
        if (Thread.currentThread().isInterrupted() || socket.isClosed())
            throw new IOException("QNX collection cancelled or ADB disconnected");
        if (ssh == null) {
            // Existing KX11 qconn route. Each stage retains its own cancellable ADB stream.
            AdbStream stream = openBounded("shell:toybox nc -w 30 198.18.34.2 8000");
            try {
                step.run(new dezz.status.widget.diagnostics.QnxFileReader(new dezz.status.widget.diagnostics.QnxFileReader.Wire() {
                    public byte[] read() throws Exception {
                        try (AdbOperationDeadline deadline = new AdbOperationDeadline(socket, 30_000L, "qnx-read")) {
                            return stream.read();
                        }
                    }
                    public void write(byte[] bytes) throws Exception {
                        try (AdbOperationDeadline deadline = new AdbOperationDeadline(socket, 30_000L, "qnx-write")) {
                            stream.write(bytes);
                        }
                    }
                }));
            } finally { try { stream.close(); } catch (Exception ignored) {} }
            return;
        }
        try (QnxSsh.Forward forward = ssh.openDiagnostics()) {
            step.run(new dezz.status.widget.diagnostics.QnxFileReader(new dezz.status.widget.diagnostics.QnxFileReader.Wire() {
                public byte[] read() throws Exception {
                    try (AdbOperationDeadline deadline = new AdbOperationDeadline(socket, 30_000L, "qnx-read")) {
                        byte[] data = new byte[8192];
                        int count = forward.input.read(data);
                        if (count < 0) throw new java.io.EOFException("QNX SSH channel closed");
                        return java.util.Arrays.copyOf(data, count);
                    }
                }
                public void write(byte[] bytes) throws Exception {
                    try (AdbOperationDeadline deadline = new AdbOperationDeadline(socket, 30_000L, "qnx-write")) {
                        forward.output.write(bytes);
                        forward.output.flush();
                    }
                }
            }));
        }
    }

    public String execLongRunning(String command) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        execRaw(command, chunk -> buffer.write(chunk, 0, chunk.length), 0);
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8).trim();
    }

    /** ADB host services such as root: are protocol requests, not shell commands. */
    public void readService(String service, Consumer<byte[]> consumer) throws Exception {
        try (AdbOperationDeadline deadline = new AdbOperationDeadline(socket, 10_000L, "service")) {
        AdbStream stream = openBounded(service);
        try {
            drain(stream, consumer);
        } finally {
            try { stream.close(); } catch (Exception ignored) {}
        }
        }
    }

    private static void drain(AdbStream stream, Consumer<byte[]> consumer) throws Exception {
            while (true) {
                byte[] chunk;
                try { chunk = stream.read(); }
                catch (IOException closed) { break; } // shell-v1 EOF; caller validates completion
                if (chunk == null) break;
                if (chunk.length > 0) consumer.accept(chunk);
            }
    }

    // ── Key pair management ───────────────────────────────────────────

    private static AdbCrypto getOrCreateCrypto(Context context) {
        AdbCrypto local = sharedCrypto;
        if (local == null) {
            synchronized (AdbTransport.class) {
                local = sharedCrypto;
                if (local == null) {
                    local = loadOrGenerateKeyPair(context.getApplicationContext());
                    sharedCrypto = local;
                }
            }
        }
        return local;
    }

    private static AdbCrypto loadOrGenerateKeyPair(Context context) {
        // Device-protected so the key survives reboots and is available pre-unlock,
        // matching how the rest of the app stores boot-critical state.
        Context deviceContext = context.createDeviceProtectedStorageContext();
        File privateKey = new File(deviceContext.getFilesDir(), KEY_FILE_PREFIX);
        File publicKey = new File(deviceContext.getFilesDir(), KEY_FILE_PREFIX + ".pub");

        try {
            if (privateKey.exists() && publicKey.exists()) {
                return AdbCrypto.loadAdbKeyPair(ADB_BASE64, privateKey, publicKey);
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to load stored ADB key pair, regenerating", e);
        }

        try {
            AdbCrypto crypto = AdbCrypto.generateAdbKeyPair(ADB_BASE64);
            crypto.saveAdbKeyPair(privateKey, publicKey);
            return crypto;
        } catch (Exception e) {
            throw new RuntimeException("Cannot generate ADB key pair", e);
        }
    }
}
