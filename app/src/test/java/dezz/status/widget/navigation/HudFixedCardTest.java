/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** Only the fixed HUD card substitutes the current factory arrow for lane guidance. */
public final class HudFixedCardTest {
    private static final String ARROW = "mapkit_styling_automotive_context_ra_exit_left";

    private static JSONArray lanes(int count) throws Exception {
        JSONArray result = new JSONArray();
        for (int i = 0; i < count; i++) {
            result.put(new JSONObject().put("secondary", new JSONArray())
                    .put("highlighted", "lane_left45_large").put("width", 36).put("height", 40)
                    .put("left", i == 0 ? 0 : -8).put("right", 0));
        }
        return result;
    }

    private static JSONObject frame(int count) throws Exception {
        return new JSONObject().put("schema", 1).put("visible", true).put("routeEpoch", 2)
                .put("package", "ru.yandex.yandexnavi").put("source", "route_factory")
                .put("generation", 3).put("revision", 11).put("screenSaver", true)
                .put("main", new JSONObject().put("image", ARROW).put("imageVisible", count == 0)
                        .put("distance", "87 м").put("nextRoad", "Садовая ул.").put("lanes", lanes(count)))
                .put("auxiliary", new JSONObject());
    }

    private static StockManeuverCardState parse(JSONObject frame) {
        return StockManeuverCardState.parse(frame.toString(), 2, true, "hud");
    }

    @Test public void sameTurnKeepsItsArrowWhenLanesAppearChangeAndClear() throws Exception {
        int step = 0;
        for (int count : new int[]{0, 3, 4, 0}) {
            JSONObject command = frame(count).put("revision", 11 + step);
            String distance = (109 - step * 22) + " м";
            command.getJSONObject("main").put("distance", distance);
            StockManeuverCardState original = parse(command);
            StockManeuverCardState hud = original.forHudCard();
            assertSame(hud, hud.forHudCard());
            assertTrue(hud.hasMain());
            assertTrue(hud.imageVisible);
            assertEquals(ARROW, hud.image);
            assertTrue(hud.lanes.isEmpty());
            assertEquals(distance, hud.distance);
            assertEquals("Садовая ул.", hud.nextRoad);
            assertEquals(3, hud.generation);
            assertEquals(11 + step, hud.revision);
            assertTrue(hud.screenSaver);
            assertTrue(original.hasMain());
            assertEquals(count, original.lanes.size());
            assertEquals(count == 0, original.imageVisible);
            StockManeuverCardState cluster = StockManeuverCardState.parse(
                    command.toString(), 2, true, "cluster");
            assertEquals(count, cluster.lanes.size());
            assertEquals(count == 0, cluster.imageVisible);
            step++;
        }
    }

    @Test public void laneOnlyRowDisappearsWithoutAlteringTheSharedCommand() throws Exception {
        for (String prefix : new String[]{"Затем", "Далее"}) {
            JSONObject command = frame(0).put("auxiliary", new JSONObject()
                    .put("kind", "NEXT_UPCOMING_LANES").put("prefix", prefix).put("lanes", lanes(2)));
            StockManeuverCardState original = parse(command);
            StockManeuverCardState hud = original.forHudCard();
            assertTrue(hud.hasMain());
            assertFalse(hud.hasAuxiliary());
            assertTrue(hud.auxiliaryLanes.isEmpty());
            assertEquals("", hud.displayAuxiliaryText);
            assertTrue(original.hasAuxiliary());
            assertEquals(prefix, original.auxiliaryText);
            assertEquals(2, original.auxiliaryLanes.size());
            StockManeuverCardState cluster = StockManeuverCardState.parse(
                    command.toString(), 2, true, "cluster");
            assertTrue(cluster.hasAuxiliary());
            assertEquals(2, cluster.auxiliaryLanes.size());
        }
    }

    @Test public void nextManeuverNumbersAndBothSignRowsSurvive() throws Exception {
        JSONArray signs = new JSONArray().put(new JSONObject().put("kind", "Road").put("text", "М-4")
                .put("bg", -1).put("color", -1));
        JSONArray following = new JSONArray().put(new JSONObject().put("kind", "Exit").put("text", "8")
                .put("bg", -1).put("color", -1));
        for (String kind : new String[]{"NEXT_UPCOMING_MANEUVER", "EXIT_NUMBER", "TURN_NUMBER"}) {
            boolean next = kind.equals("NEXT_UPCOMING_MANEUVER");
            String text = next ? "30 м" : "2-й";
            JSONObject aux = new JSONObject().put("kind", kind).put("text", text);
            if (next) aux.put("prefix", "Затем").put("image", "context_ra_turn_right");
            StockManeuverCardState hud = parse(frame(3).put("auxiliary", aux)
                    .put("signs", signs).put("followingSigns", following)).forHudCard();
            assertTrue(hud.hasAuxiliary());
            assertEquals(kind, hud.auxiliaryKind);
            assertEquals(text, hud.displayAuxiliaryText);
            assertEquals(next ? "context_ra_turn_right" : "", hud.auxiliaryImage);
            assertEquals("М-4", hud.signs.get(0).text);
            assertEquals("8", hud.followingSigns.get(0).text);
        }
    }

    @Test public void suppressedOrAbsentArrowNeverGetsGuessedFromLanes() throws Exception {
        for (String source : new String[]{"fixed_command", "route_balloon", "", "route_factory"}) {
            JSONObject command = frame(2).put("source", source);
            if (source.equals("route_factory")) command.getJSONObject("main").remove("image");
            StockManeuverCardState original = parse(command);
            StockManeuverCardState hud = original.forHudCard();
            assertTrue(original.hasMain());
            assertFalse(hud.imageVisible);
            assertTrue(hud.image.isEmpty());
            assertTrue(hud.lanes.isEmpty());
            assertEquals("87 м", hud.distance);
            assertTrue(hud.hasMain());
            assertSame(hud, hud.forHudCard());
        }
    }

    @Test public void noEmptyMainRowWhenOnlyLanesAreAvailable() throws Exception {
        JSONObject command = frame(2);
        command.getJSONObject("main").put("image", "").put("distance", "").put("nextRoad", "");
        StockManeuverCardState original = parse(command);
        assertTrue(original.hasMain());
        assertFalse(original.forHudCard().hasMain());
    }

    @Test public void projectionNeverRevivesHiddenInvalidOrLegacyData() throws Exception {
        JSONObject invalid = frame(2);
        invalid.getJSONObject("main").getJSONArray("lanes").getJSONObject(0).put("width", 0);
        for (JSONObject command : new JSONObject[]{invalid, frame(2).put("visible", false),
                frame(2).put("routeEpoch", 3)}) {
            assertSame(StockManeuverCardState.HIDDEN, parse(command).forHudCard());
        }
        assertSame(StockManeuverCardState.LEGACY, StockManeuverCardState.parse("", 2, true).forHudCard());
    }
}
