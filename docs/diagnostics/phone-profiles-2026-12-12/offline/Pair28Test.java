package lab;

import android.app.ActivityManager;
import android.app.Application;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.os.Build;
import android.os.RemoteException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Offline API 28 Java client only. No real Binder, privileges, pairing or remote device. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class, manifest=Config.NONE)
public class Pair28Test {
    private BluetoothDevice phone;
    private Field endpoint;
    private Object saved;
    private final List<Boolean> replies = new ArrayList<>();
    private boolean accepted;
    private Exception error;

    @Before public void setup() throws Exception {
        assertEquals(28, Build.VERSION.SDK_INT);
        phone = BluetoothAdapter.getDefaultAdapter().getRemoteDevice("02:00:00:00:00:01");
        endpoint = BluetoothDevice.class.getDeclaredField("sService");
        endpoint.setAccessible(true);
        saved = endpoint.get(null);
        Class<?> api = endpoint.getType();
        endpoint.set(null, Proxy.newProxyInstance(api.getClassLoader(), new Class<?>[]{api},
                (proxy, method, args) -> {
                    if (!method.getName().equals("setPairingConfirmation"))
                        throw new AssertionError(method.getName());
                    assertSame(phone, args[0]);
                    replies.add((Boolean) args[1]);
                    if (error != null) throw error;
                    return accepted;
                }));
    }

    @After public void restore() throws Exception {
        if (endpoint != null) endpoint.set(null, saved);
    }

    // Invoke the original instrumented Android 9 methods, not the default BluetoothDevice shadow.
    private boolean answer(boolean choice) throws Throwable {
        Method client = BluetoothDevice.class.getDeclaredMethod(
                "$$robo$$android_bluetooth_BluetoothDevice$setPairingConfirmation", boolean.class);
        client.setAccessible(true);
        try {
            return (Boolean) client.invoke(phone, choice);
        } catch (java.lang.reflect.InvocationTargetException exc) {
            throw exc.getCause();
        }
    }

    private int permission(int uid) throws Exception {
        Method policy = ActivityManager.class.getDeclaredMethod(
                "$$robo$$android_app_ActivityManager$checkComponentPermission",
                String.class, int.class, int.class, boolean.class);
        policy.setAccessible(true);
        return (Integer) policy.invoke(null, "android.permission.BLUETOOTH_PRIVILEGED", uid, -1, true);
    }

    @Test public void frameworkRootUid() throws Exception { assertEquals(0, permission(0)); }
    @Test public void frameworkSystemUid() throws Exception { assertEquals(0, permission(1000)); }

    @Test public void acceptedReplyIsNotBondEvent() throws Throwable {
        int initial = phone.getBondState();
        assertEquals(BluetoothDevice.BOND_NONE, initial);
        accepted = true;
        assertTrue(answer(true));
        assertEquals(List.of(true), replies);
        assertEquals(initial, phone.getBondState());
    }

    @Test public void negativeReplyCanAlsoBeAccepted() throws Throwable {
        accepted = true;
        assertTrue(answer(false));
        assertEquals(List.of(false), replies);
    }

    @Test public void rejectedByService() throws Throwable {
        assertFalse(answer(true));
        assertEquals(1, replies.size());
    }

    @Test public void absentService() throws Throwable {
        endpoint.set(null, null);
        assertFalse(answer(true));
        assertTrue(replies.isEmpty());
    }

    @Test public void failedTransport() throws Throwable {
        error = new RemoteException("fixture");
        assertFalse(answer(true));
        assertEquals(1, replies.size());
    }

    @Test(expected=SecurityException.class) public void permissionFailurePropagates() throws Throwable {
        error = new SecurityException("fixture");
        answer(true);
    }
}
