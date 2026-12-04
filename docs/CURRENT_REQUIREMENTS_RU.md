# Действующие уточнения требований Natro

Редакция 04.12.2026. Опубликована пара Natro/Navigator3.6.6,
runtime source `8d2284133d90b5cc73fc2e8636f62345f57cc3e5`.
Рабочая навигация по полному [реестру](../PROJECT_REQUIREMENTS_RU.md) охватывает
449 канонических строк. В таблице перечислены проверенные уточнения; полный
набор требований доступен через модульный указатель и поиск по реестру.

Порядок чтения модулей и связанных уточнений: [инструкция](requirements/README_RU.md). Полный реестр не читать целиком по умолчанию; требования вне таблиц искать по всей истории.

## Приоритет и смысл статусов

Сначала действует прямое указание пользователя, затем конкретное более позднее уточнение того же требования. Дата старой записи, номер версии или расположение ниже в файле сами по себе не доказывают отмену требования. Реестр смешивает обратную и прямую хронологию: нельзя автоматически выбирать последнюю строку как актуальную.

Постоянные REL-001…017, ограничения публикации чужих материалов и ключей, стабильная подпись, сохранение данных, правила versionCode и формата версии продолжают действовать. SOURCE/TEST/APK/PUBLISH не закрывают FIELD. Старые отрицательные результаты не исчезают после новой сборки.

## Проверенные уточнения

