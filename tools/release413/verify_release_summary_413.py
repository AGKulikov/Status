"""Verify offline signatures and test evidence for 4.1.3 over the public 4.1.2 pair."""
import argparse
import hashlib
import json
from pathlib import Path
import sys
from xml.etree import ElementTree as ET
from verify_tests import REQUIRED_REGRESSION_TESTS as CI_TESTS, NEW_ANDROID_TESTS, prior

# Two routes exercise both historical and current gates. Count each test only once.
REQUIRED_REGRESSION_TESTS = tuple(dict.fromkeys(CI_TESTS))

COUNTS, CERT, PAIR_CHECKS = prior.COUNTS, prior.CERT, prior.PAIR_CHECKS
require, read = prior.require, prior.read
renewal_evidence, verify_summary = prior.renewal_evidence, prior.verify_summary
RENEWAL_FILES, RENEWAL_CHECKS = prior.RENEWAL_FILES, prior.RENEWAL_CHECKS
REQUIRED_ANDROID_TESTS = tuple(dict.fromkeys(prior.REQUIRED_ANDROID_TESTS + tuple(
    ("dezz.status.widget." + cls, method) for cls, method in NEW_ANDROID_TESTS
)))


def check_android(results):
    android = dict.fromkeys(COUNTS, 0)
    suites = {}
    passed_android = set()
    for path in results.glob("TEST-*.xml"):
        suite = ET.parse(path).getroot()
        counts = {key: int(suite.attrib[key]) for key in COUNTS}
        cases = suite.findall("testcase")
        require(suite.tag == "testsuite" and counts["tests"] == len(cases)
                and not any(counts[key] for key in COUNTS[1:]), "Inconsistent test suite: " + path.name)
        for case in cases:
            require(not any(case.find(name) is not None for name in ("error", "failure", "skipped")),
                    "Non-passing Android case: " + path.name)
            passed_android.add((case.get("classname"), case.get("name", "").split("[", 1)[0]))
        require(suite.attrib["name"] not in suites, "Duplicate test suite")
        suites[suite.attrib["name"]] = counts
        for key in COUNTS:
            android[key] += counts[key]
    missing = set(REQUIRED_ANDROID_TESTS) - passed_android
    require(not missing, "Missing required Android regression evidence: " + str(sorted(missing)))
    require(android["tests"] >= 3521, "Incomplete Android suite")
    require(not any(android[key] for key in COUNTS[1:]), "Android failure or skipped case")
    return android, suites


def sha256(path):
    with path.open("rb") as stream:
        digest = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
        return digest.hexdigest()


