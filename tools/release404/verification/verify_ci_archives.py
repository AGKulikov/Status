#!/usr/bin/env python3
"""Verify GitHub Actions ZIPs against saved API metadata before safe extraction."""
import argparse
import hashlib
import json
import os
import re
from pathlib import Path, PurePosixPath
import shutil
import stat
import tempfile
from datetime import datetime, timezone
import zipfile

if not __debug__:
    raise RuntimeError('Run this verifier without Python optimization; assertions are mandatory gates.')


def digest(path):
    value = hashlib.sha256()
    with path.open('rb') as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            value.update(chunk)
    return value.hexdigest()


def verify_extract(root, artifact, archive_name, output_name):
    archive = root / archive_name
    output = root / output_name
    actual_size = archive.stat().st_size
    actual_sha = digest(archive)
    assert actual_size == artifact['size_in_bytes'], (archive_name, 'size mismatch')
    assert 'sha256:' + actual_sha == artifact['digest'], (archive_name, 'digest mismatch')
    assert not output.exists(), ('refuse to overwrite extraction', str(output))
    total = 0
    names = set()
    files = directories = 0
    with zipfile.ZipFile(archive) as package:
        entries = package.infolist()
        assert 0 < len(entries) <= 10000, 'unexpected ZIP member count'
        for entry in entries:
            name = entry.filename
            assert entry.orig_filename == name and '\x00' not in entry.orig_filename, 'invalid raw ZIP filename'
            path = PurePosixPath(name)
            assert name and '\\' not in name and '\x00' not in name, ('invalid path', name)
            assert not path.is_absolute() and not any(p in ('.', '..') for p in name.rstrip('/').split('/')), ('unsafe path', name)
            assert name == str(path) + ('/' if entry.is_dir() else ''), ('noncanonical ZIP path', name)
            assert not any(':' in p for p in path.parts), ('unsafe path component', name)
            assert name not in names, ('duplicate ZIP path', name)
            names.add(name)
            mode = entry.external_attr >> 16
            kind = stat.S_IFMT(mode)
            assert kind in (0, stat.S_IFREG, stat.S_IFDIR), ('special ZIP member', name, oct(mode))
            assert not (entry.flag_bits & 1), ('encrypted ZIP member', name)
            assert 0 <= entry.file_size <= 1024**3, ('oversized member', name)
            total += entry.file_size
            assert total <= 2 * 1024**3, 'oversized ZIP expansion'
            if entry.is_dir():
                directories += 1
            else:
                files += 1
        assert package.testzip() is None, 'ZIP CRC validation failed'
        stage = Path(tempfile.mkdtemp(prefix=output_name + '.extract-', dir=root))
        try:
            for entry in entries:
                target = stage.joinpath(*PurePosixPath(entry.filename).parts)
                if entry.is_dir():
                    target.mkdir(parents=True, exist_ok=True)
                else:
                    target.parent.mkdir(parents=True, exist_ok=True)
                    with package.open(entry) as source, target.open('xb') as destination:
                        shutil.copyfileobj(source, destination)
                    os.chmod(target, 0o644)
            stage.rename(output)
        except BaseException:
            shutil.rmtree(stage)
            raise
    return dict(id=artifact['id'], name=artifact['name'], archive=str(archive),
                sizeBytes=actual_size, sha256=actual_sha, apiDigest=artifact['digest'],
                apiSizeMatched=True, apiDigestMatched=True, expired=artifact['expired'],
                extractionDirectory=str(output), zipCRC='PASS', safePaths='PASS',
                duplicates=0, symlinks=0, files=files, explicitDirectories=directories,
                totalUncompressedBytes=total, filePermissions='normalized 0644; SDK execution bits set separately')


