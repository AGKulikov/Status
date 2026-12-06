"""Execute production alternative-route invalidation before its deferred placement pass.

The lifecycle, fingerprints, reflection, and collection-clearing methods are extracted
unchanged. Native collections and rendered objects are controlled fixtures; rasterisation
and callout selection are covered by their separate tests, not reproduced here.
"""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_map_visibility_recovery import method, ROOT

SRC = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'

REPLAY = r'''package ru.natro.navigation;
import java.util.*;import java.lang.reflect.Method;
public class AlternativeLifecycleReplay {
 static final String OWNER="alternative_routes";
 static final long RETAINED_INPUT_RESCAN_MS=500;
 static class SystemClock {static long now=10000;static long uptimeMillis(){return now;}}
 static class StockAlternativePalette {static long version(){return 1;}}
 static class NavigationMapProfile {
  boolean showAlternativeRoutes=true;
  String alternativeRouteColor="",alternativeCalloutBackgroundColor="",alternativeCalloutTextColor="",alternativeCalloutBorderColor="";
  double alternativeRouteWidth=4,alternativeCalloutBorderWidthDp=1,alternativeCalloutTextSizeSp=14,
   alternativeCalloutCornerRadiusDp=8,alternativeCalloutHorizontalPaddingDp=8,
   alternativeCalloutVerticalPaddingDp=4,alternativeCalloutLeaderLengthDp=8;
  int alternativeCalloutScalePercent=100,alternativeCalloutOpacityPercent=100;
  int effectiveAlternativeRoutePriority(){return 20;}int effectiveAlternativeCalloutPriority(){return 21;}
  static float layerZ(int value){return value;}
 }
 static class MapObjectLayerFactory {static void setZIndex(Object collection,float z){}}
 static class Placement {
  boolean reserved;void clearOwner(String owner){check(OWNER.equals(owner),"unrelated owner cleared");reserved=false;}
 }
 public static class Route {
  final String id;final long geometryRevision;
  Route(String id){this.id=id;geometryRevision=1;}public String getRouteId(){return id;}
 }
 public static class Fork {
  final double time;Fork(double time){this.time=time;}
  public double distanceToFinish(){return 1000;}public double timeToFinish(){return time;}
 }
 public static class Alternative {
  final Route route=new Route("alternative");final Fork alternativeFork;
  Alternative(double time){alternativeFork=new Fork(time);}
  public Route getAlternative(){return route;}public Fork getForkPositionOnCurrentRoute(){return new Fork(100);}
  public Fork getForkPositionOnAlternative(){return alternativeFork;}
 }
 static class Pin {boolean visible=true,removed;}
 public static class CollectionFixture {
  final ArrayList<Pin> items=new ArrayList<>();int clears;
  Pin seed(){Pin p=new Pin();items.add(p);return p;}
  public void clear(){clears++;for(Pin p:items){p.visible=false;p.removed=true;}items.clear();}
 }
 final Placement placement=new Placement();final ArrayList<Object> markers=new ArrayList<>();
 final Set<String> reportedBuildFailures=new HashSet<>();
 Object polylineCollection=new CollectionFixture(),calloutCollection=new CollectionFixture();
 NavigationMapProfile profile=new NavigationMapProfile();Object activeRoute;
 List<?> alternatives=Collections.emptyList();boolean nightMode,renderDirty=true;
 long routeEpoch=Long.MIN_VALUE,dataFingerprint=Long.MIN_VALUE,appearanceFingerprint=Long.MIN_VALUE;
 Object lastInputAlternatives;int lastInputAlternativesSize=-1;
 String lastInputActiveRouteId="";long lastInputPaletteVersion=Long.MIN_VALUE,lastReflectedScanUptimeMs=Long.MIN_VALUE;
 Runnable placementInvalidationListener;int invalidations,renderCalls;
 Pin line,callout;List<Alternative> initial;
 // Native route geometry/text are unrelated to the lifecycle gate; keep them deterministic.
 private static long routeGeometryFingerprint(Object route){return ((Route)route).geometryRevision;}
 private static Object pointOrNull(Object fork){return null;}
 private static String sectionName(Object route,Object fork){return "";}
 // Any invocation outside an explicitly simulated owner pass fails the test.
 private void render(){renderCalls++;throw new AssertionError("render called before owner placement pass");}
 LIFECYCLE
 void setup(){
  setPlacementInvalidationListener(()->invalidations++);
  apply(profile,false);initial=new ArrayList<>(Arrays.asList(new Alternative(120)));
  update(7,new Route("current"),initial);
  // Seed objects that the preceding complete layout pass already committed.
  line=((CollectionFixture)polylineCollection).seed();callout=((CollectionFixture)calloutCollection).seed();
  markers.add(callout);placement.reserved=true;renderDirty=false;invalidations=0;
 }
 void assertRetained(String why){
  check(line.visible&&!line.removed&&callout.visible&&!callout.removed&&!markers.isEmpty()&&placement.reserved,why);
  check(renderCalls==0,"new native render escaped deferred pass");
 }
 void assertWithdrawn(String why){
  check(line.removed&&!line.visible&&callout.removed&&!callout.visible&&markers.isEmpty()&&!placement.reserved,why);
  check(((CollectionFixture)polylineCollection).items.isEmpty()&&((CollectionFixture)calloutCollection).items.isEmpty(),"native collection retained an object");
  check(renderCalls==0,"withdrawal also rendered a new candidate");
 }
 void sameCurrentRouteDefersWithoutBlanking(){
  setup();SystemClock.now+=10;update(7,new Route("current"),initial);
  assertRetained("retained-input fast path blanked current route");check(invalidations==0,"retained-input throttle lost");
  SystemClock.now+=10;update(7,new Route("current"),Arrays.asList(new Alternative(125)));
  assertRetained("new current-route timing blanked valid line before pass");
  check(renderDirty&&invalidations==1,"changed current data was not queued for the owner pass");
  NavigationMapProfile style=new NavigationMapProfile();style.alternativeCalloutTextSizeSp=20;
  apply(style,false);assertRetained("style-only change removed current route before pass");
 }
 void routeEpochImmediatelyWithdraws(){
  setup();SystemClock.now+=10;update(8,new Route("current"),initial);
  assertWithdrawn("epoch transition kept old route until pass");
  check(routeEpoch==8&&renderDirty&&invalidations==1,"new epoch was not queued after withdrawal");
 }
 void changedActiveRouteImmediatelyWithdraws(){
  setup();SystemClock.now+=10;update(7,new Route("replacement"),initial);
  assertWithdrawn("same-epoch active-route change kept old line");
  check(routeId(activeRoute).equals("replacement")&&renderDirty&&invalidations==1,"replacement route not queued");
 }
 void missingRouteAndClearDataImmediatelyWithdraw(){
  setup();SystemClock.now+=10;update(7,null,initial);assertWithdrawn("missing active route kept old visual");
  check(activeRoute==null&&renderDirty,"missing route not recorded");
  AlternativeLifecycleReplay other=new AlternativeLifecycleReplay();other.setup();other.clearData();
  other.assertWithdrawn("clearData waited for placement pass");
  check(other.activeRoute==null&&other.alternatives.isEmpty()&&other.lastInputAlternatives==null&&other.renderDirty,
    "clearData retained source input or lost pending invalidation");
 }
 void disablingImmediatelyWithdraws(){
  setup();NavigationMapProfile hidden=new NavigationMapProfile();hidden.showAlternativeRoutes=false;
  apply(hidden,false);assertWithdrawn("disable kept old lines/callouts visible before pass");
  check(renderDirty&&invalidations==1,"disable did not queue owner pass");
  apply(hidden,false);assertWithdrawn("repeated disabled profile resurrected visual");
 }
 void rejectedOldEpochCannotWithdrawCurrentRoute(){
  setup();update(6,null,Collections.emptyList());assertRetained("rejected stale epoch cleared current line");
  check(routeEpoch==7&&routeId(activeRoute).equals("current")&&invalidations==0&&!renderDirty,"old epoch changed current source");
 }
 static void check(boolean value,String reason){if(!value)throw new AssertionError(reason);}
 public static void main(String[] args)throws Exception{
  AlternativeLifecycleReplay replay=new AlternativeLifecycleReplay();
  AlternativeLifecycleReplay.class.getDeclaredMethod(args[0]).invoke(replay);
 }
}
'''


class AlternativePlacementLifecycleTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        source = (SRC / 'AlternativeRouteMapLayer.java').read_text()
        methods = '\n'.join(method(source, signature) for signature in (
            'void setPlacementInvalidationListener(', 'private void requestRender()',
            'void apply(', 'void update(', 'void clearData()',
            'private void clearVisual()', 'private static void clear(',
            'private static String routeId(', 'private static Double finiteNumber(',
            'private static long appearanceFingerprint(', 'private static long dataFingerprint(',
            'private static long mix(', 'private static double number(', 'private static String text(',
            'private static Object invoke('))
        cls.temp = tempfile.TemporaryDirectory(prefix='natro-alternative-lifecycle-')
        target = Path(cls.temp.name) / 'AlternativeLifecycleReplay.java'
        target.write_text(REPLAY.replace('LIFECYCLE', methods))
        result = subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', cls.temp.name,
                                 str(target), str(SRC / 'ReflectMethods.java')], capture_output=True, text=True)
        if result.returncode:
            raise AssertionError(result.stderr)

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, name):
        result = subprocess.run(['java', '-cp', self.temp.name,
                                 'ru.natro.navigation.AlternativeLifecycleReplay', name], capture_output=True, text=True)
        self.assertEqual(result.returncode, 0, result.stderr)


for case in ('sameCurrentRouteDefersWithoutBlanking', 'routeEpochImmediatelyWithdraws',
             'changedActiveRouteImmediatelyWithdraws', 'missingRouteAndClearDataImmediatelyWithdraw',
             'disablingImmediatelyWithdraws', 'rejectedOldEpochCannotWithdrawCurrentRoute'):
    setattr(AlternativePlacementLifecycleTest, 'test_' + case,
            lambda self, name=case: self.replay(name))


if __name__ == '__main__':
    unittest.main()
