#!/usr/bin/env python3
"""Run the exact new Android migration test body against baseline/current production.

This portable replay replaces only Robolectric's cache-directory lookup. It uses
real org.json, JUnit assertions, BackupFiles and BackupPreferencesXml; the full
Android/Robolectric CI and physical restore remain separate acceptance gates.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile

CASE = "restores378AndOlderDefaultsOn379WithoutMutatingRejectedSnapshots"
SOURCE = "app/src/main/java/dezz/status/widget/backup/BackupDefaultsMigration.java"
TEST = "app/src/test/java/dezz/status/widget/backup/BackupDefaultsMigrationTest.java"


def sha(data):
    return hashlib.sha256(data).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", type=Path, required=True)
    parser.add_argument("--json-jar", type=Path, required=True)
    parser.add_argument("--junit-jar", type=Path, required=True)
    parser.add_argument("--base", default="09fde4549071e0aa2412508d48a818a2c9477728")
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    repo = args.repo.resolve()
    test = (repo / TEST).read_text()
    marker = "    @Test public void " + CASE + "() throws Exception {"
    start = test.index(marker)
    end = test.index("    @Test public void ", start + len(marker))
    method = test[start:end]
    historical = subprocess.check_output(["git", "show", args.base + ":" + TEST], cwd=repo).decode()
    if test[:start] + test[end:] != historical:
        raise AssertionError("Historical Android test bytes changed")
    body = method.replace("    @Test public void ", "    public void ", 1)
    original_lookup = "RuntimeEnvironment.getApplication().getCacheDir()"
    if body.count(original_lookup) != 3:
        raise AssertionError("Unexpected Android test environment shape")
    body = body.replace(original_lookup, "cache")
    harness = (
        "package dezz.status.widget.backup;\n"
        "import java.io.*;import java.util.*;import org.json.JSONObject;\n"
        "import static org.junit.Assert.*;\n"
        "public final class Migration379Replay {\n"
        "  static File cache;\n" + body +
        "  public static void main(String[] args) throws Exception {\n"
        "    cache = new File(args[0]);\n"
        "    new Migration379Replay()." + CASE + "();\n"
        "    System.out.println(\"PASS: actual new379 test body; 77 source versions335..411, "
        "same412, reject334/413/schema mismatch; explicit/effective/unknown values "
        "and rejected bytes preserved\");\n"
        "  }\n}\n"
    )
    baseline = subprocess.check_output(["git", "show", args.base + ":" + SOURCE], cwd=repo)
    current = (repo / SOURCE).read_bytes()
    cp = os.pathsep.join(str(p.resolve()) for p in (args.json_jar, args.junit_jar))
    result = {
        "baseCommit": args.base,
        "case": CASE,
        "sourceSha256": sha(current),
        "baselineSourceSha256": sha(baseline),
        "testSha256": sha(test.encode()),
        "harnessSha256": sha(harness.encode()),
        "historicalTestMethodsByteIdentical": True,
        "jsonJarSha256": sha(args.json_jar.read_bytes()),
        "junitJarSha256": sha(args.junit_jar.read_bytes()),
        "limits": "Portable exact new test body and production XML/JSON/files; full Android CI and FIELD separate.",
    }
    for label, source in (("baseline", baseline), ("current", current)):
        with tempfile.TemporaryDirectory(prefix="migration379-") as tmp:
            root = Path(tmp)
            (root / "BackupDefaultsMigration.java").write_bytes(source)
            (root / "Migration379Replay.java").write_text(harness)
            command = ["java", "com.sun.tools.javac.Main", "-cp", cp, "-d", tmp,
                       str(root / "Migration379Replay.java"), str(root / "BackupDefaultsMigration.java")]
            command += [str(repo / "app/src/main/java/dezz/status/widget/backup" / (name + ".java"))
                        for name in ("BackupFiles", "BackupPreferencesXml")]
            build = subprocess.run(command, capture_output=True, text=True, timeout=60)
            if build.returncode:
                raise AssertionError("Compilation failed: " + build.stderr)
            run = subprocess.run(["java", "-cp", tmp + os.pathsep + cp,
                                  "dezz.status.widget.backup.Migration379Replay", str(root / "cache")],
                                 capture_output=True, text=True, timeout=60)
            result[label] = {"exitCode": run.returncode, "stdout": run.stdout.strip(),
                             "stderr": run.stderr.strip()}
    result["baseline"]["expectedFailure"] = result["baseline"]["exitCode"] != 0 and (
        "Для этой версии копии ещё нет миграции" in result["baseline"]["stderr"])
    result["pass"] = result["baseline"]["expectedFailure"] and result["current"]["exitCode"] == 0
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n")
    print(json.dumps({"pass": result["pass"], "baselineExpectedFailure": result["baseline"]["expectedFailure"],
                      "currentExitCode": result["current"]["exitCode"], "output": str(args.output)}))
    if not result["pass"]:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
