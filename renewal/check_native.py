"""Check the packaged ARM64 libraries, API 28 imports and actual DEX JNI signatures."""
import os
from pathlib import Path
import re
import subprocess
import sys
from tempfile import TemporaryDirectory
from zipfile import ZipFile


def check_library(library, entry):
    arch = Path(os.environ["ANDROID_NDK_HOME"]) / "toolchains/llvm/prebuilt/linux-x86_64"
    api = arch / "sysroot/usr/lib/aarch64-linux-android/28"

    def readelf(file, flag):
        return subprocess.check_output([arch / "bin/llvm-readelf", "-W", flag, file], text=True)

    assert "AArch64" in readelf(library, "-h")
    deps = set(re.findall(r"\(NEEDED\).*?\[(.*?)\]", readelf(library, "-d")))
    assert deps and deps <= {"libdl.so", "libm.so", "libc.so"}, deps

    def symbols(file, need):
        result = set()
        for line in readelf(file, "--dyn-syms").splitlines():
            row = line.split()
            if len(row) < 8 or not row[0].endswith(":") or row[4] not in ("GLOBAL","WEAK"):
                continue
            if (row[6] == "UND") == need:
                result.add(row[7].replace("@@", "@"))
        return result

    expected = symbols(library, True)
    exports = set().union(*(symbols(api/name, False) for name in deps))
    assert expected and not (expected - exports), sorted(expected - exports)
    assert {sym for sym in symbols(library, False) if sym.startswith("Java_")} == {
        "Java_ru_natro_renewallab_" + entry}
    print(f"{library.name} API 28: {len(expected)} dynamic imports resolved in {', '.join(sorted(deps))}")


CLASSES = {
    "Bridge": {"run": "(IIILjava/lang/String;Ljava/lang/String;[B)I",
               "approvedProfile": "(Ljava/lang/String;)[B", "lookupTargets": "()Ljava/lang/String;",
               "stopped": "()Z", "receive": "(I[B)V", "event": "(ILjava/lang/String;)V"},
    "ApplePortal": {"request": "([B[B[BLjava/lang/String;Ljava/lang/String;Ljava/lang/Object;)I"},
    "ApplePortal$Callbacks": {"receive": "([B)Z", "askCode": "()[B", "saveSession": "([B)Z"}
}


def check_dex(data, found):
    for name, methods in CLASSES.items():
        marker = f"Class descriptor  : 'Lru/natro/renewallab/{name};'"
        if marker not in data:
            continue
        assert name not in found
        found.add(name)
        block = data.split(marker, 1)[1].split("Class descriptor", 1)[0]
        for method, descriptor in methods.items():
            pattern = r"name\s*:\s*'%s'\s*type\s*:\s*'%s'" % (method, re.escape(descriptor))
            if method in ("run", "request"):
                pattern += r"\s*access[^\n]*NATIVE"
            assert re.search(pattern, block), method


def check_apk(path):
    with ZipFile(path) as apk, TemporaryDirectory() as tmp:
        assert apk.getinfo("assets/renewal/credits.txt").file_size > 0
        for lib, entry in (("librenewal.so", "Bridge_run"), ("libnatroportal.so", "ApplePortal_request")):
            file = Path(tmp) / lib
            file.write_bytes(apk.read("lib/arm64-v8a/" + lib))
            check_library(file, entry)
        found = set()
        for dex in apk.namelist():
            if re.fullmatch(r"classes\d*\.dex", dex):
                data = apk.read(dex)
                if b"Lru/natro/renewallab/" in data:
                    file = Path(tmp) / dex
                    file.write_bytes(data)
                    check_dex(subprocess.check_output(["dexdump", file], text=True, errors="replace"), found)
        assert found == set(CLASSES), found
        print("JNI: both entry points and 8 callback descriptors checked")


if __name__ == "__main__":
    if not __debug__:
        raise RuntimeError("Run without -O")
    check_apk(sys.argv[1])
