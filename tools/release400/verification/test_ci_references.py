"""Exercise release reference pinning without external artifacts."""
import json
from pathlib import Path
import tempfile
import unittest
from unittest import mock

import verify_ci_archives as verify


class ReferenceTests(unittest.TestCase):
    def test_public_pair_is_required_for_402_and_old_archives_still_work(self):
        tools = Path(__file__).resolve().parents[2]
        pins = json.loads((tools / "release402/inputs.json").read_text())
        expected = {pins[k]["filename"]: pins[k]["sha256"] for k in
                    ("previousNatro", "previousNavigator", "navigatorPackagingBaseline")}
        with tempfile.TemporaryDirectory() as work, mock.patch.object(
                verify, "digest", side_effect=lambda p: expected[p.name] if p.read_bytes() == b"ok" else "bad"):
            root = Path(work)
            (root / "baseline").mkdir()
            baseline = root / "baseline" / pins["navigatorPackagingBaseline"]["filename"]
            baseline.write_bytes(b"ok")
            for version in ("4.0.0", "4.0.1"):
                verify.verify_references(root, version)
            previous = root / "candidate" / "previous"
            previous.mkdir(parents=True)
            for item in ("previousNatro", "previousNavigator"):
                with self.assertRaises(AssertionError):
                    verify.verify_references(root, "4.0.2")
                (previous / pins[item]["filename"]).write_bytes(b"ok")
            verify.verify_references(root, "4.0.2")
            for file in [baseline, *previous.iterdir()]:
                file.write_bytes(b"changed")
                with self.assertRaises(AssertionError):
                    verify.verify_references(root, "4.0.2")
                file.write_bytes(b"ok")
            (previous / "unexpected.apk").touch()
            with self.assertRaises(AssertionError):
                verify.verify_references(root, "4.0.2")
