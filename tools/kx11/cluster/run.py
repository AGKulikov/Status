#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Run the real DIM state machines with an offline KX11 host. Only JSON goes to stdout."""
import json
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[3]
HERE = Path(__file__).resolve().parent
WIDGET = Path("app/src/main/java/dezz/status/widget")
SOURCES = [
    "driver/DriverClimateIgnitionPolicy", "adb/AdbShellResult",
    "instrument/InstrumentPanelLaunchCoordinator", "instrument/InstrumentPanelCloseCoordinator",
    "instrument/InstrumentWakeRecovery", "instrument/InstrumentPresentation",
    "instrument/InstrumentColdWindowQuery", "instrument/InstrumentOwnerQuery",
    "instrument/InstrumentDisplayOwner", "instrument/InstrumentOemPolicy",
]
PRODUCTION = [(WIDGET / (name + ".java")).as_posix() for name in SOURCES]


def execute(command):
    result = subprocess.run(command, cwd=ROOT, text=True, encoding="utf-8", errors="replace",
                            capture_output=True, timeout=60)
    if result.returncode:
        raise RuntimeError((result.stderr or result.stdout or "JVM terminated")[:1200])
    return result.stdout


def main():
    cases = []
    try:
        with tempfile.TemporaryDirectory(prefix="natro-dim-") as output:
            compiler = (["javac"] if shutil.which("javac") else
                        ["java", "-m", "jdk.compiler/com.sun.tools.javac.Main"])
            execute(compiler + ["-proc:none", "-encoding", "UTF-8", "-d", output,
                                *PRODUCTION, str(HERE / "ClusterBench.java")])
            lines = execute(["java", "-Dfile.encoding=UTF-8", "-cp", output,
                             "dezz.status.widget.instrument.ClusterBench"]).splitlines()
        for line in lines:
            label, status, detail = line.split("\t", 2)
            if status not in {"PASS", "FAIL"} or any(c["name"] == label for c in cases):
                raise ValueError("invalid case " + label)
            cases.append(dict(name=label, ok=status == "PASS", detail=detail))
        if len(cases) != 17:
            raise ValueError(f"expected 17 scenarios, received {len(cases)}")
    except (OSError, RuntimeError, ValueError, subprocess.TimeoutExpired) as error:
        cases.append(dict(name="cluster.harness", ok=False, detail=str(error)))
    print(json.dumps({"cases": cases, "production": PRODUCTION}, ensure_ascii=False))
    return int(any(not c["ok"] for c in cases))


if __name__ == "__main__":
    raise SystemExit(main())
