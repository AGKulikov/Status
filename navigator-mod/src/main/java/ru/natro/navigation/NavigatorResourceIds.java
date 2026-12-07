/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.content.res.Configuration;
import android.content.res.Resources;
import java.util.HashMap;
import java.util.Map;

/** Activity-owned name resolution only; never retains a View or a themed resource value. */
final class NavigatorResourceIds {
    private static final int MAX_ENTRIES = 64;
    private final Map<String, Map<String, Integer>> ids = new HashMap<>();
    private int entryCount;
    private Resources owner;
    private Configuration configuration;
    private String packageName;

    /** Called only by the owning controller on its main thread. */
    int resolve(Resources resources, String targetPackage, String type, String name) {
        Configuration current = resources.getConfiguration();
        if (owner != resources || !targetPackage.equals(packageName)
                || configuration == null || !configuration.equals(current)) {
            ids.clear();
            entryCount = 0;
            owner = resources;
            packageName = targetPackage;
            // Resources may mutate its Configuration in place when density/night mode changes.
            configuration = new Configuration(current);
        }
        Map<String, Integer> byName = ids.get(type);
        Integer known = byName == null ? null : byName.get(name);
        if (known != null) return known;
        int resolved = resources.getIdentifier(name, type, targetPackage);
        // A late-loaded resource can become available later. Exceptions also remain uncached.
        if (resolved != 0 && entryCount < MAX_ENTRIES) {
            if (byName == null) {
                byName = new HashMap<>();
                ids.put(type, byName);
            }
            byName.put(name, resolved);
            entryCount++;
        }
        return resolved;
    }
}
