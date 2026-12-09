# 09.12.2026 — не блокировать MAIN при инвалидировании навигационного кэша

До production edits. USER «Исправляй все» после FIELD378. Рабочая ветка
`release/natro-3.7.9`, base `09fde4549071e0aa2412508d48a818a2c9477728`, тот же
commit находится в `origin/release/natro-3.7.8`; существующие изменения сохраняются.
`requirements.py check`:24modules/449canonical rows PASS, revision
`43b4c7d57734fd02`. Это подзадача379, без самостоятельной публикации.

Прочитаны AGENTS, COMMON/CURRENT, README маршрутизации, NAV, затронутые NATRO
и GATE строки, FULL_BACKUP_CONTRACT (границы, runtime-cache review, snapshot/
activation/defaults), FIELD378 и источник стека. Поиск по всему ledger:
`NAV NATRO DIAG broadcast Binder notifyChanged onUnbind IPC главн блокир зависан`
(293sections, страницы0/30/90/100/200); дополнительный поиск
`broadcast Binder notifyChanged onUnbind очеред поток` и matches длинного S162.
Выбраны S102/S106/S178/S341/S348@43b4c7d57734fd02, NAV lifecycle и NATRO hot-path.
Результаты по автомобильным командам, музыке, QNX и визуальной геометрии
исключены из изменения: меняется только invalidation ACTION_UPDATED без payload,
не команды, источники, маршруты или pixels. Физические и старые FIELD отказы
не закрываются; новый canonical ID не вводится.

Доказательство: FIELD378 archive SHA256
`256794080be7b28f5e632d9440f60f4e1a33b1591ef097c357f2a833c02c9d44`,
09.12.2026, outgoing377 main watchdog2462мс (`journal.log:2410`):
onUnbind→disconnectCurrentClient→NavigationDataRepository.clear→notifyChanged
→Context.sendBroadcast→Binder. Цепочка сохранена в378. Исходные личные логи
в Git не копируются. Стек доказывает blocked IPC site, не причину системного
ActivityManager stall и не новый ANR378.

| ID / уточнение | Требование / зависимости | Проверка и исходный статус |
|---|---|---|
| NATRO-001/003/004/023, S102 | MAIN не ждёт Binder; безопасная последовательность UI, bounded/coalesced работа без снижения freshness/FPS/quality | RED→GREEN actual clear/notify with blocked send; concurrent/reentrant/end-of-drain/rejection/error tests OPEN |
| NAV-004/005/006/010/011/012/014/019/020/021, S341 | endSession/clear остаются синхронными; старые route/session не восстанавливаются из отложенного уведомления; map lifecycle/guard не меняется | Replay clear→new data while send stalled; exact bridge teardown unchanged; existing navigation regression OPEN |
| NATRO-028, DIAG-001…004, REL-014, S106/S348 | Ошибка notify не прерывает обязательный cleanup; журнал ограничен, без route payload; старый watchdog не объявляется новым378 ANR | failure/recovery tests, bounded diagnostic event OPEN |
| S178; REL-002; backup contract | Runtime RAM publish/clear сразу, прежний5s persistence/boot freshness, prefs/keys/defaults/schema без изменений | Diff/owner review NavigationDataRepository; inventory после совместного review OPEN |
| GATE-007/009/021/075/107 | Длительный маршрут, update/reconnect, cold start и KX11 frame pacing проверяются физически | FIELD OPEN; JVM и source не заменяют KX11 |
| REL-007/009/010/011 | SOURCE/TEST/APK/PUBLISH/FIELD отдельно | Здесь local SOURCE/TEST, общий release379/CI/APK/PUBLISH у ведущего агента OPEN |

Состав: `NavigationDataRepository` и новый dispatcher с исполняемыми тестами;
`NavigationHudEndpointService` только если actual-path replay докажет необходимость.
Уведомление не переносит snapshot, epoch или clear-command: consumer всегда
читает актуальное состояние. Один writer не создаёт очередь старых состояний.
Отказ executor не допускает caller-runs на MAIN; состояние ожидания сохраняется
для следующего запроса. Финальные recovery/bounds и результаты будут записаны
после тестов и независимого review.

