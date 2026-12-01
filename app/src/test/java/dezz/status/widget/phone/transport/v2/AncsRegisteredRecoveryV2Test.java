/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import org.junit.Test;
import static org.junit.Assert.*;

/** Field-derived reducer regressions; the adapter/attempt time guards are checked separately. */
public final class AncsRegisteredRecoveryV2Test {
    private static AndroidCentralRoute.State fresh() {
        AndroidCentralRoute.State s = AndroidCentralRoute.start(new IphoneTransportStartRequest(
                new BleRouteEpoch(11, 13), "AA:BB:CC:DD:EE:FF",
                "11111111-1111-1111-1111-111111111111", true, 0,
                IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY)).state;
        return AndroidCentralRoute.startupQuietElapsed(s, s.expected, true).state;
    }
    private static boolean has(BleRouteTransition<AndroidCentralRoute.State> t, BleRouteEffect.Type type) {
        for (BleRouteEffect e : t.effects) if (e.type == type) return true;
        return false;
    }
    private static AndroidCentralRoute.State failed() {
        AndroidCentralRoute.State s = fresh();
        return AndroidCentralRoute.registeredConnectionError133(s, s.expected).state;
    }

    @Test public void freshPresenceCannotSpendBudgetOrReplaceDeadline() {
        AndroidCentralRoute.State s = fresh();
        BleRouteTransition<AndroidCentralRoute.State> t = AndroidCentralRoute.selectedPhonePresent(s);
        assertFalse(t.accepted); assertSame(s, t.state); assertTrue(t.effects.isEmpty());
        assertEquals(0, s.sameOwnerReassertions);
        assertFalse(s.connectionError133);
    }

