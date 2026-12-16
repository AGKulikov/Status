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
            "private void scheduleCarRemoteDrain(",
            "private void drainCarRemoteWrites()",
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
  long busyUntil;boolean throwsWrite;int acceptedValue;
  List<Long> calls=new ArrayList<>();
  boolean writeCharacteristic(BluetoothGattCharacteristic c){
   calls.add(SystemClock.now);
   if(throwsWrite)throw new IllegalStateException();
   if(SystemClock.now<busyUntil)return false;
   acceptedValue=IphoneCarRemoteProtocolV1.decode(c.frame).value;
   return true;
  }
 }
 static class GattOwner {BleRouteToken ownerToken;boolean connected=true;Gatt gatt=new Gatt();
  GattOwner(BleRouteToken t){ownerToken=t;}}
 static class State {boolean ready=true;boolean isReady(){return ready;}}
 static class Transport {
  Handler main=new Handler();State state=new State();GattOwner owner;
  boolean closed,ingressFrozen;
  long carRemoteRetryNotBeforeMillis,carRemoteNoResponseWrites;
  int carRemoteWriteTimeouts,subscriptionWrites;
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
 static void persistentBusy(){
  for(int mode=0;mode<2;mode++){
   Transport t=ready(10000);Gatt g=t.owner.gatt;g.throwsWrite=mode==1;
   t.drainCarRemoteWrites();Handler.advance(1200);
   check(g.calls.equals(List.of(0L,80L,240L,560L,1200L)),"same bounded attempt count");
   check(t.pendingGatt==null&&t.carRemoteRetryNotBeforeMillis==3200&&t.carRemoteWrites.isEmpty(),"quarantine");
   t.carRemoteWrites.offer(snapshot(2));t.drainCarRemoteWrites();Handler.advance(3199);
   check(g.calls.size()==5&&t.state.ready,"ANCS preserved, C5 paused");
   Handler.advance(3200);
   check(g.calls.size()==6&&t.carRemoteRetryNotBeforeMillis==7200,"second backoff unchanged");
  }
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

    def test_deferred_control_point_keeps_priority(self):
        self.replay("deferredRequest")

    def test_role_control_retry_keeps_priority(self):
        self.replay("controlRetry")

    def test_close_freeze_not_ready_and_replaced_owner_reject_late_retry(self):
        self.replay("closeFreezeOwner")
