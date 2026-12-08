# Локальные проверки кандидата3.7.7

08.12.2026. SOURCE реализован локально; focused TEST и независимый correctness
review, bounded whole-observer executor gate и полный локальный Python PASS.
Exact-source remote CI/APK/PUBLISH OPEN. База
`fd2be23bd6ebc1c08b542c2157f5a785092a6a91`, runtime376
`d272dc9c8a6b6e413d3125cd5004774182ee44c6`; runtime377 ещё не frozen.
[Prerecord](../../tasks/2026-12-08-card-377.md) сохраняет критерии до реализации.

| Проверка | Фактический результат и границы |
|---|---|
| Matcher RED→GREEN | [Owner receipt](matcher-local-verification.json): прежний production отвергал точный rank5 native render, expected FAIL сохранён. Теперь10Python methods PASS (1прежний+9новых);225phase×shift positives и200oracle comparisons (103positive/97negative/0unknown), wrong proof/budget excess не найдено |
| Independent matcher | [Review](independent-matcher-correctness-review.json):10methods повторно PASS; отдельные1200oracle cases:622MATCH/548MISMATCH/30UNKNOWN,0false proofs/0budget excess. UNKNOWN допустим при ограничении работы; positive/negative claims остаются строгими |
| Observer | [Owner receipt](observer-verification.json):9methods/12,958с,0failures/errors/skips;15новых scenarios. Actual baseline rank5 observer RED сохранён. UNKNOWN другого source/position/action/tile препятствует unique proof; unknown не считается absence и не обновляет timestamp; route/deadline cancellation проверены |
| Independent correctness | [Review](independent-card-correctness-review.json) PASS на точных final hashes. Найденный edge same-source/same-position/different-action закрыт дополнительной action equality и regression. Observer evidence просмотрено независимо; новый полный повтор выполняется в root Python, не приписан этому review |
| Release preparation | [Receipt](engineering-preparation.json):31packaging/version tests PASS; valid summary и29bad-evidence/6bad-summary scenarios PASS. [Structure](structural-verification.json):2YAML/11bash blocks и26historical mappings сохранены; эти counts не складываются с method counts |
| Backup migration | [Portable replay](migration-verification.json): expected baselineFAIL→actual production/new Android test-body PASS для75source versions335…409, same410, reject334/411/schema/no mutation. Прежние Android test bytes/defaults сохранены; full Android CI этого case OPEN |
| Storage review | [Review](../../backup/2026-12-08-storage-review-377.json):1reviewed owner/100unchanged,101inventory owners/6tests PASS; targeted backup-core1test/2,633с PASS. Physical restore/powerloss OPEN |
| Full observer performance | [Report/reproducer](performance/REVIEW.md):21cases×30,630/630fresh у baseline и final,0retained-only. Final48×MAX_PIXELS=25,165,824 выбран после deterministic starvation меньших caps; cooperative900мс deadline отдельно проверен. Mixed CPU timings, KX11 CPU OPEN |
| Полный локальный Python / remote CI | [Full LOCAL Python](local-python-result.json):542tests/168,079с,0failures/errors/skips PASS; +9matcher/+4observer/+1packaging к528, без удаления tests. Remote CI run ID и runtime377 commit/tree ещё OPEN |

## Полный observer: границы измерения

[Точный source/fixture report](performance/REVIEW.md), [recipe](performance/README.md)
и [manifest](performance/MANIFEST.json) сохраняют весь21-case corpus, исходники
benchmark/real-deadline probe и ограниченные варианты8×/12×cap. Базовые fixtures
берутся из опубликованного Git; compiled classes и их дубликаты не сохранены.
Каждый case: отдельный JVM,15warmup/30measured sequences, serial runs.
630/630fresh у обеих версий,0retained-only; largest cold9texture case требует
22,302,851units при общем cap25,165,824. Это проверенный corpus, не обещание
полноты любого допустимого texture/motion сочетания. Остаток должен дать UNKNOWN.

