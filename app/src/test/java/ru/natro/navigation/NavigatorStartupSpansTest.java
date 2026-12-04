/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;
import org.junit.Test;
import static org.junit.Assert.*;

public class NavigatorStartupSpansTest {
    @Test public void firstInclusiveCallsKeepNestedNativeDurationAndOriginalFailure() {
        NavigatorStartupSpans spans=new NavigatorStartupSpans();
        assertEquals("0:0:0|0:0:0|0:0:0",spans.wire(0));
        spans.begin(0,100);spans.begin(1,300);spans.end(1,1500,false);spans.end(0,2000,false);
        spans.begin(2,2500);spans.end(2,9000,true);
        spans.begin(0,11000);spans.end(0,12000,false); // first invocation remains immutable
        assertEquals("2:100:2000|2:300:1500|3:2500:9000",spans.wire(13000));
    }
    @Test public void sampleTimestampPrecedesConcurrentCallbackWithoutFutureFields() {
        NavigatorStartupSpans spans=new NavigatorStartupSpans();
        spans.begin(0,2000);spans.end(0,5000,false);
        assertEquals("0:0:0|0:0:0|0:0:0",spans.wire(1999));
        assertEquals("1:2000:0|0:0:0|0:0:0",spans.wire(4999));
        assertEquals("2:2000:5000|0:0:0|0:0:0",spans.wire(5000));
    }
    @Test public void invalidLateAndUnpairedCallbacksNeverInventCompletion() {
        NavigatorStartupSpans spans=new NavigatorStartupSpans();
        spans.end(0,1,false);spans.begin(-1,1);spans.begin(3,1);spans.begin(1,-1);spans.begin(1,20000);
        spans.begin(0,100);spans.end(0,99,false);spans.end(0,20000,false);
        assertEquals("1:100:0|0:0:0|0:0:0",spans.wire(20000));
    }
    @Test public void reentrantCallClosesOnlyAtOuterReturnAndSaturationStaysUnknown() {
        NavigatorStartupSpans spans=new NavigatorStartupSpans();
        spans.begin(1,100);spans.begin(1,110);spans.end(1,200,false);
        assertEquals("0:0:0|1:100:0|0:0:0",spans.wire(200));
        spans.end(1,300,false);assertEquals("0:0:0|2:100:300|0:0:0",spans.wire(300));
        for(int i=0;i<65540;i++)spans.begin(2,100);
        for(int i=0;i<65540;i++)spans.end(2,200,false);
        assertTrue(spans.wire(300).endsWith("|1:100:0"));
    }
    @Test public void timingAddsNoEventsAndRetainedReplayCannotChangeAfterCallbacksOrFinish() {
        NavigatorStartupTrace trace=new NavigatorStartupTrace(1000,"main",71);
        trace.span(1100,0,0);
        String early=trace.marker(1200,1200,"application_constructed","example.Application");
        trace.span(1500,0,1);trace.span(1600,2,0);
        String terminal=trace.finish(2000,2000,"bridge_connected");
        trace.span(2100,2,1);trace.span(2100,1,0);
        String[] replay=trace.replay(9000);
        assertArrayEquals(new String[]{early,terminal},replay);
        assertTrue(early.contains("spans=1:100:0|0:0:0|0:0:0"));
        assertTrue(terminal.contains("spans=2:100:500|0:0:0|1:600:0"));
        assertArrayEquals(replay,trace.replay(21000));
    }
}
