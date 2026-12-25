/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import dezz.status.widget.driver.DriverClimateIgnitionPolicy;

/** MAIN owns one automatic presentation budget per genuine DRIVE. Workers only read tickets. */
final class InstrumentWakeRecovery {
    static final String IGNITION = "ISensor.ignition_state";
    private static final long SETTLE_MS = 900;
    // A navigation tab can be crossed transiently on the way to MENU_CLOSE.
    private static final long TAB_SETTLE_MS = 1_500;
    private static final long WINDOW_MS = 120_000;
    private static final long LAST_PROBE_WITHOUT_FEEDBACK_MS = 60_000;
    private static final int MAX_ATTEMPTS = 3;
    private static final long DIM_SETTLE_MS = 6_000;
    // A host can arrive before LOCKED_BOOT. The seven KX11 cold requests were at 12–15 s.
    // These are classifications at real lifecycle edges, never scheduled mode writes.
    private static final long EARLY_HOST_MS = 30_000;
    private static final long MISSING_BOOT_HOST_MS = 45_000;

    // KX11 4.1.0: two more priority releases within 79 s of a sent, drawn
    // return without 35. Separate from the DRIVE budget. No scheduled retries.
    private static final class ReturnSeries {
        final long window, until;
        long lastTicket;
        int remaining = 2;
        ReturnSeries(long window, long now) {
            this.window = window;
            this.until = now + 120_000;
        }
    }

    // OCCUPIED is a read-only WindowManager observation. BLOCKED is a terminal
    // veto (priority, settings, display or lifecycle), never a reason to retry.
    enum FirstWindow { UNAVAILABLE, OCCUPIED, BLOCKED, FAILED, READY }

    interface Host {
        boolean mayProbe(int display);
        void present(int display, BooleanSupplier current, Consumer<Boolean> complete);
        void trace(String reason);
        /** MAIN. Identity of a live, owned KX11 window eligible for a presentation-only refresh. */
        default long retainedWindow(int display) { return -1; }
        default void restoreRetained(int display, long window, BooleanSupplier current, Consumer<Boolean> done) {
            done.accept(false);
        }
        /** Complete only after independently checking the actual driver window and tasks. */
        default void verifyUpdatedWindow(int display, long window, BooleanSupplier current, Consumer<Boolean> done) {
            done.accept(false);
        }
        default boolean launchBusy() { return false; }
        default void interruptLaunch(String reason) {}
        default void resumeLaunch() {}
        /** MAIN only. Re-read existing DIM menu observations without sending any command. */
        default void checkNavigationReturn() {}
        /** Ask the existing menu binding to announce readiness. Never implies a grant. */
        default boolean requestNavigationEvidence(int display, BooleanSupplier current) { return false; }
        /** Uptime of a real tab observation in this binding. A center callback alone is insufficient. */
        default long firstWindowTabAt() { return -1; }
        /** One read, no command or second periodic loop, when a poll raced the ready signal. */
        default void repeatColdModeRead(BooleanSupplier current) {}
        /** A fresh, independently vacant driver region is required before any command. */
        default void tryFirstWindow(int display, BooleanSupplier current, Consumer<FirstWindow> result) {
            result.accept(FirstWindow.BLOCKED);
        }
    }

    private final InstrumentPanelLaunchCoordinator.Scheduler scheduler;
    private final Host host;
    final InstrumentPresentation presentation;
    private volatile long generation;
    private int display = -1, attempts;
    private long began;
    // Holds only the window generation, never an old DIM grant or an owner snapshot.
    private long vehicleWindow = -1;
    // MY_PACKAGE_REPLACED can be coalesced into integration-host before the
    // first DRIVE callback. One edge per process, not a new wake budget.
    private boolean replacementObserved;
    private long replacementAt = -1;
    private ReturnSeries returnSeries;
    private long tabPriorityAt = -1;
    private boolean coldReadUnavailable, repeatedColdMode;
    private boolean driving, permitted, pending, sent, feedback, sentBeforeFeedback, waitingForPanel;
    private boolean powerOff, conflict, withdrawn, deferred, probing;
    private long cycleAt = -1;
    // Callback receipt and processing can be hundreds of milliseconds apart at startup.
    // Order withdrawals and the two independent OEM return signals by receipt.
    // Never lower the fence for action 35, a command, or a draw.
    private long returnAfter = -1;
    private int returnMask = -1;
    private String withdrawalReason = "none";
    private boolean driverChoice, awaitingInitialIgnition;
    private boolean bootExit, bootAnnounced, restartAnnounced, evidencePending;
    private long lastAnnouncement = -1, processAt = -1, vehicleReleasedAt = -1;
    private boolean beforeBootExit, firstWindowPending;
    private int firstWindowChecks;
    private long lastWindowReadAt = -1;
    private boolean waitingForVacancy;
    private long preparedReadAt = -1, preparedFrameTicket;
    private Boolean dimEngine;
    private long ignition = -1;
    private boolean startupClassified, coldPending, bootComplete, vehiclePriority;

    InstrumentWakeRecovery(InstrumentPanelLaunchCoordinator.Scheduler scheduler, Host host) {
        this.scheduler = scheduler;
        this.host = host;
        presentation = new InstrumentPresentation(host::trace);
    }

    void watch(int target) { watch(target, false); }

