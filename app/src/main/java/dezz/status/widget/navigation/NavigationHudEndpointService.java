/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.Process;
import android.os.RemoteException;
import android.util.Log;
import android.view.Surface;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONException;

import java.util.Arrays;

import dezz.status.widget.Preferences;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.instrument.InstrumentPanelStore;
import dezz.status.widget.launcher.NavigationDataRepository;

/**
 * Explicit-only Natro endpoint to which the patched Navigator process connects.
 *
 * <p>The endpoint accepts versioned snapshots/route geometry, sends the independent map profiles
 * and leases Natro's real HUD and instrument-cluster Surfaces to Navigator. Each Surface is
 * producer-owned: no screenshot, ImageReader or per-frame bitmap crosses this bridge. A bounded
 * stock maneuver artwork sample is accepted only when its maneuver identity changes.</p>
 */
public final class NavigationHudEndpointService extends Service {
    private static final String TAG = "NavigationHudEndpoint";
    private static final String ACTION_BOOTSTRAP_OPTIONAL_HUD_SPEED =
            "ru.natro.statuswidget.navigation.BOOTSTRAP_OPTIONAL_HUD_SPEED";
    private static final String ACTION_KEEP_CLUSTER_ENDPOINT =
            "ru.natro.statuswidget.navigation.KEEP_CLUSTER_ENDPOINT";
    /** Last wake checkpoint is at 120 seconds; leave time for its Binder response. */
    private static final long OPTIONAL_HUD_SPEED_BOOTSTRAP_MS = 135_000L;
    /** Coalesces live editor drags so MapKit rebuilds only for the settled viewport. */
    private static final long SURFACE_RESIZE_SETTLE_MS = 80L;
    private static final int MAX_CLUSTER_SURFACE_RECOVERY_ATTEMPTS = 6;
    private static final long CLUSTER_SURFACE_RECOVERY_BASE_MS = 250L;
    static final int MAX_CONFIGURATION_CHARS = 384 * 1024;
    @NonNull private static final Object SURFACE_LOCK = new Object();
    @Nullable private static volatile NavigationHudEndpointService instance;
    @Nullable private static SurfaceLease publishedSurface;
    @Nullable private static SurfaceLease publishedClusterSurface;
    /** Explicit admission generation: a late TextureView/recovery callback cannot undo panel off. */
    private static volatile boolean clusterProjectionEnabled;
    @Nullable private static volatile String publishedConfigurationJson;
    private static long nextSurfaceGeneration;
    private boolean protectedAreasSendPosted;
    private final Runnable sendLatestProtectedAreas = () -> {
        protectedAreasSendPosted = false;
        sendProtectedAreas(false);
        sendProtectedAreas(true);
    };
    private static final long HOST_CAPABILITIES =
            NavigationBridgeContract.CAP_NATRO_CONFIGURATION_HOST
                    | NavigationBridgeContract.CAP_NATRO_NAVIGATION_STATE_SINK
                    | NavigationBridgeContract.CAP_NATRO_HUD_SURFACE_PROVIDER
                    | NavigationBridgeContract.CAP_NATRO_CLUSTER_SURFACE_PROVIDER
                    | NavigationBridgeContract.CAP_NATRO_EXTERNAL_CAMERA_SOURCE
                    | NavigationBridgeContract.CAP_NATRO_WINDOW_COMMAND_SOURCE
                    | NavigationBridgeContract.CAP_NATRO_MANEUVER_ARTWORK_SINK;

    @NonNull private final Handler handler = new Handler(Looper.getMainLooper(), this::onMessage);
    @NonNull private final Messenger endpoint = new Messenger(handler);
    @NonNull private final Object parserQueueLock = new Object();
    @Nullable private HandlerThread parserThread;
    @Nullable private Handler parser;
    @Nullable private Client client;
    @Nullable private HudSpeedCameraBridgeClient hudSpeedCameraBridge;
    @NonNull private String latestExternalCamerasJson = "";
    @Nullable private PendingPayload pendingSnapshot;
    @Nullable private PendingPayload pendingRouteGeometry;
    private boolean snapshotDrainPosted;
    private boolean routeGeometryDrainPosted;
    private int optionalHudSpeedBootstrapStartId;
    private int clusterEndpointStartId;
    private int clusterSurfaceRecoveryAttempts;
    @NonNull private final Runnable snapshotDrain = this::drainLatestSnapshot;
    @NonNull private final Runnable routeGeometryDrain = this::drainLatestRouteGeometry;
    @NonNull private final Runnable sendLatestHudSurface = this::sendPublishedSurface;
    @NonNull private final Runnable sendLatestClusterSurface =
            this::sendPublishedClusterSurface;
    @NonNull private final Runnable finishOptionalHudSpeedBootstrap = () -> {
        int startId = optionalHudSpeedBootstrapStartId;
        optionalHudSpeedBootstrapStartId = 0;
        if (startId != 0) stopSelfResult(startId);
    };

    public interface InstrumentLaunchCallback {
        /** Delivered on Natro's main thread after the request entered Navigator's Binder queue. */
        void onPrepared(boolean prepared);
    }

    /**
     * Gives the optional HUD Speed bridge a bounded startup window after Natro is foreground.
     * Failure to start this helper is intentionally non-fatal; Navigator and Yandex cameras do
     * not depend on the external source.
     */
    public static void startOptionalHudSpeedBootstrap(@NonNull Context context) {
        Context app = context.getApplicationContext();
        Context target = app == null ? context : app;
        Intent command = new Intent(target, NavigationHudEndpointService.class)
                .setAction(ACTION_BOOTSTRAP_OPTIONAL_HUD_SPEED);
        try {
            target.startService(command);
        } catch (RuntimeException unavailable) {
            Log.w(TAG, "Optional HUD Speed bootstrap was unavailable", unavailable);
        }
    }

    /**
     * Starts the Binder endpoint before a cold instrument-panel TextureView publishes its lease.
     * Opening Settings must never be the event that accidentally creates the map bridge.
     */
    public static void ensureClusterEndpointStarted(@NonNull Context context) {
        Context app = context.getApplicationContext();
        Context target = app == null ? context : app;
        // Every normal caller runs on MAIN, just like the explicit off boundary. Re-read the
        // durable admission bit here as well as in InstrumentPanelView so a layout/retry already
        // queued by the retiring Activity cannot turn projection back on after the user switch.
        if (dezz.status.widget.servicemode.ServiceModeRuntime.isHidden()
                || !new InstrumentPanelStore(target).isEnabled()) {
            clusterProjectionEnabled = false;
            return;
        }
        clusterProjectionEnabled = true;
        Intent command = new Intent(target, NavigationHudEndpointService.class)
                .setAction(ACTION_KEEP_CLUSTER_ENDPOINT);
        try {
            target.startService(command);
        } catch (RuntimeException unavailable) {
            Log.w(TAG, "Could not start cold cluster-map endpoint", unavailable);
        }
    }

