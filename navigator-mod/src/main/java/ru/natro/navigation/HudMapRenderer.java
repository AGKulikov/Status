/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.util.Log;
import android.view.Surface;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Clean-room owner of the second MapKit MapWindow rendered directly into Natro's HUD Surface.
 *
 * <p>Reflection keeps this patch source compilable against the Android SDK alone. At runtime every
 * resolved class and method is present in the exact 30.3.0 baseline. The renderer uses MapKit's
 * public external-surface path: createOffscreenMapWindow -> SurfaceFactory.from -> addSurface,
 * followed by removeSurface during teardown. It never calls captureScreenshot.</p>
 */
final class HudMapRenderer {
    interface FailureReporter {
        void onSurfaceLost(long generation, String detail);
    }
    interface ReadinessReporter { void onMapReady(long generation, String observation); }
    private ReadinessReporter readinessReporter;
    private Object mapLoadedListener;
    private boolean mapConfigured;
    private boolean mapContentLoaded;
    private boolean mapReadyReported;
    private long lastMapObservationGeneration = -1;
    private String lastMapObservation = "";

    void setReadinessReporter(ReadinessReporter value) { readinessReporter = value; }

    boolean hasManeuverReplacement() {
        // The optional tile counter can be zero while this map and its exact uploaded sign
        // are visible. The layer below verifies current identity, upload, freshness and viewport.
        return mapConfigured && runtimeSurfaceAttached && profile.enabled
                && laneGuidanceMapLayer.hasManeuverReplacement();
    }

    String maneuverReplacementIdentity() {
        return hasManeuverReplacement() ? laneGuidanceMapLayer.maneuverReplacementIdentity() : "";
    }

    private void reportMapReady(String observation) {
        if (readinessReporter != null && generation >= 0L) {
            if (generation == lastMapObservationGeneration && observation.equals(lastMapObservation)) return;
            lastMapObservationGeneration = generation;
            lastMapObservation = observation;
            try { readinessReporter.onMapReady(generation, observation); }
            catch (Throwable diagnosticUnavailable) { /* optional telemetry cannot stop a map */ }
        }
    }

    private static final String TAG = "NatroHudMap";
    /** High, stable slots avoid replacing styles that Navigator itself may install. */
    private static final int CUSTOM_STYLE_ID = 0x4E415452; // "NATR"
    private static final int VISIBILITY_STYLE_ID = CUSTOM_STYLE_ID + 1;
    private static final int TRAFFIC_STYLE_ID = CUSTOM_STYLE_ID + 2;
    /** Match the main map's road-width traffic instead of the custom thick route stroke. */
    private static final String BACKGROUND_TRAFFIC_STYLE =
            "[{\"types\":\"polyline\",\"stylers\":{\"scale\":0.45}}]";
    private final Context context;
    private final FailureReporter reporter;
    private final MapCursorStyler cursorStyler;
    private final MapOverlayPlacementCoordinator overlayPlacement;
    private final TrafficLightMapLayer trafficLightMapLayer;
    private final RouteTrafficLightMapLayer routeTrafficLightMapLayer;
    private final CameraDirectionMapLayer cameraDirectionMapLayer;
    private final SpeedBumpMapLayer speedBumpMapLayer;
    private final LaneGuidanceMapLayer laneGuidanceMapLayer;
    private final RouteTurnMapLayer routeTurnMapLayer;
    private final AlternativeRouteMapLayer alternativeRouteMapLayer;
    private final RoadEventRouteSynchronizer roadEventRouteSynchronizer;
    private final RouteRoadEventMapLayer routeRoadEventMapLayer;
    private final String profileSection;
    private final String displayName;
    private final boolean adaptiveFrameRate;

    private Surface surface;
    private int width;
    private int height;
    private long generation = -1L;
    private Object offscreenMapWindow;
    private Object runtimeSurface;
    private boolean runtimeSurfaceAttached;
    private Object mapWindow;
    private Object map;
    private Object trafficLayer;
    private Object roadEventStyleProvider;
    private ScaledRoadEventStyleProvider scaledRoadEventStyleProvider;
    private Object roadEventsManager;
    private Object roadEventsLayer;
    private Object routeCollection;
    private Object destinationCollection;
    private Object routePolyline;
    private Object routeDestinationPlacemark;
    private Object destinationIconStyle;
    private Object destinationImageProvider;
    private Bitmap destinationIconBitmap;
    private Object activeRoute;
    private long activeRouteEpoch = -1L;
    private long activeJamFingerprint;
    private RoutePolylineStyler.JamStyle activeJamStyle =
            RoutePolylineStyler.JamStyle.EMPTY;
    private final ArrayList<Integer> routeColorScratch = new ArrayList<>();
    private int renderedRouteSegmentIndex;
    private double renderedRouteSegmentPosition = Double.NaN;
    private int renderedRouteSegmentCount;
    private NavigatorStatePublisher.CameraState initialCamera;
    private NavigatorStatePublisher.CameraState navigationCamera;
    private NavigatorStatePublisher.NavigationFrame latestNavigationFrame;
    /** Frozen source position for FREE mode; profile tilt/zoom may still change around it. */
    private NavigatorStatePublisher.CameraState freeCameraSource;
    private AppliedCamera lastAppliedCamera;
    private boolean routeGuidanceActive;
    private double latestSpeedKmh = Double.NaN;
    private int appliedMaximumFps = -1;
    private long appliedLayerOrderFingerprint = Long.MIN_VALUE;
    private long lastLayerOrderApplyElapsedMs;
    private long lastOverlayLayoutElapsedMs;
    private final android.os.Handler placementHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean placementPosted;
    private boolean placementRunning;
    private boolean placementDirty;
    private long protectedAreasRevision = Long.MIN_VALUE;
    private long protectedAreasGeneration = -1L;
    private int protectedAreasWidth, protectedAreasHeight;
    private float[] protectedViewport, protectedRects;
    private final MapCompositionDiagnostics compositionDiagnostics = new MapCompositionDiagnostics();
    private Object placementCameraListener;
    private java.lang.ref.WeakReference<Object> placementCameraListenerReference;
    private Object destinationPoint;
    private boolean destinationReady;
    private Object destinationImageCallback;
    private final Runnable placementPass = () -> {
        placementPosted = false;
        if (!placementDirty || mapWindow == null) return;
        compositionDiagnostics.scheduledLayoutStarted(android.os.SystemClock.elapsedRealtime());
        relayoutOverlays(true);
    };
    private NavigationMapProfile profile = new NavigationMapProfile();

    HudMapRenderer(Context context, FailureReporter reporter) {
        this(context, reporter, "hudMap", "HUD", false);
    }

    HudMapRenderer(Context context, FailureReporter reporter, String profileSection,
                   String displayName, boolean adaptiveFrameRate) {
        this.context = context.getApplicationContext();
        this.reporter = reporter;
        this.profileSection = profileSection;
        this.displayName = displayName;
        this.adaptiveFrameRate = adaptiveFrameRate;
        cursorStyler = new MapCursorStyler(this.context);
        overlayPlacement = new MapOverlayPlacementCoordinator("hudMap".equals(profileSection));
        overlayPlacement.setDiagnosticProfile(profileSection);
        trafficLightMapLayer = new TrafficLightMapLayer(this.context, overlayPlacement);
        routeTrafficLightMapLayer = new RouteTrafficLightMapLayer(
                this.context, overlayPlacement);
        cameraDirectionMapLayer = new CameraDirectionMapLayer(this.context, overlayPlacement);
        cameraDirectionMapLayer.setInventoryListener(this::applyRoadEventVisibility);
        speedBumpMapLayer = new SpeedBumpMapLayer(this.context, overlayPlacement);
        laneGuidanceMapLayer = new LaneGuidanceMapLayer(this.context, overlayPlacement);
        routeTurnMapLayer = new RouteTurnMapLayer(this.context);
        alternativeRouteMapLayer = new AlternativeRouteMapLayer(this.context,
                overlayPlacement);
        roadEventRouteSynchronizer = new RoadEventRouteSynchronizer();
        routeRoadEventMapLayer = new RouteRoadEventMapLayer(displayName);
        routeRoadEventMapLayer.setPlacementInvalidationListener(this::requestOverlayLayout);
        laneGuidanceMapLayer.setPlacementInvalidationListener(this::requestTurnLayout);
        trafficLightMapLayer.setPlacementInvalidationListener(this::requestOverlayLayout);
        trafficLightMapLayer.setDisplayedLightsListener(() -> {
            syncDisplayedTrafficLights();
            requestOverlayLayout();
        });
        cameraDirectionMapLayer.setPlacementInvalidationListener(this::requestOverlayLayout);
        alternativeRouteMapLayer.setPlacementInvalidationListener(this::requestOverlayLayout);
    }

    void updateProtectedAreas(long surfaceGeneration, long revision, int frameWidth, int frameHeight,
                              float[] viewport, float[] rects) {
        String rejection = surfaceGeneration != generation ? "generation_mismatch"
                : frameWidth != width || frameHeight != height ? "size_mismatch"
                : protectedAreasGeneration == surfaceGeneration && revision < protectedAreasRevision ? "stale_revision" : null;
        if (rejection == null) {
            protectedAreasRevision = revision;
            protectedAreasGeneration = surfaceGeneration;
            protectedAreasWidth = frameWidth; protectedAreasHeight = frameHeight;
            protectedViewport = viewport == null ? null : viewport.clone();
            protectedRects = rects == null ? null : rects.clone();
            overlayPlacement.setProtectedAreas(protectedViewport, protectedRects);
            requestOverlayLayout();
        }
        // Messenger failure may synchronously tear down this renderer. Diagnostics must
        // run after the update and cannot restore a stale mask after that teardown.
        try {
            String diagnostic = compositionDiagnostics.record(android.os.SystemClock.elapsedRealtime(), profileSection,
                    rejection == null ? "accepted" : rejection, surfaceGeneration, revision, frameWidth, frameHeight,
                    mapWindow != null, viewport, rects);
            if (diagnostic != null) NavigationBridgeClient.reportDiagnostic(diagnostic);
        } catch (Throwable ignored) { /* Diagnostic transport never controls composition. */ }
    }

