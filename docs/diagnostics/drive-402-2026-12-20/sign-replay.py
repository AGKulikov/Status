"""Run from repository root. Tests Java selection and field transport. JSON keys stand in for serialization, with no Binder or pixels."""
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
    static final HashMap<String,JSONObject> objects = new HashMap<>();
    public String toString() { String key="obj"+objects.size(); objects.put(key,this); return key; }
    public JSONObject(String source) { values.putAll(objects.get(source).values); }
    public long optLong(String k,long def) { return ((Number)values.getOrDefault(k,def)).longValue(); }
    public long optLong(String k) { return optLong(k,0); }
    public int optInt(String k) { return optInt(k,0); }
    public JSONObject optJSONObject(String k) { return (JSONObject)values.get(k); }
    public JSONObject put(String k, Object v) { values.put(k,v); return this; }
    public String optString(String k, String def) { return (String) values.getOrDefault(k, def); }
    public String optString(String k) { return optString(k, ""); }
    public String getString(String k) { return (String)values.get(k); }
    public int getInt(String k) { return (int)values.get(k); }
    public int optInt(String k, int def) { return (int)values.getOrDefault(k, def); }
    public boolean getBoolean(String k) { return (boolean)values.get(k); }
    public boolean optBoolean(String k) { return optBoolean(k,false); }
    public boolean optBoolean(String k, boolean def) { return (boolean)values.getOrDefault(k,def); }
    public long getLong(String k) { return ((Number)values.get(k)).longValue(); }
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
stubs["com.yandex.mapkit.styling.automotive.balloons.BalloonColors"] = "public class BalloonColors {}"
stubs["com.yandex.mapkit.styling.automotivenavigation.balloons.ManoeuvreBalloonTextureFactory"] = """
public class ManoeuvreBalloonTextureFactory {
    public ManoeuvreBalloonTextureFactory(android.content.Context c,
        com.yandex.mapkit.styling.automotive.balloons.BalloonColors colors) {}
    public int getManoeuvreImageResourceId(com.yandex.mapkit.directions.driving.Action action) {return 101;}
}"""
boundary = runpy.run_path("tools/tests/test_route_factory.py")["REPLAY"]
stubs["ru.natro.navigation.SignReplay"] = boundary[boundary.index("import android."):boundary.index("class RouteBalloonFactory")] + """
class StockManeuverCommands { static final long COMMAND_FRESH_MS = 1500; }
class GuidanceTurn { static String displayDistance(double m) { throw new AssertionError(); } }
class CommandResources {
  static String then(Object res) {throw new AssertionError();}
  static String number(Object res, boolean exit, String ord) {throw new AssertionError();}
}
class RouteCardDetails {
  String identity="", reason="",nextAction="";
  int exit, turn;
  long nextKey=-1,interval;
  Object laneSign, directionSign;
}
public class SignReplay extends Context {
    public Context getApplicationContext() {return this;}
    public String getPackageName() {return "test";}
    public android.content.res.Resources getResources() {
        return new android.content.res.Resources() {
            public String getResourceEntryName(int id) {return "turn_native";}
            public int getIdentifier(String key,String type,String pkg) {throw new AssertionError();}
            public int getDimensionPixelSize(int id) {throw new AssertionError();}
        };
    }
    public record Item(String getName,boolean road,int getBgColor) {
        public Item getRoad() {return road?this:null;}
        public Item getToponym() {return road?null:this;}
        public Item getStyle() {return this;}
        public int getTextColor() {return -1;}
        public String getText() {return getName;}
    }
    public record Sign(java.util.List<Item> getItems) {}
    static final String identity="maneuver:7:5:500000:EXIT_RIGHT";
    static final String number="У7", name="Демонстрационное ш.";
    static void check(boolean ok) {if (!ok) throw new AssertionError();}
    static String direct(JSONArray signs,String road) {
        var primary=new JSONObject().put("distance","150 м").put("imageVisible",true)
            .put("image","turn_native").put("nextRoad",road);
        String fixed=new JSONObject().put("schema",1).put("routeEpoch",7L).put("visible",true)
            .put("package","ru.yandex.yandexnavi").put("source","fixed_command").put("generation",1L)
            .put("maneuverIdentity",identity).put("sourceCommandRevision",1L)
            .put("sourceUpdatedAtElapsedMs",990L).put("screenSaver",true)
            .put("main",primary).put("signs",signs).put("auxiliary",new JSONObject()).toString();
        return new DirectManeuverCard().update(7,identity,150,-1,"150 м",fixed,"",1000);
    }
    public static void main(String[] args) throws Exception {
        var context=new SignReplay();
        var label=new Item(number,true,-23);
        var text=new Item(name,false,-42);
        Sign shortSign=new Sign(java.util.List.of(label));
        Sign fullSign=new Sign(java.util.List.of(label,text));
        JSONArray one=RouteBalloonFactory.signs(context,shortSign);
        JSONArray two=RouteBalloonFactory.signs(context,fullSign);
        check(one.length()==1 && two.length()==2);
        int run=0, lost=0;
        for(boolean asBadge:new boolean[]{true,false}) {
            String cmd=direct(asBadge?two:one,asBadge?"":name);
            var pre=StockManeuverCardState.parse(cmd,7,true,"hud").forHudCard();
            check(pre.hasMain() && (asBadge ? pre.signs.get(1).text.equals(name) : pre.nextRoad.equals(name)));
            for(boolean full:new boolean[]{true,false}) {
                String nextRoad=full && !asBadge ? name : "";
                var signs=full && asBadge ? two : one;
                String card=new RouteFactoryCard().update(context,7L,identity,"EXIT_RIGHT",150,"150 м",
                    nextRoad,null,full && asBadge ? fullSign : shortSign,signs,null,null,cmd,1000);
                check(new JSONObject(card).getString("source").equals("route_factory"));
                for(String destination:new String[]{"hud","cluster"}) {
                    var result=StockManeuverCardState.parse(card,7,true,destination);
                    if(destination.equals("hud"))result=result.forHudCard();
                    check(result.hasMain() && result.screenSaver && result.signs.get(0).text.equals(number));
                    check(result.signs.get(0).background==-23);
                    boolean retained=asBadge?result.signs.size()==2 && result.signs.get(1).text.equals(name)
                        && result.signs.get(1).background==-42 : result.nextRoad.equals(name);
                    check(retained==full);
                    if(!retained) {check(result.nextRoad.isEmpty() && result.signs.size()==1);lost++;}
                    System.out.println(destination+" typed="+asBadge+" completeRoute="+full+" nameRetained="+retained);
                    run++;
                }
            }
        }
        check(run==8 && lost==4);
    }
}"""
with tempfile.TemporaryDirectory() as directory:
    classes = ["RouteFactoryCard", "RouteBalloonFactory", "DirectManeuverCard", "ReflectMethods",
               "TurnCommandDistance", "PrimaryTurnSample", "FactoryTurnArtwork"]
    files = [nav / (name + ".java") for name in classes]
    files.append(app / "navigation/StockManeuverCardState.java")
    for key, body in stubs.items():
        package, _, stem = key.rpartition(".")
        source = Path(directory) / (stem + ".java")
        source.write_text(f"package {package};\n{body}", encoding="utf-8")
        files.append(source)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", directory, *files], check=True)
    subprocess.run(["java", "-cp", directory, "ru.natro.navigation.SignReplay"], check=True)
