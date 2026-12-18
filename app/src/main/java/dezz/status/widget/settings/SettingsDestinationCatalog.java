/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget.settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Single source of truth for every user-facing settings destination.
 *
 * <p>The old UI linked the same screen from several unrelated places (About, HOME, automation,
 * panel composition).  Besides being hard to understand, that made it very easy to add a setting
 * to one "hub" and forget the others.  This catalog gives every destination exactly one canonical
 * section.  Contextual deep links from an editor are still allowed, but the root navigation and
 * search are always generated from this one immutable list.</p>
 */
public final class SettingsDestinationCatalog {
    public static final String ACTION_PERMISSIONS = "action.permissions";
    public static final String ACTION_EXPORT = "action.export";
    public static final String ACTION_IMPORT = "action.import";
    public static final String ACTION_APPEARANCE = "action.appearance";
    public static final String ACTION_RESET = "action.reset";

    public enum Group {
        HOME("home", "Центральный экран", "Рабочий стол, виджеты, боковая панель", "home"),
        PASSENGER("passenger", "Экран пассажира", "Рабочий стол и боковая панель пассажира", "person"),
        DRIVER("driver", "Приборная панель", "Приборы, карта и меню за рулём", "vehicle"),
        HUD("hud", "Проекция HUD", "Карта, манёвры, показатели", "hud"),
        PANELS("panels", "Поверх приложений", "Строка состояния, шторка и окна", "panels"),
        NAVIGATION_MEDIA("navigation_media", "Навигация и музыка", "Навигатор, маршруты и плеер", "navigation"),
        VEHICLE("vehicle", "Автомобиль", "Управление, кнопки и сервисный режим", "vehicle"),
        PHONE("phone", "Телефон и файлы", "iPhone, уведомления и обмен по Wi-Fi", "phone"),
        SMART_HOME("smart_home", "Умный дом и сценарии", "Подключения, правила и команды Android", "smart_home"),
        APP("app", "Система и копии", "Профили, копии и обслуживание Natro", "app");

        // Keep old shortcuts from launchers and previously saved intents working.
        public static final Group STATUS = PANELS;
        public static final Group AUTOMATION = SMART_HOME;
        public static final Group BACKUP = APP;

        @NonNull public final String id;
        @NonNull public final String title;
        @NonNull public final String subtitle;
        @NonNull public final String icon;

        Group(@NonNull String id, @NonNull String title, @NonNull String subtitle,
              @NonNull String icon) {
            this.id = id;
            this.title = title;
            this.subtitle = subtitle;
            this.icon = icon;
        }

        @NonNull
        public static Group fromId(@Nullable String id) {
            if ("status".equals(id)) return STATUS;
            if ("automation".equals(id)) return AUTOMATION;
            if ("backup".equals(id)) return BACKUP;
            if (id != null) {
                for (Group value : values()) if (value.id.equals(id)) return value;
            }
            return HOME;
        }
    }

    public static final class Destination {
        @NonNull public final String id;
        @NonNull public final Group group;
        @NonNull public final String title;
        @NonNull public final String subtitle;
        @NonNull public final String icon;
        @NonNull public final String section;
        @Nullable public final String activityClassName;
        @Nullable public final String action;
        @NonNull public final List<String> keywords;
        private final String searchTitle;
        private final String searchTerms;
        private final String searchGroup;

        private Destination(@NonNull String id, @NonNull Group group, @NonNull String section, @NonNull String title,
                            @NonNull String subtitle, @NonNull String icon,
                            @Nullable String activityClassName, @Nullable String action,
                            @NonNull String... keywords) {
            this.id = id;
            this.group = group;
            this.section = section;
            this.title = title;
            this.subtitle = subtitle;
            this.icon = icon;
            this.activityClassName = activityClassName;
            this.action = action;
            this.keywords = Collections.unmodifiableList(Arrays.asList(keywords));
            this.searchTitle = normalize(title);
            this.searchGroup = normalize(group.title);
            this.searchTerms = normalize(title + " " + subtitle + " " + String.join(" ", keywords));
        }

