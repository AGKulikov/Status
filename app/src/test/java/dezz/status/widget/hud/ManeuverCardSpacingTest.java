/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.hud;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ManeuverCardSpacingTest {
    @Test public void onlyVisibleRowsHaveAnInterval() {
        for (int mask = 0; mask < 16; mask++) {
            float road = (mask & 1) == 0 ? 0 : 17;
            float signs = (mask & 2) == 0 ? 0 : 25;
            float auxiliary = (mask & 4) == 0 ? 0 : 15;
            float following = (mask & 8) == 0 ? 0 : 19;
            for (int gap : new int[] {0, 2, 7, ManeuverCardSpacing.MAX_GAP}) {
                int count = Integer.bitCount(mask);
                float expected = 41 + road + signs + auxiliary + following + count * gap;
                for (float room : new float[] {expected, expected + 320}) {
                    ManeuverCardSpacing.Rows rows = new ManeuverCardSpacing.Rows(
                            room, gap, 41, road, signs, auxiliary, following);
                    assertEquals(expected, rows.height, 0f);
                    assertEquals(count == 0 ? 0 : gap, rows.gap, 0f);
                    assertEquals(41, rows.main, 0f);
                    assertEquals(road, rows.road, 0f);
                    assertEquals(signs, rows.signs, 0f);
                    assertEquals(auxiliary, rows.auxiliary, 0f);
                    assertEquals(following, rows.following, 0f);
                }
            }
        }
    }

    @Test public void fixedFrameLimitsIntervalsBeforeClippingRows() {
        ManeuverCardSpacing.Rows tight = new ManeuverCardSpacing.Rows(81, 8, 43, 20, 0, 16, 0);
        assertEquals(1, tight.gap, 0f);
        assertEquals(81, tight.height, 0f);
        assertEquals(43, tight.main, 0f);
        ManeuverCardSpacing.Rows tiny = new ManeuverCardSpacing.Rows(48, 8, 43, 20, 0, 16, 0);
        assertEquals(0, tiny.gap, 0f);
        assertEquals(48, tiny.main + tiny.road + tiny.auxiliary, 0.001f);
    }

    @Test public void verticalIconAndWrappedTextUseTheSameReducedInterval() {
        ManeuverCardSpacing.Block empty = new ManeuverCardSpacing.Block(0);
        ManeuverCardSpacing.Block distance = new ManeuverCardSpacing.Block(40);
        ManeuverCardSpacing.Rows pair = new ManeuverCardSpacing.Rows(90, 60, 42.5f,
                distance, empty, empty, empty, empty);
        assertEquals(7.5f, pair.gap, 0);
        assertEquals(42.5f, pair.verticalIcon, 0);
        assertEquals(90, pair.main, 0);

        ManeuverCardSpacing.Block road = new ManeuverCardSpacing.Block(0);
        road.wrapped = 38;
        // Four lines: arrow, distance and two street lines share 12 spare pixels.
        ManeuverCardSpacing.Rows tight = new ManeuverCardSpacing.Rows(132, 60, 42,
                distance, road, empty, empty, empty);
        assertEquals(4, tight.gap, 0);
        assertEquals(86, tight.main, 0);
        assertEquals(42, tight.road, 0);
        assertEquals(132, tight.height, 0);

        ManeuverCardSpacing.Rows clipped = new ManeuverCardSpacing.Rows(60, 60, 42,
                distance, road, empty, empty, empty);
        assertEquals(0, clipped.gap, 0);
        assertEquals(21, clipped.verticalIcon, 0);
        assertEquals(41, clipped.main, 0);
        assertEquals(19, clipped.road, 0);
    }

    @Test public void tallerGraphicCanAbsorbWrappedTextSpacing() {
        ManeuverCardSpacing.Block empty = new ManeuverCardSpacing.Block(0);
        ManeuverCardSpacing.Block main = new ManeuverCardSpacing.Block(50);
        main.wrapped = 40;
        ManeuverCardSpacing.Rows rows = new ManeuverCardSpacing.Rows(78, 60, 0,
                main, new ManeuverCardSpacing.Block(20), empty, empty, empty);
        assertEquals(8, rows.gap, 0);
        assertEquals(50, rows.main, 0);
        assertEquals(78, rows.height, 0);
    }

    @Test public void secondPassKeepsMeasuredGapAtFractionalInset() {
        ManeuverCardSpacing.Block empty = new ManeuverCardSpacing.Block(0);
        ManeuverCardSpacing.Block badges = new ManeuverCardSpacing.Block(
                new ManeuverCardSpacing.Block[] {
                        new ManeuverCardSpacing.Block(16), new ManeuverCardSpacing.Block(24)
                });
        float room = Math.nextDown(96f);
        ManeuverCardSpacing.Rows rows = new ManeuverCardSpacing.Rows(room, 8, 0,
                new ManeuverCardSpacing.Block(40), empty, badges, empty, empty);
        assertEquals(8, rows.gap, 0f);
        assertEquals(48, rows.signs, 0f);
        assertEquals(room, rows.height, 0f);
    }

    @Test public void legacyProfileKeepsUniformInsetsWithoutAddingNestedPadding() {
        assertEquals(0, ManeuverCardSpacing.legacyInset(0, 0, 0, 0));
        assertEquals(13, ManeuverCardSpacing.legacyInset(13, 13, 13, 13));
        assertEquals(6, ManeuverCardSpacing.legacyInset(14, 8, 14, 8));
        assertEquals(6, ManeuverCardSpacing.legacyInset(-1, -1, -1, -1));
        assertEquals(60, ManeuverCardSpacing.legacyInset(100, 100, 100, 100));
    }
}
