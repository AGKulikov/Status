"""Run the adapter's actual bounded priority and quiet-timer methods with a fake Android link."""
import subprocess
import tempfile
import unittest
from pathlib import Path
from test_map_visibility_recovery import JAVA, method


class AncsReplayPriority(unittest.TestCase):
    def test_link_hint_is_bounded_and_owner_scoped(self):
        source = (JAVA / 'phone/transport/v2/android/AndroidCentralTransportV2.java').read_text()
        code = '\n'.join(method(source, name) for name in (
            'private void maybeBoostReplay()', 'private void finishReplayBoost(',
            'private boolean replayPriority(', 'private void armReplayQuiet(',
            'private void cancelReplayQuiet('))
        fixture = r'''
import java.util.*;
class Replay {
 static class Token { int ownerId=3; String epoch="epoch"; }
 static class AncsSessionTokenV2 { int ownerId=3; String routeEpoch="epoch"; }
 static class BluetoothGatt {
  static int CONNECTION_PRIORITY_HIGH=1, CONNECTION_PRIORITY_BALANCED=0;
  boolean accepted=true, throwsError;
  List<Integer> hints=new ArrayList<>();
  boolean requestConnectionPriority(int priority) {
   hints.add(priority);if(throwsError)throw new SecurityException();return accepted;
  }
 }
 static class GattOwner {
  Token ownerToken=new Token();
  boolean connected=true, closing, replayBoostAttempted;
  BluetoothGatt gatt=new BluetoothGatt();
  Runnable replayBoostReset;
 }
 static class ProcessGattRegistrationGateV2 {
  static boolean held=true;
  static boolean owns(GattOwner o){return held;}
 }
 static class AncsConsumerCoreV2 {
  static final long REPLAY_QUIET_MS=750;
  boolean live;
  boolean liveRequestDuringReplay(AncsSessionTokenV2 s){return live;}
  boolean replayQuiet(AncsSessionTokenV2 s,long g){return true;}
 }
 static class Handler {
  boolean accepting=true;
  Map<Runnable,Long> jobs=new HashMap<>();
  boolean postDelayed(Runnable task,long delay){if(accepting) jobs.put(task,delay); return accepting;}
  void removeCallbacks(Runnable task){jobs.remove(task);}
 }
 GattOwner owner=new GattOwner();
 AncsConsumerCoreV2 ancs=new AncsConsumerCoreV2();
 AncsSessionTokenV2 ancsSession=new AncsSessionTokenV2();
 Handler main=new Handler();
 Object pendingGatt;
 boolean closed;
 Runnable replayQuietTimer;
 long replayQuietGeneration;
 boolean readyForGattOperation(Token token){return owner.connected;}
 void reportPlatformDiagnostic(Token token,String diagnostic){}
 void applyAncsEffects(boolean ignored){}
 METHODS
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  for(int mode=0;mode<10;mode++){
   Replay r=new Replay();r.ancs.live=mode!=0;
   ProcessGattRegistrationGateV2.held=mode!=1;
   if(mode==2)r.owner.connected=false;
   if(mode==3)r.owner.closing=true;
   if(mode==4)r.pendingGatt=new Object();
   if(mode==5)r.closed=true;
   if(mode==6)r.ancsSession.ownerId++;
   if(mode==7)r.ancsSession.routeEpoch="old";
   if(mode==8)r.main.accepting=false;
   if(mode==9)r.ancsSession=null;
   r.maybeBoostReplay();
   check(r.owner.gatt.hints.isEmpty()&&r.owner.replayBoostReset==null);
  }
  for(int mode=0;mode<7;mode++){
   Replay r=new Replay();r.ancs.live=true;
   GattOwner first=r.owner;
   first.gatt.accepted=mode!=0;first.gatt.throwsError=mode==1;
   r.armReplayQuiet(8);Runnable stale=r.replayQuietTimer;
   r.maybeBoostReplay();Runnable cap=first.replayBoostReset;
   r.armReplayQuiet(16);stale.run();
   for(int i=0;i<160;i++)r.maybeBoostReplay();
   check(first.gatt.hints.equals(Arrays.asList(1)));
   if(mode<2){check(cap==null);continue;}
   check(cap!=null&&r.main.jobs.get(cap)==6000L);
   if(mode==2)r.replayQuietTimer.run();
   if(mode==3)cap.run();
   if(mode==4)r.finishReplayBoost(first);
   if(mode==5){r.owner=new GattOwner();cap.run();check(r.owner.gatt.hints.isEmpty());}
   if(mode==6){first.connected=false;cap.run();}
   cap.run();
   check(first.gatt.hints.equals(mode<5?Arrays.asList(1,0):Arrays.asList(1)));
   check(!r.main.jobs.containsKey(cap));
  }
 }
}
'''.replace('METHODS', code)
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / 'Replay.java'
            path.write_text(fixture)
            subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', tmp, str(path)], check=True)
            subprocess.run(['java', '-cp', tmp, 'Replay'], check=True)
