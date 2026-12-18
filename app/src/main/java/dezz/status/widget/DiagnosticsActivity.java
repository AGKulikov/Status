/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.core.widget.NestedScrollView;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import dezz.status.widget.settings.SettingsEditorLayout;
import dezz.status.widget.settings.SettingsSection;
import dezz.status.widget.settings.SettingsStyle;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.diagnostics.ActionRecorder;
import dezz.status.widget.diagnostics.ActionRecorderOverlayService;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.diagnostics.MainThreadWatchdog;
import dezz.status.widget.diagnostics.PrivilegedDiagnosticsAccess;
import dezz.status.widget.shell.PrivilegedShell;

/** Human-readable diagnostic journal and structured action-recorder controls. */
public final class DiagnosticsActivity extends dezz.status.widget.settings.SettingsActivity {
    private static final String ALL = "Все";

    private Preferences preferences;
    private Switch debugEnabled;
    private Switch overlayVisible;
    private Spinner levelFilter;
    private Spinner componentFilter;
    private TextView journal;
    private TextView recorderState;
    private TextView timeline;
    private TextView widthValue;
    private TextView alphaValue;
    private TextView expandedAccessState;
    private Button recorderToggle;
    private EditText markerComment;
    private Switch rootInputEnabled;
    private boolean screenResumed;
    private dezz.status.widget.adb.AdbConsoleSession systemDumpSession;
    private Button systemDumpButton;
    private Button systemDumpShare;
    private Button systemDumpSave;
    private TextView systemDumpState;
    private TextView dimCaptureState;
    private final android.os.Handler dimStatusHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable dimStatusRefresh = new Runnable() {
        @Override public void run() {
            if (!screenResumed) return;
            dimCaptureState.setText(dezz.status.widget.diagnostics.DimUartCapture.status());
            refreshSummary();
            dimStatusHandler.postDelayed(this, 1000);
        }
    };
    private File systemDumpFile;
    private boolean dimFilesBusy;

