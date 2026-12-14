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

    @Test public void legacyProfileKeepsUniformInsetsWithoutAddingNestedPadding() {
        assertEquals(0, ManeuverCardSpacing.legacyInset(0, 0, 0, 0));
        assertEquals(13, ManeuverCardSpacing.legacyInset(13, 13, 13, 13));
        assertEquals(6, ManeuverCardSpacing.legacyInset(14, 8, 14, 8));
        assertEquals(6, ManeuverCardSpacing.legacyInset(-1, -1, -1, -1));
        assertEquals(60, ManeuverCardSpacing.legacyInset(100, 100, 100, 100));
    }
}
