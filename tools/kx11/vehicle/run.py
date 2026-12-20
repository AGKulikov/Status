#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Compile unmodified Natro sources. Test doubles never enter an Android source set."""
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
COMMON = "app/src/main/java/dezz/status/widget/"
GEELY = "app/src/geely/java/dezz/status/widget/car/"
SOURCES = ([COMMON + name + ".java" for name in (
    "BrickType", "EcarxParkingWindowPolicy", "NavigatorWindowFramePolicy",
    "car/CarControlCommand", "car/CarControlDescriptor", "car/CarControlState",
    "car/CarDiagnosticValue", "car/CarTelemetryDescriptor", "car/CarIntegration",
    "car/NoCarIntegration", "car/EcarxAdasSignalCatalog", "car/EcarxExternalOverlayPolicy",
    "car/EcarxSignalDecoder")]
    + [GEELY + name + ".java" for name in ("EcarxSignalFallback", "EcarxHudModeAccess")])

# Type-only scaffolding and unused Android logging. No production logic lives here.
SHELLS = {
    "androidx.annotation.NonNull": "@interface NonNull {}",
    "androidx.annotation.Nullable": "@interface Nullable {}",
    "android.os.Parcelable": "interface Parcelable {}",
    "android.car.CarNotConnectedException": "class CarNotConnectedException extends Exception {}",
    "android.content.Context": "class Context { public Context getApplicationContext(){return this;} }",
    "android.util.Log": """class Log {
        public static int d(String t, String m, Throwable... e){return 0;}
        public static int w(String t, String m, Throwable... e){return 0;}
    }""",
    "ecarx.car.hardware.annotation.ApiResult": "enum ApiResult { SUCCEED, FAILED }",
    "ecarx.car.hardware.vehicle.PATypes": """class PATypes {
        public record PA_HudDispModSetgReq(int getData) {}
    }""",
    "ecarx.car.hardware.vehicle.ECarXCarSetManager": """class ECarXCarSetManager {
        public final ECarXCarProfiletransferManager profile = new ECarXCarProfiletransferManager();
        public ECarXCarProfiletransferManager getECarXCarProfiletransferManager(){return profile;}
    }""",
    "ecarx.car.ECarXCar": """class ECarXCar {
        public static final String PA_SERVICE = "car_publicattribute";
        public final ecarx.car.hardware.vehicle.ECarXCarSetManager settings =
            new ecarx.car.hardware.vehicle.ECarXCarSetManager();
        public Object getCarManager(String name){ return PA_SERVICE.equals(name) ? settings : null; }
    }""",
    "ecarx.car.hardware.ECarXCarPropertyValue":
        "record ECarXCarPropertyValue(int getPropertyId, Object getValue) {}",
    "ecarx.car.hardware.signal.SignalFilter": """class SignalFilter {
        final java.util.Set<Integer> ids = new java.util.LinkedHashSet<>();
        public void add(Integer id){ids.add(id);}
    }""",
}


def replay(out):
    android, vendor = [], []
    for fqn, shell in SHELLS.items():
        package, name = fqn.rsplit(".", 1)
        path = out / (name + ".java")
        path.write_text(f"package {package}; public {shell}\n", encoding="utf-8")
        (android if fqn.startswith("android") else vendor).append(path)
    javac = ["javac"] if shutil.which("javac") else ["java", "-m", "jdk.compiler/com.sun.tools.javac.Main"]
    # Compile production against this checkout's actual SDK, including a compile-only
    # probe for the reflective signal path. Never run vendor code on the host JVM.
    sdk = ROOT / "app/libs/geely/ecarx-adaptapi.jar"
    if not sdk.is_file():
        raise FileNotFoundError(sdk)
    compile_java = [*javac, "-encoding", "UTF-8", "-proc:none", "-d", out, "-classpath"]
    probe = HERE / "SignalContract.java"
    subprocess.run([*compile_java, sdk, *SOURCES, *android, probe],
                   check=True, timeout=60, cwd=ROOT)
    fixtures = sorted(path for path in HERE.glob("*.java") if path != probe)
    subprocess.run([*compile_java, out, *vendor, *fixtures],
                   check=True, timeout=60, cwd=ROOT)
    result = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", out,
                             "dezz.status.widget.car.VehicleReplay"],
                            check=True, timeout=30, stdout=subprocess.PIPE,
                            encoding="utf-8", cwd=ROOT)
    rows = []
    for line in result.stdout.splitlines():
        name, detail = line.split("\t", 1)
        if name == "signals.selector_epoch" and detail == "STALE_P":
            rows.append({"name": name, "ok": False, "observation": "STALE_P",
                         "detail": "После переподключения 31414=3 до нового 31385 вызвал onGear(P) из прежнего сеанса"})
        else:
            rows.append({"name": name, "ok": True, "detail": detail})
    expected = {"signals.selector_epoch", "car.unavailable", "hud.guard", "hud.feedback", "hud.disconnect",
                "signals.boot", "signals.camera", "signals.gear", "signals.retry",
                "signals.release", "parking.target", "parking.freshness"}
    if len(rows) != len(expected) or {item["name"] for item in rows} != expected:
        raise ValueError("Incomplete, unknown or duplicate cases")
    return rows


if __name__ == "__main__":
    try:
        with tempfile.TemporaryDirectory(prefix="kx11-vehicle-") as tmp:
            cases = replay(Path(tmp))
    except (subprocess.SubprocessError, OSError, ValueError) as exc:
        print(exc, file=sys.stderr)
        cases = [{"name": "vehicle", "ok": False, "detail": "Ошибка сборки или выполнения прогона JVM"}]
    print(json.dumps({"cases": cases, "production": SOURCES}, ensure_ascii=False))
    sys.exit(int(not all(item["ok"] for item in cases)))
