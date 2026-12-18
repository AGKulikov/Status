/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
public class LegacySettingsImportTest {
    private Preferences preferences;
    private SharedPreferences store;

    @Before public void setUp() {
        Context app = RuntimeEnvironment.getApplication();
        preferences = new Preferences(app);
        store = app.createDeviceProtectedStorageContext()
                .getSharedPreferences(app.getPackageName() + "_preferences", Context.MODE_PRIVATE);
    }

    private String export(JSONObject values) throws Exception {
        return new JSONObject(preferences.exportToJson()).put("preferences", values).toString();
    }

    @Test public void previewDoesNotWriteAndMergePreservesAbsentAndProtectedData() throws Exception {
        assertTrue(store.edit().putBoolean("enabled", false)
                .putString("notYetKnown", "retain")
                .putString("phoneDeviceAddress", "owned")
                .putString("mqttPassword", "local")
                .putString("launcherSystemStatusBarOriginalPolicy", "local-policy")
                .putLong("newLong", 8L).putFloat("newFloat", 0.5f)
                .putString("same", "keep").commit());
        Map<String, ?> untouched = store.getAll();
        JSONObject values = new JSONObject().put("enabled", true).put("same", "keep")
                .put("phoneDeviceAddress", "replace").put("mqttPassword", "replace")
                .put("launcherSystemStatusBarOriginalPolicy", "replace")
                .put("newLong", 1).put("newFloat", 2)
                .put("newSet", new JSONArray().put("снег").put("雪"));
        LegacySettingsImport plan = preferences.previewLegacyImport(export(values));
        assertEquals(untouched, store.getAll());
        assertEquals(1, plan.added);
        assertEquals(3, plan.changed);
        assertEquals(1, plan.unchanged);
        assertEquals(3, plan.excluded);
        assertTrue(plan.apply());
        assertTrue(preferences.widgetEnabled.get());
        assertEquals("retain", store.getString("notYetKnown", ""));
        assertEquals("owned", store.getString("phoneDeviceAddress", ""));
        assertEquals("local", store.getString("mqttPassword", ""));
        assertEquals("local-policy", store.getString("launcherSystemStatusBarOriginalPolicy", ""));
        assertEquals(1L, store.getLong("newLong", 0));
        assertEquals(2f, store.getFloat("newFloat", 0f), 0f);
        assertEquals(new HashSet<>(Arrays.asList("снег", "雪")), store.getStringSet("newSet", null));
        assertFalse(preferences.previewLegacyImport(export(values)).hasChanges());
    }

    @Test public void rejectsChangedPreviewWithoutApplyingOtherKeys() throws Exception {
        LegacySettingsImport plan = preferences.previewLegacyImport(
                export(new JSONObject().put("future", "imported").put("other", "new")));
        assertTrue(store.edit().putString("future", "changed locally").commit());
        assertFalse(plan.apply());
        assertEquals("changed locally", store.getString("future", ""));
        assertFalse(store.contains("other"));
    }

    @Test public void rejectsBadTypesAndDuplicateKeysBeforeAnyWrite() throws Exception {
        Map<String, ?> untouched = store.getAll();
        for (String invalid : new String[]{
                export(new JSONObject().put("new", 1).put("enabled", "true")),
                export(new JSONObject().put("new", 1).put("bad", new JSONArray().put(42))),
                export(new JSONObject().put("new", 1)).replace("\"new\":1", "\"new\":1,\"new\":2"),
                export(new JSONObject().put("new", 1).put("bad", JSONObject.NULL)),
                "{\"fileType\":\"wrong\",\"fileVersion\":1,\"preferences\":{}}"}) {
            try {
                preferences.previewLegacyImport(invalid);
                fail("Invalid input accepted");
            } catch (Exception expected) {
                assertEquals(untouched, store.getAll());
            }
        }
    }
}
