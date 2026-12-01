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
}
