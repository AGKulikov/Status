"""Validate the public 3.9.9 upgrade path independently of offline 4.0.0 checks."""
from pathlib import Path
import hashlib
import json
import os
import sys
import zipfile
import argparse

root = Path('source')
sys.path.insert(0, str(root.resolve() / 'tools'))
import navigation_startup_candidate as nav

def require(ok, context):
    if not ok:
        raise ValueError(context)

def read(p):
    return json.loads(p.read_text())

tmp = Path(os.environ['RUNNER_TEMP'])
sdk = tmp/'signing-tools'
candidate = tmp/'offline-signing'
out = tmp/'release'
old = tmp/'navigator-baseline'
config = read(Path(os.environ['DOC'])/'publish-input.json')
v = '4.0.1'
baseline = old/'Navigator-30.3.0-Natro-3.5.8-signed.apk'
require(nav.sha256(baseline) == nav.BASE_SHA, 'packaging reference')
nav.verify_signer(sdk/'apksigner',baseline,('v2','v3'))
for key,stem in [('natro','Natro-'), ('navigator','Navigator-30.3.0-Natro-')]:
    earlier = read(root/'docs/releases/3.9.9'/(key+'-update.json'))
    current = read(out/(key+'-update.json'))
    require(earlier['certificateSha256']==nav.CERT==current['certificateSha256']
            and earlier['package']==current['package']
            and earlier['versionCode']+2==current['versionCode'],key+' channel identities')
    for rel,manifest,parent in [('3.9.9',earlier,old),(v,current,out)]:
        apk = parent/(stem+rel+'-signed.apk')
        require(nav.sha256(apk)==manifest['sha256'] and apk.stat().st_size==manifest['size'],apk.name)
        if rel==v:
            require(config[key+'SignedSha256']==manifest['sha256'],'approved '+apk.name)
        identity = "package: name='{package}' versionCode='{versionCode}' versionName='{versionName}'".format(**manifest)
        require(nav.run(sdk/'aapt','dump','badging',apk).stdout.startswith(identity),'identity '+apk.name)
        nav.verify_signer(sdk/'apksigner',apk,('v2','v3'))
        nav.run(sdk/'apksigner','verify','--min-sdk-version','28','--max-sdk-version','28',apk)
        nav.verify_zipalign(sdk/'zipalign',apk)
        print('Verified',apk.name,manifest['versionCode'],manifest['sha256'])
# The private predecessor is verified offline. Verify the public predecessor here
# and reproduce all expected payload changes from the immutable packaging baseline.
opts=nav.release_options(v)
versions=opts['versions']
record=nav.provenance(argparse.Namespace(version=v,source_commit=config['sourceCommit'],
    source_tree=config['sourceTree'],run=str(config['runId'])))
require(record['stagingReference']['sha256']==earlier['sha256'],'staging reference')
expected=nav.payload_hashes(baseline)
with zipfile.ZipFile(baseline) as z:
    manifest=nav.patch_manifest(z.read(nav.MANIFEST),**versions)
bridge=(candidate/'classes19.dex').read_bytes()
details=nav.verify_bridge(bridge)
nav.verify_build_identity(bridge,v)
require({'Lru/natro/navigation/NavigatorStartupHooks;', 'Lru/natro/navigation/NavigatorStartupSpans;'}
        <=set(nav.dex_class_definitions(bridge)), 'Navigator phase ABI')
native,boundary=nav.native_payload(baseline)
require(read(candidate/nav.BOUNDARY)==boundary,'startup boundary')
for name,data in native.items():
    require((candidate/name).read_bytes()==data, name)
changes={nav.MANIFEST:manifest,'classes19.dex':bridge,**native}
for name,data in changes.items():
    expected[name]=hashlib.sha256(data).hexdigest()
unsigned=candidate/opts['unsigned']
record.update(changedPayload=list(changes), changedEntryHashes={k:expected[k] for k in changes},
    unchangedPayloadEntries=len(expected)-len(changes),ciBridgeSha256=expected['classes19.dex'],
    manifestSemanticsOnlyVersionAndFactoryChanged=True,
    manifestSemanticChanges=['manifest.android:versionCode','manifest.android:versionName',
                             'application.android:appComponentFactory'],
    providersComponentsPermissionsUnchanged=True,**details,nativeStartupBoundary=boundary,
    unsignedFile=opts['unsigned'], unsignedSha256=nav.sha256(unsigned))
require(record==read(candidate/nav.METADATA),'Navigator candidate')
nav.check_payload(unsigned,expected)
nav.verify_zipalign(sdk/'zipalign',unsigned)
nav.check_manifest(sdk/'aapt',baseline,unsigned,**versions)
report,_=nav.signed_report(out/opts['signed'],sdk/'apksigner',sdk/'zipalign',expected,record)
require(report==read(out/nav.REPORT),'Navigator signed report')
print('Stable predecessor and exact 4.0.1 payloads verified')
