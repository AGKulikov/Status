"""Route-owned auxiliary decisions with real card serialization and both receiving parsers."""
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
import java.util.Arrays;
import org.json.*;

public final class RouteAuxReplay extends RouteEvents {
    static final String KEY = "maneuver:7:5:500000:RIGHT";
    static final Context CONTEXT = new Context();
    final RouteFactoryCard producer = new RouteFactoryCard();
    final Event first = new Event(300, Action.RIGHT, false);
    final Event second = new Event(380, Action.RIGHT, false);
    final Event third = new Event(470, Action.LEFT, false);
    final Event old = new Event(298, Action.LEFT, false);
    final Event foreign = new Event(RouteCardDetails.Projection.FOREIGN, Action.LEFT, false);
    long now = 10000;

    static JSONObject sign(String text) throws Exception {
        return new JSONObject().put("kind","Toponym").put("text",text).put("color",-1).put("bg",-2);
    }

    static String command(String key, long age, boolean lanes) throws Exception {
        JSONObject aux = new JSONObject().put("prefix","затем").put("kind",
                lanes ? "NEXT_UPCOMING_LANES" : "NEXT_UPCOMING_MANEUVER");
        if (lanes) aux.put("lanes", new JSONArray().put(new JSONObject().put("secondary",new JSONArray())
                .put("width",36).put("height",40).put("left",0).put("right",0).put("highlighted","wrong_lane")));
        else aux.put("image","context_ra_turn_right").put("text","2,6 км");
        return new JSONObject().put("schema",1).put("routeEpoch",7).put("generation",1).put("revision",1)
                .put("package","ru.yandex.yandexnavi").put("source","fixed_command")
                .put("sourceAgeMs",age).put("maneuverIdentity",key).put("visible",true)
                .put("primaryVisible",true).put("main",new JSONObject().put("imageVisible",true)
                .put("image","context_ra_turn_right").put("distance","2,6 км"))
                .put("followingSigns",new JSONArray().put(sign("wrong"))).put("auxiliary",aux).toString();
    }

    static void check(boolean ok, String why){ if(!ok) throw new AssertionError(why); }

    void frame(Context c, RouteCardDetails row, String raw, int meters, String label,
               String text, String image, int laneCount, boolean hasSign) throws Exception {
        now += 100;
        String card = producer.update(c,7,KEY,"RIGHT",meters,label,"Test",row,null,new JSONArray(),
                null,null,raw,now);
        JSONObject root = new JSONObject().put("maneuverIdentity",KEY).put("maneuverCardJson",card);
        String wire = new JSONObject(ManeuverDestinationVisibility.apply(root.toString(),"",KEY))
                .getString("maneuverCardJson");
        for (String screen:new String[]{"hud","cluster"}) {
            StockManeuverCardState v=StockManeuverCardState.parse(wire,7,true,screen);
            check(v.hasMain() && label.equals(v.distance),screen+" primary "+card);
            check(text.equals(v.auxiliaryText) && image.equals(v.auxiliaryImage)
                    && laneCount==v.auxiliaryLanes.size(),screen+" auxiliary "+card);
            check(v.hasAuxiliary()==!text.isEmpty(),screen+" blank row");
            if (laneCount>0) check("lane_native".equals(v.auxiliaryLanes.get(0).highlighted),"borrowed lane");
            check(hasSign ? v.followingSigns.size()==1 && "correct".equals(v.followingSigns.get(0).text)
                    : v.followingSigns.isEmpty(),screen+" borrowed sign "+card);
        }
    }

