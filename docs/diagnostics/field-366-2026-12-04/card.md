# FIELD 04.12.2026: CARD / HUD / приборка, Natro 3.6.6

Проверка только чтением. Исходники: `192842c237d2ecc3b96650a587a33f5c732e5930`,
опубликованный runtime 3.6.6 — `8d2284133d90b5cc73fc2e8636f62345f57cc3e5`.
До анализа прочитаны AGENTS, COMMON, CURRENT, checkpoint366-card, профильные
CARD/MAP/GATE и уточнения S286/S293/S306/S312/S313. Requirements check PASS:
24 модуля / 449 строк; revision `35d194fff909f3ea`. Код и Git не изменялись.
Ниже только обезличенные состояния и ссылки на строки локального архива;
тексты маршрута, координаты и identity манёвра не перенесены.

## Итог

В последнем запуске **есть активный пользовательский маршрут**, оба потребителя
принимают свежие command-card frames, а HUD проходит проверку ресурсов и реально
вызывает renderer. Зафиксированы два `DRAW SUBMITTED`, с непустым Canvas clip и
ненулевым входным alpha, вне редактора. Это существенно сильнее предыдущего
архива 03.12, где на момент экспорта был только режим карты без маршрута.

Полную аппаратную приёмку это не закрывает: пиксели HUD не подтверждены; для
приборки есть `PARSE ACCEPTED`, но отсутствуют события её CARD VISIBILITY,
RESOURCE и DRAW. Новый отказ парсера/пакета/подписи/drawable не обнаружен.
Оснований менять правила показа, handoff, оригинальные ресурсы или геометрию
по этому архиву нет. GATE-058/060 остаются открытыми.

## Граница сеанса и версии

`manifest.json:3–13`: Natro3.6.6, code208021399, session `dcd-343a`,
elapsed75027мс; debug включён, main/recorder flush завершён. Wall timestamp
экспорта соответствует 04.12.2026 08:07:35.292 МСК. Времена ниже — monotonic
elapsed журнала, а не разность wall clock.

`journal.log:4680` / `operations.log:1872`: последний runtime снова сообщает
app3.6.6. В `journal.log:4718` module3.6.6/rolemain — наблюдение startup через
`logcat_not_authenticated`, само по себе не аутентификация. Отдельное
`journal.log:4849` подтверждает аутентифицированный
Navigator и capabilities `1bfe7`, включая commands0x8000. Consumer READY далее
подтверждает доступ к штатным ресурсам подписанного установленного пакета для
проверенных кадров; точный installed Navigator versionCode в этих событиях
не опубликован и из startup module не выводится.

В архиве есть предыдущие запуски, а `operations.log` хранит более длинную
историю. Его строки дублируют соответствующие строки journal, суммировать
их как независимые события нельзя. В частности, прежние `GATED` и
`NO_CURRENT_SNAPSHOT` cluster принадлежат старым сеансам3.6.5.

| Сеанс3.6.6 | Runtime, operations | CARD-события operations | Что покрыто |
|---|---:|---:|---|
| `26b2-55fb8` | 1315 | 1, строка1331 | Только ранний HUD NAVIGATION_UNAVAILABLE |
| `2ac6-57c78` | 1390 | 17, строки1410–1631 | Inactive→ACCEPTED обоих; HUD READY/SUBMITTED |
| `df3-3739` | 1661 | 17, строки1668–1851 | Absent/stale→ACCEPTED обоих; HUD READY/SUBMITTED |
| `dcd-343a` | 1872 | 16, строки1884–1990 | Последний запуск, подробно ниже |

Ранее USER подтвердил отсутствие маршрута именно в проверявшемся запуске
FIELD3.6.5. Это утверждение не переносится на новый запуск. Новый архив также
содержит более поздние события старого сеанса `e18-32b2` с успешным HUD DRAW;
они не были доказательством в прежнем, более раннем экспорте и не относятся к
последнему запуску3.6.6.

## Последний запуск: проверенная последовательность

