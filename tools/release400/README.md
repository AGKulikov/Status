# Release 4.0.0 preparation

This release includes the iPhone profile renewal service, instrument startup,
ANCS recovery and HUD alignment changes. It retains the user's map scale.
Natro 4.0.0 uses version code 208021433 and Navigator 30.3.0 Natro 4.0.0 uses 739564677.
The Android pair contains two collapsible browser lists and the dedicated TLS listener for Files.
Helper 76 with encrypted backups, Live Activity and the NatroFiles provider is a separate iPhone installation.
The helperChanged flag refers only to the contents of the standalone Android update.
Music 8 remains unchanged.
Use signed 3.9.9 as the previous pair and the immutable Navigator 3.5.8
packaging baseline. The previous publisher is ca41094f600a3ed839f577833f6370480958b34a.
These templates are inactive on the runtime branch.

## Exact source and CI

1. Complete implementation, integration review, storage inventory and required
   gates. Prepare a separately reviewed source checkout descending from the
   existing public runtime, with production code, tests, release tooling and
   implementation documentation. Do not merge private diagnostic research history.
2. Commit and publish that exact approved runtime on `release/natro-4.0.0`.
   Use a separate clean orchestration checkout at the pinned previous publisher.
   Run `prepare_orchestration.py --checkout CHECKOUT --source SOURCE --tree TREE`.
   This copies inactive templates and creates the exact build request. It does
   not commit, push, trigger a build or publish a release.
3. After reviewing the resulting diff, create `ci/natro-4.0.0` and publish the
   orchestrator. The build verifies the release branch tip and tree, executes
   the complete Android and Python suites, checks settings/storage contracts,
   and produces two unsigned APKs. No skipped test is accepted as a full pass.
4. Download all four Actions archives and verify their declared SHA-256 digests
   before extraction. Preserve run, orchestrator, source and tree identities.
   Recount Android test XML independently; compare actual Python evidence.

Navigator packaging checks classes19, manifest and the existing reproducible
startup wrappers in classes4/classes8/classes15. Native bodies and all other
baseline entries are restored/compared, and the bridge must contain exact
`mod=4.0.0;format=3` identity. Comparing against installed 3.9.9 must show only
manifest/classes19 changes. No new native hook is authorized by this tooling.
The pinned previous APK is also inspected for the actual map API declarations,
including weak camera-listener registration/removal and the direct image-ready
callback overload; Java compile stubs alone cannot establish that boundary.
The actual paired DEX files must expose protected-area capability bit 17 and
message 23, advertise/check the capability, dispatch the message, and carry the
geometry through drawing, IPC and placement calls. The build saves this proof for
the unsigned pair. Signing, reconstruction and the independent review repeat the
DEX inspection against the final APKs; the release summary binds both proofs to
the corresponding APK hashes. A previous protocol marker alone does not pass.

## iPhone renewal in the Geely APK

Use Ubuntu 24.04, Python 3.12, JDK 21, NDK r27d (27.3.13750724) and Rust
1.96.0 with aarch64-linux-android. The build prepares the locked native modules,
then runs both host suites and the five smoke checks sequentially. It validates
the packaged ARM64 libraries, Android 9 imports, JNI descriptors and credits
via renewal/check_native.py on the unsigned APK. The publisher repeats that
check on the reconstructed signed APK. The summary compares payload hashes
for both APKs and keeps the separate host checks out of the unittest totals.
The only new Android platform permission is CHANGE_WIFI_MULTICAST_STATE for
iPhone discovery on the local network. Natro also defines and uses the app-owned
ru.natro.statuswidget.permission.SERVICE_MODE_INTERNAL permission for service
mode. The independent verifier requires exactly signature protection on its binary
manifest declaration and rejects any additional permissions. Navigator must have
no permission changes. Device and Apple service checks are pending.

## Local signing

Use the stable private key outside the repository; no new key or debug-signing
fallback is permitted. The verified CI signing-tools archive contains the exact SDK tools and the
three JARs needed to verify both APKs offline. The workflow copies only the
SHA-256-pinned JARs used by the actual pair verifier. Set ANDROID_HOME to the
extracted signing-tools directory for signing and independent checks. The
verifiers resolve cmdline-tools/verification and check each JAR digest again.
Keep the previous APK pair and packaging baseline outside that directory.
The separate baseline artifact contains the public 3.5.8 Navigator packaging reference.
After verifying its pinned hash, place it with the two previous APKs in REFERENCES_DIR.

