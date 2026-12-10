# 3.8.1 — SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN

10.12.2026 в18:35:34МСК опубликован stable/latest
[Natro/Navigator3.8.1](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.1),
release476897914/tag natro-v3.8.1. Все программные и публичные gates PASS:
exact source317ec1db, full CI2894Android/540XML+618Python all0, независимая
проверка подписанной пары/native API/IPC, publisher48581683163,14assets/13SUMS,
anonymous updater/APK55/27 и every-path/blob/mode source inventory без расхождений.
**FIELD остаётся OPEN**; отрицательный результат380 и причинные ограничения
сохранены. Closeout публикуется отдельным документационным коммитом;
runtime tag/archive/APK неизменны.

## История prerecord перед подписью и публикацией

10.12.2026. Продолжение ранее разрешённого выпуска по USER «Дорабатывай» и
[prerecord](2026-12-10-improvements-381.md). Новые production edits, настройки,
версии и функциональные требования этим этапом не вводятся. Пара:
Natro3.8.1/208021414 и Navigator30.3.0 Natro3.8.1/739564658;
Music8/Helper71/HUD Speed Bridge прежние.

На момент этого prerecord SOURCE/full TEST подтверждены; окончательные
APK/PUBLISH/readback и документационный closeout ещё OPEN. Последний публичный
выпуск3.8.0 и отрицательный CARD FIELD380 сохраняются. Этот документ дополняется
фактическими receipts после выполнения соответствующего этапа.

## Сверка исходников и чтение требований

Чистый runtime checkout и remote branch `release/natro-3.8.1` сверены:
`317ec1db814dc778b7908f86b401747c52ee70fe`, tree
`88214ad126936e8cfe85d878d851236f292be504`. Проверка requirements до чтения
generated views:24 modules/449 canonical rows PASS, revision
`ee533b818f301b0e`. Прочитаны AGENTS, COMMON/current/routing, полные REL и BASE,
UPDATING, saved381 prerecord/component/release reports и предыдущий380 closeout.

Поиск `REL GATE-003 GATE-004 подпись публикация` охватил235sections; дополнительный
`REL выпуск публикац подпис обновлен` —287sections. Все страницы/фрагменты
первого набора и52 дополнительных sections второго рассмотрены; усечённые
середины выведены отдельно. Для длинного S162 просмотрены все161 matching lines
с дополнительным выводом хвоста. Прочитаны относящиеся к текущему выпуску
полные S055/S056/S142/S271/S355/S357/S358@ee533b818f301b0e, исходные REL/BASE,
GATE-003/004/006 и parent scope; релевантные исторические дополнения S162
о сохранённой подписи, exact source/CI и раздельной FIELD-приёмке.
Предыдущий полный production scope и чтение связанных CARD/MAP/DIAG/backup
требований остаются в сохранённых381tasks: новый production scope не открывается.
Это проверка release scope и сохранённых условий, не заявление о полном
исполнении всех449 требований проекта.

S357 прямо включает проверенный выпуск в разрешённое поручение. Исторические
ограничения отдельных исследовательских задач не заменяют это решение.
Signature-only handoff в текущем reviewed publisher сохраняет закрытый ключ
вне Git; старый transport349 не переносится на текущую схему.

## Критерии и имеющиеся доказательства

| Scope / IDs | Подтверждено к prerecord | Следующий обязательный этап |
|---|---|---|
| REL-007/009/010/013, BASE-001/004 | Exact runtime317ec1db/tree88214ad1 опубликован; CI48486058783 на orchestrator4215cb2f554e8fed085ad7bc83112d7958bf8439 SUCCESS | Сохранить неизменные identities в reports/publisher/source readback |
| REL-006/010/017, GATE-003/004, BASE-006 | Независимый пересчёт:2894Android/540XML и618Python,0failures/errors/skips; копии XML совпали, required381migration case исполнен | Подписать exact CI pair прежним ключом; direct APK/API28/payload/native API/IPC verification |
| REL-001/002/003/005/006/015 | Планы414/658 и pinned previous380/packaging358 разделены, ключ восстанавливается из прежнего private backup | Actual label/package/SDK/permissions/version/signer/v2/v3/align/install-over metadata и byte-exact reconstruction |
| REL-007/008/009/010/013/014/017 | Исходники/checkpoints и прежний отрицательный FIELD сохранены | Reviewed notes/reports/handoffs, publisher,14assets/13SUMS, independent anonymous updater/APK/source inventory |
| CARD/MAP/NAV/DIAG/ANCS/NATRO/MUSIC, KNOW-002/003 | Существующие scope/causal limits в381acceptance matrix; новый код этим этапом не меняется | FIELD обоих экранов/compact transition/30мин/performance/update/BT/restore остаётся OPEN |
| REL-002, backup contract | Existing3owner review/inventory101 и новый migration case в полном AndroidCI PASS; defaults/schema/roots прежние | Полное физическое restore/powerloss остаётся FIELD OPEN |
| REL-012 | N/A: новый дизайн приборки не создаётся | Никакого дополнительного design approval gate |

