/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.hud;

import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import androidx.annotation.NonNull;

import org.json.JSONObject;

import java.util.List;
import dezz.status.widget.navigation.StockManeuverCardState;

/** Content measurement shared by the standalone blue maneuver cards on both displays. */
public final class ManeuverCardAutoSizer {
    private static final int MAX_WRAPPED_LINES = 2;
    private static final String[] MEASUREMENT_INTEGER_KEYS = {
            "paddingLeftPx", "paddingTopPx", "paddingRightPx", "paddingBottomPx",
            "textPaddingLeftPx", "textPaddingTopPx", "textPaddingRightPx",
            "textPaddingBottomPx", "textRowGapPx", "roadBadgePaddingHorizontalPx",
            "roadBadgePaddingVerticalPx", "arrowAreaPercent", "arrowTextGapPx",
            "distanceAreaPercent", "cardPaddingPx", "sourceIconScalePercent"
    };
    private static final int[] MEASUREMENT_INTEGER_DEFAULTS = {
            0, 0, 0, 0, 0, 0, 0, 0, 2, 5, 2, 38, 6, 56, ManeuverCardSpacing.DEFAULT_INSET, 100
    };

    /**
     * Cheap allocation-free key for every option consumed by {@link #resolve}. Keeping it next
     * to the measurement code prevents a newly configurable dimension from being omitted by one
     * renderer's cache.
     */
    public static long measurementOptionsFingerprint(@NonNull JSONObject options,
                                                     int fallbackFontSizeSp) {
        long result = 17L;
        result = mix(result, options.optBoolean("autoWidth", false) ? 1 : 0);
        result = mix(result, options.optBoolean("autoHeight", false) ? 1 : 0);
        result = mix(result, options.optBoolean("showDirection", true) ? 1 : 0);
        result = mix(result, options.optBoolean("showRoadBadge", true) ? 1 : 0);
        result = mix(result, options.optString("sourceTextColor", "").hashCode());
        result = mix(result, options.optString("sourceSignColor", "").hashCode());
        result = mix(result, options.optInt("distanceFontSizeSp", fallbackFontSizeSp));
        result = mix(result, options.optInt("directionFontSizeSp",
                Math.max(8, fallbackFontSizeSp / 2)));
        result = mix(result, options.optInt("roadBadgeFontSizeSp",
                Math.max(8, fallbackFontSizeSp / 2)));
        result = mix(result, options.optInt("auxiliaryFontSizeSp",
                Math.max(8, fallbackFontSizeSp / 2)));
        for (int index = 0; index < MEASUREMENT_INTEGER_KEYS.length; index++) {
            result = mix(result, options.optInt(MEASUREMENT_INTEGER_KEYS[index],
                    MEASUREMENT_INTEGER_DEFAULTS[index]));
        }
        result = mix(result, options.optBoolean("distanceSingleLine", true) ? 1 : 0);
        result = mix(result, options.optBoolean("directionSingleLine", true) ? 1 : 0);
        result = mix(result, options.optBoolean("roadBadgeSingleLine", true) ? 1 : 0);
        result = mix(result, options.optBoolean("auxiliarySingleLine", true) ? 1 : 0);
        return mix(result, options.optString("arrowLayout", "LEFT").hashCode());
    }

    public static final class Content {
        @NonNull public final String distance;
        @NonNull public final String direction;
        @NonNull public final List<List<String>> badgeRows;
        @NonNull public final String auxiliary;
        public final boolean hasGraphic;
        public final boolean horizontalPrimary;
        final StockManeuverCardState commands;
        final int weight;

        public Content(@NonNull String distance, @NonNull String direction,
                       @NonNull List<List<String>> badgeRows,
                       @NonNull String auxiliary, boolean hasGraphic,
                       boolean horizontalPrimary) {
            this(distance, direction, badgeRows, auxiliary, hasGraphic, horizontalPrimary, null, 600);
        }

