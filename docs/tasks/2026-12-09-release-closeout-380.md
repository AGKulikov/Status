# 3.8.0 — выпуск CARD fix и диагностики после FIELD379

09.12.2026. **SOURCE/full TEST/APK/PUBLISH PASS; FIELD OPEN.**
Stable/latest опубликован19:07:46МСК; branch `release/natro-3.8.0`.
[Prerecord/история работ](2026-12-09-improvements-380.md),
[release protocol](../releases/3.8.0/README_RU.md),
[матрица](../releases/3.8.0/acceptance-summary.md).

## Чтение требований и scope

Продолжаются существующие CARD/MAP/NAV/ANCS/NOTIF/NATRO-031/MUSIC/DIAG/REL/BASE,
backup и gates из prerecord. Новых canonical IDs или ослабления guards нет.
Перед closeout requirements check449PASS; common/current/updating/REL прочитаны
в этой задаче. Дополнительно search3.8.0/48336370381/b7774037 дал2sections,
S353/S354@77be54945c49b3ec прочитаны полностью с parent scope. Предыдущее scoped
чтение/fixture correction в improvements task сохраняется;449row compliance
по одному check не заявляется. Exact branch/tagb777 сверены public source check
до каких-либо docs edits. Production не меняется, root receipts неизменны.

## SOURCE и первый неуспешный CI

Runtime `b7774037f10cc88e5476e34bf977105d23b1beef`, tree
`3231ba49b17e4f43330db122fbc8c6095c4b052e` опубликованы/remote-проверены.
Production byte-identical к source1 `dd8e7ca1a695380287f8b215c182c27da986244f`;
изменение — historical extraction fixture и связанные evidence/docs.
[Первый CI48336370381](../releases/3.8.0/ci-first-attempt.json) остаётся FAIL:
Android2888/538XML PASS отдельно, Python596/errors1;9decision cases класса не
выполнились. В compile list не попал actual MusicWaveProvenance.
[Correction](../releases/3.8.0/network-startup/fixture-correction/fixture-change.json)
добавил реальный helper без stubs/assertion changes; localRED→10GREEN сохранён.
Failed attempt не подписывался/не публиковался; локальный повтор не заменяет полный CI.

## Полный CI и причинные проверки

