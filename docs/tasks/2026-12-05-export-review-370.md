# Independent export review — 3.7.0

Текущий итог: **SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN**.
[Протокол выпуска](../releases/3.7.0/README_RU.md). Ниже сохранена история
подготовки; её прежние OPEN и промежуточные числа не подменяют итог выпуска.

Reviewed the follow-up to CI2 and the startup-history I/O amplification finding,
against base8c9678d and the uncommitted shared production changes. Existing
DIAG001…004/008/009, ANCS006 and backup/privacy/REL requirements remain unchanged.
Requirements check24/449 and diff whitespace checks PASS. This is a source/test
review, not an Android/vehicle or publication acceptance.

## Findings resolved

- Seven source-clock checkpoints (+1/+3/+8/+15/+30/+60/+120s) and one first
  ROUTE_READY replace recurring one-second full-archive rewrites. The cursor and
  one-shot READY flag cannot be reset by ordinary events, failed writes or manual
  clear. Delayed checkpoints coalesce into one claim. At most8 automatic claims,
  unchanged revisions skip I/O; manual clear is a distinct user-requested action.
- One scheduled future with cancellation removal, generation tickets and a running
  flag prevents queued duplicate drains. READY/clear arriving during I/O remain
  pending and are scheduled by the writer's finally block. No filesystem I/O runs
  while holding the producer lock. Async clear/pending limitations remain explicit.
- Both new records and imported snapshots use the full-record768-character cap;
  data is already redacted before capping. Four sessions ×256 records remain the
  file bound. Monotonic last-observed metadata no longer regresses with late arrivals.
- Independent review found that the initial READY could still be evicted by later
  startup milestones, despite having been persisted earlier. Author pinned the first
  ROUTE_READY inside the existing64-milestone allowance. The same production fixture
  (READY after200 routine records,76 later startup milestones, routine flood) returned
  `first_READY_retained=false` on base and `true` after the fix; both retained256 lines.
- The clear-during-write Robolectric test now explicitly requests its test snapshot
  before awaiting blocked I/O. It no longer depends on real executor time advancing
  the separately simulated Android clock. Files.readString/writeString were removed
  from the Android test source; the actual early-checkpoint test advances its clock.

## Independent validation

Recompiled actual production PhoneConnectionJournal, history/policy, framing and
queue classes with narrow Android boundary stubs and Android-compatible checked
JSON.15 pure JUnit tests PASS. Actual serialized adapter replay PASS: persisted
checkpoints at1s/3s before a4.7s exit, urgent firstREADY,1000 subsequentREADY events
without additional automatic claim, one scheduled future, clear during blocked
getFilesDir, stale snapshot discard, and pending acknowledgement after completion.
The fixture supplies synthetic records and real monotonic executor time; it does
not replace Robolectric/Android CI or prove flash latency on KX11.

Local evidence: verification370/export-review/independent-replay.log and
first-ready-before.log / first-ready-after.log. Independently reran the tracked
`tools/benchmark_phone_startup.py --android-json-jar <android-json.jar> --mode schedule`:
PASS; source hashes were emitted alongside the result. Author's reproducible fixture
and tests remain the committed source of validation; private diagnostic records
were not copied to this report. That review preceded CI3; its follow-up is below.

## CI3 follow-up: shared fixture state and a real directory race

CI3 at495f5428 compiled the Android sources and ran2804 tests with two failures in
PhoneStartupExportTest. The first failed to persist `short-first`; the second failed
in the setup flush with startup_pending=true. The failure state retained counters
from earlier incident/journal tests, so the supposedly fresh startup fixture was
sharing process statics, delayed executors and an older monotonic-clock anchor.
Production clear intentionally preserves the expired startup window and the finite
automatic-write budget; resetting those rules in production would hide this error.

Independent reproduction also confirmed a production bug: three phone writers
can observe an absent diagnostics directory concurrently. The losing mkdirs()
returns false after another writer successfully creates it. The old guard treated
that valid directory as unavailable storage. A300-directory replay of the actual
adapter first observed85 startup failures and85 pending snapshots. The committed
synthetic replay, recompiled against exact495f5428, independently reproduced35
startup,62 incident and37 ordinary failure rounds out of300; all35 startup failures
remained pending. The frequency is scheduling-dependent. CI3 did not log the
individual IOException reason, so this proves a real defect without claiming that
every CI3 failure had precisely this cause.

The final shared CompleteJournalFile.ensureDirectory helper rechecks isDirectory()
after a losing mkdirs(). Reviewed all five shared-directory writers: the three
phone paths, DiagnosticJournal and ActionRecorder. The helper still rejects a
genuine failure and an existing regular file. The startup policy, write bounds,
generation checks and production clear behavior are unchanged.

The test fixture now disarms and invalidates the previous timer, cancels its future,
drains all three writer executors, and only then resets the test startup anchor,
history and one-shot budget. A regression expires the old window and consumes READY,
proves production clear cannot reopen it, then verifies the isolated fixture can
persist its own first READY. No existing assertion was removed.

Independent final-source validation:

- `tools/benchmark_phone_startup.py --android-json-jar <android-json.jar> --mode directory-race`
  PASS:300 fresh directories,0 startup/incident/ordinary failures,0 pending snapshots.
  The tracked PhoneStartupDirectoryRaceReplay uses synthetic clear records only.
- The same tool in schedule mode PASS:1s/3s early persistence, immediate first READY,
  repeated READY admission bound, one queued future, clear during active I/O and
  pending acknowledgement. Source and dependency hashes accompany both runs.
- Deterministic shared-helper tests exercise a concurrent mkdir winner, a real
  failure and a regular file; the pure history/policy/helper suite is recorded in
  verification370/export-review/shared-helper-pure-tests.log.
- The release agent reports7 non-ZIP actual Robolectric methods passing locally,
  including fresh-process fixture reset; full Android CI remains a separate gate.

Evidence: verification370/export-review/directory-race-before-replay.log,
directory-race-after-shared-helper.log and schedule-after-directory-fix.log.
No remaining source-review blocker found for this correction. CI4, APK, PUBLISH
and FIELD remain root release gates; host timings do not establish vehicle latency.


## Завершение выпуска 05.12.2026

SOURCE/TEST/APK/PUBLISH PASS: runtime6f799e88, CI47509787384
(2808 Android / 396 Python, без ошибок и пропусков), publisher47511195606.
Root независимо проверил XML, реальные APK и публичное скачивание всех трёх
приложений. [Протокол](../releases/3.7.0/README_RU.md) и
[матрица приёмки](../releases/3.7.0/acceptance-summary.md) уточняют прежние OPEN
подготовки. Аппаратные критерии и ограничения этого исследования остаются FIELD OPEN.
