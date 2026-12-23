"""Execute unchanged production C5 subscription/timer methods at a fake GATT boundary."""
from pathlib import Path
import subprocess
import tempfile
import unittest
from test_map_visibility_recovery import method, ROOT
from test_311_recovery import CLOCK, HANDLER


class AncsC5PriorityReplay(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory(prefix="natro-c5-priority-")
        cls.path = Path(cls.temp.name)
        source = (ROOT / "app/src/main/java/dezz/status/widget/phone/transport/v2/android/AndroidCentralTransportV2.java").read_text()
        bodies = "\n".join(method(source, name) for name in [
            "private void subscribeCarRemoteIfPresent(",
            "private void scheduleCarRemoteSubscribe(",
            "private void clearCarRemoteChannel()",
            "private void carRemoteWritePulse(",
            "private void scheduleCarRemoteDrain(",
            "private void drainCarRemoteWrites()",
            "private void preemptCarRemoteWriteForAncs()",
        ])
        bodies += "\n" + "\n".join(line for line in source.splitlines()
                                  if "private static final" in line and " CAR_REMOTE_" in line)
        harness = r'''import android.os.*;import java.util.*;
import dezz.status.widget.phone.transport.v2.*;
public class C5PriorityReplay {
 enum RawOperation {WRITE_CAR_REMOTE,SUBSCRIBE_CAR_REMOTE}
 static class PendingGattOperation {RawOperation type;
  PendingGattOperation(){}
  PendingGattOperation(byte[] frame,BluetoothGattCharacteristic c){type=RawOperation.WRITE_CAR_REMOTE;}
 }
 static class BluetoothGattCharacteristic {
  static final int WRITE_TYPE_NO_RESPONSE=1;
  byte[] frame; void setValue(byte[] bytes){frame=bytes;}
  void setWriteType(int type){check(type==WRITE_TYPE_NO_RESPONSE,"wrong ATT mode");}
 }
 static class Gatt {
  long busyUntil,callMs;boolean throwsWrite;int acceptedValue;
  List<Long> calls=new ArrayList<>();
  List<Long> sequences=new ArrayList<>();
  boolean writeCharacteristic(BluetoothGattCharacteristic c){
   calls.add(SystemClock.now);SystemClock.now+=callMs;
   if(throwsWrite)throw new IllegalStateException();
   if(SystemClock.now<busyUntil)return false;
   acceptedValue=IphoneCarRemoteProtocolV1.decode(c.frame).value;
   sequences.add(IphoneCarRemoteProtocolV1.decode(c.frame).sequence);
   return true;
  }
 }
 static class ProcessGattRegistrationGateV2 {static boolean owns(GattOwner o){return o.lease;}}
 static class GattOwner {BleRouteToken ownerToken;boolean connected=true,lease=true,registrationProven=true,closing;Gatt gatt=new Gatt();
  GattOwner(BleRouteToken t){ownerToken=t;}}
 static class State {boolean ready=true;boolean isReady(){return ready;}}
 static class Transport {
  Handler main=new Handler();State state=new State();GattOwner owner;
  boolean closed,ingressFrozen;
  long carRemoteRetryNotBeforeMillis,carRemoteNoResponseWrites;
  int carRemoteWriteTimeouts,subscriptionWrites;
  long carRemoteSubmittedAt=-1L,carRemoteRejectedStateAt=-1L,carRemoteLastPulseAt=-1L;boolean carRemotePulseUsed;
  PendingGattOperation pendingGatt;
  AncsRequestTokenV2 deferredAncsRequest;
  Map<AncsRequestTokenV2,Runnable> requestTimers=new HashMap<>();
  Map<Object,Runnable> controlRetryTimers=new HashMap<>();
  BluetoothGattCharacteristic carRemoteCharacteristic;
  BleRouteToken carRemoteSubscriptionToken;
  CarRemoteFrameQueueV1 carRemoteWrites=new CarRemoteFrameQueueV1();
  Runnable carRemoteSubscribeTimer,carRemoteDrainTimer,carRemoteWriteSettleTimer;
  BluetoothGattCharacteristic characteristic(UUID s,UUID c){return new BluetoothGattCharacteristic();}
  boolean indicatable(BluetoothGattCharacteristic c){return true;}
  boolean notifiable(BluetoothGattCharacteristic c){return true;}
  boolean writableWithoutResponse(BluetoothGattCharacteristic c){return true;}
  List<String> trace=new ArrayList<>();
  void reportPlatformDiagnostic(BleRouteToken t,String d){trace.add(d);}
  void drainDeferredAncsAfterGatt(){}
  void subscribe(BleRouteToken token,RawOperation op,UUID s,UUID c,boolean indication){
   if(pendingGatt!=null)throw new AssertionError("ATT overlap");
   subscriptionWrites++;pendingGatt=new PendingGattOperation();pendingGatt.type=op;
  }
  METHODS
 }
 static final BleRouteEpoch EPOCH=new BleRouteEpoch(368,1);
 static final BleRouteToken TOKEN=new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL,EPOCH,2,1);
 static final AncsRequestTokenV2 REQUEST=new AncsRequestTokenV2(new AncsSessionTokenV2(EPOCH,2,1),1,AncsRequestTokenV2.Kind.NOTIFICATION_ATTRIBUTES);
 static Transport fresh(){Handler.reset();Transport t=new Transport();t.owner=new GattOwner(TOKEN);return t;}
 static void check(boolean b,String m){if(!b)throw new AssertionError(m+" at "+SystemClock.now);}
 static void delayedDs(){
  Transport t=fresh();GattOwner owner=t.owner;t.requestTimers.put(REQUEST,()->{});
  t.subscribeCarRemoteIfPresent(TOKEN);Runnable first=t.carRemoteSubscribeTimer;
  t.subscribeCarRemoteIfPresent(TOKEN);check(t.carRemoteSubscribeTimer==first,"must coalesce");
  Handler.advance(8366);check(t.subscriptionWrites==0&&t.pendingGatt==null,"C5 started during DS wait");
  check(t.requestTimers.containsKey(REQUEST)&&t.owner==owner,"lost request or owner");
  t.requestTimers.remove(REQUEST);Handler.advance(8516);
  check(t.subscriptionWrites==1&&t.owner==owner&&t.carRemoteSubscribeTimer==null,"no C5 progress");
 }
 static void deferredRequest(){
  Transport t=fresh();t.deferredAncsRequest=REQUEST;t.subscribeCarRemoteIfPresent(TOKEN);
  Handler.advance(450);check(t.subscriptionWrites==0,"deferred ANCS overtaken");
  t.deferredAncsRequest=null;Handler.advance(600);check(t.subscriptionWrites==1,"deferred release blocked C5");
 }
 static void controlRetry(){
  Transport t=fresh();Object token=new Object();t.controlRetryTimers.put(token,()->{});
  t.subscribeCarRemoteIfPresent(TOKEN);Handler.advance(450);check(t.subscriptionWrites==0,"control retry overtaken");
  t.controlRetryTimers.clear();Handler.advance(600);check(t.subscriptionWrites==1,"control release blocked C5");
 }
 static void closeFreezeOwner(){
  for(int mode=0;mode<4;mode++){
   Transport t=fresh();t.requestTimers.put(REQUEST,()->{});t.subscribeCarRemoteIfPresent(TOKEN);
   Runnable late=t.carRemoteSubscribeTimer;t.clearCarRemoteChannel();t.requestTimers.clear();
   if(mode==0)t.closed=true;if(mode==1)t.ingressFrozen=true;if(mode==2)t.state.ready=false;
   if(mode==3)t.owner=new GattOwner(new BleRouteToken(TOKEN.mode,EPOCH,3,1));
   late.run();Handler.advance(1000);check(t.subscriptionWrites==0&&t.carRemoteSubscribeTimer==null,"late retry resurrected C5");
  }
 }
 static byte[] snapshot(int value){
  return IphoneCarRemoteProtocolV1.encode(new IphoneCarRemoteProtocolV1.Frame(
    IphoneCarRemoteProtocolV1.Type.STATE,11,0,IphoneCarRemoteProtocolV1.FLAG_AVAILABLE,0,value,value,0));
 }
 static Transport ready(long busyUntil){
  Transport t=fresh();t.carRemoteCharacteristic=new BluetoothGattCharacteristic();
  t.carRemoteSubscriptionToken=TOKEN;t.owner.gatt.busyUntil=busyUntil;
  t.carRemoteWrites.offer(snapshot(1));
  return t;
 }
 static void shortBusy(){
  Transport t=ready(520);Gatt g=t.owner.gatt;
  t.drainCarRemoteWrites();
  Handler.advance(401);
  check(g.calls.equals(List.of(0L,80L,240L))&&t.pendingGatt==null,"ATT not held or polled in a tight loop");
  t.carRemoteWrites.offer(snapshot(2));
  Handler.advance(560);
  check(g.calls.size()==4&&g.acceptedValue==2&&t.pendingGatt!=null,"fresh state wins");
  Handler.advance(5000);
  check(g.calls.size()==4&&t.pendingGatt==null&&t.carRemoteWriteTimeouts==0,"no duplicate after acceptance");
  check(t.trace.stream().anyMatch(d->d.contains("accepted_after_rejects count=3")),"reports local acceptance");
 }
 static Transport stateAfterSubmittedWrite(int duration) {
  Transport t=ready(0);
  t.drainCarRemoteWrites();
  Handler.advance(100);
  t.owner.gatt.busyUntil=100+duration;
  t.carRemoteWrites.offer(snapshot(2));
  t.drainCarRemoteWrites();
  return t;
 }
 static void delayedWritePulse409(){
  for(int delay:new int[]{263,3236,231,2799,1300}){
   Transport t=stateAfterSubmittedWrite(delay);Gatt g=t.owner.gatt;
   Handler.advance(100+delay);
   check(t.carRemoteWrites.singleStatePending()&&t.pendingGatt==null,"unsent STATE expected");
   Runnable stale=t.carRemoteDrainTimer;
   t.carRemoteWrites.offer(snapshot(3));
   t.carRemoteWritePulse(SystemClock.now,null);
   Runnable retry=t.carRemoteDrainTimer;
   stale.run();
   check(t.carRemoteDrainTimer==retry&&g.sequences.equals(List.of(1L)),"stale timer fenced");
   Handler.advance(SystemClock.now);
   check(g.sequences.equals(List.of(1L,3L))&&g.calls.size()<=7,"one advanced write of newest state");
   check(g.calls.get(g.calls.size()-1)==100L+delay,"retry as soon as local slot became available");
   t.carRemoteWritePulse(SystemClock.now,null);
   Handler.advance(10000);
   check(g.sequences.size()==2&&t.carRemoteWriteTimeouts==0,"callback cannot replay success");
  }
 }
 static void staleOrBusyPulse409(){
  for(int mode=0;mode<11;mode++){
   Transport t=stateAfterSubmittedWrite(3000);Gatt g=t.owner.gatt;
   Handler.advance(1500);
   if(mode==0)t.deferredAncsRequest=REQUEST;
   if(mode==1)t.owner.closing=true;
   if(mode==2)t.ingressFrozen=true;
   if(mode==3)t.owner.lease=false;
   if(mode==4)t.clearCarRemoteChannel();
   if(mode==5)t.owner=new GattOwner(new BleRouteToken(TOKEN.mode,EPOCH,5,1));
   if(mode==6)t.carRemoteWrites.offer(bootstrapFrame(0));
   if(mode==7)t.requestTimers.put(REQUEST,()->{});
   if(mode==8)t.pendingGatt=new PendingGattOperation();
   t.carRemoteWritePulse(mode==9?1300:SystemClock.now,mode==10?new PendingGattOperation():null);
   Handler.advance(1501);
   check(g.calls.size()==6&&!t.carRemotePulseUsed,"stale/busy pulse must not trigger a write "+mode);
  }
  Transport t=stateAfterSubmittedWrite(10000);Gatt g=t.owner.gatt;
  Handler.advance(1510);t.carRemoteWritePulse(SystemClock.now,null);
  Handler.advance(1511);t.carRemoteWritePulse(SystemClock.now,null);
  Handler.advance(10000);
  check(g.calls.size()==7&&g.sequences.equals(List.of(1L)),"failed pulse cannot reset budget");
  t=stateAfterSubmittedWrite(3236);g=t.owner.gatt;Handler.advance(3600);
  check(g.calls.size()==7&&g.sequences.equals(List.of(1L,2L)),"no callback still has bounded fallback");
 }
 static void persistentBusy(){
  for(int mode=0;mode<2;mode++){
   Transport t=ready(10000);Gatt g=t.owner.gatt;g.throwsWrite=mode==1;
   t.drainCarRemoteWrites();Handler.advance(1200);
   check(g.calls.equals(List.of(0L,80L,240L,560L,1200L)),"same bounded attempt count");
   check(t.pendingGatt==null&&t.carRemoteRetryNotBeforeMillis==3200,"quarantine");
   check(t.carRemoteWrites.size()==(mode==0?1:0),"only a proven unqueued state gets one cooldown");
   t.carRemoteWrites.offer(snapshot(2));t.drainCarRemoteWrites();Handler.advance(3199);
   check(g.calls.size()==5&&t.state.ready,"ANCS preserved, C5 paused");
   Handler.advance(3200);
   check(g.calls.size()==6&&t.carRemoteRetryNotBeforeMillis==7200,"second backoff unchanged");
  }
 }
 static byte[] bootstrapFrame(int n){
  boolean end=n==58;
  return IphoneCarRemoteProtocolV1.encode(new IphoneCarRemoteProtocolV1.Frame(
    end?IphoneCarRemoteProtocolV1.Type.SYNC_COMPLETE:IphoneCarRemoteProtocolV1.Type.CATALOG,
    end?0:n+1,end?0:1,n<57?IphoneCarRemoteProtocolV1.FLAG_MORE:0,0,n+1,0,0));
 }
 static Transport bootstrap(long busyUntil){
  Transport t=ready(busyUntil);
  t.carRemoteWrites.clear();
  for(int i=0;i<59;i++)t.carRemoteWrites.offer(bootstrapFrame(i));
  for(int i=0;i<31;i++)t.carRemoteWrites.offer(IphoneCarRemoteProtocolV1.encode(
    new IphoneCarRemoteProtocolV1.Frame(IphoneCarRemoteProtocolV1.Type.STATE,11+i,0,
      IphoneCarRemoteProtocolV1.FLAG_AVAILABLE,0,60+i,1,0)));
  t.drainCarRemoteWrites();Handler.advance(1200);return t;
 }
 static void latestStateAfterCooldown(){
  for(int mode=0;mode<12;mode++){
   Transport t=ready(mode==3?10000:3000);Gatt g=t.owner.gatt;
   t.drainCarRemoteWrites();Handler.advance(1200);
   check(g.calls.size()==5&&t.carRemoteWrites.size()==1&&t.pendingGatt==null,"rejected isolated state");
   if(mode==1)t.carRemoteWrites.offer(snapshot(2));
   if(mode==2)t.ingressFrozen=true;
   if(mode==4)t.owner=new GattOwner(new BleRouteToken(TOKEN.mode,EPOCH,4,1));
   if(mode==5)t.clearCarRemoteChannel();
   if(mode==6)t.deferredAncsRequest=REQUEST;
   if(mode==7)t.carRemoteWrites.offer(bootstrapFrame(0));
   if(mode==8)t.state.ready=false;
   if(mode==9)t.owner.registrationProven=false;
   if(mode==10)t.owner.closing=true;
   if(mode==11)t.owner.lease=false;
   Handler.advance(3199);check(g.calls.size()==5,"quarantine not shortened");
   Handler.advance(6500);
   t.deferredAncsRequest=null;Handler.advance(15000);
   if(mode==0||mode==1){
    check(g.sequences.equals(List.of(mode==0?1L:2L))&&g.calls.size()==6,"latest value sent once");
    check(t.trace.stream().anyMatch(v->v.contains("peer_ack=unobserved")),"no invented delivery");
   }else if(mode==3){
    check(g.calls.size()==6&&g.sequences.isEmpty()&&t.carRemoteRetryNotBeforeMillis==7200,"bounded failure");
   }else if(mode==7){
    check(g.calls.size()==6&&g.acceptedValue==0,"new catalog cancels stale snapshot");
   }else check(g.calls.size()==5&&g.sequences.isEmpty(),"stale state restored");
   check(t.carRemoteWrites.isEmpty()&&t.pendingGatt==null,"terminal state or cancellation");
  }
 }
 static void stateExpiryDoesNotClearOtherFrames(){
  Transport t=ready(3000);Gatt g=t.owner.gatt;
  t.drainCarRemoteWrites();Handler.advance(1200);
  t.deferredAncsRequest=REQUEST;
  Handler.advance(4000);
  byte[] result=IphoneCarRemoteProtocolV1.encode(new IphoneCarRemoteProtocolV1.Frame(
    IphoneCarRemoteProtocolV1.Type.RESULT,7,0,0,1,2,1,0));
  t.carRemoteWrites.offer(result);
  Handler.advance(5400);t.deferredAncsRequest=null;Handler.advance(9000);
  check(g.sequences.equals(List.of(2L)),"expiry only discards the old state");
  check(!t.carRemoteWrites.pauseRejectedState(result,10000),"no command result replay");
  byte[] command=IphoneCarRemoteProtocolV1.encode(new IphoneCarRemoteProtocolV1.Frame(
    IphoneCarRemoteProtocolV1.Type.COMMAND,1,1,0,1,3,1,10));
  check(!t.carRemoteWrites.pauseRejectedState(command,10000),"no command replay");
 }
 static void separateCallAndSettleTime(){
  Transport t=ready(0);t.owner.gatt.callMs=4053;
  t.drainCarRemoteWrites();Handler.advance(4113);
  check(t.trace.stream().anyMatch(v->v.contains("call_ms=4053, settle_late_ms=0")),"slow Android call");
  t=ready(0);t.drainCarRemoteWrites();
  Runnable settle=t.carRemoteWriteSettleTimer;t.main.removeCallbacks(settle);
  Handler.advance(4053);settle.run();
  check(t.trace.stream().anyMatch(v->v.contains("call_ms=0, settle_late_ms=3993")),"late pacing timer");
  check(t.owner.gatt.calls.size()==1&&t.pendingGatt==null,"no replay after acceptance");
 }
 static void catalog410(){
  for(int mode=0;mode<7;mode++){
   Transport t=ready(0);Gatt g=t.owner.gatt;t.carRemoteWrites.clear();
   for(int n=0;n<3;n++) t.carRemoteWrites.offer(bootstrapFrame(n));
   t.drainCarRemoteWrites();Handler.advance(50);
   if(mode!=1)t.carRemoteWritePulse(SystemClock.now,t.pendingGatt);
   Handler.advance(100);
   check(g.calls.equals(List.of(0L,100L)),"normal catalog pacing");
   if(mode==0||mode==3)g.busyUntil=225;
   Handler.advance(160);
   if(mode==2)t.carRemoteWritePulse(SystemClock.now,null);
   Handler.advance(200);
   if(mode==1||mode==2){
    check(g.calls.equals(List.of(0L,100L,200L)),"no penalty on callbackless or timely stacks");
    continue;
   }
   check(g.calls.size()==2&&t.pendingGatt==null&&t.carRemoteWrites.size()==1,"gap keeps head and leaves ATT free");
   if(mode==3)t.deferredAncsRequest=REQUEST;
   if(mode==4)t.clearCarRemoteChannel();
   if(mode==5)t.ingressFrozen=true;
   Handler.advance(225);if(mode!=6)t.carRemoteWritePulse(SystemClock.now,null);
   Handler.advance(239);
   check(g.calls.size()==2,"WRITE callback does not advance catalog");
   Handler.advance(240);
   if(mode==3){
    check(g.calls.size()==2,"ANCS must win");t.deferredAncsRequest=null;Handler.advance(490);
   }
   if(mode==4||mode==5){
    check(g.calls.size()==2&&t.carRemoteWrites.isEmpty(),"no stale retry after teardown");continue;
   }
   check(g.sequences.equals(List.of(1L,2L,3L))&&g.calls.size()==3,"silent WRITE preserves order, no extra call");
  }
 }
 static void catalog405(){
  Transport t=bootstrap(3000);Gatt g=t.owner.gatt;
  check(t.carRemoteWrites.size()==90&&t.pendingGatt==null,"lost rejected catalog head or its 89 followers");
  check(g.calls.size()==5&&t.carRemoteRetryNotBeforeMillis==3200,"must wait full quarantine");
  t.carRemoteWrites.offer(snapshot(91));t.deferredAncsRequest=REQUEST;
  Handler.advance(3550);
  check(g.calls.size()==5&&t.pendingGatt==null,"ANCS must win after quarantine");
  t.deferredAncsRequest=null;
  Handler.advance(16000);
  check(g.sequences.size()==90&&t.carRemoteWrites.isEmpty(),"missing catalog or state");
  for(int i=0;i<59;i++) check(g.sequences.get(i)==i+1,"incomplete or duplicate catalog");
  check(!g.sequences.contains(60L)&&g.sequences.get(89)==91L,"stale state not coalesced");
 }
 static void catalogStop(){
  for(int mode=0;mode<5;mode++){
   Transport t=bootstrap(10000);Gatt g=t.owner.gatt;
   if(mode==0)t.clearCarRemoteChannel();
   if(mode==1)t.owner=new GattOwner(new BleRouteToken(TOKEN.mode,EPOCH,4,1));
   if(mode==2)t.ingressFrozen=true;
   if(mode==3)t.deferredAncsRequest=REQUEST;
   Handler.advance(11000);
   t.deferredAncsRequest=null;Handler.advance(18000);
   check(g.calls.size()==(mode==4?6:5)&&g.sequences.isEmpty(),"stale or unbounded catalog retry");
   check(t.carRemoteWrites.isEmpty()&&t.owner.gatt.sequences.isEmpty(),"retained after expiry or owner change");
  }
 }
 static void boundaryOnly(){
  Transport t=ready(3000);t.carRemoteWrites.clear();t.carRemoteWrites.offer(bootstrapFrame(58));
  t.drainCarRemoteWrites();Handler.advance(6000);
  check(t.owner.gatt.sequences.equals(List.of(59L)),"missing or duplicated SYNC_COMPLETE");
 }
 static void preemptAfterRecovery(){
  Transport t=bootstrap(3000);Gatt g=t.owner.gatt;
  Handler.advance(3200);check(t.pendingGatt!=null,"C5 never recovered");
  t.preemptCarRemoteWriteForAncs();
  g.busyUntil=3310;Handler.advance(3260);
  check(t.carRemoteWriteTimeouts==1&&t.carRemoteWrites.size()==89,"new failure inherits old burst");
  Handler.advance(16000);
  check(g.sequences.size()==90,"catalog incomplete after priority ANCS");
 }
 static void ancsPreemptsRetry(){
  Transport t=ready(50);Gatt g=t.owner.gatt;t.drainCarRemoteWrites();
  t.deferredAncsRequest=REQUEST;Handler.advance(1500);
  check(g.calls.size()==1&&t.pendingGatt==null,"ANCS preempts the retry");
  t.deferredAncsRequest=null;t.clearCarRemoteChannel();Handler.advance(3000);
  check(g.calls.size()==1,"teardown cancels outstanding retry");
 }
 public static void main(String[] args)throws Exception{C5PriorityReplay.class.getDeclaredMethod(args[0]).invoke(null);}
}'''.replace("METHODS", bodies)
        for name, contents in {
            "android/os/SystemClock.java": CLOCK,
            "android/os/Handler.java": HANDLER,
            "android/os/Looper.java": "package android.os; public class Looper {}",
            "C5PriorityReplay.java": harness,
        }.items():
            path = cls.path / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(contents)
        result = subprocess.run(["java", "com.sun.tools.javac.Main", "-d", str(cls.path),
            "-sourcepath", str(ROOT / "app/src/main/java"),
            *[str(p) for p in cls.path.rglob("*.java")]], capture_output=True, text=True)
        if result.returncode:
            raise AssertionError(result.stderr)

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, name):
        result = subprocess.run(["java", "-cp", str(self.path), "C5PriorityReplay", name],
                                capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)

    def test_delayed_data_source_keeps_priority_then_allows_c5(self):
        self.replay("delayedDs")

    def test_field394_short_busy_recovers_latest_state_without_quarantine(self):
        self.replay("shortBusy")

    def test_field394_persistent_busy_still_caps_writes_and_preserves_ancs(self):
        self.replay("persistentBusy")

    def test_field394_pending_ancs_and_owner_teardown_preempt_c5_retry(self):
        self.replay("ancsPreemptsRetry")

    def test_409_delayed_write_pulse_advances_only_one_fresh_state(self):
        self.replay("delayedWritePulse409")

    def test_409_late_busy_or_absent_pulse_keeps_budget_and_priority(self):
        self.replay("staleOrBusyPulse409")

    def test_deferred_control_point_keeps_priority(self):
        self.replay("deferredRequest")

    def test_role_control_retry_keeps_priority(self):
        self.replay("controlRetry")

    def test_close_freeze_not_ready_and_replaced_owner_reject_late_retry(self):
        self.replay("closeFreezeOwner")

    def test_standalone_state_has_one_cooldown_and_latest_wins(self):
        self.replay("latestStateAfterCooldown")

    def test_state_expiry_keeps_results_and_never_retries_commands(self):
        self.replay("stateExpiryDoesNotClearOtherFrames")

    def test_owner_slot_age_separates_slow_platform_and_slow_timer(self):
        self.replay("separateCallAndSettleTime")

    def test_field410_catalog_waits_for_busy_slot_without_blocking_ancs(self):
        self.replay("catalog410")

    def test_field405_preserves_89_followers_and_priority(self):
        self.replay("catalog405")

    def test_field405_bounded_catalog_recovery_or_teardown(self):
        self.replay("catalogStop")

    def test_field405_protects_sync_boundary(self):
        self.replay("boundaryOnly")

    def test_priority_after_recovery_cannot_inherit_rejections(self):
        self.replay("preemptAfterRecovery")
