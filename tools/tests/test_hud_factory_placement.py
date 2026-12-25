"""Crowded turn locations, using measured 30.3.0 footprints and the real placement pass."""
from pathlib import Path
import subprocess
import tempfile
import unittest

if __package__:
    from . import test_primary_turn_placemark as recording
else:
    import test_primary_turn_placemark as recording


REPLAY = """
import android.graphics.RectF;
import java.util.ArrayList;
import java.util.List;

public final class HudFactoryPlacement {
    private static final class Renderer extends FactoryTurnRenderer {
        int extensions, outerMeasurements;
        boolean unavailable;
        int intermediateMeasurements;
        boolean oversized;
        int width=136, height=75;
        boolean scaledGaps;
        boolean extra=true;
        boolean allowNewLegs, allowSideReach;

        List<MapOverlayPlacementCoordinator.Footprint> prepare(FactoryTurnArtwork input,
                boolean lanes, boolean night, LaneGuidanceAppearance style, int scale,
                MapOverlayPlacementCoordinator coordinator) {
            return shapes(0);
        }

        List<MapOverlayPlacementCoordinator.Footprint> prepareExtended(MapOverlayPlacementCoordinator c) {
            extensions++;
            if (unavailable) throw new NoSuchMethodError("optional factory parameters");
            return shapes(1);
        }

        List<MapOverlayPlacementCoordinator.Footprint> prepareFar(MapOverlayPlacementCoordinator c) {
            if (unavailable) throw new NoSuchMethodError("optional factory parameters");
            return shapes(2);
        }

        List<MapOverlayPlacementCoordinator.Footprint> prepareOuter(MapOverlayPlacementCoordinator c) {
            outerMeasurements++;
            if (unavailable) throw new NoSuchMethodError("optional factory parameters");
            return shapes(3);
        }

        List<MapOverlayPlacementCoordinator.Footprint> prepareIntermediate(
                MapOverlayPlacementCoordinator c, int variant) {
            intermediateMeasurements++;
            if (unavailable) throw new NoSuchMethodError("optional factory parameters");
            if (!extra || (variant>=8 && !allowNewLegs)) return java.util.Collections.emptyList();
            if (variant >= 10 && !allowSideReach) return java.util.Collections.emptyList();
            return shapes(variant);
        }

        private List<MapOverlayPlacementCoordinator.Footprint> shapes(int variant) {
            // Measured stock body 136 x 75, corner offset 16, centre height 16 + offset 6.
            List<MapOverlayPlacementCoordinator.Footprint> shapes = new ArrayList<>();
            for (String leg : MapOverlayPlacementCoordinator.placementLegNames()) {
                int corner = variant>=8 ? 16 + 8*(variant-4)
                        : variant >= 4 && variant <= 6 ? 16 + 8 * (variant - 3) : 16;
                int gap = variant>=10 && leg.endsWith("_CENTER") ? 16 * (variant-4) + 6
                        : !leg.endsWith("_CENTER") ? corner
                        : variant < 4 ? 16 * (1 + variant) + 6 : variant == 7 ? 18
                        : variant==8 ? 14 : variant==9 ? 78 : 30 + 16 * (variant - 4);
                if(scaledGaps)gap=Math.round(.75f*gap);
                TurnBalloonLayout l = new TurnBalloonLayout(oversized && variant>=4 ? 150 : width,height,gap,leg);
                shapes.add(new MapOverlayPlacementCoordinator.Footprint(leg,l.width,l.height,
                    l.anchorX(),l.anchorY(),new RectF(l.left,l.top,l.right,l.bottom),variant));
            }
            return shapes;
        }
    }

    private static boolean hud;
    private final MapOverlayPlacementCoordinator c = new MapOverlayPlacementCoordinator(hud);
    private final RecordingMap map = new RecordingMap();
    private final RecordingMap.Window window = new RecordingMap.Window();
    private final PrimaryTurnPlacemark p = new PrimaryTurnPlacemark();
    private final LaneGuidanceAppearance style = new LaneGuidanceAppearance();
    private final Renderer renderer = new Renderer();
    private PrimaryTurnSample sample;
    private boolean light, camera, signal, lanes;

    private HudFactoryPlacement() {
        window.x = 364;
        window.y = 105;
        c.attach(window,728,190);
        c.updateNavigationState(true,true,2,0,55.045,37,0);
        p.setFactory(renderer,false);
        RecordingMap.Pin.immediate = false;
    }

    private void frame(long now) throws Exception {
        frame(now,80);
    }

    private void frame(long now, int meters) throws Exception {
        sample = RecordingMap.nativeInput(sample,meters,now);
        c.beginLayout();
        sample.texture.combined=lanes;
        if (light) c.reserveFixed(MapOverlayPlacementCoordinator.OWNER_ROUTE_TRAFFIC_LIGHTS,
                "pin",55.015,37,32,50,.5f,34f/36f);
        if (camera) c.reserveCentered(MapOverlayPlacementCoordinator.OWNER_CAMERAS,
                "camera",55,37,74,60);
        if (signal) c.reserveExact(MapOverlayPlacementCoordinator.OWNER_TRAFFIC_LIGHTS,
                "display",55,37,new MapOverlayPlacementCoordinator.Footprint("LEFT_CENTER",100,60,0,.5f));
        p.show(map,sample,100,5f,c,style,()->{});
        p.reserve(c);
    }

    private void testClusterTip(int meters) throws Exception {
        lanes=true;
        window.x=960; window.y=106;
        c.attach(window,1920,720);
        float[] legacy={307.2f,115.2f,1612.8f,720f,0,0,0};
        float[] paired={307.2f,115.2f,1612.8f,720f,0,0,0,230.4f,86.4f,1689.6f,720};
        c.setProtectedAreas(legacy,null);
        frame(1000,meters);
        check("anchor_clipped".equals(p.placementReason()));
        check(c.turnGeometry(p.placementReason()).contains("tip_px=960.0,106.0"));
        // Missing side-channel must not relax any hard crop from the 4.0.8 sender.
        frame(1450,meters);
        check(map.pins.isEmpty());
        c.setProtectedAreas(paired,null);
        frame(1500,meters);
        check("waiting_for_stable_room".equals(p.placementReason()));
        frame(1899,meters); check(map.pins.isEmpty());
        frame(1900,meters); check(map.pin!=null && !map.pin.visible);
        RecordingMap.Pin pin=map.pin;
        pin.loaded.onTaskFinished();
        frame(1901,meters); check(pin.visible && p.replacesCard(sample,c));
        check(pin.point.x==55 && pin.point.y==37);
        List<RectF> reservations=RecordingMap.primaryBounds(c);
        check(reservations.size()>=2);
        boolean readableBody=false;
        for(RectF b:reservations)if(b.top+8>=121.2f)readableBody=true;
        check(readableBody);
        // New UI occupies just the leader between the anchor and full-opacity body.
        c.setProtectedAreas(paired,new float[]{958,104,962,110});
        check(!p.replacesCard(sample,c));
        frame(1910,meters); check(!p.replacesCard(sample,c));
        frame(2380,meters); check(!p.replacesCard(sample,c));
        // Keep parent clipping and alpha feather strictly outside the tip.
        float[] cropped=paired.clone();cropped[8]=101;
        c.setProtectedAreas(cropped,null);
        frame(2400,meters); check("anchor_clipped".equals(p.placementReason()));
        float[] feather=paired.clone();feather[6]=101;
        c.setProtectedAreas(feather,null);
        frame(2450,meters); check("anchor_clipped".equals(p.placementReason()));
        float[] invalid=paired.clone();invalid[8]=0;
        c.setProtectedAreas(invalid,null);
        frame(2500,meters); check("anchor_clipped".equals(p.placementReason()));
        c.setProtectedAreas(paired,null);
        window.y=92;
        frame(2600,meters); check("anchor_clipped".equals(p.placementReason()));
        window.y=106;window.x=260;
        frame(2650,meters); check("anchor_clipped".equals(p.placementReason()));
        window.x=960;window.y=106;
        c.setProtectedAreas(new float[11],null);
        frame(2700,meters); check("anchor_clipped".equals(p.placementReason()));
        // Additional pixels are exclusive to the cluster. Test HUD with the same input.
        MapOverlayPlacementCoordinator other=new MapOverlayPlacementCoordinator(true);
        other.attach(window,1920,720);other.setProtectedAreas(paired,null);
        other.updateNavigationState(true,true,2,0,55.045,37,0);other.beginLayout();
        MapOverlayPlacementCoordinator.TurnPlan plan=other.new TurnPlan("primary_turn",55,37,2,0,null,2750);
        check("anchor_clipped".equals(plan.entryFailure(meters,true,renderer.shapes(0))));
    }

    private void testBodyHeight() throws Exception {
        // A 75 px opaque body needs 81 px of headroom after the 6 px margin.
        window.y=80;
        frame(1000);
        check("approach_height".equals(p.placementReason()));
        window.y=85;
        frame(1100);
        check("waiting_for_stable_room".equals(p.placementReason()));
        frame(1499);
        check(map.pins.isEmpty());
        frame(1500);
        check(map.pin != null && !map.pin.visible && renderer.extensions==0);
        RecordingMap.Pin pin=map.pin;
        pin.loaded.onTaskFinished();
        frame(1501);
        check(p.replacesCard(sample,c) && pin.visible);
        check(pin.image.bitmap.getWidth()==158 && pin.image.bitmap.getHeight()==75);
        // The clipped viewport cannot admit a new sign until the body also fits the clip.
        p.clear(map,c);
        c.setProtectedAreas(new float[]{0,6,728,190,0,0,0},null);
        frame(1600);
        check("approach_height".equals(p.placementReason()) && map.pins.isEmpty());
    }

    private void testCrowding(boolean cursor) throws Exception {
        light=!cursor;
        // A fixed light or the 48 px cursor with its guard occupies the stock body slots.
        c.updateNavigationState(true,true,2,0,55.004,37,cursor?48:0);
        c.setProtectedAreas(null,new float[]{400,0,728,190});
        frame(2000);
        check(map.pins.isEmpty() && renderer.extensions==1);
        frame(2400);
        RecordingMap.Pin pin=map.pin;
        check(pin!=null && !pin.visible && pin.style.scale==1f && pin.style.anchor.x==1f);
        check(pin.point.x==55 && pin.point.y==37 && pin.image.bitmap.getWidth()==174);
        pin.loaded.onTaskFinished();
        frame(2450);
        check(pin.visible && p.replacesCard(sample,c));
        RectF r=RecordingMap.primaryBounds(c).get(0);
        // Reservation includes 8 px per side. The body spans x=190..326 exactly.
        check(r.left==182f && r.right==334f && r.top>=0 && r.bottom<=190);
        // Do not jump between variants if the ordinary slot becomes free again.
        c.updateNavigationState(true,true,2,0,55.045,37,0);
        c.setProtectedAreas(null,null);
        light=false;
        frame(2550);
        check(pin.visible && map.pin.image.bitmap.getWidth()==174);
        // Revoke both the old and pending images if all placements become blocked.
        c.setProtectedAreas(null,new float[]{0,0,728,190});
        frame(2600);
        check(!pin.visible && map.pins.isEmpty() && !p.replacesCard(sample,c));
    }

    private void testEdgeOfCursor(boolean blocked) throws Exception {
        // The short right-side body clears the guard by half a pixel. At the
        // next position it would force an immediate withdrawal and upload.
        window.y=85;
        c.updateNavigationState(true,true,2,0,55.062,37,32);
        if (blocked) c.setProtectedAreas(null,new float[]{530,0,728,190});
        frame(2700);
        frame(3100);
        RecordingMap.Pin pin=map.pin;
        check(pin!=null && pin.image.bitmap.getWidth()==(blocked?158:174));
        pin.loaded.onTaskFinished();
        frame(3110);
        check(pin.visible && p.replacesCard(sample,c));
        if (blocked) return;
        window.y=87;
        c.updateNavigationState(true,true,2,0,55.060,37,32);
        frame(3200);
        check(pin.visible && p.replacesCard(sample,c));
    }

    private void testUnavailable() throws Exception {
        renderer.unavailable=true;
        light=true;
        frame(3000);
        frame(3400);
        check(map.pins.isEmpty() && renderer.extensions==2);
        light=false;
        frame(3500);
        frame(3900);
        check(map.pin!=null && !map.pin.visible && map.pin.image.bitmap.getWidth()==158);
    }

    private void testCameraAndDelayedCallback() throws Exception {
        camera=true;
        frame(1000);
        frame(1400);
        RecordingMap.Pin pin=map.pin;
        // The 45 px protected half-width leaves only a 54 px factory leg clear.
        check(pin != null && !pin.visible && pin.image.bitmap.getWidth()==190);
        pin.loaded.onTaskFinished();
        frame(1450);
        check(pin.visible && p.replacesCard(sample,c));
        RecordingMap.Pin pending=map.pin;
        check(pending!=pin && !pending.visible);
        c.setProtectedAreas(null,new float[]{0,0,728,190});
        frame(1500);
        pending.loaded.onTaskFinished();
        frame(1550);
        check(!pin.visible && !pending.visible && map.pins.isEmpty() && !p.replacesCard(sample,c));
    }

    private void testApproachingAppPanel() throws Exception {
        c.setProtectedAreas(null,new float[]{555,0,728,190});
        frame(1000);
        frame(1400);
        RecordingMap.Pin first=map.pin;
        check(first!=null && first.style.anchor.x==0f);
        first.loaded.onTaskFinished();
        frame(1410);
        check(first.visible && p.replacesCard(sample,c));
        window.x=376;
        frame(1610);
        // The right body still fits. 450 ms ahead it would hit the app panel.
        RecordingMap.Pin next=map.pin;
        check(first.visible && !next.visible && p.replacesCard(sample,c));
        // The upper position clears this panel with a smaller shift on both displays.
        // A corner on the right barely fits, then closes on the next frame.
        check(next.style.anchor.x==.5f && next.style.anchor.y==1f);
        next.loaded.onTaskFinished();
        check(p.consumeFollowingReady() && !p.consumeFollowingReady());
        check(first.visible && !next.visible);
        window.x=387;
        frame(1810);
        check(!first.visible && next.visible && p.replacesCard(sample,c));
        window.x=402;
        frame(2010);
        check(next.visible && p.replacesCard(sample,c));
    }

    private void testClosingGapWhileLoading() throws Exception {
        c.setProtectedAreas(null,new float[]{0,0,326,190,0,0,728,26,555,0,728,190});
        frame(1000);
        frame(1400);
        RecordingMap.Pin pending=map.pin;
        check(pending!=null && !pending.visible);
        pending.loaded.onTaskFinished();
        window.x=376;
        frame(1600);
        check(!pending.visible && map.pins.isEmpty() && "approach_moving".equals(p.placementReason()));
        check(p.nextEvidenceExpiryElapsedMs()==1800);
        // The vehicle stops here. Re-evaluate the same fresh sample and the same
        // fixed obstacles, without accepting the stale upload or waiting for GPS.
        for (long t : new long[]{1800,2199,2200}) {
            android.os.SystemClock.now=t;
            p.consumeRoomCheck(t);
            RecordingMap.frame(p,map,c,sample,100,style);
            if(t<2200)check(map.pins.isEmpty() && p.nextEvidenceExpiryElapsedMs()==2200);
        }
        check(map.pin!=null && map.pin!=pending && !map.pin.visible);
        map.pin.loaded.onTaskFinished();
        RecordingMap.frame(p,map,c,sample,100,style);
        check(map.pin.visible && p.replacesCard(sample,c));
    }

    private void testSignalPreference(boolean blocked) throws Exception {
        c.setProtectedAreas(null,new float[]{0,0,326,190,0,0,728,26});
        signal=true;
        frame(2000);
        frame(2400);
        check(map.pins.isEmpty());
        // The light layer now selects its own next placement. It may keep its old
        // slot when a fixed object forbids yielding. No live pin is evicted.
        c.clearOwner(MapOverlayPlacementCoordinator.OWNER_TRAFFIC_LIGHTS);
        if (blocked) c.reserveCentered(MapOverlayPlacementCoordinator.OWNER_CAMERAS,
                "camera",55,36.98,18,18);
        MapOverlayPlacementCoordinator.Placement choice=c.reserve(
                MapOverlayPlacementCoordinator.OWNER_TRAFFIC_LIGHTS,"candidate",55,37,50,24,true,
                2,0,null,java.util.Arrays.asList(
                    new MapOverlayPlacementCoordinator.Footprint("LEFT_CENTER",50,24,0,.5f),
                    new MapOverlayPlacementCoordinator.Footprint("RIGHT_CENTER",30,24,1,.5f)),true);
        check(choice.legName.equals(blocked?"LEFT_CENTER":"RIGHT_CENTER"));
        if (blocked) return;
        frame(2450);
        check(map.pins.isEmpty());
        signal=false;
        frame(2500);
        frame(2899);
        check(map.pins.isEmpty());
        frame(2900);
        check(map.pin!=null && !map.pin.visible);
    }

    private void approach(long now, int meters, int pinOffset) throws Exception {
        sample = RecordingMap.nativeInput(sample,meters,now);
        c.beginLayout();
        // The destination stays on its own geographic point. The synthetic map
        // projection brings it closer to the turn body as the camera rotates.
        c.reserveFixed("destination","destination",54.975,37+pinOffset/1000d,78,116,.5f,.96f);
        p.show(map,sample,100,5f,c,style,()->{});
        p.reserve(c);
        for (RectF body:RecordingMap.primaryBounds(c)) {
            // Both reservations include an 8 px margin. Check the actual body
            // against the destination reservation and the clipped 728 x 190 HUD.
            check(body.left+8 >= 364+pinOffset+47 && body.right-8 <= 707);
            check(body.top+8 >= 21 && body.bottom-8 <= 169);
        }
    }

    private void testNarrowDestinationApproach() throws Exception {
        // Replay the 93 m -> 75 m loss using synthetic coordinates. The other
        // side is occupied by the app; top and bottom do not fit the HUD.
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},
            new float[]{0,0,333,190, 674,59,728,110, 499,0,728,34, 0,133,313,165});
        approach(1000,99,0);
        approach(1399,95,0);
        check(map.pins.isEmpty());
        approach(1400,94,0);
        RecordingMap.Pin first=map.pin;
        check(first!=null && !first.visible && first.image.bitmap.getWidth()==190);
        first.loaded.onTaskFinished();
        approach(1600,93,0);
        check(first.visible && renderer.outerMeasurements==0);
        approach(1800,91,3);
        RecordingMap.Pin outer=map.pin;
        check(first.visible && outer!=first && !outer.visible && outer.image.bitmap.getWidth()==206);
        check(first.point.x==outer.point.x && first.point.y==outer.point.y);
        outer.loaded.onTaskFinished();
        RecordingMap.Pin.expectedReplacement=outer;
        approach(2000,90,6);
        RecordingMap.Pin.expectedReplacement=null;
        check(!first.visible && outer.visible && p.replacesCard(sample,c));
        approach(2200,88,9);
        check(outer.visible && p.replacesCard(sample,c));
        for(int index=1;index<=9;index++){
            map.pin.loaded.onTaskFinished();
            approach(2200+index*200,88-index*13/9,9+index);
            check(p.replacesCard(sample,c) && map.pins.stream().filter(pin->pin.visible).count()==1);
        }
        // Even a fourth length is optional. If the final slot actually
        // closes, remove it; do not let a late texture resurrect the turn.
        RecordingMap.Pin delayed=map.pin;
        approach(4200,73,28);
        delayed.loaded.onTaskFinished();
        check(map.pins.isEmpty() && !p.replacesCard(sample,c));
        approach(4300,19,0);
        check(map.pins.isEmpty() && "late_entry".equals(p.placementReason()));
    }

    private void testIntermediateSlot(int variant, boolean oversized) throws Exception {
        // A 136 px body has 5 px to spare on both sides. Adjacent standard
        // lengths are 8 px away and both conflict, despite a usable gap.
        int gap=30 + 16*(variant-4), left=364+gap;
        renderer.oversized=oversized;
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},
                new float[]{0,0,left-5,190,left+141,0,728,190});
        frame(1000);
        frame(1399);
        check(map.pins.isEmpty());
        frame(1400);
        check(renderer.intermediateMeasurements>0);
        if (oversized) {
            check(map.pins.isEmpty());
            return;
        }
        RecordingMap.Pin candidate=map.pin;
        check(candidate!=null && !candidate.visible && candidate.image.bitmap.getWidth()==136+gap);
        candidate.loaded.onTaskFinished();
        frame(1600);
        check(candidate.visible && p.replacesCard(sample,c));
        check(candidate.point.x==55 && candidate.point.y==37 && candidate.style.scale==1f);
        for (RectF body:RecordingMap.primaryBounds(c))
            check(body.left+8==left && body.right-8==left+136);
        c.setProtectedAreas(null,new float[]{0,0,728,190});
        frame(1800);
        check(!candidate.visible && map.pins.isEmpty());
    }

    private void testMovingEdge(boolean completed, boolean blocked) throws Exception {
        // A panel expands to the right, with its left/top unchanged. Move
        // before the collision, preserving the same turn and native scale.
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},new float[]{0,0,377,190});
        frame(1000);
        frame(1400);
        RecordingMap.Pin first=map.pin;
        first.loaded.onTaskFinished();
        frame(1600);
        check(first.visible && first.image.bitmap.getWidth()==158);
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},new float[]{0,0,381,190});
        frame(1800,79);
        RecordingMap.Pin next=map.pin;
        check(first.visible && next!=first && !next.visible && next.image.bitmap.getWidth()==174);
        if (completed) next.loaded.onTaskFinished();
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},
            new float[]{0,0,blocked?405:387,190});
        if (completed && !blocked) RecordingMap.Pin.expectedReplacement=next;
        frame(2000,74);
        RecordingMap.Pin.expectedReplacement=null;
        check(!first.visible);
        if (completed && !blocked) {
            check(next.visible && p.replacesCard(sample,c));
            check(!p.transitionState(sample).contains("image_conflict"));
        } else {
            check(!next.visible && !p.replacesCard(sample,c));
        }
    }

    // Use the logged HUD clip and rejection counts. The log has no per-object
    // rectangles, so these coordinates are synthetic, not a reconstructed frame.
    private void testLightAtTurn(boolean alternatives) throws Exception {
        renderer.extra = alternatives;
        window.y=133;
        light=true;
        lanes=true;
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},null);
        frame(1000,88);
        frame(1399,82);
        check(map.pins.isEmpty());
        frame(1400,80);
        if (!alternatives) {
            check(map.pins.isEmpty() && p.placementReason().equals(
                    "body_clipped:17;occupied:3;owner:route_traffic_lights"));
            return;
        }
        RecordingMap.Pin pin=map.pin;
        check(pin!=null && !pin.visible);
        pin.loaded.onTaskFinished();
        frame(1600,75);
        check(pin.visible && p.replacesCard(sample,c));
        check(pin.point.x==55 && pin.point.y==37 && pin.style.scale==1f);
        check(p.transitionState(sample).contains("leg_variant=4"));
        for(RectF r:RecordingMap.primaryBounds(c)) {
            // 32px route light plus 8px guard either side. Body stays above it
            // and to the side, without changing any lane glyph or anchor.
            check(r.left+8>=388 || r.right-8<=340);
            check(r.top+8>=21 && r.bottom-8<=169);
            check(r.right-r.left==136+16 && r.bottom-r.top==75+16);
        }
        light=false;
        frame(1800,57);
        check(p.replacesCard(sample,c) && p.transitionState(sample).contains("leg_variant=4"));
        // A real conflict at the next complete pass still wins over GPU readiness.
        RecordingMap.Pin pending=map.pin;
        pending.loaded.onTaskFinished();
        c.setProtectedAreas(null,new float[]{0,0,728,190});
        frame(2000,32);
        check(!pending.visible && map.pins.isEmpty());
        c.setProtectedAreas(null,null);
        frame(2400,17);
        check(map.pins.isEmpty() && "late_entry".equals(p.placementReason()));
    }

    private void laneFrame(long now, int meters, int panel, int cameraOffset) throws Exception {
        sample=RecordingMap.nativeInput(sample,meters,now);
        sample.texture.combined=true;
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},
                new float[]{0,0,375,190,375,0,728,90,panel,0,728,190});
        c.beginLayout();
        if (cameraOffset!=0)
            c.reserveCentered(MapOverlayPlacementCoordinator.OWNER_CAMERAS,"speed",
                    55,37+cameraOffset/1000d,44,44);
        p.show(map,sample,100,5f,c,style,()->{});
        p.reserve(c);
        for(RectF r:RecordingMap.primaryBounds(c)) {
            check(r.left+8>=375 && r.top+8>=90 && r.bottom-8<=169 && r.right-8<=panel);
            check(r.right-r.left==136+16 && r.bottom-r.top==72+16);
            if (cameraOffset!=0)
                check(r.right-8<=364+cameraOffset-30 || r.left+8>=364+cameraOffset+30);
        }
    }

    private void testTightPanel(boolean alternatives) throws Exception {
        renderer.extra=alternatives;
        renderer.height=72;
        window.y=132;
        if (!alternatives) {
            laneFrame(1000,145,520,0);
            check(map.pins.isEmpty() && p.placementReason().equals(
                    "body_clipped:8;occupied:12;owner:app_overlay"));
            laneFrame(1400,70,728,186);
            check(map.pins.isEmpty() && p.placementReason().contains("occupied:12"));
            laneFrame(1600,69,728,0);
            check("waiting_for_stable_room".equals(p.placementReason()));
            return;
        }
        laneFrame(1000,156,595,30);
        laneFrame(1400,155,595,30);
        RecordingMap.Pin first=map.pin;
        first.loaded.onTaskFinished();
        laneFrame(1600,153,595,30);
        check(first.visible && p.transitionState(sample).contains("leg_variant=3"));
        // The original side becomes unsafe and the stock centre still fits.
        laneFrame(1800,152,572,0);
        RecordingMap.Pin normal=map.pin;
        check(first.visible && !normal.visible && normal.image.bitmap.getWidth()==158);
        normal.loaded.onTaskFinished();
        RecordingMap.Pin.expectedReplacement=normal;
        laneFrame(2000,150,558,0);
        RecordingMap.Pin.expectedReplacement=null;
        check(!first.visible && normal.visible);
        // As the panel approaches, the shorter native leg fits for longer.
        laneFrame(2200,147,546,0);
        RecordingMap.Pin compact=map.pin;
        check(normal.visible && compact!=normal && !compact.visible && compact.image.bitmap.getWidth()==154);
        compact.loaded.onTaskFinished();
        RecordingMap.Pin.expectedReplacement=compact;
        laneFrame(2400,145,538,0);
        RecordingMap.Pin.expectedReplacement=null;
        check(!normal.visible && compact.visible && p.replacesCard(sample,c));
        check(compact.point.x==55 && compact.point.y==37 && compact.style.scale==1f);
        long now=2400;
        for(int edge:new int[]{533,529,526,524,523,522,521,520,728}) {
            map.pin.loaded.onTaskFinished();
            now+=200;
            laneFrame(now,edge==728?70:123,edge,edge==728?186:0);
            check(p.replacesCard(sample,c) && p.transitionState(sample).contains("leg_variant=7"));
            check(map.pins.size()<=2 && map.pins.stream().filter(pin->pin.visible).count()==1);
        }
        RecordingMap.Pin pending=map.pin;
        laneFrame(now+200,69,517,0);
        pending.loaded.onTaskFinished();
        check(map.pins.isEmpty() && !p.replacesCard(sample,c));
    }

    private void eveningFrame(long now, int meters, int left, int right, boolean pin) throws Exception {
        sample=RecordingMap.nativeInput(sample,meters,now);
        sample.texture.combined=true;
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},new float[]{
            0,0,left,190,375,0,728,90,right,0,728,190, 0,0,35,35, 35,0,80,30,
            80,0,100,30,0,42,95,71,0,71,85,120,0,120,90,160,596,50,665,80,665,50,705,70});
        c.beginLayout();
        if(pin)c.reserveCentered("destination","opaque-id",55,37.035,64,54);
        p.show(map,sample,100,5f,c,style,()->{});
        p.reserve(c);
    }

    private void testEvening(boolean allow, boolean destination) throws Exception {
        // Synthetic positions: the trip retained only 4 of 11 occupied HUD rectangles.
        // The stock 136x72 body fits either a 14px connector or a 78px one.
        window.y=132;renderer.height=72;renderer.allowNewLegs=allow;
        int right=destination?580:516;
        eveningFrame(1000,136,375,right,destination);
        eveningFrame(1399,134,375,right,destination);
        check(map.pins.isEmpty());
        eveningFrame(1400,133,375,right,destination);
        if(!allow) {
            check(map.pins.isEmpty() && p.placementReason().contains("occupied:"));
            String d=c.rejectedTurnGeometry();
            check(d.contains("turn_px=364.0,132.0") && d.split("app:",-1).length==12);
            check(!d.contains("opaque-id") && d.contains("destination:")==destination);
            return;
        }
        RecordingMap.Pin candidate=map.pin;
        check(candidate!=null && !candidate.visible);
        candidate.loaded.onTaskFinished();
        eveningFrame(1600,129,375,right,destination);
        check(candidate.visible && p.replacesCard(sample,c));
        check(candidate.point.x==55 && candidate.point.y==37 && candidate.style.scale==1f);
        check(p.transitionState(sample).contains("leg_variant="+(destination?9:8)));
        for(RectF r: RecordingMap.primaryBounds(c)){
            check(r.left+8>=(destination?439:375) && r.right-8<=right);
            check(r.top+8>=90 && r.bottom-8<=169);
        }
        eveningFrame(1800,124,375,500,destination);
        check(!candidate.visible && map.pins.isEmpty());
    }

    // 17 Dec, 08:23. Only screen geometry was recorded. The factory body is a
    // measured fixture, not a claim about the unknown scale or the road trace.
    private void morningFrame(long at, int m, boolean retained) throws Exception {
        android.os.SystemClock.now = at;
        renderer.allowNewLegs=true;
        renderer.height=72;
        sample=RecordingMap.nativeInput(sample,m,at);
        sample.texture.combined=true;
        window.x=m==145?364.76645f:m==121?364.7822f:358.78235f;
        window.y=m==145?111.268f:m==121?116.3786f:128.54114f;
        float[] app={673.4f,58.9f,728,110.2f, 0,0,101.92f,38, 498.68002f,0,728,34.2f,
                0,133,313.04f,165.3f, 0,157.7f,276.64f,186.2f, 0,108.299995f,112.840004f,138.7f,
                2.2800064f,41.800003f,66.88f,106.399994f, 91,0,265,68.5f, 91,0,265,68.5f,
                98,7,258,61.5f, 417,0,455,38};
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},
                m==121?app:java.util.Arrays.copyOf(app,40));
        c.beginLayout();
        obstacle("cursor",344,124.399994f,40,40);
        if(m==145){
            obstacle("cameras",400.49796f,45.359657f,44,44);
            obstacle("destination",498.39825f,-65.368f,56,74);
            obstacle("route_events",457.7491f,3.7559776f,37,40);
            if(retained) {
                obstacle("traffic_lights",315.4967f,59.36022f,123,83);
                obstacle("traffic_lights",477.82776f,17.464983f,123,83);
            }
        }else if(m==121) {
            obstacle("cameras",401.11667f,49.4937f,44,44);
            obstacle("destination",499.80402f,-62.558582f,56,74);
            obstacle("route_events",458.83527f,7.25177f,37,40);
            if(retained) {
                obstacle("traffic_lights",407.11548f,63.494286f,123,83);
                obstacle("traffic_lights",367.11548f,63.494286f,112,102);
                obstacle("traffic_lights",479.04724f,20.764595f,110,83);
                obstacle("traffic_lights",479.04724f,20.764595f,110,83);
            }
        }else{
            obstacle("cameras",378.61243f,49.157135f,44,44);
            obstacle("destination",445.28165f,-78.34183f,56,74);
            obstacle("route_events",421.93692f,-2.2617874f,37,40);
            if(retained){
                obstacle("traffic_lights",384.61142f,63.15796f,123,83);
                obstacle("traffic_lights",437.03082f,8.698414f,110,83);
            }
        }
        p.show(map,sample,100,5f,c,style,()->{});
        p.reserve(c);
    }

    private void obstacle(String owner,float x,float y,int w,int h) {
        // Log coordinates already include an 8 px guard on each edge.
        c.reserveExact(owner,"test"+x+":"+y,55+(y+8-window.y)/1000d,37+(x+8-window.x)/1000d,
                new MapOverlayPlacementCoordinator.Footprint("FIXED",w-16,h-16,0,0));
    }

    // Last approach to an exit. A camera prevents the short lateral leg,
    // and the central slot would conceal the continuation of the route.
    private void farSignalFrame(long now, boolean blocked) throws Exception {
        sample=RecordingMap.nativeInput(sample,56,now);
        sample.texture.combined=true;
        sample.turn.routeSegmentIndex=4;
        sample.turn.routeSegmentPosition=0;
        c.beginLayout();
        obstacle("cursor",344,124,40,40);
        obstacle("cameras",401,61,44,44);
        obstacle("route_events",459,16,37,40);
        if(now<1000) {
            obstacle("traffic_lights",409,75,96,66);
            obstacle("traffic_lights",482,29,86,66);
        } else {
            obstacle("traffic_lights",272,38,96,66);
            obstacle("traffic_lights",585,60,86,66);
        }
        if (blocked) obstacle("cameras",397,116,30,30);
        p.show(map,sample,75,5f,c,style,()->{});
        p.reserve(c);
    }

    private void farSignalPass(boolean blocked) throws Exception {
        window.x=363; window.y=131;
        renderer.scaledGaps=renderer.allowNewLegs=renderer.allowSideReach=true;
        renderer.width=112; renderer.height=62;
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},
                new float[]{0,133,313,165,91,0,271,75,499,0,728,34,673,59,728,110});
        List<Vertex> points=new ArrayList<>();
        for(int y:new int[]{147,145,143,133,131,129,128,127,126,124})
            points.add(new Vertex(55+(y-131)/1000d,37));
        points.add(new Vertex(55-131/1000d,37));
        c.updateRoute(1,new Route(new Geometry(points)));
        farSignalFrame(100,false);
        farSignalFrame(550,false);
        check(map.pins.isEmpty() && c.rejectedTurnGeometry().contains("light_request=true"));
        farSignalFrame(1000,false);
        farSignalFrame(1399,false);
        check(map.pins.isEmpty());
        farSignalFrame(1400,false);
        RecordingMap.Pin first=map.pin;
        check(first!=null && !first.visible);
        first.loaded.onTaskFinished();
        farSignalFrame(1420,blocked);
        check(first.visible!=blocked);
        if(!blocked) {
            check(p.replacesCard(sample,c));
            check(p.transitionState(sample).contains("leg=LEFT_CENTER"));
            check(!p.transitionState(sample).contains("side_mask_x=0"));
        }
    }

    private void testMorning(int m, boolean extended) throws Exception {
        renderer.allowSideReach=extended;
        morningFrame(1000,m,true);
        morningFrame(1500,m,true);
        check(map.pins.isEmpty());
        String reason=c.rejectedTurnGeometry();
        if (extended) {
            check(reason.contains("body_px=136.0,72.0"));
            check(reason.contains("light_request=true"));
        }
        // Subsequent frames are counterfactual. A request can fail. A final
        // pass with a live or pending signal must still veto the actual body.
        morningFrame(1700,m,false);
        morningFrame(2099,m,false);
        check(map.pins.isEmpty());
        morningFrame(2100,m,false);
        if (!extended && m!=69) {
            check(map.pins.isEmpty());
            return;
        }
        RecordingMap.Pin candidate=map.pin;
        check(candidate!=null && !candidate.visible);
        candidate.loaded.onTaskFinished();
        morningFrame(2300,m,false);
        check(candidate.visible && p.replacesCard(sample,c));
        check(candidate.point.x==55 && candidate.point.y==37 && candidate.style.scale==1f);
        check(candidate.image.bitmap.getHeight()==72);
        if (m!=69) check(candidate.image.bitmap.getWidth()==238);
        morningFrame(2500,m,true);
        check(map.pins.isEmpty() && !candidate.visible);
    }

    private void testNewCloseTurn() throws Exception {
        sample=RecordingMap.nativeInput(null,19,950);
        p.withdrawInvalid(map,sample,c);
        frame(1000,19);
        frame(1399,15);
        check(map.pins.isEmpty());
        // A slot on the opposite side must earn its own 400 ms.
        c.setProtectedAreas(null,new float[]{365,0,728,190});
        frame(1400,15);
        frame(1799,11);
        check(map.pins.isEmpty());
        frame(1800,10);
        RecordingMap.Pin pin=map.pin;
        check(pin!=null && !pin.visible);
        pin.loaded.onTaskFinished();
        check(!pin.visible && p.consumeFollowingReady() && !p.consumeFollowingReady());
        frame(1810,10);
        check(pin.visible && p.replacesCard(sample,c));
        p.clear(map,c,"source_changed");
        sample=null;
        frame(1900,14);
        frame(2400,12);
        check(map.pins.isEmpty() && "late_entry".equals(p.placementReason()));
    }

    private void testBeforeThrottledLayout() throws Exception {
        sample=RecordingMap.nativeInput(null,21,950);
        p.withdrawInvalid(map,sample,c);
        frame(1000,19);
        frame(1400,13);
        check(map.pins.isEmpty() && "late_entry".equals(p.placementReason()));
    }

    private void testCrossingEntry(boolean readyBeforeCrossing) throws Exception {
        // Count the first measured position, never the first unprojected receipt.
        int start=readyBeforeCrossing?22:20;
        sample=RecordingMap.nativeInput(null,start,950);
        p.withdrawInvalid(map,sample,c);
        frame(1000,start);
        frame(1200,start-1);
        frame(1399,start-2);
        check(map.pins.isEmpty());
        frame(1400,start-2);
        if(!hud && !readyBeforeCrossing) {
            check(map.pins.isEmpty() && "late_entry".equals(p.placementReason()));
            return;
        }
        RecordingMap.Pin pin=map.pin;
        check(pin!=null && !pin.visible);
        pin.loaded.onTaskFinished();
        check(!pin.visible);
        if(!readyBeforeCrossing)
            check(p.consumeFollowingReady() && !p.consumeFollowingReady());
        frame(1450,17);
        if(!hud) {
            check(!pin.visible && map.pins.isEmpty());
            return;
        }
        check(pin.visible && p.replacesCard(sample,c));
        c.setProtectedAreas(null,new float[]{0,0,728,190});
        frame(1500,16);
        check(!pin.visible && map.pins.isEmpty());
        c.setProtectedAreas(null,null);
        frame(1600,15);
        frame(2000,12);
        check(map.pins.isEmpty() && "late_entry".equals(p.placementReason()));
    }

    private void testInterruptedEntry(String mode) throws Exception {
        if(mode.equals("blockedFirst")) c.setProtectedAreas(null,new float[]{0,0,728,190});
        frame(1000,21);
        c.setProtectedAreas(null,null);
        frame(1200,20);
        frame(1400,20);
        RecordingMap.Pin old=map.pin;
        if(mode.equals("blockedFirst")) check(old==null);
        else check(old!=null && !old.visible);
        if(mode.equals("lost")) p.withdrawInvalid(map,null,c);
        if(mode.equals("blocked")) c.setProtectedAreas(null,new float[]{0,0,728,190});
        if(mode.equals("structure")) lanes=true;
        if(mode.equals("transient")) {
            PrimaryTurnSample other=RecordingMap.nativeInput(sample,19,1410);
            other.texture.combined=true;
            p.withdrawInvalid(map,other,c);
        }
        if(old!=null) old.loaded.onTaskFinished();
        long at=mode.equals("expired")?2900:1450;
        frame(at,mode.equals("below")?9:18);
        check((old==null || !old.visible) && map.pins.isEmpty());
        c.setProtectedAreas(null,null);
        lanes=false;
        frame(at+100,15);
        frame(at+550,10);
        check(map.pins.isEmpty() && "late_entry".equals(p.placementReason()));
    }

    private void testUninterruptedSlotChange(boolean beforeBoundary) throws Exception {
        frame(1000,24);
        frame(1200,22);
        float[] wall={365,0,728,190};
        if(beforeBoundary) {
            c.setProtectedAreas(null,wall);
            frame(1350,21);
        }
        // The regular 20+ m gate still permits an upload at 400 ms.
        frame(1400,20);
        RecordingMap.Pin pending=map.pin;
        check(pending!=null && !pending.visible);
        pending.loaded.onTaskFinished();
        if(!beforeBoundary) c.setProtectedAreas(null,wall);
        frame(1450,19);
        check(!pending.visible && map.pins.isEmpty());
        long due=(beforeBoundary?1350:1450)+400;
        frame(due-1,14);
        check(map.pins.isEmpty() && "waiting_for_stable_room".equals(p.placementReason()));
        frame(due,13);
        RecordingMap.Pin replacement=map.pin;
        check(replacement!=null && !replacement.visible && replacement!=pending);
        replacement.loaded.onTaskFinished();
        frame(due+10,12);
        check(!pending.visible && replacement.visible && p.replacesCard(sample,c));
    }

    private void testExpiredReceiptBeforeFirstLayout() throws Exception {
        // A stale receipt must not survive merely because the HUD was throttled.
        sample=RecordingMap.nativeInput(null,21,1000);
        p.withdrawInvalid(map,sample,c);
        long at=1000+PrimaryTurnSample.FRESH_MS;
        frame(at,20);
        frame(at+200,18);
        frame(at+400,16);
        check(map.pins.isEmpty() && "late_entry".equals(p.placementReason()));
    }

    private void testCloseDeadline() throws Exception {
        frame(1000,17);
        frame(1400,10);
        RecordingMap.Pin pin=map.pin;
        check(pin!=null && !pin.visible);
        pin.loaded.onTaskFinished();
        frame(1410,9);
        check(!pin.visible && map.pins.isEmpty() && "late_entry".equals(p.placementReason()));
        frame(1600,11);
        frame(2100,10);
        check(map.pins.isEmpty());
    }

    // Four logged projections for turn 373. The second size is an estimate
    // for 95/90, not a claim about the scale or route geometry in the car.
    private void testDestinationGap(int index, boolean larger) throws Exception {
        float[][] snapshots = {
            {371.26263f,114.19569f,275.3073f,25.657211f,840.3588f,-135.36145f,448.5672f,101.15433f},
            {363.6544f,114.81484f,260.72488f,38.385414f,699.8666f,-170.04771f,439.94434f,84.43356f},
            {363.6536f,115.27167f,260.64896f,38.81627f,700.02313f,-169.96397f,440.04184f,84.89374f},
            {363.65216f,116.10918f,260.50977f,39.606087f,700.30963f,-169.81073f,440.22058f,85.7374f}
        };
        renderer.width=larger?114:108;
        renderer.height=larger?61:58;
        renderer.allowSideReach=renderer.allowNewLegs=true;
        float[] s=snapshots[index];
        window.x=s[0];window.y=s[1];
        float[] app={673.4f,58.9f,728,110.2f, 0,0,101.92f,38, 498.68002f,0,728,34.2f,
                0,133,313.04f,165.3f, 0,157.7f,276.64f,186.2f, 0,108.299995f,112.840004f,138.7f,
                2.2800064f,41.800003f,66.88f,106.399994f, 91,0,236,68.5f, 91,0,236,68.5f,
                98,7,229,61.5f};
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},app);
        for(int at:new int[]{1000,1400,1410}){
            sample=RecordingMap.nativeInput(sample,100,at);
            sample.texture.combined=true;
            c.beginLayout();
            obstacle("cursor",344,124.399994f,40,40);
            obstacle("destination",s[2],s[3],56,74);
            obstacle("route_events",s[4],s[5],37,40);
            obstacle("route_events",s[6],s[7],37,40);
            p.show(map,sample,95,5f,c,style,()->{});
            p.reserve(c);
            if(at==1000)check(map.pins.isEmpty());
            if(at==1400){
                check(map.pin!=null && !map.pin.visible);
                map.pin.loaded.onTaskFinished();
            }
        }
        check(p.replacesCard(sample,c));
        if(index==0)return; // A native corner still clears the first event.
        check(p.transitionState(sample).contains("leg_variant=12"));
        List<RectF> bounds=RecordingMap.primaryBounds(c);
        RectF body=bounds.get(bounds.size()-1);
        check(Math.abs(body.right-body.left-16-renderer.width)<.01f);
        check(Math.abs(body.bottom-body.top-16-renderer.height)<.01f);
        check(Math.abs(body.bottom-8+31-s[1])<.01f && body.bottom-8<=s[7]);
        check(body.top+8>=21 && body.right-8<=498.681f);
        // A new fixed panel touching only the stem still withdraws the image.
        c.setProtectedAreas(null,new float[]{s[0]+2,s[1]-15,s[0]+5,s[1]-12});
        check(!p.replacesCard(sample,c));
    }

    // Evening 3.9.9 projections. The source supplies guarded rectangles;
    // obstacle() removes the 8 px padding before reserveExact adds it back.
    private void eveningMaskFrame(int i,int dw,int dh,int at,String veto) throws Exception {
        eveningMaskFrame(i,0,dw,dh,at,veto);
    }

    private int lastEveningDistance = -1;

    private void eveningMaskFrame(int i,float fraction,int dw,int dh,int at,String veto) throws Exception {
        float[][] samples={
            {363.6466f,119.322f,259.9758f,42.63521f,701.4031f,-169.22586f,440.9063f,88.973946f},
            {363.6387f,123.901054f,259.21527f,46.950226f,702.9459f,-168.40062f,441.88367f,93.587105f},
            {363.39053f,129.09985f,257.23407f,53.9665f,686.1421f,-171.5603f,442.1865f,96.08609f}};
        float[] s=samples[i];
        if(fraction>0)for(int k=0;k<s.length;k++)
            s[k]+=fraction*(samples[i+1][k]-s[k]);
        renderer.width=(i==2 || i==1 && fraction>=.5f?103:116)+dw; renderer.height=62+dh;
        renderer.allowSideReach=renderer.allowNewLegs=true;
        window.x=s[0];window.y=s[1];
        float[] panels={673.4f,58.9f,728,110.2f, 0,0,101.92f,38, 498.68002f,0,728,34.2f,
                0,133,313.04f,165.3f, 0,157.7f,276.64f,186.2f, 0,108.299995f,112.840004f,138.7f,
                2.2800064f,41.800003f,66.88f,106.399994f,91,0,236,68.5f,91,0,236,68.5f,
                98,7,229,61.5f,265.72f,0,303.72f,38};
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},panels);
        if(veto.equals("road"))
            c.updateRoute(10,new Route(new Geometry(List.of(new Vertex(55,37),new Vertex(54.93,37.06)))));
        int metres=Math.round(109-20*(i+fraction));
        PrimaryTurnSample old=sample;
        sample=RecordingMap.nativeInput(sample,metres,at);
        if(old!=null && metres==lastEveningDistance)sample.texture=old.texture;
        lastEveningDistance=metres;
        sample.texture.combined=true;
        c.beginLayout();
        obstacle("cursor",344,veto.equals("cursor")?120:124.399994f,40,40);
        obstacle("destination",s[2],s[3],56,74);
        obstacle("route_events",s[4],s[5],37,40);
        obstacle("route_events",s[6],s[7],37,40);
        if(veto.equals("stem"))obstacle("cameras",357,99,18,18);
        if(veto.equals("overlap"))obstacle("cameras",354,125,18,18);
        p.show(map,sample,75,5f,c,style,()->{});
        p.reserve(c);
    }

    // Interpolate three field snapshots with a 600 ms initial hold. Upload
    // completion only arms publication for the next checked placement pass.
    private void testEveningMotion(int delay) throws Exception {
        RecordingMap.Pin pending=null;
        int deadline=0,visible=0,measured=0;
        for(int tick=0;tick<64;tick++){
            int elapsed=tick<=6?tick*100:tick<=60?600+(tick-6)*50:3349+(tick-61)*100;
            int dt=Math.max(0,elapsed-600);
            int i=dt<=227?0:1;
            float progress=i==0?dt/227f:Math.min(1,(dt-227)/2522f);
            if(pending!=null && elapsed>=deadline){
                pending.loaded.onTaskFinished();
                pending=null;
            }
            eveningMaskFrame(i,progress,0,0,elapsed+1000,"");
            if(map.pin!=null && !map.pin.visible && pending!=map.pin){
                pending=map.pin;
                deadline=elapsed+delay;
            }
            if(elapsed<600)continue;
            int count=0;
            for(RecordingMap.Pin pin:map.pins)if(pin.visible)count++;
            check(count<=1);
            for(RectF box:RecordingMap.primaryBounds(c))
                check(box.bottom<=124.4f);
            visible+=count;
            measured++;
        }
        check(measured==58 && visible>=(delay<=150?58:39));
    }

    private void testEveningMask(int index,int dw,int dh,String veto) throws Exception {
        for(int t:new int[]{1000,1399,1400}){
            eveningMaskFrame(index,dw,dh,t,"");
            if(t<1400 || !hud)check(map.pins.isEmpty());
        }
        if(!hud)return;
        RecordingMap.Pin queued=map.pin;
        check(queued!=null && !queued.visible);
        queued.loaded.onTaskFinished();
        eveningMaskFrame(index,dw,dh,1410,veto);
        if(!veto.isEmpty()){
            check(!queued.visible && !p.replacesCard(sample,c));
            return;
        }
        check(queued.visible && p.replacesCard(sample,c));
        check(p.transitionState(sample).contains("leg_variant=65;"));
        if(index==2)check(p.transitionState(sample).contains("tail_mask_rows=6;"));
        check(queued.point.x==55d && queued.point.y==37d);
        var bounds=RecordingMap.primaryBounds(c);
        check(bounds.size()>=2 && bounds.get(0).bottom<=124.4f);
        RectF body=bounds.get(1);
        check(Math.abs(body.right-body.left-16-renderer.width)<.01f);
        check(Math.abs(body.bottom-body.top-16-renderer.height)<.01f);
        eveningMaskFrame(index,dw,dh,1550,"road");
        check(!p.replacesCard(sample,c) && !queued.visible);
        String d=c.rejectedTurnGeometry();
        check(d.contains("slot_veto=") && d.contains("local_route_px=") && d.contains("R"));
    }

    // 4.0.1 before a roundabout. Only projected rectangles, no route identifiers.
    private void junction(int i,int dw,int now,String event) throws Exception {
        float[][] frames={
            {356.5027f,126.52496f,341.69678f,-59.685528f,-775.60077f,461.2717f,318.95563f,74.88667f,
             322.02188f,81.551605f,318.5581f,78.135666f,303.88733f,57.355194f,333.58536f,38.755672f,337.55377f,-14.16988f},
            {357.74103f,127.07878f,351.65335f,-58.816525f,-674.8142f,372.63986f,321.65112f,74.502716f,
             324.59833f,81.24153f,321.39542f,77.66293f,307.9832f,56.159485f,338.82596f,38.906048f,346.5444f,-13.896944f},
            {363.0581f,138.04582f,412.6458f,-41.42601f,-287.93195f,76.070045f,337.10434f,80.54401f,
             339.23593f,87.67036f,337.81815f,83.237144f,332.84232f,57.970993f,369.67764f,49.782017f,401.29382f,-.73251534f}};
        float[] s=frames[i];
        window.x=s[0];window.y=s[1];
        if(event.equals("approach"))window.y=136.6f;
        if(event.equals("edge"))window.y=137.4231f;
        renderer.width=(i==2?91:73)+dw; renderer.height=i==2?63:90;
        renderer.allowSideReach=renderer.allowNewLegs=true;
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},
            new float[]{673.4f,58.899998f,728,110.2f,0,0,101.920006f,38,498.68002f,0,728,34.2f,
            0,133,313.04f,165.3f,0,157.7f,276.64f,186.2f,0,108.299995f,112.840004f,138.7f,
            2.2800064f,41.800003f,66.88f,106.399994f,91,0,245,85.5f,91,0,245,85.5f,98,7,238,78.5f});
        int[][] local={{360,131,359,130,358,129,357,127,357,127,356,126,355,125,355,125,354,124,353,123},
                {361,131,360,130,359,129,358,128,358,127,358,127,357,126,357,126,356,124,355,123},
                {364,143,364,142,364,141,363,139,363,138,363,138,363,136,363,136,362,135,362,134}};
        List<Vertex> route=new ArrayList<>();
        for(int k=0;k<local[i].length;k+=2)
            route.add(new Vertex(55+(local[i][k+1]-window.y)/1000d,37+(local[i][k]-window.x)/1000d));
        if(event.equals("road"))
            c.updateRoute(10,new Route(new Geometry(List.of(new Vertex(55,37),new Vertex(54.98,37.15)))));
        else c.updateRoute(11+i,new Route(new Geometry(route)));
        c.beginLayout();
        obstacle("cursor",event.equals("cursor")?356:344,124.399994f,40,40);
        obstacle("destination",s[2],s[3],56,74);
        for(int k=4;k<8;k+=2)obstacle("route_events",s[k],s[k+1],37,40);
        for(int k=8;k<12;k+=2)obstacle("speed_bumps",s[k],s[k+1],34,37);
        for(int k=12;k<18;k+=2)obstacle("route_traffic_lights",s[k],s[k+1],31,41);
        if(event.equals("tip"))obstacle("cameras",window.x-9,window.y-9,18,18);
        if(event.equals("stem"))obstacle("traffic_lights",388,window.y-11,18,18);
        if(event.equals("body"))obstacle("route_traffic_lights",450,window.y-11,31,41);
        int m=event.equals("late")?17:new int[]{82,77,28}[i];
        PrimaryTurnSample prev=sample;
        sample=RecordingMap.nativeInput(prev,m,now);
        if(prev!=null && ((FactoryTurnArtwork)prev.texture.provider).meters==m)sample.texture=prev.texture;
        sample.texture.combined=!event.equals("plain");
        p.show(map,sample,75,5f,c,style,()->{});
        p.reserve(c);
    }

    private void testJunction(int i,int dw,String veto) throws Exception {
        for(int now:new int[]{1000,1399,1400}) {
            junction(i,dw,now,veto.equals("plain")?veto:"");
            if(now<1400 || !hud || veto.equals("plain"))check(map.pins.isEmpty());
        }
        if(!hud || veto.equals("plain"))return;
        RecordingMap.Pin pin=map.pin;
        check(pin!=null && !pin.visible);
        pin.loaded.onTaskFinished();
        junction(i,dw,1590,veto);
        if(!veto.isEmpty()){
            check(!pin.visible && !p.replacesCard(sample,c));
            return;
        }
        check(pin.visible && p.replacesCard(sample,c));
        check(pin.point.x==55 && pin.point.y==37 && pin.style.scale==1f);
        check(p.transitionState(sample).contains("leg_variant=68;"));
        List<RectF> boxes=RecordingMap.primaryBounds(c);
        RectF arm=boxes.get(0), body=boxes.get(1);
        check(arm.left>=384 && arm.right-arm.left>=18 && body.bottom-8<=169);
        check(Math.abs(body.right-body.left-16-renderer.width)<.01f);
        check(Math.abs(body.bottom-body.top-16-renderer.height)<.01f);
        if(i==0){
            junction(1,dw,1750,"");
            check(pin.visible && p.replacesCard(sample,c));
        }
        junction(i,dw,1900,"stem");
        check(!pin.visible && !p.replacesCard(sample,c));
        junction(i,dw,2450,"late");
        check(map.pins.isEmpty() && p.placementReason().equals("late_entry"));
    }

    private void testJunctionHandoff() throws Exception {
        renderer.scaledGaps=true;
        junction(2,0,1000,"approach");
        junction(2,0,1400,"approach");
        RecordingMap.Pin old=map.pin;
        old.loaded.onTaskFinished();
        junction(2,0,1550,"approach");
        check(old.visible && p.replacesCard(sample,c));
        junction(2,0,1750,"edge");
        RecordingMap.Pin replacement=map.pin;
        check(replacement!=old && !replacement.visible && old.visible);
        replacement.loaded.onTaskFinished();
        junction(2,0,1950,"");
        check(replacement.visible && !old.visible && p.replacesCard(sample,c));
        check(p.transitionState(sample).contains("leg_variant=68;"));
    }

    private void testAdjacentTurn(String mode) throws Exception {
        // The log shows a 21 m transition and a 166 ms opportunity before late_entry.
        // A free successor must have its own projected history, not the old sign's age.
        for(long at:new long[]{1000,1200}) {
            if(at==1200 && mode.equals("gap")) continue;
            window.x=at==1000 && mode.equals("projection")?698:364;
            c.setProtectedAreas(null,at==1000 && mode.equals("obstacle")
                    ? new float[]{0,0,728,190} : null);
            c.beginLayout();
            if (at==1200 && mode.equals("overflow"))
                for(int i=0;i<129;i++)c.reserveCentered("camera","id"+i,55,37.25,8,8);
            c.observeFollowingRoom(at,mode.equals("epoch")?3:4,mode.equals("segment")?6:5,
                    1d,55,mode.equals("coordinate")?37.01:37,mode.equals("action")?"left":"right");
        }
        if(mode.equals("clip"))c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},null);
        if(mode.equals("inactive")){
            c.updateNavigationState(false,false,2,0,55.045,37,0);
            c.updateNavigationState(true,true,2,0,55.045,37,0);
        }
        if(mode.equals("lost"))p.clear(map,c,"no_source_confirmation");
        else p.clear(map,c,"source_changed");
        window.x=364;
        c.setProtectedAreas(null,null);
        frame(mode.equals("short")?1399:1400,21);
        if(!mode.equals("yes") && !mode.equals("late") && !mode.equals("blocked")) {
            check(map.pins.isEmpty() && "waiting_for_stable_room".equals(p.placementReason()));
            frame(1566,18);
            // Only the HUD can keep measuring the first slot, for the full 400 ms.
            check(map.pins.isEmpty() && (hud?"waiting_for_stable_room":"late_entry").equals(p.placementReason()));
            return;
        }
        RecordingMap.Pin pin=map.pin;
        check(pin!=null && !pin.visible && !p.consumeFollowingReady());
        pin.loaded.onTaskFinished();
        check(!pin.visible && p.consumeFollowingReady() && !p.consumeFollowingReady());
        if(mode.equals("blocked")) c.setProtectedAreas(null,new float[]{0,0,728,190});
        if(mode.equals("late")) frame(1566,18); else frame(1460,20);
        check(pin.visible==mode.equals("yes"));
        if(mode.equals("yes")){
            check(p.replacesCard(sample,c));
            frame(1566,18);
            check(pin.visible && p.replacesCard(sample,c));
        } else check(map.pins.isEmpty());
    }


    public record Vertex(double getLatitude, double getLongitude) {}
    public record Geometry(List<Vertex> getPoints) {}
    public record Route(Geometry getGeometry) {}

    private void testTimerContinuity(String owner) {
        var previous = new MapOverlayPlacementCoordinator.Placement(-.32f,.5f,"LEFT_CENTER");
        var right = new MapOverlayPlacementCoordinator.Footprint("LEFT_CENTER",50,24,-.32f,.5f);
        var left = new MapOverlayPlacementCoordinator.Footprint("RIGHT_CENTER",50,24,1.32f,.5f);
        // The 14 px road ends 7 px into the clearance band of the previous slot.
        c.updateRoute(1,new Route(new Geometry(List.of(new Vertex(55,37),new Vertex(55,37.014)))));
        c.beginLayout();
        var next=c.reserve(owner,"test",55,37,50,24,true,0,0,previous,List.of(right,left),true);
        check(next.legName.equals(hud?"LEFT_CENTER":"RIGHT_CENTER"));
        // Even one pixel of new overlap must veto the extra preference.
        c.setProtectedAreas(null,new float[]{405,90,406,120});
        c.beginLayout();
        next=c.reserve(owner,"test",55,37,50,24,true,0,0,previous,List.of(right,left),true);
        check(next.legName.equals("RIGHT_CENTER"));
        if (MapOverlayPlacementCoordinator.OWNER_LANES.equals(owner)) {
            // A thin obstruction is cheap by area, but the other measured
            // position is free. Keep the old scoring on the cluster.
            c.updateRoute(2,null);
            c.beginLayout();
            next=c.reserve(owner,"test",55,37,50,24,true,0,0,previous,List.of(right,left),true);
            check(next.legName.equals(hud?"RIGHT_CENTER":"LEFT_CENTER"));
        }
        c.setProtectedAreas(null,null);
        c.beginLayout();
        next=c.reserve(owner,"test",55,37,50,24,true,0,0,previous,List.of(left),true);
        check(next.legName.equals("RIGHT_CENTER"));
        // Extending the road through the sign outweighs the HUD preference.
        c.updateRoute(2,new Route(new Geometry(List.of(new Vertex(55,37),new Vertex(55,37.09)))));
        c.beginLayout();
        next=c.reserve(owner,"test",55,37,50,24,true,0,0,previous,List.of(right,left),true);
        check(next.legName.equals("RIGHT_CENTER"));
    }

    private void testKeepSide() throws Exception {
        // A growing widget just grazes the existing right-hand body. There is
        // space on the left, but a longer measured leg on the right also fits.
        c.setProtectedAreas(null, new float[]{375,60,393,153});
        c.beginLayout();
        MapOverlayPlacementCoordinator.Footprint current = new MapOverlayPlacementCoordinator.Footprint(
                "LEFT_CENTER",100,44,-.22f,.5f);
        MapOverlayPlacementCoordinator.Footprint left = new MapOverlayPlacementCoordinator.Footprint(
                "RIGHT_CENTER",100,44,1.22f,.5f);
        MapOverlayPlacementCoordinator.Footprint extra = new MapOverlayPlacementCoordinator.Footprint(
                "LEFT_CENTER",100,44,-.38f,.5f,null,1);
        MapOverlayPlacementCoordinator.TurnPlan plan = c.new TurnPlan(
                "primary_turn",55,37,2,0,current,1000);
        check(!plan.keep(current));
        plan.consider(List.of(current,left));
        check(plan.needsAlternative());
        if(plan.needsAlternative())plan.consider(List.of(extra));
        check(!plan.needsAlternative());
        check(plan.finish(true)==extra);

        // The next 1px camera drift does not trigger another factory search.
        window.x++;
        c.beginLayout();
        plan=c.new TurnPlan("primary_turn",55,37,2,0,extra,1200);
        check(plan.keep(extra));
        check(!plan.needsAlternative()&&!plan.needsOuterLeg()&&plan.finish(true)==extra);

        // A hard obstacle vetoes the whole right side and cannot be overruled.
        c.setProtectedAreas(null,new float[]{375,0,728,190});
        c.beginLayout();
        plan=c.new TurnPlan("primary_turn",55,37,2,0,extra,1400);
        check(!plan.keep(extra));
        plan.consider(List.of(current,left));
        plan.consider(List.of(extra));
        check(plan.finish(true)==left);
    }

    // Four measured cluster approaches. The replay supplies a synthetic diagonal
    // alpha mask because the vehicle journal records rectangles, not the bitmap.
    private void softCorner(float x, float y, float cameraX, float cameraY) {
        window.x=x; window.y=y;
        c.attach(window,1920,720);
        float[] mask={307.2f,115.2f,1612.8f,720f,0,0,0,230.4f,86.4f,1689.6f,720};
        c.setProtectedAreas(mask,null);
        c.beginLayout();
        obstacle("cameras",cameraX,cameraY,59,59);
        var slot=new MapOverlayPlacementCoordinator.Footprint("TOP_LEFT",124,135,
            0,0,new RectF(40,40,124,135),6);
        var plan=c.new TurnPlan("primary_turn",55,37,2,0,null,1000);
        check(plan.entryFailure(550,true,List.of(slot))==null);
        check(!plan.keep(slot)); // Unknown alpha cannot authorize a collision.
        int[] counts={0};
        slot.inkReader=f->{
            counts[0]++;
            int[] a=new int[f.width*f.height];
            for (int row=0;row<135;row++)
                for(int col=0;col<124;col++)
                    if ((col>=40 && row>=40) || (row<=44 && Math.abs(col-row)<5))
                        a[row*f.width+col]=0xff000000;
            return a;
        };
        check(plan.keep(slot));
        check(c.reserveExactIfClear("primary_turn","shown",55,37,slot,true));
        check(c.stillClear("primary_turn",55,37,slot,true) && counts[0]==1);
        c.setProtectedAreas(mask,new float[]{x+18,y+18,x+25,y+25});
        check(!c.stillClear("primary_turn",55,37,slot,true));
        c.setProtectedAreas(mask,null);
        c.beginLayout();
        obstacle("cameras",x-20,y-10,59,59);
        check(!plan.keep(slot) && !c.reserveExactIfClear("primary_turn","pending",55,37,slot,true));
        check(counts[0]==1);
    }

    private void fastProjectionChange() {
        renderer.width=62; renderer.height=71; renderer.scaledGaps=true;
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},null);
        window.x=337.2069f; window.y=150.81076f;
        c.beginLayout();
        var old=renderer.shapes(3).stream().filter(f->f.legName.equals("BOTTOM_CENTER"))
            .findFirst().orElseThrow();
        c.new TurnPlan("primary_turn",55,37,2,0,old,1000);
        window.x=337.3001f; window.y=139.69159f;
        c.beginLayout();
        obstacle("cursor",344,124.399994f,40,40);
        obstacle("route_traffic_lights",284.06644f,72.55246f,31,41);
        var plan=c.new TurnPlan("primary_turn",55,37,2,0,old,1100);
        check(!plan.keep(old));
        var normal=renderer.shapes(0);
        var outer=renderer.shapes(3);
        plan.continuingVisibleTurn=true;
        check(plan.mayFitIntermediate(normal,outer,4));
        plan.consider(renderer.shapes(4));
        check(plan.finish(true)!=null);
        check(plan.finish(false)==null);
    }

    private void projectedFrame(int at, float y, int meters, boolean obstruct) throws Exception {
        window.x=363.91306f; window.y=y;
        renderer.width=103; renderer.height=62;
        renderer.scaledGaps=renderer.allowNewLegs=renderer.allowSideReach=true;
        c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},
            new float[]{673.4f,58.9f,728,110.2f,0,0,101.92f,38,498.68f,0,728,34.2f,
                0,133,313.04f,165.3f,0,157.7f,276.64f,186.2f,0,108.3f,112.84f,138.7f,
                2.28f,41.8f,66.88f,106.4f,91,0,236,69.5f,104,7,229,62.5f,265.72f,0,303.72f,38});
        c.beginLayout();
        obstacle("cursor",344,124.399994f,40,40);
        obstacle("cameras",328.68698f,115.65643f,44,44);
        obstacle("cameras",353.97928f,21.955505f,44,44);
        obstacle("route_traffic_lights",335.18866f,106.05466f,31,41);
        obstacle("destination",485.82825f,-8.855049f,56,74);
        if(obstruct) obstacle("cameras",387,115,44,44);
        PrimaryTurnSample prev=sample;
        sample=RecordingMap.nativeInput(prev,meters,at);
        if(prev!=null && ((FactoryTurnArtwork)prev.texture.provider).meters==meters) sample.texture=prev.texture;
        sample.texture.combined=true;
        p.show(map,sample,75,5f,c,style,()->{});
        p.reserve(c);
    }

    private void closeContinuation() throws Exception {
        projectedFrame(1000,136.8f,30,false);
        projectedFrame(1399,136.8f,30,false);
        check(map.pins.isEmpty());
        projectedFrame(1400,136.8f,30,false);
        RecordingMap.Pin old=map.pin;
        check(old!=null && !old.visible);
        old.loaded.onTaskFinished();
        projectedFrame(1450,136.8f,30,false);
        check(old.visible);
        projectedFrame(1650,137.94086f,26,false);
        RecordingMap.Pin moved=map.pin;
        check(moved!=null && moved!=old && old.visible && !moved.visible);
        moved.loaded.onTaskFinished();
        projectedFrame(1840,138.28401f,25,false);
        check(moved.visible && !old.visible && p.replacesCard(sample,c));
        projectedFrame(2050,138.4f,19,false);
        check(moved.visible && p.replacesCard(sample,c));
        projectedFrame(2250,138.4f,18,true);
        check(!moved.visible && !p.replacesCard(sample,c));
        projectedFrame(2450,138.4f,16,false);
        check(map.pins.isEmpty() && "late_entry".equals(p.placementReason()));
    }

    public static void main(String[] args) throws Exception {
        if(args.length>0 && args[0].equals("dec25")) {
            hud=false;
            new HudFactoryPlacement().softCorner(960.1016f,92.663605f,929.83685f,147.38922f);
            new HudFactoryPlacement().softCorner(960.09625f,100.61833f,929.822f,157.20715f);
            new HudFactoryPlacement().softCorner(961.55756f,105.6558f,930.96106f,163.43494f);
            new HudFactoryPlacement().softCorner(961.5597f,107.41277f,930.96075f,165.60963f);
            hud=true;
            new HudFactoryPlacement().closeContinuation();
            new HudFactoryPlacement().fastProjectionChange();
            return;
        }
        if (args.length>0 && args[0].equals("far-signal")) {
            hud=true;
            new HudFactoryPlacement().farSignalPass(false);
            new HudFactoryPlacement().farSignalPass(true);
            return;
        }
        if (args.length>0 && args[0].equals("cluster-tip")) {
            for (int m:new int[]{684,672,503,490,489,400}) new HudFactoryPlacement().testClusterTip(m);
            return;
        }
        if (args.length>0 && args[0].equals("entry-boundary")) {
            for (boolean profile : new boolean[]{false,true}) {
                hud=profile;
                new HudFactoryPlacement().testCrossingEntry(false);
                new HudFactoryPlacement().testCrossingEntry(true);
                new HudFactoryPlacement().testExpiredReceiptBeforeFirstLayout();
            }
            hud=true;
            new HudFactoryPlacement().testUninterruptedSlotChange(true);
            new HudFactoryPlacement().testUninterruptedSlotChange(false);
            for(String mode:new String[]{"blockedFirst","blocked","structure",
                    "transient","lost","expired","below"})
                new HudFactoryPlacement().testInterruptedEntry(mode);
            return;
        }
        if (args.length>0 && args[0].equals("junction")) {
            for(boolean profile:new boolean[]{false,true}) {
                hud=profile;
                for(int i=0;i<3;i++)for(int dw=-1;dw<=0;dw++)
                    new HudFactoryPlacement().testJunction(i,dw,"");
            }
            for(String veto:new String[]{"plain","cursor","stem","body","tip","road"})
                new HudFactoryPlacement().testJunction(2,0,veto);
            new HudFactoryPlacement().testJunctionHandoff();
            for(int i=0;i<3;i++){
                HudFactoryPlacement scaled=new HudFactoryPlacement();
                scaled.renderer.scaledGaps=true;
                scaled.testJunction(i,0,"");
            }
            return;
        }
        if (args.length>0 && args[0].equals("apron")) {
            hud=true;
            for(int delay:new int[]{50,150,250})new HudFactoryPlacement().testEveningMotion(delay);
            for(boolean profile:new boolean[]{false,true}){
                hud=profile;
                for(int i=0;i<3;i++)for(int dw=-1;dw<=1;dw++)for(int dh=-1;dh<=1;dh++)
                    new HudFactoryPlacement().testEveningMask(i,dw,dh,"");
                for(String veto:new String[]{"cursor","road","stem","overlap"})
                    new HudFactoryPlacement().testEveningMask(2,0,0,veto);
            }
            return;
        }
        if (args.length>0 && args[0].equals("late-and-finish")) {
            for (boolean profile : new boolean[]{false,true}) {
                hud=profile;
                new HudFactoryPlacement().testNewCloseTurn();
                new HudFactoryPlacement().testBeforeThrottledLayout();
                new HudFactoryPlacement().testCloseDeadline();
                for(int i=0;i<4;i++)for(boolean larger:new boolean[]{false,true})
                    new HudFactoryPlacement().testDestinationGap(i,larger);
            }
            return;
        }
        if (args.length>0 && args[0].equals("timer")) {
            for (boolean profile : new boolean[]{false,true}) {
                hud=profile;
                new HudFactoryPlacement().testTimerContinuity(MapOverlayPlacementCoordinator.OWNER_TRAFFIC_LIGHTS);
                new HudFactoryPlacement().testTimerContinuity(MapOverlayPlacementCoordinator.OWNER_LANES);
            }
            return;
        }
        if (args.length>0 && args[0].equals("continuity")) {
            new HudFactoryPlacement().testKeepSide();
            hud=true;
            new HudFactoryPlacement().testKeepSide();
            return;
        }
        if (args.length>0 && args[0].equals("hud-all")) {
            hud=true;
            for (String scenario : new String[]{"morning","adjacent","evening","hud-light","hud-panel",
                    "between","edge","destination","moving"}) main(new String[]{scenario});
            main(new String[0]);
            return;
        }
        if(args.length>0 && args[0].equals("morning")) {
            for(int m:new int[]{145,121,69}) {
                new HudFactoryPlacement().testMorning(m,false);
                new HudFactoryPlacement().testMorning(m,true);
            }
            return;
        }
        if(args.length>0 && args[0].equals("adjacent")) {
            for(String m:new String[]{"yes","short","epoch","action","segment","gap","projection",
                    "obstacle","lost","late","blocked","coordinate","inactive","clip","overflow"})
                new HudFactoryPlacement().testAdjacentTurn(m);
            return;
        }
        if(args.length>0 && args[0].equals("evening")) {
            for(boolean destination:new boolean[]{false,true}) {
                new HudFactoryPlacement().testEvening(false,destination);
                new HudFactoryPlacement().testEvening(true,destination);
            }
            return;
        }
        if (args.length>0 && args[0].equals("hud-light")) {
            new HudFactoryPlacement().testLightAtTurn(false);
            new HudFactoryPlacement().testLightAtTurn(true);
            return;
        }
        if (args.length>0 && args[0].equals("hud-panel")) {
            new HudFactoryPlacement().testTightPanel(false);
            new HudFactoryPlacement().testTightPanel(true);
            return;
        }
        if (args.length>0 && args[0].equals("between")) {
            for (int v=4;v<=6;v++) new HudFactoryPlacement().testIntermediateSlot(v,false);
            new HudFactoryPlacement().testIntermediateSlot(5,true);
            return;
        }
        if (args.length>0 && args[0].equals("edge")) {
            new HudFactoryPlacement().testMovingEdge(true,false);
            new HudFactoryPlacement().testMovingEdge(false,false);
            new HudFactoryPlacement().testMovingEdge(true,true);
            return;
        }
        if (args.length>0 && args[0].equals("destination")) {
            new HudFactoryPlacement().testNarrowDestinationApproach();
            return;
        }
        if (args.length>0) {
            new HudFactoryPlacement().testCameraAndDelayedCallback();
            new HudFactoryPlacement().testApproachingAppPanel();
            new HudFactoryPlacement().testClosingGapWhileLoading();
            new HudFactoryPlacement().testSignalPreference(false);
            new HudFactoryPlacement().testSignalPreference(true);
            return;
        }
        new HudFactoryPlacement().testBodyHeight();
        new HudFactoryPlacement().testCrowding(true);
        new HudFactoryPlacement().testCrowding(false);
        new HudFactoryPlacement().testEdgeOfCursor(false);
        new HudFactoryPlacement().testEdgeOfCursor(true);
        new HudFactoryPlacement().testUnavailable();
    }
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
}
"""


