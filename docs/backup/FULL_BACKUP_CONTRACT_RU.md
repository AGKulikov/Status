# Полная личная копия Natro: контракт реализации

### 18.12.2026 · Ветка исправлений 4.0.0

Проверены четыре изменённых владельца. InstrumentOemController, VehicleButtonController и AndroidCentralTransportV2 меняют только оперативные условия запуска, наблюдения и переподключения. MediaAutoResumeController при потере сети сбрасывает существующий признак запроса браузера в плане воспроизведения. Активный план по-прежнему не возобновляется из импортированной копии. Новых ключей, владельцев, форматов и значений по умолчанию нет.

### 18.12.2026 — восстановление на 3.9.9

В BackupDefaultsMigration изменена только верхняя граница поддерживаемых версий на 208021432. Операции доступа к данным, схема, имена полей, значения и адаптеры сохранены. Добавлена проверка переноса настроек 3.9.8 и более ранних версий на 3.9.9 с отказом от неподдерживаемых копий без изменения данных. Для HUD сохраняются явно выбранные 75/75. Проверка реального восстановления на устройстве остаётся открытой.

### 17.12.2026 — восстановление на 3.9.7

В BackupDefaultsMigration увеличен только верхний предел до 208021430. Сохраняются перенос прежних значений, приоритет явных настроек и отказ от архивов с другой схемой или более новой версией. Изменений хранилищ и адаптеров нет. Проверка восстановления на магнитоле открыта.

### 17.12.2026 — профиль HUD 90 / 75

В `NavigationIntegrationConfig` масштаб живого светофора HUD при отсутствии поля `trafficLightScalePercent` изменён с 70 до 75 %. Масштаб манёвра и полос по умолчанию остался 90 %. Явно записанные размеры, включая 90 / 70, сохраняются при импорте и повторном чтении. В `HudPanelSettingsActivity` обновлена подпись кнопки. Кнопка использует те же константы, что и новый профиль. Доступ к внешним ресурсам, ключ `navigationIntegrationConfigJson`, схема 1 и адаптеры прежние. Миграция записанных значений не требуется. Восстановление архива на KX11 остаётся открытым.

В `HudCanvasView` обновлены только представление команды в основной табличке HUD, текст и замеры. Открытие внешнего файла шрифта по URI на чтение не менялось. Новых настроек, файлов и разрешений нет.

### 17.12.2026 — размеры знаков HUD

В `NavigationIntegrationConfig` изменены значения только для отсутствующих полей профиля HUD. Явные значения, включая 100 %, сохраняются при чтении и повторной записи. В `HudPanelSettingsActivity` добавлено изменение двух полей черновика, без дополнительной записи до применения. Доступ к внешним ресурсам не менялся. Набор владельцев, ключи настроек, версия схемы, формат резервной копии и диапазон восстановления 3.9.6 сохранены. Восстановление на устройстве остаётся открытым.

### 17.12.2026 — 3.9.6

BackupDefaultsMigration принимает 208021429. В InstrumentOemController изменена повторная проверка сигналов DIM, в AndroidCentralTransportV2 учитывается фактическая длительность поиска и сигнал выбранной пары. Временные отметки живут в памяти. Набор хранилищ, политика доверия, кодирование параметров, их значения по умолчанию и адаптеры сохраняются. Проверка восстановления на KX11 открыта.

### 16.12.2026 — 3.9.5

BackupDefaultsMigration принимает 208021428. Уточнение от 15 декабря для RuntimeSnapshotPreferences распространяет адаптивную паузу фоновой записи на медиа и телеметрию. Порог 250 мс для них и 1000 мс для навигации, интервал 5–10–20 с, явный commit сохраняет актуальный снимок без ожидания таймера. Последний отложенный снимок может потеряться при аварийном завершении процесса. В HudCanvasView изменено измерение подписи, в NatroUpdater изменено восстановление чтения метаданных, в PackageReplaceBleRecoveryGate и AndroidCentralTransportV2 уточнена обработка времени и сигналов ожидания. Эти изменения используют прежние данные и состояние в памяти. Имена настроек, значения по умолчанию, формат и границы восстановления доверенных записей сохранены. Независимая проверка полного восстановления на KX11 остаётся открытой.

### 16.12.2026 — 3.9.4

BackupDefaultsMigration принимает целевую версию 208021427. Подготовка запуска в InstrumentOemController и ожидание сети в MediaAutoResumeController используют состояние в памяти. Ключи, значения по умолчанию, форматы и правила восстановления не изменились. DiagnosticJournal оставляет этапы music-bootstrap в существующем ограниченном журнале операций. Новых источников для переноса и новых постоянных данных не добавлено. Восстановление на KX11 требует проверки.

### 15.12.2026 — 3.9.3

В BackupDefaultsMigration поднята только верхняя граница совместимости с 208021425 до 208021426. В InstrumentOemController идентификаторы попыток и сигналы DIM хранятся только в памяти. Сохраняются схема архива, ключи и значения по умолчанию. После сверки изменений обновлены контрольные суммы обоих файлов. Восстановление на KX11 требует отдельной проверки.

### 15.12.2026 — 3.9.2

Верхняя граница BackupDefaultsMigration поднята до 208021425. Прежние ключи активной и ожидающей привязки в Preferences сохранены, введено сравнение точных значений под общей блокировкой. PhoneConnectorSettingsActivity и AndroidCentralTransportV2 обращаются к прежним хранилищам. RuntimeSnapshotPreferences изменяет интервал в памяти только для навигации, немедленная запись при подготовке копии осталась. Новых постоянных данных и изменений формата нет. Проверить перенос прежних настроек на устройстве.

### 14.12.2026 — 3.9.1

Предел совместимости BackupDefaultsMigration поднят с 208021423 до 208021424. Профиль карточки по-прежнему хранится в существующих JSON-параметрах. Добавлено cardPaddingPx, textRowGapPx сохранён. При чтении старых настроек учитывается прежнее одинаковое поле, для разнородных полей выбран компактный размер. Файлы panel.log и panel-hud.log в diagnostics относятся к циклическим журналам и не входят в восстановление настроек. DiagnosticBundle экспортирует их только в диагностический архив. HudCanvasView, HudPanelSettingsActivity, InstrumentOemController и AndroidCentralTransportV2 используют прежние источники данных. Новые состояния восстановления и таймеры существуют только в памяти. Физическое восстановление на KX11 открыто.

### 13.12.2026 — совместимость резервных копий с 3.9.0

В BackupDefaultsMigration обновлена верхняя граница до 208021423. В AndroidCentralTransportV2 изменения касаются попыток подключения и диагностики текущего процесса. DiagnosticJournal сохраняет ограниченные сводки Bluetooth также в существующем журнале операций, очистка и отключение записи сохраняются. Новых постоянных настроек и хранилищ нет. Инвентарь не заменяет проверку восстановления на устройстве.


### 13.12.2026 — совместимость резервных копий с 3.8.9

В `BackupDefaultsMigration` изменена только верхняя граница совместимого диапазона с 208021421 до 208021422. Параметры, значения по умолчанию, формат архива, владельцы и расположение данных прежние. Регрессия 3.8.9 охватывает 87 прежних кодов, собственный код и отказы без изменения исходных данных. После проверки изменения обновлена контрольная сумма этого файла. Проверка полного восстановления на KX11 остаётся открытой.

Проверена новая редакция AndroidCentralTransportV2. Добавлены только состояние текущей попытки в памяти и вызовы ограниченной диагностики. Новых постоянных параметров, файлов ключей и изменений чтения или записи настроек в этом классе нет. Контрольные суммы обеих затронутых реализаций обновляются после проверки различий.

### 13.12.2026 — совместимость резервных копий с 3.8.8

В `BackupDefaultsMigration` изменена только верхняя граница совместимого диапазона с 208021420 до 208021421. Параметры, значения по умолчанию, формат архива, владельцы и расположение данных прежние. Регрессия 3.8.8 охватывает 86 прежних кодов, собственный код и отказы без изменения исходных данных. После проверки изменения обновлена контрольная сумма этого файла. Проверка полного восстановления на KX11 остаётся открытой.

В AndroidCentralTransportV2 изменены обработка ответа и проверка текущего запроса в памяти. В AdbTransport уточнены выбор локального адреса и обработка ошибок чтения существующей пары ключей. Путь и формат ключей сохранены. Список владельцев остался прежним, после ревизии обновлены отпечатки трёх файлов, включая BackupDefaultsMigration.

### 13.12.2026 — совместимость резервных копий с 3.8.7

В `BackupDefaultsMigration` изменена только верхняя граница совместимого диапазона с 208021419 до 208021420. Параметры, значения по умолчанию, формат архива, владельцы и расположение данных прежние. Регрессия 3.8.7 охватывает 85 прежних кодов, собственный код и отказы без изменения исходных данных. После проверки изменения обновлена контрольная сумма этого файла. Проверка полного восстановления на KX11 остаётся открытой.

### 12.12.2026 — журнал ошибок Bluetooth

Сверены три владельца относительно `10fb57c`. В `AndroidCentralTransportV2` добавлены время и сведения обратного вызова в оперативной памяти. Записи привязки и доступ к хранилищу ключей Android не менялись. `DiagnosticJournal` ставит краткий результат в существующую очередь подробного журнала только для того же поколения записи. Действуют прежние очистка, ротация и экспорт. Отдельных файлов Bluetooth и дампов нет.

`AdbTransport` читает ранее сохранённую локальную точку подключения и использует имеющуюся пару `adb_key` и `adb_key.pub` или ключ из памяти. Для фоновой диагностики нет генерации, перезаписи или переноса ключа, нового подтверждения доверия или записи точки подключения. Остальные подключения сохраняют прежнюю инициализацию. Схемы, настройки по умолчанию и адаптеры восстановления прежние. Проверка перечня исходников не подтверждает восстановление на KX11.

### 12.12.2026 — восстановление ANCS после замены пакета

В ветке `fix/ancs-package-update-133` проверены изменения двух владельцев. `PackageReplaceBleRecoveryGate` хранит одноразовую отметку системного сообщения в памяти процесса. Имена, ключи и формат существующего окна очистки не менялись. `AndroidCentralTransportV2` передаёт эту отметку в политику поиска, уточняет условие обновления кэша и пишет длительность поиска в действующий журнал. Чтение сохранённой пары и доступ к хранилищу ключей прежние. Счётчик клиентов, режим поиска и отметка замены в резервную копию не входят. Новых постоянных данных, настроек и миграций нет. Обновлены контрольные суммы только этих двух файлов. Проверка полного восстановления на KX11 остаётся открытой.

### Review 11.12.2026 — диапазон совместимых версий для 3.8.5

Проверены `BackupDefaultsMigration` и `AndroidCentralTransportV2`. Верхняя граница миграции по тому же формату поднята с 208021417 до 208021418. Регрессия для 3.8.5 проверяет все старые совместимые коды, собственный код, отказы и целостность исходного файла при отказе. Изменения ANCS используют сохранённую пару и сведения о свежести рекламы только в оперативной памяти. Настройки, начальные значения, расположение файлов и доступ к хранилищу ключей прежние. Пересмотрены fingerprints этих двух владельцев. Проверка полного восстановления на KX11 остаётся открытой.

### Review 07.12.2026 — 3.7.5 / defaults, ANCS retry, Navigator resource IDs

Пересмотрены финальные diff трёх существующих owners. BackupDefaultsMigration
меняет только потолок совместимости407→408; новые regression335…407→408,
same408,334/409/schema mismatch сохраняют explicit/effective/unknown значения
и отсутствие мутации при отказе. Старые version-specific тесты не заменены.
AndroidCentralTransportV2 добавляет только RAM-решение после синхронного
connect=false/exception и ограниченную диагностику в прежний журнал; GATT owner,
lease, pending callback не сохраняются и не восстанавливаются из backup.
FloatingWindowController кеширует только положительные ID ресурсов в RAM
контроллера (≤64), сбрасывая по Resources/package/configuration; prefs и живые
View/value lookup прежние. Новых roots/keys/defaults/schema/adapters нет.
Fingerprints этих трёх owners обновлены после review их diff. Статический
inventory и CI не являются физической проверкой полной копии/restore KX11.

### Review 07.12.2026 — передача собственной установки / 3.7.4

Пересмотрен diff `NatroUpdater`: после прежней проверки APK/signature/hash и
разрешения установки только цель Natro направляется в закрытую Activity.
Прежние `cache/updates`, временные файлы, namespaces и правила очистки не меняются.
Остановка телефонного контроллера, lease, reservation и состояние окна установки
живут только в процессе; они не сохраняются как настройки и не восстанавливаются
из личной копии. Нового storage owner/root/default/schema нет. Пересмотрен
fingerprint NatroUpdater; PhoneConnectorController и новые RAM coordinators не
добавляют постоянного хранения. Статический inventory и CI не закрывают FIELD
установки, отмены или полного backup/restore.


### Review 07.12.2026 — release defaults / 3.7.4

Diff `BackupDefaultsMigration` меняет только верхнюю совместимую версию
208021406→208021407. Форматы, ключи, defaults, roots и adapters прежние.
Добавлена отдельная регрессия переходов 335…406→407, same407 без создания
отсутствующего XML, сохранения explicit/effective/unknown значений и отказов
334/408/schema mismatch без мутации. Исторические version-specific тесты
сохранены. Fingerprint только этого owner пересмотрен после чтения diff;
тесты и общий inventory фиксируются в release checkpoint. FIELD полной
копии/восстановления на KX11 остаётся OPEN.

### Review 05.12.2026 — общая папка диагностических writers / 3.7.0

Повторно просмотрены `PhoneConnectionJournal`, `DiagnosticJournal`,
`ActionRecorder` и `CompleteJournalFile`. Общий helper принимает уже созданную
соседним потоком папку после отрицательного `mkdirs()`; реальная невозможность
создания и обычный файл вместо папки остаются отказом. Все пять writer paths
используют прежнюю `files/diagnostics`. Новых owners, roots, настроек, defaults,
форматов или adapters нет. Правила включения диагностической истории в backup
и её восстановления прежние; static fingerprints этих четырёх owners обновлены
после проверки diff. Исправление гонки не подтверждает полный FIELD restore.

### Review 01.12.2026 — 3.6.2 / целостность диагностики

Пересмотрены BackupPreferences, BackupDefaultsMigration, PhoneConnectionJournal,
CompleteJournalFile, DiagnosticJournal, DiagnosticBundle и PhoneConnectorSettingsActivity.
Новых настроек, namespaces, defaults или корней хранения нет. Общий helper работает
только с переданными существующими диагностическими файлами: сохраняет законченные
строки, считает удалённый незавершённый хвост, отказывается угадывать границу за
лимитом. Телефонная ротация и объединение валидных записей сохраняют предел1600;
ошибка чтения не заменяет историю пустым файлом. Диагностические метаданные
PreferenceWriteDiagnostics живут только в ограниченной RAM и не являются состоянием
для восстановления. BackupPreferences сохраняет существующие editor/apply/commit,
слушатели и write barrier; наблюдение не меняет результат и исключения storage.
Экспорт TXT использует прежний cache/FileProvider путь, а чтение и подготовка идут
в фоне с контролем жизненного цикла. Схема архивов настроек/секретов не меняется.

