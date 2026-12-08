#!/usr/bin/env python3
"""Replay a fixed synthetic corpus against the exact independently reviewed matcher."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile

MATCHER_SHA256 = "c165b69fcc76d7bfb8e3c9a23e87297b7578eb8a0b129a36687e174c211f5aad"
MATCHER_PATH = "navigator-mod/src/main/java/ru/natro/navigation/StockTurnPixelMatcher.java"
BUNDLE_FILES = {"IndependentMatcherCorrectness.java", "run_independent_oracle.py", "README.md"}
EXPECTED = "Independent synthetic oracle: 1200 cases; MATCH=622, MISMATCH=548, UNKNOWN=30; no wrong proof or budget excess"


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source-checkout", type=Path, required=True)
    args = parser.parse_args()
    bundle = Path(__file__).resolve().parent
    manifest = json.loads((bundle / "sha256.json").read_text())
    if set(manifest["files"]) != BUNDLE_FILES:
        raise SystemExit("Unexpected bundle file allowlist")
    for name, expected in manifest["files"].items():
        if sha256(bundle / name) != expected:
            raise SystemExit("Bundle digest mismatch: " + name)
    source = args.source_checkout.resolve() / MATCHER_PATH
    if sha256(source) != MATCHER_SHA256:
        raise SystemExit("Matcher source differs from the reviewed frozen SHA256")
    harness = bundle / "IndependentMatcherCorrectness.java"
    with tempfile.TemporaryDirectory(prefix="natro377-independent-oracle-") as directory:
        commands = [
            ["java", "com.sun.tools.javac.Main", "-d", directory, str(source), str(harness)],
            ["java", "-cp", directory, "ru.natro.navigation.IndependentMatcherCorrectness"],
        ]
        for command in commands:
            result = subprocess.run(command, capture_output=True, text=True, timeout=60)
            if result.returncode:
                raise SystemExit((result.stdout + result.stderr)[-12000:])
        if result.stdout.strip() != EXPECTED:
            raise SystemExit("Unexpected replay summary: " + result.stdout[-2000:])
        print(result.stdout.strip())
    if sha256(source) != MATCHER_SHA256:
        raise SystemExit("Matcher changed during the replay")
    print("PASS: exact matcher SHA256 " + MATCHER_SHA256)


if __name__ == "__main__":
    main()
