"""Run the real receiver boundary against a queued worker, without Android or an iPhone.

The checkout decides if renewal is installed. No renewal implementation is copied into
the stability branch. The same tests exercise the additional hand-off after integration.
"""
from pathlib import Path
import subprocess
import tempfile
import unittest
from xml.etree import ElementTree

from test_map_visibility_recovery import JAVA, ROOT, method


class BootDispatch(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        folder = tempfile.TemporaryDirectory(prefix="natro-boot-")
        cls.addClassCleanup(folder.cleanup)
        cls.path = Path(folder.name)
        source = (JAVA / "BootReceiver.java").read_text()
        receiver = method(source, "public void onReceive(Context context, Intent intent)")
        cls.renewal = (ROOT / "renewal/android.gradle").exists()
        # Stub the two fully-qualified collaborators with their own classes, preserving the
        # exact code of onReceive, including its thread boundaries and exception handlers.
        (cls.path / "Replay.java").write_text(STUBS + receiver + "\n}\n")
        (cls.path / "MediaButtonController.java").write_text("""
package dezz.status.widget.media;
public class MediaButtonController {
    public static MediaButtonController get(Object context) { return new MediaButtonController(); }
    public void recoverAfterPackageReplacement() { boot.Replay.events.add("recover"); }
}
""")
        (cls.path / "AutoService.java").write_text("""
package ru.natro.renewallab;
public class AutoService {
    public static class Boot {
        public static void forward(Object context, String action) { boot.Replay.events.add("forward:"+action); }
    }
}
""")
        subprocess.run(["javac", "-d", ".", "Replay.java", "MediaButtonController.java",
                        "AutoService.java"], cwd=cls.path, check=True)

    def replay(self, action, mode, before):
        output = subprocess.check_output(["java", "-cp", ".", "boot.Replay", action, mode],
                                         cwd=self.path, text=True)
        expected = [*before, "media:" + action, "async"]
        if mode != "reject":
            expected += ["dequeue", "handle:" + action]
            if self.renewal and mode == "run":
                expected.append("forward:" + action)
        self.assertEqual(expected + ["finish"], output.strip().split(","))

    def test_locked_boot_marks_dim_before_the_worker_can_start(self):
        self.replay("locked", "run", ["dim"])

    def test_normal_boot_and_wake_do_not_rearm_the_lock(self):
        for action in ("boot", "quick"):
            with self.subTest(action=action):
                self.replay(action, "run", [])

    def test_package_replacement_marks_ble_and_repairs_buttons_before_queue(self):
        self.replay("update", "run", ["ble", "recover"])

    def test_saturation_or_failure_releases_token_without_replaying_work(self):
        for mode in ("reject", "fail"):
            with self.subTest(mode=mode):
                self.replay("locked", mode, ["dim"])

    def test_renewal_process_is_private_and_only_present_with_the_module(self):
        manifest = ElementTree.parse(ROOT / "app/src/main/AndroidManifest.xml")
        ns = "{http://schemas.android.com/apk/res/android}"
        elements = {c.get(ns + "name"): c for c in manifest.find("application")
                    if c.get(ns + "name", "").startswith("ru.natro.renewallab.")}
        names = {"ru.natro.renewallab." + n for n in ("Lab", "AutoService", "AutoService$Boot")}
        self.assertEqual(names if self.renewal else set(), set(elements))
        for node in elements.values():
            self.assertEqual("false", node.get(ns + "exported"))
            self.assertEqual(":renewal", node.get(ns + "process"))


STUBS = """
package boot;
import java.util.*;
import java.util.concurrent.RejectedExecutionException;
public class Replay {
    public static final List<String> events = new ArrayList<>();
    static final String TAG = "boot";
    static String mode;
    static Runnable worker;
    static class Context { Context getApplicationContext(){ return this; } }
    static class Intent {
        static final String ACTION_LOCKED_BOOT_COMPLETED="locked", ACTION_MY_PACKAGE_REPLACED="update";
        String action;
        Intent(String a) { action=a; }
        Intent(Intent i) { action=i.action; }
        String getAction() { return action; }
    }
    static class Log { static void e(Object... args){} }
    static class SystemClock { static long elapsedRealtime(){ return 12; } }
    static class AncsStartupDiagnostics { static void mark(Object... args){} }
    static class AncsStartupTrace {
        enum Event { RECEIVER_QUEUED, PACKAGE_REPLACED_RECEIVED, RECEIVER_RUNNING, RECEIVER_REJECTED }
    }
    static class PhoneConnectionJournal { static void initialize(Context c){} }
    static class InstrumentDisplayLauncher { static void noteLockedBoot(){ events.add("dim"); } }
    static class PackageReplaceBleRecoveryGate { static void mark(Context c){ events.add("ble"); } }
    static class MediaAutoResumeController {
        static void armAtReceiverBoundary(Context c,String a){ events.add("media:"+a); }
    }
    static class PendingResult { void finish(){ events.add("finish"); } }
    PendingResult goAsync(){ events.add("async"); return new PendingResult(); }
    static final java.util.concurrent.Executor STARTUP_LANE = work -> {
        if ("reject".equals(mode)) throw new RejectedExecutionException();
        if (worker != null) throw new AssertionError();
        worker=work;
    };
    void handleReceive(Context c, Intent i) {
        events.add("handle:"+i.getAction());
        if ("fail".equals(mode)) throw new IllegalStateException("startup");
    }
    public static void main(String[] args) {
        mode=args[1];
        Intent intent=new Intent(args[0]);
        new Replay().onReceive(new Context(), intent);
        intent.action="changed";
        if (worker!=null) {
            events.add("dequeue");
            try { worker.run(); } catch(IllegalStateException e) {
                if (!"fail".equals(mode) || !"startup".equals(e.getMessage())) throw e;
            }
        }
        System.out.println(String.join(",", events));
    }
"""
