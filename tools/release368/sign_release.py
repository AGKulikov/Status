#!/usr/bin/env python3
"""Sign frozen CI artifacts locally, verify all three APKs and create key-free handoffs."""
import argparse
import gzip
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]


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
    for key in ("previousNatro", "previousNavigator", "navigatorPackagingBaseline", "previousMusic", "musicPackagingBaseline"):
        record = pins[key]
        refs[key] = a.references / record["filename"]
        require(sha(refs[key]) == record["sha256"], "Unpinned reference: " + key)
    common = ["--source", a.source, "--tree", a.tree, "--orchestrator", a.orchestrator, "--run", a.run]
    def call(tool, *args):
        subprocess.run([sys.executable, str(ROOT / "tools" / tool), *map(str, args)], check=True)
    for name in ("apksigner", "aapt", "zipalign"):
        (a.sdk / name).chmod(0o755)
    linked = a.candidate / "tools"
    if not linked.exists():
        linked.symlink_to(a.sdk, target_is_directory=True)
    require(linked.resolve() == a.sdk, "Candidate tools differ from the verified SDK artifact")
    call("sign_natro_candidate.py", "--candidate", a.candidate, "--previous-apk", refs["previousNatro"],
         "--keystore", a.keystore, "--password-file", a.password_file, "--source-commit", a.source,
         "--source-tree", a.tree, "--version", "3.6.8", "--version-code", "208021401", "--output", a.output)
    call("navigation_startup_candidate.py", "sign", "--version", "3.6.8", "--candidate", a.candidate,
         "--baseline", refs["navigatorPackagingBaseline"], "--previous-apk", refs["previousNavigator"],
         "--sdk", a.sdk, "--keystore", a.keystore, "--password-file", a.password_file,
         "--source-commit", a.source, "--source-tree", a.tree, "--run", a.run, "--output", a.output)
    call("build_alice_focus_tool.py")
    music = json.loads((a.candidate / "music-candidate.json").read_text())
    require(all(music.get(k) == v for k, v in dict(sourceCommit=a.source, sourceTree=a.tree,
                orchestratorCommit=a.orchestrator, ciRunId=a.run).items()), "Music provenance mismatch")
    with tempfile.TemporaryDirectory(prefix="natro368-music-sign-") as tmp:
        music_out = Path(tmp) / "signed"
        call("sign_music_provenance_candidate.py", "--baseline-apk", refs["musicPackagingBaseline"],
             "--previous-apk", refs["previousMusic"],
             "--dex", a.candidate / "music-classes7.dex", "--dex-sha256", music["dexSha256"],
             "--tool-dir", ROOT / "build/alice-focus-tool", "--sdk", a.sdk,
             "--keystore", a.keystore, "--password-file", a.password_file, "--output", music_out,
             "--source-commit", a.source, "--source-tree", a.tree, "--ci-run", a.run)
        for name in ("Yandex-Music-2026.10.2-Natro-6-signed.apk", "music-release-report.json", "music-signature-verification.txt"):
            shutil.copy2(music_out / name, a.output / name)
    names = [("natro", "Natro-3.6.8", "signing-handoff.json", "natro-v3.6.8"),
             ("navigator", "Navigator-30.3.0-Natro-3.6.8", "navigator-signing-handoff.json", "natro-v3.6.8"),
             ("music", "Yandex-Music-2026.10.2-Natro-6", "music-signing-handoff.json", "natro-music-v6")]
    for app, base, handoff, tag in names:
        options = ["--paired"] if app == "navigator" else []
        call("create_update_manifest.py", a.output / (base + "-signed.apk"), "--app", app, "--tag", tag,
             "--apksigner", a.sdk / "apksigner", "--aapt", a.sdk / "aapt", "--output", a.output / (app + "-update.json"), *options)
        patch = a.output / handoff
        call("apk_signature_handoff.py", "create", "--unsigned", a.candidate / (base + "-unsigned.apk"),
             "--signed", a.output / (base + "-signed.apk"), "--patch", patch)
        (a.output / (handoff + ".gz")).write_bytes(gzip.compress(patch.read_bytes(), mtime=0))
        with tempfile.TemporaryDirectory(prefix="natro368-handoff-") as tmp:
            restored = Path(tmp) / "restored.apk"
            call("apk_signature_handoff.py", "apply", "--unsigned", a.candidate / (base + "-unsigned.apk"),
                 "--patch", patch, "--output", restored)
            require(sha(restored) == sha(a.output / (base + "-signed.apk")), "Handoff byte reconstruction differs")
    call("verify_offline_release_handoff.py", "--candidate", a.candidate, "--tools", a.sdk, "--release", a.output,
         "--source", a.source, "--tree", a.tree, "--run", a.run,
         "--signed-sha256", sha(a.output / "Natro-3.6.8-signed.apk"))
    call("release368/music_candidate.py", "verify", "--candidate", a.candidate, "--release", a.output,
         "--previous", refs["previousMusic"], "--baseline", refs["musicPackagingBaseline"],
         "--tool-dir", ROOT / "build/alice-focus-tool", "--sdk", a.sdk, *common)
    call("release368/template/.github/scripts/verify_release_summary_368.py", "--candidate", a.candidate,
         "--release", a.output, "--summary", a.output / "verification-summary.json", "--write", *common)
    print("Three signed APKs, verified manifests and key-free byte-exact handoffs ready:", a.output)


if __name__ == "__main__":
    main()
