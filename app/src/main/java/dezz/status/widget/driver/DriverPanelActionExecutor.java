/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget.driver;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.media.AudioManager;
import android.os.SystemClock;
import android.view.View;
import android.view.KeyEvent;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.List;

import dezz.status.widget.IntentScenarioSettingsActivity;
import dezz.status.widget.LauncherActivity;
import dezz.status.widget.LauncherSettingsActivity;
import dezz.status.widget.PassengerLauncherSettingsActivity;
import dezz.status.widget.Preferences;
import dezz.status.widget.ScenarioSettingsActivity;
import dezz.status.widget.SettingsHubActivity;
import dezz.status.widget.launcher.PassengerHomeLauncher;
import dezz.status.widget.WidgetAccessibilityService;
import dezz.status.widget.automation.ScenarioTriggerReceiver;
import dezz.status.widget.car.CarControlCommand;
import dezz.status.widget.car.CarControlState;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.TrunkControlSafety;
import dezz.status.widget.launcher.LauncherShortcutStore;
import dezz.status.widget.integration.HwgpsIntegration;
import dezz.status.widget.launcher.YandexWindowLauncher;
import dezz.status.widget.launcher.routes.FavoriteRouteConfig;
import dezz.status.widget.launcher.routes.FavoriteRoutesConfigStore;
import dezz.status.widget.launcher.routes.YandexRouteLauncher;
import dezz.status.widget.scenario.IntentActionRule;
import dezz.status.widget.scenario.IntentActionRuleStore;
import dezz.status.widget.settings.SettingsDestinationCatalog;
import dezz.status.widget.shell.PrivilegedShell;

/** Executes the same shortcut model outside {@code LauncherActivity}. */
public final class DriverPanelActionExecutor {
    public interface Host {
        void showAllApps(@Nullable View anchor);
        void showFavorites(@NonNull String panelId, @Nullable View anchor);
        void triggerStockClimate();
        @Nullable CarControlState carControlState(@NonNull String controlId);
    }

    private final Context context;
    private final Preferences preferences;
    private final Host host;
    private final int displayId;

    public DriverPanelActionExecutor(@NonNull Context context,
                                     @NonNull Preferences preferences,
                                     @NonNull Host host) {
        this(context, preferences, host, android.view.Display.DEFAULT_DISPLAY);
    }

    public DriverPanelActionExecutor(@NonNull Context context, @NonNull Preferences preferences,
            @NonNull Host host, int displayId) {
        this.displayId = displayId;
        this.context = context.getApplicationContext();
        this.preferences = preferences;
        this.host = host;
    }

    public void execute(@NonNull LauncherShortcutStore.Shortcut shortcut) {
        execute(shortcut, null);
    }

    public void execute(@NonNull LauncherShortcutStore.Shortcut shortcut,
                        @Nullable View anchor) {
        try {
            switch (shortcut.kind) {
                case APP:
                    launchComponent(shortcut.target);
                    return;
                case INTENT:
                    Intent command = new Intent(shortcut.target);
                    if (!shortcut.packageName.isEmpty()) command.setPackage(shortcut.packageName);
                    context.sendBroadcast(dezz.status.widget.diagnostics.DiagnosticIntentTrace.attach(context, command));
                    return;
                case RULE:
                    executeRule(shortcut.target);
                    return;
                case PHONE:
                    call(shortcut.target);
                    return;
                case CAR:
                    CarControlCommand requested = new CarControlCommand(
                            shortcut.target, shortcut.command, shortcut.commandValue,
                            shortcut.commandCycleValues);
                    CarControlCommand resolved = TrunkControlSafety.resolve(requested,
                            host.carControlState(shortcut.target));
                    dezz.status.widget.diagnostics.CausalDiagnostics.Span origin=dezz.status.widget.diagnostics.CausalDiagnostics.current();
                    Runnable executeCar = origin.wrap(() -> {
                        dezz.status.widget.diagnostics.CausalDiagnostics.Span trace=dezz.status.widget.diagnostics.CausalDiagnostics.begin(
                                "driver-car", "operation="+shortcut.command+", control="+shortcut.target,10000);
                        trace.run(() -> CarIntegrations.get(context).executeControl(resolved,(success,message)->{
                            trace.finish(success?"callback_success":"callback_failed","effect=unobserved");
                            if(!success){dezz.status.widget.diagnostics.CausalDiagnostics.capture("driver_car_failed",false);
                                toast(message==null?"Команда автомобиля не выполнена":message);}
                        }));
                    });
                    if (TrunkControlSafety.confirmOpeningIfNeeded(
                            anchor != null ? anchor.getContext() : context, resolved, executeCar)) return;
                    executeCar.run();
                    return;
                case INFO:
                case DIVIDER:
                    return;
                case BUILTIN:
                default:
                    executeBuiltin(LauncherShortcutStore.Builtin.fromKey(shortcut.target),
                            shortcut.target, anchor);
            }
        } catch (RuntimeException error) {
            dezz.status.widget.diagnostics.CausalDiagnostics.current().fail("driver_handler", error);
            dezz.status.widget.diagnostics.DiagnosticJournal.warn("button-action",
                    "stage=driver_handler_failed, kind="+shortcut.kind.name()+", reason="+error.getClass().getSimpleName());
            toast("Действие не выполнено: " + shortcut.title);
        }
    }

