#!/usr/bin/env python3
"""Verify a delivered set of Natro 4.1.3 GitHub Actions artifacts offline.

--metadata is a JSON object with 'run' (GET /actions/runs/{id}) and
'artifacts' (GET /actions/runs/{id}/artifacts), saved directly from the trusted
GitHub API. Supply the immutable source/tree from the build request and the
workflow commit independently on the CLI. Requires a fresh extraction target.
No code from the archives is ever loaded or executed.
"""
import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import stat
import tempfile
import zipfile

if not __debug__:
    raise RuntimeError('Run without Python optimization. Assertions are mandatory gates.')

REPO = 'AGKulikov/Status'
BRANCH = 'ci/natro-4.1.3-checks'
VERSION = '4.1.3'
APP = 'Natro-4.1.3-unsigned.apk'
NAV = 'Navigator-30.3.0-Natro-4.1.3-unsigned.apk'
PREV_NAV = 'Navigator-30.3.0-Natro-4.1.2-signed.apk'
BASE_NAV = 'Navigator-30.3.0-Natro-3.5.8-signed.apk'
# tools/release413/build-natro-4.1.3.yml and docs/releases/4.1.2/SHA256SUMS.txt
BASELINE = {BASE_NAV: '364e1cd52edf67cf1a735cc589ecfe54db80cccfd8f7a3858485ea489a1ad778'}
PREVIOUS = {
    'Natro-4.1.2-signed.apk': '8c4ea2304e754fb00c2821d4311fe1127b15dacd34a09cb698d1138c8e8482ca',
    PREV_NAV: 'a444bdd7b483b5918d94691c71aa03d4cf21734399ee84b7a00dfb33e7845c38',
}
# tools/build_alice_focus_tool.py, copied to tools/cmdline-tools/verification by CI.
JARS = {
    'smali-dexlib2-3.0.3.jar': '11cc5e7b75b23feb65e41e28e5c225b4a77dbf7210d6cedd4bdb3f04c1f6ea24',
    'guava-32.0.1-jre.jar': 'bd7fa227591fb8509677d0d1122cf95158f3b8a9f45653f58281d879f6dc48c5',
    'jsr305-3.0.2.jar': '766ad2a0783f2687962c8ad74ceecc38a28b9f72a2d085ee438b7813e928d0c7',
}
NATIVE = {'classes4.dex', 'classes8.dex', 'classes15.dex'}
DEX = NATIVE | {'classes19.dex'}
BOUNDARY = 'navigator-native-startup-boundary.json'


def digest(stream):
    value = hashlib.sha256()
    for chunk in iter(lambda: stream.read(1024 * 1024), b''):
        value.update(chunk)
    return value.hexdigest()


def sha256(path):
    with path.open('rb') as stream:
        return digest(stream)


def unique_fields(pairs):
    obj = dict(pairs)
    assert len(obj) == len(pairs), 'Duplicate JSON key'
    return obj


def load(path):
    return json.loads(path.read_bytes(), object_pairs_hook=unique_fields)


