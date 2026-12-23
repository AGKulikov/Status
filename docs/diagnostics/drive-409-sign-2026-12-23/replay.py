"""Reproduce lane selection in the 4.0.9 sources with synthetic route events, no Android device."""
import os
from pathlib import Path
import runpy
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[3]
SOURCE = "b6f4bc29057ba7919657817f0e427576a79aaac2"
NAV = Path("navigator-mod/src/main/java/ru/natro/navigation")
WIDGET = Path("app/src/main/java/dezz/status/widget/navigation/StockManeuverCardState.java")
FIXTURE = Path("tools/tests/test_route_factory.py")


def pinned(path):
    return subprocess.check_output(["git", "show", f"{SOURCE}:{path}"], cwd=ROOT).decode()


POSITION = """package com.yandex.mapkit.navigation;
public class RoutePosition {
    public final int meters, index;
    public final double fraction;
    public RoutePosition(int m, int i, double f) {meters=m; index=i; fraction=f;}
    public double distanceTo(RoutePosition p) {return p.meters-meters;}
    public double getLatitude() {return 1;}
    public double getLongitude() {return 2;}
    public double heading() {return 0;}
}
"""

EVENTS = """
    // Fake MapKit coordinates, route projection and lane events.
    static class RouteProgressSample {
        boolean valid=true;
        RoutePosition currentPoint;
        int segmentIndex;
        double segmentPosition;
    }
    static RouteProgressSample readAnnotationRouteProgress(Object route, Object pos, boolean flag) {
        RouteProgressSample a=new RouteProgressSample();
        a.currentPoint=(RoutePosition)pos;
        a.segmentIndex=a.currentPoint.index;
        a.segmentPosition=a.currentPoint.fraction;
        return a;
    }
    static class Event {
        final RoutePosition pos;
        Event(int m,int index,double fraction){pos=new RoutePosition(m,index,fraction);}
        public RoutePosition getPosition(){return pos;}
        public Object getLaneSign(){return this;}
        public List<?> getLanes(){return Collections.singletonList(this);}
        public List<?> getDirections(){return Collections.singletonList("LEFT");}
        public String getLaneKind(){return "COMMON";}
        public String getHighlightedDirection(){return "LEFT";}
    }
    List<Event> signs;
    Object windshield=this;
    public List<Event> getLaneSigns(){return signs;}
    LaneGuidanceFrame select(Event... events) throws Exception {
        signs=Arrays.asList(events);
        return readLanes(new RoutePosition(0,0,0),new Object(),0).mapFrame;
    }
"""

TEST = """
public class RouteFactoryReplay {
    static final NavigatorStatePublisher publisher=new NavigatorStatePublisher();
    static final Event far=new Event(300,5,.5), near=new Event(40,2,.5);
    static void check(String name, Event selected, Event attached, double fraction, Event... all)
            throws Exception {
        NavigatorStatePublisher.LaneGuidanceFrame frame=publisher.select(all);
        if ((frame==null?null:frame.laneSign)!=selected) throw new AssertionError("nearest "+name);
        NavigatorStatePublisher.RouteTurnFrame turn=new NavigatorStatePublisher.RouteTurnFrame();
        turn.action="LEFT";
        turn.routeSegmentPosition=fraction;
        String key="maneuver:7:5:"+Math.round(fraction*1e6)+":LEFT";
        RouteFactoryCard card=new RouteFactoryCard();
        RouteBalloonFactory.received=new Object();
        String raw=card.update(new Context(),7,key,"LEFT",300,"300 м","",RouteCardDetails.EMPTY,
                null,new JSONArray(),frame,turn,"",100);
        int count=new JSONObject(raw).getJSONObject("main").getJSONArray("lanes").length();
        String expected=attached==null?"map":"map_lanes";
        if(card.sample==null || !expected.equals(card.status) || RouteBalloonFactory.received!=attached
                || count!=(attached==null?0:1) || !card.sample.maneuverIdentity().equals(key))
            throw new AssertionError(name+" "+card.status);
        System.out.println(name+" -> nearest="+(selected==null?"none":selected.pos.meters)
                +", factory="+card.status+", lanes="+count);
    }
    public static void main(String[] args) throws Exception {
        check("far",far,far,.5,far);
        check("near+far",near,null,.5,near,far);
        check("far+near",near,null,.5,far,near);
        check("near",near,null,.5,near);
        check("empty",null,null,.5);
        Event passed=new Event(-4,1,.25);
        check("passed4+far",passed,null,.5,passed,far);
        check("passed6+far",far,far,.5,new Event(-6,1,.25),far);
        Event vertex=new Event(300,6,0);
        check("vertex",vertex,null,1,vertex);
        Event other=new Event(300,4,.5);
        check("same_distance_other_segment",other,null,.5,other);
    }
}
"""


def run(d, jar):
    def put(path, body):
        dest = d / path
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_text(body, encoding="utf-8")
        return dest

    fixture = runpy.run_path(str(put(FIXTURE, pinned(FIXTURE))))
    src = pinned(NAV / "NavigatorStatePublisher.java")
    # Inclusive line ranges of the release. Include the real reflection and distance code.
    lines = src.splitlines(keepends=True)
    extracted = "".join("".join(lines[a-1:b]) for a, b in [
        (324, 376), (394, 394), (1893, 1953), (2189, 2211), (2668, 2679), (2693, 2757)])
    stub = fixture["REPLAY"].split("class StockTurnTextures {")[0]
    java = stub[:stub.index("  static class LaneGuidanceFrame")]+EVENTS+extracted+"}\n"
    java += "class StockTurnTextures {"+fixture["REPLAY"].split("class StockTurnTextures {")[1].split("class RouteEvents {")[0]
    java = java.replace("import org.json.*;", """import org.json.*;
import java.util.*;
import java.lang.reflect.Method;
import com.yandex.mapkit.navigation.RoutePosition;
import ru.natro.navigation.NavigatorStatePublisher.Event;""")
    java = java.replace("static boolean fail;", "static boolean fail; static Object received;")
    java = java.replace("if(fail)throw", "received=l; if(fail)throw")
    inputs = [put("Context.java", fixture["CONTEXT"]), put("RoutePosition.java", POSITION),
              put("RouteFactoryReplay.java", java+TEST)]
    for path in [*fixture["DETAIL_SOURCES"], NAV / "RouteFactoryCard.java", NAV / "FactoryTurnArtwork.java",
                 NAV / "PrimaryTurnSample.java", WIDGET]:
        if path.is_absolute():
            path = path.relative_to(d)
        inputs.append(put(path, pinned(path)))
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-encoding", "UTF-8",
                    "-cp", jar, "-d", d, *inputs], check=True)
    subprocess.run(["java", "-cp", str(d)+os.pathsep+jar, "ru.natro.navigation.RouteFactoryReplay"], check=True)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as directory:
        run(Path(directory).resolve(), str(Path(os.environ["JSON_JAR"]).resolve(strict=True)))
