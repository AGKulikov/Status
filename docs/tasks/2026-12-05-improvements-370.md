# Доработки запуска и диагностики после FIELD3.6.9 — кандидат3.7.0

Текущий итог: **SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN**.
[Протокол выпуска](../releases/3.7.0/README_RU.md). Ниже сохранена история
подготовки; её прежние OPEN и промежуточные числа не подменяют итог выпуска.

USER «Давай, исправляй все» после обсуждения оставшихся задержек и пробелов журнала.
База release/natro-3.6.9 `29c6a737bbf6d6161edd7a5dccc3d6ea42ebf8c9` сверена через
connector remote ref; рабочая копия исходно чистая, создана release/natro-3.7.0.
requirements check24/449 PASS, revision232e9c415afdf3b6. Прочитаны AGENTS,
COMMON/CURRENT/routing/UPDATING, предыдущий FIELD checkpoint, DIAG S106/S300/S302,
backup контракт (основные правила и относящиеся поправки), S122/S318.
Root поиск DIAG/экспорт/журнал/хвост/диагности: все139sections просмотрены;
исторические QNX/автомобильные команды не относятся к изменению retention.
Поиск defaults/REL003/006:43sections просмотрены; действуют прежние REL/backup.
Профильные исполнители записывают своё чтение и критерии до правок.

| Требования и связи | Состав / критерии | Статус |
|---|---|---|
| ANCS001…015, NOTIF, DIAG, GATE061/096 | устранить повторное ожидание только при доказанном same-install/same-boot; полное окно безопасности, sole owner, ATT/teardown/bond сохранены; измерять старт | SOURCE/TEST/APK/FIELD OPEN |
| MUSIC-BOOT-MOD342/MUSIC-WAVE-DIAG | убрать подтверждённые лишние ожидания подготовки; прежние wifi/configured-delay/PLAY ownership/offline guards | SOURCE/TEST/APK/FIELD OPEN |
| NATRO031/DIAG | разделить auth queue/wall/CPU; обоснованные оптимизации без смены протокола, TLS/command/route guards | SOURCE/TEST/APK/FIELD OPEN |
| NAV019/020/021, MAP/CARD, DIAG | bounded startup CPU/sample lateness; legacy wire совместимость, карты/readback unknown не missing | SOURCE/TEST/APK/FIELD OPEN; vendor startup root cause OPEN |
| DIAG001…004/008/009 | bounded startup/update retention сверх обычного tail, opt-in/privacy/async/clear-generation/partial flags | SOURCE/TEST/APK OPEN; loss-on-power-failure FIELD OPEN |
| REL001…017, BASE004/006, UPDATE349 | exact-source fullCI, stable signer/v2/v3/API28, payload/native metadata/previous install-over, public updater readback | SOURCE/TEST/APK/PUBLISH OPEN |
| Backup / defaults |335…402→403, same403;334/404/schema mismatch rejected; explicit/effective/unknown сохраняются; новые runtime keys reviewed | SOURCE/TEST OPEN; full restore FIELD OPEN |

Номера: Natro3.7.0/code208021403, Navigator3.7.0/code739564647,
Music8/code24026529 при фактической правке. Previous369/Music7; Helper71,
подпись/пакеты/права/пользовательские настройки сохраняются. Новых canonical IDs
и отмен правил нет. Текущий выпущенный комплект369 не подменяется кандидатом.
Исходный FIELD: [разбор](../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_9_2026_12_05_RU.md).

Уточнение после source review: Navigator уже снимает bounded main-thread stacks
на2/5/8/12/18с. Новый состав должен дополнять недостающие CPU/самоизмерение sampler,
а не выдавать существующие снимки за новую функцию. Vendor native/XML init нельзя
переносить только по факту длительности. Оптимизации не равны гарантии ускорения
на KX11; все незакрытые FIELD отказы сохраняются.

## SOURCE freeze и review

