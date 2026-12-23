/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import org.junit.Test;
import static org.junit.Assert.*;

public class PhoneStartupWritePolicyTest {
    @Test public void pendingCheckpointCoalescesOrdinaryTrafficButNotReadyOrClear() {
        PhoneStartupWritePolicy p = new PhoneStartupWritePolicy(0);
        p.arm();
        assertTrue(p.needsSchedule(false, false));
        for (int i=0; i<1000; i++) assertFalse(p.needsSchedule(true, false));
        p.ready(50);
        assertTrue(p.needsSchedule(true, false));
        assertFalse(p.needsSchedule(false, true));
        assertTrue(p.claim(50));
        assertTrue(p.claim(120000));
        assertFalse(p.needsSchedule(false, false));
        p.clear();
        assertTrue(p.needsSchedule(true, false));
    }

    @Test public void shortProcessGetsTwoCheckpointsBefore4700Milliseconds() {
        PhoneStartupWritePolicy policy = new PhoneStartupWritePolicy(100);
        policy.arm();
        assertEquals(1000, policy.nextDelayMs(100));
        assertTrue(policy.claim(1100));
        assertEquals(2000, policy.nextDelayMs(1100));
        assertTrue(policy.claim(3100));
        assertEquals(5000, policy.nextDelayMs(3100));
        assertEquals(2, policy.automaticAttempts());
    }
    @Test public void sevenCheckpointsAndFirstReadyAreBoundedDespiteRepeatedEventsAndFailures() {
        PhoneStartupWritePolicy policy = new PhoneStartupWritePolicy(0);
        long[] checkpoints = {1000, 3000, 8000, 15000, 30000, 60000, 120000};
        policy.arm();
        for (long now : checkpoints) {
            for (int i = 0; i < 1000; i++) policy.arm();
            assertTrue(policy.claim(now)); // A failed write still consumes this claim.
            if (now == 15000) {
                policy.ready(20000);
                assertEquals(0, policy.nextDelayMs(20000));
                assertTrue(policy.claim(20000));
                for (int i = 0; i < 1000; i++) policy.ready(20001);
                assertEquals(9999, policy.nextDelayMs(20001));
            }
        }
        assertEquals(8, policy.automaticAttempts());
        assertTrue(policy.periodicComplete());
        policy.arm(); policy.ready(120001);
        assertEquals(-1, policy.nextDelayMs(120001));
    }
    @Test public void overdueCheckpointsCoalesceIntoOneAttemptInsteadOfBurst() {
        PhoneStartupWritePolicy policy = new PhoneStartupWritePolicy(0);
        policy.arm();
        assertTrue(policy.claim(90000));
        assertEquals(1, policy.automaticAttempts());
        assertEquals(30000, policy.nextDelayMs(90000));
        assertFalse(policy.claim(90000));
        assertEquals(1, policy.automaticAttempts());
    }
    @Test public void clearIsUrgentCoalescedAndDoesNotResetAutomaticBudget() {
        PhoneStartupWritePolicy policy = new PhoneStartupWritePolicy(0);
        policy.arm(); policy.claim(120000);
        for (int i = 0; i < 1000; i++) policy.clear();
        assertEquals(0, policy.nextDelayMs(120001));
        assertTrue(policy.claim(120001));
        assertEquals(1, policy.automaticAttempts());
        assertEquals(-1, policy.nextDelayMs(120001));
    }
    @Test public void firstReadyIsImmediateButOutsideStartupWindowCannotRestartWrites() {
        PhoneStartupWritePolicy policy = new PhoneStartupWritePolicy(100);
        policy.ready(100);
        assertEquals(0, policy.nextDelayMs(100));
        assertTrue(policy.claim(100));
        assertEquals(1, policy.automaticAttempts());
        policy.claim(120100);
        policy.ready(120101);
        assertEquals(-1, policy.nextDelayMs(120101));
    }
    @Test public void unarmedPolicyDoesNotScheduleAndClearDoesNotArmPeriodicWrites() {
        PhoneStartupWritePolicy policy = new PhoneStartupWritePolicy(0);
        assertEquals(-1, policy.nextDelayMs(0));
        policy.clear(); assertTrue(policy.claim(0));
        assertEquals(-1, policy.nextDelayMs(0));
        assertEquals(0, policy.automaticAttempts());
    }
}
