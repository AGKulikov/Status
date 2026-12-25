/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.LinkProperties;
import android.os.Process;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.Debug;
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
    @Nullable private SprutCatalogPersistence.Session catalogSession;
    private final Listener listener;
    private final String clientId;
    private final SprutNetworkDiagnostics networkDiagnostics;
    @Nullable private volatile SprutCloudTransport.Policy cloudPolicy;
    @Nullable private SprutDefaultNetworkObserver networkObserver;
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
    private final SprutStartupTrace startupTrace = new SprutStartupTrace();
    @Nullable private ScheduledFuture<?> reconnectFuture;
    @Nullable private ScheduledFuture<?> networkRecoveryFuture;
    private long networkRecoveryTicket;
    private static final int DNS_BUDGET_RECHECKS = 20;
    private static final int DNS_ROUTE_RECHECKS = 24;
    private int dnsRouteRechecks;
    private boolean canAdvanceDnsCheck;
    private boolean awaitingDnsValidation;
    private long dnsLookupStarted;
    private boolean earlyWifiInspection;
    private boolean wifiHandoverChecked;
    private static final long DNS_HINT_DELAY_MS = 150L;
    @Nullable private ScheduledFuture<?> failedRouteWatch;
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
    @Nullable private SprutAuthAttempt authAttempt;
    private long connectionSequence;
    private volatile long activeConnectionId;

    public SprutHubController(@NonNull Context context, @NonNull Preferences prefs,
                              @NonNull AutomationStateStore states,
                              @NonNull ConnectorValueRegistry values,
                              @NonNull Listener listener) {
        this.context = context.getApplicationContext();
        networkDiagnostics = new SprutNetworkDiagnostics(this::readNetwork,
                SystemClock::elapsedRealtime);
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
            closeNetworkObserverLocked();
            generation++;
            cloudPolicy = null;
            startupTrace.configured(generation, SystemClock.elapsedRealtime());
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
            closeNetworkObserverLocked();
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
            closeNetworkObserverLocked();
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
        connectLocked(expectedGeneration, null);
    }

    private void connectLocked(long expectedGeneration, @Nullable SprutDnsRecovery.Route handover) {
        if (stopped || expectedGeneration != generation) return;
        // A newly opened socket is never allowed to inherit command authority from the previous
        // authenticated session. Only syncSnapshot() promotes it again after a full snapshot.
        sessionSynced = false;
        lastSynced = false;
        final long attemptStarted = SystemClock.elapsedRealtime();
        final long connectionId = ++connectionSequence;
        activeConnectionId = connectionId;
        catalogSession = catalogStore.beginSession();
        startNetworkObserverLocked(expectedGeneration);
        DiagnosticJournal.info("spruthub.recovery", "connect attempt=" + (reconnectAttempt + 1)
                + ", connection_id=" + connectionId + ", generation=" + expectedGeneration
                + startupTrace.attempt(expectedGeneration, connectionId, attemptStarted));
        updateState(State.CONNECTING, "connecting");
        final SprutHubRpcClient[] owner = new SprutHubRpcClient[1];
        final SprutHubRpcClient next;
        final SprutDnsRecovery dns = new SprutDnsRecovery(this::readRecoveryRoute,
                () -> watchLookup(owner[0], expectedGeneration));
        try {
            String url = SprutHubRpcClient.normalizeUrl(prefs.sprutWebSocketUrl.get());
            boolean official = url.startsWith("wss://") && SprutHubRpcClient.envelopeModeForUrl(url)
                    == SprutHubRpcClient.EnvelopeMode.OFFICIAL_CLOUD;
            if (!official) cloudPolicy = null;
            else if (cloudPolicy == null) cloudPolicy = new SprutCloudTransport.Policy();
            else if (handover != null) cloudPolicy.resetFailures();
            SprutCloudTransport cloudResolver = official ? new SprutCloudTransport(dns, okhttp3.Dns.SYSTEM,
                    detail -> DiagnosticJournal.info("spruthub.recovery",
                            "connection_id=" + connectionId + ", " + detail)) : null;
            okhttp3.Dns resolver = cloudResolver != null ? cloudResolver : okhttp3.Dns.SYSTEM;
            next = new SprutHubRpcClient(url, clientId,
                    new SprutHubRpcClient.Listener() {
                        @Override public void onOpen() {
                            SprutHubRpcClient source = owner[0];
                            synchronized (lock) {
                                if (!isCurrent(source, expectedGeneration)) return;
                                if (cloudPolicy != null && source.usesEthernet()) cloudPolicy.clear();
                                else if (cloudPolicy != null) cloudPolicy.resetFailures();
                            }
                            authenticateAndSync(source, expectedGeneration, attemptStarted, connectionId);
                        }

                        @Override public void onEvent(@NonNull JSONObject event) {
                            if (!isCurrent(owner[0], expectedGeneration)) return;
                            handleEventOrBuffer(event);
                        }

                        @Override public void onDisconnected(@NonNull String detail) {
                            SprutHubRpcClient source = owner[0];
                            synchronized (lock) {
                                if (!isCurrent(source, expectedGeneration)) return;
                                if (cloudPolicy != null) cloudPolicy.failed(dns.failedRoute(),
                                        source.usedAlternateNetwork(), SystemClock.elapsedRealtime(),
                                        cloudResolver == null ? 0L : cloudResolver.failedLookupMillis());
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
                            scheduleReconnect(expectedGeneration, dns.failedRoute(), handover,
                                    dns.failedRoute() == null && source.usesWifi());
                        }
                    }, new SprutTransportTrace(expectedGeneration, connectionId,
                            SystemClock::elapsedRealtime, DiagnosticJournal::recordingState,
                            networkDiagnostics::sample,
                            detail -> DiagnosticJournal.info("spruthub.session", detail)),
                    dns, resolver);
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
                                     long attemptStarted, long connectionId) {
        updateState(State.AUTHENTICATING, "authorizing");
        authenticate(current)
                .thenCompose(token -> {
                    if (!isCurrent(current, expectedGeneration)) {
                        throw new CompletionException(new IOException("Superseded connection"));
                    }
                    DiagnosticJournal.info("spruthub.recovery", "authenticated; connection_id=" + connectionId
                            + ", generation=" + expectedGeneration + ", since_connect_ms="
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
                        long onlineAt = SystemClock.elapsedRealtime();
                        DiagnosticJournal.info("spruthub.recovery", "online; connection_id=" + connectionId
                                + ", generation=" + expectedGeneration + ", since_connect_ms="
                                + (onlineAt - attemptStarted)
                                + startupTrace.online(expectedGeneration, connectionId, onlineAt));
                    }
                });
    }

    @NonNull
    private CompletableFuture<String> authenticate(@NonNull SprutHubRpcClient current) {
        final SprutCloudChallenge dialogue;
        final SprutAuthAttempt attempt;
        final String email;
        final String password;
        synchronized (lock) {
            if (!isCurrent(current, generation) || !current.isOpen()) {
                return failedFuture(new IOException("Superseded Sprut.hub authentication"));
            }
            if (authAttempt != null && !authAttempt.isFinished()) return authAttempt.result;
            email = prefs.sprutEmail.get().trim();
        }
        // OkHttp's onOpen runs off the UI thread. Keystore may block for seconds. Never
        // hold the controller lock across that call: stop/reconfigure must still proceed.
        password = prefs.sprutPassword.get();
        synchronized (lock) {
            if (!isCurrent(current, generation) || !current.isOpen()
                    || !email.equals(prefs.sprutEmail.get().trim())) {
                return failedFuture(new IOException("Superseded Sprut.hub authentication"));
            }
            if (authAttempt != null && !authAttempt.isFinished()) return authAttempt.result;
            if (password.isEmpty()) {
                return failedFuture(new IOException("Sprut.hub credential unavailable"));
            }
            dialogue = new SprutCloudChallenge(password);
            attempt = new SprutAuthAttempt(activeConnectionId, generation,
                    SystemClock::elapsedRealtime,
                    current.diagnosticSink(), dialogue::close);
            authDialogue = dialogue;
            authAttempt = attempt;
        }
        attempt.record("begin", "max_fresh_challenge_restarts="
                + SprutAuthAttempt.MAX_CHALLENGE_RESTARTS + ", max_proof_attempts="
                + (SprutAuthAttempt.MAX_CHALLENGE_RESTARTS + 1));
        try {
            attempt.attachDeadline(recoveryScheduler.schedule(() -> {
                synchronized (lock) {
                    attempt.fail(new java.net.SocketTimeoutException("Authentication deadline"), "deadline");
                }
            }, attempt.remainingMillis(), TimeUnit.MILLISECONDS));
        } catch (RejectedExecutionException closed) {
            synchronized (lock) { attempt.fail(closed, "scheduler_closed"); }
            return attempt.result;
        }
        if (current.hasBoundNetwork()) watchAuthNetwork(current, attempt);
        // Legacy login remains an alternative only to the initial account.auth probe.
        authCall(current, attempt, SprutProtocolAdapter.buildAuthParams(), "auth_probe", true)
                .<CompletableFuture<String>>handle((first, failure) -> {
                    if (failure == null) return authenticateModern(current, first, attempt, dialogue,
                            email, password);
                    if (!authenticationCurrent(current, attempt)) return failedFuture(unwrap(failure));
                    if (current.isOfficialCloud()) {
                        // Legacy login is not valid on the official relay. Never hide a failed
                        // modern password answer by trying a second authentication protocol.
                        attempt.record("auth_probe_failed", "legacy_login=not_valid");
                        return failedFuture(unwrap(failure));
                    }
                    attempt.record("legacy_fallback", "reason=initial_auth_probe_unavailable");
                    return authenticateLegacy(current, attempt, email, password);
                })
                .thenCompose(stage -> stage)
                .whenComplete((token, failure) -> {
                    synchronized (lock) {
                        if (failure != null) {
                            attempt.fail(unwrap(failure), authFailureCategory(unwrap(failure), attempt));
                        } else {
                            if (attempt.remainingMillis() == 0L) {
                                attempt.fail(new java.net.SocketTimeoutException("Authentication deadline"), "deadline");
                            } else if (!authenticationCurrent(current, attempt)) attempt.cancel();
                            else attempt.succeed(token);
                        }
                        if (authAttempt == attempt) {
                            authAttempt = null;
                            authDialogue = null; // succeed/fail has already wiped the dialogue.
                        }
                    }
                });
        return attempt.result;
    }

    @NonNull
    private CompletableFuture<String> authenticateModern(@NonNull SprutHubRpcClient current,
            @NonNull JSONObject first, SprutAuthAttempt attempt, SprutCloudChallenge dialogue,
            String email, String password) {
        requireQuestion(first, "auth", "QUESTION_TYPE_EMAIL");
        return authCall(current, attempt, SprutProtocolAdapter.buildAuthAnswerParams(
                        email), "email_answer", false)
                .thenCompose(reply -> answerPasswordQuestion(current, reply, dialogue, attempt,
                        email, password))
                .thenApply(this::extractToken);
    }

    @NonNull
    private CompletableFuture<JSONObject> answerPasswordQuestion(
            @NonNull SprutHubRpcClient current, @NonNull JSONObject response,
            SprutCloudChallenge dialogue, SprutAuthAttempt attempt, String email, String password) {
        String type = questionType(response, "answer");
        if ("QUESTION_TYPE_PASSWORD".equals(type)) {
            return authCall(current, attempt, SprutProtocolAdapter.buildAuthAnswerParams(
                    password), "password_answer", false);
        }
        if (!"QUESTION_TYPE_CHALLENGE".equals(type)) {
            return failedFuture(new IOException("Expected a password or challenge question"));
        }
        if (!authenticationCurrent(current, attempt)) {
            return failedFuture(new IOException("Superseded Sprut.hub authentication"));
        }
        JSONObject body = commandBody(response, "account", "answer");
        JSONObject question = body == null ? null : body.optJSONObject("question");
        String challengeData = question == null ? "" : question.optString("data", "");
        final long queuedAt = SystemClock.elapsedRealtime();
        attempt.record("proof_queued", "");
        return CompletableFuture.supplyAsync(() -> {
                    final long started = SystemClock.elapsedRealtime();
                    final long startedCpu = SprutAuthWork.cpu(Debug::threadCpuTimeNanos);
                    try {
                        long admissionWait = requireAuthenticationCurrent(current, attempt);
                        attempt.beginProof();
                        attempt.record("proof_started", "queue_wait_ms=" + Math.max(0L, started - queuedAt)
                                + ", controller_monitor_wait_ms=" + admissionWait
                                + ", executor=controller");
                        String proof = dialogue.sign(challengeData, System::nanoTime,
                                Debug::threadCpuTimeNanos, new SprutCloudChallenge.TimingObserver() {
                                    @Override public void onTiming(String phase, long duration, boolean hit) {
                                        onWorkTiming(phase, duration, -1L, hit);
                                    }
                                    @Override public void onWorkTiming(String phase, long duration,
                                                                       long cpuMs, boolean hit) {
                                        attempt.record("proof_" + phase, "duration_ms=" + duration
                                                + ", cpu_ms=" + cpuMs + ", key_cache_hit=" + hit
                                                + ", " + SprutAuthWork.timing(duration, cpuMs));
                                    }
                                    @Override public void onChallenge(boolean previous, boolean changed) {
                                        attempt.observeChallenge(previous, changed);
                                    }
                                    @Override public void onKeyParameters(int memory, int iterations,
                                                                         int parallelism, String reason) {
                                        attempt.record("proof_parameters", "memory_kib=" + memory
                                                + ", iterations=" + iterations + ", parallelism=" + parallelism
                                                + ", cache_reason=" + reason);
                                    }
                                    @Override public void onMonitorWait(String phase, long waitMs) {
                                        attempt.record("proof_monitor", "phase=" + phase
                                                + ", monitor_wait_ms=" + waitMs);
                                    }
                                }, work -> SprutAuthWork.derive(work, new SprutAuthWork.Priority() {
                                    public int get() { return Process.getThreadPriority(Process.myTid()); }
                                    public void set(int value) { Process.setThreadPriority(value); }
                                }, "spruthub-controller".equals(Thread.currentThread().getName()),
                                metadata -> attempt.record("proof_priority", metadata)));
                        // In-flight Argon2 cannot be interrupted safely; its result is discarded
                        // after a closed socket, changed settings or the independent deadline.
                        long publishWait = requireAuthenticationCurrent(current, attempt);
                        long computeMs = SystemClock.elapsedRealtime() - started;
                        long computeCpuMs = SprutAuthWork.cpuMillis(Debug::threadCpuTimeNanos, startedCpu);
                        attempt.record("proof_ready", "compute_ms=" + computeMs
                                + ", controller_monitor_wait_ms=" + publishWait
                                + ", " + SprutAuthWork.timing(computeMs, computeCpuMs));
                        return proof;
                    } catch (IOException failure) {
                        throw new CompletionException(failure);
                    }
                }, scheduler)
                .thenCompose(answer -> {
                    if (!authenticationCurrent(current, attempt)) {
                        return failedFuture(new IOException("Superseded Sprut.hub authentication"));
                    }
                    // Keep the relay parser guard and the exact standard-Base64 signature.
                    // Fresh random challenges reuse only this dialogue's matching KDF key.
                    SprutProofGuard.Reason guard = SprutProofGuard.classify(answer);
                    attempt.observeGuard(guard);
                    if (guard != SprutProofGuard.Reason.SAFE) {
                        return restartCloudChallenge(current, dialogue, attempt, email, password,
                                "local_parser_guard");
                    }
                    return authCall(current, attempt,
                            SprutProtocolAdapter.buildAuthAnswerParams(answer), "proof_answer", false)
                        .<CompletableFuture<JSONObject>>handle((value, failure) -> {
                            if (failure == null) return CompletableFuture.completedFuture(value);
                            Throwable cause = unwrap(failure);
                            if (!isChallengeResultParserFailure(cause)) return failedFuture(cause);
                            return restartCloudChallenge(current, dialogue, attempt, email, password,
                                    "relay_parser_rejected");
                        })
                        .thenCompose(stage -> stage);
                });
    }

    @NonNull
    private CompletableFuture<JSONObject> restartCloudChallenge(
            @NonNull SprutHubRpcClient current, SprutCloudChallenge dialogue,
            SprutAuthAttempt attempt, String email, String password, @NonNull String reason) {
        try {
            requireAuthenticationCurrent(current, attempt);
            attempt.reserveRestart();
        } catch (IOException expired) {
            return failedFuture(expired);
        }
        attempt.record("fresh_challenge", "reason=" + reason + ", same_socket=true");
        return authCall(current, attempt, SprutProtocolAdapter.buildAuthParams(), "restart_auth", true)
                .thenCompose(first -> {
                    requireQuestion(first, "auth", "QUESTION_TYPE_EMAIL");
                    return authCall(current, attempt, SprutProtocolAdapter.buildAuthAnswerParams(
                            email), "restart_email", false);
                })
                .thenCompose(reply -> answerPasswordQuestion(current, reply, dialogue, attempt,
                        email, password));
    }

    /** A vanished bound network cannot carry the next authentication reply.
     * Poll only during the finite authentication dialogue, on the controller worker.
     * A change of default or missing validation alone never closes a living socket. */
    private void watchAuthNetwork(SprutHubRpcClient current, SprutAuthAttempt attempt) {
        SprutCloudTransport.LossCheck loss = new SprutCloudTransport.LossCheck();
        try {
            ScheduledFuture<?> watch = scheduler.scheduleWithFixedDelay(() -> {
                if (!authenticationCurrent(current, attempt)) return;
                if (!loss.confirmed(current.boundNetworkGone())) return;
                synchronized (lock) {
                    if (authenticationCurrent(current, attempt))
                        attempt.fail(new SprutTransportLoss(), "network_lost");
                }
            }, 1_500L, 1_500L, TimeUnit.MILLISECONDS);
            attempt.result.whenComplete((value, error) -> watch.cancel(false));
        } catch (RejectedExecutionException ignored) { /* The independent deadline remains active. */ }
    }

    private boolean authenticationCurrent(SprutHubRpcClient current, SprutAuthAttempt attempt) {
        synchronized (lock) {
            return isCurrent(current, attempt.generation) && authAttempt == attempt
                    && current.isOpen() && !attempt.isFinished() && attempt.remainingMillis() > 0L;
        }
    }

    private long requireAuthenticationCurrent(SprutHubRpcClient current, SprutAuthAttempt attempt)
            throws IOException {
        long waiting = SystemClock.elapsedRealtime();
        synchronized (lock) {
            long wait = Math.max(0L, SystemClock.elapsedRealtime() - waiting);
            attempt.requireActive();
            if (!isCurrent(current, attempt.generation) || authAttempt != attempt || !current.isOpen()) {
                throw new IOException("Superseded Sprut.hub authentication");
            }
            return wait;
        }
    }

    private CompletableFuture<JSONObject> authCall(SprutHubRpcClient current,
            SprutAuthAttempt attempt, JSONObject params, String stage, boolean clearSession) {
        synchronized (lock) {
            try { requireAuthenticationCurrent(current, attempt); }
            catch (IOException obsolete) { return failedFuture(obsolete); }
            long started = SystemClock.elapsedRealtime();
            attempt.record(stage + "_send", "");
            // Recheck elapsed time after diagnostics too. Mutation/send and every terminal
            // transition share the controller lock with stop, reconfigure and the deadline.
            try { requireAuthenticationCurrent(current, attempt); }
            catch (IOException obsolete) { return failedFuture(obsolete); }
            if (clearSession) current.clearSession();
            return current.call(params, Math.min(20_000L, attempt.remainingMillis()))
                    .whenComplete((reply, failure) -> attempt.record(stage + "_result",
                            "duration_ms=" + (SystemClock.elapsedRealtime() - started)
                                    + ", " + authReplyMetadata(reply, failure)));
        }
    }

    static String authReplyMetadata(JSONObject reply, Throwable failure) {
        if (failure != null) {
            Throwable cause = unwrap(failure);
            return "outcome=error, exception=" + cause.getClass().getSimpleName()
                    + (cause instanceof SprutHubRpcClient.RpcException
                    ? ", rpc_code=" + ((SprutHubRpcClient.RpcException) cause).code : "");
        }
        JSONObject body = reply == null ? null : commandBody(reply, "account", "answer");
        if (body == null && reply != null) body = commandBody(reply, "account", "auth");
        JSONObject question = body == null ? null : body.optJSONObject("question");
        String raw = question == null ? "" : question.optString("type", "");
        String type = "QUESTION_TYPE_EMAIL".equals(raw) ? "email"
                : "QUESTION_TYPE_CHALLENGE".equals(raw) ? "challenge"
                : "QUESTION_TYPE_PASSWORD".equals(raw) ? "password"
                : raw.isEmpty() ? "none" : "other";
        boolean success = body != null && "ACCOUNT_RESPONSE_SUCCESS".equals(body.optString("status"));
        boolean authenticated = success && question == null && !body.optString("token", "").isEmpty();
        return "outcome=reply, question=" + type + ", response_success=" + success
                + ", authenticated=" + authenticated;
    }

    private static String authFailureCategory(Throwable failure, SprutAuthAttempt attempt) {
        if (attempt.remainingMillis() == 0L) return "deadline";
        if (failure instanceof SprutAuthAttempt.RetryLimitException) return "compatibility_retry_limit";
        if (failure instanceof SprutHubRpcClient.RpcException) return "rpc_rejected";
        if (failure instanceof java.net.SocketTimeoutException) return "rpc_timeout";
        return "auth_failed";
    }

    static boolean hasParserUnsafeProofCharacters(@NonNull String answer) {
        return SprutProofGuard.classify(answer) != SprutProofGuard.Reason.SAFE;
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
    private CompletableFuture<String> authenticateLegacy(@NonNull SprutHubRpcClient current,
            SprutAuthAttempt attempt, String email, String password) {
        return authCall(current, attempt, SprutProtocolAdapter.buildLegacyLoginParams(
                        email), "legacy_login", true)
                .thenCompose(login -> {
                    requireQuestion(login, "login", "QUESTION_TYPE_PASSWORD");
                    return authCall(current, attempt, SprutProtocolAdapter.buildAuthAnswerParams(
                            password), "legacy_password", false);
                })
                .thenApply(this::extractToken);
    }

    @NonNull
    private CompletableFuture<Void> selectHub(@NonNull SprutHubRpcClient current,
                                              @NonNull String token) {
        JSONObject hubList = object("hub", object("list", new JSONObject()));
        final java.util.function.Consumer<String> diagnostics = current.diagnosticSink(DiagnosticJournal.Level.WARN);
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
                    diagnostics.accept("saved hub route is stale; using the account's only online hub "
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
        final java.util.function.Consumer<String> diagnostics = current.diagnosticSink(DiagnosticJournal.Level.WARN);
        return current.registerClientInfo().handle((value, failure) -> {
            if (failure == null) return value;
            // clientInfo is advisory on older/newer relays. The routed room/accessory requests
            // below are authoritative and provide the real compatibility verdict.
            diagnostics.accept("server.clientInfo was unavailable; continuing with routed snapshot: "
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
            final SprutCatalogPersistence.Session expectedCatalogSession = catalogSession;
            final String expectedSerial = selectedSessionSerial;
            final int expectedHubRevision = hubRevision;
            final SprutPhaseTrace trace = new SprutPhaseTrace(expectedGeneration,
                    expectedSnapshotEpoch, SystemClock::elapsedRealtime,
                    current.diagnosticSink());
            trace.mark("requested", "");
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
                    .thenCombine(serviceTypes, (parts, types) -> {
                        trace.mark("responses_ready", "");
                        return new SnapshotParts(parts.rooms, parts.accessories, types);
                    })
                    .thenApplyAsync(parts -> {
                        trace.mark("worker_started", "");
                        if (!isCurrent(current, expectedGeneration)) {
                            throw new CompletionException(
                                    new IOException("Superseded connection"));
                        }
                        SprutCatalog parsed = SprutProtocolAdapter.parseCatalog(parts.rooms,
                                parts.accessories);
                        trace.mark("parsed", "accessories=" + parsed.accessories().size());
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
                        trace.mark("events_applied", "");
                        lastSynced = true;
                        reconnectAttempt = 0;
                        replaceRegistrySnapshot(parsed, true);
                        trace.mark("registry_replaced", "");
                        applyAllBindings(parsed, true);
                        trace.mark("bindings_applied", "");
                        listener.onCatalogChanged(parsed);
                        trace.mark("listener_returned", "");
                        updateState(State.ONLINE,
                                parsed.accessories().size() + " devices synchronized");
                        // RPC trees stay private/read-only. Serialization and AtomicFile IO run
                        // on the bounded cache worker, after live authority has been published.
                        final SprutPhaseTrace cacheTrace = new SprutPhaseTrace(expectedGeneration,
                                expectedSnapshotEpoch, SystemClock::elapsedRealtime,
                                current.diagnosticSink(),
                                SprutPhaseTrace.Scope.CACHE);
                        cacheTrace.mark("queued", "persisted=false");
                        catalogStore.saveLater(expectedCatalogSession, new SprutCatalogSnapshot(
                                parts.rooms, parts.accessories, parts.types, expectedSerial,
                                expectedHubRevision, System.currentTimeMillis()))
                                .thenAccept(outcome -> cacheTrace.mark(
                                        outcome == SprutCatalogPersistence.Outcome.PERSISTED ? "finished"
                                                : outcome == SprutCatalogPersistence.Outcome.FAILED
                                                || outcome == SprutCatalogPersistence.Outcome.OVERSIZE ? "failed" : "stale",
                                        "outcome=" + outcome.name().toLowerCase(Locale.ROOT)
                                                + ", persisted=" + (outcome == SprutCatalogPersistence.Outcome.PERSISTED)));
                        return parsed;
                    }, scheduler);
            snapshotInFlight = result;
            result.whenComplete((ignored, failure) -> {
                trace.mark("complete", "outcome=" + (failure == null ? "online" : "failed"));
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
        scheduleReconnect(expectedGeneration, null);
    }

    private void scheduleReconnect(long expectedGeneration, @Nullable SprutDnsRecovery.Route failed) {
        scheduleReconnect(expectedGeneration, failed, null);
    }

    private void scheduleReconnect(long expectedGeneration, @Nullable SprutDnsRecovery.Route failed,
                                   @Nullable SprutDnsRecovery.Route handover) {
        scheduleReconnect(expectedGeneration, failed, handover, false);
    }

    private void scheduleReconnect(long expectedGeneration, @Nullable SprutDnsRecovery.Route failed,
                                   @Nullable SprutDnsRecovery.Route handover, boolean wifiDrop) {
        synchronized (lock) {
            if (stopped || expectedGeneration != generation || !isConfigured() || client != null) return;
            long ticket = reconnectGate.arm();
            if (ticket == 0L) return;
            int index = Math.min(reconnectAttempt++, RECONNECT_DELAYS_MS.length - 1);
            long base = RECONNECT_DELAYS_MS[index];
            long jitter = (long) (base * (Math.random() * 0.4d - 0.2d));
            long normalDelay = Math.max(500L, base + jitter);
            long routeDelay = failed == null ? normalDelay : failed.retryDelay(normalDelay, handover);
            long retryDelay = cloudPolicy == null ? routeDelay : cloudPolicy.retryDelay(failed, routeDelay);
            SprutDnsRecovery.Route draining = wifiDrop && cloudPolicy != null
                    ? SprutDnsRecovery.drainingEthernet() : null;
            // Keep a single reconnect ticket. Even a hung platform lookup must not
            // stall a later attempt indefinitely. A new route wakes us immediately.
            long delayMs = draining == null ? retryDelay : Math.max(retryDelay, 12_000L);
            long scheduledAt = SystemClock.elapsedRealtime();
            DiagnosticJournal.info("spruthub.recovery", "reconnect scheduled; delay_ms=" + delayMs
                    + ", previous_connection_id=" + activeConnectionId + ", generation="
                    + expectedGeneration + ", reconnect_ticket=" + ticket
                    + ", dns_failure=" + (failed != null)
                    + ", dns_backoff_added_ms=" + Math.max(0L, retryDelay - normalDelay)
                    + ", ethernet_repeat_added_ms=" + (retryDelay - routeDelay)
                    + ", waiting_for_prior_ethernet=" + (draining != null)
                    + ", handover_backoff_saved_ms=" + Math.max(0L, normalDelay - retryDelay));
            try {
                reconnectFuture = recoveryScheduler.schedule(() -> {
                    synchronized (lock) {
                        if (!reconnectGate.take(ticket)) return;
                        reconnectFuture = null;
                        cancelFailedRouteWatchLocked();
                        if (stopped || expectedGeneration != generation || !isConfigured() || client != null) return;
                        DiagnosticJournal.info("spruthub.recovery", "reconnect timer; actual_ms="
                                + (SystemClock.elapsedRealtime() - scheduledAt)
                                + ", previous_connection_id=" + activeConnectionId + ", generation="
                                + expectedGeneration + ", reconnect_ticket=" + ticket);
                        connectLocked(expectedGeneration);
                    }
                }, delayMs, TimeUnit.MILLISECONDS);
            } catch (RejectedExecutionException ignored) {
                reconnectGate.take(ticket);
                return; // A late disconnect raced with service shutdown.
            }
            if (draining != null) {
                // Off the controller lock. The default may change with no new onAvailable.
                try {
                    failedRouteWatch = recoveryScheduler.scheduleWithFixedDelay(() -> {
                        SprutDnsRecovery.Route latest = readRecoveryRoute();
                        if (SprutDnsRecovery.resumeAfterDrop(draining,
                                SprutDnsRecovery.drainingEthernet(), latest,
                                SystemClock.elapsedRealtime() - scheduledAt, retryDelay)) {
                            advanceReconnect(expectedGeneration, ticket,
                                    latest.improvesOn(draining) ? latest : null);
                        }
                    }, 200L, 250L, TimeUnit.MILLISECONDS);
                } catch (RejectedExecutionException ignored) { /* Original timer remains armed. */ }
            } else if (failed != null) {
                // Android's Wi-Fi callback can arrive before default publication, or not at all.
                // Bounded by the original reconnect timer on this same executor. No extra DNS
                // request or endpoint ping. The actual system lookup remains the connectivity test.
                try {
                    failedRouteWatch = recoveryScheduler.scheduleWithFixedDelay(() -> {
                        SprutDnsRecovery.Route latest = readRecoveryRoute();
                        // An alternate failure can send selection back to the original Ethernet.
                        // That is a policy fallback, not a newly available network.
                        if (latest.improvesOn(failed) && !(latest.ethernet && failed.endpoint != null
                                && failed.endpoint.alternate()))
                            advanceReconnect(expectedGeneration, ticket, latest);
                    }, 200L, 1_000L, TimeUnit.MILLISECONDS);
                } catch (RejectedExecutionException ignored) { /* Original timer remains armed. */ }
            }
        }
    }

    private void cancelFailedRouteWatchLocked() {
        if (failedRouteWatch != null) failedRouteWatch.cancel(false);
        failedRouteWatch = null;
    }

    private void advanceReconnect(long expectedGeneration, long ticket,
                                  @Nullable SprutDnsRecovery.Route handover) {
        synchronized (lock) {
            if (stopped || expectedGeneration != generation || !isConfigured()
                    || client != null || !reconnectGate.take(ticket)) return;
            if (reconnectFuture != null) reconnectFuture.cancel(false);
            reconnectFuture = null;
            cancelFailedRouteWatchLocked();
            DiagnosticJournal.info("spruthub.recovery", "pending reconnect advanced by network"
                    + "; previous_connection_id=" + activeConnectionId + ", generation="
                    + expectedGeneration + ", reconnect_ticket=" + ticket);
            connectLocked(expectedGeneration, handover);
        }
    }

    private void startNetworkObserverLocked(long expectedGeneration) {
        if (networkObserver != null) return; // Retries share one finite observation window.
        try {
            networkObserver = new SprutDefaultNetworkObserver(context, expectedGeneration,
                    networkDiagnostics, () -> {
                        if (stopped || generation != expectedGeneration)
                            return SprutNetworkObservation.State.DISABLED;
                        switch (DiagnosticJournal.recordingState()) {
                            case ENABLED: return SprutNetworkObservation.State.ENABLED;
                            case PENDING: return SprutNetworkObservation.State.PENDING;
                            default: return SprutNetworkObservation.State.DISABLED;
                        }
                    }, metadata -> DiagnosticJournal.info("spruthub.session", "scope=network, generation="
                            + expectedGeneration + ", connection_id=" + activeConnectionId + ", " + metadata));
        } catch (Throwable ignored) { /* Observation must not prevent connection. */ }
    }

    private void closeNetworkObserverLocked() {
        if (networkObserver != null) { networkObserver.close(); networkObserver = null; }
    }

    /** Called by the transport worker only. Flags describe the default route, not reachability. */
    private SprutNetworkDiagnostics.Reading readNetwork() {
        ConnectivityManager manager =
                (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) throw new IllegalStateException("connectivity service unavailable");
        Network network = manager.getActiveNetwork();
        NetworkCapabilities capabilities = network == null ? null : manager.getNetworkCapabilities(network);
        LinkProperties properties = network == null ? null : manager.getLinkProperties(network);
        int transports = -1;
        if (capabilities != null) {
            transports = (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? 1 : 0)
                    | (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? 2 : 0)
                    | (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? 4 : 0)
                    | (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ? 8 : 0);
        }
        return new SprutNetworkDiagnostics.Reading(network, transports,
                capability(capabilities, NetworkCapabilities.NET_CAPABILITY_INTERNET),
                capability(capabilities, NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                capability(capabilities, NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL),
                properties == null ? -1 : properties.getDnsServers().size());
    }

    private static int capability(NetworkCapabilities capabilities, int capability) {
        return capabilities == null ? -1 : (capabilities.hasCapability(capability) ? 1 : 0);
    }

    /** Functional route check on a worker; no IP/SSID/address is retained or recorded. */
    private SprutDnsRecovery.Route readRecoveryRoute() {
        return readRecoveryRoute(null);
    }

    private SprutDnsRecovery.Route readRecoveryRoute(Object inspectEthernet) {
        try {
            ConnectivityManager manager =
                    (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (manager == null) return SprutDnsRecovery.Route.unknown();
            Network network = manager.getActiveNetwork();
            NetworkCapabilities capabilities = network == null ? null
                    : manager.getNetworkCapabilities(network);
            LinkProperties links = null;
            if (network != null) {
                try { links = manager.getLinkProperties(network); }
                catch (RuntimeException unavailable) { /* Network identity remains useful. */ }
            }
            SprutDnsRecovery.Route system = new SprutDnsRecovery.Route(true, network, capabilities != null
                    && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    && !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL),
                    capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET),
                    links == null ? null : links.getDnsServers());
            return SprutCloudNetworks.select(manager, network, capabilities, links, system, cloudPolicy, inspectEthernet);
        } catch (RuntimeException unavailable) {
            return SprutDnsRecovery.Route.unknown();
        }
    }

    /** A fresh network advances a pending reconnect or retires DNS on an obsolete default route. */
    public void onNetworkAvailable() {
        networkDiagnostics.availableHint();
        final long expectedGeneration;
        final long ticket;
        synchronized (lock) {
            expectedGeneration = generation;
            ticket = reconnectGate.pending();
            if (stopped) return;
            if (client != null) {
                checkDnsAfterHintLocked(client, expectedGeneration, false);
                return;
            }
            // On a DNS failure, only a sampled change can advance the retry. A duplicate
            // Wi-Fi callback alone says nothing about the active default route.
            if (ticket == 0L || failedRouteWatch != null) return;
        }
        try {
            recoveryScheduler.execute(() -> advanceReconnect(expectedGeneration, ticket, null));
        } catch (RejectedExecutionException ignored) { }
    }

    /** Called by the OkHttp worker after DNS ownership is registered, outside the DNS lock. */
    private void watchLookup(SprutHubRpcClient owner, long expectedGeneration) {
        synchronized (lock) {
            if (!isCurrent(owner, expectedGeneration) || owner.isOpen()) return;
            dnsLookupStarted = SystemClock.elapsedRealtime();
            earlyWifiInspection = true;
            wifiHandoverChecked = false;
            dnsRouteRechecks = DNS_ROUTE_RECHECKS;
            canAdvanceDnsCheck = true;
            awaitingDnsValidation = false;
            scheduleNetworkRecoveryLocked(owner, expectedGeneration);
        }
    }

    /** Validation can arrive seconds after onAvailable; it does not bypass reconnect backoff. */
    public void onNetworkCapabilitiesChanged() {
        synchronized (lock) {
            if (!stopped && client != null) checkDnsAfterHintLocked(client, generation, true);
        }
    }

    /** Availability can precede validation. Allow one early sample for each phase,
     * without trusting callbacks as proof of a usable route or restarting the DNS budget. */
    private void checkDnsAfterHintLocked(SprutHubRpcClient owner, long expectedGeneration,
                                         boolean validated) {
        if ((canAdvanceDnsCheck || (validated && awaitingDnsValidation))
                && networkRecoveryFuture != null && owner.dnsResolving()) {
            canAdvanceDnsCheck = false;
            awaitingDnsValidation = !validated;
            if (networkRecoveryFuture.getDelay(TimeUnit.MILLISECONDS) <= DNS_HINT_DELAY_MS) return;
            if (!networkRecoveryFuture.cancel(false)) return;
            networkRecoveryFuture = null;
            scheduleNetworkRecoveryLocked(owner, expectedGeneration, DNS_BUDGET_RECHECKS,
                    DNS_HINT_DELAY_MS);
            return;
        }
        scheduleNetworkRecoveryLocked(owner, expectedGeneration);
    }

    private void deferBoundWifiCheckLocked(SprutHubRpcClient owner, long expectedGeneration, int budgetRechecks) {
        wifiHandoverChecked = true;
        // Validation often follows availability in the same handover. Neither
        // hint may turn this one-shot grace period into another 150 ms sample.
        canAdvanceDnsCheck = false;
        awaitingDnsValidation = false;
        DiagnosticJournal.info("spruthub.recovery",
                "bound_wifi_still_usable; resample_ms=2200, generation=" + expectedGeneration);
        scheduleNetworkRecoveryLocked(owner, expectedGeneration, budgetRechecks, 2200L);
    }

    private void scheduleNetworkRecoveryLocked(SprutHubRpcClient expectedClient,
                                               long expectedGeneration) {
        scheduleNetworkRecoveryLocked(expectedClient, expectedGeneration, DNS_BUDGET_RECHECKS);
    }

    private void scheduleNetworkRecoveryLocked(SprutHubRpcClient expectedClient,
                                               long expectedGeneration, int budgetRechecks) {
        scheduleNetworkRecoveryLocked(expectedClient, expectedGeneration, budgetRechecks, 500L);
    }

    private void scheduleNetworkRecoveryLocked(SprutHubRpcClient expectedClient,
                                               long expectedGeneration, int budgetRechecks, long delayMs) {
        if (expectedClient.isOpen() || networkRecoveryFuture != null) return;
        final long ticket = ++networkRecoveryTicket;
        try {
            // onAvailable may precede publication of the new default route/capabilities.
            // Coalesce duplicate callbacks; do not perform ConnectivityManager IPC on them.
            networkRecoveryFuture = recoveryScheduler.schedule(() -> {
                SprutDnsRecovery.Route probe = null;
                SprutDnsRecovery.Route boundWifi = null;
                synchronized (lock) {
                    if (ticket != networkRecoveryTicket || networkRecoveryFuture == null) return;
                    if (!isCurrent(expectedClient, expectedGeneration) || expectedClient.isOpen()) {
                        networkRecoveryFuture = null;
                        return;
                    }
                    if (cloudPolicy != null) {
                        long now = SystemClock.elapsedRealtime();
                        SprutDnsRecovery.Route pending = expectedClient.pendingDnsOrigin();
                        cloudPolicy.inspectSlowDns(pending, dnsLookupStarted, now);
                        if (!wifiHandoverChecked && budgetRechecks == DNS_BUDGET_RECHECKS
                                && pending != null && !pending.ethernet) boundWifi = pending;
                        // One early sample on this existing worker, also when the Wi-Fi
                        // indicator is hidden and its callbacks are not registered.
                        if (earlyWifiInspection && cloudPolicy.mayInspectEarly(pending, dnsLookupStarted, now)) {
                            earlyWifiInspection = false;
                            probe = pending;
                        }
                    }
                }
                // Retain the pending slot during binder calls. Duplicate callbacks must not
                // invalidate this sample or restart an already partially spent budget wait.
                SprutDnsRecovery.Route latest = readRecoveryRoute(probe == null ? null : probe.network);
                // Inspect once outside the controller lock. The normal cloud selector
                // already excludes VPN, proxy, captive and ambiguous Wi-Fi routes.
                boolean keepWifi = false;
                if (SprutCloudTransport.Policy.transientWiredDefault(boundWifi, latest)) {
                    SprutDnsRecovery.Route checked = readRecoveryRoute(latest.network);
                    keepWifi = SprutCloudTransport.Policy.sameUsableWifi(boundWifi, checked);
                    latest = SprutCloudTransport.Policy.latestDefault(latest, checked);
                }
                synchronized (lock) {
                    if (ticket != networkRecoveryTicket) return;
                    networkRecoveryFuture = null;
                    if (!isCurrent(expectedClient, expectedGeneration) || !isConfigured()) return;
                    if (probe != null) {
                        if (expectedClient.pendingDnsOrigin() != probe) latest = SprutDnsRecovery.Route.unknown();
                        else if (cloudPolicy != null) cloudPolicy.confirmAlternate(probe, latest,
                                dnsLookupStarted, SystemClock.elapsedRealtime());
                    }
                    if (keepWifi && !wifiHandoverChecked && !expectedClient.isOpen()
                            && expectedClient.pendingDnsOrigin() == boundWifi) {
                        deferBoundWifiCheckLocked(expectedClient, expectedGeneration, budgetRechecks);
                        return;
                    }
                    SprutDnsRecovery.Decision decision = expectedClient.tryCancelDnsForNetwork(latest);
                    if (DiagnosticJournal.isEnabled()) {
                        String detail = expectedClient.takeDnsRecoveryDiagnostic();
                        if (!detail.isEmpty()) DiagnosticJournal.info("spruthub.recovery",
                                "network recovery evaluated; generation=" + expectedGeneration
                                        + ", connection_id=" + activeConnectionId
                                        + ", sample_delay_ms=" + delayMs + ", " + detail);
                    }
                    if (decision == SprutDnsRecovery.Decision.WAITING_FOR_BUDGET) {
                        canAdvanceDnsCheck = false;
                        awaitingDnsValidation = false;
                        // A second route change can arrive before the previously retired DNS
                        // returns. Preserve that signal without exceeding the process-wide slot.
                        // Every bounded recheck reads the current route, not the old signal.
                        if (budgetRechecks == DNS_BUDGET_RECHECKS || budgetRechecks == 0) {
                            DiagnosticJournal.info("spruthub.recovery", "DNS recovery budget "
                                    + (budgetRechecks == 0 ? "wait exhausted" : "wait started")
                                    + "; generation=" + expectedGeneration
                                    + ", connection_id=" + activeConnectionId
                                    + ", abandoned_dns_limit=1, additional_checks=" + budgetRechecks);
                        }
                        if (budgetRechecks > 0) scheduleNetworkRecoveryLocked(expectedClient,
                                expectedGeneration, budgetRechecks - 1);
                        return;
                    }
                    if (decision != SprutDnsRecovery.Decision.RETIRED) {
                        if (dnsRouteRechecks > 0 && expectedClient.dnsResolving()) {
                            dnsRouteRechecks--;
                            scheduleNetworkRecoveryLocked(expectedClient, expectedGeneration,
                                    budgetRechecks, 1_000L);
                        }
                        return;
                    }
                    long previousId = activeConnectionId;
                    closeClientLocked();
                    DiagnosticJournal.info("spruthub.recovery",
                            "unopened DNS retired after default network became ready; generation="
                                    + expectedGeneration + ", previous_connection_id=" + previousId
                                    + ", resolver=system, abandoned_dns_limit=1");
                    connectLocked(expectedGeneration, latest);
                }
            }, delayMs, TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException ignored) { }
    }

    private void failCurrentSession(@NonNull SprutHubRpcClient current,
                                    long expectedGeneration, @NonNull Throwable failure) {
        Throwable reason = unwrap(failure);
        boolean wifiDrop = reason instanceof SprutTransportLoss && current.usesWifi();
        synchronized (lock) {
            if (!isCurrent(current, expectedGeneration)) return;
            if (cloudPolicy != null && current.usedAlternateNetwork()) cloudPolicy.clear();
            sessionSynced = false;
            lastSynced = false;
            closeClientLocked();
        }
        values.markConnectorStale(ConnectorType.SPRUTHUB,
                SourceBinding.DEFAULT_CONNECTOR_ID);
        markBoundStatesStale();
        updateState(State.ERROR, reason instanceof SprutTransportLoss
                ? "disconnected: transport lost" : "sync failed: " + safeMessage(reason));
        scheduleReconnect(expectedGeneration, null, null, wifiDrop);
    }

    private void closeClientLocked() {
        cancelFailedRouteWatchLocked();
        dnsRouteRechecks = 0;
        canAdvanceDnsCheck = false;
        awaitingDnsValidation = false;
        networkRecoveryTicket++;
        if (networkRecoveryFuture != null) networkRecoveryFuture.cancel(false);
        networkRecoveryFuture = null;
        catalogStore.invalidate(catalogSession);
        catalogSession = null;
        reconnectGate.cancel();
        if (reconnectFuture != null) reconnectFuture.cancel(false);
        reconnectFuture = null;
        SprutHubRpcClient old = client;
        client = null;
        if (authAttempt != null) {
            authAttempt.cancel();
            authAttempt = null;
        }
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
                && prefs.sprutPassword.storedRevision() != 0L;
    }

    private String settingsSignature() {
        return prefs.sprutEnabled.get() + "|" + prefs.sprutWebSocketUrl.get() + "|"
                + prefs.sprutEmail.get() + "|" + prefs.sprutPassword.storedRevision() + "|"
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
                    "Unexpected Sprut.hub authentication question"));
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
        final JSONObject types;
        SnapshotParts(JSONObject rooms, JSONObject accessories) {
            this(rooms, accessories, null);
        }
        SnapshotParts(JSONObject rooms, JSONObject accessories, JSONObject types) {
            this.rooms = rooms;
            this.accessories = accessories;
            this.types = types;
        }
    }
}
