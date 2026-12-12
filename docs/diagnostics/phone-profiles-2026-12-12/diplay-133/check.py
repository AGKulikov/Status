"""Read-only static check against the Git objects listed in sources.json."""
import json
from pathlib import Path
import subprocess
import sys

HERE = Path(__file__).resolve().parent
SOURCES = json.loads((HERE / "sources.json").read_text())
SIGNS = (r"\b(ANCS|GATT|GATT_ERROR|GATT_FAILURE|TRANSPORT_LE)\b|BluetoothGatt|connectGatt"
         r"|onConnectionStateChange[[:space:]]*\(|android\.bluetooth\.le\.|BluetoothLe(Scanner|Advertiser)"
         r"|7905f431|9fbf120d|22eac6e9|69d1d8f3|nordicsemi")
STATUS = r"\b(133|0x0*85)\b"
CLIENT = "app/src/main/java/dezz/status/widget/phone/transport/v2/android/AndroidCentralTransportV2.java"


def git(root, *args):
    return subprocess.check_output(["git", "-C", str(root), *args], text=True)


def matches(root, sha, pattern, *paths):
    cmd = ["git", "-C", str(root), "grep", "-iIlE", pattern, sha, "--", *paths]
    p = subprocess.run(cmd, text=True, stdout=subprocess.PIPE)
    if p.returncode not in (0, 1):
        p.check_returncode()
    return sorted(line.split(":", 1)[1] for line in p.stdout.splitlines())


def main(archives, natro):
    for pattern in (SIGNS, STATUS):
        if matches(natro, "a28b318d2edb852a1b5913b5aa6eadfa6bc1084d", pattern, CLIENT) != [CLIENT]:
            raise RuntimeError("Natro positive control failed")
    print("Natro positive control: GATT and status markers found")
    for repo, refs in SOURCES.items():
        path = archives / (repo.split("/")[0] + ".git")
        for ref, sha in refs.items():
            hits = matches(path, sha, SIGNS)
            if hits:
                raise RuntimeError(f"Inspect {repo} {ref}: {hits}")
            if repo.endswith("/DiPlay-Monjaro"):
                files = git(path, "ls-tree", "-r", "--name-only", sha).splitlines()
                print(ref, "paths", len(files), "Java/Kotlin", sum(f.endswith((".java", ".kt")) for f in files))
                nums = matches(path, sha, STATUS, "*.kt", "*.java", "*.cpp", "*.h", "*.c", "*.rs")
                print("  main:", ", ".join(Path(f).name for f in nums if "/test/" not in f))
                print("  tests:", ", ".join(Path(f).name for f in nums if "/test/" in f))
        print(repo, len(refs), "refs: no GATT/ANCS markers")


if __name__ == "__main__":
    main(Path(sys.argv[1]), Path(sys.argv[2]))
