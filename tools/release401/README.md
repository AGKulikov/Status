# Natro 4.0.1 paired candidate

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