Разрешён переход335…394→395 и same395; явные/неизвестные значения и эффективные
defaults сохраняются, неподдержанные версии отклоняются. Добавлена регрессия для395,
прежние version-specific tests не заменены. Fingerprints обновляются только для
перечисленных и проверенных owners, новый CompleteJournalFile — общий IO helper,
не новый отдельный источник пользовательских данных. Static inventory и CI не
подтверждают полное восстановление и производительность на KX11; FIELD OPEN.


### Review 20.11.2026 — 3.5.5 / defaults

Diff BackupDefaultsMigration меняет только верхнюю поддержанную версию на
208021388. Новых ключей, defaults, roots и adapters нет. Переходы335…387→388
сохраняют effective defaults, явный выбор и неизвестные ключи; same388 не
материализует отсутствующий XML,334/389 отклоняются. Добавлены отдельные
регрессии, прежние version-specific проверки сохранены. Fingerprint этого
единственного owner пересмотрен после проверки diff; FIELD restore OPEN.


### 19.11.2026 — фильтр типов «Недавних» в 3.5.1

Выбор типов хранится в строке `recentFileTypes` существующего пространства
`natro_file_manager_v1` в хранилище CE. Значение содержит имена выбранных категорий
через запятую. Явная пустая строка сохраняет выбор «снять всё». При отсутствии
ключа включаются девять исходных категорий, TXT и «Другие документы» выключены.
Полная копия переносит строку вместе с остальным XML настроек. История открытий
`recentLocalOpens` сохраняет прежний формат. Давность файла теперь определяется
его временем изменения, включая первый запуск после восстановления старой копии.

FileManagerActivity открывает файл с исходного тома после фоновой проверки пути.
Карточки, фильтр по имени и миниатюры RecentFilesDialog живут в памяти, при
открытии список собирается по доступным томам. Содержимое файлов и разрешения
носителей в копию приложения не добавляются. Для версии 208021384 просмотрена
миграция исходных значений от 208021335 до 208021383 и восстановление копии
того же выпуска. Проверка переноса на устройстве ECARX остаётся открытой.

### 19.11.2026 — «Недавние»

Менеджер сохраняет до 200 локальных путей и времён открытия в ключе
`recentLocalOpens` существующих настроек `natro_file_manager_v1`. Значение
по умолчанию — пустой массив. Полный адаптер настроек переносит этот ключ.
После восстановления раздел показывает только реально доступные файлы.
Сканирование общей памяти и подключённых томов выполняется по открытию раздела.
Индекс Android читается без изменения. Содержимое файлов в копию не включается.

### Review 06.11.2026 — файловый менеджер / 3.4.0

Новый CE namespace `natro_file_manager_v1` открыт только через BackupPreferences:
`pane0/pane1` (JSON локации), `sort` (0), `showHidden` (false), `bookmarks` (StringSet)
и `yandexSession` (AES-GCM SecretStore, v1:). BackupStorage рекурсивно включает весь
prefs XML и существующим PortableBackupSecrets раскрывает секрет только внутри
защищённой личной копии, при restore шифрует новым локальным ключом. Пароль,
email-code, Passport track/CSRF, transfer queue и cancellation находятся только RAM.
Истёкшая сессия требует повторного входа, действительность аккаунта не гарантируется.

FileManagerActivity/FileLocation/LocalFiles/DocumentFiles/FileArchives рассмотрены:
общая память и SAF-деревья — явные пользовательские источники/назначения;
произвольные выбранные файлы, облако и Download/Natro не становятся автоматически
полной копией телефона. Закладки и URI сохраняются, SAF grants выдаёт Android,
на новом устройстве их нужно выдать повторно. Для локальной записи временный
.part находится в папке назначения; ZIP staging — app cache. Cleanup при обычной
ошибке/отмене обязателен, после process death возможен orphan .part, безопасный
повтор без автоматического удаления исходников. Выполненные действия не откатываются.
WebView — штатный provider store; собственный переносимый session blob зашифрован.
Сырые Cookie/password/URL загрузки в диагностический журнал не пишутся.

SAF mkdir дополнительно проверяет возвращённое имя/тип папки, иначе удаляет только
созданный пустой объект и останавливает копирование. Это защищает от авто-переименования
провайдером при конфликте; пользовательское существующее дерево не объединяется.
Storage owners BackupDefaultsMigration и перечисленные новые классы пересмотрены
по diff. Launcher builtin использует прежнюю схему IDs, старые shortcuts не меняет.
Defaults335…372→373 и same373 рассмотрены: прежние effective/explicit/unknown
значения сохраняются,334/374 отклоняются отдельной регрессией. Новые настройки
не изменяют прежние defaults; backup inventory — статический контроль, FIELD
переноса полной копии и USB grants остаётся OPEN.


### Review24.10.2026 — MEDIA gestures / 3.3.6

Рассмотрены ButtonSettingsDraft, VehicleButtonController, MediaButtonController:
новые binding.mediaPrevious/mediaPlayPause/mediaNext.{1,2,3,long} используют
прежний DE vehicle_buttons и те же типизированные поля action/app/command/
package/shortcut. Полный prefs adapter включает их автоматически. Новые
namespace/files/секреты отсутствуют. Single отсутствует→109 ordinary; явный0
остаётсяNONE, остальные отсутствуют→0. Старые prefs не переписываются; при всех
исходных defaults новая обработка выключена. Черновик/Apply/Cancel общий,
таймеры/физические edges/native-qualification толькоRAM, restore их не возобновляет.
Прежний media_buttons/disable_default и installation-bound restore review gate
не меняются. Автоматического применения системного патча из backup нет.
BackupDefaultsMigration разрешает335…368→369 иsame369; explicit/unknown/effective
сохраняются;334/370 отклоняются. Новые поля — target-only defaults, не изменение
прежних эффективных значений. Fingerprints четырёх owners пересмотрены по diff;
новые Android draft/migration tests добавлены, их полный CI ожидается.
Static inventory не доказывает физическое восстановление KX11.


### Review3.3.5 — release defaults

Defaults335…367→368 рассмотрены при неизменных keys/defaults/roots.
Регрессия сохраняет effective/explicit/unknown значения и same368;
334/369 отвергаются. Пересмотрен fingerprint BackupDefaultsMigration.
Реальная установка/restore FIELD OPEN.

### Review23.10.2026 — media delivery / traffic heartbeat

Рассмотрены diff MediaButtonController и NavigationDataRepository: дополнительная
runtime-подписка, диагностический ingress и RAM limiter уведомлений. Новых prefs,
keys/defaults/roots нет. encodeTrafficLights(values) сохраняет прежний JSON с
updatedAt; вариант без timestamp используется только для сравнения в RAM.
Все принятые обновления по-прежнему сохраняют актуальность, clear и schema прежние.
Два fingerprints обновлены после этого review. FIELD backup/restore не проверен.

### Review3.3.4 — выгрузка DIM

DiagnosticsActivity: transient progress/dialogs, явная копия существующего ZIP через
NatroSharedFolder в Download/Natro с прежним разрешением и подтверждением. Новых
keys/defaults/roots нет. DimUartCapture нормализует только доверенный getFilesDir;
защита от ссылок внутри diagnostics остаётся. Формат session/state/terminal/uart.log
версии3.3.3 не меняется, исходные записи не удаляются при выгрузке/обновлении.
Добавлены события в существующий DiagnosticJournal, без сырых данных UART.
Defaults335…366→367 рассмотрены при неизменных defaults; same367 не переписывается,
explicit/unknown/effective сохраняются,334/368 отвергаются отдельной регрессией.
Fingerprints трёх изменённых owners пересмотрены по этому diff; FIELD restore OPEN.

### Review3.3.2 — отдельная задача приборки и подтверждённый OFF

Пересмотрены diff launcher/owner/query/coordinator и AdbShellResult: только RAM,
прежние launch token, диагностический журнал/retention и shell transport.
Новых keys/defaults/roots/adapters нет. Begin-marker и exit status не меняют
семантику существующих потребителей Result.success; строгий новый owner query
проверяет оба маркера. Режим OEM-диалога/настройки прошивки не записываются.
Версия365 требует defaults335…364→365; новая отдельная regression сохраняет
explicit/unknown/effective значения и same-version XML, отклоняет334/366.
Прежние version-specific tests сохранены. Fingerprint обновлён только для
проверенного BackupDefaultsMigration после этого review. Runtime restore FIELD OPEN.


### Review3.3.1 — install-over и совместимость defaults

Новый release code208021364 требует разрешить прежние схемы335…363→364.
Проверено отсутствие новых defaults/keys в исправлении переключателя и collector.
Материализация сохраняет effective defaults, explicit значения и неизвестные ключи;
same364 не переписывает XML,334/365 и несовпадение source/schema отклоняются.
Добавлен отдельный migration test; старые version-specific проверки сохранены.
Пересмотрен только fingerprint BackupDefaultsMigration. Это не физическая
проверка восстановления на KX11.

### Review18.10.2026 — lifecycle переключателя приборки

Проверены launcher/activity/close coordinator: отмена хранится только в RAM,
прежний single-use token отзывается через существующий InstrumentPanelStore.
Новых ключей, defaults, persistent roots, backup adapters или миграций нет.
Read-only ownership использует настроенный PrivilegedShell; его storage API
не меняется. Inventory90owners PASS без изменения fingerprints. Диагностические
incidents используют прежний журнал и его retention; FIELD restore не проверен.

### Review18.10.2026 — полный OEM screencap help с exit1

Пересмотрен diff WingsEvidenceArchive: изменено только признание известного
шестистрочного API28 help с exit0/1; оригинальный exit/output остаётся в manifest.
Это допускает прежний адресный capture вместо default-unmapped fallback.
Пределы170с/15с/1MiB/4дисплея/8MiBPNG, временные shell paths и cleanup,
cache/exports, retention2, canonical guard и явный Download-export сохранены.
Новых prefs/keys/defaults/roots нет, схема и restore payload не меняются;
миграция не нужна. Пересмотрен fingerprint только этого owner после проверки
контракта. Static inventory и collector replay не являются FIELD backup/restore.

### Review3.3.0 — адресный wings ZIP

Рассмотрены DiagnosticsActivity, NatroSharedFolder, WingsEvidenceArchive,
BackupDefaultsMigration. Прежний cache/exports получает отдельный префикс
Natro-wings-, retention2 только собственных ZIP; повторное открытие экрана
обнаруживает последний complete/partial wings ZIP с canonical guard; явный Download экспорт
сохраняет префикс и не перезаписывает пользовательские файлы. Новых preferences,
ключей, defaults и persistent roots нет. ZIP диагностический, в restore payload
не входит. Временные PNG shell /data/local/tmp вне app backup; путь/cleanup
записываются в ZIP, обрыв не выдаётся за удаление. Defaults335…362→363 сохраняют
explicit/unknown/effective keys, будущие схемы отклоняются. Fingerprints обновлены
после review этих4owners; static inventory не доказывает runtime restore.

### Review3.2.9 — касания, текст музыки и отчёт докачки

По diff рассмотрены DiagnosticsActivity, LanTransferService, SystemFileDump,
VehicleEvidenceArchive, QnxFileReader и BackupDefaultsMigration. Новый summary.txt
лежит в прежнем cache/exports ZIP, retention2 и явное сохранение прежние. В UI и
LAN добавлен transient summary; QNX detail добавляет поля в TSV. 6000 последних
logcat records фильтруются в RAM до записи; полный raw log не сохраняется.
Новых storage roots, настроек, ключей и defaults нет. Геометрия виджетов/JSON
не переписывается; очистка title относится лишь к display Snapshot. Raw media
identity и cache не меняются. Рассмотрен переход335…361→362 с сохранением
explicit/unknown keys и отклонением будущих схем; добавлена регрессия. Fingerprints
этих6owners обновлены после review. Это не FIELD полной резервной копии/restore.

### Review3.2.8 — изоляция необязательных каналов

Пересмотрены DiagnosticsActivity, LanTransferService, SystemFileDump,
VehicleEvidenceArchive, BackupDefaultsMigration. Новых storage owners/настроек
нет: прежний cache/exports, retention2, явный Download, partial manifest/ZIP.
Порядок/таймер/тексты не меняют backup adapters/roots. Root-probe и skip reason
пишутся только в приватную диагностику; никаких credentials/remote writes.
Defaults335…360→361 и same361 рассмотрены; explicit/unknown/effective сохраняются,
334/362 отклоняются. Runtime backup/restore FIELD OPEN, inventory лишь tripwire.


### Review3.2.7 — докачка QNX

Пересмотрены DiagnosticsActivity, LanTransferService, QnxFileReader,
VehicleEvidenceArchive, BackupDefaultsMigration. Прежний cache/exports,
retention2/явный Download, mutex/remote_commands/pairing сохранены. QnxExclusions
читает неизменяемый packaged resource (977fingerprints), не пишет настройки,
новый persistent cache/resume index не вводится. Режим полного повторения только
RAM. Пропуски с историческим SHA записываются в существующий TSV и не становятся
restore payload. Старые пользовательские архивы не удаляются. Native lstat/
readlink не пишет QNX. Новые metadata/logs остаются приватной диагностикой.
Defaults335…359→360 и same360 рассмотрены явно, keys/effective/explicit/unknown
сохраняются;334/361 отвергаются тестом. Settings/defaults/migrations форматов
не меняются. Fingerprints пересмотрены только после этого diff review.
Runtime backup/restore и новая докачка на машине FIELD OPEN.

### Review 3.2.6 / 208021359 — Android9 updater

Пересмотрен NatroUpdater: прежний cache/updates, временный APK удаляется при
отказе, candidate/progress остаются только RAM. Проверка архива запрашивает оба
certificate flags; trust pin/ключи/идентичности не меняются. Добавлены сообщения
в существующий ограниченный DiagnosticJournal, без новых файлов/настроек.
APK не импортируется из backup и перед installIntent повторно проверяется.
Legacy certificate/history не заменяют current signer. Новый storage owner
не появляется. BackupDefaultsMigration явно разрешает335…358→359 и same359,
сохраняет прежние effective defaults/explicit/unknown keys;334/360 отвергаются.
Тесты миграции добавлены; статический inventory не доказывает runtime restore.

### Review3.2.5 — уведомление режима вождения HUD

Новая пользовательская настройка `showDriveModeNotification` находится внутри
прежнего `hudPanelConfigJson`, schema6 не повышается (NAV_MAP marker сохраняется).
Существующий prefs adapter переносит весь JSON; explicit false round-trip
сохраняется. Отсутствующее поле получает true по запросу новой возможности,
HUD включается только прежним hudPanelEnabled. Остальные настройки/раскладка
не пересоздаются. Смена режима/таймер/подписка только RAM, после восстановления
первый sample молчит. Новых файлов/ключей/SDK identities нет.
Пересмотрены HudPanelSettingsActivity (прежние prefs/SAF font), HudCanvasView
(прежнее чтение внешнего шрифта); новый Canvas banner не читает ресурсов APK.
Проверки JSON/реального runtime и native-render добавлены; runtime полного
backup/restore на машине этим не сертифицирован.

### Review 3.2.5 / 208021358 — полный архив QNX и каналы связи

