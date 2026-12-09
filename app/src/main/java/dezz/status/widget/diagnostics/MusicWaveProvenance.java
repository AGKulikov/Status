/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

/** Last native observation only; a PID seen in logcat is not a live-process probe.
 * Equal-clock events from different PIDs remain ambiguous, rather than arrival ordered. */
final class MusicWaveProvenance {
    private long latestPid = -1, latestElapsed = -1, latestReceived = -1;
    private boolean pidConflict;

    synchronized void observe(long pid, long elapsed, long receivedAt) {
        if (pid < 0 || elapsed < 0 || receivedAt < elapsed) return;
        if (elapsed > latestElapsed) {
            latestPid = pid;
            latestElapsed = elapsed;
            latestReceived = receivedAt;
            pidConflict = false;
        } else if (elapsed == latestElapsed && pid != latestPid) {
            pidConflict = true;
        }
    }

    synchronized String describe(long now) {
        return ", latest_observed_native_pid=" + (pidConflict ? -1 : latestPid)
                + ", latest_observed_native_elapsed_ms=" + latestElapsed
                + ", latest_observed_native_age_ms=" + age(now, latestElapsed)
                + ", latest_native_receipt_delay_ms=" + age(latestReceived, latestElapsed)
                + ", native_pid_order=" + (latestElapsed < 0 ? "unknown" : pidConflict ? "same_clock_conflict" : "unique_at_latest_clock")
                + ", observed_pid_is_current_process=unknown, current_playback_queue_mode=UNKNOWN";
    }

    synchronized String describeEvidence(String name, long pid, long elapsed, long receivedAt) {
        String relation = latestElapsed < 0 || elapsed < 0 || pidConflict || elapsed > latestElapsed
                ? "unknown" : pid == latestPid ? "same_last_observed_pid" : "different_last_observed_pid";
        return ", last_" + name + "_process_relation=" + relation
                + ", last_" + name + "_newer_native_event_ms=" + age(latestElapsed, elapsed)
                + ", last_" + name + "_receipt_delay_ms=" + age(receivedAt, elapsed);
    }

    private static long age(long now, long then) {
        return then < 0 || now < then ? -1 : now - then;
    }
}
