/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.transfer;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.*;

/** Check real TLS signing, not just key existence, before publishing the pairing code. */
final class DriveTls {
    private static final int TIMEOUT = 4_000;
    private DriveTls() {}

    static void configure(SSLServerSocket server) throws SSLException {
        server.setUseClientMode(false);
        List<String> enabled = new ArrayList<>(Arrays.asList(server.getSupportedProtocols()));
        enabled.retainAll(Arrays.asList("TLSv1.2", "TLSv1.3"));
        if (enabled.isEmpty()) throw new SSLException("TLS unavailable");
        server.setEnabledProtocols(enabled.toArray(new String[0]));
    }

    static boolean mayUpgrade(Exception failure, boolean paired, boolean explicit,
                              boolean legacyWithoutTlsDigest) {
        // Avoid treating a loopback bind error, interruption or timeout as
        // evidence that a working identity must be replaced.
        return !paired && explicit && legacyWithoutTlsDigest
                && (failure instanceof SSLException || failure.getCause() instanceof SSLException);
    }

    // Exercise the same factory over IPv4 loopback, isolated from the LAN protocol.
    // Trust only our own certificate and compare the exact leaf after the handshake.
    static void check(SSLServerSocketFactory factory, X509Certificate leaf) throws Exception {
        KeyStore anchors = KeyStore.getInstance(KeyStore.getDefaultType());
        anchors.load(null, null);
        anchors.setCertificateEntry("self", leaf);
        TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(anchors);
        SSLContext client = SSLContext.getInstance("TLS");
        client.init(null, trust.getTrustManagers(), null);
        InetAddress loopback = InetAddress.getByAddress(new byte[]{127, 0, 0, 1});
        try (SSLServerSocket listener = (SSLServerSocket) factory.createServerSocket();
             SSLSocket peer = (SSLSocket) client.getSocketFactory().createSocket()) {
            configure(listener);
            listener.setSoTimeout(TIMEOUT);
            listener.bind(new InetSocketAddress(loopback, 0));
            peer.connect(new InetSocketAddress(loopback, listener.getLocalPort()), TIMEOUT);
            peer.setSoTimeout(TIMEOUT);
            peer.setEnabledProtocols(new String[]{"TLSv1.2"});
            try (SSLSocket local = (SSLSocket) listener.accept()) {
                local.setSoTimeout(TIMEOUT);
                FutureTask<Void> handshake = new FutureTask<>(() -> {
                    try {
                        local.startHandshake();
                        return null;
                    } catch (Exception failure) {
                        try { local.close(); } catch (java.io.IOException ignored) {}
                        throw failure;
                    }
                });
                Thread worker = new Thread(handshake, "natro-files-self-check");
                worker.setDaemon(true);
                worker.start();
                try {
                    try { peer.startHandshake(); }
                    catch (java.io.IOException failure) {
                        // The client sometimes sees only a TCP reset. Retain
                        // the server-side TLS category without logging its text.
                        if (!(failure instanceof SSLException) && local.isClosed())
                            handshake.get(TIMEOUT, TimeUnit.MILLISECONDS);
                        throw failure;
                    }
                    handshake.get(TIMEOUT, TimeUnit.MILLISECONDS);
                    if (!leaf.equals(peer.getSession().getPeerCertificates()[0]))
                        throw new SSLPeerUnverifiedException("Unexpected certificate");
                } finally {
                    handshake.cancel(true);
                }
            }
        }
    }
}
