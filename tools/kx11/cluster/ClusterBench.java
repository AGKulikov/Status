/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import dezz.status.widget.driver.DriverClimateIgnitionPolicy;
import dezz.status.widget.instrument.InstrumentPanelLaunchCoordinator.Settings;
import dezz.status.widget.instrument.InstrumentPanelLaunchCoordinator.WindowState;
import dezz.status.widget.instrument.InstrumentWakeRecovery.FirstWindow;
import java.util.ArrayDeque;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static dezz.status.widget.instrument.InstrumentColdWindowQuery.Result.*;

/**
 * A deterministic host for the production state machines. No Android, ADB connection,
 * ECARX writes, network or sleep. The two schedules are relative boot times from
 * InstrumentWakeRecoveryTest.both402BootsNeedIndependentVacancyBeforeFirstWindow.
 * All shell outputs, mode replies and Activity frames are synthetic.
 */
public final class ClusterBench implements InstrumentPanelLaunchCoordinator.Scheduler,
        InstrumentPanelLaunchCoordinator.Host, InstrumentWakeRecovery.Host {
    private static final long[] FIRST = {14575,14791,15052,17408,17428,21970,30029};
    private static final long[] SECOND = {14289,14602,14763,17379,17417,23491,44771};
    private static final String BOOT = "boot:android.intent.action.BOOT_COMPLETED";
    private final TreeMap<Long, ArrayDeque<Runnable>> events = new TreeMap<>();
    private final InstrumentPanelLaunchCoordinator panel = new InstrumentPanelLaunchCoordinator(this, this);
    private final InstrumentWakeRecovery wake = new InstrumentWakeRecovery(this, this);
    private long time, tab = -1, delay = 40;
    private int refreshes, snapshots, switches, launches, ready;
    private boolean cameraWindow, incomplete, displayConnected = true, draw = true, reply = true;
    private WindowState window = WindowState.absent();
    private String last = "";

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    @Override public long now() { return time; }
    @Override public void after(long delayMs, Runnable action) {
        events.computeIfAbsent(time + delayMs, k -> new ArrayDeque<>()).add(action);
    }
    private void until(long end) {
        check(end >= time, "clock reversal");
        for (int n = 0; !events.isEmpty() && events.firstKey() <= end; n++) {
            check(n < 500, "unbounded retries");
            time = events.firstKey();
            ArrayDeque<Runnable> queue = events.get(time);
            Runnable action = queue.remove();
            if (queue.isEmpty()) events.remove(time);
            action.run();
        }
        time = end;
    }
    private void step(long ms) { until(time + ms); }
    @Override public void trace(String text) { last = text; }
    @Override public Settings settings() { return new Settings(true, true, 2); }
    @Override public WindowState window() { return window; }
    @Override public boolean displayAvailable(int target) { return displayConnected && target == 2; }
    @Override public boolean launchBusy() { return panel.isPending(); }
    @Override public void interruptLaunch(String reason) { panel.cancel(reason); }
    @Override public void reloadPanel() { throw new AssertionError("unexpected reload"); }
    @Override public boolean mayProbe(int display) { return window.readyFor(display); }
    @Override public void present(int display, BooleanSupplier current, Consumer<Boolean> done) {
        throw new AssertionError("competing probe");
    }
    @Override public long firstWindowTabAt() { return tab; }
    @Override public boolean requestNavigationEvidence(int display, BooleanSupplier current) {
        check(display == 2 && current.getAsBoolean(), "wrong evidence target");
        refreshes++;
        return true;
    }

    private static String activity(int n, int display, String pkg, String name, String frame) {
        return "  Window #" + n + " Window{abc u0 " + pkg + "/" + pkg + name + "}:\n"
                + "    mDisplayId=" + display + " stackId=" + n + " mSession=Session{abc}\n"
                + "    mOwnerUid=1000 package=" + pkg + " appop=NONE\n"
                + "    mAttrs={(0,0) ty=BASE_APPLICATION fmt=TRANSLUCENT}\n"
                + "    mHasSurface=true isReadyForDisplay()=true mWindowRemovalAllowed=false\n"
                + "    mFrame=" + frame + " last=[0,0][0,0]\n    isOnScreen=true\n";
    }

    // The observed lower stock HUD window ends at 906. This is not Natro's 910px bottom.
    private String dump(String marker) {
        return marker + "_BEGIN\nWINDOW MANAGER WINDOWS (dumpsys window windows)\n"
                + activity(0, 0, "synthetic.main", ".Home", "[0,0][1760,720]")
                + activity(1, 3, "synthetic.passenger", ".Home", "[0,0][1920,720]")
                + activity(2, 2, "com.ecarx.hud", ".hud.HomeActivity", "[0,720][728,906]")
                + activity(3, 2, "com.ecarx.dimmenu", ".MainActivity", "[728,720][1568,1032]")
                + (cameraWindow ? activity(4, 2, "synthetic.oem", ".Camera", "[0,0][1920,720]") : "")
                + "  mSystemBooted=true mDisplayEnabled=true\n  mDisplayFrozen=false windows=0\n"
                + (incomplete ? "" : marker + ":0");
    }

    @Override public void tryFirstWindow(int display, BooleanSupplier current, Consumer<FirstWindow> result) {
        check(display == 2 && current.getAsBoolean(), "stale inquiry");
        snapshots++;
        InstrumentColdWindowQuery q = new InstrumentColdWindowQuery();
        Matcher token = Pattern.compile("NATRO_EXIT_[a-f0-9]{32}").matcher(q.command(time));
        check(token.find(), "missing shell marker");
        String raw = dump(token.group());
        // Substitute only the Android host wiring of InstrumentDisplayLauncher.tryFirstWindow.
        after(delay, () -> {
            if (!current.getAsBoolean()) return;
            InstrumentColdWindowQuery.Result parsed = q.finish(raw, null, time);
            InstrumentColdWindowQuery.Result admission = q.atAdmission(parsed, time, 300);
            if (admission != VACANT) {
                result.accept(admission == OCCUPIED ? FirstWindow.BLOCKED : FirstWindow.UNAVAILABLE);
                return;
            }
            boolean[] attempted = {false};
            BooleanSupplier fresh = () -> current.getAsBoolean()
                    && q.atAdmission(parsed, time, attempted[0] ? 0 : 300) == VACANT;
            if (!panel.requestFirstWindow(display, fresh, () -> attempted[0] = true, ok -> {
                if (ok) ready++;
                result.accept(ok ? FirstWindow.READY : FirstWindow.FAILED);
            })) result.accept(FirstWindow.BLOCKED);
        });
    }

    @Override public void prepareDim(BooleanSupplier allowed, Runnable beforeSwitch, Consumer<Boolean> done) {
        check(allowed.getAsBoolean(), "invalid mode request");
        beforeSwitch.run();
        switches++;
        long ticket = wake.presentation.begin(time, "launch", allowed);
        check(ticket != 0, "no command ticket");
        wake.presentation.sent(ticket, true);
        after(1500, () -> wake.presentation.deadline(ticket));
        if (reply) after(100, () -> wake.action(35, time));
        after(300, () -> done.accept(allowed.getAsBoolean()
                && InstrumentPanelLaunchCoordinator.dimPrepared(true, 3)));
    }

    @Override public void startPanel(int display, BooleanSupplier current, BooleanSupplier allowed,
                                     Consumer<Boolean> done) {
        check(current.getAsBoolean() && allowed.getAsBoolean() && display == 2, "invalid target");
        launches++;
        window = new WindowState(true, true, true, true, false, display, 1920, 720);
        long ticket = wake.presentation.currentFrameTicket();
        done.accept(true);
        if (draw) after(75, () -> {
            if (!current.getAsBoolean()) return;
            window = new WindowState(true, true, true, true, true, display, 1920, 720);
            wake.presentation.drawn(ticket);
            panel.windowChanged();
        });
    }

    private void cold(long[] t, boolean delayedTab) {
        wake.watch(2);
        wake.vendor(null, false, false, false);
        until(t[0]);
        check(!wake.admitLaunch(true, false, "integration-host", false, time), "premature host start");
        until(t[1]);
        wake.ignition(DriverClimateIgnitionPolicy.DRIVE);
        until(t[2]);
        if (!delayedTab) tab = time;
        wake.vendor(null, true, true);
        until(t[4]);
        wake.action(33, t[3]);
        until(t[5]);
        check(!wake.admitLaunch(true, false, BOOT, true, time), "33 ignored");
        until(t[6]);
        check(refreshes == 1 && snapshots == 0 && launches == 0, "refresh alone launched panel");
    }

    private void health() { wake.navigationHealth(1, time, time); }
    private void finishOnce(int reads) {
        step(2000);
        health();
        step(16000);
        check(snapshots == reads && switches == 1 && launches == 1 && ready == 1
                && wake.presentation.matched() && !panel.isPending(), "expected one matching frame");
    }
    private void held(int reads) {
        step(2000);
        health();
        step(16000);
        check(snapshots == reads && switches == 0 && launches == 0 && !wake.presentation.matched()
                && !panel.isPending(), "expected withdrawal");
    }
    private static void test(String name, String detail, Consumer<ClusterBench> run) {
        ClusterBench b = new ClusterBench();
        String status = "PASS";
        try { run.accept(b); }
        catch (RuntimeException | AssertionError e) {
            status = "FAIL";
            detail = (e + " / " + b.last).replaceAll("[\\t\\r\\n]", " ");
        }
        System.out.println("cluster." + name + "\t" + status + "\t" + detail
                + " [WM=" + b.snapshots + ", DIM=" + b.switches + ", Activity=" + b.launches
                + ", ready=" + b.ready + ", matched=" + b.wake.presentation.matched() + "]");
    }

    public static void main(String[] args) {
        test("first_402", "Ранний 33, первый порядок событий 4.0.2", b -> {
            b.cold(FIRST, false); b.health(); b.finishOnce(1);
        });
        test("second_402", "Ранний 33, второй порядок событий 4.0.2", b -> {
            b.cold(SECOND, false); b.health(); b.finishOnce(1);
        });
        test("late_tab", "Три чтения до вкладки сохраняют бюджет", b -> {
            b.cold(FIRST, true);
            for (int i = 0; i < 3; i++) { b.health(); b.step(15000); }
            b.tab = b.time; b.wake.vendor(null, true, true); b.step(200);
            b.wake.navigationHealth(1, b.tab, b.time);
            check(b.snapshots == 0, "tab barrier bypassed");
            b.health(); b.finishOnce(1);
        });
        test("camera_present", "Чужое окно камеры остаётся владельцем", b -> {
            b.cold(FIRST, false); b.cameraWindow = true; b.health(); b.step(100);
            b.cameraWindow = false; b.held(1);
        });
        test("reverse_released", "После камеры требуется свежее чтение", b -> {
            b.cold(FIRST, false); b.wake.vehiclePriority(true); b.health(); b.step(1000);
            b.wake.vehiclePriority(false); b.step(50);
            b.wake.navigationHealth(1, b.time - 51, b.time);
            check(b.snapshots == 0, "used pre-release snapshot");
            b.health(); b.finishOnce(1);
        });
        test("reverse_during_prepare", "Камера прерывает подготовку до запуска Activity", b -> {
            b.cold(FIRST, false); b.health(); b.step(80); b.wake.vehiclePriority(true);
            b.step(2000); b.wake.vehiclePriority(false); b.health(); b.step(16000);
            check(b.switches == 1 && b.snapshots == 1 && b.launches == 0 && !b.panel.isPending()
                    && !b.wake.presentation.matched(), "stale launch survived camera");
        });
        for (int mode : new int[]{2, 4}) {
            test("mode_" + mode, "Приоритет штатного режима " + mode + " во время снимка", b -> {
                b.cold(FIRST, false); b.health(); b.step(10);
                b.wake.navigationHealth(mode, b.time, b.time); b.held(1);
            });
        }
        test("off", "Выключение зажигания отзывает ожидающий снимок", b -> {
            b.cold(FIRST, false); b.health(); b.step(10);
            b.wake.ignition(DriverClimateIgnitionPolicy.OFF); b.held(1);
        });
        test("exit_twice", "Повторный выход 33 закрывает допуск", b -> {
            b.cold(FIRST, false); b.wake.action(33, b.time); b.health(); b.held(0);
        });
        test("display_absent", "Нет подмены отсутствующего дисплея 2", b -> {
            b.cold(FIRST, false); b.displayConnected = false; b.health(); b.held(1);
        });
        test("lost_reply", "Локальный кадр без ответа 35 не доказывает разрешение", b -> {
            b.cold(FIRST, false); b.reply = false; b.health(); b.step(1700);
            b.wake.action(35, b.time);
            check(b.ready == 1 && !b.wake.presentation.matched(), "late 35 accepted");
        });
        test("lost_frame", "Разрешение 35 без отрисовки не закрывает проверку", b -> {
            b.cold(FIRST, false); b.draw = false; b.health(); b.step(17000); b.health(); b.step(2000);
            check(b.ready == 0 && b.launches == 1 && !b.wake.presentation.matched()
                    && !b.panel.isPending(), "accepted undrawn window");
        });
        test("snapshot_budget", "Три оборванных снимка исчерпывают бюджет", b -> {
            b.cold(FIRST, false); b.incomplete = true;
            for (int i = 0; i < 3; i++) { b.health(); b.step(500); }
            b.incomplete = false; b.held(3);
        });
        test("expiry_1201", "1201 мс не оставляют запаса на подготовку, нужен новый снимок", b -> {
            b.cold(FIRST, false); b.delay = 1201; b.health(); b.step(1300);
            check(b.switches == 0, "expired evidence used");
            b.delay = 40; b.health(); b.finishOnce(2);
        });
        test("expiry_1200", "1200 мс плюс 300 мс на подготовку укладываются в срок", b -> {
            b.cold(FIRST, false); b.delay = 1200; b.health(); b.finishOnce(1);
        });
        test("white_bar", "Скрытие белой полосы разрешено только при выбранной опции в режиме 3", b -> {
            for (int mode : new int[]{-1, 0, 1, 2, 3, 4, 1}) {
                boolean hidden = InstrumentOemPolicy.suppressWhiteBar(true, mode);
                check(hidden == (mode == 3) && !InstrumentOemPolicy.suppressWhiteBar(false, mode),
                        "incorrect suppression in " + mode);
                check(InstrumentOemPolicy.whiteBarAppOp(hidden).equals(mode == 3 ? "ignore" : "allow"),
                        "incorrect AppOps intent");
            }
        });
    }
}
