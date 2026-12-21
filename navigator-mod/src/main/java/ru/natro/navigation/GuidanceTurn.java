/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Match NaviKit's selected maneuver to the annotation carrying its action and road name. */
final class GuidanceTurn {
    // Both readings belong to one publisher update. Allow small progress/coordinate differences,
    // but never rank two plausible annotations by list order or by their road names.
    private static final double PROGRESS_TOLERANCE_METERS = 5d;
    private static final double POINT_TOLERANCE_METERS = 3d;
    private static final Class<?>[] NO_ARGS = new Class<?>[0];

    // Valid only for this snapshot. These are the same wrappers that passed
    // the route/distance/point checks, never re-read from a mutable list entry.
    final Object manoeuvre, position, annotation;
    final double meters, directedMeters;
    final String reason;
    // Both are distances from the cursor. Keep one rival on either side of the selection:
    // a rounded label can cover the farther rival while excluding the closest one.
    final int nextMeters;
    final int otherMeters;

    private GuidanceTurn(Object manoeuvre, Object position, Object annotation,
                         double meters, double directedMeters,
                         String reason, Rivals rivals) {
        this.directedMeters = directedMeters;
        this.manoeuvre = manoeuvre;
        this.position = position;
        this.annotation = annotation;
        this.meters = meters;
        this.reason = reason;
        boolean earlier = rivals != null && meters - rivals.before <= rivals.after - meters;
        nextMeters = rivals == null ? -1 : rounded(earlier ? rivals.before : rivals.after);
        otherMeters = rivals == null ? -1 : rounded(earlier ? rivals.after : rivals.before);
    }

    private static GuidanceTurn missing(String reason) {
        return new GuidanceTurn(null, null, null, Double.NaN, Double.NaN, reason, null);
    }

    /** The annotations used for the first row and its auxiliary fields must be
     * from the same read. Never combine the command from one probe with the
     * action, rival distances or destination signs from a discarded list. */
    static final class Reading {
        final GuidanceTurn turn;
        final List<?> annotations;
        final String probe;

        Reading(GuidanceTurn turn, List<?> annotations, String probe) {
            this.turn = turn;
            this.annotations = annotations;
            this.probe = probe;
        }

        Reading checkedAt(long sampledAt, long now, long maxAge) {
            if (sampledAt < 0 || now < sampledAt || now - sampledAt >= maxAge)
                return new Reading(missing("out_of_order"), Collections.emptyList(), "expired");
            return this;
        }
    }

    private static List<?> annotations(Supplier<List<?>> source) {
        List<?> values = source.get();
        return values != null ? values : Collections.emptyList();
    }

    static Reading select(Object guidance, Object cursor, String routeId, boolean onRoute,
                          Supplier<List<?>> readAnnotations, BooleanSupplier sameStatus) {
        if (cursor == null || guidance == null || routeId == null || routeId.isEmpty())
            return new Reading(missing("unavailable"), Collections.emptyList(), "none");
        List<?> annotations = annotations(readAnnotations);
        GuidanceTurn turn = select(guidance, cursor, annotations, routeId);
        // The two native producers may change on different callbacks. At a crossing
        // or on a missing match, probe both once, synchronously, on the SAME cursor.
        // A confirmed return to zero wins immediately. No cached/nearest target.
        boolean zero = onRoute && turn.manoeuvre != null && Math.round(turn.meters) == 0;
        boolean retry = onRoute && (turn.reason.equals("unmatched") || turn.reason.equals("absent")
                || turn.reason.equals("read_error") || turn.reason.equals("invalid"));
        if (!zero && !retry) return new Reading(turn, annotations, "single");
        annotations = annotations(readAnnotations);
        GuidanceTurn fresh = select(guidance, cursor, annotations, routeId);
        if (!sameStatus.getAsBoolean())
            return new Reading(missing("route_changed"), Collections.emptyList(), "status_changed");
        // ON_ROUTE can remain true throughout a reroute. Check the native ID
        // after the annotation walk, without relying on Java wrapper identity.
        try {
            Object route = get(guidance, "route");
            if (route == null || !routeId.equals(get(route, "getRouteId")))
                return new Reading(missing("route_changed"), Collections.emptyList(), "route_changed");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            return new Reading(missing("read_error"), Collections.emptyList(), "route_check");
        }
        return new Reading(fresh, annotations, zero ? "zero_check" : "missing_check");
    }

    static GuidanceTurn select(Object naviKitGuidance, Object routePosition, List<?> upcomingManoeuvres) {
        return select(naviKitGuidance, routePosition, upcomingManoeuvres, null);
    }