Итог реализации: `clear`, `persist`, boot-session invalidation, весь
`NavigationHudEndpointService` и `RuntimeSnapshotPreferences` не менялись
(проверены исходные тела/полные файлы относительно base). Меняется только
`notifyChanged`: RAM/authority публикуются синхронно, package-scoped
`ACTION_UPDATED` отправляется одним process-lifetime worker. Receiver читает
текущее RAM-состояние; сообщение не содержит снимок, epoch, маршрут либо команду
очистки. При позднем delivery очистка старого route не перезаписывает новый.

Границы dispatcher: максимум один worker, очередь executor ёмкостью1 и один
заменяемый pending signal. Нет caller-runs, emergency thread или привязки к
`endpoint.onDestroy`. Блокирующий send и failure callback выполняются вне monitor
dispatcher. Submission rejection сохраняет pending; один concurrent request,
пришедший во время отказа, получает один дополнительный submission attempt.
Последующие отказы ждут нового request без рекурсивного busy-loop. При send
RuntimeException — не более двух неудачных send за drain, затем pending остаётся
до нового request; свежий signal не заменяется старым. Журнал — одна запись на
эпизод до успешной отправки, только stage без route/user payload. RuntimeException
диагностики изолирована. Error не скрывается, но `finally` освобождает claim;
последующий request не зависает за мёртвым worker.

| Проверка | Результат |
|---|---|
| Точное тело `onUnbind→disconnectCurrentClient→clear→notifyChanged` с блокирующим Context IPC, base378 | EXPECTED RED: возврат cleanup не укладывается в окно, пока send заблокирован |
| Тот же replay с текущим production source | GREEN: cleanup возвращается при заблокированном send; RAM clear/endSession синхронны; sender не удерживает repository monitor; burst10000 даёт один trailing signal; reconnect сохраняет новый route |
| `NavigationChangeDispatcherTest`,14 JUnit методов, скомпилированных вместе с production helper | PASS: coalescing/reentrant requests,1000terminal races, rejection/racing rejection/permanent rejection, RuntimeException/error diagnostic/transport/executor, bounded retries, shutdown без caller-runs |
| Existing `test_navigation_bridge_disconnect`,8 случаев | PASS |
| Независимый actual-helper review,9 случаев | PASS:60000updates,2000terminal races, rejection/shutdown/errors; сохранён дополнительный RED на раннем helper и GREEN после `finally` |
| `requirements.py check` | PASS:24modules/449canonical rows |
| Storage owner review | `NavigationDataRepository` notify-only; prefs/keys/schema/defaults/restore policy неизменны; общий inventory ведётся release379 coordinator |

Воспроизводимое baselineRED/currentGREEN и SHA256 production/test source:
[`ipc-main-thread-replay.json`](../releases/3.7.9/ipc-main-thread-replay.json).
Независимые исходники, runner и результаты:
[`ipc-independent/README.md`](../releases/3.7.9/ipc-independent/README.md).
Команда текущих portable проверок:
`python -m unittest tools.tests.test_navigation_change_dispatch tools.tests.test_navigation_bridge_disconnect -v`
(Java21, локальный javac wrapper). Эти14 JUnit методов также находятся в обычном
`app/src/test` для Android CI.

SOURCE PASS; LOCAL JVM TEST PASS. Полный Android CI/APK/PUBLISH — общий release379
gate, отдельно от этих результатов. FIELD GATE-007/009/021/075/107 остаются OPEN:
fixtures не проверяют реальный ActivityManager/Binder, графику/кадры KX11 или
длительный физический маршрут. Изменение не заявляет исправление причины
системного Binder stall; оно исключает ожидание этого IPC на MAIN Natro.
