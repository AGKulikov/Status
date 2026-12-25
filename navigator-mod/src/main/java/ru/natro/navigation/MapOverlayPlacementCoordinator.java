/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.graphics.RectF;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Chooses a stable screen-facing side for Natro balloons sharing one MapWindow.
 *
 * <p>The exact source coordinate never moves. Centred camera signs and the vehicle cursor reserve
 * their screen footprint. Movable lane/traffic-light cards then score all eight stock Yandex leg
 * positions against the viewport, those fixed objects, other cards and the projected active-route
 * corridor. Because route points are projected for the current MapWindow, camera azimuth, tilt and
 * zoom are accounted for without guessing a geographical left/right side.</p>
 */
final class MapOverlayPlacementCoordinator {
    static final String OWNER_LANES = "lanes";
    static final String OWNER_TRAFFIC_LIGHTS = "traffic_lights";
    static final String OWNER_CAMERAS = "cameras";
    static final String OWNER_SPEED_BUMPS = "speed_bumps";
    static final String OWNER_ROUTE_TRAFFIC_LIGHTS = "route_traffic_lights";
    private static final String OWNER_CURSOR = "cursor";

    private static final float VIEWPORT_MARGIN_PX = 6f;
    private static final float ITEM_MARGIN_PX = 8f;
    private static final float ROUTE_CLEARANCE_PX = 9f;
    /** Bounded approach scan protects a looping/S-shaped road without projecting a whole route. */
    private static final int ROUTE_APPROACH_SEGMENTS = 64;
    private static final int ROUTE_AFTER_EVENT_SEGMENTS = 48;
    private static final double OUT_OF_BOUNDS_WEIGHT = 50_000d;
    private static final double OVERLAP_WEIGHT = 200d;
    private static final double ROUTE_APPROACH_WEIGHT = 8_000d;
    private static final double ROUTE_FORWARD_WEIGHT = 12_000d;
    /** A short turn is more safety-critical than the same number of straight hidden pixels. */
    private static final double ROUTE_TURN_BONUS = 2.5d;
    /** Prevents one-pixel score noise from making a balloon alternate between two sides. */
    private static final double SLOT_CHANGE_PENALTY = 30_000d;
    private static final String[] PLACEMENT_LEG_NAMES = {
            "LEFT_CENTER", "RIGHT_CENTER", "BOTTOM_LEFT", "BOTTOM_RIGHT",
            "TOP_LEFT", "TOP_RIGHT", "BOTTOM_CENTER", "TOP_CENTER"
    };
    private static final Candidate CENTER = new Candidate(.50f, .50f, "CENTER");
    private static final Candidate[] RIGHT_FIRST_CANDIDATES = {
            new Candidate(-.08f, .50f, "LEFT_CENTER"),
            new Candidate(1.08f, .50f, "RIGHT_CENTER"),
            new Candidate(-.05f, 1.05f, "BOTTOM_LEFT"),
            new Candidate(1.05f, 1.05f, "BOTTOM_RIGHT"),
            new Candidate(-.05f, -.05f, "TOP_LEFT"),
            new Candidate(1.05f, -.05f, "TOP_RIGHT"),
            new Candidate(.50f, 1.08f, "BOTTOM_CENTER"),
            new Candidate(.50f, -.08f, "TOP_CENTER")
    };
    private static final Candidate[] LEFT_FIRST_CANDIDATES = {
            RIGHT_FIRST_CANDIDATES[1], RIGHT_FIRST_CANDIDATES[0],
            RIGHT_FIRST_CANDIDATES[3], RIGHT_FIRST_CANDIDATES[2],
            RIGHT_FIRST_CANDIDATES[5], RIGHT_FIRST_CANDIDATES[4],
            RIGHT_FIRST_CANDIDATES[6], RIGHT_FIRST_CANDIDATES[7]
    };

    private final ArrayList<Reservation> reservations = new ArrayList<>();
    private final ArrayList<RoutePoint> routePoints = new ArrayList<>();
    private final boolean hud;

    MapOverlayPlacementCoordinator() { this(false); }

    MapOverlayPlacementCoordinator(boolean hud) {
        this.hud = hud;
    }

    private Object mapWindow;
    private int viewportWidth;
    private int viewportHeight;
    private long routeEpoch = Long.MIN_VALUE;
    private boolean routeActive;
    private int currentRouteSegmentIndex = -1;
    private double currentRouteSegmentPosition = Double.NaN;
    private double vehicleLatitude = Double.NaN;
    private double vehicleLongitude = Double.NaN;
    private int cursorFootprintPx;
    private float[][] projectedRoutePoints;
    private String diagnosticProfile = "unknown";
    private String optionalFailure = "none";
    private final ArrayList<RectF> protectedAreas = new ArrayList<>();
    private float[] viewportMask;

    /** Runtime app composition, in this MapWindow's physical pixels; no settings are changed. */
    void setProtectedAreas(float[] viewport, float[] rectangles) {
        if (!java.util.Arrays.equals(viewportMask, viewport)) invalidateRoomGeometry();
        viewportMask = null;
        if (viewport != null && (viewport.length == 7 || viewport.length == 11)) {
            boolean finite = true;
            for (int i = 0; i < 7; i++) finite &= Float.isFinite(viewport[i]);
            // An explicit empty clip means the TextureView is hidden/not yet visible. It is
            // different from a legacy sender supplying no composition information at all.
            if (finite && viewport[2] >= viewport[0] && viewport[3] >= viewport[1]) {
                // Only the paired cluster may widen the attachment envelope.
                // Validate against the worst-case 75% fade, even for a malformed
                // sender. All legacy views keep their original seven values.
                boolean extra = !hud && viewport.length == 11 && viewport[2] > viewport[0]
                        && viewport[3] > viewport[1] && viewport[7] + .001f >= .75f * viewport[0]
                        && viewport[8] + .001f >= .75f * viewport[1] && viewport[7] <= viewport[0]
                        && viewport[8] <= viewport[1] && viewport[9] >= viewport[2]
                        && viewport[10] >= viewport[3]
                        && viewport[9] <= viewportWidth - .75f * (viewportWidth - viewport[2]) + .001f
                        && viewport[10] <= viewportHeight - .75f * (viewportHeight - viewport[3]) + .001f;
                viewportMask = java.util.Arrays.copyOf(viewport, extra ? 11 : 7);
            }
        }
        protectedAreas.clear();
        if (rectangles == null) return;
        for (int i = 0; i + 3 < Math.min(rectangles.length, 256); i += 4) {
            float l = rectangles[i], t = rectangles[i + 1], r = rectangles[i + 2], b = rectangles[i + 3];
            if (Float.isFinite(l) && Float.isFinite(t) && Float.isFinite(r) && Float.isFinite(b)
                    && r > l && b > t) protectedAreas.add(new RectF(l, t, r, b));
        }
    }

    void setDiagnosticProfile(String profile) { diagnosticProfile = profile; }
    String diagnosticContext() {
        int maskHash = 1;
        for (RectF rect : protectedAreas) {
            maskHash = 31 * maskHash + Float.floatToIntBits(rect.left);
            maskHash = 31 * maskHash + Float.floatToIntBits(rect.top);
            maskHash = 31 * maskHash + Float.floatToIntBits(rect.right);
            maskHash = 31 * maskHash + Float.floatToIntBits(rect.bottom);
        }
        return "profile=" + diagnosticProfile + ", viewport=" + viewportWidth + "x" + viewportHeight
                + ", protected_count=" + protectedAreas.size()
                + ", protected_hash=" + Integer.toHexString(maskHash)
                + ", clip=" + (viewportMask == null ? "unknown"
                : viewportMask[2] <= viewportMask[0] || viewportMask[3] <= viewportMask[1] ? "empty" : "bounded");
    }
    private float rejectedX, rejectedY, rejectedWidth, rejectedHeight;
    private float plannedTipX = Float.NaN, plannedTipY = Float.NaN;
    private int rejectedSegment;
    private Footprint lastVisibleTurn;
    private float lastVisibleX, lastVisibleY;
    // One byte per actual candidate. No strings, route IDs or world points on the draw path.
    private final byte[] rejectedSlots = new byte[(Footprint.LAST_FAR + 1) * PLACEMENT_LEG_NAMES.length];

    // Two bounded probes. Do not retain reservations, placement keys or map coordinates.
    private static final class CentreProbe {
        String state;
        String lowerBound, upperBound;
        int low, high;
        Footprint measured;

        void reset() {
            state = "untried";
            low = high = 0;
            lowerBound = upperBound = "limit";
            measured = null;
        }
    }

    private String centreScan = "inactive";
    private Footprint centreSource;
    private final CentreProbe[] centreProbes = {new CentreProbe(), new CentreProbe()};

    private static String centreBlocker(String owner) {
        switch (owner) {
            case "app_overlay": return "app";
            case OWNER_CURSOR: case OWNER_CAMERAS: case OWNER_TRAFFIC_LIGHTS:
            case OWNER_LANES: case OWNER_ROUTE_TRAFFIC_LIGHTS: case OWNER_SPEED_BUMPS:
            case "destination": case "route_events": return owner;
            default: return "other";
        }
    }

    String centreDiagnostic() {
        StringBuilder out = new StringBuilder(128);
        out.append("; centre_scan=").append(centreScan);
        if (centreSource == null) return out.toString();
        out.append("; centre_src_px=").append(centreSource.width).append(',').append(centreSource.height);
        RectF b = centreSource.collisionBody;
        if (b != null) out.append(',').append(b.right - b.left).append(',').append(b.bottom - b.top);
        for (int i = 0; i < centreProbes.length; i++) {
            CentreProbe probe = centreProbes[i];
            out.append("; centre_").append(Footprint.CENTRE_SPANS[i]).append('=').append(probe.state);
            if (probe.measured == null) continue;
            Footprint f = probe.measured;
            out.append(',').append(probe.low).append(',').append(probe.high)
                    .append(',').append(f.variant).append(',').append(f.width).append(',').append(f.height)
                    .append(',').append(f.maskedRows);
            if ("no_gap".equals(probe.state)) out.append(',').append(probe.lowerBound)
                    .append(',').append(probe.upperBound);
        }
        return out.toString();
    }

    String turnGeometry(String placement) {
        if (Float.isFinite(plannedTipX) && ("anchor_clipped".equals(placement)
                || ("waiting_for_stable_room".equals(placement) || "none".equals(placement))
                && viewportMask != null && viewportMask.length == 11)) {
            String tip = "; tip_px=" + plannedTipX + "," + plannedTipY
                    + "; body_area_px=" + safeLeft() + "," + safeTop() + "," + safeRight() + "," + safeBottom()
                    + "; tip_mask_px=" + java.util.Arrays.toString(viewportMask)
                    + "; in_fade=" + inSoftStrip(plannedTipX, plannedTipY);
            return "tested".equals(centreScan) ? tip + centreDiagnostic() : tip;
        }
        if (placement.startsWith("body_clipped:")) return rejectedTurnGeometry();
        if ("approach_moving".equals(placement)
                || (("waiting_for_stable_room".equals(placement) || "none".equals(placement))
                    && "tested".equals(centreScan))) return centreDiagnostic();
        return "";
    }

    private void rejectSlot(Footprint f, char code) {
        if (f.variant < 0 || f.variant > Footprint.LAST_FAR) return;
        if (f.shiftedCentre()) {
            CentreProbe probe = centreProbes[f.centreIndex()];
            probe.measured = f;
            probe.state = code == 'V' ? "viewport" : code == 'B' ? "body"
                    : code == 'C' ? "cursor" : code == 'P' ? "motion"
                    : code == 'R' ? "route" : "stem";
        }
        for (int i = 0; i < PLACEMENT_LEG_NAMES.length; i++) {
            if (PLACEMENT_LEG_NAMES[i].equals(f.legName)) {
                rejectedSlots[f.variant * PLACEMENT_LEG_NAMES.length + i] = (byte) code;
                return;
            }
        }
    }

    String lastOptionalFailure() { return optionalFailure; }
    // Called only on entry to a rejected turn state. Reservation keys may contain
    // road or camera identifiers, so include only pixel geometry and layer names.
    String rejectedTurnGeometry() {
        StringBuilder out = new StringBuilder(512);
        out.append("; turn_px=").append(rejectedX).append(',').append(rejectedY)
                .append("; body_px=").append(rejectedWidth).append(',').append(rejectedHeight)
                .append(centreDiagnostic())
                .append("; light_request=").append(lightPreference != null)
                .append("; mask_px=").append(java.util.Arrays.toString(viewportMask))
                .append("; obstacles_px=");
        int count = 0;
        for (Reservation item : reservations) {
            if ("primary_turn".equals(item.owner)) continue;
            if (++count > 160) { out.append("|truncated"); break; }
            if (count > 1) out.append('|');
            RectF r = item.bounds;
            out.append("app_overlay".equals(item.owner) ? "app" : item.owner)
                    .append(':').append(r.left).append(',').append(r.top)
                    .append(',').append(r.right).append(',').append(r.bottom);
        }
        // Only evaluated on a rejected-state transition. Entries follow placementLegNames().
        // V viewport, B body, S stem, C cursor, R route, P prediction, L separate lanes.
        out.append("; slot_veto=");
        int step = PLACEMENT_LEG_NAMES.length;
        for (int pos = 0; pos < rejectedSlots.length; pos += step) {
            int j = 0;
            while (j < step && rejectedSlots[pos + j] == 0) j++;
            if (j == step) continue;
            out.append(pos / step).append(':');
            for (j = 0; j < step; j++) {
                byte value = rejectedSlots[pos + j];
                out.append(value == 0 ? '.' : (char) value);
            }
            out.append('|');
        }
        out.append("; last_visible_px=");
        if (lastVisibleTurn == null) out.append("none");
        else {
            Footprint f = lastVisibleTurn;
            RectF body = f.collisionBounds(rect(lastVisibleX, lastVisibleY, f.width, f.height,
                    new Candidate(f.anchorX, f.anchorY, f.legName)));
            out.append(f.variant).append(',').append(f.legName).append(',')
                    .append(lastVisibleX).append(',').append(lastVisibleY).append(',')
                    .append(body.left).append(',').append(body.top).append(',')
                    .append(body.right).append(',').append(body.bottom);
        }
        out.append("; local_route_px=");
        if (routeActive && rejectedSegment >= 0 && rejectedSegment < routePoints.size()) {
            for (int i = -4; i <= 5; i++) {
                float[] xy = projectedRoutePoint(rejectedSegment + i);
                if (i > -4) out.append('|');
                if (xy == null) out.append('-');
                else out.append(Math.round(xy[0])).append(',').append(Math.round(xy[1]));
            }
        }
        return out.toString();
    }
    int viewportWidth() { return viewportWidth; }
    int viewportHeight() { return viewportHeight; }
    boolean isHud() { return hud; }

    void attach(Object nextMapWindow, int width, int height) {
        invalidateRoomGeometry();
        resetTurnPlan();
        mapWindow = nextMapWindow;
        viewportWidth = Math.max(1, width);
        viewportHeight = Math.max(1, height);
        reservations.clear();
        projectedRoutePoints = null;
        protectedAreas.clear();
        viewportMask = null;
    }

    void detach() {
        reservations.clear();
        invalidateRoomGeometry();
        resetTurnPlan();
        mapWindow = null;
        viewportWidth = 0;
        viewportHeight = 0;
        projectedRoutePoints = null;
        protectedAreas.clear();
        viewportMask = null;
    }

