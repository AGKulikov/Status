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
    // A signed foreground report starts a finite presentation-only interval.
    // An independent, non-cached ECARX frame may bridge a stalled map UI thread.
    // It cannot grant focus, reopen a retired window, or renew this deadline.
    private long geometrySequence, geometryLimit;
    private long lastFrame = -1L;
    private int probes;
    private long retryAt;
    private static final long PROBE_LEAD_MS = 1_500L;
    private static final long FRAME_MS = 5_000L;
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
        // A late observation from before this launch cannot authorize its successor,
        // even when the launch is subsequently cancelled.
        geometrySequence++;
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
        geometryLimit = 0;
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
        geometrySequence++;
        geometryLimit = mode == 1 ? now + HANDOFF_MS : 0;
        lastFrame = -1L;
        probes = 0;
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

    synchronized long nextProbe(long now) {
        if (geometryLimit <= rowUntil || observationTicket(now) == 0 || probes >= 2) return 0;
        long at = probes == 0 ? rowUntil - PROBE_LEAD_MS : retryAt;
        return at >= rowUntil ? 0 : Math.max(1L, at - now);
    }

    synchronized boolean takeProbe(long now) {
        if (geometryTicket(now) == 0 || probes >= 2 || (probes != 0 && now < retryAt)) return false;
        probes++;
        retryAt = now + 500L;
        return true;
    }

    // Exit evidence is important throughout the hold, even just after a renewal.
    synchronized long observationTicket(long now) {
        return geometryLimit > 0 && owner != null && home.get() != null
                && opening(now) == 0 && now < rowUntil ? geometrySequence : 0;
    }

    synchronized long geometryTicket(long now) {
        return geometryLimit > rowUntil && now >= rowUntil - PROBE_LEAD_MS
                ? observationTicket(now) : 0;
    }

    synchronized boolean geometry(long ticket, long sampled, long now, boolean windowed,
                                  boolean definitelyLeft) {
        return geometry(ticket, sampled, now, windowed, definitelyLeft, false);
    }

    synchronized boolean geometry(long ticket, long sampled, long now, boolean windowed,
                                  boolean definitelyLeft, boolean foreignApp) {
        if (ticket == 0 || ticket != observationTicket(now) || now < sampled
                || sampled <= lastFrame || now - sampled > PROBE_LEAD_MS) return false;
        if (foreignApp) return leave();
        if (definitelyLeft) return clear();
        if (!windowed || ticket != geometryTicket(now) || sampled < rowUntil - PROBE_LEAD_MS)
            return false;
        long until = Math.min(geometryLimit, sampled + FRAME_MS);
        if (until <= rowUntil) return false;
        rowUntil = until;
        lastFrame = sampled;
        probes = 0;
        // Keep the owner ticket: a newer exit may already be queued behind this frame.
        return true;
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
        if (visibleUntil != 0 && now >= visibleUntil) {
            // Retain only the owner identity so a signed release can retract a
            // geometry hold. visible(now) has expired independently.
            visibleUntil = 0;
            if (rowUntil == 0) clearLease();
            return true;
        }
        if (rowUntil == 0) clearLease();
        return changed;
    }
}