```sh
export ANDROID_HOME="$CI_SIGNING_TOOLS"
python tools/release400/sign_release.py \
  --candidate "$CANDIDATE_DIR" --sdk "$CI_SIGNING_TOOLS" \
  --references "$REFERENCES_DIR" \
  --keystore "$PRIVATE_KEYSTORE_FILE" --password-file "$PRIVATE_PASSWORD_FILE" \
  --output "$RELEASE_DIR" --source "$SOURCE_COMMIT" --tree "$SOURCE_TREE" \
  --orchestrator "$BUILD_ORCHESTRATOR" --run "$BUILD_RUN_ID"
```

The script refuses a dirty or mismatched runtime checkout. It verifies input APK
pins, signs the exact CI candidates, checks stable signer/v2/v3/API28/alignment,
creates the two update manifests and signature-only deterministic gzip handoffs,
and reproduces both signed APKs byte for byte. No key or password is transferred.
The summary derives test counts from real XML/unittest evidence and identifies
both APKs. These are source, test and artifact checks; FIELD remains separate.

Run the independent direct verifier from the same source checkout:

```sh
python tools/release400/independent_apk_review.py \
  --candidate "$CANDIDATE_DIR" --sdk "$CI_SIGNING_TOOLS" \
  --references "$REFERENCES_DIR" --release "$RELEASE_DIR" \
  --source "$SOURCE_COMMIT" --tree "$SOURCE_TREE" --run "$BUILD_RUN_ID" \
  --output "$RELEASE_DIR/independent-apk-verification.json"
```

## Publication inputs

The reviewed publisher receives two manifests/reports/signature files, two release
notes, `verification-summary.json`, two signature-only gzip handoffs, and a
`publish-input.json` binding source/tree/orchestrator/run and exact archive hashes.
It reconstructs the APKs, repeats payload and metadata checks, compares draft
assets byte for byte, verifies the source tag and then makes Natro latest.
Anonymous readback repeats updater selection, downloads and APK verification for
both changed applications. It does not modify or republish the Music channel.

## Preparation checks

```sh
python -m unittest tools.tests.test_navigation_startup_candidate
python tools/release400/template/.github/scripts/test_release_summary_400.py
python -m unittest discover -s tools/release400/verification -p test_check_public_source.py
```

The latter two checks use synthetic evidence only to verify rejection behavior. They
cannot substitute for actual full CI, signed APK checks or physical installation.

The independently built Natro candidate is bound to the staged Navigator before
CI artifacts are uploaded. Signing and the summary reject an absent, different,
or falsely optional pair. The direct APK review also records every localized
application label and verifies the Natro embedded Git source revision.

## Reproducible independent checks

The `verification/` helpers are included in the public source before source freeze.
Use a scratch release directory outside Git for APKs, archives and private signing
material. `SOURCE_COMMIT`, `SOURCE_TREE`, `BUILD_ORCHESTRATOR` and `BUILD_RUN_ID`
must come from the exact published source and completed build. No test count is
fixed in advance. The explicit restore testcase is
`restores399AndOlderDefaultsOn400WithoutMutatingRejectedSnapshots`.
The Python results must include executed cases for the crowded primary card,
route annotation anchors and their reported offset, the live card acquired at the
anchored turn, individual owner diagnostics and a texture built across two
placement values. The 3.8.5 cases cover complete upper-edge maneuver artwork,
live card handoff, persistent GATT 133 recovery through a fresh connectable
advertisement from the exact bonded device, bounded scanner-failure fallback,
and the bridge identity check. The 3.8.6 cases add direct maneuver data on both
displays during a 22-second transition, same-arrow and same-distance identity
changes, live distance and lanes without a surface, one probe after two slow 133
failures, fast retry boundaries and the new bridge identity.
The 3.8.7 cases cover route-based graphics without an active tablet prompt,
bounded replacement scanning, pre-link cache behavior and current bridge identity.
The summary and independent recount also require the migration test and Android
cases for Bluetooth evidence filtering, invalidation and ownership. For 3.9.8 the review requires executed cases for ignition polarity, subscription
ownership, stale permissions and frames, window handoff, and competing launch
paths. The 3.9.9 checks cover first display across the 20 m threshold,
lateral artwork, live signal handoff, simultaneous occupancy, the empty
notification snapshot and the exact 3.9.8 upgrade references. Version 4.0.0 adds the
close-turn cursor mask, encrypted renewal state, and the exact 3.9.9 upgrade references. The publisher
checks each required test ID against CI evidence for this pair.

