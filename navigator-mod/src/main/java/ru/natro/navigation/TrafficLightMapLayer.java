/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Stock Yandex signal-and-seconds balloons anchored to upcoming route traffic lights. */
final class TrafficLightMapLayer {
    private static final String TAG = "NatroTrafficLights";
    private static final long FRESH_MS = 3_000L;
    /** Capacity only; the renderer never truncates an already published Windshield snapshot. */
    private static final int EXPECTED_LIGHT_CAPACITY = 16;

    private final Context context;
    private final MapOverlayPlacementCoordinator placementCoordinator;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayList<Marker> markers = new ArrayList<>();
    private final ArrayList<NavigatorStatePublisher.TrafficLightFrame> visibleScratch =
            new ArrayList<>(EXPECTED_LIGHT_CAPACITY);
    private Object map;
    private Object collection;
    private boolean enabled;
    private boolean nightMode;
    private int scalePercent = 100;
    /** Empty preserves stock colours; configured ARGB recolours stock body/leg or the fallback. */
    private String cardColor = "";
    private float zIndex = NavigationMapProfile.layerZ(50);
    private boolean latestRouteActive;
    private List<NavigatorStatePublisher.TrafficLightFrame> latest =
            Collections.emptyList();
    private long latestSampleElapsedMs;
    private long latestVisualFingerprint = Long.MIN_VALUE;
    private long renderedStructureFingerprint = Long.MIN_VALUE;
    private long renderedVisualFingerprint = Long.MIN_VALUE;
    private boolean expiryPosted;
    private String stockFailure = "";
    private long routeEpoch = Long.MIN_VALUE;
    private Runnable placementInvalidationListener;
    private Runnable displayedLightsListener;
    private boolean displayedNotificationPosted;

    void setPlacementInvalidationListener(Runnable listener) {
        placementInvalidationListener = listener;
    }

    void setDisplayedLightsListener(Runnable listener) {
        displayedLightsListener = listener;
    }

    long displayedLightsRouteEpoch() { return routeEpoch; }

    long displayedLightsSampleElapsedMs() {
        long oldest = Long.MAX_VALUE;
        long now = SystemClock.elapsedRealtime();
        for (Marker marker : markers) {
            if (isDisplayedCurrent(marker, now)) oldest = Math.min(oldest, marker.displayedSampleElapsedMs);
        }
        return oldest == Long.MAX_VALUE ? 0L : oldest;
    }

    /** Only uploaded, committed, fresh replacements may suppress ordinary route pins. */
    List<NavigatorStatePublisher.TrafficLightFrame> getDisplayedLights() {
        ArrayList<NavigatorStatePublisher.TrafficLightFrame> result = new ArrayList<>();
        long now = SystemClock.elapsedRealtime();
        for (Marker marker : markers) {
            if (isDisplayedCurrent(marker, now)) result.add(marker.displayedLight);
        }
        return Collections.unmodifiableList(result);
    }

    private boolean isDisplayedCurrent(Marker marker, long now) {
        return map != null && enabled && latestRouteActive && marker.placemark != null
                && marker.displayedEpoch == routeEpoch && fresh(latestSampleElapsedMs, now)
                && fresh(marker.displayedSampleElapsedMs, now)
                && containsPhase(latest, marker.displayedLight);
    }

    private static boolean fresh(long sample, long now) {
        return sample > 0L && now >= sample && now - sample < FRESH_MS;
    }

    private static boolean sameIdentity(NavigatorStatePublisher.TrafficLightFrame a,
                                        NavigatorStatePublisher.TrafficLightFrame b) {
        return a != null && b != null && a.id.equals(b.id)
                && Double.compare(a.latitude, b.latitude) == 0
                && Double.compare(a.longitude, b.longitude) == 0
                && a.routeSegmentIndex == b.routeSegmentIndex
                && Double.compare(a.routeSegmentPosition, b.routeSegmentPosition) == 0;
    }

    private static boolean sameVisual(NavigatorStatePublisher.TrafficLightFrame a,
                                      NavigatorStatePublisher.TrafficLightFrame b) {
        return samePhase(a, b) && a.secondsLeft == b.secondsLeft;
    }

    private static boolean samePhase(NavigatorStatePublisher.TrafficLightFrame a,
                                     NavigatorStatePublisher.TrafficLightFrame b) {
        return sameIdentity(a, b) && a.signal.equals(b.signal)
                && a.sectionType.equals(b.sectionType) && a.arrow.equals(b.arrow);
    }

    private static boolean containsPhase(List<NavigatorStatePublisher.TrafficLightFrame> values,
                                            NavigatorStatePublisher.TrafficLightFrame light) {
        for (NavigatorStatePublisher.TrafficLightFrame current : values) {
            if (samePhase(current, light)) return true;
        }
        return false;
    }

    private void requestRender() {
        withdrawInvalidImages();
        if (placementInvalidationListener != null) placementInvalidationListener.run();
        else { render(); commitReadyImages(); }
    }

    /** Revocation is immediate even when placement is deferred. This only removes invalid
     * images: a new ready candidate still requires the owner's complete placement pass. */
    private void withdrawInvalidImages() {
        long now = SystemClock.elapsedRealtime();
        boolean changed = false;
        for (Marker marker : markers) {
            boolean removed = false;
            if (marker.placemark != null && !isDisplayedCurrent(marker, now)) {
                clearImageReservation(marker.displayedLight, ":displayed");
                removePlacemark(marker.placemark);
                marker.placemark = null;
                marker.displayedLight = null;
                marker.displayedFootprint = null;
                marker.displayedView = marker.displayedProvider = marker.displayedStyle = null;
                changed = removed = true;
            }
            if (marker.pendingPlacemark != null && !isPendingCurrent(marker, now)) {
                clearImageReservation(marker.pendingLight, ":pending");
                clearImageReservation(marker.pendingLight, ":candidate");
                removePlacemark(marker.pendingPlacemark);
                marker.pendingPlacemark = null;
                marker.pendingLight = null;
                marker.pendingReady = false;
                marker.imageCallback = null;
                marker.imageGeneration++;
                removed = true;
            }
            // Disable/re-enable can happen before a placement pass. No removed image may be
            // mistaken for an already rendered fingerprint when this source becomes usable.
            if (removed && marker.placemark == null && marker.pendingPlacemark == null)
                renderedVisualFingerprint = Long.MIN_VALUE;
        }
        if (changed) notifyDisplayedLightsChanged();
    }

