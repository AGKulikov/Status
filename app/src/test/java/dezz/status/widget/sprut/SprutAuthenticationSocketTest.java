/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import android.app.Application;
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

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import static org.junit.Assert.*;

/** Exercises the actual controller dialogue over one local WebSocket, not copied retry logic. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class SprutAuthenticationSocketTest {
    private static final String EMAIL = "fixture@example.invalid";
    private static final String PASSWORD = "test-password";
    private final MockWebServer server = new MockWebServer();
    private final CompletableFuture<Void> opened = new CompletableFuture<>();
    private final AtomicInteger authRequests = new AtomicInteger();
    private final AtomicInteger emailRequests = new AtomicInteger();
    private final AtomicInteger proofRequests = new AtomicInteger();
    private final AtomicInteger totalRequests = new AtomicInteger();
    private final AtomicReference<Throwable> serverFailure = new AtomicReference<>();
    private final List<byte[]> observedKeys = new ArrayList<>();
    private final CountDownLatch allowChallenge = new CountDownLatch(1);
    private final CountDownLatch firstEmail = new CountDownLatch(1);
    private volatile boolean holdChallenge;
    private volatile boolean rejectPassword;
    private volatile int unsafeCount;
    private String safeChallenge;
    private String unsafeChallenge;
    private final List<String> unsafeChallenges = new ArrayList<>();
    private volatile boolean distinctChallenges;
    private SprutHubController controller;
    private Preferences prefs;
    private TestAndroidKeyStore keys;
    private SprutHubRpcClient client;
    private ScheduledExecutorService worker;
    private CountDownLatch unblockWorker;

    @Before public void connect() throws Exception {
        // Robolectric has no AndroidKeyStore provider; use the shared volatile test provider.
        // Preferences still encrypts/decrypts credentials through the real AES-GCM path.
        keys = new TestAndroidKeyStore();
        // Tiny, deterministic KDF fixtures; search changes only the public challenge, not encoding.
        try (SprutCloudChallenge finder = new SprutCloudChallenge(PASSWORD)) {
            for (int n = 0; n < 256 && (safeChallenge == null || unsafeChallenges.size() < 25); n++) {
                String candidate = challenge(n);
                String proof = finder.sign(candidate);
                if (SprutHubController.hasParserUnsafeProofCharacters(proof)) {
                    unsafeChallenge = candidate; unsafeChallenges.add(candidate);
                }
                else safeChallenge = candidate;
            }
        }
        assertNotNull(safeChallenge);
        assertNotNull(unsafeChallenge);
        Application app = RuntimeEnvironment.getApplication();
        prefs = new Preferences(app);
        prefs.sprutEmail.set(EMAIL);
        prefs.sprutPassword.set(PASSWORD);
        controller = new SprutHubController(app, prefs, new AutomationStateStore(app),
                new ConnectorValueRegistry(), new SprutHubController.Listener() {
                    public void onStateChanged(String scope, String id) {}
                    public void onConnectionChanged(SprutHubController.State state, String detail) {}
                    public void onCatalogChanged(SprutCatalog catalog) {}
                });
        worker = (ScheduledExecutorService) field(controller, "scheduler");
        server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
            @Override public void onMessage(WebSocket socket, String raw) {
                try {
                    JSONObject request = new JSONObject(raw);
                    totalRequests.incrementAndGet();
                    JSONObject params = request.getJSONObject("params");
                    String command = SprutHubRpcClient.commandName(params);
                    JSONObject reply;
                    if ("account.auth".equals(command)) {
                        authRequests.incrementAndGet();
                        rememberKey();
                        reply = question("auth", "QUESTION_TYPE_EMAIL", null);
                    } else if ("account.answer".equals(command)) {
                        String answer = params.getJSONObject("account").getJSONObject("answer").getString("data");
                        if (EMAIL.equals(answer)) {
                            int number = emailRequests.incrementAndGet();
                            firstEmail.countDown();
                            if (holdChallenge) assertTrue(allowChallenge.await(5, TimeUnit.SECONDS));
                            reply = question("answer", "QUESTION_TYPE_CHALLENGE",
                                    number <= unsafeCount
                                            ? (distinctChallenges ? unsafeChallenges.get(number - 1) : unsafeChallenge)
                                            : safeChallenge);
                        } else {
                            proofRequests.incrementAndGet();
                            assertFalse(SprutHubController.hasParserUnsafeProofCharacters(answer));
                            assertEquals(SprutCloudChallenge.answer(PASSWORD, safeChallenge), answer);
                            if (rejectPassword) {
                                socket.send(new JSONObject().put("id", request.getLong("id"))
                                        .put("error", new JSONObject().put("code", -32602)
                                                .put("message", "Access denied: private-server-echo")).toString());
                                return;
                            }
                            reply = new JSONObject().put("account", new JSONObject().put("answer",
                                    new JSONObject().put("status", "ACCOUNT_RESPONSE_SUCCESS").put("token", "fixture-token")));
                        }
                    } else throw new AssertionError("Unexpected auth command: " + command);
                    assertTrue(socket.send(new JSONObject().put("id", request.getLong("id"))
                            .put("result", reply).toString()));
                } catch (Throwable error) { serverFailure.compareAndSet(null, error); }
            }
            @Override public void onClosing(WebSocket socket, int code, String reason) { socket.close(code, reason); }
        }));
        server.start();
        client = new SprutHubRpcClient(server.url("/spruthub").toString().replaceFirst("^http", "ws"),
                new SprutHubRpcClient.Listener() {
                    public void onOpen() { opened.complete(null); }
                    public void onEvent(JSONObject event) {}
                    public void onDisconnected(String detail) {}
                });
        set(controller, "client", client);
        client.connect();
        opened.get(10, TimeUnit.SECONDS);
    }

    @After public void close() throws Exception {
        try {
            allowChallenge.countDown();
            if (unblockWorker != null) unblockWorker.countDown();
            if (controller != null) controller.stop();
            if (client != null) client.close();
            server.shutdown();
            if (serverFailure.get() != null) throw new AssertionError(serverFailure.get());
        } finally {
            if (keys != null) keys.close();
        }
    }

    @Test public void sevenUnsafeProofsThenSuccessUseOneSocketAndOneKdfKey() throws Exception {
        unsafeCount = 7;
        assertEquals("fixture-token", authenticate().get(10, TimeUnit.SECONDS));
        assertEquals(8, authRequests.get());
        assertEquals(8, emailRequests.get());
        assertEquals(1, proofRequests.get());
        assertEquals(1, server.getRequestCount());
        assertEquals(7, observedKeys.size());
        for (byte[] key : observedKeys) {
            assertSame(observedKeys.get(0), key);
            assertArrayEquals(new byte[32], key); // terminal completion wiped the retained key
        }
    }

    @Test public void twentyFourDistinctUnsafeChallengesThenSuccessKeepTheExactWireProof() throws Exception {
        unsafeCount = 24;
        distinctChallenges = true;
        holdChallenge = true;
        CompletableFuture<String> result = authenticate();
        SprutAuthAttempt attempt = (SprutAuthAttempt) field(controller, "authAttempt");
        List<String> lines = new java.util.concurrent.CopyOnWriteArrayList<>();
        set(attempt, "sink", (Consumer<String>) lines::add);
        allowChallenge.countDown();
        assertEquals("fixture-token", result.get(10, TimeUnit.SECONDS));
        assertEquals(25, authRequests.get());
        assertEquals(25, emailRequests.get());
        assertEquals(1, proofRequests.get());
        assertEquals(1, server.getRequestCount());
        String last = lines.get(lines.size() - 1);
        assertTrue(last, last.contains("outcome=authenticated"));
        assertTrue(last, last.contains("guard_safe=1"));
        assertTrue(last, last.contains("challenge_repeated=0, challenge_changed=24"));
        assertEquals(24, attempt.restarts());
        assertEquals(25, attempt.proofs());
    }

    @Test public void twentyFiveRepeatedUnsafeChallengesStopWithoutSendingAnyProof() throws Exception {
        unsafeCount = 25;
        holdChallenge = true;
        CompletableFuture<String> result = authenticate();
        SprutAuthAttempt attempt = (SprutAuthAttempt) field(controller, "authAttempt");
        List<String> lines = new java.util.concurrent.CopyOnWriteArrayList<>();
        set(attempt, "sink", (Consumer<String>) lines::add);
        allowChallenge.countDown();
        Throwable failure = assertThrows(ExecutionException.class,
                () -> result.get(10, TimeUnit.SECONDS)).getCause();
        assertTrue(failure.getMessage().contains("compatibility_retry_limit"));
        assertEquals(25, authRequests.get());
        assertEquals(25, emailRequests.get());
        assertEquals(0, proofRequests.get());
        assertEquals(1, server.getRequestCount());
        String last = lines.get(lines.size() - 1);
        assertTrue(last, last.contains("guard_safe=0"));
        assertTrue(last, last.contains("challenge_repeated=24, challenge_changed=0"));
        assertEquals(24, attempt.restarts());
        assertEquals(25, attempt.proofs());
        assertFalse(lines.toString().contains(new JSONObject(unsafeChallenge).getString("challenge")));
    }

    @Test public void unreadablePasswordNeverBecomesAnEmptyLogin() throws Exception {
        keys.erase();
        Throwable failure = assertThrows(ExecutionException.class,
                () -> authenticate().get(3, TimeUnit.SECONDS)).getCause();
        assertTrue(failure.getMessage().contains("credential unavailable"));
        assertEquals(0, totalRequests.get());
    }

    @Test public void wrongPasswordDoesNotRestartOrFallBackToLegacy() throws Exception {
        rejectPassword = true;
        Throwable failure = assertThrows(ExecutionException.class,
                () -> authenticate().get(10, TimeUnit.SECONDS)).getCause();
        assertTrue(failure.getMessage().contains("rpc_rejected"));
        assertFalse(failure.getMessage().contains("private-server-echo"));
        assertEquals(1, authRequests.get());
        assertEquals(1, proofRequests.get());
        assertEquals(3, totalRequests.get());
    }

    @Test public void preferenceEditsCannotMixAccountsInsideAnExistingDialogue() throws Exception {
        holdChallenge = true;
        unsafeCount = 1;
        CompletableFuture<String> result = authenticate();
        assertTrue(firstEmail.await(5, TimeUnit.SECONDS));
        prefs.sprutEmail.set("replacement@example.invalid");
        prefs.sprutPassword.set("replacement-password");
        allowChallenge.countDown();
        assertEquals("fixture-token", result.get(10, TimeUnit.SECONDS));
        assertEquals(2, authRequests.get());
        assertEquals(2, emailRequests.get());
        assertEquals(1, proofRequests.get());
    }

    @Test public void actualDeadlineTaskCancelsAuthenticationWhileCryptoWorkerIsBlocked() throws Exception {
        blockWorker();
        holdChallenge = true;
        CompletableFuture<String> result = authenticate();
        SprutAuthAttempt attempt = (SprutAuthAttempt) field(controller, "authAttempt");
        SprutCloudChallenge dialogue = (SprutCloudChallenge) field(controller, "authDialogue");
        CountDownLatch queued = new CountDownLatch(1);
        List<String> phases = new java.util.concurrent.CopyOnWriteArrayList<>();
        set(attempt, "sink", (Consumer<String>) line -> {
            phases.add(line);
            if (line.contains("stage=proof_queued")) queued.countDown();
        });
        allowChallenge.countDown();
        assertTrue(queued.await(5, TimeUnit.SECONDS));
        assertEquals(0, attempt.proofs());
        // Fire the installed independent timer deterministically, without a 45-second test sleep.
        ((Runnable) field(attempt, "deadline")).run();
        Throwable failure = assertThrows(ExecutionException.class,
                () -> result.get(1, TimeUnit.SECONDS)).getCause();
        assertTrue(failure.getMessage().contains("deadline"));
        assertNull(field(dialogue, "password"));
        assertNull(field(dialogue, "cachedKey"));
        unblockWorker.countDown();
        worker.submit(() -> {}).get(3, TimeUnit.SECONDS);
        assertEquals(0, attempt.proofs());
        assertEquals(2, totalRequests.get());
        assertFalse(phases.stream().anyMatch(line -> line.contains("stage=proof_priority")));
    }

    @Test public void controllerRecordsOneDerivationScopeAndCacheHitOnGuardRetry() throws Exception {
        holdChallenge = true;
        unsafeCount = 1;
        CompletableFuture<String> result = authenticate();
        SprutAuthAttempt attempt = (SprutAuthAttempt) field(controller, "authAttempt");
        List<String> phases = new java.util.concurrent.CopyOnWriteArrayList<>();
        set(attempt, "sink", (Consumer<String>) phases::add);
        allowChallenge.countDown();
        assertEquals("fixture-token", result.get(5, TimeUnit.SECONDS));
        assertEquals(1, phases.stream().filter(line -> line.contains("stage=proof_priority")
                && line.contains("phase=begin")).count());
        assertEquals(1, phases.stream().filter(line -> line.contains("stage=proof_priority")
                && line.contains("phase=end")).count());
        assertTrue(phases.stream().anyMatch(line -> line.contains("stage=proof_key,")
                && line.contains("key_cache_hit=true")));
        assertTrue(phases.stream().anyMatch(line -> line.contains("stage=proof_derive_generate,")
                && line.contains("thread_cpu_ms=") && line.contains("non_cpu_cause=unknown")));
        assertTrue(phases.stream().anyMatch(line -> line.contains("controller_monitor_wait_ms=")));
        assertTrue(phases.stream().anyMatch(line -> line.contains("stage=proof_monitor,")
                && line.contains("phase=key_lookup")));
        assertEquals(1, proofRequests.get());
        assertFalse(phases.toString().contains(PASSWORD));
        assertFalse(phases.toString().contains(EMAIL));
    }

    @Test public void closingAfterProofBeforeSendDiscardsItAndDoesNotRestart() throws Exception {
        holdChallenge = true;
        CompletableFuture<String> result = authenticate();
        SprutAuthAttempt attempt = (SprutAuthAttempt) field(controller, "authAttempt");
        SprutCloudChallenge dialogue = (SprutCloudChallenge) field(controller, "authDialogue");
        CountDownLatch ready = new CountDownLatch(1);
        unblockWorker = new CountDownLatch(1);
        set(attempt, "sink", (Consumer<String>) line -> {
            if (!line.contains("stage=proof_ready")) return;
            ready.countDown();
            try { unblockWorker.await(5, TimeUnit.SECONDS); }
            catch (InterruptedException error) { Thread.currentThread().interrupt(); }
        });
        allowChallenge.countDown();
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        byte[] key = (byte[]) field(dialogue, "cachedKey");
        assertNotNull(key);
        controller.pauseForAutomaticLifecycle();
        assertThrows(ExecutionException.class, () -> result.get(1, TimeUnit.SECONDS));
        assertArrayEquals(new byte[32], key);
        unblockWorker.countDown();
        worker.submit(() -> {}).get(3, TimeUnit.SECONDS);
        assertEquals(2, totalRequests.get());
        assertEquals(0, proofRequests.get());
    }

    private void blockWorker() throws Exception {
        unblockWorker = new CountDownLatch(1);
        CountDownLatch entered = new CountDownLatch(1);
        worker.execute(() -> {
            entered.countDown();
            try { unblockWorker.await(5, TimeUnit.SECONDS); }
            catch (InterruptedException error) { Thread.currentThread().interrupt(); }
        });
        assertTrue(entered.await(3, TimeUnit.SECONDS));
    }

    private void rememberKey() throws Exception {
        Object dialogue = field(controller, "authDialogue");
        if (dialogue == null) return;
        byte[] key = (byte[]) field(dialogue, "cachedKey");
        if (key != null) observedKeys.add(key);
    }

    @SuppressWarnings("unchecked") private CompletableFuture<String> authenticate() throws Exception {
        Method method = SprutHubController.class.getDeclaredMethod("authenticate", SprutHubRpcClient.class);
        method.setAccessible(true);
        return (CompletableFuture<String>) method.invoke(controller, client);
    }
    private static Object field(Object object, String name) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }
    private static void set(Object object, String name, Object value) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(object, value);
    }
    private static JSONObject question(String operation, String type, String data) throws Exception {
        JSONObject question = new JSONObject().put("type", type);
        if (data != null) question.put("data", data);
        return new JSONObject().put("account", new JSONObject().put(operation,
                new JSONObject().put("question", question)));
    }
    private static String challenge(int value) throws Exception {
        return new JSONObject().put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", java.util.Base64.getEncoder().encodeToString(new byte[]{
                        (byte) value, (byte) (value >>> 8), 2, 3, 4, 5, 6, 7}))
                .put("kdfParams", "m=32,t=1,p=1").toString();
    }
}
