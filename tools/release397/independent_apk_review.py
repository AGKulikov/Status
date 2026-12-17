#!/usr/bin/env python3
"""Read-only direct verification of the two Natro 3.9.7 APKs by the release reviewer."""
import argparse
from datetime import datetime, timezone
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import zipfile

CERT = "6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75"
APPS = [
    ("natro", "Natro-3.9.7", "Natro-3.9.5-signed.apk", "ru.natro.statuswidget", 208021430,
     "3.9.7", "ffb46edc24b62150738b229d69bf71fb33a7a7039d74400ac11f10d8f386205e"),
    ("navigator", "Navigator-30.3.0-Natro-3.9.7", "Navigator-30.3.0-Natro-3.9.5-signed.apk",
     "ru.yandex.yandexnavi", 739564674, "30.3.0 Natro 3.9.7",
     "82f36d1ff51b6e76364133664dd207305cadfcb76596416e682b9c3c8203b7f5"),

]

def require(condition, message):
    if not condition:
        raise ValueError(message)

def sha(path):
    with path.open("rb") as stream:
        digest = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
        return digest.hexdigest()

def command(*args):
    return subprocess.run([str(arg) for arg in args], check=True, text=True,
                          capture_output=True).stdout

def payload(path):
    with zipfile.ZipFile(path) as archive:
        require(len(archive.namelist()) == len(set(archive.namelist())), "Duplicate APK entries")
        require(archive.testzip() is None, "Corrupt APK entry")
        return {item.filename: hashlib.sha256(archive.read(item)).hexdigest()
                for item in archive.infolist()
                if not re.fullmatch(r"META-INF/(?:MANIFEST\.MF|[^/]+\.(?:RSA|DSA|EC|SF))",
                                    item.filename, flags=re.I)}

def identity(aapt, path):
    text = command(aapt, "dump", "badging", path)
    first = next(line for line in text.splitlines() if line.startswith("package: "))
    fields = dict(re.findall(r"(\w+)='([^']*)'", first))
    sdk = {key: int(re.search(r"^" + key + r":'(\d+)'", text, re.M).group(1))
           for key in ("sdkVersion", "targetSdkVersion")}
    labels = [line for line in text.splitlines() if line.startswith("application-label")]
    return fields, sdk, labels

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
        require(old_fields["name"] == package and int(old_fields["versionCode"]) == code - 2,
                "Wrong install-over reference: " + app)
        signed_pair = json.loads((Path(__file__).resolve().parents[2] /
                                  'docs/releases/3.9.6/independent-apk-verification.json').read_text())
        middle, = [a for a in signed_pair["apks"] if a["package"] == package]
        require(middle["previousSha256"] == old_sha and middle["versionCode"] == code - 1
                and middle["certificateSha256"] == CERT, "Wrong intermediate candidate: " + app)
        middle_apk = args.references / middle["file"]
        require(sha(middle_apk) == middle["sha256"], "Intermediate candidate hash mismatch")
        mid_fields, mid_sdk, mid_labels = identity(args.sdk / "aapt", middle_apk)
        require(mid_fields["name"] == package and int(mid_fields["versionCode"]) == code - 1
                and mid_fields["versionName"] == middle["versionName"]
                and mid_sdk == sdk and mid_labels == labels, "Intermediate metadata mismatch")
        require(command(args.sdk / "aapt", "dump", "permissions", apk)
                == command(args.sdk / "aapt", "dump", "permissions", middle_apk),
                "Intermediate permissions mismatch")
        require(sdk == old_sdk, "SDK metadata changed: " + app)
        require(labels and labels == old_labels, "Application labels changed: " + app)
        if app == "natro":
            require("application-label:'Natro'" in labels, "Natro application label differs")
        require(command(args.sdk / "aapt", "dump", "permissions", apk)
                == command(args.sdk / "aapt", "dump", "permissions", previous),
                "Permissions changed: " + app)
        for path in (apk, previous, middle_apk):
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
                "permissionsUnchangedFromPrevious": True, "zipalign16KiB": True,
                "ciPayloadEntriesUnchanged": len(current_payload), "previousSha256": old_sha,
                "signedCandidate396Sha256": middle["sha256"]}
        if app == "natro":
            with zipfile.ZipFile(apk) as archive:
                revision = archive.read("META-INF/version-control-info.textproto").decode()
            require(re.findall(r'^\s*revision:\s*"([0-9a-f]{40})"\s*$', revision, re.M) == [args.source],
                    "APK embedded source revision differs from the published source")
            item["embeddedGitSourceRevision"] = args.source
        if app == "navigator":
            before = payload(previous)
            require(before.keys() == current_payload.keys(), "Navigator entry set changed")
            changed = sorted(key for key in before if before[key] != current_payload[key])
            require(changed == ["AndroidManifest.xml", "classes19.dex"], "Navigator native payload changed")
            middle_payload = payload(middle_apk)
            require(middle_payload.keys() == current_payload.keys() and
                    sorted(k for k in middle_payload if middle_payload[k] != current_payload[k]) == changed,
                    "Navigator differs from the signed 3.9.6 payload outside the two permitted entries")
            item["changedFromPrevious"] = changed
        report = json.loads((args.release / ("release-report.json" if app == "natro" else "navigator-release-report.json")).read_text())
        require((report.get("sourceCommit"), report.get("sourceTree"), str(report.get("ciRunId")))
                == (args.source, args.tree, args.run), "Report provenance mismatch")
        require(report.get("signedSha256", report.get("sha256")) == item["sha256"], "Report APK hash mismatch")
        manifest = json.loads((args.release / (app + "-update.json")).read_text())
        for key in ("package", "versionCode", "versionName", "certificateSha256", "sha256", "size"):
            require(manifest[key] == item[key], "Manifest mismatch: " + app + "/" + key)
        tag = "natro-v3.9.7"
        require(manifest["url"] == "https://github.com/AGKulikov/Status/releases/download/" + tag + "/" + apk.name,
                "Wrong manifest URL: " + app)
        result["apks"].append(item)
        print(app + ": direct APK verification PASS", flush=True)
    with tempfile.TemporaryDirectory(prefix="natro397-direct-pair-") as directory:
        pair = Path(directory) / "pair.json"
        command(sys.executable, Path(__file__).resolve().parents[1] / "verify_map_protected_pair.py",
                "--natro", args.release / "Natro-3.9.7-signed.apk",
                "--navigator", args.release / "Navigator-30.3.0-Natro-3.9.7-signed.apk",
                "--output", pair)
        result["protectedAreasPair"] = json.loads(pair.read_text())
        require(result["protectedAreasPair"] == json.loads(
                (args.release / "map-protected-pair-verification.json").read_text()),
                "Signed IPC pair proof differs from independent DEX review")
    result["physicalKx11Verification"] = "pending"
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n")

if __name__ == "__main__":
    main()
