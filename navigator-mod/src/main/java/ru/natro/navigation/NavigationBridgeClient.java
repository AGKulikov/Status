/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;
import android.view.Surface;

import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** Explicit, signature-pinned Navigator client for the Natro-owned HUD endpoint. */
final class NavigationBridgeClient {
    private static final int PROTOCOL_VERSION = 2;
    private static final String NAVIGATOR_PACKAGE = "ru.yandex.yandexnavi";
    private static final String NATRO_PACKAGE = "ru.natro.statuswidget";
    private static final String NATRO_SERVICE =
            "dezz.status.widget.navigation.NavigationHudEndpointService";
    private static final String BIND_ACTION = "ru.natro.navigation.bridge.BIND_V2";
    private static final Uri CONFIGURATION_PROVIDER_URI = Uri.parse(
            "content://ru.natro.statuswidget.navigation.configuration");
    private static final String CONFIGURATION_PROVIDER_METHOD =
            "get_navigation_configuration_v2";

    private static final int MSG_HELLO = 1;
    private static final int MSG_CAPABILITIES = 2;
    private static final int MSG_APPLY_CONFIGURATION = 3;
    private static final int MSG_ATTACH_HUD_SURFACE = 4;
    private static final int MSG_DETACH_HUD_SURFACE = 5;
    private static final int MSG_REQUEST_SNAPSHOT = 6;
    private static final int MSG_NAVIGATION_SNAPSHOT = 7;
    private static final int MSG_REQUEST_ROUTE_GEOMETRY = 8;
    private static final int MSG_ROUTE_GEOMETRY = 9;
    private static final int MSG_SET_MAIN_WINDOW_MODE = 11;
    private static final int MSG_HUD_SURFACE_LOST = 12;
    private static final int MSG_HEARTBEAT = 13;
    private static final int MSG_DIAGNOSTIC = 14;
    private static final int MSG_ATTACH_CLUSTER_SURFACE = 15;
    private static final int MSG_DETACH_CLUSTER_SURFACE = 16;
    private static final int MSG_CLUSTER_SURFACE_LOST = 17;
    private static final int MSG_PREPARE_INSTRUMENT_PANEL_LAUNCH = 18;
    private static final int MSG_EXTERNAL_CAMERAS = 19;
    private static final int MSG_MANEUVER_ARTWORK = 20;
    private static final int MSG_HUD_MAP_READY = 21;
    private static final int MSG_CLUSTER_MAP_READY = 22;
    private static final int MSG_MAP_PROTECTED_AREAS = 23;

    private static final long CAP_NAVIGATION_SNAPSHOT = 1L;
    private static final long CAP_ROUTE_GEOMETRY = 1L << 1;
    private static final long CAP_LANES = 1L << 2;
    private static final long CAP_MAIN_FLOATING_WINDOW = 1L << 5;
    private static final long CAP_HUD_INDEPENDENT_MAP_WINDOW = 1L << 6;
    private static final long CAP_HUD_DIRECT_SURFACE = 1L << 7;
    private static final long CAP_NAVIGATOR_WINDOW_BUTTON = 1L << 8;
    private static final long CAP_LEGACY_WINDOW_INTENTS = 1L << 9;
    private static final long CAP_CLUSTER_INDEPENDENT_MAP_WINDOW = 1L << 10;
    private static final long CAP_CLUSTER_DIRECT_SURFACE = 1L << 11;
    private static final long CAP_EXTERNAL_INSTRUMENT_LAUNCHER = 1L << 12;
    private static final long CAP_EXTERNAL_CAMERA_OVERLAY = 1L << 13;
    private static final long CAP_MANEUVER_ARTWORK = 1L << 14;
    private static final long CAP_MANEUVER_COMMANDS = 1L << 15;
    private static final long CAP_MAP_CONTENT_READY = 1L << 16;
    private static final long CAP_MAP_PROTECTED_AREAS = 1L << 17;

