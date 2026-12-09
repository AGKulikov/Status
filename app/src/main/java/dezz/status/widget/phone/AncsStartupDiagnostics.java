/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import android.os.SystemClock;

/** Existing async phone journal sink; diagnostics never changes bootstrap admission. */
public final class AncsStartupDiagnostics {
    private static final AncsStartupTrace TRACE = new AncsStartupTrace();

    private AncsStartupDiagnostics() { }

    public static void processCreated(long observedAt) {
        TRACE.startAt(observedAt);
        mark(AncsStartupTrace.Event.APPLICATION_CREATED, observedAt, 0L, 0L);
    }

    public static void mark(AncsStartupTrace.Event event) {
        mark(event, -1L, 0L, 0L);
    }

    public static String outcomeState() {
        return TRACE.outcomeState(SystemClock.elapsedRealtime());
    }

    public static void clearOutcomes() { TRACE.clearOutcomes(); }

    public static void mark(AncsStartupTrace.Event event, long queuedAt,
                            long plannedDelay, long generation) {
        try {
            String record = TRACE.record(event, SystemClock.elapsedRealtime(), queuedAt,
                    plannedDelay, generation);
            if (record != null) PhoneConnectionJournal.append("ancs-startup", record);
        } catch (RuntimeException ignored) {
            // An unavailable diagnostic sink must not delay or fail phone recovery.
        }
    }
}
