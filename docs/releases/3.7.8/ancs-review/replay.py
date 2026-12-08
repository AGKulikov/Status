#!/usr/bin/env python3
"""Independent synthetic ANCS378 policy review; no device/network operations.

Requires the chosen checkout's actual adapter replay fixtures and a JDK.
Results go to stdout and optionally --output; production files are never changed.
"""
from pathlib import Path
import argparse
import sys, subprocess, hashlib, json, time
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--repo", type=Path, default=Path(__file__).resolve().parents[4],
                    help="Natro checkout (default: repository containing this helper)")
parser.add_argument("--output", type=Path, help="Optional JSON result path")
args = parser.parse_args()
repo = args.repo.resolve()
sys.path.insert(0, str(repo / "tools/tests"))
import test_map_visibility_recovery as source_fixture
import test_ancs_attempt_recovery as attempt_fixture
# Set the source boundary explicitly even when a caller supplies another checkout.
source_fixture.ROOT = repo
attempt_fixture.ROOT = repo
AncsAttemptRecoveryReplay = attempt_fixture.AncsAttemptRecoveryReplay
files=[repo/'app/src/main/java/dezz/status/widget/phone/transport/v2'/p for p in ['AndroidCentralRoute.java','AncsConnectionAttemptV2.java','android/AndroidCentralTransportV2.java']]
initial={str(p.relative_to(repo)):hashlib.sha256(p.read_bytes()).hexdigest() for p in files}
source=r'''package dezz.status.widget.phone.transport.v2.android;
import dezz.status.widget.phone.transport.v2.*;
import android.os.Handler;
import android.os.SystemClock;
public class Independent378Review {
 static void check(boolean v,String why){if(!v)throw new AssertionError(why);}
 static void callback(AncsAttemptReplay.Transport t,AncsAttemptReplay.BluetoothGatt g,int status,int state,long at){
  try{java.lang.reflect.Method m=t.getClass().getDeclaredMethod("handleConnectionState",AncsAttemptReplay.BluetoothGatt.class,int.class,int.class,long.class);m.setAccessible(true);m.invoke(t,g,status,state,at);}catch(Exception e){throw new RuntimeException(e);}
 }
 static boolean has(BleRouteTransition<AndroidCentralRoute.State> t,BleRouteEffect.Type type){for(BleRouteEffect e:t.effects)if(e.type==type)return true;return false;}
 static void lostReflectionAfterLate133(){
  AncsAttemptReplay.Transport t=AncsAttemptReplay.secondActualRetry();
  AncsAttemptReplay.GattOwner owner=t.owner;
  BleRouteToken attempt=t.state.expected;
  SystemClock.now=43_000;callback(t,owner.gatt,133,0,42_999);
  owner.gatt.mClientIf=0;int probes=t.probes;
  Handler.advance(50_601);check(t.closeRequests==0,"full current8s retained when reflection disappears");
  Handler.advance(50_602);check(t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING,"callback proof retires at deadline");
  check(t.closeRequests==1&&owner.gatt.connects==2,"no renewed attempt or duplicate retirement");
  check(t.probes==probes,"known133 proof needs no unreliable registration reread");
  check(ProcessGattRegistrationGateV2.owns(owner)&&!AncsAttemptReplay.allocatedReplacement(t),"owner not released before actual teardown");
 }
 static void staleProofAfterSuccessAndEpoch(){
  AncsAttemptReplay.Transport t=AncsAttemptReplay.secondActualRetry();
  AndroidCentralRoute.State s=t.state;BleRouteToken exact=s.expected;
  BleRouteToken foreign=new BleRouteToken(exact.mode,new BleRouteEpoch(11,99),exact.ownerId,exact.operationId);
  check(!AndroidCentralRoute.registeredConnectionError133(s,foreign,Integer.MAX_VALUE).accepted,"foreign epoch count cannot spend budget");
  check(!AndroidCentralRoute.registeredSilentConnection(s,foreign,Integer.MAX_VALUE).accepted,"foreign epoch count cannot retire");
  check(!AndroidCentralRoute.registeredReassertRejected(s,foreign,false,Integer.MAX_VALUE).accepted,"foreign rejected attempt ignored");
  s=AndroidCentralRoute.connected(s,exact,true).state;
  check(!AndroidCentralRoute.registeredConnectionError133(s,exact,Integer.MAX_VALUE).accepted,"progress removes connection policy");
  check(AndroidCentralRoute.registered133RetryBudgetRemaining(s,Integer.MAX_VALUE)==-1,"no recovery budget after progress");
 }
 static void selectedBondScopeRemainsConservative(){
  AndroidCentralRoute.State s=AndroidCentralRoute.start(new IphoneTransportStartRequest(
    new BleRouteEpoch(20,30),"AA:BB:CC:DD:EE:FF","11111111-1111-1111-1111-111111111111",true,0,IphoneAcquisitionModeV2.SELECTED_BOND)).state;
  s=AndroidCentralRoute.startupQuietElapsed(s,s.expected,true).state;
  for(int i=0;i<2;i++){
    s=AndroidCentralRoute.registeredSilentConnection(s,s.expected).state;
    check(s.phase==AndroidCentralRoute.Phase.WAIT_REASSERT,"selected bond scheduled ladder");
    s=AndroidCentralRoute.sameOwnerReassertElapsed(s,s.expected).state;
  }
  s=AndroidCentralRoute.registeredSilentConnection(s,s.expected).state;
  check(s.phase==AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION,"selected bond system wait");
  BleRouteTransition<AndroidCentralRoute.State> r=AndroidCentralRoute.registeredConnectionError133(s,s.expected,2);
  check(has(r,BleRouteEffect.Type.REASSERT_SAME_GATT)&&!has(r,BleRouteEffect.Type.CLOSE_GATT),"new policy applies only enrolled identity");
  check(r.state.post133Reassertions==1,"genuine selected post133 attempt counted");
 }
 static void lateTimerAndAttemptReceiptBoundary(){
  for(long delay:new long[]{0,1,3999,7999,8000}){
   AncsAttemptReplay.Transport t=AncsAttemptReplay.secondActualRetry();
   BleRouteToken attempt=t.state.expected;Runnable timer=t.routeTimers.get(attempt);
   SystemClock.now=42_602+delay;callback(t,t.owner.gatt,133,0,SystemClock.now);
   check(t.state.expected.equals(attempt)&&t.closeRequests==0&&t.routeTimers.get(attempt)==timer,"callback alone cannot abort accepted second retry at"+delay);
   SystemClock.now=50_602;timer.run();
   check(t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING&&t.closeRequests==1&&t.owner.gatt.connects==2,"one deadline retirement at"+delay);
  }
 }
 public static void main(String[]a)throws Exception{Independent378Review.class.getDeclaredMethod(a[0]).invoke(null);System.out.println(a[0]+" PASS");}
}'''
names=['lostReflectionAfterLate133','staleProofAfterSuccessAndEpoch','selectedBondScopeRemainsConservative','lateTimerAndAttemptReceiptBoundary']
results=[];started=time.monotonic()
AncsAttemptRecoveryReplay.setUpClass()
try:
 path=AncsAttemptRecoveryReplay.path
 f=path/'Independent378Review.java';f.write_text(source)
 c=subprocess.run(['java','com.sun.tools.javac.Main','-cp',str(path),'-d',str(path),str(f)],text=True,capture_output=True)
 if c.returncode:raise RuntimeError(c.stderr)
 for name in names:
  r=subprocess.run(['java','-cp',str(path),'dezz.status.widget.phone.transport.v2.android.Independent378Review',name],text=True,capture_output=True)
  results.append({'name':name,'pass':r.returncode==0,'output':r.stdout+r.stderr})
 final={str(p.relative_to(repo)):hashlib.sha256(p.read_bytes()).hexdigest() for p in files}
 report={'scope':'independent synthetic adapter/reducer replay; no Android/BLE field test','fixture_setup_history':'First standalone runner compile rejected private adapter access; fixed only runner via reflection, production unchanged','methods':len(names),'nested_timing_cases':5,'results':results,'production_sha256':initial,'production_unchanged_during_review':initial==final,'seconds':round(time.monotonic()-started,3)}
 if args.output is not None:
  args.output.parent.mkdir(parents=True, exist_ok=True)
  args.output.write_text(json.dumps(report, indent=2) + '\n')
 print(json.dumps(report,indent=2))
 if not all(x['pass'] for x in results) or initial != final:sys.exit(1)
finally:AncsAttemptRecoveryReplay.tearDownClass()
