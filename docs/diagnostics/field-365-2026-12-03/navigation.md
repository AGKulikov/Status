# FIELD 3.6.5, 03.12.2026 — Navigator startup, карты и карточка

Read-only разбор архива `diagnostics-2026-12-03`. Время ниже — МСК; длительности — монотонные часы соответствующего boot. Runtime, тесты и выпуск не изменялись. Исходники прочитаны в `natro365`, HEAD `038d953e2f01df9300e96b307d56e4cebbd3b618` (root подтвердил remote). Выпущенный runtime — `dcf17df9e51081f3e5c6fcfbb426a71f507f2726`. Все 10 файлов с SHA256 из manifest сверены, совпадения 10/10.

## Краткий результат

- Новая диагностика Navigator работает: latest boot сохраняет 26 startup records, 0 rejected, 0 rate drops, 13 replay duplicates, 0 identity conflicts. Сохранены четыре main-stack samples каждого из двух новых cold boot.
- Холодный старт остаётся медленным: dispatch → наблюдаемое окно 16,341 и 18,387 с. До разрешения показа независимых карт проходит около 34,5 с uptime. Это наблюдение, а не доказательство регрессии относительно 3.6.4 при другой загрузке устройства.
- Стек даёт несколько конкретных участков startup: AndroidX/AppMetrica initialization, native load MapKit, Application/DI, создание MapWindow/layout. Единственный виновный provider не установлен. `component` в sample — последнее имя factory marker, а не владелец текущего stack.
- Обнаружен конкретный оставшийся пробел наблюдаемости: provider markers исчерпывают весь marker budget; activity milestones и main checkpoint не сохраняются. Это producer drop, не ошибка decoder.
- Отсутствие карточки в записанном сценарии согласуется с отсутствием пользовательского маршрута. Физическую работоспособность карточки на активном маршруте архив не проверяет.
- Прозрачные PixelCopy samples и `readiness_ack=not_ready` не доказывают отсутствие карты на физическом HUD/приборке. Белые samples зарегистрированы при alpha=0; успешное последующее разрешение показа не доказывает физического отсутствия засвета.

## Прочитанные требования и границы

AGENTS; `requirements.py check` PASS: 24 модуля / 449 canonical rows, revision `2de5e70dcb1ccb29`; COMMON, CURRENT, указатель модулей; профиль NAV; checkpoint `docs/tasks/2026-12-02-365-navigation.md`, опубликованный протокол 3.6.5; релевантная история FIELD 3.6.4 из текущего checkpoint/ledger.

Полностью прочитанные профильные sections: `S097@2de5e70dcb1ccb29` (DIAG-007/009, dispatch отдельно от результата), `S106@2de5e70dcb1ccb29` (DIAG-001…004, причинная цепочка/ограничения/privacy), `S308@2de5e70dcb1ccb29` (FIELD 3.6.4), `S309@2de5e70dcb1ccb29` (scope 3.6.5), `S310@2de5e70dcb1ccb29` (опубликованный результат/открытый FIELD). Выполнены поиски по NAV/startup/холодному старту, DIAG-003/007/009, timestamps/прозрачности и 3.6.5; это профильная проверка, не аудит исполнения всего реестра.

Применимые IDs: NAV-004/005/011/019/020/021; NATRO-030; DIAG-001/003/004/007/009; для CARD — CARD-017/018/026 и MAP-033/054 (отдельный разбор card365). Прочитаны выбранные GATE-007/021/087/100/107. Физические GATE-007/087/100/107 и связанные CARD GATE-058/060 остаются OPEN. Новых критериев, команд автомобильным интерфейсам, изменения отображения, версии или выпуска нет. SOURCE/TEST/APK/PUBLISH прежнего выпуска не изменяются; FIELD — PARTIAL, с ограничениями ниже.

## Разделение версий и сеансов

