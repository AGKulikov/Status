# Independent CARD381 geometry acquisition review

The independently executed production chain passes 13/13 scenarios. The exact380
baseline passes eight guards and fails five positive acquisitions. This supports
the narrow source correction: a native geometry revision may be identified during
an already requested readback when its complete candidate universe and motion
envelopes are covered by that readback. It does not establish the cause of every
FIELD380 disappearance or accept physical HUD/cluster continuity.

Baseline: `a2c9d26edf86c41567a2ff55bb05322569cbb93e`. Final candidate fingerprints:

| Production class | SHA256 |
|---|---|
| PrimaryTurnObserver | `157eb185670da73b633c968ca07693441ff98100abd3a04ee723b6328549b301` |
| StockTurnPixelMatcher | `9971ebfbdfd6a1250c842c6331e2747e80cc1ac222e3764bccc2fc6f45ec2c20` |

[Baseline](baseline-red.json) and [candidate](candidate-green.json) pin all seven
complete production inputs, the runner and effective synthetic fixtures. The
runner compiles copied, immutable production bytes and verifies the source stayed
unchanged during the run. No manufactured PrimaryTurnSample is supplied: the
actual factory wrapper, native command generations, texture registry, asynchronous
observer, strict matcher and current-card consumer establish the result. Android,
the native view and GPU buffer are synthetic. Coordinates, text and pixels in the
fixture are artificial; no vehicle log frame is included.

## Causal cases and negative controls

| Case | Baseline | Candidate | Meaning |
|---|---|---|---|
| Native bitmap shrinks during queued read | RED | PASS | Full new bitmap and envelope already captured |
| Smaller bitmap changes normalized anchor | RED | PASS | Shift stays within covered footprint |
| Bitmap expands inside unchanged larger rival's original crop | RED | PASS | No new capture is required; rival is still tested |
| New envelope exactly touches original crop edge | RED | PASS | Complete coverage is sufficient |
| GPU still contains the previous same-owner geometry | RED | PASS | Newly measured original pixels retain their own proof timestamp; current owner supplies live commands |
| New envelope exceeds original crop by one pixel | PASS | PASS | Missing coverage remains UNKNOWN |
| Formerly clipped future turn becomes eligible outside old crops | PASS | PASS | Newly eligible competitor cannot be omitted |
| Changed candidate remains clipped at another in-viewport turn | PASS | PASS | No proof of absence is invented |
| Native owner rewrapped | PASS | PASS | Old source cannot bind new owner |
| Arrow changes and returns (ABA) | PASS | PASS | Non-road monotonic fence remains effective |
| Route epoch changes before callback | PASS | PASS | Old callback cannot authorize new route |
| Capture expires | PASS | PASS | Original deadline is preserved |
| Geometry changes after first tile, before later tile | PASS | PASS | Earlier untested rival invalidates whole capture |

All positives also check the measured native texture, current maneuver, original
sample timestamp, real main-card distance80 followed by live70, and rejection by a
different same-arrow maneuver identity. The later-tile baseline stops before the
second read because its blanket geometry rejection already fails closed; the
candidate explicitly reaches the second crop before its later revision is rejected.
The receipts retain that distinction rather than pretending both versions execute
the same interleaving.

The full 26-outcome RED/GREEN comparison was repeated after diagnostics froze.
The 13 candidate cases are independent of the author's117 scoped regressions;
measurement sequences below are not additional unit tests or full-CI counts.

## Initial fixture corrections

[Initial baseline](initial-fixture-baseline.json) and
[initial candidate](initial-fixture-candidate.json) are retained as superseded
harness evidence, not accepted production results. Three harness assumptions were
corrected without changing production:

1. A wrong-identity consumption deliberately clears the live binding. That negative
   assertion was moved after the live-distance assertion.
2. The route test originally completed both the cancelled old capture and a valid
   new-route capture. It now delivers only the cancelled callback.
3. The baseline may stop before requesting the second tile. That safe early refusal
   is now distinguished from the candidate's executed later-tile interleaving.

No production blocker was discovered by these initial failures. The final runner
also records actual work/trial counters, with unchanged bounds asserted.

## Source and budget review

The new callback path recomputes all route-point candidates, including a point
whose request-time bitmap was clipped. It keeps original trials, adds no crop,
requires the entire new bitmap inside the viewport and its bounds expanded by26px
(24px capture motion plus2px sampling margin), intersected with the viewport, inside
one existing crop. Additions commit together before any worker executes. Uncovered,
clipped, recycled, changed-owner or changed-non-road-association candidates fail
closed. Later-tile revisions remain unknown. Strict pixel tests, fixed freshness,
proof age, original request time and consumer identity rules are unchanged.

