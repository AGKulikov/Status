# Независимый review подготовки выпуска 3.7.8

Дата: 2026-12-08. **PASS для исходников неактивных release-инструментов** после
исправления найденного дефекта. Это не результат сборки, подписания, публикации
или проверки на KX11. Source freeze 3.7.8 на момент review ещё не выполнен.

Проверены все 16 файлов `tools/release378/`, включая скрытый каталог шаблонов
`template/.github`. База рабочего checkout —
`79abb89590eadef0f6c0f891e0c505cdfb168b77`; ветка `release/natro-3.7.8`.
Сравнение выполнено с `tools/release377/` и опубликованными helpers из
`docs/releases/3.7.7/`. Точные пути, SHA-256 и размеры входов сохранены в
[tooling-review.json](tooling-review.json).

## Найденный и устранённый дефект

Первоначальный `verification/download_public_source.py` сохранял точный URL
архива 3.7.7. Правильный URL 3.7.8 отклонялся до обращения к сети: независимый
запуск завершился с кодом 1 на проверке URL и не создал файлов. Поэтому первоначальная
подготовка не могла пройти заявленный public source readback 3.7.8.

Автор инструмента исправил URL, User-Agent и описание на 3.7.8. Проверяющий
повторно прочитал diff и независимо выполнил два новых синтетических метода:

- URL 3.7.8 принимается, URL 3.7.7 отклоняется до создания сетевого клиента.
- Неверные размер и SHA-256 отклоняются, частичный файл очищается;
  существующие архив, receipt и `.part` сохраняются без перезаписи.

Результат: **2 метода PASS, 0 failures/errors/skipped**, сеть подменена тестовой
реализацией. Этот запуск не добавляется к числу тестов полного CI. SHA исходной
ошибочной версии и исправленной версии сохранены в JSON; отрицательный результат
не удалён из истории review.

## Проверенные границы

| Область | Результат review |
| --- | --- |
| Identity | Natro 3.7.8 / 208021411; Navigator 30.3.0 Natro 3.7.8 / 739564655 согласованы между inputs, build, signing, summary, direct APK review и public readback. Music 8 и Helper 71 не меняются. |
| Install-over и упаковка | Предыдущая подписанная пара 3.7.7 закреплена SHA-256. Отдельный packaging baseline Navigator 3.5.8, стабильный сертификат и ограничения native payload сохранены. |
| Оркестрация | База — publisher `6b4aab5486dab0f6eba5677c1f86f08a78891fcf`. Prepare требует отдельный чистый checkout и точные source/tree, не выполняет commit/push. В рабочем runtime нет активного `.github/workflows`. |
| Source provenance | Build проверяет release branch, commit и tree; signing проверяет frozen checkout. Source verifier требует явные `--source` и `--tree`, проверяет metadata/tag/branch/receipt, каждый tracked blob/path/mode и безопасный архив. Пропуск обоих CLI аргументов независимо отклонён с кодом 2 до чтения входов. |
| TEST | Полные Android/Python suites и отказ при skipped сохранены; recount сверяет реальные XML nodes, обе копии отчётов, provenance и отдельный restore377→378 testcase. Новые helper-тесты отделены от application CI counts. |
| APK | Сохранены stable single signer, v2/v3, API28, 16KiB alignment, signed/unsigned payload equality, install-over metadata, actual DEX pair, Navigator native boundary и byte-exact handoff. |
| PUBLISH | Сохранены pinned Actions archives, source tag, draft asset byte comparison, обновление latest, anonymous updater/APK readback и отдельный полный source inventory. |
| FIELD | CI и проверки артефактов не объявляют физическую установку, ANCS или CARD на KX11 подтверждёнными. |

Дополнительные независимые статические проверки: 12 Python файлов разобраны AST;
27 прежних public readback mappings сохранены; baseline 3.5.8, сертификат и
исторический workflow fixture tree не изменены. Все 16 hashes/sizes совпали с
обновлённой manifest подготовки. `requirements.py check`: 24 модуля,
449 canonical rows, full section coverage OK.

Применены ранее прочитанные требования и prerecord
[задачи 3.7.8](../../tasks/2026-12-08-improvements-378.md):
REL-001…011/013…017, BASE-001/004/006 и связанные release/backup gates.
Новых требований, ослаблений gates и изменений runtime этим review не внесено.

Полный exact-source CI 3.7.8, независимый recount фактических CI артефактов,
signed APK review, публичное чтение выпущенных файлов и KX11 FIELD здесь
**не выполнялись** и остаются отдельными gates. Приватные ключи не читались.