    /** Caches immutable route coordinates once per route epoch; no MapKit object is retained. */
    void updateRoute(long nextRouteEpoch, Object drivingRoute) {
        if (drivingRoute != null && nextRouteEpoch == routeEpoch && !routePoints.isEmpty()) return;
        invalidateRoomGeometry();
        resetTurnPlan();
        routeEpoch = nextRouteEpoch;
        routePoints.clear();
        projectedRoutePoints = null;
        if (drivingRoute == null) return;
        try {
            Object geometry = invoke(drivingRoute, "getGeometry", new Class<?>[0]);
            Object rawPoints = geometry == null ? null
                    : invoke(geometry, "getPoints", new Class<?>[0]);
            if (!(rawPoints instanceof List)) return;
            for (Object point : (List<?>) rawPoints) {
                double latitude = Double.NaN;
                double longitude = Double.NaN;
                try {
                    latitude = ((Number) invoke(
                            point, "getLatitude", new Class<?>[0])).doubleValue();
                    longitude = ((Number) invoke(
                            point, "getLongitude", new Class<?>[0])).doubleValue();
                } catch (Throwable invalidPoint) {
                    // Keep a placeholder below so every later segment index still lines up.
                }
                // Preserve list indices even if one transient wrapper is invalid: Windshield
                // PolylinePosition.segmentIndex refers to this exact original point sequence.
                routePoints.add(new RoutePoint(latitude, longitude));
            }
        } catch (Throwable unavailable) {
            routePoints.clear();
        }
    }

    /** Supplies current progress and the real cursor footprint for collision protection. */
    void updateNavigationState(boolean active, boolean progressValid, int segmentIndex,
                               double segmentPosition, double latitude, double longitude,
                               int cursorSizePx) {
        routeActive = active;
        if (!active || !progressValid) invalidateRoomGeometry();
        currentRouteSegmentIndex = active && progressValid ? Math.max(0, segmentIndex) : -1;
        currentRouteSegmentPosition = active && progressValid
                ? Math.max(0d, Math.min(1d, segmentPosition)) : Double.NaN;
        vehicleLatitude = latitude;
        vehicleLongitude = longitude;
        cursorFootprintPx = active && validCoordinate(latitude, longitude)
                ? Math.max(0, cursorSizePx) : 0;
    }

    /** Starts one deterministic high-to-low priority placement pass. */
    void beginLayout() {
        laneOptions.clear();
        otherLane = false;
        lightPreference = null;
        reservations.clear();
        projectedRoutePoints = routePoints.isEmpty()
                ? null : new float[routePoints.size()][];
        for (int i = 0; i < protectedAreas.size(); i++) {
            reservations.add(new Reservation("app_overlay", Integer.toString(i), new RectF(protectedAreas.get(i))));
        }
        if (cursorFootprintPx <= 0 || !validCoordinate(vehicleLatitude, vehicleLongitude)) return;
        float[] screen = projectOrNull(vehicleLatitude, vehicleLongitude);
        if (screen == null) return;
        RectF occupied = rect(screen[0], screen[1], cursorFootprintPx,
                cursorFootprintPx, CENTER);
        occupied.inset(-ITEM_MARGIN_PX, -ITEM_MARGIN_PX);
        reservations.add(new Reservation(OWNER_CURSOR, OWNER_CURSOR, occupied));
    }

    void clearOwner(String owner) {
        for (int index = reservations.size() - 1; index >= 0; index--) {
            if (owner.equals(reservations.get(index).owner)) reservations.remove(index);
        }
    }

    void clearReservation(String owner, String key) {
        for (int i = reservations.size() - 1; i >= 0; i--) {
            Reservation item = reservations.get(i);
            if (owner.equals(item.owner) && key.equals(item.key)) reservations.remove(i);
        }
    }

    // A second turn can become current at 21 m. Only retain screen observations for its
    // exact route position. There is no future icon, reservation, or transfer of artwork.
    // Extra camera and upload passes can run much faster than the ordinary
    // 200 ms cadence. Keep those samples too, including short obstructions.
    private final RoomFrame[] following = new RoomFrame[16];
    private int followingCount, followingWrite, followingSegment;
    private long followingEpoch, roomGeometryRevision;
    private double followingFraction, followingLatitude, followingLongitude;
    private String followingAction;
    private static final long MAX_OBSERVATION_GAP_MS = 300L;
    private static final class RoomFrame {
        long at;
        float x, y;
        int used;
        final float[] obstacles = new float[4 * 128];
    }

    // A layout already waiting for its upload may have consumed the old
    // observations. Revoke that credit too, even if the clip changes back.
    private void invalidateRoomGeometry() {
        roomGeometryRevision++;
        forgetFollowingRoom();
    }

    long roomGeometryRevision() { return roomGeometryRevision; }

    void forgetFollowingRoom() {
        followingCount = followingWrite = 0;
        followingAction = null;
    }

    private boolean sameFollowing(long epoch, int segment, double fraction, double lat,
                                  double lon, String action) {
        return followingCount > 0 && followingEpoch == epoch && followingSegment == segment
                && followingFraction == fraction && followingLatitude == lat
                && followingLongitude == lon && action != null && action.equals(followingAction);
    }

    void observeFollowingRoom(long now, long epoch, int segment, double fraction, double lat,
                              double lon, String action) {
        float[] p = projectOrNull(lat, lon);
        if (!routeActive || currentRouteSegmentIndex < 0 || p == null || p[0] < 0f
                || p[0] >= viewportWidth || p[1] < 0f || p[1] >= viewportHeight) {
            forgetFollowingRoom();
            return;
        }
        if (!sameFollowing(epoch, segment, fraction, lat, lon, action)) forgetFollowingRoom();
        followingEpoch = epoch;
        followingSegment = segment;
        followingFraction = fraction;
        followingLatitude = lat;
        followingLongitude = lon;
        followingAction = action;
        RoomFrame frame = following[followingWrite];
        if (frame == null) following[followingWrite] = frame = new RoomFrame();
        frame.at = now;
        frame.x = p[0];
        frame.y = p[1];
        frame.used = 0;
        for (int i = 0; i < reservations.size(); i++) {
            Reservation r = reservations.get(i);
            // The outgoing maneuver cannot coexist with its successor.
            if ("primary_turn".equals(r.owner)) continue;
            if (frame.used == frame.obstacles.length) {
                forgetFollowingRoom();
                return;
            }
            frame.obstacles[frame.used++] = r.bounds.left;
            frame.obstacles[frame.used++] = r.bounds.top;
            frame.obstacles[frame.used++] = r.bounds.right;
            frame.obstacles[frame.used++] = r.bounds.bottom;
        }
        followingWrite = (followingWrite + 1) % following.length;
        followingCount = Math.min(followingCount + 1, following.length);
    }

    /** Reprojecting historical points with today's camera would be wrong. Check the
     * newly measured body at the actual pixel of the successor in each completed pass. */
    long followingRoomMs(long now, long requiredMs, long epoch, int segment, double fraction,
                         double lat, double lon, String action, Footprint f, boolean combined) {
        // Historical samples predate the longer leader guard. Require a live window for it.
        if (f == null || f.variant >= 10 || !sameFollowing(epoch, segment, fraction, lat, lon, action)) return 0L;
        long newer = now;
        for (int offset = 1; offset <= followingCount; offset++) {
            RoomFrame frame = following[(followingWrite + following.length - offset) % following.length];
            if (newer < frame.at || newer - frame.at > MAX_OBSERVATION_GAP_MS) break;
            RectF body = f.collisionBounds(rect(frame.x, frame.y, f.width, f.height,
                    new Candidate(f.anchorX, f.anchorY, f.legName)));
            if (!insideSafeViewport(body)
                    || entryAnchorFailure(frame.x, frame.y, body.bottom - body.top, combined) != null)
                break;
            if (combined && inSoftStrip(frame.x, frame.y))
                body = attachmentBounds(frame.x, frame.y, body);
            for (int i = 0; i < frame.used; i += 4) {
                if (body.left < frame.obstacles[i + 2] && body.right > frame.obstacles[i]
                        && body.top < frame.obstacles[i + 3] && body.bottom > frame.obstacles[i + 1])
                    return now - newer;
            }
            if (now - frame.at >= requiredMs) return requiredMs;
            newer = frame.at;
        }
        return now - newer;
    }

    // One map, one current maneuver. Motion guides selection only; a forecast never authorizes
    // drawing over a real reservation, bypassing the 400 ms gate or keeping an expired image.
    private final java.util.HashMap<String, RectF> previousObstacles = new java.util.HashMap<>();
    private long observedAt = -1;
    private float turnX, turnY;
    private RectF lightPreference;
    private final ArrayList<RectF> laneOptions = new ArrayList<>(8);
    private boolean otherLane;

    // Preview the actual lane texture in this map only. These are soft alternatives,
    // never reservations. Hiding the lane or changing its source clears them next pass.
    void previewLaneSlots(double latitude, double longitude, List<Footprint> footprints) {
        laneOptions.clear();
        otherLane = footprints != null && !footprints.isEmpty();
        if (!otherLane) return;
        float[] point = projectOrNull(latitude, longitude);
        if (point == null) return;
        for (Footprint f : footprints) {
            if (f == null || !f.isUsable()) continue;
            RectF b = rect(point[0], point[1], f.width, f.height,
                    new Candidate(f.anchorX, f.anchorY, f.legName));
            if (insideSafeViewport(b) && !overlapsReservation(b)) {
                b.inset(-ITEM_MARGIN_PX, -ITEM_MARGIN_PX);
                laneOptions.add(b);
            }
        }
    }

    private boolean consumesLastLaneSlot(RectF body, RectF arm) {
        if (laneOptions.isEmpty()) return false;
        for (RectF lane : laneOptions) {
            if (overlapArea(lane, body) == 0 && (arm == null || overlapArea(lane, arm) == 0)) return false;
        }
        return true;
    }

    void resetTurnPlan() {
        plannedTipX = plannedTipY = Float.NaN;
        lastVisibleTurn = null;
        previousObstacles.clear();
        observedAt = -1;
        lightPreference = null;
    }

    /**
     * The previous approach kept a legal slot until the first frame it became illegal.
     * With a ~200 ms upload and a second layout pass, that always left a visible hole.
     * Sample relative motion of the body and each obstacle on this viewport. Do not mix
     * moving camera pins with stationary widgets, different maneuvers or large camera jumps.
     */
    final class TurnPlan {
        private final String owner;
        private final double latitude, longitude, position;
        private final int segment;
        private final float[] screen;
        private final Footprint previous;
        private final float dx, dy;
        private int clipped, occupied;
        private String blocker = "none";
        private RectF bestBody, requestedBody, priorBody;
        private Footprint best;
        private double bestCost = Double.POSITIVE_INFINITY, requestCost = Double.POSITIVE_INFINITY;
        private boolean threatened, cursorEdge, laneConflict;
        private long historyAt, historyRequired, bestHistory;
        private boolean historyCombined;
        // Never admit a new sign behind another pin. An already visible sign
        // can switch to a cursor-masked arm while its old slot is still safe.
        boolean continuingVisibleTurn;

        // Only for the first appearance at 10–19 m. Rank already measured
        // clear positions by their uninterrupted history, before breaking ties
        // by ordinary placement cost. Never prefer a risk to the route or a lane.
        void preferFollowingRoom(long epoch, String action, long now, long requiredMs, boolean combined) {
            if (!sameFollowing(epoch, segment, position, latitude, longitude, action)) return;
            historyAt = now;
            historyRequired = requiredMs;
            historyCombined = combined;
        }

        TurnPlan(String owner, double latitude, double longitude, int segment, double position,
                 Footprint previous, long now) {
            this.owner = owner;
            rejectedWidth = rejectedHeight = 0f;
            rejectedSegment = segment;
            centreScan = "inactive";
            centreSource = null;
            for (CentreProbe probe : centreProbes) probe.reset();
            java.util.Arrays.fill(rejectedSlots, (byte) 0);
            this.latitude = latitude;
            this.longitude = longitude;
            this.segment = segment;
            this.position = position;
            this.previous = previous;
            lightPreference = null;
            float[] point = projectOrNull(latitude, longitude);
            plannedTipX = point == null ? Float.NaN : point[0];
            plannedTipY = point == null ? Float.NaN : point[1];
            screen = point != null && point[0] >= 0 && point[0] < viewportWidth
                    && point[1] >= 0 && point[1] < viewportHeight ? point : null;
            if (screen == null) {
                resetTurnPlan();
                dx = dy = 0;
                return;
            }
            long dt = now - observedAt;
            float horizon = observedAt >= 0 && dt >= 45 && dt <= 600
                    && Math.abs(turnX - screen[0]) <= 64 && Math.abs(turnY - screen[1]) <= 64
                    ? 450f / dt : 0f;
            dx = bounded((screen[0] - turnX) * horizon);
            dy = bounded((screen[1] - turnY) * horizon);
            // Bound history even if a map shows an unusual number of route events.
            for (Reservation item : reservations) {
                RectF last = horizon == 0 ? null : previousObstacles.get(item.owner + ":" + item.key);
                item.relativeX = item.relativeY = item.relativeRight = item.relativeBottom = 0f;
                if (last == null) continue;
                item.relativeX = bounded((screen[0] - turnX - (item.bounds.left - last.left)) * horizon);
                item.relativeY = bounded((screen[1] - turnY - (item.bounds.top - last.top)) * horizon);
                // An app widget or traffic light can grow towards the turn with
                // its left/top still fixed. Each edge has its own relative motion.
                item.relativeRight = bounded((screen[0] - turnX - (item.bounds.right - last.right)) * horizon);
                item.relativeBottom = bounded((screen[1] - turnY - (item.bounds.bottom - last.bottom)) * horizon);
            }
            if (observedAt < 0 || dt >= 45 || dt < 0) {
                previousObstacles.clear();
                for (Reservation item : reservations) {
                    if (previousObstacles.size() == 128) break;
                    if (!owner.equals(item.owner)) previousObstacles.put(item.owner + ":" + item.key, item.bounds);
                }
                observedAt = now;
                turnX = screen[0];
                turnY = screen[1];
            }
        }

        private float bounded(float pixels) {
            return Math.max(-48f, Math.min(48f, pixels));
        }

        // Use the same projection that keep(), consider() and the motion test will use.
        // Combined signs reserve their measured body at the chosen leg, not above the tip.
        String entryFailure(double meters, boolean combined, List<Footprint> candidates) {
            if (candidates.isEmpty()) return "no_artwork";
            float height = 0;
            if (!combined) {
                for (Footprint f : candidates) {
                    RectF body = f.collisionBody;
                    height = Math.max(height, body == null ? f.height : body.bottom - body.top);
                }
            }
            return approachFailure(screen, meters, (int) Math.ceil(height), combined);
        }

        private boolean risk(RectF body) {
            return risk(body, false);
        }

        private boolean risk(RectF body, boolean panelsOnly) {
            return risk(body, panelsOnly, false);
        }

        private boolean risk(RectF body, boolean panelsOnly, boolean movingLightRequest) {
            if (!panelsOnly && (dx != 0 || dy != 0) && !insideSafeViewport(new RectF(body.left + dx, body.top + dy,
                    body.right + dx, body.bottom + dy))) return true;
            for (Reservation r : reservations) {
                if (panelsOnly && !"app_overlay".equals(r.owner)) continue;
                if (movingLightRequest && OWNER_TRAFFIC_LIGHTS.equals(r.owner)) continue;
                if (owner.equals(r.owner) || (r.relativeX == 0 && r.relativeY == 0
                        && r.relativeRight == 0 && r.relativeBottom == 0)) continue;
                // Check the approach as well as the end of the prediction interval.
                for (float f = .5f; f <= 1f; f += .5f) {
                    if (body.left + r.relativeRight * f < r.bounds.right && body.right + r.relativeX * f > r.bounds.left
                            && body.top + r.relativeBottom * f < r.bounds.bottom && body.bottom + r.relativeY * f > r.bounds.top)
                        return true;
                }
            }
            return false;
        }