Требования17.10 15:21–15:25 заменяют прежний запрет массового download только
для явно выбранных QNX roots. VehicleEvidenceArchive — новый владелец временных
cache/exports Natro-vehicle-*.zip, manifest/queue/per-file spool; хранит два
последних архива, .part удаляется после завершения/ошибки. Это не managed backup
и не источник firmware restore. DiagnosticsActivity выбирает последний из двух
видов ZIP. Кнопка Download/Natro создаёт отдельную пользовательскую копию без
размерного лимита, не перезаписывает файлы и не очищает их автоматически.

QnxFileReader читает только обычные файлы выбранных roots; symlinks отклоняются
NOFOLLOW, special objects получают metadata, динамический /proc/PID не выбран.
Scope и точные ограничения live snapshot описаны в FULL_VEHICLE_ARCHIVE_RU.md.
LanTransferService использует прежние pairing/remote_commands и общий mutex.
Новый download grant — только RAM: случайная cookie256bit, HttpOnly/SameSite,
10min на начало HTTP-запроса, привязка к owner+export, отзыв pairing проверяется
во время передачи. В URL нет bearer/nonce. Диапазоны long, архив не грузится
в RAM Safari целиком. Grant не переносится/не восстанавливается из backup.
LanHttpServer ограничивает бездействие, а не длительность активной выгрузки.

Новых preferences/defaults/постоянных идентичностей нет. Явно разрешены
schemas335…357 →358 и same-schema358; старые effective defaults, explicit values
и неизвестные keys сохраняются. 334/359 отвергаются. Пересмотрены только владельцы
DiagnosticsActivity, QnxFileReader, VehicleEvidenceArchive, LanTransferService,
NatroSharedFolder, BackupDefaultsMigration и AdbTransport (новый GET-only entry
использует прежние transport/key storage, без новых идентичностей). Статический inventory не является
доказательством полного runtime restore на KX11.

### Review 17.10.2026 — дополнительные DIM evidence files

QnxFileReader добавляет девять точных путей из полученного namespace inventory:
конфигурацию DIM, display libraries/tools, статический PSD resource и текущий
QNX DIM_Slog.log. Чтение остаётся потоковым в прежний cache/exports spool/ZIP;
S_IFREG, два чтения, stat и локальные SHA сохранены. Меняющийся журнал получает
changed_during_read, сохранённые байты не объявляются атомарным снимком.
Новых managed roots, preferences, defaults, адаптеров или firmware restore нет.
Полный каталог не превращён в автоматический download произвольных /dev, /proc
или найденных файлов. InstrumentDisplayOwner использует только RAM-разбор;
SystemProcessEvent добавляет plus.monjaro в прежний allowlist журнала lifecycle.
Контракт cache/exports и архивная политика диагностики проверены; fingerprint
QnxFileReader обновлён после review этого diff. Runtime backup/restore не принят.

### Review 3.2.4 / 208021357

Явно разрешена миграция defaults335…356 →357 и same-schema357. Основные
effective defaults/ключи/типы не изменены: новые LAN flags в отдельном CE
namespace false/empty и installation-bound по review ниже. Материализация
сохраняет старые effective defaults, explicit values и неизвестные keys.
334/358 отклоняются; добавлен Robolectric-тест всех предшественников,
same-schema и отказа будущей схемы. Результат этого теста ожидает полного CI,
не объявляется проверкой KX11 restore. Fingerprint пересмотрен только для
изменённого BackupDefaultsMigration; остальные policies не изменены.

### Review 17.10.2026 — LAN trust, экспорты и updater (SOURCE, без APK/FIELD)

Проверены восемь изменённых/новых владельцев хранения. LanTrustStore открывает
CE `natro_lan_trust_v1` через BackupPreferences: `hashes` StringSet SHA-256 до
4 элементов (default empty), `auto_start` и `remote_commands` Boolean (false).
Commit синхронный в worker, ошибка закрывает доступ. Это локальная идентичность
и разрешение: BackupStorage boundStores архивирует импортированный XML целиком
в restored-device-records и сохраняет действующий локальный, либо удаляет
импортированный активный. Неизвестные keys остаются в архиве. Импорт не доверяет
чужому телефону, не включает сервер или ADB. Переустановка/очистка данных не
обещает сохранения доверия. Существующие namespace/defaults не изменены;
defaultsSchema нового APK потребует отдельного versionCode/migration review.

LanTransferService: входящие файлы остаются на прежнем пути; jobs/bearer/статус
экспорта только RAM, не являются настройкой и не повторяются после restore.
DiagnosticJournal/DiagnosticBundle: те же allowlists/журналы, только уникальное
имя временного cache/exports TXT/ZIP. Одновременный локальный экспорт не
перезаписывает удалённый. Исходные diagnostic files по-прежнему включаются в
полную копию; cache export не является резервной копией и не импортируется.
NatroUpdater: только cache/updates APK, candidate/progress в RAM; ни настроек,
ни токенов GitHub, ни автоматической установки из backup. APK перед каждой
установкой проверяется заново. Cache может очищаться системой; это явная ошибка,
не основание запускать другой файл.

Также рассмотрены уже опубликованные QnxFileReader (uint64 stat identities,
те же временные cache файлы) и InstrumentOemController (только описание
диагностической причины, прежние prefs/ownership). Их storage-политики не
изменились. Fingerprints обновляются после этой ревизии, не вместо неё.
JVM trust replay проверяет сохранение флагов, отзыв и отказ commit на doubles;
это не физический Android boot/restore и не сертификат полноты backup.

### Review3.2.3 — потоковый каталог QNX и снятие квот

QnxFileReader — новый обнаруживаемый storage-owner: временные qnx-work-*.part
для очереди и артефактов. Production Receiver создаёт их только в прежнем
приватном cache/exports; finally удаляет после упаковки/ошибки. Это временная
диагностика, не новый managed root, настройки, секреты или firmware restore.
Прерывание процесса может оставить временный cache-файл до очистки кэша;
он не считается завершённым ZIP и не предлагается для импорта. Архивирование
потоковое, но требует места одновременно под spool и ZIP; при ошибке записи
полнота не объявляется. SystemFileDump сохраняет retention2/явную выдачу ZIP.
DiagnosticsActivity меняет объяснение/прогресс, не defaults/постоянные ключи.
AdbTransport сохраняет RSA adb_key/adb_key.pub и endpoint; новый каталог
не пишет на QNX и не запускает команды/службы. Общий таймер dump отключён,
консоль60с и отдельные I/O deadlines/отмена сохранены.

BackupDefaultsMigration: явно рассмотрены335…355→356 и same-schema356;
ключи, форматы, effective defaults и приоритет explicit values прежние.
334/357 отвергаются новым тестом. Fingerprints этих5 owners обновляются
после данного review; runtime restore на KX11 этим не подтверждается.


### Review3.2.2 — выпуск wide mappings

Defaults/ключи/adapters не меняются. BackupDefaultsMigration явно разрешает
354 как источник,355 как цель;335…354→355 и same-schema355 рассмотрены.
Новый тест отвергает334/356. Fingerprint изменён после проверки совместимости;
прежние проверки explicit values сохраняются, runtime restore FIELD OPEN.

### Review16.10.2026 — lib64 и независимая попытка mappings

SystemFileDump меняет только README внутри существующего приватного ZIP.
Пути хранения, retention2, backup roots, defaults и адаптеры не изменяются.
QnxFileReader добавляет4 allowlisted файла и вторую ограниченную попытку
mappings в тот же экспорт; ожидаемый хвост и спорный ответ сохраняются как
hex в существующей trace. Эти данные остаются диагностикой, не настройками
и не источником восстановления firmware. Fingerprint SystemFileDump пересмотрен
после проверки diff; runtime backup/restore этим не сертифицируется.

### Review3.2.1 — QNX reader,16.10.2026

QnxFileReader не вводит persistent storage, preferences, секретов или adapters;
вывод остаётся в прежнем приватном диагностическом ZIP. BackupDefaultsMigration
явно добавляет353 как источник и354 как цель:335…353→354, same-schema354;
334/355 отвергаются. Defaults, ключи, типы, explicit/unknown значения сохраняются.
Пересмотрен fingerprint единственного изменённого storage-owner после проверки
контракта; runtime backup/restore на KX11 этим не сертифицируется.

### Review 3.1.9 — expanded graphics evidence

SystemFileDump сохраняет прежний cache/exports ZIP и retention2. GraphicsEvidence
не создаёт отдельного persistent storage: callback передаёт ограниченные metadata
и DLT ranges внутрь того же диагностического ZIP. Журналы могут содержать личные
данные; UI предупреждает, автоматической публикации/restore/активации нет.
DiagnosticsActivity добавляет только RAM user label, не preference/default.
QnxFileReader использует прежний транспорт и GET, не пишет на QNX; секреты и
RSA-файлы AdbTransport не меняются. BackupDefaultsMigration явно разрешает
335…351→352 при прежних keys/types/defaults;334/353 отклоняются. Пересмотрены
три изменённых storage owners (UI/export/migration); новый reader не владеет
новыми roots. Fingerprints обновляются после этой ревизии. FIELD restore OPEN.

### Review 3.1.8 — целевой graphics dump

SystemFileDump сохраняет прежние cache/exports ZIP и политику двух последних
архивов; новые files/metadata входят только в приватный диагностический экспорт,
не managed backup roots. DiagnosticsActivity меняет объяснение состава/600с.
AdbTransport использует прежние RSA-файлы/endpoint, не добавляет секретов или
настроек; новые операции только read-only qconn GET. Эти три storage owners
пересмотрены без изменения правил восстановления. BackupDefaultsMigration
явно разрешает335…350→351 с прежними effective defaults/explicit values;
334/352 отвергаются. Новых preferences/defaults нет. Fingerprints этих четырёх
владельцев обновляются после review. Runtime restore gate остаётся OPEN.

### Review 3.1.7 — источник заряда и мягкое скрытие OEM overlay

WidgetService сохраняет прежние два persistent low-battery latch и их правила
backup. Добавлена только RAM-строка диагностического последнего источника;
новых ключей/файлов/defaults нет. Точный источник влияет на срабатывание и
перевооружение предупреждения, а не на формат или перенос состояния.
InstrumentOemController сохраняет hide_oem_white_bar/oem_white_bar_owned и
прежнюю политику локального владения; AppOp ignore — внешний runtime effect,
не новое переносимое поле. Начальная запись заменяет старый deny, при выходе
по-прежнему allow. Изменений адаптеров/roots/секретов нет.
BackupDefaultsMigration явно добавляет рассмотренный источник349 и цель350;
335…349→350 сохраняет effective defaults и explicit values, неизвестная334 и
будущая351 отвергаются. Same-schema350 принимается как прежде. Fingerprints
обновлены у двух обнаруживаемых storage owners (controller/migration); WidgetService
дополнительно проверен как пользователь существующих preferences. Runtime backup/
restore на KX11 этим не сертифицируется.

### Review 3.1.6 — диагностика отказа QNX и настройки

BackupDefaultsMigration:335…348→349 допускаются явно, неизвестные334/350
отклоняются. Ключи, типы, defaults и алгоритм materialize не изменены.
SystemFileDump: добавлен bounded qnx-diagnostics.txt внутрь прежнего cache/exports
ZIP; это диагностический экспорт, не новый managed root. Firmware не восстанавливается
и автоматически не переносится в Download/Natro. Диагностика содержит только
служебный ответ, этап, allowlisted путь и счётчики, не бинарное содержимое файлов.
DiagnosticsActivity меняет только объяснение и вызов ограниченной dump-сессии:
180 секунд вместо60; обычная консоль остаётся60 секунд. AdbTransport использует
прежние RSA adb_key/adb_key.pub и тот же endpoint, открывает отдельный read-only
qconn stream на каждый разрешённый файл. Новых ключей, managed roots, секретов,
write-операций и адаптеров восстановления нет. Все четыре изменённых storage owner
пересмотрены; физический restore gate остаётся открытым.

### Review 13.10 — расширенный дамп и нижний градиент

Кандидат3.1.5/208021348: явно допускаются335…347→348, неизвестные334/349
отвергаются; typed defaults и пользовательские значения сохраняют прежний смысл.
BackupDefaultsMigration пересмотрен отдельно, добавлен тест допуска схем.

SystemFileDump/DiagnosticsActivity сохраняют прежний cache/exports и явную копию
в Download/Natro; добавляются только диагностические payloads QNX и UART context.
Новых managed roots, автоматического восстановления firmware и секретов нет.
AdbTransport сохраняет прежние RSA файлы, новый qconn транспорт не пишет на QNX.
Эти три storage-owner пересмотрены по указанному составу, а не ради scanner.
bottomFadeEnabled хранится в существующем NAV_MAP.options: отсутствующее=true
сохраняет прежнее поведение, false переносится вместе с полным JSON, copy и
mergeUserOptions. Namespace/схема документа неизменны. Test покрывает false при
миграции пресета и повторной сериализации. Внешний новый backup format не вводится.
SettingsEditSession меняет подписи/компоновку footer, не commit/rollback semantics.

### Review 13.10.2026 — отдельный системный дамп

SystemFileDump и DiagnosticsActivity используют только cache/exports/Natro-system-*
для явного read-only экспорта. Это чувствительные временные диагностические файлы,
не настройки и не восстанавливаемая прошивка. Два последних завершённых ZIP,
частичный .part удаляется при ошибке записи. Никаких новых preferences/defaults,
секретов, CE/DE данных или автоматических команд восстановления. Исходные системные
файлы не записываются. Эти два новых storage-owner пересмотрены; приватные исходные
бинарники не включаются в публичный Git. Полнота backup не переутверждается.

### Review 3.1.4 — номер схемы выпуска

BackupDefaultsMigration явно допускает335…346→347 при прежних ключах, типах и
defaults. Явные значения/неизвестные пользовательские ключи сохраняются; будущая
348 и неизвестная334 отклоняются. Добавлен Android migration test. Fingerprint
пересмотрен по этому изменению; физический restore gate остаётся отдельным.

### Review 13.10 — явный экспорт в Download/Natro и чтение с iPhone

NatroSharedFolder владеет только общей папкой Download/Natro: сервер читает прямые
обычные файлы, исключает ссылки, скрытые файлы и незаконченные .part. Список ID
только в RAM. Локальный явный экспорт создаёт уникальный .part, затем переносит
в новый ZIP без REPLACE_EXISTING; исходный приватный ZIP и пользовательские файлы
не удаляются. Общая папка не становится managed root настроек и не импортируется
автоматически вместе с ними. Это выбранный пользователем экспорт/обмен, не новый
источник секретов или настроек; содержимое требуется хранить/переносить отдельно.
LanTransferService сохраняет старый app-specific Natro-Incoming и его backup policy.
DiagnosticsActivity добавляет только явную копию cache/exports → Download/Natro.
Новых preferences, defaults, схемы, автостарта или сохранённых pairing secrets нет.
Fingerprint этих владельцев пересмотрен по указанным путям/политике, а не ради
зелёного scanner. Полнота аппаратного backup/restore этой проверкой не утверждается.

### Дополнение Review 3.1.3 / 10.10.2026 17:08 МСК

InstrumentOemController меняет только RAM lifecycle подписки и условие read-only
task probe. Имена hide_oem_white_bar/oem_white_bar_owned, DE namespace, defaults,
адаптеры и RuntimePreferenceWriter сохранены; новых данных нет. Пересмотрен один
fingerprint. ANCS WAL сохраняет тот же snapshot и обязательный commit/readback;
диагностика не экспортирует его содержимое и не изменяет формат/restore policy.

