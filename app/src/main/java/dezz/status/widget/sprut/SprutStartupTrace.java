/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

/** RAM-only timing from actual configuration, independent of journal initialization.
 * Counts observations, never controls retries or catalog authority. No private values. */
final class SprutStartupTrace {
    private long generation = -1, configuredAt = -1, firstConnectAt = -1, connectionId = -1;
    private int attempts;
    private boolean reachedOnline;

    synchronized void configured(long nextGeneration, long now) {
        generation = nextGeneration;
        configuredAt = now;
        firstConnectAt = connectionId = -1;
        attempts = 0;
        reachedOnline = false;
    }

    synchronized String attempt(long expectedGeneration, long nextConnectionId, long now) {
        if (generation != expectedGeneration) return ", startup_trace=stale_generation";
        connectionId = nextConnectionId;
        if (firstConnectAt < 0) firstConnectAt = now;
        if (attempts < Integer.MAX_VALUE) attempts++;
        return describe(now) + ", online_previously_observed=" + reachedOnline;
    }

    synchronized String online(long expectedGeneration, long expectedConnectionId, long now) {
        if (generation != expectedGeneration || connectionId != expectedConnectionId)
            return ", startup_trace=stale_owner";
        boolean first = !reachedOnline;
        reachedOnline = true;
        return describe(now) + ", first_online_for_configuration=" + first
                + ", timing_origin=controller_configuration_not_process_start";
    }

    private String describe(long now) {
        return ", configured_elapsed_ms=" + configuredAt
                + ", since_configuration_ms=" + age(now, configuredAt)
                + ", first_connect_elapsed_ms=" + firstConnectAt
                + ", since_first_connect_ms=" + age(now, firstConnectAt)
                + ", configuration_attempts=" + attempts;
    }

    private static long age(long now, long then) {
        return then < 0 || now < then ? -1 : now - then;
    }
}