def verify_references(root, version):
    """The 4.0.4 builds also retain the exact two public install-over references."""
    tools = Path(__file__).resolve().parents[2]
    assert version == '4.0.4'
    inputs = tools / 'release404' / 'inputs.json'
    pins = json.loads(inputs.read_text())
    pin = pins['navigatorPackagingBaseline']
    baseline = root / 'baseline' / pin['filename']
    assert list(baseline.parent.iterdir()) == [baseline] and digest(baseline) == pin['sha256']
    if version == '4.0.4':
        previous = root / 'candidate' / 'previous'
        expected = {pins[k]['filename']: pins[k]['sha256'] for k in ('previousNatro', 'previousNavigator')}
        assert {p.name for p in previous.iterdir()} == set(expected), 'Wrong install-over APK set'
        for name, sha256 in expected.items():
            assert digest(previous / name) == sha256, 'Unexpected install-over reference: ' + name


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--root', type=Path, required=True)
    parser.add_argument('--metadata', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    for name in ('source', 'tree', 'orchestrator'):
        parser.add_argument('--' + name, required=True)
    parser.add_argument('--run', type=int, required=True)
    parser.add_argument('--attempt', type=int, default=1)
    parser.add_argument('--version', default='4.0.4')
    args = parser.parse_args()
    for value in (args.source, args.tree, args.orchestrator):
        assert re.fullmatch('[0-9a-f]{40}', value), 'Full source/tree/orchestrator SHAs required'
    assert args.run > 0 and args.attempt > 0
    assert re.fullmatch(r'(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.[0-9]', args.version)
    data = json.loads(args.metadata.read_text())
    run = data['run']
    assert run['id'] == args.run
    assert run['run_attempt'] == args.attempt
    assert run['status'] == 'completed' and run['conclusion'] == 'success'
    assert run['head_sha'] == args.orchestrator
    assert run['event'] == 'push'
    assert args.version == '4.0.4' and run['head_branch'] == 'ci/natro-4.0.4-checks'
    assert run['path'] == '.github/workflows/build-natro-' + args.version + '.yml'
    assert run['head_repository']['full_name'] == 'AGKulikov/Status'
    assert type(run['run_number']) is int and run['run_number'] > 0
    prefix = 'Natro-' + args.version
    suffix = '-' + str(run['run_number'])
    specs = {
        prefix + '-offline-signing' + suffix: ('candidate.zip', 'candidate'),
        prefix + '-signing-tools' + suffix: ('sdk.zip', 'sdk'),
        prefix + '-test-reports' + suffix: ('test-reports.zip', 'test-reports'),
        prefix + '-packaging-reference' + suffix: ('baseline.zip', 'baseline'),
    }
    artifacts = data['artifacts']['artifacts']
    assert data['artifacts']['total_count'] == len(artifacts) == 5
    helper_name = 'Natro-Helper-76.2-SideStore'
    assert sum(x['name'] == helper_name for x in artifacts) == 1
    # Android verification concerns exactly the four Android archives.
    # The independently rebuilt Helper has its own source tree and IPA verifier.
    artifacts = [x for x in artifacts if x['name'] != helper_name]
    assert len(artifacts) == 4
    assert set(x['name'] for x in artifacts) == set(specs)
    for artifact in artifacts:
        assert not artifact['expired']
        assert artifact['workflow_run']['id'] == run['id']
        assert artifact['workflow_run']['head_sha'] == run['head_sha']
        assert artifact['size_in_bytes'] > 0
        assert re.fullmatch('sha256:[0-9a-f]{64}', artifact['digest'])
    # Hash and size all archives before extracting any of them.
    for artifact in artifacts:
        archive = args.root / specs[artifact['name']][0]
        assert archive.stat().st_size == artifact['size_in_bytes']
        assert 'sha256:' + digest(archive) == artifact['digest']
    results = [verify_extract(args.root, artifact, *specs[artifact['name']]) for artifact in artifacts]
    verify_references(args.root, args.version)
    candidate = json.loads((args.root / 'candidate/candidate.json').read_text())
    wanted = dict(sourceCommit=args.source, sourceTree=args.tree,
                  orchestratorCommit=args.orchestrator, ciRunId=str(args.run))
    assert all(candidate.get(key) == value for key, value in wanted.items()), 'Candidate provenance mismatch'
    assert candidate['versionName'] == args.version, 'Candidate version mismatch'
    report = dict(status='PASS', verifiedAt=datetime.now(timezone.utc).isoformat(),
                  repository='AGKulikov/Status', ciRunId=run['id'], ciRunAttempt=run['run_attempt'],
                  ciConclusion=run['conclusion'], orchestratorCommit=run['head_sha'],
                  sourceCommit=args.source, sourceTree=args.tree, version=args.version,
                  candidateProvenanceMatched=True,
                  metadataPath=str(args.metadata), metadataSha256=digest(args.metadata),
                  verifierSha256=digest(Path(__file__)), artifacts=results,
                  scope='API archive identity, compressed size/SHA256, ZIP CRC, safe extraction. Test recount, APK review and signing are separate gates.')
    args.output.write_text(json.dumps(report, indent=2) + '\n')
    print(json.dumps(report, indent=2))


if __name__ == '__main__':
    main()
