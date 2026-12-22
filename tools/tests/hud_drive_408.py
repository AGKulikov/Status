# SPDX-License-Identifier: GPL-3.0-or-later
"""Local replay of the Dec 22 HUD refusals. The private journal is not a test fixture.

From the Status root, run python3 -B tools/tests/hud_drive_408.py /path/to/journal.log.
This uses the recording renderer, projected pixels and synthetic callback timing.
Linear motion between samples is a model, not a reconstruction of the actual trip.
"""
import argparse
import hashlib
from pathlib import Path
import re
import runpy
import tempfile
from unittest.mock import patch

import test_hud_factory_placement as fixture

ROOT = Path(__file__).resolve().parents[2]
HISTORY = runpy.run_path(str(ROOT / "docs/diagnostics/drive-407-2026-12-22/hud_cases.py"))


def frame(line, start):
    metres, _ = HISTORY["layout"](line)

    def data(name):
        return re.search(r"\b" + name + r"=([^;]+)", line)[1]

    def floats(raw):
        return "new float[]{" + ",".join(f"{float(n)}f" for n in re.findall(r"-?[\d.]+", raw)) + "}"

    obstacles = [part.split(":") for part in data("obstacles_px").split("|")]
    # layout() above has already validated the layer names and the measured body.
    layers = ",".join('"' + layer + '"' for layer, _ in obstacles)
    boxes = ",".join(floats(coords) for _, coords in obstacles)
    return f"""new Snapshot({int(line.split()[1])-start},{metres},{floats(data("turn_px"))},
        {floats(data("body_px"))},{floats(data("mask_px"))},{floats(data("local_route_px"))},
        new String[]{{{layers}}},new float[][]{{{boxes}}})"""