| Область / ссылки на ID | Действующая формулировка | Подтверждение / остаётся открытым |
|---|---|---|
| Выпуск, REL-003/004/005/007/010 | Natro3.6.6/code208021399 и Navigator30.3.0 Natro3.6.6/code739564643, ветка release/natro-3.6.6. | SOURCE/TEST/APK/PUBLISH PASS; CI2642 Android/354 Python. FIELD PARTIAL, полная приёмка OPEN. [Протокол](releases/3.6.6/README_RU.md) |
| ADB-002 | ADB принимает CNXN и штатный AUTH. Сбор QNX по умолчанию использует существующую службу на порту 8000. Сохранённый SSH-профиль выбирает SSH. | Исправление 3.5.9 опубликовано. Автоматические проверки пройдены, FIELD открыт. [Исправление 3.5.9](releases/3.5.9/README_RU.md) |
| Совместимость пары, REL-002/003/017 | Пара3.6.6: подпись/metadata install-over относительно3.6.5 PASS. Reserved startup milestones находятся в новом Navigator; табличка не зависит от номера релиза. | [Natro](releases/3.6.6/release-report.json), [Navigator](releases/3.6.6/navigator-release-report.json). [FIELD04.12](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md) подтверждает runtime3.6.6 и producer module3.6.6; полная аппаратная приёмка OPEN |
| BASE-004/006 | 30.3.0/739564630 обозначает исходную базу. Packaging baseline3.6.6 — подписанная3.5.8; реально предыдущий устанавливаемый мод —3.6.5. | [Отчёт Navigator3.6.6](releases/3.6.6/navigator-release-report.json); baseline и previous закреплены отдельными SHA |
| CARD-017/018/019/020, CARD-026 | Безусловное скрытие внешней карточки вслед за главным экраном заменено проверкой готовности подходящей замены отдельно на HUD/приборке. Соседние полосы не подтверждают готовность текущего манёвра. | [Разбор 24.11](NAVIGATOR_TURN_HANDOFF_2026_11_24_RU.md), [код](../navigator-mod/src/main/java/ru/natro/navigation/ManeuverDestinationVisibility.java). FIELD HUD 26.11 выявил двойную подсказку. [Разбор](HUD_TURN_CARD_2026_11_26_RU.md) |
| CARD-026, MAP-033/054 | Размеры и размещение учитывают целевой экран; обновление метров не отменяет текущую загрузку. Единственное резервное место для актуальных данных манёвра — существующая основная карточка. Нижний левый угол из реализации 3.5.6/3.5.7 исключён из требуемого поведения. | [PrimaryTurnPlacemark](../navigator-mod/src/main/java/ru/natro/navigation/PrimaryTurnPlacemark.java); пара 3.5.8 опубликована, реальная отрисовка требует FIELD |
| Доступ, уточнения 19.11 | Предложенная ручная настройка доступа отменена пользователем. Сохраняется согласованный автоматический механизм 3.5.0/3.5.2. Эта ревизия не вводит новых подтверждений и не меняет права. | Записи «сохранить автоматическую настройку доступа 3.5.0» и «выпуск 3.5.3» в полном реестре |
| UPDATE-CENTER-349 | Одна общая «Проверить обновления», по одной «Обновить» для Natro, Навигатора и Музыки. «Обновить» скачивает APK и открывает установку Android. | [UpdateActivity](../app/src/main/java/dezz/status/widget/UpdateActivity.java). Не возвращать три отдельных этапа на каждое приложение |
| FILES-001…004 | Сохраняются менеджер, Диск и уточнения отбора «Недавних»19.11. Старые «полный CI/APK ожидаются» относятся к подготовке 3.4.0/3.5.0. | [3.4.0](releases/3.4.0/README_RU.md), [3.5.0](releases/3.5.0/README_RU.md); отсутствие полевой проверки логина/передачи/восстановления не закрыто |
| NATRO-031 | В3.6.6 сохранены auth45с/24restarts, parser guard, crypto/cache и запрет повторов команд; early trace и guard reasons теперь наблюдаются в поле. | [FIELD04.12](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md): auth4/4, ONLINE3+1unknown; cold25.708/21.228с, DNS15/10с. Cache1.136/0.778с перед ONLINE — локальный кандидат, не выполненный fix. DNS/длительная стабильность OPEN |
| MUSIC-BOOT-MOD-342, MUSIC-WAVE-DIAG | Автозапуск и диагностика офлайн сохраняются; PLAYING не доказывает online. | [FIELD04.12](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md): два OFFLINEWAVE_START/CreateQueueWithPassiveSession при VALIDATED сети перед PLAY; причина выбора и дальнейший online неизвестны. Music runtime не менялся |
| ANCS / Helper | В3.6.6 сохранены single owner/8с attempt/known133 retry/teardown/drain, radio/pairing и Helper71. Known catalog name сохраняется, новые timings локализуют задержки. | [FIELD04.12](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md): три initial READY без133, actual connect5.710/3.675/3.406с. Post-update cleanup отдельно; внешняя причина133, GATE-061/096 OPEN |
| ANCS-006 / DIAG, подробная диагностика | Bounded async callback/controller/request/stage журнал и privacy сохранены. | [FIELD04.12](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md): APP_NAME pre-monitor179/152/582мс, latest TELEMETRY queue558мс. Конкретный lock owner неизвестен. Warm UI hold штатный; cold NS→UI1.496/1.788с. Физические пиксели/общая FIELD приёмка OPEN |
| ANCS-006/007, DIAG-001…004/008/009, первый FIELD 3.6.1 | Первый архив выявил main/fsync stall 3414 мс и пробелы framing/дампа. Исправления границ журнала, приоритета writer и фонового просмотра/экспорта выпущены в 3.6.2; добавлена пассивная история prefs. | [Исходный архив](diagnostics/ANCS_FIRST_FIELD_3_6_1_2026_12_01_RU.md), [выпуск](releases/3.6.2/README_RU.md). SOURCE/TEST/APK/PUBLISH PASS; точный fsync-владелец и полная FIELD-приёмка OPEN |
| ANCS-003/006/013/015, первый FIELD 3.6.2 | Новый 133 → три повтора прежнего объекта → delivery за 36,334 с. В предыдущем boot свежий CONNECTING ошибочно признан молчащим через 20 мс; action журнала неточен. | [Разбор 3.6.2](diagnostics/ANCS_FIELD_3_6_2_2026_12_01_RU.md). Дефекты исправлены в опубликованной[3.6.3](releases/3.6.3/README_RU.md); последующий[FIELD3.6.3](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_3_2026_12_02_RU.md) сохраняет задержки и открытые GATE-061/096 |
| CLUSTER / крылья, QNX | Сохранить отдельно исследовательские выводы, работу сборщика и физический результат на приборке. Старый успешный сбор не доказывает независимое скрытие крыльев. | [База знаний](../GEELY_KX11_KNOWLEDGE_RU.md), [индекс исследований](RESEARCH_INDEX_RU.md); аппаратные вопросы не закрывались этой ревизией |
| DRIVE-001/002 | Круиз/лимитер остаются исследовательской задачей; неподтверждённые команды не становятся разрешёнными из-за возраста записи. | Постоянный критерий DRIVE-002 сохранён |
| Backup / defaults | Настройки сохранять; проверять владельцев хранения и перенос defaults при изменении. Полный runtime restore проверяется отдельно. | [Контракт](backup/FULL_BACKUP_CONTRACT_RU.md), [3.6.6](releases/3.6.6/README_RU.md):101 owner, defaults335…398→399; статические и migration проверки не равны аппаратной приёмке полного восстановления |

