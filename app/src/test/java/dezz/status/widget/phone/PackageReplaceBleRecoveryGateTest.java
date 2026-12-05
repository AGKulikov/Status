/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class PackageReplaceBleRecoveryGateTest {
    @Test public void secondProcessInheritsOnlyTheUnfinishedSameInstallAndBootWindow() {
        long original = 448_346L;
        long replacementProcess = 453_049L;
        long selected = PackageReplaceBleRecoveryGate.selectMark(
                original, 123L, 9, replacementProcess, 123L, 9);
        assertEquals(original, selected);
        assertEquals(3_297L, PackageReplaceBleRecoveryGate.remainingQuietMillis(
                selected, replacementProcess));
        assertEquals(0L, PackageReplaceBleRecoveryGate.remainingQuietMillis(
                selected, original + 8_000L));
    }

    @Test public void expiredWindowCannotProveTheOldProcessNeverAcquiredGatt() {
        assertEquals(108_000L, PackageReplaceBleRecoveryGate.selectMark(
                100_000L, 123L, 9, 108_000L, 123L, 9));
    }

    @Test public void missingCheckpointOrDifferentInstallationBootAndClockFailClosed() {
        long now = 105_000L;
        assertEquals(now, PackageReplaceBleRecoveryGate.selectMark(
                Long.MIN_VALUE, -1L, -1, now, 123L, 9));
        assertEquals(now, PackageReplaceBleRecoveryGate.selectMark(
                100_000L, 123L, 8, now, 123L, 9));
        assertEquals(now, PackageReplaceBleRecoveryGate.selectMark(
                100_000L, 122L, 9, now, 123L, 9));
        assertEquals(now, PackageReplaceBleRecoveryGate.selectMark(
                106_000L, 123L, 9, now, 123L, 9));
        assertEquals(now, PackageReplaceBleRecoveryGate.selectMark(
                100_000L, -1L, 9, now, -1L, 9));
        assertEquals(now, PackageReplaceBleRecoveryGate.selectMark(
                100_000L, 123L, -1, now, 123L, -1));
    }

    @Test public void replacementIsDetectedBeforeTheBroadcastButNotOnOrdinaryBoot() {
        org.junit.Assert.assertTrue(PackageReplaceBleRecoveryGate.recentReplacement(
                100L, 100_000L, 100_001L));
        org.junit.Assert.assertFalse(PackageReplaceBleRecoveryGate.recentReplacement(
                100_000L, 100_000L, 100_001L));
        org.junit.Assert.assertFalse(PackageReplaceBleRecoveryGate.recentReplacement(
                100L, 100_000L, 160_001L));
        org.junit.Assert.assertFalse(PackageReplaceBleRecoveryGate.recentReplacement(
                100L, 100_000L, 99_999L));
    }
    @Test public void recentSameBootReplacementGetsOnlyTheRemainingQuietWindow() {
        long marked = 100_000L;
        assertEquals(PackageReplaceBleRecoveryGate.QUIET_MS,
                PackageReplaceBleRecoveryGate.remainingQuietMillis(marked, marked));
        assertEquals(3_000L,
                PackageReplaceBleRecoveryGate.remainingQuietMillis(marked, marked + 5_000L));
        assertEquals(0L, PackageReplaceBleRecoveryGate.remainingQuietMillis(
                marked, marked + PackageReplaceBleRecoveryGate.QUIET_MS));
    }

    @Test public void rebootAndStaleStorageMarksCannotDelayThePhone() {
        assertEquals(0L,
                PackageReplaceBleRecoveryGate.remainingQuietMillis(100_000L, 2_000L));
        assertEquals(0L,
                PackageReplaceBleRecoveryGate.remainingQuietMillis(100_000L, 200_001L));
        assertEquals(0L,
                PackageReplaceBleRecoveryGate.remainingQuietMillis(Long.MIN_VALUE, 2_000L));
    }
}
