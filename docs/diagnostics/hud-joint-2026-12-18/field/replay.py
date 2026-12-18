# SPDX-License-Identifier: GPL-3.0-or-later
"""Replay the December 18 rejected HUD geometries. Returns screen-independent outcomes only."""

import collections
import json
import math
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[4]
sys.path.insert(0, str(ROOT / "tools/tests"))
import test_hud_factory_placement as factory

CONTROL = "507cbcb15bf101e837b2ffd9fead8ccfd38c0c4d"
EXPECTED = (164, 164, 144, 143, 140, 125, 118, 110, 60, 35, 268, 266, 254, 232)
MATRIX = (
    "retained",
    "without_timers",
    "without_timers_and_cursor",
    "without_timers_and_camera",
    "without_timers_and_panels",
    "without_timers_and_events",
    "without_timers_and_destination",
)
SENSITIVITY = ("nw", "ne", "sw", "se")
SLOTS = (
    "TOP_LEFT",
    "TOP_RIGHT",
    "BOTTOM_LEFT",
    "BOTTOM_RIGHT",
    "TOP_CENTER",
    "BOTTOM_CENTER",
)


def two_signals(meters, obstacles):
    # Hypothesis specific to these eight samples only. At 143 m the same
    # first timer has both the previous and pending corner. Verify their tip.
    lights = [o for o in obstacles if o[0] == "traffic_lights"]
    assert len(lights) in (2, 4)
    split = len(lights) // 2
    near, far = lights[:split], lights[split:]

    def tip(box, leg):
        _, x, y, r, b = box
        w = round(r - x) - 16
        assert round(b - y) - 16 == 53 and w in (75, 85)
        width = 107 if w == 85 else 94
        q = 8 / width if leg == "TOP_LEFT" else 1 - 8 / width
        return (x + 8 + w * q, y + 8, width)

    first = tip(near[0], "TOP_RIGHT" if meters == 144 else "TOP_LEFT")
    second = tip(far[0], "TOP_LEFT")
    if split > 1:
        assert (
            math.dist(first, tip(near[1], "TOP_RIGHT" if meters == 143 else "TOP_LEFT"))
            < 0.01
        )
        assert math.dist(second, tip(far[1], "TOP_LEFT")) < 0.01
    _, l, t, r, b = next(o for o in obstacles if o[0] == "cameras")
    if math.dist(first[:2], ((l + r) / 2, (t + b) / 2)) > 0.01:
        raise ValueError(
            "The reconstructed timer tip does not coincide with the camera centre."
        )
    return first, second


def rows(journal):
    frames = []
    for line in journal.read_text().splitlines():
        if (
            "turn-target profile=hudMap, viewport=728x190" not in line
            or "turn_px=" not in line
        ):
            continue
        props = dict(part.split("=", 1) for part in line.split("; ") if "=" in part)
        if "body_clipped" not in props.get("placement", ""):
            continue
        meters = int(props["meters"])
        number = int(props["effective_scale_pct"])
        assert number in (75, 80)
        obstacles = []
        for item in props["obstacles_px"].split("|"):
            owner, coords = item.split(":")
            assert owner in (
                "app",
                "cursor",
                "cameras",
                "route_events",
                "destination",
                "traffic_lights",
            )
            obstacles.append((owner, *map(float, coords.split(","))))
        mask = json.loads(props["mask_px"])
        assert len(mask) == 7
        frames.append(
            (
                meters,
                number,
                *map(float, props["turn_px"].split(",")),
                *map(float, props["body_px"].split(",")),
                mask,
                obstacles,
            )
        )
    if tuple(f[0] for f in frames) != EXPECTED:
        raise ValueError(
            "Expected the 14 rejected HUD samples from the 18 December 2026 drive"
        )
    return frames