    boolean watch(int target, boolean powerCycle) {
        if (!powerCycle && target == display) return false;
        reset(powerCycle ? "power_cycle" : "display_changed");
        display = target;
        ignition = -1;
        awaitingInitialIgnition = target >= 0;
        dimEngine = null;
        driverChoice = false;
        permitted = feedback = powerOff = conflict = withdrawn = deferred = false;
        host.trace("watch display=" + display + " power_cycle=" + powerCycle);
        return true;
    }

    void ignition(double raw) {
        if (display < 0 || !Double.isFinite(raw) || raw != Math.rint(raw)) return;
        long next = (long) raw;
        if (ignition == next) return;
        boolean initial = awaitingInitialIgnition;
        if (next != DriverClimateIgnitionPolicy.UNKNOWN) awaitingInitialIgnition = false;
        ignition = next;
        if (next == DriverClimateIgnitionPolicy.UNKNOWN && hasVehicleReturn())
            invalidate("vehicle_return_ignition_unknown");
        host.trace("ignition raw=" + ignition);
        if (next == DriverClimateIgnitionPolicy.DRIVE) {
            powerOff = false;
            if (!Boolean.FALSE.equals(dimEngine)) arm(initial);
            resume();
        } else if (next == DriverClimateIgnitionPolicy.OFF || next == DriverClimateIgnitionPolicy.LOCK) {
            powerOff = true;
            withdrawn = driverChoice = false;
            reset("ignition_off");
            host.interruptLaunch("ignition_off");
        } else if (next != DriverClimateIgnitionPolicy.UNKNOWN) {
            reset("ignition_transition");
        }
    }

    void vendor(Boolean observedEngine, boolean permit, boolean menuObserved) {
        vendor(observedEngine, permit, menuObserved, true);
    }

    void vendor(Boolean observedEngine, boolean permit, boolean menuObserved, boolean connected) {
        vendor(observedEngine, permit, menuObserved, connected, -1);
    }

    void vendor(Boolean observedEngine, boolean permit, boolean menuObserved, boolean connected,
                long isolatedTabAt) {
        if (display < 0) return;
        // The bridge has already moved to the busy tab, so retainedWindow() is
        // deliberately unavailable here. Keep only the previously drawn epoch.
        // Revalidate that exact live window on release and again before the send.
        boolean tab = connected && menuObserved && isolatedTabAt >= 0 && isolatedTabAt <= scheduler.now();
        long priorWindow = -1;
        if (!permit && tab && isolatedTabAt > cycleAt && mayReturnVehicleWindow()
                && !probing && !host.launchBusy()) {
            priorWindow = tabPriorityAt >= 0 ? vehicleWindow : presentation.confirmedWindow();
        }
        boolean off = Boolean.FALSE.equals(observedEngine);
        boolean offEdge = off && !Boolean.FALSE.equals(dimEngine);
        dimEngine = observedEngine;
        boolean changed = permit != permitted;
        permitted = permit;
        // An absent SDK must not prevent a normal cold window. Disconnection still revokes a
        // pending owner probe. A known priority conflict stays latched across a reconnect.
        boolean wasConflict = conflict;
        if (connected) conflict = !permit && !off;
        if (offEdge) {
            powerOff = true;
            awaitingInitialIgnition = false;
            reset("dim_off");
            withdrawn = driverChoice = false;
            if (ignition == DriverClimateIgnitionPolicy.DRIVE) ignition = -1;
            host.interruptLaunch("dim_off");
        } else if (!permitted && (changed || conflict && !wasConflict)) {
            invalidate(conflict ? "oem_priority" : "disconnected");
            if (priorWindow >= 0) {
                vehicleWindow = priorWindow;
                tabPriorityAt = isolatedTabAt;
                host.trace("tab_return retained_window=" + priorWindow);
            }
            if (conflict) host.interruptLaunch("oem_priority");
            host.trace("deferred reason=oem_priority_or_disconnected");
        } else if (tabPriorityAt >= 0) {
            if (!tab || isolatedTabAt < tabPriorityAt || (permit && isolatedTabAt == tabPriorityAt)) {
                invalidate("tab_evidence_lost");
            } else if (!permit) {
                tabPriorityAt = isolatedTabAt;
            } else if (changed) {
                deferred = false;
                host.trace("tab_return released=true grant=false");
                restoreVehicleWindow();
                return;
            }
        }
        boolean firstFeedback = !feedback && menuObserved;
        feedback = menuObserved;
        // DIM ON acknowledges IHU readiness. Only the independent sensor can establish DRIVE.
        if (ignition == DriverClimateIgnitionPolicy.DRIVE && !off && permit) arm(false);
        if (permit) resume();
        if (changed && permit) scheduleEvidence();
        if (!driving || !permitted || withdrawn) return;
        if (firstFeedback && sentBeforeFeedback && !presentation.matched()) {
            sentBeforeFeedback = false;
            sent = false;
        }
        if (changed || firstFeedback) queue(SETTLE_MS);
        else readinessChanged();
    }

    void action(int action, long receivedAt) {
        if (display < 0) return;
        if (action == 35) {
            if (receivedAt < cycleAt) host.trace("sdk_action=35 unmatched=true reason=prior_cycle uptime="
                    + receivedAt + " cycle_at=" + cycleAt);
            else if (!blocked() || firstWindowPending) presentation.permission(receivedAt);
        } else if ((action == 33 || action == 36) && currentWithdrawal(receivedAt)) {
            yieldDisplay("sdk_action_" + action, receivedAt);
        }
    }

