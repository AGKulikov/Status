"""Check the ARM64 ABI and JNI contracts of the library extracted from the delivered APK."""
import os
from pathlib import Path
import re
import subprocess
import sys

def check_library(library, dex):
    arch = Path(os.environ["ANDROID_NDK_HOME"]) / "toolchains/llvm/prebuilt/linux-x86_64"
    api = arch / "sysroot/usr/lib/aarch64-linux-android/28"
    def readelf(file, flag):
        return subprocess.check_output([arch / "bin/llvm-readelf", "-W", flag, file], text=True)
    deps = set(re.findall(r"\(NEEDED\).*?\[(.*?)\]",readelf(library,"-d")))
    assert deps and deps <= {"libdl.so", "libm.so", "libc.so"}, deps
    def symbols(file, need):
        result = set()
        for line in readelf(file, "--dyn-syms").splitlines():
            row = line.split()
            if len(row) < 8 or not row[0].endswith(":") or row[4] not in ("GLOBAL","WEAK"):
                continue
            if (row[6]=="UND") == need:
                result.add(row[7].replace("@@","@"))
        return result
    expected = symbols(library, True)
    exports = set().union(*(symbols(api/name, False) for name in deps))
    assert expected and not (expected - exports), sorted(expected - exports)
    print(f"ARM64 API 28: {len(expected)} dynamic imports resolved in {', '.join(sorted(deps))}")
    data = dex.read_text()
    methods = data.split("Class descriptor  : 'Lru/natro/renewallab/Bridge;'")[1].split("Class descriptor")[0]
    for method, descriptor in {
            "run":"(IIILjava/lang/String;Ljava/lang/String;[B)I",
            "approvedProfile":"(Ljava/lang/String;)[B", "lookupTargets":"()Ljava/lang/String;", "stopped":"()Z", "receive":"(I[B)V", "event":"(ILjava/lang/String;)V"}.items():
        pattern = r"name\s*:\s*'%s'\s*type\s*:\s*'%s'" % (method,re.escape(descriptor))
        if method=="run":
            pattern += r"\s*access[^\n]*NATIVE"
        assert re.search(pattern, methods), method
    print("JNI: native entry point and 5 callback descriptors checked")

if __name__ == "__main__":
    check_library(Path(sys.argv[1]), Path(sys.argv[2]))
