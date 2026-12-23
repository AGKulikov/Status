#!/usr/bin/env python3
"""Sign frozen CI artifacts locally, verify both APKs and create key-free handoffs."""
import argparse
import gzip
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]


def check_candidate(app, navigator, pins, source, tree, orchestrator, run):
    """Bind the requested run and the published 4.1.0 predecessor before signing either APK."""
    common = dict(sourceCommit=source, sourceTree=tree, ciRunId=str(run))
    expected_app = dict(common, package="ru.natro.statuswidget", versionName="4.1.1",
                        versionCode=208021444, orchestratorCommit=orchestrator,
                        navigator=dict(pairRequired=True, versionName="30.3.0 Natro 4.1.1",
                                       versionCode=739564688))
    expected_nav = dict(common, package="ru.yandex.yandexnavi", versionName="30.3.0 Natro 4.1.1",
                        versionCode=739564688, pairVersion="4.1.1",
                        previousVersionName="30.3.0 Natro 4.1.0", previousVersionCode=739564687,
                        previousSha256=pins["previousNavigator"]["sha256"],
                        packagingBaseline=dict(versionName="30.3.0 Natro 3.5.8", versionCode=739564639,
                                               sha256=pins["navigatorPackagingBaseline"]["sha256"]))
    for record, expected in ((app, expected_app), (navigator, expected_nav)):
        for key, value in expected.items():
            if record.get(key) != value:
                raise ValueError("Incorrect candidate identity: " + key)
    if "stagingReference" in navigator or app.get("helperChanged") is not False or app.get("standalone") is not True:
        raise ValueError("Unexpected release composition or staging reference")


