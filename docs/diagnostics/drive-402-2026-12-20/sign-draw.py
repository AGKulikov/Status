"""Run from repository root. Tests single-line measurement only, no Android rendering."""
from pathlib import Path
import runpy
import subprocess
import tempfile

app = Path("app/src/main/java/dezz/status/widget")
nav = Path("navigator-mod/src/main/java/ru/natro/navigation")
stubs = runpy.run_path("tools/tests/test_map_balloon_caption.py")["STUBS"].copy()
stubs["com.yandex.mapkit.directions.driving.Action"] = "public enum Action { LEFT, EXIT_RIGHT }"
stubs["org.json.JSONObject"] = """
import java.util.HashMap;
public class JSONObject {
    final HashMap<String,Object> values = new HashMap<>();
    public JSONObject() {}
    public JSONObject(String source) { throw new UnsupportedOperationException(); }
    public JSONObject put(String k, Object v) { values.put(k,v); return this; }
    public String optString(String k, String def) { return (String) values.getOrDefault(k, def); }
    public String optString(String k) { return optString(k, ""); }
    public String getString(String k) { return (String)values.get(k); }
    public int getInt(String k) { return (int)values.get(k); }
    public int optInt(String k, int def) { return (int)values.getOrDefault(k, def); }
    public boolean getBoolean(String k) { return (boolean)values.get(k); }
    public boolean optBoolean(String k) { return optBoolean(k,false); }
    public boolean optBoolean(String k, boolean def) { return (boolean)values.getOrDefault(k,def); }
    public long getLong(String k) { return (long)values.get(k); }
    public JSONArray getJSONArray(String k) { return (JSONArray)values.get(k); }
    public JSONArray optJSONArray(String k) { return (JSONArray)values.get(k); }
    public JSONObject getJSONObject(String k) { return (JSONObject)values.get(k); }
}"""
stubs["org.json.JSONArray"] = """
import java.util.ArrayList;
public class JSONArray {
    final ArrayList<Object> values = new ArrayList<>();
    public JSONArray put(Object v) { values.add(v); return this; }
    public int length() { return values.size(); }
    public JSONObject getJSONObject(int i) { return (JSONObject)values.get(i); }
    public String getString(int i) { return (String)values.get(i); }
}"""
stubs.update({
    "androidx.annotation.NonNull": "public @interface NonNull {}",
    "android.graphics.Typeface": "public class Typeface {}",
    "android.graphics.Paint": """
public class Paint {
    public static final int ANTI_ALIAS_FLAG=1;
    public static class FontMetricsInt { public int ascent, descent; }
    public static class FontMetrics { public float ascent, descent; }
}""",
    "android.graphics.RectF": """
public class RectF {
    public float left,top,right,bottom;
    public void set(RectF r){left=r.left; top=r.top; right=r.right; bottom=r.bottom;}
    public float width(){return right-left;}
    public float height(){return bottom-top;}
    public boolean isEmpty(){return width()<=0 || height()<=0;}
}""",
    "android.text.TextPaint": """
import android.graphics.*;
public class TextPaint extends Paint {
    float size;
    public TextPaint(int flags){}
    public void setTypeface(Typeface token){}
    public void setTextSize(float s){size=s;}
    public float measureText(String text){return text.length()*size*.5f;}
    public float measureText(CharSequence text,int a,int b){return (b-a)*size*.5f;}
    public FontMetricsInt getFontMetricsInt(){var fm=new FontMetricsInt(); fm.ascent=-Math.round(size);return fm;}
    public FontMetrics getFontMetrics(){var fm=new FontMetrics(); fm.ascent=-size;return fm;}
}""",
    "android.text.Spanned": "public interface Spanned extends CharSequence { int SPAN_EXCLUSIVE_EXCLUSIVE=33; }",
    "android.text.SpannableString": """
public class SpannableString implements Spanned {
    final String text;
    public SpannableString(String s){text=s;}
    public void setSpan(Object span,int l,int r,int flags){}
    public char charAt(int i){return text.charAt(i);}
    public int length(){return text.length();}
    public String toString(){return text;}
    public CharSequence subSequence(int i,int j){return text.subSequence(i,j);}
}""",
    "android.text.style.RelativeSizeSpan": "public record RelativeSizeSpan(float size) {}",
    "android.text.Layout": """
public class Layout {
    public enum Alignment {ALIGN_NORMAL}
    public static float getDesiredWidth(CharSequence s,TextPaint p){return p.measureText(s.toString());}
}""",
    "android.text.TextUtils": "public class TextUtils { public enum TruncateAt { END } }",
    "android.text.StaticLayout": """
public class StaticLayout {
    public int getHeight(){throw new UnsupportedOperationException();}
    public int getLineCount(){throw new UnsupportedOperationException();}
    public static class Builder {
        public static Builder obtain(Object... params){throw new UnsupportedOperationException();}
        public Builder setAlignment(Layout.Alignment a){return this;}
        public Builder setIncludePad(boolean b){return this;}
        public Builder setLineSpacing(float gap,float k){return this;}
        public Builder setMaxLines(int n){return this;}
        public Builder setEllipsize(TextUtils.TruncateAt p){return this;}
        public Builder setEllipsizedWidth(int w){return this;}
        public StaticLayout build(){throw new UnsupportedOperationException();}
    }
}""",
})
# This test uses the complete application renderer. Android calls are recorded, not rasterized.
def add_members(name, members):
    prefix, _, suffix = stubs[name].partition("{")
    stubs[name] = prefix + "{" + members + suffix

