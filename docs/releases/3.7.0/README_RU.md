# Natro / Navigator 3.7.0 и Music 8 — опубликовано 05.12.2026

SOURCE / TEST / APK / PUBLISH — PASS. FIELD — OPEN.
Обновите все три приложения из раздела обновлений Natro; Helper 71 прежний.
[Публичный комплект](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.0),
[канал Музыки](https://github.com/AGKulikov/Status/releases/tag/natro-music-v8).

Runtime `6f799e88de3f76c0784b44651eed49e029e97502`, tree
`178e07d069aecf6f4dc2fb8c66c4d1b5207e6a05`.
[CI47509787384](https://github.com/AGKulikov/Status/actions/runs/47509787384),
orchestrator `8a165498af6ab612763024212c8668d091f5e8f2`:
**2808 Android и 396 Python тестов**, 0 failures/errors/skipped.
Root независимо пересчитал 531 XML и проверил SHA-256, размер и CRC всех трёх
архивов Actions. Четыре прежние неудачные попытки сохранены отдельно и не
выдаются за успешные проверки.

[Publisher47511195606](https://github.com/AGKulikov/Status/actions/runs/47511195606)
SUCCESS, commit `8c92e0a44f7377690144000304694beac2cc2c27`, tree
`878988d0d9e3c4251ca5e300159e9fa49c424a78`.
Music release 470237995 опубликован в 13:50:04 МСК; Natro release 470238141 —
в 13:50:38 МСК 05.12.2026. Оба тега прямо указывают на проверенный runtime.
Публичная проверка Музыки выполнена до назначения Natro новым latest.

| Приложение | versionCode | Предыдущая версия для установки поверх |
|---|---:|---|
| Natro 3.7.0 | 208021403 | 3.6.9 / 208021402 |
| Navigator 30.3.0 Natro 3.7.0 | 739564647 | 3.6.9 / 739564646 |
| Music 8 | 24026529 | Music 7 / 24026528 |

Один прежний сертификат `6e9855ae…365c75`, схемы v2/v3, точная проверка API28,
zipalign 16 KiB, package/version, SDK, разрешения и все локализованные названия
проверены на реальных APK. Подписанное содержимое совпадает с CI; Music 8
отличается от Music 7 только manifest и classes7, прежние native hooks сохранены.
Проверены native restoration, ABI, границы изменений и побайтовое восстановление
всех APK из передаваемых данных подписи. Закрытые ключи и приватные журналы в Git
не включены. Это установочная совместимость по файлам, не физическая установка
на KX11 и не проверка восстановления пользовательских данных на машине.

Доказательства: [CI](ci-run-verification.json), [независимый пересчёт](independent-ci-verification.json),
[архивы](artifact-verification.json), [сводка](verification-summary.json),
[прямые APK проверки](independent-apk-verification.json),
[Natro](release-report.json), [Navigator](navigator-release-report.json),
[Music](music-release-report.json), [публикация](publisher-run-verification.json),
[публичный канал](publisher-public-channel-verification.json),
[неудачные попытки](failed-ci-attempts.json), [приёмка](acceptance-summary.md).

Состав: [Natro](release-notes.md), [Navigator](navigator-release-notes.md),
[Music](music-release-notes.md). [Задача](../../tasks/2026-12-05-improvements-370.md)
и [исследование](../../diagnostics/STARTUP_FIXES_3_7_0_2026_12_05_RU.md)
сохраняют причины, ограничения и отрицательные результаты.

Устранены повторный отсчёт того же ANCS cooldown, лишний поиск сервисов Музыки,
поздний bind после deadline и ложные отказы создания общей папки журналов.
Sprut использует обычный приоритет только при некэшированном вычислении ключа.
Логи сохраняют начало последних четырёх процессов с ограниченным числом записей;
новые CPU/queue измерения не подменяют неизвестные причины предположениями.

FIELD OPEN: ускорение и стабильность после обновления/холодного запуска,
реальный online результат Музыки, активный маршрут и синяя табличка, полный
backup/restore и поведение при потере питания. Внутренняя загрузка Навигатора
около 17 секунд не объявлена исправленной; новые команды автомобиля не вводились.

Отдельное независимое скачивание root завершено в **13:54:11 МСК 05.12.2026**:
[public-channel-verification.json](public-channel-verification.json).
Проверены public latest, оба source tags, выбор updater среди 44/16/5 подходящих
манифестов, все три заново скачанных APK, SHA/размеры, версии, сертификат и API28.
Все файлы совпали с проверенным подписанным комплектом.
