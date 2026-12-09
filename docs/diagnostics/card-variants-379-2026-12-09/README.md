# Source-boundary replay: compact balloon investigation, 09.12.2026

Read-only production-code investigation at docs HEAD `4983b19e61d44557a62464eaf2e43a6dac1e65c5`
(runtime 3.7.9 `51de68d4ff8ef993881910817b62b088e2e0489c`). No production change or new APK.

The script composes the existing synthetic native/platform fixture with actual
`PrimaryTurnObserver`, `PrimaryTurnSample`, `StockTurnPixelMatcher`, `StockTurnTextures`,
`StockManeuverCommands` and `ManeuverDestinationVisibility` production classes.
It never fabricates a PrimaryTurnSample or source binding in the added cases.
Native fixtures are not a recording or reconstruction of the vehicle's renderer.

Run from any directory:

```sh
python docs/diagnostics/card-variants-379-2026-12-09/replay_binding_boundaries.py --json-jar /path/to/json-20240303.jar
```

Executed on Java 21.0.13.1 via `java com.sun.tools.javac.Main`, Python, org.json 20240303.
JAR SHA-256: `3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed`.

Six isolated scenarios passed; see `replay-output.txt`:

1. Existing standalone initial-pixel acquisition/live-command pipeline.
2. Combined lanes plus distance, with no maneuver-image setter, produces a valid primary card.
3. Complete `LANE_SITE` pixel proof with a different primary maneuver identity is rejected before binding.
4. Exact-current-maneuver pixel proof with an empty frozen payload is rejected before binding.
5. A complete native 16×12 compact texture matches and produces a primary binding.
6. An unscaled native 32×24 texture does not match the fixture GPU image downscaled to 16×12.

Cases 3 and 4 both produce `AWAITING_FIRST_PROOF`, `bindings=0`, `invalid_payload=false`:
that flag describes bound-payload validation and does not distinguish these prebinding causes.
Case 5 disproves a blanket rule that all small textures are ignored. Case 6 identifies a
scale-assumption boundary; it does **not** prove that Navigator applies this GPU scaling on the car.
The field logs do not include the visual-mode/size/payload/identity discriminators needed to select
among those explanations. Do not claim six independent field fixes or a native compact/full switch.

## Subsequent check of the shipped native implementation

The published Navigator 3.7.9 APK has SHA-256
`14d71d103b3fd3dafe980bd5fc0ebe97222528675d4a7c524aeb63198239f13a`;
actual classes8.dex SHA-256 is
`afb6338af1600dd67a7a56ca638b74f6dd7de59ff5517c6f7f4ae76204f0e798`.
[Independent native metadata](compact-native-api-evidence.json) and the
[field review](../FIELD_3_7_9_2026_12_09_RU.md) document that
`ContextBalloonView.setAccent(SECONDARY)` sets scale
0.75 while the other branch sets 1.0. `BalloonTextureImpl.create()` applies that
scale both to bitmap allocation and Canvas drawing before returning ImageProvider.
Standalone ManeuverBalloonViewImpl and the combined JointBalloonContainer inherit
ContextBalloonView. This is static evidence of a compact native rendering path;
it does not identify when the native engine selects it during the recorded drive.

Consequently case 6 is only a matcher boundary, **not an explanation of this known
75% mode**: its compact size is already baked into the native bitmap. Case 5
shows that production capture and binding can accept a smaller complete native bitmap.
The synthetic 16×12 fixture is not a visual reproduction of the original layout.

`StockTurnTextures.forward()` invokes every original API method, including methods
not listed in MapCard.observe(). `setAccent` is neither a semantic command nor a
logged mutation in this observer. A subsequent proxied `createTexture()` reads the
actual bitmap and anchor regardless of accent. `record()` detects changed dimensions
and pixels through bitmap.sameAs and records the replacement texture. Same owner and
association may remain valid across those texture revisions. The available logs do
not expose accent changes or prove that every relevant native update followed that
observed call path; neither universal field support nor a missed mode is established.
