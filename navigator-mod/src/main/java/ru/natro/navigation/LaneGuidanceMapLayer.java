/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.content.Context;
import android.graphics.PointF;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The stock Yandex lane balloon, anchored to its upcoming RoutePosition. */
final class LaneGuidanceMapLayer {
    private static final String TAG = "NatroLaneMap";
    private static final long FRESH_MS = 1_500L;

    private final Context context;
    private final MapOverlayPlacementCoordinator placementCoordinator;
    private final FactoryTurnRenderer factoryTurns;
    private Runnable placementInvalidationListener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Object map;
    private Object collection;
    private Object turnCollection;
    private String lastTurnState = "";
    private final PrimaryTurnPlacemark turnPlacemark = new PrimaryTurnPlacemark();
    private PrimaryTurnSample turnSample;
    private boolean showRouteTurns;
    private final Runnable expireTurn = () -> {
        turnPlacemark.consumeRoomCheck(SystemClock.elapsedRealtime());
        if (turnSample != null && !PrimaryTurnPlacemark.isCurrent(turnSample, turnSample.routeEpoch,
                true, SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS)) turnSample = null;
        render();
    };
    private Object placemark;
    private Object iconStyle;
    private Object imageProvider;
    private Object balloonTexture;
    private List<MapOverlayPlacementCoordinator.Footprint> placementFootprints =
            Collections.emptyList();
    private int iconWidth;
    private int iconHeight;
    private boolean enabled;
    private LaneGuidanceAppearance appearance = new LaneGuidanceAppearance(new NavigationMapProfile());
    private LaneGuidanceAppearance renderedAppearance = appearance;
    private boolean nightMode;
    private boolean placeOnRight = true;
    private int scalePercent = 100;
    private int effectiveScalePercent = 100;
    private float zIndex = NavigationMapProfile.layerZ(80);
    private boolean latestRouteActive;
    private long latestRouteEpoch = -1L;
    private NavigatorStatePublisher.LaneGuidanceFrame latest;
    private long latestSampleElapsedMs;
    private long latestFingerprint = Long.MIN_VALUE;
    private long renderedFingerprint = Long.MIN_VALUE;
    private long visibleLaneFingerprint = Long.MIN_VALUE;
    private long visibleLaneRouteEpoch = -1L;
    private boolean expiryPosted;
    private MapOverlayPlacementCoordinator.Placement placement;

    private final Runnable expire = new Runnable() {
        @Override public void run() {
            expiryPosted = false;
            if (latestSampleElapsedMs <= 0L) return;
            long remaining = FRESH_MS
                    - (SystemClock.elapsedRealtime() - latestSampleElapsedMs);
            if (remaining > 0L) {
                expiryPosted = main.postDelayed(this, remaining);
                return;
            }
            latest = null;
            latestSampleElapsedMs = 0L;
            latestFingerprint = Long.MIN_VALUE;
            render();
        }
    };

    LaneGuidanceMapLayer(Context context) {
        this(context, new MapOverlayPlacementCoordinator());
    }

    LaneGuidanceMapLayer(Context context,
                         MapOverlayPlacementCoordinator placementCoordinator) {
        Context app = context.getApplicationContext();
        this.context = app == null ? context : app;
        this.placementCoordinator = placementCoordinator;
        factoryTurns = new FactoryTurnRenderer(this.context);
        turnPlacemark.setFactory(factoryTurns, nightMode);
    }

    void setPlacementInvalidationListener(Runnable listener) {
        placementInvalidationListener = listener;
        if (map != null) render();
    }

    void attach(Object nextMap) {
        if (map == nextMap) return;
        detachMap();
        map = nextMap;
        discardExpiredSource();
        scheduleExpiryIfNeeded();
        render();
    }

    void detachMap() {
        main.removeCallbacks(expire);
        expiryPosted = false;
        main.removeCallbacks(expireTurn);
        turnSample = null;
        turnPlacemark.clear(turnCollection, placementCoordinator, "detached");
        clearVisual();
        collection = null;
        turnCollection = null;
        map = null;
    }

