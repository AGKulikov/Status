/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import dezz.status.widget.BuildConfig;
import dezz.status.widget.phone.PhoneConnectionJournal;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Fixed allowlist only: never sweeps private files, preferences, credentials or backup WALs. */
public final class DiagnosticBundle {
    private DiagnosticBundle() {}
    public static File create(Context context) {
        File directory = new File(context.getCacheDir(), "exports");
        if (!directory.isDirectory() && !directory.mkdirs()) return null;
        File target;
        try { target = File.createTempFile("Natro-diagnostics-", ".zip", directory); }
        catch (IOException unavailable) { return null; }
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(target))) {
            JSONObject manifest = new JSONObject().put("schema", 1).put("version", BuildConfig.VERSION_NAME)
                    .put("version_code", BuildConfig.VERSION_CODE).put("session", CausalDiagnostics.session())
                    .put("wall_ms", System.currentTimeMillis()).put("elapsed_ms", SystemClock.elapsedRealtime())
                    .put("uptime_ms", SystemClock.uptimeMillis()).put("debug_enabled", DiagnosticJournal.isEnabled())
                    .put("main_flush_complete", DiagnosticJournal.awaitPendingWrites())
                    .put("recorder_flush_complete", ActionRecorder.awaitPendingWrites())
                    .put("foreign_process_flush", "not_requested; complete persisted lines only; live tail may be missing")
                    .put("journal_writer", DiagnosticJournal.queueState()).put("action_writer", ActionRecorder.writerState())
                    .put("system_process_observer", SystemProcessDiagnostics.state())
                    .put("music_wave_observer", MusicWaveDiagnostics.state())
                    .put("expanded_capture", PrivilegedActionCollector.state())
                    .put("recorder_active", ActionRecorder.isRecording())
                    .put("read_logs_granted", granted(context, "android.permission.READ_LOGS"))
                    .put("dump_granted", granted(context, "android.permission.DUMP"))
                    .put("limits", "bounded tails; old events rotate; disabled debug cannot be reconstructed; no raw system logcat")
                    .put("interpretation", "last observed state has explicit ages; external process cause and physical effect may remain unknown");
            JSONArray channels = new JSONArray();
            File diagnosticDirectory = new File(context.getFilesDir(), "diagnostics");
            for (String name : new String[]{"anr.log", "anr-hud.log", "journal.log", "journal-hud.log", "incidents.log", "incidents-hud.log", "crash.log", "crash-hud.log", "operations.log", "operations-hud.log", "panel.log", "panel-hud.log"}) {
                JSONObject entry = new JSONObject().put("name", name);
                File source = new File(diagnosticDirectory, name);
                if (!source.isFile()) entry.put("state", "missing; never written, cleared, or process not started");
                else try {
                    DiagnosticFileSnapshot snapshot = DiagnosticFileSnapshot.read(source, 1_600_000);
                    byte[] bytes = redactLines(snapshot.text).getBytes(StandardCharsets.UTF_8);
                    put(zip, name, bytes);
                    entry.put("state", bytes.length == 0 ? "empty" : "present").put("bytes", bytes.length)
                            .put("sha256", digest(bytes)).put("source_bytes", snapshot.sourceBytes)
                            .put("partial_tail_bytes_skipped", snapshot.partialTailBytes).put("truncated", snapshot.truncated)
                            .put("modified_wall_ms", source.lastModified())
                            .put("malformed_complete_lines", DiagnosticRecordFormat.malformedLines(snapshot.text))
                            .put("malformed_lines_preserved_redacted", true);
                } catch (Exception failure) { entry.put("state", "read_failed").put("error", CausalDiagnostics.failure(failure)); }
                channels.put(entry);
            }
            add(zip, channels, "README.txt", "Natro diagnostic bundle\n"
                    + "journal*.log: wall_ms, elapsed_ms, level, component, message separated by TAB; escaped \\n inside messages.\n"
                    + "Correlate process session + trace/root/parent; do not compare uptime across reboots.\n"
                    + "journal-receipts counts three allowlisted routine broadcast receipt envelopes, not equal payloads; first receipt stays, repeat_count excludes it. First/last repeat clocks describe the event window, not the later flush. Pending RAM counts flush on export; process loss can lose an unfinished window.\n"
                    + "incidents*.log retain state/thread snapshots separately from routine rotation.\n"
                    + "phone-incidents.txt retains the last three ANCS failure snapshots with up to 128 preceding redacted lines, even without full debug.\n"
                    + "phone-startup.txt independently retains four process starts: first 64, last 128 and reserved 64 startup milestones within 120 seconds, at most 768 characters per record; seven timed checkpoints plus one first READY flush.\n"
                    + "operations*.log retain bounded startup, HUD/LCA, TSR, Navigator, ANCS and external-process lifecycle evidence; debug must be enabled.\n"
                    + "panel*.log: independent 384 kB rolling history of instrument launch, DIM, OEM and TSR events. Debug required. Window and mode do not prove physical presentation.\n"
                    + "manifest.json lists permissions, writer losses, limits, missing channels and SHA-256.\n"
                    + "Snapshots are not atomic between processes; absent events are not proof of no event.\n"
                    + "Shell/API acknowledgement does not prove physical effect; old/missing samples are unknown.\n");
            add(zip, channels, "observations.txt", DiagnosticJournal.isEnabled() ? CausalDiagnostics.snapshot() : "debug_disabled\n");
            add(zip, channels, "phone.txt", PhoneConnectionJournal.tailText(1600));
            add(zip, channels, "phone-incidents.txt", PhoneConnectionJournal.incidentText());
            add(zip, channels, "phone-startup.txt", PhoneConnectionJournal.startupText());
            manifest.put("phone_startup_retention", "last 4 process sessions; first 64 + tail 128 + reserved 64 milestones; 768 characters per record; 120000 ms; checkpoints +1/+3/+8/+15/+30/+60/+120s plus one first ROUTE_READY, max 8 automatic attempts; manual clear urgent; gaps and pending writes explicit; not complete history");
            // Reads/merge can discover damaged or duplicate records. Capture their counters
            // after all phone exports, not before the evidence which raised them was read.
            manifest.put("phone_writer", PhoneConnectionJournal.writerState())
                    .put("phone_writer_capture_stage", "after_phone_channels; snapshot_not_atomic")
                    .put("phone_writer_elapsed_ms", SystemClock.elapsedRealtime());
            add(zip, channels, "actions-tail.txt", "Limit: last 64000 characters; latest RECORDED action session, possibly historical; not necessarily current process. Check timestamps.\n" + ActionRecorder.latestTimeline(64000));
            manifest.put("channels", channels);
            put(zip, "manifest.json", manifest.toString(2).getBytes(StandardCharsets.UTF_8));
            return target;
        } catch (Exception failure) {
            target.delete();
            DiagnosticJournal.warn("diagnostic-export", "failed error=" + CausalDiagnostics.failure(failure));
            return null;
        }
    }
    static String redactLines(String text) {
        StringBuilder safe = new StringBuilder();
        for (String line : text.split("\n")) safe.append(DiagnosticJournal.redact(line)).append('\n');
        return safe.toString();
    }
    private static boolean granted(Context c, String permission) { return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED; }
    private static void add(ZipOutputStream zip, JSONArray channels, String name, String text) throws Exception {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8); put(zip, name, bytes);
        channels.put(new JSONObject().put("name", name).put("state", bytes.length == 0 ? "empty" : "present")
                .put("bytes", bytes.length).put("sha256", digest(bytes)));
    }
    private static void put(ZipOutputStream zip, String name, byte[] bytes) throws Exception {
        zip.putNextEntry(new ZipEntry(name)); zip.write(bytes); zip.closeEntry();
    }
    static String digest(byte[] bytes) throws Exception {
        StringBuilder result = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes)) result.append(String.format(Locale.ROOT, "%02x", b & 255));
        return result.toString();
    }
}
