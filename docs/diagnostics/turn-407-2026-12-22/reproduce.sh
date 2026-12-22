#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Из репозитория с обеими ревизиями, JDK 21, Python 3.11+, Bash и Git.
# bash reproduce.sh 92b8c424e764b1cad246289e5669825f3a3d851e 7e426fb3807c62cae494d586f8fa0a85f7a03520 ../hud95-run
# Дополнительная проверка HUD 95/60. Основная серия 75/75 остаётся без изменений.
set -euo pipefail
probe="$(cd "$(dirname "$0")" && pwd)/probe388.py"
old=$(git rev-parse --verify "${1:?before}^{commit}")
new=$(git rev-parse --verify "${2:?after}^{commit}")
mkdir "${3:?new output directory}"
out=$(cd "$3" && pwd)
cd "$(git rev-parse --show-toplevel)"
export TMPDIR="$out" PYTHONDONTWRITEBYTECODE=1
dir=docs/diagnostics
for side in before after; do
    rev=$old
    if [[ $side == after ]]; then rev=$new; fi
    export REPO="$out/$side/src"
    mkdir -p "$REPO"
    echo "$side $rev" >> "$out/commits.txt"
    git archive "$rev" navigator-mod/src/main/java/ru/natro/navigation/{ReflectMethods,PrimaryTurnPlacemark,FactoryTurnArtwork,TurnBalloonLayout,MapOverlayPlacementCoordinator,BalloonTextureBounds}.java | tar -x -C "$REPO"
    git archive "$new" tools/tests/test_{primary_turn_placemark,turn_perspective}.py \
        "$dir"/map-simulation-2026-12-17/{run.py,Baseline.java,Frame.java,Main.java,Trial.java,World.java} \
        "$dir"/hud-size-2026-12-17/{SizeTest.java,timer70.py,size_run.py} \
        "$dir"/hud-placement-2026-12-17/{Movement.java,compare.py} \
        "$dir"/hud-joint-2026-12-18/{Joint.java,bench.py,paired.py} | tar -x -C "$REPO"
    bench="$REPO/$dir/hud-joint-2026-12-18"
    sed 's/SizeTest.turn = SizeTest.light = hud ? 75 : 100;/SizeTest.turn = hud ? 95 : 100; SizeTest.light = hud ? 60 : 100;/' "$bench/Joint.java" > "$bench/scaled"
    grep -q 'SizeTest.light = hud ? 60 : 100' "$bench/scaled"
    mv "$bench/scaled" "$bench/Joint.java"
    python3 "$bench/bench.py" "$out/$side" --routes 1000 --mode pending --screen hud
done
python3 "$bench/paired.py" "$out/before" "$out/after" --mode pending --screen hud > "$out/results.json"
PYTHONPATH="$REPO/tools/tests" python3 "$probe" "$out" | tee "$out/grid-summary.txt"
