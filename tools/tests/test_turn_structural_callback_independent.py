"""Independent full-chain checks for fresh structural pixels during an async read.

Native/Android objects are synthetic; factory wrapping, command generations,
texture registry, observer, pixel matcher and main-card consumer are production.
The expected behavior follows the observed pixels and route identity, never a
manufactured PrimaryTurnSample. This is not a replay of a particular car frame.
"""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from test_primary_turn_callback_revisions import sources as async_fixtures
from test_turn_card_source_integration import SOURCES as BASE_FIXTURES, ROOT


PRODUCTION = ('PrimaryTurnObserver', 'PrimaryTurnSample', 'StockTurnPixelMatcher',
              'ReflectMethods', 'TurnCommandDistance', 'StockTurnTextures', 'CommandResources', 'StockManeuverCommands',
              'ManeuverDestinationVisibility')
CASES = (
    'fresh_road', 'fresh_empty_road', 'gpu_old_structure', 'no_native_texture',
    'wrong_action', 'future_turn', 'two_visible_turns', 'new_competitor',
    'owner_rewrapped', 'window_cleared', 'route_epoch', 'inactive_route',
    'expired_capture', 'old_proof_aba', 'arrow_aba', 'route_point_changed',
    'late_road_mutation', 'nonroad_aba_historical_texture',
)

INDEPENDENT_JAVA = r'''
 void independent(String scenario)throws Exception {
  prepareHistory();
  StockTurnTextures.Texture historical=StockTurnTextures.forWindow(window).get(0);
  if(scenario.equals("nonroad_aba_historical_texture")) {
   nativeView.setNextRoadName("Independent request road");nativeView.createTexture();
  }
  RouteTurnFrame future=new RouteTurnFrame("independent_future","RIGHT",40,176,0,12,0);
  if(scenario.equals("future_turn")||scenario.equals("two_visible_turns"))
   turns=Arrays.asList(target,future);
  Arrays.fill(screen.pixels,0);
  StockTurnTextures.Texture initial=StockTurnTextures.forWindow(window).get(0);
  paint(target,initial);
  check(poll()==null,"a current native candidate is not yet a measured source");
  if(scenario.equals("old_proof_aba")) {
   complete();PrimaryTurnSample previous=poll();
   check(previous!=null&&!source(previous).isEmpty(),"baseline proof really bound an owner");
   nativeView.setNextRoadName("Independent other road");
   nativeView.setNextRoadName("Current native road");nativeView.createTexture();
   check(source(previous).isEmpty()&&source(null).isEmpty(),
    "restored road text cannot resurrect revoked proof or binding");
   return;
  }
  long requestedAt=SystemClock.now;
  SystemClock.now+=50;
  if(scenario.equals("nonroad_aba_historical_texture")) {
   nativeView.setManeuverImage(new ResourceId("context_ra_turn_left"));
   nativeView.setManeuverImage(new ResourceId("context_ra_turn_right"));
   nativeView.setNextRoadName("Current native road");
   Arrays.fill(screen.pixels,0);paint(target,historical);
   complete();PrimaryTurnSample observed=poll();
   check(observed==null&&source(null).isEmpty(),
    "reboxed historical texture cannot hide non-road ABA during the queued capture");
   return;
  }
  String road=scenario.equals("fresh_empty_road")?"":"Independent updated road";
  nativeView.setNextRoadName(road);nativeView.setDistance("80","м");
  if(scenario.equals("wrong_action"))
   nativeView.setManeuverImage(new ResourceId("context_ra_turn_left"));
  if(scenario.equals("arrow_aba")) {
   nativeView.setManeuverImage(new ResourceId("context_ra_turn_left"));
   nativeView.setManeuverImage(new ResourceId("context_ra_turn_right"));
  }
  if(!scenario.equals("no_native_texture"))nativeView.createTexture();
  StockTurnTextures.Texture replacement=null;
  for(StockTurnTextures.Texture t:StockTurnTextures.forWindow(window))
   if(t.source==initial.source)replacement=t;
  if(!scenario.equals("gpu_old_structure")&&!scenario.equals("no_native_texture")) {
   check(replacement!=null,"test must supply an actual new native capture");
   Arrays.fill(screen.pixels,0);
   paint(scenario.equals("future_turn")?future:target,replacement);
   if(scenario.equals("two_visible_turns"))paint(future,replacement);
  }
  if(scenario.equals("new_competitor")) {
   Factory other=new Factory();
   BalloonFactory another=(BalloonFactory)StockTurnTextures.replayLegacyFactory(window,other);
   Turn competing=another.createManeuverBalloonView();
   competing.setManeuverImage(new ResourceId("context_ra_turn_right"));
   competing.setNextRoadName("Independent competing road");
   competing.setDistance("80","м");competing.createTexture();
  }
  if(scenario.equals("owner_rewrapped"))nativeView=wrapped.createManeuverBalloonView();
  if(scenario.equals("window_cleared"))StockTurnTextures.clearWindow(window);
  if(scenario.equals("route_epoch"))epoch=4;
  if(scenario.equals("route_point_changed"))turns=Arrays.asList(first,
   new RouteTurnFrame("target","RIGHT",33,104,0,11,0));
  if(scenario.equals("inactive_route"))frame.routeActive=false;
  if(scenario.equals("expired_capture"))SystemClock.now=requestedAt+1600;
  if(scenario.equals("late_road_mutation")) {
   Bitmap.entered=new java.util.concurrent.CountDownLatch(1);
   Bitmap.resume=new java.util.concurrent.CountDownLatch(1);
   for(PixelCopy.Request request:new ArrayList<>(PixelCopy.requests))
    if(!request.delivered){request.finish(0);break;}
   check(Bitmap.entered.await(2,java.util.concurrent.TimeUnit.SECONDS),"pixel worker reached deterministic barrier");
   nativeView.setNextRoadName("Independent later road");nativeView.createTexture();
   Bitmap.resume.countDown();
  }
  complete();PrimaryTurnSample observed=poll();
  if(scenario.equals("future_turn")) {
   check(observed!=null&&observed.turn==future,"fresh future pixels are measured at their own route position");
   check(source(observed).isEmpty(),"a future same-arrow turn cannot supply current main card");
   check(distance(StockTurnTextures.currentCard(window,3,true,nextIdentity,observed,SystemClock.now)).equals("80"),
    "only the matching current Guidance identity accepts the freshly proved future source");
   return;
  }
  if(!scenario.equals("fresh_road")&&!scenario.equals("fresh_empty_road")) {
   check(observed==null,"incomplete, changed-owner or unmatched capture must fail closed: "+scenario);
   check(source(null).isEmpty(),"a negative capture leaves no hidden live binding: "+scenario);
   return;
  }
  check(observed!=null&&observed.turn==target&&observed.texture==replacement,
   "fresh exact current structural pixels must acquire their own proof in the queued read");
  check(observed.sampledAt==requestedAt,"new structure does not renew capture time");
  String card=source(observed);JSONObject main=new JSONObject(card).getJSONObject("main");
  check(main.getString("distance").equals("80"),"new measured structure reaches real main-card consumer");
  check(main.optString("nextRoad","").equals(road),"new native road belongs to the same atomic payload");
  check(new JSONObject(card).getLong("sourceUpdatedAtElapsedMs")==requestedAt+50,
   "source command timestamp is the native setter time");
  SystemClock.now+=30;nativeView.setDistance("70","м");
  check(distance(source(null)).equals("70"),"only the newly proved owner supplies live metres");
  check(StockTurnTextures.currentCard(window,3,true,nextIdentity,observed,SystemClock.now).isEmpty(),
   "fresh structural proof does not relax the current maneuver identity");
 }
'''


