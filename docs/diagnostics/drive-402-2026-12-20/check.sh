#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
src="$here/../../../app/src/main/java/dezz/status/widget"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -d "$out" \
    "$src"/instrument/{InstrumentPresentation,InstrumentPanelLaunchCoordinator,InstrumentWakeRecovery}.java \
    "$src"/driver/DriverClimateIgnitionPolicy.java "$here/Drive402.java"
java -ea -cp "$out" dezz.status.widget.instrument.Drive402
