#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export CARGO_TARGET_DIR="${CARGO_TARGET_DIR:-$PWD/target}"
cargo test --locked
cargo build --locked
mkdir -p build/smoke
javac -encoding UTF-8 --release 8 -d build/smoke tests/ApplePortal.java
java -Xcheck:jni -Djava.library.path="$CARGO_TARGET_DIR/debug" -cp build/smoke ru.natro.renewallab.ApplePortal
