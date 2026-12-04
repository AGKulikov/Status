# Продолжить все пункты FIELD3.6.6 — кандидат3.6.7

USER04.12.2026: «Дорабатывай все» после опубликованного разбора новых логов.
Это разрешение продолжить исправления, диагностические доработки, проверку и
подготовку/выпуск обновления в прежнем личном канале. Неизвестные внешние
причины не объявляются устранёнными. Новых канонических ID/отмен требований нет.

База release/natro-3.6.6/ce8ca9b0c0fc80bd01d4993b9c1e2052dae07f28 подтверждена
на remote, дерево чистое. Рабочая ветка release/natro-3.6.7 создана от неё;
такой remote ветки до работы нет. requirements check24/449 PASS, исходная
revision09c5160398298358. AGENTS/COMMON/CURRENT/routing/UPDATING и checkpoint
FIELD366 прочитаны; root поиск04.12/REL003/BASE006 дал5sections, актуальные
S314 и постоянные release/base требования прочитаны. Профильные исполнители
до реализации дополняют собственные reading/acceptance checkpoints.

Номера: Natro3.6.7/code208021400, Navigator30.3.0 Natro3.6.7/code739564644;
previous install-over3.6.6, Navigator packaging baseline3.5.8 прежний.
Music изменять/выпускать отдельной версией только при фактической необходимости
изменения мода после source review; Helper71/HUD Speed Bridge прежние.
Подпись/пакеты/данные/API28/backup обязательны, полная FIELD приёмка отдельно.

| Область / прежние ID | План и критерии до реализации |
|---|---|
| ANCS001/002/003/006/012…015, NOTIF001…009, DIAG; GATE061/096 | Сузить тяжёлую работу под monitor PhoneAppIconStore; сохранить first persistence/known name/late-icon/clear/backup consistency. Добавить bounded owner-stage evidence если нужно. Проверить реальные concurrency/clear/late results; транспорт8с/sole owner/teardown не менять без доказательства. |
| NATRO031, DIAG003/004/009 | Убрать best-effort cache save из критического пути ONLINE с bounded generation-aware ordering/atomic durability/clear/restore. Доработать причинную диагностику DNS/default-network transitions без внешнего DNS/IPpin/TLS/crypto/45с/24 изменения. Тест stale write/clear/restore и actual controller path. |
| NAV004/005/011/019/020/021, NATRO030, DIAG007; профильные GATE | Локализовать application/native/UI фазы реальными bounded durations, сохранить privacy/milestones/12KiB/36KiB/20с/5samples/strict compatibility. Оптимизировать только доказанный безопасный участок; не отключать providers вслепую. |
| CARD017/018/020/026, MAP033/054; GATE058/060 | Не менять корректные правила показа по отсутствию pixels. Закрыть диагностический пробел между принятым cluster frame и наличием/обходом CARD элемента в активном layout; bounded configuration/draw evidence без личных данных. |
| MUSIC-BOOT-MOD-342/MUSIC-WAVE-DIAG, MUSIC001/004/005/008/009 | Разобрать native passive-session offline selection/online return по pinned source/DEX. Устранить подтверждённый дефект либо добавить точное bounded evidence; не выдавать PLAYING/VALIDATED за online и не повторятьPLAY/не сбрасывать очередь вслепую. |
| REL001…017, BASE004/006, backup | Exact-source полный CI, migration399→400 с preservation старых значений, содержательный review затронутых owners, signatures/payload/install-over/publication readback. FIELD и полный restore остаются отдельными gates. |

SOURCE/TEST/APK/PUBLISH3.6.7 OPEN; опубликована3.6.6. Profile checkpoints,
точный состав, evidence и фактические результаты добавляются в ходе работы.
Сырые архивы/декомпиляты/ключи остаются приватными. Root владеет общими
версиями/реестром/инвентарём/CI и публикацией; профильные правки разделены.

## Root: версия/defaults до общего CI

BUILD mapping3.6.7→208021400 добавлен без изменения frozen default2.2.10.
BackupDefaultsMigration расширен ровно до400; алгоритм материализации/формат/
defaults/явные и неизвестные значения прежние. Новая actual regression
335…399→400 проверяет preservation, same400 не создаёт отсутствующий XML,
334/401 rejection не изменяет существующий XML. Старые версии тестов сохранены.
Полный backup contract core597–748 и review3661369–1408 прочитаны;
BackupMaintenance barrier изучен. Sprut writer barrier принадлежит Sprut scope,
ANCS переносит только read/decode и не создаёт writer. Inventory fingerprint
обновляется после окончательного diff review. Android TEST пока OPEN.

## Промежуточный source review

ANCS: root прочитал production diff и actual concurrency fixtures. Read/decode
вынесен из общего monitor, публикация сверяет RAM revision/override generation;
first catalog persistence/backup roots прежние. Остальные write critical sections
сохранены, поэтому весь FIELD582мс не объявляется устранённым. 4 pureJUnit+3
portable PASS у исполнителя;10 actual-store Android tests ожидают общий CI.

