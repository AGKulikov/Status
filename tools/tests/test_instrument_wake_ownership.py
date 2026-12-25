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
    public static int reads;
    public static boolean duplicate;
    public static IntConsumer hook = n -> {};
    public static PrivilegedShell get(Object app) { return new PrivilegedShell(); }
    public void runCommand(Supplier<String> read, BiConsumer<String,String> callback) {
        Matcher token = Pattern.compile("NATRO_EXIT_[0-9a-f]{32}").matcher(read.get());
        if (!token.find()) throw new AssertionError("Unframed owner query");
        hook.accept(++reads);
        String result = token.group()+"_BEGIN\n"+body+token.group()+":0";
        callback.accept(result, null);
        if (duplicate) callback.accept(result, null);
    }
}'''

REPLAY = r'''package dezz.status.widget.instrument;
import java.util.function.*;
import java.util.concurrent.RejectedExecutionException;
import dezz.status.widget.shell.PrivilegedShell;
import java.util.concurrent.atomic.AtomicBoolean;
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
        static long beginPresentation(long at, String reason, BooleanSupplier current) {
            return current.getAsBoolean() ? 1 : 0;
        }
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
            if (scenario.equals("missing")) return InstrumentPanelLaunchCoordinator.WindowState.absent();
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
    static boolean coldDisplayOn(Context c, int display) { return !scenario.equals("screen_off"); }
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
    static String window(int n, String pkg, String cls, String bounds) {
        return "  Window #"+n+" Window{a u0 "+pkg+"/"+cls+"}:\n"
            +"    mDisplayId=2 stackId="+n+" mSession=Session{a}\n"
            +"    mOwnerUid=1000 package="+pkg+" appop=NONE\n"
            +"    mAttrs={(0,0) ty=BASE_APPLICATION fmt=TRANSLUCENT}\n"
            +"    mHasSurface=true isReadyForDisplay()=true mWindowRemovalAllowed=false\n"
            +"    mFrame="+bounds+" last=[0,0][0,0]\n    isOnScreen=true\n";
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
        // The stock display is still in mode 3. Even if our panel owns the display alone,
        // switchDimMode would be a test failure. No missing-window or task fallback is legal.
        String alone = stack(1,"[0,0][1920,720]",
            "ru.natro.statuswidget/dezz.status.widget.instrument.InstrumentPanelActivity");
        for (String event : new String[]{"alone","lower","duplicate","mode_1","mode_reset","owner_stale",
                "menu_opened","call_started","window_lost","window_lost_before_draw","conflict",
                "missing","foreign_owner","unknown","screen_off","replaced"}) {
            scenario = event;
            current = true; call = false;
            mode = event.equals("mode_1") ? 1 : 3;
            frames = sends = completions = 0;
            PrivilegedShell.duplicate = event.equals("duplicate");
            PrivilegedShell.body = event.equals("lower") ? live : alone;
            if (event.equals("conflict")) PrivilegedShell.body = live.replace("[0,720]", "[0,719]");
            if (event.equals("foreign_owner")) PrivilegedShell.body = alone.replace("ru.natro.statuswidget", "another.app");
            if (event.equals("unknown")) PrivilegedShell.body = "";
            long epoch = kx11WindowEpoch;
            if (event.equals("replaced")) kx11WindowEpoch++;
            int expected = event.equals("alone") || event.equals("lower") || event.equals("duplicate") ? 1 : 0;
            restoreRetained(new Context(),2,epoch,()->current,ok -> {
                completions++;
                if (ok != (expected == 1)) throw new AssertionError(event);
            });
            if (frames != expected || sends != expected || completions != 1) throw new AssertionError(event);
        }
        // 25 Dec live replacement: 35 before the frame and no tab observation.
        // Reconstruct window geometry, then supply a separate ownership snapshot.
        String panel = window(2,"ru.natro.statuswidget","dezz.status.widget.instrument.InstrumentPanelActivity","[0,0][1920,720]");
        String lower = "WINDOW MANAGER WINDOWS (dumpsys window windows)\n"
            +window(0,"com.ecarx.hud","com.ecarx.hud.hud.HomeActivity","[0,720][728,906]")
            +window(1,"com.ecarx.dimmenu","com.ecarx.dimmenu.MainActivity","[728,720][1568,1032]");
        String end = "  mSystemBooted=true mDisplayEnabled=true\n  mDisplayFrozen=false windows=0\n";
        for (String event : new String[]{"live","unknown_task","call_started","mode_reset","missing",
                "window_lost_before_draw","owner_stale","wms_stale","foreign_owner","camera","no_panel",
                "duplicate_panel","wrong_size","exiting","driver_overlay","incomplete","screen_off"}) {
            scenario = event; current = true; call = false; mode = 3;
            frames = sends = completions = PrivilegedShell.reads = 0;
            PrivilegedShell.duplicate = true;
            String body = panel;
            if (event.equals("foreign_owner")) body = panel.replace("ru.natro.statuswidget","another.app");
            if (event.equals("wrong_size")) body = panel.replace("1920,720","1919,720");
            if (event.equals("exiting")) body = panel+"    mAnimatingExit=true\n";
            if (event.equals("no_panel")) body = "";
            if (event.equals("duplicate_panel")) body += panel.replace("Window #2","Window #3");
            String camera = window(3,"other.app","other.app.Camera","[0,0][1920,720]");
            if (event.equals("camera")) body += camera;
            if (event.equals("driver_overlay")) body += camera.replace(" stackId=3","")
                    .replace("BASE_APPLICATION","APPLICATION_OVERLAY");
            String source = lower + body + (event.equals("incomplete") ? "" : end);
            PrivilegedShell.hook = n -> {
                if (n == 2 && event.equals("wms_stale")) SystemClock.now += 1490;
                PrivilegedShell.body = n == 1 ? source : event.equals("unknown_task") ? "" : live;
            };
            int expected = event.equals("live") ? 1 : 0;
            verifyUpdatedWindow(new Context(),2,kx11WindowEpoch,()->current,ok->{
                completions++;
                if (ok != (expected == 1)) throw new AssertionError(event);
            });
            if (frames != expected || sends != expected || completions != 1
                    || (expected == 1 && PrivilegedShell.reads != 2)) throw new AssertionError("update "+event);
        }
    }
}'''


class InstrumentWakeOwnershipTest(unittest.TestCase):
    def test_already_live_panel_against_lower_oem_tasks_and_priority_changes(self):
        source = (PANEL / "InstrumentDisplayLauncher.java").read_text()
        methods = "\n".join(method(source, key) for key in (
            "static long currentKx11Window(", "static long retainedWindow(", "static void restoreRetained(",
            "static void verifyUpdatedWindow(",
            "static void refreshPresentation(", "private static void refreshAfterFrame(",
            "private static final class PresentationAttempt", "private static boolean canRefresh("))
        with tempfile.TemporaryDirectory() as temp:
            shell, replay = Path(temp) / "PrivilegedShell.java", Path(temp) / "WakeReplay.java"
            shell.write_text(SHELL, encoding="utf-8")
            replay.write_text(REPLAY.replace("PRODUCTION_METHODS", methods), encoding="utf-8")
            sources = [PANEL / ("Instrument" + name + ".java") for name in (
                "OwnerQuery", "DisplayOwner", "PanelLaunchCoordinator", "PanelCloseCoordinator", "ColdWindowQuery")]
            subprocess.run(["java", "com.sun.tools.javac.Main", "-d", temp, replay, shell,
                            WIDGET / "adb/AdbShellResult.java", *sources], check=True, timeout=30)
            subprocess.run(["java", "-cp", temp, "dezz.status.widget.instrument.WakeReplay"],
                           check=True, timeout=15)


class InstrumentIgnitionReplayTest(unittest.TestCase):
    def test_repeated_watch_cannot_rearm_previous_drive_or_release_live_parking_hold(self):
        # Use production watchPanel, not just a duplicate call to the policy class.
        source = (PANEL / "InstrumentOemController.java").read_text()
        replay = r"""package dezz.status.widget.instrument;
import java.util.*;
import java.util.function.*;
import dezz.status.widget.driver.DriverClimateIgnitionPolicy;
import static dezz.status.widget.driver.DriverClimateIgnitionPolicy.*;
final class InstrumentOemController implements InstrumentPanelLaunchCoordinator.Scheduler, InstrumentWakeRecovery.Host {
    static InstrumentOemController instance;
    static boolean vehicleOverlay;
    boolean reverse, gearSubscribed, tsrHidden, tsrBusy;
    static class Tsr { void refresh() {} }
    Tsr tsr;
    static class CarIntegration {
        static class TelemetryValue {
            String id; double value;
            TelemetryValue(String id, double value){this.id=id;this.value=value;}
        }
    }
    static class CarIntegrations {
        static Set<String> signals=Collections.emptySet();
        static CarIntegrations get(Object o) { return new CarIntegrations(); }
        void subscribeTelemetry(Set<String> ids, Object o) { signals=ids; }
        void unsubscribeTelemetry(Object o) { signals=Collections.emptySet(); }
    }
    static class Monitor {
        BooleanSupplier live;
        void stop() {}
        String navigationEvidence(){return "unknown";}
        boolean requestNavigationEvidence(BooleanSupplier current){
            if(live!=null || !current.getAsBoolean()) throw new AssertionError("duplicate or expired inquiry");
            live=current;
            return true;
        }
    }
    static class DiagnosticJournal { static boolean isEnabled(){return true;} }
    static class SystemClock { static long elapsedRealtime(){return instance.clock;} }
    static class InstrumentPanelActivity {
        static InstrumentPanelActivity windowState(){return new InstrumentPanelActivity();}
        boolean readyFor(int display){return false;}
    }
    static class PrivilegedShell {
        static PrivilegedShell get(Object context){throw new AssertionError("shell before first window");}
        void runCommand(Supplier<String> command, BiConsumer<String,String> done){}
    }
    static class Context { String getPackageName(){return "ru.natro.statuswidget";} }
    Context context;
    Object ignition;
    long repairEpoch;
    Monitor priorityMonitor;
    boolean watchingPanel, retainedNavigationPriority, ignitionSubscribed, whiteBarEnabled;
    int lastIgnition=-1, calls, resumes;
    Boolean dim;
    long clock;
    final TreeMap<Long,Runnable> jobs = new TreeMap<>();
    final InstrumentWakeRecovery wake = new InstrumentWakeRecovery(this, this);
    public long now(){return clock;}
    public void after(long ms, Runnable task){jobs.put(clock+ms,task);}
    public void trace(String reason){}
    public void resumeLaunch(){resumes++;}
    public boolean mayProbe(int d){return true;}
    public void present(int d, BooleanSupplier guard, Consumer<Boolean> done){
        if (!guard.getAsBoolean()) throw new AssertionError();
        calls++;
        done.accept(true);
    }
    void scheduleWhiteBar() {}
    void reconcileObserver() {}
    void syncVendorState(){wake.vendor(dim, !Boolean.FALSE.equals(dim), true);}
    WATCH_PANEL
    void advance(long ms){
        long end=clock+ms;
        while(!jobs.isEmpty() && jobs.firstKey()<=end){
            clock=jobs.firstKey();
            jobs.pollFirstEntry().getValue().run();
        }
        clock=end;
    }
    void sensor(){onIgnition(new CarIntegration.TelemetryValue(InstrumentWakeRecovery.IGNITION, DRIVE));}
    void gear(double value){onIgnition(new CarIntegration.TelemetryValue("ISensor.gear",value));}
    void beforeFirstWindow(){
        instance=this;
        priorityMonitor=new Monitor();
        watchPanel(2,false);
        advance(14753);
        wake.admitLaunch(true,false,"integration-host",false,clock);
        sensor();
        advance(2956);
        wake.action(33,17578);
        advance(4085);
        wake.admitLaunch(true,false,"boot:android.intent.action.BOOT_COMPLETED",true,clock);
        advance(6000);
        BooleanSupplier live=priorityMonitor.live;
        if(live==null || !live.getAsBoolean() || calls!=0 || resumes!=0)
            throw new AssertionError("expected only one live DIM inquiry");
        advance(3001);
        if(live.getAsBoolean()) throw new AssertionError("expired inquiry");
        wake.navigationReturned(clock,clock);
        if(resumes!=1 || calls!=0) throw new AssertionError("expected launch re-evaluation");
    }
    void parking(){
        instance=this;
        watchPanel(2,false);
        if (!CarIntegrations.signals.contains("ISensor.gear")) throw new AssertionError("missing gear");
        wake.admitLaunch(true,false,"integration-host",true,14525);
        sensor();
        gear(2097728); // R
        if (wake.admitLaunch(true,false,"boot:android.intent.action.BOOT_COMPLETED",true,20509))
            throw new AssertionError("reverse");
        gear(2097696.1); gear(99); // cannot clear R with malformed or unknown data
        if (resumes!=0) throw new AssertionError("bad gear");
        setVehicleOverlayActive(true);
        gear(2097696); // D, parking camera still visible
        if (resumes!=0) throw new AssertionError("parking");
        setVehicleOverlayActive(false);
        if (resumes!=1) throw new AssertionError("camera gone");
        gear(2097728); // R again before the queued re-evaluation
        if (wake.admitLaunch(true,false,"power-or-priority-return",true,21200))
            throw new AssertionError("late priority");
        onIgnition(new CarIntegration.TelemetryValue(InstrumentWakeRecovery.IGNITION, OFF));
        if (resumes!=1) throw new AssertionError("resumed at OFF");
        sensor();
        if (resumes!=2 || !wake.admitLaunch(true,false,"power-or-priority-return",true,24000))
            throw new AssertionError("old reverse after off");
        tsr=new Tsr();
        watchPanel(-1,false);
        if (!CarIntegrations.signals.equals(Collections.singleton(InstrumentWakeRecovery.IGNITION)))
            throw new AssertionError("TSR-only");
        setVehicleOverlayActive(true);setVehicleOverlayActive(false);advance(120000);
        if (resumes!=2 || calls!=0) throw new AssertionError("stale request after disable");
    }
    void run(boolean freshBeforeOn){
        watchPanel(2,false);
        sensor();
        advance(2000);
        if(calls!=1) throw new AssertionError("initial");
        dim=false;
        syncVendorState();
        advance(50);
        if(freshBeforeOn) sensor();
        watchPanel(2,false); // integration-host while SDK still reports IGN_OFF
        if(wake.admit(true,false)) throw new AssertionError("off admitted");
        dim=true;
        syncVendorState();
        advance(5000);
        if(calls!=(freshBeforeOn?2:1) || resumes!=(freshBeforeOn?1:0))
            throw new AssertionError("replayed DRIVE or dropped fresh DRIVE");
        if(!freshBeforeOn) sensor();
        advance(5000);
        if(calls!=2 || resumes!=1) throw new AssertionError("return");
        watchPanel(2,true);
        advance(10000);
        if(calls!=2) throw new AssertionError("old drive after QuickBoot");
    }
    public static void main(String[] args){
        new InstrumentOemController().run(false);
        new InstrumentOemController().run(true);
        new InstrumentOemController().parking();
        new InstrumentOemController().beforeFirstWindow();
    }
}"""
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "IgnitionReplay.java"
            callbacks = "\n".join(method(source, signature) for signature in (
                "void watchPanel(", "private void reconcileIgnition(",
                "public static void setVehicleOverlayActive(", "private void onIgnition(",
                "public boolean requestNavigationEvidence("))
            path.write_text(replay.replace("WATCH_PANEL", callbacks), encoding="utf-8")
            sources = [PANEL / ("Instrument" + name + ".java") for name in (
                "WakeRecovery", "Presentation", "PanelLaunchCoordinator", "DisplayOwner",
                "PanelCloseCoordinator", "OwnerQuery")]
            sources.append(WIDGET / "adb/AdbShellResult.java")
            subprocess.run(["java", "com.sun.tools.javac.Main", "-d", temp, path,
                            WIDGET / "driver/DriverClimateIgnitionPolicy.java",
                            WIDGET / "car/EcarxSignalDecoder.java", *sources], check=True, timeout=30)
            subprocess.run(["java", "-cp", temp, "dezz.status.widget.instrument.InstrumentOemController"],
                           check=True, timeout=15)


COLD_REPLAY = r'''package dezz.status.widget.instrument;
import java.util.*;
import java.util.function.*;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.nio.file.*;
import dezz.status.widget.shell.PrivilegedShell;
import static dezz.status.widget.instrument.InstrumentWakeRecovery.FirstWindow.*;

