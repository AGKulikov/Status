/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget.diagnostics;

import android.content.Context;
import android.os.Build;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.io.StringWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dezz.status.widget.VersionGetter;

/** Bounded, privacy-filtered cyclic journal. Only the exceptional crash path writes synchronously. */
public final class DiagnosticJournal {
    public enum Level {
        DEBUG, INFO, WARN, ERROR;

        static Level parse(String raw) {
            try {
                return valueOf(raw);
            } catch (RuntimeException ignored) {
                return INFO;
            }
        }
    }

    public static final class Entry {
        public final long timestamp;
        public final long uptimeMs;
        @NonNull public final Level level;
        @NonNull public final String component;
        @NonNull public final String message;

        Entry(long timestamp, long uptimeMs, @NonNull Level level,
              @NonNull String component, @NonNull String message) {
            this.timestamp = timestamp;
            this.uptimeMs = uptimeMs;
            this.level = level;
            this.component = component;
            this.message = message;
        }

        @NonNull
        public String readable() {
            String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
                    .format(new Date(timestamp));
            return time + "  " + level + "  [" + component + "]  [elapsed_ms=" + uptimeMs + "]  "
                    + message.replace("\\n", "\n");
        }
    }

    private static final Object LOCK = new Object();
    // Never acquire this from a normal producer or while holding LOCK. A slow write, rotation,
    // read or export must not block Android broadcast delivery or the application main thread.
    private static final Object DISK_LOCK = new Object();
    private static final long ROTATE_AT_BYTES = 1_500_000L;
    private static final int KEEP_TAIL_BYTES = 900_000;
    private static final long INCIDENT_ROTATE_BYTES = 256_000L;
    private static final int INCIDENT_KEEP_BYTES = 180_000;
    private static final long OPERATIONS_ROTATE_BYTES = 768_000L;
    private static final int OPERATIONS_KEEP_BYTES = 512_000;
    private static final int MAX_MESSAGE_CHARS = 16_000;
    private static final Pattern SECRET_ASSIGNMENT = Pattern.compile(
            "(?i)(token|password|passwd|secret|authorization|bearer|key)"
                    + "\\s*[:=]\\s*[^\\s,;]+");
    private static final Pattern INTENT_BEARER = Pattern.compile("(?i)\\.x[0-9a-f]{32}\\b");
    private static final Pattern MAC_ADDRESS = Pattern.compile(
            "(?i)\\b(?:[0-9a-f]{2}:){5}[0-9a-f]{2}\\b");
    private static final Pattern LONG_CREDENTIAL = Pattern.compile(
            "\\b[A-Za-z0-9_\\-+/=]{48,}\\b");

    @Nullable private static volatile Context appContext;
    private static volatile boolean enabled;
    private static final int MAX_EARLY_ENTRIES = 256;
    private static int earlyDropped;
    private static volatile boolean hudControlRegistered;
    private static final java.util.concurrent.atomic.AtomicBoolean crashWriting = new java.util.concurrent.atomic.AtomicBoolean();
    private static final ArrayDeque<Entry> earlyEntries = new ArrayDeque<>();
    private static boolean initialPreferencesRead;
    private static volatile long asyncGeneration;
    private static final java.util.concurrent.atomic.AtomicLong diskFailures = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong repairedTails = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong repairedTailBytes = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong repairFailures = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong malformedReadObservations = new java.util.concurrent.atomic.AtomicLong();
    private static volatile String lastDiskFailure = "none";
    private static volatile long lastPersistedElapsed;
    private static long reportedDrops;
    private static volatile long gapRejected, gapNotPinned;
    private static final java.util.concurrent.atomic.AtomicLong invalidatedWrites = new java.util.concurrent.atomic.AtomicLong();
    private static final ThreadPoolExecutor ASYNC = new ThreadPoolExecutor(0, 1,
            30L, TimeUnit.SECONDS, new ArrayBlockingQueue<>(1), task -> {
                Thread thread = new Thread(task, "status-journal-writer");
                thread.setDaemon(true);
                return thread;
            });
    private static final DiagnosticWriteQueue WRITES = new DiagnosticWriteQueue(256, 64, ASYNC::execute);
    private static final RoutineReceiptAggregation RECEIPTS = new RoutineReceiptAggregation();

    private DiagnosticJournal() {
    }

