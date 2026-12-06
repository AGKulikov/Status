/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.graphics.Bitmap;
import android.graphics.PointF;
import android.graphics.RectF;
import android.os.SystemClock;
import java.lang.reflect.Proxy;
import java.util.ArrayList;

/** Owns one exact, positively observed primary-screen maneuver bitmap on one external map. */
final class PrimaryTurnPlacemark {
    private static final String OWNER = "primary_turn";
    private Object placemark;
    private PrimaryTurnSample displayed;
    private int displayedScale;
    private float displayedZ;
    private LaneGuidanceAppearance displayedStyle;
    private Object loading, loadingCallback;
    private PrimaryTurnSample loadingSample;
    private LaneGuidanceAppearance loadingStyle;
    private int loadingScale, displayedWidth, displayedHeight;
    private float loadingZ;
    private TurnBalloonLayout displayedLayout, loadingLayout;
    private MapOverlayPlacementCoordinator.Footprint displayedFootprint, loadingFootprint;
    private String displayedReservation, loadingReservation;
    private long nextReservation;
    private boolean loadingReady;
    private String placementReason = "none";

    String placementReason() { return placementReason; }

    boolean replacesCard(PrimaryTurnSample current, MapOverlayPlacementCoordinator coordinator) {
        if (!sameSource(current, displayed) || placemark == null
                || !isCurrent(displayed, current.routeEpoch, true,
                        SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS)) return false;
        if (displayedLayout != null) {
            return coordinator.isBodyInsideViewport(displayed.turn.latitude, displayed.turn.longitude,
                    displayedLayout.tipX, displayedLayout.tipY, displayedLayout.left, displayedLayout.top,
                    displayedLayout.right, displayedLayout.bottom);
        }
        return coordinator.isBitmapInsideViewport(displayed.turn.latitude, displayed.turn.longitude,
                displayedWidth, displayedHeight,
                displayedLayout == null ? displayed.texture.anchorX : displayedLayout.anchorX(),
                displayedLayout == null ? displayed.texture.anchorY : displayedLayout.anchorY());
    }

    String presentation() {
        if (displayed != null) return "route";
        return loading != null ? "loading" : "absent";
    }

    static int effectiveScale(PrimaryTurnSample sample, int requested,
                              MapOverlayPlacementCoordinator coordinator, LaneGuidanceAppearance appearance) {
        if (sample == null || sample.texture.artwork == null) return requested;
        CombinedLaneArtwork artwork = sample.texture.artwork;
        float scale = TurnBalloonLayout.fitScale(artwork.bodyWidth(appearance), artwork.bodyHeight(appearance),
                coordinator.viewportWidth(), coordinator.viewportHeight(), requested / 100f);
        return Math.max(1, Math.min(requested, (int)Math.floor(scale * 100f)));
    }

