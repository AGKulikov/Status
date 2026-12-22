# SPDX-License-Identifier: GPL-3.0-or-later
"""Replay a narrow lane-sign slot near the cursor with the production planner."""
import unittest
from unittest.mock import patch

if __package__:
    from . import test_hud_factory_placement as placement
else:
    import test_hud_factory_placement as placement


CENTRE = """
    // Rounded protected rectangles from the Dec 21 728 x 190 HUD. Mirror
    // them to make sure selection is independent of the side of the route.
    private void centreFrame(int now, boolean mirror, float y, String veto) throws Exception {
        window.x=mirror?363:365;
        window.y=y;
        renderer.width=125; renderer.height=62;
        renderer.allowNewLegs=renderer.allowSideReach=true;
        PrimaryTurnSample prev=sample;
        int metres=120;
        if(veto.equals("late"))metres=prev==null || ((FactoryTurnArtwork)prev.texture.provider).meters==9?9:19;
        sample=RecordingMap.nativeInput(prev,metres,now);
        if(prev!=null && !veto.equals("late"))sample.texture=prev.texture;
        sample.texture.combined=!veto.equals("plain");
        float[] app={0,0,265,68.5f, 0,133,313,190, 0,108,113,139, 417,0,455,38,
                     499,0,728,34, 674,59,728,110};
        if(mirror)for(int i=0;i<app.length;i+=4){
            float left=app[i];
            app[i]=728-app[i+2];app[i+2]=728-left;
        }
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},app);
        if(veto.equals("route")) {
            sample.turn.routeSegmentIndex=0;
            c.updateRoute(1,new Route(new Geometry(List.of(new Vertex(55,37),new Vertex(54.87,37)))));
        }
        c.beginLayout();
        obstacle("cursor",344,124.4f,40,40);
        float cam=veto.equals("narrow")?378:401;
        obstacle("cameras",mirror?728-cam-44:cam,50,44,44);
        obstacle("traffic_lights",mirror?223:409,64,96,66);
        if(veto.equals("pinned"))obstacle("cameras",window.x-10,window.y-9,20,18);
        if(veto.equals("stem"))obstacle("route_events",window.x-9,98,18,18);
        p.show(map,sample,75,5f,c,style,()->{});
        p.reserve(c);
    }

    private void centreCheck(boolean mirror,float y,String veto) throws Exception {
        boolean immediateVeto=!hud || veto.equals("plain") || veto.equals("late");
        for(int t:new int[]{1000,1399,1400}){
            centreFrame(t,mirror,y,immediateVeto?veto:"");
            if(t<1400||immediateVeto)check(map.pins.isEmpty());
        }
        if(immediateVeto)return;
        RecordingMap.Pin pin=map.pin;
        check(pin!=null && !pin.visible);
        pin.loaded.onTaskFinished();
        centreFrame(1590,mirror,y,veto);
        if(!veto.isEmpty()){
            check(!pin.visible && !p.replacesCard(sample,c));
            return;
        }
        check(pin.visible && p.replacesCard(sample,c) && pin.style.scale==1f);
        check(pin.point.x==55 && pin.point.y==37);
        check(p.transitionState(sample).contains("leg=BOTTOM_CENTER;"));
        var bounds=RecordingMap.primaryBounds(c);
        RectF stem=bounds.get(0),body=bounds.get(1);
        check(stem.bottom<=124.4f && stem.bottom-stem.top>=18);
        check(Math.abs(body.right-body.left-16-125)<.01f);
        check(Math.abs(body.bottom-body.top-16-62)<.01f);
        check(mirror?body.right<=463.01f:body.left>=264.99f);
        centreFrame(1600,mirror,y,"");
        check(map.pin==pin && pin.visible && map.pins.size()==1 && renderer.renders==1);
        centreFrame(1680,mirror,y,"narrow");
        check(!pin.visible && !p.replacesCard(sample,c));
        centreFrame(1800,mirror,y,"late");
        check(!p.replacesCard(sample,c));
    }

    private void centreMoving(boolean mirror, int delay, int speed) throws Exception {
        renderer.scaledGaps=true;
        int deadline=0;
        for(int now=1000;now<=3400;now+=100) {
            if(map.pin!=null && !map.pin.visible && now>=deadline)map.pin.loaded.onTaskFinished();
            RecordingMap.Pin before=map.pin;
            centreFrame(now,mirror,130+(now-1000)*speed/1000f,"");
            if(map.pin!=null && map.pin!=before)deadline=now+delay;
            if(now<1400+delay)check(!p.replacesCard(sample,c));
            else {
                check(p.replacesCard(sample,c));
                for(RectF box: RecordingMap.primaryBounds(c))check(box.bottom<=124.4001f);
            }
        }
    }

    // Synthetic Dec 22 geometry. A 125 px sign cannot fit in the 113 px
    // vertical slot. The fixed 12 px cursor-side rise hits the lower panel.
    private void tightFrame(int now, boolean mirror, float y, boolean blocked) throws Exception {
        window.x=mirror?369:359; window.y=y;
        renderer.width=y>=127?112:125; renderer.height=62;
        renderer.allowNewLegs=renderer.allowSideReach=true;
        sample=RecordingMap.nativeInput(sample,(int)(84-(y-125)*4),now);
        sample.texture.combined=true;
        float[] app={0,0,265,68.5f, 0,133,313,190, 417,0,455,38, 499,0,728,34};
        if(mirror)for(int i=0;i<app.length;i+=4){
            float x=app[i];app[i]=728-app[i+2];app[i+2]=728-x;
        }
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},app);
        c.beginLayout();
        obstacle("cursor",344,124.4f,40,40);
        obstacle("cameras",mirror?306:378,47,44,44);
        obstacle("traffic_lights",mirror?246:386,61,96,66);
        if(blocked)obstacle("route_events",mirror?388:320,88,20,27);
        p.show(map,sample,75,5f,c,style,()->{});
        p.reserve(c);
    }

    private void tightStrip(boolean mirror,boolean scaled,boolean block) throws Exception {
        renderer.scaledGaps=scaled;
        tightFrame(1000,mirror,125.3f,false);
        check(c.turnGeometry("waiting_for_stable_room").equals(c.centreDiagnostic()));
        check(c.turnGeometry("approach_moving").equals(c.centreDiagnostic()));
        check(c.turnGeometry("late_entry").isEmpty());
        check(c.centreDiagnostic().contains("centre_scan=tested")
            && c.centreDiagnostic().contains("centre_src_px=125,")
            && c.centreDiagnostic().contains("centre_40=no_gap")
            && c.centreDiagnostic().contains("centre_32=no_gap")
            && c.centreDiagnostic().contains("cameras"));
        tightFrame(1399,mirror,125.3f,false);
        check(map.pins.isEmpty());
        tightFrame(1400,mirror,125.3f,false);
        RecordingMap.Pin pending=map.pin;
        check(pending!=null && !pending.visible);
        pending.loaded.onTaskFinished();
        tightFrame(1600,mirror,125.3f,block);
        if(block){
            check(!pending.visible && !p.replacesCard(sample,c));
            check(c.rejectedTurnGeometry().contains("centre_40=no_gap"));
            return;
        }
        check(pending.visible && p.replacesCard(sample,c));
        check(p.progress(sample).contains("raster_px="));
        for(int t=1700;t<=3700;t+=100){
            if(map.pin!=null && !map.pin.visible)map.pin.loaded.onTaskFinished();
            tightFrame(t,mirror,125.3f+(t-1600)*.002f,false);
            check(p.replacesCard(sample,c));
            check(p.transitionState(sample).contains("leg="+(mirror?"LEFT_CENTER":"RIGHT_CENTER")));
            for(RecordingMap.Pin pin:map.pins)
                check(pin.point.x==55 && pin.point.y==37 && pin.style.scale==1f);
            for(RectF box:RecordingMap.primaryBounds(c)){
                if(Math.abs(box.bottom-box.top-78)<.01f){
                    check(box.top+8>=68.5f && box.bottom-8<=133f);
                } else {
                    check(mirror ? box.left>=384 : box.right<=344);
                    check(box.bottom<=133f);
                }
            }
        }
    }

    private void centreVeto() {
        window.x=365; window.y=130;
        c.beginLayout();
        obstacle("cursor",344,124.4f,40,40);
        obstacle("route_events",356,99,18,18);
        var source=new MapOverlayPlacementCoordinator.Footprint("BOTTOM_CENTER",125,100,.5f,1f,
                new RectF(0,0,125,62),1);
        var plan=c.new TurnPlan("primary_turn",55,37,0,0,null,1000);
        plan.considerCentreStrip(java.util.List.of(source));
        check(plan.finish(false)==null);
        String d=c.turnGeometry(c.lastOptionalFailure());
        check(d.contains("centre_40=stem") && d.contains("centre_32=stem")
            && d.contains(":......S.|") && !d.contains("test356"));
        var next=c.new TurnPlan("primary_turn",55,37,0,0,null,1100);
        next.considerCentreStrip(java.util.List.of());
        check(next.finish(false)==null);
        check(c.centreDiagnostic().equals("; centre_scan=unmeasured"));
    }

    static void checkCentreStrip() throws Exception {
        hud=true;
        new HudFactoryPlacement().centreVeto();
        for(boolean mirror:new boolean[]{true,false})for(boolean scaled:new boolean[]{true,false})
            for(boolean block:new boolean[]{true,false})
                new HudFactoryPlacement().tightStrip(mirror,scaled,block);
        for(boolean mirror:new boolean[]{true,false})
            for(int delay:new int[]{100,200})
                for(int speed=1;speed<=4;speed++)
                    new HudFactoryPlacement().centreMoving(mirror,delay,speed);
        for(boolean profile:new boolean[]{true,false}){
            hud=profile;
            for(boolean mirror:new boolean[]{true,false})
                for(boolean scaled:new boolean[]{true,false})
                    for(float y:new float[]{116.7f,122.9f,123.5f,124.6f,130.9f,135.4f,138.1f})
                        for(String veto:new String[]{"","route","narrow","stem","pinned","plain","late"}){
                            HudFactoryPlacement f=new HudFactoryPlacement();
                            f.renderer.scaledGaps=scaled;
                            try{f.centreCheck(mirror,y,veto);}
                            catch(AssertionError e){throw new AssertionError("profile="+profile+" mirror="+mirror
                                +" scaled="+scaled+" y="+y+" veto="+veto+" "+f.p.placementReason(),e);}
                        }
        }
    }
"""


class HudCentreStripTest(unittest.TestCase):
    def test_lane_centre_strip_preserves_anchor_and_all_guards(self):
        entry = "public static void main(String[] args) throws Exception {"
        replay = placement.REPLAY.replace(
            entry, CENTRE + entry + '\n        if(args[0].equals("centre")){checkCentreStrip();return;}'
        )
        with patch.object(placement, "REPLAY", replay):
            placement.HudFactoryPlacementTest().run_replay("centre")
