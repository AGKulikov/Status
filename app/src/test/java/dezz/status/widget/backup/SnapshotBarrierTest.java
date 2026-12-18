/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.backup;

import android.app.ActivityManager.RunningAppProcessInfo;
import android.app.Application;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.content.pm.ProviderInfo;
import android.os.Process;
import dezz.status.widget.media.RuntimePreferenceWriter;
import java.io.*;
import java.nio.channels.FileLock;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowContentResolver;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowBinder;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class SnapshotBarrierTest {
    private final Context app = RuntimeEnvironment.getApplication();

    private static <T> FutureTask<T> async(Callable<T> body) {
        FutureTask<T> task = new FutureTask<>(body);
        new Thread(task).start();
        return task;
    }

    @Test public void liveCaptureFlushesBothDomainsAndResumesWithoutEnteringMaintenance() throws Exception {
        SharedPreferences ce = BackupPreferences.open(app, "future", 0);
        Context de = app.createDeviceProtectedStorageContext();
        SharedPreferences device = BackupPreferences.open(de, "display", 0);
        ce.edit().putLong("id", Long.MAX_VALUE).apply();
        RuntimePreferenceWriter.put(device, "brightness", 60);
        FutureTask<Boolean> writer;
        CountDownLatch pending = new CountDownLatch(1);
        int pid = Process.myPid();
        try (AutoCloseable snapshot = async(() -> BackupMaintenance.freezeForSnapshot(app)).get(10, TimeUnit.SECONDS)) {
            assertEquals(Long.MAX_VALUE, BackupPreferencesXml.read(
                    new File(app.getDataDir(), "shared_prefs/future.xml")).get("id"));
            assertEquals(60, BackupPreferencesXml.read(
                    new File(de.getDataDir(), "shared_prefs/display.xml")).get("brightness"));
            assertThrows(IOException.class, () -> BackupMaintenance.reserveOperation(app));
            try (RandomAccessFile file = new RandomAccessFile(
                    new File(BackupMaintenance.control(app), "maintenance.lock"), "rw");
                 FileLock lock = file.getChannel().tryLock()) {
                assertNotNull("Launching a process must not see maintenance", lock);
            }
            writer = async(() -> {
                pending.countDown();
                return ce.edit().putLong("id", 321L).commit();
            });
            assertTrue(pending.await(1, TimeUnit.SECONDS));
            assertThrows(TimeoutException.class, () -> writer.get(50, TimeUnit.MILLISECONDS));
        }
        assertTrue(writer.get(2, TimeUnit.SECONDS));
        assertEquals(321L, ce.getLong("id", 0));
        assertEquals(pid, Process.myPid());
        assertFalse(new File(BackupMaintenance.control(app), "lease.json").exists());
    }

    @Test public void timedOutPreparationNeverEntersTheWriterFence() throws Exception {
        CountDownLatch proceed = new CountDownLatch(1);
        Context blocked = new ContextWrapper(app) {
            @Override public PackageManager getPackageManager() {
                try { proceed.await(3, TimeUnit.SECONDS); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
                return super.getPackageManager();
            }
        };
        try {
            assertThrows(TimeoutException.class, () -> SnapshotBarrier.start(blocked, 500, 100));
            try (Closeable manual = BackupMaintenance.reserveOperation(app)) {
                assertTrue(BackupPreferences.open(app, "open", 0).edit().putInt("v", 2).commit());
            }
        } finally { proceed.countDown(); }
    }

    @Test public void liveCaptureDoesNotOpenOrReplaceDormantFrameworkBackups() throws Exception {
        File xml = new File(app.getDataDir(), "shared_prefs/dormant.xml");
        File recovery = new File(xml.getPath() + ".bak");
        BackupPreferencesXml.write(xml, Collections.singletonMap("value", 1));
        BackupPreferencesXml.write(recovery, Collections.singletonMap("value", 2));
        try (SnapshotBarrier live = SnapshotBarrier.start(app, 1000)) {
            assertTrue(recovery.isFile());
            assertEquals(1, BackupPreferencesXml.read(xml).get("value"));
        }
        assertEquals(2, BackupPreferencesXml.read(recovery).get("value"));
    }

    @Test public void aStalledCaptureReleasesWritersButCannotReportSuccess() throws Exception {
        SharedPreferences store = BackupPreferences.open(app, "latency", 0);
        SnapshotBarrier abandoned = SnapshotBarrier.start(app, 500);
        assertTrue(async(() -> store.edit().putBoolean("resumed", true).commit()).get(3, TimeUnit.SECONDS));
        assertThrows(IOException.class, abandoned::close);
        try (Closeable ignored = BackupMaintenance.reserveOperation(app)) {
            assertTrue(store.getBoolean("resumed", false));
        }
    }

    @Test public void manualReservationAndUnfinishedRestoreRejectDailyCaptureWithoutChangingFiles() throws Exception {
        assertThrows(IOException.class, () -> BackupMaintenance.freezeForSnapshot(app));
        try (Closeable manual = BackupMaintenance.reserveOperation(app)) {
            assertThrows(IOException.class, () -> SnapshotBarrier.start(app, 500));
        }
        File journal = new File(BackupMaintenance.control(app), "restore/journal.json");
        BackupFiles.atomicWrite(journal, new byte[]{23});
        assertThrows(IOException.class, () -> SnapshotBarrier.start(app, 500));
        assertArrayEquals(new byte[]{23}, BackupFiles.read(journal, 10));
    }

    @Test public void onlyCoordinatedOrIsolatedProcessesAreAllowed() throws Exception {
        String pkg = app.getPackageName();
        RunningAppProcessInfo peer = new RunningAppProcessInfo();
        peer.pid = Process.myPid() + 1;
        peer.uid = Process.myUid();
        List<RunningAppProcessInfo> peers = Collections.singletonList(peer);
        peer.processName = pkg + ":backup";
        SnapshotBarrier.checkWriters(pkg, peers);
        peer.processName = pkg + ":renewal";
        SnapshotBarrier.checkWriters(pkg, peers);
        peer.processName = pkg + ":service_mode";
        SnapshotBarrier.checkWriters(pkg, peers);
        peer.processName = pkg + ":new-writer";
        assertThrows(IOException.class, () -> SnapshotBarrier.checkWriters(pkg, peers));
        assertThrows(IOException.class, () -> SnapshotBarrier.checkWriters(pkg, null));
    }

    @Test public void serviceTransitionAndSnapshotNeverInterleaveAndBothCanRetry() throws Exception {
        try (Closeable transition = BackupMaintenance.lockForServiceMode(app)) {
            assertThrows(IOException.class, () -> SnapshotBarrier.start(app, 1000));
            assertThrows(IOException.class, () -> BackupMaintenance.reserveOperation(app));
        }
        try (SnapshotBarrier snapshot = SnapshotBarrier.start(app, 1000)) {
            assertThrows(IOException.class, () -> BackupMaintenance.lockForServiceMode(app));
        }
        try (Closeable resumed = BackupMaintenance.lockForServiceMode(app)) {
            assertThrows(IOException.class, () -> BackupMaintenance.lockForServiceMode(app));
        }
        try (SnapshotBarrier next = SnapshotBarrier.start(app, 1000)) { assertNotNull(next); }
    }

    @Test public void busyMaintenanceReleasesServiceReservation() throws Exception {
        File root = BackupMaintenance.control(app);
        BackupFiles.directory(root);
        try (RandomAccessFile file = new RandomAccessFile(new File(root, "maintenance.lock"), "rw");
             FileLock lock = file.getChannel().tryLock()) {
            assertNotNull(lock);
            assertThrows(IOException.class, () -> BackupMaintenance.lockForServiceMode(app));
            try (Closeable free = BackupMaintenance.reserveOperation(app)) { assertNotNull(free); }
        }
    }

    @Test public void changingRecoverySettingsAndUnfinishedTransitionsRejectSnapshot() throws Exception {
        File prefs = new File(app.createDeviceProtectedStorageContext().getDataDir(), "shared_prefs");
        File pin = new File(prefs, app.getPackageName() + "_pin.xml");
        BackupPreferencesXml.write(pin, Collections.singletonMap("pin_hash", "first"));
        SnapshotBarrier active = SnapshotBarrier.start(app, 2000);
        BackupPreferencesXml.write(pin, Collections.singletonMap("pin_hash", "second"));
        assertThrows(IOException.class, active::close);
        File self = new File(prefs, "natro_service_mode_self.xml");
        BackupPreferencesXml.write(self, Collections.singletonMap("recorded", true));
        assertThrows(IOException.class, () -> SnapshotBarrier.start(app, 1000));
        BackupPreferencesXml.write(self, Collections.singletonMap("explicit_history", true));
        try (SnapshotBarrier resumed = SnapshotBarrier.start(app, 1000)) { assertNotNull(resumed); }
    }

    @Test public void installedNavigatorRequiresTypedReadbackAndNeverExportsTheLease() throws Exception {
        PackageInfo nav = new PackageInfo();
        nav.packageName = "ru.yandex.yandexnavi";
        nav.applicationInfo = new ApplicationInfo();
        nav.applicationInfo.packageName = nav.packageName;
        nav.applicationInfo.uid = Process.myUid() + 91;
        Shadows.shadowOf(app.getPackageManager()).installPackage(nav);
        Bundle response = new Bundle();
        String authority = app.getPackageName() + ".backup.navigator";
        ContentProvider provider = new ContentProvider() {
            @Override public Bundle call(String method, String arg, Bundle extras) {
                assertEquals("dailySnapshot", method);
                assertNull(extras);
                return new Bundle(response);
            }
            @Override public boolean onCreate() { return true; }
            @Override public Cursor query(Uri uri, String[] p, String s, String[] a, String o) { return null; }
            @Override public String getType(Uri uri) { return null; }
            @Override public Uri insert(Uri uri, ContentValues v) { throw new AssertionError(); }
            @Override public int delete(Uri uri, String s, String[] a) { throw new AssertionError(); }
            @Override public int update(Uri uri, ContentValues v, String s, String[] a) { throw new AssertionError(); }
        };
        ProviderInfo info = new ProviderInfo();
        info.authority = authority;
        provider.attachInfo(app, info);
        ShadowContentResolver.registerProviderInternal(authority, provider);
        NavigatorBackup bridge = new NavigatorBackup(app);
        ExecutionException missing = assertThrows(ExecutionException.class,
                () -> async(bridge::dailySnapshot).get(3, TimeUnit.SECONDS));
        assertTrue(missing.getCause() instanceof IOException);
        response.putString("values", "[{}]");
        assertThrows(ExecutionException.class, () -> async(bridge::dailySnapshot).get(3, TimeUnit.SECONDS));
        response.putString("values", BackupPreferencesXml.encode(Collections.singletonMap("x", 42)).toString());
        response.putString("token", "lease");
        JSONObject data = async(bridge::dailySnapshot).get(3, TimeUnit.SECONDS);
        assertTrue(data.getBoolean("installed"));
        assertFalse(data.has("token"));
        assertEquals(42, BackupPreferencesXml.decode(data.getJSONArray("values")).get("x"));
    }

    @Test public void missingNavigatorIsExplicitAndOtherUidsCannotInitiateDailyBackupOrRestore() throws Exception {
        assertFalse(async(() -> new NavigatorBackup(app).dailySnapshot()).get(3, TimeUnit.SECONDS).getBoolean("installed"));
        NavigatorBackupProvider provider = new NavigatorBackupProvider();
        ProviderInfo info = new ProviderInfo();
        info.authority = app.getPackageName() + ".backup.navigator";
        provider.attachInfo(app, info);
        ShadowBinder.setCallingUid(Process.myUid() + 1234);
        try {
            assertThrows(SecurityException.class, () -> provider.call("dailySnapshot", null, null));
            assertThrows(SecurityException.class, () -> provider.call("helperReturn", null, null));
        } finally { ShadowBinder.setCallingUid(Process.myUid()); }
    }
}
