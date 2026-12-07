# Natro / Navigator 3.7.4 — протокол выпуска

07.12.2026, 09:41:06 МСК: SOURCE / TEST / APK / PUBLISH PASS; FIELD OPEN.
Опубликованы Natro 3.7.4 / 208021407 и Navigator 30.3.0 Natro 3.7.4 / 739564651.
[Скачать пару](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.4) ·
[Предыдущий выпуск 3.7.3](../3.7.3/README_RU.md).
Music 8, Helper 71 и HUD Speed Bridge не меняются. Пара Natro/Navigator обязательна.

[Общий состав](../../tasks/2026-12-07-improvements-374.md) ·
[Подготовка и критерии](../../tasks/2026-12-07-release-374.md) ·
[Natro](release-notes.md) · [Navigator](navigator-release-notes.md) ·
[Матрица критериев](acceptance-summary.md) · [История CI](ci-attempts.json).

## Проверенные исходники и история тестов

Final source `bb0e35382c3ca50f98174095c0b980aa173036db`, tree
`cec4d6a2a56efe34ebf20821d6566acb8046bdee` опубликован в рабочей ветке.
Production реализован в `3e94b5bc8a02d996a6a024547371b057bc5a5222`;
последующий commit исправляет только изоляцию FileProvider fixture.
Независимые ANCS/card reviews PASS, полный локальный Python — 502 PASS.

