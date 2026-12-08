# Natro / Navigator 3.7.7 — исправление первичного proof карточки

08.12.2026. Кандидат в `release/natro-3.7.7` от опубликованного docs376
`fd2be23bd6ebc1c08b542c2157f5a785092a6a91`. SOURCE реализован локально; focused TEST/correctness/whole-observer review
и полный LOCAL Python542 PASS. Remote CI/APK/PUBLISH OPEN. Exact runtime commit/tree и полный CI ещё не зафиксированы.
Последний подтверждённый stable/latest — [3.7.6](../3.7.6/README_RU.md).
[Prerecord и чтение требований](../../tasks/2026-12-08-card-377.md) записаны
до production edits. Ниже описан реализованный локальный состав, не готовность APK.

| Компонент | Версия кандидата | Область |
|---|---|---|
| Natro |3.7.7 /208021410|Совместимая пара; release identity и restore compatibility|
| Navigator |30.3.0 Natro3.7.7 /739564654|Bounded matcher и передача неопределённого результата через observer|
| Music / Helper / HUD Speed Bridge |8 /71 / прежний|Production вне состава изменений|

## Исправляемый дефект

[В точном matcher375/376 доказан false-negative](../../diagnostics/card-proof-research-2026-12-08/README_RU.md):
полное строгое совпадение существовало на пятом месте ranking, но алгоритм
проверял только первые четыре кандидата. Валидное изображение не доходило до
полной проверки. Контрпример синтетический; его связь с полевым ожиданием
около25с не установлена. Прежние FIELD-отказы карточки остаются открытыми.

В локальном377 отсечка по числу кандидатов заменена ограниченной работой с witness:
не прошедший strict check блок используется для проверки остальных вариантов
при неизменном полном pixel/opacity predicate. Бюджет строгих посещений и witness
ограничен4A на один matcher call, где A=(w−1)(h−1). Ranking, sorting, множество
sweeps/motion hypotheses/texture×turn trials дополнительно ограничиваются общим
capture budget/deadline;4A не означает стоимость всего observer.

MATCH требует полного доказательства. MISMATCH допустим только после проверки
всех разрешённых вариантов; исчерпание budget и неполный поиск дают UNKNOWN.
Он проходит весь путь до выбора source: не считается pixel_mismatch,
не участвует в двух подтверждённых отсутствиях и не доказывает uniqueness
рядом с совпадением другого source/turn. UNKNOWN не продлевает свежесть старой
стрелки. Route/epoch/owner/association/identity, invalid/stale cleanup,
оригинальные графика/команды и постоянная основная карточка сохраняются.
Показ живой карты не зависит от этого proof и остаётся по NAV-019.

## Проверки и совместимость

[Локальный протокол](local-verification.md): matcher10methods и observer9methods
PASS, production RED→GREEN сохранён; независимый correctness review и1200oracle
cases PASS. UNKNOWN/uniqueness/absence, late route/owner/capture cancellation
проверены в synthetic production-path fixtures. Полный LOCAL Python542tests/
168,079с,0failures/errors/skips PASS; это не remote CI и не сумма focused cases.
[Whole-observer benchmark](performance/REVIEW.md):21cases×30,630/630fresh у
baseline/final,0retained-only. Общий cap48×MAX_PIXELS25,165,824 выбран после
starvation меньших вариантов; largest cold case потребовал22,302,851units.
Номинальный worker CPU0,237→0,273мс, dual64 sequence из двух capture27,772→35,405мс,
largest cold244,945→195,743мс: результаты смешанные, общего ускорения не заявлено.
900мс deadline cooperative и отдельно проверен; native/raster вызов прерывается
только после возврата. Quality/FPS/resolution/source frequency не снижались.

Release/defaults: реализован ceiling409→410 для явного восстановления335…409→410,
same410 без создания отсутствующего XML и отказ334/411/schema без мутации.
Прежние tests, keys/defaults/schema и policies сохранены.
[Независимый storage review](../../backup/2026-12-08-storage-review-377.json):
1owner reviewed/100unchanged, inventory101/6tests PASS.75source versions
прошли portable actual-production/new-test-body replay; полный Android CI открыт.

Перед выпуском нужны exact source freeze/publication, полный CI и независимый
пересчёт, фактические signed APK/stable one signer/API28/v2/v3/zipalign,
install-over376 metadata и actual native/command pair checks, затем publisher
и публичное скачивание обоих APK/updater/source. Packaging baseline358 отделён
от предыдущей выданной376. Runtime SHA, CI run ID и APK hashes сейчас отсутствуют.

[Матрица приёмки](acceptance-summary.md) сохраняет открытые критерии.
Direct updater376, ANCS lifecycle/accepted waits/peer/lease и bridge teardown376
не изменяются этим matcher scope. Native133, причина прежнего NavigatorANR,
физическая непрерывность HUD/приборки, CPU/cold-start и restore/powerloss
не закрываются synthetic tests или новой сборкой.