## Что нельзя считать актуальным поручением

Исторические «жду», «собрать», «ключ не найден», «не опубликовано», «latest» и «перед следующим APK» читаются вместе с датой, версией и последующим протоколом. Для 3.5.7 прежний блок публикации снят явным подтверждением 24.11; публикация проверена. Это не отменяет условия допуска будущих действий и не закрывает старые FIELD-отказы.

Полнота проверки: выполнена структурная инвентаризация всего реестра и содержательная сверка перечисленных уточнений. Повторная проверка исполнения всех 448 требований в коде и на автомобиле не выполнена. В исходном снимке 49 обозначений без отдельной канонической строки отмечены в индексе как `mentions_only`; они не признаны ни отменёнными, ни исполненными.

## Текущая проверка порядка работы

[Повторная ревизия инструкций](requirements/FOLLOWUP_REVIEW_2026_11_24_RU.md): свежесть выборок, ссылки с редакцией, контекст поиска и передача задач. Правила запуска и ведения приложения этим не меняются.

## Как поддерживать документы

Применять [порядок обновления требований и описания](requirements/UPDATING_RU.md). Новое самостоятельное требование получает новый ID, поправка/результат проверки сохраняют прежний; повторная каноническая строка запрещена. Источник и затронутые строки этой карты обновляются вместе, README меняется при изменении фактического состояния проекта. План не выдавать за готовую функцию; генератор не выбирает действующее правило автоматически. Архив неизменяем.

## 01.12.2026 — текущая работа ANCS / SprutHub

Применяется уточнение ANCS-001…015 и NATRO-031 от 01.12.2026 в реестре. [Задача](tasks/2026-12-01-ancs-recovery.md) и [исторический разбор](ANCS_HISTORY_2026_12_01_RU.md) сохраняют открытые GATE-061/096 и причину системных GATT/дисковых отказов. Опубликованные исправления 3.6.0 и диагностика 3.6.1 не равны аппаратной приёмке.

## Итог работы 3.6.2

Runtime `b26dbba9389c360398fd954923caea524b5e3d4d`: SOURCE/TEST/APK/PUBLISH PASS. CI 46686098366 — 2482 Android и 326 Python, публикация 46688545474 и public readback успешны. [Checkpoint](tasks/2026-12-01-diagnostics-integrity-362.md), [протокол](releases/3.6.2/README_RU.md). Инвентарь: 101 владелец хранения; 48 редакторов, 253 формы, 3017 labels. Внешние GATT 22/133, точная причина fsync, холодный старт Навигатора, нагрузка KX11 и полный backup/restore остаются OPEN.


## Полевой разбор после выпуска 3.6.2

[Новый архив](diagnostics/ANCS_FIELD_3_6_2_2026_12_01_RU.md) подтверждает работу исправлений целостности/дампов, но выявляет fresh-CONNECTING recovery и неверный action. Сокращение known-133 бюджета предлагается отдельно с прежними owner/teardown ограничениями. Navigator :passport provider-timeout реален, его внутренняя причина неизвестна; новых main-stall в 3.6.2 не зафиксировано. Runtime/APK и выпускные тесты не менялись.


## История подготовки3.6.3 (итог опубликован в протоколе3.6.3)

Пользователь разрешил исправления ANCS fresh-attempt recovery и отдельного бюджета известного 133, SprutHub auth retries и улучшение диагностики ANCS/Navigator/SprutHub. [Checkpoint](tasks/2026-12-01-ancs-nav-sprut-363.md) фиксирует состав до реализации; один owner, teardown/drain, parser guard, NAV-019 и bounded async сохранены. До реализации выбран Navigator 30.3.0 Natro 3.6.3 / 739564640: собственный AppComponentFactory поверх прежнего CoreComponentFactory, ограниченные ранние Log-метки и конечный sampler; без нового provider и смены map/launch policy. Подписка/сохранение Natro остаются debug + READ_LOGS. Sprut: 24 fresh-challenge restarts после начальной попытки (максимум 25 proof attempts) / 45 с на auth context. CONNECTING deadline учитывает остаток 8 с от actual dispatch текущей попытки; unstarted/gate-blocked ожидание остаётся конечным, stale token игнорируется. SOURCE реализован локально, независимый review пройден; локальные ANCS95+8, Sprut13, Navigator15 и packaging9 проверки не заменяют полный CI. Публикация точного source, полный TEST/APK/PUBLISH пока OPEN, FIELD OPEN; опубликованный выпуск остаётся 3.6.2. Storage review:101 owner без новых roots/defaults; fingerprints двух изменённых owners обновлены после freeze.