    void applyConfiguration(String raw) {
        NavigationMapProfile next = NavigationMapProfile.fromConfiguration(raw, profileSection);
        boolean enabledChanged = profile.enabled != next.enabled;
        boolean cameraModeChanged = !profile.cameraMode.equals(next.cameraMode);
        profile = next;
        if (cameraModeChanged) {
            freeCameraSource = null;
        }
        if (surface == null) return;
        if (enabledChanged) {
            if (profile.enabled) startRenderer();
            else stopRenderer(false);
        } else if (mapWindow != null) {
            applyProfile();
        } else if (profile.enabled) {
            startRenderer();
        }
    }

    void attach(Surface next, int nextWidth, int nextHeight, long nextGeneration) {
        if (next == null || !next.isValid() || nextWidth <= 0 || nextHeight <= 0
                || nextGeneration < 0L) {
            if (next != null) try { next.release(); } catch (RuntimeException ignored) {}
            return;
        }
        if (nextGeneration <= generation) {
            try { next.release(); } catch (RuntimeException ignored) {}
            return;
        }
        stopRenderer(true);
        surface = next;
        width = nextWidth;
        height = nextHeight;
        generation = nextGeneration;
        if (profile.enabled) startRenderer();
    }

    void detach(long detachedGeneration) {
        // Ignore only an older revocation. The host may coalesce a resize generation and revoke
        // it before its delayed ATTACH reaches us; that newer revocation must still stop the
        // previously attached generation that points at the same destroyed producer Surface.
        if (detachedGeneration < generation) return;
        stopRenderer(true);
    }

    void disconnect() {
        stopRenderer(true);
    }

    /** Background MapKit work is retained only for a live, enabled external MapWindow. */
    boolean hasActiveMapWindow() {
        return profile.enabled && mapWindow != null && surface != null && surface.isValid();
    }

    /**
     * Uses one primary-camera sample only to avoid a blank cold-start map before Guidance emits
     * its first location. Subsequent pan/zoom/rotation gestures on the main map are ignored.
     */
    void updateInitialCamera(NavigatorStatePublisher.CameraState state) {
        if (state == null || !state.isValid() || initialCamera != null
                || navigationCamera != null) return;
        initialCamera = state;
        applyCamera(false);
    }

    /** Clears route-scoped presentation when Navigator no longer has a Navigation session. */
    void updateNavigationRuntime(Object nextNavigation) {
        if (nextNavigation == null) {
            routeGuidanceActive = false;
            latestNavigationFrame = null;
            navigationCamera = null;
            cursorStyler.clearFix();
            overlayPlacement.updateNavigationState(false, false, 0, Double.NaN,
                    Double.NaN, Double.NaN, 0);
            trafficLightMapLayer.clearData();
            routeTrafficLightMapLayer.clearData();
            cameraDirectionMapLayer.clearData();
            speedBumpMapLayer.clearData();
            laneGuidanceMapLayer.clearData();
            routeTurnMapLayer.clearData();
            alternativeRouteMapLayer.clearData();
            roadEventRouteSynchronizer.clearData();
            activeRoute = null;
            activeJamFingerprint = 0L;
            activeJamStyle = RoutePolylineStyler.JamStyle.EMPTY;
            overlayPlacement.updateRoute(activeRouteEpoch, null);
            applyTrafficPresentation();
            rebuildRoute();
            applyRoadEventVisibility();
            applyCamera(false);
        }
    }

    /** Canonical navigation location, independent from every visual operation on the main map. */
    void updateNavigationState(long routeEpoch, NavigatorStatePublisher.NavigationFrame frame) {
        if (frame == null || routeEpoch != activeRouteEpoch) return;
        long started = android.os.SystemClock.elapsedRealtime();
        long owner = generation;
        if (runtimeSurfaceAttached) compositionDiagnostics.navigationInput(started);
        NavigatorStatePublisher.NavigationFrame previous = latestNavigationFrame;
        applyNavigationFrame(routeEpoch, frame);
        if (runtimeSurfaceAttached && generation == owner) {
            long completed = android.os.SystemClock.elapsedRealtime();
            compositionDiagnostics.navigationApplied(started, completed);
            if (frame == latestNavigationFrame && activeRouteEpoch == routeEpoch)
                expediteResumedFrame(previous, frame, completed);
        }
    }

    private void applyNavigationFrame(long routeEpoch, NavigatorStatePublisher.NavigationFrame frame) {
        latestNavigationFrame = frame;
        syncOverlayNavigationState();
        boolean routeVisibilityChanged = routeGuidanceActive != frame.routeActive;
        routeGuidanceActive = frame.routeActive;
        if (routeVisibilityChanged) {
            applyRoadEventVisibility();
        }
        trafficLightMapLayer.update(routeEpoch, frame.routeActive,
                frame.trafficLightsSampleElapsedMs, frame.trafficLights);
        syncDisplayedTrafficLights();
        routeTrafficLightMapLayer.updateNavigationState(frame.routeActive,
                frame.routeProgressValid, frame.routeSegmentIndex,
                frame.routeSegmentPosition);
        cameraDirectionMapLayer.update(frame.routeActive,
                frame.cameraDirectionsSampleElapsedMs, frame.cameraDirections);
        speedBumpMapLayer.updateNavigationState(frame.routeActive,
                frame.routeProgressValid, frame.routeSegmentIndex,
                frame.routeSegmentPosition);
        laneGuidanceMapLayer.update(frame.routeActive,
                frame.laneGuidanceSampleElapsedMs, frame.laneGuidance,
                frame.turnBalloon, activeRouteEpoch);
        routeTurnMapLayer.update(frame.routeActive,
                frame.routeTurnsSampleElapsedMs, frame.routeTurns);
        applySublayerOrder();
        if (!frame.isValid()) {
            navigationCamera = null;
            cursorStyler.clearFix();
            relayoutOverlays(false);
            return;
        }
        try {
            latestSpeedKmh = Math.max(0d, frame.speedKmh);
            cursorStyler.update(frame.latitude, frame.longitude, frame.bearingDegrees);
            applyMaximumFps();
            float baseZoom = profile.fixedZoomEnabled
                    ? (float) profile.fixedZoomLevel
                    : frame.routeActive
                    ? frame.speedKmh >= 90d ? 14.5f : frame.speedKmh >= 50d ? 15.2f : 16f
                    : 15.5f;
            // A missing course is not a northbound fix. Keep the independent map's view
            // orientation without feeding a camera angle back into Guidance or the cursor.
            float azimuth = (float) frame.bearingDegrees;
            if (!finite(azimuth)) {
                AppliedCamera current = lastAppliedCamera != null ? lastAppliedCamera
                        : map == null ? null : readAppliedCamera(map);
                if (current != null) azimuth = current.azimuth;
                else if ("NORTH_UP".equals(profile.cameraMode)) azimuth = 0f;
            }
            navigationCamera = new NavigatorStatePublisher.CameraState(
                    frame.latitude, frame.longitude, baseZoom, azimuth, profile.tiltDegrees);
            // This MapWindow has one camera owner. Exact tilt/zoom/focus settings therefore work
            // independently without alternating against GuidanceCamera every second.
            applyCamera(false);
            relayoutOverlays(false);
            updateRouteProgress(frame);
        } catch (Exception invalid) {
            Log.w(TAG, "Guidance frame could not be applied to " + displayName, invalid);
        }
    }

    /** Live HUD Speed cameras forwarded by the authenticated Natro bridge. */
    void updateExternalCameras(String raw) {
        cameraDirectionMapLayer.updateExternal(raw);
        relayoutOverlays(false);
        applySublayerOrder();
    }

    private static boolean finite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    void updateRoute(long routeEpoch, Object drivingRoute) {
        RoutePolylineStyler.JamStyle jamStyle =
                RoutePolylineStyler.readJamStyle(drivingRoute);
        updateRoute(routeEpoch, drivingRoute, jamStyle.fingerprint, jamStyle);
    }

    /** Reuses the same congestion scan for the HUD and instrument-cluster map. */
    void updateRoute(long routeEpoch, Object drivingRoute, long jamFingerprint) {
        RoutePolylineStyler.JamStyle jamStyle =
                RoutePolylineStyler.readJamStyle(drivingRoute);
        updateRoute(routeEpoch, drivingRoute, jamFingerprint, jamStyle);
    }

    /** Receives the publisher-owned jam palette so two maps never scan it separately. */
    void updateRoute(long routeEpoch, Object drivingRoute, long jamFingerprint,
                     RoutePolylineStyler.JamStyle jamStyle) {
        updateRoute(routeEpoch, drivingRoute, jamFingerprint, jamStyle,
                Collections.emptyList(), Collections.emptyList(), 0L);
    }

