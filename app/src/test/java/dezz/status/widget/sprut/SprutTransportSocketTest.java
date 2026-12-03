/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.json.JSONObject;
import org.junit.Test;
import dezz.status.widget.diagnostics.DiagnosticJournal.RecordingState;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import static org.junit.Assert.*;

public final class SprutTransportSocketTest {
    @Test public void realWebSocketReportsDnsAndUpgradeWithoutEventListener() throws Exception {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
            @Override public void onClosing(WebSocket socket, int code, String reason) {
                socket.close(code, reason);
            }
        }));
        server.start();
        List<String> events = new CopyOnWriteArrayList<>();
        List<String> sampleThreads = new CopyOnWriteArrayList<>();
        CountDownLatch opened = new CountDownLatch(1);
        AtomicInteger disconnects = new AtomicInteger();
        SprutTransportTrace trace = new SprutTransportTrace(5, 9,
                () -> TimeUnit.NANOSECONDS.toMillis(System.nanoTime()), () -> RecordingState.ENABLED,
                () -> { sampleThreads.add(Thread.currentThread().getName()); return "network_state=unknown"; },
                events::add);
        String caller = Thread.currentThread().getName();
        String url = server.url("/spruthub").newBuilder().host("localhost").build().toString()
                .replace("http://", "ws://");
        SprutHubRpcClient client = new SprutHubRpcClient(url, "test-client", new SprutHubRpcClient.Listener() {
            @Override public void onOpen() { opened.countDown(); }
            @Override public void onEvent(JSONObject event) { }
            @Override public void onDisconnected(String detail) { disconnects.incrementAndGet(); }
        }, trace);
        try {
            client.connect();
            assertTrue("WebSocket open", opened.await(5, TimeUnit.SECONDS));
            assertTrue(client.isOpen());
            assertEquals(0, disconnects.get());
            String joined = String.join("\n", events);
            assertTrue(joined, joined.contains("stage=worker_started"));
            assertTrue(joined, joined.contains("stage=dns_start"));
            assertTrue(joined, joined.contains("stage=dns_complete"));
            assertTrue(joined, joined.contains("stage=websocket_open"));
            assertTrue(joined, joined.contains("http_status=101"));
            assertFalse(joined.contains("localhost"));
            assertFalse(sampleThreads.isEmpty());
            for (String thread : sampleThreads) assertNotEquals(caller, thread);
            assertEquals(1, server.getRequestCount());
        } finally { client.close(); server.close(); }
    }

    @Test public void upgradeRejectionIsRecordedWithoutServerPayload() throws Exception {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse().setResponseCode(503).setBody("private server payload"));
        server.start();
        List<String> events = new CopyOnWriteArrayList<>();
        CountDownLatch failed = new CountDownLatch(1);
        SprutTransportTrace trace = new SprutTransportTrace(5, 10,
                () -> TimeUnit.NANOSECONDS.toMillis(System.nanoTime()), () -> RecordingState.ENABLED,
                () -> "network_state=unknown", events::add);
        SprutHubRpcClient client = new SprutHubRpcClient(server.url("/spruthub").toString()
                .replace("http://", "ws://"), "test-client",
                new SprutHubRpcClient.Listener() {
                    @Override public void onOpen() { }
                    @Override public void onEvent(JSONObject event) { }
                    @Override public void onDisconnected(String detail) { failed.countDown(); }
                }, trace);
        try {
            client.connect();
            assertTrue(failed.await(5, TimeUnit.SECONDS));
            assertFalse(client.isOpen());
            String joined = String.join("\n", events);
            assertTrue(joined, joined.contains("stage=websocket_failed"));
            assertTrue(joined, joined.contains("http_status=503"));
            assertFalse(joined.contains("private server payload"));
        } finally { client.close(); server.close(); }
    }
}
