"""Actual observer/producer diagnostics discriminate previously identical first-proof states."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
from test_turn_card_source_integration import SOURCES as BASE, ROOT


def sources():
    result = dict(BASE)
    key = 'ru/natro/navigation/TurnCardIntegrationReplay.java'
    result[key] = result[key].replace(' public static void main(', r'''
 public enum Accent { PRIMARY, SECONDARY }
 void emptyPayloadDiagnostic()throws Exception {
  nativeView.setManeuverImage(new ResourceId("context_ra_turn_right"));nativeView.createTexture();
  StockTurnTextures.Texture raw=StockTurnTextures.forWindow(window).get(0);paint(target,raw);
  poll();complete();PrimaryTurnSample proof=poll();
  check(proof!=null&&source(proof).isEmpty(),"real exact-current-turn proof has incomplete native payload");
  String d=StockTurnTextures.diagnostic(SystemClock.now);
  check(d.contains("proof_admission=empty_payload")&&d.contains("proof_current_identity=true")
    &&d.contains("proof_payload_mask=1")&&d.contains("invalid_payload=false"),"prebinding missing-distance reason is explicit");
 }
 void otherIdentityDiagnostic()throws Exception {
  nativeView=wrapped.createLaneAndManeuverBalloonView(false);
  nativeView.setItems(Arrays.asList(new CommandsReplay.Lane(),new CommandsReplay.Lane()));
  nativeView.setDistance("100","м");nativeView.createTexture();
  paint(target,StockTurnTextures.forWindow(window).get(0));turns=Collections.emptyList();
  LaneGuidanceFrame lane=new LaneGuidanceFrame();lane.id="test";lane.latitude=target.latitude;lane.longitude=target.longitude;lane.routeSegmentIndex=11;
  observer.observe(map,window,epoch,turns,lane,frame);complete();
  PrimaryTurnSample proof=observer.observe(map,window,epoch,turns,lane,frame);
  check(proof!=null&&source(proof).isEmpty(),"complete lane-site proof cannot bind current maneuver identity");
  String d=StockTurnTextures.diagnostic(SystemClock.now);
  check(d.contains("proof_admission=identity_mismatch")&&d.contains("proof_current_identity=false")
    &&d.contains("proof_action=LANE_SITE")&&d.contains("proof_payload_mask=0"),"identity and payload reasons remain distinct");
 }
 void compactAccentDiagnostic()throws Exception {
  nativeView.setAccent(Accent.SECONDARY);prepareHistory();poll();complete();PrimaryTurnSample proof=poll();
  check(proof!=null&&!source(proof).isEmpty()&&proof.texture.bitmap.w==24&&proof.texture.bitmap.h==18,"proxied native75percent texture produces main-card binding");
  String d=StockTurnTextures.diagnostic(SystemClock.now);
  check(d.contains("proof_admission=accepted_live")&&d.contains("proof_accent=secondary")
    &&d.contains("proof_size=24x18")&&d.contains("standalone:secondary:24x18:0:1"),"compact accent, actual size and native callback count visible without content");
  check(!d.contains("Current native road")&&!d.contains(identity),"diagnostic contains no native text or raw route identity");
 }
 public static void main(''')
    key = 'com/yandex/navikit/ui/guidance/context/Turn.java'
    result[key] = result[key].replace('public interface Turn {','public interface Turn { void setAccent(ru.natro.navigation.TurnCardIntegrationReplay.Accent a);')
    key = 'ru/yandex/yandexnavi/ui/guidance/context/ManeuverBalloonViewImpl.java'
    result[key] = result[key].replace(' public String distance=', ' public boolean compact; public void setAccent(ru.natro.navigation.TurnCardIntegrationReplay.Accent a){compact=a==ru.natro.navigation.TurnCardIntegrationReplay.Accent.SECONDARY;} public String distance=')
    result[key] = result[key].replace('new android.graphics.Bitmap(32,24)', 'new android.graphics.Bitmap(compact?24:32,compact?18:24)')
    result[key] = result[key].replace('for(int y=3;y<21;y++)for(int x=3;x<29;x++)if(random.nextBoolean())p.image.pixels[y*32+x]', 'for(int y=3;y<p.image.h-3;y++)for(int x=3;x<p.image.w-3;x++)if(random.nextBoolean())p.image.pixels[y*p.image.w+x]')
    return result


class CardAdmissionDiagnosticsTest(unittest.TestCase):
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
                 'StockTurnTextures', 'StockManeuverCommands', 'ManeuverDestinationVisibility']
        compiler = [shutil.which('javac')] if shutil.which('javac') else ['java', 'com.sun.tools.javac.Main']
        subprocess.run(compiler + ['-cp', jar, '-d', str(out), *paths,
                                  *[str(mod / (name + '.java')) for name in names]], check=True)
        cls.classpath = str(out) + os.pathsep + jar

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, name):
        subprocess.run(['java', '-cp', self.classpath, 'ru.natro.navigation.TurnCardIntegrationReplay',name], check=True, timeout=10)

    def test_empty_payload_is_distinct(self): self.replay('emptyPayloadDiagnostic')
    def test_wrong_current_identity_is_distinct(self): self.replay('otherIdentityDiagnostic')
    def test_native_compact_accent_and_size_are_observed(self): self.replay('compactAccentDiagnostic')


if __name__ == '__main__': unittest.main()
