/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import org.json.JSONObject;

import java.util.regex.Pattern;

/**
 * Authorizes only the current NaviKit choice. Never substitutes another annotation,
 * keeps an SDK object or generates distance from a previous frame.
 */
final class GuidanceDecision {
    private static final long SAMPLE_MS = 250L;
    private static final double STEP_M = 0.5d;
    private static final Pattern SEGMENT = Pattern.compile("maneuver:[0-9]+:[0-9]+:[0-9]+:[A-Z0-9_]+");
    private long epoch = -1, lastAt = -1, gapAt = -1, progressAt = -1;
    private long commandFloor, commandAt = -1, commandOwner;
    private String onRouteTarget = "", previous = "", confirmed = "", reason = "";
    private double remainingMark, turnMark, directedMark, closestMeters;
    private double closestDirected, closestRemaining;
    private boolean recovering, finished, fixedOnly;

    void reset() {
        epoch = lastAt = gapAt = progressAt = commandAt = -1;
        commandFloor = commandOwner = 0;
        onRouteTarget = previous = confirmed = reason = "";
        recovering = finished = fixedOnly = false;
    }

    /** A delayed callback can still expose the previous route wrapper. */
    void routeFinished(long routeEpoch) {
        reset();
        epoch = routeEpoch;
        finished = true;
        reason = "ROUTE_FINISHED";
    }

    /** Keep only the identity to check against. No pre-loss measurement, command
     * or progress can authorize a row after the native route-loss callback. */
    void routeLost() {
        recovering = true;
        fixedOnly = false;
        previous = confirmed = "";
        gapAt = progressAt = commandAt = -1;
        commandOwner = 0;
    }

    // An unavailable target cannot undo the timestamp, route or command
    // fences: older callbacks can still arrive while a replacement is pending.
    private void discardTarget() {
        routeLost();
        onRouteTarget = "";
    }

    long progressAgeMs(long now) {
        return progressAt < 0 || now < progressAt ? -1 : now - progressAt;
    }

    boolean fixedOnly() { return fixedOnly; }
    String reason() { return reason; }

    // The command is optional, and is evidence only for this exact measurement.
    // UI visibility, animation and layout callbacks are deliberately not inputs.
    boolean accept(long routeEpoch, long now, boolean onRoute, String status,
                   GuidanceTurn turn, String identity, double remaining, double separation,
                   String fixed, String expectedImage) {
        fixedOnly = false;
        if (routeEpoch < epoch || now < 0 || now < lastAt) {
            reason = "out_of_order";
            return false;
        }
        if (routeEpoch != epoch) {
            reset();
            epoch = routeEpoch;
        }
        if ("ROUTE_FINISHED".equals(status)) routeFinished(routeEpoch);
        if (finished) return false;
        boolean lost = "ROUTE_LOST".equals(status);
        if (lost && !recovering) routeLost();
        boolean continuous = lastAt >= 0 && now >= lastAt && now - lastAt <= SAMPLE_MS;
        lastAt = now;
        boolean selected = turn.manoeuvre != null && !identity.isEmpty()
                && ("matched".equals(turn.reason) || "distance".equals(turn.reason));
        String sourceReason = turn.manoeuvre != null && identity.isEmpty() ? "read_error" : turn.reason;
        boolean precise = selected && "matched".equals(turn.reason)
                && remaining >= 0d && remaining <= Integer.MAX_VALUE;
        boolean same = precise && continuous && previous.equals(identity);
        boolean forward = same && turn.meters <= closestMeters - STEP_M
                && remaining <= remainingMark - 0.1d;
        // Some SDK distances are whole metres even while both native route
        // measurements move. Require a NEW low in both, still in that rounded
        // metre. A rewind and return to the same reading is not new evidence.
        boolean roundedStep = same && !recovering && turn.meters > 30d
                && turn.meters == turnMark && turn.meters == Math.rint(turn.meters)
                && Math.round(turn.directedMeters) == turn.meters
                && Math.round(directedMark) == turn.meters
                && turn.directedMeters <= closestDirected - STEP_M
                && remaining <= closestRemaining - STEP_M
                && Math.abs((remaining - remainingMark)
                        - (turn.directedMeters - directedMark)) <= 0.1d;
        if (onRoute) {
            onRouteTarget = precise ? identity : "";
            recovering = false;
            gapAt = commandAt = -1;
            confirmed = "";
            commandOwner = 0;
            if (!same || remaining > remainingMark + 5d || turn.meters > turnMark + 5d) {
                progressAt = -1;
                closestMeters = turn.meters;
                mark(identity, precise, remaining, turn);
            } else if (forward || roundedStep) {
                progressAt = now;
                closestMeters = turn.meters;
                mark(identity, true, remaining, turn);
            }
            reason = sourceReason;
            return selected;
        }
        if ((!lost && !"NOT_ON_ROUTE".equals(status)) || onRouteTarget.isEmpty()) {
            discardTarget();
            reason = status;
            return false;
        }
        if (selected && !identity.equals(onRouteTarget)) {
            discardTarget();
            reason = "target_changed";
            return false;
        }
        boolean entering = gapAt < 0;
        if (entering) gapAt = now;
        boolean near = turn.meters <= 30d;
        double limit = near ? 6d : 10d;
        double before = turn.meters + (near ? 5d : 0d);
        String rejection = null;
        if (!selected || !"matched".equals(turn.reason)) rejection = sourceReason;
        else if (!precise) rejection = "remaining_unavailable";
        else if (!identity.startsWith("maneuver:" + epoch + ":") || !SEGMENT.matcher(identity).matches())
            rejection = "segment_unavailable";
        else if (recovering && near) rejection = "lost_junction";
        else if (!(separation >= 0d && separation <= limit)) rejection = "position";
        else if (turn.meters < STEP_M || turn.directedMeters < STEP_M) rejection = "crossing";
        else if (near && Math.abs(turn.directedMeters - turn.meters) > 1d) rejection = "direction";
        else if ((turn.nextMeters >= 0 && turn.nextMeters <= before)
                || (turn.otherMeters >= 0 && turn.otherMeters <= before)) rejection = "rival";
        if (rejection != null) {
            // Fence a command first seen on an invalid sample. It cannot acquire
            // another identity on the next poll, even within the age budget.
            corroborated(fixed, "", turn, "", now);
            previous = confirmed = "";
            progressAt = commandAt = -1;
            reason = rejection;
            return false;
        }

        // Preserve the 3.9.6 independent progress check if distanceToFinish briefly
        // stalls. A decreasing native distance must still match the exact annotation.
        // A repeated poll, jitter or the recovery half of a rewind cannot renew it.
        boolean coherent = same && remaining <= remainingMark + 0.1d
                && turn.meters <= turnMark + 0.1d
                && (!recovering || turn.directedMeters <= directedMark + 0.1d)
                && Math.abs((remaining - remainingMark) - (turn.meters - turnMark)) <= (near ? 1d : 6d);
        boolean distanceAdvanced = !recovering && !near && same && turn.meters <= closestMeters - STEP_M
                && remaining <= remainingMark && turn.directedMeters >= STEP_M;
        // After a real loss require independent progress in *new* native
        // measurements. A retained position or a presenter poll is insufficient.
        boolean advanced = recovering
                ? forward && remaining <= remainingMark - STEP_M
                        && turn.directedMeters <= directedMark - STEP_M
                : forward || distanceAdvanced || roundedStep;
        if (!coherent) {
            if (!same) closestMeters = turn.meters;
            else closestMeters = Math.min(closestMeters, turn.meters);
            progressAt = commandAt = -1;
            confirmed = "";
            mark(identity, true, remaining, turn);
        } else if (advanced) {
            progressAt = now;
            closestMeters = turn.meters;
            mark(identity, true, remaining, turn);
        }
        if (lost) {
            progressAt = -1;
            reason = status;
            return false;
        }
        // Even a recent pre-transition observation expires at its original deadline.
        // Re-reading unchanged measurements never refreshes either timestamp.
        boolean moving = progressAt >= 0 && now - progressAt <= SAMPLE_MS;
        boolean command = !recovering && corroborated(fixed, expectedImage, turn, identity, now);
        if (moving || command) {
            fixedOnly = true;
            reason = recovering ? "reconfirmed_after_loss"
                    : command ? "new_command" : entering ? "continuing" : "progress";
            return true;
        }
        reason = coherent ? "stalled" : "unconfirmed";
        return false;
    }

