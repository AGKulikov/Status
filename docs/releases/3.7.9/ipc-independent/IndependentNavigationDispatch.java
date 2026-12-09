/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.launcher;

import java.util.ArrayDeque;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Independent harness: production NavigationChangeDispatcher is compiled unchanged. */
public final class IndependentNavigationDispatch {
    interface Case { void run() throws Exception; }
    static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    static void await(CountDownLatch latch) {
        try { check(latch.await(4, TimeUnit.SECONDS), "latch deadline"); }
        catch (InterruptedException e) { throw new AssertionError(e); }
    }
    static final class Queued implements Executor {
        final ArrayDeque<Runnable> queue = new ArrayDeque<>();
        int submissions;
        public void execute(Runnable work) { submissions++; queue.add(work); }
        void runNext() { Runnable work = queue.remove(); work.run(); }
    }
    static void blockedBurstAndReconnectState() throws Exception {
        ThreadPoolExecutor pool = (ThreadPoolExecutor) NavigationChangeDispatcher.newWorker();
        try {
            NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(pool, stage -> {});
            CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
            CountDownLatch latestDelivered = new CountDownLatch(1);
            AtomicInteger sends = new AtomicInteger(), currentState = new AtomicInteger(1);
            AtomicInteger observed = new AtomicInteger();
            dispatcher.request(() -> {
                check(!Thread.holdsLock(dispatcher), "transport must not own dispatcher monitor");
                sends.incrementAndGet(); entered.countDown(); await(release);
                observed.set(currentState.get());
            });
            await(entered);
            currentState.set(0); // Synchronous clear belongs to producer, never to the task.
            currentState.set(2); // Reconnect publishes new state while old IPC is blocked.
            CountDownLatch producersDone = new CountDownLatch(12);
            for (int p = 0; p < 12; p++) new Thread(() -> {
                try {
                    for (int i = 0; i < 5000; i++) dispatcher.request(() -> {
                        check(!Thread.holdsLock(dispatcher), "trailing signal monitor");
                        sends.incrementAndGet(); observed.set(currentState.get());
                        latestDelivered.countDown();
                    });
                } finally { producersDone.countDown(); }
            }).start();
            check(producersDone.await(2, TimeUnit.SECONDS), "blocked IPC must not block producers");
            check(sends.get() == 1 && pool.getQueue().size() <= 1, "one blocked call, bounded queue");
            release.countDown(); await(latestDelivered);
            pool.shutdown(); check(pool.awaitTermination(4, TimeUnit.SECONDS), "drain completion");
            check(sends.get() == 2 && observed.get() == 2 && currentState.get() == 2,
                    "60k requests become one current-state trailing signal");
        } finally { pool.shutdownNow(); }
    }
    static void finishRaces() throws Exception {
        ThreadPoolExecutor pool = (ThreadPoolExecutor) NavigationChangeDispatcher.newWorker();
        try {
            NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(pool, stage -> {});
            for (int round = 0; round < 2000; round++) {
                CountDownLatch running = new CountDownLatch(1), last = new CountDownLatch(1);
                dispatcher.request(running::countDown);
                await(running); // Next request can land before or after terminal drain check.
                dispatcher.request(last::countDown);
                await(last);
                check(pool.getQueue().size() <= 1, "terminal-race queue bound");
            }
        } finally { pool.shutdownNow(); }
    }
    static void rejectionRace() throws Exception {
        CountDownLatch submitting = new CountDownLatch(1), reject = new CountDownLatch(1);
        AtomicReference<Runnable> accepted = new AtomicReference<>();
        AtomicInteger submits = new AtomicInteger(), reports = new AtomicInteger(), delivered = new AtomicInteger();
        Executor executor = work -> {
            if (submits.incrementAndGet() == 1) {
                submitting.countDown(); await(reject); throw new RejectedExecutionException();
            }
            check(accepted.compareAndSet(null, work), "at most one retry task");
        };
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(executor, stage -> reports.incrementAndGet());
        Thread first = new Thread(() -> dispatcher.request(() -> delivered.set(1)));
        first.start(); await(submitting);
        dispatcher.request(() -> delivered.set(2));
        reject.countDown(); first.join(4000);
        check(!first.isAlive() && accepted.get() != null, "racing second request receives bounded submission retry");
        accepted.get().run();
        check(delivered.get() == 2 && submits.get() == 2 && reports.get() == 1, "latest signal survives rejected submission");
    }
    static void runtimeFailuresAndRecovery() {
        Queued queue = new Queued();
        AtomicInteger attempts = new AtomicInteger(), reports = new AtomicInteger(), delivered = new AtomicInteger();
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(queue, stage -> {
            reports.incrementAndGet(); throw new IllegalArgumentException("diagnostic fixture");
        });
        dispatcher.request(() -> { attempts.incrementAndGet(); throw new IllegalStateException("transport fixture"); });
        queue.runNext();
        check(attempts.get() == 2 && queue.queue.isEmpty() && reports.get() == 1, "persistent failure is bounded and reported once");
        dispatcher.request(delivered::incrementAndGet); queue.runNext();
        check(delivered.get() == 1, "new signal recovers after failed transport and diagnostics");
    }
    static void fatalTransportExit() {
        Queued queue = new Queued(); AtomicInteger delivered = new AtomicInteger();
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(queue, stage -> {});
        dispatcher.request(() -> { throw new AssertionError("unexpected transport exit"); });
        try { queue.runNext(); } catch (AssertionError expected) { }
        dispatcher.request(delivered::incrementAndGet);
        check(!queue.queue.isEmpty(), "unexpected worker exit must release active claim for next request");
        queue.runNext(); check(delivered.get() == 1, "recovery after unexpected transport exit");
    }
    static void fatalDiagnosticExit() {
        Queued queue = new Queued(); AtomicInteger delivered = new AtomicInteger();
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(queue, stage -> {
            throw new AssertionError("unexpected diagnostics exit");
        });
        dispatcher.request(() -> { throw new IllegalStateException("transport fixture"); });
        try { queue.runNext(); } catch (AssertionError expected) { }
        dispatcher.request(delivered::incrementAndGet);
        check(!queue.queue.isEmpty(), "diagnostic failure must not strand active claim");
        queue.runNext(); check(delivered.get() == 1, "recovery after unexpected diagnostic exit");
    }
    static void shutdownRejectsWithoutCallerRun() {
        ThreadPoolExecutor pool = (ThreadPoolExecutor) NavigationChangeDispatcher.newWorker();
        pool.shutdown(); AtomicInteger delivered = new AtomicInteger(), reported = new AtomicInteger();
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(pool, stage -> reported.incrementAndGet());
        for (int i = 0; i < 10000; i++) dispatcher.request(delivered::incrementAndGet);
        check(delivered.get() == 0 && reported.get() == 1 && pool.getQueue().isEmpty(),
                "shutdown rejects safely, never caller-runs or emergency worker");
    }
    static void fatalSchedulingExit() {
        Queued queue = new Queued(); AtomicInteger submits = new AtomicInteger(), delivered = new AtomicInteger();
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(work -> {
            if (submits.incrementAndGet() == 1) throw new AssertionError("unexpected executor exit");
            queue.execute(work);
        }, stage -> {});
        try { dispatcher.request(() -> {}); } catch (AssertionError expected) { }
        dispatcher.request(delivered::incrementAndGet);
        check(!queue.queue.isEmpty(), "executor Error must release its claim");
        queue.runNext(); check(delivered.get() == 1, "recovery after executor Error");
    }
    static void fatalRejectedRetryDiagnostic() throws Exception {
        CountDownLatch submitting = new CountDownLatch(1), reject = new CountDownLatch(1);
        Queued queue = new Queued(); AtomicInteger submits = new AtomicInteger(), delivered = new AtomicInteger();
        NavigationChangeDispatcher dispatcher = new NavigationChangeDispatcher(work -> {
            if (submits.incrementAndGet() == 1) {
                submitting.countDown(); await(reject); throw new RejectedExecutionException();
            }
            queue.execute(work);
        }, stage -> { throw new AssertionError("diagnostic Error after retry claim reserved"); });
        Thread first = new Thread(() -> {
            try { dispatcher.request(() -> delivered.set(1)); } catch (AssertionError expected) { }
        });
        first.start(); await(submitting);
        dispatcher.request(() -> delivered.set(2)); reject.countDown(); first.join(4000);
        check(!first.isAlive(), "rejected caller exited");
        dispatcher.request(() -> delivered.set(3));
        check(!queue.queue.isEmpty(), "diagnostic Error must not strand reserved retry claim");
        queue.runNext(); check(delivered.get() == 3, "newest signal delivered after failed retry diagnostics");
    }
    static int failures;
    static void run(String name, Case test) {
        try { test.run(); System.out.println("PASS " + name); }
        catch (Throwable failure) { failures++; System.out.println("FAIL " + name + ": " + failure); }
    }
    public static void main(String[] args) {
        run("blocked_burst_reconnect", IndependentNavigationDispatch::blockedBurstAndReconnectState);
        run("terminal_drain_races", IndependentNavigationDispatch::finishRaces);
        run("submission_rejection_race", IndependentNavigationDispatch::rejectionRace);
        run("runtime_error_recovery", IndependentNavigationDispatch::runtimeFailuresAndRecovery);
        run("fatal_transport_exit", IndependentNavigationDispatch::fatalTransportExit);
        run("fatal_diagnostic_exit", IndependentNavigationDispatch::fatalDiagnosticExit);
        run("shutdown_no_caller_run", IndependentNavigationDispatch::shutdownRejectsWithoutCallerRun);
        run("fatal_scheduling_exit", IndependentNavigationDispatch::fatalSchedulingExit);
        run("fatal_rejected_retry_diagnostic", IndependentNavigationDispatch::fatalRejectedRetryDiagnostic);
        if (failures > 0) throw new AssertionError(failures + " failed independent cases");
    }
}
