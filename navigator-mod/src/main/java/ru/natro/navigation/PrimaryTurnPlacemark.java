/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.graphics.Bitmap;
import android.graphics.PointF;
import android.graphics.RectF;
import android.os.SystemClock;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Owns one published maneuver and its bounded texture pipeline on one destination map. */
final class PrimaryTurnPlacemark {
    private static final String OWNER = "primary_turn";
    private static final long STABLE_ROOM_MS = 400L;
    private static final double MAX_ROUTE_METERS = 800d, MIN_ENTRY_METERS = 20d;
    private static final double MIN_NEW_TURN_METERS = 10d;
    // Source restarts and loss of a slot must not make an old turn new again.
    private final HashSet<String> receivedTurns = new HashSet<>();
    private long receivedEpoch;
    private PrimaryTurnSample newCloseTurn;
    // HUD only. A first layout already under way may finish across 20 m.
    // Any gap disarms it. A different free slot must earn 400 ms of its own.
    private PrimaryTurnSample firstApproach;
    private long firstSlotSince;
    private MapOverlayPlacementCoordinator.Footprint closeSlot;
    private FactoryTurnRenderer factory;
    private boolean nightMode;
    private PrimaryTurnSample approach;
    private long stableSince = -1L, uploadStarted;
    private long preparedMs, preparedGeometry;
    private long roomCheckAt = -1L;
    private boolean entered, followingRoom, requestedEarlyPass;

    private boolean waitingForRelocation, pendingMove;
    private long lastRelocationPass = -1L;

    // A first image can be ready a full update interval before the next
    // pass. Spend at most one early pass on it, only after admission. A
    // relocation of an already visible sign can finish even inside 20 m.
    // Never publish from a callback or accelerate routine metre updates.
    boolean consumeFollowingReady() {
        if (refresh != null && refresh.readyAt >= 0L && entered) {
            if (lastRelocationPass >= 0L && refresh.readyAt - lastRelocationPass < 200L) return false;
            lastRelocationPass = refresh.readyAt;
            return true;
        }
        if (!loadingReady || (roomCheckAt >= 0L && SystemClock.elapsedRealtime() < roomCheckAt))
            return false;
        if (!entered && !requestedEarlyPass
                && (followingRoom || newCloseTurn != null || crossingEntry()
                || (firstHudUpload && stableSince >= 0L && uploadStarted - stableSince >= STABLE_ROOM_MS
                && fromFactory(loadingSample) && isCurrent(loadingSample, loadingSample.routeEpoch,
                        true, SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS)))) {
            requestedEarlyPass = true;
            return true;
        }
        long clock = SystemClock.elapsedRealtime();
        boolean urgent = fromFactory(loadingSample) && entered && (clock - uploadStarted >= SLOW_UPLOAD_MS
                || (displayed != null && displayed.sampledAt + PrimaryTurnSample.FRESH_MS - clock <= 200L));
        if ((!waitingForRelocation && !pendingMove && !urgent) || !entered || !fromFactory(loadingSample))
            return false;
        waitingForRelocation = pendingMove = false;
        long now = SystemClock.elapsedRealtime();
        // Even a synchronous callback and repeatedly changing obstacles cannot
        // generate a chain of zero-delay passes.
        if ((lastRelocationPass >= 0 && now - lastRelocationPass < 200L)
                || now - uploadStarted >= PrimaryTurnSample.FRESH_MS
                || !isCurrent(loadingSample, loadingSample.routeEpoch, true, now, PrimaryTurnSample.FRESH_MS)
                || (displayed == null
                    && ((FactoryTurnArtwork) loadingSample.texture.provider).meters < MIN_ENTRY_METERS))
            return false;
        lastRelocationPass = now;
        return true;
    }
    // The next distance can be rasterized while an older icon is waiting on the GPU.
    // This second hidden pin has no visibility or reservation rights of its own.
    // It is bounded to one newer image of the very same slot and structure.
    private static final long SLOW_UPLOAD_MS = 600L;
    private static final class Refresh {
        final Object pin;
        final PrimaryTurnSample sample;
        final MapOverlayPlacementCoordinator.Footprint footprint;
        final long started;
        Object callback;
        long readyAt = -1L;
        Refresh(Object pin, PrimaryTurnSample sample, MapOverlayPlacementCoordinator.Footprint footprint) {
            this.pin = pin;
            this.sample = sample;
            this.footprint = footprint;
            started = SystemClock.elapsedRealtime();
        }
    }
    private Refresh refresh;
    private StockTurnTextures.Texture failedRefreshTexture;

    private void clearRefresh(Object collection) {
        Refresh old = refresh;
        refresh = null;
        if (old != null) remove(collection, old.pin);
    }

    // Promote into the normal upload state. Even a completed upload must pass
    // the same exact reservation, route and expiry checks as a cold icon.
    private void promoteRefresh(Object collection, MapOverlayPlacementCoordinator coordinator) {
        Refresh next = refresh;
        refresh = null;
        Object old = loading;
        if (loadingReservation != null) coordinator.clearReservation(OWNER, loadingReservation);
        loading = next.pin;
        loadingSample = next.sample;
        loadingFootprint = next.footprint;
        loadingCallback = next.callback;
        uploadStarted = next.started;
        loadingReady = next.readyAt >= 0;
        loadingReadyAt = next.readyAt;
        loadingReservation = next.sample.turn.id + "/image/" + (++nextReservation);
        pendingMove = firstHudUpload = false;
        remove(collection, old);
    }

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
    private boolean loadingReady, firstHudUpload;
    private String placementReason = "none";
    private String lastWithdrawal = "none";
    private String conflictDetail = "";
    private long loadingReadyAt, lastUploadMs = -1, lastCallbackMs = -1, lastLayoutWaitMs = -1;

    String placementReason() { return placementReason; }

    void setFactory(FactoryTurnRenderer renderer, boolean night) {
        factory = renderer;
        nightMode = night;
    }

    private static boolean fromFactory(PrimaryTurnSample sample) {
        return sample != null && sample.texture.provider instanceof FactoryTurnArtwork;
    }