    void apply(boolean nextEnabled, int nextScalePercent, boolean nextNightMode,
               boolean nextPlaceOnRight, int layerPriority, NavigationMapProfile profile) {
        LaneGuidanceAppearance nextAppearance = new LaneGuidanceAppearance(profile, context);
        int nextScale = Math.max(50, Math.min(250, nextScalePercent));
        float nextZ = NavigationMapProfile.layerZ(layerPriority);
        boolean presentationChanged = scalePercent != nextScale || nightMode != nextNightMode
                || placeOnRight != nextPlaceOnRight || zIndex != nextZ
                || !appearance.same(nextAppearance);
        boolean enabledChanged = enabled != nextEnabled || showRouteTurns != profile.showRouteTurns;
        showRouteTurns = profile.showRouteTurns;
        if (!presentationChanged && !enabledChanged) return;
        appearance = nextAppearance;
        enabled = nextEnabled;
        scalePercent = nextScale;
        nightMode = nextNightMode;
        placeOnRight = nextPlaceOnRight;
        zIndex = nextZ;
        if (presentationChanged) {
            // A delayed callback from the previous theme or scale cannot authorize a handoff.
            turnPlacemark.clear(turnCollection, placementCoordinator, "profile_changed");
            turnPlacemark.setFactory(factoryTurns, nightMode);
            iconStyle = null;
            renderedFingerprint = Long.MIN_VALUE;
        } else if (enabledChanged && !turnPlacemark.displayedEnabled(enabled, showRouteTurns)) {
            // While a replacement loads, its predecessor can belong to the other layer.
            turnPlacemark.clear(turnCollection, placementCoordinator, "layer_disabled");
        }
        if (!enabled) {
            main.removeCallbacks(expire);
            expiryPosted = false;
        } else {
            discardExpiredSource();
            scheduleExpiryIfNeeded();
        }
        render();
    }

    void update(boolean routeActive, long sampleElapsedMs,
                NavigatorStatePublisher.LaneGuidanceFrame frame, PrimaryTurnSample proof, long routeEpoch) {
        long now = SystemClock.elapsedRealtime();
        if (!PrimaryTurnPlacemark.isCurrent(proof, routeEpoch, routeActive, now, PrimaryTurnSample.FRESH_MS)) proof = null;
        boolean turnChanged = turnSample != proof;
        boolean routeChanged = latestRouteEpoch != routeEpoch || latestRouteActive != routeActive;
        if (turnChanged) {
            main.removeCallbacks(expireTurn);
            turnSample = proof;
        }
        if (!turnChanged && !routeChanged && sampleElapsedMs == latestSampleElapsedMs
                && frame == latest) return;
        latestRouteActive = routeActive;
        latestRouteEpoch = routeEpoch;
        boolean fresh = routeActive && sampleElapsedMs > 0L && now >= sampleElapsedMs
                && now - sampleElapsedMs <= FRESH_MS
                && frame != null && frame.hasContent();
        latest = fresh ? frame : null;
        if (fresh) {
            latestSampleElapsedMs = sampleElapsedMs;
            scheduleExpiryIfNeeded();
        } else {
            latestSampleElapsedMs = 0L;
            main.removeCallbacks(expire);
            expiryPosted = false;
        }
        long fingerprint = fingerprint(latest);
        if (!turnChanged && !routeChanged && fingerprint == latestFingerprint) return;
        latestFingerprint = fingerprint;
        if (map != null) render();
    }

    void clearData() {
        main.removeCallbacks(expireTurn);
        turnSample = null;
        main.removeCallbacks(expire);
        expiryPosted = false;
        latestRouteActive = false;
        latest = null;
        latestSampleElapsedMs = 0L;
        latestFingerprint = Long.MIN_VALUE;
        render();
    }

