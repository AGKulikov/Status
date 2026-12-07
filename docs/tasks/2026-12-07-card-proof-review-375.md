# 3.7.5 — independent review of subpixel proof and bounded matcher repair

Review basis: `cb48b4825a9061cbca5961ed9981f7f11accf88c`; shared release375
working tree, root owns remote/source freeze. AGENTS/COMMON/CURRENT, CARD rows and
[implementation checkpoint](2026-12-07-card-proof-375.md) read; requirements
check24modules/449rows PASS. The earlier scope discovery and versioned passages
in that checkpoint apply: CARD-011/017/018/026, MAP-033/054, GATE-035/041/058;
CARD-019/020/GATE-060 original graphics and REL-008/011/014 evidence limits.
No new requirement, configuration, storage, vehicle interface or native callsite.

## Review before additional production edits

The step4→3 sweep correction is supported: integer shifts−1/0/+1 combined with
positive bilinear phases cover displacement [center−2,center+1]. Four-pixel steps
leave fractional gaps; three-pixel steps cover them without expanding the measured
rectangle. Maximum positions per24×24 segment rise49→81; two measured segments,
64total route/artwork trials,512Ki-pixel capture and900ms lifetime remain. Owner,
route, source, competitor ambiguity, sampling and original pixels are unchanged.

An additional adversarial replay used the existing32×24 stock-like texture and
painter with eighth phases at the24px motion limit. Negative XY displacement
−23.875 fails both old step4 and new step3. Direct matcher investigation isolates
interior-only ranking: all best4 alignments fail the full opaque boundary, while
four lower-ranked alignments pass the same complete comparison. At base−24/−24,
full-valid probe errors1830/1906/1924/1940 rank below four invalid candidates
1063/1190/1258/1500. No actual failing trip frame was available; this synthetic
counterexample does not establish how often field gaps have this cause.

Root authorized a bounded repair after scratch evidence. Plan before edits:
select at most4 opaque2×2 extremity positions during existing prepare traversal;
check them with unchanged pixelError before interior ranking, without adding to
the error sum. Each check is a predicate already required by matchesAll. Therefore
no prior full-valid alignment can be removed or demoted; only candidates guaranteed
to fail the full scan are filtered. Keep4full scans,225phase/shift candidates,
original tolerance, texture identity/immutability and every scene/ambiguity guard.

Acceptance: a direct real matcher replay must fail before/pass after on the
32×24 counterexample; real Observer must pass both directions/X/Y/XY, distances4
and24, fractions.125… .875 (84 positive and84 ambiguous cases). Run complete
Observer and matcher regressions. Existing stale content, hidden source, ambiguous
candidates, lifecycle and motion bounds must remain accepted/rejected as before.
Source review by card_timeline confirms the prefilter implication; final code
review/hash pending. FullCI/APK/PUBLISH root-owned; physical cost/continuity FIELD OPEN.

## Cost and fidelity limits

The theoretical extra work is4×225=900 pixelError calls per matcher invocation.
At64trials×2segments×81positions this is at most9,331,200 extra pixelError calls
per capture batch, before early rejection or a found match. The interior probe
ceiling rises40→44 (10%); full scans remain at most4 per position. This bound is
not an elapsed-time estimate.900ms capture expiry and512Ki readback budget do not
prove the CPU work completes within900ms. Device CPU/timing remains FIELD OPEN.
Storage is4extra ints plus one small array per prepared texture, no extra image
or PixelCopy. Rejecting invalid edge alignments can reduce interior/full work;
no device speedup is claimed.

The existing full painter clamps the final row/column; an earlier exploratory
painter omitted them and falsely rejected integer motion. That corrected artifact
is not evidence for this repair. The counterexample here is independently traced
to a full-valid alignment lost by top4 selection. Real GPU edge compositing is not
simulated exactly. A separate72×38 fixture over441 phase/center combinations
passes both old and candidate matchers, so this is texture-dependent rather than
a claim that all intermediate phases previously failed.

Scratch candidate: all6 existing Observer/matcher unittest methods PASS (12.189s),
and expanded84positive+84ambiguity cases PASS. Production edits/tests are next;
these results alone are not final source/APK or physical acceptance.

## Production result

The direct32×24 matcher regression was added and run against the previous matcher
before production editing: FAIL at `opaque boundary must not let invalid shifts
crowd out full-valid alignment` (1unittest error,0.893s). This independently
reproduces the ranking defect without Observer, motion sweep or async timing.
The production matcher now performs the4opaque extremity prechecks and retains
all prior ranking scores/full comparisons. Expanded Observer tests preserve the
previous18quarter-phase cases and add eighth phases/max24 to84positive plus
84ambiguity combinations. The matcher test also corrupts interior content after
success and still requires rejection. No capture/readback or Observer policy
change was added by this repair.

Frozen production/test SHA256:

| File | SHA256 |
|---|---|
| StockTurnPixelMatcher.java | b2f0a412bf1460ac0a273557262c0818a06064675421c92329eed1ed53cabb76 |
| PrimaryTurnObserver.java | 935113596e7391489c9e4c3e6e3150ca963bbb7a514ed9ac40158ce0c1c244ee |
| test_primary_turn_observer.py | e944d319cbb15df840559aff6bf5896ef9fdb59b09e90936760c41a784afb398 |
| test_stock_turn_pixel_matcher.py | 85d2937320de71119afc96018c9e186d0646ff68abc2b14328598e7e41d08ba6 |

Core step3 independent source review PASS; its original before-step3 quarterly
failure remains recorded in the implementation checkpoint and is distinct from
the pre-existing top4 selection defect. Matcher final independent review assigned
to health_check. SOURCE implemented, whitespace check PASS; fullCI/APK/PUBLISH
root-owned and FIELD physical continuity/CPU still OPEN.

Final focused command `python -m unittest tools.tests.test_primary_turn_observer
tools.tests.test_stock_turn_pixel_matcher -q`: all6methods PASS,12.951s, on the
frozen hashes above. This includes full prior lifecycle/stale/ambiguous regressions
and168 expanded sweep combinations; counts are nested cases, not extra unittest
methods. Focused TEST PASS; no local failure hidden or assertion weakened.

During final test review, the first expanded distance4 offsets were found to have
replaced the original fractional gap positions. Corrected the test to preserve
`1+fraction`/`−3+fraction` for distance4 and use outer offsets only at distance24;
production code unchanged. The earlier12.093s pass used preliminary test hash
505866fefde48d2d7379fb8447a4731cd8a1204b48f388c868cfb2b24607df5d and does not
substitute for the final12.951s six-method run on the frozen table above.

An additional scratch comparison retained the final matcher and restored only
the sweep step4: it still FAILS at direction−1/X/distance4/fraction.125. Thus the
original geometric hole and the interior-ranking omission are independently
covered; the new prefilter does not make the step3 correction redundant.
