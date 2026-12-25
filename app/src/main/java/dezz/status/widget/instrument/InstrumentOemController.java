/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;

import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;

import dezz.status.widget.driver.DriverClimateIgnitionPolicy;
import dezz.status.widget.car.CarIntegration;
import dezz.status.widget.car.CarIntegrationFactory;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.InstrumentTsrAccess;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.diagnostics.CausalDiagnostics;
import dezz.status.widget.shell.PrivilegedShell;

/** These settings affect the stock driver display, independently of any Natro panel preset. */
public final class InstrumentOemController {
    private static volatile InstrumentOemController instance;
    public static synchronized InstrumentOemController get(Context context) {
        if (instance == null) instance = new InstrumentOemController(context.getApplicationContext());
        return instance;
    }
    private final Context context;
    private final SharedPreferences preferences;
    private final Handler main = new Handler(Looper.getMainLooper());
    private InstrumentTsrAccess tsr;
    private boolean tsrBusy;
    private volatile boolean whiteBarEnabled;
    private boolean whiteOwned, tsrHidden;
    private boolean whiteScheduled;
    private volatile Boolean lastWhiteDeny;
    private volatile boolean forceWhiteApply = true;
    private boolean observing;
    private boolean shellBusy;
    private volatile long whiteGeneration;
    private dezz.status.widget.dim.DimMenuVendorBridge priorityMonitor;
    private boolean navigationRepairBusy;
    private volatile long repairEpoch;
    private int navigationRepairAttempts;
    private String lastRepairGate = "";
    private boolean displayOwnerProbeBusy;
    private int whiteAttempt;
    private final DimMenuObservation dimProcess = new DimMenuObservation();
    private long snapshotAt = -1;
    private int lastIgnition = -1;
    private boolean watchingPanel, ignitionSubscribed, gearSubscribed;
    private volatile boolean retainedNavigationPriority;
    private final InstrumentWakeRecovery wake;
    private String whiteStatus = "Не изменено";
    private String tsrStatus = "Не изменено";
    private Result whitePending;
    private final Runnable applyWhiteBar = this::applyWhiteBarNow;
    private final Runnable verifyWhiteBar = () -> {
        if (whiteBarEnabled && !shellBusy && !whiteScheduled) {
            whiteAttempt = 0;
            applyWhiteBarNow();
        }
    };
    private final ContentObserver naviObserver = new ContentObserver(main) {
        @Override public void onChange(boolean selfChange) { scheduleWhiteBar(); }
    };
    private final CarIntegration.TelemetryListener ignition = this::onIgnition;
    private boolean reverse;
    private static boolean vehicleOverlay;

    /** MAIN. Share the service's confirmed camera/parking hold, never replace its listener. */
    public static void setVehicleOverlayActive(boolean active) {
        vehicleOverlay = active;
        InstrumentOemController owner = instance;
        if (owner != null) owner.wake.vehiclePriority(active || owner.reverse);
    }

    private void onIgnition(CarIntegration.TelemetryValue value) {
        if ("ISensor.gear".equals(value.id)) {
            if (!watchingPanel || !Double.isFinite(value.value) || value.value != Math.rint(value.value)) return;
            String gear = dezz.status.widget.car.EcarxSignalDecoder.gearDisplayName((long)value.value);
            if (gear == null) return;
            reverse = "R".equals(gear);
            wake.vehiclePriority(reverse || vehicleOverlay);
            return;
        }
        if (!InstrumentWakeRecovery.IGNITION.equals(value.id)) return;
        if (watchingPanel) wake.ignition(value.value);
        int state = (int) value.value;
        if (value.value == DriverClimateIgnitionPolicy.OFF || value.value == DriverClimateIgnitionPolicy.LOCK) {
            reverse = false;
            wake.vehiclePriority(vehicleOverlay);
        }
        if (state != lastIgnition && state == DriverClimateIgnitionPolicy.DRIVE && tsrHidden && tsr != null && !tsrBusy) tsr.refresh();
        lastIgnition = state;
    }

