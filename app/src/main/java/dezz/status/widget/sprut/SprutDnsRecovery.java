/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Objects;
import java.util.function.Supplier;

import okhttp3.Dns;

/** Runtime DNS ownership, independent of diagnostic opt-in. Does not replace the resolver. */
final class SprutDnsRecovery {
    /** A cancelled platform lookup may ignore interruption. Bound these across all controllers. */
    private static final Budget PROCESS_BUDGET = new Budget();

    enum Decision { UNCHANGED, WAITING_FOR_BUDGET, RETIRED }

    static final class Route {
        final boolean known;
        final Object network;
        final boolean ready;
        final boolean ethernet;
        final SprutCloudTransport.Endpoint endpoint;
        // Only equality is used. Never serialize a network identity or DNS address.
        private final Set<InetAddress> servers;

        Route(boolean known, Object network, boolean ready) {
            this(known, network, ready, false, null);
        }

        Route(boolean known, Object network, boolean ready, boolean ethernet,
              List<InetAddress> servers) {
            this(known, network, ready, ethernet, servers, null);
        }

        Route(boolean known, Object network, boolean ready, boolean ethernet,
              List<InetAddress> servers, SprutCloudTransport.Endpoint endpoint) {
            this.endpoint = endpoint;
            this.known = known;
            this.network = network;
            this.ready = ready;
            this.ethernet = ethernet;
            this.servers = servers == null ? null : new HashSet<>(servers);
        }

        static Route unknown() { return new Route(false, null, false); }

        boolean improvesOn(Route previous) {
            return known && previous.known && network != null && ready
                    && (previous.network == null || !previous.ready || replaces(previous));
        }

        boolean replaces(Route previous) {
            if (!known || !previous.known || network == null || previous.network == null)
                return false;
            return !Objects.equals(network, previous.network)
                    || (servers != null && !servers.isEmpty() && previous.servers != null
                            && !servers.equals(previous.servers));
        }

        /** A real DNS failure is stronger evidence than VALIDATED on the car's Ethernet.
         * Skip the immediate 1s/2s retries there. A new default can still wake us early. */
        long retryDelay(long normalMillis) {
            return retryDelay(normalMillis, null);
        }

        /** Only the socket replacing a failed / unfinished lookup receives this hint.
         * A transient negative reply just after handover must not inherit 10–30 seconds
         * of backoff from the old network. The next timer carries no hint. */
        long retryDelay(long normalMillis, Route handover) {
            if (ethernet && ready) return Math.max(normalMillis, 5_000L);
            if (handover != null && handover.known && handover.ready && !handover.ethernet
                    && known && ready && network != null && Objects.equals(network, handover.network)
                    && !replaces(handover)) {
                return Math.min(normalMillis, 2_500L);
            }
            return normalMillis;
        }
    }

    static final class Budget {
        private Object owner;

        synchronized boolean acquire(Object candidate) {
            if (owner != null) return false;
            owner = candidate;
            return true;
        }

        // Only an actual lookup which still occupies the single retirement slot
        // qualifies. This reference disappears on return, even on DNS failure.
        synchronized Route drainingEthernet() {
            if (!(owner instanceof Lookup)) return null;
            Route origin = ((Lookup) owner).origin;
            return origin.known && origin.ethernet && origin.network != null && origin.endpoint != null
                    ? origin : null;
        }

        synchronized void release(Object candidate) {
            if (owner == candidate) owner = null;
        }
    }

    static Route drainingEthernet() { return PROCESS_BUDGET.drainingEthernet(); }

    /** An earlier, abandoned Ethernet lookup can still occupy the only slot
     * when Wi-Fi drops during authentication. Do not immediately enter another
     * non-retirable lookup on the same Ethernet while Wi-Fi is coming back. */
    static boolean resumeAfterDrop(Route draining, Route pending, Route latest,
                                   long elapsed, long normalDelay) {
        // A still-visible Wi-Fi socket may be the one that just failed.
        // Never convert that stale reading into an immediate reconnect loop.
        // Android can publish no default, a new unvalidated network, or fail a
        // capabilities read during handover. None is a reason to spend the one
        // retry early. The controller's independent fallback timer still runs.
        if (elapsed < normalDelay || !latest.known || latest.network == null || !latest.ready)
            return false;
        // A different lookup can occupy the slot between samples. Compare the
        // actual routes, not the identities of the resolver request objects.
        return pending == null || (latest.replaces(draining) && latest.replaces(pending));
    }

    private final Supplier<Route> route;
    private final Budget budget;
    private final Runnable lookupStarted;
    private Lookup active;
    private Route failedRoute;
    private boolean retired;
    private String decisionReason = "not_evaluated", reportedReason = "";
    private int evaluations, diagnosticRecords, suppressedDiagnostics;
    private static final int MAX_DIAGNOSTIC_RECORDS = 12;

