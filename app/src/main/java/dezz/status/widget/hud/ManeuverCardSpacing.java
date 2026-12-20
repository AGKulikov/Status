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

    /** A row can contain adjacent graphics, single-line labels and two-line labels. */
    static final class Block {
        float fixed, wrapped;
        private final Block[] rows;

        Block(float fixed) {
            this.fixed = fixed;
            this.rows = null;
        }

        Block(Block[] rows) {
            this.rows = rows;
        }

        boolean flexible() { return wrapped > 0 || rows != null; }

        float height(float gap) {
            if (rows != null) {
                float total = (rows.length - 1) * gap;
                for (Block row : rows) total += row.height(gap);
                return total;
            }
            // StaticLayout rounds extra line spacing to physical pixels.
            return wrapped > 0 ? Math.max(fixed, wrapped + Math.round(gap)) : fixed;
        }
    }

    /** Unused height stays below the content; it must never become additional spacing. */
    static final class Rows {
        final float main, road, signs, auxiliary, following, height, gap, verticalIcon;

        Rows(float maxHeight, float requestedGap, float primary, float direction,
             float badges, float extra, float nextBadges) {
            this(maxHeight, requestedGap, 0, new Block(primary), new Block(direction),
                    new Block(badges), new Block(extra), new Block(nextBadges));
        }

        Rows(float maxHeight, float requestedGap, float icon, Block primary, Block direction,
             Block badges, Block extra, Block nextBadges) {
            boolean split = icon > 0 && primary.height(0) > 0;
            int gaps = (split ? 1 : 0) + (direction.height(0) > 0 ? 1 : 0)
                    + (badges.height(0) > 0 ? 1 : 0) + (extra.height(0) > 0 ? 1 : 0)
                    + (nextBadges.height(0) > 0 ? 1 : 0);
            float room = Math.max(0f, maxHeight);
            boolean wrapped = primary.flexible() || direction.flexible() || badges.flexible()
                    || extra.flexible() || nextBadges.flexible();
            if (wrapped) {
                // Test only arithmetic on previously measured lines. Never rebuild Android
                // layouts while searching for the largest common interval that will fit.
                float low = 0, high = requestedGap, test = requestedGap;
                while (low < high) {
                    float needed = icon + primary.height(test) + direction.height(test)
                            + badges.height(test) + extra.height(test) + nextBadges.height(test)
                            + gaps * test;
                    // The second pass subtracts fractional frame insets. Ignore a subpixel
                    // rounding residue rather than dropping one pixel from every row gap.
                    if (needed <= room + .001f) low = test;
                    else high = (float) Math.ceil(test) - 1;
                    test = (float) Math.ceil((low + high) / 2);
                }
                gap = low;
            } else {
                float total = icon + primary.fixed + direction.fixed + badges.fixed
                        + extra.fixed + nextBadges.fixed;
                gap = gaps == 0 ? 0 : Math.max(0, Math.min(requestedGap, (room - total) / gaps));
            }
            float primaryHeight = icon + primary.height(gap) + (split ? gap : 0);
            float total = primaryHeight + direction.height(gap) + badges.height(gap)
                    + extra.height(gap) + nextBadges.height(gap);
            // Shortage with no gaps left: clip labels at their configured font size and
            // keep the vertical icon's share instead of discarding the maneuver.
            float ratio = total > room ? room / total : 1f;
            verticalIcon = icon * ratio;
            main = primaryHeight * ratio;
            road = direction.height(gap) * ratio;
            signs = badges.height(gap) * ratio;
            auxiliary = extra.height(gap) * ratio;
            following = nextBadges.height(gap) * ratio;
            height = Math.min(room, total + (gaps - (split ? 1 : 0)) * gap);
        }
    }
}
