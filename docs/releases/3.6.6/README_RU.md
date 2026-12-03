# Natro и Navigator 3.6.6 — опубликованный выпуск

Natro3.6.6/code208021399; Navigator30.3.0 Natro3.6.6/code739564643.
Ветка `release/natro-3.6.6`; Helper71, Music и HUD Speed Bridge прежние.

## Источник и проверки

Runtime source `8d2284133d90b5cc73fc2e8636f62345f57cc3e5`, tree `f1bd86acf95f9ab4188aabf390b60911517a018d`.
Build orchestration `3bcf364cfcf660422f6852c5adf6bf6f37a65b29`.
[Полный CI47146058690](https://github.com/AGKulikov/Status/actions/runs/47146058690) SUCCESS:
**2642 Android / 354 Python**, failures=0/errors=0/skipped=0;
508 XML. [CI evidence](ci-verification.json), [сводка](verification-summary.json).
Локальные профильные прогоны не прибавляются к этим числам.
Первый неуспешный прогон сохранён в [истории](ci-attempts/47143854957.json);
его исправления вошли в новый exact-source CI, не объявленный ретроспективно успешным.

| Этап | Фактический статус |
|---|---|
| SOURCE | PASS: точное публичное runtime дерево и профильные reviews |
| TEST | PASS: полный Android/Python без пропусков;20 изменённых Android suites проверены отдельно |
| APK | PASS: стабильный signer, API28, v2/v3, zipalign16KiB, сохранность payload и install-over metadata |
| PUBLISH | PASS: tag, assets, latest/updater и повторное анонимное скачивание пары |
| FIELD | OPEN: установка и работа новой пары на KX11, задержки, активная карточка и полный restore |

## Проверенные APK

| APK | versionCode | SHA256 |
|---|---:|---|
| Natro-3.6.6-signed.apk | 208021399 | `957533ced407ca7fceba985e5dcf07ebd6c669431fb7f11baeaf6b7f6c4b6d22` |
| Navigator-30.3.0-Natro-3.6.6-signed.apk | 739564643 | `7bfc5aa9c988d41e0fa9502e3171b6d0d99858a2ee2c7d59c2d1cce3aadb3763` |

Стабильный cert SHA256 `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`. Один signer, прежние пакеты,
подписи v2/v3 и exact API28 проверены. Физическая установка не подменяется metadata.
Предыдущая пара для install-over —3.6.5; её hashes закреплены в отчётах.
Packaging baseline Navigator —3.5.8 SHA256
`364e1cd52edf67cf1a735cc589ecfe54db80cccfd8f7a3858485ea489a1ad778`;
это отдельная роль, не предыдущая установленная версия.

[Natro report](release-report.json), [Navigator report](navigator-release-report.json),
[подпись Natro](signature-verification.txt), [подпись Navigator](navigator-signature-verification.txt),
[manifest Natro](natro-update.json), [manifest Navigator](navigator-update.json).

## Публикация

[Выпуск](https://github.com/AGKulikov/Status/releases/tag/natro-v3.6.6), release468017193,
опубликован 03.12.2026 19:21:02 МСК. Tag указывает на runtime `8d2284133d90b5cc73fc2e8636f62345f57cc3e5`.
[Публикация47149099436](https://github.com/AGKulikov/Status/actions/runs/47149099436) SUCCESS,
orchestration `b767ab3281700ecbe7adbfcd08424525c1cccf99`. [Provenance](publication-provenance.json).
[Public readback](public-channel-verification.json): latest и выбор updater указывают
на пару3.6.6; оба APK скачаны анонимно, bytes/SHA/package/version/cert/API28/v2/v3 совпали.
Проверено 40 подходящих manifest Natro и
12 Navigator.
Последующие docs/CI commits не меняют runtime исходники выданных APK.

## Изменения и границы

ANCS сохраняет ранее полученное имя приложения, когда новое уведомление приходит без имени. Это убирает лишнюю перезапись каталога при последующем ответе телефона. Первая запись и явные изменения имени сохраняются как прежде. Добавлены ограниченные замеры этапов APP_NAME: очередь, ожидание блокировки, каталог, построение уведомления, Binder, summary и snapshot; connect/reassert фиксируют фактические начало и возврат вызова.

Навигатор сохраняет основные этапы activity/main даже при потоке ранних provider-событий. Прежние пределы журнала сохранены: 12 KiB уникальных данных, 36 KiB с повторами, 20 секунд и пять stack samples. Новый счётчик отдельно показывает потерянные provider-маркеры. Natro продолжает читать журналы модов 3.6.3–3.6.5.

СпрутХаб сохраняет ранние transport metadata в существующей ограниченной RAM очереди до чтения настройки диагностики. При отключённой диагностике они удаляются; сетевые снимки до включения не снимаются. Причины parser guard и повторяемость challenge отражаются без записи содержимого или хеша. Криптография, guard, 24 повтора и 45 секунд сохранены.

HUD/приборка сообщают конкретную причину скрытия карточки: отсутствие или устаревание данных, неактивный маршрут и остальные действующие условия. Правила показа, геометрия и цвета сохраняются. Последний запуск пользователя был без маршрута, поэтому отсутствие карточки в тех логах ожидаемо.

Совместимость восстановления defaults расширена до 399: 335–398 → 399, с сохранением явных и неизвестных значений. Статический review 101 владельца хранения прошёл; новых настроек, ключей, форматов архивов и адаптеров нет. Полное восстановление на магнитоле остаётся отдельной проверкой.

Полный CI: **2642 Android и 354 Python**, failures/errors/skipped=0. [Сборка 47146058690](https://github.com/AGKulikov/Status/actions/runs/47146058690). Исходник `8d2284133d90b5cc73fc2e8636f62345f57cc3e5`, tree `f1bd86acf95f9ab4188aabf390b60911517a018d`. Оба APK подписаны прежним сертификатом; API28, v2/v3, zipalign16KiB и metadata обновления поверх3.6.5 проверены. Helper71, Music и HUD Speed Bridge прежние.

Физическая установка и приёмка новой пары на KX11 ещё не выполнены. Внешняя причина GATT133, точный источник задержки APP_NAME, DNS/auth и холодный запуск16–18с остаются открытыми. Новый журнал поможет их различить; универсальное ускорение этим выпуском не подтверждено.


Исходные наблюдения и отрицательные факты сохранены:
[FIELD3.6.5](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_5_2026_12_03_RU.md).
Подробный учёт требований: [checkpoint](../../tasks/2026-12-03-ancs-nav-sprut-366.md).
