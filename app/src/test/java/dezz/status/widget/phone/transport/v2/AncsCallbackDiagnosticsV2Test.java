/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import static org.junit.Assert.*;
import java.util.HashSet;
import java.util.Set;
import java.util.Collections;
import org.junit.Test;

public final class AncsCallbackDiagnosticsV2Test {
    @Test public void callbackReceiptSurvivesBeforeDelayedHandlingAndHasOneIdentity() {
        AncsCallbackDiagnosticsV2 recorder = new AncsCallbackDiagnosticsV2();
        AncsCallbackDiagnosticsV2.Ticket callback = recorder.received(
                AncsCallbackDiagnosticsV2.Event.CONNECTION, 1_000L, 133, -1);
        assertTrue(callback.logReceipt);
        assertTrue(callback.receipt().contains("received_ms=1000"));
        assertTrue(callback.receipt().contains("status=133"));
        AncsCallbackDiagnosticsV2.Handled result = recorder.handled(callback, 7_250L, true);
        assertEquals(6_250L, result.queueDelay);
        assertTrue(result.detail.contains("callback_id=" + callback.id));
        assertTrue(result.detail.contains("handled_ms=7250"));
        assertTrue(result.detail.contains("queue_delay_ms=6250"));
    }

    @Test public void fragmentBurstIsCountedWithoutFloodingAndRetainsWorstQueueDelay() {
        AncsCallbackDiagnosticsV2 recorder = new AncsCallbackDiagnosticsV2();
        int receipts = 0;
        for (int i = 0; i < 1000; i++) {
            AncsCallbackDiagnosticsV2.Ticket t = recorder.received(
                    AncsCallbackDiagnosticsV2.Event.CHANGED, 1_000L + i, 0, 20);
            if (t.logReceipt) receipts++;
            recorder.handled(t, 1_000L + i + (i == 500 ? 200L : 1L), true);
        }
        assertEquals(1, receipts);
        AncsCallbackDiagnosticsV2.Ticket next = recorder.received(
                AncsCallbackDiagnosticsV2.Event.CHANGED, 6_000L, 0, 20);
        assertTrue(next.logReceipt);
        assertEquals(999L, next.receiptSuppressed);
        String detail = recorder.handled(next, 6_001L, true).detail;
        assertTrue(detail.contains("received_total=1001"));
        assertTrue(detail.contains("handled_total=1001"));
        assertTrue(detail.contains("max_queue_delay_ms=200"));
    }

    @Test public void unsampledSlowAndStaleCallbacksAreReportedWithBoundedRepeats() {
        AncsCallbackDiagnosticsV2 recorder = new AncsCallbackDiagnosticsV2();
        recorder.handled(recorder.received(AncsCallbackDiagnosticsV2.Event.WRITE,
                1_000L, 0, -1), 1_001L, true);
        AncsCallbackDiagnosticsV2.Ticket delayed = recorder.received(
                AncsCallbackDiagnosticsV2.Event.WRITE, 1_010L, 0, -1);
        assertFalse(delayed.logReceipt);
        assertTrue(recorder.handled(delayed, 1_500L, true).log);
        AncsCallbackDiagnosticsV2.Ticket next = recorder.received(
                AncsCallbackDiagnosticsV2.Event.WRITE, 1_020L, 0, -1);
        assertFalse(recorder.handled(next, 1_501L, false).log);
        AncsCallbackDiagnosticsV2.Ticket stale = recorder.received(
                AncsCallbackDiagnosticsV2.Event.WRITE, 2_600L, 0, -1);
        assertTrue(recorder.handled(stale, 2_601L, false).log);
    }

    @Test public void descriptorAndConnectionFailuresKeepOneReceiptAfterSuccessBurst() {
        AncsCallbackDiagnosticsV2 recorder = new AncsCallbackDiagnosticsV2();
        for (AncsCallbackDiagnosticsV2.Event event : new AncsCallbackDiagnosticsV2.Event[] {
                AncsCallbackDiagnosticsV2.Event.DESCRIPTOR, AncsCallbackDiagnosticsV2.Event.CONNECTION }) {
            int successes = 0;
            for (int i = 0; i < 100; i++) {
                if (recorder.received(event, 100 + i, 0, -1).logReceipt) successes++;
            }
            assertEquals(23, successes);
            int status = event == AncsCallbackDiagnosticsV2.Event.DESCRIPTOR ? 14 : 133;
            AncsCallbackDiagnosticsV2.Ticket error = recorder.received(event, 300, status, -1);
            assertTrue(error.logReceipt);
            assertTrue(recorder.handled(error, 301, true).log);
            assertEquals(77L, error.receiptSuppressed);
            assertFalse(recorder.received(event, 302, status, -1).logReceipt);
        }
    }

    @Test public void repeatedFailureCallbacksHaveHardBurstLimitAndExplicitCounts() {
        AncsCallbackDiagnosticsV2 recorder = new AncsCallbackDiagnosticsV2();
        int receipts = 0;
        for (int i = 0; i < 100; i++) {
            AncsCallbackDiagnosticsV2.Ticket t = recorder.received(
                    AncsCallbackDiagnosticsV2.Event.CONNECTION, 100L + i, 133, -1);
            if (t.logReceipt) receipts++;
            recorder.handled(t, 100L + i, true);
        }
        assertEquals(24, receipts);
        AncsCallbackDiagnosticsV2.Ticket t = recorder.received(
                AncsCallbackDiagnosticsV2.Event.CONNECTION, 5_100L, 0, -1);
        assertEquals(76L, t.receiptSuppressed);
        assertTrue(recorder.handled(t, 5_100L, true).detail.contains("errors_total=100"));
    }

    @Test public void clockRollbackNeverCreatesNegativeQueueDelayOrPermanentSuppression() {
        AncsCallbackDiagnosticsV2 recorder = new AncsCallbackDiagnosticsV2();
        recorder.received(AncsCallbackDiagnosticsV2.Event.CHANGED, 500L, 0, 1);
        AncsCallbackDiagnosticsV2.Ticket t = recorder.received(
                AncsCallbackDiagnosticsV2.Event.CHANGED, 10L, 0, 1);
        assertTrue(t.logReceipt);
        assertEquals(0L, recorder.handled(t, 9L, true).queueDelay);
    }

    @Test public void concurrentCallbackEntryKeepsUniqueCorrelationIds() throws Exception {
        AncsCallbackDiagnosticsV2 recorder = new AncsCallbackDiagnosticsV2();
        Set<Long> ids = Collections.synchronizedSet(new HashSet<>());
        Thread[] workers = new Thread[4];
        for (int i = 0; i < workers.length; i++) {
            workers[i] = new Thread(() -> {
                for (int j = 0; j < 200; j++) ids.add(recorder.received(
                        AncsCallbackDiagnosticsV2.Event.CHANGED, 1_000L, 0, 20).id);
            });
            workers[i].start();
        }
        for (Thread thread : workers) thread.join();
        assertEquals(800, ids.size());
        assertTrue(ids.contains(1L));
        assertTrue(ids.contains(800L));
    }
}
