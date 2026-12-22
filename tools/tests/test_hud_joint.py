# SPDX-License-Identifier: GPL-3.0-or-later
"""Joint geometry, live handoff and first-frame scheduling using the real coordinator."""
import unittest
from unittest.mock import patch

if __package__:
    from . import test_hud_factory_placement as placement
    from .test_hud_side_corridor import CORRIDOR
else:
    import test_hud_factory_placement as placement
    from test_hud_side_corridor import CORRIDOR


CASES = """
    private void firstPass(boolean blocked) throws Exception {
        frame(1000);
        frame(1399);
        check(!p.consumeFollowingReady() && map.pins.isEmpty());
        frame(1400);
        RecordingMap.Pin image = map.pin;
        check(image != null && !image.visible);
        android.os.SystemClock.now = 1444;
        image.loaded.onTaskFinished();
        check(!image.visible && p.consumeFollowingReady() && !p.consumeFollowingReady());
        if (blocked) c.setProtectedAreas(null,new float[]{0,0,728,190});
        frame(1445);
        check(image.visible != blocked);
        if (!blocked) {
            frame(1470,79);
            if (map.pin != image) {
                map.pin.loaded.onTaskFinished();
                check(!p.consumeFollowingReady());
            }
        }
    }

    private void requestOnly() throws Exception {
        // A movable signal crossing the inclined arm may receive a request.
        // It must still block display until it really leaves the shared pass.
        for(int time:new int[]{1000,1200,1410}){
            corridorFrame(time,false,"arm");
            check(map.pins.isEmpty() && RecordingMap.primaryBounds(c).isEmpty());
            check(c.rejectedTurnGeometry().contains("light_request=true"));
        }
        corridorFrame(1600,false,"");
        corridorFrame(1999,false,"");
        check(map.pins.isEmpty());
        corridorFrame(2000,false,"");
        check(map.pin!=null && !map.pin.visible);
        map.pin.loaded.onTaskFinished();
        corridorFrame(2020,false,"arm");
        check(map.pins.isEmpty());
    }

    private void pairedLane() throws Exception {
        var right = new MapOverlayPlacementCoordinator.Footprint("LEFT_CENTER",64,36,-.25f,.5f);
        var left = new MapOverlayPlacementCoordinator.Footprint("RIGHT_CENTER",64,36,1.25f,.5f);
        for(boolean preview:new boolean[]{false,true,false}) {
            c.beginLayout();
            if(preview)c.previewLaneSlots(55,37,List.of(right));
            check(RecordingMap.primaryBounds(c).isEmpty());
            var plan=c.new TurnPlan("primary_turn",55,37,-1,0,null,1000);
            plan.consider(List.of(right,left));
            check(plan.finish(false)==(preview?left:right));
        }
        // A lane preview is a preference, never a veto on the only safe turn.
        c.beginLayout();
        c.previewLaneSlots(55,37,List.of(right));
        var only=c.new TurnPlan("primary_turn",55,37,-1,0,null,1200);
        only.consider(List.of(right));
        check(only.needsAlternative() && only.needsOuterLeg() && !only.needsIntermediateLeg());
        check(only.finish(false)==right);
        // A longer native leg can free the separate lane without moving its tip.
        var longer = new MapOverlayPlacementCoordinator.Footprint("LEFT_CENTER",64,36,-1.75f,.5f,null,1);
        only.consider(List.of(longer));
        check(!only.needsAlternative() && only.finish(false)==longer);
    }

    private void laneBody() {
        // Both complete rectangles touch a panel. Only the right text stays clear.
        c.setProtectedAreas(null,new float[]{350,70,371,130,290,70,317,130});
        c.beginLayout();
        var right = new MapOverlayPlacementCoordinator.Footprint("LEFT_CENTER",80,36,0,.5f,
                new RectF(20,0,80,36));
        var left = new MapOverlayPlacementCoordinator.Footprint("RIGHT_CENTER",80,36,1,.5f,
                new RectF(0,0,60,36));
        var previous=new MapOverlayPlacementCoordinator.Placement(1,.5f,"RIGHT_CENTER");
        var result=c.reserve("lanes","lane",55,37,80,36,true,-1,0,previous,List.of(left,right),true);
        check(result.legName.equals("LEFT_CENTER"));
        // The empty end of the texture was not freed as a side effect of scoring.
        var mark=new MapOverlayPlacementCoordinator.Footprint("FIXED",4,4,0,0);
        check(!c.reserveExactIfClear("probe","guard",55,37.015,mark));

        // No clear fallback: the right lane option covers 25 px of the maneuver,
        // the left one covers 18 px of it and 5 px of a countdown.
        c.setProtectedAreas(null,null);
        c.beginLayout();
        c.reserveExact("primary_turn","shown",55,37,
                new MapOverlayPlacementCoordinator.Footprint("FIXED",59,44,26f/59,.5f));
        c.reserveExact("traffic_lights","timer",55,36.91,
                new MapOverlayPlacementCoordinator.Footprint("FIXED",14,36,.5f,.5f));
        var a=new MapOverlayPlacementCoordinator.Footprint("LEFT_CENTER",64,36,-.25f,.5f);
        var b=new MapOverlayPlacementCoordinator.Footprint("RIGHT_CENTER",64,36,1.25f,.5f);
        var fallback=c.reserve("lanes","fallback",55,37,64,36,true,-1,0,null,List.of(a,b),true);
        check(fallback.legName.equals("RIGHT_CENTER"));
    }

    private void countdownSlots() {
        String owner=MapOverlayPlacementCoordinator.OWNER_TRAFFIC_LIGHTS;
        var right = new MapOverlayPlacementCoordinator.Footprint("LEFT_CENTER",48,24,-.5f,.5f);
        var left = new MapOverlayPlacementCoordinator.Footprint("RIGHT_CENTER",48,24,1.5f,.5f);
        for(int m=0;m<5;m++){
            c.beginLayout();
            c.reserveExact(owner,"left:displayed",55,37,left);
            c.reserveExact(owner,"right:displayed",55,37,right);
            // A pending second of the same countdown is one obstacle. A
            // different light or a genuinely different position counts twice.
            if(m==1)c.reserveExact(owner,"right:pending",55,37,right);
            if(m==2)c.reserveExact(owner,"right:candidate",55,37,right);
            if(m==3)c.reserveExact(owner,"other:pending",55,37,right);
            if(m==4)c.reserveExact(owner,"right:pending",55,37.002,right);
            var chosen=c.reserve(owner,"third:candidate",55,37,48,24,true,0,0,null,
                                 List.of(right,left),true);
            check(chosen.legName.equals(m<3?"LEFT_CENTER":"RIGHT_CENTER"));
            // Scoring must not discard the real pending reservation.
            if(m==1){
                c.clearReservation(owner,"right:displayed");
                c.clearReservation(owner,"third:candidate");
                check(!c.reserveExactIfClear("turn","probe",55,37,right));
            }
        }
    }

    private static void exercise(String name) throws Exception {
        hud=true;
        if(name.equals("ready")) {
            new HudFactoryPlacement().firstPass(false);
            new HudFactoryPlacement().firstPass(true);
        } else if(name.equals("arm")) new HudFactoryPlacement().requestOnly();
        else if(name.equals("lane")) new HudFactoryPlacement().pairedLane();
        else if(name.equals("body")) new HudFactoryPlacement().laneBody();
        else if(name.equals("countdown")) new HudFactoryPlacement().countdownSlots();
        else throw new AssertionError(name);
    }
"""


class JointPlacementTest(unittest.TestCase):
    def run_case(self, name):
        entry = "    public static void main(String[] args) throws Exception {"
        self.assertEqual(placement.REPLAY.count(entry), 1)
        source = placement.REPLAY.replace(
            entry,
            CORRIDOR + CASES + entry + '\n        if(args.length==1){exercise(args[0]);return;}',
        )
        with patch.object(placement, "REPLAY", source):
            placement.HudFactoryPlacementTest().run_replay(name)

    def test_first_image_rechecks_room_before_use(self):
        self.run_case("ready")

    def test_timer_crossing_new_side_arm_can_move_but_cannot_be_ignored(self):
        self.run_case("arm")

    def test_preview_only_affects_this_pass_and_does_not_veto(self):
        self.run_case("lane")

    def test_measured_lane_body_and_full_reservation(self):
        self.run_case("body")

    def test_countdown_does_not_double_charge_identical_live_position(self):
        self.run_case("countdown")
