"""4.0.1 evidence gates. Keep 4.0.0's regression inventory and add HOME and settings."""

import argparse
import hashlib
import json
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / 'release400/template/.github/scripts'))
import verify_release_summary_400 as prior

COUNTS, CERT, PAIR_CHECKS = prior.COUNTS, prior.CERT, prior.PAIR_CHECKS
require, read = prior.require, prior.read
renewal_evidence, verify_summary = prior.renewal_evidence, prior.verify_summary
RENEWAL_FILES, RENEWAL_CHECKS = prior.RENEWAL_FILES, prior.RENEWAL_CHECKS

REQUIRED_REGRESSION_TESTS = prior.REQUIRED_REGRESSION_TESTS + (
    "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_401_requires_current_bridge_and_signed_400_for_install",
    "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_401_ci_reference_cannot_replace_offline_predecessor",
    "test_settings_reference.SettingsReferenceTest.test_check_is_read_only_and_regeneration_repairs_stale_reference",
    "test_settings_search.SettingsSearchTest.test_unique_fields_and_allowlisted_routes",
    "test_settings_search.SettingsSearchTest.test_driver_top_bar_has_one_search_destination",
)
REQUIRED_ANDROID_TESTS = prior.REQUIRED_ANDROID_TESTS + (
    ("dezz.status.widget.backup.BackupDefaultsMigrationTest",
     "restores400AndOlderDefaultsOn401WithoutMutatingRejectedSnapshots"),
    ("dezz.status.widget.settings.SettingsHubLayoutRegressionTest",
     "compactMenuUsesOneFullWidthListAndBackReturnsToAllCategories"),
    ("dezz.status.widget.settings.SettingsHubLayoutRegressionTest",
     "searchReturnsToSectionAndUsesOnlyOneVisibleBack"),
    ("dezz.status.widget.settings.SettingsDestinationCatalogTest",
     "tenSectionsKeepOldDeepLinksAndMoveOwnership"),
    ("dezz.status.widget.settings.SettingsDestinationCatalogTest",
     "everyEditorHasOneTitleOneRouteAndSearchFindsThatRouteFirst"),
    ("dezz.status.widget.launcher.HomeTopBarPolicyTest", "onlyCentralHomeAndItsFocusedNavigatorHideTheRow"),
    ("dezz.status.widget.launcher.HomeTopBarPolicyTest", "topOnlyDoesNotHideNavigation"),
    ("dezz.status.widget.launcher.HomeTopBarPolicyTest", "hiddenStatusDoesNotReserveSpaceOrDisplaceClimate"),
    ("ru.natro.navigation.HomeTopBarPolicyTest", "disabledByDefaultAndConfigurationChangesAreObservable"),
    ("ru.natro.navigation.HomeTopBarPolicyTest", "onlyFreshFocusedDriverWindowCanHideStatus"),
    ("ru.natro.navigation.HomeTopBarPolicyTest", "hideAndRestorePreserveNavigationAndWindowFlags"),
    ("ru.natro.navigation.HomeTopBarPolicyTest", "renewalsCoalesceAndLateRepliesCannotRehideOnBlurOrReturn"),
    ("ru.natro.navigation.HomeTopBarPolicyTest", "longFullscreenSessionReportsNoPermissionUntilFreshFloatingGrant"),
    ("dezz.status.widget.DriverHomeWindowTest", "focusNeedsOptInAndDriverHome"),
    ("dezz.status.widget.DriverHomeWindowTest", "windowAfterHomePauseAndFullScreenRoundTrip"),
    ("dezz.status.widget.DriverHomeWindowTest", "foreignActivityAndDestructionDisarmWindow"),
    ("dezz.status.widget.DriverHomeWindowTest", "silentClientCannotLeaveRowHidden"),
    ("dezz.status.widget.settings.LauncherBarPreferenceTest", "cancelledDraftPreservesOldValuesAndAbsentDefault"),
    ("dezz.status.widget.settings.LauncherBarPreferenceTest", "applyReopenAndDisableOnlyOnDriver"),
)


