/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import org.junit.Test;
import java.util.UUID;
import dezz.status.widget.phone.transport.v2.IphoneLeEnrollmentRecordV2;
import dezz.status.widget.phone.transport.v2.android.EnrollmentAttemptPolicyV2.Prior;

import static org.junit.Assert.*;
import static dezz.status.widget.phone.transport.v2.android.EnrollmentAttemptPolicyV2.*;

public final class EnrollmentAttemptPolicyV2Test {
    private static final String CURRENT = "AA:BB:CC:DD:EE:01";
    private static final String FOREIGN = "AA:BB:CC:DD:EE:02";
    private static final UUID ANDROID = new UUID(1, 1);
    private static final UUID OLD_HELPER = new UUID(2, 2);

    private static String previous() {
        byte[] key = new byte[32];
        key[0] = 1;
        return new IphoneLeEnrollmentRecordV2(CURRENT, FOREIGN, OLD_HELPER, ANDROID, key, 1L).encode();
    }

    @Test public void replacementRequiresSameSelectedClassicAndAndroid() {
        assertEquals(Prior.REPLACE, prior(previous(), true, false, CURRENT, ANDROID));
        assertEquals(Prior.FOREIGN, prior(previous(), true, false, FOREIGN, ANDROID));
        assertEquals(Prior.FOREIGN, prior(previous(), true, false, CURRENT, new UUID(3, 3)));
        assertEquals(Prior.NEW, prior("", false, false, CURRENT, ANDROID));
    }

    @Test public void unavailableStorageOrUnfinishedWalIsNeverANewEnrollment() {
        assertEquals(Prior.UNREADABLE, prior("", true, false, CURRENT, ANDROID));
        assertEquals(Prior.UNREADABLE, prior("corrupt", true, false, CURRENT, ANDROID));
        assertEquals(Prior.PENDING, prior("", false, true, CURRENT, ANDROID));
        assertEquals(Prior.PENDING, prior(previous(), true, true, CURRENT, ANDROID));
    }

    @Test public void consentIsBoundToTheExactDialogAddressAndOperation() {
        assertTrue(acceptsConsent(1, 1, CURRENT, CURRENT, Prior.NEW, false));
        assertTrue(acceptsConsent(1, 1, CURRENT, CURRENT, Prior.REPLACE, true));
        assertFalse(acceptsConsent(1, 1, CURRENT, CURRENT, Prior.REPLACE, false));
        assertFalse(acceptsConsent(1, 1, CURRENT, CURRENT, Prior.NEW, true));
        assertFalse(acceptsConsent(1, 2, CURRENT, CURRENT, Prior.REPLACE, true));
        assertFalse(acceptsConsent(1, 1, CURRENT, FOREIGN, Prior.REPLACE, true));
        assertFalse(acceptsConsent(0, 0, CURRENT, CURRENT, Prior.REPLACE, true));
        for (Prior p : new Prior[]{Prior.FOREIGN, Prior.UNREADABLE, Prior.PENDING}) {
            assertFalse(acceptsConsent(1, 1, CURRENT, CURRENT, p, true));
        }
    }

    @Test public void slowHFailureGetsAtMostOneReadOnBondedEligibleOwner() {
        assertTrue(canRetryBondedH(133, 30402, 16000, true, true, false));
        assertTrue(canRetryBondedH(257, 30374, 16000, true, true, false));
        assertFalse(canRetryBondedH(133, 30402, 16000, true, true, true));
        assertFalse(canRetryBondedH(133, 30402, 16000, false, true, false));
        assertFalse(canRetryBondedH(133, 30402, 16000, true, false, false));
        assertFalse(canRetryBondedH(133, 30402, 500, true, true, false));
        assertFalse(canRetryBondedH(133, 300, 16000, true, true, false));
    }

    @Test public void neverLoopOrTrustAnInvalidProofOrAnAttRefusal() {
        for (int status : new int[]{0, 1, 2, 6, 8, 12, 14}) {
            assertFalse(canRetryBondedH(status, 30402, 16000, true, true, false));
        }
        for (int status : new int[]{5, 15}) {
            assertTrue(canRetryBondedH(status, 50, 16000, true, true, false));
            assertFalse(canRetryBondedH(status, 50, 16000, true, true, true));
        }
    }
}
