/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import static org.junit.Assert.*;

public final class EnrolledConnectionRecoveryV2Test {
    private static final IphoneAcquisitionModeV2 ENROLLED = IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY;
    private final EnrolledConnectionRecoveryV2 recovery = new EnrolledConnectionRecoveryV2();
    private final BleRouteEpoch epoch = new BleRouteEpoch(1, 1);
    private final IphoneLeEnrollmentRecordV2 phone = record(1);
    private final AtomicBoolean broadcast = new AtomicBoolean();

    private static IphoneLeEnrollmentRecordV2 record(long version) {
        byte[] key = new byte[32];
        java.util.Arrays.fill(key, (byte) 1);
        return new IphoneLeEnrollmentRecordV2("AA:BB:CC:DD:EE:FF", "12:34:56:78:9A:BC",
                UUID.fromString("11111111-1111-1111-1111-111111111111"),
                UUID.fromString("22222222-2222-2222-2222-222222222222"), key, version);
    }

    private void start(boolean replaced) {
        broadcast.set(replaced);
        recovery.activate(epoch, ENROLLED, () -> broadcast.getAndSet(false));
        assertEquals(0, recovery.remaining(epoch, phone, 0));
    }

    private BleRouteToken owner(int id) {
        return new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL, epoch, id, 1);
    }

    private void slow(int id) {
        recovery.failed(phone, owner(id), 40_000L * id, true);
    }

    @Test public void classicHintThenSlow133GetsOneShortLeCheckWithoutMovingOtherDeadlines() {
        start(true);
        assertTrue(recovery.takeInitialReplacementCheck(epoch));
        recovery.earlyClassicPrompt(owner(1));
        slow(1);
        assertEquals(0, recovery.remaining(epoch, phone, 44_547L));
        assertEquals(2_000L, recovery.takeFirstRetryPresence(epoch, phone, 44_547L));
        assertEquals(0, recovery.takeFirstRetryPresence(epoch, phone, 44_548L));
        assertTrue(recovery.takeReplacementRetryCheck(phone, owner(2), 46_548L));
        slow(2);
        assertEquals(8_000, recovery.remaining(epoch, phone, 84_000));
        assertTrue(recovery.consumeShortReplacementScan(epoch));
        assertTrue(recovery.takeSingleCallProbe(phone, owner(3), 92_000L));
    }

    @Test public void firstRetryPresenceDoesNotCrossOwnersEnrollmentsOrActivation() {
        for (int mode = 0; mode <= 10; mode++) {
            recovery.clearFor(epoch);
            start(mode != 0);
            recovery.takeInitialReplacementCheck(epoch);
            if (mode != 1) recovery.earlyClassicPrompt(owner(mode == 2 ? 2 : 1));
            recovery.failed(phone, owner(1), 40_000L, mode != 3);
            if (mode == 4) recovery.clearFor(epoch);
            if (mode == 5) recovery.activate(epoch, ENROLLED, () -> true);
            long time = mode == 6 ? 39_999L : mode == 7 ? 47_000L : mode == 10 ? 46_851L : 44_547L;
            assertEquals(mode == 10 ? 149L : 0L, recovery.takeFirstRetryPresence(
                    mode == 8 ? new BleRouteEpoch(1, 2) : epoch, mode == 9 ? record(2) : phone, time));
        }
    }

    @Test public void postUpdate408SecondOwnerProbePreservesTheSingleCallControl() {
        start(true);
        assertTrue(recovery.takeInitialReplacementCheck(epoch));
        slow(1);
        assertFalse(recovery.takeReplacementRetryCheck(phone, owner(1), 44_547));
        assertTrue(recovery.takeReplacementRetryCheck(phone, owner(2), 44_547));
        assertFalse(recovery.takeReplacementRetryCheck(phone, owner(2), 44_548));
        slow(2);
        assertFalse(recovery.takeReplacementRetryCheck(phone, owner(3), 84_547));
        assertTrue(recovery.takeSingleCallProbe(phone, owner(3), 84_547));
    }

    @Test public void retryObservationNeedsRecentSameEnrollmentAndFirstSlowOwner() {
        for (int scenario = 0; scenario < 7; scenario++) {
            recovery.clearFor(epoch);
            start(scenario != 0);
            recovery.takeInitialReplacementCheck(epoch);
            recovery.failed(phone, owner(1), 40_000L, scenario != 1);
            if (scenario == 2) recovery.clearFor(epoch);
            if (scenario == 3) recovery.activate(new BleRouteEpoch(2, 1), ENROLLED, () -> true);
            assertFalse(recovery.takeReplacementRetryCheck(scenario == 4 ? record(2) : phone,
                    owner(2), scenario == 5 ? 52_000L : scenario == 6 ? 39_999L : 44_547L));
            assertFalse(recovery.takeReplacementRetryCheck(phone, owner(2), 44_548L));
        }
    }

    private BleRouteToken step(int operation) {
        return new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL, epoch, 5, operation);
    }

    private AncsConnectionAttemptV2 silentOwner() {
        recovery.clearFor(epoch);
        start(true);
        slow(1);
        slow(2);
        assertTrue(recovery.takeSingleCallProbe(phone, owner(3), 90_000L));
        slow(3);
        slow(4);
        assertTrue(recovery.repeatedTimeouts(phone, owner(5), 220_000L));
        AncsConnectionAttemptV2 a = new AncsConnectionAttemptV2();
        a.started(step(1), 220_000L, false);
        a.returned(true, 220_002L);
        assertTrue(a.beginPresenceWindow(step(2), 228_010L));
        return a;
    }

    private long scanAfterDrain(long now) {
        return recovery.takeSeriesScan(epoch, phone, now, recovery.remaining(epoch, phone, now));
    }

    @Test public void long133CountsOnlyRunningScanUntilReceiptAndOnlyOnce() {
        AncsConnectionAttemptV2 a = silentOwner();
        a.presenceScanStarted(step(2), 228_050);
        a.callback(133, 250_013, 250_600);
        assertTrue(a.holdProbeFailure());
        recovery.failed(phone, owner(5), 250_013, true, a, step(2), true);
        // A duplicate cannot erase the allowance, charge it twice or move its clock.
        recovery.failed(phone, owner(5), 251_905, true);
        assertEquals(1, a.timerDelayMillis(step(2), 251_999, 3_000));
        assertEquals(0, a.timerDelayMillis(step(2), 252_000, 3_000));
        assertEquals(55_013, recovery.remaining(epoch, phone, 255_000));
        assertEquals(33_050, scanAfterDrain(255_000));
        assertEquals(55_013, scanAfterDrain(255_000));
    }

    @Test public void failedOrUnavailableScannerAndOtherOperationCannotShortenScan() {
        for (int mode = 0; mode < 4; mode++) {
            AncsConnectionAttemptV2 a = silentOwner();
            if (mode != 0) a.presenceScanStarted(step(2), mode == 3 ? 250_014 : 228_050);
            a.callback(133, 250_013, 250_600);
            recovery.failed(phone, owner(5), 250_013, true, a,
                    step(mode == 2 ? 3 : 2), mode != 1);
            assertEquals(55_013, scanAfterDrain(255_000));
        }
    }

    @Test public void retainsMinimumScanButNeverExtendsShorterExistingWindow() {
        for (long after : new long[] {50_000L, 58_000L, 61_000L}) {
            AncsConnectionAttemptV2 a = silentOwner();
            a.presenceScanStarted(step(2), 228_050);
            a.callback(133, 250_013, 250_014);
            recovery.failed(phone, owner(5), 250_013, true, a, step(2), true);
            assertEquals(Math.max(0, Math.min(8_000, 60_000 - after)), scanAfterDrain(250_013 + after));
        }
    }

    private AncsConnectionAttemptV2 advertisementWake(long seen, boolean accepted) {
        AncsConnectionAttemptV2 a = silentOwner();
        a.presenceScanStarted(step(2), 228_020);
        a.presenceWake(step(2), step(3), seen);
        a.started(step(3), 235_225, true);
        a.returned(accepted, 235_226);
        a.callback(133, 235_370, 235_372);
        return a;
    }

    @Test public void morning395FreshAdvertisementAndFastFailureKeepLiveClientThenBoundNextScan() {
        // Receipt at +15370 ms, +145 ms from connect(). The callback has no attempt ID.
        AncsConnectionAttemptV2 a = advertisementWake(235_211, true);
        assertFalse(a.holdProbeFailure());
        recovery.failed(phone, owner(5), 235_370, false, a, step(3), false);
        assertEquals(7_855, a.remainingMillis(step(3), 235_370, 8_000));
        // The original 1 s reassert, full 8 s timeout, teardown and jitter have elapsed.
        assertEquals(40_359, recovery.remaining(epoch, phone, 255_011));
        assertEquals(8_000, scanAfterDrain(255_011));
        assertEquals(40_359, scanAfterDrain(255_011));
        // A fresh long series after that interruption still gets exactly one control.
        recovery.failed(phone, owner(6), 291_000, true);
        assertFalse(recovery.takeSingleCallProbe(phone, owner(7), 292_000));
        recovery.failed(phone, owner(7), 376_000, true);
        assertTrue(recovery.takeSingleCallProbe(phone, owner(8), 433_000));
        recovery.failed(phone, owner(8), 463_001, true);
        assertFalse(recovery.takeSingleCallProbe(phone, owner(9), 470_000));
        assertFalse(recovery.repeatedTimeouts(phone, owner(9), 470_000));
        recovery.failed(phone, owner(9), 550_000, true);
        assertTrue(recovery.repeatedTimeouts(phone, owner(10), 551_000));
    }

    @Test public void staleSignalRejectedCallAndStaleOperationLeaveNormalWait() {
        for (int mode = 0; mode < 4; mode++) {
            long seen = mode == 0 ? 232_369 : mode == 1 ? 235_226 : 235_211;
            AncsConnectionAttemptV2 a = advertisementWake(seen, mode != 2);
            recovery.failed(phone, owner(5), 235_370, false, a, step(mode == 3 ? 4 : 3), false);
            assertEquals(40_359, scanAfterDrain(255_011));
        }
    }

    @Test public void allowanceDoesNotSurviveSuccessEpochChangeOtherOwnerOrReenrollment() {
        for (int mode = 0; mode < 4; mode++) {
            AncsConnectionAttemptV2 a = advertisementWake(235_211, true);
            recovery.failed(phone, owner(5), 235_370, false, a, step(3), false);
            if (mode == 0) {
                recovery.clearFor(epoch);
                assertEquals(0, scanAfterDrain(255_011));
            } else if (mode == 1) {
                BleRouteEpoch other = new BleRouteEpoch(1, 2);
                recovery.activate(other, ENROLLED);
                assertEquals(40_359, recovery.takeSeriesScan(other, phone, 255_011, 40_359));
            } else if (mode == 2) {
                recovery.failed(phone, owner(6), 245_370, true);
                assertEquals(50_359, scanAfterDrain(255_011));
            } else {
                assertEquals(0, recovery.remaining(epoch, record(2), 255_011));
                assertEquals(0, scanAfterDrain(255_011));
            }
        }
    }

    @Test public void repeatedTimeoutsRequireFailedControlAndOrdinaryFollowUpForSameBinding() {
        start(true);
        slow(1);
        slow(2);
        assertTrue(recovery.takeSingleCallProbe(phone, owner(3), 90_000));
        slow(3);
        assertFalse(recovery.repeatedTimeouts(phone, owner(4), 121_000));
        // Duplicates do not advance the count or refresh the clock.
        recovery.failed(phone, owner(3), 121_000, true);
        assertFalse(recovery.repeatedTimeouts(phone, owner(4), 122_000));
        slow(4);
        assertFalse(recovery.repeatedTimeouts(phone, owner(4), 161_000));
        assertFalse(recovery.repeatedTimeouts(record(2), owner(5), 161_000));
        assertFalse(recovery.repeatedTimeouts(phone, owner(5), 159_999));
        assertTrue(recovery.repeatedTimeouts(phone, owner(5), 161_000));
        assertFalse(recovery.repeatedTimeouts(phone, owner(5), 280_000));
        BleRouteEpoch next = new BleRouteEpoch(1, 2);
        recovery.activate(next, ENROLLED);
        BleRouteToken client = new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL, next, 4, 1);
        assertFalse(recovery.repeatedTimeouts(phone, owner(5), 170_000));
        assertTrue(recovery.repeatedTimeouts(phone, client, 170_000));
        recovery.clearFor(epoch);
        assertTrue(recovery.repeatedTimeouts(phone, client, 170_000));
        recovery.clearFor(next);
        assertFalse(recovery.repeatedTimeouts(phone, client, 170_000));
    }

    @Test public void noConfirmedSingleCallTimeoutOrInterruptedSeriesKeepsOrdinaryRetry() {
        start(false);
        for (int i = 1; i <= 4; i++) slow(i);
        assertFalse(recovery.repeatedTimeouts(phone, owner(5), 170_000));
        assertTrue(recovery.takeSingleCallProbe(phone, owner(5), 170_000));
        slow(5);
        assertFalse(recovery.repeatedTimeouts(phone, owner(6), 201_000));
        recovery.failed(phone, owner(6), 220_000, false);
        assertFalse(recovery.repeatedTimeouts(phone, owner(7), 221_000));
        for (int i = 7; i <= 10; i++) slow(i);
        assertFalse(recovery.repeatedTimeouts(phone, owner(11), 410_000));
    }

    @Test public void earlyCheckIsOncePerConfirmedReplacementAndDoesNotSpend133Recovery() {
        for (boolean earlyBroadcast : new boolean[]{true, false}) {
            start(earlyBroadcast);
            if (!earlyBroadcast) broadcast.set(true);
            assertFalse(recovery.takeInitialReplacementCheck(new BleRouteEpoch(1, 2)));
            assertTrue(recovery.takeInitialReplacementCheck(epoch));
            assertFalse(recovery.takeInitialReplacementCheck(epoch));
            assertFalse(broadcast.get());
            slow(1);
            slow(2);
            assertTrue(recovery.consumeShortReplacementScan(epoch));
            assertTrue(recovery.takeSingleCallProbe(phone, owner(3), 110_000));
            recovery.clearFor(epoch);
            assertFalse(recovery.takeInitialReplacementCheck(epoch));
        }
    }

    @Test public void ordinaryBootDoesNotPromoteReconnectEvenWhenBroadcastArrivesLater() {
        start(false);
        assertFalse(recovery.takeInitialReplacementCheck(epoch));
        broadcast.set(true);
        assertFalse(recovery.takeInitialReplacementCheck(epoch));
        slow(1);
        slow(2);
        assertTrue(recovery.consumeShortReplacementScan(epoch));
        recovery.activate(new BleRouteEpoch(2, 1), ENROLLED, () -> true);
        assertFalse(recovery.takeInitialReplacementCheck(new BleRouteEpoch(2, 1)));
    }

    @Test public void onlySecondAndThirdDistinctSlowOwnersShortenEnrolledPresence() {
        start(true);
        slow(1);
        recovery.failed(phone, owner(1), 40_001, true);
        assertEquals(0, recovery.remaining(epoch, phone, 41_000));
        slow(2);
        assertTrue(recovery.shortReplacementScan(epoch));
        assertEquals(8_000, recovery.remaining(epoch, phone, 82_000));
        assertEquals(2_000, recovery.remaining(epoch, phone, 108_000));
        assertTrue(recovery.takeSingleCallProbe(phone, owner(3), 110_000));
        slow(3);
        assertEquals(8_000, recovery.remaining(epoch, phone, 124_000));
        assertFalse(recovery.takeSingleCallProbe(phone, owner(4), 125_000));
        slow(4);
        assertFalse(recovery.shortReplacementScan(epoch));
        assertEquals(58_000, recovery.remaining(epoch, phone, 162_000));
        slow(5);
        assertEquals(59_000, recovery.remaining(epoch, phone, 201_000));
    }

    @Test public void aNullGattOrOtherFailureCannotReuseTheSameShortScan() {
        start(true);
        slow(1);
        slow(2);
        assertEquals(8_000, recovery.remaining(epoch, phone, 82_000));
        assertFalse(recovery.consumeShortReplacementScan(new BleRouteEpoch(1, 2)));
        assertTrue(recovery.consumeShortReplacementScan(epoch));
        recovery.failed(phone, owner(2), 83_000, true);
        assertFalse(recovery.consumeShortReplacementScan(epoch));
        assertEquals(15_000, recovery.remaining(epoch, phone, 95_000));
        slow(3);
        assertEquals(8_000, recovery.remaining(epoch, phone, 124_000));
        assertTrue(recovery.consumeShortReplacementScan(epoch));
        assertEquals(44_000, recovery.remaining(epoch, phone, 136_000));
    }

    @Test public void lateBroadcastBeforeFirstFailureIsConsumedOnce() {
        start(false);
        broadcast.set(true);
        slow(1);
        assertFalse(broadcast.get());
        slow(2);
        assertEquals(8_000, recovery.remaining(epoch, phone, 81_000));
        recovery.clearFor(epoch);
        slow(3);
        slow(4);
        assertEquals(29_000, recovery.remaining(epoch, phone, 161_000));
    }

    @Test public void ordinaryBootUsesExistingThirtyAndSixtySecondWindows() {
        start(false);
        slow(1);
        slow(2);
        assertEquals(29_000, recovery.remaining(epoch, phone, 81_000));
        slow(3);
        assertEquals(59_000, recovery.remaining(epoch, phone, 121_000));
    }

    @Test public void quick133StopsSpecialHandlingEvenIfTwoSlowOwnersFollow() {
        start(true);
        slow(1);
        recovery.failed(phone, owner(2), 41_500, false);
        assertEquals(29_000, recovery.remaining(epoch, phone, 42_500));
        slow(3);
        slow(4);
        assertEquals(59_000, recovery.remaining(epoch, phone, 161_000));
    }

    @Test public void epochChangeRetainsOnlyOrdinaryHistoryAndFencesOldEvents() {
        start(true);
        slow(1);
        slow(2);
        BleRouteEpoch other = new BleRouteEpoch(1, 2);
        recovery.clearFor(other);
        assertEquals(8_000, recovery.remaining(epoch, phone, 82_000));
        recovery.activate(other, ENROLLED, () -> broadcast.getAndSet(false));
        recovery.clearFor(epoch);
        recovery.failed(phone, owner(3), 83_000, true);
        assertEquals(0, recovery.remaining(epoch, phone, 84_000));
        assertEquals(26_000, recovery.remaining(other, phone, 84_000));
    }

    @Test public void changedIdentityCannotInheritPartialReplacementSeries() {
        start(true);
        slow(1);
        IphoneLeEnrollmentRecordV2 other = record(2);
        recovery.failed(other, owner(2), 80_000, true);
        recovery.failed(other, owner(3), 120_000, true);
        assertEquals(29_000, recovery.remaining(epoch, other, 121_000));
    }

    @Test public void expiredHistoryCannotReactivateReplacement() {
        start(true);
        slow(1);
        assertEquals(0, recovery.remaining(epoch, phone, 160_000));
        slow(5);
        slow(6);
        assertEquals(29_000, recovery.remaining(epoch, phone, 241_000));
    }

    @Test public void bootstrapDoesNotClaimAndSuccessConsumesPendingBroadcast() {
        broadcast.set(true);
        recovery.activate(epoch, IphoneAcquisitionModeV2.EXPLICIT_BOOTSTRAP_SCAN,
                () -> broadcast.getAndSet(false));
        assertTrue(broadcast.get());
        start(false);
        broadcast.set(true);
        recovery.clearFor(epoch);
        assertFalse(broadcast.get());
    }
}