    void mode(int mode, long receivedAt) {
        if (display < 0 || !currentWithdrawal(receivedAt)) return;
        host.trace("navigation_mode_event=" + mode + " source=menu");
        if (mode == 1 || mode == 2 || mode == 4) yieldDisplay("navigation_mode_" + mode, receivedAt);
    }

    private boolean currentWithdrawal(long receivedAt) {
        // A second exit may already be queued when MAIN processes the first.
        // It cancels even a just-scheduled return based on the intervening pair.
        // Any independent reset (power, priority, manual, display) clears returnAfter.
        // A withdrawal queued just before a camera must also cancel the retained return.
        return vehicleWindow >= 0 || (returnAfter >= 0 ? receivedAt > returnAfter : receivedAt >= cycleAt);
    }

    void yieldDisplay(String reason) {
        yieldDisplay(reason, scheduler.now());
    }

    private void yieldDisplay(String reason, long receivedAt) {
        // At cold start the DIM binder may report 33 even before the first DRIVE sample.
        // Remember the withdrawal, but never ask for new evidence before DRIVE and boot.
        if (!"navigation_mode_1".equals(reason) || !withdrawn)
            bootExit = "sdk_action_33".equals(reason) && (driving ? !expired() : coldPending);
        // A single exit before BOOT_COMPLETED cannot have withdrawn our full-screen
        // task if no request was ever admitted. Never generalize to a second exit,
        // an active presentation, an explicit choice or a mode change.
        boolean firstExit = "sdk_action_33".equals(reason) && coldPending && !bootComplete
                && !withdrawn && !driverChoice && !vehiclePriority && !conflict && !powerOff
                && attempts == 0 && !host.launchBusy() && !presentation.observing()
                && !presentation.matched() && display == 2;
        driverChoice |= "driver_choice".equals(reason);
        withdrawn = true;
        deferred = false;
        withdrawalReason = reason;
        boolean confirmed = presentation.matched(), inProbe = probing;
        invalidate(reason);
        beforeBootExit = firstExit;
        // Keep cycleAt at processing time for command/permission and draw fences.
        // Menu callbacks use the same Binder uptime as the exit callback. A fresh
        // idle pair queued behind it may already have arrived before MAIN ran.
        returnAfter = receivedAt >= 0 && receivedAt <= cycleAt ? receivedAt : cycleAt;
        host.interruptLaunch(reason);
        host.trace("yield reason=" + reason + " exit_uptime_ms=" + returnAfter
                + " callback_wait_ms=" + (cycleAt - returnAfter) + " prior_match=" + confirmed
                + " in_probe=" + inProbe + " attempts=" + attempts + " driver_choice=" + driverChoice);
        // Menu and navigation use different Binder callbacks. A later idle pair
        // may have reached MAIN first. Apply the same two strict receipt checks.
        if (!driverChoice) host.checkNavigationReturn();
        scheduleEvidence();
    }

    private boolean mayRequestEvidence() {
        if (coldPending && (!bootComplete || ignition != DriverClimateIgnitionPolicy.DRIVE || expired()))
            return false;
        return bootExit && driving && withdrawn && permitted && !driverChoice && !vehiclePriority
                && !conflict && !powerOff && !Boolean.FALSE.equals(dimEngine);
    }

    /** MAIN. Only a pending cold start can ask without a window. Readiness
     * alone cannot clear a withdrawal or submit a panel request. */
    boolean evidenceTargetAllowed(int target, boolean readyWindow) {
        return target >= 0 && target == display && (readyWindow || coldPending) && mayRequestEvidence();
    }

    private void scheduleEvidence() {
        if (coldPending && !mayRequestEvidence()) return;
        if (bootExit && withdrawn && !driverChoice && !bootAnnounced && !evidencePending && !expired()) {
            evidencePending = true;
            long cycle = began;
            scheduler.after(DIM_SETTLE_MS, () -> {
                if (cycle != began) return;
                evidencePending = false;
                requestEvidence(false);
            });
        }
    }

    /** A real process edge can arrive long after the launch budget expires. It may
     * request callbacks, but cannot reopen that budget or lift a withdrawal. */
    void dimMenuRestarted() {
        if (hasVehicleReturn()) invalidate("dim_process_restart");
        if (!bootExit || !withdrawn) return;
        if (firstWindowPending || waitingForVacancy) {
            invalidate("dim_process_restart");
            host.interruptLaunch("dim_process_restart");
        }
        // A pre-restart tab cannot form a pair with the new process's center, or vice versa.
        processAt = scheduler.now();
        returnMask = -1;
        if (coldPending && !bootAnnounced) {
            // The first process appearing during boot is not a second opportunity to send.
            scheduleEvidence();
            return;
        }
        requestEvidence(true);
    }

    private void requestEvidence(boolean restart) {
        if (!mayRequestEvidence() || host.launchBusy()
                || (restart ? restartAnnounced : bootAnnounced || expired())
                || lastAnnouncement >= 0 && scheduler.now() - lastAnnouncement < DIM_SETTLE_MS) return;
        long ticket = generation;
        if (!host.requestNavigationEvidence(display, () -> ticket == generation)) return;
        lastAnnouncement = scheduler.now();
        if (restart) restartAnnounced = true;
        else bootAnnounced = true;
        host.trace("priority_refresh source=" + (restart ? "dim_process" : "boot_exit")
                + " withdrawn=true grant=false before_first_window=" + coldPending);
    }

