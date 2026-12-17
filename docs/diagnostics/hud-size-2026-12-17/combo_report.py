# SPDX-License-Identifier: GPL-3.0-or-later
"""Paired changes from full-size maneuvers with a 70% live timer."""

from pathlib import Path
import sys

import pandas as pd

sys.dont_write_bytecode = True
from measure import BASE, summary  # noqa: E402
from timer_report import ratio  # noqa: E402

REFERENCE = "old_100_70"
TEST = "old_90_70"


def evaluate(root):
    controls = pd.read_csv(Path(__file__).with_name("timer70.csv"))
    controls = controls[
        (controls.model == "raster") & (controls.group == "all")
    ].set_index("key")
    ref = pd.read_csv(root / "run" / (REFERENCE + ".csv"))
    ref["clear"] = ref.visible - ref.hitTarget
    assert (root / "run" / (TEST + ".csv")).read_bytes() == (
        root / "extra" / (TEST + ".csv")
    ).read_bytes()
    fields = "route family turn ticks target begin end near combo litTarget two lights lanes".split()
    rows = []
    files = {p.stem: p for sub in ("run", "extra") for p in (root / sub).glob("*.csv")}
    assert len(files) == 7
    for k, path in sorted(files.items()):
        d = pd.read_csv(path)
        assert (
            len(d) == 6936
            and d.route.nunique() == 1000
            and d.ticks.sum() == 382693
            and d.target.sum() == 300961
        )
        assert d.policy.eq(k).all() and not d.duplicated(["route", "turn"]).any()
        pd.testing.assert_frame_equal(ref[fields], d[fields])
        percent = int(k.split("_")[1])
        for col in ["width", "height"]:
            assert d[col].eq((ref[col] * percent + 50) // 100).all()
        d["clear"] = d.visible - d.hitTarget
        assert (d.twoJoint <= d.twoClear).all() and (d.twoClear <= d.two).all()
        groups = [
            ("all", d),
            ("combined", d[d.combo == 1]),
            ("plain", d[d.combo == 0]),
            *d.groupby("family", sort=False),
        ]
        for group, g in groups:
            s = summary(g, ref.loc[g.index])
            x = g.sum(numeric_only=True)
            s.update(
                two=x.two,
                twoClear=x.twoClear,
                twoPct=ratio(x.twoClear, x.two),
                twoAllPct=ratio(x.twoJoint, x.two),
                onePct=ratio(x.litClear - x.twoClear, x.litTarget - x.two),
                noLightPct=ratio(x.clear - x.litClear, x.target - x.litTarget),
            )
            if group == "all" and k in (BASE, REFERENCE, "old_90_90"):
                for col in "seen clearPct visiblePct flips gaps gapTicks signs rapid stableTurns two twoClear jointLightPct lightMoves".split():
                    assert abs(s[col] - controls.loc[k, col]) < 0.00001, (k, col)
            rows.append(dict(group=group, **s))
    pd.DataFrame(rows).to_csv(root / "combo.csv", index=False, float_format="%.5f")


if __name__ == "__main__":
    evaluate(Path(sys.argv[1]))
