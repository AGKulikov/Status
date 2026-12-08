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
    private static AndroidCentralRoute.State silentSystemWait() {
        AndroidCentralRoute.State s = fresh();
        for (int i = 0; i < 2; i++) {
            s = AndroidCentralRoute.registeredSilentConnection(s, s.expected).state;
            s = AndroidCentralRoute.systemConnectionRecoveryElapsed(s, s.expected).state;
        }
        return AndroidCentralRoute.registeredSilentConnection(s, s.expected).state;
    }

    @Test public void earlyRegisteredScanRetainsOwnerAndCountsOnlyIssuedReassertions() {
        AndroidCentralRoute.State s = fresh();
        long owner = s.activeOwnerId;
        long nextOwner = s.nextOwnerId;
        long[] delays = {1000L, 3000L, 5000L};
        for (int i = 0; i < delays.length; i++) {
            BleRouteTransition<AndroidCentralRoute.State> wait =
                    AndroidCentralRoute.registeredSilentConnection(s, s.expected);
            assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION, wait.state.phase);
            assertEquals(i, wait.state.sameOwnerReassertions);
            assertTrue(has(wait, BleRouteEffect.Type.START_SCAN));
            assertFalse(has(wait, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
            assertFalse(has(wait, BleRouteEffect.Type.CLOSE_GATT));
            for (BleRouteEffect e : wait.effects) {
                if (e.type == BleRouteEffect.Type.ARM_RETRY) assertEquals(delays[i], e.delayMillis);
            }
            BleRouteTransition<AndroidCentralRoute.State> retry = i % 2 == 0
                    ? AndroidCentralRoute.systemConnectionAdvertisement(wait.state, wait.state.expected)
                    : AndroidCentralRoute.systemConnectionRecoveryElapsed(wait.state, wait.state.expected);
            assertTrue(has(retry, BleRouteEffect.Type.STOP_SCAN));
            assertTrue(has(retry, BleRouteEffect.Type.REASSERT_SAME_GATT));
            assertEquals(i + 1, retry.state.sameOwnerReassertions);
            assertEquals(owner, retry.state.activeOwnerId);
            assertEquals(nextOwner, retry.state.nextOwnerId);
            assertFalse(AndroidCentralRoute.systemConnectionAdvertisement(retry.state, wait.state.expected).accepted);
            assertFalse(AndroidCentralRoute.systemConnectionRecoveryElapsed(retry.state, wait.state.expected).accepted);
            s = retry.state;
        }
        BleRouteTransition<AndroidCentralRoute.State> retired =
                AndroidCentralRoute.registeredSilentConnection(s, s.expected);
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, retired.state.phase);
        assertTrue(has(retired, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(has(retired, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertFalse(AndroidCentralRoute.retryElapsed(retired.state, retired.state.expected, true).accepted);
    }

    @Test public void successfulConnectionDuringEarlyScanStopsScanAndRejectsBothLateTriggers() {
        AndroidCentralRoute.State s = fresh();
        s = AndroidCentralRoute.registeredSilentConnection(s, s.expected).state;
        BleRouteToken scan = s.expected;
        BleRouteTransition<AndroidCentralRoute.State> connected = AndroidCentralRoute.connected(s, scan, true);
        assertEquals(AndroidCentralRoute.Phase.DISCOVERING, connected.state.phase);
        assertTrue(has(connected, BleRouteEffect.Type.STOP_SCAN));
        assertTrue(has(connected, BleRouteEffect.Type.CANCEL_DEADLINE));
        assertFalse(has(connected, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertFalse(AndroidCentralRoute.systemConnectionAdvertisement(connected.state, scan).accepted);
        assertFalse(AndroidCentralRoute.systemConnectionRecoveryElapsed(connected.state, scan).accepted);
    }

    @Test public void radioOffDuringEarlyScanStopsScanAndRejectsLatePresence() {
        AndroidCentralRoute.State s = fresh();
        s = AndroidCentralRoute.registeredSilentConnection(s, s.expected).state;
        BleRouteToken scan = s.expected;
        BleRouteTransition<AndroidCentralRoute.State> off = AndroidCentralRoute.radioOff(s, s.epoch);
        assertTrue(has(off, BleRouteEffect.Type.STOP_SCAN));
        assertTrue(has(off, BleRouteEffect.Type.CANCEL_DEADLINE));
        assertEquals(AndroidCentralRoute.Phase.WAIT_RADIO, off.state.phase);
        assertFalse(AndroidCentralRoute.systemConnectionAdvertisement(off.state, scan).accepted);
        assertFalse(AndroidCentralRoute.systemConnectionRecoveryElapsed(off.state, scan).accepted);
    }

    @Test public void earlyScanRejectsForeignOwnerEpochAndOperation() {
        AndroidCentralRoute.State s = fresh();
        s = AndroidCentralRoute.registeredSilentConnection(s, s.expected).state;
        BleRouteToken scan = s.expected;
        BleRouteToken[] tokens = {
            new BleRouteToken(scan.mode, scan.epoch, scan.ownerId + 1, scan.operationId),
            new BleRouteToken(scan.mode, new BleRouteEpoch(98, 99), scan.ownerId, scan.operationId),
            new BleRouteToken(scan.mode, scan.epoch, scan.ownerId, scan.operationId + 1)
        };
        for (BleRouteToken stale : tokens) {
            assertFalse(AndroidCentralRoute.systemConnectionAdvertisement(s, stale).accepted);
            assertFalse(AndroidCentralRoute.systemConnectionRecoveryElapsed(s, stale).accepted);
        }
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

    @Test public void merePositiveRegistrationRetainsItsBudgetWithEarlyPresence() {
        AndroidCentralRoute.State s = fresh();
        for (int i = 0; i < 2; i++) {
            BleRouteTransition<AndroidCentralRoute.State> t = AndroidCentralRoute.registeredSilentConnection(s, s.expected);
            assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION, t.state.phase);
            assertTrue(has(t, BleRouteEffect.Type.START_SCAN));
            assertEquals(i, t.state.sameOwnerReassertions);
            assertFalse(t.state.connectionError133); assertFalse(has(t, BleRouteEffect.Type.CLOSE_GATT));
            s = AndroidCentralRoute.systemConnectionRecoveryElapsed(t.state, t.state.expected).state;
        }
        BleRouteTransition<AndroidCentralRoute.State> wait = AndroidCentralRoute.registeredSilentConnection(s, s.expected);
        assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION, wait.state.phase);
        assertFalse(has(wait, BleRouteEffect.Type.CLOSE_GATT));
    }

    @Test public void late133InEarlyPresenceWaitIssuesExactlyOneAttempt() {
        AndroidCentralRoute.State s = fresh();
        s = AndroidCentralRoute.registeredSilentConnection(s, s.expected).state;
        BleRouteToken expected = s.expected;
        BleRouteTransition<AndroidCentralRoute.State> observed =
                AndroidCentralRoute.registeredConnectionError133(s, expected);
        assertTrue(observed.accepted);
        assertTrue(has(observed, BleRouteEffect.Type.STOP_SCAN));
        assertTrue(has(observed, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertTrue(observed.state.connectionError133);
        assertEquals(1, observed.state.post133Reassertions);
        assertFalse(AndroidCentralRoute.systemConnectionRecoveryElapsed(observed.state, expected).accepted);
        assertTrue(has(AndroidCentralRoute.registeredSilentConnection(
                observed.state, observed.state.expected), BleRouteEffect.Type.CLOSE_GATT));
    }

    @Test public void late133WithoutIssuedCallProofRetainsConservativeRetry() {
        AndroidCentralRoute.State waiting = silentSystemWait();
        assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION, waiting.phase);
        BleRouteToken oldTimer = waiting.expected;
        // Android callbacks identify the wrapper, not the latest operation on that wrapper.
        BleRouteToken wrapper = new BleRouteToken(oldTimer.mode, oldTimer.epoch,
                oldTimer.ownerId, 1L);
        BleRouteTransition<AndroidCentralRoute.State> attempt =
                AndroidCentralRoute.registeredConnectionError133(waiting, wrapper);
        assertTrue(attempt.accepted);
        assertEquals(AndroidCentralRoute.Phase.CONNECTING, attempt.state.phase);
        assertTrue(attempt.state.connectionError133);
        assertEquals(1, attempt.state.post133Reassertions);
        assertEquals(waiting.activeOwnerId, attempt.state.activeOwnerId);
        assertEquals(waiting.nextOwnerId, attempt.state.nextOwnerId);
        assertTrue(attempt.state.expected.operationId > oldTimer.operationId);
        assertEquals(4, attempt.effects.size());
        assertEquals(BleRouteEffect.Type.CANCEL_DEADLINE, attempt.effects.get(0).type);
        assertEquals(oldTimer, attempt.effects.get(0).token);
        assertEquals(BleRouteEffect.Type.STOP_SCAN, attempt.effects.get(1).type);
        assertEquals(BleRouteEffect.Type.REASSERT_SAME_GATT, attempt.effects.get(2).type);
        assertEquals(attempt.state.expected, attempt.effects.get(2).token);
        assertEquals(BleRouteEffect.Type.ARM_DEADLINE, attempt.effects.get(3).type);
        assertEquals(8000L, attempt.effects.get(3).delayMillis);
        assertFalse(has(attempt, BleRouteEffect.Type.CONNECT_GATT));
        assertFalse(has(attempt, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertFalse(has(attempt, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(AndroidCentralRoute.systemConnectionRecoveryElapsed(attempt.state, oldTimer).accepted);
        assertFalse(AndroidCentralRoute.systemConnectionAdvertisement(attempt.state, oldTimer).accepted);
        assertFalse(AndroidCentralRoute.deadline(attempt.state, oldTimer).accepted);
    }

    @Test public void late133WithTwoIssuedCallsRetiresOnlyThroughExistingDrain() {
        AndroidCentralRoute.State waiting = silentSystemWait();
        BleRouteTransition<AndroidCentralRoute.State> retired =
                AndroidCentralRoute.registeredConnectionError133(waiting, waiting.expected, 2);
        assertTrue(retired.accepted);
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, retired.state.phase);
        assertTrue(has(retired, BleRouteEffect.Type.STOP_SCAN));
        assertTrue(has(retired, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(has(retired, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertFalse(has(retired, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertEquals(0, retired.state.post133Reassertions);
        assertFalse(AndroidCentralRoute.retryElapsed(retired.state, retired.state.expected, true).accepted);
        assertFalse(AndroidCentralRoute.registeredConnectionError133(retired.state, waiting.expected, 2).accepted);
        assertFalse(AndroidCentralRoute.systemConnectionAdvertisement(retired.state, waiting.expected).accepted);
        AndroidCentralRoute.State drained = AndroidCentralRoute.attemptTeardownComplete(
                retired.state, retired.state.expected).state;
        BleRouteTransition<AndroidCentralRoute.State> next =
                AndroidCentralRoute.retryElapsed(drained, drained.expected, true);
        assertTrue(has(next, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertNotEquals(waiting.activeOwnerId, next.state.activeOwnerId);
        assertFalse(next.state.connectionError133);
        AndroidCentralRoute.State s = next.state;
        s = AndroidCentralRoute.connected(s, s.expected, true).state;
        long connectedOwner = s.activeOwnerId;
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected,
                new IphoneGattInventoryV2(true, true, true, true, true,
                        true, true, true, true, true)).state;
        BleRouteTransition<AndroidCentralRoute.State> descriptor133 =
                AndroidCentralRoute.serviceChangedSubscribed(s, s.expected,
                        GattResultV2.fromAndroidStatus(133));
        assertEquals(AndroidCentralRoute.Phase.WAIT_SERVICE_CHANGED_RETRY, descriptor133.state.phase);
        assertFalse(has(descriptor133, BleRouteEffect.Type.CLOSE_GATT));
        s = AndroidCentralRoute.deadline(descriptor133.state, descriptor133.state.expected).state;
        s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER, s.phase);
        IphoneBlePeerProof proof = new IphoneBlePeerProof(IphoneBleProtocolV2.VERSION,
                IphoneBleMode.ANDROID_CENTRAL, BlePeerRole.IPHONE_HELPER_PERIPHERAL,
                s.helperInstallationId, true, true, true);
        s = AndroidCentralRoute.peerProof(s, s.expected, proof, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.routeControlSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.telemetrySubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.notificationSourceSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.dataSourceSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertTrue(s.isReady());
        assertEquals(connectedOwner, s.activeOwnerId);
    }

    @Test public void late133KeepsInFlightAttemptAndRequiresDeadlineProof() {
        AndroidCentralRoute.State s = fresh();
        for (int i = 0; i < 2; i++) {
            s = AndroidCentralRoute.registeredSilentConnection(s, s.expected).state;
            s = AndroidCentralRoute.systemConnectionRecoveryElapsed(s, s.expected).state;
        }
        BleRouteToken attempt = s.expected;
        for (int i = 0; i < 5; i++) {
            BleRouteTransition<AndroidCentralRoute.State> observed =
                    AndroidCentralRoute.registeredConnectionError133(s, attempt, 2);
            assertEquals(AndroidCentralRoute.Phase.CONNECTING, observed.state.phase);
            assertEquals(attempt, observed.state.expected);
            assertTrue(observed.effects.isEmpty());
            assertTrue(observed.state.connectionError133);
            assertEquals(0, observed.state.post133Reassertions);
            assertEquals(0, AndroidCentralRoute.registered133RetryBudgetRemaining(observed.state, 2));
            s = observed.state;
        }
        // Actual clock expiry is checked by the adapter; only then may this reducer run.
        assertTrue(has(AndroidCentralRoute.registeredSilentConnection(s, attempt, 2),
                BleRouteEffect.Type.CLOSE_GATT));
        BleRouteTransition<AndroidCentralRoute.State> connected =
                AndroidCentralRoute.connected(s, attempt, true);
        assertEquals(AndroidCentralRoute.Phase.DISCOVERING, connected.state.phase);
        assertFalse(connected.state.connectionError133);
        assertFalse(AndroidCentralRoute.registeredSilentConnection(connected.state, attempt, 2).accepted);
        assertFalse(AndroidCentralRoute.registeredConnectionError133(connected.state, attempt, 2).accepted);
    }

    @Test public void unknownOrInsufficientIssuedProofCannotSpendRemainingRetry() {
        AndroidCentralRoute.State waiting = silentSystemWait();
        for (int issued : new int[]{-1, 0, 1}) {
            BleRouteTransition<AndroidCentralRoute.State> retry =
                    AndroidCentralRoute.registeredConnectionError133(waiting, waiting.expected, issued);
            assertTrue(has(retry, BleRouteEffect.Type.REASSERT_SAME_GATT));
            assertFalse(has(retry, BleRouteEffect.Type.CLOSE_GATT));
            assertEquals(1, retry.state.post133Reassertions);
        }
    }

    @Test public void late133RetrySuccessInvalidatesItsDeadlineAndRecoveryEvidence() {
        AndroidCentralRoute.State waiting = silentSystemWait();
        AndroidCentralRoute.State attempt = AndroidCentralRoute.registeredConnectionError133(
                waiting, waiting.expected).state;
        BleRouteTransition<AndroidCentralRoute.State> connected =
                AndroidCentralRoute.connected(attempt, waiting.expected, true);
        assertTrue(connected.accepted);
        assertEquals(AndroidCentralRoute.Phase.DISCOVERING, connected.state.phase);
        assertFalse(connected.state.connectionError133);
        assertEquals(0, connected.state.post133Reassertions);
        assertFalse(has(connected, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertFalse(AndroidCentralRoute.deadline(connected.state, attempt.expected).accepted);
        assertFalse(AndroidCentralRoute.registeredConnectionError133(
                connected.state, waiting.expected).accepted);
    }

    @Test public void late133RetrySilenceStillRequiresTeardownBeforeReplacement() {
        AndroidCentralRoute.State waiting = silentSystemWait();
        AndroidCentralRoute.State attempt = AndroidCentralRoute.registeredConnectionError133(
                waiting, waiting.expected).state;
        BleRouteTransition<AndroidCentralRoute.State> retired =
                AndroidCentralRoute.deadline(attempt, attempt.expected);
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, retired.state.phase);
        assertTrue(has(retired, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(has(retired, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertFalse(AndroidCentralRoute.retryElapsed(retired.state, retired.state.expected, true).accepted);
        assertFalse(AndroidCentralRoute.registeredConnectionError133(retired.state, waiting.expected).accepted);
        AndroidCentralRoute.State drained = AndroidCentralRoute.attemptTeardownComplete(
                retired.state, retired.state.expected).state;
        BleRouteTransition<AndroidCentralRoute.State> next =
                AndroidCentralRoute.retryElapsed(drained, drained.expected, true);
        assertTrue(has(next, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertNotEquals(waiting.activeOwnerId, next.state.activeOwnerId);
        assertFalse(next.state.connectionError133);
        assertEquals(0, next.state.post133Reassertions);
    }

    @Test public void late133CannotAdvanceAnotherOwnerEpochOrMode() {
        AndroidCentralRoute.State waiting = silentSystemWait();
        BleRouteToken token = waiting.expected;
        BleRouteToken[] rejected = {
                null,
                new BleRouteToken(token.mode, token.epoch, token.ownerId + 1, token.operationId),
                new BleRouteToken(token.mode, new BleRouteEpoch(11, 14), token.ownerId, token.operationId),
                new BleRouteToken(IphoneBleMode.ANDROID_PERIPHERAL, token.epoch, token.ownerId, token.operationId)
        };
        for (BleRouteToken foreign : rejected) {
            BleRouteTransition<AndroidCentralRoute.State> result =
                    AndroidCentralRoute.registeredConnectionError133(waiting, foreign);
            assertFalse(result.accepted);
            assertSame(waiting, result.state);
            assertTrue(result.effects.isEmpty());
        }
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