    /** Receives retained in-process alternatives and exact active-route road-event membership. */
    void updateRoute(long routeEpoch, Object drivingRoute, long jamFingerprint,
                     RoutePolylineStyler.JamStyle jamStyle, List<?> alternatives,
                     List<?> routeEvents, long routeEventsFingerprint) {
        if (routeEpoch < activeRouteEpoch) return;
        overlayPlacement.updateRoute(routeEpoch, drivingRoute);
        routeTrafficLightMapLayer.updateRoute(routeEpoch, drivingRoute);
        speedBumpMapLayer.updateRoute(routeEpoch, drivingRoute);
        alternativeRouteMapLayer.update(routeEpoch, drivingRoute, alternatives);
        roadEventRouteSynchronizer.update(
                routeEpoch, routeEventsFingerprint, routeEvents);
        // MapKit may hand out a new Java wrapper for the same DrivingRoute on every Guidance
        // callback. Object identity is therefore not a route identity; routeEpoch is.
        boolean changed = routeEpoch != activeRouteEpoch
                || (drivingRoute == null) != (activeRoute == null);
        boolean jamsChanged = jamFingerprint != activeJamFingerprint;
        if (!changed && !jamsChanged) {
            // Keep the newest Java wrapper for RoutePosition without repeating reflected layer
            // calls for every Guidance/Windshield callback.
            activeRoute = drivingRoute;
            return;
        }
        if (changed) {
            // Never trim or place a new route using the previous epoch's progress/overlays.
            latestNavigationFrame = null;
            trafficLightMapLayer.clearData();
            cameraDirectionMapLayer.clearData();
            laneGuidanceMapLayer.clearData();
            routeTurnMapLayer.clearData();
            renderedRouteSegmentIndex = 0;
            renderedRouteSegmentPosition = Double.NaN;
            renderedRouteSegmentCount = 0;
        }
        activeRouteEpoch = routeEpoch;
        activeRoute = drivingRoute;
        activeJamFingerprint = jamFingerprint;
        activeJamStyle = jamStyle == null ? RoutePolylineStyler.JamStyle.EMPTY : jamStyle;
        applyTrafficPresentation();
        if (changed) rebuildRoute();
        else if (jamsChanged) restyleRoute();
    }

    /**
     * In route-only mode the background layer is useful before guidance starts, then disappears
     * as soon as an active route can carry its own congestion palette.
     */
    private boolean shouldShowBackgroundTraffic() {
        boolean routeOnlyMode = profile.showRoute && profile.showRouteTraffic
                && !profile.showTraffic;
        return profile.showTraffic || (routeOnlyMode && activeRoute == null);
    }

    private void applyTrafficPresentation() {
        Object currentTraffic = trafficLayer;
        if (currentTraffic == null) return;
        try {
            boolean visible = shouldShowBackgroundTraffic();
            Object styled = invoke(currentTraffic, "setTrafficStyle",
                    new Class<?>[]{int.class, String.class}, TRAFFIC_STYLE_ID,
                    visible ? BACKGROUND_TRAFFIC_STYLE : "");
            if (styled instanceof Boolean && !((Boolean) styled)) {
                Log.w(TAG, "HUD background traffic style was rejected by MapKit");
            }
            invoke(currentTraffic, "setTrafficVisible", new Class<?>[]{boolean.class},
                    visible);
        } catch (Throwable failure) {
            Log.w(TAG, "HUD background traffic presentation could not be updated", failure);
        }
    }

    private void startRenderer() {
        if (surface == null || !surface.isValid() || mapWindow != null || !profile.enabled) return;
        long startupStarted = android.os.SystemClock.elapsedRealtime();
        String startupStage = "create_window";
        traceStartup(startupStage, startupStarted);
        try {
            Class<?> factoryClass = Class.forName("com.yandex.mapkit.MapKitFactory");
            Object mapKit = factoryClass.getMethod("getInstance").invoke(null);
            Class<?> mapKitClass = Class.forName("com.yandex.mapkit.MapKit");
            Object nextOffscreen = mapKitClass.getMethod(
                    "createOffscreenMapWindow", int.class, int.class)
                    .invoke(mapKit, width, height);
            offscreenMapWindow = nextOffscreen;
            Object nextMapWindow = invoke(nextOffscreen, "getMapWindow", new Class<?>[0]);
            mapWindow = nextMapWindow;
            map = invoke(nextMapWindow, "getMap", new Class<?>[0]);
            bindPlacementCameraListener();
            // Set the initial clear appearance before optional layers start producing content.
            // applyProfile below reasserts it, but must not be the first background request.
            applyMapBackground(map, currentNightMode(), profile.roadsOnly);
            startupStage = "configure_layers";
            traceStartup(startupStage, startupStarted);
            reportMapReady("loading");
            overlayPlacement.attach(nextMapWindow, width, height);
            if (protectedAreasGeneration == generation && protectedAreasWidth == width && protectedAreasHeight == height) {
                overlayPlacement.setProtectedAreas(protectedViewport, protectedRects);
            }
            overlayPlacement.updateRoute(activeRouteEpoch, activeRoute);
            syncOverlayNavigationState();
            trafficLightMapLayer.attach(map);
            routeTrafficLightMapLayer.attach(map);
            cameraDirectionMapLayer.attach(map);
            speedBumpMapLayer.attach(map);
            laneGuidanceMapLayer.attach(map);
            alternativeRouteMapLayer.attach(map);
            cursorStyler.attach(map);

            // Optional traffic enriches the map but is not allowed to take down the renderer.
            Class<?> mapWindowClass = Class.forName("com.yandex.mapkit.map.MapWindow");
            trafficLayer = createOptionalLayer(
                    mapKit, mapKitClass, mapWindowClass, nextMapWindow,
                    "createTrafficLayer");

            createRoadEventsLayer(mapKit, mapKitClass, mapWindowClass, nextMapWindow);
            startupStage = "apply_profile";
            traceStartup(startupStage, startupStarted);
            applyProfile();
            mapConfigured = true;

            // addSurface can immediately publish a buffer. Configure the map while it has no
            // consumer, otherwise its default light background can reach the first TextureView
            // update before the requested night/roads-only appearance. Do not wait for tiles,
            // a readiness ACK or pixel readback: cached/partial maps must still appear (NAV-019).
            Class<?> runtimeSurfaceClass = Class.forName("com.yandex.runtime.view.Surface");
            Class<?> surfaceFactoryClass = Class.forName(
                    "com.yandex.runtime.view.SurfaceFactory");
            Object nextRuntimeSurface = surfaceFactoryClass.getMethod(
                    "from", Surface.class).invoke(null, surface);
            runtimeSurface = nextRuntimeSurface;
            startupStage = "add_surface";
            traceStartup(startupStage, startupStarted);
            invoke(nextMapWindow, "addSurface",
                    new Class<?>[]{runtimeSurfaceClass}, nextRuntimeSurface);
            runtimeSurfaceAttached = true;
            traceStartup("surface_attached", startupStarted);
            reportMapReady("surface_attached");
            observeMapLoading();
            acknowledgeMapContent();
            Log.i(TAG, "Independent " + displayName
                    + " OffscreenMapWindow attached, generation=" + generation
                    + ", size=" + width + "x" + height);
            NavigationBridgeClient.reportDiagnostic(
                    "independent " + displayName + " map attached; generation=" + generation
                            + ", size=" + width + "x" + height);
        } catch (Throwable failure) {
            long failedGeneration = generation;
            String detail = shortMessage(failure);
            NavigationBridgeClient.reportDiagnostic("map-startup profile=" + profileSection
                    + ", generation=" + failedGeneration + ", stage=failed, during=" + startupStage
                    + ", elapsed_ms=" + (android.os.SystemClock.elapsedRealtime() - startupStarted)
                    + ", reason=" + detail);
            Log.e(TAG, "Could not attach independent " + displayName + " MapWindow", failure);
            stopRenderer(false);
            reporter.onSurfaceLost(failedGeneration, detail);
        }
    }

    private void traceStartup(String stage, long started) {
        long now = android.os.SystemClock.elapsedRealtime();
        NavigationBridgeClient.reportDiagnostic("map-startup profile=" + profileSection
                + ", generation=" + generation + ", stage=" + stage
                + ", elapsed_ms=" + (now - started) + ", mono_ms=" + now
                + ", size=" + width + "x" + height + ", roads_only=" + profile.roadsOnly
                + ", night_requested=" + profile.nightMode + ", auto_night=" + profile.automaticDayNight
                + ", night_effective=" + currentNightMode()
                + ", configured=" + mapConfigured + ", surface_attached=" + runtimeSurfaceAttached);
    }

    /** Tile-completion telemetry must never be a prerequisite for attaching or showing a map. */
    private void observeMapLoading() {
        try {
            final Object loadingMap = map;
            final long loadingGeneration = generation;
            Class<?> loadedClass = Class.forName("com.yandex.mapkit.map.MapLoadedListener");
            mapLoadedListener = java.lang.reflect.Proxy.newProxyInstance(
                    loadedClass.getClassLoader(), new Class<?>[]{loadedClass},
                    (proxy, method, args) -> {
                        if (method.getDeclaringClass() == Object.class) {
                            if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
                            if ("equals".equals(method.getName())) return proxy == args[0];
                            return "NatroMapLoadedListener";
                        }
                        if ("onMapLoaded".equals(method.getName()) && map == loadingMap
                                && generation == loadingGeneration && args != null && args.length > 0) {
                            try {
                                Number count = (Number) invoke(args[0], "getRenderObjectCount", new Class<?>[0]);
                                // A zero counter is inconclusive, not evidence that a previously loaded map vanished.
                                mapContentLoaded |= count.intValue() > 0;
                                if (!mapContentLoaded) reportMapReady("loaded_content_unknown");
                                NavigationBridgeClient.reportDiagnostic(displayName
                                        + " MapLoadedListener; generation=" + loadingGeneration
                                        + ", renderObjects=" + count.intValue()
                                        + ", configured=" + mapConfigured
                                        + ", surfaceAttached=" + runtimeSurfaceAttached
                                        + ", load_callback_received=true, positive_content_evidence=" + mapContentLoaded
                                        + ", zero_count_is_not_empty_map=true, physical_display=unknown");
                                acknowledgeMapContent();
                            } catch (Throwable failure) {
                                if (!mapReadyReported) reportMapReady("load_stats_unavailable");
                                Log.w(TAG, "Optional map load statistics unavailable: "
                                        + shortMessage(failure));
                            }
                        }
                        return null;
                    });
            MapLoadedListenerBinding.set(map, mapLoadedListener);
        } catch (Throwable failure) {
            mapLoadedListener = null;
            reportMapReady("load_observer_unavailable");
            Log.w(TAG, "Optional map loading listener unavailable: " + shortMessage(failure));
            NavigationBridgeClient.reportDiagnostic(displayName
                    + " map loading listener unavailable; renderer remains attached");
        }
    }

