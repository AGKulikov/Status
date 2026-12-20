# SPDX-License-Identifier: GPL-3.0-or-later
"""Run the same strict KX11 check from Natro's standard Python test discovery."""
from pathlib import Path
import subprocess
import sys
import unittest

ROOT = Path(__file__).resolve().parents[2]


class Kx11BenchTest(unittest.TestCase):
    def test_kx11_replay(self):
        result = subprocess.run([sys.executable, '-B', 'tools/kx11/run.py'], cwd=ROOT,
                                capture_output=True, text=True, timeout=450)
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