    private void clearImageReservation(NavigatorStatePublisher.TrafficLightFrame light, String suffix) {
        if (light != null) placementCoordinator.clearReservation(MapOverlayPlacementCoordinator.OWNER_TRAFFIC_LIGHTS,
                reservationKey(light) + suffix);
    }

    private void notifyDisplayedLightsChanged() {
        if (displayedLightsListener == null || displayedNotificationPosted) return;
        displayedNotificationPosted = main.post(() -> {
            displayedNotificationPosted = false;
            if (displayedLightsListener != null) displayedLightsListener.run();
        });
    }

    private final Runnable expire = new Runnable() {
        @Override public void run() {
            expiryPosted = false;
            if (latestSampleElapsedMs <= 0L) return;
            discardExpiredSource();
            requestRender();
            scheduleExpiryIfNeeded();
        }
    };

    TrafficLightMapLayer(Context context) {
        this(context, new MapOverlayPlacementCoordinator());
    }

    TrafficLightMapLayer(Context context,
                         MapOverlayPlacementCoordinator placementCoordinator) {
        Context app = context.getApplicationContext();
        this.context = app == null ? context : app;
        this.placementCoordinator = placementCoordinator;
    }

    void attach(Object nextMap) {
        if (map == nextMap) return;
        detachMap();
        map = nextMap;
        discardExpiredSource();
        scheduleExpiryIfNeeded();
        requestRender();
    }

    void detachMap() {
        main.removeCallbacks(expire);
        expiryPosted = false;
        clearVisual();
        collection = null;
        map = null;
    }

    void apply(boolean nextEnabled, boolean nextNightMode, int nextScalePercent,
               String nextCardColor, int layerPriority) {
        int nextScale = Math.max(50, Math.min(250, nextScalePercent));
        String normalizedCardColor = normalizedCardColor(nextCardColor);
        float nextZ = NavigationMapProfile.layerZ(layerPriority);
        boolean presentationChanged = nightMode != nextNightMode || scalePercent != nextScale
                || !cardColor.equals(normalizedCardColor) || zIndex != nextZ;
        boolean enabledChanged = enabled != nextEnabled;
        if (!presentationChanged && !enabledChanged) return;
        enabled = nextEnabled;
        nightMode = nextNightMode;
        scalePercent = nextScale;
        cardColor = normalizedCardColor;
        zIndex = nextZ;
        if (presentationChanged) renderedVisualFingerprint = Long.MIN_VALUE;
        if (!enabled) {
            main.removeCallbacks(expire);
            expiryPosted = false;
        } else {
            discardExpiredSource();
            scheduleExpiryIfNeeded();
        }
        requestRender();
    }

    void update(long nextRouteEpoch, boolean routeActive, long sampleElapsedMs,
                List<NavigatorStatePublisher.TrafficLightFrame> values) {
        if (nextRouteEpoch < routeEpoch) return;
        boolean epochChanged = nextRouteEpoch != routeEpoch;
        if (!epochChanged && routeActive && sampleElapsedMs > 0L
                && sampleElapsedMs < latestSampleElapsedMs) return;
        if (epochChanged) {
            routeEpoch = nextRouteEpoch;
            latestVisualFingerprint = Long.MIN_VALUE;
            renderedStructureFingerprint = Long.MIN_VALUE;
        }
        if (!epochChanged && routeActive == latestRouteActive
                && sampleElapsedMs == latestSampleElapsedMs && values == latest) return;
        latestRouteActive = routeActive;
        long now = SystemClock.elapsedRealtime();
        boolean fresh = routeActive && sampleElapsedMs > 0L
                && now >= sampleElapsedMs && now - sampleElapsedMs < FRESH_MS;
        latest = fresh && values != null ? values : Collections.emptyList();
        if (fresh) {
            latestSampleElapsedMs = sampleElapsedMs;
            scheduleExpiryIfNeeded();
        } else {
            latestSampleElapsedMs = 0L;
            main.removeCallbacks(expire);
            expiryPosted = false;
        }
        long fingerprint = visualFingerprint(latest);
        // An identical current sample renews evidence without reuploading a texture.
        for (Marker marker : markers) for (NavigatorStatePublisher.TrafficLightFrame light : latest) {
            if (marker.displayedEpoch == routeEpoch && sameVisual(marker.displayedLight, light))
                marker.displayedSampleElapsedMs = latestSampleElapsedMs;
            if (marker.pendingEpoch == routeEpoch && sameVisual(marker.pendingLight, light))
                marker.pendingSampleElapsedMs = latestSampleElapsedMs;
        }
        withdrawInvalidImages();
        if (fingerprint == latestVisualFingerprint) {
            notifyDisplayedLightsChanged();
            return;
        }
        latestVisualFingerprint = fingerprint;
        requestRender();
    }

    void clearData() {
        main.removeCallbacks(expire);
        expiryPosted = false;
        latest = Collections.emptyList();
        latestRouteActive = false;
        latestSampleElapsedMs = 0L;
        latestVisualFingerprint = Long.MIN_VALUE;
        requestRender();
    }

    /** Seed before primary/lane cards: an upload must not make its old visible body disappear. */
    void reserveRetainedPlacements() {
        placementCoordinator.clearOwner(MapOverlayPlacementCoordinator.OWNER_TRAFFIC_LIGHTS);
        long now = SystemClock.elapsedRealtime();
        for (Marker marker : markers) reserveRetainedPlacement(marker, now);
    }