        private boolean nearCursor(RectF body) {
            for (Reservation item : reservations) {
                if (!OWNER_CURSOR.equals(item.owner)) continue;
                RectF margin = new RectF(body);
                margin.inset(-ITEM_MARGIN_PX, -ITEM_MARGIN_PX);
                return overlapArea(margin, item.bounds) > 0;
            }
            return false;
        }

        private RectF body(Footprint f) {
            return f.collisionBounds(rect(screen[0], screen[1], f.width, f.height,
                    new Candidate(f.anchorX, f.anchorY, f.legName)));
        }

        /** Normal fast path. Do not re-rank the route or allocate alternate textures every tick. */
        boolean keep(Footprint f) {
            if (screen == null || !f.isUsable()) return false;
            f = maskAtCursor(f, screen[0], screen[1]);
            RectF b = body(f);
            if (!promising(b) || !attachmentClear(owner, screen, b, f, true)
                    || (additionalSlot(f)
                    && routeOcclusion(b, screen, latitude, longitude, segment, position) > 0)) return false;
            if (f.variant >= 10) {
                RectF stem = leaderGuard(b, screen[0], screen[1], f);
                if (!shortEnough(stem) || !promising(stem)) return false;
            }
            if (f.cursorSide()) f.continuedAtCursor = continuingVisibleTurn;
            best = f;
            bestBody = preferred(b, f);
            return true;
        }

        // The first free standard leg can be on the opposite side of the road.
        // Also try the factory's other lengths before accepting that jump.
        // The common keep() path never enters this search. Stop at the first length
        // that wins on the original leg, without waiting for a future frame.
        private boolean changingLeg() {
            return previous != null && best != null && !previous.legName.equals(best.legName);
        }

        boolean needsAlternative() {
            return best == null || threatened || cursorEdge || laneConflict || changingLeg();
        }

        boolean needsOuterLeg() {
            return laneConflict || needsIntermediateLeg();
        }

        // A lane preview alone may try the three regular lengths. Avoid asking
        // the SDK for six more sets of textures on every distance revision.
        boolean needsIntermediateLeg() {
            return threatened || (best == null && occupied > 0) || changingLeg();
        }

        private int sideOf(String leg) {
            if (leg.startsWith("LEFT_") || leg.endsWith("_LEFT")) return 1;
            if (leg.startsWith("RIGHT_") || leg.endsWith("_RIGHT")) return -1;
            return 0;
        }

        private double movementCost(Footprint f, RectF b) {
            // A sign above its tip has room to follow the tip towards the cursor
            // on a shallow display. Only prefer this initial direction when
            // we can also assess how much of the road it would cover.
            double cost = !hud || !routeActive || routePoints.size() < 2 || "BOTTOM_CENTER".equals(f.legName) ? 0d
                    : (f.legName.startsWith("BOTTOM_") ? 2d : 3d) * SLOT_CHANGE_PENALTY;
            if (previous == null) return cost;
            // Reproject the old footprint at THIS tip. Do not penalize camera motion.
            if (priorBody == null) priorBody = body(previous);
            // App panels have no padding in beginLayout(). A slot that barely
            // clears an approaching panel often closes again on the next tick.
            // Other map objects already reserve this margin.
            if (!protectedAreas.isEmpty()) {
                RectF margin = new RectF(b);
                margin.inset(-ITEM_MARGIN_PX, -ITEM_MARGIN_PX);
                if (risk(margin, true)) cost += 12d * SLOT_CHANGE_PENALTY;
            }
            if (!previous.legName.equals(f.legName)) cost += 4d * SLOT_CHANGE_PENALTY;
            if (sideOf(previous.legName) != sideOf(f.legName)) cost += 4d * SLOT_CHANGE_PENALTY;
            // A 25 px displacement costs one ordinary slot change. No hard lock:
            // route coverage still counts, and a safe slot always beats a threatened one.
            return cost + Math.hypot(b.left - priorBody.left, b.top - priorBody.top)
                    * (SLOT_CHANGE_PENALTY / 25d);
        }

        // The four original lengths all produce the same four corners. When
        // centred slots are clipped on a short HUD, those corners can be the
        // only way past a pin. Predict space before asking for an SDK texture.
        // Only the exact remeasured bounds in consider() can authorize a slot.
        boolean mayFitIntermediate(List<Footprint> normal, List<Footprint> outer, int variant) {
            if (screen == null || outer == null || outer.isEmpty()) return false;
            float fraction = variant >= 10 ? (variant - 5f) / 3f
                    : variant == 7 ? -1f / 12f : variant == 8 ? -1f / 6f
                    : variant == 9 ? 7f / 6f : (variant - 3.5f) / 3f;
            float unit = 0;
            for (Footprint a : normal) {
                if (!a.isUsable() || !a.legName.endsWith("_CENTER")) continue;
                Footprint z = footprintFor(outer, a.legName);
                if (z == null) continue;
                RectF x = body(a), y = body(z);
                // The longest stock centre differs by three native leg heights.
                unit = Math.max(unit, Math.max(Math.abs(y.left - x.left), Math.abs(y.top - x.top)) / 3f);
                RectF estimate = new RectF(x.left + (y.left - x.left) * fraction,
                        x.top + (y.top - x.top) * fraction,
                        x.right + (y.right - x.right) * fraction,
                        x.bottom + (y.bottom - x.bottom) * fraction);
                if (variant >= 10) {
                    if (!lateral(a.legName)) continue;
                    RectF stem = leaderGuard(estimate, screen[0], screen[1]);
                    if (!shortEnough(stem) || !canNegotiate(stem)) continue;
                }
                if (canNegotiate(estimate)) return true;
            }
            if (variant >= 10 || variant == 7 || unit <= 0f) return false;
            float shift = unit * (variant >= 8 ? variant - 4 : variant - 3) * .5f;
            for (Footprint f : normal) {
                if (!f.isUsable() || f.legName.endsWith("_CENTER")) continue;
                RectF b = body(f);
                float x = f.legName.endsWith("_LEFT") ? shift : -shift;
                float y = f.legName.startsWith("TOP_") ? shift : -shift;
                RectF predicted = new RectF(b.left + x, b.top + y, b.right + x, b.bottom + y);
                if (canNegotiate(predicted)) return true;
                // A camera pan may predict a collision for every corner even
                // though another measured slot fits now. Let an existing HUD
                // sign request that measurement before losing continuity.
                // consider() still ranks motion, and admission/ready checks
                // never accept an actual collision or a threatened first entry.
                if (hud && continuingVisibleTurn && best == null && insideSafeViewport(predicted)
                        && overlappingOwner(predicted, owner) == null) return true;
            }
            return false;
        }

        // An estimate may ask for measurement if a movable signal is the only
        // conflict. Only the real texture can request a different signal slot.
        private boolean canNegotiate(RectF b) {
            return canNegotiate(b, false);
        }

        private boolean canNegotiate(RectF b, boolean movingLightRequest) {
            if (!insideSafeViewport(b)) return false;
            for (Reservation r : reservations) {
                if (!owner.equals(r.owner) && !OWNER_TRAFFIC_LIGHTS.equals(r.owner)
                        && overlapArea(b, r.bounds) > 0) return false;
            }
            return !risk(b, false, movingLightRequest);
        }

        private boolean promising(RectF b) {
            return insideSafeViewport(b) && overlappingOwner(b, owner) == null && !risk(b);
        }

        private RectF preferred(RectF b, Footprint f) {
            if (f.variant < 10) return b;
            // Include the arm in the hint during the 400 ms wait, before
            // there is a real reservation for a pending or displayed icon.
            RectF stem = leaderGuard(b, screen[0], screen[1], f);
            return new RectF(Math.min(b.left, stem.left), Math.min(b.top, stem.top),
                    Math.max(b.right, stem.right), Math.max(b.bottom, stem.bottom));
        }

        boolean needsRaisedCorner() {
            return best == null && occupied > 0;
        }

        // At a junction the geographic tip may already be under the cursor.
        // Keep the stock side artwork, cutting only its cursor-facing end.
        // Use the measured outer pair so a substantial part of the arm survives.
        boolean needsCursorSide() {
            if (!hud || screen == null || (best != null && !threatened)) return false;
            for (Reservation item : reservations)
                if (OWNER_CURSOR.equals(item.owner)
                        && underCursor(item.bounds, screen[0], screen[1])) return true;
            return false;
        }

        List<Footprint> cursorSides(List<Footprint> outer) {
            List<Footprint> result = new ArrayList<>(2);
            if (!hud || screen == null || outer == null) return result;
            for (Footprint source : outer) {
                if ((source.variant != 3 && source.variant != 11) || !lateral(source.legName)) continue;
                int edge = cursorSideEdge(source, screen[0], screen[1], continuingVisibleTurn);
                if (edge < 0) continue;
                // Keep the previous raster through subpixel jitter, leaving
                // at least one sampling texel outside the cursor reservation.
                if (previous != null && previous.cursorSide() && previous.legName.equals(source.legName)
                        && source.width == previous.width && Math.abs(edge - previous.sideEdge) <= 2)
                    edge = previous.sideEdge;
                int rise = previous != null && previous.cursorSide() && previous.legName.equals(source.legName)
                        ? previous.sideRise() : Footprint.CURSOR_RISE;
                Footprint f = source.cursorSide(edge, rise);
                if (f != null) result.add(f);
            }
            return result;
        }

        // A tip inside the cursor does not tell us how high the body must sit
        // between two fixed panels. Reuse the measured arm. Its retained pixels
        // and the body must pass consider(), including route and motion checks.
        void considerCursorStrip(List<Footprint> outer) {
            if (outer == null || !needsCursorSide()) return;
            for (Footprint source : outer) {
                if (source.variant != 3 || !lateral(source.legName)) continue;
                int edge = cursorSideEdge(source, screen[0], screen[1], continuingVisibleTurn);
                if (edge < 0) continue;
                // Spend at most two of the three filtering columns in the
                // direction of travel. Revalidate the actual retained pixels
                // at this pass and again after the asynchronous upload.
                edge -= Math.max(-2, Math.min(2, Math.round(dx * (200f / 450f))));
                RectF b = body(source);
                int low = Math.max(Footprint.CURSOR_RISE + 1, (int) Math.ceil(b.bottom - safeBottom()));
                int high = Math.min(source.maxCursorRise(), (int) Math.floor(b.top - safeTop()));
                for (Reservation r : reservations) {
                    if (low > high) break;
                    RectF w = r.bounds;
                    if (owner.equals(r.owner) || w.left >= b.right || w.right <= b.left) continue;
                    int above = (int) Math.ceil(b.bottom - w.top);
                    if (above <= high) low = Math.max(low, above);
                    else high = Math.min(high, (int) Math.floor(b.top - w.bottom));
                }
                if (low > high) continue;
                int rise = Math.round((low + high) * .5f);
                Footprint f = source.cursorSide(edge, rise);
                if (f == null) continue;
                consider(java.util.Collections.singletonList(f));
                if (best != null && !threatened) return;
                if (high != low) {
                    int leading = dy > 0 ? high : low;
                    f = leading == rise ? null : source.cursorSide(edge, leading);
                    if (f != null) consider(java.util.Collections.singletonList(f));
                }
            }
        }

        // A narrow vertical strip between a fixed panel and a camera can
        // accommodate a lane sign directly above the route. Neither the side
        // nor corner arms can reach this slot. Move only the body of an
        // already measured BOTTOM_CENTER, keeping its geographic tip fixed.
        void considerCentreStrip(List<Footprint> measured) {
            if (!hud || screen == null) return;
            // Only pre-empt a still-legal slot when a fixed obstacle will
            // reach the body or its filtering margin. Avoid moving the
            // light or a separate lane sign just on a forecast for the arm.
            if (best != null && (!threatened || otherLane || !bodyAtRisk())) {
                centreScan = best.shiftedCentre() ? "retained" : "other_slot";
                return;
            }
            centreScan = "unmeasured";
            if (measured == null || measured.isEmpty()) return;
            boolean near = false;
            for (Reservation r : reservations) {
                if (OWNER_CURSOR.equals(r.owner) && screen[1] >= r.bounds.top - 2 * ITEM_MARGIN_PX
                        && screen[1] <= r.bounds.bottom - ITEM_MARGIN_PX
                        && screen[0] >= r.bounds.left + ITEM_MARGIN_PX
                        && screen[0] <= r.bounds.right - ITEM_MARGIN_PX) near = true;
            }
            if (!near) {
                centreScan = "outside_cursor_band";
                return;
            }
            for (Footprint source : measured) {
                if (!"BOTTOM_CENTER".equals(source.legName) || source.variant != 1) continue;
                centreSource = source;
                centreScan = "tested";
                for (int i = 0; i < Footprint.CENTRE_SPANS.length; i++) {
                    int reach = Footprint.CENTRE_SPANS[i];
                    CentreProbe probe = centreProbes[i];
                    Footprint straight = source.shiftCentre(reach, 0);
                    probe.state = "geometry";
                    if (straight == null) continue;
                    probe.measured = straight;
                    RectF b = body(straight);
                    probe.state = "viewport";
                    if (b.top < safeTop() || b.bottom > safeBottom()) continue;
                    int limit = source.centreLimit(reach);
                    int low = Math.max(-limit, (int) Math.ceil(b.right - safeRight()));
                    int high = Math.min(limit, (int) Math.floor(b.left - safeLeft()));
                    for (Reservation r : reservations) {
                        RectF box = r.bounds;
                        if (owner.equals(r.owner) || box.bottom <= b.top || box.top >= b.bottom) continue;
                        if (box.left >= screen[0]) {
                            int next = (int) Math.ceil(b.right - box.left);
                            if (next > low) {
                                low = next;
                                probe.lowerBound = centreBlocker(r.owner);
                            }
                        } else if (box.right <= screen[0]) {
                            int next = (int) Math.floor(b.left - box.right);
                            if (next < high) {
                                high = next;
                                probe.upperBound = centreBlocker(r.owner);
                            }
                        } else {
                            probe.lowerBound = probe.upperBound = centreBlocker(r.owner);
                            low = high + 1;
                            break;
                        }
                    }
                    probe.low = low;
                    probe.high = high;
                    if (low > high) {
                        probe.state = "no_gap";
                        continue;
                    }
                    int shift = (low + high) / 2;
                    Footprint f = shift == 0 ? straight : source.shiftCentre(reach, shift);
                    probe.state = "geometry";
                    if (f == null) continue;
                    probe.measured = f;
                    probe.state = "candidate";
                    consider(java.util.Collections.singletonList(f));
                    if (best != null && !threatened) return;
                }
                return;
            }
        }

        private boolean bodyAtRisk() {
            RectF guard = body(best);
            guard.inset(-1, -1);
            return risk(guard, false, true);
        }

