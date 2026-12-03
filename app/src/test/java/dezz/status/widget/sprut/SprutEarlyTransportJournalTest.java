/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import android.app.Application;
import android.content.Context;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.diagnostics.DiagnosticJournal.RecordingState;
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
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import static org.junit.Assert.*;

/** Actual RPC defaults and actual journal queue, including opening before preferences exist. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class SprutEarlyTransportJournalTest {
    private Context context;

    @Before public void pendingPreferences() throws Exception {
        context = RuntimeEnvironment.getApplication();
        DiagnosticJournal.initializeEarly(context);
        DiagnosticJournal.initialize(context, false);
        assertTrue(DiagnosticJournal.awaitPendingWrites());
        DiagnosticJournal.clear();
        Field read = DiagnosticJournal.class.getDeclaredField("initialPreferencesRead");
        read.setAccessible(true);
        read.setBoolean(null, false); // Simulate a fresh process before deferred prefs init.
        assertEquals(RecordingState.PENDING, DiagnosticJournal.recordingState());
    }

    @After public void cleanup() {
        DiagnosticJournal.initialize(context, false);
        DiagnosticJournal.awaitPendingWrites();
        DiagnosticJournal.clear();
    }

    @Test public void openingBeforePreferencesFlushesAllBoundariesOnlyWhenEnabled() throws Exception {
        openEarly();
        assertTrue(transportEntries().isEmpty());
        DiagnosticJournal.initialize(context, true);
        assertEquals(RecordingState.ENABLED, DiagnosticJournal.recordingState());
        assertTrue(DiagnosticJournal.awaitPendingWrites());
        List<DiagnosticJournal.Entry> entries = transportEntries();
        String text = entries.stream().map(entry -> entry.message).collect(Collectors.joining("\n"));
        for (String stage : new String[]{"enqueued", "worker_started", "dns_start", "dns_complete", "websocket_open"})
            assertTrue(text, text.contains("stage=" + stage));
        assertTrue(text, text.contains("dns_attempt=1"));
        assertTrue(text, text.contains("http_status=101"));
        assertTrue(text, text.contains("recording_state=pending"));
        assertTrue(text, text.contains("network_state=pending_opt_in"));
        assertFalse(text.contains("localhost"));
        assertTrue(entries.size() <= 24);
    }

    @Test public void disabledPreferencesDiscardPendingTraceAndNeverReplayItOnLaterOptIn() throws Exception {
        openEarly();
        DiagnosticJournal.initialize(context, false);
        assertEquals(RecordingState.DISABLED, DiagnosticJournal.recordingState());
        assertTrue(DiagnosticJournal.awaitPendingWrites());
        assertTrue(transportEntries().isEmpty());
        DiagnosticJournal.initialize(context, true);
        assertTrue(DiagnosticJournal.awaitPendingWrites());
        assertTrue(transportEntries().isEmpty());
    }

    private void openEarly() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
                @Override public void onClosing(WebSocket socket, int code, String reason) { socket.close(code, reason); }
            }));
            server.start();
            CountDownLatch opened = new CountDownLatch(1);
            String url = server.url("/spruthub").newBuilder().host("localhost").build()
                    .toString().replace("http://", "ws://");
            try (SprutHubRpcClient client = new SprutHubRpcClient(url, "fixture", new SprutHubRpcClient.Listener() {
                public void onOpen() { opened.countDown(); }
                public void onEvent(JSONObject event) { }
                public void onDisconnected(String detail) { }
            })) {
                client.connect();
                assertTrue(opened.await(5, TimeUnit.SECONDS));
                assertTrue(client.isOpen());
                assertEquals(1, server.getRequestCount());
            }
        }
    }

    private static List<DiagnosticJournal.Entry> transportEntries() {
        return DiagnosticJournal.read().stream().filter(entry -> entry.component.equals("spruthub.session")
                && entry.message.contains("scope=transport")).collect(Collectors.toList());
    }
}
