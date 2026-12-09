/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.launcher;

import org.junit.Test;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class NavigationChangeDispatcherTest {
    private static final class ManualExecutor implements Executor {
        final ArrayDeque<Runnable> tasks = new ArrayDeque<>();
        int submissions;
        @Override public void execute(Runnable task) { submissions++; tasks.add(task); }
        void runNext() { tasks.remove().run(); }
    }

    @Test public void burstRetainsOnlyLatestPendingSignal() {
        ManualExecutor worker = new ManualExecutor();
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(worker, stage -> fail(stage));
        AtomicInteger delivered = new AtomicInteger(-1);
        for (int i = 0; i < 10000; i++) {
            final int value = i;
            dispatcher.request(() -> delivered.set(value));
        }
        assertEquals(1, worker.submissions);
        assertEquals(1, worker.tasks.size());
        assertEquals(-1, delivered.get());
        worker.runNext();
        assertEquals(9999, delivered.get());
        assertTrue(worker.tasks.isEmpty());
    }

    @Test public void reentrantRequestsProduceLatestTrailingSignalOutsideMonitor() {
        ManualExecutor worker = new ManualExecutor();
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(worker, stage -> fail(stage));
        List<String> delivered = new ArrayList<>();
        dispatcher.request(() -> {
            assertFalse(Thread.holdsLock(dispatcher));
            delivered.add("first");
            dispatcher.request(() -> delivered.add("obsolete"));
            dispatcher.request(() -> delivered.add("latest"));
        });
        worker.runNext();
        assertEquals(Arrays.asList("first", "latest"), delivered);
        assertEquals(1, worker.submissions);
    }

    @Test public void requestsRacingDrainExitNeverLoseWakeup() throws Exception {
        ThreadPoolExecutor worker = (ThreadPoolExecutor) NavigationChangeDispatcher.newWorker();
        try {
            NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(worker, stage -> fail(stage));
            for (int i = 0; i < 1000; i++) {
                CountDownLatch entered = new CountDownLatch(1), trailing = new CountDownLatch(1);
                dispatcher.request(entered::countDown);
                assertTrue(entered.await(3, TimeUnit.SECONDS));
                dispatcher.request(trailing::countDown);
                assertTrue(trailing.await(3, TimeUnit.SECONDS));
            }
        } finally {
            worker.shutdownNow();
            assertTrue(worker.awaitTermination(3, TimeUnit.SECONDS));
            assertEquals(1, worker.getMaximumPoolSize());
            assertEquals(1, worker.getQueue().remainingCapacity());
        }
    }

    @Test public void rejectedSubmissionNeverRunsCallerAndNextRequestRecovers() {
        ManualExecutor accepted = new ManualExecutor();
        AtomicInteger attempts = new AtomicInteger(), reports = new AtomicInteger(), calls = new AtomicInteger();
        Executor worker = task -> {
            if (attempts.getAndIncrement() == 0) throw new RejectedExecutionException();
            accepted.execute(task);
        };
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(worker, stage -> reports.incrementAndGet());
        dispatcher.request(() -> calls.addAndGet(100));
        assertEquals(0, calls.get());
        dispatcher.request(calls::incrementAndGet);
        assertEquals(0, calls.get());
        accepted.runNext();
        assertEquals(1, calls.get());
        assertEquals(1, reports.get());
    }

    @Test public void requestRacingRejectionGetsOneRetryWithoutThirdEvent() {
        ManualExecutor accepted = new ManualExecutor();
        AtomicInteger attempts = new AtomicInteger(), calls = new AtomicInteger();
        NavigationChangeDispatcher[] holder = new NavigationChangeDispatcher[1];
        Executor worker = task -> {
            if (attempts.getAndIncrement() == 0) {
                holder[0].request(calls::incrementAndGet);
                throw new RejectedExecutionException();
            }
            accepted.execute(task);
        };
        holder[0] = new NavigationChangeDispatcher(worker, stage -> {});
        holder[0].request(() -> calls.addAndGet(100));
        assertEquals(2, attempts.get());
        assertEquals(0, calls.get());
        accepted.runNext();
        assertEquals(1, calls.get());
    }

    @Test public void permanentlyRejectedRacingRequestsCannotRecursivelySpin() {
        AtomicInteger attempts = new AtomicInteger(), calls = new AtomicInteger(), reports = new AtomicInteger();
        NavigationChangeDispatcher[] holder = new NavigationChangeDispatcher[1];
        Executor unavailable = task -> {
            attempts.incrementAndGet();
            holder[0].request(calls::incrementAndGet);
            throw new RejectedExecutionException();
        };
        holder[0] = new NavigationChangeDispatcher(unavailable, stage -> reports.incrementAndGet());
        holder[0].request(calls::incrementAndGet);
        assertEquals(2, attempts.get());
        assertEquals(0, calls.get());
        assertEquals(1, reports.get());
        holder[0].request(calls::incrementAndGet);
        assertEquals(4, attempts.get());
        assertEquals(0, calls.get());
        assertEquals(1, reports.get());
    }

    @Test public void failedSendPreservesNewerReentrantSignal() {
        ManualExecutor worker = new ManualExecutor();
        List<String> delivered = new ArrayList<>();
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(worker, stage -> {});
        dispatcher.request(() -> {
            delivered.add("failed");
            dispatcher.request(() -> delivered.add("newer"));
            throw new IllegalStateException();
        });
        worker.runNext();
        assertEquals(Arrays.asList("failed", "newer"), delivered);
        assertTrue(worker.tasks.isEmpty());
    }

    @Test public void persistentSendFailureHasBoundedRetryAndDiagnosticAndCanRecover() {
        ManualExecutor worker = new ManualExecutor();
        AtomicInteger attempts = new AtomicInteger(), reports = new AtomicInteger(), success = new AtomicInteger();
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(worker, stage -> {
            reports.incrementAndGet();
            throw new IllegalStateException("broken diagnostic");
        });
        Runnable bad = () -> { attempts.incrementAndGet(); throw new IllegalStateException(); };
        dispatcher.request(bad);
        worker.runNext();
        assertEquals(2, attempts.get());
        assertEquals(1, reports.get());
        assertTrue(worker.tasks.isEmpty());
        dispatcher.request(success::incrementAndGet);
        worker.runNext();
        assertEquals(1, success.get());
        dispatcher.request(bad);
        worker.runNext();
        assertEquals(4, attempts.get());
        assertEquals(2, reports.get());
    }

    @Test public void diagnosticReentrantRequestDoesNotDeadlockOrGetLost() {
        ManualExecutor worker = new ManualExecutor();
        AtomicInteger success = new AtomicInteger();
        NavigationChangeDispatcher[] holder = new NavigationChangeDispatcher[1];
        holder[0] = new NavigationChangeDispatcher(worker, stage -> {
            assertFalse(Thread.holdsLock(holder[0]));
            holder[0].request(success::incrementAndGet);
        });
        holder[0].request(() -> { throw new IllegalStateException(); });
        worker.runNext();
        assertEquals(1, success.get());
        assertEquals(1, worker.submissions);
    }

    @Test public void fatalSendDoesNotLeaveDeadClaim() {
        ManualExecutor worker = new ManualExecutor();
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(worker, stage -> {});
        AtomicInteger success = new AtomicInteger();
        AssertionError fatal = new AssertionError("fatal transport");
        dispatcher.request(() -> {
            dispatcher.request(() -> success.addAndGet(100));
            throw fatal;
        });
        try { worker.runNext(); fail("Error must propagate"); }
        catch (AssertionError caught) { assertSame(fatal, caught); }
        dispatcher.request(success::incrementAndGet);
        worker.runNext();
        assertEquals(1, success.get());
    }

    @Test public void fatalDiagnosticDoesNotLeaveDeadClaim() {
        ManualExecutor worker = new ManualExecutor();
        AssertionError fatal = new AssertionError("fatal diagnostic");
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(worker, stage -> { throw fatal; });
        AtomicInteger success = new AtomicInteger();
        dispatcher.request(() -> { throw new IllegalStateException(); });
        try { worker.runNext(); fail("Error must propagate"); }
        catch (AssertionError caught) { assertSame(fatal, caught); }
        dispatcher.request(success::incrementAndGet);
        worker.runNext();
        assertEquals(1, success.get());
    }

    @Test public void fatalExecutorDoesNotLeaveDeadClaim() {
        ManualExecutor accepted = new ManualExecutor();
        AtomicInteger attempts = new AtomicInteger(), success = new AtomicInteger();
        AssertionError fatal = new AssertionError("fatal executor");
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(task -> {
            if (attempts.getAndIncrement() == 0) throw fatal;
            accepted.execute(task);
        }, stage -> {});
        try { dispatcher.request(() -> success.addAndGet(100)); fail("Error must propagate"); }
        catch (AssertionError caught) { assertSame(fatal, caught); }
        dispatcher.request(success::incrementAndGet);
        accepted.runNext();
        assertEquals(1, success.get());
    }

    @Test public void fatalDiagnosticDuringRejectionCannotStrandReservedRetry() {
        ManualExecutor accepted = new ManualExecutor();
        AtomicInteger attempts = new AtomicInteger(), success = new AtomicInteger();
        NavigationChangeDispatcher[] holder = new NavigationChangeDispatcher[1];
        AssertionError fatal = new AssertionError("fatal diagnostic");
        holder[0] = new NavigationChangeDispatcher(task -> {
            if (attempts.getAndIncrement() == 0) {
                holder[0].request(success::incrementAndGet);
                throw new RejectedExecutionException();
            }
            accepted.execute(task);
        }, stage -> { throw fatal; });
        try { holder[0].request(() -> success.addAndGet(100)); fail("Error must propagate"); }
        catch (AssertionError caught) { assertSame(fatal, caught); }
        accepted.runNext();
        assertEquals(1, success.get());
    }

    @Test public void shutdownWorkerCannotRunBinderOnCaller() {
        ThreadPoolExecutor worker = (ThreadPoolExecutor) NavigationChangeDispatcher.newWorker();
        worker.shutdown();
        AtomicInteger calls = new AtomicInteger(), reports = new AtomicInteger();
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(worker, stage -> reports.incrementAndGet());
        for (int i = 0; i < 10000; i++) dispatcher.request(calls::incrementAndGet);
        assertEquals(0, calls.get());
        assertEquals(0, worker.getLargestPoolSize());
        assertEquals(1, reports.get());
    }
}
