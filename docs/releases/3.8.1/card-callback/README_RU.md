# CARD3.8.1: геометрия при первом readback

Source base `a2c9d26edf86c41567a2ff55bb05322569cbb93e`.
[Component prerecord](../../../tasks/2026-12-10-card-first-proof-381.md) создан
до production edits. Это локальный SOURCE/TEST результат; полный CI, actual APK,
публикация и физическая приёмка — отдельные gates выпуска.

## Причинный результат

Пока первый PixelCopy ожидает callback, native createTexture может уже вернуть
новый компактный bitmap. В380 любое изменение размера/anchor безусловно давало
geometry_unavailable, даже если новая полная геометрия покрыта имеющимся crop.
Production-chain replay reproduces baseline RED → candidate GREEN:
factory proxy → native commands/texture → asynchronous GPU buffer → реальный
observer/matcher → main-card producer. Никакого введённого proof/binding нет.

381 строит новый trial для каждого eligible route turn, в том числе ранее
исключённого из-за размера. Новый full bitmap bounds должен быть внутри viewport,
а bounds±26px (24px полного лимита движения плюс2px shift/filter margin), обрезанный
только по viewport, — внутри одного уже запрошенного crop. Все исходные trials
сохраняются. Если хотя бы один новый конкурент clipped/uncovered, весь capture
UNKNOWN. Новые crops, масштабирование картинки, TTL и ослабление pixel thresholds
не добавляются. Freeze новых вариантов происходит один раз до первого worker;
later-tile revisions и hard owner/nonroad/route/epoch/ABA остаются отказами.

Оригинальные64trials,512KiPixels,25,165,824work,900ms и sampledAt сохраняются.
Preceding projection хранится отдельно для всех turns, без цепочки прежних scenes.
`setAccent(SECONDARY)` уже создаёт меньший native bitmap; двойного scale fix нет.

Это доказанный source limitation, **не установленная причина всех FIELD380 gaps**.
Обе формы захватывались. В третьем длинном эпизоде встречались geometry-unknown
samples, но остальные pixel mismatch и точный user timing остаются необъяснёнными.
Надёжная same-current связь native owners не найдена; handoff по похожим данным
не вводится. Прежняя main-card freshness1500ms и отсутствие продления данных
сохраняются. Transparent-padding clipping также не объявлено исправленным.

## Повторение и evidence

Установить `JSON_JAR` на org.json20240303. Java с модулем jdk.compiler достаточна;
runner использует `java com.sun.tools.javac.Main`, если javac отсутствует.

```sh
JSON_JAR=/path/to/json-20240303.jar python docs/releases/3.8.1/card-callback/reproduce_geometry.py --source-ref a2c9d26edf86c41567a2ff55bb05322569cbb93e --expect-failure --output /tmp/baseline-red.json
JSON_JAR=/path/to/json-20240303.jar python docs/releases/3.8.1/card-callback/reproduce_geometry.py --output /tmp/candidate-green.json
JSON_JAR=/path/to/json-20240303.jar PYTHONPATH=tools/tests python -m unittest test_primary_turn_geometry_callback -v
```

[Baseline RED](baseline-red.json), [candidate GREEN](candidate-green.json) и
[portable runner](reproduce_geometry.py) сохраняют hashes production и fixtures.
[Scoped117PASS](author-scoped-test.json), [полный вывод](author-scoped-test.txt):
15modules,0failures/errors/skips,52.362s. Содержит5новых author cases и18 прежних
independent structural negatives/positives. Отдельная новая independent geometry
матрица и performance review не входят в117; результаты не складывать с fullCI.

Production hashes при scoped freeze:

| Файл | SHA256 |
|---|---|
| PrimaryTurnObserver.java | 157eb185670da73b633c968ca07693441ff98100abd3a04ee723b6328549b301 |
| StockTurnPixelMatcher.java | 9971ebfbdfd6a1250c842c6331e2747e80cc1ac222e3764bccc2fc6f45ec2c20 |

## Новая диагностика

Новые поля добавлены к существующей bounded summary; `turn-acquisition` при
отказе до PixelCopy делит с `turn-proof` один throttle2s. Нет дополнительных
readback, per-trial строк или raw дорог/route coordinates/pixels. Нативные размеры,
accent и owner metadata по-прежнему находятся также в stock-map-command.

| Поле | Значение и граница |
|---|---|
| `outcome=pattern_unusable` | Все проверенные patterns оказались непригодными по прежним opacity/detail критериям; не утверждает сравнение готового pattern с GPU |
| `pattern_ready_trials` | Trials последнего capture с готовым pattern, которые вошли в pixel matcher |
| `pattern_rejected_trials`, `pattern_reject_mask` | Completed известные исключения pattern; mask1 invalid shape/size,2 меньше64opaque2×2 blocks,4 меньше16details,8 detail spread меньше4px по одной из осей; OR комбинации |
| `pixel_mismatch_trials`, `pixel_unknown_trials` | Результаты actual matcher последнего capture; interrupted preparation остаётся UNKNOWN, не cacheable exclusion |
| `window_pattern_rejected_trials`, `window_pattern_reject_mask`, `window_pixel_mismatch_trials` | Сумма/OR с предыдущего emitted proof summary, включая подавленные throttle captures; не количество секунд/физических кадров |
| `callback_geometry_trials` | Новые trials с отличным native размером/anchor, полностью допущенные в существующие crops; это ещё не positive proof |
| `callback_geometry_reason` | none/recycled/clipped/uncovered; geometry_unavailable не смешивает stalebitmap и нехватку captured области |
| `turn_points`, `candidate_pairs` | Полное число request turn points и проверенных пар native variant×in-viewport point; включает историю; callback trials отдельно |
| `projection_missing`, `projection_outside` | Request points без проекции/с anchor вне viewport; это не утверждение физического отсутствия таблички |
| `lane_excluded`, `recycled_excluded` | Standalone×LANE_SITE либо непригодный bitmap, исключённые до pixel matcher |
| `clipped_excluded`, `clipped_sides` | Request pair с full bitmap bounds вне viewport; side mask1left/2top/4right/8bottom; причина clipping пока не различает прозрачные/непрозрачные поля |
| `turn-acquisition outcome=no_eligible_trials/capture_budget` | Отказ до копии, с теми же eligibility полями; preflight_samples считает такие попытки с предыдущего emitted preflight summary |

Старые `proof_admission=no_proof` при READY/live binding всё ещё не являются
ошибкой. Identity/payload admission выполняется только после valid pixel proof;
candidate_kind=none не объясняет первопричину отсутствия pattern/проекции.

Actual generated proof line1471chars, намного меньше journal cap16000.
Sender `NavigationBridgeClient.sendDiagnostic` и receiver
`NavigationHudEndpointService.MSG_DIAGNOSTIC` передают detail без trim.
Независимый actual DiagnosticJournal writer/TXT-export smoke проверил сохранность
строки и всех новых полей; runtime Binder transmission отдельно не исполнялся.
[Receipt](../journal-independent/journal-line-review.json),
[replay](../journal-independent/reproduce_journal_line.py).
