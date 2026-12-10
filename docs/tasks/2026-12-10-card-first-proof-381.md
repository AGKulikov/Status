# CARD3.8.1 — first-proof при смене native геометрии

10.12.2026, component prerecord до production edits. База
`a2c9d26edf86c41567a2ff55bb05322569cbb93e`, branch release/natro-3.8.1;
exact remote проверен release owner. Общий
[prerecord381](2026-12-10-improvements-381.md) разрешает эту работу.

AGENTS/common/current/routing и FIELD380 checkpoint прочитаны. Requirements check
24 modules/449 canonical PASS до generated views. Unchanged scoped history
наследуется из [FIELD380 reading](2026-12-10-field-380-review.md) и CARD380;
diff ledger от базы содержит только S357. Дополнительно просмотрены все136
snippets поиска CARD/MAP/«таблич» (страницы0/12/52/92), все14 pattern/clipping/
anchor snippets и8 first-proof/projection snippets. S324/S357 и историческое
уточнение shadow-envelope S178 прочитаны полностью в редакции7199a0a1a3a889a5;
S178 относится к светофору и не доказывает дефект манёвра. Полные targeted rows
CARD-011/017/018/019/020, MAP-017/032/033/034/040/054, NAV-019/020/021,
NATRO-023 и GATE-035/041/058/060/075/087/107 сохранены; diagnostic privacy/
bounded async из S097/S106/S300 и отрицательный FIELD S356 остаются действующими.

## Причинный scope и критерий до изменения

В `PrimaryTurnObserver.appendCallbackRevisions` любое отличие размера/anchor
сразу даёт geometry_unavailable. Это source limitation: новая точная native
текстура может целиком находиться в уже запрошенном readback вместе со всей
областью измеренного движения, но даже не проверяется. Новый replay должен
вызывать настоящий proxy/createTexture→async PixelCopy→observer→main producer:
baseline RED при переходе большой формы в маленькую во время первой копии,
candidate GREEN только после строгого pixel proof нового изображения.

Решение: до первого pixel worker один раз собрать новые варианты для **всех**
current turn points, включая вновь eligible после изменения размера. Добавлять
trial только в существующий tile, покрывающий полную native геометрию и весь
проверяемый request/callback/preceding motion с bilinear/shift margin. Не менять
картинку, anchor, crop, opacity/detail thresholds или budgets. Непокрытый новый
конкурент делает capture UNKNOWN; прежние trials сохраняются. Source/nonroad
fence, route/epoch, owner/ABA, later revision, deadline и sampledAt прежние.

Не меняются fixed freshness1500ms, main binding contract и source identity;
никакой handoff по похожим стрелкам/тексту. Actual native API не дал current
identity: factory boolean означает fakeManeuverAsLanesOnPolyline. Компактный
SECONDARY уже создаёт уменьшенный bitmap; нового масштабирования нет.

## Проверки и границы

| Требования | Acceptance |
|---|---|
| CARD-011/017/018/019/020/026; MAP-033/054; GATE-035/041/058/060 | Production-chain baseline RED→GREEN, все current/future competitors, неподтверждённый current не получает чужой proof |
| NAV-019/020/021, NATRO-023; GATE-075/087/107 | Те же64trials/512KiPixels/25,165,824work/900ms; без новых main-thread bitmap reads/copies, без ожидания карты |
| Source/owner/epoch/nonroad/ABA/freshness | Negative cases outside readback, newly eligible rival, new owner/hard structural mutation, late revision, expiry/budget; original timestamp |
| DIAG | Различимые preflight/pattern/pixel причины; bounded metadata/counters без raw дорог/координат/пикселей; telemetry не управляет proof |
| SOURCE/TEST/APK/PUBLISH/FIELD | Source/tests OPEN до replay/review; full CI/actual APK/publication делает release owner; physical обаэкрана/30мин/CPU/GC остаются OPEN |

Это не установленная причина всех FIELD380 пропусков. Geometry-unknown samples
были в третьем длинном gap, но остальные mismatch и user timing не объяснены.
Transparent-padding clipping остаётся отдельной гипотезой без native alpha
evidence; общий crop/opaque guard не ослабляется. Настройки/storage не меняются.

## Локальный итог до release freeze

SOURCE реализован в PrimaryTurnObserver/StockTurnPixelMatcher: full eligible
universe и existing-crop coverage вместо blanket geometry rejection, новый
раздельный preflight/pattern/pixel reason. Baseline compact first callback RED,
candidate GREEN; scoped117/117PASS52.362s, failures/errors/skips0. Новые5author
cases входят в117. Legacy independent structural18 тоже входят; новая geometry
independent матрица отдельно. [Portable evidence и dictionary](../releases/3.8.1/card-callback/README_RU.md).
Proof line1471chars сохранилась в actual journal writer/TXT export; transport
Binder runtime не проверялся. Общий performance/independent final review ещё
ожидается; SOURCE/TEST не закрывают fullCI/APK/PUBLISH/FIELD.
