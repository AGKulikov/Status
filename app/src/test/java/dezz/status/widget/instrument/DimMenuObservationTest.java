/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import org.junit.Test;
import static org.junit.Assert.*;

public final class DimMenuObservationTest {
    @Test public void diagnosticHintRequiresOneUnambiguousMarkerAndDoesNotRevealPid() {
        String marker = "SYSTEM_ALERT_WINDOW: allow\nNATRO_DIM_PID=";
        assertEquals("unknown", DimMenuObservation.processState(null));
        assertEquals("unknown", DimMenuObservation.processState("SYSTEM_ALERT_WINDOW: allow"));
        assertEquals("absent", DimMenuObservation.processState(marker));
        assertEquals("present", DimMenuObservation.processState(marker + "321"));
        assertEquals("unknown", DimMenuObservation.processState(marker + "1 2"));
        assertEquals("unknown", DimMenuObservation.processState(marker + "1\nNATRO_DIM_PID=2"));
    }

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

    @Test public void keyAndPauseHaveIndependentBudgetsAndNeverGrantPriority() {
        DimMenuObservation monitor = new DimMenuObservation();
        assertFalse(monitor.admitMedia(false, 100, 1601));
        assertFalse(monitor.admitMedia(false, 100, 99));
        assertTrue(monitor.admitMedia(false, 2000, 2010));
        assertFalse(monitor.admitMedia(false, 2100, 2110));
        assertTrue(monitor.admitMedia(true, 3100, 3110));
        assertFalse(monitor.admitMedia(true, 3400, 3450));
        assertTrue(monitor.admitMedia(false, 32000, 32010));
        assertTrue(monitor.admitMedia(true, 33100, 33110));
        assertFalse(monitor.restarted("NATRO_DIM_PID=513"));
        assertFalse(DimMenuObservation.SNAPSHOT.contains("appops set"));
        assertFalse(DimMenuObservation.SNAPSHOT.contains("settings put"));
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
        assertEquals(result.replace("process=same", "process=present"),
                DimMenuObservation.describe(snapshot, null));
        assertEquals("process=same appop=allow global_mode=1 sf_name_match=yes window={display=2 ty=APPLICATION_OVERLAY "
                + "mHasSurface=true isVisible=true mFrame=[0,660][1920,720]} physical_pixels=unobserved",result);
        assertTrue(DimMenuObservation.describe(snapshot,"12").contains("process=different"));
        assertTrue(DimMenuObservation.describe(null,"12").contains("window=unconfirmed"));
        assertTrue(DimMenuObservation.describe("mDisplayId=2\nmOwnerUid=20 package=unknown","12")
                .contains("window=unconfirmed"));
    }
}
