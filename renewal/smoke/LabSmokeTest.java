package ru.natro.renewallab;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.*;
import android.os.Build;
import android.os.Environment;
import android.content.pm.PackageManager;
import java.nio.file.Files;
import java.nio.file.Path;
import android.os.Looper;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.EditText;
import android.widget.ScrollView;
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

    @After public void close() throws Exception {
        if(testKeys!=null) testKeys.reset();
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
        assertFalse(find(content,"Профили iPhone").isShown());
        tap("Этапы проверки");
        main.idleFor(150, TimeUnit.MILLISECONDS);
        for (String s : new String[]{"Продление приложений iPhone","Проверка подключения","Сеть Wi-Fi","Обнаружение",
                "Доверие и туннель","Профили iPhone","Продлить все","Подключите магнитолу","Проверяйте на стоянке"}) shown(s);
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
        Runnable previewJob;
        Recorder() { super(1); }
        @Override public void execute(Runnable r) {
            if (r instanceof Attempt) tasks.add((Attempt)r);
            else if (r.getClass().getSimpleName().equals("PreviewJob")) previewJob=r;
            else super.execute(r); // Local directory work only.
        }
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
        tap("Этапы проверки");
        main.idleFor(150, TimeUnit.MILLISECONDS);
        shown("Профили iPhone");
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
        assertNull(find(content,"Профили Natro и SideStore не найдены"));
        assertNull(find(content,"Список профилей получен"));
        tap("Журнал");
        AlertDialog log=dialog("Журнал текущего запуска");
        assertNull(find(log.getWindow().getDecorView(),"PARTIAL PROFILE"));
        assertNotNull(find(log.getWindow().getDecorView(),"Итог 36"));
        log.dismiss();
    }

    private static final String LOOKUP="OK\nru.natro.installtest\tABCDE12345.ru.natro.installtest\tABCDE12345\t1.1\t2";
    private static final String MARK="D1E2 A3B4 F5D6";
    private static final String UUID="b4a88184-6c14-4f61-87be-1739d3c7fac2";
    private static Inventory inventory(String lookup) {
        Profiles.Entry entry=new Profiles.Entry("Natro Test",
            java.time.LocalDateTime.of(2026,12,22,5,10,1),"ABCDE12345.ru.natro.installtest","ABCDE12345",
            MARK.replace(" ","")+"CF6512CF6512CF6512CF6512CF6512CF6512CF6512CF6512CF65");
        return Inventory.from(new Profiles.Report(true,"",java.util.Collections.singletonList(entry)),lookup);
    }
    private Recorder auto() throws Exception {
        Recorder r=record();
        net(174,"172.20.10");
        main.idleFor(3,TimeUnit.SECONDS);
        assertEquals(1,r.tasks.size());
        return r;
    }
    private void finish(Recorder r, Inventory inv) {
        Attempt owner=r.tasks.get(r.tasks.size()-1);
        owner.inventory=inv;
        c.get().show(owner,3,inv.logLine());
        c.get().finish(owner,inv.result(),inv.display());
        main.idleFor(150,TimeUnit.MILLISECONDS);
    }
    private static void noReportData(String log) {
        for (String secret:new String[]{MARK,"D1E2A3B4F5D6","d1e2-a3b4-f5d6",
                "ABCDE12345","172.20.10.",UUID,"123456","МСК","Срок этой записи"})
            assertFalse("Unexpected log content: "+secret,log.contains(secret));
    }
    @Test public void visibleControlsBelowOverlayAndDarkJournal() throws Exception {
        int[] xy=new int[2];
        for (String label:new String[]{"Продление приложений iPhone","Проверка подключения","Журнал","Режим модема"}) {
            shown(label).getLocationOnScreen(xy);
            assertTrue("Clear of top overlay: "+label,xy[1]>=66);
        }
        tap("Журнал");
        main.idleFor(150,TimeUnit.MILLISECONDS);
        AlertDialog d=dialog("Журнал текущего запуска");
        TextView transcript=find(d.getWindow().getDecorView(),"ТЕСТ • API 28");
        assertNotNull(transcript);
        assertEquals(0xffedf3fa,transcript.getCurrentTextColor());
        ScrollView scroll=(ScrollView)transcript.getParent();
        assertEquals(0xff10151d,((android.graphics.drawable.GradientDrawable)scroll.getBackground())
                .getColor().getDefaultColor());
        assertTrue("readable width "+scroll.getWidth(),scroll.getWidth()>880);
        assertTrue("readable height "+scroll.getHeight(),scroll.getHeight()>250);
        for (int id:new int[]{AlertDialog.BUTTON_NEUTRAL,AlertDialog.BUTTON_POSITIVE}) {
            TextView control=d.getButton(id);
            assertEquals(id == AlertDialog.BUTTON_POSITIVE ? 0xff071e39 : 0xff84bcff, control.getCurrentTextColor());
            assertTrue(control.isShown() && control.getHeight()>=48);
        }
        d.dismiss();
    }
    @Test public void longReportScrollDoesNotMoveActionsAndResetsOnNextRead() throws Exception {
        Recorder r=auto();
        Attempt first=r.tasks.get(0);
        first.inventory=inventory(LOOKUP);
        StringBuilder report=new StringBuilder(first.inventory.display());
        for (int i=0; i<35; i++) report.append("\nHelper • 22.12.2026 19:30:41 МСК");
        report.append("\nПоследняя строка");
        c.get().finish(first,0,report.toString());
        main.idleFor(150,TimeUnit.MILLISECONDS);
        shown("Natro Test");
        TextView message=find(content,"Последняя строка");
        assertNotNull(message);
        ScrollView scroll=(ScrollView)message.getParent();
        assertEquals(0,scroll.getScrollY());
        assertTrue(scroll.canScrollVertically(1));
        TextView button=shown("Сверить метку",true);
        int[] before=new int[2],after=new int[2];
        button.getLocationOnScreen(before);
        scroll.scrollTo(0,message.getHeight());
        assertTrue(scroll.getScrollY()>0);
        assertFalse(scroll.canScrollVertically(1));
        button.getLocationOnScreen(after);
        assertArrayEquals(before,after);
        tap("Проверить");
        assertFalse(button.isShown());
        finish(r,inventory(LOOKUP));
        assertEquals(0,scroll.getScrollY());
        assertTrue(message.getText().toString().startsWith(inventory(LOOKUP).delta(first.inventory)));
        assertTrue(message.getText().toString().contains(MARK));
    }
    @Test public void lookupWarningAndCopyNeverExposeProfileData() throws Exception {
        Recorder r=auto();
        Inventory inv=inventory("UNAVAILABLE");
        Attempt owner=r.tasks.get(0);
        c.get().show(owner,2,"private "+MARK);
        c.get().show(owner,2,"private "+UUID);
        c.get().show(owner,2,"private 123456");
        finish(r,inv);
        assertEquals(37,inv.result());
        shown("Natro Test");
        TextView badge=shown("ПРОФИЛИ ПРОЧИТАНЫ");
        assertEquals(0xffffbe68,badge.getCurrentTextColor());
        shown("КОД 37");
        assertNotNull(find(content,MARK));
        assertNull(find(content,"ОТВЕТ IPHONE"));
        assertNull(field(c.get(),"previous"));
        shown("Сверить метку",true);
        tap("Журнал");
        AlertDialog d=dialog("Журнал текущего запуска");
        String screen=find(d.getWindow().getDecorView(),"Итог 37").getText().toString();
        noReportData(screen);
        d.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        main.idle();
        android.content.ClipboardManager cb=(android.content.ClipboardManager)c.get().getSystemService(Context.CLIPBOARD_SERVICE);
        String copied=cb.getPrimaryClip().getItemAt(0).getText().toString();
        assertEquals(screen,copied);
        noReportData(copied);
    }
    @Test public void emptyLookupIsSuccessButNoTestProfileHidesCompare() throws Exception {
        Recorder r=auto();
        Inventory empty=Inventory.from(Profiles.inspect(java.util.Collections.emptyList()),"OK");
        finish(r,empty);
        assertEquals(0,empty.result());
        shown("ОТВЕТ IPHONE");
        tap("Этапы проверки");
        main.idleFor(150, TimeUnit.MILLISECONDS);
        shown("Профили iPhone");
        shown("Устанавливать Natro Test не требуется");
        assertTrue(shown("Продлить все",true).isEnabled());
        assertNotNull(find(content,empty.display()));
        assertFalse(find(content,"Сверить метку",true).isShown());
        assertNull(find(content,"КОД 37"));
    }
    @Test public void compareIsLocalProtectedAndClearedOnDismiss() throws Exception {
        Recorder r=auto();
        Inventory inv=inventory(LOOKUP);
        finish(r,inv);
        tap("Сверить метку");
        AlertDialog d=dialog("Сверить метку Natro Test");
        assertTrue((d.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE)!=0);
        EditText edit=input(d.getWindow().getDecorView());
        assertFalse(edit.isSaveEnabled());
        assertEquals(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS,edit.getImportantForAutofill());
        assertTrue((edit.getImeOptions()&android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)!=0);
        edit.setText("d1e2-a3b4-f5d6F");
        assertEquals(0,edit.length());
        edit.setText("D1E-2A3B4-F5D6");
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idle();
        assertTrue(d.isShowing());
        edit.setText("1234 A");
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idle();
        assertTrue(d.isShowing());
        edit.setText("d1e2-a3b4-f5d6");
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idle();
        assertFalse(d.isShowing());
        assertEquals(0,edit.length());
        AlertDialog result=dialog("Сверка метки Natro Test");
        assertTrue((result.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE)!=0);
        assertNotNull(find(result.getWindow().getDecorView(),inv.compare(MARK)));
        assertEquals(1,r.tasks.size());
        result.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idle();
        tap("Журнал");
        AlertDialog log=dialog("Журнал текущего запуска");
        String data=find(log.getWindow().getDecorView(),"Итог 0").getText().toString();
        noReportData(data);
        assertFalse(data.contains(inv.compare(MARK)));
        log.dismiss();
    }
    private AlertDialog compareMark(String mark) {
        tap("Сверить метку");
        AlertDialog d=dialog("Сверить метку Natro Test");
        input(d.getWindow().getDecorView()).setText(mark);
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idleFor(100,TimeUnit.MILLISECONDS);
        return dialog("Сверка метки Natro Test");
    }
    @Test public void deniedLookupWrongBuildOrMarkNeverOfferImport() throws Exception {
        Recorder r=auto();
        ShadowActivity activity=Shadow.extract(c.get());
        for(String lookup:new String[]{"DENIED","OK",LOOKUP.replace("1.1","1.2"),
                LOOKUP.replace("\t2","\t3"),LOOKUP.replace("ABCDE12345","ABCDE12346"),LOOKUP}) {
            finish(r,inventory(lookup));
            AlertDialog result=compareMark(LOOKUP.equals(lookup)?"0000 0000 0000":MARK);
            View picker=result.getButton(AlertDialog.BUTTON_NEUTRAL);
            assertTrue(lookup,picker==null || !picker.isShown());
            View provider=result.getButton(AlertDialog.BUTTON_NEGATIVE);
            assertTrue(lookup,provider==null || !provider.isShown());
            result.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            main.idle();
            assertNull(activity.getNextStartedActivity());
            if(!LOOKUP.equals(lookup)) tap("Проверить");
        }
    }
    @Test public void noSystemPickerOffersOnlyInternalProfileChooser() throws Exception {
        Recorder r=inboxSetup(true,true);
        for(String action:new String[]{Intent.ACTION_OPEN_DOCUMENT,Intent.ACTION_GET_CONTENT})
            assertNull(new Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                    .resolveActivity(c.get().getPackageManager()));
        AlertDialog result=compareMark(MARK);
        View system=result.getButton(AlertDialog.BUTTON_NEGATIVE);
        assertTrue(system==null || !system.isShown());
        action(result,AlertDialog.BUTTON_NEUTRAL,"Выбрать профиль").performClick();
        localRow(localList());
        assertEquals(1,r.tasks.size());
    }
    private void openPicker() throws Exception {
        ShadowPackageManager pm=Shadow.extract(c.get().getPackageManager());
        android.content.ComponentName pickerActivity=new android.content.ComponentName("test.documents","test.documents.Open");
        pm.addActivityIfNotPresent(pickerActivity).exported=true;
        android.content.IntentFilter filter=new android.content.IntentFilter(Intent.ACTION_OPEN_DOCUMENT,"*/*");
        filter.addCategory(Intent.CATEGORY_DEFAULT);
        filter.addCategory(Intent.CATEGORY_OPENABLE);
        pm.addIntentFilterForActivity(pickerActivity,filter);
        AlertDialog result=compareMark(MARK);
        TextView picker=result.getButton(AlertDialog.BUTTON_NEGATIVE);
        assertTrue(picker.isShown() && picker.isEnabled());
        assertEquals("Проводник",picker.getText().toString());
        picker.performClick();
        main.idle();
        ShadowActivity activity=Shadow.extract(c.get());
        Intent i=activity.getNextStartedActivity();
        assertNotNull(i);
        assertEquals(Intent.ACTION_OPEN_DOCUMENT,i.getAction());
        assertTrue(i.hasCategory(Intent.CATEGORY_OPENABLE));
        assertTrue(i.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY,false));
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION,i.getFlags() &
                (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION));
    }
    private void pickerResult(int result,Intent data) throws Exception {
        c.get().onActivityResult((int)field(c.get(),"PICK_PROFILE"),result,data);
        awaitImport();
        assertNull(field(c.get(),"fileAnchor"));
    }
    private void awaitImport() throws Exception {
        main.idle();
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
        while((boolean)field(c.get(),"importing") && System.nanoTime()<deadline) {
            Thread.sleep(5);
            main.idle();
        }
        assertFalse((boolean)field(c.get(),"importing"));
        main.idleFor(100,TimeUnit.MILLISECONDS);
    }
    private static final String READ = android.Manifest.permission.READ_EXTERNAL_STORAGE;
    private static final String LOCAL_NAME = "Synthetic-Inbox.mobileprovision";
    private static final String LOCAL_DATA = "local-profile-sentinel";
    private static final byte[] BODY = ("0" + LOCAL_DATA).getBytes(java.nio.charset.StandardCharsets.UTF_8);

    private void storage(boolean allow) {
        ShadowApplication app=Shadow.extract(RuntimeEnvironment.getApplication());
        if(allow) app.grantPermissions(READ); else app.denyPermissions(READ);
        assertEquals(allow ? PackageManager.PERMISSION_GRANTED : PackageManager.PERMISSION_DENIED,
                c.get().checkSelfPermission(READ));
    }
    private Recorder inboxSetup(boolean allow, boolean populate) throws Exception {
        ShadowEnvironment.setExternalStorageState(Environment.MEDIA_MOUNTED);
        ShadowEnvironment.setExternalStorageDirectory(Files.createTempDirectory("inbox-"));
        Path inbox=Files.createDirectories(Environment.getExternalStorageDirectory().toPath()
                .resolve("Android/data/ru.natro.statuswidget/files/Download/Natro-Incoming"));
        Files.write(inbox.resolve("unfinished.mobileprovision.part"),BODY);
        if(populate) Files.write(inbox.resolve(UUID+"_"+LOCAL_NAME),BODY);
        storage(allow);
        Recorder r=auto();
        finish(r,inventory(LOOKUP));
        return r;
    }
    private void chooseLocal() {
        AlertDialog result=compareMark(MARK);
        TextView picker=result.getButton(AlertDialog.BUTTON_NEUTRAL);
        assertTrue(picker.isShown() && picker.isEnabled());
        assertEquals("Выбрать профиль",picker.getText().toString());
        picker.performClick();
        main.idle();
    }
    private AlertDialog localList() throws Exception {
        awaitImport();
        AlertDialog d=dialog("Профили на магнитоле");
        assertTrue((d.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE)!=0);
        assertNull(find(d.getWindow().getDecorView(),"unfinished.mobileprovision.part"));
        assertNull(find(d.getWindow().getDecorView(),UUID));
        return d;
    }
    private TextView localRow(AlertDialog d) {
        TextView item=find(d.getWindow().getDecorView(),LOCAL_NAME);
        assertNotNull(item);
        assertTrue(item.isShown() && item.isClickable());
        return item;
    }
    private TextView action(AlertDialog d,int id,String label) {
        TextView control=d.getButton(id);
        assertNotNull(label,control);
        assertEquals(label,control.getText().toString());
        assertTrue(label,control.isShown() && control.isEnabled() && control.isClickable());
        assertTrue(label,control.getWidth()>0 && control.getHeight()>0);
        return control;
    }
    private void touch(AlertDialog d,View target,long start,int action,int flags) {
        int[] xy=new int[2];
        target.getLocationInWindow(xy);
        MotionEvent.PointerProperties finger=new MotionEvent.PointerProperties();
        finger.id=0;
        finger.toolType=MotionEvent.TOOL_TYPE_FINGER;
        MotionEvent.PointerCoords point=new MotionEvent.PointerCoords();
        point.x=xy[0]+target.getWidth()/2f;
        point.y=xy[1]+target.getHeight()/2f;
        point.pressure=point.size=1f;
        MotionEvent event=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,1,
                new MotionEvent.PointerProperties[]{finger},new MotionEvent.PointerCoords[]{point},
                0,0,1f,1f,0,0,InputDevice.SOURCE_TOUCHSCREEN,flags);
        try { d.dispatchTouchEvent(event); } finally { event.recycle(); }
    }
    private void checkedOnly(Recorder r,AlertDialog d,byte[] expected) throws Exception {
        awaitImport();
        assertFalse(d.isShowing());
        assertNull(field(c.get(),"fresh"));
        assertNull(field(c.get(),"review"));
        assertEquals(2,r.tasks.size());
        Attempt check=r.tasks.get(1);
        assertFalse(check.applying);
        assertNotNull(check.trial);
        assertFalse(check.trial.submitted());
        assertArrayEquals(expected,(byte[])field(check.trial,"file"));
    }
    private void permissionResult(boolean grant) throws Exception {
        int code=(int)field(c.get(),"READ_PROFILE");
        ShadowActivity a=Shadow.extract(c.get());
        ShadowActivity.PermissionsRequest request=a.getLastRequestedPermission();
        assertNotNull(request);
        assertEquals(code,request.requestCode);
        assertArrayEquals(new String[]{READ},request.requestedPermissions);
        storage(grant);
        c.get().onRequestPermissionsResult(code,new String[]{READ},new int[]{
                grant ? PackageManager.PERMISSION_GRANTED : PackageManager.PERMISSION_DENIED});
        main.idleFor(100,TimeUnit.MILLISECONDS);
    }
    @Test public void localSelectionQueuesOnlyVerificationAndKeepsJournalPrivate() throws Exception {
        Recorder r=inboxSetup(true,true);
        chooseLocal();
        AlertDialog d=localList();
        ShadowActivity activity=Shadow.extract(c.get());
        assertNull(activity.getNextStartedActivity());
        assertNull(activity.getLastRequestedPermission());
        assertEquals(1,r.tasks.size());
        localRow(d).performClick();
        checkedOnly(r,d,BODY);
        tap("Журнал");
        AlertDialog journal=dialog("Журнал текущего запуска");
        String log=find(journal.getWindow().getDecorView(),"Итог 0").getText().toString();
        noReportData(log);
        assertFalse(log.contains(LOCAL_NAME));
        assertFalse(log.contains(LOCAL_DATA));
        journal.dismiss();
    }
    @Test public void singleInboxFileHasFixedActionAndAcceptsDialogTouch() throws Exception {
        Recorder r=inboxSetup(true,true);
        chooseLocal();
        AlertDialog d=localList();
        ViewParent list=localRow(d).getParent();
        while(list!=null && !(list instanceof ScrollView)) list=list.getParent();
        assertNotNull(list);
        action(d,AlertDialog.BUTTON_NEUTRAL,"Обновить список");
        action(d,AlertDialog.BUTTON_NEGATIVE,"Отмена");
        View check=action(d,AlertDialog.BUTTON_POSITIVE,"Проверить файл");
        // Material may wrap the entire dialog. Only the file list must scroll independently.
        for(ViewParent p=check.getParent();p!=null;p=p.getParent()) assertNotSame(list,p);
        long down=SystemClock.uptimeMillis();
        touch(d,check,down,MotionEvent.ACTION_DOWN,0);
        main.idleFor(40,TimeUnit.MILLISECONDS);
        touch(d,check,down,MotionEvent.ACTION_UP,0);
        checkedOnly(r,d,BODY);
    }
    @Test public void overlayAtPreviewCanNeverGrantInstallation() throws Exception {
        Recorder r=inboxSetup(true,true);
        chooseLocal();
        AlertDialog d=localList();
        View check=action(d,AlertDialog.BUTTON_POSITIVE,"Проверить файл");
        long down=SystemClock.uptimeMillis();
        touch(d,check,down,MotionEvent.ACTION_DOWN,MotionEvent.FLAG_WINDOW_IS_OBSCURED);
        main.idleFor(40,TimeUnit.MILLISECONDS);
        touch(d,check,down,MotionEvent.ACTION_UP,MotionEvent.FLAG_WINDOW_IS_OBSCURED);
        checkedOnly(r,d,BODY);
        tap("Журнал");
        AlertDialog journal=dialog("Журнал текущего запуска");
        assertNotNull(find(journal.getWindow().getDecorView(),"Касание через другое окно"));
        assertNotNull(find(journal.getWindow().getDecorView(),"Файл выбран • кнопка"));
        journal.dismiss();
    }
    @Test public void refreshInvalidatesOldActionAndDoubleTapQueuesOneCheck() throws Exception {
        Recorder r=inboxSetup(true,true);
        chooseLocal();
        AlertDialog first=localList();
        View stale=action(first,AlertDialog.BUTTON_POSITIVE,"Проверить файл");
        action(first,AlertDialog.BUTTON_NEUTRAL,"Обновить список").performClick();
        AlertDialog next=localList();
        assertFalse(first.isShowing());
        stale.performClick();
        awaitImport();
        assertTrue(next.isShowing());
        assertEquals(1,r.tasks.size());
        View check=action(next,AlertDialog.BUTTON_POSITIVE,"Проверить файл");
        check.performClick();
        check.performClick();
        checkedOnly(r,next,BODY);
    }
    @Test public void multipleFilesRequireExplicitRowAndReadOnlyChosenBytes() throws Exception {
        Recorder r=inboxSetup(true,true);
        String other="Second.mobileprovision";
        byte[] second={0x30,0};
        Path older=Files.write(Files.createDirectories(Environment.getExternalStorageDirectory().toPath()
                .resolve("Download/Natro")).resolve(other),second);
        // Pick the older file, catching an implementation that always checks the first row.
        Files.setLastModifiedTime(older,java.nio.file.attribute.FileTime.fromMillis(1000000L));
        chooseLocal();
        AlertDialog d=localList();
        localRow(d);
        action(d,AlertDialog.BUTTON_POSITIVE,"Обновить список");
        View root=d.getWindow().getDecorView();
        assertNull(find(root,"Проверить файл",true));
        TextView item=find(root,other);
        assertNotNull(item);
        assertTrue(item.isShown());
        assertTrue(item.performClick());
        checkedOnly(r,d,second);
    }
    @Test public void singleFileActionRefusesWifiChangeBeforeNextPoll() throws Exception {
        Recorder r=inboxSetup(true,true);
        chooseLocal();
        AlertDialog d=localList();
        View check=action(d,AlertDialog.BUTTON_POSITIVE,"Проверить файл");
        routeNow(175,"172.20.10");
        check.performClick();
        awaitImport();
        assertFalse(d.isShowing());
        assertEquals(1,r.tasks.size());
        assertNull(field(c.get(),"fresh"));
        assertNull(field(c.get(),"review"));
    }
    @Test public void localPermissionDenialAndReplayDoNotReadOrSend() throws Exception {
        Recorder r=inboxSetup(false,true);
        chooseLocal();
        permissionResult(false);
        shown("Нет доступа к файлам");
        permissionResult(true); // No new match or request, the previous result has already been consumed.
        awaitImport();
        assertFalse(ShadowAlertDialog.getLatestAlertDialog().isShowing());
        assertEquals(1,r.tasks.size());
        assertNull(field(c.get(),"review"));
    }
    @Test public void localGrantAllowsListOnlyAndCancellationInvalidatesRow() throws Exception {
        Recorder r=inboxSetup(false,true);
        chooseLocal();
        permissionResult(true);
        AlertDialog d=localList();
        TextView item=localRow(d);
        d.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        main.idle();
        assertFalse(d.isShowing());
        item.performClick();
        awaitImport();
        assertEquals(1,r.tasks.size());
        assertNull(field(c.get(),"review"));
    }
    @Test public void emptyInboxIgnoresIncompleteTransfers() throws Exception {
        Recorder r=inboxSetup(true,false);
        chooseLocal();
        AlertDialog d=localList();
        assertNotNull(find(d.getWindow().getDecorView(),"Профили не найдены"));
        action(d,AlertDialog.BUTTON_POSITIVE,"Обновить список");
        assertNull(find(d.getWindow().getDecorView(),"Проверить файл",true));
        d.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        main.idle();
        assertFalse(d.isShowing());
        assertEquals(1,r.tasks.size());
    }
    @Test public void localRefreshShowsCompletedTransferAndRejectsRemovedEntry() throws Exception {
        Recorder r=inboxSetup(true,false);
        chooseLocal();
        AlertDialog empty=localList();
        Path incoming=Environment.getExternalStorageDirectory().toPath()
                .resolve("Android/data/ru.natro.statuswidget/files/Download/Natro-Incoming");
        Path completed=Files.move(incoming.resolve("unfinished.mobileprovision.part"),
                incoming.resolve(UUID+"_"+LOCAL_NAME));
        empty.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        AlertDialog refreshed=localList();
        assertFalse(empty.isShowing());
        TextView row=localRow(refreshed);
        Files.delete(completed);
        row.performClick();
        awaitImport();
        shown("Файл не принят");
        assertEquals(1,r.tasks.size());
        assertNull(field(c.get(),"review"));
    }
    @Test public void wifiChangeBeforeStorageGrantDropsOldImport() throws Exception {
        Recorder r=inboxSetup(false,true);
        chooseLocal();
        routeNow(176,"172.20.10");
        permissionResult(true);
        awaitImport();
        assertFalse(ShadowAlertDialog.getLatestAlertDialog().isShowing());
        assertEquals(1,r.tasks.size());
        assertNull(field(c.get(),"fileAnchor"));
        assertNull(field(c.get(),"review"));
    }
    @Test public void replacedWifiInvalidatesLocalSelectionBeforeNextPoll() throws Exception {
        Recorder r=inboxSetup(true,true);
        chooseLocal();
        AlertDialog d=localList();
        TextView item=localRow(d);
        routeNow(175,"172.20.10");
        item.performClick();
        awaitImport();
        assertFalse(d.isShowing());
        assertEquals(1,r.tasks.size());
        assertNull(field(c.get(),"fresh"));
        assertNull(field(c.get(),"review"));
    }
    private Intent document(byte... body) {
        Uri uri=Uri.parse("content://synthetic/test.mobileprovision");
        ShadowContentResolver resolver=Shadow.extract(c.get().getContentResolver());
        resolver.registerInputStream(uri,new java.io.ByteArrayInputStream(body));
        return new Intent().setData(uri);
    }
    @Test public void pickerCancellationReplayInvalidSchemeAndBadFileCannotSend() throws Exception {
        Recorder r=auto();
        finish(r,inventory(LOOKUP));
        openPicker();
        pickerResult(Lab.RESULT_CANCELED,null);
        pickerResult(Lab.RESULT_OK,document((byte)0x30,(byte)0));
        assertEquals(1,r.tasks.size());
        openPicker();
        pickerResult(Lab.RESULT_OK,new Intent().setData(Uri.parse("file:///test.mobileprovision")));
        shown("Не удалось открыть файл");
        openPicker();
        pickerResult(Lab.RESULT_OK,document((byte)0x50,(byte)0x4B));
        shown("Файл не принят");
        assertEquals(1,r.tasks.size());
        assertNull(field(c.get(),"review"));
    }
    @Test public void pickerResultOnReplacedWifiIsIgnored() throws Exception {
        Recorder r=auto();
        finish(r,inventory(LOOKUP));
        openPicker();
        routeNow(175,"172.20.10");
        pickerResult(Lab.RESULT_OK,document((byte)0x30,(byte)0));
        assertEquals(1,r.tasks.size());
        assertNull(field(c.get(),"fresh"));
        assertNull(field(c.get(),"review"));
    }
    // Simulate only the worker's positive preview result. transaction.py tests
    // the real CMS and policy path, here no worker is allowed to contact iOS.
    private Consent preview(Recorder r) throws Exception {
        int before=r.tasks.size();
        Inventory inv=inventory(LOOKUP);
        finish(r,inv);
        openPicker();
        pickerResult(Lab.RESULT_OK,document((byte)0x30,(byte)0));
        assertEquals(before+1,r.tasks.size());
        Attempt check=r.tasks.get(before);
        assertNotNull(check.trial);
        assertFalse(check.applying);
        Profiles.Entry original=inv.reference(MARK.replace(" ",""));
        Profiles.Entry next=new Profiles.Entry(original.label,original.expiry.plusDays(1),original.appId,
                original.team,Profiles.digest(new byte[]{0x30,0}));
        java.lang.reflect.Field candidate=Trial.class.getDeclaredField("candidate");
        candidate.setAccessible(true);
        candidate.set(check.trial,next);
        java.lang.reflect.Field prior=Trial.class.getDeclaredField("prior");
        prior.setAccessible(true);
        prior.set(check.trial,Inventory.date(original));
        java.lang.reflect.Field state=Trial.class.getDeclaredField("state");
        state.setAccessible(true);
        for(Object value:state.getType().getEnumConstants())
            if("REVIEW".equals(value.toString())) state.set(check.trial,value);
        java.lang.reflect.Field deadline=Trial.class.getDeclaredField("deadline");
        deadline.setAccessible(true);
        deadline.setLong(check.trial,Trial.tick()+120000L);
        c.get().finish(check,54,"");
        main.idleFor(100,TimeUnit.MILLISECONDS);
        AlertDialog d=dialog("Установить профиль Natro Test?");
        // Simulate the focus notification normally delivered by WindowManager.
        d.onWindowFocusChanged(true);
        assertTrue((d.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE)!=0);
        View root=d.getWindow().getDecorView();
        assertNotNull(find(root,Inventory.date(original)));
        assertNotNull(find(root,Inventory.date(next)));
        for(int id:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEUTRAL}) {
            View control=d.getButton(id);
            assertTrue(control==null || !control.isShown());
        }
        action(d,AlertDialog.BUTTON_NEGATIVE,"Отмена");
        assertEquals(before+1,r.tasks.size());
        assertSame(check.trial,field(c.get(),"review"));
        return new Consent(r,d,check.trial);
    }
    private final class Consent {
        final Recorder recorder;
        final AlertDialog dialog;
        final Trial trial;
        final int count;
        final EditText edit;
        final String code;

        Consent(Recorder recorder,AlertDialog dialog,Trial trial) {
            this.recorder=recorder;
            this.dialog=dialog;
            this.trial=trial;
            count=recorder.tasks.size();
            View root=dialog.getWindow().getDecorView();
            TextView label=find(root,"Код ");
            assertNotNull(label);
            assertTrue(label.isShown());
            assertTrue(label.getText().toString().matches("Код [0-9]{6}"));
            code=label.getText().toString().substring(4);
            edit=input(root);
            assertNotNull(edit);
            assertTrue(edit.isShown() && edit.isFocused());
            assertTrue(edit.getFilterTouchesWhenObscured());
            assertFalse(edit.isSaveEnabled());
            assertTrue(edit.getImportantForAutofill()==View.IMPORTANT_FOR_AUTOFILL_NO ||
                    edit.getImportantForAutofill()==View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
            assertEquals(EditorInfo.IME_ACTION_DONE,edit.getImeOptions()&EditorInfo.IME_MASK_ACTION);
            assertEquals(0,edit.length());
        }
        void type(String digits) {
            for(int i=0;i<digits.length();i++) edit.getText().append(digits.charAt(i));
            assertEquals(digits.length(),edit.length());
        }
        void done() { edit.onEditorAction(EditorInfo.IME_ACTION_DONE); }
        void discarded() throws Exception {
            main.idleFor(100,TimeUnit.MILLISECONDS);
            assertFalse(dialog.isShowing());
            assertEquals(0,edit.length());
            assertNull(field(c.get(),"review"));
            assertNull(field(trial,"file"));
            assertFalse(trial.submitted());
            assertEquals(count,recorder.tasks.size());
        }
        void appliedOnce() throws Exception {
            main.idleFor(100,TimeUnit.MILLISECONDS);
            assertFalse(dialog.isShowing());
            assertEquals(0,edit.length());
            assertNull(field(c.get(),"review"));
            assertEquals(count+1,recorder.tasks.size());
            Attempt attempt=recorder.tasks.get(count);
            assertTrue(attempt.applying);
            assertSame(trial,attempt.trial);
        }
        void assertPrivate() {
            tap("Журнал");
            AlertDialog log=LabSmokeTest.this.dialog("Журнал текущего запуска");
            String data=find(log.getWindow().getDecorView(),"Итог 0").getText().toString();
            noReportData(data);
            assertFalse(data.contains(code));
            log.dismiss();
        }
    }
    @Test public void obscuredConfirmationDiscardsReviewBeforeDoneCanApply() throws Exception {
        Consent p=preview(auto());
        p.type(p.code);
        touch(p.dialog,p.edit,SystemClock.uptimeMillis(),MotionEvent.ACTION_DOWN,MotionEvent.FLAG_WINDOW_IS_OBSCURED);
        p.done();
        p.discarded();
        shown("Окно перекрыто");
        p.assertPrivate();
    }
    @Test public void overlayAppearingOnReleaseInvalidatesEvenCleanDown() throws Exception {
        Consent p=preview(auto());
        p.type(p.code);
        long down=SystemClock.uptimeMillis();
        touch(p.dialog,p.edit,down,MotionEvent.ACTION_DOWN,0);
        main.idleFor(40,TimeUnit.MILLISECONDS);
        touch(p.dialog,p.edit,down,MotionEvent.ACTION_UP,MotionEvent.FLAG_WINDOW_IS_OBSCURED);
        p.discarded();
        shown("Окно перекрыто");
    }
    @Test public void cancelPreviewDiscardsBytesAndInvalidatesOldEditor() throws Exception {
        Consent p=preview(auto());
        p.type(p.code);
        p.dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        p.discarded();
        p.done();
        p.discarded();
    }
    @Test public void correctCodeAndClicksAloneNeverApply() throws Exception {
        Consent p=preview(auto());
        android.content.ClipboardManager clips=(android.content.ClipboardManager)c.get()
                .getSystemService(Context.CLIPBOARD_SERVICE);
        clips.setPrimaryClip(android.content.ClipData.newPlainText("synthetic","123456"));
        p.edit.onTextContextMenuItem(android.R.id.paste);
        p.edit.onTextContextMenuItem(android.R.id.pasteAsPlainText);
        assertEquals(0,p.edit.length());
        p.type(p.code);
        p.edit.performClick();
        long down=SystemClock.uptimeMillis();
        touch(p.dialog,p.edit,down,MotionEvent.ACTION_DOWN,0);
        touch(p.dialog,p.edit,down,MotionEvent.ACTION_UP,0);
        main.idleFor(1,TimeUnit.SECONDS);
        assertTrue(p.dialog.isShowing());
        assertSame(p.trial,field(c.get(),"review"));
        assertEquals(p.count,p.recorder.tasks.size());
        p.dialog.dismiss();
        p.discarded();
    }
    @Test public void explicitConsentQueuesOnlyOneApplyForReviewedFile() throws Exception {
        Consent p=preview(auto());
        p.type(p.code);
        p.done();
        p.done();
        p.appliedOnce();
        p.assertPrivate();
    }
    @Test public void pairedPhysicalEnterQueuesOnlyAfterRelease() throws Exception {
        Consent p=preview(auto());
        p.type(p.code);
        long down=SystemClock.uptimeMillis();
        p.edit.dispatchKeyEvent(new KeyEvent(down,down,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_ENTER,0));
        main.idle();
        assertTrue(p.dialog.isShowing());
        assertEquals(p.count,p.recorder.tasks.size());
        p.edit.dispatchKeyEvent(new KeyEvent(down,down+20,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_ENTER,0));
        p.appliedOnce();
    }
    @Test public void unpairedOrRepeatedEnterAndOtherImeActionsCannotApply() throws Exception {
        Consent p=preview(auto());
        p.type(p.code);
        ShadowTextView view=Shadow.extract(p.edit);
        TextView.OnEditorActionListener listener=view.getOnEditorActionListener();
        long down=SystemClock.uptimeMillis();
        listener.onEditorAction(p.edit,EditorInfo.IME_ACTION_NEXT,null);
        listener.onEditorAction(p.edit,EditorInfo.IME_NULL,
                new KeyEvent(down,down,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_ENTER,0));
        for(int repeat:new int[]{0,1}) {
            listener.onEditorAction(p.edit,EditorInfo.IME_NULL,
                    new KeyEvent(down,down,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_ENTER,0));
            if(repeat==1) listener.onEditorAction(p.edit,EditorInfo.IME_NULL,
                    new KeyEvent(down,down+10,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_ENTER,1));
            listener.onEditorAction(p.edit,EditorInfo.IME_NULL,
                    new KeyEvent(down+1-repeat,down+20,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_ENTER,0));
        }
        main.idle();
        assertTrue(p.dialog.isShowing());
        assertEquals(p.count,p.recorder.tasks.size());
        p.dialog.dismiss();
        p.discarded();
    }
    @Test public void wrongCodeConsumesReviewAndCannotRetry() throws Exception {
        Consent p=preview(auto());
        p.type((p.code.startsWith("0")?"1":"0")+p.code.substring(1));
        p.done();
        p.discarded();
        p.done();
        p.discarded();
        p.assertPrivate();
    }
    @Test public void emptyDoneDiscardsReview() throws Exception {
        Consent p=preview(auto());
        p.done();
        p.discarded();
    }
    @Test public void extraDigitCannotBeSilentlyTruncated() throws Exception {
        Consent p=preview(auto());
        p.type(p.code+"0");
        p.done();
        p.discarded();
    }
    @Test public void pauseInvalidatesEvenFullyTypedConsent() throws Exception {
        Consent p=preview(auto());
        p.type(p.code);
        c.pause();
        p.done();
        p.discarded();
        c.resume();
        p.done();
        p.discarded();
    }
    @Test public void changedRouteBeforeNextTickInvalidatesDone() throws Exception {
        Consent p=preview(auto());
        p.type(p.code);
        routeNow(175,"172.20.10");
        p.done();
        p.discarded();
    }
    @Test public void reviewDeadlineDiscardsTypedCode() throws Exception {
        Consent p=preview(auto());
        p.type(p.code);
        main.idleFor(121,TimeUnit.SECONDS);
        p.done();
        p.discarded();
    }
    @Test public void lossOfDialogFocusInvalidatesDone() throws Exception {
        Consent p=preview(auto());
        p.dialog.onWindowFocusChanged(true);
        p.type(p.code);
        p.dialog.onWindowFocusChanged(false);
        p.done();
        p.discarded();
    }
    @Test public void staleEditorCannotAuthorizeNewReview() throws Exception {
        Recorder r=auto();
        Consent first=preview(r);
        first.dialog.dismiss();
        first.discarded();
        tap("Проверить");
        Consent current=preview(r);
        current.type(current.code);
        // Replay the dismissed editor even with the current digits. No assumption
        // about uniqueness of random six-digit values across independent trials.
        first.edit.setText(current.code);
        first.done();
        main.idleFor(100,TimeUnit.MILLISECONDS);
        assertTrue(current.dialog.isShowing());
        assertSame(current.trial,field(c.get(),"review"));
        assertEquals(current.count,r.tasks.size());
        current.done();
        current.appliedOnce();
    }
    @Test public void compareDiscardsStaleNetworkAndExitsWithScreen() throws Exception {
        Recorder r=auto();
        finish(r,inventory("TIMEOUT"));
        tap("Сверить метку");
        AlertDialog d=dialog("Сверить метку Natro Test");
        EditText edit=input(d.getWindow().getDecorView());
        edit.setText(MARK);
        routeNow(175,"172.20.10");
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idle();
        assertFalse(ShadowAlertDialog.getLatestAlertDialog().isShowing());
        assertEquals(0,edit.length());
        assertNull(field(c.get(),"fresh"));
        assertFalse(find(content,"Сверить метку",true).isShown());
        tap("Проверить");
        finish(r,inventory(LOOKUP));
        tap("Сверить метку");
        d=dialog("Сверить метку Natro Test");
        edit=input(d.getWindow().getDecorView());
        edit.setText(MARK);
        c.pause().stop();
        main.idleFor(30,TimeUnit.SECONDS);
        assertFalse(d.isShowing());
        assertEquals(0,edit.length());
        assertNull(field(c.get(),"fresh"));
        assertNull(field(c.get(),"previous"));
        assertEquals(2,r.tasks.size());
        c.restart().start().resume().visible();
        assertFalse(find(content,"Сверить метку",true).isShown());
    }
    @Test public void comparisonResultClosesOnNetworkLoss() throws Exception {
        Recorder r=auto();
        Inventory inv=inventory("DENIED");
        finish(r,inv);
        tap("Сверить метку");
        AlertDialog d=dialog("Сверить метку Natro Test");
        EditText edit=input(d.getWindow().getDecorView());
        edit.setText(MARK);
        edit.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        main.idleFor(100,TimeUnit.MILLISECONDS);
        AlertDialog result=dialog("Сверка метки Natro Test");
        TextView answer=find(result.getWindow().getDecorView(),inv.compare(MARK));
        assertNotNull(answer);
        assertEquals(0xffedf3fa,answer.getCurrentTextColor());
        assertEquals(0xff19212d,((android.graphics.drawable.ColorDrawable)answer.getBackground()).getColor());
        network.clearAllNetworks();
        main.idleFor(2,TimeUnit.SECONDS);
        assertFalse(result.isShowing());
        assertEquals(1,r.tasks.size());
        assertFalse(find(content,"Сверить метку",true).isShown());
        shown("НЕТ СЕТИ");
    }
    @Test public void journalDisplaysNewAutoResultWhileOpenWithoutBackgroundWork() throws Exception {
        Recorder r=record();
        net(174,"172.20.10");
        tap("Журнал");
        AlertDialog log=dialog("Журнал текущего запуска");
        main.idleFor(3,TimeUnit.SECONDS);
        assertEquals(1,r.tasks.size());
        finish(r,inventory(LOOKUP));
        int id=(int)field(c.get(),"screenId");
        assertNotNull(find(log.getWindow().getDecorView(),"Э"+id+"   Проверка • авто"));
        assertNotNull(find(log.getWindow().getDecorView(),"Э"+id+"   Итог 0"));
        c.pause().stop();
        routeNow(175,"192.168.9");
        main.idleFor(30,TimeUnit.SECONDS);
        assertFalse(log.isShowing());
        assertEquals(1,r.tasks.size());
        c.restart().start().resume().visible();
        main.idleFor(4,TimeUnit.SECONDS);
        assertEquals(2,r.tasks.size());
        tap("Журнал");
        log=dialog("Журнал текущего запуска");
        assertNotNull(find(log.getWindow().getDecorView(),"Э"+id+"   Маршрут Wi-Fi сменился"));
        assertNull(find(log.getWindow().getDecorView(),"Э"+id+"   Wi-Fi отключён"));
        log.dismiss();
    }
    @Test public void journalRecordsObservedWifiLossReturnAndNewActivity() throws Exception {
        Recorder r=auto();
        finish(r,inventory(LOOKUP));
        c.pause().stop();
        network.clearAllNetworks();
        main.idleFor(20,TimeUnit.SECONDS);
        assertEquals(1,r.tasks.size());
        c.restart().start().resume().visible();
        main.idleFor(18,TimeUnit.SECONDS);
        int old=(int)field(c.get(),"screenId");
        net(176,"172.20.10");
        main.idleFor(5,TimeUnit.SECONDS);
        assertEquals(2,r.tasks.size());
        finish(r,inventory(LOOKUP));
        network.clearAllNetworks();
        c.pause().stop().destroy();
        c=Robolectric.buildActivity(Lab.class);
        c.get().setTheme(android.R.style.Theme_Material_NoActionBar);
        c.setup();
        content=c.get().findViewById(android.R.id.content);
        main.idleFor(1,TimeUnit.SECONDS);
        int id=(int)field(c.get(),"screenId");
        assertNotEquals(old,id);
        tap("Журнал");
        AlertDialog log=dialog("Журнал текущего запуска");
        TextView transcript=find(log.getWindow().getDecorView(),"Э"+id+"   Новый экран");
        String data=transcript.getText().toString();
        int start=data.indexOf("Э"+old+"   Экран скрыт");
        int gap=data.indexOf("Wi-Fi отключён",start);
        int back=data.indexOf("Получен маршрут Wi-Fi",gap);
        int attempt=data.indexOf("Проверка • авто",back);
        assertTrue(start>=0 && gap>start && back>gap && attempt>back);
        assertTrue(data.indexOf("Возврат через",start)>start);
        assertTrue(data.indexOf("Итог 0",attempt)>attempt);
        noReportData(data);
        log.dismiss();
    }

    private VaultCycleTest testKeys;
    private Recorder setupAutoMode() throws Exception {
        testKeys=new VaultCycleTest();
        testKeys.setup();
        new Vault(c.get()).save(new byte[]{7,8,9});
        Recorder r=inboxSetup(true,false);
        tap("Настроить автопродление");
        AlertDialog d=dialog("Сверить метку Natro Test");
        input(d.getWindow().getDecorView()).setText(MARK);
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idleFor(200,TimeUnit.MILLISECONDS);
        dialog("Источник для Natro Test");
        return r;
    }
    private Consent localGrant() throws Exception {
        Recorder r=setupAutoMode();
        AlertDialog source=dialog("Источник для Natro Test");
        source.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        main.idleFor(200,TimeUnit.MILLISECONDS);
        AlertDialog d=dialog("Разрешить фоновую установку?");
        assertNotNull(find(d.getWindow().getDecorView(),"Локальный обмен Natro"));
        assertNotNull(find(d.getWindow().getDecorView(),"после перезагрузки"));
        assertTrue((d.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE)!=0);
        d.onWindowFocusChanged(true);
        return new Consent(r,d,null);
    }
    @Test public void localConsentAndRevocation() throws Exception {
        Consent consent=localGrant();
        Vault vault=new Vault(c.get());
        consent.type(consent.code);
        assertFalse(vault.hasCycle());
        consent.done();
        main.idleFor(300,TimeUnit.MILLISECONDS);
        assertTrue(AutoService.enabled(vault));
        assertTrue(Cycle.decode(vault.cycle()).host.isEmpty());
        assertEquals(1,consent.recorder.tasks.size());
        assertFalse(consent.dialog.isShowing());
        tap("Отключить авто");
        assertFalse(AutoService.enabled(vault));
        assertTrue(vault.hasCycle());
        main.idleFor(300,TimeUnit.MILLISECONDS);
        shown("Авторежим выключен");
        consent.assertPrivate();
    }
    @Test public void autoRefusesObscuredConsent() throws Exception {
        Consent consent=localGrant();
        consent.type(consent.code);
        touch(consent.dialog,consent.edit,SystemClock.uptimeMillis(),MotionEvent.ACTION_DOWN,
                MotionEvent.FLAG_WINDOW_IS_OBSCURED);
        consent.done();
        main.idleFor(300,TimeUnit.MILLISECONDS);
        assertFalse(consent.dialog.isShowing());
        assertFalse(new Vault(c.get()).hasCycle());
        assertEquals(1,consent.recorder.tasks.size());
    }
    @Test public void autoCannotCrossNetworks() throws Exception {
        Consent consent=localGrant();
        consent.type(consent.code);
        routeNow(187,"192.168.20");
        consent.done();
        main.idleFor(300,TimeUnit.MILLISECONDS);
        assertFalse(consent.dialog.isShowing());
        assertFalse(new Vault(c.get()).hasCycle());
    }
    // Synthetic non-Natro apps, no package-manager assumptions and no account or phone traffic.
    private Recorder batchScan(boolean twoTeams) throws Exception {
        testKeys=new VaultCycleTest();
        testKeys.setup();
        new Vault(c.get()).save(new byte[]{7,8,9});
        Recorder r=record();
        net(181,"172.20.10");
        tap("Продлить все");
        assertEquals(1,r.tasks.size());
        Attempt owner=r.tasks.get(0);
        assertTrue(owner.all);
        java.util.List<Profiles.Entry> entries=new java.util.ArrayList<>();
        StringBuilder wire=new StringBuilder("ALL");
        for(int i=0;i<(twoTeams?2:1);i++) {
            String team=i==0?"ABCDE12345":"ZZZZZ54321";
            String bundle=i==0?"org.owner.calendar":"org.owner.notes";
            entries.add(new Profiles.Entry("Приложение",java.time.LocalDateTime.of(2030,1,1,12,0),
                team+"."+bundle,team,new String(new char[64]).replace('\0',i==0?'A':'B')));
            wire.append("\n").append(bundle).append("\t").append(team).append(".").append(bundle)
                .append("\t").append(team).append("\t5.4\t32\t");
        }
        owner.batchInventory=BatchInventory.from(new Profiles.Report(true,"",entries),wire.toString());
        assertEquals(entries.size(),owner.batchInventory.eligible.size());
        c.get().finish(owner,0,"ignored");
        main.idleFor(150,TimeUnit.MILLISECONDS);
        return r;
    }
    private AlertDialog groupLogin(int which) {
        AlertDialog groups=dialog("Продлить все");
        View root=groups.getWindow().getDecorView();
        assertNull(find(root,"ABCDE12345"));
        assertNull(find(root,"ZZZZZ54321"));
        TextView team=find(root,"Команда "+which+" • профилей 1",true);
        assertTrue(team.getFilterTouchesWhenObscured());
        assertTrue(team.performClick());
        main.idleFor(100,TimeUnit.MILLISECONDS);
        return dialog("Вход в Apple");
    }
    @Test public void batchNeverAssumesFirstTeamAndDropsSessionWhenCancelled() throws Exception {
        Recorder r=batchScan(true);
        AlertDialog login=groupLogin(2);
        assertEquals("ZZZZZ54321",((Profiles.Entry)field(login,"teamEntry")).team);
        byte[] session={5,4,3,2,1};
        loginCompleted(login,session);
        AlertDialog prompt=dialog("Продление профилей");
        assertTrue(prompt.getButton(AlertDialog.BUTTON_NEUTRAL).getFilterTouchesWhenObscured());
        assertTrue(prompt.getButton(AlertDialog.BUTTON_POSITIVE).getFilterTouchesWhenObscured());
        prompt.cancel();
        main.idleFor(100,TimeUnit.MILLISECONDS);
        assertArrayEquals(new byte[5],session);
        assertNull(new Vault(c.get()).batch());
        assertEquals(1,r.tasks.size());
        tap("Журнал");
        View log=dialog("Журнал текущего запуска").getWindow().getDecorView();
        assertNull(find(log,"org.owner"));
        assertNull(find(log,"ZZZZZ54321"));
    }
    @Test public void batchConfirmedByCodeAndRevokedWithoutNatroTest() throws Exception {
        Recorder r=batchScan(false);
        byte[] session={9,8,7,6}, expected=session.clone();
        loginCompleted(groupLogin(1),session);
        AlertDialog prompt=dialog("Продление профилей");
        prompt.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idleFor(200,TimeUnit.MILLISECONDS);
        Vault vault=new Vault(c.get());
        assertNull(vault.batch());
        AlertDialog confirmation=dialog("Разрешить фоновую установку?");
        confirmation.onWindowFocusChanged(true);
        Consent consent=new Consent(r,confirmation,null);
        consent.type(consent.code);
        consent.done();
        main.idleFor(200,TimeUnit.MILLISECONDS);
        BatchState grant=vault.batch();
        assertNotNull(grant);
        assertTrue(grant.enabled);
        assertEquals("ABCDE12345",grant.team);
        assertArrayEquals(new byte[4],session);
        assertArrayEquals(expected,vault.batchSession(grant));
        shown("Продлить сейчас",true);
        shown("Все приложения команды");
        tap("Отключить авто");
        assertFalse(AutoService.enabled(vault));
        assertThrows(Exception.class,()->vault.batchSession(grant));
        assertEquals(1,r.tasks.size());
    }
    @Test public void batchSessionCannotCrossRoutes() throws Exception {
        batchScan(false);
        byte[] session={2,6,7};
        loginCompleted(groupLogin(1),session);
        AlertDialog choice=dialog("Продление профилей");
        routeNow(187,"192.168.20");
        choice.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idleFor(200,TimeUnit.MILLISECONDS);
        assertFalse(choice.isShowing());
        assertArrayEquals(new byte[3],session);
        assertNull(new Vault(c.get()).batch());
    }
    @Test public void batchPreviewCancellationErasesQueuedLoginWithoutConsent() throws Exception {
        Recorder r=batchScan(false);
        byte[] session={1,7,2,8};
        loginCompleted(groupLogin(1),session);
        AlertDialog choice=dialog("Продление профилей");
        choice.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        main.idleFor(200,TimeUnit.MILLISECONDS);
        assertNotNull(r.previewJob);
        assertNull(new Vault(c.get()).batch());
        tap("Остановить");
        main.idleFor(200,TimeUnit.MILLISECONDS);
        assertArrayEquals(new byte[4],session);
        r.previewJob.run(); // Cancelled during queueing, no network calls allowed.
        main.idleFor(100,TimeUnit.MILLISECONDS);
        shown("Проверка отменена");
        assertNull(new Vault(c.get()).batch());
    }
    @Test public void batchLateResultNeverTriggersLogin() throws Exception {
        Recorder r=record();
        testKeys=new VaultCycleTest();
        testKeys.setup();
        new Vault(c.get()).save(new byte[]{3,5});
        net(182,"172.20.10");
        tap("Продлить все");
        Attempt owner=r.tasks.get(0);
        main.idleFor(100,TimeUnit.MILLISECONDS);
        tap("Остановить");
        owner.batchInventory=BatchInventory.from(new Profiles.Report(true,""),"ALL");
        c.get().finish(owner,0,"ignored");
        main.idleFor(150,TimeUnit.MILLISECONDS);
        shown("ОСТАНОВЛЕНО");
        assertNull(new Vault(c.get()).batch());
    }

    private AlertDialog appleLogin() {
        AlertDialog sources=dialog("Источник для Natro Test");
        action(sources,AlertDialog.BUTTON_POSITIVE,"Сервер");
        action(sources,AlertDialog.BUTTON_NEUTRAL,"Локальный обмен");
        action(sources,AlertDialog.BUTTON_NEGATIVE,"Отмена");
        TextView apple=find(sources.getWindow().getDecorView(),"На магнитоле • Apple",true);
        assertNotNull(apple);
        assertTrue(apple.getFilterTouchesWhenObscured());
        assertTrue(apple.isShown() && apple.getWidth()>0 && apple.getHeight()>=48);
        assertTrue(apple.performClick());
        main.idleFor(200,TimeUnit.MILLISECONDS);
        assertFalse(sources.isShowing());
        return dialog("Вход в Apple");
    }

    // Deliver a synthetic completion without invoking the native client or any network.
    private void loginCompleted(AlertDialog login,byte[] session) throws Exception {
        java.lang.reflect.Method callback=login.getClass().getDeclaredMethod("ready",byte[].class);
        callback.setAccessible(true);
        callback.invoke(login,(Object)session);
        main.idleFor(200,TimeUnit.MILLISECONDS);
    }

    @Test public void appleLoginCancellationAndLateResult() throws Exception {
        Recorder recorder=setupAutoMode();
        AlertDialog login=appleLogin();
        View root=login.getWindow().getDecorView();
        assertNotNull(find(root,"new.ani.sidestore.io"));
        assertNotNull(find(root,"Пароль и код не сохраняются"));
        assertTrue((login.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE)!=0);
        EditText user=(EditText)field(login,"user"), pass=(EditText)field(login,"password"), pin=(EditText)field(login,"pin");
        assertTrue(user.isShown() && pass.isShown());
        assertFalse(pin.isShown());
        for(EditText input:new EditText[]{user,pass,pin}) {
            assertFalse(input.isSaveEnabled());
            assertFalse(input.isSaveFromParentEnabled());
            assertTrue(input.getFilterTouchesWhenObscured());
            assertEquals(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS,input.getImportantForAutofill());
            assertTrue((input.getImeOptions() & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)!=0);
        }
        TextView submit=action(login,AlertDialog.BUTTON_POSITIVE,"Войти");
        assertTrue(submit.getFilterTouchesWhenObscured());
        submit.performClick();
        main.idle();
        assertNotNull(find(root,"Введите адрес и пароль Apple"));
        assertFalse((boolean)field(login,"started"));
        user.setText("demo@example.invalid");
        pass.setText("test-only-password");
        pin.setText("524160");
        action(login,AlertDialog.BUTTON_NEGATIVE,"Отмена").performClick();
        main.idleFor(200,TimeUnit.MILLISECONDS);
        assertFalse(login.isShowing());
        assertTrue((boolean)field(login,"revoked"));
        assertEquals(0,user.length()+pass.length()+pin.length());
        byte[] late={7,4,1,9};
        loginCompleted(login,late);
        assertArrayEquals(new byte[late.length],late);
        assertNull(field(c.get(),"pending"));
        assertFalse(new Vault(c.get()).hasCycle());
        assertEquals(1,recorder.tasks.size());
        tap("Журнал");
        View transcript=dialog("Журнал текущего запуска").getWindow().getDecorView();
        assertNull(find(transcript,"demo@example.invalid"));
        assertNull(find(transcript,"test-only-password"));
        assertNull(find(transcript,"524160"));
    }

    // Only the UI challenge callback runs on a worker. No login credentials are submitted.
    private java.util.concurrent.FutureTask<byte[]> pendingChallenge(AlertDialog login) throws Exception {
        java.lang.reflect.Method method=login.getClass().getDeclaredMethod("askCode");
        method.setAccessible(true);
        java.util.concurrent.FutureTask<byte[]> challenge=new java.util.concurrent.FutureTask<>(
            () -> (byte[])method.invoke(login));
        Thread worker=new Thread(challenge,"synthetic-challenge");
        worker.setDaemon(true);
        worker.start();
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
        while(!(boolean)field(login,"waiting") && !challenge.isDone() && System.nanoTime()<deadline) {
            main.idle();
            Thread.yield();
        }
        main.idleFor(100,TimeUnit.MILLISECONDS);
        assertTrue((boolean)field(login,"waiting"));
        return challenge;
    }

    @Test public void appleChallengeOnlyAcceptsSixDigits() throws Exception {
        setupAutoMode();
        AlertDialog login=appleLogin();
        java.util.concurrent.FutureTask<byte[]> challenge=pendingChallenge(login);
        EditText pin=(EditText)field(login,"pin");
        assertTrue(pin.isShown());
        TextView confirm=action(login,AlertDialog.BUTTON_POSITIVE,"Подтвердить");
        pin.setText("0123");
        confirm.performClick();
        assertEquals(0,pin.length());
        assertNotNull(pin.getError());
        assertFalse(challenge.isDone());
        pin.setText("028147");
        confirm.performClick();
        assertArrayEquals("028147".getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                challenge.get(2,TimeUnit.SECONDS));
        assertEquals(0,pin.length());
        assertFalse(confirm.isEnabled());
        assertFalse(pin.isShown());
        assertFalse(new Vault(c.get()).hasCycle());
        login.cancel();
        main.idle();
        tap("Журнал");
        assertNull(find(dialog("Журнал текущего запуска").getWindow().getDecorView(),"028147"));
    }

    @Test public void appleChallengeStopsWhenScreenCloses() throws Exception {
        setupAutoMode();
        AlertDialog login=appleLogin();
        java.util.concurrent.FutureTask<byte[]> challenge=pendingChallenge(login);
        EditText pin=(EditText)field(login,"pin");
        pin.setText("1234");
        c.pause();
        try {
            main.idle();
            assertFalse(login.isShowing());
            assertNull(challenge.get(2,TimeUnit.SECONDS));
            assertEquals(0,pin.length());
            assertFalse(new Vault(c.get()).hasCycle());
        } finally { c.resume().visible(); }
    }

    @Test public void appleLoginCannotFollowRouteChange() throws Exception {
        setupAutoMode();
        AlertDialog login=appleLogin();
        EditText pass=(EditText)field(login,"password");
        pass.setText("test-only-password");
        routeNow(187,"192.168.20");
        byte[] stale={1,4,9};
        loginCompleted(login,stale);
        assertArrayEquals(new byte[stale.length],stale);
        assertFalse(login.isShowing());
        assertEquals(0,pass.length());
        assertFalse(new Vault(c.get()).hasCycle());
    }

    private Consent appleConsent(byte[] session) throws Exception {
        Recorder recorder=setupAutoMode();
        AlertDialog login=appleLogin();
        loginCompleted(login,session);
        assertFalse(login.isShowing());
        assertFalse(new Vault(c.get()).hasCycle());
        AlertDialog offer=dialog("Разрешить фоновую установку?");
        assertNotNull(find(offer.getWindow().getDecorView(),"Apple • сохранить сеанс до отключения"));
        offer.onWindowFocusChanged(true);
        return new Consent(recorder,offer,null);
    }

    @Test public void appleLoginAloneCannotEnableAuto() throws Exception {
        byte[] session={3,9,8,1};
        Consent consent=appleConsent(session);
        consent.type(consent.code);
        consent.dialog.cancel();
        main.idleFor(200,TimeUnit.MILLISECONDS);
        assertArrayEquals(new byte[session.length],session);
        assertFalse(new Vault(c.get()).hasCycle());
        assertEquals(1,consent.recorder.tasks.size());
    }

    @Test public void appleSessionRequiresConsentAndIsRevokedWhenDisabled() throws Exception {
        byte[] session={2,6,3,8}, expected=session.clone();
        Consent consent=appleConsent(session);
        consent.type(consent.code);
        consent.done();
        main.idleFor(200,TimeUnit.MILLISECONDS);
        assertArrayEquals(new byte[session.length],session);
        Vault vault=new Vault(c.get());
        Cycle scope=Cycle.decode(vault.cycle());
        assertTrue(scope.builtin() && scope.enabled);
        assertArrayEquals(expected,vault.readPortal(scope.token));
        assertEquals(1,consent.recorder.tasks.size());
        tap("Отключить авто");
        assertFalse(AutoService.enabled(vault));
        assertThrows(Exception.class,()->vault.readPortal(scope.token));
        tap("Журнал");
        assertNull(find(dialog("Журнал текущего запуска").getWindow().getDecorView(),scope.token));
    }
    @Test public void autoRequiresRealServerSettings() throws Exception {
        setupAutoMode();
        dialog("Источник для Natro Test").getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idleFor(200,TimeUnit.MILLISECONDS);
        AlertDialog settings=dialog("Личный сервер");
        View root=settings.getWindow().getDecorView();
        EditText host=input(root);
        EditText token=(EditText)((ViewGroup)host.getParent()).getChildAt(1);
        String name="private.example.test", credential="cdef0123456789abcdef0123456789ab";
        host.setText("http://bad");
        token.setText(credential);
        settings.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idle();
        assertTrue(settings.isShowing());
        assertFalse(new Vault(c.get()).hasCycle());
        host.setText(name);
        settings.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        main.idleFor(200,TimeUnit.MILLISECONDS);
        assertEquals(0,token.length());
        AlertDialog offer=dialog("Разрешить фоновую установку?");
        assertNotNull(find(offer.getWindow().getDecorView(),name));
        assertNull(find(offer.getWindow().getDecorView(),credential));
        offer.onWindowFocusChanged(true);
        EditText pin=input(offer.getWindow().getDecorView());
        pin.setText(find(offer.getWindow().getDecorView(),"Код ").getText().toString().substring(4));
        pin.onEditorAction(EditorInfo.IME_ACTION_DONE);
        main.idleFor(200,TimeUnit.MILLISECONDS);
        Cycle scope=Cycle.decode(new Vault(c.get()).cycle());
        assertTrue(scope.enabled);
        assertEquals(name,scope.host);
        assertEquals(credential,scope.token);
        tap("Отключить авто");
        assertFalse(new Vault(c.get()).cycle().contains(credential));
        tap("Журнал");
        View transcript=dialog("Журнал текущего запуска").getWindow().getDecorView();
        assertNull(find(transcript,name));
        assertNull(find(transcript,credential));
    }
}
