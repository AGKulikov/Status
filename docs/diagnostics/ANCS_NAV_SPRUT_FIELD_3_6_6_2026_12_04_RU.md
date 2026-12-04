# Новые логи Natro 3.6.6 — 04.12.2026

FIELD PARTIAL. В трёх полноценных наблюдениях ANCS подключился с первой попытки,
Навигатор сохранил новые startup milestones, а HUD получил активную карточку и
отправил её на отрисовку. Остаются локальное ожидание каталога ANCS, DNS-задержки
SprutHub и холодный запуск Navigator. Отдельно зафиксированы два запуска
офлайн-волны Music. Это анализ опубликованной пары; runtime, настройки, версии
и APK не изменялись.

## Источник, версии и пределы

Архив `Natro-diagnostics-1800603040696873675.zip`, 487883 байт, SHA-256
`4bf2cb9a6b1a9f421052add4681a61626bc70dbe048197b4873dc2cb253ffd51`.
CRC ZIP и size/SHA всех 10 присутствующих каналов manifest проверены.
Экспорт 04.12.2026 08:07:35.292 МСК: Natro3.6.6/code208021399,
последний session dcd-343a, elapsed75027мс. Producer Navigator сообщает module3.6.6;
проверка APK перед установкой фиксирует stable signer. Это не отдельный
PackageManager dump SHA/versionCode установленного Navigator.

Исходная рабочая/удалённая ветка release/natro-3.6.6, docs HEAD
`192842c237d2ecc3b96650a587a33f5c732e5930`; выпущенный runtime
`8d2284133d90b5cc73fc2e8636f62345f57cc3e5`. [Протокол выпуска](../releases/3.6.6/README_RU.md)
сохраняет прежние CI/APK/PUBLISH результаты. Все номера строк далее относятся
к приватным исходным файлам; сырые журналы, аккаунты, тексты уведомлений,
координаты, challenge/proof и идентификаторы устройств не публикуются.

В архиве смешаны история3.6.5 и новые3.6.6. Последовательность3.6.6:
короткий процесс26b2-55fb8 после установки, полноценный warm2ac6-57c78 в той же
загрузке Android, затем cold df3-3739 и dcd-343a. Точные границы/версии —
[таблица сеансов](field-366-2026-12-04/ancs-timeline.md). Исторические ошибки
не приписываются новой версии.

Main/recorder flush завершён; foreign live flush не запрашивался. Export не
атомарный: phone snapshot позднее manifest. Main writer dropped/errors=0,
но repaired_tails=1, partial_tail_bytes_discarded=3054; phone export ограничен
1600 строками, read_evicted_lines_observed=3964, merge_duplicates=320.
Это не полный беспрерывный журнал. Нулевые ошибки writer не отменяют усечения
и не доказывают отсутствие внешнего сбоя. Actions snapshot accepted2/drained1
не используется как доказательство потери без атомарного снимка.

## ANCS: подключение успешно, локальная очередь ещё задерживается

| Интервал | Warm2ac6 | Colddf3 | Colddcd |
|---|---:|---:|---:|
| Actual connect call → reducer READY |5.710с|3.675с|3.406с|
| Начало phone session → READY |18.155с|9.584с|10.440с|
| APP_NAME handler wall |189мс|162мс|596мс|
| Вход в monitor PhoneAppIconStore |179мс|152мс|582мс|

В каждом полноценном новом сеансе один wrapper/owner2, connect_calls1,
reassert_calls0; READY без133/failures. Warm включает8с штатного post-install
cleanup до старта controller. Историческая ошибка133 в phone-incidents относится
к3.6.5 и не проверяет новую ветку recovery. Два последующих WAIT_RADIO совпадают
с radio=false/последующим завершением работы, а не с доказанным повторным отказом ANCS.
Наблюдение после READY короткое, около44–65с: общий GATE-061/096 не закрыт.

