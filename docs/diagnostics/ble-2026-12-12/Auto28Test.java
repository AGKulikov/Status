package lab;

import android.app.Application;
import android.bluetooth.*;
import android.os.Build;
import android.os.Handler;
import java.lang.reflect.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implements;
import static org.junit.Assert.*;

/** Exercise the API 28 Java implementation. The Bluetooth service and remote device
 * are test doubles. The proxy emits callbacks only when instructed by the test. */
@SuppressWarnings("deprecation")
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class, manifest=Config.NONE, shadows={Auto28Test.PassThrough.class})
public class Auto28Test {
    @Implements(BluetoothGatt.class)
    public static class PassThrough {}
    private final String address = "AA:BB:CC:DD:EE:FF";
    private final List<String> events = new ArrayList<>();
    private Class<?> service;
    private Method start, onRegistered, onConnection;
    private Constructor<BluetoothGatt> make;
    private BluetoothDevice device;
    @Before public void setup() throws Exception {
        assertEquals(28,Build.VERSION.SDK_INT);
        service = Class.forName("android.bluetooth.IBluetoothGatt");
        Class<?> listener = Class.forName("android.bluetooth.IBluetoothGattCallback");
        onRegistered=listener.getMethod("onClientRegistered",int.class,int.class);
        onConnection=listener.getMethod("onClientConnectionState",int.class,int.class,boolean.class,String.class);
        device=BluetoothAdapter.getDefaultAdapter().getRemoteDevice(address);
        make=BluetoothGatt.class.getDeclaredConstructor(service,BluetoothDevice.class,int.class,boolean.class,int.class);
        make.setAccessible(true);
        start=BluetoothGatt.class.getDeclaredMethod("connect",Boolean.class,BluetoothGattCallback.class,Handler.class);
        start.setAccessible(true);
    }

    private final class Client {
        final String label;
        final BluetoothGatt gatt;
        final int id;
        Object remote;
        Client(String name,int assignedId) throws Exception {
            label=name;
            id=assignedId;
            Object gateway=Proxy.newProxyInstance(service.getClassLoader(),new Class<?>[]{service},(obj,m,args)->{
                switch(m.getName()){
                    case "registerClient":
                        assertNull(remote);
                        remote=args[1];
                        record("register");break;
                    case "clientConnect":
                        if (!Integer.valueOf(0).equals(args[0])) assertEquals(id,args[0]);
                        assertEquals(address,args[1]);
                        assertEquals(BluetoothDevice.TRANSPORT_LE,args[3]);
                        record("clientConnect/"+args[0]+"/direct="+args[2]);break;
                    case "clientDisconnect":
                        assertEquals(id,args[0]);record("clientDisconnect/"+args[0]);break;
                    case "unregisterClient":
                        assertEquals(id,args[0]);record("unregisterClient/"+args[0]);break;
                    default:throw new AssertionError(m.getName());
                }
                return null;
            });
            gatt=make.newInstance(gateway,device,BluetoothDevice.TRANSPORT_LE,false,1);
        }
        void record(String s){events.add(label+"/"+s);}
        void begin(boolean auto) throws Exception {
            BluetoothGattCallback app=new BluetoothGattCallback(){
                @Override public void onConnectionStateChange(BluetoothGatt g,int status,int state){
                    assertSame(gatt,g);
                    record("app/"+status+"/"+state);
                }
            };
            assertEquals(true,start.invoke(gatt,auto,app,null));
        }
        void registered() throws Exception {onRegistered.invoke(remote,0,id);}
        void reply(int status,boolean linked) throws Exception {
            record("inject/"+status+"/"+linked);
            onConnection.invoke(remote,status,id,linked,address);
        }
        void cancel(){gatt.disconnect();gatt.close();}
    }
    private Client direct() throws Exception {
        Client a=new Client("A",12);
        a.begin(false);a.registered();
        assertEquals(List.of("A/register","A/clientConnect/12/direct=true"),events);
        return a;
    }
    private void expect(String... lines) {assertEquals(List.of(lines),events);}
    @After public void log(){System.out.println("TRACE " + String.join(" > ",events));}

