# ANCS FIELD 3.6.6 — архив 04.12.2026

**Три полноценные сессии 3.6.6 успешно достигли READY на первом owner: после обновления — за 5,710 с от actual connect, два холодных старта — за 3,675/3,406 с. Новых 133 или повторных попыток в них нет. Главный конкретный остаток — APP_NAME задерживается до входа в монитор PhoneAppIconStore; последний интервал 582 мс блокирует очередь controller.** Новая диагностика сузила место задержки, но не установила владельца монитора и не доказывает, что весь интервал вызван именно lock contention. Устранение внешнего 133 и общая надёжность после обновления по одному успешному обновлению не доказаны.

## Область и источники

Архив SHA-256 `4bf2cb9a6b1a9f421052add4681a61626bc70dbe048197b4873dc2cb253ffd51`, размер 487883 байта. `manifest.json:3–8`: 3.6.6/code208021399, journal-session `dcd-343a`, elapsed/uptime75027 мс. Здесь `phone.txt:851` означает строку распакованного исходного канала. Содержимое уведомлений, идентификаторы приложений/устройств и сырые журналы не копируются. Интервалы считаются по monotonic elapsed, а не wall clock.

Прочитаны phone.txt, phone-incidents.txt, относящиеся к ANCS/delivery строки journal.log/operations.log и причины/сессии incidents.log. Source review ограничен транспортными границами и APP_NAME/store/UI. Runtime, настройки, Git и сборки не изменялись. Сравнение — с опубликованным `docs/diagnostics/field-365-2026-12-03/ancs.md` и checkpoint 3.6.6.

## Разделение истории и новых процессов

| Phone / journal session | Phone-строки | Принадлежность |
|---|---|---|
| e40-334a / e40-2fa9 | 1–615 | До установки: Natro3.6.5; начало phone-хвоста обрезано. `operations.log:1057` подтверждает runtime3.6.5; сохранённый снимок также прямо указывает3.6.5 (`phone-incidents.txt:219`), boot1482 (`:222`). |
| 26b2-564b9 / 26b2-55fb8 | 616–622 | Короткий установочный процесс3.6.6; нет начавшегося ANCS route. Семь строк не доказывают crash. |
| 2ac6-57d90 / 2ac6-57c78 | 623–929 | 3.6.6 после package replacement в прежнем boot; версия `:623`, cleanup window `:624,627`. |
| df3-3a0a / df3-3739 | 930–1280 | Холодный старт3.6.6; версия `:930`, LOCKED_BOOT_COMPLETED/boot1483 `:933`. |
| dcd-36ac / dcd-343a | 1281–1600 | Последний холодный старт3.6.6; версия `:1281`, boot1484 `:1284`; это процесс manifest. |

Три сохранённых phone-incidents — **история3.6.5**, а не ошибки3.6.6: два7042 от03.12 (`phone-incidents.txt:6–216`, версия`:7`) и e40 от04.12 до установки (`:218–343`, версия`:219`). В e40 текущий phone-хвост также показывает C4 hello WRITE133 (`phone.txt:94–102`, phase VERIFYING_PEER), затем два WRITE status6 (`:171–182,240–253`); сохранённый incident — WRITE242 (`phone-incidents.txt:342`). После четырёх handshake failures прежняя версия восстановилась на owner16 (`phone.txt:369`, READY46941). Это не CONNECTION133 в WAIT_SYSTEM_CONNECTION и не регресс3.6.6.

`incidents.log:18–19` — external_process_lifecycle в новом warm2ac6, elapsed363504/363513; main в снимке RUNNABLE/nativePollOnce. Это не зафиксированный ANCS fault или main stall. Единственный сохранённый main_unresponsive — старый ea9 от02.12 (`incidents.log:4–5`); он не объясняет нынешнюю APP_NAME задержку.

## READY: actual connect отделён от запуска процесса

| Сессия | Phone-session→READY | Controller start→READY | Actual connect→READY | connectGatt call | Источники phone.txt |
|---|---:|---:|---:|---:|---|
| warm2ac6 | 359829→377984 = **18155 мс** | 367839→377984 =10145 мс | 372274→377984 = **5710 мс** | 2 мс | 623,630,678,771 |
| cold df3 | 14859→24443 = **9584 мс** | 15641→24443 =8802 мс | 20768→24443 = **3675 мс** | 9 мс | 930,941,991,1092 |
| cold dcd | 13997→24437 = **10440 мс** | 15279→24437 =9158 мс | 21031→24437 = **3406 мс** | 29 мс | 1281,1292,1359,1444 |

Во всех трёх READY: owner2, failures0; diagnostic attempt сообщает connect_calls1/reassert_calls0. Это reducer READY, а не физическое подтверждение связи/показа. Warm-пауза примерно8 с до controller start — явно установленное package-replacement cleanup window (`phone:624,627`); не следует прибавлять её к actual connection attempt или сокращать без отдельного доказательства.

