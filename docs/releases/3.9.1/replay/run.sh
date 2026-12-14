#!/bin/bash
set -eu
t=$(cd "$(dirname "$0")" && pwd)
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/dezz/status/widget
javac -d "$out" "$src"/hud/ManeuverCardSpacing.java "$src"/instrument/Instrument{PanelLaunchCoordinator,WakeRecovery}.java "$src"/driver/DriverClimateIgnitionPolicy.java "$t"/{PanelReplay,CardReplay}.java
java -cp "$out" dezz.status.widget.instrument.PanelReplay
java -cp "$out" dezz.status.widget.hud.CardReplay
