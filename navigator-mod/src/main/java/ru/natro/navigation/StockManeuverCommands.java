/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.app.Activity;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Passive adapter for the pinned original ContextManeuverView. No presenter subscription. */
public final class StockManeuverCommands {
    private static final String OWNER = "ru.yandex.yandexnavi.ui.guidance.maneuver.ContextManeuverView";
    private static final String UI = "ru.yandex.yandexnavi.ui.guidance.context.";
    private static final WeakHashMap<View, State> STATES = new WeakHashMap<>();
    private static long generation, revision, epoch;
    static final long COMMAND_FRESH_MS = 1500;
    private static Runnable changed;
    private StockManeuverCommands() {}

    private static final class State {
        final long generation = ++StockManeuverCommands.generation;
        final WeakReference<Object> presenter;
        long revision;
        long maneuverUpdatedAtMs = -1, maneuverRevision;
        boolean valid = true, maneuverReceived;
        boolean unboundManeuver;
        String maneuverIdentity = "";
        JSONObject maneuver = new JSONObject(), auxiliary = new JSONObject();
        JSONArray lanes = new JSONArray(), signs = new JSONArray(), followingSigns = new JSONArray();
        State(Object presenter) { this.presenter = new WeakReference<>(presenter); }
    }

    static void listen(Runnable listener) { changed = listener; }
    static void reset(long routeEpoch) { epoch = routeEpoch; STATES.clear(); }
    static void changed() {
        try { if (changed != null) changed.run(); } catch (Throwable ignored) {}
    }

    private static State state(Object owner) throws Exception {
        if (Looper.myLooper() != Looper.getMainLooper() || !(owner instanceof View)
                || !OWNER.equals(owner.getClass().getName())) return null;
        Object presenter = call(owner, "getPresenter");
        if (presenter == null) { STATES.remove(owner); return null; }
        View view = (View) owner;
        State value = STATES.get(view);
        if (value == null || value.presenter.get() != presenter) {
            value = new State(presenter);
            STATES.put(view, value);
        }
        value.revision = ++revision;
        return value;
    }

    /** Hook exceptions must never escape into Navigator's original command handler. */
    private interface Read { void run(State value) throws Exception; }
    private static void observe(Object owner, Read read) {
        try {
            State value = state(owner);
            if (value != null) {
                try { read.run(value); } catch (Throwable unavailable) { value.valid = false; }
            }
        } catch (Throwable ignored) {
            STATES.remove(owner);
        } finally {
            changed();
        }
    }

    public static void onChanged(Object owner) { observe(owner, value -> {}); }
    public static void onLanes(Object owner, Object items) {
        observe(owner, value -> value.lanes = lanes(items));
    }
    public static void onSigns(Object owner, Object items) {
        observe(owner, value -> value.signs = signs((View) owner, items));
    }
    public static void onFollowingSigns(Object owner, Object items) {
        observe(owner, value -> value.followingSigns = signs((View) owner, items));
    }
    public static void onManeuver(Object owner, Object description, String distance,
                                  String unit, Object auxiliary) {
        observe(owner, value -> {
            JSONObject maneuver = new JSONObject().put("distance", bounded(distance))
                    .put("unit", bounded(unit));
            Object regular = call(description, "getRegularManeuver");
            Object via = call(description, "getViaPointManeuver");
            if (regular != null) {
                maneuver.put("image", resource(call(regular, "getImageId")))
                        .put("nextRoad", bounded(call(regular, "getNextRoadName")));
            } else if (via != null) {
                // Exact resource used by the reviewed original via-point handler.
                maneuver.put("image", "context_ra_via")
                        .put("via", bounded(call(via, "getViaPointNumber")));
            } else throw new IllegalArgumentException("Unknown maneuver description");
            JSONObject next = auxiliary(auxiliary);
            value.maneuver = maneuver;
            value.auxiliary = next;
            value.maneuverReceived = true;
            value.unboundManeuver = true;
            value.maneuverUpdatedAtMs = SystemClock.elapsedRealtime();
            value.maneuverRevision = value.revision;
        });
    }

    /** Native commands belong to one original view. Texture and live-card snapshots are separate. */
    static final class MapCard {
        private String distance = "", unit = "", road = "", image = "";
        private JSONArray laneItems = new JSONArray(), signItems = new JSONArray();
        private boolean screenSaver;
        private long revision, distanceRevision, distanceUpdatedAtMs = -1;

