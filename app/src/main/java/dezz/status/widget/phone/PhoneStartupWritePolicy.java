/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

/** Finite persistence admission, independent from the volume of ordinary phone events. */
final class PhoneStartupWritePolicy {
    private static final long[] CHECKPOINTS_MS = {1_000, 3_000, 8_000, 15_000, 30_000, 60_000, 120_000};
    private final long startedMs;
    private int nextCheckpoint, automaticAttempts;
    private boolean armed, readyRequested, readyPending, clearPending;

    PhoneStartupWritePolicy(long startedMs) { this.startedMs = startedMs; }
    void arm() { armed = true; }
    void ready(long now) {
        if (readyRequested || now < startedMs || now - startedMs > PhoneStartupHistory.WINDOW_MS) return;
        readyRequested = true;
        readyPending = true;
        armed = true;
    }
    void clear() { clearPending = true; }
    boolean urgent() { return readyPending || clearPending; }
    // A running drain rechecks the revision on completion. Only READY and clear can
    // advance a pending deadline. Other callbacks need no second lock or timer work.
    boolean needsSchedule(boolean scheduled, boolean running) {
        return !running && (urgent() || (!scheduled && armed && !periodicComplete()));
    }
    long nextDelayMs(long now) {
        if (urgent()) return 0;
        if (!armed || nextCheckpoint == CHECKPOINTS_MS.length) return -1;
        return Math.max(0, CHECKPOINTS_MS[nextCheckpoint] - Math.max(0, now - startedMs));
    }
    /** Consume delayed checkpoints together; never issue a burst of overdue disk rewrites. */
    boolean claim(long now) {
        boolean automatic = readyPending;
        boolean admitted = clearPending || readyPending;
        clearPending = false;
        readyPending = false;
        long age = Math.max(0, now - startedMs);
        while (armed && nextCheckpoint < CHECKPOINTS_MS.length && CHECKPOINTS_MS[nextCheckpoint] <= age) {
            nextCheckpoint++;
            automatic = true;
            admitted = true;
        }
        if (automatic) automaticAttempts++;
        return admitted;
    }
    int automaticAttempts() { return automaticAttempts; }
    boolean periodicComplete() { return armed && nextCheckpoint == CHECKPOINTS_MS.length; }
}
