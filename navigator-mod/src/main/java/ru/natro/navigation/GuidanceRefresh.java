/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** Main-looper only. Probe native Guidance during a lapse in callbacks. Never
 * hold a route, an annotation or the previous command. Timers cannot renew a fix. */
final class GuidanceRefresh {
    private static final long[] SILENT = {550, 1250, 2150, 3400};
    private static final long[] MISSING = {75, 200, 480, 1100, 2100};
    private static final long MAX_LATE_MS = 250L;
    private long epoch = -1, started;
    private double watermark;
    private long[] delays;
    private int step;

    void clear() {
        epoch = -1;
        delays = null;
        watermark = 0;
    }

    // Map-only frames can arrive between two JSON snapshots. Remember their
    // native time without restarting the timer or its finite attempt budget.
    void recordFix(long route, double locationTime) {
        if (route != epoch) clear();
        if (route < 0 || !valid(locationTime)) return;
        epoch = route;
        watermark = Math.max(watermark, locationTime);
    }

    void observed(long route, long at, double locationTime, boolean missing) {
        recordFix(route, locationTime);
        if (!valid(locationTime) || at < 0 || route < 0) {
            delays = null;
            return;
        }
        started = at;
        delays = missing ? MISSING : SILENT;
        step = 0;
    }

    long delay(long now) {
        if (delays == null || step >= delays.length || now < started) return -1;
        return Math.max(0L, delays[step] - (now - started));
    }

    // If the UI was busy, inspect the latest sample once, never play catch-up.
    boolean due(long route, long now) {
        if (route != epoch || delay(now) != 0) return false;
        while (delay(now) == 0) step++;
        // Handler runs on uptime while the observation clock includes sleep.
        // Skip stale slots after a long queue or sleep, retaining only future ones.
        if (now - started - delays[step - 1] >= MAX_LATE_MS) {
            if (step == delays.length) delays = null;
            return false;
        }
        return true;
    }

    boolean takeNewFix(long route, double time) {
        if (delays == null || route != epoch || !valid(time) || time <= watermark) return false;
        watermark = time;
        return true;
    }

    private static boolean valid(double t) { return t > 0 && Double.isFinite(t); }
}
