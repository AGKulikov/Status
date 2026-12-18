#!/bin/bash
# Build the development IPA for the owner's re-signing tool. No profile or developer certificate here.
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
target="${1:?Specify the output IPA path}"
[[ "$target" == /* ]] || target="$PWD/$target"
test ! -e "$target"
cd "$root"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
xcodebuild -quiet -project KX11ANCSHelper.xcodeproj -scheme KX11ANCSHelper -configuration Release \
  -destination 'generic/platform=iOS' -derivedDataPath "$work/DerivedData" \
  CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO build
mkdir "$work/Payload"
app="$work/Payload/KX11ANCSHelper.app"
ditto "$work/DerivedData/Build/Products/Release-iphoneos/KX11ANCSHelper.app" "$app"
python3 -B verify_files.py --built "$app"
python3 -B - "$app" "$work" <<'PY'
from pathlib import Path
import plistlib,sys,subprocess
app, work = map(Path,sys.argv[1:])
# SideSign uses the destination team's prefix from its own provisioning profiles.
# This placeholder is deliberately not a team identifier or an Apple credential.
prefix = 'LOCALBUILD.'
for sub in ['PlugIns/NatroLiveActivityExtension.appex','PlugIns/NatroFiles.appex','.']:
    bundle=app/sub
    name=bundle.stem
    info=plistlib.loads((bundle/'Info.plist').read_bytes())
    assert not (bundle/'embedded.mobileprovision').exists()
    rights=plistlib.loads((Path(name)/(name+'.entitlements')).read_bytes())
    key='keychain-access-groups'
    if key in rights:
        rights[key]=[x.replace('$(AppIdentifierPrefix)',prefix).replace('$(PRODUCT_BUNDLE_IDENTIFIER)',info['CFBundleIdentifier']) for x in rights[key]]
        assert rights[key]==[prefix+info['CFBundleIdentifier'],prefix+'ru.natro.kx11ancshelper.files']
    ent=work/(name+'.plist')
    ent.write_bytes(plistlib.dumps(rights))
    subprocess.run(['codesign','--force','--sign','-','--timestamp=none','--generate-entitlement-der',
                    '--entitlements',str(ent),str(bundle)],check=True)
    subprocess.run(['codesign','--verify','--strict',str(bundle)],check=True)
    if key in rights:
        actual=plistlib.loads(subprocess.check_output(['codesign','-d','--entitlements','-',str(bundle)]))
        assert actual[key]==rights[key]
    print(name,info['CFBundleIdentifier'],info['CFBundleVersion'])
PY
(cd "$work" && /usr/bin/zip -q -y -r "$target" Payload)
unzip -tq "$target"
shasum -a 256 "$target"
