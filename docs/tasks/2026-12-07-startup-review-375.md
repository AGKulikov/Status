# Independent review — startup/resource lookup375

07.12.2026; local release/natro-3.7.5 from cb48b48, uncommitted candidate reviewed.
Scope: FloatingWindowController, NavigatorResourceIds and actual-Java replay;
no other startup/ANCS/card change is accepted by this narrow review. AGENTS,
COMMON/CURRENT/routing/REL/BASE were read in this same task; requirements check
24modules/449rows PASS. Startup375 checkpoint, WIN rows, NAV-019/020/021 and
NATRO-001 constraints reviewed; targeted WIN-018/019/020/ресурс/кэш search33snippets
at revision70295499f12785f6 inspected. Unrelated QNX/resource extraction is not
part of this code review; no claim of exhaustive historical audit.

## Findings and review decisions

- Resource resolution is scoped to the existing Activity/controller. Owner
  Resources identity, package and copied Configuration invalidate positive IDs.
  An in-place configuration mutation is detectable because the stored object is
  copied. Zero/failing resolutions are retried, rather than becoming negative cache.
- Live View selection stays in existing findViewById/bestLiveViewById/rail traversal;
  no new View is retained by the cache. Dimension and color values are fetched from
  current Resources on each accessor. Window/inset/gesture/launch policies and
  native listeners remain unchanged in the diff.
- Main-thread confinement is verified in existing call paths: Activity lifecycle
  and View callbacks, mainHandler poller, and NavigationBridgeClient Messenger
  constructed with Handler(Looper.getMainLooper()) before onMessage calls
  NatroEntryPoint.applyConfiguration/setWindowMode. The cache has no public
  worker-thread route. A synchronized map is not required by these call paths;
  a future background caller would require revisiting that assumption.
- Ownership does not add a new global retention root: the controller already owns
  the Activity/window; cache holds at most64positive IDs and one Configuration.
  Existing controller removal/destroy lifecycle remains unchanged.
- Initial implementation allocated a concatenated type/name key on every hit in
  hot rail/pre-draw/onDraw paths. Reviewer requested preserving the same key
  isolation and total64bound without that steady-hit String allocation. Startup
  author replaced it with type→name maps and one global entryCount. No submap
  is allocated on a miss/failure or after the64entry limit. Configuration changes
  clear both map and counter. The allocation finding is resolved.

No correctness blocker was identified in owner/package/config invalidation or
live-value behavior. Final independent SOURCE review PASS after the allocation correction. Reviewer
executed all6actual-Java replays again: PASS, including cross-type64limit and
80missing-type probes. `git diff --check` PASS. Device startup duration is not measured here;
7rather than700resolver calls in a fixture cannot establish removal of the
observed14–16s cold bridge delay. Full Android compile/CI/APK and WIN/NAV hardware
acceptance remain OPEN. Root owns exact source freeze and storage inventory review.

## Reviewed source fingerprints

- `navigator-mod/src/main/java/ru/natro/navigation/FloatingWindowController.java`: `cc012650e6e0a7db7d76f72da5e02dc7e9131e8b9f84db502ef6ad4c249efc4d`.
- `navigator-mod/src/main/java/ru/natro/navigation/NavigatorResourceIds.java`: `c1512272b2246306a3cce82ec1e93f32bbf7896ce727ebed2ab7b1cdde5b4be7`.
- `tools/tests/test_navigator_resource_ids.py`: `256b18c8b015c13f78e3ca11ed23ae1c690681b1a435a4ec252b2445ec96db7d`.

These hashes identify the local reviewed files, not a released APK/source commit.
No additional runtime changes were made by this reviewer. Root still owns full
exact-source Android/CI/signing/publish and physical acceptance gates.
