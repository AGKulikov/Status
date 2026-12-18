/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import androidx.appcompat.app.AlertDialog;
import java.util.Comparator;
import dezz.status.widget.car.CarDiagnosticValue;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.CarSprutBinding;
import dezz.status.widget.car.CarSprutBindingStore;
import dezz.status.widget.car.CarTelemetryValue;
import dezz.status.widget.car.SprutCharacteristicConverter;
import dezz.status.widget.settings.SettingsDialogBuilder;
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

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;

import dezz.status.widget.settings.SettingsEditorLayout;
import dezz.status.widget.settings.SettingsSection;
import dezz.status.widget.settings.SettingsStyle;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import dezz.status.widget.ha.HaBrickConfig;
import dezz.status.widget.ha.HaBrickConfigStore;
import dezz.status.widget.integration.ActionBinding;
import dezz.status.widget.integration.ConnectorType;
import dezz.status.widget.integration.SourceBinding;
import dezz.status.widget.popup.PopupItemConfig;
import dezz.status.widget.popup.PopupItemConfigStore;
import dezz.status.widget.sprut.SprutCatalog;
import dezz.status.widget.sprut.SprutCatalogExpansion;
import dezz.status.widget.sprut.SprutCatalogIndex;
import dezz.status.widget.sprut.SprutHubCatalogStore;
import dezz.status.widget.sprut.SprutHubController;
import dezz.status.widget.sprut.SprutPath;
import dezz.status.widget.sprut.SprutProtocolAdapter;
import dezz.status.widget.sprut.SprutValueMapper;
import dezz.status.widget.sprut.preset.SprutPopupPreset;
import dezz.status.widget.sprut.preset.SprutPopupPresetEngine;
import dezz.status.widget.sprut.preset.SprutRuleSetFactory;
import dezz.status.widget.scenario.RuleSet;
import dezz.status.widget.scenario.ScenarioPresets;

/** Connection setup and catalog-first brick wizard for the direct Sprut.hub connector. */
public final class SprutHubSettingsActivity extends dezz.status.widget.settings.SettingsActivity {
    private static final int CATALOG_PAGE_SIZE = 24;
    private static final int MAX_RENDERED_SERVICES = 40;
    private static final int MAX_RENDERED_CHARACTERISTICS = 80;
    private static final long SEARCH_DEBOUNCE_MS = 275L;

    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private final ThreadPoolExecutor catalogWorker = new ThreadPoolExecutor(
            1, 1, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(1), runnable -> {
                Thread thread = new Thread(runnable, "spruthub-catalog-browser");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.AbortPolicy());
    private final Runnable statusTick = new Runnable() {
        @Override public void run() {
            refreshStatus();
            main.postDelayed(this, 1_000L);
        }
    };
    private final Runnable searchRender = () -> {
        catalogPage = 0;
        expandedAccessoryId = -1L;
        expandedServiceId = -1L;
        renderCatalog();
    };
    private final Runnable delayedReload = this::reloadCatalog;

    private Preferences prefs;
    private CarSprutBindingStore carBindingStore;
    private List<CarSprutBinding> carBindings;
    private List<CarDiagnosticValue> diagnosticValues = new ArrayList<>();
    private int diagnosticsRequestGeneration;
    private TextView carDiagnosticsStatus;
    private LinearLayout carDiagnosticsContainer;
    private boolean requestedCarData;
    private HaBrickConfigStore mainStore;
    private PopupItemConfigStore popupStore;
    private String targetPopupOverlayId = PopupItemConfig.DEFAULT_OVERLAY_ID;
    private final SprutPopupPresetEngine presetEngine = new SprutPopupPresetEngine();
    private CheckBox enabled;
    private CheckBox keepAwake;
    private EditText url;
    private EditText email;
    private EditText password;
    private EditText serial;
    private EditText search;
    private TextView status;
    private LinearLayout catalogContainer;
    private SprutCatalog shownCatalog = SprutCatalog.empty();
    @Nullable private SprutCatalogIndex catalogIndex;
    @Nullable private SprutCatalog indexingCatalog;
    @Nullable private Future<?> indexingTask;
    @Nullable private Future<?> catalogLoadTask;
    @Nullable private Future<?> renderTask;
    private final Map<SprutPath, TextView> visibleCharacteristicViews = new LinkedHashMap<>();
    private int catalogPage;
    private long expandedAccessoryId = -1L;
    private long expandedServiceId = -1L;
    private int catalogGeneration;
    private int renderGeneration;
    private int lifecycleGeneration;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Preferences(this);
        carBindingStore = new CarSprutBindingStore(prefs);
        carBindings = carBindingStore.load();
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
    }

    @Override protected void onResume() {
        super.onResume();
        lifecycleGeneration++;
        main.removeCallbacks(statusTick);
        main.post(statusTick);
        reloadCatalog();
    }

    @Override protected void onPause() {
        main.removeCallbacks(statusTick);
        main.removeCallbacks(searchRender);
        main.removeCallbacks(delayedReload);
        lifecycleGeneration++;
        catalogGeneration++;
        renderGeneration++;
        cancelTask(catalogLoadTask);
        catalogLoadTask = null;
        cancelTask(renderTask);
        renderTask = null;
        cancelTask(indexingTask);
        indexingTask = null;
        indexingCatalog = null;
        super.onPause();
    }

    @Override protected void onDestroy() {
        catalogGeneration++;
        renderGeneration++;
        lifecycleGeneration++;
        cancelTask(catalogLoadTask);
        cancelTask(renderTask);
        cancelTask(indexingTask);
        catalogWorker.shutdownNow();
        super.onDestroy();
    }

    @Override protected void onPostCreate(@Nullable Bundle state) {
        super.onPostCreate(state);
        if (state == null && !getIntent().hasExtra(dezz.status.widget.settings.SettingsAppearance.EXTRA_FOCUS)) {
            boolean pick = getIntent().getBooleanExtra(AutomationSettingsActivity.EXTRA_PICK_DEVICE, false)
                    || getIntent().hasExtra(PopupSettingsActivity.EXTRA_OVERLAY_ID) && SprutHubController.isSynced();
            SettingsEditorLayout.showField(pick ? search : enabled);
        }
    }

