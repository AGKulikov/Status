/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dezz.status.widget.launcher.LauncherIconResolver;
import dezz.status.widget.launcher.panels.PanelEditScheduler;
import dezz.status.widget.launcher.routes.FavoriteRouteConfig;
import dezz.status.widget.launcher.routes.FavoriteRoutesConfigStore;
import dezz.status.widget.launcher.routes.FavoriteRoutesPanelView;
import dezz.status.widget.launcher.routes.RouteDestinationParser;
import dezz.status.widget.settings.AppleColorPickerDialog;
import dezz.status.widget.settings.SettingsBackNavigation;
import dezz.status.widget.settings.SettingsDialogBuilder;
import dezz.status.widget.settings.SettingsEditorLayout;
import dezz.status.widget.settings.SettingsSection;
import dezz.status.widget.settings.SettingsStyle;
import dezz.status.widget.settings.VectorIconPickerDialog;

/** One profile-scoped draft for the favorites displayed while guidance is idle. */
public final class FavoriteRoutesSettingsActivity extends SettingsLauncherProfileActivity {
    private interface IntChange { void set(int value); }

    private static final String STATE_ROUTE = "favorite.selected";

    private Preferences preferences;
    private FavoriteRoutesConfigStore store;
    private final List<FavoriteRouteConfig> routes = new ArrayList<>();
    private LinearLayout listHost;
    private TextView selectionCount;
    private LinearLayout editorHost;
    private FrameLayout previewHost;
    @Nullable private FavoriteRouteConfig selected;
    @Nullable private FavoriteRoutesPanelView preview;
    @Nullable private PanelEditScheduler editScheduler;

