# SPDX-License-Identifier: GPL-3.0-or-later
"""Replay the original HUD bench, changing only timer rasterization and adding two-signal counters."""

import sys
from unittest.mock import patch

sys.dont_write_bytecode = True
import size_run  # noqa: E402

original = size_run.compile_inputs


def raster(tmp):
    original(tmp)
    bounds = "BalloonTextureBounds.java"
    (tmp / bounds).write_bytes((size_run.run.SOURCE / bounds).read_bytes())
    java = tmp / "SizeTest.java"
    src = java.read_text()
    # px already contains the leg and shadow. Apply rasterization exactly once.
    for old, new in [
        (
            "return (light * px + 50) / 100;",
            "return BalloonTextureBounds.pixels(px, 0f, 0f, light / 100f);",
        ),
        ("int near = 0,", "int two = 0, twoClear = 0, twoJoint = 0; int near = 0,"),
        (
            "if (clear == 0)",
            "if (f.lights().size() == 2) { two++; twoClear += clear; } if (clear == 0)",
        ),
        ("allFit++;", "allFit++; if (f.lights().size() == 2) twoJoint++;"),
        (
            "+ jointLit);",
            '+ jointLit + "," + two + "," + twoClear + "," + twoJoint); two = twoClear = twoJoint = 0;',
        ),
        ('jointLit"', 'jointLit,two,twoClear,twoJoint"'),
    ]:
        if src.count(old) != 1:
            raise ValueError(old)
        src = src.replace(old, new)
    java.write_text(src)


if __name__ == "__main__":
    with patch.object(size_run, "compile_inputs", raster):
        size_run.main()
