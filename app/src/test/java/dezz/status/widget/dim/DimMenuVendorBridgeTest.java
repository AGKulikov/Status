/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.dim;

import android.app.Application;
import android.content.Intent;
import android.os.Looper;
import android.os.SystemClock;
import java.util.*;
import java.util.concurrent.Executor;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class DimMenuVendorBridgeTest {
    static final class Lane implements Executor {
        final Queue<Runnable> tasks=new ArrayDeque<>();
        public void execute(Runnable task){tasks.add(task);}
        void next(){assertFalse(tasks.isEmpty());tasks.remove().run();idle();}
    }
    static final class Listener implements DimMenuVendorBridge.Listener {
        int next,states;
        final List<String> navigation=new ArrayList<>();
        final List<Integer> health=new ArrayList<>();
        long receivedAt;
        public void onPrevious(){}
        public void onNext(){next++;}
        public void onConfirm(){}
        public void onVendorStateChanged(){states++;}
        public void onNavigationAction(int action,long time){
            assertSame(Looper.getMainLooper(),Looper.myLooper());
            navigation.add("action="+action);receivedAt=time;
        }
        public void onNavigationMode(int mode,long time){
            assertSame(Looper.getMainLooper(),Looper.myLooper());
            navigation.add("mode="+mode);receivedAt=time;
        }
        public void onNavigationHealth(int mode,long time){
            assertSame(Looper.getMainLooper(),Looper.myLooper());
            health.add(mode);receivedAt=time;
        }
    }
    static final class Session implements DimMenuVendorBridge.Connection {
        DimMenuVendorBridge.Events events;int closes,checks;boolean failed;
        Session(DimMenuVendorBridge.Events events){this.events=events;}
        public void check(){checks++;if(failed)throw new IllegalStateException("Binder unavailable");}
        public int checkedMode(){return 1;}
        public void close(){closes++;}
    }
    static void idle(){Shadows.shadowOf(Looper.getMainLooper()).idle();}
    static void after(long millis){Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(millis));}

    @Test public void healthCanOnlyReportCurrentSuccessfulReadsAndNeverIssuesModeEvents(){
        Lane lane=new Lane();Listener listener=new Listener();List<Session> sessions=new ArrayList<>();
        DimMenuVendorBridge bridge=new DimMenuVendorBridge(RuntimeEnvironment.getApplication(),listener,
                events->{Session s=new Session(events);sessions.add(s);return s;},lane);
        bridge.watchNavigation();bridge.start();lane.next();
        assertTrue(listener.health.isEmpty());
        after(15_000);
        long measured=SystemClock.elapsedRealtime();
        lane.next();
        assertEquals(Collections.singletonList(1),listener.health);
        assertEquals(measured,listener.receivedAt);
        assertTrue(listener.navigation.isEmpty());
        assertFalse(bridge.navigationIdleConfirmed());
        after(15_000);sessions.get(0).failed=true;lane.next();
        assertEquals(1,listener.health.size());
        lane.next();after(2_000);lane.next();
        after(15_000);
        lane.tasks.remove().run(); // posted MAIN callback belongs to the old connection
        bridge.stop();idle();lane.next();
        assertEquals(1,listener.health.size());
        assertTrue(listener.navigation.isEmpty());
    }

    @Test public void onlyActualTabCallbacksWithoutAnotherBlockerProvideTabEvidence() {
        Lane lane=new Lane();Listener listener=new Listener();List<Session> sessions=new ArrayList<>();
        DimMenuVendorBridge bridge=new DimMenuVendorBridge(RuntimeEnvironment.getApplication(),listener,
                events->{Session s=new Session(events);sessions.add(s);return s;},lane);
        bridge.watchNavigation();bridge.start();lane.next();
        Session a=sessions.get(0);
        assertEquals(-1,bridge.isolatedTabAt());
        for(int value:new int[]{1,2,1,5}){
            after(10);
            long receipt=SystemClock.uptimeMillis();
            a.events.state("onTabChanged",new Object[]{value});idle();
            assertEquals(receipt,bridge.isolatedTabAt());
            assertEquals(value!=1,bridge.permitsCurrentPresentation());
        }
        a.events.state("onControlCenterStateChanged",new Object[]{1});idle();
        assertEquals(-1,bridge.isolatedTabAt());
        a.events.state("onControlCenterStateChanged",new Object[]{0});idle();
        a.events.state("onTabChanged",new Object[]{99});idle();
        assertEquals(-1,bridge.isolatedTabAt());
        a.events.state("onTabChanged",new Object[]{5});idle();
        a.events.state("onEngineStatusChanged",new Object[]{true});idle();
        assertEquals(-1,bridge.isolatedTabAt());
        bridge.stop();lane.next();
    }

    @Test public void singleColdReadDoesNotStartAnotherPeriodicLoopOrOutrunCancellation() {
        Lane lane=new Lane();Listener listener=new Listener();List<Session> sessions=new ArrayList<>();
        DimMenuVendorBridge bridge=new DimMenuVendorBridge(RuntimeEnvironment.getApplication(),listener,
                events->{Session s=new Session(events);sessions.add(s);return s;},lane);
        bridge.watchNavigation();bridge.start();lane.next();
        bridge.repeatColdModeRead(()->true);
        after(100);lane.next();
        assertEquals(Collections.singletonList(1),listener.health);
        boolean[] current={true};
        bridge.repeatColdModeRead(()->current[0]);
        after(100);
        current[0]=false;
        lane.next();
        assertEquals(1,listener.health.size());
        bridge.repeatColdModeRead(()->false);
        after(100);assertTrue(lane.tasks.isEmpty());
        after(15_000);lane.next();
        assertEquals(2,listener.health.size());
        assertTrue(lane.tasks.isEmpty());
        bridge.stop();lane.next();
    }

    @Test public void reopeningTheChannelDoesNotDismissAnObservedMenuOrControlCenter(){
        Lane lane=new Lane();Listener listener=new Listener();List<Session> sessions=new ArrayList<>();
        DimMenuVendorBridge bridge=new DimMenuVendorBridge(RuntimeEnvironment.getApplication(),listener,
                events->{Session s=new Session(events);sessions.add(s);return s;},lane);
        bridge.watchNavigation();bridge.start();lane.next();
        assertTrue(bridge.permitsCurrentPresentation());
        Session a=sessions.get(0);
        a.events.state("onTabChanged",new Object[]{4});
        a.events.state("onControlCenterStateChanged",new Object[]{1});idle();
        a.failed=true;after(15_000);lane.next();lane.next();after(2_000);lane.next();
        Session b=sessions.get(1);
        assertTrue(bridge.isConnected());
        assertFalse(bridge.permitsCurrentPresentation());
        b.events.state("onControlCenterStateChanged",new Object[]{0});idle();
        assertFalse(bridge.permitsCurrentPresentation());
        a.events.state("onTabChanged",new Object[]{5});idle();
        assertFalse(bridge.permitsCurrentPresentation());
        b.events.state("onTabChanged",new Object[]{5});idle();
        assertTrue(bridge.permitsCurrentPresentation());
        assertFalse(bridge.navigationIdleConfirmed());
        bridge.stop();lane.next();
    }

    @Test public void registrationIsOffUiAndInitialCallbacksAreCopiedBeforePublication(){
        Lane lane=new Lane();Listener listener=new Listener();
        DimMenuVendorBridge bridge=new DimMenuVendorBridge(RuntimeEnvironment.getApplication(),listener,events->{
            Object[] reused={4};events.state("onTabChanged",reused);reused[0]=99;
            return new Session(events);
        },lane);
        try {
            bridge.start();bridge.start();assertEquals(1,lane.tasks.size());assertFalse(bridge.isConnected());
            RuntimeEnvironment.getApplication().sendBroadcast(new Intent(DimMenuVendorBridge.ACTION_SCROLL_DOWN));idle();
            assertEquals("Steering remains usable while vendor registration waits",1,listener.next);
            lane.next();assertTrue(bridge.isConnected());assertEquals(4,bridge.currentTab());
        } finally {bridge.stop();lane.next();}
    }
    @Test public void failedReadReconnectsAndOldCallbackCannotOverwriteNewSubscription(){
        Lane lane=new Lane();Listener listener=new Listener();List<Session> sessions=new ArrayList<>();
        DimMenuVendorBridge bridge=new DimMenuVendorBridge(RuntimeEnvironment.getApplication(),listener,events->{
            Session session=new Session(events);sessions.add(session);return session;
        },lane);
        bridge.start();lane.next();Session first=sessions.get(0);
        first.events.state("onTabChanged",new Object[]{2});idle();assertEquals(2,bridge.currentTab());
        first.failed=true;after(15000);assertTrue(bridge.isConnected());lane.next();
        assertFalse(bridge.isConnected());assertEquals(-1,bridge.currentTab());lane.next();assertEquals(1,first.closes);
        after(1999);assertTrue(lane.tasks.isEmpty());after(1);lane.next();
        assertTrue(bridge.isConnected());assertEquals(2,sessions.size());
        sessions.get(1).events.state("onTabChanged",new Object[]{3});idle();int count=listener.states;
        first.events.state("onTabChanged",new Object[]{7});idle();
        assertEquals(3,bridge.currentTab());assertEquals(count,listener.states);
        bridge.stop();lane.next();after(60000);assertTrue(lane.tasks.isEmpty());
    }
    @Test public void stoppedInFlightRegistrationIsUnregisteredAndCannotReanimateOwner(){
        Lane lane=new Lane();Listener listener=new Listener();List<Session> sessions=new ArrayList<>();
        DimMenuVendorBridge bridge=new DimMenuVendorBridge(RuntimeEnvironment.getApplication(),listener,events->{
            Session session=new Session(events);sessions.add(session);return session;
        },lane);
        bridge.start();bridge.stop();lane.next();assertFalse(bridge.isConnected());lane.next();
        assertEquals(1,sessions.get(0).closes);assertEquals(0,listener.states);
        sessions.get(0).events.state("onTabChanged",new Object[]{8});idle();assertEquals(-1,bridge.currentTab());
        bridge.start();lane.next();assertTrue(bridge.isConnected());
        bridge.stop();lane.next();assertEquals(1,sessions.get(1).closes);
    }
    @Test public void presentationFeedbackNormalizesIgnOffAndRespectsPriorities(){
        Lane lane=new Lane();Listener listener=new Listener();List<Session> sessions=new ArrayList<>();
        DimMenuVendorBridge bridge=new DimMenuVendorBridge(RuntimeEnvironment.getApplication(),listener,
                events->{Session s=new Session(events);sessions.add(s);return s;},lane);
        assertFalse(bridge.permitsCurrentPresentation());
        bridge.start();lane.next();
        assertNull(bridge.observedEngine());assertFalse(bridge.menuObserved());
        Session source=sessions.get(0);
        source.events.state("onTabChanged",new Object[]{5});idle();
        assertTrue(bridge.menuObserved());assertNull(bridge.observedEngine());
        assertFalse(bridge.navigationIdleConfirmed());
        source.events.state("onEngineStatusChanged",new Object[]{false});idle();
        assertEquals(Boolean.TRUE,bridge.observedEngine());
        assertTrue(bridge.permitsCurrentPresentation());
        source.events.state("onTabChanged",new Object[]{4});idle();
        assertFalse(bridge.permitsCurrentPresentation());
        source.events.state("onTabChanged",new Object[]{2});
        source.events.state("onControlCenterStateChanged",new Object[]{1});idle();
        assertFalse(bridge.permitsCurrentPresentation());
        source.events.state("onControlCenterStateChanged",new Object[]{0});idle();
        assertTrue(bridge.permitsCurrentPresentation());
        source.events.state("onEngineStatusChanged",new Object[]{true});idle();
        assertEquals(Boolean.FALSE,bridge.observedEngine());assertFalse(bridge.isEngineOn());
        assertFalse(bridge.menuObserved());assertFalse(bridge.navigationIdleConfirmed());
        assertFalse(bridge.permitsCurrentPresentation());
        source.events.state("onEngineStatusChanged",new Object[]{null});idle();
        assertFalse(bridge.permitsCurrentPresentation());
        source.events.state("onEngineStatusChanged",new Object[]{false});idle();
        assertEquals(Boolean.TRUE,bridge.observedEngine());assertTrue(bridge.isEngineOn());
        assertFalse("Old tab and center cannot authorize a new cycle",bridge.navigationIdleConfirmed());
        bridge.stop();lane.next();assertNull(bridge.observedEngine());
        assertFalse(bridge.permitsCurrentPresentation());
    }

    @Test public void navigationRecoveryRequiresBothObservedIdleStatesAndLiveSubscription(){
        Lane lane=new Lane();Listener listener=new Listener();List<Session> sessions=new ArrayList<>();
        DimMenuVendorBridge bridge=new DimMenuVendorBridge(RuntimeEnvironment.getApplication(),listener,events->{Session s=new Session(events);sessions.add(s);return s;},lane);
        bridge.start();lane.next();assertFalse(bridge.navigationIdleConfirmed());
        Session s=sessions.get(0);s.events.state("onTabChanged",new Object[]{DimMenuPanelConfig.STOCK_NAVIGATION_TAB});idle();assertFalse(bridge.navigationIdleConfirmed());
        s.events.state("onControlCenterStateChanged",new Object[]{0});idle();assertTrue(bridge.navigationIdleConfirmed());
        s.events.state("onControlCenterStateChanged",new Object[]{1});idle();assertFalse(bridge.navigationIdleConfirmed());
        s.events.state("onControlCenterStateChanged",new Object[]{0});s.events.state("onTabChanged",new Object[]{99});idle();assertFalse(bridge.navigationIdleConfirmed());
        s.events.state("onTabChanged",new Object[]{DimMenuPanelConfig.STOCK_NAVIGATION_TAB});s.events.state("onEngineStatusChanged",new Object[]{true});idle();assertFalse(bridge.navigationIdleConfirmed());
        bridge.stop();assertFalse(bridge.navigationIdleConfirmed());lane.next();
    }
    @Test public void navigationIsOptInAndInitialGrantAndWithdrawalKeepTheirOrder(){
        Lane lane=new Lane();Listener listener=new Listener();
        DimMenuVendorBridge bridge=new DimMenuVendorBridge(RuntimeEnvironment.getApplication(),listener,events->{
            Object[] reused={35};events.state("onDoInteractionAction",reused);
            reused[0]=33;events.state("onDoInteractionAction",reused);
            events.state("onChangeNaviMode",new Object[]{1});
            return new Session(events);
        },lane);
        bridge.start();lane.next();assertTrue(listener.navigation.isEmpty());
        bridge.stop();lane.next();
        bridge.watchNavigation();bridge.start();lane.next();
        assertEquals(Arrays.asList("action=35","action=33","mode=1"),listener.navigation);
        assertFalse(bridge.menuObserved());
        bridge.stop();lane.next();
    }
    @Test public void navigationUsesIngressTimeAndRejectsReplacedOrStoppedCallbacks(){
        Lane lane=new Lane();Listener listener=new Listener();List<Session> sessions=new ArrayList<>();
        DimMenuVendorBridge bridge=new DimMenuVendorBridge(RuntimeEnvironment.getApplication(),listener,
                events->{Session s=new Session(events);sessions.add(s);return s;},lane);
        bridge.watchNavigation();bridge.start();lane.next();
        Session old=sessions.get(0);
        long receivedAt=SystemClock.uptimeMillis();
        old.events.state("onDoInteractionAction",new Object[]{35});
        SystemClock.sleep(25);idle();
        assertEquals(receivedAt,listener.receivedAt);
        bridge.navigationModeLost();lane.next();lane.next();
        old.events.state("onDoInteractionAction",new Object[]{33});
        old.events.state("onChangeNaviMode",new Object[]{1});
        Session current=sessions.get(1);
        current.events.state("onDoInteractionAction",new Object[]{34});
        current.events.state("onDoInteractionAction",new Object[]{36});
        current.events.state("onChangeNaviMode",new Object[]{3});idle();
        bridge.stop();lane.next();
        current.events.state("onDoInteractionAction",new Object[]{35});idle();
        assertEquals(Arrays.asList("action=35","action=36","mode=3"),listener.navigation);
    }
    @Test public void navigationModeLossReplacesSubscriptionAndRejectsOldIdleEvidence(){
        Lane lane=new Lane();Listener listener=new Listener();List<Session> sessions=new ArrayList<>();
        DimMenuVendorBridge bridge=new DimMenuVendorBridge(RuntimeEnvironment.getApplication(),listener,events->{Session s=new Session(events);sessions.add(s);return s;},lane);
        bridge.start();lane.next();Session old=sessions.get(0);
        old.events.state("onTabChanged",new Object[]{2});
        old.events.state("onControlCenterStateChanged",new Object[]{0});idle();
        assertTrue(bridge.navigationIdleConfirmed());
        bridge.navigationModeLost();assertFalse(bridge.navigationIdleConfirmed());
        assertTrue(bridge.navigationEvidence().contains("center_observed=false"));
        lane.next();assertEquals(1,old.closes);lane.next();
        old.events.state("onTabChanged",new Object[]{2});
        old.events.state("onControlCenterStateChanged",new Object[]{0});idle();
        assertFalse(bridge.navigationIdleConfirmed());
        Session fresh=sessions.get(1);
        fresh.events.state("onTabChanged",new Object[]{5});idle();
        assertFalse("Menu closed is not proof of navigation/control-center state",bridge.navigationIdleConfirmed());
        fresh.events.state("onTabChanged",new Object[]{2});idle();
        assertFalse(bridge.navigationIdleConfirmed());
        fresh.events.state("onControlCenterStateChanged",new Object[]{0});idle();
        assertTrue(bridge.navigationIdleConfirmed());
        bridge.stop();lane.next();bridge.navigationModeLost();assertTrue(lane.tasks.isEmpty());
    }
    public interface VendorCallback {void onTabChanged(int tab);}
    public static final class VendorMenu {
        final Set<VendorCallback> callbacks=new HashSet<>();boolean failRead;
        int mode=3, announcements;
        public void registerDimMenuInteractionCallback(VendorCallback callback){callbacks.add(callback);}
        public void unregisterDimMenuInteractionCallback(VendorCallback callback){callbacks.remove(callback);}
        public int getNaviMode(){if(failRead)throw new IllegalStateException("Binder unavailable");return mode;}
        public void notifyIHUReady(){announcements++;}
    }
    @Test public void refreshKeepsOriginalSubscriptionAndRequiresLiveModeOneAndCurrentTicket() {
        Lane lane=new Lane();VendorMenu menu=new VendorMenu();
        DimMenuVendorBridge bridge=new DimMenuVendorBridge(RuntimeEnvironment.getApplication(),new Listener(),
                events->DimMenuVendorBridge.ReflectionConnection.open(menu,VendorCallback.class,events),lane);
        bridge.watchNavigation();bridge.start();lane.next();
        VendorCallback original=menu.callbacks.iterator().next();
        assertEquals(1,menu.announcements);
        assertTrue(bridge.requestNavigationEvidence(()->true));lane.next();
        assertEquals("mode 3",1,menu.announcements);
        menu.mode=1;
        assertTrue(bridge.requestNavigationEvidence(()->false));lane.next();
        assertEquals(1,menu.announcements);
        assertTrue(bridge.requestNavigationEvidence(()->true));lane.next();
        assertEquals(2,menu.announcements);
        assertSame(original,menu.callbacks.iterator().next());
        assertFalse(bridge.navigationIdleConfirmed());
        original.onTabChanged(4);idle();
        assertFalse(bridge.requestNavigationEvidence(()->true));
        original.onTabChanged(5);idle();
        assertTrue(bridge.requestNavigationEvidence(()->true));
        bridge.stop();lane.next();lane.next();
        assertEquals(2,menu.announcements);
        assertTrue(menu.callbacks.isEmpty());
    }
    @Test public void missingOptionalNavigationOwnerDoesNotDisableMenu() throws Exception {
        VendorMenu menu=new VendorMenu();List<String> events=new ArrayList<>();
        DimMenuVendorBridge.Connection connection=DimMenuVendorBridge.ReflectionConnection.open(
                menu,VendorCallback.class,(name,args)->events.add(name),true);
        connection.check();
        menu.callbacks.iterator().next().onTabChanged(2);
        assertEquals(Collections.singletonList("onTabChanged"),events);
        connection.close();assertTrue(menu.callbacks.isEmpty());
    }
    @Test public void realReflectionProxyWorksInVendorHashRegistryAndPartialFailureCleansItUp()throws Exception{
        VendorMenu menu=new VendorMenu();List<String> events=new ArrayList<>();
        DimMenuVendorBridge.Connection connection=DimMenuVendorBridge.ReflectionConnection.open(menu,VendorCallback.class,
                (name,args)->events.add(name+":"+args[0]));
        VendorCallback callback=menu.callbacks.iterator().next();
        assertTrue(callback.equals(callback));assertFalse(callback.equals(new Object()));
        assertNotNull(callback.toString());assertTrue(events.isEmpty());
        callback.onTabChanged(6);assertEquals(Collections.singletonList("onTabChanged:6"),events);
        connection.close();connection.close();assertTrue(menu.callbacks.isEmpty());
        menu.failRead=true;
        assertThrows(Exception.class,()->DimMenuVendorBridge.ReflectionConnection.open(menu,VendorCallback.class,(name,args)->{}));
        assertTrue("A registration that fails validation must not remain registered",menu.callbacks.isEmpty());
    }
}
