"""Execute real name-resolution code and controller value access across resource changes."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "navigator-mod/src/main/java/ru/natro/navigation"


def method(source, signature):
    start = source.index(signature)
    opening = source.index("{", start)
    depth = 1
    end = opening + 1
    while depth:
        depth += (source[end] == "{") - (source[end] == "}")
        end += 1
    return source[start:end]


class NavigatorResourceIdReplay(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temporary = tempfile.TemporaryDirectory()
        cls.root = Path(cls.temporary.name)
        controller = (SOURCE / "FloatingWindowController.java").read_text()
        actual_methods = "\n".join(method(controller, signature) for signature in (
            "private int resourceId(String name)",
            "private int resourceIdentifier(String name, String type)",
            "private int navigatorDimension(String name, int fallbackDp)",
            "private int navigatorColor(String name, int fallback)",
        ))
        fixtures = {
            "android/content/res/Configuration.java": """package android.content.res;
public final class Configuration {
 public int value;
 public Configuration() {}
 public Configuration(Configuration old) { value=old.value; }
 public boolean equals(Object other) { return other instanceof Configuration && ((Configuration)other).value==value; }
 public int hashCode() { return value; }
}""",
            "android/content/res/Resources.java": """package android.content.res;
import java.util.*;
public final class Resources {
 public final Configuration configuration=new Configuration();
 public final Map<String,Integer> names=new HashMap<>();
 public int calls,dimension=10,color=20; public boolean fail;
 public Configuration getConfiguration() { return configuration; }
 public int getIdentifier(String name,String type,String pkg) {
  calls++; if(fail)throw new IllegalStateException("temporary");
  return names.getOrDefault(pkg+":"+type+"/"+name,0);
 }
 public int getDimensionPixelSize(int id) { return dimension; }
 public int getColor(int id) { return color; }
 public void put(String pkg,String type,String name,int id) { names.put(pkg+":"+type+"/"+name,id); }
}""",
            "ru/natro/navigation/ResourceReplay.java": r"""package ru.natro.navigation;
