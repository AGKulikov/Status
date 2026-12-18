/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.app.Application;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.CompoundButton;
import dezz.status.widget.LauncherSettingsActivity;
import dezz.status.widget.PassengerLauncherSettingsActivity;
import dezz.status.widget.Preferences;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.NoCarIntegration;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class, qualifiers="w1760dp-h656dp-land-mdpi")
public class LauncherBarPreferenceTest {
    private static final String KEY = "launcherHideTopBarsOnHome";
    private static final String LABEL = "Скрывать строку состояния только на главном экране";
    private SharedPreferences disk;

    @Before public void prepare() {
        ShadowChoreographer.setPaused(true);
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", new NoCarIntegration());
        Application app = RuntimeEnvironment.getApplication();
        disk = app.createDeviceProtectedStorageContext().getSharedPreferences(app.getPackageName()+"_preferences",0);
        disk.edit().putBoolean("launcherHideSystemStatusBar",true).putBoolean("launcherImmersive",false).commit();
    }

    @Test public void cancelledDraftPreservesOldValuesAndAbsentDefault() {
        try (ActivityController<LauncherSettingsActivity> c = Robolectric.buildActivity(LauncherSettingsActivity.class).setup()) {
            View root=c.get().getWindow().getDecorView();
            CompoundButton toggle = (CompoundButton) SettingsScreensInteractionTest.find(root,LABEL);
            assertNotNull(toggle);
            assertFalse(toggle.isChecked());
            toggle.setChecked(true);
            assertFalse(disk.contains(KEY));
            SettingsScreensInteractionTest.find(root,"Отмена").performClick();
            c.pause().stop();
            assertFalse(disk.contains(KEY));
            assertTrue(disk.getBoolean("launcherHideSystemStatusBar",false));
        }
    }

    @Test public void applyReopenAndDisableOnlyOnDriver() {
        for(boolean next : new boolean[]{true,false}) {
            try (ActivityController<LauncherSettingsActivity> c=Robolectric.buildActivity(LauncherSettingsActivity.class).setup()) {
                View root=c.get().getWindow().getDecorView();
                CompoundButton toggle=(CompoundButton)SettingsScreensInteractionTest.find(root,LABEL);
                assertEquals(!next,toggle.isChecked());
                toggle.setChecked(next);
                SettingsScreensInteractionTest.find(root,"Сохранить").performClick();
                c.pause().stop();
                assertEquals(next,disk.getBoolean(KEY,!next));
                assertFalse(disk.getBoolean("launcherImmersive",true));
                assertFalse(disk.contains("navigationIntegrationConfigJson"));
            }
            try (ActivityController<PassengerLauncherSettingsActivity> c=Robolectric.buildActivity(PassengerLauncherSettingsActivity.class).setup()) {
                assertNull(SettingsScreensInteractionTest.find(c.get().getWindow().getDecorView(),LABEL));
                assertFalse(Preferences.forPassengerLauncher(c.get()).launcherHideTopBarsOnHome.get());
            }
        }
    }
}
