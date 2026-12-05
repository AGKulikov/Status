/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class NavigatorStartupMilestoneBudgetTest {
    @Test public void fullTimingCapsuleKeepsAllReservesAtWorstNumericAndClassLengths() {
        long start=1_000_000_000_000_000L;
        NavigatorStartupTrace trace=new NavigatorStartupTrace(start,"main",Integer.MAX_VALUE);
        for(int slot=0;slot<3;slot++) {
            trace.span(start+10000,slot,0,1);trace.span(start+19998,slot,1,9999);
        }
        String name="a"+new String(new char[191]).replace('\0','b');
        List<String> records=new ArrayList<>();
        for(int i=0;i<1_000_010;i++) {
            String record=trace.marker(start+19999,start+19999,"provider_enter",name);
            if(record!=null)records.add(record);
        }
        for(String phase:new String[]{"activity_enter","activity_constructed","main_checkpoint"}) {
            String record=trace.marker(start+19999,start+19999,phase,name);
            assertNotNull(phase,record);assertTrue(record.length()<=576);records.add(record);
        }
        StackTraceElement[] stack=new StackTraceElement[32];
        for(int i=0;i<32;i++)stack[i]=new StackTraceElement(name,"load",null,Integer.MAX_VALUE);
        String sample=trace.sample(start+19999,start+19999,stack);
        assertNotNull(sample);assertTrue(sample.length()<=1900);records.add(sample);
        assertTrue(sample.contains("cpu=9998|9998|9998"));
        assertTrue(sample.contains("sample=5;"));
        for(int i=0;i<4;i++) assertNull(trace.sample(start+19999,start+19999,stack));
        String terminal=trace.finish(start+20000,start+20000,"watch_complete");
        assertNotNull(terminal);assertTrue(terminal.length()<=576);records.add(terminal);
        int bytes=records.stream().mapToInt(String::length).sum();
        assertTrue("unique "+bytes,bytes<=12*1024);
        assertTrue("two replay worst case",3*bytes<=36*1024);
        assertTrue(terminal.contains("spans=2:10000:19998|2:10000:19998|2:10000:19998"));
    }
    @Test public void milestoneReservationWorksBeforeAttemptCeilingAndIsIndependentOfOrder() {
        for(String[] order:new String[][] {
                {"activity_enter","activity_constructed","main_checkpoint"},
                {"main_checkpoint","activity_enter","activity_constructed"}}) {
            NavigatorStartupTrace trace=new NavigatorStartupTrace(0,"main",71);
            int dropped=0;
            for(int i=0;i<20;i++)
                if(trace.marker(1,1,"provider_enter","example.Provider"+i)==null)dropped++;
            assertTrue("byte budget is exhausted before the128-attempt ceiling",dropped>0);
            for(String phase:order) {
                assertNotNull("reserved "+phase,trace.marker(2,2,phase,"example.Activity"));
                for(int i=0;i<10;i++)trace.marker(3,3,"provider_constructed","example.Provider");
            }
            assertNotNull(trace.finish(4,4,"bridge_connected"));
        }
    }

    @Test public void providerFloodAndRepeatedActivityCannotStarveFirstMilestonesOrSamples() {
        long start=1_000_000_000_000_000L;
        NavigatorStartupTrace trace=new NavigatorStartupTrace(start,"main",Integer.MAX_VALUE);
        String longestClass="a"+new String(new char[191]).replace('\0','b');
        List<String> retained=new ArrayList<>();
        int providerDrops=0,allDrops=0;
        for(int i=0;i<1000;i++) {
            String record=trace.marker(start+1,start+1,"provider_enter",longestClass);
            if(record==null){providerDrops++;allDrops++;}else retained.add(record);
        }
        String enter=trace.marker(start+2,start+2,"activity_enter",longestClass);
        assertNotNull("first activity survives both provider byte budget and attempt ceiling",enter);
        retained.add(enter);
        for(int i=0;i<1000;i++) {
            String record=trace.marker(start+3,start+3,"activity_enter",longestClass);
            if(record==null)allDrops++;else retained.add(record);
        }
        String constructed=trace.marker(start+4,start+4,"activity_constructed",longestClass);
        String checkpoint=trace.marker(start+5,start+5,"main_checkpoint",null);
        assertNotNull(constructed);assertNotNull(checkpoint);
        retained.add(constructed);retained.add(checkpoint);

        StackTraceElement[] stack=new StackTraceElement[32];
        String[] firstReplay=null;
        for(int i=0;i<stack.length;i++)
            stack[i]=new StackTraceElement(longestClass,"load", "private-token.java",Integer.MAX_VALUE);
        for(long at:NavigatorStartupTrace.SAMPLE_AT_MS) {
            String sample=trace.sample(start+at,start+at,stack);
            assertNotNull("reserved sample at "+at,sample);
            assertFalse(sample.contains("private-token"));
            retained.add(sample);
            if(at==8000) {
                firstReplay=trace.replay(start+at);
                assertArrayEquals(retained.toArray(new String[0]),firstReplay);
            }
        }
        String terminal=trace.finish(start+20000,start+20000,"watch_complete");
        assertNotNull(terminal);assertTrue("terminal reserve",terminal.length()<=576);
        assertEquals(providerDrops,counter(terminal,"provider_dropped"));
        assertEquals(allDrops,counter(terminal,"dropped"));
        retained.add(terminal);
        int unique=retained.stream().mapToInt(String::length).sum();
        assertTrue("12 KiB unique: "+unique,unique<=12*1024);
        String[] second=trace.replay(start+20000);
        assertArrayEquals(retained.toArray(new String[0]),second);
        int traffic=unique;
        for(String record:firstReplay)traffic+=record.length();
        for(String record:second)traffic+=record.length();
        assertTrue("36 KiB including both replays: "+traffic,traffic<=36*1024);
    }

    @Test public void failedActivityUsesCompletionReservationAndFinishStillFencesMilestones() {
        NavigatorStartupTrace trace=new NavigatorStartupTrace(0,"main",71);
        for(int i=0;i<1000;i++)trace.marker(1,1,"provider_constructed","example.Provider");
        assertNotNull(trace.marker(2,2,"activity_enter","example.Activity"));
        assertNotNull(trace.marker(3,3,"activity_failed","example.Activity"));
        assertNotNull(trace.marker(4,4,"main_checkpoint",null));
        assertNotNull(trace.finish(5,5,"bridge_connected"));
        assertNull(trace.marker(6,6,"activity_constructed","example.Activity"));
        assertNull(trace.marker(7,7,"main_checkpoint",null));
        assertNull(trace.sample(2000,2000,new StackTraceElement[0]));
        NavigatorStartupTrace expired=new NavigatorStartupTrace(0,"main",71);
        assertNull(expired.marker(20000,20000,"activity_enter","example.Activity"));
        assertNotNull(expired.finish(20000,20000,"watch_complete"));
    }

    @Test public void providerDropCounterSaturatesWithoutGrowingWireOrReopeningBudget() {
        NavigatorStartupTrace trace=new NavigatorStartupTrace(0,"main",71);
        for(int i=0;i<1_000_010;i++)trace.marker(1,1,"provider_enter",null);
        assertNotNull(trace.marker(2,2,"activity_enter","example.Activity"));
        assertNotNull(trace.marker(3,3,"activity_constructed","example.Activity"));
        assertNotNull(trace.marker(4,4,"main_checkpoint",null));
        String terminal=trace.finish(5,5,"bridge_connected");
        assertEquals(999999,counter(terminal,"provider_dropped"));
        assertEquals(999999,counter(terminal,"dropped"));
        assertTrue(terminal.length()<=576);
    }

    private static int counter(String line,String key) {
        String marker=";"+key+"=";int start=line.indexOf(marker);
        assertTrue("missing "+key+" in "+line,start>=0);
        start+=marker.length();return Integer.parseInt(line.substring(start,line.indexOf(';',start)));
    }
}
