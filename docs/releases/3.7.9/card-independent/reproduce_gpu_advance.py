#!/usr/bin/env python3
"""Independent production-bound async GPU ordering and negative controls."""
import argparse
import hashlib
import importlib.util
import json
from pathlib import Path
import subprocess

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
BASELINE = '09fde4549071e0aa2412508d48a818a2c9477728'
NAMES = ('PrimaryTurnObserver', 'PrimaryTurnSample', 'StockTurnPixelMatcher', 'ReflectMethods')
CASES = ('independent_gpu_advance', 'independent_original_timestamp',
         'independent_dual_turn', 'independent_new_source',
         'independent_new_competitor', 'independent_removed_competitor',
         'independent_association_change', 'independent_camera_change',
         'independent_surface_change', 'independent_deadline',
         'independent_route_change', 'independent_worker_new_competitor',
         'independent_worker_removed_competitor',
         'independent_callback_owner_collision',
         'independent_callback_history_collision',
         'independent_later_tile_revision',
         'independent_later_tile_retired_revision')

HARNESS_CASES = r'''
        case "independent_later_tile_revision":
        case "independent_later_tile_retired_revision": {
            window.w=view.width=1280;window.h=view.height=100;
            screen=new Bitmap(1280,100);view.children.clear();
            view.children.add(new PlatformGLSurfaceView(screen));
            RouteTurnFrame left=turn(10,40,40),right=turn(11,1000,40);
            turns=Arrays.asList(left,right);
            poll();
            PixelCopy.Request firstRead=last();
            StockTurnTextures.Texture advanced=texture(100);advanced.source=original.source;
            select(advanced);paint(left,advanced);
            for(int row=0;row<firstRead.target.h;row++)
                System.arraycopy(screen.pixels,(firstRead.crop.top+row)*screen.w+firstRead.crop.left,
                    firstRead.target.pixels,row*firstRead.target.w,firstRead.target.w);
            firstRead.finish(0);
            long waitUntil=System.nanoTime()+2_000_000_000L;
            while(PixelCopy.requests.size()<2&&System.nanoTime()<waitUntil){Handler.drain();Thread.sleep(1);}
            check(PixelCopy.requests.size()==2,"far turns must have independent crop reads");
            PixelCopy.Request secondRead=last();
            StockTurnTextures.Texture later=texture(101);later.source=original.source;
            for(int p=0;p<later.bitmap.pixels.length;p++)
                if(later.bitmap.pixels[p]==0xff234aca)later.bitmap.pixels[p]=0xff1b9920;
            if(which.equals("independent_later_tile_retired_revision"))
                StockTurnTextures.recent.put(window,Collections.singletonList(later));
            else select(later);
            paint(right,later);
            for(int row=0;row<secondRead.target.h;row++)
                System.arraycopy(screen.pixels,(secondRead.crop.top+row)*screen.w+secondRead.crop.left,
                    secondRead.target.pixels,row*secondRead.target.w,secondRead.target.w);
            complete(0);
            check(stored()==null,"later tile's unexamined GPU revision cannot establish a unique earlier turn");
            break;
        }
        case "independent_gpu_advance":
        case "independent_original_timestamp":
        case "independent_dual_turn":
        case "independent_new_source":
        case "independent_new_competitor":
        case "independent_removed_competitor":
        case "independent_association_change":
        case "independent_camera_change":
        case "independent_surface_change":
        case "independent_deadline":
        case "independent_route_change":
        case "independent_worker_new_competitor":
        case "independent_worker_removed_competitor":
        case "independent_callback_owner_collision":
        case "independent_callback_history_collision": {
            StockTurnTextures.Texture negative=texture(3);
            for(int p=0;p<negative.bitmap.pixels.length;p++)
                if(negative.bitmap.pixels[p]==0xff234aca)negative.bitmap.pixels[p]=0xffa82020;
            boolean twoOwners=which.equals("independent_removed_competitor")
                ||which.equals("independent_worker_removed_competitor")
                ||which.equals("independent_callback_owner_collision")
                ||which.equals("independent_callback_history_collision");
            if(twoOwners)
                StockTurnTextures.byWindow.put(window,Arrays.asList(original,negative));
            check(stored()==null,"first acquisition cannot borrow an earlier proof");
            long requestedAt=SystemClock.now;
            poll();
            PixelCopy.Request request=last();
            StockTurnTextures.Texture newer=texture(100);newer.source=original.source;
            if(which.equals("independent_new_source"))newer.source=new Object();
            if(which.equals("independent_association_change"))newer.associationRevision++;
            select(newer);
            if(twoOwners&&!which.equals("independent_removed_competitor"))
                StockTurnTextures.byWindow.put(window,Arrays.asList(newer,negative));
            if(which.equals("independent_callback_owner_collision")
                    ||which.equals("independent_callback_history_collision")){
                newer.card="owner-a-output";
                StockTurnTextures.Texture alternate=texture(101);alternate.source=negative.source;
                alternate.card="owner-b-different-output";
                if(which.equals("independent_callback_owner_collision"))
                    StockTurnTextures.byWindow.put(window,Arrays.asList(newer,alternate));
                else StockTurnTextures.recent.put(window,Collections.singletonList(alternate));
            }
            if(which.equals("independent_new_competitor")){
                StockTurnTextures.Texture competitor=texture(3);
                StockTurnTextures.byWindow.put(window,Arrays.asList(newer,competitor));
            }
            Arrays.fill(screen.pixels,0xff040506);paint(second,newer);
            if(which.equals("independent_dual_turn"))paint(first,newer);
            // PixelCopy is asynchronous. Emulate the completed GPU read here,
            // after native commands/texture and displayed pixels advanced.
            for(int row=0;row<request.target.h;row++)
                System.arraycopy(screen.pixels,(request.crop.top+row)*screen.w+request.crop.left,
                    request.target.pixels,row*request.target.w,request.target.w);
            if(which.equals("independent_original_timestamp"))SystemClock.now+=300;
            if(which.equals("independent_camera_change"))window.dx=25;
            if(which.equals("independent_surface_change"))view.children.clear();
            if(which.equals("independent_route_change")){epoch++;poll();}
            if(which.equals("independent_deadline"))SystemClock.now+=901;
            boolean workerChange=which.startsWith("independent_worker_");
            if(workerChange){
                Bitmap.entered=new java.util.concurrent.CountDownLatch(1);
                Bitmap.resume=new java.util.concurrent.CountDownLatch(1);
                request.finish(0);
                check(Bitmap.entered.await(2,java.util.concurrent.TimeUnit.SECONDS),"worker entered after callback snapshot");
                if(which.equals("independent_worker_new_competitor"))
                    StockTurnTextures.byWindow.put(window,Arrays.asList(newer,negative));
                else select(newer);
                Bitmap.resume.countDown();
            }
            if(which.equals("independent_route_change")){
                request.finish(0);Handler.drain();Thread.sleep(20);Handler.drain();
            }else complete(0);
            if(workerChange){Bitmap.entered=null;Bitmap.resume=null;}
            s=stored();
            boolean positive=which.equals("independent_gpu_advance")||which.equals("independent_original_timestamp");
            if(positive){
                check(s!=null,"fresh completed GPU pixels must acquire the advanced texture on the first callback");
                check(s.turn==second&&s.texture==newer,"the exact newer texture at its proven route point is selected");
                check(s.sampledAt==requestedAt,"callback must not reset proof age to a later timestamp");
                check(s.routeEpoch==epoch,"route epoch remains exact");
            }else check(s==null,"changed scene/source, ambiguity or expiry must never produce a proof: "+which);
            break;
        }
'''