        /** Distinct launch contexts sharing an Activity, each with a separate settings scope. */
        public String variant() {
            switch (id) {
                case "home_clock": case "home_climate": case "music_player":
                case "navigator_map": case "builtin_styles": return id;
                default: return "";
            }
        }

        public boolean isActivity() {
            return activityClassName != null;
        }

        public boolean matches(@Nullable String rawQuery) {
            String query = normalize(rawQuery);
            return query.isEmpty() ? rawQuery == null || rawQuery.trim().isEmpty()
                    : score(query, query.split(" ")) >= 0;
        }

        // Group hints describe siblings. Indexing the hint on every row made e.g. a search
        // for MQTT return all the other connectors, even when unrelated to that protocol.
        private int score(String query, String[] words) {
            if (searchTitle.equals(query)) return 0;
            if (searchTitle.startsWith(query)) return 1;
            if (searchTitle.contains(query)) return 2;
            if (containsAll(searchTitle, words)) return 3;
            if (searchTerms.contains(query)) return 4;
            if (containsAll(searchTerms, words)) return 5;
            if (searchGroup.equals(query)) return 6;
            return -1;
        }
    }

    private static final Pattern SEPARATORS = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final List<Destination> DESTINATIONS;
    private static final List<Destination> CONTEXTUAL;