| Наблюдение | Доказательство |
|---|---|
| 02.12 старые сеансы 1998, eb0, ed0 — Natro 3.6.4 | operations.log:2,134,285 |
| 03.12 17:58:57.986 и 18:03:18.301 — ещё Natro 3.6.4, e01/df6 | operations.log:523,619 |
| Проверка скачанного Navigator `30.3.0 Natro 3.6.5`, stable signer | journal.log:1074,1077; это apk_verified, не отдельный акт установки |
| 18:07:01.694 Natro 3.6.5, 6bf8; 18:07:08.641 новый процесс 7042 в том же boot | operations.log:744,854 |
| 18:10:03.482 e63 и 18:11:19.333 e18 — Natro 3.6.5 после двух новых boot | operations.log:1027,1517; uptime около23,6/22,2с |
| Исполняется именно startup producer `module=3.6.5` | operations.log:917–926,1042–1053,1082–1094,1536–1547,1615–1627 |
| Latest manifest Natro 3.6.5/code208021398, session e18 | manifest.json:3–5 |

Архив даёт прямое runtime evidence версии нашего Navigator-модуля 3.6.5. Отдельного PackageManager dump установленного Navigator versionCode/SHA здесь нет, поэтому нельзя приравнять `apk_verified` к проверке установленного файла. Признака работы старого startup-модуля в двух новых cold boot нет.

Старый `timeout publishing content providers` — anr.log:222, событие 01.12, session 5e75, до этой установки. Новых записей anr.log/crash.log с четырьмя Natro3.6.5 sessions нет. Отсутствие в ограниченном архиве не доказывает отсутствия любых внешних событий. Единственное новое NAV WARN — истечение optimistic confirmation в тёплом 7042 (operations.log:927 / journal.log:2402); позже реальное окно подтверждено.

## Timeline startup

Dispatch epoch берётся из `dispatch_elapsed_ms`/`recovery_started`, а не времени поздней записи/replay. Разница в 1 мс между строкой dispatch и epoch не округляется в пользу результата. Window observer — подтверждение окна, не первого физического содержательного кадра.

| Этап | Тёплый 7042 | Cold e63 | Cold e18 |
|---|---:|---:|---:|
| Dispatch epoch, uptime мс | 251491 | 15562 | 14052 |
| Application enter относительно dispatch | 347 мс | 988 мс | 1473 мс |
| Endpoint bind относительно dispatch | 2975 мс | 15966 мс | 18082 мс |
| Окно WINDOWED относительно dispatch | 3044 мс | 16341 мс | 18387 мс |
| Bridge terminal относительно dispatch | 3667 мс | 16696 мс | 18714 мс |
| Authenticated HELLO относительно dispatch | 3843 мс | 16863 мс | 18801 мс |

Refs: operations.log:912/917/929/930/933/934; 1016/1082/1054/1056/1059/1060; 1505/1615/1599/1601/1604/1611. У тёплого 7042 паспортный процесс стартовал раньше данного main launch; переносить его время на main startup нельзя. Корреляция launch остаётся `temporal_only`.

Cold main stacks, время от factory:

| Сеанс / sample | Offset | Что действительно видно в stack | Ref operations.log |
|---|---:|---|---:|
| e63 / 1 | 2,001 с | Object.wait → HandlerThread.getLooper → AppMetrica activation / passport init | 1092 |
| e63 / 2 | 5,001 с | Runtime.nativeLoad → Yandex Runtime.init → NaviApplication.onCreate | 1093 |
| e63 / 3 | 8,001 с | MapKitBinding.createMapWindow → MapView → layout inflation | 1094 |
| e63 / 4 | 12,002 с | class loading / LayoutInflater | 1053 |
| e18 / 1 | 2,018 с | splitties AppCtxInitializer → AndroidX Initializer → installContentProviders | 1625 |
| e18 / 2 | 5,002 с | Runtime.nativeLoad → Yandex Runtime.init → NaviApplication.onCreate | 1626 |
| e18 / 3 | 8,018 с | Dagger / app DI → NaviApplication.onCreate | 1627 |
| e18 / 4 | 12,001 с | Kotlin Flow / coroutine startup chain during MapActivity context | 1547 |