def check_android(results):
    android = dict.fromkeys(COUNTS, 0)
    suites = {}
    passed_android = set()
    for path in results.glob("TEST-*.xml"):
        suite = ET.parse(path).getroot()
        for case in suite.findall("testcase"):
            if not any(case.find(name) is not None for name in ("error", "failure", "skipped")):
                passed_android.add((case.get("classname"), case.get("name", "").split("[", 1)[0]))
        counts = {key: int(suite.attrib.get(key, 0)) for key in COUNTS}
        require(suite.attrib["name"] not in suites, "Duplicate test suite")
        suites[suite.attrib["name"]] = counts
        for key in COUNTS:
            android[key] += counts[key]
    missing = set(REQUIRED_ANDROID_TESTS) - passed_android
    require(not missing, "Missing required Android regression evidence: " + str(sorted(missing)))
    require(not any(android[key] for key in COUNTS[1:]), "Android failure or skipped case")
    return android, suites


def expected_summary(candidate_dir, release_dir, source, tree, orchestrator, run):
    candidate = read(candidate_dir / "candidate.json")
    natro = read(release_dir / "release-report.json")
    navigator = read(release_dir / "navigator-release-report.json")
    provenance = dict(sourceCommit=source, sourceTree=tree, ciRunId=str(run))
    for record in (candidate, natro, navigator):
        require(all(record.get(key) == value for key, value in provenance.items()), "Wrong summary source/run")
    require(candidate.get("orchestratorCommit") == natro.get("orchestratorCommit") == orchestrator,
            "Wrong build orchestration")
    android, suites = check_android(candidate_dir / "test-results")
    require(android == candidate["unitTests"] == natro["unitTests"] and android["tests"] > 0
            and not any(android[key] for key in COUNTS[1:]), "Wrong Android test evidence")
    python_path = candidate_dir / "python-test-result.json"
    python = read(python_path)
    require(all(python.get(key) == value for key, value in provenance.items())
            and python.get("orchestratorCommit") == orchestrator, "Wrong Python provenance")
    renewal = python.get("renewal")
    require(isinstance(renewal, dict), "Missing renewal evidence")
    for apk in (candidate_dir / "Natro-4.0.1-unsigned.apk", release_dir / "Natro-4.0.1-signed.apk"):
        require(renewal == renewal_evidence(apk, renewal.get("passedChecks")),
                "Renewal evidence does not match packaged files")
    python_counts = {key: python[key] for key in COUNTS}
    require(all(type(value) is int and value >= 0 for value in python_counts.values())
            and python_counts["tests"] > 0 and not any(python_counts[key] for key in COUNTS[1:]),
            "Python tests did not all pass")
    passed = python.get("passedTestIds")
    require(isinstance(passed, list) and all(isinstance(item, str) for item in passed)
            and len(set(passed)) == len(passed) == python_counts["tests"]
            and set(REQUIRED_REGRESSION_TESTS).issubset(passed),
            "Missing navigation or ANCS regression or incomplete Python test identities")
    require((natro["versionName"], natro["versionCode"], natro["signedApk"]) ==
            ("4.0.1", 208021434, "Natro-4.0.1-signed.apk"), "Wrong Natro version")
    require((navigator["versionName"], navigator["versionCode"], navigator["apk"]) ==
            ("30.3.0 Natro 4.0.1", 739564678, "Navigator-30.3.0-Natro-4.0.1-signed.apk"),
            "Wrong Navigator version")
    require(natro["certificateSha256"] == navigator["certificateSha256"] == CERT, "Wrong stable signer")
    require(natro["previous"]["versionName"] == "4.0.0"
            and navigator["previousVersionName"] == "30.3.0 Natro 4.0.0", "Wrong install-over target")
    require(natro["previous"]["versionCode"] == 208021433
            and natro["previous"]["sha256"] == "f2e233e8bae8ae0bcb37e4ef0d91423ca0c7120a529e401e88333071d7640057"
            and navigator["previousVersionCode"] == 739564677
            and navigator["previousSha256"] == "f67e59fd1394edd3dc09974e2607c749d702581fa1d51412127cb9615a1314cb",
            "Wrong pinned previous APKs")
    require(candidate.get("helperChanged") is False and natro.get("helperChanged") is False
            and candidate.get("standalone") is True, "Wrong release composition")
    required_pair = dict(pairRequired=True, versionName="30.3.0 Natro 4.0.1", versionCode=739564678)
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
                  requiredNavigatorVersion="30.3.0 Natro 4.0.1", musicVersion=8, musicChanged=False, natroBuildStagedIndependently=True,
                  installOverNatroVersion="4.0.0", installOverNavigatorVersion="30.3.0 Natro 4.0.0",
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
