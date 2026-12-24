/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dezz.status.widget.phone.transport.v2;

/** One wrapper's bounded, monotonic connection-attempt facts. No framework calls or peer data. */
public final class AncsConnectionAttemptV2 {
    // KX11 repeatedly reported the first status 133 about 30 s from the original call,
    // even after same-wrapper retries. These are bounds for one probe, not a platform timeout.
    private static final long SLOW_RESPONSE_MIN_MS = 29_000L;
    private static final long SINGLE_CALL_PROBE_MS = 32_000L;
    static final long MAX_LATE_SUCCESS_MS = SINGLE_CALL_PROBE_MS - SLOW_RESPONSE_MIN_MS;
    // Direct call after update or its single eligible slow-133 successor. Keep normal deadlines.
    private static final long REPLACEMENT_CHECK_MS = 3_000L;
    private boolean replacementCheck;
    private long replacementCheckedAt = -1L;
    private long advancedByMs;
    private BleRouteToken extendedScan;
    private long originalWakeAt;
    private volatile boolean connectionReceived;
    private long queuedSuccessAt = -1L;
    private BleRouteToken yieldedDeadline;
    private boolean queuedReceiptExpired;
    private boolean singleCallProbe;
    private boolean repeatedTimeoutSeries;
    private BleRouteToken presenceWindow;
    private long scanStartedAt = -1L;
    private BleRouteToken advertisedRetry;
    private long advertisedAt = -1L;
    private boolean probeFailurePending;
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
        singleCallProbe = false;
        presenceWindow = null;
        scanStartedAt = -1L;
        if (!current.equals(advertisedRetry)) advertisedRetry = null;
        replacementCheck = false;
        probeFailurePending = false;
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
    public synchronized void callback(int status, long receivedAt, long handledAt) {
        connectionReceived = true;
        if (status == 0 && receivedAt == queuedSuccessAt) queuedSuccessAt = -1L;
        callbackCount = increment(callbackCount);
        lastStatus = status;
        lastReceivedAt = receivedAt;
        lastHandledAt = handledAt;
        if (status == 0) probeFailurePending = false;
        if (status != 0 && initialFailureStatus < 0) initialFailureStatus = status;
    }

    public boolean hasStarted() { return startedAt >= 0L; }

    /** Binder receipt can precede worker dispatch. Never infer connection state from this flag. */
    public synchronized void noteConnectionReceipt() {
        connectionReceived = true;
        queuedReceiptExpired = false;
    }

    /** Exact wrapper only. Receipt is a scheduling hint, never authorization or readiness. */
    public synchronized void noteConnectedReceipt(long receivedAt) {
        connectionReceived = true;
        queuedReceiptExpired = false;
        queuedSuccessAt = receivedAt;
    }

    /**
     * A CONNECTED callback can be queued behind the timer, even after a public 133.
     * Yield just once for the exact accepted attempt. A lost dispatch or duplicates
     * must never cancel the deadline, prove registration or renew the retry budget.
     */
    public synchronized boolean yieldToQueuedSuccess(BleRouteToken expected, long deadline) {
        if (!startedFor(expected) || !"accepted".equals(callResult) || queuedSuccessAt < startedAt
                || queuedSuccessAt > deadline) return false;
        if (expected.equals(yieldedDeadline)) {
            // Keep the history of receipt. Stop suppressing recovery if it never dispatched.
            queuedSuccessAt = -1L;
            queuedReceiptExpired = true;
            return false;
        }
        yieldedDeadline = expected;
        return true;
    }

    /** A Classic presence hint must not close or reassert ahead of that dispatch. */
    public synchronized boolean connectedReceiptPending() {
        return hasStarted() && queuedSuccessAt >= startedAt;
    }

    /** Serialize the final decision with Binder receipt. Never hold this lock across GATT I/O. */
    public synchronized boolean tryStartReassert(BleRouteToken current, long now) {
        if (firstResponseQueued()) return false;
        started(current, now, true);
        return true;
    }

    public void beginReplacementCheck() {
        replacementCheck = !singleCallProbe && attempts == 1 && reassertCalls == 0
                && !connectionReceived && "accepted".equals(callResult);
    }

    public long timerDelayMillis(BleRouteToken expected, long now, long requested) {
        // The deadline belongs to the actual connectGatt call, not the later scan,
        // worker execution, retry jitter, advertisement or duplicated error.
        if (waitingForPresence(expected) && now >= firstStartedAt) {
            return Math.max(0L, SINGLE_CALL_PROBE_MS - (now - firstStartedAt));
        }
        if (!replacementCheck || !startedFor(expected) || now < startedAt) return requested;
        return Math.min(requested, Math.max(0L, REPLACEMENT_CHECK_MS - (now - startedAt)));
    }

