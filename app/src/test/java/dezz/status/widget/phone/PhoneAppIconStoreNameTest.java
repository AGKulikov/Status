/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import android.Manifest;
import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import static org.junit.Assert.*;

/** Actual catalog read/write regression, with icon networking deliberately disabled. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public final class PhoneAppIconStoreNameTest {
    private static final String ID = "test.ancs.known-name";
    private static final String ICON =
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef.png";
    private Context context;
    private File directory;
    private final List<PhoneAppIconStore> stores = new ArrayList<>();

    @Before public void prepare() throws Exception {
        Application application = RuntimeEnvironment.getApplication();
        Shadows.shadowOf(application).denyPermissions(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        File files = Files.createTempDirectory("ancs-catalog-name-").toFile();
        context = new ContextWrapper(application) {
            @Override public File getFilesDir() { return files; }
        };
        directory = new File(files, "ANCS-icons");
        assertTrue(directory.mkdirs());
    }

    @After public void stopWorkers() throws Exception {
        for (PhoneAppIconStore store : stores) {
            worker(store).shutdownNow();
        }
    }

    @Test public void missingNameKeepsLearnedNameAndAvoidsRestorationWrite() throws Exception {
        PhoneAppIconStore store = newStore();
        store.observe(ID, null, 0);
        assertTrue("first observation is durable before returning", catalog().isFile());
        assertFalse(record().getString("name").isEmpty());
        store.updateName(ID, "Learned name");
        store.observe(ID, "  ", 0);
        assertEquals("Learned name", record().getString("name"));
        assertEquals(2, record().getInt("notifications"));

        assertTrue(catalog().setLastModified(1_234_000L));
        store.updateName(ID, "Learned name");
        assertEquals("equal APP_NAME must not rewrite the catalog", 1_234_000L,
                catalog().lastModified());
        store.updateName(ID, "Changed name");
        assertEquals("Changed name", record().getString("name"));
        assertNotEquals(1_234_000L, catalog().lastModified());
        store.updateName(ID, "");
        assertEquals("Changed name", record().getString("name"));
    }

    @Test public void restoredFriendlyNameSurvivesNotificationWithoutDisplayName() throws Exception {
        seed("Restored name");
        PhoneAppIconStore store = newStore();
        store.observe(ID, null, 3);
        assertEquals("Restored name", record().getString("name"));
        assertEquals(8, record().getInt("notifications"));
        assertEquals(3, record().getInt("category"));
        store.observe(ID, "New explicit name", 4);
        assertEquals("New explicit name", record().getString("name"));
        assertEquals(9, record().getInt("notifications"));
    }

    @Test public void restoredEmptyNameStillGetsFallbackThenLearnsRealName() throws Exception {
        seed("");
        PhoneAppIconStore store = newStore();
        store.observe(ID, null, 0);
        assertEquals(PhoneAppCatalog.displayNameFallback(ID), record().getString("name"));
        store.updateName(ID, "Resolved name");
        assertEquals("Resolved name", record().getString("name"));
    }

    @SuppressWarnings("unchecked")
    private PhoneAppIconStore newStore() throws Exception {
        Constructor<PhoneAppIconStore> constructor =
                PhoneAppIconStore.class.getDeclaredConstructor(Context.class);
        constructor.setAccessible(true);
        PhoneAppIconStore store = constructor.newInstance(context);
        stores.add(store);
        // Fresh stores have no work; restored fixtures have a cached icon. Prevent every
        // subsequent observe from enqueuing a network request, without changing production IO.
        worker(store).shutdownNow();
        Field downloads = PhoneAppIconStore.class.getDeclaredField("downloads");
        downloads.setAccessible(true);
        ((Set<String>) downloads.get(store)).add(ID);
        return store;
    }

    private ScheduledExecutorService worker(PhoneAppIconStore store) throws Exception {
        Field field = PhoneAppIconStore.class.getDeclaredField("worker");
        field.setAccessible(true);
        return (ScheduledExecutorService) field.get(store);
    }

    private void seed(String name) throws Exception {
        // iconFile only checks presence/size here; no decoder or network is involved.
        Files.write(new File(directory, ICON).toPath(), new byte[] {1});
        JSONObject item = new JSONObject().put("id", ID).put("name", name)
                .put("category", 0).put("first_seen", 1).put("last_seen", 2)
                .put("notifications", 7).put("icon_file", ICON)
                .put("icon_type", "png").put("source_url", "");
        Files.write(catalog().toPath(), new JSONObject().put("schema", 1)
                .put("apps", new JSONArray().put(item)).toString().getBytes(StandardCharsets.UTF_8));
    }

    private File catalog() { return new File(directory, "catalog.json"); }

    private JSONObject record() throws Exception {
        return new JSONObject(new String(Files.readAllBytes(catalog().toPath()),
                StandardCharsets.UTF_8)).getJSONArray("apps").getJSONObject(0);
    }
}
