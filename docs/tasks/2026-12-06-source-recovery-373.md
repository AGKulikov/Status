# 3.7.3 — восстановление источника и устойчивость карты

06.12.2026 пользователь поручил «Доделывай все»: разрешены исправления и выпуск
по итогам [FIELD 3.7.2](../diagnostics/PRIMARY_CARD_FIELD_3_7_2_2026_12_06_RU.md).
Эта запись создана до production edits. Новых канонических требований нет;
политика постоянной основной карточки CARD-026 от 06.12 не заменяется.

## База и область

Рабочая ветка `release/natro-3.7.3`, исходный чистый HEAD
`c82871285e2c78d581b366b145bcecb14b6546a1` совпадает с проверенной удалённой
`release/natro-3.7.2`. Requirements check PASS: 24 модуля / 449 строк,
редакция `6c8ac0818b07160f`. Прочитаны AGENTS/COMMON/CURRENT/routing и текущий
checkpoint FIELD372; прежние CARD/MAP/DIAG поправки сохраняются. Повторный поиск
CARD-026/COMMAND_PENDING/primary proof/размещения/ANCS-006 дал 32 раздела;
все snippets просмотрены. Профильные исполнители прочитали относящиеся к своим
изменениям полные строки, историю и зависимости до правок; фактическое чтение
и конкретный финальный scope записаны ниже, не подменяются поисковой выдачей.
REL и BASE прочитаны полностью; неизменённые правила подписи/пары/платформы
сохранены. [Протокол кандидата](../releases/3.7.3/README_RU.md) и
[матрица](../releases/3.7.3/acceptance-summary.md) ведутся по фактическим результатам.

Кандидат: Natro 3.7.3 / 208021406 и Navigator 3.7.3 / 739564650. Music8,
Helper71 и HUD Speed Bridge прежние. Source/owner, turn proof и общая композиция
проверяются отдельно: диагностическая потеря proof не доказывает отсутствие
штатной карточки, а временная корреляция не доказывает пропуск callback.

| IDs / связи | Разрешённая работа и обязательный критерий |
|---|---|
| CARD-011/017/018/019/020/026; MAP-033/054; GATE-035/041/058/060 | Восстановление полного native состояния точного owner после canonical reset; проверить команду до/после reconcile, pending owner рядом с complete, route/identity/presenter/source age. Нельзя соединять старую стрелку с новыми данными или обходить reset |
| CARD-026; MAP-017/020/032/033/034/037/038/039/040/055/060/062/066/067/070/071; GATE-019/020/026/063/099/109 | Проверить source proof stability, весь порядок слоёв и размещение HUD/cluster, actual/pending footprint, app masks, generation/resize/teardown. Валидная основная карточка остаётся; optional turn card дополнительна. MAP-040, точные точки камер/курсора/финиша, пользовательская геометрия и настройки сохраняются |
| DIAG-001…004/007/008/009; ANCS-003/006/013/015; NATRO-031; NAV-019/020/021 | Ограниченная диагностика reset/owner/setter/proof и композиции. Health/ANCS доработка только при конкретном подтверждённом пробеле или дефекте, с отдельным regression. Не менять radio/sole-owner/ATT/teardown и native UI по гипотезе; новый crash/ANR не заявлен |
| GATE-007/058/060/061/096; REL-011/014 | Тесты реального production dataflow и отрицательных случаев; физическая синхронность основного экрана/HUD/приборки, 30 минут и ANCS delivery проверяются отдельно. Ответ пользователя о сравнении экранов — UNKNOWN |
| REL-001…017; BASE-004/006; SETUI/backup | Exact public source, полный CI, стабильная подпись, реальные APK пары/API/capabilities и anonymous readback. Review полного backup-контракта перед bump migration ceiling405→406; старые/unknown данные сохраняются. Новые persistent owners/настройки требуют отдельной регистрации |

Не ослабляются epoch/identity/freshness/resource guards и пользовательское
отключение. Не добавляется нижняя левая дублирующая карточка, собственные стрелки,
второй native presenter или скрытое управление автомобилем. Первоначальное
получение достоверной связи и дальнейшее обновление native данных — разные стадии.

## Состояние и передача