    private void mark(String identity, boolean valid, double remaining, GuidanceTurn turn) {
        boolean sameTarget = valid && previous.equals(identity);
        closestDirected = sameTarget ? Math.min(closestDirected, turn.directedMeters) : turn.directedMeters;
        closestRemaining = sameTarget ? Math.min(closestRemaining, remaining) : remaining;
        previous = valid ? identity : "";
        remainingMark = remaining;
        turnMark = turn.meters;
        directedMark = turn.directedMeters;
    }

    private boolean corroborated(String fixed, String expectedImage, GuidanceTurn turn,
                                 String identity, long now) {
        try {
            if (fixed != null && !fixed.isEmpty()) {
                JSONObject card = new JSONObject(fixed);
                long revision = card.optLong("sourceCommandRevision", -1);
                long at = card.optLong("sourceUpdatedAtElapsedMs", -1);
                long owner = card.optLong("generation", -1);
                JSONObject main = card.optJSONObject("main");
                boolean newer = revision > commandFloor;
                if (newer) commandFloor = revision;
                int meters = (int) Math.round(turn.meters);
                if (owner > 0 && at > gapAt && at <= now && now - at <= SAMPLE_MS
                        && revision == commandFloor && card.optLong("routeEpoch", -1) == epoch
                        && identity.equals(card.optString("maneuverIdentity", identity))
                        && card.optInt("schema") == 1 && card.optBoolean("visible")
                        && "fixed_command".equals(card.optString("source"))
                        && "ru.yandex.yandexnavi".equals(card.optString("package"))
                        && !expectedImage.isEmpty() && main != null
                        && expectedImage.equals(main.optString("image"))
                        && matches(main, meters, turn.nextMeters)
                        && matches(main, meters, turn.otherMeters)) {
                    if (newer) {
                        commandAt = at;
                        commandOwner = owner;
                        confirmed = identity;
                    }
                    if (commandAt == at && commandOwner == owner && confirmed.equals(identity)) return true;
                }
            }
        } catch (Exception | LinkageError unavailable) {
            // Malformed presenter data cannot disable the independent Guidance path.
        }
        confirmed = "";
        commandAt = -1;
        return false;
    }

    private static boolean matches(JSONObject main, int meters, int rival) {
        return TurnCommandDistance.matches(main.optString("distance"), main.optString("unit"), meters, rival);
    }
}
