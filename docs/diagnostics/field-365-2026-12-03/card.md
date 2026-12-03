# BLUECARD — разбор журнала 03.12.2026

## Вывод

Новый архив **не подтверждает новую блокировку таблички по версии, пакету,
подписи или drawable**. Наблюдаемый путь останавливается раньше этих проверок:
HUD получает `ROUTE_INACTIVE`, producer сообщает `userActive=false`, `epoch=0`.
Позже двигатель входит в `freeDriveActive=true`; это не пользовательский маршрут,
даже при `status=ON_ROUTE`. Отсутствие маршрутной карточки в этом состоянии
соответствует действующему source. Пользователь03.12.2026 прямо подтвердил: в последнем запуске была просто карта,
без активного маршрута. USER-свидетельство согласуется с журналом; расхождение
с экраном в этом сценарии не установлено.

Ни принятого native command frame, ни доступности ресурсов, ни Canvas submission
в этом архиве нет. Проверка синей карточки на активном маршруте остаётся OPEN;
объявлять её исправленной или снова сломанной по этому запуску нельзя.

## Область и происхождение

- Анализ только, runtime не изменялся. Source checkout
  `038d953e2f01df9300e96b307d56e4cebbd3b618`, release/natro-3.6.5;
  remote подтверждён основным исполнителем. Runtime опубликованной пары:
  `dcf17df9e51081f3e5c6fcfbb426a71f507f2726`.
- Прочитаны AGENTS, COMMON, CURRENT, модульный указатель, checkpoint 365-card,
  CARD-017/018/020/026, MAP-033/054, GATE-058/060, изменения S286/S293/S306/S310.
  Поиск CARD-017/018/026/maneuver-consumer: все 25 snippets; дополнительный поиск
  freeDrive/«свободн»: все 10 snippets. Не относящиеся к карточке свободные места
  файлов, окна и размещение альтернатив не интерпретируются как правило free drive.
  requirements check PASS: 24 модуля, 449 строк, revision `2de5e70dcb1ccb29`.
- Вход: `diagnostics-2026-12-03/`. SHA256 `manifest.json`:
  `d9d497c7951d85d88fb884c62959c008379ff40741e784d50046a7b58e7f9e1c`;
  `journal.log`: `58b4361fd6a2b7c072b6d83be11202ce2aea14aaf08ace65ce34378e2f2aa04b`;
  `operations.log`: `a54da8a656274978dd6a3af3c59a5e6175a79eead4acb88376f44c0f521bd5f1`.
  Ниже номера строк исходных файлов, без копирования raw route/координат/текстов.
- Manifest: Natro 3.6.5/code208021398, session `e18-32b2`, debug=true;
  snapshot при elapsed66.004 с. Каналы снимаются не атомарно: последний consumer
  в operations имеет elapsed68.173 с. Это не следует считать нарушением часов.

## Последний boot отдельно от истории

| Сессия | Runtime и время журнала, МСК | Роль в анализе |
|---|---|---|
| `df6-30b6` | Natro3.6.4, 03.12 18:03:18; operations:619 | До обновления; updater проверяет Navigator3.6.5 в journal:1074/1077, но скачанная metadata сама по себе не доказывает установку |
| `6bf8-3a00f`, `7042-3beb0` | Natro3.6.5, 18:07:01 и 18:07:08; operations:744/854 | Постобновлённые процессы в прежнем boot, elapsed241/248с |
| `e63-395d` | Natro3.6.5, 18:10:03; operations:1027 | Предыдущий новый boot, elapsed23.642с |
| **`e18-32b2`** | **Natro3.6.5, 18:11:19; operations:1517** | **Последний boot, соответствует manifest; elapsed22.204с при включении журнала** |

Старые записи3.6.4 от02.12 в operations:2/134/285 также сохранены; они не относятся
к последнему запуску. Номер module=3.6.5 виден у последнего Navigator в journal:5081
(passport) и5103 (main). Это подтверждает исполняемый startup-код мода3.6.5;
startup transport обозначен как logcat_not_authenticated. Дополнительно journal:5224
фиксирует **authenticated Navigator session**, capabilities=`1bfe7`, включающий
`CAP_MANEUVER_COMMANDS=0x8000`. По source `NavigationBridgeCallerVerifier.java:13`
проверяются UID, точный пакет `ru.yandex.yandexnavi` и подпись Natro; endpoint
`NavigationHudEndpointService.java:512/656` применяет эту границу до сообщения.
Это реальное свидетельство распознавания bridge-пакета/подписи, но не проверка
каждого card drawable и не аутентификация строк startup logcat.

## Цепочка доказательств последнего boot

