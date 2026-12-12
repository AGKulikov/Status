#!/usr/bin/env bash
# Run against 3fea6e8 after compiling the Geely debug tests with JDK 21.
# First argument is the repository, followed by the offline Robolectric platform
# directory and a file with the Gradle test JVM classpath on its last line.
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
export P="$repo/app/src/main/java/dezz/status/widget/phone"
export V="$P/transport/v2"
export PYTHONDONTWRITEBYTECODE=1
cp "$here"/{make,radio,failure}.py "$work"
cd "$repo"
python3 "$work/make.py"
python3 "$work/failure.py"
python3 "$work/radio.py"
python3 "$here/replay.py" "$repo"
javac -J-XX:-UsePerfData -proc:none -cp "$cp" -d "$work/classes" "$here"/*.java
for suite in lab.Auto28Test lab.C4Audit lab.Peripheral28Audit dezz.status.widget.phone.transport.v2.android.EnrollmentAudit; do
    java -XX:-UsePerfData -cp "$work/classes:$cp" -Xmx1g -Djava.io.tmpdir="$work/tmp" -Duser.home="$work/home" \
      -Drobolectric.offline=true -Drobolectric.dependency.dir="$platform" lab.TestList "$suite"
done
