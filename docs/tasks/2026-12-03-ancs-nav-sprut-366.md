# Natro 3.6.6 — продолжение после полевых логов 03.12.2026

## Поручение и база до реализации

Пользователь поручил «Дорабатывай» после разбора FIELD3.6.5. Состав включает
исправления подтверждённых дефектов, дальнейшую локализацию задержек, тесты,
сборку подписанной пары и публикацию. Последний опубликованный выпуск3.6.5
не подменяется кандидатом до проверки новых APK/канала.

Ветка release/natro-3.6.6 создана локально и через GitHub от
`b16fa3079e1c1fc71cdf1e6380f665095662d4c5` — опубликованного полного FIELD отчёта;
исходная release/natro-3.6.5 сохранена. Рабочее дерево изолировано, чужая работа
не сбрасывается. Runtime предыдущей пары `dcf17df9e51081f3e5c6fcfbb426a71f507f2726`.

Прочитаны AGENTS, COMMON, CURRENT, маршруты модулей, предыдущий общий и профильные
checkpoint365, новый FIELD365. Requirements check до правок PASS24/449,
revision53b085a3705380e8. Root просмотрел77 snippets поиска backup/defaults/REL-013,
релевантный S122 и контракт completeness/automatic inclusion/file groups/defaults/
snapshot/restore/формат/критерии; последние storage reviews363–365 и полный
BackupDefaultsMigration. Профильные исполнители отдельно фиксируют свои
поиски/sections/IDs до реализации. Полного аудита всего реестра не заявляется.

## Матрица состава и границы

| Область / IDs | До реализации и критерий | Проверки / FIELD |
|---|---|---|
| ANCS-001/002/003/006/012/013/014/015, DIAG008/009 | Локализовать APP_NAME IO/Binder и безопасно убрать подтверждённую блокировку очереди; сохранить реальные connect/reassert origin/return. Не менять8с/sole-owner/registration/close/drain/radio/pairing по одному внешнему133 | Реальные controller/store/mirror concurrency/failure tests; GATE-061/096 OPEN |
| NATRO-031, DIAG001/003/004/009 | Исправить пропуск раннего transport trace; pending/enabled/disabled, bounded RAM, network reads только после opt-in/off-main. Уточнить guard exhaustion/challenge changes без raw/hashes; искать доказанную functional причину | Early enable/disable/DNS/terminal/privacy tests, unchanged resolver/TLS/KDF/45с/24restarts/cache/commands; FIELD latency OPEN |
| NAV-004/005/011/019/020/021, NATRO-030, DIAG007 | Зарезервировать activity/main milestones в прежних12KiB unique/36KiB replay/20с/5stacks; fixed provider losses; мод3.6.6 и strict decoder compatibility | Budget/sequence/lifecycle/replay/old-version tests; provider/MapKit/launch не менять вслепую; physical startup gates OPEN |
| CARD-017/018/020/026, MAP-033/054 | Разделить absent/stale/inactive и fixed HUD visibility reasons по существующим guards | Тесты эквивалентности guards и bounded metadata. USER подтвердил карту без маршрута; renderer/geometry/style/handoff/version gates не меняются, GATE-058/060 OPEN |
| REL-001…011/013…017, BASE-001/004/006 | Natro3.6.6/code208021399 + Navigator30.3.0 Natro3.6.6/code739564643; прежние пакеты/подпись; previous365 отдельно от packaging baseline358 | Полный точный source CI, APK identity/zipalign/API28/v2/v3, provenance/public updater readback; физическая установка OPEN |
| Backup/defaults, REL-013 | Верхняя совместимая граница399;335…398→399, same399, reject334/400. Все effective/explicit/unknown значения сохраняются | Новая отдельная regression без удаления старых; inventory owners review по итоговому diff, полный restore FIELD OPEN |

Новых ID, новых настроек, разрешений, дизайна и изменений Helper/Music/HUD Speed
Bridge не планируется. Доказанная причина внешнего GATT/DNS или универсальное
ускорение не обещаются. Каждый функциональный change требует конкретного source/
replay доказательства и отдельного профильного checkpoint; если причины нет,
уточняется недостающее звено, а не отключается защитная проверка.

## Подзадачи и выпуск

