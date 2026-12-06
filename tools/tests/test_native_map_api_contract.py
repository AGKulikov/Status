"""The native Map camera API uses weak registration, unlike one-shot image callbacks."""
from contextlib import redirect_stdout
import importlib.util
import io
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile


TOOLS = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(TOOLS))
spec = importlib.util.spec_from_file_location("native_map_api_gate", TOOLS / "verify_route_event_api.py")
GATE = importlib.util.module_from_spec(spec)
spec.loader.exec_module(GATE)
MAP = "Lcom/yandex/mapkit/map/Map;"
LISTENER = "Lcom/yandex/mapkit/map/CameraListener;"
CALLBACK = ("onCameraPositionChanged", "(Lcom/yandex/mapkit/map/Map;"
            "Lcom/yandex/mapkit/map/CameraPosition;Lcom/yandex/mapkit/map/CameraUpdateReason;Z)V")


class NativeMapApiContractTest(unittest.TestCase):
    def declarations(self):
        rows = {name: {"class": name, "access": 0x601,
                      "methods": [{"name": n, "signature": s, "access": 0x401}
                                  for n, s in methods]}
                for name, methods in GATE.REQUIRED.items()}
        # Keep this observed native boundary independent of the checker's requirements.
        rows[MAP]["methods"] = [m for m in rows[MAP]["methods"]
                                if m["name"] not in ("addCameraListener", "removeCameraListener")]
        rows[MAP]["methods"] += [{"name": name, "signature": "(Ljava/lang/ref/WeakReference;)V", "access": 0x401}
                                 for name in ("addCameraListener", "removeCameraListener")]
        rows[LISTENER] = {"class": LISTENER, "access": 0x601,
                          "methods": [{"name": CALLBACK[0], "signature": CALLBACK[1], "access": 0x401}]}
        return rows

    def verify(self, rows):
        with tempfile.TemporaryDirectory() as work:
            apk = Path(work) / "native-api-fixture.apk"
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("classes.dex", b"fixture")
            with patch.object(GATE, "inspect", return_value=list(rows.values())), redirect_stdout(io.StringIO()):
                GATE.verify(apk)

    def test_observed_weak_registration_and_direct_image_callback_are_accepted(self):
        self.assertIn(("setIcon", "(Lcom/yandex/runtime/image/ImageProvider;"
                                 "Lcom/yandex/mapkit/map/IconStyle;Lcom/yandex/mapkit/map/Callback;)V"),
                      GATE.REQUIRED["Lcom/yandex/mapkit/map/PlacemarkMapObject;"])
        self.verify(self.declarations())

    def test_direct_listener_overload_cannot_replace_weak_registration(self):
        rows = self.declarations()
        for method in rows[MAP]["methods"]:
            if method["name"] in ("addCameraListener", "removeCameraListener"):
                method["signature"] = "(" + LISTENER + ")V"
        with self.assertRaisesRegex(SystemExit, "WeakReference"):
            self.verify(rows)

    def test_missing_camera_callback_is_rejected(self):
        rows = self.declarations()
        rows[LISTENER]["methods"] = []
        with self.assertRaisesRegex(SystemExit, "onCameraPositionChanged"):
            self.verify(rows)

    def test_non_interface_camera_callback_is_rejected(self):
        rows = self.declarations()
        rows[LISTENER]["access"] = 1
        with self.assertRaisesRegex(SystemExit, "must be an interface"):
            self.verify(rows)


if __name__ == "__main__":
    unittest.main()
