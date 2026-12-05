/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

/**
 * Ephemeral startup-only Log producer with two bounded background RAM replays.
 * Natro persists these records only under debug + READ_LOGS.
 * No settings read, IPC, provider client or extra process is introduced on this early path.
 */
final class NavigatorStartupDiagnostics {
    private static final String TAG = "NatroNavStartup";
    private static volatile NavigatorStartupTrace trace;
    private static boolean initialized;
    private static final Object wake = new Object();
    private static final NavigatorStartupClock.Source CLOCK = new NavigatorStartupClock.Source() {
        public long uptimeMillis() { return SystemClock.uptimeMillis(); }
        public long elapsedRealtime() { return SystemClock.elapsedRealtime(); }
    };

    private NavigatorStartupDiagnostics() { }

    static void mark(String phase, String component) {
        try {
            NavigatorStartupTrace current = getOrStart();
            if (current != null) {
                NavigatorStartupClock.Reading at = NavigatorStartupClock.read(CLOCK);
                emit(current.marker(at.elapsed, at.uptime, phase, component));
            }
        } catch (Throwable ignored) { }
    }

    static void connected() {
        try { finish("bridge_connected"); } catch (Throwable ignored) { }
    }

    static void span(int slot, int event) {
        // Factory already owns initialization. A late hook cannot create a second session/worker.
        NavigatorStartupTrace current = trace;
        if (current != null) {
            long cpu = SystemClock.currentThreadTimeMillis();
            current.span(SystemClock.elapsedRealtime(), slot, event, cpu);
        }
    }

    private static synchronized NavigatorStartupTrace getOrStart() {
        if (initialized) return trace;
        initialized = true;
        String role = NavigatorStartupTrace.role(Application.getProcessName());
        if (role == null) return null;
        final NavigatorStartupTrace current = new NavigatorStartupTrace(
                SystemClock.elapsedRealtime(), role, android.os.Process.myPid());
        trace = current;
        final Looper main = Looper.getMainLooper();
        // This callback proves only that the current main-queue message yielded. It is NOT a
        // provider onCreate exit hook, endpoint readiness or map-loaded assertion.
        new Handler(main).post(() -> {
            mark("main_checkpoint", null);
            if ("passport".equals(current.role)) finish("checkpoint_complete");
        });
        Thread worker = new Thread(() -> watch(current, main.getThread()), "natro-nav-startup");
        worker.setDaemon(true);
        worker.start();
        return current;
    }

    private static void watch(NavigatorStartupTrace current, Thread main) {
        try {
            // A fast passport checkpoint stops sampling, but must not discard the evidence before
            // Natro's deferred permission/debug bootstrap has had a chance to start its reader.
            while (current.hasReplay()) {
                synchronized (wake) {
                    long now = SystemClock.elapsedRealtime();
                    long next = current.nextReplayAt();
                    if (current.active(now)) next = Math.min(next, current.nextSampleAt());
                    long remaining = next - now;
                    if (remaining > 0) wake.wait(Math.min(remaining, NavigatorStartupTrace.LIFETIME_MS));
                }
                long now = SystemClock.elapsedRealtime();
                if (current.active(now) && now >= current.nextSampleAt()) {
                    // Cross-thread stack capture is performed only here, never in the factory.
                    emit(NavigatorStartupClock.sample(current, CLOCK, main::getStackTrace, main::getState));
                    now = SystemClock.elapsedRealtime();
                }
                if (now - current.started >= NavigatorStartupTrace.LIFETIME_MS) finish("watch_complete");
                for (String record : current.replay(now)) emit(record);
            }
        } catch (Throwable ignored) {
            finish("watch_unavailable");
        }
    }

    private static void finish(String phase) {
        try {
            NavigatorStartupTrace current = trace;
            if (current != null) {
                NavigatorStartupClock.Reading at = NavigatorStartupClock.read(CLOCK);
                emit(current.finish(at.elapsed, at.uptime, phase));
            }
        } catch (Throwable ignored) { }
        finally { synchronized (wake) { wake.notifyAll(); } }
    }
    private static void emit(String value) {
        if (value != null) try { Log.i(TAG, value); } catch (Throwable ignored) { }
    }
}
