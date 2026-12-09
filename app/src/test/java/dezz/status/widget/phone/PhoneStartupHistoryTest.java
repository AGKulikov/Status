/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class PhoneStartupHistoryTest {
    @Test public void separateDeliveryAndSubmissionProofsSurviveMilestoneBurstWithinOriginalBudget() {
        PhoneStartupHistory history = new PhoneStartupHistory("aa-bb", 0);
        int n = 0;
        for (int i = 0; i < 100; i++) history.add("routine", line("aa-bb", ++n, "routine", "before"), n);
        for (String event : new String[] {"ROUTE_READY", "DELIVERY_READY", "MIRROR_SUBMITTED"})
            history.add("ancs-startup", line("aa-bb", ++n, "ancs-startup", "event=" + event + ", proof=" + event), n);
        for (int i = 0; i < 150; i++) history.add("ancs-startup",
                line("aa-bb", ++n, "ancs-startup", "event=CONTROLLER_RECONFIGURE, burst"), n);
        for (int i = 0; i < 1000; i++) history.add("routine", line("aa-bb", ++n, "routine", "after"), n);
        String rows = history.snapshot().lines.toString();
        assertTrue(rows.contains("proof=ROUTE_READY"));
        assertTrue(rows.contains("proof=DELIVERY_READY"));
        assertTrue(rows.contains("proof=MIRROR_SUBMITTED"));
        assertTrue(history.snapshot().lines.size() <= 256);
        history.clear();
        assertTrue(history.snapshot().lines.isEmpty());
    }

    private static String line(String session, int sequence, String component, String text) {
        return "2026-12-05 12:00:00.000  [s=" + session + " #" + sequence
                + " elapsed_ms=" + sequence + "]  [" + component + "]  " + text;
    }
    @Test public void ordinaryBurstCannotEvictInitialOrMiddleReadyMilestone() {
        PhoneStartupHistory history = new PhoneStartupHistory("aa-bb", 0);
        for (int i = 1; i <= 5000; i++) history.add(i == 200 ? "ancs-startup" : "routine",
                line("aa-bb", i, i == 200 ? "ancs-startup" : "routine", "record-" + i), i);
        PhoneStartupHistory.Snapshot captured = history.snapshot();
        assertEquals(5000, captured.observed);
        assertTrue(captured.lines.contains(line("aa-bb", 1, "routine", "record-1")));
        assertTrue(captured.lines.contains(line("aa-bb", 200, "ancs-startup", "record-200")));
        assertTrue(captured.lines.contains(line("aa-bb", 5000, "routine", "record-5000")));
        assertFalse(captured.lines.contains(line("aa-bb", 400, "routine", "record-400")));
        assertEquals(193, captured.lines.size());
        assertEquals(4807, captured.omitted());
    }
    @Test public void milestoneOverflowIsExplicitAndTotalBoundDoesNotGrow() {
        PhoneStartupHistory history = new PhoneStartupHistory("aa-bb", 0);
        for (int i = 1; i <= 2000; i++) history.add(i % 10 == 0 ? "ancs-startup" : "routine",
                line("aa-bb", i, "ancs-startup", "event"), i);
        PhoneStartupHistory.Snapshot captured = history.snapshot();
        assertEquals(136, captured.milestoneEvictions);
        assertTrue(captured.lines.size() <= PhoneStartupHistory.MAX_LINES);
        assertEquals(captured.observed - captured.lines.size(), captured.omitted());
    }
    @Test public void startupWindowClosesOnceAndClearCannotReopenIt() {
        PhoneStartupHistory history = new PhoneStartupHistory("aa-bb", 100);
        assertTrue(history.add("session", line("aa-bb", 1, "session", "start"), 100));
        assertTrue(history.add("ancs-startup", line("aa-bb", 2, "ancs-startup", "boundary"), 120100));
        assertTrue(history.add("routine", line("aa-bb", 3, "routine", "late"), 120101));
        assertFalse(history.add("routine", line("aa-bb", 4, "routine", "later"), 200000));
        assertEquals(2, history.snapshot().observed);
        assertTrue(history.snapshot().closed);
        history.clear();
        assertTrue(history.snapshot().cleared);
        assertTrue(history.snapshot().lines.isEmpty());
        assertFalse(history.add("session", line("aa-bb", 5, "session", "no-reopen"), 200001));
    }
    @Test public void latestFourProcessStartsSurviveElapsedClockResetAndLiveReplacesSaved() {
        List<PhoneStartupHistory.Snapshot> saved = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            String session = "a" + i + "-bb";
            PhoneStartupHistory history = new PhoneStartupHistory(session, 0);
            history.add("session", line(session, 1, "session", "start"), 1);
            saved = PhoneStartupHistory.merge(saved, history.snapshot());
        }
        assertEquals(4, saved.size());
        assertEquals("a3-bb", saved.get(0).session);
        PhoneStartupHistory replacement = new PhoneStartupHistory("a6-bb", 0);
        replacement.add("session", line("a6-bb", 2, "session", "live"), 2);
        saved = PhoneStartupHistory.merge(saved, replacement.snapshot());
        assertEquals(4, saved.size());
        assertTrue(saved.get(3).lines.get(0).contains("live"));
    }
    @Test public void snapshotsAreImmutableAndClearDoesNotMutatePreviouslyQueuedData() {
        PhoneStartupHistory history = new PhoneStartupHistory("aa-bb", 0);
        history.add("session", line("aa-bb", 1, "session", "old"), 1);
        PhoneStartupHistory.Snapshot queued = history.snapshot();
        history.clear();
        history.add("ancs-startup", line("aa-bb", 2, "ancs-startup", "new"), 2);
        assertTrue(queued.lines.get(0).contains("old"));
        assertTrue(history.snapshot().lines.get(0).contains("new"));
        try { queued.lines.add("mutation"); fail("mutable snapshot"); }
        catch (UnsupportedOperationException expected) { }
    }
    @Test public void corruptMetadataCannotClaimFewerObservedRecordsOrNegativeDuration() {
        List<String> lines = Collections.singletonList(line("aa-bb", 1, "session", "record"));
        try {
            new PhoneStartupHistory.Snapshot("aa-bb", 0, 1, 0, 0, false, false, lines);
            fail("retained greater than observed");
        } catch (IllegalArgumentException expected) { }
        try {
            new PhoneStartupHistory.Snapshot("aa-bb", 20, 10, 1, 0, false, false, lines);
            fail("negative duration");
        } catch (IllegalArgumentException expected) { }
    }
    @Test public void startupRecordCapPreservesFramingEvenForLongComponentAndMarksTruncation() {
        String huge = new String(new char[2000]).replace('\0', '\u754c');
        String input = line("aa-bb", 1, huge, huge);
        String bounded = PhoneStartupHistory.boundedRecord(input);
        assertTrue(bounded.length() <= 768);
        assertTrue(bounded.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 768 * 3);
        assertTrue(bounded.contains("startup_truncated_chars="));
        assertEquals(1, PhoneJournalRecords.merge(Collections.singletonList(bounded), Collections.emptyList(), 1).lines.size());
    }
    @Test public void outOfOrderProducerTimestampCannotMoveLastObservedBackwards() {
        PhoneStartupHistory history = new PhoneStartupHistory("aa-bb", 0);
        history.add("session", line("aa-bb", 1, "session", "first"), 100);
        history.add("ancs-startup", line("aa-bb", 2, "ancs-startup", "later enqueue"), 50);
        assertEquals(100, history.snapshot().lastMs);
    }
    @Test public void firstReadyIsPinnedWithinMilestoneBudgetAcrossLater96EventTraceAndRoutineBurst() {
        PhoneStartupHistory history = new PhoneStartupHistory("aa-bb", 0);
        int sequence = 0;
        for (int i = 0; i < 200; i++) history.add("routine", line("aa-bb", ++sequence, "routine", "before"), sequence);
        for (int i = 1; i <= 96; i++) {
            String message = i == 20 ? "event=ROUTE_READY, first-ready-proof" : "event=CONTROLLER_RECONFIGURE, index=" + i;
            history.add("ancs-startup", line("aa-bb", ++sequence, "ancs-startup", message), sequence);
        }
        for (int i = 0; i < 1000; i++) history.add("routine", line("aa-bb", ++sequence, "routine", "after"), sequence);
        history.closeWindow();
        PhoneStartupHistory.Snapshot snapshot = history.snapshot();
        assertTrue(snapshot.lines.toString().contains("first-ready-proof"));
        assertTrue(snapshot.lines.size() <= 256);
        assertEquals(32, snapshot.milestoneEvictions);
        history.clear();
        assertFalse(history.snapshot().lines.toString().contains("first-ready-proof"));
    }
}