| Elapsed, мс | journal.log | Событие | Значение |
|---:|---:|---|---|
| 22744 | 4713 | HUD VISIBILITY NAVIGATION_UNAVAILABLE | В live пока нет доступного содержимого карточки |
| 32228 | 4849 | Authenticated Navigator, caps1bfe7 | Binder package/UID/signature admission пройден |
| 32232 | 4853–4854 | Cluster SNAPSHOT_ABSENT; HUD NO_CURRENT_SNAPSHOT | Начальное отсутствие принятого снимка; HUD reason остаётся общим |
| 32276 | 4857 | HUD NAVIGATION_UNAVAILABLE | Command contract уже присутствует, main ещё отсутствует |
| 38501 | 5012 | Cluster SNAPSHOT_STALE | Проверка свежести снимка не пройдена; не окончательный исход |
| 38847 | 5019 | HUD SOURCE_HIDDEN, epoch1 | Источник ещё передавал скрытый command frame |
| 40368 | 5074 | userActive=true, engineActive=true, freeDriveActive=false, ON_ROUTE, epoch1 | Активен пользовательский маршрут, не free drive |
| 40603 | 5084 | Cluster PARSE ACCEPTED, epoch1, generation1/revision43 | Актуальный кадр для cluster принят |
| 40676 | 5087 | HUD VISIBILITY ELIGIBLE, editor0 | Прежние guards разрешили реальное отображение |
| 40936 | 5090 | HUD RESOURCE READY, generation1/revision43 | Исходные ресурсы доступны |
| 40939 | 5091 | HUD DRAW SUBMITTED, editor0, flags3 | Renderer завершился, clip непустой, alpha>0 |
| 41149 | 5092 | HUD PARSE ACCEPTED, epoch1, generation1/revision71 | Парсер HUD подтверждён отдельно |
| 70676–71229 | 5411–5414,5417 | Оба ACCEPTED; HUD ELIGIBLE/READY/SUBMITTED | Повторное положительное наблюдение, generation210/revision210; flags3/editor0 |

Таким образом ранние absent/stale/source_hidden преодолены в этом же сеансе.
HUD SUBMITTED наблюдается при40.939с и71.029с elapsed (интервал30.090с).
Это два heartbeat-наблюдения, не доказательство непрерывности всех промежуточных
кадров, отсутствия мерцания или 30-минутной стабильности.

Ноль событий latest `ROUTE_INACTIVE`, `SCHEMA`, `ROUTE_EPOCH`, `PACKAGE`,
`DESTINATION`, `DESTINATION_HIDDEN`, `MALFORMED`, `OVERSIZE`; ноль resource
`PACKAGE_UNAVAILABLE`, `UNTRUSTED_PACKAGE`, `MISSING_DRAWABLE`, `RESOURCE_ERROR`.
Отсутствие отдельных событий ограничено bounded/decimated журналом, а READY
и SUBMITTED являются положительным свидетельством именно для записанных кадров.

## Что именно подтверждает исходный код

- `StockManeuverCardState.java:94–115`: ACCEPTED проходит routeActive,
  schema1, routeEpoch, source visible, exact package, destination visibility и
  структуру/лимиты конструктора. Числового versionCode gate нет.
- `NavigationBridgeCallerVerifier.java:13–33` и
  `NavigationHudEndpointService.java:512,656`: аутентификация проверяет
  отправителя по UID, точному пакету и общей подписи. Она не выводится из
  простого присутствия startup logcat.
- `StockManeuverResources.java:34–91`: READY использует подписанный пакет и
  фактические drawable. `StockManeuverCardRenderer.java:33–38,53–59,150`
  выдаёт SUBMITTED после завершения полной отрисовки и восстановления Canvas;
  `ManeuverCardDiagnostics.java:53–57` определяет flags3 как clip+alpha.
- `HudCanvasView.java:371–404`: NAVIGATION_UNAVAILABLE — первый фактический
  отказ прежнего ordered guard, а ELIGIBLE — разрешение этого guard. `enabled`
  в payload — состояние command contract, а не отдельный переключатель виджета.
- `InstrumentClusterView.java:514–526`: cluster SNAPSHOT_STALE означает
  отказ прежнего freshness predicate, затем ACCEPTED снимает reject.
  `:602–610` пишет VISIBILITY только при обходе элемента NAV_MANEUVER_CARD;
  приём данных сам по себе не доказывает наличие/рисование этого элемента.
