#!/usr/bin/env bash
# Same inputs as ../reuse/run.sh, followed by a fresh results directory.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$1" && pwd)
platform=$(cd "$2" && pwd)
classes="$repo/app/build/intermediates/javac/geelyDebug/compileGeelyDebugJavaWithJavac/classes"
test -d "$classes"
cp="$classes:$(tail -n1 "$3")"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work"/{home,tmp,classes}
mkdir "$5"
dest=$(cd "$5" && pwd)
python3 -B "$here/native/build.py" "$4" "$work/pie"
cd "$repo"
src=app/src/main/java/dezz/status/widget/phone
javac -proc:none -cp "$cp" -d "$work/classes" "$here/../TestList.java" \
    "$here/../address/AddressRouteTest.java" "$here/Delivery.java" "$here/Comparison.java" "$here/DescriptorCheck.java" \
    "$src/AncsReadinessGateV2.java" "$src/PackageReplaceBleRecoveryGate.java" \
    "$src/transport/v2/AndroidCentralRoute.java" \
    "$src/transport/v2/android/AndroidCentralTransportV2.java" \
    "$src/transport/v2/android/ProcessGattRegistrationGateV2.java"
java -XX:-UsePerfData -cp "$work/classes:$cp" -Xmx1700m -Djava.io.tmpdir="$work/tmp" -Duser.home="$work/home" \
    -Dbench.native="$work/pie" -Dbench.csv="$dest/pairs.csv" \
    -Drobolectric.offline=true -Drobolectric.dependency.dir="$platform" lab.TestList \
    lab.DescriptorCheck dezz.status.widget.phone.transport.v2.android.Comparison
python3 -B "$here/analyze.py" "$dest/pairs.csv"