def inputs(frames):
    for i, (meters, original, x, y, w, h, mask, obstacles) in enumerate(frames):
        for scale in ([80, 75] if original == 80 else [75]):
            move = (
                ("active",) + tuple("slot_" + leg for leg in SLOTS)
                + tuple(f"{kind}:{near}:{far}" for kind in ("pair", "tip")
                        for near in SLOTS for far in SLOTS)
                if 2 <= i < 10
                else ()
            )
            for mode in MATRIX + (SENSITIVITY if original != scale else ()) + move:
                panels = []
                fixed = []
                for owner, l, t, r, b in obstacles:
                    if (
                        mode.startswith(("without_timers", "slot_", "active", "pair:", "tip:"))
                        and owner == "traffic_lights"
                    ):
                        continue
                    if mode.endswith(
                        "_and_"
                        + dict(
                            cameras="camera", app="panels", route_events="events"
                        ).get(owner, owner)
                    ):
                        continue
                    if owner == "app":
                        panels.extend((l, t, r, b))
                        continue
                    width = round(r - l)
                    height = round(b - t)
                    if owner == "traffic_lights" and original != scale:
                        # Preserve the recorded 8 px guard. No anchor is assumed to be known.
                        dw = width - 16 - round((width - 16) * scale / original)
                        dh = height - 16 - round((height - 16) * scale / original)
                        l += dw * ({"nw": 0, "sw": 0, "ne": 1, "se": 1}.get(mode, 0.5))
                        t += dh * ({"nw": 0, "ne": 0, "sw": 1, "se": 1}.get(mode, 0.5))
                        width -= dw
                        height -= dh
                    fixed.extend((owner, l, t, width, height))

                def size(v):
                    return math.floor(round(v, 2) * scale / original + 0.5)

                special = ()
                if mode.startswith(("slot_", "active", "pair:", "tip:")):
                    first, second = two_signals(meters, obstacles)
                    special = (*first, *second)
                numbers = (
                    i,
                    mode,
                    scale,
                    meters,
                    x,
                    y,
                    size(w),
                    size(h),
                    int(original == 80),
                    *mask,
                    len(panels),
                    *panels,
                    len(fixed) // 5,
                    *fixed,
                    *special,
                )
                yield " ".join(map(str, numbers))


