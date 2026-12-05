#!/usr/bin/env python3
"""Actual startup persistence replay on host, with synthetic data and minimal Android API stubs.

Requires a checked-JSONException Android JSON implementation, e.g.
com.vaadin.external.google:android-json:0.0.20131108.vaadin1. This tool never downloads
dependencies, reads user logs, or describes host timings as Android/KX11 measurements.
"""
from pathlib import Path
import argparse
import hashlib
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
STUBS = {
    "android/content/Context.java": "package android.content; public class Context { public Context getApplicationContext(){return this;} public java.io.File getFilesDir(){throw new UnsupportedOperationException();} }",
    "android/os/Build.java": "package android.os; public class Build {public static class VERSION {public static int SDK_INT=28;}}",
    "android/os/Process.java": "package android.os; public class Process {public static int myPid(){return 123;}}",
    "android/os/SystemClock.java": "package android.os; public class SystemClock {private static final long START=System.nanoTime(); public static long elapsedRealtime(){return (System.nanoTime()-START)/1000000L;}}",
    "androidx/annotation/NonNull.java": "package androidx.annotation; public @interface NonNull {}",
    "dezz/status/widget/BuildConfig.java": 'package dezz.status.widget; public class BuildConfig {public static final String VERSION_NAME="startup-replay";public static final int VERSION_CODE=0;}',
    "dezz/status/widget/diagnostics/CausalDiagnostics.java": 'package dezz.status.widget.diagnostics; public class CausalDiagnostics {public static void observe(String a,String b){}}',
    "dezz/status/widget/phone/AncsControllerDiagnostics.java": 'package dezz.status.widget.phone; public class AncsControllerDiagnostics {public static String processState(){return "stub";}}',
    "dezz/status/widget/phone/PhoneDeliveryDiagnostics.java": 'package dezz.status.widget.phone; public class PhoneDeliveryDiagnostics {public static String qualityState(){return "stub";}}',
}
PRODUCTION = [f"app/src/main/java/dezz/status/widget/phone/{name}.java" for name in (
    "PhoneConnectionJournal", "PhoneJournalRecords", "PhoneStartupHistory",
    "PhoneStartupWritePolicy", "PhoneIncidentBuffer", "JournalWriteQueue")]
PRODUCTION.append("app/src/main/java/dezz/status/widget/diagnostics/CompleteJournalFile.java")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--android-json-jar", required=True, type=Path)
    parser.add_argument("--mode", choices=("schedule", "overhead", "directory-race", "all"), default="all")
    args = parser.parse_args()
    jar = args.android_json_jar.resolve(strict=True)
    print("json_dependency_sha256=" + hashlib.sha256(jar.read_bytes()).hexdigest(), flush=True)
    for name in PRODUCTION:
        print(hashlib.sha256((ROOT / name).read_bytes()).hexdigest(), name, flush=True)
    with tempfile.TemporaryDirectory(prefix="natro-startup-replay-") as temporary:
        work = Path(temporary)
        sources = []
        for name, content in STUBS.items():
            target = work / "stubs" / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(content)
            sources.append(str(target))
        sources.extend(str(ROOT / name) for name in PRODUCTION)
        sources.extend(str(ROOT / "tools/tests/java" / f"PhoneStartup{kind}Replay.java")
                       for kind in ("Schedule", "Overhead", "DirectoryRace"))
        compiler = [shutil.which("javac")] if shutil.which("javac") else ["java", "com.sun.tools.javac.Main"]
        subprocess.run([*compiler, "-cp", str(jar), "-d", str(work), *sources], check=True)
        for mode, kind in (("schedule", "Schedule"), ("overhead", "Overhead"), ("directory-race", "DirectoryRace")):
            if args.mode not in (mode, "all"):
                continue
            subprocess.run(["java", "-cp", f"{work}:{jar}",
                            f"dezz.status.widget.phone.PhoneStartup{kind}Replay", str(work / mode)],
                           check=True, timeout=60)
    print("Host-only evidence; CPU estimates use measured medians, not hard time limits. "
          "Only record sizes and automatic-attempt count are bounded.", flush=True)


if __name__ == "__main__":
    main()
