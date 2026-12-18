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

summary = module('summary399', 'verify_release_summary_399.py')
readback = module('readback376', 'read_back_public_351.py')
SOURCE, TREE, ORCHESTRATOR, RUN = 'a' * 40, 'b' * 40, 'c' * 40, '123'
COUNTS = dict(tests=len(summary.REQUIRED_ANDROID_TESTS), failures=0, errors=0, skipped=0)
PYTHON_COUNTS = dict(COUNTS, tests=len(summary.REQUIRED_REGRESSION_TESTS))
PAIR = dict(schema=1, capabilityBit=17, capabilityValue=131072, message=23,
            checks=dict.fromkeys(summary.PAIR_CHECKS, True), verifiedPaths=['synthetic'],
            physicalKx11Verification='pending')
PROVENANCE = dict(sourceCommit=SOURCE, sourceTree=TREE, ciRunId=RUN)
REQUIRED_PAIR = dict(pairRequired=True, versionName="30.3.0 Natro 3.9.9", versionCode=739564676)
VERIFIED = dict(certificateSha256=summary.CERT, signatureV2=True, signatureV3=True,
                zipalign16KiB=True, installOverMetadataVerified=True,
                physicalKx11Verification='pending')
RECORDS = dict(
    candidate=dict(PROVENANCE, orchestratorCommit=ORCHESTRATOR, unitTests=COUNTS,
                   helperChanged=False, standalone=True, navigator=REQUIRED_PAIR, unsignedSha256='f' * 64),
    natro=dict(PROVENANCE, **VERIFIED, orchestratorCommit=ORCHESTRATOR,
               unitTests=COUNTS, helperChanged=False, signerCount=1,
               navigator=REQUIRED_PAIR, navigatorPairRequired=True,
               versionName='3.9.9', versionCode=208021432,
               signedApk='Natro-3.9.9-signed.apk', signedSha256='d' * 64,
               previous=dict(versionName='3.9.8', versionCode=208021431,
                 sha256='7633ec48c872013ca9f16b0e66469e5ef4e3bbd8ff929bc746714c6ba64710e8')),
    navigator=dict(PROVENANCE, **VERIFIED, exactApi28=True,
               unsignedSha256='1' * 64,
               versionName='30.3.0 Natro 3.9.9', versionCode=739564676,
               apk='Navigator-30.3.0-Natro-3.9.9-signed.apk', sha256='e' * 64,
               previousVersionName='30.3.0 Natro 3.9.8', previousVersionCode=739564675,
               previousSha256='c7734a557b6639ef092587a767a4628ca2c7b62226531168dfaec1bfdc9c9dfe'),
    python=dict(PROVENANCE, orchestratorCommit=ORCHESTRATOR, **PYTHON_COUNTS,
                passedTestIds=list(summary.REQUIRED_REGRESSION_TESTS)),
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
    for i, (name, method) in enumerate(records.get("android", summary.REQUIRED_ANDROID_TESTS)):
        (candidate / f'test-results/TEST-{i}.xml').write_text(
            f'<testsuite name="{name}.{i}" tests="1" failures="0" errors="0" skipped="0">'
            f'<testcase classname="{name}" name="{method}"/></testsuite>')
    return candidate, release

CASES = [
    ('missing_required_pair', lambda x: x['candidate'].pop('navigator')),
    ('wrong_required_pair', lambda x: x['candidate']['navigator'].update(versionCode=739564675)),
    ('misleading_pair_report', lambda x: x['natro'].update(navigatorPairRequired=False)),
    ('source', lambda x: x['navigator'].update(sourceCommit='0' * 40)),
    ('tree', lambda x: x['candidate'].update(sourceTree='0' * 40)),
    ('orchestrator', lambda x: x['natro'].update(orchestratorCommit='0' * 40)),
    ('run', lambda x: x['python'].update(ciRunId='124')),
    ('duplicate_test_id', lambda x: x['python'].update(passedTestIds=[summary.REQUIRED_REGRESSION_TESTS[0]] * PYTHON_COUNTS['tests'])),
    ('python_skip', lambda x: x['python'].update(skipped=1)),
    ('android_count', lambda x: x['candidate'].update(unitTests=dict(COUNTS, tests=COUNTS['tests'] + 1))),
    ('natro_version', lambda x: x['natro'].update(versionCode=208021431)),
    ('nav_version', lambda x: x['navigator'].update(versionName='30.3.0 Natro 3.9.8')),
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
def replace_test_id(index):
    def mutate(records):
        records['python']['passedTestIds'][index] = 'unrelated.passing_test'
    return mutate

CASES.extend((f'missing_{case}', replace_test_id(i))
             for i, case in enumerate(summary.REQUIRED_REGRESSION_TESTS))
def replace_android_id(index):
    def mutate(records):
        cases = list(summary.REQUIRED_ANDROID_TESTS)
        cases[index] = (cases[index][0], 'anotherMethod')
        records['android'] = cases
    return mutate

CASES.extend((f'missing_{case}', replace_android_id(i))
             for i, case in enumerate(summary.REQUIRED_ANDROID_TESTS))
for name, change in CASES:
    with tempfile.TemporaryDirectory() as directory:
        candidate, release = fixture(Path(directory), change)
        try:
            summary.expected_summary(candidate, release, SOURCE, TREE, ORCHESTRATOR, RUN)
        except ValueError:
            pass
        else:
            raise AssertionError('Unsafe evidence accepted: ' + name)
assert readback.targets_for('3.9.8')['natro'][1] == 208021431
assert readback.targets_for('3.9.8')['navigator'][1] == 739564675
assert readback.targets_for('3.9.9')['natro'][:4] == ('ru.natro.statuswidget', 208021432, '3.9.9', 'Natro-3.9.9-signed.apk')
assert readback.targets_for('3.9.9')['navigator'][:4] == ('ru.yandex.yandexnavi', 739564676, '30.3.0 Natro 3.9.9', 'Navigator-30.3.0-Natro-3.9.9-signed.apk')
assert set(readback.targets_for('3.9.9')) == {'natro', 'navigator'}
assert readback.target_tag('natro', '3.9.9') == readback.target_tag('navigator', '3.9.9') == 'natro-v3.9.9'
print(f'PASS: valid pair, {len(CASES)} rejected evidence mutations, 6 rejected summary mutations; pair-only public targets')
