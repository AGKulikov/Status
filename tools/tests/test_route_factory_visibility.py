"""CARD-026: map signs are supplemental on each screen, including roundabouts and lanes."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from test_route_factory import CONTEXT, DETAIL_SOURCES, NAV, REPLAY as SDK_FIXTURE, ROOT


REPLAY = r"""
package ru.natro.navigation;

import android.content.Context;
import dezz.status.widget.navigation.StockManeuverCardState;
import org.json.JSONArray;
import org.json.JSONObject;

public final class FactoryVisibilityReplay {
    static final String TURN = "maneuver:7:5:500000:ENTER_ROUNDABOUT";
    static final String NEXT = "maneuver:7:6:500000:ENTER_ROUNDABOUT";

    static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    static void checkScreens(String raw, String distance) {
        for (String dest : new String[]{"hud", "cluster"}) {
            StockManeuverCardState state = StockManeuverCardState.parse(raw, 7, true, dest);
            check(state.hasMain() && state.hasAuxiliary() && state.screenSaver, dest + " lost main card");
            check(state.distance.equals(distance) && state.nextRoad.equals("Первая улица"), dest + " stale data");
            check(state.lanes.size() == 1 && state.lanes.get(0).highlighted.equals("lane_native"), dest + " lanes");
            check(state.signs.get(0).text.equals("М-4") && state.followingSigns.get(0).image.equals("airport"),
                    dest + " signs");
            check(state.auxiliaryText.equals("3-й съезд"), dest + " exit");
        }
    }

    public static void main(String[] args) throws Exception {
        Context context = new Context();
        RouteFactoryCard producer = new RouteFactoryCard();
        NavigatorStatePublisher.RouteTurnFrame turn = new NavigatorStatePublisher.RouteTurnFrame();
        turn.action = "ENTER_ROUNDABOUT";
        NavigatorStatePublisher.LaneGuidanceFrame lane = new NavigatorStatePublisher.LaneGuidanceFrame();
        JSONObject road = new JSONObject().put("kind", "Road").put("text", "М-4").put("bg", -123).put("color", -1);
        JSONObject icon = new JSONObject().put("kind", "Icon").put("image", "airport").put("bg", 0).put("color", -1);
        String supplement = new JSONObject().put("source", "fixed_command").put("sourceAgeMs", 0)
                .put("routeEpoch", 7).put("maneuverIdentity", TURN).put("screenSaver", true).put("visible", true)
                .put("followingSigns", new JSONArray().put(road)).toString();
        long now = 10000;
        for (int meters : new int[]{15000, 801, 800, 799, 25, 20, 19, 0}) {
            String distance = meters == 15000 ? "15 км" : meters + " м";
            String card = producer.update(context, 7, TURN, turn.action, meters, distance, "Первая улица",
                    RouteEvents.circle(TURN, new JSONArray().put(icon)), null, new JSONArray().put(road), lane, turn, supplement, now += 100);
            check((producer.sample != null) == (meters <= 800), "supplemental map boundary");
            check(!new JSONObject(card).optBoolean("routeFactoryHandoff"), "producer requested suppression");
            JSONObject root = new JSONObject().put("schema", 1).put("routeEpoch", 7).put("routeActive", true)
                    .put("maneuverIdentity", TURN).put("maneuverCardJson", card);
            for (String hud : new String[]{"", NEXT, TURN}) for (String cluster : new String[]{"", NEXT, TURN}) {
                String snapshot = ManeuverDestinationVisibility.apply(root.toString(), hud, cluster);
                String raw = new JSONObject(snapshot).getString("maneuverCardJson");
                JSONObject result = new JSONObject(raw);
                check(result.getBoolean("hudVisible") && result.getBoolean("clusterVisible"), "wire suppression");
                checkScreens(raw, distance);
            }
            // Compatibility with a producer still sending destination-specific hide flags.
            checkScreens(new JSONObject(card).put("hudVisible", false).put("clusterVisible", false).toString(),
                    distance);
            String next = root.put("maneuverIdentity", NEXT).toString();
            String stale = new JSONObject(ManeuverDestinationVisibility.apply(next, TURN, TURN))
                    .getString("maneuverCardJson");
            for (String dest : new String[]{"hud", "cluster"}) {
                check(!StockManeuverCardState.parse(stale, 7, true, dest).visible, "earlier turn");
                check(!StockManeuverCardState.parse(card, 8, true, dest).visible, "wrong route");
                check(!StockManeuverCardState.parse(card, 7, false, dest).visible, "route ended");
            }
        }
    }
}
"""


class RouteFactoryVisibilityTest(unittest.TestCase):
    def test_map_readiness_never_suppresses_either_current_card(self):
        jar = os.environ.get("JSON_JAR", "")
        if not Path(jar).is_file():
            raise unittest.SkipTest("Set JSON_JAR to org.json")
        with tempfile.TemporaryDirectory() as tmp:
            d = Path(tmp)
            (d / "Context.java").write_text(CONTEXT)
            (d / "RouteFactoryReplay.java").write_text(SDK_FIXTURE)
            (d / "FactoryVisibilityReplay.java").write_text(REPLAY)
            compiler = ["javac"] if shutil.which("javac") else ["java", "com.sun.tools.javac.Main"]
            subprocess.run([*compiler, "-cp", jar, "-d", d, d / "Context.java", d / "RouteFactoryReplay.java",
                            d / "FactoryVisibilityReplay.java", *DETAIL_SOURCES, NAV / "RouteFactoryCard.java",
                            NAV / "PrimaryTurnSample.java", NAV / "FactoryTurnArtwork.java",
                            NAV / "ManeuverDestinationVisibility.java",
                            ROOT / "app/src/main/java/dezz/status/widget/navigation/StockManeuverCardState.java"],
                           check=True)
            subprocess.run(["java", "-cp", tmp + os.pathsep + jar, "ru.natro.navigation.FactoryVisibilityReplay"],
                           check=True)