    private Choice layout(PrimaryTurnSample sample, int scale,
                                     MapOverlayPlacementCoordinator coordinator, LaneGuidanceAppearance appearance) {
        CombinedLaneArtwork artwork = sample.texture.artwork;
        if (artwork == null) {
            StockTurnTextures.Texture texture = sample.texture;
            MapOverlayPlacementCoordinator.Footprint footprint =
                    new MapOverlayPlacementCoordinator.Footprint("FIXED",
                            Math.max(1, Math.round(texture.bitmap.getWidth() * scale / 100f)),
                            Math.max(1, Math.round(texture.bitmap.getHeight() * scale / 100f)),
                            texture.anchorX, texture.anchorY);
            boolean accepted = coordinator.reserveExactIfClear(OWNER, "selection",
                    sample.turn.latitude, sample.turn.longitude, footprint);
            placementReason = coordinator.lastOptionalFailure();
            coordinator.clearReservation(OWNER, "selection");
            return accepted ? new Choice(null, footprint) : null;
        }
        int w = Math.max(1, Math.round(artwork.bodyWidth(appearance) * scale / 100f));
        int h = Math.max(1, Math.round(artwork.bodyHeight(appearance) * scale / 100f));
        int gap = Math.max(3, Math.round(8f * scale / 100f));
        ArrayList<MapOverlayPlacementCoordinator.Footprint> footprints = new ArrayList<>();
        for (String side : MapOverlayPlacementCoordinator.placementLegNames()) {
            for (int variant = 0; variant < 3; variant++) {
                TurnBalloonLayout l = new TurnBalloonLayout(w, h, gap, side, variant);
                footprints.add(new MapOverlayPlacementCoordinator.Footprint(side, l.width, l.height,
                        l.anchorX(), l.anchorY(), new RectF(l.left, l.top, l.right, l.bottom), variant));
            }
        }
        NavigatorStatePublisher.RouteTurnFrame t = sample.turn;
        MapOverlayPlacementCoordinator.Placement previous = displayedLayout == null ? null
                : new MapOverlayPlacementCoordinator.Placement(displayedLayout.anchorX(),
                        displayedLayout.anchorY(), displayedLayout.side, displayedLayout.variant);
        MapOverlayPlacementCoordinator.Placement p = coordinator.reserveIfClear(OWNER, "selection",
                t.latitude, t.longitude, w, h, true, t.routeSegmentIndex,
                t.routeSegmentPosition, previous, footprints, true);
        placementReason = coordinator.lastOptionalFailure();
        coordinator.clearReservation(OWNER, "selection");
        if (p == null) return null;
        for (MapOverlayPlacementCoordinator.Footprint footprint : footprints) {
            if (footprint.legName.equals(p.legName) && footprint.variant == p.variant) {
                return new Choice(new TurnBalloonLayout(w, h, gap, p.legName, p.variant), footprint);
            }
        }
        return null;
    }

    private static final class Choice {
        final TurnBalloonLayout layout;
        final MapOverlayPlacementCoordinator.Footprint footprint;
        Choice(TurnBalloonLayout layout, MapOverlayPlacementCoordinator.Footprint footprint) {
            this.layout = layout;
            this.footprint = footprint;
        }
    }

    private static Object point(PrimaryTurnSample sample) throws Exception {
        return Class.forName("com.yandex.mapkit.geometry.Point")
                .getConstructor(double.class, double.class)
                .newInstance(sample.turn.latitude, sample.turn.longitude);
    }

    static boolean isCurrent(PrimaryTurnSample sample, long routeEpoch, boolean active, long now, long maxAge) {
        return active && sample != null && sample.routeEpoch == routeEpoch && sample.sampledAt > 0L
                && now >= sample.sampledAt && now - sample.sampledAt < maxAge;
    }

    /** Invalid data is withdrawn immediately, even when the shared placement pass is throttled.
     * This path never selects a slot or publishes an uploaded image. */
    void withdrawInvalid(Object collection, PrimaryTurnSample current,
                         MapOverlayPlacementCoordinator coordinator) {
        long now = SystemClock.elapsedRealtime();
        if (current == null || !isCurrent(current, current.routeEpoch, true, now, PrimaryTurnSample.FRESH_MS)) {
            clear(collection, coordinator);
            return;
        }
        if (sameSource(displayed, current) && displayed.texture == current.texture) displayed = current;
        if (displayed != null && (!sameSource(displayed, current)
                || !isCurrent(displayed, current.routeEpoch, true, now, PrimaryTurnSample.FRESH_MS)))
            clearDisplayed(collection, coordinator);
        if (sameSource(loadingSample, current) && loadingSample.texture == current.texture) loadingSample = current;
        if (loadingSample != null && (!sameSource(loadingSample, current)
                || !isCurrent(loadingSample, current.routeEpoch, true, now, PrimaryTurnSample.FRESH_MS)))
            clearLoading(collection, coordinator);
    }

