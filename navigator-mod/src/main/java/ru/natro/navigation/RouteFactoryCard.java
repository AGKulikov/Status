/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

/** One Guidance decision feeds the two map renderers and the configurable Natro card.
 * No MapKit model or Android object crosses the process boundary. */
final class RouteFactoryCard {
    private final RouteBalloonFactory factory = new RouteBalloonFactory();
    private Object owner;
    private String bound = "", structure = "", label = "";
    private long revision, generation, structureRevision;
    private StockTurnTextures.Texture texture;
    PrimaryTurnSample sample;
    boolean supplied;
    String status = "inactive";

    void reset() {
        supplied = false;
        clearLabels();
        bound = structure = label = "";
        owner = null;
        texture = null;
        sample = null;
        status = "inactive";
    }

    String expectedImage(Context context, String action) {
        if (context == null || action.isEmpty()) return "";
        try {
            return factory.image(context, action);
        } catch (Exception | LinkageError unavailable) {
            return "";
        }
    }

    private static boolean sameLane(NavigatorStatePublisher.LaneGuidanceFrame lane,
                                    NavigatorStatePublisher.RouteTurnFrame turn) {
        return turn != null && lane != null && lane.hasContent()
                && lane.routeSegmentIndex == turn.routeSegmentIndex
                && Math.round(lane.routeSegmentPosition * 1_000_000d)
                == Math.round(turn.routeSegmentPosition * 1_000_000d);
    }

    /** The auxiliary row always comes from the current route series. */
    private static boolean screenSaver(String command, String identity, long epoch) {
        if (command == null || command.isEmpty()) return false;
        try {
            JSONObject value = new JSONObject(command);
            return value.optBoolean("visible") && value.optLong("routeEpoch", -1) == epoch
                    && identity.equals(value.optString("maneuverIdentity"))
                    && "fixed_command".equals(value.optString("source"))
                    && value.optLong("sourceAgeMs", -1) >= 0 && value.optLong("sourceAgeMs") <= 1500
                    && value.optBoolean("screenSaver");
        } catch (Exception unavailable) {
            return false;
        }
    }

    private String labelEvidence = "";
    private ConfirmedLabels confirmed;

    // A label belongs to one uninterrupted, accepted route position. Neither
    // the presenter command nor any part of its progress or artwork is replayed.
    private static final class ConfirmedLabels {
        final String routeSigns, road, image, caption, source;
        final JSONArray signs;
        final long at;
        long otherRevision;

        ConfirmedLabels(JSONArray route, String road, String image, String caption,
                        JSONArray signs, String source, long at) {
            this.routeSigns = route.toString();
            this.road = road;
            this.image = image;
            this.caption = caption;
            this.signs = signs;
            this.source = source;
            this.at = at;
        }
    }

    void clearLabels() {
        confirmed = null;
    }

