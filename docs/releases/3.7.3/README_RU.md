# Natro / Navigator 3.7.3 — проверка выпуска

06.12.2026: **SOURCE / TEST / APK / PUBLISH PASS; FIELD OPEN**.
Пара: Natro3.7.3/code208021406 и Navigator30.3.0 Natro3.7.3/code739564650.
Music8, Helper71 и HUD Speed Bridge без изменений. Обновляются обе программы.
[Выпуск3.7.3](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.3)
опубликован06.12.2026 в21:01МСК; предыдущая[3.7.2](../3.7.2/README_RU.md) сохранена.

Public runtime `57d9b57c3e939b7bd46e00c0e3ee10e4aba64457`, tree
`57311630e7051f0a77f8e8160290de0ce18cd765`, ветка `release/natro-3.7.3`.
[Scope/checkpoint](../../tasks/2026-12-06-source-recovery-373.md) ·
[Матрица](acceptance-summary.md) · [Provenance](provenance.json) ·
[Изменения Natro](release-notes.md) · [Изменения Navigator](navigator-release-notes.md).

## Исправления и границы

Pending owner больше не затеняет допустимый already-bound exact-current свежий
источник при соблюдении primary-visible guards. Sticky-invalid после ошибки
decode исправлен отдельной валидностью maneuver+aux/lanes/signs/following:
успех заменяет только соответствующее поле, onChanged не обновляет данные.
Добавлена bounded хронология setter/reset/owner/command age.

Для воспроизведённого projection/GPU-frame mismatch допускается ограниченный
geometry-only контекст предыдущего завершённого capture: до900мс и24px, с
точными пикселями нового capture и проверкой всех конкурирующих turns. Proof
TTL1500мс, два подтверждённых отсутствия, owner/epoch/reset/passed guards прежние.
Не утверждается, что все FIELD исчезновения были вызваны этим механизмом.

Composition diagnostics различают generation/revision/clip/маску/причину отказа,
ограничивают count/hash/первые4rects и частоту, не передают GPS/raw images.
Report после commit не восстанавливает старую маску при reentrant teardown;
ошибка диагностики не отменяет действительное состояние. Source-level порядок
слоёв и app draw/collector/publisher проверен; полной source inventory нет.

Приборка отдельно считает standalone/composite layouts. Пустое прозрачное место
под иконку не блокирует карту: защищены фактически нарисованный фон и aspect-fit
bitmap. Live NAV_MANEUVER_ARROW не использует semantic/недопустимый legacy fallback;
предпросмотр редактора и отдельный LANES сохранены. Metrics и пользовательская
компоновка не меняются. Основная карточка постоянна при валидных данных и включённом
элементе; turn card дополнительна. MAP-040, fixed points и original resources прежние.

Phone journal ожидает initialize перед выполнением ранней очереди; сохранены
bounded async IO и error operation/class/elapsed без message/path/payload.
Новых settings/roots/schema нет. Пользователь Helper не запускал/не открывал:
ANCS с работающим Helper не проверен, status133 не объявлен исправленным.
Backup ceiling405→406 сохраняет explicit/effective/unknown;335…405→406/same406
и reject334/407/schema mismatch без мутации проверены70migration tests.

## Точный CI и сохранённая история проверок

