package ru.natro.renewallab;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.os.Looper;
import android.os.Message;
import java.io.File;
import android.widget.TextView;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.Certificate;
import java.util.*;
import java.util.concurrent.TimeUnit;
import javax.crypto.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowConnectivityManager;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowPendingIntent;
import org.robolectric.shadows.ShadowService;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

/** Real AES-GCM and Android file storage. A disposable JVM key stands in for AndroidKeyStore. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE, sdk=28, qualifiers="w1760dp-h720dp-land-mdpi")
@LooperMode(LooperMode.Mode.PAUSED)
public class VaultCycleTest {
    private static final String PAIR="natro_lab_rp_v1";
    private static SecretKey key;
    private final Provider provider=new Provider("VaultFixture",1.0,"Test only") {{
        put("KeyStore.AndroidKeyStore",Store.class.getName());
    }};
    private Context context;
    private File state;
    private Vault vault;

    public static class Store extends KeyStoreSpi {
        public boolean engineContainsAlias(String alias) { return PAIR.equals(alias) && key!=null; }
        public Key engineGetKey(String alias,char[] pass) { return engineContainsAlias(alias)?key:null; }
        public void engineDeleteEntry(String alias) { if (PAIR.equals(alias)) key=null; }
        public void engineLoad(InputStream in,char[] pass) { }
        public void engineStore(OutputStream out,char[] pass) { throw new AssertionError(); }
        public Certificate[] engineGetCertificateChain(String s) { throw new AssertionError(); }
        public Certificate engineGetCertificate(String s) { throw new AssertionError(); }
        public Date engineGetCreationDate(String s) { throw new AssertionError(); }
        public void engineSetKeyEntry(String s,Key k,char[] p,Certificate[] c) { throw new AssertionError(); }
        public void engineSetKeyEntry(String s,byte[] k,Certificate[] c) { throw new AssertionError(); }
        public void engineSetCertificateEntry(String s,Certificate c) { throw new AssertionError(); }
        public Enumeration<String> engineAliases() { throw new AssertionError(); }
        public int engineSize() { throw new AssertionError(); }
        public boolean engineIsKeyEntry(String s) { throw new AssertionError(); }
        public boolean engineIsCertificateEntry(String s) { throw new AssertionError(); }
        public String engineGetCertificateAlias(Certificate c) { throw new AssertionError(); }
    }

    @Before public void setup() throws Exception {
        context=RuntimeEnvironment.getApplication();
        org.robolectric.shadows.ShadowUserManager users=Shadow.extract(context.getSystemService(android.os.UserManager.class));
        users.setUserUnlocked(true);
        ConnectivityManager cm=context.getSystemService(ConnectivityManager.class);
        ShadowConnectivityManager network=Shadow.extract(cm);
        network.clearAllNetworks(); // Never reach discovery, a provider or an iPhone.
        assertEquals(0,cm.getAllNetworks().length);
        state=new File(context.getNoBackupFilesDir(),"natro-renewal/state");
        vault=new Vault(context);
        newKey();
        assertEquals(1,Security.insertProviderAt(provider,1));
    }

    private static void newKey() throws Exception {
        KeyGenerator generator=KeyGenerator.getInstance("AES");
        generator.init(256);
        key=generator.generateKey();
    }

    @After public void reset() throws Exception {
        try {
            if (vault!=null) vault.forget();
        } finally {
            if (Security.getProvider(provider.getName())==provider) Security.removeProvider(provider.getName());
            key=null;
        }
    }

    private void optIn() throws Exception {
        if (!vault.exists()) vault.save(new byte[]{1,2,3});
        String hash=new String(new char[64]).replace('\0','A');
        vault.saveCycle("1|Y|"+hash+"|"+hash+"|2030-01-01T08:30|P|fixture.invalid|"+
            new String(new char[32]).replace('\0','b')+"|0123456789abcdef0123456789abcdef");
        assertTrue(AutoService.enabled(vault));
    }

    @Test public void onlyUnlockedLifecycleForwardsExplicitWakeBeforeConsentCheck() throws Exception {
        ShadowApplication app=Shadow.extract(RuntimeEnvironment.getApplication());
        org.robolectric.shadows.ShadowUserManager users=Shadow.extract(context.getSystemService(android.os.UserManager.class));
        app.clearBroadcastIntents();
        AutoService.Boot.forward(context,Intent.ACTION_BOOT_COMPLETED);
        assertTrue(app.getBroadcastIntents().isEmpty()); // no saved pair
        optIn();
        users.setUserUnlocked(false);
        app.clearBroadcastIntents();
        String quick="android.intent.action.QUICKBOOT_POWERON";
        AutoService.Boot.forward(context,quick);
        AutoService.Boot.forward(context,Intent.ACTION_MY_PACKAGE_REPLACED);
        assertTrue(app.getBroadcastIntents().isEmpty());
        new AutoService.Boot().onReceive(context,new Intent(AutoService.Boot.WAKE));
        assertNull(app.getNextStartedService());
        users.setUserUnlocked(true);
        app.clearBroadcastIntents();
        AutoService.Boot.forward(context,Intent.ACTION_LOCKED_BOOT_COMPLETED);
        AutoService.Boot.forward(context,Intent.ACTION_SCREEN_ON);
        AutoService.Boot.forward(context,null);
        assertTrue(app.getBroadcastIntents().isEmpty());
        for(String action:new String[]{Intent.ACTION_BOOT_COMPLETED,quick,Intent.ACTION_USER_UNLOCKED,
                Intent.ACTION_MY_PACKAGE_REPLACED}) {
            app.clearBroadcastIntents();
            AutoService.Boot.forward(context,action);
            assertEquals(1,app.getBroadcastIntents().size());
            Intent wake=app.getBroadcastIntents().get(0);
            assertEquals(AutoService.Boot.class.getName(),wake.getComponent().getClassName());
            assertEquals(AutoService.Boot.WAKE,wake.getAction());
            assertNull(wake.getExtras());
            new AutoService.Boot().onReceive(context,wake);
            assertEquals(AutoService.class.getName(),app.getNextStartedService().getComponent().getClassName());
        }
    }

    @Test public void bootAndUpgradeMustHaveCurrentConsent() throws Exception {
        ShadowApplication app=Shadow.extract(RuntimeEnvironment.getApplication());
        AutoService.Boot boot=new AutoService.Boot();
        Intent reboot=new Intent(AutoService.Boot.WAKE);
        Intent update=new Intent(AutoService.Boot.WAKE);
        boot.onReceive(context,reboot);
        vault.save(new byte[]{1,2,3});
        boot.onReceive(context,update);
        assertNull(app.getNextStartedService());
        optIn();
        boot.onReceive(context,null);
        boot.onReceive(context,new Intent());
        boot.onReceive(context,new Intent(Intent.ACTION_PACKAGE_REPLACED));
        boot.onReceive(context,new Intent(Intent.ACTION_BOOT_COMPLETED));
        assertNull(app.getNextStartedService());
        for (Intent event:new Intent[]{reboot,update}) {
            boot.onReceive(context,event);
            Intent request=app.getNextStartedService();
            assertNotNull(request);
            assertEquals(AutoService.class.getName(),request.getComponent().getClassName());
            assertNull(request.getExtras());
            assertNull(app.getNextStartedService());
        }
        Cycle.disable(vault);
        boot.onReceive(context,reboot);
        assertNull(app.getNextStartedService());
        vault.clearCycle();
        optIn();
        vault.forget();
        newKey();
        vault.save(new byte[]{4,5,6});
        assertFalse(AutoService.enabled(new Vault(context)));
        boot.onReceive(context,update);
        assertNull(app.getNextStartedService());
        rejectedRestart();
    }

    // Count only this service's pending watcher, not framework callbacks.
    private int watchers(AutoService service) {
        Object watch=ReflectionHelpers.getField(service,"watch");
        Message m=ReflectionHelpers.getField(Looper.getMainLooper().getQueue(),"mMessages");
        int count=0;
        for (;m!=null;m=ReflectionHelpers.getField(m,"next"))
            if (m.getCallback()==watch) count++;
        return count;
    }

    private void rejectedRestart() {
        ServiceController<AutoService> controller=Robolectric.buildService(AutoService.class).create();
        AutoService service=controller.get();
        ShadowService state=Shadow.extract(service);
        try {
            assertEquals(Service.START_NOT_STICKY,service.onStartCommand(null,0,1));
            assertTrue(state.isStoppedBySelf());
            assertFalse(AutoService.alive);
            assertEquals(0,watchers(service));
        } finally { controller.destroy(); }
        assertTrue(state.isForegroundStopped());
    }

    @Test public void allStartsOnceAndStopsOnRejectedSession() throws Exception {
        vault.save(new byte[]{3,4});
        assertTrue(vault.enableBatch("ABCD123456",new byte[]{4,3,2}));
        assertTrue(AutoService.enabled(vault));
        ServiceController<AutoService> controller=Robolectric.buildService(AutoService.class).create();
        AutoService service=controller.get();
        ShadowApplication app=Shadow.extract(RuntimeEnvironment.getApplication());
        try {
            AutoService.refreshNow(context);
            Intent request=app.getNextStartedService();
            assertNotNull(request);
            assertNull(request.getExtras());
            assertEquals(Service.START_STICKY,service.onStartCommand(request,0,1));
            assertEquals(Service.START_STICKY,service.onStartCommand(request,0,2));
            assertEquals(1,watchers(service));
            BatchState old=vault.batch();
            assertTrue(vault.disableBatch(old));
            assertTrue(vault.enableBatch("ABCD123456",new byte[]{8,7}));
            ReflectionHelpers.callInstanceMethod(service,"rejectedLogin");
            assertTrue(AutoService.alive);
            assertFalse(AutoService.needsLogin);
            assertTrue(vault.disableBatch(vault.batch()));
            ReflectionHelpers.callInstanceMethod(service,"rejectedLogin");
            assertFalse(AutoService.alive);
            assertTrue(AutoService.needsLogin);
            assertEquals(0,watchers(service));
            assertFalse(AutoService.enabled(vault));
        } finally { AutoService.clearLoginReminder(context); controller.destroy(); }
    }

    @Test public void foregroundStickyStartIsIdempotentAndRevocable() throws Exception {
        rejectedRestart();
        optIn();
        ServiceController<AutoService> controller=Robolectric.buildService(AutoService.class).create();
        AutoService service=controller.get();
        ShadowService state=Shadow.extract(service);
        ShadowLooper main=Shadow.extract(Looper.getMainLooper());
        try {
            assertEquals(Service.START_STICKY,service.onStartCommand(new Intent(context,AutoService.class),0,1));
            assertTrue(AutoService.alive);
            ShadowApplication app=Shadow.extract(RuntimeEnvironment.getApplication());
            new AutoService.Boot().onReceive(context,new Intent(AutoService.Boot.WAKE));
            assertNull(app.getNextStartedService());
            assertFalse(state.isStoppedBySelf());
            Notification notice=state.getLastForegroundNotification();
            assertNotNull(notice);
            assertTrue(state.isLastForegroundNotificationAttached());
            assertTrue(state.getLastForegroundNotificationId()>0);
            assertTrue((notice.flags&Notification.FLAG_ONGOING_EVENT)!=0);
            NotificationManager manager=context.getSystemService(NotificationManager.class);
            assertNotNull(manager.getNotificationChannel(notice.getChannelId()));
            assertFalse(notice.extras.toString().contains("fixture.invalid"));
            ShadowPendingIntent tap=Shadow.extract(notice.contentIntent);
            assertEquals(Lab.class.getName(),tap.getSavedIntent().getComponent().getClassName());
            for (int i=2;i<=5;i++)
                assertEquals(Service.START_STICKY,service.onStartCommand(null,0,i));
            assertEquals(1,watchers(service));
            main.idleFor(3,TimeUnit.SECONDS);
            assertEquals(1,watchers(service));
            Cycle.disable(vault);
            assertEquals(Service.START_NOT_STICKY,service.onStartCommand(null,0,6));
            assertTrue(state.isStoppedBySelf());
            assertFalse(AutoService.alive);
            assertEquals(0,watchers(service));
        } finally { controller.destroy(); }
        assertFalse(AutoService.alive);
        assertTrue(state.isForegroundStopped());
        assertTrue(state.getNotificationShouldRemoved());
        assertEquals(0,watchers(service));
        rejectedRestart();
    }

    @Test public void userCanDisableOfflineWithoutLosingPairOrPendingHistory() throws Exception {
        optIn();
        ShadowApplication app=Shadow.extract(RuntimeEnvironment.getApplication());
        ShadowLooper main=Shadow.extract(Looper.getMainLooper());
        ActivityController<Lab> ui=Robolectric.buildActivity(Lab.class);
        ui.get().setTheme(android.R.style.Theme_Material_NoActionBar);
        ui.setup();
        try {
            main.idle();
            assertEquals(AutoService.class.getName(),app.getNextStartedService().getComponent().getClassName());
            TextView run=ReflectionHelpers.getField(ui.get(),"run");
            assertTrue(run.isShown() && run.isEnabled());
            assertEquals("Отключить авто",run.getText().toString());
            assertTrue(run.performClick());
            main.idle();
            assertEquals(AutoService.class.getName(),app.getNextStoppedService().getComponent().getClassName());
            assertFalse(AutoService.enabled(vault));
            Cycle after=Cycle.decode(vault.cycle());
            assertTrue(after.pending);
            assertTrue(after.host.isEmpty() && after.token.isEmpty());
            assertArrayEquals(new byte[]{1,2,3},vault.read());
            assertEquals("Проверить",run.getText().toString());
            ui.pause().stop().restart().start().resume().visible();
            main.idleFor(3,TimeUnit.SECONDS);
            assertNull(app.getNextStartedService());
        } finally { ui.pause().stop().destroy(); }
    }

    @Test public void encryptedCycleHasFreshNonceAndSurvivesReopening() throws Exception {
        assertFalse(vault.hasCycle());
        assertEquals("",vault.cycle());
        assertThrows(Exception.class,()->vault.saveCycle("on"));
        vault.preflight();
        vault.save(new byte[]{1,2,3});
        String max=new String(new char[512]).replace('\0','x');
        vault.saveCycle(max);
        assertTrue(vault.hasCycle());
        byte[] first=Files.readAllBytes(state.toPath());
        assertFalse(new String(first,StandardCharsets.ISO_8859_1).contains(max));
        assertEquals(max,new Vault(context).cycle());
        vault.saveCycle(max);
        assertFalse(Arrays.equals(first,Files.readAllBytes(state.toPath())));
        for (String bad:new String[]{null,"",max+"x","да","\uD800"})
            assertThrows(IllegalArgumentException.class,()->vault.saveCycle(bad));
        assertEquals(max,vault.cycle());
        vault.clearCycle();
        assertEquals("",vault.cycle());
        assertArrayEquals(new byte[]{1,2,3},vault.read());
        vault.saveCycle("pending");
        vault.forget();
        assertFalse(vault.exists());
        assertFalse(vault.hasCycle());
        assertNull(key);
    }

    @Test public void damagedRecordCannotResumeService() throws Exception {
        optIn();
        byte[] data=Files.readAllBytes(state.toPath());
        data[data.length-1]^=1;
        Files.write(state.toPath(),data);
        assertThrows(Exception.class,vault::cycle);
        assertThrows(Exception.class,()->vault.saveCycle("on"));
        assertThrows(Exception.class,vault::read);
        new AutoService.Boot().onReceive(context,new Intent(AutoService.Boot.WAKE));
        ShadowApplication app=Shadow.extract(RuntimeEnvironment.getApplication());
        assertNull(app.getNextStartedService());
        rejectedRestart();
    }

    @Test public void replacementKeystoreCannotResumeService() throws Exception {
        optIn();
        newKey();
        assertThrows(Exception.class,vault::cycle);
        assertThrows(Exception.class,()->new Vault(context).saveCycle("on"));
        new AutoService.Boot().onReceive(context,new Intent(AutoService.Boot.WAKE));
        ShadowApplication app=Shadow.extract(RuntimeEnvironment.getApplication());
        assertNull(app.getNextStartedService());
        rejectedRestart();
    }

    @Test public void failedWriteMarkerPreventsReplayAcrossObjectsAndBoot() throws Exception {
        optIn();
        assertTrue(new File(state.getParentFile(),"blocked").createNewFile());
        Vault after=new Vault(context);
        assertThrows(Exception.class,after::cycle);
        assertThrows(Exception.class,()->after.saveCycle("new"));
        new AutoService.Boot().onReceive(context,new Intent(AutoService.Boot.WAKE));
        ShadowApplication app=Shadow.extract(RuntimeEnvironment.getApplication());
        assertNull(app.getNextStartedService());
        rejectedRestart();
        after.forget();
        assertFalse(vault.exists());
    }

    @Test public void portalStateRequiresAnAtomicGrantAndCannotMoveToNextGrant() throws Exception {
        vault.save(new byte[]{9,8,7});
        String grant="bdbc45bdbee214556cdaa559427effac";
        byte[] stub="synthetic-portal-state-not-a-credential".getBytes(StandardCharsets.US_ASCII);
        String hash=new String(new char[64]).replace('\0','A');
        String record="1|Y|"+hash+"|"+hash+"|2030-01-01T08:30|V|"+Cycle.BUILTIN+"|"+
                grant+"|0123456789abcdef0123456789abcdef";
        assertThrows(Exception.class,()->vault.saveCycle(record));
        assertFalse(AutoService.enabled(vault));
        rejectedRestart();
        vault.saveGrant(record,stub.clone());
        assertFalse(new String(Files.readAllBytes(state.toPath()),StandardCharsets.ISO_8859_1).contains(
                new String(stub,StandardCharsets.US_ASCII)));
        Vault reopened=new Vault(context);
        assertThrows(Exception.class,()->reopened.readPortal("0"+grant.substring(1)));
        assertArrayEquals(stub,reopened.readPortal(grant));
        assertTrue(AutoService.enabled(reopened));
        assertThrows(Exception.class,()->vault.saveCycle(record.replace(grant,"0"+grant.substring(1))));
        assertTrue(Cycle.disableIfCurrent(vault,Cycle.decode(record)));
        assertFalse(AutoService.enabled(reopened));
        rejectedRestart();
        assertThrows(Exception.class,()->reopened.readPortal(grant));
        assertArrayEquals(new byte[]{9,8,7},reopened.read());
    }
}