        synchronized boolean observe(String name, Object[] args, Object view) {
            if (!name.equals("setDistance") && !name.equals("setNextRoadName")
                    && !name.equals("setManeuverImage") && !name.equals("setItems")
                    && !name.equals("setDirectionSignItems") && !name.equals("setScreenSaverModeEnabled")) return false;
            revision = ++StockManeuverCommands.revision;
            try {
                switch (name) {
                    case "setDistance":
                        distance = unit = "";
                        distanceUpdatedAtMs = -1;
                        distance = bounded(args[0]);
                        unit = bounded(args[1]);
                        if (!distance.isEmpty()) {
                            distanceUpdatedAtMs = SystemClock.elapsedRealtime();
                            distanceRevision = revision;
                        }
                        break;
                    case "setNextRoadName":
                        road = null;
                        road = bounded(args[0]);
                        break;
                    case "setManeuverImage":
                        image = "";
                        image = resource(args[0]);
                        break;
                    case "setItems":
                        laneItems = null;
                        laneItems = lanes(args[0]);
                        break;
                    case "setDirectionSignItems":
                        signItems = null;
                        signItems = args[0] == null || ((List<?>) args[0]).isEmpty()
                                ? new JSONArray() : signs((View) call(container(view), "getView"), args[0]);
                        break;
                    case "setScreenSaverModeEnabled":
                        screenSaver = Boolean.TRUE.equals(args[0]);
                        break;
                }
            } catch (Exception invalid) {
                // Keep malformed layers unavailable until a subsequent valid command replaces them.
            }
            return true;
        }

        synchronized long revision() { return revision; }
        synchronized long distanceUpdatedAtMs() { return distanceUpdatedAtMs; }
        synchronized long distanceRevision() { return distanceRevision; }

        private static Object container(Object view) throws Exception {
            try { return call(view, "getContainer"); }
            catch (NoSuchMethodException standalone) { return view; }
        }

        synchronized String freeze(Object view, boolean combined) {
            try {
                if (distance.isEmpty() || road == null || signItems == null || laneItems == null
                        || (combined ? laneItems.length() == 0 : image.isEmpty())) return "";
                JSONArray measured = combined ? geometry(
                        (ViewGroup) call(container(view), "getLaneItemsView"), laneItems, true) : new JSONArray();
                JSONObject main = new JSONObject().put("distance", distance).put("unit", unit)
                        .put("nextRoad", road).put("imageVisible", !combined)
                        .put("image", image).put("lanes", measured);
                String json = new JSONObject().put("main", main).put("signs", signItems)
                        .put("screenSaver", screenSaver).toString();
                return json.length() < 30000 ? json : "";
            } catch (Exception invalid) { return ""; }
        }
    }

    static String mapCard(String payload, long revision, long epoch, String identity) {
        try {
            JSONObject card = new JSONObject(payload);
            return card.put("schema", 1).put("routeEpoch", epoch).put("generation", revision)
                    .put("revision", revision).put("visible", true).put("primaryVisible", false)
                    .put("package", "ru.yandex.yandexnavi").put("versionCode", 739564630)
                    .put("maneuverIdentity", identity).put("source", "route_balloon")
                    .put("auxiliary", new JSONObject()).toString();
        } catch (Exception invalid) { return ""; }
    }

    static String mapCard(String payload, long revision, long epoch, String identity,
                          long updatedAtMs, long nowMs, long commandRevision) {
        try {
            return timing(new JSONObject(mapCard(payload, revision, epoch, identity)),
                    updatedAtMs, nowMs, commandRevision).toString();
        } catch (Exception invalid) { return ""; }
    }

    static boolean sameManeuverImage(String first, String second) {
        try {
            return new JSONObject(first).getJSONObject("main").getString("image")
                    .equals(new JSONObject(second).getJSONObject("main").getString("image"));
        } catch (Exception invalid) { return false; }
    }

    /** Both candidates have already passed their own owner/identity checks. A late screenshot
     * or older hidden command must not roll back the more recent complete native command. */
    static String freshest(String fixed, String map) {
        if (map == null || map.isEmpty()) return fixed;
        try {
            JSONObject primary = new JSONObject(fixed), route = new JSONObject(map);
            if (!primary.optBoolean("visible", false)) return map;
            long routeAt = route.optLong("sourceUpdatedAtElapsedMs", -1);
            long primaryAt = primary.optLong("sourceUpdatedAtElapsedMs", -1);
            if (routeAt != primaryAt) return routeAt > primaryAt ? map : fixed;
            return route.optLong("sourceCommandRevision", -1) >= primary.optLong("sourceCommandRevision", -1) ? map : fixed;
        } catch (Exception invalid) { return fixed; }
    }

