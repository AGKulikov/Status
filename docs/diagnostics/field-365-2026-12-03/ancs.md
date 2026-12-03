# ANCS FIELD 3.6.5 — архив 03.12.2026

**Результат: частичный положительный FIELD, существенная задержка после обновления остаётся.** Новый переход 3.6.5 реально сработал: первый доказанный 133 в WAIT_SYSTEM_CONNECTION немедленно запустил единственную разрешённую повторную попытку. ANCS восстановился в том же boot до перезагрузки. Однако до reducer READY прошло 73,560 с от начала phone-сессии, из них 61,608 с от первого actual connect. Два следующих холодных старта успешны; локальная доставка первых уведомлений завершилась без ошибки CP/DS, но заняла 2,245/1,733 с до UI SUBMITTED. Есть отдельно наблюдаемая задержка APP_NAME-handler 845 мс, задержавшая BATTERY в очереди на 444 мс.

## Источники и область

Архив SHA-256 `1530c50e20952ae77a98a90404b7ffd63e30f1bce6c31be21f35641a4913df87`; распакованные источники `diagnostics-2026-12-03`. Manifest: версия3.6.5/code208021398, journal-сессия `e18-32b2`, uptime66004 мс (`manifest.json:3–8`). Ссылки вида `phone.txt:859` — строка исходного распакованного файла. Wall time в phone — МСК; точные интервалы ниже считаются по monotonic elapsed. В последних boot wall clock корректировался примерно на1–2с, поэтому вычитать wall timestamps для точных интервалов нельзя.

Проверены phone.txt, phone-incidents.txt, journal.log, относящиеся к ANCS операции operations.log и заголовки/причины incidents.log. Исходники, runtime, registry, настройки, сборки и публикации не менялись. Для сравнения использованы FIELD3.6.4 и checkpoint исправления3.6.5.

## Сессии: старое не смешано с текущим

| Phone / journal session | Строки phone / journal | Что доказано |
|---|---|---|
| df6-337e / df6-30b6 | 1–532 / 1–1837 | Предшествующий процесс Natro 3.6.4 того же boot: `operations.log:619` прямо содержит session=df6-30b6 и app=3.6.4. Начало phone обрезано; версия установлена корреляцией с runtime-журналом. Проверка updater APK3.6.5 в journal1796/1798 сама по себе runtime-версию не устанавливает. C4 status242/1 и последующее восстановление относятся к3.6.4. |
| 6bf8-3a482 / 6bf8-3a00f | 533–539 / 1838–2121 | Новый процесс явно3.6.5 (`phone:533`), elapsed238726. Семь строк phone сами по себе не доказывают crash: journal продолжается доelapsed245041. |
| 7042-3c098 / 7042-3beb0 | 540–985 / 2122–3613 | Явно3.6.5 (`phone:540`), тот же boot после установки; 133, retirement и READY до последующего радио-off. |
| e63-3bde / e63-395d | 986–1300 / 3614–4865 | Явно3.6.5; следующий boot с elapsed15327 на начале phone. |
| e18-35f5 / e18-32b2 | 1301–1600 / 4866–5641 | Явно3.6.5; ещё один boot с elapsed13814; текущая экспортируемая сессия. |

Phone и journal имеют разные суффиксы session; фильтрация phone по полному manifest-session ошибочно исключила бы текущий процесс. Сброс elapsed и новые PID различают boot; строки radio=false (`phone:970,1285`) не устанавливают, кто инициировал перезагрузку.

В `phone-incidents.txt` три сохранённых снимка: df6/C4status242 (`:6–135`), 7042/первый callbackless timeout (`:137–216`) и 7042/133+retirement (`:218–347`). Часть контекста повторена. Текущий `incident_captured=0` относится к e18 и не аннулирует эти дисковые снимки. Текущих e63/e18 среди них нет. `incidents.log:21–22` — external_process_lifecycle в раннем7042, не ANCS failure и не доказанный main-stall; единственный сохранённый main_unresponsive (`:11–12`) принадлежит старому ea9 от02.12.