import android.content.res.Resources;
public final class ResourceReplay {
 static void check(boolean condition,String message) { if(!condition)throw new AssertionError(message); }
 static final class Activity {
  Resources resources=new Resources(); String packageName="nav";
  Resources getResources(){return resources;} String getPackageName(){return packageName;}
 }
 static final class Controller {
  final Activity activity=new Activity(); final NavigatorResourceIds resourceIds=new NavigatorResourceIds();
  int dp(int value){return value*2;}
  ACTUAL_METHODS
 }
 public static void main(String[] args) {
  String test=args[0]; NavigatorResourceIds cache=new NavigatorResourceIds(); Resources first=new Resources();
  if(test.equals("repeat")) {
   String[] rail={"guidance_add_road_event","guidance_open_voice_search","navi_guidance_controls_container",
     "navi_guidance_special_visibility_controls_container","navi_service_add_road_event",
     "navi_service_open_voice_search","navi_service_vanishing_controls"};
   for(int i=0;i<rail.length;i++)first.put("nav","id",rail[i],i+1);
   for(int pass=0;pass<100;pass++)for(int i=0;i<rail.length;i++)
    check(cache.resolve(first,"nav","id",rail[i])==i+1,"rail id changed");
   check(first.calls==7,"repeated rail traversal must resolve seven names only once, calls="+first.calls);
  } else if(test.equals("owner_package_type")) {
   first.put("nav","id","same",1); first.put("nav","dimen","same",2); first.put("other","id","same",3);
   check(cache.resolve(first,"nav","id","same")==1,"first");
   check(cache.resolve(first,"nav","dimen","same")==2,"type collision");
   check(cache.resolve(first,"other","id","same")==3,"package collision");
   Resources second=new Resources(); second.put("other","id","same",4);
   check(cache.resolve(second,"other","id","same")==4,"owner retained");
   check(cache.resolve(first,"nav","id","same")==1&&first.calls==4,"owner return must resolve again");
  } else if(test.equals("configuration")) {
   first.put("nav","id","map",1); check(cache.resolve(first,"nav","id","map")==1,"initial");
   first.configuration.value=1; first.put("nav","id","map",2);
   check(cache.resolve(first,"nav","id","map")==2,"mutated configuration wasn't invalidated");
   check(cache.resolve(first,"nav","id","map")==2&&first.calls==2,"same config should cache");
   first.configuration.value=0; first.put("nav","id","map",3);
   check(cache.resolve(first,"nav","id","map")==3,"reverse config retained old id");
  } else if(test.equals("missing_failure")) {
   check(cache.resolve(first,"nav","id","late")==0,"missing");
   first.put("nav","id","late",11);
   check(cache.resolve(first,"nav","id","late")==11&&first.calls==2,"miss was cached");
   first.fail=true;
   try{cache.resolve(first,"nav","id","retry");throw new AssertionError("failure swallowed");}
   catch(IllegalStateException expected){}
   first.fail=false; first.put("nav","id","retry",12);
   check(cache.resolve(first,"nav","id","retry")==12&&first.calls==4,"failure was cached");
  } else if(test.equals("bound")) {
   for(int i=0;i<65;i++)first.put("nav","id","n"+i,i+1);
   for(int i=0;i<65;i++)check(cache.resolve(first,"nav","id","n"+i)==i+1,"fill");
   check(cache.resolve(first,"nav","id","n0")==1&&first.calls==65,"bounded cache discarded useful key");
   check(cache.resolve(first,"nav","id","n64")==65&&first.calls==66,"cache exceeded bound");
   cache=new NavigatorResourceIds(); first=new Resources();
   for(int i=0;i<80;i++)check(cache.resolve(first,"nav","missingType"+i,"missing")==0,"miss");
   for(int i=0;i<65;i++)first.put("nav","type"+i,"same",i+1);
   for(int i=0;i<65;i++)check(cache.resolve(first,"nav","type"+i,"same")==i+1,"cross-type fill");
   check(cache.resolve(first,"nav","type0","same")==1&&first.calls==145,"misses consumed budget");
   check(cache.resolve(first,"nav","type64","same")==65&&first.calls==146,"per-type budget exceeds global cap");
  } else if(test.equals("controller_values")) {
   Controller c=new Controller(); Resources r=c.activity.resources;
   r.put("nav","dimen","padding",1); r.put("nav","color","background",2); r.put("nav","id","root",3);
   check(c.navigatorDimension("padding",4)==10&&c.navigatorColor("background",99)==20,"initial values");
   r.dimension=30; r.color=40;
   check(c.navigatorDimension("padding",4)==30&&c.navigatorColor("background",99)==40,"themed values cached");
   check(c.resourceId("root")==3&&c.resourceId("root")==3&&r.calls==3,"controller not using cache");
   check(c.navigatorDimension("missing",4)==8&&c.navigatorColor("missing",99)==99,"fallback changed");
   r.put("nav","dimen","missing",4); r.put("nav","color","missing",5);
   check(c.navigatorDimension("missing",4)==30&&c.navigatorColor("missing",99)==40,"late values frozen");
  } else throw new AssertionError(test);
 }
}
""".replace("ACTUAL_METHODS", actual_methods),
        }
        fixtures["ru/natro/navigation/NavigatorResourceIds.java"] = (
            SOURCE / "NavigatorResourceIds.java").read_text()
        for name, content in fixtures.items():
            path = cls.root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(content)
        subprocess.run(["javac", "-d", str(cls.root), *map(str, cls.root.rglob("*.java"))],
                       check=True, capture_output=True, text=True)

    @classmethod
    def tearDownClass(cls):
        cls.temporary.cleanup()

    def replay(self, name):
        result = subprocess.run(["java", "-cp", str(self.root), "ru.natro.navigation.ResourceReplay", name],
                                capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)

    def test_repeated_rail_names_resolve_once(self):
        self.replay("repeat")

    def test_resource_owner_package_and_type_isolation(self):
        self.replay("owner_package_type")

    def test_in_place_configuration_change_invalidates(self):
        self.replay("configuration")

    def test_missing_names_and_failures_are_retried(self):
        self.replay("missing_failure")

    def test_cache_is_bounded(self):
        self.replay("bound")

    def test_real_controller_reads_current_values_and_fallbacks(self):
        self.replay("controller_values")


if __name__ == "__main__":
    unittest.main()