    private static String label(String text) {
        if (text == null || text.length() > 4096) return "";
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            if (!Character.isWhitespace(cp) && !Character.isSpaceChar(cp)
                    && Character.getType(cp) != Character.FORMAT) return text.trim();
            i += Character.charCount(cp);
        }
        return "";
    }

    private static boolean includes(JSONArray signs, String road) {
        if (road.isEmpty()) return false;
        for (int i = 0; i < signs.length(); i++) {
            JSONObject item = signs.optJSONObject(i);
            if (item != null && road.equalsIgnoreCase(label(item.optString("text")))) return true;
        }
        return false;
    }

    /** Compare the ordered current sign block. No text or icons from a following
     * maneuver, and no concatenation of parts from distinct sources. */
    private static boolean extendsSign(JSONArray route, JSONArray fixed) throws Exception {
        if (fixed == null || fixed.length() < route.length()
                || fixed.length() > 16) return false;
        int matched = 0;
        for (int i = 0; i < fixed.length(); i++) {
            JSONObject item = fixed.getJSONObject(i);
            String type = item.getString("kind");
            boolean icon = "Icon".equals(type);
            if (!icon && !"Road".equals(type) && !"Toponym".equals(type) && !"Exit".equals(type))
                return false;
            String key = icon ? "image" : "text";
            String value = label(item.getString(key));
            if (value.isEmpty() || (icon && !value.matches("[a-z0-9_]{1,160}"))) return false;
            item.getInt("bg");
            item.getInt("color");
            if (matched < route.length()) {
                JSONObject part = route.getJSONObject(matched);
                if (type.equals(part.getString("kind"))
                        && value.equalsIgnoreCase(label(part.optString(key)))) matched++;
            }
        }
        return matched == route.length();
    }

    /** Only an independently matched presenter command may extend a partial
     * route block. Keep graphics, progress, lane projection and map input intact. */
    private void selectLabels(JSONObject card, JSONObject main, JSONArray route, String street,
                              JSONObject[] candidates, long epoch, String identity, long now) throws Exception {
        String road = label(street);
        int size = route.length();
        int best = size + (road.isEmpty() || includes(route, road) ? 0 : 1);
        labelEvidence = ", primary_signs=" + size + ", road=" + !road.isEmpty()
                + ", labels=route";
        ConfirmedLabels previous = confirmed;
        clearLabels();
        if (best == 0) return;
        long bestAt = -1, bestRevision = 0;
        long fixedRevision = 0, balloonRevision = 0;
        for (JSONObject candidate : candidates) {
            if (candidate == null || !candidate.optBoolean("visible")
                    || candidate.optLong("routeEpoch", -1) != epoch
                    || !identity.equals(candidate.optString("maneuverIdentity"))) continue;
            String source = candidate.optString("source");
            boolean fixed = "fixed_command".equals(source);
            if (!fixed && !"route_balloon".equals(source)) continue;
            long at = candidate.optLong("sourceUpdatedAtElapsedMs", -1);
            if (at < 0 || at > now || now - at > 1500L
                    || candidate.optLong("sourceAgeMs", -1) != now - at) continue;
            // Both callback counters use the same increasing sequence. The
            // shorter runner-up can outlive the complete source. Seeing its
            // unchanged snapshot again is not a new command to shorten the sign.
            long revision = candidate.optLong("sourceCommandRevision", 0);
            long observed = Math.max(revision, candidate.optLong("signsRevision", 0));
            if (fixed) fixedRevision = observed;
            else balloonRevision = observed;
            if (previous != null && (source.equals(previous.source)
                    || observed <= 0 || observed != previous.otherRevision)) previous = null;
            try {
                JSONObject primary = candidate.getJSONObject("main");
                String caption = label(primary.optString("nextRoad"));
                JSONArray signs = candidate.optJSONArray("signs");
                if (signs == null) continue;
                int count = signs.length() + (caption.isEmpty() || includes(signs, caption) ? 0 : 1);
                // Some versions expose the badge as nextRoad, or repeat it both
                // there and in signs. The native group still has to contain it.
                boolean newer = at > bestAt || at == bestAt && revision > bestRevision;
                if (count < best || count == best && (bestAt < 0 || !newer)
                        || (!road.isEmpty() && !road.equalsIgnoreCase(caption) && !includes(signs, road))
                        || !extendsSign(route, signs)) continue;
                String image = primary.optString("image");
                // Combined balloons can have only lanes and no maneuver image.
                // A supplied arrow must agree with the route's own resource.
                if (image.isEmpty() ? fixed || primary.optJSONArray("lanes") == null
                        || primary.optJSONArray("lanes").length() == 0
                        : !image.equals(main.optString("image"))) continue;
                confirmed = new ConfirmedLabels(route, road, main.optString("image"),
                        caption, signs, source, at);
                best = count;
                bestAt = at;
                bestRevision = revision;
            } catch (Exception invalid) {
                // Malformed optional components must never invalidate the route card.
            }
        }
        // update() resets this object on every epoch/identity change. Require
        // the exact same partial input as well, including item order and style.
        if (confirmed != null) {
            confirmed.otherRevision = "fixed_command".equals(confirmed.source) ? balloonRevision : fixedRevision;
        } else if (previous != null && now >= previous.at && road.equals(previous.road)
                && previous.image.equals(main.optString("image"))
                && previous.routeSigns.equals(route.toString())) {
            confirmed = previous;
        }
        if (confirmed != null) {
            card.put("signs", confirmed.signs);
            main.put("nextRoad", confirmed.caption);
            labelEvidence = ", primary_signs=" + confirmed.signs.length()
                    + ", road=" + !confirmed.caption.isEmpty()
                    + ", labels=" + (confirmed == previous ? "retained_" : "")
                    + confirmed.source + ", route_signs=" + size;
        }
    }

    private static final class Row {
        JSONObject auxiliary = new JSONObject();
        JSONArray following = new JSONArray();
        String exit = "";
        String reason;
        long next = -1;

        Row(String reason) { this.reason = reason; }
    }

    private Row row(Context context, String identity, RouteCardDetails details) {
        if (details == null || !details.identity.equals(identity)) return new Row("inactive");
        Row row = new Row(details.reason);
        row.next = details.nextKey;
        if (row.next >= 0 && context != null && details.directionSign != null) {
            try { row.following = RouteBalloonFactory.signs(context, details.directionSign); }
            catch (Exception | LinkageError missing) { /* Optional, independent of lane artwork. */ }
        }
        try {
            boolean exit = details.exit > 0;
            if (exit || details.turn > 0) {
                String ordinal = String.valueOf(exit ? details.exit : details.turn);
                String text = context == null ? ordinal
                        : CommandResources.number(context.getResources(), exit, ordinal);
                if (text.equals(ordinal)) text += exit ? "-й съезд" : "-й поворот";
                if (exit) row.exit = text;
                row.auxiliary.put("kind", exit ? "EXIT_NUMBER" : "TURN_NUMBER").put("text", text);
                row.reason = "numbered";
            } else if (row.next >= 0 && context != null) {
                String prefix = CommandResources.then(context.getResources());
                if (details.laneSign != null) {
                    try {
                        JSONArray lanes = factory.lanes(context, details.laneSign);
                        if (lanes.length() > 0) {
                            row.auxiliary.put("kind", "NEXT_UPCOMING_LANES")
                                    .put("prefix", prefix).put("lanes", lanes);
                            return row;
                        }
                    } catch (Exception | LinkageError missing) { /* Try the same turn's arrow. */ }
                }
                String image = factory.image(context, details.nextAction);
                if (image.isEmpty()) {
                    row.reason = "no_glyph";
                    return row;
                }
                String distance = GuidanceTurn.displayDistance(details.interval);
                if (distance.isEmpty()) distance = Math.round(details.interval) + " м";
                row.auxiliary.put("kind", "NEXT_UPCOMING_MANEUVER").put("prefix", prefix)
                        .put("image", image).put("text", distance);
            }
        } catch (Exception | LinkageError missing) {
            row.auxiliary = new JSONObject();
            row.reason = "unavailable";
        }
        return row;
    }

    private String detailKey = "", observedDetail = "";
    private long detailAt = -1;
    private int transitions;

    private void note(String identity, Row row, String source) {
        detailKey = "maneuver-aux source=" + source + ", reason=" + row.reason
                + ", kind=" + row.auxiliary.optString("kind", "none")
                + ", following=" + row.following.length()
                + ", current=" + Integer.toHexString(identity.hashCode())
                + ", next=" + (row.next < 0 ? "-" : Integer.toHexString((identity + "/" + row.next).hashCode()))
                + ("factory".equals(source) ? labelEvidence : "");
    }

    /** Count short-lived transitions even when the row returns before the next log window.
     * Command age is evidence only. It never participates in row selection. */
    String detailDiagnostic(long now, String direct) {
        if (!detailKey.equals(observedDetail)) {
            observedDetail = detailKey;
            if (transitions < Integer.MAX_VALUE) transitions++;
        }
        if (transitions == 0 || (detailAt >= 0 && now >= detailAt && now - detailAt < 500)) return "";
        long age = -1;
        try {
            if (direct != null && !direct.isEmpty()) age = new JSONObject(direct).optLong("sourceAgeMs", -1);
        } catch (Exception ignored) { /* Optional metadata. */ }
        detailAt = now;
        String result = detailKey + ", command_age_ms=" + age + ", transitions=" + transitions;
        transitions = 0;
        return result;
    }

    // A valid via point or unavailable factory may use the direct command for the first row.
    // Always replace both pieces of supplemental content, including on the error path.
    private String fallback(String command, long epoch, String identity, Row row) {
        note(identity, new Row("hidden"), "none");
        try {
            JSONObject value = new JSONObject(command);
            if (!value.optBoolean("visible")) return command;
            if (identity.isEmpty() || value.optLong("routeEpoch", -1) != epoch
                    || !identity.equals(value.optString("maneuverIdentity"))) return hidden(epoch);
            return finish(value, identity, row, "direct");
        } catch (Exception | LinkageError unavailable) {
            return hidden(epoch);
        }
    }

    private static String hidden(long epoch) {
        return "{\"schema\":1,\"visible\":false,\"routeEpoch\":" + epoch
                + ",\"hiddenReason\":\"SOURCE_UNAVAILABLE\"}";
    }

    private String finish(JSONObject card, String identity, Row row, String source) throws Exception {
        String result = card.put("auxiliary", row.auxiliary).put("followingSigns", row.following).toString();
        if (result.length() > 32000) {
            row = new Row("payload_limit");
            result = card.put("auxiliary", row.auxiliary).put("followingSigns", row.following).toString();
        }
        note(identity, row, source);
        supplied = true;
        return result;
    }

    String update(Context context, long epoch, String identity, String action, int meters,
                  String formatted, String street, RouteCardDetails details, Object direction, JSONArray signs,
                  NavigatorStatePublisher.LaneGuidanceFrame lane, NavigatorStatePublisher.RouteTurnFrame turn,
                  String command, long now, JSONObject... matchedLabels) {
        sample = null;
        supplied = false;
        if (meters < 0 || !identity.startsWith("maneuver:" + epoch + ":")
                || !identity.matches("maneuver:[0-9]+:[0-9]+:[0-9]+:[A-Z0-9_]+")
                || !identity.endsWith(":" + action)) {
            reset();
            return fallback(command, epoch, "", new Row("inactive"));
        }
        Row row = row(context, identity, details);
        String exit = row.exit;
        if (context == null) {
            reset();
            status = "command_only";
            return fallback(command, epoch, identity, row);
        }
        if (!bound.equals(identity)) {
            reset();
            bound = identity;
            // The route owns the sign. Adding lanes or changing its caption creates new
            // artwork, not a new maneuver. A reset always breaks continuity, even on a revisit.
            owner = new Object();
            generation++;
        }
        try {
            String distance = formatted == null || formatted.trim().isEmpty() || formatted.length() > 64
                    ? meters + " м" : formatted.trim();
            String road = street.length() <= 4096 ? street : "";
            String image = factory.image(context, action);
            JSONArray arrows = new JSONArray();
            Object laneSign = sameLane(lane, turn) ? lane.laneSign : null;
            boolean laneMissing = false;
            if (laneSign != null) {
                try { arrows = factory.lanes(context, laneSign); }
                catch (Exception | LinkageError unavailable) { laneMissing = true; }
                if (arrows.length() == 0) laneSign = null;
            }
            if (image.isEmpty() && arrows.length() == 0) {
                reset();
                status = "command_only";
                return fallback(command, epoch, identity, row);
            }
            boolean screenSaver = screenSaver(command, identity, epoch);
            JSONObject main = new JSONObject().put("imageVisible", arrows.length() == 0).put("image", image)
                    .put("distance", distance).put("unit", "").put("nextRoad", road).put("lanes", arrows);
            long rev = ++revision;
            JSONObject card = new JSONObject().put("schema", 1).put("visible", true)
                    .put("routeEpoch", epoch).put("maneuverIdentity", identity)
                    .put("package", "ru.yandex.yandexnavi").put("generation", generation)
                    .put("revision", rev).put("source", "route_factory").put("sourceAgeMs", 0)
                    .put("sourceUpdatedAtElapsedMs", now).put("progressAtElapsedMs", now)
                    .put("primaryVisible", true).put("screenSaver", screenSaver)
                    .put("main", main).put("signs", signs);
            selectLabels(card, main, signs, road, matchedLabels, epoch, identity, now);
            status = laneMissing ? "route_no_lane" : "route";
            if (turn != null && meters <= 800 && action.equals(turn.action) &&
                    identity.equals("maneuver:" + epoch + ":" + turn.routeSegmentIndex + ":"
                            + Math.round(turn.routeSegmentPosition * 1_000_000d) + ":" + action)) {
                // A short exit label takes priority on a roundabout. MapKit hides nextRoad
                // whenever a direction sign is present. The fixed card retains both fields.
                String caption = exit.isEmpty() ? road : exit;
                Object sign = exit.isEmpty() ? direction : null;
                String key = new JSONArray().put(caption).put(sign == null ? "" : signs.toString())
                        .put(laneSign != null).put(arrows).toString();
                if (!key.equals(structure)) {
                    structureRevision++;
                    structure = key;
                    texture = null;
                }
                try {
                    if (texture == null || !label.equals(distance)
                            || ((FactoryTurnArtwork) texture.provider).meters != meters) {
                        Object balloon = factory.balloon(action, meters, distance, caption, laneSign, sign);
                        Object artwork = new FactoryTurnArtwork(balloon, meters);
                        texture = new StockTurnTextures.Texture(null, artwork, 0.5f, 1f,
                                laneSign != null, rev, null, owner, "", structureRevision, identity, now, rev, rev);
                        label = distance;
                    }
                    sample = new PrimaryTurnSample(turn, texture, now, epoch);
                    status = laneSign == null ? "map" : "map_lanes";
                } catch (Exception | LinkageError failed) {
                    texture = null;
                    status = "map_unavailable_" + failed.getClass().getSimpleName();
                }
            } else {
                texture = null;
            }
            String result = finish(card, identity, row, "factory");
            if (result.length() <= 32000) return result;
            reset();
            status = "payload_limit";
        } catch (Exception | LinkageError failure) {
            reset();
            status = "factory_unavailable_" + failure.getClass().getSimpleName();
        }
        return fallback(command, epoch, identity, row);
    }
}