[CI47681056169, attempt1](https://github.com/AGKulikov/Status/actions/runs/47681056169)
SUCCESS на указанном public source. Orchestrator
`f230e920c569f28caaaf94781912b2098c76acce`, tree
`4af3ea1c06b78155e72671c70f1ab23ede631d8f`.
[Artifact review](independent-ci-artifact-review.json) и
[повторный независимый пересчёт](independent-ci-verification.json) подтверждают:

| Проверка | Фактический результат |
|---|---|
| Android |2840tests /534XML,0failures/errors/skips |
| Python |466tests,0failures/errors/skips |
| Actual unsigned pair |11DEX composition checks PASS |
| Явная пара |pairRequired=true; Navigator3.7.3/code739564650 |

Первая local Python-попытка на initial public2ad8fdb1/tree57425395 имела466tests/
1failure/0errors/0skips: replay fixture не объявлял compositeCommandLayout.
Fixture-only followup подключил real ManeuverCardLayoutState, сохранив assertions
и production; isolated1PASS, затем full466PASS. Android production/tests unchanged
между initial и final local trees; CI выше независимо проверил итоговое дерево.
Ранние health/composite fixture failures, baseline owner/invalid/projection/footprint/
arrow failures сохранены в checkpoint. Targeted24/35/36/88 не прибавляются к CI.

## Подписанная пара

[Независимый APK report](independent-apk-verification.json) и
[сводка](verification-summary.json) связаны с exact source/tree/CI.

| Файл | versionCode | Bytes | SHA256 |
|---|---:|---:|---|
| Natro-3.7.3-signed.apk |208021406 |30665458 |`293fc654ecdc680bbd7a5d113eff92cc407f97415c85fda4054d8ac99a05f26d` |
| Navigator-30.3.0-Natro-3.7.3-signed.apk |739564650 |156460650 |`6a7870db31a7a56ecc17cc86acbd39bda52783a1ae00e7f3e35bd5faeff92834` |

Один прежний signer, v2/v3/exactAPI28 и zipalign16KiB PASS. Cert SHA256:
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
Пакеты,88Natro/102Navigator labels, SDK/permissions и install-over metadata
сверены с372. Embedded source Natro равен57d9b57;1519/17227CI payload entries
сохранены после подписи. В Navigator относительно372 изменены только manifest
и classes19.dex.11actual signed DEX checks bit17/message23 PASS.

[Дополнительный native review](independent-native-verification.json) проверил
32API declarations, compiled build identity и тела ключевых методов actual DEX.
Первый ad-hoc harness ошибочно ожидал имя report вместо record/hash; исправлен
только review harness после чтения исходника, APK/production не менялись. Это
проверка содержимого APK, не исполнения на автомобиле. Packaging baseline358
отделён от previous signed372; прежние hashes есть в APK report.

## Публикация и FIELD

Publisher commit `4f971de4a83523392a29034d0e65b782027d6f91`, tree
`25f780126a61d2792570dc4327f08aa56f0d560a`;
[run47682372543](https://github.com/AGKulikov/Status/actions/runs/47682372543)
SUCCESS. Release471411619, tag natro-v3.7.3/source57d9b57, draft=false/prerelease=false,
опубликован06.12.2026 в21:01МСК. [Publisher anonymous readback](publisher-public-channel-verification.json)
в21:02:24МСК подтвердил фактически скачанные APK, hashes/sizes/cert/API28/v2/v3;
updater выбрал373 среди47Natro/19Navigator manifests.
[Повторный независимый anonymous download](independent-public-channel-verification.json)
в21:05:40МСК подтвердил actual APK hashes/sizes/package/version/cert/API28/v2/v3;
его targets точно совпадают с publisher receipt. PUBLISH PASS:373 — public latest.

[Public inventory](independent-public-inventory-verification.json) PASS:
14assets/13SHA256SUMS, source archive SHA256
`2a60d542cbb912d9900a6b31b6bd0ffa3d0dc0c75e61b332b1371079aeb5cdc0`,
50654233bytes, все4983file blobs/modes совпали с exact source tree.
Это проверка публичных bytes; физическая установка остаётся отдельной.

FIELD OPEN: reset без следующей полной native команды, прежние ожидания около
40/86с, синхронные pixels/метры основного Navigator/HUD/приборки, плотные развязки,
масштабы и30мин ведения/возвраты из фона. Безопасного passive full getter нет;
старые данные не удерживаются через epoch. Установка и полный backup/restore
проверяются отдельно. Новая crash/ANR или ANCS133 починка не заявляются.


## FIELD 07.12.2026

[Новые журналы](../../diagnostics/PRIMARY_CARD_FIELD_3_7_3_2026_12_07_RU.md)
подтвердили повторное исчезновение основной карточки при переходе primary→map:
full setter прекращается, скрытая fixed-команда стареет и выдаёт SOURCE_HIDDEN
до получения актуального map source. FIELD по непрерывности отрицательный;
прежние тесты и публикация выше остаются фактическими результатами выпуска.
Новых исправлений/APK этот анализ не содержит. Первоначальный пропуск ANCS
был ошибкой трактовки ассистента, а не ограничением пользователя;
[дополнительный разбор](../../diagnostics/ANCS_FIELD_3_7_3_2026_12_07_RU.md)
разделяет post-update отказ и последующие успешные сессии этого архива.
