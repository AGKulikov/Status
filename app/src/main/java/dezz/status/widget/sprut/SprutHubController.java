/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.Process;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import dezz.status.widget.Preferences;
import dezz.status.widget.automation.AutomationContract;
import dezz.status.widget.automation.AutomationStateStore;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.ha.HaBrickConfig;
import dezz.status.widget.ha.HaBrickConfigStore;
import dezz.status.widget.integration.ActionBinding;
import dezz.status.widget.integration.ConnectorValue;
import dezz.status.widget.integration.ConnectorValueRegistry;
import dezz.status.widget.integration.ConnectorType;
import dezz.status.widget.integration.SourceBinding;
import dezz.status.widget.popup.PopupItemConfig;
import dezz.status.widget.popup.PopupItemConfigStore;
import dezz.status.widget.scenario.Input;
import dezz.status.widget.scenario.Output;
import dezz.status.widget.scenario.Result;
import dezz.status.widget.scenario.RuleSet;
import dezz.status.widget.scenario.ScenarioPresets;

/**
 * Long-lived direct Sprut.hub connector. A connection is considered current only after a complete
 * room/accessory snapshot; events received after that snapshot update the same persistent state
 * reducer used by MQTT and Home Assistant.
 */
public final class SprutHubController {
    private static final String TAG = "SprutHubController";
    private static final int MAX_BUFFERED_EVENTS = 4_096;
    private static final int MAX_CLOUD_CHALLENGE_RESTARTS = 6;
    private static final long[] RECONNECT_DELAYS_MS = {1_000L, 2_000L, 5_000L, 10_000L, 30_000L};
    private static volatile SprutHubController activeInstance;
    private static volatile String lastDetail = "not started";
    private static volatile boolean lastSynced;

    public enum State { DISABLED, CONNECTING, AUTHENTICATING, SYNCING, ONLINE, ERROR }

    public interface Listener {
        void onStateChanged(@NonNull String scope, @NonNull String id);
        void onConnectionChanged(@NonNull State state, @NonNull String detail);
        void onCatalogChanged(@NonNull SprutCatalog catalog);
        /** A live EVENT_UPDATE changed one characteristic in the authoritative catalog. */
        default void onCharacteristicChanged(@NonNull SprutPath path) {}
    }

