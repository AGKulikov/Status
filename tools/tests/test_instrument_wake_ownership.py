"""Exercise the production wake transaction with a framed task snapshot and fake DIM.

15 Dec panel.log records two overlapping containers, no foreign dashboard, and a
live 1920x720 panel. Task coordinates below are separate KX11 field observations.
The two inputs together can establish geometry, the archived counts alone cannot.
"""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_map_visibility_recovery import method

WIDGET = Path(__file__).resolve().parents[2] / "app/src/main/java/dezz/status/widget"
PANEL = WIDGET / "instrument"

SHELL = r'''package dezz.status.widget.shell;
import java.util.function.*;
import java.util.regex.*;
public class PrivilegedShell {
    public static String body;
    public static PrivilegedShell get(Object app) { return new PrivilegedShell(); }
    public void runCommand(Supplier<String> read, BiConsumer<String,String> callback) {
        Matcher token = Pattern.compile("NATRO_EXIT_[0-9a-f]{32}").matcher(read.get());
        if (!token.find()) throw new AssertionError("Unframed owner query");
        callback.accept(token.group()+"_BEGIN\n"+body+token.group()+":0", null);
    }
}'''

REPLAY = r'''package dezz.status.widget.instrument;
import java.util.function.*;
import java.util.concurrent.RejectedExecutionException;
import dezz.status.widget.shell.PrivilegedShell;
class WakeReplay {
    static class Context { String getPackageName() { return "ru.natro.statuswidget"; } }
    static class Handler {
        void post(Runnable task) { task.run(); }
        void postDelayed(Runnable task, long delay) { throw new AssertionError("Unexpected task start"); }
    }
    static class SystemClock {
        static long now;
        static long uptimeMillis() { return now; }
        static long elapsedRealtime() { return now; }
        static void sleep(long delay) {
            now += delay;
            if (scenario.equals("owner_stale")) now += 1500;
            if (scenario.equals("window_lost")) kx11WindowEpoch++;
            if (scenario.equals("menu_opened")) current = false;
            if (scenario.equals("call_started")) call = true;
            if (scenario.equals("mode_reset")) mode = 1;
        }
    }
    static class InstrumentOemController {
        static long beginPresentation(long at, String reason) { return 1; }
        static void presentationSent(long owner, boolean sent) {
            if (sent && owner != 1) throw new AssertionError("invalid owner");
        }
    }
    static class InstrumentPanelActivity {
        static void afterFreshFrame(int display, Runnable done) {
            if ("window_lost_before_draw".equals(scenario)) kx11WindowEpoch++;
            done.run();
        }
        static InstrumentPanelLaunchCoordinator.WindowState windowState() {
            return new InstrumentPanelLaunchCoordinator.WindowState(true,true,true,true,true,2,1920,720);
        }
        static void requestWakeFrame(int display) { frames++; }
    }
    static final int DIM_NAVIGATION_MODE=3, DIM_MODE_TO_WAKE_MS=100, DIM_WAKE_TO_TASK_RESET_MS=200;
    static final Handler MAIN = new Handler();
    static InstrumentPanelLaunchCoordinator coordinator;
    static long panelEpoch, kx11WindowEpoch;
    static String scenario;
    static int mode, sends, frames, completions;
    static boolean current, call;
    static void trace(String details) {}
    static void execute(Runnable op, Runnable rejected) { op.run(); }
    static boolean autoEnabled(Context c, int display) { return true; }
    static boolean usableDisplay(Context c, int display) { return true; }
    static boolean callActive(Context c) { return call; }
    static Integer readDimMode(Context c) { return mode; }
    static boolean switchDimMode(Context c, int mode) { throw new AssertionError("Mode write: "+scenario); }
    static boolean sendDimPresentation(Context c, boolean enabled) { sends++; return true; }
    static int watchedDisplayId = 2;
    PRODUCTION_METHODS
    static String stack(int id, String bounds, String component) {
        return "Stack id="+id+" bounds=[0,0][1920,1080] displayId=2 userId=0\n"
            +" taskId="+id+": name bounds="+bounds+" userId=0 visible=true topActivity=ComponentInfo{"+component+"}\n";
    }
    public static void main(String[] args) {
        String live = stack(1,"[0,0][1920,720]",
                    "ru.natro.statuswidget/dezz.status.widget.instrument.InstrumentPanelActivity")
                + stack(2,"[0,720][728,906]","com.ecarx.hud/.hud.HomeActivity")
                + stack(3,"[728,720][1568,1032]","com.ecarx.dimmenu/.MainActivity");
        for (String event : new String[]{"live","mode_1","mode_reset","owner_stale",
                "menu_opened","call_started","window_lost","window_lost_before_draw","conflict","unknown_task","wrong_activity"}) {
            scenario = event;
            current = true; call = false;
            mode = event.equals("mode_1") ? 1 : 3;
            frames = sends = completions = 0;
            PrivilegedShell.body = live;
            if (event.equals("conflict")) PrivilegedShell.body = live.replace("[0,720]", "[0,719]");
            if (event.equals("unknown_task")) PrivilegedShell.body = live.replace("bounds=[0,720][728,906]", "");
            if (event.equals("wrong_activity")) PrivilegedShell.body = live.replace(".MainActivity", ".CallActivity");
            int expected = event.equals("live") ? 1 : 0;
            refreshPresentation(new Context(),2,()->current,()->false, ok->{
                completions++;
                if (ok != (expected == 1)) throw new AssertionError(event);
            });
            if (frames != expected || sends != expected || completions != 1) throw new AssertionError(event);
        }
    }
}'''


class InstrumentWakeOwnershipTest(unittest.TestCase):
    def test_already_live_panel_against_lower_oem_tasks_and_priority_changes(self):
        source = (PANEL / "InstrumentDisplayLauncher.java").read_text()
        methods = "\n".join(method(source, key) for key in (
            "static void refreshPresentation(", "private static void refreshAfterFrame(",
            "private static final class PresentationAttempt", "private static boolean canRefresh("))
        with tempfile.TemporaryDirectory() as temp:
            shell, replay = Path(temp) / "PrivilegedShell.java", Path(temp) / "WakeReplay.java"
            shell.write_text(SHELL, encoding="utf-8")
            replay.write_text(REPLAY.replace("PRODUCTION_METHODS", methods), encoding="utf-8")
            sources = [PANEL / ("Instrument" + name + ".java") for name in (
                "OwnerQuery", "DisplayOwner", "PanelLaunchCoordinator", "PanelCloseCoordinator")]
            subprocess.run(["java", "com.sun.tools.javac.Main", "-d", temp, replay, shell,
                            WIDGET / "adb/AdbShellResult.java", *sources], check=True, timeout=30)
            subprocess.run(["java", "-cp", temp, "dezz.status.widget.instrument.WakeReplay"],
                           check=True, timeout=15)