EXTRA = r"""
    private MapOverlayPlacementCoordinator.Footprint shape(int width,String leg,int scale){
        boolean centre=leg.endsWith("_CENTER");
        float ax=centre?.5f:leg.endsWith("_LEFT")?8f/width:1f-8f/width;
        float ay=leg.startsWith("TOP")?0f:centre?70f/86:51f/67;
        return new MapOverlayPlacementCoordinator.Footprint(
                leg,(centre?width-11:width)*scale/100,(centre?86:67)*scale/100,ax,ay);
    }

    private boolean slot(String[] a,int pos,String leg,int scale,boolean requireClear){
        return slot(a,pos,leg,scale,requireClear,"probe","next");
    }

    private boolean slot(String[] a,int pos,String leg,int scale,boolean requireClear,String owner,String key){
        float x=Float.parseFloat(a[pos]), y=Float.parseFloat(a[pos+1]);
        int width=Integer.parseInt(a[pos+2]);
        MapOverlayPlacementCoordinator.Footprint ft=shape(width,leg,scale);
        double lat=55+(y-window.y)/1000d,lon=37+(x-window.x)/1000d;
        if(requireClear) {
            if(!c.reserveExactIfClear(owner,"slot",lat,lon,ft))return false;
            c.clearReservation(owner,"slot");
        }
        c.reserveExact("traffic_lights",requireClear?key:"retained",lat,lon,ft);
        return true;
    }

    private void replay(String line) throws Exception {
        String[] a=line.split(" ");
        int i=0;
        int index=Integer.parseInt(a[i++]); String mode=a[i++];
        int scale=Integer.parseInt(a[i++]),meters=Integer.parseInt(a[i++]);
        window.x=Float.parseFloat(a[i++]); window.y=Float.parseFloat(a[i++]);
        renderer.width=Integer.parseInt(a[i++]);renderer.height=Integer.parseInt(a[i++]);
        renderer.allowNewLegs=true; renderer.allowSideReach=true;
        boolean combined=a[i++].equals("1");
        float[] mask=new float[7];
        for(int j=0;j<7;j++)mask[j]=Float.parseFloat(a[i++]);
        float[] panels=new float[Integer.parseInt(a[i++])];
        for(int j=0;j<panels.length;j++)panels[j]=Float.parseFloat(a[i++]);
        c.setProtectedAreas(mask,panels);
        int count=Integer.parseInt(a[i++]);
        boolean request=false;
        boolean active=mode.equals("active");
        String previous=meters==144?"TOP_RIGHT":"TOP_LEFT";
        String chosen=previous;
        String conflict="none";
        RecordingMap.Pin callback=null;
        int[] ticks=active?new int[]{1000,1100,1200,1399,1400,1599,1600,1800}:new int[]{1000,1399,1400,1600};
        for(int now:ticks){
            PrimaryTurnSample prior=sample;
            sample=RecordingMap.nativeInput(prior,meters,now);
            if(prior!=null) sample.texture=prior.texture;
            sample.texture.combined=combined;
            c.beginLayout();
            int pos=i;
            for(int j=0;j<count;j++){
                String owner=a[pos++];
                obstacle(owner,Float.parseFloat(a[pos++]),Float.parseFloat(a[pos++]),
                         Integer.parseInt(a[pos++]),Integer.parseInt(a[pos++]));
            }
            if(mode.startsWith("pair:") || mode.startsWith("tip:")){
                // Probe both measured legs. An optimistic test ignores the
                // camera for the FIRST timer only, never for the sign or far timer.
                String[] pair=mode.split(":");
                String nearOwner=pair[0].equals("tip")?"cameras":"probe";
                if(!slot(a,pos,pair[1],scale,true,nearOwner,"near") ||
                        !slot(a,pos+3,pair[2],scale,true,"probe","far")){
                    System.out.println(index+" "+mode+" "+scale+" veto_"+c.lastOptionalFailure().replace("occupied;owner:",""));
                    return;
                }
                pos+=6;
            }
            if(mode.startsWith("slot_")){
                slot(a,pos+3,"TOP_LEFT",scale,false);
                if(!slot(a,pos,mode.substring(5),scale,true)){
                    System.out.println(index+" "+mode+" "+scale+" veto_"+c.lastOptionalFailure().replace("occupied;owner:",""));
                    return;
                }
                pos+=6;
            }
            int light=pos;
            if(active){
                slot(a,pos+3,"TOP_LEFT",scale,false);
                double lat=55+(Float.parseFloat(a[pos+1])-window.y)/1000d;
                double lon=37+(Float.parseFloat(a[pos])-window.x)/1000d;
                int width=Integer.parseInt(a[pos+2]);
                c.reserveExact("traffic_lights","near:displayed",lat,lon,
                    shape(width,now<1200?previous:chosen,scale));
                if(now<1200 && meters==143)
                    c.reserveExact("traffic_lights","near:old",lat,lon,shape(width,"TOP_RIGHT",scale));
                if(now==1100 && !previous.equals(chosen))
                    c.reserveExact("traffic_lights","near:pending",lat,lon,shape(width,chosen,scale));
                pos+=6;
            }
            if(pos!=a.length)throw new AssertionError();
            p.show(map,sample,scale,5f,c,style,()->{});
            p.reserve(c);
            if(active && now==1000){
                // One decision for the nearer timer. Preserve the second timer,
                // all fixed obstacles and the signal tip throughout.
                double lat=55+(Float.parseFloat(a[light+1])-window.y)/1000d;
                double lon=37+(Float.parseFloat(a[light])-window.x)/1000d;
                int width=Integer.parseInt(a[light+2]);
                List<MapOverlayPlacementCoordinator.Footprint> options=new ArrayList<>();
                for(String leg:List.of("TOP_LEFT","TOP_RIGHT","BOTTOM_LEFT","BOTTOM_RIGHT",
                                       "TOP_CENTER","BOTTOM_CENTER"))
                    options.add(shape(width,leg,scale));
                MapOverlayPlacementCoordinator.Footprint old=shape(width,previous,scale);
                c.clearReservation("traffic_lights","near:displayed");
                c.clearReservation("traffic_lights","near:old");
                chosen=c.reserve("traffic_lights","near:candidate",lat,lon,
                        old.width,old.height,true,2,0,
                        new MapOverlayPlacementCoordinator.Placement(old.anchorX,old.anchorY,previous),
                        options,true).legName;
                c.clearReservation("traffic_lights","near:candidate");
                if(!c.reserveExactIfClear("probe","candidate",lat,lon,shape(width,chosen,scale)))
                    conflict=c.lastOptionalFailure().replace("occupied;owner:","");
            }
            if(now<1400)check(map.pins.isEmpty());
            if(active){
                if(map.pin!=null && map.pin!=callback){
                    check(!map.pin.visible);callback=map.pin;callback.loaded.onTaskFinished();
                }
                continue;
            }
            if(now==1400){
                if(map.pin!=null){check(!map.pin.visible);map.pin.loaded.onTaskFinished();}
                else request=c.rejectedTurnGeometry().contains("light_request=true");
            }
        }
        boolean seen=map.pin!=null && map.pin.visible && p.replacesCard(sample,c);
        if(seen)check(!RecordingMap.primaryBounds(c).isEmpty());
        if(!seen && map.pin!=null)throw new AssertionError("uncommitted upload");
        if(active){
            System.out.println(index+" "+mode+" "+scale+" "+previous+"/"+chosen+"/"+
                    (seen?"shown":"blocked")+"/"+conflict);
            return;
        }
        System.out.println(index+" "+mode+" "+scale+" "+(seen?"shown":request?"request":"blocked"));
    }
    public static void main(String[] args) throws Exception {
        hud=true;
        java.io.BufferedReader in=new java.io.BufferedReader(new java.io.InputStreamReader(System.in));
        for(String line;(line=in.readLine())!=null;)new HudFactoryPlacement().replay(line);
    }
}
"""