    /**
     * Symmetric instrument-panel off boundary. The lease disappears before Activity/task teardown,
     * so a delayed MapKit recovery or TextureView callback cannot keep an invisible cluster map.
     */
    public static void disableClusterProjection() {
        final SurfaceLease revoked;
        clusterProjectionEnabled = false;
        synchronized (SURFACE_LOCK) {
            revoked = publishedClusterSurface;
            publishedClusterSurface = null;
            if (revoked != null) MapStartupDiagnostics.end(true, revoked.generation, "panel_disabled");
        }
        NavigationHudEndpointService current = instance;
        if (current == null) return;
        current.handler.removeCallbacks(current.sendLatestClusterSurface);
        current.handler.post(() -> {
            current.clusterSurfaceRecoveryAttempts = 0;
            if (revoked != null) current.sendClusterSurfaceDetach(revoked.generation);
            current.stopClusterEndpointIfIdle();
        });
    }

    /**
     * Arms the already-authenticated Navigator process as the external DIM launcher. This mirrors
     * MConfig's important process boundary: Navigator keeps the delayed launch after Natro resets
     * its own package task, so ECARX does not ask to move the current Natro task to the DIM.
     */
    public static void prepareInstrumentPanelLaunch(
            int displayId,
            @NonNull String launchToken,
            long delayMillis,
            @NonNull InstrumentLaunchCallback callback) {
        NavigationHudEndpointService current = instance;
        if (current == null) {
            new Handler(Looper.getMainLooper()).post(() -> callback.onPrepared(false));
            return;
        }
        current.handler.post(() -> {
            Client connected = current.client;
            boolean supported = connected != null
                    && (connected.capabilities
                    & NavigationBridgeContract.CAP_EXTERNAL_INSTRUMENT_LAUNCHER) != 0L;
            if (!supported || launchToken.length() < 16 || launchToken.length() > 128) {
                callback.onPrepared(false);
                return;
            }
            Bundle data = new Bundle();
            data.putString(NavigationBridgeContract.KEY_SESSION_ID, connected.sessionId);
            data.putInt(NavigationBridgeContract.KEY_INSTRUMENT_DISPLAY_ID,
                    Math.max(0, Math.min(15, displayId)));
            data.putLong(NavigationBridgeContract.KEY_INSTRUMENT_LAUNCH_DELAY_MS,
                    Math.max(250L, Math.min(3_000L, delayMillis)));
            data.putString(NavigationBridgeContract.KEY_INSTRUMENT_LAUNCH_TOKEN, launchToken);
            boolean sent = send(connected.messenger,
                    NavigationBridgeContract.MSG_PREPARE_INSTRUMENT_PANEL_LAUNCH, data);
            if (sent) {
                DiagnosticJournal.info("instrument-panel",
                        "external Navigator launch armed for display " + displayId);
            }
            callback.onPrepared(sent);
        });
    }

    /** Reasserts the window contract after a route URI has been delivered to MapActivity. */
    public static void requestMainWindowMode(int requestedMode) {
        NavigationHudEndpointService current = instance;
        if (current == null) return;
        int mode = requestedMode == NavigationBridgeContract.WINDOW_MODE_FULLSCREEN
                ? NavigationBridgeContract.WINDOW_MODE_FULLSCREEN
                : requestedMode == NavigationBridgeContract.WINDOW_MODE_FLOATING
                ? NavigationBridgeContract.WINDOW_MODE_FLOATING
                : NavigationBridgeContract.WINDOW_MODE_TOGGLE;
        current.handler.post(() -> {
            Client connected = current.client;
            if (connected == null || (connected.capabilities
                    & NavigationBridgeContract.CAP_MAIN_FLOATING_WINDOW) == 0L) return;
            Bundle data = new Bundle();
            data.putString(NavigationBridgeContract.KEY_SESSION_ID, connected.sessionId);
            data.putInt(NavigationBridgeContract.KEY_WINDOW_MODE, mode);
            data.putString(NavigationBridgeContract.KEY_WINDOW_COMMAND_SOURCE,
                    "favorite-route");
            if (send(connected.messenger,
                    NavigationBridgeContract.MSG_SET_MAIN_WINDOW_MODE, data)) {
                DiagnosticJournal.info("navigator-window",
                        "floating mode reasserted after favorite route hand-off");
            }
        });
    }

    /** Called by the HUD TextureView in this same Natro process. Ownership stays with it. */
    public static long publishHudSurface(@NonNull Surface surface,
                                         int width, int height, int dpi) {
        if (!surface.isValid() || width <= 0 || height <= 0) return -1L;
        int safeDpi = Math.max(1, dpi);
        final SurfaceLease next;
        final boolean resizedExistingSurface;
        synchronized (SURFACE_LOCK) {
            SurfaceLease current = publishedSurface;
            if (current != null && current.surface == surface) {
                if (current.width == width && current.height == height
                        && current.dpi == safeDpi) return current.generation;
                resizedExistingSurface = true;
            } else {
                resizedExistingSurface = false;
            }
            // OffscreenMapWindow has immutable creation dimensions. A new generation instructs
            // Navigator to rebuild that viewport while TextureView retains its last composed
            // frame; mutating metadata alone permanently stretches the old map raster.
            next = new SurfaceLease(surface, width, height, safeDpi,
                    ++nextSurfaceGeneration, resizedExistingSurface ? current.primer : new MapSurfacePrimer(surface));
            publishedSurface = next;
            MapStartupDiagnostics.begin(false, surface, next.generation, width, height, safeDpi);
        }
        startPrimer(next, false);
        NavigationHudEndpointService current = instance;
        if (current != null) {
            current.handler.removeCallbacks(current.sendLatestHudSurface);
            current.handler.postDelayed(current.sendLatestHudSurface,
                    resizedExistingSurface ? SURFACE_RESIZE_SETTLE_MS : 0L);
        }
        return next.generation;
    }

    /** Runtime-only drawn geometry; copies only changed frames and coalesces Binder traffic. */
    public static void publishMapProtectedAreas(@NonNull Surface surface, boolean cluster,
            int width, int height, float[] viewport, float[] rects, int count) {
        if (viewport == null || (viewport.length != 7 && !(cluster && viewport.length == 11))
                || rects == null || count < 0
                || count > MapProtectedAreasCollector.MAX_RECTS || rects.length < count * 4) return;
        for (float value : viewport) if (!Float.isFinite(value)) return;
        for (int i = 0; i < count * 4; i++) if (!Float.isFinite(rects[i])) return;
        synchronized (SURFACE_LOCK) {
            SurfaceLease lease = cluster ? publishedClusterSurface : publishedSurface;
            if (lease == null || lease.surface != surface || lease.width != width
                    || lease.height != height || !surface.isValid()) return;
            boolean same = Arrays.equals(lease.protectedViewport, viewport)
                    && lease.protectedRects != null && lease.protectedRects.length == count * 4;
            for (int i = 0; same && i < count * 4; i++) same = lease.protectedRects[i] == rects[i];
            if (same) return;
            lease.protectedViewport = viewport.clone();
            lease.protectedRects = Arrays.copyOf(rects, count * 4);
            lease.protectedRevision++;
        }
        NavigationHudEndpointService current = instance;
        if (current == null || current.protectedAreasSendPosted) return;
        current.protectedAreasSendPosted = true;
        current.handler.postDelayed(current.sendLatestProtectedAreas, 80L);
    }

