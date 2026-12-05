/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

/** Runs the actual proprietary-free producer through Natro's decoder/dedup after a late start. */
public class NavigatorStartupReplayIntegrationTest {
    @Test public void readerStartingAtSevenSecondsRecoversEveryStackOnceWithinTrafficBudget() throws Exception {
        Class<?> type=Class.forName("ru.natro.navigation.NavigatorStartupTrace");
        Constructor<?> constructor=type.getDeclaredConstructor(long.class,String.class,int.class);
        constructor.setAccessible(true);Object producer=constructor.newInstance(0L,"main",71);
        Method marker=method(type,"marker",long.class,long.class,String.class,String.class);
        Method sample=method(type,"sample",long.class,long.class,StackTraceElement[].class);
        Method replay=method(type,"replay",long.class);
        Method finish=method(type,"finish",long.class,long.class,String.class);
        Method span=method(type,"span",long.class,int.class,int.class,long.class);
        span.invoke(producer,0L,0,0,1000L);
        List<String> wire=new ArrayList<>();int uniqueBytes=0;
        // Every initial provider record is lost to logcat rotation before the reader starts.
        for(int i=0;i<500;i++) {
            String record=(String)marker.invoke(producer,1L,1L,"provider_enter","example.Provider"+i);
            if(record!=null)uniqueBytes+=record.length();
        }
        span.invoke(producer,50L,1,0,1050L);span.invoke(producer,500L,1,1,1100L);
        span.invoke(producer,900L,0,1,1200L);span.invoke(producer,950L,2,0,1250L);
        String[] phases={"activity_enter","activity_constructed","main_checkpoint"};
        for(String phase:phases) {
            String record=(String)marker.invoke(producer,1000L,1000L,phase,"example.MapActivity");
            assertNotNull("reserved "+phase,record);uniqueBytes+=record.length();
        }
        StackTraceElement[] stack={new StackTraceElement("example.Provider","onCreate",null,9)};
        for(long at:new long[]{2000,5000,8000,12000,18000}) {
            if(at==5000)span.invoke(producer,3500L,2,1,1450L);
            String record=(String)sample.invoke(producer,at,at,stack);
            assertNotNull(record);uniqueBytes+=record.length();
            if(at>=7000)wire.add(record);
            if(at==8000)for(String value:(String[])replay.invoke(producer,8000L))wire.add(value);
        }
        String terminal=(String)finish.invoke(producer,20000L,20000L,"watch_complete");
        uniqueBytes+=terminal.length();wire.add(terminal);
        String[] last=(String[])replay.invoke(producer,20000L);
        for(String value:last)wire.add(value);
        assertTrue(uniqueBytes<=12*1024);
        // Each unique record has one original and at most two immutable retransmissions.
        assertTrue(uniqueBytes+wire.stream().mapToInt(String::length).sum()<=36*1024);

        NavigatorStartupDeduplicator dedup=new NavigatorStartupDeduplicator();
        NavigatorStartupCaptureBudget budget=new NavigatorStartupCaptureBudget(7000);
        int stacks=0,terminals=0,duplicates=0,milestones=0,completedTimings=0,runningTimings=0;
        for(String record:wire) {
            // Wall clock has changed after the early events. It is delivery time, not source age.
            NavigatorStartupEvent event=NavigatorStartupEvent.parse("1.000 71 71 I NatroNavStartup: "+record);
            assertNotNull(event);assertTrue(event.recent(21000));
            if(dedup.classify(event)==NavigatorStartupDeduplicator.Result.DUPLICATE){duplicates++;continue;}
            assertTrue(budget.accept(6999,21000,event.phase));dedup.accepted(event);
            if(event.phase.equals("main_stack"))stacks++;
            if(event.phase.equals("watch_complete"))terminals++;
            for(String phase:phases)if(event.phase.equals(phase))milestones++;
            java.lang.reflect.Field version=Class.forName("ru.natro.navigation.NavigatorStartupBuildIdentity").getDeclaredField("VERSION");
            version.setAccessible(true);
            assertTrue(event.summary.contains("module="+version.get(null)));
            assertTrue(event.summary.contains("wire_format=3"));
            assertFalse(event.summary.contains("producer_provider_dropped=unknown"));
            if(event.summary.contains("map_create_duration_ms=2550")) {
                completedTimings++;
                assertTrue(event.summary.contains("application_create_cpu_ms=200"));
                assertTrue(event.summary.contains("native_runtime_init_cpu_ms=50"));
                assertTrue(event.summary.contains("map_create_cpu_ms=200"));
            }
            if(event.summary.contains("map_create_state=running"))runningTimings++;
        }
        assertEquals(5,stacks);assertEquals(1,terminals);assertEquals(3,milestones);assertTrue(duplicates>0);
        assertTrue(completedTimings>0);assertTrue(runningTimings>0);
    }
    private static Method method(Class<?> type,String name,Class<?>... parameters)throws Exception {
        Method value=type.getDeclaredMethod(name,parameters);value.setAccessible(true);return value;
    }
}
