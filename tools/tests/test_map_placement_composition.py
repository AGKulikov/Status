"""Run the production coordinator against hidden objects and app composition boundaries."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
SOURCES = {
    'RectF.java': '''package android.graphics; public class RectF {
 public float left,top,right,bottom;
 public RectF(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}
 public RectF(RectF r){this(r.left,r.top,r.right,r.bottom);}
 public void inset(float x,float y){left+=x;right-=x;top+=y;bottom-=y;}}
''',
    'Point.java': '''package com.yandex.mapkit.geometry; public class Point {
 public final double x,y;public Point(double x,double y){this.x=x;this.y=y;}}
''',
    'CompositionReplay.java': '''package ru.natro.navigation;
import android.graphics.RectF; import com.yandex.mapkit.geometry.Point; import java.util.*;
public class CompositionReplay {
 public static class Screen {float x,y;Screen(float x,float y){this.x=x;this.y=y;}
  public float getX(){return x;}public float getY(){return y;}}
 public static class Window {public Screen worldToScreen(Point p){return new Screen((float)p.x,(float)p.y);}}
 static void check(boolean v,String reason){if(!v)throw new AssertionError(reason);}
 static MapOverlayPlacementCoordinator.Footprint body(int w,int h){
  return new MapOverlayPlacementCoordinator.Footprint("FIXED",w,h,0,0);}
 static boolean put(MapOverlayPlacementCoordinator c,String owner,String key,double x,double y,int w,int h){
  return c.reserveExactIfClear(owner,key,x,y,body(w,h));}
 public static void main(String[] args){
  MapOverlayPlacementCoordinator c=new MapOverlayPlacementCoordinator();c.attach(new Window(),400,200);
  c.reserveCentered("camera","offscreen",-1,100,100,100);
  check(put(c,"turn","one",10,90,20,20),"hidden offscreen camera must not block a visible card");
  c.beginLayout(); c.reserveCentered("camera","visible",20,100,100,100);
  check(!put(c,"turn","one",10,90,20,20),"visible camera must remain protected");
  c.clearReservation("camera","visible");check(put(c,"turn","one",10,90,20,20),"released camera slot");
  c.beginLayout();
  TurnBalloonLayout layout=new TurnBalloonLayout(100,60,8,"LEFT_CENTER",2);
  MapOverlayPlacementCoordinator.Footprint turn=new MapOverlayPlacementCoordinator.Footprint(
    layout.side,layout.width,layout.height,layout.anchorX(),layout.anchorY(),
    new RectF(layout.left,layout.top,layout.right,layout.bottom),2);
  c.reserveExact("turn","displayed",200,100,turn);
  check(put(c,"alternative","empty-padding",210,110,20,10),"transparent padding is not an obstacle");
  check(!put(c,"other","actual-body",250,90,20,10),"opaque body stays protected");
  c.clearOwner("alternative");
  check(c.reserveExactIfClear("turn","pending",200,100,turn),"same-owner revisions may share body");
  c.clearReservation("turn","pending");
  check(!put(c,"other","still-displayed",250,90,20,10),"releasing pending retains displayed body");
  c.beginLayout();
  c.setProtectedAreas(new float[]{0,0,400,200,50,10,0},new float[]{100,50,180,150});
  c.beginLayout();
  check(c.diagnosticContext().contains("protected_count=1")&&c.diagnosticContext().contains("clip=bounded"),
    "placement diagnostics describe the applied mandatory mask");
  int maskHash=1;for(float value:new float[]{100,50,180,150})maskHash=31*maskHash+Float.floatToIntBits(value);
  check(c.diagnosticContext().contains("protected_hash="+Integer.toHexString(maskHash)),
    "placement evidence can be matched to the received geometry fingerprint");
  check(!put(c,"turn","widget",120,80,20,20),"visible app widget blocks card");
  check(!put(c,"turn","fade",8,50,20,20),"fade inset is excluded");
  check(!put(c,"turn","corner",16,6,5,5),"rounded clip excludes card corner");
  check(put(c,"turn","free",220,80,20,20),"free opaque region remains usable");
  c.setProtectedAreas(new float[]{50,0,350,200,30,10,0},new float[0]);c.beginLayout();
  check(put(c,"turn","cropped-parent",56,6,20,20),"parent clipping must not move fade or rounded corners inward");
  c.setProtectedAreas(new float[]{0,0,0,0,30,10,0},new float[0]);c.beginLayout();
  check(c.diagnosticContext().contains("protected_count=0")&&c.diagnosticContext().contains("clip=empty"),
    "an empty viewport remains distinguishable from absent composition evidence");
  check(!put(c,"turn","hidden-texture",120,80,20,20),"explicit empty clip cannot authorize a handoff into a hidden map");
  c.setProtectedAreas(new float[]{0,0,400,200,0,0,0},new float[0]);c.beginLayout();
  check(put(c,"turn","former-widget",120,80,20,20),"disappeared widget releases area");
  c.setProtectedAreas(null,new float[]{0,0,400,200});c.beginLayout();
  check(!put(c,"turn","optional",120,80,20,20),"strict replacement may decline crowded viewport");
  check(c.reserve("traffic_lights","required",120,80,30,30,true)!=null,
      "MAP-040: an otherwise valid light is not dropped because space is occupied");
  MapOverlayPlacementCoordinator second=new MapOverlayPlacementCoordinator();second.attach(new Window(),400,200);
  check(put(second,"turn","independent",120,80,20,20),"another map has independent obstacles");
  c.detach();c.attach(new Window(),400,200);c.beginLayout();
  check(put(c,"turn","after-resize",120,80,20,20),"old-generation mask cannot survive detach");
 }
}
''',
}


class MapCompositionTest(unittest.TestCase):
    def test_actual_geometry_and_independent_visible_areas(self):
        with tempfile.TemporaryDirectory() as directory:
            folder = Path(directory)
            files = []
            for name, content in SOURCES.items():
                target = folder / name
                target.write_text(content)
                files.append(str(target))
            base = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'
            files += [str(base / name) for name in (
                'MapOverlayPlacementCoordinator.java', 'ReflectMethods.java', 'TurnBalloonLayout.java')]
            compile_result = subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', directory, *files],
                                            capture_output=True, text=True)
            self.assertEqual(compile_result.returncode, 0, compile_result.stderr)
            result = subprocess.run(['java', '-cp', directory, 'ru.natro.navigation.CompositionReplay'],
                                    capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)
