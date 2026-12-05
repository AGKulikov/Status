/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

/** Pure, bounded timing projection. Inputs contain no phone identity or Intent contents. */
public final class AncsStartupTrace {
    public enum Event {
        APPLICATION_CREATED, RECEIVER_QUEUED, RECEIVER_RUNNING, RECEIVER_REJECTED,
        PACKAGE_REPLACED_RECEIVED, HOST_PHASE_RECEIVED,
        SERVICE_CREATED, FOREGROUND_PROMOTED, RUNTIME_ADMITTED,
        FRESHNESS_QUEUED, FRESHNESS_RUNNING, FRESHNESS_WORK_FINISHED, FRESHNESS_COMPLETION,
        PHONE_STAGE_QUEUED, PHONE_STAGE_RUNNING, PHONE_STAGE_PREPARED,
        PHONE_STAGE_PUBLICATION_RUNNING, PHONE_STAGE_PUBLISHED,
        CONTROLLER_CREATED, CONTROLLER_RECONFIGURE, CLEANUP_BOUNDARY_RECEIVED, CLEANUP_WINDOW_ARMED,
        CLEANUP_WINDOW_INHERITED, SESSION_QUEUED, SESSION_STARTED, SESSION_CANCELLED,
        ROUTE_READY, DELIVERY_READY
    }

    static final int MAX_EVENTS = 96;
    static final long WINDOW_MS = 120_000L;
    private long start = -1L;
    private long previous = -1L;
    private int emitted;
    private boolean limitReported;

    /** Capture Application entry without opening any sink before backup/restore admission. */
    public synchronized void startAt(long observedAt) {
        if (start < 0L && observedAt >= 0L) start = observedAt;
    }

    /** Null means the finite startup window is closed; this never schedules any work. */
    public synchronized String record(Event event, long now, long queuedAt,
                                      long plannedDelay, long generation) {
        if (event == null || now < 0L) return null;
        if (start < 0L) start = now;
        if (now < start) return null;
        if (emitted >= MAX_EVENTS || now - start > WINDOW_MS) {
            if (limitReported) return null;
            limitReported = true;
            return "event=TRACE_CLOSED, reason="
                    + (emitted >= MAX_EVENTS ? "event_budget" : "time_window")
                    + ", emitted=" + emitted + ", first_omitted_event=" + event.name()
                    + ", since_process_marker_ms=" + (now - start)
                    + ", later_startup_events=not_retained";
        }
        emitted++;
        long delay = Math.max(0L, plannedDelay);
        long queued = queuedAt >= 0L && now >= queuedAt ? now - queuedAt : -1L;
        String result = "event=" + event.name() + ", mono_ms=" + now
                + ", since_process_marker_ms=" + (now - start)
                + ", previous_event_gap_ms=" + (previous < 0L ? -1L : Math.max(0L, now - previous))
                + ", queued_at_ms=" + queuedAt + ", planned_delay_ms=" + delay
                + ", queue_age_ms=" + queued
                + ", lateness_ms=" + (queued < 0L ? -1L : Math.max(0L, queued - delay))
                + ", generation=" + generation + ", event_index=" + emitted;
        previous = now;
        return result;
    }
}
