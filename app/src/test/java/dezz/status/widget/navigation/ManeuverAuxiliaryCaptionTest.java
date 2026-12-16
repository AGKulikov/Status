/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.*;

public final class ManeuverAuxiliaryCaptionTest {
    private static StockManeuverCardState parse(JSONObject auxiliary, String destination) throws Exception {
        JSONObject frame = new JSONObject().put("schema", 1).put("routeEpoch", 5)
                .put("package", "ru.yandex.yandexnavi").put("visible", true)
                .put("generation", 1).put("revision", 2)
                .put("main", new JSONObject().put("imageVisible", true).put("image", "turn_left")
                        .put("distance", "150").put("unit", "м").put("nextRoad", "Затем налево"))
                .put("auxiliary", auxiliary);
        StockManeuverCardState state = StockManeuverCardState.parse(frame.toString(), 5, true, destination);
        assertTrue(state.hasMain());
        assertEquals("150 м", state.distance);
        assertEquals("Затем налево", state.nextRoad);
        return state;
    }

    @Test public void bothDisplaysKeepTheNextArrowAndDistanceWithoutThen() throws Exception {
        JSONObject auxiliary = new JSONObject().put("kind", "NEXT_UPCOMING_MANEUVER")
                .put("image", "next_left").put("prefix", "затем").put("text", "20 м");
        for (String target : new String[]{"hud", "cluster"}) {
            StockManeuverCardState state = parse(auxiliary, target);
            assertTrue(state.hasAuxiliary());
            assertEquals("затем 20 м", state.auxiliaryText);
            assertEquals("20 м", state.displayAuxiliaryText);
            assertEquals("next_left", state.auxiliaryImage);
        }
    }

    @Test public void lanesUseTheWholeRowAndAPrefixAloneReservesNoRow() throws Exception {
        JSONObject auxiliary = new JSONObject().put("kind", "NEXT_UPCOMING_LANES")
                .put("prefix", "Затем");
        JSONArray lanes = new JSONArray().put(new JSONObject().put("secondary", new JSONArray())
                .put("highlighted", "native_lane").put("width", 30).put("height", 46)
                .put("left", 0).put("right", 0));
        for (String target : new String[]{"hud", "cluster"}) {
            assertFalse(parse(auxiliary, target).hasAuxiliary());
            StockManeuverCardState state = parse(auxiliary.put("lanes", lanes), target);
            assertTrue(state.hasAuxiliary());
            assertEquals("", state.displayAuxiliaryText);
            assertEquals("native_lane", state.auxiliaryLanes.get(0).highlighted);
            auxiliary.remove("lanes");
        }
    }

    @Test public void annotationsNumbersAndUnrelatedWordsArePreserved() throws Exception {
        for (String kind : new String[]{"EXIT_NUMBER", "TURN_NUMBER"}) {
            JSONObject numbered = new JSONObject().put("kind", kind).put("text", "3-й съезд");
            assertEquals("3-й съезд", parse(numbered, "hud").displayAuxiliaryText);
            assertEquals("Затем 3-й съезд", parse(numbered.put("prefix", "Затем"), "cluster")
                    .displayAuxiliaryText);
        }
        for (String label : new String[]{"Далее 80 м", "Затемнение", "Налево, затем направо"}) {
            JSONObject other = new JSONObject().put("kind", "NEXT_UPCOMING_MANEUVER").put("text", label);
            assertEquals(label, parse(other, "hud").displayAuxiliaryText);
        }
    }

    @Test public void legacyDistanceHasNoOrphanSeparatorAndInlineTextKeepsItsMeaning() {
        assertEquals("20 м", StockManeuverCardState.legacyAuxiliaryText("NEXT_MANEUVER", "Затем", "20 м"));
        assertEquals("налево · 500 м", StockManeuverCardState.legacyAuxiliaryText(
                "NEXT_MANEUVER", "ЗАТЕМ:\u00a0налево", "500 м"));
        assertEquals("1,2 км", StockManeuverCardState.legacyAuxiliaryText(
                "NEXT_UPCOMING_MANEUVER", "Затем ·\u202f1,2 км", ""));
        assertEquals("", StockManeuverCardState.legacyAuxiliaryText("NEXT_UPCOMING_LANES", "затем", ""));
    }
}