final class ColdSnapshotReplay {
    static class Context {}
    static class SystemClock {
        static long now;
        static long elapsedRealtime() { return now; }
    }
    static class Handler {
        long mainDelay;
        void post(Runnable task) { SystemClock.now += mainDelay; task.run(); }
        void postDelayed(Runnable task, long delay) { /* shell always answers in this fixture */ }
    }
    static class InstrumentPanelActivity {
        static InstrumentPanelLaunchCoordinator.WindowState windowState() { return state; }
    }
    static final long DIM_MODE_TO_WAKE_MS = 100, DIM_WAKE_TO_TASK_RESET_MS = 200;
    static InstrumentPanelLaunchCoordinator.WindowState state;
    static final Handler MAIN = new Handler();
    static InstrumentPanelLaunchCoordinator coordinator;
    static long panelEpoch;
    static int watchedDisplayId = 2;
    static void trace(String details) {}
    static void execute(Runnable op, Runnable rejected) { op.run(); }
    static boolean autoEnabled(Context c, int display) { return true; }
    static boolean usableDisplay(Context c, int display) { return true; }
    static boolean displayOn = true;
    static boolean coldDisplayOn(Context c, int display) { return displayOn; }
    PRODUCTION_METHODS

    static final class Host implements InstrumentPanelLaunchCoordinator.Host,
            InstrumentPanelLaunchCoordinator.Scheduler {
        int preparations, starts;
        long settingsDelay, workerDelay;
        public long now() { return SystemClock.now; }
        public void after(long delay, Runnable task) { /* synchronous fake DIM and Activity */ }
        public InstrumentPanelLaunchCoordinator.Settings settings() {
            SystemClock.now += settingsDelay;
            settingsDelay = 0;
            return new InstrumentPanelLaunchCoordinator.Settings(true,true,2);
        }
        public boolean displayAvailable(int d) { return d == 2; }
        public InstrumentPanelLaunchCoordinator.WindowState window() { return state; }
        public void reloadPanel() { throw new AssertionError("unexpected prior panel"); }
        public void prepareDim(BooleanSupplier current, Runnable beforeSwitch, Consumer<Boolean> done) {
            SystemClock.now += workerDelay;
            if (!current.getAsBoolean()) { done.accept(false); return; }
            beforeSwitch.run();
            preparations++;
            SystemClock.now += DIM_MODE_TO_WAKE_MS + DIM_WAKE_TO_TASK_RESET_MS;
            done.accept(current.getAsBoolean());
        }
        public void startPanel(int d, BooleanSupplier current, BooleanSupplier allowed,
                               BooleanSupplier proof, Consumer<Boolean> done) {
            if (d != 2 || !current.getAsBoolean() || !allowed.getAsBoolean() || !proof.getAsBoolean())
                throw new AssertionError("stale");
            starts++;
            state = new InstrumentPanelLaunchCoordinator.WindowState(true,true,true,true,true,2,1920,720);
            done.accept(true);
        }
        public void trace(String details) {}
        void check(String body, long queue, long settings, long worker, InstrumentWakeRecovery.FirstWindow expected) {
            SystemClock.now = 7_000;
            MAIN.mainDelay = queue;
            settingsDelay = settings;
            workerDelay = worker;
            preparations = starts = 0;
            state = InstrumentPanelLaunchCoordinator.WindowState.absent();
            coordinator = new InstrumentPanelLaunchCoordinator(this, this);
            PrivilegedShell.body = body;
            List<InstrumentWakeRecovery.FirstWindow> results = new ArrayList<>();
            tryFirstWindow(new Context(), 2, () -> true, results::add);
            int count = expected == READY ? 1 : 0;
            if (!results.equals(Collections.singletonList(expected)) || starts != count || preparations != count
                    || coordinator.isPending()) throw new AssertionError(expected + " " + results + " " + starts);
        }
    }
    // Exercise the wake decision, parser and launch transaction together.
    // The shell, time, system surfaces and actual mode/task dispatch are fakes.
    static final class Boot implements InstrumentWakeRecovery.Host,
            InstrumentPanelLaunchCoordinator.Scheduler {
        final Host host = new Host();
        final InstrumentWakeRecovery wake = new InstrumentWakeRecovery(this, this);
        final TreeMap<Long, List<Runnable>> jobs = new TreeMap<>();
        int reads;
        public void trace(String s) {}
        public long now() { return SystemClock.now; }
        public void after(long ms, Runnable action) {
            jobs.computeIfAbsent(now() + ms, k -> new ArrayList<>()).add(action);
        }
        void at(long t) {
            while (!jobs.isEmpty() && jobs.firstKey() <= t) {
                SystemClock.now = jobs.firstKey();
                for (Runnable r : jobs.pollFirstEntry().getValue()) r.run();
            }
            if (t < now()) throw new AssertionError("time");
            SystemClock.now = t;
        }
        public boolean mayProbe(int display) { return false; }
        public void present(int display, BooleanSupplier live, Consumer<Boolean> done) {
            throw new AssertionError("unexpected presentation");
        }
        public boolean requestNavigationEvidence(int display, BooleanSupplier live) {
            return live.getAsBoolean() && wake.evidenceTargetAllowed(display, false);
        }
        public long firstWindowTabAt() { return 15_239; }
        public void tryFirstWindow(int display, BooleanSupplier live,
                Consumer<InstrumentWakeRecovery.FirstWindow> done) {
            reads++;
            ColdSnapshotReplay.tryFirstWindow(new Context(), display, live, done);
        }
        void run(String occupied, String clear, int count, boolean revoked) {
            SystemClock.now = MAIN.mainDelay = 0;
            state = InstrumentPanelLaunchCoordinator.WindowState.absent();
            coordinator = new InstrumentPanelLaunchCoordinator(host, host);
            at(14_874); wake.watch(2); wake.vendor(null, false, false, false);
            at(14_884); wake.admitLaunch(true, false, "integration-host", false, now());
            at(15_035); wake.ignition(2097415);
            at(15_408); wake.vendor(null, true, true);
            at(17_808); wake.action(33, 17_800);
            at(20_535); wake.admitLaunch(true, false, "boot:android.intent.action.BOOT_COMPLETED", true, now());
            for (int i = 0; i <= 35; i++) {
                at(i == 0 ? 30_228 : i == 1 ? 45_329 : 30_408 + 15_000L * i);
                PrivilegedShell.body = i < count ? occupied : clear;
                if (i == 1 && revoked) wake.action(33, now());
                wake.navigationHealth(1, now()-4, now());
                if (i < count && (host.preparations != 0 || host.starts != 0))
                    throw new AssertionError("occupied display");
            }
            int allowed = count < 3 && !revoked ? 1 : 0;
            int wanted = revoked ? 1 : Math.min(count + 1, 3);
            if (reads != wanted || host.preparations != allowed || host.starts != allowed || coordinator.isPending())
                throw new AssertionError("reads=" + reads + " preparations=" + host.preparations
                        + " starts=" + host.starts);
        }
    }
    public static void main(String[] args) throws Exception {
        Host replay = new Host();
        for (int i = 0; i < args.length; i += 2) {
            String clear = new String(Files.readAllBytes(Paths.get(args[i])), "UTF-8");
            String occupied = new String(Files.readAllBytes(Paths.get(args[i + 1])), "UTF-8");
            replay.check(clear, 1200, 0, 0, READY);
            replay.check(clear, 1201, 0, 0, UNAVAILABLE);
            replay.check(clear, 1501, 0, 0, UNAVAILABLE);
            replay.check(clear, 1199, 302, 0, UNAVAILABLE);
            replay.check(clear, 1199, 2, 0, UNAVAILABLE);
            replay.check(clear, 1199, 0, 2, UNAVAILABLE);
            replay.check(occupied, 0, 0, 0, OCCUPIED);
            replay.check(occupied, 1501, 0, 0, OCCUPIED);
            displayOn = false;
            replay.check(occupied, 0, 0, 0, BLOCKED);
            replay.check(clear, 0, 0, 0, BLOCKED);
            displayOn = true;
            replay.check(clear.substring(0, clear.lastIndexOf("  mSystemBooted=")), 0, 0, 0, UNAVAILABLE);
            for (int count : new int[]{0, 1, 2, 3, 36}) new Boot().run(occupied, clear, count, false);
            new Boot().run(occupied, clear, 1, true);
        }
    }
}'''



# 21 Dec 18:06 MSK. The elapsed times through the cancellation are from panel.log.
# The split of the 967 ms gap into disk, Binder and queue time is unknown.
# Run the same delay in different phases. Never assume that the real screen was vacant
# at the second observation, which is synthetic on both the success and failure paths.
POST_DIM_REPLAY = r'''package dezz.status.widget.instrument;
import java.util.*;
import java.util.function.*;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.nio.file.*;
import dezz.status.widget.shell.PrivilegedShell;

