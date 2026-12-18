/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import dezz.status.widget.ha.api.HaApiController;
import dezz.status.widget.mqtt.MqttController;
import dezz.status.widget.sprut.SprutHubController;

import java.util.Locale;

/** Shared status summaries. Never put raw network errors, endpoints or credentials in the UI. */
final class SmartHomeStatus {
    private SmartHomeStatus() {}

    static boolean homeAssistantReady() {
        HaApiController controller = HaApiController.active();
        return controller != null && controller.isOnline();
    }

    static String homeAssistant(Preferences prefs) {
        return describe(prefs.haApiEnabled.get(), homeAssistantReady(), HaApiController.connectionDetail());
    }

    static String sprut(Preferences prefs) {
        return describe(prefs.sprutEnabled.get(), SprutHubController.isSynced(), SprutHubController.connectionDetail());
    }

    static String mqtt(Preferences prefs) {
        return describe(prefs.mqttEnabled.get(), MqttController.isConnected(), MqttController.connectionDetail());
    }

    static String describe(boolean enabled, boolean online, String detail) {
        if (!enabled) return "Выключено";
        if (online) return "Подключено";
        String value = detail == null ? "" : detail.toLowerCase(Locale.ROOT);
        if (value.isEmpty() || value.equals("disabled") || value.equals("not started")
                || value.equals("stopped") || value.equals("automatic lifecycle quiet")) {
            return "Ожидает запуска";
        }
        if (value.equals("connecting")) return "Подключение…";
        if (value.equals("authorizing") || value.startsWith("waiting for authentication"))
            return "Проверка доступа…";
        if (value.startsWith("refreshing") || value.startsWith("subscribing") || value.startsWith("loading"))
            return "Обновление устройств…";
        if (value.contains("configuration") || value.startsWith("invalid url"))
            return "Проверьте параметры подключения";
        if (value.contains("auth") || value.contains("credential") || value.contains("password"))
            return "Проверьте данные для входа";
        if (value.contains("ssl") || value.contains("certificate") || value.contains("tls"))
            return "Не удалось установить защищённое соединение";
        if (value.contains("timeout") || value.contains("timed out"))
            return "Сервер не ответил вовремя";
        return "Нет соединения";
    }
}
