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

    @Test public void destinationHandoffIsIndependentAndReleaseNumberIsNotAGate() throws Exception {
        for (String destination : new String[]{"hud", "cluster"}) {
            String other = destination.equals("hud") ? "cluster" : "hud";
            String raw = frame().put("versionCode", Integer.MAX_VALUE)
                    .put(destination + "Visible", false).put(other + "Visible", true).toString();
            assertSame(StockManeuverCardState.HIDDEN, expect(
                    StockManeuverCardState.ParseReason.DESTINATION_HIDDEN, raw, 3, true, destination));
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

    @Test public void hotDrawPollingAndChangingReasonsStayBoundedWithHeartbeat() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        assertEquals(0, gate.admit(0, 1, 0));
        for (int time = 1; time < 2000; time++) assertEquals(-1, gate.admit(0, 1 + time % 2, time));
        assertEquals(1999, gate.admit(0, 2, 2000));
        assertEquals(-1, gate.admit(0, 2, 31999));
        assertEquals(1, gate.admit(0, 2, 32000));
        assertEquals(-1, gate.admit(0, 3, 32001));
        assertEquals(1, gate.admit(0, 3, 34000));
    }

    @Test public void destinationsAndStagesHaveIndependentFixedSlots() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        for (int slot = 0; slot < 9; slot++) assertEquals(0, gate.admit(slot, 1, 1000));
        for (int slot = 0; slot < 9; slot++) assertEquals(-1, gate.admit(slot, 2, 1001));
        assertEquals(-1, gate.admit(-1, 1, 1000));
        assertEquals(-1, gate.admit(9, 1, 1000));
        assertEquals(-1, gate.admit(Integer.MAX_VALUE, 1, 1000));
        for (int slot = 0; slot < 9; slot++) assertEquals(1, gate.admit(slot, 2, 3000));
    }

    @Test public void clockResetCannotPermanentlySuppressEvidence() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        assertEquals(0, gate.admit(0, 1, 60000));
        assertEquals(0, gate.admit(0, 1, 1));
        assertEquals(-1, gate.admit(0, 1, -1));
        assertEquals(-1, gate.admit(0, 1, 2));
        assertEquals(1, gate.admit(0, 1, 30001));
    }
}
