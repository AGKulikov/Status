/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.hud;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import org.json.JSONObject;
import java.util.List;
import dezz.status.widget.hud.ManeuverCardSpacing.Block;
import dezz.status.widget.navigation.StockManeuverCardState;
import dezz.status.widget.navigation.StockManeuverResources;
import dezz.status.widget.navigation.ManeuverCardDiagnostics;

/** Shared native-resource card content for HUD and instrument surfaces. */
public final class StockManeuverCardRenderer {
    // Kept local to the two settings previews. No synthetic frame enters the navigation bridge.
    public static final StockManeuverCardState EDITOR_PREVIEW = StockManeuverCardState.parse(
            """
            {"schema":1,"routeEpoch":1,"generation":1,"revision":1,"visible":true,
             "package":"ru.yandex.yandexnavi","main":{"imageVisible":true,"image":"preview",
             "distance":"350 м","nextRoad":"Ленинградское шоссе · Санкт-Петербург"},
             "signs":[{"kind":"Road","text":"М-11","bg":-15359158,"color":-1},
                      {"kind":"Exit","text":"съезд 72","bg":-15435521,"color":-1}],
             "auxiliary":{"kind":"NEXT_UPCOMING_MANEUVER","text":"налево · 500 м","image":"preview"}}
            """,
            1, true);
    private CardPlan lastPlan;
    private long lastPlanKey;
    private float wrappedGap;