### Review 3.1.3 / 10.10.2026

BackupDefaultsMigration: явное335…345→346; defaults, документы и неизвестные
ключи прежние. MediaAutoResumeController сохраняет те же DE keys, target/token/
manual guard; меняются только ранний unlock gate и RAM-порядок dispatch.
AndroidCentralTransportV2 добавляет capability flags в прежнюю диагностику,
enrollment/SecretStore/файлы неизменны. Иконка хранит только последний Drawable
в карточке, не создаёт persistent cache. Пересмотрены три storage fingerprints;
это не сертификация аппаратной полноты backup/restore.


### Review 3.1.2 / 10.10.2026

BackupDefaultsMigration: явный переход335…344→345 без новых defaults или схемы
пользовательских документов; explicit/unknown значения сохраняются, будущие
версии запрещены. DIM owner только RAM/application context, не новое хранилище.
HUD block.XXXXXX — временные файлы прежней внешней служебной папки, не настройки;
при импорте не применяются. Allowlist и оригиналы системных файлов прежние.
HudLcaPatchActivity сохраняет тот же last-report.txt также при отказе shell;
путь, чувствительность и правила backup не меняются. Пересмотрены fingerprints
этих двух изменённых владельцев после ревизии, не как доказательство полноты.

### Дополнение review3.1.1, web app18:39

AutomationStateStore сохраняет прежние preferences/ключи/сериализацию; только
проверка длины icon допускает namespace phone-app: с bounded512 ANCS ID. Нового
хранилища/миграции нет; прежние значения читаются без изменения. Валидация обычных
полей не ослабляется. Owner пересмотрен, runtime backup-приёмка отдельно.

### Дополнение review3.1.1 после17:53

AndroidCentralTransportV2 меняет теперь и завершение proven GATT: точный таймер
ожидания disconnect, close+settle, сохранение lease при исключении. Все поля и таймер
только в памяти; enrollment records, SecretStore, ключи и восстановление не меняются.
Никакой GATT/timer не восстанавливается из backup. Повторно пересмотрен этот owner.
Предыдущее описание «только пассивная телеметрия» относится первому диагностическому
коммиту и заменено этим дополнением. TSR/Nav новые состояния также только в памяти.

## Review 3.1.1 / 09.10.2026

DiagnosticJournal добавляет только ограниченные архивные operations.log и
operations-hud.log в прежнюю diagnostics; эти файлы не являются настройками,
не запускают запись/команды при восстановлении и удаляются общей очисткой.
DiagnosticBundle экспортирует только фиксированный allowlist с прежней редактирующей
обработкой. HudLcaPatchActivity не меняет существующий last-report.txt, но пишет
этапы и отказ через диагностическую очередь; полный вывод ошибки туда не сохраняется.
AndroidCentralTransportV2 меняет только пассивную телеметрию и временную метку
ожидания disconnect; существующее enrollment-хранилище и восстановление не меняются.
BackupDefaultsMigration явно разрешает 335…343 → 344 без новых ключей/defaults;
неизвестные и будущие схемы по-прежнему отвергаются. Эти пять владельцев пересмотрены.
Статическая инвентаризация не является аппаратной приёмкой backup/restore.

## Review 3.1.0 / 08.10.2026

HudPanelSettingsActivity сохраняет boolean options.hideDuringVolume в существующем
документе каждого HUD-элемента; отсутствующее значение=false. JSON/copy/import
сохраняют options целиком. Новых namespaces и файлов нет. HudCanvasView только
читает эту настройку; состояние громкости остаётся временным и не экспортируется.
HudLcaPatchActivity сохраняет прежний last-report.txt; DiagnosticJournal удерживает
короткий структурированный отказ в прежнем incidents.log, без shell output/секретов.
DiagnosticBundle меняет только подпись возраста исторического action-tail.
BackupDefaultsMigration принимает335…342→343, сохраняет прежние defaults и запрет
неизвестных/будущих схем. Пересмотрены эти шесть владельцев; остальные fingerprints
не меняются. ANCS и Helper заморожены. Runtime/KX11 backup-приёмка отдельно.

## Ревизия 05.10 — HOME пассажира и главное меню

Preferences добавляет boolean passengerLauncherAutoStart в прежний основной DE
namespace, default false. Полный typed snapshot и PortableBackupDefaults получают
его автоматически; отдельного списка экспортируемых полей нет. Старые эффективные
значения/неизвестные ключи сохранены; добавлен явный переход 335…338 → 339 (3.0.6).
Новый отсутствующий ключ остаётся false, явное true сохраняется. Ни preview, ни
чтение/проверка архива не запускают HOME. Решение принимается один раз основным
процессом после unlock из durable application-context, не из черновика редактора.

SettingsHubActivity меняет выбор layout и пояснение Apply/Cancel, не свои файловые операции.
StatusWidgetApplication добавляет процессный запуск сервиса, crash/archive пути
не меняются. VehicleButtonController различает закрытие устаревшего reader и
реальный отказ текущего; namespace/buttons/policies не меняются. BackupDefaultsMigration
меняет только перечисленные допустимые схемы; пути/порядок materialize прежние.
Fingerprint этих владельцев пересмотрен по этой ревизии, не как доказательство
работы на машине или полноты фактического архива.

Дата: 03.10.2026. Основание: аудит 16.09 и требование пользователя автоматически
включать все новые параметры. Статус: подготовлены инвентаризация, защита от
непроверенных изменений источников хранения и контракт. Новый архиватор,
координатор записи и аварийное восстановление ЕЩЁ НЕ реализованы. Старый JSON
не стал полной копией. APK не собирался. Утверждение «всё восстановимо» запрещено
до прохождения перечисленных ниже испытаний.

## Граница полноты

Включаются все постоянные настройки Natro, вложенные документы целиком, значения
по умолчанию, ID, порядок, ссылки, все сохранённые варианты, пользовательские
ресурсы, доступные секреты и собственные данные нашего модуля Navigator.
27 имён preferences Natro и одно имя модуля Navigator перечислены в
[storage-inventory.json](storage-inventory.json). Список имён не равен списку
настроек. Каждый источник экспортирует все ключи с исходным типом, а не вручную
отобранные параметры. Новое поле документа сохраняется вместе с документом.
Неизвестные поля не отбрасываются при проверке и преобразовании.

Сохранение исходных байтов документа само по себе не доказывает его пригодность:
каждый действующий декодер должен иметь строгий проверочный режим, который
сообщает о пропуске, fallback, дубликате ID или замене defaults. Например,
LauncherBackdropStore.load сейчас пропускает непригодные элементы и очищает
результат при ошибке; такой путь нельзя использовать как доказательство полноты.

Системные разрешения, Bluetooth-bond, Android HOME, AppOps и действительность
внешних токенов не гарантируются архивом приложения. Их сохранённое описание
и повторная проверка обязательны. Чужие очереди команд/идентичности не активируются.
Состояния сторонних приложений, включая частные данные Яндекса, не входят в
обещание «все настройки Natro». Отчёт показывает эту границу до восстановления.

## Автоматическое включение новых данных

1. Единый интерфейс постоянного хранилища принимает namespace, schemaVersion и
   типизированные значения. Все новые ключи попадают в архив автоматически.
   Неизвестное значение или тип — ошибка, не пропуск. Секретность всего архива
   обязательна: новое поле не должно случайно оказаться в незашифрованном JSON.
2. У ресурса есть категория: постоянная настройка, переносимый секрет,
   привязанное к установке состояние возврата, архивный журнал или временный кэш.
   Добавление постоянного параметра не требует изменения экспортного списка.
   Изменение смысла/формата требует версии и миграции, даже если поле уже попало
   в архив автоматически.
3. Существующие хранилища подключаются адаптерами без переименования текущих ключей.
   У каждого адаптера строгие snapshot/validate/stage/readBack и правила активации.
   Нельзя временно считать новую область включённой только из-за записи в реестр.
4. Управляемые пользовательские файлы включаются рекурсивно. URI импортируется
   как файл с собственной ссылкой архива; ссылка на исходный документ недостаточна.
5. Проверка исходников tools/check_backup_inventory.py отслеживает новые,
   изменённые и удалённые владельцы хранения во всех production Java/Kotlin
   модулях. Изменение requires review; автоматического обновления baseline нет.
   Это сигнал для ревизии, НЕ доказательство исчерпывающего анализа: native-код,
   reflection, новые API и команды shell требуют отдельного контроля.
6. При создании копии дополнительно инвентаризируются фактические области CE/DE:
   shared_prefs, files, no_backup, databases, app-specific external storage,
   зарегистрированные общие каталоги и URI. Каждая находка получает политику.
   Неучтённый объект блокирует статус полной копии; его нельзя молча пропускать
   или автоматически активировать при восстановлении.
7. Не исключать файлы по одному расширению .tmp/.bak: такой файл может быть
   единственным оригиналом или частью незавершённой операции. Решает владелец.

## Файловые группы и внешние владельцы

| Группа | Обязательное действие |
|---|---|
| user_presets | Все файлы, названия, порядок при наличии; отделить личный снимок от визуального профиля |
| adb_key / adb_key.pub | Зашифрованный архив пары, проверка соответствия; отдельно проверка авторизации сервера |
| APNs metadata + .p8 | Строгая расшифровка с имеющимся Keystore, экспорт секрета, повторное шифрование новым локальным ключом |
| MQTT/Sprut/HA и Intent | Все секреты и определения правил; никакого исполнения при проверке |
| spruthub_catalog_v1.json и MQTT catalog | Метаданные/связи сохраняются, показания не считаются свежими |
| ANCS-icons | Каталог и фактические значки из выбранного внутреннего/общего места |
| customFontUri | Байты шрифта, тип/размер/хеш, перепривязка URI; недоступность — неполнота |
| Natro-Incoming | Завершённые файлы; незавершённые передачи явно отмечены, не выдаются за целые |
| diagnostics | Отдельная архивная часть; active marker не возобновляет запись/команды |
| navigation_graphics, artwork, runtime HUD | Кэш/диагностика с явной политикой, не активное состояние |
| natro_floating_window_v3 | Собственная геометрия окна Navigator через согласованный протокол снимка |
| MediaInputPatch.PATH + .natro-backup | Внешний системный патч и оригинал: учёт доступности/хеша; обычное восстановление их не устанавливает |
| HUD/LCA patch | После внедрения: оригинал, версия/хеш, выбранный режим и журнал операции; отдельное применение |

Последние две строки нельзя подменять сохранением checkbox. Пользователь
подтвердил, что приложенный HUD/LCA-патч скрывал машинку на его автомобиле;
это подтверждение эффекта на его машине, а не универсальная совместимость.

## Значения по умолчанию и типы

Хранить одновременно явно записанный набор и эффективный снимок настроек с
версией схемы/defaults. Отсутствующий ключ отличается от явного false/0/пустой
строки. После обновления прежний эффективный выбор сохраняется либо изменение
показывается в плане миграции. Схема 03.10 принудительно переводит HUD/CLUSTER
в ночь: это объявленная миграция, а не побитовое совпадение со старым архивом.

Boolean, int32, int64, float32, String и StringSet маркируются явно. Long со
значением 1 не превращается в Integer. Float хранится без потери битового
представления. Порядок StringSet незначим, порядок массивов/панелей значим.
Unicode, пустые значения и неизвестные старые ключи сохраняются. Неизвестная
будущая схема не активируется. Удалённое поле остаётся в исходном архиве.

## Согласованный снимок и применение

Снимок требует координации всех писателей и процессов, а не простого обхода
каталогов: flush pending writes, граница ревизии, блокировка изменений на короткое
время или согласованное поколение. Неостанавливаемый писатель делает снимок
непроверенным. Внешний Navigator участвует в том же протоколе; отсутствие модуля
не замалчивается. Старые настройки читаются через адаптеры, без запуска сервисов.

Восстановление: расшифровать → проверить манифест/состав → развернуть отдельно →
строго декодировать/мигрировать → сравнить с ожидаемым результатом → создать и
проверить точку возврата → переключить поколение → проверить чтение → запустить
разрешённые службы. Не выполнять прошлые команды/ADB/патчи и не запускать музыку
как побочный эффект импорта. Все listeners до активации изолированы.

Нельзя обещать атомарность простого набора SharedPreferences.commit(). Для
согласованного переключения нужен общий корень поколений/указатель и перевод
всех читателей/писателей на него либо журнал транзакции с доказанным recovery.
Замена XML под живым SharedPreferences оставляет старый RAM-кэш и не подходит.
Аварийный экран должен открываться до обычных служб и уметь выбрать предыдущий
проверенный набор. Патчи системных библиотек не часть этой транзакции.

## Формат и проверка сохранения

Переносимый зашифрованный контейнер содержит манифест версий, разделы с исходными
типами, файлы, сведения об исходной установке и список исключений/ограничений.
Пароль/ключ восстановления независим от единственного Keystore магнитолы.
Аутентификация покрывает манифест и данные; формат/KDF/лимиты должны пройти
отдельную проверку совместимости Android 9 и тестирование повреждений.

После сохранения закрыть поток и повторно открыть именно внешний файл через
провайдер. Проверить расшифровку, каждый файл и полноту восстановления на чистом
назначении. Share-sheet не доказательство сохранения. До начала проверить
свободное место для staging, архива и точки возврата. Не хранить пароль в логах.
Защита импорта: ограничения размера/числа файлов/распаковки/глубины JSON,
запрет path traversal, абсолютных путей, symlink и дублирующихся путей/ключей.

## Отчёт и критерии готовности

Статусы отдельно: файл сохранён и перечитан; состав полный/неполный; восстановление
данных проверено/не проверено; подключения требуют проверки. Один общий зелёный
индикатор не должен скрывать отсутствие секрета, шрифта или Navigator-блока.
Показывать пользовательские названия разделов и конкретные отсутствующие данные.

Обязательные испытания до принятия нового механизма:
- Пустое назначение с новым локальным ключом; все настройки, пять вариантов
  приборки, сценарии/Intent/кнопки, ссылки, порядок и файлы сравниваются целиком.
- Новый произвольный параметр и файл автоматически входят в копию и возвращаются.
- Новое непокрытое хранилище блокирует полноту; новый модуль требует адаптера.
- Ошибки секретов различаются с отсутствием: текущий APNs.load возвращает null
  и при повреждении; SecretStore может вернуть пустую строку. Для архива нужны
  строгие методы, запрещающие такую подмену результата.
- Неверный пароль, повреждение, нехватка места, ошибка commit, недоступный URI,
  незавершённая передача, отсутствующий Navigator, параллельная запись.
- Прерывание процесса на каждой стадии; после запуска целое старое или целое
  новое состояние, никакого смешанного набора и повторного исполнения команд.
- Старый JSON импортируется только как явно неполный источник с предварительным
  планом; отсутствующие разделы не удаляются. Профили меняют лишь визуальную область.
- Android-тесты CE/DE, Keystore, lifecycle, нескольких процессов, URI и recovery.
  Затем отдельно KX11. JVM/source проверки не заменяют аппаратное испытание.

Подготовка контракта и пять тестов исходного реестра завершены. Все перечисленные
испытания реального нового архива пока OPEN. Нельзя переименовывать их в пройденные
на основании совпадения хешей исходников или количества зарегистрированных мест.

## Дополнение 03.10 — пользовательские иконки и желаемые загрузки

