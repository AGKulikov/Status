/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import org.junit.Test;
import static org.junit.Assert.*;

public class AncsControllerDiagnosticsTest {
    @Test public void delayedHandlingKeepsOriginalReceiptAndShowsQueueDelay() {
        AncsControllerDiagnostics trace = new AncsControllerDiagnostics();
        AncsControllerDiagnostics.Event event = trace.received(
                AncsControllerDiagnostics.Kind.NOTIFICATION, 100L);
        assertTrue(trace.observe(event, AncsControllerDiagnostics.Outcome.RECEIVED, 100L)
                .contains("outstanding=1"));
        String handled = trace.observe(event, AncsControllerDiagnostics.Outcome.HANDLING, 6350L);
        assertTrue(handled.contains("received_elapsed_ms=100"));
        assertTrue(handled.contains("queue_delay_ms=6250"));
        assertTrue(trace.observe(event, AncsControllerDiagnostics.Outcome.COMPLETED, 6360L)
                .contains("outstanding=0"));
    }

    @Test public void burstIsCountedAndSlowEventIsNotHiddenByFastSample() {
        AncsControllerDiagnostics trace = new AncsControllerDiagnostics();
        for (int i = 0; i < 100; i++) {
            AncsControllerDiagnostics.Event event = trace.received(
                    AncsControllerDiagnostics.Kind.TELEMETRY, i);
            String line = trace.observe(event, AncsControllerDiagnostics.Outcome.HANDLING, i);
            assertEquals(i == 0, !line.isEmpty());
        }
        AncsControllerDiagnostics.Event slow = trace.received(
                AncsControllerDiagnostics.Kind.TELEMETRY, 200L);
        assertTrue(trace.observe(slow, AncsControllerDiagnostics.Outcome.HANDLING, 700L)
                .contains("queue_delay_ms=500"));
        AncsControllerDiagnostics.Event next = trace.received(
                AncsControllerDiagnostics.Kind.TELEMETRY, 6000L);
        assertTrue(trace.observe(next, AncsControllerDiagnostics.Outcome.HANDLING, 6000L)
                .contains("suppressed=99"));
    }

    @Test public void retiredSessionAndRejectedPostAreVisibleAsDrops() {
        AncsControllerDiagnostics trace = new AncsControllerDiagnostics();
        AncsControllerDiagnostics.Event first = trace.received(
                AncsControllerDiagnostics.Kind.ROUTE_STATUS, 10L);
        assertTrue(trace.observe(first, AncsControllerDiagnostics.Outcome.SESSION_RETIRED, 20L)
                .contains("outcome=SESSION_RETIRED"));
        AncsControllerDiagnostics.Event second = trace.received(
                AncsControllerDiagnostics.Kind.ROUTE_STATUS, 30L);
        String line = trace.observe(second, AncsControllerDiagnostics.Outcome.POST_REJECTED, 30L);
        assertTrue(line.contains("dropped_total=2"));
        assertTrue(line.contains("outstanding=0"));
    }
}
