# SPDX-License-Identifier: GPL-3.0-or-later
"""Validate full-run counts, aggregate paired frames and compare each route/turn."""

import argparse
from collections import Counter
import csv
import hashlib
import json
from pathlib import Path

HUD = "old_90_70"
PANEL = "old_100_100"
BASE = "533cbb0bd55f1dfd07192872a12d5f9d72778ecb016d97e10af738aa8f2e4324"


def data(file):
    with file.open(encoding="utf-8", newline="") as source:
        return list(csv.DictReader(source))


def load(folder, name):
    rows = data(folder / (name + ".csv"))
    motion = data(folder / (name + ".movement.csv"))
    result = {}
    for turn, move in zip(rows, motion, strict=True):
        key = (turn["route"], turn["turn"])
        assert all(turn[k] == move[k] for k in ("route", "screen", "turn"))
        assert key not in result
        v = {
            k: int(z)
            for k, z in {**turn, **move}.items()
            if k not in ("policy", "family", "screen", "maxShift")
        }
        assert v["visible"] - v["hitTarget"] == v["clearTicks"]
        assert v["flips"] == v["directSide"] + v["gapSide"]
        assert v["pairs"] + v["gapPairs"] == max(0, v["signs"] - 1)
        assert 0 <= v["px80"] <= v["px40"] <= v["pairs"]
        v["seen"] = int(v["visible"] > 0)
        v["clean"] = int(v["clearTicks"] > 0)
        v["jump"] = int(v["px40"] > 0)
        v["paused"] = int(v["gaps"] > 0)
        v["delayMs"] = max(0, v["delay"])
        result[key] = v
    assert len(result) == 6936 and len({int(k[0]) for k in result}) == 1000
    return result


def summary(rows):
    keys = """ticks target visible signs seen clean jump paused clearTicks delayMs
        flips rapid legs gaps gapTicks tail blocked margin covered lights lit lightConflict
        lightMoves lanes laneShown laneBad hitTarget near nearClear litTarget litClear
        stable allFit jointLit two twoClear twoJoint pairs directSide gapSide leg shift
        px40 px80 gapPairs gap40 gap80 turnFixed turnOutside turnLane turnSignal
        clearPairs clearSide clear40 clear80 reversal""".split()
    s = {k: sum(r[k] for r in rows.values()) for k in keys}
    s["cleanPct"] = round(s["clearTicks"] * 100 / s["target"], 4)
    s["avgFirstMs"] = round(s["delayMs"] / max(1, s["seen"]), 2)
    s["maxGapTicks"] = max(r["longestGap"] for r in rows.values())
    return s


def main():
    p = argparse.ArgumentParser()
    p.add_argument("before", type=Path)
    p.add_argument("after", nargs="?", type=Path)
    p.add_argument("--screen", choices=["hud", "cluster", "both"], default="both")
    args = p.parse_args()
    out = {}
    for name, screen in [(HUD, "hud"), (PANEL, "cluster")]:
        if args.screen not in ("both", screen):
            continue
        if name == HUD:
            assert (
                hashlib.sha256((args.before / (name + ".csv")).read_bytes()).hexdigest()
                == BASE
            )
        old = load(args.before, name)
        out[screen] = {"before": summary(old)}
        if args.after:
            new = load(args.after, name)
            assert old.keys() == new.keys()
            for k in old:
                for attr in (
                    "ticks",
                    "target",
                    "width",
                    "height",
                    "lights",
                    "lanes",
                    "two",
                ):
                    assert old[k][attr] == new[k][attr], (k, attr)
            out[screen]["after"] = summary(new)
            out[screen]["identical"] = all(
                (args.before / (name + suffix)).read_bytes()
                == (args.after / (name + suffix)).read_bytes()
                for suffix in (".csv", ".movement.csv")
            )
            out[screen]["changedTurns"] = {
                attr: {
                    "higher": sum(new[k][attr] > old[k][attr] for k in old),
                    "lower": sum(new[k][attr] < old[k][attr] for k in old),
                }
                for attr in (
                    "seen",
                    "clearTicks",
                    "directSide",
                    "gaps",
                    "gapTicks",
                    "px40",
                    "px80",
                )
            }
            out[screen]["changedRoutes"] = {}
            for attr in (
                "directSide",
                "flips",
                "gaps",
                "clearTicks",
                "px80",
                "lightMoves",
            ):
                delta = Counter()
                for key in old:
                    delta[key[0]] += new[key][attr] - old[key][attr]
                assert len(delta) == 1000
                out[screen]["changedRoutes"][attr] = {
                    "higher": sum(d > 0 for d in delta.values()),
                    "same": sum(d == 0 for d in delta.values()),
                    "lower": sum(d < 0 for d in delta.values()),
                }
    print(json.dumps(out, indent=2))


if __name__ == "__main__":
    main()