        // If no stock position works, look for a horizontal strip between
        // panels. Use one previously measured pair of side legs, not a grid of
        // trial textures. Positive rise lifts the body while the tip stays put.
        void considerSideStrip(List<Footprint> measured) {
            if (screen == null || measured == null || (best != null
                    && (!threatened || (otherLane && best.sideRise() == 0)))) return;
            sideStrip(measured, false);
            if (best != null || requestedBody != null) return;
            for (Reservation r : reservations) {
                if (OWNER_TRAFFIC_LIGHTS.equals(r.owner)) {
                    // Find a request, not a free slot. The live image remains reserved
                    // through its replacement upload, including a moving countdown.
                    sideStrip(measured, true);
                    break;
                }
            }
        }

        void considerOuterSideStrip(List<Footprint> outer) {
            if (best == null || (threatened && !otherLane)) considerSideStrip(outer);
        }

        private void sideStrip(List<Footprint> measured, boolean request) {
            List<Footprint> options = new ArrayList<>(2);
            for (Footprint f : measured) {
                int reach = f.maxRise();
                if (reach <= 0) continue;
                RectF b = body(f);
                if (b.left < safeLeft() || b.right > safeRight()) continue;
                int low = Math.max(-reach, (int) Math.ceil(b.bottom - safeBottom()));
                int high = Math.min(reach, (int) Math.floor(b.top - safeTop()));
                float armLeft = Math.min(b.right, screen[0]);
                float armRight = Math.max(b.left, screen[0]);
                float top = screen[1] - ITEM_MARGIN_PX, bottom = screen[1] + ITEM_MARGIN_PX;
                if (top < safeTop() || bottom > safeBottom()) continue;
                low = Math.max(low, (int) Math.ceil(bottom - safeBottom()));
                high = Math.min(high, (int) Math.floor(top - safeTop()));
                for (Reservation r : reservations) {
                    if (owner.equals(r.owner) || (request && OWNER_TRAFFIC_LIGHTS.equals(r.owner))) continue;
                    RectF w = r.bounds;
                    // Constrain the whole connecting arm, including the fixed
                    // end. A timer next to the tip can limit the body shift.
                    if (w.left < armRight && w.right > armLeft) {
                        if (w.top >= bottom) low = Math.max(low, (int) Math.ceil(bottom - w.top));
                        else if (w.bottom <= top) high = Math.min(high, (int) Math.floor(top - w.bottom));
                        else { low = high + 1; break; }
                    }
                    if (w.left >= b.right || w.right <= b.left) continue;
                    // The shift range is shorter than the body. An obstacle in
                    // that range can leave space above it OR below it, never both.
                    int above = (int) Math.ceil(b.bottom - w.top);
                    int below = (int) Math.floor(b.top - w.bottom);
                    if (above <= high) low = Math.max(low, above);
                    else high = Math.min(high, below);
                    if (low > high) break;
                }
                if (low > high || (low <= 0 && high >= 0)) continue;
                int rise = Math.round((low + high) * .5f);
                Footprint tilted = f.tiltSide(rise);
                if (tilted == null) continue;
                options.add(tilted);
                // Never lose the centre to a predicted conflict if the other
                // edge of this same strip will still be clear after upload.
                if (low < high && risk(body(tilted))) {
                    int leading = dy > 0 ? high : low;
                    if (leading != rise) options.add(f.tiltSide(leading));
                }
            }
            consider(options, request);
        }

        // The long factory side pair can clear a camera that blocks both
        // short arms. A moving signal may cross its stem even when its body
        // would fit. Request a different signal slot. The request never grants
        // admission and never suppresses a live or in-flight signal.
        boolean needsSignalCorridor() {
            if (!hud || screen == null || (best != null && !threatened)) return false;
            for (Reservation r : reservations)
                if (OWNER_TRAFFIC_LIGHTS.equals(r.owner)
                        || (OWNER_CURSOR.equals(r.owner) && underCursor(r.bounds, screen[0], screen[1]))) return true;
            return false;
        }

        List<Footprint> repeatFarSide(List<Footprint> measured) {
            if (previous != null && previous.cursorSide()) return cursorSides(measured);
            List<Footprint> out = new ArrayList<>(1);
            if (measured == null) return out;
            for (Footprint f : measured) {
                if (previous == null || !f.legName.equals(previous.legName)) continue;
                Footprint kept = f.tiltSide(previous.sideRise());
                if (kept != null) out.add(kept);
            }
            return out;
        }

        void considerSignalCorridor(List<Footprint> measured) {
            if (measured == null || !needsSignalCorridor()) return;
            // Measured slots first, followed by the identical geometry in
            // request-only mode, where motion of the signal itself is ignored.
            // A request must still clear every fixed pin, the road and the mask.
            List<Footprint> options = new ArrayList<>(8);
            for (Footprint source : measured) {
                if (source.variant != 11 || !lateral(source.legName)) continue;
                int edge = cursorSideEdge(source, screen[0], screen[1], continuingVisibleTurn);
                if (edge < 0) options.add(source);
                // Test a small range of rises. Keep the measured bitmap and
                // its exact geographic tip. Never stretch the arm horizontally.
                for (int rise : new int[]{4, 8, 12, -4, -8, -12}) {
                    Footprint f = edge >= 0 ? source.cursorSide(edge, rise) : source.tiltSide(rise);
                    if (f != null) options.add(f);
                }
            }
            consider(options);
            if ((best == null || threatened) && requestedBody == null) consider(options, true);
        }

        private boolean additionalSlot(Footprint f) {
            return f.variant >= 7 || (f.variant >= 4 && !f.legName.endsWith("_CENTER"));
        }

        void consider(List<Footprint> footprints) {
            consider(footprints, false);
        }

        private void consider(List<Footprint> footprints, boolean requestOnly) {
            if (screen == null) return;
            for (Footprint f : footprints) {
                if (!f.isUsable() || (f.variant >= 10 && f.nativeCorner == null && !lateral(f.legName))
                        || (f.variant != 0 && !f.legName.endsWith("_CENTER")
                        && (f.variant < 4 || f.variant == 7))) continue;
                // A margin alone is not a reason to exchange sides. Keep the existing
                // preference unless a projected or an actual collision requires a move.
                if (f.variant != 0 && best != null && cursorEdge && !threatened
                        && !f.legName.equals(best.legName)) continue;
                f = maskAtCursor(f, screen[0], screen[1]);
                RectF b = body(f);
                if (f.variant == 0 && lateral(f.legName)) {
                    rejectedWidth = b.right - b.left;
                    rejectedHeight = b.bottom - b.top;
                }
                if (!insideSafeViewport(b)) { clipped++; rejectSlot(f, 'V'); continue; }
                if (!attachmentClear(owner, screen, b, f, true)) {
                    occupied++; blocker = "leader"; rejectSlot(f, 'S'); continue;
                }
                RectF stem = f.variant >= 10 ? leaderGuard(b, screen[0], screen[1], f) : null;
                // Keep an existing arm eligible during a predicted conflict.
                // A safer slot still wins, and a real collision always vetoes it.
                boolean same = previous != null && f.legName.equals(previous.legName)
                        && f.variant == previous.variant;
                if (stem != null && (!shortEnough(stem) || (!canNegotiate(stem, requestOnly)
                        && !(hud && same && insideSafeViewport(stem)
                        && overlappingOwner(stem, owner) == null)))) {
                    String hit = overlappingOwner(stem, owner);
                    rejectSlot(f, OWNER_CURSOR.equals(hit) ? 'C' : hit == null && insideSafeViewport(stem)
                            && shortEnough(stem) ? 'P' : 'S');
                    continue;
                }
                String obstacle = overlappingOwner(b, owner);
                if (obstacle == null && stem != null) obstacle = overlappingOwner(stem, owner);
                if (requestOnly && !OWNER_TRAFFIC_LIGHTS.equals(obstacle)) continue;
                if (obstacle != null) {
                    occupied++;
                    rejectSlot(f, 'B');
                    blocker = obstacle;
                    if (!OWNER_TRAFFIC_LIGHTS.equals(obstacle)) continue;
                    // Request cooperation only from movable light balloons. Fixed pins, cameras,
                    // cursor, app content and destination always veto this request.
                    if (!canNegotiate(b, requestOnly)) continue;
                }
                boolean moving = risk(b, false, requestOnly) || (stem != null && risk(stem, false, requestOnly));
                if (f.shiftedCentre() && obstacle == null) {
                    CentreProbe probe = centreProbes[f.centreIndex()];
                    probe.measured = f;
                    probe.state = moving ? "motion" : "clear";
                }
                boolean edge = previous == null && f.variant == 0 && f.legName.endsWith("_CENTER") && nearCursor(b);
                double covered = routeOcclusion(b, screen, latitude, longitude, segment, position);
                // Extra slots are optional. Do not gain one by hiding the road.
                if (additionalSlot(f) && covered > 0) {
                    rejectSlot(f, 'R');
                    continue;
                }
                double cost = covered + f.variant * 10_000d + (previous != null && !same ? SLOT_CHANGE_PENALTY : 0)
                        + (moving ? SLOT_CHANGE_PENALTY * 5 : 0) + (edge ? SLOT_CHANGE_PENALTY : 0);
                if (hud || previous != null) cost += movementCost(f, b);
                // Try more measured legs before taking the last slot of a separate
                // lane sign. Never veto the only turn slot or move a still-clear pin.
                boolean takesLane = consumesLastLaneSlot(b, stem);
                if (takesLane && f.cursorSide() && f.variant != Footprint.CURSOR_SIDE) {
                    rejectSlot(f, 'L');
                    continue;
                }
                if (takesLane) cost += 6d * SLOT_CHANGE_PENALTY;
                long history = historyRequired > 0 && obstacle == null && !moving && !takesLane
                        && !edge && covered == 0d
                        ? followingRoomMs(historyAt, historyRequired, followingEpoch, segment,
                                position, latitude, longitude, followingAction, f, historyCombined)
                        : 0L;
                if (obstacle != null) {
                    if (!moving && cost < requestCost) {
                        requestCost = cost;
                        requestedBody = preferred(b, f);
                    }
                } else if (best == null || (threatened && !moving)
                        || (moving == threatened && (history > bestHistory
                                || (history == bestHistory && cost < bestCost)))) {
                    // A legal slot that will survive the upload always beats one
                    // about to close, independent of route cost or the leg length.
                    bestCost = cost;
                    bestHistory = history;
                    bestBody = preferred(b, f);
                    if (f.cursorSide()) f.continuedAtCursor = continuingVisibleTurn;
                    best = f;
                    threatened = moving;
                    laneConflict = previous == null && takesLane;
                    cursorEdge = edge;
                }
            }
        }

        Footprint finish(boolean displaying) {
            if (screen == null) {
                optionalFailure = "projection";
                return null;
            }
            // Only a soft preference for this pass. It grants no right to overlap a displayed
            // signal while the replacement uploads and never removes a light from the map.
            lightPreference = best == null || threatened ? requestedBody : bestBody;
            if (lightPreference != null) lightPreference.inset(-ITEM_MARGIN_PX, -ITEM_MARGIN_PX);
            if (best == null) {
                rejectedX = screen[0];
                rejectedY = screen[1];
                optionalFailure = "body_clipped:" + clipped + ";occupied:" + occupied + ";owner:" + blocker;
            } else if (!displaying && threatened) {
                // A position that would disappear during upload must not flash for one frame.
                optionalFailure = "approach_moving";
                return null;
            } else optionalFailure = "none";
            return best;
        }
    }

    private static boolean lateral(String leg) {
        return "LEFT_CENTER".equals(leg) || "RIGHT_CENTER".equals(leg);
    }

    // Preserve the exact anchor. The corner arms only reach the cursor margin.
    // A longer centre stem may run behind the cursor, like a side arm. In
    // either case every retained texel must clear all protected objects.
    private int cursorMaskRows(Footprint f, float x, float y, boolean filter) {
        if (!hud || !f.tipMasked()) return 0;
        float top = y - f.anchorY * f.height;
        // The centre arm is longer, with at least 18 visible rows left
        // after clipping. Keep the original six-row limit for corners.
        int maxRows = f.shiftedCentre() ? 18 : 6;
        for (Reservation item : reservations) {
            if (!OWNER_CURSOR.equals(item.owner)) continue;
            RectF cursor = item.bounds;
            if (x < cursor.left + ITEM_MARGIN_PX || x > cursor.right - ITEM_MARGIN_PX
                    || y < cursor.top - 1f || y > cursor.top + maxRows
                    || (f.shiftedCentre() && !underCursor(cursor, x, y))) continue;
            // One filtering texel, plus two for motion during upload of
            // the centre arm. Its future footprint must still pass risk().
            int limit = (int) Math.floor(cursor.top - top);
            if (filter) {
                int margin = f.shiftedCentre() ? 3 : 1;
                limit = Math.max(f.uncutBottom() - maxRows, limit - margin);
            }
            int rows = f.uncutBottom() - limit;
            if (rows <= 0 || rows > maxRows || limit < f.split + 18 || top + limit > cursor.top) continue;
            // No extra object in that strip may be excused by the cursor mask.
            float left = x - f.anchorX * f.width;
            RectF hidden = new RectF(left + f.tailLeft(), top + limit,
                    left + f.tailRight(), top + f.uncutBottom());
            for (Reservation other : reservations)
                if (other != item && !"primary_turn".equals(other.owner)
                        && overlapArea(hidden, other.bounds) > 0) return 0;
            return rows;
        }
        return 0;
    }

    private Footprint maskAtCursor(Footprint f, float x, float y) {
        int rows = cursorMaskRows(f, x, y, true);
        return rows == f.maskedRows ? f : new Footprint(rows, f);
    }

    private static boolean underCursor(RectF box, float x, float y) {
        return x >= box.left + ITEM_MARGIN_PX && x <= box.right - ITEM_MARGIN_PX
                && y >= box.top - 1f && y <= box.bottom - ITEM_MARGIN_PX;
    }

    // Integer texture edge with a small allowance for linear filtering and
    // motion during upload. No other object may be mistaken for the cursor.
    private int cursorSideEdge(Footprint source, float x, float y, boolean continuation) {
        int edge = -1;
        float left = x - source.anchorX * source.width;
        for (Reservation r : reservations) {
            RectF box = r.bounds;
            if (OWNER_CURSOR.equals(r.owner)) {
                if (!underCursor(box, x, y)) continue;
                edge = "RIGHT_CENTER".equals(source.legName)
                        ? (int) Math.floor(box.left - left) - 3 : (int) Math.ceil(box.right - left) + 3;
            } else if (!"primary_turn".equals(r.owner) && x >= box.left && x <= box.right
                    && y >= box.top && y <= box.bottom) {
                // The camera and fixed signal may coincide with the vehicle.
                // They do not authorize a cut (only underCursor above does).
                // No pixel outside that cut is waived: leaderGuard and the
                // body still have to clear every reservation, on every pass.
                if (!continuation || !(OWNER_CAMERAS.equals(r.owner)
                        || OWNER_ROUTE_TRAFFIC_LIGHTS.equals(r.owner))) return -1;
            }
        }
        return edge;
    }

