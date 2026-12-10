# 3.8.1 — journal receipt retention and Sprut origin metadata

Prerecord before production edits,10.12.2026. Base/remote verified by root and
local HEAD a2c9d26edf86c41567a2ff55bb05322569cbb93e, release/natro-3.8.1.
Main [prerecord](2026-12-10-improvements-381.md) authorizes this scope.
AGENTS/common/current, requirements check449PASS, whole-ledger DIAG/rotation/
aggregation/retention search27sections and relevant full S106/S180/S302 reviewed.
NATRO-031/MUSIC and existing380 network checkpoint retain all transport policies.
Backup contract completeness/automatic owners/archive groups and diagnostic
revision read; DiagnosticJournal is existing files owner, fingerprints only after
final diff review by root. No new keys/settings/defaults/files/roots/adapters.

FIELD380:3654records/951132bytes;1778 INFO lifecycle broadcast receipt records
consume347702bytes; they contain receiver/action only, not payload equivalence.
All1018 causal trace records and four other lifecycle changes remain intact.
Root approved narrow three-family30s RAM aggregation and unchanged file budgets.
First receipt immediate; counts and first/last repeat clocks summarized on period,
warning/error or export; unknown metadata/severity passes; clear/disable fences
pending metadata and accounts for discard. No generic causal dedupe, background
probe/timer, main-thread IO or payload suppression. Existing action recorder keeps
its independent full events. Add system-process to bounded operations protection.
Shorten harmless Sprut timing_origin value, leaving all credential redaction intact.

Acceptance DIAG-001…004/007/008/009, NATRO-031: actual production journal+export,
secret negatives, first/last/count, metadata/level/unknown boundaries, backwards
clock, clear/disable, no disk lock on producer, queue loss, actual rotations and
FIELD-volume replay. Preserve causal/root/error/context/ANCS history and count
model separately from actual execution. SOURCE/TEST initially OPEN; fullCI/APK/
PUBLISH/FIELD and physical retention remain separate. No30minute promise.

## Scoped result

Implemented the prerecord without enlarging file budgets or changing any causal
trace/ANCS/transport behavior. Added3exact receipt slots,30s count summaries,
explicit unknown payload semantics, export/error flush and clear/disable fences;
system-process joins existing operations protection. Sprut origin is short enough
for the unchanged secret filter. Root policy review and independent source review
found no blocker; runtime source hashes frozen in
[verification](../releases/3.8.1/journal-retention/local-verification.json).

Original source fails3new behavior scenarios (preserved baseline RED); candidate
7new+9existing actualjournal tests PASS, pureJUnit3+4 PASS. Actual AndroidZIP
cases added but not executed locally. Real FIELD380 input replay yields35.184%
byte reduction with all1876nonroutine records identical after fixture session
prefix; all1778receipts accounted. Four-cycle synthetic workload with actual
rotation retains332948→515779ms. This does not predict new381CARD log volume or
close whole-drive FIELD. [Detailed evidence](../releases/3.8.1/journal-retention/README.md).

Backup owners DiagnosticJournal/DiagnosticBundle reviewed for archive policy,
no roots/keys/defaults/schema/adapters added. Inventory correctly requires their
fingerprints plus release-owned migrator; root final review/update pending.
No staging/commit performed by this component owner. SOURCE/scopedTEST PASS;
fullAndroidCI/ZIP/APK/PUBLISH/FIELD and physical restore remain OPEN.
