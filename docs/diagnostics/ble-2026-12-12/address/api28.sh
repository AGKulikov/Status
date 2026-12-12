#!/usr/bin/env bash
# Args: source tree, Robolectric offline jars, absolute classpath file (as in ../repeat.sh).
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
cd "$repo"
rel=app/src/main/java/dezz/status/widget/phone/transport/v2
legacy=false
src="$repo/$rel"
files=(android/AndroidCentralTransportV2.java AndroidCentralRoute.java AncsConnectionAttemptV2.java EnrolledConnectionRecoveryV2.java)
if [[ ${4:-current} == 3.8.4 ]]; then
    rev=f73f93d0e3b770c7a1f399b4da4a26c6ecd446f8
    legacy=true
    src="$work/src"
    mkdir -p "$src/android"
    for file in "${files[@]}"; do git cat-file blob "$rev:$rel/$file" > "$src/$file"; done
elif [[ ${4:-current} != current ]]; then
    exit 2
fi
echo "Natro selectors ${4:-current}"
javac -proc:none -cp "$cp" -d "$work/classes" "$here/../TestList.java" "$here/AddressRouteTest.java" \
    "${files[@]/#/$src/}"
java -Dlab.natro384="$legacy" -XX:-UsePerfData -cp "$work/classes:$cp" -Xmx1g -Djava.io.tmpdir="$work/tmp" -Duser.home="$work/home" \
    -Drobolectric.offline=true -Drobolectric.dependency.dir="$platform" lab.TestList \
    dezz.status.widget.phone.transport.v2.android.AddressRouteTest