SOURCE implemented / READY_FOR_FREEZE; targeted TEST PARTIAL. Полный
exact-source TEST/CI, APK, PUBLISH и FIELD OPEN; commit/tree ещё не зафиксированы.
Последняя опубликованная пара — 3.7.2. Публичные документы содержат технические
выводы/синтетические проверки, без сырых журналов и частной provenance.
Перед freeze: отчёт каждого owner, независимый review, весь затронутый scope/gates,
requirements build/check, storage inventory при изменении owners, links/diff/privacy.
Перед выдачей: exact source/tree, тесты, подписанная пара и remote readback.
Ни будущая публикация, ни аппаратная приёмка этой предварительной записью не заявлены.

## Уточнение состава и промежуточные доказательства

- CARD: воспроизведено, что новый pending owner мог затенять уже полный owner.
  Исправляется выбор только уже привязанного к той же identity свежего состояния;
  добавлена ограниченная хронология setter/reset/selection. Core targeted24 PASS,
  независимый review PASS. Canonical reconcile/reset не изменяется.
  В проверенном native API нет безопасного пассивного getter полного состояния;
  случай reset без новой полной команды остаётся OPEN. Вызов `setView` ради replay
  и перенос старого cache не приняты. Причина конкретных долгих FIELD gaps не доказана.
- Observer: baseline replay воспроизвёл рассогласование нового worldToScreen с
  предыдущим GPU-кадром PixelCopy. Дополнительный geometry-only контекст предыдущего
  завершённого capture ограничен 900 мс и движением до 24 px; принятие требует
  точных пикселей нового capture и проверки всех конкурирующих turns. Proof TTL
  1500 мс, два подтверждённых отсутствия и очистка reset/owner/passed сохранены.
  Одиннадцать новых replay cases (10geometry+1diagnostic failure) и targeted35
  PASS; независимый observer/composition review PASS. Reviewer17 входит в35.
- Composition: bounded accepted/rejected generation/revision/size/clip, число/hash
  прямоугольников и первые четыре координаты, applied-mask count; не чаще 1/2с,
  без GPS/изображений. Проверяется полный placement lifecycle, не вводится новая
  политика UI. Cluster telemetry раздельно считает standalone/composite карточки;
  это диагностика, не изменение рисования. App-targeted31 PASS после painted-only
  footprint fix; прежние30 до этой правки сохранены. Первая попытка27 имела одну ошибку fixture:
  route summary штатно отключает maneuver details, поэтому ожидание dispatch1
  было неверным. Исправлен fixture, затем добавлены3journal cases; production
  ради этой ошибки не менялся, первоначальный неуспешный результат сохранён.
- Health: ранняя очередь phone journal могла исполняться до `initialize`, терять
  запись при null context и увеличивать disk failure без дисковой операции.
  Исправлена активация ограниченной очереди; добавлены только operation/class/
  elapsed последней ошибки без message/path/payload. Async IO сохранён; новых
  settings/roots/schema нет. Пользователь уточнил, что Helper не был запущен
  или открыт: отсутствие Helper ожидаемо, ANCS с работающим Helper не проверен.
  ANCS transport/radio/ATT и Helper71/Music8 не меняются; status133 не объявлен исправленным.
- Backup: contract не изменён, ceiling405→406;335…405→406/same406/reject334/407/schema
  сохраняют byte-preservation/explicit/effective/unknown. Focused health/migration
  v2:88 PASS (70migration+6queue+11incident+1startup). Первая совместная попытка
  содержала один startup fixture failure из-за общего static state; изоляция
  исправлена, неудачная попытка сохранена. Это не полный release CI.
- Release preparation:48 staging/startup PASS,29 evidence +6 summary отрицательных
  случаев PASS,32 actual previous-APK API declarations PASS, inventory101 PASS.
  Счётчики наборов пересекаются; суммарное число тестов кандидата не выводится.

Core review также воспроизвёл sticky-invalid: одна ошибка decode оставляла всё
состояние invalid навсегда. Исправление четырёх отдельных invalid bits для полного
maneuver+aux, lanes, signs и following очищает только успешно заменённое поле;
onChanged ничего не восстанавливает. Latest full attempt, включая decode failure,
сохраняет приоритет; обойти pending можно только ранее bound exact-current свежим
owner при обоих primaryVisible. Четыре behavioral regressions на baseline FAIL,
на кандидате PASS в составе24 (18commands+6freshness), независимо повторённых
reviewer. Полный безопасный replay после reset по-прежнему не реализован.

