/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

/**
 * Passive, bounded controller-work timings. Stages may overlap; they are not a breakdown sum.
 * Compact stage tuples contain count/wall/cpu/max-wall/max-cpu, with milliseconds or -1 unknown.
 */
final class AncsControllerWorkDiagnostics {
    interface Clock {
        long elapsedMillis();
        long cpuMillis();
    }
    interface Sink { void append(String summary); }
    enum Stage {
        NORMALIZE_CACHE, STORE_GET, STORE_LOCK_WAIT, CATALOG_UPDATE,
        MIRROR_BUILD, MIRROR_NOTIFY, SUMMARY, SNAPSHOT
    }

    private static final long REPORT_INTERVAL_MS = 5_000L;
    private static final long SLOW_MS = 250L;
    private static final int KIND_COUNT = AncsControllerDiagnostics.Kind.values().length;
    private static final Stage[] STAGES = Stage.values();
    private static final String[] STAGE_NAMES = {
        "normalize_cache", "store_get", "store_lock_wait", "catalog_update",
        "mirror_build", "mirror_notify", "summary", "snapshot"
    };
    private static final String[] BUCKET_NAMES = {"normal", "slow", "failure"};
    private static final Span NOOP_SPAN = new Span(null, -1, null);
    private final Clock clock;
    private final Sink sink;
    // Fixed enum-keyed windows: external IDs, sessions and payloads never create buckets.
    private final Window[] windows = new Window[(KIND_COUNT + 1) * 3];

    AncsControllerWorkDiagnostics(Clock clock, Sink sink) {
        this.clock = clock;
        this.sink = sink;
        for (int i = 0; i < windows.length; i++) windows[i] = new Window();
    }

    Work begin(AncsControllerDiagnostics.Event event, long listenerSession) {
        return new Work(this, event, listenerSession, stamp());
    }

    /** Ordinary uninstrumented paths neither allocate a span nor read either clock. */
    static Span span(Work work, Stage stage) {
        return work == null ? NOOP_SPAN : work.stage(stage);
    }

    static final class Work {
        private final AncsControllerWorkDiagnostics owner;
        private final AncsControllerDiagnostics.Event event;
        private final long listenerSession;
        private final Stamp started;
        private final long queueMillis;
        private final long[] counts = new long[STAGES.length];
        private final long[] open = new long[STAGES.length];
        private final long[] wall = new long[STAGES.length];
        private final long[] cpu = new long[STAGES.length];
        private final long[] maxWall = new long[STAGES.length];
        private final long[] maxCpu = new long[STAGES.length];
        private boolean finished;

        private Work(AncsControllerWorkDiagnostics owner, AncsControllerDiagnostics.Event event,
                     long listenerSession, Stamp started) {
            this.owner = owner;
            this.event = event;
            this.listenerSession = listenerSession;
            this.started = started;
            queueMillis = duration(event == null ? -1L : event.receivedAt, started.wall);
        }

        synchronized Span stage(Stage stage) {
            if (finished || stage == null) return NOOP_SPAN;
            int index = stage.ordinal();
            counts[index] = add(counts[index], 1L);
            open[index] = add(open[index], 1L);
            return new Span(this, index, owner.stamp());
        }

        private synchronized void closeStage(int index, Stamp start) {
            if (finished) return;
            Stamp end = owner.stamp();
            long wallMillis = duration(start.wall, end.wall);
            long cpuMillis = cpuDuration(start, end, wallMillis);
            open[index]--;
            wall[index] = addMetric(wall[index], wallMillis);
            cpu[index] = addMetric(cpu[index], cpuMillis);
            maxWall[index] = maxMetric(maxWall[index], wallMillis);
            maxCpu[index] = maxMetric(maxCpu[index], cpuMillis);
        }

        void finish(boolean completed) {
            Stamp ended;
            synchronized (this) {
                if (finished) return;
                finished = true;
                ended = owner.stamp();
                // An unclosed span is unknown, not a fabricated zero-duration operation.
                for (int i = 0; i < open.length; i++) {
                    if (open[i] != 0L) wall[i] = cpu[i] = maxWall[i] = maxCpu[i] = -1L;
                }
            }
            try {
                owner.report(this, ended, completed);
            } catch (Throwable diagnosticFailure) {
                diagnosticFailure();
            }
        }
    }

    static final class Span implements AutoCloseable {
        private final Work work;
        private final int index;
        private final Stamp started;
        private boolean closed;

        private Span(Work work, int index, Stamp started) {
            this.work = work;
            this.index = index;
            this.started = started;
        }

        @Override public synchronized void close() {
            if (work == null || closed) return;
            closed = true;
            work.closeStage(index, started);
        }
    }

