"""Compile isolated Android Pie timeout and callback paths against in-memory fakes."""
import re
import subprocess
import sys
import tempfile
from pathlib import Path
from run import BASE, REV, read


def blocks(repo):
    def lines(name, lo, hi):
        return "\n".join(read(repo, name).splitlines()[lo-1:hi])

    yield lines("stack/include/gatt_api.h", 54, 54)
    yield lines("stack/include/l2cdefs.h", 126, 126)
    yield lines("stack/l2cap/l2c_int.h", 71, 71)
    yield lines("stack/l2cap/l2c_ble.cc", 56, 88)
    yield lines("stack/l2cap/l2c_link.cc", 502, 600)
    yield lines("bta/gatt/bta_gattc_int.h", 41, 64)
    yield lines("bta/gatt/bta_gattc_int.h", 188, 194)
    yield lines("bta/gatt/bta_gattc_act.cc", 337, 347)
    yield lines("bta/gatt/bta_gattc_act.cc", 1035, 1062)
    main = "bta/gatt/bta_gattc_main.cc"
    actions = lines(main, 72, 97)
    for name in re.findall(r"^\s+(bta_gattc_\w+)[, ]", actions, re.M):
        if name not in ("bta_gattc_open_fail", "bta_gattc_close"):
            yield f"void {name}(tBTA_GATTC_CLCB*, tBTA_GATTC_DATA*) {{ std::abort(); }}"
    yield lines(main, 39, 274)
    yield lines(main, 299, 353)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as tmp:
        dest = Path(tmp)
        (dest / "failure.inc").write_text("\n".join(blocks(Path(sys.argv[1]))) + "\n")
        subprocess.run(["g++", "-std=c++17", "-Wall", "-Wextra", "-Werror",
                        "-I", tmp, str(BASE / "timeout.cpp"), "-o", str(dest / "timeout")], check=True)
        print("AOSP", REV, flush=True)
        subprocess.run([str(dest / "timeout")], check=True)
