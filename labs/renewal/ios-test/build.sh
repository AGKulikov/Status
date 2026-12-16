#!/usr/bin/env bash
# Usage: bash build.sh llvm /absolute/path/to/output
#        bash build.sh xcode /absolute/path/to/output
set -euo pipefail
export LC_ALL=C PYTHONDONTWRITEBYTECODE=1
mode=${1:-llvm}
mkdir -p "${2:?Specify a separate output directory}"
dest=$(cd "$2" && pwd)
cd "$(dirname "$0")"
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
binary="$scratch/NatroInstallTest"
flags=(-target arm64-apple-ios15.0 -fobjc-arc -Wall -Werror -Os)
case "$mode" in
    llvm)
        : "${LLVM_BIN:?Set LLVM_BIN to the directory containing clang and ld64.lld}"
        "$LLVM_BIN/clang" "${flags[@]}" -DNATRO_LLVM -nostdinc -c App.m -o "$scratch/App.o"
        python3 link.py "$scratch"
        "$LLVM_BIN/ld64.lld" -arch arm64 -platform_version ios 15.0 15.0 \
            -headerpad 0x400 -no_adhoc_codesign -dead_strip -fixup_chains \
            -o "$binary" "$scratch/App.o" "$scratch"/*.tbd
        ;;
    xcode)
        # Real headers, availability checks and link-time validation against the iPhone SDK.
        xcrun --sdk iphoneos clang "${flags[@]}" -DNATRO_XCODE \
            -isysroot "$(xcrun --sdk iphoneos --show-sdk-path)" \
            -framework UIKit -framework Foundation -framework QuartzCore \
            -Wl,-headerpad,0x400,-no_adhoc_codesign App.m -o "$binary"
        ;;
    *) echo "Expected llvm or xcode" >&2; exit 2 ;;
esac
python3 package.py --binary "$binary" --ipa "$dest/Natro-Test-1.1.ipa"
