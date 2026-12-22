/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import org.junit.Test;
import static org.junit.Assert.*;

public class DriverHomeWindowTest {
    private final Object home = new Object();
    private final DriverHomeWindow scope = new DriverHomeWindow();

    @Test public void coldKx11HandoffKeepsRowHiddenWithoutPretendingFocus() {
        scope.home(home, true, 0);
        long ticket = scope.begin(home, true, 1);
        assertNotEquals(0, ticket);
        assertTrue(scope.hidesRow(161)); // startActivity accepted, HOME flag cleared
        scope.home(home, false, 855);
        for (long t = 855; t < 21_956; t += 10) {
            assertEquals(ticket, scope.opening(t));
            assertTrue(scope.hidesRow(t));
            assertFalse(scope.visible(t));
        }
        assertTrue(scope.report("map", 1, true, 21_956));
        assertEquals(0, scope.opening(21_956));
        assertTrue(scope.hidesRow(21_956));
        assertFalse(scope.leaveIfOpening(ticket));
        assertTrue(scope.visible(25_955));
        assertTrue(scope.expire(25_956));
        assertFalse(scope.hidesRow(25_956));
    }

    @Test public void both408ArchivesKeepTheHomeRowThroughLaunchAndShortFocusLoss() {
        // The vendor's early optimistic assertion expired at +1969 ms. It must not
        // grant focus or cancel the separate driver-HOME opening.
        for (int[] times : new int[][]{{146, 4563}, {193, 11955}}) {
            int reportAt = times[1];
            DriverHomeWindow d = new DriverHomeWindow();
            d.home(home, true, 0);
            long ticket = d.begin(home, true, 0);
            d.home(home, false, times[0]);
            assertEquals(ticket, d.opening(1969));
            assertTrue(d.keepRowHidden(reportAt - 1));
            assertFalse(d.visible(reportAt - 1));
            assertTrue(d.report("map", 1, true, reportAt));
            for (int gap : new int[]{127, 51, 74}) {
                reportAt += 900;
                assertFalse(d.report("map", -1, true, reportAt));
                assertFalse(d.visible(reportAt));
                assertTrue(d.keepRowHidden(reportAt + gap));
                reportAt += gap;
                assertTrue(d.report("map", 1, true, reportAt));
            }
            assertFalse(d.report("map", -1, true, reportAt + 900));
            assertTrue(d.expire(reportAt + 1303));
            assertFalse(d.keepRowHidden(reportAt + 1303));
        }
    }

    @Test public void lostLaunchOrPlainPauseNeverGivesUnboundedPermission() {
        scope.home(home, true, 1);
        assertEquals(0, scope.begin(home, false, 2));
        assertEquals(0, scope.begin(new Object(), true, 2));
        scope.home(home, false, 3);
        assertEquals(0, scope.begin(home, true, 4));
        assertFalse(scope.report("late", 1, true, 15_003));
        scope.home(home, true, 20_000);
        scope.begin(home, true, 20_001);
        scope.home(home, false, 20_002);
        long deadline = 20_001 + DriverHomeWindow.OPENING_MS;
        assertTrue(scope.hidesRow(deadline - 1));
        assertFalse(scope.hidesRow(deadline));
        assertTrue(scope.expire(deadline));
        assertFalse(scope.report("late", 1, true, deadline));
    }

    @Test public void rejectedReplacedAndForeignLaunchesCannotRetainTheOpening() {
        scope.home(home, true, 1);
        long first = scope.begin(home, true, 2);
        assertTrue(scope.cancel(first));
        assertFalse(scope.hidesRow(3));
        long next = scope.begin(home, true, 4);
        assertFalse(scope.leaveIfOpening(first));
        assertFalse(scope.cancel(first));
        assertTrue(scope.hidesRow(5));
        assertTrue(scope.leaveIfOpening(next));
        assertFalse(scope.hidesRow(6));
        assertFalse(scope.report("old", 1, true, 8));
        scope.home(home, true, 10);
        scope.begin(home, true, 11);
        scope.home(new Object(), true, 12);
        assertFalse(scope.hidesRow(12));
    }

