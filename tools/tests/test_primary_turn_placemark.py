"""Exercise the production placemark against a small recording MapKit surface."""
from pathlib import Path
import subprocess
import tempfile
import unittest


SOURCE = (Path(__file__).resolve().parents[2] / "navigator-mod/src/main/java/ru/natro/navigation")


class TestPrimaryTurnPlacemark(unittest.TestCase):
    @staticmethod
    def recording_sources():
        return {
            "android.graphics.Bitmap": """public class Bitmap {
              int w=180,h=90; public Bitmap(){} public Bitmap(int w,int h){this.w=w;this.h=h;}
              public boolean isRecycled(){return false;}
              public int getWidth(){return w;} public int getHeight(){return h;}
            }""",
            "android.os.SystemClock": "public class SystemClock {public static long now=1000; public static long elapsedRealtime(){return now;}}",
            "com.yandex.mapkit.map.Callback": "public interface Callback {void onTaskFinished();}",
            "android.graphics.RectF": """public class RectF { public float left,top,right,bottom;
              public RectF(float a,float b,float c,float d){left=a;top=b;right=c;bottom=d;}
              public RectF(RectF r){this(r.left,r.top,r.right,r.bottom);}
              public void inset(float x,float y){left+=x;top+=y;right-=x;bottom-=y;} }""",
            "android.graphics.PointF": """public class PointF {
              public final float x,y; public PointF(float x,float y){this.x=x;this.y=y;}
            }""",
            "com.yandex.mapkit.geometry.Point": """public class Point {
              public final double x,y; public Point(double x,double y){this.x=x;this.y=y;}
            }""",
            "com.yandex.mapkit.map.RotationType": "public enum RotationType {NO_ROTATION}",
            "com.yandex.mapkit.map.MapObject": "public class MapObject {}",
            "com.yandex.mapkit.map.IconStyle": """public class IconStyle {
              public android.graphics.PointF anchor; public float scale;
              public void setAnchor(android.graphics.PointF p){anchor=p;}
              public void setScale(Float f){scale=f;} public void setFlat(Boolean f){}
              public void setRotationType(RotationType r){} public void setZIndex(Float f){}
            }""",
            "com.yandex.runtime.image.ImageProvider": """public class ImageProvider {
              public android.graphics.Bitmap bitmap;
              public static ImageProvider fromBitmap(android.graphics.Bitmap b){
                ImageProvider p=new ImageProvider(); p.bitmap=b; return p;
              }
            }""",
            "ru.natro.navigation.RecordingMap": """
              import android.graphics.Bitmap;
              import com.yandex.mapkit.geometry.Point;
              import com.yandex.mapkit.map.*;
              import com.yandex.runtime.image.ImageProvider;
              class RecordingMap {
                static final class Pin extends MapObject {
                  Point point; ImageProvider image; IconStyle style; boolean visible; Callback loaded;
                  static boolean immediate=true;
                  static Pin expectedReplacement;
                  public void setVisible(boolean v){
                    if(visible && !v && expectedReplacement!=null)check(expectedReplacement.visible);
                    visible=v;
                  }
                  public void setGeometry(Point p){point=p;}
                  public void setIcon(ImageProvider p,IconStyle s,Callback c){image=p;style=s;loaded=c;if(immediate)c.onTaskFinished();}
                }
                Pin pin; int creations; java.util.List<Pin> pins=new java.util.ArrayList<>();
                public Pin addEmptyPlacemark(Point p){creations++;pin=new Pin();pin.point=p;pins.add(pin);return pin;}
                public void remove(MapObject p){pins.remove(p);if(pin==p)pin=null;}
                public static final class Screen {
                  final float x,y; Screen(float x,float y){this.x=x;this.y=y;}
                  public float getX(){return x;} public float getY(){return y;}
                }
                public static final class Window {
                  float x=300,y=120; boolean available=true;
                  public Screen worldToScreen(Point p){return available?new Screen(x+(float)((p.y-37)*1000),y+(float)((p.x-55)*1000)):null;}
                }
                static void frame(PrimaryTurnPlacemark p, RecordingMap m, MapOverlayPlacementCoordinator c,
                                  PrimaryTurnSample s,int scale,LaneGuidanceAppearance style)throws Exception {
                  c.beginLayout();p.show(m,s,scale,5f,c,style,()->{});p.reserve(c);
                }
                @SuppressWarnings("unchecked")
                static java.util.List<?> reservations(MapOverlayPlacementCoordinator c)throws Exception {
                  java.lang.reflect.Field f=c.getClass().getDeclaredField("reservations");f.setAccessible(true);
                  return (java.util.List<?>)f.get(c);
                }
                static java.util.List<android.graphics.RectF> primaryBounds(MapOverlayPlacementCoordinator c)throws Exception {
                  java.util.List<android.graphics.RectF> result=new java.util.ArrayList<>();
                  for(Object r:reservations(c)) {
                    java.lang.reflect.Field owner=r.getClass().getDeclaredField("owner");owner.setAccessible(true);
                    java.lang.reflect.Field bounds=r.getClass().getDeclaredField("bounds");bounds.setAccessible(true);
                    if(owner.get(r).equals("primary_turn"))result.add((android.graphics.RectF)bounds.get(r));
                  }
                  return result;
                }
                static PrimaryTurnSample revision(PrimaryTurnSample prior,boolean artwork) {
                  PrimaryTurnSample s=new PrimaryTurnSample();s.texture.source=prior.texture.source;
                  s.texture.combined=prior.texture.combined;
                  if(artwork)s.texture.artwork=new CombinedLaneArtwork();
                  return s;
                }
                static PrimaryTurnSample nativeInput(PrimaryTurnSample prior,int meters,long now){
                  PrimaryTurnSample s=prior==null?new PrimaryTurnSample():revision(prior,false);
                  s.texture.provider=new FactoryTurnArtwork(new Object(),meters);
                  s.texture.bitmap=null;s.texture.combined=false;
                  s.sampledAt=now;android.os.SystemClock.now=now;
                  return s;
                }
                static void obstruction(MapOverlayPlacementCoordinator c,android.graphics.RectF r) {
                  // Reserve an exact observed rectangle at the same world point, with a matching
                  // screen-space body. This is a different owner's immutable obstacle.
                  float left=r.left+8,top=r.top+8,right=r.right-8,bottom=r.bottom-8;
                  c.reserveExact("camera","block",55,37,new MapOverlayPlacementCoordinator.Footprint(
                    "FIXED",728,190,300f/728,120f/190,new android.graphics.RectF(left,top,right,bottom)));
                }
                public static void main(String[] args)throws Exception{
                  RecordingMap map=new RecordingMap();Window window=new Window();
                  MapOverlayPlacementCoordinator c=new MapOverlayPlacementCoordinator();c.attach(window,728,190);
                  PrimaryTurnPlacemark p=new PrimaryTurnPlacemark();PrimaryTurnSample s=new PrimaryTurnSample();
                  // Equal texture dimensions alone do not describe the same body/leader image.
                  TurnBalloonLayout wide=new TurnBalloonLayout(100,50,8,"LEFT_CENTER",0);
                  TurnBalloonLayout longerLeader=new TurnBalloonLayout(84,50,8,"LEFT_CENTER",1);
                  check(wide.width==longerLeader.width && !wide.sameImage(longerLeader));
                  NavigatorStatePublisher.LaneGuidanceFrame lane=new NavigatorStatePublisher.LaneGuidanceFrame();
                  check(PrimaryTurnPlacemark.isCurrent(s,4,true,2000,1500));
                  check(!PrimaryTurnPlacemark.isCurrent(s,4,true,2500,1500));
                  check(!PrimaryTurnPlacemark.isCurrent(s,5,true,2000,1500));
                  check(!PrimaryTurnPlacemark.isCurrent(s,4,false,2000,1500));
                  check(!PrimaryTurnPlacemark.isCurrent(s,4,true,999,1500));
                  check(!PrimaryTurnPlacemark.isCurrent(null,4,true,2000,1500));
                  LaneGuidanceAppearance style=new LaneGuidanceAppearance();
                  frame(p,map,c,s,125,style);
                  check(!map.pin.visible && !p.replacesCard(s,c)); // Even a synchronous upload waits for a new pass.
                  check(primaryBounds(c).size()==1);
                  check(!c.reserveExactIfClear("alternative","probe",55,37,
                    new MapOverlayPlacementCoordinator.Footprint("FIXED",225,113,.15f,.85f)));
                  frame(p,map,c,s,125,style);
                  check(map.pin.visible && map.pin.point.x==55 && map.pin.point.y==37);
                  check(map.pin.image.bitmap==s.texture.bitmap && map.pin.style.scale==1.25f);
                  check(map.pin.style.anchor.x==.15f && map.pin.style.anchor.y==.85f);
                  android.graphics.RectF raw=primaryBounds(c).get(0);
                  check(close(raw.right-raw.left,225+16) && close(raw.bottom-raw.top,113+16));
                  check(p.replaces(lane) && p.replacesCard(s,c));
                  window.available=false;check(!p.replacesCard(s,c));window.available=true;
                  lane.routeSegmentIndex=6;lane.routeSegmentPosition=0;check(p.replaces(lane));
                  lane.routeSegmentIndex=8;check(!p.replaces(lane));
                  lane.routeSegmentIndex=5;lane.routeSegmentPosition=1;lane.latitude+=.0001;
                  check(!p.replaces(lane));lane.latitude=55;lane.routeSegmentPosition=Double.NaN;
                  check(!p.replaces(lane));lane.routeSegmentPosition=1;

                  // F6: a raw texture wholly inside the viewport still cannot cover a fixed sign.
                  c.beginLayout();obstruction(c,raw);p.show(map,s,125,5f,c,style,()->{});p.reserve(c);
                  check(map.pins.isEmpty() && !p.replacesCard(s,c) && primaryBounds(c).isEmpty());
                  c.beginLayout();p.show(map,s,125,5f,c,style,()->{});Pin rawLoading=map.pin;
                  check(!rawLoading.visible);frame(p,map,c,s,125,style);check(rawLoading.visible);

                  // F2/F7: body (not full bitmap padding) is retained through upload and re-layout.
                  Pin old=rawLoading;Pin.immediate=false;
                  s=revision(s,true);
                  frame(p,map,c,s,125,style);Pin replacement=map.pin;
                  check(old.visible && !replacement.visible && map.pins.size()==2);
                  check(primaryBounds(c).size()==2);
                  frame(p,map,c,s,125,style);
                  check(map.pin==replacement && primaryBounds(c).size()==2);
                  replacement.loaded.onTaskFinished();check(!replacement.visible && old.visible);
                  frame(p,map,c,s,125,style);
                  check(replacement.visible && !old.visible && map.pins.size()==1);
                  android.graphics.RectF body=primaryBounds(c).get(0);
                  check(close(body.right-body.left,Math.round(90*1.25f)+16));
                  check(close(body.bottom-body.top,Math.round(45*1.25f)+16));
                  frame(p,map,c,s,125,style);check(primaryBounds(c).size()==1);

                  // Metre revisions cannot cancel a still-current upload or renew different pixels.
                  PrimaryTurnSample update=revision(s,true);frame(p,map,c,update,125,style);Pin inFlight=map.pin;
                  PrimaryTurnSample newest=update;
                  for(int i=0;i<10;i++){
                    newest=revision(s,true);frame(p,map,c,newest,125,style);
                    check(map.pin==inFlight && !inFlight.visible && replacement.visible);
                    check(primaryBounds(c).size()==2);
                  }
                  inFlight.loaded.onTaskFinished();check(!inFlight.visible && replacement.visible);
                  frame(p,map,c,newest,125,style);check(inFlight.visible && !replacement.visible);
                  check(map.pin!=inFlight && !map.pin.visible); // Latest revision loads without blanking the bounded predecessor.
                  Pin latest=map.pin;latest.loaded.onTaskFinished();frame(p,map,c,newest,125,style);
                  check(latest.visible && !inFlight.visible);s=newest;

                  // F7: an obstacle arriving after upload starts is rechecked before publication.
                  p.clear(map,c);s=new PrimaryTurnSample();
                  frame(p,map,c,s,125,style);Pin blocked=map.pin;raw=primaryBounds(c).get(0);
                  blocked.loaded.onTaskFinished();check(!blocked.visible);
                  c.beginLayout();obstruction(c,raw);p.show(map,s,125,5f,c,style,()->{});p.reserve(c);
                  check(!blocked.visible && map.pins.isEmpty() && !p.replacesCard(s,c));
                  // A late callback and a changed route identity must not resurrect the removed pin.
                  blocked.loaded.onTaskFinished();check(map.pins.isEmpty());
                  frame(p,map,c,s,125,style);Pin previousRoute=map.pin;
                  PrimaryTurnSample nextRoute=revision(s,false);nextRoute.routeEpoch=5;
                  frame(p,map,c,nextRoute,125,style);Pin next=map.pin;
                  previousRoute.loaded.onTaskFinished();check(!previousRoute.visible && !next.visible);
                  p.clear(map,c);next.loaded.onTaskFinished();check(map.pins.isEmpty());

                  // A same-id source for another route segment/action is not the old maneuver.
                  s=new PrimaryTurnSample();frame(p,map,c,s,125,style);Pin wrongIdentity=map.pin;
                  PrimaryTurnSample changedIdentity=revision(s,false);changedIdentity.turn.routeSegmentIndex++;
                  frame(p,map,c,changedIdentity,125,style);wrongIdentity.loaded.onTaskFinished();
                  check(!wrongIdentity.visible && !p.replacesCard(changedIdentity,c));p.clear(map,c);

                  // Unknown/outside projection and expired evidence never authorize a handoff.
                  s=new PrimaryTurnSample();frame(p,map,c,s,125,style);Pin offscreen=map.pin;
                  window.available=false;offscreen.loaded.onTaskFinished();frame(p,map,c,s,125,style);
                  check(map.pins.isEmpty() && !p.replacesCard(s,c));window.available=true;
                  frame(p,map,c,s,125,style);Pin expired=map.pin;
                  // Newer metre pixels do not refresh the timestamp of the in-flight bitmap.
                  android.os.SystemClock.now=2400;
                  PrimaryTurnSample recent=revision(s,false);recent.sampledAt=2400;
                  frame(p,map,c,recent,125,style);check(map.pin==expired);
                  android.os.SystemClock.now=3000;expired.loaded.onTaskFinished();
                  check(map.pins.isEmpty() && primaryBounds(c).isEmpty() && !expired.visible);
                  p.clear(map,c);check(!p.replaces(lane));

                  // Data withdrawal is immediate while a shared pass is deferred. It performs
                  // no new placement, preserves valid metre revisions, and disarms late uploads.
                  android.os.SystemClock.now=1000;s=new PrimaryTurnSample();
                  frame(p,map,c,s,125,style);map.pin.loaded.onTaskFinished();frame(p,map,c,s,125,style);
                  Pin visibleBefore=map.pin;PrimaryTurnSample meter=revision(s,false);
                  frame(p,map,c,meter,125,style);Pin pendingBefore=map.pin;
                  p.withdrawInvalid(map,meter,c);
                  check(visibleBefore.visible && !pendingBefore.visible && map.pins.size()==2);
                  check(p.nextEvidenceExpiryElapsedMs()==2500);
                  PrimaryTurnSample invalidated=revision(meter,false);invalidated.routeEpoch++;
                  p.withdrawInvalid(map,invalidated,c);
                  check(!visibleBefore.visible && !pendingBefore.visible && map.pins.isEmpty() && primaryBounds(c).isEmpty());
                  pendingBefore.loaded.onTaskFinished();check(map.pins.isEmpty());
                  frame(p,map,c,s,125,style);Pin identityPending=map.pin;
                  changedIdentity=revision(s,false);changedIdentity.turn.action="left";
                  p.withdrawInvalid(map,changedIdentity,c);identityPending.loaded.onTaskFinished();
                  check(map.pins.isEmpty() && primaryBounds(c).isEmpty());
                  frame(p,map,c,s,125,style);map.pin.loaded.onTaskFinished();frame(p,map,c,s,125,style);
                  Pin expiredVisible=map.pin;android.os.SystemClock.now=2600;
                  p.withdrawInvalid(map,s,c);check(!expiredVisible.visible && map.pins.isEmpty());
                  android.os.SystemClock.now=1000;s=new PrimaryTurnSample();
                  frame(p,map,c,s,125,style);map.pin.loaded.onTaskFinished();frame(p,map,c,s,125,style);
                  expiredVisible=map.pin;android.os.SystemClock.now=2000;meter=revision(s,false);meter.sampledAt=2000;
                  frame(p,map,c,meter,125,style);pendingBefore=map.pin;
                  check(p.nextEvidenceExpiryElapsedMs()==2500);
                  android.os.SystemClock.now=2600;p.withdrawInvalid(map,meter,c);
                  check(!expiredVisible.visible && !pendingBefore.visible && map.pins.size()==1
                    && p.nextEvidenceExpiryElapsedMs()==3500);
                  pendingBefore.loaded.onTaskFinished();check(!pendingBefore.visible);
                  frame(p,map,c,meter,125,style);check(pendingBefore.visible);
                  p.clear(map,c);
                  nativeTurns(map,window,c,p,style);
                  nativeStructureSwap(map,c,p,style);
                }
                static PrimaryTurnSample update(PrimaryTurnSample prior,int meters,long now,
                                                boolean lanes,long structure){
                  PrimaryTurnSample s=nativeInput(prior,meters,now);
                  s.texture.combined=lanes;s.texture.associationRevision=structure;
                  return s;
                }
                static void nativeStructureSwap(RecordingMap map,MapOverlayPlacementCoordinator c,
                                                PrimaryTurnPlacemark p,LaneGuidanceAppearance style)throws Exception {
                  p.clear(map,c);Pin.immediate=false;
                  c.updateNavigationState(true,true,2,0,55.045,37,32);
                  // Changes before first entry neither bypass nor restart the 400ms gate.
                  PrimaryTurnSample s=update(null,180,10000,true,1);frame(p,map,c,s,100,style);
                  s=update(s,179,10399,false,2);p.withdrawInvalid(map,s,c);frame(p,map,c,s,100,style);
                  check(map.pins.isEmpty() && p.nextEvidenceExpiryElapsedMs()==10400);
                  android.os.SystemClock.now=10400;frame(p,map,c,s,100,style);Pin old=map.pin;
                  old.loaded.onTaskFinished();frame(p,map,c,s,100,style);check(old.visible);

                  // Replay the 596ms interval observed on the cluster with successive metre updates.
                  s=update(s,176,10600,true,3);p.withdrawInvalid(map,s,c);frame(p,map,c,s,100,style);
                  Pin lanes=map.pin;
                  check(lanes!=old && old.visible && !lanes.visible && primaryBounds(c).size()==2);
                  check(p.transitionState(s).contains("structure_pending=true") && p.replacesCard(s,c));
                  check(!p.displayedEnabled(true,false) && p.displayedEnabled(false,true));
                  for(int i=1;i<=5;i++){
                    s=update(s,176-i,10600+i*100,true,3);p.withdrawInvalid(map,s,c);frame(p,map,c,s,100,style);
                    check(map.pin==lanes && old.visible && !lanes.visible && p.replacesCard(s,c));
                  }
                  android.os.SystemClock.now=11196;lanes.loaded.onTaskFinished();
                  check(old.visible && !lanes.visible);
                  Pin.expectedReplacement=lanes;frame(p,map,c,s,100,style);Pin.expectedReplacement=null;
                  check(!old.visible && lanes.visible && p.replacesCard(s,c) && p.replaces(new NavigatorStatePublisher.LaneGuidanceFrame()));
                  check(p.progress(s).contains("last_upload_ms=596") && !p.displayedEnabled(false,true));
                  check(!p.transitionState(s).contains("structure_pending=true"));

                  // A new caption supersedes an uncommitted metre callback, even in the same lane mode.
                  Pin meter=map.pin;check(meter!=lanes && !meter.visible);
                  s=update(s,168,11200,true,4);p.withdrawInvalid(map,s,c);
                  meter.loaded.onTaskFinished();frame(p,map,c,s,100,style);Pin caption=map.pin;
                  check(lanes.visible && !meter.visible && !caption.visible && caption!=meter && map.pins.size()==2);
                  // And a change back to a plain sign invalidates an already completed hidden upload.
                  caption.loaded.onTaskFinished();s=update(s,165,11300,false,5);
                  frame(p,map,c,s,100,style);Pin plain=map.pin;
                  check(lanes.visible && !caption.visible && !plain.visible && caption!=plain);
                  plain.loaded.onTaskFinished();Pin.expectedReplacement=plain;
                  frame(p,map,c,s,100,style);Pin.expectedReplacement=null;
                  check(plain.visible && !lanes.visible && map.pins.size()==1);

                  // A newer structure cannot extend the displayed image's own 1.5s budget.
                  s=update(s,160,11900,true,6);frame(p,map,c,s,100,style);Pin slow=map.pin;
                  s=update(s,158,12799,true,6);p.withdrawInvalid(map,s,c);frame(p,map,c,s,100,style);
                  check(plain.visible && !slow.visible && p.nextEvidenceExpiryElapsedMs()==12800);
                  android.os.SystemClock.now=12800;p.withdrawInvalid(map,s,c);
                  check(!plain.visible && !slow.visible && !p.replacesCard(s,c));
                  check(p.transitionState(s).contains("last_withdrawal=image_expired"));
                  slow.loaded.onTaskFinished();s.routeEpoch++;p.withdrawInvalid(map,s,c);
                  check(!slow.visible && map.pins.isEmpty() && primaryBounds(c).isEmpty());

                  // A conflict during a structural update cancels both images immediately.
                  s=update(null,150,13000,false,7);frame(p,map,c,s,100,style);
                  s=update(s,149,13400,false,7);frame(p,map,c,s,100,style);old=map.pin;
                  old.loaded.onTaskFinished();frame(p,map,c,s,100,style);check(old.visible);
                  s=update(s,148,13450,true,8);frame(p,map,c,s,100,style);lanes=map.pin;
                  c.setProtectedAreas(null,new float[]{0,0,728,190});frame(p,map,c,s,100,style);
                  lanes.loaded.onTaskFinished();
                  check(!old.visible && !lanes.visible && map.pins.isEmpty() && primaryBounds(c).isEmpty());
                  check(p.transitionState(s).contains("last_withdrawal=no_room"));
                  c.setProtectedAreas(null,null);p.clear(map,c);

                  // Inside 20 m a continuous change is allowed. A stale image cannot sponsor reentry.
                  s=update(null,35,14000,false,9);frame(p,map,c,s,100,style);
                  s=update(s,22,14400,false,9);frame(p,map,c,s,100,style);old=map.pin;
                  old.loaded.onTaskFinished();frame(p,map,c,s,100,style);
                  s=update(s,19,14500,true,10);frame(p,map,c,s,100,style);lanes=map.pin;
                  check(old.visible && !lanes.visible && old!=lanes);
                  s=update(s,15,15500,true,10);frame(p,map,c,s,100,style);
                  android.os.SystemClock.now=15900;lanes.loaded.onTaskFinished();
                  p.withdrawInvalid(map,s,c);frame(p,map,c,s,100,style);
                  check(!lanes.visible && !old.visible && map.pins.isEmpty() && p.placementReason().equals("late_entry"));
                }
                static void nativeTurns(RecordingMap map,Window window,MapOverlayPlacementCoordinator c,
                                        PrimaryTurnPlacemark p,LaneGuidanceAppearance style)throws Exception {
                  FactoryTurnRenderer factory=new FactoryTurnRenderer();p.setFactory(factory,false);
                  c.updateNavigationState(true,true,2,0,55.045,37,32);
                  Pin.immediate=false;
                  PrimaryTurnSample s=nativeInput(null,801,4000);
                  frame(p,map,c,s,100,style);check(map.pins.isEmpty() && factory.renders==0);
                  s=nativeInput(s,800,4100);
                  frame(p,map,c,s,100,style);check(map.pins.isEmpty() && p.nextEvidenceExpiryElapsedMs()==4500);
                  s=nativeInput(s,799,4499);frame(p,map,c,s,100,style);check(map.pins.isEmpty());
                  // A protected area during the 400ms period resets the timer on this display only.
                  c.setProtectedAreas(null,new float[]{0,0,728,190});
                  frame(p,map,c,s,100,style);
                  c.setProtectedAreas(null,null);
                  s=nativeInput(s,798,4500);frame(p,map,c,s,100,style);check(map.pins.isEmpty());
                  s=nativeInput(s,790,4900);frame(p,map,c,s,100,style);
                  Pin uploading=map.pin;check(uploading!=null && !uploading.visible && !p.replacesCard(s,c));
                  check(uploading.style.scale==1f && factory.renders==1);
                  s=nativeInput(s,789,4950);frame(p,map,c,s,100,style);check(map.pin==uploading);
                  uploading.loaded.onTaskFinished();check(!p.replacesCard(s,c));
                  frame(p,map,c,s,100,style);Pin latest=map.pin;
                  check(p.replacesCard(s,c)&&uploading.visible && latest!=uploading && !latest.visible);
                  latest.loaded.onTaskFinished();frame(p,map,c,s,100,style);
                  check(latest.visible && !uploading.visible && map.pins.size()==1 && factory.renders==2);
                  check(latest.image.bitmap==factory.last && p.replacesCard(s,c));
                  check(close(primaryBounds(c).get(0).right-primaryBounds(c).get(0).left,116));
                  // New bounds are effective before the next shared layout and do not mutate it.
                  c.setProtectedAreas(null,new float[]{0,0,728,190});
                  check(!p.replacesCard(s,c) && primaryBounds(c).size()==1);
                  c.setProtectedAreas(null,null);check(p.replacesCard(s,c));
                  // An admitted sign may continue inside 20 m. A changed owner may not re-enter there.
                  s=nativeInput(s,10,5000);frame(p,map,c,s,100,style);
                  check(latest.visible);Pin late=map.pin;
                  s=nativeInput(null,10,5100);p.withdrawInvalid(map,s,c);
                  late.loaded.onTaskFinished();frame(p,map,c,s,100,style);
                  check(map.pins.isEmpty() && !p.replacesCard(s,c));
                  // No space above the anchor for the initial full height.
                  window.y=45;s=nativeInput(s,100,5400);frame(p,map,c,s,100,style);
                  check(p.placementReason().equals("approach_height"));
                  window.y=120;s=nativeInput(s,99,5500);frame(p,map,c,s,100,style);
                  s=nativeInput(s,95,5900);frame(p,map,c,s,100,style);Pin beforeObstacle=map.pin;
                  beforeObstacle.loaded.onTaskFinished();
                  c.setProtectedAreas(null,new float[]{0,0,728,190});frame(p,map,c,s,100,style);
                  check(!beforeObstacle.visible && !p.replacesCard(s,c) && map.pins.isEmpty());
                  c.setProtectedAreas(null,null);
                  s=nativeInput(s,90,6000);frame(p,map,c,s,100,style);
                  s=nativeInput(s,85,6400);frame(p,map,c,s,100,style);Pin stalled=map.pin;
                  // Repeated same-content samples cannot renew a missing GPU completion forever.
                  s.sampledAt=android.os.SystemClock.now=7100;frame(p,map,c,s,100,style);
                  check(p.nextEvidenceExpiryElapsedMs()==7900);
                  s.sampledAt=android.os.SystemClock.now=7900;p.withdrawInvalid(map,s,c);
                  frame(p,map,c,s,100,style);Pin retry=map.pin;
                  check(retry!=stalled&&!retry.visible);stalled.loaded.onTaskFinished();
                  check(!p.replacesCard(s,c));retry.loaded.onTaskFinished();frame(p,map,c,s,100,style);
                  check(p.replacesCard(s,c));p.clear(map,c);
                  c.updateNavigationState(false,false,0,0,Double.NaN,Double.NaN,0);
                  s=nativeInput(s,75,8500);frame(p,map,c,s,100,style);check(map.pins.isEmpty());
                }
                static boolean close(float a,float b){return Math.abs(a-b)<.01f;}
                static void check(boolean condition){if(!condition)throw new AssertionError();}
              }
              class NavigatorStatePublisher {
                static class RouteTurnFrame {
                  String id="turn",action="right"; double latitude=55,longitude=37,routeSegmentPosition=1;
                  int routeSegmentIndex=5; boolean hasContent(){return true;}
                }
                static class LaneGuidanceFrame extends RouteTurnFrame {}
              }
              class StockTurnTextures {
                static class Texture {
                  long associationRevision;
                  Object source=new Object(),provider;CombinedLaneArtwork artwork; Bitmap bitmap=new Bitmap(); boolean combined=true;float anchorX=.15f,anchorY=.85f;
                }
              }
              class LaneGuidanceAppearance {boolean same(LaneGuidanceAppearance x){return x==this;}}
              class FactoryTurnRenderer {
                int renders;Bitmap last;
                void reset(){}
                java.util.List<MapOverlayPlacementCoordinator.Footprint> prepareIntermediate(
                  MapOverlayPlacementCoordinator c, int variant) {return java.util.Collections.emptyList();}
                java.util.List<MapOverlayPlacementCoordinator.Footprint> prepareOuter(MapOverlayPlacementCoordinator c){
                  return java.util.Collections.emptyList();
                }
                java.util.List<MapOverlayPlacementCoordinator.Footprint> prepareFar(MapOverlayPlacementCoordinator c){
                  return java.util.Collections.emptyList();
                }
                java.util.List<MapOverlayPlacementCoordinator.Footprint> prepareExtended(MapOverlayPlacementCoordinator c){
                  return java.util.Collections.emptyList();
                }
                java.util.List<MapOverlayPlacementCoordinator.Footprint> prepare(FactoryTurnArtwork input,
                           boolean lanes,boolean night,LaneGuidanceAppearance style,int scale,
                           MapOverlayPlacementCoordinator c){
                  java.util.List<MapOverlayPlacementCoordinator.Footprint> result=new java.util.ArrayList<>();
                  for(String side:MapOverlayPlacementCoordinator.placementLegNames()){
                    TurnBalloonLayout l=new TurnBalloonLayout(lanes?132:100,lanes?48:40,12,side);
                    result.add(new MapOverlayPlacementCoordinator.Footprint(side,l.width,l.height,
                        l.anchorX(),l.anchorY(),new android.graphics.RectF(l.left,l.top,l.right,l.bottom)));
                  }
                  return result;
                }
                Bitmap render(MapOverlayPlacementCoordinator.Footprint f){
                  ++renders;return last=new Bitmap(f.width,f.height);
                }
              }
              class CombinedLaneArtwork {
                float bodyWidth(LaneGuidanceAppearance a){return 90;} float bodyHeight(LaneGuidanceAppearance a){return 45;}
                Bitmap renderPlaced(LaneGuidanceAppearance a,float scale,TurnBalloonLayout l){return new Bitmap(l.width,l.height);}
              }
              class PrimaryTurnSample {
                static final long FRESH_MS=1500;
                long routeEpoch=4,sampledAt=1000;
                NavigatorStatePublisher.RouteTurnFrame turn=new NavigatorStatePublisher.RouteTurnFrame();
                StockTurnTextures.Texture texture=new StockTurnTextures.Texture();
              }
              class MapObjectLayerFactory {
                static void hideUntilTextured(Object pin){((RecordingMap.Pin)pin).setVisible(false);}
              }
            """,
        }

    def test_exact_texture_position_and_lane_replacement(self):
        fixtures = self.recording_sources()
        with tempfile.TemporaryDirectory() as working:
            root = Path(working)
            paths = []
            for name, body in fixtures.items():
                package, simple = name.rsplit(".", 1)
                destination = root / (simple + ".java")
                destination.write_text(f"package {package};\n{body}")
                paths.append(str(destination))
            subprocess.run(["java", "com.sun.tools.javac.Main", "-d", str(root), *paths, str(SOURCE / "ReflectMethods.java"),
                            str(SOURCE / "PrimaryTurnPlacemark.java"), str(SOURCE / "FactoryTurnArtwork.java"),
                            str(SOURCE / "TurnBalloonLayout.java"),
                            str(SOURCE / "MapOverlayPlacementCoordinator.java")], check=True)
            subprocess.run(["java", "-cp", str(root), "ru.natro.navigation.RecordingMap"], check=True)