METHODS = """
private static final class Snapshot {
  final int time,m;
  final float[] pos,body,mask,route;
  final String[] layers;
  final float[][] boxes;
  Snapshot(int t,int m,float[] p,float[] b,float[] mask,float[] r,String[] owners,float[][] rects){
    time=t; this.m=m; pos=p; body=b; this.mask=mask; route=r; layers=owners; boxes=rects;
  }
}
private static final Snapshot[] DRIVE={ /* SAMPLES */ };

// Keep the route epoch constant. Only the winding of its ten local vertices
// changes on screen. Calling updateRoute() per tick would erase motion history.
public static final class Track {
  final RecordingMap.Window real;
  float[] route;
  Track(RecordingMap.Window window){real=window;}
  public RecordingMap.Screen worldToScreen(com.yandex.mapkit.geometry.Point p){
    if(p.x>=56 && p.x<57){
      int i=(int)Math.round((p.x-56)*1000)*2;
      return new RecordingMap.Screen(route[i],route[i+1]);
    }
    return real.worldToScreen(p);
  }
}
private final Track track=new Track(window);
private void startReplay(boolean scaled) {
  renderer.allowSideReach=renderer.allowNewLegs=true;
  renderer.scaledGaps=scaled;
  c.attach(track,728,190);
  List<Vertex> route=new ArrayList<>();
  for(int i=0;i<10;i++)route.add(new Vertex(56+i/1000d,37));
  c.updateRoute(4,new Route(new Geometry(route)));
}
private static float[] interpolate(float[] a,float[] b,float f){
  float[] result=a.clone();
  for(int i=0;i<a.length;i++)result[i]+=(b[i]-a[i])*f;
  return result;
}
private static boolean baseline;
private int due;
private boolean earlierLight;
private boolean step(Snapshot a,Snapshot b,float f,int now,int dw,int delay) throws Exception {
  float[] xy=interpolate(a.pos,b.pos,f);
  window.x=xy[0];window.y=xy[1];
  track.route=interpolate(a.route,b.route,f);
  int m=Math.round(a.m+(b.m-a.m)*f);
  renderer.width=(int)a.body[0]+dw; renderer.height=Math.round(a.body[1]);
  int apps=0;
  while(apps<a.layers.length && a.layers[apps].equals("app"))apps++;
  float[] panels=new float[4*apps];
  // Two timing assumptions for the switch between the 143 and 122 m refusals.
  // The log also recorded room at 140 m and the new panel hash by 130 m.
  boolean changing=earlierLight && a.m==143 && b.m==122;
  Snapshot panel=changing && now>=1000+/* PANEL_AT */ ? b:a;
  Snapshot lights=changing && now>=1000+/* LIGHT_AT */ ? b:a;
  for(int i=0;i<apps;i++)System.arraycopy(panel.boxes[i],0,panels,4*i,4);
  c.setProtectedAreas(a.mask,panels);
  c.beginLayout();
  List<float[]> protectedBoxes=new ArrayList<>();
  for(int i=0;i<apps;i++)protectedBoxes.add(panel.boxes[i]);
  for(int i=apps;i<a.layers.length;i++){
    // Keep step changes for UI and unmatched lights. IDs are synthetic and
    // stable only within one sequence. No private identifiers are imported.
    float[] r=a.boxes[i];
    if(a.layers[i].equals("traffic_lights") && lights==b){
      if(i>=b.layers.length)continue;
      r=b.boxes[i];
    } else if(i<b.layers.length && a.layers[i].equals(b.layers[i])
      && (!a.layers[i].equals("traffic_lights") || a.layers.length==b.layers.length))
      r=interpolate(r,b.boxes[i],f);
    protectedBoxes.add(r);
    c.reserveExact(a.layers[i],"obj"+i,55+(r[1]+8-window.y)/1000d,37+(r[0]+8-window.x)/1000d,
      new MapOverlayPlacementCoordinator.Footprint("FIXED",Math.round(r[2]-r[0])-16,Math.round(r[3]-r[1])-16,0,0));
  }
  PrimaryTurnSample prev=sample;
  sample=RecordingMap.nativeInput(prev,m,now);
  if(prev!=null && a==b && ((FactoryTurnArtwork)prev.texture.provider).meters==m)
    sample.texture=prev.texture;
  sample.texture.combined=true;
  RecordingMap.Pin old=map.pin;
  if(old!=null && !old.visible && now>=due)old.loaded.onTaskFinished();
  p.show(map,sample,75,5f,c,style,()->{});
  p.reserve(c);
  if(map.pin!=old)due=now+delay;
  int shown=0;
  for(RecordingMap.Pin pin:map.pins)if(pin.visible){
    shown++;
    check(pin.point.x==55 && pin.point.y==37 && pin.style.scale==1f);
  }
  check(shown==(p.replacesCard(sample,c)?1:0));
  for(RectF r:RecordingMap.primaryBounds(c)) {
    // Reservations pad the text body by 8 px, but not the stem. Check both.
    float pad=Math.abs(r.bottom-r.top-78f)<.01f?8f:0f;
    if(pad>0)check(Math.abs(r.right-r.left-16f-(int)a.body[0]-dw)<.01f
                    || Math.abs(r.right-r.left-16f-124-dw)<.01f);
    check(r.left+pad>=0 && r.top+pad>=0 && r.right-pad<=728 && r.bottom-pad<=190);
    for(float[] box:protectedBoxes)check(r.left+pad>=box[2]-.01f || r.right-pad<=box[0]+.01f
              || r.top+pad>=box[3]-.01f || r.bottom-pad<=box[1]+.01f);
  }
  return shown==1;
}
private boolean stationary(Snapshot a,int dw,boolean scaled) throws Exception {
  startReplay(scaled);
  for(int now:new int[]{1000,1399,1400})check(!step(a,a,0,now,dw,190));
  return step(a,a,0,1590,dw,190);
}
private void moving(int dw,boolean scaled,int delay,boolean early) throws Exception {
  startReplay(scaled);
  earlierLight=early;
  int shown=0,total=0,interruptions=0;
  boolean visible=false;
  StringBuilder heights=new StringBuilder();
  for(int i=0;i<DRIVE.length;i++){
    Snapshot a=DRIVE[i], b=DRIVE[Math.min(i+1,DRIVE.length-1)];
    int dt=b.time-a.time;
    for(int t=0;t<Math.max(1,dt);t+=100){
      boolean next=step(a,b,dt==0?0:t/(float)dt,1000+a.time+t,dw,delay);
      total++;if(next)shown++;
      if(visible && !next)interruptions++;
      visible=next;
      if(t==0){
        heights.append(visible?'+':'-');
        if(!baseline && a.m<=(early?122:90))check(visible);
      }
    }
  }
  System.out.printf("motion early=%s dw=%d scaled=%s delay=%d %d/%d withdrawals=%d samples=%s%n",
    early,dw,scaled,delay,shown,total,interruptions,heights);
}
private static void replayDrive(boolean old) throws Exception {
  baseline=old;
  hud=true;
  int total=0;
  for(Snapshot a:DRIVE){
    int n=0;
    for(int dw:new int[]{0,1})for(boolean scaled:new boolean[]{false,true})
      if(new HudFactoryPlacement().stationary(a,dw,scaled))n++;
    System.out.printf("%3d m  %d/4%n",a.m,n);
    if(!baseline)check(n==(a.m>=143?0:4));
    total+=n;
  }
  System.out.printf("static %d/52%n",total);
  check(total==(baseline?28:44));
  for(boolean early:new boolean[]{false,true})for(int dw:new int[]{0,1})
    for(boolean scaled:new boolean[]{false,true})for(int delay:new int[]{100,200})
      new HudFactoryPlacement().moving(dw,scaled,delay,early);
}
"""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("journal", type=Path)
    args = parser.parse_args()
    raw = args.journal.read_bytes()
    if hashlib.sha256(raw).hexdigest() != HISTORY["DIGEST"]:
        parser.error("Expected the unmodified journal.log from the 2026-12-22 archive")
    lines = raw.decode().splitlines()
    samples = [line for i, line in enumerate(lines, 1)
               if 90 <= i <= 185 and "turn_px=" in line]
    if len(samples) != 13:
        raise ValueError("Unexpected sample count")
    start = int(samples[0].split()[1])
    blocks = ",\n".join(frame(line, start) for line in samples)
    entry = "public static void main(String[] args) throws Exception {"
    methods = METHODS.replace("/* SAMPLES */", blocks)
    methods = methods.replace("/* LIGHT_AT */", str(int(lines[99].split()[1]) - start))
    methods = methods.replace("/* PANEL_AT */", str(int(lines[108].split()[1]) - start))
    replay = fixture.REPLAY.replace(
        entry, methods + entry + '\n if(args[0].equals("drive")){replayDrive(args[1].equals("baseline"));return;}\n'
    )
    with tempfile.TemporaryDirectory() as tmp, patch.object(fixture, "REPLAY", replay):
        base = Path(tmp)
        for name in HISTORY["CLASSES"]:
            path = name + ".java"
            (base / path).write_bytes(HISTORY["blob"](HISTORY["REVISIONS"]["4.0.7"], HISTORY["JAVA"] + path))
        print("4.0.7", flush=True)
        with patch.object(fixture.recording, "SOURCE", base):
            fixture.HudFactoryPlacementTest().run_replay("drive", "baseline")
        print("working tree", flush=True)
        fixture.HudFactoryPlacementTest().run_replay("drive", "current")


if __name__ == "__main__":
    main()
