/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.List;

import dezz.status.widget.settings.SettingsAppearance;
import dezz.status.widget.settings.SettingsEditorLayout;
import dezz.status.widget.settings.SettingsSection;
import dezz.status.widget.settings.SettingsStyle;
import dezz.status.widget.launcher.LauncherLayoutStore;
import dezz.status.widget.launcher.panels.PanelElementConfigStore;
import dezz.status.widget.launcher.panels.PanelEditScheduler;

/** Visual, code-free editor for the functional elements placed inside HOME panels. */
public final class PanelElementSettingsActivity extends dezz.status.widget.settings.SettingsActivity {
    public static final String EXTRA_PANEL_ID =
            "dezz.status.widget.extra.PANEL_ELEMENT_SETTINGS_ID";
    private Preferences preferences;
    private PanelElementConfigStore store;
    private LinearLayout editor;
    private MaterialButton appsTab, clockTab;
    private FrameLayout previewHost;
    @Override public View settingsPreview(){return previewHost;}
    @NonNull private String selectedPanel = LauncherLayoutStore.APPS;
    @Nullable private PanelElementConfigStore.Panel current;
    @Nullable private PanelEditScheduler editScheduler;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = new Preferences(this);
        store = new PanelElementConfigStore(preferences);
        editScheduler = PanelEditScheduler.onMainThread(this::renderPreview, () -> {
            PanelElementConfigStore.Panel panel = current;
            if (panel != null) store.save(panel);
        });
        String requestedPanel = savedInstanceState == null ? getIntent().getStringExtra(EXTRA_PANEL_ID)
                : savedInstanceState.getString(EXTRA_PANEL_ID);
        if (LauncherLayoutStore.NAVIGATION.equals(requestedPanel)
                || LauncherLayoutStore.ACTIONS.equals(requestedPanel)) {
            // Old shortcuts now lead directly to the editor that owns the grid. Close this
            // empty draft before forwarding, so the child cannot save into a dead parent.
            Intent destination = new Intent(this, LauncherLayoutStore.ACTIONS.equals(requestedPanel)
                    ? LauncherShortcutSettingsActivity.class : NavigationPanelSettingsActivity.class);
            destination.putExtras(getIntent());
            destination.removeExtra(EXTRA_PANEL_ID);
            finish();
            startActivity(destination);
            return;
        }
        String focus = getIntent().getStringExtra(SettingsAppearance.EXTRA_FOCUS);
        if (LauncherLayoutStore.CLOCK.equals(requestedPanel)
                || "Часы".equals(focus) || "Показывать часы на главном экране".equals(focus)) {
            selectedPanel = LauncherLayoutStore.CLOCK;
        }
        setTitle("Элементы главного экрана");
        View screen = buildContent();
        setContentView(screen);
        dezz.status.widget.settings.SettingsBackNavigation.install(this, screen);
        showPanel(selectedPanel);
    }

    @Override
    protected void onStop() {
        if (editScheduler != null) editScheduler.flush();
        super.onStop();
    }

    @Override protected void flushSettingsDraft() { if (editScheduler != null) editScheduler.flush(); }

    @Override
    protected void onDestroy() {
        if (editScheduler != null) editScheduler.cancel();
        super.onDestroy();
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(EXTRA_PANEL_ID, selectedPanel);
    }

    @NonNull
    private View buildContent() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(4), dp(16), dp(8));

        HorizontalScrollView picker = new HorizontalScrollView(this);
        picker.setScrollbarFadingEnabled(false);
        LinearLayout navigation = new LinearLayout(this);
        navigation.setGravity(Gravity.CENTER_VERTICAL);
        navigation.setPadding(0, 0, 0, dp(8));
        picker.addView(navigation);
        appsTab = panelButton(navigation, "Приложения", v -> showPanel(LauncherLayoutStore.APPS));
        clockTab = panelButton(navigation, "Часы", v -> showPanel(LauncherLayoutStore.CLOCK));
        MaterialButton actions = panelButton(navigation, "Иконки и действия", v ->
                startActivity(new Intent(this, LauncherShortcutSettingsActivity.class)));
        SettingsStyle.button(actions, false);
        root.addView(picker, new LinearLayout.LayoutParams(match(), wrap()));

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(0, 0, dp(12), dp(16));
        scroll.addView(form, new ScrollView.LayoutParams(match(), wrap()));
        editor = new LinearLayout(this);
        editor.setOrientation(LinearLayout.VERTICAL);
        form.addView(SettingsEditorLayout.section(editor, SettingsSection.MAIN));
        previewHost = new FrameLayout(this);
        previewHost.setContentDescription("Предпросмотр блока");
        previewHost.setBackground(SettingsStyle.rounded(this, Color.rgb(12, 17, 25), 16));
        previewHost.setPadding(dp(14), dp(14), dp(14), dp(14));
        form.addView(previewHost);
        root.addView(scroll, new LinearLayout.LayoutParams(match(), 0, 1));
        return root;
    }

    private MaterialButton panelButton(LinearLayout parent, String title, View.OnClickListener click) {
        MaterialButton button = new MaterialButton(this);
        button.setText(title);
        button.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(wrap(), wrap());
        lp.setMarginEnd(dp(8));
        parent.addView(button, lp);
        return button;
    }

    private void showPanel(@NonNull String panelId) {
        if (editScheduler != null) editScheduler.flush();
        boolean switched = !selectedPanel.equals(panelId);
        selectedPanel = panelId;
        current = store.load(panelId);
        SettingsStyle.tab(appsTab, LauncherLayoutStore.APPS.equals(panelId));
        SettingsStyle.tab(clockTab, LauncherLayoutStore.CLOCK.equals(panelId));
        renderEditor();
        renderPreview();
        if (switched) SettingsEditorLayout.showField(editor);
    }

    private void renderEditor() {
        PanelElementConfigStore.Panel panel = current;
        if (panel == null) return;
        editor.removeAllViews();
        addPanelVisibilitySwitch(editor, panel.id);
        if (LauncherLayoutStore.APPS.equals(panel.id)) {
            addColumnsControl(editor, "Столбцов приложений", preferences.launcherAppsColumns, 1, 6);
            MaterialButton favorites = new MaterialButton(this);
            favorites.setAllCaps(false);
            favorites.setText("Добавить, убрать и переставить приложения…");
            favorites.setOnClickListener(v -> startActivity(
                    new Intent(this, FavoriteAppsSettingsActivity.class)));
            editor.addView(favorites, buttonLp());
        }
        List<PanelElementConfigStore.Element> enabled = panel.enabled();
        if (enabled.isEmpty()) addHint(editor, "Добавьте хотя бы один элемент, чтобы блок отображался.");
        for (PanelElementConfigStore.Element element : enabled) addElementEditor(panel, element);

        MaterialButton add = new MaterialButton(this);
        add.setAllCaps(false);
        add.setText("＋ Добавить элемент");
        add.setOnClickListener(v -> showAddDialog());
        editor.addView(add, buttonLp());

        MaterialButton reset = new MaterialButton(this);
        reset.setAllCaps(false);
        reset.setText("Вернуть состав и размеры по умолчанию");
        reset.setOnClickListener(v -> new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle("Сбросить этот блок?")
                .setMessage("Положение и размер самого блока сохранятся.")
                .setPositiveButton("Сбросить", (dialog, which) -> {
                    store.reset(panel.id);
                    showPanel(panel.id);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show());
        editor.addView(reset, buttonLp());
    }

    private void addPanelVisibilitySwitch(@NonNull LinearLayout parent,
                                          @NonNull String panelId) {
        final Preferences.Bool preference;
        final String title;
        if (LauncherLayoutStore.APPS.equals(panelId)) {
            preference = preferences.launcherAppsVisible;
            title = "Показывать приложения на главном экране";
        } else if (LauncherLayoutStore.CLOCK.equals(panelId)) {
            preference = preferences.launcherClockVisible;
            title = "Показывать часы на главном экране";
        } else {
            return;
        }
        MaterialSwitch visible = new MaterialSwitch(this);
        visible.setText(title);
        visible.setTextSize(16);
        visible.setMinHeight(dp(52));
        visible.setChecked(preference.get());
        visible.setOnCheckedChangeListener((button, checked) -> {
            preference.set(checked);
            renderPreview();
        });
        parent.addView(visible, new LinearLayout.LayoutParams(match(), wrap()));
    }

    private void addElementEditor(@NonNull PanelElementConfigStore.Panel panel,
            @NonNull PanelElementConfigStore.Element element) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(10), dp(14), dp(10));
        card.setBackground(SettingsStyle.rounded(this, SettingsStyle.input(this), 12));

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        PanelElementConfigStore.Definition definition =
                PanelElementConfigStore.definition(panel.id, element.id);
        TextView label = new TextView(this);
        label.setText(definition == null ? element.id : definition.label);
        label.setTextSize(16);
        label.setTypeface(android.graphics.Typeface.DEFAULT,
                android.graphics.Typeface.BOLD);
        heading.addView(label, new LinearLayout.LayoutParams(0, wrap(), 1f));
        heading.addView(smallButton("▲", v -> move(element.id, -1)));
        heading.addView(smallButton("▼", v -> move(element.id, 1)));
        heading.addView(smallButton("Убрать", v -> {
            panel.setEnabled(element.id, false);
            saveAndRender(true);
        }));
        card.addView(heading, new LinearLayout.LayoutParams(match(), wrap()));

        LinearLayout scaleRow = new LinearLayout(this);
        scaleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView scaleLabel = new TextView(this);
        scaleLabel.setText("Размер");
        SeekBar scale = new dezz.status.widget.settings.SettingsSeekBar(this, PanelElementConfigStore.MIN_SCALE, 1, "%");
        scale.setMax(PanelElementConfigStore.MAX_SCALE - PanelElementConfigStore.MIN_SCALE);
        scale.setProgress(element.scalePercent - PanelElementConfigStore.MIN_SCALE);
        scale.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean user) {
                int selected = PanelElementConfigStore.MIN_SCALE + progress;
                if (user) {
                    panel.setScale(element.id, selected);
                    if (editScheduler != null) editScheduler.request();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        scaleRow.addView(scaleLabel, new LinearLayout.LayoutParams(wrap(), wrap()));
        scaleRow.addView(scale, new LinearLayout.LayoutParams(0, dp(42), 1f));
        card.addView(scaleRow);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), wrap());
        lp.topMargin = dp(10);
        editor.addView(card, lp);
    }

    private void move(@NonNull String elementId, int delta) {
        PanelElementConfigStore.Panel panel = current;
        if (panel == null) return;
        panel.move(elementId, delta);
        saveAndRender(true);
    }

    private void showAddDialog() {
        PanelElementConfigStore.Panel panel = current;
        if (panel == null) return;
        List<PanelElementConfigStore.Definition> hidden = new ArrayList<>();
        for (PanelElementConfigStore.Definition definition :
                PanelElementConfigStore.definitions(panel.id)) {
            if (!panel.isEnabled(definition.id)) hidden.add(definition);
        }
        if (hidden.isEmpty()) {
            Toast.makeText(this, "Все доступные элементы уже добавлены", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[hidden.size()];
        for (int index = 0; index < hidden.size(); index++) labels[index] = hidden.get(index).label;
        new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle("Добавить элемент")
                .setItems(labels, (dialog, which) -> {
                    panel.setEnabled(hidden.get(which).id, true);
                    saveAndRender(true);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void saveAndRender(boolean editorToo) {
        PanelElementConfigStore.Panel panel = current;
        if (panel == null) return;
        store.save(panel);
        if (editorToo) renderEditor();
        renderPreview();
    }

    private void renderPreview() {
        PanelElementConfigStore.Panel panel = current;
        if (panel == null || previewHost == null) return;
        previewHost.removeAllViews();
        LinearLayout preview = new LinearLayout(this);
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setGravity(Gravity.CENTER);
        for (PanelElementConfigStore.Element element : panel.enabled()) {
            TextView value = new TextView(this);
            value.setGravity(Gravity.CENTER);
            value.setText(previewText(element.id));
            value.setTextColor(element.id.equals(PanelElementConfigStore.CLOCK_DATE)
                    ? Color.LTGRAY : Color.WHITE);
            value.setTextSize(basePreviewSp(element.id)
                    * element.scalePercent / 100f);
            value.setTypeface(android.graphics.Typeface.DEFAULT,
                    isPrimary(element.id) ? android.graphics.Typeface.BOLD
                            : android.graphics.Typeface.NORMAL);
            int verticalPadding = Math.max(dp(3), dp(8) * element.scalePercent / 100);
            value.setPadding(dp(6), verticalPadding, dp(6), verticalPadding);
            preview.addView(value, new LinearLayout.LayoutParams(match(), wrap()));
        }
        if (preview.getChildCount() == 0) {
            TextView empty = new TextView(this);
            empty.setText("Блок пуст");
            empty.setGravity(Gravity.CENTER);
            empty.setTextColor(Color.LTGRAY);
            preview.addView(empty, new LinearLayout.LayoutParams(match(), match()));
        }
        previewHost.addView(preview, new FrameLayout.LayoutParams(match(), match()));
    }

    private void addColumnsControl(@NonNull LinearLayout parent, @NonNull String title,
            @NonNull Preferences.Int preference, int minimum, int maximum) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = new TextView(this);
        label.setText(title);
        label.setTextSize(15);
        SeekBar seek = new dezz.status.widget.settings.SettingsSeekBar(this, minimum, 1, "");
        seek.setMax(maximum - minimum);
        seek.setProgress(Math.max(0, Math.min(maximum - minimum, preference.get() - minimum)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean user) {
                int selected = minimum + progress;
                if (user) preference.set(selected);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        row.addView(label, new LinearLayout.LayoutParams(0, wrap(), .42f));
        row.addView(seek, new LinearLayout.LayoutParams(0, dp(44), .58f));
        parent.addView(row, new LinearLayout.LayoutParams(match(), wrap()));
    }

    @NonNull private MaterialButton smallButton(@NonNull String text,
            @NonNull View.OnClickListener listener) {
        MaterialButton button = new MaterialButton(this);
        button.setAllCaps(false);
        button.setText(text);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        // MaterialButton 1.12 exposes only vertical inset setters. Horizontal compactness is
        // controlled by the normal padding/min-width APIs below.
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setPadding(dp(9), 0, dp(9), 0);
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(wrap(), wrap());
        lp.leftMargin = dp(4);
        button.setLayoutParams(lp);
        return button;
    }

    private static boolean isPrimary(@NonNull String id) {
        return PanelElementConfigStore.CLOCK_TIME.equals(id)
                || PanelElementConfigStore.APPS_HEADING.equals(id);
    }

    @NonNull private static String previewText(@NonNull String elementId) {
        if (PanelElementConfigStore.APPS_HEADING.equals(elementId)) return "Избранное";
        if (PanelElementConfigStore.APPS_GRID.equals(elementId)) return "▣   ▣   ▣\nПриложения";
        if (PanelElementConfigStore.CLOCK_TIME.equals(elementId)) return "14:56";
        if (PanelElementConfigStore.CLOCK_DATE.equals(elementId)) return "среда, 22 июля";
        return elementId;
    }

    private static float basePreviewSp(@NonNull String elementId) {
        if (PanelElementConfigStore.CLOCK_TIME.equals(elementId)) return 46f;
        if (PanelElementConfigStore.CLOCK_DATE.equals(elementId)) return 17f;
        return 18f;
    }

    private void addHint(@NonNull LinearLayout parent, @NonNull String value) {
        TextView hint = new TextView(this);
        hint.setText(value);
        hint.setTextSize(13);
        hint.setAlpha(.7f);
        hint.setPadding(0, dp(2), 0, dp(8));
        parent.addView(hint, new LinearLayout.LayoutParams(match(), wrap()));
    }

    @NonNull private LinearLayout.LayoutParams buttonLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), wrap());
        lp.topMargin = dp(7);
        return lp;
    }

    private static int match() { return ViewGroup.LayoutParams.MATCH_PARENT; }
    private static int wrap() { return ViewGroup.LayoutParams.WRAP_CONTENT; }
    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
