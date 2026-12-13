/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import android.content.Context;
import android.os.Process;
import android.os.SystemClock;
import dezz.status.widget.adb.AdbShellResult;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.shell.AdbTransport;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Read-only, opt-in postmortem. A delayed result can only reach the original journal generation. */
final class AncsBluetoothCaptureV2 {
    private static final String LOG = "logcat -b main -b system -d -t 3000 -v threadtime -v epoch "
            + "BluetoothGatt:D bt_bta_gattc:V bt_stack:V bt_l2cap:V bt_btif:V '*:S'";
    private static final String DUMP = "dumpsys -t 4 bluetooth_manager";
    private static final Gate GATE = new Gate();

    private AncsBluetoothCaptureV2() {}

    enum Trigger {
        CONNECTION("connection", 15), SILENT("silent_registration_probe", 60), DESCRIPTOR("descriptor", 60);
        final String label;
        final long intervalMs;
        Trigger(String label, int seconds) {
            this.label = label;
            intervalMs = TimeUnit.SECONDS.toMillis(seconds);
        }
    }

    /** A second attempt on one GATT is not a new owner. Contains no Android references. */
    static final class Samples {
        // This is a conservative process fence, not a GATT handle. It changes before
        // another owner can start, and before each additional call on the same wrapper.
        private static final AtomicLong LATEST = new AtomicLong();
        private final boolean[] taken = new boolean[Trigger.values().length];
        private volatile long attempt = LATEST.incrementAndGet();

        void beforeReassert() { attempt = LATEST.incrementAndGet(); }

        long attempt() { return attempt; }
        static boolean latest(long number) { return number > 0L && number == LATEST.get(); }
    }

    // One reader per trigger. A long silent-probe read must not suppress a descriptor error,
    // and neither supplemental reader may use a connection slot. Never queue peer information.
    static final class Gate {
        private final boolean[] running = new boolean[Trigger.values().length];
        private final long[] next = new long[Trigger.values().length];
        synchronized String acquire(Trigger trigger, Samples samples, long now) {
            int slot = trigger.ordinal();
            if (samples.taken[slot]) return "already_sampled";
            if (running[slot]) return "busy";
            if (now < next[slot]) return "cooldown";
            next[slot] = now + trigger.intervalMs;
            running[slot] = true;
            if (trigger != Trigger.CONNECTION) samples.taken[slot] = true;
            return "scheduled";
        }
        synchronized void done(Trigger trigger) { running[trigger.ordinal()] = false; }
    }

    static String request(Context app, Trigger trigger, Samples samples, String id, long generation,
                          String peer, int status, long firstCall, long received, long wallAtReceipt,
                          long startOffset) {
        if (generation < 0L) return "disabled";
        if (generation != DiagnosticJournal.recordingGeneration()) return "invalidated";
        if (peer == null || peer.isEmpty()) return "no_peer";
        long now = SystemClock.elapsedRealtime();
        if (firstCall <= 0L || received < firstCall || now < received || now - received > 5000L) {
            return "stale_time";
        }
        long offset = wallAtReceipt - received;
        if (startOffset == 0L || Math.abs(startOffset - offset) > 100L) return "clock_changed";
        String admission = GATE.acquire(trigger, samples, now);
        if (!"scheduled".equals(admission)) return admission;
        long attempt = samples.attempt();
        try {
            Thread worker = new Thread(() -> {
                try {
                    BooleanSupplier current = () -> generation == DiagnosticJournal.recordingGeneration()
                            && Math.abs(System.currentTimeMillis() - SystemClock.elapsedRealtime() - offset) <= 100L;
                    if (!current.getAsBoolean()) {
                        publish(generation, trigger, id, received, "capture=clock_changed");
                        return;
                    }
                    String detail;
                    try (AdbTransport adb = AdbTransport.connectSavedLocal(app)) {
                        detail = "adb_path=" + adb.evidenceSource() + ", "
                                + collect(adb::execRaw, current, trigger, peer, status, Process.myPid(),
                                        firstCall + offset, wallAtReceipt, attempt);
                    } catch (AdbTransport.EvidenceUnavailable unavailable) {
                        detail = "capture=adb_" + unavailable.reason;
                    } catch (Exception unavailable) {
                        detail = "capture=adb_unavailable";
                    }
                    publish(generation, trigger, id, received, current.getAsBoolean() ? detail : "capture=clock_changed");
                } catch (RuntimeException ignored) {
                    // Failure of diagnostics cannot fail the process or post anything to the BLE reducer.
                } finally {
                    GATE.done(trigger);
                }
            }, "natro-ancs-evidence");
            worker.setDaemon(true);
            worker.start();
            return admission;
        } catch (RuntimeException failure) {
            GATE.done(trigger);
            return "worker_unavailable";
        }
    }

