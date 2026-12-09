# 3.7.9 — исправления после FIELD 3.7.8

09.12.2026. USER поручил «Исправляй все» после нового архива и подтвердил:
подсказка у поворота в основном Навигаторе видна, когда наша основная карточка
отсутствует. [FIELD378](../diagnostics/FIELD_3_7_8_2026_12_09_RU.md) сохраняется
как отрицательный результат. Последний опубликованный комплект — 3.7.8.

## Исходная точка и чтение

Рабочая ветка `release/natro-3.7.9` от проверенного remote
`09fde4549071e0aa2412508d48a818a2c9477728` (docs tree
`3708130856611ac634d029630504d26ce38b428b`). Runtime исходной пары378:
`4ade5d32623fc1b84a29fef648db3aa62695f81d`.
До views выполнен requirements check:24modules/449canonical rows/full coverage OK.
Прочитаны AGENTS, COMMON, CURRENT, routing/UPDATING и сохранённый FIELD-checkpoint.
Scoped discovery предыдущего разбора43b4c7d57734fd02 переиспользуется для
неизменённых CARD/ANCS/FIELD/KNOW; новый release/storage scope требует REL/BASE,
FULL_BACKUP_CONTRACT и source inventory, связанные пункты ниже.
Поиск `backup defaultsSchema восстановлен совместим 3.7.8 3.7.9` по всему ledger
даёт160разделов; snippets просмотрены страницами0/60/120. Прочитаны актуальные
S324/S341/S346/S347/S348 и backup S122 с родителями; общая историческая полнота
всех функций этим не утверждается. Детальные source reading/repro каждой
подсистемы записываются в её task report до production edits.

Новые canonical IDs не вводятся. Ничего из прежних требований не заменяется:
это исполнение существующих CARD/NAV/NATRO/DIAG/REL и поддержка нового номера.

## Разрешённый состав

1. Карточка: установить и воспроизвести production-причины first-proof/revision
   churn и перехода fixed_command/route_balloon; внести причинное исправление
   и достаточную bounded privacy-safe диагностику. Не считать source hidden
   физическим исчезновением; consumer и source интервалы отдельны.
   Сохранить штатные графику/команды, native timing, route/identity/source/freshness,
   proof uniqueness/equivalence, ABA, cancellation/work/deadline budgets и NAV-019.
   Не удерживать старые метры/знак ради отсутствия мерцания и не добавлять новый UI.
2. Natro main IPC: устранить блокирующее sendBroadcast из clear/onUnbind,
   подтверждённое watchdog2,462с на outgoing377; цепочка присутствует в378.
   Сохранить немедленную очистку текущего state, delivery ordering/новейшее
   состояние и bounded очередь; рассмотреть быстрый reconnect и отказ транспорта.
   Это не доказанное устранение исторического Navigator ANR/native133.
3. Пара379: Natro208021412 / Navigator739564656, stable signer/package/data и
   прямой Android installer сохранены. Music8/Helper71/HUD Speed Bridge прежние.
4. Backup: разрешить explicit restore335…411→412, same412 no-op и прежние
   rejects/no-mutation. Обновить fingerprint только после review каждого реально
   изменённого owner. Новых settings/defaults/roots/adapters не планируется.

ANCS/Sprut текущей378 дали bounded positive и не дают основания менять их
recovery/network logic. Причина двух процессов/late133 и доставка нового
уведомления остаются отдельными OPEN; отсутствие свежего popup не означает
его отказ. Исторические crash/ANR не переносить на379.

## Матрица критериев до реализации

| Требования / зависимости | Обязательная проверка | Статус |
|---|---|---|
| CARD-011/017/018/019/020/026, MAP-033/054; GATE-035/041/058/060 | Production RED→GREEN; first-proof/смена binding/revisions, старый/чужой source, route reset, unknown competitor, свежие метры, обе цели | SOURCE/TEST OPEN; FIELD отрицательный378,379OPEN |
| NAV-019/021, MAP-017/032/034/040, NATRO-023; GATE-075/087/107 | Карта, бюджет worker, current owner, async teardown без изменения живого native path; performance/reconnect guards | SOURCE/TEST OPEN; physical FIELD OPEN |
| NAV-004/005/011/020, NATRO-001/003/004; DIAG | Blocking broadcast вне main, bounded coalescing, latest state after reconnect, сбой и повтор доставки; no hidden blocking fallback | SOURCE/TEST OPEN |
| ANCS-001…006/012…015, NOTIF, NATRO-031; GATE-061/096 | Unchanged logic regression, update без reboot и новое notification; Sprut reconnect отдельно | Нет production scope без новых доказательств; FIELD OPEN/PARTIAL |
| REL-001…011/013…017, BASE-001/004/006 | Exact source/tree/full Android+Python CI, native/APK pair, stable signer/API28/align/install-over378, public channel/readback/source inventory | SOURCE/TEST/APK/PUBLISH OPEN |
| Backup full contract / defaults compatibility | New378→379 case вместе со всеми historical methods; explicit/effective/unknown, same/reject/schema/no-mutation; review owner diff и inventory | SOURCE/TEST OPEN; FIELD restore/powerloss OPEN |
| REL-013/014/016, KNOW-002/003 | Согласованные отчёты, current/README/ledger/index; raw private evidence не публиковать | Prerecord создан; closeout OPEN |

REL-012: новый дизайн приборки не создаётся; отдельное согласование дизайна
к этому исправлению существующих функций не применяется.

## Подготовка версии и backup

