# SPDX-License-Identifier: GPL-3.0-or-later
"""Geometry-only HUD probe, from project root: python -B probe.py /path/to/journal.log.
Synthetic motion and mocked native geometry, no real renderer or route polyline.
A cropped leader hull is legal ONLY if the matching pixel mask is actually enforced.
"""
import sys, tempfile, subprocess, collections, re
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'field-399'))
import replay_399 as z
r = z.r
frames = r.rows(Path(sys.argv[1]))
extra = r.EXTRA.replace('String previous=meters==144?', """tweak=Integer.parseInt(mode.split("_")[1]);
        gapY=Integer.parseInt(mode.split("_")[2]);
        String previous=meters==144?""").replace('tweak=Integer.parseInt', 'MapOverlayPlacementCoordinator.tweak=Integer.parseInt').replace('gapY=Integer.parseInt', 'MapOverlayPlacementCoordinator.gapY=Integer.parseInt')
extra = extra.replace('System.out.println(index+" "+mode+" "+scale+" "+(seen?"shown":request?"request":"blocked"));', 'System.out.println(index+" "+mode+" "+scale+" "+(seen?"shown":request?"request":"blocked")+" "+p.transitionState(sample));')

# Temporary JVM simulation ONLY. Never drop the guard without masking the actual pixels.
def change(src):
    if src.name != 'MapOverlayPlacementCoordinator.java':
        return src.read_bytes()
    text = src.read_text()
    idx = text.index('    final class TurnPlan')
    text = text[:idx] + """    static int tweak,gapY;
    void trialAngle(double degrees) {
        routePoints.clear();
        for(int j=0;j<7;j++) routePoints.add(new RoutePoint(55d+.01d*(6-j),37d));
        routePoints.add(new RoutePoint(55d-.1d*Math.cos(Math.toRadians(degrees)),37d+.1d*Math.sin(Math.toRadians(degrees))));
    }
""" + text[idx:]
    text = text.replace('int gap = variant < 14 ?', 'int gap = gapY>0 && variant==12 ? gapY : variant < 14 ?')
    text = text.replace('private static RectF leaderGuard(RectF body, float x, float y, Footprint f) {', """private RectF leaderGuard(RectF body, float x, float y, Footprint f) {
        if(tweak!=0 && f.nativeCorner!=null && f.sideRise()==0 && body.bottom < y){
            RectF stem=leaderGuard(body,x,y);
            float tailEnd=y;
            for(Reservation o:reservations)if(OWNER_CURSOR.equals(o.owner)
                     && x>o.bounds.left && x<o.bounds.right && y <= o.bounds.top + 6 && body.bottom+18<=o.bounds.top) {
                  // Geometry-only bound. Renderer MUST mask tail to this row if it changes.
                  tailEnd=Math.min(tailEnd,(float)Math.floor(o.bounds.top)-1);
            }
            stem.bottom=tailEnd;
            return stem;
        }""")
    return text.encode()

def run(batch, extra):
    factory = r.factory
    sources = factory.recording.TestPrimaryTurnPlacemark.recording_sources()
    harness = factory.REPLAY.replace('public static void main(', 'public static void oldMain(')
    sources['ru.natro.navigation.HudFactoryPlacement'] = harness.rstrip()[:-1] + extra
    with tempfile.TemporaryDirectory() as tmp:
        for name, code in sources.items():
            package, klass = name.rsplit('.', 1)
            Path(tmp, klass + '.java').write_text(f'package {package};\n{code}')
        for name in ('ReflectMethods', 'PrimaryTurnPlacemark', 'FactoryTurnArtwork', 'TurnBalloonLayout', 'MapOverlayPlacementCoordinator'):
            src = factory.recording.SOURCE / (name + '.java')
            Path(tmp, src.name).write_bytes(change(src))
        subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', tmp, *map(str, Path(tmp).glob('*.java'))], check=True)
        out = subprocess.check_output(['java', '-cp', tmp, 'ru.natro.navigation.HudFactoryPlacement'], input='\n'.join(batch) + '\n', text=True)
    assert len(batch) == len(out.splitlines())
    return out.splitlines()
batch = []
for i, frame in enumerate(frames):
    for t in range(2):
        for gap in [0, 35]:
            for dw in [-1, 0, 1]:
                for dh in [-1, 0, 1]:
                    f = (*frame[:4], frame[4] + dw, frame[5] + dh, *frame[6:])
                    batch.append(z.trial(f, frame[-1], i, 'test_%s_%s_%s_%s' % (t, gap, dw, dh), i > 0))
