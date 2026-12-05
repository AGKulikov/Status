/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** Ordered monotonic readings; no Android dependency, IO, or persistent state. */
final class NavigatorStartupClock {
    interface Source {
        long uptimeMillis();
        long elapsedRealtime();
    }
    interface StackCapture { StackTraceElement[] capture(); }
    interface StateCapture { Thread.State capture(); }
    static final class Reading {
        final long elapsed, uptime;
        Reading(long elapsed, long uptime) { this.elapsed = elapsed; this.uptime = uptime; }
    }
    private NavigatorStartupClock() { }

    static Reading read(Source clock) {
        // Uptime excludes suspend. Read it first so scheduler/capture delay cannot make
        // the later uptime exceed an earlier elapsed value on a freshly booted device.
        long uptime = clock.uptimeMillis();
        return new Reading(clock.elapsedRealtime(), uptime);
    }

    static String sample(NavigatorStartupTrace trace, Source clock, StackCapture capture) {
        return sample(trace, clock, capture, () -> null);
    }
    static String sample(NavigatorStartupTrace trace, Source clock, StackCapture capture, StateCapture state) {
        long before = clock.elapsedRealtime();
        Thread.State observed = state.capture();
        StackTraceElement[] stack = capture.capture();
        Reading at = read(clock);
        // trace.sample uses the fresh time: a slow capture cannot bypass the 20s lifetime.
        return trace.sample(at.elapsed, at.uptime, stack, before,
                at.elapsed - before, observed == null ? -1 : observed.ordinal());
    }
}
