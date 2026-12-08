# Independent CARD378 full-observer measurements — 2026-12-08

The measured378 snapshot preserves all630/630 fresh acquisitions in the21 legacy cases, with zero retained-only outcomes. The11 new exact-content group cases produce330/330 fresh group proofs; baseline377 rejects all330 as ambiguous. None of the378 group samples authorizes map artwork. This passes the stated executor corpus for the exact hashes below; vehicle continuity, CPU, frame pacing and memory-pressure gates remain OPEN.

## Provenance and method

Baseline runtime: `7adf411583b4d0a9244364d88d84e0ac46ca33f3`. The four complete production classes are compiled independently for each variant. Android/native APIs and upstream texture/publisher acquisition are frozen synthetic fixtures. The only compatibility change is the additional fixture `Texture.card` field, identical for both runs; no baseline production behavior is replaced. See [recipe and limits](README.md), [runner](run_observer_bench.py) and [mechanical audit](receipt-audit.json).

| Class | Baseline SHA-256 | Measured378 SHA-256 |
|---|---|---|
| PrimaryTurnObserver | `cbbaa1c0baf6a711059ecfa8a3a5f1f97d1d8419779ff589b75052ad9d07fc15` | `60a61346ed1bf536f574cc0c09608cce5a602adcf7bc8ae6d8a80b0e12d23182` |
| PrimaryTurnSample | `9c5537464c3a27db1f875fd0465d13e5bfb3d0443b266b1c6ec4ad51e1c6395f` | `e8973acff8e918304a0fb9e10c15c58b790f6ead416ea0a5879d7093a84d2e26` |
| StockTurnPixelMatcher | `c165b69fcc76d7bfb8e3c9a23e87297b7578eb8a0b129a36687e174c211f5aad` | `29fef7d00357ff594b4c2cbdb1b9183510f9bd2c2c16252d051ab877aa91c0f9` |
| ReflectMethods | `0fd3525cc0443f1118d03ae1fba698e2fe8c1eff14c5dde5ed0b352ce4e1eae0` | `0fd3525cc0443f1118d03ae1fba698e2fe8c1eff14c5dde5ed0b352ce4e1eae0` |

Each scenario ran in its own JVM:15 warmup sequences,30 measured sequences, serial execution. The initial baseline overlapped another agent’s already-started checks during approximately its first11 seconds. The exact affected case cutoff was not recorded, so all32 baseline scenarios were rerun in two quiet segments (first15, then remaining17), each retaining full15/30 counts. Only the repeated rows are used below. The initial receipt is retained as superseded historical evidence and contributes no comparative timing/allocation row. All authoritative baseline rows and all32 final rows ran after other heavy jobs paused. No statistical confidence, cross-device speedup or no-regression claim follows from one paired run.

Authoritative row selection: [baseline first15](baseline-repeat15-results.json) plus [baseline remaining17](baseline-repeat17-results.json); [current](current-results.json) supplies every378 row. [Merge provenance](merge-provenance.json) identifies every selected row and receipt SHA. [Initial baseline](baseline-initial-results.json) is fully superseded for comparison. Source, effective/original fixture, Java and probe hashes are recorded. The runner verifies production/probe hashes before and after each scenario; the audit checks current working-tree hashes and every outcome. All measured CPU/allocation deltas are strictly positive. A [separate actual-worker counter check](counter-capabilities.json) confirms supported/enabled, nonnegative, advancing JVM counters.

CPU and allocation are for `NatroTurnArtwork` only, excluding main/UI, hooks, IPC and full-process costs. Tables show per-sequence averages calculated from total counters divided by30. Dual-segment CPU/allocation includes both priming and second captures, while work units belong only to the final capture. Wall p50/max are retained in JSON; fixture painting/copy/event-loop time makes them unsuitable as Android UI latency. The ordinary clock is controlled; the900ms real deadline is tested separately.

## Legacy cases: unchanged acquisition coverage

