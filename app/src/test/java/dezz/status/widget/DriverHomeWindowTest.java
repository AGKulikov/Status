/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import org.junit.Test;
import static org.junit.Assert.*;

public class DriverHomeWindowTest {
    private final Object home = new Object();
    private final DriverHomeWindow scope = new DriverHomeWindow();

    @Test public void focusNeedsOptInAndDriverHome() {
        assertFalse(scope.report("w", 1, true, 1));
        scope.home(home, true, 10);
        assertFalse(scope.report("w", 1, false, 11));
        assertFalse(scope.report(null, 1, true, 12));
        assertFalse(scope.report("w", 7, true, 13));
        assertFalse(scope.visible(14));
        assertTrue(scope.report("w", 1, true, 15));
        assertFalse(scope.report("w", 1, false, 16));
        assertFalse(scope.visible(17));
    }

    @Test public void windowAfterHomePauseAndFullScreenRoundTrip() {
        scope.home(home, true, 1);
        scope.home(home, false, 2);
        assertFalse(scope.visible(3));
        assertTrue(scope.report("window", 1, true, 100));
        assertTrue(scope.visible(101));
        for (int i = 0; i < 200; i++) {
            long t = 200 + i * 5_000L;
            assertFalse(scope.report("map", 0, true, t));
            assertFalse(scope.visible(t));
        }
        assertTrue(scope.report("next", 1, true, 1_000_201));
        assertFalse(scope.report("map", -1, true, 1_000_202));
        assertTrue(scope.visible(1_000_203));
        assertFalse(scope.report("next", -1, true, 1_000_204));
        assertFalse(scope.visible(1_000_205));
    }

    @Test public void foreignActivityAndDestructionDisarmWindow() {
        scope.home(home, true, 1);
        assertTrue(scope.report("w", 1, true, 2));
        assertTrue(scope.leave());
        assertFalse(scope.report("w", 1, true, 3));
        assertFalse(scope.visible(4));
        Object next = new Object();
        scope.home(next, true, 5);
        assertTrue(scope.report("new", 1, true, 6));
        assertFalse(scope.destroy(home));
        assertTrue(scope.visible(7));
        assertTrue(scope.destroy(next));
        assertFalse(scope.visible(8));
        assertFalse(scope.report("new", 1, true, 9));
    }

    @Test public void silentClientCannotLeaveRowHidden() {
        scope.home(home, true, 1);
        scope.home(home, false, 2);
        assertTrue(scope.report("w", 1, true, 50));
        assertTrue(scope.report("w", 1, true, 950));
        assertFalse(scope.expire(4050));
        assertTrue(scope.visible(4050));
        assertTrue(scope.expire(4950));
        assertFalse(scope.visible(4950));
        assertFalse(scope.report("late", 1, true, 18_000));
    }
}
