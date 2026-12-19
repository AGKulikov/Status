/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.view.View;
import android.view.WindowManager;

import org.junit.Test;

import static org.junit.Assert.*;

public class HomeTopBarPolicyTest {
    @Test public void firstReplyIsNeutralUntilGrantedAndRestoresOnRefusalBlurOrTimeout() {
        int preserved = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        int restore = preserved | WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN;
        int hide = preserved | WindowManager.LayoutParams.FLAG_FULLSCREEN;
        HomeTopBarPolicy policy = new HomeTopBarPolicy();
        policy.enteringWindow(true, 3, 10);
        assertEquals(restore, policy.windowFlags(hide, false, true, 11));
        policy.enteringWindow(true, 0, 20);
        assertEquals(restore, policy.windowFlags(hide, false, false, 21));
        assertEquals(preserved, policy.windowFlags(hide, false, true, 21));
        HomeTopBarPolicy.Request first = policy.update(1, 22);
        assertFalse(policy.hide(23));
        assertEquals(preserved, policy.windowFlags(restore, false, true, 23));
        assertTrue(policy.complete(first, false));
        assertEquals(restore, policy.windowFlags(preserved, false, true, 24));
        policy.enteringWindow(true, 0, 25);
        policy.update(-1, 26);
        assertEquals(restore, policy.windowFlags(hide, false, true, 27));
        policy.enteringWindow(true, 0, 30);
        assertEquals(restore, policy.windowFlags(preserved, false, true, 3030));
        policy.enteringWindow(true, 0, 4000);
        assertTrue(policy.complete(policy.update(1, 4001), true));
        assertEquals(hide, policy.windowFlags(restore, policy.hide(4002), true, 4002));
    }

    @Test public void disabledByDefaultAndConfigurationChangesAreObservable() {
        FloatingWindowProfile old = FloatingWindowProfile.fromConfiguration("{}");
        assertFalse(old.hideTopBarsOnHome);
        assertFalse(FloatingWindowProfile.fromConfiguration("broken").hideTopBarsOnHome);
        assertFalse(profile("\"true\"").hideTopBarsOnHome);
        assertFalse(profile("1").hideTopBarsOnHome);
        assertTrue(old.sameWindowContract(profile("false")));
        FloatingWindowProfile enabled = profile("true");
        assertTrue(enabled.hideTopBarsOnHome);
        assertFalse(old.sameWindowContract(enabled));
        assertTrue(old.sameWindowLayout(enabled));
        assertTrue(enabled.sameWindowContract(profile("true")));
        enabled.cornerRadiusDp++;
        assertFalse(enabled.sameWindowLayout(old));
    }

    private static FloatingWindowProfile profile(String json) {
        return FloatingWindowProfile.fromConfiguration(
                "{\"mainFloatingWindow\":{\"hideTopBarsOnHome\":" + json + "}}");
    }

    @Test public void onlyFreshFocusedDriverWindowCanHideStatus() {
        for (int mask = 0; mask < 32; mask++) {
            boolean enabled = (mask & 1) != 0, active = (mask & 2) != 0;
            boolean focused = (mask & 4) != 0, floating = (mask & 8) != 0;
            int display = (mask & 16) != 0 ? 0 : 1;
            HomeTopBarPolicy p = new HomeTopBarPolicy();
            int mode = HomeTopBarPolicy.mode(enabled, active, focused, display, floating);
            HomeTopBarPolicy.Request report = p.update(mode, 100);
            assertFalse(p.hide(100));
            if (mask == 31 || mask == 23) {
                assertEquals(floating ? 1 : 0, report.mode);
                assertTrue(p.complete(report, true));
            } else {
                assertNull(report);
            }
            assertEquals(mask == 31, p.hide(101));
            assertFalse(p.hide(99));
            assertFalse(p.hide(3100));
        }
    }

    @Test public void renewalsCoalesceAndLateRepliesCannotRehideOnBlurOrReturn() {
        HomeTopBarPolicy p = new HomeTopBarPolicy();
        HomeTopBarPolicy.Request first = p.update(1, 0);
        assertNull(p.update(1, 1000));
        assertTrue(p.complete(first, true));
        assertTrue(p.hide(1100));
        HomeTopBarPolicy.Request pending = p.update(1, 1100);
        assertTrue(p.hide(1200));
        HomeTopBarPolicy.Request blur = p.update(-1, 1200);
        assertFalse(p.hide(1200));
        assertFalse(p.current(pending));
        HomeTopBarPolicy.Request resumed = p.update(1, 1250);
        assertFalse(p.complete(pending, true));
        assertFalse(p.complete(blur, true));
        assertFalse(p.hide(1300));
        assertTrue(p.complete(resumed, true));
        assertTrue(p.hide(1400));
        assertNull(p.update(1, 1450));
        assertTrue(p.complete(p.update(1, 2250), false));
        assertFalse(p.hide(2300));
        assertTrue(p.complete(p.update(-1, 2400), false));
        assertNull(p.update(-1, 10000));
    }

    @Test public void longFullscreenSessionReportsNoPermissionUntilFreshFloatingGrant() {
        HomeTopBarPolicy p = new HomeTopBarPolicy();
        assertTrue(p.complete(p.update(1, 0), true));
        assertTrue(p.hide(10));
        for (int t = 50; t <= 60050; t += 5000) {
            HomeTopBarPolicy.Request fullscreen = p.update(0, t);
            assertEquals(0, fullscreen.mode);
            assertFalse(p.hide(t));
            assertTrue(p.complete(fullscreen, true));
            assertFalse(p.hide(t + 1));
        }
        HomeTopBarPolicy.Request window = p.update(1, 60100);
        assertFalse(p.hide(60100));
        assertTrue(p.complete(window, true));
        assertTrue(p.hide(60101));
        assertFalse(p.hide(63101));
    }

    @Test public void hideAndRestorePreserveNavigationAndWindowFlags() {
        int base = WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        int off = base | WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN;
        int on = base | WindowManager.LayoutParams.FLAG_FULLSCREEN;
        for (int current : new int[]{base, on, off, on | off}) {
            assertEquals(on, HomeTopBarPolicy.statusFlags(current, true));
            assertEquals(off, HomeTopBarPolicy.statusFlags(current, false));
        }
        int layout = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
        int hidden = HomeTopBarPolicy.statusUi(layout, true);
        assertEquals(0, hidden & (View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION));
        assertTrue((hidden & View.SYSTEM_UI_FLAG_FULLSCREEN) != 0);
        assertEquals(layout, HomeTopBarPolicy.statusUi(layout, false));
    }
}
