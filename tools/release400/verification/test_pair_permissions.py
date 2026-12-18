"""Negative checks for the Geely permission boundary."""
from pathlib import Path
import runpy
import unittest

check = runpy.run_path(str(Path(__file__).resolve().parents[1] / "independent_apk_review.py"))["permission_delta"]
SERVICE = "ru.natro.statuswidget.permission.SERVICE_MODE_INTERNAL"
WIFI = "android.permission.CHANGE_WIFI_MULTICAST_STATE"
DECL = "permission: " + SERVICE
USE = "uses-permission: name='{}'"
OLD = [USE.format("android.permission.ACCESS_WIFI_STATE")]
NEW = OLD + [DECL, USE.format(WIFI), USE.format(SERVICE)]
TREE = f"""    E: permission (line=91)
      A: android:name(0x01010003)="{SERVICE}" (Raw: "{SERVICE}")
      A: android:protectionLevel(0x01010009)=(type 0x11)0x2
    E: uses-permission (line=95)
      A: android:name(0x01010003)="{SERVICE}"
"""


class PermissionsTest(unittest.TestCase):
    def test_strict_delta(self):
        self.assertEqual(check("natro", OLD, NEW[::-1], TREE), [WIFI, SERVICE])
        self.assertEqual(check("navigator", OLD, OLD, ""), [])

    def test_missing_extra_or_duplicate(self):
        for rows in [NEW[:i] + NEW[i+1:] for i in range(len(NEW))] + [
                NEW + [DECL], NEW + [USE.format("android.permission.CAMERA")]]:
            with self.assertRaises(ValueError):
                check("natro", OLD, rows, TREE)
        with self.assertRaises(ValueError):
            check("navigator", OLD, NEW, TREE)

    def test_protection_must_belong_to_this_declaration_and_be_signature_only(self):
        for tree in ["", TREE * 2, TREE.replace(SERVICE, "other"),
                     TREE.replace("0x2", "0x0"), TREE.replace("0x2", "0x1"),
                     TREE.replace("0x2", "0x12"),
                     TREE.replace("      A: android:protectionLevel", "    E: permission (line=2)\n      A: android:protectionLevel")]:
            with self.assertRaises(ValueError):
                check("natro", OLD, NEW, tree)
