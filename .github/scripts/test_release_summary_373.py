"""Reject mismatched release evidence without weakening the full CI requirement."""
from pathlib import Path
import copy
import importlib.util
import json
import tempfile

HERE = Path(__file__).parent

def module(name, filename):
    spec = importlib.util.spec_from_file_location(name, HERE / filename)
    value = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(value)
    return value

summary = module('summary373', 'verify_release_summary_373.py')
readback = module('readback373', 'read_back_public_351.py')
SOURCE, TREE, ORCHESTRATOR, RUN = 'a' * 40, 'b' * 40, 'c' * 40, '123'
COUNTS = dict(tests=3, failures=0, errors=0, skipped=0)
PAIR = dict(schema=1, capabilityBit=17, capabilityValue=131072, message=23,
            checks=dict.fromkeys(summary.PAIR_CHECKS, True), verifiedPaths=['synthetic'],
            physicalKx11Verification='pending')
PROVENANCE = dict(sourceCommit=SOURCE, sourceTree=TREE, ciRunId=RUN)
REQUIRED_PAIR = dict(pairRequired=True, versionName="30.3.0 Natro 3.7.3", versionCode=739564650)
VERIFIED = dict(certificateSha256=summary.CERT, signatureV2=True, signatureV3=True,
                zipalign16KiB=True, installOverMetadataVerified=True,
                physicalKx11Verification='pending')
RECORDS = dict(
    candidate=dict(PROVENANCE, orchestratorCommit=ORCHESTRATOR, unitTests=COUNTS,
                   helperChanged=False, standalone=True, navigator=REQUIRED_PAIR, unsignedSha256='f' * 64),
    natro=dict(PROVENANCE, **VERIFIED, orchestratorCommit=ORCHESTRATOR,
               unitTests=COUNTS, helperChanged=False, signerCount=1,
               navigator=REQUIRED_PAIR, navigatorPairRequired=True,
               versionName='3.7.3', versionCode=208021406,
               signedApk='Natro-3.7.3-signed.apk', signedSha256='d' * 64,
               previous=dict(versionName='3.7.2', versionCode=208021405,
                 sha256='245a5927c2ebff5adaaa49b96c7952ed4cc38e58b4961e8d9e4566b7b754ad04')),
    navigator=dict(PROVENANCE, **VERIFIED, exactApi28=True,
               unsignedSha256='1' * 64,
               versionName='30.3.0 Natro 3.7.3', versionCode=739564650,
               apk='Navigator-30.3.0-Natro-3.7.3-signed.apk', sha256='e' * 64,
               previousVersionName='30.3.0 Natro 3.7.2', previousVersionCode=739564649,
               previousSha256='e57c3c00cd349bda4f6ed1d7fa0acab5b4dff5d81fa4f0270896ff7aab83a0eb'),
    python=dict(PROVENANCE, orchestratorCommit=ORCHESTRATOR, **COUNTS),
    unsigned_pair=dict(PAIR, natroSha256='f' * 64, navigatorSha256='1' * 64),
    signed_pair=dict(PAIR, natroSha256='d' * 64, navigatorSha256='e' * 64))

def fixture(parent, change=None):
    candidate, release = parent / 'candidate', parent / 'release'
    candidate.mkdir(); release.mkdir(); (candidate / 'test-results').mkdir()
    records = copy.deepcopy(RECORDS)
    if change:
        change(records)
    for key, path in [('candidate', candidate / 'candidate.json'),
                      ('natro', release / 'release-report.json'),
                      ('navigator', release / 'navigator-release-report.json'),
                      ('unsigned_pair', candidate / 'map-protected-pair-verification.json'),
                      ('signed_pair', release / 'map-protected-pair-verification.json'),
                      ('python', candidate / 'python-test-result.json')]:
        path.write_text(json.dumps(records[key]))
    (candidate / 'test-results/TEST-a.xml').write_text(
        '<testsuite name="synthetic" tests="3" failures="0" errors="0" skipped="0"/>')
    return candidate, release

