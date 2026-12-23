"""Exercise every reviewed label and the original longest-prefix rules on a plain JVM."""
import json
import subprocess
import tempfile
import unittest
from pathlib import Path

MAIN = Path(__file__).resolve().parents[2] / 'app/src/main'
WIDGET = MAIN / 'java/dezz/status/widget'


class EditorCatalogTest(unittest.TestCase):
    def test_generated_switch_and_dynamic_values(self):
        fields = json.loads((MAIN / 'assets/settings-editor-fields.json').read_text())
        with tempfile.TemporaryDirectory() as tmp:
            data = Path(tmp, 'fields.tsv')
            import base64
            data.write_text(''.join(base64.b64encode(k.encode()).decode() + '\t' + v + '\n'
                                    for k, v in fields.items()))
            probe = Path(tmp, 'Verify.java')
            probe.write_text(r'''package dezz.status.widget.settings;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
public class Verify {
    public static void main(String[] args) throws Exception {
        Map<String, SettingsSection> fields = new HashMap<>();
        for (String line : Files.readAllLines(Paths.get(args[0]))) {
            String[] row = line.split("\t");
            fields.put(new String(Base64.getDecoder().decode(row[0]), StandardCharsets.UTF_8),
                    SettingsSection.valueOf(row[1]));
        }
        assert SettingsEditorCatalog.section(null, SettingsSection.POSITION)==SettingsSection.POSITION;
        for (String key : fields.keySet()) {
            assert GeneratedEditorSections.exact(key) == fields.get(key) : key;
            for (String tail : new String[]{"", ": 0", " · 7", "\n12", "(x)", "—1", "–2", "=5", "xyz"}) {
                String label = (key + tail).trim();
                SettingsSection expected = fields.get(label);
                if (expected == null) {
                    int longest = 0;
                    for (String prefix : fields.keySet()) {
                        if (prefix.length() > longest && label.startsWith(prefix)
                                && (prefix.endsWith(" ") || prefix.endsWith(":")
                                || ": ·\n(—–=".indexOf(label.charAt(prefix.length())) >= 0)) {
                            expected = fields.get(prefix);
                            longest = prefix.length();
                        }
                    }
                }
                assert SettingsEditorCatalog.section(" " + label + "\t", null) == expected : label;
            }
        }
    }
}''')
            subprocess.run(['javac', '-encoding', 'UTF-8', '-d', tmp, probe,
                            *(WIDGET / 'settings' / (name + '.java') for name in
                              ('SettingsSection', 'SettingsEditorCatalog', 'GeneratedEditorSections'))],
                           check=True)
            subprocess.run(['java', '-ea', '-cp', tmp, 'dezz.status.widget.settings.Verify', data], check=True)

    def test_crash_file_lookup_runs_after_worker_dispatch(self):
        source = (WIDGET / 'AppRuntimeBootstrap.java').read_text()
        body = source.split('private static void maybeShowCrashReport(', 1)[1].split(
            'private static String consumeCrashReport(', 1)[0]
        worker = body.index('SERIAL_EXECUTOR.execute')
        for operation in ('getCacheDir()', 'crashFile.exists()', 'crashFile.canRead()', 'consumeCrashReport(crashFile)'):
            self.assertGreater(body.index(operation), worker)
            self.assertLess(body.index(operation), body.index('activity.runOnUiThread'))