out = run(batch, extra)
stats = collections.defaultdict(list)
for line in out:
    i, mode, sc, state = line.split()[:4]
    _, t, gap, dw, dh = mode.split('_')
    if state == 'shown':
        variant = re.search('leg_variant=(\\d+)', line).group(1)
        stats[i, t, gap, variant].append((dw, dh))
for k, v in stats.items():
    print(k, len(v))
for i in [1, 2, 3]:
    assert not any((k[:3] == (str(i), '0', '0') for k in stats))
    assert sum((len(v) for k, v in stats.items() if k[:3] == (str(i), '1', '35'))) == 9
# The road angles are synthetic. They are not reconstructed GPS.
road = extra.replace('c.setProtectedAreas(mask,panels);', 'c.setProtectedAreas(mask,panels);c.trialAngle(Integer.parseInt(mode.split("_")[3]));')
angles = []
for i, frame in enumerate(frames):
    for tweak, gap in [(0, 0), (1, 35)]:
        for angle in range(-90, 91, 5):
            angles.append(z.trial(frame, frame[-1], i, 'test_%s_%s_%s' % (tweak, gap, angle), i > 0))
failures = collections.defaultdict(list)
for line in run(angles, road):
    i, mode, sc, state = line.split()[:4]
    _, t, gap, angle = mode.split('_')
    if state != 'shown':
        failures[i, t, gap].append(int(angle))
for k, v in failures.items():
    print('blocked angles', k, len(v), v)
assert failures['0', '0', '0'] == list(range(30, 61, 5))

def interpolate(A, B, w, mode):
    m = int(round(A[0] * (1 - w) + B[0] * w))
    obs = []
    for a, b in zip(A[-1], B[-1]):
        assert a[0] == b[0]
        obs.append((a[0], *[x * (1 - w) + y * w for x, y in zip(a[1:], b[1:])]))
    width = A[4] if w < 0.5 else B[4]
    return (m, A[1], A[2] * (1 - w) + B[2] * w, A[3] * (1 - w) + B[3] * w, width, A[5], A[6], obs)

def timeline(delay, gap, mode):
    for now in list(range(0, 601, 100)) + list(range(650, 3350, 50)) + [3349, 3449, 3549]:
        dt = now - 600
        f = interpolate(frames[1], frames[2], max(0, dt / 227), mode) if dt <= 227 else interpolate(frames[2], frames[3], min((dt - 227) / 2522, 1), mode)
        yield z.trial(f, f[-1], now, 'test_%s_%s_%s' % (mode, gap, delay), True)
extra = extra.replace('int[] ticks=active?new int[]{1000,1100,1200,1399,1400,1599,1600,1800}:new int[]{1000,1399,1400,1600};', 'int[] ticks = new int[]{1000+index};')
extra = extra.replace('if(prior!=null) sample.texture=prior.texture;', 'if(prior!=null && priorDistance==meters) sample.texture=prior.texture; priorDistance=meters;')
extra = extra.replace('    private void replay(String line)', """    private int priorDistance=-1,deadline=0;
    private RecordingMap.Pin pending;
    private void replay(String line)""")
extra = extra.replace('            p.show(map,sample,scale,5f,c,style,()->{});', """            if(pending!=null && now>=deadline){
             pending.loaded.onTaskFinished(); pending=null;
            }
            p.show(map,sample,scale,5f,c,style,()->{});""")
st = extra.index('            p.reserve(c);')
en = extra.index('    public static void main(')
extra = extra[:st] + """            p.reserve(c);
            if(map.pin != null && map.pin!=pending && !map.pin.visible) {
             pending=map.pin;deadline=now+Integer.parseInt(mode.split("_")[3]);
            }
            int n=0; for(RecordingMap.Pin pin:map.pins)if(pin.visible)n++;
            System.out.println(index+" "+mode+" "+meters+" "+n+" "+p.transitionState(sample));
        }
    }
""" + extra[en:]
extra = extra.replace('for(String line;(line=in.readLine())!=null;)new HudFactoryPlacement().replay(line);', """HudFactoryPlacement a=null;
     for(String line;(line=in.readLine())!=null;){if(line.startsWith("0 "))a=new HudFactoryPlacement();a.replay(line);}""")
batch = []
for mode in [0, 1]:
    for gap in [0, 35]:
        for delay in [50, 150, 250]:
            batch.extend(timeline(delay, gap, mode))
out = run(batch, extra)
stats = collections.defaultdict(list)
for line in out:
    t, mode, dist, n = line.split()[:4]
    if int(t) >= 600:
        stats[mode].append(int(int(n) > 0))
for k, v in stats.items():
    print(k, sum(v), len(v))
for delay, count in ((50, 58), (150, 58), (250, 39)):
    assert sum(stats['test_0_0_' + str(delay)]) == 0
    assert sum(stats['test_1_35_' + str(delay)]) == count