    private final StockManeuverResources resources;
    private final ManeuverCardDiagnostics.Target target;
    private final boolean editor;
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    public StockManeuverCardRenderer(Context context) { this(context, ManeuverCardDiagnostics.Target.HUD, false); }
    public StockManeuverCardRenderer(Context context, ManeuverCardDiagnostics.Target target, boolean editor) {
        resources = new StockManeuverResources(context);
        this.target = target;
        this.editor = editor;
    }
    public boolean available(StockManeuverCardState state) {
        if (state == EDITOR_PREVIEW && state != StockManeuverCardState.HIDDEN) return editor;
        StockManeuverResources.Availability availability = !state.visible
                ? StockManeuverResources.Availability.HIDDEN : !state.hasMain()
                ? StockManeuverResources.Availability.NO_MAIN : resources.availability(state);
        ManeuverCardDiagnostics.resources(target, state, availability, editor);
        return availability == StockManeuverResources.Availability.READY;
    }
    public void drawMain(Canvas canvas, StockManeuverCardState state, RectF bounds, int alpha) {
        drawMain(canvas, state, bounds, alpha, null, null);
    }
    private void drawMain(Canvas canvas, StockManeuverCardState state, RectF bounds,
                          int alpha, Integer signColor, Integer textColor) {
        if (!available(state)) return;
        if (editor && state == EDITOR_PREVIEW) {
            label(canvas, "↱", bounds, signColor == null ? Color.WHITE : signColor,
                    alpha, bounds.height(), 600, 1, Layout.Alignment.ALIGN_CENTER);
        } else if (!state.lanes.isEmpty()) resources.drawLanes(canvas, state.lanes, bounds, alpha, signColor);
        else if (state.imageVisible) {
            resources.drawTinted(canvas, state.image, bounds, alpha, signColor, true);
            if (!state.via.isEmpty()) label(canvas, state.via, bounds, textColor == null ? Color.WHITE : textColor,
                    alpha, bounds.height() * .36f, 600, 1, Layout.Alignment.ALIGN_CENTER);
        }
    }
    public void draw(Canvas canvas, StockManeuverCardState state, RectF bounds,
                     JSONObject options, float scale, int fontSize, int weight, int color, int detailColor) {
        boolean hud = target == ManeuverCardDiagnostics.Target.HUD;
        if (hud) state = state.forHudCard();
        if (!available(state)) return;
        if (bounds.isEmpty()) {
            ManeuverCardDiagnostics.emptyBounds(target, state, editor);
            return;
        }
        Integer signTint = optionalColor(options, "sourceSignColor");
        Integer textTint = optionalColor(options, "sourceTextColor");
        int alpha = Color.alpha(color);
        color |= 0xFF000000;
        float px = target == ManeuverCardDiagnostics.Target.CLUSTER ? 1f : scale;
        long key = planKey(state, options, bounds, px, scale, fontSize, weight);
        if (lastPlan == null || key != lastPlanKey || !state.distance.equals(lastPlan.rawDistance)) {
            lastPlan = new CardPlan(state, options, bounds.width(), bounds.height(),
                    px, scale, fontSize, weight, hud);
            lastPlanKey = key;
        }
        CardPlan plan = lastPlan;
        ManeuverCardSpacing.Rows rows = plan.rows;
        float gap = rows.gap;
        wrappedGap = rows.gap;
        RectF main = new RectF(bounds.left, bounds.top, bounds.right, bounds.top + rows.main);
        RectF icon = new RectF(main), distance = new RectF(main);
        if (plan.vertical) {
            float iconHeight = rows.verticalIcon;
            if (plan.layout.equals("TOP")) {
                icon.bottom = main.top + iconHeight;
                distance.top = Math.min(main.bottom, icon.bottom + plan.arrowGap);
            } else {
                icon.top = main.bottom - iconHeight;
                distance.bottom = Math.max(main.top, icon.top - plan.arrowGap);
            }
        } else {
            if (plan.layout.equals("RIGHT")) {
                icon.left = main.right - plan.iconWidth;
                distance.right = icon.left - plan.arrowGap;
            } else {
                icon.right = main.left + plan.iconWidth;
                distance.left = icon.right + plan.arrowGap;
            }
            float height = Math.min(plan.iconSize, icon.height());
            float top = icon.centerY() - height / 2;
            icon.top = top;
            icon.bottom = top + height;
        }
        int saved = canvas.save();
        boolean clipVisible;
        try {
            clipVisible = canvas.clipRect(bounds);
            if (!icon.isEmpty()) drawMain(canvas, state, icon, alpha, signTint, textTint);
            labelFixed(canvas, plan.distance, distance,
                    color, alpha, options.optInt("distanceFontSizeSp", fontSize) * scale,
                    Math.max(600, weight), maxLines(options, "distanceSingleLine"),
                    Layout.Alignment.ALIGN_NORMAL);
            float y = main.bottom + gap;
            if (rows.road > 0) {
                RectF row = new RectF(bounds.left, y, bounds.right, y + rows.road);
                labelFixed(canvas, state.nextRoad, row, detailColor, 255,
                        options.optInt("directionFontSizeSp", Math.max(8, fontSize / 2)) * scale,
                        weight, maxLines(options, "directionSingleLine"),
                        Layout.Alignment.ALIGN_NORMAL);
                y += rows.road + gap;
            }
            if (rows.signs > 0) {
                drawSigns(canvas, state.signs, plan.signs,
                        new RectF(bounds.left, y, bounds.right, y + rows.signs),
                        options, scale, fontSize, weight, alpha);
                y += rows.signs + gap;
            }
            if (rows.auxiliary > 0) {
                RectF row = new RectF(bounds.left, y, bounds.right, y + rows.auxiliary);
                paint.setStyle(Paint.Style.FILL);
                int background = optionColor(options, "auxiliaryColor",
                        optionColor(options, "maneuverAuxiliaryColor", 0xE60B4DB5));
                int auxiliaryTextColor = optionColor(options, "auxiliaryTextColor",
                        optionColor(options, "maneuverAuxiliaryTextColor", color));
                paint.setColor((background & 0xFFFFFF) | Math.round(Color.alpha(background) * alpha / 255f) << 24);
                canvas.drawRoundRect(row, Math.min(7 * scale, row.height() / 4), Math.min(7 * scale, row.height() / 4), paint);
                RectF content = row;
                if (!state.auxiliaryLanes.isEmpty()) {
                    if (!state.displayAuxiliaryText.isEmpty()) {
                        float prefixWidth = content.width() * .28f;
                        RectF prefix = new RectF(content.left, content.top,
                                content.left + prefixWidth, content.bottom);
                        labelFixed(canvas, state.displayAuxiliaryText, prefix, auxiliaryTextColor, alpha,
                                options.optInt("auxiliaryFontSizeSp", Math.max(8, fontSize / 2))
                                * scale, weight, maxLines(options, "auxiliarySingleLine"),
                                Layout.Alignment.ALIGN_NORMAL);
                        content.left = Math.min(content.right, prefix.right + plan.inlineGap);
                    }
                    resources.drawLanes(canvas, state.auxiliaryLanes, content, alpha, signTint);
                } else {
                    if (!state.auxiliaryImage.isEmpty()) {
                        float side = Math.min(plan.auxIconSize, content.height());
                        RectF smallIcon = new RectF(content.left, content.top, content.left + side, content.bottom);
                        if (editor && state == EDITOR_PREVIEW)
                            label(canvas, "↰", smallIcon, auxiliaryTextColor, alpha, side,
                                    600, 1, Layout.Alignment.ALIGN_CENTER);
                        else resources.drawTinted(canvas, state.auxiliaryImage, smallIcon, alpha, signTint, true);
                        content.left += side + plan.inlineGap;
                    }
                    labelFixed(canvas, state.displayAuxiliaryText, content, auxiliaryTextColor, alpha,
                            options.optInt("auxiliaryFontSizeSp", Math.max(8, fontSize / 2))
                                    * scale, weight,
                            maxLines(options, "auxiliarySingleLine"),
                            Layout.Alignment.ALIGN_NORMAL);
                }
                y += rows.auxiliary + gap;
            }
            if (rows.following > 0) {
                drawSigns(canvas, state.followingSigns, plan.followingSigns,
                        new RectF(bounds.left, y, bounds.right, y + rows.following),
                        options, scale, fontSize, weight, alpha);
            }
        } finally { canvas.restoreToCount(saved); }
        ManeuverCardDiagnostics.drawn(target, state, clipVisible, alpha > 0, editor);
    }
    private void drawSigns(Canvas canvas, List<StockManeuverCardState.Sign> signs, BadgePlan plan, RectF bounds,
                           JSONObject options, float scale, int size, int weight, int alpha) {
        if (bounds.isEmpty()) return;
        float font = options.optInt("roadBadgeFontSizeSp", Math.max(8, size / 2)) * scale;
        float x = bounds.left;
        for (int i = 0; i < signs.size(); i++) {
            StockManeuverCardState.Sign sign = signs.get(i);
            float padding = plan.padding(i);
            int background = optionColor(options, "sourceBadgeColor", sign.background);
            int textColor = optionColor(options, "sourceTextColor", sign.color);
            Integer signColor = optionalColor(options, "sourceSignColor");
            float width = plan.widths[i];
            RectF box = new RectF(x, bounds.top, x + width, bounds.bottom);
            paint.setColor((background & 0xFFFFFF) | Math.round(Color.alpha(background) * alpha / 255f) << 24);
            canvas.drawRoundRect(box, Math.min(5 * scale, bounds.height() / 5), Math.min(5 * scale, bounds.height() / 5), paint);
            if (!sign.image.isEmpty()) {
                if (signColor == null) resources.draw(canvas, sign.image, box, alpha, sign.color, true);
                else resources.drawTinted(canvas, sign.image, box, alpha, signColor, true);
            }
            else labelFixed(canvas, sign.text,
                    new RectF(box.left + padding, box.top,
                            box.right - padding, box.bottom),
                    textColor, alpha, font, weight,
                    maxLines(options, "roadBadgeSingleLine"),
                    Layout.Alignment.ALIGN_CENTER);
            x += width + plan.gap;
        }
    }
    private void label(Canvas canvas, String value, RectF bounds, int color, int alpha,
                       float size, int weight, int lines, Layout.Alignment alignment) {
        if (value.isEmpty() || bounds.width() < 1 || bounds.height() < 1) return;
        text.setTypeface(Typeface.create(Typeface.create("sans-serif", Typeface.NORMAL), clamp(weight, 100, 900), false));
        text.setColor((color & 0xFFFFFF) | Math.round(Color.alpha(color) * alpha / 255f) << 24);
        text.setTextSize(Math.max(1, Math.min(size, bounds.height() * .72f)));
        if (lines > 1 && text.measureText(value) > bounds.width())
            text.setTextSize(Math.max(1, Math.min(text.getTextSize(), bounds.height() * .45f)));
        else lines = 1;
        if (lines == 1 && text.measureText(value) > bounds.width()) text.setTextSize(Math.max(1, text.getTextSize() * bounds.width() / text.measureText(value)));
        StaticLayout layout = StaticLayout.Builder.obtain(value, 0, value.length(), text, Math.max(1, (int) bounds.width()))
                .setAlignment(alignment).setIncludePad(false).setMaxLines(lines).build();
        int save = canvas.save();
        canvas.clipRect(bounds); canvas.translate(bounds.left, bounds.centerY() - layout.getHeight() / 2f);
        layout.draw(canvas); canvas.restoreToCount(save);
    }

