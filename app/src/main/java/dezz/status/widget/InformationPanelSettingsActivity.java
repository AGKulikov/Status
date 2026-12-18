/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget;

import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.List;

import dezz.status.widget.car.CarIntegration;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.launcher.LauncherIconResolver;
import dezz.status.widget.launcher.information.InformationIconPolicy;
import dezz.status.widget.launcher.information.InformationPanelConfig;
import dezz.status.widget.launcher.information.InformationPanelConfigStore;
import dezz.status.widget.launcher.information.InformationPanelView;
import dezz.status.widget.launcher.information.InformationSourcePicker;
import dezz.status.widget.settings.AppleColorPickerDialog;
import dezz.status.widget.settings.SettingsBackNavigation;
import dezz.status.widget.settings.SettingsEditorLayout;
import dezz.status.widget.settings.SettingsSection;
import dezz.status.widget.settings.SettingsStyle;
import dezz.status.widget.settings.VectorIconPickerDialog;

/** Visual editor for the read-only HOME “Information” grid. */
public final class InformationPanelSettingsActivity extends SettingsLauncherProfileActivity {
    private Preferences preferences;
    private InformationPanelConfigStore store;
    private InformationPanelConfig config;
    private CarIntegration carIntegration;
    private InformationPanelView preview;
    private FrameLayout previewHost;
    private LinearLayout itemHost;
    private LinearLayout grid;
    private LinearLayout appearance;

