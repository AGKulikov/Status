// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static java.lang.Math.*;

/**
 * Synthetic planar drives. No geographic coordinates or protected artwork.
 * Both cameras follow the very same centreline, car, turn schedule and clock.
 * Distances on the sampled path are in metres. Screen geometry is approximate.
 */
final class World {
    static final long SEED = 20261217L;
    static final String[] FAMILY = {"Свободная дорога", "Городские повороты", "Загородная трасса",
        "Короткие связки", "Развязки", "Круговое движение", "Два светофора", "Смена масштаба",
        "Дрожание карты", "Плотный интерфейс"};
    private static final int[] CRUISE = {57, 46, 94, 39, 66, 40, 44, 53, 46, 48};
    private static final int[] TURN = {39, 19, 76, 17, 34, 20, 24, 23, 21, 22};
    private static final int[] SIGNAL = {0, 34, 0, 10, 5, 8, 100, 20, 14, 38};
    private static final int[] CAMERA = {4, 12, 38, 8, 18, 8, 23, 18, 12, 39};
    private static final int[] LANES = {6, 44, 30, 36, 74, 48, 55, 40, 35, 73};
    private static final Box HUD = new Box("clip", 0, 0, 728, 190);
    private static final Box PANEL = new Box("clip", 307.2f, 115.2f, 1612.8f, 720);
    private static final Pt HUD_CAR = new Pt(364, 144.4f);
    private static final Pt PANEL_CAR = new Pt(960, 518.4f);
    private static final List<Box> WIDGETS =
        List.of(new Box("app", 673.4f, 58.9f, 728, 110.2f), new Box("app", 0, 0, 101.92f, 38),
            new Box("app", 498.68f, 0, 728, 34.2f), new Box("app", 0, 133, 313.04f, 165.3f),
            new Box("app", 0, 157.7f, 276.64f, 186.2f), new Box("app", 0, 108.3f, 112.84f, 138.7f),
            new Box("app", 2.28f, 41.8f, 66.88f, 106.4f), new Box("app", 91, 0, 265, 68));

    // Local vertical screen derivative at the car. No dependency on placement policy.
    static float ppm(int route, int turn, int tick, boolean hud) {
        int group = (route - 1) / 100;
        double phase = route * 2.39996323;
        double scale = 0.345 + 0.065 * cos(phase) + 0.029 * sin(tick / 31.0 + phase);
        if (group == 2)
            scale *= .70;
        if (group == 3 || group == 5)
            scale *= 1.25;
        if (group == 7)
            scale *= 1.18 + .55 * sin(tick / 10.5 + phase);
        if (group == 8)
            scale *= 1 + .085 * sin(tick * 2.3 + phase);
        return (float) (scale * (hud ? 1.0 : 4.05));
    }

    private record Turn(int end, int direction, int lanes, boolean lane, int width, int height, double angle,
        double speed, int half, double arc) {}
    private record Marker(String kind, int id, double at, int startSeconds) {}
    private final int route, group;
    private final Turn[] turns;
    private final List<Marker> markers = new ArrayList<>();
    private final double[] x, y, s, yaw, speed;
    private final int frames;
    private final boolean[] alt;
    private final int[] delay;

