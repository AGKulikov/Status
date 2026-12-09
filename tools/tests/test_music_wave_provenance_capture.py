"""Exercise production native log ingestion and summary; platform/log sinks are finite stubs."""
import pathlib
import shutil
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
STUBS = {
    "android/os/SystemClock.java": """package android.os; public class SystemClock {
        public static long now=10000; public static long elapsedRealtime(){return now;}
        public static long uptimeMillis(){return now;} }""",
    "android/content/Context.java": """package android.content; public class Context {
        public Context getApplicationContext(){return this;} public int checkSelfPermission(String p){return 0;} }""",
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
        public static void main(String[] ignored){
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
    def test_production_capture_keeps_queue_history_separate_from_current_process(self):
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
            for name in ("MusicWaveDiagnostics.java", "MusicWaveProvenance.java"):
                files.append(str(ROOT / "app/src/main/java/dezz/status/widget/diagnostics" / name))
            compile_result = subprocess.run([java, "com.sun.tools.javac.Main", "-d", str(root), *files],
                capture_output=True, text=True, timeout=30)
            self.assertEqual(compile_result.returncode, 0, compile_result.stdout + compile_result.stderr)
            result = subprocess.run([java, "-cp", str(root),
                "dezz.status.widget.diagnostics.MusicProvenanceCaptureReplay"],
                capture_output=True, text=True, timeout=10)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("production capture/summary chronology PASS", result.stdout)

if __name__ == "__main__":
    unittest.main()
