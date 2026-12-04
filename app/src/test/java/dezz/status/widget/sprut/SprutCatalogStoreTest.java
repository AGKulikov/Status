/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import android.app.Application;
import android.util.AtomicFile;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class SprutCatalogStoreTest {
    @Test public void legacySaveDoesNotInvalidateTheLiveControllerOwner() throws Exception {
        SprutCatalogPersistence writer = new SprutCatalogPersistence(Runnable::run);
        SprutHubCatalogStore store = new SprutHubCatalogStore(new AtomicFile(fixture()), writer);
        SprutCatalogPersistence.Session owner = store.beginSession();
        store.save(new JSONObject().put("hubSerial", "legacy"));
        assertEquals(SprutCatalogPersistence.Outcome.PERSISTED,
                store.saveLater(owner, snapshot("live")).get());
        assertEquals("live", store.load().getString("hubSerial"));
    }

    @Test public void disconnectInsideFinishRetainsAWholeCommittedCatalog() throws Exception {
        File path = fixture();
        SprutCatalogPersistence writer = new SprutCatalogPersistence(Runnable::run);
        AtomicReference<SprutCatalogPersistence.Session> owner = new AtomicReference<>();
        AtomicFile file = new AtomicFile(path) {
            @Override public void finishWrite(FileOutputStream stream) {
                super.finishWrite(stream);
                writer.invalidate(owner.get()); // Deterministic invalidation in the commit boundary.
            }
        };
        SprutHubCatalogStore store = new SprutHubCatalogStore(file, writer);
        owner.set(store.beginSession());
        assertEquals(SprutCatalogPersistence.Outcome.PERSISTED,
                store.saveLater(owner.get(), snapshot("committed")).get());
        assertEquals("committed", store.load().getString("hubSerial"));
    }

    @Test public void invalidatedBeforeAtomicWriteKeepsThePreviousCatalog() throws Exception {
        File path = fixture();
        ArrayDeque<Runnable> tasks = new ArrayDeque<>();
        SprutCatalogPersistence writer = new SprutCatalogPersistence(tasks::add);
        SprutHubCatalogStore store = new SprutHubCatalogStore(new AtomicFile(path), writer);
        SprutCatalogPersistence.Session owner = store.beginSession();
        CompletableFuture<SprutCatalogPersistence.Outcome> pending = store.saveLater(owner, snapshot("obsolete"));
        store.invalidate(owner);
        tasks.remove().run();
        assertEquals(SprutCatalogPersistence.Outcome.STALE, pending.get());
        assertEquals("previous", store.load().getString("hubSerial"));
    }

    @Test public void clearWaitsForStartedAtomicWriteAndCannotBeResurrected() throws Exception {
        File path = fixture();
        CountDownLatch finishing = new CountDownLatch(1), release = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        SprutCatalogPersistence writer = new SprutCatalogPersistence(workers);
        AtomicFile file = new AtomicFile(path) {
            @Override public void finishWrite(FileOutputStream stream) {
                finishing.countDown();
                try { assertTrue(release.await(3, TimeUnit.SECONDS)); }
                catch (InterruptedException e) { throw new AssertionError(e); }
                super.finishWrite(stream);
            }
        };
        SprutHubCatalogStore store = new SprutHubCatalogStore(file, writer);
        SprutCatalogPersistence.Session owner = store.beginSession();
        try {
            CompletableFuture<?> saved = store.saveLater(owner, snapshot("pending"));
            assertTrue(finishing.await(2, TimeUnit.SECONDS));
            Future<?> cleared = workers.submit(() -> { try { store.clear(); } catch (Exception e) { throw new AssertionError(e); } });
            assertThrows(TimeoutException.class, () -> cleared.get(30, TimeUnit.MILLISECONDS));
            release.countDown();
            saved.get(2, TimeUnit.SECONDS); cleared.get(2, TimeUnit.SECONDS);
            assertNull(store.load());
            assertEquals(SprutCatalogPersistence.Outcome.STALE, store.saveLater(owner, snapshot("late")).get());
            assertNull(store.load());
        } finally { release.countDown(); workers.shutdownNow(); }
    }

    @Test public void replacementBarrierSealsOldTokensAndPreservesRestoredFile() throws Exception {
        File path = fixture();
        SprutCatalogPersistence writer = new SprutCatalogPersistence(Runnable::run);
        SprutHubCatalogStore store = new SprutHubCatalogStore(new AtomicFile(path), writer);
        SprutCatalogPersistence.Session old = store.beginSession();
        store.saveLater(old, snapshot("before-backup")).get();
        try (SprutCatalogPersistence.Frozen barrier = writer.freeze(1000, false)) {
            assertEquals(SprutCatalogPersistence.Outcome.FROZEN, store.saveLater(old, snapshot("during")).get());
            barrier.invalidateSession(); // Successful process quiescence before replacement.
            Files.write(path.toPath(), "{\"hubSerial\":\"restored\"}".getBytes(StandardCharsets.UTF_8));
        }
        assertEquals(SprutCatalogPersistence.Outcome.STALE, store.saveLater(old, snapshot("late")).get());
        assertEquals("restored", store.load().getString("hubSerial"));
        assertEquals(SprutCatalogPersistence.Outcome.PERSISTED,
                store.saveLater(store.beginSession(), snapshot("new-live-session")).get());
    }

    private static File fixture() throws Exception {
        File file = new File(RuntimeEnvironment.getApplication().getCacheDir(), "sprut-" + System.nanoTime() + ".json");
        Files.write(file.toPath(), "{\"hubSerial\":\"previous\"}".getBytes(StandardCharsets.UTF_8));
        return file;
    }
    static SprutCatalogSnapshot snapshot(String serial) {
        return new SprutCatalogSnapshot(new JSONObject(), new JSONObject(), new JSONObject(), serial, 123, 456L);
    }
}
