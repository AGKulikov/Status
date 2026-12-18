"""Reject mismatched release evidence without weakening the full CI requirement."""
from pathlib import Path
import copy
import json
import hashlib
from zipfile import ZipFile
import tempfile

import verify_release_summary_401 as summary
import independent_apk_review as reviewer

SOURCE, TREE, ORCHESTRATOR, RUN = 'a' * 40, 'b' * 40, 'c' * 40, '123'
COUNTS = dict(tests=len(summary.REQUIRED_ANDROID_TESTS), failures=0, errors=0, skipped=0)
PYTHON_COUNTS = dict(COUNTS, tests=len(summary.REQUIRED_REGRESSION_TESTS))
PAIR = dict(schema=1, capabilityBit=17, capabilityValue=131072, message=23,
            checks=dict.fromkeys(summary.PAIR_CHECKS, True), verifiedPaths=['synthetic'],
            physicalKx11Verification='pending')
PROVENANCE = dict(sourceCommit=SOURCE, sourceTree=TREE, ciRunId=RUN)
REQUIRED_PAIR = dict(pairRequired=True, versionName="30.3.0 Natro 4.0.1", versionCode=739564678)
VERIFIED = dict(certificateSha256=summary.CERT, signatureV2=True, signatureV3=True,
                zipalign16KiB=True, installOverMetadataVerified=True,
                physicalKx11Verification='pending')
RECORDS = dict(
    candidate=dict(PROVENANCE, orchestratorCommit=ORCHESTRATOR, unitTests=COUNTS,
                   helperChanged=False, standalone=True, navigator=REQUIRED_PAIR, unsignedSha256='f' * 64),
    natro=dict(PROVENANCE, **VERIFIED, orchestratorCommit=ORCHESTRATOR,
               unitTests=COUNTS, helperChanged=False, signerCount=1,
               navigator=REQUIRED_PAIR, navigatorPairRequired=True,
               versionName='4.0.1', versionCode=208021434,
               signedApk='Natro-4.0.1-signed.apk', signedSha256='d' * 64,
               previous=dict(versionName='4.0.0', versionCode=208021433,
                 sha256='f2e233e8bae8ae0bcb37e4ef0d91423ca0c7120a529e401e88333071d7640057')),
    navigator=dict(PROVENANCE, **VERIFIED, exactApi28=True,
               unsignedSha256='1' * 64,
               versionName='30.3.0 Natro 4.0.1', versionCode=739564678,
               apk='Navigator-30.3.0-Natro-4.0.1-signed.apk', sha256='e' * 64,
               previousVersionName='30.3.0 Natro 4.0.0', previousVersionCode=739564677,
               previousSha256='f67e59fd1394edd3dc09974e2607c749d702581fa1d51412127cb9615a1314cb'),
    python=dict(PROVENANCE, orchestratorCommit=ORCHESTRATOR, **PYTHON_COUNTS,
                passedTestIds=list(summary.REQUIRED_REGRESSION_TESTS),
                renewal=dict(passedChecks=summary.RENEWAL_CHECKS.copy(),
                             payloadSha256={name: hashlib.sha256(name.encode()).hexdigest()
                                            for name in summary.RENEWAL_FILES},
                             androidNdk="27.3.13750724", rustVersion="1.96.0",
                             rustTarget="aarch64-linux-android", androidApi=28)),
    unsigned_pair=dict(PAIR, natroSha256='f' * 64, navigatorSha256='1' * 64),
    signed_pair=dict(PAIR, natroSha256='d' * 64, navigatorSha256='e' * 64))

def fixture(parent, change=None):
    candidate, release = parent / 'candidate', parent / 'release'
    candidate.mkdir(); release.mkdir(); (candidate / 'test-results').mkdir()
    records = copy.deepcopy(RECORDS)
    if change:
        change(records)
    for apk in (candidate / "Natro-4.0.1-unsigned.apk", release / "Natro-4.0.1-signed.apk"):
        with ZipFile(apk, "w") as archive:
            for name in summary.RENEWAL_FILES:
                if apk.parent == release and records.get("missing_file") == name:
                    continue
                data = "bad" if apk.parent == release and records.get("bad_file") == name else name
                archive.writestr(name, data)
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
    ('missing_renewal', lambda x: x['python'].pop('renewal')),
    ('skipped_renewal_check', lambda x: x['python']['renewal']['passedChecks'].pop()),
    ('wrong_ndk', lambda x: x['python']['renewal'].update(androidNdk='27.0.0')),
    ('wrong_arch', lambda x: x['python']['renewal'].update(rustTarget='x86_64-linux-android')),
    ('wrong_rust', lambda x: x['python']['renewal'].update(rustVersion='1.95.0')),
    ('changed_renewal_library', lambda x: x.update(bad_file=summary.RENEWAL_FILES[0])),
    ('missing_portal_library', lambda x: x.update(missing_file=summary.RENEWAL_FILES[1])),
    ('missing_credits', lambda x: x.update(missing_file=summary.RENEWAL_FILES[2])),
    ('missing_required_pair', lambda x: x['candidate'].pop('navigator')),
    ('wrong_required_pair', lambda x: x['candidate']['navigator'].update(versionCode=739564677)),
    ('misleading_pair_report', lambda x: x['natro'].update(navigatorPairRequired=False)),
    ('source', lambda x: x['navigator'].update(sourceCommit='0' * 40)),
    ('tree', lambda x: x['candidate'].update(sourceTree='0' * 40)),
    ('orchestrator', lambda x: x['natro'].update(orchestratorCommit='0' * 40)),
    ('run', lambda x: x['python'].update(ciRunId='124')),
    ('duplicate_test_id', lambda x: x['python'].update(passedTestIds=[summary.REQUIRED_REGRESSION_TESTS[0]] * PYTHON_COUNTS['tests'])),
    ('python_skip', lambda x: x['python'].update(skipped=1)),
    ('android_count', lambda x: x['candidate'].update(unitTests=dict(COUNTS, tests=COUNTS['tests'] + 1))),
    ('natro_version', lambda x: x['natro'].update(versionCode=208021433)),
    ('nav_version', lambda x: x['navigator'].update(versionName='30.3.0 Natro 4.0.0')),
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
    for key in ('sourceCommit', 'buildRunId', 'installOverNatroVersion', 'navigatorSignedSha256', 'musicChanged', 'protectedAreasIpc', 'renewal'):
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
service = reviewer.SERVICE_PERMISSION
rows = [
    "permission: " + service,
    "uses-permission: name='" + service + "'",
    "uses-permission: name='android.permission.CHANGE_WIFI_MULTICAST_STATE'",
]
tree = f"""    E: permission (line=91)
      A: android:name(0x01010003)="{service}" (Raw: "{service}")
      A: android:protectionLevel(0x01010009)=(type 0x11)0x2
"""
assert reviewer.permission_delta("natro", rows, rows[::-1], tree) == []
assert reviewer.permission_delta("navigator", [], [], "") == []
for permissions, xml in [(rows[:-1], tree), (rows + rows, tree),
                         (rows + ["uses-permission: name='android.permission.CAMERA'"], tree),
                         (rows, tree * 2), (rows, tree.replace("0x2", "0x1"))]:
    try:
        reviewer.permission_delta("natro", rows, permissions, xml)
    except ValueError:
        pass
    else:
        raise AssertionError("Permission change or protection downgrade was accepted")
print(f"PASS: valid 4.0.1 pair, {len(CASES)} rejected evidence mutations, 7 summary mutations and 5 permission changes")