    /** Active for an enabled automatic panel regardless of TSR and white bar preferences. */
    void watchPanel(int display, boolean powerCycle) {
        watchingPanel = display >= 0;
        boolean changed = wake.watch(display, powerCycle);
        if (powerCycle || changed && watchingPanel) {
            // Never feed lastIgnition back into wake. It belongs to the TSR edge detector
            // and may still contain the previous trip's DRIVE after DIM reports OFF.
            // Refresh the subscription once on a new target, including a TSR-only listener.
            retainedNavigationPriority = false;
            lastIgnition = -1;
            if (ignitionSubscribed) {
                CarIntegrations.get(context).unsubscribeTelemetry(ignition);
                ignitionSubscribed = false;
            }
        }
        if (powerCycle) {
            if (priorityMonitor != null) {
                priorityMonitor.stop();
                priorityMonitor = null;
            }
            if (whiteBarEnabled) scheduleWhiteBar();
        }
        reconcileObserver();
        reconcileIgnition();
        syncVendorState();
    }

    private void reconcileIgnition() {
        boolean needed = watchingPanel || tsr != null;
        if (!watchingPanel || !ignitionSubscribed) {
            reverse = false;
            wake.vehiclePriority(vehicleOverlay);
        }
        if (needed == ignitionSubscribed && gearSubscribed == watchingPanel) return;
        if (needed) {
            Set<String> signals = new HashSet<>();
            signals.add(InstrumentWakeRecovery.IGNITION);
            if (watchingPanel) signals.add("ISensor.gear");
            CarIntegrations.get(context).subscribeTelemetry(signals, ignition);
        } else {
            CarIntegrations.get(context).unsubscribeTelemetry(ignition);
            lastIgnition = -1;
        }
        ignitionSubscribed = needed;
        gearSubscribed = watchingPanel;
    }

    private void syncVendorState() {
        retainedNavigationPriority = watchingPanel && priorityMonitor != null
                && priorityMonitor.navigationIdleConfirmed();
        if (watchingPanel && priorityMonitor != null)
            wake.vendor(priorityMonitor.observedEngine(), priorityMonitor.permitsCurrentPresentation(),
                    priorityMonitor.menuObserved(), priorityMonitor.isConnected(), priorityMonitor.isolatedTabAt());
        if (retainedNavigationPriority)
            wake.navigationReturned(priorityMonitor.navigationTabAt(), priorityMonitor.controlCenterAt());
    }

