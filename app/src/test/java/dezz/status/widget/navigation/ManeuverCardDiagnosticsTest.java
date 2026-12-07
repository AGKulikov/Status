/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ManeuverCardDiagnosticsTest {
    private static JSONObject frame() throws Exception {
        return new JSONObject().put("schema", 1).put("routeEpoch", 3).put("visible", true)
                .put("package", "ru.yandex.yandexnavi").put("generation", 5).put("revision", 11)
                .put("main", new JSONObject().put("image", "context_ra_turn_right")
                        .put("imageVisible", true).put("distance", "600").put("unit", "м"))
                .put("auxiliary", new JSONObject());
    }

    private static StockManeuverCardState expect(StockManeuverCardState.ParseReason reason,
            String raw, long epoch, boolean active, String destination) {
        int[] callbacks = {0};
        StockManeuverCardState result = StockManeuverCardState.parse(raw, epoch, active, destination,
                (actual, observedEpoch, state) -> {
                    assertEquals(reason, actual);
                    assertEquals(epoch, observedEpoch);
                    callbacks[0]++;
                });
        // Callback exceptions are intentionally isolated; its count proves the assertions ran.
        assertEquals(1, callbacks[0]);
        if (reason == StockManeuverCardState.ParseReason.ACCEPTED) assertTrue(result.hasMain());
        else assertSame(reason == StockManeuverCardState.ParseReason.LEGACY
                ? StockManeuverCardState.LEGACY : StockManeuverCardState.HIDDEN, result);
        return result;
    }

    @Test public void rejectsKeepTheExistingHiddenDecisionAndReportTheFirstGate() throws Exception {
        assertSame(StockManeuverCardState.LEGACY, expect(StockManeuverCardState.ParseReason.LEGACY,
                "", 3, false, "hud"));
        assertSame(StockManeuverCardState.HIDDEN, expect(StockManeuverCardState.ParseReason.ROUTE_INACTIVE,
                "broken", 3, false, "hud"));
        assertSame(StockManeuverCardState.HIDDEN, expect(StockManeuverCardState.ParseReason.OVERSIZE,
                "x".repeat(32769), 3, true, "hud"));
        expect(StockManeuverCardState.ParseReason.SCHEMA, frame().put("schema", 2).toString(), 3, true, "hud");
        expect(StockManeuverCardState.ParseReason.ROUTE_EPOCH, frame().toString(), 4, true, "hud");
        expect(StockManeuverCardState.ParseReason.SOURCE_HIDDEN, frame().put("visible", false).toString(), 3, true, "hud");
        expect(StockManeuverCardState.ParseReason.PACKAGE, frame().put("package", "other").toString(), 3, true, "hud");
        expect(StockManeuverCardState.ParseReason.DESTINATION, frame().toString(), 3, true, "unknown");
        expect(StockManeuverCardState.ParseReason.MALFORMED, "broken", 3, true, "hud");
        expect(StockManeuverCardState.ParseReason.MALFORMED, frame().put("generation", 0).toString(), 3, true, "hud");
    }

    @Test public void sourceHiddenEvidenceIsFiniteAndCannotChangeAdmission() throws Exception {
        String[] reasons = {"ACTIVITY_UNAVAILABLE", "OWNER_ABSENT", "COMMAND_INVALID",
                "COMMAND_PENDING", "MANEUVER_PENDING", "MANEUVER_CHANGED", "PRIMARY_HIDDEN", "PAYLOAD_LIMIT"};
        for (String reason : reasons) {
            expect(StockManeuverCardState.ParseReason.valueOf("SOURCE_" + reason),
                    frame().put("visible", false).put("hiddenReason", reason).toString(), 3, true, "hud");
        }
        expect(StockManeuverCardState.ParseReason.SOURCE_UNAVAILABLE,
                frame().put("visible", false).put("hiddenReason", "SOURCE_UNAVAILABLE").toString(), 3, true, "cluster");
        for (String invalid : new String[]{"ACCEPTED", "LEGACY", "arbitrary private route text", ""}) {
            expect(StockManeuverCardState.ParseReason.SOURCE_HIDDEN,
                    frame().put("visible", false).put("hiddenReason", invalid).toString(), 3, true, "hud");
        }
        String hidden = frame().put("visible", false).put("hiddenReason", "MANEUVER_CHANGED").toString();
        expect(StockManeuverCardState.ParseReason.ROUTE_EPOCH, hidden, 4, true, "hud");
        expect(StockManeuverCardState.ParseReason.ROUTE_INACTIVE, hidden, 3, false, "hud");
        expect(StockManeuverCardState.ParseReason.ACCEPTED,
                frame().put("hiddenReason", "MANEUVER_CHANGED").toString(), 3, true, "hud");
    }

    @Test public void destinationHandoffIsIgnoredAndReleaseNumberIsNotAGate() throws Exception {
        for (String destination : new String[]{"hud", "cluster"}) {
            String other = destination.equals("hud") ? "cluster" : "hud";
            String raw = frame().put("versionCode", Integer.MAX_VALUE)
                    .put(destination + "Visible", false).put(other + "Visible", true).toString();
            assertTrue(expect(StockManeuverCardState.ParseReason.ACCEPTED, raw, 3, true, destination).hasMain());
            assertTrue(expect(StockManeuverCardState.ParseReason.ACCEPTED, raw, 3, true, other).hasMain());
        }
    }

    @Test public void failedDiagnosticObserverCannotHideAnAcceptedCardOrReviveARejectedOne() throws Exception {
        StockManeuverCardState.Observer broken = (reason, epoch, state) -> { throw new AssertionError("sink failed"); };
        StockManeuverCardState accepted = StockManeuverCardState.parse(frame().toString(), 3, true, "hud", broken);
        assertTrue(accepted.hasMain());
        assertEquals("600 м", accepted.distance);
        assertEquals(11, accepted.revision);
        assertSame(StockManeuverCardState.HIDDEN,
                StockManeuverCardState.parse("broken", 3, true, "hud", broken));
        assertSame(StockManeuverCardState.LEGACY,
                StockManeuverCardState.parse(null, 3, true, "hud", broken));
    }

    @Test public void rapidHideAndShowAreAdmittedWithoutTwoSecondGap() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        ManeuverCardDiagnosticGate.Receipt visible = gate.admitTransition(0, 1, 1000);
        ManeuverCardDiagnosticGate.Receipt hidden = gate.admitTransition(0, 2, 1001);
        ManeuverCardDiagnosticGate.Receipt restored = gate.admitTransition(0, 1, 1002);
        assertNotNull(visible); assertNotNull(hidden); assertNotNull(restored);
        assertEquals(1L, visible.sequence);
        assertEquals(2L, hidden.sequence);
        assertEquals(3L, restored.sequence);
        assertEquals(0L, visible.transitionSequence);
        assertEquals(1L, hidden.transitionSequence);
        assertEquals(2L, restored.transitionSequence);
        assertEquals(1001L, hidden.observedElapsedMs);
        assertEquals(0, restored.suppressedTransitions);
        assertEquals(-1L, restored.firstSuppressedTransitionMs);
    }

    @Test public void duplicatePollingRetainsThirtySecondHeartbeat() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        assertNotNull(gate.admitTransition(0, 1, 0));
        for (int now = 1; now < 30000; now++) assertNull(gate.admitTransition(0, 1, now));
        ManeuverCardDiagnosticGate.Receipt heartbeat = gate.admitTransition(0, 1, 30000);
        assertNotNull(heartbeat);
        assertEquals(30001L, heartbeat.sequence);
        assertEquals(29999, heartbeat.suppressed);
        assertEquals(0, heartbeat.suppressedTransitions);
        assertEquals(0L, heartbeat.transitionSequence);
        assertEquals(-1L, heartbeat.firstSuppressedTransitionMs);
        assertEquals(-1L, heartbeat.lastSuppressedTransitionMs);
    }

    @Test public void floodReturningToLastEmittedStateStillReportsHiddenTransitions() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        for (int now = 0; now < 8; now++) assertNotNull(gate.admitTransition(0, now % 2, now));
        assertNull(gate.admitTransition(0, 0, 8));
        assertNull(gate.admitTransition(0, 1, 9)); // Back to the last emitted state.
        assertNull(gate.admitTransition(0, 1, 1999));
        ManeuverCardDiagnosticGate.Receipt summary = gate.admitTransition(0, 1, 2000);
        assertNotNull(summary); // Must not wait for a different key or the 30s heartbeat.
        assertEquals(12L, summary.sequence);
        assertEquals(9L, summary.transitionSequence);
        assertEquals(3, summary.suppressed);
        assertEquals(2, summary.suppressedTransitions);
        assertEquals(8L, summary.firstSuppressedTransitionMs);
        assertEquals(9L, summary.lastSuppressedTransitionMs);
        assertNull(gate.admitTransition(0, 1, 2001));
    }

    @Test public void slidingBudgetCannotDoubleAtAnIntervalBoundary() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        for (int now = 0; now < 8; now++) assertNotNull(gate.admitTransition(0, now, now));
        assertNull(gate.admitTransition(0, 8, 1999));
        assertNotNull(gate.admitTransition(0, 9, 2000));
        assertNull(gate.admitTransition(0, 10, 2000)); // The next oldest is only 1999ms old.
        assertNotNull(gate.admitTransition(0, 11, 2001));
        assertNull(gate.admitTransition(0, 12, 2001));
    }

    @Test public void sustainedFloodKeepsBoundedAdmissionAndSummarizesCounts() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        for (int now = 0; now < 8; now++) assertNotNull(gate.admitTransition(0, now % 2, now));
        for (int n = 0; n < 10000; n++) assertNull(gate.admitTransition(0, n % 2, 10));
        ManeuverCardDiagnosticGate.Receipt summary = gate.admitTransition(0, 1, 2000);
        assertNotNull(summary);
        assertEquals(10000, summary.suppressed);
        assertEquals(10000, summary.suppressedTransitions);
        assertEquals(10L, summary.firstSuppressedTransitionMs);
        assertEquals(10L, summary.lastSuppressedTransitionMs);
        assertEquals(10009L, summary.sequence);
    }

    @Test public void destinationsAndStagesHaveIndependentFixedSlots() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        for (int i = 0; i < 8; i++) assertNotNull(gate.admitTransition(0, i, 1000));
        assertNull(gate.admitTransition(0, 8, 1001));
        for (int slot = 1; slot < 8; slot++) {
            assertEquals(1L, gate.admitTransition(slot, 1, 1000).sequence);
            assertEquals(2L, gate.admitTransition(slot, 2, 1001).sequence);
        }
        for (int slot = 8; slot < 10; slot++) {
            assertEquals(0, gate.admit(slot, 1, 1000));
            assertEquals(-1, gate.admit(slot, 2, 1001));
            assertEquals(1, gate.admit(slot, 2, 3000));
        }
    }

    @Test public void invalidSlotsAndNegativeTimeCannotConsumeBudget() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        for (int slot : new int[]{-1, 8, 10, Integer.MAX_VALUE}) {
            assertNull(gate.admitTransition(slot, 1, 0));
        }
        assertNull(gate.admitTransition(0, 1, -1));
        assertEquals(1L, gate.admitTransition(0, 1, 0).sequence);
        assertNull(gate.admitTransition(0, 2, -1));
        assertEquals(2L, gate.admitTransition(0, 2, 1).sequence);
    }

    @Test public void clockResetIsExplicitAndCannotPermanentlySuppressEvidence() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        assertNotNull(gate.admitTransition(0, 1, 60000));
        ManeuverCardDiagnosticGate.Receipt reset = gate.admitTransition(0, 1, 1);
        assertNotNull(reset); assertTrue(reset.clockReset);
        assertEquals(2L, reset.sequence);
        assertNull(gate.admitTransition(0, 1, 2));
        ManeuverCardDiagnosticGate.Receipt heartbeat = gate.admitTransition(0, 1, 30001);
        assertNotNull(heartbeat); assertFalse(heartbeat.clockReset);
        assertEquals(1, heartbeat.suppressed);
    }

    @Test public void repeatedClockResetPreservesPendingCountsAndOccupiedBudget() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        for (int n = 0; n < 8; n++) assertNotNull(gate.admitTransition(0, n % 2, 60000 + n));
        assertNull(gate.admitTransition(0, 0, 60008));
        assertNull(gate.admitTransition(0, 1, 1));
        assertNull(gate.admitTransition(0, 1, 0));
        assertNull(gate.admitTransition(0, 1, 1999));
        ManeuverCardDiagnosticGate.Receipt summary = gate.admitTransition(0, 1, 2000);
        assertNotNull(summary); assertTrue(summary.clockReset);
        assertEquals(4, summary.suppressed);
        assertEquals(2, summary.suppressedTransitions);
        assertEquals(60008L, summary.firstSuppressedTransitionMs);
        assertEquals(1L, summary.lastSuppressedTransitionMs);
    }

    @Test public void receiptsRemainAtomicAfterLaterAdmissions() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        ManeuverCardDiagnosticGate.Receipt first = gate.admitTransition(0, 1, 0);
        String metadata = first.metadata();
        assertNull(gate.admitTransition(0, 1, 1));
        ManeuverCardDiagnosticGate.Receipt next = gate.admitTransition(0, 2, 2);
        assertEquals(1, next.suppressed);
        assertEquals(0, first.suppressed);
        assertEquals(1L, first.sequence);
        assertEquals(0L, first.observedElapsedMs);
        assertEquals(metadata, first.metadata());
        assertTrue(next.metadata().contains(" sequence=3 transition_sequence=1 observed_elapsed_ms=2"));
        assertTrue(next.metadata().contains(" suppressed=1 suppressed_transitions=0"));
        assertTrue(next.metadata().contains(" clock_reset_since_emit=false"));
    }
}
