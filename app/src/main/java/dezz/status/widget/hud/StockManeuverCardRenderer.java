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
import dezz.status.widget.diagnostics.DiagnosticJournal;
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
    private long layoutGeneration = -1, layoutAt;
    private float lastLeft, lastTop, lastRight, lastBottom;
    private int lastGap, lastArrowGap;
    private boolean lastSeparate;

    /** Report fitted edges only on changes. No labels, artwork, destinations or per-frame strings. */
    public void recordInsets(ManeuverCardInsets fitted, JSONObject options) {
        long generation = DiagnosticJournal.recordingGeneration();
        if (generation < 0) return;
        boolean separate = options.optBoolean(ManeuverCardInsets.SEPARATE, false);
        int gap = options.optInt("textRowGapPx", 2);
        int arrowGap = options.optInt("arrowTextGapPx", 6);
        if (generation == layoutGeneration) {
            if (lastLeft == fitted.left && lastTop == fitted.top && lastRight == fitted.right
                    && lastBottom == fitted.bottom && lastGap == gap && lastArrowGap == arrowGap && lastSeparate == separate) return;
            if (android.os.SystemClock.elapsedRealtime() - layoutAt < 5000L) return;
        }
        lastLeft = fitted.left;
        lastTop = fitted.top;
        lastRight = fitted.right;
        lastBottom = fitted.bottom;
        lastGap = gap;
        lastArrowGap = arrowGap;
        lastSeparate = separate;
        layoutAt = android.os.SystemClock.elapsedRealtime();
        layoutGeneration = generation;
        DiagnosticJournal.infoAsync("maneuver-insets", "target=" + target + ", editor=" + editor
                + ", separate=" + separate + ", left_px=" + fitted.left + ", top_px=" + fitted.top
                + ", right_px=" + fitted.right + ", bottom_px=" + fitted.bottom
                + ", configured_gap_px=" + gap + ", arrow_gap_px=" + arrowGap
                + ", metric_spacing=narrow_nbsp, physical_pixels=unverified");
    }
    private final android.graphics.Rect ink = new android.graphics.Rect();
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
        drawMain(canvas, state, bounds, alpha, null, null, false, null);
    }
    private void drawMain(Canvas canvas, StockManeuverCardState state, RectF bounds,
                          int alpha, Integer signColor, Integer textColor, boolean atStart, RectF visible) {
        if (!available(state)) return;
        if (editor && state == EDITOR_PREVIEW) {
            label(canvas, "↱", bounds, signColor == null ? Color.WHITE : signColor,
                    alpha, bounds.height(), 600, 1, atStart ? Layout.Alignment.ALIGN_NORMAL
                            : visible != null ? Layout.Alignment.ALIGN_OPPOSITE : Layout.Alignment.ALIGN_CENTER);
            if (visible != null) {
                text.getTextBounds("↱", 0, 1, ink);
                if (!ink.isEmpty()) {
                    if (atStart) visible.right = Math.min(bounds.right, bounds.left + ink.width());
                    else visible.left = Math.max(bounds.left, bounds.right - text.measureText("↱") + ink.left);
                }
            }
        } else if (!state.lanes.isEmpty()) resources.drawLanes(canvas, state.lanes, bounds, alpha, signColor);
        else if (state.imageVisible) {
            if (visible != null && state.via.isEmpty()) {
                resources.drawCardEdge(canvas, state.image, bounds, alpha, signColor, !atStart, visible);
            } else if (atStart) bounds = resources.drawCardStart(canvas, state.image, bounds, alpha, signColor);
            else resources.drawTinted(canvas, state.image, bounds, alpha, signColor, true);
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
        boolean allowRoad = !hud || Color.alpha(detailColor) > 0;
        long key = 31 * planKey(state, options, bounds, px, scale, fontSize, weight)
                + (allowRoad ? 1 : 0);
        if (lastPlan == null || key != lastPlanKey || !state.distance.equals(lastPlan.rawDistance)) {
            lastPlan = new CardPlan(state, options, bounds.width(), bounds.height(),
                    px, scale, fontSize, weight, hud, allowRoad);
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
        boolean signColorRisk = false;
        try {
            clipVisible = canvas.clipRect(bounds);
            boolean right = "RIGHT".equals(plan.layout);
            if (!icon.isEmpty()) {
                // The percentage is a limit on the source artwork. The unused part
                // of its slot must not be inserted between the arrow and the number.
                RectF visible = plan.vertical ? null : new RectF(icon);
                drawMain(canvas, state, icon, alpha, signTint, textTint, !right && !plan.vertical, visible);
                if (visible != null) {
                    if (right) distance.right = visible.left - plan.arrowGap;
                    else distance.left = visible.right + plan.arrowGap;
                }
            }
            labelFixed(canvas, plan.distance, distance,
                    color, alpha, options.optInt("distanceFontSizeSp", fontSize) * scale,
                    Math.max(600, weight), maxLines(options, "distanceSingleLine"),
                    right ? Layout.Alignment.ALIGN_OPPOSITE : Layout.Alignment.ALIGN_NORMAL);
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
                signColorRisk |= drawSigns(canvas, plan.signs.items, plan.signs,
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
                signColorRisk |= drawSigns(canvas, plan.followingSigns.items, plan.followingSigns,
                        new RectF(bounds.left, y, bounds.right, y + rows.following),
                        options, scale, fontSize, weight, alpha);
            }
        } finally { canvas.restoreToCount(saved); }
        ManeuverCardDiagnostics.drawn(target, state, clipVisible, alpha > 0, editor,
                options.optBoolean("autoHeight", false), options.optBoolean("showDirection", true),
                options.optBoolean("showRoadBadge", true), Color.alpha(detailColor) > 0,
                signColorRisk || (options.optBoolean("showRoadBadge", true)
                        && (plan.signs.items.size() < state.signs.size()
                        || plan.followingSigns.items.size() < state.followingSigns.size())),
                plan.signs.constrained || plan.followingSigns.constrained,
                plan.signs.rows.length, plan.followingSigns.rows.length, bounds.width(), bounds.height(),
                rows.main, rows.road, rows.signs, rows.auxiliary, rows.following, rows.gap);
    }
    private boolean drawSigns(Canvas canvas, List<StockManeuverCardState.Sign> signs, BadgePlan plan, RectF bounds,
                           JSONObject options, float scale, int size, int weight, int alpha) {
        if (bounds.isEmpty()) return false;
        boolean colorRisk = false;
        float font = options.optInt("roadBadgeFontSizeSp", Math.max(8, size / 2)) * scale;
        float x = bounds.left, y = bounds.top;
        float ratio = Math.min(1f, bounds.height() / Math.max(1f, plan.block.height(wrappedGap)));
        for (int i = 0; i < signs.size(); i++) {
            int line = plan.line[i];
            if (i > 0 && line != plan.line[i - 1]) {
                x = bounds.left;
                y += (plan.rows[line - 1].height(wrappedGap) + wrappedGap) * ratio;
            }
            StockManeuverCardState.Sign sign = signs.get(i);
            boolean first = i == 0 || line != plan.line[i - 1];
            float padding = plan.padding(i);
            int background = optionColor(options, "sourceBadgeColor", sign.background);
            int textColor = optionColor(options, "sourceTextColor", sign.color);
            Integer signColor = optionalColor(options, "sourceSignColor");
            int ink = sign.image.isEmpty() ? textColor : (signColor == null ? sign.color : signColor);
            colorRisk |= Color.alpha(ink) == 0
                    || (Color.alpha(background) == 255 && (ink & 0xFFFFFF) == (background & 0xFFFFFF));
            float width = plan.widths[i];
            RectF box = new RectF(x, y, Math.min(bounds.right, x + width),
                    Math.min(bounds.bottom, y + plan.rows[line].height(wrappedGap) * ratio));
            if (box.isEmpty()) continue;
            paint.setColor((background & 0xFFFFFF) | Math.round(Color.alpha(background) * alpha / 255f) << 24);
            canvas.drawRoundRect(box, Math.min(5 * scale, bounds.height() / 5), Math.min(5 * scale, bounds.height() / 5), paint);
            if (!sign.image.isEmpty()) {
                if (signColor == null) resources.draw(canvas, sign.image, box, alpha, sign.color, true);
                else resources.drawTinted(canvas, sign.image, box, alpha, signColor, true);
            }
            else labelFixed(canvas, sign.text,
                    new RectF(first ? box.left : box.left + padding, box.top,
                            box.right - (first ? 2 * padding : padding), box.bottom),
                    textColor, alpha, font, weight,
                    maxLines(options, "roadBadgeSingleLine"),
                    first ? Layout.Alignment.ALIGN_NORMAL : Layout.Alignment.ALIGN_CENTER);
            x += width + plan.gap;
        }
        return colorRisk;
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
        canvas.clipRect(bounds); canvas.translate(textStart(bounds.left, layout, alignment, value), bounds.centerY() - layout.getHeight() / 2f);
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
        canvas.translate(textStart(bounds.left, layout, alignment, displayed), bounds.centerY() - layout.getHeight() / 2f);
        layout.draw(canvas);
        canvas.restoreToCount(save);
    }
    /** StaticLayout starts at the advance box. Align visible ink for plain LTR captions.
     * Preserve shaped/spanned labels and the paragraph direction of RTL text. */
    private float textStart(float x, StaticLayout layout, Layout.Alignment alignment, CharSequence content) {
        if (alignment != Layout.Alignment.ALIGN_NORMAL || layout.getLineCount() != 1
                || layout.getParagraphDirection(0) < 0) return x;
        if (!(content instanceof String) && (content.length() == 0
                || !Character.isDigit(content.charAt(0)))) return x;
        String value = content.toString();
        if (value.isEmpty() || Character.isWhitespace(value.charAt(0))) return x;
        text.getTextBounds(value, 0, Character.charCount(value.codePointAt(0)), ink);
        return ink.isEmpty() ? x : x - Math.max(0, ink.left);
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
        return signKey(signKey(key, state.signs), state.followingSigns);
    }

    // A plan retains the visible sign objects used for drawing, including image and paint.
    private static long signKey(long key, List<StockManeuverCardState.Sign> signs) {
        key = key * 31 + signs.size();
        for (StockManeuverCardState.Sign sign : signs) {
            key = key * 31 + sign.text.hashCode();
            key = key * 31 + sign.image.hashCode();
            key = key * 31 + sign.color;
            key = key * 31 + sign.background;
        }
        return key;
    }

    /** Honor explicit transparent foregrounds without leaving an empty badge or line. */
    static List<StockManeuverCardState.Sign> visibleSigns(List<StockManeuverCardState.Sign> source,
                                                          JSONObject options) {
        if (source.isEmpty() || !options.optBoolean("showRoadBadge", true)) {
            return java.util.Collections.emptyList();
        }
        Integer text = optionalColor(options, "sourceTextColor");
        Integer icon = optionalColor(options, "sourceSignColor");
        java.util.ArrayList<StockManeuverCardState.Sign> filtered = null;
        for (int i = 0; i < source.size(); i++) {
            StockManeuverCardState.Sign sign = source.get(i);
            Integer tint = sign.image.isEmpty() ? text : icon;
            if (Color.alpha(tint == null ? sign.color : tint) == 0) {
                if (filtered == null) filtered = new java.util.ArrayList<>(source.subList(0, i));
            } else if (filtered != null) {
                filtered.add(sign);
            }
        }
        return filtered == null ? source : filtered;
    }

    /** Measure and draw each road label at the same width, including mixed icon/text rows. */
    static final class BadgePlan {
        final List<StockManeuverCardState.Sign> items;
        final Block block;
        final Block[] rows;
        final int[] line;
        final float[] widths;
        final float gap, maxPadding;
        final boolean constrained;

        BadgePlan(TextPaint paint, List<StockManeuverCardState.Sign> signs, float width,
                  float size, float px, int lines) {
            this(paint, signs, width, size, px, lines, false);
        }

        BadgePlan(TextPaint paint, List<StockManeuverCardState.Sign> signs, float width,
                  float size, float px, int lines, boolean reflow) {
            items = signs;
            maxPadding = 3 * px;
            widths = new float[signs.size()];
            line = new int[signs.size()];
            paint.setTextSize(size);
            float total = 0;
            for (int i = 0; i < signs.size(); i++) {
                widths[i] = naturalWidth(paint, signs.get(i), size, maxPadding);
                total += widths[i];
            }
            float space = Math.min(3 * px, width / Math.max(1, signs.size() * 4));
            int spaces = Math.max(0, signs.size() - 1);
            gap = total + space * spaces <= width || (reflow && total > width) ? space : 0;
            float factor = reflow ? 1 : Math.min(1, Math.max(0, width - gap * spaces) / Math.max(1, total));
            // Preserve whole signs and their order. The line limit applies to text inside
            // one sign, independently from the number of sign rows on an auto-height card.
            float used = 0;
            int row = 0;
            boolean clipped = factor < 1;
            for (int i = 0; i < signs.size(); i++) {
                if (reflow && i > 0 && used + gap + widths[i] > width) {
                    row++;
                    used = 0;
                }
                line[i] = row;
                clipped |= widths[i] > width;
                widths[i] = Math.min(width, widths[i] * factor);
                used += (used == 0 ? 0 : gap) + widths[i];
            }
            constrained = clipped;
            rows = new Block[signs.isEmpty() ? 0 : row + 1];
            for (int i = 0; i < rows.length; i++) rows[i] = new Block(0);
            for (int i = 0; i < signs.size(); i++) {
                StockManeuverCardState.Sign sign = signs.get(i);
                Block badge = rows[line[i]];
                if (sign.image.isEmpty()) {
                    measureLabel(badge, paint, sign.text, widths[i] - 2 * padding(i), size, lines);
                } else {
                    badge.fixed = Math.max(badge.fixed, size * 1.25f);
                }
            }
            block = rows.length == 0 ? new Block(0) : rows.length == 1 ? rows[0] : new Block(rows);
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
            this(state, options, width, height, px, textScale, font, weight, hud, true);
        }

        CardPlan(StockManeuverCardState state, JSONObject options, float width, float height,
                 float px, float textScale, int font, int weight, boolean hud, boolean allowRoad) {
            if (hud) state = state.forHudCard();
            rawDistance = state.distance;
            distance = HudManeuverDistance.card(rawDistance,
                    options.optBoolean("distanceSingleLine", true), hud);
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
                    : Math.min(clamp(options.optInt("arrowTextGapPx", 6), 0, 80) * px, Math.max(0, free - reserve));
            iconWidth = state.distanceOnly ? 0 : state.distance.isEmpty() ? width
                    : Math.min(width * fraction, Math.max(reserve, free - horizontalGap));
            float distanceWidth = vertical ? width : width - iconWidth - horizontalGap;
            Block primary = new Block(vertical ? 0 : Math.min(iconSize, iconWidth));
            measureLabel(primary, measure, distance, distanceWidth, size,
                    maxLines(options, "distanceSingleLine"));
            measure.setTypeface(face(weight));
            Block road = new Block(0);
            if (allowRoad && options.optBoolean("showDirection", true)) {
                measureLabel(road, measure, state.nextRoad, width, directionSize,
                        maxLines(options, "directionSingleLine"));
            }
            int lines = maxLines(options, "roadBadgeSingleLine");
            List<StockManeuverCardState.Sign> current = visibleSigns(state.signs, options);
            List<StockManeuverCardState.Sign> following = visibleSigns(state.followingSigns, options);
            boolean reflow = options.optBoolean("autoHeight", false);
            BadgePlan badges = new BadgePlan(measure, current, width, badgeSize, px, lines, reflow);
            BadgePlan next = new BadgePlan(measure, following, width, badgeSize, px, lines, reflow);
            boolean lanes = !state.auxiliaryLanes.isEmpty();
            auxIconSize = state.auxiliaryImage.isEmpty() && !lanes ? 0f
                    : Math.min(width * .3f, auxSize * 1.25f);
            float auxWidth = lanes ? width * .28f : width - (auxIconSize > 0 ? auxIconSize + inlineGap : 0);
            Block extra = new Block(auxIconSize);
            measureLabel(extra, measure, state.displayAuxiliaryText, auxWidth, auxSize,
                    maxLines(options, "auxiliarySingleLine"));
            // Do not sacrifice the primary arrow or the distance for extra rows when
            // the display is too short. Both measurement and drawing use the same limit.
            float minimum = (vertical ? iconSize : 0) + primary.height(0) + road.height(0)
                    + badges.block.height(0) + extra.height(0) + next.block.height(0);
            if (minimum > height + .01f && (badges.rows.length > 1 || next.rows.length > 1)) {
                badges = new BadgePlan(measure, current, width, badgeSize, px, lines);
                next = new BadgePlan(measure, following, width, badgeSize, px, lines);
            }
            signs = badges;
            followingSigns = next;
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
