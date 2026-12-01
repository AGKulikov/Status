# Natro 3.6.3 — восстановление ANCS и диагностика запуска

## Поручение, база и чтение требований

Пользователь после полевого разбора 3.6.2 поручил: «Исправляй, а также улучшай
логи чтобы исправить и анкс и навигатор и спрутхаб».
База — `b71509d74209617c09984750a253c31c251ddfa0`, ветка
`release/natro-3.6.2`; локальная и удалённая головы совпали, дерево было чистым.
Новая рабочая ветка — `release/natro-3.6.3`. Кандидат Natro 3.6.3 / 208021396;
последний опубликованный выпуск пока 3.6.2. Runtime базы —
`b26dbba9389c360398fd954923caea524b5e3d4d`.

Основание — [полевой разбор](../diagnostics/ANCS_FIELD_3_6_2_2026_12_01_RU.md)
архива SHA-256 `ba076a2cf6a849dcba3ab2aa5dee1a4a56d20785b80b21f4f1d0698f029f5d00`.
До реализации проверены AGENTS, COMMON/CURRENT, README/UPDATING/template
требований, ANCS/NAV/REL, применимые GATE-061/096 и контракт backup.
`requirements.py check`: 24 модуля / 449 канонических строк, исходная редакция
`64a29c97a5478882`. Поиск ANCS-003/006/013/015, NATRO-031, DIAG-008,
provider и fresh-CONNECTING дал 27 разделов; поиск GATE-061/096,
NAV-019 и DIAG-001/009 — 26. Прочитаны текущие S294 и S299–303,
DIAG S097/S106 и полные применимые строки модулей/критериев.
Исторические provider-совпадения Музыки, навигационных стилей и прежних
релизов не означают изменения этих подсистем. Профильные исполнители
проверяют дополнительные зависимости перед изменением своих файлов.

## Разрешённый состав до реализации

Прежнее ограничение диагностических выпусков 3.6.1/3.6.2 «не менять
retry/reducer» заменяется текущим прямым поручением только для описанных ниже
подтверждённых дефектов и ограниченного восстановления. Единственный владелец,
проверка телефона, close/drain/settle, pairing, WAL и защита неизвестного owner
не заменяются. Неизвестная причина исходного 133 не считается установленной.

| Требование / связи | Изменение и приёмка | Начальный статус |
|---|---|---|
| ANCS-002/003/006/013/014/015, GATE-061/096 | Защитить свежий CONNECTING от обоих presence-путей: silent-registration recovery и fallback reassert. Возраст относится к текущей попытке/token, не только к созданию wrapper. Сохранять ускорение действительно ожидающего owner | SOURCE/TEST OPEN |
| ANCS-003/015 | Отдельно ограничить повторы после подтверждённого 133 без прогресса: короткий бюджет с одной реальной попыткой повторного connect перед прежним безопасным retirement. Не закрывать/заменять OWNER_UNPROVABLE; не менять общий 8-секундный deadline первичного подключения | SOURCE/TEST OPEN |
| ANCS-006, DIAG-001…004/008/009 | Писать фактический результат reducer, исходный status, возраст текущей попытки/последнего callback, расход/остаток бюджета, этапы close/drain. Не терять 133 за последующей формулировкой о молчании callback | SOURCE/TEST OPEN |
| NATRO-031 | Сохранить bounded compatibility retries внутри текущего auth dialogue и повторное использование вывода ключа только для тех же параметров. Ограничить число/общее время и корректно отменять устаревшее поколение. Не снимать parser guard, не менять Base64/wire protocol без отдельного доказательства | SOURCE/TEST OPEN |
| NATRO-031, DIAG-003/004/009 | Разделить очередь, cache-hit/KDF, подпись, challenge, отправку/ответ, retry и reconnect монотонными временами и correlation IDs; без пароля, соли, proof, ключа и токенов | SOURCE/TEST OPEN |
| DIAG-003/007/009, NAV-004/005/011/019/020/021 | Связать dispatch → системный старт процесса → endpoint/handoff; отличать provider-start timeout, remove-task и отсутствие причины. Пара с Navigator 30.3.0 Natro 3.6.3 / 739564640 добавляет ранние factory-метки и ограниченные main-stack snapshots по дополнению ниже. Не менять launch retry, white-frame gate, живую surface и правила показа | SOURCE/TEST OPEN при фиксации состава |
| DIAG-001…004/009 | Сохранить ограниченные асинхронные очереди, opt-in, redaction, счётчики пропусков; сбой диагностики не меняет приложение. Нет IO на main/callback и reentrant чтения coordinator внутри effect batch | SOURCE/TEST OPEN |
| Backup/defaults, REL-002/003 | Пересмотреть затронутых владельцев хранения; версия 396 без новых defaults/roots, сохранение explicit/unknown/effective значений и границ миграции | SOURCE/TEST OPEN |
| REL-001…011/013…017 | Полный CI, опубликованное точное дерево, прежний сертификат, API28/v2/v3, metadata обновления поверх 3.6.2, readback канала. Совместимая пара Natro 3.6.3 / 208021396 + Navigator 30.3.0 Natro 3.6.3 / 739564640; Helper 71 остаётся прежним | APK/PUBLISH OPEN |