Первый [CI47761905377](https://github.com/AGKulikov/Status/actions/runs/47761905377)
завершился отказом: 2865 Android tests / 1 failure / 0 errors / 0 skipped,
539 XML. Между Robolectric tests сохранялся FileProvider PathStrategy со старым
временным cacheDir. Исправлена изоляция его статического cache до/после теста;
production manifest, URI mapping и assertions не менялись. Python-stage этого
CI не выполнялся; 502 PASS относится к отдельному локальному прогону.

Повторный [CI47762843695](https://github.com/AGKulikov/Status/actions/runs/47762843695)
SUCCESS на exact final source. Независимый пересчёт 539 XML подтвердил
2865 Android tests; отдельный Python report подтвердил 502 tests. В обоих
наборах 0 failures/errors/skips. Все три ZIP сверены
с metadata digests; unsigned payload/source и 11 actual DEX pair checks PASS.
[Независимый CI review](independent-ci-artifact-review.json). Orchestrator
`af63bb47004ecdd770bf297d90171a9fa4ff06d2`, tree
`65eb26d8276c7af9f7e23c9f5092eef0a5569cbf`. Успешный повтор не стирает
первый отказ. SOURCE/TEST/APK/PUBLISH PASS; FIELD остаётся OPEN.

## Реализация и границы

[ANCS](../../tasks/2026-12-07-ancs-374.md) и
[независимый review](../../tasks/2026-12-07-ancs-review-374.md): process-only
admission pause, остановка controllers и exact GATT drain reservation перед
собственным installer. Подготовка ограничена 10 с, drain 2 с; подтверждение
результата установки отделено от onResume/configuration/таймера. Отмена,
ошибка запуска, rebind той же session и поздние callbacks проверены replay.
Native release и причина 133 этим не измерены. Первый переход из 3.7.3 и
внешний installer не получают новый preflight. При отсутствии OEM result
сохраняется reservation; FIELD не закрыт. Поддерживается production Route A,
активный enrollment и экспериментальный Route B не выдаются за остановленные.

[Карточка](../../tasks/2026-12-07-card-374.md) и
[независимый review](../../tasks/2026-12-07-card-review-374.md): ограниченная
история native текстур до первого точного pixel proof и сохранение проверенной
геометрии при смене ревизий. История не продлевает source TTL и не является
proof. Основная карточка остаётся и получает текущие метры от источника на
главном Навигаторе независимо от появления самого поворота на HUD/приборке.
Дополнительная табличка у поворота не является причиной скрытия основной;
проверки свежести и принадлежности данных текущему манёвру сохраняются.
Изменение декодированной структуры источника требует новой привязки; одинаковые
повторные setters не мешают обновлению метров. Полностью одинаковая структура
при неизвестном порядке native reuse не даёт Java API дополнительной identity;
полная аппаратная гарантия не заявляется.

[Ревизия размещения и health](../../tasks/2026-12-07-health-layout-374.md)
не выявила дополнительного воспроизводимого дефекта. Неизвестные причины
холодного native startup и медленного асинхронного IO не объявляются устранёнными.
Новых настроек/roots/schema нет; backup ceiling 406→407 сохраняет прежние данные.
Общий CI, независимый APK review и публичная проверка выпуска PASS.
Focused результаты не прибавляются к CI.

## Проверка подписанных APK

[Независимый APK review](independent-apk-verification.json) подтвердил обе
подписанные программы: exact API 28, v2/v3, один прежний сертификат, zipalign
16 KiB, package/version, прежние labels/SDK/permissions и install-over metadata.
Содержимое 1519/17227 entries совпадает с CI payload. По отношению к 3.7.3
у Navigator изменены только AndroidManifest.xml и classes19.dex; native startup
обвязка не менялась. [11 DEX pair checks](map-protected-pair-verification.json)
подтвердили capability bit 17/message 23 и путь protected areas.
[ANCS DEX review](independent-ancs-apk-review.json): 7 классов и 18 проверок
реального installer/controller/gate пути PASS; bridge не экспортирован,
permissions прежние, embedded source соответствует bb0e3538.
[Card DEX review](independent-card-apk-review.json): 13 actual classes19 gates,
32 native API declarations и 19 method body hashes. Подтверждены история,
семантическое поколение, fresh source и независимость от HUD visibility;
отдельный negative control отклоняет предыдущий 3.7.3. Исправленный CFG scanner
не менял APK; его первоначальная ошибка сохранена в отчёте.

| APK | Байт | SHA-256 |
|---|---:|---|
| Natro-3.7.4-signed.apk | 30681842 | `ae059da8338b2865790730d430ea5455c8428acaaeea7236f8938c9ff0ce69bb` |
| Navigator-30.3.0-Natro-3.7.4-signed.apk | 156464746 | `55760690d848c6e3f89f0242b1b6d42792e6188e1f7d1de7c5ad1195e2c131f6` |

Stable certificate SHA-256:
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
Подпись и install-over metadata не означают физическую установку на KX11.

## Публикация и публичный канал

[Publisher47765412885](https://github.com/AGKulikov/Status/actions/runs/47765412885)
SUCCESS, run 1. Publisher commit `d38d3b5e17044ec1fd3b34ce636182b7f3b714e7`,
tree `f4ef120e56babcc72342d094c21ce1115ec70818`; runtime остаётся bb0e3538.
Key-free handoff и byte-exact reconstruction проверены. Выпуск 471901498,
tag `natro-v3.7.4` указывает точно на runtime; draft=false, prerelease=false.
Опубликован в 06:41:06 UTC / 09:41:06 МСК; latest подтверждён.

[Независимый review publisher artifacts](independent-publisher-artifact-review.json)
проверил digests обоих ZIP, 14 assets и 13 записей SHA256SUMS, совпадение metadata
публичного release с байтами artifacts и 10 файлов с локально проверенным signed
комплектом. [Анонимный public readback](public-channel-verification.json) в
09:41:20 МСК заново скачал оба APK и проверил updater: 48/20 допустимых manifests,
новые версии выбраны, package/version/hash/size/certificate/API28/v2/v3 PASS.
[Второй независимый анонимный readback](independent-public-channel-verification.json)
в 09:45:17 МСК повторил выбор updater и проверку actual APK, hashes совпали.
[Независимый public source inventory](independent-public-source-inventory.json)
сверил 5028 файлов и executable/symlink modes анонимно скачанного source archive
с exact runtime tree; лишних и пропущенных файлов нет.

[Provenance](provenance.json), [общий APK summary](verification-summary.json),
[Natro APK report](release-report.json), [Navigator APK report](navigator-release-report.json),
[Natro signature](signature-verification.txt), [Navigator signature](navigator-signature-verification.txt).
Публичный asset `README_RU.md` содержит [release notes](release-notes.md);
этот протокол и последующие docs commits расширяют доказательства, не меняя APK.

Предыдущая подписанная пара 3.7.3 закреплена отдельно от packaging baseline
Navigator 3.5.8 в `tools/release374/inputs.json`. Ключ и пароль в Git не входят.
Физическая установка поверх, полный backup/restore, ANCS без reboot,
синхронные карточки основного Navigator/HUD/приборки и длительная стабильность
требуют отдельной проверки на KX11; автоматические проверки её не заменяют.

## Последующий FIELD 07.12.2026

[Новые журналы](../../diagnostics/FIELD_3_7_4_2026_12_07_RU.md) не закрывают
непрерывность карточки: после route reset сохраняется длительное ожидание первого
валидного native source. После binding maincard передаётся раньше готовности
HUD map card; короткий hidden snapshot есть, но sampled 2 с не измеряют его
длительность. ANCS после установки сам достиг доставки за 57,655 с от первого
нового процесса (50,637 с от второго), два cold boot — за 12,161/10,616 с от
процесса. Первый переход из 3.7.3 не проверяет новый preinstall handoff; причина
133 и длительная стабильность остаются OPEN. Это FIELD-результат без нового APK;
SOURCE/TEST/APK/PUBLISH и bytes/source/tag опубликованной пары не меняются.
