"""Replay timing on empty maps with the 4.1.0 production placemark and a test renderer.

Use the regression fixtures in tools/tests. The coordinates for the cluster are rounded
from the trace. HUD coordinates, artwork, position between samples and upload timing are
test inputs. This does not replay GPS, the real vehicle, its camera, or the native map.
"""
from pathlib import Path
import sys

root = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(root / "tools/tests"))
import test_hud_factory_placement as fixture

entry = "public static void main(String[] args) throws Exception {"
cases = """
    if (args.length > 0 && args[0].equals("evening")) {
        // HUD flag, first metres, next metres, elapsed milliseconds, x.
        for (int[] row : new int[][] {
            {0,16,9,194,947}, {1,10,8,214,364}, {0,12,4,246,960}, {1,19,9,92,364}
        }) {
            hud = row[0] == 1;
            HudFactoryPlacement view = new HudFactoryPlacement();
            if (!hud) {
                view.window.x = row[4];
                view.window.y = 490;
                view.c.attach(view.window,1920,720);
                view.c.setProtectedAreas(new float[]{307.2f,115.2f,1612.8f,720f,0,0,0,
                        230.4f,86.4f,1689.6f,720},null);
            }
            if (row[1] == 19) {
                for (long at : new long[]{1000,1200}) {
                    view.c.beginLayout();
                    view.c.observeFollowingRoom(at,4,5,1d,55,37,"right");
                }
                view.p.clear(view.map,view.c,"source_changed");
            }
            view.frame(1400,row[1]);
            if (row[1] == 19) {
                check(view.map.pin != null && !view.map.pin.visible);
            } else {
                check("waiting_for_stable_room".equals(view.p.placementReason()));
            }
            view.frame(1400+row[3],row[2]);
            check("late_entry".equals(view.p.placementReason()) && view.map.pins.isEmpty());
            System.out.println((hud?"HUD":"CLUSTER")+" "+row[1]+" -> "+row[2]
                    +" m in "+row[3]+" ms: late_entry");
        }
        // Positive control, same asset remains admissible down to 10 m.
        for (boolean surface : new boolean[]{false,true}) {
            hud=surface;
            HudFactoryPlacement v = new HudFactoryPlacement();
            if (!hud) { v.window.x=960; v.window.y=490; v.c.attach(v.window,1920,720); }
            v.frame(1000,16);
            v.frame(1200,14);
            v.frame(1400,10);
            RecordingMap.Pin original=v.map.pin; check(original != null);
            original.loaded.onTaskFinished();
            v.frame(1410,10);
            check(v.map.pins.contains(original));
            check(original.visible && v.p.replacesCard(v.sample,v.c));
        }
        System.out.println("PASS positive controls on both profiles");
        return;
    }
"""
assert fixture.REPLAY.count(entry) == 1
assert fixture.REPLAY.count("p.show(map,sample,100,5f,c,style,()->{});") >= 1
fixture.REPLAY = fixture.REPLAY.replace(entry, entry + cases, 1).replace(
    "p.show(map,sample,100,5f,c,style,()->{});",
    "p.show(map,sample,hud?75:100,5f,c,style,()->{});", 1)
fixture.HudFactoryPlacementTest().run_replay("evening")
