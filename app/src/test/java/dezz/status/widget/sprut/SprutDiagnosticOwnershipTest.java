/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import android.app.Application;
import android.content.Context;
import android.os.SystemClock;
import dezz.status.widget.diagnostics.CausalDiagnostics;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.diagnostics.MainThreadWatchdog;
import okhttp3.Dns;
import okhttp3.OkHttpClient;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.net.InetAddress;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import static org.junit.Assert.*;

/** Real transport callbacks and the production journal observer; all addresses/data are fixtures. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
public class SprutDiagnosticOwnershipTest {
    private Context context;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        DiagnosticJournal.initializeEarly(context);
        DiagnosticJournal.setEnabled(context, false);
        DiagnosticJournal.initialize(context, true);
        DiagnosticJournal.setEnabled(context, true);
        MainThreadWatchdog.setEnabled(false);
        DiagnosticJournal.clear();
    }

    @After public void tearDown() {
        DiagnosticJournal.awaitPendingWrites();
        DiagnosticJournal.setEnabled(context, false);
    }

    @Test public void retiredDnsFailureAfterNewOnlineIsHistoryOnly() throws Exception {
        MockWebServer server = new MockWebServer();
        server.enqueue(upgrade()); server.start();
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        CountDownLatch opened = new CountDownLatch(1);
        AtomicInteger retiredCallbacks = new AtomicInteger();
        SprutDnsRecovery.Budget budget = new SprutDnsRecovery.Budget();
        SprutHubRpcClient old = client(url(server), 1, new SprutDnsRecovery(() -> ready("old"), budget), host -> {
            entered.countDown(); await(release);
            return Collections.singletonList(InetAddress.getByAddress(new byte[]{127, 0, 0, 1}));
        }, retiredCallbacks::incrementAndGet, retiredCallbacks::incrementAndGet, journal());
        SprutHubRpcClient next = client(url(server), 2, new SprutDnsRecovery(() -> ready("new"), budget),
                Dns.SYSTEM, () -> { online(2); opened.countDown(); }, () -> { }, journal());
        try {
            old.connect(); assertTrue(entered.await(3, TimeUnit.SECONDS));
            assertTrue(old.cancelDnsForNetwork(ready("new")));
            assertTrue(state().contains("stage=dns_retired"));
            next.connect(); assertTrue(opened.await(3, TimeUnit.SECONDS));
            release.countDown();
            assertTrue(transport(old).dispatcher().executorService().awaitTermination(3, TimeUnit.SECONDS));
            assertEquals(0, retiredCallbacks.get()); assertTrue(next.isOpen());
            assertTrue(state(), state().contains("connection_id=2, stage=ONLINE"));
            assertFalse(state(), state().contains("websocket_failed"));
            assertHistory(1, "websocket_failed", false);
            old.close(); assertTrue(state().contains("stage=ONLINE"));
            next.close(); assertTrue(state(), state().contains("stage=closed"));
        } finally { release.countDown(); old.close(); next.close(); server.shutdown(); }
    }

    @Test public void failureAlreadyInsideSinkCannotOverwriteConcurrentTakeover() throws Exception {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse().setResponseCode(503)); server.enqueue(upgrade()); server.start();
        CountDownLatch failureInSink = new CountDownLatch(1), releaseFailure = new CountDownLatch(1);
        CountDownLatch oldDisconnected = new CountDownLatch(1), opened = new CountDownLatch(1);
        Consumer<String> delayed = text -> {
            if (text.contains("stage=websocket_failed")) { failureInSink.countDown(); await(releaseFailure); }
            journal().accept(text);
        };
        SprutHubRpcClient old = client(url(server), 3, new SprutDnsRecovery(() -> ready("same")), Dns.SYSTEM,
                () -> fail("rejected handshake opened"), oldDisconnected::countDown, delayed);
        SprutHubRpcClient next = client(url(server), 4, new SprutDnsRecovery(() -> ready("same")), Dns.SYSTEM,
                () -> { online(4); opened.countDown(); }, () -> { }, journal());
        try {
            old.connect(); assertTrue(failureInSink.await(3, TimeUnit.SECONDS));
            // The failure was valid when its callback began; ownership changes before observation.
            next.connect(); assertTrue(opened.await(3, TimeUnit.SECONDS));
            releaseFailure.countDown(); assertTrue(oldDisconnected.await(3, TimeUnit.SECONDS));
            assertTrue(state(), state().contains("connection_id=4, stage=ONLINE"));
            assertHistory(3, "websocket_failed", false);
            old.close(); assertTrue(state(), state().contains("stage=ONLINE"));
            next.disconnect(); assertTrue(state(), state().contains("stage=disconnected"));
        } finally { releaseFailure.countDown(); old.close(); next.close(); server.shutdown(); }
    }

    @Test public void currentFailureStillUpdatesSummaryAndControllerCallback() throws Exception {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse().setResponseCode(503)); server.start();
        CountDownLatch failed = new CountDownLatch(1);
        SprutHubRpcClient active = client(url(server), 5, new SprutDnsRecovery(() -> ready("same")), Dns.SYSTEM,
                () -> fail("rejected handshake opened"), failed::countDown, journal());
        try {
            active.connect(); assertTrue(failed.await(3, TimeUnit.SECONDS));
            assertTrue(state(), state().contains("connection_id=5"));
            assertTrue(state(), state().contains("stage=websocket_failed"));
            assertTrue(state(), state().contains("owner_current=true"));
            assertFalse(active.isOpen()); assertHistory(5, "websocket_failed", true);
        } finally { active.close(); server.shutdown(); }
    }

    @Test public void capturedAuthSnapshotAndCacheSinksRemainHistoricalAfterTakeover() throws Exception {
        MockWebServer server = new MockWebServer();
        server.enqueue(upgrade()); server.enqueue(upgrade()); server.start();
        CountDownLatch oldOpen = new CountDownLatch(1), nextOpen = new CountDownLatch(1);
        SprutHubRpcClient old = client(url(server), 6, new SprutDnsRecovery(() -> ready("same")), Dns.SYSTEM,
                oldOpen::countDown, () -> { }, journal());
        SprutHubRpcClient next = client(url(server), 7, new SprutDnsRecovery(() -> ready("same")), Dns.SYSTEM,
                () -> { online(7); nextOpen.countDown(); }, () -> { }, journal());
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            old.connect(); assertTrue(oldOpen.await(3, TimeUnit.SECONDS));
            Consumer<String> captured = old.diagnosticSink();
            Consumer<String> warning = old.diagnosticSink(DiagnosticJournal.Level.WARN);
            SprutAuthAttempt auth = new SprutAuthAttempt(6, 1, SystemClock::elapsedRealtime, captured, () -> { });
            SprutPhaseTrace snapshot = new SprutPhaseTrace(1, 10, SystemClock::elapsedRealtime, captured);
            SprutPhaseTrace cache = new SprutPhaseTrace(1, 10, SystemClock::elapsedRealtime, captured, SprutPhaseTrace.Scope.CACHE);
            CompletableFuture<Void> authFuture = new CompletableFuture<>();
            CompletableFuture<Void> snapshotFuture = new CompletableFuture<>();
            CompletableFuture<String> cacheFuture = new CompletableFuture<>();
            authFuture.whenComplete((ignored, failure) -> auth.fail(new IOException("fixture"), "fixture_failed"));
            snapshotFuture.whenComplete((ignored, failure) -> snapshot.mark("complete", "outcome=failed"));
            cacheFuture.thenAccept(outcome -> cache.mark("stale", "outcome=" + outcome));
            next.connect(); assertTrue(nextOpen.await(3, TimeUnit.SECONDS));
            worker.submit(() -> authFuture.completeExceptionally(new IOException("fixture"))).get(3, TimeUnit.SECONDS);
            assertTrue(state(), state().contains("connection_id=7, stage=ONLINE"));
            assertTrue(auth.result.isCompletedExceptionally());
            old.close();
            worker.submit(() -> snapshotFuture.completeExceptionally(new IOException("fixture"))).get(3, TimeUnit.SECONDS);
            worker.submit(() -> cacheFuture.complete("stale")).get(3, TimeUnit.SECONDS);
            worker.submit(() -> warning.accept("stage=old_advisory_warning")).get(3, TimeUnit.SECONDS);
            assertTrue(state(), state().contains("connection_id=7, stage=ONLINE"));
            String history = CausalDiagnostics.snapshot();
            assertTrue(history, history.contains("auth_id=6"));
            assertTrue(history, history.contains("scope=snapshot, generation=1, snapshot=10, stage=complete"));
            assertTrue(history, history.contains("scope=cache, generation=1, snapshot=10, stage=stale"));
            assertTrue(DiagnosticJournal.awaitPendingWrites());
            String journal = DiagnosticJournal.tailText(1000);
            assertTrue(journal.contains("outcome=fixture_failed"));
            assertTrue(journal.contains("stage=old_advisory_warning"));
            assertTrue(journal.contains("scope=cache, generation=1, snapshot=10, stage=stale"));
        } finally { worker.shutdownNow(); old.close(); next.close(); server.shutdown(); }
    }

    @Test public void liveClientResumesFreshDiagnosticsAndCloseAfterDebugToggle() throws Exception {
        MockWebServer server = new MockWebServer(); server.enqueue(upgrade()); server.start();
        CountDownLatch opened = new CountDownLatch(1);
        SprutHubRpcClient active = client(url(server), 8, new SprutDnsRecovery(() -> ready("same")), Dns.SYSTEM,
                opened::countDown, () -> { }, journal());
        try {
            active.connect(); assertTrue(opened.await(3, TimeUnit.SECONDS));
            Consumer<String> captured = active.diagnosticSink();
            DiagnosticJournal.setEnabled(context, false);
            captured.accept("stage=disabled_sample");
            DiagnosticJournal.setEnabled(context, true); MainThreadWatchdog.setEnabled(false);
            captured.accept("scope=snapshot, stage=fresh_after_toggle");
            assertTrue(active.isOpen());
            assertTrue(state(), state().contains("stage=fresh_after_toggle"));
            assertTrue(state(), state().contains("owner_current=true"));
            active.close(); assertTrue(state(), state().contains("stage=closed"));
            assertTrue(DiagnosticJournal.awaitPendingWrites());
            assertFalse(DiagnosticJournal.tailText(1000).contains("stage=disabled_sample"));
        } finally { active.close(); server.shutdown(); }
    }

    private static SprutHubRpcClient client(String url, long id, SprutDnsRecovery recovery, Dns dns,
                                            Runnable open, Runnable disconnected, Consumer<String> sink) {
        return new SprutHubRpcClient(url, "fixture", new SprutHubRpcClient.Listener() {
            public void onOpen() { open.run(); }
            public void onEvent(JSONObject event) { }
            public void onDisconnected(String detail) { disconnected.run(); }
        }, new SprutTransportTrace(1, id, SystemClock::elapsedRealtime, DiagnosticJournal::recordingState,
                () -> "network_state=fixture", sink), recovery, dns);
    }
    private static Consumer<String> journal() { return text -> DiagnosticJournal.info("spruthub.session", text); }
    private static void online(long id) { journal().accept("scope=session, generation=1, connection_id=" + id + ", stage=ONLINE"); }
    private static String state() {
        for (String line : CausalDiagnostics.snapshot().split("\n"))
            if (line.startsWith("STATE spruthub.session ")) return line;
        return "";
    }
    private static void assertHistory(long id, String stage, boolean current) {
        assertTrue(DiagnosticJournal.awaitPendingWrites());
        boolean journal = false, history = false;
        for (DiagnosticJournal.Entry event : DiagnosticJournal.read()) {
            if (event.component.equals("spruthub.session") && event.message.contains("connection_id=" + id + ",")
                    && event.message.contains("stage=" + stage)) journal = true;
        }
        for (String line : CausalDiagnostics.snapshot().split("\n")) {
            if (line.startsWith("RECENT ") && line.contains("connection_id=" + id + ",")
                    && line.contains("stage=" + stage) && line.contains("owner_current=" + current)) history = true;
        }
        assertTrue("original journal event retained", journal);
        assertTrue("bounded history retains owner classification", history);
    }
    private static MockResponse upgrade() {
        return new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
            public void onClosing(WebSocket socket, int code, String reason) { socket.close(code, reason); }
        });
    }
    private static String url(MockWebServer server) {
        return server.url("/spruthub").newBuilder().host("localhost").build().toString().replace("http://", "ws://");
    }
    private static SprutDnsRecovery.Route ready(String name) { return new SprutDnsRecovery.Route(true, name, true); }
    private static OkHttpClient transport(SprutHubRpcClient client) throws Exception {
        java.lang.reflect.Field field = SprutHubRpcClient.class.getDeclaredField("http");
        field.setAccessible(true); return (OkHttpClient) field.get(client);
    }
    private static void await(CountDownLatch latch) {
        try { if (!latch.await(5, TimeUnit.SECONDS)) throw new AssertionError("fixture release timed out"); }
        catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
    }
}
