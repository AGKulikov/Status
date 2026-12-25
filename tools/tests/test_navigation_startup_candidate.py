import hashlib
from pathlib import Path
import struct
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch
import zipfile
import zlib

from tools import navigation_startup_candidate as pack
from tools import navigation_startup_manifest as manifest


def binary_manifest(factory=manifest.OLD_FACTORY, duplicate=False):
    strings = [manifest.ANDROID_NS, "manifest", "application", "versionCode", "versionName",
               pack.OLD_NAME, "appComponentFactory", factory, "provider", "name"]
    offsets, blob = [], b""
    for string in strings:
        encoded = string.encode()
        offsets.append(len(blob))
        blob += bytes([len(string), len(encoded)]) + encoded + b"\0"
    blob += b"\0" * (-len(blob) % 4)
    pool = (struct.pack("<HHI5I", 1, 28, 28 + len(strings) * 4 + len(blob), len(strings), 0,
                        256, 28 + len(strings) * 4, 0)
            + struct.pack("<" + "I" * len(strings), *offsets) + blob)

    def attr(name, kind, value):
        return struct.pack("<IIIHBBI", 0, strings.index(name), value if kind == 3 else 0xffffffff,
                           8, 0, kind, value)

    def node(name, attributes):
        return (struct.pack("<HHIII", 0x102, 16, 36 + 20 * len(attributes), 1, 0xffffffff)
                + struct.pack("<IIHHHHHH", 0xffffffff, strings.index(name), 20, 20,
                              len(attributes), 0, 0, 0) + b"".join(attributes))

    factory_attr = attr("appComponentFactory", 3, 7)
    payload = (pool + node("manifest", [attr("versionCode", 0x10, pack.OLD_CODE), attr("versionName", 3, 5)])
               + node("application", [factory_attr] * (2 if duplicate else 1))
               + node("provider", [attr("name", 3, 7)]))
    return struct.pack("<HHI", 3, 8, len(payload) + 8) + payload


def dex_fixture(definitions, extra_strings=()):
    descriptors = list(dict.fromkeys([item for pair in definitions for item in pair if item]))
    strings = descriptors + list(extra_strings)
    string_offset = 112
    type_offset = string_offset + 4 * len(strings)
    class_offset = type_offset + 4 * len(descriptors)
    data_offset = class_offset + 32 * len(definitions)
    blob, offsets = b"", []
    for string in strings:
        offsets.append(data_offset + len(blob))
        encoded = string.encode()
        assert len(encoded) < 128
        blob += bytes([len(string)]) + encoded + b"\0"
    data = bytearray(data_offset + len(blob))
    data[:8] = b"dex\n039\0"
    struct.pack_into("<III", data, 32, len(data), 112, 0x12345678)
    struct.pack_into("<II", data, 56, len(strings), string_offset)
    struct.pack_into("<II", data, 64, len(descriptors), type_offset)
    struct.pack_into("<II", data, 96, len(definitions), class_offset)
    for i, offset in enumerate(offsets):
        struct.pack_into("<I", data, string_offset + i * 4, offset)
    for i in range(len(descriptors)):
        struct.pack_into("<I", data, type_offset + i * 4, i)
    for i, (name, parent) in enumerate(definitions):
        struct.pack_into("<III", data, class_offset + i * 32, descriptors.index(name), 1,
                         0xffffffff if parent is None else descriptors.index(parent))
    data[data_offset:] = blob
    data[12:32] = hashlib.sha1(data[32:]).digest()
    struct.pack_into("<I", data, 8, zlib.adler32(data[12:]) & 0xffffffff)
    return bytes(data)


class NavigatorStartupManifestTest(unittest.TestCase):
    def trees(self):
        before = f'''N: android=http://schemas.android.com/apk/res/android
  E: manifest (line=2)
    A: android:versionCode(0x0101021b)=(type 0x10)0x{pack.OLD_CODE:x}
    A: android:versionName(0x0101021c)="{pack.OLD_NAME}" (Raw: "{pack.OLD_NAME}")
    E: uses-permission (line=9)
      A: android:name(0x01010003)="android.permission.INTERNET" (Raw: "android.permission.INTERNET")
    E: application (line=10)
      A: android:appComponentFactory(0x0101057a)="{manifest.OLD_FACTORY}" (Raw: "{manifest.OLD_FACTORY}")
      E: provider (line=11)
        A: android:name(0x01010003)="original.Provider" (Raw: "original.Provider")
        A: android:initOrder(0x0101001a)=(type 0x10)0x7fffffff
        A: android:process(0x01010011)=":passport" (Raw: ":passport")
      E: activity (line=12)
        A: android:exported(0x01010010)=(type 0x12)0xffffffff
'''
        after = (before.replace(f"0x{pack.OLD_CODE:x}", f"0x{pack.NEW_CODE:x}")
                 .replace(pack.OLD_NAME, pack.NEW_NAME).replace(manifest.OLD_FACTORY, manifest.NEW_FACTORY))
        return before, after

    def test_only_exact_three_attributes_are_allowed(self):
        before, after = self.trees()
        manifest.check_manifest_tree(before, after, **pack.VERSIONS)
        alterations = [
            after.replace("0x7fffffff", "0x7ffffffe"),
            after.replace(":passport", ":main"),
            after.replace("original.Provider", "different.Provider"),
            after.replace("android.permission.INTERNET", "android.permission.CAMERA"),
            after.replace("0xffffffff", "0x0"),
            after.replace("      E: activity (line=12)\n", ""),
            after + "      E: provider (line=13)\n",
            after.replace(manifest.NEW_FACTORY, "android.app.AppComponentFactory"),
            after.replace(pack.NEW_NAME, pack.OLD_NAME),
        ]
        for mutated in alterations:
            with self.subTest(mutated=mutated[-120:]), self.assertRaises(ValueError):
                manifest.check_manifest_tree(before, mutated, **pack.VERSIONS)

    def test_duplicate_or_wrong_owner_allowlisted_attribute_is_rejected(self):
        before, after = self.trees()
        for old, new in ((before + before.splitlines()[2] + "\n", after),
                         (before.replace("E: application", "E: service"),
                          after.replace("E: application", "E: service")),
                         (before.replace("0x0101057a", "0x0101057b"), after)):
            with self.assertRaises(ValueError):
                manifest.check_manifest_tree(old, new, **pack.VERSIONS)

    def test_binary_patch_changes_only_version_and_factory_values(self):
        before = binary_manifest()
        after = manifest.patch_manifest(before, **pack.VERSIONS)
        old_parts, new_parts = list(manifest.chunks(before)), list(manifest.chunks(after))
        old_strings, _, _ = manifest._pool_strings(old_parts[0][1])
        new_strings, _, _ = manifest._pool_strings(new_parts[0][1])
        self.assertEqual(old_strings + [pack.NEW_NAME, manifest.NEW_FACTORY], new_strings)
        self.assertEqual(old_parts[3], new_parts[3], "Provider entry must remain byte-identical")
        self.assertNotEqual(old_parts[1], new_parts[1])
        self.assertNotEqual(old_parts[2], new_parts[2])
        with self.assertRaises(ValueError):
            manifest.patch_manifest(after, **pack.VERSIONS)
        for bad in (binary_manifest("unexpected.Factory"), binary_manifest(duplicate=True)):
            with self.assertRaises(ValueError):
                manifest.patch_manifest(bad, **pack.VERSIONS)


class NavigatorStartupDexTest(unittest.TestCase):
    own = "L" + manifest.NEW_FACTORY.replace(".", "/") + ";"
    parent = "L" + manifest.OLD_FACTORY.replace(".", "/") + ";"

    def test_original_superclass_and_no_packaged_androidx_stub(self):
        valid = dex_fixture([(self.own, self.parent)])
        self.assertTrue(manifest.verify_bridge(valid)["bridgeHasNoAndroidXDefinitions"])
        bad = [
            dex_fixture([("Lru/natro/navigation/Other;", self.parent)], [self.own]),
            dex_fixture([(self.own, "Landroid/app/AppComponentFactory;")]),
            dex_fixture([(self.own, self.parent), (self.parent, "Ljava/lang/Object;")]),
            dex_fixture([(self.own, self.parent), ("Landroidx/Other;", "Ljava/lang/Object;")]),
            dex_fixture([(self.own, self.parent), (self.own, self.parent)]),
            b"dex\n040\0" + valid[8:],
            valid[:-1],
        ]
        for data in bad:
            with self.subTest(size=len(data)), self.assertRaises(ValueError):
                manifest.verify_bridge(data)


