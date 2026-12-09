/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import org.junit.Test;
import static org.junit.Assert.*;

public class MusicWaveProvenanceTest {
    @Test public void newerNativeProcessMakesOldQueueProvenanceExplicitWithoutCurrentModeClaim() {
        MusicWaveProvenance p = new MusicWaveProvenance();
        p.observe(10, 1000, 1050); p.observe(20, 2000, 2400);
        p.observe(10, 1500, 3000); // delayed logcat replay cannot rewind latest observed PID
        String queue = p.describeEvidence("applied", 10, 1000, 1050);
        assertTrue(queue.contains("different_last_observed_pid"));
        assertTrue(queue.contains("newer_native_event_ms=1000"));
        assertTrue(queue.contains("receipt_delay_ms=50"));
        String state = p.describe(4000);
        assertTrue(state.contains("latest_observed_native_pid=20"));
        assertTrue(state.contains("latest_observed_native_age_ms=2000"));
        assertTrue(state.contains("latest_native_receipt_delay_ms=400"));
        assertTrue(state.contains("current_playback_queue_mode=UNKNOWN"));
    }
    @Test public void equalClocksFromDifferentPidsAreAmbiguousUntilLaterEvidence() {
        MusicWaveProvenance p = new MusicWaveProvenance();
        p.observe(10, 1000, 1100); p.observe(20, 1000, 1300);
        assertTrue(p.describe(2000).contains("latest_observed_native_pid=-1"));
        assertTrue(p.describe(2000).contains("same_clock_conflict"));
        assertTrue(p.describeEvidence("applied", 10, 1000, 1100).contains("process_relation=unknown"));
        p.observe(20, 1001, 1500);
        assertTrue(p.describeEvidence("applied", 20, 1001, 1500).contains("same_last_observed_pid"));
        assertTrue(p.describe(2000).contains("observed_pid_is_current_process=unknown"));
    }
    @Test public void futureOrAbsentEvidenceCannotEstablishProcess() {
        MusicWaveProvenance p = new MusicWaveProvenance();
        p.observe(10, 1001, 1000); p.observe(-1, 5, 10); p.observe(10, -1, 10);
        assertTrue(p.describe(2000).contains("latest_observed_native_pid=-1"));
        assertTrue(p.describeEvidence("applied", -1, -1, -1).contains("process_relation=unknown"));
        assertTrue(p.describeEvidence("applied", -1, -1, -1).contains("receipt_delay_ms=-1"));
    }
    @Test public void noAgeIsInventedAfterClockRollback() {
        MusicWaveProvenance p = new MusicWaveProvenance();
        p.observe(10, 1000, 1100);
        assertTrue(p.describe(900).contains("latest_observed_native_age_ms=-1"));
        assertTrue(p.describeEvidence("applied", 10, 1001, 1100).contains("process_relation=unknown"));
    }
}
