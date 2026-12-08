#!/usr/bin/env python3
"""Independent read-only receipt/source audit; never run Java or timed scenarios."""
import argparse
import hashlib
import importlib.util
import json
from pathlib import Path
import subprocess


def sha(data):
    return hashlib.sha256(data).hexdigest()


def require(condition, message):
    if not condition:
        raise ValueError(message)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--repo', type=Path, default=Path(__file__).resolve().parents[3])
    parser.add_argument('--output', type=Path)
    args = parser.parse_args()
    repo = args.repo.resolve()
    folder = repo / 'docs/releases/3.7.8/performance'
    spec = importlib.util.spec_from_file_location('recipe378', folder / 'run_observer_bench.py')
    recipe = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(recipe)
    require(recipe.BASE == '7adf411583b4d0a9244364d88d84e0ac46ca33f3', 'Wrong baseline')
    require(recipe.CLASSES == ['PrimaryTurnObserver', 'PrimaryTurnSample',
                              'StockTurnPixelMatcher', 'ReflectMethods'], 'Production scope changed')
    def baseline(path):
        return subprocess.check_output(['git', '-C', str(repo), 'show', recipe.BASE + ':' + path])
    def read(name):
        return json.loads((folder / name).read_text())
    source_dir = 'navigator-mod/src/main/java/ru/natro/navigation/'
    source_hashes = {name: sha((repo / source_dir / (name + '.java')).read_bytes())
                     for name in recipe.CLASSES}
    baseline_hashes = {name: sha(baseline(source_dir + name + '.java')) for name in recipe.CLASSES}
    fixture_path = 'tools/tests/test_primary_turn_observer.py'
    fixture_bytes = baseline(fixture_path)
    namespace = {'__file__': str(repo / fixture_path), '__name__': 'review_frozen_fixture'}
    exec(compile(fixture_bytes, fixture_path, 'exec'), namespace)
    fixtures = dict(namespace['JAVA'])
    original = {name: sha(body.encode()) for name, body in fixtures.items()}
    texture = 'ru/natro/navigation/StockTurnTextures.java'
    anchor = 'Object source=new Object();'
    require(fixtures[texture].count(anchor) == 1, 'Compatibility anchor changed')
    fixtures[texture] = fixtures[texture].replace(anchor, anchor + '\n        String card="";')
    effective = {name: sha(body.encode()) for name, body in fixtures.items()}
    real_clock = '''package android.os;
public class SystemClock {
 public static volatile long now=10000;
 private static final long START=System.nanoTime();
 public static long elapsedRealtime(){return 10000+(System.nanoTime()-START)/1000000L;}
}'''
    cancellation_fixtures = dict(effective, **{'android/os/SystemClock.java': sha(real_clock.encode())})
    initial = read('baseline-initial-results.json')
    first = read('baseline-repeat15-results.json')
    remaining = read('baseline-repeat17-results.json')
    current = read('current-results.json')
    cases = recipe.LEGACY_CASES + recipe.GROUP_CASES
    expected_rows = [(initial, cases), (first, cases[:15]), (remaining, cases[15:]), (current, cases)]
    for receipt, expected in expected_rows:
        require([r['mode'] for r in receipt['results']] == expected, 'Scenario inventory differs')
    cancellations = read('cancellation-results.json')
    require(len(cancellations) == 8, 'Cancellation configuration count differs')
    require({(r['variant'], r['cancel'], r['cancelGroup']) for r in cancellations}
            == {(v, m, g) for v in ('baseline', 'current')
                for m in ('deadline', 'generation') for g in (False, True)}, 'Cancellation matrix incomplete')
    for receipt in [r for r, _ in expected_rows] + cancellations:
        require(receipt['variant'] in ('baseline', 'current'), 'Unknown variant')
        expected_sources = baseline_hashes if receipt['variant'] == 'baseline' else source_hashes
        require(receipt['base'] == recipe.BASE, 'Baseline provenance differs')
        require(receipt['sourceHashes'] == receipt['sourceHashesAfter'] == expected_sources,
                'Production source hashes differ')
        require(receipt['fixtureSourceHash'] == sha(fixture_bytes), 'Fixture source differs')
        require(receipt['originalFixtureHashes'] == original, 'Original fixture inventory differs')
        require(receipt['fixtureHashes'] == (cancellation_fixtures if receipt['cancel'] else effective),
                'Effective fixture differs beyond declared compatibility/clock patches')
        require(receipt['runnerHash'] == sha((folder / 'run_observer_bench.py').read_bytes()),
                'Runner hash differs')
        probe = 'CancellationProbe.java' if receipt['cancel'] else 'ObserverBench.java'
        require(receipt['probeHash'] == sha((folder / probe).read_bytes()), 'Probe hash differs')
        require(receipt['javaVersion'] == current['javaVersion'], 'Java runtime receipt differs')
        require(receipt['realClock'] == bool(receipt['cancel']), 'Clock scope differs')
        if receipt['cancel']:
            require(len(receipt['results']) == 1, 'Unexpected cancellation rows')
            row = receipt['results'][0]
            require(row['mode'] == receipt['cancel'] and row['group'] == receipt['cancelGroup'],
                    'Cancellation case identity differs')
            require(row['proof'] is False and row['recycled'] is True, 'Cancellation outcome failed')
            require(row['workBefore'] == row['workAfter'] == 12432, 'Post-cancel work added')
            require(row['generationChanged'] == (receipt['cancel'] == 'generation'), 'Generation differs')
            require(0 <= row['resumeToRecycleMs'] < 2000, 'Observed recycling window failed')
            if receipt['cancel'] == 'deadline':
                require(row['elapsedMs'] >= 950, 'Deadline not exercised')
            continue
        require(receipt['warmup'] == 15, 'Warmup differs')
        for row in receipt['results']:
            require(row['iterations'] == 30 and row['retained'] == 0, 'Iteration/freshness differs')
            require(row['capturesPerSequence'] == (2 if 'twosegment' in row['mode'] else 1),
                    'Capture sequence scope differs')
            require(row['workerCpuMs'] > 0 and row['workerAllocatedBytes'] > 0, 'Invalid counters')
            require(0 < row['workUsed'] <= row['maxWorkUsed'] <= row['workLimit'] == 25165824,
                    'Work bound failed')
            if row['mode'] in recipe.LEGACY_CASES:
                require(row['matches'] == row['uniqueFresh'] == row['mapAuthorizedFresh'] == 30
                        and row['groupFresh'] == row['noProof'] == 0, 'Legacy outcome failed')
            elif receipt['variant'] == 'baseline':
                require(row['matches'] == row['groupFresh'] == row['uniqueFresh']
                        == row['mapAuthorizedFresh'] == 0 and row['noProof'] == 30,
                        'Baseline group outcome unexpected')
            else:
                require(row['matches'] == row['groupFresh'] == 30
                        and row['uniqueFresh'] == row['mapAuthorizedFresh'] == row['noProof'] == 0,
                        'Current group/map exclusion failed')
                require(row['maxOwners'] == (2 if row['mode'].endswith('2') else 8),
                        'Current group owner count differs')
    quiet_baseline = {row['mode']: row for receipt in (first, remaining) for row in receipt['results']}
    final_rows = {row['mode']: row for row in current['results']}
    selection = read('merge-provenance.json')
    require(selection['initialBaselineUsedForComparison'] is False, 'Contended baseline selected')
    require(selection['authoritativeBaselineRows'] == {
        **{case: 'baseline-repeat15-results.json' for case in cases[:15]},
        **{case: 'baseline-repeat17-results.json' for case in cases[15:]}}, 'Quiet row selection differs')
    for name, expected in selection['receiptHashes'].items():
        require(sha((folder / name).read_bytes()) == expected, 'Selected receipt hash differs')
    for case in recipe.LEGACY_CASES:
        require(final_rows[case]['workUsed'] == quiet_baseline[case]['workUsed'], 'Legacy work changed')
    cap = read('counter-capabilities.json')
    require(cap['sourceHashes'] == source_hashes and all(cap['result'].values()), 'Counter check failed')
    require(cap['probeHash'] == sha((folder / 'CounterCapabilityProbe.java').read_bytes()),
            'Counter probe hash differs')
    heavy = final_rows['coldlargegroup8history']
    unique = final_rows['coldlarge8history']
    focus = {
        'groupCpuMsPerSequence': heavy['workerCpuMs'] / 30,
        'groupAllocatedBytesPerSequence': heavy['workerAllocatedBytes'] / 30,
        'legacyUniqueCpuMsPerSequence': unique['workerCpuMs'] / 30,
        'legacyUniqueAllocatedBytesPerSequence': unique['workerAllocatedBytes'] / 30,
        'groupWork': heavy['workUsed'], 'legacyUniqueWork': unique['workUsed'],
        'groupToLegacyUniqueCpuRatio': heavy['workerCpuMs'] / unique['workerCpuMs'],
        'groupToLegacyUniqueAllocationRatio': heavy['workerAllocatedBytes'] / unique['workerAllocatedBytes'],
        'workLimit': heavy['workLimit'], 'workHeadroom': heavy['workLimit'] - heavy['workUsed'],
        'workHeadroomPercent': 100 * (heavy['workLimit'] - heavy['workUsed']) / heavy['workLimit'],
    }
    comparisons = []
    for group_name, legacy_name in (
            ('group64', 'stationary64'), ('movinggroup64', 'moving64'),
            ('twosegmentgroup64', 'twosegment64'),
            ('coldtwosegmentgroup64', 'coldtwosegment64'),
            ('coldlargegroup8history', 'coldlarge8history'),
            ('largegroup8history', 'large8history')):
        group, legacy = final_rows[group_name], final_rows[legacy_name]
        comparisons.append(dict(groupCase=group_name, legacyUniqueCase=legacy_name,
            groupCpuMsPerSequence=group['workerCpuMs'] / 30,
            legacyCpuMsPerSequence=legacy['workerCpuMs'] / 30,
            cpuRatio=group['workerCpuMs'] / legacy['workerCpuMs'],
            allocationRatio=group['workerAllocatedBytes'] / legacy['workerAllocatedBytes'],
            groupWork=group['workUsed'], legacyWork=legacy['workUsed']))
    inputs = [dict(path=str(path.relative_to(repo)), size=path.stat().st_size,
                   sha256=sha(path.read_bytes())) for path in sorted(folder.iterdir()) if path.is_file()]
    result = dict(status='PASS', scope='Independent read-only source, fixture and receipt audit; no timed runs or device acceptance',
        date='2026-12-08', baseline=recipe.BASE, baselineSourceHashes=baseline_hashes,
        currentSourceHashes=source_hashes, fixtureSourceHash=sha(fixture_bytes),
        authoritativeBaseline=['baseline-repeat15-results.json', 'baseline-repeat17-results.json'],
        originalBaselineRetainedAsHistory=True, quietWindowIsolation='Reported by measurement owner; not provable from receipt timestamps',
        legacyFreshEachVariant=630, currentGroupFresh=330, baselineGroupFresh=0,
        retainedEitherVariant=0, currentGroupMapAuthorized=0,
        allLegacyWorkCountsUnchanged=True, cancellationConfigurations=8,
        focus=focus, currentGroupVersusCurrentUnique=comparisons,
        inputs=inputs, reviewerScriptSha256=sha(Path(__file__).read_bytes()),
        limits=['Worker counters exclude main/UI/hooks/IPC and whole-process allocation/GC.',
                'Final-capture work counts and both-capture sequence CPU/allocation have different scopes.',
                'Cold group proof completes work that baseline rejects early; no blanket CPU reduction or regression-free claim.',
                'Counter probe is a separate same-environment observation, not instrumentation of each original JVM.',
                'Synthetic raster cancellation does not isolate mid-equality cancellation or promise hard preemption.',
                'KX11 quality, CPU, GC, latency and FIELD gates remain open.'])
    output = json.dumps(result, indent=2) + '\n'
    if args.output:
        args.output.write_text(output)
    else:
        print(output, end='')


if __name__ == '__main__':
    main()