В `build.gradle` добавлено только отображение 3.7.9 → 208021412. Frozen default
2.2.10 и прежние номера сохранены. `BackupDefaultsMigration` меняет только
compatibility ceiling 411 → 412 и комментарии, без новых ключей, типов, defaults,
roots или adapters. Root независимо рассмотрел этот diff и новый тест: scoped
SOURCE review PASS; это не полный review выпуска.

Добавлен отдельный Android method
`restores378AndOlderDefaultsOn379WithoutMutatingRejectedSnapshots`. Все прежние
методы побайтно совпадают с base09fde454. [Portable replay](../releases/3.7.9/replay_migration.py)
исполняет точное тело нового метода и реальные production JSON/XML/files,
заменяя лишь Robolectric cache directory. [Receipt](../releases/3.7.9/migration-verification.json):
baseline RED/current GREEN, 77 исходных версий335…411 → 412; same412 не создаёт
absent XML;334/413/schema mismatch отклоняются без изменения байтов;
explicit/effective/unknown и long type сохраняются. Inventory unit6 и actual
archive/restore-interruption core1 PASS, failures/errors/skips0.

Первый inventory check ожидаемо обнаружил изменённый migration owner до review.
После окончательного IPC freeze рассмотрены2owners; обновлены только их
fingerprints, остальные99 и все policies неизменны. Inventory101owners PASS;
[storage review](../backup/2026-12-09-storage-review-379.json) содержит hashes и
ограничения. Полный Android/Robolectric CI, APK, install-over и физический
restore/powerloss остаются OPEN; portable replay их не заменяет.

## Состояние

Prerecord подготовлен до version/storage edits; окончательный локальный
checkpoint приведён ниже. Этот документ не означает готовый APK.
Проверки/исходники/коммит/сборка/подпись/публикация будут записаны по фактическим
результатам, не по запланированным числам. Полная FIELD-приёмка остаётся отдельной.


## Локальный checkpoint перед полным CI

- Backup/version: scoped SOURCE review и local TEST PASS, как описано выше.
- [Main IPC](2026-12-09-nav-disconnect-379.md): author freeze, root и отдельный
  reviewer PASS; точный production onUnbind/clear/notify replay и14 новых
  dispatcher JUnit cases GREEN,8 прежних disconnect regressions PASS. Runtime
  production hashes зафиксированы в storage review. Полный Android CI отдельно.
- [Release tooling](2026-12-09-release-tooling-379.md): scoped SOURCE и focused
  TEST PASS;32packaging/10public-source tests,35 negative mutations. Actual APK
  ещё нет, эти результаты не суммируются с будущим полным CI.
- [CARD](2026-12-09-card-379.md): production race GPU advance между request/callback
  воспроизведён на378. Окончательный observer SHA256
  `8b0d736674aef1f1bc9b1a2c2f9ea1a6d591b127317240767c4d72bfdf28fb1d`: root
  static review и [независимый replay](../releases/3.7.9/card-independent/README.md)
  PASS. Baseline:15 negative PASS/2 positive RED; candidate:17/17PASS, включая
  later-tile current/history guards. SOURCE/local TEST scoped PASS. Дополнительный
  actual native factory/StockTurnTextures→observer→currentCard integration replay:
  2метода/4сценария GREEN (1positive/3negative), baseline positiveRED/negativePASS;
  [результат](../releases/3.7.9/card-callback/local-green.txt). Финальный bounded
  suite автора учитывается отдельно в его task report, не вместо full CI.

Scoped SOURCE review и перечисленные local TEST PASS; production исправления
заморожены авторами, полный release evidence ещё не получен. Exact-source full
Android/Python CI, actual signed pair/API28/native boundary,
remote source/public channel/readback и все physical FIELD gates остаются OPEN.
Предыдущие отрицательные FIELD378 и неизвестная причина каждого отдельного
пропадания сохраняются. Этот checkpoint не означает готовый выпуск379.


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
историю в prerecord. Actual signed APK, PUBLISH/readback и FIELD пока OPEN.
Последний опубликованный комплект пока3.7.8; его отрицательный CARD FIELD
не отменён. Полный CI не доказывает физическую непрерывность карточки,
установку/сохранность данных на KX11 или устранение native133/ANR.

[Продолжение выпуска и receipts](2026-12-09-release-closeout-379.md).


Последующий этап09.12: SOURCE/TEST/APK PASS; [actual signed pair verification](../releases/3.7.9/independent-apk-verification.json) подтверждена независимо.
PUBLISH/readback/FIELD остаются OPEN. [Текущий checkpoint](2026-12-09-release-closeout-379.md).


## 09.12.2026 — итог выпуска379

09.12.2026 опубликован stable/latest **Natro/Navigator3.7.9**, release474749367/tag
`natro-v3.7.9`,09:03:36МСК. Runtime51de68d4/tree81a77c45; полный
CI48238167539:2874Android/536XML+578Python,0failures/errors/skips.
Independent signedAPK/API28/stable signer/payload/native boundary/11DEX pair
и32actual native API declarations PASS. Publisher48240371532 SUCCESS,
14assets/13SUMS; independent anonymous APK/updater readback53Natro/25Navigator
и every-path/blob/mode source5386files/623dirs/47exec/123489639blob bytes PASS.
SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN. Music8/Helper71/HUD Speed Bridge прежние.

[Подробный closeout](2026-12-09-release-closeout-379.md) и
[матрица](../releases/3.7.9/acceptance-summary.md) учитывают прежние IDs и gates.
Предыдущие OPEN этого prerecord сохранены как история; отрицательный FIELD378
и физические gates остаются открытыми. Runtime после51de не менялся.
