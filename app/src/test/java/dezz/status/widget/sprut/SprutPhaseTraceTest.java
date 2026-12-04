/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.Assert.*;

public final class SprutPhaseTraceTest {
    @Test public void asyncCacheTimingDoesNotChangeSnapshotCompletionTiming() {
        AtomicLong clock = new AtomicLong(100L);
        List<String> records = new ArrayList<>();
        SprutPhaseTrace snapshot = new SprutPhaseTrace(2, 5, clock::get, records::add);
        snapshot.mark("requested", "");
        clock.set(200L);
        SprutPhaseTrace cache = new SprutPhaseTrace(2, 5, clock::get, records::add, SprutPhaseTrace.Scope.CACHE);
        cache.mark("queued", "persisted=false");
        snapshot.mark("complete", "outcome=online");
        clock.set(1200L);
        cache.mark("finished", "persisted=true");
        assertTrue(records.get(2).contains("scope=snapshot"));
        assertTrue(records.get(2).contains("elapsed_ms=100"));
        assertFalse(records.get(2).contains("persisted=true"));
        assertTrue(records.get(3).startsWith("scope=cache, generation=2, snapshot=5"));
        assertTrue(records.get(3).contains("elapsed_ms=1000"));
    }

    @Test public void separatesNetworkQueueAndProcessingWithOneSnapshotIdentity() {
        AtomicLong clock = new AtomicLong(100L);
        List<String> records = new ArrayList<>();
        SprutPhaseTrace trace = new SprutPhaseTrace(2, 5, clock::get, records::add);
        trace.mark("requested", "");
        clock.addAndGet(1200L);
        trace.mark("responses_ready", "");
        clock.addAndGet(700L);
        trace.mark("worker_started", "");
        clock.addAndGet(300L);
        trace.mark("parsed", "accessories=246");
        assertTrue(records.get(1).contains("elapsed_ms=1200, phase_ms=1200"));
        assertTrue(records.get(2).contains("elapsed_ms=1900, phase_ms=700"));
        assertTrue(records.get(3).contains("elapsed_ms=2200, phase_ms=300"));
        for (String record : records) assertTrue(record.startsWith("scope=snapshot, generation=2, snapshot=5"));
    }

    @Test public void brokenClockAndSinkDoNotBreakSubsequentCompletion() {
        AtomicInteger clockCalls = new AtomicInteger();
        AtomicInteger sinkCalls = new AtomicInteger();
        List<String> records = new ArrayList<>();
        SprutPhaseTrace trace = new SprutPhaseTrace(3, 9, () -> {
            if (clockCalls.getAndIncrement() == 0) throw new IllegalStateException("clock");
            return 12L;
        }, line -> {
            if (sinkCalls.getAndIncrement() == 0) throw new IllegalStateException("sink");
            records.add(line);
        });
        trace.mark("requested", "");
        trace.mark("responses_ready", "");
        trace.mark("complete", "outcome=online");
        assertEquals(1, records.size());
        assertTrue(records.get(0).contains("diagnostic_failures=2"));
        assertTrue(records.get(0).contains("outcome=online"));
    }

    @Test public void diagnosticErrorsCannotFailTheSnapshotCompletionChain() {
        AtomicInteger clockCalls = new AtomicInteger();
        AtomicInteger sinkCalls = new AtomicInteger();
        List<String> records = new ArrayList<>();
        SprutPhaseTrace trace = new SprutPhaseTrace(3, 9, () -> {
            if (clockCalls.getAndIncrement() == 0) throw new AssertionError("clock");
            return 12L;
        }, line -> {
            if (sinkCalls.getAndIncrement() == 0) throw new LinkageError("sink");
            records.add(line);
        });
        String result = java.util.concurrent.CompletableFuture.completedFuture("catalog")
                .thenApply(value -> { trace.mark("requested", ""); return value; })
                .thenApply(value -> { trace.mark("responses_ready", ""); return value; })
                .thenApply(value -> { trace.mark("complete", "outcome=online"); return value; })
                .join();
        assertEquals("catalog", result);
        assertEquals(1, records.size());
        assertTrue(records.get(0).contains("diagnostic_failures=2"));
        assertTrue(records.get(0).contains("outcome=online"));
    }
}