- `ManeuverCardDiagnosticGate.java:5–30`: 8 слотов, minimum2с, heartbeat30с.
  Большой `suppressed` — число подавленных диагностических вызовов, не число
  потерянных кадров и не ошибки renderer. Generation/revision не сбрасывают
  dedup. Поэтому PARSE может попасть в журнал после DRAW другого stage; это
  не доказывает нарушение порядка исполнения. PARSE содержит настоящий epoch,
  остальные stages намеренно записывают epoch0 (`ManeuverCardDiagnostics:43–57`),
  что не означает сброс маршрута при рисовании.

Пути перечисленных Java-классов — соответственно `app/src/main/java/dezz/status/widget/`
в подпапках navigation, hud, instrument. Сверка выполнена на указанном HEAD.

## Source frame и handoff

`NavigatorStatePublisher.java:675–684,843–850` использует NaviKit.route() как
пользовательский маршрут, отличая automotive/free-drive route. Поэтому
`journal.log:5074` достаточно, чтобы не задавать повторный вопрос о наличии
маршрута в этом запуске.

`journal.log:5078,5106,5331,5344`: producer сообщает current=true, но
hud_matches=false и cluster_matches=false; source меняется fixed_command ↔
route_balloon. Identity намеренно не перенесена в этот отчёт.
Одновременно отдельные карты достигают `replacement_ready=true`:
`journal.log:5115–5116` при42153/42189мс и `:5341–5342` при65462мс.
Наличие готового map balloon не доказывает совпадение с текущей основной
карточкой. `ManeuverDestinationVisibility.java:20–33` скрывает карточку
индивидуально только при точном current identity match;
`LaneGuidanceMapLayer.java:204–223` сообщает свою readiness отдельно.
Сохранённая HUD-карточка при false matches соответствует CARD-026. Доказательств,
что именно эту карточку следовало скрыть, здесь нет; успешный переход для одного
и того же манёвра всё ещё требует отдельной проверки.

Route-events `journal.log:4890,4892,4899,4923,4932,5007–5008,5017–5018`
имеют unavailable0 и first_failure=none. Hidden/camera_replacements — отдельные
категории штатного отбора, не evidence отсутствующих drawable карточки. Для
latest navigation-runtime/card каналов нет WARN/ERROR; это не исключает
неинструментированные проблемы карты.

## Ограничения и следующий шаг

1. **CARD runtime fix сейчас не доказан.** Оставить существующие parser/resource/
   handoff guards, стиль и размещение. Точность новых startup reasons в поле
   подтверждена: отсутствующий и stale cluster снимки различимы, HUD вместо
   общего GATED указывает NAVIGATION_UNAVAILABLE.
2. **Физическая приборка и handoff OPEN.** Для приборки последние кадры приняты,
   но текущая запись не показывает CARD visibility/resource/draw. Состояние
   общей instrument window `visible/drawn` не заменяет свидетельство о конкретной
   карточке. При жалобе на отсутствие карточки нужен конкретный экран/момент и
   его конфигурация или визуальная сверка; молчание журнала не доказывает,
   что элемент выключен. Возможное следующее диагностическое уточнение —
   bounded сведения о наличии CARD-элемента в активной конфигурации и выполнении
   его draw loop, если визуальный симптом подтвердится; здесь это не реализовано.
3. **Пиксели OPEN.** Все consumer события честно содержат
   physical_pixels=unverified. Map surface startup/transparent samples относятся
   к другой поверхности и разбираются в `navigation.md`; их нельзя использовать
   как доказательство отсутствия либо успешного показа Canvas-карточки.
4. **Ограниченный экспорт.** `manifest.json:12–13`: foreign flush не запрошен,
   у journal repaired_tails1/discarded3054bytes, но writer/disk/drop failures0;
   потерянный частичный хвост не восстанавливается. `observations.txt:52,54`
   уже содержит elapsed77900/78118, позднее manifest75027: каналы снимались
   неатомарно. Поэтому отсутствие события не превращается в гарантию.

Это диагностический FIELD progress для активного маршрута, не полная визуальная
приёмка CARD-017/018/020/026 и GATE-058/060. Runtime/test/APK/publish остаются
результатами выпущенной3.6.6; новых изменений и тестовых прогонов в этом разборе нет.
