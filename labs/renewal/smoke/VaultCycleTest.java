package ru.natro.renewallab;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.os.Looper;
import android.os.Message;
import android.util.Base64;
import android.widget.TextView;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Proxy;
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

/** Real AES-GCM and Android preferences. A disposable JVM key stands in for AndroidKeyStore. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE, sdk=28, qualifiers="w1760dp-h720dp-land-mdpi")
@LooperMode(LooperMode.Mode.PAUSED)
public class VaultCycleTest {
    private static final String PAIR="natro_lab_rp_v1", CYCLE="natro_lab_cycle_v1";
    private static SecretKey key;
    private final Provider provider=new Provider("VaultFixture",1.0,"Test only") {{
        put("KeyStore.AndroidKeyStore",Store.class.getName());
    }};
    private Context context;
    private SharedPreferences prefs;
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
        ConnectivityManager cm=context.getSystemService(ConnectivityManager.class);
        ShadowConnectivityManager network=Shadow.extract(cm);
        network.clearAllNetworks(); // Never reach discovery, a provider or an iPhone.
        assertEquals(0,cm.getAllNetworks().length);
        prefs=context.getSharedPreferences("pair",Context.MODE_PRIVATE);
        assertTrue(prefs.edit().clear().commit());
        vault=new Vault(context);
        KeyGenerator generator=KeyGenerator.getInstance("AES");
        generator.init(256);
        key=generator.generateKey();
        assertEquals(1,Security.insertProviderAt(provider,1));
    }

    @After public void reset() throws Exception {
        if (Security.getProvider(provider.getName())==provider) Security.removeProvider(provider.getName());
        key=null;
        vault.clearCycle();
    }

    // Reproduce the 0.3.4 layout independently of the new Vault.
    private String legacyPair() throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key);
        byte[] encrypted=cipher.doFinal(new byte[]{1,2,3});
        byte[] data=Arrays.copyOf(cipher.getIV(),12+encrypted.length);
        System.arraycopy(encrypted,0,data,12,encrypted.length);
        String value=Base64.encodeToString(data,Base64.NO_WRAP);
        assertTrue(prefs.edit().putString(PAIR,value).commit());
        return value;
    }

    private void optIn() throws Exception {
        legacyPair();
        String hash=new String(new char[64]).replace('\0','A');
        vault.saveCycle("1|Y|"+hash+"|"+hash+"|2030-01-01T08:30|P|fixture.invalid|"+
            new String(new char[32]).replace('\0','b')+"|0123456789abcdef0123456789abcdef");
        assertTrue(AutoService.enabled(vault));
    }

    @Test public void bootAndUpgradeMustHaveCurrentConsent() throws Exception {
        ShadowApplication app=Shadow.extract(RuntimeEnvironment.getApplication());
        AutoService.Boot boot=new AutoService.Boot();
        Intent reboot=new Intent(Intent.ACTION_BOOT_COMPLETED);
        Intent update=new Intent(Intent.ACTION_MY_PACKAGE_REPLACED);
        boot.onReceive(context,reboot);
        legacyPair();
        boot.onReceive(context,update);
        assertNull(app.getNextStartedService());
        optIn();
        boot.onReceive(context,null);
        boot.onReceive(context,new Intent());
        boot.onReceive(context,new Intent(Intent.ACTION_PACKAGE_REPLACED));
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
        legacyPair(); // A different encrypted pairing cannot inherit the permission.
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

    @Test public void upgradeConsentAndReset() throws Exception {
        assertFalse(vault.hasCycle());
        assertEquals("",vault.cycle());
        assertThrows(Exception.class,()->vault.saveCycle("on"));
        String original=legacyPair();
        assertArrayEquals(new byte[]{1,2,3},vault.read());
        assertEquals("",vault.cycle());
        String max=new String(new char[512]).replace('\0','x');
        vault.saveCycle(max);
        assertTrue(vault.hasCycle());
        String first=prefs.getString(CYCLE,null);
        assertFalse(first.contains(max));
        assertEquals(max,new Vault(context).cycle());
        vault.saveCycle(max);
        assertNotEquals(first,prefs.getString(CYCLE,null));
        for (String bad:new String[]{null,"",max+"x","да","\uD800"})
            assertThrows(IllegalArgumentException.class,()->vault.saveCycle(bad));
        assertEquals(max,vault.cycle());
        assertEquals(original,prefs.getString(PAIR,null));
        vault.clearCycle();
        assertEquals("",vault.cycle());
        assertArrayEquals(new byte[]{1,2,3},vault.read());
        vault.saveCycle("pending");
        vault.forget();
        assertFalse(vault.exists());
        assertFalse(vault.hasCycle());
        assertNull(key);
    }

    @Test public void recordBindingAndCorruption() throws Exception {
        vault.preflight();
        vault.save(new byte[]{1,2,3});
        vault.saveCycle("ok");
        String pair=prefs.getString(PAIR,null), state=prefs.getString(CYCLE,null);
        assertNotEquals(pair,legacyPair()); // Same plaintext and AES key, different nonce.
        assertThrows(Exception.class,vault::cycle);
        assertThrows(Exception.class,()->vault.saveCycle("on"));
        assertTrue(prefs.edit().remove(PAIR).commit());
        assertThrows(Exception.class,vault::cycle);
        assertTrue(prefs.edit().putString(PAIR,state).commit());
        assertThrows(Exception.class,vault::read);
        for (String bad:new String[]{pair,"",state+" ",state.substring(1),state+"A",state.replaceFirst("^.","!")}) {
            assertTrue(prefs.edit().putString(PAIR,pair).putString(CYCLE,bad).commit());
            assertTrue(vault.hasCycle());
            assertThrows(Exception.class,vault::cycle);
        }
        assertTrue(prefs.edit().putString(CYCLE,state).commit());
        assertEquals("ok",vault.cycle());
        key=null;
        assertTrue(vault.hasCycle());
        assertThrows(Exception.class,vault::cycle);
        vault.clearCycle();
        assertThrows(Exception.class,()->vault.saveCycle("on"));
    }

    @Test public void failedCommitCannotEnableAnotherInstance() throws Exception {
        legacyPair();
        // commit() may mutate memory before returning false. Reproduce that ordering.
        Vault failing=new Vault(new ContextWrapper(context) {
            @Override public SharedPreferences getSharedPreferences(String name,int mode) {
                ClassLoader loader=VaultCycleTest.class.getClassLoader();
                return (SharedPreferences)Proxy.newProxyInstance(loader,new Class[]{SharedPreferences.class},
                    (proxy,method,args)->{
                        if (!method.getName().equals("edit")) return method.invoke(prefs,args);
                        SharedPreferences.Editor editor=prefs.edit();
                        return Proxy.newProxyInstance(loader,new Class[]{SharedPreferences.Editor.class},
                            (edit,op,params)->{
                                Object result=op.invoke(editor,params);
                                if (op.getName().equals("commit")) return false;
                                return result==editor?edit:result;
                            });
                    });
            }
        });
        assertThrows(Exception.class,()->failing.saveCycle("on"));
        assertThrows(Exception.class,vault::cycle);
        assertThrows(Exception.class,()->vault.saveCycle("new"));
        vault.clearCycle();
        assertEquals("",vault.cycle());
        vault.saveCycle("pending");
        assertThrows(Exception.class,failing::clearCycle);
        assertThrows(Exception.class,vault::cycle);
        assertArrayEquals(new byte[]{1,2,3},vault.read());
    }
}
