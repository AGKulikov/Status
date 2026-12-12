#!/usr/bin/env bash
# Args: (1) directory with offline Android instrumented jars (2) JVM classpath file.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
platform=$(cd "$1" && pwd)
cp=$(tail -n1 "$2")
root=$(mktemp -d)
trap 'rm -rf "$root"' EXIT
mkdir -p "$root"/{home,tmp,classes}
javac -J-XX:-UsePerfData -proc:none -cp "$cp" -d "$root/classes" "$here/TestList.java" "$here/Pair28Test.java"
java -XX:-UsePerfData -cp "$root/classes:$cp" -Xmx1g -Djava.io.tmpdir="$root/tmp" -Duser.home="$root/home" \
  -Drobolectric.offline=true -Drobolectric.dependency.dir="$platform" \
  lab.TestList lab.Pair28Test
