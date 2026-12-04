"""Bind the public 3.6.9 summary to the already verified release and CI evidence."""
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
    music = read(release_dir / "music-release-report.json")
    music_candidate = read(candidate_dir / "music-candidate.json")
    provenance = dict(sourceCommit=source, sourceTree=tree, ciRunId=str(run))
    for record in (candidate, natro, navigator):
        require(all(record.get(key) == value for key, value in provenance.items()), "Wrong summary source/run")
    require(all(music_candidate.get(key) == value for key, value in provenance.items())
            and music_candidate.get("orchestratorCommit") == orchestrator, "Wrong Music candidate provenance")
    require(music.get("sourceCommit") == source and music.get("sourceTree") == tree
            and str(music.get("ciRunId", music.get("ciRun"))) == str(run), "Wrong Music report provenance")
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
            ("3.6.9", 208021402, "Natro-3.6.9-signed.apk"), "Wrong Natro version")
    require((navigator["versionName"], navigator["versionCode"], navigator["apk"]) ==
            ("30.3.0 Natro 3.6.9", 739564646, "Navigator-30.3.0-Natro-3.6.9-signed.apk"),
            "Wrong Navigator version")
    require(natro["certificateSha256"] == navigator["certificateSha256"] == CERT, "Wrong stable signer")
    require(natro["previous"]["versionName"] == "3.6.8"
            and navigator["previousVersionName"] == "30.3.0 Natro 3.6.8", "Wrong install-over target")
    require(natro["previous"]["versionCode"] == 208021401
            and natro["previous"]["sha256"] == "f8499dde3c08e5196d784f1e540df3b0d266d48428d1aa688782f8c626376a74"
            and navigator["previousVersionCode"] == 739564645
            and navigator["previousSha256"] == "0ead073b18c8b8933f4eda763e21000213ff88923ee1724a59d9f19b803dc131",
            "Wrong pinned previous APKs")
    require(candidate.get("helperChanged") is False and natro.get("helperChanged") is False
            and candidate.get("standalone") is True, "Wrong release composition")
    require(natro.get("physicalKx11Verification") == navigator.get("physicalKx11Verification") == "pending",
            "Physical verification cannot be inferred from CI")
    require((music.get("versionName"), music.get("versionCode"), music.get("apk")) ==
            ("2026.10.2 #169gpr Natro 7", 24026528, "Yandex-Music-2026.10.2-Natro-7-signed.apk"), "Wrong Music version")
    require(music.get("previousVersionCode") == 24026527
            and music.get("previousSha256") == "096cae691184f40d1ac8826c9718bbbdfcfd5e39d66d3610c48da8f24c613519"
            and music.get("packagingBaselineSha256") == "0498083df0b1bafee4e4c13c155daa140110a47f00115849c8b00149344d7813"
            and music.get("certificateSha256") == CERT, "Wrong Music install-over/signer")
    require(music.get("nativeBodyRestorationVerified") is True
            and music.get("coldStartPolicyRestorationVerified") is True
            and music.get("bridgeAbiVerified") is True
            and music.get("installOverNatro6MetadataVerified") is True
            and music.get("manifestSemanticsOnlyVersionChanged") is True
            and music.get("physicalKx11Verification") == "pending", "Wrong Music boundary/FIELD evidence")
    result = dict(sourceCommit=source, sourceTree=tree, orchestratorCommit=orchestrator,
                  buildRunId=int(run), buildRunUrl=f"https://github.com/AGKulikov/Status/actions/runs/{run}",
                  androidTests=android, pythonTests=python_counts,
                  pythonEvidenceSha256=hashlib.sha256(python_path.read_bytes()).hexdigest(),
                  releaseApks=[natro["signedApk"], navigator["apk"], music["apk"]],
                  natroSignedSha256=natro["signedSha256"], navigatorSignedSha256=navigator["sha256"], musicSignedSha256=music["sha256"],
                  stableSigner=CERT, helperVersion=71, helperChanged=False, navigatorChanged=True,
                  releaseComposition="Natro, Navigator and Music", musicVersion=7, musicChanged=True, installOverMusicVersion=6, natroBuildStagedIndependently=True,
                  installOverNatroVersion="3.6.8", installOverNavigatorVersion="30.3.0 Natro 3.6.8",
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
