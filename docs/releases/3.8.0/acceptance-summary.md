# Матрица приёмки 3.8.0

09.12.2026. SOURCE/full TEST/APK/PUBLISH PASS: release475458176/latest380,
independent anonymous updater/APK readback и public source inventory PASS. FIELD OPEN. Runtime b7774037/tree3231ba49;
CI48339822655:2888Android/538XML+605Python,0failures/errors/skips.
[Протокол](README_RU.md), [closeout](../../tasks/2026-12-09-release-closeout-380.md),
[первоначальные критерии](../../tasks/2026-12-09-improvements-380.md).

| Требования | Выполнено / доказательство | Открыто |
|---|---|---|
| CARD-011/017/018/019/020/026, MAP-033/054; GATE-035/041/058/060 | Road-only callback fix; [18independent](card-independent/candidate-18-green.json),84author scoped отдельно, fullCI PASS; preserved source/route/identity/geometry/non-roadABA/freshness/budgets | Два экрана/30мин, far/near mapping, причины всех FIELD379 gaps/28,266с |
| NAV-019/021, MAP-017/032/034/040, NATRO-023; GATE-075/087/107 | Живая карта/native graphics/budgets сохранены; fullCI/native packaging/actual DEX pair PASS | KX11CPU/GC/frame pacing/coldstart/resize/physical pixels |
| ANCS-001…007/012…015, NOTIF; GATE-061/096 | RetentionRED→GREEN, phase/first-owner/late outcomes; [50Python/32JUnit scoped](ancs/scoped-verification.json) отдельно и полныйCI PASS; transport/radio/retry/Helper71 прежние | Native133/56с, update безreboot/новое уведомление/штатный Bluetooth/physical popup |
| UPDATE-CENTER-349 / S341 | Direct Android installer/verified APK path прежний, без собственного kill/restart; полныйCI/APK metadata PASS | Физическая установка и сохранность данных наKX11 |
| NATRO-031; MUSIC-WAVE-DIAG/MUSIC-BOOT-MOD342 | Generation→ONLINE, boundedDNSreason, queue age/PID/ambiguity; scoped16JUnit+1capture и fullCI с ZIP export PASS, nativeMusic8/retry/PLAY прежние | Внешний DNS, устойчивостьONLINE и текущий физический playback |
| DIAG-001…004/007/008/009, ANCS-006 | Prebinding/phase/recovery/provenance и bounded retention; fullCI/export PASS, raw private payload не добавлен | Нагрузка и диагностические цепочки наKX11; unknown external causes |
| REL-001…011/013…017, BASE-001/004/006; GATE-003/004 | Exact published source; [CIarchives](ci-archive-verification.json)/[recount](ci-test-recount.json), [independent APK](independent-apk-verification.json)/[actual native API](independent-native-api-verification.json), publisher14assets/13SUMS и [independent anonymous updater/APK](independent-public-channel-verification.json)/source inventory PASS; previous379 отдельно от packaging358 | Physical install-over и сохранность данных отдельно |
| REL-002; backup contract |78sources335…412→413/same/reject/schema/no mutation, [3owner review/inventory101](../../backup/2026-12-09-storage-review-380.json), actual migrationcase fullCI PASS | Physical fullrestore/powerloss |
| REL-013/014/016, KNOW-002/003 | Prerecord/failed CI/negative FIELD и итоговые receipts сохранены; current/knowledge/openquestions/index согласованы | Публикация и remoteverification отдельного docs commit |

REL-012 N/A: новый дизайн приборки не создаётся. Новый FIELD не получен;
успех CI/APK/API/publication не заменяет физическую проверку.

[Первый CI](ci-first-attempt.json) dd8e7ca остаётся FAIL:2888Android PASS отдельно,
Python596/errors1 до исполнения9decision cases. [Fixture correction](network-startup/fixture-correction/fixture-change.json)
localRED→10GREEN меняет только список реальных source dependencies; production и
assertions прежние. Полный повторb777 дал фактические605Python. Local/repeated
counts не суммируются с ним, intermediate CARD historicalABA failure сохранён.
