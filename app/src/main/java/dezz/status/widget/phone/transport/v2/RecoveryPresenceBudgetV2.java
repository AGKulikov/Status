/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

/** Coalesces fresh liveness hints after the ordinary fast attempts have been consumed. */
public final class RecoveryPresenceBudgetV2 {
    private BleRouteToken owner;
    private long lastWake;

    public boolean acquire(BleRouteToken token, long now) {
        if (token == null) return false;
        if (owner != null && owner.sameOwner(token)
                && (now < lastWake || now - lastWake < 180_000L)) return false;
        owner = token;
        lastWake = now;
        return true;
    }

    /** Passive diagnostic only; reading this never consumes or extends the recovery budget. */
    public long remainingMillis(BleRouteToken token, long now) {
        if (token == null || owner == null || !owner.sameOwner(token)) return 0L;
        if (now < lastWake) return 180_000L;
        return Math.max(0L, 180_000L - (now - lastWake));
    }
}
