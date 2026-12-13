"""Native geometry changes inside an already requested PixelCopy footprint."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from test_turn_card_admission_diagnostics import sources as native_sources
from test_primary_turn_callback_revisions import sources as async_sources
from test_turn_card_source_integration import ROOT


def sources():
    result = native_sources()
    result['android/view/PixelCopy.java'] = async_sources()['android/view/PixelCopy.java']
    key = 'ru/natro/navigation/TurnCardIntegrationReplay.java'
    result[key] = result[key].replace('public int width(){return 240;}', 'int cameraDx; public int width(){return 240;}')
    result[key] = result[key].replace('new Projected((float)p.longitude,', 'new Projected((float)p.longitude+cameraDx,')
    result[key] = result[key].replace(' public static void main(', r'''
 void compactHandoff()throws Exception { sourceHandoff(true); }
 void expandedHandoff()throws Exception { sourceHandoff(false); }
 void sourceHandoff(boolean compactNext)throws Exception {
  RouteTurnFrame next=new RouteTurnFrame("next","RIGHT",36,205,0,12,0);
  turns=Arrays.asList(target,next);
  if(!compactNext)nativeView.setAccent(Accent.SECONDARY);
  prepareHistory();poll();complete();PrimaryTurnSample previous=poll();
  check(previous!=null&&previous.turn==target&&!source(previous).isEmpty(),"first native owner bound");
  Factory replacement=new Factory();
  Turn nextView=((BalloonFactory)StockTurnTextures.replayLegacyFactory(window,replacement)).createManeuverBalloonView();
  if(compactNext)nextView.setAccent(Accent.SECONDARY);
  nextView.setManeuverImage(new ResourceId("context_ra_turn_right"));nextView.setNextRoadName("Next native road");
  nextView.setDistance("65","м");nextView.createTexture();
  java.util.List<StockTurnTextures.Texture> textures=StockTurnTextures.forWindow(window);
  StockTurnTextures.Texture fresh=textures.get(textures.size()-1);
  check(fresh.bitmap.w==(compactNext?24:32),"incoming native layout is the requested size");
  Arrays.fill(screen.pixels,0);paint(next,fresh);window.cameraDx=18;turns=Collections.singletonList(next);
  SystemClock.now+=350;Handler.drain();
  check(StockTurnTextures.currentCard(window,3,true,nextIdentity,previous,SystemClock.now).isEmpty(),
      "passing old proof to new maneuver cannot bind it");
  poll();complete();PrimaryTurnSample proof=poll();
  check(proof!=null&&proof.turn==next&&proof.texture==fresh,"new full artwork was measured on the current capture");
  String card=StockTurnTextures.currentCard(window,3,true,nextIdentity,proof,SystemClock.now);
  check(distance(card).equals("65"),"new maneuver's own live distance reaches producer");
  String root=new JSONObject().put("maneuverIdentity",nextIdentity).put("maneuverCardJson",card).toString();
  JSONObject routed=new JSONObject(new JSONObject(ManeuverDestinationVisibility.apply(root,"","")).getString("maneuverCardJson"));
  check(routed.getBoolean("hudVisible")&&routed.getBoolean("clusterVisible"),"new source published to both configured destinations");
 }
 void compactDuringFirstCopy()throws Exception {
  prepareHistory();poll();long requested=SystemClock.now;
  SystemClock.now+=50;nativeView.setAccent(Accent.SECONDARY);
  nativeView.setDistance("80","м");nativeView.createTexture();
  StockTurnTextures.Texture current=StockTurnTextures.forWindow(window).get(0);
  Arrays.fill(screen.pixels,0);paint(target,current);complete();PrimaryTurnSample proof=poll();
  check(proof!=null&&proof.texture==current&&proof.turn==target,"new exact compact native bitmap inside captured region must establish first proof");
  check(proof.sampledAt==requested,"geometry callback preserves original capture timestamp");
  check(distance(source(proof)).equals("80"),"new compact proof reaches main-card producer");
  check(NavigationBridgeClient.diagnostics.stream().anyMatch(d->d.contains("callback_geometry_trials=2")),"accepted geometry trials are explicit");
  if(Boolean.getBoolean("natro.card.diagnostic"))for(String d:NavigationBridgeClient.diagnostics)
    if(d.startsWith("turn-proof "))System.out.println(d);
 }
 void unusablePatternDiagnostic()throws Exception {
  factory.single.blankTexture=true;prepareHistory();poll();complete();check(poll()==null,"flat native panel cannot prove identity");
  String d=NavigationBridgeClient.diagnostics.stream().filter(v->v.startsWith("turn-proof ")).findFirst().orElse("");
  check(d.contains("outcome=pattern_unusable")&&d.contains("pattern_ready_trials=0")
    &&d.contains("pattern_reject_mask=12")&&d.contains("pixel_mismatch_trials=0"),"known flat pattern is distinct from tested pixel mismatch");
 }
 void pixelMismatchDiagnostic()throws Exception {
  prepareHistory();Arrays.fill(screen.pixels,0);poll();complete();check(poll()==null,"missing native pixels cannot prove identity");
  String d=NavigationBridgeClient.diagnostics.stream().filter(v->v.startsWith("turn-proof ")).findFirst().orElse("");
  check(d.contains("outcome=pixel_mismatch")&&d.contains("pattern_rejected_trials=0")
    &&!d.contains("pixel_mismatch_trials=0"),"real prepared-pattern mismatch is explicit");
 }
 void clippedPreflightDiagnostic()throws Exception {
  prepareHistory();turns=Arrays.asList(new RouteTurnFrame("clipped","RIGHT",32,239,0,11,0));
  poll();check(PixelCopy.requests.isEmpty(),"clipped complete bitmap still cannot enter matching");
  String d=NavigationBridgeClient.diagnostics.stream().filter(v->v.startsWith("turn-acquisition ")).findFirst().orElse("");
  check(d.contains("outcome=no_eligible_trials")&&d.contains("turn_points=1")
    &&d.contains("clipped_excluded=2")&&d.contains("clipped_sides=4"),"all request variants and clipping side are diagnosed");
  for(int i=0;i<5;i++){SystemClock.now+=350;poll();}
  check(NavigationBridgeClient.diagnostics.stream().filter(v->v.startsWith("turn-acquisition ")).count()==1,"repeated preflight obeys shared two-second throttle");
  SystemClock.now+=350;poll();
  check(NavigationBridgeClient.diagnostics.stream().filter(v->v.startsWith("turn-acquisition ")).count()==2,"persisting preflight produces bounded summary");
  check(!d.contains("Current native road")&&!d.contains(identity),"preflight does not leak road text or maneuver identity");
 }
 void projectedOutsideDiagnostic()throws Exception {
  prepareHistory();turns=Arrays.asList(new RouteTurnFrame("outside","RIGHT",32,250,0,11,0));
  poll();check(PixelCopy.requests.isEmpty(),"outside anchor does not cause readback");
  check(NavigationBridgeClient.diagnostics.stream().anyMatch(d->d.startsWith("turn-acquisition ")
    &&d.contains("projection_outside=1")&&d.contains("candidate_pairs=0")&&d.contains("clipped_excluded=0")),"outside anchor is distinct from clipped body");
 }
 public static void main(''')
    key = 'ru/yandex/yandexnavi/ui/guidance/context/ManeuverBalloonViewImpl.java'
    result[key] = result[key].replace(' public boolean compact;', ' public boolean blankTexture; public boolean compact;')
    result[key] = result[key].replace('if(random.nextBoolean())', 'if(!blankTexture&&random.nextBoolean())')
    return result


class GeometryCallbackPipelineTest(unittest.TestCase):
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
        mod = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'
        names = ['PrimaryTurnObserver', 'PrimaryTurnSample', 'StockTurnPixelMatcher', 'ReflectMethods',
                 'TurnCommandDistance', 'StockTurnTextures', 'CommandResources', 'StockManeuverCommands', 'ManeuverDestinationVisibility']
        compiler = [shutil.which('javac')] if shutil.which('javac') else ['java', 'com.sun.tools.javac.Main']
        subprocess.run(compiler + ['-cp', jar, '-d', str(out), *paths,
                                  *[str(mod / (name + '.java')) for name in names]], check=True)
        cls.classpath = str(out) + os.pathsep + jar

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def test_acquires_new_owner_with_current_maneuver_on_both_destinations(self):
        for case in ['compactHandoff', 'expandedHandoff']:
            with self.subTest(case=case):
                self.replay(case)

    def test_compact_first_proof_during_copy(self):
        self.replay('compactDuringFirstCopy')

    def replay(self, name):
        subprocess.run(['java', '-cp', self.classpath, 'ru.natro.navigation.TurnCardIntegrationReplay',
                        name], check=True, timeout=10)

    def test_known_unusable_pattern_has_separate_reason(self): self.replay('unusablePatternDiagnostic')
    def test_prepared_pattern_mismatch_is_separate(self): self.replay('pixelMismatchDiagnostic')
    def test_clipped_preflight_and_throttle(self): self.replay('clippedPreflightDiagnostic')
    def test_outside_projection_is_distinct_from_clipped_body(self): self.replay('projectedOutsideDiagnostic')


if __name__ == '__main__':
    unittest.main()
