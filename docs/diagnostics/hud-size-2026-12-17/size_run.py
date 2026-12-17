# SPDX-License-Identifier: GPL-3.0-or-later
"""Parameterize only the mock footprints in a temporary copy of the December HUD bench."""

from pathlib import Path
import argparse
from concurrent.futures import ThreadPoolExecutor
import os
import subprocess
import sys
import tempfile

sys.dont_write_bytecode = True
here = Path(__file__).resolve().parent
repo = Path(os.environ.get("REPO", here.parents[2])).resolve()
previous = repo / "docs/diagnostics/map-simulation-2026-12-17"
sys.path.insert(0, str(previous))
import run  # noqa: E402


def edit(tmp, name, changes):
    src = (previous / name).read_text()
    for a, b in changes:
        if src.count(a) != 1:
            raise ValueError((name, a))
        src = src.replace(a, b)
    (tmp / name).write_text(src)


def compile_inputs(tmp):
    for f in ["Frame.java", "World.java"]:
        edit(tmp, f, [])
    (tmp / "SizeTest.java").write_bytes((here / "SizeTest.java").read_bytes())
    edit(
        tmp,
        "Baseline.java",
        [
            (
                "private static final List<Footprint> LANES",
                "private final List<Footprint> LANES",
            ),
            (
                "private static final List<Footprint> DOUBLE",
                "private final List<Footprint> DOUBLE",
            ),
            ("shapes(100, 48,", "shapes(SizeTest.size(100), SizeTest.size(48),"),
            (
                "100, 48, true, segment",
                "SizeTest.size(100), SizeTest.size(48), true, segment",
            ),
            (
                "center ? w - 11 : w, center ? 86 : 67,",
                "SizeTest.lamp(center ? w - 11 : w), SizeTest.lamp(center ? 86 : 67),",
            ),
            (
                "107,\n                86, true, segment",
                "SizeTest.lamp(107),\n                SizeTest.lamp(86), true, segment",
            ),
        ],
    )
    edit(
        tmp,
        "Trial.java",
        [
            ("16, 100, 48);", "16, SizeTest.size(100), SizeTest.size(48));"),
            (
                'float x = q.x() - (centre ? w * .5f : leg.endsWith("LEFT") ? 8 : w - 8);',
                """float left=centre?.5f:leg.endsWith("LEFT")?8f/w:1f-8f/w;
            float top=high(leg)?(h-16f)/h:0;
            w=SizeTest.lamp(w);h=SizeTest.lamp(h);
            float x=q.x()-(SizeTest.light==100?(centre?w*.5f:leg.endsWith("LEFT")?8:w-8):w*left);""",
            ),
            (
                "float y = q.y() - (high(leg) ? h - 16 : 0);",
                "float y=q.y()-(SizeTest.light==100?(high(leg)?h-16:0):h*top);",
            ),
        ],
    )
    # Recompute the auxiliary six-way free-light bound from the nominal timer width.
    edit(
        tmp,
        "Main.java",
        [
            (
                "public static void main(String[] args) throws Exception {",
                "public static void main(String[] args) throws Exception { SizeTest.main(args); } static void legacy(String[] args) throws Exception {",
            ),
            (
                'float w = p.body().w() + (p.leg().endsWith("CENTER") ? 11 : 0);',
                "int w=f.lights().stream().filter(s->s.id()==p.id()).findFirst().orElseThrow().seconds()>=10?107:94;",
            ),
            (
                "float width = center ? w - 11 : w, height = center ? 86 : 67;",
                "float width=SizeTest.lamp(center?w-11:w),height=SizeTest.lamp(center?86:67);",
            ),
            (
                "float left = x - (center ? width * .5f : i % 3 == 0 ? 8 : width - 8);",
                "float edge=width*8/w; float left=x-(center?width*.5f:i%3==0?edge:width-edge);",
            ),
            (
                "float top = y - (i < 3 ? 0 : height - 16);",
                "float top=y-(i<3?0:height*(center?70f/86:51f/67));",
            ),
            (
                'if (have)\n            context(pins, f, f.next(), "next", 90, 42);\n        context(pins, f, f.alt(), "alt", 150, 33);',
                "",
            ),
        ],
    )


def main():
    p = argparse.ArgumentParser()
    p.add_argument("folder", type=Path)
    p.add_argument("--jobs", type=int, default=5)
    p.add_argument("--demo", default="all")
    p.add_argument("--keys", nargs="+")
    a = p.parse_args()
    keys = a.keys or [
        f"old_{t}_{light}"
        for t in [100, 95, 90, 85, 80, 75]
        for light in [100, 95, 90, 85, 80, 75]
    ]
    jobs = min(a.jobs, len(keys))
    assert jobs > 0 and len(keys) == len(set(keys))
    a.folder.mkdir(parents=True, exist_ok=False)

    def worker(names):
        with tempfile.TemporaryDirectory(prefix="natro-hud-size-") as d:
            tmp = Path(d)
            compile_inputs(tmp)
            for name, body in run.TestPrimaryTurnPlacemark.recording_sources().items():
                package, simple = name.rsplit(".", 1)
                (tmp / (simple + ".java")).write_text(f"package {package};\n{body}")
            prod = [
                "PrimaryTurnPlacemark",
                "MapOverlayPlacementCoordinator",
                "TurnBalloonLayout",
                "FactoryTurnArtwork",
                "ReflectMethods",
            ]
            files = [run.SOURCE / (s + ".java") for s in prod] + sorted(
                tmp.glob("*.java")
            )
            subprocess.run(
                [
                    "java",
                    "-XX:ActiveProcessorCount=2",
                    "com.sun.tools.javac.Main",
                    "-encoding",
                    "UTF-8",
                    "-d",
                    tmp,
                    *files,
                ],
                check=True,
            )
            subprocess.run(
                [
                    "java",
                    "-ea",
                    "-XX:ActiveProcessorCount=2",
                    "-Xmx768m",
                    "-cp",
                    tmp,
                    "ru.natro.navigation.SizeTest",
                    a.folder,
                    a.demo,
                    *names,
                ],
                check=True,
            )

    with ThreadPoolExecutor(max_workers=jobs) as pool:
        list(pool.map(worker, [keys[i::jobs] for i in range(jobs)]))


if __name__ == "__main__":
    main()