Точный состав Natro-side / Navigator-mod для ранних process/provider milestones
зафиксирован дополнением ниже **до** изменений мода. Без внутренних меток
невозможно обещать определение конкретного зависшего provider. Диагностика
недоступного процесса/стека должна оставлять явный unknown.

## Дополнение до реализации Navigator и уточнение SprutHub

Для ранней диагностики выпускается совместимая пара: Natro 3.6.3 / 208021396
и Navigator `30.3.0 Natro 3.6.3` / 739564640. Baseline Navigator — подписанная
3.5.8, SHA-256 `364e1cd52edf67cf1a735cc589ecfe54db80cccfd8f7a3858485ea489a1ad778`.
Helper 71 не меняется. Протокол карт и остальные ограничения сохраняются.

У существующего passport provider уже максимальный initOrder, поэтому
добавление ещё одного provider не гарантирует наблюдение раннего зависания.
Новый provider не добавляется. Точное поле `android:appComponentFactory`
меняется только с `androidx.core.app.CoreComponentFactory` на собственный
`ru.natro.navigation.NavigatorDiagnosticComponentFactory`. Наш подкласс
сохраняет вызовы неизменённого super для Application/Provider и меток Activity,
compat-wrapper semantics и прежние исключения; Receiver/Service наследуются
без переопределения. Compile-only ABI stub нужен лишь компилятору и не должен
попасть в APK. Изменяются только версия/factory в manifest и собственный
`classes19.dex`; остальные vendor DEX и payload сохраняются побайтно.

Ранний producer пишет ограниченные метки в Android Log до и во время создания
Application/Provider. Он не выполняет файловый IO, IPC или vendor init ради
диагностики и не запускает новые процессы. Один конечный worker работает
не более 20 с и пишет не более пяти снимков main, до 32 кадров в каждом;
общий объём меток и стеков — не более 12 KiB на процесс. Стек содержит только
class/method/line: без аккаунтов, сообщений,
Intent extras и содержимого исключений. Сбой наблюдения не меняет normal
factory behavior и не скрывает исключения компонентов.

Прямое поручение улучшить журнал распространяется на этот краткий ранний
producer, которому нельзя безопасно читать настройки Natro до запуска
компонентов. Это ограниченный эфемерный Log, а не новая постоянная запись:
подписка и сохранение в Natro по-прежнему требуют debug и READ_LOGS. При
отключённом/недоступном сборе источник явно unknown; наличие метки не доказывает
физическую карту или окончание всех provider init. Launch retry, white-frame
и surface policy не меняются.

Дополнительные gates: exact manifest allowlist и исходная factory/baseline,
правильный superclass/super calls/compat wrappers, отсутствие ABI stub в DEX,
побайтная сохранность vendor payload, пределы worker/stack, fail-open и
редакция sensitive input; подписанная пара, точный DEX и provenance в отчётах.

Для SprutHub выбран предел **24 повторных запроса fresh challenge после начального**
(**максимум 25 proof attempts**) и **45 с на текущий auth context**.
Совместимость parser и общий диалог сохраняются; исчерпание любого предела,
отмена/смена поколения или отключение прекращают диалог контролируемо.
Cache вывода ключа допускается только при совпадении прежних входных условий,
секреты и proof в журнал не передаются. Проверки должны отдельно подтвердить
оба лимита, отмену и отсутствие нового полного KDF на каждом fresh challenge.

## Уточнение ANCS deadline до соответствующей правки

Плановый CONNECTING deadline может сработать после задержанной фактической
отправки connect/reassert. Если текущая попытка с тем же token уже отправлена,
нужно дать только остаток её собственного окна: максимум 8 с от actual dispatch,
а не классифицировать свежую попытку как отказ. Старый token игнорируется;
повторная проверка не начинает новое 8-секундное окно и не продлевает его
событиями presence. Общий connect timeout не сокращается.

Попытка, которая ещё не отправлена или удерживается process gate, не получает
бесконечных продлений. Сохраняется конечный предел acquisition, явное состояние
ожидания gate и fence неизвестного owner; отсутствие dispatch не разрешает
второй GATT. Отдельные проверки: delayed dispatch + прежний deadline, точное
истечение оставшегося окна, stale token, gate blocked/unstarted и отсутствие
вечного обновления таймера. Это уточнение ANCS-003/014/015 и DIAG-008,
записанное до изменения этой ветки.

Число Sprut 24 выше означает именно **restarts**, а не полный счётчик challenge:
начальная proof attempt плюс не более 24 повторных; лимит 45 с общий для context.
Это устраняет неоднозначность прежней краткой записи «24 challenge» и не меняет
parser guard, cache/credential scope, generation cancellation или privacy.

## Проверки перед выпуском