def main():
    p = argparse.ArgumentParser(description=__doc__)
    for name in ("candidate", "sdk", "references", "keystore", "password-file", "output"):
        p.add_argument("--" + name, type=Path, required=True)
    for name in ("source", "tree", "orchestrator", "run"):
        p.add_argument("--" + name, required=True)
    a = p.parse_args()
    for name in ("candidate", "sdk", "references", "keystore", "password_file", "output"):
        setattr(a, name, getattr(a, name).resolve())
    def require(ok, message):
        if not ok:
            raise ValueError(message)
    def git(*args):
        return subprocess.check_output(["git", "-C", str(ROOT), *args], text=True).strip()
    require(git("rev-parse", "HEAD") == a.source and git("rev-parse", "HEAD^{tree}") == a.tree,
            "Use a checkout of the exact reviewed CI source/tree")
    require(not git("status", "--porcelain", "--untracked-files=no"), "Tracked source changes remain")
    require(not a.output.exists(), "Use a fresh release output directory")
    for path in (a.keystore, a.password_file):
        require(path.is_file() and not path.is_relative_to(ROOT), "Signing material must remain outside the repository")
    pins = json.loads((HERE / "inputs.json").read_text())
    def sha(path):
        with path.open("rb") as f:
            h = hashlib.sha256()
            for part in iter(lambda: f.read(1024 * 1024), b""):
                h.update(part)
            return h.hexdigest()
    refs = {}
    for key in ("previousNatro", "previousNavigator", "navigatorPackagingBaseline"):
        record = pins[key]
        refs[key] = a.references / record["filename"]
        require(sha(refs[key]) == record["sha256"], "Unpinned reference: " + key)
    check_candidate(json.loads((a.candidate / "candidate.json").read_text()),
                    json.loads((a.candidate / "navigator-candidate.json").read_text()),
                    pins, a.source, a.tree, a.orchestrator, a.run)
    common = ["--source", a.source, "--tree", a.tree, "--orchestrator", a.orchestrator, "--run", a.run]
    def call(tool, *args):
        subprocess.run([sys.executable, str(ROOT / "tools" / tool), *map(str, args)], check=True)
    call("verify_route_event_api.py", refs["previousNavigator"])
    call("release411/verify_release_summary_411.py", "--check-android", a.candidate / "test-results")
    with tempfile.TemporaryDirectory(prefix="natro411-pair-") as work:
        report = Path(work) / "pair.json"
        call("verify_map_protected_pair.py", "--natro", a.candidate / "Natro-4.1.1-unsigned.apk",
             "--navigator", a.candidate / "Navigator-30.3.0-Natro-4.1.1-unsigned.apk", "--output", report)
        require(json.loads(report.read_text()) == json.loads(
                (a.candidate / "map-protected-pair-verification.json").read_text()),
                "Actual unsigned IPC pair differs from CI verification")
    for name in ("apksigner", "aapt", "zipalign"):
        (a.sdk / name).chmod(0o755)
    linked = a.candidate / "tools"
    if not linked.exists():
        linked.symlink_to(a.sdk, target_is_directory=True)
    require(linked.resolve() == a.sdk, "Candidate tools differ from the verified SDK artifact")
    call("sign_natro_candidate.py", "--candidate", a.candidate, "--previous-apk", refs["previousNatro"],
         "--keystore", a.keystore, "--password-file", a.password_file, "--source-commit", a.source,
         "--source-tree", a.tree, "--version", "4.1.1", "--version-code", "208021444", "--output", a.output)
    call("navigation_startup_candidate.py", "sign", "--version", "4.1.1", "--candidate", a.candidate,
         "--baseline", refs["navigatorPackagingBaseline"], "--previous-apk", refs["previousNavigator"],
         "--sdk", a.sdk, "--keystore", a.keystore, "--password-file", a.password_file,
         "--source-commit", a.source, "--source-tree", a.tree, "--run", a.run, "--output", a.output)
    call("navigation_startup_candidate.py", "verify", "--version", "4.1.1", "--candidate", a.candidate,
         "--baseline", refs["navigatorPackagingBaseline"], "--previous-apk", refs["previousNavigator"],
         "--sdk", a.sdk, "--source-commit", a.source, "--source-tree", a.tree, "--run", a.run, "--output", a.output)
    call("verify_map_protected_pair.py", "--natro", a.output / "Natro-4.1.1-signed.apk",
         "--navigator", a.output / "Navigator-30.3.0-Natro-4.1.1-signed.apk",
         "--output", a.output / "map-protected-pair-verification.json")
    names = [("natro", "Natro-4.1.1", "signing-handoff.json", "natro-v4.1.1"),
             ("navigator", "Navigator-30.3.0-Natro-4.1.1", "navigator-signing-handoff.json", "natro-v4.1.1")]
    for app, base, handoff, tag in names:
        options = ["--paired"] if app == "navigator" else []
        call("create_update_manifest.py", a.output / (base + "-signed.apk"), "--app", app, "--tag", tag,
             "--apksigner", a.sdk / "apksigner", "--aapt", a.sdk / "aapt", "--output", a.output / (app + "-update.json"), *options)
        patch = a.output / handoff
        call("apk_signature_handoff.py", "create", "--unsigned", a.candidate / (base + "-unsigned.apk"),
             "--signed", a.output / (base + "-signed.apk"), "--patch", patch)
        (a.output / (handoff + ".gz")).write_bytes(gzip.compress(patch.read_bytes(), mtime=0))
        with tempfile.TemporaryDirectory(prefix="natro411-handoff-") as tmp:
            restored = Path(tmp) / "restored.apk"
            call("apk_signature_handoff.py", "apply", "--unsigned", a.candidate / (base + "-unsigned.apk"),
                 "--patch", patch, "--output", restored)
            require(sha(restored) == sha(a.output / (base + "-signed.apk")), "Handoff byte reconstruction differs")
    call("verify_offline_release_handoff.py", "--candidate", a.candidate, "--tools", a.sdk, "--release", a.output,
         "--source", a.source, "--tree", a.tree, "--run", a.run,
         "--signed-sha256", sha(a.output / "Natro-4.1.1-signed.apk"))
    call("release411/verify_release_summary_411.py", "--candidate", a.candidate,
         "--release", a.output, "--summary", a.output / "verification-summary.json", "--write", *common)
    print("Two signed APKs, verified manifests and key-free byte-exact handoffs ready:", a.output)


if __name__ == "__main__":
    main()