    private boolean maskCurrent(Footprint f, float[] p) {
        if (f.cursorSide()) {
            int edge = cursorSideEdge(f.nativeCorner, p[0], p[1], f.continuedAtCursor);
            // Reuse the bitmap during small projection changes. leaderGuard
            // still checks every retained pixel against the current obstacles.
            if (edge < 0) return false;
            if (Math.abs(edge - f.sideEdge) <= 3) return true;
            if (f.variant == Footprint.CURSOR_SIDE) return false;
            // A moving arm can be one filtered column shorter during the
            // swap. Keep it only while its cut still lies in the cursor margin.
            float end = p[0] - f.anchorX * f.width + f.sideEdge;
            for (Reservation r : reservations) {
                if (!OWNER_CURSOR.equals(r.owner)) continue;
                float gap = "RIGHT_CENTER".equals(f.legName) ? r.bounds.left - end : end - r.bounds.right;
                return gap >= 0f && gap <= ITEM_MARGIN_PX;
            }
            return false;
        }
        if (f.maskedRows == 0) return true;
        int desired = cursorMaskRows(f, p[0], p[1], true);
        if (desired == 0 || f.maskedRows > desired) return false;
        if (f.maskedRows == desired) return true;
        int minimum = cursorMaskRows(f, p[0], p[1], false);
        return minimum > 0 && f.maskedRows >= minimum;
    }

    // The two longer lengths must also clear the path between body and tip.
    // Never permit an arbitrarily long arm on a scaled or cropped map.
    private static RectF leaderGuard(RectF body, float x, float y, Footprint f) {
        if (f.cursorSide()) {
            float left = x - f.anchorX * f.width, top = y - f.anchorY * f.height;
            return new RectF(left + f.sideLeft(), top + f.sideTop(),
                    left + f.sideRight(), top + f.sideBottom());
        }
        if (f.tipMasked()) {
            // The renderer clips the tail to these exact integer texture edges.
            // Include every retained row, including fractional projection offsets.
            float left = x - f.anchorX * f.width;
            float top = y - f.anchorY * f.height;
            return new RectF(left + f.tailLeft(), Math.min(body.bottom, top + f.split),
                    left + f.tailRight(), top + f.tailBottom());
        }
        if (f.sideRise() == 0) return leaderGuard(body, x, y);
        // A tilted side leg joins the body at the original height, not at tip Y.
        float joinY = y - f.sideRise();
        return new RectF(Math.min(body.right, x), Math.min(joinY, y) - ITEM_MARGIN_PX,
                Math.max(body.left, x), Math.max(joinY, y) + ITEM_MARGIN_PX);
    }

    private static RectF leaderGuard(RectF body, float x, float y) {
        if (body.bottom < y) {
            // Include the full join at the lower corner as well as the tip.
            float join = x < body.left ? body.left + 2 * ITEM_MARGIN_PX : body.right - 2 * ITEM_MARGIN_PX;
            return new RectF(Math.min(join, x) - ITEM_MARGIN_PX, body.bottom,
                    Math.max(join, x) + ITEM_MARGIN_PX, y + ITEM_MARGIN_PX);
        }
        return new RectF(Math.min(body.right, x), y - ITEM_MARGIN_PX,
                Math.max(body.left, x), y + ITEM_MARGIN_PX);
    }

    private boolean shortEnough(RectF stem) {
        return stem.right - stem.left <= (safeRight() - safeLeft()) / 5f;
    }

    /** Retain exactly the body used during selection, including while its texture is uploading. */
    void reserveExact(String owner, String key, double latitude, double longitude, Footprint footprint) {
        reserveExact(owner, key, latitude, longitude, footprint, false);
    }

    void reserveExact(String owner, String key, double latitude, double longitude, Footprint footprint,
                      boolean visibleTurn) {
        clearReservation(owner, key);
        float[] p = projectOrNull(latitude, longitude);
        RectF body = exactBody(p, footprint);
        if (body == null) return;
        if ("primary_turn".equals(owner) && inSoftStrip(p[0], p[1]))
            reservations.add(new Reservation(owner, key, attachmentBounds(p[0], p[1], body)));
        if (visibleTurn) {
            lastVisibleX = p[0];
            lastVisibleY = p[1];
            lastVisibleTurn = footprint;
        }
        if (footprint.variant >= 10)
            reservations.add(new Reservation(owner, key, leaderGuard(body, p[0], p[1], footprint)));
        body.inset(-ITEM_MARGIN_PX, -ITEM_MARGIN_PX);
        reservations.add(new Reservation(owner, key, body));
    }

    /** A primary card may overlap its own old/pending revisions, never another object's body. */
    boolean reserveExactIfClear(String owner, String key, double latitude, double longitude, Footprint footprint) {
        return reserveExactIfClear(owner, key, latitude, longitude, footprint, false);
    }

    boolean reserveExactIfClear(String owner, String key, double latitude, double longitude,
                                Footprint footprint, boolean combined) {
        clearReservation(owner, key);
        float[] point = projectOrNull(latitude, longitude);
        RectF body = exactBody(point, footprint);
        optionalFailure = "projection";
        if (body == null || point == null) return false;
        optionalFailure = "anchor_outside_viewport";
        if (point[0] < 0f || point[1] < 0f || point[0] >= viewportWidth || point[1] >= viewportHeight) return false;
        if (combined && !visibleTip(point[0], point[1])) {
            optionalFailure = "anchor_clipped";
            return false;
        }
        optionalFailure = "body_clipped";
        if (!insideSafeViewport(body)) return false;
        String obstacle = overlappingOwner(body, owner);
        optionalFailure = "occupied;owner:" + obstacle;
        if (obstacle != null) return false;
        optionalFailure = "leader_obstructed";
        if (combined && !attachmentClear(owner, point, body, footprint, false)) return false;
        if (footprint.variant >= 10) {
            RectF stem = leaderGuard(body, point[0], point[1], footprint);
            optionalFailure = "leader_obstructed";
            if (!maskCurrent(footprint, point) || !shortEnough(stem)
                    || !insideSafeViewport(stem) || overlappingOwner(stem, owner) != null)
                return false;
            reservations.add(new Reservation(owner, key, stem));
        }
        if (combined && inSoftStrip(point[0], point[1]))
            reservations.add(new Reservation(owner, key, attachmentBounds(point[0], point[1], body)));
        optionalFailure = "none";
        body.inset(-ITEM_MARGIN_PX, -ITEM_MARGIN_PX);
        reservations.add(new Reservation(owner, key, body));
        return true;
    }

    // A callback can arrive after projection changed. Check the actual retained
    // or loading body against the route as well as the new candidate.
    boolean turnRouteClear(double latitude, double longitude, int segment, double position, Footprint f) {
        if (f == null || !(f.tipMasked() || f.sideRise() != 0 || f.variant == 11)
                || !routeActive || routePoints.size() < 2) return true;
        float[] point = projectOrNull(latitude, longitude);
        RectF body = exactBody(point, f);
        return point != null && body != null
                && routeOcclusion(body, point, latitude, longitude, segment, position) == 0;
    }

    private static RectF exactBody(float[] point, Footprint footprint) {
        if (point == null || footprint == null || !footprint.isUsable()) return null;
        return footprint.collisionBounds(rect(point[0], point[1], footprint.width, footprint.height,
                new Candidate(footprint.anchorX, footprint.anchorY, footprint.legName)));
    }

    /** Readiness can be queried between a protected-area update and its queued placement pass. */
    boolean stillClear(String owner, double latitude, double longitude, Footprint footprint) {
        return stillClear(owner, latitude, longitude, footprint, false);
    }

    boolean stillClear(String owner, double latitude, double longitude, Footprint footprint, boolean combined) {
        float[] p = projectOrNull(latitude, longitude);
        if (p == null || p[0] < 0f || p[1] < 0f || p[0] >= viewportWidth || p[1] >= viewportHeight)
            return false;
        if (combined && !visibleTip(p[0], p[1])) return false;
        RectF body = exactBody(p, footprint);
        if (body == null || !insideSafeViewport(body) || overlappingOwner(body, owner) != null)
            return false;
        for (RectF area : protectedAreas) if (overlapArea(body, area) > 0d) return false;
        if (combined && !attachmentClear(owner, p, body, footprint, false)) return false;
        if (footprint.variant >= 10) {
            RectF stem = leaderGuard(body, p[0], p[1], footprint);
            if (!maskCurrent(footprint, p) || !shortEnough(stem)
                    || !insideSafeViewport(stem) || overlappingOwner(stem, owner) != null)
                return false;
            for (RectF area : protectedAreas) if (overlapArea(stem, area) > 0d) return false;
        }
        return true;
    }

    Placement reserve(String owner, String key, double latitude, double longitude,
                      int bitmapWidth, int bitmapHeight, boolean preferRight) {
        return reserve(owner, key, latitude, longitude, bitmapWidth, bitmapHeight,
                preferRight, -1, Double.NaN, null);
    }

    /** Scores every stock leg against the visible future route and the previous stable slot. */
    Placement reserve(String owner, String key, double latitude, double longitude,
                      int bitmapWidth, int bitmapHeight, boolean preferRight,
                      int routeSegmentIndex, double routeSegmentPosition,
                      Placement previous) {
        return reserve(owner, key, latitude, longitude, bitmapWidth, bitmapHeight,
                preferRight, routeSegmentIndex, routeSegmentPosition, previous, null);
    }

    /**
     * Scores the real per-leg bitmap bounds when a stock renderer exposes them. The fallback
     * width/height and anchors remain available for regional implementations without geometry.
     */
    Placement reserve(String owner, String key, double latitude, double longitude,
                      int bitmapWidth, int bitmapHeight, boolean preferRight,
                      int routeSegmentIndex, double routeSegmentPosition,
                      Placement previous, List<Footprint> footprints) {
        return reserve(owner, key, latitude, longitude, bitmapWidth, bitmapHeight,
                preferRight, routeSegmentIndex, routeSegmentPosition, previous, footprints, false);
    }

    /** A renderer may explicitly reject a stock leg; missing geometry is then not a fallback. */
    Placement reserve(String owner, String key, double latitude, double longitude,
                      int bitmapWidth, int bitmapHeight, boolean preferRight,
                      int routeSegmentIndex, double routeSegmentPosition,
                      Placement previous, List<Footprint> footprints,
                      boolean requireMeasuredFootprint) {
        float[] screen = projectOrNull(latitude, longitude);
        int safeWidth = Math.max(1, bitmapWidth);
        int safeHeight = Math.max(1, bitmapHeight);
        Candidate[] candidates = candidates(preferRight);
        if (requireMeasuredFootprint) {
            ArrayList<Candidate> usable = new ArrayList<>(candidates.length);
            for (Candidate candidate : candidates) {
                if (footprintFor(footprints, candidate.legName) != null) usable.add(candidate);
            }
            if (usable.isEmpty()) throw new IllegalArgumentException("No renderable balloon legs");
            candidates = usable.toArray(new Candidate[0]);
        }
        if (screen == null) {
            Candidate fallback = candidates[0];
            Footprint measured = footprintFor(footprints, fallback.legName);
            return placement(fallback, measured);
        }
        // A measured, unobstructed lane sign takes precedence over scoring a
        // partly covered one. Preserve the mandatory fallback if none fits.
        boolean preferClearLane = hud && OWNER_LANES.equals(owner);
        int bestRank = -1, priorRank = -1;
        boolean signal = OWNER_TRAFFIC_LIGHTS.equals(owner) && requireMeasuredFootprint;
        boolean stabilize = previous != null && (signal || (hud && OWNER_LANES.equals(owner)));
        Candidate best = null, prior = null;
        Footprint bestFootprint = null, priorFootprint = null;
        RectF bestRect = null, priorRect = null;
        double bestScore = Double.POSITIVE_INFINITY, priorScore = Double.POSITIVE_INFINITY;
        for (int index = 0; index < candidates.length; index++) {
            Candidate candidate = candidates[index];
            Footprint footprint = footprintFor(footprints, candidate.legName);
            RectF bounds = rect(screen[0], screen[1], safeWidth, safeHeight,
                    candidate, footprint);
            double score = score(bounds, candidate, index, previous, screen,
                    latitude, longitude, routeSegmentIndex, routeSegmentPosition);
            int rank = 0;
            if (preferClearLane && footprint != null) {
                RectF text = footprint.collisionBounds(bounds);
                // Keep the complete artwork if possible. When no leg fits,
                // protect the measured arrows before scoring the fallback.
                if (insideSafeViewport(bounds) && !overlapsReservation(bounds)) rank = 2;
                else if (insideSafeViewport(text) && !overlapsReservation(text)) rank = 1;
                if (rank == 0) {
                    // When every option is obstructed, protect the maneuver
                    // as well as countdowns. Don't double-charge its upload.
                    double overlap = 0d;
                    for (Reservation item : reservations)
                        if ("primary_turn".equals(item.owner))
                            overlap = Math.max(overlap, overlapArea(item.bounds, text));
                    if (overlap > 0) score += 10d * SLOT_CHANGE_PENALTY + overlap * OVERLAP_WEIGHT;
                }
            } else if (signal) {
                score += signalPenalty(bounds, previous, candidate);
            }
            if (stabilize && candidate.legName.equals(previous.legName)) {
                prior = candidate;
                priorFootprint = footprint;
                priorRect = bounds;
                priorScore = score;
                priorRank = rank;
            }
            if (best == null || (rank != bestRank ? rank > bestRank : score < bestScore)) {
                bestRank = rank;
                best = candidate;
                bestFootprint = footprint;
                bestRect = bounds;
                bestScore = score;
            }
        }
        // Do not flip a timer or lane sign for a small change in route coverage.
        // Recheck the previous leg in the current frame. Check each obstacle
        // independently so an improvement at one cannot mask a new collision.
        if (prior != null && prior != best && priorRank >= bestRank
                && priorScore < bestScore + (hud ? 4d : 1.5d) * SLOT_CHANGE_PENALTY
                && insideSafeViewport(priorRect) && noWorseOverlap(priorRect, bestRect)) {
            best = prior;
            bestFootprint = priorFootprint;
            bestRect = priorRect;
            bestScore = priorScore;
        }
        // A shared tip can make zero overlap impossible. A hint may move the
        // light only inside the mask and without increasing ANY obstacle overlap.
        // Compare route costs separately from the preference for keeping a leg.
        if (lightPreference != null && OWNER_TRAFFIC_LIGHTS.equals(owner)
                && overlapArea(bestRect, lightPreference) > 0 && requireMeasuredFootprint) {
            double limit = score(bestRect, best, candidates.length, previous, screen, latitude, longitude,
                    routeSegmentIndex, routeSegmentPosition) + SLOT_CHANGE_PENALTY;
            for (int i = 0; i < candidates.length; i++) {
                Candidate candidate = candidates[i];
                Footprint footprint = footprintFor(footprints, candidate.legName);
                RectF b = rect(screen[0], screen[1], safeWidth, safeHeight, candidate, footprint);
                if (!insideSafeViewport(b) || overlapArea(b, lightPreference) > 0
                        || !noWorseOverlap(b, bestRect)) continue;
                double cost = score(b, candidate, i, previous, screen, latitude, longitude,
                        routeSegmentIndex, routeSegmentPosition);
                if (cost < limit) {
                    limit = cost;
                    best = candidate;
                    bestFootprint = footprint;
                    bestRect = b;
                }
            }
        }
        RectF occupied = new RectF(bestRect);
        occupied.inset(-ITEM_MARGIN_PX, -ITEM_MARGIN_PX);
        reservations.add(new Reservation(owner, key, occupied));
        return placement(best, bestFootprint);
    }

