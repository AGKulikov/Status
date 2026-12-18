#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
python3 prepare.py
export CARGO_TARGET_DIR="${CARGO_TARGET_DIR:-$PWD/build/rust}"
cargo test --manifest-path native/Cargo.toml --locked
cargo build --manifest-path native/Cargo.toml --locked
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -d "$out" ../app/src/main/java/ru/natro/renewallab/{Batch,BatchInventory,BatchState,ApplePortal,Bridge,Bonjour,HostAd,Profiles,Inventory,Session,Trial,ProfilePolicy,ProfileDer,ProfileSignature,ProfileInbox,ProfileSource,AutoInbox,Cycle}.java test/*.java
for suite in BatchInventory BatchState ApplePortal Bonjour HostAd Profiles Inventory Session ProfilePolicy Trial ProfileInbox AutoInbox ProfileSource Bridge; do
  java -Xss8m -Xcheck:jni -Djava.library.path="$CARGO_TARGET_DIR/debug" -cp "$out" "ru.natro.renewallab.${suite}Test"
done
