#!/usr/bin/env python3
"""Read-only direct verification of the three Natro 3.7.0 APKs by the release reviewer."""
import argparse
from datetime import datetime, timezone
import hashlib
import json
from pathlib import Path
import re
import subprocess
import zipfile

SOURCE = "6f799e88de3f76c0784b44651eed49e029e97502"
TREE = "178e07d069aecf6f4dc2fb8c66c4d1b5207e6a05"
RUN = "47509787384"
CERT = "6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75"
APPS = [
    ("natro", "Natro-3.7.0", "Natro-3.6.9-signed.apk", "ru.natro.statuswidget", 208021403,
     "3.7.0", "5e0855040c5e1af0268c1bc1c2ade1e59eca6d2e05d8156b65220f66f9eb45c7"),
    ("navigator", "Navigator-30.3.0-Natro-3.7.0", "Navigator-30.3.0-Natro-3.6.9-signed.apk",
     "ru.yandex.yandexnavi", 739564647, "30.3.0 Natro 3.7.0",
     "6b3d4ccccce9b0719b2177f9f7b78492b7250308b78c039d2687757e5b3193d7"),
    ("music", "Yandex-Music-2026.10.2-Natro-8", "Yandex-Music-2026.10.2-Natro-7-signed.apk",
     "ru.yandex.music", 24026529, "2026.10.2 #169gpr Natro 8",
     "bb64e1c6ff7a82c23e9c42577ae490c2c6cacf607a33ad018d67da9ee2d848eb"),
]

def require(condition, message):
    if not condition:
        raise ValueError(message)

def sha(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()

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
    return fields, sdk

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("sdk", "release", "candidate", "references", "output"):
        parser.add_argument("--" + name, type=Path, required=True)
    args = parser.parse_args()
    result = {"sourceCommit": SOURCE, "sourceTree": TREE, "ciRunId": RUN,
              "checkedAtUtc": datetime.now(timezone.utc).isoformat(),
              "method": "Independent direct tool invocation, pinned previous APKs, CRC/duplicate checks, signed versus CI payload equality, SDK/permission/version checks and actual update manifests",
              "scriptSha256": sha(Path(__file__)), "apks": []}
    for app, stem, old_name, package, code, version, old_sha in APPS:
        apk = args.release / (stem + "-signed.apk")
        unsigned = args.candidate / (stem + "-unsigned.apk")
        previous = args.references / old_name
        require(sha(previous) == old_sha, "Unpinned previous APK: " + app)
        new_fields, sdk = identity(args.sdk / "aapt", apk)
        old_fields, old_sdk = identity(args.sdk / "aapt", previous)
        require((new_fields["name"], int(new_fields["versionCode"]), new_fields["versionName"])
                == (package, code, version), "Wrong APK identity: " + app)
        require(old_fields["name"] == package and int(old_fields["versionCode"]) == code - 1,
                "Wrong install-over reference: " + app)
        require(sdk == old_sdk, "SDK metadata changed: " + app)
        require(command(args.sdk / "aapt", "dump", "permissions", apk)
                == command(args.sdk / "aapt", "dump", "permissions", previous),
                "Permissions changed: " + app)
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
                "permissionsUnchangedFromPrevious": True, "zipalign16KiB": True,
                "ciPayloadEntriesUnchanged": len(current_payload), "previousSha256": old_sha}
        if app == "music":
            before = payload(previous)
            require(before.keys() == current_payload.keys(), "Music entry set changed")
            changed = sorted(key for key in before if before[key] != current_payload[key])
            require(changed == ["AndroidManifest.xml", "classes7.dex"], "Music native payload changed")
            item["changedFromPrevious"] = changed
        manifest = json.loads((args.release / (app + "-update.json")).read_text())
        for key in ("package", "versionCode", "versionName", "certificateSha256", "sha256", "size"):
            require(manifest[key] == item[key], "Manifest mismatch: " + app + "/" + key)
        tag = "natro-music-v8" if app == "music" else "natro-v3.7.0"
        require(manifest["url"] == "https://github.com/AGKulikov/Status/releases/download/" + tag + "/" + apk.name,
                "Wrong manifest URL: " + app)
        result["apks"].append(item)
        print(app + ": direct APK verification PASS", flush=True)
    result["physicalKx11Verification"] = "pending"
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n")

if __name__ == "__main__":
    main()
