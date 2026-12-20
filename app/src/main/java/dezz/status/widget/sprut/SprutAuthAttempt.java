/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** One bounded socket/credential-scoped authentication; contains no credential or proof bytes. */
final class SprutAuthAttempt {
    static final int MAX_CHALLENGE_RESTARTS = 24;
    static final long DEADLINE_MS = 45_000L;

    final long id;
    final long generation;
    final CompletableFuture<String> result = new CompletableFuture<>();
    private final LongSupplier clock;
    private final Consumer<String> sink;
    private final Runnable dispose;
    private final long startedAt;
    private final AtomicBoolean terminal = new AtomicBoolean();
    private volatile ScheduledFuture<?> deadline;
    private int restarts;
    private int proofs;
    private int diagnosticFailures;
    private final int[] guardCounts = new int[SprutProofGuard.Reason.values().length];
    private int repeatedChallenges, changedChallenges;

    SprutAuthAttempt(long id, long generation, LongSupplier clock, Consumer<String> sink,
                     Runnable dispose) {
        this.id = id;
        this.generation = generation;
        this.clock = clock;
        this.sink = sink;
        this.dispose = dispose;
        startedAt = clock.getAsLong();
    }

    void attachDeadline(ScheduledFuture<?> value) {
        deadline = value;
        if (terminal.get()) value.cancel(false);
    }

    long ageMillis() { return Math.max(0L, clock.getAsLong() - startedAt); }
    long remainingMillis() { return Math.max(0L, DEADLINE_MS - ageMillis()); }
    boolean isFinished() { return terminal.get(); }

    void requireActive() throws IOException {
        if (terminal.get()) throw new IOException("Sprut.hub authentication is no longer current");
        if (remainingMillis() == 0L) throw new IOException("Sprut.hub authentication deadline reached");
    }

    synchronized int beginProof() throws IOException {
        requireActive();
        return ++proofs;
    }

    synchronized int reserveRestart() throws IOException {
        requireActive();
        if (restarts >= MAX_CHALLENGE_RESTARTS) {
            throw new RetryLimitException();
        }
        return ++restarts;
    }

    synchronized int restarts() { return restarts; }
    synchronized int proofs() { return proofs; }

    void observeGuard(SprutProofGuard.Reason reason) {
        synchronized (this) { guardCounts[reason.ordinal()]++; }
        record("proof_guard", "reason=" + reason.metadata);
    }

    void observeChallenge(boolean previous, boolean changed) {
        synchronized (this) {
            if (previous) {
                if (changed) changedChallenges++;
                else repeatedChallenges++;
            }
        }
        record("proof_challenge", "challenge_previous=" + previous
                + ", challenge_changed=" + changed);
    }

    /** Callers provide fixed stage names and metadata only, never server strings or payloads. */
    void record(String stage, String metadata) {
        final String counters;
        synchronized (this) {
            counters = ", proof_attempt=" + proofs + ", fresh_challenge_restarts=" + restarts
                    + ", restarts_remaining=" + (MAX_CHALLENGE_RESTARTS - restarts)
                    + ", diagnostic_failures=" + diagnosticFailures
                    + ("complete".equals(stage) ? ", guard_safe=" + guardCounts[0]
                    + ", guard_empty=" + guardCounts[1] + ", guard_prefix=" + guardCounts[2]
                    + ", guard_slash=" + guardCounts[3] + ", guard_prefix_and_slash=" + guardCounts[4]
                    + ", challenge_repeated=" + repeatedChallenges
                    + ", challenge_changed=" + changedChallenges : "");
        }
        try {
            sink.accept("auth_id=" + id + ", generation=" + generation + ", stage=" + stage
                    + ", auth_age_ms=" + ageMillis() + ", remaining_ms=" + remainingMillis()
                    + counters + (metadata.isEmpty() ? "" : ", " + metadata));
        } catch (Throwable diagnosticFailure) {
            synchronized (this) { diagnosticFailures++; }
        }
    }

    void succeed(String token) {
        if (!terminal.compareAndSet(false, true)) return;
        cleanup();
        record("complete", "outcome=authenticated");
        result.complete(token);
    }

    void fail(Throwable failure, String category) {
        if (!terminal.compareAndSet(false, true)) return;
        cleanup();
        if (failure instanceof SprutTransportLoss) category = "network_lost";
        record("complete", "outcome=" + category + ", exception="
                + failure.getClass().getSimpleName());
        // Preserve the cause for callers without echoing a server message/proof into the UI log.
        result.completeExceptionally(failure instanceof SprutTransportLoss
                ? new SprutTransportLoss(failure)
                : new IOException("Sprut.hub authentication failed: " + category, failure));
    }

    static final class RetryLimitException extends IOException {
        RetryLimitException() { super("Sprut.hub password-proof compatibility retry limit reached"); }
    }

    void cancel() { fail(new IOException("Authentication socket or settings changed"), "cancelled"); }

    private void cleanup() {
        ScheduledFuture<?> pending = deadline;
        if (pending != null) pending.cancel(false);
        try { dispose.run(); }
        catch (RuntimeException cleanupFailure) {
            record("cleanup_failed", "exception=" + cleanupFailure.getClass().getSimpleName());
        }
    }
}
