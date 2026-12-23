"""Sweep synthetic timing across all four intervals from the evening trip on Dec 23."""
import subprocess
import sys
import tempfile
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[3] / "tools/tests"))
import test_hud_factory_placement as placement

METHOD = r"""
    private boolean timing(int meters, int next, int interval, int x, int lead, int upload)
            throws Exception {
        if (!hud) {
            window.x=x;
            window.y=490;
            c.attach(window,1920,720);
            c.setProtectedAreas(new float[]{307.2f,115.2f,1612.8f,720f,0,0,0,
                    230.4f,86.4f,1689.6f,720},null);
        }
        for (int before=lead; before>0; before-=150) {
            c.beginLayout();
            c.observeFollowingRoom(1400-before,4,5,1d,55,37,"right");
        }
        p.clear(map,c,"source_changed");
        frame(1400,meters);
        RecordingMap.Pin pin=map.pin;
        int stable=Math.max(0,400-lead);
        boolean admitted=false;
        check(pin==null || !pin.visible);
        if (pin!=null && upload<interval) {
            android.os.SystemClock.now=1400+upload;
            pin.loaded.onTaskFinished();
            check(!pin.visible);
            boolean immediate=p.consumeFollowingReady();
            if (upload<stable) {
                check(!immediate);
                if (stable<interval) {
                    android.os.SystemClock.now=1400+stable;
                    p.consumeRoomCheck(1400+stable);
                    immediate=p.consumeFollowingReady();
                }
            }
            if (immediate) {
                frame(1400+Math.max(stable,upload),meters);
                admitted=pin.visible && p.replacesCard(sample,c);
            }
        }
        frame(1400+interval,next);
        if (!admitted) {
            check(!p.replacesCard(sample,c) && (map.pin==null || !map.pin.visible));
            if (pin!=null && upload>=interval) {
                android.os.SystemClock.now=1400+upload;
                pin.loaded.onTaskFinished();
                check(!pin.visible && !p.consumeFollowingReady());
                frame(1401+upload,next);
                check(!p.replacesCard(sample,c) && (map.pin==null || !map.pin.visible));
            }
        }
        return admitted;
    }
"""

RUN = r"""
    if(args.length>0 && args[0].equals("sweep")) {
        for (int[] row:new int[][]{
                {0,16,9,194,947},{1,10,8,214,364},{0,12,4,246,960},{1,19,9,92,364}}) {
            hud=row[0]==1;
            int shown=0, gated=0;
            int t=row[3];
            for (int lead:new int[]{0,50,100,150,200,250,300,350,399,400,450,400-t-1,400-t,400-t+1})
                for (int upload:new int[]{1,20,40,60,90,125,180,200,250,300,400,t-1,t,t+1}) {
                    boolean actual=new HudFactoryPlacement().timing(row[1],row[2],t,row[4],lead,upload);
                    boolean expected=(args.length>1 ? lead>=400 : lead+t>400) && upload<t;
                    if (actual != expected) throw new AssertionError("hud="+hud+" interval="+t
                            +" lead="+lead+" upload="+upload+" expected="+expected);
                    if (actual) shown++; else gated++;
                }
            System.out.println((hud?"HUD":"CLUSTER")+" interval_ms="+t+" shown="+shown+" gated="+gated);
        }
        return;
    }
"""


def run(*args):
    entry = "public static void main(String[] args) throws Exception {"
    assert placement.REPLAY.count(entry) == 1
    replay = placement.REPLAY.replace(entry, METHOD + entry + RUN).replace(
        "p.show(map,sample,100,5f,c,style,()->{});",
        "p.show(map,sample,hud?75:100,5f,c,style,()->{});", 1)
    with patch.object(placement, "REPLAY", replay):
        placement.HudFactoryPlacementTest().run_replay("sweep", *args)


def compare():
    # Use exactly the historical placement code and the same map geometry for both.
    base = "c7f4139fad2c2c7b8be5aff923dc2802a5bf0654"
    root = Path(__file__).resolve().parents[3]
    directory = "navigator-mod/src/main/java/ru/natro/navigation"
    with tempfile.TemporaryDirectory() as tmp:
        for name in ("ReflectMethods", "PrimaryTurnPlacemark", "FactoryTurnArtwork", "TurnBalloonLayout",
                     "MapOverlayPlacementCoordinator"):
            body = subprocess.check_output(["git", "show", f"{base}:{directory}/{name}.java"], cwd=root)
            Path(tmp, f"{name}.java").write_bytes(body)
        print("4.1.0", flush=True)
        with patch.object(placement.recording, "SOURCE", Path(tmp)):
            run("baseline")


if __name__ == "__main__":
    if "--compare" in sys.argv:
        compare()
    print("Working source", flush=True)
    run()
