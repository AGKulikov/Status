/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** Three first-invocation, inclusive main-thread spans. No arguments, names or exceptions. */
final class NavigatorStartupSpans {
    static final int APPLICATION = 0, NATIVE_RUNTIME = 1, MAP_CREATE = 2;
    private final int[] state = new int[3], start = new int[3], end = new int[3], depth = new int[3];
    private final long[] cpuStart = {-1, -1, -1}, cpuDuration = {-1, -1, -1};

    void begin(int slot, long offset) {
        begin(slot, offset, -1);
    }
    void begin(int slot, long offset, long cpu) {
        if (!valid(slot, offset) || state[slot] >= 2) return;
        if (state[slot] == 0) {
            start[slot] = (int) offset;
            state[slot] = 1;
            cpuStart[slot] = cpu;
        }
        // Defensive recursion handling: an inner return must not close the outer measurement.
        if (depth[slot] < 65535) depth[slot]++;
    }

    void end(int slot, long offset, boolean failed) {
        end(slot, offset, failed, -1);
    }
    void end(int slot, long offset, boolean failed, long cpu) {
        if (!valid(slot, offset) || state[slot] != 1 || offset < start[slot]) return;
        if (depth[slot] == 65535) return; // Overflow is unknown, never a fabricated completion.
        if (depth[slot] > 1) { depth[slot]--; return; }
        depth[slot] = 0;
        end[slot] = (int) offset;
        state[slot] = failed ? 3 : 2;
        // A regressing/unavailable clock remains unknown. Millisecond readings may round
        // independently by one tick; an impossible CPU delta never invalidates wall evidence.
        if (cpuStart[slot] >= 0 && cpu >= cpuStart[slot]
                && cpu - cpuStart[slot] <= offset - start[slot] + 2)
            cpuDuration[slot] = cpu - cpuStart[slot];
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

    String cpuWire(long at) {
        StringBuilder result = new StringBuilder(20);
        for (int i = 0; i < 3; i++) {
            if (i > 0) result.append('|');
            // Do not attach a future completion to an earlier concurrent stack sample.
            result.append(state[i] >= 2 && end[i] <= at ? cpuDuration[i] : -1);
        }
        return result.toString();
    }
}
