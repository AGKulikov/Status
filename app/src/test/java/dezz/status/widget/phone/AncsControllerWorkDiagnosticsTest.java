/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;
import static dezz.status.widget.phone.AncsControllerWorkDiagnostics.Stage.*;

public class AncsControllerWorkDiagnosticsTest {
    private static final class Clock implements AncsControllerWorkDiagnostics.Clock {
        long wall, cpu;
        int reads;
        boolean failWall, failCpu;
        void at(long wall, long cpu) { this.wall = wall; this.cpu = cpu; }
        @Override public long elapsedMillis() {
            reads++;
            if (failWall) throw new IllegalStateException("private clock error");
            return wall;
        }
        @Override public long cpuMillis() {
            reads++;
            if (failCpu) throw new AssertionError("private CPU error");
            return cpu;
        }
    }

    private static AncsControllerDiagnostics.Event event(
            AncsControllerDiagnostics.Kind kind, long sequence, long received) {
        return new AncsControllerDiagnostics.Event(kind, sequence, received);
    }

    private static long number(String line, String key) {
        for (String entry : line.split(", ")) {
            if (entry.startsWith(key + "=")) return Long.parseLong(entry.substring(key.length() + 1));
            if (entry.startsWith("stages=")) {
                String[] suffixes = {"_count", "_wall_ms", "_cpu_ms", "_max_wall_ms", "_max_cpu_ms"};
                for (String stage : entry.substring(7).split("\\|")) {
                    String[] pair = stage.split(":");
                    String[] numbers = pair[1].split("/");
                    for (int i = 0; i < suffixes.length; i++) {
                        if ((pair[0] + suffixes[i]).equals(key)) return Long.parseLong(numbers[i]);
                    }
                }
            }
        }
        throw new AssertionError("Missing " + key + " in " + line);
    }

    private static void work(AncsControllerWorkDiagnostics trace, Clock clock,
                             long sequence, long started, long queue, long wall, long cpu,
                             boolean completed) {
        clock.at(started, 100L);
        AncsControllerWorkDiagnostics.Work work = trace.begin(
                event(AncsControllerDiagnostics.Kind.APP_NAME, sequence, started - queue), 2L);
        clock.at(started + wall, 100L + cpu);
        work.finish(completed);
    }

    @Test public void fieldHandlerAndFollowingBatteryQueueRemainSeparate() {
        Clock clock = new Clock();
        List<String> lines = new ArrayList<>();
        AncsControllerWorkDiagnostics trace = new AncsControllerWorkDiagnostics(clock, lines::add);
        clock.at(25_502L, 1_000L);
        AncsControllerWorkDiagnostics.Work app = trace.begin(
                event(AncsControllerDiagnostics.Kind.APP_NAME, 30L, 25_458L), 2L);
        try (AncsControllerWorkDiagnostics.Span store = app.stage(STORE_GET)) {
            try (AncsControllerWorkDiagnostics.Span wait = app.stage(STORE_LOCK_WAIT)) {
                clock.at(25_802L, 1_003L);
            }
            try (AncsControllerWorkDiagnostics.Span save = app.stage(CATALOG_UPDATE)) {
                clock.at(26_302L, 1_043L);
            }
        }
        try (AncsControllerWorkDiagnostics.Span build = app.stage(MIRROR_BUILD)) {
            clock.at(26_322L, 1_053L);
        }
        try (AncsControllerWorkDiagnostics.Span notify = app.stage(MIRROR_NOTIFY)) {
            clock.at(26_347L, 1_055L);
        }
        assertTrue("Span closure does not write diagnostics", lines.isEmpty());
        app.finish(true);
        String line = lines.get(0);
        assertEquals(30L, number(line, "callback_id"));
        assertEquals(2L, number(line, "listener_session"));
        assertEquals(44L, number(line, "queue_delay_ms"));
        assertEquals(845L, number(line, "handler_wall_ms"));
        assertEquals(55L, number(line, "handler_cpu_ms"));
        assertEquals(790L, number(line, "handler_non_cpu_ms"));
        assertEquals(800L, number(line, "store_get_wall_ms"));
        assertEquals(300L, number(line, "store_lock_wait_wall_ms"));
        assertEquals(500L, number(line, "catalog_update_wall_ms"));
        assertEquals(25L, number(line, "mirror_notify_wall_ms"));
        assertTrue(line.contains("bucket=slow"));

        clock.at(26_348L, 1_056L);
        AncsControllerWorkDiagnostics.Work battery = trace.begin(
                event(AncsControllerDiagnostics.Kind.BATTERY, 31L, 25_904L), 2L);
        clock.at(26_350L, 1_057L);
        battery.finish(true);
        line = lines.get(1);
        assertEquals(444L, number(line, "queue_delay_ms"));
        assertEquals(2L, number(line, "handler_wall_ms"));
        assertEquals(1L, number(line, "handler_cpu_ms"));
        assertTrue("Queue-only slowness gets its own slow sample", line.contains("bucket=slow"));
    }