    private static JSONObject timing(JSONObject card, long updatedAtMs, long nowMs, long commandRevision) throws Exception {
        return card.put("sourceUpdatedAtElapsedMs", updatedAtMs)
                .put("sourceCommandRevision", commandRevision)
                .put("sourceAgeMs", Math.max(0, nowMs - updatedAtMs));
    }

    /** One route-epoch snapshot; unavailable command data is explicit, never legacy fallback. */
    static String snapshot(Activity activity, long routeEpoch, boolean active) {
        return snapshot(activity, routeEpoch, active, null);
    }

    /** Content stays usable when the primary map moves its card onto the route. Each destination
     * decides visibility after its own texture is ready. A new maneuver needs a new native command;
     * merely receiving another route snapshot cannot rebind old arrows to the next turn. */
    static String snapshotForDestinations(Activity activity, long routeEpoch, boolean active,
                                          String maneuverIdentity) {
        return snapshot(activity, routeEpoch, active, maneuverIdentity == null ? "" : maneuverIdentity);
    }

    private static String snapshot(Activity activity, long routeEpoch, boolean active,
                                   String maneuverIdentity) {
        try {
            if (!active) return hidden(routeEpoch, "ROUTE_INACTIVE");
            if (routeEpoch != epoch) return hidden(routeEpoch, "ROUTE_EPOCH");
            if (activity == null || activity.isFinishing() || activity.isDestroyed())
                return hidden(routeEpoch, "ACTIVITY_UNAVAILABLE");
            View root = activity.getWindow().getDecorView();
            View owner = null;
            State selected = null;
            for (Map.Entry<View, State> entry : STATES.entrySet()) {
                View view = entry.getKey();
                State value = entry.getValue();
                if (view != null && belongs(view, root)
                        && Boolean.TRUE.equals(call(view, "getCanBeVisible"))
                        && value.presenter.get() == call(view, "getPresenter")
                        && (selected == null || value.revision > selected.revision)) {
                    owner = view; selected = value;
                }
            }
            if (selected == null) return hidden(routeEpoch, "OWNER_ABSENT");
            if (!selected.valid) return hidden(routeEpoch, "COMMAND_INVALID");
            if (!selected.maneuverReceived) return hidden(routeEpoch, "COMMAND_PENDING");
            boolean primaryVisible = Boolean.TRUE.equals(field(owner, "isViewContentVisible"))
                    && owner.getVisibility() == View.VISIBLE && owner.getAlpha() > .01f;
            boolean destination = maneuverIdentity != null;
            if (destination) {
                if (maneuverIdentity.isEmpty()) return hidden(routeEpoch, "MANEUVER_PENDING");
                long age = SystemClock.elapsedRealtime() - selected.maneuverUpdatedAtMs;
                if (!primaryVisible && (selected.maneuverUpdatedAtMs < 0 || age < 0 || age > COMMAND_FRESH_MS))
                    return hidden(routeEpoch, "COMMAND_STALE");
                if (selected.unboundManeuver) {
                    selected.maneuverIdentity = maneuverIdentity;
                    selected.unboundManeuver = false;
                }
                if (!maneuverIdentity.equals(selected.maneuverIdentity)) return hidden(routeEpoch, "MANEUVER_CHANGED");
            } else if (!primaryVisible) return hidden(routeEpoch, "PRIMARY_HIDDEN");
            JSONObject result = timing(new JSONObject(), selected.maneuverUpdatedAtMs,
                    SystemClock.elapsedRealtime(), selected.maneuverRevision)
                    .put("schema", 1).put("routeEpoch", epoch).put("source", "fixed_command")
                    .put("generation", selected.generation).put("revision", selected.revision)
                    .put("visible", true).put("package", "ru.yandex.yandexnavi")
                    .put("versionCode", 739564630)
                    .put("mode", bounded(field(owner, "viewMode")))
                    .put("scale", field(owner, "viewScale"))
                    .put("screenSaver", field(owner, "screenSaverMode"))
                    .put("style", bounded(call(owner, "getStyle")))
                    .put("maxLines", call(owner, "getMaxLines"))
                    .put("nextStreetCanBeLarge", call(owner, "getNextStreetCanBeLarge"))
                    .put("directionSignRedesigned", call(owner, "isDirectionSignRedisigned"));
            if (destination) result.put("primaryVisible", primaryVisible)
                    .put("maneuverIdentity", maneuverIdentity);
            JSONObject main = new JSONObject(selected.maneuver.toString());
            main.put("imageVisible", visible(owner, "image_maneuverballoon_maneuver", destination))
                    .put("lanes", geometry(owner, "lane_signs_container", selected.lanes, destination));
            if (!destination || primaryVisible) main
                    .put("via", text(owner, "text_via_point_number"))
                    .put("distance", text(owner, "text_maneuverballoon_distance"))
                    .put("unit", text(owner, "text_maneuverballoon_metrics"))
                    .put("nextRoad", text(owner, "text_nextstreet"));
            result.put("main", main)
                    .put("signs", visible(owner, "roadsign_container", destination) ? selected.signs : new JSONArray())
                    .put("followingSigns", visible(owner, "next_upcoming_roadsign_container", destination)
                            ? selected.followingSigns : new JSONArray());
            JSONObject aux = new JSONObject(selected.auxiliary.toString());
            String kind = aux.optString("kind");
            boolean upcoming = kind.startsWith("NEXT_UPCOMING");
            if (!visible(owner, upcoming ? "next_upcoming_group" : "under_balloon", destination)) {
                aux = new JSONObject();
            } else if ("NEXT_UPCOMING_LANES".equals(kind)) {
                aux.put("lanes", geometry(owner, "next_upcoming_lane_signs_container", aux.getJSONArray("lanes"), destination));
            } else if ("EXIT_NUMBER".equals(kind) || "TURN_NUMBER".equals(kind)) {
                aux.put("text", text(owner, "exit_number_text", destination));
            }
            if (upcoming && aux.length() > 0) aux.put("prefix", text(owner, "next_upcoming_then_text", destination));
            result.put("auxiliary", aux);
            String json = result.toString();
            return json.length() <= 32768 ? json : hidden(routeEpoch, "PAYLOAD_LIMIT");
        } catch (Throwable unavailable) { return hidden(routeEpoch, "SOURCE_UNAVAILABLE"); }
    }

