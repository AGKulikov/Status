/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.hud;

import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.RelativeSizeSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The numeric part keeps its configured size and baseline. Never rewrite the source value. */
final class HudManeuverDistance {
    private HudManeuverDistance() {}

    private static final Pattern METRIC = Pattern.compile("[0-9][\\s\\p{Zs}]*(км|м)[\\s\\p{Zs}]*\\z");

    // Keep the model, route matching and locale formatting untouched. Use
    // one narrow no-break space only in the final metric display label.
    private static final java.util.regex.Pattern METRIC_LABEL = java.util.regex.Pattern.compile(
            "([0-9])[\\p{Zs}\\t]*(км|м)[\\p{Zs}\\t]*\\z");

    static String metricLabel(String label) {
        return METRIC_LABEL.matcher(label).replaceFirst("$1\u202f$2");
    }

    static CharSequence card(String raw, boolean singleLine, boolean hud) {
        String label = metricLabel(singleLine ? raw.replace('\n', ' ').replace('\r', ' ') : raw);
        return hud ? format(label, singleLine) : label;
    }

    static CharSequence format(String value, boolean singleLine) {
        String normalized = singleLine ? value.replace('\n', ' ').replace('\r', ' ') : value;
        Matcher match = METRIC.matcher(normalized);
        if (!match.find()) return normalized;
        SpannableString result = new SpannableString(normalized);
        result.setSpan(new RelativeSizeSpan(.70f), match.start(1), match.end(1),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return result;
    }

    static float width(TextPaint paint, CharSequence text) {
        // Paint.measureText ignores metric spans. Layout honors the same spans as StaticLayout.
        return text instanceof Spanned ? Layout.getDesiredWidth(text, paint)
                : paint.measureText(text, 0, text.length());
    }
}
