"""Run Route A's cache decisions against recorded refresh calls on synthetic GATT owners.

The Java methods, cache threshold, ATT status mapping and inventory are from the
working tree. The framework, registration evidence and diagnostics are fixtures.
"""
from pathlib import Path
import re
import subprocess
import tempfile
import unittest

from test_map_visibility_recovery import ROOT, method


FIXTURE = r"""
package dezz.status.widget.phone.transport.v2;

public final class ConnectionCacheReplay {
    static final class Build {
        static final class VERSION { static int SDK_INT = 28; }
        static final class VERSION_CODES { static final int P = 28; }
    }

    public static final class BluetoothGatt {
        static final int GATT_SUCCESS = 0;
        int calls;
        public boolean refresh() { calls++; return true; }
    }

    static final class GattOwner {
        final Object ownerToken = new Object();
        final BluetoothGatt gatt = new BluetoothGatt();
        boolean cacheRefreshRequested, connected;
        boolean registrationProven = true;
    }

    private int cacheSensitiveFailures;
    private void reportPlatformDiagnostic(Object token, String detail) {}
    PRODUCTION

    private static void check(boolean ok, String detail) {
        if (!ok) throw new AssertionError(detail);
    }

    private void beforeLink() {
        for (int i = 0; i < 17; i++) {
            GattOwner owner = new GattOwner();
            noteCacheSensitiveFailure(owner, 133, "connection");
            maybeRefreshGattCache(owner);
            check(!owner.cacheRefreshRequested && owner.gatt.calls == 0,
                    "pre-link 133 caused a cache refresh at client " + i);
        }
        check(cacheSensitiveFailures == 0, "pre-link failures polluted the next client");
    }

    private void mixedEvidence() {
        GattOwner one = new GattOwner();
        noteCacheSensitiveFailure(one, 1, "descriptor_write");
        maybeRefreshGattCache(one);
        check(one.gatt.calls == 0 && cacheSensitiveFailures == 1, "first invalid handle");
        GattOwner offline = new GattOwner();
        noteCacheSensitiveFailure(offline, 133, "connection");
        maybeRefreshGattCache(offline);
        check(cacheSensitiveFailures == 1 && offline.gatt.calls == 0,
                "pre-link 133 must neither advance nor erase existing ATT evidence");
        GattOwner two = new GattOwner();
        noteCacheSensitiveFailure(two, 1, "characteristic_read");
        maybeRefreshGattCache(two);
        check(two.gatt.calls == 1 && cacheSensitiveFailures == 0,
                "second invalid handle should trigger one guarded refresh");
    }

    private void establishedLink() {
        for (String stage : new String[]{"connection", "service_discovery", "descriptor_write"}) {
            for (int i = 0; i < 2; i++) {
                GattOwner owner = new GattOwner();
                owner.connected = true;
                noteCacheSensitiveFailure(owner, 133, stage);
                maybeRefreshGattCache(owner);
                check(owner.gatt.calls == i, "lost established-link recovery at " + stage);
            }
        }
    }

    private void inventory() {
        IphoneGattInventoryV2 missingHelper = new IphoneGattInventoryV2(
                false, true, true, true, true, true, true, true, true, true);
        IphoneGattInventoryV2 missingAncs = new IphoneGattInventoryV2(
                true, true, true, true, true, false, false, false, false, true);
        GattOwner owner = new GattOwner();
        noteServiceInventory(owner, 0, missingHelper);
        noteServiceInventory(owner, 0, missingAncs);
        check(cacheSensitiveFailures == 0 && !owner.cacheRefreshRequested,
                "complete F201 with unpublished ANCS should clear suspicion");
        for (int i = 0; i < 2; i++) {
            owner = new GattOwner();
            noteServiceInventory(owner, 0, missingHelper);
            maybeRefreshGattCache(owner);
            check(owner.gatt.calls == i, "incomplete F201 should retain the two-failure threshold");
        }
    }

    private void guards() {
        GattOwner owner = new GattOwner();
        owner.cacheRefreshRequested = true;
        owner.registrationProven = false;
        maybeRefreshGattCache(owner);
        check(owner.gatt.calls == 0, "unproven registration");
        owner.registrationProven = true;
        Build.VERSION.SDK_INT = 29;
        maybeRefreshGattCache(owner);
        check(owner.gatt.calls == 0, "Android Q");
        Build.VERSION.SDK_INT = 28;
        maybeRefreshGattCache(owner);
        check(owner.gatt.calls == 1, "confirmed Android P owner");
    }

    public static void main(String[] args) throws Exception {
        ConnectionCacheReplay.class.getDeclaredMethod(args[0]).invoke(new ConnectionCacheReplay());
    }
}
"""


class AncsConnectionCacheTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        temp = tempfile.TemporaryDirectory(prefix="ancs-connection-cache-")
        cls.addClassCleanup(temp.cleanup)
        cls.folder = Path(temp.name)
        root = ROOT / "app/src/main/java/dezz/status/widget/phone/transport/v2"
        cls.source = (root / "android/AndroidCentralTransportV2.java").read_text()
        threshold = re.search(r"private static final int CACHE_REFRESH_FAILURE_THRESHOLD = \d+;",
                              cls.source).group()
        methods = [method(cls.source, "private void " + name + "(") for name in (
            "noteCacheSensitiveFailure", "noteServiceInventory", "maybeRefreshGattCache")]
        harness = cls.folder / "ConnectionCacheReplay.java"
        harness.write_text(FIXTURE.replace("PRODUCTION", "\n".join([threshold, *methods])))
        subprocess.run(["java", "com.sun.tools.javac.Main", "-d", str(cls.folder),
                        str(harness), str(root / "GattResultV2.java"),
                        str(root / "IphoneGattInventoryV2.java")], check=True)

    def replay(self, case):
        result = subprocess.run(["java", "-cp", str(self.folder),
                                 "dezz.status.widget.phone.transport.v2.ConnectionCacheReplay", case],
                                capture_output=True, text=True)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_pre_link_133_does_not_refresh_cache(self):
        self.replay("beforeLink")

    def test_pre_link_133_preserves_invalid_handle_history(self):
        self.replay("mixedEvidence")

    def test_disconnect_and_discovery_133_still_count(self):
        callback = method(self.source, "private void handleConnectionState(")
        # A disconnect callback must classify the previous state before overwriting it.
        self.assertLess(callback.index('noteCacheSensitiveFailure(exact, status, "connection")'),
                        callback.index("owner.connected ="))
        self.replay("establishedLink")

    def test_missing_helper_is_distinct_from_unpublished_ancs(self):
        self.replay("inventory")

    def test_refresh_requires_confirmed_registration_on_supported_sdk(self):
        self.replay("guards")


if __name__ == "__main__":
    unittest.main()
