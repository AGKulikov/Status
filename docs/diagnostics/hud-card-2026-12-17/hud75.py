# SPDX-License-Identifier: GPL-3.0-or-later
"""Reproduce the frozen HUD map-only comparison. JDK 21, Python 3.12, Git history.

Run from the repository root: python -B docs/diagnostics/hud-card-2026-12-17/hud75.py > /tmp/hud75.json
The size and position of the fixed main card are identical for both profiles.
"""

import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile

BASE = "ad239d799261021756281c4bd7c4a86239a7a6ab"
ROOT = Path(__file__).resolve().parents[3]
BENCH = "docs/diagnostics/hud-placement-2026-12-17"
NAV = "navigator-mod/src/main/java/ru/natro/navigation"
NAMES = ("old_90_70", "old_90_75")


def run(root):
    checkout = Path(os.environ.get("REPO", ROOT)).resolve()

    def copy(path):
        target = root / path
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(
            subprocess.check_output(["git", "-C", checkout, "show", f"{BASE}:{path}"])
        )

    for folder, files in [
        (BENCH, "compare.py summarize.py Movement.java checks.json results.json"),
        (
            "docs/diagnostics/hud-size-2026-12-17",
            "timer70.py size_run.py SizeTest.java",
        ),
        (
            "docs/diagnostics/map-simulation-2026-12-17",
            "run.py World.java Frame.java Trial.java Baseline.java Main.java",
        ),
        ("tools/tests", "test_primary_turn_placemark.py"),
    ]:
        for file in files.split():
            copy(folder + "/" + file)
    os.environ["REPO"] = str(root)
    sys.path.insert(0, str(root / BENCH))
    import compare
    import summarize

    checks = json.loads((root / BENCH / "checks.json").read_text())
    frozen = root / NAV
    for name in compare.production:
        copy(f"{NAV}/{name}.java")
        subprocess.run(
            [
                "git",
                "-C",
                checkout,
                "diff",
                "--exit-code",
                "--quiet",
                checks["source"],
                BASE,
                "--",
                f"{NAV}/{name}.java",
            ],
            check=True,
        )
    tmp = root / "compile"
    tmp.mkdir()
    compare.inputs(tmp, True, frozen)
    # Check what SizeTest actually produces after scale/rounding. Sentinels for the
    # 107x67 corner and 96x86 centre include the original leg and shadow once.
    src = tmp / "SizeTest.java"
    s = src.read_text()
    old = "Baseline prod = new Baseline();"
    assert s.count(old) == 1
    src.write_text(
        s.replace(
            old,
            """if (turn!=90 || size(100)!=90 || size(48)!=43 ||
              (light!=70 && light!=75) || lamp(107)!=(light==70 ? 74 : 80) ||
              lamp(67)!=(light==70 ? 46 : 50) || lamp(96)!=(light==70 ? 67 : 72) ||
              lamp(86)!=(light==70 ? 60 : 64)) throw new AssertionError(name);
        Baseline prod = new Baseline();""",
        )
    )
    java = ["java", "-ea", "-XX:ActiveProcessorCount=2", "-Xmx768m"]
    files = [frozen / (n + ".java") for n in compare.production]
    files.extend(p for p in tmp.glob("*.java") if p.stem not in compare.production)
    subprocess.run(
        [
            *java,
            "com.sun.tools.javac.Main",
            "-encoding",
            "UTF-8",
            "-d",
            tmp,
            root / BENCH / "Movement.java",
            *files,
        ],
        check=True,
    )
    subprocess.run(
        [*java, "-cp", tmp, "ru.natro.navigation.SizeTest", root, "all", *NAMES],
        stdout=sys.stderr,
        check=True,
    )
    hashes = {}
    data = {}
    for name in NAMES:
        for suffix in (".csv", ".movement.csv"):
            key = name + suffix
            hashes[key] = hashlib.sha256((root / key).read_bytes()).hexdigest()
            if name == NAMES[0]:
                assert hashes[key] == checks["sha256"]["stats-after/" + key], key
        data[name] = summarize.load(root, name)
    a, b = data.values()
    assert a.keys() == b.keys()
    for k in a:
        for field in ("target", "ticks", "width", "height", "lights", "lanes", "two"):
            assert a[k][field] == b[k][field], (k, field)
    before, after = map(summarize.summary, (a, b))
    assert (
        before
        == json.loads((root / BENCH / "results.json").read_text())["hud"]["after"]
    )
    assert before["lightConflict"] != after["lightConflict"]
    return {
        "base": BASE,
        "placementSource": checks["source"],
        "routes": 1000,
        "turns": len(a),
        "tickMs": 200,
        "mainCard": "fixed",
        "sha256": hashes,
        "hud90_70": before,
        "hud90_75": after,
    }


if __name__ == "__main__":
    if not __debug__:
        raise SystemExit("Run without -O to retain the control assertions.")
    sys.dont_write_bytecode = True
    with tempfile.TemporaryDirectory(prefix="hud75-") as d:
        print(json.dumps(run(Path(d)), indent=2))
