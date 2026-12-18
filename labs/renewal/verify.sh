#!/usr/bin/env bash
# Verify a separately signed artifact. No certificate private key is needed here.
set -euo pipefail
export PATH="${BUILD_TOOLS:?build-tools}:${ANDROID_NDK_HOME:?ndk}/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH"
apk=${1:?signed APK}
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
zipalign -c -p 4 "$apk"
echo 'zipalign OK'
# With minSdk 28 the default verifier only exercises v3. Verify both paths.
apksigner verify --min-sdk-version 24 --verbose --print-certs "$apk" > "$tmp/sign"
grep -E '^Verified using v[23] |^Number of signers|^Signer #1 certificate SHA-256 digest' "$tmp/sign"
grep -E '^Verified using v2 .*: true$' "$tmp/sign" >/dev/null
grep -E '^Verified using v3 .*: true$' "$tmp/sign" >/dev/null
grep -Fxq 'Number of signers: 1' "$tmp/sign"
grep -Fxq 'Signer #1 certificate SHA-256 digest: 6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75' "$tmp/sign"
apksigner verify --min-sdk-version 28 --max-sdk-version 28 "$apk"
aapt dump badging "$apk" > "$tmp/info"
grep -E '^(package:|sdkVersion:|targetSdkVersion:|application-label:|native-code:|launchable-activity:|uses-permission:)' "$tmp/info"
grep -Fq "package: name='ru.natro.renewallab' versionCode='9' versionName='0.4.0'" "$tmp/info"
grep -Fxq "application-label:'Natro Renewal Lab'" "$tmp/info"
grep -Fq "launchable-activity: name='ru.natro.renewallab.Lab'" "$tmp/info"
grep -Fxq "sdkVersion:'28'" "$tmp/info"
grep -Fxq "targetSdkVersion:'28'" "$tmp/info"
grep -Fxq "native-code: 'arm64-v8a'" "$tmp/info"
python3 - "$apk" "$tmp" <<'PY'
import sys,re,zipfile
from pathlib import Path
base=Path(sys.argv[2])
with zipfile.ZipFile(sys.argv[1]) as f:
    assert not f.testzip() and len(f.namelist())==len(set(f.namelist()))
    assert {'classes.dex','assets/credits.txt','lib/arm64-v8a/librenewal.so','res/drawable/renewal.xml'} <= set(f.namelist())
    assert not any(x.endswith(('.jks','.pem','.pass','.mobileprovision','.p12','.plist')) for x in f.namelist())
    (base/'lib.so').write_bytes(f.read('lib/arm64-v8a/librenewal.so'))
    (base/'classes.dex').write_bytes(f.read('classes.dex'))
perms=set(re.findall(r"uses-permission: name='android\.permission\.([^']+)'",(base/'info').read_text()))
assert perms=={'INTERNET','ACCESS_NETWORK_STATE','ACCESS_WIFI_STATE','CHANGE_WIFI_MULTICAST_STATE','READ_EXTERNAL_STORAGE','FOREGROUND_SERVICE','RECEIVE_BOOT_COMPLETED'}
PY
llvm-readelf -h "$tmp/lib.so" | grep 'Machine:.*AArch64'
llvm-readelf --dyn-syms -W "$tmp/lib.so" | grep 'Java_ru_natro_renewallab_Bridge_run$'
dexdump -f "$tmp/classes.dex" > "$tmp/dex"
grep -Fq 'Lru/natro/renewallab/Lab;' "$tmp/dex"
grep -Fq 'Lru/natro/renewallab/ProfileInbox;' "$tmp/dex"
grep -Fq 'Lru/natro/renewallab/Bridge;' "$tmp/dex"
for cls in AutoService Cycle AutoInbox ProfileSource; do
    grep -Fq "Lru/natro/renewallab/$cls;" "$tmp/dex"
done
python3 "$(dirname "$0")/check_native.py" "$tmp/lib.so" "$tmp/dex"
if [ -n "${2:-}" ]; then
    apksigner verify --min-sdk-version 28 --max-sdk-version 28 --print-certs "$2" > "$tmp/old"
    grep -F 'Signer #1 certificate SHA-256 digest:' "$tmp/old" > "$tmp/old-key"
    grep -F 'Signer #1 certificate SHA-256 digest:' "$tmp/sign" > "$tmp/new-key"
    cmp "$tmp/old-key" "$tmp/new-key"
    aapt dump badging "$2" > "$tmp/prior"
    if grep -Fq "package: name='ru.natro.renewallab' versionCode='8' versionName='0.3.4'" "$tmp/prior"; then
        echo '0.3.4 -> 0.4.0: matching package and signer, versionCode 8 -> 9'
    elif grep -Fq "package: name='ru.natro.renewallab' versionCode='7' versionName='0.3.3'" "$tmp/prior"; then
        echo '0.3.3 -> 0.4.0: matching package and signer, versionCode 7 -> 9'
    elif grep -Fq "package: name='ru.natro.renewallab' versionCode='6' versionName='0.3.2'" "$tmp/prior"; then
        echo '0.3.2 -> 0.4.0: matching package and signer, versionCode 6 -> 9'
    elif grep -Fq "package: name='ru.natro.renewallab' versionCode='5' versionName='0.3.1'" "$tmp/prior"; then
        echo '0.3.1 -> 0.4.0: matching package and signer, versionCode 5 -> 9'
    elif grep -Fq "package: name='ru.natro.renewallab' versionCode='4' versionName='0.3.0'" "$tmp/prior"; then
        echo '0.3.0 -> 0.4.0: matching package and signer, versionCode 4 -> 9'
    else
        grep -Fq "package: name='ru.natro.renewallab' versionCode='3' versionName='0.2.0'" "$tmp/prior"
        echo '0.2.0 -> 0.4.0: matching package and signer, versionCode 3 -> 9'
    fi
fi
sha256sum "$apk" | cut -d' ' -f1