    static {
        List<Destination> values = new ArrayList<>();

        values.add(activity("home_behavior", Group.HOME, "Рабочий стол", "Рабочий стол водителя",
                "Рабочий стол по умолчанию, сетка и положение виджетов", "home", "dezz.status.widget.LauncherSettingsActivity",
                "лаунчер", "домашний экран", "фон", "сетка", "полноэкранный", "музыка", "медиа", "трек", "маневр", "навигация", "маршрут", "климат", "информация", "кнопки", "размеры", "позиции кнопок", "подложка", "горизонтальный ряд", "домой", "положение виджетов", "home", "добавить элемент", "рабочий стол", "водитель", "Лаунчер водителя"));
        values.add(activity("all_apps", Group.HOME, "Рабочий стол", "Все приложения водителя",
                "Общий список для рабочего стола и боковой панели", "apps", "dezz.status.widget.AllAppsSettingsActivity",
                "сетка", "столбцы", "скрыть системные", "видимость", "масштаб иконок", "расстояние между иконками"));
        values.add(activity("home_elements", Group.HOME, "Виджеты", "Блок приложений",
                "Положение и оформление блока на рабочем столе", "layout", "dezz.status.widget.PanelElementSettingsActivity",
                "блоки", "виджеты", "элементы главного экрана", "приложения home"));
        values.add(activity("panel_apps", Group.HOME, "Виджеты", "Избранные приложения",
                "Выбор и порядок значков внутри виджета", "apps", "dezz.status.widget.FavoriteAppsSettingsActivity",
                "приложения home", "иконки приложений", "порядок приложений", "Избранные приложения на главном экране"));
        values.add(activity("home_clock", Group.HOME, "Виджеты", "Часы",
                "Видимость, размер и расположение часов", "layout", "dezz.status.widget.PanelElementSettingsActivity",
                "время", "элементы главного экрана"));
        values.add(activity("panel_actions", Group.HOME, "Виджеты", "Кнопки и действия",
                "Плитки управления, приложения и умный дом", "actions", "dezz.status.widget.LauncherShortcutSettingsActivity",
                "кнопки и умный дом", "ярлыки", "иконки home", "плитки", "иконки и действия", "Кнопки на главном экране"));
        values.add(activity("home_climate", Group.HOME, "Виджеты", "Климат на рабочем столе",
                "Состав и оформление виджета климата", "climate", "dezz.status.widget.ClimatePanelSettingsActivity",
                "климат home", "виджет климата", "на главном экране"));
        values.add(activity("panel_vehicle", Group.HOME, "Виджеты", "Показатели автомобиля",
                "Датчики, единицы измерения и вид значений", "vehicle", "dezz.status.widget.VehicleInfoPanelSettingsActivity",
                "автомобильные данные", "датчики автомобиля", "показания", "Данные автомобиля на главном экране"));
        values.add(activity("panel_information", Group.HOME, "Виджеты", "Статусы устройств",
                "Значения и подписи в виджете рабочего стола", "information", "dezz.status.widget.InformationPanelSettingsActivity",
                "блок информация", "показатели устройств", "информационный блок", "Информация на главном экране"));
        values.add(activity("driver_panel", Group.HOME, "Боковая панель", "Боковая панель водителя",
                "Состав, вид и положение боковой панели", "apps", "dezz.status.widget.DriverPanelSettingsActivity",
                "панель водителя", "системные приложения", "домой", "назад", "климат", "оверлей", "10 кнопок", "размер иконок"));
        values.add(activity("driver_favorites", Group.HOME, "Боковая панель", "Избранное водителя",
                "Приложения, быстрые действия и оформление", "apps", "dezz.status.widget.DriverFavoritesSettingsActivity",
                "избранное", "панель водителя", "приложения", "умный дом", "дворники", "климат", "долгое нажатие", "границы", "автоматизация"));

        values.add(activity("passenger_home", Group.PASSENGER, "Рабочий стол", "Рабочий стол пассажира",
                "Автозапуск и расположение виджетов у пассажира", "home", "dezz.status.widget.PassengerLauncherSettingsActivity",
                "пассажирский экран", "лаунчер", "компоновка", "home", "домой пассажир", "рабочий стол пассажира", "Лаунчер пассажира"));
        values.add(activity("passenger_home_apps", Group.PASSENGER, "Рабочий стол", "Приложения рабочего стола пассажира",
                "Только на рабочем столе пассажира", "apps", "dezz.status.widget.PassengerHomeAllAppsSettingsActivity",
                "столбцы", "скрыть системные", "масштаб иконок", "пассажирский экран", "Все приложения на экране пассажира"));
        values.add(activity("passenger_panel", Group.PASSENGER, "Боковая панель", "Боковая панель пассажира",
                "Состав, вид и положение боковой панели пассажира", "apps", "dezz.status.widget.PassengerPanelSettingsActivity",
                "пассажир экран боковая панель", "панель пассажира"));
        values.add(activity("passenger_panel_apps", Group.PASSENGER, "Боковая панель", "Приложения боковой панели пассажира",
                "Отдельный список для панели пассажира", "apps", "dezz.status.widget.PassengerAllAppsSettingsActivity",
                "столбцы", "скрыть системные", "масштаб иконок", "пассажирская панель", "Все приложения на панели пассажира"));
        values.add(activity("passenger_favorites", Group.PASSENGER, "Боковая панель", "Избранное пассажира",
                "Сетка, кнопки и автозакрытие избранного", "apps", "dezz.status.widget.PassengerFavoritesSettingsActivity",
                "пассажир избранное"));

        values.add(activity("panel_instrument_cluster", Group.DRIVER, "", "Приборная панель",
                "Вид приборов, карта, штатные элементы и манёвры", "vehicle", "dezz.status.widget.InstrumentPanelSettingsActivity",
                "приборка", "панель приборов", "спидометр", "тахометр", "одометр", "аналоговый", "цифровой", "карта", "display 2", "dim", "1920 720", "белая полоса", "ограничение скорости", "штатный знак", "tsr", "приборная панель", "приборная доска", "синяя табличка", "манёвр", "карта приборки", "светофоры", "Панель приборов"));
        values.add(activity("panel_dim_menu", Group.DRIVER, "", "Меню приборной панели",
                "Пункты, порядок и управление с руля", "navigation", "dezz.status.widget.DimMenuPanelSettingsActivity",
                "dim", "mNavi", "руль", "меню водителя", "экран водителя", "маршруты", "умный дом", "звонки", "display 2", "меню экрана водителя", "Меню на приборке", "кнопками руля"));

        values.add(activity("panel_hud", Group.HUD, "", "Проекция HUD",
                "Расположение элементов и отдельные настройки карты HUD", "hud", "dezz.status.widget.HudPanelSettingsActivity",
                "hud", "проекция", "внешний дисплей", "стрелки", "светофоры", "полосы", "телеметрия", "умный дом", "сценарии", "сетка", "лобовое стекло", "проекционный экран", "худ", "синяя табличка", "знак манёвра", "карта HUD", "яркость", "штатный HUD"));

        values.add(activity("status_widget", Group.PANELS, "Строка состояния", "Вид и положение строки",
                "Часы, значки, виджет поверх приложений и системные элементы", "status", "dezz.status.widget.MainActivity",
                "виджет", "верхняя строка", "часы", "дата", "wifi", "gps", "bluetooth", "размер", "позиция", "прозрачность", "скругление", "статус бар", "индикаторы", "скрыть часы", "блютус", "где скрывать", "скрывать в", "исключения приложений"));
        values.add(activity("builtin_styles", Group.PANELS, "Строка состояния", "Встроенные стили",
                "Готовые варианты оформления строки состояния", "preset", "dezz.status.widget.PresetsActivity",
                "стили", "шаблоны", "профили строки состояния", "пресеты"));
        values.add(activity("status_smart_elements", Group.PANELS, "Строка состояния", "Индикаторы умного дома",
                "Устройства, подписи, цвета и порядок индикаторов", "smart_home", "dezz.status.widget.AutomationSettingsActivity",
                "кирпичики", "элементы", "home assistant", "sprut", "mqtt", "статус", "статусная строка", "Умный дом в строке состояния"));
        values.add(activity("panel_system_shade", Group.PANELS, "Шторка", "Системная шторка",
                "Вид шторки, жест открытия и быстрые действия", "panels", "dezz.status.widget.shade.SystemShadeSettingsActivity",
                "шторка", "уведомления", "ecarx", "яркость", "громкость", "медиа", "жест сверху", "компоновка", "шторка Natro"));
        values.add(activity("panel_floating_climate", Group.PANELS, "Окна", "Окно климат-контроля",
                "Кнопки и положение окна поверх приложений", "climate", "dezz.status.widget.ClimatePanelSettingsActivity",
                "климат", "оверлей", "плавающая", "кондиционер", "вентилятор", "сиденья", "руль", "резервирование", "Плавающая панель климата"));
        values.add(activity("panel_popup", Group.PANELS, "Окна", "Всплывающие панели",
                "Плитки, размер, положение и условия показа", "popup", "dezz.status.widget.PopupSettingsActivity",
                "оверлей", "popup", "плавающее окно", "плитки", "плавающие панели", "всплывающее окно"));

        values.add(activity("navigator_map", Group.NAVIGATION_MEDIA, "Навигатор", "Карта на центральном экране",
                "Слои и отображение основной карты Навигатора", "navigation", "dezz.status.widget.NavigatorWindowSettingsActivity",
                "яндекс карты", "основной экран", "слои карты", "масштаб", "оформление карты", "основная карта"));
        values.add(activity("navigator_window", Group.NAVIGATION_MEDIA, "Навигатор", "Окно Навигатора",
                "Размер, положение, кнопки и оформление окна", "popup", "dezz.status.widget.NavigatorWindowSettingsActivity",
                "навигатор", "яндекс навигатор", "оконный режим", "окно", "скругление", "углы", "фиксация", "зафиксировать", "ручка", "перетаскивание", "уголок", "прозрачный фон", "оконный режим навигатора"));
        values.add(activity("panel_navigation", Group.NAVIGATION_MEDIA, "Навигатор", "Виджет маршрута",
                "Манёвры, полосы движения и сетка на рабочем столе", "navigation", "dezz.status.widget.NavigationPanelSettingsActivity",
                "сетка навигации", "навигация сетка", "маршрут и избранное", "стрелки", "манёвр", "home", "Навигация на главном экране"));
        values.add(activity("navigation_routes", Group.NAVIGATION_MEDIA, "Навигатор", "Избранные маршруты",
                "Адреса и кнопки быстрого запуска", "routes", "dezz.status.widget.FavoriteRoutesSettingsActivity",
                "маршруты", "дом", "работа", "адрес", "любимые маршруты"));
        values.add(activity("music_player", Group.NAVIGATION_MEDIA, "Музыка", "Музыка и выбор плеера",
                "Общий плеер, автозапуск и возобновление музыки на обоих экранах", "media", "dezz.status.widget.MediaPanelSettingsActivity",
                "медиаплеер", "задержка play", "плеер по умолчанию", "продолжать музыку", "автовозобновление"));
        values.add(activity("navigation_media_panel", Group.NAVIGATION_MEDIA, "Музыка", "Виджет музыки",
                "Вид, положение и размеры музыкального блока на рабочем столе", "media", "dezz.status.widget.MediaPanelSettingsActivity",
                "медиаблок", "обложка", "название трека", "сетка", "медиаплеер"));

        values.add(activity("vehicle_control", Group.VEHICLE, "Управление", "Пульт автомобиля",
                "Климат, сиденья, стёкла и освещение", "vehicle", "dezz.status.widget.VehicleControlActivity",
                "автомобиль", "пульт", "monjaro", "климат", "сиденья", "обогрев", "вентиляция", "стёкла", "подсветка", "tesla"));
        values.add(activity("panel_drive_selector", Group.VEHICLE, "Управление", "Режимы вождения",
                "Порядок режимов и управление переключателем", "drive_mode", "dezz.status.widget.drivemode.ui.MainActivity",
                "режимы движения", "селектор", "monjaro selector", "эко", "спорт", "DM"));
        values.add(activity("media_buttons", Group.VEHICLE, "Управление", "Кнопки руля и консоли",
                "Короткое и долгое нажатие на руле и консоли", "automation", "dezz.status.widget.MediaButtonsSettingsActivity",
                "media", "mconfig", "руль", "кнопки", "музыка", "src", "dm", "нажатия", "назначение", "Физические кнопки", "физические кнопки"));
        values.add(activity("app_service_mode", Group.VEHICLE, "Перед поездкой в сервис", "Сервисный режим",
                "Какие приложения скрыть и как выйти по PIN-коду", "settings", "dezz.status.widget.servicemode.MainActivity",
                "сервис", "stealth", "скрыть приложения", "восстановить", "PIN"));

        values.add(activity("connector_phone", Group.PHONE, "iPhone", "Подключение iPhone и заряд",
                "Bluetooth, Helper, передача данных и предупреждения о заряде", "phone", "dezz.status.widget.PhoneConnectorSettingsActivity",
                "iphone", "айфон", "телефон", "bluetooth", "ancs", "уведомления", "сообщения", "sms", "присутствие", "анкс", "блютус", "сопряжение", "порог заряда", "уровень батареи", "низкий заряд", "привязка", "Подключение iPhone"));
        values.add(activity("automation_phone_notifications", Group.PHONE, "Уведомления", "Показ уведомлений",
                "Что получать, где показывать и когда отложить", "phone", "dezz.status.widget.PhoneNotificationAutomationSettingsActivity",
                "iphone", "ancs", "уведомления", "оверлей", "всплывающие", "шрифт", "время", "пассажир", "уведомления телефона", "камера 360", "парктроники", "заблокирован", "блокировка", "оверлеи"));
        values.add(activity("phone_live_activity", Group.PHONE, "Уведомления", "Ключ для Live Activity",
                "Настройка и удаление ключа APNs на магнитоле", "phone", "dezz.status.widget.LiveActivityApnsSettingsActivity",
                "apple", "p8", "push", "айфон", "динамический остров", "Live Activity на iPhone"));
        values.add(activity("app_transfer", Group.PHONE, "Файлы и обмен", "Обмен по Wi-Fi",
                "Передача файлов, буфер обмена и доступ с iPhone", "import", "dezz.status.widget.LanTransferActivity",
                "буфер", "clipboard", "iphone", "айфон", "модем", "hotspot", "wifi", "lan", "сервер", "файлы", "команды", "локальный сервер", "последние файлы", "wi-fi", "буфер обмена и файлы", "ipa", "apk", "Локальный обмен"));
        values.add(activity("file_manager", Group.PHONE, "Файлы и обмен", "Файлы и накопители",
                "Память магнитолы, USB, SD и Яндекс Диск", "apps", "dezz.status.widget.FileManagerActivity",
                "файлы", "папки", "диск", "яндекс диск", "usb", "sd", "загрузки", "копирование", "Файловый менеджер"));
        values.add(activity("iphone_renewal", Group.PHONE, "Срок действия приложений", "Продление приложений iPhone",
                "Продлить все приложения с подходящим профилем разработки через режим модема", "phone", "ru.natro.renewallab.Lab",
                "айфон", "продлить", "подпись", "срок действия", "профиль", "профили", "автообновление", "renewal", "mobileprovision", "wi-fi", "refresh all", "Natro Test", "расширения", "Автопродление на iPhone", "автопродление"));

        values.add(activity("connector_ha", Group.SMART_HOME, "Подключения", "Home Assistant",
                "Сервер, токен и выбор сущностей", "ha", "dezz.status.widget.HomeAssistantSettingsActivity",
                "ha", "entity", "сущности", "токен", "websocket", "умный дом", "подключение"));
        values.add(activity("connector_sprut", Group.SMART_HOME, "Подключения", "Sprut.hub",
                "Подключение, устройства и передача данных автомобиля", "sprut", "dezz.status.widget.SprutHubSettingsActivity",
                "spruthub", "хаб", "устройства", "характеристики", "спрутхаб", "спрут хаб", "спрут", "sprut hub", "умный дом", "данные автомобиля", "привязки", "формулы", "датчики"));
        values.add(activity("connector_mqtt", Group.SMART_HOME, "Подключения", "MQTT",
                "Подключение к брокеру, темы и состояние связи", "mqtt", "dezz.status.widget.MqttSettingsActivity",
                "broker", "брокер", "topic", "топик", "qos", "умный дом"));
        values.add(activity("automation_visual", Group.SMART_HOME, "Автоматизация", "Сценарии",
                "События, условия и последовательность действий", "scenario", "dezz.status.widget.ScenarioSettingsActivity",
                "правила", "триггер", "условие", "действие", "визуальные сценарии", "автоматизация"));
        values.add(activity("automation_intent", Group.SMART_HOME, "Автоматизация", "Команды Sprut.hub из Android",
                "Какое действие Sprut.hub выполнить при получении Android Intent", "intent", "dezz.status.widget.IntentScenarioSettingsActivity",
                "руль", "broadcast", "android intent", "команда", "внешние кнопки и intent", "команды с кнопок", "автоматизация", "Внешние команды"));

        values.add(action("settings_appearance", Group.APP, "Приложение", "Тема и размер текста",
                "Оформление меню настроек Natro", "layout", ACTION_APPEARANCE,
                "шрифт", "тема", "mconfig", "крупный текст", "светлая", "тёмная", "день", "ночь", "Оформление настроек"));
        values.add(action("app_permissions", Group.APP, "Приложение", "Разрешения Natro",
                "Доступ к уведомлениям, геолокации и другим функциям", "permissions", ACTION_PERMISSIONS,
                "разрешения", "notification listener", "usage access", "accessibility", "доступы приложения", "оверлей", "статистика", "спецвозможности"));
        values.add(activity("app_update", Group.APP, "Приложение", "Обновления приложений",
                "Проверка и установка доступных версий", "import", "dezz.status.widget.UpdateActivity",
                "обновить", "github", "версия", "apk", "навигатор", "музыка", "обновить Natro"));
        values.add(activity("app_about", Group.APP, "Приложение", "О Natro",
                "Версия, авторы, компоненты и лицензии", "about", "dezz.status.widget.AboutActivity",
                "версия", "о приложении", "исходники", "авторы", "лицензии"));
        values.add(activity("status_presets", Group.APP, "Профили", "Мои профили Natro",
                "Сохранение и применение собственных профилей настроек", "preset", "dezz.status.widget.PresetsActivity",
                "пресеты", "профили", "пользовательские"));
        values.add(activity("full_backup", Group.APP, "Резервные копии", "Полная копия и восстановление",
                "Ежедневные копии в Helper, ручной архив, проверка, восстановление и откат", "export", "dezz.status.widget.FullBackupActivity",
                "backup", "резервная копия", "пароли", "восстановить", "архив", "полная личная копия", "helper", "iphone", "ежедневные копии", "пароль", "бэкап", "Полная резервная копия"));
        values.add(action("app_export", Group.APP, "Файлы JSON", "Экспорт настроек в JSON",
                "Сохранить переносимые параметры без паролей и локальных данных", "export", ACTION_EXPORT,
                "backup", "резервная копия", "json", "экспорт старого json", "неполная копия", "Экспорт в JSON"));
        values.add(action("app_import", Group.APP, "Файлы JSON", "Замена настроек из JSON",
                "Проверить изменения и применить параметры из файла без замены секретов и привязок", "import", ACTION_IMPORT,
                "restore", "восстановление", "json", "импорт старого json", "неполная копия", "Импорт из JSON"));
        values.add(activity("app_diagnostics", Group.APP, "Обслуживание", "Диагностика и журналы",
                "Ошибки, события и запись действий", "diagnostics", "dezz.status.widget.DiagnosticsActivity",
                "отладка", "журнал", "лог", "ошибка", "падение", "красный", "предупреждение", "руль", "keycode", "оверлей", "запись", "json", "txt", "регистратор действий", "логи", "дамп", "подключения", "соединения"));
        values.add(activity("app_adb", Group.APP, "Инструменты", "Терминал ADB",
                "Команды, права и параметры разработчика", "diagnostics", "dezz.status.widget.AdbSettingsActivity",
                "adb", "адб", "usb", "терминал", "команды", "mconfig", "мконфиг", "разработчик", "gps", "mock_location", "постоянный adb", "проверка установки", "специальные возможности"));
        values.add(activity("hud_lca_patch", Group.APP, "Инструменты", "Системный патч HUD/LCA",
                "Проверка совместимости и восстановление оригинала", "hud", "dezz.status.widget.HudLcaPatchActivity",
                "hud", "lca", "машинка", "патч", "simple", "ar", "штатный hud", "системный патч"));
        values.add(action("app_reset", Group.APP, "Сброс", "Сбросить все настройки",
                "Вернуть исходные значения Natro после подтверждения", "reset", ACTION_RESET,
                "удалить", "очистить", "по умолчанию"));

        DESTINATIONS = Collections.unmodifiableList(values);
        // Enter from the owning form or global search, without duplicating the top-level list.
        values = new ArrayList<>();
        values.add(activity("phone_app_icons", Group.PHONE, "Уведомления", "Значки приложений iPhone",
                "Значки для уведомлений от конкретных приложений", "phone", "dezz.status.widget.PhoneAppIconsActivity",
                "иконки", "значки", "png", "jpeg", "iphone", "уведомления", "Иконки приложений телефона"));
        values.add(activity("shade_editor", Group.PANELS, "Системная шторка", "Редактор шторки",
                "Расположение и оформление блоков системной шторки", "panels",
                "dezz.status.widget.shade.SystemShadeEditorActivity", "раскладка", "яркость", "элементы шторки"));
        CONTEXTUAL = Collections.unmodifiableList(values);
    }

