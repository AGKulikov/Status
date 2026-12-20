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
    private static long fullAttempts, fullSuccesses, lastAttemptAtMs = -1, lastSuccessAtMs = -1;
    private static long resetSerial, attemptsAtReset, successesAtReset, resetAtMs = -1;
    private static long clearedCommandAgeMs = -1;
    private static int clearedOwners, clearedComplete;
    private static long selectedGeneration, selectedAttempt, selectedCommandAtMs = -1;
    private static int eligibleOwners, pendingOwners, completeOwners;
    private static int selectedInvalidFields;
    private static boolean pendingCompetitor;
    private static String selectionReason = "UNOBSERVED";
    private static String selectedPrimaryVisible = "UNKNOWN";
    private static String lastDiagnosticKey = "";
    private static long lastDiagnosticAtMs = -1;
    static final long COMMAND_FRESH_MS = 1500;
    private static Runnable changed;
    private static final int INVALID_MANEUVER = 1, INVALID_LANES = 2,
            INVALID_SIGNS = 4, INVALID_FOLLOWING_SIGNS = 8;
    private StockManeuverCommands() {}

    private static final class State {
        final long generation = ++StockManeuverCommands.generation;
        final WeakReference<Object> presenter;
        long revision, signsRevision;
        long maneuverUpdatedAtMs = -1, maneuverRevision, maneuverAttemptRevision;
        int invalidFields;
        boolean maneuverReceived;
        boolean unboundManeuver;
        String maneuverIdentity = "";
        JSONObject maneuver = new JSONObject(), auxiliary = new JSONObject();
        JSONArray lanes = new JSONArray(), signs = new JSONArray(), followingSigns = new JSONArray();
        State(Object presenter) { this.presenter = new WeakReference<>(presenter); }
    }

    static void listen(Runnable listener) { changed = listener; }
    static void reset(long routeEpoch) {
        resetAtMs = SystemClock.elapsedRealtime();
        resetSerial++;
        clearedOwners = STATES.size();
        clearedComplete = 0;
        long newestCommandAtMs = -1;
        for (State value : STATES.values()) {
            if (value.maneuverReceived) {
                clearedComplete++;
                newestCommandAtMs = Math.max(newestCommandAtMs, value.maneuverUpdatedAtMs);
            }
        }
        clearedCommandAgeMs = age(resetAtMs, newestCommandAtMs);
        attemptsAtReset = fullAttempts;
        successesAtReset = fullSuccesses;
        epoch = routeEpoch;
        STATES.clear();
    }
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
    private static void observe(Object owner, int field, Read read) {
        try {
            State value = state(owner);
            if (value != null) {
                try {
                    read.run(value);
                    // Every content parser replaces its field atomically. A good maneuver does
                    // not prove that previously malformed lanes or signs have recovered.
                    value.invalidFields &= ~field;
                } catch (Throwable unavailable) { value.invalidFields |= field; }
            }
        } catch (Throwable ignored) {
            STATES.remove(owner);
        } finally {
            changed();
        }
    }

    public static void onChanged(Object owner) { observe(owner, 0, value -> {}); }
    public static void onLanes(Object owner, Object items) {
        observe(owner, INVALID_LANES, value -> value.lanes = lanes(items));
    }
    public static void onSigns(Object owner, Object items) {
        observe(owner, INVALID_SIGNS, value -> {
            value.signs = signs((View) owner, items);
            value.signsRevision = value.revision;
        });
    }
    public static void onFollowingSigns(Object owner, Object items) {
        observe(owner, INVALID_FOLLOWING_SIGNS, value -> value.followingSigns = signs((View) owner, items));
    }
    public static void onManeuver(Object owner, Object description, String distance,
                                  String unit, Object auxiliary) {
        observe(owner, INVALID_MANEUVER, value -> {
            // Failed complete commands must also supersede older owners. A layout/sign update
            // cannot become the authoritative maneuver simply by having a later revision.
            value.maneuverAttemptRevision = value.revision;
            fullAttempts++;
            lastAttemptAtMs = SystemClock.elapsedRealtime();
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
            fullSuccesses++;
            lastSuccessAtMs = value.maneuverUpdatedAtMs;
        });
    }

    /** Native commands belong to one original view. Texture and live-card snapshots are separate. */
    static final class MapCard {
        private String distance = "", unit = "", road = "", image = "";
        private JSONArray laneItems = new JSONArray(), signItems = new JSONArray();
        private boolean screenSaver;
        private Object resources;
        private long revision, distanceRevision, signsRevision, roadRevision, distanceUpdatedAtMs = -1, distanceCallbacks;
        private long associationRevision;
        // Road text may change during rendering; all other structural mutations,
        // including ABA and failed native setters, keep an independent hard fence.
        private long nonRoadAssociationRevision;
        private String structure = "";
        private long contentRevision;
        private int structuralFields;
        private int nativeFailureMask;
        private int lastPayloadFailureMask;

        private static int commandField(String name) {
            switch (name) {
                case "setManeuverImage": return 1;
                case "setNextRoadName": return 2;
                case "setItems": return 4;
                case "setDirectionSignItems": return 8;
                case "setDistance": return 16;
                case "setScreenSaverModeEnabled": return 32;
                default: return 0;
            }
        }

        /** The original native setter may mutate its view before throwing. Cached
         * commands cannot describe that unknown result, even after createTexture(). */
        synchronized boolean invalidateNativeCommand(String name) {
            int field = commandField(name);
            if (field == 0) return false;
            nativeFailureMask |= field;
            revision = ++StockManeuverCommands.revision;
            contentRevision = associationRevision = nonRoadAssociationRevision = revision;
            structuralFields |= field & 15;
            if (field == 16) distanceUpdatedAtMs = -1;
            return true;
        }

        synchronized boolean observe(String name, Object[] args, Object view) {
            int field = commandField(name);
            if (field == 0) return false;
            revision = ++StockManeuverCommands.revision;
            String previousDistance = distance, previousUnit = unit, previousStructure = structure;
            boolean previousScreenSaver = screenSaver;
            boolean decoded = false;
            try {
                switch (name) {
                    case "setDistance":
                        distanceCallbacks++;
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
                        roadRevision = revision;
                        break;
                    case "setManeuverImage":
                        image = "";
                        image = resource(args[0]);
                        break;
                    case "setItems":
                        laneItems = null;
                        laneItems = lanes(args[0]);
                        try { resources = ((View) call(container(view), "getView")).getResources(); }
                        catch (Exception unavailable) { resources = null; }
                        break;
                    case "setDirectionSignItems":
                        signItems = null;
                        signItems = args[0] == null || ((List<?>) args[0]).isEmpty()
                                ? new JSONArray() : signs((View) call(container(view), "getView"), args[0]);
                        signsRevision = revision;
                        break;
                    case "setScreenSaverModeEnabled":
                        screenSaver = Boolean.TRUE.equals(args[0]);
                        break;
                }
                decoded = true;
            } catch (Exception invalid) {
                // Keep malformed layers unavailable until a subsequent valid command replaces them.
            }
            if (decoded) nativeFailureMask &= ~field;
            else nativeFailureMask |= field;
            if (!name.equals("setDistance") && !name.equals("setScreenSaverModeEnabled")) {
                // Redundant native setters can arrive with every distance update. Only
                // changed structural content revokes the source association; treating
                // each identical callback as a new turn can prevent any GPU proof.
                String next = structuralKey();
                if (!structure.equals(next)) {
                    structure = next;
                    associationRevision = revision;
                    if (!name.equals("setNextRoadName")) nonRoadAssociationRevision = revision;
                    structuralFields |= name.equals("setManeuverImage") ? 1 : name.equals("setNextRoadName") ? 2
                            : name.equals("setItems") ? 4 : 8;
                }
            }
            // Distance ticks do not serialize the whole card. Actual content changes
            // revoke frozen-group evidence even if a later setter restores the value.
            if (!previousDistance.equals(distance) || !previousUnit.equals(unit)
                    || !previousStructure.equals(structure) || previousScreenSaver != screenSaver)
                contentRevision = revision;
            return true;
        }

        private String structuralKey() {
            try {
                return new JSONObject().put("image", image).put("road", road == null ? JSONObject.NULL : road)
                        .put("lanes", laneItems == null ? JSONObject.NULL : laneItems)
                        .put("signs", signItems == null ? JSONObject.NULL : signItems).toString();
            } catch (Exception invalid) { return "invalid:" + revision; }
        }

        synchronized long revision() { return revision; }
        synchronized long distanceCallbacks() { return distanceCallbacks; }
        synchronized long distanceUpdatedAtMs() { return distanceUpdatedAtMs; }
        synchronized long distanceRevision() { return distanceRevision; }
        synchronized long associationRevision(boolean combined) { return associationRevision; }
        synchronized long nonRoadAssociationRevision() { return nonRoadAssociationRevision; }
        synchronized long signsRevision() {
            // A separate road setter can still carry the preceding turn's caption.
            return road == null || road.isEmpty() ? signsRevision : Math.min(signsRevision, roadRevision);
        }
        synchronized long contentRevision() { return contentRevision; }
        synchronized String associationKey() { return structure; }
        synchronized int takeStructuralFields() { int value = structuralFields; structuralFields = 0; return value; }

        static final class Frozen {
            final String payload;
            final long associationRevision, nonRoadAssociationRevision;
            final String associationKey;
            final long commandUpdatedAtMs, commandRevision, contentRevision;
            final int payloadFailureMask;
            Frozen(String payload, long associationRevision, long nonRoadAssociationRevision, String associationKey,
                   long commandUpdatedAtMs, long commandRevision, long contentRevision, int payloadFailureMask) {
                this.payloadFailureMask = payloadFailureMask;
                this.payload = payload;
                this.associationRevision = associationRevision;
                this.nonRoadAssociationRevision = nonRoadAssociationRevision;
                this.associationKey = associationKey;
                this.commandUpdatedAtMs = commandUpdatedAtMs;
                this.commandRevision = commandRevision;
                this.contentRevision = contentRevision;
            }
        }

        synchronized Frozen snapshot(Object view, boolean combined) {
            return new Frozen(freeze(view, combined), associationRevision(combined), nonRoadAssociationRevision, structure,
                    distanceUpdatedAtMs, distanceRevision, contentRevision, lastPayloadFailureMask);
        }

        private static Object container(Object view) throws Exception {
            try { return call(view, "getContainer"); }
            catch (NoSuchMethodException standalone) { return view; }
        }

        // Required fields can be inspected without accessing views or serializing their payload.
        // 1 distance, 2 road, 4 signs, 8 lanes, 16 arrow, 32 empty combined lanes.
        // Successful setters clear their corresponding native failure bits (shifted by 8).
        synchronized int requiredFieldMask(boolean combined) {
            return (distance.isEmpty() ? 1 : 0) | (road == null ? 2 : 0)
                    | (signItems == null ? 4 : 0) | (laneItems == null ? 8 : 0)
                    | (combined ? laneItems != null && laneItems.length() == 0 ? 32 : 0 : image.isEmpty() ? 16 : 0)
                    | (nativeFailureMask << 8);
        }

        /** The command is complete before layout and without createTexture(). */
        synchronized String directPayload(boolean combined) {
            if (requiredFieldMask(combined) != 0) return "";
            try {
                JSONObject main = new JSONObject().put("distance", distance).put("unit", unit)
                        .put("nextRoad", road).put("imageVisible", !combined).put("image", image)
                        .put("lanes", combined ? CommandResources.lanes(resources, laneItems, false) : new JSONArray());
                String payload = new JSONObject().put("main", main).put("signs", signItems)
                        .put("screenSaver", screenSaver).toString();
                return payload.length() < 30000 ? payload : "";
            } catch (Exception invalid) { return ""; }
        }

        synchronized String freeze(Object view, boolean combined) {
            try {
                lastPayloadFailureMask = requiredFieldMask(combined);
                if (lastPayloadFailureMask != 0) return "";
                JSONArray measured = combined ? geometry(
                        (ViewGroup) call(container(view), "getLaneItemsView"), laneItems, true) : new JSONArray();
                JSONObject main = new JSONObject().put("distance", distance).put("unit", unit)
                        .put("nextRoad", road).put("imageVisible", !combined)
                        .put("image", image).put("lanes", measured);
                String json = new JSONObject().put("main", main).put("signs", signItems)
                        .put("screenSaver", screenSaver).toString();
                if (json.length() >= 30000) { lastPayloadFailureMask = 128; return ""; }
                return json;
            } catch (Exception invalid) { lastPayloadFailureMask |= 64; return ""; }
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
        return mapCard(payload, revision, epoch, identity, updatedAtMs, nowMs, commandRevision, 0);
    }

    static String mapCard(String payload, long revision, long epoch, String identity,
                          long updatedAtMs, long nowMs, long commandRevision, long signsRevision) {
        try {
            return timing(new JSONObject(mapCard(payload, revision, epoch, identity)),
                    updatedAtMs, nowMs, commandRevision).put("signsRevision", signsRevision).toString();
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

    /** Read original command arguments only. Presenter ownership is a lifecycle fence.
     * No Activity, attachment, orientation, measured children, rendered text or alpha required. */
    static String directSnapshot(long routeEpoch) {
        if (routeEpoch != epoch) return hidden(routeEpoch, "ROUTE_EPOCH");
        try {
            State selected = null;
            View owner = null;
            for (Map.Entry<View, State> e : STATES.entrySet()) {
                State candidate = e.getValue();
                if (e.getKey() == null) continue;
                if (selected == null || candidate.maneuverAttemptRevision > selected.maneuverAttemptRevision
                        || candidate.maneuverAttemptRevision == selected.maneuverAttemptRevision
                        && candidate.revision > selected.revision) {
                    selected = candidate;
                    owner = e.getKey();
                }
            }
            if (selected == null || owner == null) return hidden(routeEpoch, "OWNER_ABSENT");
            if (selected.presenter.get() == null || selected.presenter.get() != call(owner, "getPresenter"))
                return hidden(routeEpoch, "OWNER_ABSENT");
            if (selected.invalidFields != 0) return hidden(routeEpoch, "COMMAND_INVALID");
            if (!selected.maneuverReceived) return hidden(routeEpoch, "COMMAND_PENDING");
            Object resources = owner.getResources();
            JSONObject main = new JSONObject(selected.maneuver.toString());
            boolean withLanes = selected.lanes.length() > 0
                    && "LANES_AND_MANEUVER".equals(bounded(field(owner, "viewMode")));
            main.put("imageVisible", !withLanes).put("lanes",
                    withLanes ? CommandResources.lanes(resources, selected.lanes, false) : new JSONArray());
            JSONObject aux = new JSONObject(selected.auxiliary.toString());
            String kind = aux.optString("kind");
            if ("NEXT_UPCOMING_LANES".equals(kind))
                aux.put("lanes", CommandResources.lanes(resources, aux.getJSONArray("lanes"), true));
            if (kind.startsWith("NEXT_UPCOMING")) aux.put("prefix", CommandResources.then(resources));
            if (aux.has("number")) aux.put("text", CommandResources.number(resources,
                    "EXIT_NUMBER".equals(kind), aux.optString("number")));
            JSONObject card = timing(new JSONObject(), selected.maneuverUpdatedAtMs,
                    SystemClock.elapsedRealtime(), selected.maneuverRevision)
                    .put("schema", 1).put("visible", true).put("routeEpoch", epoch)
                    .put("generation", selected.generation).put("revision", selected.revision)
                    .put("package", "ru.yandex.yandexnavi").put("source", "fixed_command")
                    .put("screenSaver", field(owner, "screenSaverMode"))
                    .put("main", main).put("signs", selected.signs)
                    .put("signsRevision", selected.signsRevision)
                    .put("followingSigns", selected.followingSigns).put("auxiliary", aux);
            String json = card.toString();
            return json.length() < 32000 ? json : hidden(epoch, "PAYLOAD_LIMIT");
        } catch (Throwable unavailable) { return hidden(routeEpoch, "SOURCE_UNAVAILABLE"); }
    }

    /** One route-epoch snapshot; unavailable command data is explicit, never legacy fallback. */
    static String snapshot(Activity activity, long routeEpoch, boolean active) {
        return snapshot(activity, routeEpoch, active, null);
    }

    /** Content stays usable when the primary map moves its card onto the route. A new maneuver needs a new native command;
     * merely receiving another route snapshot cannot rebind old arrows to the next turn. */
    static String snapshotForDestinations(Activity activity, long routeEpoch, boolean active,
                                          String maneuverIdentity) {
        return snapshot(activity, routeEpoch, active, maneuverIdentity == null ? "" : maneuverIdentity);
    }

    private static String snapshot(Activity activity, long routeEpoch, boolean active,
                                   String maneuverIdentity) {
        selectedGeneration = selectedAttempt = 0;
        selectedCommandAtMs = -1;
        eligibleOwners = pendingOwners = completeOwners = 0;
        selectedInvalidFields = 0;
        selectedPrimaryVisible = "UNKNOWN";
        pendingCompetitor = false;
        try {
            if (!active) return hidden(routeEpoch, "ROUTE_INACTIVE");
            if (routeEpoch != epoch) return hidden(routeEpoch, "ROUTE_EPOCH");
            if (activity == null || activity.isFinishing() || activity.isDestroyed())
                return hidden(routeEpoch, "ACTIVITY_UNAVAILABLE");
            View root = activity.getWindow().getDecorView();
            View owner = null;
            State selected = null;
            long latestPendingRevision = 0;
            for (Map.Entry<View, State> entry : STATES.entrySet()) {
                View view = entry.getKey();
                State value = entry.getValue();
                if (view != null && belongs(view, root)
                        && Boolean.TRUE.equals(call(view, "getCanBeVisible"))
                        && value.presenter.get() == call(view, "getPresenter")) {
                    eligibleOwners++;
                    if (value.maneuverAttemptRevision == 0) {
                        pendingOwners++;
                        latestPendingRevision = Math.max(latestPendingRevision, value.revision);
                    }
                    if (value.invalidFields == 0 && value.maneuverReceived) completeOwners++;
                    if (selected == null || value.maneuverAttemptRevision > selected.maneuverAttemptRevision
                            || (value.maneuverAttemptRevision == selected.maneuverAttemptRevision
                            && value.revision > selected.revision)) {
                        owner = view; selected = value;
                    }
                }
            }
            if (selected == null) return hidden(routeEpoch, "OWNER_ABSENT");
            selectedGeneration = selected.generation;
            selectedAttempt = selected.maneuverAttemptRevision;
            selectedCommandAtMs = selected.maneuverUpdatedAtMs;
            selectedInvalidFields = selected.invalidFields;
            pendingCompetitor = latestPendingRevision > selected.maneuverAttemptRevision;
            try {
                selectedPrimaryVisible = Boolean.TRUE.equals(field(owner, "isViewContentVisible"))
                        && owner.getVisibility() == View.VISIBLE && owner.getAlpha() > .01f ? "VISIBLE" : "HIDDEN";
            } catch (Throwable unavailable) { /* Diagnostic-only: retain UNKNOWN. */ }
            if (selected.invalidFields != 0) return hidden(routeEpoch, "COMMAND_INVALID");
            if (!selected.maneuverReceived) return hidden(routeEpoch, "COMMAND_PENDING");
            boolean primaryVisible = Boolean.TRUE.equals(field(owner, "isViewContentVisible"))
                    && owner.getVisibility() == View.VISIBLE && owner.getAlpha() > .01f;
            boolean destination = maneuverIdentity != null;
            if (destination) {
                if (maneuverIdentity.isEmpty()) return hidden(routeEpoch, "MANEUVER_PENDING");
                // A different, newer owner without a command is not proof that an old unbound
                // command belongs to this turn. Only an already bound, fresh source may bridge it.
                if (pendingCompetitor && selected.unboundManeuver)
                    return hidden(routeEpoch, "COMMAND_PENDING");
                long age = SystemClock.elapsedRealtime() - selected.maneuverUpdatedAtMs;
                if ((!primaryVisible || pendingCompetitor)
                        && (selected.maneuverUpdatedAtMs < 0 || age < 0 || age > COMMAND_FRESH_MS))
                    return hidden(routeEpoch, "COMMAND_STALE");
                if (selected.unboundManeuver) {
                    selected.maneuverIdentity = maneuverIdentity;
                    selected.unboundManeuver = false;
                }
                if (!maneuverIdentity.equals(selected.maneuverIdentity)) return hidden(routeEpoch, "MANEUVER_CHANGED");
            } else if (pendingCompetitor) return hidden(routeEpoch, "COMMAND_PENDING");
            else if (!primaryVisible) return hidden(routeEpoch, "PRIMARY_HIDDEN");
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
            if (json.length() > 32768) return hidden(routeEpoch, "PAYLOAD_LIMIT");
            selectionReason = "ACCEPTED";
            return json;
        } catch (Throwable unavailable) { return hidden(routeEpoch, "SOURCE_UNAVAILABLE"); }
    }

    private static String hidden(long routeEpoch, String reason) {
        selectionReason = reason;
        // Only fixed literals from the branches above; never route IDs, text or exception detail.
        return "{\"schema\":1,\"visible\":false,\"hiddenReason\":\"" + reason
                + "\",\"routeEpoch\":" + routeEpoch + "}";
    }

    /** Fixed-source chronology is sampled before map fallback, so an accepted map card cannot
     * conceal a pending fixed owner. No native content, route IDs, or object strings are logged. */
    static String diagnostic(long nowMs) {
        String key = epoch + ":" + resetSerial + ":" + selectedGeneration + ":" + selectionReason
                + ":" + eligibleOwners + ":" + pendingOwners + ":" + pendingCompetitor
                + ":" + selectedInvalidFields + ":" + selectedPrimaryVisible
                + ":" + (fullAttempts > attemptsAtReset) + ":" + (fullSuccesses > successesAtReset);
        long elapsed = lastDiagnosticAtMs < 0 ? Long.MAX_VALUE : nowMs - lastDiagnosticAtMs;
        if (elapsed >= 0 && (elapsed < 1000 || (key.equals(lastDiagnosticKey) && elapsed < 30000)))
            return "";
        lastDiagnosticKey = key;
        lastDiagnosticAtMs = nowMs;
        return "maneuver-fixed source reason=" + selectionReason + ", epoch=" + epoch
                + ", reset=" + resetSerial + ", resetAgeMs=" + age(nowMs, resetAtMs)
                + ", clearedOwners=" + clearedOwners + ", clearedComplete=" + clearedComplete
                + ", clearedCommandAgeMs=" + clearedCommandAgeMs
                + ", fullAttempts=" + fullAttempts + ", fullSuccesses=" + fullSuccesses
                + ", attemptsSinceReset=" + (fullAttempts - attemptsAtReset)
                + ", successesSinceReset=" + (fullSuccesses - successesAtReset)
                + ", attemptAgeMs=" + age(nowMs, lastAttemptAtMs)
                + ", successAgeMs=" + age(nowMs, lastSuccessAtMs)
                + ", owners=" + STATES.size() + ", eligible=" + eligibleOwners
                + ", pending=" + pendingOwners + ", complete=" + completeOwners
                + ", selected=" + selectedGeneration + ", selectedAttempt=" + selectedAttempt
                + ", selectedCommandAgeMs=" + age(nowMs, selectedCommandAtMs)
                + ", invalidFields=" + selectedInvalidFields + ", primaryVisible=" + selectedPrimaryVisible
                + ", pendingCompetitor=" + pendingCompetitor;
    }

    private static long age(long nowMs, long eventAtMs) {
        return eventAtMs < 0 || nowMs < eventAtMs ? -1 : nowMs - eventAtMs;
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
            if (i == 3) result.put("number", bounded(call(value, "getExitNumber")));
            if (i == 4) result.put("number", bounded(call(value, "getTurnNumber")));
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