    @Test public void repeatedStageAggregatesCountTotalAndMaximum() {
        Clock clock = new Clock();
        List<String> lines = new ArrayList<>();
        AncsControllerWorkDiagnostics trace = new AncsControllerWorkDiagnostics(clock, lines::add);
        clock.at(100L, 10L);
        AncsControllerWorkDiagnostics.Work work = trace.begin(
                event(AncsControllerDiagnostics.Kind.APP_NAME, 1L, 100L), 1L);
        try (AncsControllerWorkDiagnostics.Span ignored = work.stage(MIRROR_NOTIFY)) {
            clock.at(110L, 12L);
        }
        try (AncsControllerWorkDiagnostics.Span ignored = work.stage(MIRROR_NOTIFY)) {
            clock.at(125L, 15L);
        }
        work.finish(true);
        String line = lines.get(0);
        assertEquals(2L, number(line, "mirror_notify_count"));
        assertEquals(25L, number(line, "mirror_notify_wall_ms"));
        assertEquals(5L, number(line, "mirror_notify_cpu_ms"));
        assertEquals(15L, number(line, "mirror_notify_max_wall_ms"));
        assertEquals(3L, number(line, "mirror_notify_max_cpu_ms"));
    }

    @Test public void normalBurstCannotHideFirstSlowOrFailureAndReportsSuppressedMaximum() {
        Clock clock = new Clock();
        List<String> lines = new ArrayList<>();
        AncsControllerWorkDiagnostics trace = new AncsControllerWorkDiagnostics(clock, lines::add);
        for (int i = 0; i < 100; i++) work(trace, clock, i + 1L, i * 10L, 0L, i % 4 + 1L, 1L, true);
        assertEquals(1, lines.size());
        work(trace, clock, 101L, 1_200L, 0L, 250L, 10L, true);
        work(trace, clock, 102L, 1_600L, 0L, 1L, 1L, false);
        assertEquals(3, lines.size());
        assertTrue(lines.get(1).contains("bucket=slow"));
        assertTrue(lines.get(2).contains("bucket=failure"));
        work(trace, clock, 103L, 2_000L, 0L, 300L, 20L, true);
        work(trace, clock, 104L, 6_000L, 0L, 2L, 1L, true);
        assertEquals(99L, number(lines.get(3), "suppressed"));
        assertEquals(4L, number(lines.get(3), "window_max_wall_ms"));
        work(trace, clock, 105L, 8_000L, 0L, 400L, 30L, true);
        assertEquals(5, lines.size());
        assertEquals(1L, number(lines.get(4), "suppressed"));
        assertEquals(400L, number(lines.get(4), "window_max_wall_ms"));
    }

    @Test public void invalidAndRegressingClocksAreUnknownRatherThanClamped() {
        Clock clock = new Clock();
        List<String> lines = new ArrayList<>();
        AncsControllerWorkDiagnostics trace = new AncsControllerWorkDiagnostics(clock, lines::add);
        clock.at(100L, 50L);
        AncsControllerWorkDiagnostics.Work work = trace.begin(
                event(AncsControllerDiagnostics.Kind.APP_NAME, 1L, 120L), 1L);
        AncsControllerWorkDiagnostics.Span span = work.stage(CATALOG_UPDATE);
        clock.at(90L, 55L);
        span.close(); work.finish(true);
        String line = lines.get(0);
        assertEquals(-1L, number(line, "queue_delay_ms"));
        assertEquals(-1L, number(line, "handler_wall_ms"));
        assertEquals(-1L, number(line, "handler_cpu_ms"));
        assertEquals(-1L, number(line, "handler_non_cpu_ms"));
        assertEquals(-1L, number(line, "catalog_update_wall_ms"));
        assertEquals(-1L, number(line, "catalog_update_cpu_ms"));
        assertEquals(-1L, number(line, "catalog_update_max_wall_ms"));
    }

