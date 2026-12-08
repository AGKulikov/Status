# Independent CARD377 whole-observer review — 2026-12-08

The measured capture-budget regression is fixed at 48 × 512 KiPixels = 25,165,824 logical units. Both baseline376 and the final377 production snapshot created a **fresh proof in all 630/630 measured observation sequences**, with zero retained-only outcomes. No unresolved source-level blocker was found in this review. This is an executor/source gate; it does not close KX11 CPU, frame-pacing, ANR, native PixelCopy, or physical card-continuity gates.

## Exact source and fixtures

Baseline Git commit: `fd2be23bd6ebc1c08b542c2157f5a785092a6a91`.

| Class | Baseline SHA-256 | Final377 SHA-256 |
|---|---|---|
| PrimaryTurnObserver | `935113596e7391489c9e4c3e6e3150ca963bbb7a514ed9ac40158ce0c1c244ee` | `cbbaa1c0baf6a711059ecfa8a3a5f1f97d1d8419779ff589b75052ad9d07fc15` |
| PrimaryTurnSample | `9c5537464c3a27db1f875fd0465d13e5bfb3d0443b266b1c6ec4ad51e1c6395f` | `9c5537464c3a27db1f875fd0465d13e5bfb3d0443b266b1c6ec4ad51e1c6395f` |
| StockTurnPixelMatcher | `b2f0a412bf1460ac0a273557262c0818a06064675421c92329eed1ed53cabb76` | `c165b69fcc76d7bfb8e3c9a23e87297b7578eb8a0b129a36687e174c211f5aad` |
| ReflectMethods | `0fd3525cc0443f1118d03ae1fba698e2fe8c1eff14c5dde5ed0b352ce4e1eae0` | `0fd3525cc0443f1118d03ae1fba698e2fe8c1eff14c5dde5ed0b352ce4e1eae0` |

`baseline_final-results.json` and `final48-results.json` preserve all source, fixture, and benchmark hashes. The runner obtains the existing `JAVA` fixtures from `tools/tests/test_primary_turn_observer.py` at the baseline commit; all those fixture strings match the hashes used for the final runs. Only the four complete production classes differ between the paired runs. Native/Android APIs are fixtures; the observer, sample, reflection helper, and matcher are the actual complete classes. No production source was edited by this reviewer.

## Method and corpus

Each scenario ran in its own JVM, with 15 warmup sequences and 30 measured sequences. Process runs were serial; other agents paused their heavy checks for the timing window. Worker CPU is `ThreadMXBean` time for `NatroTurnArtwork`; bytes are HotSpot per-thread allocated bytes. Timings are one warmed paired run, not a statistical performance guarantee. Exact work counts and proof outcomes are the primary gates. JSON wall p50/max include the fixture event loop, painting/copying and 1 ms completion polling; they are not Android UI latency.

All `twosegment*` CPU/allocation figures include **two captures per sequence**: a priming capture, then the measured dual-segment capture. Their work-unit column belongs only to the second capture. Fresh means `sampledAt == the current capture time`; a non-null older sample is separately counted as retained and never accepted as a fresh PASS.

Textures are 32×24 by default, 192×96 for `medium`, and 900×450 for `large`. Unique sources differ in three late pixels; the visible winner is last in the trial ordering. `5` uses five source hypotheses; `history5` uses two current sources plus three histories, with at most two histories per source. `64` uses eight textures × eight route positions across a 1280×720 scene. Moving cases sweep (+24,+24), up to81 points per trial. Dual-segment cases also test the measured preceding (−24,−24) segment, up to162 points per nonmatching trial. All candidates participate.

`cold` clears only the pattern cache before the measured capture, including **after priming** in dual-segment cases. `largehistory` is one current405,000-pixel texture plus one history. `large8history` is eight current textures plus one405,000-pixel history: nine trials and one477,904-pixel readback crop. The history remains within the production512 KiPixel global history limit. It is a deliberate supported-size stress case, not claimed to be typical field content.

The benchmark clock is controlled so that work-unit exhaustion can be isolated. It does **not** time out a slow sequence at900ms. The separate real-clock test below exercises the deadline.