    // A signal is mandatory. Even if no leg is clear (e.g. a camera at its
    // anchor), distinguish a clipped bitmap from a small margin intrusion.
    // Weights are in slot-change units, tuned separately for the two maps.
    private double signalPenalty(RectF bounds, Placement previous, Candidate candidate) {
        double units = 0d;
        if (hud && previous != null && !candidate.legName.equals(previous.legName)) units += 2;
        if (hud && (bounds.left < 0 || bounds.top < 0
                || bounds.right > viewportWidth || bounds.bottom > viewportHeight)) units += 16;
        if (!insideSafeViewport(bounds)) units += hud ? 3 : 2;
        else if (hud && overlapsReservation(bounds)) units += 3;
        for (Reservation item : reservations) {
            if ((OWNER_CURSOR.equals(item.owner) || "primary_turn".equals(item.owner))
                    && overlapArea(item.bounds, bounds) > 0) {
                units += hud ? 8 : 3;
                break;
            }
        }
        return units * SLOT_CHANGE_PENALTY;
    }

    private boolean noWorseOverlap(RectF prior, RectF best) {
        for (Reservation item : reservations) {
            if (overlapArea(prior, item.bounds) > overlapArea(best, item.bounds)) return false;
        }
        return true;
    }

    /**
     * Reserves only a completely free stock leg. Optional alternative-route callouts use this
     * stricter contract so required guidance, safety signs and the cursor win the first placement
     * pass. If projection is unavailable, or all eight legs leave the safe viewport or overlap an
     * existing reservation, the caller decides whether to hide the optional object or retry with
     * the least-conflicting scored placement.
     */
    Placement reserveIfClear(String owner, String key, double latitude, double longitude,
                             int bitmapWidth, int bitmapHeight, boolean preferRight,
                             int routeSegmentIndex, double routeSegmentPosition,
                             Placement previous, List<Footprint> footprints) {
        return reserveIfClear(owner, key, latitude, longitude, bitmapWidth, bitmapHeight,
                preferRight, routeSegmentIndex, routeSegmentPosition, previous, footprints, false);
    }

    Placement reserveIfClear(String owner, String key, double latitude, double longitude,
                             int bitmapWidth, int bitmapHeight, boolean preferRight,
                             int routeSegmentIndex, double routeSegmentPosition,
                             Placement previous, List<Footprint> footprints, boolean ignoreOwner) {
        clearReservation(owner, key);
        float[] screen = projectOrNull(latitude, longitude);
        optionalFailure = "projection";
        if (screen == null) return null;
        optionalFailure = "anchor_outside_viewport";
        if (screen[0] < 0f || screen[1] < 0f || screen[0] >= viewportWidth || screen[1] >= viewportHeight) return null;
        int clipped = 0, occupiedCount = 0;
        String blockingOwner = "none";
        int safeWidth = Math.max(1, bitmapWidth);
        int safeHeight = Math.max(1, bitmapHeight);
        Candidate best = null;
        Footprint bestFootprint = null;
        RectF bestRect = null;
        double bestScore = Double.POSITIVE_INFINITY;
        Candidate[] candidates = candidates(preferRight);
        for (int index = 0; index < candidates.length; index++) {
            Candidate candidate = candidates[index];
            ArrayList<Footprint> measured = new ArrayList<>();
            if (footprints != null) for (Footprint item : footprints) {
                if (item != null && item.isUsable() && candidate.legName.equals(item.legName)) measured.add(item);
            }
            if (measured.isEmpty()) measured.add(null);
            for (Footprint footprint : measured) {
                RectF bounds = rect(screen[0], screen[1], safeWidth, safeHeight, candidate, footprint);
                RectF body = footprint == null ? bounds : footprint.collisionBounds(bounds);
                // Transparent padding and a thin leader may touch an edge; the opaque body
                // must fit, and its real geographic anchor must remain visible (checked above).
                if (!insideSafeViewport(body)) { clipped++; continue; }
                String obstacle = overlappingOwner(body, ignoreOwner ? owner : null);
                if (obstacle != null) { occupiedCount++; blockingOwner = obstacle; continue; }
                int variant = footprint == null ? 0 : footprint.variant;
                double score = score(body, candidate, index, previous, screen,
                        latitude, longitude, routeSegmentIndex, routeSegmentPosition, ignoreOwner ? owner : null);
                score += variant * 10000d;
                if (previous != null && candidate.legName.equals(previous.legName)
                        && variant != previous.variant) score += SLOT_CHANGE_PENALTY;
                if (score < bestScore) {
                    best = candidate; bestFootprint = footprint; bestRect = body; bestScore = score;
                }
            }
        }
        if (best == null || bestRect == null) {
            optionalFailure = "body_clipped:" + clipped + ";occupied:" + occupiedCount + ";owner:" + blockingOwner;
            return null;
        }
        optionalFailure = "none";
        RectF occupied = new RectF(bestRect);
        occupied.inset(-ITEM_MARGIN_PX, -ITEM_MARGIN_PX);
        reservations.add(new Reservation(owner, key, occupied));
        return placement(best, bestFootprint);
    }

    /** Reserves an immovable placemark whose visual centre must remain on its map coordinate. */
    Placement reserveCentered(String owner, String key, double latitude, double longitude,
                              int bitmapWidth, int bitmapHeight) {
        clearReservation(owner, key);
        float[] screen = projectOrNull(latitude, longitude);
        int safeWidth = Math.max(1, bitmapWidth);
        int safeHeight = Math.max(1, bitmapHeight);
        Candidate centered = CENTER;
        if (screen == null || screen[0] < 0f || screen[1] < 0f
                || screen[0] > viewportWidth || screen[1] > viewportHeight) {
            return new Placement(centered.anchorX, centered.anchorY, centered.legName);
        }
        RectF occupied = rect(screen[0], screen[1], safeWidth, safeHeight, centered);
        occupied.inset(-ITEM_MARGIN_PX, -ITEM_MARGIN_PX);
        reservations.add(new Reservation(owner, key, occupied));
        return new Placement(centered.anchorX, centered.anchorY, centered.legName);
    }

    /** Reserves a fixed pin footprint while its tail remains on the exact route coordinate. */
    Placement reserveFixed(String owner, String key, double latitude, double longitude,
                           int bitmapWidth, int bitmapHeight, float anchorX, float anchorY) {
        clearReservation(owner, key);
        float safeAnchorX = Math.max(0f, Math.min(1f, anchorX));
        float safeAnchorY = Math.max(0f, Math.min(1f, anchorY));
        Candidate fixed = new Candidate(safeAnchorX, safeAnchorY, "FIXED");
        float[] screen = projectOrNull(latitude, longitude);
        if (screen != null) {
            RectF occupied = rect(screen[0], screen[1], Math.max(1, bitmapWidth),
                    Math.max(1, bitmapHeight), fixed);
            occupied.inset(-ITEM_MARGIN_PX, -ITEM_MARGIN_PX);
            reservations.add(new Reservation(owner, key, occupied));
        }
        return new Placement(fixed.anchorX, fixed.anchorY, fixed.legName);
    }

    /**
     * Returns whether a point-backed visual belongs to the current viewport. Polygons can remain
     * partly visible after their apex leaves the screen while MapKit culls the placemark at that
     * apex. Camera signs use this common decision for both objects, preventing an orphan sector.
     * Projection failures deliberately keep the group visible; source freshness still expires it.
     */
    boolean isPointInsideViewport(double latitude, double longitude) {
        float[] screen = projectOrNull(latitude, longitude);
        if (screen == null) return true;
        return screen[0] >= 0f && screen[0] <= viewportWidth
                && screen[1] >= 0f && screen[1] <= viewportHeight;
    }

    // The replay harness also queries the ordinary (no lanes) entry rule in isolation.
    boolean hasApproachRoom(double latitude, double longitude, double meters, int height) {
        return approachFailure(projectOrNull(latitude, longitude), meters, height, false) == null;
    }

    private String approachFailure(float[] target, double meters, int height, boolean combined) {
        if (!routeActive || !Double.isFinite(meters) || meters < 0d) return "invalid_approach";
        if (target == null) return "projection";
        if (!validCoordinate(vehicleLatitude, vehicleLongitude)
                || projectOrNull(vehicleLatitude, vehicleLongitude) == null) return "cursor_projection";
        return entryAnchorFailure(target[0], target[1], height, combined);
    }

    private String entryAnchorFailure(float x, float y, float height, boolean combined) {
        if (!combined) return height > 0 && y >= safeTop() + height ? null : "approach_height";
        // Perspective and bends rule out extrapolating screen Y from route distance.
        // A side/below slot may be clear even when no entire sign fits above the turn.
        return visibleTip(x, y) ? null : "anchor_clipped";
    }

    private boolean visibleTip(float x, float y) {
        if (!insideRoundedMask(x, y)) return false;
        return (x >= safeLeft() && x <= safeRight() && y >= safeTop() && y <= safeBottom())
                || inSoftStrip(x, y);
    }

    // An arrow tip can cross one gradient, never a hard clip, corner or second
    // gradient. Keep the six-pixel inset and the separate alpha-blur mask.
    private boolean inSoftStrip(float x, float y) {
        if (viewportMask == null || viewportMask.length != 11) return false;
        boolean side = x < safeLeft() || x > safeRight();
        boolean end = y < safeTop() || y > safeBottom();
        return side != end && x >= Math.max(viewportMask[7], viewportMask[5]) + VIEWPORT_MARGIN_PX
                && x <= Math.min(viewportMask[9], viewportWidth - viewportMask[5]) - VIEWPORT_MARGIN_PX
                && y >= Math.max(viewportMask[8], viewportMask[6]) + VIEWPORT_MARGIN_PX
                && y <= Math.min(viewportMask[10], viewportHeight - viewportMask[6]) - VIEWPORT_MARGIN_PX;
    }

    // Bound the whole stock leader, not just its point. Use the identical
    // reservation for planning, upload, other map layers and callback readback.
    private static RectF attachmentBounds(float x, float y, RectF body) {
        return new RectF(Math.min(x - 4f, body.left), Math.min(y - 4f, body.top),
                Math.max(x + 4f, body.right), Math.max(y + 4f, body.bottom));
    }

    private boolean attachmentBlocked(String owner, RectF box) {
        if (overlappingOwner(box, owner) != null) return true;
        // A new app mask may arrive before beginLayout() rebuilds reservations.
        for (RectF area : protectedAreas) if (overlapArea(box, area) > 0d) return true;
        return false;
    }

    private boolean attachmentClear(String owner, float[] point, RectF body, Footprint f,
                                    boolean planning) {
        float x = point[0], y = point[1];
        if (!inSoftStrip(x, y)) return true;
        if (!insideRoundedMask(x, y)) return false;
        if (!attachmentBlocked(owner, attachmentBounds(x, y, body))) return true;
        // A pin beside a diagonal in the cluster gradient may only hit
        // transparent padding of the bounding rectangle. The body and tip are
        // unconditional vetoes. Never infer the native arm from a guessed slope.
        if (hud || f.nativeCorner != null || f.legName.endsWith("_CENTER")
                || attachmentBlocked(owner, body)
                || attachmentBlocked(owner, new RectF(x - 4, y - 4, x + 4, y + 4))) return false;
        if (planning) f.measureInk();
        if (f.ink == null) return false;
        float left = x - f.anchorX * f.width, top = y - f.anchorY * f.height;
        RectF band = new RectF(body);
        for (int i = 0; i < f.ink.length; i += 2) {
            if (f.ink[i + 1] <= f.ink[i]) continue;
            // Full non-zero alpha, rounded out by a filtering pixel.
            band.left = left + f.ink[i] - 1;
            band.right = left + f.ink[i + 1] + 1;
            band.top = top + i * 2 - 1;
            band.bottom = top + Math.min(f.height, i * 2 + 4) + 1;
            if (attachmentBlocked(owner, band)) return false;
        }
        return true;
    }

    boolean isBodyInsideViewport(double latitude, double longitude, float tipX, float tipY,
                                 float left, float top, float right, float bottom) {
        float[] screen = projectOrNull(latitude, longitude);
        if (screen == null || screen[0] < 0 || screen[0] >= viewportWidth
                || screen[1] < 0 || screen[1] >= viewportHeight) return false;
        float x = screen[0] - tipX, y = screen[1] - tipY;
        return insideSafeViewport(new RectF(x + left, y + top,
                x + right, y + bottom));
    }

    /** Unlike point visibility, a handoff requires the entire displayed card to fit. */
    boolean isBitmapInsideViewport(double latitude, double longitude, int width, int height,
                                    float anchorX, float anchorY) {
        float[] screen = projectOrNull(latitude, longitude);
        if (screen == null || width <= 0 || height <= 0) return false;
        return insideSafeViewport(rect(screen[0], screen[1], width, height,
                new Candidate(anchorX, anchorY, "FIXED")));
    }

    private float[] projectOrNull(double latitude, double longitude) {
        Object currentWindow = mapWindow;
        if (currentWindow != null) {
            try {
                Class<?> pointClass = Class.forName("com.yandex.mapkit.geometry.Point");
                Object point = pointClass.getConstructor(double.class, double.class)
                        .newInstance(latitude, longitude);
                Method projection = ReflectMethods.publicMethod(currentWindow.getClass(),
                        "worldToScreen", new Class<?>[]{pointClass});
                Object screenPoint = projection.invoke(currentWindow, point);
                if (screenPoint != null) {
                    float x = ((Number) ReflectMethods.publicMethod(screenPoint.getClass(),
                            "getX", new Class<?>[0]).invoke(screenPoint)).floatValue();
                    float y = ((Number) ReflectMethods.publicMethod(screenPoint.getClass(),
                            "getY", new Class<?>[0]).invoke(screenPoint)).floatValue();
                    if (Float.isFinite(x) && Float.isFinite(y)) return new float[]{x, y};
                }
            } catch (Throwable ignored) {
                // Without a real projection the caller keeps a deterministic side but does not
                // reserve an invented centre point or score an invented route position.
            }
        }
        return null;
    }

    private float[] projectedRoutePoint(int index) {
        if (index < 0 || index >= routePoints.size()) return null;
        float[][] cache = projectedRoutePoints;
        if (cache == null || cache.length != routePoints.size()) {
            cache = new float[routePoints.size()][];
            projectedRoutePoints = cache;
        }
        float[] projected = cache[index];
        if (projected != null) return projected;
        RoutePoint point = routePoints.get(index);
        if (!validCoordinate(point.latitude, point.longitude)) return null;
        projected = projectOrNull(point.latitude, point.longitude);
        if (projected != null) cache[index] = projected;
        return projected;
    }

    private double score(RectF bounds, Candidate candidate, int preferenceIndex,
                         Placement previous, float[] sourceScreen,
                         double latitude, double longitude, int routeSegmentIndex,
                         double routeSegmentPosition) {
        return score(bounds, candidate, preferenceIndex, previous, sourceScreen, latitude,
                longitude, routeSegmentIndex, routeSegmentPosition, null);
    }

    private double score(RectF bounds, Candidate candidate, int preferenceIndex,
                         Placement previous, float[] sourceScreen,
                         double latitude, double longitude, int routeSegmentIndex,
                         double routeSegmentPosition, String ignoredOwner) {
        float safeLeft = safeLeft();
        float safeTop = safeTop();
        float safeRight = safeRight();
        float safeBottom = safeBottom();
        double outside = Math.max(0f, safeLeft - bounds.left)
                + Math.max(0f, bounds.right - safeRight)
                + Math.max(0f, safeTop - bounds.top)
                + Math.max(0f, bounds.bottom - safeBottom);
        if (!insideSafeViewport(bounds) && outside == 0d) outside = VIEWPORT_MARGIN_PX;
        double overlap = 0d;
        for (int i = 0; i < reservations.size(); i++) {
            Reservation reservation = reservations.get(i);
            if (reservation.owner.equals(ignoredOwner)) continue;
            double area = overlapArea(bounds, reservation.bounds);
            if (area <= 0 || sameSignalAreaAlreadyCounted(reservation, i)) continue;
            overlap += hud && OWNER_TRAFFIC_LIGHTS.equals(reservation.owner) ? 2d * area : area;
        }
        double routeOcclusion = routeOcclusion(bounds, sourceScreen,
                latitude, longitude, routeSegmentIndex, routeSegmentPosition);
        double stability = previous != null && !candidate.legName.equals(previous.legName)
                ? SLOT_CHANGE_PENALTY : 0d;
        return outside * OUT_OF_BOUNDS_WEIGHT
                + overlap * OVERLAP_WEIGHT
                + routeOcclusion
                + stability
                + preferenceIndex;
    }

