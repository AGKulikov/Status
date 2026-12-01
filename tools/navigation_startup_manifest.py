"""Exact Navigator startup-factory manifest boundary and bridge class checks."""
import hashlib
import re
import struct
import zlib

if __package__:
    from .patch_music_manifest import chunks
    from .sign_navigation_update_candidate import identity
    from .sign_natro_candidate import run
else:
    from patch_music_manifest import chunks
    from sign_navigation_update_candidate import identity
    from sign_natro_candidate import run

OLD_FACTORY = "androidx.core.app.CoreComponentFactory"
NEW_FACTORY = "ru.natro.navigation.NavigatorDiagnosticComponentFactory"
ANDROID_NS = "http://schemas.android.com/apk/res/android"


def _pool_strings(pool):
    count, styles, flags, start, style_start = struct.unpack_from("<5I", pool, 8)
    if styles or flags != 256 or style_start or start != 28 + 4 * count:
        raise ValueError("Unreviewed Navigator string pool")
    offsets = list(struct.unpack_from("<" + "I" * count, pool, 28))
    strings = []

    def length(pos):
        value = pool[pos]
        return ((((value & 127) << 8) | pool[pos + 1], pos + 2)
                if value & 128 else (value, pos + 1))

    for offset in offsets:
        chars, pos = length(start + offset)
        size, pos = length(pos)
        value = pool[pos:pos + size].decode("utf-8")
        if pool[pos + size] != 0 or len(value.encode("utf-16le")) // 2 != chars:
            raise ValueError("Invalid Navigator string pool value")
        strings.append(value)
    return strings, offsets, start


def patch_manifest(data, **versions):
    """Append strings; change only existing version and application factory attributes."""
    data = identity(data, **versions)
    parts = list(chunks(data))
    pool = parts[0][1]
    strings, offsets, start = _pool_strings(pool)
    index = len(strings)
    raw = NEW_FACTORY.encode("utf-8")
    blob = pool[start:]
    offsets.append(len(blob))
    blob += bytes([len(NEW_FACTORY), len(raw)]) + raw + b"\0"
    blob += b"\0" * (-len(blob) % 4)
    new_pool = (struct.pack("<HHI5I", 1, 28, 28 + 4 * (index + 1) + len(blob),
                            index + 1, 0, 256, 28 + 4 * (index + 1), 0)
                + struct.pack("<" + "I" * len(offsets), *offsets) + blob)
    result, changed = [new_pool], 0
    for kind, part in parts[1:]:
        if kind == 0x102 and strings[struct.unpack_from("<I", part, 20)[0]] == "application":
            part = bytearray(part)
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", part, 24)
            if attr_start != 20 or attr_size != 20 or len(part) != 36 + attr_count * 20:
                raise ValueError("Unreviewed application attribute layout")
            for i in range(attr_count):
                pos = 16 + attr_start + i * attr_size
                ns, name, raw_value = struct.unpack_from("<III", part, pos)
                if strings[name] != "appComponentFactory":
                    continue
                value = struct.unpack_from("<I", part, pos + 16)[0]
                if (strings[ns] != ANDROID_NS or part[pos + 15] != 3
                        or strings[value] != OLD_FACTORY or strings[raw_value] != OLD_FACTORY):
                    raise ValueError("Exact original AndroidX application factory required")
                struct.pack_into("<I", part, pos + 8, index)
                struct.pack_into("<I", part, pos + 16, index)
                changed += 1
            part = bytes(part)
        result.append(part)
    if changed != 1:
        raise ValueError("Application factory missing or duplicated")
    payload = b"".join(result)
    return struct.pack("<HHI", 3, 8, len(payload) + 8) + payload


def check_manifest_tree(before, after, *, old_code, old_name, new_code, new_name):
    """Reject every change except the three exact attributes on their exact owners."""
    quoted = lambda text: f'"{text}" (Raw: "{text}")'
    allowed = {
        "versionCode": (("manifest",), "0x0101021b", f"(type 0x10)0x{old_code:x}",
                        f"(type 0x10)0x{new_code:x}"),
        "versionName": (("manifest",), "0x0101021c", quoted(old_name), quoted(new_name)),
        "appComponentFactory": (("manifest", "application"), "0x0101057a",
                                quoted(OLD_FACTORY), quoted(NEW_FACTORY)),
    }
    owners, seen, expected = [], set(), []
    for line in before.splitlines():
        element = re.fullmatch(r"( *)E: ([^ ]+) \(line=\d+\)", line)
        if element:
            depth = len(element[1])
            while owners and owners[-1][0] >= depth:
                owners.pop()
            owners.append((depth, element[2]))
        attribute = re.fullmatch(r"( *A: android:([^ (]+)\((0x[0-9a-f]+)\)=)(.*)", line)
        if attribute and attribute[2] in allowed:
            name = attribute[2]
            owner, resource, old, new = allowed[name]
            if (name in seen or tuple(item[1] for item in owners) != owner
                    or attribute[3] != resource or attribute[4] != old):
                raise ValueError("Unexpected original manifest attribute: " + name)
            seen.add(name)
            line = attribute[1] + new
        expected.append(line)
    if seen != set(allowed) or after.splitlines() != expected:
        raise ValueError("Navigator manifest changed outside version and application factory allowlist")