В новых строках616–1600 не обнаружены v2-error, status133, REASSERT_SAME_GATT, WAIT_SYSTEM_CONNECTION, controller outcome=DROPPED/FAILED. Максимумы очереди transport callbacks в сохранённых агрегатах —20/41/25 мс (warm/cold/cold, `phone:818,1180,1523`). Максимумы отдельных выведенных callback-run —8/8/17 мс (`:881,1074,1402`); меньшие значения объясняются тем, что это только logged samples, а агрегат учитывает и подавленные строки. Их нельзя смешивать с controller queue558 мс ниже. Записи disposition=handler_check_required отражают границу перед последующей проверкой, а не доказательство принятия любого callback. Признаков stale-owner acceptance в просмотренных цепочках нет; это не исчерпывающая проверка всех гонок.

После READY warm и первый cold остаются готовыми65,106/44,125 с, затем переходят WAIT_RADIO при radio=false (`phone:894,900,1232,1237`), а не из-за ANCS retry failure. Application owner0 после close подтверждён `journal:3584,4501`, native_release=unobserved. Последний cold остаётся без down-transition доelapsed78279, то есть53,842 с послеREADY; это короткое наблюдение.

В FIELD365 warm actual connect→READY было61608 мс, cold wrapper-return→READY3886/4096 мс. Сейчас warm эпизод заметно быстрее, но он не встретил133 и не упражнял recovery fix. Прямое приписывание ускорения правке3.6.6 неправомерно. Для сопоставимой cold-границы нынешние wrapper-return→READY равны3666/3377 мс; разные единичные boot не дают статистики ускорения.

## Первая доставка: CP/DS/UI и объяснение длинного warm-интервала

| Сессия | NS→selected | ATT ожидание | CP write callback | Write→первый DS | NS→decode COMPLETED | NS→UI SUBMITTED | Phone-источники |
|---|---:|---:|---:|---:|---:|---:|---|
| warm2ac6 | 0 | 1 мс | 115 мс | 6 мс | **123 мс** | **6774 мс**, включая vehicle hold | 837,847–849,864–866 |
| cold df3 | 0 | 402 мс | 315 мс | 535 мс | **1255 мс** | **1496 мс** | 1104,1110,1123,1133 |
| cold dcd | 0 | 2 мс | 174 мс | 1305 мс | **1483 мс** | **1788 мс** | 1475,1491 |

Завершённые notification requests имеют write_status0. NS — локальное наблюдение на Android, не время создания уведомления на телефоне. Cold df3 имеет stage=DEFERRED (`phone:1104`), затем dispatch с ATTwait402 мс (`:1110`): задержка доказана, конкретная занявшая слот операция этой строкой не установлена. В latest dcd большая доля первого пути —1305 мс после успешного CP write до DS; лог не отделяет iOS/радио/Android stack.

**Warm6774 мс не являются доказательством новой ANCS/UI блокировки.** Уведомление принято и декодировано быстро; ARRIVED399498, затем DEFERRED_VEHICLE399505 с paused=true/vehicle=true (`phone:848–849`, `journal:3173`). После RESUMED405961 (`phone:864`) DEFERRED_RELEASED405964 и SUBMITTED405991 (`:865–866`): от resume до submission30 мс. Журнал подтверждает external overlay resume и attach (`journal:3221–3223,3228–3230`). Существующий guard объясняет основную задержку; отключать hold, TTL или защиту от повторного показа по этому эпизоду оснований нет. Значения vehicle-properties здесь не декодируются заново.

В cold доставка от decode до SUBMITTED занимает ещё241/305 мс. В FIELD365 NS→UI было2245/1733 мс; текущие1496/1788 мс не образуют последовательной регрессии. Все popup_submitted=true при pixels_verified=false: физический показ не доказан. REPLAY_SUPPRESSED после label/snapshot refresh не означает потерю нового уведомления.

## APP_NAME: новое доказательство остаточной локальной задержки

| Сессия / строка phone | Handler wall / CPU | Перед входом в store monitor wall / CPU | Catalog update | Последующие стадии |
|---|---:|---:|---:|---|
| warm2ac6 /851 | 189 /3 мс | **179 /0 мс** | 1 мс | mirror notify1 мс, summary1, snapshot6 |
| cold df3 /1138 | 162 /7 мс | **152 /1 мс** | 0 мс | mirror notify2 мс, summary1, snapshot3 |
| cold dcd /1500 | 596 /3 мс | **582 /0 мс** | 0 мс | mirror notify1 мс, summary9, snapshot1 |

В latest handler идёт26085→26681 мс; APP_NAME завершается26685 (`phone:1500–1501`). Поступившие за это время TELEMETRY ожидает558 мс (26128→26686, `:1502`), BATTERY176 мс (26514→26690, `:1494,1505`), REMOTE_FRAME191 мс (26515→26706, `:1495,1508`). Они затем завершены без drops/failures (`:1504,1507,1509`). Первый popup уже SUBMITTED26271 (`:1491`), поэтому этот APP_NAME-handler не объясняет основную задержку первой доставки DS→UI.

Исходники checkout192842c237d2ecc3b96650a587a33f5c732e5930:

