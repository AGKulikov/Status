// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;

import android.graphics.RectF;
import com.yandex.mapkit.geometry.Point;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import ru.natro.navigation.MapOverlayPlacementCoordinator.Footprint;
import ru.natro.navigation.MapOverlayPlacementCoordinator.Placement;

/**
 * Production primary-turn and collision logic, wired to projected synthetic inputs.
 * One instance per route and screen. Use one thread per JVM (CI's clock is static).
 * Turn uploads use the recording MapKit callback. Light/lane lifecycle is modelled.
 */
final class Baseline {
    private final Window window = new Window();
    private final RecordingMap map = new RecordingMap();
    private final MapOverlayPlacementCoordinator c = new MapOverlayPlacementCoordinator();
    private final PrimaryTurnPlacemark primary = new PrimaryTurnPlacemark();
    private final Renderer renderer = new Renderer();
    private final LaneGuidanceAppearance style = new LaneGuidanceAppearance();
    private final Map<Integer, Signal> lights = new HashMap<>();
    private RecordingMap.Pin upload;
    private PrimaryTurnSample sample;
    private int readyTick, turn, lastMeters = -1;
    private Placement lane;
    private static final String SIGNAL = MapOverlayPlacementCoordinator.OWNER_TRAFFIC_LIGHTS;
    private static final String LANE = MapOverlayPlacementCoordinator.OWNER_LANES;
    private static final Field DISPLAYED;
    private static final Field ROUTE;

