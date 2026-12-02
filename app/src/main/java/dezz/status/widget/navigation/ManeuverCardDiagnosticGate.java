/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

/** Fixed-size admission gate: two destinations, four stages; no route/text keys. */
final class ManeuverCardDiagnosticGate {
    static final long MIN_INTERVAL_MS = 2_000L;
    static final long HEARTBEAT_MS = 30_000L;
    private final boolean[] emitted = new boolean[8];
    private final int[] keys = new int[8];
    private final int[] suppressed = new int[8];
    private final long[] times = new long[8];

    /** Returns suppressed count when admitted, -1 otherwise. Monotonic clock only. */
    synchronized int admit(int slot, int key, long now) {
        if (slot < 0 || slot >= emitted.length || now < 0) return -1;
        long age = now - times[slot];
        if (emitted[slot] && age >= 0 && (age < MIN_INTERVAL_MS
                || (keys[slot] == key && age < HEARTBEAT_MS))) {
            if (suppressed[slot] < Integer.MAX_VALUE) suppressed[slot]++;
            return -1;
        }
        int skipped = suppressed[slot];
        emitted[slot] = true;
        keys[slot] = key;
        times[slot] = now;
        suppressed[slot] = 0;
        return skipped;
    }
}
