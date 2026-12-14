#!/usr/bin/env python3
"""Execute production DiagnosticJournal with real file IO and an intentionally busy disk lock."""
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
STUBS = {
    "androidx/annotation/NonNull.java": "package androidx.annotation; public @interface NonNull {}",
    "androidx/annotation/Nullable.java": "package androidx.annotation; public @interface Nullable {}",
    "android/content/Context.java": """package android.content; public class Context {
      private final java.io.File root; public Context(java.io.File r){root=r;}
      public Context getApplicationContext(){return this;}
      public java.io.File getFilesDir(){return root;}
      public java.io.File getCacheDir(){return root;} public String getPackageName(){return "fixture";}public void sendBroadcast(Intent i){} }""",
    "android/os/SystemClock.java": """package android.os; public class SystemClock {
      public static long elapsedRealtime(){return System.nanoTime()/1000000;} public static long uptimeMillis(){return elapsedRealtime();} }""",
    "android/os/Build.java": """package android.os; public class Build {
      public static String MANUFACTURER="test",MODEL="test";
      public static class VERSION { public static String RELEASE="test"; public static int SDK_INT=28;} }""",
    "dezz/status/widget/VersionGetter.java": """package dezz.status.widget; public class VersionGetter {
      public static String getAppVersionName(android.content.Context c){return "test";} }""",
    "dezz/status/widget/diagnostics/SteeringKeyDiagnostics.java": """package dezz.status.widget.diagnostics;
      public class SteeringKeyDiagnostics {public static void debugChanged(boolean b){} }""",
    "dezz/status/widget/navigation/MapStartupDiagnostics.java": """package dezz.status.widget.navigation;
      public class MapStartupDiagnostics {public static void journalChanged(boolean b){} }""",
    "dezz/status/widget/diagnostics/JournalReplay.java": r"""package dezz.status.widget.diagnostics;
      import java.io.*; import java.lang.reflect.*; import java.nio.file.*;
      import java.util.concurrent.*; import java.util.concurrent.atomic.*;
      public class JournalReplay {
        static android.content.Context context;
        static Object field(String n)throws Exception{
          Field f=DiagnosticJournal.class.getDeclaredField(n);f.setAccessible(true);return f.get(null);
        }
        static void check(boolean b){if(!b)throw new AssertionError();}
        static String exported()throws Exception{
          File f=DiagnosticJournal.copyForExport(context);check(f!=null);
          return Files.readString(f.toPath());
        }
        static void normalProducersNeverWaitForDisk()throws Exception{
          DiagnosticJournal.initializeEarly(context);
          Object disk=field("DISK_LOCK");
          synchronized(disk){
            FutureTask<Void> producer=new FutureTask<>(()->{
              DiagnosticJournal.initialize(context,true);
              DiagnosticJournal.debug("test","debug");DiagnosticJournal.info("test","info");
              DiagnosticJournal.warn("test","warn");DiagnosticJournal.error("test","error");
              DiagnosticJournal.recordEarly(DiagnosticJournal.Level.INFO,"test","early");
              DiagnosticJournal.infoAsync("test","async");
              DiagnosticJournal.setEnabled(context,false);DiagnosticJournal.setEnabled(context,true);
              DiagnosticJournal.info("test","final");return null;
            });
            Thread t=new Thread(producer);t.setDaemon(true);t.start();
            producer.get(1,TimeUnit.SECONDS);
          }
          check(exported().contains("final"));
        }
        static void queueIsBoundedAndReportsLoss()throws Exception{
          DiagnosticJournal.initialize(context,true);
          synchronized(field("DISK_LOCK")){
            for(int i=0;i<2000;i++)DiagnosticJournal.info("bounded","record-"+i);
            ThreadPoolExecutor writer=(ThreadPoolExecutor)field("ASYNC");
            check(writer.getQueue().size()<=128);
            check(((DiagnosticWriteQueue)field("WRITES")).dropped()>0);
          }
          check(exported().contains("diagnostic_queue_dropped_total="));
        }
        static void clearAndDisableFenceQueuedWrites()throws Exception{
          DiagnosticJournal.initialize(context,true);
          synchronized(field("DISK_LOCK")){
            DiagnosticJournal.info("test","must-not-survive-clear");
            DiagnosticJournal.clear();
            DiagnosticJournal.info("test","after-clear");
          }
          String text=exported();check(!text.contains("must-not-survive-clear"));
          check(text.contains("journal cleared"));check(text.contains("after-clear"));
          synchronized(field("DISK_LOCK")){
            DiagnosticJournal.info("test","must-not-survive-disable");
            DiagnosticJournal.setEnabled(context,false);
          }
          check(!exported().contains("must-not-survive-disable"));
        }
        static void bluetoothEvidenceFollowsOriginalRecordingSession()throws Exception{
          DiagnosticJournal.initialize(context,false);
          long disabled=DiagnosticJournal.recordingGeneration();
          check(disabled<0L);
          DiagnosticJournal.setEnabled(context,true);
          long first=DiagnosticJournal.recordingGeneration();
          DiagnosticJournal.clear();
          DiagnosticJournal.recordBluetoothEvidence(first,"discard-after-clear");
          long beforeDisable=DiagnosticJournal.recordingGeneration();
          DiagnosticJournal.setEnabled(context,false);
          DiagnosticJournal.setEnabled(context,true);
          DiagnosticJournal.recordBluetoothEvidence(disabled,"discard-no-consent");
          DiagnosticJournal.recordBluetoothEvidence(beforeDisable,"discard-after-disable");
          DiagnosticJournal.recordBluetoothEvidence(DiagnosticJournal.recordingGeneration(),
              "callback_id=42, native_reason=256, cause=unknown");
          String text=exported();
          check(!text.contains("discard-"));
          check(text.contains("ancs-stack") && text.contains("callback_id=42, native_reason=256"));
          String retained=Files.readString(context.getFilesDir().toPath().resolve("diagnostics/operations.log"));
          check(retained.contains("ancs-stack") && retained.contains("callback_id=42, native_reason=256"));
          check(!retained.contains("discard-"));
        }
        static void orderAndPrivacySurviveAsyncExport()throws Exception{
          DiagnosticJournal.initialize(context,true);
          DiagnosticJournal.debug("test","event-A");DiagnosticJournal.warn("test","event-B");
          DiagnosticJournal.error("test","event-C password=do-not-export-me AA:BB:CC:DD:EE:FF");
          String text=exported();check(text.indexOf("event-A")<text.indexOf("event-B"));
          check(text.indexOf("event-B")<text.indexOf("event-C"));
          check(!text.contains("do-not-export-me"));check(!text.contains("AA:BB:CC"));
        }
        static void crashStillPersistsWhenDebugDisabled()throws Exception{
          DiagnosticJournal.initialize(context,false);
          DiagnosticJournal.recordCrash(Thread.currentThread(),new RuntimeException("crash-marker"));
          check(exported().contains("crash-marker"));
        }
        static void operationHistorySurvivesNoiseAndRespectsClear()throws Exception{
          DiagnosticJournal.initialize(context,true);
          DiagnosticJournal.recordBluetoothEvidence(DiagnosticJournal.recordingGeneration(),
              "callback_id=41, trigger=connection, status=133");
          DiagnosticJournal.info("hud-lca","stage=module_context operation_id=lca-7 password=hidden-test");
          check(DiagnosticJournal.awaitPendingWrites());
          DiagnosticJournal.info("instrument-panel","wake-391 password=private-value");
          DiagnosticJournal.info("dim-subscription","new-generation");
          for(int batch=0;batch<30;batch++){
            for(int i=0;i<20;i++)DiagnosticJournal.info("noise","routine-"+"small ".repeat(650));
            check(DiagnosticJournal.awaitPendingWrites());
          }
          Path directory=context.getFilesDir().toPath().resolve("diagnostics");
          String normal=Files.readString(directory.resolve("journal.log"));
          Path pinned=directory.resolve("operations.log");
          String focused=Files.readString(pinned);
          Path panel=directory.resolve("panel.log");
          String history=Files.readString(panel);
          check(!normal.contains("wake-391") && history.contains("wake-391") && history.contains("new-generation"));
          check(!history.contains("private-value") && !history.contains("routine-") && !history.contains("callback_id=41"));
          check(!normal.contains("operation_id=lca-7"));check(focused.contains("operation_id=lca-7"));
          check(!normal.contains("callback_id=41") && focused.contains("callback_id=41, trigger=connection"));
          check(!focused.contains("hidden-test"));check(!focused.contains("routine-"));
          DiagnosticJournal.setEnabled(context,false);
          DiagnosticJournal.info("hud-lca","disabled-operation");
          DiagnosticJournal.info("instrument-panel","disabled-panel");
          check(DiagnosticJournal.awaitPendingWrites());
          check(!Files.readString(pinned).contains("disabled-operation"));
          check(!Files.readString(panel).contains("disabled-panel"));
          DiagnosticJournal.clear();check(!Files.exists(pinned) && !Files.exists(panel));
        }
        static void tornFilesAreRepairedBeforeEveryChannelAppend()throws Exception{
          DiagnosticJournal.initialize(context,true);check(DiagnosticJournal.awaitPendingWrites());
          Path directory=context.getFilesDir().toPath().resolve("diagnostics");
          String complete="1\t2\tINFO\tfixture\tsession=old, keep-me\n";
          String torn="3\t4\tINFO\tinterrupted";
          for(String name:new String[]{"journal.log","operations.log","incidents.log","anr.log"})
            Files.writeString(directory.resolve(name),complete+torn);
          DiagnosticJournal.info("launcher-navigation","new-operation");
          DiagnosticJournal.recordIncident("incident-state","new-incident");
          DiagnosticJournal.warn("external-anr","new-anr");
          check(DiagnosticJournal.awaitPendingWrites());
          for(String name:new String[]{"journal.log","operations.log","incidents.log","anr.log"}){
            String text=Files.readString(directory.resolve(name));
            check(text.startsWith(complete));check(!text.contains(torn));
            check(DiagnosticRecordFormat.malformedLines(text)==0);
          }
          check(DiagnosticJournal.queueState().contains("repaired_tails=4"));
          check(DiagnosticJournal.queueState().contains("partial_tail_bytes_discarded="+(torn.length()*4)));
          check(DiagnosticJournal.queueState().contains("tail_repair_failures=0"));
        }
        static void joinedLegacyHeadersAreSkippedAndCountedByReader()throws Exception{
          DiagnosticJournal.initialize(context,true);check(DiagnosticJournal.awaitPendingWrites());
          Path file=context.getFilesDir().toPath().resolve("diagnostics/journal.log");
          String joined="3\t4\tINFO\tinterrupted5\t6\tINFO\tnew-header\tfalse-attribution\n";
          Files.writeString(file,"1\t2\tINFO\tfixture\tvalid-before\n"+joined+
              "7\t8\tWARN\tfixture\tvalid-after\n9\t10\tINFO\tpartial");
          String text=DiagnosticJournal.tailText(100);
          check(text.contains("valid-before")&&text.contains("valid-after"));
          check(!text.contains("false-attribution")&&!text.contains("partial"));
          check(DiagnosticJournal.queueState().contains("malformed_read_observations=1"));
        }
        static void failedBoundedRepairDoesNotAppendIntoUnknownTail()throws Exception{
          DiagnosticJournal.initialize(context,true);check(DiagnosticJournal.awaitPendingWrites());
          Path file=context.getFilesDir().toPath().resolve("diagnostics/journal.log");
          String corrupt="x".repeat(70000);Files.writeString(file,corrupt);
          DiagnosticJournal.info("fixture","must-not-glue");check(DiagnosticJournal.awaitPendingWrites());
          check(Files.readString(file).equals(corrupt));
          check(DiagnosticJournal.queueState().contains("tail_repair_failures=1"));
          check(DiagnosticJournal.queueState().contains("disk_failures=1"));
        }
        public static void main(String[] a)throws Exception{
          context=new android.content.Context(new File(a[1]));
          JournalReplay.class.getDeclaredMethod(a[0]).invoke(null);
        }
      }""",
}

