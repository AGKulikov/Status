# SPDX-License-Identifier: GPL-3.0-or-later
"""Replay the 12 projected HUD samples with the repository's recording renderer."""
import math
import re
import runpy
from unittest.mock import patch
from pathlib import Path

here = Path(__file__).resolve().parents[2] / "docs/diagnostics/drive-403-2026-12-21"
# Validate the original archive and all observations before parsing geometry.
journal = runpy.run_path(str(here / "verify.py"))["journal"]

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
    boxes = [v for _, rect in obs for v in rect]
    extra = ''.join(f'obstacle("{owner}",{x}f,{y}f,{round(r-x)},{round(b-y)});'
                    for owner, (x, y, r, b) in obs if owner != 'app')
    blocks.append(f"""case {i}:
 window.x={tip[0]}f;window.y={tip[1]}f;
 renderer.width={math.floor(body[0])}+dw; renderer.height=62;
 c.setProtectedAreas(new float[]{{{vals(mask)}}},new float[]{{{vals(apps)}}});
 pts=new float[]{{{vals(points)}}};m={m};
 occupied=new float[]{{{vals(boxes)}}};
 c.beginLayout();
 {extra}
 break;""")
method="""void testDec(int i,int dw,boolean scaled) throws Exception {
  renderer.allowSideReach=renderer.allowNewLegs=true;renderer.scaledGaps=scaled;
   int m=0; float[] occupied=null;
   for(int now:new int[]{1000,1399,1400,1590}){
   float[] pts;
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
  // The 32 original centre cases must still clear the upper cursor edge.
  // The other 16 now fit to its left. Check the entire arm and measured
  // body against the original obstacles, not just the cursor boundary.
  boolean centre=m>=86 || m<=57;
  check(p.replacesCard(sample,c));
  check(p.transitionState(sample).contains("sign=lanes;"));
  check(p.transitionState(sample).contains(centre?"leg=BOTTOM_CENTER;":"leg=RIGHT_CENTER;"));
  check(map.pin.visible && map.pin.point.x==55 && map.pin.point.y==37);
  check(map.pin.style.scale==1f);
  List<RectF> bounds=RecordingMap.primaryBounds(c);
  check(bounds.size()==2);
  for(RectF b:bounds){
    check(centre?b.bottom<=124.4001f:b.right<=344);
    float pad=Math.abs(b.bottom-b.top-78)<.01f?8f:0f;
    for(int k=0;k<occupied.length;k+=4)
      check(b.left+pad>=occupied[k+2]-.01f || b.right-pad<=occupied[k]+.01f
         || b.top+pad>=occupied[k+3]-.01f || b.bottom-pad<=occupied[k+1]+.01f);
  }
}
static void replay21() throws Exception {hud=true;
 for(int i:new int[]{"""+','.join(map(str,rows))+"""})for(int dw:new int[]{0,1})for(boolean scaled:new boolean[]{false,true})
 new HudFactoryPlacement().testDec(i,dw,scaled);
}
"""
assert inside == 9
entry = "public static void main(String[] args) throws Exception {"
replay = p.REPLAY.replace(entry, method + entry + '\n        if(args[0].equals("replay21")){replay21();return;}')
with patch.object(p, "REPLAY", replay):
    p.HudFactoryPlacementTest().run_replay("replay21")
print("PASS 32 centre and 16 side layouts clear, 9/12 anchors inside cursor reservation")
