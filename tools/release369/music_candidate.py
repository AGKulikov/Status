#!/usr/bin/env python3
"""Bind Music 7 to the exact CI payload; verify an offline-signed reconstruction."""
import argparse
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile

TOOLS = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(TOOLS))
from sign_natro_candidate import CERT, payload_hashes, run, sha256
from verify_kx11_navigation_pair import verify_signer, verify_zipalign

BASELINE = "0498083df0b1bafee4e4c13c155daa140110a47f00115849c8b00149344d7813"
PREVIOUS = "096cae691184f40d1ac8826c9718bbbdfcfd5e39d66d3610c48da8f24c613519"
NAME = "Yandex-Music-2026.10.2-Natro-7"
VERSION = "2026.10.2 #169gpr Natro 7"
CHANGED = ["AndroidManifest.xml", "classes3.dex", "classes5.dex", "classes6.dex", "classes7.dex"]
CHANGED_FROM_PREVIOUS = ["AndroidManifest.xml", "classes3.dex", "classes7.dex"]


def require(ok, why):
    if not ok:
        raise ValueError(why)


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def provenance(args):
    for value in (args.source, args.tree, args.orchestrator):
        require(re.fullmatch("[0-9a-f]{40}", value), "Invalid provenance SHA")
    require(args.run.isdigit() and int(args.run) > 0, "Invalid CI run")
    return dict(sourceCommit=args.source, sourceTree=args.tree,
                orchestratorCommit=args.orchestrator, ciRunId=args.run)


def stage(args):
    common = provenance(args)
    natro = read(args.candidate / "candidate.json")
    require(all(natro.get(k) == v for k, v in common.items()), "Wrong Natro CI provenance")
    unsigned = args.prepared / "Music-Natro7-UNSIGNED.apk"
    require(unsigned.is_file() and args.bridge.is_file(), "Missing prepared Music input")
    report = args.prepared / "payload-report.json"
    require(report.is_file(), "Missing native restoration evidence")
    evidence = read(report)
    require(evidence.get("previous_sha256") == BASELINE and evidence.get("versionCode") == 24026528
            and evidence.get("versionName") == VERSION and sorted(evidence.get("changed", {})) == CHANGED
            and evidence.get("nativeBodyRestorationVerified") is True
            and evidence.get("coldStartPolicyRestorationVerified") is True
            and evidence.get("legacyHooksUnchanged") is True
            and evidence.get("bridgeAbiVerified") is True, "Wrong prepared Music boundary evidence")
    payload = payload_hashes(unsigned)
    require(all(payload.get(name) == digest for name, digest in evidence["changed"].items()),
            "Prepared Music payload differs from its boundary report")
    require(payload.get("classes7.dex") == sha256(args.bridge), "Music bridge differs from prepared APK")
    metadata = dict(common, package="ru.yandex.music", versionCode=24026528,
                    versionName=VERSION, unsignedApk=NAME + "-unsigned.apk",
                    unsignedSha256=sha256(unsigned), dexSha256=sha256(args.bridge),
                    payloadReportSha256=sha256(report), previousSha256=PREVIOUS,
                    packagingBaselineSha256=BASELINE)
    files = ((unsigned, metadata["unsignedApk"]),
             (args.bridge, "music-classes7.dex"), (report, "music-payload-report.json"))
    for name in [item[1] for item in files] + ["music-candidate.json"]:
        require(not (args.candidate / name).exists(), "Music candidate already staged")
    for src, name in files:
        shutil.copy2(src, args.candidate / name)
    with (args.candidate / "music-candidate.json").open("x", encoding="utf-8") as out:
        out.write(json.dumps(metadata, indent=2) + "\n")
    print("Music 7 candidate bound to exact CI source/run")


