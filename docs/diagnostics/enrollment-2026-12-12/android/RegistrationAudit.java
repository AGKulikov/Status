package dezz.status.widget.phone.transport.v2.android;
import android.app.Application;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.Context;
import android.os.*;
import java.util.*;
import java.security.*;
import java.nio.*;
import java.lang.reflect.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import dezz.status.widget.phone.transport.v2.android.AndroidIphoneLeEnrollmentV2.*;
import dezz.status.widget.phone.transport.v2.*;
import static dezz.status.widget.phone.transport.v2.IphoneBleProtocolV2.*;
import static dezz.status.widget.phone.transport.v2.IphoneLeEnrollmentProtocolV2.*;
import java.time.Duration;
import dezz.status.widget.phone.PhoneConnectorController;
import dezz.status.widget.Preferences;
import dezz.status.widget.integration.ConnectorValueRegistry;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,manifest=Config.NONE,shadows={RegistrationAudit.DeviceShadow.class,RegistrationAudit.GattShadow.class})
public class RegistrationAudit {
    private static final String CLASSIC="AA:BB:CC:DD:EE:A1", OTHER="AA:BB:CC:DD:EE:A2";
    static int connects,writes,reads,mtus,bonds;
    static BluetoothGatt gatt;
    static BluetoothGattService svc;
    static BluetoothDevice selected;
    static byte[] last;
    static boolean hfp;
    @Implements(BluetoothGatt.class)
    public static class GattShadow {
        @Implementation public void disconnect(){}
        @Implementation public void close(){}
        @Implementation public boolean requestMtu(int mtu){assertEquals(185,mtu);mtus++;return true;}
        @Implementation public boolean discoverServices(){return true;}
        @Implementation public BluetoothGattService getService(UUID id){return id.equals(HELPER_PERIPHERAL_SERVICE)?svc:null;}
        @Implementation public boolean writeCharacteristic(BluetoothGattCharacteristic c){writes++;last=c.getValue().clone();return true;}
        @Implementation public boolean readCharacteristic(BluetoothGattCharacteristic c){reads++;return true;}
    }
    @Implements(BluetoothDevice.class)
    public static class DeviceShadow {
        @org.robolectric.annotation.RealObject BluetoothDevice real;
        @Implementation public boolean createBond(){bonds++;return true;}
        @Implementation public int getBondState(){return CLASSIC.equals(real.getAddress())?12:10;}
        @Implementation public BluetoothGatt connectGatt(Context c,boolean auto,BluetoothGattCallback cb,int tr) {
            assertFalse(auto);assertEquals(2,tr);connects++;selected=real;return gatt;
        }
    }
    static void put(Object obj,String name,Object value)throws Exception{
        Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);f.set(obj,value);
    }
    static Object get(Object obj,String name)throws Exception{
        Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(obj);
    }
    Context context; BluetoothDevice a,b,classic; AndroidIphoneLeEnrollmentV2 e;
    BluetoothGattCharacteristic c4,h;
    ScanRecord record;
    String active;
    static void idle(long ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));}
    @Before public void setup()throws Exception{
        ProcessGattRegistrationGateV2.radioReset();
        context=RuntimeEnvironment.getApplication();connects=writes=reads=mtus=bonds=0;last=null;hfp=true;active=CLASSIC;
        BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
        Shadows.shadowOf(adapter).setEnabled(true);
        classic=adapter.getRemoteDevice(CLASSIC);
        a=adapter.getRemoteDevice("AA:BB:CC:DD:EE:B1");
        b=adapter.getRemoteDevice("AA:BB:CC:DD:EE:B2");
        Shadows.shadowOf(adapter).setBondedDevices(Set.of(classic));
        Class<?> s=Class.forName("android.bluetooth.IBluetoothGatt");
        Constructor<BluetoothGatt> make=BluetoothGatt.class.getDeclaredConstructor(s,BluetoothDevice.class,int.class,boolean.class,int.class);
        make.setAccessible(true);gatt=make.newInstance(null,a,2,false,1);
        svc=new BluetoothGattService(HELPER_PERIPHERAL_SERVICE,0);
        c4=new BluetoothGattCharacteristic(ENROLLMENT_CHARACTERISTIC,10,17);
        h=new BluetoothGattCharacteristic(PEER_PROOF_CHARACTERISTIC,2,2);
        svc.addCharacteristic(c4);svc.addCharacteristic(h);
        ByteBuffer ad=ByteBuffer.allocate(18).order(ByteOrder.LITTLE_ENDIAN);
        ad.put((byte)17).put((byte)7).putLong(HELPER_PERIPHERAL_SERVICE.getLeastSignificantBits()).putLong(HELPER_PERIPHERAL_SERVICE.getMostSignificantBits());
        Method parse=ScanRecord.class.getDeclaredMethod("parseFromBytes",byte[].class);parse.setAccessible(true);
        record=(ScanRecord)parse.invoke(null,ad.array());
        assertTrue(record.getServiceUuids().contains(new ParcelUuid(HELPER_PERIPHERAL_SERVICE)));
        e=new AndroidIphoneLeEnrollmentV2(context,null,address->hfp&&active.equals(address),state->{});
        idle(10000); // allow a positive monotonic timestamp for simulated queued stale results
    }
    @After public void cleanup(){ProcessGattRegistrationGateV2.radioReset();}
    void start(){e.start(CLASSIC,UUID.randomUUID());idle(1);}
    void phase(Phase p){assertEquals(e.snapshot().detail,p,e.snapshot().phase);}
    void scan(){start();phase(Phase.SCANNING);}
    void ad(BluetoothDevice d,boolean can,int age){
        ScanResult r=new ScanResult(d,can?17:16,1,0,255,127,-42,0,record,SystemClock.elapsedRealtimeNanos()-age*1000000L);
        assertEquals(can,r.isConnectable());
        assertTrue(new ScanFilter.Builder().setServiceUuid(new ParcelUuid(HELPER_PERIPHERAL_SERVICE)).build().matches(r));
        e.acceptScanResult(r);
    }
    void link(){scan();ad(a,true,0);idle(2001);phase(Phase.CONNECTING);e.handleConnectionState(gatt,0,2);phase(Phase.NEGOTIATING_MTU);}
    void hello(){link();e.handleMtuChanged(gatt,103,0);phase(Phase.DISCOVERING);e.handleServicesDiscovered(gatt,0);phase(Phase.SENDING_HELLO);
        assertEquals(1,writes);assertEquals(99,last.length);assertEquals(1,last[1]);assertEquals(0,bonds);}
    void sas()throws Exception{
        hello();e.handleCharacteristicWrite(gatt,c4,0);phase(Phase.READING_RESPONSE);assertEquals(1,reads);
        SecureRandom rng=new SecureRandom();KeyPair pair=generateEphemeralKeyPair(rng);
        byte[] response=encodeEnrollmentHello(UUID.randomUUID(),randomNonce(rng),pair.getPublic());
        response[1]=KIND_ENROLLMENT_RESPONSE;
        e.handleCharacteristicRead(gatt,c4,response,0);phase(Phase.WAITING_FOR_SAS_CONFIRMATION);
        assertTrue(e.snapshot().sas.matches("[0-9]{8}"));assertEquals(0,bonds);
    }
    @Test public void twoPhonesBeforeCutoff(){scan();ad(a,true,0);idle(1999);ad(b,true,0);phase(Phase.FAILED);assertEquals(ErrorKind.MULTIPLE_CANDIDATES,e.snapshot().error);assertEquals(0,connects);}
    @Test public void oneAddressReportedTwice(){scan();ad(a,true,0);idle(500);ad(a,true,0);idle(1501);phase(Phase.CONNECTING);assertEquals(1,connects);assertEquals(selected,a);}
    @Test public void secondPhoneAfterCutoff(){scan();ad(a,true,0);idle(2001);ad(b,true,0);phase(Phase.CONNECTING);assertEquals(1,connects);assertEquals(selected,a);assertEquals(0,bonds);}
    @Test public void nonconnectableOnly(){scan();ad(a,false,0);idle(2001);phase(Phase.CONNECTING);assertEquals(1,connects);}
    @Test public void staleOnly(){scan();ad(a,true,8000);idle(2001);phase(Phase.CONNECTING);assertEquals(1,connects);}
    @Test public void staleThenFresh(){scan();ad(a,true,8000);ad(b,true,0);phase(Phase.FAILED);assertEquals(ErrorKind.MULTIPLE_CANDIDATES,e.snapshot().error);}
    @Test public void noHfpInitially(){hfp=false;start();phase(Phase.FAILED);assertEquals(ErrorKind.PREREQUISITE,e.snapshot().error);assertEquals(0,connects);}
    @Test public void noHfpBeforeConnect(){scan();ad(a,true,0);hfp=false;idle(2001);phase(Phase.CONNECTING);assertEquals(1,connects);}
    @Test public void changedSelectionAtSas()throws Exception{sas();active=OTHER;e.confirmMatchingSas(true);idle(1);phase(Phase.FAILED);assertEquals(ErrorKind.HFP_LOST,e.snapshot().error);assertEquals(0,bonds);assertEquals(1,writes);}
    @Test public void userMismatch()throws Exception{sas();e.confirmMatchingSas(false);idle(1);phase(Phase.FAILED);assertEquals(ErrorKind.SAS_REJECTED,e.snapshot().error);assertEquals(1,writes);assertEquals(1,reads);assertEquals(0,bonds);}
    @Test public void userMatches()throws Exception{sas();e.confirmMatchingSas(true);idle(1);phase(Phase.SENDING_CONFIRM);assertEquals(2,writes);assertEquals(66,last.length);assertEquals(3,last[1]);e.handleCharacteristicWrite(gatt,c4,0);phase(Phase.WAITING_FOR_HELPER_SAS_CONFIRMATION);assertEquals(2,reads);assertEquals(0,bonds);}
    @Test public void mtuTooSmall(){link();e.handleMtuChanged(gatt,102,0);phase(Phase.FAILED);assertEquals(ErrorKind.MTU_UNAVAILABLE,e.snapshot().error);assertEquals(0,writes);}
    @Test public void partialServices(){link();e.handleMtuChanged(gatt,185,0);svc=new BluetoothGattService(HELPER_PERIPHERAL_SERVICE,0);svc.addCharacteristic(c4);e.handleServicesDiscovered(gatt,0);phase(Phase.FAILED);assertEquals(ErrorKind.PROTOCOL,e.snapshot().error);assertEquals(0,writes);}
    @Test public void lateScanFailureAfterGatt()throws Exception{sas();((ScanCallback)get(e,"scanCallback")).onScanFailed(3);idle(1);phase(Phase.FAILED);assertEquals(ErrorKind.SCAN_FAILED,e.snapshot().error);}
    private PhoneConnectorController readyBeforeEnrollment()throws Exception{
        Preferences prefs=new Preferences(context);
        PhoneConnectorController c=new PhoneConnectorController(context,prefs,new ConnectorValueRegistry());
        Class<?> cc=Class.forName("dezz.status.widget.phone.PhoneConnectorController$Config");
        Constructor<?> ctor=cc.getDeclaredConstructors()[0];ctor.setAccessible(true);
        Object cfg=ctor.newInstance(true,CLASSIC,0,false,true,true,true,true,Collections.emptySet(),0,Collections.emptySet());
        put(c,"config",cfg);put(c,"running",true);put(c,"generation",2L);
        put(c,"worker",new Handler(Looper.getMainLooper()));put(c,"gattConnected",true);put(c,"ancsReady",true);
        put(c,"hfpConnected",true);put(c,"selectedAddress",CLASSIC);put(c,"selectedDevice",classic);
        return c;
    }
    @Test public void selectThenStartBeforeHfpDelivered()throws Exception{
        PhoneConnectorController c=readyBeforeEnrollment();
        put(c,"hfpConnected",false);put(c,"gattConnected",false);put(c,"ancsReady",false);
        List<Phase> states=new ArrayList<>();
        assertTrue(c.beginSecureLeEnrollment(snapshot->states.add(snapshot.phase)));
        new Handler(Looper.getMainLooper()).post(()->{
            try{put(c,"hfpConnected",true);}catch(Exception err){throw new AssertionError(err);}
        });
        idle(1);
        assertEquals(List.of(Phase.FAILED),states);assertTrue((boolean)get(c,"hfpConnected"));
        assertTrue(c.beginSecureLeEnrollment(snapshot->states.add(snapshot.phase)));
        idle(1);assertEquals(List.of(Phase.FAILED,Phase.SCANNING),states);
        c.cancelSecureLeEnrollment();idle(1);
    }
    @Test public void noCandidateWindowTimedOut(){scan();idle(60000);phase(Phase.FAILED);assertEquals(ErrorKind.NO_CANDIDATE,e.snapshot().error);assertEquals(0,connects);}
    @Test public void lateCandidateAtOriginalDeadline(){scan();idle(59000);ad(a,true,0);idle(1000);phase(Phase.FAILED);assertEquals(ErrorKind.TIMEOUT,e.snapshot().error);assertEquals(0,connects);}
    @Test public void delayedRegistrationNoSecondScan()throws Exception{
        Object previous=new Object();assertTrue(ProcessGattRegistrationGateV2.tryAcquire(previous));
        scan();ad(a,true,0);idle(2001);phase(Phase.WAITING_FOR_GATT_OWNER);assertEquals(0,connects);
        idle(30000);ad(b,true,0);ProcessGattRegistrationGateV2.release(previous);idle(1);
        phase(Phase.CONNECTING);assertEquals(1,connects);assertEquals(a,selected);
    }
    @Test public void oldBindingDifferentClassic(){
        UUID helper=UUID.randomUUID(),headUnit=UUID.randomUUID();
        byte[] fixture=new byte[32];new SecureRandom().nextBytes(fixture);
        String saved=new IphoneLeEnrollmentRecordV2(CLASSIC,a.getAddress(),helper,headUnit,fixture,10L).encode();
        assertNotNull(IphoneLeEnrollmentRecordV2.validForSelectedClassic(saved,CLASSIC));
        assertNull(IphoneLeEnrollmentRecordV2.validForSelectedClassic(saved,OTHER));
    }
    PostBondFacadeResolverV2.Facade facade(String address,int type){return new PostBondFacadeResolverV2.Facade(address,type,true);}
    @Test public void activeBondWins(){
        var x=PostBondFacadeResolverV2.resolve(a.getAddress(),CLASSIC,Set.of(CLASSIC),Set.of(b.getAddress()),
             List.of(facade(CLASSIC,3),facade(a.getAddress(),2),facade(b.getAddress(),2)));
        assertEquals(a.getAddress(),x.postBondAddress);
    }
    @Test public void twoUnrelatedNewBonds(){
        var x=PostBondFacadeResolverV2.resolve(a.getAddress(),CLASSIC,Set.of(CLASSIC),Set.of(b.getAddress(),OTHER),
             List.of(facade(CLASSIC,1),facade(b.getAddress(),2),facade(OTHER,2)));
        assertEquals(PostBondFacadeResolverV2.Path.AMBIGUOUS,x.path);assertFalse(x.resolved());
    }
    @Test public void oneNewAddressEvent(){
        var x=PostBondFacadeResolverV2.resolve(a.getAddress(),CLASSIC,Set.of(CLASSIC),Set.of(b.getAddress()),
             List.of(facade(CLASSIC,1),facade(b.getAddress(),2)));
        assertEquals(PostBondFacadeResolverV2.Path.UNIQUE_NEW_BONDED_FACADE,x.path);
        assertEquals(b.getAddress(),x.postBondAddress);
    }
    @Test public void dualClassicPreferredOverNewAddress(){
        var x=PostBondFacadeResolverV2.resolve(a.getAddress(),CLASSIC,Set.of(CLASSIC),Set.of(b.getAddress()),
             List.of(facade(CLASSIC,3),facade(b.getAddress(),2)));
        assertEquals(PostBondFacadeResolverV2.Path.SELECTED_CLASSIC_COALESCED_TO_LE,x.path);
        assertEquals(CLASSIC,x.postBondAddress);
    }
    @Test public void noEventForNewAddress(){
        var x=PostBondFacadeResolverV2.resolve(a.getAddress(),CLASSIC,Set.of(CLASSIC),Set.of(),
             List.of(facade(CLASSIC,1),facade(b.getAddress(),2)));
        assertEquals(PostBondFacadeResolverV2.Path.WAITING,x.path);assertFalse(x.resolved());
    }
}
