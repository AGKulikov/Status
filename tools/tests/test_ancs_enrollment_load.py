"""Replay the production enrollment loader with delayed local reads and no BLE device."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_map_visibility_recovery import ROOT, method


class EnrollmentLoadTest(unittest.TestCase):
    def test_load_retry_terminal_and_redacted_diagnostics(self):
        sources = ROOT / "app/src/main/java"
        package = "dezz.status.widget.phone.transport.v2.android"
        directory = sources / package.replace(".", "/")
        source = (directory / "AndroidCentralTransportV2.java").read_text()
        store = (directory / "AndroidIphoneBleStateStoreV2.java").read_text()
        methods = method(store, "public boolean requiresRouteAEnrollmentCheck(")
        for signature in [
            "private static final class EnrollmentRecords",
            "private void startRouteAfterEnrollmentLoad(",
            "private void loadEnrollmentAttempt(",
            "private boolean currentEnrollmentLoad(",
            "private void enrollmentLoadFailed(",
            "private void retirePendingEnrollmentLoad(",
            "private EnrollmentRecords readEnrollmentRecords(",
            "private void installEnrollmentRecords(",
            "private static boolean recordMatchesEnrollmentContext(",
        ]:
            methods += "\n" + method(source, signature)
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "LoadReplay.java"
            path.write_text(HARNESS.replace("/*PRODUCTION*/", methods))
            subprocess.run(["javac", "-encoding", "UTF-8", "-d", temp, "-sourcepath", str(sources),
                            str(path)], check=True)
            subprocess.run(["java", "-ea", "-cp", temp, package + ".LoadReplay"], check=True)


HARNESS = r"""
package dezz.status.widget.phone.transport.v2.android;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import dezz.status.widget.phone.transport.v2.*;

public class LoadReplay {
    static final String PHONE = "11:22:33:44:55:66", LOCATOR = "22:33:44:55:66:77";
    static final UUID ANDROID = UUID.randomUUID(), HELPER = UUID.randomUUID();
    static IphoneLeEnrollmentRecordV2 record(UUID id) {
        byte[] fixture = new byte[32];
        Arrays.fill(fixture, (byte) 1);
        return new IphoneLeEnrollmentRecordV2(PHONE, LOCATOR, id, ANDROID, fixture, 1L);
    }
    static class Storage {
        String active = record(HELPER).encode(), pending, android = ANDROID.toString();
        int reads, locked;
        boolean hasPhoneBleV2PendingEnrollmentRecord() { return pending != null; }
        boolean hasPhoneBleV2EnrollmentRecord() { return active != null; }
        String phoneBleV2AndroidInstallationId() { return android; }
        String phoneBleV2PendingEnrollmentRecord() { return pending; }
        String phoneBleV2EnrollmentRecord() { return ++reads <= locked ? "" : active; }
    }
    static class Queue {
        ArrayDeque<Runnable> todo = new ArrayDeque<>();
        long time;
        void execute(Runnable action) { todo.add(action); }
        void post(Runnable action) { todo.add(action); }
        boolean postDelayed(Runnable action, long delay) {
            time += delay;
            todo.add(action);
            return true;
        }
        void step() { todo.remove().run(); }
        void run() {
            int limit = 30;
            while (!todo.isEmpty()) {
                if (--limit == 0) throw new AssertionError("unbounded recovery");
                step();
            }
        }
    }
    static class IphoneTransportSessionListenerV2 {
        int errors;
        IphoneTransportErrorV2.Kind failure;
        void onError(IphoneTransportErrorV2 error) {
            errors++;
            failure = error.kind;
            assert !error.retryable;
        }
        void onPlatformDiagnostic(IphoneBleMode m, BleRouteEpoch epoch, String detail) {
            assert !detail.contains(PHONE) && !detail.contains(LOCATOR);
            assert !detail.contains(HELPER.toString()) && !detail.contains(ANDROID.toString());
        }
    }
    int starts;
    AndroidCentralRoute.State state;
    Queue main = new Queue(), enrollmentIo = main;
    Storage preferences = new Storage();
    IphoneTransportStartRequest startRequest = new IphoneTransportStartRequest(
            new BleRouteEpoch(123, 1L), PHONE, "", true, 0L,
            IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY);
    IphoneTransportSessionListenerV2 listener = new IphoneTransportSessionListenerV2();
    long enrollmentLoadGeneration, enrollmentPresenceAt;
    boolean closed, ingressFrozen, enrollmentReadPending, enrollmentRecordPending;
    boolean clearStalePendingAfterActiveProof;
    AtomicLong diagnosticSinkFailures = new AtomicLong();
    IphoneLeEnrollmentRecordV2 pendingEnrollmentRecord, activeEnrollmentRecord, enrollmentRecord;
    IphoneBleMode mode() { return IphoneBleMode.ANDROID_CENTRAL; }
    void apply(BleRouteTransition<AndroidCentralRoute.State> t) { state = t.state; starts++; }
    void begin() { startRouteAfterEnrollmentLoad(startRequest, listener); }
    void run() { begin(); main.run(); }
    /*PRODUCTION*/

