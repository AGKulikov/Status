#!/usr/bin/env python3
"""Package and verify the isolated Natro Test physical-iPhone application."""

import argparse
import json
import os
from pathlib import Path, PurePosixPath
import plistlib
import subprocess
import zipfile

from verify_helper71_sidestore import inspect_macho, require, sha256


APP_NAME = "NatroInstallTest.app"
BUNDLE_ID = "ru.natro.installtest"
ROOT = "Payload/" + APP_NAME


def inspect_ipa(path):
    with zipfile.ZipFile(path) as archive:
        require(archive.testzip() is None, "IPA ZIP CRC failed")
        names = archive.namelist()
        require(len(names) == len(set(names)), "Duplicate ZIP entries")
        for name in names:
            parts = PurePosixPath(name).parts
            require(parts and parts[0] == "Payload" and ".." not in parts
                    and not name.startswith("/") and "\\" not in name,
                    "Unexpected ZIP path: " + name)
            require(len(parts) == 1 or parts[1] == APP_NAME,
                    "A second application is not allowed")
        require(not any("PlugIns" in PurePosixPath(n).parts or n.endswith(".appex/")
                        for n in names), "Test app must have no extensions")
        require(not any(n.endswith(".mobileprovision") or n.endswith(".p12")
                        or n.endswith(".p8") for n in names),
                "Unexpected provisioning profile or private key")
        info = plistlib.loads(archive.read(ROOT + "/Info.plist"))
        expected = {
            "CFBundleIdentifier": BUNDLE_ID,
            "CFBundleDisplayName": "Natro Test",
            "CFBundleShortVersionString": "1.0",
            "CFBundleVersion": "1",
            "CFBundleExecutable": "NatroInstallTest",
            "CFBundlePackageType": "APPL",
            "MinimumOSVersion": "15.0",
            "DTPlatformName": "iphoneos",
            "CFBundleSupportedPlatforms": ["iPhoneOS"],
        }
        for key, value in expected.items():
            require(info.get(key) == value, f"{key}: {info.get(key)!r} != {value!r}")
        require(1 in info.get("UIDeviceFamily", []), "iPhone support missing")
        require(not info.get("UIBackgroundModes"), "Unexpected background modes")
        require(not info.get("CFBundleURLTypes"), "Unexpected URL scheme")
        require(not any(k.startswith("NS") and k.endswith("UsageDescription") for k in info),
                "Test application must not request protected-resource permissions")
        executable = ROOT + "/NatroInstallTest"
        require(bool((archive.getinfo(executable).external_attr >> 16) & 0o111),
                "Executable mode missing")
        binary = inspect_macho(archive.read(executable), executable)
        return {
            "status": "PASS", "bundle_id": BUNDLE_ID, "display_name": "Natro Test",
            "version": "1.0", "build": "1", "minimum_ios": "15.0",
            "binary": binary, "zip_crc": "PASS", "entries": len(names),
            "extensions": "ABSENT", "provisioning_profile": "ABSENT",
            "artifact_name": path.name, "artifact_size": path.stat().st_size,
            "artifact_sha256": sha256(path.read_bytes()),
            "apple_authorized_signing": "NOT_PERFORMED",
            "iphone_install_and_button_test": "OPEN",
        }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--app", type=Path)
    parser.add_argument("--ipa", type=Path, required=True)
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    if args.app:
        require(args.app.is_dir() and args.app.name == APP_NAME, "Expected built test app")
        require(args.report is not None, "Packaging requires a report destination")
        args.ipa.parent.mkdir(parents=True, exist_ok=True)
        partial = args.ipa.with_suffix(".ipa.partial")
        with zipfile.ZipFile(partial, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
            archive.writestr("Payload/", b"")
            archive.write(args.app, ROOT)
            for item in sorted(args.app.rglob("*")):
                require(not item.is_symlink(), "Review unexpected app symlink: " + str(item))
                archive.write(item, ROOT + "/" + item.relative_to(args.app).as_posix())
        report = inspect_ipa(partial)
        executable = args.app / "NatroInstallTest"
        require(report["binary"]["sha256"] == sha256(executable.read_bytes()),
                "Packaged executable differs from build output")
        os.replace(partial, args.ipa)
        report["artifact_name"] = args.ipa.name
        git = lambda *options: subprocess.check_output(["git", *options], text=True).strip()
        report.update({
            "source_commit": git("rev-parse", "HEAD"),
            "repository_tree": git("rev-parse", "HEAD^{tree}"),
            "app_source_tree": git("rev-parse", "HEAD:ios/NatroInstallTest"),
            "github_run_id": os.environ.get("GITHUB_RUN_ID"),
            "github_run_attempt": os.environ.get("GITHUB_RUN_ATTEMPT"),
        })
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
        (args.ipa.parent / "SHA256SUMS.txt").write_text(
            f"{report['artifact_sha256']}  {args.ipa.name}\n"
            f"{sha256(args.report.read_bytes())}  {args.report.name}\n")
    else:
        report = inspect_ipa(args.ipa)
    print(json.dumps(report, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