add_members("org.json.JSONObject", """
    public boolean has(String key){return values.containsKey(key);}
    public Object opt(String key){return values.get(key);}
    public boolean isNull(String key){return opt(key)==null;}
""")
add_members("android.graphics.RectF", """
    public RectF(){}
    public RectF(float x,float y,float r,float b){left=x;top=y;right=r;bottom=b;}
    public RectF(RectF other){set(other);}
    public float centerY(){return .5f*(top+bottom);}
""")
add_members("android.graphics.Typeface", """
    public static Typeface create(Object... params){return new Typeface();}
    public static int NORMAL=0;
    public static Typeface DEFAULT=new Typeface();
""")
add_members("android.graphics.Paint", """
    public Paint(){}
    public enum Style {FILL}
    public void setStyle(Style s){}
    public Paint(int flags){}
    public int color;
    public void setColor(int c){color=c;}
""")
stubs["android.text.TextPaint"]=stubs["android.text.TextPaint"].replace("public TextPaint(int flags){}",
    "public TextPaint(int flags){} public float getTextSize(){return size;}")
stubs["android.text.Layout"]=stubs["android.text.Layout"].replace("{ALIGN_NORMAL}","{ALIGN_NORMAL,ALIGN_CENTER}")
add_members("android.text.TextUtils", """
    public static CharSequence ellipsize(CharSequence s, TextPaint p, int w, TruncateAt mode){
        // Keep source intact, record width constraints separately.
        return s;
    }
""")
stubs["android.text.StaticLayout"]=stubs["android.text.StaticLayout"].replace(
    "public int getHeight(){throw new UnsupportedOperationException();}",
    """final String text; final int color,width,height;
    StaticLayout(Object[] params){
        text=params[0].toString();
        TextPaint paint=(TextPaint)params[3];
        color=paint.color; width=(Integer)params[4]; height=(int)paint.getTextSize();
    }
    public int getHeight(){return height;}
    public void draw(android.graphics.Canvas c){c.text(text,color,width,height);}
""").replace("public static Builder obtain(Object... params){throw new UnsupportedOperationException();}",
"""StaticLayout data;
        public static Builder obtain(Object... params){var b=new Builder(); b.data=new StaticLayout(params);return b;}""").replace(
        "public StaticLayout build(){throw new UnsupportedOperationException();}","public StaticLayout build(){return data;}")