    void navigationReturned(long tabAt, long centerAt) {
        if (!withdrawn) return;
        // A menu callback cannot disprove a known competing surface. Only the
        // independent check may admit this cold start after an occupied snapshot.
        if (coldPending && waitingForVacancy) return;
        long after = Math.max(processAt, returnAfter >= 0 ? returnAfter : cycleAt);
        // A camera cancels a pending DIM launch as well as a pending snapshot.
        // In both cases callbacks received while it was visible cannot resume it.
        if (coldPending) {
            if (vehiclePriority) return;
            after = Math.max(after, vehicleReleasedAt);
        }
        long now = scheduler.now();
        boolean tabFresh = tabAt > after && tabAt <= now;
        boolean centerFresh = centerAt > after && centerAt <= now;
        if (driverChoice || !permitted || !tabFresh || !centerFresh) {
            int mask = (tabFresh ? 1 : 0) | (centerFresh ? 2 : 0) | (permitted ? 4 : 0)
                    | (driverChoice ? 8 : 0);
            if (returnMask != mask) {
                returnMask = mask;
                host.trace("priority_return waiting_after=" + withdrawalReason
                        + " fresh_navigation_tab=" + tabFresh + " fresh_center=" + centerFresh
                        + " permitted=" + permitted + " driver_choice=" + driverChoice);
            }
            return;
        }
        // A fresh pair arriving during an authorized launch can only strengthen
        // its evidence. Do not interrupt a launch and submit a competing task.
        if (firstWindowPending && host.launchBusy()) {
            host.trace("priority_return confirmed_during_first_window=true");
            return;
        }
        generation++; // Also retire a pending menu request when the wake budget has expired.
        beforeBootExit = firstWindowPending = false;
        withdrawn = bootExit = false;
        host.trace("priority_return confirmed_navigation=true after=" + withdrawalReason
                + " tab_after_ms=" + (tabAt - after) + " center_after_ms=" + (centerAt - after)
                + " attempts=" + attempts + " expired=" + expired());
        if (coldPending) {
            deferred = true;
            resume();
            return;
        }
        queue(SETTLE_MS);
    }

    void vehiclePriority(boolean active) {
        if (vehiclePriority == active) return;
        // MAIN owns both snapshot admission and the coordinator. Once admitted,
        // launchBusy stays true through DIM and Activity until synchronous completion.
        // A camera may interrupt the read-only phase, never that launch. A second
        // camera before the next health sample still has no completed read to retire.
        boolean canDeferRead = active && coldPending && beforeBootExit
                && (firstWindowPending || lastWindowReadAt < 0) && mayRequestEvidence()
                && !host.launchBusy() && presentation.currentFrameTicket() == 0 && preparedReadAt < 0;
        // A second hold can postpone a queued check, never an in-flight command.
        // Only a fresh match can start a new series. A sent return with a post-send
        // draw but no 35 can spend the remainder, never renew it or authorize a tab.
        long priorWindow = -1;
        ReturnSeries priorSeries = null;
        if (active && tabPriorityAt < 0 && !probing && mayReturnVehicleWindow() && !host.launchBusy()) {
            long confirmed = presentation.confirmedWindow();
            if (confirmed >= 0 && confirmed == host.retainedWindow(display)) priorWindow = confirmed;
            else if (vehicleWindow >= 0) {
                priorWindow = vehicleWindow;
                priorSeries = returnSeries;
            } else if (returnSeries != null && presentation.currentFrameTicket() == returnSeries.lastTicket
                    && presentation.unacknowledgedReturnWindow() == returnSeries.window) {
                if (returnSeries.remaining > 0 && scheduler.now() < returnSeries.until
                        && host.retainedWindow(display) == returnSeries.window) {
                    priorWindow = returnSeries.window;
                    priorSeries = returnSeries;
                } else host.trace("vehicle_return recheck_skipped=limit_or_window_changed");
            }
        }
        vehiclePriority = active;
        if (display < 0) return;
        host.trace("vehicle_priority active=" + active);
        if (active) {
            long exitAt = returnAfter;
            invalidate("vehicle_priority");
            vehicleWindow = priorWindow;
            returnSeries = priorSeries;
            if (vehicleWindow >= 0) host.trace("vehicle_return retained_window=" + vehicleWindow);
            if (canDeferRead) {
                // Invalidate even a successful late answer. Keep the original DRIVE
                // deadline and charge every interrupted snapshot against its budget.
                beforeBootExit = firstWindowChecks < MAX_ATTEMPTS;
                waitingForVacancy = firstWindowChecks > 0;
                if (waitingForVacancy) host.trace("cold_window interrupted_by_vehicle=true checks="
                        + firstWindowChecks + " observe_next_health=" + beforeBootExit);
                // A second exit queued before the camera must still cancel this inquiry.
                returnAfter = exitAt;
            }
            host.interruptLaunch("vehicle_priority");
        } else {
            if (vehicleWindow >= 0) {
                // Any repeated automatic request for the same window joins this return.
                deferred = false;
                restoreVehicleWindow();
                return;
            }
            if (coldPending) vehicleReleasedAt = scheduler.now();
            if (beforeBootExit) {
                host.trace("cold_window waiting_for_post_vehicle_health=true withdrawn=true");
            }
            resume();
            if (coldPending) scheduleEvidence();
        }
    }

