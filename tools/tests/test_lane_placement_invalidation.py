"""Execute production scheduling boundaries without a native MapKit renderer.

This verifies that an update/upload does not run a partial placement pass. The
separate primary-placemark replay exercises actual geometry and async admission.
"""
from pathlib import Path
import subprocess
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "navigator-mod/src/main/java/ru/natro/navigation/LaneGuidanceMapLayer.java"


def block(text, marker):
    start = text.index(marker)
    opening = text.index("{", start)
    depth = 1
    end = opening + 1
    while depth:
        depth += (text[end] == "{") - (text[end] == "}")
        end += 1
    return text[start:end]


class LanePlacementInvalidationTest(unittest.TestCase):
    def test_updates_and_uploads_defer_to_complete_renderer_pass(self):
        source = SOURCE.read_text()
        render = block(source, "private void render()")
        setter = block(source, "void setPlacementInvalidationListener(")
        relayout = block(source, "void relayout()")
        callback = block(source, "placementCoordinator, appearance, () ->")
        callback = callback[callback.index("{"):]
        java = r"""
import java.util.*;
public class LanePassReplay {
 static final String TAG="test";
 static final List<String> events=new ArrayList<>();
 static class Log {static void w(String a,String b,Throwable t){throw new AssertionError(t);}}
 static class MapObjectLayerFactory {static void setZIndex(Object c,float z){events.add("z");}}
 static class MapOverlayPlacementCoordinator {
  static final String OWNER_LANES="lanes";
  static class Placement {}
  void clearOwner(String s){events.add("clear");}
  Placement reserve(Object... a){events.add("lane_reserve");return new Placement();}
 }
 static class NavigatorStatePublisher {
  static class LaneGuidanceFrame {
   String id="lane";double latitude,longitude,routeSegmentPosition;int routeSegmentIndex;
   boolean hasContent(){return true;}
  }
 }
 static class Turn {void reserve(MapOverlayPlacementCoordinator c){events.add("turn_reserve");}}
 final MapOverlayPlacementCoordinator placementCoordinator=new MapOverlayPlacementCoordinator();
 final Turn turnPlacemark=new Turn();
 Runnable placementInvalidationListener;
 Object map,collection,placemark,iconStyle,imageProvider,balloonTexture,placementFootprints;
 NavigatorStatePublisher.LaneGuidanceFrame latest;
 boolean enabled=true,latestRouteActive=true,placeOnRight=true;
 int iconWidth=40,iconHeight=20;float zIndex=1;
 MapOverlayPlacementCoordinator.Placement placement;
 void discardExpiredSource(){events.add("expire");}
 void withdrawInvalidVisuals(){events.add("withdraw");}
 void scheduleTurnExpiryIfNeeded(){}
 void renderTurn(){events.add("turn");}
 void renderLane(){events.add("lane");}
 void applyPlacement(MapOverlayPlacementCoordinator.Placement p){events.add("apply");}
 __SETTER__
 __RENDER__
 __RELAYOUT__
 void textureReady() __CALLBACK__
 static void check(boolean b){if(!b)throw new AssertionError(events.toString());}
 public static void main(String[] args){
  LanePassReplay r=new LanePassReplay();
  r.setPlacementInvalidationListener(()->events.add("invalidate"));check(events.isEmpty());
  r.map=new Object();r.render();r.textureReady();
  check(events.equals(Arrays.asList("expire","withdraw","invalidate","expire","withdraw","invalidate")));
  events.clear();r.relayout();
  check(events.equals(Arrays.asList("expire","z","turn","turn_reserve","lane","clear")));
  // Standalone users retain their prior rendering path when no shared renderer is installed.
  events.clear();r.placementInvalidationListener=null;r.render();
  check(events.equals(Arrays.asList("expire","withdraw","z","turn","lane")));
 }
}
"""
        for key, value in (("SETTER", setter), ("RENDER", render),
                           ("RELAYOUT", relayout), ("CALLBACK", callback)):
            java = java.replace(f"__{key}__", value)
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "LanePassReplay.java"
            path.write_text(java)
            subprocess.run(["java", "com.sun.tools.javac.Main", "-d", directory, str(path)], check=True)
            subprocess.run(["java", "-cp", directory, "LanePassReplay"], check=True)

    def test_invalid_sources_withdraw_before_deferred_pass(self):
        source = SOURCE.read_text()
        methods = [(key, block(source, marker)) for key, marker in (
            ("RENDER", "private void render()"),
            ("WITHDRAW", "private void withdrawInvalidVisuals()"),
            ("UPDATE", "void update(boolean routeActive"),
            ("CLEAR", "void clearData()"),
            ("DISCARD", "private void discardExpiredSource()"),
            ("SCHEDULE", "private void scheduleExpiryIfNeeded()"),
            ("SCHEDULE_TURN", "private void scheduleTurnExpiryIfNeeded()"),
            ("EXPIRE", "private final Runnable expire = new Runnable()"),
            ("EXPIRE_TURN", "private final Runnable expireTurn = () ->"),
        )]
        callback = block(source, "placementCoordinator, appearance, () ->")
        java = r'''
public class LaneWithdrawalReplay {
 static final long FRESH_MS=1500;
 static class SystemClock {static long now=1000;static long elapsedRealtime(){return now;}}
 static class Handler {long delay;void removeCallbacks(Runnable r){}boolean postDelayed(Runnable r,long delay){this.delay=delay;return true;}}
 static class MapObjectLayerFactory {static void setZIndex(Object c,float z){throw new AssertionError("partial pass");}}
 static class MapOverlayPlacementCoordinator {}
 static class NavigatorStatePublisher {
  static class LaneGuidanceFrame {long id=1;boolean hasContent(){return true;}}
 }
 static class PrimaryTurnSample {
  static final long FRESH_MS=1500;long routeEpoch=3,sampledAt=1000;String id="a";
  static class Texture {boolean combined=true;}
  Texture texture=new Texture();
 }
 static class PrimaryTurnPlacemark {
  boolean visible=true;String displayed="a";long imageExpiry=-1;
  void consumeRoomCheck(long now){if (imageExpiry<=now) imageExpiry=-1;}
  long nextEvidenceExpiryElapsedMs(){return imageExpiry;}
  static boolean isCurrent(PrimaryTurnSample s,long epoch,boolean active,long now,long age){
   return active && s!=null && s.routeEpoch==epoch && s.sampledAt>0 && now>=s.sampledAt && now-s.sampledAt<age;
  }
  void withdrawInvalid(Object c,PrimaryTurnSample s,MapOverlayPlacementCoordinator coordinator){
   if(s==null || !displayed.equals(s.id) || !isCurrent(s,s.routeEpoch,true,SystemClock.now,FRESH_MS))visible=false;
  }
 }
 final Handler main=new Handler();
 final PrimaryTurnPlacemark turnPlacemark=new PrimaryTurnPlacemark();
 final MapOverlayPlacementCoordinator placementCoordinator=new MapOverlayPlacementCoordinator();
 Object map=new Object(),collection,turnCollection;
 PrimaryTurnSample turnSample=new PrimaryTurnSample();
 NavigatorStatePublisher.LaneGuidanceFrame latest=new NavigatorStatePublisher.LaneGuidanceFrame();
 boolean enabled=true,showRouteTurns=true,latestRouteActive=true,expiryPosted,laneVisible=true;
 long latestRouteEpoch=3,latestSampleElapsedMs=1000,latestFingerprint=1,visibleLaneRouteEpoch=3,visibleLaneFingerprint=1;
 float zIndex;int invalidations;
 Runnable placementInvalidationListener=()->invalidations++;
 void clearVisual(){laneVisible=false;visibleLaneFingerprint=Long.MIN_VALUE;visibleLaneRouteEpoch=-1;}
 void renderTurn(){throw new AssertionError("partial turn selection");}
 void renderLane(){throw new AssertionError("partial lane selection");}
 static long fingerprint(NavigatorStatePublisher.LaneGuidanceFrame frame){return frame==null?0:frame.id;}
 __EXPIRE_TURN__;
 __EXPIRE__;
 __RENDER__
 __WITHDRAW__
 __UPDATE__
 __CLEAR__
 __DISCARD__
 __SCHEDULE__
 __SCHEDULE_TURN__
 void textureReady() __CALLBACK__
 static LaneWithdrawalReplay fresh(){SystemClock.now=1000;return new LaneWithdrawalReplay();}
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  LaneWithdrawalReplay r=fresh();r.update(false,1000,r.latest,null,3);
  check(!r.laneVisible && !r.turnPlacemark.visible && r.invalidations==1);
  r.textureReady();check(!r.laneVisible && !r.turnPlacemark.visible); // Callback during throttle.
  r=fresh();r.clearData();check(!r.laneVisible && !r.turnPlacemark.visible);
  r=fresh();r.update(true,1000,r.latest,null,4); // Identical frame, new epoch still withdraws.
  check(!r.laneVisible && !r.turnPlacemark.visible);
  r=fresh();PrimaryTurnSample other=new PrimaryTurnSample();other.id="b";
  r.update(true,1000,r.latest,other,3);check(!r.turnPlacemark.visible && r.laneVisible);
  r=fresh();NavigatorStatePublisher.LaneGuidanceFrame otherLane=new NavigatorStatePublisher.LaneGuidanceFrame();otherLane.id=2;
  r.update(true,1000,otherLane,r.turnSample,3);check(!r.laneVisible && r.turnPlacemark.visible);
  r=fresh();SystemClock.now=2500;r.expireTurn.run();check(!r.turnPlacemark.visible && r.laneVisible);
  r=fresh();SystemClock.now=2600;r.expire.run();check(!r.laneVisible && !r.turnPlacemark.visible);
  r=fresh();SystemClock.now=1100;r.update(true,1100,r.latest,new PrimaryTurnSample(),3); // Same-identity meter revision stays visible.
  check(r.laneVisible && r.turnPlacemark.visible);
  r=fresh();r.enabled=false;r.render();check(!r.laneVisible && !r.turnPlacemark.visible);
  r=fresh();SystemClock.now=2000;r.turnSample.sampledAt=2000;r.turnPlacemark.imageExpiry=2500;
  r.render();check(r.main.delay==500); // Old shown/pending evidence expires before current metre proof.
  r=fresh();SystemClock.now=1401;r.turnPlacemark.imageExpiry=1400;
  r.render();check(r.main.delay==1);
  r.expireTurn.run();check(r.main.delay==1099 && r.invalidations==2); // No busy-loop during throttle.
 }
}
'''
        methods.append(("CALLBACK", callback[callback.index("{"):]))
        for key, value in methods:
            java = java.replace(f"__{key}__", value)
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "LaneWithdrawalReplay.java"
            path.write_text(java)
            subprocess.run(["java", "com.sun.tools.javac.Main", "-d", directory, str(path)], check=True)
            subprocess.run(["java", "-cp", directory, "LaneWithdrawalReplay"], check=True)
