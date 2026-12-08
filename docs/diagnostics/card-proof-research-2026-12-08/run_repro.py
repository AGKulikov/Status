#!/usr/bin/env python3
"""Run synthetic matcher research without editing the frozen production repository."""
from pathlib import Path
import hashlib
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parent
SOURCE_SHA = "b2f0a412bf1460ac0a273557262c0818a06064675421c92329eed1ed53cabb76"
source = ROOT / "StockTurnPixelMatcher.java"
if hashlib.sha256(source.read_bytes()).hexdigest() != SOURCE_SHA:
    raise SystemExit("Frozen production snapshot SHA-256 mismatch")
files = ["StockTurnPixelMatcher.java", "StockTurnPixelMatcherWitness.java",
         "MatcherIndependentReview.java", "MatcherIndependentWideReview.java",
         "MatcherWitnessReview.java", "MatcherWitnessPropertyReview.java"]
with tempfile.TemporaryDirectory(prefix="natro-matcher-research-") as out:
    subprocess.run(["java", "com.sun.tools.javac.Main", "-d", out,
                    *(str(ROOT / name) for name in files)], check=True)
    for name in ["MatcherIndependentReview", "MatcherIndependentWideReview",
                 "MatcherWitnessReview", "MatcherWitnessPropertyReview"]:
        print(name, flush=True)
        subprocess.run(["java", "-cp", out, "ru.natro.navigation." + name], check=True)
print("All synthetic research controls passed; production integration and FIELD remain OPEN.")