final class PostDimReplay implements InstrumentPanelLaunchCoordinator.Scheduler,
        InstrumentPanelLaunchCoordinator.Host, InstrumentWakeRecovery.Host {
    static final class Context {}
    static final class SystemClock {
        static long mono;
        static long elapsedRealtime() { return mono; }
        static long uptimeMillis() { return mono; }
        static void sleep(long ms) {
            if (mono == 30_681 && ms == 200) {
                mono = 30_770;
                if (!event.equals("silent")) owner.wake.action(35, 30_734);
                mono = 30_881;
            } else mono += ms;
        }
    }
    static final class Handler {
        void post(Runnable task) {
            if (SystemClock.mono == 30_881 && event.equals("prepare_queue")) SystemClock.mono += 967;
            task.run();
        }
        void postDelayed(Runnable task, long delay) { owner.after(delay, task); }
    }
    static final class InstrumentPanelActivity {
        static InstrumentPanelLaunchCoordinator.WindowState windowState() { return state; }
    }
    static final class InstrumentOemController {
        static long beginPresentation(long at, String reason, BooleanSupplier current) {
            return owner.wake.presentation.begin(at, reason, current);
        }
        static void presentationSent(long id, boolean sent) { owner.wake.presentation.sent(id, sent); }
        static boolean preparedOwner(int d, boolean reserve) {
            return reserve ? owner.wake.reservePreparedRead(d) : owner.wake.preparedOwner(d);
        }
    }
    static final class InstrumentPanelStore {
        InstrumentPanelStore(Context app) {}
        String issueLaunchToken() {
            if (++tokens != 1) throw new AssertionError("second token");
            if (!event.equals("fast") && !event.equals("prepare_queue")) SystemClock.mono += 967;
            return "once";
        }
    }
    static final class InstrumentPanelTaskLauncher {
        static void start(Context app, int d, String token) {
            if (!"once".equals(token) || d != 2 || ++starts != 1 || mode != 3)
                throw new AssertionError("duplicate/wrong dispatch");
            if (event.equals("binder_slow")) SystemClock.mono += 3_000;
            state = new InstrumentPanelLaunchCoordinator.WindowState(true,true,true,true,true,2,1920,720);
            owner.wake.presentation.drawn(owner.wake.presentation.currentFrameTicket());
        }
    }

    static final long DIM_MODE_TO_WAKE_MS = 100, DIM_WAKE_TO_TASK_RESET_MS = 200;
    static final int DIM_NAVIGATION_MODE = 3, DIM_STOCK_MODE = 1;
    static final Handler MAIN = new Handler();
    static InstrumentPanelLaunchCoordinator.WindowState state;
    static InstrumentPanelLaunchCoordinator coordinator;
    static int watchedDisplayId = 2, mode, writes, sends, tokens, starts;
    static long panelEpoch;
    static String event;
    static boolean enabled, foreign, call, on;
    static PostDimReplay owner;
    static void finishStalePanelTask(Context app, int display) {}
    static boolean autoEnabled(Context c, int display) { return enabled; }
    static boolean usableDisplay(Context c, int display) { return on; }
    static boolean coldDisplayOn(Context c, int display) { return on; }
    static boolean foreignDashboard(int d) { return foreign; }
    static boolean callActive(Context c) { return call; }
    static Integer readDimMode(Context c) { return mode; }
    static boolean switchDimMode(Context c, int next) {
        if (mode != 1 || ++writes != 1 || next != 3) throw new AssertionError("second DIM");
        mode = next; return true;
    }
    static boolean sendDimPresentation(Context c, boolean enabled) {
        if (mode != 3 || !enabled || ++sends != 1) throw new AssertionError("second wake");
        SystemClock.mono = 30_681;
        return true;
    }
    static void execute(Runnable op, Runnable rejected) {
        if (SystemClock.mono == 30_539) SystemClock.mono = 30_556;
        op.run();
    }
    final Context app = new Context();
    final InstrumentWakeRecovery wake = new InstrumentWakeRecovery(this, this);
    final TreeMap<Long,List<Runnable>> jobs = new TreeMap<>();
    public long now() { return SystemClock.mono; }
    public void after(long delay, Runnable task) {
        jobs.computeIfAbsent(now()+delay,k->new ArrayList<>()).add(task);
    }
    public InstrumentPanelLaunchCoordinator.Settings settings() {
        return new InstrumentPanelLaunchCoordinator.Settings(enabled,true,2);
    }
    public boolean displayAvailable(int d) { return on && d == 2; }
    public InstrumentPanelLaunchCoordinator.WindowState window() { return state; }
    public void reloadPanel() { throw new AssertionError("unexpected reload"); }
    public void trace(String details) { events.add(details); }
    public void interruptLaunch(String reason) { coordinator.cancel(reason); }
    public boolean launchBusy() { return coordinator.isPending(); }
    public boolean mayProbe(int d) { return false; }
    public void present(int d, BooleanSupplier ok, Consumer<Boolean> complete) {
        throw new AssertionError("second presentation");
    }
    public boolean requestNavigationEvidence(int d, BooleanSupplier valid) { return valid.getAsBoolean(); }
    public long firstWindowTabAt() { return 14_929; }
    public void tryFirstWindow(int d, BooleanSupplier valid, Consumer<InstrumentWakeRecovery.FirstWindow> done) {
        PostDimReplay.tryFirstWindow(app,d,valid,done);
    }
    static final List<String> events = new ArrayList<>();
    void at(long when) {
        while (!jobs.isEmpty() && jobs.firstKey() <= when) {
            SystemClock.mono = Math.max(SystemClock.mono, jobs.firstKey());
            for (Runnable next : jobs.pollFirstEntry().getValue()) next.run();
        }
        SystemClock.mono = Math.max(SystemClock.mono, when);
    }
    PRODUCTION_METHODS
    void run(String scenario, String clear, String occupied) {
        events.clear();
        owner = this; event = scenario;
        mode = 1; writes = sends = tokens = starts = 0;
        enabled = on = true; call = foreign = false;
        SystemClock.mono = 0;
        state = InstrumentPanelLaunchCoordinator.WindowState.absent();
        coordinator = new InstrumentPanelLaunchCoordinator(this,this);
        PrivilegedShell.reads = 0;
        PrivilegedShell.duplicate = event.equals("duplicate");
        PrivilegedShell.hook = n -> {
            if (n == 1) { at(30_539); PrivilegedShell.body = clear; return; }
            if (n != 2 || now() != 31_848) throw new AssertionError("unexpected read " + n + " at " + now());
            PrivilegedShell.body = clear;
            switch (event) {
                case "second33": wake.action(33, now()); break;
                case "menu": wake.vendor(null,false,true); break;
                case "camera": wake.vehiclePriority(true); break;
                case "driver": wake.yieldDisplay("driver_choice"); break;
                case "call": call = true; break;
                case "off": wake.ignition(2097411); break;
                case "disabled": enabled = false; break;
                case "display": on = false; break;
                case "other": foreign = true; break;
                case "mode": mode = 1; break;
                case "epoch": panelEpoch++; break;
                case "expired": SystemClock.mono += 1_501; break;
                case "watchdog": at(34_249); break;
                case "occupied": PrivilegedShell.body = occupied; break;
                case "truncated": PrivilegedShell.body = clear.substring(0,100); break;
            }
            SystemClock.mono += 200;
        };
        at(14_422); wake.watch(2); wake.vendor(null,false,false,false);
        at(14_424); wake.admitLaunch(true,false,"integration-host",false,now());
        at(14_926); wake.ignition(2097415);
        at(14_929); wake.vendor(null,true,true);
        at(17_518); wake.action(33,17_343);
        at(20_453); wake.admitLaunch(true,false,"boot:android.intent.action.BOOT_COMPLETED",true,now());
        at(30_148); wake.navigationHealth(1,now()-4,now());
        at(46_020); wake.navigationHealth(3,now()-4,now());
        at(100_901); wake.navigationHealth(3,now()-4,now());
        boolean ok = Arrays.asList("fast","slow","prepare_queue","duplicate","binder_slow").contains(event);
        int expectedReads = event.equals("fast") || event.equals("silent") ? 1 : 2;
        if (writes != 1 || sends != 1 || tokens != 1 || starts != (ok ? 1 : 0)
                || PrivilegedShell.reads != expectedReads || coordinator.isPending()
                || wake.presentation.matched() != ok || wake.permitsRepair() != ok)
            throw new AssertionError(event + " starts=" + starts + " reads=" + PrivilegedShell.reads
                    + " matched=" + wake.presentation.matched() + " events=" + events);
    }
    public static void main(String[] args) throws Exception {
        String clear = new String(Files.readAllBytes(Paths.get(args[0])), "UTF-8");
        String occupied = new String(Files.readAllBytes(Paths.get(args[1])), "UTF-8");
        for (String e : new String[]{"fast","slow","prepare_queue","duplicate","binder_slow","silent",
                "second33","menu","camera","driver","call","off","disabled","display","other",
                "mode","epoch","expired","watchdog","occupied","truncated"})
            new PostDimReplay().run(e,clear,occupied);
    }
}'''


class InstrumentColdSnapshotTest(unittest.TestCase):
    @staticmethod
    def pair():
        def activity(i, package, name, bounds):
            return (f"  Window #{i} Window{{abc u0 {package}/{package}.{name}}}:\n"
                    f"    mDisplayId=2 stackId={i} mSession=Session{{abc}}\n"
                    f"    mOwnerUid=1000 package={package} appop=NONE\n"
                    "    mAttrs={(0,0) ty=BASE_APPLICATION fmt=TRANSLUCENT}\n"
                    "    mHasSurface=true isReadyForDisplay()=true mWindowRemovalAllowed=false\n"
                    f"    mFrame={bounds} last=[0,0][0,0]\n    isOnScreen=true\n")
        lower = ("WINDOW MANAGER WINDOWS (dumpsys window windows)\n"
                 + activity(0, "com.ecarx.hud", "hud.HomeActivity", "[0,720][728,906]")
                 + activity(1, "com.ecarx.dimmenu", "MainActivity", "[728,720][1568,1032]"))
        end = ("  mSystemBooted=true mDisplayEnabled=true\n"
               "  mDisplayFrozen=false windows=0 client=false apps=0 waitingForConfig=false\n")
        return lower + end, lower + activity(2, "other", "Camera", "[0,0][1920,720]") + end

    def test_snapshot_expiry_before_admission_spends_no_dim_attempt(self):
        self.replay([self.pair()])

    def test_prepared_dim_rechecks_expired_vacancy_without_another_wake(self):
        self.replay([self.pair()], prepared=True)

    @staticmethod
    def replay(pairs, prepared=False):
        source = (PANEL / "InstrumentDisplayLauncher.java").read_text()
        methods = "\n".join(method(source, key) for key in (
            "static void tryFirstWindow(", "private static boolean canRefresh("))
        template, name = COLD_REPLAY, "ColdSnapshotReplay"
        if prepared:
            template, name = POST_DIM_REPLAY, "PostDimReplay"
            # The real host trace is an instance method. The extracted static methods
            # are wired to the recorder of the fake main-thread host.
            methods = methods.replace('trace("', 'owner.trace("')
            methods += "\n" + "\n".join(method(source, key) for key in (
                "private static final class PresentationAttempt", "public void prepareDim(",
                "public void startPanel(", "private boolean preparedMode(",
                "private void recheckPrepared(", "private void submitPanel("))
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            shell, replay = folder / "PrivilegedShell.java", folder / (name + ".java")
            shell.write_text(SHELL, encoding="utf-8")
            replay.write_text(template.replace("PRODUCTION_METHODS", methods), encoding="utf-8")
            sources = [PANEL / ("Instrument" + name + ".java") for name in (
                "OwnerQuery", "DisplayOwner", "PanelLaunchCoordinator", "PanelCloseCoordinator",
                "ColdWindowQuery", "WakeRecovery", "Presentation")]
            subprocess.run(["java", "com.sun.tools.javac.Main", "-d", temp, replay, shell,
                            WIDGET / "adb/AdbShellResult.java", WIDGET / "driver/DriverClimateIgnitionPolicy.java",
                            *sources], check=True, timeout=30)
            paths = []
            for pair in pairs:
                for body in pair:
                    path = folder / str(len(paths))
                    path.write_text(body, encoding="utf-8")
                    paths.append(path)
            subprocess.run(["java", "-cp", temp, "dezz.status.widget.instrument." + name, *paths],
                           check=True, timeout=15)
