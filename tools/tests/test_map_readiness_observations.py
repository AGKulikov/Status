"""Execute real renderer load/handoff methods; optional tile stats cannot veto a ready sign."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
RENDERER = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation/HudMapRenderer.java'


def method(source, signature):
    start = source.index(signature)
    body = source.index('{', start)
    depth = 1
    at = body + 1
    while depth:
        if source[at] == '{':
            depth += 1
        elif source[at] == '}':
            depth -= 1
        at += 1
    return source[start:at]


class MapReadinessObservationsTest(unittest.TestCase):
    def test_real_renderer_zero_count_stale_callbacks_and_handoff(self):
        source = RENDERER.read_text()
        methods = '\n'.join(method(source, signature) for signature in (
            'boolean hasManeuverReplacement()', 'String maneuverReplacementIdentity()',
            'private void reportMapReady(String observation)', 'private void observeMapLoading()',
            'private void acknowledgeMapContent()'))
        fixture = '''package ru.natro.navigation;
import java.util.*;
import com.yandex.mapkit.map.*;
class Replay {
 interface ReadinessReporter {void onMapReady(long generation,String observation);}
 ReadinessReporter readinessReporter;
 Object map=new Object(),mapLoadedListener;
 long generation=7;
 boolean mapConfigured=true,runtimeSurfaceAttached=true,mapContentLoaded,mapReadyReported;
 long lastMapObservationGeneration=-1;String lastMapObservation="";
 Profile profile=new Profile(); Layer laneGuidanceMapLayer=new Layer();
 String displayName="HUD";
 static final String TAG="test";
 static Object invoke(Object o,String name,Class<?>[] types)throws Exception{return o.getClass().getMethod(name,types).invoke(o);}
 static String shortMessage(Throwable t){return t.getClass().getSimpleName();}
 static class Profile {boolean enabled=true;}
 static class Layer {boolean ready;String identity="turn-a";
  boolean hasManeuverReplacement(){return ready;} String maneuverReplacementIdentity(){return identity;}}
''' + methods + '''
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  Replay r=new Replay();List<String> events=new ArrayList<>();
  r.readinessReporter=(g,s)->{check(g==7);events.add(s);};
  r.observeMapLoading();MapLoadedListener callback=(MapLoadedListener)r.mapLoadedListener;
  callback.onMapLoaded(new Stats(0));
  check(events.equals(Arrays.asList("loaded_content_unknown"))&&!r.mapReadyReported);
  for(int i=0;i<1000;i++)callback.onMapLoaded(new Stats(0));check(events.size()==1);
  // Real sign readiness remains necessary, separately from inconclusive optional tile counts.
  check(!r.hasManeuverReplacement());r.laneGuidanceMapLayer.ready=true;
  check(r.hasManeuverReplacement()&&r.maneuverReplacementIdentity().equals("turn-a"));
  r.runtimeSurfaceAttached=false;check(!r.hasManeuverReplacement());r.runtimeSurfaceAttached=true;
  r.mapConfigured=false;check(!r.hasManeuverReplacement());r.mapConfigured=true;
  r.profile.enabled=false;check(!r.hasManeuverReplacement());r.profile.enabled=true;
  callback.onMapLoaded(new Stats(5));check(r.mapReadyReported&&events.get(events.size()-1).equals("ready"));
  int positive=events.size();callback.onMapLoaded(new Stats(0));check(events.size()==positive);
  callback.onMapLoaded(new Stats(-1));check(events.size()==positive);
  // A callback for a revoked generation/map cannot update its successor.
  r.generation++;r.mapContentLoaded=false;r.mapReadyReported=false;callback.onMapLoaded(new Stats(9));
  check(!r.mapContentLoaded&&!r.mapReadyReported&&events.size()==positive);
  r.generation=7;r.map=new Object();callback.onMapLoaded(new Stats(9));check(events.size()==positive);
  r.observeMapLoading();callback=(MapLoadedListener)r.mapLoadedListener;
  callback.onMapLoaded(new Stats(-1));check(events.get(events.size()-1).equals("load_stats_unavailable"));
  MapLoadedListenerBinding.fail=true;r.observeMapLoading();check(r.mapLoadedListener==null);
  check(events.get(events.size()-1).equals("load_observer_unavailable"));
  check(r.runtimeSurfaceAttached&&r.hasManeuverReplacement());
  r.readinessReporter=(g,s)->{throw new AssertionError("sink failed");};r.reportMapReady("ready");
  check(r.runtimeSurfaceAttached&&r.hasManeuverReplacement());
 }
}
class Log {static void w(String t,String s){}}
class NavigationBridgeClient {static void reportDiagnostic(String s){}}
class MapLoadedListenerBinding {
 static boolean fail;
 static void set(Object map,Object listener){if(fail)throw new IllegalStateException();}
}
'''
        files = {
            'ru/natro/navigation/Replay.java': fixture,
            'com/yandex/mapkit/map/MapLoadedListener.java': '''package com.yandex.mapkit.map;
public interface MapLoadedListener {void onMapLoaded(Stats stats);}''',
            'com/yandex/mapkit/map/Stats.java': '''package com.yandex.mapkit.map;
public class Stats {final int count;public Stats(int c){count=c;}
public int getRenderObjectCount(){if(count<0)throw new IllegalStateException();return count;}}''',
        }
        with tempfile.TemporaryDirectory() as tmp:
            paths=[]
            for name,text in files.items():
                path=Path(tmp)/name;path.parent.mkdir(parents=True,exist_ok=True);path.write_text(text);paths.append(str(path))
            built=subprocess.run(['java','com.sun.tools.javac.Main','-d',tmp,*paths],capture_output=True,text=True)
            self.assertEqual(built.returncode,0,built.stderr)
            ran=subprocess.run(['java','-cp',tmp,'ru.natro.navigation.Replay'],capture_output=True,text=True)
            self.assertEqual(ran.returncode,0,ran.stderr)


if __name__ == '__main__':
    unittest.main()