    /** Use the existing successful SDK health observation when a boot broadcast was lost.
     * No timer can grant a withdrawal, reset the attempt budget or trigger a second launch. */
    void navigationHealth(int mode, long checkedAt, long elapsedSinceBoot) {
        if (hasVehicleReturn() && mode != 3 && checkedAt >= 0 && checkedAt <= elapsedSinceBoot
                && elapsedSinceBoot - checkedAt <= 1_500 && scheduler.now() - cycleAt >= elapsedSinceBoot - checkedAt) {
            invalidate("vehicle_return_conflicting_mode_" + mode);
            return;
        }
        // A mode-1 read queued before the switch says nothing about the prepared
        // panel. A new conflicting poll begun after confirmation of mode 3 revokes
        // the pending submission even if the mode has changed back by dispatch.
        if (firstWindowPending && preparedReadAt >= 0 && mode == 1 && checkedAt >= 0
                && checkedAt <= elapsedSinceBoot && elapsedSinceBoot - checkedAt <= 1_500
                && scheduler.now() - preparedReadAt > elapsedSinceBoot - checkedAt) {
            yieldDisplay("health_mode_1");
            return;
        }
        if (beforeBootExit && mode != 1 && checkedAt >= 0 && checkedAt <= elapsedSinceBoot
                && elapsedSinceBoot - checkedAt <= 1_500) {
            // A competing mode can surface via polling before its change callback.
            // Mode 3 during our own preparation is expected and must not revoke it.
            if (firstWindowPending && (mode == 2 || mode == 4)) {
                yieldDisplay("health_mode_" + mode);
                return;
            }
            if (!firstWindowPending) beforeBootExit = false;
        }
        // The 30 s fallback protects a missing BOOT_COMPLETED. With a confirmed
        // boot, DRIVE and settled announcement, keep the first eligible mode-1
        // sample even if the next periodic SDK read would be 15 seconds later.
        boolean announcedExit = mode == 1 && beforeBootExit && bootComplete && bootAnnounced;
        if (!coldPending || display < 0 || !driving || !permitted
                || (mode != 1 && mode != 3) || checkedAt < 0
                || (checkedAt < EARLY_HOST_MS && !announcedExit)
                || checkedAt > elapsedSinceBoot || elapsedSinceBoot - checkedAt > 1_500) return;
        if (withdrawn && bootExit && !driverChoice && mode == 1) {
            // A missing BOOT_COMPLETED must not deadlock a withdrawn cold start.
            // This health read can open only the inquiry, never clear withdrawn.
            if (!bootComplete) {
                bootComplete = true;
                host.trace("cold_start fallback=dim_health mode=1 withdrawn=true grant=false");
            }
            scheduleEvidence();
            // SDK read start is elapsedRealtime, both barriers use uptime. Compare ages
            // strictly so a sample started during the camera cannot pass after release.
            // A center callback sets feedback too. Do not spend a snapshot or
            // latch BLOCKED while the first tab is still in the callback queue.
            long tabAt = host.firstWindowTabAt();
            long after = Math.max(Math.max(lastAnnouncement, vehicleReleasedAt), Math.max(tabAt, lastWindowReadAt));
            if (bootAnnounced && tabAt >= 0 && scheduler.now() - after > elapsedSinceBoot - checkedAt) {
                tryFirstWindow(checkedAt);
            } else if (announcedExit && !repeatedColdMode && firstWindowChecks == 0 && tabAt >= 0
                    && after == lastAnnouncement && mayRequestEvidence() && !host.launchBusy()) {
                // 4.0.9 KX11: receipt of mode 1 preceded the announcement by 2 ms.
                // Only a subsequent SDK read can admit a snapshot.
                repeatedColdMode = true;
                long ticket = generation;
                host.trace("cold_window repeat_mode_read=true grant=false");
                host.repeatColdModeRead(() -> generation == ticket);
            }
            return;
        }
        if (bootComplete || !deferred || blocked()) return;
        bootComplete = true;
        host.trace("cold_start fallback=dim_health mode=" + mode);
        resume();
    }

