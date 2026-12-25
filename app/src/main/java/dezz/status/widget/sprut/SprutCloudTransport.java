/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

import javax.net.SocketFactory;
import okhttp3.Dns;

/** One raw socket factory per official WSS connection. OkHttp still owns TLS, SNI,
 * certificates and the WebSocket handshake. No process-wide network binding. */
final class SprutCloudTransport extends SocketFactory implements Dns {
    interface Endpoint {
        List<InetAddress> lookup(String host) throws UnknownHostException;
        Socket socket() throws IOException;
        boolean gone();
        boolean alternate();
    }

    private final SprutDnsRecovery recovery;
    private final Dns fallback;
    private final Consumer<String> log;
    private final LongSupplier clock;
    private volatile long failedLookupMillis;
    private volatile SprutDnsRecovery.Route resolved;
    private volatile boolean requiresBinding;

    SprutCloudTransport(SprutDnsRecovery recovery, Dns fallback, Consumer<String> log) {
        this(recovery, fallback, log, () -> System.nanoTime() / 1_000_000L);
    }

    SprutCloudTransport(SprutDnsRecovery recovery, Dns fallback, Consumer<String> log, LongSupplier clock) {
        this.recovery = recovery;
        this.fallback = fallback;
        this.log = log;
        this.clock = clock;
    }

    long failedLookupMillis() { return failedLookupMillis; }

    @Override public List<InetAddress> lookup(String host) throws UnknownHostException {
        resolved = null;
        failedLookupMillis = 0;
        SprutDnsRecovery.Route origin = recovery.activeOrigin();
        Endpoint target = origin == null ? null : origin.endpoint;
        requiresBinding = target != null;
        String selection = target == null ? "system" : target.alternate() ? "wifi_recovery"
                : origin.ethernet ? "ethernet_default" : "wifi_default";
        try { log.accept("cloud_route=" + selection); } catch (Throwable ignored) { }
        if (target == null) return fallback.lookup(host);
        // Time only the bound resolver. A queued WebSocket failure callback, slow
        // TLS, or waiting for the controller lock is not evidence of slow DNS.
        long start = clock.getAsLong();
        try {
            List<InetAddress> result = target.lookup(host);
            resolved = origin;
            return result;
        } catch (UnknownHostException failure) {
            failedLookupMillis = Math.max(0L, clock.getAsLong() - start);
            throw failure;
        }
    }

    @Override public Socket createSocket() throws IOException {
        SprutDnsRecovery.Route selected = resolved;
        if (selected == null) {
            if (requiresBinding) throw new IOException("Sprut bound DNS not complete");
            return SocketFactory.getDefault().createSocket();
        }
        // Refuse a stale answer even if the default, VPN or proxy changed between
        // the resolver's return and OkHttp allocating its raw TCP socket.
        SprutDnsRecovery.Route now = recovery.sample();
        if (!now.ready || now.endpoint == null || now.replaces(selected))
            throw new IOException("Sprut route changed before socket creation");
        Socket socket = selected.endpoint.socket();
        // Authentication sends small request/reply frames in sequence.
        try { socket.setTcpNoDelay(true); } catch (IOException ignored) { }
        return socket;
    }

    boolean alternate() {
        SprutDnsRecovery.Route selected = resolved;
        return selected != null && selected.endpoint.alternate();
    }

    boolean ethernet() {
        SprutDnsRecovery.Route selected = resolved;
        return selected != null && selected.ethernet;
    }

    /** Both default and fallback Wi-Fi can be replacing an unfinished Ethernet lookup. */
    boolean wifi() {
        SprutDnsRecovery.Route selected = resolved;
        return selected != null && !selected.ethernet;
    }

    boolean bound() { return resolved != null; }

    boolean networkGone() {
        SprutDnsRecovery.Route selected = resolved;
        try { return selected != null && selected.endpoint.gone(); }
        catch (RuntimeException unknown) { return false; }
    }

    // OkHttp uses the zero-argument overload then connects to its resolved address.
    // Never perform an implicit second hostname lookup through a different network.
    @Override public Socket createSocket(String host, int port) throws IOException { throw unsupported(); }
    @Override public Socket createSocket(String host, int port, InetAddress local, int localPort)
            throws IOException { throw unsupported(); }
    @Override public Socket createSocket(InetAddress address, int port) throws IOException { throw unsupported(); }
    @Override public Socket createSocket(InetAddress address, int port, InetAddress local, int localPort)
            throws IOException { throw unsupported(); }
    private static IOException unsupported() { return new IOException("Use the unconnected Sprut socket"); }

    /** Remember one failing interface briefly. A working Ethernet connection or
     * a failed alternate clears the preference. No permanent blacklist. */
    static final class Policy {
        // A default path can bounce Wi-Fi -> Ethernet -> the very same Wi-Fi
        // during cold boot. Retiring a still usable bound lookup would take
        // the one spare resolver slot precisely when Wi-Fi returns.
        static boolean transientWiredDefault(SprutDnsRecovery.Route pending,
                                             SprutDnsRecovery.Route latest) {
            return pending != null && pending.known && pending.ready && !pending.ethernet
                    && pending.network != null && pending.endpoint != null
                    && latest != null && latest.known && latest.ready && latest.ethernet
                    && latest.network != null && latest.endpoint != null
                    && latest.replaces(pending);
        }

