# SPDX-License-Identifier: GPL-3.0-or-later
"""Paired two-screen occupancy tests, JDK 21 and Python 3.11+. No Android, source APK or vehicle required."""

import argparse
from concurrent.futures import ThreadPoolExecutor
import csv
from hashlib import sha256
import json
import os
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory

HERE = Path(__file__).resolve().parent
REPO = Path(os.environ.get("REPO", HERE.parents[2])).resolve()
os.environ["REPO"] = str(REPO)
FIXTURES = REPO / "docs/diagnostics/hud-placement-2026-12-17"
sys.dont_write_bytecode = True
sys.path.insert(0, str(FIXTURES))
import compare

BASE = "507cbcb15bf101e837b2ffd9fead8ccfd38c0c4d"
JAVA = ["java", "-ea", "-XX:-UsePerfData", "-XX:ActiveProcessorCount=2", "-Xmx384m"]
TOTALS = """ticks target visible signs clearTicks gaps gapTicks tail clearGaps clearGapTicks clearTail flips px40
near nearClear two twoClear litTarget litClear closeLit closeLitClear allFit turnFixed turnOutside turnSignal turnLane
lanes laneShown laneBad litLane litLaneClear laneLight lights lit lightConflict lightOut lightFixed lightPair
lightLight lightMoves directLightMoves duplicates ordinaryOnly""".split()


def compile_inputs(temp, ref):
    src = temp / "production"
    src.mkdir()
    files = []
    sources = {}
    for name in compare.production:
        path = compare.source / (name + ".java")
        data = (
            subprocess.check_output(
                ["git", "-C", REPO, "show", ref + ":" + str(path.relative_to(REPO))]
            )
            if ref
            else path.read_bytes()
        )
        target = src / path.name
        target.write_bytes(data)
        sources[name] = sha256(data).hexdigest()
        files.append(target)
    compare.inputs(temp, True, src)
    adapter = temp / "Baseline.java"
    code = adapter.read_text()
    for old, new in [
        (
            "new MapOverlayPlacementCoordinator(true);",
            "new MapOverlayPlacementCoordinator(Joint.hud);",
        ),
        (
            "private void retain(Light event, Signal s) {",
            """boolean shownLight(int id) {
        Signal light=lights.get(id);
        return light!=null && light.displayed!=null;
    }
    private void retain(Light event, Signal s) {""",
        ),
    ]:
        if code.count(old) != 1:
            raise ValueError(old)
        code = code.replace(old, new)
    # Extra "pending" sensitivity run: retain both old and ready-but-uncommitted
    # footprints through the turn and lane pass. Publish at the live-light pass.
    for old, new in [
        (
            "private void startSignals(Frame f) {",
            "private void startSignals(Frame f, boolean commit) {",
        ),
        (
            "if (s.pending != null && f.tick() >= s.due)",
            "if (commit && s.pending != null && f.tick() >= s.due)",
        ),
        ("        startSignals(f);", "        startSignals(f, !Joint.lateCommit);"),
        (
            "        layoutSignals(f, visible);",
            """        if (Joint.lateCommit) {
            c.clearOwner(SIGNAL);
            startSignals(f, true);
        }
        layoutSignals(f, visible);""",
        ),
    ]:
        if code.count(old) != 1:
            raise ValueError(old)
        code = code.replace(old, new)
    if "previewLaneSlots(" in (src / "MapOverlayPlacementCoordinator.java").read_text():
        old = "        primary.show(map, sample, 100, 5f, c, style, () -> {});"
        assert code.count(old) == 1
        code = code.replace(
            old,
            "        if (f.lane()!=null) c.previewLaneSlots(f.lane().y()/10000d, f.lane().x()/10000d, LANES);\n"
            + old,
        )
    adapter.write_text(code)
    files.extend(
        path for path in temp.glob("*.java") if path.stem not in compare.production
    )
    subprocess.run(
        [
            *JAVA,
            "com.sun.tools.javac.Main",
            "-encoding",
            "UTF-8",
            "-d",
            temp,
            *files,
            FIXTURES / "Movement.java",
            HERE / "Joint.java",
        ],
        check=True,
    )
    return sources


def read(path):
    with path.open() as fp:
        result = {}
        for row in csv.DictReader(fp):
            key = int(row["route"]), int(row["turn"])
            assert key not in result
            result[key] = {k: int(row[k]) for k in TOTALS}
    return result


def summarize(rows):
    totals = {k: sum(r[k] for r in rows.values()) for k in TOTALS}
    totals.update(
        routes=len({k[0] for k in rows}),
        turns=len(rows),
        missed=sum(r["visible"] == 0 for r in rows.values()),
        clean=sum(r["clearTicks"] > 0 for r in rows.values()),
        ended=sum(r["tail"] > 0 for r in rows.values()),
        laneClear=totals["laneShown"] - totals["laneBad"],
    )
    return totals


def run(temp, output, screen, mode, count, sources, ref):
    name = screen + "-" + mode
    path = output / (name + ".csv")
    with path.open("wb") as dst:
        subprocess.run(
            [
                *JAVA,
                "-cp",
                temp,
                "ru.natro.navigation.Joint",
                screen,
                mode,
                str(1000 // count),
            ],
            check=True,
            stdout=dst,
        )
    rows = read(path)
    s = summarize(rows)
    assert s["routes"] == count
    if count == 1000:
        assert (s["target"], s["ticks"], s["turns"]) == (300961, 382693, 6936)
    if mode in ("handoff", "pending"):
        assert s["duplicates"] == 0 and s["lit"] + s["ordinaryOnly"] == s["lights"]
    if count == 1000 and ref == BASE and screen == "hud" and mode == "none":
        expected = json.loads(
            (HERE.parent / "hud-layout-2026-12-18/results.json").read_text()
        )["candidate"]["old_75_75"]
        for key in expected.keys() - {"checksum"}:
            assert s[key] == expected[key], (key, s[key], expected[key])
    data = dict(
        totals=s, production=sources, sha256=sha256(path.read_bytes()).hexdigest()
    )
    (output / (name + ".json")).write_text(
        json.dumps(data, indent=2, sort_keys=True) + "\n"
    )
    print(
        name,
        {
            k: s[k]
            for k in (
                "clearTicks",
                "clean",
                "gaps",
                "laneClear",
                "lightMoves",
                "lightConflict",
                "turnSignal",
                "turnLane",
            )
        },
        flush=True,
    )


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("output", type=Path)
    p.add_argument(
        "--baseline", action="store_true", help="Freeze production code at " + BASE
    )
    p.add_argument(
        "--routes",
        type=int,
        default=1000,
        choices=(100, 1000),
        help="100 uses every tenth route across all ten families",
    )
    p.add_argument(
        "--screen", nargs="+", default=["hud", "cluster"], choices=["hud", "cluster"]
    )
    p.add_argument(
        "--mode",
        nargs="+",
        default=["handoff"],
        choices=["handoff", "none", "stuck", "pending"],
    )
    p.add_argument("--jobs", type=int, default=2)
    opts = p.parse_args()
    ref = BASE if opts.baseline else None
    opts.output.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix="joint-") as work:
        temp = Path(work)
        sources = compile_inputs(temp, ref)
        with ThreadPoolExecutor(max_workers=opts.jobs) as pool:
            futures = [
                pool.submit(
                    run, temp, opts.output, screen, mode, opts.routes, sources, ref
                )
                for mode in opts.mode
                for screen in opts.screen
            ]
            for task in futures:
                task.result()


if __name__ == "__main__":
    main()
