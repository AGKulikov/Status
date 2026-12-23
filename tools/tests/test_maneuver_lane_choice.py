"""Run the production lane reader, turn selector and route card with one shared SDK snapshot."""
from pathlib import Path
import os
import subprocess
import tempfile
import unittest

if __package__:
    from .test_route_annotation_anchor import MOD, SDK, declaration, publisher_fixture
    from .test_route_factory import CONTEXT, DETAIL_SOURCES, REPLAY, ROOT
else:
    from test_route_annotation_anchor import MOD, SDK, declaration, publisher_fixture
    from test_route_factory import CONTEXT, DETAIL_SOURCES, REPLAY, ROOT


CASES = r"""
    Event sign(String route, int segment, double fraction, int meters) {
        RoutePosition p = new RoutePosition(route, segment, fraction, new Point(50, 32));
        p.meters = meters;
        return new Event(p);
    }
    void checkLane(Event target, Event standalone, Event wanted, String why, long age, Event... events)
            throws Exception {
        routeEpoch = 5;
        RoutePosition cursor = new RoutePosition("A", 0, 0, null);
        Windshield screen = new Windshield();
        windshield = screen;
        screen.events = new ArrayList<>(Arrays.asList(events));
        LaneState state = readLanes(cursor, activeRoute, 0);
        screen.events.clear(); // the SDK may update its list during the same snapshot
        expect((state.mapFrame == null ? null : state.mapFrame.laneSign) == standalone, "nearest");
        String identity = manoeuvreIdentity("RIGHT", target.position);
        RouteTurnFrame anchor = currentTurnAnchor(identity, cursor, 0, target);
        expect(anchor != null, "invalid test target");
        TurnLane choice = laneForTurn(state, anchor, cursor, 2000, 2000+age, 0);
        expect(why.equals(choice.reason), why+" actual="+choice.reason);
        expect((choice.frame == null ? null : choice.frame.laneSign) == wanted, "selected sign");
        RouteFactoryCard card = new RouteFactoryCard();
        String raw = card.update(new android.content.Context(), routeEpoch, identity, "RIGHT", 300,
                "300 м","",RouteCardDetails.EMPTY,null,new org.json.JSONArray(),choice.frame,anchor,"",2100);
        expect((wanted == null ? "map" : "map_lanes").equals(card.status), "incorrect variant "+card.status);
        expect(RouteBalloonFactory.received == wanted, "wrong native object reached balloon");
        for (String destination : new String[]{"hud", "cluster"}) {
            dezz.status.widget.navigation.StockManeuverCardState fixed =
                    dezz.status.widget.navigation.StockManeuverCardState.parse(raw, routeEpoch, true, destination);
            expect(fixed.hasMain() && fixed.distance.equals("300 м"), "fixed card "+destination);
        }
        expect(card.sample != null && identity.equals(card.sample.maneuverIdentity()), "wrong turn");
        expect(new org.json.JSONObject(raw).getJSONObject("main").getJSONArray("lanes").length()
                == (wanted == null ? 0 : 1), "wrong IPC");
        expect(state.standalone().events.isEmpty() && state.standalone().mapFrame == state.mapFrame,
                "do not retain other events on map-only frames");
        routeEpoch++;
        expect(laneForTurn(state, anchor, cursor, 2000, 2001, 0).frame == null, "old epoch");
    }
    void lanesReplay() throws Exception {
        activeRoute = new Route("A", new Polyline(30));
        Event near = sign("A", 2, .5, 40), far = sign("A", 5, .5, 300);
        checkLane(far, far, far, "nearest", 0, far);
        checkLane(far, near, far, "other", 15, near, far);
        checkLane(far, near, far, "other", 1499, far, near);
        checkLane(far, near, null, "stale", 1500, near, far);
        checkLane(far, near, null, "stale", -1, near, far);
        checkLane(far, near, null, "unmatched", 0, near);
        checkLane(far, null, null, "none", 0);
        checkLane(far, near, null, "ambiguous", 0, near, far, sign("A", 5, .5, 300));
        checkLane(far, near, null, "unmatched", 0, near, sign("B", 5, .5, 300));
        checkLane(far, near, null, "unmatched", 0, near, sign("A", 4, .5, 300));
        checkLane(far, near, null, "unmatched", 0, near, sign("A", 5, .500002, 300));
        checkLane(far, near, far, "other", 0, null, near, far);
        Event passed = sign("A", 2, .5, -4);
        checkLane(far, passed, far, "other", 0, passed, far);
        checkLane(far, far, far, "nearest", 0, sign("A", 2, .5, -6), far);
        Event vertex = sign("A", 6, 0, 300), previous = sign("A", 5, 1, 300);
        checkLane(previous, near, vertex, "other", 0, near, vertex);
        checkLane(vertex, previous, previous, "nearest", 0, previous);
        checkLane(previous, near, null, "ambiguous", 0, near, previous, vertex);
        checkLane(previous, near, null, "unmatched", 0, near, sign("A", 6, .0000001, 300));
        RouteTurnFrame wrong = new RouteTurnFrame("id","RIGHT",50,37,0,5,1);
        ((Windshield)windshield).events = Arrays.asList(vertex);
        RoutePosition cursor = new RoutePosition("A",0,0,null);
        LaneState state = readLanes(cursor, activeRoute, 0);
        expect(laneForTurn(state, wrong, cursor, 500, 520, 0).frame == null, "vertex coordinates");
    }
    public static void main(String[] args) throws Exception { new NavigatorStatePublisher().lanesReplay(); }
"""


