"""Summarize declaration names from two known KX11 archives. No device I/O."""
import hashlib
from pathlib import Path
import re
import subprocess
import sys

PLATFORM = "ff410df2b6eb7825c31f5b3220fcb86bf495cfee9eab112c67d8c4feac3f6722"
ADAPTER = "d2ce4c7cf0c35a12622f52342cbd33d5a6ae123c837a66a0dfff5c4e15364279"
AIDL = "Lcom/ts/carplay/common/aidl/"
KEYS = re.compile(
    r"battery|charging|cellular|callsignal|signalstrength|networktype|operator|carrier|"
    r"lockstate|locked|notification|onnotify|alert|power_?updates?|communications?_?updates?|"
    r"ancs|messagetext|messagebody|messagesender", re.I)


def declarations(dx, path, digest):
    if hashlib.sha256(Path(path).read_bytes()).hexdigest() != digest:
        raise ValueError(f"Different capture: {path}")
    dump = subprocess.check_output([dx, "-f", path], text=True, errors="replace")
    classes = {}
    for block in re.split("^Class #", dump, flags=re.M)[1:]:
        desc = re.search(r"Class descriptor\s*:\s*'([^']+)'", block)
        if desc and "/carplay/" in desc[1].lower():
            classes[desc[1]] = re.findall(r"^\s+name\s*:\s*'([^']+)'", block, re.M)
    return classes


def main(dx, platform, adapter):
    sdk = declarations(dx, platform, PLATFORM)
    adapters = declarations(dx, adapter, ADAPTER)
    service = sdk[AIDL + "ICarPlayService;"]
    events = {k: v for k, v in sdk.items()
              if k.startswith(AIDL) and k.endswith("Callback;") and "$" not in k}
    counts = len(sdk), len(adapters), len(service), len(events)
    print("CarPlay classes per archive, service methods, callback interfaces:", counts)
    if counts != (265, 75, 56, 10):
        raise ValueError("Check dexdump output and input versions")
    for group in (sdk, adapters):
        for key, names in group.items():
            hits = [n for n in names if KEYS.search(n)]
            if hits:
                print(key.rsplit("/", 1)[-1], ", ".join(hits))
    print("Primary callback topics:", ", ".join(k[len(AIDL):-1] for k in events))
    print("Matched service and callback members:",
          [n for names in [service, *events.values()] for n in names if KEYS.search(n)])


if __name__ == "__main__":
    main(*sys.argv[1:])