    /** Installs the crash destination without preferences, disk reads or early journal writes. */
    public static void initializeEarly(@NonNull Context context) {
        synchronized (LOCK) {
            appContext = context.getApplicationContext();
        }
        if (dezz.status.widget.AppProcessPolicy.isHudProcess() && !hudControlRegistered) {
            hudControlRegistered = true;
            androidx.core.content.ContextCompat.registerReceiver(context, new android.content.BroadcastReceiver() {
                @Override public void onReceive(Context owner, android.content.Intent intent) {
                    if (intent != null && intent.getBooleanExtra("clear", false)) {
                        try { ASYNC.execute(DiagnosticJournal::clear); }
                        catch (java.util.concurrent.RejectedExecutionException busy) { warn("journal-control", "clear_queue_busy; retry_required"); }
                    }
                    else if (intent != null) setEnabled(owner, intent.getBooleanExtra("enabled", false));
                }
            }, new android.content.IntentFilter(context.getPackageName() + ".DIAGNOSTIC_STATE"),
                    androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);
        }
    }

    /** Small startup events survive deferred diagnostics; disabled debug never persists them. */
    public static void recordEarly(@NonNull Level level, @NonNull String component,
                                   @NonNull String message) {
        synchronized (LOCK) {
            if (enabled) {
                enqueueLocked(level, component, message,
                        System.currentTimeMillis(), SystemClock.elapsedRealtime());
            } else if (!initialPreferencesRead && appContext != null) {
                if (earlyEntries.size() == MAX_EARLY_ENTRIES) { earlyEntries.removeFirst(); earlyDropped++; }
                String safe = sanitize(message);
                if (safe.length() > 1_000) safe = safe.substring(0, 1_000);
                earlyEntries.addLast(new Entry(System.currentTimeMillis(),
                        SystemClock.elapsedRealtime(), level, sanitize(component), safe));
            }
        }
    }

    private static void finishEarlyEntriesLocked() {
        initialPreferencesRead = true;
        if (enabled) {
            if (earlyDropped > 0) enqueueLocked(Level.WARN, "runtime", "early_events_dropped=" + earlyDropped,
                    System.currentTimeMillis(), SystemClock.elapsedRealtime());
            for (Entry entry : earlyEntries) {
                enqueueLocked(entry.level, entry.component, entry.message,
                        entry.timestamp, entry.uptimeMs);
            }
        }
        earlyEntries.clear();
    }

    public static void initialize(@NonNull Context context, boolean initiallyEnabled) {
        synchronized (LOCK) {
            if (initialPreferencesRead && enabled == initiallyEnabled) return;
            asyncGeneration++;
            RECEIPTS.discard();
            appContext = context.getApplicationContext();
            enabled = initiallyEnabled;
            finishEarlyEntriesLocked();
            if (enabled) {
                enqueueLocked(Level.INFO, "runtime", "journal enabled; " + environmentLocked(),
                        System.currentTimeMillis(), SystemClock.elapsedRealtime());
            }
        }
        SteeringKeyDiagnostics.debugChanged(initiallyEnabled);
        dezz.status.widget.navigation.MapStartupDiagnostics.journalChanged(initiallyEnabled);
        CausalDiagnostics.debugChanged(initiallyEnabled);
        MainThreadWatchdog.setEnabled(initiallyEnabled);
    }

    public static void setEnabled(@NonNull Context context, boolean value) {
        synchronized (LOCK) {
            appContext = context.getApplicationContext();
            if (enabled == value && initialPreferencesRead) return;
            asyncGeneration++;
            RECEIPTS.discard();
            enabled = value;
            finishEarlyEntriesLocked();
            if (value) {
                enqueueLocked(Level.INFO, "runtime", "journal enabled; " + environmentLocked(),
                        System.currentTimeMillis(), SystemClock.elapsedRealtime());
            }
        }
        SteeringKeyDiagnostics.debugChanged(value);
        dezz.status.widget.navigation.MapStartupDiagnostics.journalChanged(value);
        CausalDiagnostics.debugChanged(value);
        MainThreadWatchdog.setEnabled(value);
        if (!dezz.status.widget.AppProcessPolicy.isHudProcess()) context.sendBroadcast(
                new android.content.Intent(context.getPackageName() + ".DIAGNOSTIC_STATE")
                        .setPackage(context.getPackageName()).addFlags(android.content.Intent.FLAG_RECEIVER_REGISTERED_ONLY)
                        .putExtra("enabled", value));
    }

    public static boolean isEnabled() {
        return enabled;
    }

