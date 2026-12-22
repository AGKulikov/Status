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
    private final java.util.ArrayList<Long> delays=new java.util.ArrayList<>();
    private void schedule(Runnable task, long delay){ probes.add(task); delays.add(delay); }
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
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);assertEquals(1,starts);
    }
    @Test public void lateConnectionInvokesWithoutAnotherTimerAndStopRejectsStaleCallback(){
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);assertEquals(0,starts);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        cb.onAvailable(wifi);assertEquals(0,starts);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        cb.onCapabilitiesChanged(wifi,manager.getNetworkCapabilities(wifi));assertEquals(1,starts);
        MediaAutoResumeWifi.stop();cb.onAvailable(wifi);assertEquals(1,starts);
        assertTrue(shadow.getNetworkCallbacks().isEmpty());
    }
    @Test public void repeatedWaitKeepsOneSubscriptionAndUsesCurrentPlan(){
        MediaAutoResumeWifi.await(context,()->starts+=100,this::schedule);
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        assertEquals(1,shadow.getNetworkCallbacks().size());
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        shadow.getNetworkCallbacks().iterator().next().onAvailable(wifi);assertEquals(1,starts);
    }
    @Test public void linkChangeRechecksConnectionWithoutSpendingTheFallbackPeriod(){
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,false);
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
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
        MediaAutoResumeWifi.await(context,()->starts+=10,this::schedule);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        cb.onLinkPropertiesChanged(wifi,new LinkProperties());
        assertEquals(1,starts);
        shadow.getNetworkCallbacks().iterator().next().onLinkPropertiesChanged(wifi,new LinkProperties());
        assertEquals(11,starts);
    }
    @Test public void lateNetworkInfoGetsOneShortProbeEvenWithoutAnotherCallback(){
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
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
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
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
        MediaAutoResumeWifi.await(context,()->starts+=10,this::schedule);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        probes.get(6).run();
        assertEquals(0,starts);
    }
    @Test public void kx11LateConnectedAfterOneSecondDoesNotWaitForFiveSecondAlarm(){
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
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
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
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
    @Test public void confirmedLossAndReturnCanReuseNetworkIdAndPendingProbe(){
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        cb.onAvailable(wifi);
        for(int i=0;i<5;i++) probes.get(i).run();
        cb.onLost(wifi);
        cb.onAvailable(network(41));
        assertEquals(6,probes.size());
        probes.get(5).run();
        assertEquals(7,probes.size());
        assertEquals(0,starts);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        probes.get(6).run();
        assertEquals(1,starts);
    }
    @Test public void rearmingAfterLostDispatchDoesNotInheritExhaustedProbeBudget(){
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        cb.onAvailable(wifi);
        for(int i=0;i<5;i++) probes.get(i).run();
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        cb.onLinkPropertiesChanged(wifi,new LinkProperties());
        assertEquals(1,starts);
        // Wi-Fi vanished by the actual PLAY guard. No onLost or onAvailable follows.
        shadow.clearAllNetworks();
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        assertEquals(6,probes.size());
        probes.get(5).run();
        assertEquals(7,probes.size());
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        probes.get(6).run();
        assertEquals(2,starts);
        assertEquals(1,shadow.getNetworkCallbacks().size());
    }
    @Test public void wifiLostAtDispatchGetsOneBoundedBurstWithoutAnotherNetworkEvent(){
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        cb.onAvailable(wifi);
        assertEquals(1,starts);
        assertTrue(probes.isEmpty());
        shadow.clearAllNetworks();
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        for(int i=0;i<6;i++){
            // A duplicate alarm must not extend this new series.
            MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
            assertEquals(i+1,probes.size());
            probes.get(i).run();
        }
        assertEquals(6,probes.size());
        assertEquals(1,starts);
    }
    @Test public void manualPauseWinsWhenWifiReturnsDuringRearmedProbe(){
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        cb.onAvailable(wifi);
        shadow.clearAllNetworks();
        java.util.concurrent.atomic.AtomicBoolean current=new java.util.concurrent.atomic.AtomicBoolean(true);
        BootPlayPermit permit=new BootPlayPermit(current::get,()->MediaAutoResumeWifi.connected(context));
        assertEquals(BootPlayPermit.Decision.WAIT_FOR_WIFI,BootPlayPermit.beforePlay(permit));
        java.util.List<BootPlayPermit.Decision> decisions=new java.util.ArrayList<>();
        MediaAutoResumeWifi.await(context,()->decisions.add(BootPlayPermit.beforePlay(permit)),this::schedule);
        current.set(false); // The user paused before the queued probe, cleanup is still pending.
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        probes.get(0).run();
        cb.onAvailable(wifi);
        assertEquals(java.util.Collections.singletonList(BootPlayPermit.Decision.CANCEL),decisions);
        assertEquals(1,starts);
    }
    @Test public void lossOfAnOlderNetworkDoesNotResetTheCurrentBudget(){
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        cb.onAvailable(wifi);
        Network replacement=network(43);
        cb.onAvailable(replacement);
        for(int i=0;i<6;i++) {
            cb.onLost(wifi);
            cb.onAvailable(replacement);
            probes.get(i).run();
        }
        assertEquals(6,probes.size());
        assertEquals(0,starts);
    }
    @Test public void duplicateCallbacksDoNotExtendTheSameWifiProbeBurst(){
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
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
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        cb.onAvailable(wifi);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        cb.onCapabilitiesChanged(wifi,manager.getNetworkCapabilities(wifi));
        assertEquals(1,starts);
        probes.get(0).run();
        shadow.clearAllNetworks();
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        cb.onAvailable(wifi);
        assertEquals(2,probes.size());
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        probes.get(1).run();
        assertEquals(2,starts);
    }
    @Test public void callbackBurstIsOneShotAndTransientLossCanRearm(){
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        ConnectivityManager.NetworkCallback cb=shadow.getNetworkCallbacks().iterator().next();
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        cb.onAvailable(wifi);
        cb.onCapabilitiesChanged(wifi,manager.getNetworkCapabilities(wifi));
        assertEquals(1,starts);
        shadow.clearAllNetworks();
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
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
                MediaAutoResumeWifi.release(1,20800,true));
        assertEquals("observed_wait_ms=unknown",MediaAutoResumeWifi.release(1,20801,true));
    }
    @Test public void wifiRestoredDuringPreparationReportsWaitExactlyOnce(){
        assertNull(MediaAutoResumeWifi.release(1,7000,false));
        MediaAutoResumeWifi.offline(1,7058,7000);
        MediaAutoResumeWifi.offline(1,7720,12058);
        assertEquals("observed_wait_ms=4700, fallback_polls=0, duplicate_deliveries=1",
                MediaAutoResumeWifi.release(1,11758,false));
        assertNull(MediaAutoResumeWifi.release(1,11759,false));
        MediaAutoResumeWifi.offline(1,12000,11900);
        MediaAutoResumeWifi.stop();
        assertNull(MediaAutoResumeWifi.release(1,12100,false));
        MediaAutoResumeWifi.offline(1,13000,12900);
        assertNull(MediaAutoResumeWifi.release(2,13100,false));
    }
    @Test public void restartOrSupersedingBootCannotInheritPollSuppression(){
        assertEquals(MediaAutoResumeWifi.Wait.FIRST,MediaAutoResumeWifi.offline(1,100,100));
        assertEquals(MediaAutoResumeWifi.Wait.FIRST,MediaAutoResumeWifi.offline(2,101,5100));
        MediaAutoResumeWifi.stop();
        assertEquals(MediaAutoResumeWifi.Wait.FIRST,MediaAutoResumeWifi.offline(2,102,5101));
    }

    @Test public void firstColdWaitCanObserveWifiWithoutAnyNetworkCallback() {
        assertEquals(MediaAutoResumeWifi.Wait.FIRST,MediaAutoResumeWifi.offline(912,3000,3000));
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        assertEquals(1,probes.size());
        for (int n=0;n<4;n++) {
            MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
            assertEquals(n+1,probes.size());
            probes.get(n).run();
        }
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        probes.get(4).run();
        assertEquals(1,starts);
        shadow.getNetworkCallbacks().iterator().next().onAvailable(wifi);
        assertEquals(1,starts);
        MediaAutoResumeWifi.release(912,4750,true);
        assertTrue(shadow.getNetworkCallbacks().isEmpty());
    }

    @Test public void lateHotspotWithoutCallbackUsesOnlyThreeDistinctFallbackWindows() {
        MediaAutoResumeWifi.offline(912,3000,3000);
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        for(int n=0;n<6;n++) probes.get(n).run();
        for(int period=1;period<=4;period++){
            long now=3000+period*5000L;
            assertEquals(MediaAutoResumeWifi.Wait.POLL,MediaAutoResumeWifi.offline(912,now,now));
            MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
            assertEquals(MediaAutoResumeWifi.Wait.DUPLICATE,MediaAutoResumeWifi.offline(912,now+1,now+5000));
            MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
            if(period<=3) for(int i=0;i<3;i++){
                int index=6+(period-1)*3+i;
                assertEquals(1250L,delays.get(index).longValue());
                probes.get(index).run();
            }
            assertEquals(6+Math.min(3,period)*3,probes.size());
            assertEquals(0,starts);
        }
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        shadow.getNetworkCallbacks().iterator().next().onAvailable(wifi);
        assertEquals(1,starts);
    }

    @Test public void dec22LateWifiWakesOnceAtThirdPollEvenWithoutAvailabilityEvent() {
        MediaAutoResumeWifi.offline(912,3000,3000);
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        for(int n=0;n<6;n++) probes.get(n).run();
        for(int period=1;period<=3;period++){
            long now=3000+period*5000L;
            MediaAutoResumeWifi.offline(912,now,now);
            MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
            for(int i=0;i<(period==3 ? 1 : 3);i++) probes.get(6+(period-1)*3+i).run();
        }
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        probes.get(13).run();
        assertEquals(1,starts);
        shadow.getNetworkCallbacks().iterator().next().onAvailable(wifi);
        assertEquals(1,starts);
    }

    @Test public void firstColdWaitCannotRearmForeverOrCrossStop() {
        MediaAutoResumeWifi.offline(912,3000,3000);
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        for (int i=0; i<6; i++) probes.get(i).run();
        MediaAutoResumeWifi.await(context,()->starts++,this::schedule);
        assertEquals(6,probes.size());
        assertEquals(java.util.Arrays.asList(350L,350L,500L,700L,1000L,1300L),delays);
        MediaAutoResumeWifi.stop();
        MediaAutoResumeWifi.offline(913,8000,8000);
        MediaAutoResumeWifi.await(context,()->starts+=10,this::schedule);
        add(wifi,ConnectivityManager.TYPE_WIFI,NetworkCapabilities.TRANSPORT_WIFI,true);
        probes.get(5).run();
        assertEquals(0,starts);
        probes.get(6).run();
        assertEquals(10,starts);
    }
}
