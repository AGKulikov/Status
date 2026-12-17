# SPDX-License-Identifier: GPL-3.0-or-later
"""Check the paired controls against both frozen movement and independent lane summaries."""

import csv
import json
import sys
from pathlib import Path

here = Path(__file__).resolve().parent
prior = here.parent / "hud-placement-2026-12-17"
control = json.loads((prior / "results.json").read_text())["hud"]["after"]
lanes = json.loads((prior / "lanes-results.json").read_text())["after"]
with Path(sys.argv[1] if len(sys.argv) > 1 else here / "results.csv").open() as f:
    rows = list(csv.DictReader(f))
data = {
    row["policy"]: {k: int(v) for k, v in row.items() if k != "policy"} for row in rows
}
assert len(data) == len(rows) == 38
base = data["never_0"]
for key, field in [
    ("turnPairs", "pairs"),
    ("turnTicks", "target"),
    ("clear", "clearTicks"),
    ("visible", "visible"),
    ("allFit", "allFit"),
    ("seen", "seen"),
    ("cleanOnce", "clean"),
    ("gaps", "gaps"),
    ("signMoves", "directSide"),
    ("big", "px80"),
    ("longTransitions", "reversal"),
    ("lampMoves", "lightMoves"),
]:
    assert base[key] == control[field], (key, base[key], control[field])
assert base["missingTimer"] == control["lights"] - control["lit"]
assert base["laneMoves"] == lanes["legs"] and base["laneBig"] == lanes["px80"]
assert (
    base["rawInputs"],
    base["pairTurns"],
    base["usablePairs"],
    base["justLiteral"],
) == (33904, 831, 33487, 4227)
for name, d in data.items():
    for key in [
        "turnTicks",
        "rawInputs",
        "usablePairs",
        "inputsWithLamp",
        "pairTurns",
        "missingTimer",
        "requested",
        "justLiteral",
    ]:
        assert base[key] == d[key], (key, name)
    assert d["clear"] >= base["clear"] and d["allFit"] >= base["allFit"]
    assert d["ownClean"] == d["pairedTicks"] <= d["usablePairs"]
    assert d["hostLightHits"] + d["literalJoined"] == d["justLiteral"]
    assert d["joinsInTarget"] == d["soloTicks"] + d["combinedTicks"]
    assert d["ownClean"] - base["ownClean"] <= d["joinsInTarget"]
    assert d["joinedRequest"] <= d["requested"]
    if name.startswith(("one_", "solo_")):
        assert d["joinedAtTwo"] == 0
    if name.startswith(("once_", "pinOnce_", "quiet_", "solo_")):
        assert d["joinTurns"] == d["joinStarts"]
    if name.startswith(("tab_", "pin", "quiet_", "solo_")):
        assert (
            d["signMoves"] == base["signMoves"] and d["laneMoves"] == base["laneMoves"]
        )
print("Matched the frozen HUD 90/70 replay. All", len(data), "policies passed.")
print(
    "mode                pair  clean-turn  all-fit   sign moves   gaps   fast returns"
)
for k in [
    "never_0",
    "literal_22",
    "instant_22",
    "hold_22",
    "hold_0",
    "tab_22",
    "pin_0",
    "once_0",
    "one_0",
    "pinOnce_0",
    "quiet_0",
    "solo_0",
]:
    r = data[k]
    print(
        f"{k:16s} {100 * r['ownClean'] / r['rawInputs']:6.2f}% {100 * r['clear'] / r['turnTicks']:8.3f}% {100 * r['allFit'] / r['turnTicks']:7.3f}% {r['signMoves']:9} {r['gaps']:8} {r['longTransitions']:9}"
    )
