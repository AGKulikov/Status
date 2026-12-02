/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;
import org.junit.Test;
import static org.junit.Assert.*;

public class NavigatorStartupDeduplicatorTest {
    private static final String RECORD="100.000 71 71 I NatroNavStartup: v=1;mod=3.6.4;role=main;pid=71;elapsed=10000;uptime=9900;start=2000;seq=3;phase=bridge_connected;component=example.Application;sample=1;count=0;truncated=0;dropped=0;frames=none";
    private static NavigatorStartupEvent event(String value){NavigatorStartupEvent event=NavigatorStartupEvent.parse(value);assertNotNull(event);return event;}
    @Test public void replayWallClockDoesNotDuplicateRecordButPidReuseAndRoleRemainSeparate() {
        NavigatorStartupDeduplicator dedup=new NavigatorStartupDeduplicator();
        NavigatorStartupEvent original=event(RECORD);
        assertEquals(NavigatorStartupDeduplicator.Result.NEW,dedup.classify(original));dedup.accepted(original);
        assertEquals(NavigatorStartupDeduplicator.Result.DUPLICATE,dedup.classify(event(RECORD.replace("100.000","500.000"))));
        assertEquals(NavigatorStartupDeduplicator.Result.NEW,dedup.classify(event(RECORD.replace("start=2000","start=3000"))));
        assertEquals(NavigatorStartupDeduplicator.Result.NEW,dedup.classify(event(RECORD.replace("role=main","role=passport"))));
        assertEquals(NavigatorStartupDeduplicator.Result.NEW,dedup.classify(event(RECORD.replace("mod=3.6.4","mod=3.6.3"))));
    }
    @Test public void conflictingTerminalIsVisibleAndRateRejectedRecordCanBeRecovered() {
        NavigatorStartupDeduplicator dedup=new NavigatorStartupDeduplicator();
        NavigatorStartupEvent original=event(RECORD);
        assertEquals(NavigatorStartupDeduplicator.Result.NEW,dedup.classify(original));
        assertEquals(NavigatorStartupDeduplicator.Result.NEW,dedup.classify(original));
        dedup.accepted(original);
        NavigatorStartupEvent terminal=event(RECORD.replace("dropped=0","dropped=7").replace("truncated=0","truncated=1"));
        assertEquals(NavigatorStartupDeduplicator.Result.CONFLICT,dedup.classify(terminal));
        dedup.accepted(terminal);
        assertEquals(NavigatorStartupDeduplicator.Result.DUPLICATE,dedup.classify(terminal));
    }
    @Test public void retentionAndMonotonicFreshnessAreBounded() {
        NavigatorStartupDeduplicator dedup=new NavigatorStartupDeduplicator();
        for(int seq=1;seq<=1000;seq++)dedup.accepted(event(RECORD.replace("seq=3","seq="+seq)));
        assertEquals(NavigatorStartupDeduplicator.LIMIT,dedup.size());
        NavigatorStartupEvent original=event(RECORD);
        assertTrue(original.recent(11000));assertTrue(original.recent(130000));
        assertFalse(original.recent(130001));assertFalse(original.recent(8999));
        assertTrue(event(RECORD.replace("100.000","1.000")).recent(11000));
    }
}
