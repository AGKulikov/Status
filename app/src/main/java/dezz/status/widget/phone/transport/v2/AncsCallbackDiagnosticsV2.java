/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

/** Passive, bounded callback accounting. No Android objects, clocks, executors or I/O. */
public final class AncsCallbackDiagnosticsV2 {
    public enum Event { CONNECTION, SERVICES, MTU, READ, DESCRIPTOR, WRITE, CHANGED }
    public static final long SLOW_QUEUE_MS = 250L;
    private static final long WINDOW_MS = 5_000L;
    private static final int BURST_LIMIT = 24;
    private final Counters[] counters = new Counters[Event.values().length];
    private long sequence;

    private static final class Counters {
        long windowStart = -1L;
        int emitted;
        long received;
        long handled;
        long errors;
        long suppressed;
        long suppressedTotal;
        long maxQueueDelay;
        long lastAnomaly = -1L;
    }

    public static final class Ticket {
        public final long id, receivedAt;
        public final Event event;
        public final int status, length;
        public final boolean logReceipt;
        public final long receiptSuppressed;
        private Ticket(long id, long receivedAt, Event event, int status, int length,
                       boolean logReceipt, long receiptSuppressed) {
            this.id = id; this.receivedAt = receivedAt; this.event = event;
            this.status = status; this.length = length; this.logReceipt = logReceipt;
            this.receiptSuppressed = receiptSuppressed;
        }
        public String receipt() {
            return "callback_id=" + id + ", event=" + event + ", received_ms=" + receivedAt
                    + ", status=" + status + ", length=" + length
                    + ", suppressed_receipts=" + receiptSuppressed;
        }
    }

    public static final class Handled {
        public final boolean log;
        public final long queueDelay;
        public final String detail;
        private Handled(boolean log, long queueDelay, String detail) {
            this.log = log; this.queueDelay = queueDelay; this.detail = detail;
        }
    }

    public AncsCallbackDiagnosticsV2() {
        for (int i = 0; i < counters.length; i++) counters[i] = new Counters();
    }

    /** Called at callback entry; stream sampling never excludes events from the counters. */
    public synchronized Ticket received(Event event, long now, int status, int length) {
        Counters c = counters[event.ordinal()];
        if (c.windowStart < 0L || now < c.windowStart || now - c.windowStart >= WINDOW_MS) {
            c.windowStart = now;
            c.emitted = 0;
        }
        c.received++;
        if (status != 0) c.errors++;
        // WRITE may be the high-rate optional C5 stream. Its actual operation is recorded on
        // handling; ordinary route/CCCD/read callbacks retain their complete bounded burst.
        int limit = event == Event.CHANGED || event == Event.WRITE ? 1 : BURST_LIMIT;
        if (status != 0) limit = BURST_LIMIT;
        // Reserve the last receipt for a failure even after a burst of successful callbacks.
        else if (event == Event.DESCRIPTOR || event == Event.CONNECTION) limit = BURST_LIMIT - 1;
        boolean emit = c.emitted < limit;
        long suppressed = c.suppressed;
        if (emit) { c.emitted++; c.suppressed = 0L; }
        else { c.suppressed++; c.suppressedTotal++; }
        return new Ticket(++sequence, now, event, status, length, emit, suppressed);
    }

    /** Called on the existing route worker before executing the original callback body. */
    public synchronized Handled handled(Ticket t, long now, boolean exactWrapper) {
        Counters c = counters[t.event.ordinal()];
        long delay = Math.max(0L, now - t.receivedAt);
        c.handled++;
        c.maxQueueDelay = Math.max(c.maxQueueDelay, delay);
        boolean anomaly = delay >= SLOW_QUEUE_MS || !exactWrapper;
        boolean anomalyDue = anomaly && (c.lastAnomaly < 0L || now < c.lastAnomaly
                || now - c.lastAnomaly >= 1_000L);
        if (anomalyDue) c.lastAnomaly = now;
        boolean emit = t.logReceipt || anomalyDue;
        String detail = "";
        if (emit) {
            detail = "callback_id=" + t.id + ", event=" + t.event
                    + ", received_ms=" + t.receivedAt + ", handled_ms=" + now
                    + ", queue_delay_ms=" + delay + ", status=" + t.status
                    + ", length=" + t.length + ", received_total=" + c.received
                    + ", handled_total=" + c.handled + ", errors_total=" + c.errors
                    + ", suppressed_receipts=" + c.suppressed
                    + ", max_queue_delay_ms=" + c.maxQueueDelay;
            c.maxQueueDelay = 0L;
        }
        return new Handled(emit, delay, detail);
    }

    /** Cumulative counters remain useful when the last burst has no subsequent sample. */
    public synchronized String snapshot() {
        long received = 0L, handled = 0L, suppressed = 0L, errors = 0L;
        for (Counters c : counters) {
            received += c.received; handled += c.handled;
            suppressed += c.suppressedTotal; errors += c.errors;
        }
        return "callbacks_received=" + received + ", callbacks_handled=" + handled
                + ", callbacks_unhandled=" + Math.max(0L, received - handled)
                + ", callback_errors=" + errors + ", callback_receipts_suppressed=" + suppressed;
    }
}