    /** A delayed system observation may only be published to its original opt-in session. */
    public static long recordingGeneration() {
        long generation = asyncGeneration;
        return enabled ? generation : -1L;
    }

    public static void recordBluetoothEvidence(long generation, @NonNull String summary) {
        synchronized (LOCK) {
            if (!enabled || generation < 0L || generation != asyncGeneration) return;
            enqueueLocked(Level.WARN, "ancs-stack", summary,
                    System.currentTimeMillis(), SystemClock.elapsedRealtime());
        }
    }

    /** Pending means preferences have not been read; only bounded early RAM metadata is allowed. */
    public enum RecordingState { PENDING, ENABLED, DISABLED }

    @NonNull public static RecordingState recordingState() {
        synchronized (LOCK) {
            if (!initialPreferencesRead) return RecordingState.PENDING;
            return enabled ? RecordingState.ENABLED : RecordingState.DISABLED;
        }
    }

    public static void debug(@NonNull String component, @NonNull String message) {
        record(Level.DEBUG, component, message);
    }

    public static void info(@NonNull String component, @NonNull String message) {
        record(Level.INFO, component, message);
    }

    public static void warn(@NonNull String component, @NonNull String message) {
        record(Level.WARN, component, message);
    }

    public static void error(@NonNull String component, @NonNull String message) {
        record(Level.ERROR, component, message);
    }

    public static void error(@NonNull String component, @NonNull String message,
                             @Nullable Throwable error) {
        if (error == null) {
            record(Level.ERROR, component, message);
            return;
        }
        StringWriter text = new StringWriter();
        error.printStackTrace(new PrintWriter(text));
        record(Level.ERROR, component, message + "\n" + text);
    }

    public static void record(@NonNull Level level, @NonNull String component,
                              @NonNull String message) {
        if (!enabled) { recordEarly(level, component, message); return; }
        if (!CausalDiagnostics.journalEvent(component, message)) return;
        synchronized (LOCK) {
            if (!enabled || !CausalDiagnostics.observationScopeCurrent(component)) return;
            enqueueLocked(level, component, message,
                    System.currentTimeMillis(), SystemClock.elapsedRealtime());
        }
    }

    /** Kept for callers: every normal severity is now asynchronous, not just input observations. */
    public static void infoAsync(@NonNull String component, @NonNull String message) {
        record(Level.INFO, component, message);
    }

    /** Small separate tail keeps failure evidence when routine progress rotates the main log. */
    static void recordIncident(String component, String message) {
        if (!enabled) return;
        final long timestamp = System.currentTimeMillis(), uptime = SystemClock.elapsedRealtime();
        final String bounded = message.length() > MAX_MESSAGE_CHARS ? message.substring(0, MAX_MESSAGE_CHARS) : message;
        synchronized (LOCK) {
            enqueueReceiptSummariesLocked(RECEIPTS.observe("WARN", component, bounded, timestamp, uptime).summaries,
                    timestamp, uptime);
            final long generation = asyncGeneration;
            WRITES.submit(true, () -> {
                synchronized (DISK_LOCK) {
                    if (!enabled || generation != asyncGeneration) { invalidatedWrites.incrementAndGet(); return; }
                    appendLocked(Level.WARN, component, bounded, timestamp, uptime);
                    File journal = journalFileLocked();
                    if (journal == null) return;
                    File pinned = new File(journal.getParentFile(), processFile("incidents"));
                    rotateLocked(pinned, INCIDENT_ROTATE_BYTES, INCIDENT_KEEP_BYTES);
                    writeLine(pinned, Level.WARN, component, bounded, timestamp, uptime);
                }
            });
        }
    }

    /** Preserve a bounded operation failure beyond the high-frequency progress tail. */
    public static void operationFailure(String component, String message) {
        recordIncident(component, message);
    }

    public static String queueState() {
        return WRITES.state() + ", invalidated_writes=" + invalidatedWrites.get() + ", disk_failures=" + diskFailures.get()
                + ", last_disk_failure=" + lastDiskFailure + ", last_persisted_elapsed_ms=" + lastPersistedElapsed
                + ", repaired_tails=" + repairedTails.get() + ", partial_tail_bytes_discarded=" + repairedTailBytes.get()
                + ", tail_repair_failures=" + repairFailures.get()
                + ", maneuver_gap_rejected=" + gapRejected + ", maneuver_gap_not_pinned=" + gapNotPinned
                + ", malformed_read_observations=" + malformedReadObservations.get() + RECEIPTS.state();
    }