- ANCS: deferred Classic presence и немедленная/поздняя регистрация; нормальный
  callback через 0,7–1,2 с не создаёт ошибки/повтора и не расходует budget.
  Проверить оба пути, каждый новый reassert и его собственный возраст.
- Известный 133 → одна реальная попытка → отсутствие прогресса → proven close/
  drain/settle → один replacement. Успех, duplicate/late callback, stale timer,
  radio-off, close exception и неизвестный clientIf не создают второго owner.
- Truthful action соответствует accepted transition/effects; ошибки и
  переполнение diagnostic sink не меняют транспорт.
- Sprut: повторные совместимые/несовместимые proof, предел числа/времени,
  сохранение cache в диалоге, смена salt/settings, отмена/обрыв/устаревшее
  поколение; не повторять команды устройствам. Раздельные timing-поля и
  отсутствие секретов проверяются независимо от успеха авторизации.
- Navigator: синтетические start/kill/provider-timeout/remove-task/неизвестные
  события, correlation и ограничение объёма; отсутствие нового запуска или
  изменения карты только из-за диагностического deadline. При изменении мода
  проверить реальные APK/DEX hooks и совместимость пары.
- Полный Android/Python CI и релизные проверки после независимого review;
  статические inventory/settings/requirements проверки не заменяют FIELD.

## Передача и открытые вопросы

До реализации записаны состав и критерии; код в момент создания checkpoint
ещё не был изменён. Следующая фиксация описывает локальное состояние после
реализации и независимого review, до публикации source и полного CI.

## Фиксация исходников и локальных проверок 01.12.2026

SOURCE реализован локально и прошёл независимый review без оставшихся blockers.
Свежая текущая ANCS-попытка защищена в обоих presence-путях; delayed dispatch
получает только остаток actual-start+8с. Никогда не отправленный кандидат,
который ждёт чужой process gate, завершает acquisition по исходному deadline:
отменяется только его waiter и получается FAILED. Эта ветка не вызывает
generic teardown/drain, не закрывает чужой native owner, не удаляет других
waiters и не создаёт нового wrapper. Прежний shutdown teardown сохраняется.

Проверка реального adapter-кода и настоящего process gate подтвердила эту
границу; обратная mutation с generic teardown провалила соответствующий тест.
Известный 133 получает одну реальную same-wrapper reassert перед прежним
proven retirement; callback, полученный до начала текущей попытки, не тратит
её budget. Исходный status и фактическое действие остаются в журнале.

Sprut реализует24 restarts /45с, независимый deadline и generation guards,
snapshot credentials на dialogue и прежний cache только для совместимых
входных параметров. Navigator реализует выбранный factory hook, ограниченный
ранний Log producer и Natro-side сбор/классификацию. Correlation dispatch и
системных событий является временным сопоставлением, не доказательством причины
запуска. Прежний Navigator3.5.8 сохраняет protocol2; без нового producer ранние
внутренние этапы остаются unknown.

| Gate | Подтверждено на этой стадии | Не заменяет |
|---|---|---|
| SOURCE | Локальная реализация и независимый review; production frozen | Публикацию точного commit/tree |
| ANCS local TEST | 95 JUnit +8 replay реальных adapter methods/process gate, включая отсутствие побочного drain | Полный Android CI и устройство |
| Sprut local TEST | 13 JUnit; дополнительные real-WebSocket/crypto/redaction проверки подготовлены для CI | Полный CI, реальный SprutHub |
| Navigator local TEST | 15 pure-JVM; factory Robolectric/API28/D8 ожидают CI | Подписанный APK и физическую карту |
| Packaging local TEST | 9 проверок candidate/manifest tool | Подпись, DEX/payload и provenance готового APK |
| Storage/settings/requirements | 101 owner,48 editor sources /253 forms /3017 labels,24 modules /449 canonical rows | Полное backup/restore и FIELD |
| Full CI / APK / PUBLISH | OPEN | Локальные tests не закрывают выпуск |

[Storage review](../backup/FULL_BACKUP_CONTRACT_RU.md) охватывает полные diff
двух изменённых storage owners. После freeze обновлены только их fingerprints;
новых/удалённых owners, preferences/defaults/roots или адаптеров нет.
`BackupDefaultsMigration` SHA-256
`27c6758578e16c7740408d6eb102a7579cd4295332a5e21179181c4e7f264357`;
`AndroidCentralTransportV2` SHA-256
`502abcb40ed2bc504db6bdec3c0eb52d6478e7ef6de3ec6a7fa5835f4de479c5`.

Выполнены `python tools/check_backup_inventory.py`,
`python tools/audit_settings_editors.py --check`,
`python tools/requirements.py build`, `python tools/requirements.py check`
и `git diff --check`; все завершились успешно. Файлы inventory обновлены
только после содержательного review, не как обход проверки.

FIELD GATE-061/096, нагрузка KX11, первый системный GATT133, причина
Navigator provider-timeout, асинхронный fsync owner и полный backup/restore
остаются OPEN. Старые свидетельства и отчёты выпусков не переписываются.
