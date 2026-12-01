/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import java.util.function.Consumer;
import java.util.concurrent.atomic.AtomicLong;

/** Passive delivery evidence. Fixed enums/numeric keys only; never accepts notification text. */
public final class PhoneDeliveryDiagnostics {
    public enum Event {
        SNAPSHOT_HANDLED, SNAPSHOT_REJECTED, ARRIVED, LOCK_REJECTED,
        DESTINATIONS_DISABLED, INVALID_PRESENTATION, REPLAY_SUPPRESSED, DEFERRED_VEHICLE,
        DEFERRED_FOREGROUND, DEFERRED_OVERFLOW, QUEUED, QUEUE_OVERFLOW,
        DEFERRED_RELEASED, STALE_DROPPED, SUBMITTED, NO_DESTINATION,
        PRESENTATION_REJECTED, CANCELLED_SESSION, CANCELLED_SETTINGS, CANCELLED_POLICY,
        CANCELLED_LOCK, PAUSED, RESUMED
    }

    private static final long WINDOW_MS = 5_000L;
    private static final int PER_EVENT_LIMIT = 4;
    private static final AtomicLong TOTAL_OBSERVED = new AtomicLong();
    private static final AtomicLong TOTAL_SUPPRESSED = new AtomicLong();
    private static final AtomicLong TOTAL_SINK_FAILURES = new AtomicLong();
    private final Consumer<String> sink;
    private final long[] windows = new long[Event.values().length];
    private final int[] emitted = new int[Event.values().length];
    private final long[] suppressed = new long[Event.values().length];
    private long observed;
    private long omitted;
    private long sinkFailures;

    public PhoneDeliveryDiagnostics(Consumer<String> sink) { this.sink = sink; }

    /** All times use the current boot's monotonic clock; -1 means not observed. */
    public synchronized void record(Event event, String key, long observedElapsed,
                                    long queuedElapsed, long now, int queued, int deferred,
                                    boolean paused, boolean vehicle, boolean parking,
                                    boolean statusSubmitted, boolean popupSubmitted) {
        observed++;
        TOTAL_OBSERVED.incrementAndGet();
        int slot = event.ordinal();
        if (emitted[slot] == 0 || now < windows[slot]
                || now - windows[slot] >= WINDOW_MS) {
            windows[slot] = now;
            emitted[slot] = 0;
        }
        if (emitted[slot] >= PER_EVENT_LIMIT) {
            suppressed[slot]++;
            omitted++;
            TOTAL_SUPPRESSED.incrementAndGet();
            return;
        }
        emitted[slot]++;
        String evidence = "event=" + event + ", delivery_id=" + safeKey(key)
                + ", observed_elapsed_ms=" + observedElapsed
                + ", handled_elapsed_ms=" + now
                + ", source_age_ms=" + elapsed(now, observedElapsed)
                + ", stage_wait_ms=" + elapsed(now, queuedElapsed)
                + ", queue=" + Math.max(0, queued) + ", deferred=" + Math.max(0, deferred)
                + ", paused=" + paused + ", vehicle=" + vehicle + ", parking=" + parking
                + ", status_submitted=" + statusSubmitted + ", popup_submitted=" + popupSubmitted
                + ", pixels_verified=false, suppressed_event=" + suppressed[slot]
                + ", suppressed_total=" + omitted + ", sink_failures=" + sinkFailures;
        try {
            sink.accept(evidence);
            suppressed[slot] = 0L;
        } catch (RuntimeException failure) {
            // A diagnostic failure must not alter queue ownership, delivery or expiry.
            sinkFailures++;
            TOTAL_SINK_FAILURES.incrementAndGet();
        }
    }

    /** Process-lifetime counters only: safe to export without a Service/context reference. */
    public static String qualityState() {
        return "ui_delivery_events=" + TOTAL_OBSERVED.get()
                + ", ui_delivery_suppressed=" + TOTAL_SUPPRESSED.get()
                + ", ui_delivery_sink_failures=" + TOTAL_SINK_FAILURES.get();
    }

    public synchronized String state() {
        return "delivery_events=" + observed + ", delivery_suppressed=" + omitted
                + ", delivery_sink_failures=" + sinkFailures;
    }

    static long elapsed(long now, long started) {
        return started > 0L && now >= started ? now - started : -1L;
    }

    static String safeKey(String key) {
        if (key == null) return "none";
        // uid+received_at is numeric. Overflow/local records deliberately expose no identifier.
        if (key.length() > 42) return "invalid";
        int separator = key.indexOf('+');
        if (separator <= 0 || separator == key.length() - 1) return "aggregate";
        for (int i = 0; i < key.length(); i++) {
            char value = key.charAt(i);
            if (i == separator) continue;
            if (value < '0' || value > '9') return "invalid";
        }
        return key;
    }
}
