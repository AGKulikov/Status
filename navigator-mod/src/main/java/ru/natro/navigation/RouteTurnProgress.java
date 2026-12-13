/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import java.util.List;

/**
 * Reject a brief re-selection of the just retired turn at a route boundary. Only primitive
 * route keys and actions survive a sample. The selected annotation, its distance, rivals,
 * road and artwork must all come from the current update, even during a correction.
 */
final class RouteTurnProgress {
    // At 10 Hz the two observed reversions ended 1.25 s and 3.51 s after advancing.
    // Bound the *decision*, never extend the lifetime of an input or a map texture.
    private static final long CROSSING_MS = 4000L;
    // At 10 Hz this normally takes three consecutive choices. An old target that
    // disappears or reaches the crossing band never waits for confirmation.
    private static final long CONFIRM_MS = 200L;
    private static final long MAX_SAMPLE_GAP_MS = 250L;
    private static final double NEAR_METERS = 30d;
    private static final double PROGRESS_NOISE_METERS = 5d;
    private static final Class<?>[] EMPTY = new Class<?>[0];

    private long epoch, active, retired, sampledAt, advancedAt, pending, pendingAt;
    private String action, retiredAction, pendingAction, diagnostic = "";
    private int leastRemaining;
    private double lastMeters, targetOffset;
    private boolean correcting;

    RouteTurnProgress() {
        reset();
    }

    void reset() {
        sampledAt = active = retired = pending = -1;
        action = retiredAction = pendingAction = diagnostic = "";
        correcting = false;
    }

    GuidanceTurn select(long routeEpoch, long now, boolean onRoute, int remaining,
                        Object cursor, List<?> annotations, GuidanceTurn raw,
                        RouteCardDetails.Projection projection) {
        diagnostic = "";
        if (!onRoute || cursor == null || annotations == null || raw.manoeuvre == null
                || remaining < 0 || now < 0) {
            reset();
            return raw;
        }
        try {
            long key = projection.key(get(raw.manoeuvre, "getPosition"));
            String type = action(raw.manoeuvre);
            if (key < 0 || type.isEmpty() || "UNKNOWN".equals(type)) {
                reset();
                return raw;
            }
            if (routeEpoch != epoch || now < sampledAt || now - sampledAt >= PrimaryTurnSample.FRESH_MS) {
                reset();
            }
            epoch = routeEpoch;
            if (now - sampledAt > MAX_SAMPLE_GAP_MS) pending = -1;
            sampledAt = now;
            if (active == key && action.equals(type)) {
                if (pending >= 0) note("advance_cancelled", raw, key, remaining, raw.meters);
                pending = -1;
                if (correcting) note("confirmed", raw, key, remaining, raw.meters);
                correcting = false;
                lastMeters = raw.meters;
                leastRemaining = Math.min(remaining, leastRemaining);
                if (expired(remaining)) retired = -1;
                return raw;
            }

            // Do not suppress a new action at the same point or a subsequent visit to the
            // same junction on another segment. Reversal of route progress also releases it.
            if (key == retired && type.equals(retiredAction)) {
                // A definite maneuver ahead is authoritative, even if the SDK chose its
                // successor for several frames. Check both raw and annotation distance.
                boolean expired = expired(remaining);
                boolean crossing = raw.meters <= PROGRESS_NOISE_METERS
                        && GuidanceTurn.fallback(cursor, annotations, raw.manoeuvre).meters <= PROGRESS_NOISE_METERS;
                GuidanceTurn fresh = expired || !crossing ? null
                        : currentAnnotation(cursor, annotations, raw, key, projection);
                // Distance from the confirmed target to the end of the route must remain
                // consistent even when a location update shifts the cursor between samples.
                if (fresh != null && fresh.meters > raw.meters
                        && fresh.meters <= lastMeters + PROGRESS_NOISE_METERS
                        && Math.abs(remaining - fresh.meters - targetOffset)
                        <= PROGRESS_NOISE_METERS + 1d) {
                    if (!correcting) note("reselected", raw, key, remaining, fresh.meters);
                    correcting = true;
                    lastMeters = fresh.meters;
                    leastRemaining = Math.min(leastRemaining, remaining);
                    return fresh;
                }
                note(expired ? "progress_or_time" : !crossing ? "still_ahead" : "no_confirmation",
                        raw, key, remaining, raw.meters);
            }

            // An unconfirmed nearest/Windshield fallback must not establish a forward
            // transition against a later explicit selection by NaviKit.
            boolean forward = active >= 0 && key > active && lastMeters <= NEAR_METERS
                    && !"windshield".equals(raw.reason)
                    && remaining <= leastRemaining + PROGRESS_NOISE_METERS;
            if (forward) {
                GuidanceTurn previous = currentAnnotation(cursor, annotations, raw, key, projection);
                if (previous != null && previous.meters > PROGRESS_NOISE_METERS
                        && previous.meters < raw.meters && previous.meters <= NEAR_METERS) {
                    if (pending != key || !type.equals(pendingAction)) {
                        pending = key;
                        pendingAction = type;
                        pendingAt = now;
                        note("advance_pending", raw, key, remaining, previous.meters);
                    }
                    if (now - pendingAt < CONFIRM_MS) {
                        lastMeters = previous.meters;
                        leastRemaining = Math.min(leastRemaining, remaining);
                        return previous;
                    }
                }
                advancedAt = now;
                retired = active;
                retiredAction = action;
                targetOffset = remaining - raw.meters;
                note("advanced", raw, key, remaining, raw.meters);
            } else {
                if (key < active && diagnostic.isEmpty()) note("upstream", raw, key, remaining, raw.meters);
                retired = -1;
            }
            pending = -1;
            correcting = false;
            active = key;
            action = type;
            leastRemaining = remaining;
            lastMeters = raw.meters;
            return raw;
        } catch (Exception | LinkageError unavailable) {
            // Additional validation can fail independently of the already verified SDK selection.
            reset();
            return raw;
        }
    }