[Исследование причин и ограничений](../diagnostics/STARTUP_FIXES_3_7_0_2026_12_05_RU.md).
Профильные checkpoints: [ANCS](2026-12-05-ancs-370.md),
[Music](2026-12-05-music-370.md), [Sprut](2026-12-05-sprut-370.md),
[Navigator](2026-12-05-nav-370.md), [export](2026-12-05-export-370.md),
[release](2026-12-05-release-370.md).

Root просмотрел runtime diffs. Независимые reviews ANCS gate и Music PASS.
ANCS lookup/Settings/prefs сreceivermain перенесены на existingcontrollerworker;
только sameinstall/sameboot window<8с наследуется. Music prewarm не включён,
lazylookup сохраняетfallback и повторно проверяетdeadline передbind. Sprut
exactnice10→0 толькоuncachedKDF иfinallyrestore. Navigator overdue sampling
coalesced, vendorinit/route/cards неизменны; missing/readbackunknown прежние.
Exportclear остаётсяasync сgenerationfence/pending; IO внеproducerlock, stale
pre-rename snapshot отбрасывается. Actualclear приprocessdeath доack не гарантируется.

Локальныепроверки профильныхисполнителей PASS, результаты не суммируются
с будущимполнымCI. Root actualbackupcore/version2/2 PASS безskips;
review8storageowners,101total, новыхowners/roots/settings/defaults нет.
335…402→403 migration testcase добавлен, AndroidCI OPEN. requirements24/449
и diffcheck PASS. SOURCE/targetedTEST PASS по всемстрокамплана в указанном
составе; fullTEST/APK/PUBLISH OPEN. FIELDspeed/fullrestore/activecard OPEN.

## Первый CI — исправление индекса настроек

Runtime1b2a808437f77298915a1fc56fab0e7449a8ddf0/tree2f1574c6c0914f8be039ec7f44028d38715aad9a
опубликован и независимо перечитан root. Orchestrator191b62d16490248abd3a68eef2580ff7b1026967,
CI47505739422 остановился до Android/Python tests: stale editor-inventory.json.
Причина — расширение TXTexport PhoneConnectorSettingsActivity сдвинуло строки
нижерасположенных методов и fingerprint. Root проверил diff: толькоlineoffsets+SHA,
48editors/253forms/3017labels прежние, asset catalog не изменён. Индекс
перегенерирован штатным auditor; --check PASS, backup101 и requirements24/449 PASS.
Тесты первого запуска не считаются пройденными; нужен новый exact-source fullCI.

## Второй CI и дополнительная ревизия нагрузки экспорта

Source8c9678d54e21b4a9aaf8b56753f5a2959d34c6bf/treeb49cc927a2abe1ec1bd29d1132a1daffe7fe75e3
и orchestrator536f6e6fb557899d1bb094da091269eee7e64277 опубликованы; rootremote
проверилsource. CI47505932642 прошёл source/settings/backup checks иproduction
compile, но остановился наunit-test compile:6использований Files.readString/
writeString в новом PhoneStartupExportTest отсутствуют вAndroidclasspath.
Испытания не выполнены; assertions не отменяются, fixtures переводятся наUTF8
через readAllBytes/Files.write.

До выдачи APK root дополнительно проверил стоимость нового startup retention.
Actual-class host harness показал representative337984B read/merge/write около
47мсCPU заdrain; при1с×120 это81MB read+write и5.7CPUс. AdversarialUTF8 приближается
к1.4GB IO. Это hostизмерение, не скоростьKX11, но avoidable amplification —
достаточное основание изменить writer перед выпуском. Подготовка подписи/
публикация приостановлены до boundedcheckpoint/cache исправления иновогоfullCI.
Исходная гипотеза «одна полнаязапись/сек достаточно лёгкая» не подтверждена.

## Третья фиксация исходников

