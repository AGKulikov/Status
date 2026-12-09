# Natro / Navigator 3.7.9

09.12.2026. **Stable/latest3.7.9 опубликован; SOURCE/TEST/APK/PUBLISH PASS. FIELD OPEN.**
[Скачать пару](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.9).
Предыдущий выпуск — [3.7.8](../3.7.8/README_RU.md).
[Состав](../../tasks/2026-12-09-improvements-379.md) ·
[Этапы выпуска](../../tasks/2026-12-09-release-closeout-379.md) ·
[Матрица приёмки](acceptance-summary.md).

| Приложение | Версия | versionCode |
|---|---|---:|
| Natro |3.7.9|208021412|
| Navigator |30.3.0 Natro3.7.9|739564656|
| Music / Helper |8 /71,без нового выпуска|прежние|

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

Полный CI не доказывает физическую непрерывность карточки, установку/сохранность
данных на KX11 или устранение native133/ANR. Отрицательный FIELD378 сохранён.

## Изменения

CARD исправляет доказанную гонку между asynchronous GPU request и callback:
актуальная native revision могла отсутствовать среди request-time образцов.
Подтверждённые callback variants теперь входят в прежний bounded capture;
changed owner/association/geometry, overflow и неизвестная revision позднего tile
по-прежнему отклоняют неполное доказательство. Исходные timestamps, native
resources/timing, route/identity/freshness/ambiguity/ABA и work/deadline сохранены.

Main IPC переносит payload-free broadcast на bounded worker. RAM clear немедленный,
новое состояние после reconnect не теряется. Это причинное исправление найденного
blocking call, не доказанное устранение всех предыдущих ANR.

Backup явно поддерживает335…411→412; прежние same/reject/schema/no-mutation,
типы/defaults/keys/roots/adapters сохранены. Прямой Android installer,
ANCS/Sprut logic, стабильные signer/package/data не меняются.

## Доказательства

- [Build provenance](build-provenance.json), [CI API metadata](ci-artifacts.json).
- [CI archives/provenance](archive-verification.json), [independent recount](independent-ci-test-recount.json), [read-only receipt review](independent-ci-receipt-review.json).
- [Release orchestration review](release-orchestration-review.json), [normalized comparison](orchestration-normalized-comparison.json).
- [CARD independent replay](card-independent/README.md), [actual native callback integration](card-callback/README.md).
- [Main IPC independent review](ipc-independent/README.md), [production-chain replay](ipc-main-thread-replay.json).
- [Migration](migration-verification.json), [storage review](../../backup/2026-12-09-storage-review-379.json).

Scoped local, synthetic и повторные тесты не прибавляются к fullCI counts.
Actual unsigned APK evidence сохранены отдельно: [native startup boundary](unsigned-navigator-native-startup-boundary.json)
и [paired DEX](unsigned-map-protected-pair-verification.json); они не заменяют
проверку окончательной подписанной пары.

## FIELD

Отрицательный [FIELD3.7.8](../../diagnostics/FIELD_3_7_8_2026_12_09_RU.md) сохраняется.
Доказанный source дефект не объявляется единственной причиной каждого пропадания.
Физическая непрерывность HUD/приборки, native133, новое уведомление/обновление без
reboot, карта/coldstart/CPU/GC/frame pacing и полный restore/powerloss OPEN.

## 09.12.2026 — подписанная пара и independent APK PASS

[Независимая проверка фактических APK](independent-apk-verification.json) PASS:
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
[Release summary](verification-summary.json), [Natro report](release-report.json),
[Navigator report](navigator-release-report.json), [signed DEX pair](map-protected-pair-verification.json).
Первый local preflight до output не нашёлjavac; JDK21wrapper восстановлен без
изменения source/candidate/проверок, затем signing и independent review PASS.
[Receipt](artifact-local-verification.json); это не failed CI.

Метаданные install-over не являются физической установкой или проверкой
сохранности данных на KX11. SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.

## 09.12.2026 — actual native API

[Независимая проверка actual DEX](native-api-verification.json) и её
[stdout](native-api-verification.txt) подтвердили32declarations в окончательном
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
[Два publisher archives](publisher-archive-verification.json),
[14assets/13SUMS](publication-verification.json) и [provenance](publication-provenance.json) PASS.
Подписанные APK и frozen notes побайтно совпали с опубликованными inputs;
source/tag остаются exact51de68d4/tree81a77c45.

[Независимый anonymous public APK/updater readback](independent-public-channel-verification.json)
подтвердил latest/release/source, оба actualAPK SHA/size/stable signer/v2/v3/API28
и выбор379 из53Natro/25Navigator manifests. [Anonymous source inventory](source-publication-verification.json)
до продвижения docs branch сравнил каждый tracked path/blob/mode с frozen source:
**5386files/623directories/47executable/123489639blob bytes**,0symlinks/missing/extra/unsafe paths.
Public source asset853985434:51741527bytes, SHA256
`1a9211454e87bc54489d3e7c44ee41a57006df87c9c472fe22919f9f8995cf06`.
[Metadata](public-source-metadata.json), [public API](public-source-api.json),
[anonymous download receipt](source-anonymous-download.json) сохранены.
Pattern scan не является исчерпывающим аудитом секретов/лицензий.

**SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.** Отрицательный FIELD378 сохранён.
Документационный closeout публикуется отдельно от frozen runtime; remote commit/tree
проверяется после его push. Это не меняет tag, APK или source archive выпуска.