## После установки: таймеры работают, общее ожидание всё ещё велико

| Событие в7042 | Elapsed, мс | Доказательство |
|---|---:|---|
| Начало phone-сессии |245915|phone540|
| Package-replacement cooldown ещё7359мс; controller стартует |246562 →253929|phone544,547|
| Первый actual connect, owner2 |257867|journal2505; operations939; wrapper-return phone594=257868|
| Callback не получен за первую8с попытку, регистрация доказана |265884|phone617; incident201|
| Два callbackless reassert на owner2 |267021,277927|operations954,957|
| Первый133: receipt/обработка |287871/287873|phone684–685|
| Новый переход: action=reassert, CANCEL старого deadline, STOP_SCAN, REASSERT_SAME_GATT, ARM8000 |287880…|phone687,689|
| Реальный post133 reassert на том же owner2 |287890|journal2764; operations963; phone692 connect=true|
| Нет прогресса; attempt age8010мс, бюджет исчерпан, RETRY_DRAINING |295900…|phone705–706|
| Возврат close: public owner0; native release неизвестен |295914|journal2820–2821; operations968|
| Прежний settle2000мс завершён; новый actual connect owner5 |298438|phone711,727,730–738; journal2851; operations972|
| Новый owner тоже делает один callbackless reassert |307411|journal2922; operations975|
| Callback status0/CONNECTED |314465|phone777; journal2973; operations976|
| Reducer READY / route-status READY |319475/319743|phone859/863|
| Уход READY→WAIT_RADIO / radio=false |393617/393658|phone964/970|

Первый133→actual reassert: **19мс**. Старый deadline ожидался на285940+4350=290290 (`phone:675`): исправление сэкономило около**2,4с** оставшегося ожидания. Полная восьмисекундная попытка сохранена:8010мс до решения о retirement. Поля known133=false/post133=0 в строке решения687 описывают предыдущее состояние; actual dispatch journal2764 уже показывает known133=true, выданную попытку1 и остаток0. Это не противоречие.

Первый actual connect→reducer READY **61,608с**; phone-session→READY **73,560с**; controller start→READY **65,546с**. Второй actual owner connect→READY **21,037с**, из них16,027с до первого успешного connection callback и5,010с от callback до READY. READY сохранялся примерно74с до radio-off. Следовательно, восстановление после обновления без предварительного reboot **наблюдается один раз**. Это новое положительное свидетельство ANCS-001, но внешний133 и длительное ожидание не устранены.

По видимой последовательности новый public owner создаётся после close→owner0 и settle прежнего. Нет наблюдаемого параллельного GATT, повторного сопряжения или radio-toggle ради этого восстановления. `native_release=unobserved` остаётся честным пределом доказательства внутреннего состояния Android stack.

## Холодные старты и точные границы READY

| Сессия | Phone-session→reducer READY | connectGatt wrapper-return→reducer READY | Connection callback→reducer READY | Источники |
|---|---:|---:|---:|---|
| e63 |11479мс:15327→26806|3886мс:22920→26806|2396мс:24410→26806*|phone986,1061,1074,1155|
| e18 |10030мс:13814→23844|4096мс:19748→23844|2412мс:21432→23844*|phone1301,1362,1378,1463|

Для холодных boot отдельная запись actual connect-start в доступном журнале отсутствует; поэтому таблица прямо использует **wrapper-return**, а не выдаёт его за dispatch. (*) Connection callback здесь — timestamp подробной phone-строки; собственные диагностические elapsedMs до callback равны1496/1687мс. `route-status READY` приходит позже reducer: e63elapsed26928 (`phone:1159`), e18elapsed23970 (`:1465`). В e18 затем ACTIVE и delivery_ready=true на23977 (`:1469–1471`). Ни краткий delivery_ready=false до ACTIVE, ни INVALID_PRESENTATION с delivery_id=none до поступления уведомления не являются доказательством потерянного уведомления.

