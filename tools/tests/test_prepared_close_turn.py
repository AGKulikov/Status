"""Evening 4.1.0 intervals with explicit historical projections and GPU completion.

Only the distances and intervals come from the trip. Positions, obstacles and
callback times are test inputs. The immutable 4.1.0 replay covers no evidence.
"""
import subprocess
import unittest
from unittest import mock

if __package__:
    from . import test_hud_factory_placement as placement
    from . import test_map_layout_scheduling as scheduling
else:
    import test_hud_factory_placement as placement
    import test_map_layout_scheduling as scheduling


CASES = """
    private void history(long time, String action) {
        c.beginLayout();
        c.observeFollowingRoom(time,4,5,1d,55,37,action);
    }

    private void closeTurn(int meters, int next, int interval, int x) throws Exception {
        if (!hud) {
            window.x=x;
            window.y=490;
            c.attach(window,1920,720);
            c.setProtectedAreas(new float[]{307.2f,115.2f,1612.8f,720f,0,0,0,
                    230.4f,86.4f,1689.6f,720},null);
        }
        // 350 ms of verified room. A 60 ms upload can run in parallel
        // with the last 50 ms. The sign is invisible and reserves no body.
        history(1050,"right");
        history(1250,"right");
        p.clear(map,c,"source_changed");
        frame(1400,meters);
        RecordingMap.Pin pin=map.pin;
        check(pin!=null && !pin.visible && !p.replacesCard(sample,c));
        check(RecordingMap.primaryBounds(c).isEmpty());
        check(p.nextEvidenceExpiryElapsedMs()==1450);
        check(p.progress(sample).contains("prepared_room_ms=350;"));
        frame(1449,meters);
        check(!pin.visible && map.pin==pin && RecordingMap.primaryBounds(c).isEmpty());
        android.os.SystemClock.now=1460;
        pin.loaded.onTaskFinished();
        check(!pin.visible && p.consumeFollowingReady() && !p.consumeFollowingReady());
        frame(1461,meters);
        check(pin.visible && p.replacesCard(sample,c));
        frame(1400+interval,next);
        check(pin.visible && p.replacesCard(sample,c));
    }

    private void reject(String mode) throws Exception {
        history(1050,"right");
        history(1250,mode.equals("other")?"left":"right");
        frame(1400,16);
        if (mode.equals("other")) { check(map.pins.isEmpty()); return; }
        RecordingMap.Pin pin=map.pin;
        check(pin!=null && !pin.visible);
        android.os.SystemClock.now=1420;
        pin.loaded.onTaskFinished();
        check(!pin.visible && !p.consumeFollowingReady());
        frame(1449,16);
        check(!pin.visible && !p.replacesCard(sample,c));
        if(mode.equals("early")) {
            android.os.SystemClock.now=1450;
            p.consumeRoomCheck(1450);
            check(p.consumeFollowingReady() && !pin.visible);
            frame(1450,15);
            check(pin.visible && p.replacesCard(sample,c));
            return;
        }
        if(mode.equals("lane")) lanes=true;
        if(mode.equals("slot")) {
            c.setProtectedAreas(null,pin.style.anchor.x<.5f
                    ? new float[]{365,0,728,190}:new float[]{0,0,363,190});
        }
        if(mode.equals("clip")) {
            c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},null);
            c.setProtectedAreas(null,null);
        }
        if(mode.equals("progress")) {
            c.updateNavigationState(true,false,2,0,55.045,37,0);
            c.updateNavigationState(true,true,2,0,55.045,37,0);
        }
        if(mode.equals("blocked")) c.setProtectedAreas(null,new float[]{0,0,728,190});
        if(mode.equals("lost")) p.withdrawInvalid(map,null,c);
        if(mode.equals("epoch")) {
            PrimaryTurnSample other=RecordingMap.nativeInput(null,16,1450);
            other.routeEpoch++;
            p.withdrawInvalid(map,other,c);
        }
        if(mode.equals("expired")) android.os.SystemClock.now=2900;
        else android.os.SystemClock.now=1450;
        frame(android.os.SystemClock.now,mode.equals("late")?9:15);
        pin.loaded.onTaskFinished();
        check(!pin.visible && !p.replacesCard(sample,c));
    }

    private void chooseContinuousSlot() throws Exception {
        // A new slot to the right is available now. Only the opposite
        // side was continuously clear in all 10 earlier camera passes.
        c.setProtectedAreas(null,new float[]{365,0,728,190});
        for (int i=0;i<10;i++) history(1000+i*40,"right");
        c.setProtectedAreas(null,null);
        frame(1400,16);
        check(p.transitionState(sample).contains("following_room=true"));
        RecordingMap.Pin ready=map.pin;
        check(ready!=null && !ready.visible);
        ready.loaded.onTaskFinished();
        frame(1420,15);
        check(ready.visible && p.replacesCard(sample,c));
        for (RectF b:RecordingMap.primaryBounds(c)) check(b.right<=365);
    }

    private void relocation(String mode) throws Exception {
        float[] crop={0,0,728,190,0,15,15};
        c.setProtectedAreas(crop,new float[]{0,0,377,190});
        frame(1000,35); frame(1400,30);
        RecordingMap.Pin first=map.pin;
        first.loaded.onTaskFinished();
        frame(1600,28);
        check(first.visible);
        c.setProtectedAreas(crop,new float[]{0,0,381,190});
        frame(1800,17);
        RecordingMap.Pin second=map.pin;
        check(first.visible && !second.visible && second!=first);
        if(!mode.equals("slow")) {
            android.os.SystemClock.now=1828;
            second.loaded.onTaskFinished();
            check(p.consumeFollowingReady() && !p.consumeFollowingReady() && !second.visible);
        }
        c.setProtectedAreas(crop,new float[]{0,0,mode.equals("blocked")?405:387,190});
        if(mode.equals("ok")) RecordingMap.Pin.expectedReplacement=second;
        frame(2166,11);
        RecordingMap.Pin.expectedReplacement=null;
        check(!first.visible);
        if(mode.equals("ok")) {
            check(second.visible && p.replacesCard(sample,c));
            check(!p.transitionState(sample).contains("image_conflict"));
        } else {
            check(!second.visible && !p.replacesCard(sample,c) && map.pins.isEmpty());
            if (mode.equals("slow")) check(p.progress(sample).contains("replacement_state=uploading"));
            second.loaded.onTaskFinished();
            c.setProtectedAreas(crop,null);
            frame(2180,10);
            check(!second.visible && map.pins.isEmpty());
        }
    }
"""

