# 3.6.8 — приоритет ANCS перед дополнительной подпиской C5

До реализации: USER04.12 «Дорабатывай все», профильная часть общего
[плана](2026-12-04-improvements-368.md). Ветка release/natro-3.6.8,
HEAD/remote release/natro-3.6.7 `ced67fdbabbcc69edd5280485fd8835ce5b16ca1`;
локальные изменения остальных исполнителей сохранены. requirements check
PASS24/449; исходная revision d347682b00ad5b44, после параллельного обновления
root повторный поиск/read на35a4b6268a838ce5.

Прочитаны AGENTS, COMMON/CURRENT/routing и профильный checkpoint367;
ANCS/NOTIF и связанные01–02.12 уточнения. Поиск ANCS ID/NOTIF-001/GATE-061/096/
ATT/C5: просмотрены все103 snippets (часть совпадений C5 — SHA release,
не относится к транспорту); уточнённый поиск `C5 ` / `ATT ` — все19.
Прочитаны S156, S178, профильный фрагмент S305, S315, GATE-061/S160,
GATE-096/S141. Предыдущие timeout/recovery/sole-owner ограничения сохраняются.

Исследование: FIELD3.6.7 e2f NS→popup10.833с; CP→первый DS9.451с,
из них8.366с после write callback. Во время ожидания DS Natro поставил
SUBSCRIBE_CAR_REMOTE (16:07:37.301), завершение через1030мс. C5 writes,
telemetry и battery уже ждут requestTimers, но C5 subscribe проверяет только
pendingGatt. Это реальное несоответствие приоритета; его вклад в8.366с неизвестен.
Pre-existing записи уже исключены до очереди attributes; fresh request выбран
за1мс. Нельзя называть replay причиной задержки внутри iPhone/BLE или чистить
его очереди/перезапускать соединение без доказательства.

| ID / связь | Критерий | До реализации |
|---|---|---|
| NOTIF-001, ANCS-005/006 | Дополнительная C5 CCCD не занимает ATT между CP ACK и последним DS; после завершения ANCS подписка продолжается | OPEN actual-adapter test |
| ANCS-002/003/012…015, S178/S305, GATE-061/096 | Один owner, сериализация, прежние таймауты/close/drain; закрытие/freeze/смена owner отменяют отложенную подписку | OPEN tests; FIELD OPEN |
| ANCS-008…010 | C5 не отключается; прежний coalesced retry150мс запускает подписку после освобождения ANCS | OPEN progress test |
| REL-007/008/011, DIAG | Только synthetic fixture; журнал/секреты/версии не меняются; APK/PUBLISH общий root | OPEN |
| Backup | Нет storage/default/schema изменений в этой подзадаче | N/A; общий ANCS storage review у parent |

План: расширить только существующий guard C5 subscription условиями
deferredAncsRequest/requestTimers/controlRetryTimers. Один существующий таймер,
без новой очереди/reconnect/запросов, с прежним session/owner guard; предельное
ожидание незавершённой ANCS транзакции задаёт прежний15с watchdog.
Поведенческие тесты используют настоящий adapter и core, заменяя только
Android GATT/looper boundary. Полный Android CI/APK/FIELD до выполнения OPEN.

## Реализация и локальная проверка

SOURCE: guard дополнительной CCCD теперь соответствует C5 writes/telemetry/
battery: ждёт pendingGatt, deferredAncsRequest, requestTimers и role-control
retry. Прежний coalesced150мс таймер проверяет closed/frozen/READY/exact owner
перед повтором. Lifecycle/recovery/timeout, parser, privacy и C5 wire прежние.
Это устраняет дополнительный локальный ATT-трафик в окне ответа ANCS,
не доказывает устранение8.366с внутри iPhone/BLE или всех10.833с до popup.

LOCAL TEST: `tools/tests/test_ancs_c5_priority.py` **4/4 PASS** — исполняются
без изменения извлечённые production методы subscribe/schedule/clear;
подменены только границы GATT/таймера/готовности. Проверены8.366с ожидания DS,
один timer, прогресс на том же owner после завершения, deferred ANCS и
role-control priority, reset/closed/frozen/not-ready/смена owner. Negative
control с прежним guard в изолированном harness:3/3 ожидаемых failures,0errors;
общий исходник для этого не менялся. Прежние attempt recovery/empty-owner
portable tests **16/16 PASS**. `git diff --check` PASS.

Android actual-adapter **5 Robolectric tests добавлены, выполнение OPEN** до
общего CI: реальный adapter, production request watchdog/cancel и scheduling,
подмена Android BluetoothGatt на счётчик CCCD и paused looper. Публичная
проверка не выдаётся за физический Bluetooth. SOURCE и локальные TEST закрыты
по строкам выше; полный TEST/APK/PUBLISH/FIELD и GATE-061/096 OPEN у root.
Storage/default/schema не изменены (Backup N/A этой части).


## Общий выпуск3.6.8 — итог04.12

SOURCE/TEST/APK/PUBLISH PASS в runtime65e3ae295b64d71b643b90bee38c237d8ae2d8f7:
CI47347898501 —2743 Android/374 Python,0errors/failures/skips;
publisher47351398487 SUCCESS, три public updater/APK readback PASS.
[Общий протокол](../releases/3.6.8/README_RU.md) и [матрица](../releases/3.6.8/acceptance-summary.md)
содержат фактические bytes/проверки. Ранние OPEN выше — исторические checkpoints;
все FIELD ограничения этого scope сохраняются.