| Сценарий | Worker CPU ms baseline→377 | Граница |
|---|---:|---|
| nominal2 |0,237→0,273|Одна observation sequence|
| moving5 |1,363→1,529|Негативные sweep trials тоже оплачиваются|
| twosegment64 |27,772→35,405|Два capture в sequence; work count относится ко второму|
| coldlarge8history |244,945→195,743|Большой synthetic stress case, не типичная поездка|

Это смешанные результаты, а не общее ускорение или отсутствие накладных расходов.
Крупнейший cold case выделяет около31,08MB и в baseline, и в377; часть sweep
allocation уменьшилась, часть маленьких случаев имеет небольшой рост.
HotSpot worker counters и controlled fixture clock не равны Android UI latency.
В отдельном monotonic-clock probe worker выходит после raster-call blocking:
955мс elapsed,3,737мс release→recycle, work до/после12,432, proof не опубликован.
Deadline cooperative: выполняющийся native/raster вызов не прерывается принудительно;
жёсткая preemption ровно900мс и KX11 frame pacing не заявляются.

[Packaged independent oracle](independent-oracle/README.md) повторно исполнен
из сохранённого recipe: [replay receipt](independent-oracle-packaged-replay.json),
1200cases с теми же622/548/30,0wrong proof/budget excess. Это повтор проверки
воспроизводимости, не1200новых CI tests. Final benchmark повторно не нагружался
при проверке package: exact10payload hashes сверены с измеренным manifest.

## Точные source/test hashes

| Файл | SHA-256 |
|---|---|
| StockTurnPixelMatcher.java |`c165b69fcc76d7bfb8e3c9a23e87297b7578eb8a0b129a36687e174c211f5aad`|
| PrimaryTurnObserver.java |`cbbaa1c0baf6a711059ecfa8a3a5f1f97d1d8419779ff589b75052ad9d07fc15`|
| test_stock_turn_pixel_matcher_budget.py |`310c1c95d391e67ec482671bc8ae8fb8fa23a13be85ea98e5aea300c975dc28c`|
| test_primary_turn_observer.py |`58a50e93c71f5bb94010dd2ef9125dd9e967c40eceb9f2d54e32b39b239b9da5`|
| BackupDefaultsMigration.java |`b0e853aab82889f6e7f3ec55e4be981d8655f804a627646d243777aed291f207`|
| BackupDefaultsMigrationTest.java |`43eda93b2fccdb1fc0f28f85cfa9fa7faf9070795cf8387ad725d82b668b6715`|

## Ограничения и сохранённые промежуточные результаты

У matcher отдельно воспроизведён local4A UNKNOWN на late-corruption fixture
с не менее100surviving candidates при неограниченном общем budget. Это отличает
исчерпание строгого matcher budget от общего capture budget. Ranking≤10125,
selection/pruning bookkeeping≤101250 и strict+witness≤4A отдельно учитываются
общим WorkBudget; units не являются равными единицами CPU-времени.

Observer сохраняет два промежуточных результата: compile error в новом fixture
из-за повторного local variable исправлен без production изменения; provisional
8×MAX_PIXELS starvation выявил сохранение старого proof вместо нового sample.
Меньшие capture caps не объявляются принятыми. Final source содержит48×MAX_PIXELS
и exact same action в исключении UNKNOWN для той же доказанной identity.
Завершённый prepare/null сохраняет прежнее исключение неидентифицируемой текстуры;
незавершённый prepare не кэшируется и остаётся UNKNOWN.

Исторический research376 и новый production377 учитываются раздельно.
Focused/повторные/internal scenario counts не добавляются к полному Python/Android
CI. Новый Android migration case, физические пиксели/CPU KX11, update без reboot,
restore/powerloss и причинность25с FIELD gap остаются отдельными gates.

В JSON с исходными временными абсолютными путями удалён только workspace prefix;
`original_report_sha256` сохраняет хеш исходного receipt. Сами source/test hashes,
результаты и ограничения не изменены. Reports не содержат исходных пользовательских
пикселей, дорожных текстов, географии или уведомлений.