    /** Keeps the configured font size; constrained cards clip/ellipsize instead of shrinking text. */
    private void labelFixed(Canvas canvas, CharSequence value, RectF bounds, int color, int alpha,
                            float size, int weight, int lines, Layout.Alignment alignment) {
        if (value.length() == 0 || bounds.width() < 1 || bounds.height() < 1) return;
        text.setTypeface(face(weight));
        text.setColor((color & 0xFFFFFF)
                | Math.round(Color.alpha(color) * alpha / 255f) << 24);
        text.setTextSize(Math.max(1, size));
        int width = Math.max(1, (int) bounds.width());
        int maxLines = Math.max(1, lines);
        CharSequence normalized = maxLines == 1 && value instanceof String
                ? value.toString().replace('\n', ' ').replace('\r', ' ') : value;
        CharSequence displayed = normalized;
        if (maxLines == 1) {
            displayed = TextUtils.ellipsize(
                    normalized, text, width, TextUtils.TruncateAt.END);
        }
        StaticLayout layout = StaticLayout.Builder.obtain(displayed, 0, displayed.length(),
                        text, width)
                .setAlignment(alignment)
                .setIncludePad(false)
                .setLineSpacing(wrappedGap, 1f)
                .setMaxLines(maxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .setEllipsizedWidth(width)
                .build();
        int save = canvas.save();
        canvas.clipRect(bounds);
        canvas.translate(bounds.left, bounds.centerY() - layout.getHeight() / 2f);
        layout.draw(canvas);
        canvas.restoreToCount(save);
    }
    static Typeface face(int weight) {
        return Typeface.create(Typeface.DEFAULT, clamp(weight, 100, 900), false);
    }

    private static long planKey(StockManeuverCardState state, JSONObject options, RectF bounds,
                                float px, float scale, int fontSize, int weight) {
        long key = ManeuverCardAutoSizer.measurementOptionsFingerprint(options, fontSize);
        key = key * 31 + Float.floatToIntBits(bounds.width());
        key = key * 31 + Float.floatToIntBits(bounds.height());
        key = key * 31 + Float.floatToIntBits(px);
        key = key * 31 + Float.floatToIntBits(scale);
        key = key * 31 + weight;
        key = key * 31 + state.distance.hashCode();
        key = key * 31 + (state.distanceOnly ? 1 : 0);
        key = key * 31 + state.nextRoad.hashCode();
        key = key * 31 + state.displayAuxiliaryText.hashCode();
        key = key * 31 + (state.auxiliaryImage.isEmpty() ? 0 : 1);
        key = key * 31 + (state.auxiliaryLanes.isEmpty() ? 0 : 1);
        key = key * 31 + state.signs.size();
        for (StockManeuverCardState.Sign sign : state.signs) {
            key = key * 31 + sign.text.hashCode();
            key = key * 31 + (sign.image.isEmpty() ? 0 : 1);
        }
        key = key * 31 + state.followingSigns.size();
        for (StockManeuverCardState.Sign sign : state.followingSigns) {
            key = key * 31 + sign.text.hashCode();
            key = key * 31 + (sign.image.isEmpty() ? 0 : 1);
        }
        return key;
    }

    /** Measure and draw each road label at the same width, including mixed icon/text rows. */
    static final class BadgePlan {
        final Block block = new Block(0);
        final float[] widths;
        final float gap, maxPadding;

        BadgePlan(TextPaint paint, List<StockManeuverCardState.Sign> signs, float width,
                  float size, float px, int lines) {
            maxPadding = 3 * px;
            widths = new float[signs.size()];
            paint.setTextSize(size);
            float total = 0;
            for (int i = 0; i < signs.size(); i++) {
                widths[i] = naturalWidth(paint, signs.get(i), size, maxPadding);
                total += widths[i];
            }
            float space = Math.min(3 * px, width / Math.max(1, signs.size() * 4));
            int spaces = Math.max(0, signs.size() - 1);
            gap = total + space * spaces > width ? 0 : space;
            float factor = Math.min(1, Math.max(0, width - gap * spaces) / Math.max(1, total));
            for (int i = 0; i < signs.size(); i++) {
                widths[i] *= factor;
                StockManeuverCardState.Sign sign = signs.get(i);
                if (sign.image.isEmpty()) {
                    measureLabel(block, paint, sign.text, widths[i] - 2 * padding(i), size, lines);
                } else {
                    block.fixed = Math.max(block.fixed, size * 1.25f);
                }
            }
        }

        static float naturalWidth(TextPaint paint, StockManeuverCardState.Sign sign,
                                  float size, float padding) {
            return sign.image.isEmpty()
                    ? (float) Math.ceil(paint.measureText(sign.text)) + 2 * padding : size * 1.25f;
        }

        float padding(int index) {
            return Math.min(maxPadding, widths[index] / 3);
        }
    }

    /** One measurement path for auto-height, fixed geometry and both editors. */
    static final class CardPlan {
        final ManeuverCardSpacing.Rows rows;
        final float iconSize, iconWidth, arrowGap, inlineGap, auxIconSize;
        final BadgePlan signs, followingSigns;
        final String layout, rawDistance;
        final CharSequence distance;
        final boolean vertical;

        CardPlan(StockManeuverCardState state, JSONObject options, float width, float height,
                 float px, float textScale, int font, int weight) {
            this(state, options, width, height, px, textScale, font, weight, false);
        }

        CardPlan(StockManeuverCardState state, JSONObject options, float width, float height,
                 float px, float textScale, int font, int weight, boolean hud) {
            if (hud) state = state.forHudCard();
            rawDistance = state.distance;
            distance = hud ? HudManeuverDistance.format(rawDistance,
                    options.optBoolean("distanceSingleLine", true)) : rawDistance;
            TextPaint measure = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            float requestedGap = clamp(options.optInt("textRowGapPx", 2), 0, ManeuverCardSpacing.MAX_GAP) * px;
            inlineGap = Math.min(3f * px, width * .1f);
            layout = options.optString("arrowLayout", "LEFT");
            vertical = layout.equals("TOP") || layout.equals("BOTTOM");
            float fraction = clamp(options.optInt("arrowAreaPercent", 38), 10, 75) / 100f;
            float size = options.optInt("distanceFontSizeSp", font) * textScale;
            float directionSize = options.optInt("directionFontSizeSp", Math.max(8, font / 2)) * textScale;
            float badgeSize = options.optInt("roadBadgeFontSizeSp", Math.max(8, font / 2)) * textScale;
            float auxSize = options.optInt("auxiliaryFontSizeSp", Math.max(8, font / 2)) * textScale;
            iconSize = state.distanceOnly ? 0 : Math.min(width, Math.max(1f, size * 1.25f
                    * clamp(options.optInt("sourceIconScalePercent", 100), 25, 250) / 100f));
            measure.setTypeface(face(Math.max(600, weight)));
            measure.setTextSize(size);
            float textWidth = (float)Math.ceil(HudManeuverDistance.width(measure, distance));
            float reserve = Math.min(width * .25f, iconSize);
            float free = Math.max(0, width - textWidth);
            float horizontalGap = state.distanceOnly || state.distance.isEmpty() ? 0
                    : Math.min(4 * px, Math.max(0, free - reserve));
            iconWidth = state.distanceOnly ? 0 : state.distance.isEmpty() ? width
                    : Math.min(width * fraction, Math.max(reserve, free - horizontalGap));
            float distanceWidth = vertical ? width : width - iconWidth - horizontalGap;
            Block primary = new Block(vertical ? 0 : Math.min(iconSize, iconWidth));
            measureLabel(primary, measure, distance, distanceWidth, size,
                    maxLines(options, "distanceSingleLine"));
            measure.setTypeface(face(weight));
            Block road = new Block(0);
            if (options.optBoolean("showDirection", true)) {
                measureLabel(road, measure, state.nextRoad, width, directionSize,
                        maxLines(options, "directionSingleLine"));
            }
            boolean showSigns = options.optBoolean("showRoadBadge", true);
            int lines = maxLines(options, "roadBadgeSingleLine");
            signs = new BadgePlan(measure, showSigns ? state.signs : java.util.Collections.emptyList(),
                    width, badgeSize, px, lines);
            followingSigns = new BadgePlan(measure,
                    showSigns ? state.followingSigns : java.util.Collections.emptyList(),
                    width, badgeSize, px, lines);
            boolean lanes = !state.auxiliaryLanes.isEmpty();
            auxIconSize = state.auxiliaryImage.isEmpty() && !lanes ? 0f
                    : Math.min(width * .3f, auxSize * 1.25f);
            float auxWidth = lanes ? width * .28f : width - (auxIconSize > 0 ? auxIconSize + inlineGap : 0);
            Block extra = new Block(auxIconSize);
            measureLabel(extra, measure, state.displayAuxiliaryText, auxWidth, auxSize,
                    maxLines(options, "auxiliarySingleLine"));
            rows = new ManeuverCardSpacing.Rows(height, requestedGap, vertical ? iconSize : 0,
                    primary, road, signs.block, extra, followingSigns.block);
            arrowGap = vertical && !state.distanceOnly && !state.distance.isEmpty() ? rows.gap : horizontalGap;
        }
    }

    private static void measureLabel(Block block, TextPaint paint, CharSequence value, float width,
                                     float size, int lines) {
        if (value.length() == 0) return;
        paint.setTextSize(Math.max(1f, size));
        int w = Math.max(1, (int) width);
        if (lines == 1) {
            Paint.FontMetricsInt fm = paint.getFontMetricsInt();
            block.fixed = Math.max(block.fixed, Math.max(1, fm.descent - fm.ascent));
            return;
        }
        StaticLayout layout = StaticLayout.Builder.obtain(value, 0, value.length(), paint, w)
                .setIncludePad(false).setMaxLines(lines)
                .setEllipsize(TextUtils.TruncateAt.END).setEllipsizedWidth(w).build();
        if (layout.getLineCount() > 1) block.wrapped = Math.max(block.wrapped, layout.getHeight());
        else block.fixed = Math.max(block.fixed, layout.getHeight());
    }

    private static Integer optionalColor(JSONObject options, String key) {
        if (!options.has(key) || options.isNull(key)) return null;
        Object value = options.opt(key);
        if (value instanceof Number) return ((Number) value).intValue();
        try { return value instanceof String ? Color.parseColor((String) value) : null; }
        catch (IllegalArgumentException invalid) { return null; }
    }
    private static int optionColor(JSONObject options, String key, int fallback) {
        Object value = options.opt(key);
        if (value instanceof Number) return ((Number) value).intValue();
        try { return value instanceof String ? Color.parseColor((String) value) : fallback; }
        catch (IllegalArgumentException invalid) { return fallback; }
    }
    private static int maxLines(JSONObject options, String key) {
        return options.optBoolean(key, true) ? 1 : 2;
    }
    private static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }
}
