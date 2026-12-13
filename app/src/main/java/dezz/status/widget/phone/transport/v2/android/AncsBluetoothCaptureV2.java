/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import android.content.Context;
import android.os.Process;
import android.os.SystemClock;
import dezz.status.widget.adb.AdbShellResult;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.shell.AdbTransport;

import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Read-only, opt-in postmortem. A delayed result can only reach the original journal generation. */
final class AncsBluetoothCaptureV2 {
    private static final String LOG = "logcat -b main -b system -d -t 3000 -v threadtime -v epoch "
            + "BluetoothGatt:D bt_bta_gattc:V bt_stack:V bt_l2cap:V bt_btif:V '*:S'";
    private static final String DUMP = "dumpsys -t 4 bluetooth_manager";
    private static final Gate GATE = new Gate();

    private AncsBluetoothCaptureV2() {}

    // No queue of closures holding peer information. One short-lived worker per accepted incident.
    static final class Gate {
        private boolean running;
        private long last = -1L;
        synchronized String acquire(long now) {
            if (running) return "busy";
            if (last >= 0L && now >= last && now - last < TimeUnit.SECONDS.toMillis(15)) {
                return "cooldown";
            }
            last = now;
            running = true;
            return "scheduled";
        }
        synchronized void done() { running = false; }
    }

    static String request(Context app, String id, long generation, String peer, int status,
                          long firstCall, long received, long wallAtReceipt, long startOffset) {
        if (generation < 0L) return "disabled";
        if (generation != DiagnosticJournal.recordingGeneration()) return "invalidated";
        if (peer == null || peer.isEmpty()) return "no_peer";
        long now = SystemClock.elapsedRealtime();
        if (firstCall <= 0L || received < firstCall || now < received || now - received > 5000L) {
            return "stale_time";
        }
        long offset = wallAtReceipt - received;
        if (startOffset == 0L || Math.abs(startOffset - offset) > 100L) return "clock_changed";
        String admission = GATE.acquire(now);
        if (!"scheduled".equals(admission)) return admission;
        try {
            Thread worker = new Thread(() -> {
                try {
                    BooleanSupplier current = () -> generation == DiagnosticJournal.recordingGeneration()
                            && Math.abs(System.currentTimeMillis() - SystemClock.elapsedRealtime() - offset) <= 100L;
                    if (!current.getAsBoolean()) {
                        publish(generation, id, received, "capture=clock_changed");
                        return;
                    }
                    String detail;
                    try (AdbTransport adb = AdbTransport.connectSavedLocal(app)) {
                        detail = "adb_path=" + adb.evidenceSource() + ", "
                                + collect(adb::execRaw, current, peer, status, Process.myPid(),
                                        firstCall + offset, wallAtReceipt);
                    } catch (AdbTransport.EvidenceUnavailable unavailable) {
                        detail = "capture=adb_" + unavailable.reason;
                    } catch (Exception unavailable) {
                        detail = "capture=adb_unavailable";
                    }
                    publish(generation, id, received, current.getAsBoolean() ? detail : "capture=clock_changed");
                } catch (RuntimeException ignored) {
                    // Failure of diagnostics cannot fail the process or post anything to the BLE reducer.
                } finally {
                    GATE.done();
                }
            }, "natro-ancs-evidence");
            worker.setDaemon(true);
            worker.start();
            return admission;
        } catch (RuntimeException failure) {
            GATE.done();
            return "worker_unavailable";
        }
    }

    private static void publish(long generation, String id, long received, String detail) {
        DiagnosticJournal.recordBluetoothEvidence(generation, id + ", evidence_delay_ms="
                + Math.max(0L, SystemClock.elapsedRealtime() - received) + ", " + detail
                + ", cause=unknown");
    }

    interface Reader {
        void read(String command, Consumer<byte[]> sink, long timeoutMs) throws Exception;
    }

    static String collect(Reader reader, BooleanSupplier current, String peer, int status,
                          int pid, long firstWall, long callbackWall) {
        if (!current.getAsBoolean()) return "capture=invalidated";
        AncsStackEvidenceV2 evidence = new AncsStackEvidenceV2(firstWall, callbackWall);
        String log;
        try {
            AdbShellResult.Result lines = read(reader, LOG, 128 * 1024, 2500L);
            String problem = problem(lines);
            if (problem != null) {
                log = "logcat=" + problem;
            } else {
                int client = evidence.clientIf(lines.output, pid, status, peer);
                log = "logcat=read, client_if=" + (client > 0 ? Integer.toString(client)
                        : client == AncsStackEvidenceV2.AMBIGUOUS_CLIENT ? "ambiguous" : "unknown")
                        + ", " + evidence.logcat(lines.output, client);
            }
        } catch (Exception unavailable) {
            // Deadline/transport failure can invalidate this socket. Never retry a sent command.
            return "logcat=read_failed, dump=skipped";
        }
        if (!current.getAsBoolean()) return "capture=invalidated";
        try {
            AdbShellResult.Result dump = read(reader, DUMP, 1024 * 1024, 5500L);
            String problem = problem(dump);
            if (problem != null) return log + ", dump=" + problem;
            if (dump.output.contains("DUMP TIMEOUT") || dump.output.contains("DUMP FAILED")) {
                return log + ", dump=incomplete";
            }
            return log + ", dump=read, "
                    + evidence.connectionEvents(dump.output, peer)
                    + ", " + AncsHciSummaryV2.summarize(dump.output, peer, firstWall, callbackWall);
        } catch (Exception unavailable) {
            return log + ", dump=read_failed";
        }
    }

    private static AdbShellResult.Result read(Reader reader, String command, int limit, long timeout)
            throws Exception {
        AdbShellResult frame = new AdbShellResult(limit);
        reader.read(frame.wrap(command), frame::accept, timeout);
        return frame.finish();
    }

    private static String problem(AdbShellResult.Result result) {
        if (result.truncated) return "truncated";
        if (!result.began || result.exitCode == null) return "incomplete";
        if (result.output.contains("Permission Denial") || result.output.contains("Permission denied")) {
            return "denied";
        }
        if (!result.success()) return "exit_" + result.exitCode;
        return result.output.trim().isEmpty() ? "empty" : null;
    }
}
