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
        int extensions;
        boolean unavailable;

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

        private List<MapOverlayPlacementCoordinator.Footprint> shapes(int variant) {
            // Measured stock body 136 x 75, corner offset 16, centre height 16 + offset 6.
            List<MapOverlayPlacementCoordinator.Footprint> shapes = new ArrayList<>();
            for (String leg : MapOverlayPlacementCoordinator.placementLegNames()) {
                int gap = leg.endsWith("_CENTER") ? 16 * (1 + variant) + 6 : 16;
                TurnBalloonLayout l = new TurnBalloonLayout(136,75,gap,leg);
                shapes.add(new MapOverlayPlacementCoordinator.Footprint(leg,l.width,l.height,
                    l.anchorX(),l.anchorY(),new RectF(l.left,l.top,l.right,l.bottom),variant));
            }
            return shapes;
        }
    }

    private final MapOverlayPlacementCoordinator c = new MapOverlayPlacementCoordinator();
    private final RecordingMap map = new RecordingMap();
    private final RecordingMap.Window window = new RecordingMap.Window();
    private final PrimaryTurnPlacemark p = new PrimaryTurnPlacemark();
    private final LaneGuidanceAppearance style = new LaneGuidanceAppearance();
    private final Renderer renderer = new Renderer();
    private PrimaryTurnSample sample;
    private boolean light;

    private HudFactoryPlacement() {
        window.x = 364;
        window.y = 105;
        c.attach(window,728,190);
        c.updateNavigationState(true,true,2,0,55.045,37,0);
        p.setFactory(renderer,false);
        RecordingMap.Pin.immediate = false;
    }

    private void frame(long now) throws Exception {
        sample = RecordingMap.nativeInput(sample,80,now);
        c.beginLayout();
        if (light) c.reserveFixed(MapOverlayPlacementCoordinator.OWNER_ROUTE_TRAFFIC_LIGHTS,
                "pin",55.015,37,32,50,.5f,34f/36f);
        p.show(map,sample,100,5f,c,style,()->{});
        p.reserve(c);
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

    public static void main(String[] args) throws Exception {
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
    def test_measured_body_height_and_longer_stock_leg(self):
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
            subprocess.run(['java', '-cp', str(root), 'ru.natro.navigation.HudFactoryPlacement'], check=True)
