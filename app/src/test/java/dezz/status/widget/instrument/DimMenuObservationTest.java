/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import org.junit.Test;
import static org.junit.Assert.*;

public final class DimMenuObservationTest {
    @Test public void firstPidNoiseAndRepeatsCannotProduceAProcessEdge() {
        DimMenuObservation monitor = new DimMenuObservation();
        String marker = "SYSTEM_ALERT_WINDOW: allow\nNATRO_DIM_PID=";
        assertFalse(monitor.restarted(marker + "73"));
        assertFalse(monitor.restarted(null));
        assertFalse(monitor.restarted(marker + "73 84"));
        assertFalse(monitor.restarted(marker + "83\nNATRO_DIM_PID=93"));
        assertFalse(monitor.restarted(marker + "9999999999999"));
        assertFalse(monitor.restarted(marker + "73"));
        assertTrue(monitor.restarted(marker + "74"));
        assertFalse(monitor.restarted(marker));
        assertTrue(monitor.restarted(marker + "74"));
        assertFalse(monitor.restarted(marker + "74"));
    }

    @Test public void snapshotContainsOnlyAllowlistedDimWindowFacts() {
        String snapshot = "SYSTEM_ALERT_WINDOW: allow\nNATRO_DIM_PID=513\n"
                + "NATRO_DIM_GLOBAL=1\nNATRO_DIM_LAYER\n"
                + "  Window #5 Window{03e7 u0 private media title}:\n"
                + "    mDisplayId=2 stackId=1\n"
                + "    mOwnerUid=1000 mShowToOwnerOnly=false package=com.ecarx.dimmenu appop=SYSTEM_ALERT_WINDOW\n"
                + "    mAttrs={(0,0)(fillx70) gr=BOTTOM ty=APPLICATION_OVERLAY}\n"
                + "    mHasSurface=true isVisible=true\n"
                + "    mFrame=[0,660][1920,720]\n"
                + "  Window #6 Window{8b67 u0 com.ecarx.dimmenu}:\n"
                + "    mDisplayId=3 stackId=3\n"
                + "    mOwnerUid=10 package=com.ecarx.dimmenu.other\n"
                + "    mHasSurface=false\n";
        String result = DimMenuObservation.describe(snapshot,"513");
        assertEquals("process=same appop=allow global_mode=1 sf_name_match=yes window={display=2 ty=APPLICATION_OVERLAY "
                + "mHasSurface=true isVisible=true mFrame=[0,660][1920,720]} physical_pixels=unobserved",result);
        assertTrue(DimMenuObservation.describe(snapshot,"12").contains("process=different"));
        assertTrue(DimMenuObservation.describe(null,"12").contains("window=unconfirmed"));
        assertTrue(DimMenuObservation.describe("mDisplayId=2\nmOwnerUid=20 package=unknown","12")
                .contains("window=unconfirmed"));
    }
}