    @Test public void cpuBeyondWallOrRegressingCpuCannotFabricateNonCpuTime() {
        for (long endCpu : new long[]{9L, 30L, -1L}) {
            Clock clock = new Clock();
            List<String> lines = new ArrayList<>();
            AncsControllerWorkDiagnostics trace = new AncsControllerWorkDiagnostics(clock, lines::add);
            clock.at(100L, 10L);
            AncsControllerWorkDiagnostics.Work work = trace.begin(
                    event(AncsControllerDiagnostics.Kind.APP_NAME, 1L, 100L), 1L);
            AncsControllerWorkDiagnostics.Span span = work.stage(MIRROR_NOTIFY);
            clock.at(110L, endCpu);
            span.close(); work.finish(true);
            String line = lines.get(0);
            assertEquals(10L, number(line, "handler_wall_ms"));
            assertEquals(-1L, number(line, "handler_cpu_ms"));
            assertEquals(-1L, number(line, "handler_non_cpu_ms"));
            assertEquals(-1L, number(line, "mirror_notify_cpu_ms"));
        }
    }

    @Test public void failingClocksAreFailOpenAndDoNotProduceAnUnboundedBurst() {
        Clock clock = new Clock(); clock.failWall = clock.failCpu = true;
        List<String> lines = new ArrayList<>();
        AncsControllerWorkDiagnostics trace = new AncsControllerWorkDiagnostics(clock, lines::add);
        for (int i = 0; i < 100; i++) {
            AncsControllerWorkDiagnostics.Work work = trace.begin(
                    event(AncsControllerDiagnostics.Kind.APP_NAME, i, 100L), 1L);
            try (AncsControllerWorkDiagnostics.Span ignored = work.stage(STORE_GET)) {}
            work.finish(true);
        }
        assertEquals(1, lines.size());
        assertEquals(-1L, number(lines.get(0), "handler_wall_ms"));
        clock.failWall = clock.failCpu = false;
        work(trace, clock, 101L, 6_000L, 0L, 1L, 1L, true);
        assertEquals(2, lines.size());
        assertEquals(99L, number(lines.get(1), "suppressed"));
        assertEquals(-1L, number(lines.get(1), "window_max_wall_ms"));
        assertFalse(lines.get(0).contains("private clock error"));
    }

    @Test public void cpuClockFailurePreservesKnownWallDuration() {
        Clock clock = new Clock(); clock.failCpu = true;
        List<String> lines = new ArrayList<>();
        AncsControllerWorkDiagnostics trace = new AncsControllerWorkDiagnostics(clock, lines::add);
        work(trace, clock, 1L, 100L, 20L, 10L, 0L, true);
        assertEquals(20L, number(lines.get(0), "queue_delay_ms"));
        assertEquals(10L, number(lines.get(0), "handler_wall_ms"));
        assertEquals(-1L, number(lines.get(0), "handler_cpu_ms"));
    }

    @Test public void sinkFailureIsFailOpenAndStillRateLimited() {
        Clock clock = new Clock(); int[] calls = {0};
        AncsControllerWorkDiagnostics trace = new AncsControllerWorkDiagnostics(clock, line -> {
            calls[0]++; throw new AssertionError("private sink error");
        });
        for (int i = 0; i < 20; i++) work(trace, clock, i, i * 10L, 0L, 1L, 1L, true);
        assertEquals(1, calls[0]);
        work(trace, clock, 21L, 6_000L, 0L, 1L, 1L, true);
        assertEquals(2, calls[0]);
    }

    @Test public void closeAndFinishAreIdempotentAndUninstrumentedSpanDoesNothing() {
        Clock clock = new Clock();
        List<String> lines = new ArrayList<>();
        AncsControllerWorkDiagnostics trace = new AncsControllerWorkDiagnostics(clock, lines::add);
        AncsControllerWorkDiagnostics.Span noop = AncsControllerWorkDiagnostics.span(null, STORE_GET);
        assertSame(noop, AncsControllerWorkDiagnostics.span(null, MIRROR_NOTIFY));
        noop.close(); noop.close(); assertEquals(0, clock.reads);
        clock.at(100L, 10L);
        AncsControllerWorkDiagnostics.Work work = trace.begin(
                event(AncsControllerDiagnostics.Kind.APP_NAME, 1L, 100L), 1L);
        AncsControllerWorkDiagnostics.Span span = AncsControllerWorkDiagnostics.span(work, STORE_GET);
        clock.at(110L, 11L); span.close(); int closedReads = clock.reads;
        span.close(); assertEquals(closedReads, clock.reads);
        work.finish(true); int finishedReads = clock.reads;
        work.finish(false); work.stage(STORE_GET).close(); span.close();
        assertEquals(finishedReads, clock.reads);
        assertEquals(1, lines.size());
        assertEquals(1L, number(lines.get(0), "store_get_count"));
        assertEquals(10L, number(lines.get(0), "store_get_wall_ms"));
    }