## Итог выпуска3.6.4

[Полевые факты02.12](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_3_2026_12_02_RU.md)
и [checkpoint](tasks/2026-12-02-ancs-nav-sprut-364.md): ANCS request-stage
наблюдение без смены recovery, достоверная Sprut auth/compute/snapshot
диагностика, ограниченное сохранение/replay ранних Navigator событий и
разделение pixel/sample/map-loaded свидетельств. Уточнение02.12 разрешает
≤12KiB unique RAM startup history/≤2replay/≤36KiB Log и прежний20с worker.
Сохраняются8с ANCS attempt, owner/teardown, Sprut guard/wire/45с/24restarts,
NAV-019, white-frame/live-surface policy, подпись/данные и bounded opt-in.
Опубликованы Natro3.6.4/code208021397 + Navigator30.3.0 Natro3.6.4/code739564641,
Helper71 прежний. SOURCE/TEST/APK/PUBLISH3.6.4 PASS: runtime
`335cd96190a70e1024409325bf6bf5b9e571be57`, CI46814424178,
2560 Android/345 Python, без ошибок/пропусков.
[Протокол](releases/3.6.4/README_RU.md). Публикация46815943486 и анонимный
[readback](releases/3.6.4/public-channel-verification.json) PASS;
FIELD и системные причины не закрываются дополнительными журналами.


### 02.12.2026 — табличка без привязки к номеру выпуска

Для CARD-017/018 удалены runtime allowlist versionCode установленного Navigator
и кадра команд:3.6.3/code640 ошибочно блокировался старым пределом639. Принимать
совместимый schema/identity и реальные ресурсы независимо от номера выпуска;
подпись проекта, безопасная структура, routeEpoch и visibility сохраняются.
SOURCE/TEST/APK/PUBLISH3.6.4 PASS; полный CI, подпись пары и публичный канал проверены.
Packaging/update version checks не отменены; физический показ таблички требует FIELD.


### 02.12.2026 — первые полевые логи3.6.4

[Разбор](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_4_2026_12_02_RU.md): FIELD PARTIAL.
После установки ANCS не стал READY до перезагрузки; два следующих boot успешны,
но первое NS→UI заняло5,261s. Sprut latest54s в основном ждёт DNS. Navigator
стартует до окна за12–14s; replay работает, найдено условие ошибочного rejected
из-за порядка чтения часов. Физический показ карты/таблички не доказан.
GATE-061/096 и полная FIELD-приёмка OPEN; новый runtime/APK этим разбором не создаётся.


### 02.12.2026 — история подготовки3.6.5

Итог указан в следующем блоке; исторические OPEN ниже относятся к подготовке.

По поручению «Доделывай» выполняется [кандидат3.6.5](tasks/2026-12-02-ancs-nav-sprut-365.md):
ANCS recovery после133/исчерпанного silent wait; согласованные startup timestamps/reject
причины; DNS/network и consumer-состояния карточки. Прежние transport/crypto/privacy/
map invariants сохраняются. Опубликованный выпуск3.6.4 не подменяется кандидатом.
SOURCE/TEST/APK/PUBLISH3.6.5 и FIELD OPEN.

### 02.12.2026 — итог выпуска3.6.5

[Состав/критерии](tasks/2026-12-02-ancs-nav-sprut-365.md) и
[протокол](releases/3.6.5/README_RU.md): SOURCE PASS, TEST PASS,
APK PASS, PUBLISH PASS, FIELD OPEN.
Runtime `dcf17df9e51081f3e5c6fcfbb426a71f507f2726`, tree
`6b35b7cd011e0a116d3a97c74cd847250dc8699d`; build46822285374,
2596 Android/350 Python. Publish46824247996;
[анонимный readback](releases/3.6.5/public-channel-verification.json): PASS: latest и выбор updater указывают на пару3.6.5.

