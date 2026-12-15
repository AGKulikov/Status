/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import android.app.Application;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.os.Handler;
import android.os.Looper;
import dezz.status.widget.phone.transport.AncsProtocol;
import dezz.status.widget.phone.transport.v2.*;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.util.ReflectionHelpers;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

/** Real adapter scheduling with only the Android GATT boundary replaced; no live Bluetooth. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class, shadows = AndroidCentralC5PriorityTest.Gatt.class)
@LooperMode(LooperMode.Mode.PAUSED)
public final class AndroidCentralC5PriorityTest {
    private AndroidCentralTransportV2 transport;
    private Handler handler;
    private BluetoothGatt gatt;
    private Gatt wire;
    private BleRouteToken ownerToken;
    private AncsRequestTokenV2 request;
    private Object owner;
    private final List<IphoneNotificationV2> delivered = new ArrayList<>();

    @Before public void setUp() throws Exception {
        transport = new AndroidCentralTransportV2(RuntimeEnvironment.getApplication());
        // Production uses its dedicated route looper. Use one deterministic paused looper here;
        // every exercised callback still goes through the actual adapter's Handler scheduling.
        handler = new Handler(Looper.getMainLooper());
        ReflectionHelpers.setField(transport, "main", handler);
        AndroidCentralRoute.State state = readyState();
        ReflectionHelpers.setField(transport, "state", state);
        ownerToken = new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL,
                state.epoch, state.activeOwnerId, 1L);
        gatt = Shadow.newInstanceOf(BluetoothGatt.class);
        wire = Shadow.extract(gatt);
        wire.service = new BluetoothGattService(IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                BluetoothGattService.SERVICE_TYPE_PRIMARY);
        BluetoothGattCharacteristic characteristic = new BluetoothGattCharacteristic(
                IphoneBleProtocolV2.CAR_REMOTE_CHARACTERISTIC,
                BluetoothGattCharacteristic.PROPERTY_INDICATE
                        | BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE, 0);
        characteristic.addDescriptor(new BluetoothGattDescriptor(AncsProtocol.CLIENT_CONFIGURATION,
                BluetoothGattDescriptor.PERMISSION_WRITE));
        wire.service.addCharacteristic(characteristic);
        Class<?> ownerClass = Class.forName(AndroidCentralTransportV2.class.getName() + "$GattOwner");
        Constructor<?> constructor = ownerClass.getDeclaredConstructor(BleRouteToken.class,
                BluetoothDevice.class, SelectedBondIdentityResolverV2.Candidate.class);
        constructor.setAccessible(true);
        owner = constructor.newInstance(ownerToken, null, null);
        ReflectionHelpers.setField(owner, "gatt", gatt);
        ReflectionHelpers.setField(owner, "connected", true);
        ReflectionHelpers.setField(transport, "owner", owner);
        request = new AncsRequestTokenV2(new AncsSessionTokenV2(state.epoch,
                state.activeOwnerId, 1L), 1L, AncsRequestTokenV2.Kind.NOTIFICATION_ATTRIBUTES);
    }

    @After public void tearDown() {
        handler.removeCallbacksAndMessages(null);
        ExecutorService executor = ReflectionHelpers.getField(transport, "enrollmentIo");
        executor.shutdownNow();
    }

    @Test public void c5RequiresOnePublishedHelperEvenWhenGetServiceReturnsTheFirst() throws Exception {
        wire.ancs = new BluetoothGattService(AncsProtocol.SERVICE, BluetoothGattService.SERVICE_TYPE_PRIMARY);
        wire.secondHelper = new BluetoothGattService(IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                BluetoothGattService.SERVICE_TYPE_PRIMARY);
        assertSame(wire.service, gatt.getService(IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE));
        assertNull(HelperServiceInventory.uniqueHelper(gatt));
        subscribe();
        assertEquals(0, wire.descriptorWrites);
        assertNull(ReflectionHelpers.getField(transport, "pendingGatt"));

        wire.secondHelper = null;
        assertSame(wire.service, HelperServiceInventory.uniqueHelper(gatt));
        subscribe();
        assertEquals(1, wire.descriptorWrites);
        assertSame(owner, ReflectionHelpers.getField(transport, "owner"));
    }

    @Test public void c5WaitsThroughDataSourceThenUsesSameOwnerWithoutDroppingChannel() throws Exception {
        // The raw CP callback has completed (pendingGatt is null), but DS has not arrived.
        invoke("armRequestDeadline", AncsRequestTokenV2.class, request);
        subscribe();
        Runnable firstTimer = ReflectionHelpers.getField(transport, "carRemoteSubscribeTimer");
        assertNotNull(firstTimer);
        subscribe();
        assertSame("one coalesced retry, no accumulating timers", firstTimer,
                ReflectionHelpers.getField(transport, "carRemoteSubscribeTimer"));
        idle(8_366L); // Delayed response interval observed in the 3.6.7 field trace.
        assertEquals(0, wire.descriptorWrites);
        assertNull(ReflectionHelpers.getField(transport, "pendingGatt"));
        assertTrue(requests().containsKey(request));
        assertSame(owner, ReflectionHelpers.getField(transport, "owner"));

        invoke("cancelRequestDeadline", AncsRequestTokenV2.class, request);
        idle(150L);
        assertEquals(1, wire.descriptorWrites);
        assertNotNull(ReflectionHelpers.getField(transport, "pendingGatt"));
        assertSame(owner, ReflectionHelpers.getField(transport, "owner"));
        assertNull(ReflectionHelpers.getField(transport, "carRemoteSubscribeTimer"));
    }

    @Test public void deferredControlPointCannotBeOvertakenBeforeItsWatchdogIsArmed() throws Exception {
        ReflectionHelpers.setField(transport, "deferredAncsRequest", request);
        subscribe();
        idle(450L);
        assertEquals(0, wire.descriptorWrites);
        ReflectionHelpers.setField(transport, "deferredAncsRequest", null);
        idle(150L);
        assertEquals(1, wire.descriptorWrites);
    }

    @Test public void sourceResetCancelsPendingC5RetryAndFrozenLateCallbackCannotRestartIt()
            throws Exception {
        invoke("armRequestDeadline", AncsRequestTokenV2.class, request);
        subscribe();
        Runnable late = ReflectionHelpers.getField(transport, "carRemoteSubscribeTimer");
        invoke("clearCarRemoteChannel"); // Actual RESET_SESSION_STATE/teardown cleanup.
        ReflectionHelpers.setField(transport, "ingressFrozen", true);
        invoke("cancelRequestDeadline", AncsRequestTokenV2.class, request);
        late.run(); // A callback already dequeued at cancellation still must be harmless.
        idle(1_000L);
        assertEquals(0, wire.descriptorWrites);
        assertNull(ReflectionHelpers.getField(transport, "carRemoteSubscribeTimer"));
    }

    @Test public void closedAdapterCannotRestartC5FromItsPreviouslyDequeuedRetry() throws Exception {
        invoke("armRequestDeadline", AncsRequestTokenV2.class, request);
        subscribe();
        Runnable late = ReflectionHelpers.getField(transport, "carRemoteSubscribeTimer");
        ReflectionHelpers.setField(transport, "closed", true);
        invoke("cancelRequestDeadline", AncsRequestTokenV2.class, request);
        late.run();
        idle(1_000L);
        assertEquals(0, wire.descriptorWrites);
        assertNull(ReflectionHelpers.getField(transport, "carRemoteSubscribeTimer"));
    }

    @Test public void oldOwnerRetryCannotSubscribeOnReplacementOwner() throws Exception {
        invoke("armRequestDeadline", AncsRequestTokenV2.class, request);
        subscribe();
        ReflectionHelpers.setField(owner, "ownerToken", new BleRouteToken(
                ownerToken.mode, ownerToken.epoch, ownerToken.ownerId + 1L, 1L));
        invoke("cancelRequestDeadline", AncsRequestTokenV2.class, request);
        idle(500L);
        assertEquals(0, wire.descriptorWrites);
        assertNull(ReflectionHelpers.getField(transport, "carRemoteSubscribeTimer"));
    }

    @Test public void invalidParameterAfterRemovalPreservesOwnerAndDeliversNextNotification()
            throws Exception {
        BluetoothGattCallback callback = startAncs();
        source(callback, 0, 1);
        Runnable firstTimer = requests().get(request);
        assertNotNull(firstTimer);
        source(callback, 2, 1);
        source(callback, 0, 2);
        assertEquals(1, wire.controlWrites);
        callback.onCharacteristicWrite(gatt, wire.control, 0xA2);
        assertFalse(requests().containsKey(request));
        assertEquals(1, requests().size());
        assertEquals(2, wire.controlWrites);
        assertArrayEquals(AncsProtocol.notificationAttributeRequest(2), wire.control.getValue());
        firstTimer.run(); // Already dequeued at cancellation.
        assertEquals(1, requests().size());
        callback.onCharacteristicWrite(gatt, wire.control, BluetoothGatt.GATT_SUCCESS);
        sendResponse(callback, 2);
        assertEquals(1, delivered.size());
        assertEquals(2L, delivered.get(0).uid);
        assertTrue(requests().isEmpty());
        assertSame(owner, ReflectionHelpers.getField(transport, "owner"));
        assertTrue(((AndroidCentralRoute.State) ReflectionHelpers.getField(transport, "state")).isReady());
        idle(AncsConsumerCoreV2.REQUEST_TIMEOUT_MS + 1);
        assertTrue(((AndroidCentralRoute.State) ReflectionHelpers.getField(transport, "state")).isReady());
    }

    @Test public void invalidParameterFromRetiredOwnerOrQueuedTwiceCannotCancelNextWrite()
            throws Exception {
        BluetoothGattCallback callback = startAncs();
        source(callback, 0, 1);
        source(callback, 0, 2);
        callback.onCharacteristicWrite(Shadow.newInstanceOf(BluetoothGatt.class), wire.control, 0xA2);
        callback.onCharacteristicWrite(gatt, new BluetoothGattCharacteristic(
                AncsProtocol.CONTROL_POINT, 0, 0), 0xA2);
        assertTrue(requests().containsKey(request));
        // Both received with the first raw slot active, before the worker FIFO handles either.
        Thread binder = new Thread(() -> {
            callback.onCharacteristicWrite(gatt, wire.control, 0xA2);
            callback.onCharacteristicWrite(gatt, wire.control, 0xA2);
        });
        binder.start();
        binder.join();
        assertEquals(1, wire.controlWrites);
        idle(1);
        assertEquals(2, wire.controlWrites);
        assertEquals(1, requests().size());
        callback.onCharacteristicWrite(gatt, wire.control, BluetoothGatt.GATT_SUCCESS);
        sendResponse(callback, 2);
        assertEquals(1, delivered.size());
        assertEquals(2L, delivered.get(0).uid);
    }

    @Test public void transport133StillClosesOwnerInsteadOfDrainingRequestQueue() throws Exception {
        BluetoothGattCallback callback = startAncs();
        source(callback, 0, 1);
        source(callback, 2, 1);
        source(callback, 0, 2);
        callback.onCharacteristicWrite(gatt, wire.control, 133);
        assertEquals(1, wire.controlWrites);
        assertFalse(((AndroidCentralRoute.State) ReflectionHelpers.getField(transport, "state")).isReady());
        assertTrue(requests().isEmpty());
    }

    @Test public void actualDisconnectAfterRejectionStillRetiresOwner() {
        BluetoothGattCallback callback = startAncs();
        assertTrue(ProcessGattRegistrationGateV2.tryAcquire(owner));
        try {
            source(callback, 0, 1);
            source(callback, 0, 2);
            callback.onCharacteristicWrite(gatt, wire.control, 0xA2);
            assertTrue(ProcessGattRegistrationGateV2.owns(owner));
            assertEquals(1, requests().size());
            callback.onConnectionStateChange(gatt, 22, BluetoothProfile.STATE_DISCONNECTED);
            assertFalse(((AndroidCentralRoute.State) ReflectionHelpers.getField(transport, "state")).isReady());
            assertTrue(requests().isEmpty());
            callback.onCharacteristicWrite(gatt, wire.control, BluetoothGatt.GATT_SUCCESS);
            sendResponse(callback, 2);
            assertTrue(delivered.isEmpty());
        } finally {
            ProcessGattRegistrationGateV2.release(owner);
        }
    }

    @Test public void invalidParameterNameRequiresExactControlPointWrite() {
        assertTrue(AncsBluetoothErrorV2.describe(AncsCallbackDiagnosticsV2.Event.WRITE,
                162, 0, true).contains("status_name=ANCS_INVALID_PARAMETER"));
        assertFalse(AncsBluetoothErrorV2.describe(AncsCallbackDiagnosticsV2.Event.WRITE,
                162, 0, false).contains("ANCS_INVALID_PARAMETER"));
        assertFalse(AncsBluetoothErrorV2.describe(AncsCallbackDiagnosticsV2.Event.CONNECTION,
                162, 0, true).contains("ANCS_INVALID_PARAMETER"));
    }

    private BluetoothGattCallback startAncs() {
        wire.ancs = new BluetoothGattService(AncsProtocol.SERVICE, BluetoothGattService.SERVICE_TYPE_PRIMARY);
        wire.control = new BluetoothGattCharacteristic(AncsProtocol.CONTROL_POINT,
                BluetoothGattCharacteristic.PROPERTY_WRITE, BluetoothGattCharacteristic.PERMISSION_WRITE);
        wire.ancs.addCharacteristic(wire.control);
        AncsConsumerCoreV2 core = ReflectionHelpers.getField(transport, "ancs");
        ReflectionHelpers.setField(transport, "ancsSession", request.session);
        core.begin(request.session);
        core.subscriptionsReady(request.session);
        ReflectionHelpers.setField(transport, "listener", Proxy.newProxyInstance(
                IphoneTransportSessionListenerV2.class.getClassLoader(),
                new Class<?>[] { IphoneTransportSessionListenerV2.class },
                (proxy, method, args) -> {
                    if ("onNotification".equals(method.getName())) delivered.add((IphoneNotificationV2) args[0]);
                    return null;
                }));
        return ReflectionHelpers.getField(transport, "gattCallback");
    }

    private void source(BluetoothGattCallback callback, int event, int uid) {
        BluetoothGattCharacteristic source = new BluetoothGattCharacteristic(AncsProtocol.NOTIFICATION_SOURCE, 0, 0);
        source.setValue(new byte[] {(byte) event, 0x18, 2, 1, (byte) uid, 0, 0, 0});
        callback.onCharacteristicChanged(gatt, source);
    }

    private void sendResponse(BluetoothGattCallback callback, int uid) {
        BluetoothGattCharacteristic data = new BluetoothGattCharacteristic(AncsProtocol.DATA_SOURCE, 0, 0);
        // Five complete attributes, no display name lookup.
        data.setValue(new byte[] {0, (byte) uid, 0, 0, 0, 0, 0, 0, 1, 1, 0, 'T', 2, 0, 0,
                3, 0, 0, 5, 0, 0});
        callback.onCharacteristicChanged(gatt, data);
    }

    private void subscribe() throws Exception {
        invoke("subscribeCarRemoteIfPresent", BleRouteToken.class, ownerToken);
    }

    private void idle(long millis) {
        Shadows.shadowOf(handler.getLooper()).idleFor(millis, TimeUnit.MILLISECONDS);
    }

    private Map<AncsRequestTokenV2, Runnable> requests() {
        return ReflectionHelpers.getField(transport, "requestTimers");
    }

    private void invoke(String name) throws Exception {
        Method method = AndroidCentralTransportV2.class.getDeclaredMethod(name);
        method.setAccessible(true);
        method.invoke(transport);
    }

    private void invoke(String name, Class<?> parameter, Object value) throws Exception {
        Method method = AndroidCentralTransportV2.class.getDeclaredMethod(name, parameter);
        method.setAccessible(true);
        method.invoke(transport, value);
    }

    private static AndroidCentralRoute.State readyState() {
        AndroidCentralRoute.State state = AndroidCentralRoute.start(new IphoneTransportStartRequest(
                new BleRouteEpoch(368L, 1L), "AA:BB:CC:DD:EE:FF", "test-helper", true, 0L,
                IphoneAcquisitionModeV2.SELECTED_BOND)).state;
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        state = AndroidCentralRoute.connected(state, state.expected, true).state;
        state = AndroidCentralRoute.servicesDiscovered(state, state.expected,
                new IphoneGattInventoryV2(true, true, true, true, true,
                        true, true, true, true, false)).state;
        state = AndroidCentralRoute.peerProof(state, state.expected, new IphoneBlePeerProof(
                IphoneBleProtocolV2.VERSION, IphoneBleMode.ANDROID_CENTRAL,
                BlePeerRole.IPHONE_HELPER_PERIPHERAL, "test-helper", true, true, true),
                GattResultV2.SUCCESS).state;
        state = AndroidCentralRoute.routeControlSubscribed(state, state.expected,
                GattResultV2.SUCCESS).state;
        state = AndroidCentralRoute.telemetrySubscribed(state, state.expected,
                GattResultV2.SUCCESS).state;
        state = AndroidCentralRoute.notificationSourceSubscribed(state, state.expected,
                GattResultV2.SUCCESS).state;
        state = AndroidCentralRoute.dataSourceSubscribed(state, state.expected,
                GattResultV2.SUCCESS).state;
        assertTrue(state.isReady());
        return state;
    }

    @Implements(BluetoothGatt.class)
    public static class Gatt {
        BluetoothGattService service;
        BluetoothGattService secondHelper;
        BluetoothGattService ancs;
        BluetoothGattCharacteristic control;
        int controlWrites;
        int descriptorWrites;
        // Production enumerates all services to reject duplicate Helper publications.
        @Implementation protected List<BluetoothGattService> getServices() {
            List<BluetoothGattService> services = new ArrayList<>();
            if (service != null) services.add(service);
            if (secondHelper != null) services.add(secondHelper);
            if (ancs != null) services.add(ancs);
            return services;
        }
        @Implementation protected BluetoothGattService getService(UUID uuid) {
            if (AncsProtocol.SERVICE.equals(uuid)) return ancs;
            return service != null && service.getUuid().equals(uuid) ? service : null;
        }
        @Implementation protected boolean writeCharacteristic(BluetoothGattCharacteristic characteristic) {
            if (characteristic != control) return false;
            controlWrites++;
            return true;
        }
        @Implementation protected void disconnect() {}
        @Implementation protected void close() {}
        @Implementation protected boolean setCharacteristicNotification(
                BluetoothGattCharacteristic characteristic, boolean enabled) { return true; }
        @Implementation protected boolean writeDescriptor(BluetoothGattDescriptor descriptor) {
            descriptorWrites++;
            return true;
        }
    }
}
