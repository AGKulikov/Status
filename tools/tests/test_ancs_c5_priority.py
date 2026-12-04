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
        ])
        harness = r'''import android.os.*;import java.util.*;
import dezz.status.widget.phone.transport.v2.*;
public class C5PriorityReplay {
 enum RawOperation {WRITE_CAR_REMOTE,SUBSCRIBE_CAR_REMOTE}
 static class PendingGattOperation {RawOperation type;}
 static class BluetoothGattCharacteristic {}
 static class GattOwner {BleRouteToken ownerToken;GattOwner(BleRouteToken t){ownerToken=t;}}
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
  void reportPlatformDiagnostic(BleRouteToken t,String d){}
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

    def test_deferred_control_point_keeps_priority(self):
        self.replay("deferredRequest")

    def test_role_control_retry_keeps_priority(self):
        self.replay("controlRetry")

    def test_close_freeze_not_ready_and_replaced_owner_reject_late_retry(self):
        self.replay("closeFreezeOwner")
