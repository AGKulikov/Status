package dezz.status.widget.phone.transport.v2.android;

import android.app.Application;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.le.ScanResult;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import dezz.status.widget.phone.transport.v2.*;
import java.lang.reflect.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowBluetoothAdapter;
import org.robolectric.shadows.ShadowBluetoothDevice;
import static org.junit.Assert.*;

/** Address selection at Natro's API boundary. No radio, identifiers or saved keys from the car. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class, manifest=Config.NONE, shadows=AddressRouteTest.Device.class)
@SuppressWarnings({"deprecation","unchecked"})
public class AddressRouteTest {
    static final String A="02:00:00:00:00:01", B="02:00:00:00:00:02", C="02:00:00:00:00:03";
    static final boolean LEGACY = Boolean.getBoolean("lab.natro384");
    static final UUID H=new UUID(12,21);
    static final List<String> calls = new ArrayList<>();
    @Implements(BluetoothDevice.class)
    public static class Device extends ShadowBluetoothDevice {
        @RealObject BluetoothDevice peer;
        @Implementation protected BluetoothGatt connectGatt(Context c, boolean auto, BluetoothGattCallback cb, int transport) {
            assertFalse(auto);
            assertEquals(BluetoothDevice.TRANSPORT_LE, transport);
            calls.add(peer.getAddress());
            return Shadow.newInstanceOf(BluetoothGatt.class);
        }
    }
    AndroidCentralTransportV2 route;
    BluetoothAdapter adapter;
    BluetoothDevice selected, enrolled;
    AndroidCentralRoute.State s;
    static Field field(Object t,String name)throws Exception{
        Field f=t.getClass().getDeclaredField(name);f.setAccessible(true);return f;
    }
    void put(String name,Object v)throws Exception {field(route,name).set(route,v);}
    Object get(String name)throws Exception {return field(route,name).get(route);}
    Object call(String name,Class<?>[] sig,Object... args)throws Exception{
        Method m=route.getClass().getDeclaredMethod(name,sig);m.setAccessible(true);return m.invoke(route,args);
    }
    BluetoothDevice device(String addr,int type,int bond){
        BluetoothDevice d=adapter.getRemoteDevice(addr);
        ShadowBluetoothDevice sh=Shadow.extract(d);sh.setType(type);sh.setBondState(bond);return d;
    }
    @Before public void setup() throws Exception {
        ProcessGattRegistrationGateV2.radioReset();
        calls.clear();
        adapter=BluetoothAdapter.getDefaultAdapter();
        ShadowBluetoothAdapter ad=Shadow.extract(adapter);ad.setEnabled(true);
        selected=device(A,BluetoothDevice.DEVICE_TYPE_CLASSIC,BluetoothDevice.BOND_BONDED);
        enrolled=device(B,BluetoothDevice.DEVICE_TYPE_LE,BluetoothDevice.BOND_BONDED);
        ad.setBondedDevices(new HashSet<>(Arrays.asList(selected,enrolled)));
        route=new AndroidCentralTransportV2(RuntimeEnvironment.getApplication());
        put("main",new Handler(Looper.getMainLooper()));
        IphoneTransportStartRequest req=new IphoneTransportStartRequest(new BleRouteEpoch(1,1),
                A,H.toString(),true,0,IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY);
        s=AndroidCentralRoute.start(req).state;
        put("startRequest",req);
        record(B);
    }
    void record(String le) throws Exception {
        byte[] fixture=new byte[32];fixture[0]=1;
        put("enrollmentRecord",new IphoneLeEnrollmentRecordV2(A,le,H,new UUID(1,2),fixture,1));
    }
    @After public void cleanup(){ProcessGattRegistrationGateV2.radioReset();}
    void direct() throws Exception {
        s=AndroidCentralRoute.startupQuietElapsed(s,s.expected,true).state;
        put("state",s);
        call("connectSelectedBond",new Class<?>[]{BleRouteToken.class},s.expected);
    }
    void scan(BluetoothDevice peer,boolean connectable,boolean old)throws Exception{
        Method begin=AndroidCentralRoute.class.getDeclaredMethod("beginScan",AndroidCentralRoute.State.class);
        begin.setAccessible(true);
        s=((BleRouteTransition<AndroidCentralRoute.State>)begin.invoke(null,s)).state;
        assertEquals(AndroidCentralRoute.Phase.SCANNING,s.phase);
        put("state",s);
        Class<?> attemptType=field(route,"scanAttempt").getType();
        Constructor<?> ctor=attemptType.getDeclaredConstructors()[0];ctor.setAccessible(true);
        Object attempt=ctor.newInstance(route,s.expected,null);
        put("scanner",null);put("scanRunning",true);put("scanToken",s.expected);put("scanAttempt",attempt);
        Object fence=get("scanAttemptFence");
        Method install=fence.getClass().getDeclaredMethod("begin",Object.class);install.setAccessible(true);
        assertEquals(true,install.invoke(fence,attempt));
        long now=SystemClock.elapsedRealtimeNanos();
        if (old) {
            SystemClock.sleep(4000); // advance the simulated clock after the scan started
            assertTrue(SystemClock.elapsedRealtimeNanos()-now>3_000_000_000L);
        }
        ScanResult result=new ScanResult(peer,connectable?17:16,1,0,255,127,-60,0,null,now);
        assertEquals(connectable,result.isConnectable());
        call("handleScanResult",new Class<?>[]{attemptType,ScanResult.class},attempt,result);
    }
    @Test public void distinctLeUsesSavedLe()throws Exception{
        direct();assertEquals(List.of(B),calls);
    }
    @Test public void sameDualAccepted()throws Exception{
        record(A);((ShadowBluetoothDevice)Shadow.extract(selected)).setType(BluetoothDevice.DEVICE_TYPE_DUAL);
        direct();assertEquals(List.of(A),calls);
    }
    @Test public void savedClassicOnlyStillAttempts()throws Exception{
        record(A);assertEquals(BluetoothDevice.DEVICE_TYPE_CLASSIC,selected.getType());
        direct();assertEquals(List.of(A),calls);
    }
    @Test public void lostLeBondNoClassicFallback()throws Exception{
        ((ShadowBluetoothDevice)Shadow.extract(enrolled)).setBondState(BluetoothDevice.BOND_NONE);
        direct();assertTrue(calls.isEmpty());
    }
    @Test public void exactScanSameTarget()throws Exception{
        scan(enrolled,true,false);assertEquals(List.of(B),calls);
    }
    @Test public void newUnmappedAddressDoesNotReplaceSaved()throws Exception{
        scan(device(C,BluetoothDevice.DEVICE_TYPE_LE,BluetoothDevice.BOND_BONDED),true,false);
        assertTrue(calls.isEmpty());
    }
    @Test public void exactNonConnectablePolicy()throws Exception{
        scan(enrolled,false,false);assertEquals(LEGACY?List.of(B):List.of(),calls);
    }
    @Test public void staleReportPolicy()throws Exception{
        scan(enrolled,true,true);assertEquals(LEGACY?List.of(B):List.of(),calls);
    }
}