    /** Measures screen pixels of route hidden by a candidate, weighted toward the future. */
    private double routeOcclusion(RectF bounds, float[] sourceScreen,
                                  double latitude, double longitude,
                                  int suppliedSegmentIndex, double suppliedSegmentPosition) {
        if (!routeActive || routePoints.size() < 2 || mapWindow == null) return 0d;
        int segmentIndex = suppliedSegmentIndex;
        double eventSegmentPosition = suppliedSegmentPosition;
        if (segmentIndex < 0 || segmentIndex >= routePoints.size() - 1
                || !Double.isFinite(eventSegmentPosition)
                || eventSegmentPosition < 0d || eventSegmentPosition > 1d) {
            segmentIndex = nearestRouteSegment(latitude, longitude);
            eventSegmentPosition = .5d;
        }
        if (segmentIndex < 0) return 0d;
        boolean progressBeforeEvent = currentRouteSegmentIndex >= 0
                && currentRouteSegmentIndex < routePoints.size() - 1
                && Double.isFinite(currentRouteSegmentPosition)
                && (currentRouteSegmentIndex < segmentIndex
                || currentRouteSegmentIndex == segmentIndex
                && currentRouteSegmentPosition <= eventSegmentPosition);
        int first = Math.max(0, segmentIndex - ROUTE_APPROACH_SEGMENTS);
        if (progressBeforeEvent) first = Math.max(first, currentRouteSegmentIndex);
        int last = Math.min(routePoints.size() - 2,
                segmentIndex + ROUTE_AFTER_EVENT_SEGMENTS);
        RectF corridor = new RectF(bounds);
        corridor.inset(-ROUTE_CLEARANCE_PX, -ROUTE_CLEARANCE_PX);
        float[] vehicleScreen = progressBeforeEvent
                ? projectOrNull(vehicleLatitude, vehicleLongitude) : null;
        double result = 0d;
        for (int index = first; index <= last; index++) {
            float[] from = index == currentRouteSegmentIndex && vehicleScreen != null
                    ? vehicleScreen : projectedRoutePoint(index);
            float[] to = projectedRoutePoint(index + 1);
            if (from == null || to == null) continue;
            double turnMultiplier = routeTurnMultiplier(index);
            if (index < segmentIndex) {
                result += clippedSegmentLength(corridor,
                        from[0], from[1], to[0], to[1])
                        * ROUTE_APPROACH_WEIGHT * turnMultiplier;
            } else if (index == segmentIndex) {
                // Split the exact event segment at the real source point. This protects both the
                // visible approach and the departure after a left/right turn instead of replacing
                // the whole segment by one guessed direction.
                result += clippedSegmentLength(corridor,
                        from[0], from[1], sourceScreen[0], sourceScreen[1])
                        * ROUTE_APPROACH_WEIGHT * turnMultiplier;
                result += clippedSegmentLength(corridor,
                        sourceScreen[0], sourceScreen[1], to[0], to[1])
                        * ROUTE_FORWARD_WEIGHT * turnMultiplier;
            } else {
                result += clippedSegmentLength(corridor,
                        from[0], from[1], to[0], to[1])
                        * ROUTE_FORWARD_WEIGHT * turnMultiplier;
            }
        }
        return result;
    }

    /** Weights route pixels around a bend so a short turn cannot lose to a long straight. */
    private double routeTurnMultiplier(int segmentIndex) {
        double atStart = projectedBend(segmentIndex - 1, segmentIndex,
                segmentIndex + 1);
        double atEnd = projectedBend(segmentIndex, segmentIndex + 1,
                segmentIndex + 2);
        return 1d + Math.max(atStart, atEnd) * ROUTE_TURN_BONUS;
    }

    /** Returns 0 for straight travel, 1 for a right angle and 2 for a U-turn. */
    private double projectedBend(int beforeIndex, int cornerIndex, int afterIndex) {
        float[] before = projectedRoutePoint(beforeIndex);
        float[] corner = projectedRoutePoint(cornerIndex);
        float[] after = projectedRoutePoint(afterIndex);
        if (before == null || corner == null || after == null) return 0d;
        double incomingX = corner[0] - before[0];
        double incomingY = corner[1] - before[1];
        double outgoingX = after[0] - corner[0];
        double outgoingY = after[1] - corner[1];
        double incomingLength = Math.hypot(incomingX, incomingY);
        double outgoingLength = Math.hypot(outgoingX, outgoingY);
        if (incomingLength < 1d || outgoingLength < 1d) return 0d;
        double cosine = (incomingX * outgoingX + incomingY * outgoingY)
                / (incomingLength * outgoingLength);
        return 1d - Math.max(-1d, Math.min(1d, cosine));
    }

    private int nearestRouteSegment(double latitude, double longitude) {
        if (!validCoordinate(latitude, longitude) || routePoints.size() < 2) return -1;
        int first = currentRouteSegmentIndex >= 0
                ? Math.max(0, Math.min(routePoints.size() - 2,
                currentRouteSegmentIndex - 1)) : 0;
        int bestIndex = -1;
        double bestDistance = Double.POSITIVE_INFINITY;
        double longitudeScale = Math.max(.1d, Math.cos(Math.toRadians(latitude)));
        for (int index = first; index < routePoints.size() - 1; index++) {
            RoutePoint from = routePoints.get(index);
            RoutePoint to = routePoints.get(index + 1);
            if (!validCoordinate(from.latitude, from.longitude)
                    || !validCoordinate(to.latitude, to.longitude)) continue;
            double distance = pointToSegmentSquared(
                    longitude * longitudeScale, latitude,
                    from.longitude * longitudeScale, from.latitude,
                    to.longitude * longitudeScale, to.latitude);
            if (distance < bestDistance) {
                bestDistance = distance;
                bestIndex = index;
            }
        }
        return bestIndex;
    }

    private static double pointToSegmentSquared(double px, double py,
                                                double x1, double y1,
                                                double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double lengthSquared = dx * dx + dy * dy;
        if (lengthSquared <= 1e-20d) {
            double ox = px - x1;
            double oy = py - y1;
            return ox * ox + oy * oy;
        }
        double position = ((px - x1) * dx + (py - y1) * dy) / lengthSquared;
        position = Math.max(0d, Math.min(1d, position));
        double ox = px - (x1 + position * dx);
        double oy = py - (y1 + position * dy);
        return ox * ox + oy * oy;
    }

    /** Liang-Barsky clipping returns the exact segment length hidden by the inflated card. */
    static double clippedSegmentLength(RectF bounds, float x1, float y1,
                                       float x2, float y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double enter = 0d;
        double exit = 1d;
        double p = -dx;
        double q = x1 - bounds.left;
        if (Math.abs(p) < 1e-9d) {
            if (q < 0d) return 0d;
        } else {
            double ratio = q / p;
            if (p < 0d) enter = Math.max(enter, ratio);
            else exit = Math.min(exit, ratio);
            if (enter > exit) return 0d;
        }
        p = dx;
        q = bounds.right - x1;
        if (Math.abs(p) < 1e-9d) {
            if (q < 0d) return 0d;
        } else {
            double ratio = q / p;
            if (p < 0d) enter = Math.max(enter, ratio);
            else exit = Math.min(exit, ratio);
            if (enter > exit) return 0d;
        }
        p = -dy;
        q = y1 - bounds.top;
        if (Math.abs(p) < 1e-9d) {
            if (q < 0d) return 0d;
        } else {
            double ratio = q / p;
            if (p < 0d) enter = Math.max(enter, ratio);
            else exit = Math.min(exit, ratio);
            if (enter > exit) return 0d;
        }
        p = dy;
        q = bounds.bottom - y1;
        if (Math.abs(p) < 1e-9d) {
            if (q < 0d) return 0d;
        } else {
            double ratio = q / p;
            if (p < 0d) enter = Math.max(enter, ratio);
            else exit = Math.min(exit, ratio);
            if (enter > exit) return 0d;
        }
        return Math.hypot(dx, dy) * Math.max(0d, exit - enter);
    }

    private static double overlapArea(RectF first, RectF second) {
        float width = Math.min(first.right, second.right) - Math.max(first.left, second.left);
        float height = Math.min(first.bottom, second.bottom) - Math.max(first.top, second.top);
        return width > 0f && height > 0f ? (double) width * height : 0d;
    }

    private boolean insideSafeViewport(RectF bounds) {
        return bounds.left >= safeLeft() && bounds.top >= safeTop()
                && bounds.right <= safeRight() && bounds.bottom <= safeBottom()
                && insideRoundedMask(bounds.left, bounds.top) && insideRoundedMask(bounds.right, bounds.top)
                && insideRoundedMask(bounds.left, bounds.bottom) && insideRoundedMask(bounds.right, bounds.bottom);
    }

    private float safeLeft() { return VIEWPORT_MARGIN_PX + (viewportMask == null ? 0f : Math.max(Math.max(0f, viewportMask[0]), Math.max(0f, viewportMask[5]))); }
    private float safeTop() { return VIEWPORT_MARGIN_PX + (viewportMask == null ? 0f : Math.max(Math.max(0f, viewportMask[1]), Math.max(0f, viewportMask[6]))); }
    private float safeRight() { return (viewportMask == null ? viewportWidth : Math.min(viewportMask[2], viewportWidth - Math.max(0f, viewportMask[5]))) - VIEWPORT_MARGIN_PX; }
    private float safeBottom() { return (viewportMask == null ? viewportHeight : Math.min(viewportMask[3], viewportHeight - Math.max(0f, viewportMask[6]))) - VIEWPORT_MARGIN_PX; }

    private boolean insideRoundedMask(float x, float y) {
        if (viewportMask == null) return true;
        // Rounding/fade belong to the original TextureView, not to a new rounded rectangle
        // invented at the parent's clipping edge. Clipping and the original mask intersect.
        float l = 0f, t = 0f, r = viewportWidth, b = viewportHeight;
        float radius = Math.max(0f, Math.min(viewportMask[4], Math.min(r - l, b - t) / 2f));
        float cx = Math.max(l + radius, Math.min(r - radius, x));
        float cy = Math.max(t + radius, Math.min(b - radius, y));
        return (x - cx) * (x - cx) + (y - cy) * (y - cy) <= radius * radius;
    }

    // The HUD scores one signal body at double weight. On the cluster, a
    // proposed move retains its separate weight; the two upload states share one.
    private boolean signalSlot(String key) {
        return key != null && (key.endsWith(":pending") || key.endsWith(":displayed")
                || (hud && key.endsWith(":candidate")));
    }

    // Avoid double charging a countdown on top of itself.
    private boolean sameSignalAreaAlreadyCounted(Reservation item, int before) {
        if (!OWNER_TRAFFIC_LIGHTS.equals(item.owner) || !signalSlot(item.key)) return false;
        int split = item.key.lastIndexOf(':');
        if (split <= 0) return false;
        RectF b = item.bounds;
        for (int i = before - 1; i >= 0; --i) {
            Reservation prev = reservations.get(i);
            if (!item.owner.equals(prev.owner) || !signalSlot(prev.key)) continue;
            RectF a = prev.bounds;
            if (a.left == b.left && a.right == b.right && a.top == b.top && a.bottom == b.bottom
                    && split == prev.key.lastIndexOf(':') && item.key.regionMatches(0, prev.key, 0, split))
                return true;
        }
        return false;
    }

    private boolean overlapsReservation(RectF bounds) {
        return overlappingOwner(bounds) != null;
    }

    private String overlappingOwner(RectF bounds) {
        return overlappingOwner(bounds, null);
    }

    private String overlappingOwner(RectF bounds, String ignoredOwner) {
        for (Reservation reservation : reservations) {
            if (reservation.owner.equals(ignoredOwner)) continue;
            if (overlapArea(bounds, reservation.bounds) > 0d) return reservation.owner;
        }
        return null;
    }

    private static RectF rect(float x, float y, int width, int height, Candidate candidate) {
        float left = x - candidate.anchorX * width;
        float top = y - candidate.anchorY * height;
        return new RectF(left, top, left + width, top + height);
    }

    private static RectF rect(float x, float y, int fallbackWidth, int fallbackHeight,
                              Candidate candidate, Footprint footprint) {
        if (footprint == null) return rect(x, y, fallbackWidth, fallbackHeight, candidate);
        float left = x - footprint.anchorX * footprint.width;
        float top = y - footprint.anchorY * footprint.height;
        return new RectF(left, top, left + footprint.width, top + footprint.height);
    }

    private static Placement placement(Candidate candidate, Footprint footprint) {
        return footprint == null
                ? new Placement(candidate.anchorX, candidate.anchorY, candidate.legName)
                : new Placement(footprint.anchorX, footprint.anchorY, candidate.legName, footprint.variant);
    }

    private static Footprint footprintFor(List<Footprint> footprints, String legName) {
        if (footprints == null) return null;
        for (Footprint footprint : footprints) {
            if (footprint != null && footprint.isUsable()
                    && legName.equals(footprint.legName)) return footprint;
        }
        return null;
    }

    /** Fixed set understood by both stock lane and traffic-light renderers. */
    static String[] placementLegNames() {
        return PLACEMENT_LEG_NAMES.clone();
    }

    /** Side placements are preferred; diagonal and vertical slots resolve crowded junctions. */
    private static Candidate[] candidates(boolean preferRight) {
        return preferRight ? RIGHT_FIRST_CANDIDATES : LEFT_FIRST_CANDIDATES;
    }

    private static boolean validCoordinate(double latitude, double longitude) {
        return Double.isFinite(latitude) && latitude >= -90d && latitude <= 90d
                && Double.isFinite(longitude) && longitude >= -180d && longitude <= 180d;
    }

    private static Object invoke(Object target, String name, Class<?>[] parameterTypes,
                                 Object... arguments) throws Exception {
        Method method = ReflectMethods.publicMethod(target.getClass(), name, parameterTypes);
        return method.invoke(target, arguments);
    }

    static final class Placement {
        final float anchorX;
        final float anchorY;
        final String legName;
        final int variant;

        Placement(float anchorX, float anchorY, String legName) {
            this(anchorX, anchorY, legName, 0);
        }

        Placement(float anchorX, float anchorY, String legName, int variant) {
            this.anchorX = anchorX;
            this.anchorY = anchorY;
            this.legName = legName;
            this.variant = variant;
        }

        boolean sameSlot(Placement other) {
            return other != null && legName.equals(other.legName) && variant == other.variant;
        }
    }

    /** Exact rendered bitmap geometry for one stock Yandex leg position. */
    static final class Footprint {
        final String legName;
        final int width;
        final int height;
        final float anchorX;
        final float anchorY;
        final RectF collisionBody;
        final int variant;
        final Footprint nativeCorner;
        final int bodyOffset, split, maskedRows, sideEdge;
        final float shear, stretch;

