#!/usr/bin/env python3
"""Replay whole production observer against immutable existing Android fixtures."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess

BASE = 'fd2be23bd6ebc1c08b542c2157f5a785092a6a91'
CLASSES = ['PrimaryTurnObserver', 'PrimaryTurnSample', 'StockTurnPixelMatcher', 'ReflectMethods']
CASES = ['nominal2', 'stationary5', 'moving5', 'stationary64', 'moving64', 'large',
         'history5', 'movinghistory5', 'coldhistory5', 'coldlarge', 'twosegment5',
         'twosegment64', 'coldtwosegment64', 'movingmedium5', 'twosegmentmedium64',
         'coldtwosegmentmedium64', 'largehistory', 'coldlargehistory',
         'coldlarge8history', 'stationarymedium5', 'large8history']
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--repo', type=Path, required=True)
parser.add_argument('--out', type=Path, required=True)
parser.add_argument('--variant', choices=['baseline', 'current'], default='current')
parser.add_argument('--count', type=int, default=30)
parser.add_argument('--warmup', type=int, default=15)
parser.add_argument('--cases', default=','.join(CASES))
parser.add_argument('--cap-multiplier', type=int, help='Experimental scratch source override only')
parser.add_argument('--real-clock', action='store_true', help='Run independent 900ms cancellation check')
args = parser.parse_args()
repo, out, here = args.repo.resolve(), args.out.resolve(), Path(__file__).resolve().parent
out.mkdir(parents=True, exist_ok=True)
def git(path):
    return subprocess.check_output(['git', '-C', str(repo), 'show', BASE + ':' + path])
def digest(data):
    return hashlib.sha256(data).hexdigest()
fixture_path = 'tools/tests/test_primary_turn_observer.py'
fixture_bytes = git(fixture_path)
namespace = {'__file__': str(repo / fixture_path), '__name__': 'frozen_observer_fixture'}
exec(compile(fixture_bytes, str(repo / fixture_path), 'exec'), namespace)
fixtures = namespace['JAVA']
fixture_hashes = {name: digest(body.encode()) for name, body in fixtures.items()}
if args.real_clock:
    fixtures = dict(fixtures)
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
    rel = 'navigator-mod/src/main/java/ru/natro/navigation/' + name + '.java'
    data = git(rel) if args.variant == 'baseline' else (repo / rel).read_bytes()
    if args.cap_multiplier is not None and name == 'PrimaryTurnObserver':
        data, replaced = re.subn(rb'\d+L \* MAX_PIXELS',
            str(args.cap_multiplier).encode() + b'L * MAX_PIXELS', data, count=1)
        if replaced != 1:
            raise RuntimeError('capture work cap not found; cannot apply experimental override')
    target = out / 'ru/natro/navigation' / (name + '.java')
    target.write_bytes(data)
    sources.append(str(target))
    hashes[name] = digest(data)
probe = 'RealDeadlineProbe' if args.real_clock else 'ObserverBench'
probe_bytes = (here / (probe + '.java')).read_bytes()
probe_copy = out / 'ru/natro/navigation' / (probe + '.java')
probe_copy.write_bytes(probe_bytes)
sources.append(str(probe_copy))
subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', str(out), *sources], check=True)
results = []
for case in ([None] if args.real_clock else args.cases.split(',')):
    command = ['java', '-XX:-UsePerfData', '-cp', str(out), 'ru.natro.navigation.' + probe]
    if case is not None:
        command += [case, str(args.count), str(args.warmup)]
    result = subprocess.run(command, text=True, capture_output=True, check=True, timeout=90)
    row = json.loads(result.stdout.strip())
    results.append(row)
    print(json.dumps(row), flush=True)
receipt = dict(base=BASE, variant=args.variant, sourceHashes=hashes,
    fixtureSourceHash=digest(fixture_bytes), fixtureHashes=fixture_hashes,
    probeHash=digest(probe_bytes), warmup=args.warmup,
    realClock=args.real_clock, experimentalCapMultiplier=args.cap_multiplier, results=results)
(out / 'results.json').write_text(json.dumps(receipt, indent=2) + '\n')