## Final measured results

| Scenario | Fresh baseline / 377 | Retained 377 | Work units 377 | Worker CPU ms baseline → 377 | Worker bytes baseline → 377 |
|---|---:|---:|---:|---:|---:|
| nominal2 | 30/30 / 30/30 | 0 | 27,819 | 0.237 → 0.273 | 51,584 → 52,488 |
| stationary5 | 30/30 / 30/30 | 0 | 20,764 | 0.348 → 0.365 | 26,080 → 29,720 |
| moving5 | 30/30 / 30/30 | 0 | 200,764 | 1.363 → 1.529 | 38,880 → 39,320 |
| stationary64 | 30/30 / 30/30 | 0 | 167,806 | 0.627 → 0.780 | 263,200 → 268,208 |
| moving64 | 30/30 / 30/30 | 0 | 2,471,806 | 15.546 → 17.780 | 427,040 → 391,088 |
| large | 30/30 / 30/30 | 0 | 1,360,539 | 9.679 → 12.366 | 1,911,936 → 1,912,848 |
| history5 | 30/30 / 30/30 | 0 | 20,764 | 0.311 → 0.627 | 26,080 → 29,720 |
| movinghistory5 | 30/30 / 30/30 | 0 | 200,764 | 1.223 → 2.149 | 38,880 → 39,320 |
| coldhistory5 | 30/30 / 30/30 | 0 | 35,314 | 0.436 → 0.669 | 58,360 → 62,120 |
| coldlarge | 30/30 / 30/30 | 0 | 2,975,986 | 15.061 → 15.779 | 5,152,248 → 5,153,184 |
| twosegment5 | 30/30 / 30/30 | 0 | 346,564 | 2.300 → 2.650 | 75,328 → 76,816 |
| twosegment64 | 30/30 / 30/30 | 0 | 4,768,156 | 27.772 → 35.405 | 853,536 → 781,768 |
| coldtwosegment64 | 30/30 / 30/30 | 0 | 4,791,472 | 27.765 → 36.244 | 956,832 → 885,448 |
| movingmedium5 | 30/30 / 30/30 | 0 | 414,657 | 5.719 → 5.423 | 158,080 → 159,440 |
| twosegmentmedium64 | 30/30 / 30/30 | 0 | 5,236,961 | 40.147 → 49.075 | 1,699,488 → 1,631,400 |
| coldtwosegmentmedium64 | 30/30 / 30/30 | 0 | 5,819,253 | 43.255 → 54.001 | 4,063,778 → 3,996,074 |
| largehistory | 30/30 / 30/30 | 0 | 2,160,847 | 32.319 → 25.656 | 1,912,064 → 1,913,888 |
| coldlargehistory | 30/30 / 30/30 | 0 | 5,391,866 | 40.277 → 39.535 | 8,392,688 → 8,394,560 |
| coldlarge8history | 30/30 / 30/30 | 0 | 22,302,851 | 244.945 → 195.743 | 31,075,770 → 31,084,085 |
| stationarymedium5 | 30/30 / 30/30 | 0 | 234,657 | 4.649 → 3.341 | 145,280 → 149,840 |
| large8history | 30/30 / 30/30 | 0 | 7,763,171 | 192.258 → 136.018 | 1,912,960 → 1,921,059 |

Ordinary warm observations remain small on this executor: nominal2 .237→.273 ms worker CPU and stationary5 .348→.365 ms. Accounting increases some negative-heavy costs: moving64 15.546→17.780 ms and dual64 27.772→35.405 ms per two-capture sequence. The largest cold scene improves244.945→195.743 ms as witnesses avoid repeated long scans. These are mixed results, not a blanket CPU-improvement or no-latency-regression claim. The history and small-case timings can vary with JVM compilation/noise; the exact work and fresh-proof results do not.

The final largest cold scene allocates about31.08 MB per sequence versus31.08 MB baseline, mostly original raster arrays and cloned pattern pixels. Lazy candidate arrays avoid allocating225 entries for every rejected sweep point; moving64 allocations decrease427,040→391,088 bytes. Additional nominal allocations are small but recorded rather than hidden.

