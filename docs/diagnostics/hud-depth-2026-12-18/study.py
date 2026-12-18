# SPDX-License-Identifier: GPL-3.0-or-later
"""Paired HUD sensitivity test. Run from the repository root, outside the Android build."""
import sys,os,subprocess,json,hashlib,shutil,statistics
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

sys.dont_write_bytecode=True
here=Path(__file__).resolve().parent
out=Path(sys.argv[1]).resolve()
out.mkdir(parents=True,exist_ok=False)
count=int(sys.argv[2]) if len(sys.argv)>2 else 1000
assert count in (10,50,100,200,500,1000)
root=Path.cwd()
sys.path.insert(0,str(root/'docs/diagnostics/hud-joint-2026-12-18'))
import bench

def swap(s,a,b):
    if s.count(a)!=1: raise RuntimeError((a,s.count(a)))
    return s.replace(a,b)

joint=(bench.HERE/'Joint.java').read_text()
joint=swap(joint,'SizeTest.turn = SizeTest.light = hud ? 75 : 100;','SizeTest.turn=95; SizeTest.light=60;')
joint=swap(joint,'            if (!Main.target(f))','            Depth.record(f,r,full,clear,n,goodLane);\n            if (!Main.target(f))')
joint=swap(joint,'        if (out.checkError())','        Depth.print(); if (out.checkError())')
joint=swap(joint,'float w = hud ? 15 : 22, h = hud ? 25 : 36;', '''int level=Depth.level(light.meters());
            float w=Depth.w(15,level,"light"), h=Depth.h(25,level,"light");''')
joint=swap(joint,'Result result = state.step(input);','Result result = Depth.paint(input,state.step(input));')
(out/'Joint.java').write_text(joint)
bench.HERE=out
prep=bench.compare.inputs

def inputs(tmp,hud,src):
    prep(tmp,hud,src)
    shutil.copyfile(here/'Depth.java',tmp/'Depth.java')
    path=tmp/'Frame.java'
    text=swap(path.read_text(),'record Light(int id, Pt point, int seconds) {}',
              'record Light(int id, Pt point, int seconds,double meters) {Light(int id,Pt p,int sec){this(id,p,sec,0);}}')
    path.write_text(text)
    path=tmp/'World.java'
    text=swap(path.read_text(),'new Pt(364, 144.4f)', 'new Pt(364, 1.90f * Integer.getInteger("focus", 72))')
    text=swap(text,'double perspective = 1 + max(0, forward) / 750;', '''double tilt=toRadians(Integer.getInteger("tilt", 60));
            double perspective=1+max(0,forward)/750*(sin(tilt)/sin(toRadians(60)));''')
    text=swap(text,'car.y() - sy * forward / perspective','car.y() - sy * (cos(tilt)/cos(toRadians(60))) * forward / perspective')
    text=swap(text,'floorMod(marker.startSeconds - t / 5, 91)))','floorMod(marker.startSeconds - t / 5, 91),marker.at-now))')
    text=swap(text,'fixed.add(r);','fixed.add(Depth.marker(r,marker.at-now));')
    path.write_text(text)
    # This is an adapter for the historical geometry bench, never a modification of live APK code.
    path=tmp/'Baseline.java'
    text=path.read_text()
    text=swap(text,'private final List<Footprint> LANES = shapes(SizeTest.size(100), SizeTest.size(48), 0, true);','''private List<Footprint> LANES;
    private final Map<Integer,List<Footprint>> laneCache=new HashMap<>(), lightCache=new HashMap<>();
    private int laneQ;''')
    text=swap(text,'renderer.set(f.width(), f.height());','''int tq=Depth.level(f.meters());
        renderer.set(Depth.w(f.width(),tq,"turn"),Depth.h(f.height(),tq,"turn"));
        // The lane marker is 22 m short of its own junction in World.frame.
        laneQ=Depth.level(f.meters()-22);
        LANES=laneCache.computeIfAbsent(laneQ, q->shapes(Depth.w(SizeTest.size(100),q,"lane"),
                        Depth.h(SizeTest.size(48),q,"lane"),0,true));''')
    text=swap(text,'SizeTest.size(100), SizeTest.size(48), true, segment','Depth.w(SizeTest.size(100),laneQ,"lane"), Depth.h(SizeTest.size(48),laneQ,"lane"), true, segment')
    text=swap(text,'signalShapes(int w)','signalShapes(int w,int level)')
    text=swap(text,'SizeTest.lamp(center ? w - 11 : w), SizeTest.lamp(center ? 86 : 67)',
            'Depth.w(SizeTest.lamp(center ? w - 11 : w),level,"light"), Depth.h(SizeTest.lamp(center ? 86 : 67),level,"light")')
    start=text.index('    private final List<Footprint> DOUBLE')
    end=text.index('    private static final class Signal',start)
    text=text[:start]+text[end:]
    text=swap(text,'List<Footprint> options = l.seconds() < 0 ? NO_TIMER : l.seconds() < 10 ? SINGLE : DOUBLE;', '''int w=l.seconds()<0 ? 67 : l.seconds()<10 ? 94 : 107;
            int q=Depth.level(l.meters());
            List<Footprint> options = lightCache.computeIfAbsent(w*1000+q,k->signalShapes(w,q));''')
    text=swap(text,'SizeTest.lamp(107),\n                SizeTest.lamp(86), true, segment','Depth.w(SizeTest.lamp(107),q,"light"),\n                Depth.h(SizeTest.lamp(86),q,"light"), true, segment')
    path.write_text(text)