STUBS.update({
    "android/os/Process.java":"package android.os;public class Process {public static int myPid(){return 123;}}",
    "android/content/Intent.java": "package android.content;public class Intent{public static int FLAG_RECEIVER_REGISTERED_ONLY=1;public Intent(String s){} public Intent setPackage(String s){return this;} public Intent addFlags(int i){return this;}public Intent putExtra(String s,boolean b){return this;}public boolean getBooleanExtra(String s,boolean b){return b;}}",
    "android/content/IntentFilter.java":"package android.content;public class IntentFilter{public IntentFilter(String s){}}",
    "android/content/BroadcastReceiver.java":"package android.content;public abstract class BroadcastReceiver{public abstract void onReceive(Context c,Intent i);}",
    "androidx/core/content/ContextCompat.java":"package androidx.core.content;import android.content.*;public class ContextCompat{public static int RECEIVER_NOT_EXPORTED=1;public static void registerReceiver(Context c,BroadcastReceiver b,IntentFilter f,int flag){}}",
    "dezz/status/widget/AppProcessPolicy.java":"package dezz.status.widget;public class AppProcessPolicy{public static boolean isHudProcess(){return false;}}",
    "dezz/status/widget/diagnostics/MainThreadWatchdog.java":"package dezz.status.widget.diagnostics;public class MainThreadWatchdog{public static void setEnabled(boolean b){}}",
    "dezz/status/widget/diagnostics/CausalDiagnostics.java":'package dezz.status.widget.diagnostics;public class CausalDiagnostics{public static void debugChanged(boolean b){}public static boolean journalEvent(String a,String b){return true;}public static boolean observationScopeCurrent(String a){return true;}public static String session(){return "fixture";}public static String snapshot(){return "sample";}}',
})


class JournalAsyncTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory(prefix="natro-journal-test-")
        cls.root = Path(cls.temp.name)
        sources = []
        for name, text in STUBS.items():
            target = cls.root / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(text)
            sources.append(str(target))
        sources.extend(str(ROOT / "app/src/main/java/dezz/status/widget/diagnostics" / name) for name in (
            "DiagnosticJournal.java", "RoutineReceiptAggregation.java", "DiagnosticWriteQueue.java", "DiagnosticFileSnapshot.java",
            "CompleteJournalFile.java", "DiagnosticRecordFormat.java"))
        compiler = [shutil.which("javac")] if shutil.which("javac") else ["java", "com.sun.tools.javac.Main"]
        subprocess.run([*compiler, "-d", str(cls.root), *sources], check=True, capture_output=True)

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, name):
        with tempfile.TemporaryDirectory(prefix="natro-journal-files-") as data:
            subprocess.run(["java", "-cp", str(self.root),
                            "dezz.status.widget.diagnostics.JournalReplay", name, data],
                           check=True, timeout=15)


for case in ("normalProducersNeverWaitForDisk", "queueIsBoundedAndReportsLoss",
             "clearAndDisableFenceQueuedWrites", "bluetoothEvidenceFollowsOriginalRecordingSession",
             "orderAndPrivacySurviveAsyncExport",
             "crashStillPersistsWhenDebugDisabled", "operationHistorySurvivesNoiseAndRespectsClear",
             "tornFilesAreRepairedBeforeEveryChannelAppend", "joinedLegacyHeadersAreSkippedAndCountedByReader",
             "failedBoundedRepairDoesNotAppendIntoUnknownTail"):
    setattr(JournalAsyncTest, "test_" + case, lambda self, name=case: self.replay(name))


if __name__ == "__main__":
    unittest.main()