| Доказательство | Файл / строки | Значение |
|---|---|---|
| Authenticated bridge подключён на32.853с | journal:5224 | Команды поддерживаются; отсутствие карточки нельзя объяснять одним отсутствием канала |
| HUD/cluster `no_source_confirmation`, `presentation=absent`, `replacement_ready=false` | journal:5248/5260 | Нет source proof текущего манёвра; это не доказательство дефекта fallback |
| Route inventory epoch0/source0 | journal:5249/5261 | В этот момент нет маршрутных объектов, согласуется с inactive route |
| `userActive=false`, engine/freeDrive=false, epoch0 | journal:5344, elapsed38.039с | Пользовательский маршрут не наблюдался |
| HUD `PARSE ROUTE_INACTIVE` | journal:5346; operations:1628, elapsed38.077с | Parser не читает schema/package/resources после раннего inactive gate |
| engine/freeDrive становятся true, userActive остаётся false, epoch0; затем ON_ROUTE | journal:5399/5405, elapsed41.456/41.985с | **ON_ROUTE относится к свободному ведению, не подтверждает выбранный маршрут** |
| Cluster `NO_CURRENT_SNAPSHOT` | operations:1612/1629, elapsed32.872/63.045с | Может быть отсутствующий/stale/inactive snapshot; source объединяет эти причины. HUD + producer уточняют наблюдаемое состояние как inactive |
| HUD `VISIBILITY GATED`, editor0, visible=false/hasMain=false | operations:1630, elapsed63.228с | Живой HUD не допускает элемент к рисованию; конкретный внутренний visibility gate объединён |
| HUD повторно `ROUTE_INACTIVE`, epoch/gen/rev0 | operations:1631, elapsed68.173с | До конца записанного интервала активный frame не подтверждён |

Всего в operations **39 consumer records** (дубликаты journal не прибавлены):
13 HUD VISIBILITY/GATED;11 HUD PARSE/ROUTE_INACTIVE;9 cluster PARSE/NO_CURRENT_SNAPSHOT;
6 HUD PARSE/NO_CURRENT_SNAPSHOT. Последняя сессия содержит8 из них.
Во всём наборе: **0 ACCEPTED, 0 RESOURCE, 0 DRAW**. Нет SCHEMA/PACKAGE/
UNTRUSTED_PACKAGE/MISSING_DRAWABLE отказов. Это отсутствие их наблюдения,
а не доказательство, что ресурсы проверены и исправны.

`enabled=true` в consumer — поле состояния command-card (HIDDEN тоже enabled),
не доказательство включённого виджета или видимого экрана. generation/revision0
при HIDDEN — sentinel; из него нельзя восстановить исходный frame. Отсутствие
cluster VISIBILITY/DRAW не доказывает, что физическая приборка выключена:
эти точки вызываются только при отрисовке соответствующего элемента.

## Source объясняет наблюдаемое поведение

- `NavigatorStatePublisher.java:676` берёт пользовательский маршрут из NaviKit
  `route()`, отделяя его от engine `getCurrentRoute()` и `freeDriveRoute()`.
  `:844` публикует userActive по `activeRoute != null`; `:1125/1153` вычисляет
  routeActive и передаёт его в StockManeuverCommands.
- `StockManeuverCommands.java:192` возвращает hidden при inactive route;
  `StockManeuverCardState.java:97` выдаёт ROUTE_INACTIVE до JSON/schema/epoch/package.
  Поэтому данный FIELD не достигает проверки ресурсов или числовой версии.
- `InstrumentClusterView.java:509` принимает только fresh **и routeActive** snapshot;
  общий NO_CURRENT_SNAPSHOT сам по себе не различает три причины.
  `HudRuntimeData.java:912` принимает fresh snapshot и позволяет parser отдельно
  сообщить ROUTE_INACTIVE. Различие двух сообщений закономерно, не доказывает
  отдельную неисправность cluster-моста.
- `StockManeuverResources.java:33` по-прежнему не содержит numeric version gate;
  проверяет package/signature, затем настоящий drawable. `StockManeuverCardRenderer.java:33`
  пишет RESOURCE при фактическом вызове available; такие вызовы здесь не наблюдались.
- `HudCanvasView.java:369/384` сводит несколько visibility guards к GATED. Поэтому
  точный guard без доп. telemetry нельзя уверенно назвать только по этой строке.

## Что доделать и что пока неизвестно

1. **Приоритет проверки, не blind runtime fix:** повторить FIELD с явно запущенным
   пользовательским маршрутом и текущим манёвром. Ожидаемая доказательная цепочка:
   userActive=true/epoch>0 → consumer ACCEPTED → RESOURCE READY → VISIBILITY ELIGIBLE
   → DRAW SUBMITTED на нужном target/editor0. Затем отдельно сопоставить с экраном.
   Текущий журнал покрывает запуск/free drive, не эту цепочку.
2. **Конкретное улучшение диагностики:** разделить cluster NO_CURRENT_SNAPSHOT на
   absent/stale/route_inactive (bounded numeric age/routeActive), а HUD GATED — на
   fixed причины существующих guards. Политику видимости не менять. Это уберёт
   подтверждённую source неоднозначность следующего отчёта, не является исправлением
   доказанного визуального дефекта. Можно включить в следующий разрешённый runtime scope.
3. USER подтвердил отсутствие активного ведения в этом запуске. Проверка
   `NaviKit.route()` против реально активного маршрута остаётся отдельным будущим
   сценарием; нынешний free drive не доказывает ошибку получения маршрута.
4. Numeric version gate **не возвращать**; package/signature/drawable guards
   **не ослаблять**. Нет доказательства, требующего менять renderer, штатную графику,
   geometry/style или destination handoff. Прошлые отрицательные FIELD по карточке
   не закрыты новым запуском без маршрута.

CARD-017/018/026 и DIAG-001…004/009: FIELD PARTIAL (наблюдаемость исполняется,
early gate объяснён), положительная приёмка активной карточки не проведена.
GATE-058/060, REL-011/014: OPEN. Runtime/TEST/APK не менялись в этой задаче.
Отчёт для включения в общий санитизированный разбор; сырые логи не публиковать.