    private void acknowledgeMapContent() {
        if (!mapReadyReported && mapConfigured && mapContentLoaded && runtimeSurfaceAttached) {
            mapReadyReported = true;
            NavigationBridgeClient.reportDiagnostic(displayName
                    + " MapKit positive readiness ACK sent; generation=" + generation
                    + ", basis=load_callback_and_render_objects, physical_display=unknown");
            reportMapReady("ready");
        }
    }

    private void applyProfile() {
        Object currentWindow = mapWindow;
        Object currentMap = map;
        if (currentWindow == null || currentMap == null) return;
        boolean night = currentNightMode();
        applyMapBackground(currentMap, night, profile.roadsOnly);
        boolean roadEventScaleChanged = scaledRoadEventStyleProvider != null
                && scaledRoadEventStyleProvider.setScales(
                profile.roadEventScalePercent, profile.cameraScalePercent);
        trafficLightMapLayer.apply(profile.showTrafficLights, night,
                profile.trafficLightScalePercent, profile.trafficLightCardColor,
                profile.effectiveTrafficLightPriority());
        routeTrafficLightMapLayer.apply(profile.showRouteTrafficLights, night,
                profile.routeTrafficLightScalePercent,
                profile.effectiveRouteTrafficLightPriority());
        speedBumpMapLayer.apply(profile.showSpeedBumps,
                profile.speedBumpScalePercent,
                profile.effectiveSpeedBumpPriority());
        cameraDirectionMapLayer.setRoadEventModes(profile.roadEventModes);
        cameraDirectionMapLayer.apply(
                true,
                profile.showHudSpeedCameras,
                profile.cameraScalePercent,
                profile.cameraDirectionLengthPercent,
                profile.cameraDirectionWidthPercent,
                profile.cameraDirectionColor,
                profile.cameraDirectionOpacityPercent,
                profile.effectiveCameraPriority());
        laneGuidanceMapLayer.apply(profile.showLaneGuidance,
                profile.laneGuidanceScalePercent, night,
                profile.focusXPercent <= 55,
                profile.effectiveLanePriority(), profile);
        routeTurnMapLayer.apply(profile.showRouteTurns,
                profile.routeTurnLengthPercent,
                profile.routeTurnHeadSizePercent,
                profile.routeTurnFillColor,
                profile.routeTurnOutlineColor,
                profile.routeTurnOutlineWidth);
        alternativeRouteMapLayer.apply(profile, night);
        compositionDiagnostics.appliedScales(profile.laneGuidanceScalePercent,
                profile.trafficLightScalePercent, profile.routeTrafficLightScalePercent);
        try {
            applyMaximumFps();
            invoke(currentWindow, "setScaleFactor", new Class<?>[]{float.class},
                    profile.mapScalePercent / 100f);
            Class<?> pointClass = Class.forName("com.yandex.mapkit.ScreenPoint");
            Object focus = pointClass.getConstructor(float.class, float.class).newInstance(
                    width * profile.focusXPercent / 100f,
                    height * profile.focusYPercent / 100f);
            invoke(currentWindow, "setFocusPoint", new Class<?>[]{pointClass}, focus);
            applyTrafficPresentation();
            cursorStyler.apply(profile.showCursor, profile.cursorScalePercent,
                    profile.cursorColor, profile.cursorOutlineColor,
                    profile.effectiveCursorPriority());
            syncOverlayNavigationState();
            invoke(currentMap, "setModelsEnabled", new Class<?>[]{boolean.class},
                    profile.showModels && !profile.roadsOnly);
            invoke(currentMap, "setAwesomeModelsEnabled", new Class<?>[]{boolean.class},
                    profile.showModels && !profile.roadsOnly);
            invoke(currentMap, "setPoiLimit", new Class<?>[]{Integer.class},
                    profile.roadsOnly || !profile.showPois ? Integer.valueOf(0) : null);
            invoke(currentMap, "setRotateGesturesEnabled", new Class<?>[]{boolean.class}, false);
            invoke(currentMap, "setScrollGesturesEnabled", new Class<?>[]{boolean.class}, false);
            invoke(currentMap, "setTiltGesturesEnabled", new Class<?>[]{boolean.class}, false);

            String style = night ? profile.nightStyleJson : profile.dayStyleJson;
            applyStyleSlot(currentMap, CUSTOM_STYLE_ID, style);
            applyStyleSlot(currentMap, VISIBILITY_STYLE_ID,
                    profile.visibilityStyleJson());
            applyCamera(false);
            relayoutOverlays(true);
            applySublayerOrder();
            if (roadEventScaleChanged) resetRoadEventVisibilityForStyleRefresh();
            applyRoadEventVisibility();
            destinationIconStyle = null;
            destinationImageProvider = null;
            destinationIconBitmap = null;
            rebuildRoute();
        } catch (Throwable failure) {
            Log.w(TAG, "Some HUD MapProfile fields could not be applied", failure);
        }
    }

    /** Basic appearance must not depend on an optional layer or FPS API succeeding first. */
    private boolean currentNightMode() {
        // Both independent displays stay dark, including before configuration arrives.
        // MainMapController owns the main Navigator map and keeps its separate theme policy.
        return true;
    }

    private void applyMapBackground(Object currentMap, boolean night, boolean transparent) {
        try {
            invoke(currentMap, "setNightModeEnabled", new Class<?>[]{boolean.class}, night);
        } catch (Throwable failure) {
            Log.w(TAG, "Map night mode could not be applied", failure);
            NavigationBridgeClient.reportDiagnostic("map-startup profile=" + profileSection
                    + ", generation=" + generation + ", stage=night_mode_failed, reason=" + shortMessage(failure));
        }
        try {
            invoke(currentMap, "setTransparentBackgroundEnabled",
                    new Class<?>[]{boolean.class}, transparent);
        } catch (Throwable failure) {
            Log.w(TAG, "Map transparency could not be applied", failure);
            NavigationBridgeClient.reportDiagnostic("map-startup profile=" + profileSection
                    + ", generation=" + generation + ", stage=transparency_failed, reason=" + shortMessage(failure));
        }
    }

    /**
     * Preserve native resolution and spend frame budget only when it is visible: the cluster map
     * uses its configured ceiling while the car moves and idles at 15 FPS while stationary.
     * MapKit still receives every route/location update; only identical visual frames are skipped.
     */
    private void applyMaximumFps() throws Exception {
        Object currentWindow = mapWindow;
        if (currentWindow == null) return;
        int target = profile.maximumFps;
        if (adaptiveFrameRate && Double.isFinite(latestSpeedKmh) && latestSpeedKmh < 1d) {
            target = Math.min(target, 15);
        }
        target = Math.max(1, target);
        if (target == appliedMaximumFps) return;
        invoke(currentWindow, "setMaxFps", new Class<?>[]{int.class}, target);
        appliedMaximumFps = target;
    }

    /** Follows Guidance location only; all HUD camera parameters remain independently editable. */
    private void applyCamera(boolean animate) {
        Object currentMap = map;
        boolean free = "FREE".equals(profile.cameraMode);
        NavigatorStatePublisher.CameraState liveSource = navigationCamera != null
                ? navigationCamera : initialCamera;
        if (currentMap == null || liveSource == null || !liveSource.isValid()) return;
        if (!free) freeCameraSource = null;
        if (free && freeCameraSource == null) freeCameraSource = liveSource;
        // FREE freezes the camera's geographical anchor, not the user's camera settings. The old
        // early return also froze tilt/zoom after the first frame, which made their sliders appear
        // broken until the renderer was recreated.
        NavigatorStatePublisher.CameraState source = free ? freeCameraSource : liveSource;
        try {
            double requestedZoom = profile.fixedZoomEnabled
                    ? profile.fixedZoomLevel : source.zoom + profile.zoomDelta;
            float zoom = (float) Math.max(0d, Math.min(23d, requestedZoom));
            float azimuth = "NORTH_UP".equals(profile.cameraMode) ? 0f : source.azimuth;
            float tilt = profile.tiltDegrees;
            AppliedCamera next = new AppliedCamera(
                    source.latitude, source.longitude, zoom, azimuth, tilt);
            if (next.nearlyEquals(lastAppliedCamera)) {
                AppliedCamera actual = readAppliedCamera(currentMap);
                // GuidanceCamera and OEM lifecycle can replace a camera position after our move.
                // Trust a cached request only while MapKit still reports the same output values.
                if (next.nearlyEquals(actual)) return;
            }
            // Stationary and free cameras often repeat. Allocate MapKit objects only for a move.
            Class<?> pointClass = Class.forName("com.yandex.mapkit.geometry.Point");
            Object target = pointClass.getConstructor(double.class, double.class)
                    .newInstance(source.latitude, source.longitude);
            Class<?> cameraClass = Class.forName("com.yandex.mapkit.map.CameraPosition");
            Object camera = cameraClass.getConstructor(
                    pointClass, float.class, float.class, float.class)
                    .newInstance(target, zoom, azimuth, tilt);
            if (animate && lastAppliedCamera != null) {
                Class<?> animationTypeClass = Class.forName(
                        "com.yandex.mapkit.Animation$Type");
                Object smooth = animationTypeClass.getField("SMOOTH").get(null);
                Class<?> animationClass = Class.forName("com.yandex.mapkit.Animation");
                Object animation = animationClass.getConstructor(
                        animationTypeClass, float.class).newInstance(smooth, 0.65f);
                invoke(currentMap, "move",
                        new Class<?>[]{cameraClass, animationClass}, camera, animation);
            } else {
                invoke(currentMap, "move", new Class<?>[]{cameraClass}, camera);
            }
            AppliedCamera actual = readAppliedCamera(currentMap);
            lastAppliedCamera = actual == null ? next : actual;
            requestOverlayLayout();
        } catch (Throwable failure) {
            Log.w(TAG, "HUD camera synchronization failed", failure);
        }
    }

