/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import android.graphics.PointF;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.PixelCopy;
import android.view.Surface;
import android.view.SurfaceView;
import android.view.SurfaceHolder;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static ru.natro.navigation.NavigatorStatePublisher.RouteTurnFrame;

/** Reads bounded crops of the original map surface. Pixels never enter IPC, disk or logs. */
final class PrimaryTurnObserver {
    private static final int MAX_MATCH_TRIALS = 64;
    // A route supplies up to 10 turns plus a lane site and 8 current textures.
    // Extra slots hold geometry only. They never extend the pixel work budget.
    private static final int MAX_GEOMETRY_PAIRS = 2 * MAX_MATCH_TRIALS;
    private static final int MAX_PIXELS = 512 * 1024;
    // One allowance for every tile, motion segment, source and cold preparation.
    // Covers the measured 22,302,851-unit nine-texture cold capture with margin;
    // the independent 900ms deadline still applies. Never restart it for a trial.
    private static final long MAX_CAPTURE_WORK = 48L * MAX_PIXELS;
    private static final long INTERVAL_MS = 320;
    private static final long CAPTURE_MS = 900;
    private static final int MAX_CAPTURE_MOTION = 24;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService PIXELS = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "NatroTurnArtwork");
        thread.setDaemon(true);
        return thread;
    });

    private final Runnable refresh;
    // Only touched on the pixel worker. Texture identity changes with the stock artwork.
    private final WeakHashMap<StockTurnTextures.Texture, StockTurnPixelMatcher.Pattern> patterns =
            new WeakHashMap<>();
    private final WeakHashMap<StockTurnTextures.Texture, Integer> patternRejections = new WeakHashMap<>();
    private View primaryView;
    private Object window;
    private long epoch = -1, lastAttempt, lastLog;
    // Cancellation is also read by the pixel worker, including queued old captures.
    private volatile long generation;
    private boolean pending;
    private int nativeRequests;
    private PrimaryTurnSample latest;
    private int consecutiveMisses;
    private ObservedScene scene;
    // Projection history is not visible-source proof and never supplies a command binding.
    private ObservedScene precedingProjection;
    private long precedingProjectionAt;
    private long lastProofLog = Long.MIN_VALUE;
    private int proofSamples, proofMatches, proofPrecedingMatches, proofMismatches, proofUnavailable;
    private int proofAmbiguous, proofIncomplete, proofProjectionChanged, proofRevisionChanged,
            proofExpired, proofCopyFailed;
    private int proofConflictDifferenceMask, proofWithinTileConflicts, proofCrossTileConflicts;
    private int proofCallbackTrials, proofCallbackExpanded, proofCallbackGeometry,
            proofCallbackBudget, proofCallbackLate;
    private int proofPatternRejected, proofPatternMask, proofPixelMismatches, proofGeometryUnobservable,
            preflightSamples;
    private String bindingChange = "none";
    private List<RouteTurnFrame> currentTurns = Collections.emptyList();
    private String lastReason = "";
    private Runnable timeout;
    private SurfaceHolder watchedHolder;
    private long bufferGeneration;
    private final SurfaceHolder.Callback surfaceChanges = new SurfaceHolder.Callback() {
        @Override public void surfaceCreated(SurfaceHolder holder) { bufferGeneration++; }
        @Override public void surfaceChanged(SurfaceHolder holder, int format, int w, int h) { bufferGeneration++; }
        @Override public void surfaceDestroyed(SurfaceHolder holder) { bufferGeneration++; }
    };

    private void watchHolder(SurfaceHolder next) {
        if (next == watchedHolder) return;
        if (watchedHolder != null) watchedHolder.removeCallback(surfaceChanges);
        watchedHolder = next;
        bufferGeneration++;
        if (next != null) next.addCallback(surfaceChanges);
    }

    PrimaryTurnObserver(Runnable refresh) { this.refresh = refresh; }

    void clear() {
        generation++;
        cancelTimeout();
        discard("route_or_window_reset");
        pending = false;
        scene = null;
        precedingProjection = null;
        primaryView = null;
        window = null;
        epoch = -1;
        currentTurns = Collections.emptyList();
        watchHolder(null);
        MAIN.removeCallbacks(refresh);
    }

    PrimaryTurnSample observe(View view, Object mapWindow, long routeEpoch,
                              List<RouteTurnFrame> turns, NavigatorStatePublisher.LaneGuidanceFrame lane,
                              NavigatorStatePublisher.NavigationFrame frame) {
        if (view == null || mapWindow == null || !frame.routeActive) {
            if (window != null) clear();
            return null;
        }
        if (view != primaryView || mapWindow != window || epoch != routeEpoch) {
            clear();
            primaryView = view;
            window = mapWindow;
            epoch = routeEpoch;
            lastAttempt = 0;
        }
        long now = SystemClock.elapsedRealtime();
        currentTurns = candidates(turns, lane, frame);
        if (latest != null && now - latest.sampledAt >= PrimaryTurnSample.FRESH_MS)
            discard("proof_age");
        if (latest != null && !bindingStillCurrent()) discard("binding_changed");
        if (currentTurns.isEmpty() || !view.isShown() || !view.isAttachedToWindow() || secure(view)) {
            discard(currentTurns.isEmpty() ? "no_upcoming_turn" : "primary_not_visible");
            precedingProjection = null;
            if (pending) { generation++; pending = false; cancelTimeout(); }
            MAIN.removeCallbacks(refresh);
            return null;
        }
        if (!pending && nativeRequests < 2 && now - lastAttempt >= INTERVAL_MS) {
            lastAttempt = now;
            try {
                start(now);
            } catch (Exception | OutOfMemoryError unavailable) {
                reason("map capture unavailable");
            }
        }
        return latest;
    }

    private static boolean secure(View view) {
        Context context = view.getContext();
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity)
                return ((((Activity) context).getWindow().getAttributes().flags &
                        WindowManager.LayoutParams.FLAG_SECURE) != 0);
            Context base = ((ContextWrapper) context).getBaseContext();
            if (base == context) break;
            context = base;
        }
        return false;
    }

    private static List<RouteTurnFrame> candidates(List<RouteTurnFrame> turns,
            NavigatorStatePublisher.LaneGuidanceFrame lane, NavigatorStatePublisher.NavigationFrame frame) {
        ArrayList<RouteTurnFrame> result = new ArrayList<>();
        for (RouteTurnFrame turn : turns) if (upcoming(turn, frame)) result.add(turn);
        if (lane != null && lane.hasMapPosition() && lane.routeSegmentIndex >= 0) {
            RouteTurnFrame site = new RouteTurnFrame(lane.id, "LANE_SITE", lane.latitude, lane.longitude,
                    lane.bearingDegrees, lane.routeSegmentIndex, lane.routeSegmentPosition);
            if (upcoming(site, frame) && !contains(result, site)) result.add(site);
        }
        return result;
    }

    private static boolean upcoming(RouteTurnFrame turn, NavigatorStatePublisher.NavigationFrame frame) {
        return turn.hasContent() && (!frame.routeProgressValid ||
                turn.routeSegmentIndex + turn.routeSegmentPosition >= frame.routeSegmentIndex + frame.routeSegmentPosition);
    }

    private static boolean samePosition(RouteTurnFrame a, RouteTurnFrame b) {
        return Math.abs(a.routeSegmentIndex + a.routeSegmentPosition -
                (b.routeSegmentIndex + b.routeSegmentPosition)) < 0.000001
                && Math.abs(a.latitude - b.latitude) < 0.000001
                && Math.abs(a.longitude - b.longitude) < 0.000001;
    }

    private static boolean contains(List<RouteTurnFrame> turns, RouteTurnFrame target) {
        for (RouteTurnFrame turn : turns) if (samePosition(turn, target)) return true;
        return false;
    }

    private static final class Trial {
        final RouteTurnFrame turn;
        final int turnIndex;
        final StockTurnTextures.Texture texture;
        final PointF point;
        final Rect bounds;
        int dx, dy, precedingDx, precedingDy;
        boolean comparedPixels, matchedPreceding, matchedUpperEdge;
        StockTurnPixelMatcher.Result result = StockTurnPixelMatcher.Result.UNKNOWN;
        Trial(RouteTurnFrame turn, int turnIndex, StockTurnTextures.Texture texture, PointF point) {
            this.turn = turn;
            this.turnIndex = turnIndex;
            this.texture = texture;
            this.point = point;
            int width = texture.bitmap.getWidth(), height = texture.bitmap.getHeight();
            int left = Math.round(point.x - texture.anchorX * width);
            int top = Math.round(point.y - texture.anchorY * height);
            bounds = new Rect(left, top, left + width, top + height);
        }
    }

    private static PointF project(Object mapWindow, RouteTurnFrame turn) throws ReflectiveOperationException {
        Class<?> type = Class.forName("com.yandex.mapkit.geometry.Point");
        Object geo = type.getConstructor(double.class, double.class).newInstance(turn.latitude, turn.longitude);
        Method project = ReflectMethods.publicMethod(mapWindow.getClass(), "worldToScreen", new Class<?>[]{type});
        Object point = project.invoke(mapWindow, geo);
        if (point == null) return null;
        float x = ((Number) get(point, "getX")).floatValue(), y = ((Number) get(point, "getY")).floatValue();
        return Float.isFinite(x) && Float.isFinite(y) ? new PointF(x, y) : null;
    }

    private static Object get(Object obj, String name) throws ReflectiveOperationException {
        return ReflectMethods.publicMethod(obj.getClass(), name, new Class<?>[0]).invoke(obj);
    }

    // The signed MapView constructor adds exactly platformView.getView() as a direct child.
    // Its movable GL implementation returns its inner TextureView, the other backends return themselves.
    private static View mapSurface(View mapView) {
        if (!(mapView instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) mapView;
        View result = null;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            String name = child.getClass().getName();
            boolean stockTexture = child instanceof TextureView
                    && name.equals("com.yandex.runtime.view.PlatformGLTextureView$TextureViewImpl");
            boolean stockSurface = child instanceof SurfaceView
                    && (name.equals("com.yandex.runtime.view.PlatformGLSurfaceView")
                    || name.equals("com.yandex.runtime.view.PlatformGLSurfaceViewBelowApi34Workaround")
                    || name.equals("com.yandex.runtime.view.PlatformVulkanSurfaceView"));
            if (!stockTexture && !stockSurface) continue;
            if (result != null || !child.isShown()) return null;
            result = child;
        }
        return result;
    }

    private static final class ObservedScene {
        final int width, height;
        final View source;
        Object backing;
        long bufferGeneration;
        boolean projectionVerified = true;
        boolean failed, ambiguous, incomplete, revisionsChanged;
        StockTurnPixelMatcher.WorkBudget work;
        int trialCount, precedingTrials, cropPixels, historicalTrials, callbackTrials;
        int callbackGeometryTrials;
        int edgeTrials, candidatePairs, projectionMissing, projectionOutside, laneExcluded, recycledExcluded,
                clippedExcluded, clippedSides;
        int patternReadyTrials, patternRejectedTrials, patternRejectMask, pixelUnknownTrials;
        int reservedPairs, measuredPairs = -1;
        boolean measuredPlan;
        String budgetReason = "none";
        String callbackGeometryReason = "none";
        final ArrayList<PointF> callbackPoints = new ArrayList<>();
        final ArrayList<Trial> guardedEdges = new ArrayList<>();
        List<PointF> admissionPoints;
        long requestedRevisionMax, callbackRevisionMax;
        String callbackRevisionStatus = "unchanged";
        String captureChange = "none";
        boolean hadProofAtRequest;
        boolean historyBudgetFallback;
        final List<StockTurnTextures.Texture> textures;
        List<StockTurnTextures.Texture> validationSources;
        List<StockTurnTextures.Texture> retainedSources;
        final List<RouteTurnFrame> turns;
        int conflictDifferenceMask;
        String conflictScope = "none";
        // Written only by the serialized pixel worker, read after its main callback.
        final ArrayList<Trial> positives = new ArrayList<>();
        final ArrayList<Trial> pixelMismatches = new ArrayList<>();
        final ArrayList<StockTurnTextures.Texture> proofGroup = new ArrayList<>();
        // Admission and matching run sequentially. Both can exclude a reserved
        // trial whose complete image has no placement in the measured pixels.
        final ArrayList<Trial> unobservableGeometry = new ArrayList<>();
        boolean equivalentOwners;
        Trial positive;
        final ArrayList<PointF> points = new ArrayList<>();
        final ArrayList<PointF> precedingPoints = new ArrayList<>();

        ObservedScene(View source, int width, int height, List<StockTurnTextures.Texture> textures, List<RouteTurnFrame> turns) {
            this.source = source;
            this.width = width;
            this.height = height;
            this.textures = textures;
            this.validationSources = textures;
            this.retainedSources = textures;
            this.turns = turns;
        }
    }

    private static boolean inViewport(PointF point, int width, int height) {
        return point != null && point.x >= 0 && point.y >= 0 && point.x < width && point.y < height;
    }

    private static boolean withinCaptureArea(PointF point, int width, int height) {
        return point != null && point.x >= 0 && point.x < width
                && point.y >= -MAX_CAPTURE_MOTION && point.y < height;
    }

    // Removing a disproved source cannot create another positive. Keep the original
    // timestamp only while the winner and every remaining source are unchanged.
    // Remember the reduced set: even a previously excluded source must be proved
    // again when it returns. Pending captures still require the entire original set.
    private boolean bindingStillCurrent() {
        bindingChange = "none";
        if (scene == null || latest == null) { bindingChange = "no_confirmation"; return false; }
        // A group is evidence of immutable output, never one chosen owner's future
        // commands. All source revisions and competitors must remain as captured.
        if (latest.ownerUnbound()) {
            bindingChange = sceneChange(scene, false, false, true);
            return bindingChange.equals("none");
        }
        List<StockTurnTextures.Texture> current = StockTurnTextures.forWindow(window);
        boolean winnerPresent = false;
        for (StockTurnTextures.Texture next : current) {
            boolean previous = false;
            for (StockTurnTextures.Texture old : scene.retainedSources)
                if (sameSource(old, next)) { previous = true; break; }
            if (!previous) {
                bindingChange = "source_added";
                for (StockTurnTextures.Texture old : scene.retainedSources)
                    if (old.source == next.source && old.combined == next.combined)
                        bindingChange = "source_association_changed";
                return false;
            }
            if (sameSource(latest.texture, next)) winnerPresent = true;
        }
        if (!winnerPresent) { bindingChange = "confirmed_source_missing"; return false; }
        bindingChange = sceneChange(scene, false, true, false);
        if (!bindingChange.equals("none")) return false;
        scene.retainedSources = current;
        return true;
    }

    private boolean sceneStillCurrent(ObservedScene scene, boolean validateCaptureProjection, boolean allowRevision) {
        return sceneStillCurrent(scene, validateCaptureProjection, allowRevision, true);
    }

    private boolean sceneStillCurrent(ObservedScene scene, boolean validateCaptureProjection,
                                      boolean allowRevision, boolean validateSources) {
        return sceneChange(scene, validateCaptureProjection, allowRevision, validateSources).equals("none");
    }

    private String sceneChange(ObservedScene scene, boolean validateCaptureProjection,
                               boolean allowRevision, boolean validateSources) {
        return sceneChange(scene, validateCaptureProjection, allowRevision, validateSources, null);
    }

    private String sceneChange(ObservedScene scene, boolean validateCaptureProjection,
                               boolean allowRevision, boolean validateSources, List<PointF> measurements) {
        if (measurements != null) measurements.clear();
        if (scene == null) return "no_scene";
        if (scene.turns.size() != currentTurns.size()) return "turn_set_changed";
        if (validateSources && !sameSources(scene.validationSources, StockTurnTextures.forWindow(window), allowRevision))
            return allowRevision ? "source_or_association_changed" : "source_revision_changed";
        try {
            String change = surfaceChange(scene);
            if (!change.equals("none")) return change;
            for (int i = 0; i < currentTurns.size(); i++) {
                RouteTurnFrame current = currentTurns.get(i);
                RouteTurnFrame previous = scene.turns.get(i);
                if (!samePosition(current, previous) || !current.action.equals(previous.action)) return "turn_identity_changed";
                PointF before = scene.points.get(i), after = project(window, current);
                if (measurements != null) measurements.add(after);
                boolean visible = inViewport(after, scene.width, scene.height);
                if (visible != inViewport(before, scene.width, scene.height)) return "turn_visibility_changed";
                boolean withinCapture = withinCaptureArea(after, scene.width, scene.height);
                if (withinCapture != withinCaptureArea(before, scene.width, scene.height))
                    return "turn_visibility_changed";
                if (validateCaptureProjection && withinCapture && (Math.abs(before.x - after.x) > MAX_CAPTURE_MOTION
                        || Math.abs(before.y - after.y) > MAX_CAPTURE_MOTION)) return "capture_motion_exceeded";
            }
            return "none";
        } catch (Exception changed) {
            return "projection_unavailable";
        }
    }

    private String surfaceChange(ObservedScene scene) throws ReflectiveOperationException {
        View source = mapSurface(primaryView);
        if (source != scene.source || source.getWidth() != scene.width || source.getHeight() != scene.height
                || scene.bufferGeneration != bufferGeneration) return "surface_or_buffer_changed";
        if (source instanceof SurfaceView) {
            SurfaceHolder holder = ((SurfaceView)source).getHolder();
            if (holder != watchedHolder || holder.getSurface() != scene.backing || !holder.getSurface().isValid()
                    || holder.getSurfaceFrame().width() != scene.width
                    || holder.getSurfaceFrame().height() != scene.height) return "surface_backing_changed";
        } else {
            TextureView view = (TextureView)source;
            if (!view.isAvailable() || view.getSurfaceTexture() != scene.backing) return "surface_backing_changed";
        }
        if (((Number) get(window, "width")).intValue() != scene.width
                || ((Number) get(window, "height")).intValue() != scene.height) return "window_size_changed";
        return "none";
    }

    // Camera coordinates are input to a NEW capture. An added native view or a
    // changed list of upcoming turns does not move a surviving route point.
    // Preserve the backing and every old owner's association. The caller reuses
    // coordinates only for a current turn with the same position and action.
    private boolean canReuseProjection(ObservedScene previous, List<StockTurnTextures.Texture> current) {
        try {
            return containsSources(current, previous.validationSources)
                    && surfaceChange(previous).equals("none");
        } catch (Exception unavailable) {
            return false;
        }
    }

    private static boolean sameSources(List<StockTurnTextures.Texture> before,
            List<StockTurnTextures.Texture> after, boolean allowRevision) {
        if (!allowRevision) return before.equals(after);
        return before.size() == after.size() && containsSources(after, before);
    }

    private static boolean containsSources(List<StockTurnTextures.Texture> after,
                                           List<StockTurnTextures.Texture> before) {
        for (StockTurnTextures.Texture old : before) {
            boolean found = false;
            for (StockTurnTextures.Texture next : after)
                if (sameSource(old, next)) { found = true; break; }
            if (!found) return false;
        }
        return true;
    }

    private static boolean sameSource(StockTurnTextures.Texture a, StockTurnTextures.Texture b) {
        return a.source == b.source && a.combined == b.combined
                && a.associationRevision == b.associationRevision;
    }

    // This only admits a NEW pixel trial. It never carries a binding across a
    // road update. Old and current generations remain competing image candidates.
    private static boolean sameCallbackSource(StockTurnTextures.Texture a, StockTurnTextures.Texture b) {
        return sameSource(a, b) || a.source == b.source && a.combined == b.combined
                && a.nonRoadAssociationRevision >= 0
                && a.nonRoadAssociationRevision == b.nonRoadAssociationRevision;
    }

    private static boolean callbackOwnersCurrent(List<StockTurnTextures.Texture> before,
                                                 List<StockTurnTextures.Texture> after) {
        if (before.size() != after.size()) return false;
        for (StockTurnTextures.Texture old : before) {
            boolean present = false;
            for (StockTurnTextures.Texture current : after)
                if (sameCallbackSource(old, current)) { present = true; break; }
            if (!present) return false;
        }
        return true;
    }

    private static boolean sameMatch(Trial a, Trial b) {
        return samePosition(a.turn, b.turn) && a.turn.action.equals(b.turn.action)
                && sameSource(a.texture, b.texture);
    }

    private static boolean sameOutputIdentity(Trial a, Trial b) {
        return samePosition(a.turn, b.turn) && a.turn.action.equals(b.turn.action)
                && a.turn.routeSegmentIndex == b.turn.routeSegmentIndex
                && Math.round(a.turn.routeSegmentPosition * 1_000_000d)
                    == Math.round(b.turn.routeSegmentPosition * 1_000_000d);
    }

    private StockTurnPixelMatcher.Result equivalentOutput(Trial a, Trial b,
                                                          StockTurnPixelMatcher.WorkBudget work) {
        StockTurnTextures.Texture x = a.texture, y = b.texture;
        if (!sameOutputIdentity(a, b) || x.combined != y.combined
                || x.anchorX != y.anchorX || x.anchorY != y.anchorY
                || x.bitmap.getWidth() != y.bitmap.getWidth() || x.bitmap.getHeight() != y.bitmap.getHeight()
                || x.card.isEmpty() || y.card.isEmpty()) return StockTurnPixelMatcher.Result.MISMATCH;
        if (!work.take(Math.max(x.card.length(), y.card.length()))) return StockTurnPixelMatcher.Result.UNKNOWN;
        if (!x.card.equals(y.card)) return StockTurnPixelMatcher.Result.MISMATCH;
        return StockTurnPixelMatcher.sameContent(patterns.get(x), patterns.get(y), work);
    }

    private boolean addPositive(ObservedScene captured, Tile tile, Trial candidate) {
        Trial first = captured.positive;
        if (first == null) {
            captured.positive = candidate;
            captured.positives.add(candidate);
            captured.proofGroup.add(candidate.texture);
            return true;
        }
        boolean changedOwner = !sameMatch(first, candidate);
        if (captured.equivalentOwners || changedOwner) {
            // The first competing owner turns the entire positive set into a group.
            // Earlier revisions of one owner must agree too, not only this last pair.
            List<Trial> toCheck = captured.equivalentOwners
                    ? Collections.singletonList(first) : captured.positives;
            for (Trial prior : toCheck) {
                StockTurnPixelMatcher.Result equal = equivalentOutput(prior, candidate, captured.work);
                if (equal == StockTurnPixelMatcher.Result.UNKNOWN) { captured.incomplete = true; return false; }
                if (equal != StockTurnPixelMatcher.Result.MATCH) {
                    captured.ambiguous = true;
                    captured.conflictDifferenceMask |= conflictDifference(prior, candidate);
                    captured.conflictScope = tile.positives.contains(prior) ? "within_tile" : "cross_tile";
                    return false;
                }
            }
            captured.equivalentOwners = true;
        }
        captured.positives.add(candidate);
        boolean member = false;
        for (int i = 0; i < captured.proofGroup.size(); i++) {
            StockTurnTextures.Texture existing = captured.proofGroup.get(i);
            if (sameSource(existing, candidate.texture)) {
                member = true;
                if (candidate.texture.revision > existing.revision) captured.proofGroup.set(i, candidate.texture);
                break;
            }
        }
        if (!member) captured.proofGroup.add(candidate.texture);
        if (!captured.equivalentOwners && candidate.texture.revision > first.texture.revision)
            captured.positive = candidate;
        return true;
    }

    // Relationship bits only: no route coordinates, native road text or owner IDs.
    // 1 source, 2 combined, 4 association, 8 position, 16 action, 32 bounds/anchor,
    // 64 complete command, 128 canonical position identity, 256 missing command.
    private static int conflictDifference(Trial a, Trial b) {
        int mask = a.texture.source != b.texture.source ? 1 : 0;
        if (a.texture.combined != b.texture.combined) mask |= 2;
        if (a.texture.associationRevision != b.texture.associationRevision) mask |= 4;
        if (!samePosition(a.turn, b.turn)) mask |= 8;
        if (!a.turn.action.equals(b.turn.action)) mask |= 16;
        if (a.texture.bitmap.getWidth() != b.texture.bitmap.getWidth()
                || a.texture.bitmap.getHeight() != b.texture.bitmap.getHeight()
                || a.texture.anchorX != b.texture.anchorX || a.texture.anchorY != b.texture.anchorY) mask |= 32;
        if (!a.texture.card.equals(b.texture.card)) mask |= 64;
        if (a.turn.routeSegmentIndex != b.turn.routeSegmentIndex
                || Math.round(a.turn.routeSegmentPosition * 1_000_000d)
                    != Math.round(b.turn.routeSegmentPosition * 1_000_000d)) mask |= 128;
        if (a.texture.card.isEmpty() || b.texture.card.isEmpty()) mask |= 256;
        return mask;
    }

    private static final class Tile {
        final Rect crop = new Rect();
        final ArrayList<Trial> trials = new ArrayList<>();
        Trial match;
        boolean ambiguous;
        int conflictDifferenceMask;
        final ArrayList<Trial> positives = new ArrayList<>();
    }

    private static long area(Rect r) { return (long) r.width() * r.height(); }

    private static boolean sameGeometry(StockTurnTextures.Texture a, StockTurnTextures.Texture b) {
        return a.anchorX == b.anchorX && a.anchorY == b.anchorY
                && a.bitmap.getWidth() == b.bitmap.getWidth()
                && a.bitmap.getHeight() == b.bitmap.getHeight();
    }

    private boolean laterCallbackRevision(ObservedScene captured) {
        for (StockTurnTextures.Texture texture : StockTurnTextures.forWindow(window))
            if (texture.revision > captured.callbackRevisionMax) return true;
        for (StockTurnTextures.Texture texture : StockTurnTextures.recentForWindow(
                window, SystemClock.elapsedRealtime()))
            if (texture.revision > captured.callbackRevisionMax) return true;
        return false;
    }

    // PixelCopy is asynchronous: its GPU buffer can already contain a revision
    // created AFTER start(). Freeze those variants once, before the first worker,
    // and test each against the entire original source/turn universe. Never add a
    // later variant only to the remaining tiles: that would leave earlier rivals
    // untested. New native geometry is usable only when its entire motion envelope
    // was already included in an original readback; the bitmap is never resized.
    private void appendCallbackRevisions(List<Tile> tiles, ObservedScene captured) {
        List<StockTurnTextures.Texture> current = StockTurnTextures.forWindow(window);
        if (!callbackOwnersCurrent(captured.textures, current)) {
            captured.projectionVerified = false;
            captured.captureChange = "source_or_nonroad_association_changed";
            return;
        }
        ArrayList<StockTurnTextures.Texture> variants = new ArrayList<>(current);
        for (StockTurnTextures.Texture recent : StockTurnTextures.recentForWindow(
                window, SystemClock.elapsedRealtime()))
            if (!variants.contains(recent)) variants.add(recent);
        captured.callbackRevisionMax = captured.requestedRevisionMax;
        for (StockTurnTextures.Texture texture : variants)
            captured.callbackRevisionMax = Math.max(captured.callbackRevisionMax, texture.revision);
        ArrayList<Trial> additions = new ArrayList<>();
        ArrayList<Tile> destinations = new ArrayList<>();
        Rect viewport = new Rect(0, 0, captured.width, captured.height);
        int geometryTrials = 0;
        for (StockTurnTextures.Texture candidate : variants) {
            // Histories deliberately omitted by the initial budget fallback remain
            // omitted. Only revisions produced since the request need this pass.
            if (candidate.revision <= captured.requestedRevisionMax) continue;
            StockTurnTextures.Texture original = null;
            for (StockTurnTextures.Texture texture : captured.textures)
                if (sameCallbackSource(texture, candidate)) { original = texture; break; }
            if (original == null) continue;
            boolean present = false;
            for (Tile tile : tiles) for (Trial trial : tile.trials)
                if (trial.texture == candidate) present = true;
            if (present) continue;
            if (candidate.bitmap.isRecycled()) {
                captured.incomplete = true;
                captured.callbackRevisionStatus = "geometry_unavailable";
                captured.callbackGeometryReason = "recycled";
                return;
            }
            boolean geometryChanged = !sameGeometry(original, candidate);
            // Recompute eligibility for ALL turns. A smaller bitmap can fit a turn
            // where the request-time bitmap was clipped and had no original trial.
            for (int i = 0; i < captured.turns.size(); i++) {
                RouteTurnFrame turn = captured.turns.get(i);
                PointF point = captured.points.get(i);
                if (!withinCaptureArea(point, captured.width, captured.height)
                        || !candidate.combined && turn.action.equals("LANE_SITE")) continue;
                Trial next = new Trial(turn, i, candidate, point);
                setPreceding(next, captured.precedingPoints.get(i));
                if (!fitsMeasuredMotion(next, viewport, captured.callbackPoints.get(i))) {
                    if (!geometryChanged) continue;
                    captured.incomplete = true;
                    captured.callbackRevisionStatus = "geometry_unavailable";
                    captured.callbackGeometryReason = "clipped";
                    return;
                }
                Rect envelope = captureEnvelope(next, viewport);
                Tile destination = null;
                for (Tile tile : tiles) if (tile.crop.contains(envelope)) { destination = tile; break; }
                if (destination == null) {
                    // A newly eligible rival outside the captured region is UNKNOWN,
                    // even if a different turn has an exact positive in the first tile.
                    captured.incomplete = true;
                    captured.callbackRevisionStatus = "geometry_unavailable";
                    captured.callbackGeometryReason = "uncovered";
                    return;
                }
                if (!captured.measuredPlan && captured.edgeTrials > 0
                        && captured.trialCount + additions.size() >= MAX_MATCH_TRIALS) {
                    // A late native revision can first put an otherwise ordinary
                    // request under pressure. Resolve its original edge reserves
                    // before admitting any of these as-yet-uncommitted additions.
                    admitMeasuredTrials(tiles, captured);
                    if (captured.incomplete) return;
                }
                if (captured.trialCount + additions.size() >= MAX_MATCH_TRIALS) {
                    if (captured.measuredPlan) captured.measuredPairs = captured.trialCount + additions.size() + 1;
                    captured.budgetReason = "callback_trials";
                    captured.incomplete = true;
                    captured.callbackRevisionStatus = "trial_budget";
                    return;
                }
                additions.add(next);
                destinations.add(destination);
                if (geometryChanged) geometryTrials++;
            }
        }
        // Commit the complete set together, before any worker. No pixel preparation
        // here: every trial shares the original work/deadline and sampledAt.
        for (int i = 0; i < additions.size(); i++) {
            Trial next = additions.get(i);
            destinations.get(i).trials.add(next);
            if (captured.admissionPoints != null && !viewport.contains(next.bounds))
                captured.guardedEdges.add(next);
            if (next.precedingDx != 0 || next.precedingDy != 0) captured.precedingTrials++;
        }
        // From this point every tile includes the current road generations; any
        // later structural mutation still invalidates the whole capture.
        captured.validationSources = current;
        captured.retainedSources = current;
        captured.callbackTrials = additions.size();
        captured.callbackGeometryTrials = geometryTrials;
        captured.trialCount += additions.size();
        if (captured.measuredPlan) captured.measuredPairs = captured.trialCount;
        if (!additions.isEmpty()) captured.callbackRevisionStatus =
                sameSources(captured.textures, current, true) ? "appended" : "road_generation_appended";
    }

    private static Rect captureEnvelope(Trial trial, Rect viewport) {
        Rect box = new Rect(trial.bounds);
        box.inset(-MAX_CAPTURE_MOTION - 2, -MAX_CAPTURE_MOTION - 2);
        box.intersect(viewport);
        return box;
    }

    private static void setPreceding(Trial trial, PointF preceding) {
        if (preceding == null) return;
        int x = Math.round(preceding.x) - Math.round(trial.point.x);
        int y = Math.round(preceding.y) - Math.round(trial.point.y);
        if (Math.abs(x) <= MAX_CAPTURE_MOTION && Math.abs(y) <= MAX_CAPTURE_MOTION) {
            trial.precedingDx = x;
            trial.precedingDy = y;
        }
    }

    // The worker only tests measured offsets plus the exact matcher's one-pixel
    // raster shift. At request time the callback offset is not known: reserve
    // pixels up to its existing motion cap, including for every competing turn.
    private static boolean canFit(Trial trial, Rect viewport, int minX, int maxX,
                                  int minY, int maxY) {
        Rect box = trial.bounds;
        return Math.max(minX - 1, viewport.left - box.left)
                    <= Math.min(maxX + 1, viewport.right - box.right)
                && Math.max(minY - 1, viewport.top - box.top)
                    <= Math.min(maxY + 1, viewport.bottom - box.bottom);
    }

    private static boolean fitsMeasuredMotion(Trial trial, Rect viewport, PointF after) {
        int dx = Math.round(after.x) - Math.round(trial.point.x);
        int dy = Math.round(after.y) - Math.round(trial.point.y);
        return fitsSegment(trial, viewport, dx, dy)
                || fitsSegment(trial, viewport, trial.precedingDx, trial.precedingDy);
    }

    private static boolean fitsSegment(Trial trial, Rect viewport, int dx, int dy) {
        int minX = Math.min(0, dx), maxX = Math.max(0, dx);
        if (canFit(trial, viewport, minX, maxX, Math.min(0, dy), Math.max(0, dy))) return true;
        int edgeShift = upperEdgeShift(trial, viewport.height());
        return edgeShift != 0 && canFit(trial, viewport, minX, maxX, edgeShift, edgeShift);
    }

    // The projected anchor can leave an intact stock image clipped above the map.
    // Check an additional placement only at the upper boundary, in the existing
    // capture envelope and over the same measured horizontal motion. A projection
    // alone does not establish that the SDK placed this owner at the boundary.
    private static int upperEdgeShift(Trial trial, int height) {
        int top = trial.bounds.top;
        return top < -1 && top >= -MAX_CAPTURE_MOTION && trial.bounds.height() <= height ? -top : 0;
    }

    // Rectangles for a possible 24px camera displacement reserve readback area
    // before PixelCopy. Only a full bitmap at a measured placement enters the
    // worker. Count all such pairs together, before looking at a single pixel.
    private static void admitMeasuredTrials(List<Tile> tiles, ObservedScene scene) {
        Rect viewport = new Rect(0, 0, scene.width, scene.height);
        scene.measuredPlan = true;
        scene.trialCount = scene.precedingTrials = 0;
        for (Tile tile : tiles) {
            for (java.util.Iterator<Trial> it = tile.trials.iterator(); it.hasNext();) {
                Trial trial = it.next();
                if (!viewport.contains(trial.bounds)) scene.guardedEdges.add(trial);
                if (!fitsMeasuredMotion(trial, viewport, scene.callbackPoints.get(trial.turnIndex))) {
                    scene.unobservableGeometry.add(trial);
                    it.remove();
                } else {
                    scene.trialCount++;
                    if (trial.precedingDx != 0 || trial.precedingDy != 0) scene.precedingTrials++;
                }
            }
        }
        scene.measuredPairs = scene.trialCount;
        if (scene.trialCount > MAX_MATCH_TRIALS) {
            scene.trialCount = 0;
            scene.incomplete = true;
            scene.budgetReason = "measured_trials";
        } else if (tiles.size() > 1) {
            scene.admissionPoints = new ArrayList<>(scene.callbackPoints);
        }
    }

    // An earlier tile cannot retrospectively test pixels that only became
    // eligible during a later read. Nor can a subsequent tile test a different
    // sweep for an edge bitmap that was eligible in the first measurement.
    private static void verifyEdgeAdmission(ObservedScene scene) {
        if (scene.admissionPoints == null || scene.incomplete) return;
        Rect viewport = new Rect(0, 0, scene.width, scene.height);
        for (Trial trial : scene.guardedEdges) {
            PointF first = scene.admissionPoints.get(trial.turnIndex);
            PointF now = scene.callbackPoints.get(trial.turnIndex);
            if (Math.round(first.x) == Math.round(now.x) && Math.round(first.y) == Math.round(now.y)) continue;
            if (fitsMeasuredMotion(trial, viewport, first) || fitsMeasuredMotion(trial, viewport, now)) {
                scene.incomplete = true;
                scene.captureChange = "edge_admission_changed";
                return;
            }
        }
    }

    // Adjacent candidates share a readback. Distant turns use separate small reads, and
    // all eligible candidates participate or the entire sample is discarded.
    private static boolean addTrial(ArrayList<Tile> tiles, Rect viewport, Trial trial) {
        Rect box = captureEnvelope(trial, viewport);
        long total = 0, smallestExtra = Long.MAX_VALUE;
        Tile best = null;
        for (Tile tile : tiles) {
            Rect union = new Rect(tile.crop);
            union.union(box);
            long extra = area(union) - area(tile.crop);
            if (extra < smallestExtra) { best = tile; smallestExtra = extra; }
            total += area(tile.crop);
        }
        if (best == null || (smallestExtra > area(box) && tiles.size() < 4)) {
            smallestExtra = area(box);
            best = new Tile();
            tiles.add(best);
        }
        if (total + smallestExtra > MAX_PIXELS) return false;
        best.crop.union(box);
        best.trials.add(trial);
        return true;
    }

    private boolean collectTrials(ArrayList<Tile> tiles, Rect viewport,
            List<StockTurnTextures.Texture> renderTextures, ObservedScene next,
            ObservedScene precedingScene) throws ReflectiveOperationException {
        tiles.clear();
        next.points.clear();
        next.precedingPoints.clear();
        next.precedingTrials = next.historicalTrials = next.cropPixels = next.trialCount = 0;
        next.edgeTrials = next.candidatePairs = next.projectionMissing = next.projectionOutside = next.laneExcluded
                = next.recycledExcluded = next.clippedExcluded = next.clippedSides = 0;
        next.budgetReason = "none";
        next.reservedPairs = 0;
        int knownTrials = 0;
        for (int iTurn = 0; iTurn < currentTurns.size(); iTurn++) {
            RouteTurnFrame turn = currentTurns.get(iTurn);
            PointF point = project(window, turn);
            next.points.add(point);
            PointF preceding = null;
            if (precedingScene != null) for (int i = 0; i < precedingScene.turns.size(); i++) {
                RouteTurnFrame previousTurn = precedingScene.turns.get(i);
                if (samePosition(turn, previousTurn) && turn.action.equals(previousTurn.action)
                        && withinCaptureArea(precedingScene.points.get(i), next.width, next.height)) {
                    preceding = precedingScene.points.get(i);
                    break;
                }
            }
            next.precedingPoints.add(preceding);
            if (point == null) { next.projectionMissing++; continue; }
            if (!inViewport(point, next.width, next.height)) next.projectionOutside++;
            if (!withinCaptureArea(point, next.width, next.height)) continue;
            for (StockTurnTextures.Texture texture : renderTextures) {
                next.candidatePairs++;
                if (!texture.combined && turn.action.equals("LANE_SITE")) { next.laneExcluded++; continue; }
                if (texture.bitmap.isRecycled()) { next.recycledExcluded++; continue; }
                Trial trial = new Trial(turn, iTurn, texture, point);
                // PixelCopy reads the latest queued GPU buffer, which can precede the
                // projection measured at request time. Include the preceding completed
                // camera segment, bounded by the same capture margin. This is another
                // exact pixel measurement, not a grace period for an old proof.
                setPreceding(trial, preceding);
                if (!canFit(trial, viewport, -MAX_CAPTURE_MOTION, MAX_CAPTURE_MOTION,
                        -MAX_CAPTURE_MOTION, MAX_CAPTURE_MOTION)) {
                    next.clippedExcluded++;
                    next.clippedSides |= (trial.bounds.left < 0 ? 1 : 0) | (trial.bounds.top < 0 ? 2 : 0)
                            | (trial.bounds.right > next.width ? 4 : 0) | (trial.bounds.bottom > next.height ? 8 : 0);
                    continue;
                }
                if (!viewport.contains(trial.bounds)) next.edgeTrials++;
                next.reservedPairs++;
                if (fitsMeasuredMotion(trial, viewport, point) && ++knownTrials > MAX_MATCH_TRIALS) {
                    next.budgetReason = "known_trials";
                    return false;
                }
                if (next.reservedPairs > MAX_GEOMETRY_PAIRS
                        || next.reservedPairs > MAX_MATCH_TRIALS && renderTextures.size() > next.textures.size()) {
                    next.budgetReason = "geometry_pairs";
                    return false;
                }
                if (!addTrial(tiles, viewport, trial)) {
                    next.budgetReason = "readback_area";
                    return false;
                }
                if (trial.precedingDx != 0 || trial.precedingDy != 0) next.precedingTrials++;
                if (!next.textures.contains(texture)) next.historicalTrials++;
            }
        }
        next.trialCount = next.reservedPairs;
        for (Tile tile : tiles) next.cropPixels += (int) area(tile.crop);
        return true;
    }

    private void start(long capturedAt) throws Exception {
        List<StockTurnTextures.Texture> textures = StockTurnTextures.forWindow(window);
        if (textures.isEmpty()) { discard("no_stock_texture"); reason("awaiting stock texture"); return; }
        ArrayList<StockTurnTextures.Texture> renderTextures = new ArrayList<>(textures);
        // First acquisition needs preceding unobserved native revisions too: the GPU
        // can still show one while the next native distance has already been encoded.
        for (StockTurnTextures.Texture previous : StockTurnTextures.recentForWindow(window, capturedAt)) {
            if (!renderTextures.contains(previous)) renderTextures.add(previous);
        }
        // createTexture precedes the GPU swap. Re-check the last *observed* image
        // alongside the new revision, only while the same native source is alive.
        // This is a new pixel measurement, never an extension of an old timestamp.
        if (latest != null && !renderTextures.contains(latest.texture) && !latest.texture.bitmap.isRecycled()) {
            for (StockTurnTextures.Texture texture : textures) {
                if (sameSource(texture, latest.texture)) {
                    renderTextures.add(latest.texture);
                    break;
                }
            }
        }
        int width = ((Number) get(window, "width")).intValue();
        int height = ((Number) get(window, "height")).intValue();
        View source = mapSurface(primaryView);
        if (source == null) { discard("map_surface_unavailable"); reason("map surface unavailable"); return; }
        if (width <= 0 || height <= 0 || source.getWidth() != width || source.getHeight() != height) {
            discard("map_size_changed"); reason("map size changed"); return;
        }
        Rect viewport = new Rect(0, 0, width, height);
        ArrayList<Tile> tiles = new ArrayList<>();
        ObservedScene next = new ObservedScene(source, width, height, textures, currentTurns);
        next.hadProofAtRequest = latest != null;
        for (StockTurnTextures.Texture texture : renderTextures)
            next.requestedRevisionMax = Math.max(next.requestedRevisionMax, texture.revision);
        ObservedScene precedingScene = precedingProjection != null && capturedAt >= precedingProjectionAt
                && capturedAt - precedingProjectionAt <= CAPTURE_MS
                && canReuseProjection(precedingProjection, textures) ? precedingProjection : null;
        if (!collectTrials(tiles, viewport, renderTextures, next, precedingScene)) {
            // Histories are optional acquisition aids. Never let their additional
            // variants starve a scene the original all-current-source budget covered.
            // Drop the entire history set, not individual competing source/turns.
            next.historyBudgetFallback = renderTextures.size() > textures.size();
            if (!next.historyBudgetFallback || !collectTrials(tiles, viewport, textures, next, precedingScene)) {
                discard("capture_budget"); reportAcquisition(next, "capture_budget"); reason("turn sample exceeded budget"); return;
            }
        }
        Surface surface;
        boolean owned = false;
        if (source instanceof SurfaceView) {
            SurfaceHolder holder = ((SurfaceView)source).getHolder();
            watchHolder(holder);
            if (holder.getSurfaceFrame().width() != width || holder.getSurfaceFrame().height() != height) {
                discard("surface_size_changed"); return;
            }
            surface = holder.getSurface();
            next.backing = surface;
        } else {
            watchHolder(null);
            TextureView texture = (TextureView) source;
            SurfaceTexture backing = texture.getSurfaceTexture();
            if (!texture.isAvailable() || backing == null) { discard("surface_unavailable"); return; }
            surface = new Surface(backing);
            next.backing = backing;
            owned = true;
        }
        if (!surface.isValid()) {
            if (owned) surface.release();
            discard("surface_invalid");
            return;
        }
        next.bufferGeneration = bufferGeneration;
        if (tiles.isEmpty()) {
            if (owned) surface.release();
            // Even a completely clipped first layout measured route points on
            // this backing. A smaller incoming variant may fit those positions.
            // No bitmap or source binding is authorized by this preflight.
            precedingProjection = next;
            precedingProjectionAt = capturedAt;
            discard("no_on_screen_source");
            reportAcquisition(next, "no_eligible_trials");
            reason("no on-screen source");
            return;
        }
        // While this read is in flight a cached result remains tied to its own camera.
        long ticket = ++generation;
        next.work = new StockTurnPixelMatcher.WorkBudget(MAX_CAPTURE_WORK,
                () -> generation != ticket || SystemClock.elapsedRealtime() - capturedAt >= CAPTURE_MS);
        pending = true;
        final boolean releaseSurface = owned;
        timeout = () -> {
            if (ticket != generation) return;
            generation++;
            pending = false;
            timeout = null;
            reason("turn sample expired");
            MAIN.post(refresh);
        };
        MAIN.postDelayed(timeout, CAPTURE_MS);
        captureTile(surface, releaseSurface, tiles, 0, ticket, capturedAt, next);
    }

    private void captureTile(Surface surface, boolean owned, List<Tile> tiles, int index,
                             long ticket, long capturedAt, ObservedScene captured) {
        Tile tile = tiles.get(index);
        Rect crop = tile.crop;
        if (!captured.work.take(area(crop))) {
            finishTiles(surface, owned, tiles, ticket, capturedAt, captured, true);
            return;
        }
        Bitmap target = null;
        try {
            target = Bitmap.createBitmap(crop.width(), crop.height(), Bitmap.Config.ARGB_8888);
            Bitmap copy = target;
            nativeRequests++;
            PixelCopy.request(surface, crop, copy, status -> {
                if (generation == ticket) {
                    // Source revisions are frozen once at the first callback below. Camera,
                    // route, surface and all later-tile source checks remain immediate.
                    String change = sceneChange(captured, true, true, index != 0, captured.callbackPoints);
                    if (!change.equals("none")) captured.captureChange = change;
                    captured.projectionVerified &= change.equals("none");
                    captured.revisionsChanged |= !sameSources(captured.textures, StockTurnTextures.forWindow(window), false);
                }
                if (status != PixelCopy.SUCCESS || generation != ticket) {
                    captured.failed = true;
                    nativeRequests--;
                    copy.recycle();
                    if (owned) surface.release();
                    finish(ticket, capturedAt, null, captured);
                    return;
                }
                if (captured.projectionVerified) {
                    if (index == 0) {
                        if (captured.reservedPairs > MAX_MATCH_TRIALS) admitMeasuredTrials(tiles, captured);
                        if (!captured.incomplete) appendCallbackRevisions(tiles, captured);
                    } else if (laterCallbackRevision(captured)) {
                        // This later tile may contain newer pixels, including an
                        // already-retired queued revision. Earlier tiles did not
                        // test that revision at their turns.
                        captured.incomplete = true;
                        captured.callbackRevisionStatus = "later_tile_revision";
                    }
                }
                if (captured.projectionVerified) {
                    if (index > 0) verifyEdgeAdmission(captured);
                    for (Trial trial : tile.trials) {
                        PointF after = captured.callbackPoints.get(trial.turnIndex);
                        trial.dx = Math.round(after.x) - Math.round(trial.point.x);
                        trial.dy = Math.round(after.y) - Math.round(trial.point.y);
                    }
                }
                if (captured.measuredPlan && (captured.incomplete || !captured.projectionVerified)) {
                    nativeRequests--;
                    copy.recycle();
                    if (owned) surface.release();
                    finish(ticket, capturedAt, null, captured);
                    return;
                }
                PIXELS.execute(() -> {
                    boolean usable = false;
                    try { usable = match(copy, tile, captured); }
                    catch (RuntimeException | OutOfMemoryError ignored) { /* discard sample */ }
                    finally { copy.recycle(); }
                    final boolean valid = usable;
                    MAIN.post(() -> {
                        nativeRequests--;
                        captured.failed |= !valid;
                        if (valid && generation == ticket && index + 1 < tiles.size()
                                && !captured.ambiguous && !captured.incomplete && !captured.work.stopped()) {
                            captureTile(surface, owned, tiles, index + 1, ticket, capturedAt, captured);
                            return;
                        }
                        finishTiles(surface, owned, tiles, ticket, capturedAt, captured, valid);
                    });
                });
            }, MAIN);
        } catch (RuntimeException | OutOfMemoryError unavailable) {
            captured.failed = true;
            if (target != null) { target.recycle(); nativeRequests--; }
            if (owned) surface.release();
            finish(ticket, capturedAt, null, captured);
        }
    }

    private void finishTiles(Surface surface, boolean owned, List<Tile> tiles, long ticket,
                             long capturedAt, ObservedScene captured, boolean valid) {
        if (owned) surface.release();
        Trial hit = valid && generation == ticket ? captured.positive : null;
        // Unvisited trials retain UNKNOWN too. One strict positive can settle other
        // revisions of that same identity, but never an unresolved competing source/turn.
        for (Tile done : tiles) for (Trial trial : done.trials)
            if (trial.result == StockTurnPixelMatcher.Result.UNKNOWN
                    && (captured.equivalentOwners || hit == null || !sameMatch(hit, trial)
                    || !hit.turn.action.equals(trial.turn.action))) captured.incomplete = true;
        if (hit != null && hit.matchedUpperEdge) {
            // A boundary placement is an additional hypothesis, so only use it
            // when no different reserved owner or turn was left unobservable.
            for (Trial candidate : captured.unobservableGeometry) {
                if (captured.equivalentOwners || !sameMatch(hit, candidate)) {
                    captured.incomplete = true;
                    break;
                }
            }
        }
        finish(ticket, capturedAt, hit, captured);
    }

    private void cancelTimeout() {
        if (timeout != null) MAIN.removeCallbacks(timeout);
        timeout = null;
    }

    private boolean match(Bitmap bitmap, Tile tile, ObservedScene captured) {
        StockTurnPixelMatcher.WorkBudget work = captured.work;
        Rect crop = tile.crop;
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        if (!work.take((long)w * h)) return true;
        int[] pixels = new int[w*h];
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h);
        Trial hit = null;
        for (Trial t : tile.trials) {
            if (work.stopped()) break;
            StockTurnPixelMatcher.Pattern pattern = patterns.get(t.texture);
            if (pattern == null && !patterns.containsKey(t.texture)) {
                Bitmap original = t.texture.bitmap;
                int tw = original.getWidth(), th = original.getHeight();
                if ((long)tw * th > MAX_PIXELS) continue;
                if (!work.take((long)tw * th)) break;
                int[] rgba = new int[tw*th];
                original.getPixels(rgba, 0, tw, 0, 0, tw, th);
                StockTurnPixelMatcher.Preparation prepared = StockTurnPixelMatcher.prepare(rgba, tw, th, work);
                if (!prepared.complete) break;
                pattern = prepared.pattern;
                patterns.put(t.texture, pattern);
                if (pattern == null) patternRejections.put(t.texture, prepared.rejectionMask);
            }
            // Completed preparation excludes textures that cannot identify a sign
            // under the existing opaque/detail contract. Interrupted preparation
            // above stays UNKNOWN and is never cached as this known exclusion.
            if (pattern == null) {
                captured.patternRejectedTrials++;
                Integer rejected = patternRejections.get(t.texture);
                captured.patternRejectMask |= rejected == null ? 0 : rejected;
                t.result = StockTurnPixelMatcher.Result.MISMATCH;
                continue;
            }
            captured.patternReadyTrials++;
            t.result = matchesMotion(pattern, pixels, w, h, t, crop, captured.height, work);
            if (t.result == StockTurnPixelMatcher.Result.MISMATCH) {
                if (t.comparedPixels) captured.pixelMismatches.add(t);
                else captured.unobservableGeometry.add(t);
            }
            else if (t.result == StockTurnPixelMatcher.Result.UNKNOWN) captured.pixelUnknownTrials++;
            if (t.result != StockTurnPixelMatcher.Result.MATCH) continue;
            if (!addPositive(captured, tile, t)) return true;
            tile.positives.add(t);
            if (hit == null || t.texture.revision > hit.texture.revision) hit = t;
        }
        tile.match = hit;
        return true;
    }

    private static StockTurnPixelMatcher.Result matchesMotion(StockTurnPixelMatcher.Pattern pattern, int[] pixels,
            int w, int h, Trial trial, Rect crop, int viewportHeight, StockTurnPixelMatcher.WorkBudget work) {
        if (Math.abs(trial.dx) > MAX_CAPTURE_MOTION || Math.abs(trial.dy) > MAX_CAPTURE_MOTION)
            return StockTurnPixelMatcher.Result.UNKNOWN;
        StockTurnPixelMatcher.Result result = matchesProjectedMotion(pattern, pixels, w, h, trial, crop,
                trial.dx, trial.dy, work);
        if (result == StockTurnPixelMatcher.Result.MATCH) return result;
        if (trial.precedingDx != 0 || trial.precedingDy != 0) {
            StockTurnPixelMatcher.Result preceding = matchesProjectedMotion(pattern, pixels, w, h, trial, crop,
                    trial.precedingDx, trial.precedingDy, work);
            trial.matchedPreceding = preceding == StockTurnPixelMatcher.Result.MATCH;
            if (trial.matchedPreceding) return preceding;
            if (preceding == StockTurnPixelMatcher.Result.UNKNOWN) result = preceding;
        }
        int edgeShift = upperEdgeShift(trial, viewportHeight);
        if (edgeShift != 0) {
            if (work.stopped()) return StockTurnPixelMatcher.Result.UNKNOWN;
            int minX = Math.min(0, Math.min(trial.dx, trial.precedingDx));
            int maxX = Math.max(0, Math.max(trial.dx, trial.precedingDx));
            StockTurnPixelMatcher.Result edge = matchesSweep(pattern, pixels, w, h, trial, crop,
                    minX, maxX, edgeShift, edgeShift, work);
            trial.matchedUpperEdge = edge == StockTurnPixelMatcher.Result.MATCH;
            if (trial.matchedUpperEdge || edge == StockTurnPixelMatcher.Result.UNKNOWN) return edge;
        }
        return result;
    }

    private static StockTurnPixelMatcher.Result matchesProjectedMotion(StockTurnPixelMatcher.Pattern pattern, int[] pixels,
            int w, int h, Trial trial, Rect crop, int dx, int dy, StockTurnPixelMatcher.WorkBudget work) {
        return matchesSweep(pattern, pixels, w, h, trial, crop,
                Math.min(0, dx), Math.max(0, dx), Math.min(0, dy), Math.max(0, dy), work);
    }

    private static StockTurnPixelMatcher.Result matchesSweep(StockTurnPixelMatcher.Pattern pattern, int[] pixels,
            int w, int h, Trial trial, Rect crop, int fromX, int toX, int fromY, int toY,
            StockTurnPixelMatcher.WorkBudget work) {
        // Skip offsets where no complete image can be read. The matcher still
        // checks every observable alignment within the measured sweep (+/-1).
        int left = trial.bounds.left - crop.left, top = trial.bounds.top - crop.top;
        int minX = Math.max(fromX, -1 - left);
        int maxX = Math.min(toX, w - trial.bounds.width() + 1 - left);
        int minY = Math.max(fromY, -1 - top);
        int maxY = Math.min(toY, h - trial.bounds.height() + 1 - top);
        if (minX > maxX || minY > maxY) return StockTurnPixelMatcher.Result.MISMATCH;
        trial.comparedPixels = true;
        // The matcher tests integer shifts -1/0/+1 and positive bilinear phases.
        // Their asymmetric coverage leaves fractional holes between four-pixel
        // steps. Three-pixel steps overlap without expanding the measured sweep.
        boolean incomplete = false;
        for (int y = minY; ; y = Math.min(y + 3, maxY)) {
            for (int x = minX; ; x = Math.min(x + 3, maxX)) {
                StockTurnPixelMatcher.Result result = StockTurnPixelMatcher.match(pattern, pixels, w, h,
                        left + x, top + y, work);
                if (result == StockTurnPixelMatcher.Result.MATCH) return result;
                incomplete |= result == StockTurnPixelMatcher.Result.UNKNOWN;
                if (work.stopped()) return StockTurnPixelMatcher.Result.UNKNOWN;
                if (x == maxX) break;
            }
            if (y == maxY) break;
        }
        return incomplete ? StockTurnPixelMatcher.Result.UNKNOWN : StockTurnPixelMatcher.Result.MISMATCH;
    }

    private static boolean confirmedAbsence(PrimaryTurnSample prior, List<Trial> mismatches) {
        // A visible rival's mismatch says nothing about the previous command when
        // its exact source revision and route position could not be compared.
        for (StockTurnTextures.Texture member : prior.proofGroup) {
            boolean compared = false;
            for (Trial trial : mismatches) {
                if (trial.texture == member && samePosition(prior.turn, trial.turn)
                        && prior.turn.action.equals(trial.turn.action)) {
                    compared = true;
                    break;
                }
            }
            if (!compared) return false;
        }
        return true;
    }

    private void finish(long ticket, long at, Trial hit, ObservedScene captured) {
        if (ticket != generation) return;
        pending = false;
        cancelTimeout();
        // Screen coordinates matter while identifying a new bitmap. A confirmed sample
        // already has a route position and can move on screen until its original expiry.
        boolean guardEdges = captured.admissionPoints != null;
        String change = sceneChange(captured, guardEdges, true, true, guardEdges ? captured.callbackPoints : null);
        if (guardEdges && change.equals("none")) verifyEdgeAdmission(captured);
        if (captured.captureChange.equals("none")) captured.captureChange = change;
        boolean captureCurrent = captured.projectionVerified && change.equals("none");
        captured.revisionsChanged |= !sameSources(captured.textures, StockTurnTextures.forWindow(window), false);
        if (captured.equivalentOwners && captured.revisionsChanged) hit = null;
        if (hit != null) {
            boolean currentAssociation = false;
            for (StockTurnTextures.Texture current : captured.validationSources)
                if (sameSource(hit.texture, current)) { currentAssociation = true; break; }
            // A request-time bitmap still on the GPU cannot bind the replacement
            // road command, even if it is a perfect match at the same route point.
            if (!currentAssociation) {
                hit = null;
                if (captured.captureChange.equals("none")) captured.captureChange = "old_road_generation_pixels";
            }
        }
        if (captureCurrent && !captured.failed && !captured.ambiguous
                && SystemClock.elapsedRealtime() - at <= CAPTURE_MS) {
            // Texture revisions do not invalidate independently checked camera geometry.
            // A completed mismatch still measures camera geometry. Retaining it can help
            // the next capture acquire a moving source for the first time, but only a
            // unique positive pixel match below may create or refresh PrimaryTurnSample.
            precedingProjection = captured;
            precedingProjectionAt = at;
        } else if (!captureCurrent || captured.ambiguous) precedingProjection = null;
        boolean retainDuringTransition = latest != null
                && SystemClock.elapsedRealtime() - latest.sampledAt < PrimaryTurnSample.FRESH_MS
                && primaryView.isShown() && primaryView.isAttachedToWindow() && !secure(primaryView)
                && bindingStillCurrent();
        if (!retainDuringTransition) discard("confirmation_no_longer_current");
        if (captureCurrent && captured.ambiguous) discard("ambiguous_pixels");
        if (hit != null && !captured.failed && !captured.ambiguous && !captured.incomplete
                && SystemClock.elapsedRealtime() - at <= CAPTURE_MS
                && primaryView.isShown() && primaryView.isAttachedToWindow() && !secure(primaryView)
                && captureCurrent) {
            scene = captured;
            if (latest == null) transition("shown; revision=" + hit.texture.revision);
            latest = captured.equivalentOwners
                    ? new PrimaryTurnSample(hit.turn, captured.proofGroup, at, epoch, captured.validationSources)
                    : new PrimaryTurnSample(hit.turn, hit.texture, at, epoch);
            consecutiveMisses = 0;
        } else if (latest != null && captureCurrent && !captured.failed && !captured.ambiguous && !captured.incomplete
                && !captured.revisionsChanged
                && confirmedAbsence(latest, captured.pixelMismatches)
                && SystemClock.elapsedRealtime() - at <= CAPTURE_MS && ++consecutiveMisses >= 2) {
            discard("two_confirmed_absences");
        }
        if (latest == null) scene = null;
        reportProof(captured, captureCurrent, hit, at);
        reason(latest == null ? "no unique visible turn" : latest.sampledAt == at
                ? "native turn confirmed" : "previous confirmation retained");
        MAIN.removeCallbacks(refresh);
        MAIN.post(refresh);
        MAIN.postDelayed(refresh, INTERVAL_MS + 5);
    }

    private void reportProof(ObservedScene captured, boolean current, Trial hit, long at) {
        long now = SystemClock.elapsedRealtime();
        String outcome = !current ? "projection_changed" : captured.failed ? "copy_or_match_failed"
                : captured.ambiguous ? "ambiguous" : now - at > CAPTURE_MS ? "capture_expired"
                : captured.incomplete ? "match_incomplete"
                : hit != null ? hit.matchedPreceding ? "matched_preceding" : "matched"
                : captured.revisionsChanged ? "revision_changed"
                : !captured.unobservableGeometry.isEmpty() && captured.pixelMismatches.isEmpty() ? "geometry_unobservable"
                : captured.patternReadyTrials == 0 && captured.patternRejectedTrials > 0 ? "pattern_unusable" : "pixel_mismatch";
        proofSamples++;
        if (outcome.equals("matched") || outcome.equals("matched_preceding")) {
            proofMatches++;
            if (hit.matchedPreceding) proofPrecedingMatches++;
        } else if (outcome.equals("pixel_mismatch")) proofMismatches++;
        else proofUnavailable++;
        if (outcome.equals("ambiguous")) proofAmbiguous++;
        else if (outcome.equals("match_incomplete")) proofIncomplete++;
        else if (outcome.equals("projection_changed")) proofProjectionChanged++;
        else if (outcome.equals("revision_changed")) proofRevisionChanged++;
        else if (outcome.equals("capture_expired")) proofExpired++;
        else if (outcome.equals("copy_or_match_failed")) proofCopyFailed++;
        proofConflictDifferenceMask |= captured.conflictDifferenceMask;
        if (captured.conflictScope.equals("within_tile")) proofWithinTileConflicts++;
        else if (captured.conflictScope.equals("cross_tile")) proofCrossTileConflicts++;
        proofCallbackTrials += captured.callbackTrials;
        proofPatternRejected += captured.patternRejectedTrials;
        proofPatternMask |= captured.patternRejectMask;
        proofPixelMismatches += captured.pixelMismatches.size();
        proofGeometryUnobservable += captured.unobservableGeometry.size();
        if (captured.callbackTrials > 0) proofCallbackExpanded++;
        if (captured.callbackRevisionStatus.equals("geometry_unavailable")) proofCallbackGeometry++;
        else if (captured.callbackRevisionStatus.equals("trial_budget")) proofCallbackBudget++;
        else if (captured.callbackRevisionStatus.equals("later_tile_revision")) proofCallbackLate++;
        if (lastProofLog != Long.MIN_VALUE && now >= lastProofLog && now - lastProofLog < 2000) return;
        lastProofLog = now;
        long edgeSource = outcome.equals("matched") && hit != null && hit.matchedUpperEdge && !captured.equivalentOwners
                ? StockTurnTextures.diagnosticSourceToken(hit.texture) : -1;
        try { NavigationBridgeClient.reportDiagnostic("turn-proof outcome=" + outcome
                + "; epoch=" + epoch + "; samples=" + proofSamples + "; matched=" + proofMatches
                + "; matched_preceding=" + proofPrecedingMatches + "; mismatched=" + proofMismatches
                + "; unavailable=" + proofUnavailable
                + "; ambiguous_samples=" + proofAmbiguous + "; incomplete_samples=" + proofIncomplete
                + "; projection_changed_samples=" + proofProjectionChanged
                + "; revision_changed_samples=" + proofRevisionChanged
                + "; expired_samples=" + proofExpired + "; copy_failed_samples=" + proofCopyFailed
                + "; conflict_scope=" + captured.conflictScope
                + "; conflict_difference_mask=" + captured.conflictDifferenceMask
                + "; window_conflict_difference_mask=" + proofConflictDifferenceMask
                + "; within_tile_conflicts=" + proofWithinTileConflicts
                + "; cross_tile_conflicts=" + proofCrossTileConflicts
                + "; equivalent_owner_group=" + captured.equivalentOwners
                + "; equivalent_owner_count=" + (captured.equivalentOwners ? captured.proofGroup.size() : 0)
                + "; trials=" + captured.trialCount
                + "; preceding_trials=" + captured.precedingTrials + "; crop_pixels=" + captured.cropPixels
                + "; historical_trials=" + captured.historicalTrials
                + "; callback_trials=" + captured.callbackTrials
                + "; callback_geometry_trials=" + captured.callbackGeometryTrials
                + "; callback_geometry_reason=" + captured.callbackGeometryReason
                + "; callback_revision_status=" + captured.callbackRevisionStatus
                + "; window_callback_trials=" + proofCallbackTrials
                + "; callback_expanded_samples=" + proofCallbackExpanded
                + "; callback_geometry_unknown_samples=" + proofCallbackGeometry
                + "; callback_budget_unknown_samples=" + proofCallbackBudget
                + "; callback_later_revision_samples=" + proofCallbackLate
                + "; candidate_kind=" + (hit == null ? "none" : hit.texture.combined ? "combined" : "standalone")
                + "; candidate_size=" + (hit == null ? "0x0" : hit.texture.bitmap.getWidth() + "x" + hit.texture.bitmap.getHeight())
                + "; candidate_payload_ready=" + (hit != null && !hit.texture.card.isEmpty())
                + "; pattern_ready_trials=" + captured.patternReadyTrials
                + "; pattern_rejected_trials=" + captured.patternRejectedTrials
                + "; pattern_reject_mask=" + captured.patternRejectMask
                + "; pixel_mismatch_trials=" + captured.pixelMismatches.size()
                + "; pixel_unknown_trials=" + captured.pixelUnknownTrials
                + "; geometry_unobservable_trials=" + captured.unobservableGeometry.size()
                + "; window_geometry_unobservable_trials=" + proofGeometryUnobservable
                + "; matched_upper_edge=" + (hit != null && hit.matchedUpperEdge)
                + "; upper_edge_source=" + edgeSource
                + "; window_pattern_rejected_trials=" + proofPatternRejected
                + "; window_pattern_reject_mask=" + proofPatternMask
                + "; window_pixel_mismatch_trials=" + proofPixelMismatches
                + eligibilityDiagnostic(captured)
                + "; first_acquisition=" + !captured.hadProofAtRequest
                + "; capture_scene_change=" + captured.captureChange
                + "; match_work=" + (captured.work == null ? 0 : captured.work.used())
                + "; match_budget=" + MAX_CAPTURE_WORK
                + "; history_budget_fallback=" + captured.historyBudgetFallback
                + "; matched_history=" + (hit != null && !captured.textures.contains(hit.texture))
                + "; viewport=" + captured.width + "x" + captured.height
                + "; capture_ms=" + Math.max(0, now - at) + "; retained=" + (latest != null)
                + "; proof_age_ms=" + (latest == null ? -1 : Math.max(0, now - latest.sampledAt))
                + "; physical_display=unknown");
        } catch (Throwable ignored) { /* Proof and retry scheduling never depend on telemetry. */ }
        proofSamples = proofMatches = proofPrecedingMatches = proofMismatches = proofUnavailable = 0;
        proofAmbiguous = proofIncomplete = proofProjectionChanged = proofRevisionChanged
                = proofExpired = proofCopyFailed = 0;
        proofConflictDifferenceMask = proofWithinTileConflicts = proofCrossTileConflicts = 0;
        proofCallbackTrials = proofCallbackExpanded = proofCallbackGeometry
                = proofCallbackBudget = proofCallbackLate = 0;
        proofPatternRejected = proofPatternMask = proofPixelMismatches = proofGeometryUnobservable = 0;
    }

    private static String eligibilityDiagnostic(ObservedScene captured) {
        return "; turn_points=" + captured.turns.size() + "; reserved_pairs=" + captured.reservedPairs
                + "; measured_pairs=" + captured.measuredPairs + "; budget_reason=" + captured.budgetReason + "; edge_trials=" + captured.edgeTrials + "; candidate_pairs=" + captured.candidatePairs
                + "; projection_missing=" + captured.projectionMissing + "; projection_outside=" + captured.projectionOutside
                + "; lane_excluded=" + captured.laneExcluded + "; recycled_excluded=" + captured.recycledExcluded
                + "; clipped_excluded=" + captured.clippedExcluded + "; clipped_sides=" + captured.clippedSides;
    }

    private void reportAcquisition(ObservedScene captured, String outcome) {
        preflightSamples++;
        long now = SystemClock.elapsedRealtime();
        // Shares the proof-summary throttle: no extra readback, per-trial events or
        // additional periodic log stream when preflight and successful copies alternate.
        if (lastProofLog != Long.MIN_VALUE && now >= lastProofLog && now - lastProofLog < 2000) return;
        lastProofLog = now;
        try { NavigationBridgeClient.reportDiagnostic("turn-acquisition outcome=" + outcome
                + "; epoch=" + epoch + "; preflight_samples=" + preflightSamples
                + eligibilityDiagnostic(captured) + "; history_budget_fallback=" + captured.historyBudgetFallback
                + "; viewport=" + captured.width + "x" + captured.height + "; physical_display=unknown");
        } catch (Throwable ignored) { /* Never change source availability for telemetry. */ }
        preflightSamples = 0;
    }

    private void discard(String cause) {
        if (latest != null) transition("hidden; cause=" + cause
                + "; ageMs=" + (SystemClock.elapsedRealtime() - latest.sampledAt)
                + "; revision=" + latest.texture.revision + "; misses=" + consecutiveMisses
                + "; binding_detail=" + (cause.equals("binding_changed") ? bindingChange : "none"));
        latest = null;
        scene = null;
        consecutiveMisses = 0;
    }

    private static void transition(String detail) {
        Log.d("NatroTurnMap", detail);
        NavigationBridgeClient.reportDiagnostic("turn-balloon " + detail);
    }

    private void reason(String text) {
        long now = SystemClock.elapsedRealtime();
        if (!text.equals(lastReason) && now-lastLog >= 2000) {
            Log.d("NatroTurnMap", text);
            NavigationBridgeClient.reportDiagnostic("turn-source " + text);
            lastReason = text;
            lastLog = now;
        }
    }
}
