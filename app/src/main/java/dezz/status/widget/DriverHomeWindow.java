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
    // The KX11 cold start took 21 s. Only an explicit driver HOME launch gets this
    // separate, non-renewable waiting period. Pause alone retains the old 15 s gate.
    static final long OPENING_MS = 35_000L;
    private static final long HANDOFF_MS = 15_000L;
    private WeakReference<Object> home = new WeakReference<>(null);
    private boolean resumed;
    private long handoffUntil;
    private String owner;
    private long visibleUntil;
    // Only presentation continuity. Never use this as evidence of actual window focus.
    // In two KX11 handoffs the next signed report followed expiry by 587 ms or
    // owner release by 162 ms. Explicit exits terminate both timers immediately.
    private static final long RENEWAL_GRACE_MS = 850L;
    private static final long REPLACEMENT_GRACE_MS = 350L;
    private long rowUntil;
    private long sequence;
    private long opening;
    private long openingUntil;
    private String reason;

    synchronized void home(Object activity, boolean active, long now) {
        if (active) {
            if (home.get() != activity) leave();
            home = new WeakReference<>(activity);
            resumed = true;
        } else if (resumed && home.get() == activity) {
            resumed = false;
            handoffUntil = now + HANDOFF_MS;
        }
    }

    synchronized long begin(Object activity, boolean enabled, long now) {
        if (!enabled || !resumed || activity == null || home.get() != activity) return 0;
        openingUntil = now + OPENING_MS;
        return opening = ++sequence;
    }

    synchronized long opening(long now) {
        return now < openingUntil && home.get() != null ? opening : 0;
    }

    synchronized boolean cancel(long ticket) {
        if (ticket == 0 || ticket != opening) return false;
        opening = 0;
        openingUntil = 0;
        return true;
    }

    synchronized boolean leaveIfOpening(long ticket) {
        return ticket != 0 && ticket == opening && leave();
    }

    synchronized boolean cancelByHome(Object activity) {
        return home.get() == activity && cancel(opening);
    }

    synchronized boolean endWindow(Object activity) {
        return home.get() == activity && clear();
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
        boolean changed = cancel(opening) || rowUntil != 0;
        rowUntil = 0;
        return clearLease() || changed;
    }

    private boolean clearLease() {
        boolean changed = visibleUntil != 0;
        owner = null;
        visibleUntil = 0;
        return changed;
    }

    synchronized boolean report(String id, int mode, boolean enabled, long now) {
        reason = "invalid_report";
        if (id == null || id.isEmpty() || id.length() > 80 || mode < -1 || mode > 1) return false;
        if (!enabled) {
            reason = "disabled";
            clear();
            return false;
        }
        if (mode == -1) {
            // The old Activity may release while its successor is still opening.
            reason = id.equals(owner) ? "released" : "stale_release";
            if (id.equals(owner)) {
                rowUntil = Math.min(rowUntil, now + REPLACEMENT_GRACE_MS);
                clearLease();
            }
            return false;
        }
        if (home.get() == null || (!resumed && now >= handoffUntil && opening(now) == 0)) {
            reason = home.get() == null ? "no_home" : "handoff_expired";
            clear();
            return false;
        }
        // Only a focused MapActivity can take ownership. A full-screen report immediately
        // restores both rows but allows the controller to toggle back to the same HOME.
        reason = mode == 1 ? "floating" : "fullscreen";
        cancel(opening);
        handoffUntil = now + HANDOFF_MS;
        owner = id;
        visibleUntil = mode == 1 ? now + LEASE_MS : 0;
        rowUntil = mode == 1 ? visibleUntil + RENEWAL_GRACE_MS : 0;
        return mode == 1;
    }

    synchronized String reportReason() {
        return reason;
    }

    synchronized boolean visible(long now) {
        return visibleUntil > now && home.get() != null;
    }

    synchronized boolean hidesRow(long now) {
        return opening(now) != 0 || visible(now);
    }

    synchronized boolean keepRowHidden(long now) {
        return hidesRow(now) || (home.get() != null && now < rowUntil);
    }

    synchronized long nextRowCheck(long now) {
        long next = Math.max(rowUntil, openingUntil);
        return next > now ? next - now : 0;
    }

    synchronized boolean expire(long now) {
        boolean changed = now >= openingUntil && cancel(opening);
        if (rowUntil != 0 && now >= rowUntil) {
            rowUntil = 0;
            changed = true;
        }
        return (visibleUntil != 0 && now >= visibleUntil && clearLease()) || changed;
    }
}
