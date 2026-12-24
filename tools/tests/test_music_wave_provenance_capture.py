"""Exercise production native log ingestion and summary; platform/log sinks are finite stubs."""
import pathlib
import shutil
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
STUBS = {
    "android/os/SystemClock.java": """package android.os; public class SystemClock {
        public static volatile long now=10000; public static long elapsedRealtime(){return now;}
        public static long uptimeMillis(){return now;} }""",
    "android/content/Context.java": """package android.content; public class Context {
        public final android.net.ConnectivityManager cm = new android.net.ConnectivityManager();
        public <T> T getSystemService(Class<T> type){ return type.cast(cm); }
        public Context getApplicationContext(){return this;} public int checkSelfPermission(String p){return 0;} }""",
    "android/net/Network.java": "package android.net; public class Network {}",
    "android/net/NetworkCapabilities.java": """package android.net; public class NetworkCapabilities {
        public static final int TRANSPORT_WIFI=1,TRANSPORT_ETHERNET=3,TRANSPORT_CELLULAR=0,TRANSPORT_VPN=4;
        public static final int NET_CAPABILITY_INTERNET=12,NET_CAPABILITY_VALIDATED=16,NET_CAPABILITY_CAPTIVE_PORTAL=17;
        public volatile int route=TRANSPORT_ETHERNET;
        public boolean hasCapability(int cap){return cap!=NET_CAPABILITY_CAPTIVE_PORTAL;}
        public boolean hasTransport(int type){return type==route;} }""",
    "android/net/ConnectivityManager.java": """package android.net;
        public class ConnectivityManager {
            public volatile Network network=new Network();
            public final NetworkCapabilities capabilities=new NetworkCapabilities();
            public Network getActiveNetwork(){return network;}
            public NetworkCapabilities getNetworkCapabilities(Network current){return capabilities;}
        }""",
    "android/content/pm/PackageManager.java": """package android.content.pm; public class PackageManager {
        public static final int PERMISSION_GRANTED=0; }""",
    "dezz/status/widget/diagnostics/DiagnosticJournal.java": """package dezz.status.widget.diagnostics;
        public class DiagnosticJournal { public static boolean enabled=true;
        public static boolean isEnabled(){return enabled;} public static void infoAsync(String name,String payload){} }""",
    "dezz/status/widget/diagnostics/CausalDiagnostics.java": """package dezz.status.widget.diagnostics;
        public class CausalDiagnostics { public static void observe(String name,String value){} }""",
    "dezz/status/widget/diagnostics/MusicProvenanceCaptureReplay.java": """package dezz.status.widget.diagnostics;
        public class MusicProvenanceCaptureReplay {
        static long generation;
        static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
        static boolean feed(int pid,long elapsed,int seq,String event){return MusicWaveDiagnostics.captureLine(
            "NatroMusicWave: v=1 pid="+pid+" elapsed="+elapsed+" seq="+seq+" event="+event,generation);}
        static void includes(String state,String text){check(state.contains(text),text+" missing: "+state);}
        static void await(String text)throws Exception{
            for(int i=0;i<200;i++){
                if(MusicWaveDiagnostics.state().contains(text))return;
                Thread.sleep(5);
            }
            includes(MusicWaveDiagnostics.state(),text);
        }
        static void returnToOnline()throws Exception{
            generation=MusicWaveDiagnostics.captureGeneration();
            android.content.Context context=new android.content.Context();
            android.os.SystemClock.now=800403;
            check(feed(92,800401,10,"QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=OFFLINE"),"offline");
            MusicWaveDiagnostics.pollReturn(context);
            await("wave_first_transport_mask=4");
            android.os.SystemClock.now=843438;
            check(feed(92,843437,11,"ONLINE_RETRY_FAILED reason=KEEP_OFFLINE_RESULT error_kind=UNKNOWN"),"failed retry");
            includes(MusicWaveDiagnostics.state(),"wave_retry_failed_ms=843437");
            context.cm.network=new android.net.Network();
            context.cm.capabilities.route=android.net.NetworkCapabilities.TRANSPORT_WIFI;
            android.os.SystemClock.now=866150;
            MusicWaveDiagnostics.pollReturn(context);
            await("wave_validated_change_ms=866150");
            includes(MusicWaveDiagnostics.state(),"wave_last_transport_mask=1");
            android.os.SystemClock.now=868000;
            check(feed(92,867000,12,"ONLINE_MIGRATION_STARTED reason=ONLINE_SESSION_AVAILABLE"),"migration");
            check(feed(92,867099,13,"ONLINE_RESULT_SELECTED reason=ONLINE_PROLONGATION_COMPLETED"),"selection");
            includes(MusicWaveDiagnostics.state(),"wave_return=AWAITING_COMMIT_AFTER_NETWORK");
            includes(MusicWaveDiagnostics.state(),"last_applied_queue_mode=OFFLINE");
            android.os.SystemClock.now=969323;
            MusicWaveDiagnostics.pollReturn(context);
            includes(MusicWaveDiagnostics.state(),"wave_return=UNCONFIRMED_TIMEOUT");
            check(feed(92,969322,14,"QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=ONLINE"),"late online");
            includes(MusicWaveDiagnostics.state(),"wave_return=LATE_ONLINE_COMMIT");
            includes(MusicWaveDiagnostics.state(),"wave_commit_after_change_ms=103172");
            includes(MusicWaveDiagnostics.state(),"current_playback_queue_mode=UNKNOWN");
            android.os.SystemClock.now=971323;
            check(feed(92,971300,15,"QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=OFFLINE"),"new offline");
            MusicWaveDiagnostics.disabled();
            check(!feed(92,971301,16,"QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=ONLINE"),"old reader");
            includes(MusicWaveDiagnostics.state(),"wave_return=READER_STOPPED");
            System.out.println("production offline network return PASS");
        }
        static void lateReturn() {
            generation=MusicWaveDiagnostics.captureGeneration();
            android.content.Context context=new android.content.Context();
            android.os.SystemClock.now=1001;
            check(feed(8,1000,1,"QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=OFFLINE"),"offline");
            android.os.SystemClock.now=181010;
            MusicWaveDiagnostics.pollReturn(context);
            includes(MusicWaveDiagnostics.state(),"wave_return=UNCONFIRMED_TIMEOUT");
            android.os.SystemClock.now=200002;
            check(feed(8,200001,2,"ONLINE_RETRY_FAILED reason=KEEP_OFFLINE_RESULT"),"retry after timeout");
            includes(MusicWaveDiagnostics.state(),"wave_return=UNCONFIRMED_TIMEOUT");
            includes(MusicWaveDiagnostics.state(),"wave_start_ms=1000,");
            android.os.SystemClock.now=305674;
            check(feed(8,305673,3,"NATIVE_SERVICE_AVAILABILITY reason=FULL"),"native full");
            includes(MusicWaveDiagnostics.sampleTiming(298614,306458),"dispatch_to_last_full_sample_ms=7059");
            includes(MusicWaveDiagnostics.sampleTiming(298614,306458),"last_full_sample_to_observation_ms=785");
            includes(MusicWaveDiagnostics.sampleTiming(305674,306458),"full_sample=unknown");
            includes(MusicWaveDiagnostics.sampleTiming(300000,305660),"full_sample=unknown");
            includes(MusicWaveDiagnostics.sampleTiming(-1,306458),"full_sample=unknown");
            includes(MusicWaveDiagnostics.sampleTiming(240000,306458),"full_sample=unknown");
            check(feed(8,305673,4,"ONLINE_MIGRATION_STARTED reason=ONLINE_SESSION_AVAILABLE"),"migration");
            includes(MusicWaveDiagnostics.state(),"wave_first_full_after_start_ms=304673");
            includes(MusicWaveDiagnostics.state(),"wave_commit_after_migration_ms=-1");
            android.os.SystemClock.now=306582;
            check(feed(8,306581,5,"QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=ONLINE"),"commit");
            includes(MusicWaveDiagnostics.state(),"wave_return=LATE_ONLINE_COMMIT");
            includes(MusicWaveDiagnostics.state(),"wave_commit_after_migration_ms=908");
            includes(MusicWaveDiagnostics.state(),"wave_commit_after_start_ms=305581");
            includes(MusicWaveDiagnostics.state(),"current_playback_queue_mode=UNKNOWN");
            check(feed(8,306582,6,"QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=OFFLINE"),"next");
            includes(MusicWaveDiagnostics.state(),"wave_first_full_after_start_ms=-1");
            android.os.SystemClock.now=306600;
            check(feed(8,306590,7,"ONLINE_MIGRATION_STARTED reason=ONLINE_SESSION_AVAILABLE"),"next migration");
            check(feed(8,306593,8,"NATIVE_SERVICE_AVAILABILITY reason=OUTAGE"),"migration interrupted");
            check(feed(8,306599,9,"QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=ONLINE"),"fresh commit");
            includes(MusicWaveDiagnostics.state(),"wave_commit_after_migration_ms=-1");
            includes(MusicWaveDiagnostics.state(),"wave_commit_after_start_ms=17");
            System.out.println("late native queue recovery PASS");
        }
        public static void main(String[] ignored)throws Exception {
            if(ignored.length>0 && ignored[0].equals("late")){lateReturn();return;}
            if(ignored.length>0){returnToOnline(); return;}
            generation=MusicWaveDiagnostics.captureGeneration();
            check(feed(10,1000,1,"QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=OFFLINE"),"old native commit");
            check(feed(20,2000,1,"NATIVE_SERVICE_AVAILABILITY reason=FULL"),"newer native PID");
            check(feed(10,1500,2,"NATIVE_SERVICE_AVAILABILITY reason=FULL"),"late older-PID replay");
            String state=MusicWaveDiagnostics.state();
            includes(state,"last_applied_queue_mode=OFFLINE");
            includes(state,"last_applied_age_ms=9000");
            includes(state,"last_applied_receipt_delay_ms=9000");
            includes(state,"last_applied_newer_native_event_ms=1000");
            includes(state,"last_applied_process_relation=different_last_observed_pid");
            includes(state,"latest_observed_native_pid=20");
            includes(state,"current_playback_queue_mode=UNKNOWN");
            check(feed(30,2000,1,"NATIVE_SERVICE_AVAILABILITY reason=FULL"),"equal-clock PID");
            includes(MusicWaveDiagnostics.state(),"last_applied_process_relation=unknown");
            includes(MusicWaveDiagnostics.state(),"native_pid_order=same_clock_conflict");
            check(feed(20,11000,2,"QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=ONLINE"),"future diagnostic retained");
            includes(MusicWaveDiagnostics.state(),"last_applied_queue_mode=OFFLINE");
            includes(MusicWaveDiagnostics.state(),"future_clock_events=1");
            check(feed(20,3000,3,"QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=ONLINE"),"fresh committed queue");
            includes(MusicWaveDiagnostics.state(),"last_applied_queue_mode=ONLINE");
            includes(MusicWaveDiagnostics.state(),"last_applied_process_relation=same_last_observed_pid");
            includes(MusicWaveDiagnostics.state(),"current_playback_queue_mode=UNKNOWN");
            MusicWaveDiagnostics.disabled();
            check(!feed(20,4000,4,"QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=OFFLINE"),"stale reader fenced");
            includes(MusicWaveDiagnostics.state(),"last_applied_queue_mode=ONLINE");
            System.out.println("production capture/summary chronology PASS");
        }}""",
}

