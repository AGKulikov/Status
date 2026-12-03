# Natro и Navigator 3.6.5 — опубликованный выпуск

Natro 3.6.5 / code208021398; Navigator 30.3.0 Natro 3.6.5 / code739564642.
Helper71, Music и HUD Speed Bridge не менялись. Ветка `release/natro-3.6.5`.

## Точный источник и проверки

Runtime source `dcf17df9e51081f3e5c6fcfbb426a71f507f2726`, tree
`6b35b7cd011e0a116d3a97c74cd847250dc8699d` опубликованы.
Build orchestration source `5df0deb7675e018a2dddcedab714ccc76228fc8f`.
[Сборка46822285374](https://github.com/AGKulikov/Status/actions/runs/46822285374):
`SUCCESS`. Полный CI: 2596 Android и 350 Python;
failures=0, errors=0, skipped=0.
Android счётчик сверен по 501 XML: [CI evidence](ci-verification.json). Локальные профильные прогоны
входят в общий состав и не прибавляются к нему.

| Этап | Состояние / доказательство |
|---|---|
| SOURCE | PASS: точное публичное runtime дерево, независимые профильные проверки |
| TEST | PASS: [сводка](verification-summary.json), CI указан выше |
| APK | PASS: прежняя подпись, API28/v2/v3/zipalign16KiB и metadata install-over3.6.4 |
| PUBLISH | PASS: release/tag/assets и анонимный latest/updater readback |
| FIELD | OPEN: post-update recovery, задержки, физические карты/карточка на KX11 |

Packaging baseline Navigator — подписанная3.5.8 SHA256
`364e1cd52edf67cf1a735cc589ecfe54db80cccfd8f7a3858485ea489a1ad778`.
Previous install-over — реально выданная3.6.4, отдельно от baseline:
Natro208021397 SHA256 `6b429b5882e22f232cc89615ae4d97fefab456e228200384e286b4b1cd1b3ed1`;
Navigator739564641 SHA256 `df5dc252b62259a95cac4af6583fee9f93c6546da000aa5e703ecb540ef3b1be`.

## Проверка APK

| Файл | versionCode | SHA256 |
|---|---:|---|
| Natro-3.6.5-signed.apk | 208021398 | `4a36b4273af2a3e0d3560eaa664bd1e1c2747b47dbc96c909f2ce41d1536cbd3` |
| Navigator-30.3.0-Natro-3.6.5-signed.apk | 739564642 | `fe7b6d7777b0d0edc99cd8aded7b22bf303a57f1b00d342685842ae0dd10a99b` |

Ожидаемый стабильный cert SHA256:
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
Фактический результат сверки: PASS: прежний сертификат, один подписант, v2/v3, API28, zipalign16KiB и metadata install-over3.6.4 подтверждены отчётами.
Проверка охватывает package/label/version, одного signer, v2/v3, API28,
zipalign16KiB, capability/schema и metadata совместимости обновления поверх3.6.4.
Физическая установка этой пары: не выполнена, FIELD OPEN; metadata не заменяет её.

Доказательства: [сводка](verification-summary.json), [Natro](release-report.json),
[Navigator](navigator-release-report.json), [подпись Natro](signature-verification.txt),
[подпись Navigator](navigator-signature-verification.txt).
Update manifests: [Natro](natro-update.json), [Navigator](navigator-update.json).

## Публикация и канал обновлений

[Публикация46824247996](https://github.com/AGKulikov/Status/actions/runs/46824247996):
`SUCCESS`, orchestration commit `fc0567b83ae7340c155bcb84c3621e2612da8109`.
[Release465897529](https://github.com/AGKulikov/Status/releases/tag/natro-v3.6.5):
published_at 02.12.2026 09:25:15 МСК, draft=false, prerelease=false.
Tag `natro-v3.6.5`: подтверждён на runtime dcf17df9e51081f3e5c6fcfbb426a71f507f2726; целевой runtime — dcf17df9e5,
не последующий docs/CI commit.

[Public-channel verification](public-channel-verification.json), 02.12.2026 09:26:11 МСК:
PASS: latest и выбор updater указывают на пару3.6.5. Проверено 39 допустимых manifest
Natro и 11 Navigator; победители updater:
3.6.5 / 30.3.0 Natro 3.6.5.
Анонимная повторная загрузка APK: PASS: оба APK повторно скачаны анонимно; bytes/SHA256, package/version, cert/API28/v2/v3 совпали.
Доступность канала и install-over metadata не являются полевой приёмкой магнитолы.

## Что изменилось

ANCS: первый подтверждённый GATT133 в исчерпанном callbackless
WAIT_SYSTEM_CONNECTION немедленно запускает прежний единственный same-owner
reassert. Старый timer отменяется; реальная попытка получает прежние полные8с.
Первичный CONNECTING, stale guards, единственный owner, teardown/drain,
регистрация/сопряжение и штатное радио сохраняются. Отдельное ожидание перед
этим retry устранено; устранение внешнего133 и успешный post-update connect
без reboot на KX11 ещё не доказаны.

Navigator startup: stack снимается до согласованной пары uptime→elapsed.
Это устраняет source-условие ошибочного отклонения записи при длительном capture
на свежем boot. Строгая проверка decoder сохранена; rejected имеет ограниченные
фиксированные причины. Лимиты/replay/privacy/lifecycle сохраняются. Причина
конкретных семи rejected в FIELD3.6.4 не установлена; ускорение карты не заявляется.

SprutHub: bounded DNS/worker/WebSocket trace связан с connection/generation;
системный resolver вызывается как прежде. Измеряется собственно DNS и отдельно
observer overhead/совместный остаток connect/TLS/upgrade. До6 off-main сетевых
снимков содержат только состояния и числа; существующий Wi-Fi onAvailable
отмечается отдельно как hint. Default-route snapshot не доказывает reachability
или фактически выбранную сеть; отдельные TCP/TLS времена не выдумываются.
Нет новых probes, DNS/IP pin, TLS bypass или повторов команд. Auth45с/24restarts,
parser guard, wire, криптография и cache scope не менялись.

Синяя карточка: consumer сообщает parse/resource/visibility/draw стадии отдельно
для HUD/приборки, без route JSON, текстов или имён ресурсов. Opt-in,8фиксированных
слотов, rate limit/dedup и async operations retention ограничивают нагрузку.
Исходные решения о показе, геометрия, цвета, handoff и version-independent gate
сохраняются. DRAW SUBMITTED подтверждает вызов Canvas, physical_pixels остаётся
unverified; исправление неизвестной визуальной причины не объявляется выполненным.

## Границы и дальнейшая приёмка

FIELD3.6.5 OPEN. Новые CI/APK не отменяют [отрицательные и частичные факты3.6.4](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_4_2026_12_02_RU.md).
Внешние GATT/DNS причины, время NS→UI/Data Source, холодный старт, первый KDF,
физическая карта/табличка, штатный Bluetooth и полный backup/restore требуют
проверки на KX11. GATE-058/060/061/096 и остальные аппаратные критерии остаются OPEN.
Диагностика ограничена opt-in, доступностью collector, временем/ёмкостью буферов
и очередей; отсутствие записи не доказывает отсутствие события или пикселей.

[Общая задача](../../tasks/2026-12-02-ancs-nav-sprut-365.md):
[ANCS](../../tasks/2026-12-02-365-ancs.md),
[Navigator](../../tasks/2026-12-02-365-navigation.md),
[Sprut](../../tasks/2026-12-02-365-sprut.md),
[карточка](../../tasks/2026-12-02-365-card.md),
[упаковка](../../tasks/2026-12-02-365-release.md).


## История CI перед выпуском

Первый run46820838057 собрал Android и выполнил2595 тестов с одним отказом
в старой проверке incident writer. Точное значение счётчика в том run не
сохранено. [Разбор](../../tasks/2026-12-02-365-phone-incident-test.md) отделяет
этот неизвестный факт от воспроизведённого дефекта абсолютного lifetime counter
assertion. Проверка усилена до точного численного прироста1, дополнена вторым
отказом при ненулевом baseline и before/after в ошибке. Runtime не менялся;
после test-only commit выполнен новый полный CI, указанный выше. Первый failed
run не использовался для подписи или публикации.

## 03.12.2026 — частичная полевая проверка

[Новый архив](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_5_2026_12_03_RU.md)
подтвердил post-update ANCS recovery до reboot и отсутствие decoder reject
в последнем boot. Длительный recovery, холодный Navigator и Sprut DNS/auth
остаются открытыми. Пользователь подтвердил отсутствие маршрута; карточка
на активном маршруте этим запуском не проверена. SOURCE/TEST/APK/PUBLISH выше
не меняются; FIELD PARTIAL, физические gates OPEN.
