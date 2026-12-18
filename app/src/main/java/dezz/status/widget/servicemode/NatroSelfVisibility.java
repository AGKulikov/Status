/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.servicemode;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Durable self selection. A third-party recovery entry never implies that Natro was selected. */
final class NatroSelfVisibility {
    static final String LABEL = "Natro — все экраны, уведомления и функции";
    private static final String RECORDED = "recorded";
    private static final String PREPARED = "prepared";
    private static final String HISTORY = "explicit_history";
    private final Context context;
    private final PackageManager packages;
    private final SharedPreferences baseline;
    private final AppsToHideStorage tracked;

    private static SharedPreferences store(Context context) {
        return dezz.status.widget.backup.BackupPreferences.open(context.createDeviceProtectedStorageContext(),
                "natro_service_mode_self", Context.MODE_PRIVATE);
    }

    // Application.attachBaseContext runs before Context.getApplicationContext is available.
    static boolean recorded(Context context) {
        SharedPreferences state = store(context);
        return state.contains(RECORDED) && !state.contains(PREPARED);
    }

    NatroSelfVisibility(Context context) {
        this.context = context.getApplicationContext();
        packages = context.getPackageManager();
        baseline = store(context);
        tracked = new AppsToHideStorage(context);
    }

    boolean hasBaseline() { return baseline.contains(RECORDED); }
    boolean hasExplicitHistory() { return baseline.contains(HISTORY); }

    boolean apply(boolean hide) throws IOException {
        synchronized (NatroSelfVisibility.class) {
            try (java.io.Closeable lock = ServiceModeRuntime.lock(context)) {
                if (hide) {
                    recordEntries();
                    // A partial PM change still requires a full runtime shutdown and a durable retry.
                    try { setEntries(true); }
                    finally { ServiceModeRuntime.transition(context, true); }
                    return true;
                }
                if (!hasBaseline()) return true;
                // A hidden process may hold inert providers and system bindings. Discard these
                // before retiring the sole recovery record, including after an interrupted retry.
                if (recorded(context)) ServiceModeRuntime.transition(context, false);
                setEntries(false);
                retire();
            }
            try { ServiceModeRuntime.resume(context); }
            catch (IOException | RuntimeException failure) {
                // No wakeup acknowledgement: re-arm a discoverable, retryable recovery record.
                try (java.io.Closeable lock = ServiceModeRuntime.lock(context)) {
                    recordEntries();
                    try { setEntries(true); }
                    finally { ServiceModeRuntime.transition(context, true); }
                }
                throw failure;
            }
            if (!tracked.hasHiddenApps()) KeepAliveService.stop(context);
            else KeepAliveService.start(context);
            return true;
        }
    }

    void reconcileHiddenEntries() throws IOException {
        synchronized (NatroSelfVisibility.class) {
            if (!recorded(context)) return;
            try (java.io.Closeable lock = ServiceModeRuntime.lock(context)) {
                recordEntries();
                setEntries(true);
            }
        }
    }

    /** Query actual app icons and HOME aliases. Do not disable a package or an Android grant. */
    private Set<String> entries() {
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (String category : new String[]{Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_HOME,
                Intent.CATEGORY_LEANBACK_LAUNCHER}) {
            Intent query = new Intent(Intent.ACTION_MAIN).setPackage(context.getPackageName())
                    .addCategory(category);
            for (ResolveInfo item : packages.queryIntentActivities(query,
                    PackageManager.MATCH_DISABLED_COMPONENTS | PackageManager.MATCH_DIRECT_BOOT_AWARE
                    | PackageManager.MATCH_DIRECT_BOOT_UNAWARE)) {
                if (item.activityInfo == null || !context.getPackageName().equals(item.activityInfo.packageName))
                    continue;
                String name = item.activityInfo.name;
                if (name != null && !ServiceModeComponentFactory.recoveryActivity(name)) names.add(name);
            }
        }
        return names;
    }

    private Map<String, Integer> saved() {
        Map<String, Integer> states = new LinkedHashMap<>();
        for (Map.Entry<String, ?> entry : baseline.getAll().entrySet())
            if (entry.getValue() instanceof Integer && !ServiceModeComponentFactory.recoveryActivity(entry.getKey()))
                states.put(entry.getKey(), (Integer) entry.getValue());
        return states;
    }

    private void recordEntries() throws IOException {
        Map<String, Integer> previous = saved();
        boolean existing = hasBaseline();
        boolean history = hasExplicitHistory();
        Set<String> current = entries();
        if (current.isEmpty() && !existing) throw new IOException("Не найдены входы Natro");
        SharedPreferences.Editor edit = baseline.edit();
        for (String name : current) if (!previous.containsKey(name))
            edit.putInt(name, packages.getComponentEnabledSetting(new ComponentName(context, name)));
        // Initial write-ahead states alone do not authorize a future boot to hide anything.
        // Historical journals have no "prepared" flag and retain their existing meaning.
        if (!existing) edit.putBoolean(PREPARED, true);
        if (!edit.putBoolean(RECORDED, true).putBoolean(HISTORY, true).commit()) {
            // Android may change the in-memory map even when writing its XML fails.
            SharedPreferences.Editor undo = baseline.edit();
            for (String name : current) if (!previous.containsKey(name)) undo.remove(name);
            if (!existing) undo.remove(RECORDED).remove(PREPARED);
            if (!history) undo.remove(HISTORY);
            undo.commit();
            throw new IOException("Не сохранён план восстановления Natro");
        }
        if (!tracked.save(Collections.singletonMap(context.getPackageName(), LABEL)))
            throw new IOException("Не сохранён список восстановления Natro");
        if (baseline.contains(PREPARED) && !baseline.edit().remove(PREPARED).commit()) {
            baseline.edit().putBoolean(PREPARED, true).commit();
            throw new IOException("Не подтверждено включение сервисного режима");
        }
    }

    private void setEntries(boolean hide) throws IOException {
        for (Map.Entry<String, Integer> entry : saved().entrySet()) {
            ComponentName component = new ComponentName(context, entry.getKey());
            try { packages.getActivityInfo(component, PackageManager.MATCH_DISABLED_COMPONENTS
                    | PackageManager.MATCH_DIRECT_BOOT_AWARE | PackageManager.MATCH_DIRECT_BOOT_UNAWARE); }
            catch (PackageManager.NameNotFoundException removedByUpdate) { continue; }
            int wanted = hide ? PackageManager.COMPONENT_ENABLED_STATE_DISABLED : entry.getValue();
            packages.setComponentEnabledSetting(component, wanted, PackageManager.DONT_KILL_APP);
            if (packages.getComponentEnabledSetting(component) != wanted)
                throw new IOException("Состояние входа Natro не подтверждено");
        }
    }

    private void retire() throws IOException {
        Map<String, Integer> states = saved();
        if (!tracked.removeAll(Collections.singleton(context.getPackageName())))
            throw new IOException("Не сохранено восстановление Natro");
        boolean prepared = baseline.contains(PREPARED);
        SharedPreferences.Editor edit = baseline.edit().remove(RECORDED).remove(PREPARED);
        for (String name : states.keySet()) edit.remove(name);
        if (!edit.commit()) {
            SharedPreferences.Editor undo = baseline.edit().putBoolean(RECORDED, true);
            if (prepared) undo.putBoolean(PREPARED, true);
            for (Map.Entry<String, Integer> entry : states.entrySet())
                undo.putInt(entry.getKey(), entry.getValue());
            undo.commit();
            tracked.save(Collections.singletonMap(context.getPackageName(), LABEL));
            throw new IOException("Не завершён журнал восстановления Natro");
        }
    }
}
