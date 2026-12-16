"""Host-only hash vectors and rejection tests for the unsigned IPA."""
import ctypes
import hashlib
import io
from pathlib import Path
import random
import struct
import subprocess
import sys
import tempfile
import unittest
import zipfile

from package import HERE, inspect, inspect_binary, NAME, ROOT

IPA = Path(sys.argv.pop(1)) if len(sys.argv) > 1 else None

# On macOS host, call actual CommonCrypto. On Linux, OpenSSL implements the
# SHA primitive; run exactly the same Mark.h as the iPhone app.
HARNESS = r"""
#ifdef __APPLE__
#include <CommonCrypto/CommonDigest.h>
#else
#include <openssl/sha.h>
#define CC_SHA256 SHA256
#endif
#include "Mark.h"
int run(const void *p, unsigned long size, char *out) { return mark_profile(p,size,out); }
"""


class MarkTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmpdir = tempfile.TemporaryDirectory()
        library = str(Path(cls.tmpdir.name) / "test.so")
        args = ["cc", "-Wall", "-Werror", "-O2", "-x", "c", "-", "-I", str(HERE), "-o", library]
        args += ["-dynamiclib"] if sys.platform == "darwin" else ["-shared", "-fPIC", "-lcrypto"]
        subprocess.run(args, text=True, input=HARNESS, check=True)
        cls.lib = ctypes.CDLL(library)
        cls.lib.run.argtypes = [ctypes.c_void_p, ctypes.c_ulong, ctypes.c_void_p]
        cls.lib.run.restype = ctypes.c_int

    @classmethod
    def tearDownClass(cls):
        cls.tmpdir.cleanup()

    def invoke(self, raw):
        out = ctypes.create_string_buffer(b"!" * 16, 17)
        result = self.lib.run(raw, len(raw) if raw is not None else 1, out)
        self.assertEqual(out.raw[15], ord("!"))
        return result, out.value.decode("ascii")

    def test_abc(self):
        self.assertEqual(self.invoke(b"abc"), (1, "BA78 16BF 8F01"))

    def test_binary_input(self):
        random_data = random.Random(42)
        for n in [1, 2, 15, 55, 56, 57, 63, 64, 65, 128, 1024, 32768, 2**21]:
            raw = random_data.randbytes(n)
            digest = hashlib.sha256(raw).hexdigest().upper()
            self.assertEqual(self.invoke(raw), (1, f"{digest[:4]} {digest[4:8]} {digest[8:12]}"))

    def test_null_and_empty_and_oversize(self):
        for raw in (None, b"", b"R" * (2**21+1)):
            self.assertEqual(self.invoke(raw), (0, ""))

    def test_different_envelopes(self):
        inner = b"<plist><dict/></plist>"
        self.assertNotEqual(self.invoke(b"\0" + inner), self.invoke(b"\0" + inner + b"\0"))


class PackageTests(unittest.TestCase):
    def test_unsigned(self):
        self.assertEqual(inspect(IPA)["version"], "1.1 (2)")

    def test_extra_entry(self):
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp) / "wrong.ipa"
            p.write_bytes(IPA.read_bytes())
            with zipfile.ZipFile(p, "a") as archive:
                archive.writestr(ROOT + "embedded.mobileprovision", b"unexpected")
            with self.assertRaisesRegex(ValueError, "archive members"):
                inspect(p)

    def test_wrong_cpu(self):
        data = bytearray(zipfile.ZipFile(io.BytesIO(IPA.read_bytes())).read(ROOT + NAME))
        struct.pack_into("<I", data, 4, 0x01000007)
        with self.assertRaisesRegex(ValueError, "arm64"):
            inspect_binary(data)

    def test_simulator(self):
        data = bytearray(zipfile.ZipFile(io.BytesIO(IPA.read_bytes())).read(ROOT + NAME))
        at = 32
        for _ in range(struct.unpack_from("<I", data, 16)[0]):
            command, size = struct.unpack_from("<II", data, at)
            if command == 0x32:
                struct.pack_into("<I", data, at + 8, 7)
                break
            at += size
        with self.assertRaisesRegex(ValueError, "iOS device"):
            inspect_binary(data)


if __name__ == "__main__":
    if IPA is None:
        sys.exit("Pass the unsigned Natro-Test-1.1.ipa path")
    unittest.main()