    private SettingsDestinationCatalog() {}

    @NonNull
    private static Destination activity(@NonNull String id, @NonNull Group group,
                                        @NonNull String section, @NonNull String title, @NonNull String subtitle,
                                        @NonNull String icon, @NonNull String className,
                                        @NonNull String... keywords) {
        return new Destination(id, group, section, title, subtitle, icon, className, null, keywords);
    }

    @NonNull
    private static Destination action(@NonNull String id, @NonNull Group group,
                                      @NonNull String section, @NonNull String title, @NonNull String subtitle,
                                      @NonNull String icon, @NonNull String action,
                                      @NonNull String... keywords) {
        return new Destination(id, group, section, title, subtitle, icon, null, action, keywords);
    }

    @NonNull
    public static List<Destination> all() {
        return DESTINATIONS;
    }

    @NonNull
    public static List<Destination> contextual() {
        return CONTEXTUAL;
    }

    @NonNull
    public static List<Destination> forGroup(@NonNull Group group) {
        List<Destination> matches = new ArrayList<>();
        for (Destination value : DESTINATIONS) if (value.group == group) matches.add(value);
        return Collections.unmodifiableList(matches);
    }

    @NonNull
    public static List<Destination> search(@Nullable String query) {
        String normalized = normalize(query);
        if (normalized.isEmpty()) {
            return query == null || query.trim().isEmpty() ? DESTINATIONS : Collections.emptyList();
        }
        String[] words = normalized.split(" ");
        List<Destination> matches = new ArrayList<>();
        for (Destination item : DESTINATIONS) {
            if (item.score(normalized, words) >= 0) matches.add(item);
        }
        for (Destination item : CONTEXTUAL) {
            if (item.score(normalized, words) >= 0 && !item.searchGroup.equals(normalized)) {
                matches.add(item);
            }
        }
        matches.sort(Comparator.comparingInt(item -> item.score(normalized, words)));
        return Collections.unmodifiableList(matches);
    }