        public Content(@NonNull String distance, @NonNull String direction,
                       @NonNull List<List<String>> badgeRows,
                       @NonNull String auxiliary, boolean hasGraphic, boolean horizontalPrimary,
                       StockManeuverCardState commands, int weight) {
            this.commands = commands;
            this.weight = weight;
            this.distance = distance;
            this.direction = direction;
            this.badgeRows = badgeRows;
            this.auxiliary = auxiliary;
            this.hasGraphic = hasGraphic;
            this.horizontalPrimary = horizontalPrimary;
        }
    }

    /**
     * Resolves the visible rectangle without changing the configured geometry. The configured
     * width is always the hard maximum; automatic height may grow down to the display boundary.
     */
    public static void resolve(@NonNull RectF maximum, float bottomLimit,
                               @NonNull JSONObject options, float pixelScale,
                               float textScale, @NonNull TextPaint measure,
                               @NonNull Typeface typeface, int fallbackFontSizeSp,
                               @NonNull Content content, @NonNull RectF out) {
        resolve(maximum, bottomLimit, options, pixelScale, textScale, measure, typeface,
                fallbackFontSizeSp, content, out, false);
    }

    static void resolve(@NonNull RectF maximum, float bottomLimit,
                               @NonNull JSONObject options, float pixelScale,
                               float textScale, @NonNull TextPaint measure,
                               @NonNull Typeface typeface, int fallbackFontSizeSp,
                               @NonNull Content content, @NonNull RectF out, boolean hud) {
        boolean autoWidth = options.optBoolean("autoWidth", false);
        boolean autoHeight = options.optBoolean("autoHeight", false);
        out.set(maximum);
        if ((!autoWidth && !autoHeight) || maximum.isEmpty() || !hasContent(content)) return;

        float px = Math.max(.01f, pixelScale);
        float textPx = Math.max(.01f, textScale);
        float distanceSize = Math.max(1f,
                options.optInt("distanceFontSizeSp", fallbackFontSizeSp) * textPx);
        float directionSize = Math.max(1f,
                options.optInt("directionFontSizeSp", Math.max(8, fallbackFontSizeSp / 2))
                        * textPx);
        float badgeSize = Math.max(1f,
                options.optInt("roadBadgeFontSizeSp", Math.max(8, fallbackFontSizeSp / 2))
                        * textPx);
        float auxiliarySize = Math.max(1f,
                options.optInt("auxiliaryFontSizeSp", Math.max(8, fallbackFontSizeSp / 2))
                        * textPx);
        measure.setTypeface(typeface);

        float inset = clamp(options.optInt("cardPaddingPx", ManeuverCardSpacing.DEFAULT_INSET),
                0, ManeuverCardSpacing.MAX_INSET) * px;
        float outerLeft = inset, outerTop = inset, outerRight = inset, outerBottom = inset;
        float textHorizontal = 0f, textVertical = 0f;
        float rowGap = Math.max(0f, options.optInt("textRowGapPx", 2) * px);
        float componentGap = 3f * px;
        float badgePaddingHorizontal = 3f * px;
        float badgePaddingVertical = 0f;
        if (content.commands != null)
            measure.setTypeface(StockManeuverCardRenderer.face(Math.max(600, content.weight)));

        boolean distanceSingleLine = options.optBoolean("distanceSingleLine", true);
        boolean directionSingleLine = options.optBoolean("directionSingleLine", true);
        boolean roadBadgeSingleLine = options.optBoolean("roadBadgeSingleLine", true);
        boolean auxiliarySingleLine = options.optBoolean("auxiliarySingleLine", true);
        CharSequence distance = hud ? HudManeuverDistance.format(content.distance, distanceSingleLine)
                : content.distance;
        float distanceWidth = textWidth(measure, distance, distanceSize,
                distanceSingleLine)
                + textHorizontal;
        if (content.commands != null) measure.setTypeface(StockManeuverCardRenderer.face(content.weight));
        float directionWidth = textWidth(measure, content.direction, directionSize,
                directionSingleLine)
                + textHorizontal;
        float badgeWidth;
        if (content.commands == null) {
            badgeWidth = widestBadgeRow(measure, content.badgeRows, badgeSize,
                    badgePaddingHorizontal, componentGap, roadBadgeSingleLine);
        } else if (options.optBoolean("showRoadBadge", true)) {
            measure.setTextSize(badgeSize);
            badgeWidth = Math.max(
                    badgeRowWidth(measure, StockManeuverCardRenderer.visibleSigns(
                            content.commands.signs, options), badgeSize, componentGap),
                    badgeRowWidth(measure, StockManeuverCardRenderer.visibleSigns(
                            content.commands.followingSigns, options), badgeSize, componentGap));
        } else {
            badgeWidth = 0;
        }
        float auxiliaryWidth;
        if (content.commands == null) {
            auxiliaryWidth = content.auxiliary.isEmpty() ? 0f
                    : textWidth(measure, content.auxiliary, auxiliarySize, auxiliarySingleLine)
                    + textHorizontal + Math.max(6f * px, auxiliarySize * .35f) * 2f;
        } else {
            float captionWidth = textWidth(measure, content.commands.displayAuxiliaryText,
                    auxiliarySize, auxiliarySingleLine);
            if (!content.commands.auxiliaryLanes.isEmpty()) {
                auxiliaryWidth = Math.max(auxiliarySize * 3f, captionWidth / .28f);
            } else {
                auxiliaryWidth = joinedWidth(componentGap, captionWidth,
                        content.commands.auxiliaryImage.isEmpty() ? 0 : auxiliarySize * 1.25f);
            }
        }
        float primaryWidth;
        if (content.horizontalPrimary) {
            primaryWidth = joinedWidth(componentGap, distanceWidth, badgeWidth, directionWidth);
        } else {
            primaryWidth = Math.max(distanceWidth, Math.max(directionWidth, badgeWidth));
        }
        if (content.hasGraphic) {
            String arrowLayout = options.optString("arrowLayout", "LEFT");
            float arrowMinimum = distanceSize * 1.25f
                    * clamp(options.optInt("sourceIconScalePercent", 100), 25, 250) / 100f;
            if ("TOP".equals(arrowLayout) || "BOTTOM".equals(arrowLayout)) {
                primaryWidth = Math.max(primaryWidth, arrowMinimum);
            } else {
                float fraction = clamp(options.optInt("arrowAreaPercent", 38), 10, 75)
                        / 100f;
                float arrowGap = distanceWidth > 0 ? 4f * px : 0f;
                // The configured percentage limits icon width. Unused space returns to text.
                float arrowRequired = distanceWidth > 0 ? arrowMinimum / fraction : arrowMinimum;
                float distanceRequired = distanceWidth + arrowMinimum + arrowGap;
                primaryWidth = Math.max(arrowRequired, distanceRequired);
                primaryWidth = Math.max(primaryWidth,
                        Math.max(directionWidth, badgeWidth));
            }
        }
        float desiredInnerWidth = (float) Math.ceil(Math.max(primaryWidth, auxiliaryWidth));
        float maximumWidth = Math.max(1f, maximum.width());
        float minimumWidth = Math.min(maximumWidth,
                Math.max(24f * px, outerLeft + outerRight + 1f));
        float resolvedWidth = autoWidth
                ? Math.max(minimumWidth, Math.min(maximumWidth,
                outerLeft + desiredInnerWidth + outerRight))
                : maximumWidth;
        out.right = out.left + resolvedWidth;

        if (!autoHeight) return;
        float availableHeight = Math.max(1f, bottomLimit - maximum.top);
        if (content.commands != null) {
            // Match the renderer's clamped inset, including narrow editor bounds.
            inset = Math.min(inset, Math.max(0f, (Math.min(out.width(), availableHeight) - 1f) / 2));
            outerLeft = outerRight = outerTop = outerBottom = inset;
        }
        // Measure the very same edges that the two canvases will subtract. At a
        // fractional HUD origin, (width - 2 * inset) can be one float smaller,
        // enough to wrap a badge in measurement but draw it on the first line.
        float innerWidth = Math.max(1f, (out.right - outerRight) - (out.left + outerLeft));
        float desiredInnerHeight = content.commands != null
                ? new StockManeuverCardRenderer.CardPlan(content.commands, options, innerWidth,
                Math.max(1f, availableHeight - outerTop - outerBottom), px, textPx, fallbackFontSizeSp,
                content.weight, hud, !hud || !content.direction.isEmpty()).rows.height
                : content.horizontalPrimary
                ? horizontalHeight(options, measure, content, distance, innerWidth, px,
                distanceSize, directionSize, badgeSize, auxiliarySize,
                textHorizontal, textVertical, badgePaddingHorizontal,
                badgePaddingVertical, componentGap, rowGap)
                : stackedHeight(options, measure, content, distance, innerWidth, px,
                distanceSize, directionSize, badgeSize, auxiliarySize,
                textHorizontal, textVertical, badgePaddingHorizontal,
                badgePaddingVertical, rowGap);
        float desiredHeight = outerTop + desiredInnerHeight + outerBottom;
        out.bottom = out.top + Math.min(desiredHeight, availableHeight);
    }

