# SPDX-License-Identifier: GPL-3.0-or-later
"""Build a temporary simulation classpath with the checkout's production placement code.

Run with Python 3 and JDK 21. Pass arguments to Main unchanged. The Android and
MapKit objects below are test doubles supplied by the checkout's CI suite.
"""

from pathlib import Path
import os
import subprocess
import sys
import tempfile

sys.dont_write_bytecode = True
here = Path(__file__).resolve().parent
repo = Path(os.environ.get("REPO", here.parents[2])).resolve()
sys.path.insert(0, str(repo / "tools/tests"))
from test_primary_turn_placemark import SOURCE, TestPrimaryTurnPlacemark  # noqa: E402


def run(args):
    production = (
        "PrimaryTurnPlacemark",
        "MapOverlayPlacementCoordinator",
        "TurnBalloonLayout",
        "FactoryTurnArtwork",
        "ReflectMethods",
    )
    fixtures = TestPrimaryTurnPlacemark.recording_sources()
    with tempfile.TemporaryDirectory(prefix="natro-sim-") as directory:
        tmp = Path(directory)
        for name, body in fixtures.items():
            package, simple = name.rsplit(".", 1)
            target = tmp / (simple + ".java")
            target.write_text(f"package {package};\n{body}", encoding="utf-8")
        files = [SOURCE / (s + ".java") for s in production]
        files.extend(sorted(tmp.glob("*.java")))
        files.extend(sorted(here.glob("*.java")))
        subprocess.run(
            [
                "java",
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
            ["java", "-ea", "-Xmx1g", "-cp", tmp, "ru.natro.navigation.Main", *args],
            check=True,
        )


if __name__ == "__main__":
    run(sys.argv[1:])