    long nextEvidenceExpiryElapsedMs() {
        long next = Long.MAX_VALUE;
        if (displayed != null) next = Math.min(next, displayed.sampledAt + PrimaryTurnSample.FRESH_MS);
        if (loadingSample != null) next = Math.min(next, loadingSample.sampledAt + PrimaryTurnSample.FRESH_MS);
        return next == Long.MAX_VALUE ? -1L : next;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    void show(Object collection, PrimaryTurnSample sample, int scale, float zIndex,
              MapOverlayPlacementCoordinator coordinator, LaneGuidanceAppearance appearance, Runnable ready) throws Exception {
        StockTurnTextures.Texture texture = sample.texture;
        NavigatorStatePublisher.RouteTurnFrame turn = sample.turn;
        if (!turn.hasContent() || texture.bitmap == null || texture.bitmap.isRecycled()
                || !normalized(texture.anchorX) || !normalized(texture.anchorY))
            throw new IllegalArgumentException("Invalid primary maneuver artwork or anchor");
        if (!isCurrent(sample, sample.routeEpoch, true,
                SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS)) {
            clear(collection, coordinator);
            placementReason = "source_expired";
            return;
        }

        // The old image may survive a metre revision only while its own evidence and exact
        // footprint remain valid in this destination's current complete placement pass.
        if (sameSource(displayed, sample) && displayed.texture == texture) displayed = sample;
        if (displayed != null && (!sameSource(displayed, sample)
                || !isCurrent(displayed, sample.routeEpoch, true,
                        SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS)
                || !reserveIfClear(coordinator, displayed, displayedReservation, displayedFootprint))) {
            clearDisplayed(collection, coordinator);
        }
        if (loadingSample != null) {
            if (sameSource(loadingSample, sample) && loadingSample.texture == texture) loadingSample = sample;
            boolean compatible = sameSource(loadingSample, sample)
                    && loadingScale == scale && loadingZ == zIndex && appearance.same(loadingStyle)
                    && isCurrent(loadingSample, sample.routeEpoch, true,
                            SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS);
            if (!compatible || !reserveIfClear(coordinator, loadingSample,
                    loadingReservation, loadingFootprint)) {
                clearLoading(collection, coordinator);
            } else if (loadingReady) {
                // GPU completion only marks readiness. Publication is admitted here, after
                // the renderer has rebuilt fixed obstacles and revalidated the actual body.
                invoke(loading, "setVisible", new Class<?>[]{boolean.class}, true);
                clearDisplayed(collection, coordinator);
                placemark = loading;
                displayed = loadingSample;
                displayedStyle = loadingStyle;
                displayedScale = loadingScale;
                displayedZ = loadingZ;
                displayedLayout = loadingLayout;
                displayedFootprint = loadingFootprint;
                displayedReservation = loadingReservation;
                displayedWidth = displayedFootprint.width;
                displayedHeight = displayedFootprint.height;
                resetLoading();
            } else {
                // Different pixels do not renew the old image's evidence timestamp. Keeping
                // this bounded upload and its reservation prevents metre updates starving it.
                return;
            }
        }
        Choice choice = layout(sample, scale, coordinator, appearance);
        if (choice == null) return; // The app's existing fixed card remains the fallback.
        TurnBalloonLayout nextLayout = choice.layout;
        Object nextPoint = point(sample);

        if (displayed != null && displayed.routeEpoch == sample.routeEpoch
                && displayed.turn.id.equals(turn.id) && displayed.turn.latitude == turn.latitude
                && displayed.turn.longitude == turn.longitude && displayed.texture == texture
                && displayedScale == scale && displayedZ == zIndex
                && appearance.same(displayedStyle)
                && (nextLayout == null ? displayedLayout == null : nextLayout.sameImage(displayedLayout))) {
            clearLoading(collection, coordinator);
            displayed = sample;
            invoke(placemark, "setGeometry", new Class<?>[]{Class.forName("com.yandex.mapkit.geometry.Point")}, nextPoint);
            reserve(coordinator);
            return;
        }
        clearLoading(collection, coordinator);
        Class<?> pointClass = Class.forName("com.yandex.mapkit.geometry.Point");
        Class<?> styleClass = Class.forName("com.yandex.mapkit.map.IconStyle");
        Class<?> imageClass = Class.forName("com.yandex.runtime.image.ImageProvider");
        Class<?> rotation = Class.forName("com.yandex.mapkit.map.RotationType");
        Object style = styleClass.getConstructor().newInstance();
        invoke(style, "setAnchor", new Class<?>[]{PointF.class}, nextLayout == null
                ? new PointF(texture.anchorX, texture.anchorY)
                : new PointF(nextLayout.anchorX(), nextLayout.anchorY()));
        invoke(style, "setRotationType", new Class<?>[]{rotation}, Enum.valueOf((Class) rotation, "NO_ROTATION"));
        invoke(style, "setScale", new Class<?>[]{Float.class}, texture.artwork == null ? scale / 100f : 1f);
        invoke(style, "setFlat", new Class<?>[]{Boolean.class}, false);
        invoke(style, "setZIndex", new Class<?>[]{Float.class}, zIndex);
        Bitmap bitmap = texture.artwork == null ? texture.bitmap
                : texture.artwork.renderPlaced(appearance, scale / 100f, nextLayout);
        Object provider = imageClass.getMethod("fromBitmap", Bitmap.class).invoke(null, bitmap);
        Class<?> callbackClass = Class.forName("com.yandex.mapkit.map.Callback");
        Object candidate = invoke(collection, "addEmptyPlacemark", new Class<?>[]{pointClass}, nextPoint);
        try { MapObjectLayerFactory.hideUntilTextured(candidate); }
        catch (Exception failure) { remove(collection, candidate); throw failure; }
        loading = candidate;
        loadingSample = sample;
        loadingStyle = appearance;
        loadingScale = scale;
        loadingZ = zIndex;
        loadingLayout = nextLayout;
        loadingFootprint = choice.footprint;
        loadingReservation = turn.id + "/image/" + (++nextReservation);
        loadingReady = false;
        coordinator.reserveExact(OWNER, loadingReservation, turn.latitude, turn.longitude, loadingFootprint);
        loadingCallback = Proxy.newProxyInstance(callbackClass.getClassLoader(), new Class<?>[]{callbackClass},
                (proxy, method, args) -> {
                    if (method.getName().equals("onTaskFinished")) {
                        if (loading != candidate) return null;
                        if (!isCurrent(loadingSample, sample.routeEpoch, true,
                                SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS)) {
                            clearLoading(collection, coordinator);
                            ready.run();
                            return null;
                        }
                        loadingReady = true;
                        ready.run();
                        return null;
                    }
                    if (method.getName().equals("hashCode")) return System.identityHashCode(proxy);
                    if (method.getName().equals("equals")) return proxy == args[0];
                    if (method.getName().equals("toString")) return "NatroTurnTextureReady";
                    return null;
                });
        try {
            invoke(candidate, "setIcon", new Class<?>[]{imageClass, styleClass, callbackClass}, provider, style, loadingCallback);
        } catch (Exception failure) {
            if (loading == candidate) clearLoading(collection, coordinator);
            else remove(collection, candidate);
            throw failure;
        }
    }

    boolean replaces(NavigatorStatePublisher.LaneGuidanceFrame lane) {
        if (displayed == null || !displayed.texture.combined) return false;
        NavigatorStatePublisher.RouteTurnFrame turn = displayed.turn;
        if (turn.routeSegmentIndex < 0 || lane.routeSegmentIndex < 0
                || !normalized(turn.routeSegmentPosition) || !normalized(lane.routeSegmentPosition))
            return false;
        // Segment i at 1.0 and segment i+1 at 0.0 denote the same vertex. Coordinate equality
        // alone is ambiguous on self-crossings, parallel carriageways and repeated route legs.
        return Math.abs((turn.routeSegmentIndex - (long) lane.routeSegmentIndex)
                + turn.routeSegmentPosition - lane.routeSegmentPosition) <= 1e-6
                && Math.abs(turn.latitude - lane.latitude) <= 1e-6
                && Math.abs(turn.longitude - lane.longitude) <= 1e-6;
    }

    void reserve(MapOverlayPlacementCoordinator coordinator) {
        // Preserve both the visible image and the hidden, bounded upload. In particular a
        // loading-only owner must not lose its selected body at the end of Lane.relayout().
        reserve(coordinator, displayed, displayedReservation, displayedFootprint);
        reserve(coordinator, loadingSample, loadingReservation, loadingFootprint);
    }

    private static void reserve(MapOverlayPlacementCoordinator coordinator, PrimaryTurnSample sample,
                                String key, MapOverlayPlacementCoordinator.Footprint footprint) {
        if (sample != null && key != null && footprint != null) {
            coordinator.reserveExact(OWNER, key, sample.turn.latitude, sample.turn.longitude, footprint);
        }
    }

    private static boolean reserveIfClear(MapOverlayPlacementCoordinator coordinator,
                                         PrimaryTurnSample sample, String key,
                                         MapOverlayPlacementCoordinator.Footprint footprint) {
        return sample != null && key != null && footprint != null
                && coordinator.reserveExactIfClear(OWNER, key, sample.turn.latitude,
                        sample.turn.longitude, footprint);
    }

    private static boolean sameSource(PrimaryTurnSample first, PrimaryTurnSample second) {
        return first != null && second != null && first.routeEpoch == second.routeEpoch
                && first.turn.id.equals(second.turn.id)
                && first.turn.action.equals(second.turn.action)
                && first.turn.routeSegmentIndex == second.turn.routeSegmentIndex
                && first.turn.routeSegmentPosition == second.turn.routeSegmentPosition
                && first.turn.latitude == second.turn.latitude && first.turn.longitude == second.turn.longitude
                && first.texture.source == second.texture.source;
    }

    private void resetLoading() {
        loading = null;
        loadingSample = null;
        loadingCallback = null;
        loadingLayout = null;
        loadingFootprint = null;
        loadingReservation = null;
        loadingReady = false;
    }

    private void clearLoading(Object collection, MapOverlayPlacementCoordinator coordinator) {
        remove(collection, loading);
        if (loadingReservation != null) coordinator.clearReservation(OWNER, loadingReservation);
        resetLoading();
    }

    private void clearDisplayed(Object collection, MapOverlayPlacementCoordinator coordinator) {
        remove(collection, placemark);
        if (displayedReservation != null) coordinator.clearReservation(OWNER, displayedReservation);
        placemark = null;
        displayed = null;
        displayedLayout = null;
        displayedFootprint = null;
        displayedReservation = null;
    }

    void clear(Object collection, MapOverlayPlacementCoordinator coordinator) {
        clearLoading(collection, coordinator);
        clearDisplayed(collection, coordinator);
        coordinator.clearOwner(OWNER);
    }

    static void remove(Object collection, Object placemark) {
        if (placemark == null || collection == null) return;
        try { invoke(placemark, "setVisible", new Class<?>[]{boolean.class}, false); }
        catch (Exception invalidated) { /* The map may already have been destroyed. */ }
        try { invoke(collection, "remove", new Class<?>[]{Class.forName("com.yandex.mapkit.map.MapObject")}, placemark); }
        catch (Exception invalidated) { /* Collection cleanup on map destruction is sufficient. */ }
    }

    private static boolean normalized(double n) { return n >= 0d && n <= 1d; }

    private static Object invoke(Object target, String name, Class<?>[] types, Object... args)
            throws Exception {
        return ReflectMethods.publicMethod(target.getClass(), name, types).invoke(target, args);
    }
}