def check_metadata(args, data):
    run = data['run']
    assert run['id'] == args.run and run['run_attempt'] == args.attempt, 'Wrong CI run or attempt'
    assert run['status'] == 'completed' and run['conclusion'] == 'success', 'CI has not succeeded'
    assert run['event'] == 'push' and run['head_branch'] == BRANCH, 'Wrong CI trigger'
    assert run['head_sha'] == args.orchestrator, 'Wrong CI head'
    assert run['path'] == '.github/workflows/build-natro-4.1.3.yml', 'Wrong workflow'
    for field in ('repository', 'head_repository'):
        assert run[field]['full_name'] == REPO and run[field]['id'] == 1303460130, 'Wrong repository'
    assert type(run['run_number']) is int and run['run_number'] > 0
    specs = {f"Natro-{VERSION}-{name}-{run['run_number']}": target for name, target in (
        ('offline-signing', 'candidate'), ('signing-tools', 'sdk'),
        ('test-reports', 'test-reports'), ('packaging-reference', 'baseline'))}
    artifacts = data['artifacts']['artifacts']
    assert data['artifacts']['total_count'] == len(artifacts) == len(specs), 'Expected exactly four artifacts'
    assert {a['name'] for a in artifacts} == set(specs), 'Unexpected or missing artifact'
    assert len({a['id'] for a in artifacts}) == len(specs), 'Duplicate artifact ID'
    for item in artifacts:
        assert type(item['id']) is int and item['id'] > 0 and item['expired'] is False, 'Expired or invalid artifact'
        workflow = item['workflow_run']
        assert workflow['id'] == run['id'] and workflow['head_sha'] == run['head_sha'], 'Wrong artifact run'
        assert workflow['repository_id'] == workflow['head_repository_id'] == run['repository']['id']
        assert workflow['head_branch'] == BRANCH, 'Wrong artifact branch'
        assert type(item['size_in_bytes']) is int and item['size_in_bytes'] > 0
        assert re.fullmatch('sha256:[0-9a-f]{64}', item['digest']), 'Missing artifact digest'
    return specs


def check_archive(stream, artifact):
    assert os.fstat(stream.fileno()).st_size == artifact['size_in_bytes'], (artifact['name'], 'size mismatch')
    actual_sha = digest(stream)
    assert 'sha256:' + actual_sha == artifact['digest'], (artifact['name'], 'digest mismatch')
    return actual_sha


def extract(archive, artifact, stage, target):
    output = stage / target
    output.mkdir()
    total = files = directories = 0
    names = set()
    with archive.open('rb') as stream:
        # Recheck the exact open file used for extraction, after checking all four.
        actual_sha = check_archive(stream, artifact)
        with zipfile.ZipFile(stream) as package:
            entries = package.infolist()
            assert 0 < len(entries) <= 10000, 'Unexpected ZIP member count'
            for entry in entries:
                name = entry.filename
                assert entry.orig_filename == name and name and '\\' not in name, ('Invalid ZIP path', name)
                assert not any(ord(c) < 32 or c == ':' for c in name), ('Unsafe ZIP path', name)
                path = PurePosixPath(name)
                assert not path.is_absolute() and not any(p in ('', '.', '..') for p in name.rstrip('/').split('/')), name
                assert name == str(path) + ('/' if entry.is_dir() else ''), ('Noncanonical ZIP path', name)
                assert path not in names, ('Duplicate ZIP path', name)
                names.add(path)
                kind = stat.S_IFMT(entry.external_attr >> 16)
                assert kind in (0, stat.S_IFDIR if entry.is_dir() else stat.S_IFREG), ('Special ZIP member', name)
                assert not (entry.flag_bits & 1), ('Encrypted ZIP member', name)
                assert 0 <= entry.file_size <= 1024**3, ('Oversize member', name)
                total += entry.file_size
                assert total <= 2 * 1024**3, 'Oversize ZIP expansion'
                dest = output.joinpath(*path.parts)
                if entry.is_dir():
                    assert entry.file_size == 0, ('Directory with payload', name)
                    assert package.read(entry) == b''
                    dest.mkdir(parents=True, exist_ok=True)
                    directories += 1
                else:
                    dest.parent.mkdir(parents=True, exist_ok=True)
                    # Reading to EOF also validates CRC for every member.
                    with package.open(entry) as src, dest.open('xb') as dst:
                        shutil.copyfileobj(src, dst, 1024 * 1024)
                        assert dst.tell() == entry.file_size, ('Truncated ZIP entry', name)
                    os.chmod(dest, 0o644)
                    files += 1
    return dict(id=artifact['id'], name=artifact['name'], archive=str(archive),
                sizeBytes=artifact['size_in_bytes'], sha256=actual_sha, apiDigest=artifact['digest'],
                apiSizeMatched=True, apiDigestMatched=True, expired=False,
                extractionDirectory=str(archive.parent / target), zipCRC='PASS', safePaths='PASS',
                duplicates=0, symlinks=0, files=files, explicitDirectories=directories,
                totalUncompressedBytes=total, filePermissions='normalized 0644, SDK execution bits set separately')