В e63/e18 не обнаружены новые v2-error, ненулевые write-status завершённых запросов, dropped/failed controller. В e63 shutdown/radio-off начинается послеelapsed73387 (`phone:1276–1285`); текущий e18 остаётся работоспособным до конца phone-хвостаelapsed66275. Эти короткие интервалы не доказывают длительную стабильность.

## NS→CP→DS→UI: где находится задержка

| Первый новый notification | NS→selected | ATT ожидание | CP write callback | После write→первый DS | NS→decode COMPLETED | NS→UI SUBMITTED |
|---|---:|---:|---:|---:|---:|---:|
| e63 |0|1мс|224мс|1888мс|2115мс|2245мс|
| e18 |0|8мс|199мс|1220мс|1430мс|1733мс|

Источники e63: request stages `phone:1188–1189`, controller `:1191–1200`, UI`:1201–1203`; e18: `:1481,1494–1495,1497–1508`. У обоих write_status0, один DS-fragment, completed; на UI popup_submitted=true, queue0/deferred0, sink failures0. От decode до UI ещё130/303мс; UI ARRIVED→SUBMITTED24/112мс. Главная доля времени первой доставки — ожидание DS после успешного CP write, а не ожидание в ATT очереди. Это **локальный интервал от получения NS**, не время от создания уведомления на iPhone; причиной именно iOS, радио или Android stack эта запись задержку не локализует. `pixels_verified=false`: факт появления на экране не доказан.

В7042 сохранены NS batches сpreExisting1 (`phone:909`, cumulative records256), но нет logged notification-attribute requests/completions. Отсутствие запроса при старых NS-записях не доказывает пропуск нового уведомления. В e18 после начального burst есть явный новый added/preExisting0 (`phone:1477`) и позднее removed (`:1575`); декодированное новое уведомление прошло цепочку.

**Отдельная локальная задержка e18:** APP_NAME received25458, HANDLING25502 (`phone:1501,1506`), COMPLETED26347 (`:1518`). Это845мс внутри обработки и889мс отreceipt. Поступивший BATTERY25904 получает HANDLING26348: очередь444мс (`:1513,1519`), затем завершён26350 (`:1521`). В e63 аналогичный APP_NAME-handler192мс (`:1200,1205`). Первый popup e18 уже SUBMITTED25672 — эта длинная обработка не объясняет его основную DS-задержку. Внутренний виновник845мс по текущему trace неизвестен; нужна узкая разбивка handler/notification-mirror/cache, а не предположение о fsync или повторная правка GATT таймеров.

У текущего e18 callback counters показывают max_queue_delay119мс (`phone:1533`), хотя строка этого агрегата сама имеет queue_delay1мс: максимум относится к ранее обработанным/агрегированным callback, а не к данному событию. Controller max444мс подтверждён конкретным BATTERY. В конце controller47received/47completed, dropped0/failed0 (`phone:1594`, manifest23). Все сохранённые callback-run dispositions — handler_check_required; по ним нельзя объявлять каждую последующую проверку принятой, но свидетельства ошибки ownership/stale acceptance не найдено. Повторный UI REPLAY_SUPPRESSED после обновления app-name (`phone:1522–1523`) не равен потере нового уведомления.

## Сравнение с FIELD3.6.4 и остаточные задачи

FIELD3.6.4: warm1998 не достиг READY до shutdown примерно через69,5с от первого connect; первый133 ждал очередного scheduled retry ещё~2,98с. Два coldboot READY9,531/9,910с отphone-session, NS→UI5,261/1,239/0,350с. Сейчас warm7042 достиг READY; обещанный узкий переход3.6.5 действительно выполнен и сэкономил~2,4с. Приписывать весь успех новой правке причинно нельзя: второй owner в этом запуске получил status0, чего прежний архив доshutdown не показал. Значения разных единичных уведомлений не являются статистикой ускорения/регрессии.

