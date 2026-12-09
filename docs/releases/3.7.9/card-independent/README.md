# Independent CARD379 asynchronous GPU acquisition review

Scope: production `PrimaryTurnObserver`, `PrimaryTurnSample`, matcher and reflection
helper, with a frozen Android boundary fixture from baseline commit
`09fde4549071e0aa2412508d48a818a2c9477728`. No production files are changed by this
review. The scenario adds a real asynchronous ordering absent from the former
fixture: the pixel read completes with a frame newer than the request-time native
texture, before the Java PixelCopy completion callback.

Prerecord: AGENTS, requirements check (24 modules / 449 rows), COMMON, current
FIELD378/checkpoint, CARD-011/013/017/018/026 and S324/S334/S346 were read before
writing this harness. Source baseline matches the parent-verified remote HEAD.
Guards retained: source/window/route/action identity, original proof timestamp,
freshness, native graphics, exact pixel predicate, complete competitor universe,
900ms capture deadline and shared work budget. No FIELD acceptance is inferred
from this synthetic replay. Camera and source changes are negative controls.

The baseline fixture source is stored alongside this report so later production
test changes do not silently change this independent test's environment. The
runner adds only its own scenario switch cases. It uses the same actual four
production files for the current variant, or copies those files unchanged from
the pinned baseline Git commit for the baseline variant.

Run from repository root (a JDK with the compiler module is required):

```sh
python docs/releases/3.7.9/card-independent/reproduce_gpu_advance.py --variant baseline --out /tmp/card379-independent-red
python docs/releases/3.7.9/card-independent/reproduce_gpu_advance.py --variant current --out /tmp/card379-independent-green
```

## Independent result, 2026-12-09

The unchanged baseline produces two expected failing positive scenarios and passes
all 15 negative controls. The candidate passes the identical 17 scenarios. See
[baseline-red.json](baseline-red.json) and [candidate-green.json](candidate-green.json)
for the exact source, fixture and runner SHA-256 receipts and individual outcomes.
The baseline runner exits 1 because the two positive expectations fail; that is the
expected RED result, not a compilation error. Both compilations succeed.

| Boundary / oracle | Baseline | Candidate |
| --- | --- | --- |
| No previous proof; GPU and native texture advance before callback | FAIL | PASS |
| Same advance with a delayed callback; original request timestamp required | FAIL | PASS |
| Identical new pixels at two different route turns | PASS | PASS |
| Replaced source, changed association, added or removed competitor before callback | PASS | PASS |
| Surface replaced, camera moved outside bound, expired capture, changed route | PASS | PASS |
| Competitor added or removed after callback while worker is blocked | PASS | PASS |
| A second existing owner's current revision matches pixels but differs in output | PASS | PASS |
| A second existing owner's callback history revision matches pixels but differs in output | PASS | PASS |
| A further revision arrives for a later, distant readback tile, current or already retired to history | PASS | PASS |

The fixture preserves the production global texture serial rule: callback-created
textures have serials greater than every request-time texture. The pixel read is
completed explicitly after the native/GPU update, before the callback. The worker
guards use a latch at bitmap extraction and change the source registry only after
the callback has already selected its candidate set. The two distant route points
force separate PixelCopy readbacks; the later-tile case requires unresolved evidence
to reject a unique proof, even when the first tile has a strict positive match.

## Review findings

The causal defect is request-time candidate freezing: the returned GPU bitmap can
be newer than every immutable texture available when the copy was requested. The
baseline then cannot acquire the first proof even with exact visible pixels. This
is independently reproducible software behavior; it does not establish that every
FIELD378 gap had this cause.

The reviewed fix adds same-source, same-association callback revisions to every
original route-point trial before the worker runs. It keeps original projection
coordinates and preceding projection deltas, and later measures current movement
against them. Equal size/anchor is mandatory, so the additional patterns stay
within the already requested crop. A changed footprint, more than 64 trials, or a
new current or historical revision at a later tile makes the entire capture
incomplete. The matcher,
opaque/detail predicate, shared work budget, cancellation deadline, freshness
clock and native consumer ownership rules remain unchanged. Pixel extraction
stays on the serialized worker. New source/association changes are checked before
matching and again before committing a sample.

No blocking issue remains in this reviewed scope. The candidate retains the
conservative immutable group-output guard: a callback revision cannot turn an
ambiguous or mutated owner group into a chosen owner's live command stream.

## Evidence limits and closeout

- SOURCE: actual observer/matcher implementation reviewed, including callback,
  worker, finish and multi-tile paths; source receipts are pinned in the JSON files.
- TEST: independent baseline RED / candidate GREEN above. The Android/native
  source registry is a frozen synthetic boundary; this is not an Android device
  instrumentation test or the complete stock native command-to-HUD pipeline.
- APK/PUBLISH: OPEN in this report; the release owner records these gates separately.
- FIELD: OPEN. The user's observed HUD loss is confirmed, but the exact original
  GPU contents and every runtime interleaving are absent from the logs. A new drive
  must verify that the main HUD card persists while Navigator's main sign remains
  visible; release diagnostics must distinguish callback revision recovery from
  geometry, owner, budget and deadline rejection.

The affected CARD-011/013/017/018/026 and S324/S334/S346 constraints remain in force;
this report supplies an independent test gate, not a replacement specification or
project-wide acceptance claim. Native command timestamps, group mutation and
transport/consumer behavior need the separate existing production pipeline suites
and release evidence.
