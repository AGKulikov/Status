/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** Three first-invocation, inclusive main-thread spans. No arguments, names or exceptions. */
final class NavigatorStartupSpans {
    static final int APPLICATION = 0, NATIVE_RUNTIME = 1, MAP_CREATE = 2;
    private final int[] state = new int[3], start = new int[3], end = new int[3], depth = new int[3];

    void begin(int slot, long offset) {
        if (!valid(slot, offset) || state[slot] >= 2) return;
        if (state[slot] == 0) {
            start[slot] = (int) offset;
            state[slot] = 1;
        }
        // Defensive recursion handling: an inner return must not close the outer measurement.
        if (depth[slot] < 65535) depth[slot]++;
    }

    void end(int slot, long offset, boolean failed) {
        if (!valid(slot, offset) || state[slot] != 1 || offset < start[slot]) return;
        if (depth[slot] == 65535) return; // Overflow is unknown, never a fabricated completion.
        if (depth[slot] > 1) { depth[slot]--; return; }
        depth[slot] = 0;
        end[slot] = (int) offset;
        state[slot] = failed ? 3 : 2;
    }

    private static boolean valid(int slot, long offset) {
        return slot >= 0 && slot < 3 && offset >= 0 && offset < NavigatorStartupTrace.LIFETIME_MS;
    }

    String wire(long at) {
        StringBuilder result = new StringBuilder(60);
        for (int i = 0; i < 3; i++) {
            if (i > 0) result.append('|');
            // The sampler reads its clock before taking the trace lock. A main-thread callback
            // may complete meanwhile: never attach that future completion to an earlier sample.
            int observed = start[i] > at ? 0 : state[i];
            if (observed >= 2 && end[i] > at) observed = 1;
            result.append(observed).append(':').append(observed == 0 ? 0 : start[i])
                    .append(':').append(observed < 2 ? 0 : end[i]);
        }
        return result.toString();
    }
}