Новый постоянный ресурс files/phone-icon-overrides целиком включается в будущую
полную копию: catalog.json и все соответствующие PNG; пользовательский приоритет
не должен теряться. ANCS-icons/catalog.json теперь содержит source_url; отдельный
automaticDownloadManifest содержит полный перечень ранее найденных приложений.
Нужно сохранить и перечень, и доступные автоматические файлы. После активации
восстановления очередь недостающих загрузок запускается без новых уведомлений.
Без сети остаются записи для повторной попытки; свои отсутствующие файлы означают
неполноту. Подробнее: ../PHONE_NOTIFICATION_ICONS_RU.md. Runtime backup ещё OPEN.

Ревизия scanner: добавлено обнаружение openInputStream; это дополнительно выявило
LiveActivityApnsSettingsActivity (входной .p8), чтение импорта SettingsHubActivity
и чтение графики MediaBroadcastRepository. Это существующие пути импорта, их
назначения уже описаны; импортёр и хранилище новых значков добавлены отдельно.

## 03.10.2026 — пассажирские панели

Все passengerPanel*, passengerFavorites*, passengerAllApps* и
passengerSystemAppsDefaultApplied принадлежат существующему основному prefs.
Включать динамические документы избранного, включая сохранённые после удаления
из коллекции, новые scope PASSENGER внутри сценариев и эффективные defaults.
Никаких новых исключений. Локально проверен JSON round-trip новых значений;
общая полнота архива от этого не считается доказанной. Активация UI только после
успешного завершения восстановления. Изменённые PresetsActivity/SettingsHubActivity
добавляют пересогласование пассажирской службы; формат источника не меняют.

## 03.10.2026 — отдельный HOME пассажира

Ревизия Preferences: новый профиль автоматически отображает собственные launcher*
ключи в passengerLauncher.* в том же DE preferences. Глобальные player/auto-resume
и system-bar политики сохраняют старые ключи. Defaults собственного HOME совпадают
с основным; данные основного профиля не копируются и не перезаписываются.
Профильный migration marker и legacy snapshot также раздельны; пассажирский запуск
не потребляет перенос основного launcherClimateConfigJson в floatingClimateConfigJson.
Архивировать все новые ключи, неизвестные будущие параметры и документы целиком,
включая TapAction.PASSENGER_HOME и сценарный scope PASSENGER_LAUNCHER. Это добавочные
значения существующих документов; старые значения и ID не переименовываются.
JVM проверяет типы, независимость, существующий JSON round-trip и этот случай
миграции. Изменение fingerprint Preferences принято после этой ревизии; ни оно,
ни тест JSON не закрывают общий gate полного runtime backup/restore.

## Реализация 3.0.2: ревизия владельцев хранения

Новые BackupFiles/Archive/Transaction/Maintenance/Storage и FullBackupActivity
владеют только зашифрованным экспортом, приватным staging и журналом
DE/no_backup/natro-backup. Последний исключён из рекурсивного снимка во избежание
самокопирования; исходные rollback поколения сохраняются отдельно. Рекурсивные
CE/DE namespaces включают новые пользовательские файлы и типы автоматически.
PortableBackupSecrets экспортирует расшифрованные секреты только внутрь
зашифрованного контейнера, PortableBackupDefaults читает defaults без записи.
RuntimeSnapshotPreferences получил явный flush; bootstrap проверяет журнал до
контроллеров. Старые telemetry/startup snapshot при импорте архивируются как история.
SettingsAppearance хранит natro_settings_ui_v1 (theme/textSp), автоматически
включаемое typed-адаптером. Остальные изменённые редакторы получили общий UI-host,
ключи и defaults их панелей не изменены. HudLcaPatchActivity сохраняет только отчёт
в files/hud-lca-patch; системные оригиналы остаются отдельным внешним владельцем.
NavigatorBackupBridge владеет только natro_floating_window_v3 и своим AtomicFile
журналом; FloatingWindowController останавливает запись геометрии на период операции.
Новый протокол не читает и не экспортирует частные данные Яндекса.

Статус реализации/испытаний уточняется по результату Android CI. Исторические
утверждения «ещё не реализовано» выше относятся к состоянию до команды собирать.
Сверка fingerprints ниже выполнена после этой ревизии, а не заменяет проверку
декодеров, Keystore, URI, crash recovery и устройства KX11.

Ревизия 04.10: Navigator считает AtomicFile .bak частью незавершённой транзакции,
схема окна и defaults не меняются. Maintenance отвергает процесс без имени вместо
неопределённого доступа. Typed-адаптер запрещает неявное приведение JSON типов;
это ужесточение проверки формата 1 до первого выпуска. Новых исключений нет.

Точка отката теперь связывает снимок участника Navigator с UUID конкретного
файлового поколения. Отдельный общий navigator-rollback.json не используется: он
мог рассогласоваться при повторном откате. Новые generation metadata остаются
в исключённом maintenance-каталоге; экспортируемые данные и defaults не изменены.

### 04.10 — черновики редакторов и журнал «Применить»

SettingsPreferences не переименовывает ключи и не переносит XML. Черновики находятся
только в памяти: существующие runtime-читатели получают временное превью, а рабочие
SharedPreferences меняются по явному «Применить». InstrumentPanelStore сохраняет
свои прежние DE namespace и поля; вложенные изменения включаются в родительский
черновик. Поздние callbacks закрытого/пересозданного редактора отвергаются.

SettingsApplyJournal использует существующую исключённую область
DE/no_backup/natro-backup/settings-apply-v1.json и тот же maintenance.lock. Перед
изменением рабочего набора записываются типизированные старые/новые значения только
затронутых ключей; PREPARED восстанавливает старые значения, APPLIED сохраняет новые.
Отсутствие ключа не подменяется false/0/пустой строкой. Recovery запускается до
контроллеров и перед снимком backup; XML живого SharedPreferences не заменяется.
Неожиданное значение/схема блокирует восстановление, не угадывается и не теряется.
Постоянные темы, размер текста, выбранные разделы и прокрутка остаются в прежнем
natro_settings_ui_v1 и включаются целиком. Шрифты пользовательских панелей не меняются.
Это ревизия политики новых владельцев, не заявление о пройденном crash/KX11 gate.

Recovery журнала Apply выбирает CE через application context и DE через
createDeviceProtectedStorageContext, без скрытого Android API. Приложение с DE
в качестве default context отвергается явно, как в BackupStorage. Имена, типы,
defaults и формат журнала не изменены. HUD/LCA сохраняет тот же last-report.txt;
новые сообщения ошибок не означают наличие резервного оригинала на устройстве.

FIELD-006: встроенный LocalImagePicker только читает выбранный PNG/JPEG; исходная
папка/URI не становится постоянной зависимостью и не архивируется целиком. Итоговые
байты по-прежнему нормализует PhoneIconImporter и сохраняет прежний override-store
files/phone-icon-overrides. Отказ/отмена выбора ничего туда не записывает. Новых
ключей, defaults или формата каталога нет; общая полнота backup остаётся OPEN.

### 04.10 — ревизия продолжения и выбор архива без DocumentsUI

Сверены владельцы с последней принятой inventory-ревизией 25bef97:

| Владельцы | Данные / решение |
|---|---|
| Preferences, InstrumentPanelStore | Прежние DE names/keys/types; SettingsPreferences направляет изменения в RAM-черновик, затем в явный Apply. Новых defaults и миграций нет. |
| SettingsApplyJournal, BackupMaintenance | Типизированный журнал Apply и recovery до снимка в уже исключённом DE/no_backup/natro-backup. Никакого нового исключения постоянных настроек. |
| HudPanelSettingsActivity | Общий черновик и preview, deferred внешние команды по root Apply; имена документов и defaults прежние. Ответы команд используют application context. |
| LiveActivityApnsSettingsActivity, PhoneConnectorSettingsActivity | Общая оболочка диалогов; пути .p8, шифрование, назначения и формат сохранённых полей не менялись. |
| SettingsAppearance, SettingsHubActivity | Навигация по вложенным формам, выделение/прокрутка; прежний natro_settings_ui_v1, без новых исключений. |
| HudLcaPatchActivity | Прежний files/hud-lca-patch/last-report.txt; различение ошибок UI не доказывает наличие системного оригинала. |
| LocalImagePicker | Читает выбранное изображение; полный источник/папка не включаются в архив, нормализованный override сохраняется прежним импортёром. |
| FullBackupActivity, BackupFilePicker, BackupLocalFiles | Внешний зашифрованный экспорт в Natro-Backups выбранного носителя и чтение выбранного .natrobackup. Это выход архиватора, вне managed roots, без рекурсивного включения прошлых копий. |

Встроенный выбор используется при отсутствии системного DocumentsUI. Экспорт
не предлагает app-specific каталог, удаляемый вместе с приложением. Чтение папок
в фоне ограничено 20 000 записей; канонические пути не выходят за выбранный корень.
CREATE_NEW запрещает перезапись старой копии и конечной символической ссылки;
подмена каталога Natro-Backups ссылкой отвергается. Перед экспортом по-прежнему
проверяется расшифровка приватного архива, после записи перечитываются внешние
байты и сравнивается SHA-256. Частичный локальный файл удаляется при ошибке;
невозможность удаления остаётся ошибкой, а не успешным сохранением.

Ввод пароля, выбор файла и его проверка не применяют восстановление. Отмена и
отказ разрешения очищают ожидающий пароль; результат чтения закрытого диалога
игнорируется. Формат/defaults/ключи не изменены. Текущий validate по-прежнему
отклоняет архив другой defaultsSchema; совместимость между версиями требует
отдельной миграции и не заявляется этой ревизией. Полнота runtime-снимка,
Keystore, участие Navigator и аппаратное восстановление KX11 остаются OPEN.

В этой же ревизии SettingsAppearance корректирует только цвет подписи
CompoundButton в теме настроек; пользовательские renderers исключены прежним
PREVIEW_TAG. HudLcaPatchActivity блокирует запись до полного подтверждения
совместимости; путь/назначение last-report.txt и внешний оригинал не меняются.
Новых namespaces, ключей, defaults или экспортных исключений эти изменения не вводят.

### 04.10 — результат проверки HUD/LCA в общем журнале

HudLcaPatchActivity добавляет к уже существующему DiagnosticJournal этап, exit,
truncation, режим и класс ошибки. Источник/назначение last-report.txt, системные
оригиналы и политика их восстановления прежние; shell output в общий журнал
не копируется. Fingerprint этого владельца пересмотрен по этому изменению.


### 04.10 — черновики подключений и полный путь копии, кандидат 3.0.4

Эта ревизия заменяет приведённое выше ограничение «только одна defaultsSchema»
и статус отсутствия runtime-адаптера; прежние записи сохранены как история.
Схемы 3.0.2/208021335 и 3.0.3/208021336 явно принимаются версией 3.0.4/208021337.
Старые отсутствующие main/passenger keys материализуются из declaredMainDefaults;
явные и неизвестные значения имеют приоритет, новые поля получают свои defaults.
Неизвестная/будущая схема и несовпадение sourceVersionCode/defaultsSchema запрещены.
Форматы документов, namespace, значения defaults и пути действующих настроек
этой ревизией не переименованы. PortableBackupDefaults исправляет Object-методы
изолированного proxy: сбор defaults больше не падает при регистрации в WeakHashMap.

Ревизия владельцев хранения перед обновлением fingerprints:

| Владельцы | Данные и политика |
|---|---|
| Preferences, RuntimeSnapshotPreferences, StartupWorkCoordinator, AutomationStateStore, AutoHoldStateRepository, ScreenReservationStateStore, DriveModeSettings, InstrumentPanelStore/InstrumentOemController | Все прежние CE/DE имена и типы. Открытие через BackupPreferences сохраняет runtime-снимки/историю и добавляет общий барьер записи. |
| MediaAutoResumeController, MediaPlaybackHistoryStore, NavigationCollectionDemand, MqttShortcutCatalogStore, PackageReplaceBleRecoveryGate, LiveActivityProvisioningStore, Geely HudModeFallbackStore/BootReceiver | Та же замена способа открытия; defaults/назначения не изменены. Исторические таймеры и показания не становятся свежими. |
| servicemode AppsToHideStorage/ConnectionStorage/ExcludeAppsStorage/NatroSelfVisibility/PinStorage/ServiceModeJournal, shell ConnectionStorage | Прежние endpoints/PIN/журналы владения; барьер без переименования. Правила устройства и запрет считать endpoint разрешением прежние. |
| ButtonRouteRestorer, VehicleButtonController, MediaButtonController, новый ButtonSettingsDraft | Существующие vehicle_buttons/media_buttons целиком; UI пишет черновик, Apply обновляет только затронутые настройки runtime. drive.selected и другие независимые записи сохраняются. |
| PhoneConnectorSettingsActivity, LiveActivityApnsSettingsActivity, ApnsCredentialStore | Те же поля телефона и CE metadata/APNs blob; ввод не меняет связь. Ключ и метаданные фиксируются вместе по root Apply, отмена не удаляет исходный файл. |
| SettingsApplyJournal, новый SettingsFileChange | Schema 2 принимает schema 1 при recovery. Журнал хранит до 64 малых частных ресурсов вместе с touched preference keys. APNs payload в журнале уже зашифрован, plaintext туда не попадает. Все paths предварительно проверены, maintenance-root запрещён. |
| SettingsAppearance, BackupPreferences, BackupMaintenance | Прежние настройки вида; реестр открытых stores включает ещё не созданные XML. Общий барьер удерживается до остановки процесса, ошибки снимают его. Прямой обход барьера в новом production-коде блокирует source gate. |
| BackupStorage, BackupDefaultsMigration, BackupExternalState, FullBackupActivity | Перенос всей файловой области и строгих typed keys; явная миграция старых defaults. Только известные внешние пути патчей читаются для availability/size/SHA-256; доступные оригиналы копируются в ce_files/restored-system-originals с хешем в имени. Они никогда не устанавливаются в системный путь при импорте. Недоступность/символьные ссылки отмечены явно. |

RuntimePreferenceWriter перед общим барьером сбрасывает принятую очередь;
поздние события удерживаются отдельно, при неудаче обслуживания очередь продолжается.
RuntimeSnapshotPreferences checkpoint выполняется до захвата общего барьера,
чтобы не инвертировать порядок diskLock/write-lock. Фактические процессы затем
останавливаются прежним протоколом same-UID/lease; snapshot сверяет состав и хеши.
Отсутствие DocumentsUI для иконок и архивов покрывает ранее добавленный выбор файлов.

APNs encryption теперь получает случайный IV от Cipher/Keystore, а не передаёт
свой IV при randomizedEncryptionRequired. При удалении удаляются файл и метаданные;
AES alias без APNs signing key сохраняется для возможного rollback зашифрованного
поколения. Путь .p8 и версия encrypted blob остаются прежними. Keystore-адаптер
полной копии переносит секрет и шифрует его новым локальным ключом.

После restore отдельный локальный маркер запрещает автоматический повтор
системных операций MEDIA/SRC/VA/DM/POWER/STAR из импортированных flags. Параметры
не стираются: каждый маршрут снова допускается только после его явного успешного
применения. Ручной запуск музыки не снимает этот запрет. Маркеры проверки находятся
в уже исключённом maintenance-root и сбрасываются новым восстановлением.