class NavigatorStartupPayloadTest(unittest.TestCase):
    def test_every_payload_entry_is_checked_and_only_two_changes_are_expected(self):
        expected_bytes = {"AndroidManifest.xml": b"exact manifest", "classes19.dex": b"tested bridge",
                          "classes.dex": b"vendor", "resources.arsc": b"resources", "assets/item": b"asset"}
        hashes = {name: hashlib.sha256(data).hexdigest() for name, data in expected_bytes.items()}
        with tempfile.TemporaryDirectory() as temporary:
            apk = Path(temporary) / "fixture.apk"

            def check(entries):
                with zipfile.ZipFile(apk, "w") as archive:
                    for name, data in entries.items():
                        archive.writestr(name, data)
                pack.check_payload(apk, hashes)

            check(expected_bytes)
            for name in expected_bytes:
                with self.subTest(name=name), self.assertRaises(ValueError):
                    check(dict(expected_bytes, **{name: b"changed"}))
            with self.assertRaises(ValueError):
                check(dict(expected_bytes, **{"classes20.dex": b"unexpected"}))
            with self.assertRaises(ValueError):
                check({name: data for name, data in expected_bytes.items() if name != "assets/item"})


class NavigatorStartupReleaseTest(unittest.TestCase):
    def args(self, **values):
        return SimpleNamespace(source_commit="a" * 40, source_tree="b" * 40, run="123", **values)

    def test_historical_default_keeps_exact_provenance_schema(self):
        self.assertEqual(pack.provenance(self.args()), {
            "sourceCommit": "a" * 40, "sourceTree": "b" * 40, "ciRunId": "123",
            "package": "ru.yandex.yandexnavi", "versionName": "30.3.0 Natro 3.6.3",
            "versionCode": 739564640, "previousVersionName": "30.3.0 Natro 3.5.8",
            "previousVersionCode": 739564639, "previousSha256": pack.BASE_SHA,
            "pairVersion": "3.6.3", "startupDiagnosticsRequireNavigatorVersion": "30.3.0 Natro 3.6.3",
        })

    def test_364_separates_packaging_baseline_from_install_over_reference(self):
        record = pack.provenance(self.args(version="3.6.4"))
        self.assertEqual(record["versionCode"], 739564641)
        self.assertEqual(record["previousVersionCode"] + 1, record["versionCode"])
        self.assertEqual(record["previousVersionName"], "30.3.0 Natro 3.6.3")
        self.assertEqual(record["previousSha256"], pack.PREVIOUS_363_SHA)
        self.assertEqual(record["packagingBaseline"], dict(
            versionName="30.3.0 Natro 3.5.8", versionCode=739564639, sha256=pack.BASE_SHA))
        self.assertNotEqual(record["previousSha256"], record["packagingBaseline"]["sha256"])
        for version in ("4.1.4", "4.1.3.0", "4.1.2.0", "4.1.1.0", "4.1.0.0", "4.01.0", "4.0.10", "4.0.9.0", "4.00.9", "3.10.0", "3.9.10", "3.8.10", "3.6.40", "", None):
            with self.subTest(version=version), self.assertRaises(ValueError):
                pack.provenance(self.args(version=version))

    def test_368_updates_exact_published_367_and_keeps_packaging_baseline(self):
        record = pack.provenance(self.args(version="3.6.8"))
        self.assertEqual(record["versionName"], "30.3.0 Natro 3.6.8")
        self.assertEqual(record["versionCode"], 739564645)
        self.assertEqual(record["previousVersionName"], "30.3.0 Natro 3.6.7")
        self.assertEqual(record["previousVersionCode"], 739564644)
        self.assertEqual(record["previousSha256"],
                         "ce66fbcc0574bfc120dd750f01f327562b2b9458cc68f7cf630c1efd4670463a")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)
        self.assertNotEqual(record["previousSha256"], record["packagingBaseline"]["sha256"])

    def test_369_rejects_absent_or_wrong_compiled_diagnostic_identity(self):
        for prefix in ("", "v=1;mod=3.6.8;format=2;role=", "v=1;mod=3.6.9;format=3;role=", "v=1;mod=3.6.9;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.6.9")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.6.9;format=2;role=",)), "3.6.9")

    def test_369_updates_exact_published_368_and_keeps_packaging_baseline(self):
        record = pack.provenance(self.args(version="3.6.9"))
        self.assertEqual(record["versionName"], "30.3.0 Natro 3.6.9")
        self.assertEqual(record["versionCode"], 739564646)
        self.assertEqual(record["previousVersionName"], "30.3.0 Natro 3.6.8")
        self.assertEqual(record["previousVersionCode"], 739564645)
        self.assertEqual(record["previousSha256"],
                         "0ead073b18c8b8933f4eda763e21000213ff88923ee1724a59d9f19b803dc131")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)
        self.assertNotEqual(record["previousSha256"], record["packagingBaseline"]["sha256"])

    def test_370_rejects_absent_or_wrong_compiled_diagnostic_identity(self):
        for prefix in ("", "v=1;mod=3.6.9;format=2;role=", "v=1;mod=3.7.0;format=2;role=", "v=1;mod=3.7.0;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.7.0")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.7.0;format=3;role=",)), "3.7.0")

    def test_370_updates_exact_published_369_and_keeps_packaging_baseline(self):
        record = pack.provenance(self.args(version="3.7.0"))
        self.assertEqual(record["versionName"], "30.3.0 Natro 3.7.0")
        self.assertEqual(record["versionCode"], 739564647)
        self.assertEqual(record["previousVersionName"], "30.3.0 Natro 3.6.9")
        self.assertEqual(record["previousVersionCode"], 739564646)
        self.assertEqual(record["previousSha256"],
                         "6b3d4ccccce9b0719b2177f9f7b78492b7250308b78c039d2687757e5b3193d7")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)
        self.assertNotEqual(record["previousSha256"], record["packagingBaseline"]["sha256"])

    def test_371_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.7.0;format=3;role=", "v=1;mod=3.7.1;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.7.1")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.7.1;format=3;role=",)), "3.7.1")
        record = pack.provenance(self.args(version="3.7.1"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.7.1", 739564648))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.7.0", 739564647))
        self.assertEqual(record["previousSha256"],
                         "4a78c13a864b212c0c1befa1a9ed4077b90390bee674f5e0e17afd552a2135ae")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_372_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.7.1;format=3;role=", "v=1;mod=3.7.2;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.7.2")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.7.2;format=3;role=",)), "3.7.2")
        record = pack.provenance(self.args(version="3.7.2"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.7.2", 739564649))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.7.1", 739564648))
        self.assertEqual(record["previousSha256"],
                         "52d9be3f428bf813d0dad36017c1b8e0c8480a16fe995cceb3fa29b5b9b01409")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_373_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.7.2;format=3;role=", "v=1;mod=3.7.3;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.7.3")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.7.3;format=3;role=",)), "3.7.3")
        record = pack.provenance(self.args(version="3.7.3"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.7.3", 739564650))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.7.2", 739564649))
        self.assertEqual(record["previousSha256"],
                         "e57c3c00cd349bda4f6ed1d7fa0acab5b4dff5d81fa4f0270896ff7aab83a0eb")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_374_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.7.3;format=3;role=", "v=1;mod=3.7.4;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.7.4")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.7.4;format=3;role=",)), "3.7.4")
        record = pack.provenance(self.args(version="3.7.4"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.7.4", 739564651))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.7.3", 739564650))
        self.assertEqual(record["previousSha256"],
                         "6a7870db31a7a56ecc17cc86acbd39bda52783a1ae00e7f3e35bd5faeff92834")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_375_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.7.4;format=3;role=", "v=1;mod=3.7.5;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.7.5")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.7.5;format=3;role=",)), "3.7.5")
        record = pack.provenance(self.args(version="3.7.5"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.7.5", 739564652))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.7.4", 739564651))
        self.assertEqual(record["previousSha256"],
                         "55760690d848c6e3f89f0242b1b6d42792e6188e1f7d1de7c5ad1195e2c131f6")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_376_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.7.5;format=3;role=", "v=1;mod=3.7.6;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.7.6")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.7.6;format=3;role=",)), "3.7.6")
        record = pack.provenance(self.args(version="3.7.6"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.7.6", 739564653))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.7.5", 739564652))
        self.assertEqual(record["previousSha256"],
                         "d5ca3b3301789b0c113f82b5dbb4c674c9aa734d3ef698770859db8e05a5d172")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_384_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.8.3;format=3;role=", "v=1;mod=3.8.4;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.8.4")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.8.4;format=3;role=",)), "3.8.4")
        record = pack.provenance(self.args(version="3.8.4"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.8.4", 739564661))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.8.3", 739564660))
        self.assertEqual(record["previousSha256"],
                         "00d4ff03de10e433d3af7cd1072b3413488e96a47509e231bd650aa8bcd28797")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_393_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.9.2;format=3;role=", "v=1;mod=3.9.3;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.9.3")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.9.3;format=3;role=",)), "3.9.3")
        record = pack.provenance(self.args(version="3.9.3"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.9.3", 739564670))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.9.2", 739564669))
        self.assertEqual(record["previousSha256"],
                         "320167d58b574dac073775d5a6ac658d6064229cdcbc49295ad6f173d18c2f9b")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_394_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.9.3;format=3;role=", "v=1;mod=3.9.4;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.9.4")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.9.4;format=3;role=",)), "3.9.4")
        record = pack.provenance(self.args(version="3.9.4"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.9.4", 739564671))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.9.3", 739564670))
        self.assertEqual(record["previousSha256"],
                         "927f0887bf228af67412aa446812299792a5bf41fcfaf6415b7dc5300eedc91e")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_397_only_advances_over_exact_stable_and_signed_candidate(self):
        for package, old, digest in (
                ("ru.natro.statuswidget", 208021428, "ffb46edc24b62150738b229d69bf71fb33a7a7039d74400ac11f10d8f386205e"),
                ("ru.yandex.yandexnavi", 739564672, pack.PREVIOUS_395_SHA)):
            pack.check_version_step(package, "3.9.7", old, old + 2, digest)
            for v, low, high, sha in [("3.9.7", old, old + 2, "0" * 64),
                                      ("3.9.7", old - 1, old + 2, digest),
                                      ("3.9.7", old, old + 1, digest),
                                      ("3.9.7", old, old + 3, digest),
                                      ("3.9.8", old, old + 2, digest)]:
                with self.assertRaises(ValueError):
                    pack.check_version_step(package, v, low, high, sha)

    def test_401_requires_current_bridge_and_signed_400_for_install(self):
        for prefix in ("", "v=1;mod=3.9.9;format=3;role=", "v=1;mod=4.0.0;format=3;role=",
                       "v=1;mod=4.0.1;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "4.0.1")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.1;format=3;role=",)), "4.0.1")
        record = pack.provenance(self.args(version="4.0.1"))
        self.assertEqual((record["versionName"], record["versionCode"]), ("30.3.0 Natro 4.0.1", 739564678))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 4.0.0", 739564677))
        self.assertEqual(record["previousSha256"],
                         "f67e59fd1394edd3dc09974e2607c749d702581fa1d51412127cb9615a1314cb")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)
        self.assertEqual(record["stagingReference"]["sha256"], pack.PREVIOUS_399_SHA)

    def test_413_requires_stable_412_and_new_bridge(self):
        version = "4.1.3"
        info = pack.provenance(self.args(version=version))
        self.assertEqual(info["versionName"], "30.3.0 Natro 4.1.3")
        self.assertEqual(info["previousVersionName"], "30.3.0 Natro 4.1.2")
        self.assertEqual(info["previousSha256"],
                         "a444bdd7b483b5918d94691c71aa03d4cf21734399ee84b7a00dfb33e7845c38")
        self.assertEqual(info["packagingBaseline"]["sha256"], pack.BASE_SHA)
        self.assertNotIn("stagingReference", info)
        self.assertEqual((info["previousVersionCode"], info["versionCode"]), (739564689, 739564690))
        for package, code, digest in (
                ("ru.natro.statuswidget", 208021445, "8c4ea2304e754fb00c2821d4311fe1127b15dacd34a09cb698d1138c8e8482ca"),
                ("ru.yandex.yandexnavi", 739564689, info["previousSha256"])):
            pack.check_version_step(package, version, code, code + 1, digest)
            with self.assertRaises(ValueError):
                pack.check_version_step(package, version, code, code + 2, digest)
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.1.3;format=3;role=",)), version)
        with self.assertRaisesRegex(ValueError, "identity"):
            pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.1.2;format=3;role=",)), version)

    def test_412_requires_stable_411_and_new_bridge(self):
        version = "4.1.2"
        info = pack.provenance(self.args(version=version))
        self.assertEqual(info["versionName"], "30.3.0 Natro 4.1.2")
        self.assertEqual(info["previousVersionName"], "30.3.0 Natro 4.1.1")
        self.assertEqual(info["previousSha256"],
                         "7b4df32fe533c63a7fb4e814be2616c73246561c8a4cb1ad82a5a80239476b57")
        self.assertEqual(info["packagingBaseline"]["sha256"], pack.BASE_SHA)
        self.assertNotIn("stagingReference", info)
        self.assertEqual((info["previousVersionCode"], info["versionCode"]), (739564688, 739564689))
        for package, code, digest in (
                ("ru.natro.statuswidget", 208021444, "4554c2154c81063effb4b62ff57092396ee7f7e04aec8e20a76ccec67290b891"),
                ("ru.yandex.yandexnavi", 739564688, info["previousSha256"])):
            pack.check_version_step(package, version, code, code + 1, digest)
            with self.assertRaises(ValueError):
                pack.check_version_step(package, version, code, code + 2, digest)
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.1.2;format=3;role=",)), version)
        with self.assertRaisesRegex(ValueError, "identity"):
            pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.1.1;format=3;role=",)), version)

    def test_411_requires_stable_410_and_new_bridge(self):
        version = "4.1.1"
        info = pack.provenance(self.args(version=version))
        self.assertEqual(info["versionName"], "30.3.0 Natro 4.1.1")
        self.assertEqual(info["previousVersionName"], "30.3.0 Natro 4.1.0")
        self.assertEqual(info["previousSha256"],
                         "7dace1ed0aa2943c6d62a336966c94a8b41daa2d1f8e2ddf09803383e6e91102")
        self.assertEqual(info["packagingBaseline"]["sha256"], pack.BASE_SHA)
        self.assertNotIn("stagingReference", info)
        self.assertEqual((info["previousVersionCode"], info["versionCode"]), (739564687, 739564688))
        for package, code, digest in (
                ("ru.natro.statuswidget", 208021443, "2ef3dc66ad9f0820fc620e152eff50acd0bf59d040a02bf23e7b04cabb2e4ab9"),
                ("ru.yandex.yandexnavi", 739564687, info["previousSha256"])):
            pack.check_version_step(package, version, code, code + 1, digest)
            with self.assertRaises(ValueError):
                pack.check_version_step(package, version, code, code + 2, digest)
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.1.1;format=3;role=",)), version)
        with self.assertRaisesRegex(ValueError, "identity"):
            pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.1.0;format=3;role=",)), version)

    def test_410_requires_stable_409_and_new_bridge(self):
        version = "4.1.0"
        info = pack.provenance(self.args(version=version))
        self.assertEqual(info["versionName"], "30.3.0 Natro 4.1.0")
        self.assertEqual(info["previousVersionName"], "30.3.0 Natro 4.0.9")
        self.assertEqual(info["previousSha256"],
                         "ea99312f653550dc96001ad4ef249d10d1834d77f3a8e5dd1ccb8697c1072dac")
        self.assertEqual(info["packagingBaseline"]["sha256"], pack.BASE_SHA)
        self.assertNotIn("stagingReference", info)
        self.assertEqual((info["previousVersionCode"], info["versionCode"]), (739564686, 739564687))
        for package, code, digest in (
                ("ru.natro.statuswidget", 208021442, "be64def8d4f9518ab9e965c22c5b88bdca9c2b513aa07b73f262d9cd85ee8264"),
                ("ru.yandex.yandexnavi", 739564686, info["previousSha256"])):
            pack.check_version_step(package, version, code, code + 1, digest)
            with self.assertRaises(ValueError):
                pack.check_version_step(package, version, code, code + 2, digest)
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.1.0;format=3;role=",)), version)
        with self.assertRaisesRegex(ValueError, "identity"):
            pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.9;format=3;role=",)), version)

    def test_409_requires_stable_408_and_new_bridge(self):
        version = "4.0.9"
        info = pack.provenance(self.args(version=version))
        self.assertEqual(info["versionName"], "30.3.0 Natro 4.0.9")
        self.assertEqual(info["previousVersionName"], "30.3.0 Natro 4.0.8")
        self.assertEqual(info["previousSha256"],
                         "e74bd644f666c5ed34116f28080cfcb572760cefff50a5dd28d6ac34ce4bb4eb")
        self.assertEqual(info["packagingBaseline"]["sha256"], pack.BASE_SHA)
        self.assertNotIn("stagingReference", info)
        self.assertEqual((info["previousVersionCode"], info["versionCode"]), (739564685, 739564686))
        for package, code, digest in (
                ("ru.natro.statuswidget", 208021441, "ee2f6d4dd1dcf1a39e0f1b9e54a7802d56669a914fba01eaa48d82523a6457e5"),
                ("ru.yandex.yandexnavi", 739564685, info["previousSha256"])):
            pack.check_version_step(package, version, code, code + 1, digest)
            with self.assertRaises(ValueError):
                pack.check_version_step(package, version, code, code + 2, digest)
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.9;format=3;role=",)), version)
        with self.assertRaisesRegex(ValueError, "identity"):
            pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.8;format=3;role=",)), version)

    def test_408_requires_stable_407_and_new_bridge(self):
        version = "4.0.8"
        info = pack.provenance(self.args(version=version))
        self.assertEqual(info["versionName"], "30.3.0 Natro 4.0.8")
        self.assertEqual(info["previousVersionName"], "30.3.0 Natro 4.0.7")
        self.assertEqual(info["previousSha256"],
                         "83ece9dcfa8445b3abce2aa5750dcb01cb4e5638455201bc921325508e1804cf")
        self.assertEqual(info["packagingBaseline"]["sha256"], pack.BASE_SHA)
        self.assertNotIn("stagingReference", info)
        self.assertEqual((info["previousVersionCode"], info["versionCode"]), (739564684, 739564685))
        for package, code, digest in (
                ("ru.natro.statuswidget", 208021440, "1413ec400639ef14024f3a364dc504925f80b0439b108708dc0855799d57e333"),
                ("ru.yandex.yandexnavi", 739564684, info["previousSha256"])):
            pack.check_version_step(package, version, code, code + 1, digest)
            with self.assertRaises(ValueError):
                pack.check_version_step(package, version, code, code + 2, digest)
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.8;format=3;role=",)), version)
        with self.assertRaisesRegex(ValueError, "identity"):
            pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.7;format=3;role=",)), version)

    def test_407_requires_stable_406_and_new_bridge(self):
        version = "4.0.7"
        info = pack.provenance(self.args(version=version))
        self.assertEqual(info["versionName"], "30.3.0 Natro 4.0.7")
        self.assertEqual(info["previousVersionName"], "30.3.0 Natro 4.0.6")
        self.assertEqual(info["previousSha256"],
                         "46968b057f8e37ce167fb8c0e21d2ecaa3b82b25061854cfa9a3261d3d3a3989")
        self.assertEqual(info["packagingBaseline"]["sha256"], pack.BASE_SHA)
        self.assertNotIn("stagingReference", info)
        self.assertEqual((info["previousVersionCode"], info["versionCode"]), (739564683, 739564684))
        for package, code, digest in (
                ("ru.natro.statuswidget", 208021439, "01019a112279db681bcbbfcf31fc247d8fc8d0e8c2cf5008474191154b494afc"),
                ("ru.yandex.yandexnavi", 739564683, info["previousSha256"])):
            pack.check_version_step(package, version, code, code + 1, digest)
            with self.assertRaises(ValueError):
                pack.check_version_step(package, version, code, code + 2, digest)
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.7;format=3;role=",)), version)
        with self.assertRaisesRegex(ValueError, "identity"):
            pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.6;format=3;role=",)), version)

    def test_406_requires_stable_405_and_new_bridge(self):
        version = "4.0.6"
        info = pack.provenance(self.args(version=version))
        self.assertEqual(info["versionName"], "30.3.0 Natro 4.0.6")
        self.assertEqual(info["previousVersionName"], "30.3.0 Natro 4.0.5")
        self.assertEqual(info["previousSha256"],
                         "e4cb845bc61d3572623d1ed69397f9a66915ee759545ed650c0daa3bfa8936af")
        self.assertEqual(info["packagingBaseline"]["sha256"], pack.BASE_SHA)
        self.assertNotIn("stagingReference", info)
        self.assertEqual((info["previousVersionCode"], info["versionCode"]), (739564682, 739564683))
        for package, code, digest in (
                ("ru.natro.statuswidget", 208021438, "5f433dcdd206fc78853f123fba605e8c2cc4c11e218265e457c0b04b4aa42822"),
                ("ru.yandex.yandexnavi", 739564682, info["previousSha256"])):
            pack.check_version_step(package, version, code, code + 1, digest)
            with self.assertRaises(ValueError):
                pack.check_version_step(package, version, code, code + 2, digest)
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.6;format=3;role=",)), version)
        with self.assertRaisesRegex(ValueError, "identity"):
            pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.5;format=3;role=",)), version)

    def test_405_requires_exact_403_and_signed_404(self):
        previous = "4528b6fdb1bb270c46ecfdc096a6dc5c9da71b8a959025b6c2b38f78779dddc9"
        info = pack.provenance(self.args(version="4.0.5"))
        self.assertEqual(info["previousSha256"], previous)
        self.assertNotIn("stagingReference", info)
        self.assertEqual((info["previousVersionCode"], info["versionCode"]), (739564680, 739564682))
        self.assertEqual(info["versionName"], "30.3.0 Natro 4.0.5")
        self.assertEqual(info["packagingBaseline"]["sha256"], pack.BASE_SHA)
        with self.assertRaisesRegex(ValueError, "identity"):
            pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.3;format=3;role=",)), "4.0.5")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.5;format=3;role=",)), "4.0.5")

        with self.assertRaisesRegex(ValueError, "identity"):
            pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.4;format=3;role=",)), "4.0.5")
        for package, old, digest in (
                ("ru.natro.statuswidget", 208021436, "52a97ac5eb1c261d7f7d319890629b86c6d4032a0c46f070e5fc8e1960696181"),
                ("ru.yandex.yandexnavi", 739564680, previous)):
            pack.check_version_step(package, "4.0.5", old, old + 2, digest)
            for low, high, sha in ((old, old + 1, digest), (old, old + 3, digest),
                                   (old, old + 2, "0" * 64), (old - 1, old + 2, digest)):
                with self.assertRaises(ValueError):
                    pack.check_version_step(package, "4.0.5", low, high, sha)

    def test_404_requires_exact_403_and_new_bridge(self):
        previous = "4528b6fdb1bb270c46ecfdc096a6dc5c9da71b8a959025b6c2b38f78779dddc9"
        info = pack.provenance(self.args(version="4.0.4"))
        self.assertEqual(info["previousSha256"], previous)
        self.assertNotIn("stagingReference", info)
        self.assertEqual((info["previousVersionCode"], info["versionCode"]), (739564680, 739564681))
        self.assertEqual(info["versionName"], "30.3.0 Natro 4.0.4")
        self.assertEqual(info["packagingBaseline"]["sha256"], pack.BASE_SHA)
        with self.assertRaisesRegex(ValueError, "identity"):
            pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.3;format=3;role=",)), "4.0.4")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.4;format=3;role=",)), "4.0.4")

    def test_403_requires_exact_402_and_new_bridge(self):
        previous = "49aa73bd95b263b026b44a0adfc02e710781cf5be830fdb7c4976d2b0141d765"
        info = pack.provenance(self.args(version="4.0.3"))
        self.assertEqual(info["previousSha256"], previous)
        self.assertNotIn("stagingReference", info)
        self.assertEqual((info["previousVersionCode"], info["versionCode"]), (739564679, 739564680))
        self.assertEqual(info["versionName"], "30.3.0 Natro 4.0.3")
        self.assertEqual(info["packagingBaseline"]["sha256"], pack.BASE_SHA)
        with self.assertRaisesRegex(ValueError, "identity"):
            pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.2;format=3;role=",)), "4.0.3")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.3;format=3;role=",)), "4.0.3")

    def test_402_requires_exact_401_and_new_bridge(self):
        previous = "e7b9ff6600192b7fcbc8e1d4f2237de1d8afc59d86adc3e7108013c84bdf2f50"
        info = pack.provenance(self.args(version="4.0.2"))
        self.assertEqual(info["previousSha256"], previous)
        self.assertNotIn("stagingReference", info)
        self.assertEqual((info["previousVersionCode"], info["versionCode"]), (739564678, 739564679))
        self.assertEqual(info["versionName"], "30.3.0 Natro 4.0.2")
        self.assertEqual(info["packagingBaseline"]["sha256"], pack.BASE_SHA)
        with self.assertRaisesRegex(ValueError, "identity"):
            pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.1;format=3;role=",)), "4.0.2")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.2;format=3;role=",)), "4.0.2")

    def test_401_ci_reference_cannot_replace_offline_predecessor(self):
        options = pack.release_options("4.0.1")
        for action in ("stage", "sign", "verify"):
            expected = pack.release_options("4.0.0" if action == "stage" else "4.0.1")
            args = self.args(version="4.0.1", action=action, previous_apk=Path("prior.apk"))
            call = lambda: pack.previous_signature(args, options, Path("baseline.apk"), Path("sdk"))
            badging = ("package: name='ru.yandex.yandexnavi' versionCode='%s' versionName='%s'"
                       % (expected["previous_code"], expected["previous_name"]))
            with self.subTest(action=action), patch.object(pack, "sha256") as digest, \
                    patch.object(pack, "verify_signer", return_value="ok"), patch.object(pack, "verify_zipalign"), \
                    patch.object(pack, "run", return_value=SimpleNamespace(stdout=badging)):
                digest.return_value = expected["previous_sha"]
                self.assertEqual(call(), "ok")
                digest.return_value = pack.PREVIOUS_400_SHA if action == "stage" else pack.PREVIOUS_399_SHA
                with self.assertRaisesRegex(ValueError, "pinned signed release"):
                    call()

    def test_400_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.9.8;format=3;role=", "v=1;mod=3.9.9;format=3;role=",
                       "v=1;mod=4.0.0;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "4.0.0")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=4.0.0;format=3;role=",)), "4.0.0")
        record = pack.provenance(self.args(version="4.0.0"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 4.0.0", 739564677))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.9.9", 739564676))
        self.assertEqual(record["previousSha256"],
                         "8016e3d335c065e02971cfca9c4885ac5d0382f68e5c698e1815bc65430c10c9")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_399_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.9.7;format=3;role=", "v=1;mod=3.9.8;format=3;role=",
                       "v=1;mod=3.9.9;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.9.9")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.9.9;format=3;role=",)), "3.9.9")
        record = pack.provenance(self.args(version="3.9.9"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.9.9", 739564676))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.9.8", 739564675))
        self.assertEqual(record["previousSha256"],
                         "c7734a557b6639ef092587a767a4628ca2c7b62226531168dfaec1bfdc9c9dfe")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_398_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.9.5;format=3;role=", "v=1;mod=3.9.6;format=3;role=", "v=1;mod=3.9.7;format=3;role=", "v=1;mod=3.9.8;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.9.8")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.9.8;format=3;role=",)), "3.9.8")
        record = pack.provenance(self.args(version="3.9.8"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.9.8", 739564675))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.9.7", 739564674))
        self.assertEqual(record["previousSha256"],
                         "f4a2af62c98458c24133c7f59f51848bf09f796b1b06538400809f05ad566062")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_397_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.9.5;format=3;role=", "v=1;mod=3.9.6;format=3;role=", "v=1;mod=3.9.7;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.9.7")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.9.7;format=3;role=",)), "3.9.7")
        record = pack.provenance(self.args(version="3.9.7"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.9.7", 739564674))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.9.5", 739564672))
        self.assertEqual(record["previousSha256"],
                         "82f36d1ff51b6e76364133664dd207305cadfcb76596416e682b9c3c8203b7f5")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_396_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.9.5;format=3;role=", "v=1;mod=3.9.6;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.9.6")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.9.6;format=3;role=",)), "3.9.6")
        record = pack.provenance(self.args(version="3.9.6"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.9.6", 739564673))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.9.5", 739564672))
        self.assertEqual(record["previousSha256"],
                         "82f36d1ff51b6e76364133664dd207305cadfcb76596416e682b9c3c8203b7f5")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_395_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.9.4;format=3;role=", "v=1;mod=3.9.5;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.9.5")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.9.5;format=3;role=",)), "3.9.5")
        record = pack.provenance(self.args(version="3.9.5"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.9.5", 739564672))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.9.4", 739564671))
        self.assertEqual(record["previousSha256"],
                         "c260fa8d823b607743436496e94ef5ce48743e507191e914723f7b8c2ec2a802")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_392_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.9.1;format=3;role=", "v=1;mod=3.9.2;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.9.2")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.9.2;format=3;role=",)), "3.9.2")
        record = pack.provenance(self.args(version="3.9.2"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.9.2", 739564669))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.9.1", 739564668))
        self.assertEqual(record["previousSha256"],
                         "fc8332dc751d7042d1581d7d4e07ddfc57af64e342c6e06a6d0616469e3c8c74")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_391_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.9.0;format=3;role=", "v=1;mod=3.9.1;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.9.1")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.9.1;format=3;role=",)), "3.9.1")
        record = pack.provenance(self.args(version="3.9.1"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.9.1", 739564668))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.9.0", 739564667))
        self.assertEqual(record["previousSha256"],
                         "0a04b876f211ef411b6121edd52afa7e705171767625c6a5048afe87455101f5")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_390_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.8.9;format=3;role=", "v=1;mod=3.9.0;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.9.0")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.9.0;format=3;role=",)), "3.9.0")
        record = pack.provenance(self.args(version="3.9.0"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.9.0", 739564667))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.8.9", 739564666))
        self.assertEqual(record["previousSha256"],
                         "e135afe5c6ff97c3cbe8a02f507962f572eb5ebad9ae098ffc18f1c7777a52d5")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_389_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.8.8;format=3;role=", "v=1;mod=3.8.9;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.8.9")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.8.9;format=3;role=",)), "3.8.9")
        record = pack.provenance(self.args(version="3.8.9"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.8.9", 739564666))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.8.8", 739564665))
        self.assertEqual(record["previousSha256"],
                         "2604df4d14e6fc296e7504ded4542e5ef534cbbbfe698e34848e5c7a8d114245")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_388_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.8.7;format=3;role=", "v=1;mod=3.8.8;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.8.8")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.8.8;format=3;role=",)), "3.8.8")
        record = pack.provenance(self.args(version="3.8.8"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.8.8", 739564665))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.8.7", 739564664))
        self.assertEqual(record["previousSha256"],
                         "822c281f66f26cb3d23052fbd1a73c06cde373b330d223c8c42929ef5c8b798e")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_387_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.8.6;format=3;role=", "v=1;mod=3.8.7;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.8.7")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.8.7;format=3;role=",)), "3.8.7")
        record = pack.provenance(self.args(version="3.8.7"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.8.7", 739564664))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.8.6", 739564663))
        self.assertEqual(record["previousSha256"],
                         "93fcb55121e249a9160bbb38d49280b1898b1c321292053153c062aa638ad31c")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_386_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.8.5;format=3;role=", "v=1;mod=3.8.6;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.8.6")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.8.6;format=3;role=",)), "3.8.6")
        record = pack.provenance(self.args(version="3.8.6"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.8.6", 739564663))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.8.5", 739564662))
        self.assertEqual(record["previousSha256"],
                         "8db5f20c54f56e48245281d06da5ecaa86226e779f97be9de0b6d586595c658c")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_385_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.8.4;format=3;role=", "v=1;mod=3.8.5;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.8.5")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.8.5;format=3;role=",)), "3.8.5")
        record = pack.provenance(self.args(version="3.8.5"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.8.5", 739564662))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.8.4", 739564661))
        self.assertEqual(record["previousSha256"],
                         "bdfaa5a116312d4199b4f81f4d6bd4c2619df6f8a62bf1a9f68c4b9bb9524b04")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_383_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.8.2;format=3;role=", "v=1;mod=3.8.3;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.8.3")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.8.3;format=3;role=",)), "3.8.3")
        record = pack.provenance(self.args(version="3.8.3"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.8.3", 739564660))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.8.2", 739564659))
        self.assertEqual(record["previousSha256"],
                         "92de2bdebad51a0f2860b662e940f01962bc2bc25e9601ba08ac0b2e744a99e1")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_382_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.8.1;format=3;role=", "v=1;mod=3.8.2;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.8.2")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.8.2;format=3;role=",)), "3.8.2")
        record = pack.provenance(self.args(version="3.8.2"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.8.2", 739564659))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.8.1", 739564658))
        self.assertEqual(record["previousSha256"],
                         "d2e915a01a85c9e5569f729bfd2fea9763ce459bd6d6f3058e1ecc11c6b46721")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_381_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.8.0;format=3;role=", "v=1;mod=3.8.1;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.8.1")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.8.1;format=3;role=",)), "3.8.1")
        record = pack.provenance(self.args(version="3.8.1"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.8.1", 739564658))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.8.0", 739564657))
        self.assertEqual(record["previousSha256"],
                         "91dd3294d58b3a90c9f87bd6a6a0f1b7032029495e22ccee27db8af669202da1")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_380_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.7.9;format=3;role=", "v=1;mod=3.8.0;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.8.0")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.8.0;format=3;role=",)), "3.8.0")
        record = pack.provenance(self.args(version="3.8.0"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.8.0", 739564657))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.7.9", 739564656))
        self.assertEqual(record["previousSha256"],
                         "14d71d103b3fd3dafe980bd5fc0ebe97222528675d4a7c524aeb63198239f13a")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_379_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.7.8;format=3;role=", "v=1;mod=3.7.9;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.7.9")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.7.9;format=3;role=",)), "3.7.9")
        record = pack.provenance(self.args(version="3.7.9"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.7.9", 739564656))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.7.8", 739564655))
        self.assertEqual(record["previousSha256"],
                         "91caa8cead82448b71a9ebc8f0f09880b98aa40ea38a8b63745b5c774a54e530")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_378_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.7.7;format=3;role=", "v=1;mod=3.7.8;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.7.8")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.7.8;format=3;role=",)), "3.7.8")
        record = pack.provenance(self.args(version="3.7.8"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.7.8", 739564655))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.7.7", 739564654))
        self.assertEqual(record["previousSha256"],
                         "0bdfeb1400f7b56242dcd6c8f72698084e9cc864343eb69604aacb4306aa0282")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_377_requires_current_bridge_identity_and_exact_published_previous(self):
        for prefix in ("", "v=1;mod=3.7.6;format=3;role=", "v=1;mod=3.7.7;format=2;role="):
            with self.subTest(prefix=prefix), self.assertRaisesRegex(ValueError, "identity"):
                pack.verify_build_identity(dex_fixture([], (prefix,)), "3.7.7")
        pack.verify_build_identity(dex_fixture([], ("v=1;mod=3.7.7;format=3;role=",)), "3.7.7")
        record = pack.provenance(self.args(version="3.7.7"))
        self.assertEqual((record["versionName"], record["versionCode"]),
                         ("30.3.0 Natro 3.7.7", 739564654))
        self.assertEqual((record["previousVersionName"], record["previousVersionCode"]),
                         ("30.3.0 Natro 3.7.6", 739564653))
        self.assertEqual(record["previousSha256"],
                         "5a9bcb9cc0b69fd086504df5a9e1898370e29c8a29dde8ef81af2fd7246f543f")
        self.assertEqual(record["packagingBaseline"]["sha256"], pack.BASE_SHA)

    def test_364_manifest_keeps_the_existing_provider_and_factory_boundary(self):
        options = pack.release_options("3.6.4")
        before = binary_manifest()
        after = manifest.patch_manifest(before, **options["versions"])
        parts_before, parts_after = list(manifest.chunks(before)), list(manifest.chunks(after))
        self.assertEqual(parts_before[3], parts_after[3], "Existing provider is unchanged")
        strings, _, _ = manifest._pool_strings(parts_after[0][1])
        self.assertEqual(strings[-2:], ["30.3.0 Natro 3.6.4", manifest.NEW_FACTORY])
        with self.assertRaises(ValueError):
            manifest.patch_manifest(before, **dict(options["versions"], old_code=739564640))
        # A 3.6.3 APK is the install-over reference, never silently a different payload baseline.
        with self.assertRaises(ValueError):
            manifest.patch_manifest(binary_manifest(manifest.NEW_FACTORY), **options["versions"])

    def test_364_requires_exact_previous_apk_before_using_sdk(self):
        options, sdk, baseline = pack.release_options("3.6.4"), Path("sdk"), Path("baseline.apk")
        with patch.object(pack, "verify_signer") as verify:
            with self.assertRaisesRegex(ValueError, "reference APK"):
                pack.previous_signature(self.args(version="3.6.4"), options, baseline, sdk)
            with patch.object(pack, "sha256", return_value=pack.BASE_SHA):
                with self.assertRaisesRegex(ValueError, "pinned signed release"):
                    pack.previous_signature(self.args(previous_apk=baseline), options, baseline, sdk)
            verify.assert_not_called()

    def test_previous_certificate_identity_and_code_step_are_all_checked(self):
        options, previous, sdk = pack.release_options("3.6.4"), Path("previous.apk"), Path("sdk")
        args = self.args(version="3.6.4", previous_apk=previous)
        good = ("package: name='ru.yandex.yandexnavi' versionCode='739564640' "
                "versionName='30.3.0 Natro 3.6.3' platformBuildVersionName='15'\n")
        with patch.object(pack, "sha256", return_value=pack.PREVIOUS_363_SHA), \
                patch.object(pack, "verify_signer", return_value="verified") as signer, \
                patch.object(pack, "verify_zipalign") as align, \
                patch.object(pack, "run", return_value=SimpleNamespace(stdout=good)) as run:
            self.assertEqual(pack.previous_signature(args, options, Path("baseline"), sdk), "verified")
            signer.assert_called_once_with(sdk / "apksigner", previous, ("v2", "v3"))
            align.assert_called_once_with(sdk / "zipalign", previous)
            self.assertIn(((sdk / "apksigner", "verify", "--min-sdk-version", "28",
                            "--max-sdk-version", "28", previous),), run.call_args_list)
            for bad in (good.replace("ru.yandex.yandexnavi", "other.app"),
                        good.replace("739564640", "739564639"), good.replace("3.6.3", "3.5.8")):
                run.return_value = SimpleNamespace(stdout=bad)
                with self.assertRaisesRegex(ValueError, "identity"):
                    pack.previous_signature(args, options, Path("baseline"), sdk)
            run.return_value = SimpleNamespace(stdout=good)
            with self.assertRaisesRegex(ValueError, "advance"):
                pack.previous_signature(args, dict(options, versions=dict(options["versions"], new_code=739564642)),
                                        Path("baseline"), sdk)
            signer.side_effect = ValueError("wrong signer")
            with self.assertRaisesRegex(ValueError, "wrong signer"):
                pack.previous_signature(args, options, Path("baseline"), sdk)

    def test_363_cannot_substitute_a_different_previous_release(self):
        with patch.object(pack, "sha256", return_value=pack.PREVIOUS_363_SHA), \
                patch.object(pack, "verify_signer") as verify:
            with self.assertRaisesRegex(ValueError, "Historical"):
                pack.previous_signature(self.args(previous_apk=Path("other.apk")),
                                        pack.release_options(), Path("baseline.apk"), Path("sdk"))
            verify.assert_not_called()

    def test_365_preserves_baseline_and_advances_the_actual_previous_release(self):
        options = pack.release_options("3.6.5")
        record = pack.provenance(self.args(version="3.6.5"))
        self.assertEqual(record["versionName"], "30.3.0 Natro 3.6.5")
        self.assertEqual(record["versionCode"], 739564642)
        self.assertEqual(record["previousVersionName"], "30.3.0 Natro 3.6.4")
        self.assertEqual(record["previousVersionCode"], 739564641)
        self.assertEqual(record["previousSha256"], pack.PREVIOUS_364_SHA)
        self.assertEqual(record["startupDiagnosticsRequireNavigatorVersion"], record["versionName"])
        self.assertEqual(record["packagingBaseline"], dict(
            versionName="30.3.0 Natro 3.5.8", versionCode=739564639, sha256=pack.BASE_SHA))
        before = binary_manifest()
        after = manifest.patch_manifest(before, **options["versions"])
        parts_before, parts_after = list(manifest.chunks(before)), list(manifest.chunks(after))
        self.assertEqual(parts_before[3], parts_after[3], "Existing provider is unchanged")
        strings, _, _ = manifest._pool_strings(parts_after[0][1])
        self.assertEqual(strings[-2:], ["30.3.0 Natro 3.6.5", manifest.NEW_FACTORY])
        with self.assertRaises(ValueError):
            manifest.patch_manifest(before, **dict(options["versions"], old_code=739564641))

    def test_365_rejects_missing_or_old_previous_apk_before_sdk_and_checks_identity(self):
        options, previous, sdk = pack.release_options("3.6.5"), Path("previous.apk"), Path("sdk")
        args = self.args(version="3.6.5", previous_apk=previous)
        with patch.object(pack, "verify_signer") as signer:
            with self.assertRaisesRegex(ValueError, "reference APK"):
                pack.previous_signature(self.args(version="3.6.5"), options, Path("baseline"), sdk)
            for wrong in (pack.BASE_SHA, pack.PREVIOUS_363_SHA):
                with patch.object(pack, "sha256", return_value=wrong), \
                        self.assertRaisesRegex(ValueError, "pinned signed release"):
                    pack.previous_signature(args, options, Path("baseline"), sdk)
            signer.assert_not_called()
        good = ("package: name='ru.yandex.yandexnavi' versionCode='739564641' "
                "versionName='30.3.0 Natro 3.6.4' platformBuildVersionName='15'\n")
        with patch.object(pack, "sha256", return_value=pack.PREVIOUS_364_SHA), \
                patch.object(pack, "verify_signer", return_value="verified") as signer, \
                patch.object(pack, "verify_zipalign") as align, \
                patch.object(pack, "run", return_value=SimpleNamespace(stdout=good)) as run:
            self.assertEqual(pack.previous_signature(args, options, Path("baseline"), sdk), "verified")
            signer.assert_called_once_with(sdk / "apksigner", previous, ("v2", "v3"))
            align.assert_called_once_with(sdk / "zipalign", previous)
            self.assertIn(((sdk / "apksigner", "verify", "--min-sdk-version", "28",
                            "--max-sdk-version", "28", previous),), run.call_args_list)
            for bad in (good.replace("ru.yandex.yandexnavi", "other.app"),
                        good.replace("739564641", "739564640"), good.replace("3.6.4", "3.6.3")):
                run.return_value = SimpleNamespace(stdout=bad)
                with self.assertRaisesRegex(ValueError, "identity"):
                    pack.previous_signature(args, options, Path("baseline"), sdk)
            run.return_value = SimpleNamespace(stdout=good)
            with self.assertRaisesRegex(ValueError, "advance"):
                pack.previous_signature(args, dict(options, versions=dict(options["versions"], new_code=739564643)),
                                        Path("baseline"), sdk)
            signer.side_effect = ValueError("wrong signer")
            with self.assertRaisesRegex(ValueError, "wrong signer"):
                pack.previous_signature(args, options, Path("baseline"), sdk)


    def test_366_preserves_baseline_and_advances_the_actual_previous_release(self):
        options = pack.release_options("3.6.6")
        record = pack.provenance(self.args(version="3.6.6"))
        self.assertEqual(record["versionName"], "30.3.0 Natro 3.6.6")
        self.assertEqual(record["versionCode"], 739564643)
        self.assertEqual(record["previousVersionName"], "30.3.0 Natro 3.6.5")
        self.assertEqual(record["previousVersionCode"], 739564642)
        self.assertEqual(record["previousSha256"], pack.PREVIOUS_365_SHA)
        self.assertEqual(record["startupDiagnosticsRequireNavigatorVersion"], record["versionName"])
        self.assertEqual(record["packagingBaseline"], dict(
            versionName="30.3.0 Natro 3.5.8", versionCode=739564639, sha256=pack.BASE_SHA))
        before = binary_manifest()
        after = manifest.patch_manifest(before, **options["versions"])
        parts_before, parts_after = list(manifest.chunks(before)), list(manifest.chunks(after))
        self.assertEqual(parts_before[3], parts_after[3], "Existing provider is unchanged")
        strings, _, _ = manifest._pool_strings(parts_after[0][1])
        self.assertEqual(strings[-2:], ["30.3.0 Natro 3.6.6", manifest.NEW_FACTORY])
        with self.assertRaises(ValueError):
            manifest.patch_manifest(before, **dict(options["versions"], old_code=739564642))

    def test_366_rejects_missing_or_old_previous_apk_before_sdk_and_checks_identity(self):
        options, previous, sdk = pack.release_options("3.6.6"), Path("previous.apk"), Path("sdk")
        args = self.args(version="3.6.6", previous_apk=previous)
        with patch.object(pack, "verify_signer") as signer:
            with self.assertRaisesRegex(ValueError, "reference APK"):
                pack.previous_signature(self.args(version="3.6.6"), options, Path("baseline"), sdk)
            for wrong in (pack.BASE_SHA, pack.PREVIOUS_363_SHA, pack.PREVIOUS_364_SHA):
                with patch.object(pack, "sha256", return_value=wrong), \
                        self.assertRaisesRegex(ValueError, "pinned signed release"):
                    pack.previous_signature(args, options, Path("baseline"), sdk)
            signer.assert_not_called()
        good = ("package: name='ru.yandex.yandexnavi' versionCode='739564642' "
                "versionName='30.3.0 Natro 3.6.5' platformBuildVersionName='15'\n")
        with patch.object(pack, "sha256", return_value=pack.PREVIOUS_365_SHA), \
                patch.object(pack, "verify_signer", return_value="verified") as signer, \
                patch.object(pack, "verify_zipalign") as align, \
                patch.object(pack, "run", return_value=SimpleNamespace(stdout=good)) as run:
            self.assertEqual(pack.previous_signature(args, options, Path("baseline"), sdk), "verified")
            signer.assert_called_once_with(sdk / "apksigner", previous, ("v2", "v3"))
            align.assert_called_once_with(sdk / "zipalign", previous)
            self.assertIn(((sdk / "apksigner", "verify", "--min-sdk-version", "28",
                            "--max-sdk-version", "28", previous),), run.call_args_list)
            for bad in (good.replace("ru.yandex.yandexnavi", "other.app"),
                        good.replace("739564642", "739564641"), good.replace("3.6.5", "3.6.3")):
                run.return_value = SimpleNamespace(stdout=bad)
                with self.assertRaisesRegex(ValueError, "identity"):
                    pack.previous_signature(args, options, Path("baseline"), sdk)
            run.return_value = SimpleNamespace(stdout=good)
            with self.assertRaisesRegex(ValueError, "advance"):
                pack.previous_signature(args, dict(options, versions=dict(options["versions"], new_code=739564644)),
                                        Path("baseline"), sdk)
            signer.side_effect = ValueError("wrong signer")
            with self.assertRaisesRegex(ValueError, "wrong signer"):
                pack.previous_signature(args, options, Path("baseline"), sdk)

    def test_367_preserves_baseline_and_advances_the_actual_previous_release(self):
        options = pack.release_options("3.6.7")
        record = pack.provenance(self.args(version="3.6.7"))
        self.assertEqual(record["versionName"], "30.3.0 Natro 3.6.7")
        self.assertEqual(record["versionCode"], 739564644)
        self.assertEqual(record["previousVersionName"], "30.3.0 Natro 3.6.6")
        self.assertEqual(record["previousVersionCode"], 739564643)
        self.assertEqual(record["previousSha256"], pack.PREVIOUS_366_SHA)
        self.assertEqual(record["startupDiagnosticsRequireNavigatorVersion"], record["versionName"])
        self.assertEqual(record["packagingBaseline"], dict(
            versionName="30.3.0 Natro 3.5.8", versionCode=739564639, sha256=pack.BASE_SHA))
        before = binary_manifest()
        after = manifest.patch_manifest(before, **options["versions"])
        parts_before, parts_after = list(manifest.chunks(before)), list(manifest.chunks(after))
        self.assertEqual(parts_before[3], parts_after[3], "Existing provider is unchanged")
        strings, _, _ = manifest._pool_strings(parts_after[0][1])
        self.assertEqual(strings[-2:], ["30.3.0 Natro 3.6.7", manifest.NEW_FACTORY])
        with self.assertRaises(ValueError):
            manifest.patch_manifest(before, **dict(options["versions"], old_code=739564643))

    def test_367_rejects_missing_or_old_previous_apk_before_sdk_and_checks_identity(self):
        options, previous, sdk = pack.release_options("3.6.7"), Path("previous.apk"), Path("sdk")
        args = self.args(version="3.6.7", previous_apk=previous)
        with patch.object(pack, "verify_signer") as signer:
            with self.assertRaisesRegex(ValueError, "reference APK"):
                pack.previous_signature(self.args(version="3.6.7"), options, Path("baseline"), sdk)
            for wrong in (pack.BASE_SHA, pack.PREVIOUS_363_SHA, pack.PREVIOUS_364_SHA):
                with patch.object(pack, "sha256", return_value=wrong), \
                        self.assertRaisesRegex(ValueError, "pinned signed release"):
                    pack.previous_signature(args, options, Path("baseline"), sdk)
            signer.assert_not_called()
        good = ("package: name='ru.yandex.yandexnavi' versionCode='739564643' "
                "versionName='30.3.0 Natro 3.6.6' platformBuildVersionName='15'\n")
        with patch.object(pack, "sha256", return_value=pack.PREVIOUS_366_SHA), \
                patch.object(pack, "verify_signer", return_value="verified") as signer, \
                patch.object(pack, "verify_zipalign") as align, \
                patch.object(pack, "run", return_value=SimpleNamespace(stdout=good)) as run:
            self.assertEqual(pack.previous_signature(args, options, Path("baseline"), sdk), "verified")
            signer.assert_called_once_with(sdk / "apksigner", previous, ("v2", "v3"))
            align.assert_called_once_with(sdk / "zipalign", previous)
            self.assertIn(((sdk / "apksigner", "verify", "--min-sdk-version", "28",
                            "--max-sdk-version", "28", previous),), run.call_args_list)
            for bad in (good.replace("ru.yandex.yandexnavi", "other.app"),
                        good.replace("739564643", "739564641"), good.replace("3.6.6", "3.6.3")):
                run.return_value = SimpleNamespace(stdout=bad)
                with self.assertRaisesRegex(ValueError, "identity"):
                    pack.previous_signature(args, options, Path("baseline"), sdk)
            run.return_value = SimpleNamespace(stdout=good)
            with self.assertRaisesRegex(ValueError, "advance"):
                pack.previous_signature(args, dict(options, versions=dict(options["versions"], new_code=739564645)),
                                        Path("baseline"), sdk)
            signer.side_effect = ValueError("wrong signer")
            with self.assertRaisesRegex(ValueError, "wrong signer"):
                pack.previous_signature(args, options, Path("baseline"), sdk)