    @Test public void initial133ThenConnectUsesSameClient() throws Exception {
        Client a=direct();a.reply(133,false);
        assertTrue(a.gatt.connect());
        a.reply(0,true);
        a.gatt.close();
        expect("A/register","A/clientConnect/12/direct=true","A/inject/133/false","A/app/133/0",
               "A/clientConnect/12/direct=false","A/inject/0/true","A/app/0/2","A/unregisterClient/12");
    }
    @Test public void lossAfterConnectionThenReconnect() throws Exception {
        Client a=direct();a.reply(0,true);a.reply(8,false);
        assertTrue(a.gatt.connect());
        a.reply(0,true);
        // No second connect() call in this test. Simulate the controller
        // independently delivering a second loss and a later reconnection.
        a.reply(8,false);a.reply(0,true);a.gatt.close();
        expect("A/register","A/clientConnect/12/direct=true","A/inject/0/true","A/app/0/2",
               "A/inject/8/false","A/app/8/0","A/clientConnect/12/direct=false",
               "A/inject/0/true","A/app/0/2","A/inject/8/false","A/app/8/0",
               "A/inject/0/true","A/app/0/2","A/unregisterClient/12");
    }
    @Test public void silentAutoAfter133ThenCancel() throws Exception {
        Client a=direct();a.reply(133,false);assertTrue(a.gatt.connect());
        a.cancel();
        expect("A/register","A/clientConnect/12/direct=true","A/inject/133/false","A/app/133/0",
               "A/clientConnect/12/direct=false","A/clientDisconnect/12","A/unregisterClient/12");
    }
    @Test public void staleOwnerCannotNotifyNewClient() throws Exception {
        Client a=direct();a.reply(133,false);assertTrue(a.gatt.connect());a.cancel();
        Client b=new Client("B",13);b.begin(false);b.registered();
        a.reply(0,true);a.reply(133,false);
        b.reply(0,true);b.gatt.close();
        expect("A/register","A/clientConnect/12/direct=true","A/inject/133/false","A/app/133/0",
               "A/clientConnect/12/direct=false","A/clientDisconnect/12","A/unregisterClient/12",
               "B/register","B/clientConnect/13/direct=true","A/inject/0/true","A/inject/133/false",
               "B/inject/0/true","B/app/0/2","B/unregisterClient/13");
    }
    @Test public void disconnectAloneIsNotClose() throws Exception {
        Client a=direct();a.reply(133,false);assertTrue(a.gatt.connect());
        a.gatt.disconnect();a.reply(0,true);a.gatt.close();
        expect("A/register","A/clientConnect/12/direct=true","A/inject/133/false","A/app/133/0",
               "A/clientConnect/12/direct=false","A/clientDisconnect/12",
               "A/inject/0/true","A/app/0/2","A/unregisterClient/12");
    }
    @Test public void lateRegistrationAfterPrematureClose() throws Exception {
        Client a=new Client("A",12);a.begin(false);a.cancel();
        expect("A/register");
        a.registered();a.gatt.close();
        expect("A/register","A/clientConnect/12/direct=true","A/unregisterClient/12");
    }
    @Test public void directFailureCloseThenFreshDirect() throws Exception {
        Client a=direct();a.reply(133,false);a.gatt.close();
        Client b=new Client("B",13);b.begin(false);b.registered();b.reply(0,true);b.gatt.close();
        expect("A/register","A/clientConnect/12/direct=true","A/inject/133/false","A/app/133/0","A/unregisterClient/12",
               "B/register","B/clientConnect/13/direct=true","B/inject/0/true","B/app/0/2","B/unregisterClient/13");
    }
    @Test public void initialBackgroundIsNotDirect() throws Exception {
        Client a=new Client("A",12);a.begin(true);a.registered();a.cancel();
        expect("A/register","A/clientConnect/12/direct=false","A/clientDisconnect/12","A/unregisterClient/12");
    }

    @Test public void whileStillWaitingForRegistration() throws Exception {
        Client a=new Client("A",12);a.begin(false);
        boolean ok=a.gatt.connect();
        a.record("reassertReturned/"+ok);
        a.registered();a.gatt.close();
        expect("A/register", "A/clientConnect/0/direct=false", "A/reassertReturned/true", "A/clientConnect/12/direct=true", "A/unregisterClient/12");
    }
    @Test public void registrationFailed() throws Exception {
        Client a=new Client("A",12);a.begin(false);
        onRegistered.invoke(a.remote,133,0);
        a.gatt.close();
        expect("A/register", "A/app/257/0");
    }
}
