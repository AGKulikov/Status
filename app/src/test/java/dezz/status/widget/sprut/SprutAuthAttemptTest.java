/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.junit.Test;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Delayed;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.Assert.*;

public class SprutAuthAttemptTest {
    @Test public void droppedSocketRetainsTransportTypeAndDoesNotImplyCredentialFailure() {
        for (IOException problem : new IOException[] {new SprutTransportLoss(),
                new IOException("private-server-echo")}) {
            List<String> lines = new ArrayList<>();
            SprutAuthAttempt auth = new SprutAuthAttempt(1, 1, () -> 1L, lines::add, () -> {});
            auth.fail(problem, "auth_failed");
            Throwable cause = assertThrows(CompletionException.class, auth.result::join).getCause();
            boolean lost = problem instanceof SprutTransportLoss;
            assertSame(problem, cause.getCause());
            assertEquals(lost, cause instanceof SprutTransportLoss);
            assertEquals(!lost, cause.getMessage().contains("authentication failed"));
            assertEquals(lost, lines.toString().contains("outcome=network_lost"));
            assertFalse(lines.toString().contains("private-server-echo"));
        }
    }

    @Test public void moreThanSixRejectionsRemainOneBoundedDialogue() throws Exception {
        AtomicLong clock = new AtomicLong(100);
        AtomicInteger disposed = new AtomicInteger();
        SprutAuthAttempt auth = new SprutAuthAttempt(3, 7, clock::get, line -> {}, disposed::incrementAndGet);
        assertEquals(1, auth.beginProof());
        for (int n = 1; n <= SprutAuthAttempt.MAX_CHALLENGE_RESTARTS; n++) {
            clock.addAndGet(100);
            assertEquals(n, auth.reserveRestart());
            assertEquals(n + 1, auth.beginProof());
            assertFalse(auth.result.isDone());
            assertEquals(0, disposed.get());
        }
        assertThrows(SprutAuthAttempt.RetryLimitException.class, auth::reserveRestart);
        assertEquals(24, auth.restarts());
        assertEquals(25, auth.proofs());
    }

    @Test public void queueTimeAndEveryRestartConsumeOneTotalDeadline() throws Exception {
        AtomicLong clock = new AtomicLong(1000);
        SprutAuthAttempt auth = new SprutAuthAttempt(1, 2, clock::get, line -> {}, () -> {});
        clock.addAndGet(40_000);
        auth.reserveRestart();
        assertEquals(5000, auth.remainingMillis());
        clock.addAndGet(5000);
        assertThrows(IOException.class, auth::beginProof);
        assertThrows(IOException.class, auth::reserveRestart);
        assertEquals(1, auth.restarts());
        assertEquals(0, auth.proofs());
    }

    @Test public void deadlineClosesImmediatelyAndLateSuccessCannotPublishToken() {
        AtomicInteger disposed = new AtomicInteger();
        List<String> lines = new ArrayList<>();
        SprutAuthAttempt auth = new SprutAuthAttempt(2, 9, () -> 1L, lines::add, disposed::incrementAndGet);
        Timer timer = new Timer();
        auth.attachDeadline(timer);
        IOException original = new IOException("private-server-echo");
        auth.fail(original, "deadline");
        auth.succeed("private-token");
        auth.cancel();
        assertEquals(1, disposed.get());
        assertTrue(timer.cancelled);
        Throwable cause = assertThrows(CompletionException.class, auth.result::join).getCause();
        assertSame(original, cause.getCause());
        assertFalse(cause.getMessage().contains("private-server-echo"));
        assertFalse(lines.toString().contains("private-server-echo"));
        assertFalse(lines.toString().contains("private-token"));
    }

    @Test public void successfulTokenAndTerminalCleanupAreExactlyOnce() {
        AtomicInteger disposed = new AtomicInteger();
        List<String> lines = new ArrayList<>();
        SprutAuthAttempt auth = new SprutAuthAttempt(4, 8, () -> 1L, lines::add, disposed::incrementAndGet);
        auth.succeed("token-secret");
        auth.cancel();
        assertEquals("token-secret", auth.result.join());
        assertEquals(1, disposed.get());
        assertFalse(lines.toString().contains("token-secret"));
        assertTrue(lines.toString().contains("auth_id=4, generation=8"));
    }

    @Test public void cancellationBeforeTimerInstallationCancelsLateTimer() {
        SprutAuthAttempt auth = new SprutAuthAttempt(1, 1, () -> 1L, line -> {}, () -> {});
        auth.cancel();
        Timer late = new Timer();
        auth.attachDeadline(late);
        assertTrue(late.cancelled);
        assertThrows(IOException.class, auth::beginProof);
    }

    @Test public void synchronousResultContinuationCannotChangeCompletedOutcome() {
        AtomicInteger disposed = new AtomicInteger();
        SprutAuthAttempt auth = new SprutAuthAttempt(1, 1, () -> 1L, line -> {},
                disposed::incrementAndGet);
        auth.result.thenAccept(token -> {
            assertEquals(1, disposed.get());
            auth.cancel();
            auth.fail(new IOException("late failure"), "deadline");
        });
        auth.succeed("token");
        Timer late = new Timer();
        auth.attachDeadline(late);
        assertTrue(late.cancelled);
        assertEquals("token", auth.result.join());
        assertEquals(1, disposed.get());
    }

    @Test public void racingDeadlineAndSuccessDisposeOnlyOnce() throws Exception {
        java.util.concurrent.ExecutorService threads = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            for (int n = 0; n < 40; n++) {
                AtomicInteger disposed = new AtomicInteger();
                SprutAuthAttempt auth = new SprutAuthAttempt(1, 1, () -> 1L, line -> {},
                        disposed::incrementAndGet);
                java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
                java.util.concurrent.Future<?> success = threads.submit(() -> {
                    try { start.await(); } catch (InterruptedException e) { throw new AssertionError(e); }
                    auth.succeed("token");
                });
                java.util.concurrent.Future<?> timeout = threads.submit(() -> {
                    try { start.await(); } catch (InterruptedException e) { throw new AssertionError(e); }
                    auth.fail(new IOException("expired"), "deadline");
                });
                start.countDown();
                success.get(2, TimeUnit.SECONDS);
                timeout.get(2, TimeUnit.SECONDS);
                assertTrue(auth.result.isDone());
                assertEquals(1, disposed.get());
                Timer late = new Timer();
                auth.attachDeadline(late);
                assertTrue(late.cancelled);
            }
        } finally { threads.shutdownNow(); }
    }

    @Test public void diagnosticFailureDoesNotChangeAuthenticationOutcome() throws Exception {
        List<String> lines = new ArrayList<>();
        AtomicInteger failures = new AtomicInteger();
        SprutAuthAttempt auth = new SprutAuthAttempt(1, 1, () -> 1L, line -> {
            if (failures.getAndIncrement() == 0) throw new IllegalStateException("sink failed");
            lines.add(line);
        }, () -> {});
        auth.record("begin", "");
        auth.beginProof();
        auth.reserveRestart();
        auth.succeed("token");
        assertEquals("token", auth.result.join());
        assertTrue(lines.get(0).contains("diagnostic_failures=1"));
    }

    private static final class Timer implements ScheduledFuture<Object> {
        boolean cancelled;
        public boolean cancel(boolean interrupt) { cancelled = true; return true; }
        public boolean isCancelled() { return cancelled; }
        public boolean isDone() { return cancelled; }
        public Object get() { return null; }
        public Object get(long timeout, TimeUnit unit) { return null; }
        public long getDelay(TimeUnit unit) { return 0; }
        public int compareTo(Delayed other) { return 0; }
    }
}