class Navigator367NativePayloadBoundaryTest(unittest.TestCase):
    def test_stage_keeps_all_other_entries_and_verify_rejects_each_native_artifact_tamper(self):
        import json
        import shutil
        own = 'L' + manifest.NEW_FACTORY.replace('.', '/') + ';'
        parent = 'L' + manifest.OLD_FACTORY.replace('.', '/') + ';'
        bridge = dex_fixture([(own, parent),
                              ('Lru/natro/navigation/NavigatorStartupHooks;', 'Ljava/lang/Object;'),
                              ('Lru/natro/navigation/NavigatorStartupSpans;', 'Ljava/lang/Object;')])
        native = {name: ('reviewed:' + name).encode() for name in ('classes4.dex', 'classes8.dex', 'classes15.dex')}
        evidence = {'schema': 1, 'lanes': {name: {'patchedSha256': hashlib.sha256(data).hexdigest()}
                                         for name, data in native.items()}}
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            baseline, candidate = root / 'baseline.apk', root / 'candidate'
            candidate.mkdir()
            original = {pack.MANIFEST: binary_manifest(), 'classes19.dex': b'old bridge',
                        'classes4.dex': b'old map', 'classes8.dex': b'old app', 'classes15.dex': b'old runtime',
                        'classes12.dex': b'unchanged renderer', 'resources.arsc': b'unchanged resources',
                        'assets/private.bin': b'unchanged asset'}
            with zipfile.ZipFile(baseline, 'w') as archive:
                for name, data in original.items():
                    archive.writestr(name, data)
            (candidate / 'classes19.dex').write_bytes(bridge)
            args = SimpleNamespace(action='stage', version='3.6.7', source_commit='a'*40, source_tree='b'*40,
                                   run='7', baseline=baseline, sdk=root/'sdk', candidate=candidate)
            real_sha = pack.sha256

            def run(*command):
                if command[0] == 'git':
                    return SimpleNamespace(stdout='a'*40+'\n'+'b'*40+'\n')
                if str(command[0]).endswith('zipalign'):
                    shutil.copyfile(command[-2], command[-1])
                    return SimpleNamespace(stdout='')
                raise AssertionError(command)

            with patch.object(pack, 'sha256', side_effect=lambda path: pack.BASE_SHA if path == baseline else real_sha(path)), \
                    patch.object(pack, 'verify_signer', return_value='valid'), \
                    patch.object(pack, 'previous_signature', return_value='valid'), \
                    patch.object(pack, 'verify_zipalign'), patch.object(pack, 'check_manifest'), \
                    patch.object(pack, 'native_payload', return_value=(native, evidence)), patch.object(pack, 'run', side_effect=run):
                record = pack.process(args)
                self.assertEqual(set(record['changedPayload']), {pack.MANIFEST, 'classes19.dex', *native})
                self.assertEqual(record['unchangedPayloadEntries'], 3)
                self.assertEqual(json.loads((candidate / pack.BOUNDARY).read_text()), evidence)
                with zipfile.ZipFile(candidate / record['unsignedFile']) as archive:
                    self.assertEqual(set(archive.namelist()), set(original))
                    for name, data in original.items():
                        if name not in record['changedPayload']:
                            self.assertEqual(archive.read(name), data, name)
                    for name, data in native.items():
                        self.assertEqual(archive.read(name), data)
                        self.assertEqual((candidate / name).read_bytes(), data)
                args.action = 'verify'
                for name, data in native.items():
                    (candidate / name).write_bytes(b'altered')
                    with self.assertRaisesRegex(ValueError, 'Native startup DEX differs'):
                        pack.process(args)
                    (candidate / name).write_bytes(data)
                (candidate / pack.BOUNDARY).write_text('{}')
                with self.assertRaisesRegex(ValueError, 'boundary evidence differs'):
                    pack.process(args)
                # Merely mentioning Hooks in a string is not a compiled hook class definition.
                (candidate / 'classes19.dex').write_bytes(dex_fixture([(own, parent)],
                    ['Lru/natro/navigation/NavigatorStartupHooks;']))
                with self.assertRaisesRegex(ValueError, 'phase ABI missing'):
                    pack.process(args)


if __name__ == "__main__":
    unittest.main()
