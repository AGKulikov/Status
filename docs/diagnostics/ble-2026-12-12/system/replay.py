"""Offline KX11 August cross-check. Emits counts and record numbers, no peer IDs or payloads."""
from collections import Counter
import hashlib
from pathlib import Path
import re
import struct
import sys
import tarfile

APK = "e16dd214f4967d8870d54d08c6d8b483cbf68286dcbbb695605ccce6faf93f95"
WANTED = {"Bluetooth.apk", "dumpsys_bluetooth_manager.txt", "logcat_bluetooth_slice.txt",
          "discovered_bluetooth_vendor_native_libs.txt", "btsnoop_hci.log.last", "bt_stack.conf"}


def require(ok, label):
    if not ok:
        raise ValueError(label)


def records(data):
    require(data[:16] == b"btsnoop\0" + struct.pack(">II", 1, 1002), "not H4")
    offset = 16
    number = 0
    while offset < len(data):
        _, length, flags, _, clock = struct.unpack_from(">4IQ", data, offset)
        offset += 24
        number += 1
        require(offset + length <= len(data), "truncated capture")
        yield number, clock, flags & 1, data[offset:offset+length]
        offset += length


def inspect_hci(data, dump, peers):
    # Use the same archive's system device label. It cannot identify an Android client.
    labels = re.findall(rb"(?i)\b((?:[a-f0-9]{2}:){5}[a-f0-9]{2})\s*\[\s*"
                        rb"(?:BR/EDR|DUAL|LE)\s*\]\s*iphone", dump)
    require(len(labels) == 1, "unexpected bonded device inventory")
    target = bytes.fromhex(labels[0].decode().replace(":", ""))[::-1]
    peers.add(target)
    pending, live, write = None, None, None
    classic, resolution, in_list, update = None, None, None, None
    outcome = Counter()
    count = 0
    for count, stamp, incoming, p in records(data):
        if incoming and p[:2] == b"\x04\x03" and p[3] == 0 and p[6:12] == target and p[12] == 1:
            classic = p[4:6]
            print("Classic ACL open", count)
        if incoming and p[:2] == b"\x04\x05" and p[3] == 0 and p[4:6] == classic:
            classic = None
            print("Classic ACL closed", count)
        # Read only opcodes, identity match and enable flag. Never decode key fields.
        if not incoming and p[:1] == b"\x01":
            op = int.from_bytes(p[1:3], "little")
            if op in (0x2029, 0x202d) or (op in (0x2027, 0x2028) and p[5:11] == target):
                require(update is None, "overlapping resolving list updates")
                update = op, count, (p[4] if op == 0x202d else None)
        if incoming and update and p[:2] == b"\x04\x0e" and int.from_bytes(p[4:6], "little") == update[0]:
            require(p[6] == 0, "resolution command failed")
            op, request, enabled = update
            if op == 0x202d:
                resolution = enabled
            else:
                in_list = (op == 0x2027)
            print("resolution", hex(op), request, count, "listed", in_list, "enabled", resolution)
            update = None
        if not incoming and p[:3] == b"\x01\x0d\x20":
            require(pending is None, "ambiguous overlapping creation")
            if p[8] == 0 and p[10:16] == target:
                pending = dict(create=count, start=stamp, kind=p[9], classic=classic,
                               listed=in_list, enabled=resolution)
                outcome["starts"] += 1
        elif pending and incoming and p[:2] == b"\x04\x0f" and p[5:7] == b"\x0d\x20":
            require(p[3] == 0, "controller rejected command")
            pending["accepted"] = count
        elif pending and not incoming and p[:3] == b"\x01\x0e\x20":
            pending.update(cancel=count, delta=stamp-pending["start"])
        elif pending and incoming and p[:2] == b"\x04\x0e" and p[4:6] == b"\x0e\x20":
            require(p[6] == 0 and "cancel" in pending, "cancel not accepted")
            pending["ack"] = count
        elif pending and incoming and p[:2] == b"\x04\x3e" and p[3] in (1, 10):
            require("accepted" in pending, "unconfirmed create")
            if p[4] == 2 and "ack" in pending:
                delay = pending["delta"]
                print("cancel", pending["create"], pending["cancel"], pending["ack"], count, delay, "us")
                outcome["cancelled"] += 1
                if pending["classic"] is not None and pending["classic"] == classic:
                    outcome["cancelled_with_classic"] += 1
                if pending["kind"] == 0 and pending["listed"] is False:
                    outcome["cancelled_public_empty"] += 1
                if 29_900_000 <= delay <= 30_100_000:
                    outcome["about30"] += 1
            elif p[4] == 0 and p[9:15] == target and p[7] == 0:
                live = int.from_bytes(p[5:7], "little")
                print("connected", pending["create"], count, stamp-pending["start"], "us")
                outcome["connected"] += 1
                if (pending["kind"] == 2 and pending["listed"] and pending["enabled"] == 1
                        and p[3] == 10 and p[8] == 2 and any(p[21:27])):
                    outcome["resolved_connection"] += 1
            else:
                raise ValueError("unmatched LE event")
            pending = None
        elif live is not None and p[:2] == b"\x04\x05" and int.from_bytes(p[4:6], "little") == live:
            live, write = None, None
        elif (live is not None and len(p) >= 14 and p[0] == 2
              and int.from_bytes(p[1:3], "little") & 4095 == live
              and p[2] & 0x30 != 0x10 and p[7:9] == b"\x04\x00"):
            if not incoming and p[9] == 0x12:
                write = count, p[10:12]
            elif incoming and p[9] == 0x13:
                write = None
            elif incoming and write and p[9:11] == b"\x01\x12" and p[11:13] == write[1]:
                print("ATT write error", write[0], count, p[13])
                outcome["invalid_handle"] += int(p[13] == 1)
                write = None
    if pending:
        print("incomplete", pending["create"], "end", count)
        outcome["incomplete"] += 1
    return count, outcome


