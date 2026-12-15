/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import dezz.status.widget.driver.DriverClimateIgnitionPolicy;

/**
 * One bounded presentation repair per real ignition cycle. Android can keep display 2 and
 * the panel task alive while the physical DIM wakes later. No boot-relative expiry.
 * Only the MAIN scheduler mutates this state. Workers can read the cancellation token.
 */
final class InstrumentWakeRecovery {
    static final String IGNITION = "ISensor.ignition_state";
    private static final long SETTLE_MS = 900;
    private static final long WINDOW_MS = 120_000;
    private static final long LAST_PROBE_WITHOUT_FEEDBACK_MS = 60_000;
    private static final int MAX_ATTEMPTS = 3;

    interface Host {
        /** MAIN only. A missing window needs positive confirmation of idle navigation. */
        boolean mayProbe(int display);
        void present(int display, BooleanSupplier current, Consumer<Boolean> complete);
        void trace(String reason);
    }

    private final InstrumentPanelLaunchCoordinator.Scheduler scheduler;
    private final Host host;
    private volatile long generation;
    private int display = -1, attempts;
    private long began;
    private boolean driving, permitted, pending, sent, feedback, sentBeforeFeedback, waitingForPanel;
    private Boolean dimEngine;
    private long ignition = -1;

    InstrumentWakeRecovery(InstrumentPanelLaunchCoordinator.Scheduler scheduler, Host host) {
        this.scheduler = scheduler;
        this.host = host;
    }

    void watch(int target) {
        watch(target, false);
    }

    void watch(int target, boolean powerCycle) {
        if (!powerCycle && target == display) return;
        reset();
        display = target;
        ignition = -1;
        dimEngine = null;
        permitted = false;
        feedback = false;
        host.trace("watch display=" + display + " power_cycle=" + powerCycle);
    }

    void ignition(double raw) {
        if (display < 0 || !Double.isFinite(raw) || raw != Math.rint(raw)) return;
        long next = (long) raw;
        if (ignition == next) return;
        ignition = next;
        host.trace("ignition raw=" + ignition);
        if (next == DriverClimateIgnitionPolicy.DRIVE) {
            if (!Boolean.FALSE.equals(dimEngine)) arm("drive");
        } else if (next == DriverClimateIgnitionPolicy.UNKNOWN
                && driving && Boolean.TRUE.equals(dimEngine)) {
            // The initial sensor snapshot may arrive after the affirmative engine event.
            // UNKNOWN alone cannot arm a cycle or undo a previous explicit OFF.
            host.trace("ignition unknown retaining_engine_confirmation");
        } else {
            // ACC/ON/START are not evidence the car reached DRIVE.
            reset();
        }
    }

    void vendor(Boolean observedEngine, boolean permit, boolean menuObserved) {
        if (display < 0) return;
        boolean engineStarted = Boolean.TRUE.equals(observedEngine) && !Boolean.TRUE.equals(dimEngine);
        dimEngine = observedEngine;
        if (Boolean.FALSE.equals(observedEngine)) reset();
        boolean changed = permit != permitted;
        permitted = permit;
        if (!permitted && changed) {
            generation++;
            pending = false;
            host.trace("deferred reason=oem_priority_or_disconnected");
        }
        boolean firstFeedback = !feedback && menuObserved;
        feedback = menuObserved;
        // Only an actual engine callback can substitute for missing sensor data.
        if (engineStarted && (ignition < 0 || ignition == DriverClimateIgnitionPolicy.UNKNOWN
                || ignition == DriverClimateIgnitionPolicy.DRIVE)) arm("engine_callback");
        if (!driving || !permitted) return;
        // At most one follow-up after a preliminary send with no DIM menu feedback.
        // MENU_CLOSE alone cannot arm this path and never permits a mode change.
        if (firstFeedback && sentBeforeFeedback) {
            sentBeforeFeedback = false;
            sent = false;
        }
        if (changed || firstFeedback) queue(SETTLE_MS);
        else readinessChanged();
    }

    /** Either the last required menu callback or a normal launch can unblock the same wait. */
    void readinessChanged() {
        if (waitingForPanel && permitted && !expired() && host.mayProbe(display)) queue(SETTLE_MS);
    }

    private void arm(String source) {
        if (driving) return;
        driving = true;
        began = scheduler.now();
        host.trace("armed source=" + source + " vendor_permitted=" + permitted);
        queue(SETTLE_MS);
    }

    private void reset() {
        generation++;
        driving = pending = sent = sentBeforeFeedback = waitingForPanel = false;
        attempts = 0;
    }

    private boolean expired() {
        long age = scheduler.now() - began;
        return age < 0 || age > WINDOW_MS;
    }

    private void queue(long delay) {
        if (!driving || !permitted || pending || sent || attempts >= MAX_ATTEMPTS || expired()) return;
        waitingForPanel = false;
        pending = true;
        long ticket = ++generation;
        scheduler.after(delay, () -> {
            if (ticket != generation) return;
            if (expired()) { pending = false; host.trace("expired"); return; }
            if (!host.mayProbe(display)) {
                // Do not spend one of the three owner checks while the DIM is still starting.
                pending = false;
                waitingForPanel = true;
                host.trace("deferred reason=awaiting_window_or_idle_navigation");
                return;
            }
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
        pending = false;
        sent = accepted;
        sentBeforeFeedback = accepted && !feedback;
        host.trace(source + " sent=" + sent + " attempt=" + attempts
                + " physical_effect=unobserved");
        if (sent || attempts >= MAX_ATTEMPTS) return;
        long remaining = LAST_PROBE_WITHOUT_FEEDBACK_MS - (scheduler.now() - began);
        if (attempts == MAX_ATTEMPTS - 1 && !feedback && remaining > 5_000) {
            // Two negative startup snapshots are common before DIM has reported a tab.
            // Leave the last check available to the first permitted callback, with a
            // bounded fallback if the vendor never emits one. Any new ticket cancels it.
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
