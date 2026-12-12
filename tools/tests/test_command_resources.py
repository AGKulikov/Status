#!/usr/bin/env python3
"""Replay resource lookups from command payloads on a JVM without Android views."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "navigator-mod/src/main/java/ru/natro/navigation/CommandResources.java"
REPLAY = """
package ru.natro.navigation;

import org.json.JSONArray;
import org.json.JSONObject;

public class ResourceReplay {
    public static class Resources {
        String key;
        public int getIdentifier(String name, String type, String pkg) {
            assert "ru.yandex.yandexnavi".equals(pkg);
            key = type + "/" + name;
            return 7;
        }
        public float getDimension(int id) {
            assert id == 7;
            switch (key) {
                case "dimen/width_laneicon": return 58.2f;
                case "dimen/height_laneicon": return 64f;
                case "dimen/overlap_laneitem_small": return 12f;
                case "dimen/overlap_laneitem_large": return 24f;
                case "dimen/margin_laneitem_side": return 12f;
                default: throw new AssertionError(key);
            }
        }
        public String getString(int id) { return key; }
        public String getString(int id, Object... args) {
            assert args.length == 1 && args[0] instanceof Integer;
            return key + " " + args[0];
        }
    }

    static JSONArray lanes() {
        return new JSONArray().put(new JSONObject().put("leftOffset", true).put("highlighted", "lane_a"))
                .put(new JSONObject().put("overlap", "SMALL"))
                .put(new JSONObject().put("overlap", "LARGE").put("rightOffset", true));
    }

    static void layout() throws Exception {
        Resources res = new Resources();
        JSONArray raw = lanes();
        JSONArray main = CommandResources.lanes(res, raw, false);
        JSONArray next = CommandResources.lanes(res, raw, true);
        assert main.length() == 3 && main.getJSONObject(0).getInt("left") == 12;
        assert main.getJSONObject(1).getInt("left") == -12;
        assert main.getJSONObject(2).getInt("left") == -24;
        assert main.getJSONObject(2).getInt("right") == 12;
        assert !raw.getJSONObject(0).has("width");
        assert main.getJSONObject(0).getString("highlighted").equals("lane_a");
        assert main.getJSONObject(0).getInt("width") == 58;
        assert next.getJSONObject(0).getInt("width") == 37;
        assert next.getJSONObject(0).getInt("height") == 41;
        assert next.getJSONObject(1).getInt("left") == -7;
        assert next.getJSONObject(2).getInt("right") == 12;
    }

    static void labels() {
        Resources res = new Resources();
        assert CommandResources.number(res, true, "4").equals("string/maneuver_balloon_exit_number_forth");
        assert CommandResources.number(res, false, "5").equals("string/maneuver_balloon_turn_number_fifth");
        assert CommandResources.number(res, false, "8").equals("string/maneuver_balloon_turn_number 8");
        assert CommandResources.then(res).equals("string/context_annotation_following_maneuver_hint");
    }

    static void unavailable() throws Exception {
        Resources partial = new Resources() {
            public float getDimension(int id) {
                if (key.equals("dimen/margin_laneitem_side")) throw new IllegalStateException();
                return super.getDimension(id);
            }
        };
        for (Object res : new Object[] {null, new Object(), partial}) {
            JSONArray fallback = CommandResources.lanes(res, lanes(), false);
            assert fallback.getJSONObject(0).getInt("width") == 36;
            assert fallback.getJSONObject(0).getInt("height") == 40;
            assert fallback.getJSONObject(2).getInt("left") == -16;
            assert !fallback.getJSONObject(1).has("highlighted");
        }
        assert CommandResources.lanes(null, new JSONArray(), false).length() == 0;
        assert CommandResources.number(null, true, "7").equals("7");
        assert CommandResources.then(null).isEmpty();
    }

    public static void main(String[] args) throws Exception {
        ResourceReplay.class.getDeclaredMethod(args[0]).invoke(null);
    }
}
"""


class CommandResourcesTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        jar = os.environ.get("JSON_JAR", "")
        if not Path(jar).is_file():
            raise unittest.SkipTest("Set JSON_JAR to the org.json dependency")
        temp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(temp.cleanup)
        replay = Path(temp.name) / "ResourceReplay.java"
        replay.write_text(REPLAY, encoding="utf-8")
        compiler = ["javac"] if shutil.which("javac") else ["java", "com.sun.tools.javac.Main"]
        subprocess.run(compiler + ["-cp", jar, "-d", temp.name, str(SOURCE), str(replay)], check=True)
        cls.classpath = temp.name + os.pathsep + jar

    def replay(self, name):
        subprocess.run(["java", "-ea", "-cp", self.classpath, "ru.natro.navigation.ResourceReplay",
                        name], check=True)

    def test_primary_and_following_geometry(self):
        self.replay("layout")

    def test_localized_labels(self):
        self.replay("labels")

    def test_missing_and_partial_resources(self):
        self.replay("unavailable")