    private InstrumentOemController(Context context) {
        this.context = context;
        wake = new InstrumentWakeRecovery(new InstrumentPanelLaunchCoordinator.Scheduler() {
            @Override public long now() { return SystemClock.uptimeMillis(); }
            @Override public void after(long delay, Runnable task) { main.postDelayed(task, delay); }
        }, new InstrumentWakeRecovery.Host() {
            @Override public boolean launchBusy() {
                return navigationRepairBusy || InstrumentDisplayLauncher.launchPending();
            }

            @Override public void interruptLaunch(String reason) {
                repairEpoch++;
                if (InstrumentDisplayLauncher.interruptLaunch(reason)) wake.interruptedAutomatic();
            }

            @Override public void checkNavigationReturn() {
                if (!watchingPanel || priorityMonitor == null) return;
                if (priorityMonitor.navigationIdleConfirmed()) {
                    wake.navigationReturned(priorityMonitor.navigationTabAt(), priorityMonitor.controlCenterAt());
                } else {
                    trace("priority_return idle_unconfirmed " + priorityMonitor.navigationEvidence());
                }
            }

            @Override public boolean requestNavigationEvidence(int display, BooleanSupplier current) {
                if (!watchingPanel || priorityMonitor == null) return false;
                boolean ready = InstrumentPanelActivity.windowState().readyFor(display);
                if (!wake.evidenceTargetAllowed(display, ready)) return false;
                long epoch = repairEpoch;
                long deadline = SystemClock.elapsedRealtime() + 3_000;
                BooleanSupplier live = () -> current.getAsBoolean() && epoch == repairEpoch
                        && SystemClock.elapsedRealtime() <= deadline;
                boolean queued = priorityMonitor.requestNavigationEvidence(live);
                if (queued && ready && DiagnosticJournal.isEnabled()) {
                    // Capture current ownership even if the two OEM callbacks stay silent.
                    // Never reuse this snapshot later to authorize a mode change.
                    InstrumentOwnerQuery query = new InstrumentOwnerQuery();
                    PrivilegedShell.get(context).runCommand(() -> live.getAsBoolean()
                            && DiagnosticJournal.isEnabled() ? query.command(SystemClock.elapsedRealtime()) : null,
                            (output, error) -> {
                                if (!DiagnosticJournal.isEnabled()) return;
                                InstrumentOwnerQuery.Observation result = query.finish(output, error,
                                        SystemClock.elapsedRealtime(), display, context.getPackageName());
                                trace("priority_refresh observed_only=true " + result.wakeDescription
                                        + " priority=" + (priorityMonitor == null ? "unknown"
                                        : priorityMonitor.navigationEvidence()));
                            });
                }
                return queued;
            }

            @Override public void repeatColdModeRead(BooleanSupplier current) {
                if (watchingPanel && priorityMonitor != null) priorityMonitor.repeatColdModeRead(current);
            }

            @Override public long firstWindowTabAt() {
                return watchingPanel && priorityMonitor != null && priorityMonitor.permitsCurrentPresentation()
                        ? priorityMonitor.navigationTabAt() : -1;
            }

            @Override public void tryFirstWindow(int display, BooleanSupplier current,
                    java.util.function.Consumer<InstrumentWakeRecovery.FirstWindow> result) {
                // MAIN. Tab 5 means the menu closed, never an inferred center callback.
                // Any later conflict/disconnect invalidates the wake ticket in syncVendorState.
                if (!watchingPanel || priorityMonitor == null || !priorityMonitor.permitsCurrentPresentation()
                        || priorityMonitor.navigationTabAt() < 0 || reverse || vehicleOverlay) {
                    result.accept(InstrumentWakeRecovery.FirstWindow.BLOCKED);
                    return;
                }
                long epoch = repairEpoch;
                InstrumentDisplayLauncher.tryFirstWindow(context, display,
                        () -> current.getAsBoolean() && epoch == repairEpoch, result);
            }

            @Override public void resumeLaunch() {
                main.post(() -> {
                    if (watchingPanel && !InstrumentDisplayLauncher.launchPending())
                        InstrumentDisplayLauncher.reconcileAutomatic(context, "power-or-priority-return");
                });
            }

            @Override public long retainedWindow(int display) {
                // A real tab (including MENU_CLOSE) and continuous monitoring are necessary.
                // Never infer a closed center from its default value. Absence of a conflict
                // allows only refreshing our independently owned, still-mode-3 panel.
                if (!watchingPanel || firstWindowTabAt() < 0) return -1;
                return InstrumentDisplayLauncher.retainedWindow(context, display);
            }

            @Override public void restoreRetained(int display, long window, BooleanSupplier current,
                    java.util.function.Consumer<Boolean> complete) {
                if (vehicleOverlay || reverse || firstWindowTabAt() < 0) {
                    complete.accept(false);
                    return;
                }
                trace("vehicle_return checking_owner=true " + priorityMonitor.navigationEvidence());
                InstrumentDisplayLauncher.restoreRetained(context, display, window, current, complete);
            }

            @Override public void verifyUpdatedWindow(int display, long window, BooleanSupplier current,
                    java.util.function.Consumer<Boolean> complete) {
                if (!watchingPanel || vehicleOverlay || reverse || priorityMonitor == null
                        || !priorityMonitor.permitsCurrentPresentation()) {
                    complete.accept(false);
                    return;
                }
                InstrumentDisplayLauncher.verifyUpdatedWindow(context, display, window, current, complete);
            }

            @Override public boolean mayProbe(int display) {
                return retainedNavigationPriority
                        || InstrumentPanelActivity.windowState().readyFor(display);
            }

            @Override public void present(int display, java.util.function.BooleanSupplier current,
                    java.util.function.Consumer<Boolean> complete) {
                InstrumentDisplayLauncher.refreshPresentation(context, display, current,
                        () -> retainedNavigationPriority, complete);
            }

            @Override public void trace(String reason) {
                InstrumentDisplayLauncher.trace("wake " + reason);
            }
        });
        wake.vehiclePriority(vehicleOverlay);
        preferences = dezz.status.widget.backup.BackupPreferences.open(context.createDeviceProtectedStorageContext(),InstrumentPanelStore.PREFS, Context.MODE_PRIVATE);
        whiteBarEnabled = preferences.getBoolean("hide_oem_white_bar", false);
        whiteOwned = preferences.getBoolean("oem_white_bar_owned", false);
        tsrHidden = preferences.getBoolean("hide_oem_speed_sign", false);
        if (whiteBarEnabled || whiteOwned) {
            reconcileObserver();
            scheduleWhiteBar();
        }
        if (isTsrHidden()) setTsrHidden(true, (success, detail) -> {});
    }
    public interface Result { void complete(boolean success, String detail); }
    public boolean isWhiteBarHidden() { return whiteBarEnabled; }
    public boolean isTsrHidden() { return tsrHidden; }
    public String whiteStatus() { return whiteStatus; }
    public String tsrStatus() { return tsrStatus; }