Это отдельные samples, не непрерывная запись. Интервал между ними нельзя целиком назначить одному методу. Passport checkpoint достигается через1,576с от его factory в e63 и1,319с в e18 (operations1052/1546); нового доказанного passport timeout здесь нет.

## Диагностика исправлена частично; конкретный следующий пробел

Latest manifest.json:15: captured26/rejected0/rate_dropped0/duplicates13, все11 reject reasons0; observations.txt:38,41–57 подтверждают тот же счётчик. Для e63 сохранены те же15 main+11 passport records, однако отдельный финальный reject counter этого процесса в архиве не найден — latest нулевой счётчик нельзя механически переносить назад.

Ранние main records приходят через replay примерно на36,5с/35,5с uptime, но несут исходные elapsed timestamps. Нельзя считать replay time временем выполнения приложения. Четыре сохранённых samples вместо пяти нормальны: `bridge_connected` завершает sampling через15,746/17,261с от factory, до scheduled18с.

Независимый read-only review producer подтвердил точную потерю markers:

- `NavigatorStartupTrace.java:10–17`: 12288 − 5×1900 − 512 = **2276 bytes marker budget**. У каждого cold main первые10 markers занимают2157 bytes, остаётся119 — следующая строка не помещается.
- `NavigatorStartupTrace.java:89–94` отклоняет новые markers до emit. Terminal содержит sequence59/dropped44; **59 = 15 сохранённых (10 markers +4 stacks +terminal) +44 dropped**. Operations1059/1604. Это не decoder reject и не потеря записей writer.
- `NavigatorStartupTrace.java:38–43` обновляет component до budget rejection. Поэтому SharingFileProvider в sample.component не делает его причиной nativeLoad/DI: сами stacks уже находятся в NaviApplication.onCreate.
- `NavigatorDiagnosticComponentFactory.java:14–20,23–42` окружает instantiateApplication/Provider/Activity: конструкция/загрузка класса, а не onCreate. `NavigatorStartupDiagnostics.java:49–54` main_checkpoint означает возврат текущего main message, не per-provider onCreate timing.

Минимальная последующая доработка наблюдаемости: внутри прежних2276 marker bytes зарезервировать место для activity_enter/activity_constructed/main_checkpoint, provider burst ограничить оставшейся долей; его пропуски суммировать фиксированным счётчиком. Сохранить12KiB unique/36KiB replay,512-byte terminal, пять stacks,20с lifetime, strict decoder и privacy. Яснее назвать `component` контекстом последней factory marker (или bounded phase/age). **Это предложение, не реализованное изменение.** Оно даст границы фаз; ускорение приложения требует отдельного подтверждённого решения. Удалять/отключать vendor providers или менять MapKit bootstrap по текущим samples нельзя обосновать.

## Карты: producer buffer и физический экран

| Сеанс | Surface IPC, uptime | HUD presentation enabled | Cluster presentation enabled |
|---|---:|---:|---:|
| 7042 | 255333/255334 мс | 256657 мс | 256887 мс |
| e63 | 32424 мс | 34539 мс | 34454 мс |
| e18 | 32852 мс | 34531 мс | 34720 мс |

Refs journal.log:2456–2457/2492/2495;3872–3873/3928/3930;5222–5223/5271/5275. Во всех случаях opacity=1 после разрешения показа. Latest HUD ждёт16208мс от рождения surface, cluster15495мс; это не duration от dispatch.

Белые sample: journal2489 (7042 HUD),3925/3926 (e63 HUD/cluster),5269 (e18 cluster); white/opaque/alpha pixel permille=1000, luma255..255, но **view alpha=0**. В latest есть `presentation=white_frame_held` (5273) и затем sample_accepted (5274). Видимого физического белого кадра эти строки не доказывают.

После показа probes остаются transparent, readiness_ack=not_ready, first_positive_ready_ack=-1. Latest journal5614/5615:229/272 texture callbacks, последние updates25/37мс назад, view alpha1; observations48/50 показывают ещё более поздние transparent samples. Тёплая120с observation завершена journal3406/3407:1394/1140 frames,32 samples,0 content candidates,16 copy failures на48 requests, physical_display_verified=false.