- `app/src/main/java/dezz/status/widget/phone/PhoneAppIconStore.java:259–271`: STORE_LOCK_WAIT начинается перед `synchronized(this)` и закрывается первой операцией внутри; CATALOG_UPDATE измеряется после захвата. Интервал включает также возможное descheduling. Владельца монитора/его stack в архиве нет; **582 мс нельзя объявить доказанным fsync, Binder или чистым lock contention**.
- Тот же файл`:221–250,284–343,364–380,484–518`: общий монитор защищает также catalog/filesystem операции, чтение и decode drawable, сохранение результата icon download и catalog serialization/write. Сетевой download`:356–362` выполняется **вне** монитора. Поэтому широкая критическая секция — конкретный source-кандидат для устранения блокировки, а не доказанный виновник каждого события.
- `PhoneNotificationCardView.java:680–708`: drawable для карточки читается на отдельном ICON_READER, результат применяется с guard. Это уже background read; controller всё равно может ждать общий store monitor. `journal:3816,4785` показывает icon resolution298/499 мс, пересекающийся с cold APP_NAME интервалами; warm resolution181 мс происходит значительно позже (`journal:3231`, elapsed406161), уже после vehicle release. Корреляция cold не устанавливает владельца lock и не объясняет все три случая.
- Исправление3.6.6 сохраняет существующее learned/restored name при пустом incoming (`PhoneAppIconStore.java:236–245`) и сохраняет equal-name no-op (`:274–280`). Catalog stage0–1 мс согласуется с дешёвым путём, но без changed flag/catalog snapshot не доказывает FIELD-результат именно name-preservation. Оно не обещало убрать остальные store-lock waits.

## Следующие шаги и границы приёмки

| Приоритет | Конкретный остаток | Направление следующей доработки |
|---|---|---|
| P1 локальная отзывчивость | В трёх сессиях повторяется pre-monitor wait152–582 мс, последняя задержка держит controller queue | Сузить общий monitor PhoneAppIconStore: snapshot необходимых данных под lock, тяжёлое file/decode вне lock, revision/invalidation guards при применении результата. Выбрать минимальный подтверждённый путь после измерения владельца; concurrency/failure tests обязательны. Сохранить first-notification durability, backup/maintenance boundaries и защиты late icon. Не отправлять label update на занятый сетевыми загрузками executor. |
| P2 доставка | Cold ATTwait402 мс и DSwait1305 мс; физический popup не подтверждён | На нескольких новых уведомлениях разделить ATT owner/queue и внешнее ожидание DS; при необходимости добавить bounded owner/stage evidence. Не снижать таймеры GATT по этим интервалам. |
| FIELD transport | Новый warm успешен без133; прежние C4 handshake ошибки были до установки | Повторные обновления без reboot, прерывания разныхфаз, возврат после drain/owner0 и новое уведомление; внешние133 и стабильность штатных Bluetooth-профилей остаются OPEN. |

Успешный warm и два cold — положительный ограниченный FIELD3.6.6. GATE-061/096 не закрыты; нет доказательств необходимости менять sole owner, полные8 с actual attempt, registration proof, close/drain, radio или pairing. Дополнительная runtime-правка в рамках этого просмотра не выполнялась.

## Качество доказательств и прочитанные требования

`manifest.json:13,23–25`: текущие journal/phone writer errors и disk failures0; controller48 received/48 completed, dropped/failed0, diagnostic failures0. Но phone export ограничен1600 строками, read_evicted_lines_observed3964; sampling/suppression включены. Journal repaired1tail/discarded3054bytes; это реальный ремонт хвоста, не доказанный текущий отказ диска. Phone-writer snapshot снят позже header:79319 против75027 мс, явно snapshot_not_atomic. Текущие incident counters0 не аннулируют старые дисковые снимки. Отсутствие строки в bounded export не доказывает отсутствие события.

Перед source review: AGENTS; remote branch/HEAD подтверждены основной задачей, локально HEAD192842c237d2ecc3b96650a587a33f5c732e5930; `requirements.py check` PASS24modules/449canonicalrows. Прочитаны COMMON_RU, текущие ANCS/DIAG/3.6.6 строки CURRENT_REQUIREMENTS_RU, README routing, ANCS module и NOTIF-001…009; checkpoint `docs/tasks/2026-12-03-366-ancs.md`. Поиски APP_NAME/3.6.6/store_lock_wait и store/каталог/NOTIF-009 просмотрены по всем возвращённым страницам; S311/S312/S313 snippets, полный S313@35d194fff909f3ea, релевантный контекст S099@35d194fff909f3ea прочитаны. Полный ledger/вся историческая база не перечитывались.

Профильные ID: ANCS-001/002/003/006/012/013/014/015, DIAG-001…004/008/009; NOTIF-001…009 — доставка, сохранение catalog name и UI-границы. GATE-061/096 — OPEN FIELD, не заменены наличием successful READY. SOURCE/TEST/APK/PUBLISH3.6.6 остаются историческими фактами выпуска; данный документ добавляет только ограниченные FIELD-наблюдения и OPEN задачи. Новых требований и закрытий gates не вводится.