    /** Reads MapKit's effective position so a silent clamp or later native override is corrected. */
    private static AppliedCamera readAppliedCamera(Object currentMap) {
        try {
            Object camera = invoke(currentMap, "getCameraPosition", new Class<?>[0]);
            Object target = invoke(camera, "getTarget", new Class<?>[0]);
            return new AppliedCamera(
                    ((Number) invoke(target, "getLatitude", new Class<?>[0])).doubleValue(),
                    ((Number) invoke(target, "getLongitude", new Class<?>[0])).doubleValue(),
                    ((Number) invoke(camera, "getZoom", new Class<?>[0])).floatValue(),
                    ((Number) invoke(camera, "getAzimuth", new Class<?>[0])).floatValue(),
                    ((Number) invoke(camera, "getTilt", new Class<?>[0])).floatValue());
        } catch (Throwable unavailable) {
            return null;
        }
    }

    /**
     * Creates the stock Yandex event layer for ALWAYS events. The target 30.3.0 provider is
     * intentionally resolved by its verified runtime name so its icons and significance scaling
     * are identical to the main Navigator map. Camera direction is not part of StyleProvider in
     * 30.3.0; CameraDirectionMapLayer receives it separately from Windshield.
     */
    private void createRoadEventsLayer(Object mapKit, Class<?> mapKitClass,
                                       Class<?> mapWindowClass, Object currentMapWindow) {
        if (roadEventsLayer != null) return;
        try {
            Object stockProvider = Class.forName("r74.c").getConstructor(Context.class)
                    .newInstance(context);
            Class<?> styleProviderClass = Class.forName(
                    "com.yandex.mapkit.road_events_layer.StyleProvider");
            ScaledRoadEventStyleProvider scaledProvider =
                    new ScaledRoadEventStyleProvider(stockProvider, styleProviderClass);
            scaledProvider.setScales(profile.roadEventScalePercent,
                    profile.cameraScalePercent);
            Object provider = scaledProvider.proxy();
            Class<?> managerClass = Class.forName(
                    "com.yandex.mapkit.road_events.RoadEventsManager");
            Object manager = mapKitClass.getMethod("createRoadEventsManager").invoke(mapKit);
            Object layer = mapKitClass.getMethod("createRoadEventsLayer", mapWindowClass,
                            styleProviderClass, managerClass)
                    .invoke(mapKit, currentMapWindow, provider, manager);
            roadEventStyleProvider = provider;
            scaledRoadEventStyleProvider = scaledProvider;
            roadEventsManager = manager;
            roadEventsLayer = layer;
            routeRoadEventMapLayer.attach(map, stockProvider);
            roadEventRouteSynchronizer.attach(routeRoadEventMapLayer);
            applyRoadEventVisibility();
            cameraDirectionMapLayer.setStockCameraProvider(stockProvider);
            Log.i(TAG, "Standalone Yandex road-events layer attached to " + displayName);
            NavigationBridgeClient.reportDiagnostic(
                    "safe standalone road-events layer attached to independent "
                            + displayName + " MapWindow");
            NavigationBridgeClient.reportDiagnostic(
                    "Automotive NavigationLayer is deliberately forbidden on independent "
                            + displayName + " MapWindow");
        } catch (Throwable failure) {
            roadEventStyleProvider = null;
            scaledRoadEventStyleProvider = null;
            roadEventsManager = null;
            roadEventsLayer = null;
            roadEventRouteSynchronizer.detach();
            routeRoadEventMapLayer.detach();
            cameraDirectionMapLayer.setStockCameraProvider(null);
            Log.w(TAG, "HUD road-events layer unavailable: " + shortMessage(failure));
            NavigationBridgeClient.reportDiagnostic(
                    "HUD road-events layer unavailable: " + shortMessage(failure));
        }
    }

    private void applyRoadEventVisibility() {
        routeRoadEventMapLayer.configure(profile.roadEventModes, routeGuidanceActive,
                currentNightMode(),
                routeGuidanceActive && cameraDirectionMapLayer.hasRouteInventory(),
                profile.roadEventScalePercent, profile.cameraScalePercent,
                profile.effectiveRoadEventPriority());
        Object everywhere = roadEventsLayer;
        if (everywhere == null) return;
        boolean visibilityChanged = scaledRoadEventStyleProvider != null
                && scaledRoadEventStyleProvider.setVisibility(profile.roadEventModes, routeGuidanceActive);
        boolean inventoryChanged = scaledRoadEventStyleProvider != null
                && scaledRoadEventStyleProvider.setUnifiedRouteCameras(
                        routeGuidanceActive && cameraDirectionMapLayer.hasRouteInventory());
        if (visibilityChanged || inventoryChanged) {
            // MapKit caches accepted styles. Changing a mode must also re-evaluate existing pins.
            resetRoadEventVisibilityForStyleRefresh();
        }
        try {
            Class<?> eventTagClass = Class.forName("com.yandex.mapkit.road_events.EventTag");
            for (String tagName : NavigationMapProfile.ROAD_EVENT_TAGS) {
                @SuppressWarnings({"rawtypes", "unchecked"})
                Object tag = Enum.valueOf((Class) eventTagClass, tagName);
                String mode = profile.roadEventMode(tagName);
                // Automotive NavigationLayer is deliberately forbidden on an independent
                // OffscreenMapWindow: MapKit 30.3.0 terminates the process asynchronously with
                // either camera configuration. The stable RoadEventsLayer remains source-native.
                // This is only a coarse tag gate. ScaledRoadEventStyleProvider also checks the
                // event's native on-route flag, so a nearby road is not accepted by routeActive.
                boolean visible = ("ALWAYS".equals(mode)
                        || (routeGuidanceActive && "ROUTE_ONLY".equals(mode)));
                invoke(everywhere, "setRoadEventVisible",
                        new Class<?>[]{eventTagClass, boolean.class}, tag, visible);
            }
        } catch (Throwable failure) {
            Log.w(TAG, "HUD road-event visibility could not be applied", failure);
        }
    }

    /** A visibility round-trip makes MapKit request stock styles again after a live scale edit. */
    private void resetRoadEventVisibilityForStyleRefresh() {
        Object everywhere = roadEventsLayer;
        if (everywhere == null) return;
        try {
            Class<?> eventTagClass = Class.forName("com.yandex.mapkit.road_events.EventTag");
            for (String tagName : NavigationMapProfile.ROAD_EVENT_TAGS) {
                @SuppressWarnings({"rawtypes", "unchecked"})
                Object tag = Enum.valueOf((Class) eventTagClass, tagName);
                invoke(everywhere, "setRoadEventVisible",
                        new Class<?>[]{eventTagClass, boolean.class}, tag, false);
            }
        } catch (Throwable failure) {
            Log.w(TAG, "Road-event scale refresh failed", failure);
        }
    }

    /**
     * Inserts custom layers into Navigator-compatible feature slots without moving Yandex-owned
     * substrate or label layers. Rechecking once per second also covers late MapKit sublayers.
     */
    private void applySublayerOrder() {
        Object currentMap = map;
        if (currentMap == null) return;
        try {
            Object manager = invoke(currentMap, "getSublayerManager", new Class<?>[0]);
            int count = ((Number) invoke(manager, "size", new Class<?>[0])).intValue();
            long fingerprint = count;
            fingerprint = fingerprint * 131L
                    + (profile.manualLayerPrioritiesEnabled ? 1L : 0L);
            fingerprint = fingerprint * 131L + profile.effectiveCameraPriority();
            fingerprint = fingerprint * 131L + profile.effectiveRoadEventPriority();
            fingerprint = fingerprint * 131L + profile.effectiveAlternativeRoutePriority();
            fingerprint = fingerprint * 131L + profile.effectiveRoutePriority();
            fingerprint = fingerprint * 131L + profile.effectiveAlternativeCalloutPriority();
            fingerprint = fingerprint * 131L + profile.effectiveDestinationPriority();
            fingerprint = fingerprint * 131L + profile.effectiveSpeedBumpPriority();
            fingerprint = fingerprint * 131L + profile.effectiveTrafficLightPriority();
            fingerprint = fingerprint * 131L + profile.effectiveRouteTrafficLightPriority();
            fingerprint = fingerprint * 131L + profile.effectiveLanePriority();
            fingerprint = fingerprint * 131L + profile.effectiveCursorPriority();
            long now = android.os.SystemClock.elapsedRealtime();
            if (fingerprint == appliedLayerOrderFingerprint
                    && now - lastLayerOrderApplyElapsedMs < 1_000L) return;
            MapSublayerOrder.apply(currentMap, profile);
            appliedLayerOrderFingerprint = fingerprint;
            lastLayerOrderApplyElapsedMs = now;
        } catch (Throwable failure) {
            Log.w(TAG, "HUD sublayer order could not be applied", failure);
        }
    }