    private void sendProtectedAreas(boolean cluster) {
        Client current = client;
        if (current == null || (current.capabilities
                & NavigationBridgeContract.CAP_MAP_PROTECTED_AREAS) == 0L) return;
        Bundle data = new Bundle();
        synchronized (SURFACE_LOCK) {
            SurfaceLease lease = cluster ? publishedClusterSurface : publishedSurface;
            if (lease == null || !lease.dispatched || lease.protectedViewport == null
                    || !lease.surface.isValid()) return;
            data.putLong(NavigationBridgeContract.KEY_SURFACE_GENERATION, lease.generation);
            data.putInt(NavigationBridgeContract.KEY_SURFACE_WIDTH, lease.width);
            data.putInt(NavigationBridgeContract.KEY_SURFACE_HEIGHT, lease.height);
            data.putLong(NavigationBridgeContract.KEY_SEQUENCE, lease.protectedRevision);
            // Older renderers reject a changed array length. Keep the original
            // seven fields on the wire, including the full vignette for bodies.
            float[] viewport = lease.protectedViewport;
            data.putFloatArray(NavigationBridgeContract.KEY_MAP_VIEWPORT,
                    viewport.length == 7 ? viewport : Arrays.copyOf(viewport, 7));
            if (cluster && viewport.length == 11)
                data.putFloatArray(NavigationBridgeContract.KEY_MAP_TIP_VIEWPORT,
                        Arrays.copyOfRange(viewport, 7, 11));
            data.putFloatArray(NavigationBridgeContract.KEY_MAP_PROTECTED_RECTS, lease.protectedRects);
        }
        data.putString(NavigationBridgeContract.KEY_SESSION_ID, current.sessionId);
        data.putBoolean(NavigationBridgeContract.KEY_MAP_CLUSTER, cluster);
        send(current.messenger, NavigationBridgeContract.MSG_MAP_PROTECTED_AREAS, data);
    }

    /** Revokes exactly the lease backed by this TextureView Surface before its owner releases it. */
    public static void revokeHudSurface(@NonNull Surface surface) {
        final long generation;
        synchronized (SURFACE_LOCK) {
            if (publishedSurface == null || publishedSurface.surface != surface) return;
            generation = publishedSurface.generation;
            publishedSurface = null;
            MapStartupDiagnostics.end(false, generation, "surface_revoked");
        }
        NavigationHudEndpointService current = instance;
        if (current != null) {
            current.handler.removeCallbacks(current.sendLatestHudSurface);
            current.handler.post(() -> current.sendSurfaceDetach(generation));
        }
    }

    /** Called by the instrument-panel TextureView; this lease is independent from the HUD. */
    public static long publishClusterSurface(@NonNull Surface surface,
                                             int width, int height, int dpi) {
        if (!clusterProjectionEnabled || !surface.isValid()
                || width <= 0 || height <= 0) return -1L;
        int safeDpi = Math.max(1, dpi);
        final SurfaceLease next;
        final boolean resizedExistingSurface;
        synchronized (SURFACE_LOCK) {
            if (!clusterProjectionEnabled) return -1L;
            SurfaceLease current = publishedClusterSurface;
            if (current != null && current.surface == surface) {
                if (current.width == width && current.height == height
                        && current.dpi == safeDpi) return current.generation;
                resizedExistingSurface = true;
            } else {
                resizedExistingSurface = false;
            }
            next = new SurfaceLease(surface, width, height, safeDpi,
                    ++nextSurfaceGeneration, resizedExistingSurface ? current.primer : new MapSurfacePrimer(surface));
            publishedClusterSurface = next;
            MapStartupDiagnostics.begin(true, surface, next.generation, width, height, safeDpi);
        }
        startPrimer(next, true);
        NavigationHudEndpointService current = instance;
        if (current != null) {
            current.handler.post(() -> current.resetClusterSurfaceRecovery(next.generation));
            current.handler.removeCallbacks(current.sendLatestClusterSurface);
            current.handler.postDelayed(current.sendLatestClusterSurface,
                    resizedExistingSurface ? SURFACE_RESIZE_SETTLE_MS : 0L);
        }
        return next.generation;
    }

    /** Revokes exactly the instrument-panel lease before its TextureView releases the Surface. */
    public static void revokeClusterSurface(@NonNull Surface surface) {
        final long generation;
        synchronized (SURFACE_LOCK) {
            if (publishedClusterSurface == null
                    || publishedClusterSurface.surface != surface) return;
            generation = publishedClusterSurface.generation;
            publishedClusterSurface = null;
            MapStartupDiagnostics.end(true, generation, "surface_revoked");
        }
        NavigationHudEndpointService current = instance;
        if (current != null) {
            current.handler.removeCallbacks(current.sendLatestClusterSurface);
            current.handler.post(() -> {
                current.sendClusterSurfaceDetach(generation);
                current.stopClusterEndpointIfIdle();
            });
        }
    }

    /** Re-sends independently edited map profiles to the authenticated Navigator client. */
    public static void notifyConfigurationChanged() {
        NavigationHudEndpointService current = instance;
        if (current == null) return;
        current.handler.post(() -> {
            Client connected = current.client;
            if (connected != null) {
                current.sendConfiguration(connected);
            }
        });
    }

    /** Explicit settings wake used by the UI after it persists either MapProfile. */
    public static void requestConfigurationRefresh(@NonNull android.content.Context context) {
        Intent command = new Intent(context, NavigationConfigurationRelayService.class)
                .setAction(NavigationConfigurationRelayService.ACTION_REFRESH_CONFIGURATION);
        String raw = new Preferences(context).navigationIntegrationConfigJson.get();
        if (raw != null && raw.length() <= MAX_CONFIGURATION_CHARS
                && raw.indexOf('\u0000') < 0) {
            command.putExtra(NavigationConfigurationRelayService.EXTRA_CONFIGURATION_JSON, raw);
        }
        try {
            context.startService(command);
        } catch (RuntimeException failure) {
            Log.w(TAG, "Could not wake navigation configuration endpoint", failure);
        }
    }