    void replay() throws Exception {
        String duplicate=command(KEY,0,false);
        frame(CONTEXT,read(KEY,first,first,second),duplicate,2600,"2,6 км","","",0,false);
        String log=producer.detailDiagnostic(now, duplicate);
        check(log.contains("not_series")&&!log.contains("Test")&&!log.contains("wrong"),"diagnostic");
        // Neither tablet data nor the lack of a factory may re-introduce the same maneuver.
        frame(null,read(KEY,first,first,second),duplicate,2600,"2,6 км","","",0,false);
        frame(CONTEXT,read(KEY,first,first,second),command(KEY,0,true),2600,"2,6 км","","",0,false);
        check(producer.detailDiagnostic(now, duplicate).isEmpty(),"diagnostic must be bounded");
        for(boolean series:new boolean[]{false,true}) {
            first.series=series;
            first.lane=new Object();third.lane=new Object();second.lane=new Object();
            first.sign=new JSONArray().put(sign("first"));third.sign=new JSONArray().put(sign("third"));
            second.sign=new JSONArray().put(sign("correct"));
            lanes.clear();lanes.addAll(Arrays.asList(first,third,second));
            signs.clear();signs.addAll(Arrays.asList(first,third,second));
            for(int t=0;t<16000;t+=100){
                int meters=2260-(int)Math.round(t/80d);
                String distance=t<800?"2,3 км":t<8900?"2,2 км":"2,1 км";
                // Simulate fresh, stale, mismatched and wholly missing tablet snapshots.
                String cmd=t%6000<4000?command(KEY,t%6000,true):"";
                RouteCardDetails row=read(KEY,first,foreign,old,third,first,second,second);
                frame(CONTEXT,row,cmd,meters,distance,series?"затем":"","",series?1:0,series);
            }
        }
        check(producer.detailDiagnostic(now, duplicate).contains("NEXT_UPCOMING_LANES"),"lane diagnostic");
        lanes.remove(second);signs.remove(second);
        // Equal direction and equal rounded distance are legitimate at two distinct positions.
        frame(CONTEXT,read(KEY,first,third,second),duplicate,80,"80 м","затем 80 м","native_right",0,false);
        second.action=Action.LEFT;
        second.position=369;
        frame(CONTEXT,read(KEY,first,third,second),"",79,"80 м","затем 69 м","native_left",0,false);
        second.position=380;
        Event other = new Event(380,Action.LEFT,false);
        frame(CONTEXT,read(KEY,first,third,second,other),duplicate,80,"80 м","","",0,false);
        frame(CONTEXT,read(KEY,first,old,foreign,first),duplicate,80,"80 м","","",0,false);
        frame(CONTEXT,read("maneuver:6:5:500000:RIGHT",first,second),duplicate,80,"80 м","","",0,false);
        frame(CONTEXT,RouteCardDetails.read(KEY,first,Arrays.asList(second),this,p->(Long)p,
                (a,b)->Double.NaN),duplicate,80,"80 м","","",0,false);
        // A missing projection for the next turn must not promote the third. A later one
        // does not invalidate a fully verified pair. A foreign route never competes.
        frame(CONTEXT,RouteCardDetails.read(KEY,first,Arrays.asList(second,third),this,
                p -> (Long)p==380 ? -1 : (Long)p,(a,b)->(Long)b-(Long)a),
                duplicate,80,"80 м","","",0,false);
        frame(CONTEXT,RouteCardDetails.read(KEY,first,Arrays.asList(second,third),this,
                p -> (Long)p==470 ? -1 : (Long)p,(a,b)->(Long)b-(Long)a),
                duplicate,80,"80 м","затем 80 м","native_left",0,false);
        first.series=false;
        first.turn=2;
        frame(CONTEXT,read(KEY,first,second),duplicate,2600,"2,6 км","2-й поворот","",0,false);
        first.turn=0;
        first.sequential=4;
        frame(CONTEXT,read(KEY,first,second),duplicate,2600,"2,6 км","4-й съезд","",0,false);
        frame(null,read(KEY,first,second),duplicate,2600,"2,6 км","4-й съезд","",0,false);
        check(!new JSONObject(producer.update(null,8,"maneuver:8:5:500000:RIGHT","RIGHT",0,
                "0 м","",read(KEY,first,second),null,new JSONArray(),null,null,duplicate,++now))
                .optBoolean("visible"),"stale fallback after reroute");
        check(!new JSONObject(producer.update(CONTEXT,7,"","",-1,"","",RouteCardDetails.EMPTY,null,
                new JSONArray(),null,null,duplicate,++now)).optBoolean("visible"),"after route end");
        // Exit metadata is independent of the flag for series of turns.
        first.sequential=0;first.action=Action.ENTER_ROUNDABOUT;
        second.action=Action.LEAVE_ROUNDABOUT;second.exit=3;
        RouteCardDetails roundabout=read("maneuver:7:5:500000:ENTER_ROUNDABOUT",first,third,second);
        check(roundabout.exit==3&&roundabout.nextKey==-1,"unflagged roundabout number");
    }

    public static void main(String[] args) throws Exception {new RouteAuxReplay().replay();}
}
"""


class RouteFactoryAuxiliaryTest(unittest.TestCase):
    def test_route_owned_auxiliary_and_fallback(self):
        jar = os.environ.get("JSON_JAR", "")
        if not Path(jar).is_file():
            raise unittest.SkipTest("Set JSON_JAR to org.json")
        with tempfile.TemporaryDirectory() as tmp:
            d = Path(tmp)
            (d / "Context.java").write_text(CONTEXT)
            (d / "RouteFactoryReplay.java").write_text(SDK_FIXTURE)
            (d / "RouteAuxReplay.java").write_text(REPLAY)
            compiler = ["javac"] if shutil.which("javac") else ["java", "com.sun.tools.javac.Main"]
            subprocess.run([*compiler, "-cp", jar, "-d", d, d / "Context.java", d / "RouteFactoryReplay.java",
                            d / "RouteAuxReplay.java", *DETAIL_SOURCES, NAV / "RouteFactoryCard.java",
                            NAV / "PrimaryTurnSample.java", NAV / "FactoryTurnArtwork.java",
                            NAV / "ManeuverDestinationVisibility.java",
                            ROOT / "app/src/main/java/dezz/status/widget/navigation/StockManeuverCardState.java"],
                           check=True)
            subprocess.run(["java", "-cp", tmp + os.pathsep + jar, "ru.natro.navigation.RouteAuxReplay"],
                           check=True)