Устранена измеренная amplification:7source-clock checkpoints+onefirstREADY,
≤8automaticclaims включаяошибки, overduecoalescing, unchangedrevision skipIO,
полная startupстрока≤768chars. ПервоеREADY закреплено в прежнем64reserve,
clear егоудаляет. Однаfuture сticket иremove-on-cancel, runningwriter
объединяет срочныепотребности; producerlock не включаетdiskIO.
15pureJUnitPASS; actualclassadapterreplayподтвердил1/3с/urgentREADY,1000повторов
иограниченнуюочередь, clearactiveIO/pending. Files.readString/writeString
замененысовместимымиAPI;6RobolectricintegrationожидаютfullCI.
Root пересмотрелдополнительныйdiffдвухowners (DiagnosticBundle/PhoneJournal),
backupinventory101безновыхowner/roots, settings48/253/3017прежние.
[Воспроизводимыйsyntheticинструмент](../../tools/benchmark_phone_startup.py)
иJavaharness сохраненывGit; hostCPUоценки невыдаютсязаKX11илиhardtimebound.
Release notes трёхприложений подготовлены; APK/PUBLISH ещёOPEN.

[Независимыйreviewэкспорта](2026-12-05-export-review-370.md) PASS: повтор15JUnit
иactualadapter/schedule, firstREADYburst/onefuture/clear. Rootпроверилфинальную
политикуwriter иотсутствиерасширениялимитов.

## Третий CI — два отказа и дополнительная ошибка записи

