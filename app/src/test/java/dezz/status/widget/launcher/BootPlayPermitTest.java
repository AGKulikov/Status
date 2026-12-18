// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget.launcher;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import static org.junit.Assert.*;
import static dezz.status.widget.launcher.BootPlayPermit.Decision.*;

public final class BootPlayPermitTest {
    @Test public void wifiLostDuringPrepareWaitsUntilSamePlanIsOnlineAgain() {
        AtomicBoolean current = new AtomicBoolean(true);
        AtomicBoolean wifi = new AtomicBoolean(true);
        BootPlayPermit permit = new BootPlayPermit(current::get, wifi::get);
        assertTrue(permit.getAsBoolean());
        wifi.set(false);
        assertEquals(WAIT_FOR_WIFI, BootPlayPermit.beforePlay(permit));
        assertTrue(permit.getAsBoolean());
        wifi.set(true);
        assertEquals(SEND, BootPlayPermit.beforePlay(permit));
        current.set(false);
        assertEquals(CANCEL, BootPlayPermit.beforePlay(permit));
    }

    @Test public void lateManualCancellationAlwaysWins() {
        for (boolean connected : new boolean[]{true,false}) {
            AtomicBoolean current = new AtomicBoolean(true);
            BootPlayPermit permit = new BootPlayPermit(current::get, () -> {
                current.set(false);
                return connected;
            });
            assertEquals(CANCEL, BootPlayPermit.beforePlay(permit));
        }
    }

    @Test public void revokedPlanDoesNotTouchNetworkAndManualCommandsHaveNoWifiCondition() {
        assertEquals(CANCEL, BootPlayPermit.beforePlay(
                new BootPlayPermit(() -> false, () -> {throw new AssertionError();})));
        assertEquals(SEND, BootPlayPermit.beforePlay(null));
        assertEquals(SEND, BootPlayPermit.beforePlay(() -> true));
        assertEquals(CANCEL, BootPlayPermit.beforePlay(() -> false));
    }
}
