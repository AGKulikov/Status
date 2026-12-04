/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** One finite snapshot's metadata only; no retained catalog or network/credential values. */
final class SprutPhaseTrace {
    enum Scope { SNAPSHOT, CACHE }
    private final Scope scope;
    private final long generation;
    private final long snapshot;
    private final LongSupplier clock;
    private final Consumer<String> sink;
    private long started = -1L;
    private long previous = -1L;
    private int failures;

    SprutPhaseTrace(long generation, long snapshot, LongSupplier clock, Consumer<String> sink) {
        this(generation, snapshot, clock, sink, Scope.SNAPSHOT);
    }

    SprutPhaseTrace(long generation, long snapshot, LongSupplier clock, Consumer<String> sink, Scope scope) {
        this.scope = scope;
        this.generation = generation;
        this.snapshot = snapshot;
        this.clock = clock;
        this.sink = sink;
    }

    /** Stage/metadata are local constants and counts, never raw server strings. */
    synchronized void mark(String stage, String metadata) {
        try {
            long now = clock.getAsLong();
            if (started < 0L) started = now;
            long phase = previous < 0L ? 0L : Math.max(0L, now - previous);
            previous = now;
            sink.accept("scope=" + (scope == Scope.CACHE ? "cache" : "snapshot") + ", generation=" + generation + ", snapshot=" + snapshot
                    + ", stage=" + stage + ", elapsed_ms=" + Math.max(0L, now - started)
                    + ", phase_ms=" + phase + ", diagnostic_failures=" + failures
                    + (metadata.isEmpty() ? "" : ", " + metadata));
        } catch (Throwable ignored) {
            failures++; // A clock/sink failure must not alter snapshot authority or completion.
        }
    }
}