Source `495f54281363c912ff9f97cb33ecad80d746f151`, tree
`b6ebb2e0b1f8a6a1d884f83befdb8a59c6feb2ef` независимо сверены с remote.
Orchestrator `4a2d3e8c7df2c380f90008b48ecf55e4d3bf1a7b`,
CI [47507229130](https://github.com/AGKulikov/Status/actions/runs/47507229130)
прошёл compilation и запустил 2804 Android-теста: 2 failures, 0 errors/skips.
Root независимо пересчитал XML. SHA-256 архива test reports:
`51da89d1076694f95ec52c0736b0ed9fccb869b9e2e8fa4283258ad563afa63b`.
Python и APK gates этим запуском не пройдены; подпись и выпуск не начаты.

Оба отказа в `PhoneStartupExportTest`: запись на первой контрольной точке и
подготовка теста частичной предыдущей сессии. Выявлены две отдельные причины:

- Robolectric сбрасывает часы и context между тестами, но сохраняет static
  journal/executors. Обычный `clear()` намеренно не создаёт новый процесс и
  не восстанавливает израсходованный бюджет startup. Fixture должен явно
  изолировать процесс; производственная семантика clear не меняется.
- Независимый actual-class replay воспроизвёл реальную гонку создания общей
  папки тремя writers: 85 из 300 новых каталогов дали ошибку startup и pending.
  После отрицательного `mkdirs()` необходимо повторно проверить `isDirectory()`:
  папку мог уже успешно создать соседний поток. Сам XML CI содержит только
  счётчики и не доказывает, что каждый его отказ записи вызван этой гонкой.

До нового exact-source CI требуются исправление всех трёх directory guards,
детерминированная проверка гонки и независимый review изоляции fixtures.
Проваленные проверки не отключаются и не заменяются одним host replay.

Root дополнительно проверил остальных владельцев общей `files/diagnostics`:
тот же guard присутствует в `DiagnosticJournal` и `ActionRecorder`. Все пять
writer paths переводятся на один проверяемый `CompleteJournalFile.ensureDirectory`.
Существующие каталог, очередь, privacy, opt-in, формат и политика restore прежние.
Перед правкой просмотрены все 8 результатов поиска ActionRecorder/регистратор/
«запись действий» по реестру, включая S047/S106/S167/S169/S172/S173, и backup
контракт. Применяются прежние DIAG-001…004 и ограничение фонового IO; автоматический
запуск регистратора не добавляется. Новый каталог или настройка не вводятся.

Четвёртая фиксация: общий helper и все пять callers просмотрены root и независимым
reviewer. 24 pure JUnit и локальные 7 Robolectric-сценариев без ZIP прошли;
последние используют настоящий PhoneJournal, но не всё Android-приложение.
Root отдельно повторил actual-class race harness: 300 новых каталогов,
0 startup/incident/ordinary write failures, 0 оставшихся pending. На точном
старом source 495f5428 тот же harness дал 35/62/37 ошибок трёх writers,
35 startup pending; частота гонки зависит от планировщика и не является
измерением KX11. Production clear и бюджет 8 попыток не изменены.
Storage inventory 101, settings 48/253/3017, requirements 24/449 и diff check PASS.
Нужен полный exact-source CI; предыдущие два Android failures сохраняются в истории.

Дополнительный локальный Robolectric с настоящим `DiagnosticBundle`: старые
6 сценариев воспроизвели один отказ startup budget (строка 173, в CI раньше
сработала строка 168); исправленные 8 сценариев прошли, включая ZIP/hash/privacy.
Нерелевантные диагностические collaborators в этом harness заменены stubs;
второй CI отказ pending здесь не воспроизведён. Полный CI по-прежнему обязателен.

## Четвёртый CI — Android PASS, переносимые тесты требуют актуализации

Runtime `d2b096033c8692606829e5f9ae405f5a899d3751`, tree
`2009a589c5175152267cabb94797d37338c89f56`; orchestrator
`e882ecfa279a0235ad506da3c7cfda2f0340f1a4` независимо сверены root.
CI [47508606603](https://github.com/AGKulikov/Status/actions/runs/47508606603):
Android compilation, 2808 тестов и assemble PASS, 0 failures/errors/skips.
Root независимо пересчитал 531 XML; startup export 8/8, CompleteJournalFile 9/9,
defaults migration 67/67. Artifact SHA-256:
`f889423bf689d4d5afed40f6e683f72f8c013f4095c211fb5e1fe9840e391f2b`.

Следующий Python-блок: 394 tests, 3 failures, 1 error. Recorder fixture не
компилировал добавленный настоящий `CompleteJournalFile`; тест текущего
Navigator producer ожидал прежний format2 вместо format3. Исправляются только
fixtures/expectations с сохранением проверки исторического APK369/format2.
Production code, подпись и версии не меняются. Новый full CI необходим;
APK не подписаны и не выпущены. Все отрицательные попытки сохранены в
[машиночитаемом отчёте](../releases/3.7.0/failed-ci-attempts.json).

Перед пятой фиксацией выполнен весь переносимый набор с тем же org.json
20240303 и закреплённой исторической workflow fixture, что в CI: 396 tests,
0 failures/errors/skips; 108 Java policy/source cases PASS. Недостающие два
recorder-теста теперь исполняются; в CI4 ошибка setUpClass не дала их запустить.
Root проверил diff: только зависимости и точные ожидания тестов. Current
producer требует format3 с CPU/probe, исторический APK369 по-прежнему format2,
его отрицательный тест теперь явно отвергает format3. Runtime неизменён.

## Итог: комплект опубликован

SOURCE / TEST / APK / PUBLISH PASS в следующем составе:
runtime `6f799e88de3f76c0784b44651eed49e029e97502`, tree
`178e07d069aecf6f4dc2fb8c66c4d1b5207e6a05`;
CI47509787384/orchestrator8a165498 — 2808 Android / 396 Python,
0 failures/errors/skips. Root пересчитал 531 XML, проверил три Actions архива
и provenance всех кандидатов. Реальные подписанные APK проверены независимо:
stable signer/v2/v3/exactAPI28, zipalign, SDK/permissions/labels, предыдущие
pins и versionCode+1, signed/CI payload, Music manifest/classes7-only.
Полный publisher47511195606/8c92e0a4 SUCCESS; отдельный root anonymous readback
13:54:11 МСК подтвердил latest, оба тега на runtime6f799e88, все три заново
скачанных APK, manifests/reports и выбор updater.

[Протокол](../releases/3.7.0/README_RU.md),
[приёмка по всем группам плана](../releases/3.7.0/acceptance-summary.md).
Исторические OPEN подготовки не являются текущим статусом SOURCE/TEST/APK/PUBLISH.
FIELD остаётся OPEN по исходным критериям: post-update/cold-start скорость,
BLE/network стабильность и причины, online Музыки, vendor Nav~17с, активная
карточка и полный restore/power-loss. Новые APK не закрывают их автоматически.
Четыре проваленные CI попытки, новая mkdir гонка и пределы диагностики сохранены;
ни один тест или критерий не отключён. Дальнейший commit отчётов не меняет APK.
