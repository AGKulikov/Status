# Natro

## [Natro и Навигатор 4.0.8](https://github.com/AGKulikov/Status/releases/tag/natro-v4.0.8) · стабильный выпуск

На стоянке обновите оба приложения поверх 4.0.7 с сохранением данных. Helper 76.3 и Музыку обновлять не нужно.

После закрытия штатной камеры Natro повторяет прерванную проверку дисплея приборки. Основная подсказка передаётся до отрисовки карт. Изменены размещение знаков на приборке и HUD, скрытие строки над главным экраном, восстановление соединения с iPhone, ожидание Wi-Fi для Музыки и проверка сети SprutHub.

[В журнале KX11 после установки](docs/diagnostics/drive-408-2026-12-22/README_RU.md) подтверждены отрисовка окна приборки и восстановление ANCS. Сохраняются паузы подсказок при потере привязки к маршруту. Запуск с камерой до первой команды ещё предстоит проверить. На стенде при некоторых положениях карты табличка временно пропадает или меняет сторону.

[Сборка и проверка канала](docs/releases/4.0.8/README_RU.md) · [разбор исправлений](docs/tasks/408-fixes.md) · [проверка публикации](https://github.com/AGKulikov/Status/actions/runs/51009873134)

## [Natro и Навигатор 4.0.7](https://github.com/AGKulikov/Status/releases/tag/natro-v4.0.7) · предыдущий выпуск

На стоянке обновите оба приложения поверх 4.0.6 с сохранением данных. Helper 76.3 и музыку обновлять не требуется.

На приборке и HUD у поворота могли оставаться одни полосы, хотя для таблички с расстоянием хватало места. Исправлена проверка реальных габаритов на карте и повторная оценка места на остановке. Проверка разворота с полосами в автомобиле остаётся открытой.

**Известная проблема.** Если штатная камера прервала первую проверку дисплея во время загрузки, приборка Natro может не появиться после закрытия камеры. [Диагностика 4.0.7 и воспроизведение](docs/diagnostics/drive-407-2026-12-22/README_RU.md).

[Рабочая ветка](https://github.com/AGKulikov/Status/tree/work/natro-407-turns-20261222) · [проверки выпуска и канала](docs/releases/4.0.7/README_RU.md) · [разбор поездки](docs/tasks/2026-12-22-turn-placement.md) · [стенд HUD 95/60](docs/diagnostics/turn-407-2026-12-22/README_RU.md)

## [Natro и Навигатор 4.0.6](https://github.com/AGKulikov/Status/releases/tag/natro-v4.0.6)

Обновите на стоянке оба приложения с сохранением данных. Уже установленную вручную пару 4.0.6 переустанавливать не нужно. Helper 76.3 не менялся. [Проверка публикации](https://github.com/AGKulikov/Status/actions/runs/50869374529).

[Комплект и проверка](docs/releases/4.0.6/README_RU.md) · [ветка 4.0.6](https://github.com/AGKulikov/Status/tree/work/natro-406-fixes-20261221) · [исходники f7280c28ef](https://github.com/AGKulikov/Status/commit/f7280c28ef1e2b308d583aece71e960237f5e6a6) · [сборка 50861578359](https://github.com/AGKulikov/Status/actions/runs/50861578359).

По журналам 4.0.5 доработаны запуск приборки, восстановление ANCS, передача каталога Helper, подсказки манёвров и ожидание Wi-Fi. Подписаны и проверены оба APK. Пройдены 3 436 тестов Android и 790 тестов Python. [Проверка на автомобиле](docs/tasks/406-fixes.md) остаётся открытой.

## [Natro и Навигатор 4.0.5](https://github.com/AGKulikov/Status/releases/tag/natro-v4.0.5)

21 декабря 2026 года. Предыдущая стабильная пара для обновления с 4.0.3 и 4.0.4. Helper 76.3 для SideStore устанавливается отдельно.

Приборка повторно проверяет временно занятый экран. Natro и Helper получили дополнительные возможности восстановления ANCS. Изменены размещение подсказки полос на HUD и проверка Wi-Fi перед запуском Музыки. На стенде в четырёх из двенадцати положений подсказка по-прежнему скрыта. Приёмка на KX11 и iPhone открыта.

[Установка и проверка канала](docs/releases/4.0.5/README_RU.md) · [исходники APK](https://github.com/AGKulikov/Status/commit/a673875052d1adc4d9c690f41d6e40f563cf6fcb) · [рабочая ветка](https://github.com/AGKulikov/Status/tree/work/natro-405-fixes-20261221) · [сценарии проверки](docs/tasks/405-fixes.md)

[Поездка 21 декабря](docs/diagnostics/drive-403-2026-12-21/README_RU.md) · [ручная сборка 4.0.4](docs/releases/4.0.4/README_RU.md) · [предыдущий стабильный выпуск 4.0.3](docs/releases/4.0.3/README_RU.md)

## [Версия 4.0.2](https://github.com/AGKulikov/Status/releases/tag/natro-v4.0.2)

Обновите обе программы поверх 4.0.1. В выпуске изменены скрытие верхних строк при запуске карты, сохранение оформления рабочего стола, запуск приборки, восстановление ANCS, подсказки на HUD и работа после возврата Wi-Fi. Helper 76 и Музыка остаются прежними. [Что изменилось](docs/releases/4.0.2/release-notes.md) · [Проверка подписей и канала](docs/releases/4.0.2/README_RU.md) · [Исходники сборки](https://github.com/AGKulikov/Status/tree/release/natro-4.0.2) · [Ветка сопровождения](https://github.com/AGKulikov/Status/tree/work/natro-402-publication). Приёмка KX11 остаётся открытой.

**Повторная проверка 20 декабря.** После повторной регистрации Helper ANCS автоматически подключился на холодном старте, а приборка осталась заблокирована. [HUD, многосоставные указатели, соединения и воспроизведение на стенде](docs/diagnostics/drive-402-2026-12-20/README_RU.md).

**Проверка на KX11 от 20 декабря.** На 4.0.2 зафиксированы отказ проверки прежней привязки Helper, блокировка холодного запуска приборки и ошибка подключения «Файлов» при работающем обмене в Safari. [Разбор и воспроизведение](docs/diagnostics/field-402-2026-12-20/README_RU.md).

## Версия 4.0.1

[Исходная ветка сборки 4.0.1](https://github.com/AGKulikov/Status/tree/release/natro-4.0.1) объединяет новое [меню](docs/settings/SETTINGS_RU.md) с копиями через Helper и сервисным режимом из 4.0.0. В разделе «Центральный экран → Рабочий стол водителя» появился переключатель «Скрывать строку состояния только на главном экране». По умолчанию выключен. Для работы поверх рабочего стола требуется обновить также оконный Навигатор. Helper 76 без изменений. [Проверки и ограничения](docs/releases/4.0.1/README_RU.md). [Проверка стабильного канала](docs/releases/4.0.1/CHANNEL_RU.md) · [ветка сопровождения](https://github.com/AGKulikov/Status/tree/work/natro-401-publication). [Проверка пары](https://github.com/AGKulikov/Status/tree/work/natro-401-pair-review) содержит результаты [сборки 50357967528](https://github.com/AGKulikov/Status/actions/runs/50357967528) и [сравнение углов карты HUD](docs/diagnostics/hud-tilt-2026-12-18/README_RU.md).

## Настройки Natro · просмотр без установки

В [рабочей ветке](https://github.com/AGKulikov/Status/tree/work/natro-unified-settings) у настроек 10 разделов, 58 основных пунктов, 2 связанных редактора и 5 вложенных экранов. Центральный экран и пассажир разделены. Поиск учитывает режим общей формы. Кнопка «Назад» закреплена слева вверху. [Дерево настроек](docs/settings/SETTINGS_RU.md) обновляется из исходников при сборке. [Результаты ревизии](docs/tasks/2026-12-18-settings-forms.md) относятся к этой ветке.

Для просмотра без установки из корня проекта с Python 3 и JDK выполните

```sh
python3 tools/settings_preview/export.py /tmp/Natro-Settings.html
```

Откройте полученный HTML в браузере без сети. Значения демонстрационные, настройки магнитолы не меняются.

## Natro 4.0.0 и Helper 76 · подготовка обновления

В [общую ветку 4.0.0](https://github.com/AGKulikov/Status/tree/release/natro-4.0.0) вошли исправления приборки, HUD, ANCS и Музыки, автопродление, два сворачиваемых списка локального обмена и [совместные изменения резервного копирования и сервисного режима](docs/tasks/2026-12-18-combined-400.md).

- [Helper 76](ios/KX11-iPhone-ANCS-Helper-v76-personal/INSTALL_RU.txt) устанавливается отдельно с расширениями NatroFiles и Live Activity. После подключения по коду можно открыть память и USB через «Файлы», затем отдельно включить зашифрованные копии настроек. Для них нужны свой пароль, связь с магнитолой и возможность запуска Helper в iOS.
- При выборе самого Natro в сервисном режиме приостанавливаются обычные экраны, службы и обмен. PIN и запасной способ возврата сохраняются. Архив не меняет действующий журнал скрытия и выданные на месте права доступа.

[Состав обновления](docs/releases/4.0.0/README_RU.md) · [Подключение iPhone](docs/ADB_AND_IPHONE_TRANSFER_RU.md). Версию 4.0.0 распространяли для проверки. В стабильном канале за 3.9.9 следует 4.0.1.

## Автопродление iPhone

[feature/natro-iphone-renewal](https://github.com/AGKulikov/Status/tree/feature/natro-iphone-renewal) основана на 3.9.9. В «Телефон и обмен → Автопродление на iPhone» добавлен режим «Продлить все». Служба на магнитоле проверяет совместимые профили разработки одной команды Apple независимо от установщика. Для проверки без установки есть отдельная кнопка. Функция по умолчанию выключена. Совместимость с реальным iPhone и выдачу профилей ещё нужно подтвердить. Стабильный канал без изменений.

В режиме «Продлить все» Natro ждёт восстановления интернета с четырьмя ограниченными повторами. Если у расширения из списка iPhone отсутствует профиль, Natro пропускает это приложение вместе с его расширениями. Обрыв до начала передачи больше не блокирует следующее продление.

[Настройка и сборка](renewal/README.md) · [Как отбираются приложения и расширения](renewal/APPS_RU.md) · [Проверки и ограничения](docs/tasks/2026-12-18-natro-renewal.md)

## Подготовка 4.0.0

[Рабочая ветка исправлений](https://github.com/AGKulikov/Status/tree/work/natro-4.0.0-stability) и [результаты стенда](docs/tasks/2026-12-18-stability-400.md). Изменены запуск приборки, BLE, передача манёвра, компоновка HUD и автозапуск Музыки. Добавлена диагностика полосы. В Helper 75 сохранены исправления Helper 74. Проверки пакетов и поездки оцениваются отдельно.

## Предыдущая стабильная версия 3.9.9

[Natro и Навигатор 3.9.9](https://github.com/AGKulikov/Status/releases/tag/natro-v3.9.9) опубликованы в стабильном канале 18 декабря 2026 года в 16:35:31 МСК. [Проверки и ограничения](docs/releases/3.9.9/README_RU.md). Исходники сборки закреплены в `release/natro-3.9.9`. Отчёты и дальнейшая разработка доступны в `work/hud-layout-75`. На стоянке установите оба приложения поверх 3.9.8. Музыка 8 и Helper 73 остаются прежними.

В обновлении учтено совместное размещение знаков, полос и таймеров на двух экранах. Обычный светофор уступает место соответствующему живому сигналу после его появления на экране. Пустое обновление списка уведомлений iPhone больше не создаёт ложную ошибку показа. Индивидуальные настройки, в том числе 75/75, сохраняются.

Пройдены все 3 890 тестов, включая 3 155 тестов Android и 735 тестов Python. Ошибок и пропусков нет. Оба APK проверены для Android 9. Подтверждены прежний сертификат, подписи v2 и v3, выравнивание, неизменность разрешений и увеличение кодов на единицу. В Навигаторе относительно 3.9.8 изменились только AndroidManifest.xml и classes19.dex.

[В первой поездке с 3.9.9](docs/diagnostics/FIELD_3_9_9_2026_12_18_RU.md) после перезагрузки на KX11 осталась штатная приборка. ANCS заработал после перезапуска Helper. На HUD зафиксированы три паузы основной подсказки и потеря двух дополнительных знаков с последующим возвратом знака полос. Проверка одновременного показа камеры и двух таймеров, уведомлений и нижней кромки приборки при паузе музыки остаётся открытой.

## История выпуска 3.9.8

[Стабильный выпуск 3.9.8](https://github.com/AGKulikov/Status/releases/tag/natro-v3.9.8) опубликован 17.12.2026 в 21:00:02 МСК. Обновите оба приложения поверх 3.9.7.

Файлы из локального обмена видны в «Недавних» и в «Полученных с телефона». Изменены повторные проверки подключения Helper и состояния приборки, подтверждение манёвров и размещение знаков. Для HUD доступен профиль 95/60. Если уже выбраны размеры, откройте «Карта HUD» → «Положение», выберите 95/60 и сохраните.

Прошли все 3 873 теста, включая 3 154 теста Android и 719 тестов Python. Пропусков нет. Helper 73 для SideStore распространяется отдельно. Музыка 8 остаётся прежней. [Сборка Helper 73](https://github.com/AGKulikov/Status/actions/runs/50118069096) прошла проверку исполняемых файлов arm64 приложения и расширения. Архив проекта сверен с деревом исходников.

На KX11 ещё нужно проверить подключение без перезапуска Helper, светлую полосу при паузе, видимость карт и знаков на обоих экранах, задержки данных и открытие переданного APK. [Протоколы выпуска](docs/releases/3.9.8/README_RU.md).

## История выпуска 3.9.7

[Стабильный выпуск 3.9.7](https://github.com/AGKulikov/Status/releases/tag/natro-v3.9.7) опубликован 17.12.2026 в 18:50:24 МСК. Обновите оба приложения поверх 3.9.5. Музыка 8 и Helper 72 сохраняются.

На HUD рядом с расстоянием сохраняется стрелка текущего манёвра. Полосы показаны на карте, а размер «м» и «км» в основной строке составляет 70 % от размера цифр. При отсутствующей стрелке Natro не подставляет старую. Для новых настроек масштаб поворота и полос равен 90 %, живых светофоров — 75 %. Чтобы изменить сохранённые размеры, откройте «Независимая карта HUD» → «Положение» → «Размер каждого слоя» и примените пару 90 / 75. В выпуск включены доработки восстановления ANCS, запуска приборки и музыки из [кандидата 3.9.6](docs/releases/3.9.6/README_RU.md).

Пройдены все проверки без ошибок и пропусков. Android — 3140, Python — 717, всего — 3857. [Протоколы](docs/releases/3.9.7/README_RU.md) · [Рабочая ветка](https://github.com/AGKulikov/Status/tree/feature/natro-bluetooth-error-diagnostics) · [Исходники f10cfd8cfb](https://github.com/AGKulikov/Status/tree/f10cfd8cfb0c1aac118ba7e0c70755934b6f9ac3) · [Сборка и тесты](https://github.com/AGKulikov/Status/actions/runs/50089219635) · [Публикация](https://github.com/AGKulikov/Status/actions/runs/50092554596).

[Сравнение размеров и поведения таблички](docs/diagnostics/hud-card-2026-12-17/README_RU.md) · [Проверка размещения знаков](docs/diagnostics/hud-placement-2026-12-17/README_RU.md). При двух таймерах на HUD в модели реже помещается дополнительная подсказка. Проверка на стекле остаётся открытой. В автомобиле остаётся проверить холодный запуск, видимость приборки, время до звука, получение уведомления с заблокированного iPhone, удержание основной подсказки и место знака у съезда. Время следующей попытки на стенде не определяет время подключения телефона.

## История выпуска 3.9.5

[Обновления Natro и Навигатора 3.9.5](https://github.com/AGKulikov/Status/releases/tag/natro-v3.9.5) опубликованы 16.12.2026 в 20:38:16 МСК. Установите оба APK поверх 3.9.4. Музыка 8 и Helper 72 не изменились.

У знака поворота без названия улицы убрана лишняя строка. Основная табличка показывает следующий манёвр без слова «затем». Расширен выбор положений знака, учитывается место перед близким поворотом. Уточнён возврат приборки после событий меню, восстановление ANCS после обновления, поведение при отказах DNS и медленном сохранении данных. Фактический показ, холодный запуск и время подключения на KX11 требуют полевой проверки.

Все проверки прошли без ошибок и пропусков (Android — 3113, Python — 708). [Проверки и обновление](docs/releases/3.9.5/README_RU.md) · [Рабочая ветка](https://github.com/AGKulikov/Status/tree/feature/natro-bluetooth-error-diagnostics) · [Исходники b72697c05e](https://github.com/AGKulikov/Status/tree/b72697c05e585736520bfa7ff63ae25239181c50) · [Сборка и тесты](https://github.com/AGKulikov/Status/actions/runs/49857128450) · [Публикация](https://github.com/AGKulikov/Status/actions/runs/49861006631)

[Проверка в автомобиле 17 декабря](docs/diagnostics/FIELD_3_9_5_2026_12_17_RU.md). После обновления в этой поездке ANCS не восстановился, зафиксированы паузы подсказок HUD. [Подготовка 3.9.6](docs/tasks/2026-12-17-field-396.md).

## История выпуска 3.9.4

[Обновления Natro и Навигатора 3.9.4](https://github.com/AGKulikov/Status/releases/tag/natro-v3.9.4) опубликованы 16 декабря 2026 года. [Проверки пары](docs/releases/3.9.4/README_RU.md) · [Вечерняя проверка на KX11](docs/diagnostics/FIELD_3_9_4_2026_12_16_RU.md).

## История выпуска 3.9.3

[Обновления Natro и Навигатора 3.9.3](https://github.com/AGKulikov/Status/releases/tag/natro-v3.9.3) опубликованы 15 декабря 2026 года. [Проверки пары](docs/releases/3.9.3/README_RU.md) · [Наблюдения на KX11](docs/diagnostics/FIELD_3_9_3_2026_12_16_RU.md).

## История выпуска 3.9.2

Оба APK опубликованы 15.12.2026 в 09:19:23 МСК. Прошли 3066 тестов Android и 693 теста Python. Ошибок и пропусков в итоговом прогоне нет. Установите оба поверх 3.9.1. Музыка 8 не изменилась. Для iPhone подготовлен отдельный Helper 72.

[Выпуск](https://github.com/AGKulikov/Status/releases/tag/natro-v3.9.2) · [Исходники 61bda99abb](https://github.com/AGKulikov/Status/tree/61bda99abbdf97018c879320f6a42af446e18043) · [Тесты](https://github.com/AGKulikov/Status/actions/runs/49475884810) · [Публикация](https://github.com/AGKulikov/Status/actions/runs/49477882456) · [Проверка после публикации](https://github.com/AGKulikov/Status/actions/runs/49478345626)

[Рабочая ветка](https://github.com/AGKulikov/Status/tree/feature/natro-bluetooth-error-diagnostics) · [Что изменилось и что проверить](docs/releases/3.9.2/README_RU.md) · [Наблюдения 3.9.1](docs/diagnostics/FIELD_3_9_1_2026_12_15_RU.md)

[Исходники Helper 72](https://github.com/AGKulikov/Status/tree/2acb87501a5d627cbdca17c167a10c0d7ed65188/ios/KX11-iPhone-ANCS-Helper-v72-personal) · [Проверка Apple SDK](https://github.com/AGKulikov/Status/actions/runs/49474559072)

Вручную подтвердить замену Helper только на том же iPhone. Проверить защищённое чтение, пробуждение приборки, видимость манёвра, переход между сетями SprutHub и длительность фоновых записей. FIELD остаётся открытым.

## История изменений 3.9.1

Оба обновления опубликованы 14.12.2026 в 19:35:22 МСК. Установите их поверх 3.9.0. Музыка 8 и Helper 71 не изменились.

[Обновление](https://github.com/AGKulikov/Status/releases/tag/natro-v3.9.1) · [Исходники 6a768da31a](https://github.com/AGKulikov/Status/tree/6a768da31ab77921e17f7a134fe71e82c0cc384c) · [Сборка и тесты](https://github.com/AGKulikov/Status/actions/runs/49333175369) · [Публикация](https://github.com/AGKulikov/Status/actions/runs/49336177335)

[Рабочая ветка](https://github.com/AGKulikov/Status/tree/feature/natro-bluetooth-error-diagnostics)

[Исходники](https://github.com/AGKulikov/Status/tree/release/natro-3.9.1) · [Изменения и проверка в автомобиле](docs/releases/3.9.1/README_RU.md) · [Диагностика и границы](docs/tasks/2026-12-14-fixes-391.md)

В карточке манёвра HUD и приборки поля по периметру и зазор между строками задаются независимо. Доработаны повторный вывод приборки при позднем запуске, размещение знака на карте, ожидание iPhone Helper, восстановление сети и диагностика пауз плеера.

Предыдущая версия [3.9.0](https://github.com/AGKulikov/Status/releases/tag/natro-v3.9.0) опубликована 13.12.2026. [Журнал публикации](https://github.com/AGKulikov/Status/actions/runs/49123061257). Ниже сохранена история.

## История изменений 3.9.0

[Задача 3.9.0](docs/tasks/2026-12-13-fixes-390.md) — выбор манёвра и размещение знаков, восстановление ANCS и диагностика 133, смена сети SprutHub и проверка очереди Музыки.


## История изменений 3.8.9

[Обновление Natro и Навигатора](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.9) опубликовано 13.12.2026 в 13:24:00 МСК. Установите оба приложения поверх 3.8.8. Музыка 8 и iPhone Helper 71 без изменений. [Рабочая ветка](https://github.com/AGKulikov/Status/tree/feature/natro-bluetooth-error-diagnostics) · [Исходники выпуска](https://github.com/AGKulikov/Status/tree/c3c399837097679a16df5ac803ab9c52dad4105d) · [Проверки комплекта](docs/releases/3.8.9/README_RU.md).

На обоих экранах знак текущего поворота может оставаться на карте при смене полос и подписи до готовности следующего изображения. На узком HUD добавлен выбор удлинённой ножки, если это помогает разместить знак. Основная карточка остаётся видимой. Natro проверяет ожидание ответа от сохранённого iPhone после обновления через три секунды вместо восьми. Расширены диагностические записи при долгом ожидании Bluetooth и ошибке дескриптора.

[Проверка 3.8.9 на KX11](docs/diagnostics/FIELD_3_8_9_2026_12_13_RU.md) показала, что ANCS не восстановился при повторных ошибках 133. Системные данные удалось получить. На HUD основная карточка передавалась, но дважды вернулся прежний манёвр. У дополнительного знака на карте остались прерывания.

## Предыдущий выпуск — 3.8.8

[Обновление Natro и Навигатора](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.8) опубликовано 13.12.2026 в 11:32:27 МСК. Установите оба приложения поверх 3.8.7. Музыка 8 и iPhone Helper 71 без изменений. [Рабочая ветка](https://github.com/AGKulikov/Status/tree/feature/natro-bluetooth-error-diagnostics) · [Исходники выпуска](https://github.com/AGKulikov/Status/tree/baee50eb45487e228616c17f0df22436c23103df) · [Проверки комплекта](docs/releases/3.8.8/README_RU.md).

На HUD и приборке строка «затем» появляется только для подтверждённого следующего манёвра. Основная карточка остаётся на экране. За 800 м до поворота начинается поиск места для дополнительного знака. В Natro при однозначном отказе 162 до начала ответа очередь ANCS продолжается без сброса исправной связи. Диагностика Bluetooth учитывает последнее рабочее локальное подключение ADB.

[Поездка с 3.8.8](docs/diagnostics/FIELD_3_8_8_2026_12_13_RU.md) подтвердила передачу основной карточки на отрисовку HUD и нового уведомления на показ после обновления. Остаётся проверить краткие пропуски готовности знака на карте, доставку после отказа 162 и системные данные при разрыве.

Natro — приложение для Geely Monjaro KX11 / ECARX Android9: основной экран, HUD,
приборка, навигация, медиа, уведомления и умный дом. Пакет `ru.natro.statuswidget`.

## Предыдущий выпуск — 3.8.7

[Обновление Natro и Навигатора](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.7) опубликовано 13.12.2026 в 08:53:15 МСК. Установите оба приложения поверх 3.8.6. Музыка 8 и iPhone Helper 71 без изменений. [Рабочая ветка](https://github.com/AGKulikov/Status/tree/feature/natro-bluetooth-error-diagnostics) · [Исходники выпуска](https://github.com/AGKulikov/Status/tree/6fa420cbd3bcbb4d46208fc276552b827d24bd42) · [Проверки комплекта](docs/releases/3.8.7/README_RU.md).

На HUD и приборке основная подсказка остаётся видимой. За 800 м до манёвра начинается поиск места для дополнительного знака на каждой карте. Графику создаёт фабрика Яндекса из данных маршрута без захвата экрана. В Natro изменены повторы подключения iPhone после обновления и добавлена диагностика ошибок Bluetooth.

На модельном маршруте 15 км основной манёвр сохранялся на обоих экранах. Установку, подсказки в движении, подключение iPhone и первое уведомление до перезагрузки ещё предстоит проверить на KX11.

## Диагностика ошибок Bluetooth

Ветка [feature/natro-bluetooth-error-diagnostics](https://github.com/AGKulikov/Status/tree/feature/natro-bluetooth-error-diagnostics) основана на `fix/ancs-package-update-133`. В журнал подключения телефона добавлен `ancs-bt-error` с кодом, этапом и временем сбоя. При включённой подробной записи и доступном сохранённом локальном ADB в диагностическом ZIP можно сопоставить ошибку соединения с `ancs-stack`. Полнота системных сведений зависит от прошивки. [Как читать результаты и что проверить на KX11](docs/tasks/2026-12-12-bluetooth-error-diagnostics.md). Логика переподключения исходной ветки сохранена. Это изменения в исходниках, в выпущенной 3.8.6 их нет.

## Разработка ANCS после обновления

[Приложения Bluetooth и тесты DiPlay](docs/diagnostics/phone-profiles-2026-12-12/third-party/README.md). Стороннее отключение музыки с сохранением HFP проверено владельцем другой KX11. В Natro эта функция не добавлялась.

[Офлайн-проверка управления Bluetooth на KX11](docs/diagnostics/phone-profiles-2026-12-12/offline/README.md). В прошивке есть отказ для телефона по профилям. При новом подключении штатный сервис может снять запрет. В приложение управление ещё не добавлено.

[Сопряжение и права ADB на KX11](docs/diagnostics/phone-profiles-2026-12-12/pairing.md). В журнале HUD подтверждена проверка root из Natro. Возможность подтверждать системную пару на магнитоле через отдельный процесс пока не испытана.

[Громкая связь и музыка на KX11](docs/diagnostics/phone-profiles-2026-12-12/README.md). В Natro есть общий запрос подключения. Штатные команды по профилям и ограничения отклонения входящих проверены офлайн. Управление из Natro на машине ещё не проверено.

[Переход на новый iPhone](docs/diagnostics/iphone-switch-2026-12-12/README.md). При смене телефона выбор и сохранённая привязка могут расходиться. В журналах по обе стороны смены выбранного адреса встречается 133. Сценарий замены и повторной настройки ещё требует доработки.

[Проверка привязки iPhone](docs/diagnostics/enrollment-2026-12-12/README.md) показала ошибки выбора при задержке службы и повторной проверки после прерванной настройки. В журналах после обновления сохранённая привязка читалась. Автоматический сброс пары по одному коду 133 не обоснован.

[Аудит BLE и проверки на Android 9](docs/diagnostics/ble-2026-12-12/README.md) выявили преждевременное закрытие при поздней регистрации и сброс нового сеанса запоздалым ответом Helper. Эти дефекты остаются открытыми. Рабочая ветка и опубликованная 3.8.6 различаются.

В [рабочей ветке fix/ancs-package-update-133](https://github.com/AGKulikov/Status/tree/fix/ancs-package-update-133) после второго и третьего долгих ответов 133 поиск сохранённого iPhone ограничен восемью секундами. Это изменение действует только после подтверждённой замены Natro. Также 133 до соединения больше не служит основанием для очистки кэша сервисов. На стенде доля успешных подключений выросла, но увеличилось и число ответов 133. Проверка на KX11 открыта. [Условия, результаты и проверка на машине](docs/tasks/2026-12-12-ancs-update-133.md).

## История диагностики

После проверки поездки 3.8.3 исправлена привязка подсказки к сегменту активного маршрута. Результаты тестов и выпуска собраны в [протоколе 3.8.4](docs/releases/3.8.4/README_RU.md). [Полевые интервалы на 3.8.3](docs/diagnostics/FIELD_3_8_3_2026_12_11_RU.md).

Проверка 3.8.1 в автомобиле выявила пропуски таблички HUD и отказ ANCS после обновления. [Полевой отчёт](docs/diagnostics/FIELD_3_8_1_2026_12_10_RU.md).

В поездке с 3.8.4 подтверждены пропуск таблички на HUD при видимой штатной подсказке и повторный отказ подключения ANCS после обновления. [Полевой разбор](docs/diagnostics/FIELD_3_8_4_2026_12_11_RU.md).

## Предыдущий выпуск — 3.8.6

[Обновление Natro и Навигатора](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.6) опубликовано 12.12.2026 в 06:04:42 МСК. Установите оба приложения поверх 3.8.5. Ветка выпуска — [release/natro-3.8.6](https://github.com/AGKulikov/Status/tree/release/natro-3.8.6).

Для табличек HUD и приборки Навигатор использует манёвр и дистанцию NaviKit и штатные команды текущего маршрута. Чтение кадра исключено. Если подходящая команда ещё не поступила или привязка неоднозначна, табличка может отсутствовать. Для ANCS после двух долгих ошибок 133 добавлена одна попытка без повторных вызовов подключения до ответа Android или истечения 32 секунд.

Оба APK повторно скачаны и проверены. На KX11 остаётся проверить переходы подсказки и получение нового уведомления после обновления без перезагрузки. [Проверки и ограничения](docs/tasks/2026-12-12-guidance-ancs-386.md) · [Протокол выпуска](docs/releases/3.8.6/README_RU.md).

## Предыдущий выпуск — 3.8.5

На стенде выявлены пропуск подсказки при малом смещении и ошибка дистанции при двух похожих поворотах. Результаты экспериментов и данные о восстановлении ANCS собраны в [повторном разборе от 12 декабря](docs/diagnostics/AUDIT_3_8_5_2026_12_12_RU.md).

Natro и Навигатор 3.8.5 опубликованы 11.12.2026 в 19:00:14 МСК. Обновление исправляет обработку таблички у верхнего края карты и повторные попытки подключения ANCS после GATT 133. Оба APK независимо скачаны и проверены. Поездка с проверкой обеих подсказок и уведомления с iPhone остаётся открытой. [Скачать комплект](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.5) · [Протокол выпуска](docs/releases/3.8.5/README_RU.md).

## Предыдущий выпуск — 3.8.4

Natro и Навигатор 3.8.4 опубликованы 11.12.2026 в 09:00:05 МСК. Мост определяет точку подсказки по сегменту активного маршрута, в том числе если разные маршруты пересекаются. В журнале теперь видна свежесть команды каждой штатной таблички. Проверка непрерывности на HUD и приборке в реальной поездке остаётся открытой. [Скачать комплект](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.4) · [Протокол выпуска](docs/releases/3.8.4/README_RU.md).

## Предыдущий выпуск — 3.8.3

Natro и Навигатор 3.8.3 опубликованы 11.12.2026 в 07:02:07 по Москве. Исправлено пропадание таблички, когда краевые позиции исчерпывали лимит до чтения карты. В тестах обе исходные сцены распознаны правильно. Для проверки на автомобиле нужны переходы подсказки на HUD и приборке. [Скачать комплект](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.3) · [Проверки выпуска](docs/releases/3.8.3/README_RU.md).

## Предыдущий выпуск — 3.8.2

Комплект 3.8.2 для установки поверх 3.8.1 опубликован 10.12.2026 в 19:26:55 по Москве. Включены изменения восстановления ANCS после серии ошибок 133 и получения подсказки при переходе между видами таблички. [Скачать комплект](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.2) · [Проверки релиза](docs/releases/3.8.2/README_RU.md).

На автомобиле остаётся проверить получение нового уведомления после обновления без перезагрузки магнитолы, а также видимость и правильность стрелки при смене формы таблички на HUD и приборке.

## Предыдущий выпуск — 3.8.1

**Natro3.8.1 и Navigator30.3.0 Natro3.8.1**, опубликованы10.12.2026 в18:35:34МСК.
[Скачать пару](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.1) ·
[Точные исходники](https://github.com/AGKulikov/Status/tree/317ec1db814dc778b7908f86b401747c52ee70fe) ·
[Протокол](docs/releases/3.8.1/README_RU.md) ·
[Closeout](docs/tasks/2026-12-10-release-closeout-381.md).

Исправлен воспроизведённый отказ подтверждения штатной таблички при смене её
размера/положения в уже захваченном кадре. Проверки полного изображения,
источника/манёвра/свежести сохраняются; старые знак и метры не удерживаются.
Журнал объединяет три вида повторных служебных записей, сохраняя количество,
время и отдельные причинные события; уточнены причины отказа изображения.
Обновите оба приложения поверх существующих, без удаления данных. Direct Android
installer, настройки, ANCS/радио/DNS и Music8/Helper71/HUD Speed Bridge прежние.

Runtime `317ec1db814dc778b7908f86b401747c52ee70fe`, tree
`88214ad126936e8cfe85d878d851236f292be504`.
[Полный CI48486058783](https://github.com/AGKulikov/Status/actions/runs/48486058783)
и independent recount:2894Android/540XML+618Python,0failures/errors/skips.
[Подписанная пара](docs/releases/3.8.1/independent-apk-verification.json) и actual
native API/IPC PASS. [Publisher48581683163](https://github.com/AGKulikov/Status/actions/runs/48581683163)
SUCCESS, stable/latest release476897914. **SOURCE/TEST/APK/PUBLISH PASS.**
[Независимый публичный readback](docs/releases/3.8.1/independent-public-channel-verification.json)
подтвердил обе APK и выбор381 обновлятором из55 Natro/27 Navigator manifests;
[source inventory](docs/releases/3.8.1/source-publication-verification.json)
сверил все5610 файлов с frozen source, без расхождений.

Физическая непрерывность обеих карточек, маленькая/большая формы,30мин,
плавность карты/coldstart, update безreboot/новое уведомление/Bluetooth и
fullrestore/powerloss ещё требуют KX11. Отрицательный FIELD380 сохранён;
программное исправление не доказывает причину всех прежних пропаданий.
Runtime tag/source archive/APK остаются frozen; docs closeout их не меняет.

## Предыдущий выпуск —3.8.0

**3.8.0 от09.12.2026**, Natro и Navigator30.3.0 Natro3.8.0.
[Скачать пару](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.0) ·
[Точные исходники](https://github.com/AGKulikov/Status/tree/b7774037f10cc88e5476e34bf977105d23b1beef) ·
[Протокол](docs/releases/3.8.0/README_RU.md).

Исправлена воспроизведённая road-only гонка между запросом GPU-кадра и callback:
свежая изменённая табличка проверяется при прежних route/source/identity/geometry/
freshness/ABA/budget guards. Добавлены точные prebinding причины, native accent
и размер. ANCS сохраняет первые delivery/mirror отметки и ограниченную диагностику
этапов; Sprut/Music различают время восстановления и давность/процесс последней
queue записи. Эти поля не объявляют устранёнными native133/56с/DNS или старыйOFFLINE.
Backup явно поддерживает335…412→413. Direct Android installer, настройки,
живые карты, sole GATT/радио/retry, Music8/Helper71 прежние. Обновляются оба APK
поверх существующих приложений; удалять приложения/данные не требуется.

09.12.2026 опубликован stable/latest **Natro/Navigator3.8.0**, release475458176/tag
`natro-v3.8.0`, **19:07:46МСК**. Runtime `b7774037f10cc88e5476e34bf977105d23b1beef`,
tree `3231ba49b17e4f43330db122fbc8c6095c4b052e`. Полный CI48339822655:
**2888Android/538XML+605Python**,0failures/errors/skips; independent recount и3archives PASS.
Independent signedAPK/API28/stable signer/payload/native boundary/11DEX pair checks
и13classes/32actual native API declarations PASS. Publisher48344439877 SUCCESS,
14assets/13SUMS; independent anonymous APK/updater54Natro/26Navigator и source
5503files/636dirs/47exec/124412810blob bytes PASS до docs branch advance.
**SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.** Music8/Helper71/HUD Speed Bridge прежние.

[CI](https://github.com/AGKulikov/Status/actions/runs/48339822655),
[independent APK](docs/releases/3.8.0/independent-apk-verification.json),
[publication](docs/releases/3.8.0/publication-verification.json),
[anonymous updater/APK readback](docs/releases/3.8.0/independent-public-channel-verification.json),
[source inventory](docs/releases/3.8.0/source-publication-verification.json),
[closeout](docs/tasks/2026-12-09-release-closeout-380.md).
Первый неуспешный CI48336370381 и test-only correction сохранены в протоколе;
успешный повтор605Python не складывается с локальными проверками.

Отрицательный FIELD379 сохранён. Все33software intervals не равны33дефектам;
точная причина28,266с и соответствие compact far/near→accent пока неизвестны.
Физическая непрерывность HUD/приборки/карты,30мин, CPU/GC/frame pacing, установка,
update безreboot/новое уведомление/штатный Bluetooth и fullrestore/powerloss
ещё проверяются наKX11. Наличие source/CI/APK/publication PASS не закрывает FIELD.

[Новые логи3.8.0 от10.12](docs/diagnostics/FIELD_3_8_0_2026_12_10_RU.md)
и пользователь подтвердили, что основная карточка по-прежнему временно исчезает
при переходе штатной подсказки к повороту. Компактный вариант захватывается;
задержка остаётся в получении первого map proof, точная причина ещё не установлена.
Текущие ANCS/Sprut/Music дают ограниченные положительные наблюдения; старые379
ошибки отделены. Это read-only исследование, новый APK не выпускался,
SOURCE/TEST/APK/PUBLISH380 сохранены, физическая приёмка остаётся открытой.

## Предыдущий выпуск —3.7.9

**3.7.9 от09.12.2026**, Natro и Navigator30.3.0 Natro3.7.9.
[Скачать пару](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.9) ·
[Исходники](https://github.com/AGKulikov/Status/tree/release/natro-3.7.9) ·
[Протокол](docs/releases/3.7.9/README_RU.md).

Исправлена подтверждённая гонка native revision между GPU request и callback:
callback variants учитываются в прежнем bounded capture, исходные owner/route/
freshness/geometry/ABA/pixel guards и качество карты сохранены. Main IPC broadcast
перенесён на bounded worker с немедленной RAM clear и сохранением нового состояния
после reconnect. Backup явно поддерживает335…411→412. Direct Android installer,
ANCS/Sprut logic и Music8/Helper71/HUD Speed Bridge прежние. Обновляются оба APK
поверх существующих приложений; удалять приложения/данные не требуется.

09.12.2026 опубликован stable/latest **Natro/Navigator3.7.9**, release474749367/tag
`natro-v3.7.9`,09:03:36МСК. Runtime51de68d4/tree81a77c45; полный
CI48238167539:2874Android/536XML+578Python,0failures/errors/skips.
Independent signedAPK/API28/stable signer/payload/native boundary/11DEX pair
и32actual native API declarations PASS. Publisher48240371532 SUCCESS,
14assets/13SUMS; independent anonymous APK/updater readback53Natro/25Navigator
и every-path/blob/mode source5386files/623dirs/47exec/123489639blob bytes PASS.
SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN. Music8/Helper71/HUD Speed Bridge прежние.

[CI](https://github.com/AGKulikov/Status/actions/runs/48238167539),
[independent APK](docs/releases/3.7.9/independent-apk-verification.json),
[publication](docs/releases/3.7.9/publication-verification.json),
[anonymous public readback](docs/releases/3.7.9/independent-public-channel-verification.json),
[source inventory](docs/releases/3.7.9/source-publication-verification.json).

Отрицательный FIELD3.7.8 ниже сохранён. Устранение всех прежних пропаданий/ANR/
native133 и отсутствие CPU/GC/frame-pacing регрессии наKX11 не заявлены. Нужны
физическая проверка HUD+приборки/карты/30мин, update безreboot/новое уведомление/
штатный Bluetooth и fullrestore/powerloss. Метаданные install-over не заменяют
проверку физической установки и сохранности данных.

[Полевой разбор3.7.9 от09.12](docs/diagnostics/FIELD_3_7_9_2026_12_09_RU.md)
подтвердил продолжение задержек основной карточки:33закрытых программных
unavailable-интервала, максимум28,266с; это не покадровое измерение дисплея.
USER уточнил компактный дальний и крупный ближний вид подсказки. Их связь с
потерей source/binding пока не установлена; приёмка непрерывности остаётся открытой.

## Предыдущий выпуск —3.7.8

**3.7.8 от 08.12.2026**, Natro и Navigator 30.3.0 Natro 3.7.8.
[Скачать пару](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.8) ·
[Исходники](https://github.com/AGKulikov/Status/tree/release/natro-3.7.8) ·
[Протокол](docs/releases/3.7.8/README_RU.md).

Исправлена потеря свежего подтверждения таблички при удалении проверенного
отрицательного конкурента; сравнение совпадений учитывает манёвр. Несколько
независимо подтверждённых источников с полностью одинаковыми данными и пикселями
могут дать общий неизменяемый payload основной карточке. Для будущих изменений
владелец не выбирается произвольно; map artwork по группе не выдаётся. Изменение
источника, неоднозначность, старые данные и смена маршрута по-прежнему отзывают proof.
Частично выполненный native setter с ошибкой отзывает cached поле до успешной
замены тем же setter. Исходная графика, настройки, свежесть и качество карты сохранены.

ANCS исключает дополнительное окно повтора после двух фактически выданных попыток
у зарегистрированного owner без CONNECTION progress. Текущая принятая попытка
сохраняет свои8с; close/drain и единственный GATT owner прежние. Direct Android
installer и Navigator bridge teardown из376 сохранены. Обновляются обе программы;
Music8, Helper71 и HUD Speed Bridge прежние. Явный restore377→378 поддержан.
При переходе с374/375 откройте скачанный Natro APK через файловый менеджер Android
и установите поверх, затем обновите Navigator. Удалять приложения и данные не нужно.
Штатная замена пакета Android может завершить старый процесс.

Runtime `4ade5d32623fc1b84a29fef648db3aa62695f81d`, tree
`ab36e63eda08855a5eae5e7c302a996267743358`.
[CI48108638189](https://github.com/AGKulikov/Status/actions/runs/48108638189):
**2859 Android /568 Python**,535 XML, без ошибок и пропусков;
[независимый recount](docs/releases/3.7.8/independent-ci-test-recount.json),
[actual signed APK/pair](docs/releases/3.7.8/independent-apk-verification.json)
и [native boundary](docs/releases/3.7.8/independent-native-boundary-verification.json) PASS.
[Publisher48112337375](https://github.com/AGKulikov/Status/actions/runs/48112337375)
SUCCESS; stable/latest опубликован **08.12.2026 в19:59:43МСК**, release474052483,
[14assets/13SUMS](docs/releases/3.7.8/publication-verification.json) и
[source inventory](docs/releases/3.7.8/source-publication-verification.json)
5309files/122755787blob bytes/47executable modes PASS. [Независимый anonymous
APK/updater readback](docs/releases/3.7.8/independent-public-channel-verification.json)
подтвердил подписанную пару и выбор378 из52Natro/24Navigator manifests.
SOURCE/TEST/APK/PUBLISH PASS; физическая приёмка FIELD открыта.

[Observer corpus378](docs/releases/3.7.8/performance/REVIEW.md) и
[независимый audit](docs/releases/3.7.8/performance-review.md):630/630legacy fresh
в обоих вариантах,330group fresh только378,0retained-only/0map-group.
Общая работа остаётся в прежнем cap; новая group ветвь требует дополнительных CPU
и allocations относительно раннего отказа377. Отсутствие CPU/GC регрессии или
задержек на KX11 не заявляется. Непрерывность обоих экранов, native133, cold-start,
обновление без reboot, уведомление iPhone и full restore/powerloss требуют FIELD.

[FIELD09.12 для3.7.8](docs/diagnostics/FIELD_3_7_8_2026_12_09_RU.md): USER
подтвердил исчезновение основной при видимой подсказке у поворота; четыре HUD
интервала недоступности0,631/3,530/1,235/6,205с. Это диагностические состояния,
не измерение физических пикселей. CARD FIELD отрицательный; приборка отдельно
не проверена. ANCS восстановился в текущем uptime (9,567с от последнего процесса,
~16,7с от первого), свежего уведомления для проверки нет. Sprut ONLINE3,126с.
[Checkpoint](docs/tasks/2026-12-09-field-378-review.md); новых APK в этом разборе нет.

## Рабочая ветка и история

`release/natro-3.7.9` — текущая рабочая ветка; [состав379](docs/tasks/2026-12-09-improvements-379.md)
и [closeout](docs/tasks/2026-12-09-release-closeout-379.md). Runtime frozen51de68d4;
документационные commits после него не меняют проверенные APK/tag/source archive.
SOURCE/TEST/APK/PUBLISH PASS; FIELD остаётся отдельным.

Предыдущая `release/natro-3.7.8`; [состав работы](docs/tasks/2026-12-08-improvements-378.md),
[checkpoint выпуска](docs/tasks/2026-12-08-release-closeout-378.md).
Первый CI48105447188 завершился FAIL на трёх устаревших source-contract assertions.
Исправлены только эти проверки; production/performance hashes сохранились.
[История failure и correction](docs/releases/3.7.8/ci-contract-review/README.md)
не заменяется результатом нового успешного CI.

[FIELD377](docs/diagnostics/FIELD_3_7_7_2026_12_08_RU.md) и
[дополнительный архив](docs/diagnostics/FIELD_3_7_7_EXTRA_2026_12_08_RU.md) сохраняют
отрицательные наблюдения: пропадание HUD по USER, diagnostic interval101,270с и
34новых closed unavailable. Это состояния журнала, не измеренные pixel gaps.
Warm ANCS восстановился через78,441с от outgoing375 installer с двумя133;
следующий cold READY12,298с. Полная причинность всех FIELD gaps/native133 открыта.
[FIELD375](docs/diagnostics/FIELD_3_7_5_2026_12_08_RU.md),
[выпуск377](docs/releases/3.7.7/README_RU.md) и
[выпуск376](docs/releases/3.7.6/README_RU.md) сохранены.
Docs commits после runtime не меняют проверенные APK. Историческая default-ветка
не является источником текущей сборки.

## Состав проекта

| Область | Назначение / границы |
|---|---|
| Natro | Настройки, интерфейс основного экрана, HUD/приборка, медиа, уведомления, диагностика и обновления |
| Мод Навигатора | Отдельные карты и передача навигационных данных; версия нашего мода проверяется отдельно от базовой 30.3.0 |
| Музыка | Автозапуск, возобновление после Алисы и диагностика офлайн-переходов; сборка 3.5.7 не доказывает закрытие прежних полевых ошибок Музыки |
| iPhone / ANCS / Helper | Уведомления и состояние телефона; диагностика 3.6.2 и исправления 3.6.0 требуют аппаратной приёмки; системные причины обрывов остаются открытыми |
| Файлы | Локальная память/USB, встроенный файловый менеджер, Яндекс Диск, «Недавние» |
| Умный дом | Прямой Home Assistant, MQTT, Sprut.hub и локальные сценарии |
| Резервное копирование | [Контракт хранения и восстановления](docs/backup/FULL_BACKUP_CONTRACT_RU.md); статический контроль не равен проверке восстановления на машине |
| Исследования автомобиля | [База знаний Geely](GEELY_KX11_KNOWLEDGE_RU.md); неизвестные команды круиза/лимитера не считаются реализованными |

## Документация и требования

- [Порядок выборочного чтения и модули](docs/requirements/README_RU.md) — начать здесь; полное чтение истории не требуется.
- [Порядок обновления требований и описания](docs/requirements/UPDATING_RU.md) — какие записи менять вместе и как сохранять историю.
- [Действующие уточнения и карта статусов](docs/CURRENT_REQUIREMENTS_RU.md) — входная точка перед изменениями.
- [Полный реестр требований](PROJECT_REQUIREMENTS_RU.md) — исходные формулировки, критерии и история; постоянные правила REL-001…017 сохраняются.
- [Архивный индекс 497 ID на момент первой ревизии](docs/REQUIREMENT_INDEX_2026_11_24.csv) — исходный снимок; текущие уточнения искать инструментом по всему реестру.
- [Ревизия документации](docs/DOCUMENTATION_REVIEW_2026_11_24_RU.md) — найденные противоречия, принятые исправления и ограничения проверки.
- [Исследования](docs/RESEARCH_INDEX_RU.md), [история прежнего README](README_HISTORY_RU.md), [первоначальное ТЗ](FORK_SPEC_RU.md).

## Настройка интеграций

[Home Assistant / MQTT](HA_MQTT_SETUP_RU.md), [Sprut.hub](SPRUTHUB_SETUP_RU.md), [сценарии и Android Intent](INTENT_SCENARIOS_RU.md). Инструкции отдельных интеграций не заменяют текущие требования к выпуску, разрешениям и совместимости приложений.

## Разработка и проверка

Прочитать [AGENTS.md](AGENTS.md) и относящиеся к изменению требования. Для сборки использовать закреплённые исходники и явную пару versionName/versionCode; не принимать исторический Gradle default за номер текущего выпуска. Подпись, пакеты и данные пользователя сохраняются. Собственные исходники и доказательства выпуска публикуются; приватные ключи и исходные пользовательские журналы — нет.

SOURCE означает наличие реализации, TEST — выполненные проверки, APK — проверенные установочные файлы, PUBLISH — проверенную публикацию, FIELD — результат на автомобиле. Эти состояния не заменяют друг друга. Ревизия 24.11.2026 меняет только документацию и не выпускает новый APK.
