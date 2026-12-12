/* SPDX-License-Identifier: GPL-3.0-or-later */
package lab;
import android.app.Application;
import android.os.*;
import java.util.*;
import java.lang.reflect.*;
import java.time.Duration;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import dezz.status.widget.phone.transport.v2.*;
import dezz.status.widget.phone.transport.v2.android.AndroidCentralTransportV2;

/** Tests one possible ordering behind a generic rejection. We do not know the actual
 * start time of local ID persistence in the 7 November capture. No radio or keychain. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,manifest=Config.NONE,shadows=IdentityTimingTest.Sink.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class IdentityTimingTest {
    static final List<AndroidCentralRoute.State> outcomes=new ArrayList<>();
    @Implements(value=AndroidCentralTransportV2.class,isInAndroidSdk=false)
    public static class Sink {
        // Capture the route decision; deliberately do not execute side effects.
        @Implementation public void apply(BleRouteTransition<AndroidCentralRoute.State> result){
            assertTrue(result.accepted);
            outcomes.add(result.state);
        }
    }
    static void set(Object t,String name,Object v)throws Exception{
        Field f=t.getClass().getDeclaredField(name);f.setAccessible(true);f.set(t,v);
    }
    private void runGate(int delay, boolean response, String expected) throws Exception {
        outcomes.clear();
        AndroidCentralTransportV2 t=new AndroidCentralTransportV2(RuntimeEnvironment.getApplication());
        Handler h=new Handler(Looper.getMainLooper());
        set(t,"main",h);
        boolean[] delivered={false};
        Object listener=Proxy.newProxyInstance(IphoneTransportSessionListenerV2.class.getClassLoader(),
                new Class[]{IphoneTransportSessionListenerV2.class},(p,m,a)->{
                    if(!m.getName().equals("offerHelperInstallationId"))throw new AssertionError(m.getName());
                    var ack=(IphoneTransportSessionListenerV2.HelperIdentityCompletion)a[1];
                    h.postDelayed(()->{ delivered[0]=true; ack.onAccepted(response); },delay);
                    return null;
                });
        set(t,"listener",listener);
        IphoneTransportStartRequest req=new IphoneTransportStartRequest(new BleRouteEpoch(1,1),
                "02:00:00:00:00:01","",true,0,IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY);
        AndroidCentralRoute.State s=AndroidCentralRoute.start(req).state;
        if(s.phase==AndroidCentralRoute.Phase.STARTUP_QUIET)s=AndroidCentralRoute.startupQuietElapsed(s,s.expected,true).state;
        if(s.phase.name().equals("WAIT_ENROLLED_PRESENCE"))s=AndroidCentralRoute.deadline(s,s.expected).state;
        s=AndroidCentralRoute.connected(s,s.expected,true).state;
        s=AndroidCentralRoute.servicesDiscovered(s,s.expected,
                new IphoneGattInventoryV2(true,true,true,true,true,true,true,true,true,false)).state;
        assertEquals("VERIFYING_PEER",s.phase.name());
        set(t,"state",s);set(t,"startRequest",req);
        IphoneBlePeerProof proof=new IphoneBlePeerProof(IphoneBleProtocolV2.VERSION,IphoneBleMode.ANDROID_CENTRAL,
                BlePeerRole.IPHONE_HELPER_PERIPHERAL,UUID.randomUUID().toString(),true,true,true);
        BleRouteTransition<AndroidCentralRoute.State> tr=AndroidCentralRoute.peerProof(s,s.expected,proof,GattResultV2.SUCCESS);
        assertEquals("SUBSCRIBING_ROUTE_CONTROL",tr.state.phase.name());
        Method gate=t.getClass().getDeclaredMethod("beginHelperIdentityCommit",BleRouteToken.class,
                IphoneBlePeerProof.class,BleRouteTransition.class);
        gate.setAccessible(true);gate.invoke(t,s.expected,proof,tr);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5300));
        assertTrue(delivered[0]);
        assertEquals(1,outcomes.size());
        assertEquals(expected,outcomes.get(0).phase.name());
        if(expected.equals("RETRY_DRAINING"))
            assertTrue(outcomes.get(0).detail.contains("peer identity/role/protocol proof rejected"));
    }
    @Test public void inTimeAcceptanceProceeds() throws Exception{runGate(4999,true,"SUBSCRIBING_ROUTE_CONTROL");}
    @Test public void lateAcceptanceLeavesGenericRejection() throws Exception{runGate(5189,true,"RETRY_DRAINING");}
    @Test public void explicitFailureHasSameGenericRejection() throws Exception{runGate(20,false,"RETRY_DRAINING");}
}