def verify(args):
    expected = provenance(args)
    metadata = read(args.candidate / "music-candidate.json")
    require(all(metadata.get(k) == v for k, v in expected.items()), "Wrong Music CI provenance")
    require(metadata.get("package") == "ru.yandex.music" and metadata.get("versionCode") == 24026528
            and metadata.get("versionName") == VERSION and metadata.get("previousSha256") == PREVIOUS
            and metadata.get("packagingBaselineSha256") == BASELINE
            and metadata.get("unsignedApk") == NAME + "-unsigned.apk", "Wrong Music candidate identity")
    unsigned = args.candidate / metadata["unsignedApk"]
    bridge = args.candidate / "music-classes7.dex"
    require(sha256(unsigned) == metadata["unsignedSha256"] and sha256(bridge) == metadata["dexSha256"]
            and sha256(args.candidate / "music-payload-report.json") == metadata["payloadReportSha256"],
            "Music CI artifact changed")
    require(sha256(args.previous) == PREVIOUS, "Unpinned previous Music 6")
    require(sha256(args.baseline) == BASELINE, "Unpinned packaging Music 4")
    signed = args.release / (NAME + "-signed.apk")
    report = read(args.release / "music-release-report.json")
    require(report.get("sourceCommit") == args.source and report.get("sourceTree") == args.tree
            and str(report.get("ciRunId", report.get("ciRun"))) == args.run, "Wrong Music report provenance")
    require(report.get("apk") == signed.name and report.get("sha256") == sha256(signed)
            and report.get("versionCode") == 24026528 and report.get("versionName") == VERSION
            and report.get("previousSha256") == PREVIOUS and report.get("previousVersionCode") == 24026527
            and report.get("packagingBaselineSha256") == BASELINE
            and report.get("certificateSha256") == CERT and report.get("physicalKx11Verification") == "pending",
            "Wrong Music release report")
    require(report.get("nativeBodyRestorationVerified") is True
            and report.get("coldStartPolicyRestorationVerified") is True
            and report.get("bridgeAbiVerified") is True
            and report.get("manifestSemanticsOnlyVersionChanged") is True
            and report.get("installOverNatro6MetadataVerified") is True, "Incomplete Music boundary evidence")
    require(report.get("dexSha256") == metadata["dexSha256"], "Different Music bridge")
    with tempfile.TemporaryDirectory(prefix="music7-verify-") as tmp:
        prepared = Path(tmp) / "payload"
        subprocess.run([sys.executable, str(TOOLS / "prepare_music_provenance.py"),
                        "--previous", str(args.baseline), "--bridge", str(bridge),
                        "--tool-dir", str(args.tool_dir), "--out", str(prepared)], check=True)
        payload = payload_hashes(prepared / "Music-Natro7-UNSIGNED.apk")
        require(payload_hashes(unsigned) == payload_hashes(signed) == payload,
                "Music CI/signed/reproduced payload mismatch")
    before = payload_hashes(args.baseline)
    require(set(before) == set(payload) and sorted(n for n in before if before[n] != payload[n]) == CHANGED,
            "Music payload exceeds verified boundaries")
    previous = payload_hashes(args.previous)
    require(set(previous) == set(payload)
            and sorted(n for n in previous if previous[n] != payload[n]) == CHANGED_FROM_PREVIOUS,
            "Music payload exceeds Music6 update boundaries")
    require(report.get("changedFromPrevious") == CHANGED_FROM_PREVIOUS
            and report.get("changedFromPackagingBaseline") == CHANGED,
            "Music report does not distinguish baseline and installed update boundaries")
    for apk in (args.baseline, args.previous, signed):
        verify_signer(args.sdk / "apksigner", apk, ("v2", "v3"))
        run(args.sdk / "apksigner", "verify", "--min-sdk-version", "28", "--max-sdk-version", "28", apk)
        verify_zipalign(args.sdk / "zipalign", apk)
    old = run(args.sdk / "aapt", "dump", "badging", args.previous).stdout
    new = run(args.sdk / "aapt", "dump", "badging", signed).stdout
    require("versionCode='24026527' versionName='2026.10.2 #169gpr Natro 6'" in old
            and new == old.replace("versionCode='24026527'", "versionCode='24026528'")
            .replace("2026.10.2 #169gpr Natro 6", VERSION), "Music install-over metadata changed")
    with tempfile.TemporaryDirectory(prefix="music7-manifest-") as tmp:
        manifest = Path(tmp) / "music-update.json"
        subprocess.run([sys.executable, str(TOOLS / "create_update_manifest.py"), str(signed),
                        "--app", "music", "--tag", "natro-music-v7", "--apksigner", str(args.sdk / "apksigner"),
                        "--aapt", str(args.sdk / "aapt"), "--output", str(manifest)], check=True)
        require(read(manifest) == read(args.release / "music-update.json"), "Music update manifest mismatch")
    print("Music 7 exact CI payload, native restoration, API28 signer and install-over verified")


def main():
    p = argparse.ArgumentParser(description=__doc__)
    sub = p.add_subparsers(dest="action", required=True)
    for action in ("stage", "verify"):
        q = sub.add_parser(action)
        paths = ["candidate"] + (["prepared", "bridge"] if action == "stage"
                                  else ["previous", "baseline", "release", "sdk", "tool-dir"])
        for name in paths:
            q.add_argument("--" + name, type=Path, required=True)
        for name in ("source", "tree", "orchestrator", "run"):
            q.add_argument("--" + name, required=True)
    args = p.parse_args()
    (stage if args.action == "stage" else verify)(args)


if __name__ == "__main__":
    main()
