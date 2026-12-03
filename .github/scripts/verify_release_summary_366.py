"""Bind the public 3.6.6 summary to the already verified release and CI evidence."""
import argparse
import hashlib
import json
from pathlib import Path
import xml.etree.ElementTree as ET

COUNTS = ("tests", "failures", "errors", "skipped")
CERT = "6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def expected_summary(candidate_dir, release_dir, source, tree, orchestrator, run):
    candidate = read(candidate_dir / "candidate.json")
    natro = read(release_dir / "release-report.json")
    navigator = read(release_dir / "navigator-release-report.json")
    provenance = dict(sourceCommit=source, sourceTree=tree, ciRunId=str(run))
    for record in (candidate, natro, navigator):
        require(all(record.get(key) == value for key, value in provenance.items()), "Wrong summary source/run")
    require(candidate.get("orchestratorCommit") == natro.get("orchestratorCommit") == orchestrator,
            "Wrong build orchestration")
    android = dict.fromkeys(COUNTS, 0)
    suites = {}
    for path in (candidate_dir / "test-results").glob("TEST-*.xml"):
        suite = ET.parse(path).getroot()
        counts = {key: int(suite.attrib.get(key, 0)) for key in COUNTS}
        require(suite.attrib["name"] not in suites, "Duplicate test suite")
        suites[suite.attrib["name"]] = counts
        for key in COUNTS:
            android[key] += counts[key]
    require(android == candidate["unitTests"] == natro["unitTests"] and android["tests"] > 0
            and not any(android[key] for key in COUNTS[1:]), "Wrong Android test evidence")
    python_path = candidate_dir / "python-test-result.json"
    python = read(python_path)
    require(all(python.get(key) == value for key, value in provenance.items())
            and python.get("orchestratorCommit") == orchestrator, "Wrong Python provenance")
    python_counts = {key: python[key] for key in COUNTS}
    require(all(type(value) is int and value >= 0 for value in python_counts.values())
            and python_counts["tests"] > 0 and not any(python_counts[key] for key in COUNTS[1:]),
            "Python tests did not all pass")
    require((natro["versionName"], natro["versionCode"], natro["signedApk"]) ==
            ("3.6.6", 208021399, "Natro-3.6.6-signed.apk"), "Wrong Natro version")
    require((navigator["versionName"], navigator["versionCode"], navigator["apk"]) ==
            ("30.3.0 Natro 3.6.6", 739564643, "Navigator-30.3.0-Natro-3.6.6-signed.apk"),
            "Wrong Navigator version")
    require(natro["certificateSha256"] == navigator["certificateSha256"] == CERT, "Wrong stable signer")
    require(natro["previous"]["versionName"] == "3.6.5"
            and navigator["previousVersionName"] == "30.3.0 Natro 3.6.5", "Wrong install-over target")
    require(natro["previous"]["versionCode"] == 208021398
            and natro["previous"]["sha256"] == "4a36b4273af2a3e0d3560eaa664bd1e1c2747b47dbc96c909f2ce41d1536cbd3"
            and navigator["previousVersionCode"] == 739564642
            and navigator["previousSha256"] == "fe7b6d7777b0d0edc99cd8aded7b22bf303a57f1b00d342685842ae0dd10a99b",
            "Wrong pinned previous APKs")
    require(candidate.get("helperChanged") is False and natro.get("helperChanged") is False
            and candidate.get("standalone") is True, "Wrong release composition")
    require(natro.get("physicalKx11Verification") == navigator.get("physicalKx11Verification") == "pending",
            "Physical verification cannot be inferred from CI")
    result = dict(sourceCommit=source, sourceTree=tree, orchestratorCommit=orchestrator,
                  buildRunId=int(run), buildRunUrl=f"https://github.com/AGKulikov/Status/actions/runs/{run}",
                  androidTests=android, pythonTests=python_counts,
                  pythonEvidenceSha256=hashlib.sha256(python_path.read_bytes()).hexdigest(),
                  releaseApks=[natro["signedApk"], navigator["apk"]],
                  natroSignedSha256=natro["signedSha256"], navigatorSignedSha256=navigator["sha256"],
                  stableSigner=CERT, helperVersion=71, helperChanged=False, navigatorChanged=True,
                  releaseComposition="Natro and Navigator", natroBuildStagedIndependently=True,
                  installOverNatroVersion="3.6.5", installOverNavigatorVersion="30.3.0 Natro 3.6.5",
                  physicalKx11Verification="pending")
    return result, suites


def verify_summary(summary, expected, suites):
    for key, value in expected.items():
        require(summary.get(key) == value, "Verification summary mismatch: " + key)
    seen = set()
    for item in summary.get("regressionSuites", []):
        name = item["name"]
        require(name not in seen and name in suites and
                {key: item[key] for key in COUNTS} == suites[name], "Wrong regression suite: " + name)
        seen.add(name)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ("candidate", "release", "summary"):
        parser.add_argument("--" + key, required=True, type=Path)
    for key in ("source", "tree", "orchestrator", "run"):
        parser.add_argument("--" + key, required=True)
    parser.add_argument("--write", action="store_true", help="Create a new summary from actual evidence")
    args = parser.parse_args()
    expected, suites = expected_summary(args.candidate, args.release, args.source, args.tree,
                                       args.orchestrator, args.run)
    if args.write:
        with args.summary.open("x", encoding="utf-8") as stream:
            stream.write(json.dumps(expected, indent=2) + "\n")
    verify_summary(read(args.summary), expected, suites)
    print("Release summary matches verified CI and APK reports")


if __name__ == "__main__":
    main()
