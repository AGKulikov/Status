/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.junit.Test;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

public class SprutCatalogPersistenceTest {
    @Test public void queuedSnapshotsCoalesceWithoutSerializingDiscardedTrees() throws Exception {
        ArrayDeque<Runnable> tasks = new ArrayDeque<>();
        AtomicInteger serializations = new AtomicInteger();
        AtomicReference<String> saved = new AtomicReference<>();
        SprutCatalogPersistence writer = new SprutCatalogPersistence(tasks::add);
        SprutCatalogPersistence.Session owner = writer.beginSession();
        CompletableFuture<SprutCatalogPersistence.Outcome> first = writer.submit(owner,
                () -> { fail("superseded tree must not be serialized"); return "old"; }, (json, current) -> false);
        CompletableFuture<SprutCatalogPersistence.Outcome> last = null;
        for (int n = 0; n < 100; n++) {
            final String value = "snapshot-" + n;
            last = writer.submit(owner, () -> { serializations.incrementAndGet(); return value; },
                    (json, current) -> { saved.set(json); return current.getAsBoolean(); });
        }
        assertEquals(1, tasks.size());
        assertEquals(SprutCatalogPersistence.Outcome.STALE, first.get());
        tasks.remove().run();
        assertEquals(SprutCatalogPersistence.Outcome.PERSISTED, last.get());
        assertEquals("snapshot-99", saved.get());
        assertEquals(1, serializations.get());
    }

    @Test public void previousOwnerCannotCancelOrOverwriteTheNewAccount() throws Exception {
        ArrayDeque<Runnable> tasks = new ArrayDeque<>();
        SprutCatalogPersistence writer = new SprutCatalogPersistence(tasks::add);
        SprutCatalogPersistence.Session old = writer.beginSession();
        CompletableFuture<?> before = writer.submit(old, () -> "old", (json, current) -> true);
        SprutCatalogPersistence.Session current = writer.beginSession();
        writer.invalidate(old);
        AtomicReference<String> saved = new AtomicReference<>();
        CompletableFuture<?> after = writer.submit(current, () -> "new", (json, valid) -> {
            saved.set(json); return valid.getAsBoolean();
        });
        tasks.remove().run();
        assertEquals(SprutCatalogPersistence.Outcome.STALE, before.get());
        assertEquals(SprutCatalogPersistence.Outcome.PERSISTED, after.get());
        assertEquals("new", saved.get());
    }

    @Test public void admittedAtomicCommitFinishesBeforeTheNewerSnapshot() throws Exception {
        ExecutorService worker = Executors.newSingleThreadExecutor();
        CountDownLatch admitted = new CountDownLatch(1), release = new CountDownLatch(1);
        SprutCatalogPersistence writer = new SprutCatalogPersistence(worker);
        AtomicReference<String> saved = new AtomicReference<>();
        try {
            SprutCatalogPersistence.Session old = writer.beginSession();
            CompletableFuture<?> first = writer.submit(old, () -> "A", (json, current) -> {
                assertTrue(current.getAsBoolean()); admitted.countDown(); await(release);
                saved.set(json); return true; // Atomic transaction was accepted before invalidation.
            });
            assertTrue(admitted.await(2, TimeUnit.SECONDS));
            writer.invalidate(old);
            CompletableFuture<?> second = writer.submit(writer.beginSession(), () -> "B", (json, current) -> {
                assertEquals("A", saved.get()); assertTrue(current.getAsBoolean()); saved.set(json); return true;
            });
            release.countDown();
            assertEquals(SprutCatalogPersistence.Outcome.PERSISTED, first.get(2, TimeUnit.SECONDS));
            assertEquals(SprutCatalogPersistence.Outcome.PERSISTED, second.get(2, TimeUnit.SECONDS));
            assertEquals("B", saved.get());
        } finally { release.countDown(); worker.shutdownNow(); }
    }

    @Test public void backupFailureInAnotherStageResumesTheExistingSession() throws Exception {
        SprutCatalogPersistence writer = new SprutCatalogPersistence(Runnable::run);
        SprutCatalogPersistence.Session owner = writer.beginSession();
        try (SprutCatalogPersistence.Frozen barrier = writer.freeze(1000, false)) {
            assertEquals(SprutCatalogPersistence.Outcome.FROZEN,
                    writer.submit(owner, () -> "during", (json, current) -> true).get());
            // A later backup stage failed: close, without sealing/replacing anything.
        }
        assertEquals(SprutCatalogPersistence.Outcome.PERSISTED,
                writer.submit(owner, () -> "after", (json, current) -> current.getAsBoolean()).get());
    }

