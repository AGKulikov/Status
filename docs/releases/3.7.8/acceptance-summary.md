# Матрица приёмки 3.7.8

Первый CI48105447188 сохранил FAIL:2859Android/3assertion failures,0errors/skips.
После test-only correction новый полный CI48108638189 завершён SUCCESS;
APK PASS по независимой проверке signed pair/native boundary. Publisher48112337375
SUCCESS; stable/latest378/release474052483 опубликован. Независимый anonymous
[APK/updater52/24 readback](independent-public-channel-verification.json),14assets/13SUMS
и полный source inventory PASS. SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.
Новый SOURCE `4ade5d32623fc1b84a29fef648db3aa62695f81d`, tree
`ab36e63eda08855a5eae5e7c302a996267743358` опубликованы/remote verified;
29-method correction GREEN, runtime unchanged. LOCAL568 относится к snapshot
до этих test-only правок. Новый [recount](independent-ci-test-recount.json):2859
Android/535 XML и568 Python,0failures/errors/skips; две XML копии byte-identical,
required migration case и [три бывших failures](previously-failed-contracts-ci2.json) PASS.
[Этапы выпуска](../../tasks/2026-12-08-release-closeout-378.md).
Исходный prerecord и полный перечень связей —
[checkpoint](../../tasks/2026-12-08-improvements-378.md).

| Требования | Выполненная работа / доказательство | Открыто |
|---|---|---|
| CARD-011/017/018/019/020/026; MAP-033/054 | Lifetime отрицательных конкурентов, action identity, owner-unbound common MAIN payload;3source-bound RED→GREEN;21observer/matcher methods,10consumer и9independent pipeline PASS в своих границах; полный CI/actual APK PASS | Physical HUD/DIM и причинность всех FIELD gaps |
| CARD/GATE-035/041/058/060; CARD-025/GATE-077 | Full candidate universe, native timing, ABA/mutation/failure guards, UNKNOWN блокирует; новая fixed-команда побеждает старый GPU payload. Частично выполненный failed native setter отзывает cached field до успешной замены; original throwable сохранён | Оба экрана/30мин/USER-off/stale/дорожные данные на машине |
| NATRO-023/GATE-075; NAV-019/021/GATE-087/107 | Worker-only pixels;630legacy+330group fresh,0map-group,8cancellation PASS; max22,378,042/25,165,824work; mixed CPU/31,085MBstress allocation. Прежние900мс/quality/FPS; MAIN-only group | KX11 CPU/allocation/GC/frame pacing/cold-start; synthetic scope не закрывает GATE-075 |
| ANCS-001…004/006/012…015; NOTIF-001/005/006; GATE-061/096 | Actual owner-scoped issued reassert count, поздний133 без дополнительного окна; independent replay/77Java/55focused Python в своих границах; полный Android CI/actual APK PASS | Native133, update без reboot и физическое уведомление |
| UPDATE-CENTER-349; NAV lifecycle376 | Direct installer и exact failed-endpoint teardown376 сохранены; forced kill/radio reset/unpair не добавлены; полный regression CI PASS | Фактическое обновление377→378 без reboot |
| NATRO-031; MUSIC-BOOT-MOD-342/MUSIC-WAVE-DIAG; BOOT-338/ANR-343 | Дополнительные retained каналы проверены: старые crash/ANR byte-identical, новый SprutRPC47мс, media position растёт; новых доказанных причин runtime правки нет | Исходные FIELD gates; отсутствие новых записей не доказывает отсутствие событий вне retention |
| DIAG-001…004/007/008/009; REL-008/011/014 |11channel SHA/size/CRC; delta/retention gap различены; bounded full-window counters/conflict mask без route/peer/text/pixels | Корреляция причин и реальные пиксели; primary outcome не доказывает отсутствия вторичных причин |
| REL-001…011/013…017; BASE-001/004/006 | SOURCE4ade5d32/treeab36e63e опубликованы; exact-source CI/recount и stable signed411/655 pair/API28/native boundary/DEX pair PASS; publisher48112337375 SUCCESS/stable latest378;14assets/13SUMS/exact source inventory и independent APK/updater52/24 readback PASS; previous signed377 отдельно от packaging358; tooling review PASS, private signing material вне Git | Физическое install-over и прочие FIELD gates отдельно |
| REL-002; backup/defaults | Минимальный ceiling410→411; actual new test body76sources335…410/same411/reject334/412/schema/no mutation;2owner review/101inventory/6tests PASS; required migration case в полном Android CI PASS | Restore/powerloss FIELD |

Нет N/A из-за отсутствия доказательств. Health runtime changes N/A только потому,
что новый архив не установил новую причинную ошибку для такого изменения.
Новое software evidence не отменяет отрицательный FIELD377. Targeted/repeated
прогоны не прибавляются к числу тестов полного CI.
