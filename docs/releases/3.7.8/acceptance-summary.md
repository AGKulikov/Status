# Матрица приёмки 3.7.8

Статус после первого source freeze и failed CI48105447188:2859Android/3assertion
failures,0errors/skips. Test-only correction требует нового полного CI. Окончательные результаты
вносятся после соответствующей проверки. Полный CI/APK/PUBLISH пока OPEN.
Исходный prerecord и полный перечень связей —
[checkpoint](../../tasks/2026-12-08-improvements-378.md).

| Требования | Выполненная работа / доказательство | Открыто |
|---|---|---|
| CARD-011/017/018/019/020/026; MAP-033/054 | Lifetime отрицательных конкурентов, action identity, owner-unbound common MAIN payload;3source-bound RED→GREEN;21observer/matcher methods,10consumer и9independent pipeline PASS в своих границах | Android CI/APK; physical HUD/DIM и причинность всех FIELD gaps |
| CARD/GATE-035/041/058/060; CARD-025/GATE-077 | Full candidate universe, native timing, ABA/mutation/failure guards, UNKNOWN блокирует; новая fixed-команда побеждает старый GPU payload. Частично выполненный failed native setter отзывает cached field до успешной замены; original throwable сохранён | Оба экрана/30мин/USER-off/stale/дорожные данные на машине |
| NATRO-023/GATE-075; NAV-019/021/GATE-087/107 | Worker-only pixels;630legacy+330group fresh,0map-group,8cancellation PASS; max22,378,042/25,165,824work; mixed CPU/31,085MBstress allocation. Прежние900мс/quality/FPS; MAIN-only group | KX11 CPU/allocation/GC/frame pacing/cold-start; synthetic scope не закрывает GATE-075 |
| ANCS-001…004/006/012…015; NOTIF-001/005/006; GATE-061/096 | Actual owner-scoped issued reassert count, поздний133 без дополнительного окна; independent replay/77Java/55focused Python в своих границах | Полный Android CI/APK; native133, update без reboot и физическое уведомление |
| UPDATE-CENTER-349; NAV lifecycle376 | Direct installer и exact failed-endpoint teardown376 сохранены; forced kill/radio reset/unpair не добавлены | Полные regression CI; фактическое обновление377→378 без reboot |
| NATRO-031; MUSIC-BOOT-MOD-342/MUSIC-WAVE-DIAG; BOOT-338/ANR-343 | Дополнительные retained каналы проверены: старые crash/ANR byte-identical, новый SprutRPC47мс, media position растёт; новых доказанных причин runtime правки нет | Исходные FIELD gates; отсутствие новых записей не доказывает отсутствие событий вне retention |
| DIAG-001…004/007/008/009; REL-008/011/014 |11channel SHA/size/CRC; delta/retention gap различены; bounded full-window counters/conflict mask без route/peer/text/pixels | Корреляция причин и реальные пиксели; primary outcome не доказывает отсутствия вторичных причин |
| REL-001…011/013…017; BASE-001/004/006 | План411/655; previous signed377 отдельно от packaging358; tooling review PASS, private signing material вне Git | Exact-source публикация/CI/signing/actual APK/native boundary/DEX pair/public readback/source inventory |
| REL-002; backup/defaults | Минимальный ceiling410→411; actual new test body76sources335…410/same411/reject334/412/schema/no mutation;2owner review/101inventory/6tests PASS | Полный Android CI; restore/powerloss FIELD |

Нет N/A из-за отсутствия доказательств. Health runtime changes N/A только потому,
что новый архив не установил новую причинную ошибку для такого изменения.
Новое software evidence не отменяет отрицательный FIELD377. Targeted/repeated
прогоны не прибавляются к числу тестов полного CI.
