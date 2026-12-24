/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import android.app.Application;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import dezz.status.widget.Preferences;
import dezz.status.widget.automation.AutomationStateStore;
import dezz.status.widget.backup.TestAndroidKeyStore;
import dezz.status.widget.diagnostics.DiagnosticJournal.RecordingState;
import dezz.status.widget.integration.ConnectorValueRegistry;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowConnectivityManager;
import org.robolectric.shadows.ShadowNetworkInfo;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;
import java.lang.reflect.Field;
import java.net.InetAddress;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.Assert.*;

/** Runs actual controller signal/scheduler/RPC paths with a blocked real OkHttp DNS delegate. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class SprutDnsRecoveryControllerTest {
    private final CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
    private final CountDownLatch oldOpened = new CountDownLatch(1);
    private TestAndroidKeyStore keys;
    private SprutHubController controller;
    private SprutHubRpcClient old;
    private Preferences prefs;
    private MockWebServer server;
    private ShadowConnectivityManager networkShadow;
    private Network defaultNetwork;
    private final ManualScheduler recovery = new ManualScheduler();
    private final SprutDnsRecovery.Budget budget = new SprutDnsRecovery.Budget();

    @Before public void setup() throws Exception {
        keys = new TestAndroidKeyStore();
        Application app = RuntimeEnvironment.getApplication();
        ConnectivityManager manager = app.getSystemService(ConnectivityManager.class);
        networkShadow = Shadows.shadowOf(manager);
        networkShadow.setActiveNetworkInfo(ShadowNetworkInfo.newInstance(
                NetworkInfo.DetailedState.CONNECTED, ConnectivityManager.TYPE_WIFI, 0,
                true, NetworkInfo.State.CONNECTED));
        defaultNetwork = manager.getActiveNetwork();
        assertNotNull(defaultNetwork);
        setValidated(false);
        server = new MockWebServer();
        for (int i = 0; i < 2; i++) server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
            public void onClosing(WebSocket socket, int code, String reason) { socket.close(code, reason); }
        }));
        server.start();
        String url = server.url("/spruthub").newBuilder().host("localhost").build()
                .toString().replace("http://", "ws://");
        prefs = new Preferences(app);
        prefs.sprutEnabled.set(true); prefs.sprutWebSocketUrl.set(url);
        prefs.sprutEmail.set("fixture@example.invalid"); prefs.sprutPassword.set("fixture-password");
        controller = new SprutHubController(app, prefs, new AutomationStateStore(app),
                new ConnectorValueRegistry(), new SprutHubController.Listener() {
            public void onStateChanged(String scope, String id) { }
            public void onConnectionChanged(SprutHubController.State state, String detail) { }
            public void onCatalogChanged(SprutCatalog catalog) { }
        });
        ((ScheduledExecutorService) field(controller, "recoveryScheduler")).shutdownNow();
        set(controller, "recoveryScheduler", recovery);
        old = new SprutHubRpcClient(url, "fixture", new SprutHubRpcClient.Listener() {
            public void onOpen() { oldOpened.countDown(); }
            public void onEvent(JSONObject event) { }
            public void onDisconnected(String detail) { }
        }, new SprutTransportTrace(7, 10, () -> 0L, () -> RecordingState.DISABLED,
                () -> "unknown", ignored -> { }),
                new SprutDnsRecovery(() -> new SprutDnsRecovery.Route(true, defaultNetwork, false), budget),
                host -> {
                    entered.countDown();
                    try { if (!release.await(5, TimeUnit.SECONDS)) throw new AssertionError("fixture stuck"); }
                    catch (InterruptedException e) { throw new AssertionError(e); }
                    return Collections.singletonList(InetAddress.getByAddress(new byte[]{127, 0, 0, 1}));
                });
        set(controller, "client", old); set(controller, "generation", 7L);
        set(controller, "connectionSequence", 10L); set(controller, "activeConnectionId", 10L);
        old.connect(); assertTrue(entered.await(2, TimeUnit.SECONDS));
    }

    @After public void cleanup() throws Exception {
        release.countDown();
        try {
            if (controller != null) controller.stop();
            if (old != null) old.close();
            if (server != null) server.shutdown();
        } finally { recovery.shutdownNow(); if (keys != null) keys.close(); }
    }

    @Test public void validationAfterFirstCheckRescuesOnceAndCoalescesDuplicateSignals() throws Exception {
        controller.onNetworkAvailable();
        assertEquals(1, recovery.tasks.size());
        recovery.tasks.get(0).body.run(); // First 500ms expired while network is still unvalidated.
        assertSame(old, field(controller, "client"));
        assertEquals(0, server.getRequestCount());
        setValidated(true); // A later capabilities event, outside the first check's window.
        for (int n = 0; n < 20; n++) controller.onNetworkCapabilitiesChanged();
        assertEquals("One pending check, not 20 IPC jobs", 2, recovery.tasks.size());
        recovery.tasks.get(1).body.run();
        assertNotSame(old, field(controller, "client"));
        assertEquals(11L, field(controller, "activeConnectionId"));
        assertNotNull(server.takeRequest(3, TimeUnit.SECONDS));
        assertEquals(1L, oldOpened.getCount());
        recovery.tasks.get(1).body.run(); // Late/duplicate runnable cannot create a third client.
        assertEquals(11L, field(controller, "activeConnectionId"));
    }

    @Test public void stopRejectsAlreadyDispatchedNetworkCheck() throws Exception {
        setValidated(true); controller.onNetworkCapabilitiesChanged();
        Task pending = recovery.tasks.get(0);
        controller.stop();
        pending.body.run();
        assertNull(field(controller, "client"));
        assertEquals(10L, field(controller, "activeConnectionId"));
        assertEquals(0, server.getRequestCount());
    }

    @Test public void disabledReconfigureCannotBeResurrectedByOldSignal() throws Exception {
        setValidated(true); controller.onNetworkCapabilitiesChanged();
        Task pending = recovery.tasks.get(0);
        prefs.sprutEnabled.set(false); controller.reconfigure();
        pending.body.run();
        assertNull(field(controller, "client"));
        assertEquals(10L, field(controller, "activeConnectionId"));
        assertEquals(0, server.getRequestCount());
    }

    @Test public void websocketOpeningBeforeDeferredCheckKeepsLiveConnection() throws Exception {
        setValidated(true); controller.onNetworkCapabilitiesChanged();
        release.countDown(); assertTrue(oldOpened.await(3, TimeUnit.SECONDS));
        recovery.tasks.get(0).body.run();
        assertSame(old, field(controller, "client")); assertTrue(old.isOpen());
        assertEquals(10L, field(controller, "activeConnectionId"));
    }

    @Test public void deferredBudgetRecoverySurvivesWithoutAnotherNetworkSignal() throws Exception {
        Object previousResolver = new Object();
        assertTrue(budget.acquire(previousResolver));
        setValidated(true); controller.onNetworkCapabilitiesChanged();
        recovery.tasks.get(0).body.run();
        assertSame(old, field(controller, "client"));
        assertEquals(2, recovery.tasks.size());
        for (int n = 0; n < 20; n++) controller.onNetworkCapabilitiesChanged();
        assertEquals("Repeated signals cannot expand the pending work", 2, recovery.tasks.size());
        budget.release(previousResolver); // Previous resolver actually returned, no network callback.
        recovery.tasks.get(1).body.run();
        assertNotSame(old, field(controller, "client"));
        assertEquals(11L, field(controller, "activeConnectionId"));
        assertNotNull(server.takeRequest(3, TimeUnit.SECONDS));
        recovery.tasks.get(0).body.run();
        recovery.tasks.get(1).body.run();
        assertEquals("Stale callbacks cannot connect again", 11L, field(controller, "activeConnectionId"));
    }

    @Test public void occupiedBudgetWaitIsFiniteAndSignalsDoNotResetItsBudget() throws Exception {
        assertTrue(budget.acquire(new Object()));
        setValidated(true); controller.onNetworkCapabilitiesChanged();
        for (int check = 0; check < 21; check++) {
            assertEquals(check + 1, recovery.tasks.size());
            for (int n = 0; n < 3; n++) controller.onNetworkCapabilitiesChanged();
            recovery.tasks.get(check).body.run();
        }
        assertEquals(21, recovery.tasks.size()); // Initial check + at most 20 retries.
        assertNull(field(controller, "networkRecoveryFuture"));
        assertSame(old, field(controller, "client"));
        assertEquals(0, server.getRequestCount());
    }

    @Test public void lostValidationCancelsBudgetWaitAndDoesNotUseStaleRoute() throws Exception {
        Object previousResolver = new Object();
        assertTrue(budget.acquire(previousResolver));
        setValidated(true); controller.onNetworkCapabilitiesChanged();
        recovery.tasks.get(0).body.run();
        setValidated(false); budget.release(previousResolver);
        recovery.tasks.get(1).body.run();
        assertEquals(2, recovery.tasks.size());
        assertNull(field(controller, "networkRecoveryFuture"));
        assertSame(old, field(controller, "client"));
        assertEquals(0, server.getRequestCount());
    }

    @Test public void stoppedControllerCannotConsumeFreedDeferredBudget() throws Exception {
        Object previousResolver = new Object();
        assertTrue(budget.acquire(previousResolver));
        setValidated(true); controller.onNetworkCapabilitiesChanged();
        recovery.tasks.get(0).body.run();
        controller.stop(); budget.release(previousResolver);
        recovery.tasks.get(1).body.run();
        assertNull(field(controller, "client"));
        assertEquals(10L, field(controller, "activeConnectionId"));
        assertEquals(0, server.getRequestCount());
    }

    @Test public void openedConnectionWinsAgainstDeferredBudgetRecovery() throws Exception {
        Object previousResolver = new Object();
        assertTrue(budget.acquire(previousResolver));
        setValidated(true); controller.onNetworkCapabilitiesChanged();
        recovery.tasks.get(0).body.run();
        release.countDown(); assertTrue(oldOpened.await(3, TimeUnit.SECONDS));
        budget.release(previousResolver);
        recovery.tasks.get(1).body.run();
        assertSame(old, field(controller, "client")); assertTrue(old.isOpen());
        assertEquals(2, recovery.tasks.size());
    }

    @Test public void delayedDefaultChangeDuringStartupNeedsNoConnectivityCallback() throws Exception {
        // The fixture uses an already-blocked real OkHttp lookup. Enter exactly the same
        // hook as the production DNS wrapper. Nothing calls onAvailable/capabilities.
        beginStartupWatch();
        assertEquals(500L, recovery.tasks.get(0).delayMillis);
        recovery.tasks.get(0).body.run();
        assertSame(old, field(controller, "client"));
        assertEquals(1_000L, recovery.tasks.get(1).delayMillis);
        setValidated(true);
        recovery.tasks.get(1).body.run();
        assertNotSame(old, field(controller, "client"));
        assertNotNull(server.takeRequest(3, TimeUnit.SECONDS));
        assertEquals(1L, oldOpened.getCount());
        assertEquals(11L, field(controller, "activeConnectionId"));
    }

    @Test public void wifiSignalAdvancesOneSampleAndFencesAlreadyDispatchedOldTimer() throws Exception {
        beginStartupWatch();
        recovery.tasks.get(0).body.run(); // Routine 1 s check queued on the previous route.
        Task slow = recovery.tasks.get(1);
        setValidated(true);
        for (int n = 0; n < 20; n++) {
            controller.onNetworkAvailable();
            controller.onNetworkCapabilitiesChanged();
        }
        assertEquals(3, recovery.tasks.size());
        assertTrue(slow.isCancelled());
        assertEquals(150L, recovery.tasks.get(2).delayMillis);
        slow.body.run();
        assertSame(old, field(controller, "client"));
        recovery.tasks.get(2).body.run();
        assertNotSame(old, field(controller, "client"));
        assertNotNull(server.takeRequest(3, TimeUnit.SECONDS));
        assertEquals(11L, field(controller, "activeConnectionId"));
        assertEquals(1L, oldOpened.getCount());
    }

    @Test public void dec24DuplicateHintsCannotCutShortBoundWifiRecheck() throws Exception {
        // Both ways a hint could advance a timer are disabled for this one interval.
        set(controller, "canAdvanceDnsCheck", true);
        set(controller, "awaitingDnsValidation", true);
        java.lang.reflect.Method defer = SprutHubController.class.getDeclaredMethod(
                "deferBoundWifiCheckLocked", SprutHubRpcClient.class, long.class, int.class);
        defer.setAccessible(true);
        synchronized (field(controller, "lock")) {
            defer.invoke(controller, old, 7L, 20);
        }
        Task grace = recovery.tasks.get(0);
        assertEquals(2200L, grace.delayMillis);
        for (int i = 0; i < 10; i++) {
            controller.onNetworkAvailable();
            controller.onNetworkCapabilitiesChanged();
        }
        assertFalse(grace.isCancelled());
        assertEquals(1, recovery.tasks.size());
        assertSame(old, field(controller, "client"));
        grace.body.run();
        assertSame(old, field(controller, "client"));
        assertTrue(old.dnsResolving());
    }

    @Test public void validationAfterEarlyAvailabilityAdvancesTheNextSampleOnce() throws Exception {
        beginStartupWatch();
        controller.onNetworkAvailable();
        recovery.tasks.get(1).body.run();
        Task slow = recovery.tasks.get(2);
        assertEquals(1_000L, slow.delayMillis);
        assertSame(old, field(controller, "client"));
        setValidated(true);
        for (int n = 0; n < 20; n++) controller.onNetworkCapabilitiesChanged();
        assertEquals(4, recovery.tasks.size());
        assertTrue(slow.isCancelled());
        assertEquals(150L, recovery.tasks.get(3).delayMillis);
        slow.body.run();
        assertSame(old, field(controller, "client"));
        recovery.tasks.get(3).body.run();
        assertNotSame(old, field(controller, "client"));
        assertEquals(11L, field(controller, "activeConnectionId"));
        assertNotNull(server.takeRequest(3, TimeUnit.SECONDS));
        assertEquals(1L, oldOpened.getCount());
    }

    @Test public void configurationChecksDoNotRequireKeystoreOrExposeThePassword() throws Exception {
        java.lang.reflect.Method signature = SprutHubController.class.getDeclaredMethod("settingsSignature");
        java.lang.reflect.Method configured = SprutHubController.class.getDeclaredMethod("isConfigured");
        signature.setAccessible(true);
        configured.setAccessible(true);
        String before = (String) signature.invoke(controller);
        assertFalse(before.contains("fixture-password"));
        assertTrue((Boolean) configured.invoke(controller));
        keys.erase(); // Reading the old envelope now fails; UI checks must not try.
        assertEquals(before, signature.invoke(controller));
        assertTrue((Boolean) configured.invoke(controller));
        Preferences other = new Preferences(RuntimeEnvironment.getApplication());
        other.sprutPassword.set("replacement");
        assertNotEquals(before, signature.invoke(controller));
        other.sprutPassword.set("");
        assertFalse((Boolean) configured.invoke(controller));
    }

    @Test public void earlyHintCannotInventValidationOrResetAnOccupiedResolverBudget() throws Exception {
        beginStartupWatch();
        controller.onNetworkAvailable();
        recovery.tasks.get(1).body.run();
        assertSame(old, field(controller, "client"));
        assertEquals(0, server.getRequestCount());
        assertTrue(budget.acquire(new Object()));
        setValidated(true);
        for (int n = 3; n <= 23; n++) {
            controller.onNetworkCapabilitiesChanged();
            assertEquals(n + 1, recovery.tasks.size());
            recovery.tasks.get(n).body.run();
        }
        assertNull(field(controller, "networkRecoveryFuture"));
        assertSame(old, field(controller, "client"));
        assertEquals(0, server.getRequestCount());
    }

    @Test public void freshWifiFailureHasOneShorterTimerWithoutResettingRetryCount() throws Exception {
        setValidated(true);
        set(controller, "reconnectAttempt", 3); // 10s +/- jitter on the previous network.
        SprutDnsRecovery.Route wifi = new SprutDnsRecovery.Route(true, defaultNetwork, true);
        assertTrue(old.cancelDnsForNetwork(wifi));
        release.countDown();
        set(controller, "client", null);
        java.lang.reflect.Method schedule = SprutHubController.class.getDeclaredMethod(
                "scheduleReconnect", long.class, SprutDnsRecovery.Route.class, SprutDnsRecovery.Route.class);
        schedule.setAccessible(true);
        schedule.invoke(controller, 7L, wifi, wifi);
        assertEquals(4, field(controller, "reconnectAttempt"));
        assertEquals(2_500L, recovery.tasks.get(0).delayMillis);
        recovery.tasks.get(1).body.run(); // No second improvement.
        assertNull(field(controller, "client"));
        recovery.tasks.get(0).body.run();
        recovery.tasks.get(0).body.run();
        assertNotNull(server.takeRequest(3, TimeUnit.SECONDS));
        assertEquals(11L, field(controller, "activeConnectionId"));
    }

    @Test public void unchangedNetworkStartupWatchIsFiniteAndLeavesResolverAuthority() throws Exception {
        beginStartupWatch();
        for (int n = 0; n < 25; n++) {
            assertEquals(n + 1, recovery.tasks.size());
            recovery.tasks.get(n).body.run();
        }
        assertEquals(25, recovery.tasks.size());
        assertNull(field(controller, "networkRecoveryFuture"));
        assertTrue(old.dnsResolving());
        release.countDown();
        assertTrue(oldOpened.await(3, TimeUnit.SECONDS));
        assertSame(old, field(controller, "client"));
    }

    private void beginStartupWatch() throws Exception {
        java.lang.reflect.Method start = SprutHubController.class.getDeclaredMethod(
                "watchLookup", SprutHubRpcClient.class, long.class);
        start.setAccessible(true);
        start.invoke(controller, old, 7L);
    }

    @Test public void pendingDnsRetryRequiresRealImprovementEvenWithDuplicateHints() throws Exception {
        setValidated(true);
        scheduleFailure(new SprutDnsRecovery.Route(true, defaultNetwork, true, true, null));
        Task retry = recovery.tasks.get(0), monitor = recovery.tasks.get(1);
        assertEquals(5_000L, retry.delayMillis);
        assertEquals(200L, monitor.delayMillis);
        for (int i = 0; i < 10; i++) {
            controller.onNetworkAvailable();
            controller.onNetworkCapabilitiesChanged();
            monitor.body.run();
        }
        assertEquals(2, recovery.tasks.size());
        assertNull(field(controller, "client"));
        assertEquals(0, server.getRequestCount());
        retry.body.run();
        assertTrue(monitor.isCancelled());
        assertNotNull(server.takeRequest(3, TimeUnit.SECONDS));
        monitor.body.run();
        retry.body.run();
        assertEquals(11L, field(controller, "activeConnectionId"));
    }

    @Test public void actualWifiReturnAdvancesFailedEthernetExactlyOnce() throws Exception {
        scheduleFailure(new SprutDnsRecovery.Route(true, "wired", true, true, null));
        Task retry = recovery.tasks.get(0), monitor = recovery.tasks.get(1);
        monitor.body.run(); // New network not validated yet.
        assertNull(field(controller, "client"));
        setValidated(true);
        monitor.body.run();
        assertTrue(retry.isCancelled());
        assertTrue(monitor.isCancelled());
        assertNotNull(server.takeRequest(3, TimeUnit.SECONDS));
        retry.body.run();
        monitor.body.run();
        assertEquals(11L, field(controller, "activeConnectionId"));
    }

    private static SprutCloudTransport.Endpoint binding(boolean alternate) {
        return new SprutCloudTransport.Endpoint() {
            public List<InetAddress> lookup(String host) {
                return Collections.singletonList(InetAddress.getLoopbackAddress());
            }
            public java.net.Socket socket() { throw new AssertionError("unwanted socket"); }
            public boolean gone() { return true; }
            public boolean alternate() { return alternate; }
        };
    }

    @Test public void alternateWifiTransportLossWaitsForValidationThenOpensOnlyOnce() throws Exception {
        release.countDown();
        assertTrue(oldOpened.await(3, TimeUnit.SECONDS));
        assertNotNull(server.takeRequest(3, TimeUnit.SECONDS));
        // Simulate the network binding independently of the real loopback WebSocket.
        SprutDnsRecovery.Route wifi = new SprutDnsRecovery.Route(true, defaultNetwork, true,
                false, null, binding(true));
        SprutDnsRecovery wifiDns = new SprutDnsRecovery(() -> wifi);
        SprutCloudTransport transport = new SprutCloudTransport(wifiDns,
                host -> { throw new AssertionError("unwanted DNS"); }, ignored -> { });
        wifiDns.observe(transport).lookup("fixture.invalid");
        set(old, "cloudTransport", transport);
        set(controller, "cloudPolicy", new SprutCloudTransport.Policy());

        // Leave a real retired resolver in the process-wide retirement slot.
        SprutDnsRecovery.Route wired = new SprutDnsRecovery.Route(true, "wired", true,
                true, null, binding(false));
        SprutDnsRecovery previous = new SprutDnsRecovery(() -> wired);
        CountDownLatch blocked = new CountDownLatch(1), drain = new CountDownLatch(1);
        ExecutorService worker = Executors.newSingleThreadExecutor();
        Future<?> stale = worker.submit(() -> previous.observe(host -> {
            blocked.countDown();
            try { assertTrue(drain.await(10, TimeUnit.SECONDS)); }
            catch (InterruptedException e) { throw new AssertionError(e); }
            return Collections.singletonList(InetAddress.getLoopbackAddress());
        }).lookup("fixture.invalid"));
        try {
            assertTrue(blocked.await(2, TimeUnit.SECONDS));
            assertTrue(previous.retireIfNetworkImproved(wifi));
            assertSame(wired, SprutDnsRecovery.drainingEthernet());
            recovery.expectedWatchPeriod = 250L;
            java.lang.reflect.Method fail = SprutHubController.class.getDeclaredMethod(
                    "failCurrentSession", SprutHubRpcClient.class, long.class, Throwable.class);
            fail.setAccessible(true);
            fail.invoke(controller, old, 7L, new SprutTransportLoss());
            assertEquals(2, recovery.tasks.size());
            Task retry = recovery.tasks.get(0), monitor = recovery.tasks.get(1);
            assertEquals(12_000L, retry.delayMillis);
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(2));
            controller.onNetworkAvailable();
            monitor.body.run();
            assertNull(field(controller, "client"));
            assertFalse(retry.isCancelled());
            assertEquals(1, server.getRequestCount());

            setValidated(true);
            monitor.body.run();
            assertTrue(retry.isCancelled());
            assertTrue(monitor.isCancelled());
            assertNotNull(server.takeRequest(3, TimeUnit.SECONDS));
            retry.body.run();
            monitor.body.run();
            assertEquals(11L, field(controller, "activeConnectionId"));
            assertEquals(2, server.getRequestCount());
        } finally {
            drain.countDown();
            worker.shutdown();
            assertTrue(worker.awaitTermination(3, TimeUnit.SECONDS));
        }
        assertTrue(assertThrows(ExecutionException.class, stale::get).getCause()
                instanceof java.net.UnknownHostException);
    }

    @Test public void pausedFailedDnsRetryCannotRestartEvenOnReadyRoute() throws Exception {
        scheduleFailure(new SprutDnsRecovery.Route(true, "wired", true, true, null));
        Task retry = recovery.tasks.get(0), monitor = recovery.tasks.get(1);
        controller.pauseForAutomaticLifecycle();
        setValidated(true);
        monitor.body.run();
        retry.body.run();
        assertTrue(monitor.isCancelled());
        assertNull(field(controller, "client"));
        assertEquals(10L, field(controller, "activeConnectionId"));
        assertEquals(0, server.getRequestCount());
    }

    private void scheduleFailure(SprutDnsRecovery.Route route) throws Exception {
        assertTrue(old.cancelDnsForNetwork(new SprutDnsRecovery.Route(true, "wifi", true)));
        release.countDown();
        set(controller, "client", null);
        java.lang.reflect.Method schedule = SprutHubController.class.getDeclaredMethod(
                "scheduleReconnect", long.class, SprutDnsRecovery.Route.class);
        schedule.setAccessible(true);
        schedule.invoke(controller, 7L, route);
        assertEquals(2, recovery.tasks.size());
    }

    private void setValidated(boolean validated) {
        NetworkCapabilities caps = new NetworkCapabilities();
        ReflectionHelpers.callInstanceMethod(caps, "addCapability", ClassParameter.from(int.class,
                NetworkCapabilities.NET_CAPABILITY_INTERNET));
        if (validated) ReflectionHelpers.callInstanceMethod(caps, "addCapability", ClassParameter.from(int.class,
                NetworkCapabilities.NET_CAPABILITY_VALIDATED));
        networkShadow.setNetworkCapabilities(defaultNetwork, caps);
    }

    private static Object field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(target);
    }
    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name); f.setAccessible(true); f.set(target, value);
    }
    private static final class ManualScheduler extends ScheduledThreadPoolExecutor {
        final List<Task> tasks = new CopyOnWriteArrayList<>();
        long expectedWatchPeriod = 1_000L;
        ManualScheduler() { super(1); }
        @Override public ScheduledFuture<?> schedule(Runnable command, long delay, TimeUnit unit) {
            Task task = new Task(command, unit.toMillis(delay)); tasks.add(task); return task;
        }
        @Override public ScheduledFuture<?> scheduleWithFixedDelay(Runnable command, long initial,
                                                                    long period, TimeUnit unit) {
            assertEquals(expectedWatchPeriod, unit.toMillis(period));
            return schedule(command, initial, unit);
        }
    }
    private static final class Task extends FutureTask<Void> implements ScheduledFuture<Void> {
        final Runnable body;
        final long delayMillis;
        Task(Runnable body, long delayMillis) {
            super(body, null); this.body = body; this.delayMillis = delayMillis;
        }
        public long getDelay(TimeUnit unit) { return unit.convert(delayMillis, TimeUnit.MILLISECONDS); }
        public int compareTo(Delayed other) { return 0; }
    }
}
