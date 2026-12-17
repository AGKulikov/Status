# SPDX-License-Identifier: GPL-3.0-or-later
"""Audit common inputs and summarize the paired HUD comparisons."""

import json
from pathlib import Path
import sys
import pandas as pd

SIZES = (100, 95, 90, 85, 80, 75)
BASE = "old_100_100"
CHOICE = "old_90_90"
SMALL = "old_85_85"
SHOW = (BASE, CHOICE, SMALL)
ROOT = Path(__file__).resolve().parent


def load(directory):
    files = {p.stem: p for p in (directory / "run").glob("*.csv")}
    assert len(files) == 60, len(files)
    assert all(f"old_{a}_{b}" in files for a in SIZES for b in SIZES)
    out = {}
    for name, path in sorted(files.items()):
        d = pd.read_csv(path)
        assert d.policy.eq(name).all() and d.screen.eq("hud").all()
        assert (
            len(d) == 6936
            and d.route.nunique() == 1000
            and not d.duplicated(["route", "turn"]).any()
        )
        assert d.ticks.sum() == 382693 and d.target.sum() == 300961
        assert (d.visible <= d.target).all() and (d.hitTarget <= d.visible).all()
        assert (d.lit <= d.lights).all() and (d.laneShown <= d.lanes).all()
        d["clear"] = d.visible - d.hitTarget
        assert (
            (d.longest <= d.clear).all()
            and (d.stable <= d.clear).all()
            and (d.jointLit <= d.allFit).all()
            and (d.allFit <= d.clear).all()
        )
        out[name] = d
    stable = "route family turn begin end ticks target combo near litTarget lanes lights".split()
    for frame in out.values():
        pd.testing.assert_frame_equal(out[BASE][stable], frame[stable])
    return out


def summary(d, ref):
    x = d.sum(numeric_only=True)
    a, b = d.visible > 0, ref.visible > 0
    diff = d.clear - ref.clear
    assert x.target > 0
    return dict(
        key=d.policy.iloc[0],
        turns=len(d),
        ticks=x.ticks,
        target=x.target,
        visible=x.visible,
        clearTicks=x.clear,
        visiblePct=x.visible * 100 / x.target,
        clearPct=x.clear * 100 / x.target,
        seen=a.sum(),
        new=(a & ~b).sum(),
        lost=(~a & b).sum(),
        longer=(diff > 0).sum(),
        shorter=(diff < 0).sum(),
        secondsPerTurn=x.clear * 0.2 / len(d),
        deltaSeconds=diff.sum() * 0.2 / len(d),
        flips=x.flips,
        rapid=x.rapid,
        signs=x.signs,
        flipsPerMin=x.flips * 300 / x.signs if x.signs else None,
        gaps=x.gaps,
        gapTurns=d.gaps.gt(0).sum(),
        gapTicks=x.gapTicks,
        gapSeconds=x.gapTicks * 0.2,
        noPause=(a & (d.gaps == 0)).sum(),
        tailTicks=x["tail"],
        nearPct=x.nearClear * 100 / x.near if x.near else None,
        withLightPct=x.litClear * 100 / x.litTarget if x.litTarget else None,
        lightConflicts=x.lightConflict,
        lightConflictPct=x.lightConflict * 100 / x.lit if x.lit else None,
        lit=x.lit,
        lights=x.lights,
        lightMoves=x.lightMoves,
        lanes=x.lanes,
        laneShown=x.laneShown,
        laneBad=x.laneBad,
        hitTarget=x.hitTarget,
        compact=x.compact,
        late=x.late,
        guard=x.guard,
        covered=x.covered,
        blocked=x.blocked,
        stablePct=x.stable * 100 / x.target,
        stableTurns=(d.longest >= 10).sum(),
        longestMean=x.longest * 0.2 / len(d),
        allPct=x.allFit * 100 / x.target,
        jointLightPct=x.jointLit * 100 / x.litTarget if x.litTarget else None,
    )


def profiles(out):
    a = pd.DataFrame([summary(d, out[BASE]) for d in out.values()])
    return a.set_index("key")


def main():
    root = Path(sys.argv[1])
    out = load(root)
    totals = profiles(out)
    old = json.loads((Path(sys.argv[2]) / "stats.json").read_text())["stats"]["hud"]
    for k in ("old", "trial", "full"):
        a = totals.loc[k + "_100_100"]
        for name in "seen target visible flips rapid gaps gapTicks signs lit lights lightMoves blocked".split():
            assert old[k][name] == a[name], (k, name, old[k][name], a[name])
        assert abs(old[k]["clearPct"] - a.clearPct) < 0.0001
    totals.to_csv(root / "profiles.csv", float_format="%.4f")
    groups = []
    for k, d in out.items():
        if k not in (
            *SHOW,
            "old_95_95",
            "old_90_100",
            "old_100_90",
            "trial_90_90",
            "full_90_90",
            "old_75_75",
            "old_90_85",
        ):
            continue
        sets = [(name, x) for name, x in d.groupby("family", sort=False)]
        sets.extend(
            [
                ("С полосами внутри", d[d.combo == 1]),
                ("Без полос внутри", d[d.combo == 0]),
            ]
        )
        for group, part in sets:
            groups.append(dict(group=group, **summary(part, out[BASE].loc[part.index])))
    pd.DataFrame(groups).to_csv(root / "groups.csv", index=False, float_format="%.4f")
    print(len(totals), "configurations. All checks passed.")


if __name__ == "__main__":
    main()
