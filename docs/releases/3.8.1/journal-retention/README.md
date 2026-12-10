# Journal retention and Sprut origin: scoped source evidence

Base a2c9d26, release/natro-3.8.1; diagnostic-only changes. Three exact INFO
broadcast-receipt envelopes use fixed3 RAM slots and30s windows. First receipt
is queued immediately; repeat_count excludes that first record, retaining
first/last repeat elapsed and wall clocks. Summaries explicitly report payload
comparison UNKNOWN and that flush time is not event time. They flush on ordinary
traffic at expiry, warning/error/incident boundary, or export. There is no new
timer or probe. A stopped process can lose pending RAM observations; clear and
disable discard them with counts and fence previous queued generations.

Only receiver/action metadata is aggregated. Changed/additional fields, unknown
formats, warnings/errors, lifecycle transitions and every causal trace pass
unchanged. Existing full ActionRecorder events and ANCS startup/incident paths
are untouched. Existing system-process events now also enter bounded operations
history. No file budgets, roots, settings/defaults, network/auth/DNS/retry or Music
behavior changed. Sprut's harmless origin becomes timing_origin=configuration;
the existing credential filters are unchanged.

## Executed evidence

- [Baseline RED](baseline-local-red.txt): actual original production journal and
  Sprut trace fail3 new requirements: origin survives export, external lifecycle
  survives actual main rotation, and receipt volume is bounded. Failures preserved.
- [Candidate GREEN](candidate-local-green.txt):7 new actual production journal/
  real-file/export scenarios plus9 unchanged existing scenarios;16tests PASS,
  zero errors/failures/skips. Includes disk-blocked producer10000receipts, exact
  accounting, metadata/severity/clock/clear/disable boundaries, privacy and rotation.
- [Actual JUnit](local-junit.txt):3 pure receipt policy tests +4 Sprut trace tests,
  7PASS. Detached/repeated flush, exactdeadline and explicit counter saturation
  included. Historical Sprut assertion updated to exact short configuration origin,
  retaining numerical origin checks and prohibiting a process-origin claim.
- Two actual Android ZIP regression cases added: pending receipts→journal/manifest/
  README, and actual Sprut trace→journal/operations with credential negatives.
  These require full Android CI and are **not counted as locally executed**.

[Actual production field-volume replay](field-volume-replay.json) uses unchanged
FIELD380 journal records with their timestamps. The session prefix differs in the
host fixture, so measured baseline940317bytes differs from original951132bytes.
Candidate609476bytes: **35.184% fewer bytes for this same input**.22 first receipts
plus20 summaries account for all1778 receipt observations. All1876 other records,
including1018 causal and4 lifecycle transitions, match byte-for-byte after the
fixture session prefix. No ordinary/critical queue drops occurred.

A separate synthetic repetition of this recorded traffic four times exercises
real rotation, with unchanged1.5MB→900KB budgets: retained span332948ms baseline
versus515779ms candidate (about5.55→8.60minutes). This is a workload replay, not a
new vehicle measurement or a guarantee of full381 retention. New CARD diagnostic
traffic changes volume; no30minute or exact35% on-car improvement is claimed.
The flush barrier can still be completing queue bookkeeping when its state is
sampled, so accepted/drained may differ by one despite queued0; those counters
are not claimed to form an atomic fully-drained snapshot.

Only aggregate results are committed. Private field input and replay outputs stay
outside Git; no addresses, user content or raw logs are included. [Source hashes
and test scope](local-verification.json) bind these results to the reviewed files.

## Storage and acceptance limits

DiagnosticJournal and DiagnosticBundle are existing files owners. Review confirms
archived diagnostics only, no restore activation or keys/roots/defaults/schema/
adapters. The [expected inventory failure](storage-review-pending.txt) identifies
these two changed owners plus the separately owned release migrator; root final
fingerprint review remains pending. Fingerprints were not blindly updated here.
Source/scoped TEST evidence does not replace fullCI, actual APK, publication or
physical FIELD. Earlier CARD failures remain open.
