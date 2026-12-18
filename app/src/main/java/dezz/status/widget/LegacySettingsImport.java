/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.content.Context;
import android.content.SharedPreferences;
import dezz.status.widget.backup.BackupDocuments;
import dezz.status.widget.settings.SettingsApplyJournal;
import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/** A read-only preview of one legacy export. Only the values shown in the plan can be written. */
final class LegacySettingsImport {
    private final Context context;
    private final SharedPreferences storage;
    private final Map<String, Object> before = new LinkedHashMap<>();
    private final Map<String, Object> changes = new LinkedHashMap<>();
    final int added, changed, unchanged, excluded;

    LegacySettingsImport(Context context, SharedPreferences storage, JSONObject fields,
                         int excluded) throws Exception {
        this.context = context;
        this.storage = storage;
        this.excluded = excluded;
        Map<String, ?> current = storage.getAll();
        Map<String, Object> defaults = PortableBackupDefaults.capture(context);
        int newKeys = 0;
        for (Iterator<String> keys = fields.keys(); keys.hasNext();) {
            String key = keys.next();
            Object old = current.get(key);
            Object expected = defaults.containsKey(key) ? defaults.get(key) : old;
            Object value = typedValue(fields.get(key), expected);
            if (value instanceof String) BackupDocuments.validate(key, (String) value);
            if (Objects.equals(old, value)) continue;
            if (old == null) newKeys++;
            before.put(key, old);
            changes.put(key, value);
        }
        added = newKeys;
        changed = changes.size() - added;
        unchanged = fields.length() - changes.size();
    }

    private static Object typedValue(Object raw, Object expected) throws IOException {
        // Plain JSON erases small long and integral float types. Prefer the live schema.
        Object value = raw;
        if (raw instanceof JSONArray) {
            JSONArray array = (JSONArray) raw;
            Set<String> items = new HashSet<>();
            for (int i = 0; i < array.length(); i++) {
                Object item = array.opt(i);
                if (!(item instanceof String) || !items.add((String) item))
                    throw new IOException("Invalid string set");
            }
            value = items;
        } else if (raw instanceof Integer || raw instanceof Long || raw instanceof Double || raw instanceof Float) {
            Number number = (Number) raw;
            if (expected instanceof Float || raw instanceof Double || raw instanceof Float) {
                float decimal = number.floatValue();
                if (!Float.isFinite(decimal)) throw new IOException("Float out of range");
                value = decimal;
            } else if (expected instanceof Long) {
                value = number.longValue();
            }
        } else if (!(raw instanceof String || raw instanceof Boolean)) {
            throw new IOException("Unsupported legacy setting");
        }
        if (expected != null && !(expected instanceof Set && value instanceof Set)
                && !expected.getClass().isInstance(value))
            throw new IOException("Incompatible legacy setting type");
        return value;
    }

    boolean hasChanges() { return !changes.isEmpty(); }

    boolean apply() {
        if (!hasChanges()) return true;
        Map<String, ?> current = storage.getAll();
        for (String key : changes.keySet()) {
            if (!Objects.equals(before.get(key), current.get(key))) return false;
        }
        return SettingsApplyJournal.commit(context, Collections.singletonMap(storage, changes),
                Collections.emptyMap());
    }
}