    @Test public void unfinishedStageIsUnknownAndLateCloseCannotRewriteSummary() {
        Clock clock = new Clock();
        List<String> lines = new ArrayList<>();
        AncsControllerWorkDiagnostics trace = new AncsControllerWorkDiagnostics(clock, lines::add);
        clock.at(100L, 10L);
        AncsControllerWorkDiagnostics.Work work = trace.begin(
                event(AncsControllerDiagnostics.Kind.APP_NAME, 1L, 100L), 1L);
        AncsControllerWorkDiagnostics.Span span = work.stage(STORE_GET);
        clock.at(110L, 11L); work.finish(false);
        assertEquals(1L, number(lines.get(0), "store_get_count"));
        assertEquals(-1L, number(lines.get(0), "store_get_wall_ms"));
        assertEquals(-1L, number(lines.get(0), "store_get_max_cpu_ms"));
        int reads = clock.reads; span.close(); assertEquals(reads, clock.reads);
        assertEquals(1, lines.size());
    }

    @Test public void diagnosticFailureCannotReplaceTheCallersException() {
        Clock clock = new Clock(); List<String> lines = new ArrayList<>();
        AncsControllerWorkDiagnostics trace = new AncsControllerWorkDiagnostics(clock, line -> {
            lines.add(line); throw new IllegalStateException("sink failed");
        });
        AncsControllerWorkDiagnostics.Work work = trace.begin(
                event(AncsControllerDiagnostics.Kind.APP_NAME, 1L, 0L), 1L);
        RuntimeException original = new IllegalArgumentException("original action failure");
        try {
            boolean completed = false;
            try {
                try (AncsControllerWorkDiagnostics.Span ignored = work.stage(MIRROR_NOTIFY)) {
                    clock.failWall = clock.failCpu = true;
                    throw original;
                }
            } finally {
                work.finish(completed);
            }
        } catch (RuntimeException seen) {
            assertSame(original, seen);
            assertEquals(1, lines.size());
            assertTrue(lines.get(0).contains("completed=false, bucket=failure"));
            assertFalse(lines.get(0).contains("original action failure"));
        }
    }

    @Test public void stageStorageAndSummaryStayBoundedThroughLargeBurst() {
        Clock clock = new Clock(); List<String> lines = new ArrayList<>();
        AncsControllerWorkDiagnostics trace = new AncsControllerWorkDiagnostics(clock, lines::add);
        AncsControllerWorkDiagnostics.Work work = trace.begin(null, Long.MAX_VALUE);
        for (int i = 0; i < 10_000; i++) {
            for (AncsControllerWorkDiagnostics.Stage stage : AncsControllerWorkDiagnostics.Stage.values()) {
                work.stage(stage).close();
            }
        }
        work.finish(true);
        assertEquals(1, lines.size());
        String line = lines.get(0);
        assertTrue(line.contains("stage_format=count/wall/cpu/maxwall/maxcpu"));
        // Replace every integer by the widest possible nonnegative counter/time, including
        // unreachable-in-practice burst counts. This bounds the emitted line at its public range.
        String widest = line.replaceAll("(?<=[=:/])-?\\d+", Long.toString(Long.MAX_VALUE));
        assertTrue("Worst-case diagnostic length=" + widest.length(), widest.length() <= 1800);
        assertTrue(line.contains("event=UNKNOWN"));
        assertEquals(10_000L, number(line, "mirror_notify_count"));
        assertEquals(0L, number(line, "mirror_notify_wall_ms"));
    }

    @Test public void regressingClockDoesNotResetRateLimitWindow() {
        Clock clock = new Clock(); List<String> lines = new ArrayList<>();
        AncsControllerWorkDiagnostics trace = new AncsControllerWorkDiagnostics(clock, lines::add);
        work(trace, clock, 1L, 10_000L, 0L, 1L, 1L, true);
        for (int i = 0; i < 20; i++) work(trace, clock, i + 2L, 100L + i, 0L, 1L, 1L, true);
        assertEquals(1, lines.size());
        work(trace, clock, 22L, 15_000L, 0L, 1L, 1L, true);
        assertEquals(2, lines.size());
        assertEquals(20L, number(lines.get(1), "suppressed"));
    }
}
