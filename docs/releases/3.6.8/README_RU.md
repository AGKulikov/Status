# Natro / Navigator 3.6.8 и Music 6 — опубликовано

**SOURCE / TEST / APK / PUBLISH — PASS; FIELD — OPEN.**
Все три приложения доступны в существующем канале обновлений.
Helper 71 и HUD Speed Bridge остаются прежними.

## Что изменено

**ANCS и имена приложений.** Уже загруженное или успешно сохранённое неизменённое
имя больше не ждёт общий monitor хранилища. Первая запись, смена имени и повтор
после ошибки сохранения сохраняют прежний обязательный путь. Чтение каталога
использует согласованный RAM snapshot, а file stat выполняется вне monitor.
Дополнительная C5-подписка теперь ждёт завершения ANCS Data Source, как уже ждали
прочие C5-операции. Очередь уведомлений, sole owner, ATT и teardown сохранены.
Это устраняет локальные источники конкуренции; исправление внешней задержки
8.366 с до DS и всех 10.833 с до popup пока не подтверждено.

**СпрутХаб.** Если во время DNS появилась готовая default network или она
изменилась, можно отозвать ещё не открытое соединение и продолжить обычное
восстановление. Учтена поздняя validation сети. Разрешён максимум один
дополнительный незавершённый системный lookup во всём процессе; старые callbacks
не получают authority. Открытые sockets и управляющие команды не повторяются.
Системные DNS/TLS, backoff и auth guard сохранены. Внешняя причина DNS 20 с
и relay rejection для slash в proof остаются неустановленными.

**Карты и синяя табличка манёвра.** Исправлена лишняя зависимость handoff от
optional MapLoaded counter. Теперь решение опирается на configured/attached
поверхность, включённый профиль и готовое изображение текущего манёвра: тот же
route/identity, свежесть, image-loaded callback и полное попадание в viewport.
Main fallback и независимая проверка HUD/приборки сохранены. SOURCE_HIDDEN
получил фиксированные причины от producer; ограничение по номеру версии не введено.

Readiness теперь сообщает точный вид доступного evidence. PixelCopy различает
полностью нулевой и слабый/редкий readback, указывает границу измерения и прямо
запрещает вывод об отсутствии карты. Пользователь подтвердил, что в последнем
3.6.7 карты были видны на обоих экранах. Причина расхождения с PixelCopy пока
не установлена. Геометрия, white-frame protection и отображение карт сохранены.
Vendor cold start проверен по исходникам; безопасный локальный bottleneck
не доказан, поэтому ускорение запуска 14–15 с не заявляется.

**Яндекс Музыка Natro 6.** Диагностика пассивно читает разрешённый native mode
результата и фиксирует QUEUE_APPLIED после успешной записи очереди native кодом.
Creation/applied evidence хранится отдельно с PID/time/age; generic, старые
и future события не затирают его. UNKNOWN сохраняется, если mode неизвестен.
Это наблюдение применения очереди, а не доказательство audible online playback.
Дополнительных PLAY/reset/restart нет; причина прежнего offline остаётся OPEN.
Для новых записей требуется комплект Natro 3.6.8 + Music 6.

Defaults переходят с представлений 335–400 на 401, сохраняя явные/эффективные
и неизвестные значения. Новых значений по умолчанию, настроек, storage roots
или форматов нет. Review трёх владельцев и inventory 101 пройдены; полный
архив/restore и устойчивость к потере питания требуют отдельной FIELD-проверки.

## Источник и проверка

Runtime source `65e3ae295b64d71b643b90bee38c237d8ae2d8f7`,
tree `342fb90c8bd5fd2e6b45b8463f4058c588b6dddb`, `release/natro-3.6.8`.
Orchestration `c3bcc3908049eaeea8e73aeedfed39c5a2b063ea`.
[CI 47347898501](https://github.com/AGKulikov/Status/actions/runs/47347898501):
**SUCCESS:2743 Android /374 Python; failures=0, errors=0, skipped=0.**
Профильные replay/JUnit, native restoration и tooling tests описаны в
[матрице приёмки](acceptance-summary.md). Они не заменяют полный Android CI
и не прибавляются к его counts. SHA/CRC трёх архивов проверены; root независимо
пересчитал525 XML suites/testcases и сверил source/tree/run. [CI](ci-verification.json),
[независимая сверка](ci-secondary-verification.json), [review](source-review.json).
Первый неуспешный прогон и исправление только test fixtures сохранены в
[истории CI](ci-attempts/47345450611.json).

## Комплект APK — PASS

| Файл | versionCode | SHA256 |
|---|---:|---|
| `Natro-3.6.8-signed.apk` | 208021401 | `f8499dde3c08e5196d784f1e540df3b0d266d48428d1aa688782f8c626376a74` |
| `Navigator-30.3.0-Natro-3.6.8-signed.apk` | 739564645 | `0ead073b18c8b8933f4eda763e21000213ff88923ee1724a59d9f19b803dc131` |
| `Yandex-Music-2026.10.2-Natro-6-signed.apk` | 24026527 | `096cae691184f40d1ac8826c9718bbbdfcfd5e39d66d3610c48da8f24c613519` |

Проверки single stable signer, API28, v2/v3, zipalign 16 KiB, exact-source/payload,
native restoration и побайтное восстановление signature-only handoff — PASS.
[Отчёт Natro](release-report.json), [Navigator](navigator-release-report.json),
[Music](music-release-report.json), [сводка](verification-summary.json).
Предыдущие install-over версии: Natro/Nav 3.6.7 и Music 5. Packaging baselines
Navigator 3.5.8 / Music 4 имеют отдельную роль. Физическая установка с сохранением
данных остаётся FIELD даже после положительной проверки metadata.

## Публикация — PASS; полевая проверка — OPEN

[Публикация47351398487](https://github.com/AGKulikov/Status/actions/runs/47351398487)
SUCCESS, orchestration `ec633dbc9b78e380c809a95e74b7c5ded2210aef`.
Natro/Nav release469254929 опубликован04.12.2026 в17:16:03МСК как stable/latest;
Music release469254550 — в17:15:14МСК без latest, с публичной проверкой до Natro.
Теги `natro-v3.6.8` и `natro-music-v6` указывают на runtime65e3ae295b64d71b643b90bee38c237d8ae2d8f7.
Три updater winners, metadata, bytes/SHA, package/version и подписи проверены
анонимным скачиванием. [Run/releases/tags](publication-run-verification.json),
[публичная проверка CI](publisher-readback-verification.json),
[повторное независимое скачивание](public-channel-verification.json),
[независимая проверка APK](apk-secondary-verification.json).

На KX11 ещё нужны: реальные ANCS задержки и C5 progress; Sprut при смене сети;
cold boot и активный маршрут с handoff той же таблички на HUD/приборке;
Music mode вместе с фактическим воспроизведением; установка/настройки/права,
полный backup/restore и длительная стабильность. QNX, Алиса и кнопки текущим
экспортом не испытаны. Точные PixelCopy/внешняя DS/offline причины, vendor startup
и slash auth guard не объявлены исправленными.

Основание: [план и профильные checkpoints](../../tasks/2026-12-04-improvements-368.md),
[FIELD 3.6.7](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_7_2026_12_04_RU.md),
[backup contract](../../backup/FULL_BACKUP_CONTRACT_RU.md).