    /** Renders the exact active DrivingRoute geometry into this independent MapWindow. */
    private void rebuildRoute() {
        Object currentMap = map;
        if (currentMap == null) return;
        try {
            routeTurnMapLayer.attachRoute(null, null);
            Object collection = routeCollection;
            if (collection == null) {
                collection = MapObjectLayerFactory.create(currentMap,
                        MapSublayerOrder.ROUTE,
                        // MINOR keeps the route from displacing stock substrate labels. MapKit
                        // therefore owns the street-name font, outline, curvature and collision
                        // behaviour instead of Natro painting text placemarks over the map.
                        MapObjectLayerFactory.MINOR,
                        NavigationMapProfile.layerZ(profile.effectiveRoutePriority()));
                routeCollection = collection;
            } else {
                MapObjectLayerFactory.setZIndex(collection,
                        NavigationMapProfile.layerZ(profile.effectiveRoutePriority()));
            }
            invoke(collection, "clear", new Class<?>[0]);
            if (destinationCollection != null) {
                invoke(destinationCollection, "clear", new Class<?>[0]);
            }
            routePolyline = null;
            routeDestinationPlacemark = null;
            destinationPoint = null;
            destinationReady = false;
            destinationImageCallback = null;
            Object route = activeRoute;
            if (route == null || (!profile.showRoute && !profile.showDestination)) return;
            // Keep the route geometry immutable for its whole epoch. MapKit documents
            // PolylineMapObject.hide(Subpolyline) as the efficient way to hide travelled parts;
            // replacing geometry on every location frame resets native line state and visibly
            // flashes on both KX11 external surfaces.
            RouteSlice slice = fullRoute(route);
            if (slice == null) return;
            renderedRouteSegmentIndex = slice.firstSegmentIndex;
            renderedRouteSegmentPosition = slice.segmentPosition;
            renderedRouteSegmentCount = slice.segmentCount;
            if (profile.showRoute) {
                Class<?> polylineClass = Class.forName(
                        "com.yandex.mapkit.geometry.Polyline");
                Object line = invoke(collection, "addPolyline",
                        new Class<?>[]{polylineClass}, slice.geometry);
                routePolyline = line;
                RoutePolylineStyler.apply(line, activeJamStyle, profile,
                        slice.firstSegmentIndex, slice.segmentCount, routeColorScratch);
                routeTurnMapLayer.attachRoute(line, route);
                RouteProgress progress = currentRouteProgress(route);
                if (progress != null) applyRouteProgressMask(line, progress);
            }
            if (profile.showDestination && slice.destinationPoint != null) {
                Object destinations = destinationCollection;
                if (destinations == null) {
                    destinations = MapObjectLayerFactory.create(currentMap,
                            MapSublayerOrder.DESTINATION,
                            MapObjectLayerFactory.EQUAL,
                            NavigationMapProfile.layerZ(
                                    profile.effectiveDestinationPriority()));
                    destinationCollection = destinations;
                } else {
                    MapObjectLayerFactory.setZIndex(destinations,
                            NavigationMapProfile.layerZ(
                                    profile.effectiveDestinationPriority()));
                }
                addDestinationMarker(destinations, slice.destinationPoint);
            }
            applySublayerOrder();
        } catch (Throwable failure) {
            Log.w(TAG, "Active route could not be rendered in the HUD MapWindow", failure);
        }
    }

    /** One immutable icon and the route's already-read last point; no extra Guidance polling. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void addDestinationMarker(Object collection, Object point) throws Exception {
        Class<?> pointClass = Class.forName("com.yandex.mapkit.geometry.Point");
        Object placemark = invoke(collection, "addEmptyPlacemark",
                new Class<?>[]{pointClass}, point);
        MapObjectLayerFactory.hideUntilTextured(placemark);
        Class<?> styleClass = Class.forName("com.yandex.mapkit.map.IconStyle");
        Object style = destinationIconStyle;
        if (style == null) {
            Class<?> rotationClass = Class.forName("com.yandex.mapkit.map.RotationType");
            style = styleClass.getConstructor().newInstance();
            Object rotation = Enum.valueOf(
                    (Class<? extends Enum>) rotationClass, "NO_ROTATION");
            invoke(style, "setAnchor", new Class<?>[]{PointF.class},
                    new PointF(0.5f, 0.96f));
            invoke(style, "setRotationType", new Class<?>[]{rotationClass}, rotation);
            invoke(style, "setFlat", new Class<?>[]{Boolean.class}, Boolean.FALSE);
            invoke(style, "setVisible", new Class<?>[]{Boolean.class}, Boolean.TRUE);
            // createDestinationBitmap() already renders the vector path at its requested physical
            // size. Keep MapKit at 1:1 so a small endpoint never comes from bitmap downscaling.
            invoke(style, "setScale", new Class<?>[]{Float.class},
                    Float.valueOf(1f));
            invoke(style, "setZIndex", new Class<?>[]{Float.class},
                    Float.valueOf(NavigationMapProfile.layerZ(
                            profile.effectiveDestinationPriority())));
            destinationIconStyle = style;
        }
        Class<?> providerClass = Class.forName("com.yandex.runtime.image.ImageProvider");
        Object provider = destinationImageProvider;
        if (provider == null) {
            Bitmap bitmap = createDestinationBitmap();
            provider = providerClass.getMethod("fromBitmap", Bitmap.class)
                    .invoke(null, bitmap);
            destinationIconBitmap = bitmap;
            destinationImageProvider = provider;
        }
        routeDestinationPlacemark = placemark;
        destinationPoint = point;
        destinationReady = false;
        Object ownerMap = map;
        destinationImageCallback = PlacemarkImageBinding.load(placemark, provider, style, () ->
                placementHandler.post(() -> {
                    if (map != ownerMap || routeDestinationPlacemark != placemark) return;
                    destinationReady = true;
                    requestOverlayLayout();
                }));
    }

    /** Compact neutral endpoint pin, readable on both day and night map styles. */
    private Bitmap createDestinationBitmap() {
        float density = Math.max(1f, context.getResources().getDisplayMetrics().density);
        float requestedScale = profile.destinationScalePercent / 100f;
        int width = Math.max(8,
                Math.round(Math.max(40, Math.round(48f * density)) * requestedScale));
        int height = Math.max(10,
                Math.round(Math.max(50, Math.round(58f * density)) * requestedScale));
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float unit = width / 48f;
        float centerX = width / 2f;

        Path pin = new Path();
        pin.moveTo(centerX, height - 2f * unit);
        pin.cubicTo(centerX - 4f * unit, height - 12f * unit,
                centerX - 18f * unit, 31f * unit, centerX - 18f * unit, 20f * unit);
        pin.cubicTo(centerX - 18f * unit, 9f * unit,
                centerX - 10f * unit, 2f * unit, centerX, 2f * unit);
        pin.cubicTo(centerX + 10f * unit, 2f * unit,
                centerX + 18f * unit, 9f * unit, centerX + 18f * unit, 20f * unit);
        pin.cubicTo(centerX + 18f * unit, 31f * unit,
                centerX + 4f * unit, height - 12f * unit, centerX, height - 2f * unit);
        pin.close();

        Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadow.setStyle(Paint.Style.FILL);
        shadow.setColor(0x55313842);
        canvas.save();
        canvas.translate(0f, 2f * unit);
        canvas.drawPath(pin, shadow);
        canvas.restore();

        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setStyle(Paint.Style.FILL);
        body.setColor(0xFFE5E8EC);
        canvas.drawPath(pin, body);
        body.setStyle(Paint.Style.STROKE);
        body.setStrokeWidth(2f * unit);
        body.setColor(0xFF3B414B);
        canvas.drawPath(pin, body);

        Paint target = new Paint(Paint.ANTI_ALIAS_FLAG);
        target.setStyle(Paint.Style.FILL);
        target.setColor(0xFF555C67);
        canvas.drawCircle(centerX, 20f * unit, 7f * unit, target);
        target.setColor(0xFFF8F9FA);
        canvas.drawCircle(centerX, 20f * unit, 3f * unit, target);
        return bitmap;
    }

    /** Updates traffic colours in place so MapKit never presents a frame without the route. */
    private void restyleRoute() {
        Object line = routePolyline;
        Object route = activeRoute;
        if (!profile.showRoute || route == null) return;
        if (line == null) {
            rebuildRoute();
            return;
        }
        try {
            RoutePolylineStyler.apply(line, activeJamStyle, profile,
                    0, renderedRouteSegmentCount,
                    routeColorScratch);
        } catch (Throwable failure) {
            Log.w(TAG, "HUD route traffic palette could not be updated", failure);
        }
    }

    /**
     * Hides the travelled prefix without replacing polyline geometry. A backward GPS correction
     * simply replaces the hidden Subpolyline with a shorter one, immediately restoring the route
     * while preserving MapKit's frame, traffic palette and native manoeuvre arrows.
     */
    private void updateRouteProgress(NavigatorStatePublisher.NavigationFrame frame) {
        Object line = routePolyline;
        Object route = activeRoute;
        if (line == null || route == null || !profile.showRoute
                || !frame.routeProgressValid) return;
        try {
            RouteProgress progress = new RouteProgress(
                    frame.routeSegmentIndex, frame.routeSegmentPosition);
            if (!routeProgressChanged(progress)) return;
            applyRouteProgressMask(line, progress);
        } catch (Throwable failure) {
            Log.w(TAG, "HUD route progress could not be advanced", failure);
        }
    }

    /** One atomic hide call cancels the previous mask, including when progress moves backwards. */
    private void applyRouteProgressMask(Object line, RouteProgress rawProgress) throws Exception {
        int segmentCount = Math.max(0, renderedRouteSegmentCount);
        if (segmentCount <= 0) return;
        int segmentIndex = Math.max(0, Math.min(segmentCount - 1,
                rawProgress.segmentIndex));
        double segmentPosition = Math.max(0d, Math.min(1d,
                rawProgress.segmentPosition));
        if (segmentIndex == 0 && segmentPosition <= 0.000001d) {
            // The List overload explicitly cancels every previous hidden range. This is the
            // reversible zero-progress case and avoids constructing an invalid empty range.
            invoke(line, "hide", new Class<?>[]{List.class}, Collections.emptyList());
        } else {
            Class<?> positionClass = Class.forName(
                    "com.yandex.mapkit.geometry.PolylinePosition");
            Object begin = positionClass.getConstructor(int.class, double.class)
                    .newInstance(0, 0d);
            Object end = positionClass.getConstructor(int.class, double.class)
                    .newInstance(segmentIndex, segmentPosition);
            Class<?> subpolylineClass = Class.forName(
                    "com.yandex.mapkit.geometry.Subpolyline");
            Object travelled = subpolylineClass.getConstructor(positionClass, positionClass)
                    .newInstance(begin, end);
            invoke(line, "hide", new Class<?>[]{subpolylineClass}, travelled);
        }
        renderedRouteSegmentIndex = segmentIndex;
        renderedRouteSegmentPosition = segmentPosition;
    }

