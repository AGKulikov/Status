/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.view.View;
import android.view.WindowManager;

/** Driver HOME grants temporary ownership of the top edge to its foreground map window. */
final class HomeTopBarPolicy {
    static final int RELEASE = -1;
    static final int FULLSCREEN = 0;
    static final int FLOATING = 1;
    // The host retires its ownership after four seconds. Stop hiding first on lost IPC.
    private static final long VALID_MS = 3_000L;
    private static final long RENEW_MS = 900L;
    private int mode = RELEASE;
    private long permittedAt = -1L;
    private long lastReport = -1L;
    private long awaitFirstAnswerUntil;
    // Only the worker's identity check crosses threads. All transitions run on the main thread.
    private volatile Request pending;

    static final class Request {
        final int mode;
        final long elapsed;
        Request(int mode, long elapsed) {
            this.mode = mode;
            this.elapsed = elapsed;
        }
    }

    static int mode(boolean optedIn, boolean active, boolean focused, int display,
                    boolean floating) {
        if (!optedIn || !active || !focused || display != 0) return RELEASE;
        return floating ? FLOATING : FULLSCREEN;
    }

    /** Before the first focused reply, do not force the bar back over the underlying
     * HOME. This neutral interval never grants permission to hide the bar. */
    void enteringWindow(boolean optedIn, int display, long now) {
        awaitFirstAnswerUntil = optedIn && display == 0 ? now + VALID_MS : 0;
    }

    void stopWaiting() {
        awaitFirstAnswerUntil = 0;
    }

    int windowFlags(int current, boolean hide, boolean optedIn, long now) {
        if (optedIn && !hide && now < awaitFirstAnswerUntil) {
            return current & ~(WindowManager.LayoutParams.FLAG_FULLSCREEN
                    | WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN);
        }
        return statusFlags(current, hide);
    }

    /** A foreground full-screen map keeps its return path, never permission to hide.
     * A transition invalidates even an in-flight reply. */
    Request update(int next, long now) {
        if (next != mode) {
            if (next != FLOATING) stopWaiting();
            mode = next;
            permittedAt = -1L;
        } else if (mode == RELEASE || pending != null
                || (now >= lastReport && now - lastReport < RENEW_MS)) {
            return null;
        }
        lastReport = now;
        pending = new Request(mode, now);
        return pending;
    }

    boolean current(Request request) {
        return request != null && request == pending;
    }

    boolean complete(Request request, boolean granted) {
        if (!current(request)) return false;
        stopWaiting();
        pending = null;
        permittedAt = granted && mode == FLOATING ? request.elapsed : -1L;
        return true;
    }

    boolean hide(long now) {
        return mode == FLOATING && permittedAt >= 0L && now >= permittedAt
                && now - permittedAt < VALID_MS;
    }

    static int statusFlags(int flags, boolean hide) {
        int mask = WindowManager.LayoutParams.FLAG_FULLSCREEN
                | WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN;
        return (flags & ~mask) | (hide ? WindowManager.LayoutParams.FLAG_FULLSCREEN
                : WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN);
    }

    static int statusUi(int layout, boolean hide) {
        return hide ? layout | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : layout;
    }
}