    public void setTsrHidden(boolean hidden, Result callback) {
        if (tsrBusy) { callback.complete(false, "Изменение TSR уже выполняется"); return; }
        tsrBusy = true;
        if (tsr == null) {
            tsr = CarIntegrationFactory.createInstrumentTsrAccess(context);
            reconcileIgnition();
        }
        tsrStatus = "Применение TSR…";
        tsr.setHidden(hidden, (success, detail) -> {
            tsrBusy = false;
            tsrStatus = detail;
            if (success && tsrHidden != hidden) {
                tsrHidden = hidden;
                dezz.status.widget.media.RuntimePreferenceWriter.put(preferences, "hide_oem_speed_sign", hidden);
            }
            if ((success && !hidden) || (!success && !isTsrHidden())) {
                tsr.close(); tsr = null;
                reconcileIgnition();
            } else if (!success && !hidden) {
                // A rejected restore must not leave a hidden, uncommitted OFF request active.
                tsr.setHidden(true, (restored, ignored) -> {});
            }
            callback.complete(success, detail);
        });
    }

    public void setWhiteBarHidden(boolean hidden, Result callback) {
        if (whitePending != null) { callback.complete(false, "Изменение полосы уже выполняется"); return; }
        whiteBarEnabled = hidden;
        dezz.status.widget.media.RuntimePreferenceWriter.put(preferences, "hide_oem_white_bar", hidden);
        whitePending = callback;
        reconcileObserver();
        scheduleWhiteBar();
    }
    private void reconcileObserver() {
        if (whiteBarEnabled && !observing) {
            context.getContentResolver().registerContentObserver(Settings.Global.getUriFor("NaviMode"),
                    false, naviObserver);
            observing = true;
        } else if (!whiteBarEnabled && observing) {
            context.getContentResolver().unregisterContentObserver(naviObserver);
            observing = false;
            navigationRepairAttempts = 0;
        }
        if ((whiteBarEnabled || watchingPanel) && priorityMonitor == null) {
            priorityMonitor = new dezz.status.widget.dim.DimMenuVendorBridge(context,
                    new dezz.status.widget.dim.DimMenuVendorBridge.Listener() {
                        public void onPrevious() {}
                        public void onNext() {}
                        public void onConfirm() {}
                        @Override public void onNavigationAction(int action, long receivedAt) {
                            if (watchingPanel) wake.action(action, receivedAt);
                        }
                        @Override public void onNavigationMode(int mode, long receivedAt) {
                            if (watchingPanel) wake.mode(mode, receivedAt);
                        }
                        @Override public void onNavigationHealth(int mode, long checkedAt) {
                            if (watchingPanel) wake.navigationHealth(mode, checkedAt, SystemClock.elapsedRealtime());
                        }
                        public void onVendorStateChanged() {
                            syncVendorState();
                            if (whiteBarEnabled) scheduleWhiteBar();
                        }
                    });
            priorityMonitor.watchNavigation();
            priorityMonitor.start();
        } else if (!whiteBarEnabled && !watchingPanel && priorityMonitor != null) {
            priorityMonitor.stop();
            priorityMonitor = null;
        }
    }
    boolean admitLaunch(boolean automatic, boolean ready, String reason, boolean lockedBoot) {
        if (!wake.admitLaunch(automatic, ready, reason, lockedBoot, SystemClock.elapsedRealtime()))
            return false;
        repairEpoch++;
        return true;
    }

