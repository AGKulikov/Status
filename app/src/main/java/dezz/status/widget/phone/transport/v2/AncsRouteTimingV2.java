/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import java.util.Arrays;

/** Passive monotonic phase accounting for one reducer epoch; no timers or Bluetooth calls. */
public final class AncsRouteTimingV2 {
    private enum Group { QUIET, SCAN, CONNECT, DISCOVERY, AUTH, SUBSCRIBE, DRAIN_RETRY, READY, RADIO, TERMINAL }
    private final long[] elapsed = new long[Group.values().length];
    private BleRouteEpoch epoch;
    private AndroidCentralRoute.Phase phase;
    private long started = -1L, entered = -1L, last = -1L, firstReady = -1L;
    private long clockRegressions;

    /** Repeated accepted transitions inside a phase must not restart its observed age. */
    public synchronized void observe(BleRouteEpoch nextEpoch, AndroidCentralRoute.Phase next, long now) {
        if (nextEpoch == null || next == null || now < 0L) return;
        if (!nextEpoch.equals(epoch)) {
            Arrays.fill(elapsed, 0L);
            epoch = nextEpoch; phase = next; started = entered = last = now;
            firstReady = -1L; clockRegressions = 0L;
        } else {
            if (now < last) { if (clockRegressions < Long.MAX_VALUE) clockRegressions++; return; }
            int slot = group(phase).ordinal();
            elapsed[slot] = add(elapsed[slot], now - last);
            last = now;
            if (next != phase) { phase = next; entered = now; }
        }
        if (phase == AndroidCentralRoute.Phase.READY && firstReady < 0L) firstReady = now;
    }

    public synchronized String snapshot(long now) {
        StringBuilder result = new StringBuilder("timing_scope=reducer_epoch, timing_observed=")
                .append(epoch != null).append(", phase_observed_age_ms=")
                .append(age(now, entered)).append(", route_observed_age_ms=").append(age(now, started))
                .append(", first_ready_after_route_ms=").append(age(firstReady, started))
                .append(", timing_clock_regressions=").append(clockRegressions);
        for (Group value : Group.values()) {
            long time = elapsed[value.ordinal()];
            if (phase != null && group(phase) == value && now >= last)
                time = add(time, now - last);
            result.append(", phase_total_").append(value.name()).append("_ms=").append(time);
        }
        return result.toString();
    }

    private static long add(long a, long b) { return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b; }
    private static long age(long now, long then) { return then < 0L || now < then ? -1L : now - then; }
    private static Group group(AndroidCentralRoute.Phase phase) {
        switch (phase) {
            case WAIT_RADIO: return Group.RADIO;
            case STARTUP_QUIET: return Group.QUIET;
            case SCANNING: case WAIT_ENROLLED_PRESENCE: return Group.SCAN;
            case CONNECTING: case WAIT_REASSERT: case WAIT_SYSTEM_CONNECTION:
            case WAIT_LATE_133: return Group.CONNECT;
            case DISCOVERING: case WAIT_HELPER_REDISCOVERY: case WAIT_HELPER_PUBLICATION: return Group.DISCOVERY;
            case SUBSCRIBING_SERVICE_CHANGED: case WAIT_SERVICE_CHANGED_RETRY:
            case VERIFYING_PEER: case WAIT_AUTHORIZATION: case WAIT_ANCS: return Group.AUTH;
            case SUBSCRIBING_ROUTE_CONTROL: case SUBSCRIBING_TELEMETRY:
            case SUBSCRIBING_NOTIFICATION_SOURCE: case SUBSCRIBING_DATA_SOURCE:
            case WAIT_ANCS_RETRY: return Group.SUBSCRIBE;
            case RETRY_DRAINING: case RETRY_WAIT: case STOPPING: return Group.DRAIN_RETRY;
            case NOTIFICATIONS_ONLY: case READY: return Group.READY;
            default: return Group.TERMINAL;
        }
    }
}
