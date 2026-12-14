/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.hud;

/** Pixel geometry of the standalone maneuver card, independent of Android display density. */
public final class ManeuverCardSpacing {
    public static final int DEFAULT_INSET = 6;
    public static final int MAX_INSET = 60;
    public static final int MAX_GAP = 60;

    private ManeuverCardSpacing() {}

    /** Preserve an intentional uniform legacy inset, including zero. Never sum nested insets. */
    public static int legacyInset(int left, int top, int right, int bottom) {
        return left >= 0 && left == top && top == right && right == bottom
                ? Math.min(left, MAX_INSET) : DEFAULT_INSET;
    }

    /** Unused height stays below the content; it must never become additional spacing. */
    static final class Rows {
        final float main, road, signs, auxiliary, following, height, gap;

        Rows(float maxHeight, float requestedGap, float primary, float direction,
             float badges, float extra, float nextBadges) {
            int gaps = (direction > 0 ? 1 : 0) + (badges > 0 ? 1 : 0)
                    + (extra > 0 ? 1 : 0) + (nextBadges > 0 ? 1 : 0);
            float total = primary + direction + badges + extra + nextBadges;
            float room = Math.max(0f, maxHeight);
            gap = gaps == 0 ? 0f : Math.max(0f, Math.min(requestedGap, (room - total) / gaps));
            // An undersized fixed box clips individual labels at their configured font size.
            float ratio = total > room ? room / total : 1f;
            main = primary * ratio;
            road = direction * ratio;
            signs = badges * ratio;
            auxiliary = extra * ratio;
            following = nextBadges * ratio;
            height = Math.min(room, total + gaps * gap);
        }
    }
}