RUN = """
    if(args.length>0 && args[0].equals("prepared")) {
        for (int[] row:new int[][]{
                {0,16,9,194,947},{1,10,8,214,364},{0,12,4,246,960},{1,19,9,92,364}}) {
            hud=row[0]==1;
            new HudFactoryPlacement().closeTurn(row[1],row[2],row[3],row[4]);
        }
        for(boolean onHud:new boolean[]{false,true}) {
            hud=onHud;
            for(String mode:new String[]{"other","early","lane","slot","clip","progress",
                    "blocked","lost","epoch","late","expired"})
                new HudFactoryPlacement().reject(mode);
            new HudFactoryPlacement().chooseContinuousSlot();
            for(String mode:new String[]{"ok","blocked","slow"})
                new HudFactoryPlacement().relocation(mode);
        }
        return;
    }
"""


class PreparedCloseTurnTest(unittest.TestCase):
    def test_four_short_windows_and_image_conflict(self):
        entry = "public static void main(String[] args) throws Exception {"
        self.assertEqual(placement.REPLAY.count(entry), 1)
        replay = placement.REPLAY.replace(entry, CASES + entry + RUN).replace(
            "p.show(map,sample,100,5f,c,style,()->{});",
            "p.show(map,sample,hud?75:100,5f,c,style,()->{});", 1)
        with mock.patch.object(placement, "REPLAY", replay):
            placement.HudFactoryPlacementTest().run_replay("prepared")

    def test_only_advance_to_a_close_turn_can_expedite_the_first_pass(self):
        class Scheduler(scheduling.MapLayoutSchedulingTest):
            pass

        scheduler = Scheduler
        scheduler.setUpClass()
        try:
            root = scheduler.folder
            probe = root / "MapLayoutSchedulingReplay.java"
            probe.write_text(probe.read_text().rstrip()[:-1] + """
    static void closeTurn() {
        for (int meters : new int[]{9,10,19,40,41}) {
            Renderer r=renderer();
            NavigatorStatePublisher.NavigationFrame old=new NavigatorStatePublisher.NavigationFrame();
            NavigatorStatePublisher.NavigationFrame current=new NavigatorStatePublisher.NavigationFrame();
            r.relayoutOverlays(true);
            r.requestOverlayLayout();
            current.sampledAtElapsedMs=android.os.SystemClock.now=1010;
            ((FactoryTurnArtwork)current.turnBalloon.texture.provider).meters=meters;
            r.expediteResumedFrame(old,current,1010);
            check(r.placementHandler.due()==1200,"same maneuver");
            current.turnBalloon.turn.routeSegmentIndex++;
            r.expediteResumedFrame(old,current,1010);
            boolean close=meters>=10 && meters<=40;
            check(r.placementHandler.size()==1 && r.placementHandler.due()==(close?1010:1200),"advance");
            r.placementHandler.runTo(1010);
            check(r.overlayPlacement.begins==(close?2:1),"full pass");
        }
    }
}
""")
            subprocess.run(["java", "com.sun.tools.javac.Main", "-cp", str(root),
                            "-d", str(root), str(probe)], check=True)
            scheduler().replay("closeTurn")
        finally:
            scheduler.tearDownClass()
