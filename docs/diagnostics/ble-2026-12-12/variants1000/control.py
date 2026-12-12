"""Cross-check selected policy timelines on Natro 60bf7fc using its JVM replay.

Usage: python3 -B control.py /path/to/Status > control.tsv
Needs JDK 21. Android API, elapsed time, callback arrival and scan results are
fixtures. The compiled reducer and adapter methods are unmodified. End at
CLOSE_GATT request or discovery, before any asynchronous cleanup or ANCS setup.
Scan control times are relative to the beginning of each separate scan.
"""
from pathlib import Path
import sys
import subprocess
source = Path(sys.argv[1]).resolve() / 'tools/tests/test_ancs_attempt_recovery.py'
sys.path.insert(0,str(source.parent))
java=r"""
 static long origin;
 static String label;
 static int scanCount;
 static List<String> events=new ArrayList<>();
 static void log(String action) {
   if (action.equals("START_SCAN") && label.startsWith("scan_after_two_slow"))
     label="scan_after_two_slow_"+(++scanCount==1?"no_ad":"exact_ad");
   events.add((SystemClock.now-origin)+":"+action);
   System.out.println(label+"\t"+(SystemClock.now-origin)+"\t"+action);
 }
 static void runChecks(){
  System.out.println("case\telapsed_ms\tevent");
  for(int action:new int[]{295,30012,0,14327,15520,-1}){
    events.clear();
    int id=action==-1?0:12;
    label=action<=0?(action==0?"silent_registered":"silent_unproven"):
       (action==295||action==30012?"error_":"connected_")+action;
    Transport t=fresh(id,true);
    origin=SystemClock.now;
    t.armRouteTimer(t.state.expected,8000);
    Handler.advance(origin+(action>0?action:(action==0?41000:90000)));
    if(action>0){
     boolean ok=action!=295&&action!=30012;
     t.handleConnectionState(t.owner.gatt,ok?0:133,ok?2:0,SystemClock.now);
     if(action==295)Handler.advance(origin+9295);
    }
    switch(action){
     case 295:
      check(events.equals(List.of("1295:REASSERT_SAME_GATT","9295:CLOSE_GATT")),"fast retry");
      break;
     case 30012:
      check(events.containsAll(List.of("9000:REASSERT_SAME_GATT","20000:REASSERT_SAME_GATT",
             "30012:CLOSE_GATT")) && t.owner.gatt.connects==2 && t.closeRequests==1,"slow");
      break;
     case 0:
      check(events.containsAll(List.of("33000:REASSERT_SAME_GATT","41000:CLOSE_GATT"))
             && t.owner.gatt.connects==3 && t.closeRequests==1,"no callback");
      break;
     case -1:
      check(t.closeRequests==0 && !allocatedReplacement(t),"no overlapping registration");
      break;
     default:
      check(t.state.phase==AndroidCentralRoute.Phase.DISCOVERING && t.owner.gatt.connects==1
             && t.closeRequests==0,"accept late success");
    }
    log("end="+t.state.phase+" reasserts="+t.owner.gatt.connects+" closes="+t.closeRequests);
  }
  label="probe_after_two_slow";
  origin=111000;
  Transport t=twoSlowFailures(30036,origin);
  Handler.advance(origin+30012);
  t.handleConnectionState(t.owner.gatt,133,0,SystemClock.now);
  Handler.advance(origin+32000);
  check(t.closeRequests==1 && t.owner.gatt.connects==0,"quiet probe");
  log("end="+t.state.phase+" reasserts="+t.owner.gatt.connects+" closes="+t.closeRequests);
  label="scan_after_two_slow";
  origin=93000;
  replacementClampsOnlyTheScanAndKeepsEarlyAdvertisement();
  for(int i=1;i<=5;i++)System.out.println("retry_after_drain_"+i+"\t"+AndroidCentralRoute.retryDelayMillis(i)+"\tdelay");
 }
"""
trace="""
   if(SystemClock.now>=origin) switch(effect.type) {
    case START_SCAN: case STOP_SCAN: case CONNECT_SELECTED_BOND: case CONNECT_GATT:
    case REASSERT_SAME_GATT: case CLOSE_GATT:
     log(effect.type.name()); break;
    default: break;
   }
"""
base = source.read_text()
for anchor, addition in [(' public static void main(String[] args)',java), ('   effects.add(effect);',trace)]:
    assert base.count(anchor)==1
    base=base.replace(anchor,addition+anchor)
scope={'__file__':str(source),'__name__':'audit'}
exec(compile(base,str(source),'exec'),scope)
test=scope['AncsAttemptRecoveryReplay']
test.setUpClass()
try:
 subprocess.run(['java','-cp',str(test.path),'dezz.status.widget.phone.transport.v2.android.AncsAttemptReplay','runChecks'],check=True)
finally:test.tearDownClass()
