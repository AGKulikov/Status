/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package dezz.status.widget.servicemode;

import dezz.status.widget.R;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dezz.status.widget.databinding.ServiceModeActivityMainBinding;

public class MainActivity extends AppCompatActivity {
    private ExcludeAppsStorage excludeAppsStorage;
    private AppsToHideStorage appsToHideStorage;
    private PinStorage pinStorage;
    private PinDialogs pinDialogs;
    private PermissionGate permissionGate;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService backgroundExecutor = Executors.newSingleThreadExecutor();

    ServiceModeActivityMainBinding binding;
    private AppsAdapter adapter;
    private boolean started;
    private boolean isRestoreMode = false;
    private boolean adbOperationInProgress = false;

    /** Whether the battery-optimization nudge was already shown this session. */
    private boolean batteryPromptShown = false;

    /** Incremented on every mode switch — used to discard stale list-build results. */
    private int listGeneration = 0;

    /** Latest snapshot of host scans — refreshed live as the discovery progresses. */
    private List<ShellExecutor.HostScanResult> lastHostScans = null;
    private boolean connectionProbingFinished = false;
    private java.util.concurrent.Future<?> connectionScan;
    private int scanGeneration;

    /** Live reference to the connection-details dialog body when open, null otherwise. */
    private TextView connectionDetailsBody;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        excludeAppsStorage = new ExcludeAppsStorage(this);
        appsToHideStorage = new AppsToHideStorage(this);
        pinStorage = new PinStorage(this);
        pinDialogs = new PinDialogs(this, pinStorage, appsToHideStorage, this::updatePinState);
        permissionGate = new PermissionGate(this);

        // Do not replace the user's global Natro theme when opening this one section.
        binding = ServiceModeActivityMainBinding.inflate(this.getLayoutInflater());
        setContentView(binding.getRoot());
        android.widget.Button back = new android.widget.Button(this);
        back.setText("← Назад"); back.setContentDescription("Назад"); back.setOnClickListener(v -> finish());
        ((android.widget.LinearLayout) binding.headerText.getParent()).addView(back, 0);
        dezz.status.widget.settings.SettingsBackNavigation.applySafeTopInset(this, binding.getRoot());

