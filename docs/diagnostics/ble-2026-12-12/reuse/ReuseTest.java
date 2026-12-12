package dezz.status.widget.phone;

import android.app.Application;
import android.content.Context;
import dezz.status.widget.Preferences;
import dezz.status.widget.integration.ConnectorValueRegistry;
import dezz.status.widget.phone.transport.v2.*;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,manifest=Config.NONE)
public class ReuseTest {
    static final String PEER="02:00:00:00:00:01";
    static final String H="11111111-1111-1111-1111-111111111111";
    static final BleRouteEpoch OLD=new BleRouteEpoch(31,1), NEXT=new BleRouteEpoch(32,1);
    static final GattResultV2 OK=GattResultV2.SUCCESS;
    static Field field(Object t,String name)throws Exception {
        Field f=t.getClass().getDeclaredField(name);f.setAccessible(true);return f;
    }
    static AndroidCentralRoute.State begin(BleRouteEpoch epoch){
        IphoneTransportStartRequest req=new IphoneTransportStartRequest(epoch,PEER,H,true,0,
                IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY);
        AndroidCentralRoute.State s=AndroidCentralRoute.start(req).state;
        BleRouteTransition<AndroidCentralRoute.State> step=
                AndroidCentralRoute.startupQuietElapsed(s,s.expected,true);
        assertEquals(AndroidCentralRoute.Phase.CONNECTING,step.state.phase);
        assertTrue(step.effects.stream().anyMatch(e->e.type==BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        return step.state;
    }
    static AndroidCentralRoute.State beforeAncs(BleRouteEpoch epoch){
        AndroidCentralRoute.State s=begin(epoch);
        s=AndroidCentralRoute.connected(s,s.expected,true).state;
        s=AndroidCentralRoute.servicesDiscovered(s,s.expected,new IphoneGattInventoryV2(
                true,true,true,true,true,true,true,true,true,false)).state;
        s=AndroidCentralRoute.peerProof(s,s.expected,new IphoneBlePeerProof(IphoneBleProtocolV2.VERSION,
                IphoneBleMode.ANDROID_CENTRAL,BlePeerRole.IPHONE_HELPER_PERIPHERAL,H,true,true,true),OK).state;
        s=AndroidCentralRoute.routeControlSubscribed(s,s.expected,OK).state;
        s=AndroidCentralRoute.telemetrySubscribed(s,s.expected,OK).state;
        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_NOTIFICATION_SOURCE,s.phase);
        return s;
    }
    @Test public void liveReadyIgnoresRepeatedPresence(){
        AndroidCentralRoute.State s=beforeAncs(OLD);
        s=AndroidCentralRoute.notificationSourceSubscribed(s,s.expected,OK).state;
        assertFalse(s.isReady());
        s=AndroidCentralRoute.dataSourceSubscribed(s,s.expected,OK).state;
        assertTrue(s.isReady());
        for(int i=0;i<10;i++){
            BleRouteTransition<AndroidCentralRoute.State> r=AndroidCentralRoute.selectedPhonePresent(s);
            assertSame(s,r.state);assertTrue(r.effects.isEmpty());
        }
    }
    @Test public void pendingOwnerIgnoresPromptBeforeDeadline(){
        AndroidCentralRoute.State s=begin(NEXT);
        assertTrue(AndroidCentralRoute.selectedPhonePresent(s,false).effects.isEmpty());
    }
    @Test public void newOwnerRejectsPreviousSubscriptionCallback(){
        AndroidCentralRoute.State old=beforeAncs(OLD);
        old=AndroidCentralRoute.notificationSourceSubscribed(old,old.expected,OK).state;
        AndroidCentralRoute.State next=beforeAncs(NEXT);
        next=AndroidCentralRoute.notificationSourceSubscribed(next,next.expected,OK).state;
        assertFalse(AndroidCentralRoute.dataSourceSubscribed(next,old.expected,OK).accepted);
        assertFalse(next.isReady());
        assertTrue(AndroidCentralRoute.dataSourceSubscribed(next,next.expected,OK).state.isReady());
    }
    @Test public void freshProcessHasNoDeliveryUntilItsOwnRouteIsReady(){
        AncsReadinessGateV2 old=new AncsReadinessGateV2();
        old.onRouteLifecycle(OLD,IphoneTransportLifecycle.READY);
        assertTrue(old.onCoordinatorActive(true,OLD));
        AncsReadinessGateV2 fresh=new AncsReadinessGateV2();
        assertFalse(fresh.isReady());
        assertFalse(fresh.onCoordinatorActive(true,NEXT));
        assertFalse(fresh.onRouteLifecycle(NEXT,IphoneTransportLifecycle.SUBSCRIBING));
        assertTrue(fresh.onRouteLifecycle(NEXT,IphoneTransportLifecycle.READY));
    }
    @Test public void unchangedConfigRetainsControllerGeneration()throws Exception{
        Context ctx=RuntimeEnvironment.getApplication();
        Preferences prefs=new Preferences(ctx);
        prefs.phoneDeviceAddress.set(PEER);prefs.phoneConnectorEnabled.set(true);
        PhoneConnectorController c=new PhoneConnectorController(ctx,prefs,new ConnectorValueRegistry());
        Class<?> config=field(c,"config").getType();
        Method from=config.getDeclaredMethod("from",Preferences.class);from.setAccessible(true);
        Object cfg=from.invoke(null,prefs);
        Method sig=config.getDeclaredMethod("signature");sig.setAccessible(true);
        field(c,"config").set(c,cfg);field(c,"signature").set(c,sig.invoke(cfg));
        field(c,"running").setBoolean(c,true);field(c,"ancsReady").setBoolean(c,true);
        field(c,"generation").setLong(c,8L);
        c.reconfigure();
        assertSame(cfg,field(c,"config").get(c));
        assertEquals(8L,field(c,"generation").getLong(c));
        assertTrue(field(c,"ancsReady").getBoolean(c));
    }
}
