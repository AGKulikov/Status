"""Compile/run independent cases against actual helper or preserved initial helper.

Run from any directory with a JDK on PATH. --initial deliberately reproduces
the initial abnormal-worker-exit failures; default checks current production.
This command prints results and does not overwrite preserved review evidence.
"""
from pathlib import Path
import argparse
import hashlib
import json
import subprocess
import tempfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
parser = argparse.ArgumentParser()
parser.add_argument("--initial", action="store_true")
args = parser.parse_args()
source = (HERE / "initial-dispatcher.java.txt" if args.initial else
          ROOT / "app/src/main/java/dezz/status/widget/launcher/NavigationChangeDispatcher.java")
source_bytes = source.read_bytes()
with tempfile.TemporaryDirectory(prefix="natro-ipc-review-") as directory:
    candidate = Path(directory) / "NavigationChangeDispatcher.java"
    candidate.write_bytes(source_bytes)
    compiled = subprocess.run(["javac", "-d", directory, str(candidate),
                               str(HERE / "IndependentNavigationDispatch.java")],
                              capture_output=True, text=True, timeout=30)
    result = compiled
    if compiled.returncode == 0:
        result = subprocess.run(["java", "-cp", directory,
                                 "dezz.status.widget.launcher.IndependentNavigationDispatch"],
                                capture_output=True, text=True, timeout=30)
    print(json.dumps({"source_sha256": hashlib.sha256(source_bytes).hexdigest(),
                      "compile_exit": compiled.returncode, "run_exit": result.returncode,
                      "stdout": result.stdout, "stderr": result.stderr}, indent=2))
    raise SystemExit(result.returncode)
