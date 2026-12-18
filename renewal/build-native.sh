#!/usr/bin/env bash
# Build the two ARM64 libraries and their combined notices as one unit.
set -euo pipefail
cd "$(dirname "$0")"
export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:?Set ANDROID_NDK_HOME to r27d}}"
export PATH="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=aarch64-linux-android28-clang
export CC_aarch64_linux_android=aarch64-linux-android28-clang AR_aarch64_linux_android=llvm-ar
export CXX_aarch64_linux_android=aarch64-linux-android28-clang++
export CARGO_TARGET_DIR="${CARGO_TARGET_DIR:-$PWD/build/rust}"
export RUSTFLAGS="--remap-path-prefix=$PWD=/src/renewal --remap-path-prefix=${CARGO_HOME:-$HOME/.cargo}=/cargo"
command -v "$CC_aarch64_linux_android" >/dev/null
python3 -B prepare.py
archive=()
if [[ -n "${NATRO_PORTAL_ARCHIVE:-}" ]]; then archive=(--archive "$NATRO_PORTAL_ARCHIVE"); fi
python3 -B portal/prepare.py "${archive[@]}"
for module in native portal; do
  cargo build --manifest-path "$module/Cargo.toml" --locked --release --target aarch64-linux-android
done
stage=$(mktemp -d "$PWD/build/packaged.XXXXXX")
trap 'rm -rf "$stage"' EXIT
mkdir -p "$stage/jniLibs/arm64-v8a"
for lib in renewal natroportal; do
  cp "$CARGO_TARGET_DIR/aarch64-linux-android/release/lib$lib.so" "$stage/jniLibs/arm64-v8a/"
done
python3 -B credits.py --portal "$stage/assets/renewal/credits.txt"
rm -rf build/packaged
mv "$stage" build/packaged