    private static float horizontalHeight(JSONObject options, TextPaint paint, Content content, CharSequence distance,
                                          float width, float px, float distanceSize,
                                          float directionSize, float badgeSize,
                                          float auxiliarySize, float textHorizontal,
                                          float textVertical, float badgePaddingHorizontal,
                                          float badgePaddingVertical, float componentGap,
                                          float rowGap) {
        float distanceDesired = textWidth(paint, distance, distanceSize,
                options.optBoolean("distanceSingleLine", true))
                + textHorizontal;
        float badgeDesired = widestBadgeRow(paint, content.badgeRows, badgeSize,
                badgePaddingHorizontal, componentGap,
                options.optBoolean("roadBadgeSingleLine", true));
        float distanceAvailable = content.distance.isEmpty() ? 0f
                : Math.min(width * .34f, Math.max(1f, distanceDesired));
        float remaining = Math.max(1f, width
                - (distanceAvailable > 0f ? distanceAvailable + componentGap : 0f));
        float badgeAvailable = badgeDesired <= 0f ? 0f
                : Math.min(remaining, badgeDesired);
        remaining = Math.max(1f, remaining
                - (badgeAvailable > 0f ? badgeAvailable + componentGap : 0f));

        float primary = 0f;
        if (!content.distance.isEmpty()) {
            primary = Math.max(primary, textBlockHeight(paint, distance,
                    distanceSize, Math.max(1f, distanceAvailable - textHorizontal),
                    options.optBoolean("distanceSingleLine", true)) + textVertical);
        }
        if (badgeAvailable > 0f) {
            primary = Math.max(primary, badgeRowsHeight(paint, content.badgeRows,
                    badgeSize, Math.max(1f, badgeAvailable), badgePaddingHorizontal,
                    badgePaddingVertical, componentGap,
                    options.optBoolean("roadBadgeSingleLine", true)));
        }
        if (!content.direction.isEmpty()) {
            primary = Math.max(primary, textBlockHeight(paint, content.direction,
                    directionSize, Math.max(1f, remaining - textHorizontal),
                    options.optBoolean("directionSingleLine", true)) + textVertical);
        }
        if (content.hasGraphic) primary = Math.max(primary, 24f * px);
        if (primary <= 0f) primary = Math.max(distanceSize, directionSize);

        if (content.auxiliary.isEmpty()) return primary;
        float auxiliary = textBlockHeight(paint, content.auxiliary, auxiliarySize,
                Math.max(1f, width - textHorizontal - Math.max(6f * px,
                        auxiliarySize * .35f) * 2f),
                options.optBoolean("auxiliarySingleLine", true))
                + textVertical + Math.max(4f * px, auxiliarySize * .25f);
        // The independent cluster card reserves 30% for its auxiliary strip. Solve the
        // enclosing height instead of merely adding rows, otherwise either region can clip.
        return Math.max((primary + rowGap) / .70f, auxiliary / .30f);
    }

