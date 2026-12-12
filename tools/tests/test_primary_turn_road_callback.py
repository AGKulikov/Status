"""Fresh current road texture across asynchronous capture; no old owner proof supplied."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
from test_turn_card_source_integration import SOURCES as BASE, ROOT
from test_primary_turn_callback_revisions import sources as async_sources


def sources():
    result = dict(BASE)
    result['android/view/PixelCopy.java'] = async_sources()['android/view/PixelCopy.java']
    key = 'ru/natro/navigation/TurnCardIntegrationReplay.java'
    result[key] = result[key].replace(' public static void main(', r'''
 void roadChangesDuringFirstCapture()throws Exception {
  prepareHistory();poll();
  SystemClock.now+=50;nativeView.setNextRoadName("Current road display updated");
  nativeView.setDistance("80","м");nativeView.createTexture();
  StockTurnTextures.Texture current=StockTurnTextures.forWindow(window).get(0);
  Arrays.fill(screen.pixels,0);paint(target,current);complete();PrimaryTurnSample proof=poll();
  check(proof!=null&&proof.texture==current&&proof.turn==target,"fresh current road texture must establish first binding despite request-time structural revision");
  check(proof.sampledAt==11700,"structural callback cannot renew original capture time");
  check(distance(source(proof)).equals("80"),"new road proof reaches actual main-card producer");
  check(new JSONObject(source(proof)).getJSONObject("main").getString("nextRoad").equals("Current road display updated"),"accepted native road is current command");
 }
 public static void main(''')
    return result


class RoadCallbackPipelineTest(unittest.TestCase):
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

    def test_current_road_revision_at_callback(self):
        subprocess.run(['java', '-cp', self.classpath, 'ru.natro.navigation.TurnCardIntegrationReplay',
                        'roadChangesDuringFirstCapture'], check=True, timeout=10)


if __name__ == '__main__':
    unittest.main()
