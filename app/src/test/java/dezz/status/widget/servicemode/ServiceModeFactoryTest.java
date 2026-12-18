/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.servicemode;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Application;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import dezz.status.widget.BuildConfig;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.File;
import android.os.Process;

import dezz.status.widget.backup.BackupMaintenance;
import java.io.Closeable;
import java.io.IOException;
import java.util.Collections;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
public class ServiceModeFactoryTest {
    private Application app;
    private SharedPreferences state;
    private final ServiceModeComponentFactory factory = new ServiceModeComponentFactory();
    private final ClassLoader loader = getClass().getClassLoader();

    @Before public void init() {
        app = RuntimeEnvironment.getApplication();
        state = app.createDeviceProtectedStorageContext()
                .getSharedPreferences("natro_service_mode_self", Context.MODE_PRIVATE);
    }

    private void bootHidden() {
        assertTrue(state.edit().putBoolean("recorded", true).commit());
        ServiceModeRuntime.attach(app);
        assertTrue(ServiceModeRuntime.isHidden());
    }

    @After public void reset() {
        assertTrue(state.edit().clear().commit());
        ServiceModeRuntime.attach(app);
    }

    @Test public void onlyExplicitSelectionSuspendsStartupIncludingLegacyJournal() {
        new AppsToHideStorage(app).save(Collections.singletonMap("org.example.third", "test"));
        ServiceModeRuntime.attach(app);
        assertFalse(ServiceModeRuntime.isHidden());
        state.edit().putBoolean("recorded", true).putBoolean("prepared", true).commit();
        ServiceModeRuntime.attach(app);
        assertFalse(ServiceModeRuntime.isHidden());
        state.edit().remove("prepared").commit();
        ServiceModeRuntime.attach(app);
        assertTrue(ServiceModeRuntime.isHidden());
    }

    @Test public void futureComponentsAreDeniedWithoutLoadingTheirClasses() throws Exception {
        bootHidden();
        String missing = "example.not.loaded.FutureComponent";
        Activity activity = factory.instantiateActivity(loader, missing, new Intent());
        assertTrue(activity instanceof ServiceModeComponentFactory.ClosedActivity);
        Service off = factory.instantiateService(loader, missing, null);
        assertTrue(off instanceof ServiceModeComponentFactory.ClosedService);
        assertNull(off.onBind(null));
        assertTrue(factory.instantiateReceiver(loader, missing, new Intent())
                instanceof ServiceModeComponentFactory.ClosedReceiver);
        assertTrue(factory.instantiateProvider(loader, missing)
                instanceof ServiceModeComponentFactory.ClosedProvider);
    }