    private static void publish(long generation, Trigger trigger, String id, long received, String detail) {
        DiagnosticJournal.recordBluetoothEvidence(generation, id + ", trigger=" + trigger.label
                + ", evidence_delay_ms="
                + Math.max(0L, SystemClock.elapsedRealtime() - received) + ", " + detail
                + ", cause=unknown");
    }

    interface Reader {
        void read(String command, Consumer<byte[]> sink, long timeoutMs) throws Exception;
    }

    static String collect(Reader reader, BooleanSupplier current, Trigger trigger, String peer,
                          int status, int pid, long firstWall, long callbackWall) {
        return collect(reader, current, trigger, peer, status, pid, firstWall, callbackWall, 0L);
    }

    static String collect(Reader reader, BooleanSupplier current, Trigger trigger, String peer,
                          int status, int pid, long firstWall, long callbackWall, long attempt) {
        boolean contextOnly = trigger != Trigger.CONNECTION;
        boolean post133 = !contextOnly && status == 133 && attempt > 0L;
        if (!current.getAsBoolean()) return "capture=invalidated";
        AncsStackEvidenceV2 evidence = new AncsStackEvidenceV2(firstWall, callbackWall);
        String log;
        try {
            AdbShellResult.Result lines = read(reader, LOG, 128 * 1024, contextOnly ? 1500L : 2500L);
            String problem = problem(lines);
            if (problem != null) {
                log = "logcat=" + problem;
            } else if (contextOnly) {
                // A descriptor status and the absence of a callback are never connection statuses.
                log = "logcat=read, client_if=not_applicable, "
                        + evidence.peerContext(lines.output, pid, peer)
                        + ", " + evidence.logcat(lines.output, -1);
            } else {
                log = "logcat=read, " + evidence.connectionLogcat(lines.output, pid, status, peer);
            }
        } catch (Exception unavailable) {
            // Deadline/transport failure can invalidate this socket. Never retry a sent command.
            return "logcat=read_failed, dump=skipped";
        }
        if (!current.getAsBoolean()) return "capture=invalidated";
        if (post133 && Samples.latest(attempt)) {
            // The local host can deliver status 133 before the controller acknowledges
            // cancellation. Delay this worker's one existing dump, never the route FIFO.
            long remaining = AncsHciSummaryV2.POST_133_MS - (System.currentTimeMillis() - callbackWall);
            if (remaining > 0) {
                try {
                    Thread.sleep(Math.min(remaining, AncsHciSummaryV2.POST_133_MS));
                } catch (InterruptedException stopped) {
                    Thread.currentThread().interrupt();
                    return log + ", dump=interrupted";
                }
            }
            if (!current.getAsBoolean()) return "capture=invalidated";
        }
        try {
            AdbShellResult.Result dump = read(reader, contextOnly ? "dumpsys -t 2 bluetooth_manager" : DUMP,
                    1024 * 1024, contextOnly ? 3000L : 5500L);
            if (!current.getAsBoolean()) return "capture=invalidated";
            String problem = problem(dump);
            if (problem != null) return log + ", dump=" + problem;
            if (dump.output.contains("DUMP TIMEOUT") || dump.output.contains("DUMP FAILED")) {
                return log + ", dump=incomplete";
            }
            // Check after the complete dump has been read. If another call could
            // have contributed, retain only the original pre-callback observation.
            boolean follow = post133 && Samples.latest(attempt);
            String window = !post133 ? "" : follow ? ", hci_post_limit_ms=" + AncsHciSummaryV2.POST_133_MS
                    : ", hci_post=attempt_changed";
            return log + ", dump=read, "
                    + evidence.connectionEvents(dump.output, peer, !contextOnly)
                    + window + ", " + AncsHciSummaryV2.summarize(dump.output, peer, firstWall,
                            callbackWall, contextOnly, follow);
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
