"""Execute renderer scheduling/ownership methods with a deterministic main queue.

The production methods and native upload callback bodies are extracted unchanged.
Fixtures model the Handler and layer boundary, not MapKit rendering or GPU readiness.
"""
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[2]
JAVA = ROOT / "navigator-mod/src/main/java/ru/natro/navigation"


def method(source, signature):
    start = source.index(signature)
    brace = source.index("{", start)
    depth = 1
    end = brace + 1
    while depth:
        depth += (source[end] == "{") - (source[end] == "}")
        end += 1
    return source[start:end]


def upload_callback(source, assignment):
    """Extract the last argument of a production PlacemarkImageBinding.load call."""
    start = source.index(assignment)
    start = source.index("() ->", start)
    brace = source.index("{", start)
    depth = 1
    end = brace + 1
    while depth:
        depth += (source[end] == "{") - (source[end] == "}")
        end += 1
    # The callback expression ends after post(...), before load(...)'s last ')'.
    end = source.index(")", end) + 1
    return source[start:end]


class MapLayoutSchedulingTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory(prefix="natro-layout-scheduler-")
        cls.folder = Path(cls.temp.name)
        renderer = (JAVA / "HudMapRenderer.java").read_text()
        events = (JAVA / "RouteRoadEventMapLayer.java").read_text()
        methods = "\n".join(method(renderer, signature) for signature in (
            "void updateProtectedAreas(",
            "private void requestOverlayLayout()",
            "private void requestTurnLayout()",
            "private void requestImmediateLayout()",
            "private void expediteResumedFrame(",
            "private void observeFollowingTurn(",
            "private void relayoutOverlays(boolean force)",
            "private void syncDisplayedTrafficLights()",
            "private void reserveDestination()",
            "private void bindPlacementCameraListener()",
            "private void stopRenderer(boolean releaseSurface)",
            "void detach(long detachedGeneration)",
        ))
        pass_field = method(renderer, "private final Runnable placementPass =") + ";"
        attach_mask = method(renderer, "if (protectedAreasGeneration == generation")
        event_methods = method(events, "void relayout(MapOverlayPlacementCoordinator coordinator)")
        event_methods += method(events, "private static float zoomScale(")
        event_fields = method(events, "private static final class ReadyEvent")
        source = r'''import java.util.*;
public class MapLayoutSchedulingReplay {
 static class NavigationBridgeClient {
  static Runnable callback;static boolean fail;static String received;
  static void reportDiagnostic(String s){received=s;if(callback!=null)callback.run();if(fail)throw new IllegalStateException("diagnostic failure");}
 }
 static class android {static class os {
  static class SystemClock {static long now;static long elapsedRealtime(){return now;}}
  static class Looper {static Object getMainLooper(){return null;}}
  static class Handler {
   static class Task {Runnable run;long due,seq;Task(Runnable r,long d,long s){run=r;due=d;seq=s;}}
   List<Task> queue=new ArrayList<>();long seq;
   Handler(Object looper){}
   boolean post(Runnable r){return postDelayed(r,0);}
   boolean postDelayed(Runnable r,long delay){queue.add(new Task(r,SystemClock.now+delay,seq++));return true;}
   void removeCallbacks(Runnable r){queue.removeIf(t->t.run==r);}
   int size(){return queue.size();}
   long due(){return queue.stream().mapToLong(t->t.due).min().orElse(-1);}
   void runTo(long time){
    int budget=100;
    while(true){
     Task t=queue.stream().filter(q->q.due<=time).min(Comparator.comparingLong((Task q)->q.due)
       .thenComparingLong(q->q.seq)).orElse(null);
     if(t==null)break;if(--budget==0)throw new AssertionError("unbounded scheduler loop");
     queue.remove(t);SystemClock.now=t.due;t.run.run();
    }
    SystemClock.now=time;
   }
  }
 }}
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static class Surface {boolean released;void release(){released=true;}}
 static class Bitmap {int getWidth(){return 96;}int getHeight(){return 116;}}
 static class PointF {float x,y;PointF(float x,float y){this.x=x;this.y=y;}}
 public static class Point {public double getLatitude(){return 12;}public double getLongitude(){return 34;}}
 public static class Placemark {boolean visible;public void setVisible(boolean value){visible=value;}}
 public static class Camera {public float getZoom(){return 16f;}}
 public static class MapObject {
  java.lang.ref.WeakReference<Object> added,removed;
  public Camera getCameraPosition(){return new Camera();}
  public void addCameraListener(java.lang.ref.WeakReference<Object> listener){added=listener;}
  public void removeCameraListener(java.lang.ref.WeakReference<Object> listener){removed=listener;}
 }
 static Object invoke(Object target,String name,Class<?>[] types,Object...args)throws Exception {
  return target.getClass().getMethod(name,types).invoke(target,args);
 }
 static class MapLoadedListenerBinding {static void set(Object map,Object listener){}}
 static class FactoryTurnArtwork {double meters=22;}
 static class NavigatorStatePublisher {
  static class RouteTurnFrame {
   String action="left";int routeSegmentIndex;double routeSegmentPosition,latitude=55,longitude=37;
   RouteTurnFrame(int i){routeSegmentIndex=i;}
   boolean hasContent(){return true;}
  }
  static class NavigationFrame {
   boolean routeProgressValid=true,routeActive=true;long routeTurnsSampleElapsedMs=1000,sampledAtElapsedMs=1000;
   PrimaryTurnSample turnBalloon=new PrimaryTurnSample();
   List<RouteTurnFrame> routeTurns=new ArrayList<>();
  }
 }
 static class PrimaryTurnPlacemark extends PrimaryTurnSample {}
 static class PrimaryTurnSample {
  static final long FRESH_MS=1500;
  static class Texture { Object provider=new FactoryTurnArtwork(); }
  Texture texture=new Texture();
  NavigatorStatePublisher.RouteTurnFrame turn=new NavigatorStatePublisher.RouteTurnFrame(410);
  static boolean isCurrent(PrimaryTurnSample sample,long epoch,boolean active,long now,long fresh) {
   return sample!=null && epoch==3 && active;
  }
 }
 static class MapOverlayPlacementCoordinator {
  int futureSegment=-1;
  void forgetFollowingRoom(){futureSegment=-1;}
  void observeFollowingRoom(long now,long epoch,int segment,double position,double lat,double lon,String action){
   futureSegment=segment;
  }
  List<String> trace=new ArrayList<>();int begins,protectedWrites,reservations;boolean inPass;
  float[] viewport,rects;
  void beginLayout(){check(!inPass,"recursive layout");inPass=true;begins++;trace.add("begin");}
  void setProtectedAreas(float[] v,float[] r){protectedWrites++;viewport=v;rects=r;}
  void reserveFixed(String owner,String key,double lat,double lon,int width,int height,float ax,float ay){
   check(inPass,"reservation outside shared pass");reservations++;trace.add(owner);
   if ("destination".equals(owner))
    check(width==78 && height==116 && ax==.5f && ay==.96f,"vector and stroke bounds, unchanged tip");
  }
  void clearOwner(String owner){check(inPass,"clear outside shared pass");}
  void attach(){viewport=null;rects=null;}
  void detach(){viewport=null;rects=null;inPass=false;}
 }
 static class Layer {
  boolean early;
  boolean consumeFollowingReady(){boolean result=early;early=false;return result;}
  final Renderer renderer;final String name;Runnable during;
  Layer(Renderer r,String n){renderer=r;name=n;}
  void relayout(){
   check(renderer.overlayPlacement.inPass,"layer outside shared pass: "+name);
   renderer.overlayPlacement.trace.add(name);
   Runnable action=during;during=null;if(action!=null)action.run();
  }
  void relayout(MapOverlayPlacementCoordinator p){relayout();}
  void reserveRetainedPlacements(){
   check(renderer.overlayPlacement.inPass,"retained light outside shared pass");
   renderer.overlayPlacement.trace.add("held_live_lights");
  }
  void detach(){}void detachMap(){}
  long displayedLightsRouteEpoch(){return 7;}long displayedLightsSampleElapsedMs(){return 1000;}
  List<Object> getDisplayedLights(){return Collections.emptyList();}
  void setDisplayedLights(long epoch,long sample,List<?> lights){}
  String pendingHandoff;
  String handoffDiagnostic(long now){
   check(!renderer.placementRunning && !renderer.overlayPlacement.inPass,"handoff during placement");
   String result=pendingHandoff;pendingHandoff=null;return result;
  }
 }
 static class Renderer {
  long activeRouteEpoch=3;
  NavigatorStatePublisher.NavigationFrame latestNavigationFrame;
  Object mapWindow=new Object(),map=new MapObject(),mapLoadedListener,placementCameraListener;
  java.lang.ref.WeakReference<Object> placementCameraListenerReference;
  Object runtimeSurface,offscreenMapWindow,trafficLayer,roadEventsLayer,roadEventsManager;
  Object roadEventStyleProvider,scaledRoadEventStyleProvider,routeCollection,destinationCollection;
  Object routePolyline,routeDestinationPlacemark,destinationPoint,destinationImageCallback;
  Object freeCameraSource,lastAppliedCamera;
  boolean destinationReady,mapConfigured,mapContentLoaded,mapReadyReported,runtimeSurfaceAttached;
  Surface surface=new Surface();Bitmap destinationIconBitmap=new Bitmap();
  long generation=4,protectedAreasRevision=Long.MIN_VALUE,protectedAreasGeneration=-1;
  int width=400,height=200,protectedAreasWidth,protectedAreasHeight;
  float[] protectedViewport,protectedRects;
  String profileSection="hudMap";
  final MapCompositionDiagnostics compositionDiagnostics=new MapCompositionDiagnostics();
  long lastOverlayLayoutElapsedMs,lastLayerOrderApplyElapsedMs,appliedLayerOrderFingerprint;
  int appliedMaximumFps,renderedRouteSegmentIndex,renderedRouteSegmentCount;
  double renderedRouteSegmentPosition;
  List<Object> routeColorScratch=new ArrayList<>();
  final android.os.Handler placementHandler=new android.os.Handler(null);
  boolean placementPosted,placementRunning,placementDirty;
  final MapOverlayPlacementCoordinator overlayPlacement=new MapOverlayPlacementCoordinator();
  final Layer cameraDirectionMapLayer=new Layer(this,"camera");
  final Layer speedBumpMapLayer=new Layer(this,"bumps");
  final Layer routeTrafficLightMapLayer=new Layer(this,"route_lights");
  final Layer laneGuidanceMapLayer=new Layer(this,"lanes");
  final Layer trafficLightMapLayer=new Layer(this,"live_lights");
  final Layer alternativeRouteMapLayer=new Layer(this,"alternatives");
  final Layer routeRoadEventMapLayer=new Layer(this,"events");
  final Layer roadEventRouteSynchronizer=new Layer(this,"sync");
  final Layer cursorStyler=new Layer(this,"cursor");
  final Layer routeTurnMapLayer=new Layer(this,"turns");
  PASS_FIELD
  METHODS
  void reportMapReady(String status){}
  void applySublayerOrder(){overlayPlacement.trace.add("order");overlayPlacement.inPass=false;}
  void reattachCoordinator(){overlayPlacement.attach();ATTACH_MASK}
  Runnable destinationUploadCallback(Object ownerMap,Object placemark){return DESTINATION_CALLBACK;}
 }
 static class NativeEvents {
  Object map=new MapObject();List<ReadyEvent> readyEvents=new ArrayList<>();
  final android.os.Handler main=new android.os.Handler(null);Runnable placementInvalidationListener;
  EVENT_FIELDS
  EVENT_METHODS
  Runnable uploadCallback(Object ownerMap,ReadyEvent ready,Object placemark){return EVENT_CALLBACK;}
 }
 static Renderer renderer(){android.os.SystemClock.now=1000;return new Renderer();}
 static void resumeAfterGap(){
  Renderer r=renderer();
  NavigatorStatePublisher.NavigationFrame old=new NavigatorStatePublisher.NavigationFrame();
  NavigatorStatePublisher.NavigationFrame fresh=new NavigatorStatePublisher.NavigationFrame();
  fresh.sampledAtElapsedMs=3618;
  android.os.SystemClock.now=3618;r.relayoutOverlays(true);r.requestOverlayLayout();
  check(r.placementHandler.due()==3818,"normal coalescing");
  r.expediteResumedFrame(old,fresh,3618);
  check(r.placementHandler.size()==1&&r.placementHandler.due()==3618,"one full pass after 2618 ms input gap");
  r.placementHandler.runTo(3618);check(r.overlayPlacement.begins==2,"no nested or lost work");
  r.requestOverlayLayout();old.sampledAtElapsedMs=3600;r.expediteResumedFrame(old,fresh,3619);
  check(r.placementHandler.due()==3818,"normal stream remains throttled");
  old.routeProgressValid=false;r.expediteResumedFrame(old,fresh,5118);
  check(r.placementHandler.due()==3818,"expired input cannot expedite");
  r.expediteResumedFrame(old,fresh,3619);
  check(r.placementHandler.due()==3618,"first confirmed turn after invalid progress");
  r.placementHandler.runTo(3618);r.requestOverlayLayout();
  old.routeProgressValid=true;old.turnBalloon=null;
  r.expediteResumedFrame(old,fresh,3619);
  check(r.placementHandler.due()==3618,"retained progress is independent of turn reacquisition");
 }
 static void readyFollowingTurnOnlyAdvancesOneCompletePass(){
  Renderer r=renderer();
  NavigatorStatePublisher.NavigationFrame frame=new NavigatorStatePublisher.NavigationFrame();
  r.latestNavigationFrame=frame;
  for(int segment:new int[]{408,410,420,414})frame.routeTurns.add(new NavigatorStatePublisher.RouteTurnFrame(segment));
  r.relayoutOverlays(true);
  check(r.overlayPlacement.futureSegment==414,"only nearest following route position");
  android.os.SystemClock.now=1040;
  r.requestTurnLayout();
  check(r.placementHandler.due()==1200,"ordinary update still throttled");
  r.laneGuidanceMapLayer.early=true;
  r.requestTurnLayout();r.requestTurnLayout();
  check(r.overlayPlacement.begins==1 && r.placementHandler.size()==1 && r.placementHandler.due()==1040,
        "never publish during callback");
  r.placementHandler.runTo(1040);
  check(r.overlayPlacement.begins==2 && r.placementHandler.size()==0,"one complete recheck");
  r.requestTurnLayout();
  check(r.placementHandler.due()==1240,"throttle restored");
  frame.routeTurns.add(new NavigatorStatePublisher.RouteTurnFrame(414));
  r.placementHandler.runTo(1240);
  check(r.overlayPlacement.futureSegment==-1,"ambiguous next position discarded");
  frame.routeTurns.remove(4);
  r.observeFollowingTurn(1240);check(r.overlayPlacement.futureSegment==414,"rebound");
  r.observeFollowingTurn(2500);check(r.overlayPlacement.futureSegment==-1,"stale route sample");
  r.activeRouteEpoch++;r.observeFollowingTurn(1240);
  check(r.overlayPlacement.futureSegment==-1,"route epoch changed");
 }
 static void coalescedFramesKeepOriginalDeadline(){
  Renderer r=renderer();r.relayoutOverlays(true);r.overlayPlacement.trace.clear();
  android.os.SystemClock.now=1050;r.relayoutOverlays(false);
  check(r.overlayPlacement.begins==1,"update must not run an individual pass");
  check(r.placementHandler.due()==1200,"200 ms throttle");
  for(int i=0;i<80;i++)r.requestOverlayLayout();
  android.os.SystemClock.now=1190;r.requestOverlayLayout();
  check(r.placementHandler.size()==1 && r.placementHandler.due()==1200,"coalesced request cannot postpone work");
  r.placementHandler.runTo(1199);check(r.overlayPlacement.begins==1,"no early pass");
  r.placementHandler.runTo(1200);check(r.overlayPlacement.begins==2,"deadline delivers latest layout");
  check(r.overlayPlacement.trace.equals(Arrays.asList("begin","camera","events","bumps","route_lights",
    "held_live_lights","lanes","live_lights","route_lights","alternatives","order")),"ordered full pass");
  check(!r.placementPosted && !r.placementDirty && r.placementHandler.size()==0,"queue drained");
 }
 static void lastSuppressedFrameGetsGuaranteedDeferredPass(){
  Renderer r=renderer();r.relayoutOverlays(true);android.os.SystemClock.now=1001;
  r.relayoutOverlays(false);r.placementHandler.runTo(1200);
  check(r.overlayPlacement.begins==2,"last frame cannot disappear just because no later frame arrived");
 }
 static void callbacksDuringPassNeverReenterOrLoseTheNextPass(){
  Renderer r=renderer();r.cameraDirectionMapLayer.during=()->{
   r.requestOverlayLayout();r.relayoutOverlays(true);r.requestOverlayLayout();
   check(r.overlayPlacement.begins==1,"callback must not recurse");
  };
  r.relayoutOverlays(true);
  check(!r.placementRunning && r.placementDirty,"dirty callback survives finally");
  check(r.placementHandler.size()==1 && r.placementHandler.due()==1200,"one deferred callback pass");
  r.placementHandler.runTo(1200);check(r.overlayPlacement.begins==2,"callback layout delivered");
 }
 static void forcedPassConsumesOldQueuedWork(){
  Renderer r=renderer();r.relayoutOverlays(true);android.os.SystemClock.now=1050;r.requestOverlayLayout();
  android.os.SystemClock.now=1100;r.relayoutOverlays(true);
  check(r.placementHandler.size()==0,"force must remove old callback");
  r.placementHandler.runTo(1400);check(r.overlayPlacement.begins==2,"no duplicate old layout");
 }
 static void detachCancelsAndRejectsLateGeneration(){
  Renderer r=renderer();r.relayoutOverlays(true);android.os.SystemClock.now=1050;r.requestOverlayLayout();
  r.detach(3);check(r.placementHandler.size()==1,"older revocation must not detach current map");
  Surface current=r.surface;r.detach(4);
  check(current.released && r.mapWindow==null && r.generation==-1,"current revocation detaches");
  check(r.placementHandler.size()==0 && !r.placementPosted,"detached pass is cancelled");
  r.placementHandler.runTo(2000);check(r.overlayPlacement.begins==1,"no pass after detach");
  r.updateProtectedAreas(4,90,400,200,new float[]{1},new float[]{2});
  check(r.protectedAreasGeneration==-1 && r.placementHandler.size()==0,"late old-surface masks rejected");
 }
 static void protectedAreasValidateOwnerDimensionsAndRevision(){
  Renderer r=renderer();float[] viewport={0,0,400,200,10,0,0};float[] rects={10,20,30,40};
  r.updateProtectedAreas(4,8,400,200,viewport,rects);
  viewport[4]=90;rects[0]=99;
  check(r.protectedViewport[4]==10 && r.protectedRects[0]==10,"snapshot arrays must be owned copies");
  int writes=r.overlayPlacement.protectedWrites;
  r.updateProtectedAreas(3,100,400,200,null,null);
  r.updateProtectedAreas(5,100,400,200,null,null);
  r.updateProtectedAreas(4,100,401,200,null,null);
  r.updateProtectedAreas(4,100,400,201,null,null);
  r.updateProtectedAreas(4,7,400,200,null,null);
  check(r.overlayPlacement.protectedWrites==writes && r.protectedAreasRevision==8,"stale generation/size/revision rejected");
  r.updateProtectedAreas(4,9,400,200,null,new float[0]);
  check(r.protectedAreasRevision==9 && r.protectedRects.length==0,"newer empty composition clears obstacles");
 }
 static void earlyMaskAndDisableEnablePreserveOnlyMatchingSurface(){
  Renderer r=renderer();r.mapWindow=null;
  r.updateProtectedAreas(4,7,400,200,new float[]{0,0,400,200,12,0,0},new float[]{10,20,30,40});
  check(r.placementHandler.size()==0 && r.protectedAreasRevision==7,"frame before window is retained without busy loop");
  r.mapWindow=new Object();r.reattachCoordinator();
  check(r.overlayPlacement.rects.length==4,"window attach restores early composition");
  r.stopRenderer(false);check(r.protectedAreasGeneration==4,"disable keeps live-surface composition");
  r.mapWindow=new Object();r.map=new MapObject();r.reattachCoordinator();
  check(r.overlayPlacement.viewport[4]==12,"enable reapplies matching composition");
  r.stopRenderer(true);r.generation=5;r.width=400;r.height=200;r.mapWindow=new Object();
  r.reattachCoordinator();check(r.overlayPlacement.rects==null,"new surface cannot inherit old mask");
  r.updateProtectedAreas(5,1,400,200,null,new float[]{1,2,3,4});
  check(r.protectedAreasRevision==1,"new generation starts its own revision sequence");
 }
 static void destinationUploadRequiresCurrentMapAndCurrentPlacemark(){
  Renderer r=renderer();Placemark old=new Placemark();r.routeDestinationPlacemark=old;r.destinationPoint=new Point();
  Runnable callback=r.destinationUploadCallback(r.map,old);callback.run();
  check(!r.destinationReady && !old.visible,"upload is marshalled to main queue");
  r.placementHandler.runTo(1000);
  check(r.destinationReady && old.visible && r.overlayPlacement.reservations==1,"ready endpoint reserved within whole pass");
  Placemark current=new Placemark();r.routeDestinationPlacemark=current;r.destinationReady=false;
  callback.run();r.placementHandler.runTo(1000);
  check(!r.destinationReady && !current.visible,"old route endpoint cannot ready its replacement");
  Runnable staleMap=r.destinationUploadCallback(r.map,current);r.map=new MapObject();
  staleMap.run();r.placementHandler.runTo(1000);check(!r.destinationReady,"old map callback rejected");
 }
 static void nativeEventUploadRequiresCurrentMapAndRetainedEvent(){
  Renderer r=renderer();NativeEvents events=new NativeEvents();
  NativeEvents.ReadyEvent ready=new NativeEvents.ReadyEvent();Placemark mark=new Placemark();
  ready.key="one";ready.point=new Point();ready.placemark=mark;ready.width=24;ready.height=30;
  ready.anchor=new PointF(.5f,.5f);ready.scale=1;ready.zoomFunction=Collections.emptyList();
  events.readyEvents.add(ready);events.placementInvalidationListener=r::requestOverlayLayout;
  Runnable callback=events.uploadCallback(events.map,ready,mark);callback.run();events.main.runTo(1000);
  check(ready.ready && !mark.visible,"native event callback cannot show outside shared pass");
  r.routeRoadEventMapLayer.during=()->events.relayout(r.overlayPlacement);
  r.placementHandler.runTo(1000);
  check(mark.visible && r.overlayPlacement.reservations==1,"ready native body joins shared pass");
  ready.ready=false;events.readyEvents.clear();callback.run();events.main.runTo(1000);
  check(!ready.ready,"removed route event callback rejected");
  events.readyEvents.add(ready);events.map=new MapObject();callback.run();events.main.runTo(1000);
  check(!ready.ready,"detached owner callback rejected");
 }
 static void cameraListenerUsesActualWeakReferenceAbiAndExactRemoval(){
  Renderer r=renderer();MapObject owner=(MapObject)r.map;r.bindPlacementCameraListener();
  java.lang.ref.WeakReference<Object> registered=owner.added;
  check(registered!=null && registered==r.placementCameraListenerReference,"native API receives WeakReference wrapper");
  check(registered.get()==r.placementCameraListener && r.placementCameraListener!=null,
    "proxy stays strongly held while native weak registration lives");
  com.yandex.mapkit.map.CameraListener callback=(com.yandex.mapkit.map.CameraListener)registered.get();
  callback.onCameraPositionChanged();
  check(r.placementHandler.size()==1,"current camera callback invalidates layout");
  r.placementHandler.runTo(1000);check(r.overlayPlacement.begins==1,"camera motion gets complete pass");
  r.map=new MapObject();callback.onCameraPositionChanged();
  check(r.placementHandler.size()==0,"old map camera callback cannot invalidate replacement");
  r.map=owner;r.stopRenderer(false);
  check(owner.removed==registered,"remove must use exact registered WeakReference instance");
  check(r.placementCameraListener==null && r.placementCameraListenerReference==null,"detach releases both listener owners");
  callback.onCameraPositionChanged();check(r.placementHandler.size()==0,"late detached listener cannot schedule work");
 }
 static void layoutPauseIsBoundedAndNotScreenEvidence(){
  Renderer r=renderer();r.runtimeSurfaceAttached=true;
  r.relayoutOverlays(true);
  r.compositionDiagnostics.navigationInput(1100);
  android.os.SystemClock.now=2100;
  r.bindPlacementCameraListener();
  ((com.yandex.mapkit.map.CameraListener)r.placementCameraListener).onCameraPositionChanged();
  r.placementHandler.runTo(2100);
  check(NavigationBridgeClient.received==null,"no report in short window");
  android.os.SystemClock.now=22985;
  r.compositionDiagnostics.navigationInput(22950);
  r.relayoutOverlays(true);
  String report=NavigationBridgeClient.received;
  check(report!=null && report.contains("profile=hudMap, generation=4")
   && report.contains("max_layout_gap_ms=20885") && report.contains("max_input_gap_ms=21850")
   && report.contains("camera_changes=1") && report.contains("input_age_ms=35")
   && report.endsWith("physical_display=unknown"),"the same observed pause can be aligned with consumer timestamps");
  NavigationBridgeClient.received=null;
  android.os.SystemClock.now=25000;r.relayoutOverlays(true);
  check(NavigationBridgeClient.received==null,"at most one report per five seconds");
  NavigationBridgeClient.fail=true;
  android.os.SystemClock.now=31000;r.relayoutOverlays(true);
  check(!r.placementRunning && r.mapWindow!=null,"report failure must not break renderer");
  r.stopRenderer(false);
  check(r.compositionDiagnostics.layoutCompleted(70000,"hudMap",5,70000)==null,"no timing across surface owners");
 }
 static void handoffDiagnosticAfterSharedPass(){
  Renderer r=renderer();r.runtimeSurfaceAttached=true;r.profileSection="clusterMap";
  r.routeTrafficLightMapLayer.pendingHandoff="live=1, replaced=1, vertex=1, id_conflicts=0";
  NavigationBridgeClient.callback=()->r.stopRenderer(true);
  r.relayoutOverlays(true);
  check(NavigationBridgeClient.received.equals("light-handoff profile=clusterMap, generation=4, "
      +"live=1, replaced=1, vertex=1, id_conflicts=0, physical_display=unknown"),"aggregate handoff report");
  check(r.generation==-1 && r.mapWindow==null && !r.placementRunning,"handoff disconnect revived owner");
 }
 static void compositionDiagnosticsCannotRestoreDetachedMaskOrRejectValidGeometry(){
  Renderer r=renderer();NavigationBridgeClient.callback=()->r.stopRenderer(true);
  r.updateProtectedAreas(4,10,400,200,new float[]{0,0,400,200,0,0,0},new float[]{10,20,30,40});
  check(r.generation==-1 && r.mapWindow==null,"diagnostic transport synchronously detached renderer");
  check(r.protectedAreasGeneration==-1 && r.protectedRects==null && r.protectedViewport==null,
    "accepted geometry must not be restored after diagnostic disconnect");
  check(r.placementHandler.size()==0,"disconnect cancels previously scheduled placement");
  NavigationBridgeClient.callback=null;NavigationBridgeClient.fail=true;
  Renderer next=renderer();
  next.updateProtectedAreas(4,20,400,200,new float[]{0,0,400,200,0,0,0},new float[]{10,20,30,40});
  check(next.protectedAreasGeneration==4 && next.protectedAreasRevision==20 && next.protectedRects[0]==10,
    "a pure telemetry exception cannot reject valid geometry");
  check(next.placementHandler.size()==1,"accepted geometry still schedules shared layout");
  next.updateProtectedAreas(3,30,400,200,null,null);
  check(next.protectedAreasGeneration==4 && next.protectedAreasRevision==20,"rejected telemetry exception cannot replace mask");
 }
 public static void main(String[]args)throws Exception {
  MapLayoutSchedulingReplay.class.getDeclaredMethod(args[0]).invoke(null);
 }
}
'''
        replacements = {
            "PASS_FIELD": pass_field,
            "METHODS": methods,
            "ATTACH_MASK": attach_mask,
            "EVENT_FIELDS": event_fields,
            "EVENT_METHODS": event_methods,
            "DESTINATION_CALLBACK": upload_callback(renderer, "destinationImageCallback = PlacemarkImageBinding.load"),
            "EVENT_CALLBACK": upload_callback(events, "ready.callback = PlacemarkImageBinding.load"),
        }
        for placeholder in sorted(replacements, key=len, reverse=True):
            actual = replacements[placeholder]
            source = source.replace(placeholder, actual)
        file = cls.folder / "MapLayoutSchedulingReplay.java"
        file.write_text(source)
        diagnostics = cls.folder / "MapCompositionDiagnostics.java"
        diagnostics.write_text((JAVA / diagnostics.name).read_text().replace("package ru.natro.navigation;", ""))
        listener = cls.folder / "com/yandex/mapkit/map/CameraListener.java"
        listener.parent.mkdir(parents=True)
        listener.write_text("package com.yandex.mapkit.map; public interface CameraListener {"
                            "void onCameraPositionChanged();}")
        compiler = [shutil.which("javac")] if shutil.which("javac") else ["java", "com.sun.tools.javac.Main"]
        result = subprocess.run([*compiler, "-d", str(cls.folder), str(file), str(listener), str(diagnostics)],
                                capture_output=True, text=True)
        if result.returncode:
            raise AssertionError(result.stderr)

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, name):
        result = subprocess.run(["java", "-cp", str(self.folder), "MapLayoutSchedulingReplay", name],
                                capture_output=True, text=True)
        self.assertEqual(result.returncode, 0, result.stderr)

    def test_requests_coalesce_without_postponing_200ms_deadline(self):
        self.replay("coalescedFramesKeepOriginalDeadline")

    def test_aggregate_light_handoff_can_disconnect_only_after_layout(self):
        self.replay("handoffDiagnosticAfterSharedPass")

    def test_resuming_after_common_input_pause(self):
        self.replay("resumeAfterGap")

    def test_following_turn_requires_fresh_unique_route_and_one_complete_pass(self):
        self.replay("readyFollowingTurnOnlyAdvancesOneCompletePass")

    def test_last_throttled_frame_is_eventually_laid_out(self):
        self.replay("lastSuppressedFrameGetsGuaranteedDeferredPass")

    def test_callback_during_pass_is_deferred_without_recursion(self):
        self.replay("callbacksDuringPassNeverReenterOrLoseTheNextPass")

    def test_forced_pass_cancels_previous_queued_pass(self):
        self.replay("forcedPassConsumesOldQueuedWork")

    def test_detach_cancels_work_and_rejects_old_generation(self):
        self.replay("detachCancelsAndRejectsLateGeneration")

    def test_protected_area_frame_ownership_dimensions_and_sequence(self):
        self.replay("protectedAreasValidateOwnerDimensionsAndRevision")

    def test_early_frame_and_disable_enable_mask_lifecycle(self):
        self.replay("earlyMaskAndDisableEnablePreserveOnlyMatchingSurface")

    def test_destination_upload_guard_and_shared_reservation(self):
        self.replay("destinationUploadRequiresCurrentMapAndCurrentPlacemark")

    def test_native_event_upload_guard_and_shared_reservation(self):
        self.replay("nativeEventUploadRequiresCurrentMapAndRetainedEvent")

    def test_actual_camera_listener_weak_reference_abi_and_teardown(self):
        self.replay("cameraListenerUsesActualWeakReferenceAbiAndExactRemoval")

    def test_producer_timing_after_a_pause_is_bounded_and_generation_scoped(self):
        self.replay("layoutPauseIsBoundedAndNotScreenEvidence")

    def test_diagnostic_reentrant_disconnect_and_failure_cannot_mutate_geometry(self):
        self.replay("compositionDiagnosticsCannotRestoreDetachedMaskOrRejectValidGeometry")