    private static final class Lookup {
        final Route origin;
        boolean retired;
        Lookup(Route origin) { this.origin = origin; }
    }

    SprutDnsRecovery(Supplier<Route> route) { this(route, PROCESS_BUDGET); }

    SprutDnsRecovery(Supplier<Route> route, Budget budget) {
        this(route, budget, () -> {});
    }

    SprutDnsRecovery(Supplier<Route> route, Runnable lookupStarted) {
        this(route, PROCESS_BUDGET, lookupStarted);
    }

    SprutDnsRecovery(Supplier<Route> route, Budget budget, Runnable lookupStarted) {
        this.route = route;
        this.budget = budget;
        this.lookupStarted = lookupStarted;
    }

    synchronized Route failedRoute() { return failedRoute; }
    synchronized boolean resolving() { return active != null && !retired; }

    synchronized Route activeOrigin() { return active == null ? null : active.origin; }

    Route sample() {
        try {
            Route value = route.get();
            if (value != null) return value;
        } catch (RuntimeException unavailable) { /* ConnectivityManager unavailable. */ }
        return Route.unknown();
    }

    Dns observe(Dns delegate) {
        return hostname -> {
            Route origin = sample();
            Lookup lookup = new Lookup(origin);
            synchronized (this) {
                if (retired) throw superseded();
                // OkHttp serializes lookups for this one WebSocket. Fail closed if that changes.
                if (active != null) throw new UnknownHostException("Overlapping Sprut DNS lookup");
                active = lookup;
                failedRoute = null;
            }
            try {
                // Outside the DNS lock. A scheduling failure must not block the system resolver.
                try { lookupStarted.run(); } catch (RuntimeException ignored) { }
                List<InetAddress> addresses = delegate.lookup(hostname);
                // A route switch may beat both the network callback and our delayed check.
                // Never use an answer from the previous network on the new default.
                Route latest = sample();
                synchronized (this) {
                    if (lookup.retired || latest.replaces(origin)) throw superseded();
                    active = null;
                    return addresses;
                }
            } catch (UnknownHostException failure) {
                synchronized (this) {
                    if (!lookup.retired && origin.known) failedRoute = origin;
                }
                throw failure;
            } finally {
                synchronized (this) {
                    if (active == lookup) active = null;
                    // This is the real resolver return, not WebSocket.cancel() acknowledgement.
                    if (lookup.retired) budget.release(lookup);
                }
            }
        };
    }

    /** Caller holds the RPC lock, excluding onOpen; consumes at most one abandoned-lookup slot. */
    synchronized boolean retireIfNetworkImproved(Route latest) {
        return tryRetireIfNetworkImproved(latest) == Decision.RETIRED;
    }

    synchronized Decision tryRetireIfNetworkImproved(Route latest) {
        if (retired) return decision(Decision.UNCHANGED, "already_retired");
        if (active == null) return decision(Decision.UNCHANGED, "no_active_lookup");
        if (latest == null || !latest.known) return decision(Decision.UNCHANGED, "latest_route_unknown");
        if (!active.origin.known) return decision(Decision.UNCHANGED, "origin_route_unknown");
        if (latest.network == null) return decision(Decision.UNCHANGED, "no_default_network");
        if (!latest.ready) return decision(Decision.UNCHANGED, "default_not_ready");
        if (!latest.improvesOn(active.origin)) return decision(Decision.UNCHANGED, "same_ready_route");
        if (!budget.acquire(active)) return decision(Decision.WAITING_FOR_BUDGET, "abandoned_lookup_budget_busy");
        active.retired = true;
        retired = true;
        return decision(Decision.RETIRED, "ready_route_improved");
    }

    synchronized void clientGate(boolean stopped, boolean open) {
        decision(Decision.UNCHANGED, stopped ? "client_stopped" : open ? "client_open" : "socket_absent");
    }

    private Decision decision(Decision value, String reason) {
        decisionReason = reason;
        if (evaluations < Integer.MAX_VALUE) evaluations++;
        return value;
    }

    /** Called only for enabled diagnostics; no hostname, network identity or resolver work.
     * One record per reason transition, bounded for this RPC owner. */
    synchronized String takeDiagnostic() {
        if (decisionReason.equals(reportedReason) || diagnosticRecords >= MAX_DIAGNOSTIC_RECORDS) {
            if (suppressedDiagnostics < Integer.MAX_VALUE) suppressedDiagnostics++;
            return "";
        }
        reportedReason = decisionReason;
        diagnosticRecords++;
        return "dns_recovery_reason=" + decisionReason + ", dns_recovery_evaluations=" + evaluations
                + ", dns_recovery_records=" + diagnosticRecords
                + ", dns_recovery_suppressed=" + suppressedDiagnostics
                + ", diagnostics_record_limit=" + MAX_DIAGNOSTIC_RECORDS;
    }

    private static UnknownHostException superseded() {
        return new UnknownHostException("Sprut DNS superseded by a route change");
    }
}
