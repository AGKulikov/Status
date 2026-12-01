/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;
import org.junit.Test;
import static org.junit.Assert.*;

public final class SprutReconnectGateTest {
    @Test public void networkAndTimerConsumeExactlyOnePendingAttempt() {
        for (boolean networkFirst : new boolean[]{false, true}) {
            SprutReconnectGate gate = new SprutReconnectGate();
            long timer = gate.arm();
            long network = gate.pending();
            assertTrue(gate.take(networkFirst ? network : timer));
            assertFalse(gate.take(networkFirst ? timer : network));
            assertEquals(0L, gate.pending());
        }
    }

    @Test public void duplicateFailureAndLateNetworkCannotReplaceNewTimer() {
        SprutReconnectGate gate = new SprutReconnectGate();
        long old = gate.arm();
        assertEquals(0L, gate.arm());
        gate.cancel();
        long next = gate.arm();
        assertFalse(gate.take(old));
        assertEquals(next, gate.pending());
        assertTrue(gate.take(next));
        assertFalse(gate.take(0));
    }
}