The source caps remain8 native sources,2 history entries per source,10 route turns
plus an optional lane site,64 capture trials,512Ki-pixel total readback,
25,165,824 shared work units and900ms cooperative deadline. Callback geometry work
is bounded metadata/rectangle work on the main callback; no bitmap scan was added
there. New trials use the existing worker allowance. The preceding-projection
addition stores only point references, not an accumulating chain of scenes.

The positive geometry cases measured20,420–48,151 work units with3–4 trials. The
later-tile negative uses6 trials and32,060 units. The expired case stops at6,384
units. These are synthetic cases, not a worst-case guarantee for every geometry.

### Selected whole-observer corpus

The existing project-owned378 benchmark was reused with the same frozen380
Android/native fixture for both variants:5 warmup sequences and10 measured
sequences for each of three selected cases. Full production observer/sample/matcher/
reflection classes were compiled. [Baseline](observer-baseline.json) and
[candidate](observer-candidate.json) each report30/30 fresh unique proofs, zero
retained-only results and identical work/allocation counts:

| Scenario | Work units per final capture | Worker allocation per sequence |
|---|---:|---:|
| nominal2 | 27,819 | 52,656 bytes |
| coldtwosegmentmedium64 | 5,819,253 | 3,996,408 bytes |
| coldlarge8history | 22,302,851 | 31,084,360 bytes |

Worker CPU measurements are retained in JSON, without a speed or no-regression
claim. The runs were sequential after the author's scoped run; machine-wide quiet
was not independently guaranteed. These counters exclude main/UI callback work,
hooks, IPC, peak/retained heap, Android/native rendering and KX11 scheduling. The
legacy corpus does not itself exercise the new geometry callback; the13 full-chain
cases above do. Large cold allocations remain a material vehicle-performance limit.

[Deadline cancellation](cancel-deadline.json) and
[generation cancellation](cancel-generation.json) both leave no proof, recycle the
capture and retain exactly12,432 work units before/after worker release. Deadline
wait is952ms on a real monotonic clock, with no generation change. Native raster
extraction is unpreemptible while blocked; cooperative cancellation is observed
after release. These two checks do not prove a hard900ms execution bound on KX11.

## Native geometry investigation and limits

[Native evidence](native-geometry-evidence.json) records actual published380 APK
SHA256, DEX hashes and14 selected compiled-method fingerprints/offsets, with our own
summaries. No APK, DEX, original decompiled code or private log data is stored here.
The normalized anchor and bitmap allocation use the same native texture envelope.
Combined createTexture/getAnchor/getSize delegate to the same selected container.
The factory boolean is fakeManeuverAsLanesOnPolyline, not current/next identity.
The inspected native interfaces expose no route identity that would authorize an
unmeasured handoff. This is bounded Java/API evidence, not exhaustive native C++
analysis or proof of final physical placement.

The earlier chat inference that callback_trials=0 implied no rejected geometry was
incorrect and is explicitly withdrawn. Zero means no appended trials. Existing
FIELD380 window counters include geometry rejections; this correlates with the
source limitation, without establishing that it caused the entire long interval.
Generic anchor/dp/px/double-scale fixes are unsupported by this investigation.

## Reproduce

Use a JDK, Python3, an org.json jar via `JSON_JAR`, and the baseline Git object.
Run from the repository root; write outputs outside the tree:

```sh
python docs/releases/3.8.1/card-independent/replay_geometry_independent.py --source-root . --revision a2c9d26edf86c41567a2ff55bb05322569cbb93e --receipt /tmp/card381-baseline.json
python docs/releases/3.8.1/card-independent/replay_geometry_independent.py --source-root . --receipt /tmp/card381-candidate.json
python docs/releases/3.8.1/card-independent/run_focused_observer_bench.py --repo . --revision a2c9d26edf86c41567a2ff55bb05322569cbb93e --out /tmp/card381-bench-baseline
python docs/releases/3.8.1/card-independent/run_focused_observer_bench.py --repo . --out /tmp/card381-bench-candidate
python docs/releases/3.8.1/card-independent/run_focused_observer_bench.py --repo . --out /tmp/card381-cancel-deadline --cancel deadline
python docs/releases/3.8.1/card-independent/run_focused_observer_bench.py --repo . --out /tmp/card381-cancel-generation --cancel generation
```

Scoped independent review: **PASS at the pinned source hashes; no blocker found.**
CARD/MAP source guards and NAV/NATRO worker limits remain intact on the reviewed
paths. Full CI, signed APK/publication and physical FIELD acceptance are separate
root-owned gates. This review does not close the negative FIELD380 result.
