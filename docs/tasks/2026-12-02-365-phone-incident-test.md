# 3.6.5 — точные счётчики в проверке incident writer

До изменения: CI 46820838057, orchestration5601a337696d21ac3692eb6d0bfc0cd3ff63c2c4,
runtime source f878db2108111210767cc7e8bde9e8dbd3db9b86. Android compile прошёл;
2595 tests, 1 failure, 0 errors/skipped. Единственный failure —
`PhoneConnectionJournalIncidentTest.storageRuntimeFailureReleasesWriterAndCaptureRemainsFailOpen`,
строка130, абсолютное `contains("incident_write_failures=1")`.
Artifact15574888142 SHA256bc687a871b7066254cdb9b2ed0b3faf3fb61a7dbe9d2ab75e8fcef009e1842a2.

XML содержит AssertionError без before/after состояния, stdout/stderr пусты.
Фактическое значение counter и точная причина этого CI отказа неизвестны.
Runtime PhoneConnectionJournal и исходный тест побайтно совпадают с3.6.4
source335cd96190a70e1024409325bf6bf5b9e571be57. В source доказано: AtomicLong
incidentWriteFailures/incidentCaptureFailures имеют process lifetime и не
обнуляются initialize/clear. Поэтому абсолютное ожидание1 зависит от чужого
состояния; строковый contains дополнительно ошибочно принимает10/11 за1.
Это дефект утверждения теста, не доказанная первопричина конкретного CI run.

Основная задача разрешила только test isolation correction: прочитать численные
before/after и требовать точный delta1, не >=1; добавить полные snapshots к
assert messages и regression повторного failure с ненулевым baseline.
Production counters не сбрасывать, runtime не менять. Сохранить проверки
released writer, fail-open capture, recovery/persistence и pending=false.

Область существующих DIAG-001/003/004/009 и REL-011/014, checkpoint3.6.5/S309:
ограниченная асинхронная запись и явные потери, не ослабление gate. Прочитаны
AGENTS/COMMON/CURRENT, правила диагностики S097/S106, S309 и контекст фактического
writer/test/incident buffer. Requirements check24/449 PASS, revision8e1ca748ab6feda3.

| Критерий до правки | Статус |
|---|---|
| До каждой инъекции точный baseline, после flush delta1, before/after в ошибке | TEST OPEN |
| Повторный storage failure после cooldown проверяет delta1 от ненулевого baseline без reset | TEST OPEN |
| Released/pending/persist/fail-open assertions сохранены, runtime unchanged | SOURCE review OPEN |
| Новый полный CI, APK, публикация и физические gates | CI OPEN; APK/PUBLISH общая задача; FIELD OPEN |

Blind rerun и изменение runtime не разрешены этим исправлением. Следующий CI
должен либо пройти полную проверку, либо дать фактические значения для анализа.

## Результат до повторного полного CI

Изменён только тест: exact numeric matcher читает целое поле, обе инъекции
проверяют `after == before + 1` с полными snapshots в assertion message.
Новый regression выполняет два storage failures с31с cooldown и ненулевым
baseline второй попытки; production counters не сбрасываются. Прежние
writer released, fail-open capture, восстановленная запись файла и pending=false
утверждения сохранены. Runtime PhoneConnectionJournal не менялся.

Независимый bounded harness исполнил реальный production PhoneConnectionJournal
и четыре его зависимости (только Android/diagnostic окружение заменено простыми
stubs): первый цикл write0→1, старое утверждение true; clear/flush/persist PASS;
второй цикл write1→2, старое утверждение false, хотя exactdelta1, writer released,
capture delta1 и recovery/persist PASS. Это детерминированно доказывает дефект
абсолютного утверждения при process-lifetime baseline, но **не восстанавливает
значение счётчика именно CI46820838057**. Локальные evidence:
`verification365/phone-incident-harness/result.log`; полные XML/job.log и
byte-identity hashes — `verification365/fail-run-1/failure-summary.json`
в рабочем verification-каталоге вне публичного source tree.

`git diff --check` PASS. Исполнение изменённого Robolectric regression и полного
Android/Python suite остаётся за следующим CI; локальный stub harness не заменяет
эти gates. SOURCE runtime unchanged, TEST code локально готов, CI OPEN.

Два независимых read-only review PASS: numeric boundaries и exact delta не
ослаблены; cooldown/flush/ненулевой baseline проверены; runtime unchanged.
Конкретных blockers перед следующим полным CI не найдено.

## Общий выпуск3.6.5

Локальные предварительные статусы выше сохранены как история.
[Общий протокол](../releases/3.6.5/README_RU.md) подтверждает SOURCE PASS,
TEST PASS, APK PASS, PUBLISH PASS на runtime
`dcf17df9e51081f3e5c6fcfbb426a71f507f2726` (build46822285374).
FIELD и указанные в этой задаче внешние/физические ограничения остаются OPEN.

В полном CI46822285374 все10 PhoneConnectionJournalIncidentTest прошли без
failures/errors/skips; весь прогон2596 Android/350 Python PASS. Это закрывает
выполнение усиленной числовой regression, не восстанавливая неизвестный counter
первого run46820838057. [CI evidence](../releases/3.6.5/ci-verification.json).

[Полный CI46822285374](https://github.com/AGKulikov/Status/actions/runs/46822285374) ·
[Публикация46824247996](https://github.com/AGKulikov/Status/actions/runs/46824247996) ·
[Анонимный readback](../releases/3.6.5/public-channel-verification.json).
