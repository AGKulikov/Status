"""Check the 4.0.3 to 4.0.5 upgrade using the public APKs and the signed CI pair."""
import argparse
import json
import os
from pathlib import Path
import sys

ROOT = Path('source')
sys.path.insert(0, str(ROOT.resolve() / 'tools'))
import navigation_startup_candidate as nav

PREVIOUS = '4.0.3'
VERSION = '4.0.5'
TARGETS = {
    'natro': ('Natro-', 'ru.natro.statuswidget', '', 208021438),
    'navigator': ('Navigator-30.3.0-Natro-', 'ru.yandex.yandexnavi', '30.3.0 Natro ', 739564682),
}


def require(ok, context):
    if not ok:
        raise ValueError(context)


def read(path):
    return json.loads(path.read_text(encoding='utf-8'))


def check_manifest(key, version, path, manifest, expected_digest):
    stem, package, name_prefix, code = TARGETS[key]
    expected_name = stem + version + '-signed.apk'
    require(version in (PREVIOUS, VERSION) and path.name == expected_name, 'version or APK filename')
    expected = dict(schema=1, channel='stable', package=package,
                    versionCode=code - 2 * int(version == PREVIOUS), versionName=name_prefix + version,
                    certificateSha256=nav.CERT, sha256=expected_digest, size=path.stat().st_size,
                    url=f'https://github.com/AGKulikov/Status/releases/download/natro-v{version}/{expected_name}')
    require(manifest == expected and nav.sha256(path) == expected_digest, 'manifest or APK mismatch: ' + expected_name)


def main():
    tmp = Path(os.environ['RUNNER_TEMP'])
    sdk = tmp / 'signing-tools'
    candidate = tmp / 'offline-signing'
    release = tmp / 'release'
    previous = tmp / 'navigator-baseline'
    config = read(Path(os.environ['DOC']) / 'publish-input.json')
    pins = read(ROOT / 'tools/release405/inputs.json')
    require(pins['version'] == VERSION and pins['stableSignerSha256'] == nav.CERT, 'release pins')
    for key, (stem, _, _, _) in TARGETS.items():
        filename = key + '-update.json'
        prior = read(ROOT / 'docs/releases' / PREVIOUS / filename)
        current = read(release / filename)
        pin = pins['previous' + key.capitalize()]
        require(pin['filename'] == stem + PREVIOUS + '-signed.apk', 'predecessor filename')
        nav.check_version_step(current['package'], VERSION, prior['versionCode'],
                               current['versionCode'], pin['sha256'])
        for version, manifest, parent, digest in [
            (PREVIOUS, prior, previous, pin['sha256']),
            (VERSION, current, release, config[key + 'SignedSha256']),
        ]:
            apk = parent / (stem + version + '-signed.apk')
            check_manifest(key, version, apk, manifest, digest)
            identity = "package: name='{package}' versionCode='{versionCode}' versionName='{versionName}'".format(**manifest)
            require(nav.run(sdk / 'aapt', 'dump', 'badging', apk).stdout.startswith(identity), 'identity ' + apk.name)
            nav.verify_signer(sdk / 'apksigner', apk, ('v2', 'v3'))
            nav.run(sdk / 'apksigner', 'verify', '--min-sdk-version', '28', '--max-sdk-version', '28', apk)
            nav.verify_zipalign(sdk / 'zipalign', apk)
            print('Verified', apk.name, manifest['versionCode'], digest)
        if key == 'natro':
            report = read(release / 'release-report.json')
            require(all(report['previous'][k] == prior[k] for k in ('package', 'versionName', 'versionCode', 'sha256'))
                    and report['navigatorPairRequired'] is True and report['installOverMetadataVerified'] is True,
                    'Natro upgrade or pairing evidence')
    # Recompute every Navigator payload hash from the 3.5.8 packaging reference,
    # with the public 4.0.3 APK as the single required upgrade predecessor.
    result = nav.process(argparse.Namespace(
        action='verify', version=VERSION, source_commit=config['sourceCommit'], source_tree=config['sourceTree'],
        run=str(config['runId']), sdk=sdk, candidate=candidate, output=release,
        baseline=previous / 'Navigator-30.3.0-Natro-3.5.8-signed.apk',
        previous_apk=previous / pins['previousNavigator']['filename']))
    require(result['previousSha256'] == pins['previousNavigator']['sha256'] and 'stagingReference' not in result,
            'Navigator upgrade evidence')
    print('Stable predecessor and exact 4.0.5 payloads verified')


if __name__ == '__main__':
    main()
