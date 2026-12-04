# NAV startup — поле 3.6.6, 04.12.2026

Проверка только чтением. Вход: `diagnostics-2026-12-04`; ссылки `operations.log:N`, `journal.log:N`, `manifest.json:N`, `anr.log:N` ниже относятся к строкам этого архива. Время суток — Europe/Moscow. Runtime, настройки, APK и Git не изменялись.

**Вывод:** исправление потери поздних startup milestones подтверждено в двух новых холодных запусках. В обоих видны `activity_enter`, `activity_constructed`, `main_checkpoint`, последующие lifecycle/bridge события и конечные счётчики producer drops. Последний observer: 23 captured, 0 rejected, 0 identity conflicts, 26 replay duplicates. Холодный запуск до наблюдаемого окна всё ещё занимает 16.048 и 17.164 с. Доказательства одной причины всей задержки либо ускорения относительно 3.6.5 отсутствуют. Физическая видимость содержимого карты из этих startup markers не следует.

## Контекст требований и исходников

Прочитаны AGENTS, CURRENT, checkpoint `docs/tasks/2026-12-03-366-navigation.md`, общий контракт требований и профиль NAV; повторная проверка `tools/requirements.py check` — PASS: 24 модуля, 449 canonical requirements. Revision `35d194fff909f3ea`; изучены результаты поиска по 3.6.6/marker budget/producer budget, секции S312 и S313 полностью (COMMON 6867–6907), исторические S097/S106/S308–S311 и профильные GATE007/021/087/100/107 из предыдущей работы. Это профильная проверка, не новый аудит всех 449 требований.

Применимые ограничения: NAV-004/005/011/019/020/021, NATRO-030/031, DIAG-001–004/007/008/009; сохранение owner, ограничений диагностики и privacy; различение наблюдения окна, authenticated bridge и физических пикселей. CARD и REL/BASE учтены на границах, отдельный CARD разбор выполняется независимо.

Исходники просмотрены на docs HEAD `192842c237d2ecc3b96650a587a33f5c732e5930`; опубликованный runtime source `8d2284133d90b5cc73fc2e8636f62345f57cc3e5`, tree `f1bd86acf95f9ab4188aabf390b60911517a018d`. Это FIELD-проверка уже опубликованного 3.6.6, не новый release gate.

## Версии и границы сеансов

`manifest.json:3–8`: Natro 3.6.6/code208021399, последний сеанс `dcd-343a`, экспорт 04.12 08:07:35.292, elapsed75.027с. Все десять присутствующих файлов совпали с SHA-256 manifest. `manifest.json:10–12,21–22`: основные writers flushed, foreign live tail не запрашивался, ограниченные хвосты не обеспечивают полноту внешнего процесса.

| Сеанс | Наблюдаемый Natro | Начало по operations | Интерпретация |
|---|---|---|---|
| e18-32b2, d9a-2e9c, dc9-2eeb | 3.6.5 | старые записи 03.12; строки463/646 для последних двух | исторические |
| d7d-2f0b, e40-2fa9 | 3.6.5 | 04.12 07:47:34 /07:57:54; 920/1057 | до обновления |
| 26b2-55fb8 | 3.6.6 | 04.12 08:03:32.316;1315 | приложение стартовало на uptime355.765с |
| 2ac6-57c78 | 3.6.6 | 04.12 08:03:39.107;1390 | тёплый повторный запуск в том же boot |
| df3-3739 | 3.6.6 | 04.12 08:05:27.081;1661 | новый boot, uptime22.642с |
| dcd-343a | 3.6.6 | 04.12 08:06:41.434;1872 | последний новый boot, uptime22.169с |

`journal.log:500,504` фиксирует проверку APK Navigator `30.3.0 Natro 3.6.6`, stable signer; `2071,2074` — проверку Natro3.6.6. Это запись проверки кандидата обновления, не отдельный PackageManager dump установленного APK. Реально исполняющийся diagnostic producer после обновления прямо сообщает `module=3.6.6` в main/passport streams обоих новых boot (`operations.log:1671–1700,1886–1919`). Точный installed versionCode/hash Навигатора данным report не доказывается отдельно.

