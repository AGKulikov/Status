"""Exercise the real reflective adapter against value holders, without MapKit JNI."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

NAV = Path(__file__).resolve().parents[2] / "navigator-mod/src/main/java/ru/natro/navigation"
DRIVE = "com.yandex.mapkit.directions.driving."
LAYER = "com.yandex.mapkit.navigation.automotive.layer."
IMPORTS = f"import {DRIVE}*; import com.yandex.mapkit.LocalizedValue;"

STUBS = {
    "android.content.Context": """public abstract class Context {
        public abstract android.content.res.Resources getResources();
        public abstract Context getApplicationContext();
        public abstract String getPackageName();
    }""",
    "android.content.res.Resources": """public abstract class Resources {
        public abstract String getResourceEntryName(int id);
        public abstract int getIdentifier(String key, String type, String pkg);
        public abstract int getDimensionPixelSize(int id);
    }""",
    "com.yandex.mapkit.LocalizedValue": "public record LocalizedValue(double meters, String text) {}",
    DRIVE + "Action": "public enum Action { LEFT }",
    DRIVE + "DirectionSign": "public class DirectionSign {}",
    DRIVE + "LaneSign": "public class LaneSign {}",
    LAYER + "Manoeuvre": IMPORTS + "public record Manoeuvre(Action action, LocalizedValue distance, String street) {}",
    LAYER + "ManoeuvreBalloon": IMPORTS + "public record ManoeuvreBalloon(Manoeuvre turn, DirectionSign sign) {}",
    LAYER + "ManoeuvreWithLaneSignBalloon": IMPORTS + """
        public record ManoeuvreWithLaneSignBalloon(Manoeuvre turn, LaneSign lanes, DirectionSign sign) {}""",
    LAYER + "Balloon": IMPORTS + """
        public record Balloon(Manoeuvre turn, LaneSign lanes, DirectionSign sign) {
            public static Balloon fromManoeuvre(ManoeuvreBalloon m) {
                return new Balloon(m.turn(), null, m.sign());
            }
            public static Balloon fromManoeuvreWithLaneSign(ManoeuvreWithLaneSignBalloon m) {
                return new Balloon(m.turn(), m.lanes(), m.sign());
            }
        }""",
    "ru.natro.navigation.CaptionReplay": IMPORTS + r"""
        import com.yandex.mapkit.navigation.automotive.layer.*;
        public class CaptionReplay {
            public static void main(String[] args) throws Exception {
                var factory = new RouteBalloonFactory();
                for (LaneSign lanes : new LaneSign[]{null, new LaneSign()})
                    for (DirectionSign sign : new DirectionSign[]{null, new DirectionSign()})
                        for (String[] pair : new String[][]{
                                {"Город", "Город"}, {"", null}, {"3-й съезд", "3-й съезд"},
                                {" \t\n\u00a0\u202f\u200b\u200e", null}, {null, null},
                                {"\u200eМ-4\u00a0Дон", "\u200eМ-4\u00a0Дон"}}) {
                            var result = factory.balloon("LEFT", 150, "150 м", pair[0], lanes, sign);
                            var turn = new Manoeuvre(Action.LEFT, new LocalizedValue(150, "150\u202fм"), pair[1]);
                            if (!new Balloon(turn, lanes, sign).equals(result)) throw new AssertionError(result);
                        }
            }
        }""",
}


class MapBalloonCaptionTest(unittest.TestCase):
    def test_factory_omits_only_blank_captions(self):
        jar = os.environ.get("JSON_JAR", "")
        if not Path(jar).is_file():
            self.skipTest("Set JSON_JAR to the org.json dependency")
        with tempfile.TemporaryDirectory() as tmp:
            sources = [NAV / "RouteBalloonFactory.java", NAV / "ReflectMethods.java"]
            for name, code in STUBS.items():
                package, _, stem = name.rpartition(".")
                source = Path(tmp) / (stem + ".java")
                source.write_text(f"package {package};\n{code}", encoding="utf-8")
                sources.append(source)
            compiler = ["javac"] if shutil.which("javac") else ["java", "com.sun.tools.javac.Main"]
            subprocess.run([*compiler, "-cp", jar, "-d", tmp, *sources], check=True)
            subprocess.run(["java", "-cp", tmp + os.pathsep + jar, "ru.natro.navigation.CaptionReplay"], check=True)
