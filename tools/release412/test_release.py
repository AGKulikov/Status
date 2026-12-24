"""Reject mismatched release evidence without weakening the full CI requirement."""
from pathlib import Path
import copy
import json
import hashlib
from zipfile import ZipFile
import tempfile

import verify_release_summary_412 as summary
import independent_apk_review as reviewer
from sign_release import check_candidate

SOURCE, TREE, ORCHESTRATOR, RUN = 'a' * 40, 'b' * 40, 'c' * 40, '123'
COUNTS = dict(tests=3507, failures=0, errors=0, skipped=0)
PYTHON_COUNTS = dict(COUNTS, tests=828)
PASSING_IDS = list(summary.REQUIRED_REGRESSION_TESTS)
PASSING_IDS.extend(f'fixture.other.test_{i}' for i in range(PYTHON_COUNTS['tests'] - len(PASSING_IDS)))
PAIR = dict(schema=1, capabilityBit=17, capabilityValue=131072, message=23,
            checks=dict.fromkeys(summary.PAIR_CHECKS, True), verifiedPaths=['synthetic'],
            physicalKx11Verification='pending')
PROVENANCE = dict(sourceCommit=SOURCE, sourceTree=TREE, ciRunId=RUN)
REQUIRED_PAIR = dict(pairRequired=True, versionName="30.3.0 Natro 4.1.2", versionCode=739564689)
VERIFIED = dict(certificateSha256=summary.CERT, signatureV2=True, signatureV3=True,
                zipalign16KiB=True, installOverMetadataVerified=True,
                physicalKx11Verification='pending')
APP = dict(PROVENANCE, orchestratorCommit=ORCHESTRATOR, unitTests=COUNTS,
           helperChanged=False, standalone=True, navigator=REQUIRED_PAIR,
           package='ru.natro.statuswidget', versionName='4.1.2', versionCode=208021445,
           physicalKx11Verification='pending')
NAV = dict(PROVENANCE, package='ru.yandex.yandexnavi', pairVersion='4.1.2',
           versionName='30.3.0 Natro 4.1.2', versionCode=739564689,
           unsignedFile='Navigator-30.3.0-Natro-4.1.2-unsigned.apk',
           previousVersionName='30.3.0 Natro 4.1.1', previousVersionCode=739564688,
           previousSha256='7b4df32fe533c63a7fb4e814be2616c73246561c8a4cb1ad82a5a80239476b57',
           packagingBaseline=dict(versionName='30.3.0 Natro 3.5.8', versionCode=739564639,
               sha256='364e1cd52edf67cf1a735cc589ecfe54db80cccfd8f7a3858485ea489a1ad778'))
RECORDS = dict(
    candidate=copy.deepcopy(APP),
    nav_candidate=copy.deepcopy(NAV),
    natro=dict(APP, **VERIFIED, signerCount=1, navigatorPairRequired=True,
               signedApk='Natro-4.1.2-signed.apk',
               previous=dict(package='ru.natro.statuswidget', versionName='4.1.1', versionCode=208021444,
                 sha256='4554c2154c81063effb4b62ff57092396ee7f7e04aec8e20a76ccec67290b891')),
    navigator=dict(NAV, **VERIFIED, exactApi28=True, apk='Navigator-30.3.0-Natro-4.1.2-signed.apk'),
    python=dict(PROVENANCE, orchestratorCommit=ORCHESTRATOR, **PYTHON_COUNTS,
                passedTestIds=PASSING_IDS,
                renewal=dict(passedChecks=summary.RENEWAL_CHECKS.copy(),
                             payloadSha256={name: hashlib.sha256(name.encode()).hexdigest()
                                            for name in summary.RENEWAL_FILES},
                             androidNdk="27.3.13750724", rustVersion="1.96.0",
                             rustTarget="aarch64-linux-android", androidApi=28)),
    unsigned_pair=copy.deepcopy(PAIR), signed_pair=copy.deepcopy(PAIR))


