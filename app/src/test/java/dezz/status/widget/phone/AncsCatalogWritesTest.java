/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public final class AncsCatalogWritesTest {
    @Test public void stalledCatalogDoesNotBlockControllerOrReorderNames() throws Exception {
        List<Integer> written = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AncsCatalogWrites.execute(() -> {
            started.countDown();
            try { release.await(3, TimeUnit.SECONDS); }
            catch (InterruptedException unexpected) { Thread.currentThread().interrupt(); }
            written.add(1);
        });
        try {
            assertTrue(started.await(2, TimeUnit.SECONDS));
            AncsCatalogWrites.execute(() -> written.add(2));
            assertTrue(written.isEmpty());
        } finally {
            release.countDown();
        }
        AncsCatalogWrites.flushBeforeSnapshot();
        assertEquals(java.util.Arrays.asList(1, 2), written);
    }

    @Test public void maintenanceWaitsForOlderWritesAndHoldsNewOnesUntilRelease() throws Exception {
        CountDownLatch before = new CountDownLatch(1);
        CountDownLatch after = new CountDownLatch(1);
        AncsCatalogWrites.execute(before::countDown);
        try (AutoCloseable ignored = AncsCatalogWrites.freezeForBackup()) {
            assertEquals(0L, before.getCount());
            AncsCatalogWrites.execute(after::countDown);
            assertFalse(after.await(50, TimeUnit.MILLISECONDS));
        }
        assertTrue(after.await(2, TimeUnit.SECONDS));
    }

    @Test public void interruptedAcquisitionDoesNotLeaveAnOrphanFence() throws Exception {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        try (AutoCloseable ignored = AncsCatalogWrites.freezeForBackup()) {
            Thread maintenance = new Thread(() -> {
                Thread.currentThread().interrupt();
                try { AncsCatalogWrites.flushBeforeSnapshot(); }
                catch (Throwable interrupted) { failure.set(interrupted); }
            });
            maintenance.start();
            maintenance.join(2000L);
            assertFalse(maintenance.isAlive());
            assertTrue(failure.get() instanceof InterruptedException);
        }
        AncsCatalogWrites.flushBeforeSnapshot();
    }
}
