/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import dezz.status.widget.*;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.NoCarIntegration;
import java.util.Arrays;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;

/** Exercise the actual deep links, nested draft boundary and app-menu storage profiles on API 28. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class, qualifiers="w1760dp-h656dp-land-mdpi")
public class LauncherRoutesInteractionTest {
    @Before public void prepare() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", new NoCarIntegration());
    }

    @Test public void homeCatalogLinkKeepsDraftAndNeverEditsPassengerPanel() {
        for (boolean passenger : new boolean[]{false, true}) {
            Class<? extends LauncherSettingsActivity> home = passenger
                    ? PassengerLauncherSettingsActivity.class : LauncherSettingsActivity.class;
            Class<? extends AllAppsSettingsActivity> apps = passenger
                    ? PassengerHomeAllAppsSettingsActivity.class : AllAppsSettingsActivity.class;
            try (ActivityController<? extends LauncherSettingsActivity> parent = Robolectric.buildActivity(home).setup()) {
                LauncherSettingsActivity owner = parent.get();
                SharedPreferences disk = disk(owner);
                String key = (passenger ? "passengerLauncher." : "") + "launcherAllAppsColumns";
                int original = disk.getInt(key, 5);
                int next = original == 7 ? 6 : 7;
                Intent intent = click(owner, passenger
                        ? "Все приложения на экране пассажира" : "Все приложения водителя");
                assertEquals(apps.getName(), intent.getComponent().getClassName());
                try (ActivityController<? extends AllAppsSettingsActivity> child = Robolectric.buildActivity(apps, intent).setup()) {
                    assertTrue(SettingsEditSession.find(child.get()).isNested());
                    SettingsSeekBar columns = firstSlider(child.get().findViewById(android.R.id.content));
                    assertNotNull(columns);
                    columns.setProgressFromUser(next - 3);
                    button(child.get(), "В общий черновик").performClick();
                }
                Preferences driver = new Preferences(owner);
                Preferences passengerHome = Preferences.forPassengerLauncher(owner);
                assertEquals(next, (passenger ? passengerHome : driver).launcherAllAppsColumns.get());
                assertEquals(5, (passenger ? driver : passengerHome).launcherAllAppsColumns.get());
                assertEquals(5, driver.passengerAllAppsColumns.get());
                assertEquals(original, disk.getInt(key, 5));
                if (passenger) button(owner, "Отмена").performClick();
                else button(owner, "Сохранить").performClick();
                assertEquals(passenger ? original : next, disk.getInt(key, 5));
                // Leave the other iteration its own starting snapshot.
                disk.edit().remove(key).commit();
            }
        }
    }

    @Test public void passengerPanelUsesOnlyItsOwnSavedGrid() {
        try (ActivityController<PassengerAllAppsSettingsActivity> c =
                     Robolectric.buildActivity(PassengerAllAppsSettingsActivity.class).setup()) {
            firstSlider(c.get().findViewById(android.R.id.content)).setProgressFromUser(5);
            button(c.get(), "Сохранить").performClick();
            assertEquals(8, disk(c.get()).getInt("passengerAllAppsColumns", 5));
            assertEquals(5, disk(c.get()).getInt("launcherAllAppsColumns", 5));
            assertEquals(5, disk(c.get()).getInt("passengerLauncher.launcherAllAppsColumns", 5));
        }
    }

    @Test public void playbackLinkOpensOnePlayerOwnerWithTheOriginalProfile() {
        for (Class<? extends LauncherSettingsActivity> type :
                Arrays.asList(LauncherSettingsActivity.class, PassengerLauncherSettingsActivity.class)) {
            try (ActivityController<? extends LauncherSettingsActivity> c = Robolectric.buildActivity(type).setup()) {
                Intent intent = click(c.get(), "Медиаплеер и автозапуск музыки");
                assertEquals(MediaPanelSettingsActivity.class.getName(), intent.getComponent().getClassName());
                assertEquals(type == PassengerLauncherSettingsActivity.class,
                        intent.getBooleanExtra(LauncherProfileActivity.EXTRA_PASSENGER_PROFILE, false));
                assertEquals("Всегда управлять выбранным плеером",
                        intent.getStringExtra(SettingsAppearance.EXTRA_FOCUS));
            }
        }
    }

    @Test public void interactivePreviewsUseASeparateViewOnNarrowScreens() {
        for (Class<? extends SettingsLauncherProfileActivity> type : Arrays.asList(
                MediaPanelSettingsActivity.class, NavigationPanelSettingsActivity.class,
                ClimatePanelSettingsActivity.class, LauncherShortcutSettingsActivity.class)) {
            try (ActivityController<? extends SettingsLauncherProfileActivity> c = Robolectric.buildActivity(type).setup()) {
                View content = c.get().findViewById(android.R.id.content);
                View preview = c.get().settingsPreview();
                assertNotNull(preview);
                measure(content, 1760);
                assertEquals(View.VISIBLE, preview.getVisibility());
                assertTrue(preview.getWidth() > 0);
                measure(content, 780);
                assertEquals(View.GONE, preview.getVisibility());
                button(c.get(), "Открыть предпросмотр").performClick();
                measure(content, 780);
                assertEquals(View.VISIBLE, preview.getVisibility());
                assertTrue(preview.getWidth() > 640);
                button(c.get(), "К настройкам").performClick();
                measure(content, 780);
                assertEquals(View.GONE, preview.getVisibility());
                assertSame(preview, c.get().settingsPreview());
            }
        }
    }

    private static void measure(View view, int width) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(656, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, 656);
    }

    private static SharedPreferences disk(Activity activity) {
        return activity.createDeviceProtectedStorageContext()
                .getSharedPreferences(activity.getPackageName() + "_preferences", 0);
    }

    private static Button button(Activity activity, String label) {
        Button button = SettingsScreensInteractionTest.find(activity.getWindow().getDecorView(), label);
        assertNotNull(label, button);
        return button;
    }

    private static Intent click(Activity activity, String label) {
        assertTrue(button(activity, label).performClick());
        Intent started = Shadows.shadowOf(activity).getNextStartedActivity();
        assertNotNull(label, started);
        return started;
    }

    private static SettingsSeekBar firstSlider(View root) {
        if (root instanceof SettingsSeekBar) return (SettingsSeekBar) root;
        if (root instanceof ViewGroup) for (int index = 0; index < ((ViewGroup) root).getChildCount(); index++) {
            SettingsSeekBar found = firstSlider(((ViewGroup) root).getChildAt(index));
            if (found != null) return found;
        }
        return null;
    }
}
