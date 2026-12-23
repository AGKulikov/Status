"""Execute production card paint paths with recording Canvas/resource doubles."""
from pathlib import Path
import subprocess
import tempfile
import unittest
from test_map_visibility_recovery import method

ROOT = Path(__file__).resolve().parents[2]
JAVA = ROOT / "app/src/main/java/dezz/status/widget"

class PersistentCardAreasTest(unittest.TestCase):
    def test_actual_main_card_paint_is_protected_independently_of_map_readiness(self):
        hud = (JAVA / "hud/HudCanvasView.java").read_text()
        cluster = (JAVA / "instrument/InstrumentClusterView.java").read_text()
        hud_methods = "\n".join(method(hud, s) for s in (
            "private void protectDrawnBounds(", "private void drawCombinedNavigation("))
        cluster_methods = "\n".join(method(cluster, s) for s in (
            "private void protectDrawnBounds(", "private void protectNavigationMetrics(",
            "private void drawNavigationManeuverDetails(", "private void drawNavigationInfo("))
        insets = method((JAVA / "hud/ManeuverCardInsets.java").read_text(), "public final class ManeuverCardInsets")
        insets = insets.replace("public final class", "static final class").replace("JSONObject", "Options")
        renderer = (JAVA / "hud/StockManeuverCardRenderer.java").read_text()
        layout = renderer[renderer.index("    private long layoutGeneration"):renderer.index("    public void recordInsets(")]
        layout += method(renderer, "public void recordInsets(")
        layout = layout.replace("JSONObject", "Options").replace("android.os.SystemClock", "Clock")
        replay = r'''import java.util.*;
import dezz.status.widget.navigation.MapProtectedAreasCollector;
import dezz.status.widget.navigation.ManeuverCardLayoutState;
class CardReplay {
 static class ManeuverCardSpacing {static final int MAX_INSET=60, DEFAULT_INSET=6;}
 static class JSONException extends Exception {}
 INSETS
 @interface NonNull {} @interface Nullable {}
 static class RectF {float left,top,right,bottom;RectF(){}RectF(float l,float t,float r,float b){set(l,t,r,b);}RectF(RectF r){set(r);}
  void set(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}void set(RectF r){set(r.left,r.top,r.right,r.bottom);}
  float width(){return right-left;}float height(){return bottom-top;}float centerX(){return(left+right)/2;}float centerY(){return(top+bottom)/2;}
  boolean isEmpty(){return width()<=0||height()<=0;}void inset(float x,float y){left+=x;top+=y;right-=x;bottom-=y;}}
 static class Color {static final int WHITE=0xffffffff;static int alpha(int c){return c>>>24;}}
 static class Paint {int color;enum Style {FILL,STROKE}enum Align {LEFT,CENTER}
  void setColor(int c){color=c;}void clearShadowLayer(){}void setStyle(Style s){}void setStrokeWidth(float w){}
  void setTypeface(Object t){}void setTextSize(float s){}float measureText(String s){return s.length()*8f;}}
 static class Canvas {int draws;void drawRoundRect(RectF b,float x,float y,Paint p){if(!b.isEmpty()&&Color.alpha(p.color)>0)draws++;}}
 static class Options extends HashMap<String,Object> {boolean has(String key){return containsKey(key);}boolean optBoolean(String k,boolean d){return containsKey(k)?(Boolean)get(k):d;}
  int optInt(String k,int d){return containsKey(k)?((Number)get(k)).intValue():d;}String optString(String k,String d){return containsKey(k)?String.valueOf(get(k)):d;}}
 static class StockManeuverCardState {boolean enabled=true,visible=true;String nextRoad="";
  StockManeuverCardState forHudCard(){return this;}}
 static class StockManeuverCardRenderer {static final StockManeuverCardState EDITOR_PREVIEW=new StockManeuverCardState();}
 static class Clock {static long now;static long elapsedRealtime(){return now;}}
 static class DiagnosticJournal {
  static long generation=1;static int count;static String line="";
  static long recordingGeneration(){return generation;}
  static void infoAsync(String name,String detail){count++;line=detail;}
 }
 static class Renderer {String target="test";boolean editor=false;LAYOUT_METHOD
  boolean resources=true;boolean available(StockManeuverCardState c){return c.enabled&&c.visible&&resources;}
  void draw(Canvas c,StockManeuverCardState s,RectF b,Options o,float scale,int size,int weight,int text,int detail){if(available(s)&&!b.isEmpty()&&(Color.alpha(text)>0||(!s.nextRoad.isEmpty()&&o.optBoolean("showDirection",true)&&Color.alpha(detail)>0)))c.draws++;}}
 static class HudConfig {int globalBrightness=100;}
 static class HudElementConfig {Options options=new Options();int brightness=100,fontSizeSp=25,fontWeight=700;}
 static class HudNavigationState {StockManeuverCardState stockCard=new StockManeuverCardState();boolean direct=true;String maneuverNextRoad="";List<Object> maneuverDirectionSigns=new ArrayList<>();}
 static class StockManeuverCardRows {Object main=new Object();StockManeuverCardRows(Object...v){}}
 static class InstrumentStyleFamily {int primaryColor=Color.WHITE;}
 enum InstrumentElementType {NAVIGATION_INFO,NAVIGATION_ROUTE_SUMMARY,NAV_MANEUVER_CARD}
 static class InstrumentElementConfig {Options options=new Options();int opacityPercent=100;InstrumentStyleFamily style=new InstrumentStyleFamily();InstrumentElementType type=InstrumentElementType.NAV_MANEUVER_CARD;}
 static class ManeuverDirectionSign {String text="",backgroundColor="#ff1478ff",textColor="#ffffffff";}
 static class NavigationSnapshotV2 {}
 static class RuntimeElement {InstrumentElementConfig config=new InstrumentElementConfig();String navigationAuxiliaryText="",navigationTurnDistance="",navigationCardText="";
  String navigationRemainingDistance="12 км",navigationArrival="20:00",navigationDuration="10 мин";List<ManeuverDirectionSign> navigationDirectionSigns=new ArrayList<>();
  boolean hasNavigationManeuverDetails(){return !navigationTurnDistance.isEmpty()||!navigationCardText.isEmpty();}
  boolean directionSignsContain(String s){return false;}void updateNavigation(Object n,Object g){}}
 static class Image {boolean isRecycled(){return false;}}
 static class Resources {Metrics getDisplayMetrics(){return new Metrics();}}static class Metrics {float scaledDensity=1;}
 static class Base {Paint paint=new Paint();Renderer renderer=new Renderer();MapProtectedAreasCollector protectedAreas=new MapProtectedAreasCollector();float[] frame;Canvas canvas;
  Base(){protectedAreas.setListener((a,n,l,t,r,b)->frame=Arrays.copyOf(a,n*4));}
  void begin(){canvas=new Canvas();protectedAreas.begin(0,0,500,300);}void end(){protectedAreas.finish();}
  boolean blocked(float l,float t,float r,float b){for(int i=0;i<frame.length;i+=4)if(frame[i]<r&&l<frame[i+2]&&frame[i+1]<b&&t<frame[i+3])return true;return false;}
  Renderer commandCardRenderer(){return renderer;}static int withAlpha(int c,int a){return(c&0xffffff)|(a<<24);}
  static int color(String s,int fallback){try{return(int)Long.parseLong(s.substring(1),16);}catch(Exception e){return fallback;}}
  int optionColor(HudElementConfig i,String k,int d){return i.options.containsKey(k)?color(i.options.optString(k,""),d):d;}
  int navigationColor(String s,int d){return color(s,d);}int clamp(int v,int l,int r){return Math.max(l,Math.min(r,v));}
  RectF inset(RectF b,float x){RectF r=new RectF(b);r.inset(x,x);return r;}
  RectF insetSides(RectF b,float l,float t,float r,float bo){return new RectF(b.left+l,b.top+t,b.right-r,b.bottom-bo);}
  RectF scaleAroundCenter(RectF b,float factor,RectF clip){return b;}Resources getResources(){return new Resources();}
  Object digitalTypeface(InstrumentStyleFamily s,boolean b){return this;}
 }
 static class Hud extends Base {boolean editor;HudConfig config=new HudConfig();HudNavigationState nav=new HudNavigationState();
  HudNavigationState navigationFor(HudElementConfig i){return nav;}String stockManeuverAuxiliaryText(Object n){return "";}
  RectF stockCardRect(Object row){return new RectF(30,30,190,120);}
  void drawManeuver(Object...v){}void drawStockManeuverCardText(Object...v){}void drawManeuverCardText(Object...v){}
 HUD_METHODS
 }
 static class Cluster extends Base {boolean editorMode;StockManeuverCardState commandCard=new StockManeuverCardState();Object navigationGeometry;Image navigationManeuverImage;
  ManeuverCardLayoutState compositeCommandLayout=new ManeuverCardLayoutState();
  RectF rect=new RectF(),routeBarRect=new RectF();boolean isMaximumManeuverPreview(Object e){return false;}
  boolean option(InstrumentElementConfig e,String key,boolean d){return e.options.optBoolean(key,d);}
  void drawNavigationTextFit(Object...v){}void drawSourceBitmap(Object...v){}void drawNavigationMetric(Object...v){canvas.draws++;}
  void drawNavigationRouteProgress(Canvas c,RuntimeElement r,RectF b,int alpha,InstrumentElementConfig e){if(alpha>0){protectDrawnBounds(b,alpha);c.draws++;}}
 CLUSTER_METHODS
 }
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args){RectF bounds=new RectF(20,20,220,160);Hud h=new Hud();HudElementConfig item=new HudElementConfig();
  h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,Color.WHITE,Color.WHITE,1);h.end();float[] hudStable=h.frame;
  check(h.canvas.draws>0&&h.blocked(22,22,30,30)&&h.blocked(100,60,110,70),"HUD fill and native content both protected");
  // Destination readiness is intentionally external to these draw inputs. Repeated draws keep the same occupied areas.
  for(int ready=0;ready<20;ready++){h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,Color.WHITE,Color.WHITE,1);h.end();check(Arrays.equals(hudStable,h.frame),"HUD map readiness cannot alter fixed card mask");}
  h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,0,0,1);h.end();
  check(h.canvas.draws==1&&h.blocked(21,21,25,25),"HUD background-only paint remains protected");
  item.options.put("cardOpacityPercent",0);item.options.put("cardBorderWidthPx",2);item.options.put("cardBorderColor","#ff112233");
  h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,0,0,1);h.end();
  check(h.canvas.draws==1&&h.blocked(21,21,25,25),"HUD border-only paint remains protected");
  item.options.clear();item.options.put("showCardBackground",false);h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,Color.WHITE,Color.WHITE,1);h.end();
  check(h.canvas.draws==1&&h.blocked(100,60,110,70)&&!h.blocked(20,20,25,25),"transparent HUD surrounding padding is free, native content protected");
  for(int padding:new int[]{0,1,12}){
   item.options.put("cardPaddingPx",padding);h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,Color.WHITE,Color.WHITE,1);h.end();
   check(Arrays.equals(h.frame,new float[]{20+padding,20+padding,220-padding,160-padding}),"uniform perimeter inset must apply exactly once");
  }
  item.options.put("separateCardPadding",true);
  item.options.put("cardPaddingLeftPx",30);item.options.put("cardPaddingTopPx",0);
  item.options.put("cardPaddingRightPx",3);item.options.put("cardPaddingBottomPx",5);
  Clock.now+=5000;
  h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,Color.WHITE,Color.WHITE,1);h.end();
  check(Arrays.equals(h.frame,new float[]{50,20,217,155}),"asymmetric insets must also protect the correct inner area");
  check(DiagnosticJournal.line.contains("left_px=30.0, top_px=0.0, right_px=3.0, bottom_px=5.0"),
    "report fitted edges on h");
  int hCount=DiagnosticJournal.count;
  Clock.now+=5000;
  h.renderer.recordInsets(new ManeuverCardInsets(item.options,1f),item.options);
  check(DiagnosticJournal.count==hCount,"avoid stable frame diagnostics");
  item.options.put("separateCardPadding",false);
  h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,Color.WHITE,Color.WHITE,1);h.end();
  check(Arrays.equals(h.frame,new float[]{32,32,208,148}),"uniform mode must ignore saved separate values");
  item.options.remove("cardPaddingPx");
  h.renderer.resources=false;h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,Color.WHITE,Color.WHITE,1);h.end();
  check(h.canvas.draws==0&&h.frame.length==0,"unavailable native resources do not reserve HUD card");h.renderer.resources=true;
  h.nav.stockCard.visible=false;h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,Color.WHITE,Color.WHITE,1);h.end();check(h.canvas.draws==0&&h.frame.length==0,"unavailable source cannot draw/protect HUD card");h.nav.stockCard.visible=true;
  h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,0,0,1);h.end();check(h.canvas.draws==0&&h.frame.length==0,"transparent HUD content no obstacle");
  h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,0,Color.WHITE,1);h.end();check(h.canvas.draws==0&&h.frame.length==0,"unused opaque detail color without road creates no phantom obstacle");
  h.nav.stockCard.nextRoad="Road";h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,0,Color.WHITE,1);h.end();check(h.canvas.draws==1&&h.blocked(100,60,110,70),"visible road-only content remains protected");
  item.options.put("showDirection",false);h.begin();h.drawCombinedNavigation(h.canvas,item,bounds,0,Color.WHITE,1);h.end();check(h.canvas.draws==0&&h.frame.length==0,"disabled road row does not reserve transparent content");
  Cluster c=new Cluster();RuntimeElement run=new RuntimeElement();InstrumentElementConfig e=run.config;
  c.begin();c.drawNavigationManeuverDetails(c.canvas,run,bounds,e,255);c.end();float[] clusterStable=c.frame;
  check(c.canvas.draws==1&&c.blocked(100,60,110,70),"cluster main native content protected");
  for(int ready=0;ready<20;ready++){c.begin();c.drawNavigationManeuverDetails(c.canvas,run,bounds,e,255);c.end();check(Arrays.equals(clusterStable,c.frame),"cluster destination readiness cannot release fixed card");}
  for(int padding:new int[]{0,1,12}){
   e.options.put("cardPaddingPx",padding);c.begin();c.drawNavigationManeuverDetails(c.canvas,run,bounds,e,255);c.end();
   check(Arrays.equals(c.frame,new float[]{20+padding,20+padding,220-padding,160-padding}),"uniform perimeter inset must apply exactly once");
  }
  e.options.put("separateCardPadding",true);
  e.options.put("cardPaddingLeftPx",30);e.options.put("cardPaddingTopPx",0);
  e.options.put("cardPaddingRightPx",3);e.options.put("cardPaddingBottomPx",5);
  Clock.now+=5000;
  c.begin();c.drawNavigationManeuverDetails(c.canvas,run,bounds,e,255);c.end();
  check(Arrays.equals(c.frame,new float[]{50,20,217,155}),"asymmetric insets must also protect the correct inner area");
  check(DiagnosticJournal.line.contains("left_px=30.0, top_px=0.0, right_px=3.0, bottom_px=5.0"),
    "report fitted edges on c");
  int cCount=DiagnosticJournal.count;
  Clock.now+=5000;
  c.renderer.recordInsets(new ManeuverCardInsets(e.options,1f),e.options);
  check(DiagnosticJournal.count==cCount,"avoid stable frame diagnostics");
  c.commandCard.enabled=false;run.navigationTurnDistance="300 м";
  c.begin();c.drawNavigationManeuverDetails(c.canvas,run,bounds,e,255);c.end();
  check(Arrays.equals(c.frame,new float[]{50,20,217,155}),"legacy fallback must use the same custom insets");
  c.commandCard.enabled=true;run.navigationTurnDistance="";
  e.options.put("separateCardPadding",false);
  c.begin();c.drawNavigationManeuverDetails(c.canvas,run,bounds,e,255);c.end();
  check(Arrays.equals(c.frame,new float[]{32,32,208,148}),"uniform mode must ignore saved separate values");
  e.options.remove("cardPaddingPx");
  c.commandCard.visible=false;c.begin();c.drawNavigationManeuverDetails(c.canvas,run,bounds,e,255);c.end();check(c.canvas.draws==0&&c.frame.length==0,"unavailable transparent cluster card no obstacle");
  e.options.put("maneuverCardColor","#ff0000ff");c.begin();c.drawNavigationManeuverDetails(c.canvas,run,bounds,e,255);c.end();check(c.canvas.draws==1&&c.blocked(21,21,25,25),"actually painted background protected even without native content");
  c.begin();c.drawNavigationManeuverDetails(c.canvas,run,bounds,e,0);c.end();check(c.canvas.draws==0&&c.frame.length==0,"opacity0 cluster card no obstacle");
  c.commandCard.visible=true;e.options.clear();e.type=InstrumentElementType.NAVIGATION_INFO;
  c.begin();c.drawNavigationInfo(c.canvas,run,bounds,new NavigationSnapshotV2());c.end();check(c.blocked(21,21,25,25),"composite face protected with direct main card");
  e.options.put("showFace",false);e.options.put("showDistance",false);e.options.put("showEta",false);e.options.put("showDuration",false);e.options.put("showRouteProgress",false);
  c.begin();c.drawNavigationInfo(c.canvas,run,bounds,new NavigationSnapshotV2());c.end();check(c.canvas.draws==1&&c.blocked(60,35,80,45)&&!c.blocked(21,21,25,25),"composite blue details protected while empty padding remains free");
  c.begin();c.drawNavigationInfo(c.canvas,run,bounds,null);c.end();check(c.canvas.draws==0&&c.frame.length==0,"stale snapshot clears composite protection");
 }
}'''.replace("INSETS", insets).replace("LAYOUT_METHOD", layout).replace("HUD_METHODS", hud_methods).replace("CLUSTER_METHODS", cluster_methods)
        with tempfile.TemporaryDirectory() as temporary:
            file = Path(temporary) / "CardReplay.java"
            file.write_text(replay)
            compile = subprocess.run(["java", "com.sun.tools.javac.Main", "-d", temporary, str(file),
                str(JAVA / "navigation/MapProtectedAreasCollector.java"),
                str(JAVA / "navigation/ManeuverCardLayoutState.java")], capture_output=True, text=True)
            self.assertEqual(compile.returncode, 0, compile.stderr)
            run = subprocess.run(["java", "-cp", temporary, "CardReplay"], capture_output=True, text=True)
            self.assertEqual(run.returncode, 0, run.stderr)

if __name__ == "__main__":
    unittest.main()
