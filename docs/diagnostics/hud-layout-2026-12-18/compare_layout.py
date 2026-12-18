# SPDX-License-Identifier: GPL-3.0-or-later
"""Compare the working tree with Natro 3.9.8. Uses a local repo, Python 3.11+ and JDK 21."""
import csv
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory

HERE = Path(__file__).resolve().parent
REPO = Path(os.environ.get('REPO', HERE.parents[2])).resolve()
os.environ['REPO'] = str(REPO)
FIXTURES = REPO / 'docs/diagnostics/hud-placement-2026-12-17'
sys.path.insert(0, str(FIXTURES))
sys.dont_write_bytecode = True
import compare
import summarize

JAVA = ['java', '-ea', '-XX:ActiveProcessorCount=2', '-Xmx768m']
PROFILES = ('old_75_75', 'old_80_80', 'old_95_60')
BASE = 'f45f0834e9d2ef80c9e0cf89373307d783ebdf9d'


def run(output, baseline):
    output.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory() as work:
        tmp = Path(work)
        production = tmp / 'source'
        production.mkdir()
        inputs = []
        for name in compare.production:
            original = compare.source / (name + '.java')
            source = production / original.name
            data = subprocess.check_output([
                'git', '-C', REPO, 'show', BASE + ':' + original.relative_to(REPO).as_posix()
            ]) if baseline else original.read_bytes()
            source.write_bytes(data)
            inputs.append(source)
        compare.inputs(tmp, True, production)
        inputs.extend(p for p in tmp.glob('*.java') if p.stem not in compare.production)
        subprocess.run([*JAVA, 'com.sun.tools.javac.Main', '-encoding', 'UTF-8', '-d', tmp,
                        *inputs, FIXTURES / 'Movement.java', HERE / 'Close75.java',
                        HERE / 'Threshold75.java'], check=True)
        result = {}
        for name in PROFILES:
            subprocess.run([*JAVA, '-cp', tmp, 'ru.natro.navigation.SizeTest',
                            output, 'all', name], check=True)
            records = summarize.load(output, name)
            stats = summarize.summary(records)
            assert stats['target'] == 300961 and stats['ticks'] == 382693
            result[name] = {key: stats[key] for key in (
                'target', 'clearTicks', 'near', 'nearClear', 'two', 'twoClear', 'gaps',
                'gapTicks', 'px40', 'clean', 'turnOutside', 'turnFixed', 'turnSignal',
                'turnLane', 'allFit', 'lightMoves', 'lightConflict')}
            result[name]['ended'] = sum(v['tail'] > 0 for v in records.values())
            result[name]['checksum'] = [
                hashlib.sha256((output / (name + ext)).read_bytes()).hexdigest()
                for ext in ('.csv', '.movement.csv')]
        for task in ('Close75', 'Threshold75'):
            path = output / (task + '.csv')
            with path.open('w') as dst:
                subprocess.run([*JAVA, '-cp', tmp, 'ru.natro.navigation.' + task],
                               check=True, stdout=dst)
            with path.open() as src:
                rows = list(csv.DictReader(src))
            assert len(rows) == (40667 if task == 'Close75' else 20688)
            group = result[task] = {}
            for row in rows:
                distance = row.get('start', row.get('initial'))
                key = row.get('scale', '75/75') + '@' + distance
                shown, total = group.get(key, (0, 0))
                ms = int(row['firstMs'])
                assert ms < 0 or (ms >= 400 and int(row['firstMeters']) >= 10)
                group[key] = [shown + (ms >= 0), total + 1]
        return result


if __name__ == '__main__':
    output = Path(sys.argv[1]).resolve()
    for label in ('baseline', 'candidate'):
        actual = run(output / label, label == 'baseline')
        expected = json.loads((HERE / 'results.json').read_text())[label]
        assert actual == expected, label + ' differs from reference measurements'
        print(label, 'verified')
