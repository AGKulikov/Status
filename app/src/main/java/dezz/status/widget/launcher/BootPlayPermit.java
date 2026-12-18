// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget.launcher;

import java.util.function.BooleanSupplier;

/** A transient loss of Wi-Fi suspends automatic PLAY, but does not revoke its boot owner. */
final class BootPlayPermit implements BooleanSupplier {
    enum Decision { SEND, WAIT_FOR_WIFI, CANCEL }

    private final BooleanSupplier current;
    private final BooleanSupplier wifi;

    BootPlayPermit(BooleanSupplier current, BooleanSupplier wifi) {
        this.current = current;
        this.wifi = wifi;
    }

    @Override public boolean getAsBoolean() {
        return current.getAsBoolean();
    }

    /** Call at the actual send, after any blocking controller / package lookups. */
    static Decision beforePlay(BooleanSupplier permit) {
        // Ordinary HOME controls are independent of automatic startup.
        if (permit == null) return Decision.SEND;
        if (!permit.getAsBoolean()) return Decision.CANCEL;
        if (!(permit instanceof BootPlayPermit)) return Decision.SEND;
        boolean connected = ((BootPlayPermit) permit).wifi.getAsBoolean();
        // A button press or a new boot can invalidate the plan during the network query.
        if (!permit.getAsBoolean()) return Decision.CANCEL;
        return connected ? Decision.SEND : Decision.WAIT_FOR_WIFI;
    }
}