    /** Called only by the non-exported relay in this :hud process. */
    static void acceptRelayedConfiguration(@Nullable String raw) {
        if (raw == null || raw.length() > MAX_CONFIGURATION_CHARS
                || raw.indexOf('\u0000') >= 0) return;
        try {
            NavigationIntegrationConfig decoded = raw.trim().isEmpty()
                    ? new NavigationIntegrationConfig()
                    : NavigationIntegrationConfig.fromJson(raw);
            publishedConfigurationJson = decoded.toJson().toString();
        } catch (IllegalArgumentException | JSONException invalidDocument) {
            Log.w(TAG, "Rejected invalid navigation configuration refresh", invalidDocument);
            return;
        }
        NavigationHudEndpointService current = instance;
        if (current != null) current.handler.post(() -> {
            Client connected = current.client;
            if (connected != null) {
                current.sendConfiguration(connected);
            }
        });
    }

    @Override
    public void onCreate() {
        super.onCreate();
        HandlerThread thread = new HandlerThread(
                "navigation-bridge-parser", Process.THREAD_PRIORITY_BACKGROUND);
        thread.start();
        parserThread = thread;
        parser = new Handler(thread.getLooper());
        instance = this;
        hudSpeedCameraBridge = new HudSpeedCameraBridgeClient(this, raw -> handler.post(() -> {
            latestExternalCamerasJson = raw;
            sendExternalCameras();
        }));
        hudSpeedCameraBridge.start();
        DiagnosticJournal.info("navigation-bridge", "HUD endpoint service created in main Natro process");
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        if (intent == null
                || !NavigationBridgeContract.NATRO_BIND_ACTION.equals(intent.getAction())) {
            Log.w(TAG, "Rejected bind without the exact v2 action");
            DiagnosticJournal.warn("navigation-bridge", "rejected bind: wrong action");
            return null;
        }
        DiagnosticJournal.info("navigation-bridge", "Navigator requested endpoint bind");
        try { dezz.status.widget.diagnostics.SystemProcessDiagnostics.navigatorEndpoint("endpoint_bind"); }
        catch (Throwable diagnosticUnavailable) { }
        return endpoint.getBinder();
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        if (intent != null
                && ACTION_BOOTSTRAP_OPTIONAL_HUD_SPEED.equals(intent.getAction())) {
            optionalHudSpeedBootstrapStartId = startId;
            handler.removeCallbacks(finishOptionalHudSpeedBootstrap);
            handler.postDelayed(finishOptionalHudSpeedBootstrap,
                    OPTIONAL_HUD_SPEED_BOOTSTRAP_MS);
        } else if (intent != null && ACTION_KEEP_CLUSTER_ENDPOINT.equals(intent.getAction())) {
            if (clusterProjectionEnabled) clusterEndpointStartId = startId;
            else stopSelfResult(startId);
        } else {
            stopSelfResult(startId);
        }
        return START_NOT_STICKY;
    }

    @Override
    public boolean onUnbind(Intent intent) {
        disconnectCurrentClient();
        return false;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(finishOptionalHudSpeedBootstrap);
        handler.removeCallbacks(sendLatestProtectedAreas);
        protectedAreasSendPosted = false;
        optionalHudSpeedBootstrapStartId = 0;
        clusterEndpointStartId = 0;
        if (instance == this) instance = null;
        disconnectCurrentClient();
        HudSpeedCameraBridgeClient cameraBridge = hudSpeedCameraBridge;
        hudSpeedCameraBridge = null;
        if (cameraBridge != null) cameraBridge.stop();
        HandlerThread thread = parserThread;
        synchronized (parserQueueLock) {
            pendingSnapshot = null;
            pendingRouteGeometry = null;
            snapshotDrainPosted = false;
            routeGeometryDrainPosted = false;
        }
        parser = null;
        parserThread = null;
        if (thread != null) thread.quitSafely();
        super.onDestroy();
    }

    private void stopClusterEndpointIfIdle() {
        synchronized (SURFACE_LOCK) {
            if (publishedClusterSurface != null) return;
        }
        int startId = clusterEndpointStartId;
        clusterEndpointStartId = 0;
        if (startId != 0) stopSelfResult(startId);
    }

    /** Readiness belongs to one live producer Surface generation, not a display-wide boolean. */
    public static boolean isMapContentReady(@Nullable Surface surface, boolean cluster) {
        synchronized (SURFACE_LOCK) {
            SurfaceLease lease = cluster ? publishedClusterSurface : publishedSurface;
            return lease != null && lease.surface == surface && lease.contentReady;
        }
    }

    /** Local IPC handoff only, not MapKit tile readiness or an acknowledgement of a drawn frame. */
    public static long sentMapGeneration(@Nullable Surface surface, boolean cluster) {
        synchronized (SURFACE_LOCK) {
            SurfaceLease lease = cluster ? publishedClusterSurface : publishedSurface;
            return lease != null && lease.surface == surface && lease.dispatched
                    ? lease.generation : -1L;
        }
    }

    /** A queued GL clear belongs to Natro even if the consumer latches it after dispatch. */
    public static boolean isMapInitialClear(@Nullable Surface surface, boolean cluster, long timestampNs) {
        synchronized (SURFACE_LOCK) {
            SurfaceLease lease = cluster ? publishedClusterSurface : publishedSurface;
            return lease != null && lease.surface == surface && lease.primer.isInitialClear(timestampNs);
        }
    }

    private void acceptMapReadiness(boolean cluster, @NonNull Bundle data) {
        long generation;
        boolean ready;
        String observation;
        synchronized (SURFACE_LOCK) {
            SurfaceLease lease = cluster ? publishedClusterSurface : publishedSurface;
            if (lease == null || lease.generation != data.getLong(
                    NavigationBridgeContract.KEY_SURFACE_GENERATION, -1L)) return;
            observation = data.getString(NavigationBridgeContract.KEY_ERROR_DETAIL, "");
            ready = "ready".equals(observation);
            lease.contentReady = ready;
            generation = lease.generation;
            MapStartupDiagnostics.readiness(cluster, generation, observation);
        }
        sendProtectedAreas(cluster);
        DiagnosticJournal.info(cluster ? "cluster-map" : "hud-map",
                "MapKit readiness ACK received; generation=" + generation
                        + ", readiness_ack=" + MapReadinessEvidence.normalize(observation)
                        + ", interpretation=producer_state_only, physical_display=unknown, absence_inference=unsupported");
    }

