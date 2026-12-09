/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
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

        Route(boolean known, Object network, boolean ready) {
            this.known = known;
            this.network = network;
            this.ready = ready;
        }

        static Route unknown() { return new Route(false, null, false); }

        boolean improvesOn(Route previous) {
            return known && previous.known && network != null && ready
                    && (!Objects.equals(network, previous.network) || !previous.ready);
        }
    }

    static final class Budget {
        private Object owner;

        synchronized boolean acquire(Object candidate) {
            if (owner != null) return false;
            owner = candidate;
            return true;
        }

        synchronized void release(Object candidate) {
            if (owner == candidate) owner = null;
        }
    }

    private final Supplier<Route> route;
    private final Budget budget;
    private Lookup active;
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
        this.route = route;
        this.budget = budget;
    }

    Dns observe(Dns delegate) {
        return hostname -> {
            Route origin;
            try { origin = route.get(); }
            catch (RuntimeException unavailable) { origin = Route.unknown(); }
            if (origin == null) origin = Route.unknown();
            Lookup lookup = new Lookup(origin);
            synchronized (this) {
                if (retired) throw superseded();
                // OkHttp serializes lookups for this one WebSocket. Fail closed if that changes.
                if (active != null) throw new UnknownHostException("Overlapping Sprut DNS lookup");
                active = lookup;
            }
            try {
                List<InetAddress> addresses = delegate.lookup(hostname);
                synchronized (this) {
                    if (lookup.retired) throw superseded();
                }
                return addresses;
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
        return new UnknownHostException("Sprut DNS superseded by a ready default network");
    }
}