class ManeuverLaneChoiceTest(unittest.TestCase):
    def test_lane_choice_and_factory(self):
        jar = os.environ.get("JSON_JAR", "")
        if not Path(jar).is_file():
            self.skipTest("Set JSON_JAR to the org.json dependency")
        src = (MOD / "NavigatorStatePublisher.java").read_text()
        self.assertIn("laneForTurn(lanes, anchor, cursor, activeLaneSampleElapsedMs", src)
        self.assertIn("activeLaneState = onRoute ? readLanes(", src)
        self.assertIn("activeLaneState = activeLaneState.standalone();", src)
        body = publisher_fixture(src).split("    public static void main(")[0]
        body = body.replace("PublisherReplay", "NavigatorStatePublisher").replace(
            "private final long routeEpoch", "private long routeEpoch")
        body += declaration(src, "private static final class TurnLane ") + "\n"
        body += declaration(src, "private TurnLane laneForTurn(") + "\n" + CASES + "}\n"
        stubs = REPLAY[REPLAY.index("class StockTurnTextures"):REPLAY.index("class RouteEvents")]
        stubs = stubs.replace("static boolean fail;", "static boolean fail; static Object received;")
        stubs = stubs.replace("if(fail)throw", "received=l; if(fail)throw")
        body = body.replace("import java.util.*;", "import java.util.*; import org.json.*; import android.content.Context;")
        with tempfile.TemporaryDirectory() as tmp:
            d = Path(tmp)
            (d / "NavigatorStatePublisher.java").write_text(body + stubs)
            (d / "Context.java").write_text(CONTEXT)
            for name, fixture in SDK.items():
                pkg, cls = name.rsplit(".", 1)
                (d / (cls + ".java")).write_text(
                    f"package {pkg}; import com.yandex.mapkit.geometry.*; public final class {cls} {{\n{fixture}\n}}")
            subprocess.run(["java", "com.sun.tools.javac.Main", "-source", "8", "-target", "8",
                            "-Xlint:-options", "-cp", jar, "-d", tmp,
                            *d.glob("*.java"), *DETAIL_SOURCES, MOD/"RouteFactoryCard.java",
                            MOD/"PrimaryTurnSample.java", MOD/"FactoryTurnArtwork.java",
                            ROOT/"app/src/main/java/dezz/status/widget/navigation/StockManeuverCardState.java"],
                           check=True)
            subprocess.run(["java", "-cp", tmp+os.pathsep+jar, "ru.natro.navigation.NavigatorStatePublisher"],
                           check=True, timeout=10)


if __name__ == "__main__":
    unittest.main()