    private static float stackedHeight(JSONObject options, TextPaint paint, Content content, CharSequence distance,
                                       float width, float px, float distanceSize,
                                       float directionSize, float badgeSize,
                                       float auxiliarySize, float textHorizontal,
                                       float textVertical, float badgePaddingHorizontal,
                                       float badgePaddingVertical, float rowGap) {
        float distanceAvailable = width;
        float graphicHeight = 0f;
        if (content.hasGraphic) {
            graphicHeight = Math.max(24f * px, distanceSize * 1.35f);
            String layout = options.optString("arrowLayout", "LEFT");
            if (!"TOP".equals(layout) && !"BOTTOM".equals(layout)) {
                float fraction = clamp(options.optInt("arrowAreaPercent", 38), 10, 75)
                        / 100f;
                distanceAvailable = width * (1f - fraction)
                        - Math.max(0, options.optInt("arrowTextGapPx", 6)) * px;
            }
        }
        float distanceHeight = content.distance.isEmpty() ? 0f
                : textBlockHeight(paint, distance, distanceSize,
                Math.max(1f, distanceAvailable - textHorizontal),
                options.optBoolean("distanceSingleLine", true)) + textVertical;
        float main = Math.max(distanceHeight, graphicHeight);
        if (content.hasGraphic) {
            String layout = options.optString("arrowLayout", "LEFT");
            if ("TOP".equals(layout) || "BOTTOM".equals(layout)) {
                float fraction = clamp(options.optInt("arrowAreaPercent", 38), 10, 75)
                        / 100f;
                float halfGap = Math.max(0,
                        options.optInt("arrowTextGapPx", 6)) * px * .5f;
                main = Math.max((graphicHeight + halfGap) / fraction,
                        (distanceHeight + halfGap) / Math.max(.25f, 1f - fraction));
            }
        }
        if (main <= 0f) main = Math.max(distanceSize, 18f * px);

        int detailRows = 0;
        float largestDetail = 0f;
        if (!content.direction.isEmpty()) {
            largestDetail = Math.max(largestDetail,
                    textBlockHeight(paint, content.direction, directionSize,
                    Math.max(1f, width - textHorizontal),
                    options.optBoolean("directionSingleLine", true)) + textVertical);
            detailRows++;
        }
        if (!content.badgeRows.isEmpty()) {
            largestDetail = Math.max(largestDetail,
                    badgeRowsHeight(paint, content.badgeRows, badgeSize, width,
                    badgePaddingHorizontal, badgePaddingVertical, rowGap,
                    options.optBoolean("roadBadgeSingleLine", true)));
            detailRows += content.badgeRows.size();
        }
        if (!content.auxiliary.isEmpty()) {
            largestDetail = Math.max(largestDetail,
                    textBlockHeight(paint, content.auxiliary, auxiliarySize,
                    Math.max(1f, width - textHorizontal - Math.max(6f * px,
                            auxiliarySize * .35f) * 2f),
                    options.optBoolean("auxiliarySingleLine", true))
                    + textVertical + Math.max(4f * px, auxiliarySize * .25f));
            detailRows++;
        }
        if (detailRows == 0) return main;
        float mainFraction = clamp(options.optInt("distanceAreaPercent", 56), 20, 80)
                / 100f;
        float requiredAvailable = Math.max(main / mainFraction,
                largestDetail * detailRows / Math.max(.20f, 1f - mainFraction));
        return requiredAvailable + detailRows * rowGap;
    }

