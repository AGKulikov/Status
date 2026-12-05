"""Compile the generated identity and actual trace to catch stale-release regressions."""
from pathlib import Path
import importlib.util
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location('identity', ROOT / 'tools/write_navigation_build_identity.py')
identity = importlib.util.module_from_spec(spec)
spec.loader.exec_module(identity)


class NavigationBuildIdentityTest(unittest.TestCase):
    def test_current_and_future_release_are_compiled_into_actual_wire_record(self):
        source = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'
        for version in ('3.6.9', '3.7.0', '999.999.999'):
            with self.subTest(version=version), tempfile.TemporaryDirectory() as tmp:
                root = Path(tmp)
                generated = root / 'NavigatorStartupBuildIdentity.java'
                generated.write_text(identity.source(version))
                runner = root / 'Run.java'
                runner.write_text('''package ru.natro.navigation;
public class Run { public static void main(String[] args) {
 System.out.print(new NavigatorStartupTrace(0,"main",71).marker(1,1,"application_enter","sample.App"));
}}''')
                subprocess.run(['javac', '-d', tmp, str(generated), str(runner),
                                str(source / 'NavigatorStartupTrace.java'),
                                str(source / 'NavigatorStartupSpans.java')], check=True, capture_output=True)
                wire = subprocess.check_output(['java', '-cp', tmp, 'ru.natro.navigation.Run'], text=True)
                # These are current producer sources with varied generated metadata, not
                # historical APKs. Published 3.6.9's format2 gate is tested separately.
                self.assertTrue(wire.startswith('v=1;mod=' + version + ';format=3;role=main;'), wire)
                self.assertIn(';provider_dropped=0;spans=0:0:0|0:0:0|0:0:0;'
                              'cpu=-1|-1|-1;probe=none;frames=none', wire)

    def test_invalid_or_private_metadata_never_becomes_java_or_log_content(self):
        for version in ('', 'unknown', '3.6.9;role=evil', '3.6.9-secret', '1000.0.0', '3.6.9"', 'a@b.c'):
            with self.subTest(version=version), self.assertRaises(ValueError):
                identity.source(version)