    @Test public void onlyCurrentHomeMayCancelOnUserInput() {
        Object replacement = new Object();
        scope.home(home, true, 1);
        scope.home(replacement, true, 2);
        assertNotEquals(0, scope.begin(replacement, true, 3));
        assertFalse(scope.cancelByHome(home));
        assertTrue(scope.hidesRow(4));
        assertTrue(scope.cancelByHome(replacement));
        scope.home(replacement, false, 5);
        assertFalse(scope.hidesRow(6));
        assertFalse(scope.report("window", 1, true, 21_000));
        assertEquals("handoff_expired", scope.reportReason());
    }

    @Test public void earlyReleaseAndTransientHomeFocusDoNotCancelPendingOwner() {
        scope.home(home, true, 1);
        assertTrue(scope.report("previous", 1, true, 2));
        long ticket = scope.begin(home, true, 3);
        scope.home(home, false, 4);
        assertFalse(scope.report("previous", -1, true, 5));
        scope.home(home, true, 6);
        scope.home(home, false, 7);
        assertEquals(ticket, scope.opening(21_000));
        assertFalse(scope.report("full", 0, true, 21_001));
        assertFalse(scope.hidesRow(21_001));
        assertTrue(scope.report("window", 1, true, 21_002));
        assertTrue(scope.endWindow(home));
        assertFalse(scope.hidesRow(21_003));
    }

    @Test public void disabledOrDestroyedHomeEndsUnconfirmedLaunch() {
        scope.home(home, true, 1);
        scope.begin(home, true, 2);
        assertFalse(scope.report("map", 1, false, 3));
        assertFalse(scope.hidesRow(3));
        scope.begin(home, true, 4);
        assertTrue(scope.destroy(home));
        assertFalse(scope.hidesRow(5));
        assertFalse(scope.report("map", 1, true, 6));
    }

    @Test public void focusNeedsOptInAndDriverHome() {
        assertFalse(scope.report("w", 1, true, 1));
        scope.home(home, true, 10);
        assertFalse(scope.report("w", 1, false, 11));
        assertFalse(scope.report(null, 1, true, 12));
        assertFalse(scope.report("w", 7, true, 13));
        assertFalse(scope.visible(14));
        assertTrue(scope.report("w", 1, true, 15));
        assertFalse(scope.report("w", 1, false, 16));
        assertFalse(scope.visible(17));
    }

    @Test public void windowAfterHomePauseAndFullScreenRoundTrip() {
        scope.home(home, true, 1);
        scope.home(home, false, 2);
        assertFalse(scope.visible(3));
        assertTrue(scope.report("window", 1, true, 100));
        assertTrue(scope.visible(101));
        for (int i = 0; i < 200; i++) {
            long t = 200 + i * 5_000L;
            assertFalse(scope.report("map", 0, true, t));
            assertFalse(scope.visible(t));
        }
        assertTrue(scope.report("next", 1, true, 1_000_201));
        assertFalse(scope.report("map", -1, true, 1_000_202));
        assertTrue(scope.visible(1_000_203));
        assertFalse(scope.report("next", -1, true, 1_000_204));
        assertFalse(scope.visible(1_000_205));
    }

    @Test public void foreignActivityAndDestructionDisarmWindow() {
        scope.home(home, true, 1);
        assertTrue(scope.report("w", 1, true, 2));
        assertTrue(scope.leave());
        assertFalse(scope.report("w", 1, true, 3));
        assertFalse(scope.visible(4));
        Object next = new Object();
        scope.home(next, true, 5);
        assertTrue(scope.report("new", 1, true, 6));
        assertFalse(scope.destroy(home));
        assertTrue(scope.visible(7));
        assertTrue(scope.destroy(next));
        assertFalse(scope.visible(8));
        assertFalse(scope.report("new", 1, true, 9));
    }

    @Test public void silentClientCannotLeaveRowHidden() {
        scope.home(home, true, 1);
        scope.home(home, false, 2);
        assertTrue(scope.report("w", 1, true, 50));
        assertTrue(scope.report("w", 1, true, 950));
        assertFalse(scope.expire(4050));
        assertTrue(scope.visible(4050));
        assertTrue(scope.expire(4950));
        assertFalse(scope.visible(4950));
        assertFalse(scope.report("late", 1, true, 18_000));
    }