    private static String hidden(long routeEpoch, String reason) {
        // Only fixed literals from the branches above; never route IDs, text or exception detail.
        return "{\"schema\":1,\"visible\":false,\"hiddenReason\":\"" + reason
                + "\",\"routeEpoch\":" + routeEpoch + "}";
    }
    private static JSONObject auxiliary(Object source) throws Exception {
        JSONObject result = new JSONObject();
        if (source == null) return result;
        String[] getters = {"getNextUpcomingManeuver", "getNextUpcomingLaneSigns",
                "getNextManeuver", "getExitNumberInfo", "getTurnNumberInfo"};
        String[] kinds = {"NEXT_UPCOMING_MANEUVER", "NEXT_UPCOMING_LANES",
                "NEXT_MANEUVER", "EXIT_NUMBER", "TURN_NUMBER"};
        for (int i = 0; i < getters.length; i++) {
            Object value = call(source, getters[i]);
            if (value == null) continue;
            result.put("kind", kinds[i]);
            if (i == 0 || i == 2) result.put("image", resource(call(value, "getImageId")));
            if (i == 0) result.put("text", bounded(call(value, "getDistanceWithUnits")));
            if (i == 1) result.put("lanes", lanes(call(value, "getLaneItems")));
            if (i == 2) result.put("text", (bounded(call(value, "getDistance")) + " "
                    + bounded(call(value, "getUnit"))).trim());
            // Number wording is read from the original localized TextView after the setter.
            return result;
        }
        return result;
    }
    private static JSONArray lanes(Object raw) throws Exception {
        JSONArray result = new JSONArray();
        if (raw == null) return result;
        List<?> items = (List<?>) raw;
        if (items.size() > 16) throw new IllegalArgumentException("Too many lanes");
        for (Object item : items) {
            JSONArray secondary = new JSONArray();
            List<?> images = (List<?>) call(item, "getSecondaryLanesImages");
            if (images.size() > 16) throw new IllegalArgumentException("Too many lane layers");
            for (Object image : images) secondary.put(resource(image));
            result.put(new JSONObject().put("secondary", secondary)
                    .put("highlighted", resource(call(item, "getHighlightedLaneImage")))
                    .put("kind", resource(call(item, "getLaneKindImage")))
                    .put("crop", resource(call(item, "getLaneKindCropImage")))
                    .put("leftOffset", call(item, "getHasLeftOffset"))
                    .put("rightOffset", call(item, "getHasRightOffset"))
                    .put("overlap", bounded(call(item, "getOverlap"))));
        }
        return result;
    }
    private static JSONArray geometry(View owner, String name, JSONArray raw, boolean destination) throws Exception {
        if (!visible(owner, name, destination) || raw.length() == 0) return new JSONArray();
        return geometry((ViewGroup) child(owner, name), raw, false);
    }

