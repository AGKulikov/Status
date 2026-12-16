"""Build and independently re-open the unsigned iPhone test package."""
import argparse
import hashlib
import json
from pathlib import Path
import plistlib
import stat
from struct import unpack_from
import zipfile

from icon import icon
from link import CONTRACTS, FOUNDATION, UIKIT, OBJC, SYSTEM, FRAMEWORKS

NAME = "NatroInstallTest"
ROOT = f"Payload/{NAME}.app/"
FILES = {"Info.plist", "PkgInfo", NAME, "Icon60@2x.png", "Icon60@3x.png"}
HERE = Path(__file__).resolve().parent


def require(condition, message):
    if not condition:
        raise ValueError(message)


def string(raw, offset):
    return raw[offset:raw.index(b"\0", offset)].decode("ascii")


def inspect_binary(data):
    # Thin Mach-O, little endian ARM64, executable, PIE. No simulators or signatures.
    magic, cpu, subtype, kind, count, size, flags, _ = unpack_from("<8I", data)
    require((magic, cpu, subtype, kind) == (0xfeedfacf, 0x100000c, 0, 2), "expected arm64 executable")
    require(flags & 0x200000 and flags & 0x80, "expected PIE and two-level namespace")
    require(0 < count < 128 and 32 + size <= len(data), "invalid command list")
    imports, segments, sections = [], set(), []
    sym = entry = version = dyld = None
    cursor = 32
    for _ in range(count):
        cmd, length = unpack_from("<II", data, cursor)
        require(length >= 8 and length % 8 == 0 and cursor + length <= 32 + size, "bad load command")
        chunk = data[cursor:cursor+length]
        if cmd == 0x19:  # LC_SEGMENT_64
            segment = string(chunk, 8)
            segments.add(segment)
            offset, nbytes = unpack_from("<QQ", chunk, 40)
            require(offset + nbytes <= len(data), "segment beyond EOF")
            for i in range(unpack_from("<I", chunk, 64)[0]):
                at = 72 + i*80
                section = chunk[at:at+16].rstrip(b"\0").decode("ascii")
                n, start = unpack_from("<QI", chunk, at+40)
                sections.append((section, start, n))
        elif cmd == 0x80000028:  # LC_MAIN
            entry = unpack_from("<Q", chunk, 8)[0]
        elif cmd == 0x32:  # LC_BUILD_VERSION
            platform, minimum, sdk = unpack_from("<III", chunk, 8)
            require(platform == 2 and minimum == 0x0f0000 and sdk >= minimum, "iOS device 15.0 required")
            version = minimum
        elif cmd == 0x0c:
            imports.append(string(chunk, unpack_from("<I", chunk, 8)[0]))
        elif cmd == 0x0e:
            dyld = string(chunk, unpack_from("<I", chunk, 8)[0])
        elif cmd == 2:
            sym = unpack_from("<IIII", chunk, 8)
        elif cmd == 0x2c:
            require(unpack_from("<I", chunk, 16)[0] == 0, "unexpected encrypted binary")
        elif cmd in (0x1d, 0x80000018, 0x8000001f, 0x80000023, 0x20):
            raise ValueError("unexpected signing or external library command")
        cursor += length
    require(cursor == 32+size and version and dyld == "/usr/lib/dyld", "incomplete commands")
    require({"__TEXT", "__DATA", "__LINKEDIT"}.issubset(segments), "missing segment")
    require(entry is not None and any(n == "__text" and s <= entry < s+l
                                       for n, s, l in sections), "missing entry point")
    allowed = set(CONTRACTS) | {FRAMEWORKS + f"{fw}.framework/{fw}"
                                for fw in ("QuartzCore", "CoreGraphics", "CoreFoundation")}
    require({UIKIT, FOUNDATION, OBJC, SYSTEM}.issubset(imports) and set(imports) <= allowed,
            f"unexpected dependencies: {imports}")
    require(sym, "no symbol table")
    start, amount, table, width = sym
    require(table + width <= len(data) and start + 16*amount <= len(data), "invalid symbol table")
    strings = data[table:table+width]
    undefined = {}
    for i in range(amount):
        index, kind, _, desc, _ = unpack_from("<IBBHQ", data, start+i*16)
        if kind == 1:
            ordinal = desc >> 8
            require(1 <= ordinal <= len(imports), "unbound dependency")
            undefined[string(strings, index)] = imports[ordinal-1]
    for key, library in [("_UIApplicationMain", UIKIT), ("_CC_SHA256", SYSTEM),
                         ("_OBJC_CLASS_$_NSBundle", FOUNDATION), ("_objc_msgSend", OBJC)]:
        require(undefined.get(key) == library, f"missing or unexpected provider: {key}")
    for value in ("NatroApp", "NatroScene", "NatroProfileScreen", "mobileprovision",
                  "scene:willConnectToSession:options:", "copyMark:", "setItems:options:"):
        require(value.encode() + b"\0" in data, f"missing {value}")
    require("Метка профиля".encode("utf-16le") in data, "missing native UI")
    return {"arch": "arm64", "platform": "iphoneos", "minimum": "15.0",
            "libraries": imports, "symbol_count": len(undefined), "entry": entry,
            "executable_sha256": hashlib.sha256(data).hexdigest()}