    @Override public View settingsPreview() { return previewHost; }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = createLauncherPreferences(true);
        store = new FavoriteRoutesConfigStore(preferences);
        routes.addAll(store.load());
        editScheduler = PanelEditScheduler.onMainThread(this::applyPreviewState, () -> {
            store.save(routes);
            rebuildList();
        });
        setTitle("Избранные маршруты");
        View content = buildScreen();
        setContentView(content);
        SettingsBackNavigation.install(this, content);
        if (!routes.isEmpty()) {
            String restored = savedInstanceState == null ? null : savedInstanceState.getString(STATE_ROUTE);
            for (FavoriteRouteConfig route : routes) if (route.id.equals(restored)) selected = route;
            if (selected != null) renderEditor(selected);
        }
        rebuildList();
        rebuildPreview();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        if (selected != null) state.putString(STATE_ROUTE, selected.id);
        super.onSaveInstanceState(state);
    }

    // The user can tap Save before the 180 ms typing debounce has elapsed.
    @Override protected void flushSettingsDraft() {
        if (editScheduler != null) editScheduler.flush();
    }

    @Override
    protected void onStop() {
        if (editScheduler != null) editScheduler.flush();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (editScheduler != null) editScheduler.cancel();
        super.onDestroy();
    }

    @NonNull
    private View buildScreen() {
        ScrollView screen = new ScrollView(this);
        LinearLayout form = column();
        form.setPadding(dp(16), dp(8), dp(16), dp(12));
        screen.addView(form, new ScrollView.LayoutParams(match(), wrap()));

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        MaterialButton add = button("Добавить маршрут");
        add.setSingleLine(true);
        SettingsStyle.button(add, true);
        add.setOnClickListener(v -> chooseRoute());
        toolbar.addView(add, new LinearLayout.LayoutParams(wrap(), wrap()));
        selectionCount = text("", 16, true);
        selectionCount.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        toolbar.addView(selectionCount, new LinearLayout.LayoutParams(0, wrap(), 1f));
        form.addView(SettingsEditorLayout.section(toolbar, SettingsSection.MAIN, "Маршруты"),
                new LinearLayout.LayoutParams(match(), wrap()));
        listHost = column();
        form.addView(listHost, new LinearLayout.LayoutParams(match(), wrap()));

        editorHost = column();
        form.addView(SettingsEditorLayout.section(editorHost, SettingsSection.CONTENT, "Настройка кнопки"),
                new LinearLayout.LayoutParams(match(), wrap()));

        LinearLayout placement = column();
        form.addView(SettingsEditorLayout.section(placement, SettingsSection.POSITION, "Раскладка"),
                new LinearLayout.LayoutParams(match(), wrap()));
        addSlider(placement, "Столбцов в блоке", preferences.launcherFavoriteRoutesColumns.get(),
                1, 6, value -> {
                    preferences.launcherFavoriteRoutesColumns.set(value);
                    rebuildPreview();
                }, "");
        addButton(placement, "Положение блока в настройках навигации", v ->
                startActivity(new Intent(this, NavigationPanelSettingsActivity.class)
                        .putExtra(NavigationPanelSettingsActivity.EXTRA_POSITION, true)));
        addHint(placement, "При активном маршруте место избранных кнопок занимают подсказки навигации.");

        previewHost = new FrameLayout(this);
        previewHost.setContentDescription("Предпросмотр избранных маршрутов");
        previewHost.setBackground(SettingsStyle.rounded(this, Color.rgb(8, 13, 21), 16));
        previewHost.setPadding(dp(10), dp(10), dp(10), dp(10));
        form.addView(previewHost);
        return screen;
    }

    @NonNull private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private void chooseRoute() {
        new SettingsDialogBuilder(this).setTitle("Новый маршрут")
                .setItems(new String[]{"Домой", "Работа", "Другой адрес"}, (dialog, which) -> {
                    if (which == 0) addRoute("Домой", "home");
                    else if (which == 1) addRoute("Работа", "work");
                    else addRoute("Новый маршрут", "navigation");
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void addRoute(@NonNull String title, @NonNull String icon) {
        FavoriteRouteConfig value = store.defaultNew();
        value.title = title;
        value.icon = icon;
        value.normalize();
        routes.add(value);
        persist();
        select(value);
    }

    private void rebuildList() {
        if (listHost == null) return;
        listHost.removeAllViews();
        selectionCount.setText("В избранном " + routes.size());
        if (routes.isEmpty()) {
            addHint(listHost, "Добавьте дом, работу или другой адрес. Кнопки появятся на главном экране.");
            return;
        }
        for (int index = 0; index < routes.size(); index++) {
            FavoriteRouteConfig route = routes.get(index);
            String name = route.title.isEmpty() ? "Без названия" : route.title;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(6), dp(4), dp(6), dp(4));
            row.setBackground(SettingsStyle.row(this, route == selected));
            row.setFocusable(true);
            row.setOnClickListener(v -> select(route));
            MaterialSwitch enabled = new MaterialSwitch(this);
            enabled.setContentDescription("Показывать маршрут " + name);
            enabled.setChecked(route.enabled);
            enabled.setOnCheckedChangeListener((button, checked) -> {
                route.enabled = checked;
                persist();
            });
            row.addView(enabled, new LinearLayout.LayoutParams(wrap(), wrap()));
            LinearLayout labels = column();
            labels.setPadding(dp(10), 0, dp(8), 0);
            TextView title = text(name, 18, true);
            title.setMaxLines(2);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            labels.addView(title);
            String point = route.coordinates.isEmpty() ? route.address : route.coordinates;
            TextView address = text(point.isEmpty() ? "Укажите адрес" : point, 16, false);
            address.setTextColor(SettingsStyle.muted(this));
            address.setSingleLine(true);
            address.setEllipsize(android.text.TextUtils.TruncateAt.END);
            labels.addView(address);
            row.addView(labels, new LinearLayout.LayoutParams(0, wrap(), 1f));

            final int current = index;
            MaterialButton up = SettingsStyle.iconButton(this, R.drawable.ic_fluent_arrow_up, "Поднять " + name);
            MaterialButton down = SettingsStyle.iconButton(this, R.drawable.ic_fluent_arrow_down, "Опустить " + name);
            MaterialButton edit = SettingsStyle.iconButton(this, R.drawable.ic_fluent_edit, "Изменить " + name);
            up.setEnabled(current > 0);
            down.setEnabled(current < routes.size() - 1);
            up.setOnClickListener(v -> move(current, -1));
            down.setOnClickListener(v -> move(current, 1));
            edit.setOnClickListener(v -> select(route));
            row.addView(up);
            row.addView(down);
            row.addView(edit);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(match(), wrap());
            params.bottomMargin = dp(6);
            listHost.addView(row, params);
        }
    }

    private void move(int from, int direction) {
        int to = Math.max(0, Math.min(routes.size() - 1, from + direction));
        if (from == to) return;
        Collections.swap(routes, from, to);
        persist();
        rebuildList();
    }

    private void confirmDelete(@NonNull FavoriteRouteConfig route) {
        new SettingsDialogBuilder(this)
                .setTitle("Удалить маршрут?")
                .setMessage(route.title)
                .setPositiveButton("Удалить", (dialog, which) -> {
                    routes.remove(route);
                    if (selected == route) selected = null;
                    persist();
                    rebuildList();
                    if (selected == null) editorHost.removeAllViews(); else renderEditor(selected);
                    SettingsEditorLayout.showField(listHost);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @dezz.status.widget.settings.SettingsSearchForm(value="renderEditor", choices="routes", inline=true)
    private void select(@NonNull FavoriteRouteConfig route) {
        selected = route;
        renderEditor(route);
        rebuildList();
        SettingsEditorLayout.showField(editorHost);
    }

    private void renderEditor(@NonNull FavoriteRouteConfig route) {
        editorHost.removeAllViews();
        addLabel(editorHost, "Название кнопки");
        EditText title = input("Название кнопки", route.title);
        editorHost.addView(title, fieldLp());
        watch(title, value -> {
            route.title = value;
            persistWithoutList();
        });
        addLabel(editorHost, "Адрес");
        EditText address = input("Москва, Тверская 1", route.address);
        editorHost.addView(address, fieldLp());
        addLabel(editorHost, "Координаты");
        EditText coordinates = input("55.7558,37.6176", route.coordinates);
        editorHost.addView(coordinates, fieldLp());
        addHint(editorHost, "Координаты важнее адреса. Несколько точек укажите через пробел.");
        TextView destinationStatus = text("", 16, false);
        destinationStatus.setTextSize(SettingsStyle.textSp(this));
        SettingsStyle.keep(destinationStatus);
        editorHost.addView(destinationStatus, new LinearLayout.LayoutParams(match(), wrap()));
        Runnable validateDestination = () -> {
            String point = coordinates.getText().toString().trim();
            String addressValue = address.getText().toString().trim();
            if (!point.isEmpty()) {
                try {
                    int count = RouteDestinationParser.coordinateRouteText(point).split("~").length - 1;
                    destinationStatus.setText("Распознано точек — " + count);
                    destinationStatus.setTextColor(SettingsStyle.accent(this));
                } catch (IllegalArgumentException invalid) {
                    destinationStatus.setText("Проверьте формат и диапазон координат");
                    destinationStatus.setTextColor(getColor(R.color.settings_destructive));
                }
            } else if (!addressValue.isEmpty()) {
                destinationStatus.setText("Адрес будет передан выбранному приложению");
                destinationStatus.setTextColor(SettingsStyle.accent(this));
            } else {
                destinationStatus.setText("Укажите адрес или координаты");
                destinationStatus.setTextColor(SettingsStyle.muted(this));
            }
        };
        watch(address, value -> {
            route.address = value;
            persistWithoutList();
            validateDestination.run();
        });
        watch(coordinates, value -> {
            route.coordinates = value;
            persistWithoutList();
            validateDestination.run();
        });
        validateDestination.run();

        addLabel(editorHost, "Открывать в");
        Spinner product = new Spinner(this);
        String[] products = {"Яндекс Навигатор", "Яндекс Карты"};
        product.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, products));
        product.setSelection(route.product == FavoriteRouteConfig.Product.MAPS ? 1 : 0);
        product.setOnItemSelectedListener(new SimpleSelection(position -> {
            FavoriteRouteConfig.Product next = position == 1 ? FavoriteRouteConfig.Product.MAPS
                    : FavoriteRouteConfig.Product.NAVIGATOR;
            if (route.product != next) {
                route.product = next;
                persistWithoutList();
            }
        }));
        editorHost.addView(product, fieldLp());

        MaterialSwitch floating = new MaterialSwitch(this);
        floating.setText("Открывать в плавающем окне");
        floating.setChecked(route.floating);
        floating.setOnCheckedChangeListener((button, checked) -> {
            route.floating = checked;
            persistWithoutList();
        });
        editorHost.addView(floating, new LinearLayout.LayoutParams(match(), wrap()));

        addLabel(editorHost, "Иконка");
        MaterialButton icon = button(LauncherIconResolver.label(route.icon));
        VectorIconPickerDialog.Option currentIcon = VectorIconPickerDialog.find(
                VectorIconPickerDialog.catalog(), route.icon);
        if (currentIcon != null) VectorIconPickerDialog.decorate(icon, currentIcon);
        icon.setOnClickListener(view -> VectorIconPickerDialog.show(this, "Иконка маршрута",
                route.icon, option -> {
                    route.icon = option.key;
                    VectorIconPickerDialog.decorate(icon, option);
                    persistWithoutList();
                }));
        editorHost.addView(icon, fieldLp());

        addSlider(editorHost, "Размер иконки", route.iconSizePx, 24, 180, value -> {
            route.iconSizePx = value;
            previewAndPersist();
        }, " px");
        addSlider(editorHost, "Размер подписи", route.labelSizeSp, 8, 36, value -> {
            route.labelSizeSp = value;
            previewAndPersist();
        }, " sp");
        addColorField(editorHost, "Цвет плитки", route.backgroundColor,
                value -> route.backgroundColor = value);
        addColorField(editorHost, "Цвет иконки", route.iconColor,
                value -> route.iconColor = value);
        addColorField(editorHost, "Цвет текста", route.textColor,
                value -> route.textColor = value);
        MaterialButton delete = button("Удалить маршрут");
        SettingsStyle.button(delete, false);
        delete.setTextColor(getColor(R.color.settings_destructive));
        delete.setOnClickListener(v -> confirmDelete(route));
        editorHost.addView(delete, fieldLp());
    }

    private interface StringChange { void set(@NonNull String value); }

    private void addColorField(@NonNull LinearLayout parent, @NonNull String title,
                               @NonNull String initial, @NonNull StringChange update) {
        MaterialButton button = new MaterialButton(this);
        final String[] value = {initial};
        AppleColorPickerDialog.decorateButton(button, title, value[0]);
        button.setOnClickListener(v -> {
            String original = value[0];
            AppleColorPickerDialog.show(this, title, original,
                    AppleColorPickerDialog.Options.standard(),
                    new AppleColorPickerDialog.Listener() {
                        private void apply(@Nullable String selected) {
                            value[0] = selected == null ? original : selected;
                            update.set(value[0]);
                            AppleColorPickerDialog.decorateButton(button, title, value[0]);
                            previewAndPersist();
                        }

                        @Override public void onPreview(@Nullable String selected) {
                            apply(selected);
                        }

                        @Override public void onSelected(@Nullable String selected) {
                            apply(selected);
                        }
                    });
        });
        parent.addView(button, fieldLp());
    }

    private void persist() {
        store.save(routes);
        rebuildPreview();
    }

    private void persistWithoutList() {
        if (editScheduler != null) editScheduler.request();
    }

    /** Size controls are visual, so repaint them in this callback before the autosave debounce. */
    private void previewAndPersist() {
        applyPreviewState();
        if (editScheduler != null) editScheduler.request();
    }

    private void rebuildPreview() {
        if (previewHost == null) return;
        if (preview == null) {
            previewHost.removeAllViews();
            preview = new FavoriteRoutesPanelView(this, store,
                    Math.max(1, Math.min(6,
                            preferences.launcherFavoriteRoutesColumns.get())));
            preview.setPreviewMode(true);
            previewHost.addView(preview, new FrameLayout.LayoutParams(match(), match()));
        }
        applyPreviewState();
    }

    private void applyPreviewState() {
        if (preview == null) return;
        preview.setColumns(Math.max(1, Math.min(6,
                preferences.launcherFavoriteRoutesColumns.get())));
        preview.setPreviewRoutes(routes);
        SettingsEditorLayout.setPreviewAvailable(previewHost, preview.hasEnabledRoutes());
    }

    private interface TextValue { void set(@NonNull String value); }

    private void watch(@NonNull EditText field, @NonNull TextValue listener) {
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                listener.set(String.valueOf(s).trim());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void addSlider(@NonNull LinearLayout parent, @NonNull String title, int initial,
                           int minimum, int maximum, @NonNull IntChange change,
                           @NonNull String suffix) {
        LinearLayout block = column();
        block.addView(text(title, 16, false), new LinearLayout.LayoutParams(match(), wrap()));
        SeekBar seek = new dezz.status.widget.settings.SettingsSeekBar(this, minimum, 1, suffix);
        seek.setContentDescription(title);
        seek.setMax(maximum - minimum);
        seek.setProgress(Math.max(0, Math.min(maximum - minimum, initial - minimum)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                int selected = progress + minimum;
                if (user) change.set(selected);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        block.addView(seek, new LinearLayout.LayoutParams(match(), wrap()));
        parent.addView(block, new LinearLayout.LayoutParams(match(), wrap()));
    }

    private EditText input(@NonNull String hint, @NonNull String value) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setText(value);
        field.setSingleLine(true);
        return field;
    }

    private LinearLayout.LayoutParams fieldLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), wrap());
        lp.bottomMargin = dp(5);
        return lp;
    }

    private void addLabel(@NonNull LinearLayout parent, @NonNull String value) {
        TextView label = text(value, 14, true);
        label.setPadding(0, dp(8), 0, dp(4));
        parent.addView(label, new LinearLayout.LayoutParams(match(), wrap()));
    }

    private void addHint(@NonNull LinearLayout parent, @NonNull String value) {
        TextView hint = text(value, 13, false);
        hint.setTextColor(SettingsStyle.muted(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), wrap());
        lp.bottomMargin = dp(8);
        parent.addView(hint, lp);
    }

    private void addButton(@NonNull LinearLayout parent, @NonNull String label,
                           @NonNull View.OnClickListener click) {
        MaterialButton button = button(label);
        button.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), wrap());
        lp.topMargin = dp(8);
        parent.addView(button, lp);
    }

    @NonNull private MaterialButton button(@NonNull String value) {
        MaterialButton button = new MaterialButton(this);
        button.setText(value);
        button.setTextSize(13);
        button.setAllCaps(false);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setInsetTop(0);
        button.setInsetBottom(0);
        return button;
    }

    @NonNull private TextView text(@NonNull String value, float size, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(SettingsStyle.ink(this));
        if (bold) text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return text;
    }

    private interface PositionChange { void set(int position); }

    private static final class SimpleSelection implements android.widget.AdapterView.OnItemSelectedListener {
        private final PositionChange change;
        SimpleSelection(@NonNull PositionChange change) { this.change = change; }
        @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                             int position, long id) { change.set(position); }
        @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
    }

    private static int match() { return ViewGroup.LayoutParams.MATCH_PARENT; }
    private static int wrap() { return ViewGroup.LayoutParams.WRAP_CONTENT; }
    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
