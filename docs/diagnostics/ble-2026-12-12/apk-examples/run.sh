#!/usr/bin/env bash
# repo, directory of public clones by basename, Robolectric offline jars, classpath file
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$1" && pwd)
sources=$(cd "$2" && pwd)
platform=$(cd "$3" && pwd)
classpath=$(tail -n1 "$4")
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work"/{home,tmp,classes}
cd "$repo"
python3 - "$sources" > "$work/filters.tsv" <<'PY'
import subprocess, sys
from pathlib import Path
from xml.etree import ElementTree as ET
sources = Path(sys.argv[1])
android = '{http://schemas.android.com/apk/res/android}'
for name, revision, prefix in [
    ('Natro', '39697fde7ee4b21ac86cd4a5136fc342673e2d6a', ''),
    ('shuangqiao', '54c24eeb5eb568054a04f51dcc9ad7db18224ace', ''),
    ('android-sync', '83865fc3eb8c49541671e6ec03e581fda6b602ad', 'iPhoneSync/'),
    ('iPhone-Bridge', 'c6cb81b2f470ac0a282e342500c08a0aacf74bac', '')
]:
    repo = Path.cwd() if name == 'Natro' else sources / name
    xml = subprocess.check_output(['git', '-C', str(repo), 'show',
                                   revision + ':' + prefix + 'app/src/main/AndroidManifest.xml'])
    receivers = [r for r in ET.fromstring(xml).findall('application/receiver')
                 if r.get(android+'name') == ('.startup.BootReceiver' if name == 'shuangqiao' else '.BootReceiver')]
    assert len(receivers) == 1, name
    f, = receivers[0].findall('intent-filter')
    assert all(c.tag == 'action' or (c.tag == 'data' and set(c.attrib)=={android+'scheme'}) for c in f)
    schemes = [d.get(android+'scheme') for d in f.findall('data')]
    assert len(schemes) <= 1
    print(name, ','.join(a.get(android+'name') for a in f.findall('action')), ''.join(schemes), sep='\t')
PY
javac -proc:none -cp "$classpath" -d "$work/classes" "$here/../TestList.java" "$here/PackageFilterTest.java"
java -XX:-UsePerfData -Xmx1000m -cp "$work/classes:$classpath" -Djava.io.tmpdir="$work/tmp" \
    -Duser.home="$work/home" -Dfilters="$work/filters.tsv" -Drobolectric.offline=true \
    -Drobolectric.dependency.dir="$platform" lab.TestList lab.PackageFilterTest