def inspect_archive(path, peers):
    selected, libs = {}, []
    with tarfile.open(path, "r|gz") as archive:
        for member in archive:
            if not member.isfile():
                continue
            name = Path(member.name).name
            if name.endswith(".so"):
                libs.append(name)
            if name in WANTED:
                require(name not in selected and member.size < 100_000_000, "unexpected member")
                selected[name] = archive.extractfile(member).read()
    require(hashlib.sha256(selected["Bluetooth.apk"]).hexdigest() == APK, "unrecognized APK")
    listed = selected["discovered_bluetooth_vendor_native_libs.txt"].splitlines()
    require(len(listed) == 12 and libs == ["libbluetooth-binder.so"], "library inventory changed")
    require(b"/system/lib64/libbluetooth.so" in listed and b"/system/lib64/libbluetooth_jni.so" in listed,
            "missing names in discovery")
    log = selected["logcat_bluetooth_slice.txt"]
    hits = re.findall(rb"(?i)\b(?:status|reason|err(?:or)?|result)[_ =:]+(?:0x0*85|133)\b", log)
    data = selected.get("btsnoop_hci.log.last")
    print(path.name.split("_")[-1].split(".")[0], "libs", len(libs), "/", len(listed))
    count, stats = inspect_hci(data, selected["dumpsys_bluetooth_manager.txt"], peers) if data else (0, Counter())
    return stats + Counter(archives=1, lines=log.count(b"\n"), text_hits=len(hits),
                           traces=int(bool(data)), records=count)


if __name__ == "__main__":
    if len(sys.argv) < 2:
        raise SystemExit("Pass the six original KX11_Bluetooth_Collect_*.tar.gz files")
    peers = set()
    total = sum((inspect_archive(path, peers) for path in sorted(map(Path, sys.argv[1:]))), Counter())
    require(len(peers) == 1, "peer identity differs between HCI archives")
    print(dict(total), "status/reason matches", total["text_hits"])
    require(total == Counter(archives=6, lines=248366, traces=3, records=144934, starts=12,
                             cancelled=10, cancelled_public_empty=10, cancelled_with_classic=10,
                             resolved_connection=1, about30=9, incomplete=1, connected=1, invalid_handle=1),
            "different corpus or result")