    private static JSONArray geometry(ViewGroup group, JSONArray raw, boolean laidOut) throws Exception {
        JSONArray result = new JSONArray();
        if (group.getChildCount() != raw.length()) throw new IllegalStateException("Lane layout mismatch");
        for (int i = 0; i < raw.length(); i++) {
            View child = group.getChildAt(i);
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) child.getLayoutParams();
            int width = laidOut ? child.getWidth() : params.width;
            int height = laidOut ? child.getHeight() : params.height;
            if (width <= 0 || height <= 0) throw new IllegalStateException("Unresolved lane size");
            result.put(new JSONObject(raw.getJSONObject(i).toString()).put("width", width)
                    .put("height", height).put("left", params.leftMargin).put("right", params.rightMargin));
        }
        return result;
    }
    private static JSONArray signs(View owner, Object raw) throws Exception {
        JSONArray result = new JSONArray();
        if (raw == null) return result;
        List<?> items = (List<?>) raw;
        if (items.size() > 16) throw new IllegalArgumentException("Too many signs");
        for (Object item : items) {
            String[] kinds = {"Icon", "Road", "Toponym", "Exit"};
            for (String kind : kinds) {
                Object value = call(item, "get" + kind);
                if (value == null) continue;
                Object style = call(value, "getStyle");
                JSONObject sign = new JSONObject().put("kind", kind)
                        .put("bg", call(style, "getBgColor")).put("color", call(style, "getTextColor"));
                if ("Icon".equals(kind)) {
                    Object icon = call(value, "getImage");
                    Method method = Class.forName(UI + "DirectionSignViewKt").getDeclaredMethod(
                            "access$toIconId", icon.getClass());
                    int id = ((Number) method.invoke(null, icon)).intValue();
                    sign.put("image", owner.getResources().getResourceEntryName(id));
                } else sign.put("text", bounded(call(value, "Toponym".equals(kind) ? "getText" : "getName")));
                result.put(sign);
                break;
            }
        }
        return result;
    }
    private static boolean belongs(View view, View root) {
        for (int i = 0; i < 64 && view != null; i++) {
            if (view == root) return true;
            ViewParent parent = view.getParent();
            view = parent instanceof View ? (View) parent : null;
        }
        return false;
    }
    private static View child(View owner, String name) {
        int id = owner.getResources().getIdentifier(name, "id", owner.getContext().getPackageName());
        return id == 0 ? null : owner.findViewById(id);
    }
    private static boolean visible(View owner, String name) {
        return visible(owner, name, false);
    }
    private static boolean visible(View owner, String name, boolean ignoreOwnerVisibility) {
        View value = child(owner, name);
        for (int i = 0; i < 64 && value != null; i++) {
            if (value == owner && ignoreOwnerVisibility) return true;
            if (value.getVisibility() != View.VISIBLE || value.getAlpha() <= .01f) return false;
            if (value == owner) return true;
            ViewParent parent = value.getParent();
            value = parent instanceof View ? (View) parent : null;
        }
        return false;
    }
    private static String text(View owner, String name) throws Exception {
        return text(owner, name, false);
    }
    private static String text(View owner, String name, boolean ignoreOwnerVisibility) throws Exception {
        View value = child(owner, name);
        return visible(owner, name, ignoreOwnerVisibility) && value instanceof TextView ? bounded(((TextView) value).getText()) : "";
    }
    private static String resource(Object value) throws Exception {
        String name = value == null ? "" : bounded(call(value, "getInternalId"));
        if (!name.isEmpty() && !name.matches("[a-z0-9_]{1,160}")) throw new IllegalArgumentException("Invalid resource name");
        return name;
    }
    private static String bounded(Object value) {
        String text = value == null ? "" : String.valueOf(value).trim();
        if (text.length() > 4096) throw new IllegalArgumentException("Oversized command text");
        return text;
    }
    private static Object call(Object owner, String name) throws Exception {
        return owner == null ? null : owner.getClass().getMethod(name).invoke(owner);
    }
    private static Object field(Object owner, String name) throws Exception {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }
}
