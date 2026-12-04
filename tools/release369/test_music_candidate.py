"""Exercise candidate staging on real ZIP payloads and reject mismatched evidence."""
import contextlib
import hashlib
import io
import json
from pathlib import Path
import tempfile
from types import SimpleNamespace
import unittest
import zipfile

import music_candidate as candidate


class MusicCandidateTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.args = SimpleNamespace(source="a" * 40, tree="b" * 40, orchestrator="c" * 40, run="123",
                                    candidate=self.root / "candidate", prepared=self.root / "prepared",
                                    bridge=self.root / "bridge.dex")
        self.args.candidate.mkdir()
        self.args.prepared.mkdir()
        self.args.bridge.write_bytes(b"dex\nbridge")
        (self.args.candidate / "candidate.json").write_text(json.dumps(candidate.provenance(self.args)))
        payload = {name: (self.args.bridge.read_bytes() if name == "classes7.dex" else name.encode())
                   for name in candidate.CHANGED}
        payload["classes.dex"] = b"unchanged legacy hooks"
        with zipfile.ZipFile(self.args.prepared / "Music-Natro7-UNSIGNED.apk", "w") as out:
            for name, data in payload.items():
                out.writestr(name, data)
        self.report = dict(previous_sha256=candidate.BASELINE, versionCode=24026528,
                           versionName=candidate.VERSION, nativeBodyRestorationVerified=True,
                           legacyHooksUnchanged=True, bridgeAbiVerified=True, coldStartPolicyRestorationVerified=True,
                           changed={name: hashlib.sha256(payload[name]).hexdigest() for name in candidate.CHANGED})
        self.save_report()

    def save_report(self):
        (self.args.prepared / "payload-report.json").write_text(json.dumps(self.report))

    def stage(self):
        with contextlib.redirect_stdout(io.StringIO()):
            candidate.stage(self.args)

    def test_staged_files_are_byte_exact_and_bound_to_ci(self):
        self.stage()
        record = json.loads((self.args.candidate / "music-candidate.json").read_text())
        for key, value in candidate.provenance(self.args).items():
            self.assertEqual(record[key], value)
        self.assertEqual(record["unsignedSha256"], candidate.sha256(self.args.candidate / record["unsignedApk"]))
        self.assertEqual(record["dexSha256"], candidate.sha256(self.args.candidate / "music-classes7.dex"))
        self.assertEqual(record["payloadReportSha256"], candidate.sha256(self.args.candidate / "music-payload-report.json"))

    def test_wrong_ci_is_rejected_before_copy(self):
        self.args.orchestrator = "d" * 40
        with self.assertRaisesRegex(ValueError, "provenance"):
            self.stage()
        self.assertEqual([p.name for p in self.args.candidate.iterdir()], ["candidate.json"])

    def test_false_restoration_evidence_is_rejected(self):
        self.report["nativeBodyRestorationVerified"] = False
        self.save_report()
        with self.assertRaisesRegex(ValueError, "boundary evidence"):
            self.stage()

    def test_missing_cold_start_restoration_evidence_is_rejected(self):
        del self.report["coldStartPolicyRestorationVerified"]
        self.save_report()
        with self.assertRaisesRegex(ValueError, "boundary evidence"):
            self.stage()

    def test_install_over_apk_is_not_accepted_as_packaging_baseline(self):
        self.report["previous_sha256"] = candidate.PREVIOUS
        self.save_report()
        with self.assertRaisesRegex(ValueError, "boundary evidence"):
            self.stage()

    def test_changed_native_payload_is_rejected(self):
        self.report["changed"]["classes5.dex"] = "0" * 64
        self.save_report()
        with self.assertRaisesRegex(ValueError, "differs from its boundary report"):
            self.stage()

    def test_missing_bridge_abi_evidence_is_rejected(self):
        del self.report["bridgeAbiVerified"]
        self.save_report()
        with self.assertRaisesRegex(ValueError, "boundary evidence"):
            self.stage()

    def test_other_bridge_is_rejected(self):
        self.args.bridge.write_bytes(b"dex\nother build")
        with self.assertRaisesRegex(ValueError, "bridge differs"):
            self.stage()

    def test_existing_output_is_not_overwritten_or_partially_staged(self):
        existing = self.args.candidate / "music-classes7.dex"
        existing.write_bytes(b"existing")
        with self.assertRaisesRegex(ValueError, "already staged"):
            self.stage()
        self.assertEqual(existing.read_bytes(), b"existing")
        self.assertFalse((self.args.candidate / (candidate.NAME + "-unsigned.apk")).exists())


if __name__ == "__main__":
    unittest.main()
