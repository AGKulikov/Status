/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import android.os.Handler;

/** Holds the same exact drain reservation as runtime restoration; close() is not a readiness ack. */
public final class PackageInstallGattFence implements AutoCloseable {
    public static final long PREPARE_TIMEOUT_MS = 10_000L;
    public static final long DRAIN_MS = 2_000L;
    private final Handler handler;
    private final Object reservation = new Object();
    private boolean closed;
    private boolean ready;
    private Runnable deadline;
    private Runnable drain;

    public PackageInstallGattFence(Handler handler) { this.handler = handler; }

    /** Call on the supplied handler, after all controller admissions have been fenced. */
    public void await(Runnable onReady, Runnable onTimeout) {
        if (closed || deadline != null) throw new IllegalStateException("Fence already consumed");
        deadline = () -> {
            if (closed || ready) return;
            close();
            onTimeout.run();
        };
        handler.postDelayed(deadline, PREPARE_TIMEOUT_MS);
        ProcessGattRegistrationGateV2.whenFreeForDrain(reservation, () -> handler.post(() -> {
            if (closed || !ProcessGattRegistrationGateV2.ownsDrainReservation(reservation)) return;
            drain = () -> {
                if (closed || !ProcessGattRegistrationGateV2.ownsDrainReservation(reservation)) return;
                ready = true;
                handler.removeCallbacks(deadline);
                onReady.run();
            };
            handler.postDelayed(drain, DRAIN_MS);
        }));
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        if (deadline != null) handler.removeCallbacks(deadline);
        if (drain != null) handler.removeCallbacks(drain);
        ProcessGattRegistrationGateV2.cancelWaiter(reservation);
    }
}
