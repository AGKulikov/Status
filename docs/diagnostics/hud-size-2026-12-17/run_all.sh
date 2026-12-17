#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
out="$1"
mkdir "$out"
profiles=(old_{100,95,90,85,80,75}_{100,95,90,85,80,75}
          {trial,full,edge}_{100_100,95_90,90_90,85_85}
          tall_{100_100,90_90,85_85} old_50_50 old_105_100
          {app,cursor,event,finish,others}_90_90 trim_{90_90,95_90})
python "$here/size_run.py" "$out/run" --jobs "${JOBS:-6}" --keys "${profiles[@]}"
python "$here/size_run.py" "$out/demo" --jobs 3 --keys old_100_100 old_90_90 old_85_85 --demo 1,4,101,136,146,184,117,301
python "$here/measure.py" "$out" "${REPO:-$here/../../..}/docs/diagnostics/map-simulation-2026-12-17"
python "$here/visual.py" "$out"
