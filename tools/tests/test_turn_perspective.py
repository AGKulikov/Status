# SPDX-License-Identifier: GPL-3.0-or-later
"""Exercise the real placement pass and lane handoff under perspective on both maps."""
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
import android.os.SystemClock;
import com.yandex.mapkit.geometry.Point;
import java.util.ArrayList;
import java.util.List;

public final class TurnPerspective {
    static final int METERS = 388;
    static final double UNIT = Math.PI * 6378137 / 180, CAR = 55 - METERS / UNIT;
    final RecordingMap map = new RecordingMap();
    final PrimaryTurnPlacemark turn = new PrimaryTurnPlacemark();
    final PrimaryTurnSample sample = RecordingMap.nativeInput(null, METERS, 1000);
    final NavigatorStatePublisher.LaneGuidanceFrame lane = new NavigatorStatePublisher.LaneGuidanceFrame();
    final LaneGuidanceAppearance style = new LaneGuidanceAppearance();
    final MapOverlayPlacementCoordinator layout;
    final int width, height, scale;
    final float[] clip;
    final float carY;
    float tipY;
    boolean missingCar;

    // Distance, window, clip, scale and the four reported HUD rectangles are from
    // 21 Dec 18:12:56–57. The other three rectangles and actual projections were
    // not logged. Use synthetic screen positions and a 160 x 100 test body.
    TurnPerspective(boolean hud, boolean side) {
        width = hud ? 728 : 1920;
        height = hud ? 190 : 720;
        scale = hud ? 75 : 100;
        carY = hud ? 154 : 560;
        tipY = hud ? (side ? 82 : 102) : (side ? 192 : 300);
        clip = hud ? new float[]{0,0,728,190,0,15,15}
                   : new float[]{307.19998f,115.2f,1612.8f,720,0,0,0};
        float[] obstacles = hud ? new float[]{
            673.4f,58.9f,728,110.2f, 0,0,101.92f,38, 498.68f,0,728,34.2f, 0,133,313.04f,165.3f
        } : new float[0];
        if (side) {
            // Block every lower leg. The full body still fits beside the tip.
            int n = obstacles.length;
            obstacles = java.util.Arrays.copyOf(obstacles, n+4);
            obstacles[n+1] = tipY + scale * .6f;
            obstacles[n+2] = width;
            obstacles[n+3] = height;
        }
        layout = new MapOverlayPlacementCoordinator(hud);
        layout.attach(this, width, height);
        layout.updateNavigationState(true, true, 2, 0, CAR, 37, 32);
        layout.setProtectedAreas(clip, obstacles);
        RecordingMap.Pin.immediate = false;
        sample.texture.combined = true;
        sample.turn.action = "UTURN_LEFT";
        turn.setFactory(new Renderer(), false);
    }

    public RecordingMap.Screen worldToScreen(Point p) {
        if (missingCar && p.x == CAR) return null;
        double d = (p.x-CAR) * UNIT;
        // Near-car scale extrapolated for 388 m puts the tip above the screen.
        double t = 4*d / (METERS + 3*d);
        double east = (p.y-37) * UNIT * Math.cos(Math.toRadians(CAR));
        double x = width/2d - 42*(1-t) + east / (1 + 3*d/METERS);
        return new RecordingMap.Screen((float)x, carY - (carY-tipY)*(float)t);
    }

    static final class Renderer extends FactoryTurnRenderer {
        @Override List<MapOverlayPlacementCoordinator.Footprint> prepare(FactoryTurnArtwork input,
                boolean lanes, boolean night, LaneGuidanceAppearance style, int scale,
                MapOverlayPlacementCoordinator c) {
            assert input.meters == METERS && scale == (c.isHud() ? 75 : 100);
            List<MapOverlayPlacementCoordinator.Footprint> result = new ArrayList<>();
            for (String leg : MapOverlayPlacementCoordinator.placementLegNames()) {
                TurnBalloonLayout l = new TurnBalloonLayout(Math.round(scale*1.6f), scale,
                        Math.round(scale*(leg.endsWith("_CENTER") ? .22f : .16f)), leg);
                result.add(new MapOverlayPlacementCoordinator.Footprint(leg, l.width, l.height,
                        l.anchorX(), l.anchorY(), new RectF(l.left, l.top, l.right, l.bottom)));
            }
            return result;
        }
    }

    void frame(long now) throws Exception {
        SystemClock.now = now;
        turn.withdrawInvalid(map, sample, layout);
        RecordingMap.frame(turn, map, layout, sample, scale, style);
    }

