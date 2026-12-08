# 3.7.8 — выпуск исправлений CARD и восстановления ANCS

08.12.2026. SOURCE опубликован и remote verified: runtime
`4ade5d32623fc1b84a29fef648db3aa62695f81d`, tree
`ab36e63eda08855a5eae5e7c302a996267743358`, ветка `release/natro-3.7.8`.
Исходная рабочая копия runtime/signing заморожена; документационный closeout
готовится в отдельной копии этого commit. Текущий опубликованный комплект —3.7.8.
Первый полный remote CI завершился FAIL; новый полный CI после
трёх test-only исправлений завершён SUCCESS с независимым recount PASS.
APK 3.7.8 независимо проверены, publisher/anonymous public readback/source inventory
PASS. SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.

## Основание и чтение

[Prerecord и реализация378](2026-12-08-improvements-378.md) и S346 сохраняют
поручение USER «Исправляй все», разрешение выпуска, принятый состав и матрицу
требований. Применяются CARD-011/017/018/019/020/026, MAP-033/054,
NATRO-023/GATE-075, NAV-019/021/GATE-087/107, ANCS-001…015, NOTIF,
UPDATE-CENTER-349, DIAG, REL-001…011/013…017, BASE-001/004/006 и backup contract.
Новых функциональных требований и ослабления критериев нет.

HEAD/tree отдельной копии проверены на опубликованный SOURCE. До generated views
выполнен `requirements.py check`: 24 модуля, 449 canonical rows, full section
coverage OK. AGENTS/COMMON/CURRENT/routing/UPDATING и сохранённые checkpoints
проверены; прежнее selective discovery наследуется в пределах той же задачи.
Дополнительный поиск по всему ledger: `3.7.8`, `545d2949`, `REL-017`, `полный CI`
дал 35 разделов в revision `e51816d48b1f77b8`; все snippets просмотрены.
Прочитан новый хвост S346 этой revision, включая final LOCAL568; неизменённые
REL/BASE и связанные gates ранее прочитаны полностью/по принятому scope.
При переходе на source2 также прочитан новый CI follow-up хвост
S346@187924a67c29df0d: failed CI, prerecord трёх textual test corrections и
29-method RED→GREEN; source2 prefix взят целиком без перезаписи этой истории.
Это не новый полный исторический аудит. Проверки собственного source/status
и артефактов не заменяют приёмку автомобиля.

## Состав

CARD исправляет lifetime уже подтверждённого unique source при удалении только
отрицательного конкурента и учитывает action при сравнении совпадений. Полностью
одинаковые independently confirmed источники могут дать общий immutable payload
только основной карточке, без произвольного owner для будущих setters и без map
artwork. UNKNOWN, новый/изменённый источник, ABA, route/scene/freshness и исходный
native command ordering остаются guards. Partial native setter failure отзывает
затронутое cached поле до успешного decoded того же setter; createTexture не
восстанавливает старые данные, original throwable сохраняется.

ANCS не открывает лишнее post133 retry окно после минимум двух фактически
выданных same-owner reasserts без CONNECTION progress у доказанно зарегистрированного
ENROLLED owner. Текущая принятая попытка сохраняет свои 8с; exact owner/epoch/peer,
close proof, drain/settle и sole owner прежние. Это исправление определённой
recovery ветви, не доказательство устранения native133 или всех 78,441с FIELD.

Direct installer и bridge teardown376 сохранены. Natro208021411 и
Navigator739564655 требуют совместной проверки и выпуска; Music8, Helper71 и
HUD Speed Bridge прежние. Compatibility ceiling410→411 поддерживает явный
restore377→378 при неизменных defaults/schema/keys. Нового health runtime scope
нет: дополнительный FIELD377 не доказал отдельную причинную ошибку для него.

## Первый CI и test-only correction