CARD: root и независимый ANCS reviewer проверили view/gate/state/sink/tests.
Прежние admission/render decisions сохранены, добавлен один fixed slot8 к прежним
8 (итого9), min2с/heartbeat30с. COMPLETE означает завершённый обход view,
dispatch не означает renderer completion/pixels. SetConfig/lifecycle/size сбрасывают
старый traversal; counts отражают configuration или последний завершённый проход.
14 actual pureJUnit PASS, независимый повтор8 новых state/gate PASS;6 real-view
и2 real-journal Android regression ожидают CI. Производственные поля RAM-only.

Music review подтвердил необходимость Music5/code24026526: текущий native
CreateQueueWithPassiveSession соответствует разным availability/race/fallback
ветвям, ранее не различённым. Новый scope read-only event/result evidence,
без вмешательства в очередь/PLAY; source/DEX/tests ещё в работе. Выпуск потребует
третий APK и отдельный Musicmanifest/tag, с readback всех трёх приложений.

## Итог source review перед общим CI

ANCS и CARD заморожены после независимого review. NAV:38 профильных pure JUnit,
18 Python, компиляция полного модуля в DEX; три pinned native lanes полностью
восстанавливаются после снятия wrappers. Независимо проверены24 return/throw/
failing-hook сценария и15 отрицательных metadata/ABI случаев. Политика запуска
и отрисовки не меняется; durations включают вложенные вызовы и не суммируются.
Android main/background hook и actual decoder→journal→export/replay ждут CI.

Music5 прошла9 локальных Python tests (7 новых replay и2 прежних набора),
включая сбои Clock/Log в обеих новых точках. Независимо проверены точные
регистры параметров, две canonical DEX restoration, пяти-методный ABI и отказ
для старого bridge; прежние3 hooks воспроизведены до точного Music4 classes.dex.
Меняются ровно manifest/classes5/6/7,4723 payload entries прежние. Это диагностика
реального выбора очереди, а не доказанное исправление внешней offline-причины.
Защита внутри helper не является безусловной защитой от linkage/clinit до входа.

Sprut storage: независимый review закрыл потерю целого кэша после late invalidate
и потерю живой session при abort maintenance. Принятая AtomicFile транзакция
завершается целиком; clear/restore используют drain, успешный process exit — seal.
Обычный abort сохраняет session, legacy save присоединяется к текущему владельцу.
Проверки очереди/DTO/EVENT выполнены; actual AtomicFile/controller ожидают CI.
Пассивный network observer ограничен24 записями/120с, только после opt-in;
его заключительные тесты/review учитываются отдельно до фиксации source.

Root и независимый reviewer рассмотрели defaults400 и пять storage owners;
[контракт](../backup/FULL_BACKUP_CONTRACT_RU.md) дополнен. Новых persistent roots,
settings, schemas и исключений из automatic inclusion нет. Full restore/FIELD OPEN.
Release infrastructure независимо рассмотрена: три APK привязаны к source/tree/
orchestrator/run, native boundaries воспроизводятся при подписи и публикации,
Music5 readback предшествует переводу Natro367 в latest. Локальные verifier
negative fixtures проходят. CI, подпись и публикация ещё не выполнялись.

Финальный Sprut review PASS:28/28 pure tests и6 прежних connection/proof
contracts выполнены; независимый повтор28/28 PASS, observer компилируется
против Android36. Поздний callback старого generation не перезаписывает новые
DNS/network hints. Восемь actual Store/Controller Android tests ожидают CI.
Все профильные production scopes заморожены. Inventory после содержательного
review обновил ровно5 fingerprints,101owner PASS; editor audit48/253/3017,
requirements24/449, release version mapping и diff whitespace PASS.
Исходный ledger сохранён побайтным префиксом, новых канонических ID нет.

## Первый общий CI: отрицательный результат сохранён

Runtime52b90f43dabba14e74a2d8c2bf8375f0014a4e8b опубликован и проверен
по remote tree/86 blobs. CI47279118983 на orchestration4345e1389d609882c0dcfe95924e39ac3ec9e285
выполнил2716 Android tests/521 suites:1failure,0errors/skips. Python и подготовка
кандидатов не достигнуты. [Attempt](../releases/3.6.7/ci-attempts/47279118983.json)
и исходный XML сохранены; этот прогон не объявляется успешным ретроспективно.
ManeuverCardLayoutJournalTest очищал журнал, но сохранял process-static slot8
между методами при одинаковом сброшенном времени +60с. Ожидаемое подавление
age0 новым тестом ошибочно воспринималось как пропажа записи. Исправление
изолирует только fixture slot8; production/rate/privacy не меняются. Нужен новый
exact-source полный CI; TEST/APK/PUBLISH пока OPEN.
