/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

/**
 * Ephemeral startup-only Log producer. Natro persists these records only under debug + READ_LOGS.
 * No settings read, IPC, provider client or extra process is introduced on this early path.
 */
final class NavigatorStartupDiagnostics {
    private static final String TAG = "NatroNavStartup";
    private static volatile NavigatorStartupTrace trace;
    private static boolean initialized;
    private static final Object wake = new Object();

    private NavigatorStartupDiagnostics() { }

    static void mark(String phase, String component) {
        try {
            NavigatorStartupTrace current = getOrStart();
            if (current != null) emit(current.marker(SystemClock.elapsedRealtime(),
                    SystemClock.uptimeMillis(), phase, component));
        } catch (Throwable ignored) { }
    }

    static void connected() {
        try { finish("bridge_connected"); } catch (Throwable ignored) { }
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
            while (current.active(SystemClock.elapsedRealtime())) {
                synchronized (wake) {
                    if (!current.active(SystemClock.elapsedRealtime())) break;
                    long remaining = current.nextSampleAt() - SystemClock.elapsedRealtime();
                    if (remaining > 0) wake.wait(Math.min(remaining, NavigatorStartupTrace.LIFETIME_MS));
                }
                long now = SystemClock.elapsedRealtime();
                if (!current.active(now)) break;
                if (now >= current.nextSampleAt()) {
                    // Cross-thread stack capture is performed only here, never in the factory.
                    StackTraceElement[] stack = main.getStackTrace();
                    emit(current.sample(now, SystemClock.uptimeMillis(), stack));
                }
            }
            finish("watch_complete");
        } catch (Throwable ignored) {
            finish("watch_unavailable");
        }
    }

    private static void finish(String phase) {
        try {
            NavigatorStartupTrace current = trace;
            if (current != null) emit(current.finish(SystemClock.elapsedRealtime(),
                    SystemClock.uptimeMillis(), phase));
        } catch (Throwable ignored) { }
        finally { synchronized (wake) { wake.notifyAll(); } }
    }
    private static void emit(String value) {
        if (value != null) try { Log.i(TAG, value); } catch (Throwable ignored) { }
    }
}
