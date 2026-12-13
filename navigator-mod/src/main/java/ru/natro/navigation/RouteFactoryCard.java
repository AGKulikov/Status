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
    private long revision, generation;
    private StockTurnTextures.Texture texture;
    PrimaryTurnSample sample;
    String status = "inactive";

    void reset() {
        bound = structure = label = "";
        owner = null;
        texture = null;
        sample = null;
        status = "inactive";
    }

    private static boolean sameLane(NavigatorStatePublisher.LaneGuidanceFrame lane,
                                    NavigatorStatePublisher.RouteTurnFrame turn) {
        return turn != null && lane != null && lane.hasContent()
                && lane.routeSegmentIndex == turn.routeSegmentIndex
                && Math.round(lane.routeSegmentPosition * 1_000_000d)
                == Math.round(turn.routeSegmentPosition * 1_000_000d);
    }

    String update(Context context, long epoch, String identity, String action, int meters,
                  String formatted, String street, String exit, Object direction, JSONArray signs,
                  NavigatorStatePublisher.LaneGuidanceFrame lane, NavigatorStatePublisher.RouteTurnFrame turn,
                  String command, long now) {
        sample = null;
        if (context == null || meters < 0 || !identity.startsWith("maneuver:" + epoch + ":")
                || !identity.matches("maneuver:[0-9]+:[0-9]+:[0-9]+:[A-Z0-9_]+")
                || !identity.endsWith(":" + action)) {
            reset();
            return command;
        }
        if (!bound.equals(identity)) {
            reset();
            bound = identity;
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
                return command;
            }
            JSONObject aux = new JSONObject();
            JSONArray following = new JSONArray();
            boolean screenSaver = false;
            // Supplementary presenter data is optional. Only accept an already bound command for
            // this route position. Never borrow a direction, distance or lane from a nearby turn.
            if (command != null && !command.isEmpty()) {
                try {
                    JSONObject c = new JSONObject(command);
                    if (c.optBoolean("visible") && c.optLong("routeEpoch",-1) == epoch
                            && identity.equals(c.optString("maneuverIdentity"))
                            && "fixed_command".equals(c.optString("source"))
                            && c.optLong("sourceAgeMs",-1) >= 0 && c.optLong("sourceAgeMs") <= 1500) {
                        if (c.optJSONObject("auxiliary") != null) aux = c.optJSONObject("auxiliary");
                        if (c.optJSONArray("followingSigns") != null) following = c.optJSONArray("followingSigns");
                        screenSaver = c.optBoolean("screenSaver");
                    }
                } catch (Exception ignored) { /* Route data remains usable. */ }
            }
            if (!exit.isEmpty()) aux = new JSONObject().put("kind", "EXIT_NUMBER").put("text", exit);
            JSONObject main = new JSONObject().put("imageVisible", arrows.length() == 0).put("image", image)
                    .put("distance", distance).put("unit", "").put("nextRoad", road).put("lanes", arrows);
            long rev = ++revision;
            JSONObject card = new JSONObject().put("schema", 1).put("visible", true)
                    .put("routeEpoch", epoch).put("maneuverIdentity", identity)
                    .put("package", "ru.yandex.yandexnavi").put("generation", generation)
                    .put("revision", rev).put("source", "route_factory").put("sourceAgeMs", 0)
                    .put("sourceUpdatedAtElapsedMs", now).put("progressAtElapsedMs", now)
                    .put("primaryVisible", true).put("screenSaver", screenSaver)
                    .put("main", main).put("auxiliary", aux).put("signs", signs).put("followingSigns", following);
            status = laneMissing ? "route_no_lane" : "route";
            if (turn != null && meters <= 800 && action.equals(turn.action) &&
                    identity.equals("maneuver:" + epoch + ":" + turn.routeSegmentIndex + ":"
                            + Math.round(turn.routeSegmentPosition * 1_000_000d) + ":" + action)) {
                // A short exit label takes priority on a roundabout. MapKit hides nextRoad
                // whenever a direction sign is present. The fixed card retains both fields.
                String caption = exit.isEmpty() ? road : exit;
                Object sign = exit.isEmpty() ? direction : null;
                String key = new JSONArray().put(caption).put(sign == null ? "" : signs.toString())
                        .put(arrows).toString();
                if (!key.equals(structure)) {
                    owner = new Object();
                    structure = key;
                    texture = null;
                }
                try {
                    if (texture == null || !label.equals(distance)
                            || ((FactoryTurnArtwork) texture.provider).meters != meters) {
                        Object balloon = factory.balloon(action, meters, distance, caption, laneSign, sign);
                        Object artwork = new FactoryTurnArtwork(balloon, meters);
                        texture = new StockTurnTextures.Texture(null, artwork, 0.5f, 1f,
                                laneSign != null, rev, null, owner, "", generation, identity, now, rev, rev);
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
            String result = card.toString();
            if (result.length() <= 32000) return result;
            reset();
            status = "payload_limit";
        } catch (Exception | LinkageError failure) {
            reset();
            status = "factory_unavailable_" + failure.getClass().getSimpleName();
        }
        return command;
    }
}
