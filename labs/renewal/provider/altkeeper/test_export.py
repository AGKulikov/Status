"""Offline contracts. Synthetic CMS structures are not Apple-signed profiles."""
import os
from pathlib import Path
import plistlib
import subprocess
import sys
import tempfile
import unittest

if __package__:
    from . import build, export
else:
    import build
    import export
from test_serve import TEAM, BUNDLE, GOOD, XML, envelope, fields
from serve import export as server_export

FAKE = """#!/usr/bin/python3
import os, sys
from pathlib import Path
assert 'ALTKEEPER_DEBUG' not in os.environ
assert 'NATRO_TEST_SECRET' not in os.environ
assert sys.stdin.buffer.read() == b''
print('private diagnostic', file=sys.stderr)
print('irrelevant stdout')
assert len(sys.argv) == 5
assert Path.cwd() == Path(sys.argv[1])
Path('called').touch()
with open('/proc/self/fd/' + sys.argv[4], 'wb') as out:
    out.write(Path('payload').read_bytes())
"""


class AdapterTests(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = root = Path(folder.name)
        self.binary = root / "fake"
        self.binary.write_text(FAKE)
        self.binary.chmod(0o700)
        self.payload = root / "payload"
        self.payload.write_bytes(GOOD)
        (root / "state").mkdir(mode=0o700)
        for name in ("account.json", "state/anisette_state", "state/anisette-effective-url"):
            (root / name).write_text("fixture")
            (root / name).chmod(0o600)
        self.command = [sys.executable, "-B", str(build.HERE / "export.py"),
                        "--binary", str(self.binary), "--account-dir", str(root),
                        "--team", TEAM, "--bundle", BUNDLE]

    def denied(self):
        result = subprocess.run(self.command, capture_output=True, timeout=5)
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual((result.stdout, result.stderr), (b"", b""))

    def test_exporter_stdout_is_only_raw_cms(self):
        result = subprocess.run(self.command, capture_output=True, timeout=5,
                                env={**os.environ, "ALTKEEPER_DEBUG":"1", "NATRO_TEST_SECRET":"test"})
        self.assertEqual(result.returncode, 0)
        self.assertEqual((result.stdout, result.stderr), (GOOD, b""))
        self.assertEqual(server_export(self.command), GOOD)
        split = envelope(XML, split=True)
        self.payload.write_bytes(split)
        self.assertEqual(server_export(self.command), split)

    def test_unsuffixed_target(self):
        self.command[-1] = export.APP
        expected = envelope(plistlib.dumps(fields(export.APP)))
        self.payload.write_bytes(expected)
        self.assertEqual(server_export(self.command), expected)

    def test_invalid_command_fails_before_execution(self):
        for value in ("ru.natro.kx11ancshelper", export.APP + ".ZZZZZ12345", BUNDLE + ".extension"):
            self.command[-1] = value
            self.denied()
        self.assertFalse((self.root / "called").exists())

    def test_other_target_or_malformed_profile(self):
        for payload in (b"", b"x", GOOD+b"junk", b"x" * (export.MAX_PROFILE + 1),
                        envelope(plistlib.dumps(fields(export.APP)), decoy=XML)):
            self.payload.write_bytes(payload)
            self.denied()

    def test_no_partial_result_on_child_error(self):
        self.binary.write_text(FAKE + "\nraise SystemExit(9)\n")
        self.denied()

    def test_deadline(self):
        self.binary.write_text(FAKE + "\nimport time; time.sleep(10)\n")
        with self.assertRaises(subprocess.TimeoutExpired):
            export.export(self.binary, self.root, TEAM, BUNDLE, timeout=.1)

    def test_private_state_and_regular_files_required(self):
        account = self.root / "account.json"
        account.chmod(0o644)
        self.denied()
        account.unlink()
        account.symlink_to(self.root / "state/anisette_state")
        self.denied()
        self.assertFalse((self.root / "called").exists())

    def test_build_rejects_unpinned_input(self):
        with self.assertRaises(ValueError):
            build.verify(self.payload, build.ARCHIVES[0][2])
        with self.assertRaises(ValueError):
            build.replace(self.binary, "missing", "replacement")


if __name__ == "__main__":
    unittest.main()