    private static final String KEY_PROTOCOL_VERSION = "protocol_version";
    private static final String KEY_SESSION_ID = "session_id";
    private static final String KEY_CLIENT_PACKAGE = "client_package";
    private static final String KEY_CAPABILITIES = "capabilities";
    private static final String KEY_MANEUVER_GAP_DEBUG = "maneuver_gap_debug";
    private static final String KEY_CONFIGURATION_JSON = "configuration_json";
    private static final String KEY_SNAPSHOT_JSON = "snapshot_json";
    private static final String KEY_ROUTE_GEOMETRY_JSON = "route_geometry_json";
    private static final String KEY_EXTERNAL_CAMERAS_JSON = "external_cameras_json";
    private static final String KEY_SURFACE = "surface";
    private static final String KEY_SURFACE_WIDTH = "surface_width";
    private static final String KEY_SURFACE_HEIGHT = "surface_height";
    private static final String KEY_SURFACE_GENERATION = "surface_generation";
    private static final String KEY_ERROR_DETAIL = "error_detail";
    private static final String KEY_WINDOW_MODE = "window_mode";
    private static final String KEY_INSTRUMENT_DISPLAY_ID = "instrument_display_id";
    private static final String KEY_INSTRUMENT_LAUNCH_DELAY_MS =
            "instrument_launch_delay_ms";
    private static final String KEY_INSTRUMENT_LAUNCH_TOKEN = "instrument_launch_token";
    private static final String KEY_MANEUVER_IDENTITY = "maneuver_identity";
    private static final String KEY_MANEUVER_ARTWORK = "maneuver_artwork";
    private static final String KEY_SEQUENCE = "sequence";
    private static final String INSTRUMENT_ACTIVITY =
            "dezz.status.widget.instrument.InstrumentPanelActivity";

    private static final long MIN_RETRY_MS = 1_000L;
    private static final long MAX_RETRY_MS = 30_000L;
    /** The externally launched panel has created its endpoint by the next display frame. */
    private static final long INSTRUMENT_BRIDGE_RECONNECT_MS = 180L;
    private static final int MAX_CONFIGURATION_CHARS = 384 * 1024;
    private static NavigationBridgeClient instance;

    private static void startupMark(String phase) {
        try { NavigatorStartupDiagnostics.mark(phase, null); } catch (Throwable ignored) { }
    }