[CI48339822655](https://github.com/AGKulikov/Status/actions/runs/48339822655)
SUCCESS, runNumber2/attempt1, build orchestrator
`83db03d8a8eb6d62fdf8775b9831e135e34e2e73`.
[Три archives](../releases/3.8.0/ci-archive-verification.json) SHA/size/API identity/
CRC/safe extraction PASS; [independent actualXML recount](../releases/3.8.0/ci-test-recount.json):
2888Android/538XML+605Python,0failures/errors/skips, no duplicate testcase identities,
копии XML побайтно одинаковы. Required380migration case исполнен.605 — фактический
счётчик нового прогона, не596+10; scoped/repeated тесты отдельно.

| Область | Подтверждение | Ограничение |
|---|---|---|
| CARD | [Source/task](2026-12-09-card-380.md): road-only first-proof race,84author scoped/18independent отдельно, baseline15PASS/3RED; intermediate18th historicalABA blocker сохранён/исправлен; fullCI PASS | Не установлена причина всех33FIELD379 intervals/28,266с или far/near accent mapping |
| ANCS | [Task](2026-12-09-ancs-380.md): delivery/mirror retentionRED→GREEN, bounded10phase/first-owner/late process outcomes,50Python/32JUnit scoped и fullCI PASS | Transport/retry/soleGATT/radio/Helper прежние;133/56с/physical popup OPEN |
| Network/Music | [Task](2026-12-09-network-380.md): generation→ONLINE/boundedDNSreasons/queue age/PID,16JUnit+1capture scoped, fullCI/ZIP export PASS | Нет новых probes/PLAY/device действий; DNS/currentplayback FIELD OPEN |
| Backup/tooling | [Migration](../releases/3.8.0/migration-verification.json), [storage3owners](../backup/2026-12-09-storage-review-380.json):78sources335…412→413/same/reject/schema/no-mutation;101inventory/unit6/archivecore1 и fullCI migration PASS | Нет schema/default changes; fullrestore/powerloss FIELD OPEN |

## Подписанные APK и native API

[Independent actual pair](../releases/3.8.0/independent-apk-verification.json) PASS:
one stable signer/v2/v3/exact API28/align,SDK/permissions/versions/install-over379
metadata, signed payload equality кCI, native packaging boundaries.
[Actual IPC/DEX pair](../releases/3.8.0/map-protected-pair-verification.json):11checks,
protected-area capability bit17/message23. [Native API](../releases/3.8.0/independent-native-api-verification.json):
13classes/32public declarations в current380 и pinned379, включая weak camera
listener и direct image-ready callback overload. Это API boundary, не доставка
callback/пикселей в машине.

| APK | Байты | SHA256 |
|---|---:|---|
| Natro-3.8.0-signed.apk |30690034|`7becadc62b8b2a45db99d82b87ba6de3bb7c1296a615a10fbe42d07e8810c436`|
| Navigator-30.3.0-Natro-3.8.0-signed.apk |156477034|`91dd3294d58b3a90c9f87bd6a6a0f1b7032029495e22ccee27db8af669202da1`|

Stable certificate SHA256:
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
[Summary](../releases/3.8.0/verification-summary.json)/[Natro](../releases/3.8.0/release-report.json)/
[Navigator](../releases/3.8.0/navigator-release-report.json) согласованы; gzip
handoffs побайтно восстановили подписанные APK. Physical installation отдельно.

## Публикация, anonymous канал и source readback

[Publisher48344439877](https://github.com/AGKulikov/Status/actions/runs/48344439877)
SUCCESS, runNumber1/attempt1, commit `15141e756bed0ab17a6a7f9ec316caaa5a455bdf`.
[Archives](../releases/3.8.0/publisher-archive-verification.json) и
[14public asset SHA/size +13SUMS](../releases/3.8.0/publication-verification.json) PASS.
Release475458176, lightweight tag natro-v3.8.0→b777, latest true,
09.12.2026 **19:07:46МСК** (16:07:46Z). Notes/signed inputs совпадают с публикацией.
[Independent anonymous updater/APK](../releases/3.8.0/independent-public-channel-verification.json)
PASS: проверка16:13:03Z, latest/source exact, выбор413/657 из54Natro/26Navigator
manifests; оба скачанных APK hash/size/stable signer/v2/v3/API28 совпали.

[Public source inventory](../releases/3.8.0/source-publication-verification.json)
проверен ДО продвижения docs branch:5503files/636dirs/47exec,124412810blob bytes,
0symlink/unsafe/missing/extra. Asset856136200,51959863bytes, SHA256
`63b7e810af72828da56cdd1579571cae512d1d1f92be910c7a305f2e2dc3a784`.
[Metadata](../releases/3.8.0/public-source-metadata.json),
[anonymous download](../releases/3.8.0/source-anonymous-download.json),
[branch API](../releases/3.8.0/public-branch-api.json) и
[release API](../releases/3.8.0/public-release-api.json) сохранены.
Pattern scan не является исчерпывающим secret/license audit. Последующий docs
commit не меняет runtimeb777/tag/source archive/APK.

## FIELD и документационный closeout

[Исходный отрицательный FIELD379](../diagnostics/FIELD_3_7_9_2026_12_09_RU.md)
сохранён. Нужны физические обе карточки/30мин/route transitions/compactfar-near,
карта/coldstart/resize/CPU/GC/frame pacing, update без reboot/новое уведомление/
штатный Bluetooth/native133, DNS/ONLINE/playback, fullrestore/powerloss.
Новых vehicleID/команд и подтверждённых физических эффектов нет.
SOURCE/TEST/APK/PUBLISH PASS заменяет только прежние OPEN этих стадий380;
FIELD OPEN и история failed CI остаются. Все связанные IDs/gates учтены
в [матрице](../releases/3.8.0/acceptance-summary.md); REL-012 N/A: новый дизайн не создаётся.
README/current/ledger/knowledge/openquestions/research index и release docs
обновляются вместе. Immutable ledger prefixb777/архивы и root receipts сохранены.
Публикация/remote verification этого отдельного docs commit пока OPEN;
parent запишет точный commit/tree после публикации.