Новая APP_NAME детализация локализовала ожидание **до входа в monitor**;
собственно catalog_update0–1мс, mirror_notify1–2мс. Latest582мс не-CPU ожидания
задержало TELEMETRY558мс, BATTERY176мс, REMOTE_FRAME191мс
(phone.txt851/1138/1500/1502/1505/1508). Конкретный держатель monitor и доля
планировщика неизвестны; нельзя назвать582мс длительностью записи файла.
Следующая узкая доработка — убрать длительную работу из общей блокировки
каталога, подтвердив владельцев lock и сохранив последовательность обновлений,
known names и согласованность backup. Это предложение, не выполненный fix.

Warm уведомление NS→UI SUBMITTED6.774с не означает медленный Bluetooth:
атрибуты декодированы за123мс, затем DEFERRED_VEHICLE/paused=true,
stage_wait6493мс. После RESUMED в405961мс сообщение отправлено в405991мс,
через30мс (phone847–849,864–866). Причину физической vehicle overlay журнал
не доказывает; штатное удержание не следует устранять как ошибку ANCS.
[Транспорт и история](field-366-2026-12-04/ancs-timeline.md),
[обработка и каталог](field-366-2026-12-04/ancs.md).

## SprutHub: DNS доминирует, сохранение кэша стоит в критическом пути

Холодные ONLINE от первого connect: **25.708 и21.228с**.
Первые DNS failures занимают15.032/10.014с, повторный failure0/2мс,
третье разрешение успешно54/26мс. При этом Android сообщает VALIDATED Wi-Fi.
Это не доказательство доступности конкретного облака; виновник DNS/netd/сети
не установлен. По этим данным нельзя обосновать замену DNS, IP pin или TLS.

Auth успешен во всех четырёх новых процессах. В трёх завершённых наблюдениях
каталог246 устройств дошёл до ONLINE; у короткого26b2 конец snapshot отсутствует,
поэтому его результат неизвестен. 20 proof:4safe,15slash,1prefix;
16 повторных challenge изменились, repeated0, исчерпания45с/24restarts нет.
Ранний pending→enabled trace теперь сохранён во всех четырёх процессах.
Это подтверждает полезность диагностики3.6.6, но не объясняет задним числом
25 отказов прошлого архива.

Cold snapshot2.926/2.444с, из них cache stage1.136/0.778с. Source
SprutHubController953–978 вызывает синхронное catalogStore.save перед
registry/bindings/ONLINE. Это конкретный локальный кандидат для доработки:
сохранять проверенный неизменяемый snapshot вне пути публикации свежего каталога,
с bounded worker, контролем поколений/clear и atomic durability. До реализации
нужны проверки stale write/смены аккаунта/restore; выигрыш не гарантирован равным
всему measured cache span. DNS это не исправит.

В df3 после ONLINE на69066мс socket abort; у reconnect4 default network уже
Ethernet вместо Wi-Fi. Причинность не установлена. End этого DNS/recovery
не попал до конца процесса, поэтому успешное восстановление в нём не заявляется.
Последний dcd снова ONLINE. [Точные этапы и открытые вопросы](field-366-2026-12-04/sprut.md).

## Navigator: диагностика восстановлена, холодный запуск ещё16–17с

Dispatch→WINDOWED **16.048/17.164с** против16.341/18.387с в двух прошлых boot.
Это разные условия, не доказательство ускорения. До Activity entry8.869/8.842с;
factory construction24/14мс; далее до начала onStart5.369/6.872с.
Сэмплы main показывают provider initialization, nativeLoad/NaviApplication,
DI и XML/UI inflation. Ни последняя component label, ни одиночный stack не
устанавливают владельца всей паузы. Отдельные фазовые замеры нужны прежде
изменения инициализации.

Reserved activity_enter/constructed/main_checkpoint теперь есть в обоих cold boot.
Latest observer captured23/rejected0, conflicts0, duplicates26. Producer terminal
45 dropped markers, из них39 provider markers — ограничение объёма, не39 ошибок
provider. Короткие component_scope/ownership metadata сохранились через privacy
filter. WINDOWED/HELLO не равны физически загруженной карте.
[Все часы, hooks и стеки](field-366-2026-12-04/navigation.md).

