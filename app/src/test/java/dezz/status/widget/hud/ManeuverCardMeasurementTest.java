/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.hud;

import android.app.Application;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;

import dezz.status.widget.navigation.StockManeuverCardState;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class ManeuverCardMeasurementTest {
    private static float autoHeight(StockManeuverCardState state, JSONObject options,
                                    float px, float scale) {
        RectF result = new RectF();
        ManeuverCardAutoSizer.resolve(new RectF(10, 20, 910, 520), 1600, options,
                px, scale, new TextPaint(), Typeface.DEFAULT, 32,
                new ManeuverCardAutoSizer.Content(state.distance, state.nextRoad,
                        Collections.emptyList(), state.auxiliaryText, true, false, state, 600),
                result);
        assertEquals(10, result.left, 0f);
        assertEquals(20, result.top, 0f);
        assertEquals(900, result.width(), 0f);
        return result.height();
    }

    @Test public void previewAndRuntimeMeasureExactlyOnePerimeterAndOnlyVisibleGaps() throws Exception {
        StockManeuverCardState state = StockManeuverCardRenderer.EDITOR_PREVIEW;
        assertTrue(state.hasMain());
        assertTrue(state.hasAuxiliary());
        assertTrue(!state.nextRoad.isEmpty() && !state.signs.isEmpty());
        for (float px : new float[] {1f, 1.5f}) {
            JSONObject options = new JSONObject().put("autoHeight", true)
                    .put("cardPaddingPx", 0).put("textRowGapPx", 0)
                    .put("textPaddingTopPx", 90).put("distanceAreaPercent", 80)
                    .put("arrowPaddingBottomPx", 120);
            float snug = autoHeight(state, options, px, 1.5f);
            options.put("cardPaddingPx", 5);
            assertEquals(snug + 10 * px, autoHeight(state, options, px, 1.5f), .01f);
            options.put("textRowGapPx", 7);
            float full = autoHeight(state, options, px, 1.5f);
            assertEquals(snug + (10 + 3 * 7) * px, full, .01f);
            StockManeuverCardRenderer.CardPlan plan = new StockManeuverCardRenderer.CardPlan(
                    state, options, 900 - 10 * px, full - 10 * px, px, 1.5f, 32, 600);
            assertEquals(full - 10 * px, plan.rows.height, .01f);
            assertEquals(7 * px, plan.rows.gap, .01f);
            options.put("showRoadBadge", false).put("showDirection", false);
            float pair = autoHeight(state, options, px, 1.5f);
            options.put("textRowGapPx", 0);
            assertEquals(pair - 7 * px, autoHeight(state, options, px, 1.5f), .01f);
        }
    }
}
