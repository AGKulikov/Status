"""Exercise bounded composition receipts, independently of physical display claims."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]


class MapCompositionDiagnosticsTest(unittest.TestCase):
    def test_actual_receipts_are_bounded_and_rejections_remain_observable(self):
        replay = r'''package ru.natro.navigation;
public class CompositionDiagnosticReplay {
 static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
 public static void main(String[] ignored){
  MapCompositionDiagnostics d=new MapCompositionDiagnostics();
  d.appliedScales(95,60,165);
  float[] clip={1,2,728,190,12,8,9},rects=new float[256];
  for(int i=0;i<rects.length;i++)rects[i]=i;
  String first=d.record(0,"hudMap","accepted",5,80,728,190,true,clip,rects);
  check(first.contains("generation=5, revision=80")&&first.contains("renderer_attached=true"),"exact receipt identity");
  check(first.contains("clip=[1.0:2.0:728.0:190.0:12.0:8.0:9.0]"),"actual clipping/rounding/fade coordinates");
  check(first.contains("protected_count=64")&&first.contains("first_rects=[0.0:1.0:"),"bounded rectangle preview");
  check(!first.contains(":16.0")&&first.length()<650,"do not dump whole composition");
  check(first.contains("turn_lane_scale_pct=95, live_scale_pct=60, route_light_scale_pct=165"),"applied HUD scales");
  check(first.endsWith("physical_display=unknown"),"receipt does not assert visible pixels");
  int hash=MapCompositionDiagnostics.hash(rects);rects[255]++;
  check(hash!=MapCompositionDiagnostics.hash(rects),"hash includes omitted rectangle geometry");
  for(int i=1;i<1000;i++)check(d.record(i,"hudMap","accepted",5,81,728,190,true,clip,rects)==null,"moving geometry rate bound");
  String rejected=d.record(1000,"hudMap","generation_mismatch",4,90,728,190,true,clip,rects);
  check(rejected!=null&&rejected.contains("generation_mismatch"),"accepted flood cannot hide first rejection");
  check(d.record(1001,"hudMap","stale_revision",5,79,728,190,true,clip,rects)==null,"rejections also bounded");
  String later=d.record(2000,"hudMap","accepted",5,90,728,190,false,new float[7],new float[0]);
  check(later.contains("suppressed=999")&&later.contains("protected_count=0")&&later.contains("renderer_attached=false"),"latest empty or not-yet-attached state is explicit");
  MapCompositionDiagnostics cluster=new MapCompositionDiagnostics();
  cluster.appliedScales(100,120,100);
  String unknown=cluster.record(0,"clusterMap","accepted",2,1,1920,720,false,null,null);
  check(unknown.contains("profile=clusterMap")&&unknown.contains("turn_lane_scale_pct=100, live_scale_pct=120, route_light_scale_pct=100"),"cluster independent of HUD");
  check(unknown.contains("clip=unknown")&&unknown.contains("first_rects=unknown"),"legacy missing data differs from explicit empty");
  d.navigationInput(1000);
  d.navigationApplied(1000,1020);
  d.cameraChanged(1050);
  check(d.layoutCompleted(1100,"hudMap",5,1090)==null,"first layout");
  d.layoutScheduled(1110,200);
  d.layoutScheduled(1120,0);
  d.scheduledLayoutStarted(3300);
  d.navigationInput(3180);
  d.navigationApplied(3180,3181);
  d.cameraChanged(3230);
  check(d.layoutCompleted(3325,"hudMap",5,3300)==null,"five-second rate bound");
  String pause=d.layoutCompleted(6100,"hudMap",5,6099);
  check(pause.contains("max_input_gap_ms=2180")&&pause.contains("max_camera_gap_ms=2180")
    &&pause.contains("max_input_cost_ms=20")&&pause.contains("max_layout_cost_ms=25")
    &&pause.contains("max_layout_late_elapsed_ms=2180")&&pause.contains("live_scale_pct=60"),
    "separate renderer input, callback gap, scheduler and work for a coincident pause");
  d.layoutScheduled(6100,200);
  d.scheduledLayoutStarted(6300);
  String next=d.layoutCompleted(36100,"hudMap",5,36098);
  check(next.contains("max_layout_late_elapsed_ms=0")&&next.contains("max_input_cost_ms=0")
    &&next.contains("max_layout_cost_ms=2"),"coalescing delay excluded, fresh interval");
  d.resetTiming();
  check(!d.record(40000,"hudMap","accepted",6,1,728,190,false,null,null).contains("live_scale_pct="),
    "detached profile must not leak into new generation");
 }
}'''
        with tempfile.TemporaryDirectory() as directory:
            source = Path(directory) / "CompositionDiagnosticReplay.java"
            source.write_text(replay)
            production = ROOT / "navigator-mod/src/main/java/ru/natro/navigation/MapCompositionDiagnostics.java"
            compiled = subprocess.run(["java", "com.sun.tools.javac.Main", "-d", directory,
                                       str(production), str(source)], capture_output=True, text=True)
            self.assertEqual(compiled.returncode, 0, compiled.stderr)
            result = subprocess.run(["java", "-cp", directory, "ru.natro.navigation.CompositionDiagnosticReplay"],
                                    capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)
