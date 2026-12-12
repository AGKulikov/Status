"""Usage: python3 -B replay.py /path/to/Status at 3fea6e8. No Android SDK required."""
from pathlib import Path
import sys, subprocess
source = Path(sys.argv[1]).resolve()/'tools/tests/test_ancs_attempt_recovery.py'
sys.path.insert(0,str(source.parent))
java=r"""
 static void checkSilentOwner(){
  // Hold the first response at the timestamp observed in the first 3.8.4
  // post-replacement attempt. This replays decisions, not the radio outcome.
  for(boolean probe:new boolean[]{false,true}){
    Transport t=fresh(12,true);
    GattOwner o=t.owner;
    long start=SystemClock.now;
    if(probe)o.connectionAttempt.beginSingleCallProbe();
    t.armRouteTimer(t.state.expected,8000);
    Handler.advance(start+30012);
    int before=o.gatt.connects;
    check(t.closeRequests==0,"no premature close when already registered");
    t.handleConnectionState(o.gatt,133,0,SystemClock.now);
    int immediately=t.closeRequests;
    Handler.advance(start+32000);
    System.out.println("injected_133_ms=30012 single_call_probe="+probe+" before_response_reasserts="+before+
        " immediate_close="+immediately+" close_at_32s="+t.closeRequests);
    check(before==(probe?0:2)&&immediately==(probe?0:1)&&t.closeRequests==1,"first response differential");
  }

  for(int mode=0;mode<=3;mode++) {
   Transport t=fresh(mode==3?12:0,true);
   GattOwner o=t.owner;
   long start=SystemClock.now;
   t.armRouteTimer(t.state.expected,8000);
   Handler.advance(start+8000);
   int sentinel=t.state.sameOwnerReassertions;
   if(mode==1){
     Handler.advance(start+12999);
     o.gatt.mClientIf=12;
   }
   if(mode==2){
     Handler.advance(start+8100);
     o.gatt.mClientIf=12;
     t.selectedPhonePresencePending=true;t.applySelectedPhonePresenceIfPossible();
   }
   if(mode!=2)Handler.advance(start+13000);
   System.out.println("mode="+mode+" elapsed_ms="+(SystemClock.now-start)+" clientIf="+o.gatt.mClientIf+" at_8s_counter="+sentinel+" reasserts="+o.gatt.connects+" closeRequests="+t.closeRequests+" phase="+t.state.phase);
   if(mode==0)check(o.gatt.connects==1&&!o.registrationProven&&t.closeRequests==0,"zero clientIf dispatch");
   if(mode==1||mode==2)check(t.closeRequests==1&&o.gatt.connects==0&&o.registrationProven&&t.state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING,"sentinel incorrectly counted as 3 real retries");
   if(mode==3)check(o.gatt.connects==1&&t.closeRequests==0,"registered normally");
  }
 }
"""
base=source.read_text()
anchor=" public static void main(String[] args)"
assert base.count(anchor)==1
scope={'__file__':str(source),'__name__':'audit'}
exec(compile(base.replace(anchor,java+anchor),str(source),'exec'),scope)
test=scope['AncsAttemptRecoveryReplay']
test.setUpClass()
try:
 subprocess.run(['java','-cp',str(test.path),'dezz.status.widget.phone.transport.v2.android.AncsAttemptReplay','checkSilentOwner'],check=True)
finally:test.tearDownClass()
