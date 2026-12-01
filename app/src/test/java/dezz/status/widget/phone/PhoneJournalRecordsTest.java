/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class PhoneJournalRecordsTest {
    private static String line(String session, int sequence, String detail) {
        return "2026-12-01 18:33:30.073  [s=" + session + " #" + sequence
                + " elapsed_ms=14624]  [ancs]  " + detail;
    }
    @Test public void damagedPreviousTailCannotDuplicateNewSessionHeaderAtEnd() {
        String header = line("dfa-391a", 1, "new-process");
        String glued = "2026-12-01 18:33:11.471  [s=" + header;
        String second = line("dfa-391a", 2, "next"), last = line("dfa-391a", 370, "latest");
        PhoneJournalRecords.MergeResult result = PhoneJournalRecords.merge(
                Arrays.asList(line("abc-123", 50, "previous"), glued, second, last),
                Arrays.asList(header, second, last), 1600);
        assertEquals(Arrays.asList(line("abc-123", 50, "previous"), header, second, last), result.lines);
        assertEquals(1, result.malformedRecords);
        assertEquals(2, result.duplicateRecords);
    }
    @Test public void sessionSequenceOrdersWithoutSortingWallClockAcrossReboot() {
        String earlierSession = line("aaa-100", 90, "earlier");
        String newSession2 = line("bbb-200", 2, "second").replace("2026-12-01", "2025-01-01");
        String newSession1 = line("bbb-200", 1, "first").replace("2026-12-01", "2025-01-01");
        assertEquals(Arrays.asList(earlierSession, newSession1, newSession2), PhoneJournalRecords.merge(
                Arrays.asList(earlierSession, newSession2), Collections.singletonList(newSession1), 10).lines);
    }
    @Test public void validLiveIdentityWinsOverDifferentSavedCopy() {
        PhoneJournalRecords.MergeResult result = PhoneJournalRecords.merge(
                Collections.singletonList(line("aaa-100", 1, "older-truncated")),
                Collections.singletonList(line("aaa-100", 1, "full-live")), 10);
        assertEquals(Collections.singletonList(line("aaa-100", 1, "full-live")), result.lines);
        assertEquals(1, result.conflictingRecords);
    }
    @Test public void malformedHeadersCannotMasqueradeAsLegacyRecords() {
        List<String> bad = Arrays.asList(line("aaa-100", 0, "zero"), line("INVALID", 1, "bad"),
                line("aaa-100", 1, "nul\0bad"), line("aaa-100", 1, "newline\nbad"),
                line("aaa-100", 1, "overflow").replace("#1", "#99999999999999999999999999"));
        PhoneJournalRecords.MergeResult result = PhoneJournalRecords.merge(bad, Collections.emptyList(), 10);
        assertTrue(result.lines.isEmpty()); assertEquals(5, result.malformedRecords);
    }
    @Test public void clearMarkerAndLegacyHistoryRemainReadable() {
        String legacy = "2026-11-01 12:00:00.001  [state]  historical";
        String clear = line("aaa-100", 4, "cleared").replace(" elapsed_ms=14624", "");
        assertEquals(Arrays.asList(legacy, clear), PhoneJournalRecords.merge(
                Arrays.asList(legacy, clear), Collections.singletonList(clear), 10).lines);
    }
    @Test public void limitAppliedAfterMergeDoesNotKeepDuplicatedOldHeader() {
        assertEquals(Arrays.asList(line("aaa-100", 2, "second"), line("aaa-100", 3, "third")),
                PhoneJournalRecords.merge(Arrays.asList(line("aaa-100", 2, "second"), line("aaa-100", 3, "third")),
                        Collections.singletonList(line("aaa-100", 1, "header")), 2).lines);
    }
}