    @Test public void mergedGeelyManifestHasNoOrdinaryEntryOutsideFactory() throws Exception {
        bootHidden();
        // Robolectric's own test APK has a different manifest. Inspect the actual packaged
        // application variant, including flavor and library declarations.
        assertFalse(ServiceModeComponentFactory.recoveryActivity("dezz.status.widget.servicemode.AboutActivity"));
        String build = BuildConfig.BUILD_TYPE;
        String variant = BuildConfig.FLAVOR + Character.toUpperCase(build.charAt(0)) + build.substring(1);
        String task = "process" + Character.toUpperCase(variant.charAt(0)) + variant.substring(1)
                + "ManifestForPackage";
        File xml = new File("build/intermediates/packaged_manifests/" + variant + "/" + task
                + "/AndroidManifest.xml");
        assertTrue(xml.getAbsolutePath(), xml.isFile());
        Element application = (Element)DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(xml).getElementsByTagName("application").item(0);
        assertEquals(ServiceModeComponentFactory.class.getName(),
                application.getAttribute("android:appComponentFactory"));
        assertEquals("dezz.status.widget.StatusWidgetApplication", application.getAttribute("android:name"));
        int activities = 0, services = 0, receivers = 0, providers = 0, recovery = 0;
        NodeList nodes = application.getChildNodes();
        for (int index=0; index<nodes.getLength(); index++) {
            if (!(nodes.item(index) instanceof Element)) continue;
            Element item = (Element) nodes.item(index);
            String name = item.getAttribute("android:name");
            String process = item.getAttribute("android:process");
            // The runtime scans our UID and private process names. Catch a future global
            // process declaration rather than silently leaving it outside the shutdown set.
            assertTrue(name, process.isEmpty() || process.startsWith(":") || process.equals(app.getPackageName()));
            boolean separate = ServiceModeRuntime.RECOVERY.equals(process);
            switch (item.getTagName()) {
                case "activity":
                case "activity-alias":
                    if (name.equals(MainActivity.class.getName())) {
                        assertEquals("false", item.getAttribute("android:exported"));
                        assertTrue(name, separate);
                        recovery++;
                    } else {
                        assertFalse(name, separate);
                        assertTrue(name, factory.instantiateActivity(loader, name, null)
                                instanceof ServiceModeComponentFactory.ClosedActivity);
                        activities++;
                    }
                    break;
                case "service":
                    assertEquals(name, name.equals(KeepAliveService.class.getName()), separate);
                    assertTrue(name, factory.instantiateService(loader, name, null)
                            instanceof ServiceModeComponentFactory.ClosedService);
                    services++;
                    break;
                case "receiver":
                    if (name.equals(BootReceiver.class.getName()) || name.equals(DialerCodeReceiver.class.getName())
                            || name.equals(ResumeReceiver.class.getName())) {
                        assertEquals(name, factory.instantiateReceiver(loader, name, null).getClass().getName());
                        if (name.equals(ResumeReceiver.class.getName())) {
                            assertFalse(separate);
                            assertEquals("false", item.getAttribute("android:exported"));
                        } else assertTrue(name, separate);
                        recovery++;
                    } else {
                        assertFalse(name, separate);
                        assertTrue(name, factory.instantiateReceiver(loader, name, null)
                                instanceof ServiceModeComponentFactory.ClosedReceiver);
                        receivers++;
                    }
                    break;
                case "provider":
                    assertFalse(name, separate);
                    assertTrue(name, factory.instantiateProvider(loader, name)
                            instanceof ServiceModeComponentFactory.ClosedProvider);
                    providers++;
                    break;
            }
        }
        // Only the PIN/recovery form and three recovery receivers may bypass suspension.
        assertEquals(4, recovery);
        assertTrue(activities > 30 && services > 10 && receivers > 6 && providers >= 2);
    }

    @Test public void afterExitAndroidConstructsRealComponentsAgain() throws Exception {
        bootHidden();
        state.edit().remove("recorded").commit();
        ServiceModeRuntime.attach(app);
        assertFalse(ServiceModeRuntime.isHidden());
        assertTrue(factory.instantiateService(loader, KeepAliveService.class.getName(), null)
                instanceof KeepAliveService);
        assertTrue(factory.instantiateActivity(loader, LauncherTrampolineActivity.class.getName(), null)
                instanceof LauncherTrampolineActivity);
    }

    @Test public void noPersistentRecoveryNotificationWhenSelfSelected() {
        bootHidden();
        KeepAliveService.start(app);
        assertNull(org.robolectric.Shadows.shadowOf(app).getNextStartedService());
        assertEquals(KeepAliveService.class.getName(),
                org.robolectric.Shadows.shadowOf(app).getNextStoppedService().getComponent().getClassName());
    }

    @Test public void includesUnknownAppProcessesExcludesOwnRecoveryAndOtherPackages() {
        String pkg = app.getPackageName();
        int other = Process.myPid()+1;
        assertTrue(ServiceModeRuntime.ordinaryProcess(pkg, Process.myUid(), other, pkg));
        assertTrue(ServiceModeRuntime.ordinaryProcess(pkg, Process.myUid(), other, pkg+":newFeature"));
        assertFalse(ServiceModeRuntime.ordinaryProcess(pkg, Process.myUid(), other, pkg+":service_mode"));
        assertFalse(ServiceModeRuntime.ordinaryProcess(pkg, Process.myUid(), other, pkg+".other"));
        assertFalse(ServiceModeRuntime.ordinaryProcess(pkg, Process.myUid()+1, other, pkg));
        assertFalse(ServiceModeRuntime.ordinaryProcess(pkg, Process.myUid(), Process.myPid(), pkg));
    }

    @Test public void backupAndModeCannotOwnTheSameLease() throws Exception {
        try (Closeable first = BackupMaintenance.lockForServiceMode(app)) {
            assertThrows(IOException.class, () -> BackupMaintenance.lockForServiceMode(app));
        }
        try (Closeable next = BackupMaintenance.lockForServiceMode(app)) { assertNotNull(next); }
    }
}