LOCAL: исполняемые проверки охватывают ключ+metadata на каждом durable boundary,
удаление/ошибку/conflict, отмену/вложенные ресурсы/старый экран, новые namespaces,
очередь runtime, типы/Unicode/неизвестные значения, миграцию defaults, SHA-256
системного оригинала и отсутствие записи в исходный системный файл. В полном
archive -> decrypt -> validate -> stage -> apply тесте исходные Keystore-ключи
удалены: секреты, APNs, CE/DE файлы и URI восстановлены под новыми тестовыми ключами.
Ключи тестового AndroidKeyStore находятся только в памяти; AES-GCM и EC выполняет
JCE. Это не приёмка аппаратного Keystore/согласования процессов/IPC Navigator на KX11.
Прежние JVM crash-recovery/participant-проверки сохраняются. Финальный CI и
физическое восстановление учитываются отдельно, статический inventory не служит
сертификатом полноты данных на конкретной магнитоле.

## 04.10.2026 — ревизия диагностики 3.0.5

Проверены изменённые владельцы хранения: DiagnosticJournal, ActionRecorder,
PhoneConnectionJournal, StatusWidgetApplication, FullBackupActivity,
SettingsApplyJournal, InstrumentOemController и VehicleButtonController.
У последних четырёх изменены только диагностические точки; prefs, WAL, секреты,
порядок применения, права, vehicle setters и восстановление не расширены.

Новые journal-hud.log, incidents[-hud].log и crash[-hud].log относятся к
существующей архивной группе files/diagnostics. После restore они остаются
архивными свидетельствами и не активируют команды/идентичности. Действующая
action-session marker по-прежнему локальная; журнал событий имеет producer time
и отдельную sequence сессии, рабочий формат JSONL совместим (добавлены поля).
DiagnosticFileSnapshot — ограниченный читатель полных строк, не новый storage.
DiagnosticBundle создаёт только временный cache/exports/Natro-diagnostics-*.zip
из явного списка диагностических файлов; настройки, WAL, APNs, ключи и backup
архивы в него не включаются. Это отдельный отчёт, не полная резервная копия.
При перегрузке/отказе диска утраты отражены счётчиками, атомарность снимка двух
процессов не обещается. Для HUD экспорт явно сообщает отсутствие flush-барьера.

3.0.5 не меняет эффективных defaults. defaultsSchema следует versionCode;
после проверки добавлен разрешённый переход 208021337 → 208021338, сохранены
ранее рассмотренные 335/336. Неизвестные будущие версии отклоняются. Изменения
fingerprint внесены после этой ревизии; аппаратные backup gates остаются OPEN.


## Review 3.0.7 / 06.10.2026

Проверены изменённые владельцы AdbTransport, InstrumentOemController и
ButtonRouteRestorer. Новых ключей/preferences/файлов пользователя, defaults,
миграций и адаптеров нет: RSA adb_key/adb_key.pub и их правила остаются прежними;
hide_oem_white_bar/oem_white_bar_owned и сохранённые disable_default читаются и
пишутся прежними адаптерами. Streaming shell не создаёт временных файлов на машине.
Новые очереди, поколения, наблюдённый DIM priority и счётчики существуют только
в RAM и не являются переносимыми настройками. Fingerprints обновлены после этой
проверки, не в качестве доказательства runtime backup/restore.

## Review 3.0.8 / 07.10.2026

AdbTransport сохраняет прежние adb_key/adb_key.pub и адаптеры; исходник AdbCrypto
теперь включён из прежней зависимости1.3 и пишет ровно переданные файлы, новых
roots/ключей нет. HudLcaPatchActivity сохраняет прежний last-report.txt, добавляет
этап диагностики. AndroidCentralTransportV2 меняет только lifecycle mapping.
HudRuntimeStatusStore пишет прежний DE hud-runtime-status-v1.txt одним асинхронным
писателем, с заменой ожидающего snapshot. Это прежняя исключённая runtime-диагностика,
не активируемая после restore; пользовательских данных в очереди нет.
BackupDefaultsMigration явно разрешает рассмотренные335…340→341 при неизменном
формате/defaults3.0.7. При переносе сохраняются effective defaults и explicit keys;
будущие/неизвестные схемы отвергаются. Fingerprints пересмотрены для этих шести
владельцев; статический inventory не подтверждает аппаратное восстановление.

## Review 3.0.9 / 07.10.2026

PackageReplaceBleRecoveryGate использует прежние DE namespace и markElapsed.
Ранняя проверка PackageInfo не вводит ключей; duplicate broadcast не продлевает
процессный барьер. Метка остаётся монотонным временным состоянием, прежний отказ
при reboot/stale сохранён. InstrumentOemController добавляет read-only task probe
и RAM-флаги, прежние hide_oem_white_bar/oem_white_bar_owned и адаптеры сохранены.
BackupDefaultsMigration принимает рассмотренные335…341→342 при прежних defaults
и формате; новые/будущие схемы запрещены. Пользовательские иконки/каталоги не
меняются: renderer только читает их в фоне. Пересмотрены fingerprints именно
этих трёх storage owners; это не доказательство полного runtime restore.


## Review 2026-10-14 — full composition, slog2 и proc trace

Пересмотрены DiagnosticsActivity, SystemFileDump и AdbTransport по diff.
DiagnosticsActivity передаёт лимит вывода через новый Shell adapter; preference,
defaults и места сохранения не меняются. SystemFileDump добавляет bounded entries
в тот же cache/exports ZIP (retention2); исходные системные файлы и восстановление
не затрагиваются. AdbTransport добавляет одно GET-соединение для существующих
slog2; RSA adb_key/adb_key.pub и endpoint прежние. Новых storage owners, managed
roots, persistent settings, секретов и defaults migration нет. Fingerprints
обновлены только у этих трёх рассмотренных owners. Runtime restore gate OPEN.


### Review 3.2.0 — версия defaults

BackupDefaultsMigration явно допускает335…352→353 с прежними keys/types/defaults.
Неизвестная334 и будущая354 отвергаются; тест проверяет перенос explicit values.
Новых settings и storage roots нет; fingerprint migration пересмотрен.
Аппаратная приёмка restore остаётся OPEN.


## Review18.10.2026 — DimUartCapture / DimUartRecording

Пересмотрены DiagnosticsActivity и два новых storage owners.
files/diagnostics/dim-uart/session-* содержит только архивные свидетельства:
metadata/state/terminal/uart.log; не prefs, не executable queue. На старте нет
чтения marker для запуска: восстановленные данные не активируют ADB/команды.
Прежняя группа files/diagnostics включается рекурсивно в архив по действующему
контракту; новых adapters/keys/defaults/migrations нет. Макс3×64МиБ, ручное
удаление. cache/exports Natro-dim-uart-* хранит2ZIP; в restore payload не входит.
Экспорт блокируется активным сбором; symlink не читается. Transport ключи прежние.
Fingerprints обновлены только после этого review. Runtime backup FIELD OPEN.


## Review3.3.3 — defaults и непрерывный журнал DIM

Разрешён переход335…365→366 при прежних keys/defaults. Same366 сохраняет XML,
explicit/unknown/effective значения сохраняются;334/367 и source/schema mismatch
по-прежнему отклоняются. Добавлена отдельная regression333, прежние тесты
сохранены. Пересмотрен fingerprint только BackupDefaultsMigration после review.
Запись DIM использует ранее рассмотренную архивную diagnostics, не автозапуск
после restore. Физическая приёмка backup/restore OPEN.


Review24.10: media_like/navigator_alice — два новых значения существующего
shortcut target, без новых prefs/files/defaults. LauncherShortcutStore хранит
их прежним JSON, полный adapter сохраняет неизвестные/новые target. Проверены
изменения LauncherMediaController и LauncherHomeSurface: новый путь вызова,
новых persistent данных нет. Runtime backup FIELD OPEN.

Review3.3.7: разрешён явный переход335…369→370 при прежних keys/types/defaults.
Тест проверяет effective/unknown values и отклонение334/371; предыдущие тесты
сохранены. Fingerprint обновлён только BackupDefaultsMigration после review.
Новые actions сохраняются прежним shortcut JSON. Runtime restore FIELD OPEN.


Review3.3.8: MediaAutoResumeController добавляет только отмену RAM-продолжения
музыки после ручной команды; его prefs/keys/defaults/boot policy не меняются.
Alice request/session tokens и таймер2s — толькоRAM, не backup/restore state.
BackupDefaultsMigration335…370→371 и same371 рассмотрены: explicit/effective/unknown
сохранены,334/372 отклоняются. Новая отдельная regression, прежние сохранены.
Fingerprints пересмотрены только этих двух owners после diff review.
Статический inventory не является FIELD полной резервной копии/restore.

Review BOOT-338: yandexReceiverAttempts(int,0) добавлен в прежний
launcher_media_auto_resume_state, reset при новом capture/plan; не разрешает
восстановление старого plan/foreign token. Общий prefs adapter включает ключ;
историческое runtime state после restore не запускает команды. Остальные
ключи/defaults/target/manual guard прежние. LauncherHomeSurface/MediaResumeCommand/
Browser resolver не добавляют storage roots. Fingerprint MediaAutoResumeController
пересмотрен повторно по diff; FIELD backup OPEN.


Review3.3.8 CI40094274695: migration regression выявила отсутствующий source370
в явном allowlist (target371 уже был). Добавлен только335…370→371, формат/keys
не меняются, будущие схемы по-прежнему запрещены. Fingerprint пересмотрен
после проверки условия; прежние migration tests остаются обязательными.


## Review3.3.9 — callback Алисы и defaults

Callback proxy/Parcel и защита receiver существуют только RAM, новых owners,
keys/defaults/roots нет. Рассмотрена явная совместимость335…371→372; same372,
explicit/unknown/effective сохраняются,334/373 отвергаются новой регрессией.
Прежние migration tests сохранены. Пересмотрен только fingerprint
BackupDefaultsMigration после diff review; FIELD backup/restore OPEN.

### Review 07.11.2026 — ANR evidence candidate

DiagnosticJournal adds bounded anr.log/anr-hud.log under the existing files/diagnostics
archive group; clear removes both channels. DiagnosticBundle adds these names to its
fixed export allowlist, preserving per-channel hash/redaction/truncation reporting.
No settings/defaults/credentials or new restore actions. Existing recursive diagnostics
backup includes the historical evidence; restore must not restart capture or playback.
AnrEvidence uses RAM scheduling and the existing journal writer only. These two source
owners were reviewed against the diff; fingerprints updated after this review.
Hardware export, DropBox permission and full restore acceptance remain OPEN.


### Review3.4.4 — defaults compatibility only

BackupDefaultsMigration diff reviewed: explicit source whitelist extended with373…376,
target whitelist374…377. No keys/default values/roots/secret adapters changed.
Existing materialize merges declared defaults then explicit/unknown values unchanged;
same-version no-op and source>target/future rejection retained. Added335…377→377
regression with334/378 rejection; historical version tests unchanged. Runtime
Music request/retry/listeners remain RAM and cannot be restored as pending playback.
Fingerprint updated only for this reviewed owner; full Android test/restore FIELD pending.


### Review3.4.6 — native Music preparation, navigation input and defaults

Native provider/session adapter and cancellation reasons are RAM-only, without new
settings, keys, defaults, files, roots or restore actions. LauncherHomeSurface changes
only method visibility; LauncherActivity distinguishes touch/navigation from media
input. Reviewed migration335…378→379 and previously omitted target378; old tests stay.
Explicit/unknown/effective values and future rejection remain unchanged. Only reviewed
BackupDefaultsMigration/LauncherHomeSurface fingerprints are updated; FIELD restore OPEN.

## 08.11.2026 — Wi-Fi boot playback gate review
MediaAutoResumeController retains existing keys/defaults and retry state schema. No new persisted data. Initial attempt remains zero while waiting; network callback is RAM-only and is re-established by the existing timer after process restart. Manual cancellation and completion clear the subscription. Source fingerprint reviewed; runtime backup acceptance unchanged.

## 3.4.7 release schema review
Allow restores from3.4.6/code208021379 to3.4.7/code208021380 with unchanged settings/defaults. Existing unknown/explicit keys are preserved; added migration tests. Wi-Fi subscription remains transient. No new storage owner.

## 12.11.2026 — post-PLAY observation review
MediaAutoResumeController diff reviewed: existing session-play-attempted boolean
selects read-only observation. No added/removed preference key, namespace, default,
serialization or adapter. Boot retry state remains transient operational data under
the existing restore policy. Only this owner fingerprint updated. FIELD restore OPEN.

## 12.11.2026 — native music diagnostics review
DiagnosticBundle adds observer state to manifest; journal path and backup policy
unchanged. No new persisted settings, adapters, namespaces or credentials.
Music bridge uses logcat only; native observer counters/dedupe are RAM-only.
Diagnostic files remain under existing bounded diagnostic-store policy. FIELD OPEN.
StatusWidgetApplication diff reviewed: observer context initialization only;
no preference/file schema or startup persistence change. Owner hash reviewed.

## 13.11.2026 — 3.4.8 compatibility review
The only new migration allowance is source3.4.7/code208021380 to target3.4.8/code208021381. Existing keys/defaults/serializers/adapters and conflict behavior are unchanged. Old unknown/future-schema rejection remains. Added a3.4.8 effective-default preservation regression while retaining all earlier version tests. Native diagnostic capture remains passive/RAM-only and uses the existing journal files. Runtime restore FIELD OPEN.


### Review14.11.2026 — UPDATE-CENTER-349

NatroUpdater: только прежний cache/updates с раздельными префиксами APK; временный файл при ошибке удаляется, кандидаты/прогресс/автооткрытие только RAM и transient Activity savedInstanceState. APK не входят в переносимую копию, после process death не устанавливаются автоматически. Нет новых настроек, ключей, persistent roots или адаптеров. Проверка APK выполняется вне status-lock. BackupDefaultsMigration разрешает335…381→382 иsame382; keys/effective/explicit/unknown сохраняются;334/383 отклоняются отдельным тестом, прежние тесты сохранены. Fingerprints этих двух owners пересмотрены по diff, не доказательство FIELD restore.

### 19.11.2026 — восстановление настроек в Natro 3.5.2

Для целевого `versionCode 208021385` разрешено восстановление копий с поддерживаемыми кодами, включая Natro 3.5.1 (`208021384`). Формат архива, имена ключей, их значения по умолчанию и обработка неизвестных настроек сохранены. Пересмотрен отпечаток `BackupDefaultsMigration`. Проверка восстановления на ECARX KX11 остаётся открытой.

3.5.2. Изменения запуска, панели разрешений и обработчика кнопок не добавляют данных в резервную копию. Системные разрешения проверяются на текущем устройстве.

19.11.2026. Запись об изменении выдачи разрешений в 3.5.2 отменена по уточнению владельца. Восстановлены исходные владельцы AppRuntimeBootstrap, SettingsHubActivity и VehicleButtonController из 3.5.0, включая проверенные отпечатки. Миграция настроек 384 → 385 сохраняется.

### 19.11.2026 — проверка переноса настроек 3.5.3

Рассмотрен BackupDefaultsMigration. Копии 208021335…208021385 принимаются версией 208021386. Поля, значения по умолчанию и пространства хранения совпадают с 3.5.2. Общие настройки полос уже входят в профили HUD и приборки. Тест проверяет сохранение явных, неизвестных и эффективных значений, отсутствие файла при копии того же выпуска и отказ будущей схемы. FIELD переноса на KX11 открыт.