Local/scoped/repeated tests не прибавляются к полному CI. Первый environmental
local Python failure из предыдущего этапа сохраняется отдельно; успешный полный
CI не переписывает его историю и не доказывает FIELD.

## Порядок завершения

1. Сохранить3archives/API identities/SHA/size/CRC и independent recount receipts.
2. Выполнить штатный `tools/release381/sign_release.py`, независимый
   `independent_apk_review.py` и actual-native-API проверку обоих pinned APK.
   Новый ключ/debug signing, source changes и ручное ослабление gates недопустимы.
3. На отдельной `ci/natro-3.8.1` подготовить reviewed notes, reports, manifests,
   signature-only gzip handoffs и exact publish-input. Проверить diff; push
   publish-input запускает прежний publisher с draft/readback checks.
4. После SUCCESS проверить оба publisher ZIP/14assets/13SUMS, independent
   anonymous updater/APK readback и source archive по каждому path/blob/mode.
   Runtime branch до source inventory остаётся на317ec1db.
5. Только после этого обновить README/current/ledger/release protocol и матрицу,
   связанные knowledge/research status при изменении сведений, сохранить receipts
   без приватных данных. Не менять tag/source archive/выданные APK. Выполнить
   requirements build/check и проверку ссылок/смысла; опубликовать согласованный
   docs commit и сверить remote commit/tree. Immutable ledger prefix и архивы прежние.

## FIELD и границы результата

Исправлен воспроизведённый программный blanket geometry отказ callback, но не
доказано, что он объясняет все пропадания380. Семь geometry-unknown samples —
корреляция; compact SECONDARY уже захватывался. Сохранены full candidate universe,
source/identity/owner/epoch/ABA/freshness/opacity/details/work/deadline guards.
Journal reduction35,184% относится к replay старого FIELD380 input, а не к
измерению новой поездки. Runtime ANCS/радио/retry/direct installer/DNS/auth/
nativeMusic8 не менялись. Непрерывность карточки HUD/приборки, физическая
установка/update безreboot, новое уведомление, штатный Bluetooth, coldstart,
CPU/GC/frame pacing, fullrestore/powerloss остаются OPEN. Native133/DNS и причины
всех прежних card gaps не объявляются устранёнными.


## Данные завершения по фактическим receipts

| Этап | Итоговый статус | Доказательство |
|---|---|---|
| Source | PASS |317ec1db814dc778b7908f86b401747c52ee70fe /88214ad126936e8cfe85d878d851236f292be504 |
| Полный CI и independent recount | PASS |48486058783;2894Android/540XML+618Python,0failures/errors/skips |
| Окончательная подписанная пара / native API / IPC | PASS | actual signed pair/API28/native API/11DEX IPC checks PASS |
| Publisher | SUCCESS | 48581683163 / 6aa0a9c02859cc16fdafd18e38bb9e9da9710dca |
| Release / latest | опубликован/подтверждён | 476897914 / 18:35:34МСК (2026-12-10T15:35:34Z) |
|14assets/13SUMS и publisher archives | PASS | [Публикация](../releases/3.8.1/publication-verification.json), [2archives](../releases/3.8.1/publisher-archive-verification.json) |
| Independent anonymous updater/APK | PASS | [Public readback](../releases/3.8.1/independent-public-channel-verification.json):55Natro/27Navigator manifests, обе APK/signatures/API28 |
| Every-path/blob/mode source inventory | PASS | [Anonymous source readback](../releases/3.8.1/source-publication-verification.json):5610files/647dirs/48exec/125264584blob bytes,0differences |
| Документационный closeout | Готов к публикации | Публикуется отдельным документационным коммитом; runtime tag/archive неизменны |
| FIELD | OPEN | Отрицательный FIELD380 сохранён; новая поездка381 отсутствует |

