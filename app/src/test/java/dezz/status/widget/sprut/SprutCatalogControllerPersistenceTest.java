/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import android.app.Application;
import android.util.AtomicFile;
import dezz.status.widget.Preferences;
import dezz.status.widget.automation.AutomationStateStore;
import dezz.status.widget.backup.TestAndroidKeyStore;
import dezz.status.widget.integration.ConnectorValueRegistry;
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
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

/** Actual controller/RPC/catalog pipeline; cache executor is deliberately not allowed to run. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class SprutCatalogControllerPersistenceTest {
    private MockWebServer server;
    private SprutHubRpcClient client;
    private SprutHubController controller;
    private SprutHubCatalogStore store;
    private SprutCatalogPersistence writer;
    private TestAndroidKeyStore keys;
    private final BlockingQueue<Runnable> cacheTasks = new LinkedBlockingQueue<>();
    private final AtomicReference<SprutHubController.State> state = new AtomicReference<>();
    private volatile boolean failWrite;

    @Before public void setup() throws Exception {
        keys = new TestAndroidKeyStore();
        Application app = RuntimeEnvironment.getApplication();
        controller = new SprutHubController(app, new Preferences(app), new AutomationStateStore(app),
                new ConnectorValueRegistry(), new SprutHubController.Listener() {
            public void onStateChanged(String scope, String id) { }
            public void onConnectionChanged(SprutHubController.State value, String detail) { state.set(value); }
            public void onCatalogChanged(SprutCatalog catalog) { }
        });
        writer = new SprutCatalogPersistence(cacheTasks::add);
        File path = new File(app.getCacheDir(), "controller-catalog-" + System.nanoTime() + ".json");
        store = new SprutHubCatalogStore(new AtomicFile(path) {
            @Override public FileOutputStream startWrite() throws IOException {
                if (failWrite) throw new IOException("fixture IO failure");
                return super.startWrite();
            }
        }, writer);
        set("catalogStore", store);
        set("catalogSession", store.beginSession());
        set("selectedSessionSerial", "captured-hub");
        set("hubRevision", 123);
        server = new MockWebServer();
        server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
            @Override public void onMessage(WebSocket socket, String text) {
                try {
                    JSONObject request = new JSONObject(text);
                    String command = SprutHubRpcClient.commandName(request.getJSONObject("params"));
                    JSONObject result = "room.list".equals(command)
                            ? new JSONObject(SprutFixtures.ROOMS).getJSONObject("result")
                            : "accessory.list".equals(command)
                            ? new JSONObject(SprutFixtures.ACCESSORIES).getJSONObject("result")
                            : new JSONObject().put("service", new JSONObject().put("types", new JSONObject()));
                    socket.send(new JSONObject().put("id", request.getLong("id")).put("result", result).toString());
                } catch (Exception failed) { throw new AssertionError(failed); }
            }
            @Override public void onClosing(WebSocket socket, int code, String reason) { socket.close(code, reason); }
        }));
        server.start();
        CompletableFuture<Void> opened = new CompletableFuture<>();
        client = new SprutHubRpcClient(server.url("/spruthub").toString().replaceFirst("^http", "ws"),
                new SprutHubRpcClient.Listener() {
                    public void onOpen() { opened.complete(null); }
                    public void onEvent(JSONObject event) { }
                    public void onDisconnected(String detail) { }
                });
        set("client", client);
        client.connect();
        opened.get(5, TimeUnit.SECONDS);
    }

    @After public void cleanup() throws Exception {
        try {
            if (controller != null) controller.stop();
            if (client != null) client.close();
            if (server != null) server.shutdown();
            Runnable task; while ((task = cacheTasks.poll()) != null) task.run();
        } finally { if (keys != null) keys.close(); }
    }

    @Test public void onlineAndSnapshotCompletionDoNotWaitForCacheAndCaptureOriginalSession() throws Exception {
        assertEquals(3, sync().get(5, TimeUnit.SECONDS).accessories().size());
        assertEquals(SprutHubController.State.ONLINE, state.get());
        assertTrue(SprutHubController.isSynced());
        assertNull(store.load());
        assertEquals(1, cacheTasks.size());
        set("selectedSessionSerial", "later-hub");
        set("hubRevision", 456);
        cacheTasks.remove().run();
        assertEquals("captured-hub", store.load().getString("hubSerial"));
        assertEquals(123, store.load().getInt("revision"));
    }

    @Test public void persistenceFailureLeavesOnlineButMakesBackupDrainFail() throws Exception {
        failWrite = true;
        sync().get(5, TimeUnit.SECONDS);
        assertEquals(SprutHubController.State.ONLINE, state.get());
        cacheTasks.remove().run();
        assertTrue(SprutHubController.isSynced());
        assertEquals(SprutHubController.State.ONLINE, state.get());
        assertNull(store.load());
        assertThrows(IOException.class, () -> writer.freeze(1000, false));
    }

    @Test public void stopCancelsQueuedCacheWithoutLateOnlineOrDiskResurrection() throws Exception {
        sync().get(5, TimeUnit.SECONDS);
        controller.stop();
        cacheTasks.remove().run();
        assertNull(store.load());
        assertFalse(SprutHubController.isSynced());
        assertEquals(SprutHubController.State.DISABLED, state.get());
    }

    @SuppressWarnings("unchecked") private CompletableFuture<SprutCatalog> sync() throws Exception {
        Method method = SprutHubController.class.getDeclaredMethod("syncSnapshot", SprutHubRpcClient.class, long.class);
        method.setAccessible(true);
        return (CompletableFuture<SprutCatalog>) method.invoke(controller, client, 0L);
    }
    private void set(String name, Object value) throws Exception {
        Field field = SprutHubController.class.getDeclaredField(name);
        field.setAccessible(true); field.set(controller, value);
    }
}
