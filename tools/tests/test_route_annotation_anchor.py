"""Replay the released publisher's Windshield turn, lane and identity entry points on a JVM."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
MOD = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'


def declaration(source, prefix):
    start = source.index('    ' + prefix)
    depth = 1
    end = source.index('{', start) + 1
    while depth:
        depth += (source[end] == '{') - (source[end] == '}')
        end += 1
    return source[start:end]


# Compile the production methods and frames verbatim, omitting the unrelated Android services.
MEMBERS = (
    'private List<RouteTurnFrame> readRouteTurns(', 'private static boolean isVisibleRouteTurn(',
    'private LaneState readLanes(', 'private String manoeuvreIdentity(', 'private Object nearest(',
    'private RouteProgressSample readEventRouteProgress(', 'private Object closestPositionOnRoute(',
    'private static final class RouteProgressSample ', 'static final class RouteTurnFrame ',
    'static final class LaneGuidanceFrame ', 'static final class LaneFrame ',
    'private static final class LaneState ', 'private static Object invoke(Object target, String name)',
    'private static Object invoke(Object target, String name,', 'private static Object tryInvoke(',
    'private static List<?> invokeList(', 'private static float normalizeBearing(',
    'private static int nonNegativeInt(', 'private static double number(', 'private static boolean finite(',
    'private static String enumName(', 'private static String text(', 'private static double distance(',
)


def publisher_fixture(source):
    methods = list(MEMBERS)
    if 'private LaneState readLaneEvent(' in source:
        methods.extend(('private LaneState readLaneEvent(', 'private LaneState decodeLane(',
                        'private static List<?> immutableCopy(', 'private static List<?> readOptionalList('))
    anchor = 'private RouteProgressSample readAnnotationRouteProgress('
    if anchor in source:  # Also replay the unmodified 3.8.3 source.
        methods.append(anchor)
    if 'private RouteTurnFrame readRouteTurn(' in source:
        methods.extend(('private RouteTurnFrame readRouteTurn(', 'private RouteTurnFrame currentTurnAnchor('))
    diagnostics = ''
    if 'private String currentAnchorDelta(' in source:
        methods.extend(('private String currentAnchorDelta(', 'private static String anchorDeltaMeters(',
                        'private String routeManoeuvreIdentity(', 'private static double geoDistanceMeters('))
        diagnostics = DELTA_REPLAY
    return '''
package ru.natro.navigation;
import java.lang.reflect.Method;
import java.util.*;
import com.yandex.mapkit.geometry.*;
import com.yandex.mapkit.navigation.RoutePosition;
public final class PublisherReplay {
    private final long routeEpoch = 5;
    private static final int MAX_ROUTE_TURNS = 10, MAX_MAP_LANES = 8;
    private Object activeRoute, windshield, activeRoutePolylineIndex;
    private long activeRoutePolylineIndexEpoch;
    private Object annotationRouteGeometry;
    private int annotationRoutePointCount;
    private Method annotationPointAt;
    private static final long ROUTE_TURN_INTERVAL_MS = 1000;
    private long activeRouteTurnsSampleElapsedMs;
    private List<RouteTurnFrame> activeRouteTurns;
    static class JSONArray { void put(Object x) {} }
    static class JSONObject { JSONObject put(String name, Object x) { return this; } }
''' + '\n'.join(declaration(source, prefix) for prefix in methods) + diagnostics + REPLAY + (
        'class AnchorDeltaReplay { public static void main(String[] args) throws Exception {'
        'new PublisherReplay().verifyDelta(); } }' if diagnostics else '')


DELTA_REPLAY = '''
    void verifyDelta() throws Exception {
        activeRoute = new Route("A", new Polyline(30));
        Windshield screen = new Windshield();
        windshield = screen;
        RoutePosition cursor = new RoutePosition("A", 0, 0, null);
        Point[] generic = {new Point(50, 31.25), new Point(50, 32.25003), new Point(50, 33.25012),
                new Point(50, 34.2504), null, new Point(Double.NaN, 36.25), new Point(50, 361)};
        String[] buckets = {"lt_1", "1_to_5", "5_to_20", "ge_20", "unavailable", "unavailable", "unavailable"};
        screen.events = new ArrayList<>();
        for (int i = 0; i < generic.length; i++) {
            screen.events.add(new Event(new RoutePosition("A", i + 1, .25, generic[i])));
        }
        activeRouteTurns = Collections.emptyList();
        Event first = screen.events.get(0);
        String selected = manoeuvreIdentity("RIGHT", first.position);
        RouteTurnFrame live = currentTurnAnchor(selected, cursor, 10, first);
        expect(live != null && live.longitude == 31.25, "fresh selection before 1s poll");
        expect(currentTurnAnchor(selected, cursor, 10, screen.events.get(1)) == null, "wrong segment");
        expect(currentTurnAnchor(selected.replace("RIGHT", "LEFT"), cursor, 10, first) == null, "wrong action");
        expect(currentTurnAnchor(selected.replace("maneuver:5:", "maneuver:4:"), cursor, 10, first) == null,
               "wrong epoch");
        expect(currentTurnAnchor(selected, cursor, 10, new Event(new RoutePosition("B", 1, .25, generic[0]))) == null,
               "foreign route");
        expect(activeRouteTurns.isEmpty() && activeRouteTurnsSampleElapsedMs == 0, "no cache restamp");
        activeRouteTurns = readRouteTurns(cursor, 10);
        expect(activeRouteTurns.get(0).id.equals(live.id), "stable between immediate and periodic projection");
        activeRouteTurnsSampleElapsedMs = 1000;
        expect(activeRouteTurns.size() == generic.length, "diagnostic failure never suppresses a valid turn");
        for (int i = 0; i < generic.length; i++) {
            String identity = manoeuvreIdentity("RIGHT", screen.events.get(i).position);
            expect(currentAnchorDelta(identity, 1800).equals(buckets[i]), "bucket for selected turn " + i);
        }
        String exact = manoeuvreIdentity("RIGHT", screen.events.get(3).position);
        expect(currentAnchorDelta(exact, 2001).equals("unavailable"), "older than next scheduled read");
        expect(currentAnchorDelta(exact, 900).equals("unavailable"), "clock reversal");
        expect(currentAnchorDelta(exact.replace("RIGHT", "LEFT"), 1200).equals("unavailable"), "different action");
        expect(currentAnchorDelta(exact.replace("maneuver:5:", "maneuver:4:"), 1200).equals("unavailable"), "different epoch");
    }
'''

REPLAY = '''
    public static final class Route {
        final String id;
        final Polyline line;
        Route(String id, Polyline line) { this.id = id; this.line = line; }
        public String getRouteId() { return id; }
        public Polyline getGeometry() { return line; }
    }
    public static final class Event {
        final RoutePosition position;
        Event(RoutePosition position) { this.position = position; }
        public RoutePosition getPosition() { return position; }
        public Event getAnnotation() { return this; }
        public String getAction() { return "RIGHT"; }
        public Event getLaneSign() { return this; }
        public List<Event> getLanes() { return Collections.singletonList(this); }
        public List<String> getDirections() { return Collections.singletonList("RIGHT"); }
        public String getLaneKind() { return "COMMON"; }
        public String getHighlightedDirection() { return "RIGHT"; }
    }
    public static final class Windshield {
        List<Event> events;
        public List<Event> getManoeuvres() { return events; }
        public List<Event> getLaneSigns() { return events; }
    }
    static void expect(boolean ok, String message) { if (!ok) throw new AssertionError(message); }

    void replay(String scenario) throws Exception {
        Route route = new Route("A", new Polyline(30));
        activeRoute = route;
        Windshield screen = new Windshield();
        windshield = screen;
        RoutePosition cursor = new RoutePosition("A", 0, 0, null);
        RoutePosition event = new RoutePosition("A", 1, .25, new Point(50, 31.25));
        boolean unrelated = scenario.equals("unboundIdentity") || scenario.equals("unboundLane");
        if (unrelated) event = new RoutePosition("B", 1, .25, new Point(50, 31.25));
        if (scenario.equals("turnAnchor") || scenario.equals("laneAnchor")) {
            event = new RoutePosition("A", 1, .25, new Point(50, 31.2504));
        }
        if (scenario.equals("malformed")) event = new RoutePosition("A", 1, 1.01, new Point(50, 31.25));
        if (scenario.equals("outOfRange")) event = new RoutePosition("A", 99, 0, new Point(50, 31.25));
        if (scenario.equals("geometryUnavailable")) route = new Route("A", null);
        activeRoute = route;
        screen.events = Collections.singletonList(new Event(event));
        if (scenario.equals("turnAnchor") || scenario.equals("coincident")) {
            RoutePosition next = new RoutePosition("A", 2, .75, event.getPoint());
            screen.events = Arrays.asList(new Event(event), new Event(next));
            List<RouteTurnFrame> turns = readRouteTurns(cursor, 10);
            expect(turns.size() == 2, "both segment identities must remain available");
            expect(turns.get(0).longitude == 31.25, "first turn uses exact route interpolation");
            expect(turns.get(1).longitude == 32.75, "following turn uses its own segment");
            expect(turns.get(1).routeSegmentIndex == 2, "following turn retains its own identity");
        } else if (scenario.equals("unboundIdentity")) {
            expect(!manoeuvreIdentity("RIGHT", event).equals("maneuver:5:1:250000:RIGHT"),
                    "nearby annotation from route B must not impersonate a maneuver on A");
        } else if (scenario.equals("unboundLane") || scenario.equals("laneAnchor")) {
            LaneState lane = readLanes(cursor, route, 10);
            expect(lane.mapFrame != null && lane.distanceMeters == 50, "standalone lanes survive");
            expect(lane.mapFrame.longitude == 31.25, "lane uses its route point when available");
            if (unrelated) {
                expect(lane.mapFrame.routeSegmentIndex < 0 && Double.isNaN(lane.mapFrame.routeSegmentPosition),
                        "geographic nearest on another route cannot be native turn evidence");
            } else {
                expect(lane.mapFrame.routeSegmentIndex == 1 && lane.mapFrame.routeSegmentPosition == .25,
                        "lane coordinate and segment refer to the same route");
            }
        } else if (scenario.equals("malformed")) {
            expect(readRouteTurns(cursor, 10).isEmpty(), "invalid fraction suppresses route anchor");
            expect(readLanes(cursor, route, 10).mapFrame.routeSegmentIndex < 0, "invalid fraction cannot become a lane key");
        } else if (scenario.equals("outOfRange")) {
            expect(readRouteTurns(cursor, 10).isEmpty(), "100 vertices have no segment 99");
            expect(com.yandex.mapkit.geometry.geo.PolylineUtils.projections == 0,
                    "invalid segment never reaches native interpolation");
            expect(readLanes(cursor, route, 10).mapFrame.routeSegmentIndex < 0, "invalid segment cannot become a lane key");
        } else if (scenario.equals("geometryUnavailable")) {
            expect(readRouteTurns(cursor, 10).isEmpty(), "missing geometry cannot certify a turn anchor");
            expect(readLanes(cursor, route, 10).mapFrame.routeSegmentIndex < 0, "missing geometry allows standalone lane only");
            expect(manoeuvreIdentity("RIGHT", event).equals("maneuver:5:1:250000:RIGHT"), "exact owner identity survives unavailable geometry");
        } else if (scenario.equals("compatible")) {
            RouteTurnFrame turn = readRouteTurns(cursor, 10).get(0);
            expect(turn.id.equals("route-turn:5:RIGHT:5000000:3125000:1:0.25"), "coincident native point retains old turn key");
            expect(turn.longitude == 31.25, "coincident geographic coordinate is unchanged");
            expect(manoeuvreIdentity("RIGHT", event).equals("maneuver:5:1:250000:RIGHT"), "exact maneuver identity is unchanged");
        } else throw new AssertionError(scenario);
    }
    public static void main(String[] args) throws Exception { new PublisherReplay().replay(args[0]); }
}
'''

SDK = {
    'com.yandex.mapkit.geometry.Point': '''
        public final double lat, lon, latitude, longitude;
        public Point(double lat, double lon) { latitude = this.lat = lat; longitude = this.lon = lon; }
        public double getLatitude() { return lat; }
        public double getLongitude() { return lon; }
    ''',
    'com.yandex.mapkit.geometry.Polyline': '''
        public final double origin;
        public Polyline(double origin) { this.origin = origin; }
        public java.util.List<Point> getPoints() { return java.util.Collections.nCopies(100, null); }
    ''',
    'com.yandex.mapkit.geometry.PolylinePosition': '''
        public final int index; public final double fraction;
        public PolylinePosition(int index, double fraction) { this.index = index; this.fraction = fraction; }
        public int getSegmentIndex() { return index; }
        public double getSegmentPosition() { return fraction; }
    ''',
    'com.yandex.mapkit.navigation.RoutePosition': '''
        final String id; final PolylinePosition pos; final Point point;
        public RoutePosition(String id, int index, double fraction, Point point) {
            this.id = id; this.pos = new PolylinePosition(index, fraction); this.point = point;
        }
        public Point getPoint() { return point; }
        public PolylinePosition positionOnRoute(String routeId) { return id.equals(routeId) ? pos : null; }
        public double meters = 50;
        public double distanceTo(RoutePosition to) { return to.meters; }
        public double heading() { return 90; }
    ''',
    'com.yandex.mapkit.geometry.geo.PolylineUtils': '''
        public static int projections;
        public static Point pointByPolylinePosition(Polyline line, PolylinePosition pos) {
            projections++;
            return new Point(50, line.origin + pos.index + pos.fraction);
        }
        public static PolylineIndex createPolylineIndex(Polyline line) { return new PolylineIndex(); }
    ''',
    'com.yandex.mapkit.geometry.geo.PolylineIndex': '''
        public enum Priority { CLOSEST_TO_RAW_POINT }
        public PolylinePosition closestPolylinePosition(Point point, Priority priority, double maxDistance) {
            if (point.lat == 50 && point.lon == 31.25) return new PolylinePosition(1, .25);
            return null;
        }
    ''',
}


def compile_replay(out, source, *, harness=None, classpath=None):
    files = []
    for qualified, body in SDK.items():
        package, name = qualified.rsplit('.', 1)
        path = out / (name + '.java')
        path.write_text(f'package {package}; import com.yandex.mapkit.geometry.*; '
                        f'public final class {name} {{\n{body}\n}}')
        files.append(str(path))
    replay = out / 'PublisherReplay.java'
    replay.write_text(harness if harness is not None else publisher_fixture(source))
    dependencies = ['-cp', classpath] if classpath else []
    subprocess.run(['java', 'com.sun.tools.javac.Main', *dependencies, '-d', str(out), *files,
                    str(MOD / 'ReflectMethods.java'), str(replay)], check=True)


class RouteAnnotationAnchorTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory()
        compile_replay(Path(cls.temp.name), (MOD / 'NavigatorStatePublisher.java').read_text())

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def test_current_anchor_delta_diagnostic(self):
        subprocess.run(['java', '-cp', self.temp.name, 'ru.natro.navigation.AnchorDeltaReplay'],
                       check=True, timeout=10)

    def test_publisher_route_annotation_anchors(self):
        for scenario in ['compatible', 'turnAnchor', 'laneAnchor', 'coincident', 'unboundIdentity',
                         'unboundLane', 'malformed', 'outOfRange', 'geometryUnavailable']:
            with self.subTest(scenario=scenario):
                subprocess.run(['java', '-cp', self.temp.name, 'ru.natro.navigation.PublisherReplay',
                                scenario], check=True, timeout=10)


if __name__ == '__main__':
    unittest.main()