    public static void main(String[] args) {
        LoadReplay a = new LoadReplay();
        a.preferences.locked = 2;
        assert a.requiresRouteAEnrollmentCheck(PHONE, ANDROID.toString()) && a.preferences.reads == 0;
        a.run();
        assert a.starts == 1 && a.preferences.reads == 3 && a.main.time == 2000;
        assert a.enrollmentRecord.helperInstallationId.equals(HELPER) && a.listener.errors == 0;
        LoadReplay b = new LoadReplay();
        b.preferences.locked = 99;
        b.run();
        assert b.starts == 0 && b.listener.errors == 1 && b.preferences.reads == 4 && b.main.time == 5000;
        assert b.listener.failure == IphoneTransportErrorV2.Kind.ENROLLMENT_UNAVAILABLE;
        LoadReplay c = new LoadReplay();
        c.preferences.pending = "";
        c.run();
        assert c.starts == 0 && c.listener.errors == 1 && c.enrollmentRecord == null;
        LoadReplay d = new LoadReplay();
        d.preferences.android = UUID.randomUUID().toString();
        d.run();
        assert d.starts == 0 && d.listener.failure == IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED;
        assert d.preferences.reads == 1 && d.main.time == 0L;
        for (int step = 0; step <= 2; step++) {
            LoadReplay e = new LoadReplay();
            e.preferences.locked = 1;
            e.begin();
            for (int i = 0; i < step; i++) e.main.step();
            e.retirePendingEnrollmentLoad(new BleRouteEpoch(123, 2L));
            assert e.enrollmentReadPending;
            e.retirePendingEnrollmentLoad(e.startRequest.epoch);
            e.ingressFrozen = true;
            assert !e.enrollmentReadPending && e.state.epoch.equals(e.startRequest.epoch);
            var off = AndroidCentralRoute.radioOff(e.state, e.startRequest.epoch);
            assert off.accepted && off.state.phase == AndroidCentralRoute.Phase.WAIT_RADIO;
            e.main.run();
            assert e.starts == 0 && e.listener.errors == 0 && e.enrollmentRecord == null;
        }
        LoadReplay f = new LoadReplay();
        f.preferences.pending = record(UUID.randomUUID()).encode();
        f.run();
        assert f.starts == 1 && f.enrollmentRecordPending && f.activeEnrollmentRecord != null;
        LoadReplay g = new LoadReplay();
        g.preferences.active = null;
        assert !g.requiresRouteAEnrollmentCheck(PHONE, ANDROID.toString());
        g.run();
        assert g.starts == 0 && g.listener.errors == 1 && g.main.time == 0L;
        LoadReplay h = new LoadReplay();
        h.preferences.pending = "malformed";
        h.run();
        assert h.starts == 0 && h.listener.errors == 1 && h.main.time == 0L;
        byte[] reply = new byte[IphoneLeEnrollmentProtocolV2.AUTH_FRAME_BYTES];
        reply[0] = 1;
        reply[1] = IphoneLeEnrollmentProtocolV2.KIND_ROUTINE_PROOF;
        java.nio.ByteBuffer.wrap(reply, 2, 16)
                .putLong(HELPER.getMostSignificantBits()).putLong(HELPER.getLeastSignificantBits());
        var current = record(HELPER);
        var next = record(UUID.randomUUID());
        assert EnrolledHelperRecovery.rejection(reply, LOCATOR, null, current).equals("proof_not_verified");
        assert EnrolledHelperRecovery.rejection(reply, LOCATOR, null, next).equals("other_helper_claim");
        assert EnrolledHelperRecovery.rejection(reply, LOCATOR, next, current)
                .equals("previous_helper_claim_during_replacement");
        assert EnrolledHelperRecovery.rejection(reply, PHONE, null, current).equals("locator_mismatch");
        assert EnrolledHelperRecovery.rejection(new byte[0], LOCATOR, null, current).equals("invalid_reply");
    }
}
"""