        // Only probed for a blocked native corner in the cluster gradient.
        // The renderer retains the exact measured texture for upload. No SDK
        // view creation or bitmap readback from ready/visible queries.
        interface InkReader { int[] read(Footprint f) throws Exception; }
        InkReader inkReader;
        private int[] ink;
        private boolean continuedAtCursor;

        private void measureInk() {
            InkReader reader = inkReader;
            if (reader == null) return;
            inkReader = null;
            if ((long) width * height > 128 * 1024) return;
            try {
                int[] pixels = reader.read(this);
                if (pixels == null || pixels.length != width * height) return;
                int[] rows = new int[((height + 3) / 4) * 2];
                boolean any = false;
                for (int i = 0; i < rows.length; i += 2) {
                    int lo = width, hi = 0;
                    for (int y = i * 2; y < Math.min(height, i * 2 + 4); y++) {
                        int start = y * width;
                        for (int x = 0; x < width; x++) {
                            if ((pixels[start + x] >>> 24) == 0) continue;
                            lo = Math.min(lo, x);
                            hi = Math.max(hi, x + 1);
                        }
                    }
                    rows[i] = lo;
                    rows[i + 1] = hi;
                    any |= hi > lo;
                }
                if (any) ink = rows;
            } catch (Exception | LinkageError unavailable) {
                // A failed optional scan must leave the original veto in force.
                ink = null;
            }
        }

        Footprint(String legName, int width, int height, float anchorX, float anchorY) {
            this(legName, width, height, anchorX, anchorY, null);
        }

        Footprint(String legName, int width, int height, float anchorX, float anchorY,
                  RectF collisionBody) {
            this(legName, width, height, anchorX, anchorY, collisionBody, 0);
        }

        Footprint(String legName, int width, int height, float anchorX, float anchorY,
                  RectF collisionBody, int variant) {
            this.legName = legName == null ? "" : legName;
            this.width = width;
            this.height = height;
            this.anchorX = anchorX;
            this.anchorY = anchorY;
            this.collisionBody = collisionBody == null ? null : new RectF(collisionBody);
            this.variant = variant;
            nativeCorner = null;
            bodyOffset = split = maskedRows = sideEdge = 0;
            shear = 0;
            stretch = 1;
        }

        // Variants 0..15 already describe native legs and extended corners.
        // Encode the signed offset in the slot identity so no queued image can
        // be reused for a different anchor, even when both heights are equal.
        private static final int MAX_RISE = 24;
        private static final int SIDE_ORIGIN = 16 + MAX_RISE;

        // Mask variants have distinct identities so neither an old image nor
        // an in-flight unmasked upload may satisfy this placement.
        static final int FIRST_TIP_MASK = SIDE_ORIGIN + MAX_RISE + 1;
        static final int LAST_TIP_MASK = FIRST_TIP_MASK + 2;
        static final int CURSOR_SIDE = LAST_TIP_MASK + 1;
        private static final int CURSOR_RISE = 12;
        // A longer measured leg has a different raster even for the same rise.
        private static final int OUTER_SIDE_ORIGIN = CURSOR_SIDE + 1 + MAX_RISE;
        static final int LAST_SIDE = OUTER_SIDE_ORIGIN + MAX_RISE;
        private static final int MAX_CURSOR_RISE = 30;
        private static final int LAST_CURSOR_SIDE = LAST_SIDE + MAX_CURSOR_RISE - CURSOR_RISE;

        // These identities are distinct from tilted side arms, even when
        // the two rasters have the same integer dimensions. Reuse the
        // existing below-body transform and mask used by raised corners.
        private static final int[] CENTRE_SPANS = {40, 32};
        private static final int CENTRE_LIMIT = 32;
        private static final int CENTRE_BASE = LAST_CURSOR_SIDE + 1 + CENTRE_LIMIT;
        private static final int CENTRE_STRIDE = 2 * CENTRE_LIMIT + 1;
        private static final int LAST_CENTRE = LAST_CURSOR_SIDE + CENTRE_SPANS.length * CENTRE_STRIDE;

        private static final int FAR_ORIGIN = LAST_CENTRE + 1 + MAX_RISE;
        private static final int FAR_CURSOR_ORIGIN = FAR_ORIGIN + MAX_RISE;
        private static final int LAST_FAR = FAR_CURSOR_ORIGIN + MAX_CURSOR_RISE;
        boolean farSide() { return variant > LAST_CENTRE && nativeCorner != null; }
        private int centreIndex() {
            return (variant - CENTRE_BASE + CENTRE_LIMIT) / CENTRE_STRIDE;
        }

        boolean shiftedCentre() {
            return variant > LAST_CURSOR_SIDE && variant <= LAST_CENTRE
                    && nativeCorner != null && "BOTTOM_CENTER".equals(legName);
        }

        int centreLimit(int reach) {
            float join = anchorX * width;
            float room = Math.min(join - collisionBody.left, collisionBody.right - join) - ITEM_MARGIN_PX;
            return Math.min((int) room, Math.min(CENTRE_LIMIT, reach));
        }

        Footprint shiftCentre(int reach, int shift) {
            if (variant != 1 || !"BOTTOM_CENTER".equals(legName) || collisionBody == null
                    || Math.abs(shift) > centreLimit(reach)) return null;
            int cut = (int) Math.ceil(collisionBody.bottom);
            float span = anchorY * height - cut;
            float length = reach + collisionBody.bottom - cut;
            if (span < 12 || height - cut > span + 8 || length > span * 1.6f
                    || length < span * .75f || Math.abs(shift) > 1.15f * span) return null;
            int slot = reach == CENTRE_SPANS[0] ? 0 : 1;
            return new Footprint(this, CENTRE_BASE + slot * CENTRE_STRIDE + shift, cut,
                    shift / span, length / span);
        }

        Footprint repeatCentre(Footprint previous) {
            if (variant != 1 || !previous.shiftedCentre()) return null;
            int offset = previous.variant - CENTRE_BASE + CENTRE_LIMIT;
            return shiftCentre(CENTRE_SPANS[offset / CENTRE_STRIDE], offset % CENTRE_STRIDE - CENTRE_LIMIT);
        }

        boolean tipMasked() {
            return shiftedCentre() || variant >= FIRST_TIP_MASK && variant <= LAST_TIP_MASK && nativeCorner != null;
        }

        int sideRise() {
            if (farSide()) return variant - (cursorSide() ? FAR_CURSOR_ORIGIN : FAR_ORIGIN);
            if (cursorSide()) return CURSOR_RISE + (variant == CURSOR_SIDE ? 0 : variant - LAST_SIDE);
            if (variant > CURSOR_SIDE && variant <= LAST_SIDE && nativeCorner != null)
                return variant - OUTER_SIDE_ORIGIN;
            return variant >= 16 && variant < FIRST_TIP_MASK && nativeCorner != null
                    ? variant - SIDE_ORIGIN : 0;
        }

        boolean cursorSide() { return sideEdge > 0 && nativeCorner != null; }
        int sideLeft() { return Math.min(sideEdge, split); }
        int sideRight() { return Math.max(sideEdge, split); }
        int sideTop() { return Math.max(0, (int) Math.floor(anchorY * height - sideRise() - ITEM_MARGIN_PX)); }
        int sideBottom() {
            // The cursor-facing end is cut at sideEdge, not at the geographic
            // tip. Bound and clip the retained raster at that same column.
            float end = anchorY * height;
            if (cursorSide() && variant != CURSOR_SIDE) end += (sideEdge - anchorX * width) * shear;
            return Math.min(height, (int) Math.ceil(end + ITEM_MARGIN_PX));
        }

        private float tailJoin() {
            if (shiftedCentre()) return bodyOffset + nativeCorner.anchorX * nativeCorner.width;
            return "BOTTOM_LEFT".equals(legName) ? collisionBody.left + 2 * ITEM_MARGIN_PX
                    : collisionBody.right - 2 * ITEM_MARGIN_PX;
        }

        int tailLeft() {
            return Math.max(0, (int) Math.floor(Math.min(anchorX * width, tailJoin()) - ITEM_MARGIN_PX));
        }

        int tailRight() {
            return Math.min(width, (int) Math.ceil(Math.max(anchorX * width, tailJoin()) + ITEM_MARGIN_PX));
        }

        int uncutBottom() { return Math.min(height, (int) Math.ceil(anchorY * height)); }

        int tailBottom() { return uncutBottom() - maskedRows; }

        // Only a raster mask changes. Do not move the tip, artwork, or anchor.
        private Footprint(int rows, Footprint base) {
            sideEdge = base.sideEdge;
            nativeCorner = base.nativeCorner;
            legName = base.legName;
            variant = base.variant;
            split = base.split;
            shear = base.shear;
            stretch = base.stretch;
            bodyOffset = base.bodyOffset;
            width = base.width;
            height = base.height;
            anchorX = base.anchorX;
            anchorY = base.anchorY;
            collisionBody = base.collisionBody;
            maskedRows = rows;
        }

        private int sideCut() {
            return "RIGHT_CENTER".equals(legName)
                    ? (int) Math.ceil(collisionBody.right) : (int) Math.floor(collisionBody.left);
        }

        int maxRise() {
            return variant == 2 || variant == 3 || variant == 11 ? sideLimit() : 0;
        }

        private int sideLimit() {
            if (!lateral(legName) || collisionBody == null || !isUsable()) return 0;
            boolean right = "RIGHT_CENTER".equals(legName);
            float span = (anchorX * width - sideCut()) * (right ? 1 : -1);
            float endPadding = right ? width * (1f - anchorX) : width * anchorX;
            float h = collisionBody.bottom - collisionBody.top;
            if (span < 12 || endPadding < 0 || endPadding > 8 || h < 4) return 0;
            return Math.min(MAX_RISE, (int) (Math.min(span, h - 1f) * .5f));
        }

        Footprint tiltSide(int rise) {
            if (rise == 0 || Math.abs(rise) > maxRise()) return null;
            return new Footprint(this, rise, 0);
        }

        private int maxCursorRise() {
            if ((variant != 3 && variant != 11) || sideLimit() < CURSOR_RISE) return 0;
            // Keep the join below the upper half-height and within a 3:5 slope.
            float span = Math.abs(anchorX * width - sideCut());
            float h = collisionBody.bottom - collisionBody.top;
            return Math.min(MAX_CURSOR_RISE, (int) Math.min(span * .6f, (h - 1f) * .5f));
        }

        private Footprint cursorSide(int edge, int rise) {
            if (rise < (variant == 11 ? 4 : CURSOR_RISE) || rise > maxCursorRise() || edge <= 0 || edge >= width) return null;
            int direction = "RIGHT_CENTER".equals(legName) ? -1 : 1;
            float hidden = direction * (edge - anchorX * width);
            if (hidden <= 0 || hidden > 36 || direction * (sideCut() - edge) < 18) return null;
            return new Footprint(this, rise, edge);
        }

        private Footprint(Footprint source, int rise, int edge) {
            maskedRows = 0;
            sideEdge = edge;
            nativeCorner = source;
            legName = source.legName;
            variant = source.variant == 11 ? (edge > 0 ? FAR_CURSOR_ORIGIN : FAR_ORIGIN) + rise
                    : edge > 0 ? (rise == CURSOR_RISE ? CURSOR_SIDE : LAST_SIDE + rise - CURSOR_RISE)
                    : (source.variant == 3 ? OUTER_SIDE_ORIGIN : SIDE_ORIGIN) + rise;
            split = source.sideCut();
            shear = rise / (source.anchorX * source.width - split);
            stretch = 1;
            int tail = "RIGHT_CENTER".equals(legName) ? source.width - split : split;
            int padding = (int) Math.ceil(Math.abs(shear) * tail);
            bodyOffset = rise < 0 ? padding : 0;
            width = source.width;
            height = source.height + padding;
            anchorX = source.anchorX;
            anchorY = (source.anchorY * source.height + bodyOffset + rise) / height;
            RectF b = source.collisionBody;
            collisionBody = new RectF(b.left, b.top + bodyOffset, b.right, b.bottom + bodyOffset);
        }

        // The factory ties the two corner gaps together. Only if all its positions
        // fail, extend the part below the measured body. This same transform drives
        // the bitmap, the exact geographic tip and the collision rectangles.
        Footprint raisedCorner(int variant, int viewportHeight) {
            if (this.variant != 0 || collisionBody == null
                    || !("BOTTOM_LEFT".equals(legName) || "BOTTOM_RIGHT".equals(legName))) return null;
            int cut = (int) Math.ceil(collisionBody.bottom);
            float span = anchorY * height - cut;
            int gap = variant < 14 ? Math.min(32, viewportHeight / 6) : Math.min(24, viewportHeight / 8);
            boolean masked = variant >= FIRST_TIP_MASK && variant <= LAST_TIP_MASK;
            if (masked) gap = variant == FIRST_TIP_MASK ? Math.min(35, viewportHeight / 5)
                    : variant == FIRST_TIP_MASK + 1 ? Math.min(31, viewportHeight / 6)
                    : Math.min(23, viewportHeight / 8);
            float length = gap + collisionBody.bottom - cut;
            if (span < 8 || length <= span || length > 2.75f * span || height - cut > span + 8) return null;
            float shift = masked || (variant & 1) == 0 ? 0f : Math.min(6f, span * .4f);
            if ("BOTTOM_RIGHT".equals(legName)) shift = -shift;
            return new Footprint(this, variant, cut, shift / span, length / span);
        }

        private Footprint(Footprint source, int variant, int cut, float shear, float stretch) {
            maskedRows = 0;
            sideEdge = 0;
            this.nativeCorner = source;
            this.variant = variant;
            this.legName = source.legName;
            this.split = cut;
            this.shear = shear;
            this.stretch = stretch;
            int padding = (int) Math.ceil(Math.abs(shear) * (source.height - cut));
            bodyOffset = shear < 0 ? padding : 0;
            width = source.width + padding;
            height = cut + (int) Math.ceil(stretch * (source.height - cut));
            float span = source.anchorY * source.height - cut;
            anchorX = (bodyOffset + source.anchorX * source.width + shear * span) / width;
            anchorY = (cut + stretch * span) / height;
            RectF b = source.collisionBody;
            collisionBody = new RectF(b.left + bodyOffset, b.top, b.right + bodyOffset, b.bottom);
        }

        RectF collisionBounds(RectF textureBounds) {
            if (collisionBody == null) return textureBounds;
            // The text body must stay clear. A shared fork/tail tip and transparent padding
            // are not a second opaque label and must not reject all eight placement legs.
            return new RectF(textureBounds.left + collisionBody.left,
                    textureBounds.top + collisionBody.top,
                    textureBounds.left + collisionBody.right,
                    textureBounds.top + collisionBody.bottom);
        }

        private boolean isUsable() {
            return width > 0 && height > 0
                    && Float.isFinite(anchorX) && Float.isFinite(anchorY);
        }
    }

    private static final class Candidate {
        final float anchorX;
        final float anchorY;
        final String legName;

        Candidate(float anchorX, float anchorY, String legName) {
            this.anchorX = anchorX;
            this.anchorY = anchorY;
            this.legName = legName;
        }
    }

    private static final class Reservation {
        final String owner;
        final String key;
        final RectF bounds;
        float relativeX, relativeY, relativeRight, relativeBottom;

        Reservation(String owner, String key, RectF bounds) {
            this.owner = owner;
            this.key = key;
            this.bounds = bounds;
        }
    }

    private static final class RoutePoint {
        final double latitude;
        final double longitude;

        RoutePoint(double latitude, double longitude) {
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }
}
