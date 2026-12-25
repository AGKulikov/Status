/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import android.app.ActivityManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Display;

import androidx.annotation.NonNull;

import java.lang.reflect.Method;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.navigation.NavigationHudEndpointService;
import dezz.status.widget.servicemode.ServiceModeRuntime;

/** Restores only the dedicated instrument task; the Natro process remains alive. */
public final class InstrumentDisplayLauncher {
    private static final String TAG = "InstrumentLauncher";
    private static final int DIM_NAVIGATION_MODE = 3;
    private static final int DIM_STOCK_MODE = 1;
    private static final long DIM_MODE_TO_WAKE_MS = 100L;
    private static final long DIM_WAKE_TO_TASK_RESET_MS = 200L;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ThreadPoolExecutor DIM_LANE = createDimLane();
    // The coordinator and display subscription are owned by MAIN. The worker only reads its
    // cancellation predicate and posts results; it never changes launch admission state.
    private static InstrumentPanelLaunchCoordinator coordinator;
    private static InstrumentPanelCloseCoordinator closing;
    private static volatile long panelEpoch;
    private static volatile long kx11WindowEpoch;
    private static DisplayManager watchedDisplays;
    private static int watchedDisplayId = -1;
    private static String watchedDisplayIdentity;
    private static Context owner;
    private static boolean lockedBoot;

