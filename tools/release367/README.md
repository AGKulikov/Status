# Release 3.6.7 preparation

Templates derive from successful build366 orchestration
`3bcf364cfcf660422f6852c5adf6bf6f37a65b29`, adapted for Natro367/code208021400,
Navigator367/code739564644 and Music5/code24026526. They are not active workflows
on the runtime branch. Historical workflow fixtures and their pinned tree remain unchanged.
`inputs.json` pins the stable signer, packaging baseline and previous APKs separately.
No APK, external decoded source, private key or password belongs in this directory.

## Freeze and CI

1. Finish runtime/native reviews, storage inventory and defaults400 checks; commit
   and publish the exact runtime tree on `release/natro-3.6.7`.
2. In a separate orchestration checkout, copy `template/.github/` to `.github/`.
   Write `docs/releases/3.6.7/build-input.json` with full `sourceCommit`/`sourceTree`.
   Publish to `ci/natro-3.6.7` only after root authorizes CI. Workflow verifies the
   release branch tip/tree before checkout.
3. Full Android/Python tests, settings/backup checks and release-verifier regressions
   precede three unsigned APKs and native restoration gates. Counts come from actual
   XML/unittest evidence, never from366.
4. Download offline-signing/signing-tools artifacts; compare each ZIP with its Actions
   artifact SHA256 before extraction. Preserve exact run/orchestrator metadata.

Navigator stage/sign/verify uses `navigation_startup_candidate.py --version 3.6.7`:
baseline358, previous366, classes19 and native classes4/classes8/classes15, plus
`navigator-native-startup-boundary.json`. The patcher verifies method restoration and
all unchanged APK entries. Do not apply the former two-entry boundary allowlist.

Music stage compiles classes7 and invokes `prepare_music_decision.py` on pinned
Music4. `music_candidate.py stage` binds unsigned APK/bridge/native evidence to CI.
It requires the real bridge ABI gate and byte equality of the compiled bridge with
classes7 inside the prepared APK, rejecting a stale bridge from another build.
Only manifest/classes5/classes6/classes7 may differ; legacy classes.dex stays identical.
Music3 is a historical review reference, not the Music5 install-over/packaging base.

## Offline signing and handoff

Use a clean checkout of the exact published runtime, a fresh output directory,
and SDK tools extracted from the verified CI artifact:

```sh
python3 tools/release367/sign_release.py \
  --candidate "$CANDIDATE_DIR" --sdk "$CI_SIGNING_TOOLS" \
  --references "$REFERENCES_DIR" \
  --keystore "$PRIVATE_KEYSTORE_FILE" --password-file "$PRIVATE_PASSWORD_FILE" \
  --output "$RELEASE_DIR" --source "$SOURCE_COMMIT" --tree "$SOURCE_TREE" \
  --orchestrator "$BUILD_ORCHESTRATOR" --run "$BUILD_RUN_ID"
```

The script checks source/tree and previous APK pins, calls production signers,
creates actual manifests and three signature-only handoffs with deterministic gzip,
reconstructs each temporary APK and requires exact signed SHA equality. Music verification
independently reproduces native patches and compares CI/reproduced/signed payloads,
then verifies signer/API28/install-over/manifest. Summary requires all three reports
and actual CI evidence. Existing release notes are not generated or overwritten.

## Publication inputs

After independent review root prepares `docs/releases/3.6.7/` with reports, three update
manifests, three signature verification files, `verification-summary.json`,
`release-notes.md`, `navigator-release-notes.md`, `music-release-notes.md`, and three
`*-signing-handoff.json.gz` files (`signing-handoff.json.gz` for Natro).
`publish-input.json` pins sourceCommit/sourceTree/orchestratorCommit/runId/runNumber
and exact Actions artifactHashes. Private signing material is never transferred.

Publisher reconstructs all three APKs, repeats native/payload/identity checks and compares
draft assets byte-for-byte. Music5 uses existing separate channel `natro-music-v5`,
make_latest=false; its manifest/report/APK are read publicly before Natro becomes latest.
Natro367 contains three installable APKs/reports but excludes music-update.json: that
manifest's URL is bound to the Music tag. Final anonymous updater scan checks all three
winners, tags, downloaded APKs and signatures. Helper71/HUD Speed Bridge are unchanged.
FIELD/full restore remain separate gates.

## Local preparation validation

```sh
python3 tools/release367/template/.github/scripts/test_release_summary_367.py
python3 tools/release367/template/.github/scripts/test_public_readback_367.py
python3 tools/release367/test_music_candidate.py
```

These reject wrong provenance, previous APK, Music boundary, omitted Music, wrong
tag/source and download digest. They do not replace CI, native APK verification,
real publication readback or physical installation.