def sha(data):
    return hashlib.sha256(data).hexdigest()

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--variant', choices=['baseline', 'current'], required=True)
    parser.add_argument('--out', type=Path, required=True)
    args = parser.parse_args()
    out = args.out.resolve()
    out.mkdir(parents=True, exist_ok=True)
    fixture_path = HERE / 'observer-fixture-baseline.py'
    spec = importlib.util.spec_from_file_location('frozen_observer_fixture', fixture_path)
    fixture = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(fixture)
    java = dict(fixture.JAVA)
    key = 'ru/natro/navigation/PrimaryTurnReplay.java'
    marker = '        switch(which) {'
    assert java[key].count(marker) == 1
    java[key] = java[key].replace(marker, marker + HARNESS_CASES)
    sources = []
    for name, body in java.items():
        file = out / 'fixture' / name
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(body)
        sources.append(str(file))
    receipts = []
    for name in NAMES:
        path = f'navigator-mod/src/main/java/ru/natro/navigation/{name}.java'
        if args.variant == 'baseline':
            data = subprocess.check_output(['git', 'show', f'{BASELINE}:{path}'], cwd=ROOT)
        else:
            data = (ROOT / path).read_bytes()
        file = out / 'production' / f'{name}.java'
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_bytes(data)
        sources.append(str(file))
        receipts.append({'path': path, 'sha256': sha(data)})
    classes = out / 'classes'
    classes.mkdir(exist_ok=True)
    compile_result = subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', str(classes), *sources],
                                    text=True, capture_output=True)
    (out / 'compile.log').write_text(compile_result.stdout + compile_result.stderr)
    results = []
    if compile_result.returncode == 0:
        for case in CASES:
            result = subprocess.run(['java', '-cp', str(classes), 'ru.natro.navigation.PrimaryTurnReplay', case],
                                    text=True, capture_output=True, timeout=15)
            (out / f'{case}.log').write_text(result.stdout + result.stderr)
            results.append({'case': case, 'passed': result.returncode == 0,
                            'returncode': result.returncode,
                            'diagnostic': (result.stdout + result.stderr).strip()[:1200]})
    summary = {'variant': args.variant, 'baseline_commit': BASELINE,
               'fixture_sha256': sha(fixture_path.read_bytes()),
               'runner_sha256': sha(Path(__file__).read_bytes()),
               'production_sources': receipts,
               'compile_returncode': compile_result.returncode,
               'cases': results,
               'passed': sum(r['passed'] for r in results),
               'failed': sum(not r['passed'] for r in results),
               'scope': 'Production observer/matcher; synthetic platform boundary; FIELD not established'}
    (out / 'summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    print(json.dumps({'variant': args.variant, 'compile': compile_result.returncode,
                      'passed': summary['passed'], 'failed': summary['failed'],
                      'summary': str(out / 'summary.json')}))
    return int(compile_result.returncode != 0 or summary['failed'] != 0)

if __name__ == '__main__':
    raise SystemExit(main())