bench.compare.inputs=inputs
build=out/'classes'
build.mkdir()
sources=bench.compile_inputs(build,None)
assert sources==json.loads((here.parent/'hud-tilt-2026-12-18/compiled.json').read_text())
keys='steps turnClear allFit litSteps litFit litTurn twoSteps twoFit laneSteps laneClear lights lightsClear laneAndLight laneAndLightFit signOnly signOnlyFit'.split()
def single(setup):
    angle,focus,mode,kind,levels,protect=setup
    name='-'.join(map(str,setup))
    path=out/(name+'.csv')
    capture=(angle==55 or (focus==76 and mode=='scale')) and kind=='pending' and levels==16 and protect==0
    with path.open('w') as dst:
        p=subprocess.run([*bench.JAVA,'-Xmx240m','-Ddepth='+mode,'-Dcapture='+str(capture),'-Dtilt='+str(angle),'-Dfocus='+str(focus),
            '-Dlevels='+str(levels),'-Dprotect='+str(protect),'-cp',str(build),'ru.natro.navigation.Joint',
            'hud',kind,str(1000//count)],stdout=dst,stderr=subprocess.PIPE,text=True)
    if p.returncode: raise RuntimeError(p.stderr[-1100:])
    rows,ticks,fits=[json.loads(s) for s in p.stderr.strip().splitlines()[-3:]]
    if capture:
        (out/((mode if angle==55 else str(angle)+'-'+mode)+'.jsonl')).write_text(''.join(p.stderr.splitlines(keepends=True)[:-3]))
    stats=bench.summarize(bench.read(path))
    assert stats['routes']==count and stats['duplicates']==0
    assert stats['target']==sum(r[0] for r in rows)
    assert stats['near']==sum(ticks)==sum(r[0] for r in rows[:2])
    assert stats['nearClear']==sum(r[1] for r in rows[:2])
    assert stats['allFit']==sum(r[2] for r in rows)
    assert sum(fits)==sum(r[2] for r in rows[:2])
    if mode=='fixed' and count==1000:
        prior=json.loads((here.parent/'hud-tilt-2026-12-18'/(kind+'.json')).read_text())[f'{angle}-{focus}']
        assert all(prior[k]==v for k,v in stats.items()),[k for k,v in stats.items() if prior[k]!=v]
    bands={k:dict(zip(keys,row)) for k,row in zip(['20-60','61-150','151-245','246-800'],rows)}
    for band, subset in [('20-150',rows[:2]),('151-800',rows[2:])]:
        bands[band]=dict(zip(keys,map(sum,zip(*subset))))
    print(name,stats['routes'],stats['turns'],stats['gaps'],stats['directLightMoves'],[r[:5] for r in rows],flush=True)
    return (name,dict(counts=stats,bands=bands),ticks,fits)

cases=[(a,y,m,kind,16,0) for a,y,kind in [(55,76,'pending'),(60,72,'pending'),(60,76,'pending'),(68,76,'pending'),(55,76,'handoff')]
       for m in ('fixed','scale','relief','tilt','inset')]
cases.extend([(55,76,'relief','pending',4,0),(55,76,'relief','pending',16,35)])
results={}
with ThreadPoolExecutor(max_workers=int(os.environ.get('DEPTH_WORKERS','2'))) as pool:
    for name,case,ticks,fits in pool.map(single,cases):
        sig=name.split('-')
        if sig[2]=='fixed':
            base=case
            baseTicks=ticks
            baseFits=fits
        if sig[2]!='fixed' and (sig[4]!='16' or sig[5]!='0'):
            base=results['55-76-fixed-pending-16-0']
            baseTicks,baseFits=origin
        if name=='55-76-fixed-pending-16-0': origin=(ticks,fits)
        assert baseTicks==ticks
        for band,d in case['bands'].items():
            for k in ('steps','lights','litSteps','laneSteps','twoSteps','laneAndLight','signOnly'):
                assert d[k]==base['bands'][band][k]
        delta=[a-b for a,b,t in zip(fits,baseFits,ticks) if t]
        case['pairedRoutes20to150']=dict(better=sum(d>0 for d in delta),same=delta.count(0),
            worse=sum(d<0 for d in delta),medianDeltaSteps=statistics.median(delta))
        if sig[2]=='inset':
            assert min(delta)>=0 and all(case['counts'][k]==base['counts'][k]
                for k in ['gaps','missed','visible','signs','flips','directLightMoves','gapTicks'])
        results[name]=case
        (out/'results.json').write_text(json.dumps(results,indent=2)+'\n')