## Табличка: активная, HUD отправляет её на отрисовку

В последнем сеансе producer ON_ROUTE, userActive=true, engineActive=true,
freeDriveActive=false (journal5074). Предыдущее пользовательское «просто карта»
относилось к архиву3.6.5 и на сегодняшний запуск не переносится.
Есть CLUSTER PARSE ACCEPTED, HUD VISIBILITY ELIGIBLE, RESOURCE READY,
DRAW SUBMITTED flags3/editor0 и HUD PARSE ACCEPTED
(journal5084/5087/5090–5092, повтор5411–5414/5417).

Отказ по версии/подписи/ресурсу для этих кадров не наблюдается. Начальные
absent/stale/source_hidden не являются конечным состоянием. Однако
physical_pixels=unverified; для CLUSTER есть parser, без отдельного доказательства
resource/draw. Сам размер/цвет/мерцание/физический экран этим не проверены.
Менять правила скрытия/renderer по текущим данным не обосновано.
[Границы доказательства CARD](field-366-2026-12-04/card.md).

## Music и остальные записи

- В обоих cold boot native Music сообщает OFFLINEWAVE_START,
  reason=CreateQueueWithPassiveSession (journal3964/4827).
  PLAY отправлен один раз через session: journal3760/4675, после готовности
  native looper. STATE_PLAYING затем наблюдается:3967/4824. Успешное
  воспроизведение не равно online-волне.
- Перед PLAY сеть VALIDATED: df3 Ethernet, dcd Wi-Fi (3759/4674). Во время
  acquire/prepare есть переключение Wi-Fi/Ethernet. Причинная связь с
  offline не установлена; начальный offline event не доказывает, что online
  отсутствовал всю поездку. ONLINE_RESULT_SELECTED/PREFETCH_TRIGGER в этом
  хвосте не найден. Latest music observer captured1/rate_dropped0, возможна
  ротация logcat. Следующий шаг — разобрать native passive-session selection
  и последующий переход online, сохранив отсутствие повторных PLAY.
- Единственный crash — Natro3.1.3 от13.10.2026; последний настоящий ANR
  в канале29.11, поздние записи до02.12 — process_killed. Последний
  main_unresponsive incident02.12. Нового Natro3.6.6 crash/ANR здесь не найдено;
  это ограничение доступного архива, не универсальная гарантия.
- Длительный white-bar operation_overdue относится к preupdate3.6.5/e40:
  7101мс, затем readback_matched7415мс, transport_error=false, wrote=false
  (journal1172/1178). Он не остался незавершённым. В latest observation
  readback_matched121мс. Физические пиксели полосы не наблюдаются.
- Медленные runtime-cache writes до7304мс относятся к e40/3.6.5;
  checkpoint_success=true/live_reads_blocked=false. В df3 наблюдены
  252/406/403мс фоновых сохранений. Их нельзя выдавать за main stall.
- В warm2ac6 зафиксированы death/restart внешнего ecarx.xsf.inputservice
  (journal2540/2542). Причина неизвестна; это не crash Natro и не доказанная
  неисправность кнопок. Новые автомобильные команды/ID не выбирались.

## Приоритеты и статус

1. ANCS: локализовать/сократить удержание monitor каталога; транспортные guards
   и8с attempt менять по этим успешным подключениям не требуется.
2. Sprut: отделить сохранение кэша от публикации готового каталога; отдельно
   установить причины долгого DNS и смены default network.
3. Navigator: измерить подтверждённые application/native/UI фазы; не отключать
   providers по имени последней метки.
4. Music: исследовать реальную ветку passive-session offline и возврат online;
   не считать состояние PLAYING подтверждением online.
5. CARD: нужен физический результат активной карточки HUD/приборки;
   прежняя проверка версии в этих кадрах не мешает.

Это новые FIELD-факты по прежним ID. SOURCE/TEST/APK/PUBLISH3.6.6 не изменяются,
полные GATE-058/060/061/096 и прочие аппаратные gates OPEN.
[Матрица требований и проверки документов](../tasks/2026-12-04-field-366-review.md).
