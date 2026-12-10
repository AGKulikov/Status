# 3.8.1 — локальные проверки до полного CI

10.12.2026. Base `a2c9d26edf86c41567a2ff55bb05322569cbb93e`, published prerecord
`2728eb7b586b162b5a57235f9b822f020b37c129`. Общий final source snapshot пока OPEN.
Ниже независимые области проверки; общей суммы тестов нет. Эти результаты не
заменяют actual fullCI, подписанные APK, публичный канал или FIELD.

| Область | Фактический local результат | Evidence / граница |
|---|---|---|
| Complete local Python suite | 618 PASS, 0 failures/errors/skips | [Root receipt](local-python-suite.json); full Android/Python release CI separately OPEN |
| CARD author scope | 117 PASS / 15 modules, 0 failures/errors/skips | [Receipt](card-callback/author-scoped-test.json); includes 5 new author + 18 old structural cases |
| CARD independent geometry | Final baseline 8 PASS / 5 expected RED → 13 PASS | [Independent bundle](card-independent/README.md); pinned hashes, full chain with synthetic platform/native/GPU |
| Selected observer corpus | 3 old cases × 10 measurements per version; both 30 fresh / 0 retained, work/worker allocation equal | [Independent review](card-independent/README.md); not main/UI/KX11 or overall performance |
| Cooperative cancellation | Deadline + generation: 2 PASS | Same bundle; not a hard 900 ms KX11 bound |
| Native geometry investigation | 14 method fingerprints / own summaries | [Evidence](card-independent/native-geometry-evidence.json); no identity API established, no foreign code |
| Journal actual production +files/export/rotation | Baseline3FAIL→16PASS,0errors/failures/skips:7new+9existing cases | [Receipt](journal-retention/local-verification.json), [RED](journal-retention/baseline-local-red.txt), [GREEN](journal-retention/candidate-local-green.txt) |
| Receipt policy/Sprut JUnit |7PASS:3policy+4Sprut | [JUnit](journal-retention/local-junit.txt); отдельный набор |
| Independent journal review | Separate 16 + 7 repeats, 2 queue/ANCS scenarios and 1 complete CARD line PASS | [Bundle](journal-independent/README.md); not additive counts, actual writer/TXT export, Binder not run |
| Actual Android ZIP integration |2case добавлены | НЕ локально выполнены; pending fullAndroidCI |
| FIELD380 input replay |940317→609476bytes,−35,184%;1778receipts accounted;1876other records byte-identical | [Aggregate receipt](journal-retention/field-volume-replay.json); private input/outputs не публикуются, не FIELD381 |
| Repeated workload +real rotation | Four-cycle synthetic332948→515779ms retained span | Тот же receipt; unchanged1.5MB→900KB budget, не гарантия 30 мин/нового traffic |
| Version/navigation packaging |35PASS,0fail/error/skip | [Tooling receipt](release-orchestration-review.json), [stdout](release-python-tests.txt), initial expected identity failure сохранён |
| Public source helper |10PASS,0fail/error/skip | [stdout](release-source-helper-tests.txt) |
| Backup inventory unit +actual archive core |7PASS,0fail/error/skip | [stdout](release-backup-tests.txt); [root review3 owners/inventory 101](../../backup/2026-12-10-storage-review-381.json) PASS, root 6 unit repeat отдельно |
| Release summary predicates |Valid accepted;29bad evidence+6bad summary rejected | [stdout](release-summary-tests.txt); predicates не ослаблены |
| Migration actual new Android test body |BaselineRED/currentGREEN,79 sources 335…413→414/same 414/reject334,415,schema/no mutation | [Receipt](migration-verification.json), [baseline](migration-baseline-red.json); historicalmethods identical, AndroidCI отдельно |
|16 release templates |Normalized identities only, syntax/modes and prior publisher blob check PASS | [Comparison](orchestration-normalized-comparison.json), [prior publisher](previous-publisher-template-verification.json), [syntax](release-identity-syntax.json) |

[JAR metadata](release-test-dependencies.json) фиксирует version/hash/size
использованных dependencies; сами библиотеки сюда не добавляются. Baseline failures,
fixture корректировки и повторные проверки сохраняются с областью, не превращаются
в новый production defect или дополнительные fullCI counts.

[Позднейший root storage review](../../backup/2026-12-10-storage-review-381.json)
закрывает первоначальный inventory OPEN в авторских scoped receipts:3 reviewed
owners/98 unchanged, settings/defaults/schema/policies прежние,101 inventory PASS.
Первичные pending/failure receipts сохраняются как история подготовки.

## Общий local Python и оставшиеся gates

Первая попытка: 514 tests, 1 failure / 11 errors / 13 skips. Отсутствовали
prerequisites javac/PATH, historical workflows link и JSON_JAR; первичный stdout
сохранён вне Git и кратко отражён в root receipt. Полный повтор с правильным
окружением без изменения assertions дал [618 PASS, 0 failures/errors/skips](local-python-suite.json).
Непринятый environmental run не переименован в PASS или production defect;
scoped/repeated executions не добавляются к 618.

Общий exact published source/tree; полный Android/Python CI и recount;
actual signed pair/API28/native declarations/IPC; publication и independent
anonymous updater/APK/source readback. Physical KX11 остаётся отдельным FIELD.