    @Test public void reconnectDuringAnAbortedBackupKeepsAUsableNewSession() throws Exception {
        SprutCatalogPersistence writer = new SprutCatalogPersistence(Runnable::run);
        SprutCatalogPersistence.Session old = writer.beginSession(), replacement;
        try (SprutCatalogPersistence.Frozen barrier = writer.freeze(1000, false)) {
            writer.invalidate(old);
            replacement = writer.beginSession();
            assertNotNull(replacement);
            assertEquals(SprutCatalogPersistence.Outcome.FROZEN,
                    writer.submit(replacement, () -> "during", (json, current) -> true).get());
        }
        assertEquals(SprutCatalogPersistence.Outcome.PERSISTED,
                writer.submit(replacement, () -> "after", (json, current) -> current.getAsBoolean()).get());
    }

    @Test public void successfulSealInvalidatesEvenAConcurrentNewSession() throws Exception {
        SprutCatalogPersistence writer = new SprutCatalogPersistence(Runnable::run);
        SprutCatalogPersistence.Session afterSeal;
        try (SprutCatalogPersistence.Frozen barrier = writer.freeze(1000, false)) {
            barrier.invalidateSession();
            afterSeal = writer.beginSession();
        }
        assertEquals(SprutCatalogPersistence.Outcome.STALE,
                writer.submit(afterSeal, () -> "late", (json, current) -> true).get());
    }

    @Test public void failedWriteOrRejectedExecutorCannotClaimCompleteBackup() throws Exception {
        SprutCatalogPersistence writer = new SprutCatalogPersistence(Runnable::run);
        assertEquals(SprutCatalogPersistence.Outcome.FAILED, writer.submit(writer.beginSession(),
                () -> "data", (json, current) -> { throw new IOException("fixture failure"); }).get());
        assertThrows(IOException.class, () -> writer.freeze(1000, false));
        assertEquals(SprutCatalogPersistence.Outcome.PERSISTED, writer.submit(writer.beginSession(),
                () -> "repaired", (json, current) -> true).get());
        writer.freeze(1000, false).close();
        SprutCatalogPersistence rejected = new SprutCatalogPersistence(task -> { throw new RejectedExecutionException(); });
        assertEquals(SprutCatalogPersistence.Outcome.FAILED,
                rejected.submit(rejected.beginSession(), () -> "data", (json, current) -> true).get());
        assertThrows(IOException.class, () -> rejected.freeze(1000, false));
    }

    @Test public void timedOutDrainFailsAndDoesNotLeaveTheWriterFrozen() throws Exception {
        ArrayDeque<Runnable> tasks = new ArrayDeque<>();
        SprutCatalogPersistence writer = new SprutCatalogPersistence(tasks::add);
        SprutCatalogPersistence.Session owner = writer.beginSession();
        CompletableFuture<?> first = writer.submit(owner, () -> "data", (json, current) -> true);
        assertThrows(IOException.class, () -> writer.freeze(5, false));
        tasks.remove().run();
        assertEquals(SprutCatalogPersistence.Outcome.PERSISTED, first.get());
        writer.freeze(1000, false).close();
        CompletableFuture<?> next = writer.submit(owner, () -> "next", (json, current) -> true);
        tasks.remove().run();
        assertEquals(SprutCatalogPersistence.Outcome.PERSISTED, next.get());
    }

    @Test public void snapshotEncodingFailureIsBestEffortAndDoesNotKillTheDrain() throws Exception {
        SprutCatalogPersistence writer = new SprutCatalogPersistence(Runnable::run);
        SprutCatalogPersistence.Session owner = writer.beginSession();
        assertEquals(SprutCatalogPersistence.Outcome.FAILED,
                writer.submit(owner, () -> { throw new AssertionError("encode"); }, (json, current) -> true).get());
        assertEquals(SprutCatalogPersistence.Outcome.PERSISTED,
                writer.submit(owner, () -> "next", (json, current) -> true).get());
    }

    private static void await(CountDownLatch latch) throws IOException {
        try { if (!latch.await(3, TimeUnit.SECONDS)) throw new IOException("test latch timeout"); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IOException(e); }
    }
}