    /** LOCK protects only admission/epochs; the disk worker never takes it. */
    private static void enqueueLocked(Level level, String component, String message,
                                      long timestamp, long uptime) {
        RoutineReceiptAggregation.Outcome receipt = RECEIPTS.observe(level.name(), component, message, timestamp, uptime);
        enqueueReceiptSummariesLocked(receipt.summaries, timestamp, uptime);
        if (!receipt.omit) submitLocked(level, component, message, timestamp, uptime, false);
    }

    private static void enqueueReceiptSummariesLocked(RoutineReceiptAggregation.Summary[] summaries,
                                                       long timestamp, long uptime) {
        if (summaries == null) return;
        for (RoutineReceiptAggregation.Summary summary : summaries) if (summary != null)
            // At most three per flush; protect counts with the existing boundary reserve.
            // Bypass aggregation, preserving the summary's original first/last event clocks.
            submitLocked(Level.INFO, "journal-receipts", summary.message, timestamp, uptime, true);
    }

    private static void submitLocked(Level level, String component, String message,
                                     long timestamp, long uptime, boolean boundary) {
        long generation = asyncGeneration;
        String bounded = message.length() > MAX_MESSAGE_CHARS
                ? message.substring(0, MAX_MESSAGE_CHARS) : message;
        WRITES.submit(boundary || level == Level.WARN || level == Level.ERROR, () -> {
            synchronized (DISK_LOCK) {
                if (!enabled || generation != asyncGeneration) { invalidatedWrites.incrementAndGet(); return; }
                long dropped = WRITES.dropped();
                if (dropped != reportedDrops) {
                    appendLocked(Level.WARN, "journal-writer", "diagnostic_queue_dropped_total=" + dropped + "; " + queueState());
                    reportedDrops = dropped;
                }
                appendLocked(level, component, bounded, timestamp, uptime);
            }
        });
    }

    /** Crash handlers call this even if normal debug mode was disabled. */
    public static void recordCrash(@NonNull Thread thread, @NonNull Throwable error) {
        // Never wait behind a stuck journal/export lock while the default crash handler waits.
        if (!crashWriting.compareAndSet(false, true)) return;
        try {
            StringWriter stack = new StringWriter();
            error.printStackTrace(new PrintWriter(stack));
            File journal = journalFileLocked();
            if (journal == null) return;
            File crash = new File(journal.getParentFile(), processFile("crash"));
            writeLine(crash, Level.ERROR, "crash",
                    "uncaught exception on " + thread.getName() + "\n"
                            + environmentLocked() + "\n" + stack, System.currentTimeMillis(), SystemClock.elapsedRealtime(), false);
        } finally { crashWriting.set(false); }
    }

    @NonNull
    public static List<Entry> read() {
        {
            File file = journalFileLocked();
            if (file == null) return Collections.emptyList();
            ArrayList<Entry> result = new ArrayList<>();
            for (String name : new String[]{"journal.log", "journal-hud.log", "crash.log", "crash-hud.log"}) {
                result.addAll(readEntries(new File(file.getParentFile(), name)));
            }
            result.sort(java.util.Comparator.comparingLong(entry -> entry.timestamp));
            return Collections.unmodifiableList(result);
        }
    }

    @NonNull
    public static String tailText(int maxEntries) {
        List<Entry> entries = read();
        int start = Math.max(0, entries.size() - Math.max(1, maxEntries));
        StringBuilder result = new StringBuilder();
        for (int i = start; i < entries.size(); i++) {
            if (result.length() > 0) result.append('\n');
            result.append(entries.get(i).readable());
        }
        return result.toString();
    }

