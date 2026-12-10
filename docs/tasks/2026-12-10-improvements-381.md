# 3.8.1 — исправления и диагностика после FIELD380

10.12.2026. USER: «Дорабатывай» после
[полевого разбора380](../diagnostics/FIELD_3_8_0_2026_12_10_RU.md).
Разрешены причинные исправления, улучшение диагностики и выпуск проверенной пары.
Этот prerecord создан до новых production edits; предыдущая read-only задача
сохраняется как история, её границы не подменяют новое поручение.

## База и чтение

Ветка `release/natro-3.8.1` создана от опубликованного FIELD380 checkpoint
`a2c9d26edf86c41567a2ff55bb05322569cbb93e`; root проверил exact remote SHA.
Локальный HEAD совпал, дерево до работ чистое. Последний опубликованный runtime380
`b7774037f10cc88e5476e34bf977105d23b1beef`, tree
`3231ba49b17e4f43330db122fbc8c6095c4b052e`; предыдущая пара413/657.
План следующей версии3.8.1: Natro208021414 / Navigator739564658, прежние package/
подпись/данные. Music8/Helper71/HUD Speed Bridge без нового выпуска.

Requirements check24modules/449canonical/full coverage PASS, редакция
`3dedb35015791a27`. AGENTS/common/current/routing/updating и
[FIELD380 scoped reading](2026-12-10-field-380-review.md) уже прочитаны в этой
задаче; source/profile checkpoints380 и его release gates сохранены.
Поиск3.8.1/FIELD3.8.0/timing_origin дал S356 этой редакции, единственный snippet
просмотрен; S356 — исходный отрицательный FIELD, не доказательство geometry cause.
Действуют S324 постоянной основной карточки, S097/S106/S300 diagnostic privacy/
bounded async, S261 Music Wi-Fi gate и source/identity/epoch/freshness/ABA guards.
Новых canonical IDs и функциональных отмен нет.

При расширении от read-only к implementation каждый владелец до правки своего
компонента дополнительно читает его source dependencies, исторические amendment
и referenced gates, фиксирует это в своём task report. Release owner читает REL
полностью и backup contract; storage owners проверяются до изменения fingerprints.
Этот prerecord не заменяет причинный replay и component-specific чтение и не
заявляет полного аудита449 требований. Независимое исследование допустимо сразу.

## Разрешённый состав и неизменные ограничения

1. CARD first acquisition: воспроизвести fixed HIDDEN→freshness expiry при
   существующей native map texture без current proof. Исследовать eligibility/
   projection/full bounds/pattern preparation/size-anchor revisions и actual
   capture region. Geometry/pixel mismatch пока имеет несколько причин; baseline
   RED→GREEN нужен для каждого объявляемого исправления. Маленький SECONDARY
   действительно захвачен; новый «пропущенный factory» не придумывается.
2. Возможный native handoff допустим только при доказуемой связи нового owner
   с тем же current maneuver. Похожие текст/стрелка/дистанция не дают identity.
   Старые TTL/команды не продлеваются, stale/ABA/wrong-route/owner/competitor
   проверки не ослабляются; clipped/untested candidate не считается отсутствующим.
   Native graphics, optional map policy NAV-019, opacity/details и work/deadline
   budgets сохраняются. Показ основной не зависит от target balloon readiness.
3. Bounded diagnostics: разделить причины no_on_screen и pixel/pattern отказа,
   current/future identity, пригодность образца и capture/geometry generation,
   сохраняя limits/privacy/fail-open. Без raw дорог/координат/пикселей/уведомлений,
   дополнительных network/BLE probes или управляющих действий ради диагностики.
4. Main journal retention: измерить и уменьшить повторный lifecycle/causal шум
   при сохранении transitions, incidents, critical reserve, явных suppressed/
   loss counters и export/clear/rotation.60,8% bytes и253,928с окна — исходное
   evidence ограниченного retention, не установленный writer loss. Не заменять
   причину неограниченными файлами или синхронным IO на main/callback.
