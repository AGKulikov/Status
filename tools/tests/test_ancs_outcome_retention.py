"""Execute production startup retention against a bounded post-READY burst."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]


class AncsOutcomeRetentionReplay(unittest.TestCase):
    def run_java(self, name, source):
        with tempfile.TemporaryDirectory(prefix="natro-ancs-outcome-") as tmp:
            harness = Path(tmp) / (name + ".java")
            harness.write_text(source)
            result = subprocess.run(["java", "com.sun.tools.javac.Main", "-d", tmp,
                "-sourcepath", str(ROOT / "app/src/main/java"), str(harness)],
                capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            result = subprocess.run(["java", "-cp", tmp,
                "dezz.status.widget.phone." + name], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_late_outcomes_survive_trace_limit_without_new_burst_logging_and_clear_resets(self):
        self.run_java("OutcomeSummaryReplay", r'''
package dezz.status.widget.phone;
public class OutcomeSummaryReplay {
 static void check(boolean okay,String reason){if(!okay)throw new AssertionError(reason);}
 public static void main(String[]args){
  AncsStartupTrace t=new AncsStartupTrace();t.startAt(100);
  for(int i=0;i<96;i++)check(t.record(AncsStartupTrace.Event.RECEIVER_QUEUED,100+i,-1,0,1)!=null,"existing budget");
  check(t.record(AncsStartupTrace.Event.ROUTE_READY,200000,-1,0,1).contains("TRACE_CLOSED"),"one closure marker");
  check(t.record(AncsStartupTrace.Event.DELIVERY_READY,200010,-1,0,1)==null,"no reopened window");
  for(int i=0;i<10000;i++)check(t.record(AncsStartupTrace.Event.MIRROR_SUBMITTED,200020+i,-1,0,1)==null,"mirror burst emits no startup flood");
  String out=t.outcomeState(210020);
  check(out.contains("first_route_ready_after_process_ms=199900"),"late READY retained");
  check(out.contains("first_delivery_ready_after_process_ms=199910"),"delivery boundary retained");
  check(out.contains("first_mirror_submission_after_process_ms=199920"),"actual submission boundary retained");
  check(out.contains("last_mirror_submission_age_ms=1"),"fresh last observation");
  check(out.contains("mirror_submission_observations=10000"),"observations not unique notifications");
  check(out.contains("unique_notifications=unknown")&&out.contains("pixels_verified=false"),"proof limits");
  t.clearOutcomes();out=t.outcomeState(210020);
  check(out.contains("last_mirror_submission_age_ms=-1")&&out.contains("mirror_submission_observations=0"),"clear removes old evidence");
  check(t.record(AncsStartupTrace.Event.MIRROR_SUBMITTED,210030,-1,0,1)==null,"clear cannot replenish budget");
  check(t.outcomeState(210040).contains("last_mirror_submission_age_ms=10"),"new postclear observations accepted");
 }
}''')

    def test_phase_accounting_and_attempt_owner_age_preserve_real_retry_deadline(self):
        self.run_java("PhaseTimingReplay", r'''
package dezz.status.widget.phone;
import dezz.status.widget.phone.transport.v2.*;
public class PhaseTimingReplay {
 static void check(boolean okay,String reason){if(!okay)throw new AssertionError(reason);}
 public static void main(String[]args){
  AncsRouteTimingV2 t=new AncsRouteTimingV2();BleRouteEpoch e=new BleRouteEpoch(1,1);
  t.observe(e,AndroidCentralRoute.Phase.CONNECTING,100);
  t.observe(e,AndroidCentralRoute.Phase.CONNECTING,1000);
  check(t.snapshot(1100).contains("phase_observed_age_ms=1000"),"same-phase transition cannot reset age");
  t.observe(e,AndroidCentralRoute.Phase.WAIT_REASSERT,8100);
  t.observe(e,AndroidCentralRoute.Phase.CONNECTING,9100);
  t.observe(e,AndroidCentralRoute.Phase.RETRY_DRAINING,17100);
  t.observe(e,AndroidCentralRoute.Phase.DISCOVERING,18100);
  t.observe(e,AndroidCentralRoute.Phase.VERIFYING_PEER,19100);
  t.observe(e,AndroidCentralRoute.Phase.SUBSCRIBING_DATA_SOURCE,20100);
  t.observe(e,AndroidCentralRoute.Phase.READY,21100);
  String out=t.snapshot(22100);
  check(out.contains("phase_total_CONNECT_ms=17000"),"whole retained-owner ladder counted");
  check(out.contains("phase_total_DRAIN_RETRY_ms=1000")&&out.contains("first_ready_after_route_ms=21000"),"drain and first route READY");
  t.observe(e,AndroidCentralRoute.Phase.CONNECTING,21000);
  check(t.snapshot(22100).contains("timing_clock_regressions=1"),"regressed input explicit");
  check(t.snapshot(22100).contains("phase_total_READY_ms=1000"),"regression cannot change phase or accumulate time");
  t.observe(new BleRouteEpoch(1,2),AndroidCentralRoute.Phase.SCANNING,5);
  out=t.snapshot(10);check(out.contains("route_observed_age_ms=5")&&out.contains("phase_total_CONNECT_ms=0"),"epoch isolation");
  AncsConnectionAttemptV2 a=new AncsConnectionAttemptV2();
  BleRouteToken first=new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL,e,2,1);
  BleRouteToken second=new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL,e,2,3);
  a.started(first,100,false);a.started(second,9100,true);
  check(a.remainingMillis(second,9200,8000)==7900,"owner age must never shorten actual fresh retry");
  out=a.snapshot(9200);check(out.contains("owner_first_call_age_ms=9100")&&out.contains("attempt_age_ms=100"),"owner and actual attempt are distinct");
 }
}''')

    def test_delivery_and_first_submission_survive_milestone_and_routine_bursts(self):
        source = r'''
package dezz.status.widget.phone;
public class OutcomeRetentionReplay {
 static String line(int n, String component, String message) {
  return "2026-12-09 00:00:00.000  [s=aa-bb #"+n+" elapsed_ms="+n+"]  ["+component+"]  "+message;
 }
 static void check(boolean okay,String reason) {if(!okay)throw new AssertionError(reason);}
 public static void main(String[]args) {
  PhoneStartupHistory h=new PhoneStartupHistory("aa-bb",0);int n=0;
  for(int i=0;i<100;i++)h.add("routine",line(++n,"routine","before"),n);
  for(String event:new String[]{"ROUTE_READY","DELIVERY_READY","MIRROR_SUBMITTED"})
   h.add("ancs-startup",line(++n,"ancs-startup","event="+event+", proof="+event),n);
  for(int i=0;i<150;i++)h.add("ancs-startup",line(++n,"ancs-startup","event=CONTROLLER_RECONFIGURE, burst"),n);
  for(int i=0;i<1000;i++)h.add("routine",line(++n,"routine","after"),n);
  String rows=h.snapshot().lines.toString();
  check(rows.contains("proof=ROUTE_READY"),"first route READY lost");
  check(rows.contains("proof=DELIVERY_READY"),"first delivery READY lost");
  check(rows.contains("proof=MIRROR_SUBMITTED"),"first actual mirror submission lost");
  check(h.snapshot().lines.size()<=256,"startup reserve grew");
  h.clear();check(h.snapshot().lines.isEmpty(),"clear must remove pinned outcome proofs");
 }
}'''
        with tempfile.TemporaryDirectory(prefix="natro-outcome-retention-") as tmp:
            harness = Path(tmp) / "OutcomeRetentionReplay.java"
            harness.write_text(source)
            result = subprocess.run(["java", "com.sun.tools.javac.Main", "-d", tmp,
                "-sourcepath", str(ROOT / "app/src/main/java"), str(harness)],
                capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            result = subprocess.run(["java", "-cp", tmp,
                "dezz.status.widget.phone.OutcomeRetentionReplay"], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)


if __name__ == "__main__":
    unittest.main()
