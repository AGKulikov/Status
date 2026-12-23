#!/usr/bin/env python3
"""Production journal/rotation/export replay; receipt metadata is not payload equality."""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile
import unittest
from tools.tests.test_journal_async import STUBS, ROOT

HARNESS = r'''package dezz.status.widget.diagnostics;
import java.io.*;import java.lang.reflect.*;import java.nio.file.*;import java.util.*;
import java.util.concurrent.*;import java.util.regex.*;
public class RetentionReplay {
 static android.content.Context context;
 static final String PREFIX="service:BROADCAST_RECEIVED ";
 static String receipt(int family){
  String receiver=family==1?"MediaInfoBroadcastReceiver":"YandexNavigationReceiver";
  String action=new String[]{"TRAFFIC_LIGHT_UPDATE","MEDIA_INFO_UPDATE","NAVIGATION_UPDATE"}[family];
  return PREFIX+"{\"receiver\":\"dezz.status.widget.launcher."+receiver+"\",\"action\":\"plus.monjaro."+action+"\"}";
 }
 static void check(boolean yes,String detail){if(!yes)throw new AssertionError(detail);}
 static Object field(String name)throws Exception{Field f=DiagnosticJournal.class.getDeclaredField(name);f.setAccessible(true);return f.get(null);}
 static void start(){DiagnosticJournal.initialize(context,true);}
 static void clock(long now){android.os.SystemClock.now=now;}
 static void info(int family,long at){clock(at);DiagnosticJournal.recordEarly(DiagnosticJournal.Level.INFO,"lifecycle",receipt(family));}
 static String text()throws Exception{
  File file=DiagnosticJournal.copyForExport(context);check(file!=null,"export exists");return Files.readString(file.toPath());
 }
 static String journal()throws Exception{return Files.readString(context.getFilesDir().toPath().resolve("diagnostics/journal.log"));}
 static long repeats(String text){Matcher m=Pattern.compile("(?:^|, )repeat_count=(\\d+)").matcher(text);long n=0;while(m.find())n+=Long.parseLong(m.group(1));return n;}
 static int count(String text,String needle){int n=0,at=0;while((at=text.indexOf(needle,at))>=0){n++;at+=needle.length();}return n;}
 static long counter(String key){Matcher m=Pattern.compile("(?:^|, )"+key+"=(\\d+)").matcher(DiagnosticJournal.queueState());check(m.find(),key);return Long.parseLong(m.group(1));}
 static void firstLastPeriodAndExport()throws Exception{
  start();info(0,1000);check(DiagnosticJournal.awaitPendingWrites(),"first flush");
  // First export closes the first window. The next first receipt remains immediate.
  info(0,1100);info(0,1200);info(0,1500);
  check(counter("receipt_pending")==2,"pending two");clock(31100);DiagnosticJournal.info("fixture","period-boundary");
  check(DiagnosticJournal.awaitPendingWrites(),"period flush");String out=journal();
  check(count(out,PREFIX)==2,"first records");check(repeats(out)==2,"exact repeated receipts");
  check(out.contains("first_repeat_elapsed_ms=1200")&&out.contains("last_repeat_elapsed_ms=1500"),"original event clocks");
  check(out.contains("reason=period")&&out.contains("payload_equality=unknown"),"period semantics");
  info(1,32000);info(1,32010);String exported=text();
  check(repeats(exported)==3,"export drains final repeat");check(counter("receipt_pending")==0,"pending drained");
  check(repeats(text())==3,"repeat export does not double count");
  check(out.contains("first_record_counted=false")&&out.contains("flush_time_is_not_event_time=true"),"count/time meaning");
 }
 static void unknownMetadataErrorsAndCausalPass()throws Exception{
  start();info(1,1000);info(1,1001);
  String[] unknown={receipt(1)+" extra=changed",receipt(1).replace("MediaInfoBroadcastReceiver","OtherReceiver"),
   receipt(1).replace("MEDIA_INFO_UPDATE","OTHER_UPDATE"),receipt(1).replace("{\"receiver\"","{ \"receiver\""),
   PREFIX+"{bad-json}","service:ON_START_COMMAND {\"component\":\"fixture\"}"};
  for(String value:unknown)DiagnosticJournal.info("lifecycle",value);
  DiagnosticJournal.warn("lifecycle",receipt(1));DiagnosticJournal.error("lifecycle",receipt(1));
  DiagnosticJournal.info("causal","trace=first root=first parent=none stage=queued");
  DiagnosticJournal.info("causal","trace=first root=first parent=none stage=failed reason=timeout");
  String out=text();check(repeats(out)==1,"only exact INFO repeated");
  check(out.contains("reason=severity"),"error drains pre-error context");
  for(String value:unknown)check(out.contains(value),"unknown metadata passed: "+value);
  check(count(out,PREFIX)==8,"three ordinary exact/level records plus five unknown receipts");
  check(out.contains("stage=queued")&&out.contains("stage=failed reason=timeout"),"causal sequence retained");
 }
 static void clearDisableAndClockReset()throws Exception{
  start();info(0,1000);info(0,1001);DiagnosticJournal.clear();
  check(counter("receipt_pending")==0&&counter("receipt_discarded_pending")==1,"clear pending accounted");
  info(1,2000);info(1,2001);DiagnosticJournal.setEnabled(context,false);
  DiagnosticJournal.setEnabled(context,true);info(2,3000);info(2,3010);info(2,2900);
  String out=text();check(counter("receipt_discarded_pending")==2,"disabled pending accounted");
  check(counter("receipt_clock_resets")==1,"one active clock reset");
  check(out.contains("reason=clock_reset")&&out.contains("last_repeat_elapsed_ms=3010"),"backward clock marked");
  check(!out.contains("family=traffic_light")&&!out.contains("family=media_info"),"old summaries never resurrected");
  check(repeats(out)==1,"only current generation repeated");
 }
 static void producerDoesNotWaitForDiskAndCountsAreBounded()throws Exception{
  start();check(DiagnosticJournal.awaitPendingWrites(),"initial flush");
  synchronized(field("DISK_LOCK")){
   FutureTask<Void> producer=new FutureTask<>(()->{for(int i=0;i<10000;i++)info(i%3,1000+i);return null;});
   Thread t=new Thread(producer);t.setDaemon(true);t.start();producer.get(1,TimeUnit.SECONDS);
   check(counter("receipt_pending")==9997,"bounded RAM count");
   check(DiagnosticJournal.queueState().contains("receipt_slots=3"),"fixed slots");
   check(counter("ordinary_dropped")==0,"receipt load does not flood writer");
  }
  String out=text();check(count(out,PREFIX)==3&&repeats(out)==9997,"all10000 receipts accounted");
  check(counter("receipt_pending")==0,"export drained");
 }
 static void systemProcessSurvivesActualRotation()throws Exception{
  start();DiagnosticJournal.info("system-process","event=process_died package=fixture pid=123");
  check(DiagnosticJournal.awaitPendingWrites(),"lifecycle flush");
  for(int batch=0;batch<30;batch++){
   for(int i=0;i<20;i++)DiagnosticJournal.info("noise","routine "+"small ".repeat(650));
   check(DiagnosticJournal.awaitPendingWrites(),"noise flush");
  }
  String out=journal();Path operations=context.getFilesDir().toPath().resolve("diagnostics/operations.log");
  check(!out.contains("event=process_died"),"actual main rotation occurred");
  check(Files.readString(operations).contains("event=process_died"),"lifecycle retained separately");
  check(!Files.readString(operations).contains("routine "),"noise not promoted");
  DiagnosticJournal.clear();check(DiagnosticJournal.awaitPendingWrites(),"clear flush");
  check(!Files.readString(operations).contains("event=process_died"),"clear removes protected event");
 }
 static String gap(String phase,String reason,long duration){
  return "maneuver-gap phase="+phase+", status=NOT_ON_ROUTE, reason="+reason
   +", epoch=7, gap_ms="+duration+", separation_dm=123, progress_age_ms=-1";
 }
 static String pinned()throws Exception{
  check(DiagnosticJournal.awaitPendingWrites(),"pin flush");
  return Files.readString(context.getFilesDir().toPath().resolve("diagnostics/operations.log"));
 }
 static void lanesPrivacyOrderAndBudgets()throws Exception{
  start();
  String choice=ru.natro.navigation.GapTrace.lane();
  check(choice.equals("maneuver-lanes count=2, choice=other, factory=lanes, meters=300"), "producer");
  for(String bad:new String[]{choice+", street=private_payload",choice.replace("other","private_payload"),
          choice.replace("=300","=801"),choice.replace("count=2","count=1000")})
      DiagnosticJournal.info("navigation-runtime",bad);
  String turn="turn-target profile=hudMap, viewport=728x190, clip=bounded; source_current; "
       +"presentation=route; placement=none; sign=lanes; side_mask_x=0; prepared_room_ms=350; meters=300; geometry=private_payload";
  DiagnosticJournal.info("navigation-runtime",turn.replace("presentation=route","presentation=loading"));
  for(int i=0;i<10;i++){
   DiagnosticJournal.info("navigation-runtime",choice);
   DiagnosticJournal.info("navigation-runtime",turn);
  }
  DiagnosticJournal.info("navigation-runtime",turn.replace("hudMap","clusterMap"));
  DiagnosticJournal.info("navigation-runtime",gap("start","position",0));
  String out=pinned();
  check(!out.contains("private_payload") && !out.contains("geometry=") && !out.contains("identity"),"privacy");
  check(count(out,"maneuver-lanes")==8 && count(journal(),"maneuver-lanes")==10,"choice validation");
  check(count(out,"maneuver-placement target=HUD, sign=lanes, meters=300")==8,"hud budget");
  check(count(out,"maneuver-placement target=CLUSTER, sign=lanes, meters=300")==1,"cluster budget");
  check(out.contains("maneuver-gap phase=start"),"gap protected");
  clock(61000); DiagnosticJournal.info("navigation-runtime",choice);
  check(count(pinned(),"maneuver-lanes")==9,"budget reset");
 }
 static void maneuverGapSurvivesOrdinaryRotation()throws Exception{
  start();
  String[] trace=ru.natro.navigation.GapTrace.run();
  String begin=trace[0]+", timer_read=false, sample_to_decision_ms=0";
  String end=trace[2]+", timer_read=true, sample_to_decision_ms=12";
  check(begin.contains("phase=start")&&trace[1].contains("phase=open")&&end.contains("gap_ms=18714"),"producer fixture");
  DiagnosticJournal.info("navigation-runtime",begin);
  DiagnosticJournal.info("navigation-runtime","map-interval profile=hudMap");
  DiagnosticJournal.info("maneuver-consumer","target=HUD stage=VISIBILITY reason=NAVIGATION_UNAVAILABLE");
  clock(4000);DiagnosticJournal.info("navigation-runtime",trace[1]);
  clock(19714);DiagnosticJournal.info("navigation-runtime",end);
  check(pinned().contains(begin)&&journal().contains(end),"primary and durable copies");
  for(int i=0;i<20;i++){
   for(int j=0;j<10;j++)DiagnosticJournal.info("navigation-runtime","geometry "+"telemetry ".repeat(1000));
   writerBarrier();
  }
  String out=pinned();check(!journal().contains(begin),"ordinary log rotated");
  check(out.contains(begin)&&out.contains(end)&&out.contains("phase=open"),"gap endpoints retained");
  check(out.contains("target=HUD stage=VISIBILITY"),"existing causal record retained");
  check(!out.contains("geometry")&&!out.contains("map-interval"),"routine navigation is not pinned");
  DiagnosticJournal.clear();check(!pinned().contains(begin),"clear removed gap records");
 }
 static void maneuverGapPrivacyAndBudgets()throws Exception{
  start();
  String valid=gap("start","position",0);
  String[] invalid={valid+", street=fixture",valid.replace("position","fixture"),
   valid.replace("position","position\nfixture"),valid.replace("epoch=7","epoch=9223372036854775808"),
   valid.replace("epoch=7","epoch=-1"),valid.replace("gap_ms=0","gap_ms=-1"),
   valid.replace("dm=123","dm=100000"),valid.replace("age_ms=-1","age_ms=10000000"),
   valid.replace("NOT_ON_ROUTE","OTHER_PLACE"),valid.replace("start","private"),
   valid+" ".repeat(256),valid.replace("epoch=7","epoch=0000007"),
   valid+", timer_read=true",valid+", sample_to_decision_ms=3",
   valid+", timer_read=yes, sample_to_decision_ms=3",
   valid+", timer_read=false, sample_to_decision_ms=003",
   valid+", timer_read=false, sample_to_decision_ms=10000000",
   valid+", timer_read=true, sample_to_decision_ms=-1",
   valid+", timer_read=true, sample_to_decision_ms=2, street=private_payload"};
  for(String row:invalid)DiagnosticJournal.info("navigation-runtime",row);
  check(!pinned().contains("maneuver-gap")&&!journal().contains("maneuver-gap"),"reject malformed in both tails");
  check(counter("maneuver_gap_rejected")==invalid.length,"malformed counted");
  String longest=gap("start","reconfirmed_after_loss",Long.MAX_VALUE)
      .replace("epoch=7","epoch="+Long.MAX_VALUE).replace("NOT_ON_ROUTE","ROUTE_FINISHED")
      .replace("dm=123","dm=99999").replace("age_ms=-1","age_ms=9999999")
      +", timer_read=false, sample_to_decision_ms=9999999";
  DiagnosticJournal.info("navigation-runtime",longest);
  check(pinned().contains(longest)&&journal().contains(longest),"largest bounded source diagnostics");
  for(int i=0;i<50;i++)DiagnosticJournal.info("navigation-runtime",gap("change","route_changed",i));
  DiagnosticJournal.info("navigation-runtime",valid);
  DiagnosticJournal.info("navigation-runtime",gap("open","route_lost",3000));
  DiagnosticJournal.info("navigation-runtime",gap("end","matched",18714));
  String out=pinned();check(count(out,"phase=change")==8,"bounded pinned changes");
  check(count(journal(),"phase=change")==50&&counter("maneuver_gap_not_pinned")==42,"ordinary evidence kept");
  check(out.contains(valid)&&out.contains("phase=end")&&out.contains("phase=open"),"phase reserves isolated");
  clock(61000);DiagnosticJournal.info("navigation-runtime",gap("change","distance",100));
  check(pinned().contains("reason=distance"),"minute budget replenished");
  DiagnosticJournal.setEnabled(context,false);
  DiagnosticJournal.info("navigation-runtime",gap("end","absent",2000));
  DiagnosticJournal.setEnabled(context,true);
  check(!pinned().contains("reason=absent")&&!journal().contains("reason=absent"),"disabled gap ignored");
  for(int i=0;i<8;i++)DiagnosticJournal.info("navigation-runtime",gap("change","direction",i));
  check(count(pinned(),"reason=direction")==8,"fresh opt-in gets own budget");
  DiagnosticJournal.clear();DiagnosticJournal.info("navigation-runtime",gap("change","unavailable",3));
  check(count(pinned(),"phase=change")==1,"clear starts fresh budget");
 }
 static void fieldVolumePreservesAllOtherRecords()throws Exception{
  start();int[] counts={1118,589,71};int emitted=0;
  // Recorded FIELD380 family volumes, safe synthetic contents; all causal/other rows remain.
  for(int i=0;i<1118;i++){
   long at=1000+i*227L;clock(at);
   for(int family=0;family<3;family++)if(i<counts[family]){info(family,at);emitted++;}
   if(i<1018)DiagnosticJournal.info("causal","trace=fixture/"+i+", root=fixture/"+i+", parent=none, stage=kept "+"detail ".repeat(15));
   if(i<4)DiagnosticJournal.info("lifecycle","service:STATE_CHANGED {\"id\":"+i+"}");
   if(i<854)DiagnosticJournal.info("fixture-state","unchanged-policy-index="+i+" "+"value ".repeat(15));
   // Drain the writer without forcing aggregate windows closed.
   if(i%20==0)writerBarrier();
  }
  String out=text();check(emitted==1778,"field receipt count");
  check(count(out,PREFIX)+repeats(out)==1778,"all receipt observations counted");
  check(count(out,"stage=kept")==1018,"every causal record");
  check(count(out,"service:STATE_CHANGED")==4,"every lifecycle transition");
  check(count(out,"unchanged-policy-index=")==854,"all other components");
  check(counter("ordinary_dropped")==0&&counter("critical_dropped")==0,"no writer loss");
  check(count(out,PREFIX)<30&&count(out,"\tjournal-receipts\t")<30,"bounded record volume");
 }
 static void writerBarrier()throws Exception{
  CountDownLatch done=new CountDownLatch(1);
  ((DiagnosticWriteQueue)field("WRITES")).submit(true,done::countDown);
  check(done.await(2,TimeUnit.SECONDS),"writer drained");
 }
 static void sprutOriginAndSecretExport()throws Exception{
  start();Class<?> type=Class.forName("dezz.status.widget.sprut.SprutStartupTrace");
  Constructor<?> ctor=type.getDeclaredConstructor();ctor.setAccessible(true);Object trace=ctor.newInstance();
  Method configured=type.getDeclaredMethod("configured",long.class,long.class);configured.setAccessible(true);configured.invoke(trace,1L,1000L);
  Method attempt=type.getDeclaredMethod("attempt",long.class,long.class,long.class);attempt.setAccessible(true);attempt.invoke(trace,1L,2L,1050L);
  Method online=type.getDeclaredMethod("online",long.class,long.class,long.class);online.setAccessible(true);
  DiagnosticJournal.info("spruthub.recovery","online"+online.invoke(trace,1L,2L,2000L));
  String secret="AbCdEf0123456789".repeat(5);
  DiagnosticJournal.warn("fixture","password=private-secret token=private-token "+secret+" AA:BB:CC:DD:EE:FF");
  String out=text();check(out.contains("timing_origin=configuration"),"origin survives actual logger/export");
  check(out.contains("since_configuration_ms=1000")&&out.contains("since_first_connect_ms=950"),"timing origin unchanged");
  check(!out.contains("private-secret")&&!out.contains("private-token")&&!out.contains(secret)&&!out.contains("AA:BB:CC"),"credentials still redacted");
 }
 static void replayFile(String input)throws Exception{
  start();Method enqueue=DiagnosticJournal.class.getDeclaredMethod("enqueueLocked",DiagnosticJournal.Level.class,String.class,String.class,long.class,long.class);enqueue.setAccessible(true);
  int count=0;for(String line:Files.readAllLines(Path.of(input))){String[] f=line.split("\t",5);if(f.length!=5)continue;
   long wall=Long.parseLong(f[0]),elapsed=Long.parseLong(f[1]);clock(elapsed);
   String message=f[4].replaceFirst("^session=[^,]+, ","");
   synchronized(field("LOCK")){enqueue.invoke(null,DiagnosticJournal.Level.valueOf(f[2]),f[3],message,wall,elapsed);}
   if(++count%20==0)writerBarrier();
  }
  check(DiagnosticJournal.awaitPendingWrites(),"replay flush");
  System.out.println("input_records="+count+", retained_bytes="+Files.size(context.getFilesDir().toPath().resolve("diagnostics/journal.log"))+", "+DiagnosticJournal.queueState());
 }
 public static void main(String[] args)throws Exception{
  context=new android.content.Context(new File(args[1]));
  if(args[0].equals("replayFile"))replayFile(args[2]);else RetentionReplay.class.getDeclaredMethod(args[0]).invoke(null);
 }
}'''


class JournalRetentionTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory(prefix="natro-retention-test-")
        cls.root = Path(cls.temp.name)
        stubs = dict(STUBS)
        stubs.pop("dezz/status/widget/diagnostics/JournalReplay.java")
        stubs["android/os/SystemClock.java"] = "package android.os;public class SystemClock{public static volatile long now=1000;public static long elapsedRealtime(){return now;}public static long uptimeMillis(){return now;}}"
        stubs["dezz/status/widget/diagnostics/RetentionReplay.java"] = HARNESS
        stubs["ru/natro/navigation/GapTrace.java"] = """package ru.natro.navigation;
public class GapTrace {
 public static String lane(){
  LaneReport r=new LaneReport();
  String row=r.observe(1000,"private_identity",300,2,"other","map_lanes");
  if (!r.observe(1500,"private_identity",280,2,"other","map_lanes").isEmpty()
    || r.observe(1600,"private_identity",275,1,"nearest","map_lanes").isEmpty()
    || r.observe(2000,"different_identity",275,1,"nearest","map_lanes").isEmpty())throw new AssertionError("transitions");
  return row;
 }
 public static String[] run(){
  ManeuverGapReporter r=new ManeuverGapReporter();
  r.setEnabled(true);
  return new String[]{
   r.observe(1000,7,true,false,false,"NOT_ON_ROUTE","position",12.3,-1),
   r.observe(4000,7,true,false,false,"NOT_ON_ROUTE","position",12.3,-1),
   r.observe(19714,7,true,true,true,"ON_ROUTE","matched",0.1,10)};
 }
}"""
        sources = [str(ROOT / "navigator-mod/src/main/java/ru/natro/navigation" / name)
                   for name in ("ManeuverGapReporter.java", "LaneReport.java")]
        for name, content in stubs.items():
            target = cls.root / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(content)
            sources.append(str(target))
        source_root = Path(os.environ.get("NATRO_JOURNAL_SOURCE_ROOT", ROOT))
        for name in ("DiagnosticJournal.java", "RoutineReceiptAggregation.java", "DiagnosticWriteQueue.java",
                     "DiagnosticFileSnapshot.java", "CompleteJournalFile.java", "DiagnosticRecordFormat.java"):
            path = source_root / "app/src/main/java/dezz/status/widget/diagnostics" / name
            if not path.exists():
                path = ROOT / "app/src/main/java/dezz/status/widget/diagnostics" / name
            sources.append(str(path))
        sources.append(str(source_root / "app/src/main/java/dezz/status/widget/sprut/SprutStartupTrace.java"))
        compiler = [shutil.which("javac")] if shutil.which("javac") else ["java", "com.sun.tools.javac.Main"]
        result = subprocess.run([*compiler, "-d", str(cls.root), *sources], capture_output=True, text=True)
        if result.returncode:
            raise AssertionError(result.stderr)

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, method):
        with tempfile.TemporaryDirectory(prefix="natro-retention-files-") as data:
            result = subprocess.run(["java", "-cp", str(self.root),
                                     "dezz.status.widget.diagnostics.RetentionReplay", method, data],
                                    capture_output=True, text=True, timeout=20)
            self.assertEqual(0, result.returncode, result.stderr)


for case in ("firstLastPeriodAndExport", "unknownMetadataErrorsAndCausalPass",
             "clearDisableAndClockReset", "producerDoesNotWaitForDiskAndCountsAreBounded",
             "systemProcessSurvivesActualRotation", "fieldVolumePreservesAllOtherRecords",
             "maneuverGapSurvivesOrdinaryRotation", "maneuverGapPrivacyAndBudgets",
             "lanesPrivacyOrderAndBudgets", "sprutOriginAndSecretExport"):
    setattr(JournalRetentionTest, "test_" + case, lambda self, name=case: self.replay(name))

if __name__ == "__main__":
    unittest.main()