    private static float badgeRowsHeight(TextPaint paint, List<List<String>> rows,
                                         float size, float availableWidth,
                                         float horizontalPadding, float verticalPadding,
                                         float gap, boolean singleLine) {
        float result = 0f;
        for (List<String> row : rows) {
            if (row == null || row.isEmpty()) continue;
            float rowHeight = 0f;
            float eachWidth = Math.max(1f, (availableWidth
                    - gap * Math.max(0, row.size() - 1)) / Math.max(1, row.size()));
            for (String value : row) {
                rowHeight = Math.max(rowHeight, textBlockHeight(paint, value, size,
                        Math.max(1f, eachWidth - horizontalPadding * 2f), singleLine)
                        + verticalPadding * 2f);
            }
            result = Math.max(result, rowHeight);
        }
        return result;
    }

    private static float badgeRowWidth(TextPaint paint, List<StockManeuverCardState.Sign> signs,
                                       float size, float spacing) {
        float width = spacing * Math.max(0, signs.size() - 1);
        for (StockManeuverCardState.Sign sign : signs) {
            width += StockManeuverCardRenderer.BadgePlan.naturalWidth(paint, sign, size, spacing);
        }
        return width;
    }

    private static float widestBadgeRow(TextPaint paint, List<List<String>> rows,
                                        float size, float padding, float gap,
                                        boolean singleLine) {
        float widest = 0f;
        for (List<String> row : rows) {
            if (row == null || row.isEmpty()) continue;
            float width = gap * Math.max(0, row.size() - 1);
            for (String value : row) {
                width += textWidth(paint, value, size, singleLine) + padding * 2f;
            }
            widest = Math.max(widest, width);
        }
        return widest;
    }

