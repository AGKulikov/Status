/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import dezz.status.widget.diagnostics.DiagnosticJournal.RecordingState;
import okhttp3.Dns;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.json.JSONObject;
import org.junit.Test;
import java.net.InetAddress;
import java.util.Collections;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

/** Actual OkHttp clients: a retired lookup cannot subsequently open/authenticate a stale socket. */
public class SprutDnsRecoverySocketTest {
    @Test public void newSocketOpensWhileRetiredLookupIsBlockedAndLateResultCannotOpen() throws Exception {
        MockWebServer server = new MockWebServer();
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        CountDownLatch returned = new CountDownLatch(1), opened = new CountDownLatch(1);
        AtomicInteger oldCallbacks = new AtomicInteger();
        server.enqueue(upgrade()); server.start();
        String url = server.url("/spruthub").newBuilder().host("localhost").build().toString()
                .replace("http://", "ws://");
        SprutDnsRecovery.Budget budget = new SprutDnsRecovery.Budget();
        SprutHubRpcClient old = client(url, new SprutDnsRecovery(() -> ready("old"), budget), host -> {
            entered.countDown();
            try {
                if (!release.await(5, TimeUnit.SECONDS)) throw new AssertionError("resolver fixture stuck");
                return Collections.singletonList(InetAddress.getByAddress(new byte[]{127, 0, 0, 1}));
            } catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
            finally { returned.countDown(); }
        }, oldCallbacks::incrementAndGet, oldCallbacks::incrementAndGet);
        SprutHubRpcClient next = client(url, new SprutDnsRecovery(() -> ready("new"), budget),
                Dns.SYSTEM, opened::countDown, () -> { });
        try {
            old.connect(); assertTrue(entered.await(2, TimeUnit.SECONDS));
            assertFalse(old.cancelDnsForNetwork(ready("old")));
            assertTrue(old.cancelDnsForNetwork(ready("new")));
            assertFalse(old.cancelDnsForNetwork(ready("third")));
            next.connect(); assertTrue(opened.await(3, TimeUnit.SECONDS));
            assertFalse("Opened client must never be replayed", next.cancelDnsForNetwork(ready("third")));
            assertEquals(0, oldCallbacks.get());
            release.countDown(); assertTrue(returned.await(2, TimeUnit.SECONDS));
            // Draining OkHttp proves its late failure/onOpen callback, not a guessed sleep.
            okhttp3.OkHttpClient transport = transport(old);
            assertTrue(transport.dispatcher().executorService().awaitTermination(3, TimeUnit.SECONDS));
            assertEquals(0, oldCallbacks.get());
            assertEquals(1, server.getRequestCount());
            assertTrue(next.isOpen());
        } finally { release.countDown(); old.close(); next.close(); server.shutdown(); }
    }

    @Test public void closedOrNeverStartedClientDoesNotAcquireRecoveryPermit() throws Exception {
        SprutHubRpcClient client = client("ws://localhost:9/spruthub",
                new SprutDnsRecovery(() -> ready("A")), Dns.SYSTEM, () -> { }, () -> { });
        assertFalse(client.cancelDnsForNetwork(ready("B")));
        client.close();
        assertFalse(client.cancelDnsForNetwork(ready("B")));
    }

    @Test public void throwingCancelStillClosesResourcesAndRevokesLateLookupAuthority() throws Exception {
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        SprutHubRpcClient client = client("ws://localhost:9/spruthub",
                new SprutDnsRecovery(() -> ready("A")), host -> {
                    entered.countDown();
                    try { if (!release.await(5, TimeUnit.SECONDS)) throw new AssertionError("fixture stuck"); }
                    catch (InterruptedException error) { throw new AssertionError(error); }
                    return Collections.singletonList(InetAddress.getLoopbackAddress());
                }, () -> { throw new AssertionError("retired client opened"); }, () -> { });
        try {
            client.connect(); assertTrue(entered.await(2, TimeUnit.SECONDS));
            java.lang.reflect.Field socket = SprutHubRpcClient.class.getDeclaredField("socket");
            socket.setAccessible(true);
            socket.set(client, new WebSocket() {
                public okhttp3.Request request() { return new okhttp3.Request.Builder().url("http://localhost/").build(); }
                public long queueSize() { return 0; }
                public boolean send(String text) { return false; }
                public boolean send(okio.ByteString bytes) { return false; }
                public boolean close(int code, String reason) { return false; }
                public void cancel() { throw new IllegalStateException("fixture cancel failure"); }
            });
            assertTrue(client.cancelDnsForNetwork(ready("B")));
            assertNull(socket.get(client));
            assertTrue(transport(client).dispatcher().executorService().isShutdown());
            release.countDown();
            assertTrue(transport(client).dispatcher().executorService().awaitTermination(3, TimeUnit.SECONDS));
            assertFalse(client.isOpen());
        } finally { release.countDown(); client.close(); }
    }

    private static SprutHubRpcClient client(String url, SprutDnsRecovery recovery, Dns dns,
                                            Runnable open, Runnable disconnect) {
        return new SprutHubRpcClient(url, "fixture", new SprutHubRpcClient.Listener() {
            public void onOpen() { open.run(); }
            public void onEvent(JSONObject event) { }
            public void onDisconnected(String detail) { disconnect.run(); }
        }, new SprutTransportTrace(1, 1, () -> TimeUnit.NANOSECONDS.toMillis(System.nanoTime()),
                () -> RecordingState.DISABLED, () -> { throw new AssertionError("debug is disabled"); },
                ignored -> { throw new AssertionError("debug is disabled"); }), recovery, dns);
    }

    private static MockResponse upgrade() {
        return new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
            public void onClosing(WebSocket socket, int code, String reason) { socket.close(code, reason); }
        });
    }

    private static SprutDnsRecovery.Route ready(Object id) {
        return new SprutDnsRecovery.Route(true, id, true);
    }

    private static okhttp3.OkHttpClient transport(SprutHubRpcClient client) throws Exception {
        java.lang.reflect.Field field = SprutHubRpcClient.class.getDeclaredField("http");
        field.setAccessible(true); return (okhttp3.OkHttpClient) field.get(client);
    }
}
