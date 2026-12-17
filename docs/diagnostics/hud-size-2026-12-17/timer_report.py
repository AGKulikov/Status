# SPDX-License-Identifier: GPL-3.0-or-later
"""Paired comparison for the live traffic light only. Run after both sets are complete."""

import sys
from pathlib import Path

import pandas as pd

sys.dont_write_bytecode = True
from measure import BASE, summary  # noqa: E402


def ratio(num, den):
    return 100 * num / den if den else None


def main(root):
    rows = []
    previous = pd.read_csv(Path(__file__).with_name("profiles.csv"), index_col="key")
    controls = {}
    for version in ("run", "raster"):
        tables = {}
        for p in sorted((root / version).glob("*.csv")):
            d = pd.read_csv(p)
            d["clear"] = d.visible - d.hitTarget
            assert (
                len(d) == 6936
                and d.route.nunique() == 1000
                and d.ticks.sum() == 382693
                and d.target.sum() == 300961
            )
            assert (
                not d.duplicated(["route", "turn"]).any() and d.policy.eq(p.stem).all()
            )
            if version == "raster":
                assert (
                    (d.two <= d.litTarget).all()
                    and (d.twoJoint <= d.twoClear).all()
                    and (d.twoClear <= d.two).all()
                )
            tables[p.stem] = d
        ref = tables[BASE]
        if version == "run":
            controls = ref
        else:
            pd.testing.assert_frame_equal(controls, ref[controls.columns])
        for key, d in tables.items():
            fields = "route family turn begin end ticks target lights lanes litTarget combo near".split()
            if key.startswith(("old_100_", "edge_100_")):
                fields += ["width", "height"]
            if version == "raster":
                fields += ["two"]
            pd.testing.assert_frame_equal(ref[fields], d[fields])
            for label, block in [
                ("all", d),
                ("doubleScenario", d[d.family == "Два светофора"]),
            ]:
                s = summary(block, ref.loc[block.index])
                if version == "run" and key in previous.index and label == "all":
                    for field, val in previous.loc[key].items():
                        assert abs(s[field] - val) < 0.00006, (key, field)
                x = block.sum(numeric_only=True)
                s.update(
                    withLightTicks=x.litTarget,
                    withLightClear=x.litClear,
                    withoutLightClear=x.clear - x.litClear,
                    lightOut=x.lightOut,
                    lightFixed=x.lightFixed,
                    lightPair=x.lightPair,
                )
                if version == "raster":
                    s.update(
                        two=x.two,
                        twoClear=x.twoClear,
                        twoPct=ratio(x.twoClear, x.two),
                        twoAllPct=ratio(x.twoJoint, x.two),
                        onePct=ratio(x.litClear - x.twoClear, x.litTarget - x.two),
                    )
                rows.append(dict(model=version, group=label, **s))
    assert len(rows) == 28
    pd.DataFrame(rows).to_csv(root / "timer70.csv", index=False, float_format="%.5f")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
