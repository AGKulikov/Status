#!/usr/bin/env python3
"""Audit downloaded 3.6.6 CI archives and their extracted evidence; never signs or publishes."""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import xml.etree.ElementTree as ET
import zipfile

COUNTS = ("tests", "failures", "errors", "skipped")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def sha(path):
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def audit_archive(path, extracted, artifact, run):
    require(artifact.get("expired") is False, "Artifact expired")
    require(artifact.get("workflow_run", {}).get("id") == run, "Artifact belongs to another run")
    digest = sha(path)
    require(artifact.get("digest") == "sha256:" + digest, "Artifact archive digest mismatch")
    require(artifact.get("size_in_bytes") == path.stat().st_size, "Artifact archive size mismatch")
    with zipfile.ZipFile(path) as archive:
        require(archive.testzip() is None, "Artifact CRC failure")
        names = archive.namelist()
        require(len(names) == len(set(names)), "Duplicate artifact entries")
        expected_files = {entry.filename for entry in archive.infolist() if not entry.is_dir()}
        actual_files = {str(file.relative_to(extracted)) for file in extracted.rglob("*") if file.is_file()}
        require(actual_files == expected_files, "Extracted file set differs from archive")
        for entry in archive.infolist():
            relative = PurePosixPath(entry.filename)
            require(not relative.is_absolute() and ".." not in relative.parts
                    and "\\" not in entry.filename, "Unsafe artifact path")
            if entry.is_dir():
                continue
            file = extracted / entry.filename
            require(file.is_file() and not file.is_symlink(), "Missing or symlinked extracted file")
            require(sha(file) == hashlib.sha256(archive.read(entry)).hexdigest(),
                    "Extracted bytes differ from archive: " + entry.filename)
    return dict(id=artifact["id"], name=artifact["name"], sha256=digest,
                size=path.stat().st_size, extractedEntries=len(names))


