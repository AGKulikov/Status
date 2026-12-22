# SPDX-License-Identifier: GPL-3.0-or-later
"""Synthetic side corridors, driven by the shared factory and asynchronous MapKit fixture."""

import unittest
from unittest.mock import patch

if __package__:
    from . import test_hud_factory_placement as placement
else:
    import test_hud_factory_placement as placement


CORRIDOR = """
    // A 125 x 62 px sign between two panels, with three pixels of vertical slack.
    // The usual horizontal arm would put its bottom through the lower panel.
    private boolean lowerBody;
    private boolean outerOnly;

    private void corridorFrame(int now, boolean mirror, String obstacle) throws Exception {
        window.x=364; window.y=lowerBody ? (outerOnly ? 94 : 90) : 112;
        renderer.width=125; renderer.height=62;
        renderer.allowNewLegs=renderer.allowSideReach=true;
        PrimaryTurnSample prior=sample;
        sample=RecordingMap.nativeInput(prior,120,now);
        if(prior!=null) sample.texture=prior.texture;
        sample.texture.combined=!lowerBody;
        if(obstacle.equals("road")) {
            sample.turn.routeSegmentIndex=0;
            c.updateRoute(2,new Route(new Geometry(List.of(new Vertex(55.04,37),
                    new Vertex(55,37),new Vertex(55,36.80)))));
        }
        float lower=obstacle.equals("narrow") ? 129 : 133;
        // A short ledge intercepts the 54 px body but leaves room for the 70 px one.
        float[] walls=outerOnly
                ? new float[]{0,0,326,68, 0,lower,326,190, 386,0,728,190, 298,0,320,85}
                : new float[]{0,0,326,68, 0,lower,326,190, 386,0,728,190};
        if(mirror) for(int i=0; i<walls.length; i+=4) {
            float x=walls[i];
            walls[i]=728-walls[i+2]; walls[i+2]=728-x;
        }
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},
                obstacle.equals("open") ? null : walls);
        c.beginLayout();
        if(obstacle.equals("tip")) obstacle("cursor",344,window.y+7,40,40);
        // Its lower edge lies above the straight arm's guard but cuts the lifted one.
        if(obstacle.equals("arm")) obstacle("traffic_lights",322,84,20,19);
        // The centre of the free band is blocked. One integer offset remains legal.
        if(obstacle.equals("edge"))
            obstacle("traffic_lights",322,lowerBody?107.5f:74.5f,20,19);
        p.show(map,sample,75,5f,c,style,()->{});
        p.reserve(c);
    }

    private void checkCorridorBounds(boolean mirror) throws Exception {
        List<RectF> slots=RecordingMap.primaryBounds(c);
        check(slots.size()==2);
        RectF body=null, arm=null;
        for(RectF r:slots) {
            if(Math.abs(r.right-r.left-141)<.01) body=r;
            else arm=r;
        }
        check(body!=null && arm!=null && Math.abs(body.bottom-body.top-78)<.01);
        check(body.top+8>=68 && body.bottom-8<=133);
        float join=mirror ? body.left+8 : body.right-8;
        float middle=(body.top+body.bottom)*.5f;
        check(Math.abs(Math.abs(join-364)-(outerOnly ? 70 : 54))<.01f);
        check(mirror ? join>364 : join<364);
        check(arm.left<=Math.min(join,364) && arm.right>=Math.max(join,364));
        check(lowerBody ? middle>window.y : middle<window.y);
        check(arm.top<=Math.min(window.y,middle)-8+.01f);
        check(arm.bottom>=Math.max(window.y,middle)+8-.01f);
    }

    private void corridorPass(boolean mirror, boolean obstructUpload) throws Exception {
        corridorFrame(1000,mirror,"");
        corridorFrame(1399,mirror,"");
        check(map.pins.isEmpty());
        corridorFrame(1400,mirror,"");
        RecordingMap.Pin pin=map.pin;
        if(pin==null) throw new AssertionError("no side slot: "+p.placementReason());
        check(!pin.visible && !p.replacesCard(sample,c));
        checkCorridorBounds(mirror);
        if(obstructUpload) {
            corridorFrame(1450,false,"arm");
            pin.loaded.onTaskFinished();
            corridorFrame(1500,false,"arm");
            check(!pin.visible && map.pins.isEmpty() && !p.replacesCard(sample,c));
            check(RecordingMap.primaryBounds(c).isEmpty());
            return;
        }
        pin.loaded.onTaskFinished();
        corridorFrame(1500,mirror,"");
        check(pin.visible && p.replacesCard(sample,c) && map.pins.size()==1);
        check(pin.point.x==55 && pin.point.y==37 && pin.style.scale==1f);
        checkCorridorBounds(mirror);
        String state=p.transitionState(sample);
        check(state.contains("leg="+(mirror ? "LEFT_CENTER" : "RIGHT_CENTER")));
        int variant=Integer.parseInt(state.split("leg_variant=")[1].split(";")[0]);
        if(outerOnly) check(variant>MapOverlayPlacementCoordinator.Footprint.CURSOR_SIDE
                && variant<=MapOverlayPlacementCoordinator.Footprint.LAST_SIDE);
        else check(variant>=16 && variant<=64);
        check(pin.style.anchor.x==(mirror ? 0f : 1f));
        // Two passes with identical samples must not queue a duplicate bitmap.
        corridorFrame(1600,mirror,"");
        check(map.pin==pin && pin.visible && map.pins.size()==1 && renderer.renders==1);
        // App masks can change between this pass and the next camera callback.
        float x=mirror ? 386 : 322, y=lowerBody ? 99 : 84;
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},new float[]{x,y,x+20,y+19});
        check(!p.replacesCard(sample,c));
        corridorFrame(1700,mirror,"tip");
        check(!pin.visible && !p.replacesCard(sample,c) && map.pins.isEmpty());
        check(RecordingMap.primaryBounds(c).isEmpty());
    }

    private void corridorBlocked(String reason) throws Exception {
        for(int now:new int[]{1000,1400,1600}) {
            corridorFrame(now,false,reason);
            if(!map.pins.isEmpty()) throw new AssertionError("unsafe slot: "+reason);
            check(RecordingMap.primaryBounds(c).isEmpty());
        }
    }

    private void checkTightArm(boolean lower) throws Exception {
        lowerBody=lower;
        corridorFrame(1000,false,"edge");
        corridorFrame(1400,false,"edge");
        check(map.pin!=null && !map.pin.visible);
        map.pin.loaded.onTaskFinished();
        corridorFrame(1500,false,"edge");
        check(p.replacesCard(sample,c));
        checkCorridorBounds(false);
        for(RectF b:RecordingMap.primaryBounds(c))
            if(b.right>350) check(lower ? b.bottom<=107.5f : b.top>=93.5f);
    }

    private void preferNative() throws Exception {
        corridorFrame(1000,false,"open");
        corridorFrame(1400,false,"open");
        map.pin.loaded.onTaskFinished();
        corridorFrame(1410,false,"open");
        check(p.replacesCard(sample,c) && p.transitionState(sample).contains("leg_variant=0;"));
    }

    private static void checkRiseLimit() {
        for(String leg:new String[]{"RIGHT_CENTER","LEFT_CENTER"}) {
            for(int span:new int[]{10,32,54,70}) {
                boolean right=leg.equals("RIGHT_CENTER");
                int x=right ? 0 : span;
                MapOverlayPlacementCoordinator.Footprint source=
                        new MapOverlayPlacementCoordinator.Footprint(leg,125+span,62,right?1:0,.5f,
                                new RectF(x,0,x+125,62),span==70 ? 3 : 2);
                int bound=span==10 ? 0 : Math.min(24,span/2);
                check(source.tiltSide(0)==null);
                for(int sign:new int[]{-1,1}) {
                    check(source.tiltSide(sign*(bound+1))==null);
                    if(bound==0) continue;
                    int delta=sign*bound;
                    MapOverlayPlacementCoordinator.Footprint f=source.tiltSide(delta);
                    check(f!=null && f.sideRise()==delta && f.nativeCorner==source);
                    check((f.variant>MapOverlayPlacementCoordinator.Footprint.CURSOR_SIDE)==(span==70));
                    check(f.width==source.width && f.height>=source.height+bound);
                    float centre=(f.collisionBody.top+f.collisionBody.bottom)*.5f;
                    check(Math.abs(f.anchorY*f.height-centre-delta)<.01f);
                    check(Math.abs((f.anchorX*f.width-f.split)*f.shear-delta)<.01f);
                }
            }
        }
    }

    private static void checkCorridors() throws Exception {
        hud=true;
        checkRiseLimit();
        new HudFactoryPlacement().preferNative();
        new HudFactoryPlacement().checkTightArm(false);
        new HudFactoryPlacement().checkTightArm(true);
        for(boolean side:new boolean[]{false,true}) {
            new HudFactoryPlacement().corridorPass(side,false);
            HudFactoryPlacement other=new HudFactoryPlacement();
            other.lowerBody=true;
            other.corridorPass(side,false);
            for(boolean lower:new boolean[]{false,true}) {
                HudFactoryPlacement outer=new HudFactoryPlacement();
                outer.outerOnly=true;
                outer.lowerBody=lower;
                outer.corridorPass(side,false);
            }
        }
        new HudFactoryPlacement().corridorPass(false,true);
        HudFactoryPlacement blocked=new HudFactoryPlacement();
        blocked.outerOnly=true;
        blocked.corridorPass(false,true);
        for(String reason:new String[]{"tip","arm","narrow","road"})
            new HudFactoryPlacement().corridorBlocked(reason);
    }

    private static void checkClusterCorridors() throws Exception {
        hud=false;
        // A wide cluster also admits a measured, unmasked side only for a combined sign.
        for(boolean side:new boolean[]{false,true}) {
            new HudFactoryPlacement().corridorPass(side,false);
            new HudFactoryPlacement().corridorPass(side,true);
        }
        for(String reason:new String[]{"tip","arm","narrow","road"})
            new HudFactoryPlacement().corridorBlocked(reason);
        HudFactoryPlacement plain=new HudFactoryPlacement();
        plain.lowerBody=true;
        plain.corridorBlocked("");
    }
"""


class HudSideCorridorTest(unittest.TestCase):
    def test_hud_only_guards_body_and_full_arm_until_publication(self):
        self.run_corridor("checkCorridors")

    def test_wide_cluster_guards_body_and_full_arm_only_for_combined_sign(self):
        self.run_corridor("checkClusterCorridors")

    def run_corridor(self, method):
        entry = "    public static void main(String[] args) throws Exception {"
        self.assertEqual(placement.REPLAY.count(entry), 1)
        replay = placement.REPLAY.replace(
            entry,
            CORRIDOR + entry + '\n        if (args[0].equals("corridor")) {' + method + '(); return;}',
        )
        with patch.object(placement, "REPLAY", replay):
            placement.HudFactoryPlacementTest().run_replay("corridor")