## Capture budget selection and rejected caps

The initial4,194,304-unit cap deterministically starved an otherwise valid64-trial dual-segment capture. A non-null retained priming proof initially concealed that failure; fresh timestamps exposed it. The final-source reproduction in `limited-cap8.json` yields0/3 fresh,3/3 retained, exactly4,194,304 units.

The intermediate6,291,456-unit cap covers the measured cold medium dual64 case (5,819,253) and one large current+history (5,391,866), but fails the nine-texture cold case. `limited-cap12.json` reproduces0/3 fresh at exactly6,291,456 units.

The final largest cold scene needs22,302,851 units. 48 × MAX_PIXELS gives2,862,973 units of measured headroom (12.8%) while retaining the separate900ms deadline and local strict4A cap. Cap32 would be insufficient. This supports the selected cap on the stated corpus; it does not claim every legal texture/motion combination completes. Budget exhaustion must continue to return UNKNOWN safely. No texture resolution, sweep hypothesis, FPS, data frequency, or strict predicate was reduced to fit the cap.

## Independent deadline and cancellation check

`RealDeadlineProbe.java` substitutes monotonic `System.nanoTime()` for Android `elapsedRealtime()` in the fixture. The actual production observer starts a capture and blocks in worker `getPixels`. The test deliberately does not run the main-thread timeout and does not call `work.stopped()` while blocked. After950ms real elapsed time it releases the raster call. The worker itself observes expiry, does no preparation/matching work, recycles the bitmap, and cannot publish proof.

Observed:955ms elapsed;3.737ms from release to recycle; work before/after both12,432; generation unchanged; no proof. This independently demonstrates worker deadline cancellation without relying on a fired MAIN timeout. It also exposes the limitation honestly: an in-progress native/raster call cannot be forcibly interrupted, and the deadline is cooperative once that call returns. No exact900ms hard preemption or physical-device scheduling guarantee is claimed.

The owner executable regressions additionally cover route-generation cancellation, unknown+positive competitors, same-identity history, unknown across later tiles, complete negatives around an unknown, freshness expiry, cold preparation, and strict rank-five proof. Their final suite evidence is maintained by the owner; this review did not duplicate the full suite while root was running the full local Python suite.

## Source review

- `StockTurnPixelMatcher.java:139`: all225 allowed phase/shift candidates can survive ranking. MATCH requires a complete unchanged strict predicate; failed opaque pixels are necessary-condition witnesses. The strict/witness allowance is shared within one call and bounded by4A, including nonopaque scan visits (`:170`, `:201`). Exhaustion is UNKNOWN, not absence.
- `StockTurnPixelMatcher.java:43`: shared work includes both preparation scans and clone, candidate/probe bookkeeping, selection, strict visits and witnesses. Scalar loops poll cancellation at most256 charged units apart; bulk copy costs are reserved first and checked again afterward. 4A is not the full-call or full-capture cost.
- `PrimaryTurnObserver.java:478`: one shared work budget begins before PixelCopy and spans all tiles, sources, revisions and motion segments;900ms elapsed time and volatile generation provide cancellation. GetPixels reservations precede raster allocation/copy (`:585`, `:596`); incomplete preparation is not cached as null (`:599`).
- `PrimaryTurnObserver.java:570`: unvisited trials remain UNKNOWN, including later unrequested tiles. A strict positive may settle another revision only for the same source/association/turn/action identity. Any unknown competitor blocks uniqueness. Sweep/current/preceding aggregation preserves uncertainty (`:620`).
- `PrimaryTurnObserver.java:683`: incomplete observations cannot create a proof or increment confirmed-absence count; original sampledAt/freshness and owner/epoch/source/projection gates remain. Matcher work stays on the single raster worker. Existing native-request and pixel-area limits remain.

No new UI-thread raster loop or blocking wait was introduced in the reviewed production diff. This is structural evidence and bounded executor validation, not proof that Android UI/ANR or KX11 frame pacing cannot regress. Field gates remain open. No inference is made that the synthetic rank-five defect caused the reported25-second field gap.