    private final Context context;
    private final Handler main;
    private final Messenger callbacks;
    private final MainMapController mainMapController;
    private final HudMapRenderer hudMapRenderer;
    private final HudMapRenderer clusterMapRenderer;
    private final NavigatorStatePublisher statePublisher;
    private final BackgroundMapLease backgroundMapLease;
    private final String sessionId = UUID.randomUUID().toString();
    private Messenger remote;
    private String lastManeuverDecision = "";
    private boolean binding;
    private boolean bound;
    private boolean disconnecting;
    private long retryMs = MIN_RETRY_MS;
    private Runnable pendingInstrumentLaunch;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder service) {
            startupMark("bridge_service_connected");
            binding = false;
            bound = true;
            statePublisher.setGapDiagnostics(false);
            remote = new Messenger(service);
            retryMs = MIN_RETRY_MS;
            sendHello();
            sendDiagnostic("Navigator hook connected to Natro endpoint");
            try { NavigatorStartupDiagnostics.connected(); } catch (Throwable ignored) { }
        }

        @Override public void onServiceDisconnected(ComponentName name) {
            disconnectAndRetry();
        }

        @Override public void onBindingDied(ComponentName name) {
            disconnectAndRetry();
        }

        @Override public void onNullBinding(ComponentName name) {
            disconnectAndRetry();
        }
    };

    static synchronized void ensureStarted(Context context) {
        if (instance == null) instance = new NavigationBridgeClient(context);
        instance.start();
    }

    static synchronized void attachActivity(Activity activity) {
        if (activity == null) return;
        ensureStarted(activity.getApplicationContext());
        instance.statePublisher.attach(activity);
    }

    static synchronized void detachActivity(Activity activity) {
        if (instance != null) instance.statePublisher.detach(activity);
    }

    static synchronized void onActivityStarting() {
        if (instance != null) instance.backgroundMapLease.onActivityStarting();
    }

    static synchronized void onActivityStopped() {
        if (instance != null) instance.backgroundMapLease.onActivityStopped();
    }

    /** Best-effort diagnostics from the host lifecycle hook; it must never throw into Navigator. */
    static synchronized void reportDiagnostic(String detail) {
        if (instance != null) instance.sendDiagnostic(detail);
    }

    /** Reads one current snapshot even when KX11 has not established the Messenger bridge yet. */
    static String readHostedConfiguration(Context source) {
        if (source == null) return null;
        try {
            Bundle result = source.getContentResolver().call(
                    CONFIGURATION_PROVIDER_URI, CONFIGURATION_PROVIDER_METHOD, null, null);
            if (result == null) return null;
            String raw = result.getString(KEY_CONFIGURATION_JSON);
            if (raw == null || raw.length() > MAX_CONFIGURATION_CHARS
                    || raw.indexOf('\u0000') >= 0) return null;
            return raw;
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    /** Serialize the old Activity's release and its successor's acquisition off the UI thread. */
    private static final class HomeReports {
        static final Executor WORKER = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "natro-home-window");
            thread.setDaemon(true);
            return thread;
        });
    }

    static void reportHomeWindow(Context app, String owner, HomeTopBarPolicy policy,
                                 HomeTopBarPolicy.Request request, Handler main, Runnable apply) {
        HomeReports.WORKER.execute(() -> {
            if (!policy.current(request)) return;
            boolean granted = false;
            try {
                PackageManager pm = app.getPackageManager();
                ProviderInfo host = pm.resolveContentProvider(
                        CONFIGURATION_PROVIDER_URI.getAuthority(), 0);
                if (host != null && NATRO_PACKAGE.equals(host.packageName)
                        && pm.checkSignatures(app.getPackageName(), NATRO_PACKAGE)
                        == PackageManager.SIGNATURE_MATCH && policy.current(request)) {
                    Bundle data = new Bundle();
                    data.putString("owner", owner);
                    data.putInt("mode", request.mode);
                    Bundle reply = app.getContentResolver().call(CONFIGURATION_PROVIDER_URI,
                            "home_window_v1", null, data);
                    granted = reply != null && reply.getBoolean("hideTopBarsOnHome", false);
                }
            } catch (RuntimeException | LinkageError unavailable) {
                // A dead host or a rejected request restores the stock floating window policy.
            }
            boolean decision = granted;
            main.post(() -> {
                if (policy.complete(request, decision)) apply.run();
            });
        });
    }

    private NavigationBridgeClient(Context context) {
        startupMark("bridge_constructor_enter");
        this.context = context.getApplicationContext();
        NavigatorBackupBridge.start(this.context);
        main = new Handler(Looper.getMainLooper());
        callbacks = new Messenger(new Handler(Looper.getMainLooper(), this::onMessage));
        mainMapController = new MainMapController(this.context);
        hudMapRenderer = new HudMapRenderer(this.context, this::sendSurfaceLost);
        clusterMapRenderer = new HudMapRenderer(this.context, this::sendClusterSurfaceLost,
                "clusterMap", "instrument cluster", true);
        hudMapRenderer.setReadinessReporter((generation, observation) ->
                sendSurfaceLost(MSG_HUD_MAP_READY, generation, observation));
        clusterMapRenderer.setReadinessReporter((generation, observation) ->
                sendSurfaceLost(MSG_CLUSTER_MAP_READY, generation, observation));
        backgroundMapLease = new BackgroundMapLease(main, this::sendDiagnostic);
        NavigationPositionPolicy.FrameOrder inputOrder = new NavigationPositionPolicy.FrameOrder();
        statePublisher = new NavigatorStatePublisher(new NavigatorStatePublisher.Sink() {
            @Override public void onPrimaryMap(Object mapWindow, Object map) {
                mainMapController.attach(mapWindow, map);
            }

            @Override public void onPrimaryCamera(NavigatorStatePublisher.CameraState state) {
                mainMapController.updatePrimaryCamera(state);
                // Main-map gestures must never drive the independent HUD camera. The renderer may
                // consume only its first camera as a cold-start fallback; live following comes
                // from canonical Guidance location snapshots below.
                hudMapRenderer.updateInitialCamera(state);
                clusterMapRenderer.updateInitialCamera(state);
            }

            @Override public void onNavigationRuntime(Object navigation) {
                hudMapRenderer.updateNavigationRuntime(navigation);
                clusterMapRenderer.updateNavigationRuntime(navigation);
            }

            @Override public void onNavigationState(String snapshotJson, String routeJson,
                                                     Object drivingRoute, long routeEpoch,
                                                     long jamFingerprint,
                                                     RoutePolylineStyler.JamStyle jamStyle,
                                                     NavigatorStatePublisher.NavigationFrame
                                                             navigationFrame,
                                                     java.util.List<?> alternatives,
                                                     java.util.List<?> routeEvents,
                                                     long routeEventsFingerprint, Runnable submitArtwork) {
                if (!inputOrder.accept(routeEpoch, navigationFrame.sampleSequence,
                        navigationFrame.sampledAtElapsedMs, android.os.SystemClock.elapsedRealtime(),
                        PrimaryTurnSample.FRESH_MS)) return;
                // Both fixed cards come from the selected native command. The map
                // renderers may synchronously upload bitmaps or create a route.
                // Submit the validated snapshot before any of that work.
                ManeuverDestinationVisibility.Prepared prepared = snapshotJson == null
                        ? null : ManeuverDestinationVisibility.prepare(snapshotJson);
                if (prepared != null) {
                    Messenger recipient = remote;
                    sendState(MSG_NAVIGATION_SNAPSHOT, KEY_SNAPSHOT_JSON, prepared.payload);
                    // A rejected frame or dead Binder must not replace the previous
                    // artwork or consume its publisher's one-shot resend request.
                    if (recipient != null && remote == recipient && !prepared.payload.isEmpty()
                            && submitArtwork != null) submitArtwork.run();
                }
                mainMapController.updateRoute(routeEpoch, drivingRoute);
                hudMapRenderer.updateRoute(
                        routeEpoch, drivingRoute, jamFingerprint, jamStyle,
                        alternatives, routeEvents, routeEventsFingerprint);
                clusterMapRenderer.updateRoute(
                        routeEpoch, drivingRoute, jamFingerprint, jamStyle,
                        alternatives, routeEvents, routeEventsFingerprint);
                // Install the current DrivingRoute wrapper before applying the primitive frame so
                // both maps trim against the exact RoutePosition read once by the publisher.
                hudMapRenderer.updateNavigationState(routeEpoch, navigationFrame);
                clusterMapRenderer.updateNavigationState(routeEpoch, navigationFrame);
                if (prepared != null) {
                    String decision = prepared.decision(hudMapRenderer.maneuverReplacementIdentity(),
                            clusterMapRenderer.maneuverReplacementIdentity());
                    if (decision != null && !decision.equals(lastManeuverDecision)) {
                        lastManeuverDecision = decision;
                        sendDiagnostic("turn-card " + decision + "; seq=" + navigationFrame.sampleSequence
                                + "; map_complete_age_ms=" + (android.os.SystemClock.elapsedRealtime()
                                - navigationFrame.sampledAtElapsedMs));
                    }
                }
                if (routeJson != null) {
                    sendState(MSG_ROUTE_GEOMETRY, KEY_ROUTE_GEOMETRY_JSON, routeJson);
                }
            }

            @Override public void onDiagnostic(String detail) {
                sendDiagnostic(detail);
            }

            @Override public void onManeuverArtwork(long sequence, String maneuverIdentity,
                                                     Bitmap artwork) {
                sendManeuverArtwork(sequence, maneuverIdentity, artwork);
            }
        });
        startupMark("bridge_constructor_return");
    }

    private void start() {
        if (disconnecting || binding || bound) return;
        binding = true;
        Intent intent = new Intent(BIND_ACTION)
                .setComponent(new ComponentName(NATRO_PACKAGE, NATRO_SERVICE));
        try {
            startupMark("bridge_bind_enter");
            if (!context.bindService(intent, connection, Context.BIND_AUTO_CREATE)) {
                startupMark("bridge_bind_rejected");
                binding = false;
                scheduleRetry();
            } else {
                startupMark("bridge_bind_return");
            }
        } catch (RuntimeException failure) {
            startupMark("bridge_bind_failed");
            binding = false;
            scheduleRetry();
        }
    }

    private boolean onMessage(Message message) {
        if (!isTrustedNatro(message.sendingUid)) return true;
        if (remote != null && (message.what == MSG_CAPABILITIES || message.what == MSG_APPLY_CONFIGURATION)
                && sessionMatches(message.getData())) {
            statePublisher.setGapDiagnostics(message.getData().getBoolean(KEY_MANEUVER_GAP_DEBUG, false));
        }
        switch (message.what) {
            case MSG_CAPABILITIES:
                // A capability announcement never starts rendering by itself. Only a validated
                // MSG_ATTACH_HUD_SURFACE can create the independent MapWindow.
                break;
            case MSG_APPLY_CONFIGURATION:
                if (sessionMatches(message.getData())) {
                    String raw = message.getData().getString(KEY_CONFIGURATION_JSON, "");
                    NatroEntryPoint.applyConfiguration(raw);
                    mainMapController.applyConfiguration(raw);
                    hudMapRenderer.applyConfiguration(raw);
                    clusterMapRenderer.applyConfiguration(raw);
                    refreshBackgroundMapLease();
                }
                break;
            case MSG_ATTACH_HUD_SURFACE:
                if (sessionMatches(message.getData())) attachHudSurface(message.getData());
                break;
            case MSG_DETACH_HUD_SURFACE:
                if (sessionMatches(message.getData())) {
                    hudMapRenderer.detach(message.getData().getLong(
                            KEY_SURFACE_GENERATION, -1L));
                    refreshBackgroundMapLease();
                }
                break;
            case MSG_ATTACH_CLUSTER_SURFACE:
                if (sessionMatches(message.getData())) {
                    attachSurface(message.getData(), clusterMapRenderer);
                }
                break;
            case MSG_DETACH_CLUSTER_SURFACE:
                if (sessionMatches(message.getData())) {
                    clusterMapRenderer.detach(message.getData().getLong(
                            KEY_SURFACE_GENERATION, -1L));
                    refreshBackgroundMapLease();
                }
                break;
            case MSG_REQUEST_SNAPSHOT:
                if (sessionMatches(message.getData())) statePublisher.requestSnapshot();
                break;
            case MSG_REQUEST_ROUTE_GEOMETRY:
                if (sessionMatches(message.getData())) statePublisher.requestRoute();
                break;
            case MSG_SET_MAIN_WINDOW_MODE:
                if (sessionMatches(message.getData())) {
                    NatroEntryPoint.setWindowMode(message.getData().getInt(KEY_WINDOW_MODE, 2));
                }
                break;
            case MSG_PREPARE_INSTRUMENT_PANEL_LAUNCH:
                if (sessionMatches(message.getData())) {
                    prepareInstrumentPanelLaunch(message.getData());
                }
                break;
            case MSG_EXTERNAL_CAMERAS:
                if (sessionMatches(message.getData())) {
                    String raw = message.getData().getString(KEY_EXTERNAL_CAMERAS_JSON, "");
                    hudMapRenderer.updateExternalCameras(raw);
                    clusterMapRenderer.updateExternalCameras(raw);
                }
                break;
            case MSG_MAP_PROTECTED_AREAS:
                if (sessionMatches(message.getData())) applyProtectedAreas(message.getData());
                break;
            case MSG_HEARTBEAT:
                sendHello();
                break;
            default:
                break;
        }
        return true;
    }

    private void sendHello() {
        Messenger current = remote;
        if (current == null) return;
        Bundle data = new Bundle();
        data.putInt(KEY_PROTOCOL_VERSION, PROTOCOL_VERSION);
        data.putString(KEY_SESSION_ID, sessionId);
        data.putString(KEY_CLIENT_PACKAGE, NAVIGATOR_PACKAGE);
        data.putLong(KEY_CAPABILITIES,
                CAP_NAVIGATION_SNAPSHOT
                        | CAP_ROUTE_GEOMETRY
                        | CAP_LANES
                        | CAP_MAIN_FLOATING_WINDOW
                        | CAP_HUD_INDEPENDENT_MAP_WINDOW
                        | CAP_HUD_DIRECT_SURFACE
                        | CAP_NAVIGATOR_WINDOW_BUTTON
                        | CAP_LEGACY_WINDOW_INTENTS
                        | CAP_CLUSTER_INDEPENDENT_MAP_WINDOW
                        | CAP_CLUSTER_DIRECT_SURFACE
                        | CAP_EXTERNAL_INSTRUMENT_LAUNCHER
                        | CAP_EXTERNAL_CAMERA_OVERLAY
                        | CAP_MANEUVER_COMMANDS | CAP_MAP_CONTENT_READY | CAP_MAP_PROTECTED_AREAS);
        Message hello = Message.obtain(null, MSG_HELLO);
        hello.replyTo = callbacks;
        hello.setData(data);
        try {
            current.send(hello);
        } catch (RemoteException failure) {
            disconnectAndRetry(current);
        }
    }

    private boolean sessionMatches(Bundle data) {
        return sessionId.equals(data.getString(KEY_SESSION_ID, ""));
    }

    /** Executes from Navigator's process after Natro has reset its own task/package state. */
    private void prepareInstrumentPanelLaunch(Bundle data) {
        String token = data.getString(KEY_INSTRUMENT_LAUNCH_TOKEN, "");
        if (token.length() < 16 || token.length() > 128) return;
        int displayId = Math.max(0, Math.min(15,
                data.getInt(KEY_INSTRUMENT_DISPLAY_ID, 2)));
        long delayMillis = Math.max(250L, Math.min(3_000L,
                data.getLong(KEY_INSTRUMENT_LAUNCH_DELAY_MS, 700L)));
        Runnable previous = pendingInstrumentLaunch;
        if (previous != null) main.removeCallbacks(previous);
        Runnable launch = () -> {
            pendingInstrumentLaunch = null;
            Intent intent = new Intent(Intent.ACTION_MAIN)
                    .setComponent(new ComponentName(NATRO_PACKAGE, INSTRUMENT_ACTIVITY))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(KEY_INSTRUMENT_LAUNCH_TOKEN, token);
            ActivityOptions options = ActivityOptions.makeBasic();
            options.setLaunchDisplayId(displayId);
            Bundle launchOptions = options.toBundle();
            launchOptions.putInt("android.activity.windowingMode", 5);
            launchOptions.putInt("android.activity.SplitScreenShownPosition", 0);
            try {
                context.startActivity(intent, launchOptions);
                // This compatibility command is no longer used by Natro's normal launcher, which
                // keeps its process alive. If an older paired host still requests the external
                // hand-off, revalidate the exact Binder after Activity creation so an already
                // published cluster Surface does not wait for an unrelated Settings transition.
                main.postDelayed(this::reconnectAfterInstrumentLaunch,
                        INSTRUMENT_BRIDGE_RECONNECT_MS);
                sendDiagnostic("Navigator externally launched Natro instrument panel on display "
                        + displayId);
            } catch (RuntimeException failure) {
                sendDiagnostic("Navigator instrument launch failed: "
                        + failure.getClass().getSimpleName());
            }
        };
        pendingInstrumentLaunch = launch;
        main.postDelayed(launch, delayMillis);
    }

    /** Bypasses accumulated backoff only for the authenticated external instrument launch. */
    private void reconnectAfterInstrumentLaunch() {
        Messenger current = remote;
        IBinder binder = current == null ? null : current.getBinder();
        if (binder != null && binder.isBinderAlive() && binder.pingBinder()) {
            // The existing connection is still authoritative; HELLO makes a compatible old host
            // replay its latest cluster lease without tearing the independent MapKit window down.
            sendHello();
            return;
        }
        main.removeCallbacks(retry);
        remote = null;
        statePublisher.setGapDiagnostics(false);
        binding = false;
        if (bound) {
            bound = false;
            try { context.unbindService(connection); } catch (RuntimeException ignored) {}
        }
        retryMs = MIN_RETRY_MS;
        start();
    }

    private void applyProtectedAreas(Bundle data) {
        try {
            float[] viewport = data.getFloatArray("map_viewport");
            float[] rects = data.getFloatArray("map_protected_rects");
            if (viewport == null || viewport.length != 7 || rects == null
                    || rects.length > 64 * 4 || rects.length % 4 != 0) return;
            for (float value : viewport) if (!Float.isFinite(value)) return;
            for (float value : rects) if (!Float.isFinite(value)) return;
            boolean cluster = data.getBoolean("map_cluster", false);
            // Both limits belong to this exact surface generation and revision.
            // Missing or malformed optional data keeps the strict body limits.
            float[] tip = cluster ? data.getFloatArray("map_tip_viewport") : null;
            if (tip != null && tip.length == 4 && tip[0] >= 0 && tip[1] >= 0
                    && tip[2] <= data.getInt(KEY_SURFACE_WIDTH, 0)
                    && tip[3] <= data.getInt(KEY_SURFACE_HEIGHT, 0)
                    && tip[0] <= viewport[0] && tip[1] <= viewport[1]
                    && tip[2] >= viewport[2] && tip[3] >= viewport[3]
                    && viewport[2] > viewport[0] && viewport[3] > viewport[1]) {
                viewport = java.util.Arrays.copyOf(viewport, 11);
                System.arraycopy(tip, 0, viewport, 7, 4);
            }
            HudMapRenderer renderer = cluster ? clusterMapRenderer : hudMapRenderer;
            renderer.updateProtectedAreas(data.getLong(KEY_SURFACE_GENERATION, -1L),
                    data.getLong("sequence", -1L), data.getInt(KEY_SURFACE_WIDTH, 0),
                    data.getInt(KEY_SURFACE_HEIGHT, 0), viewport, rects);
        } catch (RuntimeException malformedFrame) {
            // An authenticated but malformed geometry frame cannot affect either live surface.
        }
    }

    private void attachHudSurface(Bundle data) {
        attachSurface(data, hudMapRenderer);
    }

    private void attachSurface(Bundle data, HudMapRenderer renderer) {
        data.setClassLoader(Surface.class.getClassLoader());
        Surface surface;
        try {
            surface = data.getParcelable(KEY_SURFACE);
        } catch (RuntimeException invalidParcel) {
            surface = null;
        }
        renderer.attach(surface,
                data.getInt(KEY_SURFACE_WIDTH, 0),
                data.getInt(KEY_SURFACE_HEIGHT, 0),
                data.getLong(KEY_SURFACE_GENERATION, -1L));
        refreshBackgroundMapLease();
    }

    private void sendSurfaceLost(long generation, String detail) {
        refreshBackgroundMapLease();
        sendSurfaceLost(MSG_HUD_SURFACE_LOST, generation, detail);
    }

    private void sendClusterSurfaceLost(long generation, String detail) {
        refreshBackgroundMapLease();
        sendSurfaceLost(MSG_CLUSTER_SURFACE_LOST, generation, detail);
    }

    private void refreshBackgroundMapLease() {
        backgroundMapLease.setExternalMapActive(
                hudMapRenderer.hasActiveMapWindow()
                        || clusterMapRenderer.hasActiveMapWindow());
    }

    private void sendSurfaceLost(int what, long generation, String detail) {
        Messenger current = remote;
        if (current == null) return;
        Bundle data = new Bundle();
        data.putString(KEY_SESSION_ID, sessionId);
        data.putLong(KEY_SURFACE_GENERATION, generation);
        data.putString(KEY_ERROR_DETAIL, detail == null ? "" : detail);
        Message lost = Message.obtain(null, what);
        lost.replyTo = callbacks;
        lost.setData(data);
        try {
            current.send(lost);
        } catch (RemoteException failure) {
            disconnectAndRetry(current);
        }
    }

    private void sendState(int what, String key, String value) {
        Messenger current = remote;
        if (current == null || value == null || value.isEmpty()) return;
        Bundle data = new Bundle();
        data.putString(KEY_SESSION_ID, sessionId);
        data.putString(key, value);
        Message state = Message.obtain(null, what);
        state.replyTo = callbacks;
        state.setData(data);
        try {
            current.send(state);
        } catch (RemoteException failure) {
            disconnectAndRetry(current);
        }
    }

    private void sendManeuverArtwork(long sequence, String maneuverIdentity, Bitmap artwork) {
        Messenger current = remote;
        if (current == null || sequence <= 0L || maneuverIdentity == null
                || maneuverIdentity.isEmpty() || artwork == null || artwork.isRecycled()) return;
        Bundle data = new Bundle();
        data.putString(KEY_SESSION_ID, sessionId);
        data.putLong(KEY_SEQUENCE, sequence);
        data.putString(KEY_MANEUVER_IDENTITY, maneuverIdentity);
        data.putParcelable(KEY_MANEUVER_ARTWORK, artwork);
        Message state = Message.obtain(null, MSG_MANEUVER_ARTWORK);
        state.replyTo = callbacks;
        state.setData(data);
        try {
            current.send(state);
        } catch (RemoteException failure) {
            disconnectAndRetry(current);
        }
    }

    private void sendDiagnostic(String detail) {
        Messenger current = remote;
        if (current == null || detail == null || detail.isEmpty()) return;
        Bundle data = new Bundle();
        data.putString(KEY_SESSION_ID, sessionId);
        data.putString(KEY_ERROR_DETAIL, detail);
        Message diagnostic = Message.obtain(null, MSG_DIAGNOSTIC);
        diagnostic.replyTo = callbacks;
        diagnostic.setData(data);
        try {
            current.send(diagnostic);
        } catch (RemoteException failure) {
            disconnectAndRetry(current);
        }
    }

    private boolean isTrustedNatro(int sendingUid) {
        if (sendingUid <= 0) return false;
        PackageManager packages = context.getPackageManager();
        String[] names;
        try {
            names = packages.getPackagesForUid(sendingUid);
        } catch (RuntimeException failure) {
            return false;
        }
        boolean exact = false;
        if (names != null) {
            for (String name : names) {
                if (NATRO_PACKAGE.equals(name)) exact = true;
            }
        }
        if (!exact) return false;
        try {
            return packages.checkSignatures(NAVIGATOR_PACKAGE, NATRO_PACKAGE)
                    == PackageManager.SIGNATURE_MATCH;
        } catch (RuntimeException failure) {
            return false;
        }
    }

    private void disconnectAndRetry(Messenger failedEndpoint) {
        // A delayed failure belongs to the Messenger used for that send, not a
        // replacement which may already have connected.
        if (remote != failedEndpoint) return;
        disconnectAndRetry();
    }

    private void disconnectAndRetry() {
        if (disconnecting || (remote == null && !binding && !bound)) return;
        disconnecting = true;
        // Renderer teardown reports "stopped". Detach first so those callbacks
        // cannot send again to the dead Binder or recursively retire both maps.
        remote = null;
        statePublisher.setGapDiagnostics(false);
        binding = false;
        boolean wasBound = bound;
        bound = false;
        try {
            try {
                hudMapRenderer.disconnect();
            } finally {
                try {
                    clusterMapRenderer.disconnect();
                } finally {
                    refreshBackgroundMapLease();
                }
            }
        } finally {
            if (wasBound) {
                try { context.unbindService(connection); } catch (RuntimeException ignored) {}
            }
            disconnecting = false;
            // A replacement endpoint or an already admitted bind owns recovery.
            if (remote == null && !binding && !bound) scheduleRetry();
        }
    }

    private void scheduleRetry() {
        main.removeCallbacks(retry);
        main.postDelayed(retry, retryMs);
        retryMs = Math.min(MAX_RETRY_MS, retryMs * 2L);
    }

    private final Runnable retry = this::start;
}
