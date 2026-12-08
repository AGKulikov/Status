# Natro / Navigator 3.7.7 — исправление первичного proof карточки

08.12.2026. SOURCE опубликован в `release/natro-3.7.7` и проверен с remote:
`7adf411583b4d0a9244364d88d84e0ac46ca33f3`, tree `624969380da021be16a335a50dde03d86cc8850f`.
Focused TEST/correctness/whole-observer review и полный LOCAL Python542 PASS.
Полный exact-source [CI48010991850/run1](https://github.com/AGKulikov/Status/actions/runs/48010991850) SUCCESS;
orchestrator `78d8856318624ff5d89b3e0de1dbc72b29ce3e0e`.
[Независимый пересчёт](independent-ci-test-recount.json):2854 Android/535 XML и
542 Python,0failures/errors/skips; testcase identities уникальны, XML двух копий
byte-identical. [Архивы/provenance](ci-artifact-verification.json) PASS.
SOURCE/TEST/APK/PUBLISH PASS.

Последующий [FIELD377 от08.12](../../diagnostics/FIELD_3_7_7_2026_12_08_RU.md)
сохраняет отрицательную приёмку карточки: USER видит пропадания при видимой
штатной подсказке,13diagnostic unavailable. ANCS восстановился без reboot,
но с задержкой/двумя133; direct outgoing377 update ещё не испытан. Это дополнение
к аппаратным ограничениям, без изменения runtime, APK и прежних TEST/PUBLISH.
[Stable/latest3.7.7](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.7)
опубликован08.12.2026 в10:51:15МСК, release473392342/tag natro-v3.7.7,14assets.
[Publisher48013766613](https://github.com/AGKulikov/Status/actions/runs/48013766613)
SUCCESS, commit `6b4aab5486dab0f6eba5677c1f86f08a78891fcf`.
[14assets/13SUMS](publication-verification.json), [workflow readback](public-channel-verification.json),
[независимый anonymous APK/updater51/23 replay](independent-public-channel-verification.json)
и [полный public source inventory](source-publication-verification.json) PASS.
Предыдущий [3.7.6](../3.7.6/README_RU.md) сохранён как история.

[Prerecord и реализация](../../tasks/2026-12-08-card-377.md) сохранены;
[closeout](../../tasks/2026-12-08-release-closeout-377.md) отдельно учитывает
SOURCE/TEST/APK/PUBLISH/FIELD. Docs-only изменения после runtime не меняют APK.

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

В SOURCE377 отсечка по числу кандидатов заменена ограниченной работой с witness:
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
прошли portable actual-production/new-test-body replay. Новый Android case
`restores376AndOlderDefaultsOn377WithoutMutatingRejectedSnapshots` прошёл полный CI.

Exact source freeze/publication, полный CI и независимый пересчёт выполнены.
[Фактические signed APK](independent-apk-verification.json) проверены независимо:
stable one signer/API28/v2/v3/zipalign16KiB, install-over376 metadata и actual
native/command pair checks PASS. Publisher SUCCESS; [actual source inventory](source-publication-verification.json)
PASS: anonymous archive5197files/121179920blob bytes/47executable modes совпал
с frozen source. [All-assets verification](publication-verification.json) и workflow APK/updater
readback PASS; [Независимый повтор](independent-public-channel-verification.json) также PASS:
обеAPK скачаны целиком, SHA/size/package/exactAPI28/v2/v3/один stable cert совпали. Packaging baseline358 отделён
от предыдущей выданной376. Runtime SHA, CI и signed APK hashes подтверждены.

| Проверенный APK | Bytes | SHA-256 |
|---|---:|---|
| Natro-3.7.7-signed.apk |30673650|`09f4e5ebbaed9468b585f1b4a03104080927fd6b29bfab78da38d71478ec9464`|
| Navigator-30.3.0-Natro-3.7.7-signed.apk |156468842|`0bdfeb1400f7b56242dcd6c8f72698084e9cc864343eb69604aacb4306aa0282`|

[Сводка](verification-summary.json), [Natro report](release-report.json),
[Navigator report](navigator-release-report.json) и [actual pair](map-protected-pair-verification.json)
сохраняют проверки.11DEX pair checks PASS; signed payload совпадает с CI.
Manifest версии/checks не доказывает физическую установку на KX11.
[Updater manifests](natro-update.json) и [Navigator](navigator-update.json)
опубликованы; workflow и independent readback подтвердили выбор377 среди
51Natro/23Navigator допустимых manifest.

[Матрица приёмки](acceptance-summary.md) сохраняет открытые критерии.
Direct updater376, ANCS lifecycle/accepted waits/peer/lease и bridge teardown376
не изменяются этим matcher scope. Native133, причина прежнего NavigatorANR,
физическая непрерывность HUD/приборки, CPU/cold-start и restore/powerloss
не закрываются synthetic tests или новой сборкой.
