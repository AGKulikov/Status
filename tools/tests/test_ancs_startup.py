"""Execute the production package-replacement gate across synthetic process deaths.

Only Android clocks/metadata/persistence and the diagnostic sink are fixtures. The complete
production gate and bounded trace are compiled unchanged; no timing decision is copied.
"""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]


class AncsStartupReplay(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory(prefix="natro-ancs-startup-")
        cls.path = Path(cls.temp.name)
        sources = {
            "androidx/annotation/NonNull.java": "package androidx.annotation; public @interface NonNull {}",
            "android/os/SystemClock.java": "package android.os; public class SystemClock { public static long now=448346L; public static long elapsedRealtime(){return now;} }",
            "android/os/Process.java": """package android.os; public class Process {
 public static long started=-1; public static boolean unavailable;
 public static long getStartElapsedRealtime(){if(unavailable)throw new IllegalStateException();return started;}
}""",
            "android/content/ContentResolver.java": "package android.content; public class ContentResolver { public int boot=9,calls; }",
            "android/content/pm/PackageInfo.java": "package android.content.pm; public class PackageInfo {public long firstInstallTime=1,lastUpdateTime=System.currentTimeMillis()-100;}",
            "android/content/pm/PackageManager.java": """package android.content.pm;
public class PackageManager {public PackageInfo info=new PackageInfo();public boolean fail;public int calls;
 public PackageInfo getPackageInfo(String p,int f)throws NameNotFoundException {calls++;if(fail)throw new NameNotFoundException();return info;}
 public static class NameNotFoundException extends Exception {}}
""",
            "android/content/SharedPreferences.java": """package android.content;
import java.util.*;
public class SharedPreferences {
 public final Map<String,Object> data=new HashMap<>(); public boolean failRead,failWrite,dropWrite; public int reads;
 public long getLong(String key,long fallback){reads++;if(failRead)throw new IllegalStateException();return (Long)data.getOrDefault(key,fallback);}
 public int getInt(String key,int fallback){reads++;if(failRead)throw new IllegalStateException();return (Integer)data.getOrDefault(key,fallback);}
 public Editor edit(){return new Editor();}
 public class Editor {Map<String,Object> pending=new HashMap<>();
  public Editor putLong(String key,long value){pending.put(key,value);return this;}
  public Editor putInt(String key,int value){pending.put(key,value);return this;}
  public void apply(){if(failWrite)throw new IllegalStateException();if(!dropWrite)data.putAll(pending);}}
}
""",
            "android/content/Context.java": """package android.content;
public class Context {
 public static final int MODE_PRIVATE=0; public SharedPreferences prefs=new SharedPreferences();
 public android.content.pm.PackageManager pm=new android.content.pm.PackageManager();
 public ContentResolver resolver=new ContentResolver();
 public Context getApplicationContext(){return this;} public Context createDeviceProtectedStorageContext(){return this;}
 public String getPackageName(){return "test.app";} public android.content.pm.PackageManager getPackageManager(){return pm;}
 public ContentResolver getContentResolver(){return resolver;}
}
""",
            "android/provider/Settings.java": """package android.provider;
public class Settings {public static class Global {public static final String BOOT_COUNT="boot_count";
 public static int getInt(android.content.ContentResolver resolver,String key,int fallback){resolver.calls++;return resolver.boot;}}}
""",
            "dezz/status/widget/backup/BackupPreferences.java": """package dezz.status.widget.backup;
public class BackupPreferences {public static android.content.SharedPreferences open(android.content.Context c,String n,int m){return c.prefs;}}
""",
            "dezz/status/widget/phone/PhoneConnectionJournal.java": """package dezz.status.widget.phone;
public class PhoneConnectionJournal {public static boolean fail; public static void append(String component,String record){if(fail)throw new IllegalStateException();}}
""",
            "dezz/status/widget/phone/StartupReplay.java": r'''package dezz.status.widget.phone;
import android.content.Context;
import android.os.SystemClock;
import java.lang.reflect.Field;
public class StartupReplay {
 static void eq(long expected,long actual){if(expected!=actual)throw new AssertionError("expected="+expected+",actual="+actual);}
 static void yes(boolean value){if(!value)throw new AssertionError();}
 static void set(String name,Object value)throws Exception {Field f=PackageReplaceBleRecoveryGate.class.getDeclaredField(name);f.setAccessible(true);f.set(null,value);}
 static void processDeath()throws Exception {set("inProcessMarkElapsed",Long.MIN_VALUE);set("packageChecked",false);set("packageUpdated",-1L);set("bootCount",-1);set("recentPackageReplacement",false);set("packageProbeFailed",false);set("resolvedReceiverMark",Long.MIN_VALUE);
  for(String name:new String[]{"RECEIVER_MARK","REPLACED_AT"}){
   Field f=PackageReplaceBleRecoveryGate.class.getDeclaredField(name);f.setAccessible(true);
   ((java.util.concurrent.atomic.AtomicLong)f.get(null)).set(Long.MIN_VALUE);
  }}
 public static void main(String[] args)throws Exception {
  Context c=new Context();String scenario=args[0];
  if(scenario.equals("replacement_claim")){
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   yes(!PackageReplaceBleRecoveryGate.claimRecentReplacement());
   SystemClock.now+=5000;PackageReplaceBleRecoveryGate.mark(c);
   eq(3000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   yes(PackageReplaceBleRecoveryGate.claimRecentReplacement());
   PackageReplaceBleRecoveryGate.mark(c);
   yes(!PackageReplaceBleRecoveryGate.claimRecentReplacement());
   processDeath();yes(!PackageReplaceBleRecoveryGate.claimRecentReplacement());
   PackageReplaceBleRecoveryGate.mark(c);SystemClock.now+=60001;
   yes(!PackageReplaceBleRecoveryGate.claimRecentReplacement());
   PackageReplaceBleRecoveryGate.mark(c);yes(!PackageReplaceBleRecoveryGate.claimRecentReplacement());
   processDeath();PackageReplaceBleRecoveryGate.mark(c);
   SystemClock.now-=1000;yes(!PackageReplaceBleRecoveryGate.claimRecentReplacement());
  }else if(scenario.equals("two_processes")){
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   SystemClock.now=453049;processDeath();PackageReplaceBleRecoveryGate.mark(c);
   eq(3297,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   SystemClock.now+=578;eq(2719,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   PackageReplaceBleRecoveryGate.mark(c);eq(2719,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   SystemClock.now=456346;eq(0,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
  }else if(scenario.equals("receiver_boundary")){
   PackageReplaceBleRecoveryGate.mark(c);eq(0,c.pm.calls);eq(0,c.resolver.calls);eq(0,c.prefs.reads);
   SystemClock.now+=5000;eq(3000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   eq(1,c.pm.calls);eq(1,c.resolver.calls);int reads=c.prefs.reads;
   PackageReplaceBleRecoveryGate.mark(c);eq(3000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));eq(reads,c.prefs.reads);
   // Receiver-only process death before identity persistence loses reuse safely.
   processDeath();c.prefs.data.clear();PackageReplaceBleRecoveryGate.mark(c);SystemClock.now+=1000;processDeath();
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
  }else if(scenario.equals("field394_crossing")){
   for(int variant=0;variant<11;variant++){
    processDeath();c=new Context();SystemClock.now=665365L;
    android.os.Process.unavailable=false;android.os.Process.started=-1;
    eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
    processDeath();
    // The old archive has application and receiver markers but not the OS start.
    // Replay both sides of the actual first deadline at 673365.
    android.os.Process.started=673364;
    if(variant==1)android.os.Process.started=673365;
    if(variant==2)android.os.Process.started=673504;
    if(variant==3)android.os.Process.started=0;
    if(variant==4)android.os.Process.started=673950;
    if(variant==5)android.os.Process.started=665364;
    if(variant==6)android.os.Process.unavailable=true;
    if(variant==7)c.resolver.boot++;
    if(variant==8)c.pm.info.lastUpdateTime++;
    SystemClock.now=variant==10?681364:673949;
    if(variant!=9)PackageReplaceBleRecoveryGate.mark(c);
    SystemClock.now+=819;
    eq(variant==0?0:variant==9?8000:7181,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
    yes(PackageReplaceBleRecoveryGate.claimRecentReplacement()==(variant!=9));
   }
  }else if(scenario.equals("expired")){
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));SystemClock.now+=8000;processDeath();
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
  }else if(scenario.equals("boot_or_install")){
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));SystemClock.now+=2000;c.resolver.boot++;processDeath();
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));SystemClock.now+=2000;c.pm.info.lastUpdateTime++;processDeath();
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));SystemClock.now-=1000;processDeath();
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
  }else if(scenario.equals("unknown_identity")){
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));SystemClock.now+=2000;c.resolver.boot=-1;processDeath();
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));SystemClock.now+=2000;c.pm.fail=true;processDeath();
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
  }else if(scenario.equals("legacy_or_lost_write")){
   c.prefs.data.put("markElapsed",SystemClock.now-4000);eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   c.prefs.data.clear();c.prefs.dropWrite=true;processDeath();eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   SystemClock.now+=4000;processDeath();eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
  }else if(scenario.equals("unreadable_or_failed_write")){
   c.prefs.failRead=true;c.prefs.failWrite=true;eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   SystemClock.now+=4000;eq(4000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   processDeath();eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
  }else if(scenario.equals("failed_write_with_previous_checkpoint")){
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));SystemClock.now+=2000;processDeath();c.prefs.failWrite=true;
   eq(6000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));SystemClock.now+=2000;processDeath();
   eq(4000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));SystemClock.now+=4000;processDeath();
   eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
  }else if(scenario.equals("ordinary_boot_and_late_broadcast")){
   c.pm.info.lastUpdateTime=1;eq(0,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   PackageReplaceBleRecoveryGate.mark(c);eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   SystemClock.now+=5000;PackageReplaceBleRecoveryGate.mark(c);eq(3000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   SystemClock.now+=3000;PackageReplaceBleRecoveryGate.mark(c);eq(0,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
  }else if(scenario.equals("trace")){
   AncsStartupTrace trace=new AncsStartupTrace();trace.startAt(100);
   yes(trace.record(AncsStartupTrace.Event.APPLICATION_CREATED,900,100,0,0).contains("since_process_marker_ms=800"));
   String row=trace.record(AncsStartupTrace.Event.SESSION_STARTED,8132,120,8000,2);
   yes(row.contains("planned_delay_ms=8000")&&row.contains("lateness_ms=12")&&row.contains("since_process_marker_ms=8032"));
   for(int i=2;i<96;i++)yes(trace.record(AncsStartupTrace.Event.RECEIVER_QUEUED,8200+i,-1,0,0)!=null);
   yes(trace.record(AncsStartupTrace.Event.ROUTE_READY,9000,-1,0,2).contains("reason=event_budget"));
   yes(trace.record(AncsStartupTrace.Event.ROUTE_READY,9001,-1,0,2)==null);
   AncsStartupTrace aged=new AncsStartupTrace();aged.record(AncsStartupTrace.Event.APPLICATION_CREATED,0,-1,0,0);
   yes(aged.record(AncsStartupTrace.Event.ROUTE_READY,120001,-1,0,2).contains("reason=time_window"));
   PhoneConnectionJournal.fail=true;AncsStartupDiagnostics.mark(AncsStartupTrace.Event.SESSION_STARTED);
   PackageReplaceBleRecoveryGate.mark(c);eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
   processDeath();c.pm.fail=true;eq(8000,PackageReplaceBleRecoveryGate.remainingQuietMillis(c));
  }else throw new AssertionError("unknown scenario");
 }
}''',
        }
        paths = []
        for name, text in sources.items():
            p = cls.path / name
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(text)
            paths.append(str(p))
        production = ROOT / "app/src/main/java/dezz/status/widget/phone"
        paths.extend(str(production / name) for name in (
            "PackageReplaceBleRecoveryGate.java", "AncsStartupTrace.java", "AncsStartupDiagnostics.java"))
        subprocess.run(["java", "com.sun.tools.javac.Main", "-d", str(cls.path), *paths],
                       check=True, capture_output=True, text=True)

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def run_scenario(self, name):
        result = subprocess.run(["java", "-cp", str(self.path),
                                 "dezz.status.widget.phone.StartupReplay", name],
                                capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)

    def test_field_two_process_sequence_preserves_original_eight_seconds(self):
        self.run_scenario("two_processes")

    def test_expired_window_does_not_prove_no_previous_gatt_owner(self):
        self.run_scenario("expired")

    def test_field394_broadcast_crossing_needs_proven_start_inside_closed_gate(self):
        self.run_scenario("field394_crossing")

    def test_receiver_boundary_has_no_ipc_or_storage_and_worker_uses_original_time(self):
        self.run_scenario("receiver_boundary")

    def test_different_boot_install_and_regressing_clock_wait_fully(self):
        self.run_scenario("boot_or_install")

    def test_missing_boot_or_package_identity_cannot_shorten_barrier(self):
        self.run_scenario("unknown_identity")

    def test_legacy_checkpoint_and_lost_async_write_wait_fully(self):
        self.run_scenario("legacy_or_lost_write")

    def test_storage_failure_preserves_in_process_delay(self):
        self.run_scenario("unreadable_or_failed_write")

    def test_failed_apply_can_only_reuse_a_still_closed_previous_checkpoint(self):
        self.run_scenario("failed_write_with_previous_checkpoint")

    def test_ordinary_boot_and_duplicate_broadcast_policy_is_preserved(self):
        self.run_scenario("ordinary_boot_and_late_broadcast")

    def test_replacement_claim_is_explicit_recent_and_once_per_process(self):
        self.run_scenario("replacement_claim")

    def test_timing_bounds_and_sink_failure_do_not_control_startup(self):
        self.run_scenario("trace")
