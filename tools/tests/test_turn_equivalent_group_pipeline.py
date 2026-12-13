"""Native factory -> production pixel observer -> frozen main-card consumer.

Only Android/native interfaces and pixels are fixtures. The texture registry,
command capture, asynchronous observer/matcher, sample and consumer are real code.
This complements unit boundaries; it does not simulate the physical KX11 renderer.
"""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from test_primary_turn_observer import JAVA as OBSERVER_FIXTURES
from test_turn_command_freshness import ROOT, SOURCES as COMMAND_FIXTURES


SOURCES = dict(COMMAND_FIXTURES)
SOURCES.pop('ru/natro/navigation/FreshnessReplay.java')
for name, body in OBSERVER_FIXTURES.items():
    if name not in {
        'ru/natro/navigation/PrimaryTurnReplay.java',
        'ru/natro/navigation/StockTurnTextures.java',
        'android/os/Looper.java', 'android/view/View.java',
        'android/view/ViewGroup.java', 'android/app/Activity.java',
        'android/view/Window.java', 'android/content/Context.java',
    }:
        SOURCES[name] = body

SOURCES['android/view/View.java'] = SOURCES['android/view/View.java'].replace(
    'public int getWidth(){return 30;}public int getHeight(){return 40;}',
    'public int width=30,height=40;public boolean shown=true,attached=true;'
    'public int getWidth(){return width;}public int getHeight(){return height;}'
    'public boolean isShown(){return shown;}public boolean isAttachedToWindow(){return attached;}')
SOURCES['android/graphics/Bitmap.java'] = SOURCES['android/graphics/Bitmap.java'].replace(
    'public int getWidth(){return w;}',
    'public boolean sameAs(Bitmap other){return w==other.w&&h==other.h&&java.util.Arrays.equals(pixels,other.pixels);}'
    'public int getWidth(){return w;}')
SOURCES['android/app/Activity.java'] = SOURCES['android/app/Activity.java'].replace(
    'public class Activity {', 'public class Activity extends android.content.ContextWrapper {')
SOURCES['android/view/Window.java'] = SOURCES['android/view/Window.java'].replace(
    'public class Window {',
    'public class Window {public WindowManager.LayoutParams lp=new WindowManager.LayoutParams();'
    'public WindowManager.LayoutParams getAttributes(){return lp;}')
SOURCES['com/yandex/runtime/image/ImageProvider.java'] = '''package com.yandex.runtime.image;
public class ImageProvider {
 public android.graphics.Bitmap image=new android.graphics.Bitmap(32,24);
 public android.graphics.Bitmap getImage(){return image;}
}'''
SOURCES['ru/yandex/yandexnavi/ui/guidance/context/ManeuverBalloonViewImpl.java'] = SOURCES[
    'ru/yandex/yandexnavi/ui/guidance/context/ManeuverBalloonViewImpl.java'].replace(
    'p.image.version=distance.hashCode();',
    'ru.natro.navigation.GroupPipelineReplay.paintNative(p.image,distance);').replace(
    'getLaneItemsView(){return laneView;}',
    'getLaneItemsView(){ru.natro.navigation.GroupPipelineReplay.freezeHook(this);return laneView;}').replace(
    'setDistance(String d,String u){distance=d;}',
    'setDistance(String d,String u){distance=d;'
    'if(ru.natro.navigation.GroupPipelineReplay.setterFailure!=null)throw ru.natro.navigation.GroupPipelineReplay.setterFailure;}')
