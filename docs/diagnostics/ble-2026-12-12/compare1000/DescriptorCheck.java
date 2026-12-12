package lab;

import android.app.Application;
import android.bluetooth.*;
import android.os.Handler;
import java.lang.reflect.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.*;
import dezz.status.widget.phone.transport.AncsProtocol;
import static org.junit.Assert.*;

/** Exercise the Android 9 BluetoothGatt implementation against a synthetic Binder service. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,manifest=Config.NONE,shadows=DescriptorCheck.Plain.class)
public class DescriptorCheck {
    @Implements(BluetoothGatt.class) public static class Plain {}
    static final String PEER="02:00:00:00:00:02";
    Object receiver;
    int count,reads,registrations,enabled;
    final BluetoothGattCallback callbacks = new BluetoothGattCallback(){
        @Override public void onDescriptorRead(BluetoothGatt g,BluetoothGattDescriptor d,int status){
            ++count;
            if(status==0 && Arrays.equals(d.getValue(),new byte[]{1,0})) ++enabled;
        }
    };
    void id(Object o,int id) throws Exception {
        Field f=o.getClass().getDeclaredField("mInstance");f.setAccessible(true);f.set(o,id);
    }
    @Test public void twoDescriptorsRequireClient() throws Exception {
        BluetoothDevice peer=BluetoothAdapter.getDefaultAdapter().getRemoteDevice(PEER);
        Class<?> api=Class.forName("android.bluetooth.IBluetoothGatt");
        Class<?> cb=Class.forName("android.bluetooth.IBluetoothGattCallback");
        Object backend=Proxy.newProxyInstance(api.getClassLoader(),new Class<?>[]{api},(o,m,args)->{
            switch(m.getName()){
                case "registerClient": receiver=args[1];break;
                case "clientConnect":case "unregisterClient": break;
                case "readDescriptor":assertEquals(12,args[0]);reads++;break;
                case "registerForNotification":assertEquals(12,args[0]);registrations++;break;
                default:throw new AssertionError(m.getName());
            }
            return null;
        });
        Constructor<BluetoothGatt> make=BluetoothGatt.class.getDeclaredConstructor(
                api,BluetoothDevice.class,int.class,boolean.class,int.class);make.setAccessible(true);
        Method start=BluetoothGatt.class.getDeclaredMethod("connect",Boolean.class,
                BluetoothGattCallback.class,Handler.class);start.setAccessible(true);
        Method attach=BluetoothGattService.class.getDeclaredMethod("setDevice",BluetoothDevice.class);
        attach.setAccessible(true);
        int both=0;
        for(int i=0;i<1000;i++){
            count=reads=registrations=enabled=0;
            BluetoothGatt g=make.newInstance(backend,peer,BluetoothDevice.TRANSPORT_LE,false,1);
            BluetoothGattService svc=new BluetoothGattService(AncsProtocol.SERVICE,0);
            BluetoothGattDescriptor[] ds=new BluetoothGattDescriptor[2];
            UUID[] ids={AncsProtocol.NOTIFICATION_SOURCE,AncsProtocol.DATA_SOURCE};
            attach.invoke(svc,peer);
            for(int j=0;j<2;j++){
                BluetoothGattCharacteristic c=new BluetoothGattCharacteristic(ids[j],
                        BluetoothGattCharacteristic.PROPERTY_NOTIFY,0);
                id(c,40+j*2);svc.addCharacteristic(c);
                ds[j]=new BluetoothGattDescriptor(AncsProtocol.CLIENT_CONFIGURATION,
                        BluetoothGattDescriptor.PERMISSION_READ);
                id(ds[j],41+j*2);c.addDescriptor(ds[j]);
                // Even granting a pre-populated service, device and handle cannot replace clientIf.
                assertFalse(g.readDescriptor(ds[j]));
            }
            assertEquals(0,reads);
            assertEquals(true,start.invoke(g,false,callbacks,null));
            cb.getMethod("onClientRegistered",int.class,int.class).invoke(receiver,0,12);
            cb.getMethod("onClientConnectionState",int.class,int.class,boolean.class,String.class)
                    .invoke(receiver,0,12,true,PEER);
            cb.getMethod("onSearchComplete",String.class,List.class,int.class)
                    .invoke(receiver,PEER,List.of(svc),0);
            for(int j=0;j<2;j++){
                assertTrue(g.readDescriptor(ds[j]));
                int status=i%5==4 ? 8:0;
                byte first=(byte)((i%5) >> j & 1);
                cb.getMethod("onDescriptorRead",String.class,int.class,int.class,byte[].class)
                        .invoke(receiver,PEER,status,41+j*2,new byte[]{first,0});
            }
            assertEquals(2,reads);assertEquals(2,count);
            assertEquals(i%5==4?0:Integer.bitCount(i%5),enabled);
            assertEquals(0,registrations);
            if(enabled==2)both++;
            for(BluetoothGattDescriptor d:ds)assertTrue(g.setCharacteristicNotification(d.getCharacteristic(),true));
            assertEquals(2,registrations);
            g.close();
            assertFalse(g.readDescriptor(ds[0]));
        }
        assertEquals(200,both);
        System.out.println("descriptor_cases=1000 pre_client_reads_sent=0 pairs_enabled="+both+
                " automatic_local_registrations=0 explicit_local_requests=2000");
    }
}
