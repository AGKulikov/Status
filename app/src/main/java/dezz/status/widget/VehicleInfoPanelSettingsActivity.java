/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.List;
import java.util.Locale;

import dezz.status.widget.car.CarIntegration;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.launcher.vehicle.VehicleInfoPanelConfig;
import dezz.status.widget.launcher.vehicle.VehicleInfoPanelConfigStore;
import dezz.status.widget.launcher.vehicle.VehicleInfoPanelView;
import dezz.status.widget.launcher.vehicle.VehicleDerivedMetrics;
import dezz.status.widget.launcher.panels.PanelEditScheduler;
import dezz.status.widget.settings.AppleColorPickerDialog;
import dezz.status.widget.settings.SettingsBackNavigation;
import dezz.status.widget.settings.SettingsDialogBuilder;
import dezz.status.widget.settings.SettingsEditorLayout;
import dezz.status.widget.settings.SettingsSection;
import dezz.status.widget.settings.SettingsStyle;

/** Human-friendly, immediate visual editor for the HOME vehicle-information panel. */
public final class VehicleInfoPanelSettingsActivity extends SettingsLauncherProfileActivity {
    private interface IntChange { void set(int value); }
    private interface TextChange { void set(@NonNull String value); }
    private interface TextValue { String get(); }
    private interface ValueLabel { String format(int value); }

