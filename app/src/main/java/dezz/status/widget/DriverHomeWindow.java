/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import java.lang.ref.WeakReference;

/**
 * Evidence that the current driver MapActivity belongs to a HOME handoff. Android may
 * pause/stop HOME before the window gets focus. A pause alone must neither grant a lease
 * nor erase the handoff. A different foreground app or a destroyed HOME ends ownership.
 */
final class DriverHomeWindow {
    static final long LEASE_MS = 4_000L;
    private static final long HANDOFF_MS = 15_000L;
    private WeakReference<Object> home = new WeakReference<>(null);
    private boolean resumed;
    private long handoffUntil;
    private String owner;
    private long visibleUntil;

    synchronized void home(Object activity, boolean active, long now) {
        if (active) {
            home = new WeakReference<>(activity);
            resumed = true;
        } else if (resumed && home.get() == activity) {
            resumed = false;
            handoffUntil = now + HANDOFF_MS;
        }
    }

    synchronized boolean destroy(Object activity) {
        return home.get() == activity && leave();
    }

    synchronized boolean leave() {
        home.clear();
        resumed = false;
        handoffUntil = 0;
        return clear();
    }

    private boolean clear() {
        boolean changed = visibleUntil != 0;
        owner = null;
        visibleUntil = 0;
        return changed;
    }

    synchronized boolean report(String id, int mode, boolean enabled, long now) {
        if (id == null || id.isEmpty() || id.length() > 80 || mode < -1 || mode > 1) return false;
        if (!enabled) {
            clear();
            return false;
        }
        if (mode == -1) {
            if (id.equals(owner)) clear();
            return false;
        }
        if (home.get() == null || (!resumed && now >= handoffUntil)) {
            clear();
            return false;
        }
        // Only a focused MapActivity can take ownership. A full-screen report immediately
        // restores both rows but allows the controller to toggle back to the same HOME.
        handoffUntil = now + HANDOFF_MS;
        owner = id;
        visibleUntil = mode == 1 ? now + LEASE_MS : 0;
        return mode == 1;
    }

    synchronized boolean visible(long now) {
        return visibleUntil > now && home.get() != null;
    }

    synchronized boolean expire(long now) {
        return visibleUntil != 0 && now >= visibleUntil && clear();
    }
}