    public boolean executeLong(@NonNull LauncherShortcutStore.Shortcut shortcut) {
        return executeLong(shortcut, null);
    }

    public boolean executeLong(@NonNull LauncherShortcutStore.Shortcut shortcut,
                               @Nullable View anchor) {
        if (!shortcut.hasLongAction) return false;
        LauncherShortcutStore.Shortcut action = shortcut.copy();
        action.kind = shortcut.longKind;
        action.target = shortcut.longTarget;
        action.packageName = shortcut.longPackageName;
        action.command = shortcut.longCommand;
        action.commandValue = shortcut.longCommandValue;
        action.commandCycleValues = new java.util.ArrayList<>(
                shortcut.longCommandCycleValues);
        execute(action, anchor);
        return true;
    }

    private void executeBuiltin(@NonNull LauncherShortcutStore.Builtin action,
                                @NonNull String rawTarget,
                                @Nullable View anchor) {
        switch (action) {
            case PASSENGER_HOME:
                dezz.status.widget.launcher.PassengerHomeLauncher.open(context);
                return;
            case HOME:
                if (displayId == dezz.status.widget.launcher.PassengerHomeLauncher.DISPLAY_ID) {
                    dezz.status.widget.launcher.PassengerHomeLauncher.open(context);
                    return;
                }
                startActivity(new Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
                return;
            case BACK:
                if (displayId != 0) { passengerKey(KeyEvent.KEYCODE_BACK); return; }
                if (!WidgetAccessibilityService.performGlobalBack()) {
                    PrivilegedShell.get(context).runCommand("input keyevent 4",
                            (output, error) -> {
                                if (error != null) toast("Включите спецвозможности для кнопки «Назад»");
                            });
                }
                return;
            case RECENTS:
                if (displayId != 0) { passengerKey(KeyEvent.KEYCODE_APP_SWITCH); return; }
                if (!WidgetAccessibilityService.performGlobalRecents(
                        accepted -> {
                            if (!accepted) openRecentsWithShell();
                        })) openRecentsWithShell();
                return;
            case STOCK_CLIMATE:
                host.triggerStockClimate();
                return;
            case ALL_APPS:
                host.showAllApps(anchor);
                return;
            case FAVORITES:
                host.showFavorites(LauncherShortcutStore.driverFavoritesPanelId(rawTarget),
                        anchor);
                return;
            case FAVORITE_ROUTE:
                for (FavoriteRouteConfig route :
                        new FavoriteRoutesConfigStore(preferences).load()) {
                    if (!route.enabled || !route.id.equals(
                            LauncherShortcutStore.favoriteRouteId(rawTarget))) continue;
                    if (displayId != 0) {
                        android.net.Uri uri = YandexRouteLauncher.deepLink(route.product, route.address, route.coordinates);
                        startActivity(new Intent(Intent.ACTION_VIEW, uri).setPackage(
                                route.product == FavoriteRouteConfig.Product.MAPS ? "ru.yandex.yandexmaps" : "ru.yandex.yandexnavi")
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                        return;
                    }
                    if (!YandexRouteLauncher.launch(context, route)) {
                        toast("Не удалось открыть маршрут");
                    }
                    return;
                }
                toast("Избранная точка не найдена");
                return;
            case MAPS_WINDOW:
                launchYandex(YandexWindowLauncher.Product.MAPS, false);
                return;
            case MAPS_FULL:
                launchYandex(YandexWindowLauncher.Product.MAPS, true);
                return;
            case NAVIGATOR_WINDOW:
                launchYandex(YandexWindowLauncher.Product.NAVIGATOR, false);
                return;
            case NAVIGATOR_FULL:
                launchYandex(YandexWindowLauncher.Product.NAVIGATOR, true);
                return;
            case MEDIA_PLAY_PAUSE:
                mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
                return;
            case MEDIA_PREVIOUS:
                mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
                return;
            case MEDIA_NEXT:
                mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT);
                return;
            case MEDIA_LIKE:
                dezz.status.widget.launcher.MediaExtraActions.like(context, preferences);
                return;
            case NAVIGATOR_ALICE:
                dezz.status.widget.launcher.MediaExtraActions.alice(context);
                return;
            case FILE_MANAGER:
                dezz.status.widget.FileManagerActivity.launch(context);
                return;
            case HWGPS_FIND_ME:
                if (!HwgpsIntegration.requestFindMe(context)) {
                    toast("HWGPS не установлен или недоступен");
                }
                return;
            case NOTIFICATION_ACCESS:
                startActivity(new Intent(
                        android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            case AUTOMATION_SETTINGS:
                openSettings(SettingsDestinationCatalog.Group.SMART_HOME);
                return;
            case SCENARIOS:
                openEditor(ScenarioSettingsActivity.class);
                return;
            case INTENT_SCENARIOS:
                openEditor(IntentScenarioSettingsActivity.class);
                return;
            case POPUP_SETTINGS:
                openSettings(SettingsDestinationCatalog.Group.PANELS);
                return;
            case EDIT_HOME:
                Intent edit = new Intent(context, LauncherActivity.class)
                        .putExtra(LauncherActivity.EXTRA_EDIT_MODE, true);
                if (displayId == PassengerHomeLauncher.DISPLAY_ID) PassengerHomeLauncher.open(context, edit);
                else startActivity(edit.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            case HOME_SETTINGS:
                openEditor(displayId == PassengerHomeLauncher.DISPLAY_ID
                        ? PassengerLauncherSettingsActivity.class : LauncherSettingsActivity.class);
                return;
            case WIDGET_SETTINGS:
            default:
                startActivity(new Intent(context, SettingsHubActivity.class)
                        .putExtra(SettingsHubActivity.EXTRA_SHOW_BACK, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    private void launchYandex(YandexWindowLauncher.Product product, boolean full) {
        if (displayId != 0) {
            String pkg = product == YandexWindowLauncher.Product.MAPS ? "ru.yandex.yandexmaps" : "ru.yandex.yandexnavi";
            Intent intent = context.getPackageManager().getLaunchIntentForPackage(pkg);
            if (intent == null) { toast("Приложение Яндекса не найдено"); return; }
            startActivity(intent);
            return;
        }
        if (!YandexWindowLauncher.launchOverLauncher(context, product, full)) {
            toast("Приложение Яндекса не найдено");
        }
    }

    private void openRecentsWithShell() {
        PrivilegedShell.get(context).runCommand("input keyevent 187",
                (output, error) -> {
                    if (error != null) {
                        toast("Включите спецвозможности для списка приложений");
                    }
                });
    }

    private void openEditor(Class<? extends android.app.Activity> editor) {
        startActivity(new Intent(context, editor).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void openSettings(SettingsDestinationCatalog.Group group) {
        startActivity(SettingsHubActivity.intent(context, group).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void launchComponent(String flattened) {
        ComponentName component = ComponentName.unflattenFromString(flattened);
        if (component == null) throw new IllegalArgumentException("Invalid component");
        startActivity(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
    }

    private void executeRule(String ruleId) {
        List<IntentActionRule> rules = new IntentActionRuleStore(preferences).loadStrict();
        for (IntentActionRule rule : rules) {
            if (!rule.enabled || !rule.id.equals(ruleId)) continue;
            context.sendBroadcast(dezz.status.widget.diagnostics.DiagnosticIntentTrace.attach(context, new Intent(context, ScenarioTriggerReceiver.class)
                    .setAction(ScenarioTriggerReceiver.ACTION_TRIGGER)
                    .putExtra(ScenarioTriggerReceiver.EXTRA_TRIGGER_ID, rule.id)
                    .putExtra(ScenarioTriggerReceiver.EXTRA_TRIGGER_TOKEN, rule.triggerToken)));
            return;
        }
        throw new IllegalArgumentException("Missing rule");
    }

    private void mediaKey(int keyCode) {
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audio == null) throw new IllegalStateException("Audio unavailable");
        long time = SystemClock.uptimeMillis();
        audio.dispatchMediaKeyEvent(new KeyEvent(time, time, KeyEvent.ACTION_DOWN, keyCode, 0));
        audio.dispatchMediaKeyEvent(new KeyEvent(time, time, KeyEvent.ACTION_UP, keyCode, 0));
    }

    private void call(@NonNull String rawNumber) {
        String number = rawNumber.trim();
        if (number.isEmpty()) throw new IllegalArgumentException("Missing phone number");
        Uri uri = Uri.fromParts("tel", number, null);
        boolean direct = ContextCompat.checkSelfPermission(context,
                Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
        Intent intent = new Intent(direct ? Intent.ACTION_CALL : Intent.ACTION_DIAL, uri)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    private void startActivity(Intent intent) {
        PanelDisplayLauncher.start(context, intent, displayId);
    }

    private void passengerKey(int key) {
        PrivilegedShell.get(context).runCommand("input -d " + displayId + " keyevent " + key,
                (output, error) -> {
                    if (error != null) toast("Не удалось отправить кнопку на пассажирский экран");
                });
    }

    private void toast(String text) {
        android.os.Handler main = new android.os.Handler(context.getMainLooper());
        main.post(() -> Toast.makeText(context, text, Toast.LENGTH_SHORT).show());
    }
}
