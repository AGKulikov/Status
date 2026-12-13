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
