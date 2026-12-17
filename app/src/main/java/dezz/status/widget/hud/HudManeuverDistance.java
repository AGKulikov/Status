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
