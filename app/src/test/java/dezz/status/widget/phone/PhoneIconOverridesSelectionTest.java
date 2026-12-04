/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import org.junit.Test;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.*;
import static org.junit.Assert.*;

/** Real on-disk transactions and cross-thread publication, without Android. */
public final class PhoneIconOverridesSelectionTest {
    private static final String ID = "test.icon";

    @Test public void successfulReplacementInvalidatesOnlyAfterPublication() throws Exception {
        File directory = Files.createTempDirectory("icon-selection-").toFile();
        PhoneIconOverrides store = new PhoneIconOverrides(directory);
        PhoneIconOverrides.IconSelection empty = store.selectIcon(ID);
        assertNull(empty.file);
        store.put(ID, "First", new byte[]{1});
        PhoneIconOverrides.IconSelection first = store.selectIcon(ID);
        assertFalse(store.isCurrent(empty));
        assertTrue(store.isCurrent(first));
        store.put(ID, "Second", new byte[]{2});
        assertFalse(store.isCurrent(first));
        assertArrayEquals(new byte[]{1}, Files.readAllBytes(first.file.toPath()));
        assertArrayEquals(new byte[]{2}, Files.readAllBytes(store.selectIcon(ID).file.toPath()));
    }

    @Test public void resetInvalidatesInFlightSelectionAndRetainsRestorableMapping() throws Exception {
        File directory = Files.createTempDirectory("icon-reset-").toFile();
        PhoneIconOverrides store = new PhoneIconOverrides(directory);
        store.put(ID, "Known", new byte[]{3});
        PhoneIconOverrides.IconSelection selected = store.selectIcon(ID);
        ExecutorService writer = Executors.newSingleThreadExecutor();
        try { writer.submit(() -> { store.reset(ID); return null; }).get(2, TimeUnit.SECONDS); }
        finally { writer.shutdownNow(); }
        assertFalse(store.isCurrent(selected));
        assertNull(store.selectIcon(ID).file);
        PhoneIconOverrides reopened = new PhoneIconOverrides(directory);
        assertEquals("Known", reopened.entries().get(ID).name);
        assertNull(reopened.icon(ID));
        assertTrue("old user image remains backup data", selected.file.isFile());
    }

    @Test public void failedTransactionKeepsActiveSelectionAndBytes() throws Exception {
        File directory = Files.createTempDirectory("icon-failure-").toFile();
        PhoneIconOverrides store = new PhoneIconOverrides(directory);
        store.put(ID, "Known", new byte[]{4});
        PhoneIconOverrides.IconSelection selected = store.selectIcon(ID);
        assertTrue(new File(directory, "catalog.json").delete());
        assertTrue(new File(directory, "catalog.json").mkdir());
        try { store.put(ID, "Rejected", new byte[]{5}); fail("write must fail"); }
        catch (IOException expected) { }
        assertTrue(store.isCurrent(selected));
        assertEquals("Known", store.entries().get(ID).name);
        assertArrayEquals(new byte[]{4}, Files.readAllBytes(store.icon(ID).toPath()));
    }

    @Test public void validationNeverWaitsForTheCustomWriterMonitor() throws Exception {
        PhoneIconOverrides store = new PhoneIconOverrides(
                Files.createTempDirectory("icon-validation-").toFile());
        PhoneIconOverrides.IconSelection selection = store.selectIcon(ID);
        ExecutorService reader = Executors.newSingleThreadExecutor();
        try {
            synchronized (store) {
                assertTrue("validation must not acquire the IO writer monitor",
                        reader.submit(() -> store.isCurrent(selection)).get(2, TimeUnit.SECONDS));
            }
        } finally { reader.shutdownNow(); }
    }
}
