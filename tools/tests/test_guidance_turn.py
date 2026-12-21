"""Replay NaviKit selection against the Navigator 30.3.0 public SDK method signatures."""
from pathlib import Path
import subprocess
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[2]
MOD = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'

SDK = {
    'com.yandex.mapkit.geometry.Point': '''
        public final class Point {
            public final double lat, lon;
            public Point(double lat, double lon) { this.lat = lat; this.lon = lon; }
            public double getLatitude() { return lat; }
            public double getLongitude() { return lon; }
        }
    ''',
    'com.yandex.mapkit.geometry.Geo': '''
        public final class Geo {
            public static double distance(Point a, Point b) {
                return Math.hypot(a.lat - b.lat, a.lon - b.lon) * 111000d;
            }
        }
    ''',
    'com.yandex.mapkit.navigation.RoutePosition': '''
        import com.yandex.mapkit.geometry.Point;
        public interface RoutePosition {
            boolean onRoute(String id);
            Double distanceTo(RoutePosition to);
            Point getPoint();
        }
    ''',
    'com.yandex.navikit.FormatUtils': '''
        public final class FormatUtils {
            public static String metersToString(double meters) {
                if (meters == 0) return null;
                if (meters == 1) throw new UnsatisfiedLinkError();
                if (meters == 2) return "   ";
                return "native " + meters + "\u00a0ед.";
            }
        }
    ''',
}