    public static void clear() {
        synchronized (DISK_LOCK) {
            synchronized (LOCK) {
                asyncGeneration++;
                RECEIPTS.discard();
                WRITES.clear();
                // Queue the boundary before admitting new producers; the worker waits only on
                // DISK_LOCK until deletion finishes, never the other way around.
                if (enabled) enqueueLocked(Level.INFO, "runtime", "journal cleared",
                        System.currentTimeMillis(), SystemClock.elapsedRealtime());
            }
            File file = journalFileLocked();
            if (file != null && file.exists()) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
            if (file != null) {
                String[] names = dezz.status.widget.AppProcessPolicy.isHudProcess()
                        ? new String[]{"incidents-hud.log", "crash-hud.log", "operations-hud.log", "panel-hud.log", "anr-hud.log"}
                        : new String[]{"anr.log", "incidents.log", "crash.log", "journal-hud.log", "incidents-hud.log", "crash-hud.log", "operations.log", "operations-hud.log", "panel.log", "panel-hud.log"};
                for (String name : names) { File old = new File(file.getParentFile(), name);
                    if (old.exists() && !old.delete()) { diskFailures.incrementAndGet(); lastDiskFailure="clear_failed"; }
                }
            }
        }
        Context owner = appContext;
        if (owner != null && !dezz.status.widget.AppProcessPolicy.isHudProcess()) owner.sendBroadcast(
                new android.content.Intent(owner.getPackageName() + ".DIAGNOSTIC_STATE")
                        .setPackage(owner.getPackageName()).addFlags(android.content.Intent.FLAG_RECEIVER_REGISTERED_ONLY)
                        .putExtra("clear", true));
    }

    @Nullable
    public static File copyForExport(@NonNull Context context) {
        String snapshot = enabled ? CausalDiagnostics.snapshot() : "debug_disabled; no live state collected";
        boolean flushed = awaitPendingWrites(); // Called by the export worker, never inside DISK_LOCK.
        {
            File source = journalFileLocked();
            if (source == null) return null;
            File directory = new File(context.getCacheDir(), "exports");
            if (!directory.isDirectory() && !directory.mkdirs()) return null;
            File target;
            try { target = File.createTempFile("Natro-logs-", ".txt", directory); }
            catch (IOException unavailable) { return null; }
            try (FileOutputStream output = new FileOutputStream(target, false)) {
                output.write(("Natro diagnostic export; session=" + CausalDiagnostics.session()
                        + "; pid=" + android.os.Process.myPid() + "; wall_ms=" + System.currentTimeMillis()
                        + "; elapsed_ms=" + SystemClock.elapsedRealtime() + "; uptime_ms=" + SystemClock.uptimeMillis()
                        + "; timezone=" + java.util.TimeZone.getDefault().getID()
                        + "; pending_writes_flushed=" + flushed + "; " + queueState()
                        + "\n=== CURRENT OBSERVATIONS (sample ages are explicit) ===\n" + snapshot
                        + "\n=== JOURNAL ===\n").getBytes(StandardCharsets.UTF_8));
                for (Entry entry : read()) {
                    output.write((entry.readable() + "\n").getBytes(StandardCharsets.UTF_8));
                }
                for (String name : new String[]{"incidents.log", "incidents-hud.log"}) {
                    File pinned = new File(source.getParentFile(), name);
                    if (pinned.isFile()) {
                        output.write(("\n=== RETAINED INCIDENTS " + name + " (may also appear above) ===\n").getBytes(StandardCharsets.UTF_8));
                        for (Entry entry : readEntries(pinned)) output.write((entry.readable() + "\n").getBytes(StandardCharsets.UTF_8));
                    }
                }
                return target;
            } catch (IOException ignored) {
                return null;
            }
        }
    }

