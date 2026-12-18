/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import java.util.List;

/**
 * 3.9.9 comparison only. The publisher never sends the result of this model.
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
    // The UI rounds distance to metres. Keep the cursor's finer resolution here.
    private static final double PROGRESS_STEP_METERS = 0.10d;
    // Independent getNextManeuver().getDistance() can update between route cursor
    // samples. Require a net half metre from the last accepted mark, not a label change.
    private static final double TURN_STEP_METERS = 0.5d;
    private static final double NEAR_METERS = 30d;
    // Two short status transitions at a turn in 3.9.7 lasted 613 and 320 ms.
    // Use a shorter absolute budget and tighter live evidence near a crossing.
    private static final long JUNCTION_GAP_MS = 750L;
    private static final double JUNCTION_SEPARATION_METERS = 6d;
    private static final double PROGRESS_NOISE_METERS = 5d;
    // 3.9.1 recorded a 28 m rewind, followed by 1.46 s of the previous U-turn.
    // A slow reversal must still take effect, even at that same intersection.
    private static final int JUMP_MIN_METERS = 20, JUMP_MAX_METERS = 35;
    private static final long JUMP_WINDOW_MS = 1600L;
    private static final double MAX_LIVE_SEPARATION_METERS = 10d;
    private static final Class<?>[] EMPTY = new Class<?>[0];

    private long epoch, active, retired, sampledAt, advancedAt, pending, pendingAt;
    private String action, retiredAction, pendingAction, diagnostic = "";
    private int leastRemaining, previousRemaining;
    private long jumpedAt, gapAt, progressAt;
    private double lastMeters, lastRemainingMeters, targetOffset, gapOffset, progressMark;
    private boolean correcting, matched, advancedOnTarget;
    private boolean strictGap;
    private double gapTurnMark;
    private long turnProgressAt;
    private boolean turnProgressUsed;

    RouteTurnProgress() {
        reset();
    }

    void reset() {
        sampledAt = active = retired = pending = jumpedAt = gapAt = progressAt = -1;
        turnProgressAt = -1;
        turnProgressUsed = false;
        action = retiredAction = pendingAction = diagnostic = "";
        correcting = matched = advancedOnTarget = strictGap = false;
    }

    GuidanceTurn compare(long routeEpoch, long now, boolean onRoute, int remaining,
                        Object cursor, List<?> annotations, GuidanceTurn raw,
                        RouteCardDetails.Projection projection) {
        return compare(routeEpoch, now, onRoute, remaining, cursor, annotations, raw, projection,
                "", Double.NaN);
    }

    GuidanceTurn compare(long routeEpoch, long now, boolean onRoute, double remainingMeters,
                        Object cursor, List<?> annotations, GuidanceTurn raw,
                        RouteCardDetails.Projection projection, String status, double separation) {
        diagnostic = "";
        if (cursor == null || annotations == null || raw.manoeuvre == null
                || !(remainingMeters >= 0d && remainingMeters <= Integer.MAX_VALUE) || now < 0) {
            reset();
            return raw;
        }
        int remaining = (int) Math.round(remainingMeters);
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
            boolean continuous = sampledAt >= 0 && now - sampledAt <= MAX_SAMPLE_GAP_MS;
            boolean wasAdvancing = advancedOnTarget;
            if (!continuous || active != key || !action.equals(type) || !matched
                    || (onRoute && remainingMeters > progressMark + PROGRESS_NOISE_METERS)) {
                progressAt = now;
                progressMark = remainingMeters;
                advancedOnTarget = false;
            } else if (remainingMeters <= progressMark - PROGRESS_STEP_METERS) {
                // Require net forward motion. Repeated samples, oscillation around a
                // rounding boundary and backwards steps cannot renew this timestamp.
                progressAt = now;
                progressMark = remainingMeters;
                advancedOnTarget = true;
            }
            if (!onRoute) {
                // Only the fixed row can use a fresh explicit match in a brief status gap.
                // Neither a retained cursor nor a nearest annotation is evidence by itself.
                String rejection = gapRejection(status, now, continuous, remainingMeters, separation,
                        raw, key, type, cursor, annotations, projection, wasAdvancing);
                if (rejection != null) {
                    boolean report = active >= 0 && "NOT_ON_ROUTE".equals(status);
                    String evidence = report ? gapEvidence(now, separation)
                            + ", previous_segment=" + (active >> 20) + ", raw_segment=" + (key >> 20)
                            + ", same_target=" + (active == key && action.equals(type))
                            + ", previous_m=" + Math.round(lastMeters) + ", raw_m=" + Math.round(raw.meters)
                            + ", next_m=" + raw.nextMeters + ", other_m=" + raw.otherMeters
                            + ", continuous=" + continuous + ", correcting=" + correcting
                            + ", pending=" + (pending >= 0) + ", previous_matched=" + matched : "";
                    reset();
                    if (report) diagnostic = "maneuver-progress decision=status_gap_rejected, reason="
                            + rejection + ", source=" + raw.reason + ", epoch=" + epoch + evidence;
                    return raw;
                }
                if (gapAt < 0) {
                    gapAt = now;
                    gapOffset = previousRemaining - lastMeters;
                    gapTurnMark = Math.min(lastMeters, raw.meters);
                    note(correcting ? "status_gap_reconfirmed" : strictGap ? "status_gap_junction"
                            : "status_gap_matched", raw, key, remaining, raw.meters);
                    diagnostic += gapEvidence(now, separation);
                }
                retired = jumpedAt = -1;
            } else {
                if (gapAt >= 0 && continuous && active == key && action.equals(type)
                        && "matched".equals(raw.reason)) {
                    note("status_gap_returned", raw, key, remaining, raw.meters);
                    diagnostic += ", gap_ms=" + (now - gapAt);
                }
                gapAt = -1;
                strictGap = false;
                turnProgressAt = -1;
                turnProgressUsed = false;
            }
            if (!continuous) pending = -1;
            int step = remaining - previousRemaining;
            previousRemaining = remaining;
            lastRemainingMeters = remainingMeters;
            boolean wasMatched = matched;
            matched = "matched".equals(raw.reason);
            sampledAt = now;
            // Distance can jump one update before the SDK changes its selection.
            int rewind = remaining - leastRemaining;
            boolean jump = retired >= 0 && continuous && wasMatched && matched
                    && now - advancedAt <= CROSSING_MS && rewind <= JUMP_MAX_METERS
                    && rewind > PROGRESS_NOISE_METERS
                    && (jumpedAt < 0 ? step >= JUMP_MIN_METERS
                        : now - jumpedAt < JUMP_WINDOW_MS && step <= PROGRESS_NOISE_METERS);
            if (jump && jumpedAt < 0) jumpedAt = now;
            if (!jump) jumpedAt = -1;
            if (active == key && action.equals(type)) {
                if (pending >= 0) note("advance_cancelled", raw, key, remaining, raw.meters);
                pending = -1;
                if (correcting && onRoute) note("confirmed", raw, key, remaining, raw.meters);
                correcting = false;
                lastMeters = raw.meters;
                leastRemaining = Math.min(remaining, leastRemaining);
                if (!jump && expired(remaining)) retired = -1;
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
                // Require a *single* implausible backwards step and proof that the old
                // target had already passed. A new offset, a longer reversal or a missing
                // successor releases immediately. Never extrapolate distance from history.
                jump = jump && raw.meters + PROGRESS_NOISE_METERS < rewind;
                GuidanceTurn fresh = !jump && (expired || !crossing) ? null
                        : currentAnnotation(cursor, annotations, raw, key, projection);
                // Distance from the confirmed target to the end of the route must remain
                // consistent even when a location update shifts the cursor between samples.
                if (fresh != null && fresh.meters > raw.meters
                        && fresh.meters <= lastMeters + (jump ? Math.max(step, 0) : 0) + PROGRESS_NOISE_METERS
                        && Math.abs(remaining - fresh.meters - targetOffset)
                        <= PROGRESS_NOISE_METERS + 1d) {
                    if (!correcting) note(jump ? "rewind_corrected" : "reselected",
                            raw, key, remaining, fresh.meters);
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
            jumpedAt = -1;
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

    private String gapRejection(String status, long now, boolean continuous, double remainingMeters,
                                double separation, GuidanceTurn raw, long key, String type,
                                Object cursor, List<?> annotations, RouteCardDetails.Projection projection,
                                boolean wasAdvancing) throws Exception {
        if (!"NOT_ON_ROUTE".equals(status) || !continuous || !matched
                || pending >= 0 || !action.equals(type) || active != key
                || !"matched".equals(raw.reason)) return "unconfirmed";
        if ((raw.nextMeters >= 0 && raw.nextMeters < raw.meters)
                || (raw.otherMeters >= 0 && raw.otherMeters < raw.meters)) return "junction";
        strictGap |= correcting || Math.min(lastMeters, raw.meters) <= NEAR_METERS;
        if (strictGap) {
            // A corrected selection (e.g. #414 -> #417) must come back from NaviKit itself
            // with both distances advancing. Otherwise require motion before the status gap.
            boolean bothAdvanced = lastRemainingMeters - remainingMeters >= PROGRESS_STEP_METERS
                    && lastMeters - raw.meters >= PROGRESS_STEP_METERS;
            if (!(correcting ? bothAdvanced : wasAdvancing)) return "junction_motion";
            if (!(separation >= 0 && separation <= JUNCTION_SEPARATION_METERS)) return "junction_position";
            if (raw.meters < TURN_STEP_METERS || raw.meters > lastMeters + PROGRESS_STEP_METERS
                    || remainingMeters > lastRemainingMeters + PROGRESS_STEP_METERS) return "junction_progress";
            if (hasCloseRival(raw)) return "junction_rival";
            if (gapAt >= 0 && now - gapAt >= JUNCTION_GAP_MS) return "junction_timeout";
            long here = projection.key(cursor);
            if (here < 0 || here >= key) return "crossing";
            // Re-measure the exact annotation. This is independent corroboration only:
            // the displayed turn and distance must still be the current explicit SDK choice.
            GuidanceTurn directed = GuidanceTurn.fallback(cursor, annotations, raw.manoeuvre);
            if (directed.manoeuvre != raw.manoeuvre || directed.meters < TURN_STEP_METERS
                    || Math.abs(directed.meters - raw.meters) > 1d
                    || hasCloseRival(directed)) return "direction";
        }
        if (!(separation >= 0 && separation <= MAX_LIVE_SEPARATION_METERS)) return "position";
        if (gapAt >= 0 && now - gapAt >= PrimaryTurnSample.FRESH_MS) return "timeout";
        int remaining = (int) Math.round(remainingMeters);
        double offset = gapAt < 0 ? previousRemaining - lastMeters : gapOffset;
        if (remaining > leastRemaining + PROGRESS_NOISE_METERS
                || Math.abs(remaining - raw.meters - offset) > PROGRESS_NOISE_METERS + 1d) return "progress";
        // At entry require recent progress as before. Once a moving target has
        // passed every entry check, give its first NOT_ON_ROUTE sample one full
        // observation interval. Time already spent ON_ROUTE must not consume it.
        // A stationary source gets no extra interval. Repeats never re-arm it.
        long observedSince = advancedOnTarget ? Math.max(progressAt, gapAt) : progressAt;
        // A separate live NaviKit measurement can corroborate travel only inside
        // an already admitted gap. GuidanceTurn matched this exact annotation by
        // directed distance AND point. Never extrapolate, refresh the route cursor,
        // or reset the absolute deadline from this evidence.
        boolean corroborated = gapAt >= 0 && advancedOnTarget
                && remainingMeters <= progressMark + PROGRESS_STEP_METERS
                && raw.meters <= gapTurnMark;
        if (corroborated && raw.meters <= gapTurnMark - TURN_STEP_METERS) {
            gapTurnMark = raw.meters;
            turnProgressAt = now;
        }
        if (now - observedSince > MAX_SAMPLE_GAP_MS) {
            if (!corroborated || turnProgressAt < 0 || now - turnProgressAt > MAX_SAMPLE_GAP_MS)
                return "stalled";
            if (!turnProgressUsed) {
                turnProgressUsed = true;
                note("status_gap_turn_progress", raw, key, remaining, raw.meters);
                diagnostic += gapEvidence(now, separation);
            }
        }
        return null;
    }

    private static boolean hasCloseRival(GuidanceTurn turn) {
        return (turn.nextMeters >= 0 && turn.nextMeters <= turn.meters + PROGRESS_NOISE_METERS)
                || (turn.otherMeters >= 0 && turn.otherMeters <= turn.meters + PROGRESS_NOISE_METERS);
    }

    private String gapEvidence(long now, double separation) {
        return ", gap_ms=" + (gapAt < 0 ? -1 : now - gapAt)
                + ", progress_age_ms=" + (now - progressAt)
                + ", turn_progress_age_ms=" + (turnProgressAt < 0 ? -1 : now - turnProgressAt)
                + ", advanced_on_target=" + advancedOnTarget
                + ", separation_dm=" + (separation >= 0 && separation <= Integer.MAX_VALUE
                        ? Math.round(separation * 10d) : -1);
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

    boolean fixedRowDuringGap() { return gapAt >= 0; }
}
