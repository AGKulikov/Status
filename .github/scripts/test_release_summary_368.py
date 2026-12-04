from pathlib import Path
import importlib.util,copy,json,tempfile,hashlib
root=Path(__file__).parent
spec=importlib.util.spec_from_file_location('summary368',root/'verify_release_summary_368.py');mod=importlib.util.module_from_spec(spec);spec.loader.exec_module(mod)
read_spec=importlib.util.spec_from_file_location('readback',root/'read_back_public_351.py');rb=importlib.util.module_from_spec(read_spec);read_spec.loader.exec_module(rb)
source,tree,orchestration,run='a'*40,'b'*40,'c'*40,'123'
counts={'tests':3,'failures':0,'errors':0,'skipped':0}
provenance=dict(sourceCommit=source,sourceTree=tree,ciRunId=run)
candidate=dict(provenance,orchestratorCommit=orchestration,unitTests=counts,helperChanged=False,standalone=True)
natro=dict(provenance,orchestratorCommit=orchestration,unitTests=counts,versionName='3.6.8',versionCode=208021401,signedApk='Natro-3.6.8-signed.apk',certificateSha256=mod.CERT,previous=dict(versionName='3.6.7',versionCode=208021400,sha256='bf5b2f265d790ff6e69d0eaa48e64663c61ac3316be81f0b2ab33a4a31433074'),helperChanged=False,physicalKx11Verification='pending',signedSha256='d'*64)
nav=dict(provenance,versionName='30.3.0 Natro 3.6.8',versionCode=739564645,apk='Navigator-30.3.0-Natro-3.6.8-signed.apk',certificateSha256=mod.CERT,previousVersionName='30.3.0 Natro 3.6.7',previousVersionCode=739564644,previousSha256='ce66fbcc0574bfc120dd750f01f327562b2b9458cc68f7cf630c1efd4670463a',physicalKx11Verification='pending',sha256='e'*64)
music=dict(sourceCommit=source,sourceTree=tree,ciRun=run,versionName='2026.10.2 #169gpr Natro 6',versionCode=24026527,apk='Yandex-Music-2026.10.2-Natro-6-signed.apk',previousVersionCode=24026526,previousSha256='949a7895a18299fc3771b21c3579b9a2368b986b7ba27511279a3c8380776fe8',certificateSha256=mod.CERT,nativeBodyRestorationVerified=True,bridgeAbiVerified=True,installOverNatro5MetadataVerified=True,manifestSemanticsOnlyVersionChanged=True,physicalKx11Verification='pending',sha256='f'*64)
music['packagingBaselineSha256']='0498083df0b1bafee4e4c13c155daa140110a47f00115849c8b00149344d7813'
music_candidate=dict(provenance,orchestratorCommit=orchestration)
python=dict(provenance,orchestratorCommit=orchestration,**counts)
def fixture(parent,change=None):
 c,r=parent/'candidate',parent/'release';c.mkdir();r.mkdir();(c/'test-results').mkdir()
 records={k:copy.deepcopy(v) for k,v in dict(candidate=candidate,natro=natro,nav=nav,python=python,music=music,music_candidate=music_candidate).items()}
 if change:change(records)
 for k,path in [('music',r/'music-release-report.json'),('music_candidate',c/'music-candidate.json'),('candidate',c/'candidate.json'),('natro',r/'release-report.json'),('nav',r/'navigator-release-report.json'),('python',c/'python-test-result.json')]:path.write_text(json.dumps(records[k]))
 (c/'test-results'/'TEST-a.xml').write_text('<testsuite name="synthetic" tests="3" failures="0" errors="0" skipped="0"/>')
 return c,r
cases=[('wrong_source',lambda x:x['nav'].update(sourceCommit='0'*40)),('wrong_tree',lambda x:x['candidate'].update(sourceTree='0'*40)),('wrong_orchestrator',lambda x:x['natro'].update(orchestratorCommit='0'*40)),('wrong_run',lambda x:x['python'].update(ciRunId='124')),('python_skipped',lambda x:x['python'].update(skipped=1)),('android_mismatch',lambda x:x['candidate'].update(unitTests=dict(counts,tests=4))),('wrong_natro_version',lambda x:x['natro'].update(versionCode=208021400)),('wrong_nav_version',lambda x:x['nav'].update(versionName='30.3.0 Natro 3.6.7')),('wrong_previous_natro',lambda x:x['natro']['previous'].update(sha256='0'*64)),('wrong_previous_nav',lambda x:x['nav'].update(previousSha256='0'*64)),('wrong_signer',lambda x:x['nav'].update(certificateSha256='0'*64)),('helper_changed',lambda x:x['candidate'].update(helperChanged=True)),('false_field',lambda x:x['nav'].update(physicalKx11Verification='passed'))]
cases.extend([('wrong_music_source',lambda x:x['music'].update(sourceCommit='0'*40)),('wrong_music_previous',lambda x:x['music'].update(previousVersionCode=24026524)),('wrong_music_packaging',lambda x:x['music'].update(packagingBaselineSha256='0'*64)),('wrong_music_boundary',lambda x:x['music'].update(nativeBodyRestorationVerified=False)),('wrong_music_ci',lambda x:x['music_candidate'].update(ciRunId='124')),('missing_music_abi',lambda x:x['music'].pop('bridgeAbiVerified'))])
with tempfile.TemporaryDirectory() as t:
 c,r=fixture(Path(t));expected,suites=mod.expected_summary(c,r,source,tree,orchestration,run);mod.verify_summary(expected,expected,suites)
 for key in ['sourceCommit','buildRunId','installOverNatroVersion','navigatorSignedSha256']:
  bad=dict(expected);bad[key]='bad'
  try:mod.verify_summary(bad,expected,suites)
  except ValueError:pass
  else:raise AssertionError('summary mismatch accepted: '+key)
for name,change in cases:
 with tempfile.TemporaryDirectory() as t:
  c,r=fixture(Path(t),change)
  try:mod.expected_summary(c,r,source,tree,orchestration,run)
  except ValueError:pass
  else:raise AssertionError('unsafe fixture accepted: '+name)
assert rb.targets_for('3.6.8')['natro'][:4]==('ru.natro.statuswidget',208021401,'3.6.8','Natro-3.6.8-signed.apk')
assert rb.targets_for('3.6.8')['navigator'][:4]==('ru.yandex.yandexnavi',739564645,'30.3.0 Natro 3.6.8','Navigator-30.3.0-Natro-3.6.8-signed.apk')
print('PASS synthetic summary: 1 valid,19 rejected evidence mutations,4 rejected summary mutations; new public readback targets PASS')


assert rb.targets_for('3.6.8')['music'][:4] == ('ru.yandex.music',24026527,'2026.10.2 #169gpr Natro 6','Yandex-Music-2026.10.2-Natro-6-signed.apk')
assert rb.target_tag('music','3.6.8') == 'natro-music-v6'
assert rb.target_tag('natro','3.6.8') == rb.target_tag('navigator','3.6.8') == 'natro-v3.6.8'
