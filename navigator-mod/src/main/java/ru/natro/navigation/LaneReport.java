/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** Emit the choice before layout, not a stream of changing metre values. */
final class LaneReport {
    private String previous = "", target = "";
    private long at = -1;

    void clear() {
        previous = target = "";
        at = -1;
    }

    String observe(long now, String identity, int meters, int count, String selected, String status) {
        if (identity.isEmpty() || meters < 0 || meters > 800) {
            previous = target = "";
            return "";
        }
        String kind = "map_lanes".equals(status) ? "lanes" : "map".equals(status) ? "turn" : "absent";
        String state = "maneuver-lanes count=" + Math.min(999, count)
                + ", choice=" + selected + ", factory=" + kind;
        if (at >= 0 && now >= at && (now - at < 250
                || (now - at < 30000 && previous.equals(state) && target.equals(identity)))) return "";
        previous = state;
        target = identity;
        at = now;
        return state + ", meters=" + meters;
    }
}
