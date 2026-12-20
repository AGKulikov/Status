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
        public Builder setMaxLines(int n){return this;}
        public Builder setEllipsize(TextUtils.TruncateAt p){return this;}
        public Builder setEllipsizedWidth(int w){return this;}
        public StaticLayout build(){throw new UnsupportedOperationException();}
    }
}""",
})
renderer = (app/"hud/StockManeuverCardRenderer.java").read_text()
# Keep the production single-line layout plan without its Android drawing operations.
plan = renderer[renderer.index("    static final class BadgePlan"):renderer.index("    private static Integer optionalColor(")]
plan += renderer[renderer.index("    private static int maxLines("):]
stubs["dezz.status.widget.hud.StockManeuverCardRenderer"] = """
import dezz.status.widget.hud.ManeuverCardSpacing.Block;
import dezz.status.widget.navigation.StockManeuverCardState;
import android.graphics.*;
import android.text.*;
import java.util.List;
import org.json.*;
public class StockManeuverCardRenderer {
    static Typeface face(int weight){return new Typeface();}
""" + plan
stubs["dezz.status.widget.hud.CardCheck"] = """
import android.graphics.*;
import android.text.*;
import dezz.status.widget.navigation.StockManeuverCardState;
import java.util.List;
import org.json.*;
public class CardCheck {
    public static float measure(String road, boolean hasLanes, boolean showRoad, boolean autoWidth) throws Exception {
        JSONArray lanes = new JSONArray();
        if (hasLanes) lanes.put(new JSONObject().put("secondary", new JSONArray()).put("highlighted", "test")
            .put("left",0).put("right",0).put("width",16).put("height",16));
        JSONObject main = new JSONObject().put("imageVisible", !hasLanes).put("image","right")
            .put("distance","150 м").put("nextRoad", road).put("lanes",lanes);
        JSONObject command = new JSONObject().put("generation",1L).put("revision",1L)
            .put("source","route_factory").put("main",main).put("auxiliary",new JSONObject());
        var ctor = StockManeuverCardState.class.getDeclaredConstructor(JSONObject.class);
        ctor.setAccessible(true);
        var hud = ctor.newInstance(command).forHudCard();
        if (!hud.imageVisible || !hud.lanes.isEmpty() || hud.hasAuxiliary()
                || !hud.nextRoad.equals(road)) throw new AssertionError();
        JSONObject options = new JSONObject().put("showDirection",showRoad).put("cardPaddingPx",6)
            .put("textRowGapPx",2).put("autoHeight",true).put("autoWidth",autoWidth);
        RectF max=new RectF(), out=new RectF();
        max.left=11; max.right=223; max.top=7; max.bottom=99;
        var content = new ManeuverCardAutoSizer.Content(hud.distance,showRoad?hud.nextRoad:"",
            List.of(),"",!hud.distanceOnly,false,hud,600);
        ManeuverCardAutoSizer.resolve(max,190,options,1,1,new TextPaint(1),new Typeface(),32,content,out,true);
        if(out.top!=7 || out.left!=11 || out.right>max.right) throw new AssertionError();
        return out.height();
    }
}"""
stubs["ru.natro.navigation.HudCheck"] = r"""
import com.yandex.mapkit.navigation.automotive.layer.Balloon;
import com.yandex.mapkit.directions.driving.LaneSign;
import dezz.status.widget.hud.CardCheck;
public class HudCheck {
    public static void main(String[] args) throws Exception {
        RouteBalloonFactory factory = new RouteBalloonFactory();
        String[] inputs = {"","  ","\u00a0","\u200b\u200e","\u202f","Дорога","3-й съезд","\u200eМ-4\u00a0Дон"};
        int total=0,changed=0;
        for(boolean hasLanes:new boolean[]{false,true}) for(boolean showRoad:new boolean[]{false,true})
        for(boolean autoWidth:new boolean[]{false,true}) {
            for(int i=0;i<inputs.length;i++) {
                String road = inputs[i].trim();
                var result = (Balloon)factory.balloon("EXIT_RIGHT", 150, "150 м",road,hasLanes?new LaneSign(): null, null);
                String caption = result.turn().street();
                if((caption!=null)!=(i>=5) || (caption!=null && !caption.equals(road))) throw new AssertionError();
                // Simulate filling the fixed-card street from the map's caption check.
                // Never overwrite a visible caption or a different field.
                String normalized=caption==null?"":road;
                float original = CardCheck.measure(road,hasLanes,showRoad,autoWidth);
                float filtered = CardCheck.measure(normalized,hasLanes,showRoad,autoWidth);
                if(original!=(showRoad && i>=2?70:52) || filtered!=(showRoad && i>=5?70:52)) throw new AssertionError();
                if(original!=filtered) changed++;
                if(hasLanes && showRoad && autoWidth) System.out.printf("case=%d autoHeight=true original=%.0f filtered=%.0f%n",i,original,filtered);
                total++;
            }
        }
        if(changed!=12) throw new AssertionError();
        System.out.println("Checked "+total+" pairs, changed "+changed+" invisible-only rows.");
    }
}"""
with tempfile.TemporaryDirectory() as directory:
    files = [app/"hud/ManeuverCardSpacing.java", app/"navigation/StockManeuverCardState.java",
             app/"hud/ManeuverCardAutoSizer.java", app/"hud/HudManeuverDistance.java",
             nav/"RouteBalloonFactory.java",nav/"ReflectMethods.java"]
    for name,src in stubs.items():
        pkg,_,stem = name.rpartition(".")
        path = Path(directory)/(stem+".java")
        path.write_text(f"package {pkg};\n{src}", encoding="utf8")
        files.append(path)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",directory,*files],check=True)
    for name in ["CaptionReplay","HudCheck"]:
        subprocess.run(["java","-cp",directory,"ru.natro.navigation."+name],check=True)