    private boolean onMessage(@NonNull Message message) {
        final int sendingUid = message.sendingUid;
        if (message.what == NavigationBridgeContract.MSG_HELLO) {
            // PackageManager/signature checks cross Binder and are intentionally paid only when a
            // session is established. Every later message is bound to the already authenticated
            // UID, random session id and death-linked Messenger below.
            if (!NavigationBridgeCallerVerifier.isTrustedNavigator(this, sendingUid)) {
                rejectUntrustedUid(sendingUid);
                return true;
            }
            acceptHello(message, sendingUid);
            try { dezz.status.widget.diagnostics.SystemProcessDiagnostics.navigatorEndpoint("endpoint_trusted_hello_return"); }
            catch (Throwable diagnosticUnavailable) { }
            return true;
        }

        Client current = client;
        if (current == null || current.uid != sendingUid
                || !current.sessionId.equals(sessionFrom(message))) {
            replyError(message.replyTo, "SESSION_REQUIRED", "Send an authenticated HELLO first");
            return true;
        }
        current.lastSeenElapsedMs = android.os.SystemClock.elapsedRealtime();
        // Propagate a debug toggle with the next authenticated exchange. Do not reset
        // map configuration, start a service, or rebind the producer to change tracing.
        if (message.what != NavigationBridgeContract.MSG_HEARTBEAT
                && current.gapDiagnostics != DiagnosticJournal.isEnabled()) {
            replyCapabilities(current);
        }
        try {
            switch (message.what) {
                case NavigationBridgeContract.MSG_HUD_MAP_READY:
                case NavigationBridgeContract.MSG_CLUSTER_MAP_READY:
                    acceptMapReadiness(message.what == NavigationBridgeContract.MSG_CLUSTER_MAP_READY,
                            message.getData());
                    break;
                case NavigationBridgeContract.MSG_NAVIGATION_SNAPSHOT:
                    enqueueSnapshot(current, message.getData().getString(
                            NavigationBridgeContract.KEY_SNAPSHOT_JSON, ""));
                    break;
                case NavigationBridgeContract.MSG_ROUTE_GEOMETRY:
                    enqueueRouteGeometry(current, message.getData().getString(
                            NavigationBridgeContract.KEY_ROUTE_GEOMETRY_JSON, ""));
                    break;
                case NavigationBridgeContract.MSG_MANEUVER_ARTWORK:
                    acceptManeuverArtwork(current, message.getData());
                    break;
                case NavigationBridgeContract.MSG_HUD_SURFACE_LOST:
                    String surfaceLoss = "Navigator reported HUD surface loss, generation="
                            + message.getData().getLong(
                                    NavigationBridgeContract.KEY_SURFACE_GENERATION, -1L)
                            + ", detail=" + message.getData().getString(
                            NavigationBridgeContract.KEY_ERROR_DETAIL, "");
                    Log.i(TAG, surfaceLoss);
                    DiagnosticJournal.warn("hud-map", surfaceLoss);
                    break;
                case NavigationBridgeContract.MSG_CLUSTER_SURFACE_LOST:
                    long failedClusterGeneration = message.getData().getLong(
                            NavigationBridgeContract.KEY_SURFACE_GENERATION, -1L);
                    String clusterSurfaceLoss =
                            "Navigator reported instrument-cluster surface loss, generation="
                                    + failedClusterGeneration
                                    + ", detail=" + message.getData().getString(
                                    NavigationBridgeContract.KEY_ERROR_DETAIL, "");
                    Log.i(TAG, clusterSurfaceLoss);
                    DiagnosticJournal.warn("cluster-map", clusterSurfaceLoss);
                    recoverClusterSurface(failedClusterGeneration);
                    break;
                case NavigationBridgeContract.MSG_HEARTBEAT:
                    replyCapabilities(current);
                    break;
                case NavigationBridgeContract.MSG_DIAGNOSTIC:
                    String detail = message.getData().getString(
                            NavigationBridgeContract.KEY_ERROR_DETAIL, "empty event");
                    if (DiagnosticJournal.isEnabled() || !detail.startsWith("maneuver-gap")) {
                        DiagnosticJournal.info("navigation-runtime", detail);
                    }
                    break;
                default:
                    replyError(current.messenger, "UNKNOWN_MESSAGE",
                            "Unsupported message " + message.what);
                    break;
            }
        } catch (IllegalArgumentException failure) {
            replyError(current.messenger, "INVALID_PAYLOAD", failure.getMessage());
        }
        return true;
    }

    private void acceptManeuverArtwork(@NonNull Client current, @NonNull Bundle data) {
        data.setClassLoader(Bitmap.class.getClassLoader());
        Bitmap artwork;
        try {
            artwork = data.getParcelable(NavigationBridgeContract.KEY_MANEUVER_ARTWORK);
        } catch (RuntimeException invalidParcel) {
            artwork = null;
        }
        long sequence = data.getLong(NavigationBridgeContract.KEY_SEQUENCE, -1L);
        String identity = data.getString(
                NavigationBridgeContract.KEY_MANEUVER_IDENTITY, "");
        if (artwork == null || !NavigationBridgeStateStore.publishManeuverArtwork(
                current.sessionId, sequence, identity, artwork)) {
            replyError(current.messenger, "INVALID_MANEUVER_ARTWORK",
                    "Artwork must be bounded and match the current maneuver frame");
        }
    }

    private static void rejectUntrustedUid(int sendingUid) {
        Log.w(TAG, "Rejected bridge message from uid=" + sendingUid);
        DiagnosticJournal.warn("navigation-bridge",
                "rejected message: Navigator package/signature mismatch; uid=" + sendingUid);
    }

    private void acceptHello(@NonNull Message message, int sendingUid) {
        Bundle data = message.getData();
        int protocol = data.getInt(NavigationBridgeContract.KEY_PROTOCOL_VERSION, -1);
        String packageName = data.getString(NavigationBridgeContract.KEY_CLIENT_PACKAGE, "");
        String session = NavigationBridgeStateStore.boundedSession(
                data.getString(NavigationBridgeContract.KEY_SESSION_ID, ""));
        Messenger reply = message.replyTo;
        if (protocol != NavigationBridgeContract.PROTOCOL_VERSION
                || !NavigationBridgeContract.NAVIGATOR_PACKAGE.equals(packageName)
                || session.isEmpty() || reply == null) {
            replyError(reply, "INVALID_HELLO", "Protocol, package, session or replyTo mismatch");
            return;
        }

        disconnectCurrentClient();
        IBinder remote = reply.getBinder();
        IBinder.DeathRecipient death = () -> handler.post(() -> disconnectIf(remote));
        try {
            remote.linkToDeath(death, 0);
        } catch (RemoteException dead) {
            return;
        }
        client = new Client(
                sendingUid,
                session,
                data.getLong(NavigationBridgeContract.KEY_CAPABILITIES, 0L),
                reply,
                remote,
                death);
        NavigationBridgeStateStore.beginSession(session);
        if ((client.capabilities & NavigationBridgeContract.CAP_MAP_CONTENT_READY) == 0L) {
            DiagnosticJournal.warn("navigation-bridge",
                    "Navigator mod update required: missing CAP_MAP_CONTENT_READY; maps stay masked");
        }
        // A newly authenticated Navigator process gets its own bounded cold-attach budget. A
        // previous dead MapKit session must not leave the live producer permanently exhausted.
        clusterSurfaceRecoveryAttempts = 0;
        replyCapabilities(client);
        sendConfiguration(client);
        requestNavigationState(client);
        sendPublishedSurface();
        sendPublishedClusterSurface();
        sendExternalCameras();
        Log.i(TAG, "Authenticated Navigator bridge session started");
        DiagnosticJournal.info("navigation-bridge",
                "authenticated Navigator session started; capabilities="
                        + Long.toHexString(client.capabilities));
        if ((client.capabilities & (NavigationBridgeContract.CAP_MANEUVER_ARTWORK
                | NavigationBridgeContract.CAP_MANEUVER_COMMANDS)) == 0L) {
            DiagnosticJournal.warn("navigation-bridge",
                    "Navigator has no stock maneuver artwork/commands capability; "
                            + "install the compatible Navigator from the Natro release pair");
        }
    }

