/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import dezz.status.widget.diagnostics.DiagnosticBundle;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.After;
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
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipFile;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class PhoneStartupExportTest {
    private Context context;
    @Before public void prepare() throws Exception {
        context = RuntimeEnvironment.getApplication();
        isolateStartupProcess();
        PhoneConnectionJournal.initialize(context);
        PhoneConnectionJournal.clear();
        flush();
    }
    @After public void cleanUp() throws Exception {
        PhoneConnectionJournal.initialize(context);
        PhoneConnectionJournal.clear();
        flush();
        stopStartupFixture();
    }

    /** Robolectric resets clocks/Context but keeps application statics and Java executors. */
    private static void stopStartupFixture() throws Exception {
        Object lock = field("LOCK").get(null);
        synchronized (lock) {
            Object policy = field("STARTUP_POLICY").get(null);
            instanceField(policy, "armed").setBoolean(policy, false);
            instanceField(policy, "readyPending").setBoolean(policy, false);
            instanceField(policy, "clearPending").setBoolean(policy, false);
            Object history = field("STARTUP").get(null);
            instanceField(history, "closed").setBoolean(history, true);
            Field ticket = field("startupScheduleGeneration");
            ticket.setLong(null, ticket.getLong(null) + 1);
            Field generation = field("clearGeneration");
            generation.setLong(null, generation.getLong(null) + 1);
            java.util.concurrent.Future<?> future = (java.util.concurrent.Future<?>) field("startupFuture").get(null);
            if (future != null) future.cancel(false);
            field("startupFuture").set(null, null);
            field("startupWriteScheduled").setBoolean(null, false);
        }
        for (String name : new String[]{"STARTUP_WRITER", "WRITER", "INCIDENT_WRITER"})
            ((ExecutorService) field(name).get(null)).submit(() -> {}).get(5, TimeUnit.SECONDS);
    }

    private static void isolateStartupProcess() throws Exception {
        stopStartupFixture();
        synchronized (field("LOCK").get(null)) {
            long now = android.os.SystemClock.elapsedRealtime();
            PhoneStartupHistory history = (PhoneStartupHistory) field("STARTUP").get(null);
            history.clear();
            instanceField(history, "startedMs").setLong(history, now);
            instanceField(history, "lastMs").setLong(history, now);
            instanceField(history, "closed").setBoolean(history, false);
            instanceField(history, "cleared").setBoolean(history, false);
            Object policy = field("STARTUP_POLICY").get(null);
            instanceField(policy, "startedMs").setLong(policy, now);
            instanceField(policy, "nextCheckpoint").setInt(policy, 0);
            instanceField(policy, "automaticAttempts").setInt(policy, 0);
            instanceField(policy, "readyRequested").setBoolean(policy, false);
            field("startupRevision").setLong(null, 0);
            field("startupWrittenRevision").setLong(null, 0);
            field("startupWriterRunning").setBoolean(null, false);
            field("loaded").setBoolean(null, false);
            for (Field counter : PhoneConnectionJournal.class.getDeclaredFields()) {
                if (counter.getName().startsWith("startup") && counter.getType() == java.util.concurrent.atomic.AtomicLong.class) {
                    counter.setAccessible(true);
                    ((java.util.concurrent.atomic.AtomicLong) counter.get(null)).set(0);
                }
            }
        }
    }

    private static Field field(String name) throws Exception {
        Field result = PhoneConnectionJournal.class.getDeclaredField(name);
        result.setAccessible(true); return result;
    }
    private static Field instanceField(Object owner, String name) throws Exception {
        Field result = owner.getClass().getDeclaredField(name);
        result.setAccessible(true); return result;
    }

    @Test public void startupAndReadySurviveOrdinaryTailEvictionAndExportHasHashAndLimits() throws Exception {
        PhoneConnectionJournal.append("ancs-startup", "stage=process_application_create token=private-token");
        for (int i = 0; i < 200; i++) PhoneConnectionJournal.append("routine", "before-ready-" + i);
        PhoneConnectionJournal.append("ancs-startup", "event=ROUTE_READY, mono_ms=20 peer=12:34:56:78:90:AB");
        for (int i = 0; i < 1700; i++) PhoneConnectionJournal.append("routine", "after-ready-" + i);
        flush();
        assertFalse(PhoneConnectionJournal.tailText(1600).contains("event=ROUTE_READY, mono_ms=20"));
        String startup = PhoneConnectionJournal.startupText();
        assertTrue(startup.contains("stage=process_application_create"));
        assertTrue(startup.contains("event=ROUTE_READY, mono_ms=20"));
        assertTrue(startup.contains("omitted_middle="));
        assertFalse(startup.contains("private-token"));
        assertFalse(startup.contains("12:34:56:78:90:AB"));
        try (ZipFile zip = new ZipFile(DiagnosticBundle.create(context))) {
            byte[] bytes = zip.getInputStream(zip.getEntry("phone-startup.txt")).readAllBytes();
            JSONObject manifest = new JSONObject(new String(zip.getInputStream(zip.getEntry("manifest.json")).readAllBytes(), StandardCharsets.UTF_8));
            assertTrue(manifest.getString("phone_startup_retention").contains("not complete history"));
            StringBuilder hash = new StringBuilder();
            for (byte b : java.security.MessageDigest.getInstance("SHA-256").digest(bytes)) hash.append(String.format("%02x", b & 255));
            assertTrue(manifest.toString().contains(hash));
        }
    }

    @Test public void blockedWriterDoesNotBlockProducerAndClearRemovesQueuedPreClearSnapshot() throws Exception {
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        writer().execute(() -> { started.countDown(); await(release); });
        assertTrue(started.await(2, TimeUnit.SECONDS));
        ExecutorService producer = Executors.newSingleThreadExecutor();
        try {
            producer.submit(() -> {
                PhoneConnectionJournal.append("ancs-startup", "before-clear-secret");
                PhoneConnectionJournal.clear();
                PhoneConnectionJournal.append("ancs-startup", "after-clear-evidence");
            }).get(2, TimeUnit.SECONDS);
            String exported = PhoneConnectionJournal.startupText();
            assertFalse(exported.contains("before-clear-secret"));
            assertTrue(exported.contains("after-clear-evidence"));
            assertTrue(exported.contains("startup_pending=true"));
        } finally { release.countDown(); producer.shutdownNow(); }
        flush();
        String persisted = new String(Files.readAllBytes(file().toPath()), StandardCharsets.UTF_8);
        assertFalse(persisted.contains("before-clear-secret"));
        assertTrue(persisted.contains("after-clear-evidence"));
        assertTrue(PhoneConnectionJournal.writerState().contains("startup_pending=false"));
    }

    @Test public void previousProcessCompleteRecordsSurvivePartialSuffixWithExplicitQuality() throws Exception {
        String previous = header("aa-bb", 2)
                + record("aa-bb", 1, "old-version-process-start") + '\n'
                + record("aa-bb", 2, "old-version-ready") + '\n';
        Files.write(file().toPath(), (previous + "unfinished-private-tail").getBytes(StandardCharsets.UTF_8));
        allowDiskHistory();
        String exported = PhoneConnectionJournal.startupText();
        assertTrue(exported.contains("old-version-process-start"));
        assertTrue(exported.contains("old-version-ready"));
        assertFalse(exported.contains("unfinished-private-tail"));
        assertFalse(PhoneConnectionJournal.writerState().contains("startup_partial_tail_bytes_observed=0,"));
        PhoneConnectionJournal.append("ancs-startup", "new-version-process-start");
        flush();
        String persisted = new String(Files.readAllBytes(file().toPath()), StandardCharsets.UTF_8);
        assertTrue(persisted.contains("old-version-process-start"));
        assertTrue(persisted.contains("new-version-process-start"));
        assertFalse(persisted.contains("unfinished-private-tail"));
    }

    @Test public void clearDuringDiskReadCannotResurrectPreviousProcessInExport() throws Exception {
        Files.write(file().toPath(), (header("aa-bb", 1) + record("aa-bb", 1, "old-generation-evidence") + '\n').getBytes(StandardCharsets.UTF_8));
        allowDiskHistory();
        CountDownLatch reading = new CountDownLatch(1), release = new CountDownLatch(1);
        Context wrapper = new ContextWrapper(context) {
            @Override public Context getApplicationContext() { return this; }
            @Override public File getFilesDir() {
                if (Thread.currentThread().getName().equals("startup-export-test")) { reading.countDown(); await(release); }
                return context.getFilesDir();
            }
        };
        PhoneConnectionJournal.initialize(wrapper);
        ExecutorService reader = Executors.newSingleThreadExecutor(task -> new Thread(task, "startup-export-test"));
        try {
            java.util.concurrent.Future<String> result = reader.submit(PhoneConnectionJournal::startupText);
            assertTrue(reading.await(2, TimeUnit.SECONDS));
            PhoneConnectionJournal.clear();
            PhoneConnectionJournal.append("ancs-startup", "new-generation-evidence");
            release.countDown();
            String exported = result.get(2, TimeUnit.SECONDS);
            assertFalse(exported.contains("old-generation-evidence"));
            assertTrue(exported.contains("new-generation-evidence"));
        } finally {
            release.countDown(); reader.shutdownNow(); PhoneConnectionJournal.initialize(context);
        }
        flush();
    }

    @Test public void clearWhileWriterResolvesFileDiscardsStaleCommitAndDrainsImmediately() throws Exception {
        CountDownLatch writing = new CountDownLatch(1), release = new CountDownLatch(1);
        java.util.concurrent.atomic.AtomicBoolean first = new java.util.concurrent.atomic.AtomicBoolean(true);
        Context wrapper = new ContextWrapper(context) {
            @Override public Context getApplicationContext() { return this; }
            @Override public File getFilesDir() {
                if (Thread.currentThread().getName().equals("NatroPhoneStartup") && first.compareAndSet(true, false)) {
                    writing.countDown(); await(release);
                }
                return context.getFilesDir();
            }
        };
        PhoneConnectionJournal.initialize(wrapper);
        try {
            PhoneConnectionJournal.append("ancs-startup", "old-active-writer-evidence");
            requestSnapshot();
            assertTrue(writing.await(3, TimeUnit.SECONDS));
            PhoneConnectionJournal.clear();
            PhoneConnectionJournal.append("ancs-startup", "new-after-active-clear");
            release.countDown();
            flush();
            assertFalse(new String(Files.readAllBytes(file().toPath()), StandardCharsets.UTF_8).contains("old-active-writer-evidence"));
            assertTrue(new String(Files.readAllBytes(file().toPath()), StandardCharsets.UTF_8).contains("new-after-active-clear"));
            assertFalse(PhoneConnectionJournal.writerState().contains("startup_stale_writes_discarded=0,"));
        } finally { release.countDown(); PhoneConnectionJournal.initialize(context); }
    }

    @Test public void shortProcessPersistsAtOneAndThreeSecondsThenFirstReadyIsUrgentOnce() throws Exception {
        PhoneConnectionJournal.append("ancs-startup", "event=APPLICATION_CREATED, short-first");
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(1000));
        writer().schedule(() -> {}, 1100, TimeUnit.MILLISECONDS).get(5, TimeUnit.SECONDS);
        assertTrue(new String(Files.readAllBytes(file().toPath()), StandardCharsets.UTF_8).contains("short-first"));
        PhoneConnectionJournal.append("ancs-startup", "event=RECEIVER_RUNNING, short-second");
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(2000));
        writer().schedule(() -> {}, 2100, TimeUnit.MILLISECONDS).get(5, TimeUnit.SECONDS);
        assertTrue(new String(Files.readAllBytes(file().toPath()), StandardCharsets.UTF_8).contains("short-second"));
        assertTrue(PhoneConnectionJournal.writerState().contains("startup_automatic_attempts=2,"));
        PhoneConnectionJournal.append("ancs-startup", "event=ROUTE_READY, before-early-reboot");
        awaitPersisted();
        assertTrue(new String(Files.readAllBytes(file().toPath()), StandardCharsets.UTF_8).contains("before-early-reboot"));
        assertTrue(PhoneConnectionJournal.writerState().contains("startup_automatic_attempts=3,"));
        for (int i = 0; i < 100; i++) PhoneConnectionJournal.append("ancs-startup", "event=ROUTE_READY, repeated=" + i);
        writer().submit(() -> {}).get(3, TimeUnit.SECONDS);
        assertTrue(PhoneConnectionJournal.writerState().contains("startup_automatic_attempts=3,"));
        assertTrue(PhoneConnectionJournal.writerState().contains("startup_pending=true"));
    }

    @Test public void directoryRaceAcceptsAnotherWriterWinnerButStillReportsActualFailure() throws Exception {
        java.lang.reflect.Method ensure = PhoneConnectionJournal.class.getDeclaredMethod("ensureJournalDirectory", File.class, String.class);
        ensure.setAccessible(true);
        File concurrentWinner = new File("synthetic-directory") {
            private boolean createdByOtherWriter;
            @Override public boolean isDirectory() { return createdByOtherWriter; }
            @Override public boolean mkdirs() { createdByOtherWriter = true; return false; }
        };
        ensure.invoke(null, concurrentWinner, "must-not-fail-race");
        assertTrue(concurrentWinner.isDirectory());
        File realFailure = new File("synthetic-failure") {
            @Override public boolean isDirectory() { return false; }
            @Override public boolean mkdirs() { return false; }
        };
        try { ensure.invoke(null, realFailure, "real-directory-failure"); fail("real failure was ignored"); }
        catch (java.lang.reflect.InvocationTargetException expected) {
            assertTrue(expected.getCause() instanceof java.io.IOException);
            assertEquals("real-directory-failure", expected.getCause().getMessage());
        }
    }

    @Test public void fixtureResetsPriorExpiredWindowAndSpentReadyBudgetWithoutChangingProductionClear() throws Exception {
        PhoneConnectionJournal.append("ancs-startup", "event=ROUTE_READY, previous-process");
        awaitPersisted();
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(121000));
        PhoneConnectionJournal.append("routine", "close-previous-window");
        flush();
        PhoneConnectionJournal.clear();
        flush();
        PhoneConnectionJournal.append("ancs-startup", "production-clear-does-not-reopen");
        assertFalse(PhoneConnectionJournal.startupText().contains("production-clear-does-not-reopen"));

        isolateStartupProcess();
        PhoneConnectionJournal.initialize(context);
        PhoneConnectionJournal.clear();
        flush();
        PhoneConnectionJournal.append("ancs-startup", "event=ROUTE_READY, isolated-new-process");
        awaitPersisted();
        assertTrue(new String(Files.readAllBytes(file().toPath()), StandardCharsets.UTF_8).contains("isolated-new-process"));
        assertTrue(PhoneConnectionJournal.writerState().contains("startup_automatic_attempts=1,"));
    }

    private File file() { return new File(context.getFilesDir(), "diagnostics/phone-connection-startup.log"); }
    private static void allowDiskHistory() throws Exception {
        Field field = PhoneConnectionJournal.class.getDeclaredField("historyClearedInProcess");
        field.setAccessible(true); field.setBoolean(null, false);
    }
    private static ScheduledExecutorService writer() throws Exception {
        Field field = PhoneConnectionJournal.class.getDeclaredField("STARTUP_WRITER");
        field.setAccessible(true); return (ScheduledExecutorService) field.get(null);
    }
    private static void flush() throws Exception {
        requestSnapshot();
        awaitPersisted();
    }
    private static void requestSnapshot() throws Exception {
        // Exercise the actual serialized persistence adapter independently of its finite timer policy.
        // Pure policy tests cover the seven automatic deadlines; separate integration tests below
        // verify real early deadlines/first READY without this forced test-only flush.
        Field field = PhoneConnectionJournal.class.getDeclaredField("STARTUP_POLICY");
        field.setAccessible(true);
        Field lockField = PhoneConnectionJournal.class.getDeclaredField("LOCK");
        lockField.setAccessible(true);
        synchronized (lockField.get(null)) { ((PhoneStartupWritePolicy) field.get(null)).clear(); }
        java.lang.reflect.Method schedule = PhoneConnectionJournal.class.getDeclaredMethod("scheduleStartupWrite");
        schedule.setAccessible(true); schedule.invoke(null);
    }
    private static void awaitPersisted() throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        do {
            writer().schedule(() -> {}, 10, TimeUnit.MILLISECONDS).get(5, TimeUnit.SECONDS);
            if (PhoneConnectionJournal.writerState().contains("startup_pending=false")) return;
        } while (System.nanoTime() < deadline);
        fail("startup persistence did not complete: " + PhoneConnectionJournal.writerState());
    }
    private static void await(CountDownLatch latch) {
        try { latch.await(5, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
    private static String record(String session, int seq, String text) {
        return "2026-12-05 12:00:00.000  [s=" + session + " #" + seq + " elapsed_ms=" + seq + "]  [session]  " + text;
    }
    private static String header(String session, int retained) throws Exception {
        return new JSONObject().put("startup_schema", 1).put("session", session).put("started_ms", 0)
                .put("last_ms", 30).put("observed", retained).put("milestone_evicted", 0)
                .put("closed", true).put("cleared", false).put("retained", retained) + "\n";
    }
}
