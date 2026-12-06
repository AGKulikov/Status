# Приёмка кандидата 3.7.3

Источник статуса — [checkpoint](../../tasks/2026-12-06-source-recovery-373.md).
SOURCE implemented / опубликован: `2ad8fdb1d1c46a9f2fd57c8be8ffb11aee126ce3`,
tree `57425395dbf81de3deb723e55d1df3b60a4444b7`. Local TEST PARTIAL:
Android2840 PASS, Python466/1failure; fixture-only retry1PASS, full retry/CI OPEN.
APK/PUBLISH выпуска/FIELD OPEN. Частичные наборы не складываются с полными.

| Требования / gates | SOURCE / TEST до freeze | Оставшийся критерий |
|---|---|---|
| CARD-011/017/018/019/020/026; GATE-035/041/058/060 | Pending-owner shadow и sticky-invalid воспроизведены:4 regressions FAIL на baseline, core24 независимо PASS; already-bound exact свежий owner,4invalid bits и chronology; независимый review PASS | Reset без новой полной native команды OPEN; main card policy/guards сохранены, реальные метры/оба дисплея FIELD |
| CARD-026; MAP-033/054; GATE-058/060 | Projection/GPU-frame mismatch воспроизведён; geometry-only previous capture + exact new pixels/all competitors;11 новых cases, observer/composition35 PASS, независимый review PASS | Proof TTL/two absences/reset сохранены. Точная причина прежних FIELD40/86с и синхронные pixels OPEN |
| CARD-013/017; CLUSTER-025; GATE-041/058/064 | Live NAV_MANEUVER_ARROW original-only parity: semantic/недопустимый legacy fallback удалены, editor preview/LANES сохранены. Baseline17/3FAIL;5новых cases, final app36 и независимый review PASS | Только исходный допустимый знак и actual bitmap footprint; реальные pixels FIELD |
| MAP-017/020/032/033/034/037/038/039/040/054/055/060/062/066/067/070/071; GATE-019/020/026/060/063/099/109 | Bounded composition diagnostics, lifecycle/reporter teardown+throw в35 PASS. Пустой прозрачный icon-space: baseline1 FAIL, painted-bounds fix в final app36 PASS; независимый review PASS. SOURCE-порядок слоёв и app masks сверены | Fixed points/MAP-040/settings сохранены; плотный маршрут/геометрия FIELD, полного source inventory не заявлено |
| DIAG-001…004/007/008/009; NAV-019/020/021; NATRO-031 | Phone queue до initialize и error stage/class/elapsed исправлены;6queue+11incident+1startup PASS. Cluster standalone/composite telemetry/footprint/arrow36 PASS | Нет GPS/raw pixels/payload, новых root/settings/schema; startup/Sprut behaviour не меняется |
| ANCS-003/006/013/015; GATE-061/096 | Только phone journal observability; transport/radio/sole owner/ATT/teardown и Helper71 прежние | Пользователь Helper не запускал/не открывал; ANCS с работающим Helper не проверен,133 не объявлен исправленным |
| GATE-007/058/060 | Targeted regressions PASS; полный CI OPEN | 30 минут с/без маршрута и 3 возврата из фона FIELD |
| BASE-004/006; SETUI-004; backup | Contract прежний;70migration PASS,335…405→406/same406/reject334/407/schema; inventory101 PASS | Полный restore/power-loss FIELD |
| REL-001…017 |48 staging/startup,29+6 отрицательных release checks и32 actual previous-APK API declarations PASS | Initial exact public source PASS; full CI/signed pair/API28/payload/readback OPEN; физическая установка FIELD |

Новых canonical ID и отмен действующих правил нет. Предыдущие отрицательные
результаты сохраняются. Для каждого реализованного health изменения отдельные
scope/основание и regression записаны; независимый review PASS.
Первая combined health попытка имела один startup fixture failure из-за общего
static state; после исправления изоляции весь focused набор88 PASS. История
неудачи сохранена; результаты разных targeted наборов не суммируются.
Первый composite набор27 содержал один неверный fixture dispatch для штатно
нормализованного route summary; fixture исправлен,3actual journal cases добавлены,
итог30 PASS. Renderer policy ради теста не менялась.

Первый полный Android2840/0failures/errors/skips и Navigator javac/D8+7static PASS.
Python466/1failure/0errors/0skips: отсутствовало поле compositeCommandLayout в
Cluster replay fixture. Fixture-only fix использует реальный ManeuverCardLayoutState,
сохраняет assertions и production; isolated1PASS. Полный повторный Python и CI
не выполнены; первоначальная ошибка и её исходное дерево сохранены в checkpoint.
