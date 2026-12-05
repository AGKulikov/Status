/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** Local KDF scheduling only. No credentials, sockets, persistent state or extra workers. */
final class SprutAuthWork {
    interface Priority {
        int get();
        void set(int value);
    }

    private SprutAuthWork() { }

    static void derive(Runnable work, Priority priority, boolean controllerWorker,
                       Consumer<String> diagnostics) {
        int before = Integer.MIN_VALUE;
        boolean attempted = false;
        String adjustment = "not_controller_worker";
        try {
            if (controllerWorker) {
                try {
                    before = priority.get();
                    // Android's explicit background priority is 10; never request elevated,
                    // realtime or maximum priority, or overwrite another caller's policy.
                    if (before == 10) {
                        attempted = true;
                        priority.set(0);
                        adjustment = "normal_for_derivation";
                    } else adjustment = "already_other_priority";
                } catch (RuntimeException | LinkageError unavailable) {
                    adjustment = "priority_unavailable";
                }
            }
            record(diagnostics, "phase=begin, priority_before=" + value(before)
                    + ", priority_now=" + current(priority, controllerWorker)
                    + ", adjustment=" + adjustment);
            work.run();
        } finally {
            String restoration = "unchanged";
            if (attempted) {
                try { priority.set(before); restoration = "restored"; }
                catch (RuntimeException | LinkageError unavailable) { restoration = "unavailable"; }
            }
            record(diagnostics, "phase=end, priority_now=" + current(priority, controllerWorker)
                    + ", restoration=" + restoration);
        }
    }

    static String timing(long wallMs, long cpuMs) {
        return "wall_ms=" + Math.max(0L, wallMs) + ", thread_cpu_ms=" + cpuMs
                + ", non_cpu_ms=" + (cpuMs < 0L ? -1L : Math.max(0L, wallMs - cpuMs))
                + ", non_cpu_cause=unknown";
    }

    static long cpu(LongSupplier clock) {
        try { return clock.getAsLong(); }
        catch (Throwable unavailable) { return -1L; }
    }

    static long cpuMillis(LongSupplier clock, long started) {
        long ended = cpu(clock);
        return started < 0L || ended < started ? -1L : (ended - started) / 1_000_000L;
    }

    private static String current(Priority priority, boolean allowed) {
        if (!allowed) return "unknown";
        try { return Integer.toString(priority.get()); }
        catch (RuntimeException | LinkageError unavailable) { return "unknown"; }
    }

    private static String value(int priority) {
        return priority == Integer.MIN_VALUE ? "unknown" : Integer.toString(priority);
    }

    private static void record(Consumer<String> sink, String metadata) {
        try { sink.accept(metadata); }
        catch (Throwable ignored) { /* Diagnostics cannot change authentication. */ }
    }
}
