"""Offline: python3 run.py /path/to/platform_system_bt (AOSP Pie git repository)."""
import argparse
import os
from pathlib import Path
import re
import subprocess
import tempfile

REV = "c14502c0076a552f1cd9b0ab4ca6dd13991e96a5"
BASE = Path(__file__).resolve().parent


def read(repo, path):
    return subprocess.check_output(
        ["git", "--no-replace-objects", "-C", str(repo), "cat-file", "blob", REV + ":" + path],
        text=True,
    )


def extract(repo):
    headers = {
        "stack/include/bt_types.h": "TRUE BLE_ADDR_PUBLIC BLE_ADDR_RANDOM",
        "internal_include/bt_target.h": "BLE_PRIVACY_SPT",
        "stack/btm/btm_ble_int_types.h": "BLE_ADDR_TYPE_ID_BIT BTM_BLE_RL_INIT BTM_PRIVACY_1_2",
        "stack/btm/btm_int_types.h": "BTM_WHITE_LIST_BIT BTM_RESOLVING_LIST_BIT",
        "stack/l2cap/l2c_int.h": "L2CAP_BLE_LINK_CONNECT_TIMEOUT_MS",
    }
    for path, names in headers.items():
        text = read(repo, path)
        for name in names.split():
            (definition,) = re.findall(r"^#define +%s +.*$" % name, text, re.M)
            yield definition
    for path, signature in (
        ("stack/btm/btm_ble_addr.cc", "bool btm_random_pseudo_to_identity_addr"),
        ("stack/btm/btm_ble_bgconn.cc", "void btm_send_hci_create_connection"),
        ("stack/l2cap/l2c_ble.cc", "bool l2cble_init_direct_conn"),
    ):
        text = read(repo, path)
        (body,) = re.findall(r"^%s\(.*?^\}$" % signature, text, re.M | re.S)
        yield body


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("repo", type=Path)
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        dest = Path(tmp)
        (dest / "pie.inc").write_text("\n".join(extract(args.repo)) + "\n")
        subprocess.run(["g++", "-std=c++17", "-Wall", "-Wextra", "-Werror",
                        "-I", tmp, str(BASE / "probe.cpp"), "-o", str(dest / "probe")],
                       check=True, env=dict(os.environ, TMPDIR=tmp))
        print("AOSP", REV, flush=True)
        subprocess.run([str(dest / "probe")], check=True)


if __name__ == "__main__":
    main()
