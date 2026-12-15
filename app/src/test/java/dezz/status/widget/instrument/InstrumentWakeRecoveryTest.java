/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.junit.Test;
import static dezz.status.widget.driver.DriverClimateIgnitionPolicy.*;
import static org.junit.Assert.*;

public final class InstrumentWakeRecoveryTest {
    private static final class Event {
        final long due;
        final Runnable action;
        Event(long due, Runnable action) { this.due = due; this.action = action; }
    }

    private static final class Stand implements InstrumentPanelLaunchCoordinator.Scheduler,
            InstrumentWakeRecovery.Host {
        final PriorityQueue<Event> jobs = new PriorityQueue<>(Comparator.comparingLong(e -> e.due));
        final InstrumentWakeRecovery wake = new InstrumentWakeRecovery(this, this);
        final List<BooleanSupplier> guards = new ArrayList<>();
        final List<Consumer<Boolean>> completions = new ArrayList<>();
        boolean hold, accept = true, readyWindow = true, idleNavigation;
        long time;
        Stand() { wake.watch(2); wake.vendor(null, true, false); }
        @Override public long now() { return time; }
        @Override public void after(long delay, Runnable r) { jobs.add(new Event(time + delay, r)); }
        void advance(long ms) {
            long end = time + ms;
            while (!jobs.isEmpty() && jobs.element().due <= end) {
                Event e = jobs.remove();
                time = e.due;
                e.action.run();
            }
            time = end;
        }
        @Override public void trace(String ignored) {}
        @Override public boolean mayProbe(int display) {
            return readyWindow || idleNavigation;
        }
        @Override public void present(int display, BooleanSupplier current, Consumer<Boolean> complete) {
            assertEquals(2, display);
            assertTrue(current.getAsBoolean());
            guards.add(current);
            completions.add(complete);
            if (!hold) complete.accept(accept);
        }
        int count() { return guards.size(); }
    }

    @Test public void lateDriveHasNoBootTimeoutAndNoRepeatedActionForSameSignal() {
        for (long seconds : new long[]{30, 60, 120, 600}) {
            Stand s = new Stand();
            s.wake.ignition(ACC);
            s.advance(seconds * 1000);
            s.wake.ignition(ON);
            s.wake.ignition(START);
            s.advance(3000);
            assertEquals(0, s.count());
            s.wake.ignition(DRIVE);
            s.advance(1000);
            assertEquals(1, s.count());
            for (int i=0; i<30; i++) {
                s.wake.ignition(DRIVE);
                s.advance(1000);
            }
            assertEquals(1, s.count());
        }
    }

    @Test public void unknownEngineAndMenuCloseCannotLaunchAndOffOverridesStaleEngineOn() {
        Stand s = new Stand();
        s.wake.vendor(null, true, true);
        s.wake.ignition(Double.NaN);
        s.wake.ignition(DRIVE + .1);
        s.advance(70000);
        assertEquals(0, s.count());
        s.wake.ignition(OFF);
        s.wake.vendor(true, true, true);
        s.advance(3000);
        assertEquals(0, s.count());
    }

    @Test public void engineCallbackWorksWhenSensorUnavailableAndFalseCancels() {
        Stand s = new Stand();
        s.wake.vendor(true, true, true);
        s.advance(300);
        s.wake.vendor(false, false, true);
        s.advance(16000);
        assertEquals(0, s.count());
        s.wake.vendor(true, true, true);
        s.advance(16000);
        assertEquals(1,s.count());
        s.wake.vendor(true, true, true);
        s.advance(16000);
        assertEquals(1,s.count());
    }

    @Test public void lateDimMenuFeedbackAfterDriveCanRefreshOnceOnly() {
        Stand s = new Stand();
        s.wake.ignition(DRIVE);
        s.advance(60_000);
        assertEquals(1,s.count());
        for (int i=0; i<100; i++) {
            s.wake.vendor(null, true, true);
            s.advance(1550);
        }
        assertEquals(2,s.count());
    }

    @Test public void missingWindowWaitsForBothMenuCallbacksWithoutSpendingChecks() {
        for (int delay : new int[]{10_000, 30_000, 60_000, 105_000, 130_000}) {
            Stand s = new Stand();
            s.readyWindow = false;
            s.accept = false;
            s.wake.ignition(DRIVE);
            s.advance(10_000);
            assertEquals(0, s.count());
            s.wake.vendor(null, true, true); // first report only, e.g. tab 2
            s.advance(delay - 10_000);
            assertEquals(0, s.count());
            s.idleNavigation = true;
            s.wake.vendor(null, true, true); // center 0 completes the pair
            s.advance(15_000);
            assertEquals(delay < 120_000 ? 3 : 0, s.count());
        }
    }

    @Test public void normalWindowCanUnblockWaitButNeitherOffNorPriorityCanBeBypassed() {
        Stand s = new Stand();
        s.readyWindow = false;
        s.wake.ignition(DRIVE);
        s.advance(30_000);
        s.wake.vendor(null, false, true);
        s.readyWindow = true;
        s.wake.readinessChanged();
        s.advance(5_000);
        assertEquals(0, s.count());
        s.wake.vendor(null, true, true);
        s.wake.ignition(OFF);
        s.advance(5_000);
        assertEquals(0, s.count());
        s.readyWindow = false;
        s.wake.ignition(DRIVE);
        s.advance(30_000);
        s.readyWindow = true;
        for (int i = 0; i < 20; i++) s.wake.readinessChanged();
        s.advance(5_000);
        assertEquals(1, s.count());
    }