    boolean replacesCard(PrimaryTurnSample current, MapOverlayPlacementCoordinator coordinator) {
        if (!sameSource(current, displayed) || placemark == null
                || !isCurrent(displayed, current.routeEpoch, true,
                        SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS)) return false;
        if (fromFactory(displayed)) {
            if (!entered || ((FactoryTurnArtwork) current.texture.provider).meters > MAX_ROUTE_METERS)
                return false;
            return routeClear(coordinator, displayed, displayedFootprint)
                    && coordinator.stillClear(OWNER, displayed.turn.latitude, displayed.turn.longitude,
                            displayedFootprint, displayed.texture.combined);
        }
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

    boolean displayedEnabled(boolean lanes, boolean turns) {
        return displayed == null || (displayed.texture.combined ? lanes : turns);
    }

    private static boolean sameSlot(MapOverlayPlacementCoordinator.Footprint a,
                                    MapOverlayPlacementCoordinator.Footprint b) {
        return a != null && b != null && a.variant == b.variant && a.legName.equals(b.legName);
    }

    /** Stable fields only: metre updates must not generate a log line each. */
    String transitionState(PrimaryTurnSample current) {
        String kind = displayed == null ? "none" : displayed.texture.combined ? "lanes" : "turn";
        boolean changing = sameSource(displayed, current) && !sameStructure(displayed, current);
        return "; sign=" + kind + "; structure_pending=" + changing
                + "; leg_variant=" + (displayedFootprint == null ? -1 : displayedFootprint.variant)
                + "; leg=" + (displayedFootprint == null ? "none" : displayedFootprint.legName)
                + "; tail_mask_rows=" + (displayedFootprint == null ? 0 : displayedFootprint.maskedRows)
                + "; side_mask_x=" + (displayedFootprint == null ? 0 : displayedFootprint.sideEdge)
                + "; reposition_pending=" + (displayed != null && loading != null
                        && !sameSlot(displayedFootprint, loadingFootprint))
                + (failedRefreshTexture == null ? "" : "; refresh_failed=true")
                + "; following_room=" + followingRoom
                + "; last_withdrawal=" + lastWithdrawal;
    }

    String progress(PrimaryTurnSample current) {
        long now = SystemClock.elapsedRealtime();
        MapOverlayPlacementCoordinator.Footprint image = displayed != null ? displayedFootprint : loadingFootprint;
        return "; meters=" + (fromFactory(current)
                ? Math.round(((FactoryTurnArtwork) current.texture.provider).meters) : -1)
                + "; image_age_ms=" + (displayed == null ? -1 : now - displayed.sampledAt)
                + "; upload_age_ms=" + (loading == null ? -1 : now - uploadStarted)
                + "; prepared_room_ms=" + preparedMs
                + "; refresh_age_ms=" + (refresh == null ? -1 : now - refresh.started)
                + "; last_upload_ms=" + lastUploadMs
                + "; last_icon_callback_ms=" + lastCallbackMs
                + "; last_ready_to_publish_ms=" + lastLayoutWaitMs
                + (image == null ? "" : "; raster_px=" + image.width + "," + image.height)
                // Progress is appended only after the stable transition-state filter.
                + (displayed == null && (loading != null || "late_entry".equals(placementReason))
                    && "image_conflict".equals(lastWithdrawal)
                    ? conflictDetail : "");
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

    /**
     * Entry requires a continuous window of free space on this map. Keep an admitted leg
     * until it conflicts or is approaching a moving obstacle. Re-score measured native legs.
     * The selected position remains provisional until the hidden upload is revalidated.
     */
    private Choice factoryLayout(PrimaryTurnSample sample, int scale,
                                 MapOverlayPlacementCoordinator coordinator,
                                 LaneGuidanceAppearance appearance) throws Exception {
        FactoryTurnArtwork input = (FactoryTurnArtwork) sample.texture.provider;
        NavigatorStatePublisher.RouteTurnFrame turn = sample.turn;
        if (factory == null || !Double.isFinite(input.meters) || input.meters < 0d
                || input.meters > MAX_ROUTE_METERS
                || !coordinator.isPointInsideViewport(turn.latitude, turn.longitude)) {
            placementReason = "outside_approach";
            return null;
        }
        if (!entered && input.meters < MIN_ENTRY_METERS && newCloseTurn == null && !crossingEntry()) {
            placementReason = "late_entry";
            return null;
        }
        List<MapOverlayPlacementCoordinator.Footprint> candidates =
                factory.prepare(input, sample.texture.combined, nightMode, appearance, scale, coordinator);
        MapOverlayPlacementCoordinator.Footprint previous = loadingFootprint != null
                ? loadingFootprint : displayedFootprint;
        // Before the first upload, try the measured close slot again. A newly
        // free alternative must not by itself restart the 400 ms timer.
        if (previous == null && (newCloseTurn != null || crossingEntry())) previous = closeSlot;
        boolean wideLanes = sample.texture.combined
                && coordinator.viewportWidth() >= 2 * coordinator.viewportHeight();
        boolean sideStrip = wideLanes || (coordinator.isHud()
                && coordinator.viewportWidth() >= 2 * coordinator.viewportHeight());
        if (previous != null && previous.variant >= 10) {
            boolean supported = previous.sideRise() != 0 ? sideStrip : wideLanes;
            if (!supported || (previous.cursorSide() && !wideLanes)
                    || (previous.farSide() && (!wideLanes || !coordinator.isHud()))) previous = null;
        }
        MapOverlayPlacementCoordinator.TurnPlan plan = coordinator.new TurnPlan(OWNER,
                turn.latitude, turn.longitude, turn.routeSegmentIndex, turn.routeSegmentPosition,
                previous, SystemClock.elapsedRealtime());
        plan.continuingVisibleTurn = displayed != null && entered && sameStructure(displayed, sample);
        if (approach == null && newCloseTurn != null)
            plan.preferFollowingRoom(sample.routeEpoch, turn.action, SystemClock.elapsedRealtime(),
                    STABLE_ROOM_MS, sample.texture.combined);
        if (!entered || sample.texture.combined) {
            String failure = plan.entryFailure(input.meters, sample.texture.combined, candidates);
            if (failure != null) {
                placementReason = failure;
                return null;
            }
        }
        int priorVariant = previous == null ? 0 : previous.variant;
        List<MapOverlayPlacementCoordinator.Footprint> extended = null;
        List<MapOverlayPlacementCoordinator.Footprint> sides = null;
        List<MapOverlayPlacementCoordinator.Footprint> outer = null;
        List<MapOverlayPlacementCoordinator.Footprint> farSide = null;
        List<MapOverlayPlacementCoordinator.Footprint> prior;
        if (previous != null && previous.shiftedCentre()) {
            extended = alternateLegs(coordinator, 1);
            prior = new ArrayList<>(1);
            for (MapOverlayPlacementCoordinator.Footprint f : extended) {
                MapOverlayPlacementCoordinator.Footprint kept = f.repeatCentre(previous);
                if (kept != null) prior.add(kept);
            }
        } else if (previous != null && previous.farSide()) {
            farSide = alternateLegs(coordinator, 11);
            prior = plan.repeatFarSide(farSide);
        } else if (previous != null && previous.cursorSide()) {
            outer = alternateLegs(coordinator, 3);
            prior = plan.cursorSides(outer);
        } else if (previous != null && previous.sideRise() != 0) {
            int sourceVariant = previous.nativeCorner.variant;
            List<MapOverlayPlacementCoordinator.Footprint> base = alternateLegs(coordinator, sourceVariant);
            if (sourceVariant == 3) outer = base;
            else sides = base;
            prior = new ArrayList<>(1);
            for (MapOverlayPlacementCoordinator.Footprint f : base) {
                if (!previous.legName.equals(f.legName)) continue;
                MapOverlayPlacementCoordinator.Footprint kept = f.tiltSide(previous.sideRise());
                if (kept != null) prior.add(kept);
            }
        } else prior = priorVariant == 0
                ? candidates : priorVariant >= 12 ? raisedCorners(candidates, priorVariant, coordinator.viewportHeight())
                : alternateLegs(coordinator, priorVariant);
        if (previous != null) {
            for (MapOverlayPlacementCoordinator.Footprint f : prior) {
                if (sameSlot(f, previous) && plan.keep(f)) break;
            }
        }
        if (plan.needsAlternative()) plan.consider(candidates);
        for (int variant = 1; variant <= 3 && plan.needsAlternative(); variant++) {
            // The fourth length is lazy. Do not create a texture to improve a margin
            // or if even the shortest leg clips the viewport in every direction.
            if (variant == 3 && !plan.needsOuterLeg()) break;
            List<MapOverlayPlacementCoordinator.Footprint> measured;
            if (variant == priorVariant) measured = prior;
            else if (variant == 1 && extended != null) measured = extended;
            else if (variant == 3 && outer != null) measured = outer;
            else if (variant == 2 && sides != null) measured = sides;
            else measured = alternateLegs(coordinator, variant);
            if (variant == 1) extended = measured;
            if (variant == 2) sides = measured;
            if (variant == 3) outer = measured;
            plan.consider(measured);
        }
        // Keep a still-clear fractional slot eligible during a predicted conflict.
        // Otherwise the prediction filter below can drop the *current* image
        // before a safe replacement exists. Actual collisions are still vetoed.
        if (priorVariant >= 4 && plan.needsOuterLeg()) plan.consider(prior);
        // A predicted fit can be invalid after the SDK rounds its real geometry.
        // Continue to the next viable candidate, never to an unmeasured placement.
        for (int variant = 4; variant <= 9 && plan.needsIntermediateLeg(); variant++) {
            if (variant != priorVariant && plan.mayFitIntermediate(candidates, outer, variant))
                plan.consider(alternateLegs(coordinator, variant));
        }
        // A nearby camera can stop just beyond the longest ordinary side leg.
        // Only probe these lengths on a wide map for a combined lane sign.
        if (wideLanes) {
            for (int variant = 10; variant <= 11 && plan.needsOuterLeg(); variant++) {
                if (variant != priorVariant && plan.mayFitIntermediate(candidates, outer, variant)) {
                    List<MapOverlayPlacementCoordinator.Footprint> measured = alternateLegs(coordinator, variant);
                    if (variant == 11) farSide = measured;
                    plan.consider(measured);
                }
            }
            // A destination on one side and a route event on the other can
            // leave a taller than wide gap. Prefer every native option first.
            for (int variant = 12; variant <= 15 && plan.needsRaisedCorner(); variant++)
                if (variant != priorVariant)
                    plan.consider(raisedCorners(candidates, variant, coordinator.viewportHeight()));
        }
        if (sideStrip) plan.considerSideStrip(sides);
        // The original raised-corner guard can reach 8 px beyond the tip,
        // colliding only with the cursor margin. Keep every existing position
        // first. On a wide HUD with lanes, also try accurately masked tails.
        if (wideLanes && coordinator.isHud()) {
            for (int variant = MapOverlayPlacementCoordinator.Footprint.FIRST_TIP_MASK;
                    variant <= MapOverlayPlacementCoordinator.Footprint.LAST_TIP_MASK
                            && plan.needsRaisedCorner(); variant++) {
                if (variant != priorVariant)
                    plan.consider(raisedCorners(candidates, variant, coordinator.viewportHeight()));
            }
            // A clipped side can be lifted even if all of the short stock
            // positions were outside the viewport and the outer pair was skipped.
            if (priorVariant != MapOverlayPlacementCoordinator.Footprint.CURSOR_SIDE && plan.needsCursorSide()) {
                if (outer == null) outer = alternateLegs(coordinator, 3);
                plan.consider(plan.cursorSides(outer));
            }
        }
        // Only when every earlier slot failed, reuse the measured fourth side pair.
        // No extra factory invocation, weaker collision check or change of scale.
        if (sideStrip && outer != null) plan.considerOuterSideStrip(outer);
        if (wideLanes && coordinator.isHud()) plan.considerCentreStrip(extended);
        if (wideLanes && coordinator.isHud()) plan.considerCursorStrip(outer);
        if (wideLanes && plan.needsSignalCorridor()) {
            if (farSide == null) farSide = alternateLegs(coordinator, 11);
            plan.considerSignalCorridor(farSide);
        }
        MapOverlayPlacementCoordinator.Footprint selected = plan.finish(displayed != null);
        placementReason = coordinator.lastOptionalFailure();
        return selected == null ? null : new Choice(null, selected);
    }

    private static List<MapOverlayPlacementCoordinator.Footprint> raisedCorners(
            List<MapOverlayPlacementCoordinator.Footprint> candidates, int variant, int height) {
        List<MapOverlayPlacementCoordinator.Footprint> result = new ArrayList<>(2);
        for (MapOverlayPlacementCoordinator.Footprint candidate : candidates) {
            MapOverlayPlacementCoordinator.Footprint raised = candidate.raisedCorner(variant, height);
            if (raised != null) result.add(raised);
        }
        return result;
    }

    private List<MapOverlayPlacementCoordinator.Footprint> alternateLegs(
            MapOverlayPlacementCoordinator coordinator, int variant) {
        try {
            switch (variant) {
                case 1: return factory.prepareExtended(coordinator);
                case 2: return factory.prepareFar(coordinator);
                case 3: return factory.prepareOuter(coordinator);
                case 4: case 5: case 6: case 7: case 8: case 9: case 10: case 11:
                    return factory.prepareIntermediate(coordinator, variant);
                default: return java.util.Collections.emptyList();
            }
        } catch (Exception | LinkageError unsupported) {
            return java.util.Collections.emptyList();
        }
    }

    private void resetApproach() {
        preparedMs = 0L;
        roomCheckAt = -1L;
        approach = null;
        firstApproach = null;
        newCloseTurn = null;
        closeSlot = null;
        stableSince = -1L;
        entered = false;
        followingRoom = requestedEarlyPass = false;
        if (factory != null) factory.reset();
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

    private boolean crossingEntry() {
        return firstApproach != null && closeSlot != null
                && ((FactoryTurnArtwork) firstApproach.texture.provider).meters < MIN_ENTRY_METERS;
    }

    // Receipt can precede the shared layout by 200 ms. A 21 m sample followed
    // by an 18 m sample without a measured slot must not open a new entry.
    private void recordReceipt(PrimaryTurnSample sample, MapOverlayPlacementCoordinator coordinator) {
        if (receivedEpoch != sample.routeEpoch) {
            receivedTurns.clear();
            receivedEpoch = sample.routeEpoch;
            newCloseTurn = null;
        }
        double meters = ((FactoryTurnArtwork) sample.texture.provider).meters;
        boolean first = receivedTurns.add(sample.turn.id);
        if (first) {
            firstApproach = coordinator.isHud() && meters >= MIN_ENTRY_METERS ? sample : null;
            closeSlot = null;
        } else if (firstApproach != null) {
            // An accelerated following turn can rely on historical projections above
            // 20 m. Only its actual, uninterrupted 400 ms qualify across the boundary.
            long now = SystemClock.elapsedRealtime();
            boolean measured = closeSlot != null && stableSince >= 0L
                    && (!followingRoom || now - firstSlotSince >= STABLE_ROOM_MS);
            firstApproach = isCurrent(firstApproach, sample.routeEpoch, true, now, PrimaryTurnSample.FRESH_MS)
                    && sameStructure(firstApproach, sample) && meters >= MIN_NEW_TURN_METERS
                    && (meters >= MIN_ENTRY_METERS || measured) ? sample : null;
        }
        if (meters < MIN_NEW_TURN_METERS || meters >= MIN_ENTRY_METERS) newCloseTurn = null;
        else if (first || sameSource(newCloseTurn, sample)) newCloseTurn = sample;
        else newCloseTurn = null;
    }

    /** Invalid data is withdrawn immediately, even when the shared placement pass is throttled.
     * This path never selects a slot or publishes an uploaded image. */
    void withdrawInvalid(Object collection, PrimaryTurnSample current,
                         MapOverlayPlacementCoordinator coordinator) {
        long now = SystemClock.elapsedRealtime();
        if (current == null || !isCurrent(current, current.routeEpoch, true, now, PrimaryTurnSample.FRESH_MS)) {
            boolean expired = current != null || (displayed != null
                    && !isCurrent(displayed, displayed.routeEpoch, true, now, PrimaryTurnSample.FRESH_MS));
            clear(collection, coordinator, expired ? "source_expired" : "no_source_confirmation");
            return;
        }
        if (fromFactory(current) && ((FactoryTurnArtwork) current.texture.provider).meters > MAX_ROUTE_METERS) {
            recordReceipt(current, coordinator);
            clear(collection, coordinator, "outside_approach");
            return;
        }
        if (approach != null && (!sameSource(approach, current)
                || !isCurrent(approach, current.routeEpoch, true, now, PrimaryTurnSample.FRESH_MS)))
            clear(collection, coordinator, sameSource(approach, current) ? "source_expired" : "source_changed");
        if (fromFactory(current)) recordReceipt(current, coordinator);
        if (sameSource(displayed, current) && displayed.texture == current.texture) displayed = current;
        if (displayed != null && (!sameSource(displayed, current)
                || !isCurrent(displayed, current.routeEpoch, true, now, PrimaryTurnSample.FRESH_MS)))
            withdrawDisplayed(collection, coordinator,
                    sameSource(displayed, current) ? "image_expired" : "source_changed");
        if (refresh != null) {
            if (!sameStructure(refresh.sample, current)
                    || !isCurrent(refresh.sample, current.routeEpoch, true, now, PrimaryTurnSample.FRESH_MS))
                clearRefresh(collection);
            else if (!isCurrent(loadingSample, current.routeEpoch, true, now, PrimaryTurnSample.FRESH_MS))
                promoteRefresh(collection, coordinator);
        }
        if (sameSource(loadingSample, current) && loadingSample.texture == current.texture) loadingSample = current;
        if (loadingSample != null && (!sameStructure(loadingSample, current)
                || (fromFactory(loadingSample) && now - uploadStarted >= PrimaryTurnSample.FRESH_MS)
                || !isCurrent(loadingSample, current.routeEpoch, true, now, PrimaryTurnSample.FRESH_MS)))
            clearLoading(collection, coordinator);
    }

    // A deadline can fall between measuring the last frame and posting its timer.
    // Keep it until delivered, then let the shared layout pass set the next one.
    void consumeRoomCheck(long now) {
        if (roomCheckAt <= now) roomCheckAt = -1L;
    }

    long nextEvidenceExpiryElapsedMs() {
        long next = Long.MAX_VALUE;
        if (displayed != null) next = Math.min(next, displayed.sampledAt + PrimaryTurnSample.FRESH_MS);
        if (refresh != null) next = Math.min(next, refresh.sample.sampledAt + PrimaryTurnSample.FRESH_MS);
        if (loadingSample != null) next = Math.min(next, loadingSample.sampledAt + PrimaryTurnSample.FRESH_MS);
        if (fromFactory(loadingSample)) next = Math.min(next, uploadStarted + PrimaryTurnSample.FRESH_MS);
        if (roomCheckAt >= 0L) next = Math.min(next, roomCheckAt);
        return next == Long.MAX_VALUE ? -1L : next;
    }

    void show(Object collection, PrimaryTurnSample sample, int scale, float zIndex,
              MapOverlayPlacementCoordinator coordinator, LaneGuidanceAppearance appearance, Runnable ready) throws Exception {
        roomCheckAt = -1L;
        StockTurnTextures.Texture texture = sample.texture;
        NavigatorStatePublisher.RouteTurnFrame turn = sample.turn;
        boolean nativeFactory = fromFactory(sample);
        if (!turn.hasContent() || (!nativeFactory && (texture.bitmap == null || texture.bitmap.isRecycled()
                || !normalized(texture.anchorX) || !normalized(texture.anchorY))))
            throw new IllegalArgumentException("Invalid primary maneuver artwork or anchor");
        if (!isCurrent(sample, sample.routeEpoch, true,
                SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS)) {
            clear(collection, coordinator, "source_expired");
            placementReason = "source_expired";
            return;
        }
        Choice choice = null;
        if (nativeFactory) {
            if (approach != null && (!sameSource(approach, sample)
                    || !isCurrent(approach, sample.routeEpoch, true,
                    SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS)))
                clear(collection, coordinator, sameSource(approach, sample) ? "source_expired" : "source_changed");
            boolean first = approach == null;
            double meters = ((FactoryTurnArtwork) texture.provider).meters;
            recordReceipt(sample, coordinator);
            choice = factoryLayout(sample, scale, coordinator, appearance);
            long now = SystemClock.elapsedRealtime();
            if (choice == null) firstApproach = null;
            if (firstApproach != null) {
                // Track exact-slot continuity independently. Above 20 m keep the
                // ordinary admission clock, even when the best free slot changes.
                if (!sameSlot(closeSlot, choice.footprint)) firstSlotSince = now;
                closeSlot = choice.footprint;
                if (crossingEntry()) {
                    stableSince = Math.max(stableSince, firstSlotSince);
                    followingRoom = false;
                }
            }
            if (newCloseTurn != null && choice != null) {
                if (!sameSlot(closeSlot, choice.footprint) || !sameStructure(approach, sample)) {
                    preparedMs = 0L;
                    stableSince = -1L;
                    followingRoom = false;
                }
                closeSlot = choice.footprint;
            }
            approach = sample;
            if (choice == null) {
                preparedMs = 0L;
                stableSince = -1L;
                entered = false;
                followingRoom = false;
                // A final pan can end with a predicted collision. Re-sample on a
                // stationary map even if the next metre update never arrives.
                if ("approach_moving".equals(placementReason)) roomCheckAt = now + 200L;
                if (displayed != null) lastWithdrawal = "no_room";
                clearVisuals(collection, coordinator);
                return;
            }
            if (!entered && preparedMs > 0L && preparedGeometry != coordinator.roomGeometryRevision()) {
                preparedMs = 0L;
                followingRoom = false;
                stableSince = -1L;
            }
            if (stableSince < 0L) stableSince = now;
            if (first && meters <= 40d) {
                preparedGeometry = coordinator.roomGeometryRevision();
                preparedMs = coordinator.followingRoomMs(now, STABLE_ROOM_MS, sample.routeEpoch,
                        turn.routeSegmentIndex, turn.routeSegmentPosition, turn.latitude,
                        turn.longitude, turn.action, choice.footprint, sample.texture.combined);
                followingRoom = preparedMs >= STABLE_ROOM_MS;
                // The history belongs to this measured slot only. For a newly
                // confirmed close turn let the GPU work during the remaining
                // time, without publishing or reserving a future maneuver.
                if (newCloseTurn != null && !followingRoom) stableSince = now - preparedMs;
            } else if (followingRoom && !entered && (!sameStructure(loadingSample, sample)
                    || !sameSlot(loadingFootprint, choice.footprint) || loadingScale != scale
                    || loadingZ != zIndex || !appearance.same(loadingStyle)))
                followingRoom = false;
            if (!entered && !followingRoom && now - stableSince < STABLE_ROOM_MS) {
                roomCheckAt = stableSince + STABLE_ROOM_MS;
                placementReason = "waiting_for_stable_room";
                if (newCloseTurn == null || preparedMs == 0L) {
                    clearVisuals(collection, coordinator);
                    return;
                }
                if (sameStructure(loadingSample, sample) && sameSlot(loadingFootprint, choice.footprint)
                        && loadingScale == scale && loadingZ == zIndex && appearance.same(loadingStyle))
                    return;
                clearLoading(collection, coordinator);
            }
        } else if (approach != null) {
            clear(collection, coordinator);
        }

        // A visible image can bridge a new distance, caption or lane layout. Never extend its
        // lifetime using different pixels. Both bodies must fit in this map's complete pass.
        if (sameSource(displayed, sample) && displayed.texture == texture) displayed = sample;
        boolean overlapUpload = false;
        if (refresh != null) {
            if (!nativeFactory || !sameStructure(refresh.sample, sample)
                    || refresh.sample.sampledAt > sample.sampledAt
                    || !sameSlot(refresh.footprint, choice.footprint) || loadingScale != scale
                    || loadingZ != zIndex || !appearance.same(loadingStyle)
                    || !isCurrent(refresh.sample, sample.routeEpoch, true,
                            SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS))
                clearRefresh(collection);
            else if (refresh.readyAt >= 0 || !isCurrent(loadingSample, sample.routeEpoch, true,
                    SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS))
                promoteRefresh(collection, coordinator);
        }
        boolean conflict = false;
        String displayedFailure = null;
        if (displayed != null) {
            if (!sameSource(displayed, sample)) withdrawDisplayed(collection, coordinator, "source_changed");
            else if (!isCurrent(displayed, sample.routeEpoch, true,
                    SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS))
                withdrawDisplayed(collection, coordinator, "image_expired");
            else if ((displayedFailure = reservationFailure(coordinator, displayed,
                    displayedReservation, displayedFootprint)) != null) {
                // If the GPU already completed the move, validate and reveal it before
                // removing the old pin in this same pass. Never wait on a conflicting pin.
                conflict = nativeFactory && loadingReady && loadingSample != null
                        && (((FactoryTurnArtwork) texture.provider).meters >= MIN_ENTRY_METERS
                        || (entered && sameStructure(loadingSample, sample)
                            && sameSlot(loadingFootprint, choice.footprint)
                            && !sameSlot(displayedFootprint, loadingFootprint)));
                if (!conflict) withdrawConflict(collection, coordinator, displayedFailure,
                        loadingSample == null ? "none" : !loadingReady ? "uploading" : "entry_limit");
            }
        }
        // A refresh inside 20 m requires continuity. If the preceding image just lost its
        // slot or expired, even a completed callback would now constitute a late first entry.
        if (nativeFactory && displayed == null && entered
                && ((FactoryTurnArtwork) texture.provider).meters < MIN_ENTRY_METERS) {
            endApproach(collection, coordinator);
            placementReason = "late_entry";
            return;
        }
        if (loadingSample != null) {
            if (sameSource(loadingSample, sample) && loadingSample.texture == texture) loadingSample = sample;
            boolean compatible = sameStructure(loadingSample, sample)
                    && loadingScale == scale && loadingZ == zIndex && appearance.same(loadingStyle)
                    && (!nativeFactory || SystemClock.elapsedRealtime() - uploadStarted < PrimaryTurnSample.FRESH_MS)
                    && isCurrent(loadingSample, sample.routeEpoch, true,
                            SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS);
            // The currently displayed image can bridge this change. Redirect a pending upload
            // before a moving obstacle reaches it, without restarting it for mere metre changes.
            boolean redirected = nativeFactory && !sameSlot(loadingFootprint, choice.footprint);
            String loadingFailure = !compatible ? "incompatible" : redirected ? "redirected"
                    : reservationFailure(coordinator, loadingSample, loadingReservation, loadingFootprint);
            if (loadingFailure != null) {
                clearLoading(collection, coordinator);
                if (conflict) {
                    withdrawConflict(collection, coordinator, displayedFailure, loadingFailure);
                    if (((FactoryTurnArtwork) texture.provider).meters < MIN_ENTRY_METERS) {
                        endApproach(collection, coordinator);
                        placementReason = "late_entry";
                        return;
                    }
                }
            } else if (loadingReady) {
                // GPU completion only marks readiness. Publication is admitted here, after
                // the renderer has rebuilt fixed obstacles and revalidated the actual body.
                try {
                    invoke(loading, "setVisible", new Class<?>[]{boolean.class}, true);
                } catch (Exception | LinkageError failed) {
                    if (conflict) withdrawConflict(collection, coordinator, displayedFailure, "show_failed");
                    throw failed;
                }
                long publishedAt = SystemClock.elapsedRealtime();
                lastUploadMs = publishedAt - uploadStarted;
                lastCallbackMs = loadingReadyAt - uploadStarted;
                lastLayoutWaitMs = publishedAt - loadingReadyAt;
                clearDisplayed(collection, coordinator);
                placemark = loading;
                displayed = loadingSample;
                if (nativeFactory) {
                    entered = true;
                    firstApproach = null;
                    newCloseTurn = null;
                    closeSlot = null;
                }
                displayedStyle = loadingStyle;
                displayedScale = loadingScale;
                displayedZ = loadingZ;
                displayedLayout = loadingLayout;
                displayedFootprint = loadingFootprint;
                displayedReservation = loadingReservation;
                displayedWidth = displayedFootprint.width;
                displayedHeight = displayedFootprint.height;
                if (refresh != null) {
                    // The completed pin is now visible. Do not remove its reservation.
                    loading = null;
                    loadingReservation = null;
                    promoteRefresh(collection, coordinator);
                    if (reservationFailure(coordinator, loadingSample, loadingReservation, loadingFootprint) != null)
                        clearLoading(collection, coordinator);
                    return;
                }
                resetLoading();
            } else {
                // One extra upload is allowed only when an in-flight distance refresh
                // has already outlasted three ordinary layout periods. Do not restart
                // it on every metre or forward any timestamp to different pixels.
                overlapUpload = nativeFactory && entered && refresh == null && !pendingMove
                        && (displayed == null || sameStructure(displayed, sample))
                        && loadingSample.texture != texture && sample.sampledAt > loadingSample.sampledAt
                        && SystemClock.elapsedRealtime() - uploadStarted >= SLOW_UPLOAD_MS
                        && ((FactoryTurnArtwork) texture.provider).meters >= MIN_ENTRY_METERS;
                if (!overlapUpload) return;
            }
        }
        if (!nativeFactory) choice = layout(sample, scale, coordinator, appearance);
        if (choice == null) return; // The app's existing fixed card remains the fallback.
        TurnBalloonLayout nextLayout = choice.layout;

        if (displayed != null && displayed.routeEpoch == sample.routeEpoch
                && displayed.turn.id.equals(turn.id) && displayed.turn.latitude == turn.latitude
                && displayed.turn.longitude == turn.longitude && displayed.texture == texture
                && displayedScale == scale && displayedZ == zIndex
                && appearance.same(displayedStyle)
                && (!nativeFactory || (displayedFootprint.legName.equals(choice.footprint.legName)
                    && displayedFootprint.variant == choice.footprint.variant
                    && displayedFootprint.maskedRows == choice.footprint.maskedRows
                    && displayedFootprint.sideEdge == choice.footprint.sideEdge
                    && displayedFootprint.width == choice.footprint.width
                    && displayedFootprint.height == choice.footprint.height))
                && (nextLayout == null ? displayedLayout == null : nextLayout.sameImage(displayedLayout))) {
            clearLoading(collection, coordinator);
            displayed = sample;
            invoke(placemark, "setGeometry", new Class<?>[]{Class.forName("com.yandex.mapkit.geometry.Point")}, point(sample));
            reserve(coordinator);
            return;
        }
        if (overlapUpload && texture == failedRefreshTexture) return;
        if (!overlapUpload) clearLoading(collection, coordinator);
        try {
            upload(collection, sample, scale, zIndex, coordinator, appearance, ready, choice, overlapUpload);
            failedRefreshTexture = null;
        } catch (Exception | LinkageError failure) {
            // The extra upload is optional. Propagating its failure to renderTurn()
            // would clear the verified visible pin and the original pending upload.
            if (!overlapUpload) throw failure;
            if (refresh != null && refresh.sample == sample) clearRefresh(collection);
            if (loading != null) failedRefreshTexture = texture;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void upload(Object collection, PrimaryTurnSample sample, int scale, float zIndex,
                        MapOverlayPlacementCoordinator coordinator, LaneGuidanceAppearance appearance,
                        Runnable ready, Choice choice, boolean overlapUpload) throws Exception {
        StockTurnTextures.Texture texture = sample.texture;
        NavigatorStatePublisher.RouteTurnFrame turn = sample.turn;
        boolean nativeFactory = fromFactory(sample);
        TurnBalloonLayout nextLayout = choice.layout;
        Object nextPoint = point(sample);
        Class<?> pointClass = Class.forName("com.yandex.mapkit.geometry.Point");
        Class<?> styleClass = Class.forName("com.yandex.mapkit.map.IconStyle");
        Class<?> imageClass = Class.forName("com.yandex.runtime.image.ImageProvider");
        Class<?> rotation = Class.forName("com.yandex.mapkit.map.RotationType");
        Object style = styleClass.getConstructor().newInstance();
        invoke(style, "setAnchor", new Class<?>[]{PointF.class},
                new PointF(choice.footprint.anchorX, choice.footprint.anchorY));
        invoke(style, "setRotationType", new Class<?>[]{rotation}, Enum.valueOf((Class) rotation, "NO_ROTATION"));
        invoke(style, "setScale", new Class<?>[]{Float.class},
                !nativeFactory && texture.artwork == null ? scale / 100f : 1f);
        invoke(style, "setFlat", new Class<?>[]{Boolean.class}, false);
        invoke(style, "setZIndex", new Class<?>[]{Float.class}, zIndex);
        Bitmap bitmap = nativeFactory ? factory.render(choice.footprint) : texture.artwork == null ? texture.bitmap
                : texture.artwork.renderPlaced(appearance, scale / 100f, nextLayout);
        Object provider = imageClass.getMethod("fromBitmap", Bitmap.class).invoke(null, bitmap);
        Class<?> callbackClass = Class.forName("com.yandex.mapkit.map.Callback");
        Object candidate = invoke(collection, "addEmptyPlacemark", new Class<?>[]{pointClass}, nextPoint);
        try { MapObjectLayerFactory.hideUntilTextured(candidate); }
        catch (Exception | LinkageError failure) { remove(collection, candidate); throw failure; }
        final Refresh staged = overlapUpload ? new Refresh(candidate, sample, choice.footprint) : null;
        if (staged != null) refresh = staged;
        else {
            loading = candidate;
            firstHudUpload = nativeFactory && coordinator.isHud() && !entered && displayed == null;
            uploadStarted = SystemClock.elapsedRealtime();
            loadingSample = sample;
            loadingStyle = appearance;
            loadingScale = scale;
            loadingZ = zIndex;
            loadingLayout = nextLayout;
            loadingFootprint = choice.footprint;
            // Do not spend another normal layout interval on an old position that
            // is about to close. The shared pass must still revalidate both pins.
            pendingMove = nativeFactory && displayed != null && !sameSlot(displayedFootprint, loadingFootprint);
            loadingReservation = turn.id + "/image/" + (++nextReservation);
            loadingReady = false;
            if (roomCheckAt < 0L)
                coordinator.reserveExact(OWNER, loadingReservation, turn.latitude, turn.longitude, loadingFootprint);
        }
        Object callback = Proxy.newProxyInstance(callbackClass.getClassLoader(), new Class<?>[]{callbackClass},
                (proxy, method, args) -> {
                    if (method.getName().equals("onTaskFinished")) {
                        if (staged != null && refresh == staged) {
                            if (staged.readyAt >= 0L) return null;
                            long at = SystemClock.elapsedRealtime();
                            if (!isCurrent(staged.sample, sample.routeEpoch, true, at, PrimaryTurnSample.FRESH_MS))
                                clearRefresh(collection);
                            else staged.readyAt = at;
                            ready.run();
                            return null;
                        }
                        if (loading != candidate || loadingReady) return null;
                        if ((nativeFactory && SystemClock.elapsedRealtime() - uploadStarted >= PrimaryTurnSample.FRESH_MS)
                                || !isCurrent(loadingSample, sample.routeEpoch, true,
                                SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS)) {
                            if (refresh != null && isCurrent(refresh.sample, sample.routeEpoch, true,
                                    SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS))
                                promoteRefresh(collection, coordinator);
                            else clearLoading(collection, coordinator);
                            ready.run();
                            return null;
                        }
                        loadingReadyAt = SystemClock.elapsedRealtime();
                        loadingReady = true;
                        ready.run();
                        return null;
                    }
                    if (method.getName().equals("hashCode")) return System.identityHashCode(proxy);
                    if (method.getName().equals("equals")) return proxy == args[0];
                    if (method.getName().equals("toString")) return "NatroTurnTextureReady";
                    return null;
                });
        if (staged != null) staged.callback = callback;
        else loadingCallback = callback;
        try {
            invoke(candidate, "setIcon", new Class<?>[]{imageClass, styleClass, callbackClass}, provider, style, callback);
        } catch (Exception | LinkageError failure) {
            if (staged != null && refresh == staged) clearRefresh(collection);
            else if (loading == candidate) clearLoading(collection, coordinator);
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
        reserve(coordinator, displayed, displayedReservation, displayedFootprint, true);
        if (roomCheckAt < 0L)
            reserve(coordinator, loadingSample, loadingReservation, loadingFootprint, false);
    }

    private static void reserve(MapOverlayPlacementCoordinator coordinator, PrimaryTurnSample sample,
                                String key, MapOverlayPlacementCoordinator.Footprint footprint, boolean visible) {
        if (sample != null && key != null && footprint != null) {
            coordinator.reserveExact(OWNER, key, sample.turn.latitude, sample.turn.longitude, footprint, visible);
        }
    }

    private static boolean routeClear(MapOverlayPlacementCoordinator c, PrimaryTurnSample sample,
                                      MapOverlayPlacementCoordinator.Footprint footprint) {
        return c.turnRouteClear(sample.turn.latitude, sample.turn.longitude,
                sample.turn.routeSegmentIndex, sample.turn.routeSegmentPosition, footprint);
    }

    // A null result is the only successful reservation. Snapshot the rejection
    // before the next attempted upload overwrites the coordinator's diagnostic.
    private static String reservationFailure(MapOverlayPlacementCoordinator coordinator,
                                             PrimaryTurnSample sample, String key,
                                             MapOverlayPlacementCoordinator.Footprint footprint) {
        if (sample == null || key == null || footprint == null) return "missing";
        if (!routeClear(coordinator, sample, footprint)) return "route_guard";
        if (coordinator.reserveExactIfClear(OWNER, key, sample.turn.latitude,
                sample.turn.longitude, footprint, fromFactory(sample) && sample.texture.combined)) return null;
        String reason = coordinator.lastOptionalFailure();
        // Never include a placement key, route identity, point or unknown label.
        switch (reason) {
            case "projection": case "anchor_outside_viewport": case "anchor_clipped":
            case "body_clipped": case "leader_obstructed": return reason;
            case "occupied;owner:app_overlay": case "occupied;owner:cursor":
            case "occupied;owner:traffic_lights": case "occupied;owner:route_traffic_lights":
            case "occupied;owner:cameras": case "occupied;owner:destination":
            case "occupied;owner:route_events": case "occupied;owner:speed_bumps":
            case "occupied;owner:lanes": return reason.substring("occupied;owner:".length());
            default: return "other";
        }
    }

    private void withdrawConflict(Object collection, MapOverlayPlacementCoordinator coordinator,
                                  String reason, String replacement) {
        conflictDetail = "; rejected_image=" + reason + "; replacement_state=" + replacement
                + "; rejected_variant=" + (displayedFootprint == null ? -1 : displayedFootprint.variant);
        withdrawDisplayed(collection, coordinator, "image_conflict");
    }

    private static boolean sameSource(PrimaryTurnSample first, PrimaryTurnSample second) {
        return first != null && second != null && first.routeEpoch == second.routeEpoch
                && fromFactory(first) == fromFactory(second)
                && (fromFactory(first) || first.texture.combined == second.texture.combined)
                && first.turn.id.equals(second.turn.id)
                && first.turn.action.equals(second.turn.action)
                && first.turn.routeSegmentIndex == second.turn.routeSegmentIndex
                && first.turn.routeSegmentPosition == second.turn.routeSegmentPosition
                && first.turn.latitude == second.turn.latitude && first.turn.longitude == second.turn.longitude
                && first.texture.source == second.texture.source;
    }

    /** A hidden upload may lag metre updates, but must never publish a superseded structure. */
    private static boolean sameStructure(PrimaryTurnSample first, PrimaryTurnSample second) {
        return sameSource(first, second) && (!fromFactory(first)
                || (first.texture.combined == second.texture.combined
                && first.texture.associationRevision == second.texture.associationRevision));
    }

    private void resetLoading() {
        failedRefreshTexture = null;
        loading = null;
        loadingSample = null;
        loadingCallback = null;
        loadingLayout = null;
        loadingFootprint = null;
        loadingReservation = null;
        loadingReady = false;
        pendingMove = false;
    }

    private void clearLoading(Object collection, MapOverlayPlacementCoordinator coordinator) {
        clearRefresh(collection);
        remove(collection, loading);
        if (loadingReservation != null) coordinator.clearReservation(OWNER, loadingReservation);
        resetLoading();
    }

    private void clearDisplayed(Object collection, MapOverlayPlacementCoordinator coordinator) {
        waitingForRelocation = false;
        remove(collection, placemark);
        if (displayedReservation != null) coordinator.clearReservation(OWNER, displayedReservation);
        placemark = null;
        displayed = null;
        displayedLayout = null;
        displayedFootprint = null;
        displayedReservation = null;
    }

    private void withdrawDisplayed(Object collection, MapOverlayPlacementCoordinator coordinator, String reason) {
        lastWithdrawal = reason;
        clearDisplayed(collection, coordinator);
        // Only show() can reach this branch with a measured free replacement
        // after the previous image has actually collided. No old pin is held.
        waitingForRelocation = entered && "image_conflict".equals(reason);
    }

    void clear(Object collection, MapOverlayPlacementCoordinator coordinator) {
        clear(collection, coordinator, "reset");
    }

    void clear(Object collection, MapOverlayPlacementCoordinator coordinator, String reason) {
        if (displayed != null) lastWithdrawal = reason;
        if (!"source_changed".equals(reason)) coordinator.forgetFollowingRoom();
        conflictDetail = "";
        endApproach(collection, coordinator);
    }

    // Losing just the outgoing visual does not invalidate observations
    // of a different, still confirmed successor on the same live route.
    private void endApproach(Object collection, MapOverlayPlacementCoordinator coordinator) {
        resetApproach();
        coordinator.resetTurnPlan();
        clearVisuals(collection, coordinator);
    }

    private void clearVisuals(Object collection, MapOverlayPlacementCoordinator coordinator) {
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
