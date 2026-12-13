/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import java.util.List;

/** A row belongs to the current annotation or to its unique, explicitly linked successor.
 * Never infer a pair from a presenter command, a street name, or two rounded distances. */
final class RouteCardDetails {
    interface Projection {
        long FOREIGN = -2L;

        /** Monotone key, FOREIGN for a different route, or -1 for an unresolved position. */
        long key(Object position);
    }

    interface Distance {
        double between(Object from, Object to) throws Exception;
    }

    static final RouteCardDetails EMPTY = new RouteCardDetails("", "inactive");
    final String identity;
    String reason;
    int exit, turn;
    long nextKey = -1;
    String nextAction = "";
    double interval;
    Object laneSign, directionSign;

    private RouteCardDetails(String identity, String reason) {
        this.identity = identity;
        this.reason = reason;
    }

    private RouteCardDetails withoutPair(String why) {
        reason = why;
        return this;
    }

    static RouteCardDetails read(String identity, Object current, List<?> annotations,
                                 Object windshield, Projection projection, Distance distance) {
        if (identity.isEmpty() || current == null) return EMPTY;
        RouteCardDetails result = new RouteCardDetails(identity, "not_series");
        try {
            Object annotation = get(current, "getAnnotation");
            String currentAction = action(annotation);
            if (currentAction.isEmpty() || !identity.endsWith(":" + currentAction)) {
                return result.withoutPair("current_mismatch");
            }
            Object metadata = get(annotation, "getActionMetadata");
            int exit = number(metadata, "getLeaveRoundaboutMetadata", "getExitNumber");
            if (exit == 0) exit = number(metadata, "getExitMetadata", "getSequentialNumber");
            int turn = number(metadata, "getTurnMetadata", "getTurnNumber");
            boolean series = Boolean.TRUE.equals(get(annotation, "getInSeriesWithNext"));
            boolean circle = "ENTER_ROUNDABOUT".equals(currentAction);
            result.exit = exit;
            result.turn = turn;
            if (!series && (!circle || exit > 0)) return result;

            // Projection, unlike a point on the map, distinguishes two visits to an intersection.
            // Resolve the immediate successor before looking at its action. Do not silently skip
            // an unsupported turn in favour of a later annotation that has usable artwork.
            Object from = get(current, "getPosition");
            long here = projection.key(from);
            if (here < 0) return result.withoutPair("unbound_current");
            long nearest = Long.MAX_VALUE;
            double firstUnresolved = Double.POSITIVE_INFINITY;
            Object selected = null, to = null;
            boolean ambiguous = false;
            for (Object event : annotations) {
                if (event == null || event == current || event == selected) continue;
                Object position = get(event, "getPosition");
                if (position == null) return result.withoutPair("invalid_position");
                long key = projection.key(position);
                if (key == Projection.FOREIGN) continue;
                if (key < 0) {
                    // A temporarily unprojectable second turn must never promote the third.
                    double ahead = distance.between(from, position);
                    if (Double.isNaN(ahead) || Double.isInfinite(ahead)) {
                        return result.withoutPair("unresolved_position");
                    }
                    if (ahead > 0) firstUnresolved = Math.min(firstUnresolved, ahead);
                    continue;
                }
                if (key <= here || key > nearest) continue;
                if (key == nearest) {
                    ambiguous = true;
                    continue;
                }
                nearest = key;
                selected = event;
                to = position;
                ambiguous = false;
            }
            if (ambiguous) return result.withoutPair("ambiguous_next");
            if (selected == null) return result.withoutPair("missing_next");
            Object next = get(selected, "getAnnotation");
            String nextAction = action(next);
            if (nextAction.isEmpty() || "UNKNOWN".equals(nextAction)) {
                return result.withoutPair("invalid_next");
            }
            // Keep the distance between maneuvers independent of progress toward the first.
            double interval = distance.between(from, to);
            if (!(interval >= 1 && interval <= Integer.MAX_VALUE)) {
                return result.withoutPair("invalid_interval");
            }
            if (interval >= firstUnresolved) return result.withoutPair("unresolved_next");
            if (circle && exit == 0 && "LEAVE_ROUNDABOUT".equals(nextAction)) {
                result.exit = number(get(next, "getActionMetadata"),
                        "getLeaveRoundaboutMetadata", "getExitNumber");
            }
            if (!series) return result;
            result.laneSign = exact(windshield, "getLaneSigns", "getLaneSign", nearest, projection);
            result.directionSign = exact(windshield, "getDirectionSigns", "getDirectionSign", nearest, projection);
            result.reason = "series";
            result.nextKey = nearest;
            result.nextAction = nextAction;
            result.interval = interval;
            return result;
        } catch (Exception | LinkageError unavailable) {
            return result.withoutPair("unavailable");
        }
    }

    private static Object exact(Object windshield, String events, String value, long key,
                                Projection projection) {
        Object source = get(windshield, events);
        if (!(source instanceof List<?>)) return null;
        Object selected = null;
        for (Object event : (List<?>) source) {
            if (event == null || projection.key(get(event, "getPosition")) != key) continue;
            if (selected != null && selected != event) return null;
            selected = event;
        }
        return get(selected, value);
    }

    private static int number(Object metadata, String union, String getter) {
        Object value = get(get(metadata, union), getter);
        return value instanceof Number ? Math.max(0, ((Number) value).intValue()) : 0;
    }

    private static String action(Object annotation) {
        Object value = get(annotation, "getAction");
        return value instanceof Enum<?> ? ((Enum<?>) value).name() : "";
    }

    private static final Class<?>[] EMPTY_ARGS = new Class<?>[0];
    private static Object get(Object target, String method) {
        if (target == null) return null;
        try {
            return ReflectMethods.publicMethod(target.getClass(), method, EMPTY_ARGS).invoke(target);
        } catch (Exception | LinkageError missing) {
            return null;
        }
    }
}
