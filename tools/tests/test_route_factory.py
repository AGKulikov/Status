"""Feed the production route owner, IPC and both receiving parsers without any tablet command."""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
NAV = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'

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
    Texture(Object b,Object p,float x,float y,boolean joint,long rev,Object a,Object token,String s,
          long gen,String id,long now,long command,long content){provider=p;source=token;}
  }
}
class RouteBalloonFactory {
  static boolean fail;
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
      String raw=p.update(c,7,key,"RIGHT",m,m+" м","Первая","",null,new JSONArray(),null,turn,"",at);
      for(String screen:new String[]{"hud","cluster"}){
        StockManeuverCardState card=StockManeuverCardState.parse(raw,7,true,screen);
        check(card.hasMain()&&card.image.equals("native_right")&&card.nextRoad.equals("Первая"),"main lost "+m);
        check(card.distance.equals(m+" м"),"stale "+m);
      }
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
    String fresh=p.update(c,7,key,"RIGHT",60,"","Вторая","",null,new JSONArray(),lane,turn,"",++at);
    check(p.sample.texture.source!=owner,"token reused");
    check(StockManeuverCardState.parse(fresh,7,true).lanes.isEmpty(),"lanes borrowed");
    check(StockManeuverCardState.parse(fresh,7,true).distance.equals("60 м"),"empty label");
    lane.routeSegmentIndex=6;
    String joint=p.update(c,7,key,"RIGHT",59,"60 м","Вторая","",null,new JSONArray(),lane,turn,"",++at);
    check(StockManeuverCardState.parse(joint,7,true).lanes.size()==1,"joint");
    p.update(c,7,key,"RIGHT",58,"60 м","Вторая","",null,new JSONArray(),lane,turn,"",++at);
    check(((FactoryTurnArtwork)p.sample.texture.provider).meters==58,"rounded label changed placement");
    turn.action="LEAVE_ROUNDABOUT";key="maneuver:7:6:500000:LEAVE_ROUNDABOUT";
    String circle=p.update(c,7,key,turn.action,45,"45 м","Улица","3-й съезд",null,new JSONArray(),null,turn,"",++at);
    check(StockManeuverCardState.parse(circle,7,true).auxiliaryText.equals("3-й съезд"),"lost exit");
    check(((FactoryTurnArtwork)p.sample.texture.provider).balloon.toString().endsWith("3-й съезд"),"map exit");
    RouteBalloonFactory.fail=true;
    String lost=p.update(c,7,key,turn.action,20,"20 м","","",null,new JSONArray(),null,turn,"",++at);
    check(p.sample==null&&StockManeuverCardState.parse(lost,7,true).hasMain(),"no map fallback");
    check(p.update(c,8,old,"RIGHT",20,"20 м","","",null,new JSONArray(),null,turn,"hidden",++at)
            .equals("hidden")&&p.sample==null,"old epoch");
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
            (d/'Context.java').write_text('package android.content; public class Context {}')
            compiler = ['javac'] if shutil.which('javac') else ['java', 'com.sun.tools.javac.Main']
            subprocess.run([*compiler, '-cp', jar, '-d', d, d/'Context.java', d/'RouteFactoryReplay.java',
                            NAV/'RouteFactoryCard.java', NAV/'PrimaryTurnSample.java', NAV/'FactoryTurnArtwork.java',
                            ROOT/'app/src/main/java/dezz/status/widget/navigation/StockManeuverCardState.java'], check=True)
            subprocess.run(['java','-cp',tmp+os.pathsep+jar,'ru.natro.navigation.RouteFactoryReplay'],check=True)