def audit_tests(candidate):
    totals = dict.fromkeys(COUNTS, 0)
    suites = {}
    xml_hashes = {}
    for path in sorted((candidate / "test-results").glob("TEST-*.xml")):
        suite = ET.parse(path).getroot()
        name = suite.attrib["name"]
        require(suite.tag == "testsuite" and name not in suites, "Invalid or duplicate Android suite")
        counts = {key: int(suite.attrib.get(key, 0)) for key in COUNTS}
        cases = suite.findall("testcase")
        actual = dict(tests=len(cases), failures=sum(bool(case.findall("failure")) for case in cases),
                      errors=sum(bool(case.findall("error")) for case in cases),
                      skipped=sum(bool(case.findall("skipped")) for case in cases))
        require(counts == actual and all(value >= 0 for value in counts.values()),
                "Android suite counters differ from test cases: " + name)
        require(len({(case.get("classname"), case.get("name")) for case in cases}) == len(cases),
                "Duplicate Android test case: " + name)
        suites[name] = counts
        xml_hashes[path.name] = sha(path)
        for key in COUNTS:
            totals[key] += counts[key]
    require(totals["tests"] >= 1900 and not any(totals[key] for key in COUNTS[1:]),
            "Full Android suite did not pass without skips")
    return totals, suites, xml_hashes


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("run-json", "artifacts-json", "build-input", "candidate-zip", "sdk-zip",
                 "candidate", "sdk", "output"):
        parser.add_argument("--" + name, type=Path, required=True)
    for name in ("source", "tree", "orchestrator"):
        parser.add_argument("--" + name, required=True)
    for name in ("run", "run-number"):
        parser.add_argument("--" + name, type=int, required=True)
    args = parser.parse_args()
    require(all(re.fullmatch(r"[0-9a-f]{40}", value)
                for value in (args.source, args.tree, args.orchestrator)), "Invalid Git identities")
    require(args.run > 0 and args.run_number > 0, "Invalid CI identities")
    workflow = read(args.run_json)
    expected_run = dict(id=args.run, run_number=args.run_number, head_sha=args.orchestrator,
                        event="push", status="completed", conclusion="success",
                        head_branch="ci/natro-3.6.6", path=".github/workflows/build-natro-3.6.6.yml")
    require(all(workflow.get(key) == value for key, value in expected_run.items()), "Wrong CI run")
    require(workflow.get("head_repository", {}).get("full_name") == "AGKulikov/Status", "Wrong repository")
    require(read(args.build_input) == dict(sourceCommit=args.source, sourceTree=args.tree),
            "Build input differs from frozen source")
    artifact_list = read(args.artifacts_json)["artifacts"]
    archives = []
    for kind, path, extracted in (("offline-signing", args.candidate_zip, args.candidate),
                                  ("signing-tools", args.sdk_zip, args.sdk)):
        name = f"Natro-3.6.6-{kind}-{args.run_number}"
        matches = [item for item in artifact_list if item["name"] == name]
        require(len(matches) == 1, "Missing or ambiguous artifact: " + name)
        archives.append(audit_archive(path, extracted, matches[0], args.run))
    candidate = read(args.candidate / "candidate.json")
    provenance = dict(sourceCommit=args.source, sourceTree=args.tree, ciRunId=str(args.run))
    require(all(candidate.get(key) == value for key, value in provenance.items()), "Wrong candidate provenance")
    require(candidate.get("orchestratorCommit") == args.orchestrator and candidate.get("standalone") is True
            and candidate.get("helperChanged") is False, "Wrong candidate composition")
    require((candidate.get("versionName"), candidate.get("versionCode"), candidate.get("package"))
            == ("3.6.6", 208021399, "ru.natro.statuswidget"), "Wrong Natro identity")
    apk = args.candidate / "Natro-3.6.6-unsigned.apk"
    require(sha(apk) == candidate["unsignedSha256"], "Wrong Natro APK")
    with zipfile.ZipFile(apk) as archive:
        revision = archive.read("META-INF/version-control-info.textproto").decode()
        require(re.findall(r'^\s*revision:\s*"([0-9a-f]{40})"\s*$', revision, re.M) == [args.source],
                "APK embedded revision differs from source")
    nav = read(args.candidate / "navigator-candidate.json")
    require(all(nav.get(key) == value for key, value in provenance.items()), "Wrong Navigator provenance")
    require((nav.get("versionName"), nav.get("versionCode"), nav.get("package"), nav.get("pairVersion"))
            == ("30.3.0 Natro 3.6.6", 739564643, "ru.yandex.yandexnavi", "3.6.6"), "Wrong Navigator identity")
    require((nav.get("previousVersionName"), nav.get("previousVersionCode"), nav.get("previousSha256"))
            == ("30.3.0 Natro 3.6.5", 739564642,
                "fe7b6d7777b0d0edc99cd8aded7b22bf303a57f1b00d342685842ae0dd10a99b"),
            "Wrong Navigator install-over target")
    require(nav.get("packagingBaseline") == dict(versionName="30.3.0 Natro 3.5.8", versionCode=739564639,
                sha256="364e1cd52edf67cf1a735cc589ecfe54db80cccfd8f7a3858485ea489a1ad778"),
            "Wrong Navigator packaging baseline")
    require(sha(args.candidate / "Navigator-30.3.0-Natro-3.6.6-unsigned.apk") == nav["unsignedSha256"]
            and sha(args.candidate / "classes19.dex") == nav["ciBridgeSha256"], "Wrong Navigator APK/bridge")
    counts, suites, xml_hashes = audit_tests(args.candidate)
    require(candidate["unitTests"] == counts, "Candidate Android totals differ from XML")
    python_path = args.candidate / "python-test-result.json"
    python = read(python_path)
    require(all(python.get(key) == value for key, value in provenance.items())
            and python.get("orchestratorCommit") == args.orchestrator, "Wrong Python provenance")
    python_counts = {key: python[key] for key in COUNTS}
    require(all(type(value) is int and value >= 0 for value in python_counts.values())
            and python_counts["tests"] > 0 and not any(python_counts[key] for key in COUNTS[1:]),
            "Full Python suite did not pass without skips")
    sdk_hashes = {str(path.relative_to(args.sdk)): sha(path)
                  for path in sorted(args.sdk.rglob("*")) if path.is_file()}
    require({"aapt", "apksigner", "zipalign", "dexdump", "lib/apksigner.jar"} <= sdk_hashes.keys(),
            "Incomplete CI SDK")
    evidence = dict(**provenance, orchestratorCommit=args.orchestrator, buildRunNumber=args.run_number,
                    androidTests=counts, androidSuiteCount=len(suites), pythonTests=python_counts,
                    pythonEvidenceSha256=sha(python_path), suites=suites, xmlSha256=xml_hashes,
                    artifacts=archives, sdkSha256=sdk_hashes, status="PASS",
                    scope="CI archives, extracted bytes, provenance, Android cases/XML and Python receipt; APK signing and FIELD separate")
    with args.output.open("x", encoding="utf-8") as stream:
        stream.write(json.dumps(evidence, indent=2) + "\n")
    print(json.dumps({key: evidence[key] for key in ("status", "androidTests", "androidSuiteCount", "pythonTests")}))


if __name__ == "__main__":
    main()
