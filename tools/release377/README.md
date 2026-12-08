# Release 3.7.7 preparation

The inactive templates build and verify only Natro 3.7.7 / 208021410 and
Navigator 30.3.0 Natro 3.7.7 / 739564654. Music 8 and Helper 71 remain unchanged.
No workflow in this directory runs on the runtime branch.

`inputs.json` pins the previous signed pair 3.7.6 separately from the Navigator
packaging baseline 3.5.8. The previous reviewed orchestration is publisher
`5180779e5ee6609b86254d9365cbd2b3fe476319` from release 3.7.6.

## Exact source and CI

1. Complete implementation, integration review, storage inventory and required
   gates. Prepare a separately reviewed source checkout descending from the
   existing public runtime, with production code, tests, release tooling and
   implementation documentation. Do not merge private diagnostic research history.
2. Commit and publish that exact approved runtime on `release/natro-3.7.7`.
   Use a separate clean orchestration checkout at the pinned previous publisher.
   Run `prepare_orchestration.py --checkout CHECKOUT --source SOURCE --tree TREE`.
   This copies inactive templates and creates the exact build request. It does
   not commit, push, trigger a build or publish a release.
3. After reviewing the resulting diff, create `ci/natro-3.7.7` and publish the
   orchestrator. The build verifies the release branch tip and tree, executes
   the complete Android and Python suites, checks settings/storage contracts,
   and produces two unsigned APKs. No skipped test is accepted as a full pass.
4. Download all three Actions archives and verify their declared SHA-256 digests
   before extraction. Preserve run, orchestrator, source and tree identities.
   Recount Android test XML independently; compare actual Python evidence.

Navigator packaging checks classes19, manifest and the existing reproducible
startup wrappers in classes4/classes8/classes15. Native bodies and all other
baseline entries are restored/compared, and the bridge must contain exact
`mod=3.7.7;format=3` identity. Comparing against installed 3.7.6 must show only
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

## Local signing

Use the stable private key outside the repository; no new key or debug-signing
fallback is permitted. The exact SDK tools are taken from the verified CI archive.

```sh
python tools/release377/sign_release.py \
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
python tools/release377/independent_apk_review.py \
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
python tools/release377/template/.github/scripts/test_release_summary_377.py
```

The second check uses synthetic evidence only to verify rejection behavior. It
cannot substitute for actual full CI, signed APK checks or physical installation.

The independently built Natro candidate is bound to the staged Navigator before
CI artifacts are uploaded. Signing and the summary reject an absent, different,
or falsely optional pair. The direct APK review also records every localized
application label and verifies the Natro embedded Git source revision.
