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
        final List<BooleanSupplier> refreshes = new ArrayList<>();
        @Override public boolean requestNavigationEvidence(int display, BooleanSupplier current) {
            if (!wake.evidenceTargetAllowed(display, readyWindow)) return false;
            assertTrue(current.getAsBoolean());
            return refreshes.add(current);
        }
        final List<Consumer<Boolean>> completions = new ArrayList<>();
        long observedTabAt = -1;
        final List<BooleanSupplier> repeats = new ArrayList<>();
        @Override public void repeatColdModeRead(BooleanSupplier current) { repeats.add(current); }
        @Override public long firstWindowTabAt() { return observedTabAt; }
        final List<BooleanSupplier> coldGuards = new ArrayList<>();
        final List<Consumer<InstrumentWakeRecovery.FirstWindow>> coldResults = new ArrayList<>();
        @Override public void tryFirstWindow(int display, BooleanSupplier current,
                Consumer<InstrumentWakeRecovery.FirstWindow> complete) {
            assertEquals(2, display);
            assertTrue(current.getAsBoolean());
            coldGuards.add(current);
            coldResults.add(complete);
        }
        final List<String> journal = new ArrayList<>();
        boolean hold, accept = true, readyWindow = true, idleNavigation, busy;
        long tabAt = -1, centerAt = -1;
        @Override public void checkNavigationReturn() {
            if (idleNavigation) wake.navigationReturned(tabAt, centerAt);
        }
        int resumes;
        @Override public boolean launchBusy() { return busy; }
        @Override public void resumeLaunch() { resumes++; }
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
        @Override public void trace(String event) { journal.add(event); }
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
        long windowEpoch = -1;
        int returns;
        int updateInspections;
        boolean verifiedWindow;
        @Override public void verifyUpdatedWindow(int display, long window, BooleanSupplier current,
                                     Consumer<Boolean> complete) {
            updateInspections++;
            if (verifiedWindow && windowEpoch == window) restoreRetained(display, window, current, complete);
            else complete.accept(false);
        }
        @Override public long retainedWindow(int display) {
            return readyWindow && display == 2 && observedTabAt >= 0 ? windowEpoch : -1;
        }
        @Override public void restoreRetained(int display, long window, BooleanSupplier current,
                                    Consumer<Boolean> complete) {
            assertEquals(windowEpoch, window);
            returns++;
            present(display, current, complete);
        }
        int count() { return guards.size(); }
    }

    private static final String HOST = "integration-host";
    private static final String BOOT = "boot:android.intent.action.BOOT_COMPLETED";
    private static final String RESUME = "power-or-priority-return";
    private static final String UPDATE = "boot:android.intent.action.MY_PACKAGE_REPLACED";

    /** KX11 25 Dec, 10:33:47. Host started first. The two permissions were
     * received on Binder before the first frame at 441310 ms of uptime. */
    private static Stand updatedPanel(boolean beforeDraw) {
        return updatedPanel(beforeDraw, true);
    }

    private static Stand updatedPanel(boolean beforeDraw, boolean tab) {
        Stand s = new Stand();
        // The listener was not yet connected at the initial DRIVE reading.
        s.wake.vendor(null, false, false, false);
        s.advance(438932);
        assertTrue(s.wake.admitLaunch(true, false, HOST, false, s.time));
        s.busy = true;
        s.advance(192);
        assertTrue(s.wake.admitLaunch(true, false, UPDATE, false, s.time));
        s.advance(93);
        s.wake.ignition(DRIVE);
        if (tab) s.observedTabAt = s.time;
        s.wake.vendor(null, true, tab);
        long attempt = s.wake.presentation.begin(438995, "launch", () -> s.busy);
        s.advance(119);
        s.wake.presentation.sent(attempt, true);
        s.advance(254);
        if (beforeDraw) s.wake.action(35, 439261);
        s.advance(328);
        if (beforeDraw) s.wake.action(35, 439761);
        s.advance(717);
        if (beforeDraw) s.wake.presentation.deadline(attempt);
        s.advance(675);
        assertEquals(441310, s.time);
        s.windowEpoch = 7;
        s.wake.panelDrawn(attempt, s.windowEpoch);
        s.busy = false;
        assertEquals(beforeDraw, s.wake.presentation.matched());
        return s;
    }

    @Test public void update412WithoutTabRequiresIndependentWindowInspection() {
        for (boolean verified : new boolean[]{false, true}) {
            Stand s = updatedPanel(true, false);
            s.verifiedWindow = verified;
            s.advance(15_000);
            assertEquals(1, s.updateInspections);
            assertEquals(verified ? 1 : 0, s.count());
            assertEquals(verified ? 1 : 0, s.returns);
            assertEquals(-1, s.observedTabAt);
        }
        Stand camera = updatedPanel(true, false);
        camera.verifiedWindow = true;
        camera.wake.vehiclePriority(true);
        camera.advance(3_000);
        assertEquals(0, camera.updateInspections);
        assertEquals(0, camera.count());
    }

    @Test public void updateWithEarlyPermissionChecksSameWindowOnceAfterDraw() {
        Stand s = updatedPanel(true);
        s.hold = true;
        s.advance(899);
        assertEquals(0, s.count());
        s.advance(1);
        assertEquals(1, s.returns);
        assertEquals(1, s.count());
        long fresh = s.wake.presentation.begin(s.time, "vehicle_return", s.guards.get(0));
        s.wake.presentation.sent(fresh, true);
        s.completions.get(0).accept(true);
        s.wake.panelDrawn(fresh, s.windowEpoch);
        s.advance(1500);
        s.wake.presentation.deadline(fresh);
        // No response does not imply a hidden panel. No further send until
        // another real priority cycle, as on the successful 11:42:22 return.
        assertFalse(s.wake.presentation.matched());
        assertEquals(s.windowEpoch, s.wake.presentation.unacknowledgedReturnWindow());
        assertFalse(s.wake.admitLaunch(true, true, UPDATE, false, s.time));
        s.advance(20_000);
        assertEquals(1, s.count());
        s.wake.vehiclePriority(true);
        s.advance(1_000);
        s.wake.vehiclePriority(false);
        s.advance(1_000);
        assertEquals(2, s.returns);
    }

    @Test public void updateMustNotRefreshAWindowWithoutEarlyPermission() {
        Stand s = updatedPanel(false);
        // A callback received in the observation interval but processed
        // after the frame cannot trigger an update-specific refresh.
        s.wake.action(35, 439761);
        assertTrue(s.wake.presentation.matched());
        s.wake.panelDrawn(s.wake.presentation.currentFrameTicket(), s.windowEpoch);
        s.advance(30_000);
        assertEquals(0, s.count());
        assertEquals(0, s.returns);
    }

    @Test public void updateCannotOverrideNewPrioritiesOrSpendAnotherLaunchTicket() {
        for (String stop : new String[]{"window", "tab", "camera", "call", "off", "exit", "mode",
                "service", "driver", "busy", "disconnect", "health", "new_attempt"}) {
            Stand s = updatedPanel(true);
            s.advance(180);
            switch (stop) {
                case "window": s.windowEpoch++; break;
                case "tab": s.observedTabAt = -1; break;
                case "camera": s.wake.vehiclePriority(true); break;
                case "call": s.wake.vendor(null, false, true); break;
                case "off": s.wake.ignition(OFF); break;
                case "exit": s.wake.action(33, s.time); break;
                case "mode": s.wake.mode(2, s.time); break;
                case "service": s.wake.watch(-1, true); break;
                case "driver": s.wake.yieldDisplay("driver_choice"); break;
                case "busy": s.busy = true; break;
                case "disconnect": s.wake.vendor(null, false, false, false); break;
                case "health": s.wake.navigationHealth(1, s.time, s.time); break;
                case "new_attempt": s.wake.presentation.begin(s.time, "launch", () -> true); break;
            }
            s.advance(15_000);
            assertEquals(stop, 0, s.count());
            assertEquals(stop, 0, s.returns);
            assertEquals(stop, 0, s.updateInspections);
        }
    }

    @Test public void inFlightUpdateOwnerCheckExpiresAndCannotOutliveWithdrawal() {
        for (boolean withdraw : new boolean[]{false, true}) {
            Stand s = updatedPanel(true);
            s.hold = true;
            s.advance(900);
            assertTrue(s.guards.get(0).getAsBoolean());
            if (withdraw) s.wake.action(36, s.time);
            else s.advance(6_000);
            assertFalse(s.guards.get(0).getAsBoolean());
            s.completions.get(0).accept(true);
            s.advance(60_000);
            assertEquals(1, s.count());
        }
    }

    private static Stand confirmed408(long priorityAt) {
        Stand s = new Stand();
        s.windowEpoch = 11;
        // A real tab observation, no center or engine callback, like the KX11 cold start.
        s.wake.ignition(DRIVE);
        s.advance(36);
        s.observedTabAt = s.time;
        s.wake.vendor(null, true, true);
        s.advance(74);
        assertTrue(s.wake.admit(true, false));
        long first = s.wake.presentation.begin(s.time, "launch", () -> true);
        s.wake.presentation.sent(first, true);
        s.advance(317);
        s.wake.action(35, s.time);
        s.advance(773);
        s.wake.presentation.drawn(first, s.windowEpoch);
        assertTrue(s.wake.presentation.matched());
        s.advance(priorityAt - s.time);
        assertEquals(0, s.count());
        return s;
    }

    @Test public void completed408PresentationGetsOneNewRequestOnEitherSideOfColdDeadline() {
        for (long[] times : new long[][]{{100_185, 105_813}, {52_569, 128_427}}) {
            Stand s = confirmed408(times[0]);
            long old = s.wake.presentation.currentFrameTicket();
            s.wake.vehiclePriority(true);
            assertFalse(s.wake.presentation.matched());
            assertFalse(s.wake.admit(true, true));
            s.advance(times[1] - times[0]);
            assertEquals(0, s.count());
            s.hold = true;
            s.wake.vehiclePriority(false);
            s.wake.vehiclePriority(false);
            assertFalse(s.wake.admit(true, true));
            s.advance(1_000);
            assertEquals(1, s.returns);
            assertEquals(1, s.count());
            assertEquals(0, s.resumes);
            BooleanSupplier current = s.guards.get(0);
            assertTrue(current.getAsBoolean());
            long fresh = s.wake.presentation.begin(s.time, "vehicle_return", current);
            assertTrue(fresh > old);
            s.wake.presentation.sent(fresh, true);
            s.completions.get(0).accept(true);
            s.wake.action(35, 427);
            s.wake.presentation.drawn(old);
            assertFalse(s.wake.presentation.matched());
            s.advance(210);
            s.wake.action(35, s.time);
            assertFalse(s.wake.presentation.matched());
            s.wake.presentation.drawn(fresh, s.windowEpoch);
            assertTrue(s.wake.presentation.matched());
            s.advance(120_000);
            assertEquals(1, s.count());
            // A second real release requires that second confirmation.
            s.wake.vehiclePriority(true);
            s.advance(3_000);
            s.wake.vehiclePriority(false);
            s.advance(1_000);
            assertEquals(2, s.returns);
        }
    }

    @Test public void returnCannotBorrowAConfirmationFromAnOlderActivityOrMissingTab() {
        for (boolean replaced : new boolean[]{false, true}) {
            Stand s = confirmed408(52_569);
            if (replaced) s.windowEpoch++;
            else s.observedTabAt = -1;
            s.wake.vehiclePriority(true);
            s.advance(75_858);
            s.wake.vehiclePriority(false);
            s.advance(5_000);
            assertEquals(0, s.count());
        }
    }

    @Test public void retainedReturnCannotOutliveDriverPowerWindowOrPriority() {
        for (String event : new String[]{"driver","33","36","mode1","mode2","mode4","menu",
                "disconnect","off","screen","window","missing","manual","busy","health","unknown"}) {
            Stand s = confirmed408(52_569);
            s.wake.vehiclePriority(true);
            s.advance(75_858);
            s.wake.vehiclePriority(false);
            s.advance(100);
            switch (event) {
                case "driver": s.wake.yieldDisplay("driver_choice"); break;
                case "33": s.wake.action(33, s.time); break;
                case "36": s.wake.action(36, s.time); break;
                case "mode1": s.wake.mode(1, s.time); break;
                case "mode2": s.wake.mode(2, s.time); break;
                case "mode4": s.wake.mode(4, s.time); break;
                case "menu": s.wake.vendor(null, false, true); break;
                case "disconnect": s.wake.vendor(null, false, false, false); break;
                case "off": s.wake.ignition(OFF); break;
                case "screen": s.wake.watch(-1); break;
                case "window": s.windowEpoch++; break;
                case "missing": s.readyWindow = false; break;
                case "manual": assertTrue(s.wake.admit(false, true)); break;
                case "busy": s.busy = true; break;
                case "health": s.wake.navigationHealth(2, s.time, s.time); break;
                case "unknown": s.wake.ignition(UNKNOWN); break;
            }
            s.advance(10_000);
            assertEquals(event, 0, s.count());
            assertEquals(event, 0, s.resumes);
        }
    }

    @Test public void repeatedPriorityCoalescesBeforeProbeAndRevokesInFlightCommands() {
        Stand s = confirmed408(52_569);
        s.hold = true;
        s.wake.vehiclePriority(true);
        s.advance(75_858);
        s.wake.vehiclePriority(false);
        s.advance(500);
        s.wake.vehiclePriority(true);
        s.advance(2_000);
        assertEquals(0, s.returns);
        s.wake.vehiclePriority(false);
        s.advance(1_000);
        assertEquals(1, s.returns);
        s.wake.vehiclePriority(true);
        assertFalse(s.guards.get(0).getAsBoolean());
        s.completions.get(0).accept(true);
        assertFalse(s.wake.presentation.matched());
        s.advance(10_000);
        assertEquals(1, s.count());
    }

    @Test public void unconfirmedReturnIsNotReusedAndCannotRestartColdBudget() {
        for (boolean timeout : new boolean[]{true, false}) {
            Stand s = confirmed408(52_569);
            s.hold = timeout;
            s.accept = false;
            s.wake.vehiclePriority(true);
            s.advance(75_858);
            s.wake.vehiclePriority(false);
            s.advance(30_000);
            assertEquals(1, s.count());
            assertFalse(s.guards.get(0).getAsBoolean());
            s.wake.vehiclePriority(true);
            s.wake.vehiclePriority(false);
            s.wake.vendor(null, true, false);
            s.wake.vendor(null, true, true);
            s.advance(30_000);
            assertEquals(1, s.count());
            assertFalse(s.wake.presentation.matched());
        }
    }

    private static Stand firstReturn410() {
        Stand s = confirmed408(820_960);
        s.hold = true;
        s.wake.vehiclePriority(true);
        s.advance(837_827 - s.time);
        s.wake.vehiclePriority(false);
        s.advance(839_114 - s.time);
        assertEquals(1, s.returns);
        return s;
    }

    private static long sentReturn410(Stand s, boolean accepted) {
        int i = s.returns - 1;
        long id = s.wake.presentation.begin(s.time, "vehicle_return", s.guards.get(i));
        assertTrue(id > 0);
        assertEquals(0, s.wake.presentation.currentFrameTicket());
        s.wake.presentation.sent(id, true);
        s.completions.get(i).accept(accepted);
        assertFalse(s.guards.get(i).getAsBoolean());
        return id;
    }

    private static void drawnWithout35(Stand s) {
        long id = sentReturn410(s, true);
        s.advance(100);
        s.wake.presentation.drawn(id, s.windowEpoch);
        s.advance(1_400);
        s.wake.presentation.deadline(id);
        s.wake.action(35, s.time + 1);
        assertFalse(s.wake.presentation.matched());
        assertEquals(-1, s.wake.presentation.confirmedWindow());
        assertEquals(s.windowEpoch, s.wake.presentation.unacknowledgedReturnWindow());
    }

    @Test public void three410ReleasesRecheckTheLiveWindowTwiceWithoutReusing35() {
        Stand s = firstReturn410();
        for (long[] edge : new long[][]{{845_961,875_299}, {883_360,917_390}, {925_000,934_000}}) {
            int before = s.returns;
            drawnWithout35(s);
            s.advance(edge[0] - s.time);
            s.wake.navigationHealth(3, s.time, s.time);
            s.wake.vehiclePriority(true);
            s.advance(edge[1] - s.time);
            s.wake.vehiclePriority(false);
            s.wake.vehiclePriority(false);
            s.advance(899);
            assertEquals(before, s.returns);
            s.advance(1);
            assertEquals(Math.min(3, before + 1), s.returns);
            assertFalse(s.wake.presentation.matched());
        }
        s.advance(300_000);
        assertEquals(3, s.count());
        assertEquals(0, s.resumes);
        assertTrue(s.coldGuards.isEmpty());
        assertEquals(2, s.journal.stream().filter(e -> e.contains("recheck_after_missing_35=true")).count());
    }

    @Test public void no410RecheckAfterMissingEvidenceOrVeto() {
        for (String event : new String[]{"rejected", "late_draw", "wrong_draw", "no_deadline", "driver",
                "33", "36", "mode", "menu", "disconnect", "restart", "unknown", "off", "manual",
                "window", "tab", "busy", "health", "replacement", "expiry", "expiry_during_hold", "expiry_during_settle"}) {
            Stand s = firstReturn410();
            long id = sentReturn410(s, !event.equals("rejected"));
            if (!event.equals("late_draw"))
                s.wake.presentation.drawn(id, event.equals("wrong_draw") ? 32 : s.windowEpoch);
            s.advance(1_500);
            if (!event.equals("no_deadline")) s.wake.presentation.deadline(id);
            switch (event) {
                case "late_draw":
                    s.wake.presentation.drawn(id, s.windowEpoch);
                    s.wake.presentation.deadline(id);
                    break;
                case "driver": s.wake.yieldDisplay("driver_choice"); break;
                case "33": s.wake.action(33, s.time); break;
                case "36": s.wake.action(36, s.time); break;
                case "mode": s.wake.mode(1, s.time); break;
                case "menu": tab409(s, false); tab409(s, true); break;
                case "disconnect": s.wake.vendor(null, false, false, false); break;
                case "restart": s.wake.dimMenuRestarted(); break;
                case "unknown": s.wake.ignition(UNKNOWN); s.wake.ignition(DRIVE); break;
                case "off": s.wake.ignition(OFF); break;
                case "manual": assertTrue(s.wake.admit(false, true)); break;
                case "window": s.windowEpoch++; break;
                case "tab": s.observedTabAt = -1; break;
                case "busy": s.busy = true; break;
                case "health": s.wake.navigationHealth(1, s.time, s.time); break;
                case "replacement":
                    long replacement = s.wake.presentation.begin(s.time, "vehicle_return");
                    s.wake.presentation.sent(replacement, true);
                    s.wake.presentation.drawn(replacement, s.windowEpoch);
                    s.advance(1_500);
                    s.wake.presentation.deadline(replacement);
                    break;
                case "expiry": s.advance(118_500); break;
                case "expiry_during_settle": s.advance(118_000); break;
            }
            s.wake.vehiclePriority(true);
            if (event.equals("expiry_during_hold")) s.advance(118_500);
            s.wake.vehiclePriority(false);
            s.advance(130_000);
            assertEquals(event, 1, s.count());
            assertFalse(event, s.wake.presentation.matched());
        }
    }

    @Test public void no410ResendsOnHealthOrTabsAndOnlyNew35PlusDrawRenewsTheWindow() {
        Stand s = firstReturn410();
        drawnWithout35(s);
        for (int i = 0; i < 3; i++) {
            s.advance(15_000);
            s.wake.navigationHealth(3, s.time, s.time);
            tab409(s, true);
            s.wake.vehiclePriority(false);
        }
        assertEquals(1, s.count());
        s.wake.vehiclePriority(true);
        s.wake.vehiclePriority(false);
        s.advance(500);
        s.wake.vehiclePriority(true);
        s.advance(1_000);
        assertEquals(1, s.count());
        s.wake.vehiclePriority(false);
        s.advance(900);
        assertEquals(2, s.returns);
        long id = sentReturn410(s, true);
        s.wake.presentation.drawn(id, s.windowEpoch);
        s.wake.action(35, 839_215);
        assertFalse(s.wake.presentation.matched());
        s.advance(50);
        s.wake.action(35, s.time);
        assertTrue(s.wake.presentation.matched());
        s.advance(180_000);
        s.wake.vehiclePriority(true);
        s.wake.vehiclePriority(false);
        s.advance(900);
        assertEquals(3, s.returns);
    }

    @Test public void tabReturnWithout35DoesNotStartAVehicleSeries() {
        Stand s = confirmed408(820_960);
        s.hold = true;
        tab409(s, false);
        s.advance(1_000);
        tab409(s, true);
        s.advance(1_500);
        assertEquals(1, s.returns);
        drawnWithout35(s);
        s.wake.vehiclePriority(true);
        s.advance(3_000);
        s.wake.vehiclePriority(false);
        s.advance(10_000);
        assertEquals(1, s.count());
    }

    @Test public void sentRecheckDoesNotMoveTheOriginalDeadline() {
        Stand s = firstReturn410();
        long began = s.time;
        drawnWithout35(s);
        s.wake.vehiclePriority(true);
        s.advance(89_000);
        s.wake.vehiclePriority(false);
        s.advance(900);
        assertEquals(2, s.returns);
        drawnWithout35(s);
        s.wake.vehiclePriority(true);
        s.advance(began + 120_000 - s.time);
        s.wake.vehiclePriority(false);
        s.advance(10_000);
        assertEquals(2, s.count());
    }

    @Test public void interrupted410RecheckCannotTurnIntoAThirdRequest() {
        for (String event : new String[]{"camera", "driver", "mode", "health", "expiry", "timeout", "owner"}) {
            Stand s = firstReturn410();
            drawnWithout35(s);
            s.wake.vehiclePriority(true);
            if (event.equals("expiry")) s.advance(117_500);
            s.wake.vehiclePriority(false);
            s.advance(900);
            assertEquals(event, 2, s.returns);
            BooleanSupplier current = s.guards.get(1);
            assertTrue(current.getAsBoolean());
            switch (event) {
                case "camera": s.wake.vehiclePriority(true); break;
                case "driver": s.wake.yieldDisplay("driver_choice"); break;
                case "mode": s.wake.mode(4, s.time); break;
                case "health": s.wake.navigationHealth(2, s.time, s.time); break;
                case "expiry": s.advance(100); break;
                case "timeout": s.advance(6_000); break;
                case "owner": s.completions.get(1).accept(false); break;
            }
            assertFalse(event, current.getAsBoolean());
            s.completions.get(1).accept(true);
            s.wake.vehiclePriority(false);
            s.wake.vehiclePriority(true);
            s.wake.vehiclePriority(false);
            s.advance(10_000);
            assertEquals(event, 2, s.count());
        }
    }

    @Test public void kx11ColdBoot399DefersFirstCommandButKeepsListening() {
        Stand s = new Stand();
        s.readyWindow = false;
        s.advance(14_525);
        // A first request before LOCKED_BOOT is also cold.
        assertFalse(s.wake.admitLaunch(true, false, HOST, false, s.time));
        s.advance(538);
        s.wake.ignition(DRIVE);
        s.wake.vendor(null, true, true);
        s.idleNavigation = true;
        s.advance(5_446);
        assertEquals(20_509, s.time);
        assertEquals(0, s.count());
        assertEquals(0, s.resumes);
        assertFalse(s.wake.permitsRepair());
        assertTrue(s.wake.admitLaunch(true, false, BOOT, true, s.time));
        s.busy = true;
        s.advance(1_500);
        assertEquals(0, s.count());
        s.busy = false;
        s.readyWindow = true;
        long ticket = s.wake.presentation.begin(s.time, "launch", () -> true);
        s.wake.presentation.sent(ticket, true);
        s.wake.action(35, s.time);
        s.wake.presentation.drawn(ticket);
        s.advance(9_283);
        assertEquals(31_292, s.time);
        assertFalse(s.wake.admitLaunch(true, true, BOOT, true, s.time));
        assertFalse(s.wake.admitLaunch(true, true, HOST, true, s.time));
        assertEquals(0, s.count());
    }

    @Test public void lateDriveAndPriorityReleaseResumeExactlyOnceInEitherOrder() {
        for (boolean reverseFirst : new boolean[]{true, false}) {
            Stand s = new Stand();
            assertFalse(s.wake.admitLaunch(true, false, BOOT, true, 20_509));
            s.wake.vehiclePriority(true);
            s.wake.vendor(true, false, true);
            s.wake.ignition(ACC);
            if (reverseFirst) s.wake.vehiclePriority(false);
            else s.wake.vendor(true, true, true);
            s.wake.ignition(DRIVE);
            s.advance(15_000);
            assertEquals(0, s.resumes);
            assertEquals(0, s.count());
            s.wake.vehiclePriority(false);
            s.wake.vendor(true, true, true);
            s.wake.ignition(DRIVE);
            assertEquals(1, s.resumes);
            assertTrue(s.wake.admitLaunch(true, false, RESUME, true, 35_509));
            assertFalse(s.wake.admitLaunch(true, false, BOOT, true, 35_600));
        }
    }

    @Test public void missingBootUsesFreshSdkReadWithoutAnotherHostOrBlindTimer() {
        Stand s = new Stand();
        assertFalse(s.wake.admitLaunch(true, false, HOST, true, 14_525));
        s.wake.ignition(DRIVE);
        s.advance(30_000);
        assertEquals(0, s.count());
        assertEquals(0, s.resumes);
        s.wake.navigationHealth(1, 29_999, 30_000);
        s.wake.navigationHealth(1, 30_000, 31_501);
        s.wake.navigationHealth(1, 45_001, 45_000);
        for (int mode : new int[]{-1, 2, 4}) s.wake.navigationHealth(mode, 45_000, 45_010);
        assertEquals(0, s.resumes);
        s.wake.navigationHealth(1, 45_000, 45_050);
        s.wake.navigationHealth(3, 45_000, 45_100);
        assertEquals(1, s.resumes);
        assertTrue(s.wake.admitLaunch(true, false, RESUME, true, 45_105));
        assertFalse(s.wake.admitLaunch(true, false, BOOT, true, 45_106));
        s.wake.navigationHealth(1, 60_000, 60_010);
        assertEquals(1, s.resumes);
    }

    @Test public void genuineLateHostCanRescueMissedBootAndDoesNotNeedAdbOrMenu() {
        Stand s = new Stand();
        s.wake.vendor(null, false, false, false);
        assertFalse(s.wake.admitLaunch(true, false, HOST, true, 14_525));
        s.wake.ignition(DRIVE);
        assertFalse(s.wake.admitLaunch(true, false, HOST, true, 44_999));
        assertTrue(s.wake.admitLaunch(true, false, HOST, true, 45_000));
    }

    @Test public void noColdEntryWhenWithdrawalPrecedesBootOrFallback() {
        for (String stop : new String[]{"33", "36", "driver", "mode1", "mode2", "mode4", "off", "menu", "camera"}) {
            Stand s = new Stand();
            assertFalse(s.wake.admitLaunch(true, false, HOST, true, 14_525));
            s.wake.ignition(DRIVE);
            s.advance(5_000);
            switch (stop) {
                case "33": s.wake.action(33, s.time - 1_450); break;
                case "36": s.wake.action(36, s.time); break;
                case "driver": s.wake.yieldDisplay("driver_choice"); break;
                case "mode1": s.wake.mode(1, s.time); break;
                case "mode2": s.wake.mode(2, s.time); break;
                case "mode4": s.wake.mode(4, s.time); break;
                case "off": s.wake.ignition(OFF); break;
                case "menu": s.wake.vendor(true, false, true); break;
                case "camera": s.wake.vehiclePriority(true); break;
            }
            s.wake.navigationHealth(1, 45_000, 45_050);
            assertFalse(stop, s.wake.admitLaunch(true, false, HOST, true, 45_100));
            assertFalse(stop, s.wake.admitLaunch(true, false, BOOT, true, 45_200));
            s.advance(150_000);
            assertEquals(stop, 0, s.resumes);
            assertEquals(stop, 0, s.count());
        }
    }

    @Test public void returnAfterEarlyExitStillRequiresTwoNewSignalsAndBootOrFreshHealth() {
        for (boolean receivedBoot : new boolean[]{true, false}) {
            Stand s = new Stand();
            assertFalse(s.wake.admitLaunch(true, false, HOST, true, 14_525));
            s.wake.ignition(DRIVE);
            s.advance(100);
            s.wake.action(33, s.time);
            if (receivedBoot) assertFalse(s.wake.admitLaunch(true, false, BOOT, true, 20_509));
            s.advance(1);
            s.wake.navigationReturned(s.time, s.time - 1);
            assertEquals(0, s.resumes);
            s.wake.navigationReturned(s.time, s.time);
            assertEquals(receivedBoot ? 1 : 0, s.resumes);
            s.wake.navigationHealth(1, 45_000, 45_050);
            assertEquals(1, s.resumes);
            assertTrue(s.wake.admitLaunch(true, false, RESUME, true, 45_100));
        }
    }

    private static Stand coldExit(long host, long drive, long tab5, long receipt, long processed, long boot) {
        Stand s = new Stand();
        s.readyWindow = false;
        s.wake.vendor(null, false, false, false);
        s.advance(host);
        assertFalse(s.wake.admitLaunch(true, false, HOST, false, s.time));
        s.advance(drive - s.time);
        s.wake.ignition(DRIVE);
        s.advance(tab5 - s.time);
        s.observedTabAt = s.time;
        s.wake.vendor(null, true, true); // Tab 5, center unobserved. No confirmed idle pair.
        s.advance(processed - s.time);
        s.wake.action(33, receipt);
        s.advance(boot - s.time);
        assertFalse(s.wake.admitLaunch(true, false, BOOT, true, s.time));
        return s;
    }

    @Test public void kx11Both401ColdStartsAskOnceBeforeWindowAndWaitForBothNewSignals() {
        // 19 Dec, 14:31 and 16:20. Host, DRIVE, tab 5, exit receipt and dispatch, BOOT, DIM process.
        for (long[] t : new long[][] {
                {14_753, 15_069, 15_435, 17_578, 17_709, 21_794, 23_289},
                {13_654, 14_191, 14_635, 16_771, 16_874, 22_510, 24_361}}) {
            Stand s = coldExit(t[0], t[1], t[2], t[3], t[4], t[5]);
            s.advance(t[6] - s.time);
            s.wake.dimMenuRestarted();
            assertFalse(s.wake.evidenceTargetAllowed(3, false));
            s.advance(t[5] + 5_999 - s.time);
            assertTrue(s.refreshes.isEmpty());
            s.advance(1);
            assertEquals(1, s.refreshes.size());
            assertTrue(s.refreshes.get(0).getAsBoolean());
            s.wake.action(35, s.time);
            s.wake.navigationReturned(t[6] - 1, s.time);
            s.wake.navigationReturned(s.time, t[6]);
            s.wake.navigationReturned(s.time, -1);
            assertFalse(s.wake.admitLaunch(true, false, HOST, true, s.time));
            assertFalse(s.wake.permitsRepair());
            assertEquals(0, s.resumes);
            assertEquals(0, s.count());

            s.wake.navigationReturned(s.time, s.time);
            s.wake.navigationReturned(s.time, s.time);
            assertEquals(1, s.resumes);
            assertFalse(s.refreshes.get(0).getAsBoolean());
            assertTrue(s.wake.admitLaunch(true, false, RESUME, true, s.time));
            assertFalse(s.wake.admitLaunch(true, false, BOOT, true, s.time));
        }
    }

    @Test public void silentColdMenuNeverGrantsOrPollsAfterBootOrBudgetExpiry() {
        Stand s = coldExit(14_753, 15_069, 15_435, 17_578, 17_709, 21_794);
        for (int i = 0; i < 20; i++) {
            s.advance(15_000);
            s.wake.navigationHealth(1, s.time, s.time);
            assertFalse(s.wake.admitLaunch(true, false, HOST, true, s.time));
        }
        s.wake.dimMenuRestarted();
        assertEquals(1, s.refreshes.size());
        assertFalse(s.wake.permitsRepair());
        assertEquals(0, s.resumes);
        assertEquals(0, s.count());
    }

    @Test public void exitBeforeDriveWithMissedBootNeedsFreshIdleHealthToAsk() {
        Stand s = new Stand();
        s.readyWindow = false;
        s.advance(12_000);
        assertFalse(s.wake.admitLaunch(true, false, HOST, false, s.time));
        s.wake.action(33, s.time);
        s.advance(10_000);
        s.wake.ignition(DRIVE);
        s.advance(10_000);
        s.wake.navigationHealth(1, 29_999, s.time);
        s.wake.navigationHealth(1, s.time - 1_501, s.time);
        s.wake.navigationHealth(3, s.time, s.time);
        s.advance(7_000);
        assertTrue(s.refreshes.isEmpty());
        s.wake.navigationHealth(1, s.time, s.time);
        s.advance(6_000);
        assertEquals(1, s.refreshes.size());
        assertEquals(0, s.resumes);
        s.wake.navigationReturned(s.time, s.time);
        assertEquals(1, s.resumes);
    }

    @Test public void bootBeforeDriveAndAnotherExitRetireTheOldColdRequest() {
        Stand s = new Stand();
        s.readyWindow = false;
        s.advance(14_000);
        assertFalse(s.wake.admitLaunch(true, false, HOST, false, s.time));
        s.wake.action(33, s.time);
        assertFalse(s.wake.admitLaunch(true, false, BOOT, true, s.time));
        s.advance(7_000);
        assertTrue(s.refreshes.isEmpty());
        s.wake.ignition(DRIVE);
        s.advance(6_000);
        assertEquals(1, s.refreshes.size());
        long lastExit = s.time;
        s.wake.action(33, lastExit);
        assertFalse(s.refreshes.get(0).getAsBoolean());
        s.advance(7_000);
        s.wake.navigationReturned(lastExit, s.time);
        s.wake.navigationReturned(s.time, lastExit);
        assertEquals(1, s.refreshes.size());
        assertEquals(0, s.resumes);
        s.wake.navigationReturned(s.time, s.time);
        assertEquals(1, s.resumes);
    }

    @Test public void coldRequestRechecksPriorityBeforeAndAfterQueueing() {
        for (boolean queued : new boolean[]{false, true}) {
            for (String stop : new String[]{"camera", "driver", "menu", "off", "dimOff", "display",
                    "disconnect", "ar", "mode2", "mode4", "manual"}) {
                Stand s = coldExit(13_654, 14_191, 14_635, 16_771, 16_874, 22_510);
                s.advance(queued ? 6_000 : 5_999);
                switch (stop) {
                    case "camera": s.wake.vehiclePriority(true); break;
                    case "driver": s.wake.yieldDisplay("driver_choice"); break;
                    case "menu": s.wake.vendor(true, false, true); break;
                    case "off": s.wake.ignition(OFF); break;
                    case "dimOff": s.wake.vendor(false, false, true); break;
                    case "display": s.wake.watch(3); break;
                    case "disconnect": s.wake.vendor(null, false, false, false); break;
                    case "ar": s.wake.action(36, s.time); break;
                    case "mode2": s.wake.mode(2, s.time); break;
                    case "mode4": s.wake.mode(4, s.time); break;
                    case "manual": assertTrue(s.wake.admitLaunch(false, false, "manual", true, s.time)); break;
                }
                s.advance(1_000);
                assertEquals(stop, queued ? 1 : 0, s.refreshes.size());
                if (queued) assertFalse(stop, s.refreshes.get(0).getAsBoolean());
                assertEquals(stop, 0, s.resumes);
                assertEquals(stop, 0, s.count());
            }
        }
    }

    @Test public void manualQuickBootPackageReplacementAndLateHostRemainImmediate() {
        for (String reason : new String[]{"manual", "boot:android.intent.action.QUICKBOOT_POWERON",
                "boot:android.intent.action.MY_PACKAGE_REPLACED"}) {
            Stand s = new Stand();
            assertFalse(s.wake.admitLaunch(true, false, HOST, true, 14_525));
            assertTrue(reason, s.wake.admitLaunch(!reason.equals("manual"), false, reason, true, 15_000));
        }
        Stand late = new Stand();
        assertTrue(late.wake.admitLaunch(true, false, HOST, false, 268_000));
        Stand warm = new Stand();
        assertTrue(warm.wake.admitLaunch(true, true, HOST, false, 14_525));
    }

    @Test public void vehiclePriorityRevokesProbesWithoutClearingDriverChoice() {
        Stand s = new Stand();
        s.hold = true;
        s.wake.ignition(DRIVE);
        s.advance(900);
        assertTrue(s.guards.get(0).getAsBoolean());
        s.wake.vehiclePriority(true);
        assertFalse(s.guards.get(0).getAsBoolean());
        assertFalse(s.wake.admit(true, false));
        assertFalse(s.wake.admit(false, false));
        s.wake.yieldDisplay("driver_choice");
        s.wake.vehiclePriority(false);
        s.advance(60_000);
        assertEquals(0, s.resumes);
        assertFalse(s.wake.admit(true, false));
        assertEquals(1, s.count());
    }

    @Test public void bootWithdrawalAndLateDimRestartRequestEvidenceWithoutGrantOrLaunch() {
        Stand s = new Stand();
        s.wake.ignition(DRIVE);
        s.advance(100);
        long presentation = s.wake.presentation.begin(s.time, "boot", () -> true);
        s.wake.presentation.sent(presentation, true);
        s.advance(50);
        s.wake.action(35, s.time);
        s.wake.presentation.drawn(presentation);
        assertTrue(s.wake.presentation.matched());
        s.advance(374);
        s.wake.action(33, s.time - 225);
        s.wake.vendor(null, false, false, false);
        s.advance(500);
        s.wake.vendor(null, true, false); // healthy binding, no priority pair
        s.advance(5499);
        assertTrue(s.refreshes.isEmpty());
        s.advance(1);
        assertEquals(1, s.refreshes.size());
        s.advance(800_000);
        assertFalse(s.wake.permitsRepair());
        assertFalse(s.wake.admit(true, true));
        long oldTab = s.time;
        s.wake.dimMenuRestarted();
        s.advance(10_000);
        s.wake.dimMenuRestarted();
        s.advance(1);
        assertEquals(2, s.refreshes.size());
        s.wake.navigationReturned(s.time, -1);
        assertFalse("one callback is insufficient", s.wake.permitsRepair());
        s.wake.navigationReturned(oldTab, s.time);
        assertFalse("mixed process evidence cannot permit a return", s.wake.permitsRepair());
        s.wake.navigationReturned(s.time, s.time);
        assertTrue(s.wake.permitsRepair());
        for (BooleanSupplier current : s.refreshes) assertFalse(current.getAsBoolean());
        s.advance(10_000);
        assertEquals("expired DRIVE budget stays closed", 0, s.count());
    }

    @Test public void refreshIsLimitedToLiveBootExitWithNoOtherOwner() {
        for (String stop : new String[]{"choice", "off", "conflict", "window", "display",
                "mode", "exit36", "manual", "expired", "busy", "vehicle"}) {
            Stand s = new Stand();
            s.wake.ignition(DRIVE);
            s.advance(stop.equals("expired") ? 130_000 : 1);
            s.wake.action(33, s.time);
            s.advance(1);
            switch (stop) {
                case "choice": s.wake.yieldDisplay("driver_choice"); break;
                case "off": s.wake.ignition(OFF); break;
                case "conflict": s.wake.vendor(true, false, true); break;
                case "window": s.readyWindow = false; break;
                case "display": s.wake.watch(3); break;
                case "mode": s.wake.mode(2, s.time); break;
                case "exit36": s.wake.action(36, s.time); break;
                case "manual": s.wake.admit(false, true); break;
                case "busy": s.busy = true; break;
                case "vehicle": s.wake.vehiclePriority(true); break;
            }
            s.advance(6_000);
            s.wake.dimMenuRestarted();
            assertTrue(stop, s.refreshes.isEmpty());
        }
    }

    @Test public void reconnectDuringDriveCanResumeASkippedRequestAndCoalescesRepeatedExits() {
        Stand s = new Stand();
        s.wake.ignition(DRIVE);
        s.advance(50);
        s.wake.action(33, s.time);
        s.wake.vendor(null, false, false, false);
        s.advance(7_000);
        assertTrue(s.refreshes.isEmpty());
        s.wake.vendor(null, true, false, true);
        for (int i = 0; i < 10; i++) {
            s.advance(10);
            s.wake.mode(1, s.time);
        }
        s.advance(10_000);
        assertEquals(1, s.refreshes.size());
        assertTrue(s.refreshes.get(0).getAsBoolean());
        s.wake.yieldDisplay("driver_choice");
        assertFalse(s.refreshes.get(0).getAsBoolean());
        assertFalse(s.wake.permitsRepair());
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

    @Test public void dimOnAloneIsNotDriveAndDimOffCancels() {
        Stand s = new Stand();
        s.wake.vendor(true, true, true);
        s.advance(300);
        s.wake.vendor(false, false, true);
        s.advance(16000);
        assertEquals(0, s.count());
        s.wake.vendor(true, true, true);
        s.advance(16000);
        assertEquals(0,s.count());
        s.wake.ignition(DRIVE);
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
            assertEquals(0, s.count());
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

    @Test public void dimReturnAndDriveCanArriveInEitherOrderOnceAfterOff() {
        for (boolean sensorFirst : new boolean[]{true, false}) {
            Stand s = new Stand();
            s.wake.ignition(OFF);
            s.wake.vendor(false, false, false);
            assertFalse(s.wake.admit(true, false));
            if (sensorFirst) s.wake.ignition(DRIVE);
            s.advance(5000);
            assertEquals(0, s.count());
            s.wake.vendor(true, true, false);
            if (!sensorFirst) s.wake.ignition(DRIVE);
            s.advance(3000);
            assertEquals(1, s.resumes);
            assertEquals(1, s.count());
        }
    }

    @Test public void acceptedRequestAndTabDoNotMeanPermission() {
        Stand s = new Stand();
        s.wake.vendor(null, true, true);
        s.wake.ignition(DRIVE);
        s.advance(990);
        long ticket = s.wake.presentation.begin(s.time, "wake");
        s.wake.presentation.sent(ticket, true);
        s.wake.presentation.drawn(ticket);
        assertFalse(s.wake.presentation.matched());
        s.wake.action(35, s.time + 425);
        assertTrue(s.wake.presentation.matched());
        s.advance(33000);
        assertFalse(s.wake.admit(true, true));
        assertEquals(1, s.count());
    }

    @Test public void automaticHostCannotOvertakeOwnerProbeOrRepeatAfterLocalSend() {
        Stand s = new Stand();
        s.hold = true;
        s.wake.ignition(DRIVE);
        s.advance(990);
        assertEquals(1, s.count());
        s.advance(610);
        assertFalse(s.wake.admit(true, true)); // host at DRIVE + 1600 ms
        s.advance(1638);
        s.completions.get(0).accept(true);
        for (long ms : new long[]{8347, 21329}) {
            s.advance(ms);
            assertFalse(s.wake.admit(true, true));
        }
        assertEquals(1, s.count());
        assertFalse(s.wake.presentation.matched());
    }

    @Test public void normalLaunchWithReplyAndDrawDoesNotSpendWakeBudget() {
        Stand s = new Stand();
        s.busy = true;
        s.wake.ignition(DRIVE);
        s.advance(1100);
        long id = s.wake.presentation.begin(s.time, "launch");
        s.advance(280);
        s.wake.action(35, s.time);
        s.wake.presentation.sent(id, true);
        s.wake.presentation.drawn(id);
        s.busy = false;
        s.advance(20_000);
        assertEquals(0, s.count());
        assertTrue(s.wake.presentation.matched());
    }

    @Test public void firstDriveDuringPackageLaunchKeepsOnlyItsFreshReplyAndDraw() {
        // 16 Dec 08:07:16. Begin 268553, DRIVE 268714, Binder 269023, window 269927.
        Stand s = new Stand();
        s.advance(268553);
        s.busy = true;
        InstrumentPresentation state = s.wake.presentation;
        long command = state.begin(s.time, "launch", () -> s.busy);
        long previousFrame = state.currentFrameTicket();
        s.advance(161);
        s.wake.ignition(DRIVE);
        state.sent(command, true);
        s.advance(309);
        s.wake.action(35, s.time);
        state.drawn(previousFrame); // Posted before DRIVE, processed afterwards.
        assertFalse(state.matched());
        s.advance(904);
        state.drawn(state.currentFrameTicket());
        assertTrue(state.matched());
        s.busy = false;
        s.advance(10_000);
        assertEquals(0, s.count());
        assertTrue(s.journal.stream().anyMatch(x -> x.contains("drive_join=active_launch")));
    }

    @Test public void initialDriveBeforeQueuedLaunchRegistrationNeedsSameLiveRequest() {
        // Package replacement can deliver the sensor reading to MAIN before begin().
        for (boolean live : new boolean[]{true, false}) {
            Stand s = new Stand();
            s.advance(276614);
            s.wake.ignition(DRIVE);
            s.advance(20);
            InstrumentPresentation state = s.wake.presentation;
            long command = state.begin(276520, "launch", () -> live);
            assertEquals(live, command != 0);
            state.sent(command, true);
            s.advance(364);
            s.wake.action(35, s.time);
            s.advance(739);
            state.drawn(state.currentFrameTicket());
            assertEquals(live, state.matched());
            assertEquals(live, s.journal.stream().anyMatch(x -> x.contains("drive_join=queued_launch")));
            s.advance(10_000);
            assertEquals(live ? 0 : 1, s.count());
        }
    }

    @Test public void firstDriveWillNotReuseCompletedStaleOrNonLaunchCommands() {
        for (String reason : new String[]{"withdrawn", "old", "permission", "draw", "wake", "acc", "failed"}) {
            Stand s = new Stand();
            s.advance(20);
            if (reason.equals("acc")) s.wake.ignition(ACC);
            s.advance(10);
            InstrumentPresentation state = s.wake.presentation;
            s.busy = true;
            long token = state.begin(s.time, reason.equals("wake") ? "wake" : "launch", () -> s.busy);
            if (reason.equals("withdrawn")) s.busy = false;
            if (reason.equals("old")) s.advance(1_500);
            if (reason.equals("permission")) s.wake.action(35, s.time + 1);
            if (reason.equals("draw")) state.drawn(state.currentFrameTicket());
            if (reason.equals("failed")) state.sent(token, false);
            s.advance(10);
            s.wake.ignition(DRIVE);
            state.sent(token, true);
            s.wake.action(35, s.time + 100);
            state.drawn(state.currentFrameTicket());
            assertFalse(state.matched());
            assertEquals(0, state.currentFrameTicket());
            s.busy = false;
            s.advance(2_000);
            assertEquals(1, s.count());
        }
    }

    @Test public void joinedLaunchKeepsOriginalDeadlineAndIsRevokedOnLossOfPriority() {
        for (int signal : new int[]{0, 1, 2, 33, 36, 4, 5, 6}) {
            Stand s = new Stand();
            InstrumentPresentation state = s.wake.presentation;
            s.advance(100);
            long command = state.begin(s.time, "launch", () -> true);
            state.sent(command, true);
            s.advance(800);
            s.wake.ignition(DRIVE);
            long draw = state.currentFrameTicket();
            assertTrue(draw != 0);
            s.wake.action(35, 899); // Earlier Binder event waiting on MAIN.
            s.wake.action(35, 900);
            state.drawn(draw);
            assertFalse(state.matched());
            s.advance(100);
            switch (signal) {
                case 0: s.wake.ignition(OFF); break;
                case 1: s.wake.watch(2, true); break;
                case 2: s.wake.watch(3); break;
                case 4: s.wake.yieldDisplay("driver_choice"); break;
                case 5: s.wake.vendor(false, false, false); break;
                case 6:
                    s.advance(601);
                    s.wake.action(35, s.time);
                    assertFalse(state.matched());
                    state.deadline(command);
                    assertFalse(state.observing());
                    break;
                default: s.wake.action(signal, s.time);
            }
            s.wake.action(35, s.time + 100);
            state.drawn(draw);
            assertFalse(state.matched());
        }
    }

    @Test public void driverSelectionExitArAndDenialRevokeInFlightEvenAcrossLateReplies() {
        for (int signal : new int[]{33, 36, 1, 0}) {
            Stand s = new Stand();
            s.hold = true;
            s.wake.ignition(DRIVE);
            s.advance(1000);
            long id = s.wake.presentation.begin(s.time, "wake");
            if (signal == 1) s.wake.mode(1, s.time);
            else if (signal == 0) s.wake.yieldDisplay("driver_choice");
            else s.wake.action(signal, s.time);
            assertFalse(s.guards.get(0).getAsBoolean());
            s.completions.get(0).accept(true);
            s.wake.action(35, s.time + 100);
            s.wake.presentation.drawn(id);
            s.wake.vendor(null, true, true);
            s.advance(50000);
            assertFalse(s.wake.admit(true, true));
            assertFalse(s.wake.permitsRepair());
            assertFalse(s.wake.presentation.matched());
            assertEquals(1, s.count());
            assertTrue(s.wake.admit(false, true));
        }
    }

    @Test public void oldPermissionDoesNotSkipWakeAndOffInvalidatesIt() {
        Stand s = new Stand();
        long token = s.wake.presentation.begin(0, "launch");
        s.wake.action(35, 300);
        s.wake.presentation.sent(token, true);
        s.wake.presentation.drawn(token);
        assertTrue(s.wake.presentation.matched());
        s.advance(5000);
        s.wake.ignition(DRIVE);
        assertFalse(s.wake.presentation.matched());
        s.advance(1000);
        assertEquals(1, s.count());
        s.wake.ignition(OFF);
        s.wake.action(35, 300);
        assertFalse(s.wake.admit(true, true));
        assertFalse(s.wake.presentation.matched());
    }

    @Test public void withdrawalNeedsBothNewIdleSignalsAndWheelChoiceAlwaysWins() {
        for (boolean manual : new boolean[]{false,true}) {
            Stand s = new Stand();
            s.wake.ignition(DRIVE);
            s.advance(500);
            if (manual) s.wake.yieldDisplay("driver_choice");
            else s.wake.action(33, 500);
            s.advance(1000);
            s.wake.navigationReturned(400, 600);
            s.wake.navigationReturned(700, 400);
            s.advance(1000);
            assertEquals(0, s.count());
            s.wake.navigationReturned(700, 750);
            s.advance(1000);
            assertEquals(manual ? 0 : 1, s.count());
        }
    }

    @Test public void queuedOemReturnAfterExitUsesReceiptTimeWithoutReusingTheOldFrame() {
        for (boolean mode : new boolean[] {false, true}) {
            Stand s = new Stand();
            s.wake.ignition(DRIVE);
            s.advance(100);
            long ticket = s.wake.presentation.begin(100, "launch");
            s.wake.presentation.sent(ticket, true);
            s.advance(150);
            s.wake.action(35, 200);
            s.wake.presentation.drawn(ticket);
            assertTrue(s.wake.presentation.matched());
            s.advance(550);
            // Exit receipt at 500, processed at 800. Both OEM events were queued behind it.
            if (mode) s.wake.mode(1, 500); else s.wake.action(33, 500);
            s.wake.presentation.drawn(ticket);
            s.wake.action(35, 700);
            assertFalse(s.wake.presentation.matched());
            s.wake.navigationReturned(500, 710);
            s.wake.navigationReturned(650, 500);
            s.wake.navigationReturned(650, 900);
            assertFalse(s.wake.admit(true, true));
            s.wake.navigationReturned(650, 710);
            s.advance(899);
            assertEquals(0, s.count());
            s.advance(1);
            assertEquals(1, s.count());
            s.advance(5000);
            assertEquals(1, s.count());
        }
    }

    @Test public void morningExitAfterDrawAndSevenHostRequestsDoNotAuthorizeReclaim() {
        Stand s = new Stand();
        s.advance(12372);
        long command = s.wake.presentation.begin(s.time, "launch", () -> true);
        s.advance(227);
        s.wake.ignition(DRIVE);
        s.advance(296);
        s.wake.presentation.sent(command, true);
        s.advance(39);
        // 17 Dec, KX11: tab 5 (menu closed), no control-center observation.
        s.wake.vendor(null, true, true);
        s.advance(46);
        s.wake.action(35, 12828);
        s.advance(1603);
        s.wake.presentation.drawn(s.wake.presentation.currentFrameTicket());
        assertTrue(s.wake.presentation.matched());
        s.advance(1850);
        s.wake.action(33, 15581);
        assertFalse(s.wake.presentation.matched());
        for (long at : new long[]{19076, 25033, 31018, 64493, 87713, 185027, 290612}) {
            s.advance(at - s.time);
            s.wake.vendor(null, true, true);
            assertFalse(s.wake.admit(true, true));
            assertFalse(s.wake.permitsRepair());
        }
        assertEquals(0, s.count());
        assertEquals(0, s.resumes);
        assertTrue(s.journal.stream().anyMatch(e -> e.contains("callback_wait_ms=852 prior_match=true")));
    }

    @Test public void idlePairDeliveredBeforeDelayedExitUsesBothBinderReceiptsOnce() {
        for (int signal : new int[]{33, 36, 1}) {
            Stand s = new Stand();
            s.wake.ignition(DRIVE);
            s.advance(800);
            s.idleNavigation = true;
            s.tabAt = 650;
            s.centerAt = 710;
            s.wake.navigationReturned(s.tabAt, s.centerAt);
            if (signal == 1) s.wake.mode(1, 500); else s.wake.action(signal, 500);
            assertFalse(s.wake.admit(true, true));
            s.advance(899);
            assertEquals(0, s.count());
            s.advance(1);
            assertEquals(1, s.count());
            s.wake.navigationReturned(s.tabAt, s.centerAt);
            s.advance(5000);
            assertEquals(1, s.count());
            assertFalse(s.wake.presentation.matched());
        }
    }

    @Test public void secondQueuedWithdrawalRequiresSignalsAfterTheLastExit() {
        for (int later : new int[]{33, 36, 1, 2, 4}) {
            Stand s = new Stand();
            s.wake.ignition(DRIVE);
            s.advance(800);
            s.wake.action(33, 500);
            s.idleNavigation = true;
            s.tabAt = 650;
            s.centerAt = 710;
            s.wake.navigationReturned(s.tabAt, s.centerAt);
            if (later >= 33) s.wake.action(later, 680); else s.wake.mode(later, 680);
            s.wake.action(33, 510); // out-of-order older withdrawal cannot move the fence back
            s.wake.action(35, 740);
            s.advance(2000);
            assertFalse(s.wake.permitsRepair());
            assertFalse(s.wake.admit(true, true));
            assertEquals(0, s.count());
            s.wake.navigationReturned(680, 710);
            assertFalse(s.wake.permitsRepair());
            s.wake.navigationReturned(690, 710);
            s.advance(1000);
            assertEquals(1, s.count());
        }
    }

    @Test public void replayCannotInterruptCurrentProbeOrCrossDriveBoundary() {
        Stand s = new Stand();
        s.wake.ignition(DRIVE);
        s.advance(500);
        s.wake.action(33, 500);
        s.advance(200);
        s.hold = true;
        s.wake.navigationReturned(610, 640);
        s.advance(900);
        assertEquals(1, s.count());
        s.wake.action(33, 500);
        assertTrue(s.guards.get(0).getAsBoolean());
        s.wake.ignition(OFF);
        assertFalse(s.guards.get(0).getAsBoolean());
        s.advance(100);
        s.wake.ignition(DRIVE);
        s.wake.mode(1, 680);
        s.advance(1000);
        assertEquals(2, s.count());
    }

    @Test public void delayedReturnNeverOverridesDriverOrLaterPriorityBoundary() {
        for (int kind = 0; kind < 4; kind++) {
            Stand s = new Stand();
            s.wake.ignition(DRIVE);
            s.advance(800);
            s.wake.action(33, 500);
            if (kind == 0) s.wake.yieldDisplay("driver_choice");
            if (kind == 1) {
                s.wake.vendor(null, false, true);
                s.wake.vendor(null, true, true);
            }
            if (kind == 2) s.wake.ignition(OFF);
            if (kind == 3) s.wake.mode(1, 800);
            s.wake.navigationReturned(650, 710);
            s.advance(2000);
            if (kind == 0) s.wake.navigationReturned(1600, 1700);
            s.advance(60000);
            assertFalse(s.wake.admit(true, true));
            assertEquals(0, s.count());
        }
    }

    @Test public void both402BootsNeedIndependentVacancyBeforeFirstWindow() {
        // 20 Dec. Host, DRIVE, closed menu, 33 receipt, 33 dispatch, boot, first retained DIM read.
        for (long[] t : new long[][] {
                {14_575, 14_791, 15_052, 17_408, 17_428, 21_970, 30_029},
                {14_289, 14_602, 14_763, 17_379, 17_417, 23_491, 44_771}}) {
            for (InstrumentWakeRecovery.FirstWindow outcome : InstrumentWakeRecovery.FirstWindow.values()) {
                Stand s = coldExit(t[0], t[1], t[2], t[3], t[4], t[5]);
                s.advance(t[6] - s.time);
                assertEquals(1, s.refreshes.size());
                assertTrue(s.coldResults.isEmpty());
                s.wake.navigationHealth(1, s.time, s.time);
                assertEquals(1, s.coldResults.size());
                assertFalse(s.wake.permitsRepair());
                assertFalse(s.wake.admitLaunch(true, false, HOST, true, s.time));
                s.coldResults.get(0).accept(outcome);
                assertEquals(outcome == InstrumentWakeRecovery.FirstWindow.READY, s.wake.permitsRepair());
                assertFalse(s.coldGuards.get(0).getAsBoolean());
                for (int i = 1; i < 46; i++) {
                    s.advance(15_000);
                    int before = s.coldResults.size();
                    s.wake.navigationHealth(1, s.time, s.time);
                    if (before < s.coldResults.size()) s.coldResults.get(before).accept(outcome);
                }
                boolean readOnly = outcome == InstrumentWakeRecovery.FirstWindow.UNAVAILABLE
                        || outcome == InstrumentWakeRecovery.FirstWindow.OCCUPIED;
                assertEquals(readOnly ? 3 : 1,
                        s.coldResults.size());
                assertEquals(0, s.resumes);
                assertEquals(0, s.count());
            }
        }
    }

    private static Stand occupied403() {
        Stand s = coldExit(14_884, 15_035, 15_408, 17_800, 17_808, 20_535);
        s.advance(30_228 - s.time);
        s.wake.navigationHealth(1, 30_136, s.time);
        assertEquals(1, s.coldResults.size());
        s.advance(31_664 - s.time);
        s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.OCCUPIED);
        assertFalse(s.coldGuards.get(0).getAsBoolean());
        assertFalse(s.wake.permitsRepair());
        return s;
    }

    @Test public void occupied403WaitsForIndependentNewSampleThenOnlyOneAttempt() {
        for (boolean delayed : new boolean[]{false, true}) {
            Stand s = occupied403();
            long at = s.time, offset = 8_000;
            s.advance(500);
            s.wake.navigationReturned(s.time, s.time);
            assertEquals(0, s.resumes);
            for (long readAt : new long[]{at - 1, at})
                s.wake.navigationHealth(1, offset + readAt, offset + s.time);
            assertEquals(1, s.coldResults.size());
            assertFalse(s.wake.admitLaunch(true, false, HOST, true, s.time));
            s.advance(45_329 - s.time);
            s.wake.navigationHealth(1, offset + s.time - 4, offset + s.time);
            assertEquals(2, s.coldResults.size());
            s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.READY);
            assertFalse(s.wake.permitsRepair());
            if (delayed) {
                s.coldResults.get(1).accept(InstrumentWakeRecovery.FirstWindow.OCCUPIED);
                s.advance(60_408 - s.time);
                s.wake.navigationHealth(1, offset + s.time - 3, offset + s.time);
            }
            int checks = delayed ? 3 : 2;
            assertEquals(checks, s.coldResults.size());
            s.coldResults.get(checks - 1).accept(InstrumentWakeRecovery.FirstWindow.READY);
            assertTrue(s.wake.permitsRepair());
            for (int i = 0; i < 35; i++) {
                s.advance(15_000);
                s.wake.navigationHealth(1, s.time, s.time);
            }
            assertEquals(checks, s.coldResults.size());
            assertEquals(1, s.refreshes.size());
            assertEquals(0, s.resumes);
            assertEquals(0, s.count());
        }
    }

    @Test public void occupied403NeverExtendsBudgetOrSurvivesWithdrawal() {
        for (String event : new String[]{"second33", "ar", "menu", "camera", "driver",
                "stock", "disconnected", "off", "display", "process", "health", "expiry", "failed"}) {
            Stand s = occupied403();
            s.advance(10);
            switch (event) {
                case "second33": s.wake.action(33, s.time); break;
                case "ar": s.wake.action(36, s.time); break;
                case "menu": s.wake.vendor(null, false, true); s.wake.vendor(null, true, true); break;
                case "camera": s.wake.vehiclePriority(true); s.wake.vehiclePriority(false); break;
                case "driver": s.wake.yieldDisplay("driver_choice"); break;
                case "stock": s.wake.mode(1, s.time); break;
                case "disconnected": s.wake.vendor(null, false, false, false); s.wake.vendor(null, true, true); break;
                case "off": s.wake.ignition(OFF); break;
                case "display": s.wake.watch(-1); break;
                case "process": s.wake.dimMenuRestarted(); break;
                case "health": s.wake.navigationHealth(2, s.time, s.time); break;
                case "expiry": s.advance(120_000); break;
                case "failed":
                    s.advance(15_000);
                    s.wake.navigationHealth(1, s.time, s.time);
                    s.coldResults.get(1).accept(InstrumentWakeRecovery.FirstWindow.FAILED);
                    break;
            }
            s.advance(15_000);
            s.wake.navigationHealth(1, s.time, s.time);
            assertEquals(event, event.equals("failed") ? 2 : 1, s.coldResults.size());
            assertFalse(event, s.wake.permitsRepair());
            assertEquals(event, 0, s.resumes);
        }
    }

    @Test public void occupied403OutstandingReadCannotSpendMoreThanOriginalDriveBudget() {
        Stand s = occupied403();
        s.advance(15_035 + 119_990 - s.time);
        s.wake.navigationHealth(1, s.time, s.time);
        assertTrue(s.coldGuards.get(1).getAsBoolean());
        s.advance(11);
        assertFalse(s.coldGuards.get(1).getAsBoolean());
    }

    @Test public void both402BootsTolerateCameraBeforeFirstCheckOnlyWithIndependentVacancy() {
        for (long[] t : new long[][] {
                {14_575, 14_791, 15_052, 17_408, 17_428, 21_970, 30_029},
                {14_289, 14_602, 14_763, 17_379, 17_417, 23_491, 44_771}}) {
            for (long[] hold : new long[][] {{24_000, 26_000}, {29_560, 29_910}}) {
                for (boolean free : new boolean[]{true, false}) {
                    Stand s = coldExit(t[0], t[1], t[2], t[3], t[4], t[5]);
                    s.advance(hold[0] - s.time);
                    s.wake.vehiclePriority(true);
                    s.advance(hold[1] - s.time);
                    s.wake.vehiclePriority(false);
                    s.advance(t[6] - s.time);
                    assertEquals(1, s.refreshes.size());
                    assertTrue(s.coldResults.isEmpty());
                    assertFalse(s.wake.admitLaunch(true, false, HOST, true, s.time));
                    s.wake.navigationHealth(1, s.time, s.time);
                    assertEquals(1, s.coldResults.size());
                    assertFalse(s.wake.permitsRepair());
                    s.coldResults.get(0).accept(free ? InstrumentWakeRecovery.FirstWindow.READY
                            : InstrumentWakeRecovery.FirstWindow.BLOCKED);
                    assertEquals(free, s.wake.permitsRepair());
                    s.advance(15_000);
                    s.wake.navigationHealth(1, s.time, s.time);
                    assertEquals(1, s.coldResults.size());
                    assertEquals(0, s.resumes);
                    assertEquals(0, s.count());
                }
            }
        }
    }

    @Test public void eachCameraReleaseRejectsEarlierSdkReadsAndIdleCallbacks() {
        Stand s = coldExit(14_575, 14_791, 15_052, 17_408, 17_428, 21_970);
        s.advance(30_000 - s.time);
        long elapsedOffset = 8_000;
        for (int n = 0; n < 2; n++) {
            s.wake.vehiclePriority(true);
            s.advance(100);
            s.wake.navigationHealth(1, s.time + elapsedOffset, s.time + elapsedOffset);
            s.wake.navigationReturned(s.time, s.time);
            s.advance(100);
            s.wake.vehiclePriority(false);
            long release = s.time;
            s.advance(300);
            s.wake.navigationReturned(release, s.time);
            s.wake.navigationReturned(s.time, release - 1);
            for (long at : new long[]{release - 100, release})
                s.wake.navigationHealth(1, at + elapsedOffset, s.time + elapsedOffset);
            assertTrue(s.coldResults.isEmpty());
            assertEquals(0, s.resumes);
            assertFalse(s.wake.admitLaunch(true, false, HOST, true, s.time));
        }
        s.wake.navigationHealth(1, s.time + elapsedOffset - 299, s.time + elapsedOffset);
        assertEquals(1, s.coldResults.size());
    }

    @Test public void confirmedBoot405CanUseFirstFreshModeOnePollBeforeThirtySeconds() {
        // 22 Dec. The SDK connected at 12,496 ms. Model its first 15 s poll,
        // whose actual result is absent from the retained part of the journal.
        Stand s = new Stand();
        s.readyWindow = false;
        s.advance(12_000);
        assertFalse(s.wake.admitLaunch(true, false, HOST, false, s.time));
        s.advance(497);
        s.wake.ignition(OFF);
        s.advance(13_965 - s.time);
        s.wake.ignition(DRIVE);
        s.advance(15_028 - s.time);
        s.observedTabAt = 14_727;
        s.wake.vendor(null, true, true);
        s.wake.action(33, 14_954);
        s.advance(18_135 - s.time);
        assertFalse(s.wake.admitLaunch(true, false, BOOT, true, s.time));
        s.advance(5_999);
        s.wake.navigationHealth(1, s.time, s.time);
        assertTrue(s.refreshes.isEmpty());
        s.advance(1);
        assertEquals(1, s.refreshes.size());
        long announced = s.time;
        s.advance(100);
        s.wake.navigationHealth(1, announced, s.time);
        s.advance(27_500 - s.time);
        s.wake.navigationHealth(1, s.time - 1_501, s.time);
        s.wake.navigationHealth(1, s.time + 1, s.time);
        assertTrue(s.coldResults.isEmpty());
        s.wake.navigationHealth(1, 27_496, s.time);
        assertEquals(1, s.coldResults.size());
        assertFalse(s.wake.permitsRepair());
        assertEquals(0, s.resumes);
        s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.READY);
        assertTrue(s.wake.permitsRepair());
        s.advance(42_692 - s.time);
        s.wake.navigationHealth(1, s.time, s.time);
        assertEquals(1, s.coldResults.size());
    }

    private static Stand camera407() {
        Stand s = coldExit(16_246, 16_493, 16_628, 19_395, 19_515, 22_501);
        s.advance(31_552 - s.time);
        s.wake.navigationHealth(1, 31_527, s.time);
        assertEquals(1, s.coldResults.size());
        s.advance(32_885 - s.time);
        s.wake.vehiclePriority(true);
        assertFalse(s.coldGuards.get(0).getAsBoolean());
        return s;
    }

    @Test public void interrupted407DiscardsEveryOldResultAndRequiresNewIndependentVacancy() {
        for (int index = -1; index < InstrumentWakeRecovery.FirstWindow.values().length; index++) {
            Stand s = camera407();
            s.advance(33_017 - s.time);
            if (index >= 0) s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.values()[index]);
            s.advance(35_809 - s.time);
            assertFalse(s.wake.admitLaunch(true, false, BOOT, true, s.time));
            s.advance(42_778 - s.time);
            assertFalse(s.wake.admitLaunch(true, false, HOST, true, s.time));
            s.advance(46_636 - s.time);
            s.wake.navigationHealth(1, 46_634, s.time);
            s.advance(61_838 - s.time);
            s.wake.navigationHealth(1, s.time, s.time);
            s.advance(65_639 - s.time);
            s.wake.vehiclePriority(false);
            s.advance(100);
            s.wake.navigationHealth(1, 65_639, s.time);
            s.wake.navigationReturned(s.time, s.time);
            assertEquals(1, s.coldResults.size());
            s.advance(76_936 - s.time);
            s.wake.navigationHealth(1, 76_933, s.time);
            assertEquals(2, s.coldResults.size());
            s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.READY);
            assertFalse(s.wake.permitsRepair());
            assertTrue(s.coldGuards.get(1).getAsBoolean());
            s.coldResults.get(1).accept(InstrumentWakeRecovery.FirstWindow.OCCUPIED);
            s.wake.navigationReturned(s.time, s.time);
            assertFalse(s.wake.permitsRepair());
            s.advance(15_000);
            s.wake.navigationHealth(1, s.time, s.time);
            assertEquals(3, s.coldResults.size());
            s.coldResults.get(2).accept(InstrumentWakeRecovery.FirstWindow.READY);
            assertTrue(s.wake.permitsRepair());
            assertEquals(1, s.refreshes.size());
            assertEquals(0, s.resumes);
            assertEquals(0, s.count());
        }
    }

    @Test public void repeatedCamera407NeverRestoresSpentReadsOrAcceptsAPreReleaseSample() {
        Stand s = camera407();
        for (int checks = 1; checks <= 3; checks++) {
            s.advance(100);
            s.wake.vehiclePriority(false);
            if (checks == 1) {
                s.advance(100);
                s.wake.vehiclePriority(true);
                s.advance(100);
                s.wake.vehiclePriority(false);
            }
            long release = s.time;
            s.advance(100);
            s.wake.navigationHealth(1, release - 1, s.time);
            s.wake.navigationReturned(s.time, s.time);
            assertEquals(checks, s.coldResults.size());
            s.wake.navigationHealth(1, s.time, s.time);
            assertEquals(Math.min(3, checks + 1), s.coldResults.size());
            if (checks < 3) {
                s.wake.vehiclePriority(true);
                assertFalse(s.coldGuards.get(checks).getAsBoolean());
            }
        }
        assertFalse(s.wake.permitsRepair());
        assertEquals(0, s.resumes);
    }

    @Test public void interrupted407StillHonorsRevocationAndTheOriginalDriveDeadline() {
        for (String stop : new String[]{"queued33", "second33", "ar", "driver", "mode", "poll",
                "menu", "disconnect", "off", "display", "restart", "expiry"}) {
            Stand s = camera407();
            s.advance(100);
            switch (stop) {
                case "queued33": s.wake.action(33, s.time - 200); break;
                case "second33": s.wake.action(33, s.time); break;
                case "ar": s.wake.action(36, s.time); break;
                case "driver": s.wake.yieldDisplay("driver_choice"); break;
                case "mode": s.wake.mode(1, s.time); break;
                case "poll": s.wake.navigationHealth(2, s.time, s.time); break;
                case "menu": s.wake.vendor(null, false, true); break;
                case "disconnect": s.wake.vendor(null, false, false, false); break;
                case "off": s.wake.ignition(OFF); break;
                case "display": s.wake.watch(-1); break;
                case "restart": s.wake.dimMenuRestarted(); break;
                case "expiry": s.advance(16_493 + 120_000 - s.time); break;
            }
            s.wake.vendor(null, true, true);
            s.wake.vehiclePriority(false);
            s.advance(1);
            s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.READY);
            s.wake.navigationHealth(1, s.time, s.time);
            assertEquals(stop, 1, s.coldResults.size());
            assertFalse(stop, s.wake.permitsRepair());
            assertEquals(stop, 0, s.resumes);
        }
    }

    @Test public void cameraReleaseCannotReviveRevokedBusyOrAlreadyTriedColdInquiry() {
        for (String stop : new String[]{"queued33", "second33", "ar", "menu", "driver", "mode",
                "disconnected", "busy", "pendingLaunch", "command", "unavailable", "expired"}) {
            Stand s = coldExit(14_575, 14_791, 15_052, 17_408, 17_428, 21_970);
            s.advance(30_029 - s.time);
            if (stop.equals("busy")) s.busy = true;
            if (stop.equals("pendingLaunch") || stop.equals("command") || stop.equals("unavailable")) {
                s.wake.navigationHealth(1, s.time, s.time);
                if (stop.equals("pendingLaunch")) s.busy = true;
                if (stop.equals("command")) {
                    long ticket = s.wake.presentation.begin(s.time, "launch", () -> true);
                    s.wake.presentation.sent(ticket, true);
                    s.wake.presentation.deadline(ticket);
                }
                if (stop.equals("unavailable"))
                    s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.UNAVAILABLE);
            }
            int checks = s.coldResults.size();
            s.wake.vehiclePriority(true);
            s.advance(100);
            switch (stop) {
                case "queued33": s.wake.action(33, s.time - 200); break;
                case "second33": s.wake.action(33, s.time); break;
                case "ar": s.wake.action(36, s.time); break;
                case "menu": s.wake.vendor(null, false, true); break;
                case "driver": s.wake.yieldDisplay("driver_choice"); break;
                case "mode": s.wake.mode(2, s.time); break;
                case "disconnected": s.wake.vendor(null, false, false, false); break;
                case "expired": s.advance(120_000); break;
            }
            s.busy = false;
            s.wake.vendor(null, true, true);
            s.wake.vehiclePriority(false);
            if (stop.equals("pendingLaunch") || stop.equals("command"))
                s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.READY);
            s.advance(15_000);
            s.wake.navigationHealth(1, s.time, s.time);
            assertEquals(stop, checks, s.coldResults.size());
            assertFalse(stop, s.wake.permitsRepair());
            assertEquals(stop, 0, s.resumes);
        }
    }

    @Test public void cameraEraMenuPairCannotRestartAnInterruptedDimLaunch() {
        for (boolean queued : new boolean[]{false, true}) {
            Stand s = prepared405(0, true, 178);
            s.wake.vehiclePriority(true);
            assertFalse(s.coldGuards.get(0).getAsBoolean());
            s.busy = false;
            s.advance(100);
            long duringCamera = s.time;
            if (!queued) s.wake.navigationReturned(duringCamera, duringCamera);
            s.advance(100);
            s.wake.vehiclePriority(false);
            if (queued) s.wake.navigationReturned(duringCamera, duringCamera);
            s.advance(15_000);
            s.wake.navigationHealth(1, s.time, s.time);
            assertEquals(1, s.coldResults.size());
            assertEquals(0, s.resumes);
            assertFalse(s.wake.admitLaunch(true, false, HOST, true, s.time));
        }
    }

    @Test public void noFirstWindowAfterPriorityChangesEvenWithALateSuccessfulReply() {
        for (String event : new String[]{"second33", "ar", "menu", "camera", "driver",
                "stock", "disconnected", "off", "display", "process"}) {
            Stand s = coldExit(14_575, 14_791, 15_052, 17_408, 17_428, 21_970);
            s.advance(30_029 - s.time);
            s.wake.navigationHealth(1, s.time, s.time);
            assertTrue(s.coldGuards.get(0).getAsBoolean());
            switch (event) {
                case "second33": s.wake.action(33, s.time); break;
                case "ar": s.wake.action(36, s.time); break;
                case "menu": s.wake.vendor(null, false, true); break;
                case "camera": s.wake.vehiclePriority(true); break;
                case "driver": s.wake.yieldDisplay("driver_choice"); break;
                case "stock": s.wake.mode(1, s.time); break;
                case "disconnected": s.wake.vendor(null, false, false, false); break;
                case "off": s.wake.ignition(OFF); break;
                case "display": s.wake.watch(-1); break;
                case "process": s.wake.dimMenuRestarted(); break;
            }
            assertFalse(event, s.coldGuards.get(0).getAsBoolean());
            s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.READY);
            assertFalse(event, s.wake.permitsRepair());
            assertEquals(0, s.resumes);
        }
    }

    @Test public void firstWindowDoesNotUseStaleModeOrSecondExitOrPostBootRevocation() {
        for (int i = 0; i < 4; i++) {
            Stand s = coldExit(14_575, 14_791, 15_052, 17_408, 17_428, 21_970);
            s.advance(30_029 - s.time);
            if (i == 0) s.wake.action(33, s.time);
            if (i == 1) s.wake.navigationHealth(2, s.time, s.time);
            if (i == 2) s.wake.yieldDisplay("driver_choice");
            s.wake.navigationHealth(1, i == 3 ? s.time - 1_501 : s.time, s.time);
            assertTrue(s.coldGuards.isEmpty());
        }
    }

    @Test public void centerBeforeTabConsumesNoColdChecksAndWaitsForNewerHealth() {
        for (long[] t : new long[][] {
                {14_575, 14_791, 15_052, 17_408, 17_428, 21_970, 30_029},
                {14_289, 14_602, 14_763, 17_379, 17_417, 23_491, 44_771}}) {
            // Model the observed menu event as center=0 only. The independent
            // tab notification is deliberately delayed past three health reads.
            Stand s = coldExit(t[0], t[1], t[2], t[3], t[4], t[5]);
            s.observedTabAt = -1;
            s.advance(t[6] - s.time);
            long elapsedOffset = 8_000;
            for (int n = 0; n < 3; n++) {
                s.wake.navigationHealth(1, s.time + elapsedOffset, s.time + elapsedOffset);
                assertTrue(s.coldResults.isEmpty());
                s.advance(15_000);
            }
            s.observedTabAt = s.time;
            s.wake.vendor(null, true, true);
            s.advance(200);
            for (long at : new long[] {s.observedTabAt - 1, s.observedTabAt})
                s.wake.navigationHealth(1, at + elapsedOffset, s.time + elapsedOffset);
            assertTrue(s.coldResults.isEmpty());
            s.wake.navigationHealth(1, s.time + elapsedOffset, s.time + elapsedOffset);
            assertEquals(1, s.coldResults.size());
            assertFalse(s.wake.permitsRepair());
            s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.READY);
            assertTrue(s.wake.permitsRepair());
            assertEquals(0, s.resumes);
        }
    }

    @Test public void conflictingFreshHealthCancelsInFlightColdSnapshotEvenWithoutModeCallback() {
        for (int mode : new int[] {2, 4}) {
            Stand s = coldExit(14_575, 14_791, 15_052, 17_408, 17_428, 21_970);
            s.advance(30_029 - s.time);
            s.wake.navigationHealth(1, s.time, s.time);
            assertTrue(s.coldGuards.get(0).getAsBoolean());
            s.advance(100);
            s.wake.navigationHealth(mode, s.time, s.time);
            assertFalse(s.coldGuards.get(0).getAsBoolean());
            s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.READY);
            s.advance(15_000);
            s.wake.navigationHealth(1, s.time, s.time);
            assertEquals(1, s.coldResults.size());
            assertFalse(s.wake.permitsRepair());
            assertEquals(0, s.resumes);
        }
    }

    private static Stand prepared405(int occupied, boolean sent, long permissionDelay) {
        Stand s = coldExit(14_424, 14_926, 14_929, 17_343, 17_518, 20_453);
        s.advance(30_148 - s.time);
        for (int i = 0; i < occupied; i++) {
            s.wake.navigationHealth(1, s.time - 4, s.time);
            s.coldResults.get(i).accept(InstrumentWakeRecovery.FirstWindow.OCCUPIED);
            s.advance(15_000);
        }
        s.wake.navigationHealth(1, s.time - 4, s.time);
        assertEquals(occupied + 1, s.coldGuards.size());
        s.busy = true;
        s.advance(408);
        long at = s.time;
        long id = s.wake.presentation.begin(at, "launch", s.coldGuards.get(occupied));
        assertTrue(id > 0);
        s.advance(125);
        s.wake.presentation.sent(id, sent);
        s.advance(89);
        if (permissionDelay >= 0) s.wake.action(35, at + permissionDelay);
        s.advance(31_848 - 30_770);
        return s;
    }

    @Test public void prepared405RecheckSharesColdBudgetAndRequiresOwnAck() {
        for (int prior = 0; prior <= 2; prior++) {
            Stand s = prepared405(prior, true, 178);
            assertFalse(s.wake.reservePreparedRead(1));
            assertEquals(prior < 2, s.wake.reservePreparedRead(2));
            assertFalse(s.wake.reservePreparedRead(2));
            assertFalse(s.wake.admitLaunch(true, false, HOST, true, s.time));
            if (prior < 2) {
                s.advance(1_000);
                s.wake.navigationHealth(1, s.time + 8_000 - 1_001, s.time + 8_000);
                s.wake.presentation.deadline(s.wake.presentation.currentFrameTicket());
                assertTrue(s.wake.preparedOwner(2));
                s.coldResults.get(prior).accept(InstrumentWakeRecovery.FirstWindow.READY);
                assertFalse(s.wake.preparedOwner(2));
                assertTrue(s.wake.permitsRepair());
            } else s.coldResults.get(prior).accept(InstrumentWakeRecovery.FirstWindow.FAILED);
            s.advance(15_000);
            s.wake.navigationHealth(1, s.time - 4, s.time);
            assertEquals(prior + 1, s.coldGuards.size());
        }
        assertFalse(prepared405(0, true, -1).wake.reservePreparedRead(2));
        assertFalse(prepared405(0, false, 178).wake.reservePreparedRead(2));
        assertFalse(prepared405(0, true, 0).wake.reservePreparedRead(2));
    }

    @Test public void prepared405NeverSurvivesRevocationOrFailedSecondRead() {
        for (String event : new String[]{"second33", "off", "display", "driver", "mode", "menu", "camera",
                "disconnect", "other", "occupied", "restart", "deadline", "poll"}) {
            Stand s = prepared405(0, true, 178);
            assertTrue(s.wake.reservePreparedRead(2));
            s.advance(100);
            switch (event) {
                case "second33": s.wake.action(33, s.time); break;
                case "off": s.wake.ignition(OFF); break;
                case "display": s.wake.watch(-1); break;
                case "driver": s.wake.yieldDisplay("driver_choice"); break;
                case "mode": s.wake.mode(1, s.time); break;
                case "menu": s.wake.vendor(null, false, true); break;
                case "camera": s.wake.vehiclePriority(true); break;
                case "disconnect": s.wake.vendor(null, false, false, false); break;
                case "other": s.wake.navigationHealth(4, s.time, s.time); break;
                case "poll": s.wake.navigationHealth(1, s.time + 8_000 - 1, s.time + 8_000); break;
                case "restart": s.wake.dimMenuRestarted(); break;
                case "deadline": s.advance(120_000); break;
                case "occupied":
                    s.busy = false;
                    s.idleNavigation = true;
                    s.tabAt = s.centerAt = s.time;
                    s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.FAILED);
                    s.wake.navigationReturned(s.time, s.time);
                    assertFalse(s.wake.admitLaunch(true, false, HOST, true, s.time));
                    break;
            }
            assertFalse(event, s.wake.preparedOwner(2));
            assertFalse(event, s.coldGuards.get(0).getAsBoolean());
            assertFalse(event, s.wake.reservePreparedRead(2));
            assertEquals(event, 0, s.resumes);
        }
    }

    private static void tab409(Stand s, boolean permit) {
        s.observedTabAt = s.time;
        s.wake.vendor(null, permit, true, true, s.observedTabAt);
    }

    @Test public void menu409RetainsTheSameConfirmedWindowOnceAcrossTransientNavigation() {
        Stand s = confirmed408(711_100);
        long old = s.wake.presentation.currentFrameTicket();
        tab409(s, false); // 1
        assertFalse(s.wake.presentation.matched());
        s.advance(1_661);
        tab409(s, true); // 2, transient
        s.advance(975);
        tab409(s, false); // 1
        s.advance(1_093);
        assertEquals(0, s.count());
        tab409(s, true); // 5
        assertFalse(s.wake.admit(true, true));
        s.hold = true;
        s.advance(1_499);
        assertEquals(0, s.count());
        s.advance(1);
        assertEquals(1, s.returns);
        assertEquals(1, s.count());
        long fresh = s.wake.presentation.begin(s.time, "vehicle_return", s.guards.get(0));
        s.wake.presentation.sent(fresh, true);
        s.completions.get(0).accept(true);
        s.wake.action(35, s.time - 2_000);
        s.wake.presentation.drawn(old, s.windowEpoch);
        assertFalse(s.wake.presentation.matched());
        s.advance(205);
        s.wake.action(35, s.time);
        assertFalse(s.wake.presentation.matched());
        s.wake.presentation.drawn(fresh, s.windowEpoch);
        assertTrue(s.wake.presentation.matched());
        tab409(s, true);
        s.advance(60_000);
        assertEquals(1, s.count());
        assertEquals(0, s.resumes);
    }

    @Test public void tab409NoReturnWithoutCleanReleaseAndSameLiveOwner() {
        for (String event : new String[]{"driver", "busy", "camera", "mode", "33", "36", "off",
                "window", "center", "disconnect", "same", "prior", "manual", "unknown", "inflight"}) {
            Stand s = confirmed408(711_100);
            tab409(s, false);
            long hold = s.time;
            s.advance(1_000);
            switch (event) {
                case "driver": s.wake.yieldDisplay("driver_choice"); break;
                case "busy": s.busy = true; break;
                case "camera": s.wake.vehiclePriority(true); s.wake.vehiclePriority(false); break;
                case "mode": s.wake.navigationHealth(1, s.time, s.time); break;
                case "33": s.wake.action(33, s.time); break;
                case "36": s.wake.action(36, s.time); break;
                case "off": s.wake.ignition(OFF); break;
                case "window": s.windowEpoch++; break;
                case "center": s.wake.vendor(null, false, true, true, -1); break;
                case "disconnect": s.wake.vendor(null, false, false, false, -1); break;
                case "same": s.wake.vendor(null, true, true, true, hold); break;
                case "prior": s.wake.vendor(null, true, true, true, hold - 1); break;
                case "unknown": s.wake.ignition(UNKNOWN); break;
            }
            tab409(s, true);
            if (event.equals("manual")) assertTrue(s.wake.admit(false, true));
            if (event.equals("inflight")) {
                s.hold = true;
                s.advance(1_501);
                assertEquals(1, s.count());
                tab409(s, false);
                assertFalse(s.guards.get(0).getAsBoolean());
                s.completions.get(0).accept(true);
                s.advance(2_000);
                tab409(s, true);
            }
            s.advance(10_000);
            assertEquals(event, event.equals("inflight") ? 1 : 0, s.count());
            assertFalse(event, s.wake.presentation.matched());
        }
    }

    @Test public void incompleteAndOccupied409ReserveLastProbeForFreshLaterHealth() {
        for (boolean clear : new boolean[]{false, true}) {
            Stand s = coldExit(15_924, 16_497, 16_500, 20_036, 20_217, 21_962);
            s.advance(31_809 - s.time);
            s.wake.navigationHealth(1, 31_727, s.time);
            s.advance(32_177 - s.time);
            s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.UNAVAILABLE);
            s.advance(46_863 - s.time);
            s.wake.navigationHealth(1, 46_830, s.time);
            s.advance(47_511 - s.time);
            s.coldResults.get(1).accept(InstrumentWakeRecovery.FirstWindow.OCCUPIED);
            s.advance(61_920 - s.time);
            s.wake.navigationHealth(1, 61_895, s.time);
            assertEquals(2, s.coldResults.size());
            s.advance(76_937 - s.time);
            s.wake.navigationReturned(s.time, s.time);
            assertEquals(0, s.resumes);
            assertEquals(2, s.coldResults.size());
            s.wake.navigationHealth(1, 76_928, s.time);
            assertEquals(3, s.coldResults.size());
            s.coldResults.get(2).accept(clear ? InstrumentWakeRecovery.FirstWindow.READY
                    : InstrumentWakeRecovery.FirstWindow.OCCUPIED);
            assertEquals(clear, s.wake.permitsRepair());
            s.advance(15_000);
            s.wake.navigationHealth(1, s.time, s.time);
            assertEquals(3, s.coldResults.size());
        }
    }

    @Test public void secondBoot409RacingReadCanOnlyAskOnceForAnotherFreshRead() {
        for (boolean veto : new boolean[]{false, true}) {
            Stand s = coldExit(14_737, 15_197, 15_519, 18_145, 18_256, 24_198);
            s.time = 30_250;
            while (!s.jobs.isEmpty() && s.jobs.element().due <= s.time) s.jobs.remove().action.run();
            s.wake.navigationHealth(1, 30_248, s.time);
            s.wake.navigationHealth(1, 30_248, s.time);
            assertEquals(1, s.repeats.size());
            assertTrue(s.repeats.get(0).getAsBoolean());
            assertEquals(0, s.coldResults.size());
            if (veto) s.wake.action(33, s.time);
            s.advance(110);
            s.wake.navigationHealth(1, 30_350, s.time);
            assertEquals(veto ? 0 : 1, s.coldResults.size());
            assertFalse(s.repeats.get(0).getAsBoolean());
            assertEquals(0, s.count());
        }
    }
}
