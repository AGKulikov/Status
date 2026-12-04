# FIELD 3.6.8 — 04.12.2026, уточнение после обновления

Источник: Natro-diagnostics-8022328700909719502.zip, SHA256 `d866306144293ad5d6dfee6ba17bb94fe9a2fde237b36b4c93a6eab830dd9d3f`.
ECARX KX11 Android9; Natro3.6.8/code208021401. CRC архива и SHA каналов
manifest проверены. Исходные журналы содержат личные данные и не публикуются.

## Исправление прежнего вывода

Первоначальный ответ рассмотрел два холодных запуска и ошибочно распространил
успех ANCS на весь экспорт. USER сообщил: «Анкс после обновления натро сразу
не подключился». Проверка warm session подтверждает отказ, а не только задержку:
20:49:23 CONNECTING; 20:49:31 первый8с timeout; два same-wrapper повтора;
20:49:53 CONNECTION status133; 20:50:01 доказанное retirement;
20:50:04 новый wrapper снова без callback; 20:50:23 radio off/shutdown.
READY в этой сессии отсутствует. Примерно59с от первой попытки до выключения.
Состояние телефона/радиостека не позволяет доказать первопричину внешнего отказа.

## Остальные наблюдения

- Два cold ANCS READY на27.209/25.887с boot; popup submitted через3.809/1.847с
  от наблюдения NS. Физические пиксели этим не подтверждены. APP_NAME9/13мс,
  store_lock_wait0; это не общая гарантия отсутствия конкуренции.
- Sprut first connect→ONLINE20.059/9.605с. DNS retirement сработал; в первом boot
  остались DNS10с и поздний SSL read abort. Во втором старый conn1 DNSfailure
  пришёл после ONLINE conn2 и не является новым отказом действующего соединения.
  Auth сохраняет3.816/6.553с, key derivation2.863/4.275с и slash-guard restarts.
- Music6: schedule26251; native5с delay; offline selected31479;
  QUEUE_APPLIED OFFLINE31482. Это доказанная применённая очередь, не доказательство
  отсутствия интернета и не атрибуция звучащего трека: PLAYING наблюдался раньше26965.
  NATIVE_SERVICE_AVAILABILITY FULL не равен проверке доступности сервера.
- Navigator endpoint trusted hello через16.214/15.947с отdispatch. Строка
  mod3.6.7 жёстко задана в NavigatorStartupTrace и не доказывает старый APK.
  ROUTE_INACTIVE не позволяет принять/отклонить синюю табличку на маршруте.
  transparent_readback_unverified не доказывает физическое отсутствие карты.
- Нового Natro crash/ANR нет; старые crash/ANR не приписываются этому выпуску.
  process_died com.ecarx.dimmenu — отдельное lifecycle событие, не Natro ANR.
- Диагностический writer без drops/errors, восстановлен оборванный хвост1873байт.
  phone bounded1600lines; история за пределами экспорта неизвестна.

## Продолжение

USER «Устраняй все»: [кандидат3.6.9](../tasks/2026-12-04-improvements-369.md).
Приоритет ANCS после обновления, native Music race, потерянные DNS recovery
сигналы и точная версия/фазы Nav. Внешние BLE/vendor startup причины и
active-route/длительная FIELD-приёмка остаются OPEN. Ранее положительные cold
наблюдения сохраняются; они не отменяют warm отказ.