    private static float joinedWidth(float gap, float... values) {
        float result = 0f;
        int count = 0;
        for (float value : values) {
            if (value <= 0f) continue;
            result += value;
            count++;
        }
        return result + gap * Math.max(0, count - 1);
    }

    private static long mix(long seed, long value) {
        return seed * 1_000_003L + value;
    }

    private static float textBlockHeight(TextPaint paint, CharSequence value, float size,
                                         float width, boolean singleLine) {
        if (value == null || value.toString().trim().isEmpty()) return 0f;
        paint.setTextSize(size);
        Paint.FontMetrics metrics = paint.getFontMetrics();
        float oneLine = Math.max(1f, metrics.descent - metrics.ascent);
        if (singleLine) return oneLine;
        int layoutWidth = Math.max(1, Math.round(width));
        StaticLayout layout = StaticLayout.Builder.obtain(
                        value, 0, value.length(), paint, layoutWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .setMaxLines(MAX_WRAPPED_LINES)
                .setEllipsize(TextUtils.TruncateAt.END)
                .setEllipsizedWidth(layoutWidth)
                .build();
        return Math.max(oneLine, layout.getHeight());
    }

    private static float textWidth(TextPaint paint, CharSequence value, float size,
                                   boolean singleLine) {
        if (value == null || value.toString().trim().isEmpty()) return 0f;
        paint.setTextSize(size);
        if (value instanceof android.text.Spanned) return HudManeuverDistance.width(paint, value);
        if (singleLine) {
            return paint.measureText(value.toString().replace('\n', ' ').replace('\r', ' '));
        }
        float widest = 0f;
        int start = 0;
        for (int index = 0; index <= value.length(); index++) {
            boolean end = index == value.length();
            char character = end ? '\0' : value.charAt(index);
            if (!end && character != '\n' && character != '\r') continue;
            widest = Math.max(widest, paint.measureText(value, start, index));
            if (character == '\r' && index + 1 < value.length()
                    && value.charAt(index + 1) == '\n') index++;
            start = index + 1;
        }
        return widest;
    }

    private static boolean hasContent(Content content) {
        if (!content.distance.trim().isEmpty() || !content.direction.trim().isEmpty()
                || !content.auxiliary.trim().isEmpty() || content.hasGraphic) return true;
        for (List<String> row : content.badgeRows) {
            if (row != null && !row.isEmpty()) return true;
        }
        return false;
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private ManeuverCardAutoSizer() {}
}
