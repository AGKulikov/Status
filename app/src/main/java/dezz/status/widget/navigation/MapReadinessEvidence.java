/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

/** Optional producer observations. None of these establishes physical display content. */
final class MapReadinessEvidence {
    static String normalize(String wire) {
        if ("ready".equals(wire)) return "ready";
        if ("loading".equals(wire)) return "awaiting_content_evidence";
        if ("surface_attached".equals(wire)) return "surface_attached_content_unknown";
        if ("loaded_content_unknown".equals(wire)) return "load_callback_content_unknown";
        if ("load_stats_unavailable".equals(wire)) return "load_statistics_unavailable";
        if ("load_observer_unavailable".equals(wire)) return "load_observer_unavailable";
        if ("stopped".equals(wire)) return "producer_stopped";
        return "unknown_producer_state";
    }
    private MapReadinessEvidence() {}
}
