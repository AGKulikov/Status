/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;

import dezz.status.widget.settings.SettingsEditorLayout;
import dezz.status.widget.settings.SettingsSection;
import dezz.status.widget.settings.SettingsStyle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dezz.status.widget.ha.HaBrickConfig;
import dezz.status.widget.ha.HaBrickConfigStore;
import dezz.status.widget.ha.api.HaApiController;
import dezz.status.widget.ha.api.HaEntity;
import dezz.status.widget.ha.api.HaEntityCatalog;
import dezz.status.widget.ha.api.HaEntityMapper;
import dezz.status.widget.ha.api.HaWebSocketConnector;
import dezz.status.widget.integration.ConnectorType;
import dezz.status.widget.integration.ActionBinding;
import dezz.status.widget.integration.SourceBinding;
import dezz.status.widget.launcher.SmartHomeIconResolver;
import dezz.status.widget.popup.PopupItemConfig;
import dezz.status.widget.popup.PopupItemConfigStore;
import dezz.status.widget.scenario.RuleSet;
import dezz.status.widget.scenario.ScenarioPresets;

/** Catalog-first settings and binding wizard for the direct Home Assistant connector. */
public final class HomeAssistantSettingsActivity extends dezz.status.widget.settings.SettingsActivity {
    private static final int MAX_RENDERED_ENTITIES = 200;

    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable statusTick = new Runnable() {
        @Override public void run() {
            refreshStatus();
            main.postDelayed(this, 1_000L);
        }
    };

