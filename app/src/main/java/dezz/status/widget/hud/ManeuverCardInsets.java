/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.hud;

import org.json.JSONException;
import org.json.JSONObject;

/** The same four physical edges for auto-sizing, preview, map protection and drawing. */
public final class ManeuverCardInsets {
    public static final String SEPARATE = "separateCardPadding";
    public static final String COMMON = "cardPaddingPx";
    private static final String[] KEYS = {
            "cardPaddingLeftPx", "cardPaddingTopPx", "cardPaddingRightPx", "cardPaddingBottomPx"
    };

    public float left, top, right, bottom;
    private final boolean separate;

    public static String key(int side) { return KEYS[side]; }

    private static int read(JSONObject options, String key, int fallback) {
        return Math.min(ManeuverCardSpacing.MAX_INSET, Math.max(0, options.optInt(key, fallback)));
    }

    public static void normalize(JSONObject options) throws JSONException {
        // An unopened editor must not freeze a copy of the current common value.
        if (options.has(SEPARATE)) options.put(SEPARATE, options.optBoolean(SEPARATE, false));
        int common = read(options, COMMON, ManeuverCardSpacing.DEFAULT_INSET);
        for (String key : KEYS) {
            if (options.has(key)) options.put(key, read(options, key, common));
        }
    }

    public ManeuverCardInsets(JSONObject options, float scale) {
        separate = options.optBoolean(SEPARATE, false);
        int common = read(options, COMMON, ManeuverCardSpacing.DEFAULT_INSET);
        if (separate) {
            left = read(options, KEYS[0], common) * scale;
            top = read(options, KEYS[1], common) * scale;
            right = read(options, KEYS[2], common) * scale;
            bottom = read(options, KEYS[3], common) * scale;
        } else {
            left = top = right = bottom = common * scale;
        }
    }

    public void fit(float width, float height) {
        if (!separate) {
            // Keep the exact symmetric limit used by old profiles.
            left = top = right = bottom = Math.min(left,
                    Math.max(0f, (Math.min(width, height) - 1f) / 2f));
            return;
        }
        // A large left margin must not change vertical spacing on a short card.
        float x = factor(width, left + right);
        float y = factor(height, top + bottom);
        left *= x;
        right *= x;
        top *= y;
        bottom *= y;
    }

    private static float factor(float size, float total) {
        float room = Math.max(0f, size - 1f);
        return total <= room ? 1f : room / total;
    }
}