def package(binary, path):
    items = {
        NAME: binary.read_bytes(),
        "PkgInfo": b"APPL????",
        "Info.plist": plistlib.dumps(plistlib.loads((HERE / "Info.plist.in").read_bytes()),
                                      fmt=plistlib.FMT_BINARY),
        "Icon60@2x.png": icon(120), "Icon60@3x.png": icon(180),
    }
    with zipfile.ZipFile(path, "w", compression=zipfile.ZIP_DEFLATED) as archive:
        for key, value in items.items():
            info = zipfile.ZipInfo(ROOT + key, (2026, 1, 1, 0, 0, 0))
            info.create_system = 3
            info.external_attr = (stat.S_IFREG | (0o755 if key == NAME else 0o644)) << 16
            archive.writestr(info, value, compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)


def inspect(path):
    with zipfile.ZipFile(path) as archive:
        require(len(archive.infolist()) == len(FILES) and
                set(archive.namelist()) == {ROOT + name for name in FILES}, "invalid archive members")
        for member in archive.infolist():
            mode = member.external_attr >> 16
            require(stat.S_ISREG(mode) and bool(mode & 0o111) == (member.filename == ROOT + NAME)
                    and 0 < member.file_size <= 2**21, "invalid file size or mode")
        require(archive.testzip() is None and archive.read(ROOT + "PkgInfo") == b"APPL????", "invalid package")
        info = plistlib.loads(archive.read(ROOT + "Info.plist"))
        require(info == plistlib.loads((HERE / "Info.plist.in").read_bytes()), "bundle info changed")
        require(info["CFBundleIdentifier"] == "ru.natro.installtest"
                and info["CFBundleExecutable"] == NAME and info["CFBundleShortVersionString"] == "1.1"
                and info["CFBundleVersion"] == "2" and info["CFBundleDisplayName"] == "Natro Test"
                and info["MinimumOSVersion"] == "15.0" and info["UIDeviceFamily"] == [1], "invalid identity")
        scenes = info["UIApplicationSceneManifest"]["UISceneConfigurations"]["UIWindowSceneSessionRoleApplication"]
        require(scenes[0]["UISceneDelegateClassName"] == "NatroScene", "invalid scene manifest")
        require(all(not k.endswith("UsageDescription") for k in info)
                and "UIBackgroundModes" not in info and "CFBundleURLTypes" not in info, "invalid capabilities")
        for scale in (2, 3):
            png = archive.read(ROOT + f"Icon60@{scale}x.png")
            require(png.startswith(b"\x89PNG\r\n\x1a\n")
                    and unpack_from(">IIBB", png, 16) == (60*scale, 60*scale, 8, 2), "invalid icon")
        return {"status": "OK", "bundle": info["CFBundleIdentifier"], "version": "1.1 (2)",
                "packaging": "unsigned", "entries": len(FILES), "device_test": "OPEN",
                "length": path.stat().st_size, "sha256": hashlib.sha256(path.read_bytes()).hexdigest(),
                "binary": inspect_binary(archive.read(ROOT + NAME))}


if __name__ == "__main__":
    cli = argparse.ArgumentParser()
    cli.add_argument("--binary", type=Path)
    cli.add_argument("--ipa", type=Path, required=True)
    opts = cli.parse_args()
    if opts.binary:
        partial = opts.ipa.with_suffix(".ipa.partial")
        try:
            package(opts.binary, partial)
            inspect(partial)
            partial.replace(opts.ipa)
        finally:
            partial.unlink(missing_ok=True)
    print(json.dumps(inspect(opts.ipa), indent=2))
