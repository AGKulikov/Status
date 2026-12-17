# SPDX-License-Identifier: GPL-3.0-or-later
"""Observe separate HUD lane signs on consecutive 200 ms ticks of the same manoeuvre.

Run lanes.py OUTPUT --ref 7883995f or lanes.py OUTPUT --frozen INPUT/frozen.
Use --delayed to keep displayed and pending signals reserved through the lane pass.
"""

import argparse
import csv
import hashlib
import json
import os
import sys
from pathlib import Path
from unittest.mock import patch

sys.dont_write_bytecode = True
repo = Path(os.environ.get("REPO", Path(__file__).resolve().parents[3])).resolve()
sys.path.insert(0, str(repo / "docs/diagnostics/hud-placement-2026-12-17"))
import compare  # noqa: E402
import delayed  # noqa: E402

MONITOR = """
    static PrintWriter laneCsv;
    static final class LaneMonitor {
        Pin last;
        boolean clean;
        int time=-1, seen, pairs, legs, sides, cleanPairs, cleanLegs, px40, px80, bad;
        int transitions, reversals, lastChange=-100;
        String prior;
        void add(Frame f, Result r) {
            for (Pin p : r.pins()) if (p.kind().equals("lane")) {
                if (p.id()!=f.turn() || !p.point().equals(f.lane()) || time==f.tick())
                    throw new AssertionError("Invalid separate lane identity");
                seen++;
                boolean good=!Main.conflict(p, f, r.pins());
                if (!good) bad++;
                if (last!=null && last.id()==p.id() && time+1==f.tick()) {
                    pairs++;
                    if (clean && good) cleanPairs++;
                    if (!last.leg().equals(p.leg())) {
                        legs++;
                        if (clean && good) cleanLegs++;
                        if (Trial.side(last)!=Trial.side(p)) sides++;
                        if (prior!=null && f.tick()-lastChange<=10) {
                            transitions++;
                            if (prior.equals(p.leg())) reversals++;
                        }
                        prior=last.leg();
                        lastChange=f.tick();
                    }
                    double dx=((double)p.body().x()-p.point().x())-((double)last.body().x()-last.point().x());
                    double dy=((double)p.body().y()-p.point().y())-((double)last.body().y()-last.point().y());
                    double shift=Math.hypot(dx,dy);
                    if (shift>=40-1e-3) px40++;
                    if (shift>=80-1e-3) px80++;
                } else prior=null;
                last=p;
                time=f.tick();
                clean=good;
            }
        }
        void emit(Frame f,Main.Counts c) {
            if (c.laneShown!=seen || c.laneBad!=bad || pairs>Math.max(0,seen-1))
                throw new AssertionError("Lane monitor differs from independent counts");
            laneCsv.println(f.route()+","+f.turn()+","+seen+","+pairs+","+legs+","+sides+","
                +cleanPairs+","+cleanLegs+","+px40+","+px80+","+bad+","+transitions+","+reversals);
        }
    }
"""
HEADER = "route,turn,seen,pairs,legs,sides,cleanPairs,cleanLegs,px40,px80,bad,transitions,reversals"


def instrument(tmp):
    file = tmp / "SizeTest.java"
    code = file.read_text()
    for old, new in [
        ("static int turn, light;", MONITOR + "    static int turn, light;"),
        (
            "Movement m = new Movement();",
            "LaneMonitor lane = new LaneMonitor(); Movement m = new Movement();",
        ),
        ("m.add(f, r);", "m.add(f, r); lane.add(f, r);"),
        (
            "m.emit(f, c, moves);",
            "lane.emit(f, c); lane = new LaneMonitor(); m.emit(f, c, moves);",
        ),
        (
            "try (PrintWriter motion =",
            'try (PrintWriter lanes = Main.write(out.resolve("lanes.csv")); PrintWriter motion =',
        ),
        (
            "moves = motion;",
            f'laneCsv = lanes; lanes.println("{HEADER}"); moves = motion;',
        ),
        ("csv.checkError() ||", "lanes.checkError() || csv.checkError() ||"),
    ]:
        if code.count(old) != 1:
            raise ValueError(old)
        code = code.replace(old, new)
    file.write_text(code)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("output", type=Path)
    source = parser.add_mutually_exclusive_group()
    source.add_argument("--ref")
    source.add_argument("--frozen", type=Path)
    parser.add_argument("--delayed", action="store_true")
    args = parser.parse_args()
    prepare = delayed.delayed if args.delayed else compare.inputs

    def inputs(tmp, hud, frozen):
        prepare(tmp, hud, frozen)
        instrument(tmp)

    argv = [sys.argv[0], str(args.output), "--screen", "hud"]
    if args.ref:
        argv.extend(["--ref", args.ref])
    with (
        patch.object(compare, "inputs", inputs),
        patch.object(compare, "source", args.frozen or compare.source),
        patch.object(sys, "argv", argv),
    ):
        compare.main()
    with (args.output / "lanes.csv").open() as f:
        rows = [{k: int(v) for k, v in row.items()} for row in csv.DictReader(f)]
    assert len(rows) == len({(r["route"], r["turn"]) for r in rows}) == 6936
    assert len({r["route"] for r in rows}) == 1000
    totals = {k: sum(r[k] for r in rows) for k in list(rows[0])[2:]}
    for field in ("seen", "legs", "reversals"):
        totals[field + "Turns"] = sum(r[field] > 0 for r in rows)
        totals[field + "Routes"] = len({r["route"] for r in rows if r[field] > 0})
    totals["delayed"] = args.delayed
    totals["coordinator"] = hashlib.sha256(
        (args.output / "frozen/MapOverlayPlacementCoordinator.java").read_bytes()
    ).hexdigest()
    report = json.dumps(totals, indent=2)
    (args.output / "lanes.json").write_text(report + "\n")
    print(report)


if __name__ == "__main__":
    main()