def run(data, base):
    f = factory.recording.TestPrimaryTurnPlacemark.recording_sources()
    f["ru.natro.navigation.HudFactoryPlacement"] = (
        factory.REPLAY.replace(
            "public static void main(", "public static void oldMain("
        ).rstrip()[:-1]
        + EXTRA
    )
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        for name, code in f.items():
            package, klass = name.rsplit(".", 1)
            (root / (klass + ".java")).write_text(f"package {package};\n{code}")
        for name in (
            "ReflectMethods",
            "PrimaryTurnPlacemark",
            "FactoryTurnArtwork",
            "TurnBalloonLayout",
            "MapOverlayPlacementCoordinator",
        ):
            src = factory.recording.SOURCE / (name + ".java")
            body = (
                subprocess.check_output(
                    ["git", "show", CONTROL + ":" + str(src.relative_to(ROOT))],
                    cwd=ROOT,
                )
                if base
                else src.read_bytes()
            )
            (root / src.name).write_bytes(body)
        subprocess.run(
            [
                "java",
                "com.sun.tools.javac.Main",
                "-d",
                tmp,
                *map(str, root.glob("*.java")),
            ],
            check=True,
        )
        output = subprocess.check_output(
            ["java", "-cp", tmp, "ru.natro.navigation.HudFactoryPlacement"],
            input=data,
            text=True,
        )
    summary = {}
    for line in output.splitlines():
        i, mode, scale, result = line.split()
        event = "early" if int(i) < 2 else "exit" if int(i) < 10 else "turn"
        level = summary.setdefault(event + "_" + scale, {})
        if mode == "active":
            old, new, show, conflict = result.split("/")
            level.setdefault("single_timer_relayout_by_distance_m", {})[
                str(EXPECTED[int(i)])
            ] = dict(old=old, selected=new, turn=show, timer_obstacle=conflict)
            continue
        if mode.startswith(("pair:", "tip:")):
            kind = "pair_strict" if mode.startswith("pair:") else "pair_ignore_near_camera"
            level.setdefault(kind, collections.Counter())[result] += 1
            if result == "shown":
                level.setdefault(kind + "_by_distance_m", {}).setdefault(
                    str(EXPECTED[int(i)]), []
                ).append(mode.split(":")[1:])
            continue
        if mode.startswith("slot_"):
            level.setdefault("near_timer_trials", collections.Counter())[result] += 1
            if result == "shown":
                level.setdefault("available_near_timer_legs", {}).setdefault(
                    str(EXPECTED[int(i)]), []
                ).append(mode[5:])
            continue
        level.setdefault(mode, collections.Counter())[result] += 1
        if event == "exit" and mode in ("retained", "without_timers"):
            level.setdefault(mode + "_by_distance_m", {})[
                str(EXPECTED[int(i)])
            ] = result
    assert len(output.splitlines()) == len(data.splitlines()) == 320 + 2 * 8 * 2 * len(SLOTS) ** 2
    for key, block in summary.items():
        required = 8 if key.startswith("exit") else 4 if key.startswith("turn") else 2
        for mode in MATRIX:
            assert sum(block[mode].values()) == required
        if key.startswith("exit"):
            assert sum(block["near_timer_trials"].values()) == 8 * len(SLOTS)
            assert len(block["single_timer_relayout_by_distance_m"]) == 8
            for kind in ("pair_strict", "pair_ignore_near_camera"):
                assert sum(block[kind].values()) == 8 * len(SLOTS) ** 2
    return summary


if __name__ == "__main__":
    if len(sys.argv) != 2 or not __debug__:
        raise SystemExit(
            "Run python -B replay.py /path/to/journal.log with assertions enabled"
        )
    batch = "\n".join(inputs(rows(Path(sys.argv[1])))) + "\n"
    print(
        json.dumps(
            {name: run(batch, name == "control") for name in ("control", "candidate")},
            indent=2,
        )
    )
