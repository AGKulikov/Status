#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Run in AGKulikov/Status with full history, JDK 21 and git.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=$(git -C "$here" rev-parse --show-toplevel)
base=app/src/main/java/dezz/status/widget
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
while read -r version sha; do
  dst="$out/$version"
  mkdir -p "$dst/classes"
  files=(driver/DriverClimateIgnitionPolicy instrument/InstrumentWakeRecovery instrument/InstrumentPanelLaunchCoordinator)
  if (( version >= 393 )); then files+=(instrument/InstrumentPresentation); fi
  for path in "${files[@]}"; do
    git -C "$root" show "$sha:$base/$path.java" >"$dst/${path##*/}.java"
  done
  java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$dst/classes" "$dst"/*.java "$here/History.java"
  java -ea -cp "$dst/classes" dezz.status.widget.instrument.History "$version"
done <<'RELEASES'
391 6a768da31ab77921e17f7a134fe71e82c0cc384c
392 61bda99abbdf97018c879320f6a42af446e18043
393 4c0b64fcbea80a63d689fb9dcce760799cfd3f0b
394 c3abeea0b550661c1901a800c49f86b38757e4fe
395 b72697c05e585736520bfa7ff63ae25239181c50
397 f10cfd8cfb0c1aac118ba7e0c70755934b6f9ac3
398 8296b2f110f96398d25bbf342671bc06128bee15
399 48bc6c1b0766b82ec2be46a3a050b6bb6fa206de
401 0b7e87670572afd575a157365007deb04445f35d
402 a8447e2424bbef11c3071bfe1223941a34bea55f
RELEASES