    @Test public void expiredPresenceCanPromptOnlyTheExistingOwner() {
        AndroidCentralRoute.State s = fresh();
        BleRouteTransition<AndroidCentralRoute.State> t = AndroidCentralRoute.selectedPhonePresent(s, true);
        assertTrue(t.accepted); assertEquals(s.activeOwnerId, t.state.activeOwnerId);
        assertTrue(has(t, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertFalse(has(t, BleRouteEffect.Type.CONNECT_GATT));
        assertFalse(has(t, BleRouteEffect.Type.CLOSE_GATT));
    }

    @Test public void duplicated133WhileWaitingCannotConsumeTheScheduledAttempt() {
        AndroidCentralRoute.State s = failed();
        BleRouteToken deadline = s.expected;
        for (int i = 0; i < 8; i++) {
            BleRouteTransition<AndroidCentralRoute.State> t = AndroidCentralRoute.registeredConnectionError133(s, s.expected);
            assertTrue(t.accepted); assertTrue(t.effects.isEmpty());
            assertEquals(deadline, t.state.expected);
            assertEquals(1, t.state.sameOwnerReassertions);
            assertEquals(0, t.state.post133Reassertions);
            s = t.state;
        }
    }

    @Test public void field133ThenOneReassertAndSilenceRetiresBeforeReplacement() {
        AndroidCentralRoute.State waiting = failed();
        long oldOwner = waiting.activeOwnerId;
        BleRouteTransition<AndroidCentralRoute.State> attempt = AndroidCentralRoute.sameOwnerReassertElapsed(waiting, waiting.expected);
        assertTrue(has(attempt, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertEquals(1, attempt.state.post133Reassertions);
        BleRouteTransition<AndroidCentralRoute.State> retired = AndroidCentralRoute.deadline(attempt.state, attempt.state.expected);
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, retired.state.phase);
        assertTrue(has(retired, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(has(retired, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertFalse(AndroidCentralRoute.retryElapsed(retired.state, retired.state.expected, true).accepted);
        AndroidCentralRoute.State drained = AndroidCentralRoute.attemptTeardownComplete(retired.state, retired.state.expected).state;
        BleRouteTransition<AndroidCentralRoute.State> next = AndroidCentralRoute.retryElapsed(drained, drained.expected, true);
        assertTrue(has(next, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertNotEquals(oldOwner, next.state.activeOwnerId);
        assertFalse(next.state.connectionError133); assertEquals(0, next.state.post133Reassertions);
    }

    @Test public void successfulCallbackClearsRecoveryAndStaleDeadlineCannotRetire() {
        AndroidCentralRoute.State waiting = failed();
        AndroidCentralRoute.State attempt = AndroidCentralRoute.sameOwnerReassertElapsed(waiting, waiting.expected).state;
        BleRouteToken stale = attempt.expected;
        BleRouteTransition<AndroidCentralRoute.State> connected = AndroidCentralRoute.connected(attempt, stale, true);
        assertEquals(AndroidCentralRoute.Phase.DISCOVERING, connected.state.phase);
        assertFalse(connected.state.connectionError133); assertEquals(0, connected.state.post133Reassertions);
        assertTrue(has(connected, BleRouteEffect.Type.CANCEL_DEADLINE));
        assertFalse(AndroidCentralRoute.deadline(connected.state, stale).accepted);
        assertFalse(AndroidCentralRoute.sameOwnerReassertElapsed(connected.state, waiting.expected).accepted);
    }

    @Test public void connectedWhileWaitingCancelsRetryWithoutNewConnect() {
        AndroidCentralRoute.State waiting = failed();
        BleRouteTransition<AndroidCentralRoute.State> connected = AndroidCentralRoute.connected(waiting, waiting.expected, true);
        assertEquals(AndroidCentralRoute.Phase.DISCOVERING, connected.state.phase);
        assertFalse(connected.state.connectionError133);
        assertFalse(has(connected, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertTrue(has(connected, BleRouteEffect.Type.CANCEL_DEADLINE));
    }

    @Test public void merePositiveRegistrationRetainsItsExistingLongerBudget() {
        AndroidCentralRoute.State s = fresh();
        for (int i = 0; i < 2; i++) {
            BleRouteTransition<AndroidCentralRoute.State> t = AndroidCentralRoute.registeredSilentConnection(s, s.expected);
            assertEquals(AndroidCentralRoute.Phase.WAIT_REASSERT, t.state.phase);
            assertFalse(t.state.connectionError133); assertFalse(has(t, BleRouteEffect.Type.CLOSE_GATT));
            s = AndroidCentralRoute.sameOwnerReassertElapsed(t.state, t.state.expected).state;
        }
        BleRouteTransition<AndroidCentralRoute.State> wait = AndroidCentralRoute.registeredSilentConnection(s, s.expected);
        assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION, wait.state.phase);
        assertFalse(has(wait, BleRouteEffect.Type.CLOSE_GATT));
    }

    @Test public void late133InSilentWaitDoesNotConsumeAnUnissuedAttempt() {
        AndroidCentralRoute.State s = fresh();
        s = AndroidCentralRoute.registeredSilentConnection(s, s.expected).state;
        BleRouteToken expected = s.expected;
        BleRouteTransition<AndroidCentralRoute.State> observed = AndroidCentralRoute.registeredConnectionError133(s, s.expected);
        assertTrue(observed.accepted); assertTrue(observed.effects.isEmpty());
        assertEquals(expected, observed.state.expected); assertTrue(observed.state.connectionError133);
        assertEquals(0, observed.state.post133Reassertions);
        AndroidCentralRoute.State attempted = AndroidCentralRoute.sameOwnerReassertElapsed(observed.state, expected).state;
        assertEquals(1, attempted.post133Reassertions);
        assertTrue(has(AndroidCentralRoute.registeredSilentConnection(attempted, attempted.expected), BleRouteEffect.Type.CLOSE_GATT));
    }

    @Test public void presenceMayAdvanceWaiting133RetryButNotItsFreshConnect() {
        AndroidCentralRoute.State s = failed();
        BleRouteTransition<AndroidCentralRoute.State> wake = AndroidCentralRoute.selectedPhonePresent(s);
        assertTrue(has(wake, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertEquals(1, wake.state.post133Reassertions);
        assertFalse(AndroidCentralRoute.selectedPhonePresent(wake.state).accepted);
        assertTrue(has(AndroidCentralRoute.deadline(wake.state, wake.state.expected), BleRouteEffect.Type.CLOSE_GATT));
    }

    @Test public void unprovenTimeoutNeverGetsTheKnown133RetirementShortcut() {
        AndroidCentralRoute.State s = fresh();
        for (int i = 0; i < 8; i++) {
            BleRouteTransition<AndroidCentralRoute.State> t = AndroidCentralRoute.deadline(s, s.expected);
            assertFalse(t.state.connectionError133);
            assertFalse(has(t, BleRouteEffect.Type.CLOSE_GATT));
            assertFalse(has(t, BleRouteEffect.Type.CONNECT_GATT));
            s = AndroidCentralRoute.systemConnectionRecoveryElapsed(t.state, t.state.expected).state;
        }
    }

    @Test public void cancelledUndispatchedWaiterFailsWithoutNativeCloseOrRetry() {
        AndroidCentralRoute.State s = fresh();
        BleRouteTransition<AndroidCentralRoute.State> t =
                AndroidCentralRoute.connectionAttemptNotStarted(s, s.expected);
        assertTrue(t.accepted); assertEquals(AndroidCentralRoute.Phase.FAILED, t.state.phase);
        assertEquals(0, t.state.activeOwnerId); assertNull(t.state.expected);
        assertTrue(has(t, BleRouteEffect.Type.REPORT_ERROR));
        assertTrue(has(t, BleRouteEffect.Type.CANCEL_DEADLINE));
        assertFalse(has(t, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(has(t, BleRouteEffect.Type.ARM_RETRY));
        assertFalse(has(t, BleRouteEffect.Type.CONNECT_GATT));
        assertFalse(AndroidCentralRoute.connected(t.state, s.expected, true).accepted);
        assertFalse(AndroidCentralRoute.connectionAttemptNotStarted(t.state, s.expected).accepted);
    }
}
