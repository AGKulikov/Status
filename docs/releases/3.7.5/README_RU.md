# Natro / Navigator 3.7.5 — кандидат, выпуск не опубликован

07.12.2026. SOURCE реализован и reviewed, готов к freeze; LOCAL TEST PASS;
CI/APK OPEN; PUBLISH BLOCKED; FIELD OPEN.
Подготовлены Natro3.7.5/208021408 и Navigator30.3.0 Natro3.7.5/739564652.
Последняя опубликованная пара — [3.7.4](../3.7.4/README_RU.md).
Music8/Helper71/HUD Speed Bridge прежние. Новые APK здесь пока не заявляются.

[Состав и требования](../../tasks/2026-12-07-improvements-375.md) ·
[Матрица](acceptance-summary.md) ·
[Подготовка выпуска](../../tasks/2026-12-07-release-375.md) ·
[Локальные проверки](local-verification.md) ·
[Исходный FIELD](../../diagnostics/FIELD_3_7_4_EXTENDED_2026_12_07_RU.md).

## Условия закрытия этапов

| Этап | Проверяемый результат | Состояние |
|---|---|---|
| SOURCE | Final runtime commit/tree, независимые card/ANCS reviews, сохранение guards и актуальной документации | Implemented/reviewed PASS; готов к freeze, exact commit/tree ещё не зафиксированы |
| TEST | Полный CI точного source; XML/отчёты пересчитаны независимо; failed attempts сохранены | LOCAL520 Python и full Navigator javac+D8 PASS; полный Android CI OPEN |
| APK | Actual signed pair: API28, v2/v3, один прежний signer, zipalign, package/labels/version, previous374 install-over, CI payload/native boundary и новый DEX path | OPEN |
| PUBLISH | Разрешённая отправка exact source; tag→runtime, signed bytes, updater, hashes и независимое публичное скачивание/source inventory | BLOCKED автоматической проверкой внешней записи; локальная подготовка продолжается |
| FIELD | Update безreboot, notifications, реальные метры/пиксели обоих экранов, repeated maneuvers, cold startup, длительная поездка и restore | OPEN; прошлые отказы сохранены |

Исходный runtime374 `bb0e35382c3ca50f98174095c0b980aa173036db` не подменяется
локальным кандидатом. Подпись и CI не означают физическую установку или отсутствие
мерцания. Stable certificate SHA256
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.

## Доказательства, заполняемые после freeze

Точные source/tree, CI runs и counts, artifact digests, подписи/размеры/SHA APK,
release/tag/publisher, updater/public readback и итоговая field matrix пока
не получены. Ссылки на несуществующие артефакты и номера прогонов не создаются.
