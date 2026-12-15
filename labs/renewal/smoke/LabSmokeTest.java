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
}
