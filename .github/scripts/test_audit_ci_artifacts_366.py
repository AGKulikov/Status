"""Small mutation checks for the independent CI evidence reader."""
import hashlib
from pathlib import Path
import tempfile
import unittest
import xml.etree.ElementTree as ET
import zipfile

from audit_ci_artifacts_366 import audit_archive, audit_tests


class AuditTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)

    def xml(self):
        directory = self.root / "test-results"
        directory.mkdir()
        suite = ET.Element("testsuite", name="test.Suite", tests="1900", failures="0", errors="0", skipped="0")
        for index in range(1900):
            ET.SubElement(suite, "testcase", classname="test.Suite", name=f"test_{index}")
        return suite, directory / "TEST-test.Suite.xml"

    def test_case_level_evidence_passes(self):
        suite, path = self.xml()
        ET.ElementTree(suite).write(path)
        counts, suites, hashes = audit_tests(self.root)
        self.assertEqual(1900, counts["tests"])
        self.assertEqual(1, len(suites))
        self.assertEqual(hashlib.sha256(path.read_bytes()).hexdigest(), hashes[path.name])

    def test_false_passing_suite_is_rejected(self):
        suite, path = self.xml()
        ET.SubElement(suite[0], "failure")
        ET.ElementTree(suite).write(path)
        with self.assertRaisesRegex(ValueError, "counters"):
            audit_tests(self.root)

    def test_skips_are_rejected(self):
        suite, path = self.xml()
        ET.SubElement(suite[0], "skipped")
        suite.set("skipped", "1")
        ET.ElementTree(suite).write(path)
        with self.assertRaisesRegex(ValueError, "without skips"):
            audit_tests(self.root)

    def test_duplicate_case_is_rejected(self):
        suite, path = self.xml()
        suite[1].set("name", "test_0")
        ET.ElementTree(suite).write(path)
        with self.assertRaisesRegex(ValueError, "Duplicate Android test case"):
            audit_tests(self.root)

    def test_duplicate_suite_is_rejected(self):
        suite, path = self.xml()
        ET.ElementTree(suite).write(path)
        ET.ElementTree(suite).write(path.with_name("TEST-other.xml"))
        with self.assertRaisesRegex(ValueError, "duplicate Android suite"):
            audit_tests(self.root)

    def archive(self, entry="evidence.json"):
        path = self.root / "artifact.zip"
        extracted = self.root / "extracted"
        extracted.mkdir()
        (extracted / "evidence.json").write_bytes(b"verified evidence")
        with zipfile.ZipFile(path, "w") as archive:
            archive.writestr(entry, b"verified evidence")
        metadata = dict(id=1, name="artifact", expired=False, workflow_run=dict(id=123),
                        digest="sha256:" + hashlib.sha256(path.read_bytes()).hexdigest(),
                        size_in_bytes=path.stat().st_size)
        return path, extracted, metadata

    def test_archive_and_extracted_bytes_pass(self):
        path, extracted, metadata = self.archive()
        self.assertEqual(1, audit_archive(path, extracted, metadata, 123)["extractedEntries"])

    def test_wrong_archive_digest_is_rejected(self):
        path, extracted, metadata = self.archive()
        metadata["digest"] = "sha256:" + "0" * 64
        with self.assertRaisesRegex(ValueError, "digest mismatch"):
            audit_archive(path, extracted, metadata, 123)

    def test_changed_extracted_file_is_rejected(self):
        path, extracted, metadata = self.archive()
        (extracted / "evidence.json").write_bytes(b"different")
        with self.assertRaisesRegex(ValueError, "Extracted bytes differ"):
            audit_archive(path, extracted, metadata, 123)

    def test_other_run_is_rejected(self):
        path, extracted, metadata = self.archive()
        with self.assertRaisesRegex(ValueError, "another run"):
            audit_archive(path, extracted, metadata, 124)

    def test_path_traversal_is_rejected(self):
        path, extracted, metadata = self.archive("../evidence.json")
        with self.assertRaisesRegex(ValueError, "Extracted file set differs|Unsafe artifact path"):
            audit_archive(path, extracted, metadata, 123)

    def test_extra_extracted_file_is_rejected(self):
        path, extracted, metadata = self.archive()
        (extracted / "extra-tool").write_bytes(b"unexpected")
        with self.assertRaisesRegex(ValueError, "Extracted file set differs"):
            audit_archive(path, extracted, metadata, 123)


if __name__ == "__main__":
    unittest.main()
