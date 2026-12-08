#!/usr/bin/env python3
"""Validate recorded full-observer outcomes and exact source/fixture provenance."""
import hashlib
import importlib.util
import json
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[3]
spec = importlib.util.spec_from_file_location('observer_bench_recipe', HERE / 'run_observer_bench.py')
recipe = importlib.util.module_from_spec(spec)
spec.loader.exec_module(recipe)

def read(name):
    return json.loads((HERE / name).read_text())

def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

initial = read('baseline-initial-results.json')
repeat = read('baseline-repeat15-results.json')
repeat17 = read('baseline-repeat17-results.json')
current = read('current-results.json')
assert [x['mode'] for x in initial['results']] == recipe.LEGACY_CASES + recipe.GROUP_CASES
assert [x['mode'] for x in current['results']] == recipe.LEGACY_CASES + recipe.GROUP_CASES
assert [x['mode'] for x in repeat['results']] == recipe.LEGACY_CASES[:15]
assert [x['mode'] for x in repeat17['results']] == recipe.LEGACY_CASES[15:] + recipe.GROUP_CASES
for key in ('base', 'sourceHashes', 'fixtureSourceHash', 'fixtureHashes', 'probeHash', 'runnerHash'):
    assert initial[key] == repeat[key], key
    assert initial[key] == repeat17[key], key
for key in ('base', 'fixtureSourceHash', 'fixtureHashes', 'probeHash', 'runnerHash'):
    assert initial[key] == current[key], key
for receipt in (initial, repeat, repeat17, current):
    assert receipt['sourceHashes'] == receipt['sourceHashesAfter']
    assert receipt['warmup'] == 15 and not receipt['realClock']
    assert receipt['runnerHash'] == digest(HERE / 'run_observer_bench.py')
    assert receipt['probeHash'] == digest(HERE / 'ObserverBench.java')
    for row in receipt['results']:
        assert row['iterations'] == 30
        assert row['workerCpuMs'] > 0 and row['workerAllocatedBytes'] > 0
        assert 0 < row['workUsed'] <= row['maxWorkUsed'] <= row['workLimit'] == 25165824
        assert row['matches'] + row['retained'] + row['noProof'] == 30
        assert row['retained'] == 0
        if row['mode'] in recipe.LEGACY_CASES:
            assert row['matches'] == row['uniqueFresh'] == row['mapAuthorizedFresh'] == 30
            assert row['groupFresh'] == 0
        elif receipt['variant'] == 'baseline':
            assert row['matches'] == row['groupFresh'] == row['mapAuthorizedFresh'] == 0
            assert row['noProof'] == 30
        else:
            assert row['matches'] == row['groupFresh'] == 30
            assert row['uniqueFresh'] == row['mapAuthorizedFresh'] == row['noProof'] == 0
            assert row['maxOwners'] == (2 if row['mode'].endswith('2') else 8)
for name, sha in current['sourceHashes'].items():
    assert digest(REPO / 'navigator-mod/src/main/java/ru/natro/navigation' / (name + '.java')) == sha, name
cancellations = read('cancellation-results.json')
assert len(cancellations) == 8
assert {(r['variant'], r['cancel'], r['cancelGroup']) for r in cancellations} == {
    (v, m, g) for v in ('baseline', 'current') for m in ('deadline', 'generation') for g in (False, True)}
for receipt in cancellations:
    assert receipt['sourceHashes'] == receipt['sourceHashesAfter']
    assert receipt['sourceHashes'] == (initial if receipt['variant'] == 'baseline' else current)['sourceHashes']
    assert receipt['probeHash'] == digest(HERE / 'CancellationProbe.java')
    assert receipt['runnerHash'] == digest(HERE / 'run_observer_bench.py')
    row, = receipt['results']
    assert row['proof'] is False and row['recycled'] is True
    assert row['generationChanged'] == (receipt['cancel'] == 'generation')
    assert row['workBefore'] == row['workAfter'] == 12432
    if receipt['cancel'] == 'deadline':
        assert row['elapsedMs'] >= 950
cap = read('counter-capabilities.json')
assert all(cap['result'].values())
assert cap['sourceHashes'] == current['sourceHashes']
assert cap['probeHash'] == digest(HERE / 'CounterCapabilityProbe.java')
selection = read('merge-provenance.json')
assert selection['initialBaselineUsedForComparison'] is False
assert selection['authoritativeBaselineRows'] == {
    **{x: 'baseline-repeat15-results.json' for x in recipe.LEGACY_CASES[:15]},
    **{x: 'baseline-repeat17-results.json' for x in recipe.LEGACY_CASES[15:] + recipe.GROUP_CASES}}
for name, sha in selection['receiptHashes'].items():
    assert digest(HERE / name) == sha, name
print(json.dumps({'status': 'PASS', 'legacyFreshEachVariant': 630,
    'baselineGroupFresh': 0, 'currentGroupFresh': 330,
    'retainedEitherVariant': 0, 'currentGroupMapAuthorized': 0,
    'maxCurrentCaptureWork': max(r['maxWorkUsed'] for r in current['results']),
    'captureWorkLimit': 25165824, 'cancellationConfigurations': 8,
    'allMeasuredWorkerCounterDeltasPositive': True,
    'actualCurrentSourceHashesMatch': True}, indent=2))
