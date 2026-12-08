#!/usr/bin/env python3
"""Verify publisher ZIPs and their release assets from saved GitHub API metadata."""
import argparse
from datetime import datetime, timezone
import json
from pathlib import Path
import re
import verify_ci_archives as archive_checker


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ('root', 'metadata', 'public-metadata', 'signed', 'notes', 'output', 'publication-output'):
        parser.add_argument('--' + name, type=Path, required=True)
    for name in ('source', 'tree', 'publisher', 'verified-artifact-name', 'channel-artifact-name'):
        parser.add_argument('--' + name, required=True)
    parser.add_argument('--run', type=int, required=True)
    parser.add_argument('--attempt', type=int, default=1)
    parser.add_argument('--version', default='3.7.7')
    args = parser.parse_args()
    for value in (args.source, args.tree, args.publisher):
        assert re.fullmatch('[0-9a-f]{40}', value)
    assert args.run > 0 and args.attempt > 0
    assert re.fullmatch(r'\d+\.\d+\.\d+', args.version)
    data = json.loads(args.metadata.read_text())
    run = data['run']
    assert run['id'] == args.run and run['run_attempt'] == args.attempt
    assert run['status'] == 'completed' and run['conclusion'] == 'success'
    assert run['head_sha'] == args.publisher and run['event'] == 'push'
    assert run['path'] == '.github/workflows/publish-natro-' + args.version + '.yml'
    assert run['head_branch'] == 'ci/natro-' + args.version
    assert run['head_repository']['full_name'] == 'AGKulikov/Status'
    assert args.verified_artifact_name != args.channel_artifact_name
    specs = {args.verified_artifact_name: ('verified-release.zip', 'verified-release'),
             args.channel_artifact_name: ('public-channel.zip', 'public-channel')}
    artifacts = data['artifacts']['artifacts']
    assert data['artifacts']['total_count'] == len(artifacts) == 2
    assert len({a['id'] for a in artifacts}) == 2
    assert set(a['name'] for a in artifacts) == set(specs)
    for artifact in artifacts:
        assert not artifact['expired']
        assert artifact['workflow_run']['id'] == run['id']
        assert artifact['workflow_run']['head_sha'] == run['head_sha']
        assert re.fullmatch('sha256:[0-9a-f]{64}', artifact['digest'])
        path = args.root / specs[artifact['name']][0]
        assert path.stat().st_size == artifact['size_in_bytes'] > 0
        assert 'sha256:' + archive_checker.digest(path) == artifact['digest']
    # Verify both compressed archives before extracting either one.
    results = [archive_checker.verify_extract(args.root, item, *specs[item['name']]) for item in artifacts]
    report = dict(status='PASS', verifiedAt=datetime.now(timezone.utc).isoformat(),
                  publisherRunId=run['id'], publisherRunAttempt=run['run_attempt'],
                  publisherCommit=run['head_sha'], publisherConclusion=run['conclusion'],
                  sourceCommit=args.source, sourceTree=args.tree,
                  metadataPath=str(args.metadata), metadataSha256=archive_checker.digest(args.metadata),
                  verifierSha256=archive_checker.digest(Path(__file__)),
                  extractionHelperSha256=archive_checker.digest(Path(archive_checker.__file__)), artifacts=results)
    args.output.write_text(json.dumps(report, indent=2) + '\n')

    public = json.loads(args.public_metadata.read_text())
    release, latest, tag = public['release'], public['latest'], public['tag']
    tag_name = 'natro-v' + args.version
    assert release['tag_name'] == tag_name and not release['draft'] and not release['prerelease']
    assert release['target_commitish'] == args.source and release['published_at']
    assert latest['id'] == release['id'] and latest['tag_name'] == tag_name
    assert tag['ref'] == 'refs/tags/' + tag_name
    assert tag['object']['type'] == 'commit' and tag['object']['sha'] == args.source
    expected = {'Natro-' + args.version + '-signed.apk',
                'Navigator-30.3.0-Natro-' + args.version + '-signed.apk',
                'Natro-' + args.version + '-source.tar.gz', 'README_RU.md', 'navigator-release-notes.md',
                'natro-update.json', 'navigator-update.json', 'release-report.json',
                'navigator-release-report.json', 'signature-verification.txt',
                'navigator-signature-verification.txt', 'verification-summary.json',
                'map-protected-pair-verification.json', 'SHA256SUMS.txt'}
    extracted = args.root / 'verified-release'
    assert {p.name for p in extracted.iterdir()} == expected
    assert all(p.is_file() and not p.is_symlink() for p in extracted.iterdir())
    assets = release['assets']
    assert len(assets) == 14 and {a['name'] for a in assets} == expected
    assert len({a['id'] for a in assets}) == 14
    files = []
    for asset in assets:
        name = asset['name']; path = extracted / name
        digest = archive_checker.digest(path)
        assert asset['state'] == 'uploaded'
        assert asset['size'] == path.stat().st_size
        assert asset['digest'] == 'sha256:' + digest
        assert asset['browser_download_url'] == 'https://github.com/AGKulikov/Status/releases/download/' + tag_name + '/' + name
        reference = (args.notes / 'release-notes.md') if name == 'README_RU.md' else (args.notes / name if name == 'navigator-release-notes.md' else args.signed / name)
        compared = reference.is_file()
        if name not in {'SHA256SUMS.txt', 'Natro-' + args.version + '-source.tar.gz'}:
            assert compared and archive_checker.digest(reference) == digest
        files.append(dict(name=name, assetId=asset['id'], size=path.stat().st_size, sha256=digest,
                          apiDigestMatched=True, localReviewedBytesMatched=compared,
                          publicUrl=asset['browser_download_url']))
    for report_name in ('release-report.json', 'navigator-release-report.json', 'verification-summary.json'):
        provenance = json.loads((extracted / report_name).read_text())
        assert (provenance['sourceCommit'], provenance['sourceTree']) == (args.source, args.tree)
    sums = {}
    for line in (extracted / 'SHA256SUMS.txt').read_text().splitlines():
        match = re.fullmatch(r'([0-9a-f]{64})  ([^/]+)', line)
        assert match and match[2] not in sums
        sums[match[2]] = match[1]
    assert set(sums) == expected - {'SHA256SUMS.txt'}
    assert all(archive_checker.digest(extracted / name) == digest for name, digest in sums.items())
    channel_dir = args.root / 'public-channel'
    assert {p.name for p in channel_dir.iterdir()} == {'public-channel-verification.json'}
    receipt = json.loads((channel_dir / 'public-channel-verification.json').read_text())
    assert (receipt['releaseId'], receipt['tag'], receipt['sourceCommit'], receipt['publishedAt']) == (release['id'], tag_name, args.source, release['published_at'])
    assert not receipt['draft'] and not receipt['prerelease']
    assert receipt['releaseUrl'] == receipt['latestPageUrl'] == release['html_url']
    assert receipt['latestUrl'] == 'https://api.github.com/repos/AGKulikov/Status/releases/latest'
    assert receipt['updaterUrl'] == 'https://api.github.com/repos/AGKulikov/Status/releases?per_page=100'
    assert set(receipt['targets']) == {'natro', 'navigator'}
    direct_apk_review = json.loads((args.signed / 'independent-apk-verification.json').read_text())
    assert (direct_apk_review['sourceCommit'], direct_apk_review['sourceTree']) == (args.source, args.tree)
    direct_apks = {apk['package']: apk for apk in direct_apk_review['apks']}
    for app, target in receipt['targets'].items():
        manifest = json.loads((extracted / (app + '-update.json')).read_text())
        report_name = 'release-report.json' if app == 'natro' else 'navigator-release-report.json'
        assert target['eligibleManifests'] > 0
        for key in ('package', 'versionCode', 'versionName', 'certificateSha256', 'sha256'):
            assert target[key] == manifest[key]
        direct_apk = direct_apks[target['package']]
        assert direct_apk['sha256'] == target['sha256']
        assert target['minSdk'] == direct_apk['sdkMetadata']['sdkVersion']
        assert target['bytes'] == manifest['size'] and target['apkUrl'] == manifest['url']
        assert target['manifestSha256'] == archive_checker.digest(extracted / (app + '-update.json'))
        assert target['reportSha256'] == archive_checker.digest(extracted / report_name)
        assert target['manifestUrl'] == 'https://github.com/AGKulikov/Status/releases/download/' + tag_name + '/' + app + '-update.json'
        assert target['releaseReportUrl'] == 'https://github.com/AGKulikov/Status/releases/download/' + tag_name + '/' + report_name
        assert target['exactApi28'] and target['signatureV2'] and target['signatureV3']
    published = dict(status='PASS', verifiedAt=datetime.now(timezone.utc).isoformat(),
                     publisherRunId=args.run, publisherCommit=args.publisher,
                     releaseId=release['id'], tag=tag_name, sourceCommit=args.source, sourceTree=args.tree,
                     publishedAt=release['published_at'], latest=True, releaseUrl=release['html_url'],
                     releaseFiles=files, all14AssetSizesAndHashesMatched=True, sha256sums13EntriesMatched=True,
                     publisherAnonymousReadbackTargets=receipt['targets'], physicalKx11Verification='pending',
                     metadataSha256=archive_checker.digest(args.public_metadata),
                     archiveVerificationSha256=archive_checker.digest(args.output),
                     directApkReviewSha256=archive_checker.digest(args.signed / 'independent-apk-verification.json'),
                     verifierSha256=archive_checker.digest(Path(__file__)),
                     limits=['Public asset bytes are linked through their GitHub API digest to the verified Actions archive.',
                             'Publisher channel receipt is verified evidence; root performs separate anonymous endpoint downloads.',
                             'Source archive tracked-file inventory and physical KX11 FIELD are separate checks.'])
    args.publication_output.write_text(json.dumps(published, indent=2) + '\n')
    print(json.dumps(dict(status='PASS', releaseId=release['id'], files=14, publisherRunId=args.run)))


if __name__ == '__main__':
    main()
