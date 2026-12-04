#!/usr/bin/env python3
"""Build/test the fixed startup DEX wrapper using the existing pinned dexlib dependencies."""
import os
from pathlib import Path
import subprocess
try:
    from .build_alice_focus_tool import library_classpath
except ImportError:
    from build_alice_focus_tool import library_classpath

ROOT = Path(__file__).resolve().parents[1]


def build():
    out = ROOT / 'build/navigation-startup-tool'
    cp = library_classpath(out)
    sources = [ROOT / 'tools/navigation' / name for name in
               ('PatchStartupPhases.java', 'PatchStartupPhasesSelfTest.java')]
    subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', cp, '-d', str(out),
                    *map(str, sources)], check=True)
    runtime_cp = str(out) + os.pathsep + cp
    subprocess.run(['java', '-cp', runtime_cp, 'PatchStartupPhasesSelfTest'], check=True,
                   stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
    return runtime_cp


if __name__ == '__main__':
    print(build())
