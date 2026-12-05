/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class CompleteJournalFileTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private File file(String value) throws IOException {
        File file = temporary.newFile(); Files.write(file.toPath(), value.getBytes(StandardCharsets.UTF_8)); return file;
    }
    @Test public void repairedTornTailCannotGlueNewProcessRecord() throws Exception {
        File file = file("previous\npartial [s=");
        assertEquals("partial [s=".length(), CompleteJournalFile.repairTail(file));
        Files.write(file.toPath(), "new-session\n".getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
        assertEquals(Arrays.asList("previous", "new-session"), CompleteJournalFile.readComplete(file, 10).lines);
        assertEquals(0, CompleteJournalFile.repairTail(file));
    }
    @Test public void snapshotIgnoresPartialRecordThenNextReadSeesCompletion() throws Exception {
        File file = file("first\npart");
        CompleteJournalFile.ReadResult first = CompleteJournalFile.readComplete(file, 10);
        assertEquals(Collections.singletonList("first"), first.lines); assertEquals(4, first.partialTailBytes);
        Files.write(file.toPath(), "ial\n".getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
        assertEquals(Arrays.asList("first", "partial"), CompleteJournalFile.readComplete(file, 10).lines);
        assertEquals(Collections.singletonList("first"), first.lines); // Immutable captured boundary.
    }
    @Test public void firstEverTornRecordIsRemovedWithoutInventingContent() throws Exception {
        File file = file("only-partial");
        assertEquals(12, CompleteJournalFile.repairTail(file)); assertEquals(0, file.length());
    }
    @Test public void oversizedUnframedSuffixFailsWithoutDestroyingUnknownPrefix() throws Exception {
        byte[] bytes = new byte[70_000]; Arrays.fill(bytes, (byte) 'x');
        File file = temporary.newFile(); Files.write(file.toPath(), bytes);
        try { CompleteJournalFile.repairTail(file); fail("must not invent boundary"); }
        catch (IOException expected) { assertEquals("journal_tail_repair_limit", expected.getMessage()); }
        assertArrayEquals(bytes, Files.readAllBytes(file.toPath()));
    }
    @Test public void invalidUtf8AndOverlongRecordsAreSkippedAndCounted() throws Exception {
        File file = file("good\n");
        Files.write(file.toPath(), new byte[]{(byte) 0xc3, 0x28, '\n'}, StandardOpenOption.APPEND);
        byte[] longLine = new byte[CompleteJournalFile.MAX_RECORD_BYTES + 2]; Arrays.fill(longLine, (byte) 'x');
        longLine[longLine.length - 1] = '\n'; Files.write(file.toPath(), longLine, StandardOpenOption.APPEND);
        Files.write(file.toPath(), "last\n".getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
        CompleteJournalFile.ReadResult result = CompleteJournalFile.readComplete(file, 10);
        assertEquals(Arrays.asList("good", "last"), result.lines);
        assertEquals(1, result.malformedRecords); assertEquals(1, result.overlongRecords);
    }
    @Test public void retainedRecordsStayBoundedAndEvictionsExplicit() throws Exception {
        CompleteJournalFile.ReadResult result = CompleteJournalFile.readComplete(file("one\ntwo\nthree\n"), 2);
        assertEquals(Arrays.asList("two", "three"), result.lines); assertEquals(1, result.evictedLines);
    }
    @Test public void boundedWindowSkipsAnIncompleteLeadingRecord() throws Exception {
        File file = temporary.newFile();
        byte[] bytes = new byte[CompleteJournalFile.MAX_READ_BYTES + 50]; Arrays.fill(bytes, (byte) 'x');
        byte[] end = "\nvalid\n".getBytes(StandardCharsets.UTF_8);
        System.arraycopy(end, 0, bytes, bytes.length - end.length, end.length); Files.write(file.toPath(), bytes);
        CompleteJournalFile.ReadResult result = CompleteJournalFile.readComplete(file, 10);
        assertEquals(Collections.singletonList("valid"), result.lines);
        assertEquals(bytes.length - 6, result.windowSkippedBytes);
    }
    @Test public void concurrentCreatorWinningMkdirRaceStillProvidesValidDirectory() {
        File race = new File("synthetic-race") {
            private boolean exists;
            @Override public boolean isDirectory() { return exists; }
            @Override public boolean mkdirs() { exists = true; return false; }
        };
        assertTrue(CompleteJournalFile.ensureDirectory(race));
    }
    @Test public void genuineDirectoryFailureAndExistingRegularFileAreRejected() throws Exception {
        File failure = new File("synthetic-failure") {
            @Override public boolean isDirectory() { return false; }
            @Override public boolean mkdirs() { return false; }
        };
        assertFalse(CompleteJournalFile.ensureDirectory(failure));
        assertFalse(CompleteJournalFile.ensureDirectory(temporary.newFile()));
    }
}