    private void enqueueSnapshot(@NonNull Client current, @NonNull String raw) {
        Handler worker = parser;
        if (worker == null) return;
        synchronized (parserQueueLock) {
            pendingSnapshot = new PendingPayload(current, raw);
            if (snapshotDrainPosted) return;
            snapshotDrainPosted = true;
        }
        if (!worker.post(snapshotDrain)) {
            synchronized (parserQueueLock) {
                snapshotDrainPosted = false;
                pendingSnapshot = null;
            }
        }
    }

    /** Parse at most the newest waiting snapshot, then yield so route work cannot starve. */
    private void drainLatestSnapshot() {
        PendingPayload payload;
        synchronized (parserQueueLock) {
            payload = pendingSnapshot;
            pendingSnapshot = null;
        }
        if (payload != null) acceptSnapshot(payload.client, payload.raw);
        repostSnapshotDrainIfNeeded();
    }

    private void repostSnapshotDrainIfNeeded() {
        Handler worker = parser;
        synchronized (parserQueueLock) {
            if (pendingSnapshot == null || worker == null) {
                snapshotDrainPosted = false;
                return;
            }
            if (worker.post(snapshotDrain)) return;
            snapshotDrainPosted = false;
            pendingSnapshot = null;
        }
    }

    private void acceptSnapshot(@NonNull Client current, @NonNull String raw) {
        final NavigationSnapshotV2 next;
        try {
            next = NavigationSnapshotV2.fromJson(raw);
        } catch (IllegalArgumentException invalid) {
            replyError(current.messenger, "INVALID_PAYLOAD", invalid.getMessage());
            return;
        }
        NavigationSnapshotV2 previous = NavigationBridgeStateStore.snapshot();
        if (!NavigationBridgeStateStore.publishSnapshot(current.sessionId, next)) {
            replyError(current.messenger, "STALE_SNAPSHOT", "Sequence did not advance");
        } else {
            if (!next.routeActive && (previous == null || previous.routeActive)) {
                // One transition write prevents notification-era turns, lanes and lights from
                // resurfacing if this authoritative direct session later disappears.
                NavigationDataRepository.clear(this);
            }
            if (next.sequence == 1L) {
                DiagnosticJournal.info("navigation-bridge",
                        "first navigation snapshot received; routeEpoch=" + next.routeEpoch);
            }
        }
    }

    private void enqueueRouteGeometry(@NonNull Client current, @NonNull String raw) {
        Handler worker = parser;
        if (worker == null) return;
        synchronized (parserQueueLock) {
            pendingRouteGeometry = new PendingPayload(current, raw);
            if (routeGeometryDrainPosted) return;
            routeGeometryDrainPosted = true;
        }
        if (!worker.post(routeGeometryDrain)) {
            synchronized (parserQueueLock) {
                routeGeometryDrainPosted = false;
                pendingRouteGeometry = null;
            }
        }
    }

    /** Route replacement and congestion refresh are state, not an event log: keep only latest. */
    private void drainLatestRouteGeometry() {
        PendingPayload payload;
        synchronized (parserQueueLock) {
            payload = pendingRouteGeometry;
            pendingRouteGeometry = null;
        }
        if (payload != null) acceptRouteGeometry(payload.client, payload.raw);
        repostRouteGeometryDrainIfNeeded();
    }

    private void repostRouteGeometryDrainIfNeeded() {
        Handler worker = parser;
        synchronized (parserQueueLock) {
            if (pendingRouteGeometry == null || worker == null) {
                routeGeometryDrainPosted = false;
                return;
            }
            if (worker.post(routeGeometryDrain)) return;
            routeGeometryDrainPosted = false;
            pendingRouteGeometry = null;
        }
    }

    private void acceptRouteGeometry(@NonNull Client current, @NonNull String raw) {
        final NavigationRouteGeometryV2 next;
        try {
            next = NavigationRouteGeometryV2.fromJson(raw);
        } catch (IllegalArgumentException invalid) {
            replyError(current.messenger, "INVALID_PAYLOAD", invalid.getMessage());
            return;
        }
        if (!NavigationBridgeStateStore.publishRouteGeometry(current.sessionId, next)) {
            replyError(current.messenger, "STALE_ROUTE", "Session or route epoch mismatch");
        }
    }

    private void replyCapabilities(@NonNull Client target) {
        Bundle data = new Bundle();
        data.putInt(NavigationBridgeContract.KEY_PROTOCOL_VERSION,
                NavigationBridgeContract.PROTOCOL_VERSION);
        data.putLong(NavigationBridgeContract.KEY_CAPABILITIES, HOST_CAPABILITIES);
        sendWithDiagnosticState(target, NavigationBridgeContract.MSG_CAPABILITIES, data);
    }

    private static void sendWithDiagnosticState(@NonNull Client target, int what, @NonNull Bundle data) {
        boolean enabled = DiagnosticJournal.isEnabled();
        data.putString(NavigationBridgeContract.KEY_SESSION_ID, target.sessionId);
        data.putBoolean(NavigationBridgeContract.KEY_MANEUVER_GAP_DEBUG, enabled);
        if (send(target.messenger, what, data)) target.gapDiagnostics = enabled;
    }

    private void sendConfiguration(@NonNull Client target) {
        String raw = publishedConfigurationJson;
        if (raw == null) raw = new Preferences(this).navigationIntegrationConfigJson.get();
        NavigationIntegrationConfig config;
        try {
            config = raw.isEmpty()
                    ? new NavigationIntegrationConfig()
                    : NavigationIntegrationConfig.fromJson(raw);
        } catch (IllegalArgumentException invalidStoredValue) {
            config = new NavigationIntegrationConfig();
        }
        try {
            String normalized = config.toJson().toString();
            publishedConfigurationJson = normalized;
            Bundle data = new Bundle();
            data.putString(NavigationBridgeContract.KEY_CONFIGURATION_JSON,
                    NavigationConfigurationProvider.forNavigator(normalized,
                            new Preferences(this).launcherHideTopBarsOnHome.get()));
            sendWithDiagnosticState(target, NavigationBridgeContract.MSG_APPLY_CONFIGURATION, data);
        } catch (JSONException failure) {
            replyError(target.messenger, "CONFIGURATION_ERROR", failure.getMessage());
        }
    }

