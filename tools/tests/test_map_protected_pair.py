"""Reject split or disconnected protected-area IPC in real encoded DEX fixtures."""
import importlib.util
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
import zipfile

TOOLS = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(TOOLS))
spec = importlib.util.spec_from_file_location('map_pair_gate', TOOLS / 'verify_map_protected_pair.py')
GATE = importlib.util.module_from_spec(spec)
spec.loader.exec_module(GATE)


class MapProtectedPairTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.classpath = GATE.build()
        cls.work = tempfile.TemporaryDirectory(prefix='map-pair-dex-')
        cls.root = Path(cls.work.name)
        subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', cls.classpath,
                        '-d', cls.classpath.split(__import__('os').pathsep)[0],
                        str(TOOLS / 'navigation/MapProtectedPairFixtures.java')], check=True)

    @classmethod
    def tearDownClass(cls):
        cls.work.cleanup()

    def fixture(self, mutation='valid'):
        out = self.root / mutation
        subprocess.run(['java', '-XX:-UsePerfData', '-cp', self.classpath,
                        'MapProtectedPairFixtures', mutation, str(out)], check=True)
        return out / 'natro.apk', out / 'navigator.apk'

    def rejects(self, mutation):
        with self.assertRaises((ValueError, subprocess.CalledProcessError), msg=mutation):
            GATE.verify(*self.fixture(mutation), classpath=self.classpath)

    def test_encoded_matching_pair_and_hash_bound_report(self):
        natro, navigator = self.fixture()
        result = GATE.verify(natro, navigator, classpath=self.classpath)
        self.assertEqual((1, 17, 131072, 23), tuple(result[k] for k in
                         ('schema', 'capabilityBit', 'capabilityValue', 'message')))
        self.assertEqual(GATE.sha(natro), result['natroSha256'])
        self.assertEqual(GATE.sha(navigator), result['navigatorSha256'])
        self.assertEqual(11, len(result['checks']))
        self.assertTrue(all(result['checks'].values()))
        self.assertEqual('pending', result['physicalKx11Verification'])

    def test_wrong_or_missing_encoded_capability_on_either_peer(self):
        for side in ('natro', 'nav'):
            for fault in ('wrong', 'missing'):
                with self.subTest(side=side, fault=fault): self.rejects(f'{side}_cap_{fault}')

    def test_wrong_or_missing_encoded_message_on_either_peer(self):
        for side in ('natro', 'nav'):
            for fault in ('wrong', 'missing'):
                with self.subTest(side=side, fault=fault): self.rejects(f'{side}_msg_{fault}')

    def test_declarations_cannot_hide_old_capability_use(self):
        for mutation in ('natro_gate_old', 'nav_hello_old'):
            with self.subTest(mutation=mutation): self.rejects(mutation)

    def test_declarations_cannot_hide_old_message_send_or_dispatch(self):
        for mutation in ('natro_send_old', 'nav_dispatch_old'):
            with self.subTest(mutation=mutation): self.rejects(mutation)

    def test_geometry_keys_are_actual_bundle_arguments(self):
        for mutation in ('natro_key_missing', 'nav_key_missing'):
            with self.subTest(mutation=mutation): self.rejects(mutation)

    def test_broken_publication_render_or_reservation_edges_are_rejected(self):
        for mutation in ('natro_publish_missing', 'natro_draw_missing', 'nav_renderer_missing',
                         'nav_coordinator_missing', 'nav_reservation_missing'):
            with self.subTest(mutation=mutation): self.rejects(mutation)

    def test_duplicate_apk_entries_are_rejected(self):
        natro, navigator = self.fixture('duplicate')
        with zipfile.ZipFile(natro, 'a') as archive:
            import warnings
            with warnings.catch_warnings():
                warnings.simplefilter('ignore', UserWarning)
                archive.writestr('classes.dex', b'wrong')
        with self.assertRaisesRegex(ValueError, 'Duplicate APK entries'):
            GATE.verify(natro, navigator, classpath=self.classpath)