Первый поздний133 в WAIT_SYSTEM_CONNECTION запускает один существующий same-owner
retry сразу; полное8с окно dispatch, stale/owner/teardown/drain сохранены.
Navigator исправляет порядок stack/uptime/elapsed и ограничивает reject причины.
Sprut добавляет DNS/network наблюдаемость при прежнем resolver/TLS/auth/guard/cache;
consumer карточки фиксирует parse/resource/visibility/draw при прежнем отображении.
Снижение сетевой задержки или устранение внешней причины GATT/DNS не заявляется.
Физические карты/карточка, штатный Bluetooth, GATE-058/060/061/096 и полный
backup/restore остаются OPEN. Предыдущий FIELD3.6.4 PARTIAL не отменён.

## 03.12.2026 — новые полевые логи3.6.5

[FIELD PARTIAL](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_5_2026_12_03_RU.md):
post-update ANCS восстановился до reboot, но61,608с отconnect/73,560с отphone session;
cold READY11,479/10,030с. Navigator окна16,341/18,387с, latest rejected0;
activity milestones теряются из producer budget. Sprut ONLINE31,630/11,141с,
остаются DNS/local guard exhaustion и ранний trace gap. USER подтвердил отсутствие
маршрута, поэтому inactive карточка ожидаема; активный маршрут/физические пиксели
не проверены. Приоритеты и пределы — в[checkpoint](tasks/2026-12-03-field-365-review.md).
Это новые доказательства прежних ANCS/NAV/NATRO-031/CARD/DIAG/REL, без отмен/новых ID.
Runtime/версия/публикация прежние; полная аппаратная приёмка OPEN.


## 03.12.2026 — опубликована пара3.6.6

[Протокол](releases/3.6.6/README_RU.md), [учёт требований](tasks/2026-12-03-ancs-nav-sprut-366.md).
Runtime `8d2284133d90b5cc73fc2e8636f62345f57cc3e5`, CI47146058690: 2642 Android/354 Python,0failures/errors/skips.
Публикация47149099436 и anonymous latest/updater readback PASS; source/tag/APK совпадают.
SOURCE/TEST/APK/PUBLISH PASS, FIELD OPEN. Известные имена ANCS сохраняются;
ранние Sprut records и NAV milestones удерживаются, CARD сообщает прежние guards.
Новое API/настройки/радиополитика/guard/геометрия не вводились. Внешние причины
задержек, физическая карточка на маршруте, обновление и полный restore на KX11 OPEN.
Пользователь подтвердил free-drive без маршрута в FIELD3.6.5; отсутствие карточки ожидаемо.

### 04.12.2026 — FIELD3.6.6 и исправление текущей карты

[Новый архив](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md): ANCS
три initial READY без133; APP_NAME pre-monitor582мс остаётся локальной задержкой.
Sprut cold25.708/21.228с в основном ждёт DNS; ранние trace/guard reasons работают,
cache stage перед ONLINE измерен. NAV milestones сохранены, холодное окно16.048/
17.164с; причины задержек не закрыты. В новом запуске активный маршрут, HUD
RESOURCE READY/DRAW SUBMITTED; приборка приняла кадры, физические пиксели и
handoff OPEN. Предыдущее USER «просто карта» относится только к FIELD3.6.5.
Music дважды сообщает passive-session offline; PLAYING не означает online.
Старые crash/ANR не приписаны3.6.6. [Checkpoint](tasks/2026-12-04-field-366-review.md).

Поправка документации: верхняя сводка и текущие строки этой карты оставались
на3.6.5 вопреки опубликованному03.12 итогу3.6.6 ниже; приведены в соответствие
с протоколом3.6.6. Исторические блоки сохранены. Новых правил, runtime/APK,
канонических ID и закрытий аппаратных gates нет.

### 04.12.2026 — продолжить доработки3.6.7

Пользователь поручил все пункты [FIELD366](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md).
[План до реализации](tasks/2026-12-04-improvements-367.md): ANCS monitor,
Sprut cache/network, NAV phase evidence, cluster CARD и Music native review.
Рабочая ветка release/natro-3.6.7; SOURCE/TEST/APK/PUBLISH нового кандидата OPEN,
опубликована3.6.6. Права/подпись/guards/данные и аппаратные gates прежние.

Кандидат включает Music5/code24026526 вместе с парой3.6.7: source review
подтвердил несколько native причин одного прежнего offline-события. Новые записи
различают availability/result/race/fallback, не меняя очереди и PLAY. ANCS
сужает monitor, Sprut переносит cache после ONLINE; NAV измеряет реальные
inclusive фазы, CARD уточняет наличие элемента и обход layout. Подробности и
границы — в профильных checkpoints общего плана. Эти SOURCE доработки пока
не являются выданным APK и не закрывают прежние FIELD отказы.