    void absent() {
        assert map.pins.isEmpty() && !turn.replaces(lane) : turn.presentation();
    }

    void run(String scenario) throws Exception {
        float hidden = Math.max(clip[1], clip[6]) - 1;
        String rejection = null;
        switch (scenario) {
            case "no-car": missingCar = true; rejection = "cursor_projection"; break;
            case "offscreen": tipY = -1; rejection = "outside_approach"; break;
            case "clipped": tipY = hidden; rejection = "anchor_clipped"; break;
            case "masked": layout.setProtectedAreas(new float[7], null); rejection = "anchor_clipped"; break;
            case "plain": sample.texture.combined = false; rejection = "approach_height"; break;
        }
        frame(1000);
        frame(1399);
        absent();
        if (scenario.equals("perspective")) {
            // The clock crosses the deadline between measuring and posting.
            SystemClock.now = 1400;
            assert turn.nextEvidenceExpiryElapsedMs() == 1400;
            turn.consumeRoomCheck(1400);
            assert turn.nextEvidenceExpiryElapsedMs() == -1;
        }
        frame(1400);
        if (rejection != null) {
            absent();
            assert rejection.equals(turn.placementReason()) : turn.placementReason();
            return;
        }
        RecordingMap.Pin pin = map.pin;
        assert pin != null && !pin.visible && !turn.replaces(lane) : turn.placementReason();
        pin.loaded.onTaskFinished();
        assert !pin.visible && !turn.replaces(lane);
        if (scenario.equals("blocked"))
            layout.setProtectedAreas(clip, new float[]{0,0,width,height});
        frame(1410);
        if (scenario.equals("blocked")) {
            absent();
            assert turn.nextEvidenceExpiryElapsedMs() == -1;
            return;
        }
        assert pin.visible && turn.replaces(lane) && turn.replacesCard(sample, layout);
        assert pin.point.x == 55 && pin.point.y == 37 && pin.style.scale == 1f;
        assert turn.transitionState(sample).contains("sign=lanes") && turn.progress(sample).contains("meters=388;");
        if (scenario.equals("side")) {
            assert tipY < Math.max(clip[1], clip[6]) + scale;
            assert pin.style.anchor.y == .5f && pin.image.bitmap.getHeight() == scale;
            // Only the tip leaves the mask between passes. A visible body alone
            // must not claim a handoff, even before the queued layout runs.
            float[] narrowed = clip.clone();
            if (pin.style.anchor.x == 0f) narrowed[0] = width/2f + 1;
            else narrowed[2] = width/2f - 1;
            layout.setProtectedAreas(narrowed, null);
            assert !turn.replacesCard(sample, layout);
            frame(1411);
            absent();
            return;
        }
        if (scenario.equals("clip-after")) {
            // A new lower leg might fit, but the geographic tip has left the clip.
            tipY = hidden;
            frame(1411);
            if (map.pin != null) map.pin.loaded.onTaskFinished();
            frame(1420);
        } else {
            frame(2500); // The original sample has reached its 1500 ms expiry.
        }
        absent();
    }

    public static void main(String[] args) throws Exception {
        new TurnPerspective(args[0].equals("hud"), args[1].equals("side") || args[1].equals("plain"))
                .run(args[1]);
    }
}
"""


class TurnPerspectiveTest(unittest.TestCase):
    def test_projection_and_lane_handoff(self):
        fixtures = recording.TestPrimaryTurnPlacemark.recording_sources()
        fixtures["ru.natro.navigation.TurnPerspective"] = REPLAY
        with tempfile.TemporaryDirectory() as working:
            paths = []
            for name, body in fixtures.items():
                package, simple = name.rsplit(".", 1)
                path = Path(working) / (simple + ".java")
                path.write_text(f"package {package};\n{body}", encoding="utf-8")
                paths.append(path)
            paths.extend(recording.SOURCE / (name + ".java") for name in (
                "ReflectMethods", "PrimaryTurnPlacemark", "FactoryTurnArtwork", "TurnBalloonLayout",
                "MapOverlayPlacementCoordinator"))
            subprocess.run(["java", "com.sun.tools.javac.Main", "-d", working, *paths], check=True)
            for screen in ("cluster", "hud"):
                for case in ("perspective", "side", "plain", "no-car", "offscreen", "clipped",
                             "masked", "blocked", "clip-after"):
                    with self.subTest(screen=screen, case=case):
                        subprocess.run(["java", "-ea", "-cp", working, "ru.natro.navigation.TurnPerspective",
                                        screen, case], check=True)
