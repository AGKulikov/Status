/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import java.lang.reflect.Field;
import org.junit.Test;
import static org.junit.Assert.*;

public class NavigatorStartupRejectionsTest {
    @Test public void repeatedRejectedReplayHasBoundedEventsAndExplicitAttemptCounters() {
        NavigatorStartupRejections rejects=new NavigatorStartupRejections();
        int retained=0;
        for(int i=0;i<1000;i++)for(NavigatorStartupRejections.Reason reason:NavigatorStartupRejections.Reason.values())
            if(rejects.record(reason))retained++;
        assertEquals(NavigatorStartupRejections.Reason.values().length,retained);
        assertEquals(1000L*retained,rejects.total());
        assertTrue(rejects.summary().contains("clock_order:1000"));
        assertTrue(rejects.summary().contains("received_records_including_replay"));
        assertTrue(rejects.summary().length()<500);
    }
    @Test public void fixedCountersSaturateWithoutOverflow() throws Exception {
        NavigatorStartupRejections rejects=new NavigatorStartupRejections();
        Field counts=NavigatorStartupRejections.class.getDeclaredField("counts");counts.setAccessible(true);
        long[] values=(long[])counts.get(rejects);
        values[NavigatorStartupRejections.Reason.CLOCK_ORDER.ordinal()]=NavigatorStartupRejections.MAX_COUNT-1;
        Field total=NavigatorStartupRejections.class.getDeclaredField("total");total.setAccessible(true);
        total.setLong(rejects,NavigatorStartupRejections.MAX_COUNT-1);
        for(int i=0;i<3;i++)assertFalse(rejects.record(NavigatorStartupRejections.Reason.CLOCK_ORDER));
        assertEquals(NavigatorStartupRejections.MAX_COUNT,rejects.total());
        assertTrue(rejects.summary().contains("clock_order:"+NavigatorStartupRejections.MAX_COUNT));
        assertTrue(rejects.summary().contains("counts_saturated=true"));
    }
}