Every row has30/30 fresh unique proofs in both versions,0 retained, and30/30 map-authorized unique samples. Work units are exactly equal between variants in all21 rows.

| Scenario | Work units378 | Worker CPU ms377 →378 | Worker allocated bytes377 →378 |
|---|---:|---:|---:|
| nominal2 | 27,819 | 0.411 → 0.281 | 52,488 → 52,656 |
| stationary5 | 20,764 | 0.378 → 0.398 | 29,720 → 29,888 |
| moving5 | 200,764 | 1.412 → 1.459 | 39,320 → 39,488 |
| stationary64 | 167,806 | 0.583 → 0.757 | 268,208 → 268,376 |
| moving64 | 2,471,806 | 16.680 → 16.168 | 391,088 → 391,256 |
| large | 1,360,539 | 10.477 → 9.634 | 1,912,848 → 1,913,016 |
| history5 | 20,764 | 0.516 → 0.375 | 29,720 → 29,888 |
| movinghistory5 | 200,764 | 1.322 → 1.528 | 39,320 → 39,488 |
| coldhistory5 | 35,314 | 0.414 → 0.488 | 62,120 → 62,288 |
| coldlarge | 2,975,986 | 17.636 → 16.355 | 5,153,184 → 5,153,352 |
| twosegment5 | 346,564 | 2.734 → 2.723 | 76,816 → 77,152 |
| twosegment64 | 4,768,156 | 31.892 → 26.498 | 781,768 → 782,104 |
| coldtwosegment64 | 4,791,472 | 33.875 → 30.789 | 885,448 → 885,784 |
| movingmedium5 | 414,657 | 4.686 → 4.825 | 159,440 → 159,608 |
| twosegmentmedium64 | 5,236,961 | 43.564 → 43.910 | 1,631,400 → 1,631,736 |
| coldtwosegmentmedium64 | 5,819,253 | 53.331 → 47.998 | 3,996,074 → 3,996,410 |
| largehistory | 2,160,847 | 25.322 → 27.191 | 1,913,888 → 1,914,056 |
| coldlargehistory | 5,391,866 | 35.774 → 38.116 | 8,394,560 → 8,394,728 |
| coldlarge8history | 22,302,851 | 192.817 → 187.804 | 31,084,085 → 31,084,253 |
| stationarymedium5 | 234,657 | 3.608 → 3.570 | 149,840 → 150,008 |
| large8history | 7,763,171 | 153.383 → 141.192 | 1,921,060 → 1,921,227 |

Timings are mixed: nominal0.411→0.281ms; stationary5 0.378→0.398ms; moving64 16.680→16.168ms; large-history25.322→27.191ms. These are observed worker costs, not a blanket improvement. The new sample lists add approximately168 allocated bytes per unique capture (336 for two-capture sequences). Largest legacy cold allocation remains about31.08MB per sequence.

## Exact-content groups: newly completed work

All rows below have baseline0/30 fresh and378 30/30 fresh group proofs, with0 retained and0 map-authorized group samples. Distinct owners have identical full synthetic pixels, payload, anchor/combined and route identity. Baseline can stop at the second positive owner;378 must complete group equality and remaining trials. Its additional work is the cost of the newly supported proof, not a like-for-like speed regression or a claimed optimization. Baseline ambiguous priming also discards preceding geometry, so dual-segment group sequences do not perform equivalent second-capture work in the two versions.

