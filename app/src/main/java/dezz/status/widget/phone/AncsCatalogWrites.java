/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import java.io.IOException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Serializes only live icon metadata. No network or BLE work. The maintenance
 * process must never instantiate a PhoneAppIconStore merely to flush a writer.
 */
public final class AncsCatalogWrites {
    private AncsCatalogWrites() {}

    private static final ThreadPoolExecutor WRITER = new ThreadPoolExecutor(
            0, 1, 30L, TimeUnit.SECONDS, new ArrayBlockingQueue<>(256), runnable -> {
                Thread thread = new Thread(runnable, "phone-ancs-catalog");
                thread.setDaemon(true);
                return thread;
            });

    static void execute(Runnable task) {
        WRITER.execute(task);
    }

    /** Never wait on a catalog lock. New updates remain queued behind the maintenance marker. */
    public static AutoCloseable freezeForBackup() throws IOException, InterruptedException {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        boolean acquired = false;
        try {
            execute(() -> {
                entered.countDown();
                boolean interrupted = false;
                for (;;) {
                    try {
                        release.await();
                        break;
                    } catch (InterruptedException waitForRelease) {
                        interrupted = true;
                    }
                }
                if (interrupted) Thread.currentThread().interrupt();
            });
            acquired = entered.await(4, TimeUnit.SECONDS);
            if (!acquired) throw new IOException("Phone catalog writer is busy");
            return release::countDown;
        } catch (RejectedExecutionException full) {
            throw new IOException("Phone catalog queue is full", full);
        } finally {
            if (!acquired) release.countDown();
        }
    }

    /** Daily snapshots copy large assets outside the freeze and independently verify their contents. */
    public static void flushBeforeSnapshot() throws Exception {
        try (AutoCloseable ignored = freezeForBackup()) {
            // Prior writes are complete. No locks held through the snapshot or its settings barrier.
        }
    }
}