## Тайминги

Все интервалы рассчитаны по monotonic `source_elapsed_ms` и `dispatch_elapsed_ms`, а не порядку поступления replay. Порядок строк может отличаться от порядка событий. Временные корреляции producer имеют явные `transport=logcat_not_authenticated`, `correlation=temporal_only`; trusted HELLO — отдельное событие.

| От dispatch до события | Тёплый2ac6 | Холодныйdf3 | Холодныйdcd |
|---|---:|---:|---:|
| Epoch dispatch, ms boot |363835|15094|14506|
| Application enter |0.448с|0.799с|1.026с|
| Application constructed |0.451с|1.537с|1.452с|
| Activity enter |1.270с|8.869с|8.842с|
| Activity constructed |1.276с|8.893с|8.856с|
| MapActivity onStart marker |3.313с|14.262с|15.728с|
| onResumeFragments tail marker |3.681с|15.388с|16.605с|
| Main queue checkpoint |3.733с|15.796с|16.990с|
| WINDOWED |3.901с|16.048с|17.164с|
| Bridge service connected |4.525с|16.313с|17.671с|
| Trusted HELLO return |4.643с|16.439с|17.722с|

Точные источники: тёплый dispatch1416, markers1428–1432/1545–1546/1590–1593, WINDOWED1594, bridge1598–1599, HELLO1597. Холодныйdf3: dispatch1647, application1671–1672, activity1676–1677, onStart/resume1689–1690, checkpoint1692, WINDOWED1693, HELLO1694, bridge1699–1700. Последнийdcd: dispatch1858, application1889–1890, activity1886–1887, onStart1905/resume1911, checkpoint1914, WINDOWED1915, bridge1918–1919, HELLO1920.

В холодных boot сама factory construction Activity занимает24/14мс; затем от её завершения до **начала** onStart —5.369/6.872с. Между application construction и activity entry —7.332/7.390с; этот интервал включает разные application/provider/framework этапы и scheduling. Его нельзя целиком назвать длительностью конкретного provider. От onStart до resume marker —1.126/0.877с, от resume marker до WINDOWED —0.660/0.559с.

Семантика hooks проверена в source: `NavigatorDiagnosticComponentFactory.java:12–42` окружает `instantiate*`, а не `onCreate`; `tools/patch_navigation_map_activity.py:53–60` ставит onStart hook в начале, `105–120` — resume hook в хвосте onResumeFragments. `NavigatorStartupDiagnostics.java:49–54` main checkpoint означает, что текущее сообщение main queue уступило очередь; это не provider exit и не карта загружена.

Предыдущий report `docs/diagnostics/field-365-2026-12-03/navigation.md` давал холодные16.341/18.387с. Новые16.048/17.164с относятся к двум другим boot: без сопоставимого controlled baseline разность не доказывает ускорения или регрессии. Тёплые3.901с также нельзя сравнивать с холодными как эффект исправления.

## Что теперь видно в стеках

| Boot / sample | Время от factory | Прямо наблюдаемый участок main stack | Источник |
|---|---:|---|---|
|df3 /1|2.008с|Passport HostProcessInitializer / AndroidX InitializationProvider.onCreate|operations1674|
|df3 /2|5.001с|Runtime.nativeLoad → Yandex Runtime.init → NaviApplication.onCreate|1675|
|df3 /3|8.015с|ScheduledThreadPoolExecutor/Rx scheduling → NaviApplication.onCreate|1670|
|df3 /4|12.001с|LayoutInflater/AppCompat → MapActivity.onCreate|1688|
|dcd /1|2.044с|RuStorePushClientInitProvider lazy initialization/onCreate|1892|
|dcd /2|5.001с|Runtime.nativeLoad → Yandex Runtime.init → NaviApplication.onCreate|1893|
|dcd /3|8.003с|DI component → MapActivity.onCreate|1888|
|dcd /4|12.003с|XML resources/LayoutInflater/ControlWeather construction|1904|

