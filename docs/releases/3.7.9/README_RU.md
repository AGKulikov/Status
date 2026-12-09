# Natro / Navigator 3.7.9 — кандидат

09.12.2026. [Состав и критерии](../../tasks/2026-12-09-improvements-379.md).
Последний опубликованный выпуск — [3.7.8](../3.7.8/README_RU.md).

| Приложение | Планируемая версия | versionCode |
|---|---|---:|
| Natro | 3.7.9 | 208021412 |
| Navigator | 30.3.0 Natro 3.7.9 | 739564656 |
| Music / Helper | 8 / 71, без нового выпуска | прежние |

В исходниках исправлена доказанная гонка основной карточки: asynchronous GPU
readback мог вернуть новую native revision, отсутствовавшую среди request-time
образцов. Callback variants теперь входят в прежний bounded capture; changed
owner/association/geometry и неизвестная revision позднего tile по-прежнему
отклоняют неполное доказательство. [Независимый replay](card-independent/README.md):
baseline15 negative PASS/2 positive RED, candidate17/17PASS. Это не доказательство,
что все физические пропадания378 имели одну причину.

[Main IPC](../../tasks/2026-12-09-nav-disconnect-379.md) переносит payload-free
broadcast на bounded worker, сохраняя немедленный RAM clear и текущий маршрут.
[Независимый review](ipc-independent/README.md) и production-chain local replay PASS.
Прежний updater, signer/package/data и backup defaults сохранены.

Scoped SOURCE review и local TEST PASS. Full exact-source CI, actual signed APK,
PUBLISH и FIELD OPEN. Native133, физическая непрерывность HUD/приборки и полный
restore не объявлены устранёнными. Новых установочных файлов этот checkpoint
не предоставляет. Actual native factory/StockTurnTextures→observer→currentCard
integration replay:2метода/4сценария GREEN (1positive/3negative), baseline
positiveRED/negativePASS; [local receipt](card-callback/local-green.txt). Полный CI
остаётся отдельным обязательным этапом.

Локальная совместимость backup: [точный replay нового Android test](replay_migration.py),
[результат RED→GREEN](migration-verification.json). 77 исходных versions335…411 → 412,
same/reject/schema/no-mutation PASS; все historical test methods неизменны.
Inventory unit6 и actual backup core1 PASS без skips. Это scoped проверки,
не полный Android CI и не аппаратное восстановление.


[Storage review](../../backup/2026-12-09-storage-review-379.json): окончательные
2owners рассмотрены, inventory101 PASS, новые ключи/roots/adapters отсутствуют.
[Release tooling](../../tasks/2026-12-09-release-tooling-379.md) прошёл scoped
SOURCE review и focused local tests; прежние release guards сохранены. Все
full CI/APK/PUBLISH/FIELD gates остаются OPEN.
