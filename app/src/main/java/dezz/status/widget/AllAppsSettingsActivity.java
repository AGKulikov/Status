/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dezz.status.widget.launcher.LauncherAppCatalog;
import dezz.status.widget.settings.SettingsAppearance;
import dezz.status.widget.settings.SettingsBackNavigation;
import dezz.status.widget.settings.SettingsStyle;

/** One editor for three independent catalogs. Driver HOME and its side panel share a list. */
public class AllAppsSettingsActivity extends dezz.status.widget.settings.SettingsActivity {
    private interface IntSetter { void set(int value); }

    protected boolean passengerPanel() { return false; }
    protected boolean passengerHome() { return false; }
    private String profileTitle() {
        if (passengerPanel()) return "Приложения боковой панели пассажира";
        if (passengerHome()) return "Приложения рабочего стола пассажира";
        return "Все приложения водителя";
    }
    // A single catalog is not a multi-section form. Keep the list full width.
    @Override protected boolean usesEditorSections() { return false; }
    private Preferences preferences;
    private LinearLayout applications;
    private TextView visibleCount;
    private static final String STATE_GRID_EXPANDED = "allAppsGridExpanded";
    private LinearLayout grid;
    private MaterialButton gridButton;
    private final ExecutorService loader = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "all-apps-settings-catalog");
        thread.setDaemon(true);
        return thread;
    });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = Preferences.forLauncher(this, passengerHome(), true);
        setTitle(profileTitle());
        View content = buildContent();
        if (savedInstanceState != null && savedInstanceState.containsKey(STATE_GRID_EXPANDED)) {
            grid.setVisibility(savedInstanceState.getBoolean(STATE_GRID_EXPANDED) ? View.VISIBLE : View.GONE);
            updateGridSummary();
        }
        setContentView(content);
        SettingsBackNavigation.install(this, content, getTitle().toString(), this::finish);
        loadApplications();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(STATE_GRID_EXPANDED, grid.getVisibility() == View.VISIBLE);
    }

    @Override
    protected void onDestroy() {
        loader.shutdownNow();
        super.onDestroy();
    }

    @NonNull
    private View buildContent() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(26), dp(18), dp(26), dp(32));
        root.setBackgroundColor(SettingsStyle.background(this));
        scroll.addView(root, new ScrollView.LayoutParams(match(), wrap()));

        String scope = passengerPanel() ? "Здесь меняются только приложения боковой панели пассажира."
                : passengerHome() ? "Здесь меняются только приложения рабочего стола пассажира."
                : "Список и сетка общие для рабочего стола и боковой панели водителя.";
        root.addView(text(scope, SettingsStyle.textSp(this), SettingsStyle.muted(this)), rowParams());
        if (passengerHome()) {
            MaterialButton other = new MaterialButton(this);
            other.setText("Приложения боковой панели пассажира");
            other.setIconResource(R.drawable.ic_fluent_arrow_right);
            other.setIconGravity(MaterialButton.ICON_GRAVITY_END);
            other.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            other.setOnClickListener(v -> startActivity(new Intent(this, PassengerAllAppsSettingsActivity.class)));
            root.addView(other, rowParams());
        }

        gridButton = new MaterialButton(this);
        gridButton.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        gridButton.setIconGravity(MaterialButton.ICON_GRAVITY_END);
        root.addView(gridButton, rowParams());
        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        root.addView(grid, rowParams());
        String focus = getIntent().getStringExtra(SettingsAppearance.EXTRA_FOCUS);
        grid.setVisibility("Столбцы".equals(focus) || "Масштаб иконок".equals(focus)
                || "Расстояние между иконками".equals(focus) ? View.VISIBLE : View.GONE);
        gridButton.setOnClickListener(v -> {
            grid.setVisibility(grid.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            updateGridSummary();
        });

        slider(grid, "Столбцы", 3, 8,
                clamp((passengerPanel() ? preferences.passengerAllAppsColumns : preferences.launcherAllAppsColumns).get(), 3, 8), "", value -> {
                    (passengerPanel() ? preferences.passengerAllAppsColumns : preferences.launcherAllAppsColumns).set(value);
                });
        slider(grid, "Масштаб иконок", 60, 180,
                clamp((passengerPanel() ? preferences.passengerAllAppsIconScalePercent : preferences.launcherAllAppsIconScalePercent).get(), 60, 180), "%",
                value -> {
                    (passengerPanel() ? preferences.passengerAllAppsIconScalePercent : preferences.launcherAllAppsIconScalePercent).set(value);
                });
        slider(grid, "Расстояние между иконками", 0, 40,
                clamp((passengerPanel() ? preferences.passengerAllAppsGapPx : preferences.launcherAllAppsGapPx).get(), 0, 40), " px", value -> {
                    (passengerPanel() ? preferences.passengerAllAppsGapPx : preferences.launcherAllAppsGapPx).set(value);
                });

        updateGridSummary();
        root.addView(text("Показывать приложения", 21, SettingsStyle.ink(this)), rowParams());
        visibleCount = text("Загрузка…", 16, SettingsStyle.muted(this));
        root.addView(visibleCount, rowParams());
        applications = new LinearLayout(this);
        applications.setOrientation(LinearLayout.VERTICAL);
        root.addView(applications, rowParams());
        return scroll;
    }

    private void updateGridSummary() {
        int columns = (passengerPanel() ? preferences.passengerAllAppsColumns : preferences.launcherAllAppsColumns).get();
        int scale = (passengerPanel() ? preferences.passengerAllAppsIconScalePercent : preferences.launcherAllAppsIconScalePercent).get();
        int gap = (passengerPanel() ? preferences.passengerAllAppsGapPx : preferences.launcherAllAppsGapPx).get();
        gridButton.setText("Сетка   ·   Столбцы " + clamp(columns, 3, 8)
                + "   ·   Значки " + clamp(scale, 60, 180) + "%   ·   Интервал " + clamp(gap, 0, 40) + " px");
        boolean expanded = grid.getVisibility() == View.VISIBLE;
        gridButton.setIconResource(expanded ? R.drawable.ic_expand_less : R.drawable.ic_expand_more);
        gridButton.setContentDescription((expanded ? "Свернуть. " : "Развернуть. ") + gridButton.getText());
    }

    private void loadApplications() {
        loader.execute(() -> {
            List<LauncherAppCatalog.App> values =
                    LauncherAppCatalog.loadIncludingSystem(this);
            runOnUiThread(() -> renderApplications(values));
        });
    }

    private void renderApplications(@NonNull List<LauncherAppCatalog.App> values) {
        if (isFinishing() || isDestroyed()) return;
        applications.removeAllViews();
        Set<String> hidden = LauncherAppCatalog.hiddenForDisplay(this, preferences, values, passengerPanel());
        for (LauncherAppCatalog.App app : values) {
            MaterialCardView card = new MaterialCardView(this);
            card.setCardBackgroundColor(androidx.core.content.ContextCompat.getColor(this,
                    R.color.settings_group_background));
            card.setRadius(dp(14));
            card.setStrokeColor(androidx.core.content.ContextCompat.getColor(this,
                    R.color.settings_separator));
            card.setStrokeWidth(dp(1));

            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(8), dp(12), dp(8));
            ImageView icon = new ImageView(this);
            icon.setImageDrawable(LauncherAppCatalog.loadIcon(this, app));
            row.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));
            LinearLayout labels = new LinearLayout(this);
            labels.setOrientation(LinearLayout.VERTICAL);
            TextView name = text(app.label, 16, androidx.core.content.ContextCompat.getColor(this,
                    R.color.text_primary));
            TextView component = text(app.component.flattenToShortString(),
                    11, androidx.core.content.ContextCompat.getColor(this, R.color.settings_secondary_text));
            labels.addView(name);
            labels.addView(component);
            LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(
                    0, wrap(), 1f);
            labelsParams.leftMargin = dp(12);
            row.addView(labels, labelsParams);
            MaterialSwitch visible = new MaterialSwitch(this);
            String key = app.component.flattenToString();
            visible.setText(hidden.contains(key) ? "Скрыто" : "В меню");
            visible.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.text_primary));
            visible.setChecked(!hidden.contains(key));
            visible.setContentDescription(app.label);
            visible.setOnCheckedChangeListener((button, checked) -> {
                if (checked) hidden.remove(key);
                else hidden.add(key);
                // The runtime seeds the same policy on its first use. Here it must be
                // persisted only together with an explicit edit to this particular list.
                (passengerPanel() ? preferences.passengerAllAppsHiddenComponents
                        : preferences.launcherAllAppsHiddenComponents).set(hidden);
                (passengerPanel() ? preferences.passengerSystemAppsDefaultApplied
                        : preferences.launcherSystemAppsDefaultApplied).set(true);
                visible.setText(checked ? "В меню" : "Скрыто");
                updateCount(values, hidden);
            });
            visible.setMinimumHeight(dp(52));
            row.addView(visible, new LinearLayout.LayoutParams(wrap(), wrap()));
            row.setBackground(SettingsStyle.row(this, false));
            row.setOnClickListener(view -> visible.toggle());
            card.addView(row);
            // The catalog arrives asynchronously, possibly after the last global-layout style
            // pass. Apply the settings font/colours before this new card can become visible.
            dezz.status.widget.settings.SettingsAppearance.apply(this, card);
            applications.addView(card, rowParams());
        }
        updateCount(values, hidden);
    }

    private void updateCount(@NonNull List<LauncherAppCatalog.App> values, Set<String> hidden) {
        int hiddenCurrent = 0;
        for (LauncherAppCatalog.App app : values) {
            if (hidden.contains(app.component.flattenToString())) hiddenCurrent++;
        }
        visibleCount.setText("Отображается " + (values.size() - hiddenCurrent)
                + " из " + values.size());
    }

    private void slider(@NonNull LinearLayout host, @NonNull String label,
                        int minimum, int maximum, int current, @NonNull String suffix,
                        @NonNull IntSetter setter) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        TextView heading = text(label, SettingsStyle.textSp(this), SettingsStyle.ink(this));
        block.addView(heading);
        SeekBar seek = new dezz.status.widget.settings.SettingsSeekBar(this, minimum, 1, suffix);
        seek.setMax(maximum - minimum);
        seek.setProgress(current - minimum);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress,
                                                    boolean fromUser) {
                int value = minimum + progress;
                if (fromUser) {
                    setter.set(value);
                    updateGridSummary();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        block.addView(seek, new LinearLayout.LayoutParams(match(), dp(42)));
        host.addView(block, rowParams());
    }

    @NonNull
    private TextView text(@NonNull String value, int size, int color) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        return text;
    }

    @NonNull
    private LinearLayout.LayoutParams rowParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(match(), wrap());
        params.topMargin = dp(8);
        return params;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static int match() { return ViewGroup.LayoutParams.MATCH_PARENT; }
    private static int wrap() { return ViewGroup.LayoutParams.WRAP_CONTENT; }
}