    private void reserveRetainedPlacement(Marker marker, long now) {
        if (isPendingCurrent(marker, now)) {
            MapOverlayPlacementCoordinator.Footprint footprint = selectedFootprint(marker);
            if (footprint != null) {
                NavigatorStatePublisher.TrafficLightFrame light = marker.pendingLight;
                placementCoordinator.reserveExact(MapOverlayPlacementCoordinator.OWNER_TRAFFIC_LIGHTS,
                        reservationKey(light) + ":pending", light.latitude, light.longitude, footprint);
            }
        }
        if (isDisplayedCurrent(marker, now) && marker.displayedFootprint != null) {
            NavigatorStatePublisher.TrafficLightFrame light = marker.displayedLight;
            placementCoordinator.reserveExact(MapOverlayPlacementCoordinator.OWNER_TRAFFIC_LIGHTS,
                    reservationKey(light) + ":displayed", light.latitude, light.longitude, marker.displayedFootprint);
        }
    }

    private static String reservationKey(NavigatorStatePublisher.TrafficLightFrame light) {
        return light.id + ":" + light.routeSegmentIndex + ":" + light.routeSegmentPosition
                + ":" + light.latitude + ":" + light.longitude;
    }

    private boolean isPendingCurrent(Marker marker, long now) {
        return map != null && enabled && latestRouteActive && marker.pendingPlacemark != null
                && marker.pendingEpoch == routeEpoch && fresh(latestSampleElapsedMs, now)
                && fresh(marker.pendingSampleElapsedMs, now) && containsPhase(latest, marker.pendingLight);
    }

    /** Repositions only when another side becomes materially better after a camera move. */
    void relayout() {
        render();
        commitReadyImages();
        reserveRetainedPlacements();
        if (!enabled || !latestRouteActive || visibleScratch.isEmpty()
                || markers.size() != visibleScratch.size()) return;
        boolean changed = false;
        for (int index = 0; index < visibleScratch.size(); index++) {
            NavigatorStatePublisher.TrafficLightFrame light = visibleScratch.get(index);
            Marker marker = markers.get(index);
            if (marker.placemark == null && marker.pendingPlacemark == null) continue;
            MapOverlayPlacementCoordinator.Placement next = reservePlacement(
                    light, marker.placement, marker.footprints);
            if (!next.sameSlot(marker.placement)) changed = true;
        }
        if (changed) try {
            applyOriginalYandexViews(visibleScratch);
        } catch (Throwable failure) {
            Log.w(TAG, "Traffic-light balloons could not be repositioned", failure);
        }
        // Failed candidates are not obstacles. Keep only real displayed/pending native bodies.
        reserveRetainedPlacements();
    }

    private static MapOverlayPlacementCoordinator.Footprint selectedFootprint(Marker marker) {
        for (MapOverlayPlacementCoordinator.Footprint footprint : marker.footprints) {
            if (marker.placement != null && marker.placement.legName.equals(footprint.legName)) return footprint;
        }
        return null;
    }

    private void scheduleExpiryIfNeeded() {
        if (!enabled || map == null || latestSampleElapsedMs <= 0L || expiryPosted) return;
        long now = SystemClock.elapsedRealtime();
        long deadline = latestSampleElapsedMs + FRESH_MS;
        if (!fresh(latestSampleElapsedMs, now)) return;
        for (Marker marker : markers) {
            if (marker.placemark != null && fresh(marker.displayedSampleElapsedMs, now))
                deadline = Math.min(deadline, marker.displayedSampleElapsedMs + FRESH_MS);
        }
        expiryPosted = main.postDelayed(expire, Math.max(1L, deadline - now));
    }

    private void discardExpiredSource() {
        if (latestSampleElapsedMs <= 0L) return;
        long age = SystemClock.elapsedRealtime() - latestSampleElapsedMs;
        if (age >= 0L && age < FRESH_MS) return;
        latest = Collections.emptyList();
        latestSampleElapsedMs = 0L;
        latestVisualFingerprint = Long.MIN_VALUE;
    }

    private void render() {
        if (map == null) return;
        MapObjectLayerFactory.setZIndex(collection, zIndex);
        if (!enabled || !latestRouteActive || latest.isEmpty()) {
            clearVisual();
            return;
        }
        copyRenderableLights(latest, visibleScratch);
        if (visibleScratch.isEmpty()) {
            clearVisual();
            return;
        }
        try {
            long structure = structureFingerprint(visibleScratch);
            long visual = visualFingerprint(visibleScratch);
            if (structure != renderedStructureFingerprint
                    || markers.size() != visibleScratch.size()) {
                rebuild(visibleScratch, structure, visual);
            } else if (visual != renderedVisualFingerprint) {
                applyOriginalYandexViews(visibleScratch);
                renderedVisualFingerprint = visual;
            }
        } catch (Throwable failure) {
            // A failed upload cannot displace a still-fresh image from this route identity.
            // Invalid/expired images are removed by commitReadyImages; ordinary pins then return.
            Log.w(TAG, "Original Yandex traffic-light renderer failed", failure);
            renderedVisualFingerprint = Long.MIN_VALUE;
            commitReadyImages();
        }
    }

    private static void copyRenderableLights(
            List<NavigatorStatePublisher.TrafficLightFrame> source,
            ArrayList<NavigatorStatePublisher.TrafficLightFrame> target) {
        target.clear();
        for (NavigatorStatePublisher.TrafficLightFrame candidate : source) {
            if (candidate == null || !candidate.hasMapPosition()) continue;
            // Windshield identities describe separate valid route signals. Two neighbouring
            // intersections, or MAIN/ADDITIONAL sections with close coordinates, must not be
            // collapsed by an arbitrary metre radius. The screen-space coordinator gives every
            // object its own reservation and may change only its leg, never list cardinality.
            target.add(candidate);
        }
    }