    /** Participates in the shared lane/light/camera collision pass after a camera move. */
    void relayout() {
        if (map == null) return;
        discardExpiredSource();
        MapObjectLayerFactory.setZIndex(collection, zIndex);
        // Viewport visibility is local to this map, not to the primary Navigator.
        // Re-evaluate the full card before laying out neighbouring lane signs.
        renderTurn();
        turnPlacemark.reserve(placementCoordinator);
        renderLane();
        placementCoordinator.clearOwner(MapOverlayPlacementCoordinator.OWNER_LANES);
        NavigatorStatePublisher.LaneGuidanceFrame frame = latest;
        if (!enabled || !latestRouteActive || frame == null || !frame.hasContent()
                || placemark == null || iconStyle == null || imageProvider == null
                || balloonTexture == null || iconWidth <= 0 || iconHeight <= 0) return;
        try {
            MapOverlayPlacementCoordinator.Placement next = placementCoordinator.reserve(
                    MapOverlayPlacementCoordinator.OWNER_LANES, frame.id,
                    frame.latitude, frame.longitude,
                    iconWidth, iconHeight, placeOnRight,
                    frame.routeSegmentIndex, frame.routeSegmentPosition, placement,
                    placementFootprints);
            applyPlacement(next);
        } catch (Throwable failure) {
            Log.w(TAG, "Lane balloon could not be repositioned", failure);
        }
    }

    boolean consumeFollowingReady() { return turnPlacemark.consumeFollowingReady(); }

    boolean hasManeuverReplacement() {
        return map != null && latestRouteActive && turnSample != null && showRouteTurns
                && (!turnSample.texture.combined || enabled)
                && PrimaryTurnPlacemark.isCurrent(turnSample, latestRouteEpoch, true,
                        SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS)
                && turnPlacemark.replacesCard(turnSample, placementCoordinator);
    }

    String maneuverReplacementIdentity() {
        if (!hasManeuverReplacement()) return "";
        return turnSample.maneuverIdentity();
    }

    private void reportTurn(String reason) {
        String state = reason + "; presentation=" + turnPlacemark.presentation()
                + "; placement=" + turnPlacemark.placementReason()
                + "; requested_scale_pct=" + scalePercent + "; effective_scale_pct=" + effectiveScalePercent
                + "; replacement_ready=" + hasManeuverReplacement()
                + turnPlacemark.transitionState(turnSample);
        if (state.equals(lastTurnState)) return;
        lastTurnState = state;
        NavigationBridgeClient.reportDiagnostic("turn-target " + placementCoordinator.diagnosticContext()
                + "; " + state + turnPlacemark.progress(turnSample)
                + ("source_current".equals(reason) && turnPlacemark.placementReason().startsWith("body_clipped:")
                        ? placementCoordinator.rejectedTurnGeometry() : ""));
    }

    private void scheduleExpiryIfNeeded() {
        if (!enabled || map == null || latestSampleElapsedMs <= 0L || expiryPosted) return;
        long age = SystemClock.elapsedRealtime() - latestSampleElapsedMs;
        if (age < 0L || age > FRESH_MS) return;
        expiryPosted = main.postDelayed(expire, Math.max(1L, FRESH_MS - age));
    }

    private void scheduleTurnExpiryIfNeeded() {
        main.removeCallbacks(expireTurn);
        long next = turnSample == null ? Long.MAX_VALUE : turnSample.sampledAt + PrimaryTurnSample.FRESH_MS;
        long imageExpiry = turnPlacemark.nextEvidenceExpiryElapsedMs();
        if (imageExpiry > 0L) next = Math.min(next, imageExpiry);
        if (next != Long.MAX_VALUE)
            main.postDelayed(expireTurn, Math.max(1L, next - SystemClock.elapsedRealtime()));
    }

    private void discardExpiredSource() {
        if (latestSampleElapsedMs <= 0L) return;
        long age = SystemClock.elapsedRealtime() - latestSampleElapsedMs;
        if (age >= 0L && age <= FRESH_MS) return;
        latest = null;
        latestSampleElapsedMs = 0L;
        latestFingerprint = Long.MIN_VALUE;
    }

    private void render() {
        if (map == null) return;
        discardExpiredSource();
        withdrawInvalidVisuals();
        scheduleTurnExpiryIfNeeded();
        if (placementInvalidationListener != null) {
            // Updates and GPU callbacks only invalidate the renderer's complete shared pass.
            // A partial pass would use stale projections or publish into an unreserved slot.
            placementInvalidationListener.run();
            return;
        }
        MapObjectLayerFactory.setZIndex(collection, zIndex);
        renderTurn();
        renderLane();
    }