class HudFactoryPlacementTest(unittest.TestCase):
    def test_cluster_vignette_keeps_body_contrast_and_exact_visible_tip(self):
        self.run_replay("cluster-tip")

    def test_roundabout_82_77_28m_at_75_with_all_obstacles(self):
        self.run_replay("junction")

    def test_first_hud_layout_can_finish_across_20m_only_while_uninterrupted(self):
        self.run_replay('entry-boundary')

    def test_evening_cursor_tail_mask_and_real_obstacles(self):
        self.run_replay('apron')

    def test_four_destination_projections_and_first_close_turn(self):
        self.run_replay('late-and-finish')

    def test_morning_hud_right_exit_respects_lights_and_available_space(self):
        self.run_replay('morning')

    def test_adjacent_21m_turn_rechecks_actual_footprint_and_20m_deadline(self):
        self.run_replay('adjacent')

    def test_hud_evening_overlay_and_destination_with_complete_geometry(self):
        self.run_replay('evening')

    def test_measured_body_height_and_longer_stock_leg(self):
        self.run_replay()

    def test_anticipate_movement_and_coordinate_signals(self):
        self.run_replay('moving')

    def test_hud_approach_near_destination(self):
        self.run_replay('destination')

    def test_intermediate_factory_leg_requires_actual_native_bounds(self):
        self.run_replay('between')

    def test_ready_image_swaps_before_expanding_edge_covers_old_body(self):
        self.run_replay('edge')

    def test_hud_75m_diagonal_clears_fixed_route_light(self):
        self.run_replay('hud-light')

    def test_hud_145m_switch_before_app_and_camera_conflict(self):
        self.run_replay('hud-panel')

    def test_same_side_remeasured_on_hud_and_cluster(self):
        self.run_replay("continuity")

    def test_timer_and_lanes_respect_each_reservation_and_route(self):
        self.run_replay("timer")

    def test_hud_profile_preserves_existing_scenarios(self):
        self.run_replay("hud-all")

    def test_far_signal_rechecks_the_whole_arm_before_revealing_the_texture(self):
        self.run_replay("far-signal")

    def test_cluster_transparent_corner_and_hud_camera_at_cursor(self):
        self.run_replay("dec25")

    def run_replay(self, *args):
        fixtures = recording.TestPrimaryTurnPlacemark.recording_sources()
        fixtures['ru.natro.navigation.HudFactoryPlacement'] = REPLAY
        with tempfile.TemporaryDirectory() as working:
            root = Path(working)
            paths = []
            for name, body in fixtures.items():
                package, simple = name.rsplit('.', 1)
                destination = root / (simple + '.java')
                destination.write_text(f'package {package};\n{body}')
                paths.append(str(destination))
            production = [str(recording.SOURCE / (name + '.java')) for name in (
                'ReflectMethods', 'PrimaryTurnPlacemark', 'FactoryTurnArtwork', 'TurnBalloonLayout',
                'MapOverlayPlacementCoordinator')]
            subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', str(root),
                            *paths, *production], check=True)
            subprocess.run(['java', '-cp', str(root), 'ru.natro.navigation.HudFactoryPlacement', *args], check=True)