Исходный source `545d294910e4e712f733fa083692d0c7fa958285`, tree
`499512bb3182eb303484bea44ea7c4bfe17463f0`, получил
[CI48105447188/run1](https://github.com/AGKulikov/Status/actions/runs/48105447188)
от orchestrator `54388e1d1267ecd79e2ffd048156534999543ad3`: **FAIL**, 2859 Android,
535 XML, 3 assertion failures, 0 errors/skips. Python CI не начался; candidate/SDK
и подписанная пара из этого запуска отсутствуют.

[Диагноз](../releases/3.7.8/failed-ci-run1/failure-diagnosis.json) и
[независимый review](../releases/3.7.8/ancs-review/ci-contract-review.md)
установили три устаревших textual ожидания двухаргументного вызова вместо
согласованного actual-issued-counter аргумента. [Test-only correction](../releases/3.7.8/ci-contract-review/README.md)
сохраняет/усиливает owner/process/timer/order assertions: actual29 methods
RED3→GREEN0 и22behavioral repeat PASS, runtime byte-identical к545d2949.
Локальные missing-workflow-fixture ошибки сохранены отдельно от CI failures.
Source2 меняет только три теста и evidence/docs. Failed run не переименовывается
в успешный, новый exact-source CI обязателен.

## Подтверждённые этапы

| Этап | Фактическое подтверждение / открытая часть |
| --- | --- |
| SOURCE | Commit/tree выше опубликованы и совпали с remote; source freeze выполнен |
| LOCAL TEST | [568 Python tests](../releases/3.7.8/local-python-result.json), 0 failures/errors/skips, 1596 stable hashes — проверка исходного snapshot до трёх test-contract правок. Source2 дополнительно имеет29-method RED→GREEN и22 behavioral repeat; эти counts не добавляются к568 |
| INDEPENDENT SOURCE | [CARD](../releases/3.7.8/card-independent-review.md), [ANCS](../releases/3.7.8/ancs-review/README_RU.md), [release tooling](../releases/3.7.8/tooling-review.md) приняты в записанных границах; реальные native/IPC/FIELD отдельно |
| EXECUTOR PERFORMANCE | [Измерения](../releases/3.7.8/performance/REVIEW.md) и [независимый audit](../releases/3.7.8/performance-review.md): 630 legacy fresh в обоих вариантах, 330 новых group fresh только378, 0 retained-only/0 map-group, 8 cancellation конфигураций. Max22,378,042/25,165,824 work; CPU mixed, KX11 CPU/GC/frame pacing OPEN |
| BACKUP | [Migration](../releases/3.7.8/migration-verification.json): 76 source versions335…410/same411/reject/schema/no mutation; 2 изменённых owner reviewed, inventory101/6tests PASS. Required migration case в полном Android CI PASS; physical restore ещё отдельно |
| REMOTE TEST | Первый [CI48105447188](https://github.com/AGKulikov/Status/actions/runs/48105447188) остаётся FAIL. Новый [CI48108638189](https://github.com/AGKulikov/Status/actions/runs/48108638189), runNumber2/attempt1, от orchestrator94a7fd83dec01afa8f872b18c835de9a9c8223a4/tree048a6966985eb873bae8f7d973cc815302aa2cad завершён SUCCESS. [Recount](../releases/3.7.8/independent-ci-test-recount.json):2859 Android/535 XML+568 Python all0, две XML копии byte-identical; [3 former failed cases](../releases/3.7.8/previously-failed-contracts-ci2.json) и required migration case PASS. [Архивы/provenance](../releases/3.7.8/archive-verification.json) PASS |
| APK | [Independent actual APK](../releases/3.7.8/independent-apk-verification.json) и [native boundary](../releases/3.7.8/independent-native-boundary-verification.json) PASS: stable signer/API28/v2/v3/alignment, install-over377 metadata, signed payload equality, actual DEX pair. Физическая установка отдельно. [Local preflight receipt](../releases/3.7.8/artifact-local-verification.json) сохраняет javac/PATH failure до signing и последующее восстановление без изменения кода/candidate/проверок |
| PUBLISH | [Publisher48112337375](https://github.com/AGKulikov/Status/actions/runs/48112337375), runNumber1/attempt1, SUCCESS от7e9bcf9af86cbd8797736578ba0725c257b399b0/treec33461914e3b343697311742de81f6fe6148b26e. Release474052483/tag natro-v3.7.8 stable/latest08.12.2026 в19:59:43МСК, target/tag exact4ade5d32. [Archives](../releases/3.7.8/publisher-archive-verification.json), [14assets/13SUMS](../releases/3.7.8/publication-verification.json) и [anonymous source inventory](../releases/3.7.8/source-publication-verification.json)5309files/613dirs/122755787blob bytes/47executable/0symlinks/unsafe/missing/extra PASS. [Independent anonymous APK/updater readback](../releases/3.7.8/independent-public-channel-verification.json) PASS: оба APK SHA/size/API28/stable signer, latest exact release/source, выбор378 из52Natro/24Navigator manifests. PUBLISH PASS |
| FIELD | OPEN: непрерывность карточки HUD/приборки, обновление без reboot, новое уведомление iPhone, native133, CPU/GC/frame pacing, cold startup и restore/powerloss; прежние отрицательные FIELD сохраняются |

## Документационный closeout

Точный runtime commit не меняется при последующей публикации документации.
README/current/release/acceptance/ledger/index обновляются вместе по фактическим
этапам; SOURCE/TEST/APK/PUBLISH/FIELD остаются раздельными. Новая история дополняет
immutable prefix source4ade5d32 и не переписывает отрицательные FIELD375/377,
первоначальные ошибки repro или исходный prerecord S346.

Все software release gates завершены по отдельным receipts. Следующий этап —
FIELD установленной пары378: обновление без reboot, непрерывность основной карточки
на HUD/приборке и новое уведомление iPhone; KX11 CPU/GC/frame pacing и restore/powerloss
сохраняют свои критерии. Публикация документации не меняет APK source/tag4ade5d32.
