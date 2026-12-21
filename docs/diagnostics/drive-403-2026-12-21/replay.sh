#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Use unmodified code from the trees used to build the Android packages.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
cd "$here/../../.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
p=app/src/main/java
base=$p/dezz/status/widget
for v in 4.0.3 4.0.4; do
  case "$v" in
    4.0.3) tree=2c8367fc412de0845a5ddbebf79d99a65c420597 ;;
    4.0.4) tree=cb5e48ec0aafaff66f5792959ac573c428228896 ;;
  esac
  dir=$out/$v
  mkdir -p "$dir/classes"
  echo "$v $tree"
  git archive "$tree" -- "$base/phone/transport/v2" \
    "$base"/instrument/{InstrumentWakeRecovery,InstrumentPresentation,InstrumentPanelLaunchCoordinator,InstrumentColdWindowQuery,InstrumentOwnerQuery,InstrumentDisplayOwner,InstrumentPanelCloseCoordinator}.java \
    "$base/driver/DriverClimateIgnitionPolicy.java" "$base/adb/AdbShellResult.java" | tar -xf - -C "$dir"
  java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$dir/classes" \
    -sourcepath "$dir/$p" "$here/AncsReplay21.java" "$here/Cluster21.java"
  java -ea -cp "$dir/classes" dezz.status.widget.phone.transport.v2.AncsReplay21
  java -ea -cp "$dir/classes" dezz.status.widget.instrument.Cluster21
done
