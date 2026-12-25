/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.content.Context;
import android.content.res.Resources;

import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;

/** MapKit 30.3.0 adapter. Only data and private factory instances, never the tablet's views. */
final class RouteBalloonFactory {
    private static final String KIT = "com.yandex.mapkit.";
    private static final String DRIVE = KIT + "directions.driving.";
    private static final String LAYER = KIT + "navigation.automotive.layer.";
    private static final String STYLE = KIT + "styling.automotivenavigation.balloons.";
    private static final Class<?>[] EMPTY = new Class<?>[0];
    private final HashMap<String, String> icons = new HashMap<>();
    private Object factory;
    private Method resolveImage;

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object action(String name) throws Exception {
        return Enum.valueOf((Class<? extends Enum>) Class.forName(DRIVE + "Action"), name);
    }

    /** Use the factory's own action selector, including its decision not to draw a glyph. */
    String image(Context context, String name) throws Exception {
        if (icons.containsKey(name)) return icons.get(name);
        if (factory == null) {
            Class<?> type = Class.forName(STYLE + "ManoeuvreBalloonTextureFactory");
            resolveImage = type.getDeclaredMethod("getManoeuvreImageResourceId", Class.forName(DRIVE + "Action"));
            resolveImage.setAccessible(true);
            factory = type.getConstructor(Context.class, Class.forName(KIT + "styling.automotive.balloons.BalloonColors"))
                    .newInstance(context.getApplicationContext(), null);
        }
        String id = resource(context, resolveImage.invoke(factory, action(name)));
        icons.put(name, id);
        return id;
    }

    // MapKit 30.3.0 reserves a street row even for "". Only null hides the
    // view before measurement, in both the plain and combined factories.
    private static String mapCaption(String road) {
        if (road == null) return null;
        for (int i = 0; i < road.length(); ) {
            int cp = road.codePointAt(i);
            if (!Character.isWhitespace(cp) && !Character.isSpaceChar(cp)
                    && Character.getType(cp) != Character.FORMAT) return road;
            i += Character.charCount(cp);
        }
        return null;
    }

    // Keep the model, route matching and locale formatting untouched. Use
    // one narrow no-break space only in the final metric display label.
    private static final java.util.regex.Pattern METRIC_LABEL = java.util.regex.Pattern.compile(
            "([0-9])[\\p{Zs}\\t]*(км|м)[\\p{Zs}\\t]*\\z");

    static String metricLabel(String label) {
        return METRIC_LABEL.matcher(label).replaceFirst("$1\u202f$2");
    }

    Object balloon(String name, int meters, String label, String road,
                   Object laneSign, Object directionSign) throws Exception {
        Class<?> value = Class.forName(KIT + "LocalizedValue");
        Class<?> turn = Class.forName(LAYER + "Manoeuvre");
        Class<?> sign = Class.forName(DRIVE + "DirectionSign");
        Class<?> union = Class.forName(LAYER + "Balloon");
        Object distance = value.getConstructor(double.class, String.class).newInstance((double) meters, metricLabel(label));
        Object maneuver = turn.getConstructor(Class.forName(DRIVE + "Action"), value, String.class)
                .newInstance(action(name), distance, mapCaption(road));
        if (laneSign != null) {
            Class<?> joint = Class.forName(LAYER + "ManoeuvreWithLaneSignBalloon");
            Object model = joint.getConstructor(turn, Class.forName(DRIVE + "LaneSign"), sign)
                    .newInstance(maneuver, laneSign, directionSign);
            return union.getMethod("fromManoeuvreWithLaneSign", joint).invoke(null, model);
        }
        Class<?> plain = Class.forName(LAYER + "ManoeuvreBalloon");
        Object model = plain.getConstructor(turn, sign).newInstance(maneuver, directionSign);
        return union.getMethod("fromManoeuvre", plain).invoke(null, model);
    }

    private static Object get(Object target, String method) throws Exception {
        return ReflectMethods.publicMethod(target.getClass(), method, EMPTY).invoke(target);
    }

    private static String resource(Context context, Object value) {
        if (!(value instanceof Number) || ((Number) value).intValue() == 0) return "";
        return context.getResources().getResourceEntryName(((Number) value).intValue());
    }

    static JSONArray signs(Context c, Object directionSign) throws Exception {
        JSONArray result = new JSONArray();
        for (Object item : (List<?>) get(directionSign, "getItems")) {
            if (result.length() == 16) break;
            for (String kind : new String[]{"Road", "Toponym", "Exit", "Icon"}) {
                Object data = get(item, "get" + kind);
                if (data == null) continue;
                Object style = get(data, "getStyle");
                JSONObject out = new JSONObject().put("kind", kind)
                        .put("bg", get(style, "getBgColor")).put("color", get(style, "getTextColor"));
                if ("Icon".equals(kind)) {
                    Object image = get(data, "getImage");
                    Object id = Class.forName(STYLE + "DirectionSignViewKt").getMethod("access$toIconId",
                            Class.forName(DRIVE + "DirectionSignImage")).invoke(null, image);
                    String glyph = resource(c, id);
                    if (glyph.isEmpty()) break;
                    out.put("image", glyph);
                } else {
                    Object text = get(data, "Toponym".equals(kind) ? "getText" : "getName");
                    if (!(text instanceof String) || ((String) text).trim().isEmpty()
                            || ((String) text).length() > 4096) break;
                    out.put("text", text);
                }
                result.put(out);
                break;
            }
        }
        return result;
    }

    private static int dim(Context c, String name) {
        Resources res = c.getResources();
        int id = res.getIdentifier("mapkit_styling_automotive_" + name, "dimen", c.getPackageName());
        return res.getDimensionPixelSize(id);
    }

    /** MapKit LaneItem exposes resource integers, unlike the NaviKit command API. */
    JSONArray lanes(Context c, Object laneSign) throws Exception {
        JSONArray array = new JSONArray();
        if (laneSign == null) return array;
        List<?> items = (List<?>) Class.forName(STYLE + "LaneUtils").getMethod("createLaneItems",
                Class.forName(DRIVE + "LaneSign"), Context.class).invoke(null, laneSign, c);
        if (items.isEmpty() || items.size() > 16) return array;
        int w = dim(c, "width_laneicon"), h = dim(c, "height_laneicon");
        int inset = dim(c, "margin_laneitem_side");
        int small = dim(c, "overlap_laneitem_small"), large = dim(c, "overlap_laneitem_large");
        for (Object item : items) {
            JSONArray layers = new JSONArray();
            for (Object id : (List<?>) get(item, "getSecondaryLanesImages")) {
                if (layers.length() == 16) return new JSONArray();
                String name = resource(c, id);
                if (name.isEmpty()) return new JSONArray();
                layers.put(name);
            }
            String highlight = resource(c, get(item, "getHighlightedLaneImage"));
            String kind = resource(c, get(item, "getLaneKindImage"));
            if (layers.length() == 0 && highlight.isEmpty() && kind.isEmpty()) return new JSONArray();
            int left = array.length() == 0 ? (Boolean.TRUE.equals(get(item, "getHasLeftOffset")) ? inset : 0)
                    : -(Boolean.TRUE.equals(get(item, "getHasLargeOverlap")) ? large : small);
            int right = array.length() + 1 == items.size()
                    && Boolean.TRUE.equals(get(item, "getHasRightOffset")) ? inset : 0;
            array.put(new JSONObject().put("secondary", layers).put("highlighted", highlight)
                    .put("kind", kind).put("crop", resource(c, get(item, "getLaneKindCropImage")))
                    .put("width", w).put("height", h).put("left", left).put("right", right));
        }
        return array;
    }
}
