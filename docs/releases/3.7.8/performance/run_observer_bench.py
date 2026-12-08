#!/usr/bin/env python3
"""Compare complete 377/378 observer classes with one frozen compatible fixture."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess

BASE = '7adf411583b4d0a9244364d88d84e0ac46ca33f3'
CLASSES = ['PrimaryTurnObserver', 'PrimaryTurnSample', 'StockTurnPixelMatcher', 'ReflectMethods']
LEGACY_CASES = ['nominal2', 'stationary5', 'moving5', 'stationary64', 'moving64', 'large',
    'history5', 'movinghistory5', 'coldhistory5', 'coldlarge', 'twosegment5',
    'twosegment64', 'coldtwosegment64', 'movingmedium5', 'twosegmentmedium64',
    'coldtwosegmentmedium64', 'largehistory', 'coldlargehistory',
    'coldlarge8history', 'stationarymedium5', 'large8history']
GROUP_CASES = ['group2', 'group8', 'group64', 'movinggroup64', 'twosegmentgroup64',
    'coldgroup64', 'coldtwosegmentgroup64', 'coldlargegroup2', 'coldlargegroup8',
    'coldlargegroup8history', 'largegroup8history']

def digest(data):
    return hashlib.sha256(data).hexdigest()

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--repo', type=Path, required=True)
    parser.add_argument('--out', type=Path, required=True)
    parser.add_argument('--variant', choices=['baseline', 'current'], default='current')
    parser.add_argument('--count', type=int, default=30)
    parser.add_argument('--warmup', type=int, default=15)
    parser.add_argument('--cases', default=','.join(LEGACY_CASES + GROUP_CASES))
    parser.add_argument('--cancel', choices=['deadline', 'generation'])
    parser.add_argument('--cancel-group', action='store_true')
    args = parser.parse_args()
    if args.count < 1 or args.warmup < 1:
        parser.error('count and warmup must be positive')
    repo, out, here = args.repo.resolve(), args.out.resolve(), Path(__file__).resolve().parent
    out.mkdir(parents=True, exist_ok=True)
    def git(path):
        return subprocess.check_output(['git', '-C', str(repo), 'show', BASE + ':' + path])
    def source(name):
        rel = 'navigator-mod/src/main/java/ru/natro/navigation/' + name + '.java'
        return git(rel) if args.variant == 'baseline' else (repo / rel).read_bytes()
    fixture_path = 'tools/tests/test_primary_turn_observer.py'
    fixture_bytes = git(fixture_path)
    namespace = {'__file__': str(repo / fixture_path), '__name__': 'frozen_observer_fixture'}
    exec(compile(fixture_bytes, str(repo / fixture_path), 'exec'), namespace)
    fixtures = dict(namespace['JAVA'])
    original_fixture_hashes = {name: digest(body.encode()) for name, body in fixtures.items()}
    # This added fixture field is ignored by baseline377. Both runs use the same
    # bodies. Do not substitute the current fixture: it calls new-only APIs.
    texture = 'ru/natro/navigation/StockTurnTextures.java'
    anchor = 'Object source=new Object();'
    if fixtures[texture].count(anchor) != 1 or 'String card=' in fixtures[texture]:
        raise RuntimeError('frozen compatibility patch precondition changed')
    fixtures[texture] = fixtures[texture].replace(anchor, anchor + '\n        String card="";')
    compatibility = ['Add Texture.card="" field to frozen fixture for both variants; '
                     'legacy cases leave it empty, group cases set one synthetic immutable payload.']
    if args.cancel:
        fixtures['android/os/SystemClock.java'] = '''package android.os;
public class SystemClock {
 public static volatile long now=10000;
 private static final long START=System.nanoTime();
 public static long elapsedRealtime(){return 10000+(System.nanoTime()-START)/1000000L;}
}'''
    sources = []
    for name, body in fixtures.items():
        target = out / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(body)
        sources.append(str(target))
    hashes = {}
    for name in CLASSES:
        data = source(name)
        target = out / 'ru/natro/navigation' / (name + '.java')
        target.write_bytes(data)
        sources.append(str(target))
        hashes[name] = digest(data)
    probe = 'CancellationProbe' if args.cancel else 'ObserverBench'
    probe_bytes = (here / (probe + '.java')).read_bytes()
    probe_copy = out / 'ru/natro/navigation' / (probe + '.java')
    probe_copy.write_bytes(probe_bytes)
    sources.append(str(probe_copy))
    def check_sources():
        current = {name: digest(source(name)) for name in CLASSES}
        if current != hashes:
            raise RuntimeError('production source changed during measurement; discard this run')
        if (here / (probe + '.java')).read_bytes() != probe_bytes:
            raise RuntimeError('benchmark probe changed during measurement; discard this run')
    subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', str(out), *sources], check=True)
    results = []
    cases = [args.cancel] if args.cancel else args.cases.split(',')
    for case in cases:
        check_sources()
        command = ['java', '-XX:-UsePerfData', '-cp', str(out), 'ru.natro.navigation.' + probe]
        command += [case, str(args.cancel_group).lower()] if args.cancel else [case, str(args.count), str(args.warmup)]
        result = subprocess.run(command, text=True, capture_output=True, check=True, timeout=120)
        row = json.loads(result.stdout.strip())
        results.append(row)
        print(json.dumps(row), flush=True)
        check_sources()
    receipt = dict(base=BASE, variant=args.variant, sourceHashes=hashes,
        sourceHashesAfter={name: digest(source(name)) for name in CLASSES},
        fixtureSourceHash=digest(fixture_bytes), originalFixtureHashes=original_fixture_hashes,
        fixtureHashes={name: digest(body.encode()) for name, body in fixtures.items()},
        compatibility=compatibility, probeHash=digest(probe_bytes), runnerHash=digest(Path(__file__).read_bytes()),
        javaVersion=subprocess.check_output(['java', '-version'], stderr=subprocess.STDOUT, text=True).strip(),
        warmup=args.warmup, cancel=args.cancel, cancelGroup=args.cancel_group,
        realClock=bool(args.cancel), results=results)
    (out / 'results.json').write_text(json.dumps(receipt, indent=2) + '\n')

if __name__ == '__main__':
    main()
