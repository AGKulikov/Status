/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package dezz.status.widget;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.AsyncTask;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import android.text.Editable;
import android.text.TextWatcher;
import dezz.status.widget.settings.SettingsActivity;
import dezz.status.widget.settings.SettingsStyle;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import dezz.status.widget.databinding.ActivityAppSelectionBinding;
import dezz.status.widget.ha.HaBrickConfig;
import dezz.status.widget.ha.HaBrickConfigStore;

public class AppSelectionActivity extends SettingsActivity {
    private static final String TAG = "AppSelectionActivity";

    /** SharedPreferences key (StringSet) of the brick-specific or global hide list to edit. */
    public static final String EXTRA_PREF_KEY = "prefKey";
    /** Optional id of one custom MAIN/status-row element whose JSON hide list is edited. */
    public static final String EXTRA_MAIN_BRICK_ID = "mainBrickId";
    /** Optional pre-formatted toolbar title. */
    public static final String EXTRA_TITLE = "title";

    private ActivityAppSelectionBinding binding;
    private Preferences prefs;
    @Nullable private String mainBrickId;
    @Nullable private Preferences.StringSet target;
    private Set<String> selected = new HashSet<>();
    private final List<AppEntry> apps = new ArrayList<>();
    private final List<AppEntry> filteredApps = new ArrayList<>();
    private AppAdapter adapter;
    private boolean loaded;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        try {
            EdgeToEdge.enable(this);
        } catch (Throwable t) {
            Log.w(TAG, "EdgeToEdge.enable failed", t);
        }
        super.onCreate(savedInstanceState);
        try {
            binding = ActivityAppSelectionBinding.inflate(getLayoutInflater());
            binding.getRoot().setBackgroundColor(SettingsStyle.background(this));
            setContentView(binding.getRoot());

            String customTitle = getIntent().getStringExtra(EXTRA_TITLE);
            String title = customTitle == null || customTitle.isEmpty()
                    ? "Где скрывать строку состояния" : customTitle;
            dezz.status.widget.settings.SettingsBackNavigation.install(this, binding.getRoot(),
                    title, this::finish);

            prefs = new Preferences(this);
            String prefKey = getIntent().getStringExtra(EXTRA_PREF_KEY);
            mainBrickId = getIntent().getStringExtra(EXTRA_MAIN_BRICK_ID);
            if (prefKey != null && mainBrickId != null) {
                throw new IllegalArgumentException("Specify one hide-list owner");
            }
            if (prefKey != null && !prefs.isHideListKey(prefKey)) {
                throw new IllegalArgumentException("Недопустимый список приложений: " + prefKey);
            }
            if (mainBrickId == null) {
                target = prefKey != null
                        ? new Preferences.StringSet(prefs, prefKey) : prefs.hideInPackages;
                selected = target.get();
            } else {
                target = null;
                selected = loadMainBrickTargets(mainBrickId);
            }
            adapter = new AppAdapter();
            binding.appList.setLayoutManager(new LinearLayoutManager(this));
            binding.appList.setAdapter(adapter);

            binding.appSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) { filterApps(); }
                @Override public void afterTextChanged(Editable value) {}
            });
            new LoadAppsTask().execute();
        } catch (Throwable t) {
            Log.e(TAG, "AppSelectionActivity onCreate failed", t);
            showFatalErrorDialog(t);
        }
    }

    private void showFatalErrorDialog(@NonNull Throwable t) {
        try {
            new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent()
                    .setTitle(R.string.app_selection_load_failed_title)
                    .setMessage(getString(R.string.app_selection_load_failed_message,
                            describeThrowable(t)))
                    .setCancelable(false)
                    .setPositiveButton(android.R.string.ok, (d, w) -> finish())
                    .show();
        } catch (Throwable inner) {
            Log.e(TAG, "Failed to show error dialog", inner);
            finish();
        }
    }

    private void showLoadErrorDialog(@NonNull Throwable t) {
        try {
            new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent()
                    .setTitle(R.string.app_selection_load_failed_title)
                    .setMessage(getString(R.string.app_selection_load_failed_message,
                            describeThrowable(t)))
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        } catch (Throwable inner) {
            Log.e(TAG, "Failed to show error dialog", inner);
        }
    }

    private static String describeThrowable(@NonNull Throwable t) {
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = root.getMessage();
        String name = root.getClass().getSimpleName();
        return message != null && !message.isEmpty() ? name + ": " + message : name;
    }

    private void filterApps() {
        String query = binding.appSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        filteredApps.clear();
        for (AppEntry entry : apps) {
            if (entry.label.toLowerCase(Locale.ROOT).contains(query)
                    || entry.packageName.toLowerCase(Locale.ROOT).contains(query)) {
                filteredApps.add(entry);
            }
        }
        adapter.notifyDataSetChanged();
        updateCount();
    }

    private void updateCount() {
        binding.appSelectionCount.setText(!loaded ? "Загрузка приложений…"
                : filteredApps.isEmpty() ? "Приложения не найдены"
                : "Скрывать в отмеченных приложениях · выбрано " + selected.size());
    }

    private void toggle(AppEntry entry, AppViewHolder holder) {
        boolean checked = !selected.contains(entry.packageName);
        Set<String> next = new HashSet<>(selected);
        if (checked) next.add(entry.packageName);
        else next.remove(entry.packageName);
        // Only user actions write to the draft. Never overwrite a parent or a cancelled draft on pause.
        if (mainBrickId != null) {
            if (!saveMainBrickTargets(mainBrickId, next)) {
                showLoadErrorDialog(new IllegalStateException("Не удалось обновить исключения индикатора"));
                return;
            }
        } else if (target != null) {
            target.set(next);
        }
        selected = next;
        showSelection(holder, checked);
        updateCount();
    }

    private void showSelection(AppViewHolder holder, boolean checked) {
        holder.checkBox.setChecked(checked);
        holder.itemView.setSelected(checked);
        holder.itemView.setBackground(SettingsStyle.row(this, checked));
    }

    @NonNull
    private Set<String> loadMainBrickTargets(@NonNull String brickId) {
        for (HaBrickConfig config : new HaBrickConfigStore(prefs).loadMain()) {
            if (brickId.equals(config.id)) return new HashSet<>(config.hideInPackages);
        }
        throw new IllegalArgumentException("Элемент строки не найден: " + brickId);
    }

    private boolean saveMainBrickTargets(@NonNull String brickId,
                                      @NonNull Set<String> targets) {
        HaBrickConfigStore store = new HaBrickConfigStore(prefs);
        List<HaBrickConfig> configs = store.loadMain();
        for (HaBrickConfig config : configs) {
            if (!brickId.equals(config.id)) continue;
            config.hideInPackages.clear();
            config.hideInPackages.addAll(targets);
            try {
                store.saveMain(configs);
                return true;
            } catch (Exception error) {
                Log.e(TAG, "Could not save MAIN element hide targets", error);
            }
            return false;
        }
        return false;
    }

    private class LoadAppsTask extends AsyncTask<Void, Void, List<AppEntry>> {
        @Nullable private Throwable error;

        @Override
        protected List<AppEntry> doInBackground(Void... voids) {
            try {
                return loadApps();
            } catch (Throwable t) {
                Log.e(TAG, "Failed to load installed apps", t);
                error = t;
                return Collections.emptyList();
            }
        }

        private List<AppEntry> loadApps() {
            PackageManager pm = getPackageManager();
            List<ResolveInfo> launchableApps = safeQueryIntentActivities(pm, Intent.CATEGORY_LAUNCHER);
            // Home screens / launchers usually only declare CATEGORY_HOME, so they wouldn't appear
            // in the list above — query them separately.
            List<ResolveInfo> homeApps = safeQueryIntentActivities(pm, Intent.CATEGORY_HOME);

            List<AppEntry> result = new ArrayList<>(launchableApps.size() + homeApps.size() + 2);
            String selfPackage = getPackageName();
            HashSet<String> seen = new HashSet<>();
            addLauncherHomeEntry(pm, seen, result);
            addNavigatorWindowEntry(seen, result);
            collectEntries(pm, launchableApps, selfPackage, seen, result);
            collectEntries(pm, homeApps, selfPackage, seen, result);

            try {
                Collator collator = Collator.getInstance(Locale.getDefault());
                collator.setStrength(Collator.PRIMARY);
                Collections.sort(result, (a, b) -> collator.compare(a.label, b.label));
            } catch (Throwable t) {
                Log.w(TAG, "Failed to sort app list", t);
            }
            return result;
        }

        /**
         * The package picker deliberately excludes our settings package. Add only the actual
         * HOME surface back as a synthetic target, so choosing it cannot hide elements while the
         * user is editing those same settings.
         */
        private void addLauncherHomeEntry(PackageManager pm, HashSet<String> seen,
                                          List<AppEntry> result) {
            if (!seen.add(StatusBarSurfaceContext.LAUNCHER_HOME)) return;
            Drawable icon = null;
            try {
                icon = getApplicationInfo().loadIcon(pm);
            } catch (RuntimeException error) {
                Log.w(TAG, "Could not load HOME icon", error);
            }
            result.add(new AppEntry(StatusBarSurfaceContext.LAUNCHER_HOME,
                    getString(R.string.app_selection_launcher_home), icon));
        }

        /** Adds the floating ECARX surface separately from the normal Yandex package entry. */
        private void addNavigatorWindowEntry(HashSet<String> seen, List<AppEntry> result) {
            if (!seen.add(StatusBarSurfaceContext.NAVIGATOR_WINDOW)) return;
            Drawable icon = ContextCompat.getDrawable(
                    AppSelectionActivity.this, R.drawable.ic_launcher_navigation);
            result.add(new AppEntry(StatusBarSurfaceContext.NAVIGATOR_WINDOW,
                    getString(R.string.app_selection_navigator_window), icon));
        }

        private List<ResolveInfo> safeQueryIntentActivities(PackageManager pm, String category) {
            try {
                Intent intent = new Intent(Intent.ACTION_MAIN, null);
                intent.addCategory(category);
                List<ResolveInfo> list = pm.queryIntentActivities(intent, 0);
                return list != null ? list : Collections.emptyList();
            } catch (Throwable t) {
                Log.w(TAG, "queryIntentActivities failed for " + category, t);
                return Collections.emptyList();
            }
        }

        private void collectEntries(PackageManager pm, List<ResolveInfo> source,
                                    String selfPackage, HashSet<String> seen,
                                    List<AppEntry> result) {
            for (ResolveInfo info : source) {
                try {
                    if (info == null || info.activityInfo == null) {
                        continue;
                    }
                    String pkg = info.activityInfo.packageName;
                    if (pkg == null || pkg.equals(selfPackage) || !seen.add(pkg)) {
                        continue;
                    }
                    String label;
                    try {
                        CharSequence raw = info.loadLabel(pm);
                        label = raw != null ? raw.toString() : pkg;
                    } catch (Throwable t) {
                        Log.w(TAG, "loadLabel failed for " + pkg, t);
                        label = pkg;
                    }
                    Drawable icon = null;
                    try {
                        icon = info.loadIcon(pm);
                    } catch (Throwable t) {
                        Log.w(TAG, "loadIcon failed for " + pkg, t);
                    }
                    result.add(new AppEntry(pkg, label, icon));
                } catch (Throwable t) {
                    Log.w(TAG, "Skipping bad ResolveInfo", t);
                }
            }
        }

        @Override
        protected void onPostExecute(List<AppEntry> result) {
            if (isDestroyed() || isFinishing()) return;
            showApps(result);
            if (error != null) {
                showLoadErrorDialog(error);
            }
        }
    }

    void showApps(List<AppEntry> result) {
        loaded = true;
        apps.clear();
        apps.addAll(result);
        filterApps();
        binding.appSelectionProgress.setVisibility(View.GONE);
    }

    static final class AppEntry {
        final String packageName;
        final String label;
        final Drawable icon;

        AppEntry(String packageName, String label, Drawable icon) {
            this.packageName = packageName;
            this.label = label;
            this.icon = icon;
        }
    }

    private final class AppAdapter extends RecyclerView.Adapter<AppViewHolder> {
        @NonNull
        @Override
        public AppViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.app_selection_item, parent, false);
            return new AppViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull AppViewHolder holder, int position) {
            AppEntry entry = filteredApps.get(position);
            holder.icon.setImageDrawable(entry.icon);
            holder.name.setText(entry.label);
            dezz.status.widget.settings.SettingsAppearance.apply(AppSelectionActivity.this, holder.itemView);
            holder.name.setTextColor(SettingsStyle.ink(AppSelectionActivity.this));
            showSelection(holder, selected.contains(entry.packageName));
            holder.itemView.setOnClickListener(v -> toggle(entry, holder));
        }

        @Override
        public int getItemCount() {
            return filteredApps.size();
        }
    }

    private static final class AppViewHolder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView name;
        final CheckBox checkBox;

        AppViewHolder(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.appIcon);
            name = itemView.findViewById(R.id.appName);
            checkBox = itemView.findViewById(R.id.appCheckBox);
        }
    }
}