    @Test public void kx11RowContinuityIsBoundedAcrossBoth402Gaps() {
        scope.home(home, true, 480000);
        scope.home(home, false, 480001);
        assertTrue(scope.report("map", 1, true, 486640));
        assertTrue(scope.expire(490640));
        assertFalse(scope.visible(490640));
        assertTrue(scope.keepRowHidden(491226));
        assertTrue(scope.report("map", 1, true, 491227));
        assertFalse(scope.report("map", -1, true, 492000));
        assertFalse(scope.visible(492001));
        assertTrue(scope.keepRowHidden(492161));
        assertTrue(scope.report("new", 1, true, 492162));
        assertFalse(scope.report("map", -1, true, 492163));
        assertTrue(scope.visible(492164));
        long limit = scope.nextRowCheck(492164) + 492164;
        assertTrue(limit <= 497162);
        assertTrue(scope.expire(limit));
        assertFalse(scope.keepRowHidden(limit));
        assertEquals(0, scope.nextRowCheck(limit));
    }

    @Test public void explicitExitAlwaysCancelsRowGrace() {
        for (int mode = 0; mode < 5; mode++) {
            scope.home(home, true, 1);
            scope.report("map", 1, true, 2);
            scope.report("map", -1, true, 3);
            assertFalse(scope.report("map", -1, true, 300));
            assertEquals(53, scope.nextRowCheck(300));
            assertTrue(scope.keepRowHidden(301));
            switch (mode) {
                case 0: scope.report("full", 0, true, 302); break;
                case 1: scope.report("map", 1, false, 302); break;
                case 2: scope.leave(); break;
                case 3: scope.destroy(home); break;
                default: scope.endWindow(home);
            }
            assertFalse(scope.keepRowHidden(303));
        }
    }

    @Test public void cancellingReplacementRestoresOriginalReleaseDeadline() {
        for (boolean byHome : new boolean[] {true, false}) {
            scope.home(home, true, 10);
            assertTrue(scope.report("previous", 1, true, 20));
            long ticket = scope.begin(home, true, 50);
            assertFalse(scope.report("previous", -1, true, 60));
            assertTrue(scope.nextRowCheck(70) > 340);
            assertTrue(byHome ? scope.cancelByHome(home) : scope.cancel(ticket));
            assertEquals(340, scope.nextRowCheck(70));
            assertTrue(scope.keepRowHidden(409));
            assertFalse(scope.visible(409));
            assertTrue(scope.expire(410));
            assertFalse(scope.keepRowHidden(410));
            assertEquals(0, scope.nextRowCheck(410));
        }
    }

    @Test public void dec22SilentMapNeedsFreshIndependentFramesAndCannotExtendFocus() {
        scope.home(home, true, 1);
        scope.home(home, false, 2);
        assertTrue(scope.report("map", 1, true, 100));
        assertEquals(3350, scope.nextProbe(100));
        assertEquals(0, scope.geometryTicket(3449));
        for (long t : new long[]{3450, 6950, 10450}) {
            long ticket = scope.geometryTicket(t);
            assertTrue(ticket > 0);
            assertFalse(scope.geometry(ticket, t, t, false, false));
            assertTrue(scope.geometry(ticket, t, t, true, false));
            assertFalse(scope.geometry(ticket, t, t, true, true));
            assertTrue(scope.keepRowHidden(t + 3500));
        }
        assertFalse(scope.visible(4101));
        assertTrue(scope.keepRowHidden(13900));
        assertEquals(0, scope.nextProbe(13900));
        assertFalse(scope.keepRowHidden(15100));
        assertFalse(scope.report("map", 1, true, 15100));
    }

    @Test public void geometryCannotStartWindowOrSurviveReleaseReplacementOrDisplayExit() {
        for (int event=0; event<6; event++) {
            DriverHomeWindow d = new DriverHomeWindow();
            d.home(home, true, 1);
            assertEquals(0, d.geometryTicket(2));
            d.report("map", 1, true, 100);
            long ticket=d.geometryTicket(3500);
            assertFalse(d.geometry(ticket, 1900, 3500, true, false));
            assertFalse(d.geometry(ticket, 3510, 3500, true, false));
            switch(event) {
                case 0: d.report("map",-1,true,3510); break;
                case 1: d.report("map",0,true,3510); break;
                case 2: d.leave(); break;
                case 3: d.destroy(home); break;
                case 4: assertTrue(d.geometry(ticket,3500,3510,true,true)); break;
                default: d.report("next",1,true,3510);
            }
            assertFalse(d.geometry(ticket,3500,3520,true,false));
            assertEquals(event==5,d.keepRowHidden(4000));
            assertFalse(d.keepRowHidden(9000));
        }
    }