stubs["android.graphics.Color"]="""
public class Color {
 public static int WHITE=-1;
 public static int parseColor(String s){throw new UnsupportedOperationException();}
 public static int alpha(int c){return c>>>24;}
}"""
stubs["android.graphics.Canvas"]="""
import java.util.*;
public class Canvas {
    public record Text(String s,int color,int width,int size,float y){}
    public final List<Text> texts=new ArrayList<>();
    public final List<Integer> backgrounds=new ArrayList<>();
    float top;
    public void text(String s,int color,int width,int size){texts.add(new Text(s,color,width,size,top));}
    public int save(){return 1;}
    public void restoreToCount(int i){}
    public boolean clipRect(RectF r){return !r.isEmpty();}
    public void translate(float x,float y){top=y;}
    public void drawRoundRect(RectF r,float x,float y,Paint p){backgrounds.add(p.color);}
}"""
stubs["dezz.status.widget.navigation.ManeuverCardDiagnostics"]="""
public class ManeuverCardDiagnostics {
    public enum Target{HUD,CLUSTER}
    public static void drawn(Object... a){}
    public static void resources(Object... a){}
    public static void emptyBounds(Object... a){}
}"""
stubs["dezz.status.widget.navigation.StockManeuverResources"]="""
public class StockManeuverResources {
    public enum Availability{HIDDEN,NO_MAIN,READY}
    public StockManeuverResources(Object c){}
    public Availability availability(Object s){return Availability.READY;}
    public void draw(Object... a){}
    public void drawTinted(Object... a){}
    public void drawLanes(Object... a){}
}"""
stubs["dezz.status.widget.hud.SignBlocksCheck"] = """
import android.graphics.*;
import android.text.*;
import dezz.status.widget.navigation.StockManeuverCardState;
import java.util.List;
import org.json.*;
public class SignBlocksCheck {
    static final String ROAD="Демонстрационное ш.", NUMBER="У7";
    static final StockManeuverCardRenderer renderer = new StockManeuverCardRenderer(null);
    static final int BG=0xff16592a;
    static JSONObject sign(String kind,String value,int color) {
        return new JSONObject().put("kind",kind).put("text",value).put("color",color).put("bg",BG);
    }
    static void check(String mode,boolean lane,boolean autoWidth,boolean showRoad,boolean showSigns) throws Exception {
        boolean together = mode.equals("twoSigns")||mode.equals("transparentSign")||mode.equals("narrow");
        boolean separate = mode.equals("roadName")||mode.equals("transparentRoad");
        boolean later=mode.equals("following");
        boolean blank=mode.equals("empty");
        String road=separate?ROAD:blank?"\\u00a0":"";
        JSONArray lanes=new JSONArray();
        if(lane) lanes.put(new JSONObject().put("secondary",new JSONArray()).put("highlighted","test")
            .put("left",0).put("right",0).put("width",16).put("height",16));
        JSONObject main=new JSONObject().put("imageVisible",!lane).put("image","right")
            .put("distance","150 м").put("nextRoad",road).put("lanes",lanes);
        JSONArray signs=new JSONArray().put(sign("Road",NUMBER,-1));
        if(together) signs.put(sign("Toponym",ROAD,mode.equals("transparentSign")?0:-1));
        JSONArray following=new JSONArray();
        if(later) following.put(sign("Toponym",ROAD,-1));
        JSONObject command=new JSONObject().put("generation",1L).put("revision",1L)
            .put("source","route_factory").put("main",main).put("auxiliary",new JSONObject())
            .put("signs",signs).put("followingSigns",following);
        var ctor=StockManeuverCardState.class.getDeclaredConstructor(JSONObject.class);
        ctor.setAccessible(true);
        var source=ctor.newInstance(command);
        var hud=source.forHudCard();
        if(hud.signs.size()!=signs.length() || !hud.lanes.isEmpty()) throw new AssertionError();
        JSONObject options=new JSONObject().put("showDirection",showRoad).put("showRoadBadge",showSigns)
            .put("cardPaddingPx",6).put("textRowGapPx",2).put("autoHeight",true).put("autoWidth",autoWidth);
        RectF max=new RectF(0,0,mode.equals("narrow")?120:280,92),out=new RectF();
        var content=new ManeuverCardAutoSizer.Content(hud.distance,showRoad?hud.nextRoad:"",
            List.of(),"",!hud.distanceOnly,false,hud,600);
        ManeuverCardAutoSizer.resolve(max,190,options,1,1,new TextPaint(1),new Typeface(),32,content,out,true);
        Canvas canvas=new Canvas();
        renderer.draw(canvas,source,new RectF(6,6,out.right-6,out.bottom-6),options,1,32,600,-1,mode.equals("transparentRoad")?0:-1);
        var number=canvas.texts.stream().filter(t->t.s().equals(NUMBER)).findFirst();
        var title=canvas.texts.stream().filter(t->t.s().equals(ROAD)).findFirst();
        if(number.isPresent()!=showSigns || title.isPresent()!=((together||later)&&showSigns||separate&&showRoad))
            throw new AssertionError(mode+canvas.texts);
        if(title.isPresent() && (title.get().color()==0)!=mode.startsWith("transparent")) throw new AssertionError();
        int rows=((separate||blank)&&showRoad?1:0)+(showSigns?(later?2:1):0);
        if(out.height()!=(mode.equals("narrow")?44:52)+rows*18) throw new AssertionError(mode+out.height());
        if(together&&showSigns&&number.get().y()!=title.get().y())throw new AssertionError();
        if((later||separate)&&showSigns&&showRoad&&number.get().y()==title.get().y())throw new AssertionError();
        if(lane&&!autoWidth&&showRoad&&showSigns) System.out.println(mode+" height="+out.height()+" "+canvas.texts);
    }
    public static void main(String[] args) throws Exception {
        int n=0;
        for(String mode:List.of("numberOnly","twoSigns","roadName","following","transparentRoad","transparentSign","empty","narrow"))
          for(boolean lane:new boolean[]{true,false})for(boolean width:new boolean[]{true,false})
          for(boolean road:new boolean[]{true,false})for(boolean signs:new boolean[]{true,false}){
            check(mode,lane,width,road,signs);
            n++;
          }
        System.out.println("Verified "+n+" passes through draw and resolve.");
    }
}"""
with tempfile.TemporaryDirectory() as directory:
    files = [app/"hud/ManeuverCardSpacing.java",app/"navigation/StockManeuverCardState.java",
             app/"hud/ManeuverCardAutoSizer.java",app/"hud/HudManeuverDistance.java",
             app/"hud/StockManeuverCardRenderer.java"]
    for name,src in stubs.items():
        if name.startswith("com.yandex.") or name.startswith("ru.natro."):
            continue
        pkg,_,stem = name.rpartition(".")
        path = Path(directory)/(stem+".java")
        path.write_text(f"package {pkg};\n{src}", encoding="utf8")
        files.append(path)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",directory,*files],check=True)
    subprocess.run(["java","-cp",directory,"dezz.status.widget.hud.SignBlocksCheck"],check=True)
