# Release 3.6.9 preparation

Templates derive from verified release368 orchestration
`ec633dbc9b78e380c809a95e74b7c5ded2210aef`, adapted for Natro369/code208021402,
Navigator369/code739564646 and Music7/code24026528. They are not active workflows
on the runtime branch. Historical workflow fixtures and their pinned tree remain unchanged.
`inputs.json` pins the stable signer, packaging baseline and previous APKs separately.
No APK, external decoded source, private key or password belongs in this directory.

## Freeze and CI

1. Finish runtime/native reviews, storage inventory and defaults402 checks; commit
   and publish the exact runtime tree on `release/natro-3.6.9`.
2. Use a clean separate orchestration checkout at the pinned previous publisher.
   Run `prepare_orchestration.py --checkout CHECKOUT --source SOURCE_SHA --tree TREE_SHA`.
   It copies the templates and writes `docs/releases/3.6.9/build-input.json`, refusing
   a dirty or different runtime/source tree. It does not create a commit or push.
   Review the resulting diff, create `ci/natro-3.6.9`, commit and publish after root
   completes the release review. Workflow verifies the release branch tip/tree.
3. Full Android/Python tests, settings/backup checks and release-verifier regressions
   precede three unsigned APKs and native restoration and cold-start policy reversal gates. Counts come from actual
   XML/unittest evidence, never copied from prior releases.
4. Download offline-signing/signing-tools artifacts; compare each ZIP with its Actions
   artifact SHA256 before extraction. Preserve exact run/orchestrator metadata.

Navigator stage/sign/verify uses `navigation_startup_candidate.py --version 3.6.9`:
baseline358, previous368, classes19 and native classes4/classes8/classes15, plus
`navigator-native-startup-boundary.json`. The patcher verifies method restoration and
all unchanged APK entries. Do not apply the former two-entry boundary allowlist.

Music stage compiles classes7 and invokes `prepare_music_provenance.py` on pinned
Music4. `music_candidate.py stage` binds unsigned APK/bridge/native evidence to CI.
It requires the real bridge ABI gate and byte equality of the compiled bridge with
classes7 inside the prepared APK, rejecting a stale bridge from another build.
Only manifest/classes3/classes5/classes6/classes7 may differ; legacy classes.dex stays identical.
Music6 is the install-over reference; Music4 is the separately pinned packaging base.
Compared with Music6, only manifest/classes3/classes7 may differ; classes5/classes6 must be exact.
Music3 remains a historical review reference.

## Offline signing and handoff

Use a clean checkout of the exact published runtime, a fresh output directory,
and SDK tools extracted from the verified CI artifact:

```sh
python3 tools/release369/sign_release.py \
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

After independent review root prepares `docs/releases/3.6.9/` with reports, three update
manifests, three signature verification files, `verification-summary.json`,
`release-notes.md`, `navigator-release-notes.md`, `music-release-notes.md`, and three
`*-signing-handoff.json.gz` files (`signing-handoff.json.gz` for Natro).
`publish-input.json` pins sourceCommit/sourceTree/orchestratorCommit/runId/runNumber
and exact Actions artifactHashes. Private signing material is never transferred.

Publisher reconstructs all three APKs, repeats native/payload/identity checks and compares
draft assets byte-for-byte. Music7 uses existing separate channel `natro-music-v7`,
make_latest=false; its manifest/report/APK are read publicly before Natro becomes latest.
Natro369 contains three installable APKs/reports but excludes music-update.json: that
manifest's URL is bound to the Music tag. Final anonymous updater scan checks all three
winners, tags, downloaded APKs and signatures. Helper71/HUD Speed Bridge are unchanged.
FIELD/full restore remain separate gates.

## Local preparation validation

```sh
python3 tools/release369/template/.github/scripts/test_release_summary_369.py
python3 tools/release369/template/.github/scripts/test_public_readback_369.py
python3 tools/release369/test_music_candidate.py
```

These reject wrong provenance, previous APK, Music boundary, omitted Music, wrong
tag/source and download digest. They do not replace CI, native APK verification,
real publication readback or physical installation.
