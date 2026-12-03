from pathlib import Path
import importlib.util,copy,json,tempfile,hashlib
root=Path(__file__).parent
spec=importlib.util.spec_from_file_location('summary366',root/'verify_release_summary_366.py');mod=importlib.util.module_from_spec(spec);spec.loader.exec_module(mod)
read_spec=importlib.util.spec_from_file_location('readback',root/'read_back_public_351.py');rb=importlib.util.module_from_spec(read_spec);read_spec.loader.exec_module(rb)
source,tree,orchestration,run='a'*40,'b'*40,'c'*40,'123'
counts={'tests':3,'failures':0,'errors':0,'skipped':0}
provenance=dict(sourceCommit=source,sourceTree=tree,ciRunId=run)
candidate=dict(provenance,orchestratorCommit=orchestration,unitTests=counts,helperChanged=False,standalone=True)
natro=dict(provenance,orchestratorCommit=orchestration,unitTests=counts,versionName='3.6.6',versionCode=208021399,signedApk='Natro-3.6.6-signed.apk',certificateSha256=mod.CERT,previous=dict(versionName='3.6.5',versionCode=208021398,sha256='4a36b4273af2a3e0d3560eaa664bd1e1c2747b47dbc96c909f2ce41d1536cbd3'),helperChanged=False,physicalKx11Verification='pending',signedSha256='d'*64)
nav=dict(provenance,versionName='30.3.0 Natro 3.6.6',versionCode=739564643,apk='Navigator-30.3.0-Natro-3.6.6-signed.apk',certificateSha256=mod.CERT,previousVersionName='30.3.0 Natro 3.6.5',previousVersionCode=739564642,previousSha256='fe7b6d7777b0d0edc99cd8aded7b22bf303a57f1b00d342685842ae0dd10a99b',physicalKx11Verification='pending',sha256='e'*64)
python=dict(provenance,orchestratorCommit=orchestration,**counts)
def fixture(parent,change=None):
 c,r=parent/'candidate',parent/'release';c.mkdir();r.mkdir();(c/'test-results').mkdir()
 records={k:copy.deepcopy(v) for k,v in dict(candidate=candidate,natro=natro,nav=nav,python=python).items()}
 if change:change(records)
 for k,path in [('candidate',c/'candidate.json'),('natro',r/'release-report.json'),('nav',r/'navigator-release-report.json'),('python',c/'python-test-result.json')]:path.write_text(json.dumps(records[k]))
 (c/'test-results'/'TEST-a.xml').write_text('<testsuite name="synthetic" tests="3" failures="0" errors="0" skipped="0"/>')
 return c,r
cases=[('wrong_source',lambda x:x['nav'].update(sourceCommit='0'*40)),('wrong_tree',lambda x:x['candidate'].update(sourceTree='0'*40)),('wrong_orchestrator',lambda x:x['natro'].update(orchestratorCommit='0'*40)),('wrong_run',lambda x:x['python'].update(ciRunId='124')),('python_skipped',lambda x:x['python'].update(skipped=1)),('android_mismatch',lambda x:x['candidate'].update(unitTests=dict(counts,tests=4))),('wrong_natro_version',lambda x:x['natro'].update(versionCode=208021398)),('wrong_nav_version',lambda x:x['nav'].update(versionName='30.3.0 Natro 3.6.5')),('wrong_previous_natro',lambda x:x['natro']['previous'].update(sha256='0'*64)),('wrong_previous_nav',lambda x:x['nav'].update(previousSha256='0'*64)),('wrong_signer',lambda x:x['nav'].update(certificateSha256='0'*64)),('helper_changed',lambda x:x['candidate'].update(helperChanged=True)),('false_field',lambda x:x['nav'].update(physicalKx11Verification='passed'))]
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
assert rb.targets_for('3.6.6')['natro'][:4]==('ru.natro.statuswidget',208021399,'3.6.6','Natro-3.6.6-signed.apk')
assert rb.targets_for('3.6.6')['navigator'][:4]==('ru.yandex.yandexnavi',739564643,'30.3.0 Natro 3.6.6','Navigator-30.3.0-Natro-3.6.6-signed.apk')
print('PASS synthetic summary: 1 valid,13 rejected evidence mutations,4 rejected summary mutations; new public readback targets PASS')
