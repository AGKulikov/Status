/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;
import static org.junit.Assert.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import dezz.status.widget.hud.HudElementType;
import dezz.status.widget.hud.HudNavigationState;

public final class StockManeuverCardStateTest {
    static JSONObject frame() throws Exception {
        return new JSONObject().put("schema", 1).put("routeEpoch", 3).put("visible", true)
                .put("package", "ru.yandex.yandexnavi").put("versionCode", 739564630)
                .put("generation", 5).put("revision", 11)
                .put("main", new JSONObject().put("image", "context_ra_turn_right")
                        .put("imageVisible", true).put("distance", "600").put("unit", "м")
                        .put("nextRoad", "Еринское ш."))
                .put("auxiliary", new JSONObject());
    }
    private StockManeuverCardState parse(JSONObject source) { return StockManeuverCardState.parse(source.toString(), 3, true); }
    @Test public void releaseNumberNeverGatesValidNativeCommandFrames() throws Exception {
        for (long version : new long[]{1L,739564630L,739564631L,739564632L,739564633L,739564640L,739564641L,2147483647L})
            assertTrue(parse(frame().put("versionCode", version)).hasMain());
        JSONObject withoutVersion=frame();withoutVersion.remove("versionCode");
        assertTrue(parse(withoutVersion).hasMain());
    }

    @Test public void originalResourceAndExactDistanceSurvive() throws Exception {
        StockManeuverCardState state = parse(frame());
        assertTrue(state.hasMain()); assertEquals("context_ra_turn_right", state.image);
        assertEquals("600 м", state.distance); assertEquals("Еринское ш.", state.nextRoad);
    }
    @Test public void legacyDestinationHandoffsCannotHideTheCurrentFixedCard() throws Exception {
        for (boolean hud : new boolean[]{false, true}) for (boolean cluster : new boolean[]{false, true}) {
            String raw = frame().put("hudVisible", hud).put("clusterVisible", cluster).toString();
            assertTrue(StockManeuverCardState.parse(raw, 3, true, "hud").hasMain());
            assertTrue(StockManeuverCardState.parse(raw, 3, true, "cluster").hasMain());
        }
        assertTrue(StockManeuverCardState.parse(frame().toString(), 3, true, "hud").hasMain());
        assertFalse(StockManeuverCardState.parse(frame().toString(), 4, true, "hud").hasMain());
        assertFalse(StockManeuverCardState.parse(frame().toString(), 3, false, "cluster").hasMain());
    }
    @Test public void repeatedDestinationReadinessKeepsFreshFixedCardUntilItsSourceEnds() throws Exception {
        for (String destination : new String[]{"hud", "cluster"}) {
            for (boolean primaryVisible : new boolean[]{false, true}) {
                for (int step = 0; step < 20; step++) {
                    JSONObject source = frame().put("primaryVisible", primaryVisible)
                            .put("hudVisible", step % 2 == 0).put("clusterVisible", step % 3 == 0);
                    source.getJSONObject("main").put("distance", Integer.toString(600 - 10 * step));
                    StockManeuverCardState state = StockManeuverCardState.parse(source.toString(), 3, true, destination);
                    assertTrue(state.hasMain());
                    assertEquals((600 - 10 * step) + " м", state.distance);
                    assertEquals("context_ra_turn_right", state.image);
                }
                JSONObject ended = frame().put("primaryVisible", primaryVisible)
                        .put("hudVisible", false).put("clusterVisible", false).put("visible", false);
                assertFalse(StockManeuverCardState.parse(ended.toString(), 3, true, destination).hasMain());
                ended.put("visible", true).put("routeEpoch", 4);
                assertFalse(StockManeuverCardState.parse(ended.toString(), 3, true, destination).hasMain());
            }
        }
    }
    @Test public void hiddenUnknownAndWrongEpochNeverBecomeLegacy() throws Exception {
        for (JSONObject value : new JSONObject[]{frame().put("visible", false), frame().put("routeEpoch", 4),
                frame().put("schema", 2), frame().put("generation", 0), frame().put("revision", 0), frame().put("package", "other")}) {
            assertTrue(parse(value).enabled); assertFalse(parse(value).hasMain());
        }
        assertFalse(StockManeuverCardState.parse(frame().toString(), 3, false).visible);
        assertTrue(StockManeuverCardState.parse("broken", 3, true).enabled);
        assertFalse(StockManeuverCardState.parse("", 3, true).enabled);
    }
    @Test public void callbackFrameIsImmutableAndDoesNotInventMissingRows() throws Exception {
        JSONObject frame = frame(); StockManeuverCardState before = parse(frame);
        frame.getJSONObject("main").put("image", "context_ra_turn_left").put("nextRoad", "");
        StockManeuverCardState after = parse(frame);
        assertEquals("context_ra_turn_right", before.image); assertEquals("", after.nextRoad);
        assertFalse(after.hasAuxiliary()); assertTrue(after.signs.isEmpty());
    }
    @Test public void layersMasksAndOriginalContainerOverlapArePreserved() throws Exception {
        JSONObject frame = frame();
        frame.getJSONObject("main").put("imageVisible", false).put("lanes", new JSONArray().put(
                new JSONObject().put("secondary", new JSONArray().put("lane_secondary"))
                        .put("highlighted", "lane_highlight").put("kind", "lane_bus")
                        .put("crop", "lane_crop").put("width", 32).put("height", 48)
                        .put("left", -4).put("right", 8)));
        StockManeuverCardState state = parse(frame);
        assertTrue(state.hasMain()); assertFalse(state.imageVisible);
        assertEquals("lane_crop", state.lanes.get(0).crop); assertEquals(-4, state.lanes.get(0).left);
        assertEquals(8, state.lanes.get(0).right);
        try { state.lanes.clear(); fail(); } catch (UnsupportedOperationException expected) {}
    }
    @Test public void followingLanePrefixIsOwnedByTheSameAuxiliaryFrame() throws Exception {
        JSONObject frame = frame();
        frame.put("auxiliary", new JSONObject().put("kind", "NEXT_UPCOMING_LANES")
                .put("prefix", "Далее").put("lanes", new JSONArray().put(new JSONObject()
                        .put("secondary", new JSONArray()).put("highlighted", "lane_highlight")
                        .put("width", 32).put("height", 48).put("left", 0).put("right", 0))));
        StockManeuverCardState before = parse(frame);
        assertEquals("Далее", before.auxiliaryText);
        assertEquals(1, before.auxiliaryLanes.size());
        frame.put("auxiliary", new JSONObject());
        StockManeuverCardState cleared = parse(frame);
        assertEquals("", cleared.auxiliaryText);
        assertTrue(cleared.auxiliaryLanes.isEmpty());
        assertFalse(cleared.hasAuxiliary());
        assertEquals("Далее", before.auxiliaryText);
    }
    @Test public void oversizeAndMalformedResourcesHideWholeCard() throws Exception {
        JSONObject frame = frame(); frame.getJSONObject("main").put("image", "../other");
        assertFalse(parse(frame).visible);
        frame = frame(); JSONArray signs = new JSONArray();
        for (int i = 0; i < 17; i++) signs.put(new JSONObject().put("kind", "Road")
                .put("text", "M2").put("bg", -1).put("color", -1));
        assertFalse(parse(frame.put("signs", signs)).visible);
    }
    @Test public void commandSnapshotRoundTripDrivesHudWithoutBitmapAndHidesAtomically() throws Exception {
        JSONObject root = new JSONObject().put("schema", 1).put("sequence", 1)
                .put("routeEpoch", 3).put("routeActive", true).put("sourceTimestampMs", 1000)
                .put("maneuverType", "LEFT").put("maneuverDistanceMeters", 12)
                .put("maneuverTitle", "stale semantic title").put("maneuverCardJson", frame().toString());
        NavigationSnapshotV2 snapshot = NavigationSnapshotV2.fromJson(root.toString());
        assertEquals(snapshot.maneuverCardJson, NavigationSnapshotV2.fromJson(snapshot.toJson().toString()).maneuverCardJson);
        HudNavigationState state = HudNavigationState.fromBridge(snapshot, null);
        assertTrue(state.hasDataFor(HudElementType.NAV_COMBINED)); assertNull(state.maneuverImage);
        assertEquals("600 м", state.turnDistance);
        root.put("maneuverCardJson", frame().put("visible", false).toString());
        state = HudNavigationState.fromBridge(NavigationSnapshotV2.fromJson(root.toString()), null, state);
        assertFalse(state.hasDataFor(HudElementType.NAV_COMBINED)); assertEquals("", state.turnDistance);
    }

