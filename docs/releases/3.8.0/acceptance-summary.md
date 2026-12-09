# Матрица приёмки кандидата3.8.0

09.12.2026. Production scopes заморожены/scoped SOURCE/local TEST PASS. Первый
опубликованный source dd8e7ca/tree5ad06ba получил полный CI48336370381 FAIL:
Android2888/538XML PASS отдельно, Python596/errors1 в fixture,9сценариев класса
не выполнены. [Receipt](ci-first-attempt.json). Final CI/APK/PUBLISH OPEN,
FIELD OPEN; test-only correction локально10PASS, требуется новый source и полный повтор.
Эта матрица не является разрешением обойти gates.
[Протокол](README_RU.md), [prerecord](../../tasks/2026-12-09-improvements-380.md).

| Требования | Текущее свидетельство | Открыто / обязательная проверка |
|---|---|---|
| CARD-011/017/018/019/020/026, MAP-033/054; GATE-035/041/058/060 | [Причинный replay/fix](../../tasks/2026-12-09-card-380.md), [independent18GREEN](card-independent/candidate-18-green.json), baseline15PASS/3RED и author84scopedPASS отдельно; intermediate non-roadABA blocker preserved and corrected; identity/epoch/owner/competitor/geometry/freshness guards tested | Общий exact-source commit/tree/fullCI/APK; оба экрана/30мин и exact FIELD cause |
| NAV-019/021, MAP-017/032/034/040, NATRO-023; GATE-075/087/107 | Живая карта/оригинальная графика/budgets — сохраняемые требования | Worker/deadline/regression/performance проверки, physical KX11CPU/GC/frame pacing/resize/coldstart |
| ANCS-001…007/012…015, NOTIF; GATE-061/096 | [Диагностический scope](../../tasks/2026-12-09-ancs-380.md): SOURCE/local50Python+32JUnitPASS, retentionRED→GREEN; transportpolicy unchanged | Independent review/fullCI; actual ready/new notification/update withoutreboot/штатный Bluetooth FIELD |
| UPDATE-CENTER-349 / S341 | Direct Android installer обязателен; собственного kill/restart workaround нет в плане | Регрессии прежнего verified APK/installer path и физическая установка |
| NATRO-031; MUSIC-WAVE-DIAG/MUSIC-BOOT-MOD342 | [Network scope](../../tasks/2026-12-09-network-380.md): SOURCE/local16JUnit+1capture replay PASS; bounded provenance без изменения retry/PLAY/nativeMusic | Independent review/fullCI с actual ZIP export; FIELD DNS/online/playback |
| DIAG-001…004/007/008/009, ANCS-006 | Реализованы prebinding/phase/recovery/provenance причины и retention; scoped tests в профильных receipts без private payload | Полный CI с actual export и нагрузкаKX11; bounded async/fail-open/clear/rotation/export/loss сохраняются |
| REL-001…011/013…017, BASE-001/004/006; GATE-003/004 | Prerecord686c2db4/tree5c8357ea и source1 dd8e7ca/tree5ad06ba опубликованы; [tooling local review](release-orchestration-review.json) PASS; previouspair379 отделён от packagingbaseline; [первый CI FAIL](ci-first-attempt.json) сохранён | Новый exact source после fixture correction, полный CI/recount, actual signed pair/API28/signer/v2/v3/align/install-over379/native boundary/DEX, publication/public readback/source inventory |
| REL-002, backup contract | [Local migration](migration-verification.json): exactnewcase baselineRED/currentGREEN,78sources335…412→413/same/reject/schema/no-mutation, historicalmethods unchanged; [3owner review/inventory101](../../backup/2026-12-09-storage-review-380.json), inventory6+archivecore1PASS | Полный AndroidCI; FIELD fullrestore/powerloss |
| REL-013/014/016, KNOW-002/003 | Prerecord и исходный отрицательный FIELD379 сохранены; отчёты ведутся по фактам | Final source/test docs согласование, remoteverification; unknowncauses не закрывать |

Первый Python failure и test-only correction:
[CI receipt](ci-first-attempt.json),
[RED→GREEN10scoped](network-startup/fixture-correction/fixture-change.json).
Девять historical decisions и один provenance capture прошли без изменения
assertions или production. Первый CI остаётся FAIL; exact-source повтор обязателен.

REL-012 N/A: новый дизайн приборки не создаётся. Helper/MusicAPK/native Bluetooth
policy не меняются без отдельного причинного основания и соответствующего scope.
Ни одна неизвестная FIELD причина не превращается в PASS из-за новой диагностики.
Targeted/repeated/source synthetic counts не суммируются с fullCI.
