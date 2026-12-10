/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

/** Counts only three exact INFO receipt envelopes, never their changing broadcast payloads.
 * Fixed RAM, no IO/callback/timer. Unknown formats and all causal/transition records pass. */
final class RoutineReceiptAggregation {
    static final long WINDOW_MS = 30_000;
    private static final String[] FAMILIES = {"traffic_light", "media_info", "navigation"};
    private static final String[] MESSAGES = {
            envelope("YandexNavigationReceiver", "TRAFFIC_LIGHT_UPDATE"),
            envelope("MediaInfoBroadcastReceiver", "MEDIA_INFO_UPDATE"),
            envelope("YandexNavigationReceiver", "NAVIGATION_UPDATE")};
    private static final Outcome PASS = new Outcome(false, null), OMIT = new Outcome(true, null);
    private final Window[] windows = {new Window(), new Window(), new Window()};
    private long received, aggregated, summaryRecords, discardedPending, clockResets;
    private boolean saturated;

    private static String envelope(String receiver, String action) {
        return "service:BROADCAST_RECEIVED {\"receiver\":\"dezz.status.widget.launcher."
                + receiver + "\",\"action\":\"plus.monjaro." + action + "\"}";
    }

    static final class Summary {
        final String message;
        Summary(String message) { this.message = message; }
    }
    static final class Outcome {
        final boolean omit;
        final Summary[] summaries;
        Outcome(boolean omit, Summary[] summaries) { this.omit = omit; this.summaries = summaries; }
    }
    private static final class Window {
        boolean active;
        long first, repeats, firstRepeat, lastRepeat, firstWall, lastWall;
    }

    synchronized Outcome observe(String level, String component, String message, long wall, long elapsed) {
        // No user detail is parsed or normalized: additional fields always retain their record.
        boolean important = "WARN".equals(level) || "ERROR".equals(level);
        Summary[] summaries = drain(elapsed, important ? "severity" : "period", important);
        if (!"INFO".equals(level) || !"lifecycle".equals(component))
            return summaries == null ? PASS : new Outcome(false, summaries);
        for (int i = 0; i < MESSAGES.length; i++) {
            if (!MESSAGES[i].equals(message)) continue;
            received = increment(received);
            Window window = windows[i];
            if (!window.active) {
                window.active = true;
                window.first = elapsed;
                return summaries == null ? PASS : new Outcome(false, summaries);
            }
            if (window.repeats == 0) {
                window.firstRepeat = elapsed;
                window.firstWall = wall;
            }
            window.repeats = increment(window.repeats);
            window.lastRepeat = elapsed;
            window.lastWall = wall;
            aggregated = increment(aggregated);
            return summaries == null ? OMIT : new Outcome(true, summaries);
        }
        return summaries == null ? PASS : new Outcome(false, summaries);
    }

    synchronized Summary[] flush(long elapsed) { return drain(elapsed, "flush", true); }

    /** Clear/disable must not resurrect the prior generation's pending receipts. */
    synchronized void discard() {
        for (Window window : windows) {
            discardedPending = add(discardedPending, window.repeats);
            window.active = false;
            window.repeats = 0;
        }
    }

    synchronized String state() {
        long pending = 0;
        for (Window window : windows) pending = add(pending, window.repeats);
        return ", receipt_observed=" + received + ", receipt_aggregated=" + aggregated
                + ", receipt_summaries=" + summaryRecords + ", receipt_pending=" + pending
                + ", receipt_discarded_pending=" + discardedPending + ", receipt_clock_resets=" + clockResets
                + ", receipt_counts_saturated=" + saturated
                + ", receipt_window_ms=" + WINDOW_MS + ", receipt_slots=3, receipt_payload_equality=unknown"
                + ", receipt_summary_delivery=writer_counters";
    }

    private Summary[] drain(long now, String reason, boolean force) {
        Summary[] result = null;
        for (int i = 0; i < windows.length; i++) {
            Window window = windows[i];
            if (!window.active) continue;
            boolean backwards = now < window.first || (window.repeats > 0 && now < window.lastRepeat);
            if (!force && !backwards && now - window.first < WINDOW_MS) continue;
            if (backwards) clockResets = increment(clockResets);
            if (window.repeats > 0) {
                if (result == null) result = new Summary[windows.length];
                result[i] = new Summary("family=" + FAMILIES[i] + ", repeat_count=" + window.repeats
                        + ", window_first_elapsed_ms=" + window.first
                        + ", first_repeat_elapsed_ms=" + window.firstRepeat
                        + ", last_repeat_elapsed_ms=" + window.lastRepeat
                        + ", first_repeat_wall_ms=" + window.firstWall
                        + ", last_repeat_wall_ms=" + window.lastWall
                        + ", reason=" + (backwards ? "clock_reset" : reason)
                        + ", payload_equality=unknown, first_record_counted=false, flush_time_is_not_event_time=true");
                summaryRecords = increment(summaryRecords);
            }
            window.active = false;
            window.repeats = 0;
        }
        return result;
    }

    private long increment(long value) { return add(value, 1); }
    private long add(long left, long right) {
        if (Long.MAX_VALUE - left < right) { saturated = true; return Long.MAX_VALUE; }
        return left + right;
    }
}