def exactly(directory, names):
    diff = {p.name for p in directory.iterdir()} ^ set(names)
    assert not diff, (directory.name, 'Missing or extra entries', sorted(diff))


def pins(directory, hashes):
    exactly(directory, hashes)
    for name, expected in hashes.items():
        assert sha256(directory / name) == expected, ('Pinned file hash mismatch', name)


def nonempty(path):
    assert path.is_file() and path.stat().st_size > 0, ('Missing or empty file', path.name)


def verify_sdk(sdk):
    binaries = {'aapt', 'apksigner', 'zipalign', 'dexdump'}
    exactly(sdk, binaries | {'lib', 'lib64', 'cmdline-tools'})
    exactly(sdk / 'lib', {'apksigner.jar'})
    exactly(sdk / 'cmdline-tools', {'verification'})
    pins(sdk / 'cmdline-tools/verification', JARS)
    for name in binaries | {'lib/apksigner.jar'}:
        nonempty(sdk / name)
    assert any(p.is_file() and p.stat().st_size for p in (sdk / 'lib64').rglob('*')), 'Missing SDK libraries'


def verify_reports(candidate, reports):
    originals = candidate / 'test-results'
    copies = reports / 'test-results/testGeelyDebugUnitTest'
    exactly(reports, {'test-results', 'reports'})
    exactly(reports / 'test-results', {'testGeelyDebugUnitTest'})
    exactly(reports / 'reports', {'tests'})
    nonempty(reports / 'reports/tests/testGeelyDebugUnitTest/index.html')
    names = {p.name for p in originals.glob('TEST-*.xml')}
    assert names, 'Missing staged Android XML'
    for directory in (originals, copies):
        exactly(directory, names | ({'binary'} if (directory / 'binary').is_dir() else set()))
    for name in names:
        nonempty(originals / name)
        assert sha256(originals / name) == sha256(copies / name), ('XML copies differ', name)
    return len(names)


