# 3.7.2: основная карточка остаётся рядом с подсказкой у поворота

06.12.2026. Ветка `release/natro-3.7.2` от
`cff90e78a37c6290159e6168b11e3979a8f23be9`; remote `release/natro-3.7.1`
сверен с этой базой. Проверенный runtime предыдущей пары — e2e830aa.
Последний опубликованный комплект — [3.7.1](../releases/3.7.1/README_RU.md).
Кандидат: Natro3.7.2/code208021405 и Navigator30.3.0 Natro3.7.2/code739564649.
Music8, Helper71 и HUD Speed Bridge не меняются.

Прямое решение пользователя записано в реестр до production изменений.
SOURCE реализован локально, независимый итоговый review PASS; commit/tree
ещё ожидаются. Полный TEST/APK/PUBLISH372 OPEN, FIELD OPEN.
[Протокол кандидата](../releases/3.7.2/README_RU.md). Прежние успешные проверки371
не считаются проверками372 и не закрывают новое требование.

## Прочитанное и граница изменения

AGENTS, requirements check24/449, COMMON/CURRENT, маршрут чтения и UPDATING;
CARD-011/017/018/019/020/025/026, MAP-017/032/033/034/040/054 и связанные gates.
Проверены все43 результата поиска CARD и13 результатов по основной карточке/
закреплению/взаимоисключению; просмотрены все24 CARD совпадения в историческом
журнале S162. Релевантные полные уточнения S275/281/282/283/286/293/306 прочитаны
в снимке `1156b8c1bf01ded5`, вместе с новой записью S324. COMMON/REL, BASE и
backup contract остаются действующими; полная история ledger не перечитывалась.

Поправка заменяет только взаимное исключение существующей основной карточки
HUD/приборки и готового изображения того же манёвра на карте из23–26.11.
При валидном актуальном source основная карточка больше не скрывается из-за
ready/unready, загрузки, выхода из viewport или повторного показа map card.
Сохранённый02.12 destination visibility guard заменяется только в этой части:
неизвестное имя destination, недопустимый schema, source/route/epoch/identity,
отсутствие оригинальных ресурсов и пользовательское отключение по-прежнему
проверяются. `hudVisible/clusterVisible=false` старого handoff producer не должны
самостоятельно скрывать актуальную основную карточку.

Оригинальное содержание и свежесть native команд, атомарная смена манёвра,
географическая привязка и собственная готовность map card сохраняются. Короткий
знак полос и полная map card у одной точки сохраняют прежнее устранение дубля;
новое разрешение совместного показа относится к основной и map карточкам.
Новую нижнюю левую карточку, стрелки по догадке и настройки не добавлять.

## Зависимости и критерии приёмки

| Область / требования | Что проверить |
|---|---|
| Основная карточка: CARD-011/017/018/019/020/026, GATE-035/041/058/060 | Producer разрешает основную карточку при ready/unready отдельно на HUD/cluster; consumer принимает актуальную legacy card несмотря на старые destination-visible flags. PrimaryVisible true/false само по себе не заменяет source validity |
| Валидность данных: CARD-011/017/018, GATE-035/041/058 | Disabled/missing/malformed source, отсутствие текущего owner, неверные schema/epoch/identity/destination, отмена/пересчёт и недоступный drawable не воскрешают старую карточку; метры и полный набор native полей продолжают обновляться |
| Постоянная геометрия: CARD-025/026, MAP-017/033/054, GATE-020/060/077 | Позиции/auto width/height/шрифты и штатные ресурсы прежние; изменение содержания обновляет actual footprint, destination readiness не сжимает/расширяет текущие metrics |
| App composition: MAP-017/032/034, GATE-018/019/026/063 | Фактически рисуемая основная карточка защищает своё место на обеих картах: HUD/cluster standalone и blue details составного элемента. Нет старого own-card exemption, скрытая карточка не блокирует карту |
| Точная защищаемая область | Outer bounds резервируются при реально рисуемом фоне/обводке; без них защищается фактическое native содержимое после availability/alpha guards. Прозрачный padding не становится препятствием. Legacy face, opaque paint и planned blink bounds сохраняют действующие правила |
| Прочие map элементы: MAP-032/034/040, GATE-018/019/026/028/063 | Optional map card обходит основную по общему placement; при нехватке места основная не исчезает и не двигается. Fixed points, valid light population и line-preserving alternative fallback прежние |
| Длительный показ: GATE-007/058 | На обоих экранах повторить ready/unready и смену metres/road/lanes; 30мин ведения, отмена/пересчёт/смена owner, возвраты из фона. Synthetic tests не заменяют FIELD |
| Версии/backup: REL-001…011/013…017, BASE-004/006, SETUI-004 | Ceiling405 и matrix335…404→405/same405/reject334,406/schema mismatch; types/defaults/materialize/explicit/effective/unknown неизменны; подписанная пара и independent public readback |

Counterfactual future expanded metrics guard371 больше не нужен для переключения
ready/unready: основная карточка не схлопывается по этому признаку. В372 защищается
текущая область values/blue details. Это изменение RAM composition, без новых prefs.
Семейство CLIP описывает iPhone clipboard, к clipping карты не относится и в scope
этой задачи не включено. Новых автомобильных IDs/команд/физических эффектов нет.

## Матрица доказательств

| Уровень | Статус / следующий шаг |
|---|---|
| SOURCE | Producer/parser и protected areas реализованы локально, независимый cross-review PASS; exact source commit/tree ожидаются |
| TEST | Targeted PASS: core Python16, F5 Python18, Android StockCard10/Diagnostics7/Backup69. Полный372 CI OPEN; частичные наборы не суммируются |
| APK | OPEN: фактические версии, package/label, stable signer/API28/v2/v3/zipalign, payload/native boundary и совместимость пары |
| PUBLISH | OPEN: опубликованный exact source, CI artifacts, signed release и independent public readback |
| FIELD | OPEN: постоянство основной карточки, актуальные метры, геометрия обеих карт,30мин стабильности, установка и физический backup/restore |

Новая политика снимает только подавление по готовности map card. Потеря источника
и потеря владельца остаются отдельными условиями; исправление destination gate не
является доказательством устранения всех причин отсутствия содержимого. Физическая
приёмка и прежние отрицательные результаты сохраняются. Crash/ANR исправление этим
scope не заявляется.


## Промежуточные целевые проверки перед source commit

Producer/parser:16 Python PASS; StockManeuverCardState10 и диагностика7 Android
PASS. Проверяются циклы готовности, legacy destination flags и сохранение source/
epoch/identity/invalid guards. F5:18 Python PASS — actual painted-area replay1,
blink1, composition4, visibility recovery7, cold lease5. Paint replay удерживает
одинаковые draw inputs; readiness cycles проверяются отдельным producer/parser
набором. Это не единый end-to-end прогон и не доказательство физических пикселей.
Backup69 Android PASS с compatibility ceiling405. Новые persistent prefs/roots/
defaults не добавлены. Полный exact-source CI, actual APK/signing/public readback
и FIELD остаются OPEN. Final source review PASS; runtime commit/tree ещё не присвоены.
