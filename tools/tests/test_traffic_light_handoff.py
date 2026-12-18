"""Run unchanged live/ordinary light lifecycle methods and real MapKit callback binding.

MapKit uploads, time, and rasterisation are controlled doubles. These checks prove
handoff ownership and source expiry, not native pixels or vehicle acceptance.
"""
from pathlib import Path
import subprocess
import tempfile
import unittest
from test_map_visibility_recovery import method, ROOT
from test_camera_image_lifecycle import SOURCES as IMAGE_SOURCES
from test_map_placement_composition import SOURCES as PLACEMENT_SOURCES

SRC = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'
REPLAY = r'''package ru.natro.navigation;
import java.util.*;import java.lang.reflect.Method;
import com.yandex.mapkit.map.*;import com.yandex.runtime.image.ImageProvider;
public class TrafficReplay {
 static final String TAG="test";static final long FRESH_MS=3000L;
 static class SystemClock {static long now=10000;static long elapsedRealtime(){return now;}}
 static class Log {static void w(String a,String b,Throwable t){}}
 static class Main {
  final ArrayDeque<Runnable> queue=new ArrayDeque<>();Runnable timer;long deadline;
  boolean post(Runnable r){queue.add(r);return true;}
  boolean postDelayed(Runnable r,long delay){timer=r;deadline=SystemClock.now+delay;return true;}
  void removeCallbacks(Runnable r){if(timer==r)timer=null;}
  void drain(){int count=0;while(!queue.isEmpty()){check(++count<30,"notification loop");queue.remove().run();}}
  void time(long now){SystemClock.now=now;if(timer!=null&&now>=deadline){Runnable r=timer;timer=null;r.run();}drain();}
 }
 static class NavigatorStatePublisher {
  static class TrafficLightFrame {
   final String id,signal,sectionType="MAIN",arrow="FORWARD";final int secondsLeft,routeSegmentIndex;
   final double latitude,longitude=37,routeSegmentPosition=.5;
   TrafficLightFrame(String id,int seconds){this(id,seconds,1,55);}
   TrafficLightFrame(String id,int seconds,int segment,double lat){this(id,seconds,segment,lat,"RED");}
   TrafficLightFrame(String id,int seconds,int segment,double lat,String phase){this.id=id;secondsLeft=seconds;signal=phase;routeSegmentIndex=segment;latitude=lat;}
   boolean hasMapPosition(){return true;}
  }
 }
 static class Metrics {float density=1;}
 static class Resources {Metrics getDisplayMetrics(){return new Metrics();}}
 static class ContextFixture {Resources getResources(){return new Resources();}}
 public static class Screen {float x,y;Screen(float x,float y){this.x=x;this.y=y;}public float getX(){return x;}public float getY(){return y;}}
 public static class Window {public Screen worldToScreen(com.yandex.mapkit.geometry.Point p){return new Screen((float)p.x,(float)p.y);}}
 static class MapSublayerOrder {static final String TRAFFIC_LIGHTS="lights";}
 static class NavigationMapProfile {static float layerZ(int n){return n;}}
 static class MapObjectLayerFactory {
  static final int IGNORE=0;
  static Object create(Object m,String id,int mode,float z){return ((MapFixture)m).collection;}
  static void hideUntilTextured(Object p){((Pin)p).setVisible(false);}
  static void setZIndex(Object c,float z){}
 }
 public static class Pin implements MapObject {
  static boolean fail,sync;boolean visible,removed;Callback callback;
  public void setIcon(ImageProvider p,IconStyle s,Callback c){
   check(!visible,"default pin exposed");callback=c;if(fail)throw new IllegalStateException("upload failed");if(sync)c.onTaskFinished();
  }
  public void setVisible(boolean b){check(!b||!removed,"removed pin resurrected");visible=b;}
 }
 public static class CollectionFixture {
  final ArrayList<Pin> pins=new ArrayList<>();int creations;
  public Pin addEmptyPlacemark(com.yandex.mapkit.geometry.Point p){Pin pin=new Pin();pins.add(pin);creations++;return pin;}
  public void remove(MapObject object){Pin pin=(Pin)object;pin.visible=false;pin.removed=true;pins.remove(pin);}
  public void clear(){for(Pin pin:new ArrayList<>(pins))remove(pin);}
 }
 static class MapFixture {final CollectionFixture collection=new CollectionFixture();}
 final Main main=new Main();final MapOverlayPlacementCoordinator placementCoordinator=new MapOverlayPlacementCoordinator();
 final ContextFixture context=new ContextFixture();float textureOffset;
 final ArrayList<Marker> markers=new ArrayList<>();
 final ArrayList<NavigatorStatePublisher.TrafficLightFrame> visibleScratch=new ArrayList<>();
 Object map=new MapFixture(),collection;boolean enabled=true,latestRouteActive=true,nightMode,expiryPosted,displayedNotificationPosted;
 int scalePercent=100,invalidations;float zIndex=50;String cardColor="";
 long routeEpoch=1,latestSampleElapsedMs,latestVisualFingerprint=Long.MIN_VALUE,
  renderedStructureFingerprint=Long.MIN_VALUE,renderedVisualFingerprint=Long.MIN_VALUE;
 Runnable placementInvalidationListener,displayedLightsListener;
 List<NavigatorStatePublisher.TrafficLightFrame> latest=Collections.emptyList();
 final Route route=new Route();
 TrafficReplay(){placementCoordinator.attach(new Window(),400,200);setPlacementInvalidationListener(()->invalidations++);setDisplayedLightsListener(()->invalidations++);}
 static String normalizedCardColor(String s){return s==null?"":s;}
 void applyOriginalYandexViews(List<NavigatorStatePublisher.TrafficLightFrame> values)throws Exception {
  for(int i=0;i<values.size();i++){
   Marker m=markers.get(i);
   List<MapOverlayPlacementCoordinator.Footprint> footprints=Arrays.asList(
      new MapOverlayPlacementCoordinator.Footprint("LEFT_CENTER",28,20,textureOffset,0));
   MapOverlayPlacementCoordinator.Placement selected=reservePlacement(values.get(i),m.placement,footprints);
   applyBalloonIcon(m,values.get(i),new ImageProvider(),new IconStyle());
   m.placement=selected;m.footprints=footprints;reserveRetainedPlacement(m,SystemClock.now);
  }
 }
 LIVE_METHODS
 static class Route {
  static final String TAG="route";static final double EARTH_RADIUS_METERS=6371000d,LIVE_POINT_TOLERANCE_METERS=1d;
  static final float PIN_ANCHOR_X=.5f,PIN_ANCHOR_Y=34f/36f;
  static final double VERTEX_EPSILON=.000001d;
  final HandoffStats handoff=new HandoffStats();
  MapOverlayPlacementCoordinator placementCoordinator;
  long routeEpoch=1,liveLightsEpoch=Long.MIN_VALUE,liveLightsSampleElapsedMs;
  boolean enabled=true,routeActive=true,routeProgressValid;int routeSegmentIndex;double routeSegmentPosition;
  List<NavigatorStatePublisher.TrafficLightFrame> liveLights=Collections.emptyList();final ArrayList<Marker> markers=new ArrayList<>();
  ROUTE_METHODS
  void add(String id,int segment,double latitude){add(id,id,segment,.5,latitude);}
  void add(String key,String id,int segment,double position,double latitude){
   Pin p=new Pin();MapObjectLayerFactory.hideUntilTextured(p);
   markers.add(new Marker(new RouteLight(key,id,latitude,37,segment,position),p,20,30));
   updateVisibility();
  }
  boolean shown(String id){for(Marker m:markers)if(m.light.id.equals(id))return ((Pin)m.placemark).visible;throw new AssertionError(id);}
 }
 void publish(int seconds){update(1,true,SystemClock.now,Arrays.asList(new NavigatorStatePublisher.TrafficLightFrame("a",seconds)));}
 void pass(){relayout();sync();main.drain();}
 boolean primaryFits(double x,double y){
  boolean fits=placementCoordinator.reserveExactIfClear("primary","turn",x,y,
     new MapOverlayPlacementCoordinator.Footprint("FIXED",8,8,0,0));
  placementCoordinator.clearOwner("primary");return fits;
 }
 void sync(){route.setDisplayedLights(displayedLightsRouteEpoch(),displayedLightsSampleElapsedMs(),getDisplayedLights());}
 Marker marker(String id){for(Marker m:markers)if(m.sourceLight.id.equals(id))return m;throw new AssertionError(id);}
 Pin pending(String id){return (Pin)marker(id).pendingPlacemark;}
 void ready(Pin p){p.callback.onTaskFinished();main.drain();}
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static NavigatorStatePublisher.TrafficLightFrame fixture(
     String id,int segment,double fraction,double latitude,String arrow){
  String key="route-light:1:"+id+":"+segment+":"+Math.round(fraction*1_000_000d)+":MAIN:"+arrow;
  return new NavigatorStatePublisher.TrafficLightFrame(
      key,id,latitude,37,segment,fraction,10,21,"GREEN","MAIN",arrow);
 }
 void vertexHandoffAndReservation() {
  String id="17934912918225770075";
  route.placementCoordinator=placementCoordinator;
  route.add("pin",id,148,1,55);
  route.updateNavigationState(true,true,148,.98);
  route.relayout();
  check(route.shown("pin")&&!primaryFits(49,13),"first ordinary pin must be shown and reserved");
  NavigatorStatePublisher.TrafficLightFrame live=fixture(id,149,0,55,"FORWARD");
  update(1,true,SystemClock.now,Arrays.asList(live));pass();
  Pin next=pending(live.id);
  check(route.shown("pin")&&!next.visible,"unready vertex replacement suppressed static");
  ready(next);pass();route.relayout();
  check(next.visible&&!route.shown("pin")&&primaryFits(49,13),"duplicate or ghost reservation at vertex");
  String details=route.handoffDiagnostic(SystemClock.now);
  check("live=1, replaced=1, vertex=1, id_conflicts=0".equals(details),"counts without identity or coordinates");
  check(route.handoffDiagnostic(SystemClock.now+5000)==null,"unmodified status repeated");
  clearData();pass();route.relayout();
  check(route.shown("pin")&&!primaryFits(49,13),"pin and reservation missing after withdrawal");
  check(route.handoffDiagnostic(SystemClock.now+4999)==null,"handoff rate limit");
  check(route.handoffDiagnostic(SystemClock.now+5000).contains("replaced=0"),"missing restoration diagnostic");
  route.updateNavigationState(true,true,149,0);
  check(route.shown("pin"),"shared vertex is not passed at equality");
  route.updateNavigationState(true,true,149,.01);route.relayout();
  check(!route.shown("pin")&&primaryFits(49,13),"passed pin left an obstacle");
 }
 void reverseVertexAndDistinctIds() {
  route.add("first","11",149,0,55);
  route.add("neighbour","110",149,0,55);
  route.add("otherTurn","11",152,0,55);
  route.add("nearby","11",149,.00005,55);
  route.add("far","11",149,0,55.001);
  route.add("missing","",149,0,55);
  NavigatorStatePublisher.TrafficLightFrame left=fixture("11",148,1,55,"LEFT");
  NavigatorStatePublisher.TrafficLightFrame right=fixture("11",148,1,55,"RIGHT");
  update(1,true,SystemClock.now,Arrays.asList(left,right));pass();
  Pin a=pending(left.id), b=pending(right.id);ready(a);ready(b);pass();
  check(a.visible&&b.visible&&getDisplayedLights().size()==2,"distinct live directions merged");
  check(!route.shown("first"),"reverse join not matched");
  for(String key:new String[]{"neighbour","otherTurn","nearby","far","missing"})
   check(route.shown(key),"overbroad suppression: "+key);
  check(route.handoffDiagnostic(SystemClock.now).contains("id_conflicts=1"),"conflict not counted");
  route.setDisplayedLights(1,SystemClock.now,Arrays.asList(fixture("11",149,0,55,"FORWARD")));
  check(!route.shown("first")&&route.shown("neighbour"),"same-segment identity ignored");
  route.setDisplayedLights(1,SystemClock.now-3000,Arrays.asList(left));
  check(route.shown("first"),"expired vertex match");
  route.setDisplayedLights(2,SystemClock.now,Arrays.asList(left));
  check(route.shown("first"),"vertex from other route");
  route.updateNavigationState(false,false,0,0);
  check(!route.shown("first")&&!route.shown("neighbour"),"old route pins returned");
 }
 void missingPositionOrIdentity() {
  route.add("a",1,55);
  route.setDisplayedLights(1,SystemClock.now,Arrays.asList(fixture("b",-1,0,55,"FORWARD")));
  check(route.shown("a"),"same GPS point with a different identity");
  route.setDisplayedLights(1,SystemClock.now,Arrays.asList(fixture("a",-1,0,55,"FORWARD")));
  check(!route.shown("a"),"unique matching source and point not recognised");
  route.setDisplayedLights(1,SystemClock.now,Arrays.asList(fixture("",1,.5,55,"FORWARD")));
  check(!route.shown("a"),"unambiguous position without source ID");
  route.add("later","a",3,.5,55);
  check(route.shown("a")&&route.shown("later"),"ambiguous position suppressed a second visit");
  route.setDisplayedLights(1,SystemClock.now,Arrays.asList(fixture("a",-1,0,55,"FORWARD")));
  check(route.shown("a")&&route.shown("later"),"fallback guessed on loop");
  route.setDisplayedLights(1,SystemClock.now,Arrays.asList(fixture("a",1,Double.NaN,55,"FORWARD")));
  check(route.shown("a")&&route.shown("later"),"invalid fraction accepted");
 }
 void delayedReadyAndTickRetention() {
  route.add("a",1,55);publish(20);check(markers.isEmpty(),"source mutates native objects outside pass");pass();
  Pin initial=pending("a");check(route.shown("a")&&!initial.visible,"raw live list hid ordinary pin");
  ready(initial);check(!initial.visible&&route.shown("a"),"async callback committed outside pass");pass();
  check(initial.visible&&!route.shown("a"),"ready live replacement did not hide ordinary pin");
  SystemClock.now+=1000;publish(19);pass();Pin next=pending("a");
  check(initial.visible&&!next.visible&&!route.shown("a"),"countdown tick blinked");
  ready(next);pass();check(next.visible&&initial.removed&&!route.shown("a"),"replacement was not atomic");
  long creation=((MapFixture)map).collection.creations;SystemClock.now+=100;publish(19);main.drain();pass();
  check(((MapFixture)map).collection.creations==creation,"identical sample reuploaded");
 }
 void staleCallbacksEpochAndTwoMaps() {
  route.add("a",1,55);publish(20);pass();Pin old=pending("a");
  SystemClock.now+=100;publish(19);pass();Pin current=pending("a");
  ready(old);pass();check(getDisplayedLights().isEmpty()&&old.removed,"superseded callback won");
  ready(current);pass();check(!route.shown("a"),"current callback lost");
  TrafficReplay independent=new TrafficReplay();independent.route.add("a",1,55);independent.publish(19);independent.pass();
  check(independent.route.shown("a"),"readiness leaked across maps");
  update(2,true,SystemClock.now,latest);route.routeEpoch=2;pass();
  check(current.removed&&getDisplayedLights().isEmpty()&&route.shown("a"),"epoch carried readiness");
  Pin next=pending("a");detachMap();attach(new MapFixture());ready(next);pass();
  check(!next.visible&&next.removed&&getDisplayedLights().isEmpty(),"old map callback won");
 }
 void expiryAndFailedUploadsRestoreOrdinary() {
  route.add("a",1,55);publish(20);pass();Pin first=pending("a");ready(first);pass();
  SystemClock.now+=1000;publish(19);pass();Pin pending=pending("a");
  main.time(13000);pass();check(first.removed&&route.shown("a"),"hung upload kept stale live image");
  check(!pending.visible,"unready image exposed at expiry");
  main.time(14000);pass();ready(pending);pass();check(getDisplayedLights().isEmpty()&&route.shown("a"),"expired callback won");
  Pin.fail=true;publish(18);pass();Pin.fail=false;check(getDisplayedLights().isEmpty()&&route.shown("a"),"failed initial upload hid ordinary");
  check(primaryFits(56,38),"failed initial upload retained reservation");
  SystemClock.now+=100;publish(17);pass();Pin recovered=pending("a");ready(recovered);pass();
  Pin.fail=true;SystemClock.now+=100;publish(16);pass();Pin.fail=false;
  check(recovered.visible&&!route.shown("a"),"failed refresh removed still-valid image");
  apply(false,false,100,"",50);check(recovered.removed&&!recovered.visible,"disable must withdraw before deferred pass");pass();
  check(recovered.removed&&route.shown("a"),"disable retained handoff");
  check(primaryFits(56,38),"disable retained reservation");
 }
 void identityAndStructuralRetention() {
  route.add("a",1,55);route.add("b",2,55.000001);
  publish(20);pass();Pin first=pending("a");ready(first);pass();
  check(!route.shown("a")&&route.shown("b"),"close distinct intersection suppressed");
  SystemClock.now+=100;update(1,true,SystemClock.now,Arrays.asList(new NavigatorStatePublisher.TrafficLightFrame("a",20),new NavigatorStatePublisher.TrafficLightFrame("b",10,2,55.000001)));pass();
  check(first.visible&&!first.removed&&!route.shown("a")&&route.shown("b"),"new neighbour blinked ready light");
  Pin b=pending("b");ready(b);pass();check(!route.shown("b"),"second ready light not handed off");
  SystemClock.now+=100;update(1,true,SystemClock.now,Arrays.asList(new NavigatorStatePublisher.TrafficLightFrame("b",10,2,55.000001)));pass();
  check(first.removed&&route.shown("a")&&b.visible&&!route.shown("b"),"removal disturbed retained neighbour");
  update(0,true,SystemClock.now,Collections.emptyList());pass();check(b.visible,"old epoch overwrote current");
  update(1,true,SystemClock.now-100,Collections.emptyList());pass();check(b.visible,"old sample overwrote current");
  clearData();pass();check(route.shown("a")&&route.shown("b")&&markers.isEmpty(),"clear retained handoff");
 }
 void phaseChangeCannotRetainPreviousSignal() {
  route.add("a",1,55);publish(20);pass();Pin old=pending("a");ready(old);pass();
  SystemClock.now+=100;Pin.fail=true;
  update(1,true,SystemClock.now,Arrays.asList(new NavigatorStatePublisher.TrafficLightFrame("a",10,1,55,"GREEN")));pass();Pin.fail=false;
  check(old.removed&&route.shown("a")&&getDisplayedLights().isEmpty(),"failed new phase retained obsolete signal");
  SystemClock.now+=100;
  update(1,true,SystemClock.now,Arrays.asList(new NavigatorStatePublisher.TrafficLightFrame("a",9,1,55,"GREEN")));pass();
  Pin green=pending("a");ready(green);pass();check(green.visible&&!route.shown("a"),"new phase failed to take over");
 }
 void invalidImagesWithdrawBeforeDeferredPass() {
  route.add("a",1,55);publish(20);pass();Pin red=pending("a");ready(red);pass();
  long creations=((MapFixture)map).collection.creations;
  SystemClock.now+=100;publish(19);
  check(red.visible&&!red.removed&&getDisplayedLights().size()==1,"same phase seconds must retain current image before pass");
  check(((MapFixture)map).collection.creations==creations,"seconds update created a candidate outside pass");
  pass();Pin redTick=pending("a");
  SystemClock.now+=100;
  List<NavigatorStatePublisher.TrafficLightFrame> green=Arrays.asList(new NavigatorStatePublisher.TrafficLightFrame("a",10,1,55,"GREEN"));
  update(1,true,SystemClock.now,green);
  check(red.removed&&redTick.removed&&!red.visible&&!redTick.visible,"known GREEN kept RED until placement pass");
  check(getDisplayedLights().isEmpty()&&primaryFits(56,38),"invalid signal retained readiness or an exact reservation");
  creations=((MapFixture)map).collection.creations;
  ready(redTick);check(marker("a").pendingPlacemark==null&&((MapFixture)map).collection.creations==creations,
    "late RED callback revalidated removed source or created a replacement outside pass");
  sync();check(route.shown("a"),"safe ordinary-pin sync must see withdrawn signal immediately");
  pass();Pin next=pending("a");ready(next);check(!next.visible,"ready GREEN committed before placement pass");
  update(2,true,SystemClock.now,green);route.routeEpoch=2;
  check(next.removed&&getDisplayedLights().isEmpty(),"new epoch did not cancel ready old candidate immediately");
  ready(next);check(next.removed&&!next.visible,"old epoch callback resurrected candidate before pass");
  pass();next=pending("a");ready(next);pass();check(next.visible,"new epoch candidate failed to commit");
  main.time(SystemClock.now+FRESH_MS);
  check(next.removed&&getDisplayedLights().isEmpty()&&primaryFits(56,38),"source expiry waited for placement pass");
  sync();check(route.shown("a"),"expired source still suppressed ordinary pin");
  update(2,true,SystemClock.now,green);pass();next=pending("a");ready(next);pass();
  apply(false,false,100,"",50);
  check(next.removed&&getDisplayedLights().isEmpty(),"disable waited for placement pass");
  // A rapid enable must not mistake the removed image for its unchanged rendered fingerprint.
  apply(true,false,100,"",50);creations=((MapFixture)map).collection.creations;pass();next=pending("a");
  check(next!=null&&!next.visible&&((MapFixture)map).collection.creations>creations,"disable/enable before pass lost valid source");
  ready(next);pass();check(next.visible,"re-enabled source not restored");
  clearData();check(next.removed&&getDisplayedLights().isEmpty()&&primaryFits(56,38),"clearData waited for placement pass");
 }
 void retainedBodiesBlockPrimaryAcrossUpload() {
  route.add("a",1,55);publish(20);pass();Pin old=pending("a");ready(old);pass();
  SystemClock.now+=100;textureOffset=-2;publish(19);
  placementCoordinator.beginLayout();
  placementCoordinator.reserveCentered("camera","fixed",150,100,20,20);
  reserveRetainedPlacements();
  check(!primaryFits(150,100),"live preseed erased fixed obstacle");
  check(!primaryFits(56,38),"primary consumed displayed live slot before pending placement");
  pass();Pin replacement=pending("a");check(old.visible&&!replacement.visible,"upload must retain displayed body");
  placementCoordinator.beginLayout();reserveRetainedPlacements();
  check(!primaryFits(56,38)&&!primaryFits(112,38),"primary consumed displayed or pending body during upload");
  ready(replacement);pass();check(replacement.visible&&old.removed,"ready replacement did not commit");
  placementCoordinator.beginLayout();reserveRetainedPlacements();
  check(primaryFits(56,38)&&!primaryFits(112,38),"swap failed to release old or retain new body");
  SystemClock.now+=3000;reserveRetainedPlacements();
  check(primaryFits(112,38),"stale body survived preseed");
 }
 void retainedSelectionIgnoresSelfButNotNeighbour() {
  publish(20);pass();Pin old=pending("a");ready(old);pass();Marker a=marker("a");
  List<MapOverlayPlacementCoordinator.Footprint> choices=Arrays.asList(
    new MapOverlayPlacementCoordinator.Footprint("LEFT_CENTER",28,20,0,0),
    new MapOverlayPlacementCoordinator.Footprint("RIGHT_CENTER",28,20,1,0));
  placementCoordinator.beginLayout();reserveRetainedPlacements();
  check("LEFT_CENTER".equals(reservePlacement(a.sourceLight,a.placement,choices).legName),"retained self forced a side change");
  NavigatorStatePublisher.TrafficLightFrame light=new NavigatorStatePublisher.TrafficLightFrame("b",10,2,55.000001);
  latest=Arrays.asList(a.sourceLight,light);Marker b=new Marker();b.sourceLight=light;b.sourceEpoch=routeEpoch;
  b.displayedLight=light;b.displayedEpoch=routeEpoch;b.displayedSampleElapsedMs=SystemClock.now;
  b.displayedFootprint=new MapOverlayPlacementCoordinator.Footprint("LEFT_CENTER",28,20,0,0);
  Pin neighbour=new Pin();neighbour.visible=true;b.placemark=neighbour;markers.add(b);
  placementCoordinator.beginLayout();reserveRetainedPlacements();
  check("RIGHT_CENTER".equals(reservePlacement(a.sourceLight,a.placement,choices).legName),"neighbour held body was ignored with self");
  check(old.visible&&neighbour.visible,"placement discarded valid live signal");
 }
 void synchronousCallbackAndFutureSource() {
  route.add("a",1,55);Pin.sync=true;publish(20);pass();Pin initial=pending("a");
  check(initial!=null&&!initial.visible&&route.shown("a"),"synchronous upload bypassed layout commit");pass();
  check(initial.visible&&!route.shown("a"),"synchronous callback never committed");Pin.sync=false;
  update(1,true,SystemClock.now+100,latest);pass();check(route.shown("a")&&getDisplayedLights().isEmpty(),"future source trusted");
 }
 public static void main(String[] args)throws Exception {TrafficReplay.class.getDeclaredMethod(args[0]).invoke(new TrafficReplay());}
}
'''


class TrafficLightHandoffTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        source = (SRC / 'TrafficLightMapLayer.java').read_text()
        signatures = ('void setPlacementInvalidationListener(', 'void setDisplayedLightsListener(',
                      'long displayedLightsRouteEpoch()', 'long displayedLightsSampleElapsedMs()',
                      'List<NavigatorStatePublisher.TrafficLightFrame> getDisplayedLights()',
                      'private boolean isDisplayedCurrent(', 'private static boolean fresh(',
                      'private static boolean sameIdentity(', 'private static boolean sameVisual(',
                      'private static boolean containsPhase(', 'private static boolean samePhase(', 'private void requestRender()',
                      'private void withdrawInvalidImages()', 'private void clearImageReservation(',
                      'private void notifyDisplayedLightsChanged()', 'void update(', 'void clearData()',
                      'void attach(', 'void detachMap()', 'void apply(', 'void relayout()',
                      'private void scheduleExpiryIfNeeded()', 'private void discardExpiredSource()',
                      'private void render()', 'private static void copyRenderableLights(',
                      'private void rebuild(', 'private void applyBalloonIcon(', 'private void commitReadyImages()',
                      'private void removePlacemark(', 'private void clearVisual()',
                      'private static MapOverlayPlacementCoordinator.Footprint selectedFootprint(',
                      'void reserveRetainedPlacements()', 'private void reserveRetainedPlacement(',
                      'private static String reservationKey(', 'private boolean isPendingCurrent(',
                      'private MapOverlayPlacementCoordinator.Placement reservePlacement(',
                      'private static long structureFingerprint(', 'private static long visualFingerprint(',
                      'private static long mix(', 'private static Object invoke(', 'private static final class Marker')
        live = '\n'.join(method(source, signature) for signature in signatures)
        live += method(source, 'private final Runnable expire') + ';'
        source = (SRC / 'RouteTrafficLightMapLayer.java').read_text()
        route = '\n'.join(method(source, signature) for signature in (
            'void setDisplayedLights(', 'void updateNavigationState(', 'private void updateVisibility()',
            'private enum Match ', 'private Match matchLiveLight(', 'private static boolean samePoint(',
            'private boolean uniquePin(', 'private boolean isPassed(', 'void relayout()',
            'private static final class HandoffStats', 'String handoffDiagnostic(',
            'private static double distanceMeters(', 'private static boolean finite(',
            'private static boolean validCoordinate(', 'private static Object invoke(',
            'private static final class RouteLight', 'private static final class Marker'))
        replay = REPLAY.replace('LIVE_METHODS', live).replace('ROUTE_METHODS', route)
        # Use the production frame, including its two distinct identities. The small
        # mutable projection stub in REPLAY remains usable by older layout experiments.
        publisher = (SRC / 'NavigatorStatePublisher.java').read_text()
        frame = method(publisher, 'static final class TrafficLightFrame {').split('JSONObject toJson(')[0]
        frame += '''
            TrafficLightFrame(String id,int seconds){this(id,seconds,1,55);}
            TrafficLightFrame(String id,int seconds,int segment,double lat){this(id,seconds,segment,lat,"RED");}
            TrafficLightFrame(String id,int seconds,int segment,double lat,String phase){
                this(id,id,lat,37,segment,.5,10,seconds,phase,"MAIN","FORWARD");
            }
            private static boolean finite(double v){return Double.isFinite(v);}
        }'''
        replay = replay.replace(method(REPLAY, 'static class TrafficLightFrame {'), frame)
        cls.temp = tempfile.TemporaryDirectory(prefix='traffic-handoff-')
        folder = Path(cls.temp.name); files = []
        for name, code in {**IMAGE_SOURCES,
                           'android/graphics/RectF.java': PLACEMENT_SOURCES['RectF.java'],
                           'com/yandex/mapkit/geometry/Point.java': PLACEMENT_SOURCES['Point.java'],
                           'ru/natro/navigation/TrafficReplay.java': replay}.items():
            target = folder / name; target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(code); files.append(str(target))
        files += [str(SRC / name) for name in ('PlacemarkImageBinding.java', 'ReflectMethods.java', 'MapOverlayPlacementCoordinator.java')]
        result = subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', cls.temp.name, *files], capture_output=True, text=True)
        if result.returncode:
            raise AssertionError(result.stderr)

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, case):
        result = subprocess.run(['java', '-cp', self.temp.name, 'ru.natro.navigation.TrafficReplay', case], capture_output=True, text=True)
        self.assertEqual(result.returncode, 0, result.stderr)


for name in ('vertexHandoffAndReservation', 'reverseVertexAndDistinctIds', 'missingPositionOrIdentity',
             'delayedReadyAndTickRetention', 'staleCallbacksEpochAndTwoMaps',
             'expiryAndFailedUploadsRestoreOrdinary', 'identityAndStructuralRetention',
             'synchronousCallbackAndFutureSource', 'phaseChangeCannotRetainPreviousSignal',
             'invalidImagesWithdrawBeforeDeferredPass',
             'retainedBodiesBlockPrimaryAcrossUpload', 'retainedSelectionIgnoresSelfButNotNeighbour'):
    setattr(TrafficLightHandoffTest, 'test_' + name, lambda self, case=name: self.replay(case))

if __name__ == '__main__':
    unittest.main()