    static void driverSelectedOtherApp() {
        if (instance != null) instance.wake.yieldDisplay("driver_choice");
    }

    static void displayInvalidated() {
        if (instance == null) return;
        instance.repairEpoch++;
        instance.wake.watch(-1, true);
    }

    static long beginPresentation(long time, String reason, BooleanSupplier current) {
        if (instance == null) return 0;
        InstrumentPresentation state = instance.wake.presentation;
        long ticket = state.begin(time, reason, current);
        if (ticket != 0) instance.main.postAtTime(() -> state.deadline(ticket),
                time + InstrumentPresentation.OBSERVE_MS);
        return ticket;
    }

    static void presentationSent(long ticket, boolean sent) {
        if (instance != null) instance.wake.presentation.sent(ticket, sent);
    }

    static boolean preparedOwner(int display, boolean reserveRead) {
        InstrumentOemController owner = instance;
        if (owner == null || !owner.watchingPanel || owner.reverse || vehicleOverlay
                || owner.priorityMonitor == null || !owner.priorityMonitor.isConnected()
                || !owner.priorityMonitor.permitsCurrentPresentation()) return false;
        return reserveRead ? owner.wake.reservePreparedRead(display) : owner.wake.preparedOwner(display);
    }

    static long currentPresentation() {
        return instance == null ? 0 : instance.wake.presentation.currentFrameTicket();
    }

    static void panelDrawn(long ticket) {
        if (instance != null && ticket != 0)
            instance.wake.panelDrawn(ticket, InstrumentDisplayLauncher.currentKx11Window());
    }

    static void panelWindowChanged() {
        if (instance == null) return;
        instance.repairEpoch++; // Invalidate worker tickets without accessing View state off MAIN.
        if (instance.watchingPanel) instance.wake.readinessChanged();
        if (instance.whiteBarEnabled) instance.scheduleWhiteBar();
    }

    /** Never wait for shell IPC on the key or MediaSession callback threads.
     * Capture the existing window too, even if DimMenu did not start a new process. */
    public static void observeMediaEdge(boolean pause) {
        InstrumentOemController owner = instance;
        if (owner == null || !owner.whiteBarEnabled || !DiagnosticJournal.isEnabled()) return;
        long receivedAt = SystemClock.elapsedRealtime();
        owner.main.post(() -> {
            if (!owner.whiteBarEnabled || !DiagnosticJournal.isEnabled()
                    || !owner.dimProcess.admitMedia(pause, receivedAt, SystemClock.elapsedRealtime())) return;
            String trigger = pause ? "player_paused" : "play_pause_down";
            if (pause) owner.main.postDelayed(
                    () -> owner.captureDimWindow(null, receivedAt, trigger), 300);
            else owner.captureDimWindow(null, receivedAt, trigger);
        });
    }

    /** Diagnostic observer only. Debug state must never change recovery decisions. */
    public static void dimMenuStarted(String pid, long receivedAt) {
        InstrumentOemController owner = instance;
        if (owner == null || pid == null || !pid.matches("[1-9][0-9]{0,7}")) return;
        owner.main.post(() -> {
            long now = SystemClock.elapsedRealtime();
            if (now < receivedAt || now - receivedAt > 1_500 || !owner.whiteBarEnabled
                    || !DiagnosticJournal.isEnabled()
                    || owner.snapshotAt >= 0 && now - owner.snapshotAt < 30_000) return;
            owner.snapshotAt = now;
            // Capture after service creation and again after the media transition.
            for (int delay : new int[]{300, 1_800}) owner.main.postDelayed(
                    () -> owner.captureDimWindow(pid, receivedAt, "process_start"), delay);
        });
    }