| Scenario | Trials / owners378 | Work units377 →378 | Worker CPU ms377 →378 | Worker allocated bytes377 →378 |
|---|---:|---:|---:|---:|
| group2 | 2 / 2 | 16,434 → 17,281 | 0.310 → 0.401 | 27,840 → 28,040 |
| group8 | 8 / 8 | 16,434 → 33,361 | 0.286 → 1.027 | 27,840 → 34,760 |
| group64 | 64 / 8 | 158,978 → 175,905 | 0.551 → 0.855 | 264,352 → 271,272 |
| movinggroup64 | 64 / 8 | 2,246,978 → 2,479,905 | 13.788 → 15.957 | 375,712 → 394,152 |
| twosegmentgroup64 | 64 / 8 | 2,246,978 → 4,521,105 | 15.707 → 31.117 | 640,064 → 774,288 |
| coldgroup64 | 64 / 8 | 181,642 → 198,569 | 0.635 → 0.802 | 316,192 → 323,112 |
| coldtwosegmentgroup64 | 64 / 8 | 2,269,642 → 4,543,769 | 15.259 → 32.900 | 743,744 → 877,968 |
| coldlargegroup2 | 2 / 2 | 4,996,164 → 5,401,243 | 29.786 → 31.086 | 8,394,592 → 8,394,792 |
| coldlargegroup8 | 8 / 8 | 4,996,164 → 19,952,785 | 35.193 → 123.234 | 8,394,592 → 27,843,484 |
| coldlargegroup8history | 9 / 8 | 4,996,164 → 22,378,042 | 31.274 → 134.869 | 8,394,592 → 31,084,904 |
| largegroup8history | 9 / 8 | 1,765,270 → 7,839,019 | 17.674 → 83.340 | 1,913,920 → 1,921,879 |

The largest new cold group/history capture uses22,378,042 of25,165,824 logical work units, leaving2,787,782 units (11.1% of capacity). It allocates about31.08MB on the worker and takes134.869ms worker CPU per sequence on this executor; baseline abandoned that scene after two positive owners at31.274ms and about8.39MB. This extra computation/allocation is explicitly retained in the result. It remains below the unchanged logical cap on this corpus; not every legal texture/motion scene is guaranteed to finish. Exhaustion must remain UNKNOWN.

## Bounds, cancellation and limitations

The production source keeps one raster worker, the existing64-trial and512-KiPixel readback bounds, the shared25,165,824-unit work cap and900ms cooperative deadline. New full-pixel equality charges each pixel against the shared budget; string equality reserves its maximum length first. Group members/positive bookkeeping are bounded by the captured candidates, and group sample/source lists contain references rather than new bitmaps. No UI-thread bitmap loop, capture frequency, resolution, AA or rendering policy was changed by this review.

Per-worker allocated bytes measure allocation traffic, not peak/retained heap or a leak bound. Pattern caches and Android/native behavior need separate device evidence. The fixture itself keeps request/diagnostic records, so these short repeated runs cannot close long-run memory-pressure, GC or ANR gates. Real StockTurnTextures freezing and downstream consumer freshness/exception behavior are outside the four compiled production inputs and need their own actual-source regressions.

[Cancellation receipts](cancellation-results.json) cover both variants ×deadline/generation ×unique/eight-owner setup:8/8 PASS. All finish with no published proof, recycled capture and exactly12,432 work units before/after release. Deadline cases waited at least950ms of real monotonic time without main timeout execution; generation stayed unchanged. Explicit clear changed generation and cancelled cooperatively. The measured378 release-to-recycle times were1.52–1.67ms; these are observations, not a scheduler bound.

The blocked first raster extraction is deliberately unpreemptible until released. Cancellation after its return is demonstrated; this probe does not isolate the middle of the new sameContent loop. Per-loop source accounting and owner regression tests are separate evidence. No900ms hard preemption or physical KX11 deadline is promised.

## Acceptance accounting

- CARD378-C: executor full-capture acquisition, equivalent group/map exclusion and budget corpus PASS at the listed hashes; full consumer/exception-path and physical continuity require separate gates.
- NATRO-023/GATE-075: bounded work and recorded worker allocations/costs PASS for this corpus; comparative KX11 CPU/quality/speed and memory pressure OPEN.
- NAV-019/021/GATE-087/107: no benchmark production edits and no change to live map policy; physical map/frame/white-start acceptance OPEN.
- DIAG/REL privacy/evidence: only synthetic fixtures and source/test receipts are public; no user pixels, geography, private identifiers or log contents.
-30-iteration measurements and cancellation configurations are not added to unit-test or full-CI counts. APK/PUBLISH/FIELD are not asserted by this report.