Source semantics: `MapStartupDiagnostics.java:220–260` копирует32×18 pixels **lease.surface**, не физический экран; строки277–290 намеренно оставляют content/physical evidence unverified. `MapStartupFrameStats.java:4,21–24,28–55`: transparent означает малую долю alpha в этой выборке. Следствие: карты не доказаны ни работающими физически, ни отсутствующими. Не возвращать запрет показа по ACK/readback/PixelCopy; NAV-019/021 сохраняются.

## Карточка: наблюдавшийся сценарий без пользовательского маршрута

Пользователь дополнительно подтвердил: просто карта, без активного маршрута. Это согласуется с producer evidence и объясняет наблюдаемое раннее закрытие карточки. Согласовано с отдельным разбором [card.md](card.md). Всего в operations39 consumer records, в latest8; ACCEPTED/RESOURCE/DRAW отсутствуют. Latest consumer:

| Ref operations.log | Стадия / результат | Что устанавливает |
|---|---|---|
| 1628,1631 | HUD PARSE ROUTE_INACTIVE, t38,077/68,173с | Парсер остановился на неактивном маршруте, до разбора JSON/schema/package |
| 1612,1629 | Cluster NO_CURRENT_SNAPSHOT | Cluster отбрасывает routeActive=false до parser; само по себе не разрыв bridge |
| 1630 | HUD GATED | До drawing/resources не дошло |

В этих records epoch/generation/revision=0. Во всём архиве нет consumer ACCEPTED/RESOURCE/DRAW. Package mismatch, missing resource или ошибка renderer здесь не установлены: выполнение не дошло до этих этапов.

Прямой producer контекст: journal5344 userActive=false/engineActive=false/freeDriveActive=false;5399/5405 userActive=false/engineActive=true/freeDriveActive=true, status NOT_ON_ROUTE→ON_ROUTE приepoch0. **ON_ROUTE здесь free drive, не активное пользовательское ведение.** Turn-target no_source_confirmation/replacement_ready=false (5248/5260) согласован с отсутствием source card. Authenticated bridge capabilities1bfe7 (5224) включает commands0x8000; это совместимость протокола, не готовность конкретной карточки и не физические пиксели.

Вывод: текущий архив не воспроизводит путь синей карточки на активном пользовательском маршруте. Насильно открывать gate по этим данным нельзя. Для закрытия CARD FIELD нужны один активный маршрут с реальным манёвром, source-current/package/resource/visibility/draw stages отдельно HUD/cluster и синхронное визуальное подтверждение; DRAW SUBMITTED сам по себе остаётся только Canvas submission.

## Что ещё доделать / что наблюдать

1. **Подтверждённая задача:** холодный startup16–18с до окна и~34,5с uptime до map presentation остаётся OPEN. Сначала сохранить недостающие milestones в текущем ограниченном бюджете, затем отделить время application/provider/main activity с существующей безопасной архитектурой. Нынешние samples не дают основания для конкретного vendor/provider patch.
2. **Конкретная доработка диагностики:** зарезервировать milestone slots и убрать двусмысленность component-контекста. Порядок часов3.6.5 и strict decoder не ослаблять; новый архив показывает полезный результат их исправления.
3. **Карточка:** пользователь подтвердил отсутствие маршрута; текущий inactive/free-drive кейс ожидаем и не является доказательством нового дефекта renderer. Проверка активного user route остаётся отдельной открытой приёмкой. Геометрию, стиль, handoff и gate без такого доказательства не менять.
4. **Карты/засвет:** сопоставить этот boot с реальным HUD/приборкой. Transparent source buffer, not_ready ACK, наличие window и texture updates — разные уровни evidence; ни один не закрывает физические GATE-087/100/107.

Ограничения: limited tails/rotation; foreign_process_flush не запрошен, live tail может отсутствовать (manifest12/21); данные exports не atomic по каналам. Raw пользовательские строки, маршруты/координаты и содержимое уведомлений в этот отчёт не перенесены. Новых тестов/бенчмарков, runtime edits и публикаций исполнитель не выполнял.
