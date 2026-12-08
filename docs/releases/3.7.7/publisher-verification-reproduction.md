# Publisher 3.7.7 archive verification

Final outcome: PASS. Run 48013766613, attempt 1, publisher 6b4aab5486dab0f6eba5677c1f86f08a78891fcf. Release 473392342, natro-v3.7.7; published 2026-12-08T07:51:15Z (10:51:15 Moscow).

`verify_publisher_archives.py` imports the adjacent `verify_ci_archives.py`. Preserve both helpers and the two API JSON snapshots. The archive verifier refuses existing extraction directories; reproduce in a fresh output directory containing the original verified-release.zip and public-channel.zip. Supply the reviewed signed directory (including independent-apk-verification.json) and publication notes directory.

```sh
python verify_publisher_archives.py \
  --root "$FRESH_OUTPUT" \
  --metadata publisher-ci-artifacts.json --public-metadata public-release-api.json \
  --signed "$SIGNED_DIR" --notes "$NOTES_DIR" \
  --output "$FRESH_OUTPUT/archive-verification.json" \
  --publication-output "$FRESH_OUTPUT/publication-verification.json" \
  --source 7adf411583b4d0a9244364d88d84e0ac46ca33f3 \
  --tree 624969380da021be16a335a50dde03d86cc8850f \
  --publisher 6b4aab5486dab0f6eba5677c1f86f08a78891fcf \
  --run 48013766613 --attempt 1 --version 3.7.7 \
  --verified-artifact-name Natro-3.7.7-verified-stable-release \
  --channel-artifact-name Natro-3.7.7-public-channel-verification
```

Both archive digests/sizes are checked before either archive is extracted. All14 release files match API digests/sizes;12 additionally match reviewed local signed output/notes. SHA256SUMS covers the other13 files. Tag targets exact source. Public channel receipt matches manifests and direct APK evidence, including minSdk28/26. The receipt is publisher evidence; separate anonymous downloads/source inventory are performed by root. Physical KX11 remains pending.

Review history: independent static review requested explicit source/tree checks in all3 release JSON documents, which were added before execution. The first actual run completed safe archive verification but stopped on a helper schema error (`minSdk` was incorrectly sought in update manifest). Final helper uses exact direct APK evidence for minSdk and keeps manifest comparisons for manifest fields. Fresh extraction and full verification then passed. Prior attempt remains scratch-only under review-attempt1; no artifact mismatch or runtime changes were found. Final helper static review also PASS; no APK tests were rerun.