    private boolean routeProgressChanged(RouteProgress progress) {
        return progress.segmentIndex != renderedRouteSegmentIndex
                || Double.isNaN(renderedRouteSegmentPosition)
                || Math.abs(progress.segmentPosition - renderedRouteSegmentPosition) > 0.000001d;
    }

    private static RouteSlice fullRoute(Object route) throws Exception {
        Object fullGeometry = invoke(route, "getGeometry", new Class<?>[0]);
        if (fullGeometry == null) return null;
        List<?> points = list(invoke(fullGeometry, "getPoints", new Class<?>[0]));
        if (points.size() < 2) return null;
        return new RouteSlice(fullGeometry, 0, 0d,
                points.size() - 1, points.get(points.size() - 1));
    }

    /** RoutePosition-only read; deliberately does not touch or copy the full route geometry. */
    private static RouteProgress currentRouteProgress(Object route) throws Exception {
        int segmentIndex = 0;
        double segmentPosition = 0d;
        Object routePosition = invoke(route, "getRoutePosition", new Class<?>[0]);
        // The cursor-owned RoutePosition is reversible. DrivingRoute.getPosition() represents
        // completed guidance progress and is only a continuity fallback during native rerouting.
        Object polylinePosition = null;
        if (routePosition != null) {
            String routeId = String.valueOf(invoke(route, "getRouteId", new Class<?>[0]));
            polylinePosition = invoke(routePosition, "positionOnRoute",
                    new Class<?>[]{String.class}, routeId);
        }
        if (polylinePosition == null) {
            polylinePosition = invoke(route, "getPosition", new Class<?>[0]);
        }
        if (polylinePosition != null) {
            segmentIndex = ((Number) invoke(polylinePosition, "getSegmentIndex",
                    new Class<?>[0])).intValue();
            segmentPosition = ((Number) invoke(polylinePosition, "getSegmentPosition",
                    new Class<?>[0])).doubleValue();
        }
        segmentIndex = Math.max(0, segmentIndex);
        segmentPosition = Math.max(0d, Math.min(1d, segmentPosition));
        return new RouteProgress(segmentIndex, segmentPosition);
    }

    private static List<?> list(Object value) {
        return value instanceof List<?> ? (List<?>) value : new ArrayList<>();
    }

    private static final class RouteSlice {
        final Object geometry;
        final int firstSegmentIndex;
        final double segmentPosition;
        final int segmentCount;
        final Object destinationPoint;

        RouteSlice(Object geometry, int firstSegmentIndex, double segmentPosition,
                   int segmentCount, Object destinationPoint) {
            this.geometry = geometry;
            this.firstSegmentIndex = firstSegmentIndex;
            this.segmentPosition = segmentPosition;
            this.segmentCount = segmentCount;
            this.destinationPoint = destinationPoint;
        }
    }

    private static final class RouteProgress {
        final int segmentIndex;
        final double segmentPosition;
        RouteProgress(int segmentIndex, double segmentPosition) {
            this.segmentIndex = segmentIndex;
            this.segmentPosition = segmentPosition;
        }
    }

    private static Object createOptionalLayer(Object mapKit, Class<?> mapKitClass,
                                              Class<?> mapWindowClass, Object mapWindow,
                                              String methodName) {
        try {
            return mapKitClass.getMethod(methodName, mapWindowClass)
                    .invoke(mapKit, mapWindow);
        } catch (Throwable failure) {
            Log.w(TAG, "Optional HUD layer unavailable: " + methodName + ": "
                    + shortMessage(failure));
            return null;
        }
    }

    /** Empty string is MapKit's documented way to clear one previously applied style slot. */
    private static void applyStyleSlot(Object target, int id, String style) throws Exception {
        Class<?>[] signature = new Class<?>[]{int.class, String.class};
        invoke(target, "setMapStyle", signature, id, "");
        if (style != null && !style.isEmpty()) {
            invoke(target, "setMapStyle", signature, id, style);
        }
    }

    private void stopRenderer(boolean releaseSurface) {
        reportMapReady("stopped");
        mapConfigured = false;
        mapContentLoaded = false;
        mapReadyReported = false;
        if (map != null && mapLoadedListener != null) {
            try {
                MapLoadedListenerBinding.set(map, null);
            } catch (Throwable ignored) {}
        }
        mapLoadedListener = null;
        placementHandler.removeCallbacks(placementPass);
        placementPosted = false;
        placementDirty = false;
        if (releaseSurface) {
            protectedAreasRevision = Long.MIN_VALUE;
            protectedAreasGeneration = -1L;
            protectedViewport = null; protectedRects = null;
        }
        if (map != null && placementCameraListener != null) {
            try { invoke(map, "removeCameraListener", new Class<?>[]{java.lang.ref.WeakReference.class},
                    placementCameraListenerReference); }
            catch (Throwable ignored) {}
        }
        placementCameraListener = null;
        placementCameraListenerReference = null;
        Object currentMapWindow = mapWindow;
        Object currentRuntimeSurface = runtimeSurface;
        Surface currentSurface = surface;
        if (runtimeSurfaceAttached && currentMapWindow != null
                && currentRuntimeSurface != null) {
            try {
                Class<?> runtimeSurfaceClass = Class.forName(
                        "com.yandex.runtime.view.Surface");
                invoke(currentMapWindow, "removeSurface",
                        new Class<?>[]{runtimeSurfaceClass}, currentRuntimeSurface);
            } catch (Throwable ignored) {}
        }
        runtimeSurfaceAttached = false;
        compositionDiagnostics.resetTiming();
        runtimeSurface = null;
        offscreenMapWindow = null;
        mapWindow = null;
        appliedMaximumFps = -1;
        appliedLayerOrderFingerprint = Long.MIN_VALUE;
        lastLayerOrderApplyElapsedMs = 0L;
        roadEventRouteSynchronizer.detach();
        routeRoadEventMapLayer.detach();
        map = null;
        trafficLayer = null;
        roadEventsLayer = null;
        roadEventsManager = null;
        roadEventStyleProvider = null;
        scaledRoadEventStyleProvider = null;
        cursorStyler.detach();
        trafficLightMapLayer.detachMap();
        routeTrafficLightMapLayer.detachMap();
        cameraDirectionMapLayer.detachMap();
        speedBumpMapLayer.detachMap();
        laneGuidanceMapLayer.detachMap();
        alternativeRouteMapLayer.detachMap();
        overlayPlacement.detach();
        routeTurnMapLayer.detachMap();
        routeCollection = null;
        destinationCollection = null;
        routePolyline = null;
        routeDestinationPlacemark = null;
        destinationPoint = null;
        destinationReady = false;
        destinationImageCallback = null;
        routeColorScratch.clear();
        renderedRouteSegmentIndex = 0;
        renderedRouteSegmentPosition = Double.NaN;
        renderedRouteSegmentCount = 0;
        freeCameraSource = null;
        lastAppliedCamera = null;
        lastOverlayLayoutElapsedMs = 0L;
        if (releaseSurface && currentSurface != null) {
            try { currentSurface.release(); } catch (RuntimeException ignored) {}
            surface = null;
            width = 0;
            height = 0;
        }
        if (releaseSurface) generation = -1L;
    }

    /** Re-evaluates collisions after camera movement without redrawing unchanged textures. */
    private void relayoutOverlays(boolean force) {
        if (mapWindow == null) return;
        if (!force || placementRunning) { requestOverlayLayout(); return; }
        placementHandler.removeCallbacks(placementPass);
        placementPosted = false;
        placementDirty = false;
        long now = android.os.SystemClock.elapsedRealtime();
        lastOverlayLayoutElapsedMs = now;
        placementRunning = true;
        try {
        overlayPlacement.beginLayout();
        syncDisplayedTrafficLights();
        // Cameras are immovable point objects and reserve first. Movable lane/traffic balloons
        // choose a free side around them; a collision may never push a camera off the route.
        cameraDirectionMapLayer.relayout();
        reserveDestination();
        routeRoadEventMapLayer.relayout(overlayPlacement);
        speedBumpMapLayer.relayout();
        routeTrafficLightMapLayer.relayout();
        // A live sign remains a real obstacle while a new GPU image is pending.
        trafficLightMapLayer.reserveRetainedPlacements();
        laneGuidanceMapLayer.relayout();
        trafficLightMapLayer.relayout();
        syncDisplayedTrafficLights();
        routeTrafficLightMapLayer.relayout();
        // Alternatives are optional context and are placed last, preferably 100 m along their
        // own distinct branch. Bounded nearer anchors preserve the required objects above.
        alternativeRouteMapLayer.relayout();
        applySublayerOrder();
        observeFollowingTurn(android.os.SystemClock.elapsedRealtime());
        } finally {
            placementRunning = false;
            if (placementDirty) requestOverlayLayout();
        }
        // Sending diagnostics can synchronously disconnect the bridge. Finish the
        // entire placement pass before sending and do not mutate map state after it.
        if (runtimeSurfaceAttached) {
            try {
                long completedAt = android.os.SystemClock.elapsedRealtime();
                String report = compositionDiagnostics.layoutCompleted(
                        completedAt, profileSection, generation, now);
                if (report == null) {
                    String handoff = routeTrafficLightMapLayer.handoffDiagnostic(completedAt);
                    if (handoff != null) report = "light-handoff profile=" + profileSection
                            + ", generation=" + generation + ", " + handoff
                            + ", physical_display=unknown";
                }
                if (report != null) NavigationBridgeClient.reportDiagnostic(report);
            } catch (RuntimeException ignored) { /* optional timing evidence */ }
        }
    }

