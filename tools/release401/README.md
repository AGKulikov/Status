# Natro 4.0.1 paired release

The [build template](template/.github/workflows/build-natro-4.0.1.yml) only builds and tests.
It has no publication step. Helper 76 and Music 8 remain unchanged.

1. Freeze the reviewed runtime at `release/natro-4.0.1`. Read back the exact Git commit
   and tree. In the separate `ci/natro-4.0.1` branch based on the orchestration SHA
   in [inputs.json](inputs.json), place the template at `.github/workflows/build-natro-4.0.1.yml`
   and write `docs/releases/4.0.1/build-input.json` with `sourceCommit` and `sourceTree`.
   Only that build branch and those paths trigger the job.
2. CI uses the signed public Navigator 3.9.9 for the staging API check. The immutable
   3.5.8 packaging baseline drives the actual patch. Offline signing and verification
   separately require both signed 4.0.0 predecessors. The public runner never receives
   a private key or the previous private APKs.
3. Verify the four archive hashes, sizes and run identities before extraction.
   The shared checks in `../release400/verification/` support `--version 4.0.1`.
   Pass `--version-code 208021434 --migration-case restores400AndOlderDefaultsOn401WithoutMutatingRejectedSnapshots`
   to `recount_ci_tests.py`. Keep the two 4.0.0 APKs and verified 3.5.8 reference in
   a single private references directory. Set `ANDROID_HOME` to the extracted signing
   tools with the pinned DEX verification JARs.
4. Use the same parameters as the [4.0.0 offline signing commands](../release400/README.md#local-signing)
   with `tools/release401/sign_release.py` and `tools/release401/independent_apk_review.py`.
   Confirm that the permission set matches 4.0.0 and that the service permission
   still requires a matching signature. The new evidence also checks both HOME
   policy implementations, the two IPC keys and ten settings categories in DEX.
   These checks leave physical acceptance on the KX11 open.

## Stable publication

[Publisher run 50371741518](https://github.com/AGKulikov/Status/actions/runs/50371741518) used commit `75ef235b2b40cbeab88d8e71605bd99aef474d9f` on `ci/natro-4.0.1`. The [publisher](template/.github/workflows/publish-natro-4.0.1.yml) runs only on changes to the publication input on that branch. It verifies the approved signed files against the build archives, checks the 3.9.9 upgrade path and reads every draft asset back before publishing. On an interrupted upload, the publisher reuses the verified files in the same draft. The final check downloads both APKs anonymously through the updater endpoints.

[Release evidence](../../docs/releases/4.0.1/CHANNEL_RU.md) covers the publisher archives, endpoint checks and source tree comparison. Physical KX11 acceptance remains open.