В HudPanelSettingsActivity изменены две подписи общего редактора полос. Запись профиля и набор ключей рассмотрены по diff и совпадают с 3.5.2. Fingerprints обоих владельцев обновлены после проверки.

### 20.11.2026 — совместимость копий 3.5.4

Diff BackupDefaultsMigration рассмотрен: единственное изменение допуска — target
208021387 с прежними source 208021335…208021386. Ключи, defaults, namespace,
сериализация, порядок materialize и обработка неизвестных значений прежние.
Новые геометрия, Picture, callback и подтверждения таблички существуют только в RAM.
Новых владельцев хранения нет. Пересмотрен только fingerprint этого owner после
review; добавлены тесты сохранения effective/explicit/unknown и same-version no-op,
отказа старой и будущей схем. FIELD восстановления на KX11 остаётся открытым.

### Review 23.11.2026 — 3.5.6 / defaults

Рассмотрен diff BackupDefaultsMigration: только target upper bound 208021389.
Существующие копии 335…388 → 389 сохраняют defaults, явный выбор и неизвестные
ключи; same389 не материализует отсутствующий XML,334/390 отклоняются. Добавлены
отдельные проверки, прежние сохранены. Геометрия и режим таблички находятся
только в RAM; ключей, defaults, adapters и roots не добавлено. Обновлён отпечаток
единственного изменённого storage owner. FIELD восстановления остаётся OPEN.


### Review 24.11.2026 — 3.5.7 / defaults

Рассмотрен единственный изменённый storage owner BackupDefaultsMigration:
поддержанная целевая версия увеличена389→390, ключи/defaults/types/roots и
адаптеры не меняются. SOURCE регрессия335…389→390 сохраняет effective defaults,
явный выбор и неизвестные ключи,334/391 отвергаются; same390 не создаёт XML.
Старые version-specific проверки сохранены. Новые состояния видимости таблички
только RAM, передаются в прежнем snapshot JSON; настройки и структура backup
не меняются. Fingerprint этого owner обновлён после review diff, полный CI
ожидается. Статический inventory не подтверждает FIELD backup/restore.

## Журнал подключения SprutHub, 26.11.2026

NATRO-031 добавляет четыре группы событий в существующий operations.log. Проверены путь, ротация, очистка и фильтр записи DiagnosticJournal. Формат файла и правила восстановления сохраняются. Временный ключ входа живёт в памяти диалога и в журнал или резервную копию не попадает.

## Совместимость с резервными копиями при обновлении на 3.5.8

Проверены изменения относительно 3.5.7. Для SprutHub используются существующие файлы диагностики, временный ключ в постоянное хранилище не записывается. Изменения подсказки манёвра применяются к текущему кадру. Поэтому для целевого кода 208021391 поддерживается прежний диапазон схем с добавлением источника 208021390. Сохраняются явные пользовательские значения и неизвестные ключи. Настройки установленной программы при обычном обновлении и восстановление из ZIP являются отдельными случаями.

Кэши служебных соединений в прежних файлах preferences принимают только записи ADB с допустимым портом. Старая запись Telnet, в том числе восстановленная из ZIP, игнорируется при чтении. Место хранения и формат пары ключей Natro в AdbTransport проверены и сохранены. Сверены оба класса ConnectionStorage. Тест на API 28 проверяет загрузку старого одиночного кэша и смешанного списка сервисного режима.

В AppRuntimeBootstrap проверена ветка отсутствия ADB. Изменён текст обратной связи при запуске. Путь к настройкам, набор ключей и их значения при восстановлении сохранены.

### Доступ к диагностике QNX в 3.5.8

Профиль доверия к конкретной приборке хранится в отдельном каталоге ce_no_backup/qnx-ssh, исключённом из снимка и восстановления. В профиле находятся имя учётной записи и отпечаток публичного ключа сервера. Отдельный клиентский ключ RSA генерирует Android Keystore. Через интерфейс копируется его публичная часть. Действующие файлы ADB и диагностических ZIP используют прежние места хранения. После переноса приложения на другую магнитолу требуется заново настроить доверие.

### 27.11.2026 — совместимость ADB и QNX

Просмотрены изменения пяти владельцев хранения. AdbTransport сохраняет прежний RSA-ключ. QnxFileReader и SystemFileDump используют прежние файлы, индекс докачки и формат результатов, уточняется описание транспорта. InstrumentOemController меняет диагностическое поле, ключи настроек прежние. QnxSshProfile хранит тот же локальный профиль вне переносимой копии. Отсутствующий профиль выбирает прямой QNX. Сохранённый профиль продолжает выбирать SSH. Явное отключение SSH удаляет только локальный профиль через AtomicFile, ключ Android Keystore сохраняется. Ошибки чтения и некорректный профиль возвращаются пользователю. Новых владельцев данных и ключей настроек нет. API 28 тест проверяет сохранение, чтение, возврат к прямому режиму и исключение профиля из переносимой копии.

### 01.12.2026 — review 3.6.0

AndroidCentralTransportV2 diff изменяет только RAM recovery state, проверку регистрации и lifecycle неполного Helper. SecretStore, enrollment snapshot и WAL не меняются. Новые gate/ticket поля SprutHub/ANCS не сохраняются и не импортируются из backup. Схемы и defaults прежние. Для 3.6.0 верхняя граница BackupDefaultsMigration расширена до 208021393 после сравнения текущих defaults; прежняя 3.5.9 эту границу не обновляла. Тест сохраняет effective defaults, явные и неизвестные значения для335…392→393; будущие/неподдержанные версии отвергаются, прежние version-specific тесты сохранены. Пересмотрены fingerprints двух файлов по diff. FIELD полного восстановления остаётся OPEN.

## 01.12.2026 — ANCS pre-failure incident archive (3.6.1 candidate)

Reviewed PhoneConnectionJournal, DiagnosticBundle and PhoneConnectorSettingsActivity:
new `files/diagnostics/phone-connection-incidents.log` and its atomic replacement
`.next` contain only previously filtered diagnostic records, not settings, pairing,
credentials or notification contents. The owner retains three snapshots, each at
most 128 preceding lines with 1000 characters per line and an explicit truncation
marker. Capture is rate-limited to once per 30 seconds; suppressed captures,
writer/read failures and ordinary journal evictions/compactions are visible.
The bounded single-drain writer coalesces snapshots, merges saved sessions by ID,
and processes clear before subsequent state. Queued writes are not guaranteed
against power loss. Memory is merged with persisted state when exporting.

These files stay inside the existing recursively archived diagnostics group.
Restore treats them as historical evidence, never as commands, live state or
an invitation to resume Bluetooth operations. No keys, preferences, defaults,
secret handling, backup adapters or storage roots change. The existing ZIP
allowlist gains `phone-incidents.txt` from the explicit redacted export API;
connection-journal export appends the same archive and writer quality counters.
The ordinary 500-line UI tail remains unchanged. Snapshot replacement never
rewrites the ordinary rolling log. File lookup/directory creation by the writer
runs outside the producer memory lock.

Source owners need refreshed fingerprints only after review of the final combined
diff. Static inventory is a tripwire, not proof of physical backup/restore; FIELD
backup, power-loss durability and ECARX I/O timing remain OPEN.

### 01.12.2026 — 3.6.1 version/storage review

BackupDefaultsMigration permits335…393→394; existing defaults, explicit/unknown
keys and XML format remain unchanged. Added a3.6.0→3.6.1 migration regression
while retaining the3.6.0 test;334/395 remain rejected for target394.
AndroidCentralTransportV2 changes callback observation, RAM counters and passive
probe explanation only. Existing SecretStore/enrollment/WAL storage calls are
unchanged. The other reviewed owners are the incident archive and its existing
TXT/ZIP exports listed above. No new settings or backup adapters. FIELD OPEN.

### 01.12.2026 — 3.6.3 recovery/startup diagnostics storage review

Пересмотрены полные изменения двух затронутых владельцев хранения:
`BackupDefaultsMigration` и `AndroidCentralTransportV2`. Верхняя граница
миграции расширена до 208021396 без изменения defaults, XML и алгоритма
materialize. Добавленная регрессия охватывает335…395→396, сохранение прежнего
эффективного default, явного пользовательского выбора и неизвестного ключа;
396→396 не создаёт отсутствующий XML,334/397 отвергаются для target396.
Выполнение Android/Robolectric регрессии относится к общему CI3.6.3 и до
получения результата не считается подтверждённым статическим review.

Новый `AncsConnectionAttemptV2` хранит только RAM token, времена фактического
dispatch/callback, статусы и счётчики. Изменения transport ограничены проверками
текущей попытки, таймерами, bounded recovery и существующим диагностическим
выходом. SecretStore, enrollment snapshot, pairing, WAL и их правила
восстановления не меняются. Попытки, ожидание gate, native owner и reassert
budget не сохраняются и не возобновляются из копии.

`SprutAuthAttempt`, снимок credentials и существующий кэш результата KDF живут
только в текущем auth dialogue. Новый лимит24 fresh-challenge restarts /45с,
тайминги и correlation IDs не создают preferences, файлов или новых секретов
в архиве. Derived key/proof/password/token/salt не передаются в журнал;
диагностика проходит через прежний `DiagnosticJournal` и архивируется только
в составе существующей группы diagnostics. Restore не повторяет auth proof,
reconnect или команды устройствам.

Navigator factory/trace/watchdog и Natro-side startup timeline/capture budget
также RAM-only. Ранние метки и ограниченные main stacks пишутся только в
эфемерный Android Log; producer не читает preferences и не добавляет файлов,
IPC или запуска процессов ради диагностики. Сохранение в Natro использует
прежний `DiagnosticJournal` при debug+READ_LOGS. Архивный журнал остаётся
историей и не активирует прежние launch attempts или рабочее состояние карты.
Новых storage roots, namespaces, adapters, settings/defaults и форматов backup
нет. Compile-only AndroidX ABI stub не является данными приложения и не должен
попасть в APK.

После freeze обновлены fingerprints только двух названных source owners;
`tools/check_backup_inventory.py` подтвердил101 владельца без новых или удалённых.
Статический inventory не доказывает полноту реальной CE/DE копии и безопасное
восстановление на KX11: полный backup/restore FIELD остаётся OPEN.

### 02.12.2026 — 3.6.4: диагностика запросов и сохранность раннего старта

Пересмотрены изменения BackupDefaultsMigration, DiagnosticJournal и
AndroidCentralTransportV2. Миграция расширяет совместимую границу396→397;
335…396→397 сохраняют effective defaults, явные и неизвестные значения,
397→397 не создаёт отсутствующий XML,334/398 отклоняются для target397.
Ключи/defaults/типы/формат и алгоритм materialize не меняются; старые
version-specific тесты сохранены, новая регрессия добавлена отдельно.

DiagnosticJournal добавляет только navigator-startup в существующий
operations allowlist. Файлы, формат, общие пределы, ротация, debug-gate,
очистка и правила экспорта остаются прежними. Записи с metadata-only стеком
являются историей и при восстановлении не запускают Navigator.
AndroidCentralTransportV2 добавляет пассивные времена одного ANCS request,
счётчики очередей и этапы CP/DS в RAM/прежний redacted journal. Enrollment,
SecretStore, pairing, WAL, preferences и их восстановление не изменены.
Диагностический request state не сохраняется и не восстанавливает GATT.

Новые startup replay/dedup/early dispatch buffers и Sprut timing/cost/cache
metadata находятся в ограниченной RAM. Derived key lifetime и crypto wire
не меняются, секреты в журнал не передаются. Каталог сохраняется прежним
SprutHubCatalogStore до registry/bindings/ONLINE; диагностические отметки
не добавляют файл/namespace и не повторяют операции устройств.

Новых storage owners/roots/adapters/settings/defaults не ожидается.
Fingerprints указанных трёх владельцев фиксируются только после окончательного
review diff и source freeze. Static inventory не заменяет FIELD полного
backup/restore, поведение диска при выключении питания и нагрузку на KX11.


### 02.12.2026 — 3.6.5: recovery, startup clocks и consumer/network evidence

Root пересмотрел полный diff трёх обнаруженных storage owners:
BackupDefaultsMigration, DiagnosticJournal и HudCanvasView. Миграция расширяет
совместимую границу до398; алгоритм materialize, XML, defaults и имена ключей
не меняются. Новая отдельная регрессия335…397→398 сохраняет прежний effective
default, явные и неизвестные значения;398→398 не создаёт отсутствующий XML,
334/399 отвергаются для target398. Прежние version-specific тесты сохранены.

DiagnosticJournal добавляет только maneuver-consumer в прежний operations
allowlist; файлы/ротация/размеры/очистка/debug/export не меняются. HudCanvasView
добавляет пассивные точки диагностики выбора и рисования; прежнее чтение
настроек, их defaults и storage-вызовы не меняются. Журнал фиксирует enum,
счётчики и generation/revision без route/text/coordinates/секретов. Restore
не повторяет Canvas submission и не активирует прошлую навигацию.

ANCS recovery state, startup rejection counters, card fixed-slot gate и Sprut
connection/network trace находятся в ограниченной RAM. Новых persistent
roots/namespaces/adapters/settings/defaults нет. Sprut системный DNS остаётся
единственным resolver, сетевые снимки off-main содержат признаки/counts;
исторический журнал не вызывает reconnect, auth proof или команды устройствам.
Проверка inventory относится только к review исходников. Полный FIELD
backup/restore и поведение диска при отключении питания остаются OPEN.


### 03.12.2026 — 3.6.6: каталог имён, ранняя диагностика и граница399

Root и независимый reviewer пересмотрели полный diff пяти storage owners:
BackupDefaultsMigration, DiagnosticJournal, HudCanvasView, PhoneAppIconStore,
AndroidCentralTransportV2. Граница совместимости335…398→399 расширена без
изменения алгоритма materialize, ключей, типов и effective defaults. Отдельная
регрессия сохраняет explicit/unknown значения, same399 не создаёт XML,
334/400 отвергаются; прежние version-specific проверки сохранены.

PhoneAppIconStore сохраняет learned/restored непустое имя при уведомлении без
нового имени. Явное новое имя заменяет старое, пустая новая запись получает
fallback. Catalog schema1, первая синхронная запись, общий монитор, worker,
временные пути, иконки и private/external restore остаются прежними. Измерение
ожидания монитора и updateName не вводит нового writer или отложенной записи.

DiagnosticJournal предоставляет согласованное pending/enabled/disabled состояние;
ранние Sprut metadata идут через существующий ограниченный early RAM buffer и
прежний info/causal path. До opt-in сетевые снимки не читаются, disabled очищает
ранние записи. Файлы, ротация, export, storage roots и format не меняются.
HudCanvasView лишь сообщает первый прежний guard, не меняя чтения настроек.
ANCS adapter добавляет RAM времена фактического connect/reassert; enrollment,
SecretStore, pairing, WAL и восстановление GATT не меняются.

Новые diagnostics helpers и decoded challenge comparison находятся в RAM.
Challenge ограничен4096байтами на auth dialogue и очищается при замене/close;
сырой challenge, хеш, password/proof/key не пишутся. Guard/45с/24restarts,
KDF cache scope, архивирование прежних diagnostics и restore без повторения
команд сохранены. Новых owners/roots/namespaces/adapters/settings/defaults,
форматов import/export или исключений из automatic inclusion нет.

