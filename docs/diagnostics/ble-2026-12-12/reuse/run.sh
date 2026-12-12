#!/usr/bin/env bash
# Same inputs as ../repeat.sh followed by a local Android Pie system/bt repository.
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
python3 -B "$here/link.py" "$4"
cd "$repo"
base=dezz/status/widget/phone
src="app/src/main/java/$base"
tests="app/src/test/java/$base"
javac -proc:none -cp "$cp" -d "$work/classes" "$here/../TestList.java" "$here/ReuseTest.java" \
    "$src/PhoneConnectorController.java" "$src/transport/v2/AndroidCentralRoute.java" \
    "$src/AncsReadinessGateV2.java" "$tests/AncsReadinessGateV2Test.java"
java -XX:-UsePerfData -cp "$work/classes:$cp" -Xmx1g -Djava.io.tmpdir="$work/tmp" -Duser.home="$work/home" \
    -Drobolectric.offline=true -Drobolectric.dependency.dir="$platform" lab.TestList \
    dezz.status.widget.phone.ReuseTest dezz.status.widget.phone.AncsReadinessGateV2Test
