# SPDX-License-Identifier: GPL-3.0-or-later
"""Replay 13 separate, stationary HUD layouts recorded on 2026-12-22 in 4.0.5.

Run from a trusted Status checkout with all three release commits and a JDK:
    python3 -B /path/to/hud_cases.py /path/to/journal.log

Uses the 4.0.6 recording renderer for all three revisions. Each layout starts from
scratch and is held for 590 ms with a synthetic combined texture and callback.
The four variants bracket rounding of the measured width and gap scaling.
Counts describe simulated placement, not actual display or in-motion continuity.
All generated Java sources, fixtures and classes live in temporary directories.
"""
import argparse
import hashlib
import math
from pathlib import Path
import re
import subprocess
import sys
from tempfile import TemporaryDirectory

DIGEST = "8a76faa510daa2b2b01893e0ef6bfb33baa8120752134c9af130b585386922a7"
REVISIONS = {
    "4.0.5": "a673875052d1adc4d9c690f41d6e40f563cf6fcb",
    "4.0.6": "f7280c28ef1e2b308d583aece71e960237f5e6a6",
    "4.0.7": "d19ea2291abd7b9ca2141dab52e93496bb137a44",
}
# Distance in meters -> expected successful placements out of four per release.
EXPECTED = {145: 0, 143: 0, 122: 4, 121: 4, 90: 4, 84: 0, 81: 0,
            72: 0, 67: 0, 57: 4, 54: 4, 39: 4, 25: 4}
JAVA = "navigator-mod/src/main/java/ru/natro/navigation/"
CLASSES = ("ReflectMethods", "PrimaryTurnPlacemark", "FactoryTurnArtwork",
           "TurnBalloonLayout", "MapOverlayPlacementCoordinator")


def blob(revision, path):
    return subprocess.check_output(["git", "cat-file", "blob", revision + ":" + path])


def layout(line):
    def data(key):
        return re.search(r"\b" + key + r"=([^;]+)", line)[1]

    def numbers(raw):
        return [float(n) for n in re.findall(r"-?[\d.]+", raw)]

    def floats(values):
        return ",".join(str(v) + "f" for v in values)

    m = int(data("meters"))
    if not all(s in line for s in ("profile=hudMap", "viewport=728x190", "sign=none;",
                                    "presentation=absent;", "effective_scale_pct=75;")):
        raise ValueError("Unexpected HUD record")
    x, y = numbers(data("turn_px"))
    width, height = numbers(data("body_px"))
    if abs(height - 62) >= 0.01 or width not in (111.75, 124.5):
        raise ValueError("Unexpected body size")
    mask = numbers(data("mask_px"))
    points = numbers(data("local_route_px"))
    apps, extra = [], []
    for entry in data("obstacles_px").split("|"):
        owner, coords = entry.split(":")
        left, top, right, bottom = numbers(coords)
        if owner == "app":
            apps.extend([left, top, right, bottom])
        elif owner in ("route_events", "destination", "cameras", "traffic_lights", "cursor"):
            extra.append(f'obstacle("{owner}",{left}f,{top}f,{round(right-left)},{round(bottom-top)});')
        else:
            raise ValueError("Unknown obstacle type")
    return m, f"""case {m}:
      window.x={x}f; window.y={y}f;
      renderer.width={math.floor(width)}+dw; renderer.height={round(height)};
      c.setProtectedAreas(new float[]{{{floats(mask)}}},new float[]{{{floats(apps)}}});
      pts=new float[]{{{floats(points)}}};
      c.beginLayout();
      {" ".join(extra)}
      break;"""


METHODS = """
private boolean testDec22(int m,int dw,boolean scaled) throws Exception {
  renderer.allowSideReach=renderer.allowNewLegs=true;
  renderer.scaledGaps=scaled;
  for(int now:new int[]{1000,1399,1400,1590}){
    float[] pts;
    switch(m){
      // CASES
      default:throw new AssertionError(m);
    }
    List<Vertex> route=new ArrayList<>();
    for(int k=0;k<pts.length;k+=2)
      route.add(new Vertex(55+(pts[k+1]-window.y)/1000d,37+(pts[k]-window.x)/1000d));
    c.updateRoute(11+m,new Route(new Geometry(route)));
    PrimaryTurnSample prev=sample;
    sample=RecordingMap.nativeInput(prev,m,now);
    if(prev!=null)sample.texture=prev.texture;
    sample.texture.combined=true;
    if(now==1590 && map.pin!=null)map.pin.loaded.onTaskFinished();
    p.show(map,sample,75,5f,c,style,()->{});
    p.reserve(c);
  }
  boolean visible=p.replacesCard(sample,c);
  check(p.transitionState(sample).contains(visible?"sign=lanes;":"sign=none;"));
  if(visible){
    check(map.pin.visible && map.pin.point.x==55 && map.pin.point.y==37);
    check(map.pin.style.scale==1f);
  }
  return visible;
}
private static void replay22() throws Exception {
  hud=true;
  int total=0, near=0;
  for(int[] row:new int[][]{ /* EXPECTED */ }){
    int m=row[0], count=0;
    for(int dw:new int[]{0,1})for(boolean scaled:new boolean[]{false,true})
      if(new HudFactoryPlacement().testDec22(m,dw,scaled))count++;
    System.out.printf("%3d m  %d/4%n",m,count);
    if(count!=row[1])throw new AssertionError("Unexpected result at "+m+" m");
    total+=count;
    if(m<=122)near+=count;
  }
  System.out.printf("PASS  %d/52 overall, %d/44 at 122–25 m%n",total,near);
}
"""


def replay(template, rows):
    entry = "public static void main(String[] args) throws Exception {"
    if template.count(entry) != 1:
        raise ValueError("Unexpected test fixture")
    expected = ",".join(f"{{{m},{n}}}" for m, n in EXPECTED.items())
    methods = METHODS.replace("// CASES", "\n".join(code for _, code in rows))
    methods = methods.replace("/* EXPECTED */", expected)
    call = '\n    if(args.length>0 && args[0].equals("field22")){replay22();return;}\n'
    return template.replace(entry, methods + entry + call)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("journal", type=Path)
    args = parser.parse_args()
    raw = args.journal.read_bytes()
    if hashlib.sha256(raw).hexdigest() != DIGEST:
        parser.error("Expected the unmodified journal.log from the 2026-12-22 archive")
    rows = [layout(line) for i, line in enumerate(raw.decode().splitlines(), 1)
            if 90 <= i <= 185 and "turn_px=" in line]
    if [m for m, _ in rows] != list(EXPECTED):
        raise ValueError("Unexpected HUD sample sequence")
    with TemporaryDirectory() as tmp:
        root = Path(tmp)
        for name in ("test_primary_turn_placemark.py", "test_hud_factory_placement.py"):
            (root / name).write_bytes(blob(REVISIONS["4.0.6"], "tools/tests/" + name))
        sys.path.insert(0, tmp)
        import test_hud_factory_placement as fixture
        fixture.REPLAY = replay(fixture.REPLAY, rows)
        for version, revision in REVISIONS.items():
            print(version, revision, flush=True)
            source = root / version
            source.mkdir()
            for name in CLASSES:
                (source / (name + ".java")).write_bytes(blob(revision, JAVA + name + ".java"))
            fixture.recording.SOURCE = source
            fixture.HudFactoryPlacementTest().run_replay("field22")


if __name__ == "__main__":
    main()
