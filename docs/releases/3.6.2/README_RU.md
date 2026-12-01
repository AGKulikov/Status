# Natro 3.6.2 / 208021395 — опубликованный выпуск

Исправлены границы телефонного и общего журнала после оборванной записи,
объединение disk/live телефонной истории и приоритет framework writer в дампе.
Ремонт, потери и усечение учитываются явно; состояние качества телефона
снимается после чтения его экспорта. Пределы объёма и приватность сохранены.

Добавлены пассивные наблюдения операций настроек в ограниченной памяти:
классифицированное имя хранилища, поток, ожидание допуска и время API.
Возврат apply не доказывает завершения записи на диск. Эти сведения помогают
сопоставлению событий, но автоматически не устанавливают виновника fsync.

Чтение телефонного журнала и подготовка TXT-экспорта перенесены с main на
ограниченный фон с проверками lifecycle/generation. Настройки, Bluetooth,
GATT retry/teardown, WAL и политика запуска Навигатора сохранены.
Helper 71 и Navigator 30.3.0 Natro 3.5.8 не изменены.

[Состав и критерии](../../tasks/2026-12-01-diagnostics-integrity-362.md) ·
[Справка изменений](../../diagnostics/DIAGNOSTICS_INTEGRITY_3_6_2_RU.md) ·
[Полевое основание](../../diagnostics/ANCS_FIRST_FIELD_3_6_1_2026_12_01_RU.md).

## Доказательства

Runtime source `b26dbba9389c360398fd954923caea524b5e3d4d`,
tree `a3620a1dcc0b3798d00cbbbe25133d7194b6c244`.
[CI 46686098366](https://github.com/AGKulikov/Status/actions/runs/46686098366)
успешен: 2482 Android-теста и 326 Python-тестов, без ошибок/пропусков.
Orchestration commit `5c88d632973dfd93ee12bab34e870ec8e370f895`.
SOURCE/TEST/APK/PUBLISH PASS; локальные и полные проверки перечислены в checkpoint.

Inventory: 101 владелец хранения; проверены семь затронутых owners.
Настройки: 48 редакторов, 253 формы, 3017 labels. Новых пользовательских
настроек, схем/defaults и корней хранения нет.

## APK и публикация

APK PASS: 30 497 522 байта, SHA-256
`3a5cf1511f3885be5f4741c73207f27230a0d833e85c5642769ffed9655b74ae`.
Прежний сертификат `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`;
один подписант, v2/v3/API28, zipalign и неизменность 1519 payload entries проверены.
Метаданные обновления поверх 3.6.1 PASS; физическая установка ещё не выполнялась.

- [Отчёт выпуска](release-report.json), [манифест обновления](natro-update.json).
- [Сводка проверок](verification-summary.json), [подпись](signature-verification.txt).
- [Совместимость Navigator](navigator-compatibility.json), [checkpoint](development-verification.json).

PUBLISH PASS: [CI 46688545474](https://github.com/AGKulikov/Status/actions/runs/46688545474),
orchestration commit `e0e7f73ecc039c62658f1e1066b58909bd8b09eb`.
[Релиз natro-v3.6.2](https://github.com/AGKulikov/Status/releases/tag/natro-v3.6.2),
id 465038937, APK asset 818188960. Tag указывает на указанный runtime source.
[Публичный readback](public-channel-verification.json) подтвердил выбор версии
среди 36 манифестов, скачанные байты/SHA-256 и подписи API28/v2/v3.

FIELD OPEN. Полная причина медленной записи, внешние GATT 22/133 и первопричина
медленного запуска Навигатора остаются неизвестными. Успешная сборка не заменяет
проверку производительности и поведения на KX11.