def check_manifest(aapt, baseline, updated, **versions):
    before = run(aapt, "dump", "badging", baseline).stdout
    old = (f"name='ru.yandex.yandexnavi' versionCode='{versions['old_code']}' "
           f"versionName='{versions['old_name']}'")
    new = (f"name='ru.yandex.yandexnavi' versionCode='{versions['new_code']}' "
           f"versionName='{versions['new_name']}'")
    if before.count(old) != 1 or run(aapt, "dump", "badging", updated).stdout != before.replace(old, new):
        raise ValueError("Navigator identity, label, SDK or ABI changed outside the reviewed update")
    check_manifest_tree(run(aapt, "dump", "xmltree", baseline, "AndroidManifest.xml").stdout,
                        run(aapt, "dump", "xmltree", updated, "AndroidManifest.xml").stdout,
                        **versions)


def dex_class_definitions(data):
    """Read class definitions and superclass references, rather than matching DEX strings."""
    if (len(data) < 112 or data[:8] not in (b"dex\n035\0", b"dex\n037\0", b"dex\n038\0", b"dex\n039\0")
            or struct.unpack_from("<III", data, 32) != (len(data), 112, 0x12345678)
            or hashlib.sha1(data[32:]).digest() != data[12:32]
            or zlib.adler32(data[12:]) & 0xffffffff != struct.unpack_from("<I", data, 8)[0]):
        raise ValueError("Valid Android 9 compatible bridge DEX required")

    def table(header, width):
        size, offset = struct.unpack_from("<II", data, header)
        if size and (offset < 112 or offset % 4 or offset + size * width > len(data)):
            raise ValueError("Invalid bridge DEX table")
        return [offset + i * width for i in range(size)]

    string_ids, type_ids, classes = table(56, 4), table(64, 4), table(96, 32)

    def descriptor(type_index):
        if type_index >= len(type_ids):
            raise ValueError("Invalid bridge DEX type index")
        string_index = struct.unpack_from("<I", data, type_ids[type_index])[0]
        if string_index >= len(string_ids):
            raise ValueError("Invalid bridge DEX string index")
        pos = struct.unpack_from("<I", data, string_ids[string_index])[0]
        # A type descriptor has no embedded NUL; skip its bounded ULEB128 UTF-16 length.
        for _ in range(5):
            if pos >= len(data):
                raise ValueError("Invalid bridge DEX string")
            byte = data[pos]
            pos += 1
            if not byte & 128:
                break
        else:
            raise ValueError("Invalid bridge DEX string length")
        end = data.find(b"\0", pos)
        if end == -1:
            raise ValueError("Unterminated bridge DEX string")
        return data[pos:end].decode("utf-8")

    definitions = {}
    for pos in classes:
        type_index, _, superclass = struct.unpack_from("<III", data, pos)
        name = descriptor(type_index)
        if name in definitions or not name.startswith("L") or not name.endswith(";"):
            raise ValueError("Invalid or duplicate bridge DEX class definition")
        definitions[name] = None if superclass == 0xffffffff else descriptor(superclass)
    return definitions


def verify_bridge(data):
    definitions = dex_class_definitions(data)
    own = "L" + NEW_FACTORY.replace(".", "/") + ";"
    parent = "L" + OLD_FACTORY.replace(".", "/") + ";"
    if definitions.get(own) != parent:
        raise ValueError("Diagnostic factory must extend the original AndroidX CoreComponentFactory")
    if any(name.startswith("Landroidx/") for name in definitions):
        raise ValueError("Compile-only AndroidX stubs must not be packaged in the bridge")
    return dict(startupFactory=NEW_FACTORY, startupFactorySuperclass=OLD_FACTORY,
                bridgeHasNoAndroidXDefinitions=True)
