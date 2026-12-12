package dezz.status.widget.phone.transport.v2.android;
import android.app.Application;
import android.bluetooth.*;
import android.content.Context;
import android.os.*;
import java.util.UUID;
import java.lang.reflect.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import dezz.status.widget.phone.PhoneConnectorController;
import dezz.status.widget.Preferences;
import dezz.status.widget.integration.ConnectorValueRegistry;
import dezz.status.widget.phone.transport.v2.android.AndroidIphoneLeEnrollmentV2.*;
import java.util.Collections;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,manifest=Config.NONE,shadows={EnrollmentAudit.DeviceShadow.class,EnrollmentAudit.GattShadow.class})
public class EnrollmentAudit {
    static boolean failClose;
    static int closeCount,bondCount;
    @Implements(BluetoothGatt.class)
    public static class GattShadow {
        @Implementation public void disconnect(){}
        @Implementation public void close(){closeCount++;if(failClose)throw new IllegalStateException("test harness");}
    }
    @Implements(BluetoothDevice.class)
    public static class DeviceShadow {
        @Implementation public boolean createBond(){bondCount++;return true;}
        @Implementation public int getBondState(){return 10;}
    }
    static void put(Object obj,String name,Object value)throws Exception{
        Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);f.set(obj,value);
    }
    static Object get(Object obj,String name)throws Exception{
        Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(obj);
    }
    static Object call(Object o,String name,Class<?>[] sig,Object... args)throws Exception{
        Method m=o.getClass().getDeclaredMethod(name,sig);m.setAccessible(true);return m.invoke(o,args);
    }
    Context context; BluetoothDevice dev; BluetoothGatt gatt; AndroidIphoneLeEnrollmentV2 e;
    @Before public void setup()throws Exception{
        ProcessGattRegistrationGateV2.radioReset();
        context=RuntimeEnvironment.getApplication();failClose=false;closeCount=0;bondCount=0;
        dev=BluetoothAdapter.getDefaultAdapter().getRemoteDevice("AA:BB:CC:DD:EE:FF");
        Class<?> s=Class.forName("android.bluetooth.IBluetoothGatt");
        Constructor<BluetoothGatt> make=BluetoothGatt.class.getDeclaredConstructor(s,BluetoothDevice.class,int.class,boolean.class,int.class);
        make.setAccessible(true);gatt=make.newInstance(null,dev,2,false,1);
        e=new AndroidIphoneLeEnrollmentV2(context,null,address->false,snapshot->{});
        assertTrue(ProcessGattRegistrationGateV2.tryAcquire(get(e,"processGateKey")));
        put(e,"processGateOwned",true);put(e,"gatt",gatt);put(e,"provisionalDevice",dev);
        put(e,"phase",Phase.CONNECTING);
    }
    @After public void cleanup(){ProcessGattRegistrationGateV2.radioReset();}
    @Test public void closeException()throws Exception{
        failClose=true;
        e.handleConnectionState(gatt,133,0);
        assertEquals(Phase.FAILED,e.snapshot().phase);
        assertEquals(1,closeCount);
        assertTrue(ProcessGattRegistrationGateV2.tryAcquire(new Object()));
        System.out.println("OBSERVED close threw, but another client acquired lease");
    }
    @Test public void timeoutNoCallback()throws Exception{
        e.fail(ErrorKind.TIMEOUT,"test");
        assertTrue(ProcessGattRegistrationGateV2.isHeld());
        assertFalse(ProcessGattRegistrationGateV2.tryAcquire(new Object()));
        assertEquals(0,closeCount);
        e.handleConnectionState(gatt,133,0);
        assertFalse(ProcessGattRegistrationGateV2.isHeld());
        assertEquals(1,closeCount);
        System.out.println("OBSERVED silent owner retains lease, late callback unsticks");
    }
    @Test public void lostHfpAfterEncryptedReadIssued()throws Exception{
        BluetoothGattCharacteristic h=new BluetoothGattCharacteristic(UUID.randomUUID(),2,1);
        put(e,"phase",Phase.READING_ENCRYPTED_H);put(e,"encryptedHRequested",true);
        put(e,"peerProofCharacteristic",h);put(e,"encryptedHReadInFlight",true);
        e.handleCharacteristicRead(gatt,h,null,5);
        assertEquals(1,bondCount);
        System.out.println("OBSERVED HFP false, SMP failure 5, still attempts createBond()");
    }
    private PhoneConnectorController readyBeforeEnrollment()throws Exception{
        Preferences prefs=new Preferences(context);
        PhoneConnectorController c=new PhoneConnectorController(context,prefs,new ConnectorValueRegistry());
        Class<?> cc=Class.forName("dezz.status.widget.phone.PhoneConnectorController$Config");
        Constructor<?> ctor=cc.getDeclaredConstructors()[0];ctor.setAccessible(true);
        Object cfg=ctor.newInstance(true,"AA:BB:CC:DD:EE:FF",0,false,true,true,true,true,Collections.emptySet(),0,Collections.emptySet());
        put(c,"config",cfg);put(c,"running",true);put(c,"generation",2L);
        put(c,"worker",new Handler(Looper.getMainLooper()));put(c,"gattConnected",true);put(c,"ancsReady",true);
        put(c,"hfpConnected",true);put(c,"selectedAddress","AA:BB:CC:DD:EE:FF");put(c,"selectedDevice",dev);
        return c;
    }
    @Test public void lateDisconnectedAudioReopensHfp()throws Exception{
        PhoneConnectorController c=readyBeforeEnrollment();
        put(c,"leEnrollmentActive",true);
        put(c,"enrollmentClassicAddress","AA:BB:CC:DD:EE:FF");
        for(String suffix:new String[]{"CONNECTION_STATE_CHANGED","AUDIO_STATE_CHANGED"}){
            android.content.Intent i=new android.content.Intent("android.bluetooth.headsetclient.profile.action."+suffix);
            i.putExtra(BluetoothDevice.EXTRA_DEVICE,dev);i.putExtra(BluetoothProfile.EXTRA_STATE,0);
            call(c,"handleBluetoothBroadcast",new Class<?>[]{long.class,android.content.Intent.class},2L,i);
            if(suffix.startsWith("CONNECTION")){
                assertFalse((boolean)get(c,"hfpConnected"));
                assertFalse((boolean)get(c,"enrollmentHfpActive"));
            }
        }
        assertTrue((boolean)get(c,"hfpConnected"));assertTrue((boolean)get(c,"enrollmentHfpActive"));
        assertFalse((boolean)get(c,"callAudioConnected"));
        System.out.println("OBSERVED HFP disconnect followed by AUDIO disconnected resets both HFP flags to true");
    }
    @Test public void missedRadioOffDuringEnrollment()throws Exception{
        PhoneConnectorController c=readyBeforeEnrollment();
        put(c,"leEnrollmentActive",true);put(c,"leEnrollmentV2",e);
        android.content.Intent i=new android.content.Intent(BluetoothAdapter.ACTION_STATE_CHANGED);
        i.putExtra(BluetoothAdapter.EXTRA_STATE,BluetoothAdapter.STATE_OFF);
        call(c,"handleBluetoothBroadcast",new Class<?>[]{long.class,android.content.Intent.class},2L,i);
        assertFalse((boolean)get(c,"hfpConnected"));
        e.fail(ErrorKind.TIMEOUT,"test");
        assertTrue(ProcessGattRegistrationGateV2.isHeld());
        assertFalse(ProcessGattRegistrationGateV2.tryAcquire(new Object()));
        System.out.println("OBSERVED injected STATE_OFF to controller with enrollment only, silent GATT lease still blocked after timeout");
    }
    @Test public void queuedEnrollmentCancel()throws Exception{
        PhoneConnectorController c=readyBeforeEnrollment();
        java.util.List<Phase> states=new java.util.ArrayList<>();
        assertTrue(c.beginSecureLeEnrollment(snapshot->states.add(snapshot.phase)));
        c.cancelSecureLeEnrollment();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(java.util.List.of(Phase.FAILED),states);
        System.out.println("OBSERVED start followed by cancel before allocation still ran enrollment to prerequisite failure");
    }
    @Test public void concurrentRequests()throws Exception{
        PhoneConnectorController c=readyBeforeEnrollment();
        java.util.List<Phase> states=new java.util.ArrayList<>();
        assertTrue(c.beginSecureLeEnrollment(snapshot->states.add(snapshot.phase)));
        assertTrue(c.beginSecureLeEnrollment(snapshot->states.add(snapshot.phase)));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(java.util.List.of(Phase.FAILED,Phase.FAILED),states);
        System.out.println("OBSERVED both requests before worker dispatch created independent sessions");
    }
    @Test public void staleReadyOnFailure()throws Exception{
        PhoneConnectorController c=readyBeforeEnrollment();
        java.util.List<Phase> states=new java.util.ArrayList<>();
        assertTrue(c.beginSecureLeEnrollment(snapshot->states.add(snapshot.phase)));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(java.util.List.of(Phase.FAILED),states);
        assertEquals("explicit_le_enrollment_failed",get(c,"ancsStatus"));
        assertTrue((boolean)get(c,"ancsReady"));assertTrue((boolean)get(c,"gattConnected"));assertNull(get(c,"ancsRuntimeV2"));
        System.out.println("OBSERVED enrollment failed, runtime absent, stale ancsReady and gattConnected true");
    }
}
