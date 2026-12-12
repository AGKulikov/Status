#!/usr/bin/env bash
# Inputs are local copies of two reviewed Kotlin files per revision. No network or device.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
source_dir=$(cd "$1" && pwd)
lib=$(cd "$2" && pwd)
api=$(realpath "$3")
sandbox=$(realpath "$4")
cp="$lib/kotlin-stdlib-2.0.21.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar:$api:$sandbox"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
run_guard_tests() {
  local name=$1 end=$2 guard=$3 test=$4
  local output="$tmp/$name"
  mkdir -p "$output"
  local file="$source_dir/$name/CarMusicLinkDrop.kt"
  local tests="$source_dir/$name/CarMusicLinkGuardTest.kt"
  test "$(git hash-object --no-filters "$file")" = "$guard"
  test "$(git hash-object --no-filters "$tests")" = "$test"
  awk -v end="$end" 'NR <= end && (!/^import / || /^import android.bluetooth.BluetoothProfile$/)' "$file" > "$output/Guard.kt"
  local files=("$output/Guard.kt" "$tests")
  if [[ "$name" = hold ]]; then files+=("$here/Kx11PriorityTest.kt"); fi
  java -Xmx512m -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath "$cp" -d "$output/classes" "${files[@]}"
  echo "$name"
  java -cp "$output/classes:$cp" org.junit.runner.JUnitCore com.shilapi.xcertplay.hud.CarMusicLinkGuardTest
  if [[ "$name" = hold ]]; then
    echo "KX11 probes"
    java -cp "$output/classes:$cp" org.junit.runner.JUnitCore com.shilapi.xcertplay.hud.Kx11PriorityTest
  fi
}
run_guard_tests main 124 56402e2c90637ca61e59b49e45ebf481d8088032 9db02fb86f27fdf9e3e6f9e09e09e4b2183af9f1
run_guard_tests hold 232 0f4a4d1b374b372df7e276b4ff2ba16fce3930c2 3672451cb590b02e2a5a092ceb55842e247c7fd5
