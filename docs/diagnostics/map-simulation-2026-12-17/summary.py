# SPDX-License-Identifier: GPL-3.0-or-later
"""Recompute every result from one or more complete simulation shards."""

import json
from pathlib import Path
import sys

import pandas as pd


def rate(a, b):
    return round(100 * float(a) / float(b), 4) if b else None


def stat(d):
    v = d[d.visible > 0]
    s = d.sum(numeric_only=True)

    def n(key):
        return int(s[key])

    return dict(
        turns=int((d.target > 0).sum()),
        seen=len(v),
        target=n("target"),
        visible=n("visible"),
        coverage=rate(s.visible, s.target),
        clearPct=rate(s.visible - s.hitTarget, s.target),
        flips=n("flips"),
        rapid=n("rapid"),
        legs=n("legs"),
        gaps=n("gaps"),
        gapTicks=n("gapTicks"),
        turnsGap=int((d.gaps > 0).sum()),
        lost1=int((d["tail"] >= 5).sum()),
        tailTicks=n("tail"),
        compact=n("compact"),
        covered=n("covered"),
        signs=n("signs"),
        routePct=rate(s.covered, s.signs),
        failMargin=n("margin"),
        blocked=n("blocked"),
        guardCoverage=rate(s.guardSeen, s.guard),
        guard=n("guard"),
        delay=int(v.delay.median()) if len(v) else None,
        delay90=int(v.delay.quantile(0.9, interpolation="higher")) if len(v) else None,
        firstMedian=float(v.firstMeters.median()) if len(v) else None,
        lightPct=rate(s.lit, s.lights),
        lit=n("lit"),
        lights=n("lights"),
        lightBadPct=rate(s.lightConflict, s.lit),
        lightBad=n("lightConflict"),
        lightMoves=n("lightMoves"),
        lightOut=n("lightOut"),
        lightFixed=n("lightFixed"),
        lightPair=n("lightPair"),
        lightNoSpace=n("deficit"),
        noSpacePct=rate(s.deficit, s.lit),
        laneBad=n("laneBad"),
        lanes=n("lanes"),
        uploadJobs=n("uploads"),
        late=n("late"),
    )


def compare(proj):
    indexed = proj.set_index(["route", "turn"])
    a = indexed[indexed.policy == "old"].sort_index()
    b = indexed[indexed.policy == "trial"].sort_index()
    assert a.index.equals(b.index) and (a.target == b.target).all()
    both = (a.visible > 0) & (b.visible > 0)
    delta = b.delay[both] - a.delay[both]
    visible = b.visible - a.visible
    routes = visible.groupby(level=0).sum()
    return dict(
        newOnly=int(((a.visible == 0) & (b.visible > 0)).sum()),
        oldOnly=int(((b.visible == 0) & (a.visible > 0)).sum()),
        both=int(both.sum()),
        neither=int(((a.visible == 0) & (b.visible == 0)).sum()),
        longer=int((visible > 0).sum()),
        shorter=int((visible < 0).sum()),
        earlier=int((delta < 0).sum()),
        later=int((delta > 0).sum()),
        same=int((delta == 0).sum()),
        medianA=int(a.delay[both].median()),
        medianB=int(b.delay[both].median()),
        commonFlipsA=int(a.flips[both].sum()),
        commonFlipsB=int(b.flips[both].sum()),
        commonGapsA=int(a.gaps[both].sum()),
        commonGapsB=int(b.gaps[both].sum()),
        routesGreater=int((routes > 0).sum()),
        routesLess=int((routes < 0).sum()),
        routesSame=int((routes == 0).sum()),
    )


def read(folder):
    def load(name):
        return pd.concat(
            [pd.read_csv(p) for p in sorted(folder.glob(name + "-*.csv"))],
            ignore_index=True,
        )

    hashes = load("hashes")
    data = load("turns")
    assert not data.isna().any().any()
    assert len(hashes) == 2000 and set(hashes.route) == set(range(1, 1001))
    assert hashes.groupby("route").track.nunique().eq(1).all()
    assert hashes.track.nunique() == 1000 and hashes.projection.nunique() == 2000
    assert set(data.policy) == {"old", "initial", "buffer", "lock", "trial", "full"}
    assert set(data.screen) == {"hud", "cluster"}
    assert not data.duplicated(["route", "turn", "screen", "policy"]).any()
    assert data.groupby(["route", "turn", "screen"]).policy.nunique().eq(6).all()
    assert data.groupby(["route", "turn"]).screen.nunique().eq(2).all()
    for col in ["ticks", "target", "guard", "lights", "lanes", "begin", "end"]:
        assert data.groupby(["route", "turn", "screen"])[col].nunique().eq(1).all()
    assert data.groupby(["route", "turn"]).ticks.nunique().eq(1).all()
    assert (
        data.groupby(["route", "screen", "policy"])
        .ticks.sum()
        .unstack("policy")
        .eq(hashes.set_index(["route", "screen"]).frames, axis=0)
        .all()
        .all()
    )
    assert (data.visible <= data.target).all() and (data.lit <= data.lights).all()
    assert (data.lanes == data.laneShown).all()
    assert (data.visible > 0).equals(data.delay >= 0) and (data.late == 0).all()
    return data.sort_values(["route", "turn", "screen", "policy"]), hashes.sort_values(
        ["route", "screen"]
    )


def summarize(folder):
    data, hashes = read(folder)
    frames = int(hashes[hashes.screen == "hud"].frames.sum())
    total = dict(count=1000, turns=len(data) // 12, frames=frames, stats={}, paired={})
    groups = []
    for screen, proj in data.groupby("screen"):
        total["stats"][screen] = {
            name: stat(group) for name, group in proj.groupby("policy")
        }
        total["paired"][screen] = compare(proj)
        for (family, name), group in proj.groupby(["family", "policy"]):
            groups.append(
                dict(screen=screen, family=family, policy=name, **stat(group))
            )
    (folder / "stats.json").write_text(
        json.dumps(total, ensure_ascii=False, indent=2) + "\n"
    )
    pd.DataFrame(groups).to_csv(folder / "families.csv", index=False)
    data.to_csv(folder / "all.csv", index=False)
    hashes.to_csv(folder / "tracks.csv", index=False)
    print(f"Verified {total['turns']} maneuvers and {frames} steps per screen")
    print(total["paired"])
    return total


if __name__ == "__main__":
    summarize(Path(sys.argv[1]))