    @Nullable
    public static Destination byId(@Nullable String id) {
        if (id == null) return null;
        for (Destination value : DESTINATIONS) if (value.id.equals(id)) return value;
        for (Destination value : CONTEXTUAL) if (value.id.equals(id)) return value;
        return null;
    }

    @Nullable
    public static Destination forActivity(@Nullable String className) {
        if (className == null) return null;
        for (Destination item : DESTINATIONS) {
            if (item.variant().isEmpty() && className.equals(item.activityClassName)) return item;
        }
        for (Destination item : CONTEXTUAL) {
            if (item.variant().isEmpty() && className.equals(item.activityClassName)) return item;
        }
        return null;
    }

    @NonNull
    public static Set<String> activityClassNames() {
        Set<String> values = new LinkedHashSet<>();
        for (Destination value : DESTINATIONS) {
            if (value.activityClassName != null) values.add(value.activityClassName);
        }
        return Collections.unmodifiableSet(values);
    }

    static boolean containsAll(String value, String[] words) {
        for (String word : words) if (!value.contains(word)) return false;
        return true;
    }

    @NonNull
    static String normalize(@Nullable String value) {
        if (value == null) return "";
        return SEPARATORS.matcher(value.toLowerCase(Locale.ROOT).replace('ё', 'е'))
                .replaceAll(" ").trim();
    }
}
