#!/usr/bin/env python3
"""Read-only direct verification of the two Natro 4.0.5 APKs by the release reviewer."""
import argparse
from datetime import datetime, timezone
import json
from pathlib import Path
import re
import sys
import tempfile
import zipfile

CERT = "6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75"
APPS = [
    ("natro", "Natro-4.0.5", "Natro-4.0.3-signed.apk", "ru.natro.statuswidget", 208021438,
     "4.0.5", "52a97ac5eb1c261d7f7d319890629b86c6d4032a0c46f070e5fc8e1960696181"),
    ("navigator", "Navigator-30.3.0-Natro-4.0.5", "Navigator-30.3.0-Natro-4.0.3-signed.apk",
     "ru.yandex.yandexnavi", 739564682, "30.3.0 Natro 4.0.5",
     "4528b6fdb1bb270c46ecfdc096a6dc5c9da71b8a959025b6c2b38f78779dddc9"),

]

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from release400.independent_apk_review import SERVICE_PERMISSION, command, identity, payload, require, sha
from inspect_dex_declarations import inspect as inspect_dex


def permission_delta(app, previous, current, tree):
    # 4.0.3 already declared and used the signature-only service permission.
    require(sorted(previous) == sorted(current), "Unexpected permission delta: " + app)
    if app == "natro":
        for row in ("permission: " + SERVICE_PERMISSION, "uses-permission: name='" + SERVICE_PERMISSION + "'",
                    "uses-permission: name='android.permission.CHANGE_WIFI_MULTICAST_STATE'"):
            require(current.count(row) == 1, "Missing or duplicate permission " + row)
        blocks = re.split(r"(?m)^ *E: ", tree)
        declarations = [block for block in blocks if block.startswith("permission (")
                        and 'android:name(0x01010003)="' + SERVICE_PERMISSION + '"' in block]
        require(len(declarations) == 1, "Missing or duplicate service permission declaration")
        levels = re.findall(r"(?m)^ *A: android:protectionLevel\(0x01010009\)=(.*)$", declarations[0])
        require(levels == ["(type 0x11)0x2"], "Service IPC must have signature protection only")
    return []


