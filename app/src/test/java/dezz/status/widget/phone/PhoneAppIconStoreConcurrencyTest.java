/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import android.Manifest;
import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import java.io.*;
import java.lang.reflect.Field;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.Assert.*;

/** Actual store paths with a controlled decoder boundary; no production persistence is mocked. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public final class PhoneAppIconStoreConcurrencyTest {
    private static final String ID = "test.icon.concurrent";
    private static final String STEM =
            "4cc6b8c8c493296add1e5741e4168363dcbe89daf46c1dc9db0001f69a4d8964";
    private Context context;
    private File directory;
    private ExecutorService callers;
    private final List<PhoneAppIconStore> stores = new ArrayList<>();
    private final List<BlockingDecoder> decoders = new ArrayList<>();

    @Before public void prepare() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        File files = Files.createTempDirectory("ancs-icon-concurrent-").toFile();
        context = new ContextWrapper(app) {
            @Override public File getFilesDir() { return files; }
        };
        directory = new File(files, "ANCS-icons");
        assertTrue(directory.mkdirs());
        seed("png", new byte[]{1});
        callers = Executors.newFixedThreadPool(3);
    }

    @After public void stop() throws Exception {
        for (BlockingDecoder decoder : decoders) decoder.release.countDown();
        callers.shutdownNow();
        assertTrue(callers.awaitTermination(3, TimeUnit.SECONDS));
        for (PhoneAppIconStore store : stores) worker(store).shutdownNow();
    }

    @Test public void blockedReadAllowsNameUpdateAndSynchronousObservationPersistence() throws Exception {
        BlockingDecoder decoder = blocking();
        PhoneAppIconStore store = store(decoder);
        Future<Drawable> image = callers.submit(() -> store.drawable(ID));
        assertTrue(decoder.entered.await(2, TimeUnit.SECONDS));
        callers.submit(() -> {
            store.updateName(ID, "Learned during decode");
            store.observe(ID, null, 3);
            return null;
        }).get(2, TimeUnit.SECONDS);
        JSONObject persisted = record();
        assertEquals("Learned during decode", persisted.getString("name"));
        assertEquals(8, persisted.getInt("notifications"));
        assertEquals(3, persisted.getInt("category"));
        assertFalse("decode still waits while metadata is already durable", image.isDone());
        decoder.release.countDown();
        assertEquals(1, ((ColorDrawable) image.get(2, TimeUnit.SECONDS)).getColor());
    }

    @Test public void customResetDiscardsInFlightImageAndNextReadUsesAutomatic() throws Exception {
        BlockingDecoder decoder = blocking();
        PhoneAppIconStore store = store(decoder);
        store.overrides().put(ID, "Custom", new byte[]{2});
        Future<Drawable> image = callers.submit(() -> store.drawable(ID));
        assertTrue(decoder.entered.await(2, TimeUnit.SECONDS));
        store.overrides().reset(ID);
        decoder.release.countDown();
        assertNull(image.get(2, TimeUnit.SECONDS));
        assertEquals(1, ((ColorDrawable) store.drawable(ID)).getColor());
        assertEquals("Custom", store.overrides().entries().get(ID).name);
    }

    @Test public void customReplacementDiscardsOldImageAndPreservesNewPriority() throws Exception {
        BlockingDecoder decoder = blocking();
        PhoneAppIconStore store = store(decoder);
        store.overrides().put(ID, "First", new byte[]{2});
        Future<Drawable> image = callers.submit(() -> store.drawable(ID));
        assertTrue(decoder.entered.await(2, TimeUnit.SECONDS));
        store.overrides().put(ID, "Second", new byte[]{3});
        decoder.release.countDown();
        assertNull(image.get(2, TimeUnit.SECONDS));
        assertEquals(3, ((ColorDrawable) store.drawable(ID)).getColor());
    }

    @Test public void newlyAddedCustomIconInvalidatesAutomaticRead() throws Exception {
        BlockingDecoder decoder = blocking();
        PhoneAppIconStore store = store(decoder);
        Future<Drawable> image = callers.submit(() -> store.drawable(ID));
        assertTrue(decoder.entered.await(2, TimeUnit.SECONDS));
        store.overrides().put(ID, "Custom", new byte[]{4});
        decoder.release.countDown();
        assertNull(image.get(2, TimeUnit.SECONDS));
        assertEquals(4, ((ColorDrawable) store.drawable(ID)).getColor());
    }

    @Test public void deletedAutomaticFileCannotBeResurrectedByLateRead() throws Exception {
        BlockingDecoder decoder = blocking();
        PhoneAppIconStore store = store(decoder);
        Future<Drawable> image = callers.submit(() -> store.drawable(ID));
        assertTrue(decoder.entered.await(2, TimeUnit.SECONDS));
        byte[] catalog = Files.readAllBytes(catalog().toPath());
        assertTrue(new File(directory, STEM + ".png").delete());
        decoder.release.countDown();
        assertNull(image.get(2, TimeUnit.SECONDS));
        assertNull(store.drawable(ID));
        assertArrayEquals("reader cannot rewrite cleared files or catalog",
                catalog, Files.readAllBytes(catalog().toPath()));
    }

    @Test public void automaticReplacementRejectsOldDecodeEvenWithSameSizeAndTimestamp() throws Exception {
        BlockingDecoder decoder = blocking();
        PhoneAppIconStore store = store(decoder);
        File icon = new File(directory, STEM + ".png");
        long modified = icon.lastModified();
        Future<Drawable> image = callers.submit(() -> store.drawable(ID));
        assertTrue(decoder.entered.await(2, TimeUnit.SECONDS));
        saveDownload(store, new byte[]{6});
        assertTrue(icon.setLastModified(modified));
        decoder.release.countDown();
        assertNull("RAM revision, not file size/mtime, must invalidate the old read",
                image.get(2, TimeUnit.SECONDS));
        assertEquals(6, ((ColorDrawable) store.drawable(ID)).getColor());
        assertEquals(STEM + ".png", record().getString("icon_file"));
    }

    @Test public void failedAutomaticWriteAlsoInvalidatesExistingReaders() throws Exception {
        BlockingDecoder decoder = blocking();
        PhoneAppIconStore store = store(decoder);
        File icon = new File(directory, STEM + ".png");
        long modified = icon.lastModified();
        Future<Drawable> image = callers.submit(() -> store.drawable(ID));
        assertTrue(decoder.entered.await(2, TimeUnit.SECONDS));
        assertTrue(icon.delete());
        assertTrue(icon.mkdir()); // Real FileOutputStream failure in the production publication path.
        try { saveDownload(store, new byte[]{7}); fail("write must fail"); }
        catch (IOException expected) { }
        assertTrue(icon.delete());
        Files.write(icon.toPath(), new byte[]{1});
        assertTrue(icon.setLastModified(modified));
        decoder.release.countDown();
        assertNull(image.get(2, TimeUnit.SECONDS));
        assertEquals(1, ((ColorDrawable) store.drawable(ID)).getColor());
        assertEquals("Restored name", record().getString("name"));
    }

    @Test public void decoderFailureDoesNotDamageCatalogOrPreventLaterReads() throws Exception {
        PhoneAppIconStore store = store((file, type) -> { throw new IOException("decode failed"); });
        byte[] catalog = Files.readAllBytes(catalog().toPath());
        assertNull(store.drawable(ID));
        assertArrayEquals(catalog, Files.readAllBytes(catalog().toPath()));
        store.updateName(ID, "Still writable");
        assertEquals("Still writable", record().getString("name"));
        assertNotNull(store((file, type) -> new ColorDrawable(5)).drawable(ID));
    }

    @Test public void productionDecoderStillReadsAutomaticSvgAndCustomPng() throws Exception {
        seed("svg", "<svg viewBox=\"0 0 24 24\"><path d=\"M0 0 L24 24\"/></svg>"
                .getBytes(StandardCharsets.UTF_8));
        PhoneAppIconStore store = store(null);
        assertTrue(store.drawable(ID) instanceof PhoneAppIconDrawable);
        Bitmap bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.BLUE);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output));
        store.overrides().put(ID, "PNG", output.toByteArray());
        assertTrue(store.drawable(ID) instanceof android.graphics.drawable.BitmapDrawable);
    }

    @Test public void unreadableCustomCatalogRetainsAutomaticFallback() throws Exception {
        File custom = new File(context.getFilesDir(), PhoneIconOverrides.DIRECTORY);
        assertTrue(custom.mkdirs());
        Files.write(new File(custom, "catalog.json").toPath(), new byte[]{0});
        PhoneAppIconStore store = store((file, type) -> new ColorDrawable(8));
        assertEquals(8, ((ColorDrawable) store.drawable(ID)).getColor());
    }

    @Test public void restoredAndNewlySavedEqualNamesBypassBusyStoreMonitor() throws Exception {
        PhoneAppIconStore store = store((file, type) -> new ColorDrawable(1));
        assertEqualNameDoesNotWait(store, "Restored name");
        store.updateName(ID, "Newly saved name");
        assertEquals("Newly saved name", record().getString("name"));
        assertEqualNameDoesNotWait(store, "Newly saved name");
    }

    private void assertEqualNameDoesNotWait(PhoneAppIconStore store, String name) throws Exception {
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        Future<?> writer = callers.submit(() -> {
            synchronized (store) {
                entered.countDown();
                try { assertTrue(release.await(5, TimeUnit.SECONDS)); }
                catch (InterruptedException error) { Thread.currentThread().interrupt(); }
            }
        });
        try {
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            callers.submit(() -> {
                store.updateName(ID, name);
                AncsControllerWorkDiagnostics.Work work =
                        new AncsControllerWorkDiagnostics(null, ignored -> { }).begin(null, 1);
                store.updateName(ID, name, work);
                work.finish(true);
            }).get(2, TimeUnit.SECONDS);
            assertFalse("unrelated store operation is still active", writer.isDone());
        } finally { release.countDown(); }
        writer.get(2, TimeUnit.SECONDS);
    }

    @Test public void changedNameStillWaitsForSerializedPersistence() throws Exception {
        PhoneAppIconStore store = store((file, type) -> new ColorDrawable(1));
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        Future<?> writer = callers.submit(() -> {
            synchronized (store) {
                entered.countDown();
                try { assertTrue(release.await(5, TimeUnit.SECONDS)); }
                catch (InterruptedException error) { Thread.currentThread().interrupt(); }
            }
        });
        Future<?> update = null;
        try {
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            update = callers.submit(() -> store.updateName(ID, "Changed while writing"));
            try { update.get(100, TimeUnit.MILLISECONDS); fail("changed name cannot bypass persistence"); }
            catch (TimeoutException expected) { }
            assertEquals("Restored name", record().getString("name"));
        } finally { release.countDown(); }
        writer.get(2, TimeUnit.SECONDS);
        update.get(2, TimeUnit.SECONDS);
        assertEquals("Changed while writing", record().getString("name"));
    }

    @Test public void failedNameSaveCannotBecomeSuccessfulNoOpOnRetry() throws Exception {
        PhoneAppIconStore store = store((file, type) -> new ColorDrawable(1));
        File blocked = new File(directory, "catalog.json.tmp");
        assertTrue(blocked.mkdir()); // Production FileOutputStream fails, existing catalog survives.
        store.updateName(ID, "Retry this name");
        assertEquals("Restored name", record().getString("name"));
        assertTrue(blocked.delete());
        store.updateName(ID, "Retry this name");
        assertEquals("Retry this name", record().getString("name"));
        assertEqualNameDoesNotWait(store, "Retry this name");
    }

    @Test public void failedObservationNameSaveCannotLeaveOldFastPathValid() throws Exception {
        PhoneAppIconStore store = store((file, type) -> new ColorDrawable(1));
        File blocked = new File(directory, "catalog.json.tmp");
        assertTrue(blocked.mkdir());
        store.observe(ID, "Unsaved explicit name", 2);
        assertEquals("Restored name", record().getString("name"));
        assertTrue(blocked.delete());
        store.updateName(ID, "Restored name");
        assertEquals("Restored name", store.catalog().get(0).name);
        assertEquals("Restored name", record().getString("name"));
    }

    @Test public void catalogWaitingForCustomWriterDoesNotBlockChangedNamePersistence() throws Exception {
        PhoneAppIconStore store = store((file, type) -> new ColorDrawable(1));
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        Future<?> customWriter = callers.submit(() -> {
            synchronized (store.overrides()) {
                entered.countDown();
                try { assertTrue(release.await(5, TimeUnit.SECONDS)); }
                catch (InterruptedException error) { Thread.currentThread().interrupt(); }
            }
        });
        CompletableFuture<Thread> readerThread = new CompletableFuture<>();
        Future<List<PhoneAppIconStore.App>> read = null;
        try {
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            read = callers.submit(() -> {
                readerThread.complete(Thread.currentThread());
                return store.catalog();
            });
            Thread reader = readerThread.get(2, TimeUnit.SECONDS);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            while (reader.getState() != Thread.State.BLOCKED && System.nanoTime() < deadline) {
                Thread.yield();
            }
            assertEquals("reader reached the held custom writer", Thread.State.BLOCKED, reader.getState());
            callers.submit(() -> store.updateName(ID, "Independent name update")).get(2, TimeUnit.SECONDS);
            assertEquals("Independent name update", record().getString("name"));
            assertFalse(read.isDone());
        } finally { release.countDown(); }
        customWriter.get(2, TimeUnit.SECONDS);
        assertEquals("catalog returns its coherent pre-update metadata snapshot",
                "Restored name", read.get(2, TimeUnit.SECONDS).get(0).name);
    }

    private BlockingDecoder blocking() {
        BlockingDecoder decoder = new BlockingDecoder(); decoders.add(decoder); return decoder;
    }

    private static final class BlockingDecoder implements PhoneAppIconStore.IconDecoder {
        final CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        @Override public Drawable decode(File file, String type) throws Exception {
            byte[] bytes = Files.readAllBytes(file.toPath());
            entered.countDown();
            if (!release.await(5, TimeUnit.SECONDS)) throw new IOException("test release timed out");
            return new ColorDrawable(bytes[0]);
        }
    }

    private PhoneAppIconStore store(PhoneAppIconStore.IconDecoder decoder) throws Exception {
        PhoneAppIconStore store = new PhoneAppIconStore(context, decoder);
        stores.add(store);
        worker(store).shutdownNow(); // Seeded automatic icon prevents any initial network work.
        assertTrue(worker(store).awaitTermination(2, TimeUnit.SECONDS));
        return store;
    }

    private ScheduledExecutorService worker(PhoneAppIconStore store) throws Exception {
        Field field = PhoneAppIconStore.class.getDeclaredField("worker");
        field.setAccessible(true);
        return (ScheduledExecutorService) field.get(store);
    }

    private void saveDownload(PhoneAppIconStore store, byte[] bytes) throws Exception {
        Class<?> type = Class.forName(PhoneAppIconStore.class.getName() + "$Download");
        Constructor<?> constructor = type.getDeclaredConstructor(byte[].class, String.class, String.class);
        constructor.setAccessible(true);
        Object download = constructor.newInstance(bytes, "png", "");
        Method method = PhoneAppIconStore.class.getDeclaredMethod("saveDownloadedIcon", String.class, type);
        method.setAccessible(true);
        try { method.invoke(store, ID, download); }
        catch (InvocationTargetException error) { throw (Exception) error.getCause(); }
    }

    private File catalog() { return new File(directory, "catalog.json"); }
    private JSONObject record() throws Exception {
        return new JSONObject(new String(Files.readAllBytes(catalog().toPath()),
                StandardCharsets.UTF_8)).getJSONArray("apps").getJSONObject(0);
    }
    private void seed(String type, byte[] bytes) throws Exception {
        Files.write(new File(directory, STEM + "." + type).toPath(), bytes);
        JSONObject item = new JSONObject().put("id", ID).put("name", "Restored name")
                .put("category", 0).put("first_seen", 1).put("last_seen", 2)
                .put("notifications", 7).put("icon_file", STEM + "." + type)
                .put("icon_type", type).put("source_url", "");
        Files.write(catalog().toPath(), new JSONObject().put("schema", 1)
                .put("apps", new JSONArray().put(item)).toString().getBytes(StandardCharsets.UTF_8));
    }
}