Core owner подтвердил полное профильное чтение:157 search snippets, CARD S149/S150,
native-command спецификация, MAP-033/054, GATE-035/041/058/060, proof bounds
S281/S282, текущая замена S324 и разрешение S327 редакции `65b821ce522a8e15`,
датированные определения DIAG. Это чтение относится к core scope, не к всему проекту.

До общего freeze выявлены ещё два адресных случая. MAP-017/033/034/054 и прежние
GATE-019/026/060: прозрачное зарезервированное icon-space без изображения в
cluster NAVIGATION_INFO ошибочно занимало место в app mask. Baseline regression
FAIL; исправление должно защищать только фактически нарисованный фон либо
непустой aspect-fit bitmap target, сохраняя metrics/user layout. Baseline1 FAIL,
candidate31 PASS; независимый CODE review PASS.
В новом composition reporter обнаружен reentrant disconnect до commit маски:
diagnostic report переносится после commit и изолируется от throw, с реальными
teardown/throw regression. Финальный review обоих изменений PASS; reporter и
observer сохраняют действительное состояние при отказе новой диагностики.

Root проверил app collector/publisher и generic/non-nav/explicit-nav routing;
navigation owner проверил порядок app/cursor → fixed camera/destination/events →
bumps/TSR → retained lights → primary/lanes → live lights → alternatives.
Общая физическая приёмка или полная инвентаризация всех исходников не заявляется.
Navigation owner прочитал условия exact proof/capture от20.11, scope371,
постоянную primary policy от06.12, DIAG04/09.10, относящиеся CARD/MAP/GATE строки,
исследование texture race20.11 и порядок слоёв/ручного режима2.6.9. Broad search
с посторонними mappings использовался только для discovery, не как полный аудит.

### Дополнение до production правки: отдельная стрелка приборки

Root подтвердил прежнее нарушение CARD-013/017: live `NAV_MANEUVER_ARROW`
использовал semantic fallback, а при включённых, но недоступных native commands
мог брать legacy bitmap. Разрешена узкая parity-правка со штатным HUD drawManeuver:
live показывает только допустимый исходный знак; недоступный актуальный command
не подменяется старым bitmap или собственной стрелкой. Semantic preview редактора
сохраняется; отдельный LANES и пользовательская компоновка не меняются.
Действуют GATE-041/058/064 и CLUSTER-025, source/identity/epoch/resource guards;
независимый каталог стрелки использует тот же атомарный snapshot. Новых ID нет.
До правки root прочитал полные CARD-013/017, уточнение оригинальных знаков
05.09 и соответствующий historical passage, все38 search snippets; отмены правила
не найдено. Baseline17tests/3FAIL воспроизвели live semantic, недопустимый legacy fallback
и слишком широкую защиту bitmap. Пять новых cases PASS в final app36; независимый
CODE review PASS. Editor preview, допустимые native/legacy и actual aspect-fit
footprint проверены; runtime scope этой добавки завершён.
App owner дополнительно прочитал52 snippets редакции `74e8e48799c42871`,
CARD-011/013/017, датированные запреты04.09/команды05.09 и совместимость ресурсов
02.12, CLUSTER-025/GATE-064 и различие отдельного NAV_LANES. Узкая защита области
исходного legacy bitmap также использует actual aspect-fit helper; геометрия не меняется.

## Итог перед commit

SOURCE implemented / READY_FOR_FREEZE: все затронутые production slices прошли
независимый review. Targeted core24, observer/composition35, app36 и
health/migration88 PASS; пересекающиеся наборы не суммируются. App36 =17actual
view+7diagnostics+3journal+9state; прежние31/30 относятся к более ранним этапам.
Полный exact-source TEST/CI, APK/PUBLISH и аппаратные FIELD ещё OPEN. Случай
reset без новой native команды не объявлен исправленным. Новые изменения
после source freeze требуют отдельной проверки; документационный closeout
продолжится по фактическим release receipts.

## Первый полный прогон после публикации исходников

