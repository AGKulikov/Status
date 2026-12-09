/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dezz.status.widget.phone.transport.v2;

/** One wrapper's bounded, monotonic connection-attempt facts. No framework calls or peer data. */
public final class AncsConnectionAttemptV2 {
    private BleRouteToken token;
    private long startedAt = -1L;
    private long firstStartedAt = -1L;
    private long returnedAt = -1L;
    private int attempts;
    private int reassertCalls;
    private int callbackCount;
    private int initialFailureStatus = -1;
    private int lastStatus = -1;
    private long lastReceivedAt = -1L;
    private long lastHandledAt = -1L;
    private String callResult = "not_started";

    /** Called immediately before the actual connectGatt/connect invocation, including retries. */
    public void started(BleRouteToken current, long now, boolean reassert) {
        if (current == null || now < 0L) throw new IllegalArgumentException("attempt identity/time");
        token = current;
        startedAt = now;
        if (firstStartedAt < 0L) firstStartedAt = now;
        returnedAt = -1L;
        attempts = increment(attempts);
        if (reassert) reassertCalls = increment(reassertCalls);
        callResult = "in_call";
    }

    public void returned(boolean accepted) {
        returned(accepted, -1L);
    }

    public void returned(boolean accepted, long now) {
        returnedAt = startedAt >= 0L && now >= startedAt ? now : -1L;
        callResult = accepted ? "accepted" : "rejected";
    }

    public void threw() { threw(-1L); }

    public void threw(long now) {
        returnedAt = startedAt >= 0L && now >= startedAt ? now : -1L;
        callResult = "exception";
    }

    /** Callback receipt is an observation of the wrapper, never proof of which attempt caused it. */
    public void callback(int status, long receivedAt, long handledAt) {
        callbackCount = increment(callbackCount);
        lastStatus = status;
        lastReceivedAt = receivedAt;
        lastHandledAt = handledAt;
        if (status != 0 && initialFailureStatus < 0) initialFailureStatus = status;
    }

    public boolean hasStarted() { return startedAt >= 0L; }

    /** Actual connect() invocations on the same wrapper owner; unknown/mismatched is not zero. */
    public int reassertCallsFor(BleRouteToken expectedOwner) {
        return token != null && token.sameOwner(expectedOwner) && hasStarted()
                ? reassertCalls : -1;
    }

    public boolean startedFor(BleRouteToken expected) {
        return token != null && token.equals(expected) && hasStarted();
    }

    public boolean expired(BleRouteToken expected, long now, long timeoutMillis) {
        return startedFor(expected) && now >= startedAt
                && now - startedAt >= Math.max(0L, timeoutMillis);
    }

    public long remainingMillis(BleRouteToken expected, long now, long timeoutMillis) {
        if (!startedFor(expected) || now < startedAt) return -1L;
        return Math.max(0L, timeoutMillis - (now - startedAt));
    }

    public boolean callbackPredatesAttempt(long receivedAt) {
        return startedAt >= 0L && receivedAt >= 0L && receivedAt < startedAt;
    }

    public String snapshot(long now) {
        return "attempt_ref=" + (token == null ? "none" : token)
                + ", owner_first_call_elapsed_ms=" + firstStartedAt
                + ", owner_first_call_age_ms=" + age(now, firstStartedAt)
                + ", attempt_started_elapsed_ms=" + startedAt
                + ", call_returned_elapsed_ms=" + returnedAt
                + ", call_duration_ms=" + age(returnedAt, startedAt)
                + ", attempt_age_ms=" + age(now, startedAt)
                + ", connect_calls=" + attempts + ", reassert_calls=" + reassertCalls
                + ", call_result=" + callResult + ", connection_callbacks=" + callbackCount
                + ", initial_failure_status=" + initialFailureStatus + ", last_status=" + lastStatus
                + ", last_callback_received_age_ms=" + age(now, lastReceivedAt)
                + ", last_callback_handled_age_ms=" + age(now, lastHandledAt)
                + ", callback_predates_attempt=" + callbackPredatesAttempt(lastReceivedAt)
                + ", callback_attempt_attribution=wrapper_only";
    }

    private static long age(long now, long then) {
        return then < 0L || now < then ? -1L : now - then;
    }

    private static int increment(int value) {
        return value == Integer.MAX_VALUE ? value : value + 1;
    }
}
