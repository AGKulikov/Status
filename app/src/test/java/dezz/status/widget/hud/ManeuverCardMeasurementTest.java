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
                        Collections.emptyList(), state.displayAuxiliaryText, true, false, state, 600),
                result);
        assertEquals(10, result.left, 0f);
        assertEquals(20, result.top, 0f);
        assertEquals(900, result.width(), 0f);
        return result.height();
    }

    private static RectF measuredNextRow(JSONObject auxiliary) throws Exception {
        JSONObject frame = new JSONObject().put("schema", 1).put("routeEpoch", 1)
                .put("package", "ru.yandex.yandexnavi").put("visible", true)
                .put("generation", 1).put("revision", 1)
                .put("main", new JSONObject().put("imageVisible", true).put("image", "turn_left")
                        .put("distance", "150 м"))
                .put("auxiliary", auxiliary);
        StockManeuverCardState state = StockManeuverCardState.parse(frame.toString(), 1, true);
        assertTrue(state.hasMain());
        RectF result = new RectF();
        JSONObject options = new JSONObject().put("autoWidth", true).put("autoHeight", true)
                .put("textRowGapPx", 8).put("auxiliaryFontSizeSp", 32);
        ManeuverCardAutoSizer.resolve(new RectF(10, 20, 910, 520), 1600, options,
                1, 1, new TextPaint(), Typeface.DEFAULT, 16,
                new ManeuverCardAutoSizer.Content(state.distance, state.nextRoad,
                        Collections.emptyList(), state.displayAuxiliaryText, true, false, state, 600),
                result);
        return result;
    }

    @Test public void hiddenThenConsumesNeitherSpaceNorAnEmptyRowInAutomaticLayout() throws Exception {
        assertEquals("налево · 500 м", StockManeuverCardRenderer.EDITOR_PREVIEW.displayAuxiliaryText);
        JSONObject row = new JSONObject().put("kind", "NEXT_UPCOMING_MANEUVER");
        RectF mainOnly = measuredNextRow(row);
        assertEquals(mainOnly, measuredNextRow(row.put("prefix", "Затем")));
        RectF pair = measuredNextRow(row.put("image", "next_left").put("text", "20 м"));
        assertTrue(pair.height() > mainOnly.height());
        row.remove("prefix");
        assertEquals(pair, measuredNextRow(row));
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

    @Test public void topAndBottomSignsRetainHeightWhenOnlyTheGapNeedsToShrink() throws Exception {
        StockManeuverCardState state = StockManeuverCardRenderer.EDITOR_PREVIEW;
        for (String side : new String[]{"TOP", "BOTTOM"}) {
            JSONObject options = new JSONObject().put("arrowLayout", side).put("textRowGapPx", 0);
            StockManeuverCardRenderer.CardPlan snug = new StockManeuverCardRenderer.CardPlan(
                    state, options, 480, 1000, 1, 1, 34, 600);
            options.put("textRowGapPx", 60);
            StockManeuverCardRenderer.CardPlan tight = new StockManeuverCardRenderer.CardPlan(
                    state, options, 480, snug.rows.height + 12, 1, 1, 34, 600);
            assertEquals(3, tight.rows.gap, .01f);
            assertEquals(tight.rows.gap, tight.arrowGap, .01f);
            assertEquals(snug.iconSize, tight.rows.verticalIcon, .01f);
            assertEquals(snug.rows.main + 3, tight.rows.main, .01f);
            assertEquals(snug.rows.road, tight.rows.road, .01f);
        }
    }

    @Test public void unequalBadgesHaveRoomForTheirActualLabelsWhenWrappingIsEnabled() {
        StockManeuverCardState state = StockManeuverCardRenderer.EDITOR_PREVIEW;
        TextPaint paint = new TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(StockManeuverCardRenderer.face(600));
        paint.setTextSize(18);
        float first = (float) Math.ceil(paint.measureText(state.signs.get(0).text));
        float second = (float) Math.ceil(paint.measureText(state.signs.get(1).text));
        // The two labels fit on one line together even when one exceeds half the width.
        float available = first + second + 12 + 3;
        StockManeuverCardRenderer.BadgePlan plan = new StockManeuverCardRenderer.BadgePlan(
                paint, state.signs, available, 18, 1, 2);
        assertEquals(first + 6, plan.widths[0], .01f);
        assertEquals(second + 6, plan.widths[1], .01f);
        assertEquals(3, plan.gap, .01f);
        assertEquals(0, plan.block.wrapped, 0);
    }

    @Test public void autoHeightKeepsCompleteSignBlocksWhenThereIsRoomForTwoRows() throws Exception {
        StockManeuverCardState card = StockManeuverCardRenderer.EDITOR_PREVIEW;
        TextPaint paint = new TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(StockManeuverCardRenderer.face(600));
        float size = 18;
        paint.setTextSize(size);
        float first = StockManeuverCardRenderer.BadgePlan.naturalWidth(paint, card.signs.get(0), size, 3);
        float second = StockManeuverCardRenderer.BadgePlan.naturalWidth(paint, card.signs.get(1), size, 3);
        float width = Math.max(first, second);
        JSONObject opts = new JSONObject().put("showDirection", false).put("autoHeight", true)
                .put("textRowGapPx", 5).put("roadBadgeFontSizeSp", 18);
        for (boolean hud : new boolean[]{false, true}) {
            StockManeuverCardRenderer.CardPlan plan = new StockManeuverCardRenderer.CardPlan(
                    card, opts, width, 900, 1, 1, 32, 600, hud);
            assertEquals(2, plan.signs.rows.length);
            assertEquals(0, plan.signs.line[0]);
            assertEquals(1, plan.signs.line[1]);
            assertEquals(first, plan.signs.widths[0], .01f);
            assertEquals(second, plan.signs.widths[1], .01f);
            assertEquals(plan.signs.rows[0].height(0) + 5 + plan.signs.rows[1].height(0),
                    plan.rows.signs, .01f);
            StockManeuverCardRenderer.CardPlan small = new StockManeuverCardRenderer.CardPlan(
                    card, opts, width, 20, 1, 1, 32, 600, hud);
            assertEquals(1, small.signs.rows.length);
            assertEquals(2, small.signs.items.size());
            assertTrue(small.rows.height <= 20);
            assertTrue(small.signs.widths[0] + small.signs.widths[1] <= width + .01f);
            opts.put("autoHeight", false);
            StockManeuverCardRenderer.CardPlan fixed = new StockManeuverCardRenderer.CardPlan(
                    card, opts, width, 900, 1, 1, 32, 600, hud);
            assertEquals(1, fixed.signs.rows.length);
            opts.put("autoHeight", true);
        }
    }

    @Test public void fractionalOriginDoesNotReserveAnUnusedSignRow() throws Exception {
        StockManeuverCardState card = StockManeuverCardRenderer.EDITOR_PREVIEW;
        TextPaint measure = new TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        ManeuverCardAutoSizer.Content content = new ManeuverCardAutoSizer.Content(
                card.distance, "", Collections.emptyList(), card.displayAuxiliaryText,
                true, false, card, 600);
        JSONObject opts = new JSONObject().put("autoHeight", true).put("showDirection", false)
                .put("roadBadgeFontSizeSp", 16).put("cardPaddingPx", 8);
        for (boolean hud : new boolean[]{true, false}) {
            for (float scale : new float[]{.67f, .93f, 1.17f, 1.33f, 1.82f}) {
                float px = hud ? scale : 1f;
                float inset = 8 * px;
                measure.setTypeface(StockManeuverCardRenderer.face(600));
                measure.setTextSize(16 * scale);
                float exact = 0;
                for (StockManeuverCardState.Sign sign : card.signs) {
                    exact += StockManeuverCardRenderer.BadgePlan.naturalWidth(
                            measure, sign, 16 * scale, 3 * px);
                }
                for (float x : new float[]{4.25f, 106.8f, 405.67f, 514.282f}) {
                    for (float delta : new float[]{0, -1, 1, 0}) {
                        RectF max = new RectF(x, 19, x + (exact + delta) + 2 * inset, 92);
                        RectF frame = new RectF();
                        ManeuverCardAutoSizer.resolve(max, 900, opts, px, scale, measure,
                                Typeface.DEFAULT, 32, content, frame, hud);
                        assertEquals(x, frame.left, 0f);
                        assertEquals(19, frame.top, 0f);
                        assertTrue(frame.right <= max.right + .001f);
                        frame.inset(inset, inset);
                        StockManeuverCardRenderer.CardPlan draw =
                                new StockManeuverCardRenderer.CardPlan(card, opts,
                                        frame.width(), frame.height(), px, scale, 32, 600, hud);
                        assertEquals(frame.height(), draw.rows.height, .01f);
                        if (delta < 0) assertEquals(2, draw.signs.rows.length);
                        if (delta > 0) assertEquals(1, draw.signs.rows.length);
                    }
                }
            }
        }
    }

    @Test public void transparentFieldsConsumeNoRowAndVisibleLabelsRegainTheirHeight() throws Exception {
        StockManeuverCardState card = StockManeuverCardRenderer.EDITOR_PREVIEW;
        JSONObject opts = new JSONObject().put("autoHeight", true);
        float full = autoHeight(card, opts, 1, 1);
        opts.put("sourceTextColor", 0);
        float hidden = autoHeight(card, opts, 1, 1);
        assertTrue(hidden < full);
        opts.put("sourceTextColor", -1);
        assertEquals(full, autoHeight(card, opts, 1, 1), .01f);
        StockManeuverCardRenderer.CardPlan plan = new StockManeuverCardRenderer.CardPlan(
                card, opts, 900, 900, 1, 1, 32, 600, true, false);
        assertEquals(0f, plan.rows.road, 0f);
        assertEquals(2, plan.signs.items.size());
    }

    @Test public void separateInsetsChangeOnlyTheirOwnDimensionAndInvalidateCachedSizes() throws Exception {
        StockManeuverCardState state = StockManeuverCardRenderer.EDITOR_PREVIEW;
        for (float scale : new float[]{1f, 1.5f}) {
            JSONObject opts = new JSONObject().put("autoHeight", true).put("cardPaddingPx", 0);
            float snug = autoHeight(state, opts, scale, 1f);
            long common = ManeuverCardAutoSizer.measurementOptionsFingerprint(opts, 32);
            opts.put("separateCardPadding", true);
            long previous = ManeuverCardAutoSizer.measurementOptionsFingerprint(opts, 32);
            assertTrue(common != previous);
            for (int i=0; i<4; i++) {
                opts.put(ManeuverCardInsets.key(i), 8+i);
                long next = ManeuverCardAutoSizer.measurementOptionsFingerprint(opts, 32);
                assertTrue(next != previous);
                previous = next;
            }
            assertEquals(snug + 20 * scale, autoHeight(state, opts, scale, 1f), .01f);
            opts.put("cardPaddingLeftPx", 31);
            assertEquals(snug + 20 * scale, autoHeight(state, opts, scale, 1f), .01f);
            opts.put("separateCardPadding", false);
            assertEquals(common, ManeuverCardAutoSizer.measurementOptionsFingerprint(opts, 32));
            assertEquals(snug, autoHeight(state, opts, scale, 1f), .01f);
        }
    }
}