    /** A fresh mode-1 sample after the last read can request another independent
     * snapshot. Neither a timer nor the end of a wait authorizes presentation.
     * The same budget covers transport loss, occupancy and the final vacant read.
     * Once a command is attempted it cannot spend this exemption again. */
    private void tryFirstWindow(long checkedAt) {
        if (!beforeBootExit || firstWindowPending || !feedback || !mayRequestEvidence()
                || host.launchBusy() || firstWindowChecks >= MAX_ATTEMPTS) return;
        // A partial snapshot followed by a blocker used all three reads in the
        // first 46 seconds on KX11. Keep the last one for a new health sample in
        // the second half of the original DRIVE window. Do not arm a timer.
        if (firstWindowChecks == MAX_ATTEMPTS - 1 && coldReadUnavailable && waitingForVacancy
                && scheduler.now() - began < WINDOW_MS / 2) {
            host.trace("cold_window reserve_last=true reason=incomplete_and_occupied");
            return;
        }
        firstWindowPending = true;
        long ticket = ++generation;
        long deadline = began + WINDOW_MS;
        host.trace("cold_window check=" + ++firstWindowChecks + " withdrawn=true"
                + " vacancy_required=" + waitingForVacancy + " sdk_elapsed_ms=" + checkedAt
                + " since_ignition_ms=" + (scheduler.now() - began));
        host.tryFirstWindow(display, () -> generation == ticket && scheduler.now() <= deadline, outcome -> {
            if (generation != ticket || !firstWindowPending) return;
            firstWindowPending = false;
            generation++;
            lastWindowReadAt = scheduler.now();
            if (outcome == FirstWindow.UNAVAILABLE) coldReadUnavailable = true;
            if (outcome == FirstWindow.OCCUPIED) waitingForVacancy = true;
            // Once a post-DIM observation is needed the old vacancy is gone.
            // A menu pair cannot substitute for a failed or occupied second read.
            if (outcome == FirstWindow.READY) waitingForVacancy = false;
            if (outcome == FirstWindow.FAILED) waitingForVacancy = preparedReadAt >= 0;
            beforeBootExit = (outcome == FirstWindow.UNAVAILABLE || outcome == FirstWindow.OCCUPIED)
                    && firstWindowChecks < MAX_ATTEMPTS && !expired();
            host.trace("cold_window result=" + outcome + " physical_effect=unobserved"
                    + " observe_next_health=" + beforeBootExit);
            if (outcome != FirstWindow.READY) {
                // A genuine tab/center pair may have arrived while the task was preparing.
                if (outcome == FirstWindow.FAILED) host.checkNavigationReturn();
                return;
            }
            coldPending = bootExit = withdrawn = deferred = false;
            // The coordinator already submitted the sole task and observed the
            // window. Do not schedule another launch or claim a physical frame.
            sent = true;
        });
    }

    /** MAIN. A stale read after the DIM switch may spend one remaining snapshot,
     * never a new launch attempt. No timer, later health sample or old action 35
     * can independently open this path. The caller also fences the original ticket. */
    boolean reservePreparedRead(int target) {
        if (preparedReadAt >= 0 || !firstWindowPending || target != display) return false;
        preparedReadAt = scheduler.now();
        preparedFrameTicket = presentation.currentFrameTicket();
        waitingForVacancy = true;
        if (firstWindowChecks >= MAX_ATTEMPTS || !preparedOwner(target)) return false;
        host.trace("cold_window check=" + ++firstWindowChecks + " after_dim=true withdrawn=true");
        return true;
    }

    boolean preparedOwner(int target) {
        return target == 2 && display == target && beforeBootExit && coldPending
                && firstWindowPending && feedback && mayRequestEvidence()
                && host.firstWindowTabAt() >= 0 && presentation.acknowledgedBeforeDraw()
                && preparedReadAt >= 0 && preparedFrameTicket == presentation.currentFrameTicket();
    }

    /** On a live update the SDK can answer before Android has even created
     * the new Activity. Such a reply correlates to the request but does not
     * demonstrate that the new surface was available to the vendor display.
     * Reuse only the tightly gated, presentation-only retained-window path.
     * A late/missing 35, another task, or an ordinary boot never triggers it. */
    void panelDrawn(long ticket, long window) {
        boolean firstLaunchFrame = replacementAt >= 0 && presentation.firstLaunchFrame(ticket);
        boolean earlyPermission = firstLaunchFrame && presentation.acknowledgedBeforeDraw();
        presentation.drawn(ticket, window);
        if (!firstLaunchFrame) return;
        long age = scheduler.now() - replacementAt;
        replacementAt = -1;
        if (!earlyPermission) {
            host.trace("package_return skipped=no_early_permission");
            return;
        }
        if (age < 0 || age > InstrumentPanelLaunchCoordinator.READY_TIMEOUT_MS || window < 0
                || window != presentation.confirmedWindow() || !mayReturnVehicleWindow()
                || vehicleWindow >= 0 || probing || sent || attempts != 0 || expired()) {
            host.trace("package_return skipped=window_or_priority age_ms=" + age);
            return;
        }
        // The coordinator may still be finishing this draw. A new frame,
        // same window, live priority monitor, owner and mode are checked after settling.
        // Retire any queued DRIVE probe before assigning the retained ticket.
        pending = waitingForPanel = false;
        vehicleWindow = window;
        host.trace("package_return early_35=true window=" + window + " age_ms=" + age
                + " physical_pixels=unobserved");
        restoreVehicleWindow(ticket);
    }

    private boolean mayReturnVehicleWindow() {
        return display == 2 && !coldPending && driving && ignition == DriverClimateIgnitionPolicy.DRIVE
                && permitted && !driverChoice && !blocked();
    }

    private boolean hasVehicleReturn() {
        return vehicleWindow >= 0 || (returnSeries != null && !presentation.matched()
                && presentation.currentFrameTicket() == returnSeries.lastTicket
                && scheduler.now() < returnSeries.until);
    }

    /** One refresh per distinct release after settling. No new DRIVE budget or fallback
     * launch. A fresh owner check, mode 3 and the very same window are required by Host. */
    private void restoreVehicleWindow() {
        restoreVehicleWindow(0);
    }