    private Preferences prefs;
    private HaBrickConfigStore mainStore;
    private PopupItemConfigStore popupStore;
    private String targetPopupOverlayId = PopupItemConfig.DEFAULT_OVERLAY_ID;
    private CheckBox enabled;
    private CheckBox keepAwake;
    private EditText baseUrl;
    private EditText token;
    private EditText search;
    private TextView status;
    private LinearLayout catalogContainer;
    private HaEntityCatalog shownCatalog = HaEntityCatalog.empty();
    private String shownConnectionDetail = "";

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Preferences(this);
        String requestedOverlay = getIntent().getStringExtra(PopupSettingsActivity.EXTRA_OVERLAY_ID);
        if (requestedOverlay != null && !requestedOverlay.trim().isEmpty()) {
            targetPopupOverlayId = dezz.status.widget.automation.AutomationContract
                    .requireSafeId(requestedOverlay);
        }
        mainStore = new HaBrickConfigStore(prefs);
        popupStore = new PopupItemConfigStore(prefs);
        View screen = buildScreen();
        setContentView(screen);
        dezz.status.widget.settings.SettingsBackNavigation.install(this, screen);
        reloadCatalog();
    }

    @Override protected void onResume() {
        super.onResume();
        main.removeCallbacks(statusTick);
        main.post(statusTick);
        reloadCatalog();
    }

    @Override protected void onPause() {
        main.removeCallbacks(statusTick);
        super.onPause();
    }

    @Override protected void onPostCreate(@Nullable Bundle state) {
        super.onPostCreate(state);
        if (state == null && !getIntent().hasExtra(dezz.status.widget.settings.SettingsAppearance.EXTRA_FOCUS)) {
            boolean pick = getIntent().getBooleanExtra(AutomationSettingsActivity.EXTRA_PICK_DEVICE, false)
                    || getIntent().hasExtra(PopupSettingsActivity.EXTRA_OVERLAY_ID) && SmartHomeStatus.homeAssistantReady();
            SettingsEditorLayout.showField(pick ? search : enabled);
        }
    }

    private View buildScreen() {
        NestedScrollView scroll = new NestedScrollView(this);
        LinearLayout page = column();
        page.setPadding(dp(20), dp(20), dp(20), dp(48));
        scroll.addView(page, matchWrap());

        enabled = check("Использовать Home Assistant", prefs.haApiEnabled.get());
        keepAwake = check("Поддерживать соединение при погасшем экране",
                prefs.haKeepAwake.get());
        page.addView(SettingsEditorLayout.section(enabled, SettingsSection.MAIN, "Подключение"), matchWrap());
        status = label("");
        page.addView(status, topMargin(4));
        baseUrl = field(page, "Адрес Home Assistant", prefs.haBaseUrl.get());
        baseUrl.setHint("http://homeassistant.local:8123");
        page.addView(label("Для внешнего доступа используйте HTTPS, VPN или доверенный обратный прокси."));
        token = field(page, "Токен доступа Home Assistant", "");
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        token.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        token.setHint("Оставьте пустым, чтобы сохранить текущий токен");
        page.addView(keepAwake);

        LinearLayout connectionActions = row();
        Button save = new Button(this);
        save.setText("Сохранить и подключиться");
        dezz.status.widget.settings.SettingsEditSession session =
                dezz.status.widget.settings.SettingsEditSession.find(this);
        if (session != null && session.isNested()) save.setVisibility(View.GONE);
        save.setOnClickListener(view -> saveConnection());
        connectionActions.addView(save, weighted());
        page.addView(connectionActions, topMargin(8));

        LinearLayout devices = column();
        page.addView(SettingsEditorLayout.section(devices, SettingsSection.CONTENT, "Устройства"), matchWrap());
        search = field(devices, "Поиск по названию, ID, состоянию или атрибуту", "");
        Button refresh = smallButton("Обновить устройства");
        refresh.setOnClickListener(v -> refreshCatalog());
        devices.addView(refresh, topMargin(8));
        devices.addView(label("Выберите состояние устройства или отдельный атрибут."), topMargin(8));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count,
                                                    int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before,
                                                int count) {
                renderCatalog();
            }
            @Override public void afterTextChanged(Editable value) {}
        });
        catalogContainer = column();
        page.addView(catalogContainer, matchWrap());
        return scroll;
    }

    private void saveConnection() {
        dezz.status.widget.settings.SettingsEditSession session=dezz.status.widget.settings.SettingsEditSession.find(this);
        if(session!=null&&session.apply(this)){
            token.setText("");
            Toast.makeText(this,session.isNested()?"Подключение выполнится после сохранения в основном редакторе":"Настройки Home Assistant сохранены",Toast.LENGTH_SHORT).show();
            main.postDelayed(this::reloadCatalog,1_500L);
        }
    }
    @Override protected void flushSettingsDraft() {
        if(enabled==null)return;
        String endpoint=text(baseUrl),replacementToken=text(token),preservedToken=prefs.haAccessToken.get();
        if(enabled.isChecked()){
            HaWebSocketConnector.Config.deriveWebSocketUrl(endpoint);
            if(replacementToken.isEmpty()&&preservedToken.isEmpty())throw new IllegalArgumentException("Укажите долгосрочный токен доступа Home Assistant");
        }
        if(!replacementToken.isEmpty()&&!replacementToken.equals(preservedToken))prefs.haAccessToken.set(replacementToken);
        prefs.haApiEnabled.set(enabled.isChecked());prefs.haBaseUrl.set(endpoint);prefs.haKeepAwake.set(keepAwake.isChecked());
    }

    private void refreshStatus() {
        if (status == null) return;
        String detail = HaApiController.connectionDetail();
        status.setText(SmartHomeStatus.homeAssistant(prefs));
        boolean newSnapshot = !detail.equals(shownConnectionDetail)
                && detail.contains(" entities synchronized");
        shownConnectionDetail = detail;
        HaApiController current = HaApiController.active();
        if (current != null) {
            // State events may arrive several times per second. Keep the latest immutable
            // snapshot available to search without hashing the whole catalog or rebuilding Views.
            shownCatalog = current.catalog();
            if (newSnapshot) renderCatalog();
        }
    }

    private void refreshCatalog() {
        HaApiController current = HaApiController.active();
        if (current == null) {
            SettingsEditorLayout.showField(enabled);
            Toast.makeText(this, "Сохраните настройки подключения и дождитесь соединения.", Toast.LENGTH_LONG).show();
            return;
        }
        current.refreshCatalog().whenComplete((catalog, failure) -> main.post(() -> {
            if (failure != null) {
                Toast.makeText(this, "Не удалось обновить устройства. Проверьте соединение.",
                        Toast.LENGTH_LONG).show();
            } else {
                shownCatalog = catalog;
                shownConnectionDetail = HaApiController.connectionDetail();
                renderCatalog();
                Toast.makeText(this, "Список устройств обновлён", Toast.LENGTH_SHORT).show();
            }
        }));
    }

    private void reloadCatalog() {
        HaApiController current = HaApiController.active();
        if (current != null) shownCatalog = current.catalog();
        shownConnectionDetail = HaApiController.connectionDetail();
        renderCatalog();
    }

    private void renderCatalog() {
        if (catalogContainer == null) return;
        catalogContainer.removeAllViews();
        String query = search == null ? "" : text(search).toLowerCase(Locale.ROOT);
        if (shownCatalog.isEmpty()) {
            catalogContainer.addView(label("Каталог пока пуст. Сохраните подключение, дождитесь "
                    + "подключения и нажмите «Обновить устройства»."), topMargin(12));
            return;
        }

        List<HaEntity> entities = new ArrayList<>(shownCatalog.values());
        entities.sort(Comparator.comparing(entity ->
                (friendlyName(entity) + " " + entity.entityId()).toLowerCase(Locale.ROOT)));
        int matches = 0;
        int rendered = 0;
        for (HaEntity entity : entities) {
            String searchable = (entity.entityId() + " " + friendlyName(entity) + " "
                    + entity.state() + " " + entity.attributes()).toLowerCase(Locale.ROOT);
            if (!query.isEmpty() && !searchable.contains(query)) continue;
            matches++;
            if (rendered >= MAX_RENDERED_ENTITIES) continue;
            catalogContainer.addView(entityCard(entity, valueChoices(entity)), cardParams());
            rendered++;
        }
        if (matches == 0) {
            catalogContainer.addView(label("Ничего не найдено"), topMargin(12));
        } else if (matches > rendered) {
            catalogContainer.addView(label("Показаны первые " + rendered + " из " + matches
                    + " совпадений. Уточните запрос в поиске, чтобы увидеть нужную сущность."),
                    topMargin(12));
        }
    }

    private LinearLayout entityCard(HaEntity entity, List<ValueChoice> choices) {
        LinearLayout card = card();
        card.addView(heading(friendlyName(entity), 18));
        card.addView(label(entity.entityId() + " · state: " + entity.state()
                + (entity.lastUpdated().isEmpty() ? "" : "\nОбновлено: " + entity.lastUpdated())));

        for (ValueChoice choice : choices) {
            LinearLayout valueCard = column();
            valueCard.setPadding(dp(8), dp(8), dp(8), dp(8));
            GradientDrawable background = new GradientDrawable();
            background.setColor(0x227F7F7F);
            background.setCornerRadius(dp(8));
            valueCard.setBackground(background);

            TextView value = new TextView(this);
            value.setText(choice.label + "\n" + choice.path + " = " + displayValue(choice.value));
            value.setTextSize(14);
            valueCard.addView(value, matchWrap());

            LinearLayout actions = row();
            Button addMain = smallButton("В строку состояния");
            addMain.setOnClickListener(view -> addMain(entity, choice));
            actions.addView(addMain, weighted());
            Button addPopup = smallButton("Во всплывающее окно");
            addPopup.setOnClickListener(view -> addPopup(entity, choice));
            actions.addView(addPopup, weighted());
            valueCard.addView(actions, topMargin(4));
            card.addView(valueCard, topMargin(7));
        }
        return card;
    }

    private List<ValueChoice> valueChoices(HaEntity entity) {
        List<ValueChoice> result = new ArrayList<>();
        result.add(new ValueChoice("Состояние", "state", entity.state()));
        List<Map.Entry<String, Object>> attributes =
                new ArrayList<>(entity.attributes().entrySet());
        attributes.sort(Map.Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER));
        for (Map.Entry<String, Object> attribute : attributes) {
            flattenAttribute(result, attribute.getKey(), attribute.getValue(), 0);
        }
        return result;
    }

    private void flattenAttribute(List<ValueChoice> out, String path, Object value, int depth) {
        if (depth < 6 && value instanceof Map<?, ?> && !((Map<?, ?>) value).isEmpty()) {
            List<Map.Entry<?, ?>> nested = new ArrayList<>(((Map<?, ?>) value).entrySet());
            nested.sort(Comparator.comparing(item -> String.valueOf(item.getKey()),
                    String.CASE_INSENSITIVE_ORDER));
            for (Map.Entry<?, ?> item : nested) {
                flattenAttribute(out, path + "." + item.getKey(), item.getValue(), depth + 1);
            }
            return;
        }
        out.add(new ValueChoice("Атрибут: " + path, "attributes." + path, value));
    }

    private void addMain(HaEntity entity, ValueChoice choice) {
        try {
            List<HaBrickConfig> items = new ArrayList<>(mainStore.loadMain());
            String id = uniqueMainId(bindingId(entity, choice), items);
            HaBrickConfig config = HaBrickConfig.create(id, items.size());
            config.name = friendlyName(entity) + " · " + choice.shortLabel();
            Preset preset = presetFor(entity, choice);
            config.sourceBinding = sourceBinding(entity, choice, preset.presentation);
            config.displayRules = preset.rules;
            config.defaultText = defaultText(entity, choice);
            items.add(config);
            mainStore.saveMain(items);
            ensureMainAutomationBlock();
            applyLiveSettings();
            Toast.makeText(this, "Добавлено в основную строку: " + config.name,
                    Toast.LENGTH_LONG).show();
            startActivity(VisualBrickEditorActivity.intent(this,
                    VisualBrickEditorActivity.SURFACE_MAIN, config.id));
        } catch (Exception error) {
            Toast.makeText(this, "Не удалось добавить: " + safeMessage(error),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void addPopup(HaEntity entity, ValueChoice choice) {
        try {
            List<PopupItemConfig> items = new ArrayList<>(popupStore.load());
            String id = uniquePopupId(bindingId(entity, choice), items);
            PopupItemConfig config = PopupItemConfig.create(id, items.size());
            config.overlayId = targetPopupOverlayId;
            config.automationId = id;
            config.name = friendlyName(entity) + " · " + choice.shortLabel();
            config.title = config.name;
            Preset preset = presetFor(entity, choice);
            config.sourceBinding = sourceBinding(entity, choice, preset.presentation);
            config.displayRules = preset.rules;
            config.defaultText = defaultText(entity, choice);
            config.icon = iconFor(entity, preset.presentation);
            if ("state".equals(choice.path) && isActionable(entity.domain())) {
                config.actionBinding = new ActionBinding(ConnectorType.HOME_ASSISTANT,
                        SourceBinding.DEFAULT_CONNECTOR_ID, entity.entityId(),
                        ActionBinding.OPERATION_TOGGLE, "{}");
                config.actionId = id + "_action";
            }
            items.add(config);
            popupStore.save(items);
            applyLiveSettings();
            Toast.makeText(this, "Добавлена всплывающая плитка: " + config.name,
                    Toast.LENGTH_LONG).show();
            startActivity(VisualBrickEditorActivity.intent(this,
                    VisualBrickEditorActivity.SURFACE_POPUP, config.id));
        } catch (Exception error) {
            Toast.makeText(this, "Не удалось добавить: " + safeMessage(error),
                    Toast.LENGTH_LONG).show();
        }
    }

    private SourceBinding sourceBinding(HaEntity entity, ValueChoice choice,
                                        String presentation) {
        return new SourceBinding(ConnectorType.HOME_ASSISTANT,
                SourceBinding.DEFAULT_CONNECTOR_ID, entity.entityId(), choice.path,
                presentation, "");
    }

    private Preset presetFor(HaEntity entity, ValueChoice choice) {
        String domain = entity.domain().toLowerCase(Locale.ROOT);
        String deviceClass = String.valueOf(entity.attribute("device_class"))
                .toLowerCase(Locale.ROOT);
        String path = choice.path.toLowerCase(Locale.ROOT);
        String state = String.valueOf(choice.value).toLowerCase(Locale.ROOT);
        boolean statePath = "state".equals(path);
        if ("cover".equals(domain) && statePath) {
            return new Preset(SourceBinding.PRESENTATION_COVER, ScenarioPresets.cover());
        }
        if ((statePath && ("temperature".equals(deviceClass)
                || unit(entity).contains("°c") || unit(entity).contains("°f")))
                || path.contains("temperature")) {
            return new Preset(SourceBinding.PRESENTATION_TEMPERATURE,
                    ScenarioPresets.temperature());
        }
        if (choice.value instanceof Boolean || (statePath
                && ("binary_sensor".equals(domain) || "input_boolean".equals(domain)
                || "switch".equals(domain) || "light".equals(domain)
                || "fan".equals(domain) || "on".equals(state) || "off".equals(state)
                || "true".equals(state) || "false".equals(state)))) {
            return new Preset(SourceBinding.PRESENTATION_BOOLEAN,
                    ScenarioPresets.booleanState());
        }
        return new Preset(SourceBinding.PRESENTATION_RAW, ScenarioPresets.raw());
    }

    private static String defaultText(HaEntity entity, ValueChoice choice) {
        if ("state".equals(choice.path)) {
            return HaEntityMapper.suggestedPresentation(entity).text();
        }
        return displayValue(choice.value);
    }

    private String iconFor(HaEntity entity, String presentation) {
        return SmartHomeIconResolver.suggest(entity.domain(),
                String.valueOf(entity.attribute("device_class")), presentation,
                friendlyName(entity));
    }

    private static boolean isActionable(String domain) {
        switch (domain) {
            case "button":
            case "cover":
            case "fan":
            case "input_boolean":
            case "input_button":
            case "light":
            case "lock":
            case "scene":
            case "script":
            case "switch":
                return true;
            default: return false;
        }
    }

    private void ensureMainAutomationBlock() {
        List<BrickType> order = BrickType.parseOrder(prefs.brickOrder.get());
        if (!order.contains(BrickType.HOME_ASSISTANT)) {
            order.add(BrickType.HOME_ASSISTANT);
            prefs.brickOrder.set(BrickType.serializeOrder(order));
        }
    }

    private void applyLiveSettings() {
        android.content.Context app=getApplicationContext();
        dezz.status.widget.settings.SettingsEditSession.afterApply(this,"ha-runtime",()->{
            WidgetService service=WidgetService.getInstance();if(service!=null)service.applyPreferences();else WidgetServiceStarter.startIfNeeded(app);
        });
    }

    private static String friendlyName(HaEntity entity) {
        Object value = entity.attribute("friendly_name");
        String name = value == null ? "" : String.valueOf(value).trim();
        return name.isEmpty() ? entity.entityId() : name;
    }

    private static String unit(HaEntity entity) {
        Object value = entity.attribute("unit_of_measurement");
        return value == null ? "" : String.valueOf(value).toLowerCase(Locale.ROOT);
    }

    private static String bindingId(HaEntity entity, ValueChoice choice) {
        String raw = "ha_" + entity.entityId() + "_" + choice.path;
        String safe = raw.replaceAll("[^A-Za-z0-9._-]", "_")
                .replace('.', '_').replaceAll("_+", "_");
        if (safe.length() > 96) safe = safe.substring(0, 96);
        return safe;
    }

    private static String uniqueMainId(String base, List<HaBrickConfig> items) {
        String candidate = base;
        int suffix = 2;
        while (containsMainId(items, candidate)) candidate = withSuffix(base, suffix++);
        return candidate;
    }

    private static boolean containsMainId(List<HaBrickConfig> items, String id) {
        for (HaBrickConfig item : items) if (id.equals(item.id)) return true;
        return false;
    }

    private static String uniquePopupId(String base, List<PopupItemConfig> items) {
        String candidate = base;
        int suffix = 2;
        while (containsPopupId(items, candidate)) candidate = withSuffix(base, suffix++);
        return candidate;
    }

    private static boolean containsPopupId(List<PopupItemConfig> items, String id) {
        for (PopupItemConfig item : items) if (id.equals(item.id)) return true;
        return false;
    }

    private static String withSuffix(String base, int suffix) {
        String value = "_" + suffix;
        int length = Math.min(base.length(), 127 - value.length());
        return base.substring(0, length) + value;
    }

    private LinearLayout card() {
        LinearLayout layout = column();
        layout.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable background = new GradientDrawable();
        background.setColor(surfaceColor());
        background.setStroke(dp(1), 0x557F7F7F);
        background.setCornerRadius(dp(16));
        layout.setBackground(background);
        return layout;
    }

    private EditText field(LinearLayout parent, String title, String value) {
        TextView caption = label(title);
        caption.setTextSize(SettingsStyle.textSp(this));
        caption.setAlpha(1f);
        caption.setTextColor(SettingsStyle.ink(this));
        parent.addView(caption, topMargin(10));
        EditText input = new EditText(this);
        input.setId(View.generateViewId());
        input.setSaveEnabled(false);
        caption.setLabelFor(input.getId());
        input.setContentDescription(title);
        input.setText(value);
        input.setSingleLine(true);
        parent.addView(input, matchWrap());
        return input;
    }

    private CheckBox check(String value, boolean checked) {
        CheckBox view = new CheckBox(this);
        view.setText(value);
        view.setChecked(checked);
        view.setMinHeight(dp(48));
        return view;
    }

    private Button smallButton(String value) {
        Button button = new Button(this);
        button.setText(value);
        button.setTextSize(11);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        return button;
    }

    private TextView heading(String value, float size) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        return view;
    }

    private TextView label(String value) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(13);
        view.setTextColor(SettingsStyle.muted(this));
        return view;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        return layout;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private LinearLayout.LayoutParams topMargin(int valueDp) {
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(valueDp);
        return params;
    }

    private LinearLayout.LayoutParams cardParams() { return topMargin(12); }

    private int surfaceColor() { return SettingsStyle.surface(this); }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static String text(EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private static String displayValue(Object value) {
        if (value == null) return "null";
        String text = String.valueOf(value);
        return text.length() <= 300 ? text : text.substring(0, 300) + "…";
    }

    private static String safeMessage(Throwable error) {
        String message = error == null ? "" : error.getMessage();
        return message == null || message.trim().isEmpty()
                ? (error == null ? "неизвестная ошибка" : error.getClass().getSimpleName())
                : message;
    }

    private static Throwable rootCause(Throwable failure) {
        Throwable result = failure;
        while (result.getCause() != null) result = result.getCause();
        return result;
    }

    private static final class ValueChoice {
        final String label;
        final String path;
        final Object value;

        ValueChoice(String label, String path, Object value) {
            this.label = label;
            this.path = path;
            this.value = value;
        }

        String shortLabel() {
            return "state".equals(path) ? "Состояние"
                    : path.substring("attributes.".length());
        }
    }

    private static final class Preset {
        final String presentation;
        final RuleSet rules;

        Preset(String presentation, RuleSet rules) {
            this.presentation = presentation;
            this.rules = rules;
        }
    }
}
