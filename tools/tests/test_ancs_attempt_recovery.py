"""Replay actual Route-A adapter decisions with the production reducer and attempt clock.

Only Android calls, timer delivery and passive diagnostics are fixtures. The methods under
test are extracted unchanged; neither the connection decisions nor their reducer are copied.
"""
from pathlib import Path
import subprocess
import tempfile
import unittest
from test_map_visibility_recovery import method, ROOT
from test_311_recovery import HANDLER


class AncsAttemptRecoveryReplay(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory(prefix="natro-ancs-attempt-")
        cls.path = Path(cls.temp.name)
        source = (ROOT / "app/src/main/java/dezz/status/widget/phone/transport/v2/android/AndroidCentralTransportV2.java").read_text()
        signatures = [
            "private void apply(BleRouteTransition", "private void applySelectedPhonePresenceIfPossible()",
            "public void selectedPhonePresent()",
            "private boolean currentConnectionAttemptExpired(", "private String connectionRecoverySnapshot(",
            "private static String connectionTransitionDecision(", "private boolean recoverRegisteredSilentGatt(",
            "private boolean recoverRegisteredSilentGatt(AndroidCentralRoute.State current,\n"
            "                                                 BleRouteToken token, boolean replacementCheck)",
            "private void reassertSameGatt(", "private void postRejectedReassert(",
            "private void handleConnectionState(", "private boolean eligibleLateOwner(",
            "private boolean owns(BleRouteToken", "private boolean currentEpoch(BleRouteToken",
            "private void armRouteTimer(", "private void cancelRouteTimer(",
            "private void acquireProcessGateAndConnect(", "private void cancelWaitingGattOwner(",
            "private void cancelWaitingGattOwner(GattOwner candidate,",
            "private void maybeCompleteTeardown()", "private void retainOrReleaseProcessDrain()",
            "private boolean retainsEnrolledSystemOwner(", "private boolean optionalEnrolledScan(",
            "private void handleScanFailure(", "private void handleScanResult(",
            "private static boolean samePublicAddress(",

        ]
        if "private void cancelQuarantinedRegistrationProbe(" in source:
            signatures.append("private void cancelQuarantinedRegistrationProbe(")
        methods = "\n".join(method(source, signature) for signature in signatures)
        harness = r'''package dezz.status.widget.phone.transport.v2.android;
import android.os.SystemClock;
import android.os.Handler;
import dezz.status.widget.phone.transport.v2.*;
import java.util.*;
public class AncsAttemptReplay {
 static class BluetoothProfile {static final int STATE_CONNECTED=2,STATE_DISCONNECTED=0;}
 static class BluetoothGatt {
  static final int GATT_SUCCESS=0;int mClientIf=1,connects,closes;boolean accepted=true,throwsConnect;long callMillis;
  boolean connect(){connects++;SystemClock.now+=callMillis;if(throwsConnect)throw new IllegalStateException();return accepted;}
  void close(){closes++;}
 }
 static class BluetoothDevice {
  static final int TRANSPORT_LE=2,BOND_BONDED=12;int nativeCalls;
  BluetoothGatt result=new BluetoothGatt();long callMillis;boolean throwsConnect;
  String address="AA:BB:CC:DD:EE:FF";int bondState=BOND_BONDED;
  String getAddress(){return address;}
  int getBondState(){return bondState;}
  BluetoothGatt connectGatt(Object c,boolean auto,Object callback,int transport){nativeCalls++;SystemClock.now+=callMillis;if(throwsConnect)throw new IllegalStateException();return result;}
 }
 static class Adapter {boolean isEnabled(){return true;}}
 static class EvidenceSamples {int reasserts;void beforeReassert(){reasserts++;}}
 static class GattOwner {
  BleRouteToken ownerToken;BluetoothGatt gatt=new BluetoothGatt();
  BluetoothDevice device=new BluetoothDevice();
  final EvidenceSamples evidenceSamples=new EvidenceSamples();
  final AncsConnectionAttemptV2 connectionAttempt=new AncsConnectionAttemptV2();
  boolean closing,registrationProven,callbackObserved,connected,quarantinedBeforeRegistration,waitingForProcessGate,retirementSettleRequested;
  Runnable registrationProbeTask;
  long connectGattStartedAtMillis;
  GattOwner(BleRouteToken token){ownerToken=token;}
 }
 interface Listener {void onLocalTerminal(IphoneBleMode mode,BleRouteEpoch epoch);}
 enum RawOperation {SUBSCRIBE_NOTIFICATION_SOURCE,SUBSCRIBE_DATA_SOURCE}
 static class PendingGattOperation {RawOperation type;BleRouteToken routeToken;long startedElapsedMs;}
 static class ScanAttempt {
  final EnrolledScanStatsV2 stats=new EnrolledScanStatsV2();
  final BleRouteToken token;
  final long startedNanos=SystemClock.elapsedRealtimeNanos();
  ScanAttempt(BleRouteToken token){this.token=token;}
 }
 record ParcelUuid(UUID value) {}
 record ScanRecord(List<ParcelUuid> services) {
  List<ParcelUuid> getServiceUuids(){return services;}
 }
 record ScanResult(BluetoothDevice device,long observed,boolean connectable,ScanRecord record) {
  BluetoothDevice getDevice(){return device;}
  long getTimestampNanos(){return observed;}
  boolean isConnectable(){return connectable;}
  ScanRecord getScanRecord(){return record;}
 }
 static class SelectedBondFacade {
  int matches=1;
  BluetoothDevice device=new BluetoothDevice();
 }
 static class BondAttribution {
  SelectedBondIdentityResolverV2.Candidate begin(BluetoothDevice device,String address,int matches,String installation){
   return SelectedBondIdentityResolverV2.begin(address,matches,device.getAddress(),
     device.getBondState()==BluetoothDevice.BOND_BONDED,installation);
  }
 }
 static class Transport {
  AndroidCentralRoute.State state;GattOwner owner;boolean selectedPhonePresencePending,closed,ingressFrozen;
  boolean enrollmentReadPending,radioResetProven;long enrollmentPresenceAt=-1L;
  boolean onWorker=true,throwPlatformDiagnostics,throwError,throwLifecycle;
  boolean receiptDuringReassertTrace,receiptDuringProbe,unavailableRegistration,enrollmentRecordPending;
  java.util.concurrent.atomic.AtomicLong diagnosticSinkFailures=new java.util.concurrent.atomic.AtomicLong();
  static final EnrolledConnectionRecoveryV2 enrolledRecovery=new EnrolledConnectionRecoveryV2();
  IphoneLeEnrollmentRecordV2 enrollmentRecord;
  IphoneTransportStartRequest startRequest;
  BluetoothDevice matchedBootstrapDevice;
  SelectedBondIdentityResolverV2.Candidate matchedBootstrapAttribution;
  final SelectedBondFacade selected=new SelectedBondFacade();
  final BondAttribution bondAttribution=new BondAttribution();
  SelectedBondFacade selectedSystemBondFacade(String address){return selected;}
  int selectedSystemBondMatchCount(String address){return selected.matches;}
  RecoveryPresenceBudgetV2 recoveryPresenceBudget=new RecoveryPresenceBudgetV2();
  Handler main=new Handler();Map<BleRouteToken,Runnable> routeTimers=new HashMap<>();
  ScanAttempt activeScan;
  boolean isCurrentScanAttempt(ScanAttempt scan){return scanRunning && activeScan==scan;}
  void retireScanAttempt(ScanAttempt scan){activeScan=null;scanRunning=false;}
  void postRouteDeadline(BleRouteToken token){apply(AndroidCentralRoute.deadline(state,token));}
  PendingGattOperation pendingGatt;Adapter adapter=new Adapter();Object context=new Object(),gattCallback=new Object();
  Object processGateDrainWaiter=new Object();boolean processGateDrainRetained,scanRunning;
  BleRouteEpoch radioOffTerminalEpoch,deferredStopTerminalEpoch;
  Listener listener=(mode,epoch)->this.terminals++;
  int probes,closeRequests,terminals;List<String> decisions=new ArrayList<>();
  List<String> platformDiagnostics=new ArrayList<>();
  List<BleRouteEffect> effects=new ArrayList<>();
  void assertMain(){}void publishStatus(){}
  static void journalTransition(AndroidCentralRoute.Phase p,BleRouteTransition<AndroidCentralRoute.State> t){}
  IphoneBleMode mode(){return IphoneBleMode.ANDROID_CENTRAL;}
  void execute(BleRouteEffect effect){
   effects.add(effect);
   if(effect.type==BleRouteEffect.Type.REASSERT_SAME_GATT)reassertSameGatt(effect.token);
   if(effect.type==BleRouteEffect.Type.CLOSE_GATT)closeRequests++;
   if(effect.type==BleRouteEffect.Type.ARM_DEADLINE||effect.type==BleRouteEffect.Type.ARM_RETRY)armRouteTimer(effect.token,effect.delayMillis);
   if(effect.type==BleRouteEffect.Type.CANCEL_DEADLINE)cancelRouteTimer(effect.token);
   if(effect.type==BleRouteEffect.Type.START_SCAN){activeScan=new ScanAttempt(effect.token);scanRunning=true;}
   if(effect.type==BleRouteEffect.Type.STOP_SCAN)scanRunning=false;
  }
  String silentEvidence(AndroidCentralRoute.State current,GattOwner exact){return ", stack=scheduled";}
  void diagnosticDecision(String event,String reason,String detail){decisions.add(event+":"+reason+":"+detail);}
  void traceLifecycle(String event,String detail){
   if(receiptDuringReassertTrace&&detail.startsWith("kind=reassert"))owner.connectionAttempt.noteConnectionReceipt();
   if(throwLifecycle){throwLifecycle=false;throw new IllegalStateException("lifecycle fixture");}
  }
  void reportPlatformDiagnostic(BleRouteToken t,String detail){if(throwPlatformDiagnostics){throwPlatformDiagnostics=false;throw new IllegalStateException("diagnostic fixture");}platformDiagnostics.add(detail);}
  void reportError(IphoneTransportErrorV2.Kind k,String detail,boolean retryable){if(throwError){throwError=false;throw new IllegalStateException("error fixture");}}
  void noteCacheSensitiveFailure(GattOwner o,int status,String reason){}
  // Harness invokes adapter methods on its worker; production dispatchMain runs inline there.
  // Rejected reasserts must explicitly post after the enclosing transition effects instead.
  void dispatchMain(Runnable r){if(onWorker)r.run();else main.post(r);}
  void postConnected(BleRouteToken token,boolean success){dispatchMain(()->apply(AndroidCentralRoute.connected(state,token,success)));}
  void rememberCallbackOwner(GattOwner o){}
  boolean radioEnabled(){return adapter.isEnabled();}
  void finishGattClose(){throw new AssertionError("unexpected close callback");}
  void retireRegisteredGattOwner(GattOwner o){throw new AssertionError("unexpected closing owner");}
  GattRegistrationProbeV2.Result registeredClientIf(BluetoothGatt g){
   probes++;
   if(receiptDuringProbe)owner.connectionAttempt.noteConnectionReceipt();
   return GattRegistrationProbeV2.read(unavailableRegistration?new Object():g);
  }
  METHODS
 }
 static Transport previous;
 static void check(boolean yes,String reason){if(!yes)throw new AssertionError(reason+" at "+SystemClock.now);}
 static Transport fresh(int clientIf,boolean started){
  Handler.reset();SystemClock.now=22_602;
  if(previous!=null)ProcessGattRegistrationGateV2.cancelWaiter(previous.processGateDrainWaiter);
  ProcessGattRegistrationGateV2.radioReset();
  Transport t=new Transport();
  AndroidCentralRoute.State s=AndroidCentralRoute.start(new IphoneTransportStartRequest(
    new BleRouteEpoch(11,13),"AA:BB:CC:DD:EE:FF","11111111-1111-1111-1111-111111111111",
    true,0,IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY)).state;
  t.state=AndroidCentralRoute.startupQuietElapsed(s,s.expected,true).state;
  t.owner=new GattOwner(t.state.expected);t.owner.gatt.mClientIf=clientIf;
  t.owner.connectGattStartedAtMillis=SystemClock.now;
  check(ProcessGattRegistrationGateV2.tryAcquire(t.owner),"test begins with exact native lease");
  if(started){t.owner.connectionAttempt.started(t.state.expected,SystemClock.now,false);t.owner.connectionAttempt.returned(true);}
  previous=t;return t;
 }
 static void earlyRegisteredScanUsesExistingRetryTimerAndStopsOnProgress(){
  for(boolean advertised:new boolean[]{true,false}){
   Transport t=fresh(1,true);GattOwner first=t.owner;BleRouteToken connect=t.state.expected;
   t.armRouteTimer(connect,8_000);Handler.advance(30_602);
   check(t.state.phase==AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION&&t.scanRunning,"presence starts after first full8s");
   check(t.state.sameOwnerReassertions==0&&first.gatt.connects==0,"scan alone is not a reassert");
   check(t.decisions.stream().anyMatch(v->v.contains("action=presence_scan")),"accurate recovery diagnostic");
   BleRouteToken scan=t.state.expected;
   check(t.retainsEnrolledSystemOwner(scan),"optional failed scan keeps retained owner/timer");
   if(advertised)t.apply(AndroidCentralRoute.systemConnectionAdvertisement(t.state,scan));
   else {t.scanRunning=false;Handler.advance(31_602);}
   check(!t.scanRunning&&first.gatt.connects==1&&t.state.sameOwnerReassertions==1,"one same wrapper retry stops scan even after scan failure");
   check(t.owner==first&&t.closeRequests==0,"no replacement/retirement from optional scan");
   check(!AndroidCentralRoute.systemConnectionRecoveryElapsed(t.state,scan).accepted,"dequeued scan timer fenced");
   check(!AndroidCentralRoute.systemConnectionAdvertisement(t.state,scan).accepted,"old advertisement fenced");
   Runnable staleDeadline=t.routeTimers.get(t.state.expected);
   t.handleConnectionState(first.gatt,0,2,SystemClock.now);
   staleDeadline.run();Handler.advance(36_000);
   check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&!t.scanRunning,"progress cannot restart prior scan");
   check(first.gatt.connects==1,"stale timer makes no additional reassert");
  }
 }
 static void earlyRegisteredScanStopsOnDirectSuccessAndRadioOff(){
  for(boolean off:new boolean[]{true,false}){
   Transport t=fresh(1,true);t.armRouteTimer(t.state.expected,8_000);Handler.advance(30_602);
   BleRouteToken scan=t.state.expected;
   if(off)t.apply(AndroidCentralRoute.radioOff(t.state,t.state.epoch));
   else t.handleConnectionState(t.owner.gatt,0,2,SystemClock.now);
   check(!t.scanRunning,"radio off/success stop exact retained scan");
   check(!AndroidCentralRoute.systemConnectionAdvertisement(t.state,scan).accepted,"late presence cannot escape terminal/progress");
   check(!AndroidCentralRoute.systemConnectionRecoveryElapsed(t.state,scan).accepted,"late timer cannot escape terminal/progress");
   check(t.owner.gatt.connects==0,"never issue unwanted reconnect");
  }
 }
 static void timerUsesActualStartAndCannotRenewQueuedAcquisition(){
  Transport t=fresh(1,false);GattOwner owner=t.owner;owner.gatt=null;
  Object blocking=new Object();ProcessGattRegistrationGateV2.release(owner);
  check(ProcessGattRegistrationGateV2.tryAcquire(blocking),"block initial acquisition");
  t.acquireProcessGateAndConnect(owner,false);
  t.armRouteTimer(t.state.expected,8_000);
  SystemClock.now=29_602;ProcessGattRegistrationGateV2.release(blocking);Handler.advance(29_602);
  check(owner.device.nativeCalls==1,"actual connect dispatched after gate delay");
  Handler.advance(30_602);
  check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&t.probes==0,"route age cannot expire fresh actual attempt");
  Handler.advance(37_601);check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING,"fixed deadline is actual start+8s");
  Handler.advance(37_602);check(t.state.phase==AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION&&t.probes==1,"actual deadline still fires");
  t=fresh(0,false);owner=t.owner;owner.gatt=null;owner.waitingForProcessGate=true;t.selectedPhonePresencePending=true;
  Object otherOwner=new Object();ProcessGattRegistrationGateV2.release(owner);
  check(ProcessGattRegistrationGateV2.tryAcquire(otherOwner),"other native owner acquired");
  Object legitimate=new Object();int[] acquired={0};
  ProcessGattRegistrationGateV2.whenFree(legitimate,()->{if(ProcessGattRegistrationGateV2.tryAcquire(legitimate))acquired[0]++;});
  t.acquireProcessGateAndConnect(owner,false);t.armRouteTimer(t.state.expected,8_000);
  Handler.advance(30_602);
  check(t.state.phase==AndroidCentralRoute.Phase.FAILED&&t.owner==null&&!t.selectedPhonePresencePending,"undispatched gate wait has bounded failure");
  check(ProcessGattRegistrationGateV2.owns(otherOwner)&&owner.device.nativeCalls==0&&t.closeRequests==0,"other native owner untouched");
  check(!ProcessGattRegistrationGateV2.ownsDrainReservation(t.processGateDrainWaiter),"acquisition failure adds no drain reservation");
  ProcessGattRegistrationGateV2.release(otherOwner);Handler.advance(30_602);
  check(acquired[0]==1&&ProcessGattRegistrationGateV2.owns(legitimate),"normal waiter survives timeout; no hidden drain priority");
  Handler.advance(600_000);check(owner.device.nativeCalls==0&&t.routeTimers.isEmpty(),"no unbounded queued timer/retry");
 }
 static void cancelledGateWaitRejectsAlreadyPostedAcquire(){
  Transport t=fresh(0,false);GattOwner owner=t.owner;owner.gatt=null;owner.waitingForProcessGate=true;
  Object blocker=new Object();ProcessGattRegistrationGateV2.release(owner);
  check(ProcessGattRegistrationGateV2.tryAcquire(blocker),"block initial gate");t.acquireProcessGateAndConnect(owner,false);
  t.armRouteTimer(t.state.expected,8_000);
  SystemClock.now=30_602;t.onWorker=false;ProcessGattRegistrationGateV2.release(blocker);t.onWorker=true;
  Handler.advance(30_602);
  check(t.state.phase==AndroidCentralRoute.Phase.FAILED&&t.owner==null&&owner.device.nativeCalls==0,"posted stale acquire cannot revive cancelled candidate");
  check(!ProcessGattRegistrationGateV2.acquisitionBlocked(),"cancelled candidate adds neither lease nor drain");
 }
 static void freshPresenceBothRegistrationPaths(){
  for(int clientIf:new int[]{1,0}){
   Transport t=fresh(clientIf,true);BleRouteToken initial=t.state.expected;
   t.selectedPhonePresencePending=true;SystemClock.now=22_622;t.applySelectedPhonePresenceIfPossible();
   check(t.state.expected.equals(initial)&&t.state.phase==AndroidCentralRoute.Phase.CONNECTING,"fresh phase/deadline");
   check(t.owner.gatt.connects==0&&t.probes==0&&t.closeRequests==0,"presence may not probe/reassert/retire fresh call");
   check(t.selectedPhonePresencePending,"fresh hint retained until progress");
   SystemClock.now=23_368;t.handleConnectionState(t.owner.gatt,0,2,23_357);
   check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&!t.selectedPhonePresencePending,"progress clears old hint");
   check(t.owner.gatt.connects==0&&t.closeRequests==0,"no duplicate connect on progress");
  }
 }
 static void queuedAndSilentExpiredAttemptsAreDistinct(){
  Transport queued=fresh(1,false);queued.selectedPhonePresencePending=true;SystemClock.now=200_000;
  queued.applySelectedPhonePresenceIfPossible();
  check(queued.probes==0&&queued.owner.gatt.connects==0&&queued.selectedPhonePresencePending,"undispatched clock never expires");
  for(int clientIf:new int[]{1,0}){
   Transport t=fresh(clientIf,true);SystemClock.now=30_602;t.selectedPhonePresencePending=true;
   t.applySelectedPhonePresenceIfPossible();
   check(t.probes==1&&!t.selectedPhonePresencePending,"expired probe consumes hint once");
   if(clientIf>0)check(t.state.phase==AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION&&t.owner.gatt.connects==0,"registered failure schedules genuine retry");
   else check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&t.owner.gatt.connects==1,"unregistered fallback prompts same wrapper");
   check(t.closeRequests==0&&!t.state.connectionError133,"mere registration is not known 133");
  }
 }
 static void pendingHintSchedulesOnlyOneRealRetry(){
  Transport t=fresh(1,true);t.selectedPhonePresencePending=true;
  SystemClock.now=30_602;check(t.recoverRegisteredSilentGatt(t.state,t.state.expected),"expired probe handled");
  check(t.owner.gatt.connects==1&&t.state.phase==AndroidCentralRoute.Phase.CONNECTING,"pending hint advances only one retry");
  check(!t.selectedPhonePresencePending&&t.owner.connectionAttempt.snapshot(SystemClock.now).contains("reassert_calls=1"),"hint cleared and actual call count consistent");
  t.selectedPhonePresencePending=true;SystemClock.now=30_622;t.applySelectedPhonePresenceIfPossible();
  check(t.owner.gatt.connects==1&&t.probes==1&&t.selectedPhonePresencePending,"new reassert clock blocks both paths");
 }
 static void queuedSuccessAt133Deadline(){
  for(int mode=0;mode<4;mode++){
   Transport t=fresh(1,true);
   Handler.advance(23_854);
   t.handleConnectionState(t.owner.gatt,133,0,23_849);
   Handler.advance(24_854);
   check(t.owner.gatt.connects==1&&t.state.post133Reassertions==1,"bounded real retry");
   Handler.advance(32_853);
   if(mode!=2)t.owner.connectionAttempt.noteConnectedReceipt(mode==3?24_853:32_853);
   Handler.advance(32_854);
   if(mode>=2){
    check(t.closeRequests==1,"normal or stale receipt must not prolong retry");continue;
   }
   check(t.closeRequests==0&&t.state.phase==AndroidCentralRoute.Phase.CONNECTING,"queued callback wins");
   t.selectedPhonePresencePending=true;t.applySelectedPhonePresenceIfPossible();
   check(t.closeRequests==0&&t.owner.gatt.connects==1,"Classic hint cannot race a queued callback");
   if(mode==0)t.handleConnectionState(t.owner.gatt,0,2,32_853);
   else t.owner.connectionAttempt.noteConnectedReceipt(32_854);
   Handler.advance(33_000);
   check(t.owner.gatt.connects==1&&!allocatedReplacement(t),"receipt cannot create an owner or a call");
   if(mode==0)check(t.closeRequests==0&&t.state.phase==AndroidCentralRoute.Phase.DISCOVERING,"real success");
   else check(t.closeRequests==1,"dispatch loss and duplicates never renew the allowance");
  }
 }
 static void lostFirstDispatchCannotStrandOwner(){
  Transport t=fresh(1,true);t.armRouteTimer(t.state.expected,8000);
  Handler.advance(30_601);t.owner.connectionAttempt.noteConnectedReceipt(30_601);
  Handler.advance(30_602);
  check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&!t.scanRunning,"dispatch grace");
  Handler.advance(30_702);
  check(t.scanRunning,"registration confirmed after lost dispatch");
  Handler.advance(31_702);
  check(t.owner.gatt.connects==1&&t.closeRequests==0,"same owner can still recover");
 }
 static void replacement407LateCallback(){
  Transport t=replacementClient();long base=SystemClock.now;
  GattOwner first=t.owner;
  Handler.advance(base+3_000);
  check(first.registrationProven&&t.scanRunning&&!t.state.notificationsReady(),"registration is not delivery");
  check(t.effects.stream().noneMatch(e->e.type==BleRouteEffect.Type.REPORT_ERROR),"early probe is not a GATT failure");
  Handler.advance(base+14_134);
  t.handleConnectionState(first.gatt,0,2,SystemClock.now);
  check(first.gatt.connects==1&&t.owner==first&&t.closeRequests==0
    &&t.state.phase==AndroidCentralRoute.Phase.DISCOVERING,"late update callback retained");
  Transport expired=fresh(1,true);
  expired.armRouteTimer(expired.state.expected,8000);Handler.advance(30_602);
  check(expired.effects.stream().anyMatch(e->e.type==BleRouteEffect.Type.REPORT_ERROR),"actual timeout still reported");
 }
 static void publicationDisconnect22(){
  for(int mode=0;mode<4;mode++){
   Transport t=replacementClient();
   GattOwner old=t.owner;
   t.handleConnectionState(old.gatt,0,2,SystemClock.now);
   IphoneGattInventoryV2 full=new IphoneGattInventoryV2(true,true,true,true,true,true,true,true,true,false);
   t.apply(AndroidCentralRoute.servicesDiscovered(t.state,t.state.expected,full));
   t.apply(AndroidCentralRoute.helperPublicationBlocked(t.state,t.state.expected,
     AndroidCentralRoute.HelperBlock.HELLO_STATUS_133));
   check(t.state.phase==AndroidCentralRoute.Phase.WAIT_HELPER_PUBLICATION,"same owner confirmed HELLO wait");
   BleRouteToken wait=t.state.expected;
   t.handleConnectionState(old.gatt,mode==1?19:22,0,SystemClock.now);
   check(t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING&&t.closeRequests==1
     &&!allocatedReplacement(t),"22 must end the old session, never redial while draining");
   check(!AndroidCentralRoute.deadline(t.state,wait).accepted,"no stale discovery");
   ProcessGattRegistrationGateV2.release(old);t.owner=null;
   if(mode==2)t.enrollmentRecord=enrolledRecord("10:20:30:40:50:60");
   if(mode==3)Transport.enrolledRecovery.activate(t.state.epoch,t.state.acquisitionMode);
   t.apply(AndroidCentralRoute.attemptTeardownComplete(t.state,t.state.expected));
   long base=SystemClock.now;
   Handler.advance(base+500);
   if(mode!=0){
    check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING,"unrelated loss, identity or epoch inherits no scan");
    continue;
   }
   check(t.state.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE&&t.scanRunning,"fresh LE after drain");
   Handler.advance(base+2499);
   check(t.scanRunning,"no blind reconnect during publication wait");
   Handler.advance(base+2500);
   check(!t.scanRunning&&t.state.phase==AndroidCentralRoute.Phase.CONNECTING,"bounded fallback");
   check(Transport.enrolledRecovery.remaining(t.state.epoch,t.enrollmentRecord,SystemClock.now)==0,"no renewal");
  }
 }
 static void duplicate133AndOldReceiptDoNotSpendFreshRetry(){
  Transport t=fresh(1,true);SystemClock.now=23_854;
  t.handleConnectionState(t.owner.gatt,133,0,23_849);
  check(t.state.phase==AndroidCentralRoute.Phase.WAIT_REASSERT&&t.state.connectionError133,"first 133 schedules");
  BleRouteToken waiting=t.state.expected;
  for(int i=0;i<8;i++)t.handleConnectionState(t.owner.gatt,133,0,23_850+i);
  check(t.state.expected.equals(waiting)&&t.state.post133Reassertions==0&&t.closeRequests==0,"duplicates consumed without generic linkLost");
  SystemClock.now=24_854;t.apply(AndroidCentralRoute.sameOwnerReassertElapsed(t.state,waiting));
  check(t.owner.gatt.connects==1&&t.state.post133Reassertions==1,"one genuine retry issued");
  BleRouteToken retry=t.state.expected;
  SystemClock.now=24_864;t.handleConnectionState(t.owner.gatt,133,0,24_853);
  check(t.state.expected.equals(retry)&&t.closeRequests==0,"receipt before retry cannot retire new attempt");
  SystemClock.now=32_854;check(t.recoverRegisteredSilentGatt(t.state,retry),"silent known 133 handled");
  check(t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING&&t.closeRequests==1,"retire after one no-progress retry");
  check(t.probes==0&&t.owner.gatt.connects==1,"callback proof works without reflection or extra connects");
  check(t.decisions.stream().anyMatch(v->v.contains("action=retire")),"diagnostic reports actual retirement");
  check(t.owner.connectionAttempt.snapshot(SystemClock.now).contains("initial_failure_status=133"),"original status survives retirement");
 }
 static Transport silentSystemWait(){
  Transport t=fresh(1,true);t.armRouteTimer(t.state.expected,8_000);
  Handler.advance(30_602);Handler.advance(31_602);
  Handler.advance(39_602);Handler.advance(42_602);Handler.advance(50_602);
  check(t.state.phase==AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION,"two callbackless retries reach system wait");
  check(t.owner.gatt.connects==2&&t.state.sameOwnerReassertions==2&&!t.state.connectionError133,"positive registration retains its original retry ladder");
  check(t.scanRunning&&t.routeTimers.containsKey(t.state.expected),"system wait owns its presence scan and timer");
  return t;
 }
 static Transport oneRetriedSystemWait(){
  Transport t=fresh(1,true);t.armRouteTimer(t.state.expected,8_000);
  Handler.advance(30_602);Handler.advance(31_602);Handler.advance(39_602);
  check(t.state.phase==AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION
    &&t.owner.gatt.connects==1&&t.state.sameOwnerReassertions==1,"one completed actual retry");
  return t;
 }
 static boolean allocatedReplacement(Transport t){
  return t.effects.stream().anyMatch(e->e.type==BleRouteEffect.Type.CONNECT_GATT
    ||e.type==BleRouteEffect.Type.CONNECT_SELECTED_BOND);
 }
 static void first133InSystemWaitRetiresSpentRetriesWithoutRenewal(){
  Transport t=silentSystemWait();GattOwner owner=t.owner;
  BleRouteToken waiting=t.state.expected;Runnable oldTimer=t.routeTimers.get(waiting);
  SystemClock.now=52_356;t.handleConnectionState(owner.gatt,133,0,52_350);
  System.out.println("field_trace elapsed_ms="+(SystemClock.now-22_602)+", phase="+t.state.phase
    +", actual_reasserts="+owner.gatt.connects+", close_requests="+t.closeRequests);
  check(t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING&&owner.gatt.connects==2,
    "late133 must not renew a spent two-retry owner with another8s attempt");
  BleRouteToken teardown=t.state.expected;
  check(t.state.post133Reassertions==0&&t.owner==owner,"past retries are never called post133 attempts");
  check(!t.scanRunning&&!t.routeTimers.containsKey(waiting)&&t.routeTimers.size()==1,"old wait timer and presence scan canceled");
  check(!allocatedReplacement(t)&&t.closeRequests==1&&ProcessGattRegistrationGateV2.owns(owner),"retirement requests close without replacing or releasing owner");
  check(t.decisions.stream().anyMatch(v->v.contains("connection_133_decision:accepted:accepted=true, action=retire")),"diagnostic records actual retirement");
  oldTimer.run();Handler.advance(55_602);
  check(t.state.expected.equals(teardown)&&owner.gatt.connects==2&&t.closeRequests==1,"posted old timer cannot reconnect or duplicate close");
  t.maybeCompleteTeardown();
  check(t.owner==owner&&ProcessGattRegistrationGateV2.owns(owner)&&!allocatedReplacement(t),"drain cannot allocate while the old native owner remains");
  check(!ProcessGattRegistrationGateV2.tryAcquire(new Object()),"retirement request does not release the old lease");
  Handler.advance(56_356);
  check(t.state.phase==AndroidCentralRoute.Phase.FAILED&&owner.gatt.connects==2&&!allocatedReplacement(t),"missing teardown fails closed without a second owner");
 }
 static Transport secondActualRetry(){
  Transport t=fresh(1,true);t.armRouteTimer(t.state.expected,8_000);
  Handler.advance(30_602);Handler.advance(31_602);Handler.advance(39_602);Handler.advance(42_602);
  check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&t.owner.gatt.connects==2,"second actual retry is in flight");
  return t;
 }
 static void late133DuringSecondRetryPreservesItsActualDeadline(){
  Transport t=secondActualRetry();GattOwner owner=t.owner;BleRouteToken attempt=t.state.expected;
  Runnable deadline=t.routeTimers.get(attempt);
  SystemClock.now=43_000;t.handleConnectionState(owner.gatt,133,0,42_999);
  check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&t.state.expected.equals(attempt)
    &&t.routeTimers.get(attempt)==deadline,"late133 records failure without replacing accepted attempt or timer");
  check(t.state.connectionError133&&t.state.post133Reassertions==0,"no fabricated post133 attempt");
  check(t.connectionRecoverySnapshot(SystemClock.now).contains("known133_budget_remaining=0"),"diagnostic includes already issued retries");
  owner.gatt.mClientIf=0; // Callback proof must survive later unavailable/zero reflection.
  for(int i=0;i<8;i++)t.handleConnectionState(owner.gatt,133,0,43_000+i);
  Handler.advance(50_601);
  check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&t.closeRequests==0&&owner.gatt.connects==2,"duplicates cannot shorten actual start+7999ms");
  Handler.advance(50_602);
  check(t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING&&t.closeRequests==1&&owner.gatt.connects==2,"retire at actual start+8000 without another attempt");
  deadline.run();check(t.closeRequests==1&&!allocatedReplacement(t),"old deadline cannot duplicate close or allocate");
 }
 static void late133DuringSecondRetryStillAcceptsSuccess(){
  Transport t=secondActualRetry();GattOwner owner=t.owner;BleRouteToken attempt=t.state.expected;
  Runnable deadline=t.routeTimers.get(attempt);
  SystemClock.now=43_000;t.handleConnectionState(owner.gatt,133,0,42_601);
  check(!t.state.connectionError133&&t.closeRequests==0,"receipt preceding current retry is ignored");
  t.handleConnectionState(new BluetoothGatt(),133,0,42_999);
  check(!t.state.connectionError133,"foreign wrapper is ignored");
  t.handleConnectionState(owner.gatt,133,0,42_999);
  SystemClock.now=50_601;t.handleConnectionState(owner.gatt,0,2,50_600);
  check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&!t.state.connectionError133
    &&t.state.post133Reassertions==0,"success before actual deadline clears recovery");
  deadline.run();Handler.advance(50_602);
  check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&owner.gatt.connects==2
    &&t.closeRequests==0&&!allocatedReplacement(t),"late deadline cannot retire successful original owner");
  t=secondActualRetry();owner=t.owner;deadline=t.routeTimers.get(t.state.expected);
  SystemClock.now=43_000;t.handleConnectionState(owner.gatt,133,0,42_999);
  t.apply(AndroidCentralRoute.radioOff(t.state,t.state.epoch));
  deadline.run();Handler.advance(50_602);
  check(t.state.phase==AndroidCentralRoute.Phase.WAIT_RADIO&&t.closeRequests==1
    &&owner.gatt.connects==2&&!allocatedReplacement(t),"radio-off cancels held deadline without a replacement owner");
 }
 static void scheduledRetryIsNotCreditedAsAlreadyIssued(){
  Transport t=fresh(1,true);GattOwner owner=t.owner;t.armRouteTimer(t.state.expected,8_000);
  Handler.advance(30_602);Handler.advance(31_602);
  SystemClock.now=32_000;t.handleConnectionState(owner.gatt,133,0,31_999);
  BleRouteToken waiting=t.state.expected;
  check(t.state.phase==AndroidCentralRoute.Phase.WAIT_REASSERT&&t.state.sameOwnerReassertions==2
    &&owner.gatt.connects==1&&t.state.post133Reassertions==0,"second counter is only a scheduled attempt");
  t.handleConnectionState(owner.gatt,133,0,32_000);
  check(t.state.expected.equals(waiting)&&t.closeRequests==0,"scheduled attempt cannot be prematurely retired");
  check(t.connectionRecoverySnapshot(SystemClock.now).contains("known133_budget_remaining=1"),"scheduled retry still has budget");
  Handler.advance(33_000);
  check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&owner.gatt.connects==2
    &&t.state.post133Reassertions==1,"unchanged early133 path issues its real retry");
  Handler.advance(40_999);check(t.closeRequests==0,"accepted early133 retry keeps8s");
  Handler.advance(41_000);check(t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING&&t.closeRequests==1,"early133 budget remains bounded");
 }
 static void unknownRegistrationSentinelDoesNotInventActualRetries(){
  for(int issued:new int[]{0,1}){
   Transport t=fresh(0,true);GattOwner owner=t.owner;t.armRouteTimer(t.state.expected,8_000);
   Handler.advance(30_602);
   if(issued==1){Handler.advance(35_602);Handler.advance(43_602);}
   check(t.state.phase==AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION
     &&t.state.sameOwnerReassertions>=3&&owner.gatt.connects==issued,"unknown-owner ladder uses sentinel, not actual issued count");
   SystemClock.now+=10;t.handleConnectionState(owner.gatt,133,0,SystemClock.now);
   check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&owner.gatt.connects==issued+1
     &&t.state.post133Reassertions==1&&t.closeRequests==0,"first133 after0/1actual retries retains existing one real retry");
   check(t.owner==owner&&ProcessGattRegistrationGateV2.owns(owner)&&!allocatedReplacement(t),"callback proves only exact retained owner");
  }
 }
 static void late133RetryIgnoresOldReceiptThenAcceptsSuccess(){
  Transport t=oneRetriedSystemWait();GattOwner owner=t.owner;SystemClock.now=52_356;
  t.handleConnectionState(owner.gatt,133,0,52_350);
  BleRouteToken retry=t.state.expected;Runnable retryTimer=t.routeTimers.get(retry);
  SystemClock.now=52_366;t.handleConnectionState(owner.gatt,133,0,52_355);
  check(t.state.expected.equals(retry)&&t.closeRequests==0&&owner.gatt.connects==2,"queued receipt before actual retry cannot spend its budget");
  check(t.decisions.stream().anyMatch(v->v.contains("connection_133_ignored:received_before_current_attempt")),"adapter preserves receipt-time rejection");
  t.handleConnectionState(new BluetoothGatt(),133,0,52_366);
  check(t.state.expected.equals(retry)&&t.closeRequests==0,"foreign wrapper cannot fail the late retry");
  SystemClock.now=52_500;t.handleConnectionState(owner.gatt,0,2,52_495);
  check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&!t.state.connectionError133&&t.state.post133Reassertions==0,"success clears recovery on the same owner");
  check(!t.routeTimers.containsKey(retry)&&t.owner==owner,"success cancels the retry deadline without changing owner");
  retryTimer.run();
  check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&owner.gatt.connects==2&&t.closeRequests==0&&!allocatedReplacement(t),"already-posted retry deadline cannot retire a progressed link");
 }
 static void late133RejectedOrThrowingRetryStillCannotReplaceOwner(){
  for(boolean throwing:new boolean[]{false,true}){
   Transport t=oneRetriedSystemWait();GattOwner owner=t.owner;
   owner.gatt.accepted=false;owner.gatt.throwsConnect=throwing;
   SystemClock.now=52_356;t.handleConnectionState(owner.gatt,133,0,52_350);
   check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&owner.gatt.connects==2&&t.state.post133Reassertions==1,"failed public call is still one bounded same-owner attempt");
   check(owner.connectionAttempt.snapshot(SystemClock.now).contains("call_result="+(throwing?"exception":"rejected")),"late retry records its actual call outcome");
   check(t.owner==owner&&ProcessGattRegistrationGateV2.owns(owner)&&t.closeRequests==0&&!allocatedReplacement(t),"call failure cannot create or release a native owner");
   Handler.advance(52_356);
   check(t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING&&t.closeRequests==1&&owner.gatt.connects==2&&!allocatedReplacement(t),"synchronous rejection requests bounded retirement without an unused8s window");
   check(t.decisions.stream().anyMatch(v->v.contains("reassert_call_failed:"+(throwing?"exception":"rejected")+":accepted=true, action=retire")),"decision records actual outcome and retirement");
   check(t.owner==owner&&ProcessGattRegistrationGateV2.owns(owner),"retirement request retains exact lease until teardown");
   Handler.advance(56_356);
   check(t.state.phase==AndroidCentralRoute.Phase.FAILED&&!allocatedReplacement(t),"unproven teardown fails closed after ordinary stop deadline");
  }
 }
 static void rejectedRegisteredRetryKeepsThreeAttemptBudget(){
  Transport t=fresh(1,true);GattOwner owner=t.owner;owner.gatt.accepted=false;
  t.armRouteTimer(t.state.expected,8_000);Handler.advance(30_602);
  check(t.state.phase==AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION&&owner.registrationProven,"first accepted attempt keeps8s before registration recovery");
  Handler.advance(31_602);
  check(owner.gatt.connects==1&&t.state.phase==AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION&&t.state.sameOwnerReassertions==1,"first rejected attempt proceeds to original3s pause");
  Handler.advance(34_601);check(owner.gatt.connects==1,"three-second retry pause is not shortened");
  Handler.advance(34_602);
  check(owner.gatt.connects==2&&t.state.phase==AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION,"second rejected attempt preserves stack-recovery pause");
  Handler.advance(39_601);check(owner.gatt.connects==2,"five-second system recovery pause is not shortened");
  Handler.advance(39_602);
  check(owner.gatt.connects==3&&t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING&&t.closeRequests==1,"three actual rejected reasserts precede retirement");
  check(!t.state.connectionError133&&t.owner==owner&&ProcessGattRegistrationGateV2.owns(owner)&&!allocatedReplacement(t),"rejection invents neither133 nor terminal lease evidence");
 }
 static void rejectedUnprovenRetryCannotShortenOwnerProtection(){
  for(boolean throwing:new boolean[]{false,true}){
   Transport t=fresh(0,true);GattOwner owner=t.owner;owner.gatt.accepted=false;owner.gatt.throwsConnect=throwing;
   t.armRouteTimer(t.state.expected,8_000);Handler.advance(30_602);
   Handler.advance(35_602);
   check(owner.gatt.connects==1&&t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&!owner.registrationProven,"unknown registration rejects shortcut");
   Handler.advance(43_601);
   check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&t.closeRequests==0,"unknown native owner retains full protection");
   Handler.advance(43_602);
   check(t.state.phase==AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION&&t.closeRequests==0&&t.owner==owner&&ProcessGattRegistrationGateV2.owns(owner)&&!allocatedReplacement(t),"unknown rejection cannot close or allocate native owner");
  }
 }
 static void queuedRejectedRetryRechecksOwnerTokenAndProgress(){
  for(int guard=0;guard<7;guard++){
   Transport t=fresh(1,true);GattOwner owner=t.owner;
   SystemClock.now=23_854;t.handleConnectionState(owner.gatt,133,0,23_849);
   owner.gatt.accepted=false;SystemClock.now=24_854;
   t.apply(AndroidCentralRoute.sameOwnerReassertElapsed(t.state,t.state.expected));
   BleRouteToken rejected=t.state.expected;
   if(guard==0)t.ingressFrozen=true;
   if(guard==1)t.closed=true;
   if(guard==2)owner.closing=true;
   if(guard==3)owner.registrationProven=false;
   if(guard==4)ProcessGattRegistrationGateV2.radioReset();
   if(guard==5)t.owner=new GattOwner(rejected);
   if(guard==6)t.handleConnectionState(owner.gatt,0,2,24_854);
   AndroidCentralRoute.State expected=t.state;Handler.advance(24_854);
   check(t.state==expected&&t.closeRequests==0&&!allocatedReplacement(t),"queued rejection rechecks changed guard"+guard);
   check(t.decisions.stream().noneMatch(v->v.startsWith("reassert_call_failed:")),"ineligible queued rejection is not reported as a new action");
  }
  Transport t=fresh(1,true);GattOwner owner=t.owner;owner.registrationProven=true;
  BleRouteToken old=t.state.expected;
  t.state=AndroidCentralRoute.registeredConnectionError133(t.state,old).state;
  t.state=AndroidCentralRoute.sameOwnerReassertElapsed(t.state,t.state.expected).state;
  owner.connectionAttempt.started(t.state.expected,SystemClock.now,true);
  t.postRejectedReassert(owner,old,false);Handler.advance(SystemClock.now);
  check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&t.closeRequests==0,"stale operation cannot fail newer attempt on same owner");
 }
 static void diagnosticExceptionCannotChangeActualConnectOutcome(){
  for(int outcome=0;outcome<3;outcome++){
   Transport t=fresh(1,true);GattOwner owner=t.owner;
   SystemClock.now=23_854;t.handleConnectionState(owner.gatt,133,0,23_849);
   owner.gatt.accepted=outcome==0;owner.gatt.throwsConnect=outcome==2;
   t.throwPlatformDiagnostics=true;t.throwError=true;t.throwLifecycle=true;
   SystemClock.now=24_854;
   t.apply(AndroidCentralRoute.sameOwnerReassertElapsed(t.state,t.state.expected));
   BleRouteToken attempt=t.state.expected;
   check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&t.routeTimers.containsKey(attempt),"full transition installs attempt deadline despite sink failures");
   String expected=outcome==0?"accepted":outcome==1?"rejected":"exception";
   check(owner.connectionAttempt.snapshot(SystemClock.now).contains("call_result="+expected),"diagnostic failure cannot misclassify an accepted public call");
   check(t.diagnosticSinkFailures.get()==(outcome==0?2:3),"passive failures are counted without controlling connection policy");
   Handler.advance(SystemClock.now);
   check(t.closeRequests==(outcome==0?0:1),"only actual rejected/exception outcome can request retirement");
   check(t.owner==owner&&ProcessGattRegistrationGateV2.owns(owner)&&!allocatedReplacement(t),"sink failure cannot establish native release");
   if(outcome==0){
    Handler.advance(32_853);check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING&&t.closeRequests==0,"accepted retry retains its full8s after diagnostic failure");
    Handler.advance(32_854);check(t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING&&t.closeRequests==1,"accepted attempt still reaches its ordinary deadline");
   }
  }
 }
 static void successStaleOwnerAndRadioResetAreFenced(){
  Transport t=fresh(1,true);SystemClock.now=23_854;t.handleConnectionState(t.owner.gatt,133,0,23_849);
  SystemClock.now=24_854;t.apply(AndroidCentralRoute.sameOwnerReassertElapsed(t.state,t.state.expected));
  BleRouteToken stale=t.state.expected;SystemClock.now=25_000;t.handleConnectionState(t.owner.gatt,0,2,24_995);
  check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&!t.state.connectionError133,"progress clears recovery");
  t.apply(AndroidCentralRoute.deadline(t.state,stale));check(t.closeRequests==0,"old deadline cannot retire progressed link");
  BluetoothGatt other=new BluetoothGatt();t.handleConnectionState(other,133,0,25_000);
  check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&t.closeRequests==0,"foreign wrapper ignored");
  t=fresh(1,true);GattOwner old=t.owner;ProcessGattRegistrationGateV2.radioReset();
  t.handleConnectionState(old.gatt,133,0,22_603);
  Handler.advance(SystemClock.now);
  check(t.owner==null&&old.gatt.closes==1&&t.closeRequests==0&&!ProcessGattRegistrationGateV2.acquisitionBlocked(),"radio reset exact owner proof releases late callback");
 }
 static void reassertFailureKeepsOwnerAndRecordsOutcome(){
  for(boolean throwing:new boolean[]{false,true}){
   Transport t=fresh(1,true);GattOwner owner=t.owner;owner.gatt.accepted=false;owner.gatt.throwsConnect=throwing;
   SystemClock.now=23_854;t.handleConnectionState(owner.gatt,133,0,23_849);
   SystemClock.now=24_854;t.apply(AndroidCentralRoute.sameOwnerReassertElapsed(t.state,t.state.expected));
   check(t.owner==owner&&ProcessGattRegistrationGateV2.owns(owner)&&owner.gatt.connects==1,"call failure cannot create/release owner");
   check(owner.connectionAttempt.snapshot(SystemClock.now).contains("call_result="+(throwing?"exception":"rejected")),"fixed call outcome");
  }
 }
 static void actualCallBoundariesSurviveMissingLifecycleSink(){
  for(int outcome=0;outcome<3;outcome++){
   Transport t=fresh(1,false);GattOwner candidate=t.owner;candidate.gatt=null;
   candidate.device.callMillis=7;candidate.device.throwsConnect=outcome==2;
   if(outcome==1)candidate.device.result=null;
   t.acquireProcessGateAndConnect(candidate,false);
   String expected=outcome==0?"wrapper":outcome==1?"null":"exception";
   check(t.platformDiagnostics.stream().anyMatch(v->v.contains("connect_gatt returned="+expected)
    &&v.contains("attempt_started_elapsed_ms=22602")&&v.contains("call_returned_elapsed_ms=22609")
    &&v.contains("call_duration_ms=7")),"initial actual boundaries reach phone channel even with no lifecycle sink");
   check(candidate.connectionAttempt.remainingMillis(candidate.ownerToken,22_609,8_000)==7_993,"call duration cannot renew actual attempt");
  }
  for(int outcome=0;outcome<3;outcome++){
   Transport t=fresh(1,true);GattOwner candidate=t.owner;candidate.gatt.callMillis=17;
   candidate.gatt.accepted=outcome==0;candidate.gatt.throwsConnect=outcome==2;
   t.reassertSameGatt(t.state.expected);
   String expected=outcome==0?"true":outcome==1?"false":"exception";
   check(t.platformDiagnostics.stream().anyMatch(v->v.contains("same_wrapper_reassert result="+expected)
    &&v.contains("attempt_started_elapsed_ms=22602")&&v.contains("call_returned_elapsed_ms=22619")
    &&v.contains("call_duration_ms=17")),"reassert outcome and exact times reach phone channel");
   check(t.owner==candidate&&ProcessGattRegistrationGateV2.owns(candidate)&&candidate.gatt.connects==1,"timing never changes owner or invokes another call");
   check(candidate.connectionAttempt.remainingMillis(t.state.expected,22_619,8_000)==7_983,"reassert duration is part of its original 8s window");
  }
 }
 static AndroidCentralRoute.State enrolledStartup(long epoch) {
  return AndroidCentralRoute.start(enrolledRequest(epoch)).state;
 }
 static IphoneTransportStartRequest enrolledRequest(long epoch) {
  return new IphoneTransportStartRequest(new BleRouteEpoch(11,epoch),
    "AA:BB:CC:DD:EE:FF","11111111-1111-1111-1111-111111111111",true,0,
    IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY);
 }
 static IphoneLeEnrollmentRecordV2 enrolledRecord(String le) {
  byte[] key=new byte[32];Arrays.fill(key,(byte)1);
  return new IphoneLeEnrollmentRecordV2("AA:BB:CC:DD:EE:FF",le,
    UUID.fromString("11111111-1111-1111-1111-111111111111"),
    UUID.fromString("22222222-2222-2222-2222-222222222222"),key,7L);
 }
 static void repeated133PresenceAcrossAdapterEpochs() {
  IphoneLeEnrollmentRecordV2 record=enrolledRecord("12:34:56:78:9A:BC");
  Transport first=fresh(1,true);first.enrollmentRecord=record;
  Transport.enrolledRecovery.activate(first.state.epoch,first.state.acquisitionMode);
  first.handleConnectionState(first.owner.gatt,133,0,23_000);
  first.handleConnectionState(first.owner.gatt,133,0,23_001);
  check(Transport.enrolledRecovery.remaining(first.state.epoch,record,23_002)==0,"single native client, duplicate callback");
  Transport second=fresh(1,true);second.enrollmentRecord=record;
  AndroidCentralRoute.State startup=enrolledStartup(14);
  second.state=AndroidCentralRoute.startupQuietElapsed(startup,startup.expected,true).state;
  Transport.enrolledRecovery.activate(second.state.epoch,second.state.acquisitionMode);
  ProcessGattRegistrationGateV2.radioReset();
  second.owner=new GattOwner(second.state.expected);
  check(ProcessGattRegistrationGateV2.tryAcquire(second.owner),"second distinct native client lease");
  SystemClock.now=60_000;
  second.owner.connectionAttempt.started(second.state.expected,30_000,false);
  second.handleConnectionState(second.owner.gatt,133,0,60_000);
  Transport resumed=new Transport();resumed.enrollmentRecord=record;
  resumed.state=enrolledStartup(15);
  Transport.enrolledRecovery.activate(resumed.state.epoch,resumed.state.acquisitionMode);
  Transport.enrolledRecovery.clearFor(first.state.epoch);
  check(Transport.enrolledRecovery.remaining(first.state.epoch,null,61_000)==0,"old timer cannot read or erase new recovery");
  Handler.reset();SystemClock.now=61_000;
  resumed.armRouteTimer(resumed.state.expected,3000);
  Handler.advance(64_000);
  check(resumed.state.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE
    && resumed.scanRunning,"new adapter/epoch inherits remaining BLE presence window");
  BleRouteToken scan=resumed.state.expected;
  check(!resumed.effects.stream().anyMatch(e->e.type==BleRouteEffect.Type.CONNECT_SELECTED_BOND),
    "no blind fresh client during the quiet period");
  BleRouteTransition<AndroidCentralRoute.State> radioOff=AndroidCentralRoute.radioOff(resumed.state,resumed.state.epoch);
  check(radioOff.effects.stream().anyMatch(e->e.type==BleRouteEffect.Type.STOP_SCAN),"radio off cancels exact scan");
  check(!AndroidCentralRoute.deadline(radioOff.state,scan).accepted,"radio off rejects queued fallback");
  BleRouteTransition<AndroidCentralRoute.State> advertised=AndroidCentralRoute.enrolledConnectableAdvertisement(resumed.state,scan);
  check(advertised.accepted && advertised.effects.stream().anyMatch(e->e.type==BleRouteEffect.Type.CONNECT_GATT),
    "resolved exact scan result can start immediately");
  check(!AndroidCentralRoute.deadline(advertised.state,scan).accepted,"late timer cannot start second wrapper");
  resumed.handleScanFailure(resumed.activeScan,2);
  check(!resumed.scanRunning && resumed.state.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE,
    "scanner registration failure preserves original fallback timer");
  Handler.advance(89_999);
  check(resumed.state.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE,"wait deadline unchanged across epoch");
  Handler.advance(90_000);
  check(!resumed.scanRunning && resumed.state.phase==AndroidCentralRoute.Phase.CONNECTING
    && resumed.effects.stream().filter(e->e.type==BleRouteEffect.Type.CONNECT_SELECTED_BOND).count()==1,
    "one fallback direct connect without advertisement");
  check(!AndroidCentralRoute.enrolledConnectableAdvertisement(resumed.state,scan).accepted,"late scan cannot start another wrapper");
  ProcessGattRegistrationGateV2.radioReset(); resumed.owner=new GattOwner(resumed.state.expected);
  check(ProcessGattRegistrationGateV2.tryAcquire(resumed.owner),"fallback owns exact client");
  resumed.handleConnectionState(resumed.owner.gatt,0,2,90_001);
  check(resumed.state.phase==AndroidCentralRoute.Phase.DISCOVERING,"success accepted after fallback");
  Transport.enrolledRecovery.failed(record,first.owner.ownerToken,90_100);
  BleRouteToken another=new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL,resumed.state.epoch,15L,1L);
  Transport.enrolledRecovery.failed(record,another,90_100);
  check(Transport.enrolledRecovery.remaining(resumed.state.epoch,record,90_101)==0,
    "success cleared preceding failures; stale callback from retired adapter ignored");
  Transport.enrolledRecovery.failed(record,resumed.owner.ownerToken,91_000);
  check(Transport.enrolledRecovery.remaining(resumed.state.epoch,record,91_001)>0,"two distinct failures");
  check(Transport.enrolledRecovery.remaining(resumed.state.epoch,enrolledRecord("01:23:45:67:89:AB"),91_002)==0,
    "different enrolled LE binding starts normally");
  Transport.enrolledRecovery.failed(record,another,100_000);
  Transport.enrolledRecovery.failed(record,resumed.owner.ownerToken,230_000);
  check(Transport.enrolledRecovery.remaining(resumed.state.epoch,record,230_001)==0,"old failure no longer counts");
 }
 static Transport waitingAfterPersistent133(){
  Handler.reset();SystemClock.now=90_000;
  Transport transport=new Transport();
  transport.startRequest=enrolledRequest(20);
  transport.state=AndroidCentralRoute.start(transport.startRequest).state;
  transport.enrollmentRecord=enrolledRecord("12:34:56:78:9A:BC");
  BleRouteEpoch epoch=transport.state.epoch;
  Transport.enrolledRecovery.activate(epoch,transport.state.acquisitionMode);
  Transport.enrolledRecovery.clearFor(epoch);
  for(int owner=1;owner<=3;owner++){
   Transport.enrolledRecovery.failed(transport.enrollmentRecord,
      new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL,epoch,owner,1),30_000L*owner);
  }
  transport.armRouteTimer(transport.state.expected,3_000);
  Handler.advance(93_000);
  check(transport.scanRunning && transport.state.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE,
    "third distinct 133 opens a new post-drain presence window");
  return transport;
 }
 static void replacementClampsOnlyTheScanAndKeepsEarlyAdvertisement() {
  for(boolean advertised:new boolean[]{false,true}){
   Handler.reset();SystemClock.now=90_000;
   Transport t=new Transport();
   t.startRequest=enrolledRequest(26);
   t.enrollmentRecord=enrolledRecord("12:34:56:78:9A:BC");
   t.state=AndroidCentralRoute.start(t.startRequest).state;
   BleRouteEpoch epoch=t.state.epoch;
   Transport.enrolledRecovery.activate(epoch,IphoneAcquisitionModeV2.EXPLICIT_BOOTSTRAP_SCAN);
   Transport.enrolledRecovery.activate(epoch,t.state.acquisitionMode,()->true);
   for(int id=1;id<=2;id++){
    Transport.enrolledRecovery.failed(t.enrollmentRecord,
      new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL,epoch,id,1),40_000L*id,true);
   }
   t.armRouteTimer(t.state.expected,3_000);
   Handler.advance(93_000);
   check(t.scanRunning&&t.state.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE,"scan expected");
   check(t.decisions.stream().anyMatch(x->x.contains("package_replaced_slow_133:delay_ms=8000")),
      "visible replacement reason and deadline");
   check(!Transport.enrolledRecovery.shortReplacementScan(epoch),"one scan per slow owner");
   if(advertised) {
    Handler.advance(93_100);
    BluetoothDevice enrolled=new BluetoothDevice();enrolled.address=t.enrollmentRecord.leIdentityAddress;
    t.handleScanResult(t.activeScan,new ScanResult(enrolled,SystemClock.elapsedRealtimeNanos(),true,null));
    check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING,"connect as soon as phone appears");
   }else{
    t.handleScanFailure(t.activeScan,2);
    Handler.advance(100_999);
    check(t.state.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE,"no early blind retry");
   }
   Handler.advance(101_000);
   check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING,"bounded fallback even if scanner fails");
   check(t.effects.stream().filter(e->e.type==BleRouteEffect.Type.CONNECT_GATT
     ||e.type==BleRouteEffect.Type.CONNECT_SELECTED_BOND).count()==1,"only one new client request");
   Transport.enrolledRecovery.clearFor(epoch);
  }
 }
 static void persistent133OnlyAcceptsFreshConnectableExactBond(){
  Transport t=waitingAfterPersistent133();
  ScanAttempt scan=t.activeScan;
  long observed=SystemClock.elapsedRealtimeNanos();
  BluetoothDevice wrong=new BluetoothDevice();
  BluetoothDevice enrolled=new BluetoothDevice();enrolled.address=t.enrollmentRecord.leIdentityAddress;
  ScanRecord helper=new ScanRecord(List.of(new ParcelUuid(IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE)));
  t.handleScanResult(scan,new ScanResult(wrong,observed,true,helper));
  t.handleScanResult(scan,new ScanResult(enrolled,observed-1,true,helper));
  t.handleScanResult(scan,new ScanResult(enrolled,observed+1,true,helper));
  t.handleScanResult(scan,new ScanResult(enrolled,observed,false,helper));
  Handler.advance(96_001);
  t.handleScanResult(scan,new ScanResult(enrolled,observed,true,helper));
  check(t.scanRunning && t.matchedBootstrapDevice==null
    && t.state.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE,
    "unrelated, stale, future and non-connectable results do not open a client");
  check(t.decisions.stream().anyMatch(v->v.contains("enrolled_scan_result:non_connectable")),
    "journal distinguishes presence without permission to initiate an early connection");
  IphoneBleAdvertisement synthetic=new IphoneBleAdvertisement(IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
    IphoneBleProtocolV2.VERSION,BlePeerRole.IPHONE_HELPER_PERIPHERAL,true,true);
  check(!AndroidCentralRoute.advertisement(t.state,scan.token,synthetic).accepted,
    "generic Helper advertisement cannot stand in for connectable enrolled presence");
  observed=SystemClock.elapsedRealtimeNanos();
  enrolled.bondState=10;
  t.handleScanResult(scan,new ScanResult(enrolled,observed,true,null));
  enrolled.bondState=BluetoothDevice.BOND_BONDED;t.selected.matches=2;
  t.handleScanResult(scan,new ScanResult(enrolled,observed,true,null));
  check(t.scanRunning && t.matchedBootstrapDevice==null,"ambiguous or no longer bonded phone cannot trigger early connect");
  t.selected.matches=1;
  t.handleScanResult(scan,new ScanResult(enrolled,observed,true,null));
  check(!t.scanRunning && t.matchedBootstrapDevice==enrolled
    && t.state.phase==AndroidCentralRoute.Phase.CONNECTING
    && t.effects.stream().filter(e->e.type==BleRouteEffect.Type.CONNECT_GATT).count()==1,
    "connectable exact bond connects promptly even with no visible Helper UUID");
  check(t.decisions.stream().anyMatch(v->v.contains("helper_service_advertised=false")),
    "diagnostic does not manufacture Helper advertisement evidence");
  t.handleScanResult(scan,new ScanResult(enrolled,observed,true,helper));
  Handler.advance(150_000);
  check(t.effects.stream().noneMatch(e->e.type==BleRouteEffect.Type.CONNECT_SELECTED_BOND),
    "late advertisement and canceled fallback cannot open a second client");
 }
 static void persistent133KeepsOneBoundedFallbackWhenScannerFails(){
  Transport t=waitingAfterPersistent133();
  t.handleScanFailure(t.activeScan,2);
  Handler.advance(149_999);
  check(t.state.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE,
    "scanner failure does not consume persistent backoff or restart its clock");
  Handler.advance(150_000);
  check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING
    && t.effects.stream().filter(e->e.type==BleRouteEffect.Type.CONNECT_SELECTED_BOND).count()==1,
    "bounded fallback attempts the exact saved bond once with unavailable scan");
  Transport.enrolledRecovery.clearFor(t.state.epoch);
  Transport normal=new Transport();normal.startRequest=enrolledRequest(21);
  normal.state=AndroidCentralRoute.start(normal.startRequest).state;
  normal.enrollmentRecord=t.enrollmentRecord;
  Transport.enrolledRecovery.activate(normal.state.epoch,normal.state.acquisitionMode);
  normal.armRouteTimer(normal.state.expected,3_000);
  Handler.advance(153_000);
  check(!normal.scanRunning && normal.state.phase==AndroidCentralRoute.Phase.CONNECTING
    && normal.effects.stream().filter(e->e.type==BleRouteEffect.Type.CONNECT_SELECTED_BOND).count()==1,
    "healthy startup does not wait for scan or the persistent recovery window");
 }
 // Each acquisition starts after the previous test owner's terminal drain. Use a new epoch
 // with the same numeric owner to exercise identity checks across adapter replacements.
 static Transport acquiredClient(int epoch,long now,IphoneLeEnrollmentRecordV2 record){
  return acquiredClient(epoch,now,record,false);
 }
 static Transport acquiredClient(int epoch,long now,IphoneLeEnrollmentRecordV2 record,boolean replacement){
  Handler.reset();SystemClock.now=now;
  ProcessGattRegistrationGateV2.radioReset();
  Transport t=new Transport();
  t.startRequest=enrolledRequest(epoch); t.enrollmentRecord=record;
  AndroidCentralRoute.State s=AndroidCentralRoute.start(t.startRequest).state;
  t.state=AndroidCentralRoute.startupQuietElapsed(s,s.expected,true).state;
  Transport.enrolledRecovery.activate(t.state.epoch,t.state.acquisitionMode,()->replacement);
  t.owner=new GattOwner(t.state.expected); t.owner.gatt=null;
  t.acquireProcessGateAndConnect(t.owner,false);
  t.armRouteTimer(t.state.expected,AndroidCentralRoute.CONNECT_TIMEOUT_MS);
  check(t.owner.device.nativeCalls==1,"one direct start");
  return t;
 }
 static Transport replacementClient(){
  Transport.enrolledRecovery.activate(new BleRouteEpoch(11,47),IphoneAcquisitionModeV2.EXPLICIT_BOOTSTRAP_SCAN);
  return acquiredClient(48,264_963L,enrolledRecord("12:34:56:78:9A:BC"),true);
 }
 static void enrollmentEdgeDuringReplacement(){
  for(int mode=0;mode<10;mode++){
   // 3.9.4: selected phone edge 73 ms before the enrollment read completed.
   final long base=686226;
   Handler.reset();SystemClock.now=683082;ProcessGattRegistrationGateV2.radioReset();
   Transport t=new Transport();
   t.enrollmentReadPending=mode!=1;
   t.closed=mode==2;t.ingressFrozen=mode==3;
   t.selectedPhonePresent();Handler.advance(SystemClock.now);
   check(!t.selectedPhonePresencePending&&t.owner==null&&t.effects.isEmpty(),"hint cannot allocate or wake");
   check((t.enrollmentPresenceAt>=0)==(mode==0||mode>=4),"only a loading epoch can retain the edge");
   t.closed=t.ingressFrozen=t.enrollmentReadPending=false;
   if(mode==4)t.enrollmentPresenceAt=base-5000; // expires exactly at registration
   if(mode==5)t.enrollmentPresenceAt=base+4000; // clock regression
   t.startRequest=enrolledRequest(48);
   t.enrollmentRecord=enrolledRecord("12:34:56:78:9A:BC");
   t.enrollmentRecordPending=mode==6;
   AndroidCentralRoute.State s=AndroidCentralRoute.start(t.startRequest).state;
   t.state=AndroidCentralRoute.startupQuietElapsed(s,s.expected,true).state;
   Transport.enrolledRecovery.activate(new BleRouteEpoch(11,47),IphoneAcquisitionModeV2.EXPLICIT_BOOTSTRAP_SCAN);
   boolean replaced=mode!=7;
   Transport.enrolledRecovery.activate(t.state.epoch,t.state.acquisitionMode,()->replaced);
   SystemClock.now=base;t.owner=new GattOwner(t.state.expected);t.owner.gatt=null;
   t.acquireProcessGateAndConnect(t.owner,false);
   t.armRouteTimer(t.state.expected,AndroidCentralRoute.CONNECT_TIMEOUT_MS);
   if(mode==8)t.owner.gatt.mClientIf=0;
   if(mode==9)t.receiptDuringProbe=true;
   Handler.advance(base+2999);
   check(t.owner.device.nativeCalls==1&&t.owner.gatt.connects==0,"no early second call");
   Handler.advance(base+3000);
   check(t.owner.gatt.connects==0,"Classic cannot preempt the first registered LE scan");
   check(t.decisions.stream().anyMatch(v->v.startsWith("enrollment_presence:registered:"))==(mode==0),
     "mode "+mode+" registration, identity, freshness, replacement");
   if(mode!=0)continue;
   check(t.enrollmentPresenceAt<0&&t.scanRunning&&t.state.sameOwnerReassertions==0,"edge consumed, LE still scanning");
   check(t.decisions.stream().anyMatch(v->v.startsWith("enrollment_presence:registered:age_ms=6144")),
      "measured hint age without exposing identity");
   Handler.advance(base+16999);
   check(t.owner.gatt.connects==1&&t.closeRequests==0,"late callback budget is preserved");
   Handler.advance(base+27088);
   check(t.owner.gatt.connects==2&&t.owner.device.nativeCalls==1,"bounded original ladder, sole owner");
   t.handleConnectionState(t.owner.gatt,0,2,SystemClock.now);
   check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING,"late success retained");
  }
 }
 static void replacement388Timings(){
  for(int mode=0;mode<3;mode++){
   Transport t=replacementClient();
   long base=SystemClock.now;
   GattOwner first=t.owner;
   if(mode==1){t.selectedPhonePresencePending=true;t.applySelectedPhonePresenceIfPossible();}
   Handler.advance(base+2_999);
   check(first.gatt.connects==0&&!t.scanRunning&&t.probes==0,"fresh call is untouched");
   Handler.advance(base+3_000);
   check(first.registrationProven&&t.probes==1,"one positive registration probe at 3s");
   check(t.decisions.stream().anyMatch(x->x.startsWith("silent_registration_probe:registered:")
      &&x.contains("stack=scheduled")),"diagnostic admission included with registration probe");
   check(t.scanRunning&&first.gatt.connects==0,"wait for enrolled presence");
   if(mode==2)t.apply(AndroidCentralRoute.systemConnectionAdvertisement(t.state,t.state.expected));
   Handler.advance(base+3_999);
   check(first.gatt.connects==(mode==2?1:0),"only enrolled LE advances the same wrapper");
   Handler.advance(base+4_000);
   check(!t.scanRunning&&first.gatt.connects==1&&t.state.sameOwnerReassertions==1,"first actual wake");
   Handler.advance(base+16_830);
   check(!t.scanRunning&&first.gatt.connects==1&&t.probes==1,"late callback keeps original window");
   t.handleConnectionState(first.gatt,0,2,SystemClock.now);
   check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&t.owner==first,"3.8.8 late success");
   Handler.advance(base+20_000);
   check(first.device.nativeCalls==1&&first.gatt.connects==1&&t.closeRequests==0
      &&ProcessGattRegistrationGateV2.owns(first),"stale timers cannot reset a healthy wrapper");
  }
 }
 static void replacementProofAndQueuedReceipts(){
  for(int mode=0;mode<2;mode++){
   Transport t=replacementClient();long base=SystemClock.now;
   t.unavailableRegistration=mode==1;
   t.owner.gatt.mClientIf=0;
   Handler.advance(base+7_999);
   check(!t.scanRunning&&!t.owner.registrationProven&&t.probes==1&&t.owner.gatt.connects==0,
     "missing proof never shortens a fresh call");
   t.unavailableRegistration=false;t.owner.gatt.mClientIf=1;
   Handler.advance(base+8_000);
   check(t.scanRunning&&t.probes==2,"ordinary deadline remains absolute");
   Handler.advance(base+9_000);
   check(t.owner.gatt.connects==1,"ordinary reassert remains available");
  }
  for(int mode=0;mode<6;mode++){
   Transport t=replacementClient();long base=SystemClock.now;
   if(mode==0){
    Handler.advance(base+142);t.handleConnectionState(t.owner.gatt,0,2,SystemClock.now);
   }else if(mode==1)t.owner.connectionAttempt.noteConnectionReceipt();
   else if(mode==2)t.receiptDuringProbe=true;
   else if(mode==3||mode==4){
    Handler.advance(base+3_500);
    if(mode==3)t.owner.connectionAttempt.noteConnectionReceipt();
    else t.receiptDuringReassertTrace=true;
   }else{
    Handler.advance(base+3_500);t.handleConnectionState(t.owner.gatt,0,2,SystemClock.now);
   }
   Handler.advance(base+4_010);
   check(t.owner.gatt.connects==0&&t.closeRequests==0,"no wake once first callback received");
   if(mode!=0&&mode!=5)t.handleConnectionState(t.owner.gatt,0,2,base+3_000);
   check(!t.scanRunning&&t.state.phase==AndroidCentralRoute.Phase.DISCOVERING,"queued success wins");
   Handler.advance(base+8_100);
   check(t.owner.gatt.connects==0&&t.closeRequests==0,"stale early and normal timers fenced");
  }
 }
 static void queuedFirstCallbackAfterReassert(){
  for(boolean receiptDuringTrace:new boolean[]{false,true}){
   Transport t=oneRetriedSystemWait();GattOwner owner=t.owner;
   t.receiptDuringReassertTrace=receiptDuringTrace;
   if(!receiptDuringTrace)owner.connectionAttempt.noteConnectionReceipt();
   Handler.advance(42_602);
   check(owner.gatt.connects==1 && owner.evidenceSamples.reasserts==1
     && owner.connectionAttempt.reassertCallsFor(owner.ownerToken)==1,
     "a queued receipt wins over the second reassertion, including a race with diagnostics");
   t.handleConnectionState(owner.gatt,0,2,42_601);
   check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&t.closeRequests==0,
     "registered success uses original owner");
  }
 }
 static void slow133AfterTwoCallsIsBoundedAndRevocable(){
  for(int mode=0;mode<10;mode++){
   Transport t=replacementClient();long base=SystemClock.now;GattOwner owner=t.owner;
   Handler.advance(base+30_005);
   Runnable old=t.routeTimers.get(t.state.expected);ScanAttempt scan=t.activeScan;
   check(owner.registrationProven&&owner.gatt.connects==2,"exact registered owner and spent retries");
   // The initial Binder callback is held up on the worker for 1.2 s.
   SystemClock.now=base+31_205;
   if(mode==7)t.enrollmentRecordPending=true;
   if(mode==8)t.radioResetProven=true;
   if(mode==9)owner.registrationProven=false;
   t.handleConnectionState(owner.gatt,133,0,base+30_005);
   if(mode>=7){
    check(t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING&&t.closeRequests==1,
      "pending enrollment, reset or missing prior registration cannot extend the owner");
    continue;
   }
   check(t.state.phase==AndroidCentralRoute.Phase.WAIT_LATE_133&&!t.scanRunning&&t.closeRequests==0
     &&t.routeTimers.size()==1&&ProcessGattRegistrationGateV2.owns(owner),"retain only this registered wrapper");
   BleRouteToken window=t.state.expected;
   old.run();advertisement(t,scan);t.selectedPhonePresent();
   t.handleConnectionState(new BluetoothGatt(),0,2,SystemClock.now);
   Handler.advance(base+31_500);t.handleConnectionState(owner.gatt,133,0,SystemClock.now);
   check(t.state.expected.equals(window)&&owner.gatt.connects==2&&t.closeRequests==0
     &&t.connectionRecoverySnapshot(SystemClock.now).contains("known133_budget_remaining=0"),
     "ignore Classic, stale scan and foreign callback, no timer renewal");
   Handler.advance(base+31_999);
   check(t.closeRequests==0,"success remains possible");
   if(mode==1)t.handleConnectionState(owner.gatt,0,2,SystemClock.now);
   if(mode==2)t.apply(AndroidCentralRoute.radioOff(t.state,t.state.epoch));
   if(mode==3)t.apply(AndroidCentralRoute.stop(t.state,t.state.epoch,"switch phone"));
   if(mode==4)t.handleConnectionState(owner.gatt,19,0,SystemClock.now);
   if(mode==5){
    SystemClock.now=base+32_000;t.handleConnectionState(owner.gatt,0,2,SystemClock.now);
   }
   if(mode==6){
    t.enrollmentRecordPending=true;t.handleConnectionState(owner.gatt,0,2,SystemClock.now);
   }
   Handler.advance(base+32_000);
   if(mode==1){
    check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&t.closeRequests==0
      &&!t.state.notificationsReady()&&!t.state.connectionError133,"late success starts ordinary discovery only");
   }else{
    check(t.closeRequests==1&&!t.routeTimers.containsKey(window),"release request by original +32 s or earlier");
    if(mode==0)check(t.state.retiringAfter133,"retain failure classification for terminal recovery");
    t.handleConnectionState(owner.gatt,0,2,SystemClock.now);
    check(t.state.phase!=AndroidCentralRoute.Phase.DISCOVERING,"late or revoked callback cannot restore a session");
   }
   check(owner.gatt.connects==2&&!allocatedReplacement(t),"no extra connect or second wrapper");
  }
 }
 static void replacement410Silent(){
  for(int mode=0;mode<4;mode++){
   Transport t=replacementClient();long base=SystemClock.now;GattOwner first=t.owner;
   t.enrollmentPresenceAt=base-3479;
   Handler.advance(base+3015);
   ScanAttempt scan=t.activeScan;
   check(t.scanRunning&&first.gatt.connects==0&&scan!=null,"early edge cannot cancel scan");
   t.selectedPhonePresent();Handler.advance(base+3350);
   check(t.activeScan==scan&&first.gatt.connects==0&&!t.selectedPhonePresencePending,
       "later Classic edges cannot shorten or reset this timer");
   if(mode==0){
    t.handleConnectionState(first.gatt,0,2,SystemClock.now);
    Handler.advance(base+4000);
    check(!t.scanRunning&&first.gatt.connects==0&&t.state.phase==AndroidCentralRoute.Phase.DISCOVERING,
      "progress cancels the blind wake");
    continue;
   }
   if(mode==1){
    advertisement(t,scan);
    check(!t.scanRunning&&first.gatt.connects==1,"exact enrolled LE can still prompt");
   }
   Handler.advance(base+16999);
   check(first.gatt.connects==1&&t.closeRequests==0,"no extra wake or early retire");
   Handler.advance(base+23940);
   check(first.gatt.connects==2&&first.device.nativeCalls==1&&t.closeRequests==0&&!allocatedReplacement(t),
      "two bounded calls on the sole client up to the observed shutdown");
   if(mode==3){
    t.apply(AndroidCentralRoute.radioOff(t.state,t.state.epoch));
    Handler.advance(base+65000);
    check(!t.scanRunning&&first.gatt.connects==2&&t.state.phase==AndroidCentralRoute.Phase.WAIT_RADIO,
        "radio reset fences late timers");
   }else{
    t.handleConnectionState(first.gatt,0,2,SystemClock.now);
    check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&t.owner==first,"late progress retained");
   }
  }
 }
 static void replacement409FirstRetryPresence(){
  for(int mode=0;mode<6;mode++){
   Transport t=replacementClient();long base=SystemClock.now;GattOwner first=t.owner;
   t.enrollmentPresenceAt=base-3479;
   Handler.advance(base+3000);
   check(first.gatt.connects==0&&t.scanRunning,"Classic hint recorded without displacing LE");
   Handler.advance(base+4000);
   check(first.gatt.connects==0&&t.scanRunning,"use early Classic credit to keep scanning");
   Handler.advance(base+8999);
   check(first.gatt.connects==0&&t.scanRunning,"do not reassert early from Classic");
   Handler.advance(base+9000);
   check(first.gatt.connects==1&&!t.scanRunning,"one blind wake at the original 8 + 1 s bound");
   Handler.advance(base+30017);
   t.handleConnectionState(first.gatt,133,0,SystemClock.now);
   Handler.advance(base+32000);
   check(t.closeRequests==1&&t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING
     &&ProcessGattRegistrationGateV2.owns(first)&&!t.scanRunning,"no premature scan or second owner");
   Handler.advance(base+34020);
   ProcessGattRegistrationGateV2.release(first);t.owner=null;
   t.apply(AndroidCentralRoute.attemptTeardownComplete(t.state,t.state.expected));
   if(mode==4)t.enrollmentRecordPending=true;
   if(mode==5)t.enrollmentRecord=enrolledRecord("01:23:45:67:89:AB");
   Handler.advance(base+34519);check(!t.scanRunning,"normal retry cooldown intact");
   Handler.advance(base+34520);
   if(mode>=4){
    check(!t.scanRunning&&t.state.phase==AndroidCentralRoute.Phase.CONNECTING,"no inherited exception");
    continue;
   }
   check(t.scanRunning&&t.state.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE,
    "one exact preconnect window after first slow 133");
   check(t.decisions.stream().anyMatch(x->x.contains("classic_then_slow_133:delay_ms=2000")),"visible reason");
   check(Transport.enrolledRecovery.takeFirstRetryPresence(t.state.epoch,t.enrollmentRecord,SystemClock.now)==0,
    "no renewal");
   ScanAttempt scan=t.activeScan;
   t.selectedPhonePresent();Handler.advance(base+34550);
   check(t.scanRunning&&t.owner==null,"Classic does not bypass LE");
   if(mode==0){
    advertisement(t,scan);
    check(!t.scanRunning&&t.state.phase==AndroidCentralRoute.Phase.CONNECTING
       &&t.matchedBootstrapDevice!=null,"fresh enrolled facade connects immediately");
   }
   if(mode==1)t.handleScanFailure(scan,2);
   if(mode==2)t.apply(AndroidCentralRoute.radioOff(t.state,t.state.epoch));
   if(mode==3){
    BluetoothDevice wrong=new BluetoothDevice();wrong.address="AA:11:22:33:44:55";
    t.handleScanResult(scan,new ScanResult(wrong,SystemClock.elapsedRealtimeNanos(),true,null));
    check(t.scanRunning,"foreign LE cannot replace the bond");
   }
   Handler.advance(base+36519);
   if(mode==1||mode==3)check(t.state.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE,"no blind early retry");
   Handler.advance(base+36520);
   advertisement(t,scan);
   check(t.effects.stream().filter(e->e.type==BleRouteEffect.Type.CONNECT_GATT
       ||e.type==BleRouteEffect.Type.CONNECT_SELECTED_BOND).count()==(mode==2?0:1),"no duplicate or revoked retry");
   check(!t.scanRunning&&t.state.phase==(mode==2?AndroidCentralRoute.Phase.WAIT_RADIO:
       AndroidCentralRoute.Phase.CONNECTING),"exact fallback deadline or radio off");
  }
 }
 static void replacement411TwoOwners(){
  for(int mode=0;mode<6;mode++){
   Transport t=replacementClient();long base=SystemClock.now;GattOwner first=t.owner;
   t.enrollmentPresenceAt=base-3479;
   Handler.advance(base+3000);ScanAttempt early=t.activeScan;
   Handler.advance(base+6200);
   check(t.scanRunning&&early==t.activeScan&&first.gatt.connects==0,"only fresh LE or scan failure may advance the wait");
   if(mode==0){
    advertisement(t,early);
    check(!t.scanRunning&&first.gatt.connects==1,"formerly missed +6.2s LE prompts once");
    Handler.advance(base+16999);
    check(t.probes==1,"no premature recovery after fresh LE");
    t.handleConnectionState(first.gatt,0,2,SystemClock.now);
    Handler.advance(base+20000);
    check(first.gatt.connects==1&&t.state.phase==AndroidCentralRoute.Phase.DISCOVERING,"late success stops ladder");
    continue;
   }
   if(mode==1){
    t.handleScanFailure(early,2);
    Handler.advance(base+6200);
    check(!t.scanRunning&&first.gatt.connects==1,"scanner failure restores expired blind slot");
    Handler.advance(base+9000);
    check(first.gatt.connects==1,"no duplicate after scanner failure");
    continue;
   }
   Handler.advance(base+9000);
   check(first.gatt.connects==1,"bounded blind fallback");
   Handler.advance(base+17000);
   check(t.scanRunning&&t.probes==2,"time spent scanning is not charged again");
   Handler.advance(base+30013);
   check(first.gatt.connects==2,"same total calls before first 133");
   t.handleConnectionState(first.gatt,133,0,SystemClock.now);
   Handler.advance(base+31999);
   check(t.closeRequests==0&&t.state.phase==AndroidCentralRoute.Phase.WAIT_LATE_133,"accept delayed callback");
   Handler.advance(base+32_000);
   check(t.closeRequests==1&&ProcessGattRegistrationGateV2.owns(first),"drain before replacement");
   Handler.advance(base+34_020);
   ProcessGattRegistrationGateV2.release(first);t.owner=null;
   t.apply(AndroidCentralRoute.attemptTeardownComplete(t.state,t.state.expected));
   Handler.advance(base+34_520);
   check(t.scanRunning&&t.owner==null,"short preconnect scan after the proven drain");
   Handler.advance(base+36_520);
   check(!t.scanRunning&&t.state.phase==AndroidCentralRoute.Phase.CONNECTING,"preconnect scan expired");
   GattOwner next=new GattOwner(t.state.expected);next.gatt=null;t.owner=next;
   long nextBase=SystemClock.now;
   t.acquireProcessGateAndConnect(next,false);
   t.armRouteTimer(t.state.expected,AndroidCentralRoute.CONNECT_TIMEOUT_MS);
   Handler.advance(nextBase+3000);
   ScanAttempt recovery=t.activeScan;
   if(mode==2){
    Handler.advance(nextBase+3200);t.handleScanFailure(recovery,2);
    Handler.advance(nextBase+3999);
    check(next.gatt.connects==0,"failed scan does not shorten 4.1.1 fallback");
    Handler.advance(nextBase+4000);
    check(next.gatt.connects==1,"early scanner failure keeps previous fallback");
    continue;
   }
   Handler.advance(nextBase+6200);
   advertisement(t,early);t.selectedPhonePresent();
   check(next.gatt.connects==0&&t.scanRunning&&t.owner==next,"second window ignores old callback and Classic");
   if(mode==3){
    advertisement(t,recovery);
    check(next.gatt.connects==1&&!t.scanRunning,"second LE result wakes one owner");
    Handler.advance(nextBase+17388);
    t.handleConnectionState(next.gatt,0,2,SystemClock.now);
    check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&t.closeRequests==1,"success at 17.388 s retained");
   }else if(mode==4){
    t.apply(AndroidCentralRoute.radioOff(t.state,t.state.epoch));Handler.advance(nextBase+45_000);
    check(next.gatt.connects==0&&!t.scanRunning&&t.state.phase==AndroidCentralRoute.Phase.WAIT_RADIO,"radio reset stops extended search");
   }else{
    Handler.advance(nextBase+30013);
    check(next.gatt.connects==2&&next.device.nativeCalls==1,"second owner does not multiply direct calls");
    t.handleConnectionState(next.gatt,133,0,SystemClock.now);
    Handler.advance(nextBase+31_999);
    check(t.state.phase==AndroidCentralRoute.Phase.WAIT_LATE_133&&t.closeRequests==1,"second 133 retains late success");
    Handler.advance(nextBase+32_000);
    check(t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING&&t.closeRequests==2,"second 133 retires once");
   }
  }
 }
 static void replacement411ScanCounts(){
  Transport t=replacementClient();long base=SystemClock.now;
  t.enrollmentPresenceAt=base-3479;Handler.advance(base+3200);
  ScanAttempt scan=t.activeScan;
  BluetoothDevice d=new BluetoothDevice();long now=SystemClock.elapsedRealtimeNanos();
  t.handleScanResult(scan,new ScanResult(null,now,true,null));
  t.handleScanResult(scan,new ScanResult(d,now,true,null));
  d.address=t.enrollmentRecord.leIdentityAddress;
  t.handleScanResult(scan,new ScanResult(d,scan.startedNanos-1,true,null));
  t.handleScanResult(scan,new ScanResult(d,now,false,null));
  d.bondState=0;t.handleScanResult(scan,new ScanResult(d,now,true,null));
  t.selected.matches=2;advertisement(t,scan);
  check(t.scanRunning&&t.owner.gatt.connects==0,"no rejected signal may wake a client");
  t.selected.matches=1;advertisement(t,scan);advertisement(t,scan);
  String summary=scan.stats.summary(200000000L);
  check(summary.contains("results=7, missing=1, other=1, stale=1, non_connectable=1, bond_rejected=1, selection_rejected=1, qualified=1")
     &&!summary.contains(d.address)&&!summary.contains("AA:"),"aggregate only, no stale or foreign identity: "+summary);
 }
 static void replacement408SecondOwner(){
  Transport t=replacementClient();long base=SystemClock.now;GattOwner first=t.owner;
  Handler.advance(base+30_013);
  t.handleConnectionState(first.gatt,133,0,SystemClock.now);
  Handler.advance(base+32_000);
  check(t.closeRequests==1&&t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING
      &&ProcessGattRegistrationGateV2.owns(first),"wait for exact-owner teardown");
  Handler.advance(base+34_020);
  ProcessGattRegistrationGateV2.release(first);t.owner=null;
  t.apply(AndroidCentralRoute.attemptTeardownComplete(t.state,t.state.expected));
  Handler.advance(base+34_560);
  check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING,"direct recovery after drain");
  GattOwner next=new GattOwner(t.state.expected);
  next.gatt=null;t.owner=next;
  t.acquireProcessGateAndConnect(next,false);
  t.armRouteTimer(t.state.expected,AndroidCentralRoute.CONNECT_TIMEOUT_MS);
  int probes=t.probes;
  Handler.advance(base+37_559);
  check(t.probes==probes&&next.gatt.connects==0,"no early reuse of prior GATT");
  Handler.advance(base+37_560);
  check(t.probes==probes+1&&next.registrationProven&&t.scanRunning,"registration observation at +3 s");
  Handler.advance(base+38_560);
  check(next.gatt.connects==1&&next.device.nativeCalls==1,"sole retained owner prompted once");
  Handler.advance(base+34_560+17_388);
  t.handleConnectionState(first.gatt,0,2,SystemClock.now);
  check(t.owner==next&&t.state.phase!=AndroidCentralRoute.Phase.DISCOVERING,"old callback fenced");
  t.handleConnectionState(next.gatt,0,2,SystemClock.now);
  check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&next.device.nativeCalls==1
      &&next.gatt.connects==1&&t.closeRequests==1,"late successor success remains admissible");
 }
 static void replacementRetains133AndRadioFences(){
  Transport t=replacementClient();long base=SystemClock.now;
  Handler.advance(base+30_012);
  check(t.owner.gatt.connects==2&&t.state.phase==AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION,
    "same two attempts before field slow 133");
  t.handleConnectionState(t.owner.gatt,133,0,SystemClock.now);
  check(t.state.phase==AndroidCentralRoute.Phase.WAIT_LATE_133 && t.closeRequests==0,
    "bounded late success window after the slow first response");
  Handler.advance(base+32_000);
  check(t.closeRequests==1&&t.owner.gatt.connects==2&&t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING
    &&!allocatedReplacement(t),"slow 133 still requires proven drain");
  for(int delay:new int[]{1_000,3_100,4_200}){
   t=replacementClient();base=SystemClock.now;
   Handler.advance(base+delay);t.handleConnectionState(t.owner.gatt,133,0,SystemClock.now);
   Handler.advance(base+delay+1_100);
   check(t.state.connectionError133&&t.state.post133Reassertions==1,"one actual retry after explicit 133");
   Handler.advance(base+delay+9_100);
   check(t.closeRequests==1&&t.owner.gatt.connects==(delay>4_000?2:1)&&!allocatedReplacement(t),
    "explicit 133 budget unchanged before/during/after early scan");
  }
  for(int delay:new int[]{2_999,3_500}){
   t=replacementClient();base=SystemClock.now;
   Handler.advance(base+delay);t.apply(AndroidCentralRoute.radioOff(t.state,t.state.epoch));
   Handler.advance(base+60_000);
   check(t.state.phase==AndroidCentralRoute.Phase.WAIT_RADIO&&t.owner.gatt.connects==0&&!t.scanRunning,
    "radio-off before and after registration fences the early timer");
  }
 }
 static void replacementRejectedWakeCannotSacrificeLateProgress(){
  for(int mode=0;mode<3;mode++){
   Transport t=replacementClient();
   long base=SystemClock.now;
   t.owner.gatt.accepted=false;t.owner.gatt.throwsConnect=mode==1;
   Handler.advance(base+8_999);
   check(t.owner.gatt.connects==1&&t.closeRequests==0&&!t.scanRunning,"early rejection retains initial call");
   if(mode==2)t.handleConnectionState(t.owner.gatt,0,2,SystemClock.now);
   Handler.advance(base+9_000);
   if(mode==2){
    check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&!t.scanRunning&&t.closeRequests==0,
      "progress invalidates a deferred rejection");
   }else{
    check(t.scanRunning&&t.owner.gatt.connects==1,"original cadence resumes after rejection");
    Handler.advance(base+16_830);
    check(t.closeRequests==0&&t.owner.gatt.connects==2,"no early retirement on subsequent failures");
    t.handleConnectionState(t.owner.gatt,0,2,SystemClock.now);
    check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING,"late field response still accepted");
   }
  }
 }
 static Transport twoSlowFailures(long secondAge,long nextStart){
  IphoneLeEnrollmentRecordV2 record=enrolledRecord("12:34:56:78:9A:BC");
  Transport.enrolledRecovery.activate(new BleRouteEpoch(11,31),IphoneAcquisitionModeV2.EXPLICIT_BOOTSTRAP_SCAN);
  for(int i=0;i<2;i++){
   long start=10_000+i*40_000L;
   Transport t=acquiredClient(31+i,start,record);
   Handler.advance(start+(i==0?30_012:secondAge));
   t.handleConnectionState(t.owner.gatt,133,0,SystemClock.now);
   if(i==0||secondAge>=29_000){
    Handler.advance(start+32_000);
    check(t.owner.gatt.connects==2 && t.closeRequests==1,"ordinary failures use existing ladder");
   }else{
    t.handleConnectionState(t.owner.gatt,133,0,SystemClock.now);
    check(t.state.phase==AndroidCentralRoute.Phase.WAIT_REASSERT,"early duplicate does not consume retry");
    Handler.advance(SystemClock.now+9_000);
    check(t.closeRequests==1,"fast failure retires after ordinary retry");
   }
  }
  return acquiredClient(33,nextStart,record);
 }
 static void oneQuietClientAfterTwoSlowFailures(){
  long base=111_000;
  Transport t=twoSlowFailures(30_036,base);
  GattOwner owner=t.owner;
  Handler.advance(base+9_500);
  t.selectedPhonePresencePending=true;t.applySelectedPhonePresenceIfPossible();
  Handler.advance(base+28_100);
  check(t.state.phase==AndroidCentralRoute.Phase.CONNECTING && owner.gatt.connects==0
    && !t.scanRunning && t.closeRequests==0,"probe waits for platform without overlapping calls or scans");
  t.handleConnectionState(new BluetoothGatt(),133,0,SystemClock.now);
  Handler.advance(base+30_008);t.handleConnectionState(owner.gatt,133,0,SystemClock.now);
  Handler.advance(base+31_000);t.handleConnectionState(owner.gatt,133,0,SystemClock.now);
  Handler.advance(base+31_999);
  check(owner.gatt.connects==0&&t.closeRequests==0,"duplicate callback does not spend or extend quiet interval");
  Handler.advance(base+32_000);
  check(t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING&&t.closeRequests==1
    &&owner.gatt.connects==0&&!allocatedReplacement(t)&&ProcessGattRegistrationGateV2.owns(owner),
    "bounded terminal path awaits real teardown");
  check(t.decisions.stream().anyMatch(x->x.contains("single_call_probe")),"probe diagnostic");
  Transport next=acquiredClient(34,base+91_000,t.enrollmentRecord);
  Handler.advance(base+101_000);
  check(next.owner.gatt.connects==1,"subsequent client in the same failure series restores fast policy");
 }
 static void quietClientControls(){
  long base=111_000;
  for(long success:new long[]{909,15_520,26_417,31_000}){
   Transport t=twoSlowFailures(30_008,base);
   if(success==31_000){Handler.advance(base+30_012);t.handleConnectionState(t.owner.gatt,133,0,SystemClock.now);}
   Handler.advance(base+success);
   t.handleConnectionState(t.owner.gatt,0,2,SystemClock.now);
   check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING && t.owner.gatt.connects==0
     && t.closeRequests==0,"success immediately starts discovery including late progress");
   check(Transport.enrolledRecovery.remaining(t.state.epoch,t.enrollmentRecord,SystemClock.now)==0,
     "success clears recovery history");
  }
  Transport t=twoSlowFailures(30_010,base);
  Handler.advance(base+400);t.handleConnectionState(t.owner.gatt,133,0,SystemClock.now);
  Handler.advance(base+1400);
  check(t.owner.gatt.connects==1 && t.state.post133Reassertions==1,"early failure uses active recovery");
  Handler.advance(base+9400);
  check(t.closeRequests==1,"reassert retains normal 8s budget");
  t=twoSlowFailures(30_010,base);Handler.advance(base+31_999);
  check(t.owner.gatt.connects==0,"no speculative call under silence");
  Handler.advance(base+33_000);
  check(t.owner.gatt.connects==1&&t.closeRequests==0,"silence returns to bounded registered retry");
  t=twoSlowFailures(30_010,base);Handler.advance(base+30_100);
  t.handleConnectionState(t.owner.gatt,133,0,SystemClock.now);
  t.apply(AndroidCentralRoute.radioOff(t.state,t.state.epoch));
  Handler.advance(base+60_000);
  check(t.state.phase==AndroidCentralRoute.Phase.WAIT_RADIO&&t.owner.gatt.connects==0,
    "radio-off fences stale probe timer");
  t=twoSlowFailures(500,base);Handler.advance(base+10_000);
  check(t.owner.gatt.connects==1,"short 133 interrupts slow sequence despite duplicate");
  t=twoSlowFailures(30_000,201_000);Handler.advance(211_000);
  check(t.owner.gatt.connects==1,"expired history cannot delay a normal connection");
 }
 static void advertisement(Transport t,ScanAttempt scan){
  BluetoothDevice enrolled=new BluetoothDevice();enrolled.address=t.enrollmentRecord.leIdentityAddress;
  t.handleScanResult(scan,new ScanResult(enrolled,SystemClock.elapsedRealtimeNanos(),true,null));
 }
 // 3.8.9: individual direct starts, first callback ages, and one fresh LE sighting while an
 // owner was already connected to the client API. All previous owners have drained before
 // the next injected start. The simulation makes no assumptions about radio success.
 static final long[] starts={301748,334317,375270,419086,502145,592192,682231,772255,838322,928351};
 static final int[] ages={30015,30008,30007,30020,30007,30005,30006,30007,30008,30012};
 static Transport timeoutSeries(int owners){
  IphoneLeEnrollmentRecordV2 record=enrolledRecord("12:34:56:78:9A:BC");
  Transport.enrolledRecovery.activate(new BleRouteEpoch(11,70),IphoneAcquisitionModeV2.EXPLICIT_BOOTSTRAP_SCAN);
  int repeatedCalls=0;
  for(int i=0;i<owners;i++){
   long base=starts[i];
   Transport t=acquiredClient(70+i,base,record,i==0);
   GattOwner owner=t.owner;
   if(i==6){
    Handler.advance(700974);
    check(t.scanRunning&&owner.gatt.connects==0,"wait for fresh LE before reassertion");
    advertisement(t,t.activeScan);
    check(owner.gatt.connects==1&&!t.scanRunning,"fresh LE advances exactly one call");
   }
   Handler.advance(base+ages[i]);
   t.handleConnectionState(owner.gatt,133,0,SystemClock.now);
   if(i>=4){
    check(owner.gatt.connects==(i==6?1:0)&&t.closeRequests==0,"no speculative reassertions in repeated series");
    check(t.decisions.stream().anyMatch(x->x.startsWith("slow_series:fresh_le_or_absolute_deadline:")),
      "differentiate a series from the one-shot control");
    Handler.advance(base+31_000);t.handleConnectionState(owner.gatt,133,0,SystemClock.now);
    advertisement(t,t.activeScan);
    t.selectedPhonePresencePending=true;t.applySelectedPhonePresenceIfPossible();
    Handler.advance(base+31_999);
    check(owner.gatt.connects==(i==6?1:0)&&t.closeRequests==0,"late success still possible");
   }
   Handler.advance(base+32_000);
   check(owner.evidenceSamples.reasserts==owner.gatt.connects,"evidence fence advances with each public call");
   check(t.closeRequests==1 && t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING &&
    !t.scanRunning && !allocatedReplacement(t) && ProcessGattRegistrationGateV2.owns(owner),
    "one pending drain, no overlapping native client");
   repeatedCalls+=owner.gatt.connects;
  }
  if(owners==starts.length){
   check(repeatedCalls==7,"seven retries including fresh LE, down from eighteen in this trace");
   return null;
  }
  return acquiredClient(70+owners,starts[owners],record);
 }
 static void measuredSeries389(){timeoutSeries(10);}
 static void presenceSeriesControls(){
  long base=starts[4];
  for(int mode=0;mode<5;mode++){
   Transport t=timeoutSeries(4);GattOwner owner=t.owner;
   Handler.advance(base+8_005);
   ScanAttempt scan=t.activeScan;
   check(t.scanRunning && t.state.phase==AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION,"bounded presence recovery");
   t.selectedPhonePresencePending=true;t.applySelectedPhonePresenceIfPossible();
   Handler.advance(base+16_833);
   check(t.scanRunning && owner.gatt.connects==0,"Classic alone does not interrupt the wait");
   if(mode==0){
    t.handleConnectionState(owner.gatt,0,2,SystemClock.now);
   }else if(mode==1){
    Handler.advance(base+30_006);t.handleConnectionState(owner.gatt,133,0,SystemClock.now);
    Handler.advance(base+31_900);t.handleConnectionState(owner.gatt,0,2,SystemClock.now);
   }else if(mode==2){
    Handler.advance(base+26_000);advertisement(t,scan);
    check(!t.scanRunning&&owner.gatt.connects==1,"verified advertisement wakes the registered owner");
    Handler.advance(base+30_007);t.handleConnectionState(owner.gatt,133,0,SystemClock.now);
    Handler.advance(base+33_500);t.handleConnectionState(owner.gatt,0,2,SystemClock.now);
   }else if(mode==3){
    t.owner.connectionAttempt.noteConnectionReceipt();
    advertisement(t,scan);
    check(t.scanRunning&&owner.gatt.connects==0,"queued receipt outranks advertisement");
    t.handleConnectionState(owner.gatt,0,2,SystemClock.now);
   }else{
    advertisement(t,scan);
    Handler.advance(base+16_990);t.handleConnectionState(owner.gatt,0,2,SystemClock.now);
   }
   check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING&&!t.scanRunning&&
      t.owner==owner&&t.closeRequests==0,"late or presence-driven success starts discovery immediately");
   check(Transport.enrolledRecovery.remaining(t.state.epoch,t.enrollmentRecord,SystemClock.now)==0,
     "successful connection clears timeout history");
  }
 }
 static void presenceSeriesFallbacks(){
  long base=starts[4];
  for(int mode=0;mode<6;mode++){
   Transport t=timeoutSeries(4);GattOwner owner=t.owner;
   if(mode==0)t.enrollmentRecordPending=true;
   if(mode==1)t.unavailableRegistration=true;
   Handler.advance(base+8_010);ScanAttempt scan=t.activeScan;
   if(mode<2){
    check(!owner.connectionAttempt.repeatedTimeoutSeries(),"require enrolled and registered client");
   }else if(mode==2){
    t.handleScanFailure(scan,2);
    Handler.advance(base+31_999);
    check(owner.gatt.connects==0,"failed scanner preserves initial request");
    Handler.advance(base+32_000);
    check(owner.gatt.connects==1&&t.closeRequests==0,"complete silence retains bounded fallback");
   }else if(mode==3){
    t.handleConnectionState(owner.gatt,133,0,SystemClock.now);
    check(owner.gatt.connects==1&&t.state.post133Reassertions==1,"fast status still wakes original owner");
   }else if(mode==4){
    t.apply(AndroidCentralRoute.radioOff(t.state,t.state.epoch));
    Handler.advance(base+35_000);
    check(t.state.phase==AndroidCentralRoute.Phase.WAIT_RADIO&&owner.gatt.connects==0,"radio off fences wait");
   }else{
    BluetoothDevice wrong=new BluetoothDevice();
    t.handleScanResult(scan,new ScanResult(wrong,SystemClock.elapsedRealtimeNanos(),true,null));
    t.selected.matches=2;advertisement(t,scan);
    check(t.scanRunning&&owner.gatt.connects==0,"invalid and ambiguous sightings ignored");
    t.selected.matches=1;Handler.advance(base+10_000);advertisement(t,scan);
    advertisement(t,scan);
    check(!t.scanRunning&&owner.gatt.connects==1,"only the current scan can prompt the owner");
   }
  }
 }
 public static void main(String[] args)throws Exception{AncsAttemptReplay.class.getDeclaredMethod(args[0]).invoke(null);}
}'''.replace("METHODS", methods)
        clock = cls.path / "android/os/SystemClock.java"
        clock.parent.mkdir(parents=True)
        clock.write_text("package android.os; public class SystemClock {public static long now;public static long elapsedRealtime(){return now;}public static long elapsedRealtimeNanos(){return now*1_000_000L;}}")
        handler = clock.parent / "Handler.java"
        handler.write_text(HANDLER)
        looper = clock.parent / "Looper.java"
        looper.write_text("package android.os; public class Looper {}")
        file = cls.path / "AncsAttemptReplay.java"
        file.write_text(harness)
        result = subprocess.run(["java", "com.sun.tools.javac.Main", "-d", str(cls.path),
            "-sourcepath", str(ROOT / "app/src/main/java"), str(clock), str(handler), str(looper), str(file)], capture_output=True, text=True)
        if result.returncode:
            raise AssertionError(result.stderr)

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, name):
        result = subprocess.run(["java", "-cp", str(self.path),
            "dezz.status.widget.phone.transport.v2.android.AncsAttemptReplay", name], capture_output=True, text=True)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_queued_success_at_133_deadline(self):
        self.replay("queuedSuccessAt133Deadline")

    def test_lost_first_dispatch_still_allows_bounded_recovery(self):
        self.replay("lostFirstDispatchCannotStrandOwner")

    def test_replacement_410_classic_keeps_early_le_and_late_progress(self):
        self.replay("replacement410Silent")

    def test_replacement_407_actual_late_callback(self):
        self.replay("replacement407LateCallback")

    def test_publication_disconnect_22(self):
        self.replay("publicationDisconnect22")

    def test_fresh_presence_positive_registration_and_fallback(self):
        self.replay("freshPresenceBothRegistrationPaths")

    def test_confirmed_replacement_388_timings_and_early_presence(self):
        self.replay("replacement388Timings")

    def test_replacement_394_presence_during_enrollment_is_bounded_by_registration(self):
        self.replay("enrollmentEdgeDuringReplacement")

    def test_no_early_reassert_after_receipt_or_without_registration_proof(self):
        self.replay("replacementProofAndQueuedReceipts")

    def test_early_replacement_preserves_133_retry_and_radio_fences(self):
        self.replay("replacementRetains133AndRadioFences")

    def test_queued_first_callback_after_reassert(self):
        self.replay("queuedFirstCallbackAfterReassert")

    def test_409_classic_hint_then_slow_133_tries_only_exact_active_bond(self):
        self.replay("replacement409FirstRetryPresence")

    def test_replacement_411_two_timed_out_clients_and_late_success(self):
        self.replay("replacement411TwoOwners")

    def test_replacement_411_scan_summary_has_no_peer_data(self):
        self.replay("replacement411ScanCounts")

    def test_post_update_408_next_owner_observed_early_after_proven_slow_133(self):
        self.replay("replacement408SecondOwner")

    def test_slow_133_after_two_calls_is_bounded_and_revocable(self):
        self.replay("slow133AfterTwoCallsIsBoundedAndRevocable")

    def test_rejected_early_replacement_wake_preserves_initial_call(self):
        self.replay("replacementRejectedWakeCannotSacrificeLateProgress")

    def test_queued_and_expired_attempts(self):
        self.replay("queuedAndSilentExpiredAttemptsAreDistinct")

    def test_repeated_133_presence_wait_survives_epoch_and_falls_back(self):
        self.replay("repeated133PresenceAcrossAdapterEpochs")

    def test_replacement_scan_has_eight_second_fallback_and_accepts_early_advertisement(self):
        self.replay("replacementClampsOnlyTheScanAndKeepsEarlyAdvertisement")

    def test_persistent_133_requires_fresh_connectable_exact_bond(self):
        self.replay("persistent133OnlyAcceptsFreshConnectableExactBond")

    def test_persistent_133_scanner_failure_retains_bounded_fallback(self):
        self.replay("persistent133KeepsOneBoundedFallbackWhenScannerFails")

    def test_single_call_probe_after_two_slow_133s(self):
        self.replay("oneQuietClientAfterTwoSlowFailures")

    def test_389_repeated_timeouts_wait_for_enrolled_presence(self):
        self.replay("measuredSeries389")

    def test_repeated_timeout_scan_keeps_late_and_presence_driven_success(self):
        self.replay("presenceSeriesControls")

    def test_repeated_timeout_scan_fallback_and_radio_fences(self):
        self.replay("presenceSeriesFallbacks")

    def test_single_call_probe_preserves_fast_retry_and_boundaries(self):
        self.replay("quietClientControls")

    def test_pending_hint_and_actual_retry_clock(self):
        self.replay("pendingHintSchedulesOnlyOneRealRetry")

    def test_duplicate_133_old_receipt_and_single_retry_retirement(self):
        self.replay("duplicate133AndOldReceiptDoNotSpendFreshRetry")

    def test_success_stale_wrapper_and_radio_reset(self):
        self.replay("successStaleOwnerAndRadioResetAreFenced")

    def test_late_133_does_not_renew_two_completed_retry_windows(self):
        self.replay("first133InSystemWaitRetiresSpentRetriesWithoutRenewal")

    def test_late_133_during_second_retry_preserves_actual_deadline(self):
        self.replay("late133DuringSecondRetryPreservesItsActualDeadline")

    def test_late_133_during_second_retry_still_accepts_success(self):
        self.replay("late133DuringSecondRetryStillAcceptsSuccess")

    def test_scheduled_retry_is_not_credited_as_already_issued(self):
        self.replay("scheduledRetryIsNotCreditedAsAlreadyIssued")

    def test_unknown_registration_sentinel_does_not_invent_actual_retries(self):
        self.replay("unknownRegistrationSentinelDoesNotInventActualRetries")

    def test_late_133_retry_ignores_stale_receipt_and_accepts_success(self):
        self.replay("late133RetryIgnoresOldReceiptThenAcceptsSuccess")

    def test_late_133_rejected_and_throwing_retry_preserve_single_owner(self):
        self.replay("late133RejectedOrThrowingRetryStillCannotReplaceOwner")

    def test_rejected_registered_retry_keeps_three_attempt_budget(self):
        self.replay("rejectedRegisteredRetryKeepsThreeAttemptBudget")

    def test_rejected_unproven_retry_cannot_shorten_owner_protection(self):
        self.replay("rejectedUnprovenRetryCannotShortenOwnerProtection")

    def test_queued_rejection_rechecks_owner_token_and_progress(self):
        self.replay("queuedRejectedRetryRechecksOwnerTokenAndProgress")

    def test_diagnostic_exception_cannot_change_actual_connect_outcome(self):
        self.replay("diagnosticExceptionCannotChangeActualConnectOutcome")

    def test_reassert_call_rejection_and_exception(self):
        self.replay("reassertFailureKeepsOwnerAndRecordsOutcome")

    def test_actual_deadline_and_bounded_undispatched_acquisition(self):
        self.replay("timerUsesActualStartAndCannotRenewQueuedAcquisition")

    def test_cancelled_waiter_rejects_already_posted_acquire(self):
        self.replay("cancelledGateWaitRejectsAlreadyPostedAcquire")

    def test_actual_call_boundaries_in_phone_channel_without_lifecycle_sink(self):
        self.replay("actualCallBoundariesSurviveMissingLifecycleSink")

    def test_early_registered_scan_same_timer_retry_and_optional_failure(self):
        self.replay("earlyRegisteredScanUsesExistingRetryTimerAndStopsOnProgress")

    def test_early_registered_scan_success_shutdown_and_stale_fences(self):
        self.replay("earlyRegisteredScanStopsOnDirectSuccessAndRadioOff")


if __name__ == "__main__":
    unittest.main()