    private void restoreVehicleWindow(long updateTicket) {
        long window = vehicleWindow;
        // A tab that was observed and later disappeared is a loss of
        // evidence. Only a silent binding from the outset may use WMS.
        boolean silentBinding = updateTicket != 0 && host.firstWindowTabAt() < 0;
        long ticket = ++generation;
        host.trace("vehicle_return scheduled window=" + window + " since_drive_ms=" + (scheduler.now() - began));
        scheduler.after(tabPriorityAt >= 0 ? TAB_SETTLE_MS : SETTLE_MS, () -> {
            if (generation != ticket) return;
            boolean silentUpdate = silentBinding && host.firstWindowTabAt() < 0;
            if (!mayReturnVehicleWindow() || host.launchBusy()
                    || (!silentUpdate && host.retainedWindow(display) != window)
                    || (updateTicket != 0 && (presentation.currentFrameTicket() != updateTicket
                    || presentation.confirmedWindow() != window))) {
                finishVehicleReturn(ticket, false, "window_or_priority_changed");
                return;
            }
            long now = scheduler.now();
            ReturnSeries series = returnSeries;
            if (series != null) {
                if (now >= series.until || series.remaining <= 0 || series.window != window) {
                    finishVehicleReturn(ticket, false, "recheck_expired");
                    return;
                }
                series.remaining--;
                host.trace("vehicle_return recheck_after_missing_35=true grant=false remaining="
                        + series.remaining);
            }
            probing = true;
            long deadline = series == null ? now + 6_000 : Math.min(series.until, now + 6_000);
            scheduler.after(deadline - now, () -> finishVehicleReturn(ticket, false, "timeout"));
            BooleanSupplier current = () -> generation == ticket && scheduler.now() < deadline;
            Consumer<Boolean> done = accepted -> finishVehicleReturn(ticket, accepted, "completion");
            if (silentUpdate) host.verifyUpdatedWindow(display, window, current, done);
            else host.restoreRetained(display, window, current, done);
        });
    }

    private void finishVehicleReturn(long ticket, boolean accepted, String reason) {
        if (generation != ticket) return;
        generation++;
        probing = false;
        long frameTicket = presentation.currentFrameTicket();
        if (!accepted || tabPriorityAt >= 0 || frameTicket == 0 || presentation.matched()) {
            returnSeries = null;
        } else {
            if (returnSeries == null) returnSeries = new ReturnSeries(vehicleWindow, scheduler.now());
            returnSeries.lastTicket = frameTicket;
        }
        vehicleWindow = tabPriorityAt = -1;
        sent = accepted;
        // Only InstrumentPresentation can match a new SDK 35 and draw to this command.
        host.trace("vehicle_return " + reason + " sent=" + sent + " physical_effect=unobserved");
    }

    private boolean blocked() {
        return powerOff || conflict || vehiclePriority || Boolean.FALSE.equals(dimEngine) || withdrawn;
    }

    boolean permitsRepair() {
        return vehicleWindow < 0 && !coldPending && !blocked() && !probing && !presentation.observing();
    }

    /**
     * The first cold request owns no DIM mode yet. Keep observing callbacks, including
     * exits, while waiting for both the ordinary boot broadcast and an independent DRIVE.
     * If the broadcast is lost, a later host event or fresh DIM health read can resume it.
     */
    boolean admitLaunch(boolean automatic, boolean ready, String reason, boolean lockedBoot,
                        long elapsedSinceBoot) {
        boolean boot = "boot:android.intent.action.BOOT_COMPLETED".equals(reason);
        boolean hostStart = "integration-host".equals(reason);
        boolean replaced = "boot:android.intent.action.MY_PACKAGE_REPLACED".equals(reason);
        boolean bypass = !automatic || replaced
                || reason.contains("QUICKBOOT_POWERON");
        if (bypass) {
            boolean update = automatic && replaced && !replacementObserved && !ready
                    && display == 2 && !coldPending && elapsedSinceBoot >= EARLY_HOST_MS;
            if (replaced) replacementObserved = true;
            if (!admit(automatic, ready)) return false;
            if (update) {
                replacementAt = scheduler.now();
                host.trace("package_return awaiting_launch_frame=true");
            }
            startupClassified = true;
            coldPending = false;
            return true;
        }
        if (!startupClassified) {
            startupClassified = true;
            coldPending = !ready && (lockedBoot || boot || elapsedSinceBoot < EARLY_HOST_MS);
        }
        if (boot && bootComplete && !coldPending) {
            host.trace("cold_start duplicate_boot=true");
            return false;
        }
        if (boot) bootComplete = true;
        if (!coldPending) return admit(automatic, ready);
        if (!bootComplete && hostStart && elapsedSinceBoot >= MISSING_BOOT_HOST_MS) {
            bootComplete = true;
            host.trace("cold_start fallback=late_host");
        }
        // A disconnected observation channel does not veto a normal first launch.
        // A confirmed OEM conflict stays latched even when the binding is lost.
        if (!bootComplete || !driving || ignition != DriverClimateIgnitionPolicy.DRIVE || blocked()) {
            deferred = !withdrawn;
            scheduleEvidence();
            host.trace("cold_start waiting boot_complete=" + bootComplete + " drive=" + driving
                    + " permitted=" + permitted + " withdrawn=" + withdrawn + " reason=" + reason);
            return false;
        }
        coldPending = false;
        deferred = false;
        host.trace("cold_start admitted reason=" + reason + " elapsed_ms=" + elapsedSinceBoot);
        queue(SETTLE_MS);
        return true;
    }

