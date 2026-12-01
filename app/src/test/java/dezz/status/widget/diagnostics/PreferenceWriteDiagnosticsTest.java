package dezz.status.widget.diagnostics;

import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public final class PreferenceWriteDiagnosticsTest {
    @Before public void reset() { PreferenceWriteDiagnostics.clear(); PreferenceWriteDiagnostics.setEnabled(true); }

    @Test public void outstandingCommitSeparatesGateWaitFromDelegateTime() {
        long id = PreferenceWriteDiagnostics.begin("DE:phone_telemetry", "commit", 100, 21);
        assertTrue(PreferenceWriteDiagnostics.snapshot(130).contains("phase=gate_wait"));
        PreferenceWriteDiagnostics.delegated(id, 140);
        String active = PreferenceWriteDiagnostics.snapshot(200);
        assertTrue(active.contains("owner=DE:phone_telemetry"));
        assertTrue(active.contains("thread_id=21"));
        assertTrue(active.contains("phase=delegate_started, age_ms=100, gate_wait_ms=40, api_ms=-1"));
        PreferenceWriteDiagnostics.finish(id, "returned_true", 1_100);
        String done = PreferenceWriteDiagnostics.snapshot(1_200);
        assertTrue(done.contains("pref_active=0"));
        assertTrue(done.contains("phase=returned_true"));
        assertTrue(done.contains("gate_wait_ms=40, api_ms=960"));
    }

    @Test public void applyReturnExplicitlyDoesNotClaimAsyncDurability() {
        long id = PreferenceWriteDiagnostics.begin("DE:preferences", "apply", 10, 1);
        PreferenceWriteDiagnostics.delegated(id, 11);
        PreferenceWriteDiagnostics.finish(id, "apply_returned", 12);
        String text = PreferenceWriteDiagnostics.snapshot(30);
        assertTrue(text.contains("phase=apply_returned"));
        assertTrue(text.contains("disk_completion=unknown"));
        assertTrue(text.contains("fsync_owner_attribution=candidate_only"));
    }

    @Test public void opaqueNamespacesAndOutcomesCannotInjectPrivateText() {
        String secret = "token-secret-value\nOTHER fake";
        assertEquals("CE:unknown", PreferenceWriteDiagnostics.owner(secret, false));
        assertEquals("DE:phone_telemetry", PreferenceWriteDiagnostics.owner("ru.natro.statuswidget_phone_telemetry", true));
        long id = PreferenceWriteDiagnostics.begin(secret, secret, 1, 2);
        PreferenceWriteDiagnostics.finish(id, secret, 3);
        String text = PreferenceWriteDiagnostics.snapshot(4);
        assertFalse(text.contains(secret)); assertFalse(text.contains("token-secret"));
        assertTrue(text.contains("owner=UNKNOWN:unknown")); assertTrue(text.contains("phase=threw"));
    }

    @Test public void boundedTrackingAndSnapshotExposeOmission() {
        for (int i=0; i<40; i++) PreferenceWriteDiagnostics.begin("DE:preferences", "commit", i, i+1);
        String pending = PreferenceWriteDiagnostics.snapshot(100);
        assertTrue(pending.contains("pref_active=16"));
        assertTrue(pending.contains("pref_active_evicted=24"));
        assertTrue(pending.contains("pref_active_omitted="));
        assertTrue(pending.length() <= 3_500);
        PreferenceWriteDiagnostics.clear();
        for (int i=0; i<70; i++) {
            long id=PreferenceWriteDiagnostics.begin("DE:preferences", "apply", i, 1);
            PreferenceWriteDiagnostics.finish(id,"apply_returned",i+1);
        }
        String recent=PreferenceWriteDiagnostics.snapshot(100);
        assertTrue(recent.contains("pref_recent_retained=32"));
        assertTrue(recent.contains("pref_recent_evicted=38"));
        assertTrue(recent.contains("pref_recent_omitted="));
        assertTrue(recent.length() <= 3_500);
    }

    @Test public void lateReturnsAfterClearCannotOverwriteNewTracing() {
        long old = PreferenceWriteDiagnostics.begin("DE:preferences", "commit", 1, 1);
        PreferenceWriteDiagnostics.clear();
        long fresh = PreferenceWriteDiagnostics.begin("DE:phone_telemetry", "commit", 2, 2);
        assertNotEquals(old, fresh);
        PreferenceWriteDiagnostics.finish(old, "returned_true", 3);
        String text=PreferenceWriteDiagnostics.snapshot(4);
        assertTrue(text.contains("pref_completed=0, pref_active=1"));
        assertFalse(text.contains("owner=DE:preferences"));
        PreferenceWriteDiagnostics.finish(fresh,"returned_false",5);
        assertTrue(PreferenceWriteDiagnostics.snapshot(6).contains("phase=returned_false"));
    }

    @Test public void backupFlushHasItsOwnOperationKind() {
        long id=PreferenceWriteDiagnostics.begin("CE:natro_file_manager_v1","backup_flush",20,5);
        PreferenceWriteDiagnostics.delegated(id,21);
        PreferenceWriteDiagnostics.finish(id,"returned_true",22);
        assertTrue(PreferenceWriteDiagnostics.snapshot(23).contains("op=backup_flush"));
    }

    @Test public void staleExternalEnabledReadCannotAdmitAnOperationAfterDisable() {
        boolean previouslyObservedEnabled=true; // Caller was preempted after its outer flag read.
        PreferenceWriteDiagnostics.setEnabled(false);
        assertTrue(previouslyObservedEnabled);
        assertEquals(0,PreferenceWriteDiagnostics.begin("DE:preferences","commit",1,1));
        PreferenceWriteDiagnostics.setEnabled(true);
        assertTrue(PreferenceWriteDiagnostics.snapshot(2).contains("pref_started=0"));
    }
}
