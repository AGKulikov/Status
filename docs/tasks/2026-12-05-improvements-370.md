# Доработки запуска и диагностики после FIELD3.6.9 — кандидат3.7.0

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
