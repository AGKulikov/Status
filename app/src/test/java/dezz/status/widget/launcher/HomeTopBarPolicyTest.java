/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import dezz.status.widget.Preferences;
import dezz.status.widget.climate.ClimatePanelService;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class HomeTopBarPolicyTest {
    @Test public void onlyCentralHomeAndItsFocusedNavigatorHideTheRow() {
        assertTrue(HomeTopBarPolicy.driverHome(false, 0));
        assertFalse(HomeTopBarPolicy.driverHome(true, 0));
        assertFalse(HomeTopBarPolicy.driverHome(false, 3));
        assertFalse(HomeTopBarPolicy.hideRow(false, 0, true, true, false));
        assertTrue(HomeTopBarPolicy.hideRow(true, 0, true, true, false));
        assertTrue(HomeTopBarPolicy.hideRow(true, 0, true, false, true));
        // Settings, a different foreground task, and full Navigator have neither signal.
        assertFalse(HomeTopBarPolicy.hideRow(true, 0, true, false, false));
        assertFalse(HomeTopBarPolicy.hideRow(true, 3, true, true, true));
        assertFalse(HomeTopBarPolicy.hideRow(true, 0, false, true, true));
        assertFalse(HomeTopBarPolicy.hideRow(false, 0, true, false, true));
    }

    @Test public void topOnlyDoesNotHideNavigation() {
        int nav = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        int top = View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
        assertEquals(View.SYSTEM_UI_FLAG_LAYOUT_STABLE, HomeTopBarPolicy.systemUi(false, false));
        assertEquals(top, HomeTopBarPolicy.systemUi(false, true) & top);
        assertEquals(0, HomeTopBarPolicy.systemUi(false, true) & nav);
        assertEquals(nav, HomeTopBarPolicy.systemUi(true, false) & nav);
        assertEquals(HomeTopBarPolicy.systemUi(true, false), HomeTopBarPolicy.systemUi(true, true));
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class)) {
            Window window = host.setup().get().getWindow();
            int fullscreen = WindowManager.LayoutParams.FLAG_FULLSCREEN;
            window.addFlags(fullscreen); // Launcher theme before saved preferences load.
            HomeTopBarPolicy.apply(window, true, false, false);
            assertEquals(0, window.getAttributes().flags & fullscreen);
            HomeTopBarPolicy.apply(window, true, false, true);
            assertEquals(fullscreen, window.getAttributes().flags & fullscreen);
            HomeTopBarPolicy.apply(window, true, false, false);
            assertEquals(0, window.getAttributes().flags & fullscreen);
            HomeTopBarPolicy.apply(window, false, false, true);
            assertEquals(0, window.getAttributes().flags & fullscreen);
        }
    }

    @Test public void hiddenStatusDoesNotReserveSpaceOrDisplaceClimate() {
        Application app = RuntimeEnvironment.getApplication();
        Preferences prefs = new Preferences(app);
        assertFalse(prefs.launcherHideTopBarsOnHome.get());
        assertEquals(48, LauncherSafeAreaResolver.resolveTopInset(prefs, 48));
        prefs.launcherHideTopBarsOnHome.set(true);
        prefs = new Preferences(app);
        assertTrue(prefs.launcherHideTopBarsOnHome.get());
        assertFalse(Preferences.forPassengerLauncher(app).launcherHideTopBarsOnHome.get());
        assertEquals(new LauncherSafeAreaPolicy.Insets(4, 0, 8, 36),
                LauncherSafeAreaResolver.resolveInsets(prefs, 4, 48, 8, 36, 0));
        assertEquals(48, LauncherSafeAreaResolver.resolveInsets(prefs, 4, 48, 8, 36, 3).top);
        String previous = ClimatePanelService.getRuntimeStatus();
        try {
            prefs.climatePanelEnabled.set(true);
            prefs.climatePanelMode.set(1);
            prefs.climatePanelEdge.set(1);
            prefs.climatePanelExtent.set(120);
            ReflectionHelpers.setStaticField(ClimatePanelService.class, "runtimeStatus", "reserved_local");
            assertEquals(120, LauncherSafeAreaResolver.resolveTopInset(prefs, 48));
        } finally {
            ReflectionHelpers.setStaticField(ClimatePanelService.class, "runtimeStatus", previous);
        }
    }
}
