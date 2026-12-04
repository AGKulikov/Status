/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import android.content.Context;
import android.util.AtomicFile;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;

/** Crash-safe, device-protected cache of the last Sprut.hub catalog and current-value snapshot. */
public final class SprutHubCatalogStore {
    private static final String TAG = "SprutCatalogStore";
    /** Serializes AtomicFile transactions across controller and settings-screen instances. */
    private static final Object FILE_LOCK = new Object();
    private static final int MAX_SNAPSHOT_BYTES = 20_000_000;
    private static final long DRAIN_TIMEOUT_MS = 5_000L;
    private static final SprutCatalogPersistence WRITER = new SprutCatalogPersistence(
            Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(() -> {
                    try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND); }
                    catch (RuntimeException ignored) { }
                    task.run();
                }, "spruthub-catalog-writer");
                thread.setDaemon(true);
                return thread;
            }));
    private final AtomicFile file;
    private final SprutCatalogPersistence writer;

    public SprutHubCatalogStore(@NonNull Context context) {
        Context device = context.getApplicationContext().createDeviceProtectedStorageContext();
        file = new AtomicFile(new File(device.getFilesDir(), "spruthub_catalog_v1.json"));
        writer = WRITER;
    }

    SprutHubCatalogStore(AtomicFile file, SprutCatalogPersistence writer) {
        this.file = file;
        this.writer = writer;
    }

    SprutCatalogPersistence.Session beginSession() { return writer.beginSession(); }
    void invalidate(SprutCatalogPersistence.Session session) { writer.invalidate(session); }

    CompletableFuture<SprutCatalogPersistence.Outcome> saveLater(
            SprutCatalogPersistence.Session session, SprutCatalogSnapshot snapshot) {
        return writer.submit(session, snapshot::encode, this::writeCurrent);
    }

    /** Legacy synchronous entry point; background callers only. It joins the same writer/barrier. */
    public void save(@NonNull JSONObject snapshot) throws IOException {
        SprutCatalogPersistence.Session session = writer.legacySession();
        try {
            SprutCatalogPersistence.Outcome outcome = writer.submit(session, snapshot::toString,
                    this::writeCurrent).get();
            if (outcome != SprutCatalogPersistence.Outcome.PERSISTED)
                throw new IOException("Sprut catalog was not persisted: " + outcome);
        } catch (InterruptedException interrupted) {
            // This compatibility caller does not own the controller session. An accepted
            // atomic transaction may finish, just as it may after ordinary disconnect.
            Thread.currentThread().interrupt();
            throw new IOException("Sprut catalog save interrupted", interrupted);
        } catch (ExecutionException failed) { throw new IOException("Sprut catalog save failed", failed); }
    }

    private boolean writeCurrent(String json, BooleanSupplier current) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_SNAPSHOT_BYTES) throw new IOException("Sprut catalog exceeds supported size");
        synchronized (FILE_LOCK) {
            if (!current.getAsBoolean()) return false;
            FileOutputStream output = null;
            try {
                output = file.startWrite();
                output.write(bytes);
                output.flush();
                // Acceptance was linearized before startWrite under FILE_LOCK. Finish this
                // whole atomic transaction even if the ordinary session has now disconnected.
                // A newer write runs after it; clear/restore drain it before replacing files.
                // Deleting after finishWrite would also lose the previous last-known-good cache.
                file.finishWrite(output);
                return true;
            } catch (IOException | RuntimeException failed) {
                if (output != null) file.failWrite(output);
                throw failed;
            }
        }
    }

    /** Abort resumes the live session; only successful quiescence seals it for process exit. */
    public static final class BackupFreeze implements AutoCloseable {
        private final SprutCatalogPersistence.Frozen barrier;
        private BackupFreeze(SprutCatalogPersistence.Frozen barrier) { this.barrier = barrier; }
        public void sealForProcessExit() { barrier.invalidateSession(); }
        @Override public void close() { barrier.close(); }
    }

    public static BackupFreeze freezeForBackup() throws IOException {
        return new BackupFreeze(WRITER.freeze(DRAIN_TIMEOUT_MS, false));
    }

    /** Background-only destructive boundary; pending/active old snapshots cannot resurrect it. */
    public void clear() throws IOException {
        try (AutoCloseable ignored = writer.freeze(DRAIN_TIMEOUT_MS, true)) {
            synchronized (FILE_LOCK) { file.delete(); }
            writer.cleared();
        } catch (IOException failed) { throw failed; }
        catch (Exception failed) { throw new IOException("Sprut catalog clear failed", failed); }
    }

    @Nullable
    public JSONObject load() {
        synchronized (FILE_LOCK) {
            if (!file.getBaseFile().exists()) return null;
            try (FileInputStream input = file.openRead()) {
                byte[] bytes = new byte[(int) Math.min(
                        file.getBaseFile().length(), MAX_SNAPSHOT_BYTES)];
                int offset = 0;
                while (offset < bytes.length) {
                    int count = input.read(bytes, offset, bytes.length - offset);
                    if (count < 0) break;
                    offset += count;
                }
                if (offset == 0) return null;
                return new JSONObject(new String(bytes, 0, offset, StandardCharsets.UTF_8));
            } catch (IOException | JSONException | RuntimeException e) {
                Log.w(TAG, "Ignored invalid Sprut.hub catalog cache", e);
                return null;
            }
        }
    }
}