    private void sendPublishedSurface() {
        SurfaceLease lease;
        synchronized (SURFACE_LOCK) {
            lease = publishedSurface;
        }
        if (lease != null) sendSurface(lease);
    }

    private static void startPrimer(SurfaceLease lease, boolean cluster) {
        lease.primer.start(() -> {
            NavigationHudEndpointService current = instance;
            if (current == null) return;
            synchronized (SURFACE_LOCK) {
                SurfaceLease active = cluster ? publishedClusterSurface : publishedSurface;
                if (active == null || active.primer != lease.primer) return;
            }
            current.handler.post(cluster ? current.sendLatestClusterSurface : current.sendLatestHudSurface);
        });
    }

    private void sendPublishedClusterSurface() {
        SurfaceLease lease;
        synchronized (SURFACE_LOCK) {
            lease = publishedClusterSurface;
        }
        if (lease != null) sendClusterSurface(lease);
    }

    /**
     * MapKit can reject the first cold attach while its process is still restoring. Because the
     * producer Surface remains valid, reissue the same lease under a newer generation instead of
     * waiting for an unrelated TextureView lifecycle event. A bound prevents a broken regional
     * MapKit implementation from creating an endless Binder/rebuild loop.
     */
    private void recoverClusterSurface(long failedGeneration) {
        if (!clusterProjectionEnabled || failedGeneration < 0L
                || clusterSurfaceRecoveryAttempts >= MAX_CLUSTER_SURFACE_RECOVERY_ATTEMPTS) {
            return;
        }
        final SurfaceLease recovered;
        synchronized (SURFACE_LOCK) {
            if (!clusterProjectionEnabled) return;
            SurfaceLease current = publishedClusterSurface;
            if (current == null || current.generation != failedGeneration
                    || !current.surface.isValid()) return;
            recovered = new SurfaceLease(current.surface, current.width, current.height,
                    current.dpi, ++nextSurfaceGeneration, current.primer);
            recovered.protectedViewport = current.protectedViewport;
            recovered.protectedRects = current.protectedRects;
            recovered.protectedRevision = current.protectedRevision;
            publishedClusterSurface = recovered;
            MapStartupDiagnostics.begin(true, recovered.surface, recovered.generation,
                    recovered.width, recovered.height, recovered.dpi);
        }
        int attempt = ++clusterSurfaceRecoveryAttempts;
        long delay = Math.min(4_000L,
                CLUSTER_SURFACE_RECOVERY_BASE_MS << Math.min(4, attempt - 1));
        handler.removeCallbacks(sendLatestClusterSurface);
        handler.postDelayed(sendLatestClusterSurface, delay);
        DiagnosticJournal.info("cluster-map",
                "reissuing cold cluster surface after MapKit loss; attempt=" + attempt
                        + ", generation=" + recovered.generation + ", delayMs=" + delay);
    }

    private void resetClusterSurfaceRecovery(long ownerGeneration) {
        synchronized (SURFACE_LOCK) {
            if (publishedClusterSurface == null
                    || publishedClusterSurface.generation != ownerGeneration) return;
        }
        clusterSurfaceRecoveryAttempts = 0;
    }

    private void requestNavigationState(@NonNull Client current) {
        Bundle data = new Bundle();
        data.putString(NavigationBridgeContract.KEY_SESSION_ID, current.sessionId);
        if ((current.capabilities & NavigationBridgeContract.CAP_NAVIGATION_SNAPSHOT) != 0L) {
            send(current.messenger, NavigationBridgeContract.MSG_REQUEST_SNAPSHOT, data);
        }
        if ((current.capabilities & NavigationBridgeContract.CAP_ROUTE_GEOMETRY) != 0L) {
            Bundle routeData = new Bundle(data);
            send(current.messenger, NavigationBridgeContract.MSG_REQUEST_ROUTE_GEOMETRY,
                    routeData);
        }
    }

    private void sendSurface(@NonNull SurfaceLease lease) {
        Client current = client;
        if (current == null || !supportsDirectHudMap(current) || !lease.surface.isValid()
                || !lease.primer.complete) return;
        final int width;
        final int height;
        final int dpi;
        synchronized (SURFACE_LOCK) {
            if (publishedSurface != lease) return;
            width = lease.width;
            height = lease.height;
            dpi = lease.dpi;
        }
        Bundle data = new Bundle();
        data.putString(NavigationBridgeContract.KEY_SESSION_ID, current.sessionId);
        data.putParcelable(NavigationBridgeContract.KEY_SURFACE, lease.surface);
        data.putInt(NavigationBridgeContract.KEY_SURFACE_WIDTH, width);
        data.putInt(NavigationBridgeContract.KEY_SURFACE_HEIGHT, height);
        data.putInt(NavigationBridgeContract.KEY_SURFACE_DPI, dpi);
        data.putLong(NavigationBridgeContract.KEY_SURFACE_GENERATION, lease.generation);
        boolean sent = send(current.messenger, NavigationBridgeContract.MSG_ATTACH_HUD_SURFACE, data);
        synchronized (SURFACE_LOCK) {
            if (publishedSurface == lease && client == current) {
                lease.dispatched = sent;
                MapStartupDiagnostics.dispatch(false, lease.generation, sent);
            }
        }
        sendProtectedAreas(false);
        DiagnosticJournal.info("hud-map",
                "HUD surface lease IPC; sent=" + sent + ", generation=" + lease.generation
                        + ", size=" + width + "x" + height);
    }

    private void sendSurfaceDetach(long generation) {
        Client current = client;
        if (current == null || !supportsDirectHudMap(current)) return;
        Bundle data = new Bundle();
        data.putString(NavigationBridgeContract.KEY_SESSION_ID, current.sessionId);
        data.putLong(NavigationBridgeContract.KEY_SURFACE_GENERATION, generation);
        send(current.messenger, NavigationBridgeContract.MSG_DETACH_HUD_SURFACE, data);
    }

