"""Compare actual iOS Mark.h and Java's profile display with synthetic data only."""
import ctypes
import hashlib
from pathlib import Path
from subprocess import run
import sys
from tempfile import TemporaryDirectory

root = Path(__file__).resolve().parents[1]
c_source = """
#ifdef __APPLE__
#include <CommonCrypto/CommonDigest.h>
#else
#include <openssl/sha.h>
#define CC_SHA256 SHA256
#endif
#include "Mark.h"
int label(const void *data, unsigned long n, char *text) { return mark_profile(data,n,text); }
"""
with TemporaryDirectory() as tmp:
    folder = Path(tmp)
    run(["javac", "-encoding", "UTF-8", "-d", tmp, "../app/src/main/java/ru/natro/renewallab/Profiles.java", "../app/src/main/java/ru/natro/renewallab/Inventory.java",
         "test/ProfilesTest.java", "test/InventoryTest.java", "smoke/MarkVectors.java"],
        cwd=root, check=True)
    run(["java", "-cp", tmp, "ru.natro.renewallab.MarkVectors", tmp], check=True)
    flags = ["-dynamiclib"] if sys.platform == "darwin" else ["-fPIC", "-shared", "-lcrypto"]
    run(["cc", "-std=c11", "-Werror", "-x", "c", "-", "-I", "ios-test", "-o",
         folder / "mark.so", *flags], cwd=root, input=c_source, text=True, check=True)
    label = ctypes.CDLL(str(folder / "mark.so")).label
    label.argtypes = [ctypes.c_void_p, ctypes.c_ulong, ctypes.c_void_p]
    label.restype = ctypes.c_int
    for i in range(128):
        data = (folder / f"{i}.bin").read_bytes()
        tag = (folder / f"{i}.txt").read_text()
        out = ctypes.create_string_buffer(15)
        expected = hashlib.sha256(data).hexdigest()[:12].upper()
        if (not label(data, len(data), out) or tag != out.value.decode("ascii")
                or tag.replace(" ", "") != expected):
            raise ValueError(f"tag mismatch at {i}")
    print("MarkVectors: 128/128 Java, Mark.h and Python SHA-256 (synthetic XML/DER/BER)")
