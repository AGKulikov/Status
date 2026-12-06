/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

/** Fixed-size gate: eight consumer slots plus separate cluster layout slots; no route/text keys. */
final class ManeuverCardDiagnosticGate {
    static final int CLUSTER_LAYOUT_SLOT = 8;
    static final int CLUSTER_COMPOSITE_LAYOUT_SLOT = 9;
    static final int SLOT_COUNT = 10;
    static final long MIN_INTERVAL_MS = 2_000L;
    static final long HEARTBEAT_MS = 30_000L;
    private final boolean[] emitted = new boolean[SLOT_COUNT];
    private final int[] keys = new int[SLOT_COUNT];
    private final int[] suppressed = new int[SLOT_COUNT];
    private final long[] times = new long[SLOT_COUNT];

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
