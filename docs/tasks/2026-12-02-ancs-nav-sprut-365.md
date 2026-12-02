# Natro 3.6.5 — продолжение после FIELD3.6.4

## Поручение до реализации

02.12.2026 пользователь после разбора новых логов поручил «Доделывай».
Продолжение включает исправления, тесты, сборку и публикацию следующей пары3.6.5.
База remote release/natro-3.6.4=d15c15880aa476da62e6a63a74738bf9def1ae02;
новый отдельный worktree/branch release/natro-3.6.5 сохраняет прежнюю локальную работу.
Runtime базы335cd96190a70e1024409325bf6bf5b9e571be57. Реестр до уточнения6f7c49aac9eacada,
requirements check PASS24/449. AGENTS/COMMON/CURRENT/UPDATING/TASK_READING и
предыдущий checkpoint/полный FIELD отчёт прочитаны; профильное чтение/поиск и
приёмка сохраняются в365-ancs/navigation/sprut/card/release до соответствующего кода.

## Состав и границы

| Требования | Работа | Приёмка / ограничение |
|---|---|---|
| ANCS-003/006/013/014/015, DIAG-008, GATE-061/096 | Исправить бездействие при доказанном133 в исчерпанном callbackless WAIT_SYSTEM_CONNECTION; bounded recovery по текущему wrapper | Existing single owner/drain/teardown, stale callbacks, late success, fresh attempt; не менять глобальное радио/сопряжение,8s CONNECTING и positive registration proof вслепую |
| NAV-004/005/011/019/020/021, DIAG-003/007/009 | Согласовать elapsed/uptime producer после получения stack и причины decoder rejected | Strict validation, bounded metadata/replay/dedup, failure isolation; не менять launch retry/renderer/physical visibility по неизвестной причине |
| NATRO-031, DIAG-003/004/009 | Этапы DNS/сети/connect и корреляция доступности сети | Bounded off-main diagnostics, без новых DNS/IPpin/TLS bypass; auth45s/24restart guard/crypto/cache и отсутствие повторных команд сохраняются |
| CARD-017/018/026, MAP | Consumer parse/resource/visibility/draw evidence синей карточки | No numeric versiongate; bounded/dedup diagnostics без rawroute/текста; прежние geometry/style/handoff; любые functional fixes только по доказанному дефекту |
| REL-001…011/013…017, BASE, backup/defaults | Natro3.6.5/code208021398 + Navigator30.3.0 Natro3.6.5/code739564642 | Stable packages/cert/data, previous3.6.4; baselineNav3.5.8 separate; fullCI, exactsource/tree, signedhandoff, stable readback; Helper71/Music прежние |

Новые канонические ID не нужны. Внешняя первопричина GATT/DNS и физическое отсутствие
карт/карточки не доказаны; диагностика не выдаётся за исправление этих причин.
При изменении storage owners выполнить содержательный inventory/backup review,
не обновлять fingerprints только для устранения теста. Отдельно проверять version migration.
Все исходники/итоги публикуются; приватные ключи/сырые логи/чужой payload в Git не добавляются.

SOURCE/TEST/APK/PUBLISH3.6.5 OPEN до доказательств; опубликована3.6.4.
FIELD GATE-061/096 и полная аппаратная приёмка остаются OPEN.

## Backup/defaults до изменения

Root пересмотрел контракт (граница полноты, автоматическое включение, defaults, snapshot/restore, отчёт и review3.6.3/3.6.4), весь BackupDefaultsMigration и предыдущую regression3.6.4. Изменяется только верхняя совместимая граница398. Новая regression335…397→398 сохраняет explicit/unknown/effective values; same398 не создаёт XML,334/399 отклоняются. Остальные storage owners проверяются после итогового diff; схемы/defaults/roots не меняются. FIELD restore OPEN.


## Итог перед общим CI

SOURCE: выполнены узкий ANCS recovery переход, согласованные часы Navigator,
фиксированные причины decoder, DNS/default-network trace и consumer card evidence.
Независимые review ANCS/NAV/CARD/Sprut/release PASS; Sprut42 локальных JVM
теста PASS, включая opt-in timing edges и реальные WebSocket101/503. Изменения поведения карты/геометрии,
launch retry, авторизации Sprut и pairing/radio ANCS не вводились.

