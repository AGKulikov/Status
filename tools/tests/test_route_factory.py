"""Feed the production route owner, IPC and both receiving parsers without any tablet command."""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
NAV = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'

DETAIL_SOURCES = [NAV / (name + '.java') for name in
                  ('RouteCardDetails', 'GuidanceTurn', 'ReflectMethods', 'CommandResources')]
CONTEXT = r"""package android.content;
public class Context {
    public Object getResources(){ return this; }
    public int getIdentifier(String name, String type, String pkg){
        return name.equals("context_annotation_following_maneuver_hint") ? 1 : 0;
    }
    public String getString(int id) { return "затем"; }
}
"""

# Only the SDK/Android boundary and value holders are substituted. The separate API28 test
# exercises the real selector and resources from the exact previous installation.
REPLAY = r"""package ru.natro.navigation;
import android.content.Context;
import org.json.*;
import dezz.status.widget.navigation.StockManeuverCardState;
class NavigatorStatePublisher {
  static class RouteTurnFrame {int routeSegmentIndex=5; double routeSegmentPosition=.5; String action="RIGHT";}
  static class LaneGuidanceFrame {
    Object laneSign=new Object();int routeSegmentIndex=5;double routeSegmentPosition=.5;
    boolean hasContent(){return true;}
  }
}
class StockTurnTextures {
  static class Texture {
    final Object provider,source;
    final long associationRevision;
    Texture(Object b,Object p,float x,float y,boolean joint,long rev,Object a,Object token,String s,
          long gen,String id,long now,long command,long content){provider=p;source=token;associationRevision=gen;}
  }
}
class RouteBalloonFactory {
  static boolean fail;
  static JSONArray signs(Context c, Object sign) {return (JSONArray)sign;}
  String image(Context context, String a){return "native_"+a.toLowerCase(java.util.Locale.ROOT);}
  JSONArray lanes(Context c,Object lane) throws Exception {
    return lane==null?new JSONArray():new JSONArray().put(new JSONObject().put("width",36)
      .put("height",40).put("left",0).put("right",0).put("secondary",new JSONArray())
      .put("highlighted","lane_native"));
  }
  Object balloon(String a,int meters,String label,String road,Object l,Object d) {
    if(fail)throw new UnsatisfiedLinkError("map");
    return a+" "+label+" "+road;
  }
}
class RouteEvents {
  enum Action { RIGHT, LEFT, ENTER_ROUNDABOUT, LEAVE_ROUNDABOUT, WAYPOINT, UNKNOWN }
  static class Event {
    long position;
    Action action;
    boolean series;
    int exit, turn, sequential;
    Object lane, sign;
    Event(long p, Action a, boolean inSeries) {position=p; action=a; series=inSeries;}
    public Long getPosition(){return position;}
    public Event getAnnotation(){return this;}
    public Action getAction(){return action;}
    public boolean getInSeriesWithNext(){return series;}
    public Event getActionMetadata(){return this;}
    public Event getLeaveRoundaboutMetadata(){return this;}
    public Event getTurnMetadata(){return this;}
    public Event getExitMetadata(){return this;}
    public int getTurnNumber(){return turn;}
    public int getExitNumber(){return exit;}
    public int getSequentialNumber(){return sequential;}
    public Object getLaneSign(){return lane;}
    public Object getDirectionSign(){return sign;}
  }
  java.util.List<Event> lanes = new java.util.ArrayList<>(), signs = new java.util.ArrayList<>();
  public java.util.List<Event> getLaneSigns(){return lanes;}
  public java.util.List<Event> getDirectionSigns(){return signs;}
  RouteCardDetails read(String key, Event a, Event... events) {
    return RouteCardDetails.read(key, a, java.util.Arrays.asList(events), this,
        p -> p==null?-1:(Long)p, (from,to) -> (Long)to - (Long)from);
  }
  static RouteCardDetails circle(String key, Object following) {
    RouteEvents events = new RouteEvents();
    Event a = new Event(300,Action.ENTER_ROUNDABOUT,true);
    Event b = new Event(400,Action.LEAVE_ROUNDABOUT,false);
    b.exit=3;
    if(key.endsWith(":LEAVE_ROUNDABOUT")) return events.read(key,b,a,b);
    if(following!=null){b.sign=following;events.signs.add(b);}
    return events.read(key,a,a,b);
  }
}
public class RouteFactoryReplay {
  static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
  public static void main(String[] args)throws Exception {
    Context c=new Context();
    RouteFactoryCard p=new RouteFactoryCard();
    NavigatorStatePublisher.RouteTurnFrame turn=new NavigatorStatePublisher.RouteTurnFrame();
    NavigatorStatePublisher.LaneGuidanceFrame lane=new NavigatorStatePublisher.LaneGuidanceFrame();
    String key="maneuver:7:5:500000:RIGHT";
    Object owner=null;long at=100;
    for(int m=820;m>=0;m--){
      at+=100;
      String raw=p.update(c,7,key,"RIGHT",m,m+" м","Первая",RouteCardDetails.EMPTY,null,new JSONArray(),null,turn,"",at);
      for(String screen:new String[]{"hud","cluster"}){
        StockManeuverCardState card=StockManeuverCardState.parse(raw,7,true,screen);
        check(card.hasMain()&&card.image.equals("native_right")&&card.nextRoad.equals("Первая"),"main lost "+m);
        check(card.distance.equals(m+" м"),"stale "+m);
      }
      check(p.supplied, "fixed source independent of map readiness");
      check((m<=800)==(p.sample!=null),"800 boundary");
      if(p.sample!=null){
        check(p.sample.maneuverIdentity().equals(key),"key");
        if(owner==null)owner=p.sample.texture.source;
        check(p.sample.texture.source==owner,"new source per meter");
        check(((FactoryTurnArtwork)p.sample.texture.provider).meters==m,"map stale");
      }
    }
    String old=key;
    key="maneuver:7:6:500000:RIGHT";
    turn.routeSegmentIndex=6;
    String fresh=p.update(c,7,key,"RIGHT",60,"","Вторая",RouteCardDetails.EMPTY,null,new JSONArray(),lane,turn,"",++at);
    check(p.sample.texture.source!=owner,"token reused");
    check(StockManeuverCardState.parse(fresh,7,true).lanes.isEmpty(),"lanes borrowed");
    check(StockManeuverCardState.parse(fresh,7,true).distance.equals("60 м"),"empty label");
    owner=p.sample.texture.source;
    long structure=p.sample.texture.associationRevision;
    lane.routeSegmentIndex=6;
    String joint=p.update(c,7,key,"RIGHT",59,"60 м","Вторая",RouteCardDetails.EMPTY,null,new JSONArray(),lane,turn,"",++at);
    check(StockManeuverCardState.parse(joint,7,true).lanes.size()==1,"joint");
    check(owner==p.sample.texture.source&&p.sample.texture.associationRevision>structure,"lane change");
    structure=p.sample.texture.associationRevision;
    p.update(c,7,key,"RIGHT",58,"60 м","Вторая",RouteCardDetails.EMPTY,null,new JSONArray(),lane,turn,"",++at);
    check(((FactoryTurnArtwork)p.sample.texture.provider).meters==58,"rounded label changed placement");
    check(owner==p.sample.texture.source&&p.sample.texture.associationRevision==structure,"metres changed owner");
    p.update(c,7,key,"RIGHT",57,"55 м","Указатель",RouteCardDetails.EMPTY,null,new JSONArray(),lane,turn,"",++at);
    check(owner==p.sample.texture.source&&p.sample.texture.associationRevision>structure,"caption change");
    structure=p.sample.texture.associationRevision;
    p.update(c,7,key,"RIGHT",56,"55 м","Указатель",RouteCardDetails.EMPTY,null,new JSONArray(),null,turn,"",++at);
    check(owner==p.sample.texture.source&&p.sample.texture.associationRevision>structure,"lane removal");
    p.reset();
    p.update(c,7,key,"RIGHT",55,"55 м","Указатель",RouteCardDetails.EMPTY,null,new JSONArray(),null,turn,"",++at);
    check(owner!=p.sample.texture.source,"reset reused identity");
    turn.action="LEAVE_ROUNDABOUT";key="maneuver:7:6:500000:LEAVE_ROUNDABOUT";
    String circle=p.update(c,7,key,turn.action,45,"45 м","Улица",RouteEvents.circle(key,null),null,new JSONArray(),null,turn,"",++at);
    check(StockManeuverCardState.parse(circle,7,true).auxiliaryText.equals("3-й съезд"),"lost exit");
    check(((FactoryTurnArtwork)p.sample.texture.provider).balloon.toString().endsWith("3-й съезд"),"map exit");
    RouteBalloonFactory.fail=true;
    String lost=p.update(c,7,key,turn.action,20,"20 м","",RouteCardDetails.EMPTY,null,new JSONArray(),null,turn,"",++at);
    check(p.supplied&&p.sample==null&&StockManeuverCardState.parse(lost,7,true).hasMain(),"no map fallback");
    check(!new JSONObject(p.update(c,8,old,"RIGHT",20,"20 м","",RouteCardDetails.EMPTY,null,
            new JSONArray(),null,turn,"hidden",++at)).getBoolean("visible")&&p.sample==null&&!p.supplied,"old epoch");
  }
}
"""

class RouteFactoryTest(unittest.TestCase):
    def test_route_factory_without_tablet(self):
        jar = os.environ.get('JSON_JAR', '')
        if not Path(jar).is_file():
            raise unittest.SkipTest('Set JSON_JAR to the org.json dependency')
        with tempfile.TemporaryDirectory() as tmp:
            d = Path(tmp)
            (d/'RouteFactoryReplay.java').write_text(REPLAY)
            (d/'Context.java').write_text(CONTEXT)
            compiler = ['javac'] if shutil.which('javac') else ['java', 'com.sun.tools.javac.Main']
            subprocess.run([*compiler, '-cp', jar, '-d', d, d/'Context.java', d/'RouteFactoryReplay.java',
                            *DETAIL_SOURCES, NAV/'RouteFactoryCard.java', NAV/'PrimaryTurnSample.java', NAV/'FactoryTurnArtwork.java',
                            ROOT/'app/src/main/java/dezz/status/widget/navigation/StockManeuverCardState.java'], check=True)
            subprocess.run(['java','-cp',tmp+os.pathsep+jar,'ru.natro.navigation.RouteFactoryReplay'],check=True)
