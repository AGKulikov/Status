#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
python3 prepare.py
: "${ANDROID_NDK_HOME:?NDK r27d}" "${ANDROID_JAR:?platforms/android-28/android.jar}" "${BUILD_TOOLS:?build-tools/36.0.0}"
export PATH="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin:$BUILD_TOOLS:$PATH"
export CARGO_TARGET_DIR="${CARGO_TARGET_DIR:-$PWD/build/rust}"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=aarch64-linux-android28-clang
export CC_aarch64_linux_android=aarch64-linux-android28-clang AR_aarch64_linux_android=llvm-ar
# Keep paths to the private build workspace out of Rust's embedded source locations.
export RUSTFLAGS="${RUSTFLAGS:-} --remap-path-prefix=$PWD=/src/renewal --remap-path-prefix=${CARGO_HOME:-$HOME/.cargo}=/cargo"
cargo build --release --target aarch64-linux-android --locked --manifest-path native/Cargo.toml
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp"/{assets,classes,package/lib/arm64-v8a} build
python3 credits.py "$tmp/assets/credits.txt"
cp "$CARGO_TARGET_DIR/aarch64-linux-android/release/librenewal.so" "$tmp/package/lib/arm64-v8a/"
aapt2 compile --dir res -o "$tmp/resources.zip"
aapt2 link -I "$ANDROID_JAR" --manifest AndroidManifest.xml -A "$tmp/assets" -o "$tmp/raw.apk" "$tmp/resources.zip"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$ANDROID_JAR:$BUILD_TOOLS/core-lambda-stubs.jar" -d "$tmp/classes" src/*.java
d8 --release --min-api 28 --lib "$ANDROID_JAR" --output "$tmp/package" $(find "$tmp/classes" -type f -name '*.class' | sort)
python3 - "$tmp" <<'PY'
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import sys
root=Path(sys.argv[1])
with ZipFile(root/'raw.apk','a',compression=ZIP_DEFLATED) as apk:
    for path in ('classes.dex','lib/arm64-v8a/librenewal.so'):
        apk.writestr(ZipInfo(path),(root/'package'/path).read_bytes(),compress_type=ZIP_DEFLATED)
PY
zipalign -f -p 4 "$tmp/raw.apk" build/renewal-aligned.apk
