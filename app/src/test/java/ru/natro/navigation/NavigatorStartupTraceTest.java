/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;
import org.junit.Test;
import static org.junit.Assert.*;

public class NavigatorStartupTraceTest {
    @Test public void samplesAreFiniteAndCancelledAtCheckpointOrConnection() {
        NavigatorStartupTrace trace=new NavigatorStartupTrace(100,"main",7);
        assertNull(trace.sample(2099,2099,new StackTraceElement[0]));
        for(long at:NavigatorStartupTrace.SAMPLE_AT_MS)
            assertNotNull(trace.sample(100+at,100+at,new StackTraceElement[0]));
        assertNull(trace.sample(19100,19100,new StackTraceElement[0]));
        assertFalse(trace.active(20100));
        assertNotNull(trace.finish(20100,20100,"watch_complete"));
        assertNull(trace.finish(20101,20101,"watch_complete"));
        assertNull(trace.marker(20102,20102,"provider_enter","example.Provider"));
        NavigatorStartupTrace passport=new NavigatorStartupTrace(0,"passport",9);
        assertNotNull(passport.finish(100,100,"checkpoint_complete"));
        assertFalse(passport.active(101));
        assertNull(passport.sample(2000,2000,new StackTraceElement[0]));
    }
    @Test public void stackAndTotalByteBudgetExcludePrivateTextAndReserveTerminal() {
        NavigatorStartupTrace trace=new NavigatorStartupTrace(0,"main",1);
        StackTraceElement[] frames=new StackTraceElement[100];
        for(int i=0;i<frames.length;i++)frames[i]=new StackTraceElement("sample.Provider","method","private-password.java",7);
        String stack=trace.sample(2000,2000,frames);
        assertTrue(stack.contains("count=32"));assertTrue(stack.contains("truncated=1"));
        assertFalse(stack.contains("private-password"));
        int bytes=stack.length();
        for(int i=0;i<1000;i++) {
            String record=trace.marker(2001,2001,"provider_enter","account@example.org token=secret");
            if(record!=null){bytes+=record.length();assertTrue(record.contains("component=other"));assertFalse(record.contains("secret"));}
        }
        String terminal=trace.finish(2002,2002,"bridge_connected");
        assertNotNull(terminal);assertTrue(terminal.contains("truncated=1"));
        assertTrue(bytes+terminal.length()<=12*1024);
    }
    @Test public void onlyMainAndPassportAreObserved() {
        assertEquals("main",NavigatorStartupTrace.role("ru.yandex.yandexnavi"));
        assertEquals("passport",NavigatorStartupTrace.role("ru.yandex.yandexnavi:passport"));
        assertNull(NavigatorStartupTrace.role("ru.yandex.yandexnavi:metrica"));
        assertNull(NavigatorStartupTrace.role("ru.yandex.yandexnavi.fake"));
    }
    @Test public void providerFloodCannotConsumeAnyStackOrTerminalAndLatestComponentSurvives() {
        NavigatorStartupTrace trace=new NavigatorStartupTrace(0,"main",71);
        int bytes=0;
        for(int i=0;i<1000;i++) {
            String marker=trace.marker(1,1,"provider_enter","example.Provider"+i);
            if(marker!=null)bytes+=marker.length();
        }
        StackTraceElement[] stack=new StackTraceElement[32];
        for(int i=0;i<stack.length;i++)stack[i]=new StackTraceElement("example.NativeProvider","initialize",null,-2);
        for(long at:NavigatorStartupTrace.SAMPLE_AT_MS) {
            String sample=trace.sample(at,at,stack);
            assertNotNull("sample at "+at,sample);
            assertTrue(sample.contains("component=example.Provider999"));
            bytes+=sample.length();
        }
        String terminal=trace.finish(20000,20000,"watch_complete");
        assertNotNull(terminal);assertTrue(bytes+terminal.length()<=NavigatorStartupTrace.MAX_BYTES);
    }
    @Test public void twoImmutableReplaysKeepOriginalClockIdentityAndIncludeEarlyTerminal() {
        NavigatorStartupTrace trace=new NavigatorStartupTrace(100,"passport",71);
        String marker=trace.marker(110,110,"application_enter","example.Application");
        String terminal=trace.finish(200,200,"checkpoint_complete");
        assertEquals(0,trace.replay(8099).length);
        String[] first=trace.replay(8100);
        assertArrayEquals(new String[]{marker,terminal},first);
        assertEquals(0,trace.replay(8100).length);
        first[0]="caller mutation";
        assertArrayEquals(new String[]{marker,terminal},trace.replay(20100));
        assertFalse(trace.hasReplay());
        assertEquals(0,trace.replay(30000).length);
        assertNull(trace.sample(5000,5000,new StackTraceElement[0]));
    }
    @Test public void delayedWorkerCoalescesExpiredReplaySlots() {
        NavigatorStartupTrace trace=new NavigatorStartupTrace(0,"main",71);
        String marker=trace.marker(1,1,"application_enter","example.Application");
        String terminal=trace.finish(25000,25000,"watch_complete");
        assertArrayEquals(new String[]{marker,terminal},trace.replay(25000));
        assertFalse(trace.hasReplay());
    }
}