    @Test public void blankRowsDoNotDisplaceTheOtherPartsOfAnInstruction() throws Exception {
        String formatted = "\u200eМ-4\u00a0Дон";
        for (String invisible : new String[]{"", "  ", "\u00a0", "\u202f", "\u200b\u200e\ufeff"}) {
            JSONObject card = frame();
            card.getJSONObject("main").put("nextRoad", invisible);
            card.put("auxiliary", new JSONObject().put("kind", "NEXT_UPCOMING_MANEUVER")
                    .put("prefix", "Затем").put("text", invisible));
            card.put("signs", new JSONArray()
                    .put(new JSONObject().put("kind", "Road").put("text", "М5").put("bg", -2).put("color", -1))
                    .put(new JSONObject().put("kind", "Toponym").put("text", invisible).put("bg", -2).put("color", -1))
                    .put(new JSONObject().put("kind", "Toponym").put("text", formatted).put("bg", -3).put("color", -2)));
            StockManeuverCardState result = parse(card);
            assertTrue(result.hasMain());
            assertTrue(result.nextRoad.isEmpty());
            assertFalse(result.hasAuxiliary());
            assertEquals(2, result.signs.size());
            assertEquals("М5", result.signs.get(0).text);
            assertEquals(formatted, result.forHudCard().signs.get(1).text);
            assertEquals(-3, result.signs.get(1).background);
            assertEquals(-2, result.signs.get(1).color);
        }
    }
}