    /**
     * Only after the usual registration check on the first direct call of a new owner.
     * Keep its existing scan receptive to fresh bonded advertisements. Defer the blind
     * connect() timer through the observed slow-response window on this exact scan.
     */
    public boolean beginPresenceWindow(BleRouteToken scan, long now) {
        if (scan == null || token == null || !token.sameOwner(scan) || token.operationId >= scan.operationId
                || singleCallProbe || connectionReceived || presenceWindow != null
                || (!repeatedTimeoutSeries && (attempts != 1 || reassertCalls != 0))
                || !"accepted".equals(callResult) || now < firstStartedAt
                || now - firstStartedAt >= SINGLE_CALL_PROBE_MS) return false;
        repeatedTimeoutSeries = true;
        presenceWindow = scan;
        return true;
    }

    public boolean waitingForPresence(BleRouteToken expected) {
        return presenceWindow != null && presenceWindow.equals(expected);
    }

    public boolean repeatedTimeoutSeries() { return repeatedTimeoutSeries; }

    /** Count only the interval after startScan returned on the exact retained owner. */
    public void presenceScanStarted(BleRouteToken scan, long now) {
        if (waitingForPresence(scan) && scanStartedAt < 0L && !connectionReceived
                && now >= firstStartedAt) scanStartedAt = now;
    }

    /** Called after the adapter checked timestamp, bond and identity, before issuing connect(). */
    public void presenceWake(BleRouteToken scan, BleRouteToken retry, long observed) {
        if (waitingForPresence(scan) && scan.sameOwner(retry) && retry.operationId > scan.operationId
                && scanStartedAt >= 0L && observed >= scanStartedAt && !connectionReceived) {
            advertisedRetry = retry;
            advertisedAt = observed;
        }
    }

    long priorScanMillis(BleRouteToken expected) {
        if (!firstResponseIsSlow133() || !waitingForPresence(expected)
                || scanStartedAt < 0L || lastReceivedAt <= scanStartedAt) return 0L;
        return lastReceivedAt - scanStartedAt;
    }

    /** A recent signal is a scheduling hint. The callback still belongs to the wrapper. */
    boolean failedNearAdvertisement(BleRouteToken expected) {
        return advertisedRetry != null && advertisedRetry.equals(expected) && startedFor(expected)
                && "accepted".equals(callResult) && callbackCount == 1 && lastStatus == 133
                && advertisedAt <= startedAt && lastReceivedAt >= startedAt
                && lastReceivedAt - advertisedAt <= 3_000L;
    }

    /** This earlier observation may not itself expire a live connect or wake it via Classic. */
    public boolean takeReplacementCheck(BleRouteToken expected, long now) {
        if (!replacementCheck || !startedFor(expected) || now - startedAt < REPLACEMENT_CHECK_MS) {
            return false;
        }
        replacementCheck = false;
        if (connectionReceived || singleCallProbe) return false;
        replacementCheckedAt = now;
        return true;
    }

    /** Call only with fresh, positive registration proof; recheck for a racing receipt. */
    public boolean advanceRegisteredRecovery(BleRouteToken expected, long now, long timeoutMillis) {
        if (!startedFor(expected) || connectionReceived || singleCallProbe || attempts != 1
                || replacementCheckedAt < 0L || now < replacementCheckedAt) return false;
        replacementCheckedAt = -1L;
        advancedByMs = remainingMillis(expected, now, timeoutMillis);
        return true;
    }

    /** A Classic edge must leave the one early, positively registered LE scan intact. */
    public boolean replacementScan(BleRouteToken scan) {
        return advancedByMs > 0L && attempts == 1 && reassertCalls == 0 && callbackCount == 0
                && scan != null && token != null && token.sameOwner(scan)
                && scan.operationId > token.operationId;
    }

    /**
     * Use the time already reserved for the first wake on KX11 for an actual LE search.
     * The fallback is still at connectGatt + 8 s + 1 s, independent of worker delay.
     * An exact connectable result or a connection callback always wins over this timer.
     */
    public long preferEnrolledPresence(BleRouteToken scan, long now, long requested) {
        if (!replacementScan(scan) || connectionReceived || now < firstStartedAt
                || extendedScan != null || requested < 0L) return requested;
        long remaining = AndroidCentralRoute.CONNECT_TIMEOUT_MS
                + AndroidCentralRoute.FIRST_REGISTERED_REASSERT_MS - (now - firstStartedAt);
        if (remaining <= requested) return requested;
        extendedScan = scan;
        originalWakeAt = now + requested;
        return remaining;
    }

    /** If the scanner rejected this optional window, restore the old wake, not a new budget. */
    public long scannerFailureDelay(BleRouteToken scan, long now) {
        if (extendedScan == null || !extendedScan.equals(scan) || !replacementScan(scan)
                || connectionReceived || now < firstStartedAt || originalWakeAt < 0L) return -1L;
        long remaining = Math.max(0L, originalWakeAt - now);
        originalWakeAt = -1L;
        return remaining;
    }

    public synchronized boolean firstResponseQueued() {
        return attempts > 0 && connectionReceived && callbackCount == 0 && !queuedReceiptExpired;
    }