    private void rebuild(List<NavigatorStatePublisher.TrafficLightFrame> values,
                         long structure, long visual) throws Exception {
        Object currentCollection = collection;
        if (currentCollection == null) {
            currentCollection = MapObjectLayerFactory.create(map,
                    MapSublayerOrder.TRAFFIC_LIGHTS,
                    MapObjectLayerFactory.IGNORE, zIndex);
            collection = currentCollection;
        }
        ArrayList<Marker> previous = new ArrayList<>(markers);
        markers.clear();
        for (NavigatorStatePublisher.TrafficLightFrame light : values) {
            Marker retained = null;
            for (Marker marker : previous) {
                if (marker.sourceEpoch == routeEpoch && sameIdentity(marker.sourceLight, light)) {
                    retained = marker;
                    break;
                }
            }
            if (retained == null) retained = new Marker();
            else previous.remove(retained);
            retained.sourceLight = light;
            retained.sourceEpoch = routeEpoch;
            markers.add(retained);
        }
        for (Marker removed : previous) {
            removed.imageGeneration++;
            removePlacemark(removed.placemark);
            removePlacemark(removed.pendingPlacemark);
        }
        if (!previous.isEmpty()) notifyDisplayedLightsChanged();
        renderedStructureFingerprint = Long.MIN_VALUE;
        renderedVisualFingerprint = Long.MIN_VALUE;
        applyOriginalYandexViews(values);
        renderedStructureFingerprint = structure;
        renderedVisualFingerprint = visual;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void applyOriginalYandexViews(
            List<NavigatorStatePublisher.TrafficLightFrame> values) throws Exception {
        try {
            applyStockYandexViews(values);
            stockFailure = "";
        } catch (Throwable unavailable) {
            String reason = unavailable.getClass().getSimpleName();
            if (!reason.equals(stockFailure)) {
                stockFailure = reason;
                NavigationBridgeClient.reportDiagnostic("traffic-light-renderer stock_failed="
                        + reason + ", fallback=compact, body_and_leg=one_texture");
            }
            // Some 30.3.0 regional builds move the private Navigator view implementation while
            // preserving the public Windshield payload. Keep the compact signal+seconds contract
            // alive instead of deleting the complete traffic-light layer.
            applyCompactFallbackViews(values);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void applyStockYandexViews(
            List<NavigatorStatePublisher.TrafficLightFrame> values) throws Exception {
        reserveRetainedPlacements();
        Class<?> viewClass = Class.forName(
                "ru.yandex.yandexnavi.ui.traffic.TrafficLightViewImpl");
        Class<?> signalClass = Class.forName(
                "com.yandex.mapkit.directions.traffic_lights.Signal");
        Class<?> arrowClass = Class.forName(
                "com.yandex.mapkit.directions.traffic_lights.RouteDirectionArrow");
        Class<?> legClass = Class.forName("com.yandex.navikit.ui.balloons.LegPlacement");
        Class<?> accentClass = Class.forName("com.yandex.navikit.ui.balloons.BalloonAccent");
        Class<?> styleClass = Class.forName("com.yandex.mapkit.map.IconStyle");
        Class<?> rotationClass = Class.forName("com.yandex.mapkit.map.RotationType");
        Object noRotation = Enum.valueOf((Class<? extends Enum>) rotationClass,
                "NO_ROTATION");
        Object primary = Enum.valueOf((Class<? extends Enum>) accentClass, "PRIMARY");

        for (int index = 0; index < values.size(); index++) {
            NavigatorStatePublisher.TrafficLightFrame light = values.get(index);
            Marker marker = markers.get(index);
            Object view = viewClass.getConstructor(Context.class, float.class)
                    .newInstance(context, scalePercent / 100f);
            Object signal = enumValue(signalClass, light.signal, "GREEN");
            Object arrow = enumValue(arrowClass, light.arrow, "FORWARD");
            viewClass.getMethod("setSignal", signalClass).invoke(view, signal);
            viewClass.getMethod("setTime", Integer.class).invoke(view,
                    light.secondsLeft < 0 ? null : Integer.valueOf(light.secondsLeft));
            viewClass.getMethod("setArrowDirection", arrowClass).invoke(view, arrow);
            viewClass.getMethod("setIsAdditional", boolean.class).invoke(view,
                    "ADDITIONAL".equals(light.sectionType));
            viewClass.getMethod("setAccent", accentClass).invoke(view, primary);
            viewClass.getMethod("setIsNightMode", boolean.class).invoke(view, nightMode);
            if (!cardColor.isEmpty()) {
                // 30.3.0 exposes no public colour setter, but its exact reviewed implementation
                // owns two fill Paints and BalloonTextureImpl's leg colour. Updating those keeps
                // the stock signal gradients, direction arrow, countdown typography and shape.
                applyConfiguredCardColor(view, viewClass, resolvedCardColor());
            }
            List<MapOverlayPlacementCoordinator.Footprint> footprints =
                    measureStockFootprints(view, viewClass, legClass,
                            scalePercent / 100f);
            MapOverlayPlacementCoordinator.Placement placement =
                    reservePlacement(light, marker.placement, footprints);
            Object stockLeg = Enum.valueOf((Class<? extends Enum>) legClass,
                    placement.legName);
            viewClass.getMethod("setLegPlacement", legClass).invoke(view, stockLeg);
            Object provider = viewClass.getMethod("createTexture").invoke(view);
            Object anchor = viewClass.getMethod("getAnchor").invoke(view);
            float anchorX = ((Number) invoke(anchor, "getX", new Class<?>[0])).floatValue();
            float anchorY = ((Number) invoke(anchor, "getY", new Class<?>[0])).floatValue();

            Object style = styleClass.getConstructor().newInstance();
            invoke(style, "setAnchor", new Class<?>[]{PointF.class},
                    new PointF(anchorX, anchorY));
            invoke(style, "setRotationType", new Class<?>[]{rotationClass}, noRotation);
            // TrafficLightViewImpl(Context, scale) already created the final physical texture.
            invoke(style, "setScale", new Class<?>[]{Float.class}, Float.valueOf(1f));
            invoke(style, "setFlat", new Class<?>[]{Boolean.class}, Boolean.FALSE);
            invoke(style, "setVisible", new Class<?>[]{Boolean.class}, Boolean.TRUE);
            invoke(style, "setZIndex", new Class<?>[]{Float.class}, Float.valueOf(zIndex));
            // createTexture/getAnchor already describe the complete stock body AND leg.
            applyBalloonIcon(marker, light, provider, style);
            marker.view = view;
            marker.imageProvider = provider;
            marker.iconStyle = style;
            marker.placement = placement;
            marker.footprints = footprints;
            reserveRetainedPlacement(marker, SystemClock.elapsedRealtime());
            reportGeometry(marker, light, "stock", anchorX, anchorY);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void applyCompactFallbackViews(
            List<NavigatorStatePublisher.TrafficLightFrame> values) throws Exception {
        reserveRetainedPlacements();
        Class<?> providerClass = Class.forName("com.yandex.runtime.image.ImageProvider");
        Class<?> styleClass = Class.forName("com.yandex.mapkit.map.IconStyle");
        Class<?> rotationClass = Class.forName("com.yandex.mapkit.map.RotationType");
        Object noRotation = Enum.valueOf((Class<? extends Enum>) rotationClass,
                "NO_ROTATION");
        List<MapOverlayPlacementCoordinator.Footprint> countdownFootprints =
                compactTrafficLightFootprints(true);
        List<MapOverlayPlacementCoordinator.Footprint> signalOnlyFootprints =
                compactTrafficLightFootprints(false);
        for (int index = 0; index < values.size(); index++) {
            NavigatorStatePublisher.TrafficLightFrame light = values.get(index);
            Marker marker = markers.get(index);
            List<MapOverlayPlacementCoordinator.Footprint> footprints = light.secondsLeft >= 0
                    ? countdownFootprints : signalOnlyFootprints;
            MapOverlayPlacementCoordinator.Placement placement =
                    reservePlacement(light, marker.placement, footprints);
            FallbackTexture texture = compactTrafficLightBitmap(light, placement.legName);
            Bitmap bitmap = texture.bitmap;
            Object provider = providerClass.getMethod("fromBitmap", Bitmap.class)
                    .invoke(null, bitmap);
            Object style = styleClass.getConstructor().newInstance();
            invoke(style, "setAnchor", new Class<?>[]{PointF.class},
                    texture.anchor);
            invoke(style, "setRotationType", new Class<?>[]{rotationClass}, noRotation);
            // The compact vector/text card is rasterised directly at the selected physical size.
            invoke(style, "setScale", new Class<?>[]{Float.class}, Float.valueOf(1f));
            invoke(style, "setFlat", new Class<?>[]{Boolean.class}, Boolean.FALSE);
            invoke(style, "setVisible", new Class<?>[]{Boolean.class}, Boolean.TRUE);
            invoke(style, "setZIndex", new Class<?>[]{Float.class}, Float.valueOf(zIndex));
            applyBalloonIcon(marker, light, provider, style);
            marker.view = bitmap;
            marker.imageProvider = provider;
            marker.iconStyle = style;
            marker.placement = placement;
            marker.footprints = footprints;
            reserveRetainedPlacement(marker, SystemClock.elapsedRealtime());
            reportGeometry(marker, light, "compact", texture.anchor.x, texture.anchor.y);
        }
    }

    /** Geometry changes only: countdown ticks must not flood the navigation IPC or journal. */
    private void reportGeometry(Marker marker, NavigatorStatePublisher.TrafficLightFrame light,
                                String renderer, float anchorX, float anchorY) {
        MapOverlayPlacementCoordinator.Footprint selected = null;
        for (MapOverlayPlacementCoordinator.Footprint footprint : marker.footprints) {
            if (marker.placement.legName.equals(footprint.legName)) { selected = footprint; break; }
        }
        String signature = renderer + ":" + marker.placement.legName + ":"
                + (selected == null ? "unknown" : selected.width + "x" + selected.height)
                + ":" + anchorX + ":" + anchorY + ":" + scalePercent;
        if (signature.equals(marker.geometrySignature)) return;
        marker.geometrySignature = signature;
        NavigationBridgeClient.reportDiagnostic("traffic-light-geometry renderer=" + renderer
                + ", " + placementCoordinator.diagnosticContext() + ", live_scale_pct=" + scalePercent
                + ", id=" + light.id
                + ", leg=" + marker.placement.legName
                + ", texture=" + (selected == null ? "unknown" : selected.width + "x" + selected.height)
                + ", anchor=" + anchorX + "," + anchorY
                + ", usable_legs=" + marker.footprints.size()
                + ", section=" + light.sectionType + ", signal=" + light.signal
                + ", seconds=" + light.secondsLeft + ", body_and_leg=one_texture");
    }

    /** One texture, one anchor, one scale, including the pointer. */
    private void applyBalloonIcon(Marker marker, NavigatorStatePublisher.TrafficLightFrame light,
                                  Object bodyProvider, Object bodyStyle)
            throws Exception {
        removePlacemark(marker.pendingPlacemark);
        marker.pendingPlacemark = null;
        marker.pendingReady = false;
        marker.imageCallback = null;
        long generation = ++marker.imageGeneration;
        Class<?> pointClass = Class.forName("com.yandex.mapkit.geometry.Point");
        Object point = pointClass.getConstructor(double.class, double.class)
                .newInstance(light.latitude, light.longitude);
        Object candidate = invoke(collection, "addEmptyPlacemark", new Class<?>[]{pointClass}, point);
        Object requestMap = map;
        try {
            MapObjectLayerFactory.hideUntilTextured(candidate);
            marker.pendingPlacemark = candidate;
            marker.pendingLight = light;
            marker.pendingEpoch = routeEpoch;
            marker.pendingSampleElapsedMs = latestSampleElapsedMs;
            marker.imageCallback = PlacemarkImageBinding.load(candidate, bodyProvider, bodyStyle,
                    () -> main.post(() -> {
                        if (map != requestMap || marker.imageGeneration != generation
                                || marker.pendingPlacemark != candidate || !markers.contains(marker)) return;
                        marker.pendingReady = true;
                        // Publishing and the ordinary/live handoff happen in the owner's layout pass.
                        requestRender();
                    }));
        } catch (Exception failure) {
            removePlacemark(candidate);
            marker.pendingPlacemark = null;
            marker.pendingLight = null;
            marker.imageCallback = null;
            marker.imageGeneration++;
            notifyDisplayedLightsChanged();
            throw failure;
        }
    }

    private void commitReadyImages() {
        withdrawInvalidImages();
        boolean changed = false;
        for (Marker marker : markers) {
            if (marker.pendingPlacemark == null) continue;
            if (!marker.pendingReady) continue;
            try {
                invoke(marker.pendingPlacemark, "setVisible", new Class<?>[]{boolean.class}, true);
                removePlacemark(marker.placemark);
                marker.placemark = marker.pendingPlacemark;
                marker.displayedLight = marker.pendingLight;
                marker.displayedEpoch = marker.pendingEpoch;
                marker.displayedSampleElapsedMs = marker.pendingSampleElapsedMs;
                marker.displayedView = marker.view;
                marker.displayedProvider = marker.imageProvider;
                marker.displayedStyle = marker.iconStyle;
                marker.displayedFootprint = selectedFootprint(marker);
                marker.pendingPlacemark = null;
                marker.pendingLight = null;
                marker.pendingReady = false;
                marker.imageCallback = null;
                changed = true;
            } catch (Exception failure) {
                removePlacemark(marker.pendingPlacemark);
                marker.pendingPlacemark = null;
                marker.pendingLight = null;
                marker.imageCallback = null;
                marker.imageGeneration++;
                Log.w(TAG, "Uploaded traffic-light image could not be committed", failure);
            }
        }
        if (changed) notifyDisplayedLightsChanged();
        scheduleExpiryIfNeeded();
    }

    private void removePlacemark(Object placemark) {
        if (placemark == null) return;
        try { invoke(placemark, "setVisible", new Class<?>[]{boolean.class}, false); }
        catch (Throwable invalidated) { /* Map destruction also removes the native object. */ }
        try {
            if (collection != null) invoke(collection, "remove",
                    new Class<?>[]{Class.forName("com.yandex.mapkit.map.MapObject")}, placemark);
        } catch (Throwable invalidated) { /* Collection clear is the final cleanup. */ }
    }


    /** Exact 30.3.0 stock-view recolour; any regional drift falls back to our Canvas renderer. */
    private static void applyConfiguredCardColor(
            Object view, Class<?> viewClass, int color) throws Exception {
        int changedPaints = 0;
        Object active = privateField(view, viewClass, "backgroundPaint");
        if (active instanceof Paint) {
            ((Paint) active).setColor(color);
            changedPaints++;
        }
        for (String name : new String[]{"backgroundPaintPrimary$delegate",
                "backgroundPaintSecondary$delegate"}) {
            Object lazyPaint = privateField(view, viewClass, name);
            Object value = invoke(lazyPaint, "getValue", new Class<?>[0]);
            if (value instanceof Paint) {
                ((Paint) value).setColor(color);
                changedPaints++;
            }
        }
        if (changedPaints == 0) {
            throw new IllegalStateException("No traffic-light background Paint");
        }
        Object texture = privateField(view, viewClass, "texture");
        invoke(texture, "setLegColor", new Class<?>[]{int.class}, color);
        Field dirty = viewClass.getDeclaredField("isDirty");
        dirty.setAccessible(true);
        dirty.setBoolean(view, true);
    }

    private static Object privateField(Object target, Class<?> owner, String name)
            throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private int resolvedCardColor() {
        if (!cardColor.isEmpty()) {
            try {
                return Color.parseColor(cardColor);
            } catch (IllegalArgumentException ignored) {
                // Configuration is validated twice, but fail back to the reviewed stock colour.
            }
        }
        return nightMode ? 0xFF171A20 : 0xFF2B2E34;
    }

    private static String normalizedCardColor(String raw) {
        String value = raw == null ? "" : raw.trim().toUpperCase(java.util.Locale.ROOT);
        if (value.isEmpty()) return "";
        if (value.matches("#[0-9A-F]{6}")) value = "#FF" + value.substring(1);
        try {
            Color.parseColor(value);
            return value;
        } catch (IllegalArgumentException invalid) {
            return "";
        }
    }


    private MapOverlayPlacementCoordinator.Placement reservePlacement(
            NavigatorStatePublisher.TrafficLightFrame light,
            MapOverlayPlacementCoordinator.Placement previous,
            List<MapOverlayPlacementCoordinator.Footprint> footprints) {
        float density = Math.max(1f, context.getResources().getDisplayMetrics().density);
        float scale = scalePercent / 100f;
        int unit = Math.max(28, Math.min(180, Math.round(38f * density * scale)));
        int estimatedWidth = light.secondsLeft >= 0 ? Math.round(unit * 2.18f) : unit;
        int estimatedHeight = Math.round(unit * 1.24f);
        if (footprints != null) {
            for (MapOverlayPlacementCoordinator.Footprint footprint : footprints) {
                if (footprint == null) continue;
                estimatedWidth = Math.max(estimatedWidth, footprint.width);
                estimatedHeight = Math.max(estimatedHeight, footprint.height);
            }
        }
        // A signal may reuse its own old/pending slot, but not a neighbouring live signal's.
        String key = reservationKey(light);
        for (String suffix : new String[]{":candidate", ":pending", ":displayed"}) {
            placementCoordinator.clearReservation(MapOverlayPlacementCoordinator.OWNER_TRAFFIC_LIGHTS,
                    key + suffix);
        }
        MapOverlayPlacementCoordinator.Placement selected;
        try {
            // Right is only a deterministic tie-breaker. Projected route/viewport/collisions decide.
            selected = placementCoordinator.reserve(
                    MapOverlayPlacementCoordinator.OWNER_TRAFFIC_LIGHTS, key + ":candidate",
                    light.latitude, light.longitude,
                    estimatedWidth, estimatedHeight, true,
                    light.routeSegmentIndex, light.routeSegmentPosition, previous, footprints, true);
        } finally {
            long now = SystemClock.elapsedRealtime();
            for (Marker marker : markers) {
                if (sameIdentity(marker.sourceLight, light)) reserveRetainedPlacement(marker, now);
            }
        }
        return selected;
    }

    /** Uses the actual TrafficLightViewImpl bitmap and anchor for every stock leg. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static List<MapOverlayPlacementCoordinator.Footprint> measureStockFootprints(
            Object view, Class<?> viewClass, Class<?> legClass,
            float textureScale) throws Exception {
        ArrayList<MapOverlayPlacementCoordinator.Footprint> result = new ArrayList<>(8);
        Method setLeg = viewClass.getMethod("setLegPlacement", legClass);
        Method getSize = viewClass.getMethod("getSize", legClass);
        Method getAnchor = viewClass.getMethod("getAnchor");
        Object texture = privateField(view, viewClass, "texture");
        Object params = privateField(view, viewClass, "balloonParams");
        float radius = ((Number) invoke(params, "getCornerRadius", new Class<?>[0])).floatValue();
        float halfBase = ((Number) invoke(params, "getWidthCenterLeg", new Class<?>[0])).floatValue()
                * ((Number) invoke(texture, "getLegScale", new Class<?>[0])).floatValue() * .5f;
        Object shadow = invoke(texture, "getShadow", new Class<?>[0]);
        float shadowRadius = 0f, shadowX = 0f, shadowY = 0f;
        if (shadow != null) {
            shadowRadius = ((Number) invoke(shadow, "getRadius", new Class<?>[0])).floatValue();
            PointF offset = (PointF) invoke(shadow, "getOffset", new Class<?>[0]);
            if (offset != null) { shadowX = offset.x; shadowY = offset.y; }
        }
        float safeScale = Math.max(.01f, textureScale);
        for (String legName : MapOverlayPlacementCoordinator.placementLegNames()) {
            Object leg = Enum.valueOf((Class<? extends Enum>) legClass, legName);
            Object size = getSize.invoke(view, leg);
            float bodyHeight = ((android.view.View) view).getMeasuredHeight();
            if (!StockTrafficLightLegPolicy.usable(legName, bodyHeight, radius, halfBase)) continue;
            setLeg.invoke(view, leg);
            Object anchor = getAnchor.invoke(view);
            // getSize includes the leg but excludes the shadow. getAnchor refers to the entire
            // bitmap, so pairing it with the smaller size under-reserves the card and its tail.
            int width = BalloonTextureBounds.pixels(((Number) invoke(
                    size, "getX", new Class<?>[0])).floatValue(), shadowRadius, shadowX, safeScale);
            int height = BalloonTextureBounds.pixels(((Number) invoke(
                    size, "getY", new Class<?>[0])).floatValue(), shadowRadius, shadowY, safeScale);
            float anchorX = ((Number) invoke(
                    anchor, "getX", new Class<?>[0])).floatValue();
            float anchorY = ((Number) invoke(
                    anchor, "getY", new Class<?>[0])).floatValue();
            result.add(new MapOverlayPlacementCoordinator.Footprint(
                    legName, width, height, anchorX, anchorY));
        }
        return Collections.unmodifiableList(result);
    }

    /** Exact fallback bounds use the same vector layout rasterised after side selection. */
    private List<MapOverlayPlacementCoordinator.Footprint> compactTrafficLightFootprints(
            boolean countdown) {
        ArrayList<MapOverlayPlacementCoordinator.Footprint> result = new ArrayList<>(8);
        float density = Math.max(1f, context.getResources().getDisplayMetrics().density);
        float scale = scalePercent / 100f;
        int unit = Math.max(28, Math.min(180, Math.round(38f * density * scale)));
        int cardWidth = countdown ? Math.round(unit * 1.95f) : unit;
        int cardHeight = unit;
        int tail = Math.max(5, Math.round(unit * .22f));
        for (String legName : MapOverlayPlacementCoordinator.placementLegNames()) {
            boolean horizontalTail = "LEFT_CENTER".equals(legName)
                    || "RIGHT_CENTER".equals(legName);
            boolean topTail = legName.startsWith("TOP_");
            boolean bottomTail = legName.startsWith("BOTTOM_");
            int width = cardWidth + (horizontalTail ? tail : 0);
            int height = cardHeight + (topTail || bottomTail ? tail : 0);
            float anchorX;
            float anchorY;
            if ("LEFT_CENTER".equals(legName)) {
                anchorX = 0f;
                anchorY = .5f;
            } else if ("RIGHT_CENTER".equals(legName)) {
                anchorX = 1f;
                anchorY = .5f;
            } else {
                boolean leftCorner = legName.endsWith("LEFT");
                boolean rightCorner = legName.endsWith("RIGHT");
                float tipX = leftCorner ? cardWidth * .22f
                        : rightCorner ? cardWidth * .78f : cardWidth * .5f;
                anchorX = tipX / width;
                anchorY = topTail ? 0f : 1f;
            }
            result.add(new MapOverlayPlacementCoordinator.Footprint(
                    legName, width, height, anchorX, anchorY));
        }
        return Collections.unmodifiableList(result);
    }

    /** Yandex-like compact circle/countdown with a locator leg in regional fallback builds. */
    private FallbackTexture compactTrafficLightBitmap(
            NavigatorStatePublisher.TrafficLightFrame light, String legName) {
        float density = Math.max(1f, context.getResources().getDisplayMetrics().density);
        float scale = scalePercent / 100f;
        int unit = Math.max(28, Math.min(180, Math.round(38f * density * scale)));
        boolean countdown = light.secondsLeft >= 0;
        int cardWidth = countdown ? Math.round(unit * 1.95f) : unit;
        int cardHeight = unit;
        int tail = Math.max(5, Math.round(unit * .22f));
        boolean horizontalTail = "LEFT_CENTER".equals(legName)
                || "RIGHT_CENTER".equals(legName);
        boolean topTail = legName.startsWith("TOP_");
        boolean bottomTail = legName.startsWith("BOTTOM_");
        boolean leftTail = "LEFT_CENTER".equals(legName);
        boolean rightTail = "RIGHT_CENTER".equals(legName);
        int width = cardWidth + (horizontalTail ? tail : 0);
        int height = cardHeight + (topTail || bottomTail ? tail : 0);
        float offsetX = leftTail ? tail : 0f;
        float offsetY = topTail ? tail : 0f;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(resolvedCardColor());
        PointF anchor;
        if (leftTail) {
            anchor = new PointF(0f, .5f);
        } else if (rightTail) {
            anchor = new PointF(1f, .5f);
        } else {
            boolean leftCorner = legName.endsWith("LEFT");
            boolean rightCorner = legName.endsWith("RIGHT");
            float tipX = leftCorner ? cardWidth * .22f
                    : rightCorner ? cardWidth * .78f : cardWidth * .5f;
            anchor = new PointF(tipX / width, topTail ? 0f : 1f);
        }
        RectF body = countdown
                ? new RectF(offsetX + unit * .06f, offsetY + unit * .13f,
                        offsetX + cardWidth - unit * .06f, offsetY + unit * .87f)
                : new RectF(offsetX + unit * .10f, offsetY + unit * .10f,
                        offsetX + unit * .90f, offsetY + unit * .90f);
        float bodyRadius = countdown ? unit * .30f : unit * .40f;
        android.graphics.Path silhouette = BalloonPath.create(body, bodyRadius,
                anchor.x * width, anchor.y * height, tail * .45f);
        canvas.drawPath(silhouette, paint);
        canvas.save();
        canvas.translate(offsetX, offsetY);
        float radius = unit * .36f;
        float centerX = unit * .50f;
        float centerY = unit * .50f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(resolvedCardColor());
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(signalColor(light.signal));
        canvas.drawCircle(centerX, centerY, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.5f, unit * .045f));
        paint.setColor(0xB8FFFFFF);
        canvas.drawCircle(centerX, centerY, radius, paint);
        if (countdown) {
            paint.setStyle(Paint.Style.FILL);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(unit * .42f);
            paint.setColor(Color.WHITE);
            Paint.FontMetrics metrics = paint.getFontMetrics();
            float baseline = centerY - (metrics.ascent + metrics.descent) * .5f;
            canvas.drawText(Integer.toString(light.secondsLeft),
                    unit * 1.34f, baseline, paint);
        }
        canvas.restore();
        return new FallbackTexture(bitmap, anchor);
    }

    private static int signalColor(String signal) {
        if ("RED".equals(signal) || "RED_AND_YELLOW".equals(signal)) return 0xFFFF3045;
        if ("YELLOW".equals(signal)) return 0xFFFFC928;
        return 0xFF35D46F;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Object enumValue(Class<?> enumClass, String raw, String fallback) {
        String name = raw == null || raw.isEmpty() ? fallback : raw;
        try {
            return Enum.valueOf((Class<? extends Enum>) enumClass, name);
        } catch (IllegalArgumentException invalid) {
            return Enum.valueOf((Class<? extends Enum>) enumClass, fallback);
        }
    }

    private void clearVisual() {
        placementCoordinator.clearOwner(
                MapOverlayPlacementCoordinator.OWNER_TRAFFIC_LIGHTS);
        if (collection != null) {
            try { invoke(collection, "clear", new Class<?>[0]); }
            catch (Throwable ignored) {}
        }
        boolean hadMarkers = !markers.isEmpty();
        for (Marker marker : markers) marker.imageGeneration++;
        markers.clear();
        if (hadMarkers) notifyDisplayedLightsChanged();
        renderedStructureFingerprint = Long.MIN_VALUE;
        renderedVisualFingerprint = Long.MIN_VALUE;
    }

    private static long structureFingerprint(
            List<NavigatorStatePublisher.TrafficLightFrame> values) {
        long result = 0xcbf29ce484222325L;
        int count = 0;
        for (NavigatorStatePublisher.TrafficLightFrame value : values) {
            if (value == null || !value.hasMapPosition()) continue;
            count++;
            result = mix(result, value.id.hashCode());
            result = mix(result, Math.round(value.latitude * 1_000_000d));
            result = mix(result, Math.round(value.longitude * 1_000_000d));
            result = mix(result, value.routeSegmentIndex);
            result = mix(result, Double.doubleToLongBits(value.routeSegmentPosition));
        }
        return mix(result, count);
    }

    private static long visualFingerprint(
            List<NavigatorStatePublisher.TrafficLightFrame> values) {
        long result = structureFingerprint(values);
        int count = 0;
        for (NavigatorStatePublisher.TrafficLightFrame value : values) {
            if (value == null || !value.hasMapPosition()) continue;
            count++;
            result = mix(result, value.secondsLeft);
            result = mix(result, value.signal.hashCode());
            result = mix(result, value.sectionType.hashCode());
            result = mix(result, value.arrow.hashCode());
        }
        return mix(result, count);
    }

    private static long mix(long value, long part) {
        return (value ^ part) * 0x100000001b3L;
    }

    private static Object invoke(Object target, String name, Class<?>[] parameterTypes,
                                 Object... arguments) throws Exception {
        Method method = ReflectMethods.publicMethod(target.getClass(), name, parameterTypes);
        return method.invoke(target, arguments);
    }

    private static final class Marker {
        Object placemark;
        Object pendingPlacemark;
        Object imageCallback;
        long imageGeneration;
        boolean pendingReady;
        NavigatorStatePublisher.TrafficLightFrame displayedLight, pendingLight, sourceLight;
        long sourceEpoch = Long.MIN_VALUE;
        Object displayedView, displayedProvider, displayedStyle;
        MapOverlayPlacementCoordinator.Footprint displayedFootprint;
        long displayedEpoch = Long.MIN_VALUE, pendingEpoch = Long.MIN_VALUE;
        long displayedSampleElapsedMs, pendingSampleElapsedMs;
        Object view;
        Object imageProvider;
        Object iconStyle;
        String geometrySignature = "";
        MapOverlayPlacementCoordinator.Placement placement;
        List<MapOverlayPlacementCoordinator.Footprint> footprints = Collections.emptyList();

    }

    private static final class FallbackTexture {
        final Bitmap bitmap;
        final PointF anchor;

        FallbackTexture(Bitmap bitmap, PointF anchor) {
            this.bitmap = bitmap;
            this.anchor = anchor;
        }
    }

}
