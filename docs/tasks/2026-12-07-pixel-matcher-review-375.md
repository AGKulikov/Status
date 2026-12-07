# 3.7.5 — независимый review ограниченной проверки краёв текстуры

07.12.2026. Проверен замороженный `StockTurnPixelMatcher` и конечные профильные
тесты автора. Reviewer не менял production или тесты репозитория. База
`cb48b4825a9061cbca5961ed9981f7f11accf88c`, ветка `release/natro-3.7.5`.
Read-only remote check: `release/natro-3.7.4` =
`248074de8a972e59f54b96952a6691f0832cafb5`; удалённой375 на момент review нет.
Публикация всего выпуска ведётся отдельно root.

AGENTS, COMMON, CURRENT, routing, CARD/MAP и применимые GATE прочитаны.
Requirements check: 24 modules / 449 canonical rows PASS, revision
`70295499f12785f6`. Поиск CARD/пиксел/текстур/дробн/непрозрач просмотрен на всех
страницах110 sections. Применимы S150/S275/S281/S282/S283/S286/S324/S329/S333/
S334/S335 этой редакции, спецификация штатных команд и checkpoints
[proof](2026-12-07-card-proof-375.md),
[исследования/реализации](2026-12-07-card-proof-review-375.md).
Прочие результаты о QNX, музыке и выпуске не расширяют этот matcher-only scope.

## Результат review

**SOURCE REVIEW PASS**. Блокирующих ошибок в указанном изменении не найдено.

Четыре `edges` выбираются только после успешной проверки `opaque` в том же
ограниченном обходе `prepare`, который проверял исходную текстуру ранее.
Порог64 opaque blocks гарантирует заполнение всех четырёх позиций; каждая
позиция принадлежит прямоугольнику `0..width-2`, `0..height-2`. Некоторые
позиции могут совпасть; это не влияет на корректность или верхнюю границу.
Production caller передаёт локальный массив, полученный `Bitmap.getPixels`,
а Pattern сохраняет собственную копию. Новых внешних ссылок на пиксели нет.

Каждая дополнительная проверка вызывает прежний `pixelError` с тем же sample,
фазами, alpha guard и tolerance, которые обязательны для этого alignment в
неизменённом `matchesAll`. Следовательно, полный допустимый alignment не может
быть отфильтрован. Ошибки краёв не добавляются в ranking score; порядок кандидатов
и правило tie остаются прежними. Удаление гарантированно недопустимых alignment
не может вытеснить ранее выбранный полный допустимый alignment из best4.
Это доказательство сохранения прежних принятых совпадений для неизменных входов.

Новый положительный результат всё ещё требует того же полного `matchesAll`;
текст, дистанция и все opaque neighbourhood не заменены сравнением четырёх краёв.
Общий best4 остаётся ограниченным эвристическим поиском: исправление этого
контрпримера не доказывает нахождение любого возможного совпадения и не
устанавливает причину каждого FIELD mismatch.

## Стоимость и границы

На один вызов не более9 integer positions ×25 phases ×4 дополнительных
`pixelError` = **900 дополнительных prechecks**. Interior probes по-прежнему
не более40, полный обход по-прежнему не более4. В `prepare` добавлено постоянное
число операций внутри прежнего ограниченного обхода; хранение — четыре int
в одном малом массиве на Pattern. Новый кадр, PixelCopy или таймер не создаётся.

Эта правка не меняет sweep. Отдельная уже проверенная правка шага4→3 даёт
не более81 positions на24×24 measured segment. Ограничения64 route/artwork trials,
два измеренных сегмента,512Ki pixels и900ms capture age сохранены. Совместная
верхняя граница только добавленных prechecks на полный batch:
64×2×81×900 = **9 331 200**. Это число операций, не оценка миллисекунд.
Возраст900ms не доказывает, что worker завершает такой worst case за900ms;
фактическая CPU-нагрузка и непрерывность на ECARX остаются FIELD OPEN.

