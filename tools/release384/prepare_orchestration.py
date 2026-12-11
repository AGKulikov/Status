#!/usr/bin/env python3
"""Stage a build request in a separate checkout; never commit, push or publish."""
import argparse
import json
from pathlib import Path
import re
import shutil
import subprocess

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent


def git(root, *args):
    return subprocess.check_output(["git", "-C", str(root), *args], text=True).strip()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--checkout", required=True, type=Path)
    parser.add_argument("--source", required=True)
    parser.add_argument("--tree", required=True)
    args = parser.parse_args()
    checkout = args.checkout.resolve()
    if checkout == ROOT or checkout.is_relative_to(ROOT):
        raise ValueError("Use a separate orchestration checkout outside the runtime tree")
    if not all(re.fullmatch(r"[0-9a-f]{40}", value) for value in (args.source, args.tree)):
        raise ValueError("Full source and tree SHAs are required")
    if git(ROOT, "rev-parse", "HEAD") != args.source or git(ROOT, "rev-parse", "HEAD^{tree}") != args.tree:
        raise ValueError("Runtime checkout is not the exact frozen source/tree")
    if git(ROOT, "status", "--porcelain", "--untracked-files=no"):
        raise ValueError("Freeze tracked runtime changes first")
    if Path(git(checkout, "rev-parse", "--show-toplevel")).resolve() != checkout:
        raise ValueError("Target must be the root of a separate Git checkout")
    if git(checkout, "status", "--porcelain"):
        raise ValueError("Use a clean orchestration checkout")
    baseline = json.loads((HERE / "inputs.json").read_text())["baselineOrchestration"]
    if git(checkout, "rev-parse", "HEAD") != baseline:
        raise ValueError("Orchestration baseline differs from reviewed previous publisher")
    for source in sorted((HERE / "template/.github").rglob("*")):
        if source.is_file() and source.suffix in (".py", ".yml"):
            target = checkout / ".github" / source.relative_to(HERE / "template/.github")
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(source, target)
    request = checkout / "docs/releases/3.8.4/build-input.json"
    request.parent.mkdir(parents=True, exist_ok=True)
    with request.open("x", encoding="utf-8") as out:
        out.write(json.dumps(dict(sourceCommit=args.source, sourceTree=args.tree), indent=2) + "\n")
    print("Staged build request only:", request)
    print("Review the diff, create ci/natro-3.8.4, commit and push to start the build.")


if __name__ == "__main__":
    main()
