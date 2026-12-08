# Локальная проверка 3.7.8

Дата08.12.2026; база79abb89590eadef0f6c0f891e0c505cdfb168b77.
Финальный полный локальный Python PASS:568tests за180,077с (runner180,342с),
0failures/errors/skips; все проверяемые production/test SHA before/after одинаковы.
[Receipt](local-python-result.json) относится к полному discover, не Android CI.
Exact-source CARD receipts готовы.
На момент этого локального snapshot полный Android CI, реальные APK, публикация
и FIELD были OPEN. Фактический последующий CI указан отдельно ниже.

## Отдельные уровни доказательств

ANCS: [checkpoint](../../tasks/2026-12-08-ancs-378.md) и
[independent replay](ancs-review/README_RU.md).22actual production replay methods
входят в55focused Python, а не добавляются к ним.77actual Java JUnit methods в
трёх классах проверены portable runner; это не Gradle Android CI. Независимые4метода
с5вложенными timing edges и packaged повтор учитываются отдельно. RED с sentinel3
и0фактических calls сохранён; неизвестное число не принимается за выполненные calls.
Полная synthetic retire/drain/new owner/descriptor retry/peer/READY цепочка
подтверждает сокращение лишь дополнительного8000мс окна, не всех78,441с FIELD.

CARD: [repro](card-review/README.md), [независимый source/pipeline review](card-independent-review.md),
[pipeline receipt](card-pipeline-local-verification.json) и [performance](performance/README.md)
различают source-bound RED, неполностью закреплённые промежуточные наблюдения,
stable-hash GREEN, synthetic native/PixelCopy и actual production части. Физические
pixels/IPC/renderer этими portable fixtures не доказываются. Final source hashes
должны совпасть с tested/reviewed до публикации.

Final pipeline9/9 PASS за2,838с со stable production+fixture hashes. Отдельный
source-bound native-failure RED сохранён: original setter частично изменял view,
а cached payload позволял вернуть старое подтверждение. Исправление отзывает
соответствующее поле до успешного decoded того же setter; createTexture/другой
setter не снимает poison, original throwable сохраняется.10consumer methods,
21observer/matcher methods и3observer defect RED→GREEN проверяются отдельно;
они входят в discover suite и не прибавляются к полному CI.

Migration: [receipt](migration-verification.json),
[identity/backup](identity-backup-local-verification.json). Реальный новый test body
и production XML/org.json проходят76source versions335…410, same411 и reject
334/412/schema/no mutation; прежние Android methods byte-identical. Только2из101
storage owner fingerprints обновлены после review, остальные99/политики прежние.
`check_backup_inventory.py` и6inventory tests PASS; это change tripwire, не полный
runtime backup/restore.

Release tooling: [independent review](tooling-review.md),16project-owned files.
Исправленный source downloader принимает378 и отклоняет377;10source verifier tests
PASS. Synthetic evidence rejection checks не заменяют CI/signing/readback.
Version/settings editor audit3017labels/253forms/48files, JS syntax и diff whitespace
проверены. Исторический ledger prefix79abb895 byte-identical, SHA
ab91b8a56cada379e79cd8bead38d1d3700d5c59f9a534fb3c91d8ca6e10aa60.

## Границы

Одна и та же fixture может исполняться в targeted/full/replay/performance прогонах;
их количества не суммируются. Worker benchmark описывает данный executor и
synthetic buffers, не магнитолу. Retention gaps и отсутствие нового crash не
доказывают отсутствие событий вне экспорта. Полная физическая приёмка и новые
журналы после установки относятся к следующему FIELD, а не к software PASS.

## CI correction после локального PASS

Локальный568 receipt относится к snapshot, опубликованному как545d2949.
Первый полный Android CI48105447188 FAILED на3устаревших source literals из2859
methods;0errors/skips,535XML. Python CI не запускался. После этого меняются только
три Android source-contract tests, runtime/portable Python fixtures остаются прежними.
[Failure diagnosis](failed-ci-run1/failure-diagnosis.json) сохраняет точные строки
и verified artifact. Новые test-only проверки и повторный полный CI рассматриваются
отдельно; исторический568 receipt не переписывается под новые test bytes.

[CI contract correction](ci-contract-review/README.md):29actual methods RED3→GREEN0
с одинаковыми pinned fixtures и stable hashes;22actual behavioral повтор PASS.
Production/performance hashes прежние, изменены лишь3Android textual contract
tests и evidence/docs; independent review PASS. Эти повторные29/22 не суммируются
с полным CI или исходным локальным568.

## Полный CI после correction

CI48108638189/runNumber2/attempt1 для source4ade5d32623fc1b84a29fef648db3aa62695f81d
завершён SUCCESS. [Независимый recount](independent-ci-test-recount.json) подтвердил
2859 уникальных Android cases в535 XML и568 Python tests,0failures/errors/skips.
Две архивные XML копии byte-identical; migration case
`restores377AndOlderDefaultsOn378WithoutMutatingRejectedSnapshots` и
[три прежних failed contracts](previously-failed-contracts-ci2.json) PASS.
[Archive verification](archive-verification.json) отдельно проверяет API digest/size,
ZIP CRC/safe paths/provenance. Counts повторных копий, локальных и focused прогонов
не суммируются. Подписанные APK, публичная выдача и KX11 FIELD — отдельные этапы.


## Последующий software closeout

[Closeout378](../../tasks/2026-12-08-release-closeout-378.md) и
[матрица приёмки](acceptance-summary.md) фиксируют SOURCE/TEST/APK/PUBLISH PASS:
actual signed pair и native/DEX проверки, publisher48112337375 SUCCESS,
independent public APK/updater52/24,14assets/13SUMS и exact source inventory.
Этот итог не меняет исторический local568 receipt и не закрывает FIELD.