    private void sendClusterSurface(@NonNull SurfaceLease lease) {
        Client current = client;
        if (current == null || !supportsDirectClusterMap(current)
                || !lease.surface.isValid() || !lease.primer.complete) return;
        final int width;
        final int height;
        final int dpi;
        synchronized (SURFACE_LOCK) {
            if (publishedClusterSurface != lease) return;
            width = lease.width;
            height = lease.height;
            dpi = lease.dpi;
        }
        Bundle data = new Bundle();
        data.putString(NavigationBridgeContract.KEY_SESSION_ID, current.sessionId);
        data.putParcelable(NavigationBridgeContract.KEY_SURFACE, lease.surface);
        data.putInt(NavigationBridgeContract.KEY_SURFACE_WIDTH, width);
        data.putInt(NavigationBridgeContract.KEY_SURFACE_HEIGHT, height);
        data.putInt(NavigationBridgeContract.KEY_SURFACE_DPI, dpi);
        data.putLong(NavigationBridgeContract.KEY_SURFACE_GENERATION, lease.generation);
        boolean sent = send(current.messenger, NavigationBridgeContract.MSG_ATTACH_CLUSTER_SURFACE, data);
        synchronized (SURFACE_LOCK) {
            if (publishedClusterSurface == lease && client == current) {
                lease.dispatched = sent;
                MapStartupDiagnostics.dispatch(true, lease.generation, sent);
            }
        }
        sendProtectedAreas(true);
        DiagnosticJournal.info("cluster-map",
                "instrument-cluster surface lease IPC; sent=" + sent + ", generation="
                        + lease.generation + ", size=" + width + "x" + height);
    }

    private void sendClusterSurfaceDetach(long generation) {
        Client current = client;
        if (current == null || !supportsDirectClusterMap(current)) return;
        Bundle data = new Bundle();
        data.putString(NavigationBridgeContract.KEY_SESSION_ID, current.sessionId);
        data.putLong(NavigationBridgeContract.KEY_SURFACE_GENERATION, generation);
        send(current.messenger, NavigationBridgeContract.MSG_DETACH_CLUSTER_SURFACE, data);
    }

    private void sendExternalCameras() {
        Client current = client;
        String raw = latestExternalCamerasJson;
        if (current == null || raw.isEmpty()
                || (current.capabilities
                & NavigationBridgeContract.CAP_EXTERNAL_CAMERA_OVERLAY) == 0L) return;
        Bundle data = new Bundle();
        data.putString(NavigationBridgeContract.KEY_SESSION_ID, current.sessionId);
        data.putString(NavigationBridgeContract.KEY_EXTERNAL_CAMERAS_JSON, raw);
        send(current.messenger, NavigationBridgeContract.MSG_EXTERNAL_CAMERAS, data);
    }

    private static boolean supportsDirectHudMap(@NonNull Client value) {
        long required = NavigationBridgeContract.CAP_HUD_INDEPENDENT_MAP_WINDOW
                | NavigationBridgeContract.CAP_HUD_DIRECT_SURFACE
                | NavigationBridgeContract.CAP_MAP_CONTENT_READY;
        return (value.capabilities & required) == required;
    }

    private static boolean supportsDirectClusterMap(@NonNull Client value) {
        long required = NavigationBridgeContract.CAP_CLUSTER_INDEPENDENT_MAP_WINDOW
                | NavigationBridgeContract.CAP_CLUSTER_DIRECT_SURFACE
                | NavigationBridgeContract.CAP_MAP_CONTENT_READY;
        return (value.capabilities & required) == required;
    }

    private void disconnectIf(@NonNull IBinder remote) {
        Client current = client;
        if (current != null && current.remote == remote) disconnectCurrentClient();
    }

    private void disconnectCurrentClient() {
        Client current = client;
        client = null;
        synchronized (SURFACE_LOCK) {
            if (publishedSurface != null) publishedSurface.contentReady = false;
            if (publishedClusterSurface != null) publishedClusterSurface.contentReady = false;
            if (publishedSurface != null) publishedSurface.dispatched = false;
            if (publishedClusterSurface != null) publishedClusterSurface.dispatched = false;
            MapStartupDiagnostics.bridgeLost();
        }
        if (current == null) return;
        NavigationSnapshotV2 direct = NavigationBridgeStateStore.snapshot();
        try {
            current.remote.unlinkToDeath(current.deathRecipient, 0);
        } catch (RuntimeException ignored) {}
        NavigationBridgeStateStore.endSession(current.sessionId);
        if (direct != null) {
            // Disconnect is also an explicit end-of-authority event. Clear once here so legacy
            // caches cannot revive the last direct route while Navigator is no longer connected.
            NavigationDataRepository.clear(this);
        }
        Log.i(TAG, "Navigator bridge session ended");
        DiagnosticJournal.warn("navigation-bridge", "Navigator bridge session ended");
    }

    @NonNull
    private static String sessionFrom(@NonNull Message message) {
        return NavigationBridgeStateStore.boundedSession(message.getData().getString(
                NavigationBridgeContract.KEY_SESSION_ID, ""));
    }

    private static void replyError(@Nullable Messenger target, @NonNull String code,
                                   @Nullable String detail) {
        if (target == null) return;
        Bundle data = new Bundle();
        data.putString(NavigationBridgeContract.KEY_ERROR_CODE, code);
        data.putString(NavigationBridgeContract.KEY_ERROR_DETAIL,
                detail == null ? "" : detail);
        send(target, NavigationBridgeContract.MSG_ERROR, data);
    }

    private static boolean send(@NonNull Messenger target, int what, @NonNull Bundle data) {
        Message response = Message.obtain(null, what);
        response.setData(data);
        try {
            target.send(response);
            return true;
        } catch (RemoteException ignored) {
            return false;
        }
    }

    /** Immutable hand-off from the Messenger main Looper to the bounded parser queue. */
    private static final class PendingPayload {
        @NonNull final Client client;
        @NonNull final String raw;

        PendingPayload(@NonNull Client client, @NonNull String raw) {
            this.client = client;
            this.raw = raw;
        }
    }

    private static final class Client {
        final int uid;
        @NonNull final String sessionId;
        final long capabilities;
        @NonNull final Messenger messenger;
        @NonNull final IBinder remote;
        @NonNull final IBinder.DeathRecipient deathRecipient;
        boolean gapDiagnostics;
        long lastSeenElapsedMs = android.os.SystemClock.elapsedRealtime();

        Client(int uid, @NonNull String sessionId, long capabilities,
               @NonNull Messenger messenger, @NonNull IBinder remote,
               @NonNull IBinder.DeathRecipient deathRecipient) {
            this.uid = uid;
            this.sessionId = sessionId;
            this.capabilities = capabilities;
            this.messenger = messenger;
            this.remote = remote;
            this.deathRecipient = deathRecipient;
        }
    }

    private static final class SurfaceLease {
        @NonNull final Surface surface;
        // Geometry is immutable per generation. A resize must create a new generation because
        // MapKit fixes an OffscreenMapWindow's viewport at construction time.
        final int width;
        final int height;
        final int dpi;
        final long generation;
        final MapSurfacePrimer primer;
        boolean contentReady;
        boolean dispatched;
        float[] protectedViewport;
        float[] protectedRects;
        long protectedRevision;

        SurfaceLease(@NonNull Surface surface, int width, int height,
                     int dpi, long generation, MapSurfacePrimer primer) {
            this.surface = surface;
            this.width = width;
            this.height = height;
            this.dpi = dpi;
            this.generation = generation;
            this.primer = primer;
        }
    }
}