    private void withdrawInvalidVisuals() {
        PrimaryTurnSample current = turnSample;
        if (!latestRouteActive || current == null
                || !(current.texture.combined ? enabled : showRouteTurns)) current = null;
        turnPlacemark.withdrawInvalid(turnCollection, current, placementCoordinator);
        if (!enabled || !latestRouteActive || latest == null || !latest.hasContent()
                || visibleLaneRouteEpoch != latestRouteEpoch || visibleLaneFingerprint != latestFingerprint)
            clearVisual();
    }

    private void renderTurn() {
        if (map == null) return;
        placementCoordinator.clearOwner(MapOverlayPlacementCoordinator.OWNER_LANES);
        PrimaryTurnSample proof = turnSample;
        int nextScale = PrimaryTurnPlacemark.effectiveScale(proof, scalePercent, placementCoordinator, appearance);
        if (effectiveScalePercent != nextScale) {
            effectiveScalePercent = nextScale;
            renderedFingerprint = Long.MIN_VALUE;
        }
        boolean turnVisible = false;
        if (proof != null && latestRouteActive && (proof.texture.combined ? enabled : showRouteTurns)
                && SystemClock.elapsedRealtime() - proof.sampledAt < PrimaryTurnSample.FRESH_MS) {
            try {
                if (!proof.texture.combined && enabled && latest != null && latest.hasContent()
                        && renderedFingerprint == latestFingerprint && !turnPlacemark.replaces(latest)) {
                    placementCoordinator.previewLaneSlots(latest.latitude, latest.longitude, placementFootprints);
                }
                turnPlacemark.show(ensureTurnCollection(), proof, effectiveScalePercent, zIndex,
                        placementCoordinator, appearance, () -> {
                            render();
                        });
                // Recheck the entry deadline even when the vehicle stops sending new values.
                scheduleTurnExpiryIfNeeded();
                turnVisible = true;
            } catch (Exception | LinkageError failure) {
                Log.w(TAG, "Cannot draw the verified primary maneuver at its route point", failure);
                turnPlacemark.clear(turnCollection, placementCoordinator, "draw_failed");
                reportTurn("draw_failed=" + failure.getClass().getSimpleName()
                        + "; cause=" + (failure.getCause() == null ? "none"
                                : failure.getCause().getClass().getSimpleName()));
                return;
            }
        }
        if (!turnVisible) turnPlacemark.clear(turnCollection, placementCoordinator);
        reportTurn(proof == null ? "no_source_confirmation" : turnVisible ? "source_current" : "not_rendered");
    }

    private void renderLane() {
        NavigatorStatePublisher.LaneGuidanceFrame frame = latest;
        if (!enabled || !latestRouteActive || frame == null || !frame.hasContent()
                || turnPlacemark.replaces(frame)) {
            clearVisual();
            return;
        }
        try {
            Object currentPlacemark = ensurePlacemark(frame);
            if (renderedFingerprint != latestFingerprint) {
                applyOriginalYandexIcon(currentPlacemark, frame);
                renderedFingerprint = latestFingerprint;
            }
            Class<?> pointClass = Class.forName("com.yandex.mapkit.geometry.Point");
            Object point = pointClass.getConstructor(double.class, double.class)
                    .newInstance(frame.latitude, frame.longitude);
            invoke(currentPlacemark, "setGeometry", new Class<?>[]{pointClass}, point);
            invoke(currentPlacemark, "setVisible", new Class<?>[]{boolean.class}, true);
            visibleLaneFingerprint = latestFingerprint;
            visibleLaneRouteEpoch = latestRouteEpoch;
        } catch (Throwable failure) {
            // Do not draw guessed arrows: if the stock renderer is unavailable, hiding the item is
            // safer than presenting incorrect lane information to the driver.
            Log.w(TAG, "Original Yandex lane renderer failed", failure);
            clearVisual();
        }
    }

