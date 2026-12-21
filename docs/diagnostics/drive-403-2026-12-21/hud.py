# SPDX-License-Identifier: GPL-3.0-or-later
"""Replay the 12 projected HUD samples with the repository's recording renderer."""
import math
import re
import runpy
import subprocess
import sys
import tempfile
from pathlib import Path

here = Path(__file__).resolve().parent
# Validate the original archive and all observations before parsing geometry.
journal = runpy.run_path(str(here / "verify.py"))["journal"]
sys.path.insert(0, str(here.parents[2] / "tools" / "tests"))
import test_hud_factory_placement as p


def parse(line):
    def data(key):
        return re.search(key + r'=([^;]+)', line)[1]

    def numbers(value):
        return [float(n) for n in re.findall(r'-?[\d.]+', value)]

    obstacles = []
    for entry in data('obstacles_px').split('|'):
        owner, coords = entry.split(':')
        assert owner in ('app', 'route_events', 'destination', 'cameras', 'traffic_lights', 'cursor')
        obstacles.append((owner, numbers(coords)))
    return (int(data('meters')), numbers(data('turn_px')), numbers(data('body_px')),
            numbers(data('mask_px')), obstacles, numbers(data('local_route_px')))


def vals(s):
    return ','.join(str(v) + 'f' for v in s)


rows = {i: parse(line) for i, line in enumerate(journal, 1)
        if 3107 <= i <= 3177 and 'turn_px=' in line}
assert len(rows) == 12
inside = 0
blocks = []
for i, (m, tip, body, mask, obs, points) in rows.items():
    x1, y1, x2, y2 = next(r for name, r in obs if name == 'cursor')
    inside += x1 <= tip[0] < x2 and y1 <= tip[1] < y2
    assert abs(body[1] - 62) < 0.01
    apps = [v for owner, rect in obs if owner == 'app' for v in rect]
    extra = ''.join(f'obstacle("{owner}",{x}f,{y}f,{round(r-x)},{round(b-y)});'
                    for owner, (x, y, r, b) in obs if owner != 'app')
    blocks.append(f"""case {i}:
 window.x={tip[0]}f;window.y={tip[1]}f;
 renderer.width={math.floor(body[0])}+dw; renderer.height=62;
 c.setProtectedAreas(new float[]{{{vals(mask)}}},new float[]{{{vals(apps)}}});
 pts=new float[]{{{vals(points)}}};m={m};
 c.beginLayout();
 {extra}
 break;""")
method="""void testDec(int i,int dw,boolean scaled) throws Exception {
  renderer.allowSideReach=renderer.allowNewLegs=true;renderer.scaledGaps=scaled;
  for(int now:new int[]{1000,1399,1400,1590}){
   int m; float[] pts;
   switch(i){"""+'\n'.join(blocks)+"""
   default:throw new RuntimeException();}
   List<Vertex> route=new ArrayList<>();
   for(int k=0;k<pts.length;k+=2)
     route.add(new Vertex(55+(pts[k+1]-window.y)/1000d,37+(pts[k]-window.x)/1000d));
   c.updateRoute(11+i,new Route(new Geometry(route)));
   PrimaryTurnSample prev=sample;sample=RecordingMap.nativeInput(prev,m,now);
   if(prev!=null)sample.texture=prev.texture;
   sample.texture.combined=true;
   if(now==1590 && map.pin!=null)map.pin.loaded.onTaskFinished();
   p.show(map,sample,75,5f,c,style,()->{});p.reserve(c);
  }
  System.out.println(i+" "+dw+" "+scaled+" "+p.replacesCard(sample,c)+" "+p.placementReason()+" "+p.transitionState(sample));
}
public static void main(String[] args) throws Exception {hud=true;
 for(int i:new int[]{"""+','.join(map(str,rows))+"""})for(int dw:new int[]{0,1})for(boolean scaled:new boolean[]{false,true})
 new HudFactoryPlacement().testDec(i,dw,scaled);
}
"""
fixtures=p.recording.TestPrimaryTurnPlacemark.recording_sources()
fixtures['ru.natro.navigation.HudFactoryPlacement']=p.REPLAY.replace('public static void main(',method+'public static void oldmain(')
paths=[]
with tempfile.TemporaryDirectory() as out:
    for name, body in fixtures.items():
        package, simple = name.rsplit('.', 1)
        dest = Path(out) / (simple + '.java')
        dest.write_text('package ' + package + ';\n' + body)
        paths.append(str(dest))
    production = [str(p.recording.SOURCE / (name + '.java')) for name in (
        'ReflectMethods', 'PrimaryTurnPlacemark', 'FactoryTurnArtwork',
        'TurnBalloonLayout', 'MapOverlayPlacementCoordinator')]
    subprocess.run(['java', '-m', 'jdk.compiler/com.sun.tools.javac.Main',
                    '-d', out, *paths, *production], check=True)
    result = subprocess.check_output(
        ['java', '-cp', out, 'ru.natro.navigation.HudFactoryPlacement'], text=True)
    lines = result.splitlines()
    assert len(lines) == 48 and inside == 9
    assert all(s.split()[3] == 'false' and 'sign=none' in s and
               'body_clipped' in s and 'occupied' in s for s in lines)
    print(f"PASS {len(lines)} placement refusals, {inside}/12 anchors inside cursor reservation")
