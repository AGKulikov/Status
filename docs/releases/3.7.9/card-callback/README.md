# CARD 3.7.9 — asynchronous GPU revision acquisition

SOURCE fix and local TEST evidence, 09.12.2026. FIELD remains open: these replays
cannot prove the cause of every interval seen on the KX11, or the physical result
of the new APK. Baseline `09fde4549071e0aa2412508d48a818a2c9477728` is unchanged.
Observer under review SHA-256:
`8b0d736674aef1f1bc9b1a2c2f9ea1a6d591b127317240767c4d72bfdf28fb1d`.

## Reproduced defect

The observer froze native texture candidates when requesting PixelCopy. The
asynchronous GPU read can finish with a newer native revision created meanwhile.
That revision was absent from the matcher input even when its exact native pixels
were visible. Request-time history covered GPU lag, but not this GPU advance.
The old test fixture copied pixels synchronously inside `request()`, masking the
ordering. The new fixture copies the current buffer before invoking the callback.

The callback now freezes current/recent revisions created after the request,
only for the original owner/association and identical dimensions/anchor. Every
added revision participates at every original eligible turn/action in all tiles.
No candidate is chosen by nearest turn or arbitrary native owner. The first
callback freezes the universe; a newer current or recently retired revision at
a later tile makes the entire capture incomplete. Unknown geometry or a total
above64trials also remains incomplete. Previously omitted optional history is
not re-added by this pass.

The strict matcher, original 512KiPixel crop limit,4tiles,64trials,
25,165,824-unit shared worker budget,900ms deadline,320ms attempt interval,
24px motion bound and1500ms proof lifetime are unchanged. Pixel preparation stays
on the serialized worker. A callback does not renew the request timestamp or
native command timestamp. Equivalent groups retain their original revision and
native-time guards; they cannot turn a changed owner's output into a live binding.

## Evidence

| Evidence | Result |
|---|---|
| New callback observer replay, real observer/sample/matcher,13scenarios | GREEN; baseline initial2positive RED,8guards PASS before the extra history/multitile/bound cases |
| Independent frozen platform fixture with pinned production baseline,17scenarios | Baseline15PASS/2RED; candidate17PASS; see `../card-independent/` |
| Actual native factory/command capture/StockTurnTextures→observer→currentCard,4scenarios | Baseline positive RED,3negative guards PASS; candidate allGREEN |
| Full focused observer/matcher/textures/command/group suite,9modules | 60tests PASS; final receipt `local-green.txt` |

`pipeline-red.txt` records the real native pipeline failing to acquire first
proof on the baseline observer. In the candidate, a90m command created at10250
reaches the main-card consumer through a request begun at10200. The native command
time stays10250 and proof time stays10200; a subsequent80m native command remains
live. Changed association, absent GPU pixels, revised equivalent groups, and a
wrong route epoch cannot authorize that binding.

The existing `revision_during_worker` test now uses one shared tile to describe a
native change after its final GPU read. A separate negative tests a change between
different tile readbacks. The `revision_during_copy` assertion compares complete
known bitmap contents because its fixture deliberately gives revisions2+ the
same pixels; a newly encountered object with identical pixels is now legitimately
matched. These changes preserve the negative guard against accepting different,
unobserved artwork.

To reproduce with a JDK and org.json dependency available:

```sh
PYTHONPATH=tools/tests JSON_JAR=/path/to/json.jar python -m unittest \
  test_primary_turn_callback_pipeline test_primary_turn_callback_revisions \
  test_primary_turn_observer test_stock_turn_pixel_matcher \
  test_stock_turn_pixel_matcher_budget test_stock_turn_textures \
  test_turn_command_freshness test_turn_equivalent_group_pipeline \
  test_turn_equivalent_group_consumer -v
```

For the integrated RED replay, extract the baseline observer to a temporary
`PrimaryTurnObserver.java` and set `PRIMARY_TURN_OBSERVER_SOURCE` to that file.
The other pipeline components remain their real production source files.

## Diagnostic boundary

Bounded existing turn-proof records now include callback trial counts, aggregate
expanded/geometry-unknown/budget-unknown/later-revision sample counts,
`first_acquisition`, and the stage-specific `capture_scene_change`. A
`binding_changed` transition includes `binding_detail` (source added, association
changed, confirmed source missing, turn identity/visibility, surface/backing, or
projection failure). No pixels, road text, coordinates, or new owner IDs are
recorded. These values distinguish an unsuccessful revision transition from a
positive absence; `revision_changed` alone still does not establish causation.

No live-map visibility policy, MAP-040 event filtering, native artwork/commands,
settings/storage, or car interfaces changed here. SOURCE/local TEST are distinct
from the root release owner's CI/APK/PUBLISH states and from future FIELD checks.
