# Приёмка 3.7.3 по затронутым требованиям

SOURCE / TEST / APK / PUBLISH PASS для public runtime
`57d9b57c3e939b7bd46e00c0e3ee10e4aba64457`, tree
`57311630e7051f0a77f8e8160290de0ce18cd765`.
[CI47681056169](https://github.com/AGKulikov/Status/actions/runs/47681056169):
2840Android/534XML и466Python,0failures/errors/skips.
[Независимый пересчёт](independent-ci-verification.json) ·
[APK report](independent-apk-verification.json) ·
[Public readback](independent-public-channel-verification.json). FIELD OPEN.

| Требования / gates | SOURCE / TEST / APK | Открытый критерий |
|---|---|---|
| CARD-011/017/018/019/020/026; GATE-035/041/058/060 | Pending-owner shadow/sticky-invalid:4baseline regressions FAIL→PASS; core24, independent review и full CI PASS. Already-bound exact-current/age/visible guards и per-field invalid bits | Reset без новой полной native команды; прежние40/86с и физические метры/оба экрана FIELD |
| CARD-026; MAP-033/054; GATE-058/060 | Projection/GPU-frame mismatch воспроизведён; bounded geometry-only context + exact new pixels/all competitors,11новых cases; observer/composition35 и full CI PASS | Proof TTL/two absences/reset прежние; причинность всех FIELD исчезновений и синхронные pixels OPEN |
| CARD-013/017; CLUSTER-025; GATE-041/058/064 | Live arrow original-only; semantic/недопустимый legacy fallback убраны, editor preview/LANES прежние. Baseline17/3FAIL;5новых cases в app36, review/CI PASS | Оригинальность на физическом дисплее FIELD |
| MAP-017/020/032/033/034/037/038/039/040/054/055/060/062/066/067/070/071; GATE-019/020/026/060/063/099/109 | Source-level placement/order/app mask chains сверены. Baseline пустого прозрачного icon-space FAIL→painted/aspect-fit fix PASS. Reporter aftercommit/teardown/throw regressions PASS;11signed DEX pair paths PASS | Fixed points/MAP-040/settings сохранены. Плотный маршрут/геометрия FIELD; полного source inventory не заявлено |
| DIAG-001…004/007/008/009; NAV-019/020/021; NATRO-031 | Pre-init phone queue/error metadata и bounded source/composition diagnostics, standalone/composite counters: targeted и full CI PASS; review PASS | Новых settings/roots/schema/GPS/raw images нет; startup/Sprut transport не менялись, физическая устойчивость FIELD |
| ANCS-003/006/013/015; GATE-061/096 | Phone journal исправлен; radio/sole owner/ATT/teardown и Helper71 прежние | Пользователь Helper не запускал/не открывал; ANCS с работающим Helper не проверен,133 не объявлен исправленным |
| GATE-007/058/060 | Targeted regressions и full exact-source CI PASS |30мин с/без маршрута,3возврата из фона, настоящие pixels/метры FIELD |
| BASE-004/006; SETUI-004; backup |70migration в full CI PASS:335…405→406/same406/reject334/407/schema, explicit/effective/unknown прежние. Inventory101 PASS; signed APK native boundary/payload PASS | Полный backup/restore/power-loss FIELD |
| REL-001…011/013…017 | Exact public source/full CI PASS;32actual API declarations и native DEX review PASS. Signed pair package/version/88+102labels/cert/API28/v2/v3/zipalign/CI payload/11pair checks PASS | Publisher/anonymous readback/inventory PASS; установка и данные пользователя FIELD |

Новых canonical ID и отмен действующих правил нет. REL-012: явно разрешённое
исправление и выпуск, новая пользовательская компоновка не вводится. REL-016:
новые OEM IDs/команды и физические эффекты не заявлены. Полные тесты не закрывают
аппаратные gates; целостность APK не доказывает установку на магнитоле.

Первый full local Python466/1failure сохранён: отсутствовал compositeCommandLayout
в replay fixture. Fixture-only real-state dependency, assertions/production unchanged;
isolated1PASS, full local retry466PASS, затем CI466PASS на final public source.
Ранние health startup isolation и route-summary fixture failures сохранены в
[checkpoint](../../tasks/2026-12-06-source-recovery-373.md). Первоначальный ad-hoc
native-review harness ожидал неверное имя метода; исправлен только harness,
[отдельный receipt](independent-native-verification.json) сохраняет этот предел.
Targeted24/35/36/88 пересекаются с полным CI и не суммируются с ним.

Publisher47682372543 SUCCESS; release471411619 опубликован21:01МСК, tag/latest
равен57d9b57. Publisher receipt и независимый download21:05:40МСК подтвердили
actual signed pair и updater47/19;14assets/13checksums/source4983files exacttree.
PUBLISH PASS не закрывает аппаратные критерии.
