"""Replay actual catalog name mutation methods; framework/filesystem fixtures are bounded.

The Android test additionally executes real catalog load/write. This replay establishes that
an absent DisplayName does not generate a degradation/restoration write pair after restart.
"""
import subprocess
import tempfile
import unittest
from pathlib import Path
from test_map_visibility_recovery import method, ROOT


class PhoneAppNameCatalogReplay(unittest.TestCase):
    def test_learned_restored_empty_and_explicit_new_names(self):
        source = (ROOT / "app/src/main/java/dezz/status/widget/phone/PhoneAppIconStore.java").read_text()
        methods = "\n".join(method(source, signature) for signature in (
            "public synchronized Observation observe(",
            "public synchronized void updateName(",
            "private void updateNameLocked(",
            "private static String clean(",
        )).replace("@Nullable ", "").replace("@NonNull ", "")
        harness = r'''import java.util.*;
public class AppNameCatalogReplay {
 static class Record {String identifier="",name="";int categoryId,notifications;long firstSeen,lastSeen;}
 static class Observation {Observation(boolean cached,String identifier){}}
 static class PhoneNotificationFilter {static int normalizeCategoryId(int value){return value;}}
 static class PhoneAppCatalog {static String displayNameFallback(String value){return "fallback:"+value;}}
 class Worker {int enqueued;void execute(Runnable task){check(saves>0,"persist precedes download enqueue");enqueued++;}}
 final Map<String,Record> records=new LinkedHashMap<>();final Set<String> downloads=new HashSet<>();
 final Worker worker=new Worker();int saves;String durableName;
 static String normalizeIdentifier(String value){return value==null?"":value.trim();}
 void maybeMigrateLocked(){} Object customIcon(String id){return null;} Object iconFile(Record r){return null;}
 void saveCatalogLocked(){saves++;durableName=records.get("app").name;}
 void downloadIcon(String id){throw new AssertionError("network must never run in fixture");}
 METHODS
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
 static AppNameCatalogReplay restored(String name){
  AppNameCatalogReplay s=new AppNameCatalogReplay();Record r=new Record();r.identifier="app";r.name=name;
  r.notifications=7;s.records.put("app",r);return s;
 }
 public static void main(String[] args){
  AppNameCatalogReplay s=new AppNameCatalogReplay();s.observe("app",null,0);
  check(s.saves==1&&s.worker.enqueued==1&&s.durableName.equals("fallback:app"),"first observation persists fallback before return");
  s.updateName("app","Learned");check(s.saves==2&&s.durableName.equals("Learned"),"first friendly name persists");
  s.observe("app","  ",3);check(s.saves==3&&s.durableName.equals("Learned"),"empty notification preserves learned name");
  s.updateName("app","Learned");check(s.saves==3,"same APP_NAME must not cause restoration rewrite");
  s.updateName("app","Changed");check(s.saves==4&&s.durableName.equals("Changed"),"real app rename remains durable");
  s.updateName("app","");check(s.saves==4,"empty response cannot erase name");
  s=restored("Restored");s.observe("app",null,4);
  check(s.durableName.equals("Restored")&&s.records.get("app").notifications==8,"restored name retained with count progression");
  s.updateName("app","Restored");check(s.saves==1,"restored equal response does not rewrite");
  s.observe("app","New explicit",5);check(s.durableName.equals("New explicit"),"explicit notification name replaces old");
  s=restored("");s.observe("app",null,0);check(s.durableName.equals("fallback:app"),"restored empty entry gets fallback");
  System.out.println("PASS: first persistence, learned/restored names, absent name, skipped restoration write, real rename, empty restored entry");
 }
}'''.replace("METHODS", methods)
        with tempfile.TemporaryDirectory() as directory:
            java = Path(directory) / "AppNameCatalogReplay.java"
            java.write_text(harness)
            compile_result = subprocess.run(
                ["java", "com.sun.tools.javac.Main", "-d", directory, str(java)],
                capture_output=True, text=True)
            self.assertEqual(0, compile_result.returncode, compile_result.stderr)
            result = subprocess.run(["java", "-cp", directory, "AppNameCatalogReplay"],
                                    capture_output=True, text=True)
            self.assertEqual(0, result.returncode, result.stdout + result.stderr)
            self.assertIn("PASS:", result.stdout)


if __name__ == "__main__":
    unittest.main()
