# Natro / Navigator 3.8.1 — протокол выпуска

10.12.2026. **SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.**
Runtime `317ec1db814dc778b7908f86b401747c52ee70fe`, tree
`88214ad126936e8cfe85d878d851236f292be504` опубликованы и сверены.
[Полный CI48486058783](https://github.com/AGKulikov/Status/actions/runs/48486058783)
SUCCESS:2894Android/540XML+618Python,0failures/errors/skips; independent recount
и required381migrationcase PASS, копииXML совпали. Локальные/повторные тесты
к этим числам не прибавляются.

[Closeout](../../tasks/2026-12-10-release-closeout-381.md) содержит полную матрицу
стадий. [Actual signed pair](independent-apk-verification.json),
[native API](independent-native-api-verification.json) и11DEX IPC checks PASS.
Publisher48581683163 SUCCESS; stable/latest release476897914/tag natro-v3.8.1
опубликован10.12.2026 в18:35:34МСК (15:35:34Z).
[14assets/13SUMS](publication-verification.json),
[2publisher archives](publisher-archive-verification.json),
[independent anonymous updater/APK55/27](independent-public-channel-verification.json)
и [source inventory](source-publication-verification.json) PASS:
5610files/647dirs/48exec/125264584blob bytes,0differences.
Предыдущий выпуск —[3.8.0](../3.8.0/README_RU.md). Отрицательный FIELD380 сохраняется.

Ниже сохранена история подготовки и её scoped результаты. Прежние формулировки
OPEN для exact source/fullCI/APK/PUBLISH заменены текущим итогом выше.
FIELD не закрывается программной проверкой или публикацией.

[Поручение и prerecord](../../tasks/2026-12-10-improvements-381.md) ·
[матрица приёмки](acceptance-summary.md) · [локальные проверки](local-verification.md) ·
[исходный FIELD380](../../diagnostics/FIELD_3_8_0_2026_12_10_RU.md).

| Приложение | Планируемая версия | versionCode |
|---|---|---:|
| Natro | 3.8.1 | 208021414 |
| Navigator | 30.3.0 Natro 3.8.1 | 739564658 |
| Music / Helper / HUD Speed Bridge | прежние, Music8 / Helper71 | без нового выпуска |

Ветка `release/natro-3.8.1` от `a2c9d26edf86c41567a2ff55bb05322569cbb93e`.
Prerecord опубликован и remote-проверен:
`2728eb7b586b162b5a57235f9b822f020b37c129`, tree
`9b8a4b83e699c129a1f1bca9e190f53e08f10816`. Это документационный checkpoint
до новых production edits, не финальный runtime source выпуска.

## Карточка: первый proof при смене native геометрии

[Component task](../../tasks/2026-12-10-card-first-proof-381.md) локализовал
воспроизводимое ограничение: callback отвергал новый размер/anchor целиком,
даже если точная native texture и вся область проверяемого движения помещались
в уже запрошенный readback. Кандидат разрешает строгую проверку новой texture
только внутри существующего capture; учитывается полное множество current/future
кандидатов, включая ставших допустимыми после смены размера. Старые конкуренты
сохраняются, непокрытый новый конкурент оставляет capture UNKNOWN.

Нет дополнительного масштабирования, расширения crop/TTL, ослабления opacity/
details, route/identity/owner/non-roadABA/freshness или лимитов работы и времени.
Неизвестные поздние ревизии не получают подтверждения старым кадром. Native API
не дал прямой current-maneuver identity для доверенного handoff; похожие стрелки,
тексты и расстояния не используются вместо доказательства. Compact SECONDARY
уже захватывался в380. Семь geometry-unknown samples в поле — корреляция, не
доказательство причины всех трёх длинных gaps или каждого pixel_mismatch.

[Author scoped](card-callback/README_RU.md): 117 PASS / 15 modules, без failures/
errors/skips; включает 5 новых author cases и 18 прежних structural cases.
[Independent final](card-independent/README.md): baseline 8 PASS / 5 ожидаемых
RED → 13 PASS на финальных hashes. Полная production цепочка исполняется с
synthetic Android/native/GPU seams; это не FIELD replay. Initial fixture corrections
сохранены отдельно и не названы production blockers.

Три выбранных прежних observer-сценария × 10 измерений на каждой версии дали
30 fresh / 0 retained proofs, одинаковые work/worker allocations. Это узкая
проверка counters, не общий CPU/performance вывод: main/UI callback, KX11 и большие
cold allocations остаются отдельными ограничениями. Два cooperative cancellation
сценария PASS, без обещания hard 900 ms на автомобиле. [Native evidence](card-independent/native-geometry-evidence.json)
содержит только собственные выводы и 14 compiled-method fingerprints; чужие APK/
DEX/decompile не публикуются.

[Словарь новой диагностики](card-callback/README_RU.md) разделяет исключения
acquisition, непригодный pattern, mismatch/unknown и callback geometry coverage.
Одна summary с прежним throttle, без новых readbacks/raw географии.
[Actual journal writer/TXT-export](journal-independent/journal-line-review.json)
сохранил полную synthetic строку 1471 символ; runtime Binder не исполнялся.

## Журнал: сохранять полезную историю при прежних лимитах

[Task](../../tasks/2026-12-10-journal-retention-381.md) и
[scoped evidence](journal-retention/README.md): три точных INFO-формата receipt
агрегируются в трёх RAM slots с окном 30 с. Первая запись проходит сразу; summary
содержит число повторов и first/last времена, явно не заявляет равенство payload
и не подменяет время события временем flush. Обычный traffic проверяет истечение
30 с; warning/error/incident boundary и export принудительно сбрасывают pending.
Новых timer/probe нет. Clear/disable
сбрасывают pending с учётом количества и ограждают прежние queued generations.

Все causal records, другие lifecycle transitions, warning/error и новые/изменённые
форматы проходят без этой агрегации. System-process события дополнительно попадают
в bounded operations history. Полный ActionRecorder, ANCS startup/incident paths,
file budgets, settings/schema/roots прежние. Pending RAM может теряться при
process death: обещания durable retention каждой строки нет.

Безобидное поле Sprut теперь `timing_origin=configuration`, credential redaction
не ослаблен. Числовые времена сохраняют смысл configuration→ONLINE; DNS/auth/
retry/native Music/PLAY поведение не меняется.

[Replay фактического старого FIELD380 input](journal-retention/field-volume-replay.json)
дал 940317→609476 bytes, на 35,184% меньше для этого input. Все 1876 прочих records,
включая 1018 causal и 4 lifecycle transitions, сохранены; учтены все 1778 routine
receipts. Четыре synthetic повтора этой нагрузки с реальной rotation дали
332,948→515,779 с retained span. Это журнал при старой нагрузке, не measured
381 FIELD, не общая экономия нового traffic и не гарантия 30 мин retention.
Новая CARD diagnostics также влияет на будущий объём.

## Версия, backup и доказательства

[Release preparation](../../tasks/2026-12-10-release-preparation-381.md),
[tooling review](release-orchestration-review.json) и
[нормализованное сравнение 16 templates](orchestration-normalized-comparison.json)
сохраняют прежние predicates/signing/packaging; previous pair 380 отделена от
packaging baseline 358. Source/local checks: 35 version/tooling tests, 10 public-source
helper tests, 7 backup unit/actual archive tests PASS в отдельных наборах;
valid pair принята, 29 invalid evidence и 6 invalid summaries отклонены.

[Migration baseline](migration-baseline-red.json) → [current GREEN](migration-verification.json):
точный новый Android test body проверяет 79 source versions 335…413→414, same 414,
reject 334/415/schema mismatch, explicit/effective/unknown values/no mutation;
historical test methods byte-identical. Нет новых defaults/schema/keys/roots/adapters.
[Root storage review](../../backup/2026-12-10-storage-review-381.json) завершён:
проверены 3 existing owners (migration/journal/bundle), остальные 98 и policies
неизменны; inventory 101 PASS, root repeat 6 unit PASS, actual archive core 1 PASS.
Это review источников и локальные проверки, не physical restore/powerloss.

Журнал: [16 production-journal replays +7 JUnit](journal-retention/local-verification.json)
PASS в отдельных наборах, baseline 3 FAIL сохранён. Два новых actual Android ZIP
case добавлены, но пока не считаются локально выполненными: ждут полного CI.
[Independent journal review](journal-independent/README.md) PASS: отдельные повторные
16/7 executions, два queue/ANCS retention сценария и complete-line export.
Счётчики scoped/repeated наборов не суммируются с будущим fullCI.

## История local prerequisites и оставшиеся выпускные/полевые проверки

Первый общий local Python запуск не принят: 514 tests, 1 failure / 11 errors /
13 skips при отсутствующих prerequisites (javac/PATH, historical workflows link,
JSON_JAR). После восстановления окружения полный повтор без изменения assertions
дал [618 PASS, 0 failures/errors/skips](local-python-suite.json). Первый отказ
сохранён отдельно; локальный Python набор не заменяет полный Android/Python CI.

На этапе source freeze ожидались exact source/fullCI/recount/archives и actual
signed pair/API28/native/API/IPC. Теперь эти software gates PASS, см. текущий
closeout и receipts. Publisher48581683163 и независимые anonymous
updater/APK/source readbacks также PASS. Source и raw native APK/decompilation не подменяют друг друга:
в Git допускаются только собственный анализ и безопасные fingerprints.

FIELD380 отрицательный по непрерывности основной карточки. Физические HUD/приборка,
compact/full transition, 30 мин/route change/coldstart/resize, CPU/GC/frame pacing,
ANCS133/новое уведомление/update безreboot/штатный Bluetooth и fullrestore/powerloss
остаются отдельными проверками. Нет заявления об исправлении всех 69,434 с gaps,
внешнего DNS/native133 или общей скорости старта. Direct Android installer,
пользовательские настройки и живая карта сохраняются.
