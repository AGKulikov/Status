/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import org.json.JSONArray;
import org.json.JSONObject;

/** Layout and localized labels for NaviKit commands, independent of any attached view. */
final class CommandResources {
    private static final String PACKAGE = "ru.yandex.yandexnavi";
    private static final String[] ORDINAL = {"", "_first", "_second", "_third", "_forth", "_fifth"};
    private CommandResources() {}

    private static int id(Object resources, String type, String name) throws ReflectiveOperationException {
        return (Integer) resources.getClass().getMethod("getIdentifier",
                String.class, String.class, String.class).invoke(resources, name, type, PACKAGE);
    }

    private static float dimension(Object resources, String name) throws ReflectiveOperationException {
        int key = id(resources, "dimen", name);
        if (key == 0) throw new IllegalArgumentException(name);
        float value = ((Number) resources.getClass().getMethod("getDimension", int.class)
                .invoke(resources, key)).floatValue();
        if (!(value > 0 && value <= 4096)) throw new IllegalArgumentException(name);
        return value;
    }

    static JSONArray lanes(Object resources, JSONArray raw, boolean auxiliary) throws Exception {
        JSONArray result = new JSONArray();
        if (raw == null || raw.length() == 0) return result;
        if (raw.length() > 16) throw new IllegalArgumentException("Too many lanes");
        // The destination fits the entire group to its bounds. Use the original relative
        // dimensions and the smaller scale used for a following annotation in 30.3.0.
        float scale = auxiliary ? 0.65f : 1f;
        float width, height;
        int small, large, indent;
        try {
            width = dimension(resources, "width_laneicon");
            height = dimension(resources, "height_laneicon");
            small = (int) dimension(resources, "overlap_laneitem_small");
            large = (int) dimension(resources, "overlap_laneitem_large");
            indent = (int) dimension(resources, "margin_laneitem_side");
        } catch (ReflectiveOperationException | RuntimeException unavailable) {
            // Default dp ratios from the same package. Never mix dp and px in one group.
            width = 36;
            height = 40;
            small = indent = 8;
            large = 16;
        }
        for (int i = 0; i < raw.length(); i++) {
            JSONObject lane = new JSONObject(raw.getJSONObject(i).toString());
            String overlap = lane.optString("overlap");
            int inset = "LARGE".equals(overlap) ? large : "SMALL".equals(overlap) ? small : 0;
            int left = i == 0 ? (lane.optBoolean("leftOffset") ? indent : 0) : -(int) (inset * scale);
            int right = i == raw.length() - 1 && lane.optBoolean("rightOffset") ? indent : 0;
            result.put(lane.put("width", (int) (width * scale)).put("height", (int) (height * scale))
                    .put("left", left).put("right", right));
        }
        return result;
    }

    private static String label(Object resources, String name, Integer value) {
        try {
            int key = id(resources, "string", name);
            if (key == 0) return "";
            String text = value == null
                    ? (String) resources.getClass().getMethod("getString", int.class).invoke(resources, key)
                    : (String) resources.getClass().getMethod("getString", int.class, Object[].class)
                            .invoke(resources, key, new Object[]{value});
            return text == null ? "" : text.trim();
        } catch (ReflectiveOperationException | RuntimeException unavailable) {
            return "";
        }
    }

    static String number(Object resources, boolean exit, String raw) {
        if (raw == null || raw.isEmpty()) return "";
        int value;
        try { value = Integer.parseInt(raw); }
        catch (NumberFormatException unavailable) { return raw; }
        String base = exit ? "maneuver_balloon_exit_number" : "maneuver_balloon_turn_number";
        String text = value > 0 && value < ORDINAL.length
                ? label(resources, base + ORDINAL[value], null) : label(resources, base, value);
        return text.isEmpty() ? raw : text;
    }

    static String then(Object resources) {
        return label(resources, "context_annotation_following_maneuver_hint", null);
    }
}
