# 3.8.1 — release tooling / defaults compatibility

10.12.2026. Component prerecord before edits; общий scope и разрешение —
[improvements381](2026-12-10-improvements-381.md). Base branch
`release/natro-3.8.1` и remote сначала сверены на
`a2c9d26edf86c41567a2ff55bb05322569cbb93e`; общий prerecord опубликован root
отдельно перед implementation. Публикация/CI выполняются только root после freeze.

## Прочитанные требования и границы

AGENTS, COMMON/current, routing, полный REL, BASE и GATE-003/004 прочитаны.
requirements check24modules/449rows PASS до source review. Поиск REL и release/
version/signature/orchestration по ledger включал все страницы; relevant full
S295/S353/S354/S357@7199a0a1a3a889a5 и S355/S271@3dedb35015791a27,
previous380 release README/closeout и actual release tooling прочитаны.
Ревизия поиска изменялась при append prerecord; stale reference отклонён, поиск
повторён. S271 — исторический transport, текущая схема380 использует только
signature handoff и прежние reviewed publisher checks, без приватных ключей вGit.

Применяются REL-001…011/013…017, BASE-001/004/006, GATE-003/004 и REL-002 backup
contract. REL-012 N/A: дизайн приборки не создаётся. Новый выпуск не закрывает
CARD/ANCS/physical FIELD; источники и counts каждого CI подтверждаются отдельно.

Backup contract прочитан по актуальному380review и разделам полноты/автоматического
включения/групп/типов/согласованного staging/формата/критериев; existing inventory
BackupDefaultsMigration owner и прошлый migration receipt просмотрены. Source
validate выполняется до materialize; unknown/explicit values перекрывают old
defaults, same-version не создаёт absent XML. Предел расширяется413→414, ключи,
типы, defaults/schema/roots/adapters не меняются. Fingerprints обновляет root
только после coordinated review всех storage owners.

## Ownership и критерии

| Scope | Planned change / acceptance | Before implementation |
|---|---|---|
| build.gradle | Явный3.8.1→208021414; frozen default и старые mappings прежние | OPEN |
| tools/navigation_startup_candidate.py + tests | Явный3.8.1→739564658, pinned previous380 отдельно от packaging358; exact compiled mod/format/native guards | OPEN |
| tools/release381 | Новые inactive templates/sign/verify/helpers от380; stable signer/API28/payload/IPC/native/source/archive/readback checks сохраняются | OPEN |
| BackupDefaultsMigration + новый Android case |335…413→414/same414/reject334,415/schema mismatch/no mutation, historical bytes unchanged | OPEN |
| Local evidence | Version/provenance negative cases, summary rejection, public-source helper tests, syntax/normalized comparison, portable migration baselineRED→GREEN | OPEN |
| FullCI/APK/PUBLISH/FIELD | Exact public source, full Android+Python/recount, actual signed pair, updater/source readback; vehicle separately | OPEN |

Коды414/658 подтверждены из опубликованных380413/657. Previous signed hashes
берутся из380 actual release reports; packaging baseline358 и stable certificate
прежние. Music8/Helper71/HUD Speed Bridge не выпускаются заново. Старый
tools/release380 и runtime Navigator не редактируются. Никакие workflows,
repository_dispatch, build/publish inputs или публичные релизы этим этапом не запускаются.

Подготовка отдельного orchestrator идёт от publisher380
`15141e756bed0ab17a6a7f9ec316caaa5a455bdf`; staged templates станут активны только
при последующем root push в `ci/natro-3.8.1`. Build trigger — push build-input
или workflow path; publish trigger — push отдельного publish-input. В доступном
GitHub connector нет dispatch API; существующая Git-tree/commit/ref схема достаточна.

## Результаты

Scoped implementation/local TEST **PASS**, exact SOURCE freeze/remote/fullCI/APK/
PUBLISH/FIELD **OPEN**. [Машинный review](../releases/3.8.1/release-orchestration-review.json).
Natro mapping414 и Navigator658/provenance/native identity allowlists добавлены
явно; frozen defaults и historical release options сохранены. Previous380 hashes
отдельны от неизменного packaging358. В новой копии readback table добавлен381,
все прежние targets сохранены. Старый tools/release380 byte-identical.

[35packaging/version cases](../releases/3.8.1/release-python-tests.txt),
[valid+29evidence/6summary rejection](../releases/3.8.1/release-summary-tests.txt),
[10public-source helpers](../releases/3.8.1/release-source-helper-tests.txt),
[6inventory unit+1actual archive core](../releases/3.8.1/release-backup-tests.txt)
PASS без skips. Эти scoped counts не складываются с будущим полным CI.
[Syntax/identity](../releases/3.8.1/release-identity-syntax.json):12Python/2YAML,
pair414/658, oldGradle/defaults/templates unchanged, inactive-only PASS.
[16file normalized comparison](../releases/3.8.1/orchestration-normalized-comparison.json)
ограничивает изменения версиями/pins/путями и required381migration case;
permissions/actions/CI/signing guards прежние. Два активных workflow blobs у
publisher38015141 получены через connector и совпали с локальными380templates
([receipt](../releases/3.8.1/previous-publisher-template-verification.json)).

[Migration actual new Android body](../releases/3.8.1/migration-verification.json):
baselineRED→currentGREEN,79source335…413→414/same414/reject334,415/schema
и no-mutation; historical test bytes идентичны. Только ceiling413→414 и2comments
в production owner. [Первый RED](../releases/3.8.1/migration-baseline-red.json)
сохранён отдельно. Portable runner заменяет только Robolectric cache-directory
lookup и использует реальные BackupFiles/PreferencesXML/org.json/JUnit;
это не полный Android CI/physical restore. Public Maven dependencies сверены
с прежними380SHA ([receipt](../releases/3.8.1/release-test-dependencies.json)).

Новый381 identity test сначала дал ожидаемый
[RED](../releases/3.8.1/release-identity-baseline-red.txt) на baseline registry.
Исторический negative future input381 перенесён на382, остальные старые assertions
прежние; это explicit version extension, не ослабление identity verification.

Backup inventory **OPEN до root coordinated review**: статическая проверка
обнаружила ожидаемые изменения BackupDefaultsMigration и двух diagnostic owners
другого исполнителя. Fingerprints этим этапом не менялись. Полный Android CI,
подписанная пара/публикация/readback и KX11 по-прежнему отдельные OPEN gates.

Root checklist: опубликовать exact source/tree после всех reviews; создать чистый
orchestration checkout от15141; `tools/release381/prepare_orchestration.py`
с exact `--source/--tree`; review и push `ci/natro-3.8.1` через connector Git tree/
commit/ref. После fullCI проверить3archives/recount (required
`restores380AndOlderDefaultsOn381WithoutMutatingRejectedSnapshots`), подписать
точные candidates штатным offline script и независимо проверить actual APK/native
API/IPC. Затем подготовить reviewed notes+reports+signature-only handoffs+
publish-input с actual run/archive hashes; push этого input запускает publisher.
После него проверить2publisher archives/14assets/13SUMS, отдельный anonymous
updater/APK и every-path/blob/mode source до docs branch advance. Полные команды
и входные схемы — [tools/release381/README](../../tools/release381/README.md).
