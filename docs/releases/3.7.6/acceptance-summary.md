# Матрица приёмки 3.7.6 — до exact-source CI

08.12.2026. Рабочая ветка `release/natro-3.7.6`, база
`9b4fe9c2d1619753aac6637663918a2aba0a252c`. SOURCE ниже означает локальную
реализацию; runtime commit/tree и удалённая публикация ещё OPEN. Последний
выданный комплект375 не меняется этим статусом.

| Требования / область | SOURCE и локальные проверки | Следующий gate / состояние |
|---|---|---|
| UPDATE-CENTER-349; REL-002/005/006/017 | Direct checked APK→Android installer для3целей; специальная Activity/gate/fence удалены.6tests/14JVM scenarios и8channel/identity PASS | Полные Android intent/UI, tamper/signature/package/permissions/cancel/retry в exact CI OPEN; Android installer FIELD OPEN |
| ANCS-001/002/003/006/012…015; DIAG; GATE-061/096 | Bounded passive observation exact closing owner; diagnostic failure не прерывает cleanup; late callback сохраняет2сsettle.54distinct focused tests PASS | Полный Android/Python CI OPEN; native133 cause, реальные recovery time/notifications и GATE-061/096 FIELD OPEN |
| NAV-004/005/006/010/011/012/014/019/020/021; GATE-007/009/021/043/087/107 | Exact failed endpoint отозван до renderer teardown; повторный teardown/retry подавлен, новый endpoint защищён от старого failure.8production-method regressions PASS | Полный Android/native/actual DEX pair CI/APK OPEN; общий ServiceConnection lifecycle и физические карты FIELD OPEN. Связь с ANR375 не доказана |
| CARD-011/017/018/019/020/026; MAP-033/054; GATE-035/041/058/060 | Изменений matcher/source/TTL/графики/настроек этим составом нет | Отрицательный FIELD375 сохраняется; initial proof/pixels/непрерывность OPEN |
| DIAG-001…004/007/008/009; REL-008/011/014 | Bounded dispatch после startActivity, completion=unobserved; synthetic fixtures и отсутствие raw private logs | Полная диагностика нового поведения и KX11 load FIELD OPEN; dispatch не равен установке/пикселям |
| REL/BASE; GATE-002/003/004/006 | Кандидат Natro208021409 + Navigator739564653, +1 к375; Music8/Helper71 прежние | Exact source freeze/review/publication, полный CI, signer/API28/v2/v3/one signer/zipalign, metadata install-over375, native/command pair, publisher/readback OPEN |
| Backup/defaults | [Review4owners](../../backup/2026-12-08-storage-review-376.json): прежние101owners/access kinds/policies, новых prefs/keys/defaults/schema/roots нет. Inventory101/6tests и independent ceiling408→409 review/portable74source replay PASS | Полный Android CI нового migration case OPEN; physical restore/powerloss FIELD OPEN |

SOURCE/LOCAL TEST не означают готовый APK. [Профильные доказательства и пределы](local-verification.md)
и [полный локальный Python528/528](local-verification.json) не заменяют exact-source
Android/Python CI. Локальный Python прогон не исполняет новую Android migration
regression; её отдельный portable replay также не заменяет Android CI.
При изменении проверенного source до freeze
относящиеся regressions повторяются; local counts не прибавляются к CI counts.
