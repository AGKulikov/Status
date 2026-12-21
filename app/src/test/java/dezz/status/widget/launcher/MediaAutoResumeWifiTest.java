package dezz.status.widget.launcher;

import android.app.Application;
import android.content.Context;
import android.net.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowConnectivityManager;
import static org.junit.Assert.*;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

@RunWith(RobolectricTestRunner.class) @Config(sdk=28,application=Application.class)
public class MediaAutoResumeWifiTest {
    private final java.util.ArrayList<Runnable> probes=new java.util.ArrayList<>();
    Context context; ConnectivityManager manager; ShadowConnectivityManager shadow;
    Network wifi=network(41); int starts;
    static Network network(int id){return ReflectionHelpers.callConstructor(Network.class,ClassParameter.from(int.class,id));}
    @Before public void setup(){
        MediaAutoResumeWifi.stop();context=RuntimeEnvironment.getApplication();
        manager=context.getSystemService(ConnectivityManager.class);shadow=Shadows.shadowOf(manager);
        shadow.clearAllNetworks();
    }
    @After public void cleanup(){MediaAutoResumeWifi.stop();}
    void add(Network n,int type,int transport,boolean connected){
        NetworkInfo info=org.robolectric.shadows.ShadowNetworkInfo.newInstance(
                connected?NetworkInfo.DetailedState.CONNECTED:NetworkInfo.DetailedState.DISCONNECTED,
                type,0,true,connected?NetworkInfo.State.CONNECTED:NetworkInfo.State.DISCONNECTED);
        shadow.addNetwork(n,info);
        NetworkCapabilities caps=new NetworkCapabilities();
        ReflectionHelpers.callInstanceMethod(caps,"addTransportType",ClassParameter.from(int.class,transport));
        shadow.setNetworkCapabilities(n,caps);
    }
    @Test public void ethernetAndDisconnectedWifiDoNotOpenGate(){
        add(network(42),ConnectivityManager.TYPE_ETHERNET,NetworkCapabilities.TRANSPORT_ETHERNET,true);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,false);
        assertFalse(MediaAutoResumeWifi.connected(context));
    }
    @Test public void connectedWifiNeedsNoValidatedInternet(){
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        assertTrue(MediaAutoResumeWifi.connected(context));
        MediaAutoResumeWifi.await(context,()->starts++,probes::add);assertEquals(1,starts);
    }
    @Test public void lateConnectionInvokesWithoutAnotherTimerAndStopRejectsStaleCallback(){
        MediaAutoResumeWifi.await(context,()->starts++,probes::add);assertEquals(0,starts);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        cb.onAvailable(wifi);assertEquals(0,starts);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        cb.onCapabilitiesChanged(wifi,manager.getNetworkCapabilities(wifi));assertEquals(1,starts);
        MediaAutoResumeWifi.stop();cb.onAvailable(wifi);assertEquals(1,starts);
        assertTrue(shadow.getNetworkCallbacks().isEmpty());
    }
    @Test public void repeatedWaitKeepsOneSubscriptionAndUsesCurrentPlan(){
        MediaAutoResumeWifi.await(context,()->starts+=100,probes::add);
        MediaAutoResumeWifi.await(context,()->starts++,probes::add);
        assertEquals(1,shadow.getNetworkCallbacks().size());
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        shadow.getNetworkCallbacks().iterator().next().onAvailable(wifi);assertEquals(1,starts);
    }
    @Test public void linkChangeRechecksConnectionWithoutSpendingTheFallbackPeriod(){
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,false);
        MediaAutoResumeWifi.await(context,()->starts++,probes::add);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        cb.onAvailable(wifi);
        cb.onCapabilitiesChanged(wifi,manager.getNetworkCapabilities(wifi));
        cb.onLinkPropertiesChanged(wifi,new LinkProperties());
        assertEquals(0,starts);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        cb.onLinkPropertiesChanged(wifi,new LinkProperties());
        assertEquals(1,starts);
        cb.onCapabilitiesChanged(wifi,manager.getNetworkCapabilities(wifi));
        cb.onLinkPropertiesChanged(wifi,new LinkProperties());
        assertEquals(1,starts);
        MediaAutoResumeWifi.stop();
        shadow.clearAllNetworks();
        MediaAutoResumeWifi.await(context,()->starts+=10,probes::add);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        cb.onLinkPropertiesChanged(wifi,new LinkProperties());
        assertEquals(1,starts);
        shadow.getNetworkCallbacks().iterator().next().onLinkPropertiesChanged(wifi,new LinkProperties());
        assertEquals(11,starts);
    }
    @Test public void lateNetworkInfoGetsOneShortProbeEvenWithoutAnotherCallback(){
        MediaAutoResumeWifi.await(context,()->starts++,probes::add);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,false);
        cb.onAvailable(wifi);
        cb.onCapabilitiesChanged(wifi,manager.getNetworkCapabilities(wifi));
        cb.onLinkPropertiesChanged(wifi,new LinkProperties());
        assertEquals(1,probes.size());
        assertEquals(0,starts);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        probes.get(0).run();
        cb.onAvailable(wifi);
        assertEquals(1,starts);
        assertEquals(1,probes.size());
    }
    @Test public void staleProbeCannotTriggerANewBootOrPollIndefinitely(){
        MediaAutoResumeWifi.await(context,()->starts++,probes::add);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        cb.onAvailable(wifi);
        for (int i=0; i<6; i++) {
            assertEquals(i+1,probes.size());
            probes.get(i).run();
        }
        assertEquals(6,probes.size());
        cb.onAvailable(wifi);
        assertEquals(7,probes.size());
        MediaAutoResumeWifi.stop();
        MediaAutoResumeWifi.await(context,()->starts+=10,probes::add);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        probes.get(6).run();
        assertEquals(0,starts);
    }
    @Test public void kx11LateConnectedAfterOneSecondDoesNotWaitForFiveSecondAlarm(){
        MediaAutoResumeWifi.await(context,()->starts++,probes::add);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        cb.onAvailable(wifi);
        probes.get(0).run();
        cb.onLinkPropertiesChanged(wifi,new LinkProperties());
        probes.get(1).run();
        assertEquals(3,probes.size());
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        probes.get(2).run();
        cb.onCapabilitiesChanged(wifi,manager.getNetworkCapabilities(wifi));
        assertEquals(1,starts);
        assertEquals(3,probes.size());
    }
    @Test public void newWifiAtEndOfOldProbeBurstGetsItsOwnBoundedChecks(){
        MediaAutoResumeWifi.await(context,()->starts++,probes::add);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        cb.onAvailable(wifi);
        for(int i=0;i<5;i++) probes.get(i).run();
        Network replacement=network(43);
        cb.onAvailable(replacement);
        cb.onLinkPropertiesChanged(replacement,new LinkProperties());
        assertEquals(6,probes.size()); // reuse the pending probe, never queue a second one
        probes.get(5).run();
        assertEquals(0,starts);
        assertEquals(7,probes.size());
        add(replacement,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        probes.get(6).run();
        assertEquals(1,starts);
        cb.onAvailable(replacement);
        assertEquals(1,starts);
        assertEquals(7,probes.size());
    }
    @Test public void duplicateCallbacksDoNotExtendTheSameWifiProbeBurst(){
        MediaAutoResumeWifi.await(context,()->starts++,probes::add);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        cb.onAvailable(wifi);
        for(int i=0;i<6;i++) {
            cb.onAvailable(network(41)); // same netId with a fresh object
            cb.onCapabilitiesChanged(wifi,new NetworkCapabilities());
            cb.onLinkPropertiesChanged(wifi,new LinkProperties());
            probes.get(i).run();
        }
        assertEquals(6,probes.size());
        assertEquals(0,starts);
    }
    @Test public void consumedTimerDoesNotBlockRearmingAfterBriefWifiLoss(){
        MediaAutoResumeWifi.await(context,()->starts++,probes::add);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        cb.onAvailable(wifi);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        cb.onCapabilitiesChanged(wifi,manager.getNetworkCapabilities(wifi));
        assertEquals(1,starts);
        probes.get(0).run();
        shadow.clearAllNetworks();
        MediaAutoResumeWifi.await(context,()->starts++,probes::add);
        cb.onAvailable(wifi);
        assertEquals(2,probes.size());
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        probes.get(1).run();
        assertEquals(2,starts);
    }
    @Test public void callbackBurstIsOneShotAndTransientLossCanRearm(){
        MediaAutoResumeWifi.await(context,()->starts++,probes::add);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        cb.onAvailable(wifi);
        cb.onCapabilitiesChanged(wifi,manager.getNetworkCapabilities(wifi));
        assertEquals(1,starts);
        shadow.clearAllNetworks();
        MediaAutoResumeWifi.await(context,()->starts++,probes::add);
        assertEquals(1,starts);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        cb.onAvailable(wifi);
        assertEquals(2,starts);
    }
    @Test public void duplicateDeliveryCannotSlideDeadlineOrSpendAttempt(){
        assertEquals(MediaAutoResumeWifi.Wait.FIRST,MediaAutoResumeWifi.offline(1,15500,15495));
        assertEquals(MediaAutoResumeWifi.Wait.DUPLICATE,MediaAutoResumeWifi.offline(1,15520,20500));
        assertEquals(MediaAutoResumeWifi.Wait.POLL,MediaAutoResumeWifi.offline(1,20500,20500));
        assertEquals(MediaAutoResumeWifi.Wait.DUPLICATE,MediaAutoResumeWifi.offline(1,20508,25500));
        assertEquals("observed_wait_ms=5300, fallback_polls=1, duplicate_deliveries=2",
                MediaAutoResumeWifi.release(1,20800));
        assertEquals("observed_wait_ms=unknown",MediaAutoResumeWifi.release(1,20801));
    }
    @Test public void restartOrSupersedingBootCannotInheritPollSuppression(){
        assertEquals(MediaAutoResumeWifi.Wait.FIRST,MediaAutoResumeWifi.offline(1,100,100));
        assertEquals(MediaAutoResumeWifi.Wait.FIRST,MediaAutoResumeWifi.offline(2,101,5100));
        MediaAutoResumeWifi.stop();
        assertEquals(MediaAutoResumeWifi.Wait.FIRST,MediaAutoResumeWifi.offline(2,102,5101));
    }
}