[ANCS](2026-12-03-366-ancs.md), [Sprut](2026-12-03-366-sprut.md),
[Navigator](2026-12-03-366-navigation.md), [карточка](2026-12-03-366-card.md),
[упаковка/CI](2026-12-03-366-release.md).
Root ведёт ledger/current, миграцию, финальный review storage, объединение,
публичный source freeze, полный CI, офлайн подпись и проверку канала.
Секреты остаются только у локального signer; сырые логи/proprietary payload в Git
не добавляются. SOURCE/TEST/APK/PUBLISH3.6.6 пока OPEN; FIELD отдельно OPEN.


## Итог source review перед общим CI

Root пересмотрел ANCS controller/store/attempt/adapter, Sprut state/guard/trace,
CARD guards и release mapping/package logic. Независимые reviews NAV, CARD,
Sprut и backup/storage: PASS. HUD predicate order и cluster admission прежние;
Sprut early sink сохраняет info/causal path; transport owner/policy не изменены.
Функциональная ANCS правка ограничена сохранением learned/restored имени,
не асинхронной записью и не обещанием устранить все845мс задержки.

Локальные профильные проверки: NAV29JUnit, CARD6pureJUnit, Sprut46JUnit,
release packaging15Python +version guard. ANCS результаты находятся в его
checkpoint; они не прибавляются к будущему общему CI. Новые реальные Android
catalog3, CARD8 и Sprut Journal/controller4 tests требуют полного CI.

Пять storage owners пересмотрены root и независимым reviewer до обновления
fingerprints: migration, journal, HUD, app-name store и ANCS adapter. Inventory
PASS101owners, без добавлений/удалений/bypass. Формат архивов, adapters, roots,
ключи/defaults прежние. Граница399 и осмысленное name preservation описаны в
[контракте](../backup/FULL_BACKUP_CONTRACT_RU.md). Полный backup/restore FIELD OPEN.
Requirements24/449, editors48/253/3017, release mapping и JSsyntax PASS.

Полный локальный Python PASS354: failures=0/errors=0/skipped=0,101,414с.
ANCS профильные137JUnit+17replayPASS; исторический fixture restored для23contracts.
Exact-source Android/Python CI, APK и PUBLISH пока OPEN.
Source freeze будет опубликован только после локальной проверки; итоговые
SHA/run/evidence фиксируются в release protocol после фактического результата.


## Первый полный CI: отрицательный результат сохранён

Source `aad1e1bff7c9353a83ea5d1e7b19eaaf9b1c2156`, tree
`4f47b6a5bb80e00ac91558e4db41f41edbe2ff74`, orchestration
`7e9f4c24fcc6e6f7361979d7258295f5d1a2cf64` опубликованы и проверены по54blob/tree.
CI47143854957:2640Android,508XML,3failures,0errors/0skips. Python в этом CI
не запускался; candidate/SDK/подпись/публикация не создавались. Локальный
Python354PASS остаётся отдельным фактом и не заменяет неуспешный общий CI.
[Машиночитаемое свидетельство](../releases/3.6.6/ci-attempts/47143854957.json).

Две исторические source-проверки Sprut ожидают старое расположение guard;
их адаптация должна сохранить проверку вызова и эквивалентности предиката.
Navigator lifecycle выявил реальную потерю метаданных:49-символьная литеральная
цепочка component_scope=last_named_marker_not_stack_owner попадает под прежний
privacy filter длинных credentials. Исправляется короткой семантической меткой;
фильтр не ослабляется. После исправлений требуется новый exact-source полный CI.


Исправление CI1: source contracts Sprut теперь следуют выделенному classifier и
проверяют порядок classify→unsafe return/restart→proof send;11targetedPASS,
включая отрицательные проверки bypass/slash/return. Runtime Sprut не менялся.
Navigator разбил длинный literal на component_scope=last_named_marker и
component_ownership=unproven; root diff review PASS. Lifecycle проверки данных
сохранены и усилены отдельным реальным redact regression; privacy filter,
strict decoder, wire и budget не изменены.
После профильных проверок следующий source snapshot проходит новый полный CI.

После исправления NAV29pureJUnit и exact-decoder/sanitizer probe PASS; старый49char
literal и64charcredential скрываются, обе короткие metadata пары сохраняются.