    static GuidanceTurn select(Object naviKitGuidance, Object routePosition,
                               List<?> upcomingManoeuvres, String expectedRouteId) {
        if (naviKitGuidance == null || routePosition == null || upcomingManoeuvres == null) {
            return missing("unavailable");
        }
        Object next;
        double meters;
        try {
            next = get(naviKitGuidance, "getNextManeuver");
            if (next == null) return missing("absent");
            meters = number(get(next, "getDistance"));
        } catch (Exception | LinkageError unavailable) {
            return missing("read_error");
        }
        if (!validDistance(meters)) return missing("invalid");
        try {
            Object point = pointOf(next);
            if (point != null && !validPoint(point)) return missing("invalid");

            Object route = get(naviKitGuidance, "route");
            Object routeId = route == null ? null : get(route, "getRouteId");
            if (!(routeId instanceof String) || ((String) routeId).isEmpty()) return missing("off_route");
            if (expectedRouteId != null && !expectedRouteId.equals(routeId)) return missing("route_changed");
            Class<?> positionType = Class.forName("com.yandex.mapkit.navigation.RoutePosition");
            Method onRoute = positionType.getMethod("onRoute", String.class);
            if (!Boolean.TRUE.equals(onRoute.invoke(routePosition, routeId))) return missing("off_route");

            Method distanceTo = positionType.getMethod("distanceTo", positionType);
            Object selected = null, selectedPosition = null;
            boolean distanceOnly = false;
            double directed = Double.NaN;
            int inRange = 0;
            Rivals rivals = new Rivals();
            for (Object value : upcomingManoeuvres) {
                if (value == null || value == selected) continue;
                Object position = get(value, "getPosition");
                if (position == null || !Boolean.TRUE.equals(onRoute.invoke(position, routeId))) continue;
                // A loop may cross the identical coordinate several times. Always check directed
                // distance along this route before consulting the geographic point.
                double ahead = number(distanceTo.invoke(routePosition, position));
                if (!validDistance(ahead)) continue;
                if (Math.abs(ahead - meters) <= PROGRESS_TOLERANCE_METERS) {
                    inRange++;
                    Object candidate = pointOf(position);
                    boolean noPoint = point == null || candidate == null;
                    if (candidate != null && !validPoint(candidate)) return missing("invalid");
                    if (noPoint || samePoint(point, candidate)) {
                        if (selected != null) return missing("ambiguous");
                        selected = value;
                        selectedPosition = position;
                        directed = ahead;
                        distanceOnly = noPoint;
                        continue;
                    }
                }
                rivals.add(meters, ahead);
            }
            if (selected == null) return missing("unmatched");
            if (distanceOnly && inRange != 1) return missing("ambiguous");
            Object annotation = get(selected, "getAnnotation");
            if (annotation == null) return missing("invalid");
            return new GuidanceTurn(selected, selectedPosition, annotation, meters, directed,
                    distanceOnly ? "distance" : "matched", rivals);
        } catch (Exception | LinkageError invalid) {
            // NaviKit supplied a target. A broken route wrapper must not redirect it to nearest().
            return missing("invalid");
        }
    }

    /** Annotation-only measurement for the historical comparison. Never a published choice. */
    static GuidanceTurn fallback(Object routePosition, List<?> upcomingManoeuvres, Object selected) {
        if (routePosition == null || selected == null || upcomingManoeuvres == null) {
            return missing("unavailable");
        }
        try {
            Class<?> positionType = Class.forName("com.yandex.mapkit.navigation.RoutePosition");
            Method distanceTo = positionType.getMethod("distanceTo", positionType);
            Object current = get(selected, "getPosition");
            if (current == null) return missing("unavailable");
            double meters = number(distanceTo.invoke(routePosition, current));
            Object annotation = get(selected, "getAnnotation");
            if (!validDistance(meters) || annotation == null) return missing("invalid");
            Rivals rivals = new Rivals();
            for (Object value : upcomingManoeuvres) {
                if (value == null || value == selected) continue;
                Object position = get(value, "getPosition");
                if (position == null) continue;
                double distance = number(distanceTo.invoke(routePosition, position));
                if (distance == meters) return missing("ambiguous");
                if (validDistance(distance)) rivals.add(meters, distance);
            }
            return new GuidanceTurn(selected, current, annotation, meters, meters, "windshield", rivals);
        } catch (Exception | LinkageError unavailable) {
            return missing("unavailable");
        }
    }

    private static final class Rivals {
        double before = Double.NEGATIVE_INFINITY;
        double after = Double.POSITIVE_INFINITY;

        void add(double meters, double candidate) {
            if (candidate <= meters) before = Math.max(before, candidate);
            else after = Math.min(after, candidate);
        }
    }

    private static int rounded(double distance) {
        return validDistance(distance) ? (int) Math.round(distance) : -1;
    }

    /** Keep NaviKit's localized string, including its precision, units and non-breaking spaces. */
    static String displayDistance(double meters) {
        if (!validDistance(meters)) return "";
        try {
            Object text = Class.forName("com.yandex.navikit.FormatUtils")
                    .getMethod("metersToString", double.class).invoke(null, meters);
            return text instanceof String && !((String) text).trim().isEmpty() ? (String) text : "";
        } catch (Exception | LinkageError unavailable) {
            return "";
        }
    }

    private static Object get(Object target, String name) throws ReflectiveOperationException {
        return ReflectMethods.publicMethod(target.getClass(), name, NO_ARGS).invoke(target);
    }

    private static Object pointOf(Object source) {
        try {
            return get(source, "getPoint");
        } catch (ReflectiveOperationException | LinkageError absent) {
            return null;
        }
    }

    private static double number(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : Double.NaN;
    }

    private static boolean validDistance(double meters) {
        return meters >= 0d && meters <= Integer.MAX_VALUE;
    }

    private static boolean validPoint(Object point) throws ReflectiveOperationException {
        return Math.abs(number(get(point, "getLatitude"))) <= 90d
                && Math.abs(number(get(point, "getLongitude"))) <= 180d;
    }

    private static boolean samePoint(Object first, Object second) throws ReflectiveOperationException {
        Class<?> point = Class.forName("com.yandex.mapkit.geometry.Point");
        double meters = number(Class.forName("com.yandex.mapkit.geometry.Geo")
                .getMethod("distance", point, point).invoke(null, first, second));
        return meters >= 0d && meters <= POINT_TOLERANCE_METERS;
    }
}