        // A new default may already have replaced Ethernet while the worker
        // was making binder calls. Never retire a lookup from that old sample.
        // An alternate is evidence about Wi-Fi only, not a new default route.
        static SprutDnsRecovery.Route latestDefault(SprutDnsRecovery.Route wired,
                                                    SprutDnsRecovery.Route rechecked) {
            if (rechecked == null) return SprutDnsRecovery.Route.unknown();
            return rechecked.endpoint != null && rechecked.endpoint.alternate() ? wired : rechecked;
        }

        static boolean sameUsableWifi(SprutDnsRecovery.Route pending,
                                      SprutDnsRecovery.Route checked) {
            return pending != null && pending.known && pending.ready && !pending.ethernet
                    && pending.network != null && pending.endpoint != null
                    && checked != null && checked.known && checked.ready && !checked.ethernet
                    && checked.network != null && checked.endpoint != null && checked.endpoint.alternate()
                    && !checked.replaces(pending);
        }

        private Object failedEthernet;
        private long failedAt;
        private long systemUntil;
        private SprutDnsRecovery.Route lastFailure;
        private long lastFailureAt;
        private int consecutiveFailures;
        private int consecutiveTimeouts;
        // An OEM may expose network capabilities yet deny per-network operations.
        // Reconnect normally through Android, never reuse this connection's DNS answer.
        synchronized void bindingUnavailable(long now) {
            clear();
            systemUntil = now + 120_000L;
        }
        synchronized boolean systemOnly(long now) { return now < systemUntil; }
        // A delay alone never stops DNS. It only enables inspection for a second,
        // usable network. The normal route-change and abandoned-lookup gates still apply.
        synchronized boolean mayInspectEarly(SprutDnsRecovery.Route pending, long startedAt, long now) {
            return pending != null && pending.known && pending.ready && pending.ethernet
                    && pending.endpoint != null && pending.network != null && !systemOnly(now)
                    && now >= startedAt && now - startedAt >= 1_000L
                    && !seekWifi(pending.network, now);
        }
        synchronized void inspectSlowDns(SprutDnsRecovery.Route pending, long startedAt, long now) {
            if (now - startedAt >= 5_000L && mayInspectEarly(pending, startedAt, now)) {
                failedEthernet = pending.network;
                failedAt = now;
            }
        }
        synchronized void confirmAlternate(SprutDnsRecovery.Route pending, SprutDnsRecovery.Route latest,
                                           long startedAt, long now) {
            if (mayInspectEarly(pending, startedAt, now) && latest != null
                    && latest.endpoint != null && latest.endpoint.alternate() && !latest.ethernet
                    && latest.improvesOn(pending)) {
                failedEthernet = pending.network;
                failedAt = now;
            }
        }
        synchronized void failed(SprutDnsRecovery.Route failure, boolean usedAlternate, long now) {
            failed(failure, usedAlternate, now, 0L);
        }
        synchronized void failed(SprutDnsRecovery.Route failure, boolean usedAlternate, long now,
                                 long lookupMillis) {
            if (failure != null && failure.ethernet && failure.network != null
                    && failure.known && failure.ready && failure.endpoint != null && !systemOnly(now)) {
                boolean repeated = lastFailure != null && !failure.replaces(lastFailure)
                        && now >= lastFailureAt && now - lastFailureAt < 120_000L;
                consecutiveFailures = repeated ? Math.min(4, consecutiveFailures + 1) : 1;
                consecutiveTimeouts = lookupMillis < 19_000L || usedAlternate ? 0
                        : repeated ? Math.min(3, consecutiveTimeouts + 1) : 1;
                lastFailure = failure;
                lastFailureAt = now;
                failedEthernet = failure.network;
                failedAt = now;
            } else {
                resetFailures();
                if (usedAlternate || (failure != null && failure.endpoint != null
                        && failure.endpoint.alternate())) clear();
            }
        }
        // Apply only to the exact failed request. The independent network-change
        // observer can still consume the reconnect ticket ahead of this timer.
        synchronized long retryDelay(SprutDnsRecovery.Route failed, long delayMs) {
            if (failed == null || failed != lastFailure || consecutiveFailures < 2) return delayMs;
            // Four 20-second DNS failures after the hotspot went away. Only
            // the identical wired path cools down. The live route watcher
            // still consumes this ticket immediately when Wi-Fi comes back.
            long floor = consecutiveFailures == 2 ? 15_000L
                    : consecutiveFailures == 3 ? 30_000L : 60_000L;
            // On the KX11 two consecutive full ~20s failures are distinct from
            // a quick negative answer. 90s + 20s stays inside the 120s history.
            if (consecutiveTimeouts >= 2)
                floor = Math.max(floor, consecutiveTimeouts == 2 ? 45_000L : 90_000L);
            return Math.max(delayMs, floor);
        }
        synchronized void resetFailures() {
            lastFailure = null;
            consecutiveFailures = 0;
            consecutiveTimeouts = 0;
        }
        synchronized boolean seekWifi(Object ethernet, long now) {
            return !systemOnly(now) && failedEthernet != null && failedEthernet.equals(ethernet)
                    && now >= failedAt && now - failedAt < 120_000L;
        }
        synchronized void clear() { failedEthernet = null; resetFailures(); }
    }

    /** Two consecutive absent-network samples are required; slow auth on an
     * existing network must keep its original budget. */
    static final class LossCheck {
        private int misses;
        boolean confirmed(boolean gone) {
            misses = gone ? misses + 1 : 0;
            return misses >= 2;
        }
    }
}
