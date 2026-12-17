"""Run with JDK 21 and Python 3 against Natro 3.9.5 or 3.9.6.
python3 -B replay_turn_slots.py /path/to/checkout

A reproducer: PASS confirms the stated observations, including known failures.
The CI fixture supplies clock, projected point, nominal geometry and MapKit objects.
No Android, GPU, actual route, personal data, or network is involved.
"""
import subprocess
import sys
import tempfile
from pathlib import Path

sys.dont_write_bytecode = True
repo = Path(sys.argv[1] if len(sys.argv) == 2 else ".").resolve()
sys.path.insert(0, str(repo / "tools/tests"))
import test_hud_factory_placement as hud
import test_primary_turn_placemark as rec

# Append to the existing fixture without modifying the checkout or production code.
probe = r"""
    int early;
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    void run(String name, boolean warm, boolean fixedTexture, boolean movingWalls,
             int routeExpected, int loadingExpected, int flipsExpected, int callbacksExpected,
             int... offsets) throws Exception {
        renderer.allowNewLegs = renderer.allowSideReach = true;
        window.y = 95;
        final int start = warm ? 4 : 3;
        int route=0, loading=0, absent=0, flips=0, lastSide=0, callbacks=0;
        RecordingMap.Pin previousPin = null;
        for (int t=-start; t<40; ++t) {
            long now = 1000L + (t+start)*200L;
            int shift = t<0 ? 0 : name.equals("cross") ? Math.min(30,2*(t+1)) : offsets[t % offsets.length];
            boolean blocked = name.equals("blocked") && t>=0;
            window.x = 364 + (movingWalls ? 0 : shift);
            int left = blocked ? 304 : 190 - (movingWalls ? shift : 0);
            int right = blocked ? 424 : 538 - (movingWalls ? shift : 0);
            c.setProtectedAreas(new float[]{0,0,728,190,0,0,0},
                                new float[]{0,0,left,190,right,0,728,190});
            // Body 136 x 75 + 22 px gap on each side, with 8 px margin.
            if (!blocked && !name.equals("cross"))
                check(window.x-158-left >= 11 && right-window.x-158 >= 11);
            PrimaryTurnSample old = sample;
            sample = RecordingMap.nativeInput(old, fixedTexture ? 120 : 120-(t+start), now);
            sample.texture.combined=true;
            if (fixedTexture && old!=null) sample.texture=old.texture;
            p.withdrawInvalid(map,sample,c);
            c.beginLayout();
            p.show(map,sample,100,5f,c,style,()->{ if (p.consumeFollowingReady()) early++; });
            p.reserve(c);
            RecordingMap.Pin pending=map.pin;
            if (pending!=null && !pending.visible && pending!=previousPin) {
                android.os.SystemClock.now=now+8;
                pending.loaded.onTaskFinished();
                previousPin=pending;
                if (t>=0) callbacks++;
            }
            String state=p.presentation();
            if (t==-1) check(state.equals(warm ? "route" : "loading"));
            if (t>=0) {
                if (state.equals("route")) route++;
                if (state.equals("loading")) loading++;
                if (state.equals("absent")) absent++;
            }
            if (blocked) check(map.pins.isEmpty() && p.placementReason().startsWith("body_clipped:"));
            int visible=0;
            for (RecordingMap.Pin pin:map.pins) if (pin.visible) {
                visible++;
                check(pin.image.bitmap.getWidth()==158 && pin.image.bitmap.getHeight()==75);
                float ax=pin.style.anchor.x;
                check(ax==0 || ax==1);
                int side=ax==0 ? 1 : -1;
                check(side==1 ? window.x+158<=right : window.x-158>=left);
                if (t>=0 && lastSide!=0 && lastSide!=side) flips++;
                lastSide=side;
            }
            check(visible==(state.equals("route") ? 1 : 0));
        }
        System.out.printf("%-16s route=%2d loading=%2d absent=%2d flips=%2d callbacks=%2d early=%d%n",
                           name,route,loading,absent,flips,callbacks,early);
        check(route+loading+absent==40 && route==routeExpected && loading==loadingExpected
              && flips==flipsExpected && callbacks==callbacksExpected && early==0);
    }
    public static void main(String[] args) throws Exception {
        new HudFactoryPlacement().run("still",       false,false,false,40, 0, 0,40, 0);
        new HudFactoryPlacement().run("smooth",      true, false,false,40, 0, 0,40, 1,3,5,3,1,-1,-3,-5,-3,-1);
        new HudFactoryPlacement().run("cold",        false,false,false, 0,40, 0,40, 5,-5);
        new HudFactoryPlacement().run("cold_fixed",  false,true, false, 0,40, 0,40, 5,-5);
        new HudFactoryPlacement().run("warm",        true, false,false, 6,34, 0,40, 5,-5);
        new HudFactoryPlacement().run("warm_fixed",  true, true, false,40, 0, 0,20, 5,-5);
        new HudFactoryPlacement().run("jump",        true, false,false,40, 0,20,40, 5,5,-5,-5);
        new HudFactoryPlacement().run("jump_fixed",  true, true, false,40, 0,20,20, 5,5,-5,-5);
        new HudFactoryPlacement().run("walls",       true, false,true,  6,34, 0,40, 5,-5);
        new HudFactoryPlacement().run("walls_jump",  true, false,true, 40, 0,20,40, 5,5,-5,-5);
        new HudFactoryPlacement().run("blocked",     true, false,false, 0, 0, 0, 0, 0);
        new HudFactoryPlacement().run("cross",       true, false,false,40, 0, 1,40, 0);
        System.out.println("PASS: reproduced the recorded baseline.");
    }
}
"""
# 3.9.5 uses the same geometry fixture without the 3.9.6-only side reach option.
if "allowSideReach" not in hud.REPLAY:
    probe = probe.replace("renderer.allowSideReach = ", "")
parts = rec.TestPrimaryTurnPlacemark.recording_sources()
prefix = hud.REPLAY[:hud.REPLAY.index("    private void testBodyHeight()")]
parts["ru.natro.navigation.HudFactoryPlacement"] = prefix + probe
units = "ReflectMethods PrimaryTurnPlacemark FactoryTurnArtwork TurnBalloonLayout MapOverlayPlacementCoordinator"

if __name__ == "__main__":
    with tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parent) as directory:
        sources = [str(rec.SOURCE / (name+".java")) for name in units.split()]
        for full, body in parts.items():
            package, simple = full.rsplit(".", 1)
            path = Path(directory) / (simple+".java")
            path.write_text("package "+package+";\n"+body, encoding="utf-8")
            sources.append(str(path))
        subprocess.run(["java","com.sun.tools.javac.Main","-d",".",*sources],cwd=directory,check=True)
        subprocess.run(["java","-cp",".","ru.natro.navigation.HudFactoryPlacement"],cwd=directory,check=True)