    private static final DisplayManager.DisplayListener DISPLAY_LISTENER =
            new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) { displayChanged(id); }
        @Override public void onDisplayChanged(int id) { displayChanged(id); }
        @Override public void onDisplayRemoved(int id) { displayChanged(id); }
    };

    private InstrumentDisplayLauncher() {}

    /** BootReceiver and request() run on MAIN. No SDK calls or startup work here. */
    public static void noteLockedBoot() { lockedBoot = true; }

    public static void reconcileAutomatic(@NonNull Context context) {
        reconcileAutomatic(context, "automatic");
    }

    public static void reconcileAutomatic(@NonNull Context context, @NonNull String reason) {
        Context app = applicationContext(context);
        onMain(() -> request(app, true, !"ui-bootstrap".equals(reason), reason));
    }

    public static void apply(@NonNull Context context) {
        if (new InstrumentPanelStore(context).isEnabled()) launch(context);
        else close(context);
    }

    public static void launch(@NonNull Context context) {
        Context app = applicationContext(context);
        onMain(() -> request(app, false, true, "manual"));
    }

    private static void request(Context app, boolean automatic, boolean reassertDim,
                                String reason) {
        if (ServiceModeRuntime.isHidden()) return;
        owner = app;
        updateDisplayWatch(app);
        boolean powerCycle = reason.contains("QUICKBOOT_POWERON");
        InstrumentOemController.get(app).watchPanel(watchedDisplayId, powerCycle || "display-ready".equals(reason));
        if (coordinator == null) {
            coordinator = new InstrumentPanelLaunchCoordinator(new LaunchHost(app),
                    new InstrumentPanelLaunchCoordinator.Scheduler() {
                @Override public long now() { return SystemClock.uptimeMillis(); }
                @Override public void after(long delay, Runnable task) {
                    MAIN.postDelayed(task, delay);
                }
            });
        }
        // A real power-cycle event supersedes work admitted against the previous vendor state.
        if (powerCycle) {
            panelEpoch++;
            coordinator.cancel("quickboot");
            InstrumentPanelActivity.finishForDisplayRestore();
            finishStalePanelTask(app, -1);
        }
        InstrumentPanelStore store = new InstrumentPanelStore(app);
        if (store.isEnabled() && (!automatic || store.isAutostart())) {
            if (closing != null) closing.cancel();
            NavigationHudEndpointService.ensureClusterEndpointStarted(app);
        }
        if (store.isEnabled() && (!automatic || store.isAutostart())
                && (automatic || !coordinator.isPending() || coordinator.automaticPending())) {
            boolean ready = InstrumentPanelActivity.windowState().readyFor(store.load().displayId);
            if (!InstrumentOemController.get(app).admitLaunch(automatic, ready, reason, lockedBoot)) return;
            if (!automatic && coordinator.automaticPending()) coordinator.cancel("manual_override");
        }
        coordinator.request(automatic, reassertDim, reason);
    }

    static boolean launchPending() { return coordinator != null && coordinator.isPending(); }

    static boolean interruptLaunch(String reason) {
        boolean automatic = launchPending() && coordinator.automaticPending();
        if (launchPending()) {
            panelEpoch++;
            coordinator.cancel(reason);
        }
        return automatic;
    }

    /** Wheel selection is a user decision. Relinquish the driver display until a new cycle
     * or explicit Natro selection, even if the requested app also uses mode 3. */
    public static void driverSelectedOtherApp() {
        onMain(InstrumentOemController::driverSelectedOtherApp);
    }

    public static void close(@NonNull Context context) {
        Context app = applicationContext(context);
        onMain(() -> {
            if (!ServiceModeRuntime.isHidden()) closeOnMain(app, null);
        });
    }

    /** Temporarily release the Natro panel without changing its saved enable or autostart bits. */
    public static void suspendForServiceMode(@NonNull Context context, @NonNull Consumer<Boolean> done) {
        Context app = applicationContext(context);
        onMain(() -> {
            if (!ServiceModeRuntime.isHidden()) { done.accept(false); return; }
            closeOnMain(app, done);
        });
    }

    private static void closeOnMain(Context app, Consumer<Boolean> completion) {
        boolean suspending = completion != null;
        boolean active = InstrumentPanelActivity.isActive() || launchPending()
                || (closing != null && closing.isPending());
        owner = app;
        panelEpoch++;
        if (coordinator != null) coordinator.cancel(suspending ? "service-mode" : "closed");
        stopDisplayWatch();
        if (suspending) InstrumentOemController.displayInvalidated();
        else InstrumentOemController.get(app).watchPanel(-1, false);
        if (closing != null) closing.cancel();
        if (suspending && !active) {
            // A saved preference alone does not establish ownership of the driver display.
            NavigationHudEndpointService.disableClusterProjection();
            completion.accept(true);
            return;
        }
        CloseHost host = new CloseHost(app, suspending);
        closing = new InstrumentPanelCloseCoordinator(host,
                new InstrumentPanelLaunchCoordinator.Scheduler() {
            @Override public long now() { return SystemClock.uptimeMillis(); }
            @Override public void after(long delay, Runnable task) { MAIN.postDelayed(task, delay); }
        });
        closing.close(suspending ? ok -> completion.accept(ok && host.tokenRevoked) : null);
    }

    private static final class CloseHost implements InstrumentPanelCloseCoordinator.Host {
        private final Context app;
        private final boolean suspending;
        private volatile boolean tokenRevoked;
        private volatile long ownerObservedAt;
        CloseHost(Context app, boolean suspending) {
            this.app = app;
            this.suspending = suspending;
        }

        private boolean stillOff() {
            return suspending ? ServiceModeRuntime.isHidden() : !new InstrumentPanelStore(app).isEnabled();
        }

        @Override public void finishPanel() {
            NavigationHudEndpointService.disableClusterProjection();
            InstrumentPanelActivity.finishForExplicitClose();
            // Synchronous task removal belongs to this MAIN event. An old worker must never
            // enumerate and remove a new task created after the next ON event.
            finishStalePanelTask(app, -1);
        }

        @Override public void revokeToken(BooleanSupplier current, Runnable done) {
            execute(() -> {
                if (!current.getAsBoolean()) return;
                try {
                    new InstrumentPanelStore(app).revokeLaunchToken();
                    tokenRevoked = true;
                }
                catch (RuntimeException failure) {
                    trace("token revoke failed=" + failure.getClass().getSimpleName());
                }
                MAIN.post(done);
            }, () -> trace("close worker unavailable"));
        }

        @Override public void readOwner(BooleanSupplier current,
                Consumer<InstrumentPanelCloseCoordinator.Owner> done) {
            int display = new InstrumentPanelStore(app).load().displayId;
            InstrumentOwnerQuery query = new InstrumentOwnerQuery();
            // Same read-only ownership source as OEM navigation recovery. No task manipulation
            // or package stop is delegated to shell; unavailable ownership preserves DIM.
            dezz.status.widget.shell.PrivilegedShell.get(app).runCommand(
                    () -> {
                        if (!current.getAsBoolean()) return null;
                        return query.command(SystemClock.uptimeMillis());
                    }, (output, error) -> {
                if (!current.getAsBoolean()) return;
                InstrumentOwnerQuery.Observation observed = query.finish(output, error,
                        SystemClock.uptimeMillis(), display, app.getPackageName());
                ownerObservedAt = observed.observedAt;
                trace("close owner snapshot " + observed.description);
                done.accept(observed.owner);
            });
        }

        @Override public void restoreDim(BooleanSupplier current, Consumer<Boolean> done) {
            execute(() -> {
                if (!current.getAsBoolean() || !stillOff()) return;
                if (suspending) {
                    Integer mode = readDimMode(app);
                    if (callActive(app) || !(Integer.valueOf(DIM_NAVIGATION_MODE).equals(mode)
                            || Integer.valueOf(DIM_STOCK_MODE).equals(mode))) {
                        trace("service mode preserved DIM due to priority or unknown mode=" + mode);
                        MAIN.post(() -> done.accept(false));
                        return;
                    }
                    if (!current.getAsBoolean() || !stillOff()) return;
                }
                if (SystemClock.uptimeMillis() - ownerObservedAt > InstrumentOwnerQuery.MAX_AGE_MS) {
                    MAIN.post(() -> done.accept(false));
                    trace("close preserved DIM: owner snapshot expired in worker queue");
                    return;
                }
                boolean switched = switchDimMode(app, DIM_STOCK_MODE);
                Integer actual = readDimMode(app);
                if (!current.getAsBoolean() || !stillOff()) return;
                // mNavi's matching release for DIM(2,8,8,[1]); keep it on the same serial lane
                // as wake so a superseded OFF can never run after the next generation's wake.
                boolean released = Integer.valueOf(DIM_STOCK_MODE).equals(actual)
                        && sendDimPresentation(app, false);
                MAIN.post(() -> {
                    trace("panel closed dim accepted=" + switched + " readback=" + actual
                            + " release_sent=" + released + " physical_effect=unobserved");
                    done.accept(released);
                });
            }, () -> trace("close worker unavailable"));
        }

        @Override public void trace(String message) {
            InstrumentDisplayLauncher.trace(message);
            if (suspending) return; // The service-mode caller reports any partial result.
            if (message.startsWith("close preserved DIM owner=UNKNOWN") || message.contains("timeout")
                    || message.equals("close DIM stock readback=false")) {
                dezz.status.widget.diagnostics.CausalDiagnostics.capture("instrument_close_unconfirmed", false);
                android.widget.Toast.makeText(app,
                        "Панель закрыта. Возврат штатной приборки не подтверждён; подробности в диагностике.",
                        android.widget.Toast.LENGTH_LONG).show();
            }
        }
    }

    /** Authorization is durable, single-use and off the main Looper, including onNewIntent. */
    static void authorize(Context context, String candidate, Consumer<Boolean> completion) {
        Context app = applicationContext(context);
        long admissionEpoch = panelEpoch;
        execute(() -> {
            boolean accepted;
            try { accepted = admissionEpoch == panelEpoch
                    && new InstrumentPanelStore(app).consumeLaunchToken(candidate); }
            catch (RuntimeException failure) {
                trace("authorization failed=" + failure.getClass().getSimpleName());
                accepted = false;
            }
            boolean result = accepted;
            MAIN.post(() -> completion.accept(result && admissionEpoch == panelEpoch));
        }, () -> completion.accept(false));
    }

    static void windowChanged() {
        onMain(() -> {
            if (currentKx11Window() < 0) kx11WindowEpoch++;
            if (coordinator != null) coordinator.windowChanged();
            InstrumentOemController.panelWindowChanged();
        });
    }

    private static boolean coldDisplayOn(Context app, int displayId) {
        DisplayManager manager = app.getSystemService(DisplayManager.class);
        Display display = manager == null ? null : manager.getDisplay(displayId);
        return display != null && display.isValid() && display.getState() == Display.STATE_ON;
    }

    /** One read-only snapshot taken off MAIN after a pre-boot withdrawal.
     * Only the coordinator may switch mode and launch the actual task. */
    static void tryFirstWindow(Context app, int display, BooleanSupplier current,
            Consumer<InstrumentWakeRecovery.FirstWindow> result) {
        if (display != 2 || coordinator == null || !canRefresh(app, display, true) || !coldDisplayOn(app, display)
                || InstrumentPanelActivity.windowState().alive || !current.getAsBoolean()) {
            result.accept(InstrumentWakeRecovery.FirstWindow.BLOCKED);
            return;
        }
        long epoch = panelEpoch;
        long deadline = SystemClock.elapsedRealtime() + 4_000;
        BooleanSupplier valid = () -> epoch == panelEpoch && current.getAsBoolean()
                && SystemClock.elapsedRealtime() <= deadline;
        InstrumentColdWindowQuery query = new InstrumentColdWindowQuery();
        AtomicBoolean terminal = new AtomicBoolean();
        Consumer<InstrumentWakeRecovery.FirstWindow> complete = outcome -> {
            if (terminal.compareAndSet(false, true)) result.accept(outcome);
        };
        AtomicBoolean answered = new AtomicBoolean();
        Runnable unavailable = () -> complete.accept(InstrumentWakeRecovery.FirstWindow.UNAVAILABLE);
        // The shell queue may be occupied by unrelated boot work. A delayed response
        // cannot consume the next sample or leave this controller permanently busy.
        MAIN.postDelayed(() -> {
            // The DRIVE deadline may have elapsed while waiting for the shell.
            // Retire even that read. The result callback fences the exact ticket.
            if (terminal.get()) return;
            if (coordinator != null) coordinator.expireFirstPreparation(valid);
            if (coordinator == null || !coordinator.firstWindowPending()) unavailable.run();
        }, 4_100);
        try {
            dezz.status.widget.shell.PrivilegedShell.get(app).runCommand(
                    () -> valid.getAsBoolean() ? query.command(SystemClock.elapsedRealtime()) : null,
                    (output, error) -> {
                if (!answered.compareAndSet(false, true) || terminal.get()) return;
                if (!valid.getAsBoolean()) { unavailable.run(); return; }
                execute(() -> {
                    InstrumentColdWindowQuery.Result parsed = query.finish(output, error,
                            SystemClock.elapsedRealtime());
                    MAIN.post(() -> {
                        if (!valid.getAsBoolean()) { unavailable.run(); return; }
                        // Both existing DIM waits must fit before Activity submission.
                        // Starting any later would change the mode with no usable proof
                        // left for the task, even on an otherwise idle device.
                        long waits = DIM_MODE_TO_WAKE_MS + DIM_WAKE_TO_TASK_RESET_MS;
                        InstrumentColdWindowQuery.Result proof = query.atAdmission(parsed,
                                SystemClock.elapsedRealtime(), waits);
                        trace("cold_window evidence=" + proof + " display=" + display
                                + " age_ms=" + query.age(SystemClock.elapsedRealtime())
                                + (proof == InstrumentColdWindowQuery.Result.OCCUPIED
                                    ? " conflict=" + query.conflict() : "") + query.detail());
                        // Occupancy may clear independently during boot. A lost display,
                        // another launch or an explicit change must still stop observation.
                        if (!canRefresh(app, display, true) || !coldDisplayOn(app, display)
                                || InstrumentPanelActivity.windowState().alive) {
                            complete.accept(InstrumentWakeRecovery.FirstWindow.BLOCKED);
                            return;
                        }
                        if (proof != InstrumentColdWindowQuery.Result.VACANT) {
                            if (proof == InstrumentColdWindowQuery.Result.OCCUPIED)
                                complete.accept(InstrumentWakeRecovery.FirstWindow.OCCUPIED);
                            else unavailable.run();
                            return;
                        }
                        // Reserve both waits. A successful DIM readback allows the
                        // same ticket to finish durable I/O, never to use an old dump.
                        AtomicBoolean attempted = new AtomicBoolean();
                        BooleanSupplier fresh = () -> valid.getAsBoolean()
                                && query.atAdmission(parsed, SystemClock.elapsedRealtime(), attempted.get() ? 0 : waits)
                                    == InstrumentColdWindowQuery.Result.VACANT;
                        if (!coordinator.requestFirstWindow(display, fresh, () -> attempted.set(true), valid, ok -> {
                            if (ok) complete.accept(InstrumentWakeRecovery.FirstWindow.READY);
                            else if (!attempted.get() && !fresh.getAsBoolean()) unavailable.run();
                            else complete.accept(InstrumentWakeRecovery.FirstWindow.FAILED);
                        })) {
                            // No command was attempted. A proof that expired while
                            // reading settings may retry only on a newer SDK sample.
                            complete.accept(fresh.getAsBoolean() ? InstrumentWakeRecovery.FirstWindow.BLOCKED
                                    : InstrumentWakeRecovery.FirstWindow.UNAVAILABLE);
                        }
                    });
                }, unavailable);
            });
        } catch (RejectedExecutionException busy) {
            unavailable.run();
        }
    }

    /** MAIN. The epoch changes on detach, stop, loss of visibility or a different rectangle. */
    static long currentKx11Window() {
        InstrumentPanelLaunchCoordinator.WindowState window = InstrumentPanelActivity.windowState();
        return window.readyFor(2) && window.width == 1920 && window.height == 720 ? kx11WindowEpoch : -1;
    }

    static long retainedWindow(Context app, int display) {
        if (display != 2 || !canRefresh(app, display, false) || !coldDisplayOn(app, display)) return -1;
        return currentKx11Window();
    }

    /** A live MY_PACKAGE_REPLACED can receive 35 twice and no tab callback.
     * Never guess a tab or issue a mode change. Require the new panel as
     * the only foreground window in the driver rectangle, then the existing
     * independent task, call, mode, epoch and power checks before sending. */
    static void verifyUpdatedWindow(Context app, int display, long window, BooleanSupplier current,
                                    Consumer<Boolean> done) {
        BooleanSupplier live = () -> current.getAsBoolean() && window == kx11WindowEpoch;
        if (window < 0 || !live.getAsBoolean() || retainedWindow(app, display) != window) {
            done.accept(false);
            return;
        }
        InstrumentColdWindowQuery query = InstrumentColdWindowQuery.afterUpdate(app.getPackageName());
        AtomicBoolean answered = new AtomicBoolean();
        try {
            dezz.status.widget.shell.PrivilegedShell.get(app).runCommand(
                    () -> live.getAsBoolean() ? query.command(SystemClock.elapsedRealtime()) : null,
                    (output, error) -> {
                if (!answered.compareAndSet(false, true) || !live.getAsBoolean()) return;
                execute(() -> {
                    InstrumentColdWindowQuery.Result result = query.finish(output, error,
                            SystemClock.elapsedRealtime());
                    MAIN.post(() -> {
                        if (!live.getAsBoolean()) return;
                        BooleanSupplier fresh = () -> live.getAsBoolean() && query.fresh(SystemClock.elapsedRealtime());
                        trace("package_return tab_unobserved=true evidence=" + result
                                + " age_ms=" + query.age(SystemClock.elapsedRealtime())
                                + " conflict=" + query.conflict() + query.detail());
                        if (result != InstrumentColdWindowQuery.Result.OWNED || !fresh.getAsBoolean()) {
                            done.accept(false);
                            return;
                        }
                        restoreRetained(app, display, window, fresh, done);
                    });
                }, () -> done.accept(false));
            });
        } catch (RejectedExecutionException unavailable) {
            done.accept(false);
        }
    }

    /** No missing-window recovery, mode change or task start is allowed on this path. */
    static void restoreRetained(Context app, int display, long window, BooleanSupplier current,
                                Consumer<Boolean> done) {
        BooleanSupplier live = () -> current.getAsBoolean() && window == kx11WindowEpoch;
        if (window < 0 || !live.getAsBoolean() || retainedWindow(app, display) != window) {
            done.accept(false);
            return;
        }
        InstrumentPanelActivity.afterFreshFrame(display, () -> {
            if (!live.getAsBoolean() || retainedWindow(app, display) != window) {
                done.accept(false);
                return;
            }
            trace("vehicle_return fresh_draw_before_owner=true physical_pixels=unobserved");
            refreshAfterFrame(app, display, live, () -> false, true, done);
        });
    }

    /** A late ignition may leave the live Android window invisible on the physical panel.
     * Refresh only mode 3. A missing window additionally requires a vacant panel region,
     * confirmed navigation tab and confirmed closed control center. */
    static void refreshPresentation(Context app, int display, BooleanSupplier current,
                                    BooleanSupplier navigationPriority, Consumer<Boolean> done) {
        if (!current.getAsBoolean()) return;
        if (!InstrumentPanelActivity.windowState().readyFor(display)) {
            refreshAfterFrame(app, display, current, navigationPriority, false, done);
            return;
        }
        long epoch = kx11WindowEpoch;
        InstrumentPanelActivity.afterFreshFrame(display, () -> {
            if (!current.getAsBoolean()) return;
            if (epoch != kx11WindowEpoch || !canRefresh(app, display, false)) {
                done.accept(false);
                return;
            }
            trace("wake fresh_draw_before_owner=true physical_pixels=unobserved");
            refreshAfterFrame(app, display, current, navigationPriority, false, done);
        });
    }

    private static void refreshAfterFrame(Context app, int display, BooleanSupplier current,
                                    BooleanSupplier navigationPriority, boolean retainedOnly, Consumer<Boolean> done) {
        if (!current.getAsBoolean()) return;
        // A simultaneous normal launch owns the DIM lane until it finishes. The wake
        // coordinator's deadline invalidates this callback if launch or Binder hangs.
        if (coordinator != null && coordinator.isPending()) {
            if (retainedOnly) { done.accept(false); return; }
            MAIN.postDelayed(() -> refreshPresentation(app, display, current, navigationPriority, done), 500);
            return;
        }
        long epoch = panelEpoch;
        long windowEpoch = kx11WindowEpoch;
        boolean missing = !InstrumentPanelActivity.windowState().readyFor(display);
        BooleanSupplier valid = () -> current.getAsBoolean() && epoch == panelEpoch
                && (!missing || (!retainedOnly && navigationPriority.getAsBoolean()));
        if (!valid.getAsBoolean() || !canRefresh(app, display, missing)) {
            trace("wake skipped reason=panel_not_ready display=" + display);
            done.accept(false);
            return;
        }
        InstrumentOwnerQuery query = new InstrumentOwnerQuery();
        AtomicBoolean consumed = new AtomicBoolean();
        try {
            dezz.status.widget.shell.PrivilegedShell.get(app).runCommand(
                    () -> valid.getAsBoolean() ? query.command(SystemClock.elapsedRealtime()) : null,
                    (output, error) -> {
                if (!consumed.compareAndSet(false, true)) return;
                if (!valid.getAsBoolean()) { done.accept(false); return; }
                InstrumentOwnerQuery.Observation result = query.finish(output, error,
                        SystemClock.elapsedRealtime(), display, app.getPackageName());
                boolean permitted = missing ? result.panelRegionVacant
                        : result.mayRefresh(InstrumentPanelActivity.windowState(), display);
                trace("wake owner_check missing=" + missing + " permitted=" + permitted
                        + " vacant=" + result.panelRegionVacant + " " + result.wakeDescription);
                if (!permitted || !canRefresh(app, display, missing)) {
                    trace("wake skipped reason=" + (permitted ? "window_changed" : "owner_gate"));
                    done.accept(false);
                    return;
                }
                execute(() -> {
                    BooleanSupplier allowed = () -> valid.getAsBoolean()
                            && (!result.lowerOemTasks || windowEpoch == kx11WindowEpoch)
                            && SystemClock.elapsedRealtime() - result.observedAt <= InstrumentOwnerQuery.MAX_AGE_MS
                            && autoEnabled(app, display) && (retainedOnly
                                    ? coldDisplayOn(app, display) : usableDisplay(app, display));
                    if (!allowed.getAsBoolean()) {
                        trace("wake skipped reason=owner_expired_or_window_changed");
                        MAIN.post(() -> done.accept(false));
                        return;
                    }
                    Integer before = readDimMode(app);
                    if (!Integer.valueOf(DIM_NAVIGATION_MODE).equals(before) || callActive(app)
                            || !allowed.getAsBoolean()) {
                        trace("wake skipped reason=mode_or_priority_or_stale mode=" + before);
                        MAIN.post(() -> done.accept(false));
                        return;
                    }
                    // When OEM stacks share a full display container, only refresh the existing
                    // presentation. Do not submit a layout change, start a task or touch AppOps.
                    boolean layout = !retainedOnly && !result.lowerOemTasks;
                    PresentationAttempt observation = retainedOnly ? null : new PresentationAttempt("wake", valid);
                    boolean accepted = layout && switchDimMode(app, DIM_NAVIGATION_MODE);
                    SystemClock.sleep(DIM_MODE_TO_WAKE_MS);
                    Integer mode = readDimMode(app);
                    boolean allowedNow = Integer.valueOf(DIM_NAVIGATION_MODE).equals(mode)
                            && !callActive(app) && allowed.getAsBoolean();
                    if (retainedOnly && allowedNow)
                        observation = new PresentationAttempt("vehicle_return", valid);
                    boolean sent = allowedNow && valid.getAsBoolean() && sendDimPresentation(app, true);
                    if (observation != null) observation.result(sent);
                    trace("wake own=" + result.panelOwnsDisplay + " lower_oem_tasks=" + result.lowerOemTasks
                            + " layout_requested=" + layout + " vacant=" + result.panelRegionVacant
                            + " retained_only=" + retainedOnly + " before=" + before + " layout_result="
                            + (layout ? Boolean.toString(accepted) : "not_requested")
                            + " readback=" + mode + " sent=" + sent + " physical_effect=unobserved");
                    if (sent && missing) SystemClock.sleep(DIM_WAKE_TO_TASK_RESET_MS);
                    MAIN.post(() -> {
                        if (!sent || !valid.getAsBoolean()) { done.accept(false); return; }
                        if (missing && canRefresh(app, display, true) && coordinator != null) {
                            // Keep the token guard alive through durable I/O, then consume it.
                            boolean admitted = coordinator.recoverPreparedPanel(display, allowed);
                            if (admitted) {
                                MAIN.postDelayed(() -> done.accept(
                                        InstrumentPanelActivity.windowState().readyFor(display)), 2_000L);
                                return;
                            }
                        }
                        boolean ready = canRefresh(app, display, false);
                        if (ready) InstrumentPanelActivity.requestWakeFrame(display);
                        done.accept(ready);
                    });
                }, () -> done.accept(false));
            });
        } catch (RejectedExecutionException unavailable) {
            trace("wake skipped reason=owner_queue_busy");
            done.accept(false);
        }
    }

    // Enqueue the boundary BEFORE calling the SDK. A synchronous reply on Binder can arrive
    // before switchNaviMode returns. Never block MAIN waiting for registration or readback.
    private static final class PresentationAttempt {
        private long ticket; // read and written on MAIN
        PresentationAttempt(String source, BooleanSupplier current) {
            long at = SystemClock.uptimeMillis();
            MAIN.post(() -> ticket = InstrumentOemController.beginPresentation(at, source, current));
        }
        void result(boolean sent) {
            MAIN.post(() -> InstrumentOemController.presentationSent(ticket, sent));
        }
    }

    private static boolean callActive(Context app) {
        try {
            android.media.AudioManager audio = app.getSystemService(android.media.AudioManager.class);
            return audio == null || audio.getMode() != android.media.AudioManager.MODE_NORMAL;
        } catch (RuntimeException unavailable) {
            return true;
        }
    }

    private static boolean autoEnabled(Context app, int display) {
        if (ServiceModeRuntime.isHidden()) return false;
        InstrumentPanelStore store = new InstrumentPanelStore(app);
        return store.isEnabled() && store.isAutostart() && store.load().displayId == display;
    }

    private static boolean canRefresh(Context app, int display, boolean missing) {
        InstrumentPanelLaunchCoordinator.WindowState window = InstrumentPanelActivity.windowState();
        return watchedDisplayId == display && autoEnabled(app, display)
                && (coordinator == null || !coordinator.isPending()) && usableDisplay(app, display)
                && (missing ? !window.alive || !window.started || !window.attached : window.readyFor(display));
    }

    /** Repair only the verified mode reset; do not recreate a healthy Activity or wake DIM. */
    static void restoreNavigationMode(Context app, BooleanSupplier allowed, Consumer<Boolean> done) {
        execute(() -> {
            if (!allowed.getAsBoolean() || !new InstrumentPanelStore(app).isEnabled()) {
                MAIN.post(() -> done.accept(false)); return;
            }
            Integer before = readDimMode(app);
            boolean accepted = false;
            if (Integer.valueOf(1).equals(before) && !callActive(app) && allowed.getAsBoolean()
                    && new InstrumentPanelStore(app).isEnabled())
                accepted = switchDimMode(app, DIM_NAVIGATION_MODE);
            Integer after = readDimMode(app);
            boolean verified = Integer.valueOf(3).equals(after);
            trace("navigation repair before=" + before + " accepted=" + accepted
                    + " after=" + after + " physical_effect=unobserved");
            MAIN.post(() -> done.accept(verified));
        }, () -> done.accept(false));
    }

    static void trace(String message) {
        Log.i(TAG, message);
        DiagnosticJournal.recordEarly(DiagnosticJournal.Level.INFO, "instrument-panel", message);
    }

    private static final class LaunchHost implements InstrumentPanelLaunchCoordinator.Host {
        private final Context app;
        LaunchHost(Context app) { this.app = app; }

        @Override public InstrumentPanelLaunchCoordinator.Settings settings() {
            InstrumentPanelStore store = new InstrumentPanelStore(app);
            return new InstrumentPanelLaunchCoordinator.Settings(
                    !ServiceModeRuntime.isHidden() && store.isEnabled(), store.isAutostart(), store.load().displayId);
        }

        @Override public boolean displayAvailable(int id) { return usableDisplay(app, id); }
        @Override public InstrumentPanelLaunchCoordinator.WindowState window() {
            return InstrumentPanelActivity.windowState();
        }
        @Override public void reloadPanel() { InstrumentPanelActivity.requestReload(); }
        @Override public void trace(String message) {
            InstrumentDisplayLauncher.trace(message);
            if (message.contains("window-not-ready") || message.contains("timeout"))
                dezz.status.widget.diagnostics.CausalDiagnostics.capture("instrument_launch_unconfirmed", false);
        }

        /** API 28 may have no per-display observation. Never substitute the center display. */
        private boolean foreignDashboard(int display) {
            if (display < 0) return false;
            dezz.status.widget.WidgetAccessibilityService service =
                    dezz.status.widget.WidgetAccessibilityService.getInstance();
            String owner = service == null ? null : service.getForegroundPackageOnDisplay(display);
            // KX11 keeps both OEM tasks in the lower region. DIM tab/center callbacks
            // independently suspend presentation while a stock menu is active.
            return owner != null && !app.getPackageName().equals(owner)
                    && !"com.ecarx.hud".equals(owner) && !"com.ecarx.dimmenu".equals(owner);
        }

        @Override public void prepareDim(BooleanSupplier allowed, Runnable beforeSwitch, Consumer<Boolean> completion) {
            int target = coordinator.automaticPending() ? watchedDisplayId : -1;
            boolean firstWindow = coordinator.firstWindowPending();
            execute(() -> {
                if (!allowed.getAsBoolean()) { MAIN.post(() -> completion.accept(false)); return; }
                Integer before = target < 0 ? null : readDimMode(app);
                if (Integer.valueOf(2).equals(before) || Integer.valueOf(4).equals(before)
                        || firstWindow && (!Integer.valueOf(DIM_STOCK_MODE).equals(before)
                                || !autoEnabled(app, target) || !coldDisplayOn(app, target))
                        || foreignDashboard(target) || callActive(app) || !allowed.getAsBoolean()) {
                    trace("dim prepare deferred mode=" + before + " reason=priority_or_stale");
                    MAIN.post(() -> completion.accept(false));
                    return;
                }
                beforeSwitch.run();
                PresentationAttempt observation = new PresentationAttempt("launch", allowed);
                boolean switched = switchDimMode(app, DIM_NAVIGATION_MODE);
                SystemClock.sleep(DIM_MODE_TO_WAKE_MS);
                if (!allowed.getAsBoolean()) { MAIN.post(() -> completion.accept(false)); return; }
                // Layout readback can lag switchNaviMode until the normal presentation
                // send. During transition accept only the original or requested mode.
                Integer during = firstWindow ? readDimMode(app) : null;
                boolean blocked = callActive(app) || foreignDashboard(target)
                        || firstWindow && (!autoEnabled(app, target) || !coldDisplayOn(app, target)
                                || !Integer.valueOf(DIM_NAVIGATION_MODE).equals(during)
                                    && !(switched && Integer.valueOf(DIM_STOCK_MODE).equals(during)));
                boolean wakeSent = !blocked && allowed.getAsBoolean() && sendDimPresentation(app, true);
                observation.result(wakeSent);
                SystemClock.sleep(DIM_WAKE_TO_TASK_RESET_MS);
                Integer actual = readDimMode(app);
                trace("dim prepared accepted=" + switched + " readback=" + actual
                        + " wake_sent=" + wakeSent + " physical_effect=unobserved");
                // Only layout readiness admits the window. A failed optional send remains
                // unconfirmed and cannot suppress the independent DRIVE recovery.
                boolean ready = !blocked && !callActive(app) && !foreignDashboard(target)
                        && (!firstWindow || wakeSent && Integer.valueOf(DIM_NAVIGATION_MODE).equals(actual))
                        && InstrumentPanelLaunchCoordinator.dimPrepared(switched, actual);
                MAIN.post(() -> completion.accept(ready));
            }, () -> completion.accept(false));
        }

        @Override public void startPanel(int displayId, BooleanSupplier current, BooleanSupplier allowed,
                                         BooleanSupplier coldProof, Consumer<Boolean> completion) {
            int target = coordinator.automaticPending() ? displayId : -1;
            boolean cold = coldProof != null;
            if (!allowed.getAsBoolean() || !usableDisplay(app, displayId)
                    || cold && (!coldDisplayOn(app, displayId) || InstrumentPanelActivity.windowState().alive)) {
                completion.accept(false);
                return;
            }
            // Never tear down an existing task on the strength of an expired read.
            if (!cold || coldProof.getAsBoolean()) finishStalePanelTask(app, displayId);
            long queued = SystemClock.elapsedRealtime();
            execute(() -> {
                if (!current.getAsBoolean()) {
                    MAIN.post(() -> completion.accept(false));
                    return;
                }
                long started = SystemClock.elapsedRealtime();
                final String launchToken;
                try { launchToken = new InstrumentPanelStore(app).issueLaunchToken(); }
                catch (RuntimeException failure) {
                    trace("token persistence failed=" + failure.getClass().getSimpleName());
                    MAIN.post(() -> completion.accept(false));
                    return;
                }
                long saved = SystemClock.elapsedRealtime();
                if (cold && (!current.getAsBoolean() || !preparedMode(target))) {
                    trace("cold_window token_rejected reason=revoked_or_priority");
                    MAIN.post(() -> completion.accept(false));
                    return;
                }
                long posted = SystemClock.elapsedRealtime();
                MAIN.post(() -> {
                    if (cold) trace("cold_window staged worker_ms=" + (started - queued)
                            + " token_ms=" + (saved - started) + " sdk_ms=" + (posted - saved)
                            + " main_ms=" + (SystemClock.elapsedRealtime() - posted));
                    if (!allowed.getAsBoolean() || !usableDisplay(app, displayId) || foreignDashboard(target)
                            || cold && (!coldDisplayOn(app, displayId) || InstrumentPanelActivity.windowState().alive)) {
                        completion.accept(false);
                        return;
                    }
                    if (cold && !coldProof.getAsBoolean()) {
                        recheckPrepared(displayId, current, allowed, launchToken, completion);
                        return;
                    }
                    submitPanel(displayId, launchToken, completion);
                });
            }, () -> completion.accept(false));
        }

        /** DIM worker only. Missing mode or unknown audio state vetoes the launch. */
        private boolean preparedMode(int displayId) {
            return Integer.valueOf(DIM_NAVIGATION_MODE).equals(readDimMode(app)) && !callActive(app)
                    && !foreignDashboard(displayId) && coldDisplayOn(app, displayId)
                    && autoEnabled(app, displayId);
        }

        /** Continue a single admitted launch after slow I/O. No second token, DIM
         * switch or presentation. The four-second transaction deadline still applies. */
        private void recheckPrepared(int displayId, BooleanSupplier current, BooleanSupplier allowed,
                                     String launchToken, Consumer<Boolean> completion) {
            if (!allowed.getAsBoolean() || !InstrumentOemController.preparedOwner(displayId, true)) {
                trace("cold_window recheck=denied reason=owner_or_budget");
                completion.accept(false);
                return;
            }
            InstrumentColdWindowQuery query = new InstrumentColdWindowQuery();
            AtomicBoolean answered = new AtomicBoolean();
            try {
                dezz.status.widget.shell.PrivilegedShell.get(app).runCommand(
                        () -> current.getAsBoolean() ? query.command(SystemClock.elapsedRealtime()) : null,
                        (output, error) -> {
                    if (!answered.compareAndSet(false, true)) return;
                    if (!current.getAsBoolean()) { completion.accept(false); return; }
                    execute(() -> {
                        InstrumentColdWindowQuery.Result proof = query.finish(output, error,
                                SystemClock.elapsedRealtime());
                        boolean modeReady = proof == InstrumentColdWindowQuery.Result.VACANT
                                && current.getAsBoolean() && preparedMode(displayId);
                        MAIN.post(() -> {
                            long now = SystemClock.elapsedRealtime();
                            trace("cold_window after_dim evidence=" + proof + " age_ms=" + query.age(now)
                                    + " mode_and_priority=" + modeReady
                                    + (proof == InstrumentColdWindowQuery.Result.OCCUPIED
                                        ? " conflict=" + query.conflict() : "") + query.detail());
                            if (!modeReady || !allowed.getAsBoolean()
                                    || !InstrumentOemController.preparedOwner(displayId, false)
                                    || !coldDisplayOn(app, displayId) || foreignDashboard(displayId)
                                    || InstrumentPanelActivity.windowState().alive
                                    || !query.fresh(SystemClock.elapsedRealtime()) || !current.getAsBoolean()) {
                                completion.accept(false);
                                return;
                            }
                            submitPanel(displayId, launchToken, completion);
                        });
                    }, () -> completion.accept(false));
                });
            } catch (RejectedExecutionException busy) {
                trace("cold_window recheck=queue_busy");
                completion.accept(false);
            }
        }

        private void submitPanel(int displayId, String launchToken, Consumer<Boolean> completion) {
            try {
                InstrumentPanelTaskLauncher.start(app, displayId, launchToken);
                trace("instrument task submitted route=public-batch-single display=" + displayId);
            } catch (RuntimeException failure) {
                trace("activity start failed=" + failure.getClass().getSimpleName()
                        + " display=" + displayId);
                completion.accept(false);
                return;
            }
            completion.accept(true);
        }
    }

    /** Keep a live task on its correct display. Reset only a dead, detached or misplaced panel. */
    private static void finishStalePanelTask(Context app, int displayId) {
        if (displayId >= 0) {
            InstrumentPanelLaunchCoordinator.WindowState state =
                    InstrumentPanelActivity.windowState();
            if (state.alive && state.started && state.attached
                    && state.displayId == displayId) return;
        }
        ActivityManager manager = app.getSystemService(ActivityManager.class);
        if (manager == null) return;
        try {
            for (ActivityManager.AppTask task : manager.getAppTasks()) {
                ActivityManager.RecentTaskInfo info = task.getTaskInfo();
                Intent baseIntent = info == null ? null : info.baseIntent;
                ComponentName component = baseIntent == null ? null : baseIntent.getComponent();
                if (component != null && app.getPackageName().equals(component.getPackageName())
                        && InstrumentPanelActivity.class.getName().equals(component.getClassName())) {
                    task.finishAndRemoveTask();
                    trace("removed stale instrument task id=" + info.id);
                }
            }
        } catch (RuntimeException failure) {
            trace("instrument task reset failed=" + failure.getClass().getSimpleName());
        }
    }

    private static boolean usableDisplay(Context app, int displayId) {
        DisplayManager manager = app.getSystemService(DisplayManager.class);
        Display display = manager == null ? null : manager.getDisplay(displayId);
        return display != null && display.isValid() && display.getState() != Display.STATE_OFF;
    }

    private static void updateDisplayWatch(Context app) {
        InstrumentPanelStore store = new InstrumentPanelStore(app);
        if (!store.isEnabled() || !store.isAutostart()) { stopDisplayWatch(); return; }
        DisplayManager manager = app.getSystemService(DisplayManager.class);
        int target = store.load().displayId;
        if (manager == watchedDisplays && target == watchedDisplayId) return;
        stopDisplayWatch();
        if (manager == null) return;
        watchedDisplays = manager;
        watchedDisplayId = target;
        watchedDisplayIdentity = displayIdentity(manager.getDisplay(target));
        manager.registerDisplayListener(DISPLAY_LISTENER, MAIN);
    }

    private static void stopDisplayWatch() {
        if (watchedDisplays != null) watchedDisplays.unregisterDisplayListener(DISPLAY_LISTENER);
        watchedDisplays = null;
        watchedDisplayId = -1;
        watchedDisplayIdentity = null;
    }

    private static void displayChanged(int displayId) {
        if (owner == null || watchedDisplays == null || displayId != watchedDisplayId) return;
        InstrumentPanelStore store = new InstrumentPanelStore(owner);
        if (!store.isEnabled() || !store.isAutostart()) { stopDisplayWatch(); return; }
        Display display = watchedDisplays.getDisplay(displayId);
        String identity = displayIdentity(display);
        if (Objects.equals(identity, watchedDisplayIdentity)) return;
        watchedDisplayIdentity = identity;
        trace("display changed id=" + displayId + " state="
                + (display == null ? "absent" : display.getState()));
        if (coordinator != null) coordinator.cancel("display-changed");
        panelEpoch++;
        InstrumentOemController.displayInvalidated();
        if (usableDisplay(owner, displayId)) {
            // Power/hotplug can invalidate the real window while Java references survive.
            InstrumentPanelActivity.finishForDisplayRestore();
            finishStalePanelTask(owner, -1);
            request(owner, true, true, "display-ready");
        }
    }

    private static String displayIdentity(Display display) {
        if (display == null) return null;
        String identity = display.getName();
        try {
            Object unique = Display.class.getMethod("getUniqueId").invoke(display);
            if (unique != null) identity = String.valueOf(unique);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // getUniqueId is hidden from the public Android SDK.
        }
        return identity + ":" + display.getState();
    }

    private static Object dimMenu(Context app) throws Exception {
        return dezz.status.widget.dim.DimInteractionAccess.menu(app);
    }

    private static boolean switchDimMode(Context app, int mode) {
        if (mode == DIM_NAVIGATION_MODE && ServiceModeRuntime.isHidden()) return false;
        try {
            Object menu = dimMenu(app);
            if (menu == null) return false;
            Object result = menu.getClass().getMethod("switchNaviMode", int.class).invoke(menu, mode);
            return !(result instanceof Boolean) || (Boolean) result;
        } catch (Throwable unavailable) {
            trace("DIM switch unavailable=" + unavailable.getClass().getSimpleName());
            return false;
        }
    }

    static Integer readDimMode(Context app) {
        try {
            dezz.status.widget.diagnostics.CausalDiagnostics.current().stage("dim_getter_started", "");
            Object menu = dimMenu(app);
            Object result = menu == null ? null : menu.getClass().getMethod("getNaviMode").invoke(menu);
            dezz.status.widget.diagnostics.CausalDiagnostics.current().stage("dim_getter_returned", "menu_present=" + (menu!=null) + ", number=" + (result instanceof Number));
            return result instanceof Number ? ((Number) result).intValue() : null;
        } catch (Throwable unavailable) {
            trace("DIM readback unavailable=" + dezz.status.widget.diagnostics.CausalDiagnostics.failure(unavailable));
            dezz.status.widget.diagnostics.CausalDiagnostics.current().stage("dim_getter_failed", "error=" + dezz.status.widget.diagnostics.CausalDiagnostics.failure(unavailable));
            return null;
        }
    }

    private static boolean sendDimPresentation(Context app, boolean enabled) {
        if (enabled && ServiceModeRuntime.isHidden()) return false;
        try {
            Class<?> type = Class.forName("ecarx.dimprotocol.DIMProtocolManager");
            Object manager = type.getMethod("getInstance", Context.class).invoke(null, app);
            if (manager == null) return false;
            Method send = type.getMethod("sendMessageToDIM",
                    byte.class, byte.class, byte.class, byte[].class);
            send.invoke(manager, (byte) 2, (byte) 8, (byte) 8,
                    new byte[]{(byte) (enabled ? 1 : 0)});
            return true;
        } catch (Throwable unavailable) {
            trace("optional DIM presentation enabled=" + enabled + " unavailable="
                    + unavailable.getClass().getSimpleName());
            return false;
        }
    }

    private static void execute(Runnable task, Runnable rejected) {
        try { DIM_LANE.execute(task); }
        catch (RejectedExecutionException saturated) {
            trace("instrument worker queue full");
            onMain(rejected);
        }
    }

    private static void onMain(Runnable task) {
        if (Looper.myLooper() == Looper.getMainLooper()) task.run();
        else MAIN.post(task);
    }

    private static Context applicationContext(Context context) {
        Context app = context.getApplicationContext();
        return app == null ? context : app;
    }

    private static ThreadPoolExecutor createDimLane() {
        ThreadPoolExecutor lane = new ThreadPoolExecutor(0, 1, 10L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(16), task -> {
                    Thread worker = new Thread(task, "instrument-dim-launch");
                    worker.setDaemon(true);
                    return worker;
                }, new ThreadPoolExecutor.AbortPolicy());
        lane.allowCoreThreadTimeOut(true);
        return lane;
    }
}