CASES = [
    ('missing_required_pair', lambda x: x['candidate'].pop('navigator')),
    ('wrong_required_pair', lambda x: x['candidate']['navigator'].update(versionCode=739564649)),
    ('misleading_pair_report', lambda x: x['natro'].update(navigatorPairRequired=False)),
    ('source', lambda x: x['navigator'].update(sourceCommit='0' * 40)),
    ('tree', lambda x: x['candidate'].update(sourceTree='0' * 40)),
    ('orchestrator', lambda x: x['natro'].update(orchestratorCommit='0' * 40)),
    ('run', lambda x: x['python'].update(ciRunId='124')),
    ('python_skip', lambda x: x['python'].update(skipped=1)),
    ('android_count', lambda x: x['candidate'].update(unitTests=dict(COUNTS, tests=4))),
    ('natro_version', lambda x: x['natro'].update(versionCode=208021405)),
    ('nav_version', lambda x: x['navigator'].update(versionName='30.3.0 Natro 3.7.2')),
    ('previous_natro', lambda x: x['natro']['previous'].update(sha256='0' * 64)),
    ('previous_nav', lambda x: x['navigator'].update(previousSha256='0' * 64)),
    ('signer', lambda x: x['navigator'].update(certificateSha256='0' * 64)),
    ('helper_changed', lambda x: x['candidate'].update(helperChanged=True)),
    ('false_field', lambda x: x['navigator'].update(physicalKx11Verification='passed')),
    ('v2_missing', lambda x: x['natro'].pop('signatureV2')),
    ('v3_false', lambda x: x['navigator'].update(signatureV3=False)),
    ('zipalign_false', lambda x: x['natro'].update(zipalign16KiB=False)),
    ('installover_false', lambda x: x['navigator'].update(installOverMetadataVerified=False)),
    ('multiple_signers', lambda x: x['natro'].update(signerCount=2)),
    ('api28_missing', lambda x: x['navigator'].pop('exactApi28')),
    ('old_ipc_bit', lambda x: x['unsigned_pair'].update(capabilityBit=15, capabilityValue=32768)),
    ('wrong_ipc_message', lambda x: x['signed_pair'].update(message=22)),
    ('wrong_unsigned_pair', lambda x: x['unsigned_pair'].update(navigatorSha256='0' * 64)),
    ('wrong_signed_pair', lambda x: x['signed_pair'].update(natroSha256='0' * 64)),
    ('missing_ipc_method_path', lambda x: x['signed_pair']['checks'].update(navigatorGeometryApply=False)),
    ('changed_ipc_call_paths', lambda x: x['signed_pair'].update(verifiedPaths=['different'])),
    ('ipc_false_field', lambda x: x['signed_pair'].update(physicalKx11Verification='passed')),
]
with tempfile.TemporaryDirectory() as directory:
    candidate, release = fixture(Path(directory))
    expected, suites = summary.expected_summary(candidate, release, SOURCE, TREE, ORCHESTRATOR, RUN)
    summary.verify_summary(expected, expected, suites)
    assert expected['musicChanged'] is False and len(expected['releaseApks']) == 2
    for key in ('sourceCommit', 'buildRunId', 'installOverNatroVersion', 'navigatorSignedSha256', 'musicChanged', 'protectedAreasIpc'):
        bad = dict(expected, **{key: 'bad'})
        try:
            summary.verify_summary(bad, expected, suites)
        except ValueError:
            pass
        else:
            raise AssertionError('Unsafe summary accepted: ' + key)
for name, change in CASES:
    with tempfile.TemporaryDirectory() as directory:
        candidate, release = fixture(Path(directory), change)
        try:
            summary.expected_summary(candidate, release, SOURCE, TREE, ORCHESTRATOR, RUN)
        except ValueError:
            pass
        else:
            raise AssertionError('Unsafe evidence accepted: ' + name)
assert readback.targets_for('3.7.3')['natro'][:4] == ('ru.natro.statuswidget', 208021406, '3.7.3', 'Natro-3.7.3-signed.apk')
assert readback.targets_for('3.7.3')['navigator'][:4] == ('ru.yandex.yandexnavi', 739564650, '30.3.0 Natro 3.7.3', 'Navigator-30.3.0-Natro-3.7.3-signed.apk')
assert set(readback.targets_for('3.7.3')) == {'natro', 'navigator'}
assert readback.target_tag('natro', '3.7.3') == readback.target_tag('navigator', '3.7.3') == 'natro-v3.7.3'
print(f'PASS: valid pair, {len(CASES)} rejected evidence mutations, 6 rejected summary mutations; pair-only public targets')
