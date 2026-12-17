// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;

import java.util.List;

/** One projected input, independent of both layout policies, in screen pixels. */
record Frame(int route, String family, int turn, int tick, boolean hud, int meters, int speed, int direction,
    int lanes, int width, int height, int delay, Pt tip, List<Pt> road, Box clip, List<Box> fixed,
    List<Light> lights, Pt lane, Pt next, Pt alt) {
    int now() {
        return 1000 + tick * 200;
    }
}

record Pt(float x, float y) {}
record Box(String kind, float l, float t, float r, float b) {
    float w() {
        return r - l;
    }
    float h() {
        return b - t;
    }
    float x() {
        return (l + r) * .5f;
    }
    float y() {
        return (t + b) * .5f;
    }
    boolean fits(Box v) {
        return l >= v.l && r <= v.r && t >= v.t && b <= v.b;
    }
    boolean hits(Box v) {
        return l < v.r && r > v.l && t < v.b && b > v.t;
    }
    Box pad(float d) {
        return new Box(kind, l - d, t - d, r + d, b + d);
    }
}
record Light(int id, Pt point, int seconds) {}
record Pin(String kind, int id, String leg, Pt point, Box body, boolean compact) {}
record Result(List<Pin> pins, String reason) {}
