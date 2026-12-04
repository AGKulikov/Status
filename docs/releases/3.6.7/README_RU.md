# Natro и Navigator 3.6.7, Music 5 — подготовлено к публикации

## Дополнение 04.12.2026 — публикация подтверждена

Исторический prepublication snapshot ниже восстановлен без переписывания из
CI commit `692bcce96524f48d2924be4935ef0c76c36e5d3f`. Его PUBLISH OPEN описывает
состояние до запуска publisher; актуальный **PUBLISH — PASS**.
[Publisher47284084282](https://github.com/AGKulikov/Status/actions/runs/47284084282)
SUCCESS. Music5 release468788619 опубликован04.12.2026 09:50:49МСК без latest;
Natro3.6.7 release468788939 —09:51:45МСК, stable/latest. Оба тега указывают на
runtime `ced67fdbabbcc69edd5280485fd8835ce5b16ca1`.

[API подтверждение](publication-run-verification.json) и новый независимый
[анонимный byte-readback](publication-verification.json): три updater winners,
manifest/report/APK SHA, package/version, single stable signer, exact API28 и v2/v3
проверены повторным скачиванием. Прежние SOURCE/TEST/APK reports и отрицательный
CI1 сохранены. FIELD установки/restore и функциональной приёмки не закрывается
этим readback; новые полевые выводы находятся в
[разборе3.6.7](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_7_2026_12_04_RU.md).

## Исторический протокол до публикации

Три APK собраны и подписаны. **SOURCE / TEST / APK — PASS; PUBLISH и FIELD — OPEN.**
Helper 71 и HUD Speed Bridge остаются прежними. Публикация ещё не запускалась;
готовность файлов не означает их доступность через updater.

## Источник и полный CI

Runtime source `ced67fdbabbcc69edd5280485fd8835ce5b16ca1`,
tree `aa84a7b8fcaefb102074aaafd5c3ccddfe80f8b3`, ветка `release/natro-3.6.7`.
Build orchestration `c569ed3803c4b81c04fbc08a32b8793ea262fe35`,
tree `5c8b39376c9aba587a3fc35e9aecc65a6c2492dc`.
[CI2 47280856374](https://github.com/AGKulikov/Status/actions/runs/47280856374) SUCCESS:
**2716 Android / 364 Python; failures=0, errors=0, skipped=0.**
Независимо сверены SHA/CRC трёх архивов, все 521 XML и 23 изменённых Android suites.
[CI evidence](ci-verification.json), [повторная проверка](ci-secondary-verification.json),
[сводка выпуска](verification-summary.json), [source review](source-review.json).
Локальные профильные прогоны не прибавляются к числам полного CI.

Первая неуспешная попытка сохранена в [истории CI](ci-attempts/47279118983.json).
Исправлена только изоляция test fixture CARD; production между CI1 и CI2 не менялся.
Подробный учёт требований: [матрица приёмки](acceptance-summary.md).

## Проверенные APK

| APK | versionCode | SHA256 |
|---|---:|---|
| `Natro-3.6.7-signed.apk` | 208021400 | `bf5b2f265d790ff6e69d0eaa48e64663c61ac3316be81f0b2ab33a4a31433074` |
| `Navigator-30.3.0-Natro-3.6.7-signed.apk` | 739564644 | `ce66fbcc0574bfc120dd750f01f327562b2b9458cc68f7cf630c1efd4670463a` |
| `Yandex-Music-2026.10.2-Natro-5-signed.apk` | 24026526 | `949a7895a18299fc3771b21c3579b9a2368b986b7ba27511279a3c8380776fe8` |

Стабильный cert SHA256:
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
Проверены прежние пакеты, один signer, точный API28, v2/v3, zipalign 16 KiB,
payload/native boundaries, install-over metadata и побайтное восстановление
подписанных APK через signature-only handoff. Предыдущие версии — Natro/Nav 3.6.6
и Music 4. Packaging baseline Navigator — 3.5.8: это отдельная роль.
Физическая установка и сохранность данных на магнитоле остаются FIELD.

Отчёты: [Natro](release-report.json), [Navigator](navigator-release-report.json),
[Music](music-release-report.json). Подписи: [Natro](signature-verification.txt),
[Navigator](navigator-signature-verification.txt), [Music](music-signature-verification.txt).
Update manifests: [Natro](natro-update.json), [Navigator](navigator-update.json),
[Music](music-update.json).

## Изменения и границы

**ANCS и иконки.** Чтение файлов и декодирование PNG/SVG вынесены из общего
monitor. Перед выдачей проверяются revision записи, состояние файла и поколение
пользовательских иконок, чтобы не возвращать устаревший результат после замены
или удаления. Первая запись каталога и известные имена сохраняются. Другие
операции записи ещё могут удерживать monitor; устранение всей задержки APP_NAME
не доказано. GATT, timeout 8 секунд, sole owner и teardown прежние.

**СпрутХаб.** ONLINE и актуальный каталог публикуются до фонового сохранения
кэша. Ограниченная очередь и session/revision защищают от старых результатов;
AtomicFile, freeze/drain/seal сохраняют согласованность clear/restore/backup.
Добавлен пассивный observer default-network: opt-in, до 120 секунд и 24 записей,
без адресов и SSID. Resolver, TLS, криптография и ограничения подключения прежние.
Причина DNS/auth и фактическое ускорение подключения требуют FIELD.

**Навигатор.** Измеряются первые main-thread вызовы application onCreate,
Runtime.init и activity onCreate. Интервалы включают вложенную работу, могут
пересекаться и не суммируются; Runtime.init не равен только загрузке библиотеки.
Сохранены 12/36 KiB, 20 секунд, пять stack samples, основные milestones и чтение
модов 3.6.3–3.6.6. Pinned native wrappers проверены восстановлением исходных методов.
Providers, MapKit и порядок запуска не меняются; ускорение холодного старта
16–17 секунд и физическая видимость карты пока не подтверждены.

**Карточка манёвра.** Новый ограниченный CLUSTER LAYOUT журнал показывает наличие
CARD, enabled и фактический обход view, отделяя текущую конфигурацию от старого
прохода. Всего девять фиксированных слотов, min 2 секунды / heartbeat 30 секунд,
только opt-in. Dispatch и COMPLETE не доказывают renderer completion или пиксели.
Геометрия, оформление, правила показа и handoff прежние; физическая приборка
и handoff той же карточки остаются FIELD.

**Яндекс Музыка Natro 5.** Диагностика различает уже вычисленную native availability,
исход online-создания очереди и offline race/fallback. Старые hooks сохранены;
новые не выполняют лишний PLAY, reset, getter или сетевой запрос. Фиксированные
категории ограничены 20 событиями в секунду, без идентификаторов и текстов ошибок.
Для новых записей нужна Natro 3.6.7 + Music 5. Native completion, VALIDATED и PLAYING
сами по себе не доказывают online; причина offline не объявляется устранённой.

Defaults: 335–399 → 400 с сохранением явных и неизвестных значений; actual
migration tests PASS. Review пяти изменённых storage owners и inventory 101 владельца
не выявил новых roots/settings/schema или исключений из automatic inclusion.
Полный архив/restore на KX11 и устойчивость к потере питания остаются FIELD.

## Публикация — OPEN

Планируемые теги: `natro-v3.6.7` и `natro-music-v5`. Publication run/commit,
release IDs, время МСК и tag targets — OPEN. Music должен пройти публичный
byte-readback без перевода в latest до публикации Natro/Nav как latest.
Общий updater scan и анонимное скачивание всех трёх APK с проверкой bytes/SHA/
identity/signature — OPEN. До этих фактов PUBLISH не закрывается.

Основание: [общий план](../../tasks/2026-12-04-improvements-367.md),
[ANCS](../../tasks/2026-12-04-367-ancs.md), [NAV](../../tasks/2026-12-04-367-navigation.md),
[CARD](../../tasks/2026-12-04-367-card.md), [Sprut](../../tasks/2026-12-04-367-sprut.md),
[Music](../../tasks/2026-12-04-367-music.md), [release](../../tasks/2026-12-04-367-release.md),
[FIELD 3.6.6](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md),
[backup contract](../../backup/FULL_BACKUP_CONTRACT_RU.md).
