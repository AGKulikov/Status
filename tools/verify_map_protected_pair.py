#!/usr/bin/env python3
"""Verify protected-area IPC in the actual unsigned or signed Natro/Navigator APK pair."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import zipfile
try:
    from .build_alice_focus_tool import library_classpath
except ImportError:
    from build_alice_focus_tool import library_classpath

ROOT = Path(__file__).resolve().parents[1]
HELPER = ROOT / 'tools/navigation/VerifyMapProtectedPair.java'


def build():
    out = ROOT / 'build/map-protected-pair-tool'
    cp = library_classpath(out)
    subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', cp, '-d', str(out), str(HELPER)], check=True)
    return str(out) + os.pathsep + cp


def sha(path):
    with Path(path).open('rb') as stream:
        digest = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            digest.update(chunk)
        return digest.hexdigest()


def verify(natro, navigator, classpath=None):
    hashes = [sha(natro), sha(navigator)]
    for apk in (natro, navigator):
        with zipfile.ZipFile(apk) as archive:
            names = archive.namelist()
            if len(names) != len(set(names)):
                raise ValueError('Duplicate APK entries: ' + Path(apk).name)
    result = subprocess.run(['java', '-XX:-UsePerfData', '-cp', classpath or build(), 'VerifyMapProtectedPair',
                             str(natro), str(navigator)], text=True, capture_output=True)
    if result.returncode:
        raise ValueError('Actual paired DEX verification failed: ' + result.stderr.strip())
    evidence = json.loads(result.stdout)
    if hashes != [sha(natro), sha(navigator)]:
        raise ValueError('APK changed during paired DEX verification')
    return dict(schema=1, capabilityBit=17, capabilityValue=131072, message=23,
                natroSha256=hashes[0], navigatorSha256=hashes[1], **evidence,
                physicalKx11Verification='pending')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ('natro', 'navigator', 'output'):
        parser.add_argument('--' + name, required=True, type=Path)
    args = parser.parse_args()
    result = verify(args.natro, args.navigator)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, indent=2, ensure_ascii=False) + '\n')
    print('PASS: actual paired DEX capability bit17, message23 and geometry instruction paths')


if __name__ == '__main__':
    main()