    private World(int route) {
        if (route < 1 || route > 1000)
            throw new IllegalArgumentException("route outside 1..1000");
        this.route = route;
        group = (route - 1) / 100;
        SplittableRandom rng = new SplittableRandom(SEED + 104729L * route);
        turns = new Turn[group == 5 ? 6 + 2 * rng.nextInt(2) : rng.nextInt(5, 10)];
        alt = new boolean[turns.length];
        int clock = 0;
        for (int i = 0; i < turns.length; i++) {
            boolean circle = group == 5 && i % 2 == 0;
            boolean exit = group == 5 && !circle;
            int length = group == 3 && i % 2 == 1 ? rng.nextInt(21, 33)
                : exit                            ? rng.nextInt(36, 59)
                                                  : rng.nextInt(48, 67);
            clock += length;
            int side = group == 5 ? 1 : (rng.nextBoolean() ? 1 : -1);
            int dir = circle ? 2 : group != 5 && rng.nextInt(100) < 10 ? 0 : side;
            double degrees = switch (group) {
                case 0 -> rng.nextDouble(18, 52);
                case 2 -> rng.nextDouble(9, 28);
                case 4 -> rng.nextDouble(33, 115);
                case 5 -> rng.nextDouble(32, 53);
                default -> rng.nextDouble(55, 98);
            };
            int lanes = rng.nextInt(100) < LANES[group] ? rng.nextInt(2, 6) : 0;
            boolean separate = lanes > 0 && rng.nextInt(100) < 26;
            boolean combined = lanes > 0 && !separate;
            int width = combined ? 108 + 9 * lanes + rng.nextInt(10) : rng.nextInt(110, 141);
            int height = combined ? rng.nextInt(66, 77) : rng.nextInt(55, 66);
            int half = switch (group) {
                case 2, 4 -> 19;
                case 3, 5 -> 8;
                default -> 11;
            };
            double v = TURN[group] * rng.nextDouble(.88, 1.12);
            turns[i] = new Turn(clock, dir, lanes, separate, width, height,
                toRadians(side * (dir == 0 ? 6 : degrees)), v, half,
                circle ? -toRadians(rng.nextDouble(100, 255)) : 0);
            alt[i] = rng.nextInt(100) < (group == 4 ? 70 : group == 0 ? 5 : 23);
        }
        frames = clock;
        double cruise = CRUISE[group] * rng.nextDouble(.90, 1.10);
        x = new double[frames + 1];
        y = new double[frames + 1];
        s = new double[frames + 1];
        yaw = new double[frames + 1];
        speed = new double[frames + 1];
        delay = new int[frames];
        // Eased changes of heading; a circle entry and exit enclose one continuous arc.
        for (int t = 0; t <= frames; t++) {
            speed[t] = cruise;
            for (int i = 0; i < turns.length; i++) {
                Turn m = turns[i];
                int dt = t - m.end;
                yaw[t] += m.angle * ramp((dt + m.half) / (2.0 * m.half));
                double slow = ramp((abs(dt) - m.half * .42) / 18);
                speed[t] = min(speed[t], m.speed + (cruise - m.speed) * slow);
                if (m.arc != 0) {
                    int period = turns[i + 1].end - m.end;
                    yaw[t] += m.arc * max(0, min(1, (dt - 4.0) / (period - 8)));
                    if (dt > 0 && dt < period)
                        speed[t] = min(speed[t], m.speed);
                }
            }
            if (t > 0) {
                double step = (speed[t - 1] + speed[t]) / 36;
                double heading = (yaw[t - 1] + yaw[t]) * .5;
                x[t] = x[t - 1] + step * sin(heading);
                y[t] = y[t - 1] + step * cos(heading);
                s[t] = s[t - 1] + step;
            }
            if (t < frames)
                delay[t] = rng.nextInt(100) < (group == 9 ? 22 : 6) ? 2 : 1;
        }
        // Persistent world positions. IDs do not depend on which display sees a light.
        int id = 0;
        for (int i = 0; i < turns.length; i++) {
            double turn = s[turns[i].end];
            if (rng.nextInt(100) < SIGNAL[group]) {
                double a = turn + rng.nextDouble(-12, 24);
                markers.add(new Marker("light", ++id, a, rng.nextInt(8, 92)));
                if (group == 6 || rng.nextInt(100) < 18)
                    markers.add(new Marker("light", ++id, a + rng.nextDouble(33, 86), rng.nextInt(8, 92)));
            }
            if (rng.nextInt(100) < CAMERA[group])
                markers.add(new Marker("camera", ++id, turn + rng.nextDouble(-40, 70), 0));
            if (rng.nextInt(100) < (group == 0 ? 2 : group == 9 ? 40 : 10))
                markers.add(new Marker("event", ++id, turn + rng.nextDouble(-30, 95), 0));
        }
        markers.add(new Marker("finish", ++id, s[frames] + rng.nextDouble(68, 155), 0));
        markers.sort(java.util.Comparator.comparingDouble(Marker::at));
    }

    private static double ramp(double z) {
        z = max(0, min(1, z));
        return z * z * (3 - 2 * z);
    }

    private static Box box(String k, Pt p, float w, float h) {
        return new Box(k, p.x() - w / 2, p.y() - h / 2, p.x() + w / 2, p.y() + h / 2);
    }

    private static boolean inside(Box b, Pt p) {
        return p.x() >= b.l() && p.x() < b.r() && p.y() >= b.t() && p.y() < b.b();
    }

    private final class View {
        final int t;
        final Pt car;
        final double sy, sx, cosine, sine;
        View(int t, int turn, boolean hud) {
            this.t = t;
            car = hud ? HUD_CAR : PANEL_CAR;
            sy = ppm(route, turn, t, hud);
            sx = sy * (hud ? 2.50 : 1.78);
            double phase = route * 2.39996323;
            double heading = yaw[max(0, t - 2)] + .013 * sin(.53 * t + phase);
            if (group == 8)
                heading += .092 * sin(t * 2.71 + phase) + .043 * cos(t * .91 + phase);
            if (group == 4)
                heading += .12 * sin(t * .10 + phase);
            cosine = cos(heading);
            sine = sin(heading);
        }

