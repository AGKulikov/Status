# CARD 3.7.5 — независимый review источника и истории текстур

Область: изменения `StockManeuverCommands.MapCard`, `StockTurnTextures` и их
regression/integration fixtures. Reviewer не автор этого production slice и его
не меняет. Собственная правка reviewer в `PrimaryTurnObserver` исключена из этого
review; её и отдельный pixel matcher проверяют другие участники. База `cb48b48`,
ветка `release/natro-3.7.5`; remote/publication и полный APK/CI ведёт release owner.

Перед review прочитаны AGENTS, COMMON, CURRENT, routing, CARD module, связанные
MAP-017/032/033/034/054, NAV-003/012/019, GATE-035/041/058/060, native-command
спецификация, checkpoints 373/375 и отрицательный extended FIELD374. Requirements
check: 24 modules / 449 rows PASS; редакция `70295499f12785f6`. Поиск CARD/источник/
привязка/поколение/манёвр: просмотрены все 130 section snippets; профильный поиск
CARD-026/structural/SOURCE_COMMAND_UNAVAILABLE/reacquisition: 14 snippets. Полностью
прочитаны актуальные S324/S334/S335. Поиск не заявляется полным чтением всей истории.

| Связь | Проверяемый инвариант | Текущий результат |
|---|---|---|
| CARD-011/017/018/026; GATE-035/041/058 | Новый unique pixel proof после semantic restoration; никакого восстановления прежнего proof, подмены owner/route/identity или старых метров | SOURCE REVIEW PASS; targeted 25 PASS, baseline failures воспроизведены |
| CARD-019/020; MAP-033/054; GATE-060 | Оригинальные pixels/resources; styling, destination policy и географические точки не меняются | Scope сохранён; FIELD OPEN |
| NAV-003/012/019 | Пассивное наблюдение, без дополнительного Guidance или изменения lifecycle карты; ограниченные память/CPU | Смешанная raw/history память, TTL, capacity и locking независимо проверены |
| DIAG | Только bounded source token/generation/field masks, без road/sign text, identity, coordinates/pixels | PASS: ≤8 source tuples, накопленный bit mask, gate 2 секунды |
| REL-008/011/014 | Искусственные fixtures, без native APK/decompile в Git; различать reproduction и причину FIELD | Причина конкретного FIELD setter остаётся OPEN |

## Найденное при review

Первая редакция375 предпочитала удалять unbound source при заполнении восьми
слотов, но при восьми bound sources всё ещё удаляла первый live owner. Независимый
replay создаёт восемь свежих привязок и затем лишь регистрирует девятый native view:
доступный первый источник исчезает до каких-либо новых proof. Проверка
`all-bound capacity cannot evict live first owner merely to register ninth source`
падает. Автор и release owner согласовали исправление: защищать выбранный текущий
источник каждого окна; при наличии overlap bindings допускается вытеснить невыбранный.
При отсутствии безопасного места регистрация отклоняется без вмешательства в native
callback; такой насыщенный случай из восьми выбранных окон не возникает у текущего
единственного production primary-window caller. Автоматическое возвращение старых
отклонённых/вытесненных proxies не добавлялось.

Итоговый independent replay восьми выбранных окон теперь PASS. Новый regression
автора проверяет достижимую конфигурацию восьми overlapping bindings одного окна:
последний свежий native command снова выбирает первый зарегистрированный owner,
девятый view вытесняет только невыбранный source. После смены maneuver identity
девятый источник может стать текущим только по новому точному proof. Замечание закрыто.

## Уже проверенное независимо

Три профильных набора после review fix: 12 command freshness + 12 full source
integration + 1 native factory/lifecycle test, всего 25/25 PASS за 7.527 секунды.
До дополнительной capacity regression было 24/24 PASS за 6.913 секунды. Первое окружение запуска
не имело JSON_JAR/javac launcher; это не кодовый failure. После указания имеющегося
org.json и Java compiler launcher наборы выполнены без пропусков.

Дополнительный replay с настоящими двумя изменёнными production classes проверил:

- Общий бюджет `Capture.preceding` + `Source.reacquisition` при текстурах 512×512,
  нескольких sources и переходах capture → structural reset → capture: не более
  512 KiPixels, не более двух исторических ссылок на source, registry/captures ≤8.
- Исходный `retiredAtMs` сохраняется после raw rekey → обычной capture history →
  повторного structural reset. Старый bitmap исчезает через исходные 900 мс,
  более новый остаётся до своего собственного срока.

Обе stress проверки PASS до и после capacity review fix. Вместе с исправленным
all-bound case дополнительные независимые replays дают 3/3 PASS. В отдельной
компиляции именно baseline `cb48b48` с текущими synthetic fixtures независимо
воспроизведены оба исходных failures: отсутствующий raw candidate после восстановления
структуры и удаление живого источника на восьмом unrelated view. Это воспроизведение
действительного дефекта выбранной последовательности native calls, а не доказательство
точной последовательности в логе FIELD374.

Full PixelCopy integration проходит A → B → A pooled view: другая дорога с той же
стрелкой не может пользоваться старым proof; возвращение A требует нового уникального
pixel match; одинаковые pixels у двух route points отклоняются. Поля structural key
сравниваются точно, а не по hash. Malformed image/lanes/signs/road остаются unavailable
до последующей валидной команды. Старый proof не получает новую generation. Новый
acquisition wrapper хранит те же native bitmap/provider/payload; текущие метры идут
из свежей команды связанного owner после нового proof. Route/identity/window/owner
replacement и expiry/recycled bitmap guards сохранены.

Память: дополнительные raw/history references совместно ограничены 512 KiPixels,
двумя историческими записями на source и исходными 900 мс; это не лимит всей памяти
current captures/binding proof, уже существовавших до375. Pixel buffers не копируются
ради rekey; создаётся один небольшой acquisition wrapper на generation. Источники,
captures и bindings ограничены восемью. Source держит native view/window/proxy слабыми
ссылками; удалённый proxy больше не может вставить orphan capture. Сортировка имеет
конечный малый набор. Class monitor предшествует MapCard monitor; `observe` освобождает
MapCard monitor до `observedCommand`, обратного нового порядка захвата не найдено.
Новых IO, таймеров, native render/capture вызовов или UI policy не добавлено.

## Проверенная редакция

| Файл | SHA-256 |
|---|---|
| `StockManeuverCommands.java` | `8c2bd11d2f7160b50646fb2057d6f038f3868f7fa61f8c3a0cd8d2d9578867be` |
| `StockTurnTextures.java` | `566629ec35e762202b0dcac5542783249afca89838b65284cc9dc7f2596e3a04` |
| `test_turn_command_freshness.py` | `94e34f55fd1f7d55349b37f8c226708e2f921b8539b3ec1424cf59b9a29fb17b` |
| `test_turn_card_source_integration.py` | `d7b017dea275d01d249095094249597c67ced9dd8ce5b121af9c46b5efd85698` |
| `test_stock_turn_textures.py` | `a6207fe67d3311f1c05cdc727c4270dca3204e2748a2d53c01d88575eea202e6` |

**SOURCE REVIEW PASS в указанной области.** `git diff --check` PASS. Полный release
TEST/APK/PUBLISH проверяется отдельно. FIELD остаётся OPEN: исходный журнал не
содержит конкретного structural setter и raw pixels, sampling не измеряет физический
gap. Непрерывность карточки на обоих дисплеях и отсутствие неверного соседнего манёвра
проверяются на совместимой паре в автомобиле; локальные replays этого не заменяют.