    @Test public void unknownSnapshotAndConfirmedEngineCanArriveInEitherOrder() {
        for (boolean sensorFirst : new boolean[]{false, true}) {
            Stand s = new Stand();
            if (sensorFirst) s.wake.ignition(UNKNOWN);
            s.wake.vendor(true, true, true);
            s.advance(50);
            if (!sensorFirst) s.wake.ignition(UNKNOWN);
            s.advance(5_000);
            assertEquals(1, s.count());
            s.wake.ignition(DRIVE);
            s.wake.ignition(UNKNOWN);
            s.wake.vendor(true, true, true);
            s.advance(5_000);
            assertEquals(1, s.count());
            s.wake.ignition(OFF);
            s.wake.ignition(UNKNOWN);
            s.wake.vendor(true, true, true);
            s.advance(5_000);
            assertEquals(1, s.count());
        }
    }

    @Test public void quickBootInvalidatesOldWorkAndAcceptsSameDriveFromFreshSubscription() {
        for (boolean pending : new boolean[]{false, true}) {
            Stand s = new Stand();
            s.hold = pending;
            s.wake.ignition(DRIVE);
            s.advance(1_000);
            assertEquals(1, s.count());
            s.wake.watch(2, true);
            assertFalse(s.guards.get(0).getAsBoolean());
            s.completions.get(0).accept(true);
            s.wake.vendor(null, true, true);
            s.advance(20_000);
            assertEquals(1, s.count()); // no carry-over while fresh data is unavailable
            s.hold = false;
            s.wake.ignition(DRIVE);
            s.advance(2_000);
            assertEquals(2, s.count());
            s.wake.watch(2, false);
            s.wake.ignition(DRIVE);
            s.advance(20_000);
            assertEquals(2, s.count());
        }
    }

    @Test public void freshDriverCyclePermitsAnotherRefreshButOldCompletionCannotWin() {
        Stand s = new Stand();
        s.hold = true;
        s.wake.ignition(DRIVE);
        s.advance(1200);
        s.wake.ignition(LOCK);
        assertFalse(s.guards.get(0).getAsBoolean());
        s.wake.ignition(DRIVE);
        s.completions.get(0).accept(true);
        s.advance(1200);
        assertEquals(2,s.count());
        assertTrue(s.guards.get(1).getAsBoolean());
    }

    @Test public void disabledOrRetargetedPanelRevokesQueuedAndInFlightWork() {
        for(int target : new int[]{-1,3}) {
            for (int delay : new int[]{0, 1500}) {
                Stand s = new Stand();
                s.hold = true;
                s.wake.ignition(DRIVE);
                s.advance(delay);
                s.wake.watch(target);
                for(BooleanSupplier guard:s.guards) assertFalse(guard.getAsBoolean());
                for(Consumer<Boolean> completion:s.completions) completion.accept(false);
                s.advance(180000);
                assertEquals(delay == 0 ? 0 : 1, s.count());
            }
        }
    }

    @Test public void priorityScreenRevokesInFlightSignalAndAllowsOnlyOneResumption() {
        Stand s = new Stand();
        s.hold = true;
        s.wake.ignition(DRIVE);
        s.advance(1500);
        s.wake.vendor(null, false, true);
        assertFalse(s.guards.get(0).getAsBoolean());
        s.advance(8000);
        assertEquals(1,s.count());
        s.hold = false;
        s.wake.vendor(null, true, true);
        s.advance(40000);
        assertEquals(2,s.count());
    }

    @Test public void disconnectedDimWaitsForReconnectButStaleDriveWindowExpires() {
        for(int delay : new int[]{20_000, 150_000}) {
            Stand s = new Stand();
            s.wake.vendor(null, false, false);
            s.wake.ignition(DRIVE);
            s.advance(delay);
            assertEquals(0,s.count());
            s.wake.vendor(null,true,false);
            s.advance(20000);
            assertEquals(delay < 120000 ? 1 : 0,s.count());
        }
    }

    @Test public void unavailableOwnerAndHungWorkersHaveBoundedAttempts() {
        for(boolean hold : new boolean[]{true,false}) {
            Stand s = new Stand();
            s.hold = hold;
            s.accept = false;
            s.wake.ignition(DRIVE);
            s.advance(90000);
            assertEquals(3,s.count());
            for(BooleanSupplier guard:s.guards) assertFalse(guard.getAsBoolean());
            for(Consumer<Boolean> completion:s.completions) completion.accept(true);
            s.advance(60000);
            assertEquals(3,s.count());
        }
    }

    @Test public void twoEarlyConflictsLeaveOneCheckForDelayedDimFeedback() {
        Stand s = new Stand();
        s.accept = false;
        s.wake.ignition(DRIVE);
        s.advance(44_000);
        assertEquals(2, s.count());
        s.accept = true;
        s.wake.vendor(null, true, true);
        s.advance(1_000);
        assertEquals(3, s.count());
        s.wake.vendor(null, true, true);
        s.advance(120_000);
        assertEquals(3, s.count());
    }

    @Test public void delayedCheckStillRequiresPriorityAndTheSameIgnitionCycle() {
        for (int kind = 0; kind < 4; kind++) {
            Stand s = new Stand();
            s.accept = false;
            s.wake.ignition(DRIVE);
            s.advance(15_000);
            assertEquals(2, s.count());
            if (kind == 0) s.wake.vendor(null, false, true);
            if (kind == 1) s.wake.ignition(OFF);
            if (kind == 2) s.wake.watch(-1);
            s.advance(44_999);
            assertEquals(2, s.count());
            s.advance(30_000);
            assertEquals(kind == 3 ? 3 : 2, s.count());
        }
    }
}