    @Test public void signedReleaseStillRevokesFrameBridgeAfterFocusExpires() {
        scope.home(home,true,0);
        scope.report("map",1,true,10);
        assertTrue(scope.geometry(scope.geometryTicket(3500),3500,3501,true,false));
        assertTrue(scope.expire(4010));
        assertFalse(scope.visible(4010));
        scope.report("map",-1,true,4200);
        assertFalse(scope.keepRowHidden(4550));
        assertEquals(0,scope.geometryTicket(7000));
    }

    @Test public void newerExitWinsEvenImmediatelyAfterAQueuedRenewal() {
        for (boolean foreign : new boolean[]{false, true}) {
            DriverHomeWindow d = new DriverHomeWindow();
            d.home(home, true, 1);
            d.home(home, false, 2);
            d.report("map", 1, true, 100);
            long ticket = d.observationTicket(3450);
            assertTrue(d.geometry(ticket, 3450, 3452, true, false));
            assertEquals(0, d.geometryTicket(3500));
            assertEquals(ticket, d.observationTicket(3500));
            assertFalse(d.geometry(ticket, 3449, 3501, false, true));
            assertTrue(d.geometry(ticket, 3500, 3501, false, !foreign, foreign));
            assertFalse(d.keepRowHidden(3502));
            assertFalse(d.geometry(ticket, 3503, 3504, true, false));
            // Fullscreen may toggle back. A different app ended this HOME handoff.
            assertEquals(!foreign, d.report("map", 1, true, 3505));
        }
    }

    @Test public void exitCanRevokeBeforeFirstProbeAndDuringFinalCappedInterval() {
        scope.home(home, true, 0);
        scope.report("map", 1, true, 100);
        assertTrue(scope.geometry(scope.observationTicket(110), 110, 120, false, true));
        assertFalse(scope.keepRowHidden(121));
        scope.report("map", 1, true, 200);
        for (long t : new long[]{3550, 7050, 10550})
            assertTrue(scope.geometry(scope.geometryTicket(t), t, t, true, false));
        assertEquals(0, scope.nextProbe(11000));
        assertTrue(scope.geometry(scope.observationTicket(11000), 11000, 11001, false, true));
        assertFalse(scope.keepRowHidden(11002));
    }

    @Test public void cancelledNewOpeningCannotRestoreOldObservationTicket() {
        scope.home(home, true, 0);
        scope.report("map", 1, true, 100);
        long ticket = scope.observationTicket(3450);
        assertTrue(scope.cancel(scope.begin(home, true, 3451)));
        assertFalse(scope.geometry(ticket, 3450, 3500, true, false));
        assertFalse(scope.geometry(ticket, 3450, 3501, false, false, true));
        assertFalse(scope.keepRowHidden(6300));
    }

    @Test public void atMostOneFallbackPerFrameAndNoReopeningAfterLostConfirmation() {
        scope.home(home, true, 0);
        scope.report("map", 1, true, 100);
        assertFalse(scope.takeProbe(3449));
        assertTrue(scope.takeProbe(3450));
        assertEquals(500, scope.nextProbe(3450));
        assertFalse(scope.takeProbe(3949));
        assertTrue(scope.takeProbe(3950));
        assertEquals(0, scope.nextProbe(3951));
        assertFalse(scope.takeProbe(4050));
        long ticket = scope.geometryTicket(4050);
        assertFalse(scope.geometry(ticket, 3449, 4050, true, false));
        assertTrue(scope.geometry(ticket, 4049, 4050, true, false));
        assertTrue(scope.takeProbe(7549));
        assertTrue(scope.takeProbe(8049));
        assertEquals(0, scope.nextProbe(8100));
        assertFalse(scope.geometry(ticket, 9000, 9049, true, false));
        assertFalse(scope.keepRowHidden(9050));
    }
}
