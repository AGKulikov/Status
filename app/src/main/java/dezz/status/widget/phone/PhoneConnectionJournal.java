/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget.phone;

import android.content.Context;
import android.os.Build;
import android.os.Process;
import android.os.SystemClock;

import androidx.annotation.NonNull;

import dezz.status.widget.BuildConfig;
import dezz.status.widget.diagnostics.CompleteJournalFile;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Always-on, privacy-filtered, bounded phone-connection journal.
 *
 * <p>This is separate from the opt-in full diagnostic journal: a user must be able to see the
 * events that explain a failed BLE/ANCS reconnect even after the process was replaced. It stores
 * connection state only, never notification content.</p>
 */
public final class PhoneConnectionJournal {
    private static final Object LOCK = new Object();
    private static final int MAX_LINES = 1_600;
    private static final long COMPACT_AT_BYTES = 2_000_000L;
    private static final String SESSION = Integer.toHexString(Process.myPid()) + "-"
            + Long.toHexString(SystemClock.elapsedRealtime());
    private static final AtomicLong SEQUENCE = new AtomicLong();
    private static final Pattern MAC = Pattern.compile(
            "(?i)\\b(?:[0-9a-f]{2}:){5}[0-9a-f]{2}\\b");
    private static final Pattern SECRET = Pattern.compile(
            "(?i)(token|password|passwd|secret|authorization|bearer|key)"
                    + "\\s*[:=]\\s*[^\\s,;]+");
    private static final Pattern NOTIFICATION_CONTENT = Pattern.compile(
            "(?i)(notification attributes:).*|"
                    + "(app displayname:).*|"
                    + "(?:^|\\s)(?:title|message|body|sender)\\s*=.*");
    private static final Pattern RAW_PROTOCOL_FIELD = Pattern.compile(
            "(?i)\\s+(payload|hex|ascii|bytes|value)\\s*=.*");
    private static final ArrayDeque<String> LINES = new ArrayDeque<>(MAX_LINES);
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "NatroPhoneJournal");
        thread.setDaemon(true);
        return thread;
    });
    private static final JournalWriteQueue WRITE_QUEUE = new JournalWriteQueue(
            MAX_LINES, WRITER::execute, PhoneConnectionJournal::writeOperations, false);
    private static final PhoneIncidentBuffer INCIDENTS = new PhoneIncidentBuffer();
    private static final long STARTUP_STARTED_MS = SystemClock.elapsedRealtime();
    private static final PhoneStartupHistory STARTUP = new PhoneStartupHistory(SESSION, STARTUP_STARTED_MS);
    private static final PhoneStartupWritePolicy STARTUP_POLICY = new PhoneStartupWritePolicy(STARTUP_STARTED_MS);
    private static final ScheduledExecutorService STARTUP_WRITER = startupExecutor();
    private static ScheduledFuture<?> startupFuture;
    private static long startupScheduleGeneration;
    private static boolean startupWriteScheduled, startupWriterRunning;
    private static long startupRevision, startupWrittenRevision;
    private static final AtomicLong startupWriteFailures = new AtomicLong();
    private static final AtomicLong longestAppendLockMs = new AtomicLong();
    private static final AtomicLong longestAppendFormatMs = new AtomicLong();
    private static final AtomicLong longestAppendTimerMs = new AtomicLong();
    private static final AtomicLong startupReadFailures = new AtomicLong();
    private static final AtomicLong startupPartialTailBytes = new AtomicLong();
    private static final AtomicLong startupInvalidRecords = new AtomicLong();
    private static final AtomicLong startupReadEvictions = new AtomicLong();
    private static final AtomicLong startupStaleWrites = new AtomicLong();
    private static final AtomicLong startupSessionRotations = new AtomicLong();
    private static final ExecutorService INCIDENT_WRITER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "NatroPhoneIncident");
        thread.setDaemon(true);
        return thread;
    });
    // One coalesced drain, independent from ordinary journal traffic. Never enqueue one task
    // per Bluetooth event; snapshots are immutable and bounded by PhoneIncidentBuffer.
    private static boolean incidentWriteScheduled;
    private static long incidentRevision, incidentWrittenRevision;
    private static final AtomicLong incidentWriteFailures = new AtomicLong();
    private static final AtomicLong incidentReadFailures = new AtomicLong();
    private static final AtomicLong incidentCaptureFailures = new AtomicLong();
    private static final AtomicLong memoryEvictions = new AtomicLong();
    private static final AtomicLong compactions = new AtomicLong();
    private static final AtomicLong compactedLines = new AtomicLong();

    private static Context appContext;
    private static boolean loaded;
    private static boolean historyClearedInProcess;
    private static long revision;
    private static long clearGeneration;
    private static final AtomicLong repairedTailBytes = new AtomicLong();
    private static final AtomicLong tailRepairFailures = new AtomicLong();
    // Read counters are observations, not unique losses: exporting a still-partial tail twice
    // may observe it twice. Persistent repair counts are separate from these reader counters.
    private static final AtomicLong readPartialTailBytes = new AtomicLong();
    private static final AtomicLong readWindowSkippedBytes = new AtomicLong();
    private static final AtomicLong readMalformedRecords = new AtomicLong();
    private static final AtomicLong readOverlongRecords = new AtomicLong();
    private static final AtomicLong readEvictedLines = new AtomicLong();
    private static final AtomicLong mergeMalformedRecords = new AtomicLong();
    private static final AtomicLong mergeDuplicateRecords = new AtomicLong();
    private static final AtomicLong mergeConflictingRecords = new AtomicLong();
    private static final AtomicLong diskFailures = new AtomicLong();
    private static final AtomicLong writeContextUnavailable = new AtomicLong();
    private static volatile String lastDiskFailure = "none";
    public static String writerState() { return WRITE_QUEUE.state() + ", disk_failures=" + diskFailures.get()
            + ", write_context_unavailable=" + writeContextUnavailable.get()
            + ", disk_last_failure={" + lastDiskFailure + "}"
            + ", memory_evicted=" + memoryEvictions.get() + ", compactions=" + compactions.get()
            + ", compacted_lines=" + compactedLines.get()
            + ", repaired_tail_bytes=" + repairedTailBytes.get()
            + ", tail_repair_failures=" + tailRepairFailures.get()
            + ", read_partial_tail_bytes_observed=" + readPartialTailBytes.get()
            + ", read_window_skipped_bytes_observed=" + readWindowSkippedBytes.get()
            + ", read_malformed_records_observed=" + readMalformedRecords.get()
            + ", read_overlong_records_observed=" + readOverlongRecords.get()
            + ", read_evicted_lines_observed=" + readEvictedLines.get()
            + ", merge_malformed_records_observed=" + mergeMalformedRecords.get()
            + ", merge_duplicate_records_observed=" + mergeDuplicateRecords.get()
            + ", merge_conflicting_records_observed=" + mergeConflictingRecords.get()
            + ", " + incidentWriterState()
            + ", " + startupWriterState()
            + ", controller={" + AncsControllerDiagnostics.processState() + "}"
            + ", delivery={" + PhoneDeliveryDiagnostics.qualityState() + "}"
            + ", startup_outcomes={" + AncsStartupDiagnostics.outcomeState() + "}"
            + ", export_source=merged_memory_and_disk, limit_lines=" + MAX_LINES; }

    private PhoneConnectionJournal() {}

    public static void initialize(@NonNull Context context) {
        boolean opened = false;
        synchronized (LOCK) {
            Context app = context.getApplicationContext();
            appContext = app == null ? context : app;
            if (loaded) return;
            loaded = true;
            opened = true;
        }
        // Persistent history is loaded only when the user opens or exports diagnostics. Reading
        // 1,600 lines from cold flash here delayed both the boot receiver and ANCS by seconds.
        // Early app/receiver records must not drain into a sink with no file context.
        WRITE_QUEUE.start();
        if (opened) append("session", "новый процесс Natro; Android=" + Build.VERSION.SDK_INT
                + "; version=" + BuildConfig.VERSION_NAME + "; versionCode=" + BuildConfig.VERSION_CODE
                + "; журнал сохраняет каждую смену reducer/effect");
        // Early application/receiver milestones may precede initialize and have no disk context.
        scheduleStartupWrite();
    }

    public static void append(@NonNull String component, @NonNull String message) {
        long elapsedMs = SystemClock.elapsedRealtime();
        String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
                .format(new Date());
        String cleanComponent = sanitize(component), cleanMessage = sanitize(message);
        String line = time + "  [s=" + SESSION + " #" + SEQUENCE.incrementAndGet()
                + " elapsed_ms=" + elapsedMs + "]  [" + cleanComponent + "]  " + cleanMessage;
        long formatted = SystemClock.elapsedRealtime();
        boolean reschedule = false;
        synchronized (LOCK) {
            addLocked(line);
            revision++;
            boolean startupChanged = STARTUP.add(component, line, elapsedMs);
            if (startupChanged) {
                startupRevision++;
                STARTUP_POLICY.arm();
                if ("ancs-startup".equals(component) && message.startsWith("event=ROUTE_READY,"))
                    STARTUP_POLICY.ready(elapsedMs);
                reschedule = STARTUP_POLICY.needsSchedule(startupWriteScheduled, startupWriterRunning);
            }
            // Enqueue atomically with the memory update and clear marker; no file IO here.
            WRITE_QUEUE.append(line);
        }
        long queued = SystemClock.elapsedRealtime();
        if (reschedule) scheduleStartupWrite();
        long scheduled = SystemClock.elapsedRealtime();
        // No recursive log emission, content, device identifiers or new disk writes.
        if (scheduled - elapsedMs >= 50L) {
            longestAppendFormatMs.accumulateAndGet(formatted - elapsedMs, Math::max);
            longestAppendLockMs.accumulateAndGet(queued - formatted, Math::max);
            longestAppendTimerMs.accumulateAndGet(scheduled - queued, Math::max);
        }
        // Share only already-filtered connection states, never raw notification/protocol content.
        dezz.status.widget.diagnostics.CausalDiagnostics.observe("phone-state", "component=" + cleanComponent + ", " + cleanMessage);
    }

    @NonNull
    public static String tailText(int maximumLines) {
        int keep = Math.max(1, Math.min(MAX_LINES, maximumLines));
        boolean ignoreDisk;
        long readingGeneration;
        List<String> live;
        synchronized (LOCK) {
            ignoreDisk = historyClearedInProcess;
            readingGeneration = clearGeneration;
            live = new ArrayList<>(LINES);
        }
        File file = journalFile();
        List<String> disk = !ignoreDisk && file != null ? readLines(file) : new ArrayList<>();
        synchronized (LOCK) {
            // A clear while disk was read must not resurrect the old persisted history.
            if (readingGeneration != clearGeneration) {
                disk.clear();
                live = new ArrayList<>(LINES);
            }
        }
        PhoneJournalRecords.MergeResult merged = mergeRecords(disk, live, keep);
        StringBuilder result = new StringBuilder();
        for (String line : merged.lines) {
            if (result.length() > 0) result.append('\n');
            result.append(line);
        }
        return result.toString();
    }

    private static PhoneJournalRecords.MergeResult mergeRecords(List<String> disk, List<String> live, int keep) {
        PhoneJournalRecords.MergeResult result = PhoneJournalRecords.merge(disk, live, keep);
        mergeMalformedRecords.addAndGet(result.malformedRecords);
        mergeDuplicateRecords.addAndGet(result.duplicateRecords);
        mergeConflictingRecords.addAndGet(result.conflictingRecords);
        return result;
    }

    public static void clear() {
        String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
                .format(new Date());
        String line = time + "  [s=" + SESSION + " #" + SEQUENCE.incrementAndGet()
                + "]  [journal]  журнал подключения очищен";
        synchronized (LOCK) {
            LINES.clear();
            addLocked(line);
            historyClearedInProcess = true;
            clearGeneration++;
            INCIDENTS.clear();
            STARTUP.clear();
            AncsStartupDiagnostics.clearOutcomes();
            startupRevision++;
            STARTUP_POLICY.clear();
            incidentRevision++;
            revision++;
            WRITE_QUEUE.resetAndAppend(line);
        }
        scheduleIncidentWrite();
        scheduleStartupWrite();
    }

    /** Separate early-process evidence survives the ordinary 1,600-line rolling tail. */
    @NonNull public static String startupText() {
        boolean ignoreDisk;
        long readingGeneration;
        PhoneStartupHistory.Snapshot live;
        synchronized (LOCK) {
            ignoreDisk = historyClearedInProcess;
            readingGeneration = clearGeneration;
            live = STARTUP.snapshot();
        }
        List<PhoneStartupHistory.Snapshot> saved = ignoreDisk ? new ArrayList<>() : readStartupFile();
        synchronized (LOCK) {
            if (readingGeneration != clearGeneration) {
                saved.clear();
                live = STARTUP.snapshot();
            }
        }
        List<PhoneStartupHistory.Snapshot> merged = PhoneStartupHistory.merge(saved, live);
        StringBuilder text = new StringBuilder("ANCS startup context; bounded historical samples, not a complete event stream.\n")
                .append("Last 4 process sessions; first 64 + last 128 + reserved 64 session/ancs-startup milestones within first 120000 ms; startup records capped at 768 characters.\n")
                .append("Older sessions rotate; pre-3.7.0 history cannot be reconstructed. Missing events and physical effects remain unknown.\n")
                .append("Automatic checkpoints: +1/+3/+8/+15/+30/+60/+120 seconds, plus one immediate first ROUTE_READY. Pending data can be lost before its checkpoint or on failed storage.\n")
                .append("Clear is asynchronous: startup_pending=true does not acknowledge durable deletion; process death before completion may leave older disk history.\n")
                .append(startupWriterState()).append('\n');
        for (PhoneStartupHistory.Snapshot snapshot : merged) {
            text.append("\nBEGIN startup_session=").append(snapshot.session)
                    .append(" started_elapsed_ms=").append(snapshot.startedMs)
                    .append(" last_observed_elapsed_ms=").append(snapshot.lastMs)
                    .append(" observed=").append(snapshot.observed)
                    .append(" retained=").append(snapshot.lines.size())
                    .append(" omitted_middle=").append(snapshot.omitted())
                    .append(" milestone_evicted=").append(snapshot.milestoneEvictions)
                    .append(" window_closed=").append(snapshot.closed)
                    .append(" cleared_in_process=").append(snapshot.cleared).append('\n');
            for (String line : snapshot.lines) text.append(line).append('\n');
            text.append("END startup_session=").append(snapshot.session).append('\n');
        }
        return text.toString();
    }

    private static String startupWriterState() {
        synchronized (LOCK) {
            PhoneStartupHistory.Snapshot live = STARTUP.snapshot();
            return "startup_pending=" + (startupRevision != startupWrittenRevision)
                    + ", startup_writer_scheduled=" + startupWriteScheduled
                    + ", startup_writer_running=" + startupWriterRunning
                    + ", startup_automatic_attempts=" + STARTUP_POLICY.automaticAttempts()
                    + ", startup_write_failures=" + startupWriteFailures.get()
                    + ", slow_append_format_max_ms=" + longestAppendFormatMs.get()
                    + ", slow_append_enqueue_max_ms=" + longestAppendLockMs.get()
                    + ", slow_append_timer_max_ms=" + longestAppendTimerMs.get()
                    + ", startup_read_failures=" + startupReadFailures.get()
                    + ", startup_partial_tail_bytes_observed=" + startupPartialTailBytes.get()
                    + ", startup_invalid_records_observed=" + startupInvalidRecords.get()
                    + ", startup_read_evictions_observed=" + startupReadEvictions.get()
                    + ", startup_stale_writes_discarded=" + startupStaleWrites.get()
                    + ", startup_sessions_rotated_current_process=" + startupSessionRotations.get()
                    + ", startup_current_omitted=" + live.omitted()
                    + ", startup_max_automatic_attempts=8, startup_checkpoints_ms=1000/3000/8000/15000/30000/60000/120000"
                    + ", startup_max_sessions=4, startup_max_lines_per_session=256, startup_max_record_chars=768";
        }
    }

    private static ScheduledExecutorService startupExecutor() {
        ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1, task -> {
            Thread thread = new Thread(task, "NatroPhoneStartup");
            thread.setDaemon(true);
            return thread;
        });
        executor.setRemoveOnCancelPolicy(true);
        return executor;
    }

    private static void scheduleStartupWrite() {
        synchronized (LOCK) {
            if (startupWriterRunning) return;
            long delay = STARTUP_POLICY.nextDelayMs(SystemClock.elapsedRealtime());
            if (delay < 0) return;
            if (startupFuture != null && !startupFuture.isDone()) {
                if (!STARTUP_POLICY.urgent()) return;
                if (startupFuture.getDelay(TimeUnit.MILLISECONDS) <= 0) return;
                startupFuture.cancel(false);
            }
            long ticket = ++startupScheduleGeneration;
            startupWriteScheduled = true;
            try { startupFuture = STARTUP_WRITER.schedule(() -> drainStartup(ticket), delay, TimeUnit.MILLISECONDS); }
            catch (RuntimeException unavailable) {
                startupWriteFailures.incrementAndGet();
                startupWriteScheduled = false;
                startupFuture = null;
            }
        }
    }

    /** At most seven finite checkpoints plus first READY; manual clear is a separate urgent action. */
    private static void drainStartup(long ticket) {
        long writingRevision, writingGeneration;
        boolean ignoreDisk, needsWrite;
        PhoneStartupHistory.Snapshot live;
        synchronized (LOCK) {
            if (ticket != startupScheduleGeneration || startupWriterRunning) return;
            startupFuture = null;
            startupWriteScheduled = false;
            boolean admitted = STARTUP_POLICY.claim(SystemClock.elapsedRealtime());
            if (STARTUP_POLICY.periodicComplete() && STARTUP.closeWindow()) startupRevision++;
            startupWriterRunning = true;
            writingRevision = startupRevision;
            writingGeneration = clearGeneration;
            ignoreDisk = historyClearedInProcess;
            needsWrite = admitted && writingRevision != startupWrittenRevision;
            live = needsWrite ? STARTUP.snapshot() : null;
        }
        boolean saved = false;
        try {
            if (needsWrite) {
                List<PhoneStartupHistory.Snapshot> old = ignoreDisk ? new ArrayList<>() : readStartupFile();
                List<PhoneStartupHistory.Snapshot> merged = PhoneStartupHistory.merge(old, live);
                saved = writeStartupFile(merged, writingGeneration);
                if (saved) {
                    java.util.HashSet<String> sessionIds = new java.util.HashSet<>();
                    for (PhoneStartupHistory.Snapshot snapshot : old) sessionIds.add(snapshot.session);
                    sessionIds.add(live.session);
                    startupSessionRotations.addAndGet(Math.max(0, sessionIds.size() - merged.size()));
                }
            }
        } catch (RuntimeException unavailable) { startupWriteFailures.incrementAndGet(); }
        finally {
            synchronized (LOCK) {
                if (saved) startupWrittenRevision = writingRevision;
                startupWriterRunning = false;
            }
            // A busy writer coalesces first READY/clear and runs it immediately after this task.
            // A failed automatic checkpoint consumes its budget; no retry loop or overdue burst.
            scheduleStartupWrite();
        }
    }

    private static File startupFile() {
        File ordinary = journalFile();
        return ordinary == null ? null : new File(ordinary.getParentFile(), "phone-connection-startup.log");
    }

    private static List<PhoneStartupHistory.Snapshot> readStartupFile() {
        List<PhoneStartupHistory.Snapshot> result = new ArrayList<>();
        try {
            File file = startupFile();
            if (file == null || !file.isFile()) return result;
            if (file.length() > 8_000_000L) throw new IOException("startup_read_limit");
            CompleteJournalFile.ReadResult read = CompleteJournalFile.readComplete(file,
                    PhoneStartupHistory.MAX_SESSIONS * (PhoneStartupHistory.MAX_LINES + 1));
            startupPartialTailBytes.addAndGet(read.partialTailBytes);
            startupInvalidRecords.addAndGet(read.malformedRecords + read.overlongRecords);
            startupReadEvictions.addAndGet(read.evictedLines + (read.windowSkippedBytes > 0 ? 1 : 0));
            JSONObject header = null;
            List<String> lines = new ArrayList<>();
            for (String line : read.lines) {
                if (line.startsWith("{")) {
                    if (header != null) addStartupSnapshot(result, header, lines);
                    lines = new ArrayList<>(); header = null;
                    try { header = new JSONObject(line); }
                    catch (JSONException malformed) { startupInvalidRecords.incrementAndGet(); }
                } else if (header != null && lines.size() < PhoneStartupHistory.MAX_LINES) {
                    String safe = sanitize(line);
                    String session = header.optString("session", "");
                    PhoneJournalRecords.MergeResult validated = PhoneJournalRecords.merge(
                            Collections.singletonList(safe), Collections.emptyList(), 1);
                    if (validated.lines.size() == 1 && safe.contains("  [s=" + session + " #")) lines.add(safe);
                    else startupInvalidRecords.incrementAndGet();
                } else startupInvalidRecords.incrementAndGet();
            }
            if (header != null) addStartupSnapshot(result, header, lines);
        } catch (IOException | RuntimeException unavailable) { startupReadFailures.incrementAndGet(); }
        return result;
    }

    private static void addStartupSnapshot(List<PhoneStartupHistory.Snapshot> result,
                                           JSONObject header, List<String> lines) {
        try {
            if (header.getInt("startup_schema") != 1) throw new JSONException("unsupported_startup_schema");
            List<String> complete = PhoneJournalRecords.merge(lines, Collections.emptyList(), PhoneStartupHistory.MAX_LINES).lines;
            int expected = header.getInt("retained");
            if (expected < 0 || expected > PhoneStartupHistory.MAX_LINES) throw new JSONException("startup_retained_limit");
            if (expected != complete.size()) startupInvalidRecords.incrementAndGet();
            result.add(new PhoneStartupHistory.Snapshot(header.getString("session"),
                    header.getLong("started_ms"), header.getLong("last_ms"), header.getLong("observed"),
                    header.getLong("milestone_evicted"), header.getBoolean("closed"), header.getBoolean("cleared"), complete));
            while (result.size() > PhoneStartupHistory.MAX_SESSIONS) {
                result.remove(0); startupReadEvictions.incrementAndGet();
            }
        } catch (JSONException | RuntimeException malformed) { startupInvalidRecords.incrementAndGet(); }
    }

    private static boolean writeStartupFile(List<PhoneStartupHistory.Snapshot> snapshots, long writingGeneration) {
        File temporary = null;
        try {
            File file = startupFile();
            if (file == null) throw new IOException("startup_context_unavailable");
            File directory = file.getParentFile();
            ensureJournalDirectory(directory, "startup_directory_failed");
            temporary = new File(directory, "phone-connection-startup.next");
            try (FileOutputStream output = new FileOutputStream(temporary, false)) {
                for (PhoneStartupHistory.Snapshot snapshot : snapshots) {
                    JSONObject header = new JSONObject().put("startup_schema", 1).put("session", snapshot.session)
                            .put("started_ms", snapshot.startedMs).put("last_ms", snapshot.lastMs)
                            .put("observed", snapshot.observed).put("milestone_evicted", snapshot.milestoneEvictions)
                            .put("closed", snapshot.closed).put("cleared", snapshot.cleared).put("retained", snapshot.lines.size());
                    output.write((header + "\n").getBytes(StandardCharsets.UTF_8));
                    for (String line : snapshot.lines) output.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                }
                output.flush();
            }
            // Do not wait for filesystem IO under the producer lock. Clear remains asynchronous;
            // a generation change here discards the obsolete temporary file before publication.
            synchronized (LOCK) {
                if (writingGeneration != clearGeneration) {
                    startupStaleWrites.incrementAndGet();
                    // Deletion happens outside LOCK in the finally clause.
                    return false;
                }
            }
            if (!temporary.renameTo(file)) throw new IOException("startup_replace_failed");
            return true;
        } catch (IOException | JSONException | RuntimeException unavailable) {
            startupWriteFailures.incrementAndGet();
            return false;
        } finally {
            if (temporary != null) temporary.delete();
        }
    }

    /** Freeze the already-redacted pre-failure history. No disk, Binder or Bluetooth read. */
    public static void captureIncident(@NonNull String reason) {
        try {
            boolean captured;
            synchronized (LOCK) {
                long now = SystemClock.elapsedRealtime();
                captured = INCIDENTS.capture(SESSION + "/phone-" + SEQUENCE.incrementAndGet(),
                        sanitize(reason), now, () -> {
                            List<String> recent = new ArrayList<>(PhoneIncidentBuffer.PRECEDING_LINES);
                            Iterator<String> iterator = LINES.descendingIterator();
                            while (iterator.hasNext() && recent.size() < PhoneIncidentBuffer.PRECEDING_LINES)
                                recent.add(iterator.next());
                            Collections.reverse(recent);
                            return recent;
                        });
                if (captured) incidentRevision++;
            }
            if (captured) scheduleIncidentWrite();
        } catch (RuntimeException unavailable) {
            // Diagnostics must never abort a route status callback or attempt recovery itself.
            incidentCaptureFailures.incrementAndGet();
        }
    }

    /** Explicit export channel, separate from the ordinary rolling tail and its UI limit. */
    @NonNull public static String incidentText() {
        boolean ignoreDisk;
        List<PhoneIncidentBuffer.Snapshot> live;
        synchronized (LOCK) {
            ignoreDisk = historyClearedInProcess;
            live = INCIDENTS.snapshots();
        }
        File file = null;
        try { file = incidentFile(); }
        catch (RuntimeException unavailable) { incidentReadFailures.incrementAndGet(); }
        List<PhoneIncidentBuffer.Snapshot> saved = ignoreDisk || file == null
                ? new ArrayList<>() : readIncidents(file);
        List<PhoneIncidentBuffer.Snapshot> merged = PhoneIncidentBuffer.merge(saved, live);
        StringBuilder text = new StringBuilder("ANCS pre-failure snapshots; frozen context, not live state.\n")
                .append("Follow-up events are in phone.txt / the ordinary connection journal.\n")
                .append("Clock correlation requires matching process/session and reboot; absent events are unknown.\n")
                .append(incidentWriterState()).append('\n');
        if (merged.isEmpty()) text.append("No retained incident; not captured, cleared, rotated or unavailable.\n");
        for (PhoneIncidentBuffer.Snapshot snapshot : merged) {
            text.append("\nBEGIN incident=").append(snapshot.id).append(" elapsed_ms=")
                    .append(snapshot.elapsedMs).append(" reason=").append(sanitize(snapshot.reason)).append('\n');
            for (String line : snapshot.lines) text.append(sanitize(line)).append('\n');
            text.append("END incident=").append(snapshot.id).append('\n');
        }
        return text.toString();
    }

    private static String incidentWriterState() {
        synchronized (LOCK) {
            return INCIDENTS.state() + ", incident_pending=" + (incidentRevision != incidentWrittenRevision)
                    + ", incident_writer_scheduled=" + incidentWriteScheduled
                    + ", incident_write_failures=" + incidentWriteFailures.get()
                    + ", incident_read_failures=" + incidentReadFailures.get()
                    + ", incident_capture_failures=" + incidentCaptureFailures.get()
                    + ", incident_export_source=merged_memory_and_disk";
        }
    }

    private static void scheduleIncidentWrite() {
        synchronized (LOCK) {
            if (incidentWriteScheduled) return;
            incidentWriteScheduled = true;
        }
        try { INCIDENT_WRITER.execute(PhoneConnectionJournal::drainIncidents); }
        catch (RuntimeException unavailable) {
            incidentWriteFailures.incrementAndGet();
            synchronized (LOCK) { incidentWriteScheduled = false; }
        }
    }

    private static void drainIncidents() {
        while (true) {
            long writingRevision;
            boolean ignoreDisk;
            List<PhoneIncidentBuffer.Snapshot> live;
            synchronized (LOCK) {
                writingRevision = incidentRevision;
                ignoreDisk = historyClearedInProcess;
                live = INCIDENTS.snapshots();
            }
            boolean saved = false;
            try {
                File file = incidentFile();
                if (file == null) incidentWriteFailures.incrementAndGet();
                else {
                    List<PhoneIncidentBuffer.Snapshot> old = ignoreDisk ? new ArrayList<>() : readIncidents(file);
                    saved = writeIncidents(file, PhoneIncidentBuffer.merge(old, live));
                }
            } catch (RuntimeException unavailable) { incidentWriteFailures.incrementAndGet(); }
            synchronized (LOCK) {
                if (saved) incidentWrittenRevision = writingRevision;
                if (writingRevision == incidentRevision) {
                    incidentWriteScheduled = false;
                    return;
                }
            }
        }
    }

    private static List<PhoneIncidentBuffer.Snapshot> readIncidents(File file) {
        List<PhoneIncidentBuffer.Snapshot> snapshots = new ArrayList<>();
        try {
            if (!file.isFile()) return snapshots;
            // Includes worst-case JSON escaping of three bounded pre-failure snapshots.
            if (file.length() > 3_000_000L) { incidentReadFailures.incrementAndGet(); return snapshots; }
        } catch (RuntimeException unavailable) { incidentReadFailures.incrementAndGet(); return snapshots; }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                try {
                    JSONObject json = new JSONObject(line);
                    if (json.getInt("schema") != 1) throw new JSONException("unsupported_schema");
                    JSONArray input = json.getJSONArray("lines");
                    List<String> lines = new ArrayList<>();
                    for (int i = Math.max(0, input.length() - PhoneIncidentBuffer.PRECEDING_LINES);
                         i < input.length(); i++) lines.add(sanitize(input.getString(i)));
                    PhoneIncidentBuffer.Snapshot snapshot = new PhoneIncidentBuffer.Snapshot(
                            sanitize(json.getString("id")), sanitize(json.getString("reason")),
                            json.getLong("elapsed_ms"), lines);
                    snapshots.add(snapshot);
                    if (snapshots.size() > PhoneIncidentBuffer.MAX_INCIDENTS) snapshots.remove(0);
                } catch (JSONException invalid) { incidentReadFailures.incrementAndGet(); }
            }
        } catch (IOException | RuntimeException unavailable) { incidentReadFailures.incrementAndGet(); }
        return snapshots;
    }

    private static boolean writeIncidents(File file, List<PhoneIncidentBuffer.Snapshot> snapshots) {
        File temporary = new File(file.getParentFile(), "phone-connection-incidents.next");
        try {
            File directory = file.getParentFile();
            ensureJournalDirectory(directory, "incident_directory_failed");
            try (FileOutputStream output = new FileOutputStream(temporary, false)) {
                for (PhoneIncidentBuffer.Snapshot snapshot : snapshots) {
                    JSONObject json = new JSONObject().put("schema", 1).put("id", snapshot.id)
                            .put("reason", snapshot.reason).put("elapsed_ms", snapshot.elapsedMs)
                            .put("lines", new JSONArray(snapshot.lines));
                    output.write((json + "\n").getBytes(StandardCharsets.UTF_8));
                }
                output.flush();
            }
            if (!temporary.renameTo(file)) throw new IOException("incident_replace_failed");
            return true;
        } catch (IOException | JSONException | RuntimeException unavailable) {
            incidentWriteFailures.incrementAndGet();
            //noinspection ResultOfMethodCallIgnored
            temporary.delete();
            return false;
        }
    }

    private static File incidentFile() {
        File file = journalFile();
        return file == null ? null : new File(file.getParentFile(), "phone-connection-incidents.log");
    }

    public static long revision() {
        synchronized (LOCK) {
            return revision;
        }
    }

    @NonNull
    private static List<String> readLines(@NonNull File file) {
        try { return readCompleteLines(file).lines; }
        catch (IOException | RuntimeException unavailable) {
            recordDiskFailure("read", unavailable);
            return new ArrayList<>();
        }
    }

    private static CompleteJournalFile.ReadResult readCompleteLines(File file) throws IOException {
        CompleteJournalFile.ReadResult result = CompleteJournalFile.readComplete(file, MAX_LINES);
        readPartialTailBytes.addAndGet(result.partialTailBytes);
        readWindowSkippedBytes.addAndGet(result.windowSkippedBytes);
        readMalformedRecords.addAndGet(result.malformedRecords);
        readOverlongRecords.addAndGet(result.overlongRecords);
        readEvictedLines.addAndGet(result.evictedLines);
        for (int i = 0; i < result.lines.size(); i++) result.lines.set(i, sanitize(result.lines.get(i)));
        return result;
    }

    private static void addLocked(@NonNull String line) {
        while (LINES.size() >= MAX_LINES) { LINES.removeFirst(); memoryEvictions.incrementAndGet(); }
        LINES.addLast(line);
    }

    private static void rewriteFileFromDisk(@NonNull File file) {
        CompleteJournalFile.ReadResult read;
        try { read = readCompleteLines(file); }
        catch (IOException | RuntimeException unavailable) {
            recordDiskFailure("compact_read", unavailable); return;
        }
        List<String> retained = mergeRecords(read.lines, Collections.emptyList(), MAX_LINES).lines;
        long discarded = read.evictedLines + Math.max(0, read.lines.size() - retained.size());
        File temporary = new File(file.getParentFile(), "phone-connection.next");
        try (FileOutputStream output = new FileOutputStream(temporary, false)) {
            for (String line : retained) {
                output.write((line + "\n").getBytes(StandardCharsets.UTF_8));
            }
            output.flush();
            if (!temporary.renameTo(file)) {
                try (FileOutputStream direct = new FileOutputStream(file, false)) {
                    for (String line : retained) {
                        direct.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                    }
                }
                //noinspection ResultOfMethodCallIgnored
                temporary.delete();
            }
            compactions.incrementAndGet();
            compactedLines.addAndGet(discarded);
        } catch (IOException | RuntimeException unavailable) {
            recordDiskFailure("compact_write", unavailable);
            //noinspection ResultOfMethodCallIgnored
            temporary.delete();
        }
    }

    private static void writeOperations(@NonNull List<JournalWriteQueue.Operation> operations) {
        if (operations.isEmpty()) return;
        File file = null;
        FileOutputStream output = null;
        String stage = "resolve_path";
        try {
            file = journalFile();
            // Defensive invariant accounting, distinct from an actual storage failure.
            if (file == null) { writeContextUnavailable.incrementAndGet(); return; }
            stage = "create_directory";
            File directory = file.getParentFile();
            ensureJournalDirectory(directory, "journal_directory_failed");
            for (JournalWriteQueue.Operation operation : operations) {
                if (operation.resetBefore) {
                    if (output != null) {
                        stage = "flush_before_reset";
                        output.flush();
                        stage = "close_before_reset";
                        output.close();
                        output = null;
                    }
                    stage = "reset";
                    if (file.exists() && !file.delete()) throw new IOException("journal_clear_failed");
                }
                if (output == null) {
                    stage = "repair_tail";
                    try { repairedTailBytes.addAndGet(CompleteJournalFile.repairTail(file)); }
                    catch (IOException failedRepair) { tailRepairFailures.incrementAndGet(); throw failedRepair; }
                    stage = "append_open";
                    output = new FileOutputStream(file, true);
                }
                stage = "append_write";
                output.write((operation.line + "\n").getBytes(StandardCharsets.UTF_8));
            }
            stage = "append_flush";
            if (output != null) output.flush();
        } catch (IOException | RuntimeException unavailable) {
            recordDiskFailure(stage, unavailable);
        } finally {
            if (output != null) {
                try {
                    output.close();
                } catch (IOException | RuntimeException unavailable) {
                    recordDiskFailure("append_close", unavailable);
                }
            }
        }
        try {
            if (file != null && file.length() >= COMPACT_AT_BYTES) rewriteFileFromDisk(file);
        } catch (RuntimeException unavailable) {
            recordDiskFailure("compact_stat", unavailable);
        }
    }

    private static void recordDiskFailure(String operation, Exception failure) {
        diskFailures.incrementAndGet();
        // Fixed operation tags and bounded class name only: exception text can contain paths,
        // credentials or notification data. Keep one RAM observation, never log recursively.
        String type = failure.getClass().getSimpleName();
        if (type.length() > 80) type = type.substring(0, 80);
        lastDiskFailure = "operation=" + operation + ", type=" + type
                + ", elapsed_ms=" + SystemClock.elapsedRealtime();
    }

    private static File journalFile() {
        Context context;
        synchronized (LOCK) { context = appContext; }
        if (context == null) return null;
        File directory = new File(context.getFilesDir(), "diagnostics");
        return new File(directory, "phone-connection.log");
    }

    private static void ensureJournalDirectory(File directory, String reason) throws IOException {
        // Independent phone writers may both observe an absent directory. A losing mkdirs()
        // returns false even when the other writer has already created the correct directory.
        if (!CompleteJournalFile.ensureDirectory(directory))
            throw new IOException(reason);
    }

    @NonNull
    private static String sanitize(@NonNull String raw) {
        String clean = raw.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ').trim();
        clean = MAC.matcher(clean).replaceAll("**:**:**:**:**:**");
        clean = SECRET.matcher(clean).replaceAll("$1=<redacted>");
        if (NOTIFICATION_CONTENT.matcher(clean).find()) {
            int timestampEnd = clean.indexOf("  ");
            String timestamp = timestampEnd > 0 ? clean.substring(0, timestampEnd + 2) : "";
            clean = timestamp + "получены атрибуты уведомления; содержимое скрыто";
        } else {
            clean = RAW_PROTOCOL_FIELD.matcher(clean).replaceFirst(" $1=<redacted>");
        }
        if (clean.length() <= 2_000) return clean;
        // Keep the entire result below the existing bound and make diagnostic loss explicit.
        int retained = 1_960;
        return clean.substring(0, retained) + " [journal_truncated_chars="
                + (clean.length() - retained) + "]";
    }
}