def verify_contents(root, args):
    candidate = root / 'candidate'
    exactly(candidate, {APP, NAV, 'previous', 'test-results', 'candidate.json', 'navigator-candidate.json',
                        'python-test-result.json', 'map-protected-pair-verification.json', BOUNDARY} | DEX)
    pins(root / 'baseline', BASELINE)
    pins(candidate / 'previous', PREVIOUS)
    expected_apks = {'candidate/' + APP, 'candidate/' + NAV, 'baseline/' + BASE_NAV}
    expected_apks.update('candidate/previous/' + name for name in PREVIOUS)
    assert {p.relative_to(root).as_posix() for p in root.rglob('*') if p.suffix.lower() == '.apk'} == expected_apks
    verify_sdk(root / 'sdk')
    xml_count = verify_reports(candidate, root / 'test-reports')
    app = load(candidate / 'candidate.json')
    nav = load(candidate / 'navigator-candidate.json')
    tests = load(candidate / 'python-test-result.json')
    pair = load(candidate / 'map-protected-pair-verification.json')
    boundary = load(candidate / BOUNDARY)
    for record in (app, nav, tests):
        assert (record['sourceCommit'], record['sourceTree'], record['ciRunId']) == (
            args.source, args.tree, str(args.run)), 'Candidate provenance mismatch'
        assert 'stagingReference' not in record, 'Unexpected alternate staging reference'
    assert app['orchestratorCommit'] == tests['orchestratorCommit'] == args.orchestrator
    assert (app['package'], app['versionName'], app['versionCode']) == ('ru.natro.statuswidget', VERSION, 208021446)
    assert app['standalone'] is True and app['helperChanged'] is False
    assert app['physicalKx11Verification'] == app['browserVisualVerification'] == 'pending'
    assert (nav['package'], nav['pairVersion'], nav['unsignedFile']) == ('ru.yandex.yandexnavi', VERSION, NAV)
    assert (nav['versionName'], nav['versionCode']) == ('30.3.0 Natro 4.1.3', 739564690)
    assert app['navigator'] == dict(pairRequired=True, versionName=nav['versionName'], versionCode=nav['versionCode'])
    assert (nav['previousVersionName'], nav['previousVersionCode'], nav['previousSha256']) == (
        '30.3.0 Natro 4.1.2', 739564689, PREVIOUS[PREV_NAV])
    assert nav['packagingBaseline'] == dict(versionName='30.3.0 Natro 3.5.8', versionCode=739564639,
                                            sha256=BASELINE[BASE_NAV])
    for name, record, field in ((APP, app, 'natroSha256'), (NAV, nav, 'navigatorSha256')):
        nonempty(candidate / name)
        assert sha256(candidate / name) == record['unsignedSha256'] == pair[field], ('Wrong unsigned APK hash', name)
    assert nav['nativeStartupBoundary'] == boundary and set(boundary['lanes']) == NATIVE
    assert set(nav['changedEntryHashes']) == DEX | {'AndroidManifest.xml'}
    for name in DEX:
        nonempty(candidate / name)
        expected = nav['ciBridgeSha256'] if name == 'classes19.dex' else boundary['lanes'][name]['patchedSha256']
        assert sha256(candidate / name) == nav['changedEntryHashes'][name] == expected, ('Wrong DEX hash', name)
    for result in (app['unitTests'], tests):
        assert result['tests'] > 0 and all(result[k] == 0 for k in ('failures', 'errors', 'skipped'))
    assert tests['tests'] == len(set(tests['passedTestIds'])) == len(tests['passedTestIds'])
    assert app['unitTests']['tests'] >= 3521 and tests['tests'] >= 831
    assert 'test_turn_perspective.TurnPerspectiveTest.test_projection_and_lane_handoff' in tests['passedTestIds']
    assert tests['renewal'] and any(x.endswith('.test_410_requires_stable_409_and_new_bridge')
                                    for x in tests['passedTestIds']), 'Missing CI test evidence'
    required = {
        "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_413_requires_stable_412_and_new_bridge",
        "test_hud_factory_placement.HudFactoryPlacementTest.test_cluster_transparent_corner_and_hud_camera_at_cursor",
        "test_maneuver_metric_spacing.MetricSpacingTest.test_main_card_and_native_map_receive_the_same_metric_separator",
        "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_412_requires_stable_411_and_new_bridge",
        "test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_replacement_411_two_timed_out_clients_and_late_success",
        "test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_replacement_411_scan_summary_has_no_peer_data",
        "test_map_surface_primer.MapSurfacePrimerTest.test_initial_clear_completion_and_all_native_failure_stages",
        "test_map_visibility_recovery.MapVisibilityRecoveryTests.test_late_egl_clear_after_dispatch_on_both_displays",
        "test_map_visibility_recovery.MapVisibilityRecoveryTests.test_unsent_local_update_is_not_a_producer_frame",
        "test_cluster_cold_lease.ClusterColdLeaseTest.test_stale_callbacks_cannot_destroy_replacement",
        "test_hud_factory_placement.HudFactoryPlacementTest.test_far_signal_rechecks_the_whole_arm_before_revealing_the_texture",
        "test_turn_relocation.TestTurnRelocation.test_relocate_after_callback_once_and_revalidate_every_reservation",
        "test_guidance_refresh.GuidanceRefreshTest.test_freshness_budget_and_lifecycle",
        "test_music_bootstrap_replay.MusicBootstrapReplayTest.test_preparation_preserves_attempt_and_deadline_during_network_loss",
        "test_music_target_selection.MusicTargetSelectionTest.test_cold_target_duplicate_tokens_and_original_boot_owner",
        "test_music_wave_provenance_capture.MusicWaveProvenanceCaptureTest.test_production_capture_keeps_queue_history_separate_from_current_process",
        "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_411_requires_stable_410_and_new_bridge",
        "test_prepared_close_turn.PreparedCloseTurnTest.test_four_short_windows_and_image_conflict",
        "test_prepared_close_turn.PreparedCloseTurnTest.test_only_advance_to_a_close_turn_can_expedite_the_first_pass",
        "test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_replacement_410_classic_keeps_early_le_and_late_progress",
        "test_ancs_c5_priority.AncsC5PriorityReplay.test_field410_catalog_waits_for_busy_slot_without_blocking_ancs",
        "test_compiled_editor_catalog.EditorCatalogTest.test_generated_switch_and_dynamic_values",
        "test_compiled_editor_catalog.EditorCatalogTest.test_crash_file_lookup_runs_after_worker_dispatch",
    }
    missing = required.difference(tests['passedTestIds'])
    assert not missing, ('Missing 4.1.3 regression checks', sorted(missing))
    return dict(packagingBaseline=BASELINE, previous=PREVIOUS, verificationJars=JARS,
                unsignedSha256={APP: app['unsignedSha256'], NAV: nav['unsignedSha256']},
                androidXml=dict(reports=xml_count, identicalCopies=2), uniquePythonTestIds=tests['tests'])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ('root', 'metadata', 'output'):
        parser.add_argument('--' + name, type=Path, required=True)
    for name in ('source', 'tree', 'orchestrator'):
        parser.add_argument('--' + name, required=True)
    parser.add_argument('--run', type=int, required=True)
    parser.add_argument('--attempt', type=int, default=1)
    parser.add_argument('--version', choices=[VERSION], default=VERSION)
    args = parser.parse_args()
    assert args.run > 0 and args.attempt > 0
    for value in (args.source, args.tree, args.orchestrator):
        assert re.fullmatch('[0-9a-f]{40}', value), 'Full source, tree and workflow SHAs required'
    assert not os.path.lexists(args.output) and args.output.parent.is_dir(), 'Expected a new output file'
    raw = args.metadata.read_bytes()
    data = json.loads(raw, object_pairs_hook=unique_fields)
    specs = check_metadata(args, data)
    run = data['run']
    inputs = []
    for artifact in data['artifacts']['artifacts']:
        target = specs[artifact['name']]
        assert not os.path.lexists(args.root / target), ('Refuse to overwrite extraction', target)
        choices = (args.root / (target + '.zip'), args.root / (artifact['name'] + '.zip'))
        paths = [p for p in choices if os.path.lexists(p)]
        assert len(paths) == 1 and not paths[0].is_symlink() and paths[0].is_file(), ('Expected one ZIP', choices)
        with paths[0].open('rb') as stream:
            check_archive(stream, artifact)
        inputs.append((paths[0], artifact, target))
    # Validate the entire set before exposing candidate, sdk, test-reports or baseline.
    with tempfile.TemporaryDirectory(prefix='.verify-413-', dir=args.root) as workspace:
        stage = Path(workspace)
        results = [extract(path, item, stage, target) for path, item, target in inputs]
        evidence = verify_contents(stage, args)
        report = dict(status='PASS', verifiedAt=datetime.now(timezone.utc).isoformat(),
                      repository=REPO, ciRunId=run['id'], ciRunAttempt=run['run_attempt'],
                      ciRunNumber=run['run_number'], ciConclusion=run['conclusion'], orchestratorCommit=run['head_sha'],
                      sourceCommit=args.source, sourceTree=args.tree, version=VERSION,
                      candidateProvenanceMatched=True, metadataPath=str(args.metadata),
                      metadataSha256=hashlib.sha256(raw).hexdigest(), verifierSha256=sha256(Path(__file__)),
                      artifacts=results, **evidence,
                      scope='API metadata, archive size, SHA256, CRC, safe extraction, composition, provenance, '
                            'pinned files and matching XML copies. Test recount, APK inspection and signing are separate.')
        for target in specs.values():
            assert not os.path.lexists(args.root / target), ('Refuse to overwrite extraction', target)
            (stage / target).rename(args.root / target)
    output = json.dumps(report, indent=2)
    with args.output.open('x', encoding='utf-8') as stream:
        stream.write(output + '\n')
    print(output)


if __name__ == '__main__':
    main()
