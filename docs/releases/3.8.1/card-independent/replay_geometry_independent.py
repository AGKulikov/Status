"""Independent current-source proof checks across native geometry changes.

Synthetic Android/native surfaces; production factory, command generations,
texture registry, observer, pixel matcher and current-card consumer. This is a
source-causal regression, not a replay of private FIELD pixels.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import time

REPO = Path(os.environ['CARD_FIXTURE_ROOT']) if os.environ.get('CARD_FIXTURE_ROOT') else next(
    p for p in (Path.cwd(), *Path(__file__).resolve().parents) if (p/'tools/tests').is_dir())
sys.path.insert(0, str(REPO / 'tools/tests'))
from test_primary_turn_callback_revisions import sources as async_fixtures
from test_turn_card_source_integration import SOURCES

PRODUCTION = ('PrimaryTurnObserver', 'PrimaryTurnSample', 'StockTurnPixelMatcher',
              'ReflectMethods', 'StockTurnTextures', 'StockManeuverCommands',
              'ManeuverDestinationVisibility')
CASES = ('shrink', 'shrink_anchor', 'expand_covered', 'edge_exact',
         'edge_one_out', 'newly_eligible_competitor', 'clipped_competitor',
         'new_owner', 'arrow_aba', 'route_epoch', 'expired',
         'later_tile_geometry', 'old_pixels')

JAVA = r'''
 void describeGeometryCapture(String scenario,PixelCopy.Request request)throws Exception {
  java.lang.reflect.Field cb=PixelCopy.Request.class.getDeclaredField("callback");cb.setAccessible(true);
  Object callback=cb.get(request),captured=null;
  for(java.lang.reflect.Field f:callback.getClass().getDeclaredFields())if(f.getType().getSimpleName().equals("ObservedScene")) {
   f.setAccessible(true);captured=f.get(callback);break;
  }
  check(captured!=null,"actual PixelCopy callback retains measured scene");
  java.lang.reflect.Field workField=captured.getClass().getDeclaredField("work");workField.setAccessible(true);
  StockTurnPixelMatcher.WorkBudget work=(StockTurnPixelMatcher.WorkBudget)workField.get(captured);
  java.lang.reflect.Field count=captured.getClass().getDeclaredField("trialCount");count.setAccessible(true);
  check(work.used()<=25165824L&&count.getInt(captured)<=64,"new trials share unchanged global bounds");
  System.out.println("GEOMETRY_WORK case="+scenario+" used="+work.used()+" trials="+count.getInt(captured)+" stopped="+work.stopped());
 }
 void independentGeometry(String scenario)throws Exception {
  turns=Arrays.asList(target);
  Factory covering=null;Turn coveringView=null;
  if(scenario.equals("shrink_anchor")) {
   factory.single.anchorX=.5f;factory.single.anchorY=.5f;
  }
  if(scenario.equals("expand_covered")) {
   covering=new Factory();covering.single.textureWidth=64;covering.single.textureHeight=48;
   coveringView=((BalloonFactory)StockTurnTextures.wrapFactory(window,covering)).createManeuverBalloonView();
   coveringView.setManeuverImage(new ResourceId("context_ra_turn_right"));
   coveringView.setNextRoadName("Independent other owner");coveringView.setDistance("160","м");
   coveringView.createTexture();
  }
  RouteTurnFrame competitor=new RouteTurnFrame("future","RIGHT",32,
   scenario.equals("clipped_competitor")?230:220,0,12,0);
  RouteTurnFrame distant=new RouteTurnFrame("distant","RIGHT",70,190,0,12,0);
  if(scenario.equals("newly_eligible_competitor")||scenario.equals("clipped_competitor"))
   turns=Arrays.asList(target,competitor);
  if(scenario.equals("later_tile_geometry"))turns=Arrays.asList(target,distant);
  prepareHistory();
  StockTurnTextures.Texture initial=null;
  for(StockTurnTextures.Texture t:StockTurnTextures.forWindow(window))
   if(t.bitmap.getWidth()==32)initial=t;
  check(initial!=null,"native request texture exists");
  Arrays.fill(screen.pixels,0);paint(target,initial);
  check(poll()==null,"fixed is stale and map owner has no prior proof");
  PixelCopy.Request requested=PixelCopy.requests.get(PixelCopy.requests.size()-1);
  long requestedAt=SystemClock.now;SystemClock.now+=50;
  factory.single.textureWidth=16;factory.single.textureHeight=12;
  if(scenario.equals("shrink_anchor")) {
   factory.single.anchorX=.75f;factory.single.anchorY=.75f;
  }
  if(scenario.equals("edge_exact")||scenario.equals("edge_one_out")) {
   factory.single.textureWidth=24;factory.single.textureHeight=16;
   if(scenario.equals("edge_one_out"))factory.single.anchorX=1f/24;
  }
  if(scenario.equals("expand_covered")) {
   factory.single.textureWidth=40;factory.single.textureHeight=30;
  }
  if(scenario.equals("arrow_aba")) {
   nativeView.setManeuverImage(new ResourceId("context_ra_turn_left"));
   nativeView.setManeuverImage(new ResourceId("context_ra_turn_right"));
  }
  nativeView.setDistance("80","м");nativeView.createTexture();
  StockTurnTextures.Texture replacement=null;
  for(StockTurnTextures.Texture t:StockTurnTextures.forWindow(window))
   if(t.source==initial.source)replacement=t;
  check(replacement!=null&&replacement!=initial,"real native wrapper captured replacement geometry");
  Arrays.fill(screen.pixels,0);
  paint(target,scenario.equals("old_pixels")?initial:replacement);
  if(scenario.equals("newly_eligible_competitor")||scenario.equals("clipped_competitor"))paint(competitor,replacement);
  if(scenario.equals("new_owner"))nativeView=wrapped.createManeuverBalloonView();
  if(scenario.equals("route_epoch")) {
   epoch++;poll();requested.finish(0);Handler.drain();
   check(poll()==null&&source(null).isEmpty(),"late old-route pixels cannot authorize a new epoch");
   return;
  }
  if(scenario.equals("expired"))SystemClock.now=requestedAt+901;
  if(scenario.equals("later_tile_geometry")) {
   PixelCopy.Request firstRequest=PixelCopy.requests.get(PixelCopy.requests.size()-1);
   firstRequest.finish(0);
   long end=System.nanoTime()+2_000_000_000L;
   while(PixelCopy.requests.get(PixelCopy.requests.size()-1)==firstRequest&&System.nanoTime()<end){Handler.drain();Thread.sleep(1);}
   if(PixelCopy.requests.get(PixelCopy.requests.size()-1)==firstRequest) {
    check(poll()==null&&source(null).isEmpty(),"an earlier fail-closed geometry result never yields proof");
    System.out.println("later_tile_geometry: stopped before second crop");
    return;
   }
   System.out.println("later_tile_geometry: second crop reached");
   factory.single.textureWidth=20;factory.single.textureHeight=14;
   nativeView.setDistance("75","м");nativeView.createTexture();
   StockTurnTextures.Texture later=StockTurnTextures.forWindow(window).get(0);
   paint(distant,later);
  }
  complete();PrimaryTurnSample observed=poll();describeGeometryCapture(scenario,requested);
  boolean positive=scenario.equals("shrink")||scenario.equals("shrink_anchor")||scenario.equals("expand_covered")
   ||scenario.equals("edge_exact")||scenario.equals("old_pixels");
  if(!positive) {
   check(observed==null,"unknown coverage, new owner, ABA, route or late revision must remain unproved: "+scenario);
   check(source(null).isEmpty(),"negative sample must not leave a hidden live binding: "+scenario);
   return;
  }
  check(observed!=null&&observed.turn==target,"exact fresh native pixels must acquire current turn proof: "+scenario);
  check(observed.texture==(scenario.equals("old_pixels")?initial:replacement),"proof uses measured geometry revision");
  check(observed.sampledAt==requestedAt,"geometry cannot extend original sample time");
  check(distance(source(observed)).equals("80"),"real current-card consumer uses measured owner live command");
  SystemClock.now+=30;nativeView.setDistance("70","м");
  check(distance(source(null)).equals("70"),"binding supplies only proved owner's live distance");
  check(StockTurnTextures.currentCard(window,3,true,nextIdentity,observed,SystemClock.now).isEmpty(),
   "same-arrow future identity cannot consume current proof");
 }
'''


def fixtures():
    result = dict(SOURCES)
    result['android/view/PixelCopy.java'] = async_fixtures()['android/view/PixelCopy.java']
    result['com/yandex/mapkit/ScreenPoint.java'] = '''package com.yandex.mapkit;
public class ScreenPoint {private final float x,y;public ScreenPoint(){this(0,0);}
 public ScreenPoint(float x,float y){this.x=x;this.y=y;}public float getX(){return x;}public float getY(){return y;}}'''
    native = 'ru/yandex/yandexnavi/ui/guidance/context/ManeuverBalloonViewImpl.java'
    result[native] = result[native].replace('public String distance=',
        'public int textureWidth=32,textureHeight=24;public float anchorX,anchorY;public String distance=')
    result[native] = result[native].replace('new com.yandex.mapkit.ScreenPoint()',
        'new com.yandex.mapkit.ScreenPoint(anchorX,anchorY)')
    result[native] = result[native].replace('new android.graphics.Bitmap(32,24)',
        'new android.graphics.Bitmap(textureWidth,textureHeight)')
    result[native] = result[native].replace('y<21','y<textureHeight-3').replace('x<29','x<textureWidth-3').replace('y*32+x','y*textureWidth+x')
    replay = 'ru/natro/navigation/TurnCardIntegrationReplay.java'
    result[replay] = result[replay].replace('int x=(int)at.longitude,y=(int)at.latitude;Bitmap b=art.bitmap;',
        'Bitmap b=art.bitmap;int x=Math.round((float)at.longitude-art.anchorX*b.w),y=Math.round((float)at.latitude-art.anchorY*b.h);')
    result[replay] = result[replay].replace('for(int row=0;row<b.h;row++)System.arraycopy(b.pixels,row*b.w,screen.pixels,(y+row)*screen.w+x,b.w);',
        'for(int row=0;row<b.h;row++)for(int col=0;col<b.w;col++)if(x+col>=0&&x+col<screen.w&&y+row>=0&&y+row<screen.h)screen.pixels[(y+row)*screen.w+x+col]=b.pixels[row*b.w+col];')
    result[replay] = result[replay].replace(' public static void main(String[] args)throws Exception {',
        JAVA + ' public static void main(String[] args)throws Exception {')
    result[replay] = result[replay].replace('TurnCardIntegrationReplay.class.getDeclaredMethod(args[0]).invoke(replay);',
        'replay.independentGeometry(args[0]);')
    return result


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--source-root', type=Path, required=True)
    parser.add_argument('--revision', help='Read the complete production classes from this exact Git revision')
    parser.add_argument('--receipt', type=Path, required=True)
    parser.add_argument('--cases', nargs='*', default=list(CASES))
    args = parser.parse_args()
    jar = Path(os.environ.get('JSON_JAR', str(Path(__file__).parent / 'json-20240303.jar')))
    mod = args.source_root / 'navigator-mod/src/main/java/ru/natro/navigation'
    def source(name):
        if args.revision:
            return subprocess.check_output(['git','-C',str(args.source_root),'show',args.revision+
                ':navigator-mod/src/main/java/ru/natro/navigation/'+name+'.java'])
        return (mod/(name+'.java')).read_bytes()
    production = {x:source(x) for x in PRODUCTION}
    hashes = {x:hashlib.sha256(body).hexdigest() for x,body in production.items()}
    with tempfile.TemporaryDirectory() as tmp:
        output = Path(tmp)
        paths = []
        fixture_sources=fixtures()
        for name, body in fixture_sources.items():
            path = output/name;path.parent.mkdir(parents=True,exist_ok=True);path.write_text(body);paths.append(str(path))
        for name, body in production.items():
            path = output/'ru/natro/navigation'/(name+'.java');path.parent.mkdir(parents=True,exist_ok=True)
            path.write_bytes(body);paths.append(str(path))
        command = ['java','com.sun.tools.javac.Main','-cp',str(jar),'-d',tmp,*paths]
        compiled = subprocess.run(command,text=True,capture_output=True)
        if compiled.returncode:
            print(compiled.stdout+compiled.stderr);raise SystemExit(compiled.returncode)
        results = []
        for case in args.cases:
            started=time.perf_counter()
            result = subprocess.run(['java','-cp',tmp+os.pathsep+str(jar),
                'ru.natro.navigation.TurnCardIntegrationReplay',case],text=True,capture_output=True,timeout=10)
            results.append({'case':case,'exit_code':result.returncode,'stderr':result.stderr,'stdout':result.stdout,
                            'executor_elapsed_seconds':round(time.perf_counter()-started,6)})
            print(case,'PASS' if result.returncode==0 else 'FAIL')
        receipt={'source_root':str(args.source_root),'source_revision':args.revision,'production_sha256':hashes,
                 'source_unchanged_during_run':all(source(x)==body for x,body in production.items()),
                 'fixture_sha256':{name:hashlib.sha256(body.encode()).hexdigest() for name,body in fixture_sources.items()},
                 'runner_sha256':hashlib.sha256(Path(__file__).read_bytes()).hexdigest(),
                 'cases':results,'passed':sum(x['exit_code']==0 for x in results),'total':len(results),
                 'scope':'Synthetic native/Android, frozen production chain. Not FIELD pixel replay; executor elapsed includes JVM and fixture startup, not KX11 performance.'}
        args.receipt.parent.mkdir(parents=True,exist_ok=True)
        args.receipt.write_text(json.dumps(receipt,ensure_ascii=False,indent=2)+'\n')
        print('Receipt:',args.receipt)


if __name__ == '__main__':
    main()
