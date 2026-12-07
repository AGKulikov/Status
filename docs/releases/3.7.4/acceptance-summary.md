# Приёмка 3.7.4 по затронутым требованиям

SOURCE PASS для public source `bb0e35382c3ca50f98174095c0b980aa173036db`,
tree `cec4d6a2a56efe34ebf20821d6566acb8046bdee`. Полный локальный Python:
502 PASS. Повторный exact-source CI47762843695 SUCCESS: независимый пересчёт
539 XML подтвердил 2865 Android; отдельный Python report — 502 tests.
В обоих наборах 0 failures/errors/skips.
SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.
[Протокол](README_RU.md) · [История CI](ci-attempts.json).

| Требования / gates | Подтверждено в исходниках и focused tests | Открытая граница |
|---|---|---|
| ANCS-001/002/003/006/012…015; GATE-061/096; UPDATE-CENTER-349 | Process-only pause всех controllers до reconfigure, exact GATT reservation после stop/drain, 10 с preparation budget, 2 с drain. Независимый production replay 22 PASS и JUnit admission/gate 15 PASS; в signed APK проверены 7 классов/18 DEX assertions | Native release и причина 133 не измерены. Первая установка 3.7.3→3.7.4 и внешний installer не исполняют новый preflight. Последующие встроенные обновления из 3.7.4 требуют FIELD |
| ANCS-002/012/013/014; настройки и системный Bluetooth | Сохранены sole-owner/peer/epoch/enrollment, HFP/A2DP и Helper 71. Нет radio reset, пересопряжения, persistent pause или нового owner в обход gate | Production Route A покрыт программно; активный enrollment и экспериментальный B отказывают в handoff, а не выдаются за остановленные |
| UPDATE-CENTER-349; REL-002/011 | Cancel, запуск/возврат, Home, configuration, same-session rebind, late callback и partial failure проверены на фактических Session/Activity/gate классах | OEM installer result и физическая установка OPEN; onResume/timeout не считаются подтверждённым окончанием установки |
| CARD-011/017/018/019/020/026; MAP-033/054; GATE-035/041/058/060 | Предыдущие native-текстуры помогают первому уникальному proof; данные основной карточки берутся из свежей команды текущего источника. Общая observer→textures→commands цепочка проверена 10 integration replay; положительный regression падает на baseline 3.7.3; actual signed Navigator: 13 DEX gates/32 native API declarations PASS | Непрерывные физические пиксели и метры обоих экранов FIELD; конкретная причина каждого предыдущего mismatch не доказана |
| CARD-026; source/epoch/identity и bounded work | История: максимум две предыдущие текстуры владельца, 900 мс и суммарные 512 KiPixels. Прежний capture budget и все текущие конкуренты сохранены. История не продлевает TTL и сама не создаёт proof | Reset без нового допустимого источника и аппаратные крайние сценарии OPEN |
| CARD-011/017/018; повторное использование native owner | Изменение декодированной стрелки/дороги/полос/указателей требует новой привязки; повтор одинаковых setters при 20 Гц и свежих метрах не сбрасывает её. Late proof старого поколения не подменяет новый | Полностью одинаковая структура следующего манёвра при задержанной Guidance identity не различима Java API; аппаратная гарантия не заявлена |
| MAP-017/020/032/033/034/037/038/040/051/054/055/060/062/063/064/066/067/070/071; GATE-018/019/020/026/028/063/099/109 | Полный shared pass и auto/manual native layer order пересмотрены; protected areas учитывают постоянную основную карточку. 55 replay и 8 layer-order PASS; новые геометрия/настройки/слои не вводятся | Физическая плотная развязка, zoom/tilt, чёткость и порядок обоих экранов FIELD |
| NAV-019/020/021; NATRO-031; DIAG; REL-014 | Остальные новые логи проверены; Sprut восстановился, ONLINE Music подтверждён, свежего crash/ANR нет. Причины системных задержек не подменены догадкой | Cold native startup около 15 с, async IO и длительная устойчивость OPEN |
| BASE-004/006; SETUI-004; backup | Ceiling 406→407, прежние explicit/effective/unknown/defaults; новых roots/settings/schema нет. Inventory 101 owners PASS на проверенном source | Migration suite включён в полный Android CI; физический restore/power-loss и установка OPEN |
| REL-001…011/013…017; GATE-002/003/004/006 | Исходники опубликованы с exact tree; Natro code208021407 / Navigator code739564651, +1 к предыдущей паре; actual signed pair: stable signer, exact API28/v2/v3/zipalign, labels/SDK/permissions и CI payload PASS; 11 DEX protected-area checks | APK/PUBLISH PASS: publisher47765412885, public readback/updater48/20 и independent source inventory; физическая установка FIELD OPEN |
| GATE-007/058/060/061/096 | Программные сценарии и независимые reviews выполнены | По 30 минут с/без маршрута, возвращение из фона, уведомления и восстановление после обновления на KX11 OPEN |

Focused наборы пересекаются с общим Python/Android CI и не суммируются с ним.
Первая CI попытка: 2865 Android tests / 1 FileProvider fixture failure, Python
не запускался. Исправление тестовой изоляции опубликовано отдельно без изменения
production-кода; неуспешная попытка сохраняется в [истории](ci-attempts.json).

Новых canonical ID и отмен требований нет. REL-012: пользователь разрешил
исправления и выпуск, новый дизайн не вводится. REL-016: новых OEM IDs/команд
и физических эффектов в составе нет. Полевые отказы 3.7.3 сохраняются как
история и не закрываются компиляцией, replay или подписью APK.

Выпуск опубликован 07.12.2026 в 09:41:06 МСК, tag указывает на exact runtime.
Проверены public metadata всех 14 assets, оба публично скачанных APK, updater
и source archive из 5028 файлов. [Независимый публичный readback](independent-public-channel-verification.json),
[независимый artifact review](independent-publisher-artifact-review.json) и
[независимый source inventory](independent-public-source-inventory.json).
SOURCE/TEST/APK/PUBLISH заменяют прежние OPEN только для выпуска 3.7.4;
FIELD и неизвестные системные причины не заменяются положительным статусом.

## Дополнение FIELD по новому архиву 07.12.2026

[Обезличенный разбор](../../diagnostics/FIELD_3_7_4_2026_12_07_RU.md):
CARD-026/GATE-058/060 не приняты по непрерывной готовности источника после reset;
около 19 с поддерживаются повторными awaiting-first-proof/mismatch, а отдельный
2-секундный интервал PARSE объясняется sampling и не является измеренным pixel gap.
ANCS-001 получил положительный наблюдаемый warm recovery без reboot, но с задержкой
57,655 с от первого процесса; два cold boot положительны. GATE-061/096, причина133
и handoff обновления из3.7.4 не закрыты. NAV cold latency остаётся; Sprut/Music
в новых коротких сессиях работают. Прежний TEST/APK/PUBLISH PASS не заменён новым
тестовым прогоном, runtime не менялся, физическая полная приёмка остаётся OPEN.