    // Only positions from a live route are evidence. The current and next turn
    // must agree with their own route epoch. No point or map object escapes the pass.
    private void observeFollowingTurn(long now) {
        NavigatorStatePublisher.NavigationFrame frame = latestNavigationFrame;
        PrimaryTurnSample current = frame == null ? null : frame.turnBalloon;
        if (frame == null || !frame.routeProgressValid || frame.routeTurns == null
                || !PrimaryTurnPlacemark.isCurrent(current, activeRouteEpoch,
                frame.routeActive, now, PrimaryTurnSample.FRESH_MS)
                || !(current.texture.provider instanceof FactoryTurnArtwork)
                || ((FactoryTurnArtwork) current.texture.provider).meters > 40d
                || now < frame.routeTurnsSampleElapsedMs
                || now - frame.routeTurnsSampleElapsedMs >= PrimaryTurnSample.FRESH_MS) {
            overlayPlacement.forgetFollowingRoom();
            return;
        }
        NavigatorStatePublisher.RouteTurnFrame next = null;
        double nearest = Double.POSITIVE_INFINITY;
        double here = current.turn.routeSegmentIndex + current.turn.routeSegmentPosition;
        for (int i = 0; i < frame.routeTurns.size(); i++) {
            NavigatorStatePublisher.RouteTurnFrame candidate = frame.routeTurns.get(i);
            if (candidate == null || !candidate.hasContent()) continue;
            double key = candidate.routeSegmentIndex + candidate.routeSegmentPosition;
            if (key <= here || key > nearest) continue;
            next = key == nearest ? null : candidate;
            nearest = key;
        }
        if (next == null) overlayPlacement.forgetFollowingRoom();
        else overlayPlacement.observeFollowingRoom(now, activeRouteEpoch, next.routeSegmentIndex,
                next.routeSegmentPosition, next.latitude, next.longitude, next.action);
    }

    private void expediteResumedFrame(NavigatorStatePublisher.NavigationFrame previous,
                                      NavigatorStatePublisher.NavigationFrame frame, long now) {
        // After a blocked UI thread, an overdue pass for the old position can
        // run just before a fresh frame and throttle its replacement by 200 ms.
        // Re-evaluate once on the next looper turn, with all reservations.
        if (previous == null || !frame.routeActive || !frame.routeProgressValid
                || mapWindow == null || placementRunning || now < frame.sampledAtElapsedMs
                || now - frame.sampledAtElapsedMs >= PrimaryTurnSample.FRESH_MS) return;
        // For consecutive maneuvers the complete first window can be
        // shorter than our 200 ms throttle. Start the verified image on the
        // first pass after the route advances, once per change of position.
        PrimaryTurnSample current = frame.turnBalloon;
        PrimaryTurnSample old = previous.turnBalloon;
        double meters = current != null && current.texture.provider instanceof FactoryTurnArtwork
                ? ((FactoryTurnArtwork) current.texture.provider).meters : -1d;
        boolean closeSuccessor = old != null && meters >= 10d && meters <= 40d
                && frame.sampledAtElapsedMs >= previous.sampledAtElapsedMs
                && current.turn.routeSegmentIndex + current.turn.routeSegmentPosition
                    > old.turn.routeSegmentIndex + old.turn.routeSegmentPosition
                && PrimaryTurnPlacemark.isCurrent(current, activeRouteEpoch,
                        frame.routeActive, now, PrimaryTurnSample.FRESH_MS);
        if (closeSuccessor || frame.sampledAtElapsedMs - previous.sampledAtElapsedMs >= PrimaryTurnSample.FRESH_MS
                || ((!previous.routeProgressValid || old == null) && current != null))
            requestImmediateLayout();
    }

    private void requestTurnLayout() {
        if (mapWindow == null || !laneGuidanceMapLayer.consumeFollowingReady()) {
            requestOverlayLayout();
            return;
        }
        // At 21 m the next normal pass may already be inside the 20 m cutoff.
        // Always recheck all higher-priority reservations and the live distance.
        requestImmediateLayout();
    }

    private void requestImmediateLayout() {
        placementHandler.removeCallbacks(placementPass);
        placementDirty = true;
        placementPosted = true;
        compositionDiagnostics.layoutScheduled(android.os.SystemClock.elapsedRealtime(), 0L);
        placementHandler.postDelayed(placementPass, 0L);
    }

    private void requestOverlayLayout() {
        placementDirty = true;
        if (mapWindow == null || placementPosted) return;
        long now = android.os.SystemClock.elapsedRealtime();
        long delay = Math.max(0L, 200L - Math.max(0L, now - lastOverlayLayoutElapsedMs));
        placementPosted = true;
        compositionDiagnostics.layoutScheduled(now, delay);
        placementHandler.postDelayed(placementPass, delay);
    }

    private void bindPlacementCameraListener() {
        try {
            Class<?> type = Class.forName("com.yandex.mapkit.map.CameraListener");
            Object ownerMap = map;
            placementCameraListener = java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(),
                    new Class<?>[]{type}, (proxy, method, args) -> {
                        if ("onCameraPositionChanged".equals(method.getName()) && map == ownerMap) {
                            if (runtimeSurfaceAttached)
                                compositionDiagnostics.cameraChanged(android.os.SystemClock.elapsedRealtime());
                            requestOverlayLayout();
                        }
                        if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
                        if ("equals".equals(method.getName())) return proxy == args[0];
                        return null;
                    });
            // Navigator 30.3 exposes WeakReference in the native Map ABI. Retain both the
            // proxy and the exact wrapper for the lifetime of this destination MapWindow.
            placementCameraListenerReference = new java.lang.ref.WeakReference<>(placementCameraListener);
            invoke(map, "addCameraListener", new Class<?>[]{java.lang.ref.WeakReference.class}, placementCameraListenerReference);
        } catch (Throwable unavailable) {
            placementCameraListener = null;
            placementCameraListenerReference = null;
        }
    }

    private void syncDisplayedTrafficLights() {
        routeTrafficLightMapLayer.setDisplayedLights(trafficLightMapLayer.displayedLightsRouteEpoch(),
                trafficLightMapLayer.displayedLightsSampleElapsedMs(), trafficLightMapLayer.getDisplayedLights());
    }

    private void reserveDestination() {
        if (!destinationReady || destinationPoint == null || destinationIconBitmap == null) return;
        try {
            double lat = ((Number) invoke(destinationPoint, "getLatitude", new Class<?>[0])).doubleValue();
            double lon = ((Number) invoke(destinationPoint, "getLongitude", new Class<?>[0])).doubleValue();
            // createDestinationBitmap draws within +/-18 units, plus a one-unit
            // stroke radius. The shadow moves vertically only. Keep one extra pixel
            // on both sides for antialiasing, full height and the normal pin margin.
            int width = destinationIconBitmap.getWidth();
            int paintedWidth = Math.min(width, (int) Math.ceil(width * 38d / 48d) + 2);
            overlayPlacement.reserveFixed("destination", "destination", lat, lon,
                    paintedWidth, destinationIconBitmap.getHeight(), .5f, .96f);
            invoke(routeDestinationPlacemark, "setVisible", new Class<?>[]{boolean.class}, true);
        } catch (Exception unavailable) { /* Native endpoint remains at its exact route point. */ }
    }

    /** Keeps cursor protection in the same physical pixel space as MapCursorStyler. */
    private void syncOverlayNavigationState() {
        NavigatorStatePublisher.NavigationFrame frame = latestNavigationFrame;
        if (frame == null) {
            overlayPlacement.updateNavigationState(false, false, 0, Double.NaN,
                    Double.NaN, Double.NaN, 0);
            return;
        }
        float density = Math.max(1f, context.getResources().getDisplayMetrics().density);
        int textureSize = Math.max(32, Math.round(48f * density));
        int displaySize = profile.showCursor
                ? Math.max(1, Math.round(textureSize * profile.cursorScalePercent / 100f)) : 0;
        overlayPlacement.updateNavigationState(frame.routeActive, frame.routeProgressValid,
                frame.routeSegmentIndex, frame.routeSegmentPosition,
                frame.latitude, frame.longitude, displaySize);
    }

    private static Object invoke(Object target, String name, Class<?>[] parameterTypes,
                                 Object... arguments) throws Exception {
        Method method = ReflectMethods.publicMethod(target.getClass(), name, parameterTypes);
        return method.invoke(target, arguments);
    }

    private static String shortMessage(Throwable failure) {
        Throwable value = failure;
        while (value.getCause() != null && value.getCause() != value) value = value.getCause();
        String detail = value.getMessage();
        String result = value.getClass().getSimpleName()
                + (detail == null || detail.isEmpty() ? "" : ": " + detail);
        return result.length() > 240 ? result.substring(0, 240) : result;
    }

    /** Output-space camera comparison: profile changes are included, duplicate snapshots are not. */
    private static final class AppliedCamera {
        final double latitude;
        final double longitude;
        final float zoom;
        final float azimuth;
        final float tilt;

        AppliedCamera(double latitude, double longitude, float zoom, float azimuth, float tilt) {
            this.latitude = latitude;
            this.longitude = longitude;
            this.zoom = zoom;
            this.azimuth = azimuth;
            this.tilt = tilt;
        }

        boolean nearlyEquals(AppliedCamera other) {
            return other != null
                    && Math.abs(latitude - other.latitude) < 0.0000001d
                    && Math.abs(longitude - other.longitude) < 0.0000001d
                    && Math.abs(zoom - other.zoom) < 0.01f
                    && angularDistance(azimuth, other.azimuth) < 0.25f
                    && Math.abs(tilt - other.tilt) < 0.25f;
        }

        private static float angularDistance(float first, float second) {
            float delta = Math.abs(first - second) % 360f;
            return Math.min(delta, 360f - delta);
        }
    }

}
