# CARD378 source review and reproducible defect checks

This bundle records bounded source/test evidence. It does not claim that every
FIELD377 disappearance had one of these causes, or that KX11 field acceptance is
complete. The additional logs also contain failures whose exact pixel/owner cause
remains unknown. No user log text, private times, coordinates or pixels are included.

## Three independently testable behaviors

1. **Retaining an existing unique proof.** Removing only a previously disproved
   competitor no longer revokes an unchanged winner. The reduced source set is
   remembered, so a returning source is a new competitor. Winner changes, additions,
   structural changes, route/action/window/buffer guards and original expiry still
   revoke the proof. New-capture and preceding-camera validation remain strict.
2. **Conflicting positive actions.** Two strict positives at one source/position
   with different actions are rejected. Their iteration order cannot select an action.
3. **Equivalent immutable output.** All strict-positive owners may supply a common
   frozen main-card payload only when canonical route identity, position, action,
   complete nonempty native commands, anchors, dimensions, combined mode and every
   bitmap pixel agree. This is an owner-unbound group, never a selected live owner.
   Distinct output/identity or any unresolved competitor blocks the group. Full-image
   comparison runs on the pixel worker under the shared work/deadline budget.

The group stays out of map artwork: `PrimaryTurnSample.forMap()` returns null and
the publisher passes that result to `withRouteTurns`; the complete group is supplied
only to main-card construction. No arbitrary `CombinedLaneArtwork` is selected.
Normal uniquely identified map artwork remains unchanged.

At consumption, all original candidates and all members must remain current.
The consumer clears previous live bindings, checks the exact candidate texture set,
native owners, associations, content generations and full live payload equality,
and returns only the frozen payload. It never adopts later setters from one member.
Native command timestamp/revision are captured with the payload and the oldest
lexicographic pair orders the group against fixed commands. Pixel time controls
only the original 1500ms proof expiry; it cannot make old GPU meters newer than a
more recent fixed command.

Actual distance/unit/structural/screensaver changes advance a content generation.
Changing and restoring a value cannot resurrect an old group, including between
consumer calls; identical no-op setters do not advance that generation. The native
wrapper uses nonblocking mutation epochs/in-flight counters around original calls,
and bounded, ordered command locks protect group validation. The final global epoch
read rejects concurrent/reentrant native mutations without holding a monitor around
the original delegate call. Exceptions balance the counters in `finally`. A failed
original setter invalidates that cached command field and discards source proofs;
neither another setter nor a later texture creation can restore it. Only a
successful invocation and decode of the same setter makes that field available
again, with a new proof required. The original native exception still propagates.

## Reproduce baseline RED and current GREEN

Requires Python3, a JDK and the Git object `79abb89590eadef0f6c0f891e0c505cdfb168b77`.
Run from this repository; output directories must be outside the source tree:

```sh
python docs/releases/3.7.8/card-review/reproduce_observer_defects.py --repo . --out /tmp/card378-red --variant baseline
python docs/releases/3.7.8/card-review/reproduce_observer_defects.py --repo . --out /tmp/card378-green --variant current
```

The helper copies all four actual production files unchanged for each variant.
Its frozen Android fixture receives only the native `Texture.card` field which
already existed in real 3.7.7 code. Three baseline assertions fail and the same
three current assertions pass. Receipts include exact source and fixture hashes.
The simple equivalent-output assertion proves availability; the richer regression
suites below prove owner-unbound semantics and negative controls.

## Regression coverage

- `tools/tests/test_primary_turn_observer.py`: actual asynchronous observer/matcher
  captures, including source removal/return, both positive-action orders, complete
  equivalent groups, different third payload, transparent-pixel difference,
  anchors/combined mode, unknown third competitor, interrupted equivalence comparison,
  member revision/removal, new competitor, expiry, route and canonical identity.
- `tools/tests/test_turn_equivalent_group_consumer.py`: actual native factory and
  command/storage/sample/consumer code, original command ordering, prior-binding
  cleanup, whole candidate set, native original-call race and semantic ABA controls.
- `tools/tests/test_turn_equivalent_group_pipeline.py`: real native wrappers,
  `StockTurnTextures`, asynchronous `PrimaryTurnObserver`/matcher and actual
  `currentCard`/`freshest` together. Positive output and newer-fixed ordering,
  mutations and new competitors before consumption, distance/screensaver ABA,
  no-op setters, expiry and native partial-mutation failure are exercised. The
  complete Android publisher/IPC and
  physical destination pixels are outside this portable harness.

Earlier local fixture compilation failures (duplicate Java switch variable names)
were corrected before the successful observer runs. The first consumer prototype
allowed content restoration to reuse an old group; independent pipeline tests
failed distance/screensaver ABA. The final semantic-generation guards reject that
resurrection. A later independent replay also reproduced a partially mutating
native setter throwing while the cached command stayed usable; field poisoning
and proof invalidation address that failure. These are local development results,
not failed or passed field tests. Exact source hashes and outcomes are recorded in
the adjacent observer receipts and the independent pipeline verification report.

## Bounded diagnostic relationships

Each printed proof summary now includes counts of ambiguous, incomplete, projection,
revision, expired and copy-failure captures within the window, so an earlier failure
does not vanish behind a later positive result. Conflict scope and difference bits
contain relationships only: source(1), combined(2), association(4), position(8),
action(16), dimensions/anchor(32), complete command(64), canonical position identity
(128), missing command(256). Window conflict counts/mask retain unprinted conflicts.
Group presence/count is separate from ordinary unique-owner proof. No road text,
coordinates, bitmap data or native owner identifiers are added by these fields.

Exact-source full CI, signed APK checks, public publication and FIELD acceptance
remain separate release gates. Executor timings and controlled fixtures do not
establish KX11 frame pacing, latency or continuous visible guidance.
