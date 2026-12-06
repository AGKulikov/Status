# Приёмка 3.7.1 по затронутым требованиям

SOURCE/TEST/APK PASS относятся к опубликованному source
`e2e830aafb97b7af17cec8dc6d91dfd7cca32296`, tree
`f103d9de2eca0b5b78d61d5e4f428bcc955102aa`,
[CI47663166309](https://github.com/AGKulikov/Status/actions/runs/47663166309)
и точной [подписанной паре](independent-apk-verification.json).
PUBLISH PASS: [publisher/readback](publisher-public-channel-verification.json); FIELD OPEN.

| Область / требования и gates | SOURCE / TEST | APK / FIELD |
|---|---|---|
| Порядок слоёв: MAP-017/020/034, CARD-026, GATE-019 | Primary root включён auto/manual; layer-order regression в полном CI PASS | APK payload из проверенного tree PASS; визуальная очередность FIELD OPEN |
| Primary: MAP-032/033/038/054/062, CARD-018/026, GATE-020/026/058 | Одинаковый body, strict native fallback, displayed/pending slots, immediate invalid withdrawal; geometry/loading/ownership replays PASS | APK payload PASS; GPU/handoff/плотные коллизии FIELD OPEN |
| Обязательные объекты: MAP-037/038/040/051/063, GATE-019/026 | Hidden/pending cameras не блокируют, fixed points и MAP-040 сохранены; coordinator/camera tests PASS | APK payload PASS; точный показ FIELD OPEN |
| App composition: MAP-017/032/034, CARD-026, SETUI-004, CLIP | Independent masks, stable future metrics и blink bounds; draw/IPC/geometry replays PASS | 11 checks фактической пары bit17/message23 PASS; clipping/fade/GPU FIELD OPEN |
| Планирование: MAP-032/038/063, GATE-026/063 | Coalescing/deferred/reentrancy/cancel, stale generation/dims/revision и ранняя маска PASS; WeakReference ABI подтверждён фактическими declarations | APK payload PASS; camera motion на устройстве FIELD OPEN |
| Native events/финиш: MAP-034/055/060/063/064, GATE-019/063/099 | Upload ready/owner и фактическая geometry перед reserve; native API/actual-method tests PASS | APK native boundary PASS; масштаб/кадр FIELD OPEN |
| Route/live свет: MAP-040/051/063, GATE-019/026 | Atomic ready/fresh handoff, retained preseed, immediate invalid withdrawal; handoff regressions PASS | APK payload PASS; фаза/таймер/видимость FIELD OPEN |
| Freshness: CARD-011/017/018/019/020/026, MAP-033/054, GATE-058/060 | Native clock/serial, exact binding/owner/epoch/identity, no cross-source rollback; focused replay и полный CI PASS | APK payload PASS; реальные метры/содержимое до HUD viewport FIELD OPEN |
| Альтернативы: MAP-055/060/062/066/067/070/071, GATE-063/099/109 | Same-route lifecycle, optional callout и видимая отдельная ветка/100м сохранены; geometry/lifecycle PASS | APK payload PASS; реальные развязки FIELD OPEN |
| Sprut: NATRO-031, DIAG-001/003/004/009, REL-008/011/014 | Current lease/history/async owner и opt-out/in guards; focused50 плюс общий Android CI PASS, RPC/crypto/retry прежние | APK payload PASS; длительная сводка/соединения FIELD OPEN |
| Backup: BASE-004/006, SETUI-004 | 68 migration tests PASS:335…403→404/same404/reject334,405/schema; reviewed inventory101, прежние types/defaults/unknown | APK version404 PASS; физическое восстановление/power-loss FIELD OPEN |
| Выпуск: REL-001…011/013…017 | Опубликованный exact tree и CI2816/452 без ошибок/пропусков; новые canonical ID не нужны | Package/version/88+102labels/signer/v2/v3/API28/zipalign/CI payload/реальная pair IPC PASS; publisher/readback PASS; install FIELD OPEN |

REL-012 не вводит отдельное ожидание дизайна: выполняются прямо порученные
исправления; пользовательская компоновка не переработана. REL-016 сохраняет
прежние знания и ограничения: новых автомобильных IDs/команд/физических эффектов
этот выпуск не устанавливает. Непроверенные аппаратные критерии не помечены N/A.

Полные итоговые счётчики: Android2816 и Python452,0failures/errors/skips.
Focused проверки пересекаются с ними, их нельзя прибавлять. Предыдущие неудачные
попытки и исправления fixtures описаны в [протоколе](README_RU.md).