    private void captureDimWindow(String pid, long receivedAt, String trigger) {
        if (!whiteBarEnabled || !DiagnosticJournal.isEnabled()) return;
        long deadline = receivedAt + 4_000;
        if (SystemClock.elapsedRealtime() > deadline) return;
        try {
            PrivilegedShell.get(context).runCommand(() -> whiteBarEnabled && DiagnosticJournal.isEnabled()
                && SystemClock.elapsedRealtime() <= deadline ? DimMenuObservation.SNAPSHOT : null,
                (output, error) -> {
                    if (!DiagnosticJournal.isEnabled()) return;
                    DiagnosticJournal.infoAsync("instrument-oem", "dim_process_probe pid=" + (pid == null ? "untracked" : pid)
                            + " trigger=" + trigger
                            + " age_ms=" + (SystemClock.elapsedRealtime() - receivedAt)
                            + " failed=" + (error != null) + " "
                            + DimMenuObservation.describe(output, pid)
                            + " panel=" + InstrumentPanelActivity.windowState()
                            + " priority=" + (priorityMonitor == null ? "unknown" : priorityMonitor.navigationEvidence()));
                });
        } catch (RuntimeException unavailable) {
            DiagnosticJournal.infoAsync("instrument-oem", "dim_process_probe trigger=" + trigger
                    + " unavailable=true physical_pixels=unobserved");
        }
    }

    private void observeDimProcess(String output) {
        if (dimProcess.restarted(output)) {
            DiagnosticJournal.infoAsync("instrument-oem", "dim_process_changed confirmed_mode=1 grant=false");
            wake.dimMenuRestarted();
        }
    }

