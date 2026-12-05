/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class PhoneStartupHistoryTest {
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
}
