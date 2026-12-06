# Приёмка 3.7.2 по затронутым требованиям

SOURCE и TEST PASS для public commit `dfc94a7b4da30d9a8e5d2dec2ddf6763c261767c`,
tree `e48c640589af5ff030f76162c4439e159bcb1612`.
[CI47673337191](https://github.com/AGKulikov/Status/actions/runs/47673337191):
2818Android/532XML и454Python,0failures/errors/skips.
[CI review](independent-ci-artifact-review.json). [APK PASS](independent-apk-verification.json);
[PUBLISH PASS](independent-public-channel-verification.json); FIELD OPEN.

| Требования / gates | SOURCE / TEST | Что ещё не подтверждено |
|---|---|---|
| CARD-011/017/018/019/020/026; GATE-035/041/058/060 | Producer/parser сохраняют основную карточку при ready/unready обоих экранов и legacy destination flags; циклы и source guards PASS | Signed exact CI payload PASS; FIELD постоянства/метров OPEN |
| CARD-011/017/018; GATE-035/041/058 | Unknown destination/schema/epoch/identity, missing/invalid source, отмена маршрута и resources сохраняют guards; replay PASS | Самостоятельная потеря source/owner не объявлена исправленной; FIELD OPEN |
| CARD-025/026, MAP-017/033/054; GATE-020/060/077 | Прежние auto-size/геометрия/ресурсы; новые painted areas отражают текущие contents, готовность map card не схлопывает metrics; source/draw tests PASS | Физические pixels/масштабы/auto-size FIELD |
| MAP-017/032/034; GATE-018/019/026/063 | Standalone/composite card входит в masks; fill/border/content, availability/alpha, пустая road row и стабильный draw replay PASS | Signed pair IPC11 PASS; физическая композиция FIELD OPEN |
| MAP-032/034/040; GATE-018/019/026/028/063 | Own-card exemption и future expanded guard удалены; optional map card уступает main area, fixed points/valid lights/alternative fallback сохранены | Dense-route/панорамирование/масштаб FIELD |
| GATE-007/058 | Synthetic cycles и full CI PASS |30мин без/с маршрутом,3возврата из фона и реальный handoff FIELD OPEN |
| BASE-004/006, SETUI-004, backup | 69 migration tests в полном Android PASS:335…404→405/same405/reject334,406/schema; defaults/unknown/types/materialize прежние | Physical backup/restore/power-loss FIELD |
| REL-001…011/013…017 | Public exact source и полный CI PASS; unsigned real pair11 checks, explicit pairRequired true | Signed package/version/88+102labels/signer/v2/v3/API28/zipalign/CI payload/native boundary/pair11 PASS; publisher/readback PASS, install FIELD |

REL-012: выполняется прямо порученное изменение, новый дизайн пользовательских
позиций не вводится. REL-016: автомобильные IDs/команды и физические эффекты не
меняются. Новых canonical ID нет; критерии не ослабляются. Частичные тестовые
наборы пересекаются с полными и не складываются. Paint и readiness проверки
не выдаются за единый аппаратный end-to-end прогон.