Save build API metadata as `{ "run": <run response>, "artifacts": <artifact response> }`.
Download the four observed artifact ZIPs as `candidate.zip`, `sdk.zip`,
`test-reports.zip` and `baseline.zip`; both identity and all archive hashes/sizes are checked before
any extraction. Extraction destinations must not already exist.

```sh
python tools/release400/verification/verify_ci_archives.py \
  --root "$RELEASE_WORK" --metadata "$RELEASE_WORK/ci-artifacts.json" \
  --output "$RELEASE_WORK/archive-verification.json" \
  --source "$SOURCE_COMMIT" --tree "$SOURCE_TREE" \
  --orchestrator "$BUILD_ORCHESTRATOR" --run "$BUILD_RUN_ID"
python tools/release400/verification/recount_ci_tests.py \
  --candidate "$RELEASE_WORK/candidate" --test-reports "$RELEASE_WORK/test-reports" \
  --output "$RELEASE_WORK/independent-ci-test-recount.json" \
  --source "$SOURCE_COMMIT" --tree "$SOURCE_TREE" \
  --orchestrator "$BUILD_ORCHESTRATOR" --run "$BUILD_RUN_ID"
```

The archived SDK contains signing/inspection tools, not `android.jar` or `d8`.
Use the exact new build's SDK for signing and APK review. A prior verified SDK
may only support reference inspection and local test fixtures.

After publisher success, save its run/artifact metadata in the same shape, and
save fresh public API responses as `{ "release": ..., "latest": ..., "tag": ... }`.
Download the two observed ZIPs as `verified-release.zip` and `public-channel.zip`
into a fresh publisher directory. Pass their actual names from Actions metadata.

```sh
python tools/release400/verification/verify_publisher_archives.py \
  --root "$PUBLISHER_WORK" --metadata "$PUBLISHER_WORK/ci-artifacts.json" \
  --public-metadata "$PUBLISHER_WORK/public-release-api.json" \
  --signed "$RELEASE_WORK/signed" --notes "$REVIEWED_NOTES" \
  --output "$PUBLISHER_WORK/archive-verification.json" \
  --publication-output "$PUBLISHER_WORK/publication-verification.json" \
  --source "$SOURCE_COMMIT" --tree "$SOURCE_TREE" \
  --publisher "$PUBLISHER_COMMIT" --run "$PUBLISHER_RUN_ID" \
  --verified-artifact-name "$VERIFIED_ARTIFACT_NAME" \
  --channel-artifact-name "$CHANNEL_ARTIFACT_NAME"
```

This checks all 14 public asset digests/sizes, 13 checksum entries, reviewed local
signed/notes bytes and the publisher's channel receipt. The signed directory must
also contain `independent-apk-verification.json`; receipt minSdk is compared with
that exact APK evidence, because update manifests do not carry minSdk. It does
not replace a separate anonymous updater/APK readback.

For public source inventory, download the observed source asset with
`verification/download_public_source.py --url URL --size SIZE --sha256 SHA
--output FILE --receipt RECEIPT`. Prepare `public-source-metadata.json` using
fresh release/asset/tag/branch API metadata and that anonymous download receipt;
the checker defines the required schema in `validate_metadata`. Then run:

```sh
python tools/release400/verification/check_public_source.py \
  --checkout "$FROZEN_SOURCE_CHECKOUT" --output-directory "$SOURCE_READBACK" \
  --source "$SOURCE_COMMIT" --tree "$SOURCE_TREE" --version 4.0.0 \
  --expected-release-id "$RELEASE_ID" --expected-asset-id "$SOURCE_ASSET_ID" \
  --expected-sha256 "$SOURCE_ASSET_SHA256"
python -m unittest discover -s tools/release400/verification -p test_check_public_source.py
```

The source checker performs no extraction or network access and compares every
tracked blob/path/mode. Run the actual public check while the release branch still
points to the frozen source, before later documentation closeout. Synthetic helper
tests, complete CI, actual APK checks, public publication and KX11 FIELD remain
separate evidence levels.