SOURCES['ru/natro/navigation/GroupPipelineReplay.java'] = '''package ru.natro.navigation;
import java.util.*;import java.util.concurrent.atomic.AtomicInteger;
import android.graphics.*;import android.os.*;import android.view.*;import org.json.*;
import com.yandex.mapkit.geometry.Point;import com.yandex.runtime.view.PlatformGLSurfaceView;
import com.yandex.navikit.ui.balloons.BalloonFactory;
import com.yandex.navikit.ui.guidance.context.Turn;import com.yandex.navikit.resources.ResourceId;
import ru.yandex.yandexnavi.ui.guidance.context.*;
import ru.natro.navigation.NavigatorStatePublisher.*;
public class GroupPipelineReplay {
 public static final class Projected {
  public float getX(){return 120;}public float getY(){return 60;}
 }
 public static final class Window {
  public int width(){return 240;}public int height(){return 100;}
  public Projected worldToScreen(Point point){return new Projected();}
 }
 public static final class MapView extends ViewGroup {
  final Window window;MapView(Window window){this.window=window;width=240;height=100;}
  public Window getMapWindow(){return window;}
 }
 static class Factory implements BalloonFactory {
  final ManeuverBalloonViewImpl single=new ManeuverBalloonViewImpl();
  final LaneAndManeuverBalloonViewImpl combined=new LaneAndManeuverBalloonViewImpl();
  public Turn createManeuverBalloonView(){return single;}
  public Turn createLaneAndManeuverBalloonView(boolean next){return combined;}
 }
 public static Object hookTarget;public static Runnable hook;public static boolean nativeVariation;
 public static RuntimeException setterFailure;
 public static void freezeHook(Object owner){if(owner==hookTarget&&hook!=null){Runnable r=hook;hook=null;r.run();}}
 public static void paintNative(Bitmap bitmap,String distance){
  Arrays.fill(bitmap.pixels,distance.equals("100")?0xff234aca:0xff236a4a);
  for(int y=3;y<19;y++)for(int x=3;x<29;x++)if(x%6==1||y==7)bitmap.pixels[y*32+x]=0xfff0f2ea;
  if(nativeVariation)bitmap.pixels[0]=0xff111111;
 }
 final Window window=new Window();final MapView view=new MapView(window);
 final Bitmap screen=new Bitmap(240,100);
 final NavigationFrame frame=new NavigationFrame();
 final RouteTurnFrame turn=new RouteTurnFrame("synthetic","RIGHT",1,1,0,1,.2);
 final AtomicInteger updates=new AtomicInteger();
 final PrimaryTurnObserver observer=new PrimaryTurnObserver(updates::incrementAndGet);
 final List<Factory> factories=new ArrayList<>();final List<Turn> owners=new ArrayList<>();
 PrimaryTurnSample proof;final String identity="maneuver:3:1:200000:RIGHT";
 static void check(boolean value,String why){if(!value)throw new AssertionError(why);}
 static String distance(String raw)throws Exception{return new JSONObject(raw).getJSONObject("main").getString("distance");}
 GroupPipelineReplay(boolean combined)throws Exception {
  SystemClock.now=10000;CommandsReplay.setup();
  addOwner(combined);SystemClock.now=10100;addOwner(combined);
  StockTurnTextures.Texture first=StockTurnTextures.forWindow(window).get(0);paintBuffer(first.bitmap);
  view.add(new PlatformGLSurfaceView(screen));SystemClock.now=10200;
  proof=completeCapture();
  check(proof!=null&&proof.ownerUnbound()&&proof.proofGroup.size()==2,"two real native owners create group proof");
  check(proof.forMap()==null,"group never authorizes representative map artwork");
 }
 PrimaryTurnSample completeCapture()throws Exception {
  check(poll()==null,"no proof before asynchronous pixel capture");
  int before=updates.get();long end=System.nanoTime()+2_000_000_000L;
  while(updates.get()==before&&System.nanoTime()<end){
   for(PixelCopy.Request request:new ArrayList<>(PixelCopy.requests))if(!request.delivered)request.finish(0);
   Handler.drain();Thread.sleep(1);
  }
  check(updates.get()>before,"actual observer completes capture on worker");return poll();
 }
 void paintBuffer(Bitmap bitmap){
  int left=120-bitmap.w/2,top=60-bitmap.h;
  for(int y=0;y<bitmap.h;y++)System.arraycopy(bitmap.pixels,y*bitmap.w,
    screen.pixels,(top+y)*screen.w+left,bitmap.w);
 }
 void addOwner(boolean combined){
  Factory factory=new Factory();factories.add(factory);
  BalloonFactory wrapped=(BalloonFactory)StockTurnTextures.replayLegacyFactory(window,factory);
  Turn owner=combined?wrapped.createLaneAndManeuverBalloonView(false):wrapped.createManeuverBalloonView();owners.add(owner);
  if(combined)owner.setItems(Arrays.asList(new CommandsReplay.Lane(),new CommandsReplay.Lane()));
  owner.setManeuverImage(new ResourceId("context_ra_turn_right"));
  owner.setNextRoadName("Synthetic shared road");owner.setDistance("100","м");owner.createTexture();
 }
 PrimaryTurnSample poll(){return observer.observe(view,window,3,Collections.singletonList(turn),null,frame);}
 String consume(){return StockTurnTextures.currentCard(window,3,true,identity,proof,SystemClock.now);}
 void mainCardAndNewFixedOrdering()throws Exception {
  String card=consume();check(distance(card).equals("100"),"actual native payload reaches main card");
  check(new JSONObject(card).getLong("sourceUpdatedAtElapsedMs")==10000,"conservative native command time survives full pipeline");
  check(new JSONObject(card).getLong("sourceCommandRevision")==proof.proofGroup.get(0).commandRevision,"native revision paired with native time");
  check(StockTurnTextures.currentCard(window,3,true,identity,null,SystemClock.now).isEmpty(),"group cannot create arbitrary live binding");
  SystemClock.now=10300;CommandsReplay.send(CommandsReplay.owner);
  String fixed=CommandsReplay.external(identity).toString();
  check(distance(StockManeuverCommands.freshest(fixed,consume())).equals("600"),"new fixed command wins over old pixels sampled later");
  SystemClock.now=proof.sampledAt+1500;check(consume().isEmpty(),"original group sample expiry preserved");
 }
 void newCompetitorBeforeConsume()throws Exception {
  check(!consume().isEmpty(),"initial group valid");addOwner(false);
  check(consume().isEmpty(),"new unproved competitor after actual proof invalidates consumer immediately");
 }
 void memberMutationBeforeConsume()throws Exception {
  owners.get(0).setDistance("90","м");
  check(consume().isEmpty(),"member mutation after pixel proof cannot publish old group");
 }
 void changedTextureBeforeConsume()throws Exception {
  nativeVariation=true;owners.get(1).createTexture();
  check(consume().isEmpty(),"new same-owner texture requires new complete group proof");
 }
 void distanceChangedAndRestored()throws Exception {
  owners.get(0).setDistance("99","м");owners.get(0).setDistance("100","м");
  check(consume().isEmpty(),"distance ABA cannot resurrect revoked frozen group");
 }
 void screenSaverChangedAndRestored()throws Exception {
  owners.get(1).setScreenSaverModeEnabled(true);owners.get(1).setScreenSaverModeEnabled(false);
  check(consume().isEmpty(),"screensaver ABA cannot resurrect revoked frozen group");
 }
 void identicalNativeSettersPreserveGroup()throws Exception {
  owners.get(0).setDistance("100","м");owners.get(1).setScreenSaverModeEnabled(false);
  check(distance(consume()).equals("100"),"identical native setters leave common displayed content valid");
 }
 void reentrantEarlierMemberMutation()throws Exception {
  hookTarget=factories.get(1).combined;hook=()->owners.get(0).setDistance("90","м");
  check(consume().isEmpty(),"earlier member mutated while later member freezes invalidates whole snapshot");
 }
 void originalFailureCannotRestoreStaleCommands()throws Exception {
  RuntimeException expected=new IllegalStateException("synthetic partial native mutation");setterFailure=expected;
  try {owners.get(0).setDistance("90","м");throw new AssertionError("native failure must propagate");}
  catch(RuntimeException actual){check(actual==expected,"original native exception identity preserved");}
  finally {setterFailure=null;}
  check(factories.get(0).single.distance.equals("90"),"delegate mutated before throwing");
  check(consume().isEmpty(),"failed native setter cannot leave old proof usable");
  paintBuffer(owners.get(0).createTexture().getImage());observer.clear();proof=completeCapture();
  check(consume().isEmpty(),"new pixels without successful failed-field observation cannot revive stale cached command");
  owners.get(0).setDistance("90","м");paintBuffer(owners.get(0).createTexture().getImage());
  observer.clear();proof=completeCapture();
  check(distance(consume()).equals("90"),"successful replacement command plus fresh proof restores usable content");
 }
 public static void main(String[] args)throws Exception {
  boolean combined=args[0].equals("reentrantEarlierMemberMutation");
  GroupPipelineReplay replay=new GroupPipelineReplay(combined);
  GroupPipelineReplay.class.getDeclaredMethod(args[0]).invoke(replay);
 }
}'''


