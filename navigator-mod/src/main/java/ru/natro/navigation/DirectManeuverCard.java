/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.regex.Pattern;

/** Only the route owns the current maneuver and its progress. A native command supplies
 * the complete presentation for that exact maneuver, never the identity of the next one. */
final class DirectManeuverCard {
    private static final Pattern POSITION = Pattern.compile("maneuver:[0-9]+:[0-9]+:[0-9]+:[A-Z0-9_]+");
    private long epoch = -1, fixedFloor, mapFloor, fixedConsumed, mapConsumed, revision;
    private String identity = "", bound = "";
    private String reason = "INACTIVE", lastDiagnostic = "";
    private long diagnosticAt = -1;

    void clear() {
        epoch = -1;
        fixedFloor = mapFloor = fixedConsumed = mapConsumed = 0;
        identity = bound = "";
        reason = "INACTIVE";
    }

    String update(long epoch, String identity, int meters, int nextMeters, String displayDistance,
                  String fixed, String map, long nowMs) {
        return update(epoch, identity, meters, nextMeters, -1, displayDistance, fixed, map, nowMs);
    }

    String update(long routeEpoch, String turn, int meters, int nextMeters, int otherMeters,
                  String displayDistance, String fixed, String map, long nowMs) {
        if (routeEpoch != epoch) {
            clear();
            epoch = routeEpoch;
        }
        if (turn == null || !turn.startsWith("maneuver:" + epoch + ":")
                || !POSITION.matcher(turn).matches() || meters < 0) {
            // A return to the very same maneuver after a gap still needs a
            // fresh presenter command. Retain consumed revisions across it.
            identity = bound = "";
            return hidden("MANEUVER_PENDING");
        }
        if (!turn.equals(identity)) {
            // A second RIGHT on the same road may have the exact same rounded distance.
            // One callback cannot be consumed by two different route positions.
            fixedFloor = fixedConsumed;
            mapFloor = mapConsumed;
            identity = turn;
            bound = "";
        }
        try {
            JSONObject upper = parse(fixed), balloon = parse(map);
            JSONObject previous = parse(bound);
            if (previous != null && "fixed_command".equals(previous.optString("source"))
                    && upper != null && (!upper.optBoolean("visible")
                    || upper.optLong("generation") != previous.optLong("generation"))) {
                previous = null;
                bound = "";
            }
            JSONObject a = match(upper, fixedFloor, meters, nextMeters, otherMeters, nowMs);
            JSONObject b = match(balloon, mapFloor, meters, nextMeters, otherMeters, nowMs);
            // The presenter can lead Guidance by a callback. Leave an unused future
            // command eligible, but fence BOTH matched commands, including the runner-up.
            fixedConsumed = Math.max(fixedConsumed, commandId(a));
            mapConsumed = Math.max(mapConsumed, commandId(b));
            JSONObject candidate = newer(a, b);
            if (candidate != null && newer(previous, candidate) == candidate) {
                // Commit the entire native command together. Never patch a road or arrow
                // from the neighboring turn onto an already bound set of lanes.
                bound = candidate.toString();
                previous = candidate;
                reason = "fixed_command".equals(candidate.optString("source")) ? "FIXED" : "BALLOON";
            } else if (previous != null) {
                reason = "ROUTE_PROGRESS";
            } else {
                return hidden(upper != null && !upper.optBoolean("visible")
                        ? upper.optString("hiddenReason", "COMMAND_PENDING") : "COMMAND_PENDING");
            }
            String label = displayDistance == null ? "" : displayDistance.trim();
            if (label.isEmpty() || label.length() > 64) label = meters + " м";
            previous.getJSONObject("main").put("distance", label).put("unit", "");
            String json = previous.put("maneuverIdentity", identity).put("revision", ++revision)
                    .put("sourceAgeMs", nowMs - previous.getLong("sourceUpdatedAtElapsedMs"))
                    .put("progressAtElapsedMs", nowMs).toString();
            if (json.length() <= 32768) return json;
            bound = "";
            return hidden("PAYLOAD_LIMIT");
        } catch (Exception malformed) {
            bound = "";
            return hidden("COMMAND_INVALID");
        }
    }

    private static JSONObject parse(String s) {
        if (s == null || s.isEmpty() || s.length() > 32768) return null;
        try { return new JSONObject(s); } catch (Exception invalid) { return null; }
    }

    private static long commandId(JSONObject card) {
        return card == null ? 0 : card.optLong("sourceCommandRevision", 0);
    }

    private JSONObject match(JSONObject card, long floor, int meters, int next, int other, long now) {
        if (card == null || !card.optBoolean("visible") || commandId(card) <= floor
                || card.optLong("routeEpoch", -1) != epoch || card.optInt("schema") != 1
                || !"ru.yandex.yandexnavi".equals(card.optString("package"))
                || !identity.equals(card.optString("maneuverIdentity", identity))) return null;
        long updated = card.optLong("sourceUpdatedAtElapsedMs", -1);
        if (updated < 0 || updated > now || now - updated > StockManeuverCommands.COMMAND_FRESH_MS)
            return null;
        JSONObject main = card.optJSONObject("main");
        if (main == null) return null;
        JSONArray lanes = main.optJSONArray("lanes");
        if ((!main.optBoolean("imageVisible") || main.optString("image").isEmpty())
                && (lanes == null || lanes.length() == 0)) return null;
        String distance = main.optString("distance"), unit = main.optString("unit");
        if (!TurnCommandDistance.matches(distance, unit, meters, next)
                || other >= 0 && !TurnCommandDistance.matches(distance, unit, meters, other)) return null;
        return card;
    }

    private static JSONObject newer(JSONObject a, JSONObject b) {
        if (a == null) return b;
        if (b == null) return a;
        long at = a.optLong("sourceUpdatedAtElapsedMs"), bt = b.optLong("sourceUpdatedAtElapsedMs");
        if (bt != at) return bt > at ? b : a;
        return commandId(b) >= commandId(a) ? b : a;
    }

    private String hidden(String why) {
        reason = why;
        return "{\"schema\":1,\"visible\":false,\"hiddenReason\":\"" + why
                + "\",\"routeEpoch\":" + epoch + "}";
    }

    String diagnostic(String selection, boolean mapReady, long now) {
        String key = selection + "/" + reason + "/" + mapReady;
        if (diagnosticAt >= 0 && now >= diagnosticAt && now - diagnosticAt <
                (key.equals(lastDiagnostic) ? 15000L : 1000L)) return "";
        lastDiagnostic = key;
        diagnosticAt = now;
        return "maneuver-direct selection=" + selection + ", source=" + reason
                + ", mapReady=" + mapReady + ", epoch=" + epoch;
    }
}
