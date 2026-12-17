# SPDX-License-Identifier: GPL-3.0-or-later
"""Re-run the paired movement bench. Python 3 and JDK 21. No edits to the checkout."""

import argparse
import os
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

sys.dont_write_bytecode = True
here = Path(__file__).resolve().parent
repo = Path(os.environ.get("REPO", here.parents[2])).resolve()
sys.path.insert(0, str(repo / "docs/diagnostics/hud-size-2026-12-17"))
from timer70 import raster, size_run  # noqa: E402

source = size_run.run.SOURCE
production = (
    "PrimaryTurnPlacemark",
    "MapOverlayPlacementCoordinator",
    "TurnBalloonLayout",
    "FactoryTurnArtwork",
    "ReflectMethods",
    "BalloonTextureBounds",
)


def inputs(tmp, hud, frozen):
    raster(tmp)
    # The control revision predates the explicit HUD constructor.
    if (
        hud
        and "MapOverlayPlacementCoordinator(boolean hud)"
        in (frozen / "MapOverlayPlacementCoordinator.java").read_text()
    ):
        path = tmp / "Baseline.java"
        fragment = (
            "MapOverlayPlacementCoordinator c = new MapOverlayPlacementCoordinator();"
        )
        src = path.read_text()
        assert src.count(fragment) == 1
        path.write_text(src.replace(fragment, fragment.replace("();", "(true);")))
    if not hud:
        for name in ("Baseline.java", "Main.java", "Trial.java"):
            (tmp / name).write_bytes((size_run.previous / name).read_bytes())
    java = tmp / "SizeTest.java"
    code = java.read_text()
    for old, new in [
        ("World.route(id, true)", "World.route(id, " + str(hud).lower() + ")"),
        (
            "Frame f = scaled(input.get(t));",
            "Frame f = " + ("scaled(input.get(t));" if hud else "input.get(t);"),
        ),
        (
            "static int turn, light;",
            "static int turn, light; static PrintWriter moves;",
        ),
        ("Main.Counts c =", "Movement m = new Movement(); Main.Counts c ="),
        ("c.add(f, r);", "c.add(f, r); m.add(f, r);"),
        (
            "c = new Main.Counts(c.prevSignals);",
            "m.emit(f, c, moves); m = new Movement(); c = new Main.Counts(c.prevSignals);",
        ),
        (
            "try (PrintWriter csv =",
            'try (PrintWriter motion = Main.write(out.resolve(name+".movement.csv")); PrintWriter csv =',
        ),
        (
            "csv.println(Main.Counts.HEADER",
            "moves = motion; moves.println(Movement.HEADER); csv.println(Main.Counts.HEADER",
        ),
        ("if (csv.checkError())", "if (csv.checkError() || moves.checkError())"),
    ]:
        if code.count(old) != 1:
            raise ValueError(old)
        code = code.replace(old, new)
    java.write_text(code)
    for name, body in size_run.run.TestPrimaryTurnPlacemark.recording_sources().items():
        package, simple = name.rsplit(".", 1)
        (tmp / (simple + ".java")).write_text(f"package {package};\n{body}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("output", type=Path)
    parser.add_argument(
        "--ref", help="git revision of production sources, default working tree"
    )
    parser.add_argument("--screen", choices=["hud", "cluster", "both"], default="both")
    parser.add_argument(
        "--routes", default="all", help="all or comma-separated IDs for smoke tests"
    )
    args = parser.parse_args()
    out = args.output
    out.mkdir(parents=True, exist_ok=True)
    frozen = out / "frozen"
    frozen.mkdir(exist_ok=True)
    for name in production:
        path = source / (name + ".java")
        data = (
            subprocess.check_output(
                [
                    "git",
                    "-C",
                    repo,
                    "show",
                    args.ref + ":" + path.relative_to(repo).as_posix(),
                ]
            )
            if args.ref
            else path.read_bytes()
        )
        (frozen / path.name).write_bytes(data)

    def worker(screen):
        hud = screen == "hud"
        key = "old_90_70" if hud else "old_100_100"
        with tempfile.TemporaryDirectory(prefix="natro-hold-") as folder:
            tmp = Path(folder)
            inputs(tmp, hud, frozen)
            files = [frozen / (s + ".java") for s in production]
            files.extend(p for p in tmp.glob("*.java") if p.stem not in production)
            java = ["java", "-XX:ActiveProcessorCount=2", "-Xmx768m"]
            subprocess.run(
                [
                    *java,
                    "com.sun.tools.javac.Main",
                    "-encoding",
                    "UTF-8",
                    "-d",
                    tmp,
                    here / "Movement.java",
                    *files,
                ],
                check=True,
            )
            subprocess.run(
                [
                    *java,
                    "-ea",
                    "-cp",
                    tmp,
                    "ru.natro.navigation.SizeTest",
                    out,
                    args.routes,
                    key,
                ],
                check=True,
            )

    with ThreadPoolExecutor(max_workers=2) as pool:
        list(
            pool.map(
                worker, ["hud", "cluster"] if args.screen == "both" else [args.screen]
            )
        )


if __name__ == "__main__":
    main()
