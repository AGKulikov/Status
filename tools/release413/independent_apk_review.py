#!/usr/bin/env python3
"""Read-only direct verification of the two Natro 4.1.3 APKs by the release reviewer."""
import argparse
from datetime import datetime, timezone
import json
from pathlib import Path
import re
import sys
import tempfile
import zipfile

CERT = "6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75"
# Previous APK digests are pinned to docs/releases/4.1.2/SHA256SUMS.txt.
APPS = [
    ("natro", "Natro-4.1.3", "Natro-4.1.2-signed.apk", "ru.natro.statuswidget", 208021446,
     "4.1.3", "8c4ea2304e754fb00c2821d4311fe1127b15dacd34a09cb698d1138c8e8482ca"),
    ("navigator", "Navigator-30.3.0-Natro-4.1.3", "Navigator-30.3.0-Natro-4.1.2-signed.apk",
     "ru.yandex.yandexnavi", 739564690, "30.3.0 Natro 4.1.3",
     "a444bdd7b483b5918d94691c71aa03d4cf21734399ee84b7a00dfb33e7845c38"),

]

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from release400.independent_apk_review import SERVICE_PERMISSION, command, identity, payload, require, sha
from inspect_dex_declarations import inspect as inspect_dex


def permission_delta(app, previous, current, tree):
    # 4.1.2 already declared and used the signature-only service permission.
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
            "Ldezz/status/widget/RuntimeSnapshotPreferences;": {"openingSettings"},
            "Ldezz/status/widget/RuntimeSnapshotPreferences$PeerWrites;": {
                "delaySeconds", "editorDelaySeconds", "openingSettings"},
            "Ldezz/status/widget/settings/SettingsEditorCatalog;": {"section"},
            "Ldezz/status/widget/settings/GeneratedEditorSections;": {"exact", "lookup0", "lookup31"},
            "Ldezz/status/widget/navigation/MapStartupFrameStats;": {"whiteSummary", "sampleDetails"},
            "Ldezz/status/widget/phone/transport/v2/AndroidCentralRoute$HelperProgress;": {"splitRestoreWait"},
            "Ldezz/status/widget/phone/transport/v2/AncsConnectionAttemptV2;": {
                "yieldToQueuedSuccess", "replacementScan", "preferEnrolledPresence", "scannerFailureDelay"},
            "Ldezz/status/widget/phone/transport/v2/EnrolledConnectionRecoveryV2;": {
                "publicationDisconnected", "takeReplacementRetryCheck", "preferReplacementPresence"},
            "Ldezz/status/widget/launcher/NatroMusicBootstrap$Request;": {"observeStage", "recordTiming"},
            "Ldezz/status/widget/sprut/SprutCloudTransport$Policy;": {
                "confirmAlternate", "mayInspectEarly", "transientWiredDefault", "sameUsableWifi", "latestDefault"},
            "Ldezz/status/widget/launcher/MediaResumeCommand$ExactSession;": {"find"},
            "Ldezz/status/widget/transfer/DriveStore;": {"roots"},
            "Ldezz/status/widget/PhoneConnectorSettingsActivity;": {"refreshBindingSummary", "bindingSummaryResource"},
            "Ldezz/status/widget/phone/transport/v2/android/AndroidCentralTransportV2;": {
                "advanceRoutineStage", "recoverRoutineInvalidHandle", "maybeBoostReplay", "finishReplayBoost"},
            "Ldezz/status/widget/phone/transport/v2/AncsConsumerCoreV2;": {"liveRequestDuringReplay"},
            "Ldezz/status/widget/phone/AncsCatalogWrites;": {"freezeForBackup", "flushBeforeSnapshot"},
            "Ldezz/status/widget/phone/PhoneAppIconStore;": {"queueCatalogUpdate", "observeIncoming"},
            "Ldezz/status/widget/phone/transport/v2/CarRemoteFrameQueueV1;": {
                "catalogAtHead", "pauseRejectedState", "pauseRejectedSync", "containsSyncBoundary", "expirePausedSync", "discardPausedSync"},
            "Ldezz/status/widget/hud/ManeuverCardInsets;": {"key", "normalize", "fit"},
            "Ldezz/status/widget/instrument/InstrumentColdWindowQuery;": {"scanWindows", "conflict", "detail"},
            "Ldezz/status/widget/phone/PhoneStartupWritePolicy;": {"needsSchedule"},
            "Ldezz/status/widget/hud/ManeuverCardAutoSizer;": {"resolve"},
            "Ldezz/status/widget/hud/StockManeuverCardRenderer;": {"textStart", "recordInsets"},
            "Ldezz/status/widget/navigation/ManeuverArtworkEdge;": {"align", "measure"},
            "Ldezz/status/widget/navigation/StockManeuverResources;": {"drawCardStart"},
            "Ldezz/status/widget/launcher/HomeTopBarPolicy;": {"apply", "hideRow"},
            "Ldezz/status/widget/DriverHomeWindow;": {"begin", "geometry", "hidesRow", "report", "visible"},
            "Ldezz/status/widget/LauncherLayoutEditorActivity;": {"acceptSurface"},
            "Ldezz/status/widget/settings/SettingsEditSession;": {"hasOpenParent"},
            "Ldezz/status/widget/instrument/InstrumentWakeRecovery;": {
                "tryFirstWindow", "evidenceTargetAllowed", "reservePreparedRead", "preparedOwner",
                "restoreVehicleWindow", "finishVehicleReturn", "hasVehicleReturn"},
            "Ldezz/status/widget/instrument/InstrumentDisplayLauncher;": {"retainedWindow", "restoreRetained"},
            "Ldezz/status/widget/instrument/InstrumentDisplayLauncher$LaunchHost;": {
                "preparedMode", "recheckPrepared", "submitPanel"},
            "Ldezz/status/widget/instrument/InstrumentPanelLaunchCoordinator;": {
                "requestFirstWindow", "expireFirstPreparation"},
            "Ldezz/status/widget/instrument/InstrumentPresentation;": {
                "acknowledgedBeforeDraw", "confirmedWindow", "drawn", "unacknowledgedReturnWindow"},
            "Ldezz/status/widget/instrument/InstrumentOemController;": {"preparedOwner"},
            "Ldezz/status/widget/phone/transport/v2/ClassicAncsRecoveryPolicy;": {"awaitEnrollment"},
            "Ldezz/status/widget/launcher/MediaAutoResumeWifi;": {"await", "release"},
            "Ldezz/status/widget/launcher/MediaAutoResumeWifi$WifiCallback;": {
                "rearm", "scheduleProbe", "onLost", "changed", "coverLateConnection"},
            "Ldezz/status/widget/navigation/NavigationHudEndpointService;": {"sendWithDiagnosticState", "isMapInitialClear"},
            "Ldezz/status/widget/navigation/MapSurfacePrimer;": {"isInitialClear", "clearInitialBuffer"},
            "Ldezz/status/widget/phone/transport/v2/android/EnrolledScanStatsV2;": {"summary"},
            "Ldezz/status/widget/launcher/MediaResumeCommand$PlayedSession;": {"observe"},
            "Ldezz/status/widget/launcher/NatroMusicBootstrap;": {"preparing"},
            "Ldezz/status/widget/diagnostics/MusicWaveDiagnostics;": {"sampleTiming"},
            "Ldezz/status/widget/diagnostics/DiagnosticJournal$ManeuverGap;": {"validated", "admit"},
            "Ldezz/status/widget/sprut/SprutHubController;": {"checkDnsAfterHintLocked", "deferBoundWifiCheckLocked"},
            "Ldezz/status/widget/navigation/NavigationConfigurationProvider;": {"call"},
            "Ldezz/status/widget/settings/SettingsDestinationCatalog$Group;": {"fromId"},
        }
    else:
        methods = {
            "Lru/natro/navigation/GuidanceRefresh;": {"recordFix", "takeNewFix", "due", "observed"},
            "Lru/natro/navigation/HudMapRenderer;": {"expediteResumedFrame", "requestImmediateLayout"},
            "Lru/natro/navigation/ManeuverDestinationVisibility;": {"prepare"},
            "Lru/natro/navigation/RouteFactoryCard;": {"clearLabels", "selectLabels"},
            "Lru/natro/navigation/HomeTopBarPolicy;": {"hide", "statusUi", "statusFlags", "enteringWindow", "windowFlags"},
            "Lru/natro/navigation/GuidanceTurn;": {"annotations", "select"},
            "Lru/natro/navigation/ManeuverGapReporter;": {"setEnabled", "observe"},
            "Lru/natro/navigation/NavigatorStatePublisher;": {
                "setGapDiagnostics", "readManoeuvre", "probeGuidance", "laneForTurn", "readLaneEvent"},
            "Lru/natro/navigation/LaneReport;": {"observe", "clear"},
            "Lru/natro/navigation/GuidanceDecision;": {"routeLost", "routeFinished", "accept"},
            "Lru/natro/navigation/NavigationPositionPolicy$FixOrder;": {"accept", "reset", "delayed"},
            "Lru/natro/navigation/MapOverlayPlacementCoordinator;": {
                "cursorSideEdge", "visibleTip", "entryAnchorFailure", "approachFailure",
                "inSoftStrip", "attachmentBounds", "attachmentClear", "followingRoomMs",
                "invalidateRoomGeometry", "roomGeometryRevision"},
            "Lru/natro/navigation/MapOverlayPlacementCoordinator$TurnPlan;": {
                "entryFailure", "considerCursorStrip", "preferFollowingRoom",
                "considerSignalCorridor", "repeatFarSide", "needsSignalCorridor"},
            "Lru/natro/navigation/PrimaryTurnPlacemark;": {
                "consumeRoomCheck", "withdrawConflict", "reservationFailure", "consumeFollowingReady",
                "promoteRefresh", "clearRefresh", "upload"},
            "Lru/natro/navigation/NavigationBridgeClient;": {"reportHomeWindow"},
            "Lru/natro/navigation/FloatingWindowController;": {"applyHomeTopBarDecision"},
        }
    # Distinguish the required overloads from signatures already present in older releases.
    signatures = {
        "Ldezz/status/widget/DriverHomeWindow;": ("geometry", "(JJJZZZ)Z"),
        "Ldezz/status/widget/instrument/InstrumentWakeRecovery;": ("tryFirstWindow", "(J)V"),
        "Ldezz/status/widget/instrument/InstrumentPresentation;": ("drawn", "(JJ)V"),
        "Ldezz/status/widget/RuntimeSnapshotPreferences$PeerWrites;": ("delaySeconds", "(ZJ)J"),
        "Lru/natro/navigation/GuidanceRefresh;": ("takeNewFix", "(JD)Z"),
        "Lru/natro/navigation/MapOverlayPlacementCoordinator$TurnPlan;": ("considerCursorStrip", "(Ljava/util/List;)V"),
        "Lru/natro/navigation/GuidanceTurn;": ("select",
            "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/String;ZLjava/util/function/Supplier;"
            "Ljava/util/function/BooleanSupplier;)Lru/natro/navigation/GuidanceTurn$Reading;"),
        "Ldezz/status/widget/instrument/InstrumentPanelLaunchCoordinator;": ("requestFirstWindow",
            "(ILjava/util/function/BooleanSupplier;Ljava/lang/Runnable;Ljava/util/function/BooleanSupplier;"
            "Ljava/util/function/Consumer;)Z"),
        "Ldezz/status/widget/launcher/MediaAutoResumeWifi;": ("release", "(JJZ)Ljava/lang/String;"),
    }
    detached = {"Lru/natro/navigation/GuidanceRefresh;": ("observed", "(JJDZZ)V")}
    markers = {b"home_window_v1", b"hideTopBarsOnHome", b"maneuver_gap_debug", b"map_tip_viewport"}
    if app == "natro":
        markers.update({b"initial_clear_ignored=true", b"enrolled_scan_end", b"paired_preparation_wait",
                        b"bound_wifi_still_usable"})
        markers.update({b"maneuver-insets", b"paired_bootstrap_finished",
                        b"vehicle_return recheck_after_missing_35", b"replacement_waiting_for_le"})
        markers.update({b"launcherHideTopBarsOnHome", b"cold_window interrupted_by_vehicle=true", b"drive_reset_confirmed"})
    else:
        markers.update({b"centre_scan=", b"maneuver-lanes count=", b"prepared_room_ms=", b"sample_to_decision_ms="})
        markers.update({b"v=1;mod=4.1.3;format=3;role=", b"refresh_failed=true"})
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
                missing = methods[owner] - present
                require(not missing, "Missing concrete methods in " + owner + ": " + str(sorted(missing)))
                found[owner] = dict(dex=entry, methods=sorted(methods[owner]))
                for key, required in (("requiredOverload", signatures), ("detachedOverload", detached)):
                    if owner not in required:
                        continue
                    name, signature = required[owner]
                    matches = [m for m in row["methods"] if m["name"] == name
                               and m["signature"] == signature and m.get("code_sha256")]
                    require(len(matches) == 1, "Missing or duplicate overload: " + owner + name + signature)
                    found[owner][key] = name + signature
                if owner.endswith("SettingsDestinationCatalog$Group;"):
                    groups = sorted(f["name"] for f in row["fields"] if f["access"] & 0x4000)
                    require(len(groups) == 10, "Expected ten settings groups")
                    found[owner]["groups"] = groups
    require(not markers, "Missing 4.1.3 DEX markers in " + app + ": " + str(sorted(markers)))
    require(set(found) == set(methods), "Missing 4.1.3 DEX classes: " + str(sorted(set(methods) - set(found))))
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
        candidate = json.loads((args.candidate / (
            "candidate.json" if app == "natro" else "navigator-candidate.json")).read_text())
        require((candidate.get("sourceCommit"), candidate.get("sourceTree"), str(candidate.get("ciRunId")))
                == (args.source, args.tree, args.run), "Candidate provenance mismatch: " + app)
        require((candidate.get("package"), candidate.get("versionCode"), candidate.get("versionName"))
                == (package, code, version), "Candidate identity mismatch: " + app)
        require(candidate.get("unsignedSha256") == sha(unsigned), "CI APK hash mismatch: " + app)
        new_fields, sdk, labels = identity(args.sdk / "aapt", apk)
        old_fields, old_sdk, old_labels = identity(args.sdk / "aapt", previous)
        require((new_fields["name"], int(new_fields["versionCode"]), new_fields["versionName"])
                == (package, code, version), "Wrong APK identity: " + app)
        require((old_fields["name"], int(old_fields["versionCode"]), old_fields["versionName"])
                == (package, code - 1, version.replace("4.1.3", "4.1.2")),
                "Wrong install-over reference: " + app)
        require(sdk == old_sdk, "SDK metadata changed: " + app)
        require(labels and labels == old_labels, "Application labels changed: " + app)
        if app == "natro":
            require("application-label:'Natro'" in labels, "Natro application label differs")
        old_permissions = command(args.sdk / "aapt", "dump", "permissions", previous).splitlines()
        permissions = command(args.sdk / "aapt", "dump", "permissions", apk).splitlines()
        tree = command(args.sdk / "aapt", "dump", "xmltree", apk, "AndroidManifest.xml") if app == "natro" else ""
        added = permission_delta(app, old_permissions, permissions, tree)
        for path in (apk, previous):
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
            require("stagingReference" not in candidate and candidate.get("previousSha256") == old_sha,
                    "Unexpected Navigator staging reference or predecessor")
            before = payload(previous)
            require(before.keys() == current_payload.keys(), "Navigator entry set changed")
            changed = sorted(key for key in before if before[key] != current_payload[key])
            require(changed == ["AndroidManifest.xml", "classes19.dex"], "Navigator native payload changed")
            item["changedFromPrevious"] = changed
        report = json.loads((args.release / ("release-report.json" if app == "natro" else "navigator-release-report.json")).read_text())
        require((report.get("sourceCommit"), report.get("sourceTree"), str(report.get("ciRunId")))
                == (args.source, args.tree, args.run), "Report provenance mismatch")
        require(report.get("signedSha256", report.get("sha256")) == item["sha256"], "Report APK hash mismatch")
        require(report.get("unsignedSha256") == candidate["unsignedSha256"], "Report CI hash mismatch: " + app)
        if app == "natro":
            require(report.get("previous") == dict(package=package, versionName="4.1.2",
                                                   versionCode=code - 1, sha256=old_sha),
                    "Natro must upgrade the exact public 4.1.2 release")
        else:
            require("stagingReference" not in report and report.get("previousSha256") == old_sha,
                    "Navigator must upgrade the exact public 4.1.2 release")
        manifest = json.loads((args.release / (app + "-update.json")).read_text())
        for key in ("package", "versionCode", "versionName", "certificateSha256", "sha256", "size"):
            require(manifest[key] == item[key], "Manifest mismatch: " + app + "/" + key)
        require(manifest.get("schema") == 1 and manifest.get("channel") == "stable",
                "Unexpected update schema or channel: " + app)
        tag = "natro-v4.1.3"
        require(manifest["url"] == "https://github.com/AGKulikov/Status/releases/download/" + tag + "/" + apk.name,
                "Wrong manifest URL: " + app)
        result["apks"].append(item)
        print(app + ": direct APK verification PASS", flush=True)
    with tempfile.TemporaryDirectory(prefix="natro413-direct-pair-") as directory:
        pair = Path(directory) / "pair.json"
        command(sys.executable, Path(__file__).resolve().parents[1] / "verify_map_protected_pair.py",
                "--natro", args.release / "Natro-4.1.3-signed.apk",
                "--navigator", args.release / "Navigator-30.3.0-Natro-4.1.3-signed.apk",
                "--output", pair)
        result["protectedAreasPair"] = json.loads(pair.read_text())
        require(result["protectedAreasPair"] == json.loads(
                (args.release / "map-protected-pair-verification.json").read_text()),
                "Signed IPC pair proof differs from independent DEX review")
    result["physicalKx11Verification"] = "pending"
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n")

if __name__ == "__main__":
    main()