        ensureMainActivityEnabled();
        initializeViews();
        // PermissionGate asks contextually when the user attempts to hide apps.
    }

    @Override
    protected void onStop() {
        started = false;
        ++scanGeneration;
        if (connectionScan != null) { connectionScan.cancel(true); connectionScan = null; }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        backgroundExecutor.shutdownNow();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        permissionGate.handleResult(requestCode, grantResults);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (started) DialerCodeReceiver.consumeRecovery(this, this::reloadServiceMode);
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        if (DialerCodeReceiver.consumeRecovery(this, this::reloadServiceMode)) return;
        reloadServiceMode();
    }

    private void reloadServiceMode() {
        if (isFinishing() || isDestroyed() || !started) return;
        updatePinState();
        checkAdbStatus();

        if (adbOperationInProgress) return;
        final int generation = beginListLoad();
        // Run orphan detection on background thread, then update UI
        backgroundExecutor.execute(() -> {
            Map<String, String> orphans = AppListBuilder.findOrphanedApps(this, appsToHideStorage);
            if (!orphans.isEmpty()) {
                appsToHideStorage.save(orphans);
            }
            postIfAlive(() -> {
                if (generation != listGeneration || adbOperationInProgress) return;
                if (appsToHideStorage.hasHiddenApps()) {
                    // KeepAliveService only runs when Natro itself stays visible.
                    // A rejected foreground service must not block the fallback recovery UI.
                    try { KeepAliveService.start(getApplicationContext()); }
                    catch (RuntimeException failure) {
                        Toast.makeText(this, "Не удалось запустить фоновую службу восстановления",
                                Toast.LENGTH_LONG).show();
                    }
                    switchToRestoreMode();
                } else {
                    // Nothing hidden (possibly restored externally, e.g. via adb) — make
                    // sure the keep-alive service isn't left running for nothing.
                    KeepAliveService.stop(getApplicationContext());
                    switchToHideMode();
                }
            });
        });
    }

    /** Post a Runnable to the main thread, but skip if the activity is finishing/destroyed. */
    private void postIfAlive(Runnable r) {
        mainHandler.post(() -> {
            if (isFinishing() || isDestroyed()) return;
            r.run();
        });
    }

    private void initializeViews() {
        final String appVersion = VersionGetter.getAppVersionName(this);
        if (appVersion != null) {
            binding.headerText.setText(String.format("%s %s", getString(R.string.service_mode_app_name), appVersion));
        }
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(this));

        binding.hideAppsButton.setOnClickListener(v -> disableApps());
        binding.restoreAppsButton.setOnClickListener(v -> restoreSelectedApps());
        binding.settingsButton.setOnClickListener(v -> pinDialogs.showSetOrChange());
        binding.aboutButton.setOnClickListener(v -> startActivity(new Intent(this, AboutActivity.class)));
        binding.pinHintRow.setOnClickListener(v -> pinDialogs.showSetOrChange());
        binding.connectionStatusText.setOnClickListener(v -> showConnectionDetailsIfAny());

        binding.tabHide.setOnClickListener(v -> {
            if (isRestoreMode) switchToHideMode();
        });
        binding.tabRestore.setOnClickListener(v -> {
            if (!isRestoreMode && appsToHideStorage.hasHiddenApps()) switchToRestoreMode();
        });
    }

    private void showConnectionDetailsIfAny() {
        if (lastHostScans == null || lastHostScans.isEmpty()) return;

        // Custom view so we can keep a reference to the body TextView and refresh it
        // live as more probes complete in the background.
        ScrollView scrollView = new ScrollView(this);
        TextView body = new TextView(this);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        body.setPadding(pad * 2, pad, pad * 2, pad);
        body.setTextColor(ContextCompat.getColor(this, R.color.service_mode_text_primary));
        body.setTextSize(14);
        body.setLineSpacing(0, 1.2f);
        scrollView.addView(body);
        connectionDetailsBody = body;

        renderConnectionDetailsBody();

        new AlertDialog.Builder(this)
                .setTitle(R.string.service_mode_connection_details_title)
                .setView(scrollView)
                .setPositiveButton(android.R.string.ok, null)
                .setOnDismissListener(d -> connectionDetailsBody = null)
                .show();
    }

    /** Renders the dialog body from {@link #lastHostScans}. No-op if dialog is closed. */
    private void renderConnectionDetailsBody() {
        TextView target = connectionDetailsBody;
        if (target == null || lastHostScans == null) return;

        boolean anySuccess = findActiveHostPort(lastHostScans) != null;

        StringBuilder body = new StringBuilder();
        body.append(getString(anySuccess
                ? R.string.service_mode_connection_details_intro_success
                : R.string.service_mode_connection_details_intro));
        body.append("\n");
        for (ShellExecutor.HostScanResult host : lastHostScans) {
            boolean hasMatch = false;
            for (ShellExecutor.PortResult p : host.ports) {
                if (p.hasSupportedTransport()) { hasMatch = true; break; }
            }

            // Status emoji: ✅ found something, ❌ done & nothing, ⏳ still scanning
            String prefix;
            if (hasMatch) {
                prefix = "✅ ";
            } else if (host.scanning) {
                prefix = "⏳ ";
            } else {
                prefix = "❌ ";
            }

            body.append("\n").append(prefix).append(host.host);
            if (host.scanning) {
                body.append(" ").append(getString(R.string.service_mode_connection_scanning_marker));
            }
            body.append("\n");

            if (host.ports.isEmpty()) {
                body.append("    ").append(getString(host.scanning
                        ? R.string.service_mode_connection_host_searching
                        : R.string.service_mode_connection_host_no_open_ports)).append("\n");
            } else {
                for (ShellExecutor.PortResult p : host.ports) {
                    appendPortBlock(body, p);
                }
            }
        }
        if (!connectionProbingFinished) {
            body.append("\n").append(getString(R.string.service_mode_connection_details_in_progress));
        }
        target.setText(body.toString().trim());
    }

    private void checkAdbStatus() {
        if (connectionScan != null) connectionScan.cancel(true);
        final int generation = ++scanGeneration;
        binding.connectionStatusText.setText(R.string.service_mode_connection_checking);
        binding.connectionStatusText.setTextColor(ContextCompat.getColor(this, R.color.service_mode_text_secondary));
        lastHostScans = null;
        connectionProbingFinished = false;

        connectionScan = ShellExecutor.getInstance(this).checkConnection((hosts, finished) -> postIfAlive(() -> {
            if (generation != scanGeneration) return;
            lastHostScans = hosts;
            connectionProbingFinished = finished;
            updateConnectionStatusText();
            renderConnectionDetailsBody();
        }));
    }

    private void updateConnectionStatusText() {
        ActiveEndpoint active = findActiveHostPort(lastHostScans);
        if (active != null) {
            String label = active.transport + " " + ShellExecutor.formatHostPort(active.host, active.port);
            binding.connectionStatusText.setText(getString(R.string.service_mode_connection_connected, label));
            binding.connectionStatusText.setTextColor(ContextCompat.getColor(this, R.color.service_mode_adb_ok));
        } else if (connectionProbingFinished) {
            binding.connectionStatusText.setText(R.string.service_mode_connection_error);
            binding.connectionStatusText.setTextColor(ContextCompat.getColor(this, R.color.service_mode_adb_error));
        } else {
            binding.connectionStatusText.setText(R.string.service_mode_connection_checking);
            binding.connectionStatusText.setTextColor(ContextCompat.getColor(this, R.color.service_mode_text_secondary));
        }
    }

    /** Active endpoint snapshot (host + port + transport) used in the status line. */
    private static class ActiveEndpoint {
        final String host;
        final int port;
        final String transport;
        ActiveEndpoint(String host, int port, String transport) {
            this.host = host; this.port = port; this.transport = transport;
        }
    }

    private static ActiveEndpoint findActiveHostPort(List<ShellExecutor.HostScanResult> hosts) {
        if (hosts == null) return null;
        for (ShellExecutor.HostScanResult h : hosts) {
            for (ShellExecutor.PortResult p : h.ports) {
                String transport = p.successfulTransport();
                if (p.isActive && transport != null) {
                    return new ActiveEndpoint(h.host, p.port, transport);
                }
            }
        }
        return null;
    }

    /** Renders one port — checkmark + port number + protocol if found, cross otherwise. */
    private void appendPortBlock(StringBuilder body, ShellExecutor.PortResult p) {
        if (p.probes.isEmpty()) {
            // Still probing — neutral marker.
            body.append("    … :").append(p.port).append(" — ")
                    .append(getString(R.string.service_mode_connection_port_probing)).append("\n");
            return;
        }
        String successful = p.successfulTransport();
        if (successful != null) {
            body.append("    ✓ :").append(p.port).append(" — ").append(successful);
            if (p.isActive) {
                body.append(" (").append(getString(R.string.service_mode_connection_attempt_active)).append(")");
            }
        } else {
            body.append("    ✗ :").append(p.port);
        }
        body.append("\n");
    }

    // ── Mode switching ────────────────────────────────────────────────

    private void switchToHideMode() {
        isRestoreMode = false;
        updateTabAppearance();
        setupHideMode(null);
    }

    private void switchToRestoreMode() {
        isRestoreMode = true;
        updateTabAppearance();
        setupRestoreMode(null);
    }

    private void updateTabAppearance() {
        boolean hasHiddenApps = appsToHideStorage.hasHiddenApps();
        int accent = ContextCompat.getColor(this, R.color.service_mode_accent);
        int transparent = ContextCompat.getColor(this, android.R.color.transparent);
        int primaryText = ContextCompat.getColor(this, R.color.service_mode_text_primary);
        int secondaryText = ContextCompat.getColor(this, R.color.service_mode_text_secondary);
        int disabledText = ContextCompat.getColor(this, R.color.service_mode_tab_disabled);

        if (isRestoreMode) {
            binding.tabRestore.setTextColor(primaryText);
            binding.tabRestore.setTypeface(null, Typeface.BOLD);
            binding.tabRestoreIndicator.setBackgroundColor(accent);

            binding.tabHide.setTextColor(secondaryText);
            binding.tabHide.setTypeface(null, Typeface.NORMAL);
            binding.tabHideIndicator.setBackgroundColor(transparent);
        } else {
            binding.tabHide.setTextColor(primaryText);
            binding.tabHide.setTypeface(null, Typeface.BOLD);
            binding.tabHideIndicator.setBackgroundColor(accent);

            binding.tabRestore.setTextColor(hasHiddenApps ? secondaryText : disabledText);
            binding.tabRestore.setTypeface(null, Typeface.NORMAL);
            binding.tabRestoreIndicator.setBackgroundColor(transparent);
        }

        binding.tabRestore.setEnabled(hasHiddenApps);
    }

    private int beginListLoad() {
        // A tab changes immediately, its data arrives later. Never submit the previous tab's list.
        adapter = null;
        binding.recyclerView.setAdapter(null);
        return ++listGeneration;
    }

    private void setupHideMode(Set<String> retry) {
        binding.modeHeaderText.setText(R.string.service_mode_hide_mode_header);
        binding.hideAppsButton.setVisibility(View.VISIBLE);
        binding.restoreAppsButton.setVisibility(View.GONE);
        updatePinState();

        // Building the list does N PackageManager IPC calls — run off the UI thread.
        // Generation counter prevents stale results from overwriting newer ones when
        // the user switches modes rapidly.
        final int gen = beginListLoad();
        backgroundExecutor.execute(() -> {
            List<AppInfo> appsList = AppListBuilder.hidableApps(this, excludeAppsStorage);
            postIfAlive(() -> {
                if (gen != listGeneration) return;
                if (retry != null) {
                    for (AppInfo app : appsList) app.setChecked(retry.contains(app.getPackageName()));
                }
                adapter = new AppsAdapter(appsList, excludeAppsStorage);
                binding.recyclerView.setAdapter(adapter);
                updateEmptyState(appsList.isEmpty(), R.string.service_mode_empty_hide_list);
            });
        });
    }

    private void setupRestoreMode(Set<String> retry) {
        binding.modeHeaderText.setText(R.string.service_mode_restore_mode_header);
        binding.hideAppsButton.setVisibility(View.GONE);
        binding.restoreAppsButton.setVisibility(View.VISIBLE);
        updatePinState();

        // hiddenApps() may also clean up stale storage entries.
        final int gen = beginListLoad();
        backgroundExecutor.execute(() -> {
            List<AppInfo> hiddenApps = AppListBuilder.hiddenApps(this, appsToHideStorage);
            postIfAlive(() -> {
                if (gen != listGeneration) return;
                if (hiddenApps.isEmpty()) {
                    // Nothing actually disabled — fall back to hide mode
                    switchToHideMode();
                    return;
                }
                if (retry != null) {
                    for (AppInfo app : hiddenApps) app.setChecked(retry.contains(app.getPackageName()));
                }
                adapter = new AppsAdapter(hiddenApps, null);
                binding.recyclerView.setAdapter(adapter);
                updateEmptyState(false, 0);
            });
        });
    }

    private void updateEmptyState(boolean isEmpty, int messageRes) {
        if (isEmpty) {
            binding.emptyStateText.setText(messageRes);
            binding.emptyStateText.setVisibility(View.VISIBLE);
        } else {
            binding.emptyStateText.setVisibility(View.GONE);
        }
    }

    // ── PIN state ──────────────────────────────────────────────────────

    private void updatePinState() {
        if (pinStorage.hasPin()) {
            binding.pinHintRow.setVisibility(View.GONE);
        } else {
            binding.pinHintRow.setVisibility(View.VISIBLE);
            binding.pinHintText.setText(getString(R.string.service_mode_default_pin_hint, PinStorage.DEFAULT_PIN));
        }
    }

    // ── Launcher icon visibility ──────────────────────────────────────

    /**
     * Migration safety net: re-enable MainActivity in case an older build had disabled
     * it directly. New code never disables MainActivity (only the alias), so on legacy
     * installs we may inherit a DISABLED state that prevents the activity from launching.
     */
    private void ensureMainActivityEnabled() {
        try {
            PackageManager p = getPackageManager();
            ComponentName cn = new ComponentName(this, MainActivity.class);
            int state = p.getComponentEnabledSetting(cn);
            if (state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                p.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP);
            }
        } catch (Exception ignored) {}
    }

    // ── ADB operation lifecycle ───────────────────────────────────────

    private void setAdbOperationInProgress(boolean inProgress) {
        adbOperationInProgress = inProgress;
        float dimAlpha = inProgress ? 0.5f : 1f;
        boolean enabled = !inProgress;

        // Action buttons
        binding.hideAppsButton.setEnabled(enabled);
        binding.hideAppsButton.setAlpha(dimAlpha);
        binding.restoreAppsButton.setEnabled(enabled);
        binding.restoreAppsButton.setAlpha(dimAlpha);
        binding.settingsButton.setEnabled(enabled);
        binding.settingsButton.setAlpha(dimAlpha);
        binding.pinHintRow.setEnabled(enabled);

        // Tabs
        binding.tabHide.setEnabled(enabled);
        binding.tabRestore.setEnabled(enabled && appsToHideStorage.hasHiddenApps());

        // List + progress: dim the list and intercept touches with overlay
        binding.recyclerView.setAlpha(dimAlpha);
        binding.listOverlay.setVisibility(inProgress ? View.VISIBLE : View.GONE);
        binding.progressBar.setVisibility(inProgress ? View.VISIBLE : View.GONE);
    }

    // ── Hide flow ──────────────────────────────────────────────────────

    private Set<String> checkedPackages() {
        if (adapter == null) {
            Toast.makeText(this, R.string.service_mode_list_loading, Toast.LENGTH_SHORT).show();
            return null;
        }
        Set<String> selected = new LinkedHashSet<>();
        for (AppInfo app : adapter.getCheckedApps()) selected.add(app.getPackageName());
        if (selected.isEmpty()) {
            Toast.makeText(this, R.string.service_mode_no_apps_selected, Toast.LENGTH_SHORT).show();
            return null;
        }
        if (ShellExecutor.requiresConnectionAtStart(selected, getPackageName())
                && !ShellExecutor.getInstance(this).hasWorkingTransport()) {
            Toast.makeText(this, R.string.service_mode_no_connection_detected, Toast.LENGTH_LONG).show();
            return null;
        }
        return selected;
    }

    private void disableApps() {
        if (adbOperationInProgress || isRestoreMode) return;
        Set<String> packagesToDisable = checkedPackages();
        if (packagesToDisable == null) return;
        if (!pinStorage.hasPin()) {
            pinDialogs.showRequired();
            return;
        }

        if (!permissionGate.hasAll()) {
            permissionGate.showRequiredToHide();
            return;
        }

        // The foreground keep-alive is used only while Natro itself remains visible.
        boolean includesSelf = packagesToDisable.contains(getPackageName());
        if (!includesSelf && !batteryPromptShown && !BatteryOptimization.isIgnoring(this)) {
            batteryPromptShown = true;
            new AlertDialog.Builder(this)
                    .setTitle(R.string.service_mode_battery_opt_title)
                    .setMessage(R.string.service_mode_battery_opt_message)
                    .setPositiveButton(R.string.service_mode_battery_opt_grant, (dialog, which) -> BatteryOptimization.request(this))
                    .setNegativeButton(R.string.service_mode_later, (dialog, which) -> disableApps())
                    .show();
            return;
        }

        StringBuilder appNames = new StringBuilder();
        for (AppInfo app : adapter.getCheckedApps()) {
            if (appNames.length() > 0) appNames.append("\n");
            appNames.append("• ").append(app.getAppName());
        }
        if (includesSelf) {
            appNames.append("\n\nNatro приостановит работу на всех экранах. Исчезнут значок и HOME, "
                    + "строка состояния, панели, уведомления и интерфейс Natro на HUD, "
                    + "приборке и пассажирском экране. Настройки сохранятся."
                    + "\n\nДля возврата наберите PIN в штатной звонилке. Если магнитола принудительно "
                    + "остановит приложение, PIN может не сработать. Резервный вход в системных "
                    + "настройках — Приложения → Natro → Дополнительные настройки.");
            if (packagesToDisable.size() > 1) {
                appNames.append("\n\nNatro приостановит работу даже при ошибке ADB. "
                        + "Для остальных приложений нужен доступ по ADB.");
            }
        }

        final int confirmedList = listGeneration;
        new AlertDialog.Builder(this)
                .setTitle(R.string.service_mode_hide_confirm_title)
                .setMessage(getString(R.string.service_mode_hide_confirm_message, appNames.toString()))
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    if (confirmedList == listGeneration && !isRestoreMode && !adbOperationInProgress)
                        submitSelection(packagesToDisable, true);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    // ── Restore flow ───────────────────────────────────────────────────

    private void restoreSelectedApps() {
        if (adbOperationInProgress || !isRestoreMode) return;
        Set<String> packagesToEnable = checkedPackages();
        if (packagesToEnable != null) submitSelection(packagesToEnable, false);
    }

    private void submitSelection(Set<String> selected, boolean hide) {
        setAdbOperationInProgress(true);
        ShellExecutor shell = ShellExecutor.getInstance(this);
        ShellExecutor.BatchCallback callback = new ShellExecutor.BatchCallback() {
            @Override public void onResult(ShellExecutor.BatchResult result) {
                // The worker already committed each confirmed change. A late callback must never
                // re-add a record that the owner has since restored with the dialer PIN.
                postIfAlive(() -> showResult(selected, hide, result));
            }

            @Override public void onConnectionError(String error) {
                postIfAlive(() -> {
                    setAdbOperationInProgress(false);
                    Toast.makeText(MainActivity.this, error, Toast.LENGTH_LONG).show();
                });
            }
        };
        if (hide) shell.disableApps(new ArrayList<>(selected), callback);
        else shell.enableApps(selected, callback);
    }

    private void showResult(Set<String> selected, boolean hide, ShellExecutor.BatchResult result) {
        setAdbOperationInProgress(false);
        Set<String> succeeded = result.getSucceededPackages();
        boolean selfHidden = hide && succeeded.contains(getPackageName());
        if (result.isFullSuccess()) {
            if (selfHidden) {
                finishAndRemoveTask();
                return;
            }
            Toast.makeText(this, hide ? R.string.service_mode_apps_hidden_successfully
                    : R.string.service_mode_apps_restored_successfully, Toast.LENGTH_LONG).show();
            if (hide) finish();
            else if (appsToHideStorage.hasHiddenApps()) switchToRestoreMode();
            else switchToHideMode();
            return;
        }

        // Keep the recovery screen open until the owner has seen any unconfirmed targets.
        // Preselect only those targets on retry, without rewriting saved exclusions.
        Set<String> remaining = new LinkedHashSet<>(selected);
        remaining.removeAll(succeeded);
        updateTabAppearance();
        if (hide) setupHideMode(remaining);
        else setupRestoreMode(remaining);
        String title = result.hasAnySuccess() ? "Операция выполнена частично"
                : "Не удалось подтвердить изменения";
        String summary = selfHidden ? "Работа Natro приостановлена.\n\n"
                : succeeded.contains(getPackageName()) ? "Natro восстановлен.\n\n" : "";
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(summary + String.join("\n", result.getErrors()))
                .setPositiveButton("К списку", null)
                .setNegativeButton("Закрыть", (dialog, which) -> finishAndRemoveTask())
                .show();
    }
}
