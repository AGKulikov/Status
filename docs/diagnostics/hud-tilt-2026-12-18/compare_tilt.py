# SPDX-License-Identifier: GPL-3.0-or-later
"""Sensitivity test on the existing synthetic road fixture, not a MapKit camera emulator."""
from pathlib import Path
import os, sys, json, csv, math, subprocess, time
from concurrent.futures import ThreadPoolExecutor

root = Path.cwd()
output = Path(sys.argv[1]).resolve()
output.mkdir(exist_ok=True, parents=True)
count = int(sys.argv[2]) if len(sys.argv) > 2 else 1000
assert count in (10, 50, 100, 200, 500, 1000)
mode = sys.argv[3] if len(sys.argv)>3 else "handoff"
assert mode in ("handoff","pending")
sys.dont_write_bytecode = True
sys.path.insert(0, str(root/'docs/diagnostics/hud-joint-2026-12-18'))
import bench
original = bench.HERE
build = output/'classes'
build.mkdir(exist_ok=True)
def replaced(s, before, after):
    assert s.count(before)==1, before
    return s.replace(before, after)

# The original movement bench does not specify degrees. Match its local vertical scale
# at nominal 60 degrees and vary only the longitudinal compression around it. Keep
# the same pixel width per unit, the same zoom timeline and all vehicle overlays.
joint = (original/'Joint.java').read_text()
joint = replaced(joint, 'SizeTest.turn = SizeTest.light = hud ? 75 : 100;',
                  'SizeTest.turn=95; SizeTest.light=60;')
joint = replaced(joint, '            if (!Main.target(f))', '''
            TiltStats.frame(f, full, clear, n, goodLane);
            if (!Main.target(f))''')
joint = replaced(joint, '        if (out.checkError())','        TiltStats.print(); if (out.checkError())')
(output/'Joint.java').write_text(joint)
bench.HERE = output
original_inputs = bench.compare.inputs
def inputs(tmp, hud, src):
    original_inputs(tmp, hud, src)
    path=tmp/'World.java'
    text=path.read_text()
    text=replaced(text, 'new Pt(364, 144.4f)', 'new Pt(364, 1.90f * Integer.getInteger("focus", 72))')
    text=replaced(text, 'double perspective = 1 + max(0, forward) / 750;',
        '''double tilt=toRadians(Integer.getInteger("tilt", 60));
            double perspective=1+max(0,forward)/750*(sin(tilt)/sin(toRadians(60)));''')
    text=replaced(text,'car.y() - sy * forward / perspective','car.y() - sy * (cos(tilt)/cos(toRadians(60))) * forward / perspective')
    path.write_text(text)
    (tmp/'TiltStats.java').write_text("""
package ru.natro.navigation;
final class TiltStats {
    static int[] a = new int[12];
    static void frame(Frame f, boolean full, boolean clear, int lights, boolean lane) {
        if(f.meters()<20 || f.meters()>150) return;
        a[0]++;
        if(Main.target(f)) a[1]++;
        if(clear) a[2]++;
        if(full) a[3]++;
        if(lights>0) { a[4]++; if(clear) a[5]++; if(full) a[6]++; }
        if(f.lane()!=null) { a[7]++; if(lane) a[8]++; }
        if(f.meters()<=60){a[9]++; if(clear) a[10]++; if(full) a[11]++;}
    }
    static void print(){System.err.println(java.util.Arrays.toString(a));}
}
""")
bench.compare.inputs=inputs
hashes=bench.compile_inputs(build,None)
(output/'compiled.json').write_text(json.dumps(hashes,indent=2))
def run(pair):
    angle,focus=pair
    name=f'{angle}-{focus}'
    started=time.monotonic()
    file=output/(name+'.csv')
    with file.open('w') as f:
        p=subprocess.run([*bench.JAVA,'-Dtilt='+str(angle),'-Dfocus='+str(focus),
            '-cp',str(build),'ru.natro.navigation.Joint','hud',mode,str(1000//count)],
            stdout=f,stderr=subprocess.PIPE,text=True)
    if p.returncode: raise RuntimeError(p.stderr[-1000:])
    near=json.loads(p.stderr.strip().splitlines()[-1])
    totals=bench.summarize(bench.read(file))
    assert totals['routes']==count and totals['ticks']>near[0]>0
    assert totals['near']==near[1] and totals['nearClear']==near[2]
    assert totals['duplicates']==0
    totals.update(dict(zip('approach inView turnClear complete withLights turnWithLights completeWithLights withLanes laneVisible last60 lastClear lastComplete'.split(),near)))
    print(name, round(time.monotonic()-started,1),totals['turns'],near,flush=True)
    return (name,totals)
with ThreadPoolExecutor(max_workers=int(os.environ.get('TILT_WORKERS','1'))) as pool:
    results=dict(pool.map(run,[(60,72),(65,72),(68,72),(60,76),(65,76),(68,76),(55,72),(55,76),(75,72),(75,76),(80,72),(80,76),(60,80)]))
for key in ('approach','turns','ticks','last60'):
    assert len(set(s[key] for s in results.values()))==1
(output/'summary.json').write_text(json.dumps(results,indent=2)+'\n')
