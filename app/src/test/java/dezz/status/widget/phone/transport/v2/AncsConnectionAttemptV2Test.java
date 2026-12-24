/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import org.junit.Test;
import static org.junit.Assert.*;

public final class AncsConnectionAttemptV2Test {
    private static BleRouteToken token(long operation) {
        return new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL,
                new BleRouteEpoch(11, 12), 3, operation);
    }

    @Test public void firstBinderReceiptWinsEvenAfterEarlierReassertions() {
        for (int issued = 0; issued <= 2; issued++) {
            AncsConnectionAttemptV2 a = new AncsConnectionAttemptV2();
            a.started(token(1), 0, false);
            a.returned(true, 1);
            for (int n = 0; n < issued; n++) {
                assertTrue(a.tryStartReassert(token(3 + n * 2), 9_000 + n * 11_000));
                a.returned(true);
            }
            a.noteConnectionReceipt();
            assertTrue(a.firstResponseQueued());
            assertFalse(a.tryStartReassert(token(7), 20_338));
            assertEquals(issued, a.reassertCallsFor(token(1)));
            a.callback(133, 20_337, 20_339);
            assertFalse(a.callbackPredatesAttempt(20_337));
            assertFalse(a.firstResponseQueued());
            assertTrue(a.tryStartReassert(token(9), 21_339));
        }
    }

    @Test public void slowWaitUsesFirstCallAndExactOwnerOnlyForFirstAcceptedOrdinaryFailure() {
        for (long age : new long[]{28_999, 29_000, 30_005, 31_999, 32_000}) {
            AncsConnectionAttemptV2 a = new AncsConnectionAttemptV2();
            a.started(token(1), 1_000, false);
            a.returned(true);
            a.started(token(3), 10_000, true);
            a.returned(true);
            a.started(token(5), 21_338, true);
            a.returned(true);
            a.callback(133, 1_000 + age, 1_000 + age);
            assertEquals(age < 29_000 ? 0 : 32_000 - age, a.slow133WaitMillis(token(6), 1_000 + age));
            assertEquals(0, a.slow133WaitMillis(token(6), 33_000));
            assertEquals(0, a.slow133WaitMillis(new BleRouteToken(token(1).mode,
                    new BleRouteEpoch(99, 12), 3, 6), 1_000 + age));
            a.callback(133, 1_001 + age, 1_001 + age);
            assertEquals(0, a.slow133WaitMillis(token(6), 1_001 + age));
        }
        AncsConnectionAttemptV2 rejected = new AncsConnectionAttemptV2();
        rejected.started(token(1), 0, false);
        rejected.returned(true);
        rejected.started(token(3), 9_000, true);
        rejected.returned(false);
        rejected.callback(133, 30_005, 30_010);
        assertEquals(0, rejected.slow133WaitMillis(token(3), 30_010));
    }

    @Test public void repeatedTimeoutScanEndsAtOriginalDeadlineWithoutShorteningFreshConnect() {
        AncsConnectionAttemptV2 a = new AncsConnectionAttemptV2();
        a.started(token(1), 1_000, false);
        a.returned(true, 1_002);
        assertFalse(a.beginPresenceWindow(token(1), 9_000));
        assertTrue(a.beginPresenceWindow(token(2), 9_000));
        assertEquals(23_700, a.timerDelayMillis(token(2), 9_300, 990));
        assertEquals(990, a.timerDelayMillis(token(3), 9_300, 990));
        assertEquals(0, a.timerDelayMillis(token(2), 33_100, 990));
        a.started(token(3), 28_000, true);
        a.returned(true, 28_002);
        assertFalse(a.waitingForPresence(token(2)));
        a.callback(133, 31_006, 31_009);
        assertTrue(a.holdProbeFailure());
        assertEquals(3_000, a.remainingMillis(token(3), 33_000, 8_000));
        assertFalse(a.beginPresenceWindow(token(4), 31_008));
        a.callback(0, 35_200, 35_201);
        assertFalse(a.probeFailurePending());
    }

    @Test public void lateScanAndReceiptCannotArmNewWindow() {
        AncsConnectionAttemptV2 a = new AncsConnectionAttemptV2();
        a.started(token(1), 0, false);
        a.returned(true, 3);
        assertFalse(a.beginPresenceWindow(token(2), 32_000));
        a.noteConnectionReceipt();
        assertFalse(a.beginPresenceWindow(token(2), 8_000));
        assertFalse(a.repeatedTimeoutSeries());
    }

    @Test public void queuedUndispatchedOwnerIsNeverAnExpiredAttempt() {
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        assertFalse(attempt.hasStarted());
        assertFalse(attempt.expired(token(1), 600_000, 8_000));
        assertEquals(-1, attempt.remainingMillis(token(1), 600_000, 8_000));
    }

    @Test public void issuedRetryCountRequiresExactOwnerAndActualCallBoundary() {
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        assertEquals(-1, attempt.reassertCallsFor(token(1)));
        attempt.started(token(1), 100, false);
        assertEquals(0, attempt.reassertCallsFor(token(99)));
        attempt.started(token(3), 200, true);
        attempt.returned(false, 201);
        assertEquals(1, attempt.reassertCallsFor(token(1)));
        attempt.started(token(5), 300, true);
        attempt.threw(301);
        assertEquals(2, attempt.reassertCallsFor(token(7)));
        assertEquals(-1, attempt.reassertCallsFor(null));
        assertEquals(-1, attempt.reassertCallsFor(new BleRouteToken(
                IphoneBleMode.ANDROID_CENTRAL, new BleRouteEpoch(11, 12), 4, 5)));
        assertEquals(-1, attempt.reassertCallsFor(new BleRouteToken(
                IphoneBleMode.ANDROID_CENTRAL, new BleRouteEpoch(11, 13), 3, 5)));
        assertEquals(-1, attempt.reassertCallsFor(new BleRouteToken(
                IphoneBleMode.ANDROID_PERIPHERAL, new BleRouteEpoch(11, 12), 3, 5)));
    }

    @Test public void positiveRegistrationDoesNotAlterFreshAttemptDeadline() {
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        attempt.started(token(1), 22_602, false);
        assertTrue(attempt.hasStarted());
        attempt.returned(true);
        assertFalse(attempt.expired(token(1), 22_622, 8_000));
        assertEquals(7_980, attempt.remainingMillis(token(1), 22_622, 8_000));
        attempt.callback(0, 23_357, 23_368);
        assertFalse(attempt.expired(token(1), 23_368, 8_000));
        assertTrue(attempt.snapshot(23_368).contains("initial_failure_status=-1"));
    }

    @Test public void replacementSilenceKeepsLate388SuccessOnSameWrapper() {
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        long first = 264_963L; // 3.8.8 field sample, elapsedRealtime
        attempt.started(token(1), first, false);
        attempt.returned(true, first + 5);
        attempt.beginReplacementCheck();
        assertEquals(2_995, attempt.timerDelayMillis(token(1), first + 5, 8_000));
        assertFalse(attempt.takeReplacementCheck(token(3), first + 3_000));
        assertFalse(attempt.takeReplacementCheck(token(1), first + 2_999));
        assertTrue(attempt.takeReplacementCheck(token(1), first + 3_000));
        assertFalse(attempt.takeReplacementCheck(token(1), first + 3_001));
        assertFalse(attempt.expired(token(1), first + 3_000, 8_000));
        assertTrue(attempt.advanceRegisteredRecovery(token(1), first + 3_000, 8_000));
        // Same wait/dispatch cost as observed. The first retry moves from 9.277 to 4.277 s.
        attempt.started(token(3), first + 4_277, true);
        attempt.returned(true, first + 4_278);
        assertEquals(5_000L, attempt.remainingMillis(token(3), first + 12_277, 8_000));
        assertEquals(444L, attempt.remainingMillis(token(3), first + 16_833, 8_000));
        attempt.noteConnectionReceipt();
        attempt.callback(0, first + 16_830, first + 16_831);
        assertEquals(1, attempt.reassertCallsFor(token(1)));
        assertFalse(attempt.callbackPredatesAttempt(first + 16_830));
    }

    @Test public void queuedReceiptAndMissingRegistrationKeepTheOriginalWindow() {
        for (int receipt : new int[]{0, 1, 2}) {
            AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
            attempt.started(token(1), 1_000, false);
            attempt.returned(true, 1_006);
            attempt.beginReplacementCheck();
            if (receipt == 1) attempt.noteConnectionReceipt();
            assertEquals(receipt != 1, attempt.takeReplacementCheck(token(1), 4_000));
            if (receipt == 2) {
                attempt.noteConnectionReceipt();
                assertFalse(attempt.advanceRegisteredRecovery(token(1), 4_001, 8_000));
            }
            assertEquals(receipt != 0, attempt.firstResponseQueued());
            assertEquals(5_000, attempt.timerDelayMillis(token(1), 4_000, 5_000));
            assertFalse(attempt.expired(token(1), 8_999, 8_000));
            assertTrue(attempt.expired(token(1), 9_000, 8_000));
            attempt.callback(133, 9_000, 9_001);
            assertFalse(attempt.firstResponseQueued());
            attempt.started(token(3), 10_000, true);
            assertTrue(attempt.expired(token(3), 18_000, 8_000));
        }
    }

    @Test public void earlyCheckCannotStealTheQuietProbeOrExtendEveryRetry() {
        AncsConnectionAttemptV2 quiet = new AncsConnectionAttemptV2();
        quiet.started(token(1), 0, false);
        quiet.returned(true, 5);
        quiet.beginSingleCallProbe();
        quiet.beginReplacementCheck();
        assertFalse(quiet.takeReplacementCheck(token(1), 3_000));
        assertEquals(29_000, quiet.remainingMillis(token(1), 3_000, 8_000));
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        attempt.started(token(1), 0, false);
        attempt.returned(true, 5);
        attempt.beginReplacementCheck();
        assertTrue(attempt.takeReplacementCheck(token(1), 4_000));
        assertTrue(attempt.advanceRegisteredRecovery(token(1), 4_000, 8_000));
        attempt.started(token(3), 5_000, true);
        attempt.returned(true, 5_001);
        assertEquals(12_000, attempt.remainingMillis(token(3), 5_000, 8_000));
        attempt.started(token(5), 20_000, true);
        attempt.returned(true, 20_001);
        assertEquals(8_000, attempt.remainingMillis(token(5), 20_000, 8_000));
    }

    @Test public void eachRealReassertGetsItsOwnClockAndExactOperation() {
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        attempt.started(token(1), 10_000, false);
        assertTrue(attempt.expired(token(1), 18_000, 8_000));
        attempt.started(token(3), 20_000, true);
        assertFalse(attempt.expired(token(1), 80_000, 8_000));
        assertFalse(attempt.expired(token(3), 20_020, 8_000));
        assertFalse(attempt.expired(token(3), 27_999, 8_000));
        assertTrue(attempt.expired(token(3), 28_000, 8_000));
        assertTrue(attempt.snapshot(20_020).contains("reassert_calls=1"));
        assertTrue(attempt.snapshot(20_020).contains("owner_first_call_elapsed_ms=10000"));
        assertTrue(attempt.snapshot(20_020).contains("owner_first_call_age_ms=10020"));
        assertTrue(attempt.snapshot(20_020).contains("attempt_age_ms=20"));
    }

    @Test public void slow133UsesFirstCallAndFirstReceiptRatherThanLatestRetryOrWorkerTime() {
        for (long age : new long[]{28_999L, 29_000L, 30_012L, 31_999L, 32_000L}) {
            AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
            attempt.started(token(1), 1_000L, false);
            attempt.started(token(3), 10_000L, true);
            attempt.started(token(5), 21_000L, true);
            attempt.callback(133, 1_000L + age, 41_000L);
            assertEquals(age >= 29_000L && age < 32_000L, attempt.firstResponseIsSlow133());
            attempt.callback(133, 1_000L + age, 41_001L);
            assertFalse(attempt.firstResponseIsSlow133());
        }
    }

    @Test public void probeCannotRenewItsDeadlineOrExtendLaterConnectCalls() {
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        attempt.started(token(1), 1_000L, false);
        attempt.returned(true, 1_200L);
        attempt.beginSingleCallProbe();
        assertEquals(23_800L, attempt.remainingMillis(token(1), 9_200L, 8_000L));
        attempt.callback(133, 31_012L, 31_017L);
        assertTrue(attempt.holdProbeFailure());
        assertEquals(1_983L, attempt.remainingMillis(token(1), 31_017L, 8_000L));
        attempt.callback(0, 31_500L, 31_600L);
        assertFalse(attempt.probeFailurePending());

        AncsConnectionAttemptV2 silent = new AncsConnectionAttemptV2();
        silent.started(token(1), 1_000L, false);
        silent.beginSingleCallProbe();
        assertTrue(silent.expired(token(1), 33_000L, 8_000L));
        silent.started(token(3), 34_000L, true);
        silent.beginSingleCallProbe();
        assertTrue(silent.expired(token(3), 42_000L, 8_000L));
    }

    @Test public void olderReceiptCannotBeAttributedToNewAttemptByHandlingTime() {
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        attempt.started(token(1), 10_000, false);
        attempt.started(token(3), 20_000, true);
        attempt.callback(133, 19_999, 20_010);
        assertTrue(attempt.callbackPredatesAttempt(19_999));
        assertFalse(attempt.callbackPredatesAttempt(20_000));
        String snapshot = attempt.snapshot(20_010);
        assertTrue(snapshot.contains("initial_failure_status=133"));
        assertTrue(snapshot.contains("callback_predates_attempt=true"));
        assertTrue(snapshot.contains("callback_attempt_attribution=wrapper_only"));
    }

    @Test public void firstFailureSurvivesLaterSuccessForDiagnosticsOnly() {
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        attempt.started(token(1), 0, false);
        attempt.callback(133, 1_247, 1_252);
        attempt.started(token(3), 2_268, true);
        attempt.callback(0, 3_000, 3_005);
        String snapshot = attempt.snapshot(3_006);
        assertTrue(snapshot.contains("initial_failure_status=133"));
        assertTrue(snapshot.contains("last_status=0"));
        assertTrue(snapshot.contains("connection_callbacks=2"));
        assertTrue(snapshot.contains("attempt_age_ms=738"));
    }

    @Test public void failedCallsRetainBoundedOutcomeAndNoPeerPayload() {
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        attempt.started(token(1), 100, false);
        attempt.returned(false);
        assertTrue(attempt.snapshot(100).contains("call_result=rejected"));
        attempt.started(token(3), 200, true);
        attempt.threw();
        String snapshot = attempt.snapshot(200);
        assertTrue(snapshot.contains("call_result=exception"));
        assertTrue(snapshot.length() < 700);
        assertFalse(snapshot.contains("password"));
    }

    @Test public void backwardsTimeAndForeignTokenFailClosed() {
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        attempt.started(token(1), 100, false);
        assertFalse(attempt.expired(token(1), 99, 0));
        assertFalse(attempt.expired(token(2), 10_000, 8_000));
        assertEquals(-1, attempt.remainingMillis(token(2), 10_000, 8_000));
    }

    @Test public void synchronousCallDurationDoesNotMoveActualDispatchDeadline() {
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        attempt.started(token(1), 1_000, false);
        attempt.returned(true, 1_345);
        String snapshot = attempt.snapshot(1_400);
        assertTrue(snapshot.contains("attempt_started_elapsed_ms=1000"));
        assertTrue(snapshot.contains("call_returned_elapsed_ms=1345"));
        assertTrue(snapshot.contains("call_duration_ms=345"));
        assertEquals(7_655, attempt.remainingMillis(token(1), 1_345, 8_000));
        assertFalse(attempt.expired(token(1), 8_999, 8_000));
        assertTrue(attempt.expired(token(1), 9_000, 8_000));
    }

    @Test public void retryClearsPriorReturnAndExceptionKeepsNewAttemptIdentity() {
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        attempt.started(token(1), 100, false);
        attempt.returned(false, 125);
        attempt.started(token(3), 200, true);
        assertTrue(attempt.snapshot(201).contains("call_returned_elapsed_ms=-1"));
        assertTrue(attempt.snapshot(201).contains("call_duration_ms=-1"));
        attempt.threw(209);
        String snapshot = attempt.snapshot(210);
        assertTrue(snapshot.contains("call_result=exception"));
        assertTrue(snapshot.contains("call_duration_ms=9"));
        assertFalse(attempt.expired(token(1), 9_000, 8_000));
        assertEquals(7_991, attempt.remainingMillis(token(3), 209, 8_000));
    }

    @Test public void missingOrRegressedReturnTimeRemainsUnknown() {
        AncsConnectionAttemptV2 attempt = new AncsConnectionAttemptV2();
        attempt.started(token(1), 100, false);
        attempt.returned(true, 99);
        assertTrue(attempt.snapshot(110).contains("call_duration_ms=-1"));
        attempt.threw();
        assertTrue(attempt.snapshot(110).contains("call_returned_elapsed_ms=-1"));
    }

    @Test public void scanUsesOnlyItsActualUnusedCreditIncludingBothMeasuredJitters() {
        for (long oldDelay : new long[]{870L, 901L}) {
            for (int retryAt : new int[]{3500, 6200, 9000, 9210}) {
                AncsConnectionAttemptV2 a = replacementAttempt();
                assertEquals(6000L, a.preferEnrolledPresence(token(2), 3000, oldDelay));
                assertTrue(a.tryStartReassert(token(3), retryAt));
                a.returned(true);
                long deadline = Math.max(17_000L, retryAt + 8_000L);
                assertEquals(1L, a.remainingMillis(token(3), deadline - 1, 8000));
                assertTrue(a.expired(token(3), deadline, 8000));
            }
        }
    }

    @Test public void scannerFailureRestoresOriginalSlotOnceWithoutExtendingSecondDeadline() {
        for (int when : new int[]{3200, 4000, 7200}) {
            AncsConnectionAttemptV2 a = replacementAttempt();
            assertEquals(5900, a.preferEnrolledPresence(token(2), 3100, 870));
            assertEquals(-1, a.scannerFailureDelay(token(4), when));
            assertEquals(Math.max(0, 3970 - when), a.scannerFailureDelay(token(2), when));
            assertEquals(-1, a.scannerFailureDelay(token(2), when));
            assertTrue(a.tryStartReassert(token(3), Math.max(3970, when)));
            a.returned(true);
            assertEquals(1, a.remainingMillis(token(3), 16_999, 8000));
        }
        AncsConnectionAttemptV2 queued = replacementAttempt();
        queued.noteConnectedReceipt(3010);
        assertEquals(870L, queued.preferEnrolledPresence(token(2), 3150, 870));
        assertFalse(queued.tryStartReassert(token(3), 4300));
    }

    private static AncsConnectionAttemptV2 replacementAttempt() {
        AncsConnectionAttemptV2 a = new AncsConnectionAttemptV2();
        a.started(token(1), 0, false);
        a.returned(true);
        a.beginReplacementCheck();
        assertTrue(a.takeReplacementCheck(token(1), 3000));
        assertTrue(a.advanceRegisteredRecovery(token(1), 3000, 8000));
        return a;
    }
}