    private View buildScreen() {
        NestedScrollView scroll = new NestedScrollView(this);
        LinearLayout page = column();
        page.setPadding(dp(20), dp(20), dp(20), dp(48));
        scroll.addView(page, matchWrap());

        enabled = check("Использовать Sprut.hub", prefs.sprutEnabled.get());
        keepAwake = check("Поддерживать соединение при погасшем экране",
                prefs.sprutKeepAwake.get());
        page.addView(SettingsEditorLayout.section(enabled, SettingsSection.MAIN, "Подключение"), matchWrap());
        status = label("");
        page.addView(status, topMargin(4));
        url = field(page, "Адрес Sprut.hub", prefs.sprutWebSocketUrl.get(), false);
        url.setHint("ws://192.168.1.2/spruthub");
        page.addView(label("Используйте ws:// только в доверенной локальной сети. Для внешнего доступа нужен VPN или wss://."));
        email = field(page, "Электронная почта", prefs.sprutEmail.get(), false);
        password = field(page, "Пароль", "", false);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        password.setHint("Оставьте пустым, чтобы сохранить текущий пароль");
        serial = field(page, "Серийный номер хаба", prefs.sprutHubSerial.get(), false);
        serial.setHint("Выбрать автоматически");
        page.addView(keepAwake);

        LinearLayout connectionActions = row();
        Button save = new Button(this);
        save.setText("Сохранить и подключиться");
        dezz.status.widget.settings.SettingsEditSession session =
                dezz.status.widget.settings.SettingsEditSession.find(this);
        if (session != null && session.isNested()) save.setVisibility(View.GONE);
        save.setOnClickListener(v -> saveConnection());
        connectionActions.addView(save, weighted());
        Button autoHub = smallButton("Выбрать хаб автоматически");
        autoHub.setOnClickListener(v -> {
            serial.setText("");
            dezz.status.widget.settings.SettingsEditSession.find(this).flushChanges();
        });
        connectionActions.addView(autoHub, weighted());
        page.addView(connectionActions, topMargin(8));

        LinearLayout devices = column();
        page.addView(SettingsEditorLayout.section(devices, SettingsSection.CONTENT, "Устройства"), matchWrap());
        search = field(devices, "Поиск по комнате, устройству или характеристике", "", false);
        Button refresh = smallButton("Обновить устройства");
        refresh.setOnClickListener(v -> refreshCatalog());
        devices.addView(refresh, topMargin(8));
        devices.addView(label("Выберите характеристику устройства или готовую плитку для всего сервиса."), topMargin(8));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                // Invalidate a worker result for the previous text immediately; the replacement
                // search itself remains debounced to avoid work for every keyboard event.
                renderGeneration++;
                cancelTask(renderTask);
                renderTask = null;
                main.removeCallbacks(searchRender);
                main.postDelayed(searchRender, SEARCH_DEBOUNCE_MS);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        catalogContainer = column();
        page.addView(catalogContainer, matchWrap());

        Button refreshCar = smallButton("Обновить показания автомобиля");
        refreshCar.setOnClickListener(v -> requestCarDiagnostics());
        page.addView(SettingsEditorLayout.section(refreshCar, SettingsSection.ADVANCED,
                "Данные автомобиля"), matchWrap());
        carDiagnosticsStatus = label("");
        page.addView(carDiagnosticsStatus, topMargin(8));
        carDiagnosticsContainer = new LinearLayout(this) {
            @Override public void onVisibilityAggregated(boolean visible) {
                super.onVisibilityAggregated(visible);
                if (visible && !requestedCarData && !isFinishing() && !isDestroyed()) {
                    requestCarDiagnostics();
                }
            }
        };
        carDiagnosticsContainer.setOrientation(LinearLayout.VERTICAL);
        page.addView(carDiagnosticsContainer, matchWrap());
        renderCarDiagnostics();
        return scroll;
    }

    private void saveConnection() {
        dezz.status.widget.settings.SettingsEditSession session=dezz.status.widget.settings.SettingsEditSession.find(this);
        if(session!=null&&session.apply(this)){
            password.setText("");
            Toast.makeText(this,session.isNested()?"Подключение выполнится после сохранения в основном редакторе":"Настройки Sprut.hub сохранены",Toast.LENGTH_SHORT).show();
            main.removeCallbacks(delayedReload);main.postDelayed(delayedReload,1_500L);
        }
    }
    @Override protected void flushSettingsDraft() {
        if(enabled==null)return;
        String endpoint=text(url),account=text(email),replacementPassword=text(password),preservedPassword=prefs.sprutPassword.get();
        // Offline maintenance must not require re-entering unchanged credentials.
        if (enabled.isChecked() && (!prefs.sprutEnabled.get()
                || !endpoint.equals(prefs.sprutWebSocketUrl.get())
                || !account.equals(prefs.sprutEmail.get()) || !replacementPassword.isEmpty()
                || !text(serial).equals(prefs.sprutHubSerial.get()))) {
            validateWebSocketUrl(endpoint);
            if(account.isEmpty())throw new IllegalArgumentException("Укажите email Sprut.hub");
            if(replacementPassword.isEmpty()&&preservedPassword.isEmpty())throw new IllegalArgumentException("Укажите пароль Sprut.hub");
        }
        // Encrypt before changing the other draft values; no connection starts during editing.
        if(!replacementPassword.isEmpty()&&!replacementPassword.equals(preservedPassword))prefs.sprutPassword.set(replacementPassword);
        prefs.sprutEnabled.set(enabled.isChecked());prefs.sprutWebSocketUrl.set(endpoint);prefs.sprutEmail.set(account);
        prefs.sprutHubSerial.set(text(serial));prefs.sprutKeepAwake.set(keepAwake.isChecked());
    }

    private void refreshStatus() {
        if (status == null) return;
        status.setText(SmartHomeStatus.sprut(prefs));
        SprutHubController current = SprutHubController.active();
        if (current != null) {
            SprutCatalog latest = current.catalog();
            if (latest != shownCatalog && (SprutHubController.isSynced()
                    || !latest.accessories().isEmpty())) installCatalog(latest);
            else refreshVisibleCharacteristicValues();
        }
    }

