# Independent export review — 3.7.0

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
were not copied to this report. No remaining source-review blocker found. CI3, APK,
PUBLISH and FIELD remain the root release gates.
