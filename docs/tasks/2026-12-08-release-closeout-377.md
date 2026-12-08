# 3.7.7 — exact-source выпуск исправления CARD proof

08.12.2026. SOURCE PASS: runtime `7adf411583b4d0a9244364d88d84e0ac46ca33f3`,
tree `624969380da021be16a335a50dde03d86cc8850f` опубликованы в `release/natro-3.7.7`;
remote branch совпала. Чистый runtime/signing checkout не редактируется.
Closeout готовится в отдельном docs-worktree. TEST полного remote CI PASS2854Android/535XML+542Python;
APK/PUBLISH377 PASS; stable/latest377 подтверждён независимым public readback.

## Основание и scope

[Prerecord377](2026-12-08-card-377.md)/S343 записан до реализации; его selective
reading/discovery и исходная revision сохранены. AGENTS/COMMON/CURRENT/routing/
UPDATING и профильные gate references применены, requirements24modules/449rows
PASS. Эта передача не является повторным полным историческим аудитом.
[SOURCE/LOCAL evidence](../releases/3.7.7/local-verification.md) опубликованы вместе
с runtime; их исходные статусы не переписываются как доказательство будущего CI.

Matcher устраняет доказанный rank5 false-negative bounded witness проверками
с прежним strict predicate. Observer переносит UNKNOWN через sweep/trials/
uniqueness/absence, сохраняет source/owner/route/identity/freshness и карту NAV-019.
Cap48×MAX25,165,824 покрывает измеренный corpus; cooperative900мс deadline
не означает принудительное прерывание native/raster вызова. Новых данных,
настроек, графики, installer/ANCS/bridge376 изменений этим составом нет.
Release ceiling409→410 допускает explicit restore376→377 при прежних defaults.

## Фактические этапы

| Этап | Подтверждение / остаётся открытым |
|---|---|
| SOURCE | Exact commit/tree выше, рабочая и remote ветки совпали; source/runtime freeze выполнен |
| LOCAL TEST |542Python/168,079с,0failures/errors/skips;9matcher+4observer+1packaging добавлены к528. Focused/повторные/internal counts не суммируются. Matcher10/observer9methods, independent1200oracle и packaged replay PASS |
| EXECUTOR PERFORMANCE |21cases×30:630/630fresh у baseline/final,0retained-only; rejected caps8×/12× и mixed CPU timings сохранены в [report](../releases/3.7.7/performance/REVIEW.md). KX11 latency/CPU FIELD OPEN |
| BACKUP | Ceiling409→410, portable75source versions/same/reject/schema/no mutation; independent review1owner/100unchanged, inventory101/6tests PASS. Actual new Android case полного CI PASS; physical restore OPEN |
| REMOTE TEST | [CI48010991850/run1](https://github.com/AGKulikov/Status/actions/runs/48010991850) SUCCESS, orchestrator78d8856318624ff5d89b3e0de1dbc72b29ce3e0e; [recount](../releases/3.7.7/independent-ci-test-recount.json)2854unique Android/535XML и542Python,0failures/errors/skips. XML copies byte-identical; exact new migration case PASS. Local/focused counts не добавляются |
| APK | [Independent review](../releases/3.7.7/independent-apk-verification.json) PASS: stable one signer/API28/v2/v3/zipalign16KiB/metadata install-over376, signed versus CI payload/native boundary/embedded Natro source и11actual DEX pair checks |
| PUBLISH | [Publisher48013766613/run1](https://github.com/AGKulikov/Status/actions/runs/48013766613) SUCCESS, commit6b4aab5486dab0f6eba5677c1f86f08a78891fcf/tree1b49b43100f1ea378d165b0bce529ad93fc597ac. Release473392342/tag natro-v3.7.7,14assets, опубликован08.12.2026 в10:51:15МСК. Actual public source inventory и [14assets/13SUMS](../releases/3.7.7/publication-verification.json)/workflow anonymous51/23 PASS; [отдельный root anonymous replay](../releases/3.7.7/independent-public-channel-verification.json) также PASS:51/23, полныеAPK bytes/signature/API28 совпали; PUBLISH PASS |
| FIELD | Физическая непрерывность карточки обоих экранов, CPU/frame pacing/cold-start/update/restore и причинность25с gap, native133/ANR OPEN. Прежние отрицательные FIELD не отменены |

Опубликованная пара — Natro3.7.7/208021410 и Navigator30.3.0 Natro3.7.7/739564654;
Music8/Helper71/HUD Speed Bridge прежние. [Матрица](../releases/3.7.7/acceptance-summary.md)
сохраняет требования CARD/MAP/NAV/DIAG/REL/BASE/backup отдельно от уровня evidence.

## Документационный closeout

Exact-source CI/APK/publisher/public source inventory и независимый APK/updater
readback подтверждены. Runtime/signing checkout не менялся. Одна новая итоговая
запись S344 дополняет immutable S343; README/current/index/release/checkpoint и
sanitized reports подготовлены вместе. Следующий шаг — final docs checks/review,
atomic publication и проверка remote docs commit/tree. Документационный commit
не является новой сборкой или FIELD-проверкой; runtime identity остаётся7adf4115.


Source publication verifier сохранён отдельно от runtime:
[helper/test/recipe](../releases/3.7.7/source-verifier-readme.md) и
[local verification](../releases/3.7.7/source-verifier-local-verification.json).
7synthetic tests,4independent extra ZIP cases и локально созданные TAR/ZIP
5197files/121179920blob bytes PASS. Это историческая проверка инструмента, отдельная от выполненной позднее
[actual public source inventory](../releases/3.7.7/source-publication-verification.json):
anonymous51133804bytes/SHA116d510a…7d18763f,5197tracked blobs/121179920bytes,
47executable/0symlink,0missing/extra/unsafe PASS. Public tag и branch проверены
на frozen source до документационного closeout.


[CI artifact metadata](../releases/3.7.7/ci-artifacts.json),
[archive verification](../releases/3.7.7/ci-artifact-verification.json) и exact
recount сохранены в docs. В archive report удалены лишь временные absolute paths,
`original_report_sha256` сохранён. [Public downloader](../releases/3.7.7/download_public_source.py)
также сохранён как project-owned source и прошёл AST parse; сам AST parse не объявляется сетевой проверкой. Последующий actual anonymous
download/full inventory подтверждён отдельным receipt выше.


[Publisher input review](../releases/3.7.7/independent-publisher-input-review.json)
подтвердил12staged files, точные signed output hashes и обе notes. Это проверка
входов publisher, не результат публикации. Release notes заморожены; signing
handoff payloads и APK в документационный пакет не копируются. Release branch
остаётся на frozen runtime до actual public source inventory PASS.
