/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/** Bounded passive accounting for the transport-to-controller queue. No Android or IO. */
final class AncsControllerDiagnostics {
    enum Kind { INIT_FAILURE, DUAL_STATUS, ROUTE_STATUS, TELEMETRY, BATTERY,
        REMOVED, NOTIFICATION, APP_NAME, REMOTE_FRAME, TERMINAL, ERROR }
    enum Outcome { RECEIVED, HANDLING, COMPLETED, ACTION_FAILED,
        WORKER_UNAVAILABLE, POST_REJECTED, TOKEN_RETIRED, SESSION_RETIRED }
    static final class Event {
        final Kind kind;
        final long sequence;
        final long receivedAt;
        Event(Kind kind, long sequence, long receivedAt) {
            this.kind = kind; this.sequence = sequence; this.receivedAt = receivedAt;
        }
    }
    private static final long REPORT_INTERVAL_MS = 5_000L;
    private static final int MAX_WINDOWS = 64;
    private static final class Window {
        long lastAt = -1L, suppressed, maxDelay;
    }
    private final Map<String, Window> windows = new LinkedHashMap<>();
    private long sequence, completed, dropped, failed, maxQueueDelay;
    private static final AtomicLong PROCESS_RECEIVED = new AtomicLong();
    private static final AtomicLong PROCESS_COMPLETED = new AtomicLong();
    private static final AtomicLong PROCESS_DROPPED = new AtomicLong();
    private static final AtomicLong PROCESS_FAILED = new AtomicLong();
    private static final AtomicLong PROCESS_SUPPRESSED = new AtomicLong();
    private static final AtomicLong SINK_FAILURES = new AtomicLong();
    static void sinkFailure() { SINK_FAILURES.incrementAndGet(); }
    static String processState() {
        return "controller_received=" + PROCESS_RECEIVED.get()
                + ", controller_completed=" + PROCESS_COMPLETED.get()
                + ", controller_dropped=" + PROCESS_DROPPED.get()
                + ", controller_failed=" + PROCESS_FAILED.get()
                + ", controller_sampled_out=" + PROCESS_SUPPRESSED.get()
                + ", controller_diagnostic_failures=" + SINK_FAILURES.get();
    }

    synchronized Event received(Kind kind, long now) {
        PROCESS_RECEIVED.incrementAndGet();
        return new Event(kind, ++sequence, now);
    }

    synchronized String observe(Event event, Outcome outcome, long now) {
        long delay = Math.max(0L, now - event.receivedAt);
        if (outcome == Outcome.COMPLETED) { completed++; PROCESS_COMPLETED.incrementAndGet(); }
        else if (outcome == Outcome.ACTION_FAILED) { failed++; PROCESS_FAILED.incrementAndGet(); }
        else if (outcome != Outcome.RECEIVED && outcome != Outcome.HANDLING) { dropped++; PROCESS_DROPPED.incrementAndGet(); }
        if (outcome == Outcome.HANDLING) maxQueueDelay = Math.max(maxQueueDelay, delay);
        boolean slow = delay >= 250L && outcome == Outcome.HANDLING;
        String key = event.kind + "/" + outcome + (slow ? "/slow" : "");
        Window window = windows.get(key);
        if (window == null) {
            if (windows.size() >= MAX_WINDOWS) windows.remove(windows.keySet().iterator().next());
            window = new Window(); windows.put(key, window);
        }
        window.maxDelay = Math.max(window.maxDelay, delay);
        if (window.lastAt >= 0L && now >= window.lastAt
                && now - window.lastAt < REPORT_INTERVAL_MS) {
            window.suppressed++; PROCESS_SUPPRESSED.incrementAndGet(); return "";
        }
        String text = "event=" + event.kind + ", callback_id=" + event.sequence
                + ", outcome=" + outcome + ", received_elapsed_ms=" + event.receivedAt
                + ", observed_elapsed_ms=" + now + ", "
                + (outcome == Outcome.HANDLING ? "queue_delay_ms=" : "age_ms=") + delay
                + ", window_max_ms=" + window.maxDelay + ", suppressed=" + window.suppressed
                + ", received_total=" + sequence + ", completed_total=" + completed
                + ", dropped_total=" + dropped + ", failed_total=" + failed
                + ", outstanding=" + Math.max(0L, sequence - completed - dropped - failed)
                + ", max_queue_delay_ms=" + maxQueueDelay;
        window.lastAt = now; window.suppressed = 0L; window.maxDelay = 0L;
        return text;
    }
}
