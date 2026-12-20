"""Route-owned progress and artwork, complete labels from a verified native command."""
from pathlib import Path
import os
import subprocess
import tempfile
import unittest

from test_route_factory import CONTEXT, DETAIL_SOURCES, NAV, REPLAY as SDK, ROOT

REPLAY = r"""package ru.natro.navigation;
import android.content.Context;
import org.json.*;
import dezz.status.widget.navigation.StockManeuverCardState;

class StockManeuverCommands { static final long COMMAND_FRESH_MS = 1500; }

public class SignReplay {
    static final String TURN="maneuver:7:5:500000:RIGHT", NEXT="maneuver:7:6:500000:RIGHT";
    static final String NUMBER="М5", ROAD="Новорязанское шоссе";
    static JSONObject label(String kind,String text,int color) throws Exception {
        return new JSONObject().put("kind",kind).put("text",text).put("bg",color).put("color",-1);
    }
    static JSONArray signs(boolean two) throws Exception {
        JSONArray out=new JSONArray().put(label("Road", NUMBER, -123));
        if(two)out.put(label("Toponym",ROAD,-234));
        return out;
    }
    static JSONObject command(boolean balloon,boolean badge,long rev,long signRev) throws Exception {
        JSONObject main=new JSONObject().put("distance","150 м").put("imageVisible",true)
            .put("image","native_right").put("nextRoad",badge?"":ROAD);
        return new JSONObject().put("schema",1).put("routeEpoch",7L).put("visible",true)
            .put("package","ru.yandex.yandexnavi").put("source",balloon?"route_balloon":"fixed_command")
            .put("generation",3L).put("sourceCommandRevision",rev).put("signsRevision",signRev)
            .put("sourceUpdatedAtElapsedMs",990L).put("main",main).put("signs",signs(badge))
            .put("auxiliary",new JSONObject());
    }
    final DirectManeuverCard direct=new DirectManeuverCard();
    final RouteFactoryCard producer=new RouteFactoryCard();
    int meters=150;
    String capture(String id,JSONObject fixed,JSONObject map,int rival,long now,
                   JSONArray route,String road) throws Exception {
        String distance=meters+" м";
        String cmd=direct.update(7,id,meters,rival,distance,fixed==null?"":fixed.toString(),
                map==null?"":map.toString(),now);
        return producer.update(new Context(),7,id,"RIGHT",meters,distance,road,null,route,route,
                null,new NavigatorStatePublisher.RouteTurnFrame(),cmd,now,direct.currentFixed(),
                direct.currentBalloon());
    }
    void check(String card,boolean badge,boolean full) throws Exception {
        for(String dest:new String[]{"hud","cluster"}) {
            StockManeuverCardState state=StockManeuverCardState.parse(card,7,true,dest);
            if(dest.equals("hud"))state=state.forHudCard();
            if(!state.hasMain() || !state.image.equals("native_right") || !state.distance.equals(meters+" м")
                    || state.hasAuxiliary() || !state.followingSigns.isEmpty()
                    || state.signs.size()!=(full&&badge?2:1)
                    || !state.signs.get(0).text.equals(NUMBER) || state.signs.get(0).background!=-123
                    || (full&&badge&&(!state.signs.get(1).text.equals(ROAD)
                    || state.signs.get(1).background!=-234))
                    || !state.nextRoad.equals(full&&!badge?ROAD:""))throw new AssertionError(dest+" "+card);
        }
    }
    void labels(boolean map,boolean badge,boolean full) throws Exception {
        JSONObject nativeCard=command(map,badge,10,9);
        String card=capture(TURN,map?null:nativeCard,map?nativeCard:null,-1,1000,
                signs(full&&badge),full&&!badge?ROAD:"");
        check(card,badge,true);
        if(!"RIGHT 150 м ".concat(full&&!badge?ROAD:"").equals(
                ((FactoryTurnArtwork)producer.sample.texture.provider).balloon))throw new AssertionError("map changed");
        String evidence=producer.detailDiagnostic(1000,"");
        if(!evidence.contains("labels="+(full?"route":map?"route_balloon":"fixed_command"))
            || evidence.contains(ROAD) || evidence.contains(NUMBER))throw new AssertionError(evidence);
        // A changed route group supersedes a full route. An unchanged partial
        // route must keep the extra label it acquired from a native command.
        check(capture(TURN,null,null,-1,1010,signs(false),""),badge,!full);
        check(capture(NEXT,map?null:nativeCard,map?nativeCard:null,-1,1020,signs(false),""),badge,false);
        nativeCard.put("sourceCommandRevision",12);
        check(capture(NEXT,map?null:nativeCard,map?nativeCard:null,-1,1030,signs(false),""),badge,false);
        nativeCard.put("signsRevision",13);
        check(capture(NEXT,map?null:nativeCard,map?nativeCard:null,-1,1040,signs(false),""),badge,true);
        nativeCard.put("signs",signs(false)).put("signsRevision",14);
        nativeCard.getJSONObject("main").put("nextRoad","");
        check(capture(NEXT,map?null:nativeCard,map?nativeCard:null,-1,1050,signs(false),""),badge,false);
    }
    void paused(boolean map,boolean badge,boolean missing) throws Exception {
        JSONObject group=command(map,badge,10,9);
        for(int age:new int[]{10,20,500,1499,1500,1501,1700,2000,7000,22000}) {
            if(age>1501)meters-=10;
            JSONObject freshOrStale=missing && age>10?null:group;
            check(capture(TURN,map?null:freshOrStale,map?freshOrStale:null,-1,
                    990L+age,signs(false),""),badge,true);
            FactoryTurnArtwork output=(FactoryTurnArtwork)producer.sample.texture.provider;
            if(output.meters!=meters || !("RIGHT "+meters+" м ").equals(output.balloon))
                throw new AssertionError("stale distance or changed map");
        }
        String diagnostic=producer.detailDiagnostic(22990L,"");
        if(!diagnostic.contains("labels=retained_") || diagnostic.contains(ROAD)
                || diagnostic.contains(NUMBER))throw new AssertionError(diagnostic);
        // A new, short label group is different from a pause in delivery.
        JSONObject shortCard=command(map,true,11,11).put("signs",signs(false))
                .put("sourceUpdatedAtElapsedMs",23000L);
        shortCard.getJSONObject("main").put("distance",meters+" м");
        check(capture(TURN,map?null:shortCard,map?shortCard:null,-1,23000,signs(false),""),badge,false);
        check(capture(TURN,null,null,-1,23010,signs(false),""),badge,false);
        group.put("sourceCommandRevision",12).put("signsRevision",12).put("sourceUpdatedAtElapsedMs",23100L);
        group.getJSONObject("main").put("distance",meters+" м");
        check(capture(TURN,map?null:group,map?group:null,-1,23100,signs(false),""),badge,true);
        check(capture(NEXT,null,null,-1,23110,signs(false),""),badge,false);
        check(capture(TURN,null,null,-1,23120,signs(false),""),badge,false);
    }
    void loss() throws Exception {
        JSONObject fixed=command(false,true,10,9);
        check(capture(TURN,fixed,null,-1,1000,signs(false),""),true,true);
        direct.routeGap();
        producer.clearLabels();
        check(capture(TURN,fixed,null,-1,1010,signs(false),""),true,false);
        check(capture(TURN,fixed.put("sourceCommandRevision",11),null,-1,1020,signs(false),""),true,false);
        check(capture(TURN,fixed.put("signsRevision",12),null,-1,1030,signs(false),""),true,true);
    }
    void changedAnchor(boolean map,int variant) throws Exception {
        JSONObject group=command(map,true,10,9);
        check(capture(TURN,map?null:group,map?group:null,-1,1000,signs(false),""),true,true);
        JSONArray route=signs(false);
        String road="";
        JSONObject replacement=null;
        if(variant==0)route.getJSONObject(0).put("text","М4");
        if(variant==1)road="Другая дорога";
        if(variant==2)route=new JSONArray();
        if(variant==3)route.getJSONObject(0).put("bg",-99);
        if(variant==4)replacement=command(!map,true,11,11).put("signs",new JSONArray());
        if(variant==5)replacement=command(!map,true,11,11).put("signs",signs(false));
        String raw=capture(TURN,map?replacement:null,map?null:replacement,-1,1010,route,road);
        for(String dest:new String[]{"hud","cluster"}) {
            StockManeuverCardState state=StockManeuverCardState.parse(raw,7,true,dest);
            if(dest.equals("hud"))state=state.forHudCard();
            if(!state.hasMain() || !state.nextRoad.equals(road) || state.signs.size()!=route.length()
                    || (!state.signs.isEmpty() && (!state.signs.get(0).text.equals(variant==0?"М4":NUMBER)
                    || state.signs.get(0).background!=(variant==3?-99:-123))))
                throw new AssertionError("old group survived "+variant+" "+raw);
        }
        check(capture(TURN,null,null,-1,1020,signs(false),""),true,false);
    }
    void invalid(int variant) throws Exception {
        JSONObject fixed=command(false,true,10,9);
        if(variant==1)fixed.put("maneuverIdentity",NEXT);
        if(variant==2)fixed.put("routeEpoch",8L);
        if(variant==3)fixed.getJSONObject("main").put("image","native_left");
        if(variant==4)fixed.getJSONArray("signs").getJSONObject(0).put("text","М4");
        if(variant==5)fixed.put("sourceUpdatedAtElapsedMs",1010L);
        if(variant==6)fixed.put("visible",false);
        if(variant==7)fixed.getJSONArray("signs").getJSONObject(1).put("text","\u00a0\u200b");
        if(variant==8)fixed.put("signsRevision",0L);
        if(variant==9)fixed.getJSONArray("signs").getJSONObject(1).remove("bg");
        check(capture(TURN,fixed,null,variant==10?150:-1,variant==11?2491:1000,signs(false),""),true,false);
    }
    public static void main(String[] args) throws Exception {
        for(boolean map:new boolean[]{false,true})
            for(boolean badge:new boolean[]{false,true}) {
                for(boolean full:new boolean[]{false,true})new SignReplay().labels(map,badge,full);
                for(boolean missing:new boolean[]{false,true})new SignReplay().paused(map,badge,missing);
            }
        for(int i=1;i<=11;i++)new SignReplay().invalid(i);
        for(boolean map:new boolean[]{false,true})
            for(int variant=0;variant<6;variant++)new SignReplay().changedAnchor(map,variant);
        new SignReplay().loss();
        for(boolean badge:new boolean[]{true,false}) {
            SignReplay same=new SignReplay();
            JSONObject full=command(false,badge,10,9);
            same.check(same.capture(TURN,full,null,-1,1000,new JSONArray(),NUMBER),badge,true);
            same.check(same.capture(TURN,full,null,-1,1010,signs(false),NUMBER),badge,true);
        }
        SignReplay test=new SignReplay();
        JSONObject shortMap=command(true,true,12,11).put("signs",signs(false)).put("sourceUpdatedAtElapsedMs",999);
        test.check(test.capture(TURN,command(false,true,10,9),shortMap,-1,1000,signs(false),""),true,true);
        // The shorter runner-up may outlive the complete source. Reading that
        // same snapshot again is not an explicit abbreviation.
        test.check(test.capture(TURN,null,shortMap,-1,1010,signs(false),""),true,true);
        test.check(test.capture(TURN,null,shortMap.put("signsRevision",13),-1,1020,signs(false),""),true,false);
        test=new SignReplay();
        JSONObject newer=command(true,true,14,13).put("sourceUpdatedAtElapsedMs",999);
        test.check(test.capture(TURN,command(false,false,10,9),newer,-1,1000,signs(false),""),true,true);
    }
}
"""


class RoutePrimarySignTest(unittest.TestCase):
    def test_direct_labels_and_invalidation(self):
        jar = os.environ.get("JSON_JAR", "")
        if not Path(jar).is_file():
            raise unittest.SkipTest("Set JSON_JAR to org.json")
        with tempfile.TemporaryDirectory() as tmp:
            base = Path(tmp)
            for name, text in [("Context", CONTEXT), ("RouteFactoryReplay", SDK), ("SignReplay", REPLAY)]:
                (base / (name + ".java")).write_text(text, encoding="utf-8")
            targets = ("RouteFactoryCard", "PrimaryTurnSample", "FactoryTurnArtwork",
                       "DirectManeuverCard", "TurnCommandDistance")
            subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-cp", jar,
                            "-d", base, *base.glob("*.java"), *DETAIL_SOURCES,
                            *(NAV / (name + ".java") for name in targets),
                            ROOT/"app/src/main/java/dezz/status/widget/navigation/StockManeuverCardState.java"],
                           check=True)
            subprocess.run(["java", "-cp", tmp + os.pathsep + jar, "ru.natro.navigation.SignReplay"], check=True)