    /** Best-effort bounded export barrier. Queue saturation cannot turn into CallerRuns disk IO. */
    public static boolean awaitPendingWrites() {
        CountDownLatch barrier = new CountDownLatch(1);
        synchronized (LOCK) {
            if (enabled) enqueueReceiptSummariesLocked(RECEIPTS.flush(SystemClock.elapsedRealtime()),
                    System.currentTimeMillis(), SystemClock.elapsedRealtime());
            WRITES.submit(true, barrier::countDown);
        }
        try { return barrier.await(1500L, TimeUnit.MILLISECONDS); }
        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return false; }
    }

    private static void appendLocked(@NonNull Level level, @NonNull String component,
                                     @NonNull String rawMessage) {
        appendLocked(level, component, rawMessage,
                System.currentTimeMillis(), SystemClock.elapsedRealtime());
    }

    private static void appendLocked(@NonNull Level level, @NonNull String component,
                                     @NonNull String rawMessage, long timestamp, long uptimeMs) {
        File file = journalFileLocked();
        if (file == null) { diskFailures.incrementAndGet(); lastDiskFailure="destination_unavailable"; return; }
        // Validate on the writer, never on the Messenger/UI thread. The rest of navigation-runtime
        // (including high-rate geometry) remains in the normal journal only.
        boolean pinGap = false;
        if ("navigation-runtime".equals(component) && rawMessage.startsWith("maneuver-gap")) {
            Matcher record = ManeuverGap.validated(rawMessage);
            if (record == null) { gapRejected++; return; }
            pinGap = ManeuverGap.admit(record.group(1), uptimeMs);
            if (!pinGap) gapNotPinned++;
        }
        String laneRecord = null;
        if ("navigation-runtime".equals(component)) {
            if (rawMessage.startsWith("maneuver-lanes")) {
                if (!LaneHistory.valid(rawMessage)) return;
                if (LaneHistory.admit(0, uptimeMs)) laneRecord = rawMessage;
            } else if (rawMessage.startsWith("turn-target ")) {
                laneRecord = LaneHistory.placement(rawMessage, uptimeMs);
            }
        }
        rotateLocked(file);
        writeLine(file, level, component, rawMessage, timestamp, uptimeMs);
        if ("external-anr".equals(component)) {
            File evidence = new File(file.getParentFile(), processFile("anr"));
            rotateLocked(evidence, 1_500_000, 1_000_000);
            writeLine(evidence, level, component, rawMessage, timestamp, uptimeMs);
        }
        // Keep this independent of the high-volume BLE and network history. The same
        // serialized writer repairs incomplete records, redacts and rotates all tails.
        if ("instrument-panel".equals(component) || "dim-subscription".equals(component)
                || "instrument-oem".equals(component) || "instrument-tsr".equals(component)) {
            File panel = new File(file.getParentFile(), processFile("panel"));
            rotateLocked(panel, 384_000L, 256_000);
            writeLine(panel, level, component, rawMessage, timestamp, uptimeMs);
        }
        if (pinGap || laneRecord != null || retainsOperation(component)) {
            File operations = new File(file.getParentFile(), processFile("operations"));
            rotateLocked(operations, OPERATIONS_ROTATE_BYTES, OPERATIONS_KEEP_BYTES);
            writeLine(operations, level, component, laneRecord != null ? laneRecord : rawMessage,
                    timestamp, uptimeMs);
        }
    }

    /** Never retain free-form map geometry or exception details in the long tail.
     * Independent per-minute budgets for input choice, HUD and cluster. */
    private static final class LaneHistory {
        private static final Pattern CHOICE = Pattern.compile(
                "maneuver-lanes count=(?:0|[1-9][0-9]{0,2})"
                + ", choice=(?:nearest|other|inactive|none|stale|unmatched|ambiguous|invalid)"
                + ", factory=(?:lanes|turn|absent), meters=(?:0|[1-9][0-9]?|[1-7][0-9]{2}|800)");
        private static final Pattern SIGN = Pattern.compile("; sign=(turn|lanes|none);");
        private static final Pattern METERS = Pattern.compile("; meters=(-1|0|[1-9][0-9]?|[1-7][0-9]{2}|800);");
        private static final int[] pinned = new int[3];
        private static long generation = -1L, windowStart;

        static boolean valid(String message) {
            return message.length() <= 100 && CHOICE.matcher(message).matches();
        }

        @Nullable static String placement(String message, long now) {
            boolean hud = message.startsWith("turn-target profile=hudMap,");
            if (!hud && !message.startsWith("turn-target profile=clusterMap,")) return null;
            // A loading notification is not the final display state.
            if (message.contains("; presentation=loading;")) return null;
            Matcher sign = SIGN.matcher(message);
            Matcher meters = METERS.matcher(message);
            if (!sign.find() || !meters.find() || !admit(hud ? 1 : 2, now)) return null;
            return "maneuver-placement target=" + (hud ? "HUD" : "CLUSTER")
                    + ", sign=" + sign.group(1) + ", meters=" + meters.group(1);
        }

        static boolean admit(int slot, long now) {
            if (generation != asyncGeneration || now < windowStart || now - windowStart >= 60000L) {
                generation = asyncGeneration;
                windowStart = now;
                java.util.Arrays.fill(pinned, 0);
            }
            if (pinned[slot] >= 8) return false;
            pinned[slot]++;
            return true;
        }
    }

    /** Only exact, location-free records from the peer are eligible. Accessed under DISK_LOCK. */
    private static final class ManeuverGap {
        private static final Pattern RECORD = Pattern.compile(
                "maneuver-gap phase=(start|change|open|end)"
                + ", status=(?:ON_ROUTE|NOT_ON_ROUTE|ROUTE_LOST|ROUTE_FINISHED|OTHER)"
                + ", reason=(?:unknown|unavailable|absent|read_error|invalid|off_route|route_changed"
                + "|ambiguous|unmatched|distance|matched|out_of_order|route_finished|route_lost"
                + "|not_on_route|target_changed|remaining_unavailable|segment_unavailable|lost_junction"
                + "|position|crossing|direction|rival|stalled|unconfirmed|reconfirmed_after_loss"
                + "|new_command|continuing|progress|rewind_zero|card_unavailable|route_inactive)"
                + ", epoch=(0|[1-9][0-9]{0,18}), gap_ms=(0|[1-9][0-9]{0,18})"
                + ", separation_dm=(?:-1|0|[1-9][0-9]{0,4})"
                + ", progress_age_ms=(?:-1|0|[1-9][0-9]{0,6})"
                // The 4.1.0 sender has no timing suffix. Accept the new fields only as a pair.
                + "(?:, timer_read=(?:true|false), sample_to_decision_ms=(?:0|[1-9][0-9]{0,6}))?");
        private static final int[] pinned = new int[4];
        private static long generation = -1L, windowStart;

        @Nullable static Matcher validated(String text) {
            if (text.length() > 240) return null;
            Matcher record = RECORD.matcher(text);
            if (!record.matches()) return null;
            try {
                Long.parseLong(record.group(2));
                Long.parseLong(record.group(3));
                return record;
            } catch (NumberFormatException overflow) {
                return null;
            }
        }

        static boolean admit(String phase, long now) {
            if (generation != asyncGeneration || now < windowStart || now - windowStart >= 60_000L) {
                generation = asyncGeneration;
                windowStart = now;
                java.util.Arrays.fill(pinned, 0);
            }
            // Separate budgets: noisy reason changes cannot spend the space for start or end.
            int slot = "start".equals(phase) ? 0 : "end".equals(phase) ? 1 : "open".equals(phase) ? 2 : 3;
            if (pinned[slot] >= 8) return false;
            pinned[slot]++;
            return true;
        }
    }

    /** Low-rate lifecycle evidence survives routine polling and remains opt-in. */
    private static boolean retainsOperation(String component) {
        return "music-transition".equals(component) || "music-bootstrap".equals(component)
                || "music-wave".equals(component) || "music-wave-return".equals(component)
                || "files-drive".equals(component)
                || "hud-lca".equals(component) || "instrument-tsr".equals(component)
                || "launcher-navigation".equals(component) || "navigator-launch".equals(component)
                || "navigator-window".equals(component) || "navigator-startup".equals(component)
                || "maneuver-consumer".equals(component)
                || "ancs-lifecycle".equals(component) || "ancs-stack".equals(component)
                || "system-process".equals(component)
                || "runtime".equals(component) || "updater".equals(component)
                || "startup".equals(component) || "spruthub.state".equals(component)
                || "spruthub.recovery".equals(component) || "spruthub.transport".equals(component)
                || "spruthub.session".equals(component);
    }

    private static void writeLine(File file, Level level, String component, String rawMessage, long timestamp, long uptimeMs) {
        writeLine(file, level, component, rawMessage, timestamp, uptimeMs, true);
    }
    private static void writeLine(File file, Level level, String component, String rawMessage, long timestamp, long uptimeMs, boolean append) {
        String message = "session=" + CausalDiagnostics.session() + ", " + sanitize(rawMessage);
        String line = timestamp + "\t" + uptimeMs
                + "\t" + level.name() + "\t" + sanitize(component).replace('\t', ' ').replace('\r', ' ').replace('\n', ' ').replace('\0', ' ')
                + "\t" + message.replace("\r", "")
                .replace("\n", "\\n").replace("\t", " ").replace('\0', ' ') + "\n";
        try {
            if (append) {
                // Normal calls already run on the serial writer under DISK_LOCK. Repair a
                // previous interrupted write before it can absorb the next process header.
                try {
                    long discarded = CompleteJournalFile.repairTail(file);
                    if (discarded > 0) { repairedTails.incrementAndGet(); repairedTailBytes.addAndGet(discarded); }
                } catch (IOException repairFailed) { repairFailures.incrementAndGet(); throw repairFailed; }
            }
            try (FileOutputStream output = new FileOutputStream(file, append)) {
                output.write(line.getBytes(StandardCharsets.UTF_8));
                output.flush();
                if (level == Level.ERROR || component.startsWith("incident")) output.getFD().sync();
                lastPersistedElapsed = SystemClock.elapsedRealtime();
            }
        } catch (IOException failure) {
            diskFailures.incrementAndGet(); lastDiskFailure = failure.getClass().getSimpleName();
        }
    }

    @Nullable
    private static File journalFileLocked() {
        Context context = appContext;
        if (context == null) return null;
        File directory = new File(context.getFilesDir(), "diagnostics");
        if (!CompleteJournalFile.ensureDirectory(directory)) return null;
        return new File(directory, processFile("journal"));
    }

    static String processFile(String kind) {
        return kind + (dezz.status.widget.AppProcessPolicy.isHudProcess() ? "-hud" : "") + ".log";
    }

    private static List<Entry> readEntries(File file) {
        ArrayList<Entry> result = new ArrayList<>();
        if (!file.isFile()) return result;
        try {
            DiagnosticFileSnapshot snapshot = DiagnosticFileSnapshot.read(file, 1_600_000);
            for (String line : snapshot.text.split("\n")) {
                Entry entry = parse(line);
                if (entry != null) result.add(entry);
                else if (!line.isEmpty()) malformedReadObservations.incrementAndGet();
            }
        } catch (IOException unavailable) { diskFailures.incrementAndGet(); lastDiskFailure = unavailable.getClass().getSimpleName(); }
        return result;
    }

    private static void rotateLocked(@NonNull File file) {
        rotateLocked(file, ROTATE_AT_BYTES, KEEP_TAIL_BYTES);
    }

    private static void rotateLocked(@NonNull File file, long maximumBytes, int keepBytes) {
        if (!file.isFile() || file.length() < maximumBytes) return;
        File replacement = new File(file.getParentFile(), file.getName() + ".next");
        try (RandomAccessFile input = new RandomAccessFile(file, "r");
             FileOutputStream output = new FileOutputStream(replacement, false)) {
            long start = Math.max(0L, input.length() - keepBytes);
            input.seek(start);
            if (start > 0L) input.readLine();
            byte[] buffer = new byte[16_384];
            int read;
            while ((read = input.read(buffer)) > 0) output.write(buffer, 0, read);
            output.flush();
        } catch (IOException failure) {
            diskFailures.incrementAndGet(); lastDiskFailure = failure.getClass().getSimpleName();
            //noinspection ResultOfMethodCallIgnored
            replacement.delete();
            return;
        }
        if (!replacement.renameTo(file)) {
            diskFailures.incrementAndGet(); lastDiskFailure = "rotation_rename_failed";
            //noinspection ResultOfMethodCallIgnored
            replacement.delete();
        }
    }

    @Nullable
    private static Entry parse(@NonNull String line) {
        String[] values = DiagnosticRecordFormat.fields(line);
        if (values == null) return null;
        try {
            return new Entry(Long.parseLong(values[0]), Long.parseLong(values[1]),
                    Level.parse(values[2]), values[3], values[4]);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    @NonNull
    private static String sanitize(@Nullable String raw) {
        String value = raw == null ? "" : raw;
        value = INTENT_BEARER.matcher(value).replaceAll(".x<hidden>");
        value = SECRET_ASSIGNMENT.matcher(value).replaceAll("$1=<hidden>");
        value = MAC_ADDRESS.matcher(value).replaceAll("**:**:**:**:**:**");
        value = LONG_CREDENTIAL.matcher(value).replaceAll("<hidden>");
        if (value.length() > MAX_MESSAGE_CHARS) {
            value = value.substring(0, MAX_MESSAGE_CHARS) + "…";
        }
        return value;
    }

    /** Applies the same privacy filter before another diagnostic component persists text. */
    @NonNull
    public static String redact(@Nullable String raw) {
        return sanitize(raw);
    }

    @NonNull
    private static String environmentLocked() {
        Context context = appContext;
        Runtime runtime = Runtime.getRuntime();
        long freeMb = runtime.freeMemory() / 1_048_576L;
        long totalMb = runtime.totalMemory() / 1_048_576L;
        String version = context == null ? "unknown"
                : VersionGetter.getAppVersionName(context);
        return "app=" + version + ", Android=" + Build.VERSION.RELEASE
                + "/SDK" + Build.VERSION.SDK_INT + ", device="
                + Build.MANUFACTURER + " " + Build.MODEL + ", uptime="
                + SystemClock.elapsedRealtime() + "ms, memory=" + freeMb + "/"
                + totalMb + "MiB";
    }
}
