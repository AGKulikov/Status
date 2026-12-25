/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.hud;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.RelativeSizeSpan;

import dezz.status.widget.navigation.ManeuverCardDiagnostics;
import dezz.status.widget.navigation.StockManeuverCardState;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.Collections;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class HudManeuverDistanceTest {
    @Test public void onlyRussianMetricSuffixChangesAndDigitsKeepTheBaseline() {
        for (String value : new String[]{"150 м", "1,5 км", "2.4\u00a0км", "50\u202fм", "9м", "1\nкм"}) {
            for (boolean single : new boolean[]{true, false}) {
                Spanned text = (Spanned) HudManeuverDistance.format(value, single);
                assertEquals(single ? value.replace('\n', ' ') : value, text.toString());
                RelativeSizeSpan[] spans = text.getSpans(0, text.length(), RelativeSizeSpan.class);
                assertEquals(1, spans.length);
                assertEquals(value.length() - (value.endsWith("км") ? 2 : 1), text.getSpanStart(spans[0]));
                assertEquals(value.length(), text.getSpanEnd(spans[0]));
                TextPaint paint = new TextPaint();
                paint.setTextSize(40f);
                spans[0].updateMeasureState(paint);
                assertEquals(28f, paint.getTextSize(), .01f);
                assertEquals(0, paint.baselineShift);
            }
        }
        for (String value : new String[]{"", "150", "дом", "км", "1 км/ч", "25 mi", "мимо"})
            assertFalse(HudManeuverDistance.format(value, true) instanceof Spanned);
    }

    @Test public void oneMetricSeparatorForBothCardsWithoutTouchingTheRouteLabel() {
        for (boolean hud : new boolean[]{true, false}) {
            for (String separator : new String[]{"", " ", "   ", "\u00a0", "\u202f", "\u2009"}) {
                assertEquals("300\u202fм", HudManeuverDistance.card("300" + separator + "м", true, hud).toString());
                assertEquals("1,5\u202fкм", HudManeuverDistance.card("1,5" + separator + "км", true, hud).toString());
            }
            assertEquals("1\nкм", HudManeuverDistance.card("1\nкм", false, hud).toString());
            assertEquals("7 км/ч", HudManeuverDistance.card("7 км/ч", true, hud).toString());
        }
    }

    private static StockManeuverCardState frame(boolean withLanes) throws Exception {
        JSONArray lanes = new JSONArray();
        for (int i = 0; withLanes && i < 4; i++) {
            lanes.put(new JSONObject().put("secondary", new JSONArray()).put("highlighted", "lane")
                    .put("width", 36).put("height", 40).put("left", i == 0 ? 0 : -8).put("right", 0));
        }
        JSONObject main = new JSONObject().put("distance", "1,5").put("unit", "км")
                .put("image", "turn_back_left").put("imageVisible", !withLanes).put("lanes", lanes);
        JSONObject aux = withLanes ? new JSONObject().put("kind", "NEXT_UPCOMING_LANES")
                .put("prefix", "Затем").put("lanes", lanes) : new JSONObject();
        return StockManeuverCardState.parse(new JSONObject().put("schema", 1).put("visible", true)
                .put("routeEpoch", 1).put("source", "route_factory").put("generation", 2)
                .put("revision", 3).put("package", "ru.yandex.yandexnavi").put("main", main)
                .put("auxiliary", aux).toString(), 1, true);
    }

    private static RectF measure(StockManeuverCardState frame, JSONObject options, boolean hud) {
        StockManeuverCardState state = hud ? frame.forHudCard() : frame;
        RectF result = new RectF();
        ManeuverCardAutoSizer.resolve(new RectF(5, 12, 500, 200), 300, options,
                1, 1, new TextPaint(), Typeface.DEFAULT, 34,
                new ManeuverCardAutoSizer.Content(state.distance, "", Collections.emptyList(),
                        state.displayAuxiliaryText, true, false, state, 600), result, hud);
        return result;
    }

    @Test public void fixedAndAutoSizedHudKeepTheSameArrowInAllFourLayouts() throws Exception {
        StockManeuverCardState before = frame(false), during = frame(true);
        for (String position : new String[]{"LEFT", "RIGHT", "TOP", "BOTTOM"}) {
            JSONObject options = new JSONObject().put("autoHeight", true).put("autoWidth", true)
                    .put("arrowLayout", position);
            RectF bounds = measure(before, options, true);
            assertEquals(bounds, measure(during, options, true));
            assertEquals(5f, bounds.left, 0f);
            assertEquals(12f, bounds.top, 0f);
            assertTrue(bounds.height() < measure(during, options, false).height());
            for (float width : new float[]{100, 120, 220, bounds.width() - 12}) {
                StockManeuverCardRenderer.CardPlan one = new StockManeuverCardRenderer.CardPlan(
                        before, options, width, 160, 1, 1, 34, 600, true);
                StockManeuverCardRenderer.CardPlan many = new StockManeuverCardRenderer.CardPlan(
                        during, options, width, 160, 1, 1, 34, 600, true);
                assertEquals(42.5f, one.iconSize, .01f);
                assertEquals(one.iconWidth, many.iconWidth, 0f);
                assertEquals(one.rows.main, many.rows.main, 0f);
                assertEquals(one.rows.verticalIcon, many.rows.verticalIcon, 0f);
                assertEquals(0f, many.rows.auxiliary, 0f);
                assertTrue(many.distance instanceof Spanned);
                StockManeuverCardRenderer.CardPlan cluster = new StockManeuverCardRenderer.CardPlan(
                        during, options, width, 160, 1, 1, 34, 600);
                assertTrue(cluster.rows.auxiliary > 0);
                assertEquals("1,5\u202fкм", cluster.distance);
                assertEquals(cluster.distance.toString(), many.distance.toString());
            }
        }
    }

    @Test public void styledWidthIsUsedForAutoSizingAndForRendering() throws Exception {
        JSONObject options = new JSONObject().put("autoWidth", true).put("autoHeight", true)
                .put("arrowAreaPercent", 60);
        StockManeuverCardState frame = frame(false);
        RectF bounds = measure(frame, options, true);
        assertTrue(bounds.width() < measure(frame, options, false).width());
        StockManeuverCardRenderer.CardPlan plan = new StockManeuverCardRenderer.CardPlan(
                frame, options, bounds.width() - 12, bounds.height() - 12, 1, 1, 34, 600, true);
        TextPaint paint = new TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(StockManeuverCardRenderer.face(600));
        paint.setTextSize(34);
        float styled = HudManeuverDistance.width(paint, plan.distance);
        assertTrue(styled < paint.measureText(frame.distance));
        assertTrue(styled <= bounds.width() - 12 - plan.arrowGap - plan.iconWidth + .01f);
    }

    // Compare the actual first row from both renderers. A fixed slot isolates unit typography.
    private static int[] paintedHeight(ManeuverCardDiagnostics.Target target) throws Exception {
        Bitmap image = Bitmap.createBitmap(400, 180, Bitmap.Config.ARGB_8888);
        JSONObject options = new JSONObject().put("distanceFontSizeSp", 48)
                .put("arrowAreaPercent", 20).put("sourceSignColor", Color.RED)
                .put("showDirection", false).put("showRoadBadge", false);
        new StockManeuverCardRenderer(RuntimeEnvironment.getApplication(), target, true).draw(
                new Canvas(image), StockManeuverCardRenderer.EDITOR_PREVIEW, new RectF(0, 0, 400, 180),
                options, 1, 48, 600, Color.WHITE, Color.WHITE);
        TextPaint paint = new TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(StockManeuverCardRenderer.face(600));
        paint.setTextSize(48);
        int start = image.getWidth();
        for (int y = 0; y < 60; y++)
            for (int x = 0; x < start; x++) {
                int color = image.getPixel(x, y);
                if (Color.alpha(color) >= 32 && Color.green(color) > 128) start = x;
            }
        assertTrue(start < image.getWidth());
        int boundary = start + Math.round(paint.measureText("350") + paint.measureText("\u202f") / 2);
        int[] top = {60, 60}, bottom = {-1, -1};
        for (int y = 0; y < 60; y++) {
            for (int x = start; x < 400; x++) {
                if (Color.alpha(image.getPixel(x, y)) < 32) continue;
                int part = x < boundary ? 0 : 1;
                top[part] = Math.min(top[part], y);
                bottom[part] = Math.max(bottom[part], y);
            }
        }
        image.recycle();
        return new int[]{bottom[0] - top[0] + 1, bottom[1] - top[1] + 1, bottom[1]};
    }

    @Test public void actualPixelsKeepLargeDigitsAndSmallerUnitOnSameLine() throws Exception {
        int[] hud = paintedHeight(ManeuverCardDiagnostics.Target.HUD);
        int[] original = paintedHeight(ManeuverCardDiagnostics.Target.CLUSTER);
        assertTrue(hud[0] > 20 && hud[1] > 0);
        assertEquals(original[0], hud[0]);
        assertTrue(hud[1] < original[1]);
        assertEquals(original[2], hud[2], 2);
    }
}
