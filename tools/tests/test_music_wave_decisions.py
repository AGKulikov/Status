"""Execute the production Music6 bridge + Natro observer using bounded host stubs.

The native DEX contract/restoration has separate PatchMusicDecision fixtures.
This replay cannot establish online audio or Android logcat availability.
"""
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT=Path(__file__).resolve().parents[2]
class MusicWaveDecisionReplayTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp=tempfile.TemporaryDirectory();cls.path=Path(cls.tmp.name)
        sources={
            'dezz/status/widget/diagnostics/MusicWaveNetwork.java':'package dezz.status.widget.diagnostics; final class MusicWaveNetwork {static void request(android.content.Context owner,long generation,long ticket,long at){throw new AssertionError("unexpected network read");}}',
            'android/os/SystemClock.java':'package android.os; public class SystemClock {public static long now=1000; public static boolean fail; public static long elapsedRealtime(){if(fail)throw new AssertionError("clock unavailable");return now;} public static long uptimeMillis(){return now;}}',
            'android/os/Process.java':'package android.os; public class Process {public static int myPid(){return 42;}}',
            'android/util/Log.java':'package android.util; public class Log {public static final java.util.List<String> lines=new java.util.ArrayList<>(); public static boolean fail; public static int i(String tag,String text){if(fail)throw new AssertionError("log unavailable");lines.add(text);return 0;}}',
            'android/content/Context.java':'package android.content; public class Context {public Context getApplicationContext(){return this;} public int checkSelfPermission(String p){return 0;}}',
            'android/content/pm/PackageManager.java':'package android.content.pm; public class PackageManager {public static final int PERMISSION_GRANTED=0;}',
            'dezz/status/widget/diagnostics/DiagnosticJournal.java':'package dezz.status.widget.diagnostics; public class DiagnosticJournal {static boolean enabled=true; static final java.util.List<String> lines=new java.util.ArrayList<>(); public static boolean isEnabled(){return enabled;} public static void infoAsync(String tag,String text){lines.add(text);}}',
            'dezz/status/widget/diagnostics/CausalDiagnostics.java':'package dezz.status.widget.diagnostics; public class CausalDiagnostics {public static void observe(String tag,String text){}}',
            'as8.java':'public enum as8 {OUTAGE,WITHOUT_RECOMMENDATIONS,FULL,PRIVATE_VALUE}',
            'qox.java':'public final class qox {public final boolean c; public qox(){this(false);} public qox(boolean offline){c=offline;} public int marker=7; public String toString(){throw new AssertionError("private data read");}}',
            'gox.java':'public enum gox {Disabled,Enabled,ForceEnabled,PRIVATE_VALUE}',
            'pox.java':'public final class pox {public final gox c; public pox(gox mode){c=mode;} public String toString(){throw new AssertionError("private data read");}}',
            'kox.java':'public final class kox {public String toString(){throw new AssertionError("private data read");}}',
            'mox.java':'public final class mox {}',
            'oox.java':'public final class oox {}',
            'ru/natro/music/DecisionReplay.java':r'''package ru.natro.music;
import java.util.*; import android.util.Log; import android.os.SystemClock;
public class DecisionReplay {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception {
  switch(args[0]){
   case "cold_delay":
    NativeWaveDiagnostics.onCreationDelay("COLD_BOOT_VALIDATED_GRACE",5000,10000);
    check(Log.lines.get(0).contains("event=CREATION_RACE_DELAY reason=COLD_BOOT_VALIDATED_GRACE native_delay_ms=5000 effective_delay_ms=10000"));
    NativeWaveDiagnostics.onCreationDelay("NOT_ARMED",-1,-1);check(Log.lines.size()==1);break;
   case "availability":
    for(String value:new String[]{"OUTAGE","WITHOUT_RECOMMENDATIONS","FULL","PRIVATE_VALUE"}) {
     Object nativeValue=Enum.valueOf((Class)Class.forName("as8"),value);
     String expected=value.equals("PRIVATE_VALUE")?"UNKNOWN":value;
     check(NativeWaveDiagnostics.availability(nativeValue).equals("event=NATIVE_SERVICE_AVAILABILITY reason="+expected));
    }
    check(NativeWaveDiagnostics.availability("FULL").endsWith("UNKNOWN"));
    check(NativeWaveDiagnostics.availability(null).endsWith("UNKNOWN"));break;
   case "typed_result":
    String[] types={"qox","kox","mox","oox"};String[] reason={"QUEUE_RESULT","FAILURE_RESULT","FAILURE_RESULT","ALTERNATIVE_RESULT"};
    for(int i=0;i<types.length;i++)check(NativeWaveDiagnostics.creationResult(Class.forName(types[i]).getConstructor().newInstance()).contains("reason="+reason[i]+" queue_mode="));
    check(NativeWaveDiagnostics.creationResult(new Object()).endsWith("UNKNOWN_RESULT queue_mode=UNKNOWN"));
    check(NativeWaveDiagnostics.creationResult(null).endsWith("UNKNOWN_RESULT queue_mode=UNKNOWN"));break;
   case "queue_modes":
    Class<?> resultType=Class.forName("qox"), mode=Class.forName("gox"), prolonged=Class.forName("pox");
    for(boolean offline:new boolean[]{false,true}) {
     Object value=resultType.getConstructor(boolean.class).newInstance(offline);
     String expected=offline?"OFFLINE":"ONLINE";
     check(NativeWaveDiagnostics.creationResult(value).endsWith("queue_mode="+expected));
     check(NativeWaveDiagnostics.queueApplied(value).equals("event=QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode="+expected));
     check(value.getClass().getField("marker").getInt(value)==7);
    }
    for(String name:new String[]{"Disabled","Enabled","ForceEnabled","PRIVATE_VALUE"}) {
     Object value=prolonged.getConstructor(mode).newInstance(Enum.valueOf((Class)mode,name));
     String expected=name.equals("Disabled")?"ONLINE":name.equals("PRIVATE_VALUE")?"UNKNOWN":"OFFLINE";
     check(NativeWaveDiagnostics.queueMode(value).equals(expected));
    }
    for(Object value:new Object[]{null,new Object(),Class.forName("oox").getConstructor().newInstance()})
      check(NativeWaveDiagnostics.queueMode(value).equals("UNKNOWN"));
    break;
   case "no_false_online":
    for(Throwable error:new Throwable[]{null,new java.net.UnknownHostException("private")}) {
     String result=NativeWaveDiagnostics.nativeLog("WaveProlongationOperation","Online session creation is completed",error);
     check(result.contains("ONLINE_CREATION_RETURNED reason=NATIVE_RESULT_UNCLASSIFIED"));
     check(!result.contains("ONLINE_RESULT_SELECTED") && !result.contains("private"));
    }
    check(NativeWaveDiagnostics.nativeLog("WaveProlongationOperation","Online session creation is completed private",null)==null);break;
   case "decisions":
    String[] messages={"Offline session creation is scheduled","Offline session creation is launched","Offline session creation is finished successfully, cancel online session creation","Offline session creation is failed, wait for online session creation","Online session creation is failed, fallback to offline session creation","Apply interim offline prolongation and continue online prolongation","Offline prolongation is finished successfully, cancel online prolongation"};
    String[] events={"OFFLINE_CREATION_SCHEDULED","OFFLINE_CREATION_STARTED","OFFLINE_CREATION_SELECTED","ONLINE_CREATION_WAIT","OFFLINE_CREATION_FALLBACK","OFFLINE_INTERIM_RESULT","OFFLINE_PROLONGATION_SELECTED"};
    for(int i=0;i<events.length;i++)check(NativeWaveDiagnostics.nativeLog("WaveProlongationOperation",messages[i],null).startsWith("event="+events[i]+" reason="));
    check(NativeWaveDiagnostics.nativeLog("WrongTag",messages[0],null)==null);break;
   case "faults":
    Object value=Class.forName("qox").getConstructor().newInstance();
    Object availability=Enum.valueOf((Class)Class.forName("as8"),"FULL");
    int continued=0;
    SystemClock.fail=true;
    NativeWaveDiagnostics.onAvailability(availability);continued++;
    NativeWaveDiagnostics.onCreationResult(value);continued++;
    NativeWaveDiagnostics.onQueueApplied(value);continued++;
    SystemClock.fail=false;Log.fail=true;
    NativeWaveDiagnostics.onAvailability(availability);continued++;
    NativeWaveDiagnostics.onCreationResult(value);continued++;
    NativeWaveDiagnostics.onQueueApplied(value);continued++;
    check(continued==6 && Log.lines.isEmpty());
    check(value.getClass().getField("marker").getInt(value)==7);
    check(((Enum<?>)availability).name().equals("FULL"));
    Log.fail=false;NativeWaveDiagnostics.onAvailability(availability);NativeWaveDiagnostics.onCreationResult(value);
    check(Log.lines.size()==2);break;
   case "bounded":
    for(int i=0;i<27;i++)NativeWaveDiagnostics.onAvailability(null);
    check(Log.lines.size()==20);SystemClock.now=2000;NativeWaveDiagnostics.onCreationResult(null);
    check(Log.lines.size()==21);String last=Log.lines.get(20);
    check(last.contains("seq=28") && last.contains("elapsed=2000") && last.endsWith("source_dropped=7"));break;
   default:throw new AssertionError(args[0]);
  }
 }
}''',
            'dezz/status/widget/diagnostics/ObserverReplay.java':r'''package dezz.status.widget.diagnostics;
import ru.natro.music.NativeWaveDiagnostics; import android.util.Log;
public class ObserverReplay {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[]args)throws Exception {
  NativeWaveDiagnostics.onAvailability(Enum.valueOf((Class)Class.forName("as8"),"WITHOUT_RECOMMENDATIONS"));
  NativeWaveDiagnostics.onCreationResult(Class.forName("kox").getConstructor().newInstance());
  NativeWaveDiagnostics.onNativeLog("WaveProlongationOperation","Online session creation is completed",null);
  NativeWaveDiagnostics.onNativeLog("WaveProlongationOperation","Online session creation is failed, fallback to offline session creation",null);
  NativeWaveDiagnostics.onNativeLog("WaveProlongationOperation","Offline session creation is finished successfully, cancel online session creation",null);
  long generation=MusicWaveDiagnostics.captureGeneration();
  for(String p:Log.lines){String line="NatroMusicWave: "+p;check(p.equals(MusicWaveDiagnostics.parse(line)));check(MusicWaveDiagnostics.captureLine(line,generation));check(!MusicWaveDiagnostics.captureLine(line,generation));check(MusicWaveDiagnostics.parse(line+" token=private")==null);}
  check(DiagnosticJournal.lines.size()==5);
  check(DiagnosticJournal.lines.get(1).contains("FAILURE_RESULT"));check(DiagnosticJournal.lines.get(2).contains("NATIVE_RESULT_UNCLASSIFIED"));
  check(MusicWaveDiagnostics.state().contains("creation_result_is_not_playback=true"));
  check(MusicWaveDiagnostics.state().contains("last_creation_result=FAILURE_RESULT"));
  android.os.SystemClock.now=2000;
  Object online=Class.forName("qox").getConstructor(boolean.class).newInstance(false);
  NativeWaveDiagnostics.onCreationResult(online);NativeWaveDiagnostics.onQueueApplied(online);
  NativeWaveDiagnostics.onNativeLog("WaveProlongationOperation","Online session creation is completed",null);
  for(int i=5;i<Log.lines.size();i++)check(MusicWaveDiagnostics.captureLine("NatroMusicWave: "+Log.lines.get(i),generation));
  String state=MusicWaveDiagnostics.state();
  check(state.contains("last_creation_result=QUEUE_RESULT") && state.contains("last_creation_queue_mode=ONLINE"));
  check(state.contains("last_applied_queue_mode=ONLINE") && state.contains("last_applied_pid=42"));
  check(state.contains("last_applied_elapsed_ms=2000") && state.contains("last_applied_age_ms=0"));
  String older="NatroMusicWave: v=1 pid=7 elapsed=1500 seq=90 event=QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=OFFLINE";
  check(MusicWaveDiagnostics.captureLine(older,generation));check(MusicWaveDiagnostics.state().contains("last_applied_queue_mode=ONLINE"));
  String future="NatroMusicWave: v=1 pid=7 elapsed=999999 seq=91 event=QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=OFFLINE";
  check(MusicWaveDiagnostics.captureLine(future,generation));check(MusicWaveDiagnostics.state().contains("last_applied_queue_mode=ONLINE"));
  check(MusicWaveDiagnostics.state().contains("future_clock_events=1"));
  android.os.SystemClock.now=5000;
  String offline="NatroMusicWave: v=1 pid=43 elapsed=3000 seq=1 event=QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=OFFLINE";
  check(MusicWaveDiagnostics.captureLine(offline,generation));check(MusicWaveDiagnostics.state().contains("last_applied_queue_mode=OFFLINE"));
  String unknown="NatroMusicWave: v=1 pid=43 elapsed=4000 seq=2 event=QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=UNKNOWN";
  check(MusicWaveDiagnostics.captureLine(unknown,generation));check(MusicWaveDiagnostics.state().contains("last_applied_queue_mode=UNKNOWN"));
  String legacy="NatroMusicWave: v=1 pid=43 elapsed=5000 seq=3 event=ONLINE_CREATION_RESULT reason=QUEUE_RESULT";
  check(MusicWaveDiagnostics.captureLine(legacy,generation));check(MusicWaveDiagnostics.state().contains("last_creation_queue_mode=UNKNOWN"));
  check(MusicWaveDiagnostics.parse(unknown+" session=private")==null);
  String grace="NatroMusicWave: v=1 pid=43 elapsed=5000 seq=4 event=CREATION_RACE_DELAY reason=COLD_BOOT_VALIDATED_GRACE native_delay_ms=5000 effective_delay_ms=10000";
  check(MusicWaveDiagnostics.captureLine(grace,generation));check(MusicWaveDiagnostics.parse(grace+" ssid=private")==null);
  check(MusicWaveDiagnostics.parse(grace.replace("effective_delay_ms=10000","effective_delay_ms=-1"))==null);
  check(MusicWaveDiagnostics.state().contains("last_applied_queue_mode=UNKNOWN"));
  MusicWaveDiagnostics.disabled();check(!MusicWaveDiagnostics.captureLine("NatroMusicWave: "+Log.lines.get(0),generation));
 }
}''',
        }
        recovery='dezz/status/widget/diagnostics/MusicWaveRecovery.java'
        sources[recovery]=(ROOT/'app/src/main/java'/recovery).read_text()
        for name,path in [('ru/natro/music/NativeWaveDiagnostics.java','music-mod/src/main/java/ru/natro/music/NativeWaveDiagnostics.java'),('dezz/status/widget/diagnostics/MusicWaveDiagnostics.java','app/src/main/java/dezz/status/widget/diagnostics/MusicWaveDiagnostics.java'),('dezz/status/widget/diagnostics/MusicWaveProvenance.java','app/src/main/java/dezz/status/widget/diagnostics/MusicWaveProvenance.java')]:sources[name]=(ROOT/path).read_text()
        for name,text in sources.items():
            p=cls.path/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(text)
        result=subprocess.run(['java','com.sun.tools.javac.Main','-source','8','-target','8','-d',str(cls.path),*[str(cls.path/name) for name in sources]],capture_output=True,text=True)
        if result.returncode:raise AssertionError(result.stdout+result.stderr)
    @classmethod
    def tearDownClass(cls):cls.tmp.cleanup()
    def test_cold_delay_event(self):self.run_case("cold_delay")
    def run_case(self,case):
        result=subprocess.run(['java','-cp',str(self.path),'ru.natro.music.DecisionReplay',case],capture_output=True,text=True,timeout=8)
        self.assertEqual(0,result.returncode,result.stdout+result.stderr)
    def test_native_availability_is_allowlisted(self):self.run_case('availability')
    def test_typed_result_never_reads_native_data(self):self.run_case('typed_result')
    def test_queue_creation_and_committed_modes_read_only_allowlisted_fields(self):self.run_case('queue_modes')
    def test_completed_message_is_not_online_success(self):self.run_case('no_false_online')
    def test_initial_race_and_fallback_are_distinct(self):self.run_case('decisions')
    def test_clock_and_log_faults_preserve_caller_and_arguments(self):self.run_case('faults')
    def test_native_burst_is_bounded_and_loss_explicit(self):self.run_case('bounded')
    def test_real_bridge_events_reach_observer_and_dedupe(self):
        result=subprocess.run(['java','-cp',str(self.path),'dezz.status.widget.diagnostics.ObserverReplay'],capture_output=True,text=True,timeout=8)
        self.assertEqual(0,result.returncode,result.stdout+result.stderr)
