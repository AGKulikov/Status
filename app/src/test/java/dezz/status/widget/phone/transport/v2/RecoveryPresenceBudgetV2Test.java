/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import org.junit.Test;
import static org.junit.Assert.*;

public final class RecoveryPresenceBudgetV2Test {
    private static BleRouteToken token(long epoch, long owner, long operation) {
        return new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL,
                new BleRouteEpoch(7L, epoch), owner, operation);
    }

    @Test public void repeatedProfilesAndOperationsCannotSpendAnotherWake() {
        RecoveryPresenceBudgetV2 budget = new RecoveryPresenceBudgetV2();
        assertTrue(budget.acquire(token(1, 1, 8), 1000));
        assertFalse(budget.acquire(token(1, 1, 9), 1001));
        assertFalse(budget.acquire(token(1, 1, 10), 180999));
        assertTrue(budget.acquire(token(1, 1, 11), 181000));
        assertFalse(budget.acquire(token(1, 1, 12), 181001));
    }

    @Test public void freshOwnerCanWakeAndBackwardClockCannotFlood() {
        RecoveryPresenceBudgetV2 budget = new RecoveryPresenceBudgetV2();
        assertFalse(budget.acquire(null, 0));
        assertTrue(budget.acquire(token(1, 1, 1), 1000));
        assertFalse(budget.acquire(token(1, 1, 2), 999));
        assertTrue(budget.acquire(token(1, 2, 1), 1001));
        assertTrue(budget.acquire(token(2, 1, 1), 1002));
    }

    @Test public void diagnosticReadsCannotSpendOrExtendRecoveryBudget() {
        RecoveryPresenceBudgetV2 budget = new RecoveryPresenceBudgetV2();
        BleRouteToken owner = token(1, 1, 1);
        assertEquals(0L, budget.remainingMillis(owner, 1000));
        assertTrue(budget.acquire(owner, 1000));
        for (long now = 1000; now < 181000; now += 1000) {
            assertEquals(181000 - now, budget.remainingMillis(owner, now));
        }
        assertEquals(0L, budget.remainingMillis(token(1, 2, 1), 2000));
        assertEquals(180000L, budget.remainingMillis(owner, 999));
        assertEquals(0L, budget.remainingMillis(owner, 181000));
        assertTrue(budget.acquire(owner, 181000));
    }
}
