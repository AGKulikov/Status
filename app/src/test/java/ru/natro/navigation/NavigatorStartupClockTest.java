/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import java.lang.reflect.Method;
import org.junit.Test;
import static org.junit.Assert.*;

/** Exercises the production capture ordering and the real Natro decoder, not hand-made clocks. */
public class NavigatorStartupClockTest {
    private static final StackTraceElement[] STACK = {
            new StackTraceElement("example.Provider", "onCreate", null, 9) };
    private static final class Clock implements NavigatorStartupClock.Source {
        long now, suspended;
        final StringBuilder order = new StringBuilder();
        Clock(long now) { this.now = now; }
        public long uptimeMillis() { order.append("uptime;"); return now++ - suspended; }
        public long elapsedRealtime() { order.append("elapsed;"); return now++; }
    }

    @Test public void delayedStackOnFreshBootSurvivesStrictDecoderAndImmutableReplay() throws Exception {
        NavigatorStartupTrace trace = new NavigatorStartupTrace(0, "main", 71);
        Clock clock = new Clock(2000);
        String record = NavigatorStartupClock.sample(trace, clock, () -> {
            clock.order.append("stack;"); clock.now += 27; return STACK;
        });
        assertEquals("elapsed;stack;uptime;elapsed;", clock.order.toString());
        assertNotNull(record);
        assertTrue(record.contains("mod="+NavigatorStartupBuildIdentity.VERSION+";format=3;"));
        assertTrue(record.contains("elapsed=2029;uptime=2028;"));
        assertNotNull(decode(record));
        assertArrayEquals(new String[]{record}, trace.replay(8000));
        assertNotNull(decode(trace.replay(20000)[0]));
        // The old before-capture elapsed / after-capture uptime pair really was rejected.
        NavigatorStartupTrace old = new NavigatorStartupTrace(0, "main", 71);
        assertNull(decode(old.sample(2000,2027,STACK)));
    }

    @Test public void orderedReadAlsoProtectsMarkersAndTerminalAcrossClockReadDelay() throws Exception {
        NavigatorStartupTrace trace = new NavigatorStartupTrace(0, "main", 71);
        Clock clock = new Clock(100);
        NavigatorStartupClock.Reading at = NavigatorStartupClock.read(clock);
        assertEquals("uptime;elapsed;",clock.order.toString());
        assertNotNull(decode(trace.marker(at.elapsed,at.uptime,"application_enter","example.Application")));
        clock.now=10000;clock.suspended=3000;
        at=NavigatorStartupClock.read(clock);
        String terminal=trace.finish(at.elapsed,at.uptime,"bridge_connected");
        assertTrue(terminal.contains("elapsed=10001;uptime=7000;"));
        assertNotNull(decode(terminal));
    }

    @Test public void captureCrossingLifetimeCannotEmitLateStackOrLoseTerminalReplay() throws Exception {
        NavigatorStartupTrace trace = new NavigatorStartupTrace(0, "main", 71);
        Clock clock = new Clock(18000);
        assertNull(NavigatorStartupClock.sample(trace,clock,()->{clock.now+=2100;return STACK;}));
        NavigatorStartupClock.Reading at=NavigatorStartupClock.read(clock);
        assertFalse(trace.active(at.elapsed));
        String terminal=trace.finish(at.elapsed,at.uptime,"watch_complete");
        assertNotNull(decode(terminal));
        assertArrayEquals(new String[]{terminal},trace.replay(at.elapsed));
        assertFalse(trace.hasReplay());
    }

    @Test public void lateWorkerReportsQueueDelaySeparatelyFromProbeAndConsumesMissedSlots() throws Exception {
        NavigatorStartupTrace trace=new NavigatorStartupTrace(0,"main",71);
        Clock clock=new Clock(7000);
        String record=NavigatorStartupClock.sample(trace,clock,()->{clock.now+=1000;return STACK;},
                ()->Thread.State.RUNNABLE);
        assertNotNull(decode(record));
        assertTrue(record.contains("sample=3;"));
        assertTrue(record.contains("probe=2000:5000:1002:1;"));
        assertEquals(12000,trace.nextSampleAt());
        assertNull(trace.sample(8003,8003,STACK));
        String next=trace.sample(12000,12000,STACK);
        assertNotNull(decode(next));assertTrue(next.contains("probe=12000:0:0:-1;"));
    }

    @Test public void terminalRaceWhileCapturingCannotReopenSampler() throws Exception {
        NavigatorStartupTrace trace=new NavigatorStartupTrace(0,"main",71);
        Clock clock=new Clock(2000);
        String[] terminal={null};
        assertNull(NavigatorStartupClock.sample(trace,clock,()->{
            terminal[0]=trace.finish(2001,2001,"bridge_connected");return STACK;
        }));
        assertNotNull(decode(terminal[0]));
        assertArrayEquals(terminal,trace.replay(8000));
    }

    private static Object decode(String record) throws Exception {
        Method parse=Class.forName("dezz.status.widget.diagnostics.NavigatorStartupEvent")
                .getDeclaredMethod("parse",String.class);
        parse.setAccessible(true);
        return parse.invoke(null,"1.000 71 71 I NatroNavStartup: "+record);
    }
}