    private Object ensurePlacemark(NavigatorStatePublisher.LaneGuidanceFrame frame)
            throws Exception {
        Object currentPlacemark = placemark;
        if (currentPlacemark != null) return currentPlacemark;
        Object currentCollection = ensureCollection();
        Class<?> pointClass = Class.forName("com.yandex.mapkit.geometry.Point");
        Object point = pointClass.getConstructor(double.class, double.class)
                .newInstance(frame.latitude, frame.longitude);
        currentPlacemark = invoke(currentCollection, "addEmptyPlacemark",
                new Class<?>[]{pointClass}, point);
        MapObjectLayerFactory.hideUntilTextured(currentPlacemark);
        placemark = currentPlacemark;
        return currentPlacemark;
    }

    private Object ensureCollection() throws Exception {
        if (collection == null) collection = MapObjectLayerFactory.create(map,
                MapSublayerOrder.LANE_GUIDANCE, MapObjectLayerFactory.MAJOR, zIndex);
        return collection;
    }

    private Object ensureTurnCollection() throws Exception {
        if (turnCollection == null) turnCollection = MapObjectLayerFactory.create(map,
                MapSublayerOrder.PRIMARY_TURN, MapObjectLayerFactory.IGNORE, zIndex);
        // Placement is already resolved against the destination's full footprints. Native
        // label collision must not silently cull the only replacement after the fixed card hides.
        MapObjectLayerFactory.setZIndex(turnCollection, zIndex);
        return turnCollection;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void applyOriginalYandexIcon(Object currentPlacemark,
                                         NavigatorStatePublisher.LaneGuidanceFrame frame)
            throws Exception {
        Class<?> laneSignClass = Class.forName(
                "com.yandex.mapkit.directions.driving.LaneSign");
        if (!laneSignClass.isInstance(frame.laneSign)) {
            throw new IllegalArgumentException("LaneSign type mismatch");
        }
        Class<?> directionSignClass = Class.forName(
                "com.yandex.mapkit.directions.driving.DirectionSign");
        Class<?> laneBalloonClass = Class.forName(
                "com.yandex.mapkit.navigation.automotive.layer.LaneSignBalloon");
        Object laneBalloon = laneBalloonClass
                .getConstructor(laneSignClass, directionSignClass)
                .newInstance(frame.laneSign, null);
        Class<?> balloonClass = Class.forName(
                "com.yandex.mapkit.navigation.automotive.layer.Balloon");
        Object balloon = balloonClass.getMethod("fromLaneSign", laneBalloonClass)
                .invoke(null, laneBalloon);

        Class<?> colorsClass = Class.forName(
                "com.yandex.mapkit.styling.automotive.balloons.BalloonColors");
        Class<?> factoryClass = Class.forName(
                "com.yandex.mapkit.styling.automotivenavigation.balloons."
                        + "LaneSignBalloonTextureFactory");
        Object factory = factoryClass.getConstructor(Context.class, colorsClass)
                .newInstance(context, null);
        Object texture;
        renderedAppearance = appearance;
        try {
            appearance.configureFactory(factory);
            texture = factoryClass.getMethod("createTexture", balloonClass, boolean.class, float.class)
                    .invoke(factory, balloon, nightMode, effectiveScalePercent / 100f);
            appearance.configureTexture(factory);
        } catch (Exception unsupportedStyle) {
            Log.w(TAG, "Lane styling unavailable; restoring original renderer", unsupportedStyle);
            factory = factoryClass.getConstructor(Context.class, colorsClass).newInstance(context, null);
            texture = factoryClass.getMethod("createTexture", balloonClass, boolean.class, float.class)
                    .invoke(factory, balloon, nightMode, effectiveScalePercent / 100f);
            renderedAppearance = new LaneGuidanceAppearance(new NavigationMapProfile(), context);
        }
        List<MapOverlayPlacementCoordinator.Footprint> footprints =
                measureBalloonFootprints(texture);
        int measuredWidth = 1;
        int measuredHeight = 1;
        for (MapOverlayPlacementCoordinator.Footprint footprint : footprints) {
            measuredWidth = Math.max(measuredWidth, footprint.width);
            measuredHeight = Math.max(measuredHeight, footprint.height);
        }

        placementCoordinator.clearOwner(MapOverlayPlacementCoordinator.OWNER_LANES);
        MapOverlayPlacementCoordinator.Placement nextPlacement = placementCoordinator.reserve(
                MapOverlayPlacementCoordinator.OWNER_LANES, frame.id,
                frame.latitude, frame.longitude,
                measuredWidth, measuredHeight, placeOnRight,
                frame.routeSegmentIndex, frame.routeSegmentPosition, placement, footprints);

        Class<?> styleClass = Class.forName("com.yandex.mapkit.map.IconStyle");
        Class<?> providerClass = Class.forName("com.yandex.runtime.image.ImageProvider");
        Object style = iconStyle;
        if (style == null) {
            Class<?> rotationClass = Class.forName("com.yandex.mapkit.map.RotationType");
            style = styleClass.getConstructor().newInstance();
            Object rotation = Enum.valueOf(
                    (Class<? extends Enum>) rotationClass, "NO_ROTATION");
            invoke(style, "setRotationType", new Class<?>[]{rotationClass}, rotation);
            // LaneSignBalloonTextureFactory already rendered the selected physical scale.
            invoke(style, "setScale", new Class<?>[]{Float.class}, Float.valueOf(1f));
            invoke(style, "setFlat", new Class<?>[]{Boolean.class}, Boolean.FALSE);
            invoke(style, "setVisible", new Class<?>[]{Boolean.class}, Boolean.TRUE);
            invoke(style, "setZIndex", new Class<?>[]{Float.class}, Float.valueOf(zIndex));
            iconStyle = style;
        }
        Object exactAnchor = balloonAnchor(nextPlacement.legName);
        Object provider = renderedAppearance.createImage(texture, exactAnchor, effectiveScalePercent / 100f);
        Object geometry = invoke(texture, "getBalloonGeometry",
                new Class<?>[]{exactAnchor.getClass()}, exactAnchor);
        PointF imageAnchor = (PointF) invoke(geometry, "getImageAnchor", new Class<?>[0]);
        imageProvider = provider;
        balloonTexture = texture;
        placementFootprints = footprints;
        iconWidth = Math.max(1, Math.round(((Number) invoke(
                geometry, "getWidth", new Class<?>[0])).floatValue()));
        iconHeight = Math.max(1, Math.round(((Number) invoke(
                geometry, "getHeight", new Class<?>[0])).floatValue()));
        placement = nextPlacement;
        invoke(style, "setAnchor", new Class<?>[]{PointF.class},
                imageAnchor);
        invoke(currentPlacemark, "setIcon",
                new Class<?>[]{providerClass, styleClass}, provider, style);
    }

    private void applyPlacement(MapOverlayPlacementCoordinator.Placement next)
            throws Exception {
        if (next == null) return;
        Object style = iconStyle;
        Object provider = imageProvider;
        Object texture = balloonTexture;
        Object currentPlacemark = placemark;
        if (style == null || provider == null || texture == null
                || currentPlacemark == null) return;
        if (placement != null && placement.sameSlot(next)) return;
        Object exactAnchor = balloonAnchor(next.legName);
        provider = renderedAppearance.createImage(texture, exactAnchor, effectiveScalePercent / 100f);
        Object geometry = invoke(texture, "getBalloonGeometry",
                new Class<?>[]{exactAnchor.getClass()}, exactAnchor);
        PointF imageAnchor = (PointF) invoke(geometry, "getImageAnchor", new Class<?>[0]);
        imageProvider = provider;
        iconWidth = Math.max(1, Math.round(((Number) invoke(
                geometry, "getWidth", new Class<?>[0])).floatValue()));
        iconHeight = Math.max(1, Math.round(((Number) invoke(
                geometry, "getHeight", new Class<?>[0])).floatValue()));
        invoke(style, "setAnchor", new Class<?>[]{PointF.class},
                imageAnchor);
        Class<?> providerClass = Class.forName("com.yandex.runtime.image.ImageProvider");
        Class<?> styleClass = Class.forName("com.yandex.mapkit.map.IconStyle");
        invoke(currentPlacemark, "setIcon",
                new Class<?>[]{providerClass, styleClass}, provider, style);
        placement = next;
    }

    /** Measures all eight real stock bitmaps and anchors before choosing a side. */
    private static List<MapOverlayPlacementCoordinator.Footprint> measureBalloonFootprints(
            Object texture) throws Exception {
        ArrayList<MapOverlayPlacementCoordinator.Footprint> result = new ArrayList<>(8);
        for (String legName : MapOverlayPlacementCoordinator.placementLegNames()) {
            Object anchor = balloonAnchor(legName);
            Object geometry = invoke(texture, "getBalloonGeometry",
                    new Class<?>[]{anchor.getClass()}, anchor);
            int width = Math.max(1, Math.round(((Number) invoke(
                    geometry, "getWidth", new Class<?>[0])).floatValue()));
            int height = Math.max(1, Math.round(((Number) invoke(
                    geometry, "getHeight", new Class<?>[0])).floatValue()));
            PointF imageAnchor = (PointF) invoke(
                    geometry, "getImageAnchor", new Class<?>[0]);
            result.add(new MapOverlayPlacementCoordinator.Footprint(
                    legName, width, height, imageAnchor.x, imageAnchor.y, measuredArrows(geometry, width, height)));
        }
        return Collections.unmodifiableList(result);
    }

    // Optional on older factories. If the SDK does not report exact bounds,
    // rank with the complete texture. Always reserve the complete artwork.
    private static RectF measuredArrows(Object geometry, int width, int height) {
        try {
            Object rect = invoke(geometry, "getBalloonRect", new Class<?>[0]);
            PointF min = (PointF) invoke(rect, "getMin", new Class<?>[0]);
            PointF max = (PointF) invoke(rect, "getMax", new Class<?>[0]);
            if (min.x >= 0 && min.y >= 0 && max.x > min.x && max.y > min.y
                    && min.x < width && min.y < height && max.x < width + 1f && max.y < height + 1f)
                return new RectF(min.x, min.y, Math.min(max.x, width), Math.min(max.y, height));
        } catch (Exception | LinkageError unavailable) {
            // The measured bitmap still has a size and an anchor.
        }
        return null;
    }

    /** Use the same native BalloonAnchor conversion for lane-only and turn signs. */
    private static Object balloonAnchor(String legName) throws Exception {
        return FactoryTurnRenderer.balloonAnchor(legName);
    }

    private void clearVisual() {
        placementCoordinator.clearOwner(MapOverlayPlacementCoordinator.OWNER_LANES);
        PrimaryTurnPlacemark.remove(collection, placemark);
        placemark = null;
        iconStyle = null;
        imageProvider = null;
        balloonTexture = null;
        placementFootprints = Collections.emptyList();
        iconWidth = 0;
        iconHeight = 0;
        placement = null;
        renderedFingerprint = Long.MIN_VALUE;
        visibleLaneFingerprint = Long.MIN_VALUE;
        visibleLaneRouteEpoch = -1L;
    }

    private static long fingerprint(NavigatorStatePublisher.LaneGuidanceFrame frame) {
        if (frame == null || !frame.hasContent()) return 0L;
        long result = 0xcbf29ce484222325L;
        result = mix(result, frame.id.hashCode());
        result = mix(result, Math.round(frame.latitude * 1_000_000d));
        result = mix(result, Math.round(frame.longitude * 1_000_000d));
        result = mix(result, frame.routeSegmentIndex);
        result = mix(result, Double.doubleToLongBits(frame.routeSegmentPosition));
        for (NavigatorStatePublisher.LaneFrame lane : frame.lanes) {
            result = mix(result, lane.kind.hashCode());
            result = mix(result, lane.highlightedDirection.hashCode());
            for (String direction : lane.directions) result = mix(result, direction.hashCode());
        }
        return mix(result, frame.lanes.size());
    }

    private static long mix(long value, long part) {
        return (value ^ part) * 0x100000001b3L;
    }

    private static Object invoke(Object target, String name, Class<?>[] parameterTypes,
                                 Object... arguments) throws Exception {
        Method method = ReflectMethods.publicMethod(target.getClass(), name, parameterTypes);
        return method.invoke(target, arguments);
    }
}