    private void refreshCatalog() {
        SprutHubController current = SprutHubController.active();
        if (current == null) {
            SettingsEditorLayout.showField(enabled);
            Toast.makeText(this, "Сохраните настройки подключения и дождитесь соединения.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        final int expectedLifecycle = lifecycleGeneration;
        current.refreshCatalog().whenComplete((catalog, failure) -> main.post(() -> {
            if (expectedLifecycle != lifecycleGeneration || isFinishing() || isDestroyed()) {
                return;
            }
            if (failure != null) {
                Toast.makeText(this, "Не удалось обновить устройства. Проверьте соединение.",
                        Toast.LENGTH_LONG).show();
            } else {
                installCatalog(catalog);
                Toast.makeText(this, "Устройства обновлены", Toast.LENGTH_SHORT).show();
            }
        }));
    }

    private void reloadCatalog() {
        cancelTask(catalogLoadTask);
        catalogLoadTask = null;
        SprutHubController current = SprutHubController.active();
        if (current != null && (SprutHubController.isSynced()
                || !current.catalog().accessories().isEmpty())) {
            installCatalog(current.catalog());
            return;
        }
        final int generation = ++catalogGeneration;
        final int expectedLifecycle = lifecycleGeneration;
        showCatalogMessage("Загрузка сохранённого каталога…");
        catalogLoadTask = submitCatalogTask(() -> {
            SprutCatalog loaded = SprutCatalog.empty();
            JSONObject cached = new SprutHubCatalogStore(this).load();
            JSONObject rooms = cached == null ? null : cached.optJSONObject("rooms");
            JSONObject accessories = cached == null ? null : cached.optJSONObject("accessories");
            if (rooms != null && accessories != null) {
                try {
                    loaded = SprutProtocolAdapter.parseCatalog(rooms, accessories);
                } catch (RuntimeException ignored) {
                    loaded = SprutCatalog.empty();
                }
            }
            SprutCatalog result = loaded;
            main.post(() -> {
                if (generation == catalogGeneration && expectedLifecycle == lifecycleGeneration
                        && !isFinishing() && !isDestroyed()) {
                    installCatalog(result);
                }
            });
        });
    }

    /** Builds the expensive full-text index away from the Android UI thread. */
    private void installCatalog(SprutCatalog catalog) {
        cancelTask(catalogLoadTask);
        catalogLoadTask = null;
        cancelTask(renderTask);
        renderTask = null;
        if (catalog == shownCatalog) {
            if (catalogIndex != null) renderCatalog();
            // A pause/resume or delayed connector callback must not queue a second complete build
            // behind the one already indexing the same immutable snapshot.
            if (catalogIndex != null || indexingCatalog == catalog) return;
        }
        Future<?> previousIndex = indexingTask;
        cancelTask(previousIndex);
        shownCatalog = catalog == null ? SprutCatalog.empty() : catalog;
        if (requestedCarData && carDiagnosticsContainer != null && carDiagnosticsContainer.isShown())
            renderCarDiagnostics();
        catalogIndex = null;
        indexingCatalog = null;
        indexingTask = null;
        catalogPage = 0;
        expandedAccessoryId = -1L;
        expandedServiceId = -1L;
        visibleCharacteristicViews.clear();
        final int generation = ++catalogGeneration;
        renderGeneration++;
        if (shownCatalog.accessories().isEmpty()) {
            showCatalogMessage("Каталог пока пуст. Сохраните подключение, дождитесь подключения "
                    + "и нажмите «Обновить устройства».");
            return;
        }
        showCatalogMessage("Подготовка поиска: " + shownCatalog.accessories().size()
                + " устройств…");
        SprutCatalog source = shownCatalog;
        indexingCatalog = source;
        indexingTask = submitCatalogTask(() -> {
            SprutCatalogIndex built = SprutCatalogIndex.build(source);
            if (Thread.currentThread().isInterrupted()) return;
            main.post(() -> {
                if (generation != catalogGeneration || source != shownCatalog || isFinishing()
                        || isDestroyed()) {
                    return;
                }
                indexingCatalog = null;
                indexingTask = null;
                catalogIndex = built;
                renderCatalog();
            });
        });
        if (indexingTask == null) indexingCatalog = null;
    }

    @Nullable
    private Future<?> submitCatalogTask(Runnable work) {
        try {
            return catalogWorker.submit(work);
        } catch (RejectedExecutionException ignored) {
            return null;
        }
    }

    private void cancelTask(@Nullable Future<?> task) {
        if (task == null) return;
        task.cancel(true);
        // A cancelled queued FutureTask otherwise keeps the old catalog/query reachable until
        // the single worker eventually dequeues it. Purging makes the executor truly latest-only.
        catalogWorker.purge();
    }

    private void showCatalogMessage(String message) {
        if (catalogContainer == null) return;
        catalogContainer.removeAllViews();
        catalogContainer.addView(label(message), topMargin(12));
    }

    private static void validateWebSocketUrl(String endpoint) {
        final URI parsed;
        try {
            parsed = new URI(endpoint);
        } catch (URISyntaxException error) {
            throw new IllegalArgumentException("Некорректный WebSocket URL", error);
        }
        String scheme = parsed.getScheme();
        if (!("ws".equalsIgnoreCase(scheme) || "wss".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("URL должен начинаться с ws:// или wss://");
        }
        if (parsed.getHost() == null || parsed.getHost().trim().isEmpty()) {
            throw new IllegalArgumentException("В WebSocket URL не указан адрес хаба");
        }
        if (parsed.getUserInfo() != null || parsed.getFragment() != null) {
            throw new IllegalArgumentException("WebSocket URL не должен содержать логин или #fragment");
        }
    }

    private void renderCatalog() {
        if (catalogContainer == null) return;
        SprutCatalogIndex index = catalogIndex;
        if (index == null) return;
        SprutCatalogIndex.Query query = SprutCatalogIndex.Query.parse(
                search == null ? "" : text(search));
        int requestedPage = catalogPage;
        long requestedAccessory = expandedAccessoryId;
        long requestedService = expandedServiceId;
        int generation = ++renderGeneration;
        int expectedLifecycle = lifecycleGeneration;
        cancelTask(renderTask);
        renderTask = submitCatalogTask(() -> {
            SprutCatalogIndex.Page page = index.search(query, requestedPage, CATALOG_PAGE_SIZE);
            SprutCatalogExpansion.Result expansion = null;
            if (requestedAccessory >= 0L) {
                for (SprutCatalogIndex.Entry entry : page.entries()) {
                    if (entry.accessory().id() != requestedAccessory) continue;
                    expansion = SprutCatalogExpansion.compute(entry.accessory(), entry.roomName(),
                            query, requestedService, MAX_RENDERED_SERVICES,
                            MAX_RENDERED_CHARACTERISTICS);
                    break;
                }
            }
            CatalogRenderResult result = new CatalogRenderResult(page, expansion);
            main.post(() -> {
                if (generation != renderGeneration || expectedLifecycle != lifecycleGeneration
                        || index != catalogIndex || requestedAccessory != expandedAccessoryId
                        || requestedService != expandedServiceId || isFinishing() || isDestroyed()) {
                    return;
                }
                applyCatalogPage(result);
            });
        });
    }

    private void applyCatalogPage(CatalogRenderResult result) {
        SprutCatalogIndex.Page page = result.page;
        catalogPage = page.pageIndex();
        catalogContainer.removeAllViews();
        visibleCharacteristicViews.clear();
        if (page.totalMatches() == 0) {
            catalogContainer.addView(label("Ничего не найдено"), topMargin(12));
            return;
        }

        String range = (page.fromIndex() + 1) + "–" + page.toIndex();
        catalogContainer.addView(label("Показаны устройства " + range + " из "
                + page.totalMatches() + ". Поиск выполняется по всему каталогу; "
                + "одновременно раскрывается одно устройство и один сервис."), topMargin(12));
        if (page.pageCount() > 1) {
            catalogContainer.addView(buildPageNavigation(page), topMargin(8));
        }
        for (SprutCatalogIndex.Entry entry : page.entries()) {
            SprutCatalogExpansion.Result expansion = result.expansion != null
                    && result.expansion.accessory().id() == entry.accessory().id()
                    ? result.expansion : null;
            catalogContainer.addView(buildAccessoryCard(entry, expansion), cardParams());
        }

        if (page.pageCount() > 1) {
            catalogContainer.addView(buildPageNavigation(page), topMargin(12));
        }
    }

    private LinearLayout buildPageNavigation(SprutCatalogIndex.Page page) {
        LinearLayout navigation = row();
        Button previous = smallButton("Предыдущая страница");
        previous.setEnabled(page.pageIndex() > 0);
        previous.setOnClickListener(v -> showCatalogPage(page.pageIndex() - 1));
        navigation.addView(previous, weighted());
        TextView pageLabel = label("Страница " + (page.pageIndex() + 1) + " из "
                + page.pageCount());
        pageLabel.setGravity(Gravity.CENTER);
        navigation.addView(pageLabel, weighted());
        Button next = smallButton("Следующая страница");
        next.setEnabled(page.pageIndex() + 1 < page.pageCount());
        next.setOnClickListener(v -> showCatalogPage(page.pageIndex() + 1));
        navigation.addView(next, weighted());
        return navigation;
    }

    private void showCatalogPage(int page) {
        catalogPage = Math.max(0, page);
        expandedAccessoryId = -1L;
        expandedServiceId = -1L;
        renderCatalog();
    }

    private LinearLayout buildAccessoryCard(SprutCatalogIndex.Entry entry,
                                            @Nullable SprutCatalogExpansion.Result expansion) {
        SprutCatalog.Accessory accessory = entry.accessory();
        String room = entry.roomName();
        LinearLayout card = card();
        String name = firstNonBlank(accessory.name(), accessory.model(),
                "Устройство " + accessory.id());
        String title = (room.isEmpty() ? "" : room + " · ") + name;
        card.addView(heading(title, 19));
        card.addView(label("ID " + accessory.id() + " · "
                + (accessory.online() ? "online" : "offline")
                + (accessory.model().isEmpty() ? "" : " · " + accessory.model())
                + " · сервисов " + accessory.services().size()
                + " · значений " + entry.characteristicCount()));

        boolean expanded = expandedAccessoryId == accessory.id();
        Button expand = smallButton(expanded ? "Свернуть устройство" : "Выбрать устройство");
        expand.setOnClickListener(v -> {
            expandedAccessoryId = expanded ? -1L : accessory.id();
            expandedServiceId = -1L;
            renderCatalog();
        });
        card.addView(expand, topMargin(6));
        if (!expanded) return card;

        if (expansion == null || expansion.services().isEmpty()) {
            card.addView(label("В выбранном устройстве нет характеристик, подходящих под поиск."),
                    topMargin(8));
            return card;
        }
        for (SprutCatalogExpansion.ServiceResult service : expansion.services()) {
            card.addView(buildService(accessory, service), topMargin(12));
        }
        if (expansion.hasMoreServices()) {
            card.addView(label("Показаны " + expansion.services().size()
                    + " сервисов; доступно больше. Уточните поиск по названию сервиса или "
                    + "характеристики."),
                    topMargin(8));
        }
        return card;
    }

    private LinearLayout buildService(SprutCatalog.Accessory accessory,
                                      SprutCatalogExpansion.ServiceResult result) {
        SprutCatalog.Service service = result.service();
        LinearLayout group = column();
        int visibleCount = result.boundedCharacteristicCount();
        if (visibleCount == 0) {
            group.addView(heading(firstNonBlank(service.name(), service.type(), "Сервис"), 16));
            group.addView(label(service.type() + " · aId/sId " + accessory.id() + "/"
                    + service.id() + " · нет характеристик"));
            return group;
        }

        LinearLayout serviceHeader = row();
        serviceHeader.setGravity(Gravity.CENTER_VERTICAL);
        serviceHeader.addView(heading(firstNonBlank(service.name(), service.type(), "Сервис"), 16),
                weighted());
        Button preset = smallButton("Готовая плитка");
        preset.setOnClickListener(v -> addServicePreset(accessory, service));
        serviceHeader.addView(preset);
        boolean expanded = result.expanded();
        Button expand = smallButton(expanded ? "Свернуть" : "Значения");
        expand.setOnClickListener(v -> {
            expandedServiceId = expanded ? -1L : service.id();
            renderCatalog();
        });
        serviceHeader.addView(expand);
        group.addView(serviceHeader, matchWrap());
        group.addView(label(service.type() + " · aId/sId " + accessory.id() + "/" + service.id()
                + " · значений " + visibleCount
                + (result.hasMoreCharacteristics() ? "+" : "")));
        if (!expanded) return group;

        int rendered = 0;
        for (SprutCatalog.Characteristic characteristic : result.characteristics()) {
            LinearLayout characteristicRow = column();
            TextView value = new TextView(this);
            value.setText(characteristicText(characteristic));
            value.setTextSize(14);
            visibleCharacteristicViews.put(characteristic.path(), value);
            characteristicRow.addView(value, matchWrap());
            if (characteristic.readable()) {
                LinearLayout actions = row();
                Button mainButton = smallButton("В строку состояния");
                mainButton.setOnClickListener(v -> addMain(accessory, service, characteristic));
                actions.addView(mainButton, weighted());
                Button popupButton = smallButton("Во всплывающее окно");
                popupButton.setOnClickListener(v -> addPopup(accessory, service, characteristic));
                actions.addView(popupButton, weighted());
                characteristicRow.addView(actions, topMargin(4));
            }
            GradientDrawable divider = new GradientDrawable();
            divider.setColor(0x227F7F7F);
            characteristicRow.setBackground(divider);
            characteristicRow.setPadding(dp(8), dp(8), dp(8), dp(8));
            group.addView(characteristicRow, topMargin(6));
            rendered++;
        }
        if (result.hasMoreCharacteristics()) {
            group.addView(label("Показаны первые " + rendered
                    + " значений; доступно больше. Уточните поиск по названию "
                    + "характеристики."), topMargin(8));
        }
        return group;
    }

    private static final class CatalogRenderResult {
        private final SprutCatalogIndex.Page page;
        @Nullable private final SprutCatalogExpansion.Result expansion;

        private CatalogRenderResult(SprutCatalogIndex.Page page,
                                    @Nullable SprutCatalogExpansion.Result expansion) {
            this.page = page;
            this.expansion = expansion;
        }
    }

    private void refreshVisibleCharacteristicValues() {
        if (visibleCharacteristicViews.isEmpty()) return;
        for (Map.Entry<SprutPath, TextView> entry : visibleCharacteristicViews.entrySet()) {
            SprutCatalog.Characteristic latest = shownCatalog.find(entry.getKey());
            if (latest == null) continue;
            String text = characteristicText(latest);
            CharSequence previous = entry.getValue().getText();
            if (previous == null || !text.contentEquals(previous)) entry.getValue().setText(text);
        }
    }

    private String characteristicText(SprutCatalog.Characteristic characteristic) {
        SprutValueMapper.DisplayValue display = SprutValueMapper.toDisplayPayload(characteristic);
        return firstNonBlank(characteristic.name(), characteristic.type(), "Характеристика")
                + "  [cId " + characteristic.path().characteristicId() + "]\n"
                + "Сейчас: " + display.text() + " · "
                + (characteristic.readable() ? "read" : "")
                + (characteristic.writable() ? "/write" : "")
                + (characteristic.unit().isEmpty() ? "" : " · " + characteristic.unit());
    }

    private void addMain(SprutCatalog.Accessory accessory, SprutCatalog.Service service,
                         SprutCatalog.Characteristic characteristic) {
        try {
            List<HaBrickConfig> items = new ArrayList<>(mainStore.loadMain());
            String id = uniqueMainId("sprut_" + characteristic.path().stableId().replace('/', '_'),
                    items);
            HaBrickConfig config = HaBrickConfig.create(id, items.size());
            config.name = accessory.name() + " · "
                    + firstNonBlank(characteristic.name(), service.name(), characteristic.type());
            config.sourceBinding = sourceBinding(characteristic);
            config.displayRules = rulesFor(accessory, service, characteristic,
                    config.sourceBinding);
            SprutValueMapper.DisplayValue display =
                    SprutValueMapper.toDisplayPayload(characteristic);
            config.defaultText = display.text();
            items.add(config);
            mainStore.saveMain(items);
            ensureMainAutomationBlock();
            applyLiveSettings();
            Toast.makeText(this, "Добавлено в основную строку: " + config.name,
                    Toast.LENGTH_LONG).show();
            startActivity(VisualBrickEditorActivity.intent(this,
                    VisualBrickEditorActivity.SURFACE_MAIN, config.id));
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось добавить: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void addPopup(SprutCatalog.Accessory accessory, SprutCatalog.Service service,
                          SprutCatalog.Characteristic characteristic) {
        try {
            List<PopupItemConfig> items = new ArrayList<>(popupStore.load());
            String id = uniquePopupId("sprut_" + characteristic.path().stableId().replace('/', '_'),
                    items);
            PopupItemConfig config = PopupItemConfig.create(id, items.size());
            config.overlayId = targetPopupOverlayId;
            config.automationId = id;
            config.name = accessory.name() + " · "
                    + firstNonBlank(characteristic.name(), service.name(), characteristic.type());
            config.title = config.name;
            config.sourceBinding = sourceBinding(characteristic);
            config.displayRules = rulesFor(accessory, service, characteristic,
                    config.sourceBinding);
            config.icon = firstNonBlank(SprutValueMapper.iconFor(characteristic), "power");
            // A cover tile displays CurrentDoorState/CurrentPosition (read-only) but commands
            // TargetDoorState/TargetPosition.  Always derive the press action from the whole
            // typed service rather than assuming that the displayed characteristic is writable.
            // The preset engine fails closed if no semantically matching writable target exists.
            SprutPopupPreset preset = presetEngine.recommend(accessory, service);
            boolean appliedPresetAction = preset.primaryCharacteristicPath().isPresent()
                    && preset.primaryCharacteristicPath().get().equals(characteristic.path())
                    && applyPresetAction(config, preset);
            if (!appliedPresetAction && characteristic.writable()
                    && (characteristic.valueType() == SprutCatalog.ValueType.BOOLEAN
                    || characteristic.currentValue() instanceof Boolean)) {
                config.actionBinding = new ActionBinding(ConnectorType.SPRUTHUB, "default",
                        characteristic.path().stableId(), ActionBinding.OPERATION_TOGGLE, "{}");
                config.actionId = id + "_action";
            }
            items.add(config);
            popupStore.save(items);
            applyLiveSettings();
            Toast.makeText(this, "Добавлена всплывающая плитка: " + config.name,
                    Toast.LENGTH_LONG).show();
            startActivity(VisualBrickEditorActivity.intent(this,
                    VisualBrickEditorActivity.SURFACE_POPUP, config.id));
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось добавить: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void addServicePreset(SprutCatalog.Accessory accessory,
                                  SprutCatalog.Service service) {
        try {
            SprutPopupPreset preset = presetEngine.recommend(accessory, service);
            if (!preset.primaryCharacteristicPath().isPresent()) {
                throw new IllegalArgumentException("В сервисе нет читаемой характеристики");
            }
            List<PopupItemConfig> items = new ArrayList<>(popupStore.load());
            SprutPath primaryPath = preset.primaryCharacteristicPath().get();
            SprutCatalog.Characteristic primary = shownCatalog.find(primaryPath);
            String id = uniquePopupId("sprut_" + primaryPath.stableId().replace('/', '_'), items);
            PopupItemConfig config = PopupItemConfig.create(id, items.size());
            config.overlayId = targetPopupOverlayId;
            config.automationId = id;
            config.name = preset.title();
            config.title = preset.title();
            config.icon = preset.iconId();
            config.columnSpan = preset.columnSpan();
            config.rowSpan = preset.rowSpan();
            config.sourceBinding = new SourceBinding(ConnectorType.SPRUTHUB, "default",
                    primaryPath.stableId(), "", preset.presentation().name(), "");
            config.displayRules = SprutRuleSetFactory.fromPreset(preset);
            if (primary != null) {
                SprutValueMapper.DisplayValue display = SprutValueMapper.toDisplayPayload(primary);
                config.defaultText = display.text();
            }
            applyPresetAction(config, preset);
            items.add(config);
            popupStore.save(items);
            applyLiveSettings();
            Toast.makeText(this, "Создан пресет плитки: " + config.title,
                    Toast.LENGTH_LONG).show();
            startActivity(VisualBrickEditorActivity.intent(this,
                    VisualBrickEditorActivity.SURFACE_POPUP, config.id));
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось создать пресет: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    /** Applies only an action that still resolves to a writable value in the current snapshot. */
    private boolean applyPresetAction(PopupItemConfig config, SprutPopupPreset preset) {
        if (!preset.actionCharacteristicPath().isPresent()
                || !preset.actionOperation().isPresent()) return false;
        SprutCatalog.Characteristic target = shownCatalog.find(
                preset.actionCharacteristicPath().get());
        if (target == null || !target.writable()) return false;
        String operation = preset.actionOperation().get()
                == SprutPopupPreset.ActionOperation.TOGGLE
                ? ActionBinding.OPERATION_TOGGLE : ActionBinding.OPERATION_SET;
        String payload = preset.defaultActionPayload().isPresent()
                ? primitiveJson(preset.defaultActionPayload().get()) : "{}";
        // SET without a chosen value would be unsafe; leave it display-only until the user
        // selects a target. Cover/gate presets always provide their typed open endpoint.
        if (!ActionBinding.OPERATION_TOGGLE.equals(operation)
                && !preset.defaultActionPayload().isPresent()) return false;
        config.actionBinding = new ActionBinding(ConnectorType.SPRUTHUB, "default",
                target.path().stableId(), operation, payload);
        config.actionId = config.id + "_action";
        return true;
    }

    private SourceBinding sourceBinding(SprutCatalog.Characteristic characteristic) {
        String presentation = SourceBinding.PRESENTATION_AUTO;
        String key = (characteristic.type() + " " + characteristic.serviceType())
                .toLowerCase(Locale.ROOT);
        if (key.contains("doorstate") || key.contains("garage") || key.contains("cover")) {
            presentation = SourceBinding.PRESENTATION_COVER;
        } else if (key.contains("temperature") || key.contains("thermostat")) {
            presentation = SourceBinding.PRESENTATION_TEMPERATURE;
        } else if (characteristic.valueType() == SprutCatalog.ValueType.BOOLEAN) {
            presentation = SourceBinding.PRESENTATION_BOOLEAN;
        }
        return new SourceBinding(ConnectorType.SPRUTHUB, "default",
                characteristic.path().stableId(), "", presentation, "");
    }

    private static RuleSet rulesFor(SourceBinding binding) {
        if (SourceBinding.PRESENTATION_COVER.equals(binding.presentation)) {
            return ScenarioPresets.cover();
        }
        if (SourceBinding.PRESENTATION_BOOLEAN.equals(binding.presentation)) {
            return ScenarioPresets.booleanState();
        }
        if (SourceBinding.PRESENTATION_TEMPERATURE.equals(binding.presentation)) {
            return ScenarioPresets.temperature();
        }
        return ScenarioPresets.raw();
    }

    private RuleSet rulesFor(SprutCatalog.Accessory accessory, SprutCatalog.Service service,
                             SprutCatalog.Characteristic characteristic,
                             SourceBinding binding) {
        try {
            SprutPopupPreset preset = presetEngine.recommend(accessory, service);
            if (preset.primaryCharacteristicPath().isPresent()
                    && preset.primaryCharacteristicPath().get().equals(characteristic.path())) {
                return SprutRuleSetFactory.fromPreset(preset);
            }
        } catch (RuntimeException ignored) {
            // Metadata on custom Sprut services can be incomplete; presentation still has a
            // safe generic fallback and remains editable in the brick settings.
        }
        return rulesFor(binding);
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
        dezz.status.widget.settings.SettingsEditSession.afterApply(this,"sprut-runtime",()->{
            WidgetService service=WidgetService.getInstance();if(service!=null)service.applyPreferences();else WidgetServiceStarter.startIfNeeded(app);
        });
    }

    private void requestCarDiagnostics() {
        requestedCarData = true;
        final int generation = ++diagnosticsRequestGeneration;
        carDiagnosticsStatus.setText("Получение показаний автомобиля…");
        CarIntegrations.get(this).requestDiagnostics(values -> {
            if (generation != diagnosticsRequestGeneration || isFinishing() || isDestroyed()) return;
            diagnosticValues = new ArrayList<>(values);
            renderCarDiagnostics();
        });
    }

    /** A locally stored target can be inspected or removed without a car or a live hub. */
    private void renderCarDiagnostics() {
        LinearLayout container = carDiagnosticsContainer;
        container.removeAllViews();
        String connection = SprutHubController.isSynced() ? "Каталог Sprut.hub обновлён"
                : shownCatalog.accessories().isEmpty()
                ? "Нет каталога Sprut.hub. Проверьте подключение."
                : "Используется сохранённый каталог. Передача начнётся после подключения.";
        String runtime = !prefs.widgetEnabled.get() ? "Для передачи включите основной виджет."
                : !Permissions.allPermissionsGranted(this) ? "Виджету нужны разрешения."
                : WidgetService.getInstance() == null ? "Передача начнётся вместе с виджетом."
                : "Основной виджет запущен.";
        carDiagnosticsStatus.setText(connection + "\n" + runtime);
        if (!carBindings.isEmpty()) {
            container.addView(heading("Сохранённые привязки", 20));
            for (CarSprutBinding item : carBindings) {
                LinearLayout saved = card();
                saved.addView(heading(metricLabel(item.metricId), 18));
                saved.addView(label(bindingTargetLabel(item) + "\n"
                        + (item.enabled ? "Значение" : "Отключено · значение")
                        + " × " + plain(item.scale) + " + " + plain(item.offset)
                        + " · интервал " + plain(item.minIntervalMs / 1000d) + " с"
                        + (item.integerPolicy == CarSprutBinding.IntegerPolicy.EXACT
                        ? " · только целые значения" : " · округлять до целого")));
                Button remove = smallButton("Удалить привязку");
                remove.setTextColor(getColor(R.color.settings_destructive));
                remove.setContentDescription("Удалить привязку · " + metricLabel(item.metricId));
                remove.setOnClickListener(v -> new SettingsDialogBuilder(this).plainContent()
                        .setTitle("Удалить привязку?")
                        .setMessage(metricLabel(item.metricId) + " → " + bindingTargetLabel(item)
                                + "\nПередача этого показателя прекратится после сохранения настроек.")
                        .setNegativeButton("Отмена", null)
                        .setPositiveButton("Удалить", (d, which) -> removeBinding(item.metricId)).show());
                saved.addView(remove, topMargin(8));
                container.addView(saved, topMargin(8));
            }
        }
        container.addView(heading("Показания автомобиля", 20), topMargin(14));
        if (diagnosticValues.isEmpty()) {
            container.addView(label("Показаний пока нет. Связи можно удалить без подключения."));
            return;
        }
        container.addView(label("Проверьте единицы исходного значения перед настройкой передачи."));
        for (CarDiagnosticValue value : diagnosticValues) {
            if ("ecarx.sensor_manager".equals(value.id)) {
                container.addView(label(value.label + " · " + value.unitNote), topMargin(12));
            } else {
                container.addView(buildMetricCard(value), topMargin(10));
            }
        }
    }

    private View buildMetricCard(CarDiagnosticValue value) {
        LinearLayout card = card();
        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText(value.label);
        title.setTextSize(16);
        title.setTypeface(title.getTypeface(), Typeface.BOLD);
        header.addView(title, weighted());
        CarSprutBinding configured = bindingFor(value.id);
        Button choose = new Button(this);
        choose.setText(configured == null ? "Назначить" : "Изменить");
        choose.setMinWidth(0);
        choose.setMinimumWidth(0);
        choose.setOnClickListener(v -> chooseAccessory(value));
        header.addView(choose, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(header, matchWrap());

        String raw = "Показание · " + value.rawValue + "  •  поддержка · " + value.supportStatus
                + "\n" + value.unitNote + "\nID: " + value.id;
        card.addView(label(raw), topMargin(4));

        TextView target = label(configured == null
                ? "Передача: выключена"
                : "Передача: " + bindingTargetLabel(configured)
                + "\nЗначение × " + plain(configured.scale) + " + "
                + plain(configured.offset) + "; интервал ≥ "
                + plain(configured.minIntervalMs / 1000d) + " с");
        target.setAlpha(configured == null ? .65f : .9f);
        card.addView(target, topMargin(5));
        if (configured != null) {
            TextView compatibility = label(bindingCompatibility(value, configured));
            compatibility.setTextColor(bindingCompatibilityError(value, configured)
                    ? getColor(R.color.settings_destructive) : getColor(R.color.settings_success));
            card.addView(compatibility, topMargin(4));
        }
        return card;
    }

    private String bindingCompatibility(CarDiagnosticValue metric, CarSprutBinding configured) {
        SprutCatalog.Characteristic target = shownCatalog.find(configured.targetPath);
        if (target == null) return "Проверка: цель отсутствует в текущем каталоге";
        try {
            SprutCharacteristicConverter.validateNumericTarget(target);
            if (metric.numericValue == null) {
                return "Проверка: ожидается числовое значение автомобиля";
            }
            Object converted = SprutCharacteristicConverter.convert(
                    new CarTelemetryValue(metric.id, metric.numericValue.floatValue(),
                            System.currentTimeMillis(), "raw"), configured, target);
            return "Проверка: готово к записи → " + plainObject(converted)
                    + " (" + converted.getClass().getSimpleName() + ")";
        } catch (IllegalArgumentException error) {
            return "Проверка: " + rootMessage(error);
        }
    }

    private boolean bindingCompatibilityError(CarDiagnosticValue metric,
                                              CarSprutBinding configured) {
        SprutCatalog.Characteristic target = shownCatalog.find(configured.targetPath);
        if (target == null) return true;
        try {
            SprutCharacteristicConverter.validateNumericTarget(target);
            if (metric.numericValue == null) return false;
            SprutCharacteristicConverter.convert(
                    new CarTelemetryValue(metric.id, metric.numericValue.floatValue(),
                            System.currentTimeMillis(), "raw"), configured, target);
            return false;
        } catch (IllegalArgumentException error) {
            return true;
        }
    }

    private void chooseAccessory(CarDiagnosticValue metric) {
        List<SprutCatalog.Accessory> accessories = new ArrayList<>();
        for (SprutCatalog.Accessory accessory : shownCatalog.accessories()) {
            if (hasWritableCharacteristic(accessory)) accessories.add(accessory);
        }
        accessories.sort(Comparator
                .comparing((SprutCatalog.Accessory value) -> shownCatalog.roomNameFor(value),
                        String.CASE_INSENSITIVE_ORDER)
                .thenComparing(SprutCatalog.Accessory::name,
                        String.CASE_INSENSITIVE_ORDER));
        if (accessories.isEmpty()) {
            new SettingsDialogBuilder(this).plainContent()
                    .setTitle("Нет доступных целей")
                    .setMessage("Подключите Sprut.hub, обновите список устройств и создайте "
                            + "виртуальное устройство с записываемой характеристикой.")
                    .setPositiveButton("К подключению", (d, w) -> SettingsEditorLayout.showField(enabled))
                    .setNegativeButton("Закрыть", null)
                    .show();
            return;
        }
        String[] labels = new String[accessories.size()];
        for (int i = 0; i < accessories.size(); i++) {
            SprutCatalog.Accessory item = accessories.get(i);
            String room = shownCatalog.roomNameFor(item);
            labels[i] = (room.isEmpty() ? "" : room + " → ")
                    + firstNonBlank(item.name(), item.model(), "Устройство " + item.id())
                    + (item.virtual() ? "  [virtual]" : "");
        }
        new SettingsDialogBuilder(this).plainContent()
                .setTitle(metric.label + " — устройство")
                .setItems(labels, (dialog, which) -> chooseService(metric,
                        accessories.get(which)))
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void chooseService(CarDiagnosticValue metric, SprutCatalog.Accessory accessory) {
        List<SprutCatalog.Service> services = new ArrayList<>();
        for (SprutCatalog.Service service : accessory.services()) {
            if (hasWritableCharacteristic(service)) services.add(service);
        }
        services.sort(Comparator.comparing(SprutCatalog.Service::name,
                String.CASE_INSENSITIVE_ORDER));
        String[] labels = new String[services.size()];
        for (int i = 0; i < services.size(); i++) {
            SprutCatalog.Service service = services.get(i);
            labels[i] = firstNonBlank(service.name(), service.type(), "Service " + service.id())
                    + "\nтип: " + emptyDash(service.type()) + "  •  sId=" + service.id();
        }
        new SettingsDialogBuilder(this).plainContent()
                .setTitle(metric.label + " — сервис")
                .setItems(labels, (dialog, which) -> chooseCharacteristic(metric, accessory,
                        services.get(which)))
                .setNegativeButton("Назад", (d, w) -> chooseAccessory(metric))
                .show();
    }

    private void chooseCharacteristic(CarDiagnosticValue metric,
                                      SprutCatalog.Accessory accessory,
                                      SprutCatalog.Service service) {
        List<SprutCatalog.Characteristic> values = new ArrayList<>();
        for (SprutCatalog.Characteristic characteristic : service.characteristics()) {
            if (isCompatibleTelemetryTarget(characteristic)) values.add(characteristic);
        }
        String[] labels = new String[values.size()];
        for (int i = 0; i < values.size(); i++) {
            SprutCatalog.Characteristic item = values.get(i);
            labels[i] = firstNonBlank(item.name(), item.type(), "Characteristic")
                    + "\nтип: " + emptyDash(item.type())
                    + "  •  format: " + emptyDash(item.format())
                    + "  •  unit: " + emptyDash(item.unit())
                    + "\npath: " + item.path().stableId();
        }
        new SettingsDialogBuilder(this).plainContent()
                .setTitle(metric.label + " — характеристика")
                .setItems(labels, (dialog, which) -> configureConversion(metric, accessory,
                        service, values.get(which)))
                .setNegativeButton("Назад", (d, w) -> chooseService(metric, accessory))
                .show();
    }

    private void configureConversion(CarDiagnosticValue metric,
                                     SprutCatalog.Accessory accessory,
                                     SprutCatalog.Service service,
                                     SprutCatalog.Characteristic characteristic) {
        CarSprutBinding old = bindingFor(metric.id);
        boolean sameTarget = old != null && old.targetPath.equals(characteristic.path());
        double initialScale = sameTarget ? old.scale : 1d;
        double initialOffset = sameTarget ? old.offset : 0d;
        long initialInterval = sameTarget ? old.minIntervalMs : 1_000L;
        CarSprutBinding.IntegerPolicy initialPolicy = sameTarget
                ? old.integerPolicy : CarSprutBinding.IntegerPolicy.EXACT;

        LinearLayout form = column();
        int padding = dp(18);
        form.setPadding(padding, dp(4), padding, 0);
        String metadata = "Цель: " + accessoryDisplay(accessory) + " → "
                + serviceDisplay(service) + " → " + characteristicDisplay(characteristic)
                + "\npath: " + characteristic.path().stableId()
                + "\nformat=" + emptyDash(characteristic.format())
                + ", unit=" + emptyDash(characteristic.unit())
                + ", min=" + String.valueOf(characteristic.minValue())
                + ", max=" + String.valueOf(characteristic.maxValue())
                + ", step=" + String.valueOf(characteristic.minStep());
        form.addView(label(metadata), matchWrap());

        EditText scale = numericField("Множитель", initialScale);
        EditText offset = numericField("Смещение", initialOffset);
        EditText interval = numericField("Минимальный интервал отправки, с",
                initialInterval / 1000d);
        form.addView(label("Множитель"), topMargin(8));
        form.addView(scale, matchWrap());
        form.addView(label("Смещение"), topMargin(8));
        form.addView(offset, matchWrap());
        form.addView(label("Минимальный интервал отправки, с"), topMargin(8));
        form.addView(interval, matchWrap());

        TextView roundingTitle = label("Для целочисленной характеристики:");
        form.addView(roundingTitle, topMargin(8));
        Spinner integerPolicy = new Spinner(this);
        String[] policies = {"Только точное целое", "Округлять до ближайшего"};
        integerPolicy.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, policies));
        integerPolicy.setSelection(initialPolicy == CarSprutBinding.IntegerPolicy.ROUND_HALF_UP
                ? 1 : 0);
        form.addView(integerPolicy, matchWrap());

        TextView preview = label(metric.numericValue == null
                ? "Предпросмотр недоступен: автомобиль пока не вернул число."
                : "Исходное значение · " + plain(metric.numericValue.doubleValue()));
        form.addView(preview, topMargin(8));

        AlertDialog dialog = new SettingsDialogBuilder(this).plainContent()
                .setTitle("Передача «" + metric.label + "»")
                .setView(form)
                .setPositiveButton("В черновик", null)
                .setNegativeButton("Отмена", null)
                .create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                try {
                    double scaleValue = parseDecimal(scale);
                    double offsetValue = parseDecimal(offset);
                    double intervalSeconds = parseDecimal(interval);
                    if (intervalSeconds < 0d || intervalSeconds > 3_600d) {
                        throw new IllegalArgumentException(
                                "Интервал должен быть от 0 до 3600 секунд");
                    }
                    long intervalMs = Math.round(intervalSeconds * 1_000d);
                    CarSprutBinding.IntegerPolicy policy = integerPolicy.getSelectedItemPosition()
                            == 1 ? CarSprutBinding.IntegerPolicy.ROUND_HALF_UP
                            : CarSprutBinding.IntegerPolicy.EXACT;
                    CarSprutBinding candidate = new CarSprutBinding(metric.id, true,
                            characteristic.path(),
                            SprutCharacteristicConverter.snapshotSignature(characteristic),
                            accessoryDisplay(accessory), serviceDisplay(service),
                            characteristicDisplay(characteristic), scaleValue, offsetValue,
                            policy, intervalMs);
                    ensureUniqueTarget(candidate);
                    SprutCharacteristicConverter.validateNumericTarget(characteristic);
                    if (metric.numericValue != null) {
                        Object converted = SprutCharacteristicConverter.convert(
                                new CarTelemetryValue(metric.id,
                                        metric.numericValue.floatValue(),
                                        System.currentTimeMillis(), "raw"),
                                candidate, characteristic);
                        preview.setText("Предпросмотр: " + plainObject(converted)
                                + " (" + converted.getClass().getSimpleName() + ")");
                    }
                    saveBinding(candidate);
                    SettingsDialogBuilder.commitAndDismiss(dialog);
                } catch (Exception error) {
                    preview.setText("Не сохранено: " + rootMessage(error));
                    preview.setTextColor(getColor(R.color.settings_destructive));
                }
            });
        });
        dialog.show();
    }

    private void saveBinding(CarSprutBinding replacement) throws Exception {
        List<CarSprutBinding> updated = new ArrayList<>();
        for (CarSprutBinding item : carBindings) {
            if (!item.metricId.equals(replacement.metricId)) updated.add(item);
        }
        updated.add(replacement);
        carBindingStore.save(updated);
        carBindings = updated;
        applyLiveSettings();
        renderCarDiagnostics();
        Toast.makeText(this, "Привязка добавлена в черновик", Toast.LENGTH_SHORT).show();
    }

    private void removeBinding(String metricId) {
        try {
            List<CarSprutBinding> updated = new ArrayList<>();
            for (CarSprutBinding item : carBindings) {
                if (!item.metricId.equals(metricId)) updated.add(item);
            }
            carBindingStore.save(updated);
            carBindings = updated;
            applyLiveSettings();
            renderCarDiagnostics();
        } catch (Exception error) {
            Toast.makeText(this, rootMessage(error), Toast.LENGTH_LONG).show();
        }
    }

    private void ensureUniqueTarget(CarSprutBinding candidate) {
        for (CarSprutBinding existing : carBindings) {
            if (existing.metricId.equals(candidate.metricId)) continue;
            if (existing.targetPath.equals(candidate.targetPath)) {
                throw new IllegalArgumentException("Эта характеристика уже используется для «"
                        + metricLabel(existing.metricId) + "». Сначала удалите старую привязку.");
            }
        }
    }

    @Nullable
    private CarSprutBinding bindingFor(String metricId) {
        for (CarSprutBinding value : carBindings) {
            if (value.metricId.equals(metricId)) return value;
        }
        return null;
    }

    private String metricLabel(String metricId) {
        for (CarDiagnosticValue value : diagnosticValues) {
            if (value.id.equals(metricId)) return value.label;
        }
        return metricId;
    }

    private static boolean hasWritableCharacteristic(SprutCatalog.Accessory accessory) {
        for (SprutCatalog.Service service : accessory.services()) {
            if (hasWritableCharacteristic(service)) return true;
        }
        return false;
    }

    private static boolean hasWritableCharacteristic(SprutCatalog.Service service) {
        for (SprutCatalog.Characteristic characteristic : service.characteristics()) {
            if (isCompatibleTelemetryTarget(characteristic)) return true;
        }
        return false;
    }

    /** Keep read-only and unresolved-format characteristics out of the selection path. */
    private static boolean isCompatibleTelemetryTarget(
            SprutCatalog.Characteristic characteristic) {
        try {
            SprutCharacteristicConverter.validateNumericTarget(characteristic);
            return true;
        } catch (IllegalArgumentException incompatible) {
            return false;
        }
    }

    private EditText numericField(String hint, double value) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        input.setText(plain(value));
        return input;
    }

    private static double parseDecimal(EditText input) {
        String raw = input.getText() == null ? "" : input.getText().toString().trim()
                .replace(',', '.');
        if (raw.isEmpty()) throw new IllegalArgumentException("Заполните все числовые поля");
        double value = Double.parseDouble(raw);
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Число должно быть конечным");
        return value;
    }

    private static String bindingTargetLabel(CarSprutBinding binding) {
        return firstNonBlank(binding.targetAccessoryName, "Устройство") + " → "
                + firstNonBlank(binding.targetServiceName, "Сервис") + " → "
                + firstNonBlank(binding.targetCharacteristicName,
                binding.targetPath.stableId());
    }

    private static String accessoryDisplay(SprutCatalog.Accessory value) {
        return firstNonBlank(value.name(), value.model(), "Устройство " + value.id());
    }

    private static String serviceDisplay(SprutCatalog.Service value) {
        String name = firstNonBlank(value.name(), value.type(), "Service " + value.id());
        return value.type().isEmpty() || value.type().equals(name)
                ? name : name + " [" + value.type() + "]";
    }

    private static String characteristicDisplay(SprutCatalog.Characteristic value) {
        String name = firstNonBlank(value.name(), value.type(), "Characteristic");
        return value.type().isEmpty() || value.type().equals(name)
                ? name : name + " [" + value.type() + "]";
    }

    private static String emptyDash(String value) {
        return value == null || value.trim().isEmpty() ? "—" : value.trim();
    }

    private static String plain(double value) {
        if (!Double.isFinite(value)) return String.valueOf(value);
        java.math.BigDecimal decimal = java.math.BigDecimal.valueOf(value).stripTrailingZeros();
        return decimal.signum() == 0 ? "0" : decimal.toPlainString();
    }

    private static String plainObject(Object value) {
        if (value instanceof Boolean) return (Boolean) value ? "1" : "0";
        return value instanceof Number ? plain(((Number) value).doubleValue())
                : String.valueOf(value);
    }

    private static String rootMessage(Throwable failure) {
        Throwable result = failure;
        while (result.getCause() != null) result = result.getCause();
        String message = result.getMessage();
        return message == null || message.trim().isEmpty()
                ? result.getClass().getSimpleName() : message;
    }

    private static String uniqueMainId(String base, List<HaBrickConfig> items) {
        String candidate = base;
        int suffix = 2;
        while (containsMainId(items, candidate)) candidate = base + "_" + suffix++;
        return candidate;
    }

    private static boolean containsMainId(List<HaBrickConfig> items, String id) {
        for (HaBrickConfig item : items) if (id.equals(item.id)) return true;
        return false;
    }

    private static String uniquePopupId(String base, List<PopupItemConfig> items) {
        String candidate = base;
        int suffix = 2;
        while (containsPopupId(items, candidate)) candidate = base + "_" + suffix++;
        return candidate;
    }

    private static boolean containsPopupId(List<PopupItemConfig> items, String id) {
        for (PopupItemConfig item : items) if (id.equals(item.id)) return true;
        return false;
    }

    private static String primitiveJson(Object value) {
        JSONArray array = new JSONArray();
        array.put(value);
        String encoded = array.toString();
        return encoded.substring(1, encoded.length() - 1);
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

    private EditText field(LinearLayout parent, String title, String value, boolean numeric) {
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
        if (numeric) input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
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

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) return value.trim();
        }
        return "";
    }

    private static Throwable rootCause(Throwable failure) {
        Throwable result = failure;
        while (result.getCause() != null) result = result.getCause();
        return result;
    }
}
