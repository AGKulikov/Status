"""Execute actual HUD blink paths: animation phases cannot move map obstacles."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_map_visibility_recovery import method

ROOT = Path(__file__).resolve().parents[2]
JAVA = ROOT / "app/src/main/java/dezz/status/widget"


class HudBlinkProtectedAreasTest(unittest.TestCase):
    def test_actual_speed_limit_turn_signals_and_tire_warning_keep_phase_stable_masks(self):
        source = (JAVA / "hud/HudCanvasView.java").read_text()
        methods = "\n".join(method(source, signature).replace("@NonNull ", "") for signature in (
            "private void protectDrawnBounds(", "private boolean shouldDraw(",
            "private void protectBlinkOffBounds(", "private Visibility drawVisibility(",
            "private void drawSpeedLimit(", "private void drawTurnSignals(",
            "private void drawTurnSignal(", "private void drawText(",
            "private static boolean isTirePressure("))
        replay = r'''import java.util.*;
import dezz.status.widget.navigation.MapProtectedAreasCollector;
import dezz.status.widget.hud.HudTurnSignals;
class BlinkReplay {
 enum Visibility {ELIGIBLE,DISABLED,TRANSIENT_HIDDEN,MEDIA_UNAVAILABLE,AUTOMATION_HIDDEN,
 NAVIGATION_UNAVAILABLE,INACTIVE,EMPTY,ROUTE_REQUIRED,SPEED_NOT_EXCEEDED,REFILL_HIDDEN,
 FUEL_LEVEL_HIDDEN,ABOVE_THRESHOLD,BLINK_OFF,LANE_DISTANCE}
 enum HudElementType {NAV_COMBINED,NAV_MAP,NAV_SPEED_LIMIT,NAV_LANES,FUEL_REFILL,FUEL_LEVEL,
 TURN_SIGNALS,TURN_SIGNAL_LEFT,TURN_SIGNAL_RIGHT,TIRE_PRESSURE_FRONT_LEFT,TIRE_PRESSURE_FRONT_RIGHT,
 TIRE_PRESSURE_REAR_LEFT,TIRE_PRESSURE_REAR_RIGHT}
 static class Options extends HashMap<String,Object> {
  boolean optBoolean(String k,boolean d){return containsKey(k)?(Boolean)get(k):d;}
  int optInt(String k,int d){return containsKey(k)?((Number)get(k)).intValue():d;}
  double optDouble(String k,double d){return containsKey(k)?((Number)get(k)).doubleValue():d;}}
 static class HudElementConfig {HudElementType type;boolean enabled=true;int brightness=100,fontSizeSp=25,fontWeight=700;
  boolean wrapText;String alignment="LEFT",textColor="#FFFFFFFF";Options options=new Options();
  HudElementConfig(HudElementType t){type=t;}}
 static class RectF {float left,top,right,bottom;RectF(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}
  float width(){return right-left;}float height(){return bottom-top;}float centerX(){return (left+right)/2;}float centerY(){return (top+bottom)/2;}}
 static class Color {static final int WHITE=0xffffffff,BLACK=0xff000000,TRANSPARENT=0;static int alpha(int c){return c>>>24;}}
 static class Paint {int color;enum Style {FILL,STROKE}void setStyle(Style s){}void setColor(int c){color=c;}void setStrokeWidth(float w){}}
 static class Canvas {int circles,arrows,texts;void drawCircle(float x,float y,float r,Paint p){if(Color.alpha(p.color)>0)circles++;}}
 static class Layout {enum Alignment {ALIGN_NORMAL,ALIGN_OPPOSITE,ALIGN_CENTER}}
 static class SystemClock {static long now;static long uptimeMillis(){return now;}}
 static class AutomationState {boolean present,visible=true;String color;}
 static class LauncherMediaController {static class Snapshot {boolean available=true,playing=true;Object artwork=new Object();long durationMs=100;}}
 static class HudNavigationState {boolean routeActive=true,laneAvailable=true,trafficAvailable=true;
  double laneDistanceMeters;String speedLimit="60";StockManeuverCardState stockCard=new StockManeuverCardState();}
 static class StockManeuverCardState {static final StockManeuverCardState HIDDEN=new StockManeuverCardState();}
 static class ManeuverCardDiagnostics {enum Target {HUD}static void visibility(Target t,StockManeuverCardState s,Visibility v,boolean e){}}
 static class HudTransientVisibility {static boolean shown=true;static boolean visible(Object i,Object c,boolean e,boolean v){return shown;}}
 static class HudMediaVisibility {static boolean visible(Object t,boolean e,boolean a,boolean p,boolean w,long d,boolean v){return true;}}
 static class Fuel {boolean showRefill(boolean b){return true;}boolean showLevel(double d){return true;}}
 static class Config {int globalBrightness=100,navigationDisplayThresholdMeters=1000;boolean syncElementColors;String globalTextColor="#FFFFFFFF";Fuel fuelSettingsFor(Object i){return new Fuel();}}
 static class Data {double value=90;String text="60";boolean active=true,left=true,right=true,navAvailable=true;
  AutomationState automation=new AutomationState();HudNavigationState nav=new HudNavigationState();
  AutomationState automation(Object i){return automation;}boolean volumeVisible(){return false;}
  LauncherMediaController.Snapshot media(){return new LauncherMediaController.Snapshot();}
  boolean navigationElementAvailable(Object i){return navAvailable;}HudNavigationState navigation(){return nav;}
  boolean active(Object i){return active;}boolean inPark(){return false;}double numericValue(Object i){return value;}
  String textFor(Object i){return text;}boolean turnSignalActive(boolean l){return l?left:right;}}
 boolean editor,drawingOwnManeuverCard;Config config=new Config();Data data=new Data();Paint paint=new Paint();
 MapProtectedAreasCollector protectedAreas=new MapProtectedAreasCollector();float[] frame;
 RectF area=new RectF(20,20,140,80);Canvas canvas=new Canvas();
 BlinkReplay(){protectedAreas.setListener((a,n,l,t,r,b)->frame=Arrays.copyOf(a,n*4));}
 Object geometry(){return this;}RectF bounds(Object i,Object g){return area;}
 boolean isNavigation(HudElementType t){return t.name().startsWith("NAV_");}
 int parseColor(String primary,String fallback,int d){String s=primary==null?fallback:primary;return s==null?d:(int)Long.parseLong(s.substring(1),16);}
 int warningColor(HudElementConfig i,int c){return c;}double parseNumber(String s){try{return Double.parseDouble(s);}catch(Exception e){return Double.NaN;}}
 static int withAlpha(int c,int a){return (c&0xffffff)|(a<<24);}String digitsOnly(String s){return s.replaceAll("[^0-9]","");}
 void drawSimpleText(Canvas c,String s,RectF r,int color,float size,Layout.Alignment a){c.texts++;}
 void drawStyledText(Canvas c,String s,RectF r,int color,float size,Layout.Alignment a,boolean wrap,int weight){if(s!=null&&!s.isEmpty()&&Color.alpha(color)>0)c.texts++;}
 void drawTurnSignalShape(Canvas c,RectF r,int color,boolean left){if(Color.alpha(color)>0)c.arrows++;}
 METHODS
 void render(HudElementConfig item,long time,int kind,int color){
  SystemClock.now=time;canvas=new Canvas();protectedAreas.begin(0,0,300,200);
  if(shouldDraw(item)){
   if(kind==0)drawSpeedLimit(canvas,item,area,color,1);
   if(kind==1)drawTurnSignals(canvas,item,area,color);
   if(kind==2)drawTurnSignal(canvas,item,area,color,item.type!=HudElementType.TURN_SIGNAL_RIGHT);
   if(kind==3)drawText(canvas,item,data.textFor(item),area,color,1);
  }protectedAreas.finish();}
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
 void stable(HudElementConfig item,int kind){
  render(item,500,kind,Color.WHITE);float[] on=frame;int visible=canvas.circles+canvas.arrows+canvas.texts;
  check(on.length>0&&visible>0,"valid active on-phase draws and protects");
  render(item,1000,kind,Color.WHITE);check(Arrays.equals(on,frame),"off-phase keeps identical planned mask for "+item.type);
  check(canvas.circles+canvas.arrows+canvas.texts==0,"visual blink remains off for "+item.type);
  render(item,1500,kind,Color.WHITE);check(Arrays.equals(on,frame),"return to on-phase cannot toggle mask");
 }
 public static void main(String[] args){BlinkReplay h=new BlinkReplay();
  HudElementConfig speed=new HudElementConfig(HudElementType.NAV_SPEED_LIMIT);h.stable(speed,0);
  h.data.navAvailable=false;h.render(speed,1000,0,Color.WHITE);check(h.frame.length==0,"unavailable source no planned sign");h.data.navAvailable=true;
  h.render(speed,500,0,0);float[] textTransparent=h.frame;
  check(textTransparent.length==4&&h.canvas.circles>0,"opaque sign ring protected even with transparent text");
  h.render(speed,1000,0,0);check(Arrays.equals(textTransparent,h.frame)&&h.canvas.circles==0,"opaque planned ring protected through blink-off");
  HudElementConfig pair=new HudElementConfig(HudElementType.TURN_SIGNALS);h.stable(pair,1);
  h.data.right=false;h.render(pair,500,1,Color.WHITE);float[] left=h.frame;check(left.length==4,"inactive side not reserved");
  h.render(pair,1000,1,Color.WHITE);check(Arrays.equals(left,h.frame),"one active side stable");
  h.data.left=false;h.render(pair,500,1,Color.WHITE);check(h.frame.length==0&&h.canvas.arrows==0,"inactive pair neither draws nor protects");h.data.left=h.data.right=true;
  h.render(pair,500,1,0);check(h.frame.length==0,"transparent active pair empty");
  for(HudElementType type:new HudElementType[]{HudElementType.TURN_SIGNAL_LEFT,HudElementType.TURN_SIGNAL_RIGHT}){
   HudElementConfig signal=new HudElementConfig(type);h.stable(signal,2);
   h.data.active=false;h.render(signal,500,2,Color.WHITE);float[] dim=h.frame;
   check(dim.length==4&&h.canvas.arrows==1,"actually drawn inactive dim arrow protected");
   h.render(signal,1000,2,Color.WHITE);check(Arrays.equals(dim,h.frame)&&h.canvas.arrows==1,"dim inactive state remains phase-independent");
   signal.options.put("hideWhenInactive",true);h.render(signal,500,2,Color.WHITE);
   check(h.frame.length==0&&h.canvas.arrows==0,"genuinely hidden inactive signal neither draws nor protects");
   signal.options.put("hideWhenInactive",false);h.data.active=true;
   h.render(signal,1000,2,0);check(h.frame.length==0,"transparent active signal empty");}
  HudElementConfig tire=new HudElementConfig(HudElementType.TIRE_PRESSURE_FRONT_LEFT);h.data.value=1.3;h.data.text="1.3";h.stable(tire,3);
  tire.enabled=false;h.render(tire,1000,3,Color.WHITE);check(h.frame.length==0,"disabled tire not preserved");tire.enabled=true;
  HudTransientVisibility.shown=false;h.render(tire,1000,3,Color.WHITE);check(h.frame.length==0,"hidden tire not preserved");HudTransientVisibility.shown=true;
  h.data.automation.present=true;h.data.automation.visible=false;h.render(tire,1000,3,Color.WHITE);check(h.frame.length==0,"automation hidden not preserved");h.data.automation.visible=true;
  tire.brightness=0;h.render(tire,1000,3,0);check(h.frame.length==0,"zero brightness tire not preserved");tire.brightness=100;
  tire.textColor="#00FFFFFF";h.render(tire,1000,3,0);check(h.frame.length==0,"transparent tire not preserved");tire.textColor="#FFFFFFFF";
  tire.textColor="#31FFFFFF";tire.brightness=1;h.render(tire,500,3,0x01ffffff);float[] faint=h.frame;
  h.render(tire,1000,3,0x01ffffff);check(faint.length==4&&Arrays.equals(faint,h.frame),"same draw alpha rounding on both phases");tire.brightness=100;tire.textColor="#FFFFFFFF";
  h.data.text="";h.render(tire,1000,3,Color.WHITE);check(h.frame.length==0,"empty tire not preserved");h.data.text="1.3";
  h.config.globalBrightness=0;h.render(tire,1000,3,Color.WHITE);check(h.frame.length==0,"global alpha0 not preserved");
 }
}'''.replace("METHODS", methods)
        with tempfile.TemporaryDirectory() as temporary:
            target = Path(temporary) / "BlinkReplay.java"
            target.write_text(replay)
            compiled = subprocess.run(["java", "com.sun.tools.javac.Main", "-d", temporary, str(target),
                str(JAVA / "navigation/MapProtectedAreasCollector.java"), str(JAVA / "hud/HudTurnSignals.java")],
                capture_output=True, text=True)
            self.assertEqual(compiled.returncode, 0, compiled.stderr)
            run = subprocess.run(["java", "-cp", temporary, "BlinkReplay"], capture_output=True, text=True)
            self.assertEqual(run.returncode, 0, run.stderr)


if __name__ == "__main__":
    unittest.main()