    private Preferences preferences;
    private VehicleInfoPanelConfigStore store;
    private VehicleInfoPanelConfig config;
    private CarIntegration integration;
    private VehicleInfoPanelView preview;
    @Override public View settingsPreview(){return preview;}
    private LinearLayout metricList;
    private TextView catalogStatus;
    private PanelEditScheduler editScheduler;
    private boolean destroyed;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = createLauncherPreferences(true);
        store = new VehicleInfoPanelConfigStore(preferences);
        config = store.load();
        integration = CarIntegrations.get(this);
        editScheduler = PanelEditScheduler.onMainThread(
                () -> {
                    if (preview != null) preview.setConfig(config);
                },
                () -> store.save(config));
        setTitle("Данные автомобиля");
        View content = buildContent();
        setContentView(content);
        SettingsBackNavigation.install(this, content);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (preview != null) preview.start();
        requestCatalog();
    }

    @Override
    protected void onStop() {
        if (editScheduler != null) editScheduler.flush();
        if (preview != null) preview.stop();
        super.onStop();
    }

    @Override protected void flushSettingsDraft() { if (editScheduler != null) editScheduler.flush(); }

    @Override
    protected void onDestroy() {
        destroyed = true;
        if (editScheduler != null) editScheduler.cancel();
        super.onDestroy();
    }

    @NonNull
    private View buildContent() {
        ScrollView settingsScroll = new ScrollView(this);
        settingsScroll.setFillViewport(true);
        LinearLayout settings = new LinearLayout(this);
        settings.setOrientation(LinearLayout.VERTICAL);
        settings.setPadding(dp(10), 0, dp(22), dp(28));
        settingsScroll.addView(settings, new ScrollView.LayoutParams(match(), wrap()));

        MaterialSwitch visible = addSwitch(settings, "Показывать данные автомобиля на рабочем столе",
                preferences.launcherVehicleInfoVisible.get(), checked ->
                        preferences.launcherVehicleInfoVisible.set(checked));
        visible.setContentDescription("Показывать блок данных автомобиля на домашнем экране");
        SettingsEditorLayout.section(visible, SettingsSection.MAIN, "Показатели");
        SettingsEditorLayout.section(addButton(settings, "Размер и положение на рабочем столе", v ->
                startActivity(new Intent(this, LauncherActivity.class)
                        .putExtra(LauncherActivity.EXTRA_EDIT_MODE, true))), SettingsSection.POSITION);

        SettingsEditorLayout.section(addTitle(settings, "Сетка и оформление"), SettingsSection.APPEARANCE);
        addSlider(settings, "Колонки", config.columns, 1, 6,
                value -> config.columns = value, value -> String.valueOf(value));
        addSlider(settings, "Непрозрачность фона", config.backgroundAlpha, 0, 255,
                value -> config.backgroundAlpha = value,
                value -> Math.round(value * 100f / 255f) + "%");
        addColor(settings, "Цвет фона", () -> config.backgroundColor,
                value -> config.backgroundColor = value);
        addSlider(settings, "Скругление", config.cornerRadiusPx, 0, 120,
                value -> config.cornerRadiusPx = value, value -> value + " px");
        addSlider(settings, "Внутренний отступ", config.contentPaddingPx, 0, 80,
                value -> config.contentPaddingPx = value, value -> value + " px");
        addSlider(settings, "Расстояние между плитками", config.gapPx, 0, 48,
                value -> config.gapPx = value, value -> value + " px");
        addSwitch(settings, "Показывать названия показателей", config.showLabels, checked -> {
            config.showLabels = checked;
            persistAndPreview();
        });
        addSwitch(settings, "Скрывать блок до первых данных", config.hideUntilFirstSample,
                checked -> {
                    config.hideUntilFirstSample = checked;
                    persistAndPreview();
                });

        SettingsEditorLayout.section(addTitle(settings, "Датчики автомобиля"), SettingsSection.MAIN, "Показатели");
        addHint(settings, "Включите нужные показатели. Стрелки меняют порядок, «Настроить» открывает подпись, единицы и цвета.");
        catalogStatus = new TextView(this);
        catalogStatus.setText("Получаем список датчиков автомобиля…");
        catalogStatus.setTextSize(14);
        catalogStatus.setAlpha(.72f);
        settings.addView(catalogStatus, new LinearLayout.LayoutParams(match(), wrap()));
        addButton(settings, "Обновить список датчиков", v -> requestCatalog());
        metricList = new LinearLayout(this);
        metricList.setOrientation(LinearLayout.VERTICAL);
        settings.addView(metricList, new LinearLayout.LayoutParams(match(), wrap()));
        rebuildMetricControls();

        MaterialButton reset = addButton(settings, "Сбросить состав и оформление блока", v ->
                new dezz.status.widget.settings.SettingsDialogBuilder(this)
                        .setTitle("Сбросить блок?")
                        .setMessage("Состав, порядок и оформление вернутся к исходным. "
                                + "Положение и размер на рабочем столе сохранятся.")
                        .setPositiveButton("Сбросить", (dialog, which) -> {
                            editScheduler.cancel();
                            store.reset();
                            config = store.load();
                            recreate();
                        })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show());

        reset.setTextColor(getColor(R.color.settings_destructive));

        FrameLayout previewHost = new FrameLayout(this);
        GradientDrawable hostBackground = new GradientDrawable();
        hostBackground.setColor(Color.rgb(8, 12, 18));
        hostBackground.setCornerRadius(dp(22));
        previewHost.setBackground(hostBackground);
        previewHost.setPadding(dp(14), dp(14), dp(14), dp(14));
        preview = new VehicleInfoPanelView(this, integration, store);
        preview.setConfig(config);
        previewHost.setContentDescription("Предпросмотр данных автомобиля");
        previewHost.setTag(SettingsEditorLayout.PREVIEW_TAG);
        preview.setContentVisibilityListener(visibleNow ->
                SettingsEditorLayout.setPreviewAvailable(previewHost, visibleNow && config.hasEnabledMetrics()));
        previewHost.addView(preview, new FrameLayout.LayoutParams(match(), match()));
        settings.addView(previewHost);
        return settingsScroll;
    }

    private void requestCatalog() {
        if (catalogStatus != null) catalogStatus.setText("Обновляем список датчиков…");
        integration.requestTelemetryCatalog(values -> runOnUiThread(() -> {
            if (destroyed) return;
            // Discovering sensors is not a user edit. Include new entries on the next actual change.
            config.mergeCatalog(values);
            if (catalogStatus != null) {
                catalogStatus.setText(values.isEmpty()
                        ? "Автомобиль пока не передал данные. Показаны известные датчики. Повторите проверку позже."
                        : "Получено показателей от автомобиля: " + values.size());
            }
            rebuildMetricControls();
            if (preview != null) preview.setConfig(config);
        }));
    }

    private void rebuildMetricControls() {
        if (metricList == null) return;
        metricList.removeAllViews();
        List<VehicleInfoPanelConfig.Metric> metrics = config.orderedMetrics();
        for (int index = 0; index < metrics.size(); index++) {
            VehicleInfoPanelConfig.Metric metric = metrics.get(index);
            metricList.addView(buildMetricCard(metric, index, metrics.size()), cardLayoutParams());
        }
    }

    @NonNull
    private View buildMetricCard(@NonNull VehicleInfoPanelConfig.Metric metric, int position,
                                 int count) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(10), dp(5), dp(10), dp(8));
        GradientDrawable background = new GradientDrawable();
        background.setColor(SettingsStyle.surface(this));
        background.setCornerRadius(dp(10));
        card.setBackground(background);

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        MaterialSwitch enabled = new MaterialSwitch(this);
        enabled.setText(displayName(metric));
        enabled.setTextSize(16);
        enabled.setChecked(metric.enabled);
        enabled.setOnCheckedChangeListener((button, checked) -> {
            metric.enabled = checked;
            persistAndPreview();
        });
        heading.addView(enabled, new LinearLayout.LayoutParams(0, wrap(), 1f));
        MaterialButton up = compactButton("↑");
        MaterialButton down = compactButton("↓");
        up.setEnabled(position > 0);
        down.setEnabled(position + 1 < count);
        up.setContentDescription("Поднять " + displayName(metric));
        down.setContentDescription("Опустить " + displayName(metric));
        up.setOnClickListener(v -> moveMetric(metric.id, -1));
        down.setOnClickListener(v -> moveMetric(metric.id, 1));
        heading.addView(up, new LinearLayout.LayoutParams(dp(52), dp(43)));
        heading.addView(down, new LinearLayout.LayoutParams(dp(52), dp(43)));
        card.addView(heading, new LinearLayout.LayoutParams(match(), wrap()));

        LinearLayout second = new LinearLayout(this);
        second.setGravity(Gravity.CENTER_VERTICAL);
        TextView sizeTitle = new TextView(this);
        sizeTitle.setText("Размер");
        sizeTitle.setTextSize(14);
        SeekBar scale = new dezz.status.widget.settings.SettingsSeekBar(this, 55, 1, "%");
        scale.setMax(165);
        scale.setProgress(metric.scalePercent - 55);
        TextView scaleValue = new TextView(this);
        scaleValue.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        scaleValue.setText(metric.scalePercent + "%");
        scale.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                int selected = progress + 55;
                scaleValue.setText(selected + "%");
                if (user) {
                    metric.scalePercent = selected;
                    persistAndPreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        MaterialButton details = new MaterialButton(this);
        details.setText("Настроить");
        details.setAllCaps(false);
        details.setOnClickListener(v -> showMetricDialog(metric));
        second.addView(sizeTitle, new LinearLayout.LayoutParams(dp(62), wrap()));
        second.addView(scale, new LinearLayout.LayoutParams(0, dp(40), 1f));
        second.addView(scaleValue, new LinearLayout.LayoutParams(dp(58), wrap()));
        second.addView(details, new LinearLayout.LayoutParams(dp(116), dp(42)));
        card.addView(second, new LinearLayout.LayoutParams(match(), wrap()));

        TextView summary = new TextView(this);
        summary.setText(metricSummary(metric));
        summary.setTextSize(12);
        summary.setAlpha(.64f);
        summary.setSingleLine(true);
        card.addView(summary, new LinearLayout.LayoutParams(match(), wrap()));
        return card;
    }

    private void moveMetric(@NonNull String id, int direction) {
        if (!config.moveMetric(id, direction)) return;
        persistAndPreview();
        rebuildMetricControls();
    }

    private void showMetricDialog(@NonNull VehicleInfoPanelConfig.Metric metric) {
        editScheduler.flush();
        VehicleInfoPanelConfig before = config.copy();
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(22), dp(4), dp(22), dp(18));
        scroll.addView(body, new ScrollView.LayoutParams(match(), wrap()));

        addHint(body, "Оставьте поле пустым, чтобы использовать название или единицу, "
                + "которые сообщает автомобиль.");
        EditText title = addInput(body, "Название в блоке", metric.labelOverride,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText unit = addInput(body, "Единица измерения", metric.unitOverride,
                InputType.TYPE_CLASS_TEXT);
        watch(title, value -> metric.labelOverride = value);
        watch(unit, value -> metric.unitOverride = value);

        addSection(body, "Цвета");
        MaterialButton valueColor = addColor(body, "Значение", () -> metric.valueColor,
                value -> metric.valueColor = value);
        MaterialButton labelColor = addColor(body, "Название", () -> metric.labelColor,
                value -> metric.labelColor = value);

        MaterialButton warningColor = VehicleDerivedMetrics.SPEED_LIMIT_WARNING_ID.equals(metric.id)
                ? addColor(body, "Цвет превышения", () -> metric.warningColor, value -> metric.warningColor = value)
                : null;
        addButton(body, "Сбросить цвета", view -> {
            resetMetricColors(metric);
            AppleColorPickerDialog.decorateButton(valueColor, "Значение", metric.valueColor);
            AppleColorPickerDialog.decorateButton(labelColor, "Название", metric.labelColor);
            if (warningColor != null) AppleColorPickerDialog.decorateButton(warningColor, "Цвет превышения", metric.warningColor);
            persistAndPreview();
        });

        if (VehicleDerivedMetrics.REFILL_FUEL_ID.equals(metric.id)) {
            addSection(body, "Расчёт дозаправки");
            addHint(body, "Остаток приходит из автомобиля. В автоматическом режиме объём бака "
                    + "берётся из AdaptAPI, а если прошивка его не сообщает — используется "
                    + "резервное значение 64 л.");
            addSwitch(body, "Показывать только на передаче P", metric.refillOnlyInPark,
                    checked -> {
                        metric.refillOnlyInPark = checked;
                        persistAndPreview();
                    });
            addSwitch(body, "Получать объём бака из автомобиля (резерв 64 л)",
                    metric.refillAutomaticCapacity, checked -> {
                        metric.refillAutomaticCapacity = checked;
                        persistAndPreview();
                    });
            EditText tank = addInput(body, "Ручной объём бака, л",
                    plainNumber(metric.refillManualCapacityLitres),
                    InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            watchNumber(tank, value -> {
                if (value >= 1d && value <= 250d) metric.refillManualCapacityLitres = value;
            });
        } else if (VehicleDerivedMetrics.SPEED_LIMIT_WARNING_ID.equals(metric.id)) {
            addSection(body, "Предупреждение о скорости");
            addHint(body, "Текущая скорость приходит из ECARX, лимит — из активной "
                    + "навигации. Порог добавляется к лимиту, например 60 + 10 км/ч.");
            addSlider(body, "Допуск сверх лимита", metric.speedLimitThresholdKmh, 0, 20,
                    value -> metric.speedLimitThresholdKmh = value,
                    value -> "+" + value + " км/ч");
            addSwitch(body, "Только при активном маршруте",
                    metric.speedLimitOnlyActiveRoute, checked -> {
                        metric.speedLimitOnlyActiveRoute = checked;
                        persistAndPreview();
                    });
            addSwitch(body, "Мигать при превышении", metric.speedLimitBlink, checked -> {
                metric.speedLimitBlink = checked;
                persistAndPreview();
            });
            addSwitch(body, "Белый фон при превышении",
                    metric.speedLimitWhiteBackground, checked -> {
                        metric.speedLimitWhiteBackground = checked;
                        persistAndPreview();
                    });
        } else if (VehicleDerivedMetrics.TURN_SIGNALS_ID.equals(metric.id)) {
            addSection(body, "Комбинированный индикатор");
            addHint(body, "← левый · → правый · ↔ аварийная сигнализация. Тёмная фаза "
                    + "мигания автоматически сглаживается.");
        } else if (VehicleDerivedMetrics.AUTO_HOLD_ID.equals(metric.id)) {
            addSection(body, "Источник Auto Hold");
            addHint(body, "Принимается совместимый broadcast plus.monjaro.AUTOHOLD. "
                    + "Состояние сохраняется только для текущей загрузки магнитолы.");
        }

        addSection(body, "Дополнительно");
        addHint(body, "Формула отображения: значение × множитель + смещение. "
                + "Обычно эти поля менять не нужно.");
        SeekBar decimals = addSlider(body, "Знаков после запятой", metric.decimals, 0, 4,
                value -> metric.decimals = value, String::valueOf);
        EditText multiplier = addInput(body, "Множитель", plainNumber(metric.multiplier),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                        | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText offset = addInput(body, "Смещение", plainNumber(metric.offset),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                        | InputType.TYPE_NUMBER_FLAG_SIGNED);
        watchNumber(multiplier, value -> metric.multiplier = value);
        watchNumber(offset, value -> metric.offset = value);

        addButton(body, "Сбросить параметры датчика", view -> {
            int precision = suggestedDecimals(metric.fallbackUnit);
            new SettingsDialogBuilder(this).plainContent()
                    .setTitle("Сбросить параметры датчика?")
                    .setMessage("Название и единицы измерения снова будут взяты из данных автомобиля. "
                            + "Множитель станет равен 1, смещение — 0. Знаков после запятой — " + precision
                            + ". Цвета, условия показа и пороги сохранятся.")
                    .setPositiveButton("Сбросить", (d, which) -> {
                        resetMetricParameters(metric);
                        title.setText("");
                        unit.setText("");
                        multiplier.setText("1");
                        offset.setText("0");
                        decimals.setProgress(metric.decimals);
                        persistAndPreview();
                    })
                    .setNegativeButton("Отмена", null).show();
        });
        boolean[] accepted = {false};
        AlertDialog dialog = new SettingsDialogBuilder(this).plainContent()
                .setTitle(displayName(metric))
                .setView(scroll)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Готово", (d, which) -> accepted[0] = true)
                .create();
        dialog.setOnDismissListener(ignored -> {
            if (!accepted[0]) {
                editScheduler.cancel();
                config = before;
                preview.setConfig(config);
            }
            rebuildMetricControls();
        });
        dialog.show();
    }

    static void resetMetricColors(VehicleInfoPanelConfig.Metric metric) {
        metric.valueColor = "#FFFFFF";
        metric.labelColor = "#AEB9C8";
        metric.warningColor = "#FF3B30";
    }

    static void resetMetricParameters(VehicleInfoPanelConfig.Metric metric) {
        metric.labelOverride = "";
        metric.unitOverride = "";
        metric.multiplier = 1d;
        metric.offset = 0d;
        metric.decimals = suggestedDecimals(metric.fallbackUnit);
    }

    private void persistAndPreview() {
        editScheduler.request();
    }

    @NonNull
    private MaterialSwitch addSwitch(@NonNull LinearLayout parent, @NonNull String title,
                                     boolean initial, @NonNull BoolChange change) {
        MaterialSwitch value = new MaterialSwitch(this);
        value.setText(title);
        value.setTextSize(16);
        value.setMinHeight(dp(48));
        value.setChecked(initial);
        value.setOnCheckedChangeListener((button, checked) -> change.set(checked));
        parent.addView(value, new LinearLayout.LayoutParams(match(), wrap()));
        return value;
    }

    private interface BoolChange { void set(boolean value); }

    private SeekBar addSlider(@NonNull LinearLayout parent, @NonNull String title, int initial,
                           int minimum, int maximum, @NonNull IntChange change,
                           @NonNull ValueLabel formatter) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = new TextView(this);
        label.setText(title);
        label.setTextSize(16);
        TextView value = new TextView(this);
        value.setText(formatter.format(initial));
        value.setGravity(Gravity.END);
        heading.addView(label, new LinearLayout.LayoutParams(0, wrap(), 1f));
        heading.addView(value, new LinearLayout.LayoutParams(dp(104), wrap()));
        SeekBar seek = new dezz.status.widget.settings.SettingsSeekBar(this, minimum, 1, "");
        seek.setMax(maximum - minimum);
        seek.setProgress(Math.max(0, Math.min(maximum - minimum, initial - minimum)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                int selected = progress + minimum;
                value.setText(formatter.format(selected));
                if (user) {
                    change.set(selected);
                    persistAndPreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        block.addView(heading);
        block.addView(seek, new LinearLayout.LayoutParams(match(), dp(54)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), wrap());
        lp.topMargin = dp(6);
        parent.addView(block, lp);
        return seek;
    }

    private MaterialButton addColor(@NonNull LinearLayout parent, @NonNull String title,
                          @NonNull TextValue current, @NonNull TextChange change) {
        MaterialButton button = new MaterialButton(this);
        AppleColorPickerDialog.decorateButton(button, title, current.get());
        button.setOnClickListener(v -> {
            String original = current.get();
            AppleColorPickerDialog.show(this, title, original,
                    AppleColorPickerDialog.Options.standard(),
                    new AppleColorPickerDialog.Listener() {
                        private void apply(@Nullable String selected) {
                            String value = selected == null ? original : selected;
                            change.set(value);
                            persistAndPreview();
                            AppleColorPickerDialog.decorateButton(button, title, value);
                        }

                        @Override public void onPreview(@Nullable String selected) {
                            apply(selected);
                        }

                        @Override public void onSelected(@Nullable String selected) {
                            apply(selected);
                        }
                    });
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), dp(62));
        lp.topMargin = dp(5);
        parent.addView(button, lp);
        return button;
    }

    @NonNull
    private EditText addInput(@NonNull LinearLayout parent, @NonNull String hint,
                              @NonNull String initial, int inputType) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine(true);
        input.setText(initial);
        input.setInputType(inputType);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), dp(54));
        lp.topMargin = dp(5);
        parent.addView(input, lp);
        return input;
    }

    private void watch(@NonNull EditText input, @NonNull TextChange change) {
        input.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void afterTextChanged(Editable value) {
                change.set(value.toString());
                persistAndPreview();
            }
        });
    }

    private void watchNumber(@NonNull EditText input, @NonNull DoubleChange change) {
        input.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void afterTextChanged(Editable value) {
                try {
                    double parsed = Double.parseDouble(value.toString().replace(',', '.'));
                    if (!Double.isFinite(parsed)) return;
                    change.set(parsed);
                    persistAndPreview();
                } catch (NumberFormatException ignored) {
                    // Intermediate values such as an empty field or just '-' remain editable.
                }
            }
        });
    }

    private interface DoubleChange { void set(double value); }

    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
    }

    @NonNull
    private MaterialButton compactButton(@NonNull String text) {
        MaterialButton button = new MaterialButton(this);
        button.setText(text);
        button.setTextSize(20);
        button.setMinWidth(0);
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setPadding(0, 0, 0, 0);
        return button;
    }

    private MaterialButton addButton(@NonNull LinearLayout parent, @NonNull String label,
                           @NonNull View.OnClickListener listener) {
        MaterialButton button = new MaterialButton(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), dp(51));
        lp.topMargin = dp(6);
        parent.addView(button, lp);
        return button;
    }

    private TextView addTitle(@NonNull LinearLayout parent, @NonNull String value) {
        TextView title = new TextView(this);
        title.setText(value);
        title.setTextSize(23);
        title.setTextColor(SettingsStyle.accent(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), wrap());
        lp.topMargin = dp(21);
        lp.bottomMargin = dp(5);
        parent.addView(title, lp);
        return title;
    }

    private void addSection(@NonNull LinearLayout parent, @NonNull String value) {
        TextView title = new TextView(this);
        title.setText(value);
        title.setTextSize(18);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), wrap());
        lp.topMargin = dp(17);
        lp.bottomMargin = dp(3);
        parent.addView(title, lp);
    }

    private void addHint(@NonNull LinearLayout parent, @NonNull String value) {
        TextView hint = new TextView(this);
        hint.setText(value);
        hint.setTextSize(14);
        hint.setAlpha(.76f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), wrap());
        lp.bottomMargin = dp(7);
        parent.addView(hint, lp);
    }

    @NonNull
    private LinearLayout.LayoutParams cardLayoutParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), wrap());
        lp.topMargin = dp(6);
        return lp;
    }

    @NonNull
    private static String displayName(@NonNull VehicleInfoPanelConfig.Metric metric) {
        return metric.labelOverride.trim().isEmpty()
                ? metric.fallbackLabel : metric.labelOverride.trim();
    }

    @NonNull
    private static String metricSummary(@NonNull VehicleInfoPanelConfig.Metric metric) {
        if (VehicleDerivedMetrics.REFILL_FUEL_ID.equals(metric.id)) {
            String capacity = metric.refillAutomaticCapacity
                    ? "объём бака из авто, резерв 64 л"
                    : "бак " + plainNumber(metric.refillManualCapacityLitres) + " л";
            return capacity + (metric.refillOnlyInPark ? " · только P" : "");
        }
        if (VehicleDerivedMetrics.SPEED_LIMIT_WARNING_ID.equals(metric.id)) {
            return "Допуск: +" + metric.speedLimitThresholdKmh + " км/ч"
                    + (metric.speedLimitBlink ? " · мигание" : "");
        }
        if (VehicleDerivedMetrics.TURN_SIGNALS_ID.equals(metric.id)) {
            return "Левый · правый · аварийная сигнализация";
        }
        if (VehicleDerivedMetrics.AUTO_HOLD_ID.equals(metric.id)) {
            return "Broadcast plus.monjaro.AUTOHOLD";
        }
        String unit = metric.unitOverride.trim().isEmpty()
                ? metric.fallbackUnit : metric.unitOverride.trim();
        return unit.isEmpty() ? "Без единицы измерения" : "Единица: " + unit;
    }

    @NonNull
    private static String plainNumber(double value) {
        if (value == Math.rint(value)) return Long.toString(Math.round(value));
        return Double.toString(value);
    }

    private static int suggestedDecimals(@Nullable String unit) {
        String value = unit == null ? "" : unit.toLowerCase(Locale.ROOT);
        return value.contains("°") || value.contains("bar") || value.contains("бар") ? 1 : 0;
    }

    private static int match() { return ViewGroup.LayoutParams.MATCH_PARENT; }
    private static int wrap() { return ViewGroup.LayoutParams.WRAP_CONTENT; }
    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