## Независимая проверка

На конечных hashes выполнен полный выбранный набор:
`python -m unittest tools.tests.test_primary_turn_observer tools.tests.test_stock_turn_pixel_matcher -v`.
**6/6 methods PASS, 11.889s**. Observer исполняет реальные observer/matcher/sample
с детерминированными platform fixtures; matcher использует реальный Java source.
Новый Observer case содержит84 positive и84 ambiguity сочетания: оба направления,
X/Y/XY,4px исходный пробел и край24px, семь eighth fractions. Они не прибавляются
к числу unittest methods или к общему release CI. Два одинаковых конкурирующих
знака не создают proof. Прежние lifecycle/route/source/GPU/stale/motion cases PASS.

Reviewer независимо скомпилировал тот же direct regression с unchanged HEAD
matcher: он падает именно на `opaque boundary ... crowd out full-valid alignment`.
С конечным matcher он проходит; изменение одного внутреннего участка снова
отклоняет совпадение. Это воспроизводимый source-level дефект, не измерение поездки.

Отдельный scratch harness сравнил unchanged baseline и конечный production
matcher на6000 случаях из2000 текстур: целые/дробные фазы, query shifts,
transparent borders/holes/partial alpha и повреждения кадра. Все4025 ранее
принятых случаев приняты снова; дополнительных positives в этом корпусе0.
Для всех подготовленных Pattern проверена принадлежность каждого edge прежнему
opaque-предикату полного обхода. Это дополняет доказательство, не заменяет его
исчерпывающим перебором входов.

Копия matcher с добавленными только счётчиками вызовов в scratch дала те же
исходы; не более4 full scans, не более900 edge checks. На отдельном узнаваемом
источнике с равномерным captured фоном достигнуты ровно900 prechecks и итог false.
Этот инструментированный вариант не входит в production. `git diff --check` PASS.

## Условия фикстуры

Полный32×24 synthetic painter заполняет также последний ряд/столбец с clamped
edge и bilinear interpolation. Он не моделирует точно GPU alpha compositing и
реальные native texture edges. Ранее пропущенный край в exploratory painter
был ошибкой фикстуры; он не используется как доказательство этого исправления.
84-case тест сохраняет исходные4px gap offsets отдельно от новых24px boundary
cases. Реальных captured кадров из проблемных поездок для данного replay нет.

## Проверенные SHA-256

| Файл | SHA-256 |
|---|---|
| `navigator-mod/src/main/java/ru/natro/navigation/StockTurnPixelMatcher.java` | `b2f0a412bf1460ac0a273557262c0818a06064675421c92329eed1ed53cabb76` |
| `tools/tests/test_primary_turn_observer.py` | `e944d319cbb15df840559aff6bf5896ef9fdb59b09e90936760c41a784afb398` |
| `tools/tests/test_stock_turn_pixel_matcher.py` | `85d2937320de71119afc96018c9e186d0646ff68abc2b14328598e7e41d08ba6` |

## Закрытие scope

| Требования | Результат |
|---|---|
| CARD-011/017/018/026; GATE-035/041/058 | SOURCE REVIEW / выбранный LOCAL TEST PASS; original content, route/owner/identity и ambiguity не ослаблены. Физическая приёмка OPEN |
| CARD-019/020; MAP-033/054; GATE-018/060 | Изображение/оформление/размещение не изменяются этим matcher patch. SOURCE REVIEW PASS, FIELD OPEN |
| REL-008/011/014 | Только синтетические тестовые изображения; raw trip/native APK не добавлены. Ограничения FIELD и прошлого отрицательного результата сохранены |
| Release CI/APK/PUBLISH | Не входят в scoped review; root ведёт отдельно по exact release tree |

Новых настроек, владельцев постоянного хранения, vehicle API, native callsites
или permission нет. Полную проектную или аппаратную приёмку этот review не закрывает.
