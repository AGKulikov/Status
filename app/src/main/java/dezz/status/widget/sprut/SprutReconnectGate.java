/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

/** Called under the controller lock. Exactly one timer or network signal consumes a retry. */
final class SprutReconnectGate {
    private long serial;
    private long pending;

    long arm() {
        if (pending != 0L) return 0L;
        pending = ++serial;
        return pending;
    }

    long pending() { return pending; }

    boolean take(long ticket) {
        if (ticket == 0L || ticket != pending) return false;
        pending = 0L;
        return true;
    }

    void cancel() { pending = 0L; }
}