    private static final class Stamp {
        final long wall, cpu, thread;
        Stamp(long wall, long cpu) {
            this.wall = wall; this.cpu = cpu;
            thread = Thread.currentThread().getId();
        }
    }

    private Stamp stamp() { return new Stamp(readClock(false), readClock(true)); }

    private long readClock(boolean cpu) {
        try {
            long value = clock == null ? -1L : cpu ? clock.cpuMillis() : clock.elapsedMillis();
            return value < 0L ? -1L : value;
        } catch (Throwable diagnosticFailure) {
            diagnosticFailure();
            return -1L;
        }
    }

    private static long duration(long start, long end) {
        return start < 0L || end < start ? -1L : end - start;
    }

    private static long cpuDuration(Stamp start, Stamp end, long wallMillis) {
        long result = duration(start.cpu, end.cpu);
        return wallMillis < 0L || start.thread != end.thread || result > wallMillis ? -1L : result;
    }

    private static long add(long left, long right) {
        return Long.MAX_VALUE - left < right ? Long.MAX_VALUE : left + right;
    }

    private static long addMetric(long left, long right) {
        return left < 0L || right < 0L ? -1L : add(left, right);
    }

    private static long maxMetric(long left, long right) {
        return left < 0L || right < 0L ? -1L : Math.max(left, right);
    }

    private static void diagnosticFailure() { AncsControllerDiagnostics.sinkFailure(); }

    private static final class Window {
        boolean reported;
        long lastAt = -1L, suppressed, maxWall, maxCpu, maxQueue;
    }

    private synchronized long[] takeWindow(int index, long now, long wall, long cpu, long queue) {
        Window window = windows[index];
        window.maxWall = maxMetric(window.maxWall, wall);
        window.maxCpu = maxMetric(window.maxCpu, cpu);
        window.maxQueue = maxMetric(window.maxQueue, queue);
        boolean due = !window.reported || (now >= 0L
                && (window.lastAt < 0L || now >= window.lastAt
                && now - window.lastAt >= REPORT_INTERVAL_MS));
        if (!due) {
            window.suppressed = add(window.suppressed, 1L);
            return null;
        }
        long[] result = {window.suppressed, window.maxWall, window.maxCpu, window.maxQueue};
        window.reported = true;
        window.lastAt = now;
        window.suppressed = window.maxWall = window.maxCpu = window.maxQueue = 0L;
        return result;
    }

    private void report(Work work, Stamp end, boolean completed) {
        long wallMillis = duration(work.started.wall, end.wall);
        long cpuMillis = cpuDuration(work.started, end, wallMillis);
        long nonCpuMillis = cpuMillis < 0L ? -1L : wallMillis - cpuMillis;
        int bucket = !completed ? 2 : wallMillis >= SLOW_MS || work.queueMillis >= SLOW_MS ? 1 : 0;
        AncsControllerDiagnostics.Event event = work.event;
        AncsControllerDiagnostics.Kind kind = event == null ? null : event.kind;
        int kindIndex = kind == null ? KIND_COUNT : kind.ordinal();
        long[] window = takeWindow(kindIndex * 3 + bucket, end.wall,
                wallMillis, cpuMillis, work.queueMillis);
        if (window == null) return;
        StringBuilder text = new StringBuilder(2048);
        text.append("event=").append(kind == null ? "UNKNOWN" : kind.name())
                .append(", callback_id=").append(event == null ? -1L : event.sequence)
                .append(", listener_session=").append(work.listenerSession)
                .append(", received_elapsed_ms=").append(event == null || event.receivedAt < 0L ? -1L : event.receivedAt)
                .append(", handler_started_ms=").append(work.started.wall)
                .append(", handler_finished_ms=").append(wallMillis < 0L ? -1L : end.wall)
                .append(", queue_delay_ms=").append(work.queueMillis)
                .append(", handler_wall_ms=").append(wallMillis)
                .append(", handler_cpu_ms=").append(cpuMillis)
                .append(", handler_non_cpu_ms=").append(nonCpuMillis)
                .append(", completed=").append(completed)
                .append(", bucket=").append(BUCKET_NAMES[bucket])
                .append(", suppressed=").append(window[0])
                .append(", window_max_wall_ms=").append(window[1])
                .append(", window_max_cpu_ms=").append(window[2])
                .append(", window_max_queue_ms=").append(window[3])
                .append(", stage_format=count/wall/cpu/maxwall/maxcpu, stages=");
        for (int i = 0; i < STAGES.length; i++) {
            if (i != 0) text.append('|');
            text.append(STAGE_NAMES[i]).append(':').append(work.counts[i])
                    .append('/').append(work.wall[i]).append('/').append(work.cpu[i])
                    .append('/').append(work.maxWall[i]).append('/').append(work.maxCpu[i]);
        }
        if (sink != null) sink.append(text.toString());
    }
}