    static {
        try {
            DISPLAYED = PrimaryTurnPlacemark.class.getDeclaredField("displayedFootprint");
            ROUTE = MapOverlayPlacementCoordinator.class.getDeclaredField("routePoints");
            DISPLAYED.setAccessible(true);
            ROUTE.setAccessible(true);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    // Private, artificial coordinate domains: a stable index for each road vertex, a
    // vehicle origin for the five-metre scale probes and reversible screen coordinates.
    record Vertex(double getLatitude, double getLongitude) {}
    record Geometry(List<Vertex> getPoints) {}
    record Route(Geometry getGeometry) {}
    static final class Window {
        Frame f;
        float ppm;
        public RecordingMap.Screen worldToScreen(Point p) {
            if (p.x == 53) {
                Pt q = f.road().get((int) p.y);
                return new RecordingMap.Screen(q.x(), q.y());
            }
            if (p.x >= 55 && p.x < 55.01) {
                Pt car = f.road().get(0);
                double unit = Math.PI * 6378137d / 180;
                return new RecordingMap.Screen(
                    car.x() + (float) ((p.y - 37) * unit * Math.cos(Math.toRadians(55)) * ppm),
                    car.y() - (float) ((p.x - 55) * unit * ppm));
            }
            return new RecordingMap.Screen((float) (p.y * 10000), (float) (p.x * 10000));
        }
    }

    // Common admission filter for paired metrics. Excludes the later per-slot checks,
    // waiting for stable room, and image upload. Once entered, the primary can stay.
    static boolean canEnter(Frame f) {
        if (f.meters() < 20 || f.meters() > 800)
            return false;
        Window w = new Window();
        w.f = f;
        w.ppm = World.ppm(f.route(), f.turn(), f.tick(), f.hud());
        MapOverlayPlacementCoordinator check = new MapOverlayPlacementCoordinator();
        check.attach(w, f.hud() ? 728 : 1920, f.hud() ? 190 : 720);
        check.setProtectedAreas(viewport(f), null);
        check.updateNavigationState(true, true, 0, 0, 55, 37, 0);
        return check.isPointInsideViewport(53, 10) && check.hasApproachRoom(53, 10, f.meters(), f.height());
    }

    private static float[] viewport(Frame f) {
        Box clip = f.clip();
        float mask = f.hud() ? 15 : 0;
        return new float[] {clip.l(), clip.t(), clip.r(), clip.b(), 0, mask, mask};
    }

    // The same synthetic native-anchor dimensions as test_hud_factory_placement.
    // Only the turn body changes with the scenario. Artwork is not rendered by the SDK.
    private static List<Footprint> shapes(int w, int h, int variant, boolean isLane) {
        List<Footprint> options = new ArrayList<>(8);
        for (String leg : MapOverlayPlacementCoordinator.placementLegNames()) {
            int corner = variant >= 8          ? 16 + 8 * (variant - 4)
                : variant >= 4 && variant <= 6 ? 16 + 8 * (variant - 3)
                                               : 16;
            int gap = isLane               ? 16
                : !leg.endsWith("_CENTER") ? corner
                : variant >= 10            ? 16 * (variant - 4) + 6
                : variant < 4              ? 16 * (1 + variant) + 6
                : variant == 7             ? 18
                : variant == 8             ? 14
                : variant == 9             ? 78
                                           : 30 + 16 * (variant - 4);
            TurnBalloonLayout l = new TurnBalloonLayout(w, h, gap, leg);
            options.add(new Footprint(leg, l.width, l.height, l.anchorX(), l.anchorY(),
                new RectF(l.left, l.top, l.right, l.bottom), variant));
        }
        return options;
    }
    private static final List<Footprint> LANES = shapes(100, 48, 0, true);

    private static final class Renderer extends FactoryTurnRenderer {
        final Map<Integer, List<Footprint>> cache = new HashMap<>();
        int width, height;
        void set(int w, int h) {
            if (width != w || height != h)
                cache.clear();
            width = w;
            height = h;
        }
        List<Footprint> get(int variant) {
            return cache.computeIfAbsent(variant, v -> shapes(width, height, v, false));
        }
        @Override
        List<Footprint> prepare(FactoryTurnArtwork input, boolean lanes, boolean night,
            LaneGuidanceAppearance a, int scale, MapOverlayPlacementCoordinator c) {
            return get(0);
        }
        @Override
        List<Footprint> prepareExtended(MapOverlayPlacementCoordinator c) {
            return get(1);
        }
        @Override
        List<Footprint> prepareFar(MapOverlayPlacementCoordinator c) {
            return get(2);
        }
        @Override
        List<Footprint> prepareOuter(MapOverlayPlacementCoordinator c) {
            return get(3);
        }
        @Override
        List<Footprint> prepareIntermediate(MapOverlayPlacementCoordinator c, int v) {
            return get(v);
        }
    }

    private static List<Footprint> signalShapes(int w) {
        List<Footprint> out = new ArrayList<>(6);
        for (String leg :
            List.of("TOP_LEFT", "TOP_RIGHT", "BOTTOM_LEFT", "BOTTOM_RIGHT", "TOP_CENTER", "BOTTOM_CENTER")) {
            boolean center = leg.endsWith("_CENTER");
            out.add(new Footprint(leg, center ? w - 11 : w, center ? 86 : 67,
                center                     ? .5f
                    : leg.endsWith("LEFT") ? 8f / w
                                           : 1f - 8f / w,
                leg.startsWith("TOP") ? 0f
                    : center          ? 70f / 86
                                      : 51f / 67));
        }
        return out;
    }
    private static final List<Footprint> DOUBLE = signalShapes(107), SINGLE = signalShapes(94),
                                         NO_TIMER = signalShapes(67);
    private static final class Signal {
        Footprint displayed, pending;
        Placement placement;
        int due;
    }

    private static Footprint selected(Placement slot, List<Footprint> footprints) {
        for (Footprint item : footprints)
            if (item.legName.equals(slot.legName))
                return item;
        throw new AssertionError("Unmeasured placement");
    }

    private static Pin pin(String kind, int id, Pt point, Footprint ft) {
        float l = point.x() - ft.width * ft.anchorX, t = point.y() - ft.height * ft.anchorY;
        RectF body = ft.collisionBounds(new RectF(l, t, l + ft.width, t + ft.height));
        return new Pin(
            kind, id, ft.legName, point, new Box(kind, body.left, body.top, body.right, body.bottom), false);
    }

    private void setup(Frame f) throws Exception {
        window.f = f;
        window.ppm = World.ppm(f.route(), f.turn(), f.tick(), f.hud());
        if (turn == 0) {
            RecordingMap.Pin.immediate = false;
            primary.setFactory(renderer, false);
            c.attach(window, f.hud() ? 728 : 1920, f.hud() ? 190 : 720);
            List<Vertex> vertices = new ArrayList<>();
            for (int i = 0; i < f.road().size(); ++i) vertices.add(new Vertex(53, i));
            c.updateRoute(4, new Route(new Geometry(vertices)));
        }
        if (((List<?>) ROUTE.get(c)).size() != f.road().size() || !f.road().get(10).equals(f.tip()))
            throw new AssertionError("Projection index mismatch");
        if (turn != f.turn()) {
            primary.clear(map, c);
            lane = null;
            sample = null;
            upload = null;
            lastMeters = -1;
            turn = f.turn();
        }
        renderer.set(f.width(), f.height());
        PrimaryTurnSample previous = sample;
        sample = RecordingMap.nativeInput(previous, f.meters(), f.now());
        sample.turn.routeSegmentIndex = 9;
        sample.turn.routeSegmentPosition = 1;
        sample.turn.id = "turn" + turn;
        sample.turn.latitude = 53;
        sample.turn.longitude = 10;
        sample.texture.combined = f.lanes() > 0 && f.lane() == null;
        if (previous != null && lastMeters == f.meters()
            && previous.texture.combined == sample.texture.combined)
            sample.texture = previous.texture;
        lastMeters = f.meters();
        if (upload != null && f.tick() >= readyTick) {
            upload.loaded.onTaskFinished();
            upload = null;
        }
        primary.withdrawInvalid(map, sample, c);
        int n = 0, cursorSize = 0;
        for (Box b : f.fixed()) {
            if (b.kind().equals("app"))
                n++;
            if (b.kind().equals("cursor"))
                cursorSize = Math.round(b.w());
        }
        if (cursorSize == 0)
            throw new AssertionError("Missing cursor");
        float[] app = new float[n * 4];
        int index = 0;
        for (Box b : f.fixed())
            if (b.kind().equals("app")) {
                app[index++] = b.l();
                app[index++] = b.t();
                app[index++] = b.r();
                app[index++] = b.b();
            }
        c.setProtectedAreas(viewport(f), app);
        c.updateNavigationState(true, true, 0, 0, 55, 37, cursorSize);
        c.beginLayout();
        index = 0;
        for (Box b : f.fixed())
            if (!b.kind().equals("app") && !b.kind().equals("cursor"))
                c.reserveFixed(b.kind(), Integer.toString(index++), b.y() / 10000d, b.x() / 10000d,
                    Math.round(b.w()), Math.round(b.h()), .5f, .5f);
    }

    // Closest position in projected route order. The test provides no GPS segment IDs.
    private static int segment(Frame f, Pt p) {
        int best = 0;
        double penalty = Double.POSITIVE_INFINITY;
        for (int i = 1; i < f.road().size(); i++) {
            Pt a = f.road().get(i - 1), b = f.road().get(i);
            double dx = b.x() - a.x(), dy = b.y() - a.y();
            double x = p.x() - a.x(), y = p.y() - a.y();
            double u = Math.min(1, Math.max(0, (x * dx + y * dy) / Math.max(1e-9, dx * dx + dy * dy)));
            double d = (x - u * dx) * (x - u * dx) + (y - u * dy) * (y - u * dy);
            if (d < penalty) {
                penalty = d;
                best = i - 1;
            }
        }
        return best;
    }

    private void retain(Light event, Signal s) {
        String id = Integer.toString(event.id());
        Pt p = event.point();
        if (s.displayed != null)
            c.reserveExact(SIGNAL, id + ":displayed", p.y() / 10000d, p.x() / 10000d, s.displayed);
        if (s.pending != null)
            c.reserveExact(SIGNAL, id + ":pending", p.y() / 10000d, p.x() / 10000d, s.pending);
    }
    private void startSignals(Frame f) {
        lights.keySet().removeIf(id -> {
            for (Light l : f.lights())
                if (l.id() == id)
                    return false;
            return true;
        });
        for (Light l : f.lights()) {
            Signal s = lights.computeIfAbsent(l.id(), id -> new Signal());
            if (s.pending != null && f.tick() >= s.due) {
                s.displayed = s.pending;
                s.pending = null;
            }
            retain(l, s);
        }
    }

    private void layoutLane(Frame f, List<Pin> pins) {
        Pt p = f.lane();
        if (p == null) {
            lane = null;
            return;
        }
        int segment = segment(f, p);
        for (int passes = lane == null ? 2 : 1; passes > 0; passes--) {
            c.clearOwner(LANE);
            lane = c.reserve(
                LANE, "lane", p.y() / 10000d, p.x() / 10000d, 100, 48, true, segment, .5, lane, LANES);
        }
        pins.add(pin("lane", turn, p, selected(lane, LANES)));
    }

    private void layoutSignals(Frame f, List<Pin> pins) {
        for (Light l : f.lights()) {
            Signal s = lights.get(l.id());
            Pt p = l.point();
            String id = Integer.toString(l.id());
            for (String suffix : List.of(":candidate", ":pending", ":displayed"))
                c.clearReservation(SIGNAL, id + suffix);
            List<Footprint> options = l.seconds() < 0 ? NO_TIMER : l.seconds() < 10 ? SINGLE : DOUBLE;
            Placement placement = c.reserve(SIGNAL, id + ":candidate", p.y() / 10000d, p.x() / 10000d, 107,
                86, true, segment(f, p), .5, s.placement, options, true);
            Footprint choice = selected(placement, options);
            Footprint prior = s.pending != null ? s.pending : s.displayed;
            if (choice != prior) {
                s.pending = choice == s.displayed ? null : choice;
                s.due = f.tick() + f.delay();
            }
            s.placement = placement;
            retain(l, s);
            if (s.displayed != null)
                pins.add(pin("light", l.id(), p, s.displayed));
        }
    }

    Result step(Frame f) throws Exception {
        setup(f);
        startSignals(f);
        primary.show(map, sample, 100, 5f, c, style, () -> {});
        primary.reserve(c);
        if (map.pin != null && !map.pin.visible && upload != map.pin) {
            upload = map.pin;
            readyTick = f.tick() + f.delay();
        }
        List<Pin> visible = new ArrayList<>(4);
        for (RecordingMap.Pin pin : map.pins) {
            if (pin.visible)
                visible.add(pin("turn", turn, f.tip(), (Footprint) DISPLAYED.get(primary)));
        }
        if (visible.size() != (primary.presentation().equals("route") ? 1 : 0))
            throw new AssertionError("Pin state mismatch");
        layoutLane(f, visible);
        layoutSignals(f, visible);
        return new Result(visible,
            primary.presentation().equals("absent") ? primary.placementReason() : primary.presentation());
    }
}