    private final Context context;
    private final Preferences prefs;
    private final AutomationStateStore states;
    private final ConnectorValueRegistry values;
    private final HaBrickConfigStore mainConfigs;
    private final PopupItemConfigStore popupConfigs;
    private final SprutHubCatalogStore catalogStore;
    private final Listener listener;
    private final String clientId;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(
            runnable -> {
                Thread thread = new Thread(() -> {
                    try { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); }
                    catch (RuntimeException ignored) { }
                    runnable.run();
                }, "spruthub-controller");
                thread.setDaemon(true);
                return thread;
            });
    private final Object lock = new Object();
    private final ScheduledExecutorService recoveryScheduler =
            Executors.newSingleThreadScheduledExecutor(runnable -> {
                Thread thread = new Thread(runnable, "spruthub-recovery");
                thread.setDaemon(true);
                return thread;
            });
    private final SprutReconnectGate reconnectGate = new SprutReconnectGate();
    @Nullable private ScheduledFuture<?> reconnectFuture;
    private final Object catalogLock = new Object();
    private final List<JSONObject> bufferedEvents = new ArrayList<>();

    @Nullable private volatile SprutHubRpcClient client;
    @Nullable private volatile CompletableFuture<SprutCatalog> snapshotInFlight;
    @Nullable private PowerManager.WakeLock wakeLock;
    @Nullable private WifiManager.WifiLock wifiLock;
    private volatile SprutCatalog catalog = SprutCatalog.empty();
    private volatile List<HaBrickConfig> configuredMain = Collections.emptyList();
    private volatile List<PopupItemConfig> configuredPopup = Collections.emptyList();
    private volatile int hubRevision = Integer.MAX_VALUE;
    @NonNull private volatile String selectedSessionSerial = "";
    private volatile boolean stopped;
    private volatile boolean sessionSynced;
    private String signature = "";
    private volatile long generation;
    /** Guarded by {@link #catalogLock}; zero means events may be applied live. */
    private long loadingSnapshotEpoch;
    private long snapshotEpoch;
    private boolean bufferedEventOverflow;
    @NonNull private String cachedCatalogLoadSignature = "";
    private int reconnectAttempt;
    @Nullable private SprutCloudChallenge authDialogue;

    public SprutHubController(@NonNull Context context, @NonNull Preferences prefs,
                              @NonNull AutomationStateStore states,
                              @NonNull ConnectorValueRegistry values,
                              @NonNull Listener listener) {
        this.context = context.getApplicationContext();
        this.prefs = prefs;
        this.states = states;
        this.values = values;
        this.listener = listener;
        String savedClientId = prefs.sprutClientId.get().trim();
        if (savedClientId.isEmpty()) {
            savedClientId = UUID.randomUUID().toString();
            prefs.sprutClientId.set(savedClientId);
        }
        clientId = savedClientId;
        mainConfigs = new HaBrickConfigStore(prefs);
        popupConfigs = new PopupItemConfigStore(prefs);
        catalogStore = new SprutHubCatalogStore(context);
        // A large hub cache can be tens of megabytes and contain 500+ accessories. Parsing it in
        // this constructor used to block WidgetService.onCreate (and the shared HOME main Looper)
        // before the status row could even be attached. reconfigure() schedules the cache on the
        // controller executor only after WidgetService has requested its first overlay frame.
    }

    public static boolean isSynced() { return lastSynced; }

    @NonNull public static String connectionDetail() { return lastDetail; }

    @Nullable public static SprutHubController active() { return activeInstance; }

    @NonNull public SprutCatalog catalog() { return catalog; }

    /** Re-evaluates only display rule sets that explicitly read another connector. */
    public void reapplyCrossSourceBindings() {
        SprutCatalog current = catalog;
        boolean fresh = sessionSynced;
        for (HaBrickConfig item : configuredMain) {
            if (item.displayRules == null || item.displayRules.usesOwnSource()) continue;
            applyMainBinding(item, current, fresh, null);
        }
        for (PopupItemConfig item : configuredPopup) {
            if (item.displayRules == null || item.displayRules.usesOwnSource()) continue;
            applyPopupBinding(item, current, fresh, null);
        }
    }

    /** Re-renders popup presentation from the already loaded catalog without reconnecting or
     * requesting a 500+ accessory snapshot. Used by the live visual editor. */
    public void reapplyPopupBindings() {
        configuredPopup = popupConfigs.load();
        SprutCatalog current = catalog;
        boolean fresh = sessionSynced;
        for (PopupItemConfig item : configuredPopup) {
            applyPopupBinding(item, current, fresh, null);
        }
    }

    /** Main-row counterpart of {@link #reapplyPopupBindings()}. */
    public void reapplyMainBindings() {
        configuredMain = mainConfigs.loadMain();
        SprutCatalog current = catalog;
        boolean fresh = sessionSynced;
        for (HaBrickConfig item : configuredMain) {
            applyMainBinding(item, current, fresh, null);
        }
    }

    /** Applies changed settings without disturbing MQTT or Home Assistant connections. */
    public void reconfigure() {
        configuredMain = mainConfigs.loadMain();
        configuredPopup = popupConfigs.load();
        String next = settingsSignature();
        scheduleCachedCatalogLoad(next);
        synchronized (lock) {
            if (Objects.equals(signature, next) && client != null) {
                // Config JSON may have changed even when transport settings did not.
                applyAllBindings(catalog, sessionSynced);
                return;
            }
            signature = next;
            stopped = false;
            generation++;
            closeClientLocked();
            releaseLocks();
            sessionSynced = false;
            lastSynced = false;
            hubRevision = Integer.MAX_VALUE;
            selectedSessionSerial = "";
            reconnectAttempt = 0;
            values.markConnectorStale(ConnectorType.SPRUTHUB,
                    SourceBinding.DEFAULT_CONNECTOR_ID);
            markBoundStatesStale();
            if (!isConfigured()) {
                if (activeInstance == this) activeInstance = null;
                updateState(State.DISABLED, prefs.sprutEnabled.get()
                        ? "configuration incomplete" : "disabled");
                return;
            }
            if (prefs.sprutKeepAwake.get()) acquireLocks();
            activeInstance = this;
            connectLocked(generation);
        }
    }

    public void stop() {
        synchronized (lock) {
            stopped = true;
            signature = "";
            generation++;
            closeClientLocked();
            releaseLocks();
            sessionSynced = false;
            lastSynced = false;
            values.markConnectorStale(ConnectorType.SPRUTHUB,
                    SourceBinding.DEFAULT_CONNECTOR_ID);
            markBoundStatesStale();
            if (activeInstance == this) activeInstance = null;
        }
        scheduler.shutdownNow();
        recoveryScheduler.shutdownNow();
        updateState(State.DISABLED, "stopped");
    }

    /** Parks the live RPC session but keeps the scheduler reusable for the post-boot resume. */
    public void pauseForAutomaticLifecycle() {
        synchronized (lock) {
            stopped = true;
            signature = "";
            generation++;
            closeClientLocked();
            releaseLocks();
            sessionSynced = false;
            lastSynced = false;
            reconnectAttempt = 0;
            values.markConnectorStale(ConnectorType.SPRUTHUB,
                    SourceBinding.DEFAULT_CONNECTOR_ID);
            markBoundStatesStale();
            if (activeInstance == this) activeInstance = null;
        }
        updateState(State.DISABLED, "automatic lifecycle quiet");
    }

    /** Forces a new authoritative accessory snapshot on the current authenticated session. */
    @NonNull
    public CompletableFuture<SprutCatalog> refreshCatalog() {
        SprutHubRpcClient current = client;
        if (current == null || !sessionSynced || !current.isOpen()) {
            CompletableFuture<SprutCatalog> failed = new CompletableFuture<>();
            failed.completeExceptionally(new IOException(
                    "Sprut.hub has no authenticated current snapshot"));
            return failed;
        }
        updateState(State.SYNCING, "refreshing devices");
        return syncSnapshot(current, generation);
    }

    /** Executes a connector-neutral action binding directly against a writable characteristic. */
    @NonNull
    public CompletableFuture<JSONObject> execute(@NonNull ActionBinding binding) {
        if (binding.connectorType != ConnectorType.SPRUTHUB || !binding.isBound()
                || !SourceBinding.DEFAULT_CONNECTOR_ID.equals(binding.connectorId)) {
            CompletableFuture<JSONObject> failed = new CompletableFuture<>();
            failed.completeExceptionally(new IllegalArgumentException("Not a Sprut.hub action"));
            return failed;
        }
        if (!ActionBinding.OPERATION_SET.equals(binding.operation)
                && !ActionBinding.OPERATION_TOGGLE.equals(binding.operation)) {
            CompletableFuture<JSONObject> failed = new CompletableFuture<>();
            failed.completeExceptionally(new IllegalArgumentException(
                    "Sprut.hub supports only SET and TOGGLE actions"));
            return failed;
        }
        SprutHubRpcClient current = client;
        if (current == null || !sessionSynced || !current.isOpen()) {
            CompletableFuture<JSONObject> failed = new CompletableFuture<>();
            failed.completeExceptionally(new IOException("Sprut.hub has no current snapshot"));
            return failed;
        }
        final SprutActionTargetResolver.Resolved resolvedAction;
        try {
            resolvedAction = SprutActionTargetResolver.resolve(catalog, binding);
        } catch (IllegalArgumentException e) {
            CompletableFuture<JSONObject> failed = new CompletableFuture<>();
            failed.completeExceptionally(e);
            return failed;
        }
        ActionBinding effectiveBinding = resolvedAction.binding();
        SprutCatalog.Characteristic characteristic = resolvedAction.characteristic();
        SprutPath path = characteristic.path();
        final Object value;
        try {
            value = SprutActionValue.resolve(effectiveBinding, characteristic);
        } catch (IllegalArgumentException e) {
            CompletableFuture<JSONObject> failed = new CompletableFuture<>();
            failed.completeExceptionally(e);
            return failed;
        }
        // SprutActionValue has already resolved the declared format and validated metadata.
        // Preserve that exact Java wrapper on the wire. Re-coercing through valueType of the
        // previous live wrapper breaks legitimate legacy combinations such as format=bool with
        // a stale intValue current value (Boolean true must still become boolValue:true).
        CompletableFuture<JSONObject> request = writeCharacteristic(current, path, value, true);
        // The RPC response only confirms acceptance. A fresh EVENT_UPDATE (or fallback snapshot)
        // confirms physical state; refresh shortly in case this hub doesn't emit the event.
        request.thenRun(() -> {
            try {
                scheduler.schedule(() -> {
                    if (!stopped && current == client) refreshCatalog();
                }, 2, TimeUnit.SECONDS);
            } catch (RejectedExecutionException ignored) {
                // The service was stopped after the command response arrived.
            }
        });
        return request;
    }

    /**
     * Writes a typed value to one Sprut.hub characteristic without scheduling a catalog refresh.
     *
     * <p>This is the low-level path for continuous producers such as car telemetry. The caller
     * may inspect {@link #catalog()} before submitting to validate its own saved target signature;
     * this method always repeats the security-critical live checks: the authenticated session
     * must have an authoritative snapshot, the path must still exist, and the characteristic
     * must still be writable. A successful future confirms only that Sprut.hub accepted the RPC.
     * Interactive actions continue to use {@link #execute(ActionBinding)}, which additionally
     * schedules the existing two-second fallback snapshot.</p>
     */
    @NonNull
    public CompletableFuture<JSONObject> writeCharacteristic(@NonNull SprutPath path,
                                                              @NonNull Object value) {
        SprutHubRpcClient current = client;
        // Continuous producers validate and construct the exact Java wrapper themselves. Preserve
        // that wrapper on the wire instead of coercing it through a possibly stale runtime
        // valueType from the characteristic's previous value.
        return writeCharacteristic(current, path, value, true);
    }

    @NonNull
    private CompletableFuture<JSONObject> writeCharacteristic(
            @Nullable SprutHubRpcClient current, @NonNull SprutPath path,
            @NonNull Object value, boolean preserveValueType) {
        if (current == null || current != client || !sessionSynced || !current.isOpen()) {
            return failedFuture(new IOException("Sprut.hub has no current snapshot"));
        }
        SprutCatalog.Characteristic characteristic = catalog.find(path);
        if (characteristic == null) {
            return failedFuture(new IOException("Characteristic does not exist: " + path));
        }
        if (!characteristic.writable()) {
            return failedFuture(new IOException("Characteristic is not writable: " + path));
        }
        if (value == JSONObject.NULL) {
            return failedFuture(new IllegalArgumentException(
                    "Characteristic value must not be null"));
        }
        final JSONObject params;
        try {
            if (preserveValueType) {
                params = hubRevision > 12_500
                        ? SprutProtocolAdapter.buildCharacteristicUpdateParams(path, value)
                        : SprutProtocolAdapter.buildLegacyCharacteristicUpdateParams(path, value);
            } else {
                params = hubRevision > 12_500
                        ? SprutProtocolAdapter.buildCharacteristicUpdateParams(
                                characteristic, value)
                        : SprutProtocolAdapter.buildLegacyCharacteristicUpdateParams(
                                characteristic, value);
            }
        } catch (IllegalArgumentException error) {
            return failedFuture(error);
        }
        return current.call(params, 5_000L);
    }

    private void connectLocked(long expectedGeneration) {
        if (stopped || expectedGeneration != generation) return;
        // A newly opened socket is never allowed to inherit command authority from the previous
        // authenticated session. Only syncSnapshot() promotes it again after a full snapshot.
        sessionSynced = false;
        lastSynced = false;
        final long attemptStarted = SystemClock.elapsedRealtime();
        DiagnosticJournal.info("spruthub.recovery", "connect attempt=" + (reconnectAttempt + 1));
        updateState(State.CONNECTING, "connecting");
        final SprutHubRpcClient[] owner = new SprutHubRpcClient[1];
        final SprutHubRpcClient next;
        try {
            next = new SprutHubRpcClient(prefs.sprutWebSocketUrl.get(), clientId,
                    new SprutHubRpcClient.Listener() {
                        @Override public void onOpen() {
                            SprutHubRpcClient source = owner[0];
                            if (!isCurrent(source, expectedGeneration)) return;
                            authenticateAndSync(source, expectedGeneration, attemptStarted);
                        }

                        @Override public void onEvent(@NonNull JSONObject event) {
                            if (!isCurrent(owner[0], expectedGeneration)) return;
                            handleEventOrBuffer(event);
                        }

                        @Override public void onDisconnected(@NonNull String detail) {
                            SprutHubRpcClient source = owner[0];
                            synchronized (lock) {
                                if (!isCurrent(source, expectedGeneration)) return;
                                sessionSynced = false;
                                lastSynced = false;
                                // Invalidate the snapshot epoch before any in-flight combination
                                // can publish fresh values after this socket has already died.
                                closeClientLocked();
                            }
                            values.markConnectorStale(ConnectorType.SPRUTHUB,
                                    SourceBinding.DEFAULT_CONNECTOR_ID);
                            markBoundStatesStale();
                            updateState(State.ERROR, "disconnected: " + detail);
                            scheduleReconnect(expectedGeneration);
                        }
                    });
        } catch (RuntimeException e) {
            updateState(State.ERROR, "invalid URL: " + safeMessage(e));
            scheduleReconnect(expectedGeneration);
            return;
        }
        owner[0] = next;
        client = next;
        next.connect();
    }

    private boolean isCurrent(@Nullable SprutHubRpcClient candidate, long expectedGeneration) {
        return !stopped && expectedGeneration == generation && candidate != null
                && candidate == client;
    }

    private void authenticateAndSync(@NonNull SprutHubRpcClient current, long expectedGeneration,
                                     long attemptStarted) {
        updateState(State.AUTHENTICATING, "authorizing");
        current.clearSession();
        authenticate(current)
                .thenCompose(token -> {
                    if (!isCurrent(current, expectedGeneration)) {
                        throw new CompletionException(new IOException("Superseded connection"));
                    }
                    DiagnosticJournal.info("spruthub.recovery", "authenticated; since_connect_ms="
                            + (SystemClock.elapsedRealtime() - attemptStarted));
                    current.setSession(token, null);
                    return selectHub(current, token)
                            .thenCompose(ignored -> registerClientInfoBestEffort(current))
                            .thenApply(ignored -> token);
                })
                .thenCompose(token -> syncSnapshot(current, expectedGeneration))
                .whenComplete((result, failure) -> {
                    if (failure != null) {
                        failCurrentSession(current, expectedGeneration, failure);
                    } else if (isCurrent(current, expectedGeneration)) {
                        DiagnosticJournal.info("spruthub.recovery", "online; since_connect_ms="
                                + (SystemClock.elapsedRealtime() - attemptStarted));
                    }
                });
    }

    @NonNull
    private CompletableFuture<String> authenticate(@NonNull SprutHubRpcClient current) {
        // Legacy login is a compatibility alternative only when account.auth itself is unavailable.
        // Retrying it after a rejected email/password answer hides the useful authentication error
        // and starts a second, invalid dialogue on the same socket.
        return current.call(SprutProtocolAdapter.buildAuthParams())
                .<CompletableFuture<String>>handle((first, failure) -> {
                    if (failure == null) return authenticateModern(current, first);
                    if (current.isOfficialCloud()) {
                        // The cloud relay no longer accepts the pre-challenge account.login call:
                        // it answers -666001 "Token not provided". Preserve the original
                        // account.auth error and let the normal reconnect retry that flow.
                        DiagnosticJournal.warn("spruthub.session",
                                "account.auth cloud probe failed; legacy login is not valid: "
                                        + safeMessage(unwrap(failure)));
                        return failedFuture(unwrap(failure));
                    }
                    DiagnosticJournal.warn("spruthub.session",
                            "account.auth probe was unavailable; using legacy login: "
                                    + safeMessage(unwrap(failure)));
                    current.clearSession();
                    return authenticateLegacy(current);
                })
                .thenCompose(stage -> stage);
    }

    @NonNull
    private CompletableFuture<String> authenticateModern(@NonNull SprutHubRpcClient current,
                                                         @NonNull JSONObject first) {
        requireQuestion(first, "auth", "QUESTION_TYPE_EMAIL");
        final SprutCloudChallenge dialogue;
        synchronized (lock) {
            if (current != client || !current.isOpen()) {
                return failedFuture(new IOException("Superseded Sprut.hub authentication"));
            }
            dialogue = new SprutCloudChallenge(prefs.sprutPassword.get());
            authDialogue = dialogue;
        }
        return current.call(SprutProtocolAdapter.buildAuthAnswerParams(
                        prefs.sprutEmail.get().trim()))
                .thenCompose(email -> answerPasswordQuestion(current, email, dialogue, 0))
                .thenApply(this::extractToken)
                .whenComplete((value, failure) -> dialogue.close());
    }

    @NonNull
    private CompletableFuture<JSONObject> answerPasswordQuestion(
            @NonNull SprutHubRpcClient current, @NonNull JSONObject response,
            SprutCloudChallenge dialogue, int challengeRestart) {
        String type = questionType(response, "answer");
        if ("QUESTION_TYPE_PASSWORD".equals(type)) {
            // Older hubs explicitly request the plaintext answer.
            return current.call(SprutProtocolAdapter.buildAuthAnswerParams(
                    prefs.sprutPassword.get()));
        }
        if (!"QUESTION_TYPE_CHALLENGE".equals(type)) {
            return failedFuture(new IOException(
                    "Expected password or challenge question, got " + type));
        }
        JSONObject body = commandBody(response, "account", "answer");
        JSONObject question = body == null ? null : body.optJSONObject("question");
        String challengeData = question == null ? "" : question.optString("data", "");
        DiagnosticJournal.info("spruthub.session",
                "answering current cloud password-proof challenge");
        return CompletableFuture.supplyAsync(() -> {
                    try {
                        return dialogue.sign(challengeData);
                    } catch (IOException failure) {
                        throw new CompletionException(failure);
                    }
                }, scheduler)
                .thenCompose(answer -> {
                    /*
                     * beta.spruthub.ru currently routes account.answer through a result-token
                     * parser before the account handler. A perfectly valid standard-Base64
                     * Ed25519 signature can contain '/'. The road journal proves that the relay
                     * rejects that character even in the middle of an otherwise valid proof as
                     * syntax (-32602), before Sprut gets a chance to verify it. The official web
                     * client creates a fresh random challenge on every restarted auth dialogue,
                     * so restart that dialogue instead of changing or quoting the signature.
                     */
                    if (hasParserUnsafeProofCharacters(answer)) {
                        return restartCloudChallenge(current, dialogue, challengeRestart,
                                "generated proof has relay-unsafe Base64 characters");
                    }
                    return current.call(SprutProtocolAdapter.buildAuthAnswerParams(answer))
                        .<CompletableFuture<JSONObject>>handle((value, failure) -> {
                            if (failure == null) {
                                return CompletableFuture.completedFuture(value);
                            }
                            Throwable cause = unwrap(failure);
                            if (!isChallengeResultParserFailure(cause)) {
                                return failedFuture(cause);
                            }
                            return restartCloudChallenge(current, dialogue, challengeRestart,
                                    "relay rejected the proof before verification");
                        })
                        .thenCompose(stage -> stage);
                });
    }

    @NonNull
    private CompletableFuture<JSONObject> restartCloudChallenge(
            @NonNull SprutHubRpcClient current, SprutCloudChallenge dialogue, int completedRestarts,
            @NonNull String reason) {
        if (completedRestarts >= MAX_CLOUD_CHALLENGE_RESTARTS) {
            return failedFuture(new IOException(
                    "Sprut.hub password-proof compatibility retry limit reached"));
        }
        int nextRestart = completedRestarts + 1;
        DiagnosticJournal.warn("spruthub.session",
                reason + "; requesting fresh challenge " + nextRestart + "/"
                        + MAX_CLOUD_CHALLENGE_RESTARTS);
        current.clearSession();
        return current.call(SprutProtocolAdapter.buildAuthParams())
                .thenCompose(first -> {
                    requireQuestion(first, "auth", "QUESTION_TYPE_EMAIL");
                    return current.call(SprutProtocolAdapter.buildAuthAnswerParams(
                            prefs.sprutEmail.get().trim()));
                })
                .thenCompose(email -> answerPasswordQuestion(
                        current, email, dialogue, nextRestart));
    }

    static boolean hasParserUnsafeProofCharacters(@NonNull String answer) {
        if (answer.isEmpty()) return true;
        char first = answer.charAt(0);
        boolean safeTokenStart = (first >= 'A' && first <= 'Z')
                || (first >= 'a' && first <= 'z')
                || (first >= '0' && first <= '9');
        return !safeTokenStart || answer.indexOf('/') >= 0;
    }

    static boolean isChallengeResultParserFailure(@NonNull Throwable failure) {
        if (!(failure instanceof SprutHubRpcClient.RpcException)) return false;
        SprutHubRpcClient.RpcException rpc = (SprutHubRpcClient.RpcException) failure;
        if (rpc.code != -32602) return false;
        String message = rpc.getMessage();
        if (message == null) return false;
        String normalized = message.toLowerCase(Locale.ROOT);
        return normalized.contains("failed to parse")
                && normalized.contains("character format")
                && normalized.contains("result");
    }

    @NonNull
    private CompletableFuture<String> authenticateLegacy(@NonNull SprutHubRpcClient current) {
        return current.call(SprutProtocolAdapter.buildLegacyLoginParams(
                        prefs.sprutEmail.get().trim()))
                .thenCompose(login -> {
                    requireQuestion(login, "login", "QUESTION_TYPE_PASSWORD");
                    return current.call(SprutProtocolAdapter.buildAuthAnswerParams(
                            prefs.sprutPassword.get()));
                })
                .thenApply(this::extractToken);
    }

    @NonNull
    private CompletableFuture<Void> selectHub(@NonNull SprutHubRpcClient current,
                                              @NonNull String token) {
        JSONObject hubList = object("hub", object("list", new JSONObject()));
        return current.call(hubList).handle((response, failure) -> {
            String configured = prefs.sprutHubSerial.get().trim();
            if (failure != null) {
                // The official relay guarantees hub.list. Do not hide a cloud protocol error and
                // then misleadingly report it as room.list/accessory.list during the snapshot.
                if (current.isOfficialCloud()) throw new CompletionException(failure);
                selectedSessionSerial = configured;
                current.setSession(token, configured);
                return (Void) null;
            }
            JSONObject body = commandBody(response, "hub", "list");
            JSONArray hubs = body == null ? null : body.optJSONArray("hubs");
            // The cloud relay may retain an old offline row and a current online row for the
            // same physical serial. Scan duplicate rows instead of stopping at the first match.
            JSONObject configuredRow = configured.isEmpty()
                    ? null : SprutHubSelection.select(hubs, configured);
            JSONObject selected = SprutHubSelection.selectForSession(hubs, configured);
            if (current.isOfficialCloud() && selected == null) {
                throw new CompletionException(new IOException(configured.isEmpty()
                        ? "hub.list: account has no hubs"
                        : "hub.list: configured hub " + configured + " was not found"));
            }
            String selectedSerial = configured;
            if (selected != null) {
                selectedSerial = firstNonBlank(SprutHubSelection.serialOf(selected), configured);
                if (!configured.isEmpty() && selected != configuredRow) {
                    DiagnosticJournal.warn("spruthub.session",
                            "saved hub route is stale; using the account's only online hub "
                                    + maskedSerial(selectedSerial) + " for this session");
                    updateState(State.AUTHENTICATING,
                            "saved hub route is stale; using the only online hub");
                }
                if (SprutHubSelection.presenceOf(selected)
                        == SprutHubSelection.Presence.OFFLINE) {
                    // Presence is relay metadata, not command authorization. Probe the actual
                    // hub-routed RPC; it gives an authoritative error and also tolerates stale
                    // duplicate rows returned by hub.list.
                    Log.w(TAG, "Selected hub row is marked offline; probing route anyway: serial="
                            + selectedSerial + ", lastSeen=" + selected.opt("lastSeen"));
                    updateState(State.AUTHENTICATING,
                            "hub metadata says offline; probing current route");
                }
                JSONObject version = selected.optJSONObject("version");
                JSONObject currentVersion = version == null ? null : version.optJSONObject("current");
                if (currentVersion != null && currentVersion.has("revision")) {
                    hubRevision = currentVersion.optInt("revision", hubRevision);
                } else if (version != null && version.has("revision")) {
                    // Older hubs expose version.revision without the nested current object.
                    hubRevision = version.optInt("revision", hubRevision);
                } else if (selected.has("revision")) {
                    hubRevision = selected.optInt("revision", hubRevision);
                }
            }
            // Blank in settings intentionally means auto-select on every reconnect. Older builds
            // silently wrote the discovered value back to preferences, which recreated the exact
            // stale-serial failure users worked around by clearing this field.
            selectedSessionSerial = selectedSerial;
            // Preserve the token already held by the transport while adding the selected serial.
            current.setSession(token, selectedSerial);
            return (Void) null;
        });
    }

    @NonNull
    private CompletableFuture<JSONObject> registerClientInfoBestEffort(
            @NonNull SprutHubRpcClient current) {
        return current.registerClientInfo().handle((value, failure) -> {
            if (failure == null) return value;
            // clientInfo is advisory on older/newer relays. The routed room/accessory requests
            // below are authoritative and provide the real compatibility verdict.
            DiagnosticJournal.warn("spruthub.session",
                    "server.clientInfo was unavailable; continuing with routed snapshot: "
                            + safeMessage(unwrap(failure)));
            return new JSONObject();
        });
    }

    @NonNull
    private CompletableFuture<SprutCatalog> syncSnapshot(@NonNull SprutHubRpcClient current,
                                                         long expectedGeneration) {
        synchronized (lock) {
            if (!isCurrent(current, expectedGeneration)) {
                return failedFuture(new IOException("Superseded connection"));
            }
            CompletableFuture<SprutCatalog> existing = snapshotInFlight;
            if (existing != null && !existing.isDone()) return existing;

            updateState(State.SYNCING, "loading current device snapshot");
            final long expectedSnapshotEpoch = ++snapshotEpoch;
            synchronized (catalogLock) {
                loadingSnapshotEpoch = expectedSnapshotEpoch;
                bufferedEvents.clear();
                bufferedEventOverflow = false;
            }

            CompletableFuture<JSONObject> rooms = current.readCatalogList(
                    SprutProtocolAdapter.buildRoomListParams());
            String primaryExpand = current.isOfficialCloud()
                    ? SprutProtocolAdapter.EXPAND_COMMA : SprutProtocolAdapter.EXPAND_PLUS;
            String fallbackExpand = current.isOfficialCloud()
                    ? SprutProtocolAdapter.EXPAND_PLUS : SprutProtocolAdapter.EXPAND_COMMA;
            CompletableFuture<JSONObject> accessories = current.readCatalogList(
                            SprutProtocolAdapter.buildAccessoryListParams(primaryExpand))
                    .<CompletableFuture<JSONObject>>handle((value, failure) -> {
                        if (failure == null) return CompletableFuture.completedFuture(value);
                        // Only a protocol rejection can indicate unsupported expand syntax.
                        Throwable cause = unwrap(failure);
                        if (!(cause instanceof SprutHubRpcClient.RpcException)
                                || SprutCatalogRead.retryReason(cause) != null || !current.isOpen()) {
                            return failedFuture(cause);
                        }
                        return current.readCatalogList(
                                SprutProtocolAdapter.buildAccessoryListParams(fallbackExpand));
                    }).thenCompose(stage -> stage);
            CompletableFuture<JSONObject> serviceTypes = current.call(
                            object("service", object("types", new JSONObject())), 20_000L)
                    .exceptionally(ignored -> new JSONObject());

            CompletableFuture<SprutCatalog> result = rooms
                    .thenCombine(accessories, SnapshotParts::new)
                    .thenCombineAsync(serviceTypes, (parts, types) -> {
                        if (!isCurrent(current, expectedGeneration)) {
                            throw new CompletionException(
                                    new IOException("Superseded connection"));
                        }
                        SprutCatalog parsed = SprutProtocolAdapter.parseCatalog(parts.rooms,
                                parts.accessories);
                        synchronized (catalogLock) {
                            if (loadingSnapshotEpoch != expectedSnapshotEpoch) {
                                throw new CompletionException(
                                        new IOException("Superseded Sprut.hub snapshot"));
                            }
                            if (bufferedEventOverflow) {
                                loadingSnapshotEpoch = 0L;
                                bufferedEvents.clear();
                                throw new CompletionException(new IOException(
                                        "Too many Sprut.hub updates during snapshot"));
                            }
                            // Events can arrive after the server began preparing the list response.
                            // Replay them over that list before publishing one authoritative snapshot.
                            for (JSONObject event : bufferedEvents) {
                                int expectedUpdates =
                                        SprutProtocolAdapter.parseEventUpdates(event).size();
                                int appliedUpdates =
                                        SprutProtocolAdapter.applyEventUpdate(parsed, event);
                                if (appliedUpdates != expectedUpdates) {
                                    loadingSnapshotEpoch = 0L;
                                    bufferedEvents.clear();
                                    throw new CompletionException(new IOException(
                                            "Sprut.hub changed devices during snapshot"));
                                }
                            }
                            bufferedEvents.clear();
                            catalog = parsed;
                            sessionSynced = true;
                            loadingSnapshotEpoch = 0L;
                        }
                        JSONObject cached = new JSONObject();
                        try {
                            cached.put("schema", 1);
                            cached.put("savedAt", System.currentTimeMillis());
                            cached.put("hubSerial", selectedSessionSerial);
                            cached.put("revision", hubRevision);
                            cached.put("rooms", parts.rooms);
                            cached.put("accessories", parts.accessories);
                            cached.put("serviceTypes", types);
                            catalogStore.save(cached);
                        } catch (JSONException | IOException e) {
                            Log.w(TAG, "Could not persist Sprut.hub catalog", e);
                        }
                        lastSynced = true;
                        reconnectAttempt = 0;
                        replaceRegistrySnapshot(parsed, true);
                        applyAllBindings(parsed, true);
                        listener.onCatalogChanged(parsed);
                        updateState(State.ONLINE,
                                parsed.accessories().size() + " devices synchronized");
                        return parsed;
                    }, scheduler);
            snapshotInFlight = result;
            result.whenComplete((ignored, failure) -> {
                synchronized (lock) {
                    if (snapshotInFlight == result) snapshotInFlight = null;
                }
                if (failure != null) {
                    synchronized (catalogLock) {
                        if (loadingSnapshotEpoch == expectedSnapshotEpoch) {
                            loadingSnapshotEpoch = 0L;
                            bufferedEvents.clear();
                            bufferedEventOverflow = false;
                        }
                    }
                    failCurrentSession(current, expectedGeneration, failure);
                }
            });
            return result;
        }
    }

    private void handleEventOrBuffer(@NonNull JSONObject event) {
        List<SprutProtocolAdapter.EventUpdate> updates =
                SprutProtocolAdapter.parseEventUpdates(event);
        if (updates.isEmpty()) return;
        SprutCatalog current;
        boolean needsRefresh;
        synchronized (catalogLock) {
            if (loadingSnapshotEpoch != 0L) {
                if (bufferedEvents.size() >= MAX_BUFFERED_EVENTS) {
                    bufferedEventOverflow = true;
                } else {
                    try {
                        bufferedEvents.add(new JSONObject(event.toString()));
                    } catch (JSONException malformed) {
                        bufferedEventOverflow = true;
                    }
                }
                return;
            }
            if (!sessionSynced) return;
            current = catalog;
            int applied = SprutProtocolAdapter.applyEventUpdate(current, event);
            needsRefresh = applied != updates.size();
        }
        for (SprutProtocolAdapter.EventUpdate update : updates) {
            SprutCatalog.Characteristic characteristic = current.find(update.path());
            if (characteristic != null) {
                values.upsert(toConnectorValue(current, characteristic, true));
                listener.onCharacteristicChanged(update.path());
            }
            applyBindingsForPath(current, update.path(), true);
        }
        if (needsRefresh && !stopped && current == catalog) {
            // A newly-added device/characteristic is not present in the immutable indexes.
            // A coalesced authoritative refresh discovers it; events during that refresh buffer.
            refreshCatalog();
        }
    }

    private void applyAllBindings(@NonNull SprutCatalog source, boolean fresh) {
        for (HaBrickConfig item : configuredMain) {
            applyMainBinding(item, source, fresh, null);
        }
        for (PopupItemConfig item : configuredPopup) {
            applyPopupBinding(item, source, fresh, null);
        }
    }

    private void applyBindingsForPath(@NonNull SprutCatalog source, @NonNull SprutPath changed,
                                      boolean fresh) {
        for (HaBrickConfig item : configuredMain) {
            applyMainBinding(item, source, fresh, changed);
        }
        for (PopupItemConfig item : configuredPopup) {
            applyPopupBinding(item, source, fresh, changed);
        }
    }

    private void applyMainBinding(HaBrickConfig item, SprutCatalog source, boolean fresh,
                                  @Nullable SprutPath changed) {
        SourceBinding binding = item.sourceBinding;
        if (!isSprutFamily(binding)) return;
        if (!isSprut(binding)) {
            markTargetStale(AutomationContract.SCOPE_MAIN, item.id);
            return;
        }
        SprutPath path = parsePath(binding.resourceId);
        if (changed != null && (path == null || !changed.equals(path))) return;
        if (path == null) {
            markTargetStale(AutomationContract.SCOPE_MAIN, item.id);
            return;
        }
        SprutCatalog.Characteristic characteristic = source.find(path);
        if (characteristic == null) {
            markTargetStale(AutomationContract.SCOPE_MAIN, item.id);
            return;
        }
        applyMapped(AutomationContract.SCOPE_MAIN, item.id, characteristic, binding,
                item.displayRules, item.actionBinding != null && item.actionBinding.isBound(),
                fresh);
    }

    private void applyPopupBinding(PopupItemConfig item, SprutCatalog source, boolean fresh,
                                   @Nullable SprutPath changed) {
        SourceBinding binding = item.sourceBinding;
        if (!isSprutFamily(binding)) return;
        if (!isSprut(binding)) {
            markTargetStale(AutomationContract.SCOPE_POPUP, item.automationId);
            return;
        }
        SprutPath path = parsePath(binding.resourceId);
        if (changed != null && (path == null || !changed.equals(path))) return;
        if (path == null) {
            markTargetStale(AutomationContract.SCOPE_POPUP, item.automationId);
            return;
        }
        SprutCatalog.Characteristic characteristic = source.find(path);
        if (characteristic == null) {
            markTargetStale(AutomationContract.SCOPE_POPUP, item.automationId);
            return;
        }
        applyMapped(AutomationContract.SCOPE_POPUP, item.automationId, characteristic, binding,
                item.displayRules, item.actionBinding != null && item.actionBinding.isBound(),
                fresh);
    }

    private void applyMapped(String scope, String id, SprutCatalog.Characteristic characteristic,
                             SourceBinding binding, @Nullable RuleSet configuredRules,
                             boolean hasAction, boolean fresh) {
        try {
            Input input = values.resolve(binding);
            RuleSet rules = configuredRules == null ? ScenarioPresets.raw() : configuredRules;
            Result result = rules.evaluate(input, values);
            Output output = result.output;
            String text = result.renderedText == null
                    ? String.valueOf(characteristic.currentValue()) : result.renderedText;
            if (!binding.unitSuffix.isEmpty() && !text.endsWith(binding.unitSuffix)) {
                text += binding.unitSuffix;
            } else if (binding.unitSuffix.isEmpty() && !characteristic.unit().isEmpty()
                    && !text.endsWith(characteristic.unit())
                    && SourceBinding.PRESENTATION_TEMPERATURE.equals(binding.presentation)) {
                text += " " + characteristic.unit();
            }
            JSONObject patch = new JSONObject();
            patch.put("text", text);
            patch.put("color", output.textColor == null ? JSONObject.NULL : output.textColor);
            patch.put("icon", output.icon == null ? JSONObject.NULL : output.icon);
            patch.put("background_color", output.backgroundColor == null
                    ? JSONObject.NULL : output.backgroundColor);
            patch.put("visible", output.visible == null || output.visible);
            patch.put("action_enabled", output.actionEnabled == null
                    ? hasAction : hasAction && output.actionEnabled);
            patch.put("fresh", fresh);
            patch.put("source", ConnectorType.SPRUTHUB.jsonName());
            patch.put("updated_at", System.currentTimeMillis());
            states.apply(scope, id, patch);
            listener.onStateChanged(scope, id);
        } catch (JSONException | IllegalArgumentException e) {
            Log.w(TAG, "Could not map Sprut.hub value " + characteristic.path(), e);
        }
    }

    private void markBoundStatesStale() {
        for (HaBrickConfig item : configuredMain) {
            if (!isSprutFamily(item.sourceBinding)) continue;
            states.markStale(AutomationContract.SCOPE_MAIN, item.id);
            listener.onStateChanged(AutomationContract.SCOPE_MAIN, item.id);
        }
        for (PopupItemConfig item : configuredPopup) {
            if (!isSprutFamily(item.sourceBinding)) continue;
            states.markStale(AutomationContract.SCOPE_POPUP, item.automationId);
            listener.onStateChanged(AutomationContract.SCOPE_POPUP, item.automationId);
        }
    }

    private void markTargetStale(String scope, String id) {
        states.markStale(scope, id);
        listener.onStateChanged(scope, id);
    }

    private void loadCachedCatalog(@NonNull String expectedSignature) {
        long expectedGeneration = generation;
        String expectedHubSerial = prefs.sprutHubSerial.get().trim();
        if (stopped || !prefs.sprutEnabled.get()
                || !expectedSignature.equals(signature)) return;
        JSONObject cached = catalogStore.load();
        if (cached == null) return;
        String cachedHubSerial = cached.optString("hubSerial", "").trim();
        if (!expectedHubSerial.isEmpty() && !expectedHubSerial.equals(cachedHubSerial)) return;
        JSONObject rooms = cached.optJSONObject("rooms");
        JSONObject accessories = cached.optJSONObject("accessories");
        if (rooms == null || accessories == null) return;
        try {
            SprutCatalog parsed = SprutProtocolAdapter.parseCatalog(rooms, accessories);
            synchronized (catalogLock) {
                // Cache is only an offline device picker. Persisted AutomationState already shows
                // stale tile text, so publishing thousands of cached characteristic values here
                // only races the authoritative snapshot and burns CPU. Never overwrite a live or
                // in-flight snapshot, a changed connector identity, or a selected hub revision.
                if (stopped || sessionSynced || loadingSnapshotEpoch != 0L
                        || expectedGeneration != generation
                        || !expectedSignature.equals(signature)) return;
                catalog = parsed;
                if (hubRevision == Integer.MAX_VALUE) {
                    hubRevision = cached.optInt("revision", hubRevision);
                }
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Ignored incompatible Sprut.hub cache", e);
        }
    }

    private void scheduleCachedCatalogLoad(@NonNull String expectedSignature) {
        // A disabled connector has no renderer or action consumer. Do not spend memory parsing a
        // 500-device cache merely because the base status widget process was started.
        if (!prefs.sprutEnabled.get()) return;
        synchronized (lock) {
            if (expectedSignature.equals(cachedCatalogLoadSignature)) return;
            cachedCatalogLoadSignature = expectedSignature;
        }
        try {
            // Parse immediately, but stay serialized on this controller's background-priority
            // worker so a large cache never blocks the visual/main thread.
            scheduler.execute(() -> loadCachedCatalog(expectedSignature));
        } catch (RejectedExecutionException ignored) {
            // stop() won a race with settings; there is no cache consumer left.
        }
    }

    private void scheduleReconnect(long expectedGeneration) {
        synchronized (lock) {
            if (stopped || expectedGeneration != generation || !isConfigured() || client != null) return;
            long ticket = reconnectGate.arm();
            if (ticket == 0L) return;
            int index = Math.min(reconnectAttempt++, RECONNECT_DELAYS_MS.length - 1);
            long base = RECONNECT_DELAYS_MS[index];
            long jitter = (long) (base * (Math.random() * 0.4d - 0.2d));
            long delayMs = Math.max(500L, base + jitter);
            long scheduledAt = SystemClock.elapsedRealtime();
            DiagnosticJournal.info("spruthub.recovery", "reconnect scheduled; delay_ms=" + delayMs);
            try {
                reconnectFuture = recoveryScheduler.schedule(() -> {
                    synchronized (lock) {
                        if (!reconnectGate.take(ticket)) return;
                        reconnectFuture = null;
                        if (stopped || expectedGeneration != generation || !isConfigured() || client != null) return;
                        DiagnosticJournal.info("spruthub.recovery", "reconnect timer; actual_ms="
                                + (SystemClock.elapsedRealtime() - scheduledAt));
                        connectLocked(expectedGeneration);
                    }
                }, delayMs, TimeUnit.MILLISECONDS);
            } catch (RejectedExecutionException ignored) {
                reconnectGate.take(ticket);
                // Normal when a late disconnect callback races with service shutdown.
            }
        }
    }


    /** A fresh network only advances an already-authorized pending reconnect. */
    public void onNetworkAvailable() {
        final long expectedGeneration;
        final long ticket;
        synchronized (lock) {
            expectedGeneration = generation;
            ticket = reconnectGate.pending();
            if (stopped || ticket == 0L || client != null) return;
        }
        try {
            recoveryScheduler.execute(() -> {
                synchronized (lock) {
                    if (stopped || expectedGeneration != generation || !isConfigured()
                            || client != null || !reconnectGate.take(ticket)) return;
                    if (reconnectFuture != null) reconnectFuture.cancel(false);
                    reconnectFuture = null;
                    DiagnosticJournal.info("spruthub.recovery", "pending reconnect advanced by network");
                    connectLocked(expectedGeneration);
                }
            });
        } catch (RejectedExecutionException ignored) { }
    }

    private void failCurrentSession(@NonNull SprutHubRpcClient current,
                                    long expectedGeneration, @NonNull Throwable failure) {
        synchronized (lock) {
            if (!isCurrent(current, expectedGeneration)) return;
            sessionSynced = false;
            lastSynced = false;
            closeClientLocked();
        }
        values.markConnectorStale(ConnectorType.SPRUTHUB,
                SourceBinding.DEFAULT_CONNECTOR_ID);
        markBoundStatesStale();
        updateState(State.ERROR, "sync failed: " + safeMessage(unwrap(failure)));
        scheduleReconnect(expectedGeneration);
    }

    private void closeClientLocked() {
        reconnectGate.cancel();
        if (reconnectFuture != null) reconnectFuture.cancel(false);
        reconnectFuture = null;
        SprutHubRpcClient old = client;
        client = null;
        if (authDialogue != null) {
            authDialogue.close();
            authDialogue = null;
        }
        snapshotEpoch++;
        snapshotInFlight = null;
        synchronized (catalogLock) {
            loadingSnapshotEpoch = 0L;
            bufferedEvents.clear();
            bufferedEventOverflow = false;
        }
        if (old != null) old.close();
    }

    private boolean isConfigured() {
        return prefs.sprutEnabled.get()
                && !prefs.sprutWebSocketUrl.get().trim().isEmpty()
                && !prefs.sprutEmail.get().trim().isEmpty()
                && !prefs.sprutPassword.get().isEmpty();
    }

    private String settingsSignature() {
        return prefs.sprutEnabled.get() + "|" + prefs.sprutWebSocketUrl.get() + "|"
                + prefs.sprutEmail.get() + "|" + prefs.sprutPassword.get() + "|"
                + prefs.sprutHubSerial.get() + "|" + prefs.sprutKeepAwake.get();
    }

    @SuppressWarnings("deprecation")
    private void acquireLocks() {
        PowerManager power = context.getSystemService(PowerManager.class);
        if (power != null) {
            wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,
                    "StatusWidgetHA:spruthub");
            wakeLock.setReferenceCounted(false);
            wakeLock.acquire();
        }
        WifiManager wifi = context.getSystemService(WifiManager.class);
        if (wifi != null) {
            wifiLock = wifi.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF,
                    "StatusWidgetHA:spruthub");
            wifiLock.setReferenceCounted(false);
            wifiLock.acquire();
        }
    }

    private void releaseLocks() {
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        if (wifiLock != null && wifiLock.isHeld()) wifiLock.release();
        wakeLock = null;
        wifiLock = null;
    }

    private void updateState(State state, String detail) {
        lastDetail = detail == null ? "" : detail;
        if (state != State.ONLINE) lastSynced = false;
        String message = state + (lastDetail.isEmpty() ? "" : ": " + lastDetail);
        if (state == State.ERROR) {
            DiagnosticJournal.warn("spruthub.state", message);
        } else if (state == State.CONNECTING || state == State.AUTHENTICATING
                || state == State.SYNCING) {
            DiagnosticJournal.debug("spruthub.state", message);
        } else {
            DiagnosticJournal.info("spruthub.state", message);
        }
        listener.onConnectionChanged(state, lastDetail);
    }

    private void requireQuestion(JSONObject response, String operation, String expected) {
        String actual = questionType(response, operation);
        if (!expected.equals(actual)) {
            throw new CompletionException(new IOException(
                    "Expected " + expected + ", got " + actual));
        }
    }

    @NonNull
    private String questionType(JSONObject response, String operation) {
        JSONObject body = commandBody(response, "account", operation);
        JSONObject question = body == null ? null : body.optJSONObject("question");
        return question == null ? "" : question.optString("type", "");
    }

    private String extractToken(JSONObject response) {
        JSONObject answer = commandBody(response, "account", "answer");
        if (answer == null || !"ACCOUNT_RESPONSE_SUCCESS".equals(
                answer.optString("status", ""))) {
            throw new CompletionException(new IOException("Sprut.hub authentication failed"));
        }
        String token = answer.optString("token", "").trim();
        if (token.isEmpty()) throw new CompletionException(new IOException("Missing auth token"));
        return token;
    }

    @Nullable
    private static JSONObject commandBody(JSONObject response, String group, String operation) {
        JSONObject result = response.optJSONObject("result");
        if (result == null) result = response;
        JSONObject groupNode = result.optJSONObject(group);
        return groupNode == null ? null : groupNode.optJSONObject(operation);
    }

    @Nullable private static SprutPath parsePath(String raw) {
        try { return SprutPath.parse(raw); }
        catch (IllegalArgumentException ignored) { return null; }
    }

    @NonNull
    private static String maskedSerial(@Nullable String serial) {
        String value = serial == null ? "" : serial.trim();
        if (value.length() <= 4) return value.isEmpty() ? "<unknown>" : "****";
        return "…" + value.substring(value.length() - 4);
    }

    private static boolean isSprut(@Nullable SourceBinding binding) {
        return isSprutFamily(binding) && binding.isBound()
                && SourceBinding.DEFAULT_CONNECTOR_ID.equals(binding.connectorId);
    }

    private static boolean isSprutFamily(@Nullable SourceBinding binding) {
        return binding != null && binding.connectorType == ConnectorType.SPRUTHUB;
    }

    private static JSONObject object(Object... pairs) {
        JSONObject result = new JSONObject();
        try {
            for (int i = 0; i < pairs.length; i += 2) {
                result.put(String.valueOf(pairs[i]), pairs[i + 1]);
            }
            return result;
        } catch (JSONException impossible) {
            throw new IllegalArgumentException(impossible);
        }
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) return value.trim();
        }
        return "";
    }

    private static Throwable unwrap(Throwable failure) {
        Throwable current = failure;
        while ((current instanceof CompletionException
                || current instanceof java.util.concurrent.ExecutionException)
                && current.getCause() != null) current = current.getCause();
        return current;
    }

    private static <T> CompletableFuture<T> failedFuture(Throwable failure) {
        CompletableFuture<T> result = new CompletableFuture<>();
        result.completeExceptionally(failure);
        return result;
    }

    private static String safeMessage(Throwable failure) {
        String message = failure.getMessage();
        return message == null || message.trim().isEmpty()
                ? failure.getClass().getSimpleName() : message;
    }

    private void replaceRegistrySnapshot(@NonNull SprutCatalog source, boolean fresh) {
        ArrayList<ConnectorValue> snapshot = new ArrayList<>(source.characteristics().size());
        for (SprutCatalog.Characteristic characteristic : source.characteristics()) {
            snapshot.add(toConnectorValue(source, characteristic, fresh));
        }
        values.replaceSnapshot(ConnectorType.SPRUTHUB, SourceBinding.DEFAULT_CONNECTOR_ID,
                snapshot);
    }

    @NonNull
    private ConnectorValue toConnectorValue(@NonNull SprutCatalog source,
                                            @NonNull SprutCatalog.Characteristic characteristic,
                                            boolean fresh) {
        SprutPath path = characteristic.path();
        SprutCatalog.Accessory accessory = source.findAccessory(path.accessoryId());
        SprutCatalog.Service service = source.findService(path.accessoryId(), path.serviceId());
        LinkedHashMap<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("accessory_id", path.accessoryId());
        attributes.put("service_id", path.serviceId());
        attributes.put("characteristic_id", path.characteristicId());
        attributes.put("accessory_name", accessory == null ? "" : accessory.name());
        attributes.put("service_name", service == null ? "" : service.name());
        attributes.put("service_type", characteristic.serviceType());
        attributes.put("characteristic_name", characteristic.name());
        attributes.put("characteristic_type", characteristic.type());
        attributes.put("format", characteristic.format());
        attributes.put("events", characteristic.events());
        attributes.put("visible", characteristic.visible());
        attributes.put("hidden", characteristic.hidden());
        if (characteristic.minValue() != null) {
            attributes.put("min_value", characteristic.minValue());
        }
        if (characteristic.maxValue() != null) {
            attributes.put("max_value", characteristic.maxValue());
        }
        if (characteristic.minStep() != null) {
            attributes.put("min_step", characteristic.minStep());
        }
        boolean online = accessory == null || accessory.online();
        attributes.put("online", online);
        Object raw = characteristic.currentValue();
        return new ConnectorValue(ConnectorType.SPRUTHUB, SourceBinding.DEFAULT_CONNECTOR_ID,
                path.toString(), raw, fresh, online && characteristic.readable() && raw != null,
                characteristic.readable(), characteristic.writable(),
                characteristic.valueType().name(), characteristic.unit(), attributes,
                System.currentTimeMillis());
    }

    private static final class SnapshotParts {
        final JSONObject rooms;
        final JSONObject accessories;
        SnapshotParts(JSONObject rooms, JSONObject accessories) {
            this.rooms = rooms;
            this.accessories = accessories;
        }
    }
}
