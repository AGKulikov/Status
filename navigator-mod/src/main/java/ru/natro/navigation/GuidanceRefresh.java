/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** Main-looper only. Probe native Guidance during a lapse in callbacks. Never
 * hold a route, an annotation or the previous command. Timers cannot renew a fix. */
final class GuidanceRefresh {
    private static final long[] SILENT = {550, 1250, 2150, 3000, 4000};
    // A retained user route may be unmatched through a junction for many
    // seconds. Read the engine, never extend the lifetime of the previous turn.
    // A quiet producer gets one finite budget; timer reads never re-arm it.
    // Extra slots only in the initial junction window. Beyond 1.75 s both
    // the cadence and the terminal deadline stay unchanged.
    private static final long[] REACQUIRE = {75, 125, 200, 250, 350, 480, 750, 1000,
            1250, 1450, 1750, 2500,
            3500, 4500, 5500, 6500, 7500, 8500, 9500, 10500, 11500, 12500, 13500, 14500, 15500};
    private static final long[] MISSING = {75, 200, 480, 1100, 2100};
    private static final long MAX_LATE_MS = 250L;
    private long epoch = -1, started;
    private double watermark, armedAtFix;
    private long[] delays;
    private int step;
    private boolean expired;

    void clear() {
        epoch = -1;
        expired = false;
        delays = null;
        watermark = armedAtFix = 0;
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
        observed(route, at, locationTime, missing, false);
    }

    void observed(long route, long at, double locationTime, boolean missing, boolean detached) {
        recordFix(route, locationTime);
        if ((!valid(locationTime) && !detached) || at < 0 || route < 0) {
            delays = null;
            return;
        }
        // A cold, retained route can precede the first timed location. Start a
        // bounded watch even then. Its first timed fix establishes a baseline,
        // never a publishable sample. A fixed-only row can outlive its last
        // callback for just 250 ms and does not mean map matching has recovered.
        // A repeated Windshield event with the same location must neither
        // postpone the next read nor renew an exhausted watch. Map-only
        // frames can already have advanced watermark before this callback.
        // A burst of callbacks with no usable timestamp must not keep moving
        // the first probe forward. Accept another empty callback only after
        // an independently recorded fix advanced, including a timer baseline.
        double observedFix = valid(locationTime) ? locationTime : watermark;
        if (detached && delays == REACQUIRE && at >= started && observedFix <= armedAtFix) return;
        armedAtFix = observedFix;
        epoch = route;
        started = at;
        delays = detached ? REACQUIRE : missing ? MISSING : SILENT;
        step = 0;
        expired = false;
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
            // Keep the consumed schedule as a fence against another
            // detached callback with no newer fix after a sleep or UI stall.
            if (step == delays.length) expired = true;
            return false;
        }
        return true;
    }

    boolean takeNewFix(long route, double time) {
        if (delays == null || expired || route != epoch || !valid(time) || time <= watermark) return false;
        boolean newerThanKnownFix = valid(watermark);
        watermark = time;
        return newerThanKnownFix;
    }

    private static boolean valid(double t) { return t > 0 && Double.isFinite(t); }
}
