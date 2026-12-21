/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** A source gap spans re-routing until a new card or a terminal route state.
 * This has no authority over the SDK, the selected turn or the renderers. */
final class ManeuverGapReporter {
    private boolean enabled, longGapSent;
    private long started = -1, epoch = -1, window = -1;
    private int count;
    private String status = "", reason = "";

    void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        started = epoch = window = -1;
        status = reason = "";
        longGapSent = false;
        count = 0;
    }

    String observe(long at, long routeEpoch, boolean active, boolean selected, boolean supplied,
                   String routeStatus, String decision, double separationMeters, long progressAge) {
        if (!enabled || at < 0 || routeEpoch < 0 || at < started || routeEpoch < epoch) return "";
        boolean missing = active && !supplied;
        if (!missing && started < 0) return "";
        String currentStatus = status(routeStatus);
        String currentReason = !active ? "route_inactive" : missing && selected
                ? "card_unavailable" : reason(decision);
        boolean beginning = started < 0;
        if (beginning) {
            started = at;
            longGapSent = false;
        }
        long duration = at - started;
        boolean prolonged = duration >= 3000 && !longGapSent;
        boolean changed = !currentStatus.equals(status) || !currentReason.equals(reason)
                || routeEpoch != epoch;
        if (!beginning && missing && !changed && !prolonged) return "";
        String phase = !missing ? "end" : beginning ? "start" : prolonged ? "open" : "change";
        if (!missing) started = -1;
        if (window < 0 || at - window >= 1000) {
            window = at;
            count = 0;
        }
        // Reserve one terminal record even if reasons alternate on every poll.
        if (count >= (missing ? 5 : 6)) return "";
        count++;
        if (prolonged) longGapSent = true;
        status = currentStatus;
        epoch = routeEpoch;
        reason = currentReason;
        long dm = separationMeters >= 0 && separationMeters <= 9999.9
                ? Math.round(separationMeters * 10d) : -1;
        long age = progressAge >= 0 && progressAge <= 9999999 ? progressAge : -1;
        return "maneuver-gap phase=" + phase + ", status=" + status + ", reason=" + reason
                + ", epoch=" + epoch + ", gap_ms=" + duration + ", separation_dm=" + dm
                + ", progress_age_ms=" + age;
    }

    // Neither an unexpected host enum nor an exception message crosses this boundary.
    private static String status(String value) {
        if (value != null) switch (value) {
            case "ON_ROUTE": case "NOT_ON_ROUTE": case "ROUTE_LOST": case "ROUTE_FINISHED":
                return value;
        }
        return "OTHER";
    }

    private static String reason(String value) {
        if (value != null) switch (value) {
            case "ROUTE_FINISHED": return "route_finished";
            case "ROUTE_LOST": return "route_lost";
            case "NOT_ON_ROUTE": return "not_on_route";
            case "unavailable": case "absent": case "read_error": case "invalid": case "off_route":
            case "route_changed": case "ambiguous": case "unmatched": case "distance": case "matched":
            case "out_of_order": case "target_changed": case "remaining_unavailable":
            case "segment_unavailable": case "lost_junction": case "position": case "crossing":
            case "direction": case "rival": case "stalled": case "unconfirmed":
            case "reconfirmed_after_loss": case "new_command": case "continuing": case "progress":
                return value;
        }
        return "unknown";
    }
}