        Pt at(double at) {
            return project(at, 0);
        }
        Pt project(double at, double lateral) {
            double dx, dy;
            if (at >= s[frames]) {
                dx = x[frames] + (at - s[frames]) * sin(yaw[frames]) - x[t];
                dy = y[frames] + (at - s[frames]) * cos(yaw[frames]) - y[t];
            } else {
                int k = java.util.Arrays.binarySearch(s, at);
                k = k < 0 ? -k - 2 : k;
                k = max(0, min(frames - 1, k));
                double f = (at - s[k]) / (s[k + 1] - s[k]);
                dx = x[k] - x[t] + f * (x[k + 1] - x[k]);
                dy = y[k] - y[t] + f * (y[k + 1] - y[k]);
            }
            double forward = dy * cosine + dx * sine;
            double perspective = 1 + max(0, forward) / 750;
            return new Pt((float) (car.x() + sx * (dx * cosine - dy * sine + lateral) / perspective),
                (float) (car.y() - sy * forward / perspective));
        }
    }

    private Frame frame(int i, int t, boolean hud) {
        View view = new View(t, i + 1, hud);
        Box clip = hud ? HUD : PANEL;
        Turn m = turns[i];
        double now = s[t], a = s[m.end], b = i + 1 < turns.length ? s[turns[i + 1].end] : a + 90;
        double end = i + 2 < turns.length ? s[turns[i + 2].end] : b + 90;
        int meters = max(1, (int) ceil(a - now - 1e-8));
        ArrayList<Pt> road = new ArrayList<>(31);
        road.add(view.car);
        double start = now;
        for (double stop : new double[] {a, b, end}) {
            for (int k = 1; k <= 10; k++) road.add(view.at(k == 10 ? stop : start + (stop - start) * k / 10));
            start = stop;
        }
        List<Box> fixed = new ArrayList<>(14);
        if (hud) {
            fixed.addAll(WIDGETS);
            if (group == 9) {
                // Moving edge of an extra overlay on the dense-interface stress route.
                float edge = (float) (528 + 52 * cos(.135 * t + route));
                fixed.add(new Box("app", edge, 42, 728, 123));
                fixed.add(new Box("app", 91, 0, 265, 68));
                fixed.add(new Box("app", 98, 7, 258, 61.5f));
            }
        }
        fixed.add(box("cursor", view.car, hud ? 24 : 44, hud ? 24 : 44));
        List<Light> lights = new ArrayList<>(2);
        for (Marker marker : markers) {
            if (marker.at < now || marker.at - now > 245)
                continue;
            Pt at = view.at(marker.at);
            if ("light".equals(marker.kind)) {
                if (lights.size() < 2 && inside(clip, at))
                    lights.add(new Light(marker.id, at, 1 + floorMod(marker.startSeconds - t / 5, 91)));
                continue;
            }
            Box r = switch (marker.kind) {
                case "camera" -> box("camera", at, 28, 28);
                case "event" -> box("event", at, 21, 24);
                default -> new Box("finish", at.x() - 20, at.y() - 58, at.x() + 20, at.y());
            };
            if (clip.hits(r))
                fixed.add(r);
        }
        Pt lane = m.lane && a - now > 22 && a - now < 160 ? view.at(a - 22) : null;
        if (lane != null && !inside(clip, lane))
            lane = null;
        Pt next = i + 1 < turns.length && b - now <= 230 && inside(clip, road.get(20)) ? road.get(20) : null;
        Pt altTip = alt[i] && a - now < 195 ? view.project(a + 75, m.angle < 0 ? 94 : -94) : null;
        if (altTip != null && !inside(clip, altTip))
            altTip = null;
        // A separate lane sign leaving the clip must never silently become a combined one.
        int activeLanes = m.lane && lane == null ? 0 : m.lanes;
        return new Frame(route, FAMILY[group], i + 1, t, hud, meters, (int) round(speed[t]), m.direction,
            activeLanes, m.width, m.height, delay[t], road.get(10), List.copyOf(road), clip,
            List.copyOf(fixed), List.copyOf(lights), lane, next, altTip);
    }

    static List<Frame> route(int route, boolean hud) {
        World w = new World(route);
        List<Frame> out = new ArrayList<>(w.frames);
        int t = 0;
        for (int i = 0; i < w.turns.length; i++)
            while (t < w.turns[i].end) out.add(w.frame(i, t++, hud));
        return out;
    }
}
