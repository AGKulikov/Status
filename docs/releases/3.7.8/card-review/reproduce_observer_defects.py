#!/usr/bin/env python3
"""Compile actual baseline/current observer and replay three bounded source defects.

The frozen Android fixture is augmented only with Texture.card, a field already
present in real 3.7.7 StockTurnTextures but omitted by that old test fixture.
All four production Java files come from the selected variant without editing.
"""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess

BASE = '79abb89590eadef0f6c0f891e0c505cdfb168b77'
CLASSES = ['PrimaryTurnObserver', 'PrimaryTurnSample', 'StockTurnPixelMatcher', 'ReflectMethods']
REPLAY = '''package ru.natro.navigation;
import java.util.*;
import ru.natro.navigation.NavigatorStatePublisher.*;
public class ObserverDefectReplay {
 public static void main(String[] args)throws Exception {
  PrimaryTurnReplay r=new PrimaryTurnReplay("surface");
  RouteTurnFrame t=r.second;r.turns=Collections.singletonList(t);r.paint(t,r.original);
  switch(args[0]){
   case "equivalent_output":
    StockTurnTextures.Texture twin=PrimaryTurnReplay.texture(1);
    r.original.card=twin.card="same complete frozen native command";
    StockTurnTextures.byWindow.put(r.window,Arrays.asList(r.original,twin));
    r.poll();r.complete(0);
    if(r.poll()==null)throw new AssertionError("identical positive native output remains unavailable");
    break;
   case "removed_negative_source":
    StockTurnTextures.Texture negative=PrimaryTurnReplay.texture(2);
    StockTurnTextures.byWindow.put(r.window,Arrays.asList(r.original,negative));
    r.poll();r.complete(0);PrimaryTurnSample first=r.poll();
    if(first==null)throw new AssertionError("fixture did not establish unique proof");
    StockTurnTextures.byWindow.put(r.window,Collections.singletonList(r.original));
    if(r.poll()!=first)throw new AssertionError("removing negative competitor revokes unchanged positive proof");
    break;
   case "positive_action_conflict":
    RouteTurnFrame conflicting=new RouteTurnFrame("same-position-other-action","RIGHT",
      t.latitude,t.longitude,t.bearingDegrees,t.routeSegmentIndex,t.routeSegmentPosition);
    r.turns=Arrays.asList(t,conflicting);r.poll();r.complete(0);
    if(r.poll()!=null)throw new AssertionError("different positive actions accepted as one identity");
    break;
   default:throw new AssertionError(args[0]);
  }
  System.out.println("PASS "+args[0]);
 }
}'''


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--repo', type=Path, required=True)
    parser.add_argument('--out', type=Path, required=True)
    parser.add_argument('--variant', choices=['baseline', 'current'], required=True)
    args = parser.parse_args()
    repo, out = args.repo.resolve(), args.out.resolve()
    out.mkdir(parents=True, exist_ok=True)

    def frozen(path):
        return subprocess.check_output(['git', '-C', str(repo), 'show', BASE + ':' + path])

    fixture_path = 'tools/tests/test_primary_turn_observer.py'
    fixture = frozen(fixture_path)
    namespace = {'__file__': str(repo / fixture_path), '__name__': 'frozen_observer_fixture'}
    exec(compile(fixture, fixture_path, 'exec'), namespace)
    sources = dict(namespace['JAVA'])
    texture_path = 'ru/natro/navigation/StockTurnTextures.java'
    needle = 'Object source=new Object();'
    assert sources[texture_path].count(needle) == 1
    sources[texture_path] = sources[texture_path].replace(needle, needle + ' String card="";')
    sources['ru/natro/navigation/ObserverDefectReplay.java'] = REPLAY
    files, hashes = [], {}
    for name, body in sources.items():
        target = out / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(body)
        files.append(str(target))
    for name in CLASSES:
        path = 'navigator-mod/src/main/java/ru/natro/navigation/' + name + '.java'
        data = frozen(path) if args.variant == 'baseline' else (repo / path).read_bytes()
        target = out / 'ru/natro/navigation' / (name + '.java')
        target.write_bytes(data)
        files.append(str(target))
        hashes[name] = hashlib.sha256(data).hexdigest()
    subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', str(out), *files], check=True)
    rows = []
    for case in ['equivalent_output', 'removed_negative_source', 'positive_action_conflict']:
        result = subprocess.run(['java', '-cp', str(out), 'ru.natro.navigation.ObserverDefectReplay', case],
                                capture_output=True, text=True, check=False)
        rows.append(dict(case=case, exitCode=result.returncode, stdout=result.stdout, stderr=result.stderr))
    expected = all(row['exitCode'] != 0 for row in rows) if args.variant == 'baseline' else all(
        row['exitCode'] == 0 for row in rows)
    receipt = dict(base=BASE, variant=args.variant, sourceHashes=hashes,
                   fixtureSha256=hashlib.sha256(fixture).hexdigest(),
                   fixtureShim='Add existing native Texture.card field to old Android fixture',
                   expectedOutcomeMatched=expected, results=rows)
    (out / 'results.json').write_text(json.dumps(receipt, indent=2) + '\n')
    print(json.dumps(dict(variant=args.variant, expectedOutcomeMatched=expected,
                          cases=[dict(case=r['case'], exitCode=r['exitCode']) for r in rows])))
    if not expected:
        raise SystemExit(1)


if __name__ == '__main__':
    main()
