/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

/** One passive transaction, no packets, app IDs, UID map, timers or transport decisions. */
public final class AncsRequestDiagnosticsV2 {
    public interface Sink { void append(Stage stage, String detail); }
    public enum Stage { DEFERRED, DISPATCHED, WRITE_RESULT, DATA_SOURCE, COMPLETED, CANCELLED, DEADLINE }

    private final Sink sink;
    private final AncsDiagnosticRateLimitV2 rate = new AncsDiagnosticRateLimitV2();
    private AncsRequestTokenV2 request;
    private long observed = -1L, selected = -1L, dispatched = -1L, writeResult = -1L;
    private long firstData = -1L, lastData = -1L, replayAtSelection;
    private long fragments, bytes, deferred, sinkFailures, suppressedTotal;
    private int writeStatus = -1, synchronousRejects;
    private boolean deadlineObserved;

    public AncsRequestDiagnosticsV2(Sink sink) { this.sink = sink; }

    /** Selection is folded into the first dispatch/defer record instead of an extra log line. */
    public void begin(AncsRequestTokenV2 token, AncsConsumerCoreV2.DiagnosticSnapshot queue,
                      long now) {
        reset();
        if (token == null) return;
        request = token;
        selected = now;
        if (queue != null && token.equals(queue.request)) {
            observed = queue.observedAtMillis;
            replayAtSelection = queue.replay;
        }
    }

    public void record(Stage stage, AncsRequestTokenV2 token, int value,
                       AncsConsumerCoreV2.DiagnosticSnapshot queue, long now) {
        if (stage == null || request == null || !request.equals(token)) return;
        switch (stage) {
            case DEFERRED:
                deferred = add(deferred, 1L);
                synchronousRejects = Math.max(synchronousRejects, value);
                break;
            case DISPATCHED: if (dispatched < 0L) dispatched = now; break;
            case WRITE_RESULT: writeResult = now; writeStatus = value; break;
            case DATA_SOURCE:
                if (firstData < 0L) firstData = now;
                lastData = now;
                fragments = add(fragments, 1L);
                bytes = add(bytes, Math.max(0, value));
                break;
            case DEADLINE: deadlineObserved = true; break;
            default: break;
        }
        emit(stage, queue, now);
        if (stage == Stage.COMPLETED || stage == Stage.CANCELLED) reset();
    }

    /** Data Source has no request ID on the wire; attribution is to the sole current request. */
    public void fragment(AncsSessionTokenV2 session, int length,
                         AncsConsumerCoreV2.DiagnosticSnapshot queue, long now) {
        if (request == null || !request.session.equals(session)) return;
        record(Stage.DATA_SOURCE, request, length, queue, now);
    }

    public void reset() {
        request = null;
        observed = selected = dispatched = writeResult = firstData = lastData = -1L;
        fragments = bytes = deferred = replayAtSelection = 0L;
        writeStatus = -1;
        synchronousRejects = 0;
        deadlineObserved = false;
    }

    public long sinkFailures() { return sinkFailures; }

    private void emit(Stage stage, AncsConsumerCoreV2.DiagnosticSnapshot queue, long now) {
        // Fixed enum keys: <= 7 records/second, independent of burst size/request IDs. Totals
        // still advance when a record is coalesced. The completion carries all request timings.
        long suppressed = rate.acquire(stage.name(), now, 1_000L);
        if (suppressed < 0L) { suppressedTotal = add(suppressedTotal, 1L); return; }
        if (sink == null) return;
        // close() clears the core before returning its cancellation effects. That empty or
        // replacement-session snapshot is unknown for this request, never evidence of no queue.
        if (queue != null && !request.session.equals(queue.session)) queue = null;
        String detail = "ancs_request stage=" + stage + ", request=" + request
                + ", observed_ms=" + observed + ", selected_ms=" + selected
                + ", dispatched_ms=" + dispatched + ", write_result_ms=" + writeResult
                + ", first_ds_ms=" + firstData + ", last_ds_ms=" + lastData
                + ", now_ms=" + now + ", source_to_selected_ms=" + age(observed, selected)
                + ", att_wait_ms=" + age(selected, dispatched)
                + ", write_callback_ms=" + age(dispatched, writeResult)
                + ", dispatch_to_first_ds_ms=" + age(dispatched, firstData)
                + ", response_wait_ms=" + age(writeResult, firstData)
                + ", source_age_ms=" + age(observed, now)
                + ", ds_before_write_callback=" + (firstData >= 0L
                    && (writeResult < 0L || firstData < writeResult))
                + ", write_status=" + writeStatus + ", fragments=" + fragments
                + ", bytes=" + bytes + ", deferred=" + deferred
                + ", synchronous_rejects=" + synchronousRejects
                + ", early=" + (queue == null ? -1 : queue.early)
                + ", pending_notifications=" + (queue == null ? -1 : queue.notifications)
                + ", pending_app_names=" + (queue == null ? -1 : queue.appNames)
                + ", replay_since_selected=" + (queue == null ? -1L
                    : age(replayAtSelection, queue.replay))
                + ", deadline_observed=" + deadlineObserved
                + ", timing_origin=handler, ds_attribution=sole_current_request, suppressed=" + suppressed
                + ", suppressed_total=" + suppressedTotal + ", sink_failures=" + sinkFailures;
        try { sink.append(stage, detail); }
        catch (Throwable ignored) { sinkFailures = add(sinkFailures, 1L); }
    }

    private static long age(long start, long end) {
        return start < 0L || end < start ? -1L : end - start;
    }

    private static long add(long current, long value) {
        return Long.MAX_VALUE - current < value ? Long.MAX_VALUE : current + value;
    }
}
