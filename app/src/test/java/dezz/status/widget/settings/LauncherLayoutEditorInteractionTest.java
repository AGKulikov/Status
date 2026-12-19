/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.widget.Button;

import dezz.status.widget.LauncherActivity;
import dezz.status.widget.LauncherHomeSurface;
import dezz.status.widget.LauncherLayoutEditorActivity;
import dezz.status.widget.LauncherSettingsActivity;
import dezz.status.widget.LauncherSurfaceActivity;
import dezz.status.widget.Preferences;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.NoCarIntegration;
import dezz.status.widget.launcher.LauncherGlobalElementLayoutStore;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;

/** The actual HOME is already alive when a settings form opens its layout editor. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class, qualifiers="w1760dp-h656dp-land-mdpi")
public class LauncherLayoutEditorInteractionTest {
    private static final String KEY = "launcherGlobalElementsJson";
    private static final String ITEM = "layout_test";
    private SharedPreferences disk;

    @Before public void prepare() {
        ShadowChoreographer.setPaused(true);
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", new NoCarIntegration());
        Application app = RuntimeEnvironment.getApplication();
        disk = app.createDeviceProtectedStorageContext()
                .getSharedPreferences(app.getPackageName()+"_preferences", 0);
        disk.edit().remove(KEY).putString("passengerLauncher."+KEY, "{}").commit();
    }

    private static void tap(Activity owner, String label) {
        Button button = SettingsScreensInteractionTest.find(owner.getWindow().getDecorView(), label);
        assertNotNull(label, button);
        assertTrue(button.performClick());
    }

    private static Intent open(LauncherSettingsActivity owner) {
        tap(owner, "Настроить рабочий стол");
        Intent next = Shadows.shadowOf(owner).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(LauncherLayoutEditorActivity.class.getName(), next.getComponent().getClassName());
        assertTrue(SettingsEditSession.hasOpenParent(next, null));
        return next;
    }

    private static LauncherHomeSurface surface(LauncherSurfaceActivity host) {
        LauncherHomeSurface surface = ReflectionHelpers.getField(host, "surface");
        assertNotNull(surface);
        // Frames are paused. Inflate the real buttons without waiting on the launcher's worker.
        ReflectionHelpers.callInstanceMethod(surface, "inflateEditorChromeAfterFirstDraw");
        ReflectionHelpers.callInstanceMethod(surface, "applyRequestedHomeEditor",
                ReflectionHelpers.ClassParameter.from(Intent.class, host.getIntent()));
        return surface;
    }

    private static LauncherGlobalElementLayoutStore edit(LauncherHomeSurface surface) {
        Preferences prefs = ReflectionHelpers.getField(surface, "preferences");
        LauncherGlobalElementLayoutStore layout = new LauncherGlobalElementLayoutStore(prefs);
        layout.load(1760, 656);
        layout.put(ITEM, new LauncherGlobalElementLayoutStore.Geometry(77, 105, 320, 120));
        LauncherGlobalElementLayoutStore.Appearance style = layout.getAppearance(ITEM);
        style.textSizeSp = 37;
        layout.putAppearance(ITEM, style);
        return layout;
    }

    private static void done(LauncherHomeSurface surface, String label) {
        Button button = ReflectionHelpers.getField(surface, "doneButton");
        assertEquals(label, button.getText().toString());
        assertTrue(button.performClick());
    }

    @Test public void existingHomeIsNotTheSettingsTargetAndOnlyTheFormSaves() throws Exception {
        try (ActivityController<LauncherActivity> home = Robolectric.buildActivity(LauncherActivity.class).setup();
             ActivityController<LauncherSettingsActivity> parent = Robolectric.buildActivity(LauncherSettingsActivity.class).setup()) {
            LauncherSettingsActivity owner = parent.get();
            Intent next = open(owner);
            ActivityInfo info = owner.getPackageManager().getActivityInfo(next.getComponent(), 0);
            assertFalse(info.exported);
            assertFalse(LauncherActivity.class.isAssignableFrom(LauncherLayoutEditorActivity.class));
            assertEquals(ActivityInfo.LAUNCH_MULTIPLE, info.launchMode);
            assertEquals(0, next.getFlags() & (Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
            try (ActivityController<LauncherLayoutEditorActivity> child =
                         Robolectric.buildActivity(LauncherLayoutEditorActivity.class, next).setup()) {
                LauncherHomeSurface canvas = surface(child.get());
                assertTrue(SettingsEditSession.find(child.get()).isNested());
                assertTrue(SettingsEditSession.hasLayoutDraft());
                ReflectionHelpers.setField(canvas, "launcherBootstrapReady", true);
                ReflectionHelpers.callInstanceMethod(canvas, "handleStagedOrHomeNavigation",
                        ReflectionHelpers.ClassParameter.from(Intent.class,
                                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)));
                assertEquals(false, ReflectionHelpers.getField(canvas, "pendingAutomaticNavigatorLaunch"));
                LauncherGlobalElementLayoutStore old = edit(canvas);
                assertFalse(disk.contains(KEY));
                done(canvas, "В общий черновик");
                assertTrue(child.get().isFinishing());
                assertFalse(owner.isFinishing());
                assertFalse(home.get().isFinishing());
                assertTrue(SettingsEditSession.find(owner).dirty());
                assertFalse(disk.contains(KEY));
                old.reset(); // a queued callback from the closed editor cannot supersede the merge
            }
            Preferences stale = new Preferences(owner);
            Configuration updated = new Configuration(owner.getResources().getConfiguration());
            updated.fontScale += 0.1f;
            parent.configurationChange(updated);
            assertNotSame(owner, parent.get());
            stale.launcherGlobalElementsJson.set("");
            assertTrue(SettingsEditSession.find(parent.get()).dirty());
            tap(parent.get(), "Сохранить");
            assertFalse(SettingsEditSession.hasLayoutDraft());
            assertTrue(disk.contains(KEY));
            assertEquals("{}", disk.getString("passengerLauncher."+KEY, null));
            LauncherGlobalElementLayoutStore restored = new LauncherGlobalElementLayoutStore(new Preferences(home.get()));
            restored.load(1760, 656);
            assertEquals(77, restored.get(ITEM).x);
            assertEquals(37, restored.getAppearance(ITEM).textSizeSp);
        }
    }

    @Test public void reopeningSharesTheDraftAndBothCancelLevelsKeepDiskUntouched() {
        try (ActivityController<LauncherSettingsActivity> parent = Robolectric.buildActivity(LauncherSettingsActivity.class).setup()) {
            LauncherSettingsActivity owner = parent.get();
            try (ActivityController<LauncherLayoutEditorActivity> first =
                         Robolectric.buildActivity(LauncherLayoutEditorActivity.class, open(owner)).setup()) {
                LauncherHomeSurface canvas = surface(first.get());
                edit(canvas);
                done(canvas, "В общий черновик");
            }
            try (ActivityController<LauncherLayoutEditorActivity> second =
                         Robolectric.buildActivity(LauncherLayoutEditorActivity.class, open(owner)).setup()) {
                LauncherHomeSurface canvas = surface(second.get());
                Preferences prefs = ReflectionHelpers.getField(canvas, "preferences");
                assertTrue(prefs.launcherGlobalElementsJson.get().contains(ITEM));
                prefs.launcherGlobalElementsJson.set("{}");
                Button cancel = ReflectionHelpers.getField(canvas, "cancelEditorButton");
                assertTrue(cancel.performClick());
                assertTrue(second.get().isFinishing());
            }
            assertTrue(new Preferences(owner).launcherGlobalElementsJson.get().contains(ITEM));
            tap(owner, "Отмена");
            assertFalse(disk.contains(KEY));
            assertFalse(SettingsEditSession.hasLayoutDraft());
            assertEquals("", new Preferences(RuntimeEnvironment.getApplication()).launcherGlobalElementsJson.get());
        }
    }

    @Test public void expiredOwnerCannotTurnRestoredIntentIntoStandaloneWriter() {
        Intent expired;
        try (ActivityController<LauncherSettingsActivity> parent = Robolectric.buildActivity(LauncherSettingsActivity.class).setup()) {
            expired = open(parent.get());
            tap(parent.get(), "Отмена");
        }
        assertFalse(SettingsEditSession.hasOpenParent(expired, null));
        try (ActivityController<LauncherLayoutEditorActivity> child =
                     Robolectric.buildActivity(LauncherLayoutEditorActivity.class, expired).create()) {
            assertTrue(child.get().isFinishing());
            assertNull(SettingsEditSession.find(child.get()));
        }
        assertFalse(disk.contains(KEY));
    }

    @Test public void allEditingModesStayInTheSettingsTask() {
        try (ActivityController<LauncherSettingsActivity> parent = Robolectric.buildActivity(LauncherSettingsActivity.class).setup()) {
            LauncherSettingsActivity owner = parent.get();
            for (String extra : new String[]{LauncherActivity.EXTRA_EDIT_MODE, LauncherActivity.EXTRA_SHOW_WIDGET_CATALOG,
                    LauncherActivity.EXTRA_EDIT_MEDIA_CONTENT, LauncherActivity.EXTRA_EDIT_NAVIGATION_CONTENT,
                    LauncherActivity.EXTRA_EDIT_ACTIONS_CONTENT}) {
                owner.startActivity(new Intent(owner, LauncherActivity.class).putExtra(extra, true));
                Intent next = Shadows.shadowOf(owner).getNextStartedActivity();
                assertEquals(extra, LauncherLayoutEditorActivity.class.getName(), next.getComponent().getClassName());
                assertTrue(extra, next.getBooleanExtra(extra, false));
                assertTrue(extra, SettingsEditSession.hasOpenParent(next, null));
            }
        }
    }

    @Test public void changedDiskKeepsEditorOpenWithoutOverwritingTheOtherLayout() {
        try (ActivityController<LauncherSettingsActivity> parent = Robolectric.buildActivity(LauncherSettingsActivity.class).setup();
             ActivityController<LauncherLayoutEditorActivity> child = Robolectric.buildActivity(
                     LauncherLayoutEditorActivity.class, open(parent.get())).setup()) {
            LauncherHomeSurface canvas = surface(child.get());
            edit(canvas);
            assertTrue(disk.edit().putString(KEY, "{}").commit());
            done(canvas, "В общий черновик");
            assertFalse(child.get().isFinishing());
            assertTrue(SettingsEditSession.find(child.get()).dirty());
            assertEquals("{}", disk.getString(KEY, null));
        }
    }

    @Test public void ordinaryHomeHasNoDraftTokenAndDirectEditCommitsWithoutParent() {
        try (ActivityController<LauncherSettingsActivity> parent = Robolectric.buildActivity(LauncherSettingsActivity.class).setup()) {
            tap(parent.get(), "Открыть рабочий стол");
            Intent intent = Shadows.shadowOf(parent.get()).getNextStartedActivity();
            assertEquals(LauncherActivity.class.getName(), intent.getComponent().getClassName());
            assertFalse(SettingsEditSession.hasOpenParent(intent, null));
            intent.putExtra(LauncherActivity.EXTRA_EDIT_MODE, true);
            try (ActivityController<LauncherActivity> home = Robolectric.buildActivity(LauncherActivity.class, intent).setup()) {
                LauncherHomeSurface canvas = surface(home.get());
                assertFalse(SettingsEditSession.find(home.get()).isNested());
                edit(canvas);
                done(canvas, "Сохранить");
                assertTrue(disk.contains(KEY));
            }
            tap(parent.get(), "Отмена");
            assertTrue(disk.contains(KEY));
        }
    }
}
