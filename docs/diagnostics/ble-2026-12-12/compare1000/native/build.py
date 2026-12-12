"""Build the experiment from a local system/bt Git checkout, without network access."""
import argparse
from functools import lru_cache
from pathlib import Path
import re
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
LAB = HERE.parents[1]
sys.path.insert(0, str(LAB / "address" / "native"))
from run import REV, read


def generate(repo, target):
    @lru_cache(maxsize=None)
    def source(path):
        return read(repo, path).splitlines()

    def block(path, start, end):
        return "\n".join(source(path)[start - 1:end])

    def fixture(path, before):
        # Reuse the two previously tested fake environments, omitting their drivers.
        pre, _ = (LAB / path).read_text().split(before, 1)
        return pre

    def write(name, *pieces):
        (target / name).write_text("\n".join(pieces) + "\n")

    assert REV == "c14502c0076a552f1cd9b0ab4ca6dd13991e96a5"
    write("link.inc",
          fixture("reuse/link.cpp", '#include "gatt.inc"'),
          block("stack/gatt/gatt_int.h", 35, 36),
          block("stack/gatt/gatt_int.h", 228, 232),
          block("stack/gatt/gatt_main.cc", 194, 210),
          block("stack/gatt/gatt_main.cc", 349, 394),
          block("stack/gatt/gatt_api.cc", 1103, 1130),
          block("stack/gatt/gatt_api.cc", 1271, 1284))
    write("alarm.inc",
          fixture("address/native/timeout.cpp", "using tGATT_IF="),
          block("stack/include/l2cdefs.h", 126, 126),
          block("stack/l2cap/l2c_int.h", 71, 71),
          block("stack/l2cap/l2c_ble.cc", 56, 88),
          block("stack/l2cap/l2c_link.cc", 502, 600))

    main = "bta/gatt/bta_gattc_main.cc"
    actions = re.findall(r"^\s+(bta_gattc_\w+)[, ]", block(main, 72, 97), re.M)
    implemented = {"bta_gattc_open", "bta_gattc_open_fail", "bta_gattc_conn"}
    assert implemented.issubset(actions)
    stubs = [f"void {action}(tBTA_GATTC_CLCB*, tBTA_GATTC_DATA*) {{ std::abort(); }}"
             for action in actions if action not in implemented]
    action_file = "bta/gatt/bta_gattc_act.cc"
    write("bta.inc",
          block("stack/include/gatt_api.h", 29, 29),
          block("stack/include/gatt_api.h", 54, 54),
          block("stack/include/gatt_api.h", 146, 146),
          block("bta/gatt/bta_gattc_int.h", 41, 64),
          block("bta/gatt/bta_gattc_int.h", 188, 194),
          *stubs,
          block(action_file, 337, 372),
          block(action_file, 459, 510),
          block(action_file, 1035, 1062),
          block(main, 39, 274),
          block(main, 299, 353))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("system_bt", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        generate(args.system_bt, Path(tmp))
        subprocess.run(["g++", "-std=c++17", "-Wall", "-Wextra", "-Werror",
                        "-I", tmp, str(HERE / "native.cpp"), "-o", str(args.output)],
                       check=True)


if __name__ == "__main__":
    main()
