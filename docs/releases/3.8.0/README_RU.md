# Natro / Navigator 3.8.0 — кандидат после FIELD3.7.9

09.12.2026. **SOURCE scopes заморожены, локальные проверки и scoped review пройдены;
публикация общего exact-source commit/tree, полный TEST/CI, APK и PUBLISH ещё OPEN. FIELD OPEN.** Последний опубликованный комплект —
[3.7.9](../3.7.9/README_RU.md); новый номер в исходниках не означает выпущенный APK.

[Общий состав](../../tasks/2026-12-09-improvements-380.md) ·
[Матрица приёмки](acceptance-summary.md) ·
[Исходный FIELD379](../../diagnostics/FIELD_3_7_9_2026_12_09_RU.md).

| Приложение | Планируемая версия | versionCode |
|---|---|---:|
| Natro |3.8.0|208021413|
| Navigator |30.3.0 Natro3.8.0|739564657|
| Music / Helper |8 /71,без нового выпуска|прежние|

Ветка `release/natro-3.8.0` от `2e3fa29e38924bcfab434135d87958f9be10fa51`.
Prerecord опубликован и remote-проверен:
`686c2db4d0f6ab85130d6f85ed08364a29c02934`, tree
`5c8357eab1bdebd4a4d611b28744bd5fa6a1d58d`.
Это документационный checkpoint перед реализацией, не runtime source freeze.

## Состав и текущие границы

**Карточка.** [Причинный разбор](../../tasks/2026-12-09-card-380.md)
воспроизвёл на379 отказ первого binding, когда native nextRoadName и его текстура
изменились между asynchronous GPU request и callback. Исправление даёт callback возможность заново
проверить текущую road-only generation по свежим пикселям, сохраняя старые образцы
конкурентами и отдельный non-road fence. [Независимая матрица](card-independent/README.md):
baseline15PASS/3expectedRED → final18/18PASS; это не доказанная причина всех
полевых задержек. Авторский final scoped набор84/84PASS сохранён
[отдельно](card-callback/final-scoped-tests.txt), не складывается с18или fullCI.
18-я проверка сначала выявила non-road ABA при historical
reacquisition; кандидат исправлен и перепроверен, [промежуточный отказ](card-independent/review-blocker-nonroad-history.json)
сохранён. Старые17case receipts — история, не итоговый snapshot. Диагностика теперь различает actual native accent/размер, proof kind/action и
identity относительно primary, required payload mask и конкретный prebinding
refusal; сырые дороги/координаты/payload не записываются.
Проверенный SECONDARY75% уже включён в исходный bitmap; выдуманное исправление
«не учитывался любой маленький знак» не вводится. Route/identity/source/freshness,
non-road/ABA/конкуренты, native timing и ограниченный budget остаются обязательными.

**ANCS.** [Наблюдаемость warm recovery](../../tasks/2026-12-09-ancs-380.md):
SOURCE разделяет возраст первого owner attempt и текущего reassert, считает
10фиксированных групп фаз текущей epoch и сохраняет первые DELIVERY_READY/
MIRROR_SUBMITTED в прежнем64milestone резерве. Ограниченная RAM outcome summary
отдельно описывает поздние события после startup trace; clear очищает её без
нового бюджета. [Local checks](ancs/scoped-verification.json):50Python+32JUnit
PASS в разных наборах; retention baselineRED→GREEN, invocation/fixture failures
сохранены как история. В379133 после двух reasserts уже
вызывал retirement без лишних8с; новая доказанная ошибка reducer пока не
установлена. Устранение133 или warm56с не обещается диагностической доработкой.
Один GATT, fresh-attempt8с, proven teardown/drain, peer и штатный Bluetooth прежние.

**Sprut/Music.** [Состав](../../tasks/2026-12-09-network-380.md):
SOURCE реализует generation/configuration→firstONLINE через все попытки,
до12переходов причин DNS recovery на RPC owner и происхождение последнего
native queue state: monotonic receipt age, relation к последнему PID, same-clock
ambiguity и запрет считать applied queue текущим playback. [Local checks](network-startup/local-verification.json):
16JUnit+1production-capture replay PASS в разных наборах; actual ZIP export case
добавлен, но ожидает full Android CI. DNS/retry/auth/native Music8
сохраняются; старая applied OFFLINE не выдаётся за текущий режим воспроизведения.
Нет новых сетевых probes, PLAY/команд устройствам ради диагностики.

**Версия и backup.** Подготовлены номера413/657 и explicit restore335…412→413,
без новых defaults/schema/keys/roots/adapters. [Portable migration](migration-verification.json)
имеет baselineRED/currentGREEN для точного нового Android test body:78source
versions, same413 без создания XML, reject334/414/schema mismatch без мутации;
historical методы неизменны. Это local TEST, полный Android CI и физический
restore отдельно OPEN. [Storage review](../../backup/2026-12-09-storage-review-380.json):
проверены3existing owners, остальные98и все policies прежние, inventory101PASS.
Inventory unit6 и actual archive/interruption core1PASS без skips; первоначальный
пропуск последнего из-за отсутствующего JSON_JAR сохранён, затем выполнен реальный
повтор. Статический inventory не закрывает физический restore.

Прямой download→verify→Android installer, стабильные signer/package/данные,
Music8/Helper71, настройки и живой map policy NAV-019 сохраняются.

## Доказательства до полного freeze

- [CARD prerecord/causal baseline и diagnostic dictionary](../../tasks/2026-12-09-card-380.md),
  [independent18case review](card-independent/README.md),
  [final source hashes/18GREEN](card-independent/candidate-18-green.json),
  [author integration/diagnostic tests](card-callback/README.md).
- [ANCS scope и ограничения](../../tasks/2026-12-09-ancs-380.md),
  [source hashes/local checks](ancs/scoped-verification.json).
- [Network/Music scope](../../tasks/2026-12-09-network-380.md),
  [source hashes/local checks](network-startup/local-verification.json).
- [Migration result](migration-verification.json), [portable runner](replay_migration.py),
  [storage review](../../backup/2026-12-09-storage-review-380.json).
- [Release tooling review](release-orchestration-review.json),
  [normalized orchestration comparison](orchestration-normalized-comparison.json).

Release tooling local checks:33candidate tests, validpair/29reject/6summary-reject
и10public-source-helper tests PASS в своих наборах. Первый отказ устаревшего
future-version fixture сохранён в review; изменение только negative input
на3.8.1 не является runtime fix.16templates различаются после нормализации
только выпускными identity; Python/YAML/modes проверены.

Частичные результаты не заменяют fullCI и не суммируются с его счётчиками.
Exact source/tree, CI receipts, actual signed pair/native/API28/DEX checks,
публикация и public updater/source readback будут добавлены по факту.

## FIELD остаётся отдельным

В379 остаются задержки основной карточки; все33unavailable-интервала нельзя
назвать33дефектами, часть пересекает route reset. Точная причина28,266с,
compact far/near mapping, изменения значения nextRoadName, физическая непрерывность
HUD/приборки/карты, CPU/GC/frame pacing, native133, update без reboot/новое
уведомление/штатный Bluetooth, стабильность DNS/online и полный restore/powerloss
остаются OPEN. Software replay не заменяет соответствующую проверку на KX11.