def expected_summary(candidate_dir, release_dir, source, tree, orchestrator, run):
    candidate = read(candidate_dir / "candidate.json")
    nav_candidate = read(candidate_dir / "navigator-candidate.json")
    natro = read(release_dir / "release-report.json")
    navigator = read(release_dir / "navigator-release-report.json")
    provenance = dict(sourceCommit=source, sourceTree=tree, ciRunId=str(run))
    for record in (candidate, nav_candidate, natro, navigator):
        require(all(record.get(key) == value for key, value in provenance.items()), "Wrong summary source/run")
    require(candidate.get("orchestratorCommit") == natro.get("orchestratorCommit") == orchestrator,
            "Wrong build orchestration")
    for staged, signed in ((candidate, natro), (nav_candidate, navigator)):
        require(all(k in signed and signed[k] == value for k, value in staged.items()),
                "Signed report differs from the staged candidate")
    require(candidate.get("package") == natro.get("previous", {}).get("package") == "ru.natro.statuswidget"
            and candidate.get("versionName") == "4.1.3" and candidate.get("versionCode") == 208021446,
            "Wrong Natro candidate or previous package")
    require(nav_candidate.get("package") == "ru.yandex.yandexnavi"
            and nav_candidate.get("pairVersion") == "4.1.3"
            and nav_candidate.get("unsignedFile") == "Navigator-30.3.0-Natro-4.1.3-unsigned.apk"
            and "stagingReference" not in navigator and "stagingReference" not in nav_candidate,
            "Wrong Navigator candidate or unexpected alternate staging reference")
    require(nav_candidate.get("packagingBaseline") == dict(
            versionName="30.3.0 Natro 3.5.8", versionCode=739564639,
            sha256="364e1cd52edf67cf1a735cc589ecfe54db80cccfd8f7a3858485ea489a1ad778"),
            "Wrong Navigator packaging baseline")
    android, suites = check_android(candidate_dir / "test-results")
    require(android == candidate["unitTests"] == natro["unitTests"] and android["tests"] > 0
            and not any(android[key] for key in COUNTS[1:]), "Wrong Android test evidence")
    python_path = candidate_dir / "python-test-result.json"
    python = read(python_path)
    require(all(python.get(key) == value for key, value in provenance.items())
            and python.get("orchestratorCommit") == orchestrator, "Wrong Python provenance")
    renewal = python.get("renewal")
    require(isinstance(renewal, dict), "Missing renewal evidence")
    for apk in (candidate_dir / "Natro-4.1.3-unsigned.apk", release_dir / "Natro-4.1.3-signed.apk"):
        require(renewal == renewal_evidence(apk, renewal.get("passedChecks")),
                "Renewal evidence does not match packaged files")
    python_counts = {key: python[key] for key in COUNTS}
    require(all(type(value) is int and value >= 0 for value in python_counts.values())
            and python_counts["tests"] >= 831 and not any(python_counts[key] for key in COUNTS[1:]),
            "Python tests did not all pass")
    passed = python.get("passedTestIds")
    require(isinstance(passed, list) and all(isinstance(item, str) for item in passed)
            and len(set(passed)) == len(passed) == python_counts["tests"]
            and set(REQUIRED_REGRESSION_TESTS).issubset(passed),
            "Missing navigation or ANCS regression or incomplete Python test identities")
    require((natro["versionName"], natro["versionCode"], natro["signedApk"]) ==
            ("4.1.3", 208021446, "Natro-4.1.3-signed.apk"), "Wrong Natro version")
    require((navigator["versionName"], navigator["versionCode"], navigator["apk"]) ==
            ("30.3.0 Natro 4.1.3", 739564690, "Navigator-30.3.0-Natro-4.1.3-signed.apk"),
            "Wrong Navigator version")
    require(natro["certificateSha256"] == navigator["certificateSha256"] == CERT, "Wrong stable signer")
    require(natro["previous"]["versionName"] == "4.1.2"
            and navigator["previousVersionName"] == "30.3.0 Natro 4.1.2", "Wrong install-over target")
    require(natro["previous"]["versionCode"] == 208021445
            and natro["previous"]["sha256"] == "8c4ea2304e754fb00c2821d4311fe1127b15dacd34a09cb698d1138c8e8482ca"
            and navigator["previousVersionCode"] == 739564689
            and navigator["previousSha256"] == "a444bdd7b483b5918d94691c71aa03d4cf21734399ee84b7a00dfb33e7845c38",
            "Wrong pinned previous APKs")
    require(candidate.get("helperChanged") is False and natro.get("helperChanged") is False
            and candidate.get("standalone") is True, "Wrong release composition")
    required_pair = dict(pairRequired=True, versionName="30.3.0 Natro 4.1.3", versionCode=739564690)
    require(candidate.get("navigator") == natro.get("navigator") == required_pair
            and natro.get("navigatorPairRequired") is True, "Missing explicit required Navigator pair")
    require(natro.get("physicalKx11Verification") == navigator.get("physicalKx11Verification") == "pending",
            "Physical verification cannot be inferred from CI")
    for report in (natro, navigator):
        require(all(report.get(key) is True for key in
                    ("signatureV2", "signatureV3", "zipalign16KiB", "installOverMetadataVerified")),
                "Missing signature, alignment or install-over evidence")
    require(natro.get("signerCount") == 1 and navigator.get("exactApi28") is True,
            "Missing single-signer/API28 evidence")
    for path, expected_sha in (
            (candidate_dir / "Natro-4.1.3-unsigned.apk", candidate["unsignedSha256"]),
            (candidate_dir / nav_candidate["unsignedFile"], nav_candidate["unsignedSha256"]),
            (release_dir / natro["signedApk"], natro["signedSha256"]),
            (release_dir / navigator["apk"], navigator["sha256"])):
        require(sha256(path) == expected_sha, "APK evidence does not match " + path.name)
    pair_proofs = []
    for directory, natro_sha, navigator_sha in (
            (candidate_dir, candidate.get("unsignedSha256"), navigator.get("unsignedSha256")),
            (release_dir, natro["signedSha256"], navigator["sha256"])):
        path = directory / "map-protected-pair-verification.json"
        pair = read(path)
        require(pair.get("schema") == 1 and pair.get("capabilityBit") == 17
                and pair.get("capabilityValue") == 131072 and pair.get("message") == 23,
                "Wrong protected-area IPC version")
        require(natro_sha and navigator_sha and pair.get("natroSha256") == natro_sha
                and pair.get("navigatorSha256") == navigator_sha, "Wrong protected-area APK pair")
        require(all(pair.get("checks", {}).get(key) is True for key in PAIR_CHECKS)
                and isinstance(pair.get("verifiedPaths"), list) and pair["verifiedPaths"]
                and pair.get("physicalKx11Verification") == "pending", "Incomplete actual DEX pair evidence")
        pair_proofs.append((pair, hashlib.sha256(path.read_bytes()).hexdigest()))
    require(pair_proofs[0][0]["verifiedPaths"] == pair_proofs[1][0]["verifiedPaths"],
            "Protected-area call paths differ after signing")
    result = dict(sourceCommit=source, sourceTree=tree, orchestratorCommit=orchestrator,
                  buildRunId=int(run), buildRunUrl=f"https://github.com/AGKulikov/Status/actions/runs/{run}",
                  androidTests=android, pythonTests=python_counts,
                  pythonEvidenceSha256=hashlib.sha256(python_path.read_bytes()).hexdigest(),
                  releaseApks=[natro["signedApk"], navigator["apk"]],
                  natroSignedSha256=natro["signedSha256"], navigatorSignedSha256=navigator["sha256"],
                  stableSigner=CERT, renewal=renewal, helperChanged=False, navigatorChanged=True,
                  releaseComposition="Natro and Navigator", navigatorPairRequired=True,
                  requiredNavigatorVersion="30.3.0 Natro 4.1.3", musicVersion=8, musicChanged=False, natroBuildStagedIndependently=True,
                  installOverNatroVersion="4.1.2", installOverNavigatorVersion="30.3.0 Natro 4.1.2",
                  protectedAreasIpc=dict(capabilityBit=17, capabilityValue=131072, message=23,
                      actualDexPairVerified=True, unsignedEvidenceSha256=pair_proofs[0][1],
                      signedEvidenceSha256=pair_proofs[1][1]),
                  physicalKx11Verification="pending")
    return result, suites


def main():
    if len(sys.argv) == 3 and sys.argv[1] == "--check-android":
        print(check_android(Path(sys.argv[2]))[0])
        return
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
