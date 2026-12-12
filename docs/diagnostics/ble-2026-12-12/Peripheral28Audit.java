package lab;

import android.app.Application;
import android.bluetooth.*;
import android.os.Build;
import java.lang.reflect.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowBluetoothAdapter;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.util.ReflectionHelpers.ClassParameter;
import dezz.status.widget.phone.transport.v2.*;
import dezz.status.widget.phone.transport.v2.android.*;
import static org.junit.Assert.*;

/** API 28 Java service callbacks with an injected inbound connection. No radio. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class, manifest=Config.NONE,
        shadows={Peripheral28Audit.RealGatt.class, Peripheral28Audit.RealServer.class,Peripheral28Audit.RealDevices.class})
public class Peripheral28Audit {
    @Implements(BluetoothGatt.class) public static class RealGatt {}
    @Implements(BluetoothGattServer.class) public static class RealServer {}
    @Implements(BluetoothAdapter.class)
    public static class RealDevices extends ShadowBluetoothAdapter {
        @RealObject BluetoothAdapter real;
        @Implementation @Override protected synchronized BluetoothDevice getRemoteDevice(String address){
            return Shadow.directlyOn(real,BluetoothAdapter.class,"getRemoteDevice",ClassParameter.from(String.class,address));
        }
    }
    static Object get(Object host,String name)throws Exception{
        Field f=host.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(host);
    }
    static void set(Object host,String name,Object value)throws Exception{
        Field f=host.getClass().getDeclaredField(name);f.setAccessible(true);f.set(host,value);
    }
    static final String addr="AA:BB:CC:DD:EE:FF";
    @Test public void actualAndroid9ConnectionAndDisconnection() throws Exception {
        assertEquals(28,Build.VERSION.SDK_INT);
        Class<?> svc = Class.forName("android.bluetooth.IBluetoothGatt");
        Class<?> listener=Class.forName("android.bluetooth.IBluetoothGattServerCallback");
        List<Integer> responses=new ArrayList<>();
        Object gateway=Proxy.newProxyInstance(svc.getClassLoader(),new Class<?>[]{svc},(obj,m,args)->{
            if(m.getName().equals("sendResponse"))responses.add((Integer)args[3]);
            return null;
        });
        Constructor<BluetoothGattServer> make=BluetoothGattServer.class.getDeclaredConstructor(svc,int.class);
        make.setAccessible(true);
        BluetoothGattServer server=make.newInstance(gateway,BluetoothDevice.TRANSPORT_LE);
        set(server,"mServerIf",11);
        AndroidPeripheralTransportV2 transport=new AndroidPeripheralTransportV2(
            RuntimeEnvironment.getApplication(),UUID.randomUUID(),
            (ReverseGattObserverV2) Proxy.newProxyInstance(ReverseGattObserverV2.class.getClassLoader(),new Class[]{ReverseGattObserverV2.class},(x,m,a)->null),
            (SelectedBondAttributionV2) Proxy.newProxyInstance(SelectedBondAttributionV2.class.getClassLoader(),new Class[]{SelectedBondAttributionV2.class},(x,m,a)->SelectedBondIdentityResolverV2.begin(addr,1,addr,true,"")));
        IphoneTransportStartRequest req=new IphoneTransportStartRequest(new BleRouteEpoch(1,1),addr,"",true,0,IphoneAcquisitionModeV2.SELECTED_BOND);
        AndroidPeripheralRoute.State st=AndroidPeripheralRoute.start(req).state;
        st=AndroidPeripheralRoute.serverOpened(st,st.expected,true).state;
        st=AndroidPeripheralRoute.serviceAdded(st,st.expected,true).state;
        st=AndroidPeripheralRoute.advertisingStarted(st,st.expected,true).state;
        assertEquals(AndroidPeripheralRoute.Phase.ADVERTISING,st.phase);
        set(transport,"state",st);
        set(transport,"startRequest",req);
        Class<?> attemptType=Class.forName(AndroidPeripheralTransportV2.class.getName()+"$ServerAttempt");
        Constructor<?> ctor=attemptType.getDeclaredConstructor(AndroidPeripheralTransportV2.class,BleRouteToken.class);
        ctor.setAccessible(true);
        Object attempt=ctor.newInstance(transport,st.serverOwner);
        set(transport,"server",server);set(transport,"serverAttempt",attempt);set(transport,"serverOwnerToken",st.serverOwner);
        set(attempt,"exactServer",server);set(attempt,"openReturned",true);
        ((ExactCallbackAttemptFenceV2)get(transport,"serverAttemptFence")).begin(attempt);
        BluetoothGattServerCallback app=(BluetoothGattServerCallback)get(attempt,"callback");
        List<BluetoothDevice> devices=new ArrayList<>();
        set(server,"mCallback",new BluetoothGattServerCallback(){
           @Override public void onConnectionStateChange(BluetoothDevice d,int s,int n){
               devices.add(d);app.onConnectionStateChange(d,s,n);
           }
           @Override public void onDescriptorWriteRequest(BluetoothDevice d,int id,BluetoothGattDescriptor item,boolean prepared,boolean response,int offset,byte[] value){
               devices.add(d);app.onDescriptorWriteRequest(d,id,item,prepared,response,offset,value);
           }
        });
        BluetoothGattService bs=new BluetoothGattService(UUID.randomUUID(),0);
        BluetoothGattCharacteristic control=new BluetoothGattCharacteristic(IphoneBleProtocolV2.CONTROL_CHARACTERISTIC,32,1);
        BluetoothGattDescriptor desc=new BluetoothGattDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"),17);
        control.addDescriptor(desc);bs.addCharacteristic(control);
        ((List)get(server,"mServices")).add(bs);
        Object bridge=get(server,"mBluetoothGattServerCallback");
        Method conn=listener.getMethod("onServerConnectionState",int.class,int.class,boolean.class,String.class);
        conn.invoke(bridge,0,11,true,addr);
        assertEquals(1,devices.size());
        assertSame(devices.get(0),get(transport,"inboundPhysicalFacade"));
        Method write=listener.getMethod("onDescriptorWriteRequest",String.class,int.class,int.class,int.class,boolean.class,boolean.class,int.class,byte[].class);
        write.invoke(bridge,addr,5,0,2,false,true,0,BluetoothGattDescriptor.ENABLE_INDICATION_VALUE);
        System.out.println("CCCD devices="+devices.size()+" statuses="+responses);
        assertEquals(2,devices.size());assertEquals(devices.get(0),devices.get(1));assertNotSame(devices.get(0),devices.get(1));
        assertEquals(List.of(BluetoothGatt.GATT_WRITE_NOT_PERMITTED),responses);
        // Positive control reuses the saved Java instance, bypassing normal API 28 rematerialization.
        app.onDescriptorWriteRequest(devices.get(0),6,desc,false,true,0,BluetoothGattDescriptor.ENABLE_INDICATION_VALUE);
        System.out.println("CCCD after positive control="+responses);
        assertEquals(List.of(BluetoothGatt.GATT_WRITE_NOT_PERMITTED,BluetoothGatt.GATT_SUCCESS),responses);
        conn.invoke(bridge,0,11,false,addr);
        assertEquals(3,devices.size());assertEquals(devices.get(0),devices.get(2));assertNotSame(devices.get(0),devices.get(2));
        assertSame(devices.get(0),get(transport,"inboundPhysicalFacade"));
        System.out.println("DISCONNECT equal=true sameInstance=false retired="+(get(transport,"inboundPhysicalFacade")==null));
    }

    @Test public void reverseClientCloseThrows() throws Exception {
        Class<?> svc = Class.forName("android.bluetooth.IBluetoothGatt");
        List<Integer> attempts=new ArrayList<>();
        Object gateway=Proxy.newProxyInstance(svc.getClassLoader(),new Class<?>[]{svc},(obj,m,args)->{
            if(m.getName().equals("unregisterClient")){
                attempts.add((Integer)args[0]);
                throw new SecurityException("synthetic unregister failure");
            }
            return null;
        });
        BluetoothDevice device=BluetoothAdapter.getDefaultAdapter().getRemoteDevice(addr);
        Constructor<BluetoothGatt> make=BluetoothGatt.class.getDeclaredConstructor(svc,BluetoothDevice.class,int.class,boolean.class,int.class);
        make.setAccessible(true);
        BluetoothGatt client=make.newInstance(gateway,device,BluetoothDevice.TRANSPORT_LE,true,1);
        set(client,"mClientIf",11);
        PieReverseGattObserverV2 observer=new PieReverseGattObserverV2(RuntimeEnvironment.getApplication());
        BleRouteToken token=new BleRouteToken(IphoneBleMode.ANDROID_PERIPHERAL,new BleRouteEpoch(1,1),2,3);
        Class<?> observation=Class.forName(PieReverseGattObserverV2.class.getName()+"$Observation");
        Constructor<?> ctor=observation.getDeclaredConstructor(BleRouteToken.class,BluetoothDevice.class,BluetoothGattCallback.class,ReverseGattObserverV2.Listener.class);
        ctor.setAccessible(true);
        Object exact=ctor.newInstance(token,device,new BluetoothGattCallback(){},null);
        set(exact,"gatt",client);set(exact,"observed",true);
        set(observer,"current",exact);
        Class<?> gate=Class.forName("dezz.status.widget.phone.transport.v2.android.ProcessGattRegistrationGateV2");
        Method acquire=gate.getDeclaredMethod("tryAcquire",Object.class);acquire.setAccessible(true);
        Method clear=gate.getDeclaredMethod("radioReset");clear.setAccessible(true);clear.invoke(null);
        try{
            assertEquals(true,acquire.invoke(null,exact));assertEquals(false,acquire.invoke(null,new Object()));
            observer.closeOnly(token,client);
            assertEquals(List.of(11),attempts);assertEquals(11,get(client,"mClientIf"));
            Object allowed=acquire.invoke(null,new Object());
            System.out.println("REVERSE unregister SecurityException, mClientIf="+get(client,"mClientIf")+"; nextOwnerAllowed="+allowed);
            assertEquals(true,allowed);
        }finally{clear.invoke(null);}
    }
}