После review обновлены ровно пять fingerprints;101owners, без новых/удалённых
и без bypass preference barrier. Это проверка исходников, а не свидетельство
полного backup/restore, дисковой атомарности при отключении питания или FIELD
приёмки на KX11. Эти проверки остаются OPEN; Android regression требует CI.

Итог выпуска3.6.6: CI47146058690 подтвердил BackupDefaultsMigrationTest63PASS и
остальные restore/storage регрессии общего набора. Source `8d2284133d90b5cc73fc2e8636f62345f57cc3e5`;
[доказательства](../releases/3.6.6/ci-verification.json). Статический review и CI
не заменяют полный FIELD backup/restore на KX11, он остаётся OPEN.

### 04.12.2026 — 3.6.7: чтение иконок, очередь Sprut и граница400

Root и независимый reviewer рассмотрели пять изменённых владельцев хранения:
BackupDefaultsMigration, BackupMaintenance, PhoneAppIconStore, PhoneIconOverrides,
SprutHubCatalogStore, а также новые SprutCatalogPersistence/SprutCatalogSnapshot.
Граница совместимости расширена до335…399→400 без изменения materialize,
ключей, типов, effective defaults или политики неизвестных значений. Новая
регрессия проверяет сохранение значений для всех этих версий, same400 и отказ
для334/401 без изменения существующего XML; старые проверки сохранены.

PhoneAppIconStore читает и декодирует иконку вне общего monitor; перед возвратом
проверяет владельца записи, RAM revision и generation пользовательских иконок.
Revision меняется до записи автоматической иконки, включая неудачную запись;
generation overrides — после успешного атомарного сохранения каталога. Неуспех
чтения custom catalog сохраняет прежний automatic fallback. Форматы каталогов,
private/external paths, синхронное первое сохранение, имена и правила restore
прежние. Новый writer для иконок не введён.

Sprut сохраняет тот же DE spruthub_catalog_v1.json/schema1, но сериализация и
AtomicFile идут в одном фоновом writer после публикации ONLINE. Очередь ограничена
одной активной и одной заменяемой заявкой; session/revision отменяют непринятые
устаревшие записи. Принятие записи проверяется под FILE_LOCK перед startWrite;
начатая транзакция завершается целиком при обычном disconnect. Новая запись
следует за ней, а clear/restore ждут drain. После finishWrite файл не удаляется
из-за смены session: это потеряло бы и предыдущий целый кэш.

BackupMaintenance сначала замораживает и опустошает Sprut writer, затем выполняет
прежние preference flush. Отказ на последующих этапах снимает freeze и сохраняет
пригодность текущей session; seal выполняется только после успешных flush перед
завершением процесса. Новая session, созданная во время freeze, тоже пригодна
после abort; seal/clear её инвалидируют. Timeout/ошибка persistence не выдаются
за полный снимок. Clear использует тот же drain и не допускает позднего возврата
старого файла. Сохранённые показания по-прежнему не считаются свежими.

Новых persistent roots, settings/defaults, adapters или исключений из автоматического
включения нет. BackupStorage продолжает включать прежние phone CE/shared и Sprut DE
пути. Новые DTO/очередь/счётчики диагностики находятся в RAM. После окончательного
source review обновлены только эти пять fingerprints:101owner PASS, без новых/удалённых.
Независимые проверки очереди Sprut выполнены; Android migration/AtomicFile/controller
регрессии ожидают общего CI3.6.7. Статический inventory и эти тесты не подтверждают
полный архив, отключение питания или FIELD restore на KX11 — они остаются OPEN.

### 04.12.2026 — 3.6.8: сохранённые имена и граница401

Root проверил diff трёх владельцев: BackupDefaultsMigration, PhoneAppIconStore,
AndroidCentralTransportV2. Граница defaults расширена335…400→401; алгоритм,
ключи, типы и effective defaults прежние. Регрессия проверяет все старые версии,
same401, отклонение334/402 и несовпадение schema/source без изменения XML;
явные и неизвестные значения сохраняются. Portable actual-core PASS; полный
Android CI проверяет новые миграционные случаи отдельно.

PhoneAppIconStore сохраняет только успешно записанные имена в RAM fast-path.
Перед изменением имени запись инвалидируется; первая/изменённая запись остаётся
синхронной, неудачная запись повторяется. Каталог копирует метаданные под monitor,
а файловые проверки/сортировка идут после его освобождения. Чтение каталога не
запускает миграцию; прежние constructor/permission/observe пути её сохраняют.
Форматы, пути private/external, custom overrides и restore policy не меняются.
Transport откладывает необязательную C5-подписку до окончания активного ANCS
запроса; persisted peer/bond/selection и writer policy остаются прежними.

Sprut recovery и Music/MAP observations используют RAM, новых persistent roots,
preferences, defaults, adapters и исключений нет. WidgetService меняет только
передачу события validated network. Inventory обновлён только для трёх
рассмотренных owners;101 owner, без добавлений/удалений. Статический контроль
не закрывает полный архив, потерю питания или FIELD restore.


Итог3.6.8: полный CI47347898501 подтвердил65actual migration tests,
store concurrency15 и остальные2743 Android tests без ошибок/пропусков.
Inventory101,3reviewed owners, схемы/roots/defaults неизменны. Stable update
metadata проверены; physical full backup/power-loss/restore остаётся OPEN.


### 04.12.2026 — кандидат3.6.9, граница402

Root рассмотрел diff BackupDefaultsMigration и AndroidCentralTransportV2.
Первый расширяет совместимость335…401→402 при прежнем materialize алгоритме;
новая регрессия сохраняет explicit/effective/unknownlong и неизвестные ключи,
same402 не создаёт absent XML;334/403/mismatched schema не меняют snapshot.
Второй меняет только RAM diagnostic action=presence_scan; peer/namespace/key/
файлы/авторизация/restoration прежние. Early exact enrolled scan в pure route
не добавляет persistent состояние. Sprut bounded DNS budget rechecks используют
прежний scheduler/RAM; Navigator generatedidentity/parser — только диагностика.
Новых settings/defaults/roots/adapters не введено. Fingerprints двух рассмотренных
owners обновлены; полный Android CI и физический archive/restore отдельно.

Итог369: CI47396753156 подтвердил66migrationtests; inventory101/2reviewedowners,
новыхroots/defaults нет. Физический archive/power-loss/restore FIELD OPEN.


### 05.12.2026 — кандидат3.7.0: runtime checkpoint, startup history и граница403

Root рассматривает diff8существующих storage owners: StatusWidgetApplication,
PhoneConnectorSettingsActivity, BackupDefaultsMigration, DiagnosticBundle,
DiagnosticJournal, MediaAutoResumeController, PackageReplaceBleRecoveryGate и
PhoneConnectionJournal. Fingerprints обновляются только после финального diff.

Defaults335…402→403 при прежних типах, materialize и explicit/effective/unknown
правилах; same403 не создаёт absentXML,334/404 и schema mismatch отклоняются.
Новых user settings/defaults и storage roots нет. PackageReplaceBleRecoveryGate
добавляет packageUpdated(long)/bootCount(int) в прежнийDE
phone_package_replace_recovery; неизвестная identity не разрешает reuse.
BackupStorage уже переносит это namespace в restored-history и удаляет из
активных prefs, поэтому импорт не активирует старый cooldown. Receiverboundary
вRAM; PM/Settings/preferences выполняются на существующем worker.

Новые phone-connection-startup.log и transient.next находятся в прежней
files/diagnostics группе с архивнойполитикой, не выполняются послеrestore.
Только ужеотфильтрованные строки,4sessions×256records за120с; запись coalesced,
предыдущие данные читаются фоновойзаписью/экспортом. Clear generation защищает
живойэкспорт, pre-rename stale discard и немедленное продолжение сброса;
очистка диска асинхронна, гибель до ack не гарантирует durable clear.
TXT/ZIP/manifest включают историю и счётчикипропусков/ошибок/pending. Updater
добавлен в существующий operations.log без изменения privacy/opt-in/rotation.

Остальные изменённые owners добавляют только timing/provenance вызовы, форматы
пользовательских настроек и backup adapters прежние. Полный restore/powerloss
наKX11 остаётся OPEN; inventory и локальный actualarchive replay не заменяютFIELD.

Финальныйdiff8owners рассмотрен; fingerprint101owners обновлён без новых/удалённых.
Root actual archive/auth/path/JSON/restore-interruption replay и releaseversion tests:
2/2 PASS, без skips. Новая403 Android migration проверяется полнымCI.

ДоAPK первоначальный1s writer заменён конечными checkpoint1/3/8/15/30/60/120с
и однойсрочной записью первогоREADY:≤8автоматическихпопыток, failedcheckpoint
тоже расходуетbudget, overdue объединяются. Startupстрока≤768символов; обычный
phone tail не меняется. FirstREADY закрепляется в прежнем64milestone reserve,
clear удаляетего вместе систорией. Это меняет только архивнуюдиагностику,
settings/roots/adapters прежние. Финальныеfingerprints будут пересверены;
невыполненнаяdiskочистка/зависшийIO не выдаются за durableрезультат.

Root послеизмененияwriter пересверил2fingerprints DiagnosticBundle/PhoneJournal;
101owner, новых/удалённыхнет. Archivepolicy/clearasync/backuproots прежние.

### 09.12.2026 — кандидат3.7.9: совместимость defaults и async invalidation

Рассмотрен окончательный diff двух существующих owners относительно09fde454:
`BackupDefaultsMigration` и `NavigationDataRepository`. Первый расширяет только
compatibility ceiling411→412; validation/materialize, типы и правило
explicit/unknown поверх old effective defaults сохранены. Новый отдельный тест
проверяет77версий335…411→412, same412 без создания absent XML, reject334/413 и
schema mismatch без изменения исходных байтов; historical methods неизменны.
Точное тело нового Android test в portable replay: baseline RED/current GREEN.

Второй сохраняет prefs/keys/boot freshness и синхронные publish/clear. Только
payload-free ACTION_UPDATED передаётся RAM dispatcher на один worker; pending,
revision/claim и failure budget не сохраняются. Отложенный сигнал не несёт
снимка, маршрута или команды clear, consumer читает текущее состояние.
`launcher_navigation` по-прежнему переносится в restored-history при импорте;
старые показания и очереди не активируются. Новый `NavigationChangeDispatcher`
не является storage owner и не меняет контракт backup/restore. Root и
независимый IPC reviewer рассмотрели runtime/ordering/failure guards отдельно.

Новых/удалённых owners, keys/types/defaults/payload schemas/roots/resources/
adapters нет. После hash freeze обновлены ровно2fingerprints, остальные99 и все
политики инвентаря сохранены. [Review и hashes](2026-12-09-storage-review-379.json).
Inventory unit6 и actual archive/restore-interruption core1 PASS без skips.
Это scoped SOURCE/local TEST; полный Android CI, physical archive/restore и
power-loss наKX11 остаются OPEN. Static101owners не доказывает runtime полноту.

### 09.12.2026 — кандидат 3.8.0: совместимость defaults и bounded diagnostics

Рассмотрены окончательные diff трёх существующих storage owners относительно
2e3fa29: `BackupDefaultsMigration`, `PhoneConnectionJournal` и
`AndroidCentralTransportV2`. Migration расширяет только ceiling 412→413;
validation до записи staged XML, explicit/unknown поверх old effective defaults,
типы, схемы и прежние миграции сохранены. Новый отдельный тест проверяет 78
версий 335…412→413, same413 без создания absent XML, reject334/414 и schema
mismatch без изменения исходных байтов. Historical test methods byte-identical;
точное тело нового Android test в portable replay: baseline RED/current GREEN.

Телефонный журнал добавляет только RAM-summary process observations, который
очищается существующим clear. В прежних 64 milestone-строках startup history
закрепляются первый DELIVERY_READY и первый успешный Android mirror submission;
лимиты 4 sessions / 120 seconds / 256 lines / 768 chars, файлы, writer checkpoints
и async clear не меняются. Успешный submission не означает видимость пикселей,
process observations не объявляются текущей готовностью после disconnect.
Transport добавляет RAM phase timing и first owner call age без изменения BLE
reducer, admission, retries или сохранения живой сессии. Новые monitor-локи не
вызывают внешние sinks под своим lock; TRACE.record освобождает monitor до append.

Отдельно рассмотрены изменения SprutHub и Music provenance: ограниченные RAM
счётчики/времена/PID metadata идут в существующие журналы и manifest. Новых
hostname, network identity, токенов, URL, музыкальных названий или payload нет;
историческое logcat-наблюдение не считается текущим процессом/воспроизведением.
Причины DNS recovery сохраняют те же route predicates и budget; новых persistent
keys/defaults/schema/roots/resources/adapters и storage owners нет. Новые helpers
не владеют хранилищем. Восстановление диагностической истории не активирует
старые соединения, очереди, trust или launcher-navigation runtime state.

После freeze и проверки точных source hashes обновлены ровно три fingerprint;
остальные 98 owners и все storage policies сохранены. Метаданные scope/baseline
инвентаря приведены к этому review. [Review и hashes](2026-12-09-storage-review-380.json).
Inventory unit6 и actual archive/restore-interruption core1 проверяются отдельно;
результаты записаны в review. Static 101 owners не доказывает runtime полноту.
Полный Android CI, physical archive/restore и power-loss на KX11 остаются
отдельными gates; локальный portable replay их не закрывает.


### 10.12.2026 — кандидат 3.8.1: совместимость defaults и агрегирование receipt

Root пересмотрел final diff трёх существующих owners от a2c9d26.
BackupDefaultsMigration расширяет только ceiling413→414: отдельное фактическое
тело теста проверило79версий335…413, same414, reject334/415/schema и отсутствие
мутации, historical tests сохранены. Форматы, effective defaults и adapters прежние.
DiagnosticJournal агрегирует только три точных INFO broadcast receipt envelopes
в3RAM slots/30с с немедленной первой записью и first/last/count. Payload equality
не утверждается; остальные causal/transition/error записи остаются. Export flush,
clear/disable fences и счётчики потерь проверены; незавершённое RAM окно может
потеряться при process death и не является восстанавливаемым состоянием.
System-process добавлен в прежний operations канал. DiagnosticBundle меняет
лишь описание этих данных; roots, byte limits, redaction, ZIP и restore прежние.
RoutineReceiptAggregation не владеет файлами или preferences. Новых keys/defaults/
schemas/roots/adapters нет. После этого review изменены ровно3fingerprints,
98прочих owners и все политики сохранены. [Review и hashes](2026-12-10-storage-review-381.json).
Scoped production journal/export/rotation и archive-core проверки не закрывают
физический backup/restore/powerloss наKX11; эти gates остаются OPEN.

### 12.12.2026 — совместимость 3.8.6 и восстановление ANCS

Проверены изменения двух владельцев. BackupDefaultsMigration расширяет допустимый код с 208021418 до 208021419. Существующие форматы, значения по умолчанию, исключения и адаптеры сохраняются. Проверены 84 прежних кода, собственный код и три сценария отказа без изменения исходных данных. AndroidCentralTransportV2 использует для контрольного подключения только состояние текущей серии попыток в памяти. Дополнительных записей в настройки или изменений данных сопряжения нет.
