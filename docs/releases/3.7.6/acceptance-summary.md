# Матрица приёмки 3.7.6

08.12.2026. Runtime `d272dc9c8a6b6e413d3125cd5004774182ee44c6`, tree
`7ba806ed8e5f8cd3676b40d6e75f39f4c4021e0b` опубликован в `release/natro-3.7.6`.
SOURCE/TEST PASS: CI48002248444, независимый recount2853Android/535XML и528Python,
без ошибок/пропусков. APK PASS по независимой проверке; PUBLISH PASS:
publisher48004885603 SUCCESS, release473337744/stable latest376,14assets,
08.12.2026 в09:48:29МСК. Workflow и [независимый public readback](independent-public-channel-verification.json)
PASS: оба APK/SHA/size/signature/API28, updater50/22 выбирает376.

| Требования / область | SOURCE и локальные проверки | Следующий gate / состояние |
|---|---|---|
| UPDATE-CENTER-349; REL-002/005/006/017 | Direct checked APK→Android installer для3целей; специальная Activity/gate/fence удалены. Полные Android direct intent/UI/permission/cancel/signer tests в exact CI PASS | Actual APK/signing/install-over375 metadata PASS; Android installer FIELD OPEN |
| ANCS-001/002/003/006/012…015; DIAG; GATE-061/096 | Bounded passive observation exact closing owner; diagnostic failure не прерывает cleanup; late callback сохраняет2сsettle.54focused и полный exact-source CI PASS | Native133 cause, реальные recovery time/notifications и GATE-061/096 FIELD OPEN |
| NAV-004/005/006/010/011/012/014/019/020/021; GATE-007/009/021/043/087/107 | Exact failed endpoint отозван до renderer teardown; повторный teardown/retry подавлен, новый endpoint защищён от старого failure.8production-method regressions и полный CI PASS | Actual DEX/native pair APK review PASS; общий ServiceConnection lifecycle и физические карты FIELD OPEN. Связь с ANR375 не доказана |
| CARD-011/017/018/019/020/026; MAP-033/054; GATE-035/041/058/060 | Изменений matcher/source/TTL/графики/настроек этим составом нет | [Top4 false-negative](../../diagnostics/card-proof-research-2026-12-08/README_RU.md) доказан synthetic repro; matcher unchanged376, prototype не интегрирован. Причинность FIELD375/initial proof/pixels/непрерывность OPEN |
| DIAG-001…004/007/008/009; REL-008/011/014 | Bounded dispatch после startActivity, completion=unobserved; synthetic fixtures и отсутствие raw private logs | Полная диагностика нового поведения и KX11 load FIELD OPEN; dispatch не равен установке/пикселям |
| REL/BASE; GATE-002/003/004/006 | Natro208021409 + Navigator739564653, +1 к375; Music8/Helper71 прежние. Exact source freeze/review/publication и полный CI PASS | Signer/API28/v2/v3/one signer/zipalign, metadata install-over375, native/command actual pair PASS; publisher/workflow/independent readback и updater50/22 PASS |
| Backup/defaults | [Review4owners](../../backup/2026-12-08-storage-review-376.json): прежние101owners/access kinds/policies, новых prefs/keys/defaults/schema/roots нет. Inventory101/6tests и ceiling408→409 review/portable replay PASS; новый Android376 case в73-case migration class полного CI PASS | Physical restore/powerloss FIELD OPEN |

SOURCE/TEST/APK/PUBLISH не означают FIELD. [Локальные доказательства](local-verification.md)
сохранены отдельно от [полного CI recount](independent-ci-test-recount.json).
Local/focused/internal counts не прибавляются кCI2853/528. Архивы и source
identity и [signed APK](independent-apk-verification.json) проверены; публичная
публикация и [полный source inventory](source-publication-verification.json)
подтверждены; независимый channel readback также PASS.
