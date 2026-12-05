/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.json.JSONObject;
import org.junit.Test;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class SprutAuthWorkTest {
    private static final class Priority implements SprutAuthWork.Priority {
        int value = 10;
        final List<Integer> writes = new ArrayList<>();
        public int get() { return value; }
        public void set(int next) { writes.add(next); value = next; }
    }

    @Test public void backgroundDerivationUsesNormalThenRestoresTheWorker() {
        Priority priority = new Priority();
        List<String> metadata = new ArrayList<>();
        SprutAuthWork.derive(() -> assertEquals(0, priority.value), priority, true, metadata::add);
        assertEquals(List.of(0, 10), priority.writes);
        assertEquals(10, priority.value);
        assertTrue(metadata.get(0).contains("adjustment=normal_for_derivation"));
        assertTrue(metadata.get(1).contains("restoration=restored"));
    }

    @Test public void failureAndDiagnosticErrorCannotSkipPriorityRestoration() {
        Priority priority = new Priority();
        AssertionError failure = new AssertionError("crypto failure");
        assertSame(failure, assertThrows(AssertionError.class, () -> SprutAuthWork.derive(
                () -> { throw failure; }, priority, true,
                ignored -> { throw new AssertionError("sink failure"); })));
        assertEquals(List.of(0, 10), priority.writes);
        assertEquals(10, priority.value);
    }

    @Test public void neverChangesOtherPriorityOrNonControllerThread() {
        for (int value : new int[]{-8, 0, 5, 19}) {
            Priority priority = new Priority();
            priority.value = value;
            SprutAuthWork.derive(() -> assertEquals(value, priority.value), priority, true, ignored -> {});
            assertTrue(priority.writes.isEmpty());
        }
        Priority priority = new Priority();
        SprutAuthWork.derive(() -> assertEquals(10, priority.value), priority, false, ignored -> {});
        assertTrue(priority.writes.isEmpty());
    }

    @Test public void unavailablePriorityStillComputesAndReportsUnknown() {
        AtomicInteger calls = new AtomicInteger();
        List<String> metadata = new ArrayList<>();
        SprutAuthWork.derive(calls::incrementAndGet, new SprutAuthWork.Priority() {
            public int get() { throw new SecurityException(); }
            public void set(int ignored) { fail(); }
        }, true, metadata::add);
        assertEquals(1, calls.get());
        assertTrue(metadata.get(0).contains("priority_before=unknown"));
        assertTrue(metadata.get(0).contains("adjustment=priority_unavailable"));
    }

    @Test public void deniedPriorityChangeAttemptsRestorationAndKeepsResult() {
        List<Integer> writes = new ArrayList<>();
        AtomicInteger calls = new AtomicInteger();
        SprutAuthWork.derive(calls::incrementAndGet, new SprutAuthWork.Priority() {
            public int get() { return 10; }
            public void set(int value) { writes.add(value); throw new SecurityException(); }
        }, true, ignored -> {});
        assertEquals(1, calls.get());
        assertEquals(List.of(0, 10), writes);
    }

    @Test public void cancellationRetainsPriorityUntilActualWorkerReturnsThenRestores() throws Exception {
        Priority priority = new Priority();
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        java.util.concurrent.ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            java.util.concurrent.Future<?> task = worker.submit(() -> SprutAuthWork.derive(() -> {
                entered.countDown();
                try { release.await(3, TimeUnit.SECONDS); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            }, priority, true, ignored -> {}));
            assertTrue(entered.await(3, TimeUnit.SECONDS));
            assertTrue(task.cancel(false)); // Same as uncancellable in-flight Argon2: no cross-thread restore.
            assertEquals(0, priority.value);
            release.countDown();
            worker.submit(() -> assertEquals(10, priority.value)).get(3, TimeUnit.SECONDS);
            assertEquals(List.of(0, 10), priority.writes);
        } finally { release.countDown(); worker.shutdownNow(); }
    }

    @Test public void exactProofAndCacheLifetimeStayUnchangedAndCacheSkipsPriorityScope() throws Exception {
        JSONObject data = challenge();
        Priority priority = new Priority();
        AtomicInteger derivations = new AtomicInteger();
        java.util.function.Consumer<Runnable> scope = work -> {
            derivations.incrementAndGet();
            SprutAuthWork.derive(work, priority, true, ignored -> {});
        };
        try (SprutCloudChallenge dialogue = new SprutCloudChallenge("fixture")) {
            for (int i = 0; i < 2; i++) {
                assertEquals(SprutCloudChallenge.answer("fixture", data.toString()),
                        dialogue.sign(data.toString(), System::nanoTime, () -> -1L, null, scope));
                data.put("challenge", "AgIDBAUGBwg=");
            }
            assertEquals(1, derivations.get());
            assertEquals(List.of(0, 10), priority.writes);
            data.put("kdfParams", "m=64,t=2,p=1");
            dialogue.sign(data.toString(), System::nanoTime, () -> -1L, null, scope);
            assertEquals(2, derivations.get());
        }
    }

    @Test public void closedDialogueRejectsKeyAfterDerivationAndRestoresPriority() throws Exception {
        Priority priority = new Priority();
        try (SprutCloudChallenge dialogue = new SprutCloudChallenge("fixture")) {
            assertThrows(IOException.class, () -> dialogue.sign(challenge().toString(), System::nanoTime,
                    () -> -1L, null, work -> SprutAuthWork.derive(() -> {
                        work.run();
                        dialogue.close();
                    }, priority, true, ignored -> {})));
            assertEquals(10, priority.value);
            assertThrows(IOException.class, () -> dialogue.sign(challenge().toString()));
        }
    }

    @Test public void nonCpuRemainderIsUnknownCauseAndUnavailableClockIsNeverZeroCpu() {
        assertEquals("wall_ms=5301, thread_cpu_ms=1043, non_cpu_ms=4258, non_cpu_cause=unknown",
                SprutAuthWork.timing(5301, 1043));
        assertTrue(SprutAuthWork.timing(5, -1).contains("non_cpu_ms=-1"));
        assertTrue(SprutAuthWork.timing(5, 6).contains("non_cpu_ms=0"));
        assertEquals(-1, SprutAuthWork.cpu(() -> { throw new AssertionError(); }));
        assertEquals(-1, SprutAuthWork.cpuMillis(() -> 0L, 1L));
        assertEquals(-1, SprutAuthWork.cpuMillis(() -> 100L, -1L));
    }

    @Test public void monitorReportsOnlyAcquisitionWaitOutsideTheDialogueMonitor() throws Exception {
        List<String> waits = new ArrayList<>();
        java.util.concurrent.atomic.AtomicLong clock = new java.util.concurrent.atomic.AtomicLong();
        try (SprutCloudChallenge dialogue = new SprutCloudChallenge("fixture")) {
            SprutCloudChallenge.TimingObserver observer = new SprutCloudChallenge.TimingObserver() {
                public void onTiming(String phase, long ms, boolean hit) { }
                public void onMonitorWait(String phase, long ms) {
                    assertFalse(Thread.holdsLock(dialogue));
                    waits.add(phase + ":" + ms);
                }
            };
            dialogue.sign(challenge().toString(), () -> clock.addAndGet(2_000_000L), () -> -1L, observer);
            dialogue.sign(challenge().toString(), () -> clock.addAndGet(2_000_000L), () -> -1L, observer);
            assertEquals(List.of("key_lookup:2", "key_publish:2", "key_lookup:2"), waits);
        }
    }

    private static JSONObject challenge() throws Exception {
        return new JSONObject().put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", "AQIDBAUGBwg=").put("kdfParams", "m=32,t=2,p=1");
    }
}