def feature_evidence(app, path):
    """Check actual DEX declarations separately from the existing map IPC verifier."""
    if app == "natro":
        methods = {
            "Ldezz/status/widget/launcher/MediaResumeCommand$ExactSession;": {"find"},
            "Ldezz/status/widget/transfer/DriveStore;": {"roots"},
            "Ldezz/status/widget/PhoneConnectorSettingsActivity;": {"refreshBindingSummary", "bindingSummaryResource"},
            "Ldezz/status/widget/phone/transport/v2/android/AndroidCentralTransportV2;": {"advanceRoutineStage"},
            "Ldezz/status/widget/hud/ManeuverCardAutoSizer;": {"resolve"},
            "Ldezz/status/widget/launcher/HomeTopBarPolicy;": {"apply", "hideRow"},
            "Ldezz/status/widget/DriverHomeWindow;": {"begin", "hidesRow", "report", "visible"},
            "Ldezz/status/widget/LauncherLayoutEditorActivity;": {"acceptSurface"},
            "Ldezz/status/widget/settings/SettingsEditSession;": {"hasOpenParent"},
            "Ldezz/status/widget/instrument/InstrumentWakeRecovery;": {"evidenceTargetAllowed"},
            "Ldezz/status/widget/phone/transport/v2/ClassicAncsRecoveryPolicy;": {"awaitEnrollment"},
            "Ldezz/status/widget/launcher/MediaAutoResumeWifi;": {"await"},
            "Ldezz/status/widget/sprut/SprutHubController;": {"checkDnsAfterHintLocked"},
            "Ldezz/status/widget/navigation/NavigationConfigurationProvider;": {"call"},
            "Ldezz/status/widget/settings/SettingsDestinationCatalog$Group;": {"fromId"},
        }
    else:
        methods = {
            "Lru/natro/navigation/RouteFactoryCard;": {"clearLabels", "selectLabels"},
            "Lru/natro/navigation/HomeTopBarPolicy;": {"hide", "statusUi", "statusFlags", "enteringWindow", "windowFlags"},
            "Lru/natro/navigation/GuidanceDecision;": {"routeLost", "routeFinished", "accept"},
            "Lru/natro/navigation/NavigationPositionPolicy$FixOrder;": {"accept", "reset", "delayed"},
            "Lru/natro/navigation/MapOverlayPlacementCoordinator;": {"cursorSideEdge"},
            "Lru/natro/navigation/NavigationBridgeClient;": {"reportHomeWindow"},
            "Lru/natro/navigation/FloatingWindowController;": {"applyHomeTopBarDecision"},
        }
    markers = {b"home_window_v1", b"hideTopBarsOnHome"}
    if app == "natro":
        markers.add(b"launcherHideTopBarsOnHome")
    else:
        markers.add(b"v=1;mod=4.0.5;format=3;role=")
    found = {}
    with zipfile.ZipFile(path) as archive:
        for entry in archive.namelist():
            if not re.fullmatch(r"classes[0-9]*\.dex", entry) or (app == "navigator" and entry != "classes19.dex"):
                continue
            data = archive.read(entry)
            markers = {m for m in markers if m not in data}
            for row in inspect_dex(data, methods):
                owner = row["class"]
                require(owner not in found, "Duplicate class " + owner)
                present = {m["name"] for m in row["methods"] if m.get("code_sha256")}
                require(methods[owner] <= present, "Missing concrete methods in " + owner)
                found[owner] = dict(dex=entry, methods=sorted(methods[owner]))
                if owner.endswith("SettingsDestinationCatalog$Group;"):
                    groups = sorted(f["name"] for f in row["fields"] if f["access"] & 0x4000)
                    require(len(groups) == 10, "Expected ten settings groups")
                    found[owner]["groups"] = groups
    require(not markers and set(found) == set(methods), "Missing 4.0.5 DEX evidence: " + app)
    return found


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("sdk", "release", "candidate", "references", "output"):
        parser.add_argument("--" + name, type=Path, required=True)
    for name in ("source", "tree", "run"):
        parser.add_argument("--" + name, required=True)
    args = parser.parse_args()
    require(all(re.fullmatch(r"[0-9a-f]{40}", value) for value in (args.source, args.tree))
            and re.fullmatch(r"[1-9][0-9]*", args.run), "Invalid provenance")
    result = {"sourceCommit": args.source, "sourceTree": args.tree, "ciRunId": args.run,
              "checkedAtUtc": datetime.now(timezone.utc).isoformat(),
              "method": "Independent direct tool invocation, pinned previous APKs, CRC/duplicate checks, signed versus CI payload equality, SDK/permission/version checks and actual update manifests",
              "scriptSha256": sha(Path(__file__)), "apks": []}
    for app, stem, old_name, package, code, version, old_sha in APPS:
        apk = args.release / (stem + "-signed.apk")
        unsigned = args.candidate / (stem + "-unsigned.apk")
        previous = args.references / old_name
        require(sha(previous) == old_sha, "Unpinned previous APK: " + app)
        new_fields, sdk, labels = identity(args.sdk / "aapt", apk)
        old_fields, old_sdk, old_labels = identity(args.sdk / "aapt", previous)
        require((new_fields["name"], int(new_fields["versionCode"]), new_fields["versionName"])
                == (package, code, version), "Wrong APK identity: " + app)
        require((old_fields["name"], int(old_fields["versionCode"]), old_fields["versionName"])
                == (package, code - 2, version.replace("4.0.5", "4.0.3")),
                "Wrong install-over reference: " + app)
        require(sdk == old_sdk, "SDK metadata changed: " + app)
        require(labels and labels == old_labels, "Application labels changed: " + app)
        if app == "natro":
            require("application-label:'Natro'" in labels, "Natro application label differs")
        old_permissions = command(args.sdk / "aapt", "dump", "permissions", previous).splitlines()
        permissions = command(args.sdk / "aapt", "dump", "permissions", apk).splitlines()
        tree = command(args.sdk / "aapt", "dump", "xmltree", apk, "AndroidManifest.xml") if app == "natro" else ""
        added = permission_delta(app, old_permissions, permissions, tree)
        pins = json.loads(Path(__file__).with_name("inputs.json").read_text())
        manual = pins["manualNatro" if app == "natro" else "manualNavigator"]
        middle = args.references / manual["filename"]
        require(sha(middle) == manual["sha256"], "Unpinned 4.0.4 APK: " + app)
        mid_fields, mid_sdk, mid_labels = identity(args.sdk / "aapt", middle)
        require((mid_fields["name"], int(mid_fields["versionCode"]), mid_fields["versionName"])
                == (package, code - 1, version.replace("4.0.5", "4.0.4")),
                "Wrong manual install-over reference: " + app)
        require(sdk == mid_sdk and labels == mid_labels, "SDK or label changed since 4.0.4: " + app)
        permission_delta(app, command(args.sdk / "aapt", "dump", "permissions", middle).splitlines(),
                         permissions, tree)
        for path in (apk, previous, middle):
            common = [args.sdk / "apksigner", "verify", "--verbose", "--print-certs"]
            schemes = command(*common, "--min-sdk-version", "24", path)
            for scheme in ("v2", "v3"):
                require(f"Verified using {scheme} scheme (APK Signature Scheme {scheme}): true" in schemes,
                        "Missing signature scheme: " + scheme)
            exact = command(*common, "--min-sdk-version", "28", "--max-sdk-version", "28", path)
            require("Number of signers: 1" in exact, "Wrong signer count")
            digests = re.findall(r"Signer #\d+ certificate SHA-256 digest: ([0-9a-f]+)", exact)
            require(digests == [CERT], "Wrong signer")
        command(args.sdk / "zipalign", "-c", "-P", "16", "4", apk)
        current_payload = payload(apk)
        require(current_payload == payload(unsigned), "Signed and CI payload differ: " + app)
        item = {"file": apk.name, "sha256": sha(apk), "size": apk.stat().st_size,
                "package": package, "versionCode": code, "versionName": version,
                "certificateSha256": CERT, "signerCount": 1, "signatureV2": True,
                "signatureV3": True, "exactApi28SignatureVerified": True,
                "sdkMetadata": sdk, "sdkMetadataUnchangedFromPrevious": True,
                "applicationLabels": labels, "labelsUnchangedFromPrevious": True,
                "permissionsUnchangedFromPrevious": not added, "addedPermissions": added, "zipalign16KiB": True,
                "ciPayloadEntriesUnchanged": len(current_payload), "previousSha256": old_sha}
        item["manualInstallOver"] = dict(versionName=mid_fields["versionName"], versionCode=code - 1,
                                        sha256=manual["sha256"], sameSigner=True, sdkAndLabelsUnchanged=True)
        item["homeAndSettingsDeclarations"] = feature_evidence(app, apk)
        if app == "natro":
            with zipfile.ZipFile(apk) as archive:
                revision = archive.read("META-INF/version-control-info.textproto").decode()
            require(re.findall(r'^\s*revision:\s*"([0-9a-f]{40})"\s*$', revision, re.M) == [args.source],
                    "APK embedded source revision differs from the published source")
            item["signatureOnlyDeclaredPermissions"] = [SERVICE_PERMISSION]
            item["embeddedGitSourceRevision"] = args.source
            item["renewalPayloadSha256"] = {name: current_payload[name] for name in (
                "lib/arm64-v8a/librenewal.so", "lib/arm64-v8a/libnatroportal.so",
                "assets/renewal/credits.txt")}
            evidence = json.loads((args.candidate / "python-test-result.json").read_text())["renewal"]
            require(item["renewalPayloadSha256"] == evidence["payloadSha256"],
                    "Renewal payload differs from the CI verification")
        if app == "navigator":
            require("stagingReference" not in json.loads((args.candidate / "navigator-candidate.json").read_text()),
                    "Unexpected staging reference")
            before = payload(previous)
            require(before.keys() == current_payload.keys(), "Navigator entry set changed")
            changed = sorted(key for key in before if before[key] != current_payload[key])
            require(changed == ["AndroidManifest.xml", "classes19.dex"], "Navigator native payload changed")
            item["changedFromPrevious"] = changed
            manual_payload = payload(middle)
            require(manual_payload.keys() == current_payload.keys()
                    and sorted(k for k in manual_payload if manual_payload[k] != current_payload[k]) == changed,
                    "Unexpected Navigator changes from 4.0.4")
        report = json.loads((args.release / ("release-report.json" if app == "natro" else "navigator-release-report.json")).read_text())
        require((report.get("sourceCommit"), report.get("sourceTree"), str(report.get("ciRunId")))
                == (args.source, args.tree, args.run), "Report provenance mismatch")
        require(report.get("signedSha256", report.get("sha256")) == item["sha256"], "Report APK hash mismatch")
        if app == "navigator":
            require("stagingReference" not in report and report.get("previousSha256") == old_sha,
                    "Navigator must upgrade the exact public 4.0.3 release")
        manifest = json.loads((args.release / (app + "-update.json")).read_text())
        for key in ("package", "versionCode", "versionName", "certificateSha256", "sha256", "size"):
            require(manifest[key] == item[key], "Manifest mismatch: " + app + "/" + key)
        require(manifest.get("schema") == 1 and manifest.get("channel") == "stable",
                "Unexpected update schema or channel: " + app)
        tag = "natro-v4.0.5"
        require(manifest["url"] == "https://github.com/AGKulikov/Status/releases/download/" + tag + "/" + apk.name,
                "Wrong manifest URL: " + app)
        result["apks"].append(item)
        print(app + ": direct APK verification PASS", flush=True)
    with tempfile.TemporaryDirectory(prefix="natro405-direct-pair-") as directory:
        pair = Path(directory) / "pair.json"
        command(sys.executable, Path(__file__).resolve().parents[1] / "verify_map_protected_pair.py",
                "--natro", args.release / "Natro-4.0.5-signed.apk",
                "--navigator", args.release / "Navigator-30.3.0-Natro-4.0.5-signed.apk",
                "--output", pair)
        result["protectedAreasPair"] = json.loads(pair.read_text())
        require(result["protectedAreasPair"] == json.loads(
                (args.release / "map-protected-pair-verification.json").read_text()),
                "Signed IPC pair proof differs from independent DEX review")
    result["physicalKx11Verification"] = "pending"
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n")

if __name__ == "__main__":
    main()