    /** A synchronous rejection of an early wake does not cancel the original connectGatt. */
    public long rejectedWakeDelayMillis(BleRouteToken expected, long now, long timeoutMillis) {
        if (!startedFor(expected) || now < startedAt) return 0L;
        return Math.max(0L, firstRetryAdvance(timeoutMillis) - (now - startedAt));
    }

    private long firstRetryAdvance(long timeoutMillis) {
        if (advancedByMs <= 0L || attempts != 2 || reassertCalls != 1 || callbackCount != 0) return 0L;
        // Exact LE presence can end the first scan immediately.
        // Keep at least the nominal 8 + 1 + 8 s, even then.
        long firstRetryAt = timeoutMillis + AndroidCentralRoute.FIRST_REGISTERED_REASSERT_MS;
        // A longer search already consumed part or all of the credit. Do not count it twice.
        long unspent = firstRetryAt - (startedAt - firstStartedAt);
        return Math.max(extendedScan == null ? advancedByMs : 0L, unspent);
    }

    public void beginSingleCallProbe() {
        singleCallProbe = attempts == 1 && reassertCalls == 0 && callbackCount == 0;
    }

    public boolean firstResponseIsSlow133() {
        long age = lastReceivedAt - firstStartedAt;
        return firstStartedAt >= 0L && callbackCount == 1 && lastStatus == 133
                && age >= SLOW_RESPONSE_MIN_MS && age < SINGLE_CALL_PROBE_MS;
    }

    /** Remaining time on the first public call's clock, never on a retry or callback clock. */
    public long lateSuccessRemainingMillis(BleRouteToken owner, long now) {
        if (token == null || !token.sameOwner(owner) || firstStartedAt < 0L || now < firstStartedAt) {
            return 0L;
        }
        return Math.max(0L, SINGLE_CALL_PROBE_MS - (now - firstStartedAt));
    }

    /** Only for a first slow failure after an accepted ordinary reassertion. */
    public long slow133WaitMillis(BleRouteToken owner, long now) {
        if (!firstResponseIsSlow133() || singleCallProbe || repeatedTimeoutSeries
                || callbackPredatesAttempt(lastReceivedAt) || !"accepted".equals(callResult)
                || now < lastReceivedAt || reassertCalls == 0) return 0L;
        return lateSuccessRemainingMillis(owner, now);
    }

    /** Keep accepting late success up to the original absolute deadline, even on duplicate 133. */
    public boolean holdProbeFailure() {
        if ((singleCallProbe || repeatedTimeoutSeries) && firstResponseIsSlow133()) {
            probeFailurePending = true;
        }
        return probeFailurePending;
    }

    public boolean probeFailurePending() { return probeFailurePending; }

    /** Actual connect() invocations on the same wrapper owner; unknown/mismatched is not zero. */
    public int reassertCallsFor(BleRouteToken expectedOwner) {
        return token != null && token.sameOwner(expectedOwner) && hasStarted()
                ? reassertCalls : -1;
    }

    public boolean startedFor(BleRouteToken expected) {
        return token != null && token.equals(expected) && hasStarted();
    }

    public boolean expired(BleRouteToken expected, long now, long timeoutMillis) {
        return remainingMillis(expected, now, timeoutMillis) == 0L;
    }

    public long remainingMillis(BleRouteToken expected, long now, long timeoutMillis) {
        if (!startedFor(expected) || now < startedAt) return -1L;
        long budget = singleCallProbe ? SINGLE_CALL_PROBE_MS : timeoutMillis;
        // A late advertisement may have just woken the sole wrapper. Neither
        // the original wait nor that accepted call's deadline may be shortened.
        if (repeatedTimeoutSeries && probeFailurePending) {
            budget = Math.max(budget, SINGLE_CALL_PROBE_MS - (startedAt - firstStartedAt));
        }
        // Move the first same-wrapper wake earlier without moving the next one earlier.
        // KX11 3.8.8 connected 16.833 s after connectGatt. The callback has no attempt ID.
        budget += firstRetryAdvance(timeoutMillis);
        return Math.max(0L, budget - (now - startedAt));
    }

    public boolean callbackPredatesAttempt(long receivedAt) {
        return startedAt >= 0L && receivedAt >= 0L && receivedAt < startedAt;
    }

    /** Observed before the callback reducer. Ages stop at receipt, excluding queue delay. */
    public String failureTiming(long receivedAt) {
        return "first_call_to_rx_ms=" + age(receivedAt, firstStartedAt)
                + ", last_call_to_rx_ms=" + age(receivedAt, startedAt)
                + ", connect_calls=" + attempts + ", reassert_calls=" + reassertCalls
                + ", prior_connection_callbacks=" + callbackCount
                + ", predates_last_call=" + callbackPredatesAttempt(receivedAt)
                + ", attribution=wrapper_only";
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
                + (advancedByMs > 0L ? ", replacement_advanced_ms=" + advancedByMs : "")
                + (singleCallProbe ? ", single_call_probe=true, probe_failure_pending=" + probeFailurePending : "")
                + (repeatedTimeoutSeries ? ", slow_series_presence=true, awaiting_late_success="
                        + probeFailurePending : "")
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