class EquivalentGroupPipelineTest(unittest.TestCase):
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
        production = ['TurnCommandDistance', 'StockTurnTextures', 'CommandResources', 'StockManeuverCommands',
                      'ManeuverDestinationVisibility', 'PrimaryTurnSample',
                      'PrimaryTurnObserver', 'StockTurnPixelMatcher', 'ReflectMethods']
        compiler = [shutil.which('javac')] if shutil.which('javac') else ['java', 'com.sun.tools.javac.Main']
        subprocess.run(compiler + ['-cp', jar, '-d', str(out), *paths,
                                  *[str(mod / (name + '.java')) for name in production]], check=True)
        cls.classpath = str(out) + os.pathsep + jar

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, case):
        subprocess.run(['java', '-cp', self.classpath,
                        'ru.natro.navigation.GroupPipelineReplay', case], check=True, timeout=10)

    def test_real_group_reaches_main_card_with_native_ordering(self):
        self.replay('mainCardAndNewFixedOrdering')

    def test_new_competitor_between_proof_and_consumer_revokes_group(self):
        self.replay('newCompetitorBeforeConsume')

    def test_member_mutation_between_proof_and_consumer_revokes_group(self):
        self.replay('memberMutationBeforeConsume')

    def test_new_texture_between_proof_and_consumer_requires_new_proof(self):
        self.replay('changedTextureBeforeConsume')

    def test_reentrant_cross_member_mutation_revokes_whole_group(self):
        self.replay('reentrantEarlierMemberMutation')

    def test_distance_aba_cannot_restore_old_group(self):
        self.replay('distanceChangedAndRestored')

    def test_screensaver_aba_cannot_restore_old_group(self):
        self.replay('screenSaverChangedAndRestored')

    def test_identical_native_setters_preserve_current_group(self):
        self.replay('identicalNativeSettersPreserveGroup')

    def test_partial_native_failure_cannot_restore_stale_cached_commands(self):
        self.replay('originalFailureCannotRestoreStaleCommands')
