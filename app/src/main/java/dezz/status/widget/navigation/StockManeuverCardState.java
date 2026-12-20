/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/** Immutable native-command frame. A present but invalid frame explicitly hides the card. */
public final class StockManeuverCardState {
    public enum ParseReason {
        LEGACY, ROUTE_INACTIVE, OVERSIZE, SCHEMA, ROUTE_EPOCH, SOURCE_HIDDEN,
        PACKAGE, DESTINATION, DESTINATION_HIDDEN, MALFORMED, ACCEPTED,
        SOURCE_ACTIVITY_UNAVAILABLE, SOURCE_OWNER_ABSENT, SOURCE_COMMAND_INVALID,
        SOURCE_COMMAND_PENDING, SOURCE_MANEUVER_PENDING, SOURCE_MANEUVER_CHANGED,
        SOURCE_PRIMARY_HIDDEN, SOURCE_PAYLOAD_LIMIT, SOURCE_UNAVAILABLE
    }
    public interface Observer {
        void parsed(ParseReason reason, long routeEpoch, StockManeuverCardState state);
    }
    private static final Pattern THEN_PREFIX = Pattern.compile(
            "(?iu)^[\\s\\p{Zs}]*затем(?:[\\s\\p{Zs}·:,—–-]+|$)");
    public static final StockManeuverCardState LEGACY = new StockManeuverCardState(false);
    public static final StockManeuverCardState HIDDEN = new StockManeuverCardState(true);
    public final boolean enabled, visible, imageVisible, screenSaver;
    private final StockManeuverCardState hudCard;
    public final boolean distanceOnly;
    public final long generation, revision;
    public final String image, via, distance, nextRoad, auxiliaryKind, auxiliaryText, auxiliaryImage;
    /** Both displays measure and draw this caption. auxiliaryText retains the original command. */
    public final String displayAuxiliaryText;
    public final List<Lane> lanes, auxiliaryLanes;
    public final List<Sign> signs, followingSigns;

    public static final class Lane {
        public final List<String> secondary;
        public final String highlighted, kind, crop;
        public final int width, height, left, right;
        private Lane(JSONObject value) throws Exception {
            List<String> layers = new ArrayList<>();
            JSONArray array = value.getJSONArray("secondary");
            limit(array);
            for (int i = 0; i < array.length(); i++) layers.add(resource(array.getString(i)));
            secondary = Collections.unmodifiableList(layers);
            highlighted = resource(value.optString("highlighted"));
            kind = resource(value.optString("kind")); crop = resource(value.optString("crop"));
            width = dimension(value.getInt("width"), false);
            height = dimension(value.getInt("height"), false);
            left = dimension(value.getInt("left"), true);
            right = dimension(value.getInt("right"), true);
            if (secondary.isEmpty() && highlighted.isEmpty() && kind.isEmpty()) throw new IllegalArgumentException();
        }
    }
    public static final class Sign {
        public final String kind, text, image;
        public final int background, color;
        private Sign(JSONObject value) throws Exception {
            kind = value.getString("kind"); text = label(value.optString("text"));
            image = resource(value.optString("image"));
            background = value.getInt("bg"); color = value.getInt("color");
            if (!kind.equals("Icon") && !kind.equals("Road") && !kind.equals("Toponym")
                    && !kind.equals("Exit")) throw new IllegalArgumentException();
        }
    }
    private StockManeuverCardState(boolean enabled) {
        hudCard = this; distanceOnly = false;
        this.enabled = enabled; visible = imageVisible = screenSaver = false;
        generation = revision = 0;
        image = via = distance = nextRoad = auxiliaryKind = auxiliaryText = auxiliaryImage = "";
        displayAuxiliaryText = "";
        lanes = auxiliaryLanes = Collections.emptyList();
        signs = followingSigns = Collections.emptyList();
    }
    private StockManeuverCardState(JSONObject source) throws Exception {
        distanceOnly = false;
        enabled = visible = true;
        generation = source.getLong("generation"); revision = source.getLong("revision");
        if (generation <= 0 || revision <= 0) throw new IllegalArgumentException();
        screenSaver = source.optBoolean("screenSaver");
        JSONObject main = source.getJSONObject("main");
        imageVisible = main.getBoolean("imageVisible");
        image = resource(main.optString("image")); via = label(main.optString("via"));
        distance = (label(main.optString("distance")) + " " + label(main.optString("unit"))).trim();
        nextRoad = label(main.optString("nextRoad"));
        lanes = lanes(main.optJSONArray("lanes"));
        signs = signs(source.optJSONArray("signs"));
        followingSigns = signs(source.optJSONArray("followingSigns"));
        JSONObject aux = source.getJSONObject("auxiliary");
        auxiliaryKind = label(aux.optString("kind"));
        auxiliaryImage = resource(aux.optString("image"));
        auxiliaryText = (label(aux.optString("prefix")) + " " + label(aux.optString("text"))).trim();
        displayAuxiliaryText = auxiliaryCaption(auxiliaryKind, auxiliaryText);
        auxiliaryLanes = lanes(aux.optJSONArray("lanes"));
        hudCard = hasMain() && (!lanes.isEmpty() || !auxiliaryLanes.isEmpty()
                || "NEXT_UPCOMING_LANES".equals(auxiliaryKind))
                ? new StockManeuverCardState(this, "route_factory".equals(source.optString("source")))
                : this;
    }

