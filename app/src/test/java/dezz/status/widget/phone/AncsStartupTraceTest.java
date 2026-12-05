/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import org.junit.Test;
import static org.junit.Assert.*;

public final class AncsStartupTraceTest {
    @Test public void delayedSinkAdmissionStillUsesApplicationEntryTime() {
        AncsStartupTrace trace = new AncsStartupTrace();
        trace.startAt(100L);
        String row = trace.record(AncsStartupTrace.Event.APPLICATION_CREATED,
                900L, 100L, 0L, 0L);
        assertTrue(row.contains("since_process_marker_ms=800"));
        trace.startAt(900L);
        assertTrue(trace.record(AncsStartupTrace.Event.SERVICE_CREATED,
                1000L, -1L, 0L, 0L).contains("since_process_marker_ms=900"));
    }

    @Test public void intentionalCleanupIsSeparatedFromLateQueueDispatch() {
        AncsStartupTrace trace = new AncsStartupTrace();
        trace.record(AncsStartupTrace.Event.APPLICATION_CREATED, 100L, -1L, 0L, 0L);
        String row = trace.record(AncsStartupTrace.Event.SESSION_STARTED,
                8_132L, 120L, 8_000L, 2L);
        assertTrue(row.contains("since_process_marker_ms=8032"));
        assertTrue(row.contains("planned_delay_ms=8000"));
        assertTrue(row.contains("queue_age_ms=8012"));
        assertTrue(row.contains("lateness_ms=12"));
    }

    @Test public void missingQueueTimestampIsUnknownRatherThanZeroDelay() {
        String row = new AncsStartupTrace().record(AncsStartupTrace.Event.ROUTE_READY,
                100L, -1L, 0L, 2L);
        assertTrue(row.contains("queue_age_ms=-1"));
        assertTrue(row.contains("lateness_ms=-1"));
    }

    @Test public void burstAndLongRunningProcessHaveFiniteExplicitCutoffs() {
        AncsStartupTrace burst = new AncsStartupTrace();
        for (int i = 0; i < AncsStartupTrace.MAX_EVENTS; i++) assertNotNull(
                burst.record(AncsStartupTrace.Event.RECEIVER_QUEUED, i, -1L, 0L, 0L));
        assertTrue(burst.record(AncsStartupTrace.Event.ROUTE_READY, 100L, -1L, 0L, 2L)
                .contains("reason=event_budget"));
        assertNull(burst.record(AncsStartupTrace.Event.ROUTE_READY, 101L, -1L, 0L, 2L));
        AncsStartupTrace aged = new AncsStartupTrace();
        aged.record(AncsStartupTrace.Event.APPLICATION_CREATED, 0L, -1L, 0L, 0L);
        assertTrue(aged.record(AncsStartupTrace.Event.ROUTE_READY, 120_001L, -1L, 0L, 2L)
                .contains("reason=time_window"));
    }
}
