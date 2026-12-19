# SPDX-License-Identifier: GPL-3.0-or-later
"""Offline diagnostic only. Use original journal.log and operations.log in that order."""
import itertools
import json
from pathlib import Path
import re
import subprocess
import sys
from tempfile import TemporaryDirectory

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / 'field-399'))
import replay_399 as hud


def samples(journal):
    for line in journal.read_text().splitlines():
        if 'turn-target profile=hudMap' not in line or 'obstacles_px=' not in line:
            continue
        fields = dict(x.split('=', 1) for x in line.split('; ') if '=' in x)
        obstacles = []
        for token in fields['obstacles_px'].split('|'):
            kind, bounds = token.split(':')
            obstacles.append((kind, *map(float, bounds.split(','))))
        veto = ''.join(re.findall(r':([BVSCRP.]+)[|]', fields['slot_veto']))
        assert veto and 'R' not in veto and 'P' not in veto
        print('recorded', fields['meters'], {code: veto.count(code) for code in 'VBSC' if code in veto})
        yield (int(fields['meters']), int(fields['effective_scale_pct']),
               *map(float, fields['turn_px'].split(',')), *map(float, fields['body_px'].split(',')),
               json.loads(fields['mask_px']), obstacles)


def placements(journal):
    frames = list(samples(journal))
    assert [x[0] for x in frames] == [133, 131, 82, 77, 28]
    # Independent stationary poses, not historic rendered textures or the previous leg.
    # Try both nominal body sizes in case of a rounding difference on the device.
    batch = []
    for idx, original in enumerate(frames):
        assert original[1] == 75
        groups = sorted(set(x[0] for x in original[-1]))
        for rounding in ('nearest', 'floor'):
            frame = list(original)
            if rounding == 'floor':
                frame[4:6] = (int(round(x, 2)) for x in original[4:6])
            for n in range(len(groups) + 1):
                for remove in itertools.combinations(groups, n):
                    test = [r for r in frame[-1] if r[0] not in remove]
                    batch.append(hud.trial(frame, test, idx, rounding + ':' + ('+'.join(remove) or 'all'), True))
    results = [row.split() for row in hud.run(batch, hud.r.EXTRA)]
    for i, frame in enumerate(frames):
        for rounding in ('nearest', 'floor'):
            entries = {name.split(':')[1]: state for idx, name, scale, state in results
                       if int(idx) == i and name.startswith(rounding + ':')}
            winners = [set(k.split('+')) for k,v in entries.items() if v == 'shown' and k != 'all']
            minimal = sorted('+'.join(sorted(w)) for w in winners if not any(other < w for other in winners))
            print(frame[0], rounding, entries['all'], 'minimal omissions:', minimal if entries['all'] != 'shown' else '-')
    print(len(batch), 'static trials')


def check_gaps(operations, expected):
    """Check the five annotated sequences. Skip unrelated events and other targets."""
    rows = operations.read_text().splitlines()
    for first, last, duration in expected:
        events = []
        for line in rows[first-1:last]:
            wall, _, _, owner, msg = line.split('\t', 4)
            if owner != 'maneuver-consumer' or 'target=HUD ' not in msg:
                continue
            events.append((int(wall), msg.split('reason=')[1].split()[0]))
        assert [e[1] for e in events] == [
            'SOURCE_UNAVAILABLE', 'NAVIGATION_UNAVAILABLE', 'ACCEPTED', 'ELIGIBLE']
        assert events[-1][0] - events[1][0] == duration
        print('HUD visibility', first, last, duration, 'ms', flush=True)


def classifier(operations):
    text = operations.read_text()
    regex = (r'state=UNKNOWN [^\n]*?display=0 bounds=\[0,0\]\[1760,720\] candidates=1 '
             r'package=ru.yandex.yandexnavi type=1 visibility=0 frame=\[182,31\]\[1360,692\]')
    hits = len(re.findall(regex, text))
    assert hits == 8, hits
    src = HERE.parents[2] / 'app/src/main/java/dezz/status/widget'
    with TemporaryDirectory() as tmp:
        p = Path(tmp)
        for name in ('NonNull', 'Nullable'):
            (p / (name + '.java')).write_text('package androidx.annotation; public @interface '+name+' {}')
        (p / 'Probe.java').write_text("""
package dezz.status.widget;
import java.util.List;
import dezz.status.widget.NavigatorWindowFramePolicy.*;
class Probe {
    public static void main(String[] args) {
        Frame display = new Frame(0,0,1760,720);
        for (int height : new int[]{661,649,648}) {
            Frame bounds = new Frame(182,31,1360,31+height);
            WindowSample sample = new WindowSample("ru.yandex.yandexnavi",0,1,0,true,bounds);
            Result result = NavigatorWindowFramePolicy.classify(display,0,List.of(sample));
            System.out.println(height+" "+result.state+" "+NavigatorWindowSourcePolicy.decisionFor(result,false));
        }
    }
}
""")
        subprocess.run(['java', 'com.sun.tools.javac.Main', '-d',tmp, *map(str,p.glob('*.java')),
                        str(src/'NavigatorWindowFramePolicy.java'), str(src/'NavigatorWindowSourcePolicy.java')],check=True)
        subprocess.run(['java','-cp',tmp,'dezz.status.widget.Probe'],check=True)


if __name__ == '__main__':
    if not __debug__ or len(sys.argv) != 3:
        raise SystemExit('python3 -B replay.py FIRST/journal.log SECOND/operations.log')
    a,b = map(Path,sys.argv[1:])
    check_gaps(a.with_name('operations.log'), [(19,22,816), (96,99,1098)])
    check_gaps(b, [(12,17,1575), (431,435,1121), (457,464,1556)])
    classifier(b)
    placements(a)
