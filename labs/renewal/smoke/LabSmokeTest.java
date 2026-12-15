package ru.natro.renewallab;

import android.app.AlertDialog;
import android.content.Context;
import android.net.*;
import android.os.Build;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.net.InetAddress;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE, sdk=28, qualifiers="w1760dp-h720dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class LabSmokeTest {
    private ActivityController<Lab> c;
    private ShadowConnectivityManager network;
    private View content;
    private final ShadowLooper main = Shadow.extract(Looper.getMainLooper());

    @Before public void open() {
        assertEquals(28, Build.VERSION.SDK_INT);
        ConnectivityManager cm = (ConnectivityManager) RuntimeEnvironment.getApplication()
                .getSystemService(Context.CONNECTIVITY_SERVICE);
        network = Shadow.extract(cm);
        network.clearAllNetworks();
        assertEquals(0, cm.getAllNetworks().length);
        c = Robolectric.buildActivity(Lab.class);
        c.get().setTheme(android.R.style.Theme_Material_NoActionBar);
        c.setup();
        main.idleFor(4, TimeUnit.SECONDS);
        content = c.get().findViewById(android.R.id.content);
    }

    @After public void close() {
        if (c == null) return;
        c.pause().stop().destroy();
        main.idleFor(4, TimeUnit.SECONDS);
        assertTrue(c.get().isDestroyed());
    }

    private static TextView find(View v, String s) {
        return find(v, s, false);
    }

    private static TextView find(View v, String s, boolean button) {
        if (v instanceof TextView) {
            String text = ((TextView)v).getText().toString();
            if (button ? v.isClickable() && text.equals(s) : text.contains(s)) return (TextView)v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup)v;
            for (int i = 0; i < parent.getChildCount(); i++) {
                TextView found = find(parent.getChildAt(i), s, button);
                if (found != null) return found;
            }
        }
        return null;
    }

    private TextView shown(String text) { return shown(text, false); }

    private TextView shown(String text, boolean button) {
        TextView v = find(content, text, button);
        assertNotNull(text, v);
        assertTrue(text, v.isShown());
        assertTrue(text, v.getWidth() > 0 && v.getHeight() > 0);
        int[] xy = new int[2];
        v.getLocationOnScreen(xy);
        assertTrue(text, xy[0] >= 0 && xy[1] >= 0 && xy[0]+v.getWidth() <= 1760 && xy[1]+v.getHeight() <= 720);
        assertTrue(text + " measured " + v.getLayout().getHeight() + " px for " + v.getHeight() + " px",
                v.getLayout().getHeight() <= v.getHeight());
        return v;
    }

    private void tap(String text) {
        TextView button = shown(text, true);
        assertTrue(text, button.isClickable() && button.isEnabled());
        assertTrue(text, button.performClick());
        main.idle();
    }

    private AlertDialog dialog(String title) {
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(d);
        assertTrue(d.isShowing());
        assertNotNull(title, find(d.getWindow().getDecorView(),title));
        return d;
    }

    @Test public void offlineControlsAndLifecycle() {
        assertEquals(1760, content.getWidth());
        assertEquals(720, content.getHeight());
        for (String s : new String[]{"Renewal Lab","ТОЛЬКО ЧТЕНИЕ","Сеть Wi-Fi","Обнаружение",
                "Доверие и туннель","Профили Natro","Подключите магнитолу","Проверяйте на стоянке"}) shown(s);
        tap("Проверить");
        tap("Создать пару");
        shown("НЕТ СЕТИ");
        c.pause().stop();
        main.idleFor(5, TimeUnit.SECONDS);
        c.restart().start().resume().visible();
        main.idleFor(4, TimeUnit.SECONDS);
        shown("НЕТ СЕТИ");
        assertFalse(new Vault(c.get()).exists());
    }

    @Test public void trustRequiresExplicitConsent() throws Exception {
        // Simulated private route. Stop before the session debounce or any real network I/O.
        Network net = ShadowNetwork.newInstance(108);
        network.addNetwork(net, ShadowNetworkInfo.newInstance(NetworkInfo.DetailedState.CONNECTED,
                ConnectivityManager.TYPE_WIFI, 0, true, true));
        NetworkCapabilities caps = ShadowNetworkCapabilities.newInstance();
        ShadowNetworkCapabilities model = Shadow.extract(caps);
        model.addTransportType(NetworkCapabilities.TRANSPORT_WIFI);
        model.addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN);
        network.setNetworkCapabilities(net, caps);
        LinkProperties links = new LinkProperties();
        links.addLinkAddress(new LinkAddress(InetAddress.getByName("192.168.78.2"), 24));
        links.addRoute(new RouteInfo(new IpPrefix(InetAddress.getByName("0.0.0.0"), 0), InetAddress.getByName("192.168.78.1"), null));
        network.setLinkProperties(net, links);
        main.idleFor(1, TimeUnit.SECONDS);
        shown("WI-FI ПОДКЛЮЧЁН");
        tap("Создать пару");
        AlertDialog consent = dialog("Создать пару с iPhone?");
        assertNotNull(find(consent.getWindow().getDecorView(), "доверенного компьютера"));
        assertEquals("Начать", consent.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
        consent.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        main.idle();
        assertFalse(consent.isShowing());
        assertFalse(new Vault(c.get()).exists());
    }

    @Test public void dialogsAndAddressValidation() {
        tap("Режим модема");
        AlertDialog mode = dialog("Как подключён iPhone?");
        mode.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idle();
        assertTrue(mode.isShowing());
        mode.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        main.idle();
        assertFalse(mode.isShowing());
        tap("Журнал");
        AlertDialog log = dialog("Журнал текущего запуска");
        assertNotNull(find(log.getWindow().getDecorView(), "API 28"));
        log.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idle();
        assertFalse(log.isShowing());
    }

    // Intercept jobs before any real network, key storage or JNI work. All UI,
    // network observation, lifecycle, cancellation and callback code is production.
    private static Object field(Object owner,String name) throws Exception {
        java.lang.reflect.Field f=owner.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(owner);
    }
    private static final class Recorder extends java.util.concurrent.ScheduledThreadPoolExecutor {
        java.util.List<Attempt> tasks=new java.util.ArrayList<>();
        Recorder() { super(1); }
        @Override public void execute(Runnable r) { tasks.add((Attempt)r); }
    }
    private Recorder record() throws Exception {
        Recorder r=new Recorder();
        java.lang.reflect.Field f=Lab.class.getDeclaredField("worker");
        f.setAccessible(true);
        f.set(c.get(),r);
        return r;
    }
    private void net(int id,String prefix) throws Exception {
        routeNow(id,prefix);
        main.idleFor(1,TimeUnit.SECONDS);
    }
    private void routeNow(int id,String prefix) throws Exception {
        network.clearAllNetworks();
        Network n=ShadowNetwork.newInstance(id);
        network.addNetwork(n, ShadowNetworkInfo.newInstance(NetworkInfo.DetailedState.CONNECTED,
                ConnectivityManager.TYPE_WIFI,0,true,true));
        NetworkCapabilities caps=ShadowNetworkCapabilities.newInstance();
        ShadowNetworkCapabilities model=Shadow.extract(caps);
        model.addTransportType(NetworkCapabilities.TRANSPORT_WIFI);
        model.addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN);
        network.setNetworkCapabilities(n,caps);
        LinkProperties links=new LinkProperties();
        links.addLinkAddress(new LinkAddress(InetAddress.getByName(prefix+".2"),24));
        links.addRoute(new RouteInfo(new IpPrefix(InetAddress.getByName("0.0.0.0"),0),InetAddress.getByName(prefix+".1"),null));
        network.setLinkProperties(n,links);
    }
    @Test public void changedNetworkDuringConsent() throws Exception {
        Recorder r=record();
        net(107,"192.168.1");
        tap("Создать пару");
        AlertDialog ed=dialog("Создать пару с iPhone?");
        net(108,"172.20.10");
        assertFalse(ed.isShowing());
        for (Attempt a:r.tasks) assertFalse("stale pairing dialog", (boolean)field(a,"enroll"));
    }
    @Test public void reconnectAfterBackground() throws Exception {
        Recorder r=record();
        net(107,"192.168.1");
        main.idleFor(3,TimeUnit.SECONDS);
        assertEquals(1,r.tasks.size());
        c.pause().stop();
        network.clearAllNetworks();
        main.idleFor(120,TimeUnit.SECONDS);
        net(108,"192.168.1");
        c.restart().start().resume().visible();
        main.idleFor(20,TimeUnit.SECONDS);
        assertTrue(r.tasks.get(0).stopped());
        assertEquals("Exactly one fresh probe after cancellation",2,r.tasks.size());
        assertFalse(r.tasks.get(1).stopped());
    }
    @Test public void changedNetworkDuringAttempt() throws Exception {
        Recorder r=record();
        net(107,"192.168.1");
        main.idleFor(3,TimeUnit.SECONDS);
        assertEquals(1,r.tasks.size());
        net(108,"192.168.1");
        main.idleFor(40,TimeUnit.SECONDS);
        assertTrue(r.tasks.get(0).stopped());
        assertEquals("Exactly one fresh probe after cancellation",2,r.tasks.size());
        assertFalse(r.tasks.get(1).stopped());
    }
    @Test public void changedNetworkManualIP() throws Exception {
        Recorder r=record();
        net(107,"192.168.1");
        tap("Режим модема");
        AlertDialog ed=dialog("Как подключён iPhone?");
        android.widget.EditText input=input(ed.getWindow().getDecorView());
        input.setText("192.168.1.22");
        ed.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idle();
        assertEquals(1,r.tasks.size());
        network.clearAllNetworks();
        main.idleFor(40,TimeUnit.SECONDS);
        net(108,"192.168.1");
        main.idleFor(40,TimeUnit.SECONDS);
        for(int i=1;i<r.tasks.size();i++) {
            WifiRoute route = (WifiRoute)field(r.tasks.get(i),"route");
            assertNotEquals("manual address must not migrate to another Wi-Fi", "192.168.1.22", route.peer.getHostAddress());
        }
    }
    private android.widget.EditText input(View v) {
        if(v instanceof android.widget.EditText) return (android.widget.EditText)v;
        if(v instanceof ViewGroup) {
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++) {
                android.widget.EditText item=input(g.getChildAt(i));
                if (item!=null) return item;
            }
        }
        return null;
    }
    @Test public void consentRechecksWifiBeforeNextTick() throws Exception {
        Recorder r=record();
        net(107,"192.168.1");
        tap("Создать пару");
        AlertDialog ed=dialog("Создать пару с iPhone?");
        routeNow(108,"192.168.1");
        ed.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idle();
        assertFalse(ed.isShowing());
        assertTrue(r.tasks.isEmpty());
        main.idleFor(4,TimeUnit.SECONDS);
        assertEquals(1,r.tasks.size());
        assertFalse((boolean)field(r.tasks.get(0),"enroll"));
    }
    @Test public void consentClosedOnStop() throws Exception {
        Recorder r=record();
        net(107,"192.168.1");
        tap("Создать пару");
        AlertDialog ed=dialog("Создать пару с iPhone?");
        c.pause().stop();
        main.idle();
        assertFalse(ed.isShowing());
        c.restart().start().resume().visible();
        main.idleFor(15,TimeUnit.SECONDS);
        assertTrue(r.tasks.isEmpty());
    }
    @Test public void cancelDoesNotScheduleRetry() throws Exception {
        Recorder r=record();
        net(107,"192.168.1");
        main.idleFor(3,TimeUnit.SECONDS);
        tap("Остановить");
        main.idleFor(40,TimeUnit.SECONDS);
        assertEquals(1,r.tasks.size());
        assertTrue(r.tasks.get(0).stopped());
        tap("Проверить");
        assertEquals(2,r.tasks.size());
        assertFalse(r.tasks.get(1).stopped());
    }
    @Test public void consentOnlyOnCurrentNetwork() throws Exception {
        Recorder r=record();
        net(107,"192.168.1");
        tap("Создать пару");
        AlertDialog ed=dialog("Создать пару с iPhone?");
        main.idleFor(6,TimeUnit.SECONDS);
        assertTrue(r.tasks.isEmpty());
        ed.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idle();
        assertEquals(1,r.tasks.size());
        Attempt enrollment=r.tasks.get(0);
        assertTrue((boolean)field(enrollment,"enroll"));
        c.get().code(enrollment,"123456");
        main.idleFor(100,TimeUnit.MILLISECONDS);
        shown("123456");
        assertTrue((c.get().getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0);
        tap("Остановить");
        assertNull(find(content,"123456"));
        main.idleFor(30,TimeUnit.SECONDS);
        assertEquals(1,r.tasks.size());
        tap("Журнал");
        AlertDialog log=dialog("Журнал текущего запуска");
        assertNull(find(log.getWindow().getDecorView(),"123456"));
        log.dismiss();
    }
    @Test public void staleResultBeforeNextTick() throws Exception {
        Recorder r=record();
        net(107,"192.168.1");
        main.idleFor(3,TimeUnit.SECONDS);
        Attempt previous=r.tasks.get(0);
        routeNow(108,"192.168.1");
        c.get().finish(previous,0,"STALE PROFILE");
        main.idle();
        assertTrue(previous.stopped());
        assertNull(find(content,"STALE PROFILE"));
        main.idleFor(4,TimeUnit.SECONDS);
        assertEquals(2,r.tasks.size());
        c.get().code(previous,"123456");
        c.get().show(previous,2,"STALE STATUS");
        c.get().finish(previous,0,"STALE PROFILE");
        main.idle();
        assertNull(find(content,"STALE"));
        assertNull(find(content,"123456"));
    }
    @Test public void completedCheckNotDuplicatedAndNewNetworkAfterPause() throws Exception {
        Recorder r=record();
        net(107,"192.168.1");
        main.idleFor(3,TimeUnit.SECONDS);
        c.get().finish(r.tasks.get(0),0,"UTC sample");
        main.idleFor(100,TimeUnit.MILLISECONDS);
        shown("Сроки из профилей");
        net(108,"192.168.1");
        main.idleFor(20,TimeUnit.SECONDS);
        assertEquals(1,r.tasks.size());
        c.pause().stop();
        network.clearAllNetworks();
        main.idleFor(120,TimeUnit.SECONDS);
        routeNow(109,"192.168.1");
        c.restart().start().resume().visible();
        main.idleFor(4,TimeUnit.SECONDS);
        assertEquals(2,r.tasks.size());
    }
    @Test public void parseWarningIsNotEmptyOrSuccess() throws Exception {
        Recorder r=record();
        net(107,"192.168.1");
        main.idleFor(3,TimeUnit.SECONDS);
        c.get().finish(r.tasks.get(0),36,"PARTIAL PROFILE");
        main.idleFor(100,TimeUnit.MILLISECONDS);
        shown("КОД 36");
        shown("Ошибка разбора профилей");
        assertNull(find(content,"Профили Natro не найдены"));
        assertNull(find(content,"Список профилей получен"));
        tap("Журнал");
        AlertDialog log=dialog("Журнал текущего запуска");
        assertNull(find(log.getWindow().getDecorView(),"PARTIAL PROFILE"));
        assertNotNull(find(log.getWindow().getDecorView(),"Итог 36"));
        log.dismiss();
    }
}