    private void maybeRestoreNavigation(int mode) {
        maybeRestoreNavigation(mode, -1L);
    }
    private void maybeRestoreNavigation(int mode, long stackObservedAt) {
        if (mode == 3) { navigationRepairAttempts = 0; return; }
        if (navigationRepairBusy || navigationRepairAttempts >= 3
                || InstrumentDisplayLauncher.launchPending() || !wake.permitsRepair()) return;
        InstrumentPanelStore store = new InstrumentPanelStore(context);
        int display = store.load().displayId;
        dezz.status.widget.WidgetAccessibilityService accessibility =
                dezz.status.widget.WidgetAccessibilityService.getInstance();
        boolean ownForeground = stackObservedAt >= 0 || (accessibility != null && context.getPackageName().equals(
                accessibility.getForegroundPackageOnDisplay(display)));
        boolean panelReady = store.isEnabled()
                && InstrumentPanelActivity.windowState().readyFor(display);
        boolean idle = priorityMonitor != null && priorityMonitor.navigationIdleConfirmed();
        if (whiteBarEnabled && mode == 1 && panelReady && idle && !ownForeground
                && android.os.Build.VERSION.SDK_INT < 30 && !displayOwnerProbeBusy) {
            // API 28 accessibility does not identify secondary-display owners. Read the
            // actual task snapshot off MAIN instead; keep the independent OEM priority gate.
            displayOwnerProbeBusy = true;
            long generation = whiteGeneration;
            long requested = repairEpoch;
            InstrumentOwnerQuery query = new InstrumentOwnerQuery();
            PrivilegedShell.get(context).runCommand(
                    () -> query.command(SystemClock.elapsedRealtime()), (output, error) -> {
                displayOwnerProbeBusy = false;
                InstrumentOwnerQuery.Observation observation = query.finish(output, error,
                        SystemClock.elapsedRealtime(), display, context.getPackageName());
                boolean own = observation.panelOwnsDisplay;
                DiagnosticJournal.infoAsync("instrument-oem", "display_owner_probe own=" + own
                        + ", display=" + display + ", failed=" + (error != null)
                        + ", " + observation.wakeDescription
                        + ", navigation_evidence=" + (priorityMonitor == null ? "unavailable" : priorityMonitor.navigationEvidence()));
                if (own && generation == whiteGeneration && requested == repairEpoch
                        && display == new InstrumentPanelStore(context).load().displayId)
                    maybeRestoreNavigation(mode, observation.observedAt);
            });
        }
        String gate = "mode=" + mode + ", panel_ready=" + panelReady
                + ", accessibility_available=" + (accessibility != null)
                + ", own_foreground=" + ownForeground + ", navigation_idle=" + idle
                + ", sdk=" + android.os.Build.VERSION.SDK_INT;
        if (!gate.equals(lastRepairGate)) {
            lastRepairGate = gate;
            DiagnosticJournal.infoAsync("instrument-oem", "navigation_repair_gate " + gate
                    + ", evidence=" + (priorityMonitor == null ? "unavailable" : priorityMonitor.navigationEvidence()));
        }
        if (!InstrumentOemPolicy.restoreNavigation(whiteBarEnabled, mode, panelReady, ownForeground, idle)) return;
        navigationRepairBusy = true;
        long epoch = ++repairEpoch;
        long validUntil = (stackObservedAt >= 0 ? stackObservedAt : SystemClock.elapsedRealtime())
                + InstrumentOwnerQuery.MAX_AGE_MS;
        navigationRepairAttempts++;
        long owner = whiteGeneration;
        DiagnosticJournal.infoAsync("instrument-oem", "navigation_repair attempt="
                + navigationRepairAttempts + ", mode=" + mode + ", foreground=Natro, navigation_idle=true");
        InstrumentDisplayLauncher.restoreNavigationMode(context,
                () -> whiteBarEnabled && owner == whiteGeneration && epoch == repairEpoch
                        && SystemClock.elapsedRealtime() <= validUntil,
                verified -> {
                    navigationRepairBusy = false;
                    if (verified && whiteBarEnabled) scheduleWhiteBar();
                });
    }
    private void scheduleWhiteBar() {
        whiteGeneration++;
        DiagnosticJournal.infoAsync("instrument-oem", "white_bar_scheduled generation=" + whiteGeneration
                + ", enabled=" + whiteBarEnabled + ", observing=" + observing + ", shell_busy=" + shellBusy);
        whiteAttempt = 0;
        main.removeCallbacks(verifyWhiteBar);
        // A stream of mode notifications cannot keep moving the existing deadline.
        if (!whiteBarEnabled) { main.removeCallbacks(applyWhiteBar); whiteScheduled = false; }
        if (!whiteScheduled) {
            whiteScheduled = true;
            main.postDelayed(applyWhiteBar, whiteBarEnabled ? 1500 : 0);
        }
    }
    private void applyWhiteBarNow() {
        whiteScheduled = false;
        if (shellBusy) { DiagnosticJournal.infoAsync("instrument-oem", "white_bar_waiting_for_prior_command=true"); return; }
        final long owner = whiteGeneration;
        shellBusy = true;
        whiteAttempt++;
        final int[] modes = {-1, -1};
        final boolean[] requested = {false};
        final boolean[] wrote = {false};
        final boolean[] sdkAvailable = {false};
        final boolean[] modeRead = {false};
        CausalDiagnostics.Span trace = CausalDiagnostics.begin("white-bar", "generation=" + owner
                + ", attempt=" + whiteAttempt + ", enabled=" + whiteBarEnabled, 7_000);
        trace.run(() -> PrivilegedShell.get(context).runCommand(() -> {
            trace.stage("global_mode_read_started", "");
            modes[0] = Settings.Global.getInt(context.getContentResolver(), "NaviMode", -1);
            trace.stage("sdk_mode_read_started", "global_mode=" + modes[0]);
            Integer actual = whiteBarEnabled ? InstrumentDisplayLauncher.readDimMode(context) : null;
            sdkAvailable[0] = actual != null && actual >= 1 && actual <= 3;
            modes[1] = actual == null || actual < 1 || actual > 3 ? modes[0] : actual;
            modeRead[0] = true;
            boolean deny = InstrumentOemPolicy.suppressWhiteBar(whiteBarEnabled, modes[1]);
            trace.stage("mode_resolved", "global_mode=" + modes[0] + ", sdk_mode=" + actual
                    + ", selected_mode=" + modes[1] + ", source=" + (sdkAvailable[0]?"SDK":"Global_fallback")
                    + ", expected_appop=" + InstrumentOemPolicy.whiteBarAppOp(deny));
            requested[0] = deny;
            wrote[0] = forceWhiteApply || lastWhiteDeny == null || lastWhiteDeny != deny;
            trace.stage("appop_submitted", "write=" + wrote[0]);
            String read = "appops get com.ecarx.dimmenu SYSTEM_ALERT_WINDOW";
            if (whiteBarEnabled && sdkAvailable[0] && modes[1] == 1)
                read += DimMenuObservation.PID_QUERY;
            return wrote[0] ? "appops set com.ecarx.dimmenu SYSTEM_ALERT_WINDOW "
                    + InstrumentOemPolicy.whiteBarAppOp(deny) + " && " + read : read;
        }, (output, error) -> {
            shellBusy = false;
            boolean deny = requested[0];
            boolean success = error == null && InstrumentOemPolicy.appOpMatches(output, deny);
            trace.finish(success ? "readback_matched" : "readback_failed", "generation=" + owner
                    + ", current_generation=" + whiteGeneration + ", global_mode=" + modes[0]
                    + ", selected_mode=" + modes[1] + ", sdk_available=" + sdkAvailable[0]
                    + ", mode_read=" + modeRead[0]
                    + ", expected=" + (modeRead[0] ? InstrumentOemPolicy.whiteBarAppOp(deny) : "unresolved")
                    + ", readback=" + InstrumentOemPolicy.appOpState(output)
                    + ", transport_error=" + (error!=null) + ", wrote=" + wrote[0]
                    + (success && sdkAvailable[0] && modes[1] == 1
                        ? ", dim_menu_process=" + DimMenuObservation.processState(output) : "")
                    + ", window=" + InstrumentPanelActivity.windowState() + ", physical_pixels=unobserved");
            if (!success) CausalDiagnostics.capture("white_bar_readback_failed",false);
            else if (whiteBarEnabled && Boolean.TRUE.equals(lastWhiteDeny) && !deny)
                CausalDiagnostics.capture("white_bar_mode_left_navigation",false);
            forceWhiteApply = !success;
            if (success) {
                boolean navigationLost = whiteBarEnabled && Boolean.TRUE.equals(lastWhiteDeny)
                        && modes[1] == 1 && !deny;
                lastWhiteDeny = deny;
                if (navigationLost && priorityMonitor != null) {
                    // One refresh per confirmed 3 -> 1 transition, not every five-second poll.
                    // This never bypasses foreground, menu or control-center priority checks.
                    lastRepairGate = "";
                    priorityMonitor.navigationModeLost();
                }
                if (whiteOwned != deny) {
                    whiteOwned = deny;
                    dezz.status.widget.media.RuntimePreferenceWriter.put(preferences, "oem_white_bar_owned", deny);
                }
            }
            if (owner != whiteGeneration) {
                main.removeCallbacks(applyWhiteBar); whiteScheduled = true;
                main.post(applyWhiteBar); return;
            }
            if (success && whiteBarEnabled && sdkAvailable[0] && modes[1] == 1)
                observeDimProcess(output);
            if (success) maybeRestoreNavigation(modes[1]);
            if (!success && whiteAttempt < 3) { whiteScheduled = true; main.postDelayed(applyWhiteBar, 100); return; }
            whiteStatus = success ? (deny ? "Скрытие штатного наложения подтверждено"
                    : whiteBarEnabled ? "Ожидание режима навигации приборки" : "Штатные наложения восстановлены")
                    : "Не удалось подтвердить настройку полосы через встроенный ADB";
            if (wrote[0] || !success) DiagnosticJournal.infoAsync("instrument-oem", "white_bar navi_mode=" + modes[1]
                    + ", global_mode=" + modes[0] + ", enabled=" + whiteBarEnabled
                    + ", denied=" + deny + ", confirmed=" + success
                    + ", window=" + InstrumentPanelActivity.windowState());
            Result callback = whitePending;
            whitePending = null;
            if (callback != null) callback.complete(success, whiteStatus);
            if (whiteBarEnabled) main.postDelayed(verifyWhiteBar, 5000);
        }));
    }
}