    @Override public View settingsPreview() { return previewHost; }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = createLauncherPreferences(true);
        store = new InformationPanelConfigStore(preferences);
        config = store.load();
        carIntegration = CarIntegrations.get(this);
        setTitle(isPassengerLauncherProfile() ? "Статусы устройств пассажира" : "Статусы устройств");
        View screen = buildScreen();
        setContentView(screen);
        SettingsBackNavigation.install(this, screen, getTitle().toString(), this::finish);
        refreshItems();
        applyPreview();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (preview != null) preview.start();
    }

    @Override
    protected void onStop() {
        if (preview != null) preview.stop();
        super.onStop();
    }

    @NonNull
    private View buildScreen() {
        ScrollView screen = new ScrollView(this);
        LinearLayout controls = column();
        controls.setPadding(dp(16), dp(8), dp(16), dp(12));
        screen.addView(controls, new ScrollView.LayoutParams(match(), wrap()));

        MaterialSwitch visible = new MaterialSwitch(this);
        visible.setText("Показывать блок на главном экране");
        visible.setChecked(preferences.launcherInformationVisible.get());
        visible.setOnCheckedChangeListener((button, checked) ->
                preferences.launcherInformationVisible.set(checked));
        controls.addView(SettingsEditorLayout.section(visible, SettingsSection.MAIN, "Статусы"),
                new LinearLayout.LayoutParams(match(), wrap()));

        MaterialButton add = button("Добавить статус");
        SettingsStyle.button(add, true);
        add.setOnClickListener(v -> new InformationSourcePicker(this, carIntegration,
                this::addSource).show());
        controls.addView(add, new LinearLayout.LayoutParams(match(), wrap()));
        TextView sources = text("Источники — строка состояния, автомобиль и магнитола, Home Assistant, MQTT, Sprut.hub и телефон.", 16, false);
        sources.setTextColor(SettingsStyle.muted(this));
        controls.addView(sources, new LinearLayout.LayoutParams(match(), wrap()));
        itemHost = column();
        controls.addView(itemHost, new LinearLayout.LayoutParams(match(), wrap()));

        grid = column();
        controls.addView(SettingsEditorLayout.section(grid, SettingsSection.CONTENT, "Сетка"),
                new LinearLayout.LayoutParams(match(), wrap()));
        appearance = column();
        controls.addView(SettingsEditorLayout.section(appearance, SettingsSection.APPEARANCE),
                new LinearLayout.LayoutParams(match(), wrap()));
        bindControls();

        MaterialButton reset = button("Сбросить блок");
        reset.setTextColor(getColor(R.color.settings_destructive));
        reset.setOnClickListener(v -> confirmReset());
        controls.addView(SettingsEditorLayout.section(reset, SettingsSection.APPEARANCE),
                new LinearLayout.LayoutParams(wrap(), wrap()));

        previewHost = new FrameLayout(this);
        previewHost.setContentDescription("Предпросмотр информационного блока");
        previewHost.setBackground(SettingsStyle.rounded(this, Color.rgb(8, 13, 21), 16));
        previewHost.setPadding(dp(10), dp(10), dp(10), dp(10));
        preview = new InformationPanelView(this, carIntegration, store);
        previewHost.addView(preview, new FrameLayout.LayoutParams(match(), match()));
        controls.addView(previewHost);
        return screen;
    }

    private void bindControls() {
        grid.removeAllViews();
        appearance.removeAllViews();
        addSeek(grid, "Столбцы", 1, 8, config.columns, value -> {
            config.columns = value;
            changed(true);
        });
        addSeek(grid, "Строки", 1, 12, config.rows, value -> {
            config.rows = value;
            changed(true);
        });
        addSeek(grid, "Отступ внутри, px", 0, 80, config.contentPaddingPx, value -> {
            config.contentPaddingPx = value;
            changed(false);
        });
        addSeek(grid, "Промежуток, px", 0, 48, config.gapPx, value -> {
            config.gapPx = value;
            changed(false);
        });

        MaterialButton background = button("");
        AppleColorPickerDialog.decorateButton(background, "Цвет фона", config.backgroundColor);
        background.setOnClickListener(v -> editBackgroundColor(background));
        appearance.addView(background, new LinearLayout.LayoutParams(match(), wrap()));
        addSeek(appearance, "Прозрачность фона", 0, 255, config.backgroundAlpha, value -> {
            config.backgroundAlpha = value;
            changed(false);
        });
        addSeek(appearance, "Скругление, px", 0, 120, config.cornerRadiusPx, value -> {
            config.cornerRadiusPx = value;
            changed(false);
        });
    }

    private void addSource(@NonNull InformationPanelConfig.Item source) {
        // Pick an available cell without changing the draft until the dialog is accepted.
        InformationPanelConfig candidate = config.copy();
        candidate.add(source);
        InformationPanelConfig.Item added = candidate.find(source.id);
        if (added != null) editItem(added);
    }

    private void refreshItems() {
        if (itemHost == null) return;
        itemHost.removeAllViews();
        List<InformationPanelConfig.Item> items = config.mutableItems();
        if (items.isEmpty()) {
            TextView empty = text("Пока нет статусов.", 16, false);
            empty.setTextColor(SettingsStyle.muted(this));
            empty.setPadding(dp(8), dp(8), dp(8), dp(8));
            itemHost.addView(empty);
            return;
        }
        for (InformationPanelConfig.Item item : items) itemHost.addView(buildItemCard(item));
    }

    @NonNull
    private View buildItemCard(@NonNull InformationPanelConfig.Item item) {
        LinearLayout row = new LinearLayout(this);
        row.setBackground(SettingsStyle.row(this, false));
        row.setFocusable(true);
        row.setOnClickListener(v -> editItem(item));
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(9), dp(8), dp(9));
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(LauncherIconResolver.resolvePreset(this,
                InformationIconPolicy.resolve(item), item.iconColor));
        row.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout labels = column();
        labels.setPadding(dp(12), 0, dp(8), 0);
        TextView name = text(item.displayLabel(), 17, true);
        TextView source = text(sourceSummary(item), 12, false);
        source.setTextColor(SettingsStyle.muted(this));
        source.setMaxLines(3);
        labels.addView(name);
        labels.addView(source);
        row.addView(labels, new LinearLayout.LayoutParams(0, wrap(), 1f));

        MaterialButton edit = SettingsStyle.iconButton(this, R.drawable.ic_fluent_edit, "Изменить " + item.displayLabel());
        edit.setOnClickListener(v -> editItem(item));
        MaterialButton delete = SettingsStyle.iconButton(this, R.drawable.ic_fluent_delete, "Удалить " + item.displayLabel());
        delete.setOnClickListener(v -> confirmDelete(item));
        row.addView(edit);
        row.addView(delete);
        row.setLayoutParams(lp(match(), wrap(), 0, 0, 0, dp(6)));
        return row;
    }

    @dezz.status.widget.settings.SettingsSearchForm(choices="config.mutableItems()", label="displayLabel()")
    private void editItem(@NonNull InformationPanelConfig.Item item) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout form = column();
        form.setPadding(dp(22), dp(4), dp(22), dp(12));
        scroll.addView(form, new ScrollView.LayoutParams(match(), wrap()));

        LinearLayout names = column();
        EditText label = field(names, "Своя подпись", item.labelOverride);
        EditText unit = field(names, "Единица измерения", item.unitOverride);
        names.addView(text("Оставьте поля пустыми, чтобы использовать данные источника.", 14, false));
        form.addView(SettingsEditorLayout.section(names, SettingsSection.MAIN));
        String[] valueColor = {item.valueColor};
        String[] labelColor = {item.labelColor};
        String[] iconColor = {item.iconColor};
        LinearLayout colors = column();
        form.addView(SettingsEditorLayout.section(colors, SettingsSection.APPEARANCE));
        addColorField(colors, "Цвет значения", valueColor);
        addColorField(colors, "Цвет подписи", labelColor);
        addColorField(colors, "Цвет иконки", iconColor);

        TextView iconLabel = text("Иконка", 13, false);
        form.addView(SettingsEditorLayout.section(iconLabel, SettingsSection.APPEARANCE));
        VectorIconPickerDialog.Option automaticIcon = VectorIconPickerDialog.option("auto",
                "Автоматически по типу", R.drawable.ic_section_content);
        List<VectorIconPickerDialog.Option> iconOptions =
                VectorIconPickerDialog.withFirst(automaticIcon);
        final String[] selectedIconKey = {item.iconKey};
        VectorIconPickerDialog.Option currentIcon =
                VectorIconPickerDialog.find(iconOptions, selectedIconKey[0]);
        if (currentIcon == null) {
            currentIcon = automaticIcon;
            selectedIconKey[0] = automaticIcon.key;
        }
        MaterialButton icon = button(currentIcon.label);
        VectorIconPickerDialog.decorate(icon, currentIcon);
        icon.setOnClickListener(view -> VectorIconPickerDialog.show(this,
                "Иконка информационной панели", iconOptions, selectedIconKey[0], option -> {
                    selectedIconKey[0] = option.key;
                    VectorIconPickerDialog.decorate(icon, option);
                }));
        form.addView(icon, new LinearLayout.LayoutParams(match(), dp(52)));

        TextView visibilityLabel = text("Видимость", 13, false);
        form.addView(SettingsEditorLayout.section(visibilityLabel, SettingsSection.CONTENT));
        Spinner visibility = new Spinner(this);
        String[] visibilityLabels = {
                "Всегда — неизвестное значение показывать как «—»",
                "Только когда есть актуальные данные",
                "Только когда статус активен",
                "Только когда статус неактивен"
        };
        visibility.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, visibilityLabels));
        visibility.setSelection(item.visibility.ordinal());
        form.addView(visibility, new LinearLayout.LayoutParams(match(), dp(52)));

        LinearLayout coordinates = new LinearLayout(this);
        EditText column = numericField(coordinates, "Столбец", item.column + 1);
        EditText row = numericField(coordinates, "Строка", item.row + 1);
        form.addView(SettingsEditorLayout.section(coordinates, SettingsSection.POSITION),
                new LinearLayout.LayoutParams(match(), wrap()));
        LinearLayout spans = new LinearLayout(this);
        EditText columnSpan = numericField(spans, "Ширина", item.columnSpan);
        EditText rowSpan = numericField(spans, "Высота", item.rowSpan);
        form.addView(spans, new LinearLayout.LayoutParams(match(), wrap()));

        form.addView(text("Масштаб", 14, false));
        SeekBar scale = new dezz.status.widget.settings.SettingsSeekBar(this, InformationPanelConfig.MIN_SCALE, 1, "%");
        scale.setMax(InformationPanelConfig.MAX_SCALE - InformationPanelConfig.MIN_SCALE);
        scale.setProgress(item.scalePercent - InformationPanelConfig.MIN_SCALE);
        form.addView(scale, new LinearLayout.LayoutParams(match(), dp(48)));

        TextView typography = text("Размер текста", 14, true);
        form.addView(SettingsEditorLayout.section(typography, SettingsSection.APPEARANCE),
                lp(match(), wrap(), 0, dp(8), 0, 0));
        SeekBar labelTextSize = dialogSeek(form, "Подпись", 8, 72,
                item.labelTextSizeSp, " sp");
        SeekBar valueTextSize = dialogSeek(form, "Значение", 8, 96,
                item.valueTextSizeSp, " sp");

        LinearLayout toggles = column();
        MaterialSwitch enabled = toggle("Показывать статус", item.enabled);
        MaterialSwitch showIcon = toggle("Показывать иконку", item.showIcon);
        MaterialSwitch showLabel = toggle("Показывать подпись", item.showLabel);
        toggles.addView(enabled);
        toggles.addView(showIcon);
        toggles.addView(showLabel);
        form.addView(SettingsEditorLayout.section(toggles, SettingsSection.CONTENT));

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        actions.setPadding(dp(8), dp(8), dp(8), dp(8));
        MaterialButton cancel = button("Отмена");
        MaterialButton save = button("Сохранить");
        SettingsStyle.button(save, true);
        LinearLayout.LayoutParams cancelParams =
                new LinearLayout.LayoutParams(wrap(), dp(52));
        cancelParams.leftMargin = dp(8);
        actions.addView(cancel, cancelParams);
        LinearLayout.LayoutParams saveParams =
                new LinearLayout.LayoutParams(wrap(), dp(52));
        saveParams.leftMargin = dp(8);
        actions.addView(save, saveParams);

        LinearLayout dialogBody = column();
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        // The dialog's height limit includes the fixed action row. Only the form shrinks.
        int formHeight = Math.max(dp(120), Math.min(dp(620), screenHeight - dp(240) - dp(68)));
        scroll.setFillViewport(true);
        dialogBody.addView(scroll, new LinearLayout.LayoutParams(match(), formHeight, 1f));
        dialogBody.addView(actions, new LinearLayout.LayoutParams(match(), dp(68)));

        AlertDialog dialog = new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle(item.sourceLabel)
                .setView(dialogBody)
                .create();
        cancel.setOnClickListener(v -> dialog.dismiss());
        save.setOnClickListener(v -> {
            try {
                // Validate the whole form before mutating the live draft. Cancel after a
                // numeric error must leave the original status intact.
                int x = positive(column, "Столбец") - 1;
                int y = positive(row, "Строка") - 1;
                int width = positive(columnSpan, "Ширина");
                int height = positive(rowSpan, "Высота");
                item.labelOverride = label.getText().toString().trim();
                item.unitOverride = unit.getText().toString().trim();
                item.valueColor = valueColor[0];
                item.labelColor = labelColor[0];
                item.iconColor = iconColor[0];
                item.iconKey = selectedIconKey[0];
                item.visibility = InformationPanelConfig.Visibility.values()[
                        visibility.getSelectedItemPosition()];
                item.column = x;
                item.row = y;
                item.columnSpan = width;
                item.rowSpan = height;
                item.scalePercent = InformationPanelConfig.MIN_SCALE
                        + scale.getProgress();
                item.labelTextSizeSp = 8 + labelTextSize.getProgress();
                item.valueTextSizeSp = 8 + valueTextSize.getProgress();
                item.enabled = enabled.isChecked();
                item.showIcon = showIcon.isChecked();
                item.showLabel = showLabel.isChecked();
                if (config.find(item.id) == null) {
                    config.rows = Math.min(12, Math.max(config.rows, item.row + item.rowSpan));
                    config.mutableItems().add(item);
                }
                changed(true);
                bindControls();
                dezz.status.widget.settings.SettingsDialogBuilder.commitAndDismiss(dialog);
            } catch (IllegalArgumentException error) {
                Toast.makeText(this, error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
        dialog.show();
    }

    private void changed(boolean refreshList) {
        config.normalize();
        persist();
        applyPreview();
        if (refreshList) refreshItems();
    }

    private void persist() {
        if (store != null && config != null) store.save(config);
    }

    private void applyPreview() {
        if (preview == null) return;
        preview.setConfig(config);
        SettingsEditorLayout.setPreviewAvailable(previewHost, config.hasEnabledItems());
    }

    private void editBackgroundColor(@NonNull MaterialButton button) {
        String original = config.backgroundColor;
        AppleColorPickerDialog.show(this, "Цвет фона блока", original,
                AppleColorPickerDialog.Options.opaque(),
                new AppleColorPickerDialog.Listener() {
                    private void apply(@Nullable String selected) {
                        config.backgroundColor = selected == null ? original : selected;
                        changed(false);
                        AppleColorPickerDialog.decorateButton(button, "Цвет фона",
                                config.backgroundColor);
                    }

                    @Override
                    public void onPreview(@Nullable String selected) {
                        apply(selected);
                    }

                    @Override
                    public void onSelected(@Nullable String selected) {
                        apply(selected);
                    }
                });
    }

    private void addColorField(@NonNull LinearLayout parent, @NonNull String title,
                               @NonNull String[] current) {
        MaterialButton button = button("");
        AppleColorPickerDialog.decorateButton(button, title, current[0]);
        button.setOnClickListener(v -> {
            String original = current[0];
            AppleColorPickerDialog.show(this, title, original,
                    AppleColorPickerDialog.Options.standard(),
                    new AppleColorPickerDialog.Listener() {
                        private void apply(@Nullable String selected) {
                            String value = selected == null ? original : selected;
                            current[0] = "transparent".equalsIgnoreCase(value)
                                    ? "#00000000" : value;
                            AppleColorPickerDialog.decorateButton(button, title, current[0]);
                        }

                        @Override public void onPreview(@Nullable String selected) {
                            apply(selected);
                        }

                        @Override public void onSelected(@Nullable String selected) {
                            apply(selected);
                        }
                    });
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(match(), dp(62));
        params.topMargin = dp(4);
        parent.addView(button, params);
    }

    private void confirmDelete(@NonNull InformationPanelConfig.Item item) {
        new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle("Удалить «" + item.displayLabel() + "»?")
                .setPositiveButton("Удалить", (dialog, which) -> {
                    config.remove(item.id);
                    changed(true);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void confirmReset() {
        new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle("Сбросить информационный блок?")
                .setMessage("Все выбранные статусы и их расположение будут удалены.")
                .setPositiveButton("Сбросить", (dialog, which) -> {
                    store.reset();
                    config = store.load();
                    bindControls();
                    refreshItems();
                    applyPreview();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void addSeek(@NonNull LinearLayout parent, @NonNull String label,
                         int minimum, int maximum, int initial,
                         @NonNull IntConsumer changed) {
        SeekBar seek = dialogSeek(parent, label, minimum, maximum, initial, "");
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) changed.accept(minimum + progress);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    @NonNull
    private SeekBar dialogSeek(@NonNull LinearLayout parent, @NonNull String label,
                               int minimum, int maximum, int initial,
                               @NonNull String suffix) {
        LinearLayout block = column();
        block.addView(text(label, 16, false), new LinearLayout.LayoutParams(match(), wrap()));
        SeekBar seek = new dezz.status.widget.settings.SettingsSeekBar(this, minimum, 1, suffix);
        seek.setContentDescription(label);
        seek.setMax(maximum - minimum);
        seek.setProgress(Math.max(0, Math.min(maximum - minimum, initial - minimum)));
        block.addView(seek, new LinearLayout.LayoutParams(match(), wrap()));
        parent.addView(block, lp(match(), wrap(), 0, dp(6), 0, dp(4)));
        return seek;
    }

    @NonNull
    private EditText field(@NonNull LinearLayout parent, @NonNull String hint,
                           @NonNull String value) {
        parent.addView(text(hint, 16, false));
        EditText field = new EditText(this);
        field.setContentDescription(hint);
        field.setText(value);
        field.setSingleLine(true);
        parent.addView(field, new LinearLayout.LayoutParams(match(), dp(58)));
        return field;
    }

    @NonNull
    private EditText numericField(@NonNull LinearLayout parent, @NonNull String hint, int value) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setText(String.valueOf(value));
        field.setSelectAllOnFocus(true);
        field.setGravity(Gravity.CENTER);
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        LinearLayout cell = column();
        TextView caption = text(hint, 16, false);
        caption.setGravity(Gravity.CENTER);
        field.setContentDescription(hint);
        cell.addView(caption, new LinearLayout.LayoutParams(match(), wrap()));
        cell.addView(field, new LinearLayout.LayoutParams(match(), wrap()));
        parent.addView(cell, new LinearLayout.LayoutParams(0, wrap(), 1f));
        return field;
    }

    private static int positive(@NonNull EditText field, @NonNull String name) {
        try {
            int value = Integer.parseInt(field.getText().toString().trim());
            if (value < 1) throw new NumberFormatException();
            return value;
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException(name + ": укажите число от 1");
        }
    }

    @NonNull
    private MaterialSwitch toggle(@NonNull String label, boolean checked) {
        MaterialSwitch value = new MaterialSwitch(this);
        value.setText(label);
        value.setChecked(checked);
        value.setMinHeight(dp(46));
        return value;
    }

    @NonNull
    private MaterialButton button(@NonNull String label) {
        MaterialButton value = new MaterialButton(this);
        value.setText(label);
        value.setAllCaps(false);
        return value;
    }

    @NonNull
    private TextView text(@NonNull String value, float size, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT,
                android.graphics.Typeface.BOLD);
        return view;
    }

    @NonNull
    private LinearLayout column() {
        LinearLayout value = new LinearLayout(this);
        value.setOrientation(LinearLayout.VERTICAL);
        return value;
    }

    @NonNull
    private static String sourceSummary(@NonNull InformationPanelConfig.Item item) {
        String source;
        if (item.sourceKind == InformationPanelConfig.SourceKind.SYSTEM) {
            source = "Магнитола · " + item.sourceId;
        } else if (item.sourceKind == InformationPanelConfig.SourceKind.VEHICLE) {
            source = "Автомобиль · " + item.sourceId;
        } else if (item.binding != null) {
            source = item.binding.connectorType.name() + " · " + item.binding.resourceId;
        } else {
            source = "Источник не настроен";
        }
        return source + "\nячейка " + (item.column + 1) + "×" + (item.row + 1)
                + ", размер " + item.columnSpan + "×" + item.rowSpan
                + (item.enabled ? "" : " · скрыт");
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static LinearLayout.LayoutParams lp(int width, int height,
                                                int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams value = new LinearLayout.LayoutParams(width, height);
        value.setMargins(left, top, right, bottom);
        return value;
    }

    private static int match() { return ViewGroup.LayoutParams.MATCH_PARENT; }
    private static int wrap() { return ViewGroup.LayoutParams.WRAP_CONTENT; }

    private interface IntConsumer { void accept(int value); }
}
