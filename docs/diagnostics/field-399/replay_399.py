# SPDX-License-Identifier: GPL-3.0-or-later
"""3.9.9 HUD sensitivity tests. Requires the original journal locally, no GPS or IDs exported."""
from collections import Counter
from itertools import combinations
from pathlib import Path
import re
import subprocess
import sys
import tempfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "hud-joint-2026-12-18/field"))
import replay as r

r.EXPECTED = (12, 109, 89, 69)


def trial(frame, obstacles, index, name, combined):
    fields = next(r.inputs([(*frame[:-1], obstacles)])).split()
    fields[0], fields[1], fields[8] = str(index), name, str(int(combined))
    return ' '.join(fields)


def cases(frames):
    for i, frame in enumerate(frames):
        blocks = frame[-1]
        groups = sorted({p[0] for p in blocks})
        assert groups == ['app', 'cursor', 'destination', 'route_events']
        assert frame[1] == 75
        for count in range(5):
            for drop in combinations(groups, count):
                for combined in (0, 1):
                    tag = str(combined) + '_' + ('+'.join(drop) or 'retained')
                    yield trial(frame, [p for p in blocks if p[0] not in drop], i, tag, combined)
        for j, item in enumerate(blocks):
            yield trial(frame, blocks[:j] + blocks[j + 1:], i, item[0] + '-' + str(j), i > 0)
        if i == 0:
            continue
        assert blocks[2][0] == 'app' and abs(blocks[2][1] - 498.68) < 0.01
        for owner, index in [('route_events', 14), ('app', 2), ('destination', 12)]:
            for dx in range(61):
                modified = list(blocks)
                kind, x, y, right, bottom = modified[index]
                assert owner == kind
                modified[index] = kind, x + dx, y, right if kind == 'app' else right + dx, bottom
                yield trial(frame, modified, i, 'shift-' + kind + '-' + str(dx), True)


def movement():
    # Prior projection was not logged. Only vary its y, never claim to reconstruct it.
    extra = r.EXTRA.replace('for(int now:ticks){', """
        float oy=window.y;
        String priorState="none";
        for(int now: new int[]{1000,1399,1400,1401,1861}){
            window.y=oy-(now==1861 ? 0 : index);
            meters=now==1861 ? 12 : 15;
    """).replace('if(prior!=null) sample.texture=prior.texture;',
                 'if(prior!=null && now!=1861) sample.texture=prior.texture;')
    extra = extra.replace('if(now<1400)check(map.pins.isEmpty());', """
            if(now<1400)check(map.pins.isEmpty());
            if(now==1861){
                System.out.println(index+" "+priorState+" => "+p.transitionState(sample));
                return;
            }""")
    end = '        }\n        boolean seen'
    return extra.replace(end, '            if(now==1401)priorState=p.transitionState(sample);\n' + end)


def run(batch, extra):
    factory = r.factory
    sources = factory.recording.TestPrimaryTurnPlacemark.recording_sources()
    harness = factory.REPLAY.replace('public static void main(', 'public static void oldMain(')
    sources['ru.natro.navigation.HudFactoryPlacement'] = harness.rstrip()[:-1] + extra
    with tempfile.TemporaryDirectory() as tmp:
        for name, code in sources.items():
            package, klass = name.rsplit('.', 1)
            Path(tmp, klass + '.java').write_text(f'package {package};\n{code}')
        for name in ('ReflectMethods', 'PrimaryTurnPlacemark', 'FactoryTurnArtwork',
                     'TurnBalloonLayout', 'MapOverlayPlacementCoordinator'):
            src = factory.recording.SOURCE / (name + '.java')
            Path(tmp, src.name).write_bytes(src.read_bytes())
        subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', tmp,
                        *map(str, Path(tmp).glob('*.java'))], check=True)
        out = subprocess.check_output(['java', '-cp', tmp, 'ru.natro.navigation.HudFactoryPlacement'],
                                      input='\n'.join(batch) + '\n', text=True)
    assert len(batch) == len(out.splitlines())
    return out.splitlines()


if __name__ == '__main__':
    if len(sys.argv) != 2 or not __debug__:
        raise SystemExit('python -B replay_399.py /path/to/journal.log')
    frames = r.rows(Path(sys.argv[1]))
    batch = list(cases(frames))
    assert len(batch) == 187 + 549
    data = {(int(i), mode): result for i, mode, scale, result in
            map(str.split, run(batch, r.EXTRA)) if scale == '75'}
    assert len(data) == len(batch)
    for i, frame in enumerate(frames):
        state = data[i, str(int(i > 0)) + '_retained']
        assert state == ('blocked' if i else 'shown')
        print(frame[0], 'm', state)
        if i:
            for kind in ('app', 'route_events', 'destination'):
                first = next((d for d in range(61) if data[i, f'shift-{kind}-{d}'] == 'shown'), None)
                print(' ', kind, first)
            print('  single exclusions', [tag for (j, tag), result in data.items()
                                          if j == i and re.fullmatch(r'[a-z_]+-\d+', tag)
                                          and result == 'shown'])
    motion = [trial(frames[0], frames[0][-1], dy, 'motion', False) for dy in range(-10, 31)]
    transitions = Counter(tuple(re.findall(r'(?:leg|leg_variant|sign|last_withdrawal)=([^; ]+)', line))
                          for line in run(motion, movement()))
    assert sum(transitions.values()) == 41
    for outcome, n in transitions.items():
        print(n, *outcome)