def sources():
    result = dict(BASE_FIXTURES)
    result['android/view/PixelCopy.java'] = async_fixtures()['android/view/PixelCopy.java']
    name = 'ru/natro/navigation/TurnCardIntegrationReplay.java'
    marker = ' public static void main(String[] args)throws Exception {'
    assert marker in result[name]
    result[name] = result[name].replace(marker, INDEPENDENT_JAVA + marker)
    old = 'TurnCardIntegrationReplay.class.getDeclaredMethod(args[0]).invoke(replay);'
    assert old in result[name]
    result[name] = result[name].replace(old, 'replay.independent(args[0]);')
    return result


class StructuralCallbackIndependentTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        jar = os.environ.get('JSON_JAR', '')
        if not Path(jar).is_file():
            raise unittest.SkipTest('Set JSON_JAR to the org.json dependency')
        cls.temp = tempfile.TemporaryDirectory()
        out = Path(cls.temp.name)
        paths = []
        for name, body in sources().items():
            path = out / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(body)
            paths.append(str(path))
        source_root = Path(os.environ.get('CARD_INDEPENDENT_SOURCE_ROOT', ROOT))
        mod = source_root / 'navigator-mod/src/main/java/ru/natro/navigation'
        compiler = [shutil.which('javac')] if shutil.which('javac') else ['java', 'com.sun.tools.javac.Main']
        subprocess.run(compiler + ['-cp', jar, '-d', str(out), *paths,
                                 *[str(mod / (name + '.java')) for name in PRODUCTION]], check=True)
        cls.classpath = str(out) + os.pathsep + jar

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def case(self, name):
        subprocess.run(['java', '-cp', self.classpath,
                        'ru.natro.navigation.TurnCardIntegrationReplay', name], check=True, timeout=10)


for _case in CASES:
    setattr(StructuralCallbackIndependentTest, 'test_' + _case,
            lambda self, case=_case: self.case(case))


if __name__ == '__main__':
    unittest.main()