    /** True means the request is owned by this cycle, including an outstanding normal launch. */
    boolean admit(boolean automatic, boolean ready) {
        if (!automatic) {
            if (conflict || vehiclePriority || Boolean.FALSE.equals(dimEngine)) return false;
            withdrawn = driverChoice = deferred = bootExit = false;
            invalidate("manual");
            return true;
        }
        if (vehicleWindow >= 0) {
            host.trace("coalesced reason=vehicle_return");
            return false;
        }
        if (blocked()) {
            if (!withdrawn) deferred = true;
            host.trace("automatic_deferred off=" + powerOff + " conflict=" + conflict
                    + " withdrawn=" + withdrawn
                    + (withdrawn ? " last_exit=" + withdrawalReason + " driver_choice=" + driverChoice : ""));
            return false;
        }
        deferred = false;
        if (probing || (ready && driving && !expired() && (pending || sent
                || waitingForPanel || attempts >= MAX_ATTEMPTS || presentation.matched()))) {
            host.trace("coalesced reason=drive_cycle");
            return false;
        }
        return true;
    }

    void interruptedAutomatic() {
        if (!withdrawn && display >= 0) deferred = true;
    }

    private void resume() {
        if (!deferred || blocked() || display < 0) return;
        if (coldPending && (!bootComplete || !driving
                || ignition != DriverClimateIgnitionPolicy.DRIVE)) return;
        deferred = false;
        host.resumeLaunch();
    }

    void readinessChanged() {
        if (waitingForPanel && permitted && !expired() && host.mayProbe(display)) queue(SETTLE_MS);
    }

    private void arm(boolean initial) {
        if (driving) return;
        driving = true;
        began = scheduler.now();
        cycleAt = began;
        returnAfter = -1;
        if (initial && !blocked()) presentation.initialDrive(began);
        else presentation.invalidate(began, "drive_boundary");
        host.trace("armed source=drive vendor_permitted=" + permitted);
        if (coldPending) scheduleEvidence();
        queue(SETTLE_MS);
    }

    private void invalidate(String reason) {
        generation++;
        replacementAt = -1;
        if (vehicleWindow >= 0) host.trace("vehicle_return cancelled=" + reason);
        returnSeries = null;
        vehicleWindow = tabPriorityAt = -1;
        beforeBootExit = firstWindowPending = false;
        lastWindowReadAt = -1;
        waitingForVacancy = false;
        pending = probing = sent = sentBeforeFeedback = waitingForPanel = false;
        cycleAt = scheduler.now();
        returnAfter = -1;
        returnMask = -1;
        presentation.invalidate(cycleAt, reason);
    }

    private void reset(String reason) {
        invalidate(reason);
        driving = feedback = false;
        bootExit = bootAnnounced = restartAnnounced = evidencePending = false;
        lastAnnouncement = processAt = vehicleReleasedAt = -1;
        attempts = firstWindowChecks = 0;
        coldReadUnavailable = repeatedColdMode = false;
        preparedReadAt = -1;
        preparedFrameTicket = 0;
    }

    private boolean expired() {
        long age = scheduler.now() - began;
        return age < 0 || age > WINDOW_MS;
    }

    private void queue(long delay) {
        if (vehicleWindow >= 0 || coldPending || !driving || !permitted || blocked() || pending || sent
                || attempts >= MAX_ATTEMPTS || expired() || presentation.matched()) return;
        waitingForPanel = false;
        pending = true;
        long ticket = ++generation;
        scheduler.after(delay, () -> {
            if (ticket != generation) return;
            if (coldPending) { pending = false; return; }
            if (expired()) { pending = false; host.trace("expired"); return; }
            if (presentation.matched()) { pending = false; return; }
            if (host.launchBusy() || presentation.observing()) {
                pending = false;
                queue(250);
                return;
            }
            if (!host.mayProbe(display)) {
                pending = false;
                waitingForPanel = true;
                host.trace("deferred reason=awaiting_window_or_idle_navigation");
                return;
            }
            probing = true;
            host.trace("probe attempt=" + (++attempts) + " since_ignition_ms=" + (scheduler.now()-began)
                    + " feedback=" + feedback);
            scheduler.after(6_000, () -> finish(ticket, false, "timeout"));
            host.present(display, () -> generation == ticket,
                    accepted -> finish(ticket, accepted, "completion"));
        });
    }

    private void finish(long ticket, boolean accepted, String source) {
        if (generation != ticket) return;
        generation++;
        pending = probing = false;
        // Local success pauses repeats. Only action 35 + a fresh draw can close the evidence.
        sent = accepted;
        sentBeforeFeedback = accepted && !feedback;
        host.trace(source + " sent=" + sent + " attempt=" + attempts
                + " sdk_and_window_ready=" + presentation.matched() + " physical_effect=unobserved");
        if (sent || attempts >= MAX_ATTEMPTS) return;
        long remaining = LAST_PROBE_WITHOUT_FEEDBACK_MS - (scheduler.now() - began);
        if (attempts == MAX_ATTEMPTS - 1 && !feedback && remaining > 5_000) {
            long waiting = generation;
            host.trace("deferred reason=awaiting_dim_feedback fallback_ms=" + remaining);
            scheduler.after(remaining, () -> {
                if (generation == waiting) queue(0);
            });
            return;
        }
        queue(attempts == 1 ? 2_000 : 5_000);
    }
}