    /** Only the fixed HUD card uses this view. Keep the original frame for other consumers. */
    public StockManeuverCardState forHudCard() { return hudCard; }

    private StockManeuverCardState(StockManeuverCardState original, boolean routeFactory) {
        hudCard = this;
        enabled = original.enabled;
        visible = original.visible;
        generation = original.generation;
        revision = original.revision;
        screenSaver = original.screenSaver;
        // RouteFactoryCard builds image from this action before it selects the lane artwork.
        // Hidden images in commands from other producers can belong to an earlier action.
        imageVisible = !original.image.isEmpty() && (original.imageVisible
                || (routeFactory && !original.lanes.isEmpty()));
        image = imageVisible ? original.image : "";
        via = imageVisible ? original.via : "";
        distance = original.distance;
        distanceOnly = !imageVisible && !distance.isEmpty();
        nextRoad = original.nextRoad;
        signs = original.signs;
        followingSigns = original.followingSigns;
        lanes = auxiliaryLanes = Collections.emptyList();
        boolean lanesRow = "NEXT_UPCOMING_LANES".equals(original.auxiliaryKind);
        auxiliaryKind = lanesRow ? "" : original.auxiliaryKind;
        auxiliaryImage = lanesRow ? "" : original.auxiliaryImage;
        auxiliaryText = lanesRow ? "" : original.auxiliaryText;
        displayAuxiliaryText = lanesRow ? "" : original.displayAuxiliaryText;
    }
    private static String auxiliaryCaption(String kind, String text) {
        if (!"NEXT_UPCOMING_MANEUVER".equals(kind) && !"NEXT_UPCOMING_LANES".equals(kind)
                && !"NEXT_MANEUVER".equals(kind)) return text;
        return label(THEN_PREFIX.matcher(text).replaceFirst(""));
    }

    /** Older snapshots send the next maneuver description and distance separately. */
    public static String legacyAuxiliaryText(String kind, String text, String distance) {
        String caption = auxiliaryCaption(kind, text);
        if (!"NEXT_MANEUVER".equals(kind) || distance.isEmpty()) return caption;
        return caption.isEmpty() ? distance : caption + " · " + distance;
    }

    public boolean hasMain() { return visible && (distanceOnly || (imageVisible && !image.isEmpty()) || !lanes.isEmpty()); }
    public boolean hasAuxiliary() { return visible && (!displayAuxiliaryText.isEmpty() || !auxiliaryImage.isEmpty() || !auxiliaryLanes.isEmpty()); }
    public static StockManeuverCardState parse(String raw, long epoch, boolean routeActive) {
        return parse(raw, epoch, routeActive, null);
    }

    public static StockManeuverCardState parse(String raw, long epoch, boolean routeActive,
                                               String destination) {
        return parse(raw, epoch, routeActive, destination, null);
    }