5. Harmless Sprut timing_origin: сохранить безопасное allowlisted поле в журнале
   через короткую/разделённую форму; credential redaction не ослаблять. Проверить
   реальный logger/export path и отрицательные secret cases. DNS/auth/retry/
   native Music/PLAY policy не меняются по этому diagnostic дефекту.
6. ANCS/health: current380 warmREADY/new Android delivery — scoped positive,
   native133/двухпроцессная причина/physical popup не установлены. Нового
   transport/radio/installer fix без causal baseline нет; sole GATT/proven drain/
   fresh attempt/peer и direct download→verify→Android installer сохраняются.
   Старые379 ошибки и медленные nonblocking cache writes не объявляются причиной
   CARD/UI freeze. Настройки/defaults/schema не меняются без отдельного основания.
7. Release381: exact published source, полный CI, независимые actual signed pair/
   API28/stable signer/v2/v3/align/install-over380/native boundary/IPC checks,
   public updater/APK/source readback. Explicit backup335…413→414, same414/
   reject/schema/no-mutation/historical cases и owner review обязательны.

## Критерии до production edits

| Требования / зависимости | Критерий | Начальный статус |
|---|---|---|
| CARD-011/017/018/019/020/026, MAP-033/054; GATE-035/041/058/060 | Causal production baselineRED→GREEN, compact/full и transitions, wrong current/future/LANE_SITE/owner/route/epoch/ABA/competitor/empty/stale negatives | SOURCE/TEST OPEN; USER FIELD380 отрицательный сохранён |
| NAV-019/020/021, MAP-017/032/034/040, NATRO-023; GATE-075/082/087/107 | Живая карта/native geometry/current source; capture/work/deadline и opacity/details guards, no UI-blocking | SOURCE/TEST OPEN; KX11CPU/GC/frame pacing/coldstart/resize OPEN |
| DIAG-001…004/007/008/009; ANCS-006 | Reason telemetry, bounded lifecycle/causal volume, critical transitions/reserve, clear/rotation/export/loss, real logger+secret rejection | SOURCE/TEST OPEN; whole-drive retention не обещается без измерения |
| NATRO-031; MUSIC-WAVE-DIAG/MUSIC-WIFI-BOOT | Harmless origin survives real logger, duration meanings сохраняются, auth/DNS/Music policies прежние | SOURCE/TEST OPEN; внешние DNS/audio causes FIELD OPEN |
| ANCS-001…007/012…015, NOTIF; GATE-061/096; UPDATE-CENTER-349 | Sole owner/drain/peer/retry/direct installer прежние, регрессии по затронутым путям | Новое transport исправление не запланировано без causal proof; physical update/notification/BT OPEN |
| REL-001…011/013…017, BASE-001/004/006; GATE-003/004 | Exact source/fullCI/recount/actual signed pair/publication/readback, previous380 отдельно от packagingbaseline | SOURCE/TEST/APK/PUBLISH381 OPEN |
| Backup contract / REL-002 |79source versions335…413→414/same/reject/schema/default type/unknown/no mutation; changed owner review до fingerprint | SOURCE/TEST OPEN; physical restore/powerloss OPEN |
| REL-013/014/016, KNOW-002/003 | Task/source/results/limits и ledger/current/README/knowledge/index согласованы, remoteverified | Prerecord готов; последующие checkpoints/closeout OPEN |

REL-012 N/A: новый дизайн приборки не создаётся. Прежний SOURCE/TEST/APK/PUBLISH380
PASS и отрицательный FIELD380 сохраняются. Ни source replay, ни full CI не
подменяют физическую приёмку; точная причина всех69,434с log gaps не объявлена.
Новые findings/negative results записываются исполнителями до общего freeze.
Scoped/repeated counts не складываются с fullCI; production/version/tooling
владельцы отдельные, root выполняет публикацию и remote verification.
