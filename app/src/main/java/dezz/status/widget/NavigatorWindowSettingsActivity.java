/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.graphics.Color;
import android.os.Bundle;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import dezz.status.widget.settings.SettingsEditorLayout;
import dezz.status.widget.settings.SettingsSection;
import dezz.status.widget.settings.SettingsStyle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;


import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import org.json.JSONException;


import dezz.status.widget.navigation.NavigationIntegrationConfig;
import dezz.status.widget.settings.AppleColorPickerDialog;
import dezz.status.widget.settings.SettingsBackNavigation;

/** Human-facing editor for the Navigator window shown on the main KX11 display. */
public final class NavigatorWindowSettingsActivity extends dezz.status.widget.settings.SettingsActivity {
    public static final String EXTRA_MAP = "dezz.status.widget.settings.MAIN_MAP";
    private boolean mapOnly;
    private interface IntValue { int get(); }

    private Preferences preferences;
    private NavigationIntegrationConfig navigation;
    private NavigationIntegrationConfig.FloatingWindowProfile window;
    private String originalRaw;
    private String originalCanonical;

    private MaterialSwitch mapEnabled, showLabels, showPois, showBuildings, showParks, showWater, showModels;
    private SliderField mapX, mapY, mapScale, mapFps;
    private Spinner dayNight;
    private boolean originalNight, originalMoveLock, originalResizeLock;
    private MaterialSwitch enabled;
    private MaterialSwitch locked;
    private MaterialSwitch aspectLocked;
    private MaterialSwitch rememberGeometry;
    private MaterialSwitch modeButtonVisible;
    private MaterialSwitch dragHandleVisible;
    private MaterialSwitch resizeHandleVisible;
    private MaterialSwitch closeButtonVisible;
    private SliderField left;
    private SliderField top;
    private SliderField width;
    private SliderField height;
    private SliderField cornerRadius;
    private SliderField opacity;
    private SliderField borderWidth;
    private SliderField shadowRadius;
    private String borderColor;
    private String shadowColor;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        mapOnly = getIntent().getBooleanExtra(EXTRA_MAP, false);
        setTitle(mapOnly ? "Карта на центральном экране" : "Окно Навигатора");
        preferences = new Preferences(this);
        originalRaw = preferences.navigationIntegrationConfigJson.get();
        try {
            navigation = originalRaw.trim().isEmpty() ? new NavigationIntegrationConfig()
                    : NavigationIntegrationConfig.fromJson(originalRaw);
            originalCanonical = navigation.toJson().toString();
        } catch (IllegalArgumentException | JSONException invalid) {
            TextView error = hint("Не удалось прочитать настройки Навигатора. "
                    + "Сохранённые данные не изменены. Восстановите совместимую копию настроек.");
            error.setPadding(dp(24), dp(24), dp(24), dp(24));
            setContentView(error);
            SettingsBackNavigation.install(this, error, getTitle().toString(), this::finish);
            return;
        }
        window = navigation.mainFloatingWindow;
        originalMoveLock = window.movementLocked;
        originalResizeLock = window.resizeLocked;
        View content = buildContent();
        setContentView(content);
        SettingsBackNavigation.install(this, content, getTitle().toString(), this::finish);
    }

    @NonNull
    private View buildContent() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(14), dp(22), dp(30));
        page.setBackgroundColor(SettingsStyle.background(this));
        scroll.addView(page, new ScrollView.LayoutParams(match(), wrap()));

        if (mapOnly) {
            addMainMap(page);
            return scroll;
        }
        enabled = toggle("Разрешить оконный режим", window.enabled);
        locked = toggle("Зафиксировать окно",
                window.movementLocked && window.resizeLocked);
        aspectLocked = toggle("Сохранять пропорции при изменении размера",
                window.aspectRatioLocked);
        rememberGeometry = toggle("Запоминать положение и размер", window.rememberGeometry);
        page.addView(SettingsEditorLayout.section(enabled, SettingsSection.MAIN, "Окно"), topMargin(5));
        page.addView(locked, topMargin(5));
        page.addView(hint("При фиксации одновременно блокируются перемещение и изменение "
                + "размера. Верхняя ручка и правый нижний уголок скрываются автоматически."),
                topMargin(2));
        page.addView(SettingsEditorLayout.section(aspectLocked, SettingsSection.POSITION,
                "Размер и положение"), topMargin(5));
        page.addView(rememberGeometry, topMargin(5));

        left = slider(page, "Отступ слева", window.leftPercent, 0, 100, " %");
        top = slider(page, "Отступ сверху", window.topPercent, 0, 100, " %");
        width = slider(page, "Ширина окна", window.widthPercent, 20, 100, " %");
        height = slider(page, "Высота окна", window.heightPercent, 20, 100, " %");

        page.addView(SettingsEditorLayout.section(section("Внешний вид"), SettingsSection.APPEARANCE, "Оформление окна"));
        cornerRadius = slider(page, "Скругление углов", window.cornerRadiusDp,
                0, 160, " dp");
        page.addView(hint("Значение 0 оставляет прямоугольное окно. Скругление применяется "
                + "к самой карте, а не только к рамке."), topMargin(2));
        opacity = slider(page, "Непрозрачность окна", window.opacityPercent,
                20, 100, " %");
        borderWidth = slider(page, "Толщина рамки", window.borderWidthDp,
                0, 24, " dp");
        borderColor = window.borderColor;
        shadowColor = window.shadowColor;
        page.addView(colorButton("Цвет рамки", borderColor, value -> borderColor = value),
                topMargin(8));
        shadowRadius = slider(page, "Радиус тени", window.shadowRadiusDp,
                0, 96, " dp");
        page.addView(colorButton("Цвет тени", shadowColor, value -> shadowColor = value),
                topMargin(8));
        page.addView(hint("Фон вне скруглённого окна остаётся прозрачным; лаунчер, строка "
                + "состояния и системные панели вокруг карты не закрываются."), topMargin(6));

        page.addView(SettingsEditorLayout.section(section("Элементы управления"), SettingsSection.CONTENT, "Кнопки окна"));
        modeButtonVisible = toggle("Кнопка окно / полный экран", window.modeButtonVisible);
        dragHandleVisible = toggle("Ручка перемещения, когда окно не зафиксировано",
                window.dragHandleVisible);
        resizeHandleVisible = toggle("Уголок размера, когда окно не зафиксировано",
                window.resizeHandleVisible);
        closeButtonVisible = toggle("Кнопка закрытия", window.closeButtonVisible);
        page.addView(modeButtonVisible, topMargin(5));
        page.addView(dragHandleVisible, topMargin(5));
        page.addView(resizeHandleVisible, topMargin(5));
        page.addView(closeButtonVisible, topMargin(5));
        page.addView(hint("Кнопка режима находится слева под штатными кнопками дорожного "
                + "события и голосового помощника. Она появляется по касанию карты и "
                + "скрывается вместе с ними в обоих режимах. Размер, фон и прозрачность "
                + "берутся у штатного блока Навигатора."), topMargin(6));

        return scroll;
    }

    private void addMainMap(LinearLayout page) {
        NavigationIntegrationConfig.MapProfile map = navigation.mainMap;
        mapEnabled = toggle("Изменять оформление основной карты", map.enabled);
        page.addView(SettingsEditorLayout.section(mapEnabled, SettingsSection.MAIN, "Карта"));
        page.addView(hint("Маршрут, пробки, стрелка и ведение камеры остаются под управлением Навигатора."));
        mapX = slider(page, "Точка фокуса по горизонтали", map.focusXPercent, 0, 100, " %");
        mapY = slider(page, "Точка фокуса по вертикали", map.focusYPercent, 0, 100, " %");
        mapScale = slider(page, "Размер подписей и объектов карты", map.mapScalePercent, 50, 300, " %");
        mapFps = slider(page, "Плавность основной карты", map.maximumFps, 1, 60, " кадр/с");
        page.addView(label("Оформление день / ночь"));
        dayNight = new Spinner(this);
        ArrayAdapter<String> modes = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
                new String[]{"Автоматически", "Всегда день", "Всегда ночь"});
        modes.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        dayNight.setAdapter(modes);
        originalNight = map.nightMode;
        dayNight.setSelection(map.automaticDayNight ? 0 : map.nightMode ? 2 : 1);
        dayNight.setMinimumHeight(dp(52));
        page.addView(dayNight, matchWrap());
        showLabels = toggle("Подписи", map.showLabels);
        page.addView(SettingsEditorLayout.section(showLabels, SettingsSection.CONTENT, "Объекты карты"));
        page.addView(showPois = toggle("Полезные места", map.showPois));
        page.addView(showBuildings = toggle("Здания", map.showBuildings));
        page.addView(showParks = toggle("Парки", map.showParks));
        page.addView(showWater = toggle("Вода", map.showWater));
        page.addView(showModels = toggle("3D-модели", map.showModels));
    }

    private void readMapControls() {
        NavigationIntegrationConfig.MapProfile map = navigation.mainMap;
        map.enabled = mapEnabled.isChecked();
        map.focusXPercent = mapX.value();
        map.focusYPercent = mapY.value();
        map.mapScalePercent = mapScale.value();
        map.maximumFps = mapFps.value();
        int mode = dayNight.getSelectedItemPosition();
        if (mode >= 0) {
            map.automaticDayNight = mode == 0;
            map.nightMode = mode == 0 ? originalNight : mode == 2;
        }
        map.showLabels = showLabels.isChecked();
        map.showPois = showPois.isChecked();
        map.showBuildings = showBuildings.isChecked();
        map.showParks = showParks.isChecked();
        map.showWater = showWater.isChecked();
        map.showModels = showModels.isChecked();
    }

    private void readWindowControls() {
        window.enabled = enabled.isChecked();
        boolean fullyLocked = locked.isChecked();
        // A legacy profile may lock only one handle. Editing an unrelated field must preserve it.
        if (fullyLocked == (originalMoveLock && originalResizeLock)) {
            window.movementLocked = originalMoveLock;
            window.resizeLocked = originalResizeLock;
        } else {
            window.movementLocked = fullyLocked;
            window.resizeLocked = fullyLocked;
        }
        window.aspectRatioLocked = aspectLocked.isChecked();
        window.rememberGeometry = rememberGeometry.isChecked();
        window.leftPercent = left.value();
        window.topPercent = top.value();
        window.widthPercent = width.value();
        window.heightPercent = height.value();
        window.cornerRadiusDp = cornerRadius.value();
        window.opacityPercent = opacity.value();
        window.borderWidthDp = borderWidth.value();
        window.borderColor = borderColor;
        window.shadowRadiusDp = shadowRadius.value();
        window.shadowColor = shadowColor;
        window.modeButtonVisible = modeButtonVisible.isChecked();
        window.dragHandleVisible = dragHandleVisible.isChecked();
        window.resizeHandleVisible = resizeHandleVisible.isChecked();
        window.closeButtonVisible = closeButtonVisible.isChecked();
    }

    @Override protected void flushSettingsDraft() {
        if (window == null) return;
        if (mapOnly) readMapControls();
        else readWindowControls();
        navigation.normalize();
        try {
            String canonical = navigation.toJson().toString();
            // Opening, leaving, or undoing all edits preserves the original bytes,
            // including the absent/default configuration. Only the session commits.
            String encoded = canonical.equals(originalCanonical) ? originalRaw : canonical;
            if (!encoded.equals(preferences.navigationIntegrationConfigJson.get()))
                preferences.navigationIntegrationConfigJson.set(encoded);
        } catch (JSONException error) {
            throw new IllegalStateException("Cannot encode navigation window draft", error);
        }
    }

    @NonNull
    private MaterialButton colorButton(@NonNull String title, @NonNull String initial,
                                       @NonNull ColorSelection selection) {
        MaterialButton button = new MaterialButton(this);
        final String[] current = {initial};
        AppleColorPickerDialog.decorateButton(button, title, current[0]);
        button.setOnClickListener(view -> AppleColorPickerDialog.show(this, title, current[0],
                AppleColorPickerDialog.Options.standard(),
                new AppleColorPickerDialog.Listener() {
                    @Override public void onPreview(@Nullable String value) {}

                    @Override public void onSelected(@Nullable String value) {
                        if (value == null) return;
                        current[0] = value;
                        selection.set(value);
                        AppleColorPickerDialog.decorateButton(button, title, value);
                    }
                }));
        return button;
    }

    private interface ColorSelection { void set(@NonNull String value); }

    @NonNull
    private SliderField slider(@NonNull LinearLayout host, @NonNull String title,
                               int value, int minimum, int maximum,
                               @NonNull String suffix) {
        TextView caption = label("");
        SeekBar seek = new dezz.status.widget.settings.SettingsSeekBar(this, minimum, 1, suffix);
        seek.setMax(maximum - minimum);
        seek.setProgress(Math.max(0, Math.min(maximum - minimum, value - minimum)));
        IntValue current = () -> minimum + seek.getProgress();
        Runnable update = () -> caption.setText(title + ": " + current.get() + suffix);
        update.run();
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress,
                                                    boolean fromUser) {
                update.run();
            }

            @Override public void onStartTrackingTouch(SeekBar bar) {}

            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        host.addView(caption, topMargin(9));
        host.addView(seek, new LinearLayout.LayoutParams(match(), dp(42)));
        return new SliderField(current);
    }

    @NonNull
    private MaterialSwitch toggle(@NonNull String title, boolean checked) {
        MaterialSwitch result = new MaterialSwitch(this);
        result.setText(title);
        result.setTextColor(Color.WHITE);
        result.setTextSize(16);
        result.setChecked(checked);
        result.setPadding(0, dp(3), 0, dp(3));
        return result;
    }

    @NonNull
    private TextView section(@NonNull String value) {
        TextView result = text(value, 20, Color.WHITE);
        result.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return result;
    }

    @NonNull
    private TextView label(@NonNull String value) {
        return text(value, 15, 0xFFD5DCE6);
    }

    @NonNull
    private TextView hint(@NonNull String value) {
        TextView result = text(value, 13, 0xFF95A0AF);
        result.setLineSpacing(0f, 1.12f);
        return result;
    }

    @NonNull
    private TextView text(@NonNull String value, int size, int color) {
        TextView result = new TextView(this);
        result.setText(value);
        result.setTextSize(size);
        result.setTextColor(color);
        return result;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static int match() {
        return ViewGroup.LayoutParams.MATCH_PARENT;
    }

    private static int wrap() {
        return ViewGroup.LayoutParams.WRAP_CONTENT;
    }

    @NonNull
    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(match(), wrap());
    }

    @NonNull
    private LinearLayout.LayoutParams topMargin(int value) {
        LinearLayout.LayoutParams result = matchWrap();
        result.topMargin = dp(value);
        return result;
    }

    private static final class SliderField {
        @NonNull private final IntValue value;

        SliderField(@NonNull IntValue value) {
            this.value = value;
        }

        int value() {
            return value.get();
        }
    }
}
