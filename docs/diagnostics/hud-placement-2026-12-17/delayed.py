# SPDX-License-Identifier: GPL-3.0-or-later
"""Sensitivity check. Reserve both signal positions at the turn/lane decision.
Run with the same parameters as compare.py, one output folder per revision.
Only the temporary Baseline fixture changes. The production sources are untouched.
"""

import json
import os
import sys
from pathlib import Path
from unittest.mock import patch

sys.dont_write_bytecode = True
repo = Path(os.environ.get("REPO", Path(__file__).resolve().parents[3])).resolve()
sys.path.insert(0, str(repo / "docs/diagnostics/hud-placement-2026-12-17"))
import compare  # noqa: E402
from summarize import HUD, load, summary  # noqa: E402

original = compare.inputs


def delayed(tmp, hud, frozen):
    original(tmp, hud, frozen)
    if not hud:
        return
    fixture = tmp / "Baseline.java"
    src = fixture.read_text()
    commit = """            if (s.pending != null && f.tick() >= s.due) {
                s.displayed = s.pending;
                s.pending = null;
            }
"""
    layout = "        layoutSignals(f, visible);"
    if src.count(commit) != 1 or src.count(layout) != 1:
        raise ValueError("Baseline signal order changed")
    # Before primary.show and layoutLane, startSignals now retains BOTH footprints
    # even at the due tick. As in the normal pass, release obsolete reservations
    # before ranking the new signals. The image due tick itself does not move.
    deferred = (
        """        c.clearOwner(SIGNAL);
        for (Light l : f.lights()) {
            Signal s = lights.get(l.id());
"""
        + commit
        + """            retain(l, s);
        }
"""
    )
    fixture.write_text(src.replace(commit, "").replace(layout, deferred + layout))


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "--summary":
        root = Path(sys.argv[2])
        totals = {}
        for rev in ("before", "after"):
            reference = root / ("stats-" + rev)
            variant = root / ("delay-" + rev)
            for name in compare.production:
                file = Path("frozen") / (name + ".java")
                if (reference / file).read_bytes() != (variant / file).read_bytes():
                    raise ValueError(f"Production source differs: {rev} {name}")
            regular = load(reference, HUD)
            changed = load(variant, HUD)
            assert regular.keys() == changed.keys()
            routes = {
                route for route, turn in regular if regular[(route, turn)]["lights"]
            }
            for k in regular:
                if k[0] not in routes:
                    assert regular[k] == changed[k], k
                for field in (
                    "target",
                    "width",
                    "height",
                    "lights",
                    "lanes",
                    "two",
                    "ticks",
                ):
                    assert regular[k][field] == changed[k][field], (k, field)
            totals[rev] = {
                "original": summary(regular),
                "delayed": summary(changed),
                "noSignalRoutes": 1000 - len(routes),
                "changedTurns": sum(regular[k] != changed[k] for k in regular),
            }
        print(json.dumps(totals, indent=2))
    else:
        if "--screen" not in sys.argv:
            sys.argv.extend(["--screen", "hud"])
        with patch.object(compare, "inputs", delayed):
            compare.main()