    private boolean expired(int remaining) {
        return sampledAt - advancedAt > CROSSING_MS
                || remaining > leastRemaining + PROGRESS_NOISE_METERS;
    }

    private GuidanceTurn currentAnnotation(Object cursor, List<?> annotations, GuidanceTurn raw,
                                           long rawKey, RouteCardDetails.Projection projection) throws Exception {
        Object candidate = null;
        for (Object event : annotations) {
            if (event == raw.manoeuvre || event == candidate) continue;
            long key = projection.key(get(event, "getPosition"));
            if (key == RouteCardDetails.Projection.FOREIGN) continue;
            // Do not skip a newly inserted intermediate maneuver, or an ambiguous annotation.
            if (key < 0 || key == rawKey
                    || (key > Math.min(active, rawKey) && key < Math.max(active, rawKey))) return null;
            if (key != active) continue;
            if (candidate != null || !action.equals(action(event))) return null;
            candidate = event;
        }
        if (candidate == null) return null;
        GuidanceTurn fresh = GuidanceTurn.fallback(cursor, annotations, candidate);
        return fresh.manoeuvre == null ? null : fresh;
    }

    private static String action(Object event) throws Exception {
        Object action = get(get(event, "getAnnotation"), "getAction");
        return action instanceof Enum<?> ? ((Enum<?>) action).name() : "";
    }

    private static Object get(Object target, String method) throws Exception {
        return ReflectMethods.publicMethod(target.getClass(), method, EMPTY).invoke(target);
    }

    private void note(String reason, GuidanceTurn raw, long key, int remaining, double selectedMeters) {
        diagnostic = "maneuver-progress decision=" + reason + ", source=" + raw.reason
                + ", epoch=" + epoch + ", previous_segment=" + (active >> 20)
                + ", raw_segment=" + (key >> 20) + ", raw_m=" + Math.round(raw.meters)
                + ", selected_m=" + Math.round(selectedMeters)
                + ", reverse_m=" + Math.max(0, remaining - leastRemaining)
                + ", crossing_ms=" + (retired < 0 ? -1 : sampledAt - advancedAt);
    }

    String diagnostic() { return diagnostic; }
}