Это выборки исполнения, не непрерывный trace длительностей, CPU, I/O или lock contention. Два cold boot показывают несколько разных этапов, включая application initialization и Activity UI inflation; нет основания отключать RuStore/Passport/provider/MapKit или менять их порядок вслепую. Повторение nativeLoad в обоих sample2 делает участок подходящей точкой для следующего ограниченного измерения, но не доказывает, что именно он занимает весь интервал.

## Проверка исправлений 3.6.6

- Reserved milestones присутствуют в обоих cold boot: activity1676–1677/1886–1887, main checkpoint1692/1914. Старый marker-budget gap по этим наблюдениям закрыт.
- На activity entry уже `producer_dropped=39`, `producer_provider_dropped=39`. На terminal45/39 (`1700,1919`):39 пропущенных provider **markers**, ещё6 прочих markers. Это намеренное bounded admission, не39 provider failures и не decoder rejection. Количество и времена отдельных пропущенных providers не восстанавливаются.
- Passport заканчивает checkpoint в1.605с/1.765с от собственного factory (`1686,1903`), drops3/3. Его окончание не означает готовность main Activity.
- Короткие metadata `component_scope=last_named_marker`, `component_ownership=unproven` сохранились в журнале. Например, label SharingFileProvider на sample nativeLoad не объявляет SharingFileProvider владельцем того стека. Исправление взаимодействия fixed metadata с privacy redactor подтверждено.
- Последний observer (`manifest.json:15`) принял23 producer records:14main+9passport; 0 rejected/rate_dropped/identity conflicts; все11 reject reasons0, saturation=false. В operations есть ещё2 локальных endpoint records без producer role — они не входят в эти23. Повторы26 учитываются отдельно, source clocks сохранены. Снижение captured26→23 относительно другого365 запуска само по себе не является потерей важных milestones.
- Четыре main samples ожидаемы: terminal bridge_connected наступил15.554/16.692с от factory (`1700,1919`), до следующего sample18с. Нет оснований считать отсутствие пятого sample ошибкой.

## Что остаётся OPEN

1. Установить доли задержки по application initialization, native library load, Activity onCreate/inflation и промежутку до наблюдаемого окна. Эти данные выделяют этапы, но не дают точного виновника. Следующий scoped шаг — ограниченные phase durations вокруг доступных подтверждённых участков с теми же privacy/lifecycle/budget ограничениями, затем повторяемый cold baseline. Новые измерения в рамках этого чтения не запускались.
2. Не расширять provider logging без бюджета: число drops теперь известно; восстановление каждого provider и его onCreate duration потребует отдельного обоснованного instrumentation, а не предположения по последнему component name.
3. WINDOWED/HELLO/main checkpoint не доказывают наличие картографических пикселей или физическую приборку. CARD/source/visibility/draw рассматривается в отдельном отчёте. Вчерашнее подтверждение пользователем «просто карта без маршрута» не перенесено автоматически на04.12.
4. Последний ANR-channel event `anr.log:225` датирован02.12 07:08:06.616 и относится к остановке passport старого сеанса; максимальный wall timestamp во всём ANR channel также этот. Единственный `crash.log:1` относится к Natro3.1.3 от13.10. Это не новые сбои3.6.6. Отсутствие свежей записи в bounded archive не доказывает отсутствие любого внешнего сбоя.

Итоговый статус: FIELD PASS для сохранения milestones, счётчиков и безопасного component context в рассмотренных стартах; FIELD OPEN для ускорения cold startup, единственной первопричины задержки и физической карты. Runtime fix по этому архиву не выполнен и не заявлен.
