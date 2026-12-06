/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipFile;
import dezz.status.widget.diagnostics.DiagnosticBundle;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class PhoneConnectionJournalIncidentTest {
    private Context context;
    @Before public void prepare() throws Exception {
        context = RuntimeEnvironment.getApplication();
        PhoneConnectionJournal.initialize(context);
        PhoneConnectionJournal.clear();
        flush();
    }

    @Test public void independentSnapshotSurvivesRoutineRotationAndFiltersSensitiveContent() throws Exception {
        PhoneConnectionJournal.append("ancs-state", "unique-before-failure peer=12:34:56:78:90:AB token=private-token");
        PhoneConnectionJournal.append("ancs-state", "title=private-notification");
        PhoneConnectionJournal.captureIncident("gatt_error=133");
        for (int i = 0; i < 1700; i++) PhoneConnectionJournal.append("routine", "after-" + i);
        flush();
        assertFalse(PhoneConnectionJournal.tailText(1600).contains("unique-before-failure"));
        String incidents = PhoneConnectionJournal.incidentText();
        assertTrue(incidents.contains("unique-before-failure"));
        assertFalse(incidents.contains("12:34:56:78:90:AB"));
        assertFalse(incidents.contains("private-token"));
        assertFalse(incidents.contains("private-notification"));
        assertTrue(PhoneConnectionJournal.writerState().contains("memory_evicted="));
        File bundle = DiagnosticBundle.create(context);
        assertNotNull(bundle);
        try (ZipFile zip = new ZipFile(bundle)) { assertNotNull(zip.getEntry("phone-incidents.txt")); }
    }

    @Test public void blockedDiskWriterCannotBlockCaptureAndQueuedClearWins() throws Exception {
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        executor("INCIDENT_WRITER").execute(() -> {
            started.countDown();
            try { release.await(5, TimeUnit.SECONDS); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        });
        assertTrue(started.await(2, TimeUnit.SECONDS));
        ExecutorService producer = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            producer.submit(() -> {
                PhoneConnectionJournal.append("ancs", "old-incident-data");
                PhoneConnectionJournal.captureIncident("old-failure");
                PhoneConnectionJournal.clear();
                PhoneConnectionJournal.append("ancs", "new-incident-data");
                PhoneConnectionJournal.captureIncident("new-failure");
            }).get(2, TimeUnit.SECONDS);
            String exported = PhoneConnectionJournal.incidentText();
            assertTrue(exported.contains("new-incident-data"));
            assertFalse(exported.contains("old-incident-data"));
        } finally { release.countDown(); producer.shutdownNow(); }
        flush();
        String persisted = new String(Files.readAllBytes(incidentFile().toPath()), StandardCharsets.UTF_8);
        assertTrue(persisted.contains("new-incident-data"));
        assertFalse(persisted.contains("old-incident-data"));
    }

    @Test public void newProcessSnapshotMergesSavedFailureAndReadErrorIsExplicit() throws Exception {
        PhoneConnectionJournal.append("ancs", "previous-process-evidence");
        PhoneConnectionJournal.captureIncident("previous-process-failure");
        flush();
        // Simulate only the in-memory reset of a new process; preserve its archive on disk.
        Field incidentsField = PhoneConnectionJournal.class.getDeclaredField("INCIDENTS");
        incidentsField.setAccessible(true);
        ((PhoneIncidentBuffer) incidentsField.get(null)).clear();
        Field cleared = PhoneConnectionJournal.class.getDeclaredField("historyClearedInProcess");
        cleared.setAccessible(true); cleared.setBoolean(null, false);
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(31));
        PhoneConnectionJournal.append("ancs", "new-process-evidence");
        PhoneConnectionJournal.captureIncident("new-process-failure");
        flush();
        String persisted = new String(Files.readAllBytes(incidentFile().toPath()), StandardCharsets.UTF_8);
        assertTrue(persisted.contains("previous-process-failure"));
        assertTrue(persisted.contains("new-process-failure"));
        Files.write(incidentFile().toPath(), (persisted + "broken trailing record\n").getBytes(StandardCharsets.UTF_8));
        String exported = PhoneConnectionJournal.incidentText();
        assertTrue(exported.contains("previous-process-evidence"));
        assertTrue(exported.contains("incident_read_failures=1"));
    }

    @Test public void numericDeliveryCorrelationSurvivesPrivacyFilter() throws Exception {
        PhoneConnectionJournal.append("ancs-delivery", "delivery_id=42+1600000000000 stage=queued token=private-token password=private-password");
        PhoneConnectionJournal.append("ancs-delivery", "title=private-title");
        flush();
        String text = PhoneConnectionJournal.tailText(100);
        assertTrue(text.contains("delivery_id=42+1600000000000"));
        assertFalse(text.contains("private-token"));
        assertFalse(text.contains("private-password"));
        assertFalse(text.contains("private-title"));
    }

    @Test public void boundedJournalRecordsExplicitTruncation() throws Exception {
        PhoneConnectionJournal.append("ancs", "detail=" + new String(new char[2400]).replace('\0', 'x'));
        flush();
        assertTrue(PhoneConnectionJournal.tailText(100).contains("[journal_truncated_chars="));
    }

    @Test public void storageRuntimeFailureReleasesWriterAndCaptureRemainsFailOpen() throws Exception {
        PhoneConnectionJournal.initialize(unavailableStorage());
        try {
            String beforeWrite = PhoneConnectionJournal.writerState();
            PhoneConnectionJournal.captureIncident("storage-unavailable");
            flush();
            String afterWrite = PhoneConnectionJournal.writerState();
            assertTrue(afterWrite, afterWrite.contains("incident_writer_scheduled=false"));
            assertCounterIncrement("incident_write_failures", beforeWrite, afterWrite);
            PhoneConnectionJournal.captureIncident(null);
            assertCounterIncrement("incident_capture_failures", afterWrite, PhoneConnectionJournal.writerState());
        } finally { PhoneConnectionJournal.initialize(context); }
        PhoneConnectionJournal.clear();
        PhoneConnectionJournal.append("ancs", "writer-recovered");
        PhoneConnectionJournal.captureIncident("storage-recovered");
        flush();
        String persisted = new String(Files.readAllBytes(incidentFile().toPath()), StandardCharsets.UTF_8);
        assertTrue(persisted.contains("writer-recovered"));
        assertTrue(PhoneConnectionJournal.writerState().contains("incident_pending=false"));
    }

    @Test public void repeatedStorageFailureAdvancesLifetimeCounterFromNonzeroBaseline() throws Exception {
        PhoneConnectionJournal.initialize(unavailableStorage());
        try {
            String before = PhoneConnectionJournal.writerState();
            PhoneConnectionJournal.captureIncident("first-storage-failure");
            flush();
            String first = PhoneConnectionJournal.writerState();
            assertCounterIncrement("incident_write_failures", before, first);
            assertTrue(first, counter(first, "incident_write_failures") > 0);
            assertTrue(first, first.contains("incident_writer_scheduled=false"));

            // The writer counter is process-lifetime state: no clear/reset between failures.
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(31));
            PhoneConnectionJournal.captureIncident("second-storage-failure");
            flush();
            String second = PhoneConnectionJournal.writerState();
            assertCounterIncrement("incident_write_failures", first, second);
            assertTrue(second, second.contains("incident_writer_scheduled=false"));
        } finally {
            PhoneConnectionJournal.initialize(context);
            PhoneConnectionJournal.clear();
            flush();
        }
    }

    @Test public void ordinaryStorageFailureKeepsBoundedSafeCauseAndWriterRecovers() throws Exception {
        String before = PhoneConnectionJournal.writerState();
        PhoneConnectionJournal.initialize(unavailableStorage());
        try {
            PhoneConnectionJournal.append("ancs", "storage-failure-evidence");
            flush();
            String failed = PhoneConnectionJournal.writerState();
            assertCounterIncrement("disk_failures", before, failed);
            assertTrue(failed, failed.contains("disk_last_failure={operation=resolve_path, type=IllegalStateException, elapsed_ms="));
            assertFalse(failed.contains("fixture-storage"));
            assertEquals(counter(before, "sink_errors"), counter(failed, "sink_errors"));
            assertTrue(failed, failed.contains("pending=0,"));
        } finally { PhoneConnectionJournal.initialize(context); }
        PhoneConnectionJournal.append("ancs", "ordinary-storage-recovered");
        flush();
        String saved = new String(Files.readAllBytes(phoneFile().toPath()), StandardCharsets.UTF_8);
        assertTrue(saved.contains("ordinary-storage-recovered"));
    }

    @Test public void ordinaryWriterRepairsTornPreviousProcessTailBeforeAppend() throws Exception {
        File file = phoneFile();
        String previous = "2026-12-01 18:00:00.000  [s=aa-bb #1 elapsed_ms=1]  [session]  saved-process\n";
        Files.write(file.toPath(), (previous + "2026-12-01 18:33:11.471  [s=").getBytes(StandardCharsets.UTF_8));
        PhoneConnectionJournal.append("ancs", "after-restart-evidence");
        flush();
        String saved = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        assertTrue(saved.startsWith(previous)); assertTrue(saved.endsWith("\n"));
        assertTrue(saved.contains("after-restart-evidence")); assertFalse(saved.contains("18:33:11.471"));
        assertFalse(PhoneConnectionJournal.writerState().contains("repaired_tail_bytes=0,"));
    }

    @Test public void exportingWhileOrdinaryWriterIsBlockedOmitsPartialDiskAndKeepsLiveRecord() throws Exception {
        File file = phoneFile();
        Files.write(file.toPath(), ("2026-12-01 18:00:00.000  [s=aa-bb #1 elapsed_ms=1]  [session]  saved-process\n"
                + "unfinished-private-tail").getBytes(StandardCharsets.UTF_8));
        Field cleared = PhoneConnectionJournal.class.getDeclaredField("historyClearedInProcess");
        cleared.setAccessible(true); cleared.setBoolean(null, false);
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        executor("WRITER").execute(() -> {
            started.countDown();
            try { release.await(5, TimeUnit.SECONDS); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        });
        assertTrue(started.await(2, TimeUnit.SECONDS));
        try {
            PhoneConnectionJournal.append("ancs", "pending-live-evidence");
            String exported = PhoneConnectionJournal.tailText(100);
            assertTrue(exported.contains("saved-process")); assertTrue(exported.contains("pending-live-evidence"));
            assertFalse(exported.contains("unfinished-private-tail"));
            assertFalse(PhoneConnectionJournal.writerState().contains("read_partial_tail_bytes_observed=0,"));
        } finally { release.countDown(); }
        flush();
    }

    @Test public void queuedOrdinaryClearCannotResurrectPreClearRecords() throws Exception {
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        executor("WRITER").execute(() -> {
            started.countDown();
            try { release.await(5, TimeUnit.SECONDS); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        });
        assertTrue(started.await(2, TimeUnit.SECONDS));
        try {
            PhoneConnectionJournal.append("ancs", "before-ordinary-clear");
            PhoneConnectionJournal.clear();
            PhoneConnectionJournal.append("ancs", "after-ordinary-clear");
            String exported = PhoneConnectionJournal.tailText(100);
            assertFalse(exported.contains("before-ordinary-clear")); assertTrue(exported.contains("after-ordinary-clear"));
        } finally { release.countDown(); }
        flush();
        String saved = new String(Files.readAllBytes(phoneFile().toPath()), StandardCharsets.UTF_8);
        assertFalse(saved.contains("before-ordinary-clear")); assertTrue(saved.contains("after-ordinary-clear"));
    }

    private File phoneFile() { return new File(context.getFilesDir(), "diagnostics/phone-connection.log"); }
    private File incidentFile() { return new File(context.getFilesDir(), "diagnostics/phone-connection-incidents.log"); }
    private Context unavailableStorage() {
        return new ContextWrapper(context) {
            @Override public Context getApplicationContext() { return this; }
            @Override public File getFilesDir() { throw new IllegalStateException("fixture-storage"); }
        };
    }
    private static long counter(String state, String name) {
        java.util.regex.Matcher value = java.util.regex.Pattern.compile(
                "(?:^|,\\s*)" + java.util.regex.Pattern.quote(name) + "=([0-9]+)(?=,|$)").matcher(state);
        assertTrue("Missing numeric counter " + name + " in " + state, value.find());
        return Long.parseLong(value.group(1));
    }
    private static void assertCounterIncrement(String name, String before, String after) {
        assertEquals(name + " before={" + before + "} after={" + after + "}",
                counter(before, name) + 1, counter(after, name));
    }
    private static ExecutorService executor(String name) throws Exception {
        Field field = PhoneConnectionJournal.class.getDeclaredField(name); field.setAccessible(true);
        return (ExecutorService) field.get(null);
    }
    private static void flush() throws Exception {
        executor("WRITER").submit(() -> {}).get(5, TimeUnit.SECONDS);
        executor("INCIDENT_WRITER").submit(() -> {}).get(5, TimeUnit.SECONDS);
    }
}
