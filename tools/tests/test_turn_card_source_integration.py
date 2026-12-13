"""Compose real source-pixel association, live commands and destination card policy.

Only platform/native objects are synthetic. No mock supplies a PrimaryTurnSample,
source binding, history selection or command payload to the production chain.
"""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from test_primary_turn_observer import JAVA as PIXEL_SOURCES
from test_turn_command_freshness import SOURCES as COMMAND_SOURCES

ROOT = Path(__file__).resolve().parents[2]
SOURCES = dict(COMMAND_SOURCES)
SOURCES.update(PIXEL_SOURCES)
for unit in ('StockTurnTextures', 'PrimaryTurnReplay', 'FreshnessReplay'):
    SOURCES.pop('ru/natro/navigation/' + unit + '.java', None)
SOURCES['android/os/Looper.java'] = COMMAND_SOURCES['android/os/Looper.java']
SOURCES['android/content/Context.java'] = COMMAND_SOURCES['android/content/Context.java']
SOURCES['android/view/ViewGroup.java'] = COMMAND_SOURCES['android/view/ViewGroup.java']
SOURCES['android/view/View.java'] = '''package android.view;
import android.content.*;import android.content.res.*;
public class View implements ViewParent {
 public static int VISIBLE=0;public int visibility,id;public ViewParent parent;
 public boolean shown=true,attached=true;public int width=240,height=100;
 public Resources getResources(){return new Resources();}public Context getContext(){return new Context();}
 public int getVisibility(){return visibility;}public float getAlpha(){return 1;}public ViewParent getParent(){return parent;}
 public int getWidth(){return width;}public int getHeight(){return height;}
 public boolean isShown(){return shown;}public boolean isAttachedToWindow(){return attached;}
 public View findViewById(int id){return this.id==id?this:null;}
 public ViewGroup.LayoutParams getLayoutParams(){return new ViewGroup.MarginLayoutParams();}
}'''
SOURCES['android/view/Window.java'] = '''package android.view;public class Window {
 public final WindowManager.LayoutParams lp=new WindowManager.LayoutParams();
 public ViewGroup root=new ViewGroup();public View getDecorView(){return root;}
 public WindowManager.LayoutParams getAttributes(){return lp;}
}'''
SOURCES['android/app/Activity.java'] = '''package android.app;public class Activity extends android.content.ContextWrapper {
 public boolean destroyed;public android.view.Window window=new android.view.Window();
 public android.view.Window w=window;public android.view.Window getWindow(){return window;}
 public boolean isFinishing(){return false;}public boolean isDestroyed(){return destroyed;}
}'''
SOURCES['android/graphics/Bitmap.java'] = PIXEL_SOURCES['android/graphics/Bitmap.java'].replace(
    'public enum Config',
    'public boolean sameAs(Bitmap b){return b!=null&&w==b.w&&h==b.h&&java.util.Arrays.equals(pixels,b.pixels);}\n    public enum Config')
