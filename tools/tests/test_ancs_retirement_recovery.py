"""Replay actual Route-A retirement with delayed registration and failing diagnostics.

The reducer, process registration gate, passive registration probe and adapter methods are
production source. Only Android GATT calls, clock, timer delivery and listener sinks are
fixtures. These checks do not establish native client release or device FIELD acceptance.
"""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_map_visibility_recovery import method, ROOT
from test_311_recovery import CLOCK, HANDLER


class AncsRetirementRecoveryReplay(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory(prefix="natro-ancs-retirement-")
        cls.path = Path(cls.temp.name)
        source = (ROOT / "app/src/main/java/dezz/status/widget/phone/transport/v2/android/AndroidCentralTransportV2.java").read_text()
        signatures = [
            "private void stopOnMain(", "private void closeGattOwner(",
            "private void retireRegisteredGattOwner(", "private void closeAfterDisconnectTimeout(",
            "private void finishGattClose()", "private void maybeCompleteTeardown()",
            "private void retainOrReleaseProcessDrain()", "private void handleConnectionState(",
            "private boolean eligibleLateOwner(",
            "private void reportPlatformDiagnostic(", "private void traceLifecycle(",
            "private boolean currentEpoch(BleRouteToken",
        ]
        # Keeping the baseline runnable makes the previous deadlock independently reproducible.
        # Missing methods are never synthesized: without production recovery, the behavior fails.
        for signature in ["private void armQuarantinedRegistrationProbe(",
                          "private void probeQuarantinedRegistration(",
                          "private void cancelQuarantinedRegistrationProbe("]:
            if signature in source:
                signatures.append(signature)
        methods = "\n".join(method(source, signature) for signature in signatures)
        harness = r'''package dezz.status.widget.phone.transport.v2.android;
import android.os.*;
import dezz.status.widget.phone.transport.v2.*;
import java.util.*;
public class AncsRetirementReplay {
 static final long REGISTERED_GATT_RETIRE_SETTLE_MS=2000L;
 static final long QUARANTINED_REGISTRATION_PROBE_INTERVAL_MS=1000L;
 static final int PLATFORM_DIAGNOSTIC_LIMIT=1000;
 static class BluetoothProfile {static final int STATE_CONNECTED=2,STATE_DISCONNECTED=0;}
 static class BluetoothGatt {
  static final int GATT_SUCCESS=0;
  Object mClientIf=0;int connects,disconnects,closes;boolean failClose;
  boolean connect(){connects++;return true;}
  void disconnect(){disconnects++;}
  void close(){closes++;if(failClose)throw new IllegalStateException("close fixture");}
 }
 static class Adapter {boolean isEnabled(){return true;}}
 static class GattOwner {
  BleRouteToken ownerToken;BluetoothGatt gatt=new BluetoothGatt();
  final AncsConnectionAttemptV2 connectionAttempt=new AncsConnectionAttemptV2();
  boolean connected,closing,registrationProven,quarantinedBeforeRegistration;
  boolean retirementSettleRequested,waitingForProcessGate,callbackObserved;
  boolean registrationProbeStarted;long registrationProbeDeadlineMillis;
  Runnable registrationProbeTask;int registrationProbeReads;
  long disconnectRequestedAtMillis,connectGattStartedAtMillis;
  GattOwner(BleRouteToken token){ownerToken=token;}
 }
 static class PendingGattOperation {Object type;long startedElapsedMs;}
 static class CallbackDiagnostics {String snapshot(){return "fixture";}}
 static class Listener {
  String failDiagnostic="never";int diagnosticCalls,terminals;
  void onPlatformDiagnostic(IphoneBleMode m,BleRouteEpoch e,String detail){
   diagnosticCalls++;if(detail.contains(failDiagnostic))throw new IllegalStateException("platform sink fixture");
  }
  void onLocalTerminal(IphoneBleMode mode,BleRouteEpoch epoch){terminals++;}
 }
 static class Transport {
  final EnrolledConnectionRecoveryV2 enrolledRecovery = new EnrolledConnectionRecoveryV2();
  IphoneLeEnrollmentRecordV2 enrollmentRecord;
  AndroidCentralRoute.State state;GattOwner owner;Adapter adapter=new Adapter();
  final AncsRouteTimingV2 routeTiming=new AncsRouteTimingV2();
  Handler main=new Handler();Listener listener=new Listener();
  boolean closed=true,radioResetProven,ingressFrozen,processGateDrainRetained,scanRunning,enrollmentRecordPending;
  boolean radioEnabled(){return adapter.isEnabled();}
  Object processGateDrainWaiter=new Object();BleRouteEpoch radioOffTerminalEpoch,deferredStopTerminalEpoch;
  PendingGattOperation pendingGatt;CallbackDiagnostics callbackDiagnostics=new CallbackDiagnostics();
  java.util.concurrent.atomic.AtomicLong diagnosticSinkFailures=new java.util.concurrent.atomic.AtomicLong();
  int probes;List<String> decisions=new ArrayList<>();
  IphoneBleMode mode(){return IphoneBleMode.ANDROID_CENTRAL;}
  void diagnosticDecision(String event,String reason,String detail){decisions.add(event+":"+reason+":"+detail);}
  String connectionRecoverySnapshot(long now){return "passive fixture";}
  static String connectionTransitionDecision(BleRouteTransition<AndroidCentralRoute.State> t){return "fixture";}
  void cancelAllTimers(){}void dispatchMain(Runnable r){r.run();}
  void clearTelemetrySubscription(){}void clearCarRemoteChannel(){}void failPendingRouteControl(){}
  void closeAncsSession(){}void maybeRefreshGattCache(GattOwner o){}
  void noteCacheSensitiveFailure(GattOwner o,int status,String stage){}
  void reportError(IphoneTransportErrorV2.Kind k,String detail,boolean retryable){}
  GattRegistrationProbeV2.Result registeredClientIf(BluetoothGatt gatt){probes++;return GattRegistrationProbeV2.read(gatt);}
  void cancelWaitingGattOwner(GattOwner candidate){
   if(owner!=candidate||!candidate.waitingForProcessGate)return;
   ProcessGattRegistrationGateV2.cancelWaiter(candidate);owner=null;maybeCompleteTeardown();
  }
  void apply(BleRouteTransition<AndroidCentralRoute.State> t){
   if(!t.accepted)return;state=t.state;
   for(BleRouteEffect effect:t.effects){
    if(effect.type==BleRouteEffect.Type.CLOSE_GATT)closeGattOwner(effect.token,effect.detail);
    if(effect.type==BleRouteEffect.Type.STOP_SCAN)scanRunning=false;
    if(effect.type==BleRouteEffect.Type.REPORT_LOCAL_TERMINAL)listener.onLocalTerminal(mode(),state.epoch);
   }
  }
  METHODS
 }
 static void check(boolean v,String why){if(!v)throw new AssertionError(why+" at "+SystemClock.now);}
 static Transport fresh(Object clientIf){
  Handler.reset();SystemClock.now=10;
  Transport t=new Transport();
  AndroidCentralRoute.State s=AndroidCentralRoute.start(new IphoneTransportStartRequest(
   new BleRouteEpoch(11,13),"AA:BB:CC:DD:EE:FF","11111111-1111-1111-1111-111111111111",
   true,0,IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY)).state;
  t.state=AndroidCentralRoute.startupQuietElapsed(s,s.expected,true).state;
  t.owner=new GattOwner(t.state.expected);t.owner.gatt.mClientIf=clientIf;
  t.owner.connectGattStartedAtMillis=SystemClock.now;
  t.owner.connectionAttempt.started(t.state.expected,SystemClock.now,false);
  t.owner.connectionAttempt.returned(true);
  check(ProcessGattRegistrationGateV2.tryAcquire(t.owner),"exact initial native lease");return t;
 }
 static void assertSettles(Transport t,GattOwner old,long closedAt){
  check(t.owner==null&&old.gatt.closes==1,"one Java close and no current owner");
  check(ProcessGattRegistrationGateV2.owns(old)&&t.listener.terminals==0,"lease retained during settle");
  check(!ProcessGattRegistrationGateV2.tryAcquire(new Object()),"no replacement during settle");
  Handler.advance(closedAt+1999);check(ProcessGattRegistrationGateV2.owns(old),"full two-second settle");
  Handler.advance(closedAt+2000);
  check(!ProcessGattRegistrationGateV2.acquisitionBlocked()&&t.listener.terminals==1,"drain then one local terminal");
  check(old.gatt.connects==0,"retirement never reconnects");
 }
 static void diagnosticFailureCannotStrandSettle(String phase){
  Transport t=fresh(1);GattOwner old=t.owner;
  old.registrationProven=true;old.closing=true;old.retirementSettleRequested=true;
  t.deferredStopTerminalEpoch=t.state.epoch;t.listener.failDiagnostic=phase;
  t.finishGattClose();assertSettles(t,old,10);
  check(t.diagnosticSinkFailures.get()>0,"failed passive listener is counted");
 }
 static void armedDiagnosticFailure(){diagnosticFailureCannotStrandSettle("phase=armed");}
 static void completeDiagnosticFailure(){diagnosticFailureCannotStrandSettle("phase=complete");}
 static void lifecycleSinkFailure(){
  Transport t=fresh(1);GattOwner old=t.owner;
  old.registrationProven=true;old.closing=true;old.retirementSettleRequested=true;
  t.deferredStopTerminalEpoch=t.state.epoch;
  dezz.status.widget.diagnostics.DiagnosticJournal.fail=true;
  t.finishGattClose();assertSettles(t,old,10);
  check(t.diagnosticSinkFailures.get()>0,"failed lifecycle sink is counted");
 }
 static void stoppedOwnerBecomesRegisteredWithoutCallback(){
  Transport t=fresh(0);GattOwner old=t.owner;
  t.stopOnMain(t.state.epoch,IphoneTransportStopReason.APP_SHUTDOWN);
  check(old.closing&&old.quarantinedBeforeRegistration&&old.gatt.closes==0,"unproven wrapper remains quarantined");
  old.gatt.mClientIf=7;Handler.advance(1010);
  check(old.registrationProven&&!old.quarantinedBeforeRegistration,"positive passive evidence retires exact stopped owner");
  assertSettles(t,old,1010);
  Handler.advance(100000);check(old.gatt.closes==1&&old.gatt.connects==0&&t.listener.terminals==1,"no residual poll or reconnect");
 }
 static void closePathUsesSameBoundedProof(){
  Transport t=fresh(0);GattOwner old=t.owner;t.deferredStopTerminalEpoch=t.state.epoch;
  t.closeGattOwner(old.ownerToken,"fixture teardown");old.gatt.mClientIf=9;Handler.advance(1010);
  assertSettles(t,old,1010);
 }
 static void unknownNeverBecomesReleaseProof(boolean unavailable){
  Transport t=fresh(unavailable?null:0);GattOwner old=t.owner;
  t.stopOnMain(t.state.epoch,IphoneTransportStopReason.APP_SHUTDOWN);
  Handler.advance(4010);int firstHalf=t.probes;
  t.stopOnMain(t.state.epoch,IphoneTransportStopReason.APP_SHUTDOWN);
  Handler.advance(8010);int bounded=t.probes;
  check(firstHalf>0&&bounded>firstHalf&&bounded<=9,"passive reads have one absolute bounded window");
  Handler.advance(1000000);check(t.probes==bounded,"no polling after the bounded window");
  check(t.owner==old&&ProcessGattRegistrationGateV2.owns(old),"zero/unavailable never releases unknown owner");
  check(old.gatt.closes==0&&old.gatt.connects==0&&t.listener.terminals==0,"no close, reconnect or fabricated terminal");
  old.gatt.mClientIf=5;t.handleConnectionState(old.gatt,133,0,SystemClock.now);
  assertSettles(t,old,1000000);
 }
 static void zeroRegistrationStaysFenced(){unknownNeverBecomesReleaseProof(false);}
 static void unavailableRegistrationStaysFenced(){unknownNeverBecomesReleaseProof(true);}
 static void callbackWinsBeforeProbe(){
  Transport t=fresh(0);GattOwner old=t.owner;
  t.stopOnMain(t.state.epoch,IphoneTransportStopReason.APP_SHUTDOWN);
  Handler.advance(510);old.gatt.mClientIf=5;
  t.handleConnectionState(old.gatt,133,0,SystemClock.now);
  assertSettles(t,old,510);int reads=t.probes;
  Handler.advance(100000);check(t.probes==reads&&old.gatt.closes==1,"late passive tasks cannot close twice");
 }
 static void callbackDiagnosticCannotLoseTerminalEvidence(){
  Transport t=fresh(0);GattOwner old=t.owner;
  t.stopOnMain(t.state.epoch,IphoneTransportStopReason.APP_SHUTDOWN);
  old.gatt.mClientIf=1;t.listener.failDiagnostic="connect_gatt callback";
  t.handleConnectionState(old.gatt,133,0,SystemClock.now);
  assertSettles(t,old,10);check(t.diagnosticSinkFailures.get()>0,"lost diagnostic does not discard registration callback");
 }
 static void staleProbeCannotTouchReplacement(){
  Transport t=fresh(0);GattOwner old=t.owner;
  t.stopOnMain(t.state.epoch,IphoneTransportStopReason.APP_SHUTDOWN);
  ProcessGattRegistrationGateV2.radioReset();
  GattOwner replacement=new GattOwner(old.ownerToken);replacement.gatt.mClientIf=4;t.owner=replacement;
  check(ProcessGattRegistrationGateV2.tryAcquire(replacement),"fresh exact lease after simulated external terminal proof");
  old.gatt.mClientIf=8;Handler.advance(100000);
  check(t.owner==replacement&&ProcessGattRegistrationGateV2.owns(replacement),"stale task cannot release replacement");
  check(old.gatt.closes==0&&replacement.gatt.closes==0&&replacement.gatt.connects==0,"no stale close or connect");
 }
 static void failedNativeCloseKeepsExactLease(){
  Transport t=fresh(0);GattOwner old=t.owner;old.gatt.failClose=true;
  t.stopOnMain(t.state.epoch,IphoneTransportStopReason.APP_SHUTDOWN);
  old.gatt.mClientIf=1;Handler.advance(1010);Handler.advance(100000);
  check(t.owner==old&&ProcessGattRegistrationGateV2.owns(old),"close exception is not terminal proof");
  check(old.gatt.closes==1&&old.gatt.connects==0&&t.listener.terminals==0,"no repeated close or speculative new attempt");
 }
 static void armProbe(Transport t,GattOwner exact){
  try{Transport.class.getDeclaredMethod("armQuarantinedRegistrationProbe",GattOwner.class).invoke(t,exact);}
  catch(ReflectiveOperationException e){throw new AssertionError(e);}
 }
 static void freshAcceptedAttemptCannotBeProbedOrRetired(){
  Transport t=fresh(4);GattOwner exact=t.owner;BleRouteToken attempt=t.state.expected;
  armProbe(t,exact);Handler.advance(100000);
  check(t.probes==0&&exact.gatt.closes==0&&exact.gatt.connects==0,"a normal accepted connect is outside retirement recovery");
  check(t.owner==exact&&t.state.phase==AndroidCentralRoute.Phase.CONNECTING
   &&t.state.expected.equals(attempt)&&ProcessGattRegistrationGateV2.owns(exact),"active attempt and sole-owner lease remain unchanged");
 }
 static void leaseLossFencesOldPassiveTask(){
  Transport t=fresh(0);GattOwner old=t.owner;
  t.stopOnMain(t.state.epoch,IphoneTransportStopReason.APP_SHUTDOWN);
  ProcessGattRegistrationGateV2.radioReset();Object other=new Object();
  check(ProcessGattRegistrationGateV2.tryAcquire(other),"new lease has independent terminal evidence");
  old.gatt.mClientIf=8;Handler.advance(100000);
  check(ProcessGattRegistrationGateV2.owns(other)&&t.owner==old,"old task cannot release someone else's process lease");
  check(old.gatt.closes==0&&old.gatt.connects==0&&t.listener.terminals==0,"no action without exact lease");
 }
 static void lateWorkerCannotRenewObservationWindow(){
  Transport t=fresh(0);GattOwner old=t.owner;
  t.stopOnMain(t.state.epoch,IphoneTransportStopReason.APP_SHUTDOWN);int initial=t.probes;
  check(initial==1,"first passive observation is immediate");
  Handler.deliverLate(9010);armProbe(t,old);Handler.advance(1000000);
  check(t.probes==initial,"a late worker cannot turn expired observation into a fresh window");
  check(t.owner==old&&ProcessGattRegistrationGateV2.owns(old)&&old.gatt.closes==0,"deadline alone is never teardown proof");
 }
 static void epochChangeFencesOldPassiveTask(){
  Transport t=fresh(0);GattOwner old=t.owner;
  t.stopOnMain(t.state.epoch,IphoneTransportStopReason.APP_SHUTDOWN);
  t.state=AndroidCentralRoute.start(new IphoneTransportStartRequest(
   new BleRouteEpoch(17,19),"AA:BB:CC:DD:EE:FF","11111111-1111-1111-1111-111111111111",
   true,0,IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY)).state;
  old.gatt.mClientIf=8;Handler.advance(100000);
  check(t.owner==old&&ProcessGattRegistrationGateV2.owns(old),"old task cannot manufacture terminal evidence for a new epoch");
  check(old.gatt.closes==0&&old.gatt.connects==0&&t.listener.terminals==0,"foreign epoch rejects passive recovery");
 }
 public static void main(String[] args)throws Exception{AncsRetirementReplay.class.getDeclaredMethod(args[0]).invoke(null);}
}'''.replace("METHODS", methods)
        handler = HANDLER.replace(" public static void reset()", r''' public static void deliverLate(long t){
 SystemClock.now=t;java.util.List<E> due=new java.util.ArrayList<>();
 for(E e:q)if(e.at<=t)due.add(e);q.removeAll(due);for(E e:due)e.r.run();}
 public static void reset()''')
        files = {
            "android/os/SystemClock.java": CLOCK,
            "android/os/Handler.java": handler,
            "android/os/Looper.java": "package android.os; public class Looper {}",
            "dezz/status/widget/diagnostics/DiagnosticJournal.java": r'''package dezz.status.widget.diagnostics;
public class DiagnosticJournal {public static boolean fail; public static boolean isEnabled(){return true;}
public static void infoAsync(String a,String b){if(fail)throw new IllegalStateException("lifecycle sink fixture");}}''',
            "AncsRetirementReplay.java": harness,
        }
        for name, contents in files.items():
            path = cls.path / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(contents)
        result = subprocess.run(["java", "com.sun.tools.javac.Main", "-d", str(cls.path),
            "-sourcepath", str(ROOT / "app/src/main/java"),
            *[str(cls.path / name) for name in files]], capture_output=True, text=True)
        if result.returncode:
            raise AssertionError(result.stderr)

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, name):
        result = subprocess.run(["java", "-cp", str(self.path),
            "dezz.status.widget.phone.transport.v2.android.AncsRetirementReplay", name],
            capture_output=True, text=True)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_diagnostic_failure_cannot_prevent_settle_scheduling(self):
        self.replay("armedDiagnosticFailure")

    def test_diagnostic_failure_cannot_prevent_terminal_after_settle(self):
        self.replay("completeDiagnosticFailure")

    def test_lifecycle_sink_failure_cannot_interrupt_retirement(self):
        self.replay("lifecycleSinkFailure")

    def test_stopped_unknown_owner_retires_after_passive_registration_proof(self):
        self.replay("stoppedOwnerBecomesRegisteredWithoutCallback")

    def test_close_path_observes_same_passive_registration_proof(self):
        self.replay("closePathUsesSameBoundedProof")

    def test_zero_registration_has_bounded_observation_and_retains_lease(self):
        self.replay("zeroRegistrationStaysFenced")

    def test_unavailable_registration_has_bounded_observation_and_retains_lease(self):
        self.replay("unavailableRegistrationStaysFenced")

    def test_late_callback_cancels_probe_and_preserves_settle(self):
        self.replay("callbackWinsBeforeProbe")

    def test_callback_diagnostic_failure_cannot_discard_registration_evidence(self):
        self.replay("callbackDiagnosticCannotLoseTerminalEvidence")

    def test_stale_probe_cannot_close_or_release_replacement(self):
        self.replay("staleProbeCannotTouchReplacement")

    def test_close_failure_never_releases_exact_lease(self):
        self.replay("failedNativeCloseKeepsExactLease")

    def test_active_accepted_connect_is_not_retirement_work(self):
        self.replay("freshAcceptedAttemptCannotBeProbedOrRetired")

    def test_stale_passive_task_cannot_release_foreign_lease(self):
        self.replay("leaseLossFencesOldPassiveTask")

    def test_late_worker_cannot_renew_expired_probe_window(self):
        self.replay("lateWorkerCannotRenewObservationWindow")

    def test_stale_passive_task_cannot_act_after_epoch_change(self):
        self.replay("epochChangeFencesOldPassiveTask")
