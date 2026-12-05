# Запуск после FIELD3.6.9: выводы по исходникам и кандидат3.7.0

Источник: архив05.12.2026, SHA-256
`6dd9b46f95a65b12f0585a35ec834c0cbc98bfb64a9cbe06fa7ef74a1d79d0c5`,
[полевой разбор](ANCS_NAV_SPRUT_FIELD_3_6_9_2026_12_05_RU.md). Проверенные исходники
базы `29c6a737bbf6d6161edd7a5dccc3d6ea42ebf8c9`. Область: пользовательский
Geely KX11 / ECARX Android9; новые автомобильные команды не вводятся.
Реализация и локальные регрессии не равны измерению скорости на магнитоле.

## ANCS

Первый процесс после установки создаёт контроллер и окно очистки8с, следующий
процесс через4703мс снова заводит полные8с. Прежний код объединяет только повторные
mark в одной JVM. Это подтверждённое лишнее ожидание; успешноеBLE3.163с не объясняет
полную20.451с задержку запуска. Кандидат наследует только незавершённое окно
той же установки и загрузки. Metadata неизвестны/повреждены, прошли8с илисменилсяboot
— новое полное окно. Возраст окна не равен доказательству готовности Bluetooth.

Receiver сохраняет монотонную границу только вRAM, без PackageManager/Settings/prefs
и ожидания worker monitor. Identity/checkpoint обрабатываются существующим phone
worker; потеря процесса до сохранения безопасно теряет оптимизацию. Полные8с
от исходной границы, route quiet3с, ATT, soleowner, retries и Helper71 сохранены.
Bounded96events/120с разделяют Application/receiver/service/queue/controller/READY;
физические popup pixels и стабильность остаются OPEN.
[Состав и тесты](../tasks/2026-12-05-ancs-370.md).

## Музыка

Provider acquisition занимает около2с, но безопасный перенос самого стартапроцесса
раньше Wi-Fi/configured delay не доказан: native Application может иметь побочные
эффекты. Ранний provider prewarm не включён. Подтверждённая лишняя работа: перед
первым bind запрашивались все explicit endpoints и общий intent catalog, хотя
выбирался только первый подходящий. Lazy lookup останавливается на нём, а при
ошибке сохраняет полный прежний fallback order и guards.

Дополнены монотонные source/receive timings и provenance PLAYING: это состояние
воспроизведения, не доказательство применения ONLINE-очереди. Grace/native hooks,
offline-only, configured delay, Wi-Fi gate и PLAY ownership не менялись.
Весь prepare→bind gap нельзя приписывать PackageManager без следующего измерения.
[Состав и тесты](../tasks/2026-12-05-music-370.md).

## SprutHub

Некэшированный KDF исполнялся на spruthub-controller с Android nice10.
Для самой derivation кандидат временно устанавливает обычный приоритет0 и
восстанавливает исходный вfinally. Cache hit и другие задачи не затрагиваются.
BC1.85 обрабатывает Argon2 lanes последовательно на текущем потоке; параметрp
не означает дополнительные CPU-потоки. Криптография, ограничениястоимости,
TLS, challenge cache, отмена по поколению/сокету и команды прежние.

Добавлены init/generate, queue/monitor waits, wall/current-threadCPU и priority
readback. wall−CPU отмечается как неизвестная причина: это не доказательство
конкретного lock/scheduler/IO виновника. Ускорение FIELD OPEN.
[Состав и тесты](../tasks/2026-12-05-sprut-370.md).

## Навигатор и качество измерения

Снимки главного потока на2/5/8/12/18с уже были в3.6.9. FIELD показывает nativeLoad
и AssetManager/LayoutInflater; это недостаточно для безопасного переноса vendor
инициализации. Кандидат добавляет CPU завершённых inclusive Application/native/map
фаз, состояние главного потока, опоздание и стоимость sampler. Если sampler
проспал несколько сроков, выполняется одна актуальная выборка, бездогоняющего
burst. Лимиты12KiB/5samples/32frames, terminal/milestone reserve сохранены;
format3 совместим с прежним чтением1/2. Повторные изменения карты не нужны:
transparent_readback_unverified уже не равен отсутствию карты после368.

Устранение17с cold vendor startup **не подтверждено**; активныймаршрут и синяя
табличка требуют отдельнойFIELD-проверки. [Состав и тесты](../tasks/2026-12-05-nav-370.md).

## Экспорт

Новая отдельная история последних4процессов хранит first64/tail128 и64зарезервированных
session/ancs-startup milestones за первые120с. Обычный1600line tail остаётся прежним.
Coalesced writer, partial/omitted/pending/stale counters, redaction, TXT/ZIP hash
и manifest показывают пределы. Updater включён в существующий operations.log.
Clear защищает живой экспорт поколением и отбрасывает устаревшую запись до rename;
очистка диска остаётся асинхронной, гибель процесса до её завершения не даёт
гарантии durable clear. Нет IO под producer monitor. [Состав и тесты](../tasks/2026-12-05-export-370.md).

[Общий checkpoint](../tasks/2026-12-05-improvements-370.md) учитывает SOURCE/TEST/APK/PUBLISH/FIELD.
Известные внешние BLE/network/vendor причины и аппаратные gates не закрываются
этой реализацией. Не делается обещание мгновенного подключения или нулевойпотерижурнала.