def fixture(parent, change=None):
    candidate, release = parent / 'candidate', parent / 'release'
    candidate.mkdir()
    release.mkdir()
    (candidate / 'test-results').mkdir()
    records = copy.deepcopy(RECORDS)
    for directory, kind in ((candidate, 'unsigned'), (release, 'signed')):
        natro = directory / f"Natro-4.1.2-{kind}.apk"
        navigator = directory / f"Navigator-30.3.0-Natro-4.1.2-{kind}.apk"
        with ZipFile(natro, "w") as archive:
            for name in summary.RENEWAL_FILES:
                archive.writestr(name, name)
            archive.writestr("kind", kind)
        navigator.write_bytes(kind.encode())
        natro_hash, nav_hash = summary.sha256(natro), summary.sha256(navigator)
        records[kind + '_pair'].update(natroSha256=natro_hash, navigatorSha256=nav_hash)
        if kind == 'unsigned':
            records['candidate']['unsignedSha256'] = records['natro']['unsignedSha256'] = natro_hash
            records['nav_candidate']['unsignedSha256'] = records['navigator']['unsignedSha256'] = nav_hash
        else:
            records['natro']['signedSha256'] = natro_hash
            records['navigator']['sha256'] = nav_hash
    if change:
        change(records)
    if 'bad_file' in records or 'missing_file' in records:
        with ZipFile(release / "Natro-4.1.2-signed.apk", "w") as archive:
            for name in summary.RENEWAL_FILES:
                if records.get("missing_file") != name:
                    archive.writestr(name, "bad" if records.get("bad_file") == name else name)
    if 'tamper' in records:
        (parent / records['tamper']).write_bytes(b'different')
    for key, path in [('candidate', candidate / 'candidate.json'),
                      ('nav_candidate', candidate / 'navigator-candidate.json'),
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
    # A single additional synthetic suite exercises the release count gate
    # without writing thousands of XML files for every mutation.
    filler = records["candidate"]["unitTests"]["tests"] - len(summary.REQUIRED_ANDROID_TESTS)
    cases = ''.join(f'<testcase classname="other.Suite" name="scenario{i}"/>' for i in range(filler))
    (candidate / 'test-results/TEST-rest.xml').write_text(
        f'<testsuite name="other.Suite" tests="{filler}" failures="0" errors="0" skipped="0">'
        f'{cases}</testsuite>')
    return candidate, release

CASES = [
    ('short_android_suite', lambda x: [x[r].update(unitTests=dict(COUNTS, tests=3506))
                                      for r in ('candidate', 'natro')]),
    ('short_python_suite', lambda x: x['python'].update(tests=827, passedTestIds=PASSING_IDS[:827])),
    ('tamper_unsigned_navigator', lambda x: x.update(tamper='candidate/Navigator-30.3.0-Natro-4.1.2-unsigned.apk')),
    ('tamper_signed_navigator', lambda x: x.update(tamper='release/Navigator-30.3.0-Natro-4.1.2-signed.apk')),
    ('old_staging_reference', lambda x: x['navigator'].update(stagingReference='3.9.9')),
    ('ci_staging_reference', lambda x: x['nav_candidate'].update(stagingReference='3.9.9')),
    ('wrong_baseline', lambda x: x['nav_candidate']['packagingBaseline'].update(sha256='0' * 64)),
    ('wrong_candidate', lambda x: x['nav_candidate'].update(previousVersionCode=739564677)),
    ('wrong_natro_package', lambda x: x['candidate'].update(package='other')),
    ('wrong_previous_package', lambda x: x['natro']['previous'].update(package='other')),
    ('wrong_navigation_package', lambda x: x['nav_candidate'].update(package='other')),
    ('wrong_pair_version', lambda x: x['nav_candidate'].update(pairVersion='4.1.1')),
    ('missing_renewal', lambda x: x['python'].pop('renewal')),
    ('skipped_renewal_check', lambda x: x['python']['renewal']['passedChecks'].pop()),
    ('wrong_ndk', lambda x: x['python']['renewal'].update(androidNdk='27.0.0')),
    ('wrong_arch', lambda x: x['python']['renewal'].update(rustTarget='x86_64-linux-android')),
    ('wrong_rust', lambda x: x['python']['renewal'].update(rustVersion='1.95.0')),
    ('changed_renewal_library', lambda x: x.update(bad_file=summary.RENEWAL_FILES[0])),
    ('missing_portal_library', lambda x: x.update(missing_file=summary.RENEWAL_FILES[1])),
    ('missing_credits', lambda x: x.update(missing_file=summary.RENEWAL_FILES[2])),
    ('missing_required_pair', lambda x: x['candidate'].pop('navigator')),
    ('wrong_required_pair', lambda x: x['candidate']['navigator'].update(versionCode=739564688)),
    ('misleading_pair_report', lambda x: x['natro'].update(navigatorPairRequired=False)),
    ('source', lambda x: x['navigator'].update(sourceCommit='0' * 40)),
    ('tree', lambda x: x['candidate'].update(sourceTree='0' * 40)),
    ('orchestrator', lambda x: x['natro'].update(orchestratorCommit='0' * 40)),
    ('run', lambda x: x['python'].update(ciRunId='124')),
    ('duplicate_test_id', lambda x: x['python'].update(passedTestIds=[summary.REQUIRED_REGRESSION_TESTS[0]] * PYTHON_COUNTS['tests'])),
    ('python_skip', lambda x: x['python'].update(skipped=1)),
    ('android_count', lambda x: x['candidate'].update(unitTests=dict(COUNTS, tests=COUNTS['tests'] + 1))),
    ('natro_version', lambda x: x['natro'].update(versionCode=208021444)),
    ('nav_version', lambda x: x['navigator'].update(versionName='30.3.0 Natro 4.1.1')),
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
pins = json.loads(Path(__file__).with_name('inputs.json').read_text())
check_candidate(APP, NAV, pins, SOURCE, TREE, ORCHESTRATOR, RUN)
for key, wrong in (('stagingReference', '3.9.9'), ('previousVersionCode', 739564677),
                   ('previousSha256', 'a' * 64), ('pairVersion', '4.1.1')):
    try:
        check_candidate(APP, dict(NAV, **{key: wrong}), pins, SOURCE, TREE, ORCHESTRATOR, RUN)
    except ValueError:
        pass
    else:
        raise AssertionError('Unsafe pre-signing input accepted: ' + key)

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
print(f"PASS: valid 4.1.2 pair, {len(CASES)} rejected evidence mutations, 7 summary mutations and 5 permission changes, 4 pre-signing input changes")