Public source `2ad8fdb1d1c46a9f2fd57c8be8ffb11aee126ce3`, tree
`57425395dbf81de3deb723e55d1df3b60a4444b7` побайтно совпал с frozen local
`8397649f92be0d4bbb2b6ef772ec4525935c72dd`. Исходники опубликованы; это не APK-релиз.
Первый полный Android:2840 tests,0failures/errors/skips PASS. Navigator javac/D8
и7static gates PASS. Первый полный Python:466tests/1failure/0errors/0skips;
`test_persistent_card_areas` не скомпилировал Cluster fixture без добавленного
`compositeCommandLayout`. Неудачная попытка сохранена, не подменяется успехом.

Исправлен только fixture: import/instance и javac dependency реального
ManeuverCardLayoutState (4insertions/1deletion); все прежние assertions сохранены.
Изолированный test1/1 PASS, exit0; SHA256 fixture
`c71b78ca1ba0f0f6dd9f4fe14b4635d23049131107557ea346cb691238f808ff`.
Production не меняется. Полный повторный Python, exact-source CI, APK/PUBLISH
выпуска и FIELD OPEN; targeted retry не закрывает полный TEST. Следующий source
commit для fixture/docs будет указан после публикации, initial public source выше
остаётся provenance первой попытки.

## Exact public source, CI и подписанная пара

Final public source `57d9b57c3e939b7bd46e00c0e3ee10e4aba64457`, tree
`57311630e7051f0a77f8e8160290de0ce18cd765` совпал с local followup
`9b229ef87d4ae9737f04830748b4008ad9240d1f`. Полный local Python retry466PASS,
0failures/errors/skips; initial466/1failure выше сохранён. Android production/tests
не менялись; local2840/534XML PASS. SOURCE PASS.

CI47681056169/attempt1 SUCCESS: exact source,2840Android/534XML и466Python,
0failures/errors/skips. Orchestrator f230e920c569f28caaaf94781912b2098c76acce /
tree4af3ea1c06b78155e72671c70f1ab23ede631d8f.
[CI review](../releases/3.7.3/independent-ci-artifact-review.json) и
[независимый повторный пересчёт](../releases/3.7.3/independent-ci-verification.json).
TEST PASS заменяет прежние full TEST/CI OPEN, не FIELD.

[APK verification](../releases/3.7.3/independent-apk-verification.json),
[native DEX/API review](../releases/3.7.3/independent-native-verification.json) и
[summary](../releases/3.7.3/verification-summary.json): APK PASS.
Natro SHA256293fc654ecdc680bbd7a5d113eff92cc407f97415c85fda4054d8ac99a05f26d,
Navigator6a7870db31a7a56ecc17cc86acbd39bda52783a1ae00e7f3e35bd5faeff92834.
Прежний signer/API28/v2/v3/zipalign, exact payload/native boundary,32API declarations,
11actual signed DEX pair paths и explicit pairRequired PASS. Один ad-hoc native
review harness ожидал report вместо record/hash: исправлен только harness после
чтения неизменённых source/APK, receipt сохраняет это.

Publisher4f971de4a83523392a29034d0e65b782027d6f91/tree25f780126a61d2792570dc4327f08aa56f0d560a,
run47682372543: PUBLISH ожидает actual metadata и независимый anonymous readback.
FIELD остаётся OPEN, включая reset без нового setter,40/86с source gaps,
физическую композицию/метры/30мин и ANCS с работающим Helper.

## Выпуск и независимое чтение публичных файлов

Publisher47682372543 SUCCESS; release471411619/tag natro-v3.7.3 опубликован
06.12.2026 в21:01МСК, tag/latest57d9b57.
[Publisher receipt](../releases/3.7.3/publisher-public-channel-verification.json)
и [повторный anonymous readback](../releases/3.7.3/independent-public-channel-verification.json)
в21:05:40МСК подтвердили actual APK bytes/hash/package/version/cert/API28/v2/v3
и updater47/19, targets совпадают. [Inventory](../releases/3.7.3/independent-public-inventory-verification.json):
14assets/13checksums, sourcearchive4983blobs/modes exacttree. PUBLISH PASS.

Итог SOURCE/TEST/APK/PUBLISH PASS заменяет прежние подготовительные OPEN выше;
FIELD остаётся OPEN. [Provenance](../releases/3.7.3/provenance.json) связывает
source/CI/signed/publisher/readback. Этот docs closeout подготовлен отдельно от
замороженного runtime; его Git publication/readback выполняются root отдельно.