REPLAY = '''
package ru.natro.navigation;

import com.yandex.mapkit.geometry.Point;
import com.yandex.mapkit.navigation.RoutePosition;
import java.util.Arrays;
import java.util.List;

public class GuidanceTurnReplay {
    static final Point CROSSING = new Point(50, 30);
    static final Point NEAR = new Point(50.00001, 30);
    static final Point FAR = new Point(50.0001, 30);
    static final Point BAD = new Point(Double.NaN, 30);
    static final Position CURSOR = new Position("A", 0, FAR);

    static class Position implements RoutePosition {
        final String route;
        final double meters;
        final Point point;
        Position(String id, double ahead, Point where) {
            route = id;
            meters = ahead;
            point = where;
        }
        public boolean onRoute(String id) { return route.equals(id); }
        public Point getPoint() { return point; }
        public Double distanceTo(RoutePosition to) {
            if (!to.onRoute(route)) return null;
            return ((Position) to).meters - meters;
        }
    }

    static class Entry {
        final Position position;
        Entry(double ahead, Point point) { this("A", ahead, point); }
        Entry(String id, double ahead, Point point) { position = new Position(id, ahead, point); }
        public RoutePosition getPosition() { return position; }
        public Object getAnnotation() { return this; }
    }

    static class Guidance {
        final Point point;
        final double meters;
        Guidance(double ahead, Point where) { meters = ahead; point = where; }
        public String getRouteId() { return "A"; }
        public Guidance route() { return this; }
        public Guidance getNextManeuver() { return this; }
        public double getDistance() { return meters; }
        public Point getPoint() { return point; }
    }

    static GuidanceTurn select(Object guidance, Entry... entries) {
        return GuidanceTurn.select(guidance, CURSOR, Arrays.asList(entries));
    }

    static void expect(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    static void reject(GuidanceTurn turn, String reason) {
        expect(turn.manoeuvre == null && Double.isNaN(turn.meters) && turn.nextMeters == -1
                && turn.otherMeters == -1 && reason.equals(turn.reason),
                "wanted " + reason + ", got " + turn.reason);
    }

    public static void main(String[] args) {
        Entry selected = new Entry(102, NEAR);
        Guidance guidance = new Guidance(100.25, CROSSING);
        switch (args[0]) {
        case "loop":
            Entry passed = new Entry(-1, CROSSING);
            Entry first = new Entry(20, CROSSING);
            Entry wrongRoute = new Entry("B", 101, CROSSING);
            GuidanceTurn turn = select(guidance, passed, first, wrongRoute, selected, selected);
            expect(turn.manoeuvre == selected && turn.meters == 100.25 && turn.reason.equals("matched"),
                    "loop selects the engine's turn and keeps its unrounded distance");
            expect(turn.directedMeters == 102d, "retain directed measurement, never substitute it");
            reject(GuidanceTurn.select(guidance, CURSOR, Arrays.asList(selected), "B"), "route_changed");
            expect(turn.nextMeters == 20 && turn.otherMeters == -1, "only valid rival");
            Entry wrongPoint = new Entry(100, FAR);
            expect(select(guidance, wrongPoint, selected).manoeuvre == selected, "different points");
            reject(select(guidance, wrongPoint), "unmatched");
            reject(select(guidance, first, wrongRoute), "unmatched");
            reject(GuidanceTurn.select(guidance, new Position("B", 0, FAR), Arrays.asList(selected)),
                    "off_route");
            break;
        case "ambiguity":
            Entry alias = new Entry(102, NEAR);
            reject(select(guidance, alias, selected), "ambiguous");
            reject(select(guidance, selected, new Entry(98, CROSSING)), "ambiguous");
            reject(GuidanceTurn.fallback(CURSOR, Arrays.asList(alias, selected), selected), "ambiguous");
            reject(select(guidance, new Entry(100, null), selected), "ambiguous");
            reject(select(guidance, new Entry(100, null), new Entry(103, FAR)), "ambiguous");
            Guidance noPoint = new Guidance(100, null);
            expect(select(noPoint, selected).reason.equals("distance"), "unique engine distance");
            expect(select(guidance, new Entry(102, null)).reason.equals("distance"),
                    "unique annotation distance");
            expect(select(new Guidance(100, NEAR) {
                public Point getPoint() { throw new IllegalStateException(); }
            }, selected).reason.equals("distance"), "optional point failure");
            reject(select(noPoint, alias, selected), "ambiguous");
            break;
        case "invalid":
            reject(select(guidance), "unmatched");
            reject(select(guidance, new Entry(100, BAD)), "invalid");
            reject(select(new Guidance(100, BAD), selected), "invalid");
            reject(select(new Guidance(100, new Point(50, 181)), selected), "invalid");
            reject(select(guidance, new Entry(101, NEAR) {
                public Object getAnnotation() { return null; }
            }), "invalid");
            reject(select(guidance, new Entry(80, FAR), new Entry(101, NEAR) {
                public RoutePosition getPosition() { throw new IllegalStateException(); }
            }), "invalid");
            for (double invalid : new double[] {-1d, Double.NaN, Double.POSITIVE_INFINITY, 3e9}) {
                reject(select(new Guidance(invalid, NEAR), selected), "invalid");
                reject(select(guidance, new Entry(invalid, NEAR)), "unmatched");
            }
            Entry zero = new Entry(0, NEAR);
            expect(select(new Guidance(0, CROSSING), zero).manoeuvre == zero, "zero is valid");
            break;
        case "rivals":
            Entry current = new Entry(104, NEAR);
            Entry before = new Entry(98, FAR);
            Entry after = new Entry(109, FAR);
            List<Entry> list = Arrays.asList(after, new Entry(140, FAR), current, before,
                    new Entry(5, FAR), new Entry("B", 104, NEAR));
            GuidanceTurn choice = GuidanceTurn.select(new Guidance(104, CROSSING), CURSOR, list);
            GuidanceTurn fallback = GuidanceTurn.fallback(CURSOR, list, current);
            expect(fallback.reason.equals("windshield"), "explicit fallback");
            for (GuidanceTurn t : new GuidanceTurn[]{choice, fallback}) {
                expect(t.manoeuvre == current && t.meters == 104, "selected");
                expect(t.nextMeters == 109 && t.otherMeters == 98, "both sides of rounded label");
            }
            expect(select(guidance, selected, selected).nextMeters == -1, "repeated same object");
            break;
        case "missing":
            reject(select(null, selected), "unavailable");
            reject(select(new Object(), selected), "read_error");
            reject(select(new Guidance(100, NEAR) {
                public Guidance getNextManeuver() { return null; }
            }, selected), "absent");
            reject(select(new Guidance(100, NEAR) {
                public Guidance getNextManeuver() { throw new IllegalStateException(); }
            }, selected), "read_error");
            reject(GuidanceTurn.fallback(CURSOR, Arrays.asList(selected), null), "unavailable");
            break;
        case "refresh": {
            // Reproduce a transient zero on one source in the same SDK update.
            // A second, explicit 38m target can replace it. The old filter's 39m
            // estimate, list order and previous target are never inputs.
            Entry left = new Entry(0.3, NEAR), right = new Entry(38.5, FAR);
            int[] calls = {0};
            Guidance transientZero = new Guidance(0, CROSSING) {
                public Guidance getNextManeuver() {
                    return ++calls[0] == 1 ? this : new Guidance(38, FAR);
                }
            };
            List<Entry> latest = Arrays.asList(right);
            int[] reads = {0};
            GuidanceTurn.Reading updated = GuidanceTurn.select(transientZero, CURSOR, "A", true,
                    () -> ++reads[0] == 1 ? Arrays.asList(left) : latest, () -> true);
            expect(updated.turn.manoeuvre == right && updated.turn.meters == 38
                    && calls[0] == 2 && reads[0] == 2 && updated.annotations == latest
                    && updated.turn.nextMeters == -1, "coherent current annotation");
            Guidance confirmed = new Guidance(0, CROSSING);
            GuidanceTurn.Reading stable = GuidanceTurn.select(confirmed, CURSOR, "A", true,
                    () -> Arrays.asList(right, left), () -> true);
            expect(stable.turn.manoeuvre == left && stable.turn.meters == 0, "real zero accepted");
            int[] wrappers = {0,0};
            Entry mutable = new Entry(100, NEAR) {
                public RoutePosition getPosition(){return ++wrappers[0]==1?position:left.position;}
                public Object getAnnotation(){return ++wrappers[1]==1?right:left;}
            };
            GuidanceTurn captured=select(guidance,mutable);
            expect(captured.position==mutable.position && captured.annotation==right
                    && wrappers[0]==1 && wrappers[1]==1, "no second read of a mutable wrapper");
            reject(GuidanceTurn.select(confirmed, CURSOR, "A", true,
                    () -> Arrays.asList(left), () -> false).turn, "route_changed");
            int[] gaps = {0};
            GuidanceTurn.Reading restored = GuidanceTurn.select(guidance, CURSOR, "A", true,
                    () -> ++gaps[0] == 1 ? Arrays.asList(left) : Arrays.asList(selected), () -> true);
            expect(gaps[0] == 2 && restored.turn.manoeuvre == selected, "temporary list gap");
            gaps[0] = 0;
            reject(GuidanceTurn.select(guidance, CURSOR, "A", true,
                    () -> { gaps[0]++; return Arrays.asList(left); }, () -> true).turn, "unmatched");
            expect(gaps[0] == 2, "at most one retry");
            gaps[0] = 0;
            reject(GuidanceTurn.select(guidance, CURSOR, "A", false,
                    () -> { gaps[0]++; return Arrays.asList(left); }, () -> true).turn, "unmatched");
            expect(gaps[0] == 1, "off-route never manufactures progress");
            gaps[0] = 0;
            reject(GuidanceTurn.select(guidance, CURSOR, "A", true,
                    () -> { gaps[0]++; return Arrays.asList(selected, new Entry(102, NEAR)); },
                    () -> true).turn, "ambiguous");
            expect(gaps[0] == 1, "never resolve rivals by list churn");
            int[] routeChecks = {0};
            Guidance sameStatusReroute = new Guidance(0, CROSSING) {
                public String getRouteId() { return ++routeChecks[0] == 3 ? "B" : "A"; }
            };
            reject(GuidanceTurn.select(sameStatusReroute, CURSOR, "A", true,
                    () -> Arrays.asList(left), () -> true).turn, "route_changed");
            reject(GuidanceTurn.select(confirmed, CURSOR, "A", true,
                    () -> null, () -> true).turn, "unmatched");
            reject(GuidanceTurn.select(confirmed, CURSOR, "", false,
                    () -> {throw new AssertionError("inactive route read");}, () -> true).turn, "unavailable");
            reject(GuidanceTurn.select(confirmed, null, "A", false,
                    () -> {throw new AssertionError("missing cursor read");}, () -> true).turn, "unavailable");
            reject(stable.checkedAt(2, 1, 1500).turn, "out_of_order");
            reject(stable.checkedAt(2, 1502, 1500).turn, "out_of_order");
            expect(stable.checkedAt(2, 1501, 1500) == stable, "readback not restamped");
            break;
        }
        case "format":
            expect(GuidanceTurn.displayDistance(125.25).equals("native 125.25\u00a0ед."),
                    "retain native formatting");
            for (double meters : new double[]{-1, 0, 1, 2, Double.NaN, Double.POSITIVE_INFINITY}) {
                expect(GuidanceTurn.displayDistance(meters).isEmpty(), "no invented distance");
            }
            break;
        default: throw new AssertionError(args[0]);
        }
    }
}
'''


class GuidanceTurnTest(unittest.TestCase):
    def test_guidance_selection(self):
        with tempfile.TemporaryDirectory() as work:
            out = Path(work)
            sources = [MOD / 'GuidanceTurn.java', MOD / 'ReflectMethods.java']
            for qualified, declaration in SDK.items():
                package, name = qualified.rsplit('.', 1)
                path = out / (name + '.java')
                path.write_text(f'package {package};\n{declaration}', encoding='utf-8')
                sources.append(path)
            replay = out / 'GuidanceTurnReplay.java'
            replay.write_text(REPLAY, encoding='utf-8')
            subprocess.run(['java', 'com.sun.tools.javac.Main', '-source', '8', '-target', '8',
                            '-Xlint:-options', '-d', out,
                            *sources, replay], check=True, timeout=30)
            for scenario in ['loop', 'ambiguity', 'invalid', 'rivals', 'missing', 'format', 'refresh']:
                with self.subTest(scenario=scenario):
                    subprocess.run(['java', '-cp', out, 'ru.natro.navigation.GuidanceTurnReplay',
                                    scenario], check=True, timeout=10)


if __name__ == '__main__':
    unittest.main()
