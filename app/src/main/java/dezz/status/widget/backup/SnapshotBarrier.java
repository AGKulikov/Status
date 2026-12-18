/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.backup;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ComponentInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Process;
import dezz.status.widget.RuntimeSnapshotPreferences;
import dezz.status.widget.media.RuntimePreferenceWriter;
import dezz.status.widget.settings.SettingsApplyJournal;
import dezz.status.widget.sprut.SprutHubCatalogStore;
import java.io.Closeable;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.*;

/** The lock-owning thread can resume writers even if the filesystem copy stalls. */
final class SnapshotBarrier implements AutoCloseable {
    private final CompletableFuture<Void> ready = new CompletableFuture<>();
    private final CountDownLatch release = new CountDownLatch(1);
    private final CompletableFuture<Void> finished = new CompletableFuture<>();

    static SnapshotBarrier start(Context context, long holdMillis) throws Exception {
        return start(context, holdMillis, 8000);
    }

    static SnapshotBarrier start(Context context, long holdMillis, long startupMillis) throws Exception {
        SnapshotBarrier barrier = new SnapshotBarrier();
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(startupMillis);
        new Thread(() -> barrier.run(context, holdMillis, deadline), "natro-snapshot-fence").start();
        try {
            await(barrier.ready, startupMillis);
            return barrier;
        } catch (Exception failure) {
            // Don't interrupt an in-flight commit. The owner checks for cancellation
            // after each drain and before entering the next, more restrictive gate.
            barrier.release.countDown();
            throw failure;
        }
    }

    private void ensureStarting(long deadline) throws IOException {
        if (System.nanoTime() >= deadline || release.getCount() == 0)
            throw new IOException("Подготовка снимка прервана");
    }

    private void run(Context context, long holdMillis, long startupDeadline) {
        try {
            checkDeclaredProcesses(context);
            checkWriters(context);
            ensureStarting(startupDeadline);
            try (Closeable operation = BackupMaintenance.reserveOperation(context);
                 SprutHubCatalogStore.BackupFreeze catalog = SprutHubCatalogStore.freezeForBackup()) {
                ensureStarting(startupDeadline);
                try (AutoCloseable runtime = RuntimePreferenceWriter.freezeForBackup()) {
                    ensureStarting(startupDeadline);
                    RuntimeSnapshotPreferences.flushForBackup();
                    ensureStarting(startupDeadline);
                    SettingsApplyJournal.readAtomically(() -> {
                        ensureStarting(startupDeadline);
                        BackupMaintenance.checkSnapshotState(context);
                        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(holdMillis);
                        // Includes newly opened stores whose first XML is still queued.
                        // Opening dormant preferences here could overwrite a live .bak.
                        try (AutoCloseable stores = BackupPreferences.freezeAndFlush()) {
                            ensureStarting(startupDeadline);
                            long left = deadline - System.nanoTime();
                            if (left <= 0) throw new IOException("Preference flush took too long");
                            ready.complete(null);
                            if (!release.await(left, TimeUnit.NANOSECONDS) || System.nanoTime() > deadline)
                                throw new IOException("Снимок занял слишком много времени, запись настроек продолжена");
                        }
                        return null;
                    });
                }
            }
            checkWriters(context);
        } catch (Throwable failure) {
            ready.completeExceptionally(failure);
            finished.completeExceptionally(failure);
            return;
        }
        finished.complete(null);
    }

    // A short-lived new writer could start and stop between ActivityManager samples.
    // Reject an uncoordinated process even if it is not running at this instant.
    private static void checkDeclaredProcesses(Context context) throws Exception {
        String pkg = context.getPackageName();
        PackageInfo info = context.getPackageManager().getPackageInfo(pkg,
                PackageManager.GET_SERVICES | PackageManager.GET_ACTIVITIES |
                PackageManager.GET_PROVIDERS | PackageManager.GET_RECEIVERS);
        for (ComponentInfo[] group : new ComponentInfo[][]{
                info.services, info.activities, info.providers, info.receivers}) {
            if (group == null) continue;
            for (ComponentInfo component : group) {
                String name = component.processName;
                if (name != null && !name.equals(pkg) && !isolated(pkg, name))
                    throw new IOException("Новый процесс требует согласования записи настроек");
            }
        }
    }

    private static boolean isolated(String pkg, String name) {
        return (pkg + ":backup").equals(name) || (pkg + ":renewal").equals(name);
    }

    private static void checkWriters(Context context) throws IOException {
        ActivityManager manager = context.getSystemService(ActivityManager.class);
        checkWriters(context.getPackageName(), manager == null ? null : manager.getRunningAppProcesses());
    }

    // Only main currently writes settings, including HUD. :backup is serialized by
    // operation.lock. :renewal owns an excluded private directory. New independent
    // writers need an adapter before their files can be described as consistent.
    static void checkWriters(String pkg, List<ActivityManager.RunningAppProcessInfo> running) throws IOException {
        if (running == null) throw new IOException("Cannot inspect application processes");
        for (ActivityManager.RunningAppProcessInfo process : running) {
            if (process.uid != Process.myUid() || process.pid == Process.myPid()) continue;
            String name = process.processName;
            if (isolated(pkg, name)) continue;
            if (name == null || name.equals(pkg) || name.startsWith(pkg + ":"))
                throw new IOException("Не удалось согласовать запись настроек в другом процессе");
        }
    }

    private static void await(CompletableFuture<Void> future, long millis) throws Exception {
        try { future.get(millis, TimeUnit.MILLISECONDS); }
        catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw interrupted;
        } catch (ExecutionException failed) {
            Throwable reason = failed.getCause();
            if (reason instanceof Exception) throw (Exception) reason;
            throw new IOException("Live backup failed", reason);
        }
    }

    @Override public void close() throws Exception {
        release.countDown();
        await(finished, 3000);
    }
}