| Приоритет | Остаток / следующий конкретный шаг | Статус доказательства |
|---|---|---|
| P1 | Довести скорость/надёжность post-update recovery: сейчас61,608с отactual connect доREADY, первый133 спустя~30с, второйowner вновь ждётcallback. Сохранять8с реальной попытки, registration proof, sole owner и close/drain; не сокращать таймеры вслепую. Повторить обновление без reboot и новое notification послеREADY, сопоставляя Android/Helper время. | Медленное восстановление доказано; первопричина133/отсутствияcallback неизвестна. Один успешный эпизод не закрывает GATE-096. |
| P2 | Локализовать845мс APP_NAME-handler и444мс ожиданияBATTERY отдельными границами реальных операций. | Конкретная локальная задержка доказана; виновный внутренний вызов неизвестен. |
| P2 | Уточнить первые1,888/1,220с ожиданияDS послеCP write и физический popup; сравнить несколько новых уведомлений после установившегосяREADY. | Локальная цепочка без ошибок доказана, внешняя причина/полныеpixels неизвестны. |
| FIELD | Проверки radio-off наCONNECTING/VERIFYING/subscriptions, return до/послеterminal, C4/неполногоHelpergraph, штатныхHFP/A2DP, повторныхобновлений. | GATE-061/096 остаютсяOPEN. Эти дваcoldboot и одинwarm не заменяют матрицу. |

C4 status242/1 в df6 (`phone:72,77,132,138`) с восстановлением (`:268,271`) — аномалия прежней Natro 3.6.4: runtime-версия подтверждена `operations.log:619`. Это не новый регресс3.6.5; нынешний known133 fix не обещал исправить иной статус.

## Пределы диагностического доказательства

Manifest13/23: текущие writer errors/disk failures0, phone malformed/conflicting0, incident write/read/capture failures0. При этом ремонт частичных хвостов **реален**: journal2tails/5307discardedbytes, phone1286repairedbytes; phonecompaction4308lines и observed eviction4373. Это сведения о потере/восстановлении границ, а не доказательство текущего отказа диска. Текущий снимок phone_writer сделан позднее заголовкаmanifest —70664 против66004мс (`:24–25`), snapshot_not_atomic. Телефонный хвост1600 строк, incidents3×128 и sampling означают, что отсутствие строки не доказывает отсутствие события. Phone phone-incidents и operations содержат прошлые boot; версии и счётчики не переносятся между процессами.

## Прочитанные требования и границы приёмки

Рабочий checkout release/natro-3.6.5, HEAD038d953e2f01df9300e96b307d56e4cebbd3b618, remote подтверждён основной задачей; runtime выпускаdcf17df9e51081f3e5c6fcfbb426a71f507f2726. `requirements.py check` PASS:24modules/449canonicalrows. Прочитаны AGENTS, COMMON_RU, соответствующие текущие строки CURRENT_REQUIREMENTS_RU (ANCS/DIAG и публикация3.6.5), порядок README требований; полный ANCS.md и строки GATE-061/096 (058/060 просмотрены только как внешние физические gates, здесь не оцениваются). Поиск ANCS/DIAG-OBS/133 просмотрен на всех81результатах; отдельные поиски3.6.5/known-133/ANCS-015 иDIAG-001/004 использованы для свежих уточнений. Полностью прочитанные профильные разделы: S300, S308, S309, S310 редакции2de5e70dcb1ccb29; checkpoint `docs/tasks/2026-12-02-365-ancs.md`, прежний FIELD3.6.4.

Связанные существующиеID: ANCS-001/002/003/006/012/013/014/015, DIAG-001…004/008/009; доставка NOTIF/UI используется как граница наблюдения, еёruntime не проверялся/не менялся. Полный GATE-061 требует прерываний разныхфаз, fresh epoch послеowner0/drain и новогоnotification; GATE-096 включает повторноеобновление безreboot и штатныйBluetooth. По этому архиву: **переходknown133 FIELDнаблюдён; post-update recovery одинположительныйэпизод; общиеGATE-061/096 OPEN**. НовыхID, ослаблениятребований и закрытияфизическихgates нет.