Private signing material, промежуточные source candidates и пользовательские
сырые журналы в этот docs commit не включаются. Первая local попытка подписи
остановилась до подписи APK из-за отсутствующего executable `javac`. Установленный
Java21 содержал модуль `jdk.compiler`; его вызвали через wrapper внерепозитория,
после чего тот же штатный signing script завершился успешно. Runtime/tooling
source и test assertions не менялись, полный CI оставался SUCCESS. Это отказ
локального окружения, не production/APK failure. Временные signing archive/key
удалены после проверки; итог подтверждают actual-APK receipts.


## Подписанная пара — фактическая проверка10.12.2026

[Independent APK](../releases/3.8.1/independent-apk-verification.json),
[native API](../releases/3.8.1/independent-native-api-verification.json) и
[actual IPC pair](../releases/3.8.1/map-protected-pair-verification.json) PASS:
stable signer/v2/v3/one signer/exact API28/align/SDK/permissions/labels,
install-over380 metadata и CI payload equality. Navigator изменяет относительно380
только AndroidManifest.xml/classes19.dex; native declarations32 и IPC checks11
проверены по фактическим DEX. Natro embedded source revision совпадает с317ec1db.
Это не физическая установка/callback delivery/отрисовка наKX11.

| APK | Байты | SHA256 |
|---|---:|---|
| Natro-3.8.1-signed.apk |30694130|`5991b5e22178670f609c2a559df249a9d86ba8ebc61dd65e90645fbec1e96257`|
| Navigator-30.3.0-Natro-3.8.1-signed.apk |156477034|`d2e915a01a85c9e5569f729bfd2fea9763ce459bd6d6f3058e1ecc11c6b46721`|

[3archives](../releases/3.8.1/ci-archive-verification.json),
[actual XML recount](../releases/3.8.1/ci-test-recount.json) и
[3critical cases](../releases/3.8.1/independent-critical-ci-cases.json) сохранены
byte-exact: migration380→381 и2actual ZIP diagnostic cases исполнились в полномCI.
[Summary](../releases/3.8.1/verification-summary.json) связывает обе подписи с
exact runtime/tree/build/orchestrator. Gzip handoffs воспроизводят signed bytes;
частные key/password остаются внеGit.

Publisher input опубликован наci/natro-3.8.1, commit
`6aa0a9c02859cc16fdafd18e38bb9e9da9710dca`. Trigger не является PUBLISH PASS;
фактический run/latest/readback фиксируются после успешной проверки.


## Фактическая публикация — независимые readbacks PASS

[Publisher48581683163](https://github.com/AGKulikov/Status/actions/runs/48581683163)
SUCCESS, commit `6aa0a9c02859cc16fdafd18e38bb9e9da9710dca`.
Stable/latest release476897914/tag `natro-v3.8.1` опубликован10.12.2026 в
**18:35:34МСК** (15:35:34Z). Tag→runtime317ec1db сверён, вrelease14assets.
Publisher archive/asset reconciliation, anonymous source и независимый
[anonymous updater/APK readback](../releases/3.8.1/independent-public-channel-verification.json)
PASS. Latest/tag/source совпадают; обновлятор выбирает381 среди55Natro и
27Navigator manifests. Обе публичные APK совпадают поSHA256/bytes с reviewed
pair, manifests иreports; stable signer/v2/v3/exactAPI28 повторно подтверждены.
Source inventory выполнен до продвижения runtime branch.


## Проверка опубликованного source archive и publisher artifacts

[Два publisher archives](../releases/3.8.1/publisher-archive-verification.json)
прошли API digest/size, SHA256, CRC и безопасное извлечение.
[14assets/13SUMS](../releases/3.8.1/publication-verification.json) совпадают с
проверенными signed pair/reports/notes; public API digest/size подтверждены.
[Anonymous source readback](../releases/3.8.1/source-publication-verification.json)
проверил каждый tracked path/blob/mode против frozen317ec1db/tree88214ad1:
5610files,647directories,48executablefiles,125264584blob bytes,0differences.
Source asset861031515:52166188bytes, SHA256
`e50d2a394cbb66d10034f2f57dc1e51001ddb9fd77c169287a0018581b747c37`.
[Public metadata](../releases/3.8.1/public-source-metadata.json) и
[download receipt](../releases/3.8.1/source-anonymous-download.json) подтверждают
anonymousHTTP200 безauthorization/cookies; tag иreleasebranch вмоментreadback
оба указывали на frozen source. Secret-pattern scan имеет указанную вreceipt
ограниченную полноту; это не physical KX11 приёмка.