class MusicWaveProvenanceCaptureTest(unittest.TestCase):
    def test_commit_after_timeout_preserves_origin_and_separates_native_migration(self):
        self.run_replay(["late"], "late native queue recovery PASS")

    def test_production_capture_keeps_queue_history_separate_from_current_process(self):
        self.run_replay([], "production capture/summary chronology PASS")

    def test_production_recovery_requires_applied_queue_across_default_network_change(self):
        self.run_replay(["wifi"], "production offline network return PASS")

    def run_replay(self, args, expected):
        java = shutil.which("java")
        if not java:
            self.fail("Java is required for production capture replay")
        with tempfile.TemporaryDirectory() as directory:
            root = pathlib.Path(directory)
            files = []
            for name, content in STUBS.items():
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(content)
                files.append(str(path))
            for name in ("MusicWaveDiagnostics.java", "MusicWaveProvenance.java",
                         "MusicWaveRecovery.java", "MusicWaveNetwork.java"):
                files.append(str(ROOT / "app/src/main/java/dezz/status/widget/diagnostics" / name))
            compile_result = subprocess.run([java, "com.sun.tools.javac.Main", "-d", str(root), *files],
                capture_output=True, text=True, timeout=30)
            self.assertEqual(compile_result.returncode, 0, compile_result.stdout + compile_result.stderr)
            result = subprocess.run([java, "-cp", str(root),
                "dezz.status.widget.diagnostics.MusicProvenanceCaptureReplay",*args],
                capture_output=True, text=True, timeout=10)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn(expected, result.stdout)

if __name__ == "__main__":
    unittest.main()
