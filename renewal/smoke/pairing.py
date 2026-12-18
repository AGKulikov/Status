"""Optional offline test of the idevice pairing responder, never part of the Android build.

Run python3 smoke/pairing.py after bash test.sh has populated Cargo's cache.
All fixture code, including the synthetic peer's model, runs in a temporary project.
"""
from pathlib import Path
import os
import shutil
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[1]
archive = root / "build/idevice-0.1.68.crate"
if not archive.is_file():
    raise SystemExit("Missing local archive. First run bash test.sh from labs/renewal.")

with tempfile.TemporaryDirectory(prefix="renewal-pairing-") as dirname:
    scratch = Path(dirname)
    (scratch / "build").mkdir()
    shutil.copyfile(archive, scratch / "build" / archive.name)
    shutil.copyfile(root / "prepare.py", scratch / "prepare.py")
    subprocess.run([sys.executable, "prepare.py"], cwd=scratch, check=True)

    # The crate's controller normally announces a computer. Supply only the two
    # simulated phone identity fields expected by the unmodified pairing responder.
    controller = scratch / "build/idevice-0.1.68/src/remote_pairing/mod.rs"
    text = controller.read_text(encoding="utf-8")
    before = '"model": "computer-model",'
    if text.count(before) != 1:
        raise RuntimeError("Unexpected test controller in pinned idevice")
    controller.write_text(text.replace(before,
        '"model": "iPhone-test", "remotepairing_udid": "synthetic",'), encoding="utf-8")

    project = scratch / "native"
    (project / "tests").mkdir(parents=True)
    for name in ("Cargo.toml", "Cargo.lock"):
        shutil.copyfile(root / "native" / name, project / name)
    # Do not inherit another Cargo workspace if TMPDIR lives under a checkout.
    with (project / "Cargo.toml").open("a", encoding="utf-8") as manifest:
        manifest.write("\n[workspace]\n")
    shutil.copytree(root / "native/src", project / "src")
    shutil.copyfile(root / "smoke/pairing.rs", project / "tests/pairing.rs")
    env = dict(os.environ, CARGO_TARGET_DIR=str(scratch / "target"), CARGO_NET_OFFLINE="true")
    subprocess.run(["cargo", "test", "--locked", "--offline", "--test", "pairing"],
                   cwd=project, env=env, check=True)
