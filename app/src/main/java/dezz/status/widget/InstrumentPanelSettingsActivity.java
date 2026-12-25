/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dezz.status.widget.instrument.InstrumentClusterView;
import dezz.status.widget.instrument.InstrumentDisplayLauncher;
import dezz.status.widget.instrument.InstrumentElementConfig;
import dezz.status.widget.instrument.InstrumentElementType;
import dezz.status.widget.instrument.InstrumentInfoMetric;
import dezz.status.widget.instrument.InstrumentPanelConfig;
import dezz.status.widget.instrument.InstrumentPanelPreset;
import dezz.status.widget.instrument.InstrumentPanelStore;
import dezz.status.widget.instrument.InstrumentPanelView;
import dezz.status.widget.instrument.InstrumentStyleFamily;
import dezz.status.widget.navigation.NavigationHudEndpointService;
import dezz.status.widget.navigation.NavigationIntegrationConfig;
import dezz.status.widget.settings.AppleColorPickerDialog;
import dezz.status.widget.settings.OptionalColorButton;
import dezz.status.widget.settings.SettingsBackNavigation;

/** Live editor for the native 1920x720 driver instrument panel. */
public final class InstrumentPanelSettingsActivity extends dezz.status.widget.settings.SettingsActivity {
    @NonNull private final Handler main = new Handler(Looper.getMainLooper());
    private InstrumentPanelStore store;
    private InstrumentPanelConfig config;
    private InstrumentPanelView preview;
    private TextView selection;
    private Switch enabled;
    private Switch autostart;
    private final Runnable persistLive = () -> persist(false);

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        RuntimeSnapshotPreferences.openingSettings();
        store = new InstrumentPanelStore(this);
        config = store.load();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B0D12);
        root.setPadding(dp(12), dp(10), dp(12), dp(10));
        root.addView(launchControls());
        android.widget.HorizontalScrollView tools = new android.widget.HorizontalScrollView(this);
        tools.addView(toolbar());
        root.addView(tools, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        DesignPreview frame = new DesignPreview(this);
        frame.setBackgroundColor(Color.BLACK);
        preview = new InstrumentPanelView(this, config, true,
                new InstrumentClusterView.EditorListener() {
                    @Override public void onSelectionChanged(
                            @Nullable InstrumentElementConfig element) {
                        updateSelection(element);
                    }

                    @Override public void onGeometryChanged(
                            @NonNull InstrumentElementConfig element, boolean committed) {
                        preview.refreshMapGeometry();
                        updateSelection(element);
                        main.removeCallbacks(persistLive);
                        main.postDelayed(persistLive, committed ? 0L : 55L);
                    }
                });
        frame.addView(preview, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        previewParams.topMargin = dp(8);
        previewParams.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(frame, previewParams);
        root.addView(selectionBar(), marginTop(8));
        root.addView(text("Перетащите элемент за центр, чтобы переместить его, или за синий угол, чтобы изменить размер.",
                12, 0xFF9BA7B7), marginTop(6));
        setContentView(root);
        SettingsBackNavigation.install(this, root);
    }

    @Override protected void onStop() {
        main.removeCallbacks(persistLive);
        persist(false);
        super.onStop();
    }

    private View launchControls() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);

        Button start = button(store.isEnabled() ? "Запустить" : "Включить и запустить");
        enabled = switchView("Показывать панель", store.isEnabled());
        enabled.setVisibility(enabled.isChecked() ? View.VISIBLE : View.GONE);
        enabled.setOnCheckedChangeListener((button, checked) -> {
            store.setEnabled(checked);
            enabled.setVisibility(checked ? View.VISIBLE : View.GONE);
            start.setText(checked ? "Запустить" : "Включить и запустить");
            if (checked) InstrumentDisplayLauncher.launch(this);
            else InstrumentDisplayLauncher.close(this);
        });
        row.addView(enabled);

        autostart = switchView("Автозапуск", store.isAutostart());
        autostart.setOnCheckedChangeListener((button, checked) -> {
            store.setAutostart(checked);
            if (checked && enabled.isChecked()) InstrumentDisplayLauncher.launch(this);
            else InstrumentDisplayLauncher.reconcileAutomatic(this, "autostart-setting");
        });
        row.addView(autostart);

        start.setOnClickListener(view -> {
            persist(false);
            if (enabled.isChecked()) InstrumentDisplayLauncher.launch(this);
            else enabled.setChecked(true);
        });
        row.addView(start);
        return row;
    }

    private View toolbar() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Button add = button("+ Элемент");
        add.setOnClickListener(view -> addElement());
        row.addView(add);
        Button variants = button("5 вариантов");
        variants.setOnClickListener(view -> choosePanelPreset());
        row.addView(variants);
        Button modules = button("Модули");
        modules.setOnClickListener(view -> editModules());
        row.addView(modules);
        Button background = button("Фон");
        background.setOnClickListener(view -> editBackground());
        row.addView(background);
        Button map = button("Карта");
        map.setOnClickListener(view -> editMapPerformance());
        row.addView(map);
        Button stock = button("Штатные элементы");
        stock.setOnClickListener(view -> editStockElements());
        row.addView(stock);
        return row;
    }

    @dezz.status.widget.settings.SettingsSearchForm
    private void editStockElements() {
        dezz.status.widget.instrument.InstrumentOemController controller =
                dezz.status.widget.instrument.InstrumentOemController.get(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(12), dp(18), dp(12));
        Switch sign = switchView("Скрыть штатный знак ограничения скорости",
                dezz.status.widget.settings.SettingsEditSession.pendingBoolean(this,"instrument.tsr",controller.isTsrHidden()));
        Switch bar = switchView("Скрыть белую полосу внизу экрана водителя",
                dezz.status.widget.settings.SettingsEditSession.pendingBoolean(this,"instrument.white",controller.isWhiteBarHidden()));
        TextView signStatus = label(controller.tsrStatus());
        TextView barStatus = label(controller.whiteStatus());
        body.addView(sign);
        body.addView(label("Как в MConfig: выключает штатную настройку TSR; при отключении возвращает её."));
        body.addView(signStatus);
        body.addView(bar, marginTop(16));
        body.addView(label("Скрывает наложения штатного меню в режиме навигации. При выходе возвращает их."));
        body.addView(barStatus);
        body.addView(label("Штатные элементы изменятся после нажатия «Сохранить» в основном редакторе."));
        ScrollView scroll = new ScrollView(this); scroll.addView(body);
        new dezz.status.widget.settings.SettingsDialogBuilder(this).setTitle("Штатные элементы панели приборов")
                .setView(scroll).setNegativeButton("Отмена",null).setPositiveButton("Применить",(dialog,which)->{
                    boolean signValue=sign.isChecked(),barValue=bar.isChecked();
                    android.content.Context application=getApplicationContext();
                    dezz.status.widget.settings.SettingsEditSession.afterApply(this,"instrument.tsr",signValue,
                            ()->controller.setTsrHidden(signValue,(success,detail)->Toast.makeText(application,detail,Toast.LENGTH_LONG).show()));
                    dezz.status.widget.settings.SettingsEditSession.afterApply(this,"instrument.white",barValue,
                            ()->controller.setWhiteBarHidden(barValue,(success,detail)->Toast.makeText(application,detail,Toast.LENGTH_LONG).show()));
                }).show();
    }

    private View selectionBar() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setVisibility(View.GONE);
        selection = text("Элемент не выбран", 13, 0xFFD5DCE6);
        row.addView(selection, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button edit = button("Настроить");
        edit.setOnClickListener(view -> editSelected());
        row.addView(edit);
        Button copy = button("Копия");
        copy.setOnClickListener(view -> duplicateSelected());
        row.addView(copy);
        Button down = button("Слой ниже");
        down.setOnClickListener(view -> changeLayer(-1));
        row.addView(down);
        Button up = button("Слой выше");
        up.setOnClickListener(view -> changeLayer(1));
        row.addView(up);
        Button delete = button("Удалить");
        delete.setOnClickListener(view -> deleteSelected());
        row.addView(delete);
        return row;
    }

    private void addElement() {
        InstrumentElementType[] types = InstrumentElementType.values();
        String[] labels = new String[types.length];
        for (int index = 0; index < types.length; index++) {
            labels[index] = types[index].category + " · " + types[index].label;
        }
        new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle("Добавить элемент")
                .setItems(labels, (dialog, which) -> addElement(types[which]))
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void addElement(@NonNull InstrumentElementType type) {
        if (type == InstrumentElementType.NAV_MAP && containsMap()) {
            Toast.makeText(this, "На панели уже есть независимая карта", Toast.LENGTH_SHORT)
                    .show();
            return;
        }
        String id = type.name().toLowerCase(Locale.ROOT) + "_" + System.currentTimeMillis();
        InstrumentElementConfig element = new InstrumentElementConfig(
                id, type, config.defaultStyle);
        int ordinal = config.elements.size();
        element.x = Math.min(config.columns - element.width, 2 + ordinal % 8);
        element.y = Math.min(config.rows - element.height, 2 + ordinal % 5);
        element.zIndex = ordinal;
        element.normalize(config.columns, config.rows);
        config.elements.add(element);
        refresh(element.id, true);
    }

    private void choosePanelPreset() {
        InstrumentPanelPreset[] presets = InstrumentPanelPreset.values();
        String[] labels = new String[presets.length];
        int selected = 0;
        for (int index = 0; index < presets.length; index++) {
            labels[index] = presets[index].label;
            if (presets[index].id.equals(config.presetId)) selected = index;
        }
        new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle("Базовая компоновка")
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    config = store.switchPreset(presets[which], config);
                    dezz.status.widget.settings.SettingsDialogBuilder.commitAndDismiss(dialog);
                    refresh(null, true);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    @dezz.status.widget.settings.SettingsSearchForm
    private void editModules() {
        String[] labels = new String[config.elements.size()];
        boolean[] checked = new boolean[config.elements.size()];
        for (int index = 0; index < config.elements.size(); index++) {
            InstrumentElementConfig element = config.elements.get(index);
            labels[index] = element.type.label + " · " + element.style.label;
            checked[index] = element.enabled;
        }
        new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle("Модули панели")
                .setMultiChoiceItems(labels, checked,
                        (dialog, which, value) -> {
                            checked[which] = value;config.elements.get(which).enabled=value;refresh(null,true);
                        })
                .setPositiveButton("Применить", (dialog, which) -> {
                    for (int index = 0; index < config.elements.size(); index++) {
                        config.elements.get(index).enabled = checked[index];
                    }
                    refresh(null, true);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    @dezz.status.widget.settings.SettingsSearchForm
    private void editBackground() {
        LinearLayout content = dialogColumn();
        content.addView(text("Сверху всегда чистый чёрный. Ниже начинается плавный переход "
                + "к выбранному цвету, которым можно визуально растворить штатные нижние крылья.",
                12, 0xFFB8C0CC));
        ColorField bottom = colorField(content, "Нижний цвет градиента",
                config.backgroundBottomColor);
        TextView blackValue = label("Чисто чёрная зона: " + config.blackZonePercent + "%");
        SeekBar blackZone = new dezz.status.widget.settings.SettingsSeekBar(this, 0, 1, "%");
        blackZone.setMax(95);
        blackZone.setProgress(config.blackZonePercent);
        blackZone.setOnSeekBarChangeListener(seekListener(value ->
                blackValue.setText("Чисто чёрная зона: " + value + "%")));
        content.addView(blackValue, marginTop(8));
        content.addView(blackZone);
        Switch transparent = switchView(
                "Прозрачный фон (градиент отключён)", config.transparentBackground);
        content.addView(transparent);
        Runnable updateDraftPreview = () -> {
                    config.backgroundBottomColor = bottom.value;
                    config.blackZonePercent = blackZone.getProgress();
                    config.transparentBackground = transparent.isChecked();
                    refresh(null, true);
                
        };
        dezz.status.widget.settings.SettingsLivePreview.bind(content, updateDraftPreview);
        new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle("Фон приборной панели")
                .setView(content)
                .setPositiveButton("Применить", (dialog, which) -> { updateDraftPreview.run(); })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void editSelected() {
        RuntimeSnapshotPreferences.openingSettings();
        InstrumentElementConfig element = preview.instruments().selected();
        if (element == null) return;
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = dialogColumn();
        scroll.addView(content);
        content.addView(text(element.type.label, 17, Color.WHITE));

        InstrumentStyleFamily[] styles = InstrumentStyleFamily.values();
        Spinner style = new Spinner(this);
        style.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, styleLabels(styles)));
        style.setSelection(element.style.ordinal());
        content.addView(label("Визуальный стиль"));
        content.addView(style);

        Switch visible = switchView("Показывать", element.enabled);
        content.addView(visible);
        TextView responseValue = label("Отклик стрелки: " + element.responseMillis + " мс");
        SeekBar response = new dezz.status.widget.settings.SettingsSeekBar(this, 0, 1, " мс");
        response.setMax(500);
        response.setProgress(element.responseMillis);
        response.setEnabled(element.type.isAnalogGauge());
        response.setOnSeekBarChangeListener(seekListener(value ->
                responseValue.setText("Отклик стрелки: " + value + " мс")));
        content.addView(responseValue);
        content.addView(response);

        final Switch showFace;
        final Switch showScale;
        final Switch showScaleLabels;
        final Switch showNeedle;
        final Switch showValue;
        final Switch showUnit;
        final Switch showProgress;
        final Switch showStreet;
        final Switch showArrival;
        final Switch showDistance;
        final Switch showEta;
        final Switch showDuration;
        final NavigationInfoControls navigationInfoControls;
        final TrafficJamControls trafficJamControls =
                element.type == InstrumentElementType.TRAFFIC_JAM
                        ? new TrafficJamControls(content, element) : null;
        final MapEdgeControls mapEdges = element.type == InstrumentElementType.NAV_MAP
                ? new MapEdgeControls(content, element) : null;
        final Spinner[] infoRows = new Spinner[3];
        if (element.type.isAnalogGauge()) {
            showFace = switchView("Фон шкалы",
                    element.options.optBoolean("showFace", true));
            showScale = switchView("Шкала",
                    element.options.optBoolean("showScale", true));
            showScaleLabels = switchView("Цифры шкалы",
                    element.options.optBoolean("showScaleLabels", true));
            showNeedle = switchView("Стрелка",
                    element.options.optBoolean("showNeedle", true));
            showValue = switchView("Цифровое значение внутри",
                    element.options.optBoolean("showValue", true));
            showUnit = switchView("Единица измерения",
                    element.options.optBoolean("showUnit", true));
            showProgress = showStreet = showArrival = null;
            showDistance = showEta = showDuration = null;
            navigationInfoControls = null;
            content.addView(section("Состав аналогового прибора"), marginTop(10));
            content.addView(showFace);
            content.addView(showScale);
            content.addView(showScaleLabels);
            content.addView(showNeedle);
            content.addView(showValue);
            content.addView(showUnit);
        } else if (element.type == InstrumentElementType.INFO_BLOCK) {
            showFace = switchView("Фон блока",
                    element.options.optBoolean("showFace", false));
            showScale = showScaleLabels = showNeedle = showValue = showUnit = null;
            showProgress = showStreet = showArrival = null;
            showDistance = showEta = showDuration = null;
            navigationInfoControls = null;
            content.addView(showFace, marginTop(10));
            InstrumentInfoMetric[] metrics = InstrumentInfoMetric.values();
            String[] labels = infoMetricLabels(metrics);
            for (int row = 0; row < infoRows.length; row++) {
                content.addView(label("Строка " + (row + 1)), marginTop(5));
                Spinner spinner = spinner(labels);
                InstrumentInfoMetric current = InstrumentInfoMetric.fromName(
                        element.options.optString("row" + (row + 1), null),
                        row == 0 ? InstrumentInfoMetric.RANGE
                                : row == 1 ? InstrumentInfoMetric.AVERAGE_CONSUMPTION
                                : InstrumentInfoMetric.AMBIENT_TEMPERATURE);
                spinner.setSelection(current.ordinal());
                infoRows[row] = spinner;
                content.addView(spinner);
            }
        } else if (element.type == InstrumentElementType.NAVIGATION_INFO
                || element.type == InstrumentElementType.NAVIGATION_ROUTE_SUMMARY
                || element.type == InstrumentElementType.NAV_MANEUVER_CARD) {
            boolean maneuverCard = element.type == InstrumentElementType.NAV_MANEUVER_CARD;
            showFace = maneuverCard ? null : switchView("Фон блока",
                    element.options.optBoolean("showFace", true));
            showDistance = maneuverCard ? null : switchView("Оставшееся расстояние",
                    element.options.optBoolean("showDistance", true));
            showEta = maneuverCard ? null : switchView("Время прибытия",
                    element.options.optBoolean("showEta", true));
            showDuration = maneuverCard ? null : switchView("Оставшееся время",
                    element.options.optBoolean("showDuration", true));
            showProgress = maneuverCard ? null : switchView("Прогресс маршрута с пробками",
                    element.options.optBoolean("showRouteProgress", true));
            showScale = showScaleLabels = showNeedle = showValue = showUnit = null;
            showStreet = showArrival = null;
            navigationInfoControls = new NavigationInfoControls(content, element);
            if (!maneuverCard) {
                content.addView(showFace, marginTop(10));
                content.addView(showDistance);
                content.addView(showEta);
                content.addView(showDuration);
                content.addView(showProgress);
            }
            navigationInfoControls.addViews();
        } else if (element.type == InstrumentElementType.TRAFFIC_JAM) {
            showFace = switchView("Фон плашки",
                    element.options.optBoolean("showFace", true));
            showScale = showScaleLabels = showNeedle = showValue = showUnit = null;
            showProgress = showStreet = showArrival = null;
            showDistance = showEta = showDuration = null;
            navigationInfoControls = null;
            content.addView(showFace, marginTop(10));
            trafficJamControls.addViews();
        } else if (isDigitalValueElement(element.type)) {
            showFace = switchView("Фон элемента",
                    element.options.optBoolean("showFace", true));
            showUnit = switchView("Единица измерения",
                    element.options.optBoolean("showUnit", true));
            showProgress = switchView("Линия значения",
                    element.options.optBoolean("showProgress", true));
            showScale = showScaleLabels = showNeedle = showValue = null;
            showStreet = showArrival = null;
            showDistance = showEta = showDuration = null;
            navigationInfoControls = null;
            content.addView(showFace, marginTop(10));
            content.addView(showUnit);
            content.addView(showProgress);
        } else {
            showFace = showScale = showScaleLabels = showNeedle = showValue = showUnit = null;
            showProgress = showStreet = showArrival = null;
            showDistance = showEta = showDuration = null;
            navigationInfoControls = null;
        }

        TextView opacityValue = label("Непрозрачность: " + element.opacityPercent + "%");
        SeekBar opacity = new dezz.status.widget.settings.SettingsSeekBar(this, 10, 1, "%");
        opacity.setMax(90);
        opacity.setProgress(element.opacityPercent - 10);
        opacity.setOnSeekBarChangeListener(seekListener(value ->
                opacityValue.setText("Непрозрачность: " + (value + 10) + "%")));
        content.addView(opacityValue);
        content.addView(opacity);

        Runnable updateDraftPreview = () -> {
                    element.style = styles[style.getSelectedItemPosition()];
                    element.enabled = visible.isChecked();
                    element.responseMillis = response.getProgress();
                    element.opacityPercent = opacity.getProgress() + 10;
                    if (mapEdges != null) mapEdges.apply();
                    if (showFace != null) setOption(element, "showFace", showFace.isChecked());
                    if (showScale != null) setOption(element, "showScale", showScale.isChecked());
                    if (showScaleLabels != null) {
                        setOption(element, "showScaleLabels", showScaleLabels.isChecked());
                    }
                    if (showNeedle != null) {
                        setOption(element, "showNeedle", showNeedle.isChecked());
                    }
                    if (showValue != null) setOption(element, "showValue", showValue.isChecked());
                    if (showUnit != null) setOption(element, "showUnit", showUnit.isChecked());
                    if (showProgress != null) {
                        setOption(element,
                                (element.type == InstrumentElementType.NAVIGATION_INFO
                                        || element.type
                                        == InstrumentElementType.NAVIGATION_ROUTE_SUMMARY)
                                        ? "showRouteProgress" : "showProgress",
                                showProgress.isChecked());
                    }
                    if (showStreet != null) {
                        setOption(element, "showStreet", showStreet.isChecked());
                    }
                    if (showArrival != null) {
                        setOption(element, "showArrival", showArrival.isChecked());
                    }
                    if (showDistance != null) {
                        setOption(element, "showDistance", showDistance.isChecked());
                    }
                    if (showEta != null) {
                        setOption(element, "showEta", showEta.isChecked());
                    }
                    if (showDuration != null) {
                        setOption(element, "showDuration", showDuration.isChecked());
                    }
                    if (navigationInfoControls != null) {
                        navigationInfoControls.apply(element);
                    }
                    if (trafficJamControls != null) {
                        trafficJamControls.apply(element);
                    }
                    InstrumentInfoMetric[] metrics = InstrumentInfoMetric.values();
                    for (int row = 0; row < infoRows.length; row++) {
                        if (infoRows[row] != null) {
                            setOption(element, "row" + (row + 1),
                                    metrics[infoRows[row].getSelectedItemPosition()].name());
                        }
                    }
                    element.normalize(config.columns, config.rows);
                    refresh(element.id, true);
                
        };
        dezz.status.widget.settings.SettingsLivePreview.bind(scroll, updateDraftPreview);
        AlertDialog dialog = new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle("Настройка элемента")
                .setView(scroll)
                .setPositiveButton("Применить", (ignoredDialog, which) -> { updateDraftPreview.run(); })
                .setNegativeButton("Отмена", null)
                .create();
        if (element.type == InstrumentElementType.NAV_MANEUVER_CARD) {
            preview.instruments().setMaximumManeuverCardPreview(element.id);
            dialog.setOnDismissListener(ignored ->
                    preview.instruments().setMaximumManeuverCardPreview(null));
        }
        dialog.show();
    }

    @dezz.status.widget.settings.SettingsSearchForm(value="editSelected",choices="config.elements")
    private void searchElement(InstrumentElementConfig element){
        preview.instruments().select(element.id);editSelected();
    }

    private void duplicateSelected() {
        InstrumentElementConfig selected = preview.instruments().selected();
        if (selected == null) return;
        if (selected.type == InstrumentElementType.NAV_MAP && containsMap()) {
            Toast.makeText(this, "Независимая карта может быть только одна", Toast.LENGTH_SHORT)
                    .show();
            return;
        }
        InstrumentElementConfig copy = selected.copy();
        copy.id = selected.type.name().toLowerCase(Locale.ROOT) + "_" + System.currentTimeMillis();
        copy.x += 1;
        copy.y += 1;
        copy.zIndex += 1;
        copy.normalize(config.columns, config.rows);
        config.elements.add(copy);
        refresh(copy.id, true);
    }

    private void deleteSelected() {
        InstrumentElementConfig selected = preview.instruments().selected();
        if (selected == null) return;
        config.elements.remove(selected);
        refresh(null, true);
    }

    private void changeLayer(int delta) {
        InstrumentElementConfig selected = preview.instruments().selected();
        if (selected == null) return;
        selected.zIndex += delta;
        config.normalize();
        refresh(selected.id, true);
    }

    private final class MapEdgeControls {
        final InstrumentElementConfig element;
        final Switch enabled, bottomFade;
        final SliderField strength, size;

        MapEdgeControls(LinearLayout content, InstrumentElementConfig element) {
            this.element = element;
            bottomFade = switchView("Затемнение нижнего края карты (цветная полоса)",
                    element.options.optBoolean("bottomFadeEnabled", true));
            content.addView(bottomFade);
            content.addView(text("Выключите, чтобы убрать нижнюю цветную полосу Natro. "
                    + "Общий фон и штатные «крылья» не меняются.", 14, 0xFFB8C0CC));
            enabled = switchView("Размыть края карты", element.options.optBoolean("edgeBlurEnabled", false));
            content.addView(enabled);
            strength = slider(content, "Степень размытия края",
                    element.options.optInt("edgeBlurStrengthPercent", 100), 0, 100, 1, " %");
            size = slider(content, "Размер зоны размытия",
                    element.options.optInt("edgeBlurSizePx", 24), 0, 300, 1, " px");
            content.addView(text("Карта плавно становится прозрачной у границ. Центр и отдельные "
                    + "виджеты сохраняют чёткость.", 12, 0xFFB8C0CC));
        }

        void apply() {
            setOption(element, "bottomFadeEnabled", bottomFade.isChecked());
            setOption(element, "edgeBlurEnabled", enabled.isChecked());
            setOption(element, "edgeBlurStrengthPercent", strength.intValue());
            setOption(element, "edgeBlurSizePx", size.intValue());
        }
    }

    private InstrumentElementConfig mapElement() {
        for (InstrumentElementConfig element : config.elements) {
            if (element.type == InstrumentElementType.NAV_MAP) return element;
        }
        return null;
    }

    @dezz.status.widget.settings.SettingsSearchForm
    private void editMapPerformance() {
        Preferences preferences = new Preferences(this);
        NavigationIntegrationConfig navigation;
        String raw = preferences.navigationIntegrationConfigJson.get();
        try {
            navigation = raw == null || raw.trim().isEmpty()
                    ? new NavigationIntegrationConfig()
                    : NavigationIntegrationConfig.fromJson(raw);
        } catch (RuntimeException invalid) {
            navigation = new NavigationIntegrationConfig();
        }
        NavigationIntegrationConfig finalNavigation = navigation;
        NavigationIntegrationConfig.MapProfile map = navigation.clusterMap;
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = dialogColumn();
        scroll.addView(content);
        InstrumentElementConfig mapElement = mapElement();
        MapEdgeControls mapEdges = mapElement == null ? null : new MapEdgeControls(content, mapElement);

        content.addView(text("Карта приборной панели полностью независима от основного экрана "
                + "Навигатора. Все значения ниже применяются только к этой карте.",
                12, 0xFFB8C0CC));
        Switch mapEnabled = switchView("Показывать карту", map.enabled);
        content.addView(mapEnabled);

        content.addView(section("Камера"), marginTop(14));
        Spinner cameraMode = navigationCameraModeSpinner(map.cameraMode);
        content.addView(label("Как карта следует за автомобилем"), marginTop(6));
        content.addView(cameraMode);
        SliderField zoom = slider(content,
                "Приближение: 0 — стандартное, + ближе, − дальше",
                map.zoomDelta, -8, 8, 0.25, "");
        Switch fixedZoom = switchView(
                "Фиксировать масштаб — не менять его от скорости",
                map.fixedZoomEnabled);
        content.addView(fixedZoom);
        SliderField fixedZoomLevel = slider(content,
                "Фиксированное увеличение карты",
                map.fixedZoomLevel, 2, 21, 0.25, "");
        Runnable updateFixedZoomControl = () -> {
            zoom.setEnabled(!fixedZoom.isChecked());
            fixedZoomLevel.setEnabled(fixedZoom.isChecked());
        };
        fixedZoom.setOnCheckedChangeListener(
                (button, checked) -> updateFixedZoomControl.run());
        updateFixedZoomControl.run();
        SliderField tilt = slider(content,
                "Наклон: 0° — сверху, 60° — перспектива",
                map.tiltDegrees, 0, 80, 1, "°");
        SliderField focusX = slider(content, "Автомобиль по горизонтали",
                map.focusXPercent, 0, 100, 1, " %");
        SliderField focusY = slider(content, "Автомобиль по вертикали",
                map.focusYPercent, 0, 100, 1, " %");
        SliderField mapScale = slider(content,
                "Общий размер подписей и объектов основы карты",
                map.mapScalePercent, 50, 300, 5, " %");
        addCameraPresets(content, cameraMode, zoom, tilt, focusX, focusY);

        SliderField maximumFps = slider(content,
                "Плавность (на стоянке автоматически не выше 15)",
                map.maximumFps, 5, 60, 1, " кадр/с");

        content.addView(section("Состав карты"), marginTop(14));
        Spinner dayNight = dayNightSpinner(false, true);
        dayNight.setEnabled(false);
        content.addView(label("Оформление карты приборки — всегда ночь"), marginTop(6));
        content.addView(dayNight);
        Switch route = switchView("Маршрут", map.showRoute);
        Switch alternativeRoutes = switchView(
                "Дополнительные варианты маршрута — отдельный слой",
                map.showAlternativeRoutes);
        Switch destination = switchView(
                "Конечная точка маршрута", map.showDestination);
        Switch routeTraffic = switchView("Пробки на линии маршрута", map.showRouteTraffic);
        Switch traffic = switchView("Пробки на остальных дорогах", map.showTraffic);
        Switch trafficLights = switchView(
                "Светофоры с отсчётом — отдельный слой", map.showTrafficLights);
        Switch routeTrafficLights = switchView(
                "Обычные светофоры активного маршрута",
                map.showRouteTrafficLights);
        Switch speedBumps = switchView(
                "Искусственные неровности на активном маршруте", map.showSpeedBumps);
        Switch routeTurns = switchView(
                "Стрелки поворотов прямо на линии маршрута", map.showRouteTurns);
        Switch laneGuidance = switchView(
                "Подсказки по полосам — слой на маршруте", map.showLaneGuidance);
        Switch hudSpeedCameras = switchView(
                "Камеры из HUD Speed — отдельный знак", map.showHudSpeedCameras);
        Switch labels = switchView(
                "Штатные названия улиц Яндекса", map.showLabels);
        Switch pois = switchView("Полезные места", map.showPois);
        Switch buildings = switchView("Здания", map.showBuildings);
        Switch parks = switchView("Парки", map.showParks);
        Switch water = switchView("Вода", map.showWater);
        Switch models = switchView("3D-модели (повышенная нагрузка)", map.showModels);
        Switch cursor = switchView("Курсор автомобиля", map.showCursor);
        Switch roadsOnly = switchView("Только дороги — прозрачный фон", map.roadsOnly);
        content.addView(route);
        content.addView(alternativeRoutes);
        content.addView(destination);
        content.addView(traffic);
        content.addView(routeTraffic);
        content.addView(trafficLights);
        content.addView(routeTrafficLights);
        content.addView(speedBumps);
        content.addView(routeTurns);
        content.addView(laneGuidance);
        content.addView(hudSpeedCameras);
        content.addView(labels);
        content.addView(text("Названия, шрифт, контур и изгиб текста рисует сам слой карты "
                + "Яндекса. Отдельных точечных подписей Natro больше нет.",
                12, 0xFFB8C0CC));
        content.addView(pois);
        content.addView(buildings);
        content.addView(parks);
        content.addView(water);
        content.addView(models);
        content.addView(cursor);
        content.addView(roadsOnly);
        Button roadEvents = button("Дорожные события — типы и режимы");
        roadEvents.setOnClickListener(view -> editClusterRoadEvents(
                finalNavigation, map, preferences));
        content.addView(roadEvents);

        content.addView(section("Размер каждого слоя"), marginTop(14));
        SliderField cursorScale = slider(content, "Размер курсора",
                map.cursorScalePercent, 25, 300, 5, " %");
        SliderField laneGuidanceScale = slider(content,
                "Размер знаков движения по полосам",
                map.laneGuidanceScalePercent, 50, 250, 5, " %");
        content.addView(section("Оформление знаков по полосам и таблички у поворота"), marginTop(12));
        OptionalColorButton laneCardColor = new OptionalColorButton(this, content,
                "Цвет таблички", map.laneGuidanceCardColor);
        OptionalColorButton laneSignsColor = new OptionalColorButton(this, content,
                "Цвет стрелок и текста", map.laneGuidanceSignsColor);
        OptionalColorButton laneBorderColor = new OptionalColorButton(this, content,
                "Цвет обводки", map.laneGuidanceBorderColor);
        SliderField laneBorderWidth = slider(content, "Толщина обводки",
                map.laneGuidanceBorderWidthPx, 0, 24, 1, " px");
        Switch laneStockCorners = switchView("Штатное скругление знака",
                map.laneGuidanceCornerRadiusPx < 0);
        content.addView(laneStockCorners);
        SliderField laneCorners = slider(content, "Скругление знака",
                Math.max(0, map.laneGuidanceCornerRadiusPx), 0, 80, 1, " px");
        laneCorners.setEnabled(!laneStockCorners.isChecked());
        laneStockCorners.setOnCheckedChangeListener((button, checked) -> laneCorners.setEnabled(!checked));
        content.addView(section("Дополнительные маршруты и выносной знак"), marginTop(14));
        ColorField alternativeRouteColor = navigationColorField(content,
                "Цвет дополнительной полилинии", map.alternativeRouteColor,
                finalNavigation, preferences, value -> map.alternativeRouteColor = value);
        SliderField alternativeRouteWidth = slider(content,
                "Толщина дополнительной полилинии",
                map.alternativeRouteWidth, 1, 40, 0.5, " px");
        SliderField alternativeCalloutScale = slider(content,
                "Общий размер выносного знака",
                map.alternativeCalloutScalePercent, 50, 250, 5, " %");
        SliderField alternativeCalloutTextSize = slider(content,
                "Размер текста выносного знака",
                map.alternativeCalloutTextSizeSp, 10, 36, 0.5, " sp");
        ColorField alternativeCalloutBackground = navigationColorField(content,
                "Цвет фона выносного знака", map.alternativeCalloutBackgroundColor,
                finalNavigation, preferences,
                value -> map.alternativeCalloutBackgroundColor = value);
        SliderField alternativeCalloutOpacity = slider(content,
                "Прозрачность фона выносного знака",
                map.alternativeCalloutOpacityPercent, 0, 100, 5, " %");
        ColorField alternativeCalloutText = navigationColorField(content,
                "Основной цвет текста выносного знака", map.alternativeCalloutTextColor,
                finalNavigation, preferences, value -> map.alternativeCalloutTextColor = value);
        ColorField alternativeCalloutBorder = navigationColorField(content,
                "Цвет обводки выносного знака", map.alternativeCalloutBorderColor,
                finalNavigation, preferences,
                value -> map.alternativeCalloutBorderColor = value);
        SliderField alternativeCalloutBorderWidth = slider(content,
                "Толщина обводки выносного знака",
                map.alternativeCalloutBorderWidthDp, 0, 12, 0.5, " dp");
        SliderField alternativeCalloutCorners = slider(content,
                "Скругление выносного знака",
                map.alternativeCalloutCornerRadiusDp, 0, 40, 1, " dp");
        SliderField alternativeCalloutHorizontalPadding = slider(content,
                "Горизонтальный отступ внутри знака",
                map.alternativeCalloutHorizontalPaddingDp, 0, 40, 1, " dp");
        SliderField alternativeCalloutVerticalPadding = slider(content,
                "Вертикальный отступ внутри знака",
                map.alternativeCalloutVerticalPaddingDp, 0, 30, 1, " dp");
        SliderField alternativeCalloutLeader = slider(content,
                "Длина хвостика выносного знака",
                map.alternativeCalloutLeaderLengthDp, 4, 60, 1, " dp");
        content.addView(text("Цвета выигрыша и проигрыша времени/расстояния берутся с живой "
                + "плашки самого Навигатора. Выносной знак размещается после обязательных "
                + "знаков и скрывается, если свободной позиции нет; полилиния остаётся.",
                12, 0xFFB8C0CC));
        content.addView(section("Остальные объекты карты"), marginTop(12));
        SliderField cameraScale = slider(content,
                "Размер единых знаков камер",
                map.cameraScalePercent, 50, 250, 5, " %");
        SliderField cameraDirectionLength = slider(content,
                "Длина треугольника направления камер",
                map.cameraDirectionLengthPercent, 10, 300, 5, " %");
        SliderField cameraDirectionWidth = slider(content,
                "Ширина основания треугольника",
                map.cameraDirectionWidthPercent, 10, 300, 5, " %");
        ColorField cameraDirectionColor = opaqueNavigationColorField(
                content, "Цвет треугольника направления",
                map.cameraDirectionColor, finalNavigation, preferences,
                value -> map.cameraDirectionColor = value);
        SliderField cameraDirectionOpacity = slider(content,
                "Прозрачность направления камер",
                map.cameraDirectionOpacityPercent, 0, 100, 5, " %");
        content.addView(text("Ширина меняет только дальнее широкое основание треугольника; "
                + "длина и положение вершины при этом не меняются.",
                12, 0xFFB8C0CC));
        SliderField trafficLightScale = slider(content,
                "Размер живых светофоров и плашек секунд",
                map.trafficLightScalePercent, 50, 250, 5, " %");
        SliderField routeTrafficLightScale = slider(content,
                "Размер обычных светофоров маршрута",
                map.routeTrafficLightScalePercent, 50, 250, 5, " %");
        InheritedColorField trafficLightCardColor = inheritableNavigationColorField(
                content, "Цвет плашки и хвостика светофора",
                map.trafficLightCardColor, finalNavigation, preferences,
                value -> map.trafficLightCardColor = value);
        SliderField speedBumpScale = slider(content,
                "Размер знаков искусственных неровностей",
                map.speedBumpScalePercent, 50, 250, 5, " %");
        SliderField routeTurnLength = slider(content,
                "Длина стрелок поворотов на маршруте",
                map.routeTurnLengthPercent, 10, 250, 5, " %");
        SliderField routeTurnHeadSize = slider(content,
                "Размер наконечника стрелок поворотов",
                map.routeTurnHeadSizePercent, 10, 250, 5, " %");
        InheritedColorField routeTurnFillColor = inheritableNavigationColorField(
                content, "Цвет стрелок поворотов", map.routeTurnFillColor,
                finalNavigation, preferences, value -> map.routeTurnFillColor = value);
        InheritedColorField routeTurnOutlineColor = inheritableNavigationColorField(
                content, "Цвет обводки стрелок", map.routeTurnOutlineColor,
                finalNavigation, preferences, value -> map.routeTurnOutlineColor = value);
        SliderField routeTurnOutlineWidth = slider(content,
                "Толщина обводки стрелок",
                map.routeTurnOutlineWidth, 0, 20, 0.5, " px");
        content.addView(text("Ширина стрелки всегда равна толщине линии маршрута. Длина меняет "
                + "тело стрелки, а размер треугольного наконечника настраивается отдельно.",
                12, 0xFFB8C0CC));
        SliderField routeLabelScale = slider(content,
                "Размер штатных названий улиц",
                map.routeLabelScalePercent, 50, 250, 5, " %");
        SliderField roadEventScale = slider(content,
                "Размер остальных дорожных событий",
                map.roadEventScalePercent, 50, 250, 5, " %");
        SliderField destinationScale = slider(content,
                "Размер конечной точки маршрута",
                map.destinationScalePercent, 50, 250, 5, " %");
        ColorField cursorColor = navigationColorField(content, "Цвет автомобиля",
                map.cursorColor, finalNavigation, preferences,
                value -> map.cursorColor = value);
        ColorField cursorOutline = navigationColorField(content, "Контур автомобиля",
                map.cursorOutlineColor, finalNavigation, preferences,
                value -> map.cursorOutlineColor = value);
        ColorField routeColor = navigationColorField(content, "Цвет маршрута",
                map.routeColor, finalNavigation, preferences,
                value -> map.routeColor = value);
        ColorField routeOutline = navigationColorField(content, "Контур маршрута",
                map.routeOutlineColor, finalNavigation, preferences,
                value -> map.routeOutlineColor = value);
        ColorField roadColor = navigationColorField(content,
                "Цвет дорог без маршрута и пробок", map.roadColor,
                finalNavigation, preferences, value -> map.roadColor = value);
        SliderField routeWidthPercent = slider(content,
                "Толщина линии маршрута: 100% — как сейчас",
                map.routeWidthPercent, 25, 300, 5, " %");
        SliderField roadWidthPercent = slider(content,
                "Толщина улиц без маршрута: 100% — как сейчас",
                map.roadWidthPercent, 25, 300, 5, " %");
        SliderField routeOutlineWidth = slider(content, "Толщина контура маршрута",
                map.routeOutlineWidth, 0, 20, 0.5, " px");

        content.addView(section("Порядок слоёв"), marginTop(14));
        Switch manualLayerPriorities = switchView(
                "Ручной порядок слоёв", map.manualLayerPrioritiesEnabled);
        content.addView(manualLayerPriorities);
        content.addView(text("Выключено: порядок как в Навигаторе 30.3.0 — маршрут ниже "
                + "подписей, курсор ниже подсказок, конечная точка выше. Включено: большее "
                + "значение располагает слой выше внутри совместимой группы. "
                + "Стрелки полилинии всегда следуют приоритету маршрута.",
                12, 0xFFB8C0CC));
        SliderField cameraDirectionLayerPriority = slider(content,
                "Знаки камер и секторы направления", map.cameraDirectionLayerPriority,
                0, 100, 1, "");
        SliderField roadEventLayerPriority = slider(content,
                "Остальные дорожные события", map.roadEventLayerPriority,
                0, 100, 1, "");
        SliderField alternativeRouteLayerPriority = slider(content,
                "Дополнительные полилинии", map.alternativeRouteLayerPriority,
                0, 100, 1, "");
        SliderField routeLayerPriority = slider(content,
                "Маршрут", map.routeLayerPriority, 0, 100, 1, "");
        SliderField alternativeCalloutLayerPriority = slider(content,
                "Выносные знаки дополнительных маршрутов",
                map.alternativeCalloutLayerPriority, 0, 100, 1, "");
        SliderField speedBumpLayerPriority = slider(content,
                "Искусственные неровности", map.speedBumpLayerPriority,
                0, 100, 1, "");
        SliderField destinationLayerPriority = slider(content,
                "Конечная точка маршрута", map.destinationLayerPriority,
                0, 100, 1, "");
        SliderField trafficLightLayerPriority = slider(content,
                "Живые светофоры и секунды", map.trafficLightLayerPriority,
                0, 100, 1, "");
        SliderField routeTrafficLightLayerPriority = slider(content,
                "Обычные светофоры маршрута",
                map.routeTrafficLightLayerPriority, 0, 100, 1, "");
        SliderField laneGuidanceLayerPriority = slider(content,
                "Знаки движения по полосам", map.laneGuidanceLayerPriority,
                0, 100, 1, "");
        SliderField cursorLayerPriority = slider(content,
                "Курсор автомобиля", map.cursorLayerPriority,
                0, 100, 1, "");
        SliderField[] layerPriorityControls = new SliderField[]{
                cameraDirectionLayerPriority, roadEventLayerPriority,
                alternativeRouteLayerPriority, routeLayerPriority,
                alternativeCalloutLayerPriority,
                speedBumpLayerPriority,
                destinationLayerPriority, routeTrafficLightLayerPriority,
                trafficLightLayerPriority,
                laneGuidanceLayerPriority, cursorLayerPriority};
        Runnable updateLayerPriorityControls = () -> {
            for (SliderField field : layerPriorityControls) {
                field.setEnabled(manualLayerPriorities.isChecked());
            }
        };
        manualLayerPriorities.setOnCheckedChangeListener(
                (button, checked) -> updateLayerPriorityControls.run());
        updateLayerPriorityControls.run();

        content.addView(section("Цвета загруженности дорог"), marginTop(14));
        ColorField trafficFreeColor = navigationColorField(content, "Дорога свободна",
                map.trafficFreeColor, finalNavigation, preferences,
                value -> map.trafficFreeColor = value);
        ColorField trafficLightColor = navigationColorField(content,
                "Небольшое затруднение", map.trafficLightColor,
                finalNavigation, preferences, value -> map.trafficLightColor = value);
        ColorField trafficHardColor = navigationColorField(content, "Плотное движение",
                map.trafficHardColor, finalNavigation, preferences,
                value -> map.trafficHardColor = value);
        ColorField trafficVeryHardColor = navigationColorField(content, "Сильная пробка",
                map.trafficVeryHardColor, finalNavigation, preferences,
                value -> map.trafficVeryHardColor = value);
        ColorField trafficBlockedColor = navigationColorField(content, "Дорога перекрыта",
                map.trafficBlockedColor, finalNavigation, preferences,
                value -> map.trafficBlockedColor = value);
        ColorField trafficUnknownColor = navigationColorField(content, "Нет данных",
                map.trafficUnknownColor, finalNavigation, preferences,
                value -> map.trafficUnknownColor = value);
        SliderField trafficGradient = slider(content, "Длина перехода цветов пробок",
                map.trafficGradientLength, 0, 100, 1, " %");

        Runnable updateDraftPreview = () -> {
                    map.enabled = mapEnabled.isChecked();
                    map.cameraMode = navigationCameraModeValue(
                            cameraMode.getSelectedItemPosition());
                    map.zoomDelta = zoom.value();
                    map.fixedZoomEnabled = fixedZoom.isChecked();
                    map.fixedZoomLevel = fixedZoomLevel.value();
                    map.tiltDegrees = tilt.intValue();
                    map.focusXPercent = focusX.intValue();
                    map.focusYPercent = focusY.intValue();
                    map.mapScalePercent = mapScale.intValue();
                    map.maximumFps = maximumFps.intValue();
                    applyDayNight(dayNight, map);
                    map.showRoute = route.isChecked();
                    map.showAlternativeRoutes = alternativeRoutes.isChecked();
                    map.showDestination = destination.isChecked();
                    map.showTraffic = traffic.isChecked();
                    map.showRouteTraffic = routeTraffic.isChecked();
                    map.showTrafficLights = trafficLights.isChecked();
                    map.showRouteTrafficLights = routeTrafficLights.isChecked();
                    map.showSpeedBumps = speedBumps.isChecked();
                    map.showRouteTurns = routeTurns.isChecked();
                    map.showLaneGuidance = laneGuidance.isChecked();
                    map.showHudSpeedCameras = hudSpeedCameras.isChecked();
                    map.showPois = pois.isChecked();
                    map.showBuildings = buildings.isChecked();
                    map.showLabels = labels.isChecked();
                    map.showParks = parks.isChecked();
                    map.showWater = water.isChecked();
                    map.showModels = models.isChecked();
                    map.showCursor = cursor.isChecked();
                    map.roadsOnly = roadsOnly.isChecked();
                    map.cursorScalePercent = cursorScale.intValue();
                    map.laneGuidanceScalePercent = laneGuidanceScale.intValue();
                    map.laneGuidanceCardColor = laneCardColor.value();
                    map.laneGuidanceSignsColor = laneSignsColor.value();
                    map.laneGuidanceBorderColor = laneBorderColor.value();
                    map.laneGuidanceBorderWidthPx = laneBorderWidth.intValue();
                    map.laneGuidanceCornerRadiusPx = laneStockCorners.isChecked() ? -1 : laneCorners.intValue();
                    map.alternativeRouteColor = alternativeRouteColor.value;
                    map.alternativeRouteWidth = alternativeRouteWidth.value();
                    map.alternativeCalloutScalePercent = alternativeCalloutScale.intValue();
                    map.alternativeCalloutTextSizeSp = alternativeCalloutTextSize.value();
                    map.alternativeCalloutBackgroundColor = alternativeCalloutBackground.value;
                    map.alternativeCalloutOpacityPercent = alternativeCalloutOpacity.intValue();
                    map.alternativeCalloutTextColor = alternativeCalloutText.value;
                    map.alternativeCalloutBorderColor = alternativeCalloutBorder.value;
                    map.alternativeCalloutBorderWidthDp =
                            alternativeCalloutBorderWidth.value();
                    map.alternativeCalloutCornerRadiusDp = alternativeCalloutCorners.value();
                    map.alternativeCalloutHorizontalPaddingDp =
                            alternativeCalloutHorizontalPadding.value();
                    map.alternativeCalloutVerticalPaddingDp =
                            alternativeCalloutVerticalPadding.value();
                    map.alternativeCalloutLeaderLengthDp = alternativeCalloutLeader.value();
                    map.cameraScalePercent = cameraScale.intValue();
                    map.cameraDirectionLengthPercent = cameraDirectionLength.intValue();
                    map.cameraDirectionWidthPercent = cameraDirectionWidth.intValue();
                    map.cameraDirectionColor = cameraDirectionColor.value;
                    map.cameraDirectionOpacityPercent = cameraDirectionOpacity.intValue();
                    map.trafficLightScalePercent = trafficLightScale.intValue();
                    map.routeTrafficLightScalePercent =
                            routeTrafficLightScale.intValue();
                    map.trafficLightCardColor = trafficLightCardColor.value;
                    map.speedBumpScalePercent = speedBumpScale.intValue();
                    map.routeTurnLengthPercent = routeTurnLength.intValue();
                    map.routeTurnHeadSizePercent = routeTurnHeadSize.intValue();
                    map.routeTurnFillColor = routeTurnFillColor.value;
                    map.routeTurnOutlineColor = routeTurnOutlineColor.value;
                    map.routeTurnOutlineWidth = routeTurnOutlineWidth.value();
                    map.routeLabelScalePercent = routeLabelScale.intValue();
                    map.roadEventScalePercent = roadEventScale.intValue();
                    map.destinationScalePercent = destinationScale.intValue();
                    map.manualLayerPrioritiesEnabled = manualLayerPriorities.isChecked();
                    map.cursorColor = cursorColor.value;
                    map.cursorOutlineColor = cursorOutline.value;
                    map.routeColor = routeColor.value;
                    map.routeOutlineColor = routeOutline.value;
                    map.roadColor = roadColor.value;
                    map.routeWidthPercent = routeWidthPercent.intValue();
                    map.roadWidthPercent = roadWidthPercent.intValue();
                    map.routeOutlineWidth = routeOutlineWidth.value();
                    map.cameraDirectionLayerPriority =
                            cameraDirectionLayerPriority.intValue();
                    map.roadEventLayerPriority = roadEventLayerPriority.intValue();
                    map.alternativeRouteLayerPriority =
                            alternativeRouteLayerPriority.intValue();
                    map.routeLayerPriority = routeLayerPriority.intValue();
                    map.alternativeCalloutLayerPriority =
                            alternativeCalloutLayerPriority.intValue();
                    map.speedBumpLayerPriority = speedBumpLayerPriority.intValue();
                    map.destinationLayerPriority = destinationLayerPriority.intValue();
                    map.trafficLightLayerPriority = trafficLightLayerPriority.intValue();
                    map.routeTrafficLightLayerPriority =
                            routeTrafficLightLayerPriority.intValue();
                    map.routeTurnLayerPriority = map.routeLayerPriority;
                    map.laneGuidanceLayerPriority = laneGuidanceLayerPriority.intValue();
                    map.cursorLayerPriority = cursorLayerPriority.intValue();
                    map.trafficFreeColor = trafficFreeColor.value;
                    map.trafficLightColor = trafficLightColor.value;
                    map.trafficHardColor = trafficHardColor.value;
                    map.trafficVeryHardColor = trafficVeryHardColor.value;
                    map.trafficBlockedColor = trafficBlockedColor.value;
                    map.trafficUnknownColor = trafficUnknownColor.value;
                    map.trafficGradientLength = trafficGradient.value();
                    if (persistNavigationConfiguration(finalNavigation, preferences)) {
                        if (mapEdges != null) {
                            mapEdges.apply();
                            refresh(mapElement.id, true);
                        }
                        // Make the projected panel re-read map enable/opacity immediately. When
                        // disabled this revokes its Surface instead of retaining an idle lease.
                        sendBroadcast(new android.content.Intent(
                                InstrumentPanelStore.ACTION_CONFIG_CHANGED)
                                .setPackage(getPackageName()));
                        preview.updateConfig(config);
                    }
                
        };
        dezz.status.widget.settings.SettingsLivePreview.bind(scroll, updateDraftPreview);
        new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle("Независимая карта приборной панели")
                .setView(scroll)
                .setPositiveButton("Применить", (dialog, which) -> { updateDraftPreview.run(); })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void editClusterRoadEvents(
            @NonNull NavigationIntegrationConfig navigation,
            @NonNull NavigationIntegrationConfig.MapProfile profile,
            @NonNull Preferences preferences) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = dialogColumn();
        scroll.addView(content);
        content.addView(text("Для каждого события: не показывать, показывать всегда или только "
                + "когда MapKit пометил его как находящееся на активном маршруте. Направление "
                + "камер берётся из штатных данных Яндекса.",
                12, 0xFFB8C0CC));
        String[] modes = {"Не показывать", "Всегда", "Только на маршруте"};
        List<RoadEventControl> controls = new ArrayList<>();
        String lastGroup = "";
        for (NavigationIntegrationConfig.RoadEventSpec spec
                : NavigationIntegrationConfig.HUD_ROAD_EVENTS) {
            if (!spec.group.equals(lastGroup)) {
                TextView group = text(spec.group, 15, Color.WHITE);
                group.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                content.addView(group, marginTop(lastGroup.isEmpty() ? 10 : 18));
                lastGroup = spec.group;
            }
            content.addView(label(spec.title), marginTop(6));
            Spinner mode = new Spinner(this);
            mode.setAdapter(new ArrayAdapter<>(this,
                    android.R.layout.simple_spinner_dropdown_item, modes));
            mode.setSelection(roadEventModePosition(profile.roadEventMode(spec.tag)));
            content.addView(mode);
            controls.add(new RoadEventControl(spec.tag, mode));
        }
        Runnable updateDraftPreview = () -> {
                    for (RoadEventControl control : controls) {
                        profile.setRoadEventMode(control.tag, roadEventModeValue(
                                control.mode.getSelectedItemPosition()));
                    }
                    persistNavigationConfiguration(navigation, preferences);
                
        };
        dezz.status.widget.settings.SettingsLivePreview.bind(scroll, updateDraftPreview);
        new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle("Дорожные события приборной панели")
                .setView(scroll)
                .setPositiveButton("Применить", (dialog, which) -> { updateDraftPreview.run(); })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private static int roadEventModePosition(
            @NonNull NavigationIntegrationConfig.RoadEventMode mode) {
        if (mode == NavigationIntegrationConfig.RoadEventMode.ALWAYS) return 1;
        if (mode == NavigationIntegrationConfig.RoadEventMode.ROUTE_ONLY) return 2;
        return 0;
    }

    @NonNull
    private static NavigationIntegrationConfig.RoadEventMode roadEventModeValue(int position) {
        if (position == 1) return NavigationIntegrationConfig.RoadEventMode.ALWAYS;
        if (position == 2) return NavigationIntegrationConfig.RoadEventMode.ROUTE_ONLY;
        return NavigationIntegrationConfig.RoadEventMode.HIDDEN;
    }

    private static final class RoadEventControl {
        @NonNull final String tag;
        @NonNull final Spinner mode;

        RoadEventControl(@NonNull String tag, @NonNull Spinner mode) {
            this.tag = tag;
            this.mode = mode;
        }
    }

    private void refresh(@Nullable String selectionId, boolean persist) {
        config.normalize();
        preview.updateConfig(config);
        preview.instruments().select(selectionId);
        if (persist) persist(false);
    }

    private void persist(boolean toast) {
        if (store == null || config == null) return;
        store.save(config);
        sendBroadcast(new android.content.Intent(InstrumentPanelStore.ACTION_CONFIG_CHANGED)
                .setPackage(getPackageName()));
        if (toast) Toast.makeText(this, "Предпросмотр обновлён", Toast.LENGTH_SHORT).show();
    }

    @Override protected void flushSettingsDraft() { persist(false); }
    @Override public View settingsPreview() { return preview; }

    private boolean containsMap() {
        for (InstrumentElementConfig element : config.elements) {
            if (element.type == InstrumentElementType.NAV_MAP) return true;
        }
        return false;
    }

    private void updateSelection(@Nullable InstrumentElementConfig element) {
        if (selection == null) return;
        ((View) selection.getParent()).setVisibility(element == null ? View.GONE : View.VISIBLE);
        selection.setText(element == null ? "Элемент не выбран"
                : element.type.label + " · " + element.style.label
                + " · " + element.x + "," + element.y
                + " · " + element.width + "×" + element.height);
    }

    @NonNull private LinearLayout dialogColumn() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(24), dp(8), dp(24), dp(8));
        return content;
    }

    @NonNull private static String[] styleLabels(@NonNull InstrumentStyleFamily[] styles) {
        String[] labels = new String[styles.length];
        for (int index = 0; index < styles.length; index++) labels[index] = styles[index].label;
        return labels;
    }

    @NonNull private static String[] infoMetricLabels(@NonNull InstrumentInfoMetric[] metrics) {
        String[] labels = new String[metrics.length];
        for (int index = 0; index < metrics.length; index++) labels[index] = metrics[index].label;
        return labels;
    }

    private static boolean isDigitalValueElement(@NonNull InstrumentElementType type) {
        switch (type) {
            case DIGITAL_SPEEDOMETER:
            case DIGITAL_TACHOMETER:
            case ODOMETER:
            case FUEL_GAUGE:
            case BATTERY_GAUGE:
            case RANGE:
            case AMBIENT_TEMPERATURE:
            case COOLANT_TEMPERATURE:
            case INSTANT_CONSUMPTION:
            case AVERAGE_CONSUMPTION:
            case TRIP_CONSUMPTION:
            case CURRENT_TRIP_DISTANCE:
            case CURRENT_TRIP_DURATION:
            case CURRENT_TRIP_AVERAGE_SPEED:
                return true;
            default:
                return false;
        }
    }

    /** Fine-grained editor for the stock-like route summary card. */
    private final class NavigationInfoControls {
        @NonNull private final LinearLayout parent;
        @NonNull private final InstrumentElementConfig source;
        @NonNull private final Map<String, SliderField> numbers = new LinkedHashMap<>();
        @NonNull private final Map<String, ColorField> colors = new LinkedHashMap<>();
        private Switch showIcon;
        private Switch reserveIconSpace;
        private Switch showManeuverDetails;
        private ManeuverPaddingEditor cardPadding;
        @NonNull private final Map<String, Switch> booleans = new LinkedHashMap<>();
        private OptionalColorButton sourceSignColor, sourceTextColor, sourceBadgeColor;

        NavigationInfoControls(@NonNull LinearLayout parent,
                               @NonNull InstrumentElementConfig source) {
            this.parent = parent;
            this.source = source;
        }

        void addViews() {
            boolean routeSummary = source.type
                    == InstrumentElementType.NAVIGATION_ROUTE_SUMMARY;
            boolean standaloneCard = source.type
                    == InstrumentElementType.NAV_MANEUVER_CARD;
            if (!routeSummary) {
                if (!standaloneCard) {
                    parent.addView(section("Исходный знак Навигатора"), marginTop(12));
                    showIcon = switchView("Показывать исходный знак слева",
                            source.options.optBoolean("showManeuverIcon", true));
                    reserveIconSpace = switchView("Сохранять место, пока знак ещё не пришёл",
                            source.options.optBoolean("reserveManeuverIconSpace", true));
                    parent.addView(showIcon);
                    parent.addView(reserveIconSpace);
                    number("maneuverIconAreaPercent", "Ширина области знака",
                            15, 5, 40, 1, " %");
                    number("maneuverIconScalePercent", "Размер исходного знака",
                            100, 25, 250, 5, " %");
                    number("maneuverIconGapPx", "Расстояние от знака до данных",
                            10, 0, 100, 1, " px");
                    color("maneuverIconBackgroundColor", "Фон области знака",
                            "#FF2B2E35");
                    number("maneuverIconBackgroundOpacityPercent", "Непрозрачность фона знака",
                            100, 0, 100, 1, " %");
                    number("maneuverIconCornerRadiusPx", "Скругление фона знака",
                            12, 0, 100, 1, " px");
                }

                parent.addView(section("Табличка манёвра"), marginTop(12));
                color("maneuverCardColor", "Цвет таблички",
                        standaloneCard ? "#FF0758E8" : "#00000000");
                color("maneuverCardBorderColor", "Цвет обводки", "#00000000");
                number("maneuverCardBorderWidthPx", "Толщина обводки", 0, 0, 24, 1, " px");
                number("maneuverCardCornerRadiusPx", "Скругление таблички", 0, 0, 80, 1, " px");
                sourceSignColor = new OptionalColorButton(InstrumentPanelSettingsActivity.this, parent,
                        "Цвет исходных знаков и стрелок", source.options.optString("sourceSignColor", null));
                sourceTextColor = new OptionalColorButton(InstrumentPanelSettingsActivity.this, parent,
                        "Цвет текста указателей", source.options.optString("sourceTextColor", null));
                sourceBadgeColor = new OptionalColorButton(InstrumentPanelSettingsActivity.this, parent,
                        "Фон исходных указателей", source.options.optString("sourceBadgeColor", null));
                if (standaloneCard) {
                    toggle("autoWidth", "Автоширина", false);
                    toggle("autoHeight", "Автовысота", false);
                    parent.addView(text("Левый верхний угол остаётся на месте. Автоширина "
                            + "растёт вправо не дальше заданной ширины, автовысота — вниз "
                            + "по числу строк.", 12, 0xFFB8C0CC), marginTop(6));
                }

                parent.addView(section("Данные ближайшего манёвра"), marginTop(12));
                cardPadding = new ManeuverPaddingEditor(parent, source.options,
                        switchView("Раздельные отступы", source.options.optBoolean("separateCardPadding", false)),
                        (group, label, value) -> slider(group, label, value, 0, 60, 1, " px").control);
                number("textRowGapPx", "Между строками", 2, 0, 60, 1, " px");
                if (standaloneCard) {
                    parent.addView(text("Отступ слева сдвигает знак и все строки вместе. "
                            + "Для подгонки рамки по высоте включите автовысоту.", 12, 0xFFB8C0CC), marginTop(4));
                } else {
                    showManeuverDetails = switchView(
                            "Показывать указатели и дополнительную строку",
                            source.options.optBoolean("showManeuverDetails", true));
                    parent.addView(showManeuverDetails);
                    number("maneuverDetailsHeightPercent", "Высота области",
                            42, 20, 65, 1, " %");
                    number("maneuverDetailsGapPx", "Отступ до данных маршрута",
                            4, 0, 100, 1, " px");
                    number("maneuverDetailRowGapPx", "Отступ дополнительной строки",
                            2, 0, 100, 1, " px");
                }
                number("maneuverDetailTextSizeSp", "Размер основного текста",
                        18, 8, 120, 1, " sp");
                number("distanceFontSizeSp", "Размер расстояния до манёвра",
                        34, 8, 160, 1, " sp");
                toggle("distanceSingleLine",
                        "Расстояние: не переносить текст на новую строку", true);
                number("maneuverAuxiliaryTextSizeSp", "Размер дополнительного текста",
                        14, 8, 120, 1, " sp");
                number("directionFontSizeSp", "Размер названия улицы / направления",
                        18, 8, 120, 1, " sp");
                toggle("directionSingleLine",
                        "Улица / направление: не переносить текст на новую строку", true);
                number("roadBadgeFontSizeSp", "Размер номера съезда / указателя",
                        18, 8, 120, 1, " sp");
                toggle("roadBadgeSingleLine",
                        "Номер съезда / указатель: не переносить текст на новую строку", true);
                number("auxiliaryFontSizeSp", "Размер дополнительной информации",
                        14, 8, 120, 1, " sp");
                toggle("auxiliarySingleLine",
                        "Дополнительная информация: не переносить текст на новую строку", true);
                color("maneuverDetailTextColor", "Цвет текста", "#FFFFFFFF");
                color("auxiliaryColor", "Фон дополнительной информации",
                        source.options.optString("maneuverAuxiliaryColor", "#E60B4DB5"));
                color("auxiliaryTextColor", "Текст дополнительной информации",
                        source.options.optString("maneuverAuxiliaryTextColor", "#FFFFFFFF"));

                if (standaloneCard) {
                    parent.addView(section("Компоновка исходного знака"), marginTop(12));
                    number("arrowAreaPercent", "Доля места для знака", 38, 10, 75, 1, " %");
                    number("arrowTextGapPx", "Между знаком и расстоянием по горизонтали",
                            6, 0, 80, 1, " px");
                    number("sourceIconScalePercent", "Размер исходного знака",
                            100, 25, 250, 5, " %");
                } else {
                    parent.addView(section("Отступы знака"), marginTop(12));
                    padding("maneuverIconPadding", 5, 5, 5, 5, 160);
                }
            } else {
                parent.addView(text("Отдельная сводка как в Навигаторе — без боковых "
                        + "и нижних кнопок.", 12, 0xFFB8C0CC), marginTop(6));
            }

            if (standaloneCard) return;

            parent.addView(section("Шрифты данных"), marginTop(12));
            number("distanceTextSizeSp", "Оставшееся расстояние",
                    25, 8, 120, 1, " sp");
            number("arrivalTextSizeSp", "Время прибытия",
                    25, 8, 120, 1, " sp");
            number("durationTextSizeSp", "Оставшееся время",
                    25, 8, 120, 1, " sp");
            number("metricGapPx", "Расстояние между значениями",
                    10, 0, 100, 1, " px");
            number("metricsVerticalPercent", "Положение значений по высоте",
                    44, 0, 100, 1, " %");

            parent.addView(section("Прогресс маршрута"), marginTop(12));
            number("progressBarHeightPx", "Толщина прогресс-бара",
                    14, 2, 80, 1, " px");
            number("progressBarTopGapPx", "Отступ над прогресс-баром",
                    9, 0, 100, 1, " px");
            number("progressBarCornerRadiusPx", "Скругление прогресс-бара",
                    7, 0, 60, 1, " px");
            number("progressMarkerScalePercent", "Размер маркера на прогресс-баре",
                    100, 25, 250, 5, " %");
            if (routeSummary) {
                color("freeColor", "Свободно", "#FF72E300");
                color("lightColor", "Небольшая пробка", "#FFFFCC00");
                color("hardColor", "Затруднение", "#FFFF3B30");
                color("veryHardColor", "Тяжёлая пробка", "#FFB00020");
                color("blockedColor", "Перекрыто", "#FF7A1FA2");
                color("unknownColor", "Нет данных", "#FF8E8E93");
                color("markerColor", "Маркер положения", "#FFFFC400");
            }

            parent.addView(section("Карточка и внутренние отступы"), marginTop(12));
            color("faceColor", "Цвет карточки", "#FF15171B");
            number("faceOpacityPercent", "Непрозрачность карточки",
                    93, 0, 100, 1, " %");
            number("faceCornerRadiusPx", "Скругление карточки",
                    18, 0, 160, 1, " px");
            color("faceBorderColor", "Цвет рамки карточки", "#00000000");
            number("faceBorderWidthPx", "Толщина рамки карточки",
                    0, 0, 24, 1, " px");
            padding("contentPadding", 14, 10, 14, 10, 160);
        }

        private void number(@NonNull String key, @NonNull String title, int fallback,
                            int minimum, int maximum, int step, @NonNull String suffix) {
            numbers.put(key, slider(parent, title, source.options.optInt(key, fallback),
                    minimum, maximum, step, suffix));
        }

        private void padding(@NonNull String prefix, int left, int top,
                             int right, int bottom, int maximum) {
            String[] suffixes = {"LeftPx", "TopPx", "RightPx", "BottomPx"};
            String[] labels = {"Слева", "Сверху", "Справа", "Снизу"};
            int[] fallbacks = {left, top, right, bottom};
            for (int index = 0; index < suffixes.length; index++) {
                String key = prefix + suffixes[index];
                number(key, labels[index], fallbacks[index], 0, maximum, 1, " px");
            }
        }

        private void color(@NonNull String key, @NonNull String title,
                           @NonNull String fallback) {
            colors.put(key, colorField(parent, title,
                    source.options.optString(key, fallback)));
        }

        private void toggle(@NonNull String key, @NonNull String title,
                            boolean fallback) {
            Switch control = switchView(title, source.options.optBoolean(key, fallback));
            booleans.put(key, control);
            parent.addView(control);
        }

        void apply(@NonNull InstrumentElementConfig target) {
            if (cardPadding != null) cardPadding.apply(target.options);
            if (sourceSignColor != null) {
                setOption(target, "sourceSignColor", sourceSignColor.value());
                setOption(target, "sourceTextColor", sourceTextColor.value());
                setOption(target, "sourceBadgeColor", sourceBadgeColor.value());
            }
            if (showIcon != null) {
                setOption(target, "showManeuverIcon", showIcon.isChecked());
            }
            if (reserveIconSpace != null) {
                setOption(target, "reserveManeuverIconSpace", reserveIconSpace.isChecked());
            }
            if (showManeuverDetails != null) {
                setOption(target, "showManeuverDetails", showManeuverDetails.isChecked());
            }
            for (Map.Entry<String, SliderField> entry : numbers.entrySet()) {
                setOption(target, entry.getKey(), entry.getValue().intValue());
            }
            for (Map.Entry<String, ColorField> entry : colors.entrySet()) {
                setOption(target, entry.getKey(), entry.getValue().value);
            }
            for (Map.Entry<String, Switch> entry : booleans.entrySet()) {
                setOption(target, entry.getKey(), entry.getValue().isChecked());
            }
        }
    }

    /** Fine-grained editor for the independently positioned traffic-jam forecast card. */
    private final class TrafficJamControls {
        @NonNull private final LinearLayout parent;
        @NonNull private final InstrumentElementConfig source;
        @NonNull private final Map<String, SliderField> numbers = new LinkedHashMap<>();
        @NonNull private final Map<String, ColorField> colors = new LinkedHashMap<>();

        TrafficJamControls(@NonNull LinearLayout parent,
                           @NonNull InstrumentElementConfig source) {
            this.parent = parent;
            this.source = source;
        }

        void addViews() {
            parent.addView(text("Модуль показывается только пока Яндекс Навигатор передаёт "
                    + "прогноз текущей пробки; без данных вся плашка скрывается.",
                    12, 0xFFB8C0CC), marginTop(6));
            parent.addView(section("Текст"), marginTop(12));
            color("textColor", "Цвет текста", "#FFFFFFFF");
            number("textSizeSp", "Размер текста", 30, 8, 120, 1, " sp");

            parent.addView(section("Плашка"), marginTop(12));
            color("faceColor", "Цвет плашки", "#F21B1F24");
            number("faceOpacityPercent", "Непрозрачность плашки",
                    100, 0, 100, 1, " %");
            number("faceCornerRadiusPx", "Скругление плашки",
                    16, 0, 160, 1, " px");
            color("faceBorderColor", "Цвет рамки", "#00000000");
            number("faceBorderWidthPx", "Толщина рамки",
                    0, 0, 24, 1, " px");

            parent.addView(section("Внутренние отступы"), marginTop(12));
            number("contentPaddingLeftPx", "Слева", 12, 0, 160, 1, " px");
            number("contentPaddingTopPx", "Сверху", 5, 0, 160, 1, " px");
            number("contentPaddingRightPx", "Справа", 12, 0, 160, 1, " px");
            number("contentPaddingBottomPx", "Снизу", 5, 0, 160, 1, " px");
        }

        private void number(@NonNull String key, @NonNull String title, int fallback,
                            int minimum, int maximum, int step,
                            @NonNull String suffix) {
            numbers.put(key, slider(parent, title, source.options.optInt(key, fallback),
                    minimum, maximum, step, suffix));
        }

        private void color(@NonNull String key, @NonNull String title,
                           @NonNull String fallback) {
            colors.put(key, colorField(parent, title,
                    source.options.optString(key, fallback)));
        }

        void apply(@NonNull InstrumentElementConfig target) {
            for (Map.Entry<String, SliderField> entry : numbers.entrySet()) {
                setOption(target, entry.getKey(), entry.getValue().intValue());
            }
            for (Map.Entry<String, ColorField> entry : colors.entrySet()) {
                setOption(target, entry.getKey(), entry.getValue().value);
            }
        }
    }

    private static void setOption(@NonNull InstrumentElementConfig element,
                                  @NonNull String key, boolean value) {
        try {
            element.options.put(key, value);
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static void setOption(@NonNull InstrumentElementConfig element,
                                  @NonNull String key, int value) {
        try {
            element.options.put(key, value);
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static void setOption(@NonNull InstrumentElementConfig element,
                                  @NonNull String key, @Nullable String value) {
        try {
            element.options.put(key, value);
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    @NonNull private SeekBar.OnSeekBarChangeListener seekListener(@NonNull IntConsumer consumer) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress,
                                                    boolean fromUser) {
                consumer.accept(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };
    }

    private interface IntConsumer { void accept(int value); }

    /** Bounded visual map value; no keyboard and no malformed numeric input. */
    @NonNull private SliderField slider(@NonNull LinearLayout parent, @NonNull String title,
                                        double initial, double minimum, double maximum,
                                        double step, @NonNull String suffix) {
        TextView valueLabel = label("");
        parent.addView(valueLabel, marginTop(7));
        SeekBar control = new dezz.status.widget.settings.SettingsSeekBar(this, minimum, step, suffix);
        int steps = Math.max(1, (int) Math.round((maximum - minimum) / step));
        control.setMax(steps);
        SliderField result = new SliderField(
                title, suffix, minimum, step, control, valueLabel);
        result.setValue(initial);
        control.setOnSeekBarChangeListener(seekListener(ignored -> result.updateLabel()));
        parent.addView(control);
        return result;
    }

    private static final class SliderField {
        @NonNull final String title;
        @NonNull final String suffix;
        final double minimum;
        final double step;
        @NonNull final SeekBar control;
        @NonNull final TextView valueLabel;

        SliderField(@NonNull String title, @NonNull String suffix, double minimum,
                    double step, @NonNull SeekBar control, @NonNull TextView valueLabel) {
            this.title = title;
            this.suffix = suffix;
            this.minimum = minimum;
            this.step = step;
            this.control = control;
            this.valueLabel = valueLabel;
        }

        double value() { return minimum + control.getProgress() * step; }

        int intValue() { return (int) Math.round(value()); }

        void setValue(double value) {
            int progress = (int) Math.round((value - minimum) / step);
            control.setProgress(Math.max(0, Math.min(control.getMax(), progress)));
            updateLabel();
        }

        void setEnabled(boolean enabled) {
            control.setEnabled(enabled);
            control.setAlpha(enabled ? 1f : 0.35f);
            valueLabel.setAlpha(enabled ? 1f : 0.45f);
        }

        void updateLabel() {
            double current = value();
            String rendered = Math.abs(current - Math.rint(current)) < 0.0001
                    ? Integer.toString((int) Math.rint(current))
                    : String.format(Locale.ROOT, "%.2f", current)
                            .replaceAll("0+$", "").replaceAll("\\.$", "");
            valueLabel.setText(title + ": " + rendered + suffix);
        }
    }

    private void addCameraPresets(@NonNull LinearLayout parent, @NonNull Spinner cameraMode,
                                  @NonNull SliderField zoom, @NonNull SliderField tilt,
                                  @NonNull SliderField focusX, @NonNull SliderField focusY) {
        parent.addView(label("Быстрые варианты камеры"), marginTop(7));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button top = button("2D сверху");
        top.setOnClickListener(view -> {
            cameraMode.setSelection(1);
            zoom.setValue(0);
            tilt.setValue(0);
            focusX.setValue(50);
            focusY.setValue(55);
        });
        Button city = button("3D город");
        city.setOnClickListener(view -> {
            cameraMode.setSelection(0);
            zoom.setValue(0);
            tilt.setValue(55);
            focusX.setValue(50);
            focusY.setValue(70);
        });
        Button highway = button("3D трасса");
        highway.setOnClickListener(view -> {
            cameraMode.setSelection(0);
            zoom.setValue(-1);
            tilt.setValue(68);
            focusX.setValue(50);
            focusY.setValue(76);
        });
        for (Button control : new Button[]{top, city, highway}) {
            row.addView(control, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        parent.addView(row);
    }

    @NonNull private Spinner navigationCameraModeSpinner(@NonNull String mode) {
        Spinner result = spinner(new String[]{
                "По маршруту", "Север всегда сверху", "По направлению движения",
                "Свободное положение"
        });
        if ("NORTH_UP".equals(mode)) result.setSelection(1);
        else if ("HEADING_UP".equals(mode)) result.setSelection(2);
        else if ("FREE".equals(mode)) result.setSelection(3);
        else result.setSelection(0);
        return result;
    }

    @NonNull private static String navigationCameraModeValue(int position) {
        if (position == 1) return "NORTH_UP";
        if (position == 2) return "HEADING_UP";
        if (position == 3) return "FREE";
        return "FOLLOW_ROUTE";
    }

    @NonNull private Spinner dayNightSpinner(boolean automatic, boolean night) {
        Spinner result = spinner(new String[]{"Автоматически", "Всегда день", "Всегда ночь"});
        result.setSelection(automatic ? 0 : night ? 2 : 1);
        return result;
    }

    private static void applyDayNight(@NonNull Spinner control,
                                      @NonNull NavigationIntegrationConfig.MapProfile map) {
        int selection = control.getSelectedItemPosition();
        map.automaticDayNight = selection == 0;
        map.nightMode = selection == 2;
    }

    @NonNull private Spinner spinner(@NonNull String[] values) {
        Spinner result = new Spinner(this);
        result.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, values));
        return result;
    }

    @NonNull private ColorField navigationColorField(
            @NonNull LinearLayout parent,
            @NonNull String title,
            @NonNull String initial,
            @NonNull NavigationIntegrationConfig navigation,
            @NonNull Preferences preferences,
            @NonNull ColorSelectionListener setter) {
        return colorField(parent, title, initial, selected -> {
            setter.onSelected(selected);
            persistNavigationConfiguration(navigation, preferences);
        });
    }

    @NonNull private ColorField opaqueNavigationColorField(
            @NonNull LinearLayout parent,
            @NonNull String title,
            @NonNull String initial,
            @NonNull NavigationIntegrationConfig navigation,
            @NonNull Preferences preferences,
            @NonNull ColorSelectionListener setter) {
        return colorField(parent, title, initial,
                AppleColorPickerDialog.Options.opaque(), selected -> {
                    setter.onSelected(selected);
                    persistNavigationConfiguration(navigation, preferences);
                });
    }

    @NonNull private InheritedColorField inheritableNavigationColorField(
            @NonNull LinearLayout parent,
            @NonNull String title,
            @Nullable String initial,
            @NonNull NavigationIntegrationConfig navigation,
            @NonNull Preferences preferences,
            @NonNull InheritedColorSelectionListener setter) {
        InheritedColorField field = new InheritedColorField(initial);
        MaterialButton button = new MaterialButton(this);
        AppleColorPickerDialog.decorateButton(
                button, title, initial, "Штатный цвет Яндекса");
        button.setOnClickListener(view -> AppleColorPickerDialog.show(
                this, title, field.value,
                AppleColorPickerDialog.Options.opaqueInheritable(),
                new AppleColorPickerDialog.Listener() {
                    private void apply(@Nullable String selected) {
                        field.value = selected;
                        AppleColorPickerDialog.decorateButton(
                                button, title, selected, "Штатный цвет Яндекса");
                    }

                    @Override public void onPreview(@Nullable String selected) {
                        apply(selected);
                    }

                    @Override public void onSelected(@Nullable String selected) {
                        apply(selected);
                        setter.onSelected(selected);
                        persistNavigationConfiguration(navigation, preferences);
                    }
                }));
        LinearLayout.LayoutParams params = marginTop(5);
        params.height = dp(52);
        parent.addView(button, params);
        return field;
    }

    private boolean persistNavigationConfiguration(
            @NonNull NavigationIntegrationConfig navigation,
            @NonNull Preferences preferences) {
        try {
            navigation.normalize();
            String encoded = navigation.toJson().toString();
            boolean stored = preferences.navigationIntegrationConfigJson.commit(encoded);
            String verified = preferences.navigationIntegrationConfigJson.get();
            if (!stored || !encoded.equals(verified)) {
                throw new IllegalStateException(
                        "Записанное значение не прошло контрольное чтение");
            }
            NavigationHudEndpointService.requestConfigurationRefresh(this);
            return true;
        } catch (Exception failure) {
            Toast.makeText(this, "Не удалось сохранить настройки карты: "
                    + failure.getMessage(), Toast.LENGTH_LONG).show();
            return false;
        }
    }

    @NonNull private ColorField colorField(@NonNull LinearLayout parent, @NonNull String title,
                                           @NonNull String initial) {
        return colorField(parent, title, initial,
                AppleColorPickerDialog.Options.standard(), null);
    }

    @NonNull private ColorField colorField(@NonNull LinearLayout parent, @NonNull String title,
                                           @NonNull String initial,
                                           @Nullable ColorSelectionListener selectionListener) {
        return colorField(parent, title, initial,
                AppleColorPickerDialog.Options.standard(), selectionListener);
    }

    @NonNull private ColorField colorField(@NonNull LinearLayout parent, @NonNull String title,
                                           @NonNull String initial,
                                           @NonNull AppleColorPickerDialog.Options options,
                                           @Nullable ColorSelectionListener selectionListener) {
        ColorField field = new ColorField(initial);
        MaterialButton button = new MaterialButton(this);
        button.setText(title);
        button.setAllCaps(false);
        AppleColorPickerDialog.decorateButton(button, title, initial);
        button.setOnClickListener(view -> AppleColorPickerDialog.show(
                this, title, field.value, options,
                new AppleColorPickerDialog.Listener() {
                    private boolean apply(@Nullable String selected) {
                        if (selected == null || selected.trim().isEmpty()) return false;
                        field.value = selected;
                        AppleColorPickerDialog.decorateButton(button, title, field.value);
                        return true;
                    }

                    @Override public void onPreview(@Nullable String selected) { apply(selected); }

                    @Override public void onSelected(@Nullable String selected) {
                        if (apply(selected) && selectionListener != null) {
                            selectionListener.onSelected(field.value);
                        }
                    }
                }));
        LinearLayout.LayoutParams params = marginTop(5);
        params.height = dp(52);
        parent.addView(button, params);
        return field;
    }

    private static final class ColorField {
        @NonNull String value;

        ColorField(@NonNull String value) { this.value = value; }
    }

    private static final class InheritedColorField {
        @Nullable String value;

        InheritedColorField(@Nullable String value) { this.value = value; }
    }

    private interface ColorSelectionListener {
        void onSelected(@NonNull String selected);
    }

    private interface InheritedColorSelectionListener {
        void onSelected(@Nullable String selected);
    }

    @NonNull private Button button(@NonNull String title) {
        Button view = new Button(this);
        view.setText(title);
        view.setAllCaps(false);
        view.setTextSize(12f);
        return view;
    }

    @NonNull private Switch switchView(@NonNull String title, boolean checked) {
        Switch view = new Switch(this);
        view.setText(title);
        view.setTextColor(Color.WHITE);
        view.setChecked(checked);
        view.setPadding(dp(8), 0, dp(8), 0);
        return view;
    }

    @NonNull private TextView label(@NonNull String value) {
        return text(value, 13, 0xFFD5DCE6);
    }

    @NonNull private TextView section(@NonNull String value) {
        TextView view = text(value, 16, Color.WHITE);
        view.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return view;
    }

    @NonNull private TextView text(@NonNull String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    @NonNull private LinearLayout.LayoutParams fixed(int widthDp) {
        return new LinearLayout.LayoutParams(dp(widthDp), ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    @NonNull private LinearLayout.LayoutParams marginTop(int topDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(topDp);
        return params;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    /** Keeps the live editor at the exact physical 1920:720 aspect ratio. */
    private static final class DesignPreview extends FrameLayout {
        DesignPreview(@NonNull android.content.Context context) { super(context); }

        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int maxWidth = MeasureSpec.getSize(widthMeasureSpec);
            int maxHeight = MeasureSpec.getSize(heightMeasureSpec);
            int width = maxWidth;
            int height = Math.round(width * InstrumentPanelConfig.DESIGN_HEIGHT
                    / (float) InstrumentPanelConfig.DESIGN_WIDTH);
            if (height > maxHeight) {
                height = maxHeight;
                width = Math.round(height * InstrumentPanelConfig.DESIGN_WIDTH
                        / (float) InstrumentPanelConfig.DESIGN_HEIGHT);
            }
            super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        }
    }
}
