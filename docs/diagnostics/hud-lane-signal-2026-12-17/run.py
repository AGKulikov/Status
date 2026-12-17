# SPDX-License-Identifier: GPL-3.0-or-later
"""Run a HUD-only paired experiment. JDK 21, Python 3.12. Production files are read-only."""

from pathlib import Path
import argparse
import hashlib
import json
import sys
import tempfile
import subprocess

sys.dont_write_bytecode = True
here = Path(__file__).resolve().parent
repo = here.parents[2]
bench = here.parent / "hud-placement-2026-12-17"
sys.path.insert(0, str(bench))
import compare  # noqa: E402


def replace(path, old, new):
    s = path.read_text()
    if s.count(old) != 1:
        raise ValueError(old)
    path.write_text(s.replace(old, new))


def build(tmp):
    hashes = json.loads((bench / "checks.json").read_text())
    rev = hashes["source"]
    for name in compare.production:
        rel = (compare.source / (name + ".java")).relative_to(repo)
        src = subprocess.check_output(["git", "-C", repo, "show", rev + ":" + str(rel)])
        if name == "MapOverlayPlacementCoordinator":
            assert (
                hashlib.sha256(src).hexdigest()
                == json.loads((bench / "lanes-results.json").read_text())["after"][
                    "coordinator"
                ]
            )
        (tmp / rel.name).write_bytes(src)
    compare.inputs(tmp, True, tmp)
    w = tmp / "World.java"
    replace(
        w,
        "private World(int route) {",
        "static final int[] primary = new int[16];\n    private World(int route) {\n        java.util.Arrays.fill(primary, -1);",
    )
    replace(
        w,
        "double a = turn + rng.nextDouble(-12, 24);",
        "primary[i+1] = id+1;\n                double a = turn + rng.nextDouble(-12, 24);",
    )
    b = tmp / "Baseline.java"
    replace(
        b, "private final List<Footprint> LANES =", "private List<Footprint> LANES ="
    )
    replace(
        b,
        "    Result step(Frame f) throws Exception {",
        """    void laneExtra(int extra) {
        LANES = shapes(SizeTest.size(100), SizeTest.size(48) + extra, 0, true);
    }
    Result step(Frame f) throws Exception {""",
    )
    replace(
        b,
        "SizeTest.size(100), SizeTest.size(48), true, segment",
        "SizeTest.size(100), LANES.get(0).height, true, segment",
    )
    java = ["java", "-XX:ActiveProcessorCount=2", "-Xmx900m"]
    subprocess.run(
        [
            *java,
            "com.sun.tools.javac.Main",
            "-encoding",
            "UTF-8",
            "-d",
            tmp,
            here / "Fusion.java",
            bench / "Movement.java",
            *tmp.glob("*.java"),
        ],
        check=True,
    )
    return java


def main():
    p = argparse.ArgumentParser()
    p.add_argument("output", type=Path)
    p.add_argument("--count", type=int, default=1000)
    p.add_argument("--heights", default="0,16,22,28")
    args = p.parse_args()
    with tempfile.TemporaryDirectory(prefix="hud-join-") as td:
        tmp = Path(td)
        java = build(tmp)
        with args.output.open("w") as out:
            subprocess.run(
                [
                    *java,
                    "-ea",
                    "-cp",
                    tmp,
                    "ru.natro.navigation.Fusion",
                    str(args.count),
                    args.heights,
                ],
                stdout=out,
                check=True,
            )


if __name__ == "__main__":
    main()