Локальный полный Python:350 тестов, failures/errors/skipped=0 (93,738с),
включая108 Java policy/source cases. Использованы pinned historical workflow
fixtures и org.json20240303; временная symlink удалена после запуска.
Requirements24/449, settings editors48/253/3017, JS syntax, diff-check и backup
inventory101owners PASS. Это локальная проверка, не Android CI и не FIELD.
Общий CI будет исполняться на точно опубликованном SHA/tree; только он подтверждает
Android compilation/Robolectric и сборку APK. APK/PUBLISH пока OPEN.

Storage review: три изменённых владельца проверены по полному diff и контракту;
обновлены только их fingerprints. Постоянные roots/defaults/adapters не изменены.
Физическая установка, backup/restore, внешние GATT/DNS причины, карты/табличка
и длительности холодного старта остаются FIELD OPEN.


## Первый Android CI и точность проверки журнала

CI46820838057: compilation PASS,2595 Android tests/1failure/0errors/0skips.
[Отдельный разбор и исправление теста](2026-12-02-365-phone-incident-test.md)
фиксирует неизвестное фактическое значение failed counter, unchanged runtime
и воспроизведённый дефект абсолютного process-lifetime assertion. Тест заменён
на точный численный прирост1 и дополнен ненулевым baseline; runtime не менялся.
Root и independent review PASS. Этот failed run не является основанием публикации;
последующий полный CI обязан пройти на новом точном source SHA/tree.

## 02.12.2026 — выпуск и границы приёмки

SOURCE PASS: опубликованный runtime `dcf17df9e51081f3e5c6fcfbb426a71f507f2726`,
tree `6b35b7cd011e0a116d3a97c74cd847250dc8699d`.
Полный TEST PASS: build46822285374,
orchestration `5df0deb7675e018a2dddcedab714ccc76228fc8f`,
2596 Android/350 Python,
failures=0, errors=0, skipped=0.
APK PASS: стабильная подпись/v2/v3/API28/zipalign16KiB,
metadata install-over3.6.4, отдельный packaging baseline Navigator3.5.8.
PUBLISH PASS: run46824247996, release465897529,
публичный readback PASS: latest и выбор updater указывают на пару3.6.5.
[Протокол с hashes/отчётами](../releases/3.6.5/README_RU.md).
Профильные тесты входят в полный состав, повторно к CI не прибавляются.

| Область | Итог реализации / проверки | Остаток |
|---|---|---|
| ANCS-001/002/003/006/012/013/014/015; DIAG008/009 | Первый поздний133 в WAIT_SYSTEM_CONNECTION→один существующий same-owner retry; timer/stale/owner/drain проверки, adapter replay | GATE-061/096, внешние133, post-update connect без reboot, штатный Bluetooth FIELD OPEN |
| NAV/DIAG startup | Stack→uptime→elapsed, strict decoder и bounded reject reasons; production producer/decoder, mutation и lifecycle проверки | Конкретные7rejected3.6.4 ретроспективно не объяснены; cold-start и физическая карта FIELD OPEN |
| NATRO-031 / DIAG-003/004/009 | Bounded DNS/network/worker/upgrade trace, timing/privacy/fail-open и настоящий WebSocket; resolver/TLS/auth/guard/cache/команды прежние | Причина DNS, скорость сети/первогоKDF FIELD OPEN |
| CARD-017/018/026, MAP-033/054 / DIAG | Bounded parser/resource/visibility/draw consumer metadata, прежнее поведение/ресурсы/оформление | GATE-058/060, реальные пиксели/мерцание/handoff FIELD OPEN |
| REL/BASE/backup | Версии/previous3.6.4/baseline3.5.8, exact source/CI/APK/public evidence | Metadata install-over не физическая установка; полный runtime restore FIELD OPEN |

Исторический FIELD3.6.4 PARTIAL сохранён. Новые ID и отмены требований не вводятся;
полная аппаратная приёмка и внешние причины не объявляются закрытыми.

[Полный CI46822285374](https://github.com/AGKulikov/Status/actions/runs/46822285374) ·
[Публикация46824247996](https://github.com/AGKulikov/Status/actions/runs/46824247996) ·
[Анонимный readback](../releases/3.6.5/public-channel-verification.json).