    private TextView reportStatus;
    private Button haStatus, mqttStatus, sprutStatus;
    private Button dimRecord;
    private long refreshGeneration;
    private long lifecycleGeneration;
    private List<String> lastComponentChoices = new ArrayList<>();
    private final ThreadPoolExecutor refreshWorker = new ThreadPoolExecutor(0, 1,
            30L, TimeUnit.SECONDS, new ArrayBlockingQueue<>(1), task ->
                    new Thread(task, "diagnostics-screen-reader"),
            new ThreadPoolExecutor.DiscardOldestPolicy());
    private final ThreadPoolExecutor exportWorker = new ThreadPoolExecutor(0, 1,
            30L, TimeUnit.SECONDS, new ArrayBlockingQueue<>(1), task ->
                    new Thread(task, "diagnostics-export"));

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        preferences = new Preferences(this);
        DiagnosticJournal.initialize(this, preferences.debugModeEnabled.get());
        ActionRecorder.initialize(this);
        dezz.status.widget.diagnostics.SteeringKeyDiagnostics.initialize(this);
        CarIntegrations.get(this);
        View screen = buildScreen();
        setContentView(screen);
        dezz.status.widget.settings.SettingsBackNavigation.install(this, screen);
    }

    @Override
    protected void onResume() {
        super.onResume();
        screenResumed = true;
        dimStatusHandler.post(dimStatusRefresh);
        refreshAll();
        if (systemDumpFile == null && systemDumpSession == null) {
            final Context app = getApplicationContext();
            try { exportWorker.execute(() -> {
                File system = dezz.status.widget.diagnostics.SystemFileDump.latest(new File(app.getCacheDir(), "exports"));
                File vehicle = dezz.status.widget.diagnostics.VehicleEvidenceArchive.latest(new File(app.getCacheDir(), "exports"));
                File previous = vehicle!=null&&(system==null||vehicle.lastModified()>system.lastModified())?vehicle:system;
                File wings = dezz.status.widget.diagnostics.WingsEvidenceArchive.latest(new File(app.getCacheDir(), "exports"));
                File latest = wings!=null&&(previous==null||wings.lastModified()>previous.lastModified())?wings:previous;
                runOnUiThread(() -> {
                    if (isDestroyed() || systemDumpSession != null || systemDumpFile != null || latest == null) return;
                    systemDumpFile = latest;
                    systemDumpShare.setEnabled(true);
                    systemDumpSave.setEnabled(true);
                    systemDumpState.setText("Доступен предыдущий дамп. Его полнота и время указаны внутри ZIP.");
                });
            }); } catch (java.util.concurrent.RejectedExecutionException busy) {
                // An active export owns this bounded lane; a later resume can rediscover the ZIP.
            }
        }
    }

    @Override protected void onPause() {
        screenResumed = false;
        dimStatusHandler.removeCallbacks(dimStatusRefresh);
        lifecycleGeneration++;
        refreshGeneration++;
        refreshWorker.getQueue().clear();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (systemDumpSession != null) systemDumpSession.close();
        lifecycleGeneration++;
        refreshGeneration++;
        refreshWorker.shutdownNow();
        exportWorker.shutdownNow();
        super.onDestroy();
    }

    private View buildScreen() {
        NestedScrollView scroll = new NestedScrollView(this);
        LinearLayout page = column();
        page.setPadding(dp(20), dp(18), dp(20), dp(48));
        scroll.addView(page, matchWrap());

        reportStatus = label("");
        page.addView(SettingsEditorLayout.section(reportStatus, SettingsSection.MAIN, "Отчёт"), matchWrap());
        Button export = button("Собрать отчёт");
        SettingsStyle.button(export, true);
        export.setOnClickListener(view -> exportAsync(3));
        page.addView(export, topMargin(8));
        page.addView(label("После подготовки ZIP выберите, кому его передать. Передавайте отчёт лично."));
        Button incident = button("Отметить проблему сейчас");
        incident.setOnClickListener(view -> markProblem());
        page.addView(incident, topMargin(8));
        page.addView(heading("Подключения", 21), topMargin(12));
        haStatus = connection(page, HomeAssistantSettingsActivity.class);
        mqttStatus = connection(page, MqttSettingsActivity.class);
        sprutStatus = connection(page, SprutHubSettingsActivity.class);

        debugEnabled = switchView("Подробный режим отладки",
                preferences.debugModeEnabled.get());
        debugEnabled.setOnCheckedChangeListener((button, checked) -> {
            preferences.debugModeEnabled.set(checked);
            DiagnosticJournal.setEnabled(this, checked);
            MainThreadWatchdog.setEnabled(checked);
            refreshJournal();
        });
        page.addView(SettingsEditorLayout.section(debugEnabled, SettingsSection.CONTENT, "Журнал"), matchWrap());

        page.addView(label("Подробный журнал выключен по умолчанию. При включении он циклически "
                + "сохраняет действия приложения, предупреждения, ошибки, зависания главного "
                + "потока и полный стек аварии. Токены, пароли и MAC-адреса скрываются."),
                topMargin(8));

        LinearLayout filters = row();
        levelFilter = spinner(new String[]{ALL, "DEBUG", "INFO", "WARN", "ERROR"});
        filters.addView(levelFilter, weighted());
        componentFilter = spinner(new String[]{ALL});
        filters.addView(componentFilter, weightedWithMargin(8));
        Button refresh = button("Обновить");
        refresh.setOnClickListener(view -> refreshAll());
        filters.addView(refresh, weightedWithMargin(8));
        page.addView(filters, topMargin(12));
        levelFilter.setOnItemSelectedListener(new SimpleSelectionListener(this::refreshJournal));
        componentFilter.setOnItemSelectedListener(
                new SimpleSelectionListener(this::refreshJournal));

        journal = logText();


        LinearLayout journalActions = row();
        Button copy = button("Копировать журнал");
        copy.setOnClickListener(view -> copyJournal());
        journalActions.addView(copy, weighted());
        Button legacyText = button("Отправить журнал TXT");
        legacyText.setOnClickListener(view -> exportAsync(0));
        journalActions.addView(legacyText, weightedWithMargin(8));
        page.addView(journalActions, topMargin(8));
        page.addView(journal, topMargin(8));
        Button clear = button("Очистить журнал");
        clear.setTextColor(getColor(R.color.settings_destructive));
        clear.setOnClickListener(view -> confirmClearJournal());
        page.addView(clear, topMargin(24));

        recorderState = label("");
        recorderState.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        page.addView(SettingsEditorLayout.section(recorderState, SettingsSection.BEHAVIOR,
                "Запись действий"), matchWrap());

        LinearLayout recorderActions = row();
        recorderToggle = button("Начать запись действий");
        recorderToggle.setOnClickListener(view -> toggleRecorder());
        recorderActions.addView(recorderToggle, weighted());
        Button mark = button("Добавить метку");
        mark.setOnClickListener(view -> addMarker());
        recorderActions.addView(mark, weightedWithMargin(8));
        page.addView(recorderActions, topMargin(8));

        markerComment = new EditText(this);
        markerComment.setHint("Комментарий к следующей метке");
        markerComment.setSingleLine(true);
        page.addView(markerComment, topMargin(8));

        page.addView(label("Сессия фиксирует порядок: обычные кнопки руля "
                + "(keyCode/down/up/long/repeat), а на KX11 также прямые низкоуровневые "
                + "ECARX-сигналы кнопок ACC/G-Pilot/ограничителя и ответные состояния ADAS; "
                + "штатное появление окна ecarx.hvac.app и прямой openHvacMain; экраны и "
                + "нажатия из спецвозможностей, запуск наших сервисов, Intent action без "
                + "персональных extras и открытие/закрытие оверлеев. Файлы записываются "
                + "в фоне; при аварийном завершении последние записи могут не сохраниться."),
                topMargin(6));

        overlayVisible = switchView("Управление записью поверх приложений",
                preferences.actionRecorderOverlayVisible.get());
        overlayVisible.setOnCheckedChangeListener((button, checked) -> {
            if (checked) ActionRecorderOverlayService.show(this);
            else ActionRecorderOverlayService.hide(this);
            preferences.actionRecorderOverlayVisible.set(checked);
        });
        page.addView(overlayVisible, topMargin(12));

        widthValue = label("");
        page.addView(widthValue, topMargin(10));
        SeekBar width = new SeekBar(this);
        width.setMax(430);
        width.setProgress(clamp(preferences.actionRecorderOverlayWidth.get(),
                330, 760) - 330);
        width.setOnSeekBarChangeListener(new SeekListener(progress -> {
            preferences.actionRecorderOverlayWidth.set(330 + progress);
            widthValue.setText("Ширина окна записи: " + (330 + progress) + " px");
            refreshOverlayIfVisible();
        }));
        page.addView(width, matchWrap());

        alphaValue = label("");
        page.addView(alphaValue, topMargin(6));
        SeekBar alpha = new SeekBar(this);
        alpha.setMax(175);
        alpha.setProgress(clamp(preferences.actionRecorderOverlayAlpha.get(),
                80, 255) - 80);
        alpha.setOnSeekBarChangeListener(new SeekListener(progress -> {
            preferences.actionRecorderOverlayAlpha.set(80 + progress);
            alphaValue.setText("Непрозрачность окна записи: " + (80 + progress));
            refreshOverlayIfVisible();
        }));
        page.addView(alpha, matchWrap());

        LinearLayout exportActions = row();
        Button exportText = button("Сессия TXT");
        exportText.setOnClickListener(view -> exportAsync(1));
        exportActions.addView(exportText, weighted());
        Button exportJson = button("Сессия JSON");
        exportJson.setOnClickListener(view -> exportAsync(2));
        exportActions.addView(exportJson, weightedWithMargin(8));
        page.addView(exportActions, topMargin(10));

        timeline = logText();
        page.addView(timeline, topMargin(8));

        LinearLayout dumpActions = row();
        systemDumpButton = button("Собрать системные файлы");
        systemDumpButton.setOnClickListener(view -> {
            if (systemDumpSession != null) {
                systemDumpSession.cancel("Сбор отменён пользователем");
                systemDumpState.setText("Отмена… Уже проверенные файлы сохранятся в частичном ZIP.");
            } else confirmSystemDump();
        });
        dumpActions.addView(systemDumpButton, weighted());
        systemDumpShare = button("Отправить системный архив ZIP");
        systemDumpShare.setEnabled(false);
        systemDumpShare.setOnClickListener(view -> share(systemDumpFile, "application/zip"));
        dumpActions.addView(systemDumpShare, weightedWithMargin(8));
        systemDumpSave = button("В Загрузки/Natro");
        systemDumpSave.setEnabled(false);
        systemDumpSave.setOnClickListener(view -> confirmDumpToDownloads());
        dumpActions.addView(systemDumpSave, weightedWithMargin(8));
        page.addView(SettingsEditorLayout.section(dumpActions, SettingsSection.ADVANCED,
                "Дополнительная диагностика"), matchWrap());
        Button qnxAccess = button("Доступ к QNX");
        qnxAccess.setOnClickListener(v -> dezz.status.widget.qnx.QnxAccessDialog.show(this));
        page.addView(qnxAccess, topMargin(8));
        Button vehicleArchive = button("Доскачать QNX и каналы связи");
        vehicleArchive.setOnClickListener(view -> {
            if(systemDumpSession!=null) {
                systemDumpState.setText("Сбор уже идёт. Для отмены нажмите «Отменить сбор».");return;
            }
            new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Доскачать QNX?")
                    .setMessage("Пропуски и новые файлы QNX. Уже полученные файлы из полного и частичного дампов 17 октября исключены при совпадении размера. Логи обновляются. "
                            + "Дополнительно — сведения о каналах связи между блоками. Android целиком не копируется. "
                            + "Сбор может быть долгим и потребовать много свободного места. Выполняйте на стоянке. "
                            + "Можно отменить с сохранением полученных данных. Готовый архив передавайте лично.")
                    .setNegativeButton("Отмена",null)
                    .setNeutralButton("Повторить всё",(dialog,which)->startSystemDump("full_vehicle_all"))
                    .setPositiveButton("Доскачать",(dialog,which)->startSystemDump("full_vehicle")).show();
        });
        page.addView(vehicleArchive, topMargin(8));
        Button wingsArchive = button("Диагностика «крыльев» приборной панели");
        wingsArchive.setOnClickListener(view -> {
            if (systemDumpSession != null) {
                systemDumpState.setText("Сбор уже идёт. Для отмены нажмите «Отменить сбор».");
                return;
            }
            new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Состояние приборки")
                    .setMessage("На стоянке оставьте приборку в выбранном состоянии до конца сбора. "
                            + "Сделайте фото приборки во время сбора и передайте его вместе с ZIP. "
                            + "Архив содержит снимки экранов и сведения о приложениях. Передавайте лично. "
                            + "Сбор занимает до трёх минут; режим приборки не переключается.")
                    .setNegativeButton("Отмена", null)
                    .setNeutralButton("Обычная приборка", (dialog, which) -> startSystemDump("wings_normal"))
                    .setPositiveButton("Крылья видны", (dialog, which) -> startSystemDump("wings_visible")).show();
        });
        page.addView(wingsArchive, topMargin(8));
        dimRecord = button("Запись обмена DIM: начать / остановить");
        dimRecord.setOnClickListener(view -> {
            if (dezz.status.widget.diagnostics.DimUartCapture.running()) {
                dezz.status.widget.diagnostics.DimUartCapture.stop();
                systemDumpState.setText(dezz.status.widget.diagnostics.DimUartCapture.status());
                return;
            }
            new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Записать обмен DIM")
                    .setMessage("На стоянке запустите запись, затем воспроизведите появление крыльев. "
                            + "Снимите видео приборки с часами для сопоставления. Читается существующий системный журнал; "
                            + "режимы автомобиля не меняются. Предел — 20 минут или 64 МиБ, до трёх записей. "
                            + "Запись продолжится при выходе с экрана, пока процесс работает. После перезагрузки "
                            + "уже сохранённые данные можно выгрузить, запись сама не возобновится. ZIP передавайте лично.")
                    .setNegativeButton("Отмена", null)
                    .setPositiveButton("Начать", (dialog, which) -> {
                        boolean started = dezz.status.widget.diagnostics.DimUartCapture.start(getApplicationContext(), BuildConfig.VERSION_NAME);
                        systemDumpState.setText(started ? dezz.status.widget.diagnostics.DimUartCapture.status()
                                : "Другой сбор уже выполняется.");
                    }).show();
        });
        page.addView(dimRecord, topMargin(8));
        dimCaptureState = label(dezz.status.widget.diagnostics.DimUartCapture.status());
        page.addView(dimCaptureState, topMargin(8));
        Button dimExport = button("Выгрузить сохранённые записи DIM");
        dimExport.setOnClickListener(view -> dimRecordingFiles(false));
        page.addView(dimExport, topMargin(8));
        Button dimDelete = button("Удалить сохранённые записи DIM");
        dimDelete.setOnClickListener(view -> new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent()
                .setTitle("Удалить записи DIM?")
                .setMessage("Сначала сохраните выгруженный ZIP. Все три исходные записи будут удалены.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (dialog, which) -> dimRecordingFiles(true)).show());
        dimDelete.setTextColor(getColor(R.color.settings_destructive));
        page.addView(dimDelete, topMargin(18));
        systemDumpState = label("Отдельный сбор DIM/UART через ADB: системные файлы, не полный образ прошивки.");
        page.addView(systemDumpState, topMargin(8));

        page.addView(heading("Расширенный системный захват", 20), topMargin(24));
        page.addView(label("READ_LOGS добавляет фильтрованный след ECARX/ADAS/климата/ввода, "
                + "а DUMP — снимки Window, Activity, Input и MediaSession при старте и каждой "
                + "метке. Права выдаются один раз, сохраняются после перезагрузки и обновления "
                + "APK; удаление приложения их сбрасывает."), topMargin(5));
        expandedAccessState = logText();
        expandedAccessState.setText("Проверяю права…");
        page.addView(expandedAccessState, topMargin(8));

        LinearLayout accessActions = row();
        Button grantInternally = button("Выдать через встроенный ADB");
        grantInternally.setOnClickListener(view -> grantExpandedAccess(0));
        accessActions.addView(grantInternally, weighted());
        Button copyGrants = button("Копировать команды");
        copyGrants.setOnClickListener(view -> copyExpandedGrantCommands());
        accessActions.addView(copyGrants, weightedWithMargin(8));
        page.addView(accessActions, topMargin(8));

        rootInputEnabled = switchView(
                "Root: пассивно записывать только EV_KEY (без координат касаний)",
                preferences.actionRecorderRootInputEnabled.get());
        rootInputEnabled.setOnCheckedChangeListener((button, checked) -> {
            if (!checked) {
                preferences.actionRecorderRootInputEnabled.set(false);
                return;
            }
            PrivilegedDiagnosticsAccess.inspectAsync(this, access -> {
                if (access.root) {
                    preferences.actionRecorderRootInputEnabled.set(true);
                    Toast.makeText(this, "EV_KEY будет захватываться только во время записи",
                            Toast.LENGTH_SHORT).show();
                } else {
                    preferences.actionRecorderRootInputEnabled.set(false);
                    rootInputEnabled.setChecked(false);
                    Toast.makeText(this, "su не предоставил root; опция не включена",
                            Toast.LENGTH_LONG).show();
                }
                refreshExpandedAccess();
            });
        });
        page.addView(rootInputEnabled, topMargin(10));

        page.addView(heading("Доступные источники", 20), topMargin(24));
        page.addView(label("Медиакнопки: пассивные копии событий MConfig/Android и отклики плееров. "
                + "Natro не перехватывает и не пересылает кнопки. Адресные или остановленные "
                + "другим приложением события могут быть невидимы; совпадение по времени не "
                + "доказывает исполнение команды или изменение звука. Для откликов плееров "
                + "нужен доступ к уведомлениям. Расширенные права добавляют системный след "
                + "только при записи сессии; root-захват сам не включается. "
                + "Спецвозможности остаются источником событий окон, не фильтром клавиш. "
                + "Регистратор ничего не отправляет в CAN/ECARX."),
                topMargin(5));
        Button accessibility = button("Открыть настройки спецвозможностей");
        accessibility.setOnClickListener(view -> {
            try {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } catch (RuntimeException failure) {
                Toast.makeText(this, "Не удалось открыть системные настройки",
                        Toast.LENGTH_LONG).show();
            }
        });
        page.addView(accessibility, topMargin(10));

        return scroll;
    }

    @Override protected void onPostCreate(@Nullable Bundle state) {
        super.onPostCreate(state);
        if (state == null && !getIntent().hasExtra(dezz.status.widget.settings.SettingsAppearance.EXTRA_FOCUS))
            SettingsEditorLayout.showField(reportStatus);
    }

    private Button connection(LinearLayout page, Class<?> editor) {
        Button status = button("");
        status.setOnClickListener(v -> startActivity(new Intent(this, editor)));
        page.addView(status, topMargin(6));
        return status;
    }

    private void refreshSummary() {
        reportStatus.setText((preferences.debugModeEnabled.get() ? "Подробный журнал включён"
                : "Подробный журнал выключен") + "  ·  "
                + (ActionRecorder.isRecording() ? "Идёт запись действий" : "Запись действий остановлена"));
        haStatus.setText("Home Assistant  ·  " + SmartHomeStatus.homeAssistant(preferences));
        mqttStatus.setText("MQTT  ·  " + SmartHomeStatus.mqtt(preferences));
        sprutStatus.setText("Sprut.hub  ·  " + SmartHomeStatus.sprut(preferences));
        dimRecord.setText(dezz.status.widget.diagnostics.DimUartCapture.running()
                ? "Остановить запись обмена с приборной панелью (DIM)"
                : "Начать запись обмена с приборной панелью (DIM)");
    }

    private void toggleRecorder() {
        if (ActionRecorder.isRecording()) {
            ActionRecorder.stop("diagnostics screen");
        } else {
            ActionRecorder.start("diagnostics screen");
        }
        refreshRecorder();
    }

    private void addMarker() {
        if (!ActionRecorder.isRecording()) {
            Toast.makeText(this, "Сначала начните запись", Toast.LENGTH_SHORT).show();
            return;
        }
        ActionRecorder.mark(markerComment.getText().toString());
        markerComment.setText("");
        refreshRecorder();
    }

    private void refreshAll() {
        refreshSummary();
        refreshJournal();
        int width = clamp(preferences.actionRecorderOverlayWidth.get(), 330, 760);
        widthValue.setText("Ширина окна записи: " + width + " px");
        int alpha = clamp(preferences.actionRecorderOverlayAlpha.get(), 80, 255);
        alphaValue.setText("Непрозрачность окна записи: " + alpha);
        if (overlayVisible != null) {
            overlayVisible.setChecked(preferences.actionRecorderOverlayVisible.get());
        }
        refreshExpandedAccess();
    }

    private void refreshExpandedAccess() {
        if (expandedAccessState == null) return;
        PrivilegedDiagnosticsAccess.inspectAsync(this, access -> {
            if (isFinishing() || isDestroyed() || expandedAccessState == null) return;
            String standard = access.standardCaptureReady() ? "ГОТОВ" : "НУЖНЫ ПРАВА";
            expandedAccessState.setText("Системный захват: " + standard
                    + "\nREAD_LOGS: " + yesNo(access.readLogs)
                    + "\nDUMP: " + yesNo(access.dump)
                    + "\nPACKAGE_USAGE_STATS: " + yesNo(access.usageStatsPermission)
                    + "\nUsage Access AppOp: " + yesNo(access.usageAccess)
                    + "\nsu/root: " + yesNo(access.root)
                    + "\nRoot EV_KEY: "
                    + (access.rootInputEnabled && access.root ? "включён" : "выключен"));
            if (rootInputEnabled != null
                    && rootInputEnabled.isChecked() != access.rootInputEnabled) {
                rootInputEnabled.setChecked(access.rootInputEnabled);
            }
        });
    }

    private void grantExpandedAccess(int commandIndex) {
        String[] commands = expandedGrantCommands();
        if (commandIndex >= commands.length) {
            Toast.makeText(this, "Команды выполнены; проверяю права", Toast.LENGTH_SHORT).show();
            refreshExpandedAccess();
            return;
        }
        if (expandedAccessState != null) {
            expandedAccessState.setText("Выдаю расширенные права: "
                    + (commandIndex + 1) + "/" + commands.length + "…");
        }
        PrivilegedShell.get(this).runCommand(commands[commandIndex], (output, error) -> {
            if (error != null) {
                Toast.makeText(this, "Встроенный ADB недоступен: " + error
                                + ". Используйте скопированные команды один раз с компьютера.",
                        Toast.LENGTH_LONG).show();
                refreshExpandedAccess();
                return;
            }
            grantExpandedAccess(commandIndex + 1);
        });
    }

    private void copyExpandedGrantCommands() {
        ClipboardManager manager =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager == null) return;
        StringBuilder value = new StringBuilder();
        for (String command : expandedGrantCommands()) {
            if (value.length() > 0) value.append('\n');
            value.append("adb shell ").append(command);
        }
        manager.setPrimaryClip(ClipData.newPlainText("Natro ADB grants", value));
        Toast.makeText(this, "Четыре одноразовые ADB-команды скопированы",
                Toast.LENGTH_SHORT).show();
    }

    @NonNull
    private String[] expandedGrantCommands() {
        String packageName = getPackageName();
        return new String[] {
                "pm grant " + packageName + " android.permission.READ_LOGS",
                "pm grant " + packageName + " android.permission.DUMP",
                "pm grant " + packageName + " android.permission.PACKAGE_USAGE_STATS",
                "appops set " + packageName + " GET_USAGE_STATS allow"
        };
    }

    @NonNull
    private static String yesNo(boolean value) {
        return value ? "есть" : "нет";
    }

    private void refreshJournal() {
        if (!screenResumed || journal == null) return;
        final long expected = ++refreshGeneration;
        final String level = selected(levelFilter);
        final String component = selected(componentFilter);
        refreshWorker.execute(() -> {
            List<DiagnosticJournal.Entry> values = DiagnosticJournal.read();
            Set<String> components = new LinkedHashSet<>();
            components.add(ALL);
            for (DiagnosticJournal.Entry entry : values) components.add(entry.component);
            int start = Math.max(0, values.size() - 1_000);
            SpannableStringBuilder text = new SpannableStringBuilder();
            for (int index = start; index < values.size(); index++) {
                DiagnosticJournal.Entry entry = values.get(index);
                if (!ALL.equals(level) && !entry.level.name().equals(level)) continue;
                if (!ALL.equals(component) && !entry.component.equals(component)) continue;
                int from = text.length();
                text.append(entry.readable()).append('\n');
                text.setSpan(new ForegroundColorSpan(levelColor(entry.level)), from, text.length(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                if (text.length() > 64_000) text.delete(0, text.length() - 64_000);
            }
            if (text.length() == 0) text.append("Журнал пуст");
            String tail = ActionRecorder.latestTimeline(24_000);
            boolean recording = ActionRecorder.isRecording();
            long seconds = Math.max(0L,
                    (System.currentTimeMillis() - ActionRecorder.startedAt()) / 1_000L);
            List<String> choices = new ArrayList<>(components);
            runOnUiThread(() -> {
                if (!screenResumed || isFinishing() || isDestroyed()
                        || refreshGeneration != expected) return;
                journal.setText(text);
                timeline.setText(tail);
                recorderState.setText(recording ? "● ИДЁТ ЗАПИСЬ · " + seconds + " сек" : "Запись остановлена");
                recorderState.setTextColor(recording ? getColor(R.color.settings_destructive) : SettingsStyle.muted(this));
                recorderToggle.setText(recording ? "Остановить запись действий" : "Начать запись действий");
                // Avoid an adapter/selection refresh loop on every completed background read.
                if (!choices.equals(lastComponentChoices)) {
                    lastComponentChoices = choices;
                    ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                            android.R.layout.simple_spinner_dropdown_item, choices);
                    componentFilter.setAdapter(adapter);
                    componentFilter.setSelection(Math.max(0, adapter.getPosition(component)));
                }
            });
        });
    }

    private void refreshRecorder() { refreshJournal(); }

    private void dimRecordingFiles(boolean delete) {
        if (dimFilesBusy) {
            Toast.makeText(this, "Выгрузка записей DIM уже выполняется", Toast.LENGTH_LONG).show();
            return;
        }
        dimFilesBusy = true;
        systemDumpState.setText(delete ? "Удаление записей DIM…" : "Подготовка ZIP записей DIM…");
        Toast.makeText(this, systemDumpState.getText(), Toast.LENGTH_LONG).show();
        DiagnosticJournal.infoAsync("dim-export", delete ? "delete_requested" : "export_requested");
        final Context app = getApplicationContext();
        try { exportWorker.execute(() -> {
            try {
                File file;
                if (delete) { dezz.status.widget.diagnostics.DimUartCapture.delete(app); file = null; }
                else file = dezz.status.widget.diagnostics.DimUartCapture.export(app);
                DiagnosticJournal.infoAsync("dim-export", file == null ? "deleted" : "zip_ready bytes=" + file.length());
                runOnUiThread(() -> {
                    dimFilesBusy = false;
                    if (isDestroyed()) return;
                    if (file != null) showDimExport(file);
                    else systemDumpState.setText(dezz.status.widget.diagnostics.DimUartCapture.status());
                });
            } catch (Exception error) {
                DiagnosticJournal.infoAsync("dim-export", "failed " + error.toString());
                runOnUiThread(() -> {
                    dimFilesBusy = false;
                    if (!isDestroyed()) {
                        String message = "no_recording".equals(error.getMessage())
                                ? "Сохранённые записи DIM не найдены. Подключение могло завершиться до начала записи."
                                : "Записи DIM: " + error.getClass().getSimpleName() + ": " + error.getMessage();
                        systemDumpState.setText(message);
                        new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Не удалось выгрузить DIM")
                                .setMessage(message).setPositiveButton("Закрыть", null).show();
                    }
                });
            }
        }); } catch (java.util.concurrent.RejectedExecutionException busy) {
            dimFilesBusy = false;
            systemDumpState.setText("Дождитесь завершения текущего экспорта.");
            Toast.makeText(this, systemDumpState.getText(), Toast.LENGTH_LONG).show();
        }
    }

    private void showDimExport(File file) {
        systemDumpState.setText("ZIP DIM готов: " + file.getName() + " · " + file.length() + " байт");
        new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Записи DIM готовы")
                .setMessage(systemDumpState.getText())
                .setNegativeButton("Закрыть", null)
                .setNeutralButton("В Загрузки/Natro", (dialog, which) -> saveDimExport(file))
                .setPositiveButton("Отправить ZIP", (dialog, which) -> {
                    try {
                        share(file, "application/zip");
                        DiagnosticJournal.infoAsync("dim-export", "share_launched");
                    } catch (RuntimeException error) {
                        DiagnosticJournal.infoAsync("dim-export", "share_failed " + error.toString());
                        new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Не удалось открыть отправку")
                                .setMessage("ZIP сохранён. Можно выгрузить его в Загрузки/Natro.\n" + error)
                                .setPositiveButton("Сохранить ZIP", (d, w) -> saveDimExport(file))
                                .setNegativeButton("Закрыть", null).show();
                    }
                }).show();
    }

    private void saveDimExport(File file) {
        if (android.os.Build.VERSION.SDK_INT >= 23 && checkSelfPermission(
                android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 904);
            Toast.makeText(this, "Разрешите доступ и повторите выгрузку. Исходные записи сохранены.", Toast.LENGTH_LONG).show();
            return;
        }
        new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Сохранить записи DIM?")
                .setMessage("ZIP будет доступен другим приложениям в Download/Natro. Передавайте его лично.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    try { exportWorker.execute(() -> {
                        String result;
                        try {
                            File directory = new File(android.os.Environment.getExternalStoragePublicDirectory(
                                    android.os.Environment.DIRECTORY_DOWNLOADS), "Natro");
                            File saved = new dezz.status.widget.transfer.NatroSharedFolder(directory).exportDump(file);
                            result = "Сохранено: Download/Natro/" + saved.getName();
                            DiagnosticJournal.infoAsync("dim-export", "download_saved bytes=" + saved.length());
                        } catch (Exception error) {
                            result = "Не удалось сохранить ZIP: " + error + ". Исходные записи сохранены.";
                            DiagnosticJournal.infoAsync("dim-export", "download_failed " + error.toString());
                        }
                        final String message = result;
                        runOnUiThread(() -> { if (!isDestroyed()) {
                            systemDumpState.setText(message);
                            new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Выгрузка DIM").setMessage(message)
                                    .setPositiveButton("Закрыть", null).show();
                        }});
                    }); } catch (java.util.concurrent.RejectedExecutionException busy) {
                        Toast.makeText(this, "Дождитесь завершения текущего экспорта", Toast.LENGTH_LONG).show();
                    }
                }).show();
    }

    private void exportAsync(int type) {
        final long expected = lifecycleGeneration;
        try {
            exportWorker.execute(() -> {
                File file = type == 3 ? dezz.status.widget.diagnostics.DiagnosticBundle.create(this)
                        : type == 0 ? DiagnosticJournal.copyForExport(this)
                        : ActionRecorder.copyLatestForExport(this, type == 2);
                runOnUiThread(() -> {
                    if (!screenResumed || isFinishing() || isDestroyed()
                            || lifecycleGeneration != expected) return;
                    share(file, type == 3 ? "application/zip" : type == 2 ? "application/json" : "text/plain");
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException busy) {
            Toast.makeText(this, "Экспорт уже выполняется; дождитесь завершения",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmSystemDump() {
        final String[] states={"unspecified","normal","navigation"};
        final int[] selected={0};
        new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Снять системный дамп?")
                .setMessage("Только чтение 9 файлов Android DIM/UART и "
                        + dezz.status.widget.diagnostics.QnxFileReader.TARGETS.length + " файлов QNX, плюс привязка ttyHS2. "
                        + "Добавлен обход всего доступного дерева QNX от корня: список файлов и папок, включая скрытые. "
                        + "Для каталога нет предела глубины или количества записей. Типы, размеры и отказы доступа указываются там, где их возвращает система. "
                        + "Содержимое найденных файлов автоматически не скачивается. Сохраняются перечень процессов, полные mappings графических процессов, журналы display и список слоёв Android. "
                        + "Из существующей папки DLT — перечень и до 2 МиБ последних данных каждого из 4 свежих журналов. "
                        + "Ограничения размера и количества для QNX сняты, общего таймера сбора нет. Нужны свободное место и доступ к встроенному ADB. "
                        + "Сбор можно отменить; зависшее соединение прервётся с сохранением уже полученных данных. Доступный su 0 "
                        + "проверяется без перезапуска adbd. для QNX проверяются ключи SSH приборки и Natro; "
                        + "если сервис недоступен, службы и firewall не меняются. Прошивка и настройки не изменяются. "
                        + "Отсутствующие или недоступные файлы будут отмечены. Архив содержит закрытые "
                        + "системные файлы и журналы, которые могут содержать личные данные — передавайте его лично, не публикуйте. Хранятся два последних ZIP "
                        + "во временной памяти приложения. При закрытии экрана сбор отменяется.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Продолжить", (dialog, which) ->
                        new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Какой режим приборки сейчас?")
                                .setSingleChoiceItems(new String[]{"Не отмечать", "Обычный режим", "Навигационный режим"},0,
                                        (choice,index)->selected[0]=index)
                                .setNegativeButton("Отмена",null)
                                .setPositiveButton("Снять дамп",(choice,index)->startSystemDump(states[selected[0]])).show()).show();
    }

    private void startSystemDump(String captureState) {
        final boolean wings=captureState.startsWith("wings_");
        final boolean fullVehicle=captureState.equals("full_vehicle")||captureState.equals("full_vehicle_all");
        if (!dezz.status.widget.diagnostics.SystemFileDump.RUNNING.compareAndSet(false, true)) {
            systemDumpState.setText("Другой сбор ещё выполняется. Дождитесь завершения.");
            return;
        }
        final dezz.status.widget.adb.AdbConsoleSession session =
                new dezz.status.widget.adb.AdbConsoleSession(getApplicationContext());
        systemDumpSession = session;
        systemDumpFile = null;
        systemDumpShare.setEnabled(false);
        systemDumpSave.setEnabled(false);
        systemDumpButton.setText("Отменить сбор");
        systemDumpState.setText("Подключение к ADB…");
        final java.util.concurrent.atomic.AtomicReference<dezz.status.widget.diagnostics.SystemFileDump.Report> result =
                new java.util.concurrent.atomic.AtomicReference<>();
        session.submitSystemDump(adb -> {
            adb.connect();
            dezz.status.widget.diagnostics.SystemFileDump.Shell shell=new dezz.status.widget.diagnostics.SystemFileDump.Shell() {
                        public dezz.status.widget.adb.AdbShellResult.Result command(String command) throws Exception {
                            return adb.command(command);
                        }
                        public dezz.status.widget.adb.AdbShellResult.Result commandBounded(String command, int limit) throws Exception {
                            return adb.commandBounded(command, limit);
                        }
                        public dezz.status.widget.adb.AdbShellResult.Result commandTimed(String command,int limit,long timeoutMs)throws Exception {
                            return adb.commandTimed(command,limit,timeoutMs);
                        }
                    };
            dezz.status.widget.diagnostics.SystemFileDump.Progress progress=text -> runOnUiThread(() -> {
                        if (!isDestroyed() && systemDumpSession == session) systemDumpState.setText(text);
                    });
            result.set(wings
                    ?dezz.status.widget.diagnostics.WingsEvidenceArchive.collect(new File(getCacheDir(),"exports"),shell,progress,BuildConfig.VERSION_NAME,captureState.substring(6))
                    :fullVehicle
                    ?dezz.status.widget.diagnostics.VehicleEvidenceArchive.collect(new File(getCacheDir(),"exports"),shell,progress,BuildConfig.VERSION_NAME,adb::collectQnxFull, captureState.equals("full_vehicle_all")?null:dezz.status.widget.diagnostics.QnxExclusions.load())
                    :dezz.status.widget.diagnostics.SystemFileDump.collect(new File(getCacheDir(),"exports"),shell,progress,BuildConfig.VERSION_NAME,adb::collectQnx,captureState));
        }, error -> {
            session.close();
            dezz.status.widget.diagnostics.SystemFileDump.RUNNING.set(false);
            runOnUiThread(() -> {
                if (isDestroyed() || systemDumpSession != session) return;
                systemDumpSession = null;
                systemDumpButton.setText("Собрать системные файлы");
                dezz.status.widget.diagnostics.SystemFileDump.Report report = result.get();
                if (report == null) {
                    systemDumpState.setText("Дамп не создан: ADB недоступен, сбор отменён или произошла ошибка хранения. "
                            + "Проверьте подключение и авторизацию в разделе ADB. Перезапуск служб не выполнялся.");
                } else {
                    systemDumpFile = report.file;
                    systemDumpShare.setEnabled(true);
                    systemDumpSave.setEnabled(true);
                    systemDumpState.setText((report.complete && error == null ? "Сбор завершён. " : "Частичный дамп. ")
                            + ((fullVehicle||wings)?report.summary+" ":"Получено "+report.collected+"/"+report.requested+" файлов. ")
                            + (wings?"Время, снимки и пропуски — в manifest.tsv и session.txt. ":fullVehicle?"Охват и пропуски — в qnx/metadata/full-tree.tsv; контрольные суммы — в manifest.tsv. "
                            :"Причины пропусков — в manifest.tsv, QNX — в qnx-diagnostics.txt. ")+"Нажмите «Отправить системный архив ZIP».");
                }
            });
        });
    }

    private void confirmDumpToDownloads() {
        if (systemDumpFile == null) return;
        if (checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 8767);
            systemDumpState.setText("Разрешите доступ к файлам и снова нажмите «В Загрузки/Natro».");
            return;
        }
        final File source = systemDumpFile;
        new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Сохранить дамп для iPhone?")
                .setMessage("Копия ZIP будет в общей папке Download/Natro. Она доступна другим приложениям "
                        + "и сопряжённому телефону при включённом обмене. Файл не удаляется автоматически. "
                        + "Дамп может содержать закрытые системные файлы — не публикуйте его.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    systemDumpSave.setEnabled(false);
                    try { exportWorker.execute(() -> {
                        String message;
                        try {
                            File directory = new File(android.os.Environment.getExternalStoragePublicDirectory(
                                    android.os.Environment.DIRECTORY_DOWNLOADS), "Natro");
                            File saved = new dezz.status.widget.transfer.NatroSharedFolder(directory).exportDump(source);
                            message = "Сохранено: Download/Natro/" + saved.getName()
                                    + ". В обмене с телефоном обновите папку Natro и нажмите «Скачать».";
                        } catch (Exception error) { message = "Не удалось сохранить в Download/Natro. Проверьте разрешение и свободное место. Приватный ZIP сохранён."; }
                        final String result = message;
                        runOnUiThread(() -> { if (!isDestroyed()) {
                            systemDumpSave.setEnabled(systemDumpFile != null && systemDumpSession == null);
                            systemDumpState.setText(result);
                        }});
                    }); } catch (java.util.concurrent.RejectedExecutionException busy) {
                        systemDumpSave.setEnabled(true);
                        systemDumpState.setText("Экспорт занят. Повторите после завершения.");
                    }
                }).show();
    }

    private void markProblem() {
        if (!DiagnosticJournal.isEnabled()) {
            Toast.makeText(this, "Сначала включите подробную запись. Прошлые события восстановить нельзя.", Toast.LENGTH_LONG).show();
            return;
        }
        String[] labels = {"VA / кнопки", "Белая полоса / приборка", "Телефон", "Медиа", "Карта / HUD", "HOME пассажира", "Другая проблема"};
        String[] reasons = {"user_va", "user_white_bar", "user_phone", "user_media", "user_map", "user_passenger_home", "user_other"};
        new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Какая проблема сейчас?").setItems(labels, (dialog, which) -> {
            String result = dezz.status.widget.diagnostics.CausalDiagnostics.capture(reasons[which], true);
            boolean accepted = result.contains("/incident-");
            Toast.makeText(this, accepted ? "Метка принята. Через несколько секунд сохраните отчёт ZIP."
                    : "Снимок уже запрошен; подождите несколько секунд", Toast.LENGTH_LONG).show();
        }).show();
    }

    private void copyJournal() {
        ClipboardManager manager =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager == null) return;
        manager.setPrimaryClip(ClipData.newPlainText(
                "Natro diagnostics", journal.getText()));
        Toast.makeText(this, "Журнал скопирован", Toast.LENGTH_SHORT).show();
    }

    private void confirmClearJournal() {
        new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent()
                .setTitle("Очистить журнал?")
                .setMessage("Файлы отдельных сессий регистратора останутся.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Очистить", (dialog, which) -> {
                    try { exportWorker.execute(() -> { DiagnosticJournal.clear(); runOnUiThread(this::refreshJournal); }); }
                    catch (java.util.concurrent.RejectedExecutionException busy) {
                        Toast.makeText(this, "Дождитесь завершения экспорта", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void share(@Nullable File file, @NonNull String mime) {
        if (file == null) {
            Toast.makeText(this, "Файл пока недоступен", Toast.LENGTH_SHORT).show();
            return;
        }
        Uri uri = FileProvider.getUriForFile(this,
                getPackageName() + ".fileprovider", file);
        Intent share = new Intent(Intent.ACTION_SEND)
                .setType(mime)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(share, "Отправить диагностический файл"));
    }

    private void refreshOverlayIfVisible() {
        if (preferences.actionRecorderOverlayVisible.get()) {
            ActionRecorderOverlayService.show(this);
        }
    }

    private static int levelColor(@NonNull DiagnosticJournal.Level level) {
        switch (level) {
            case ERROR: return 0xFFFF453A;
            case WARN: return 0xFFFFD60A;
            case DEBUG: return 0xFF8E8E93;
            default: return 0xFFE8E8ED;
        }
    }

    @NonNull
    private static String selected(@Nullable Spinner spinner) {
        if (spinner == null || spinner.getSelectedItem() == null) return ALL;
        return spinner.getSelectedItem().toString();
    }

    @NonNull
    private Spinner spinner(@NonNull String[] values) {
        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, values));
        return spinner;
    }

    @NonNull
    private TextView logText() {
        TextView value = label("");
        SettingsStyle.keep(value);
        value.setTextColor(0xFFE8E8ED);
        value.setTypeface(Typeface.MONOSPACE);
        value.setTextSize(SettingsStyle.textSp(this));
        value.setTextIsSelectable(true);
        value.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xFF101217);
        background.setCornerRadius(dp(12));
        background.setStroke(dp(1), 0x557F7F7F);
        value.setBackground(background);
        return value;
    }

    @NonNull
    private Switch switchView(@NonNull String label, boolean checked) {
        Switch value = new Switch(this);
        value.setText(label);
        value.setTextSize(17);
        value.setChecked(checked);
        value.setPadding(dp(10), dp(8), dp(10), dp(8));
        return value;
    }

    @NonNull
    private Button button(@NonNull String label) {
        Button value = new Button(this);
        value.setText(label);
        value.setAllCaps(false);
        value.setTextSize(15);
        value.setMinWidth(0);
        value.setMinimumWidth(0);
        return value;
    }

    @NonNull
    private TextView heading(@NonNull String text, int sp) {
        TextView value = label(text);
        value.setTextSize(sp);
        value.setTypeface(value.getTypeface(), Typeface.BOLD);
        return value;
    }

    @NonNull
    private TextView label(@NonNull String text) {
        TextView value = new TextView(this);
        value.setText(text);
        value.setTextColor(SettingsStyle.ink(this));
        value.setTextSize(16);
        return value;
    }

    @NonNull
    private LinearLayout row() {
        LinearLayout value = new LinearLayout(this);
        value.setOrientation(LinearLayout.HORIZONTAL);
        return value;
    }

    @NonNull
    private LinearLayout column() {
        LinearLayout value = new LinearLayout(this);
        value.setOrientation(LinearLayout.VERTICAL);
        return value;
    }

    @NonNull
    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    @NonNull
    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    @NonNull
    private LinearLayout.LayoutParams weightedWithMargin(int top) {
        LinearLayout.LayoutParams value = weighted();
        value.setMarginStart(dp(top));
        return value;
    }

    @NonNull
    private LinearLayout.LayoutParams topMargin(int top) {
        LinearLayout.LayoutParams value = matchWrap();
        value.topMargin = dp(top);
        return value;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static final class SeekListener implements SeekBar.OnSeekBarChangeListener {
        interface Callback {
            void changed(int progress);
        }

        @NonNull private final Callback callback;

        SeekListener(@NonNull Callback callback) {
            this.callback = callback;
        }

        @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            if (fromUser) callback.changed(progress);
        }

        @Override public void onStartTrackingTouch(SeekBar seekBar) {
        }

        @Override public void onStopTrackingTouch(SeekBar seekBar) {
        }
    }

    private static final class SimpleSelectionListener
            implements android.widget.AdapterView.OnItemSelectedListener {
        @NonNull private final Runnable callback;

        SimpleSelectionListener(@NonNull Runnable callback) {
            this.callback = callback;
        }

        @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                             int position, long id) {
            callback.run();
        }

        @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {
        }
    }
}
