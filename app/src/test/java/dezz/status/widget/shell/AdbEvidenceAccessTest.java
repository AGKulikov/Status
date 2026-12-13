/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.shell;

import android.app.Application;
import android.content.Context;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public final class AdbEvidenceAccessTest {
    @Test public void diagnosticsNeverCreateRepairOrOverwriteCredentials() throws IOException {
        Context app = RuntimeEnvironment.getApplication();
        File dir = app.createDeviceProtectedStorageContext().getFilesDir();
        File key = new File(dir, "adb_key");
        File pub = new File(dir, "adb_key.pub");
        ConnectionStorage storage = new ConnectionStorage(app);
        storage.save(new ConnectionStorage.Endpoint("127.0.0.1", 5555, "ADB"));

        assertEquals("key_missing", assertThrows(AdbTransport.EvidenceUnavailable.class,
                () -> AdbTransport.connectSavedLocal(app)).reason);
        assertFalse(key.exists());
        assertFalse(pub.exists());

        byte[] bad = {1, 2, 3};
        Files.write(key.toPath(), bad);
        Files.write(pub.toPath(), bad);
        assertEquals("key_unreadable", assertThrows(AdbTransport.EvidenceUnavailable.class,
                () -> AdbTransport.connectSavedLocal(app)).reason);
        assertArrayEquals(bad, Files.readAllBytes(key.toPath()));
        assertArrayEquals(bad, Files.readAllBytes(pub.toPath()));
        assertEquals("127.0.0.1", storage.load().host);
        assertEquals(5555, storage.load().port);
    }

    @Test public void absenceOfBothRoutesCannotTriggerDiscoveryOrChangeSettings() {
        Context app = RuntimeEnvironment.getApplication();
        ConnectionStorage storage = new ConnectionStorage(app);
        assertNull(storage.load());
        assertEquals("no_endpoint", assertThrows(AdbTransport.EvidenceUnavailable.class,
                () -> AdbTransport.connectSavedLocal(app)).reason);
        assertNull(storage.load());
        assertNull(PrivilegedShell.lastSuccessfulEndpoint());
    }
}
