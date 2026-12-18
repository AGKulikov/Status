/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.app.Application;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import dezz.status.widget.IntentScenarioSettingsActivity;
import dezz.status.widget.LauncherActivity;
import dezz.status.widget.LauncherSettingsActivity;
import dezz.status.widget.PhoneAppIconsActivity;
import dezz.status.widget.PhoneConnectorSettingsActivity;
import dezz.status.widget.PhoneNotificationAutomationSettingsActivity;
import dezz.status.widget.PhoneNotificationLayoutEditorActivity;
import dezz.status.widget.Preferences;
import dezz.status.widget.ScenarioSettingsActivity;
import dezz.status.widget.SettingsHubActivity;
import dezz.status.widget.car.CarControlState;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.NoCarIntegration;
import dezz.status.widget.driver.DriverPanelActionExecutor;
import dezz.status.widget.launcher.LauncherShortcutStore;
import dezz.status.widget.launcher.panels.PanelContentEditOverlay;
import dezz.status.widget.phone.PhoneNotificationAutomation;
import dezz.status.widget.phone.PhoneNotificationCardView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class, qualifiers = "w1760dp-h656dp-land-mdpi")
public final class ScenarioPhoneRoutesInteractionTest {
    @Before public void setup() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", new NoCarIntegration());
    }

    @Test public void driverPanelOpensFiveDistinctDestinationsForExistingKeys() {
        Application app = RuntimeEnvironment.getApplication();
        DriverPanelActionExecutor executor = new DriverPanelActionExecutor(app, new Preferences(app),
                new DriverPanelActionExecutor.Host() {
                    public void showAllApps(View anchor) { fail("Unexpected app list"); }
                    public void showFavorites(String id, View anchor) { fail("Unexpected favorites"); }
                    public void triggerStockClimate() { fail("Unexpected climate control"); }
                    public CarControlState carControlState(String id) { return null; }
                });
        Intent menu = launch(app, executor, "widget_settings", SettingsHubActivity.class);
        assertFalse(menu.hasExtra(SettingsHubActivity.EXTRA_GROUP));
        launch(app, executor, "home_settings", LauncherSettingsActivity.class);
        Intent edit = launch(app, executor, "edit_home", LauncherActivity.class);
        assertTrue(edit.getBooleanExtra(LauncherActivity.EXTRA_EDIT_MODE, false));
        launch(app, executor, "scenarios", ScenarioSettingsActivity.class);
        launch(app, executor, "intent_scenarios", IntentScenarioSettingsActivity.class);
    }

    @Test public void emptyScenarioListAndAdvancedEditorAreOnOnePage() {
        try (ActivityController<ScenarioSettingsActivity> owner =
                     Robolectric.buildActivity(ScenarioSettingsActivity.class).setup()) {
            View root = owner.get().findViewById(android.R.id.content);
            assertNull(find(root, SettingsEditorLayout.class, null));
            assertNotNull(find(root, TextView.class, "Сценариев пока нет."));
            assertTrue(button(root, "Добавить сценарий").isEnabled());
            button(root, "Расширенный редактор сценариев").performClick();
            AlertDialog dialog = (AlertDialog) ShadowAlertDialog.getLatestDialog();
            assertNotNull(dialog);
            assertNotNull(find(dialog.getWindow().getDecorView(), EditText.class, null));
            dialog.cancel();
            button(root, "Внешние команды").performClick();
            Intent link = Shadows.shadowOf(owner.get()).getNextStartedActivity();
            assertEquals(IntentScenarioSettingsActivity.class.getName(), link.getComponent().getClassName());
        }
    }

    @Test public void notificationSettingsStartWithDestinationsAndLinkDirectlyToFiltersAndIcons() {
        try (ActivityController<PhoneNotificationAutomationSettingsActivity> owner =
                     Robolectric.buildActivity(PhoneNotificationAutomationSettingsActivity.class).setup()) {
            View root = owner.get().findViewById(android.R.id.content);
            measure(root);
            assertTrue(button(root, "Где показывать").isSelected());
            assertNotNull(button(root, "Показывать в строке состояния"));
            assertNotNull(button(root, "Показывать во всплывающем окне"));
            button(root, "Выбрать приложения iPhone").performClick();
            Intent filter = Shadows.shadowOf(owner.get()).getNextStartedActivity();
            assertEquals(PhoneConnectorSettingsActivity.class.getName(), filter.getComponent().getClassName());
            assertTrue(filter.getBooleanExtra("dezz.status.widget.extra.CHOOSE_IPHONE_APPS", false));
            button(root, "Значки приложений").performClick();
            Intent icons = Shadows.shadowOf(owner.get()).getNextStartedActivity();
            assertEquals(PhoneAppIconsActivity.class.getName(), icons.getComponent().getClassName());
            button(root, "Когда отложить").performClick();
            assertTrue(button(root, "Когда отложить").isSelected());
        }
    }

    @Test public void gridAndCleanSampleShareTheSameNotificationAndCenteringHasItsOwnTab() {
        Intent intent = PhoneNotificationLayoutEditorActivity.intent(RuntimeEnvironment.getApplication(),
                PhoneNotificationAutomation.OVERLAY_ID);
        try (ActivityController<PhoneNotificationLayoutEditorActivity> owner =
                     Robolectric.buildActivity(PhoneNotificationLayoutEditorActivity.class, intent).setup()) {
            View root = owner.get().findViewById(android.R.id.content);
            measure(root);
            assertNull(find(root, SettingsPreviewView.class, null));
            PhoneNotificationCardView card = find(root, PhoneNotificationCardView.class, null);
            PanelContentEditOverlay grid = find(root, PanelContentEditOverlay.class, null);
            assertNotNull(card);
            assertNotNull(grid);
            assertEquals(View.VISIBLE, grid.getVisibility());
            assertEquals(card.getWidth() * card.getScaleX(), grid.getWidth(), 1f);
            button(root, "Сетка редактирования").performClick();
            assertEquals(View.GONE, grid.getVisibility());
            assertSame(card, owner.get().settingsPreview());
            button(root, "Сетка редактирования").performClick();
            assertEquals(View.VISIBLE, grid.getVisibility());
            button(root, "Положение").performClick();
            measure(root);
            assertTrue(button(root, "Положение").isSelected());
            assertNotNull(button(root, "По центру экрана по горизонтали"));
            assertNotNull(button(root, "По центру экрана по вертикали"));
        }
    }

    private static Intent launch(Application app, DriverPanelActionExecutor executor,
                                 String key, Class<?> target) {
        LauncherShortcutStore.Shortcut shortcut = new LauncherShortcutStore.Shortcut();
        shortcut.target = key;
        executor.execute(shortcut);
        Intent intent = Shadows.shadowOf(app).getNextStartedActivity();
        assertNotNull(key, intent);
        assertEquals(key, target.getName(), intent.getComponent().getClassName());
        return intent;
    }

    private static void measure(View root) {
        root.measure(View.MeasureSpec.makeMeasureSpec(1760, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(656, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1760, 656);
    }

    private static Button button(View root, String prefix) {
        Button button = find(root, Button.class, prefix);
        assertNotNull(prefix, button);
        return button;
    }

    private static <T extends View> T find(View root, Class<T> type, String prefix) {
        if (root.getVisibility() != View.VISIBLE) return null;
        if (type.isInstance(root) && (prefix == null || root instanceof TextView
                && ((TextView) root).getText().toString().startsWith(prefix))) return type.cast(root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                T found = find(group.getChildAt(i), type, prefix);
                if (found != null) return found;
            }
        }
        return null;
    }
}
