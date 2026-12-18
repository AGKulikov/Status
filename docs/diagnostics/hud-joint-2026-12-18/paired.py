# SPDX-License-Identifier: GPL-3.0-or-later
"""Validate identical per-manoeuvre demand and compare two Joint output directories."""

import argparse
from hashlib import sha256
import json
from pathlib import Path

from bench import read, summarize


def load(folder, key):
    report = json.loads((folder / (key + ".json")).read_text())
    table = folder / (key + ".csv")
    if sha256(table.read_bytes()).hexdigest() != report["sha256"]:
        raise ValueError(f"Changed run {table}")
    rows = read(table)
    if summarize(rows) != report["totals"]:
        raise ValueError(f"Inconsistent totals {table}")
    return rows, report


def compare_pair(before, after, screen, old_mode, new_mode):
    reference, a = load(before, screen + "-" + old_mode)
    current, b = load(after, screen + "-" + new_mode)
    if reference.keys() != current.keys():
        raise ValueError("Different manoeuvres")
    paired = {"clearTicks": [0, 0, 0], "lightMoves": [0, 0, 0], "gaps": [0, 0, 0]}
    lost, gained = [], []
    for key, row in reference.items():
        nxt = current[key]
        for metric in (
            "ticks",
            "target",
            "two",
            "litTarget",
            "near",
            "closeLit",
            "lights",
            "lanes",
            "litLane",
        ):
            if row[metric] != nxt[metric]:
                raise ValueError(f"Different inputs at {key}: {metric}")
        for name, counts in paired.items():
            counts[
                0 if row[name] > nxt[name] else 1 if row[name] == nxt[name] else 2
            ] += 1
        if bool(row["clearTicks"]) != bool(nxt["clearTicks"]):
            (lost if row["clearTicks"] else gained).append(key)
    old, new = a["totals"], b["totals"]
    if new["clean"] - old["clean"] != len(gained) - len(lost):
        raise ValueError("Changed presence count")
    return {
        "beforeMode": old_mode,
        "afterMode": new_mode,
        "oldSHA256": a["sha256"],
        "newSHA256": b["sha256"],
        "totalsBefore": old,
        "totalsAfter": new,
        "delta": {k: new[k] - v for k, v in old.items() if new[k] != v},
        "turnsLowerSameHigher": paired,
        "lostCleanTurns": lost,
        "gainedCleanTurns": gained,
    }


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("before", type=Path)
    ap.add_argument("after", type=Path)
    ap.add_argument(
        "--screen", nargs="+", choices=["hud", "cluster"], default=["hud", "cluster"]
    )
    modes = ["none", "handoff", "pending", "stuck"]
    ap.add_argument("--mode", nargs="+", choices=modes, default=["handoff"])
    ap.add_argument(
        "--before-mode",
        choices=modes,
        help="Override reference mode for forced-duplicate stress",
    )
    args = ap.parse_args()
    report = {}
    for mode in args.mode:
        for screen in args.screen:
            report[screen + "-" + mode] = compare_pair(
                args.before, args.after, screen, args.before_mode or mode, mode
            )
    print(json.dumps(report, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