SOURCES['com/yandex/runtime/image/ImageProvider.java'] = '''package com.yandex.runtime.image;
public class ImageProvider {public android.graphics.Bitmap image;public android.graphics.Bitmap getImage(){return image;}}
'''
SOURCES['com/yandex/mapkit/ScreenPoint.java'] = '''package com.yandex.mapkit;public class ScreenPoint {
 public float getX(){return 0;}public float getY(){return 0;}}
'''
SOURCES['ru/yandex/yandexnavi/ui/guidance/context/ManeuverBalloonViewImpl.java'] = '''package ru.yandex.yandexnavi.ui.guidance.context;
public class ManeuverBalloonViewImpl extends android.view.ViewGroup implements com.yandex.navikit.ui.guidance.context.Turn {
 public String distance="",road="",image="";public int textures;public android.view.ViewGroup laneView=new android.view.ViewGroup();
 public android.view.ViewGroup getLaneItemsView(){return laneView;}public android.view.View getView(){return this;}
 public com.yandex.mapkit.ScreenPoint getAnchor(){return new com.yandex.mapkit.ScreenPoint();}
 public void setDistance(String d,String u){distance=d;}public void setNextRoadName(String r){road=r;}
 public void setManeuverImage(com.yandex.navikit.resources.ResourceId r){image=r.getInternalId();}
 public void setItems(java.util.List<?> items){laneView.children.clear();for(Object item:items)laneView.add(new android.view.View());}
 public void setDirectionSignItems(java.util.List<?> items){}public void setScreenSaverModeEnabled(boolean b){}
 public com.yandex.runtime.image.ImageProvider createTexture(){
  textures++;com.yandex.runtime.image.ImageProvider p=new com.yandex.runtime.image.ImageProvider();
  p.image=new android.graphics.Bitmap(32,24);java.util.Arrays.fill(p.image.pixels,0xff234aca);
  java.util.Random random=new java.util.Random((distance+road+image+laneView.getChildCount()).hashCode());
  for(int y=3;y<21;y++)for(int x=3;x<29;x++)if(random.nextBoolean())p.image.pixels[y*32+x]=0xfff0f2ea;
  return p;
 }
}'''
SOURCES['ru/natro/navigation/TurnCardIntegrationReplay.java'] = '''package ru.natro.navigation;
import java.util.*;import java.util.concurrent.atomic.AtomicInteger;
import android.graphics.*;import android.os.*;import android.view.*;import org.json.*;
import com.yandex.mapkit.geometry.Point;import com.yandex.runtime.view.PlatformGLSurfaceView;
import com.yandex.navikit.ui.balloons.BalloonFactory;import com.yandex.navikit.ui.guidance.context.Turn;
import com.yandex.navikit.resources.ResourceId;import ru.yandex.yandexnavi.ui.guidance.context.*;
import ru.natro.navigation.NavigatorStatePublisher.*;
public class TurnCardIntegrationReplay {
 public static final class Projected {final float x,y;Projected(float a,float b){x=a;y=b;}public float getX(){return x;}public float getY(){return y;}}
 public static final class Window {
  int cameraDy;
  public int width(){return 240;}public int height(){return 100;}
  public Projected worldToScreen(Point p){return new Projected((float)p.longitude,(float)p.latitude+cameraDy);}
 }
 static class Factory implements BalloonFactory {
  final ManeuverBalloonViewImpl single=new ManeuverBalloonViewImpl();
  final LaneAndManeuverBalloonViewImpl combined=new LaneAndManeuverBalloonViewImpl();
  public Turn createManeuverBalloonView(){return single;}
  public Turn createLaneAndManeuverBalloonView(boolean next){return combined;}
 }
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 final Window window=new Window();final ViewGroup map=new ViewGroup();final Bitmap screen=new Bitmap(240,100);
 final NavigationFrame frame=new NavigationFrame();final AtomicInteger refreshes=new AtomicInteger();
 final PrimaryTurnObserver observer=new PrimaryTurnObserver(refreshes::incrementAndGet);
 final RouteTurnFrame first=new RouteTurnFrame("first","RIGHT",24,32,0,10,0);
 final RouteTurnFrame target=new RouteTurnFrame("target","RIGHT",32,104,0,11,0);
 final String identity="maneuver:3:11:0:RIGHT",nextIdentity="maneuver:3:12:0:RIGHT";
 final Factory factory=new Factory();final BalloonFactory wrapped;
 Turn nativeView;StockTurnTextures.Texture old;long epoch=3;
 List<RouteTurnFrame> turns=Arrays.asList(first,target);
 TurnCardIntegrationReplay(){
  SystemClock.now=10000;CommandsReplay.setup();CommandsReplay.owner.isViewContentVisible=false;
  CommandsReplay.owner.visibility=8;map.add(new PlatformGLSurfaceView(screen));
  wrapped=(BalloonFactory)StockTurnTextures.replayLegacyFactory(window,factory);nativeView=wrapped.createManeuverBalloonView();
 }
 void prepareHistory()throws Exception {
  check(CommandsReplay.external(identity).getBoolean("visible"),"initial fixed command binds to current identity");
  SystemClock.now+=1600;
  nativeView.setManeuverImage(new ResourceId("context_ra_turn_right"));nativeView.setNextRoadName("Current native road");
  nativeView.setDistance("100","м");nativeView.createTexture();old=StockTurnTextures.forWindow(window).get(0);
  paint(target,old);SystemClock.now+=100;
  nativeView.setDistance("90","м");nativeView.createTexture();
  check(!CommandsReplay.external(identity).getBoolean("visible"),"fixed native source is hidden and stale");
  check(StockTurnTextures.currentCard(window,3,true,identity,null,SystemClock.now).isEmpty(),"native owner unbound until actual pixel measurement");
 }
 void paint(RouteTurnFrame at,StockTurnTextures.Texture art){
  int x=(int)at.longitude,y=(int)at.latitude;Bitmap b=art.bitmap;
  for(int row=0;row<b.h;row++)System.arraycopy(b.pixels,row*b.w,screen.pixels,(y+row)*screen.w+x,b.w);
 }
 PrimaryTurnSample poll(){return observer.observe(map,window,epoch,turns,null,frame);}
 void complete()throws Exception {
  int before=refreshes.get();long end=System.nanoTime()+2_000_000_000L;
  while(refreshes.get()==before&&System.nanoTime()<end){
   for(PixelCopy.Request r:new ArrayList<>(PixelCopy.requests))if(!r.delivered)r.finish(0);
   Handler.drain();Thread.sleep(1);
  }
  check(refreshes.get()>before,"completed production pixel matcher refreshes observer");
 }
 String source(PrimaryTurnSample proof){return StockTurnTextures.currentCard(window,3,true,identity,proof,SystemClock.now);}
 static String distance(String card)throws Exception{return new JSONObject(card).getJSONObject("main").getString("distance");}
 void initialLagAndLiveCard()throws Exception {
  prepareHistory();check(poll()==null,"no prior proof supplied");complete();PrimaryTurnSample proof=poll();
  check(proof!=null&&proof.texture==old&&proof.turn==target,"first proof comes from freshly measured previous GPU texture");
  String selected=StockManeuverCommands.freshest(CommandsReplay.external(identity).toString(),source(proof));
  check(distance(selected).equals("90"),"same owner supplies newest native distance, not historical pixels' 100");
  String root=new JSONObject().put("maneuverIdentity",identity).put("maneuverCardJson",selected).toString();
  JSONObject routed=new JSONObject(new JSONObject(ManeuverDestinationVisibility.apply(root,"","")).getString("maneuverCardJson"));
  check(routed.getBoolean("visible")&&routed.getBoolean("hudVisible")&&routed.getBoolean("clusterVisible"),"primary card stays visible with turn unavailable on both destinations");
  SystemClock.now+=1600;nativeView.setDistance("70","м");nativeView.setNextRoadName("Current native road");
  selected=StockManeuverCommands.freshest(CommandsReplay.external(identity).toString(),source(null));
  check(distance(selected).equals("70")&&new JSONObject(selected).getJSONObject("main").getString("nextRoad").equals("Current native road"),"live native commands continue after source proof expires without HUD visibility or new texture");
  check(factory.single.textures==2,"live update did not synthesize or request native texture");
  check(StockTurnTextures.currentCard(window,3,true,nextIdentity,null,SystemClock.now).isEmpty(),"next same-arrow turn cannot inherit owner association");
  check(source(null).isEmpty(),"turn change permanently clears old binding");
 }
 void initialAmbiguityRejected()throws Exception {
  prepareHistory();paint(first,old);poll();complete();check(poll()==null,"old native texture at two route points is ambiguous");
  check(source(null).isEmpty(),"ambiguous historical source never creates live card");
 }
 void upperEdgeHandoffPublishesLiveCard()throws Exception {
  prepareHistory();
  StockTurnTextures.Texture current=StockTurnTextures.forWindow(window).get(0);
  Arrays.fill(screen.pixels,0xff040506);
  paint(new RouteTurnFrame("drawn","RIGHT",0,104,0,11,0),current);
  window.cameraDy=-36;
  check(poll()==null,"current native owner must still wait for captured pixels");
  complete();PrimaryTurnSample proof=poll();
  check(proof!=null&&proof.turn==target&&proof.texture==current,"full upper-edge frame binds the correct same-arrow turn");
  long owner=StockTurnTextures.diagnosticSourceToken(current);
  check(owner>0&&NavigationBridgeClient.diagnostics.stream().anyMatch(d->d.contains("; upper_edge_source="+owner+";")),
      "proof diagnostic uses the same process-local native owner token as source summaries");
  nativeView.setDistance("80","м");
  String selected=StockManeuverCommands.freshest(CommandsReplay.external(identity).toString(),source(proof));
  check(distance(selected).equals("80"),"current native distance reaches the existing primary card after handoff");
  String root=new JSONObject().put("maneuverIdentity",identity).put("maneuverCardJson",selected).toString();
  JSONObject routed=new JSONObject(new JSONObject(ManeuverDestinationVisibility.apply(root,"","")).getString("maneuverCardJson"));
  check(routed.getBoolean("visible")&&routed.getBoolean("hudVisible")&&routed.getBoolean("clusterVisible"),
      "the existing primary card is available to both destinations");
  check(StockTurnTextures.currentCard(window,3,true,"maneuver:3:10:0:RIGHT",proof,SystemClock.now).isEmpty(),
      "a different turn cannot inherit the edge proof");
 }
 void ownerReplacementDuringCopy()throws Exception {
  prepareHistory();poll();nativeView=wrapped.createManeuverBalloonView();
  nativeView.setManeuverImage(new ResourceId("context_ra_turn_right"));nativeView.setNextRoadName("Replacement");nativeView.setDistance("50","м");nativeView.createTexture();
  complete();check(poll()==null,"old source cannot complete proof after native owner replacement");
  check(source(null).isEmpty(),"replacement does not inherit removed source binding");
 }
 void routeAndWindowReset()throws Exception {
  prepareHistory();poll();complete();PrimaryTurnSample proof=poll();check(!source(proof).isEmpty(),"initial bound source");
  check(StockTurnTextures.currentCard(window,4,true,identity,proof,SystemClock.now).isEmpty(),"old epoch proof rejected");
  check(source(null).isEmpty(),"epoch transition clears binding");
  StockTurnTextures.clearWindow(window);check(source(proof).isEmpty(),"old pixel proof cannot revive detached native source");
  observer.clear();frame.routeActive=false;check(poll()==null,"inactive route clears observer too");
 }
 void structuralReuse(boolean combined)throws Exception {
  if(combined){
   nativeView=wrapped.createLaneAndManeuverBalloonView(false);
   nativeView.setItems(Arrays.asList(new CommandsReplay.Lane(),new CommandsReplay.Lane()));
  }
  prepareHistory();poll();complete();PrimaryTurnSample proof=poll();
  check(proof!=null&&!source(proof).isEmpty(),"previous current maneuver has genuine pixel association");
  if(combined)nativeView.setItems(Arrays.asList(new CommandsReplay.Lane(),new CommandsReplay.Lane()));
  else nativeView.setManeuverImage(new ResourceId("context_ra_turn_right"));
  nativeView.setDistance("1800","м");nativeView.setNextRoadName("Later same-arrow maneuver");
  check(source(null).isEmpty()&&source(proof).isEmpty(),"same-looking structural replacement rejects old pixel proof before Guidance advances");
  nativeView.createTexture();Arrays.fill(screen.pixels,0);
  RouteTurnFrame future=new RouteTurnFrame("future","RIGHT",40,176,0,12,0);
  turns=Arrays.asList(target,future);paint(future,StockTurnTextures.forWindow(window).get(0));
  SystemClock.now+=350;Handler.drain();poll();complete();PrimaryTurnSample nextProof=poll();
  check(nextProof!=null&&nextProof.turn==future,"fresh replacement pixels identify actual future route point");
  check(source(nextProof).isEmpty(),"future turn proof cannot be attached to previous Guidance identity");
  String next=StockTurnTextures.currentCard(window,3,true,nextIdentity,nextProof,SystemClock.now);
  check(distance(next).equals("1800")&&new JSONObject(next).getString("maneuverIdentity").equals(nextIdentity),"only current Guidance identity admits fresh replacement content");
 }
 void redundantStructure(boolean combined,boolean rapid)throws Exception {
  if(combined){nativeView=wrapped.createLaneAndManeuverBalloonView(false);
   nativeView.setItems(Arrays.asList(new CommandsReplay.Lane(),new CommandsReplay.Lane()));}
  prepareHistory();poll();
  // Redundant structural setters and distance updates arrive while the very first
  // PixelCopy is still in flight. Historical GPU pixels must still bind this owner.
  if(rapid)for(int i=0;i<6;i++){
   SystemClock.now+=50;
   if(combined)nativeView.setItems(Arrays.asList(new CommandsReplay.Lane(),new CommandsReplay.Lane()));
   else nativeView.setManeuverImage(new ResourceId("context_ra_turn_right"));
   nativeView.setDistance(Integer.toString(89-i),"м");nativeView.createTexture();
   check(source(null).isEmpty(),"commands do not invent initial association");
  }
  complete();PrimaryTurnSample proof=poll();
  check(proof!=null&&distance(source(proof)).equals(rapid?"84":"90"),"initial association survives redundant structural updates during capture");
  for(int i=0;i<8;i++){
   SystemClock.now+=rapid?50:350;Handler.drain();
   if(combined)nativeView.setItems(Arrays.asList(new CommandsReplay.Lane(),new CommandsReplay.Lane()));
   else nativeView.setManeuverImage(new ResourceId("context_ra_turn_right"));
   String expected=rapid?Integer.toString(83-i):"90";
   if(rapid)nativeView.setDistance(expected,"м");
   nativeView.createTexture();
   check(distance(source(null)).equals(expected),"redundant structural setter cannot interrupt live native distance "+i);
   if(!rapid){Arrays.fill(screen.pixels,0);paint(target,StockTurnTextures.forWindow(window).get(0));}
   int before=PixelCopy.requests.size();poll();if(PixelCopy.requests.size()>before)complete();
   PrimaryTurnSample current=poll();if(current!=null)proof=current;
   String live=source(current);
   check(distance(live).equals(expected),"GPU-lag observation cannot roll current native command back "+i);
   String root=new JSONObject().put("maneuverIdentity",identity).put("maneuverCardJson",live).toString();
   JSONObject routed=new JSONObject(new JSONObject(ManeuverDestinationVisibility.apply(root,"","")).getString("maneuverCardJson"));
   check(routed.getBoolean("visible")&&routed.getBoolean("hudVisible")&&routed.getBoolean("clusterVisible"),"both main cards remain while neither destination turn is available");
  }
 }
 void structuralRestoration(boolean ambiguous)throws Exception {
  prepareHistory();poll();complete();PrimaryTurnSample firstProof=poll();
  check(firstProof!=null&&!source(firstProof).isEmpty(),"initial exact source proof");
  nativeView.setNextRoadName("");nativeView.setNextRoadName("Current native road");nativeView.setDistance("70","м");
  check(source(null).isEmpty()&&source(firstProof).isEmpty(),"semantic restoration alone never reuses old proof");
  if(ambiguous)paint(first,old);
  SystemClock.now+=350;Handler.drain();poll();complete();PrimaryTurnSample proof=poll();
  if(ambiguous){check(proof==null&&source(null).isEmpty(),"restored raw candidate at two route points cannot bind");return;}
  check(proof!=null&&proof.turn==target&&proof.texture.associationRevision!=firstProof.texture.associationRevision,
    "original GPU pixels freshly establish restored structural generation at exact current turn");
  check(distance(source(proof)).equals("70"),"restored structural frame uses fresh native meters, not retained bitmap meters");
  nativeView.setNextRoadName("Later same-arrow maneuver");nativeView.setDistance("1800","м");nativeView.createTexture();
  RouteTurnFrame future=new RouteTurnFrame("future","RIGHT",40,176,0,12,0);turns=Arrays.asList(target,future);
  StockTurnTextures.Texture other=StockTurnTextures.forWindow(window).get(0);paint(future,other);
  check(source(proof).isEmpty(),"pooled same owner updated for other visible turn cannot feed old turn");
  nativeView.setNextRoadName("Current native road");nativeView.setDistance("60","м");
  check(source(null).isEmpty(),"pooled return to current turn requires another pixel measurement");
  SystemClock.now+=350;Handler.drain();poll();complete();PrimaryTurnSample returned=poll();
  check(returned!=null&&returned.turn==target&&distance(source(returned)).equals("60"),
    "pooled owner reacquires original current-turn pixels only after a new unique observation");
 }
 void restoredStructureWithFreshPixels()throws Exception {structuralRestoration(false);}
 void restoredStructureStillRejectsAmbiguity()throws Exception {structuralRestoration(true);}
 void repeatedImageSetterReacquires()throws Exception {redundantStructure(false,false);}
 void repeatedLaneSetterReacquires()throws Exception {redundantStructure(true,false);}
 void rapidImageSetterKeepsLiveCard()throws Exception {redundantStructure(false,true);}
 void rapidLaneSetterKeepsLiveCard()throws Exception {redundantStructure(true,true);}
 void sameArrowStructuralReuse()throws Exception {structuralReuse(false);}
 void sameLanesStructuralReuse()throws Exception {structuralReuse(true);}
 public static void main(String[] args)throws Exception {TurnCardIntegrationReplay replay=new TurnCardIntegrationReplay();TurnCardIntegrationReplay.class.getDeclaredMethod(args[0]).invoke(replay);}
}'''


class TurnCardSourceIntegrationTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        jar = os.environ.get('JSON_JAR', '')
        if not Path(jar).is_file():
            raise unittest.SkipTest('Set JSON_JAR to the org.json dependency')
        cls.temp = tempfile.TemporaryDirectory()
        out = Path(cls.temp.name)
        paths = []
        for name, body in SOURCES.items():
            path = out / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(body)
            paths.append(str(path))
        mod = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'
        compiler = [shutil.which('javac')] if shutil.which('javac') else ['java', 'com.sun.tools.javac.Main']
        production = ['PrimaryTurnObserver', 'PrimaryTurnSample', 'StockTurnPixelMatcher', 'ReflectMethods',
                      'TurnCommandDistance', 'StockTurnTextures', 'CommandResources', 'StockManeuverCommands', 'ManeuverDestinationVisibility']
        subprocess.run(compiler + ['-cp', jar, '-d', str(out), *paths,
                                   *[str(mod / (name + '.java')) for name in production]], check=True)
        cls.classpath = str(out) + os.pathsep + jar

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, case):
        subprocess.run(['java', '-cp', self.classpath, 'ru.natro.navigation.TurnCardIntegrationReplay', case], check=True)

    def test_upper_edge_handoff_publishes_live_card(self):
        self.replay('upperEdgeHandoffPublishesLiveCard')

    def test_publisher_anchor_opens_live_card_at_actual_route_turn(self):
        from test_route_annotation_anchor import compile_replay, publisher_fixture

        # Compose the real Windshield reader with the real pixel observer and card producer.
        # The rendered position is specified independently of the publisher's output.
        body = r'''
    public static void verifyHandoff() throws Exception {
        PublisherReplay publisher = new PublisherReplay();
        publisher.activeRoute = new Route("A", new Polyline(80));
        Windshield windshield = new Windshield();
        publisher.windshield = windshield;
        RoutePosition cursor = new RoutePosition("A", 0, 0, null);
        Point raw = new Point(50, 180);
        RoutePosition primary = new RoutePosition("A", 11, 0, raw);
        RoutePosition next = new RoutePosition("A", 62, 0, raw);
        windshield.events = Arrays.asList(new Event(primary), new Event(next));
        TurnCardIntegrationReplay r = new TurnCardIntegrationReplay();
        r.epoch = publisher.routeEpoch;
        r.turns = new ArrayList<>();
        for (RouteTurnFrame turn : publisher.readRouteTurns(cursor, 10)) {
            r.turns.add(new NavigatorStatePublisher.RouteTurnFrame(turn.id, turn.action,
                    turn.latitude, turn.longitude, turn.bearingDegrees, turn.routeSegmentIndex, turn.routeSegmentPosition));
        }
        String identity = publisher.manoeuvreIdentity("RIGHT", primary);
        String other = publisher.manoeuvreIdentity("RIGHT", next);
        expect(!identity.equals(other), "adjacent identical turns have distinct identities");
        r.nativeView.setManeuverImage(new com.yandex.navikit.resources.ResourceId("context_ra_turn_right"));
        r.nativeView.setNextRoadName("Native road");
        r.nativeView.setDistance("160","м");
        r.nativeView.createTexture();
        r.paint(new NavigatorStatePublisher.RouteTurnFrame("screen","RIGHT",50,91,0,11,0),
                StockTurnTextures.forWindow(r.window).get(0));
        expect(r.poll()==null, "no initial binding");
        r.complete();
        PrimaryTurnSample sample = r.poll();
        expect(sample!=null && identity.equals(sample.maneuverIdentity()),
                "pixels at the route anchor identify the primary native turn");
        r.nativeView.setDistance("140","м");
        String card = StockTurnTextures.currentCard(r.window,r.epoch,true,identity,sample,android.os.SystemClock.now);
        expect(r.distance(card).equals("140"), "handoff selects fresh native distance");
        expect(StockTurnTextures.currentCard(r.window,r.epoch,true,other,sample,android.os.SystemClock.now).isEmpty(),
                "a neighboring same-action turn cannot reuse primary proof");
    }
'''
        source = (ROOT / 'navigator-mod/src/main/java/ru/natro/navigation/NavigatorStatePublisher.java').read_text()
        harness = publisher_fixture(source).replace('    public static void main(', body + '    public static void main(')
        harness = harness.replace('new PublisherReplay().replay(args[0]);', 'verifyHandoff();')
        with tempfile.TemporaryDirectory() as tmp:
            compile_replay(Path(tmp), source, harness=harness, classpath=self.classpath)
            subprocess.run(['java', '-cp', tmp + os.pathsep + self.classpath,
                            'ru.natro.navigation.PublisherReplay'], check=True, timeout=10)

    def test_structural_restoration_measures_fresh_pixels(self):
        self.replay('restoredStructureWithFreshPixels')

    def test_structural_restoration_keeps_neighbor_ambiguity(self):
        self.replay('restoredStructureStillRejectsAmbiguity')

    def test_first_pixel_association_feeds_live_primary_card(self):
        self.replay('initialLagAndLiveCard')

    def test_same_arrow_neighbor_ambiguity(self):
        self.replay('initialAmbiguityRejected')

    def test_owner_replacement_during_capture(self):
        self.replay('ownerReplacementDuringCopy')

    def test_epoch_route_and_window_reset(self):
        self.replay('routeAndWindowReset')

    def test_same_arrow_changed_road_needs_new_structural_proof(self):
        self.replay('sameArrowStructuralReuse')

    def test_same_lanes_changed_road_needs_new_structural_proof(self):
        self.replay('sameLanesStructuralReuse')

    def test_repeated_equal_image_setter_reacquires(self):
        self.replay('repeatedImageSetterReacquires')

    def test_repeated_equal_lane_setter_reacquires(self):
        self.replay('repeatedLaneSetterReacquires')

    def test_rapid_redundant_image_setter_keeps_live_card(self):
        self.replay('rapidImageSetterKeepsLiveCard')

    def test_rapid_redundant_lane_setter_keeps_live_card(self):
        self.replay('rapidLaneSetterKeepsLiveCard')


if __name__ == '__main__':
    unittest.main()
