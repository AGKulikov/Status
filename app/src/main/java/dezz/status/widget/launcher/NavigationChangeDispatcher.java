/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.launcher;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * A payload-free invalidation, not a queue of navigation snapshots or clear commands.
 * The repository changes RAM synchronously; receivers always read its current state.
 * One drain and one replaceable trailing signal bound both retained work and Binder calls.
 */
final class NavigationChangeDispatcher {
    interface FailureSink { void failed(String stage); }

    private final Executor executor;
    private final FailureSink failures;
    private Runnable pending;
    private Claim active;
    private long revision;
    private boolean failureReported;

    private static final class Claim {
        final long revision;
        Claim(long revision) { this.revision = revision; }
    }

    NavigationChangeDispatcher(Executor executor, FailureSink failures) {
        this.executor = executor;
        this.failures = failures;
    }

    /** Process lifetime, deliberately independent of endpoint/activity destruction. */
    static Executor newWorker() {
        ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 30L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(1), work -> {
                    Thread thread = new Thread(work, "natro-navigation-invalidation");
                    thread.setDaemon(true);
                    return thread;
                }, new ThreadPoolExecutor.AbortPolicy());
        worker.allowCoreThreadTimeOut(true);
        return worker;
    }

    void request(Runnable signal) {
        Claim claim;
        synchronized (this) {
            pending = signal;
            revision++;
            if (active != null) return;
            active = claim = new Claim(revision);
        }
        submit(claim, true);
    }

    private void submit(Claim claim, boolean allowConcurrentRetry) {
        try {
            executor.execute(() -> drain(claim));
        } catch (RuntimeException rejected) {
            Claim retry = null;
            synchronized (this) {
                if (active != claim) return;
                active = null;
                // A request racing the failed submission already saw an active drain. Give
                // that one newer request a bounded chance rather than requiring a third event.
                if (allowConcurrentRetry && pending != null && revision != claim.revision) {
                    active = retry = new Claim(revision);
                }
            }
            try {
                reportFailure("schedule_rejected");
            } finally {
                if (retry != null) submit(retry, false);
            }
            // Unavailable executor: retain the latest signal for the next request. Never run
            // Binder on the caller, silently discard it, or create an emergency worker.
        } catch (Error fatal) {
            synchronized (this) {
                if (active == claim) active = null;
            }
            throw fatal;
        }
    }

    private void drain(Claim claim) {
        int failedSends = 0;
        Runnable inFlight = null;
        try {
            for (;;) {
                synchronized (this) {
                    if (active != claim) return;
                    inFlight = pending;
                    pending = null;
                    if (inFlight == null) {
                        active = null;
                        return;
                    }
                }
                try {
                    inFlight.run(); // No dispatcher/repository monitor around the blocking IPC.
                    inFlight = null;
                    synchronized (this) { failureReported = false; }
                } catch (RuntimeException failed) {
                    boolean stop = ++failedSends >= 2;
                    synchronized (this) {
                        if (active != claim) return;
                        if (pending == null) pending = inFlight;
                        inFlight = null;
                        // Preserve any newer signal. One immediate retry, then retain dirty
                        // state until another request; a system failure cannot busy-loop.
                        if (stop) active = null;
                    }
                    reportFailure("send_failed");
                    if (stop) return;
                }
            }
        } finally {
            // Fatal VM/linkage/callback errors still propagate, but cannot permanently leave
            // a dead drain claim. A later request may retry the retained current-state signal.
            synchronized (this) {
                if (active == claim) {
                    if (pending == null) pending = inFlight;
                    active = null;
                }
            }
        }
    }

    private void reportFailure(String stage) {
        synchronized (this) {
            if (failureReported) return;
            failureReported = true;
        }
        try { failures.failed(stage); }
        catch (RuntimeException ignored) { /* Diagnostics cannot strand the invalidation. */ }
    }
}
