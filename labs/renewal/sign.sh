#!/usr/bin/env bash
# Keep signing material outside the working tree and out of CI logs.
set -euo pipefail
cd "$(dirname "$0")"
: "${BUILD_TOOLS:?build-tools}" "${NATRO_STORE:?private key path}" "${NATRO_PASS_FILE:?password file}"
apk=build/Natro-Renewal-Lab-0.1.0-signed.apk
"$BUILD_TOOLS/apksigner" sign --ks "$NATRO_STORE" --ks-key-alias status-widget-ha \
  --ks-pass "file:$NATRO_PASS_FILE" --key-pass "file:$NATRO_PASS_FILE" \
  --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true \
  --v4-signing-enabled false --out "$apk" build/renewal-aligned.apk
bash verify.sh "$apk"
