"""Exercise the two display adapters together, independent of Android or MapKit."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]


class MetricSpacingTest(unittest.TestCase):
    def test_main_card_and_native_map_receive_the_same_metric_separator(self):
        adapters = {
            'MainCard': 'app/src/main/java/dezz/status/widget/hud/HudManeuverDistance.java',
            'MapCard': 'navigator-mod/src/main/java/ru/natro/navigation/RouteBalloonFactory.java',
        }
        with tempfile.TemporaryDirectory() as tmp:
            for name, path in adapters.items():
                source = (ROOT / path).read_text(encoding='utf-8')
                start = source.index('private static final java.util.regex.Pattern METRIC_LABEL')
                end = source.index('\n    }', source.index('static String metricLabel(', start))
                body = source[start:end] + '\n    }'
                self.assertGreaterEqual(source.count('metricLabel('), 2)
                Path(tmp, name + '.java').write_text('class ' + name + ' {\n' + body + '\n}\n')
            Path(tmp, 'Verify.java').write_text(r"""
class Verify {
    static void check(String raw, String expected) {
        if (!expected.equals(MapCard.metricLabel(raw)) || !expected.equals(MainCard.metricLabel(raw)))
            throw new AssertionError(raw);
    }
    public static void main(String[] args) {
        for (String space : new String[]{""," ","   ","\u2009","\u202f","\u00a0","\t"}) {
            check("300"+space+"м","300\u202fм");
            check("1,5"+space+"км","1,5\u202fкм");
            check("1 200"+space+"м","1 200\u202fм");
        }
        for (String value : new String[]{"", "км", "300", "300 m", "6\nкм", "6 км/ч"})
            check(value,value);
    }
}
""", encoding="utf-8")
            subprocess.run(['javac','-encoding','UTF-8','MainCard.java','MapCard.java','Verify.java'],
                           check=True, cwd=tmp)
            subprocess.run(['java','-cp',tmp,'Verify'], check=True, cwd=tmp)
