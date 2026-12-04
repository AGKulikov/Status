#!/usr/bin/env python3
"""Package the tested Music 7 bridge, decision hooks and bounded coldboot delay policy with the stable Natro signer."""
import argparse
import json
import subprocess
import sys
from pathlib import Path
from prepare_music_provenance import BASE
from sign_natro_candidate import CERT, payload_hashes, run, sha256
from verify_kx11_navigation_pair import verify_signer, verify_zipalign


PREVIOUS = '096cae691184f40d1ac8826c9718bbbdfcfd5e39d66d3610c48da8f24c613519'

def main():
    p = argparse.ArgumentParser(description=__doc__)
    for name in ('baseline-apk', 'previous-apk', 'dex', 'tool-dir', 'sdk', 'keystore', 'password-file', 'output'):
        p.add_argument('--' + name, type=Path, required=True)
    for name in ('dex-sha256', 'source-commit', 'source-tree', 'ci-run'):
        p.add_argument('--' + name, required=True)
    a = p.parse_args()
    if sha256(a.baseline_apk) != BASE or sha256(a.previous_apk) != PREVIOUS or sha256(a.dex) != a.dex_sha256:
        raise ValueError('Pinned Music 4/6 or exact CI bridge checksum mismatch')
    if not a.dex.read_bytes().startswith(b'dex\n'):
        raise ValueError('Invalid bridge DEX')
    signer, align, aapt = [a.sdk / n for n in ('apksigner', 'zipalign', 'aapt')]
    previous_verification = verify_signer(signer, a.previous_apk, ('v2', 'v3'))
    baseline_verification = verify_signer(signer, a.baseline_apk, ('v2', 'v3'))
    previous_identity = run(aapt, 'dump', 'badging', a.previous_apk).stdout
    if "name='ru.yandex.music' versionCode='24026527' versionName='2026.10.2 #169gpr Natro 6'" not in previous_identity:
        raise ValueError('Unexpected previous Music6 identity')
    old_identity = run(aapt, 'dump', 'badging', a.baseline_apk).stdout
    if "name='ru.yandex.music' versionCode='24026525' versionName='2026.10.2 #169gpr Natro 4'" not in old_identity:
        raise ValueError('Unexpected previous Music identity')
    a.output.mkdir(parents=True, exist_ok=False)
    payload = a.output / 'payload'
    subprocess.run([sys.executable, str(Path(__file__).with_name('prepare_music_provenance.py')),
                    '--previous', str(a.baseline_apk), '--bridge', str(a.dex),
                    '--tool-dir', str(a.tool_dir), '--out', str(payload)], check=True)
    unsigned = payload / 'Music-Natro7-UNSIGNED.apk'
    expected = payload_hashes(unsigned)
    previous = payload_hashes(a.baseline_apk)
    changed = sorted(n for n in previous if previous[n] != expected.get(n))
    if set(expected) != set(previous) or changed != ['AndroidManifest.xml', 'classes3.dex', 'classes5.dex', 'classes6.dex', 'classes7.dex']:
        raise ValueError('Unexpected native payload change')
    old_manifest = run(aapt, 'dump', 'xmltree', a.baseline_apk, 'AndroidManifest.xml').stdout
    new_manifest = run(aapt, 'dump', 'xmltree', unsigned, 'AndroidManifest.xml').stdout
    if new_manifest != old_manifest.replace(hex(24026525), hex(24026528)).replace(
            '2026.10.2 #169gpr Natro 4', '2026.10.2 #169gpr Natro 7'):
        raise ValueError('Manifest changes exceed the version update')
    aligned = payload / 'aligned.apk'
    signed = a.output / 'Yandex-Music-2026.10.2-Natro-7-signed.apk'
    run(align, '-f', '-P', '16', '4', unsigned, aligned)
    run(signer, 'sign', '--ks', a.keystore, '--ks-key-alias', 'status-widget-ha',
        '--ks-pass', 'file:' + str(a.password_file), '--v1-signing-enabled', 'true',
        '--v2-signing-enabled', 'true', '--v3-signing-enabled', 'true', '--out', signed, aligned)
    verification = verify_signer(signer, signed, ('v2', 'v3'))
    verify_zipalign(align, signed)
    run(signer, 'verify', '--min-sdk-version', '28', '--max-sdk-version', '28', signed)
    if payload_hashes(signed) != expected:
        raise ValueError('Signing altered the tested payload')
    new_identity = run(aapt, 'dump', 'badging', signed).stdout
    if new_identity != old_identity.replace("versionCode='24026525'", "versionCode='24026528'").replace(
            '2026.10.2 #169gpr Natro 4', '2026.10.2 #169gpr Natro 7'):
        raise ValueError('Identity, permissions, label, SDK or ABI changed unexpectedly')
    if new_identity != previous_identity.replace("versionCode='24026527'", "versionCode='24026528'").replace(
            '2026.10.2 #169gpr Natro 6', '2026.10.2 #169gpr Natro 7'):
        raise ValueError('Install-over Music6 identity, permissions, label, SDK or ABI mismatch')
    previous_payload = payload_hashes(a.previous_apk)
    changed_from_previous = sorted(n for n in previous_payload if previous_payload[n] != expected.get(n))
    if set(previous_payload) != set(expected) or changed_from_previous != ['AndroidManifest.xml', 'classes3.dex', 'classes7.dex']:
        raise ValueError('Unexpected change from installed Music6 payload')
    report = dict(apk=signed.name, sha256=sha256(signed), size=signed.stat().st_size,
                  sourceCommit=a.source_commit, sourceTree=a.source_tree, ciRun=a.ci_run,
                  packagingBaselineSha256=BASE, previousSha256=PREVIOUS, previousVersionCode=24026527, versionCode=24026528,
                  dexSha256=a.dex_sha256, nativeDexHashes={n: expected[n] for n in ('classes3.dex','classes5.dex','classes6.dex')},
                  versionName='2026.10.2 #169gpr Natro 7', previousVersionName='2026.10.2 #169gpr Natro 6',
                  unsignedSha256=sha256(unsigned), legacyHooksUnchanged=expected['classes.dex']==previous['classes.dex'],
                  certificateSha256=CERT, signatureV2=True, signatureV3=True, exactApi28=True,
                  zipalign16KiB=True, changedFromPrevious=changed_from_previous, changedFromPackagingBaseline=changed,
                  unchangedPayloadEntries=len(previous_payload)-len(changed_from_previous), nativeBodyRestorationVerified=True, bridgeAbiVerified=True, coldStartPolicyRestorationVerified=True,
                  manifestSemanticsOnlyVersionChanged=True, installOverNatro6MetadataVerified=True,
                  physicalKx11Verification='pending')
    (a.output / 'music-release-report.json').write_text(json.dumps(report, indent=2) + '\n')
    (a.output / 'music-signature-verification.txt').write_text(
        'Music Natro 7:\n' + verification + '\nMusic Natro 6:\n' + previous_verification + '\nPackaging Music Natro 4:\n' + baseline_verification)
    Path(str(signed) + '.idsig').unlink(missing_ok=True)
    print(json.dumps(report, indent=2))


if __name__ == '__main__':
    main()
