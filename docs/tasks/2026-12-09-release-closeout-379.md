# 3.7.9 — выпуск исправлений карточки и main IPC

09.12.2026. **SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.**
Stable/latest3.7.9 опубликован09:03:36МСК; рабочая ветка `release/natro-3.7.9`.

[Исходный состав и критерии](2026-12-09-improvements-379.md),
[release prerecord](../releases/3.7.9/release-continuation-prerecord.md)
сохраняют поручение пользователя и селективное чтение требований до продолжения.
Новых функциональных требований или ослабления gates нет.

## 09.12.2026 — точный SOURCE и полный TEST подтверждены

Runtime `51de68d4ff8ef993881910817b62b088e2e0489c`, tree
`81a77c45dd313dce915f3bc3e4fb0a72b437907b` опубликованы в `release/natro-3.7.9`
и сверены с remote. Frozen runtime/signing checkout чистый; документационный
closeout готовится отдельно без изменения runtime.

[CI48238167539](https://github.com/AGKulikov/Status/actions/runs/48238167539)
завершён SUCCESS, runNumber1/attempt1, orchestrator
`aced4f1a2c302f2308040b68d994154a697e01c7`, tree
`737fd84870cb3b4bffc3913ff1e193e18ba55700`.
Независимый recount: **2874 Android /536 XML и578 Python**, failures/errors/skips0.
Две копии XML совпали побайтно, testcase identities уникальны; новый метод
`restores378AndOlderDefaultsOn379WithoutMutatingRejectedSnapshots` исполнен.
API provenance/3archive SHA/size/CRC/safe extraction PASS. Дополнительный
read-only review повторно пересчитал XML и проверил фактические3archive SHA/size;
тесты не перезапускал, дополнительные counts не добавляются.

Это заменяет прежние SOURCE/full TEST OPEN как текущий статус, сохраняя их
историю в prerecord. На момент CI actual signed APK/PUBLISH/FIELD были OPEN;
ниже зафиксирован последующий APK PASS.
На стадии завершения CI последним опубликованным был3.7.8; его отрицательный CARD FIELD
не отменён. Полный CI не доказывает физическую непрерывность карточки,
установку/сохранность данных на KX11 или устранение native133/ANR.

## Состав и доказательства

| Этап | Подтверждение / остаётся открытым |
|---|---|
| SOURCE | Exact commit/tree выше опубликованы; scoped independent CARD/main IPC/tooling reviews и storage2owners review PASS |
| CARD SOURCE/local TEST | [GPU-advance independent replay](../releases/3.7.9/card-independent/README.md): baseline2positiveRED/15negativePASS → candidate17PASS. [Native callback pipeline](../releases/3.7.9/card-callback/README.md):2метода/4сценария GREEN; strict owner/geometry/revision/route/freshness и worker budgets сохранены |
| Main IPC SOURCE/local TEST | [Review](../releases/3.7.9/ipc-independent/README.md) и [production-chain replay](../releases/3.7.9/ipc-main-thread-replay.json) PASS; bounded worker, immediate clear/latest reconnect state; новое устранение native133/ANR не заявлено |
| Backup | [Migration](../releases/3.7.9/migration-verification.json):77source versions335…411→412/same/reject/schema/no mutation; [2owner review](../backup/2026-12-09-storage-review-379.json), inventory101 PASS. Required migration case полного CI PASS; physical restore/powerloss OPEN |
| Full TEST | [3archives](../releases/3.7.9/archive-verification.json), [independent recount](../releases/3.7.9/independent-ci-test-recount.json), [дополнительный read-only review](../releases/3.7.9/independent-ci-receipt-review.json) PASS:2874Android/536XML+578Python,all0. Scoped local/internal/repeated counts не суммируются |
| APK | [Independent actual pair](../releases/3.7.9/independent-apk-verification.json) PASS: stable signer/v2/v3/API28/align/install-over378 metadata/payload/native startup boundary/11DEX checks. Physical installation отдельно |
| PUBLISH | PASS: publisher48240371532/release474749367,14assets/13SUMS, independent anonymous APK/updater readback и every-path/blob/mode source inventory; remote docs closeout отдельно |
| FIELD | OPEN: непрерывность обеих карточек/30мин, карта/coldstart/resize, CPU/GC/frame pacing, update без reboot/новое уведомление/штатный Bluetooth/native133, full restore/powerloss; отрицательный FIELD378 сохранён |

## Публикация документации

Фактические результаты добавляются в release README, acceptance/provenance/receipts,
README/current/ledger/index вместе. Исходный prefix ledger51de68d4 и исторический
архив24.11 неизменны. Runtime tag/source не меняется последующим docs commit.
Публикация и remote verification этого closeout пока OPEN.

## 09.12.2026 — подписанная пара и independent APK PASS

[Независимая проверка фактических APK](../releases/3.7.9/independent-apk-verification.json) PASS:
один стабильный signer, v2/v3, exact API28,16KiB alignment, labels/SDK/permissions,
install-over378 metadata, signed payload equality кCI и embedded Git source Natro.
Navigator относительно378 меняет только manifest/classes19; reproducible wrappers
и native startup boundaries baseline358 сохранены. Реальная DEX-пара проходит
11checks protected-area capability bit17/message23 и geometry path.

| APK | Байты | SHA256 |
|---|---:|---|
| Natro-3.7.9-signed.apk |30677746|`cb497371cc2ec660e2dd5087e901be7b669be62a7c6371e0984b0e53996a6fac`|
| Navigator-30.3.0-Natro-3.7.9-signed.apk |156472938|`14d71d103b3fd3dafe980bd5fc0ebe97222528675d4a7c524aeb63198239f13a`|

Stable certificate SHA256:
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
[Release summary](../releases/3.7.9/verification-summary.json), [Natro report](../releases/3.7.9/release-report.json),
[Navigator report](../releases/3.7.9/navigator-release-report.json), [signed DEX pair](../releases/3.7.9/map-protected-pair-verification.json).
Первый local preflight до output не нашёлjavac; JDK21wrapper восстановлен без
изменения source/candidate/проверок, затем signing и independent review PASS.
[Receipt](../releases/3.7.9/artifact-local-verification.json); это не failed CI.

Метаданные install-over не являются физической установкой или проверкой
сохранности данных на KX11. SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.

## 09.12.2026 — actual native API

[Независимая проверка actual DEX](../releases/3.7.9/native-api-verification.json) и её
[stdout](../releases/3.7.9/native-api-verification.txt) подтвердили32declarations в окончательном
signed Navigator379 и pinned previous378: public methods/interface flags,
weak camera listener add/remove и direct image-ready callback overload сохранены.
Это совместимость объявлений API, не подтверждение доставки callbacks или pixels
наKX11; FIELD остаётся OPEN.

## 09.12.2026 — stable/latest опубликован и независимо проверен

[Publisher48240371532](https://github.com/AGKulikov/Status/actions/runs/48240371532)
завершён SUCCESS, runNumber1/attempt1; orchestration commit
`c0d9b75862729016a8b495b4234a9ccf91bc374e`, tree
`ff60f2d75d381208d31ac3d11c56e6023bd90554`.
Release474749367/tag `natro-v3.7.9`, stable/latest опубликован
**09.12.2026 в09:03:36МСК** (06:03:36Z). [Скачать пару](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.9).
[Два publisher archives](../releases/3.7.9/publisher-archive-verification.json),
[14assets/13SUMS](../releases/3.7.9/publication-verification.json) и [provenance](../releases/3.7.9/publication-provenance.json) PASS.
Подписанные APK и frozen notes побайтно совпали с опубликованными inputs;
source/tag остаются exact51de68d4/tree81a77c45.

[Независимый anonymous public APK/updater readback](../releases/3.7.9/independent-public-channel-verification.json)
подтвердил latest/release/source, оба actualAPK SHA/size/stable signer/v2/v3/API28
и выбор379 из53Natro/25Navigator manifests. [Anonymous source inventory](../releases/3.7.9/source-publication-verification.json)
до продвижения docs branch сравнил каждый tracked path/blob/mode с frozen source:
**5386files/623directories/47executable/123489639blob bytes**,0symlinks/missing/extra/unsafe paths.
Public source asset853985434:51741527bytes, SHA256
`1a9211454e87bc54489d3e7c44ee41a57006df87c9c472fe22919f9f8995cf06`.
[Metadata](../releases/3.7.9/public-source-metadata.json), [public API](../releases/3.7.9/public-source-api.json),
[anonymous download receipt](../releases/3.7.9/source-anonymous-download.json) сохранены.
Pattern scan не является исчерпывающим аудитом секретов/лицензий.

**SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.** Отрицательный FIELD378 сохранён.
Документационный closeout публикуется отдельно от frozen runtime; remote commit/tree
проверяется после его push. Это не меняет tag, APK или source archive выпуска.
