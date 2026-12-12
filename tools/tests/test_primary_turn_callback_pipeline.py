"""Native command/texture -> async GPU advance -> actual main-card consumer."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from test_primary_turn_callback_revisions import sources as callback_sources
from test_turn_equivalent_group_pipeline import SOURCES as GROUP_SOURCES, ROOT


def sources():
    result = dict(GROUP_SOURCES)
    result['android/view/PixelCopy.java'] = callback_sources()['android/view/PixelCopy.java']
    key = 'ru/natro/navigation/GroupPipelineReplay.java'
    result[key] = result[key].replace(
        'addOwner(combined);SystemClock.now=10100;addOwner(combined);',
        'addOwner(combined);if(scenario.equals("callbackGroup")){SystemClock.now=10100;addOwner(combined);}')
    result[key] = result[key].replace('  proof=completeCapture();\n'
        '  check(proof!=null&&proof.ownerUnbound()&&proof.proofGroup.size()==2,"two real native owners create group proof");\n'
        '  check(proof.forMap()==null,"group never authorizes representative map artwork");', '')
    result[key] = result[key].replace(' public static void main(String[] args)throws Exception {', '''
 static String scenario;
 void callbackFirstProof()throws Exception{callback();}
 void callbackAssociation()throws Exception{callback();}
 void callbackBlank()throws Exception{callback();}
 void callbackGroup()throws Exception{callback();}
 void callback()throws Exception {
  check(poll()==null,"native source begins without any pixel proof or main binding");
  check(consume().isEmpty(),"main card must wait for real first proof");
  SystemClock.now=10250;
  for(Turn owner:owners){
   owner.setDistance("90","м");
   if(scenario.equals("callbackAssociation"))owner.setManeuverImage(new ResourceId("context_ra_turn_left"));
   owner.createTexture();
  }
  StockTurnTextures.Texture advanced=StockTurnTextures.forWindow(window).get(0);
  Arrays.fill(screen.pixels,0);
  if(!scenario.equals("callbackBlank"))paintBuffer(advanced.bitmap);
  proof=completeCapture();
  if(!scenario.equals("callbackFirstProof")) {
   check(proof==null&&consume().isEmpty(),"unproved pixels, association or revised group cannot bind live card");
   return;
  }
  check(proof!=null&&proof.texture==advanced&&!proof.ownerUnbound(),"actual factory revision acquires unique owner proof");
  check(proof.sampledAt==10200,"proof retains original request time despite newer native command");
  String card=consume();
  check(distance(card).equals("90"),"new GPU proof reaches actual native main-card consumer");
  check(new JSONObject(card).getLong("sourceUpdatedAtElapsedMs")==10250,"native command time is not replaced by capture time");
  SystemClock.now=10280;owners.get(0).setDistance("80","м");
  check(distance(consume()).equals("80"),"confirmed native owner supplies live metres after acquisition");
  check(StockTurnTextures.currentCard(window,4,true,"maneuver:4:1:200000:RIGHT",proof,SystemClock.now).isEmpty(),
   "proof and binding cannot cross route epoch");
 }
 public static void main(String[] args)throws Exception {
  scenario=args[0];''')
    return result


class CallbackRevisionPipelineTest(unittest.TestCase):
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
        production = ['TurnCommandDistance', 'StockTurnTextures', 'CommandResources', 'StockManeuverCommands', 'ManeuverDestinationVisibility',
                      'PrimaryTurnSample', 'StockTurnPixelMatcher', 'ReflectMethods']
        paths += [str(mod / (name + '.java')) for name in production]
        paths.append(os.environ.get('PRIMARY_TURN_OBSERVER_SOURCE', str(mod / 'PrimaryTurnObserver.java')))
        compiler = [shutil.which('javac')] if shutil.which('javac') else ['java', 'com.sun.tools.javac.Main']
        subprocess.run(compiler + ['-cp', jar, '-d', str(out), *paths], check=True)
        cls.classpath = str(out) + os.pathsep + jar

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def case(self, name):
        subprocess.run(['java', '-cp', self.classpath, 'ru.natro.navigation.GroupPipelineReplay', name],
                       check=True, timeout=10)

    def test_new_native_revision_reaches_main_card(self):
        self.case('callbackFirstProof')

    def test_association_blank_and_group_guards(self):
        for name in ['callbackAssociation', 'callbackBlank', 'callbackGroup']:
            with self.subTest(name=name):
                self.case(name)


if __name__ == '__main__':
    unittest.main()
