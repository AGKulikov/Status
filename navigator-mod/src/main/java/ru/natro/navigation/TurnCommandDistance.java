/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Compares a complete native distance with the current and next route annotations. */
final class TurnCommandDistance {
    private static final Pattern LABEL = Pattern.compile(
            "([0-9]{1,6}|[0-9]{1,3} [0-9]{3})(?:[.,]([0-9]{1,3}))? *(км|km|м|m)?[.]?");

    private TurnCommandDistance() {}

    static boolean matches(String distance, String unit, int meters, int nextMeters) {
        if (meters < 0 || distance == null || distance.length() > 32
                || unit != null && unit.length() > 12) return false;
        String label = distance.replace('\u00a0', ' ').replace('\u202f', ' ').replace('\u2009', ' ')
                .trim().toLowerCase(Locale.ROOT);
        Matcher parsed = LABEL.matcher(label);
        if (!parsed.matches()) return false;
        String suffix = unit == null ? "" : unit.replace('\u00a0', ' ').replace('\u202f', ' ')
                .trim().toLowerCase(Locale.ROOT);
        if (suffix.endsWith(".")) suffix = suffix.substring(0, suffix.length() - 1);
        String embedded = parsed.group(3);
        if (suffix.isEmpty()) suffix = embedded;
        if (embedded != null && !embedded.equals(suffix)) return false;
        boolean km = "км".equals(suffix) || "km".equals(suffix);
        if (!km && !"м".equals(suffix) && !"m".equals(suffix)) return false;

        int whole = Integer.parseInt(parsed.group(1).replace(" ", ""));
        String fraction = parsed.group(2);
        if (!km && fraction != null) return false;
        int displayed = km ? whole * 1000 : whole;
        int tolerance = displayed % 10 == 0 ? 5 : 1;
        if (km) {
            // A whole kilometre can be a decimal label with an omitted trailing zero.
            // Never stretch the matching window to half a kilometre.
            tolerance = 50;
            if (fraction != null) {
                int scale = fraction.length() == 1 ? 100 : fraction.length() == 2 ? 10 : 1;
                displayed += Integer.parseInt(fraction) * scale;
                tolerance = Math.max(1, scale / 2);
            }
        }
        if (Math.abs(meters - displayed) > tolerance) return false;
        return nextMeters < 0 || Math.abs(nextMeters - displayed) > tolerance;
    }
}
