#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Host JVM check of CarIntegration and its unavailable fallback. No vendor classes."""
import json
from pathlib import Path
import runpy
import shutil
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
vehicle = runpy.run_path(str(HERE.parent / "vehicle" / "run.py"))
ROOT = vehicle["ROOT"]
PRODUCTION = [vehicle["COMMON"] + name + ".java" for name in (
    "BrickType", "car/CarControlCommand", "car/CarControlDescriptor", "car/CarControlState",
    "car/CarDiagnosticValue", "car/CarTelemetryDescriptor", "car/CarIntegration",
    "car/NoCarIntegration",
)]


def replay(out):
    annotations = []
    for fqn, shell in vehicle["SHELLS"].items():
        if not fqn.startswith("androidx.annotation."):
            continue
        package, name = fqn.rsplit(".", 1)
        path = out / (name + ".java")
        path.write_text(f"package {package}; public {shell}\n", encoding="utf-8")
        annotations.append(path)
    javac = ["javac"] if shutil.which("javac") else ["java", "-m", "jdk.compiler/com.sun.tools.javac.Main"]
    subprocess.run([*javac, "-encoding", "UTF-8", "-proc:none", "-classpath", out, "-d", out,
                    *PRODUCTION, *annotations, HERE / "OfflineContract.java"],
                   cwd=ROOT, check=True, timeout=60)
    result = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", out,
                             "dezz.status.widget.car.OfflineContract"],
                            cwd=ROOT, check=True, timeout=30,
                            stdout=subprocess.PIPE, encoding="utf-8")
    methods, cases = [], []
    for line in result.stdout.splitlines():
        name, detail = line.split("\t", 1)
        if name == "method":
            methods.append(detail)
        else:
            cases.append({"name": name, "ok": True, "detail": detail})
    if (len(methods) != 21 or len(set(methods)) != len(methods)
            or [case["name"] for case in cases] != [
                "contract.signatures", "contract.subscriptions", "contract.catalogs",
                "contract.commands", "contract.coverage"]):
        raise ValueError("Unexpected contract report")
    return methods, cases


if __name__ == "__main__":
    try:
        with tempfile.TemporaryDirectory(prefix="kx11-contracts-") as tmp:
            methods, cases = replay(Path(tmp))
    except (subprocess.SubprocessError, OSError, ValueError) as error:
        print(error, file=sys.stderr)
        methods = []
        cases = [{"name": "contract.error", "ok": False,
                  "detail": "Контракт CarIntegration изменён или нарушен. Подробности в stderr"}]
    print(json.dumps({"cases": cases, "production": PRODUCTION, "methods": methods},
                     ensure_ascii=False))
    sys.exit(int(not all(case["ok"] for case in cases)))
