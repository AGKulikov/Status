/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.car;

import org.junit.Test;
import static org.junit.Assert.*;

public final class CameraCommandPolicyTest {
    @Test public void missingFeedbackDoesNotReplayASwitchPulse() {
        int writes = 0, ordinary = 0;
        for (int i = 0; i < 40; i++) {
            boolean send = i < 8 && i % 3 == 0;
            if (CameraCommandPolicy.mayWrite("vehicle.camera_360", i, send)) writes++;
            if (CameraCommandPolicy.mayWrite("vehicle.screen_theme", i, send)) ordinary++;
        }
        assertEquals(1, writes);
        assertEquals(3, ordinary);
    }

    @Test public void thirdPhysicalPressDoesNotJoinSecondTimeout() {
        String id = "vehicle.camera_360";
        assertTrue(CameraCommandPolicy.freshPress(id, true, 55424, 58392));
        assertTrue(CameraCommandPolicy.freshPress(id, true, 55424, 57424));
        assertFalse(CameraCommandPolicy.freshPress(id, true, 55424, 57423));
        assertTrue(CameraCommandPolicy.stale(id, true, 56000, 58392));
        assertFalse(CameraCommandPolicy.stale(id, true, 56000, 56005));
        assertFalse(CameraCommandPolicy.stale("climate", true, 56000, 58392));
        assertTrue(CameraCommandPolicy.superseded(id, CameraCommandPolicy.REPLACED));
        assertFalse(CameraCommandPolicy.superseded(id, null));
        assertFalse(CameraCommandPolicy.superseded("climate", CameraCommandPolicy.REPLACED));
        assertFalse(CameraCommandPolicy.freshPress(id, true, 55424, 56000));
        assertFalse(CameraCommandPolicy.freshPress(id, true, -1, 58392));
        assertFalse(CameraCommandPolicy.freshPress(id, true, 58392, 55424));
        assertFalse(CameraCommandPolicy.freshPress(id, false, 55424, 58392));
        assertFalse(CameraCommandPolicy.freshPress("climate", true, 55424, 58392));
    }
}