    public static StockManeuverCardState parse(String raw, long epoch, boolean routeActive,
                                               String destination, Observer observer) {
        if (raw == null || raw.isEmpty()) return observed(observer, ParseReason.LEGACY, epoch, LEGACY);
        if (!routeActive) return observed(observer, ParseReason.ROUTE_INACTIVE, epoch, HIDDEN);
        if (raw.length() > 32768) return observed(observer, ParseReason.OVERSIZE, epoch, HIDDEN);
        try {
            JSONObject source = new JSONObject(raw);
            if (source.getInt("schema") != 1) return observed(observer, ParseReason.SCHEMA, epoch, HIDDEN);
            if (source.getLong("routeEpoch") != epoch) return observed(observer, ParseReason.ROUTE_EPOCH, epoch, HIDDEN);
            if (!source.optBoolean("visible")) return observed(observer, sourceHiddenReason(source.optString("hiddenReason")), epoch, HIDDEN);
            if (!"ru.yandex.yandexnavi".equals(source.getString("package")))
                return observed(observer, ParseReason.PACKAGE, epoch, HIDDEN);
            // versionCode is optional provenance, not a protocol gate. Schema, current route,
            // source identity and actual drawable availability determine compatibility.
            if (destination != null) {
                if (!destination.equals("hud") && !destination.equals("cluster"))
                    return observed(observer, ParseReason.DESTINATION, epoch, HIDDEN);
                // Older producers used destination visibility to hand off to the map card.
                // Keep the current fixed card beside that card; source/route validity above
                // remains authoritative, and local widget visibility is applied by the renderer.
            }
            return observed(observer, ParseReason.ACCEPTED, epoch, new StockManeuverCardState(source));
        } catch (Exception invalid) { return observed(observer, ParseReason.MALFORMED, epoch, HIDDEN); }
    }
    private static ParseReason sourceHiddenReason(String value) {
        // Optional provenance from newer producers. Unknown strings remain a generic hidden frame;
        // do not emit raw values or let a source claim ACCEPTED/route validation as a reason.
        switch (value) {
            case "ACTIVITY_UNAVAILABLE": return ParseReason.SOURCE_ACTIVITY_UNAVAILABLE;
            case "OWNER_ABSENT": return ParseReason.SOURCE_OWNER_ABSENT;
            case "COMMAND_INVALID": return ParseReason.SOURCE_COMMAND_INVALID;
            case "COMMAND_PENDING": return ParseReason.SOURCE_COMMAND_PENDING;
            case "MANEUVER_PENDING": return ParseReason.SOURCE_MANEUVER_PENDING;
            case "MANEUVER_CHANGED": return ParseReason.SOURCE_MANEUVER_CHANGED;
            case "PRIMARY_HIDDEN": return ParseReason.SOURCE_PRIMARY_HIDDEN;
            case "PAYLOAD_LIMIT": return ParseReason.SOURCE_PAYLOAD_LIMIT;
            case "SOURCE_UNAVAILABLE": return ParseReason.SOURCE_UNAVAILABLE;
            default: return ParseReason.SOURCE_HIDDEN;
        }
    }

    private static StockManeuverCardState observed(Observer observer, ParseReason reason,
                                                   long epoch, StockManeuverCardState state) {
        // Diagnostics must never turn an accepted frame into a hidden one (or vice versa).
        if (observer != null) {
            try { observer.parsed(reason, epoch, state); } catch (Throwable ignored) { }
        }
        return state;
    }
    private static List<Lane> lanes(JSONArray source) throws Exception {
        ArrayList<Lane> result = new ArrayList<>();
        if (source != null) {
            limit(source);
            long width = 0;
            for (int i = 0; i < source.length(); i++) {
                Lane value = new Lane(source.getJSONObject(i));
                result.add(value); width += value.width + value.left + value.right;
            }
            if (!result.isEmpty() && width <= 0) throw new IllegalArgumentException();
        }
        return Collections.unmodifiableList(result);
    }
    private static List<Sign> signs(JSONArray source) throws Exception {
        ArrayList<Sign> result = new ArrayList<>();
        if (source != null) {
            limit(source);
            for (int i = 0; i < source.length(); i++) {
                Sign sign = new Sign(source.getJSONObject(i));
                // Ignore empty labels, preserving every other block in source order.
                if (!sign.text.isEmpty() || !sign.image.isEmpty()) result.add(sign);
            }
        }
        return Collections.unmodifiableList(result);
    }
    private static void limit(JSONArray value) { if (value.length() > 16) throw new IllegalArgumentException(); }
    private static String resource(String value) {
        if (!value.isEmpty() && !value.matches("[a-z0-9_]{1,160}")) throw new IllegalArgumentException();
        return value;
    }
    private static String label(String value) {
        if (value.length() > 4096) throw new IllegalArgumentException();
        // Match the map's missing-caption rule before sizing, caching and drawing.
        // Keep formatting and non-breaking spaces within an actual label.
        for (int i = 0; i < value.length();) {
            int cp = value.codePointAt(i);
            if (!Character.isWhitespace(cp) && !Character.isSpaceChar(cp)
                    && Character.getType(cp) != Character.FORMAT) return value.trim();
            i += Character.charCount(cp);
        }
        return "";
    }
    private static int dimension(int value, boolean negative) {
        if (value < (negative ? -4096 : 1) || value > 4096) throw new IllegalArgumentException();
        return value;
    }
}
