/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import dezz.status.widget.FavoriteRoutesSettingsActivity;
import dezz.status.widget.InformationPanelSettingsActivity;
import dezz.status.widget.Preferences;
import dezz.status.widget.PopupSettingsActivity;
import dezz.status.widget.popup.PopupOverlayConfig;
import dezz.status.widget.popup.PopupOverlayConfigStore;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.NoCarIntegration;
import dezz.status.widget.launcher.information.InformationPanelConfig;
import dezz.status.widget.launcher.information.InformationPanelConfigStore;
import dezz.status.widget.launcher.routes.FavoriteRouteConfig;
import dezz.status.widget.launcher.routes.FavoriteRoutesConfigStore;
import java.time.Duration;
import java.util.Arrays;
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

/** Both former three-pane editors use one form and one independent preview on a wide head unit. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class, qualifiers = "w1760dp-h656dp-land-mdpi")
public final class SettingsPanelFormsInteractionTest {
    @Before public void setup() {
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", new NoCarIntegration());
        SettingsAppearance.preferences(RuntimeEnvironment.getApplication())
                .edit().putInt("textSp", 26).commit();
    }

    @Test public void selectRouteThenSaveImmediatelyUsesTheSelectedRouteAndLatestKeystroke() {
        FavoriteRoutesConfigStore saved = new FavoriteRoutesConfigStore(new Preferences(RuntimeEnvironment.getApplication()));
        FavoriteRouteConfig home = saved.defaultNew();
        home.title = "Домой";
        FavoriteRouteConfig work = saved.defaultNew();
        work.title = "Работа";
        saved.save(Arrays.asList(home, work));
        try (ActivityController<FavoriteRoutesSettingsActivity> owner =
                     Robolectric.buildActivity(FavoriteRoutesSettingsActivity.class)) {
            FavoriteRoutesSettingsActivity activity = owner.setup().visible().get();
            View root = checkForm(activity);
            assertNull(find(root, EditText.class, "Домой"));
            assertNotNull(find(root, Button.class, "Добавить маршрут"));
            View edit = find(root, Button.class, "Изменить Работа");
            assertNotNull(edit);
            assertTrue(edit.isShown());
            edit.performClick();
            layout(root);
            assertTrue(find(root, Button.class, "Изменить Работа").isShown());
            EditText title = find(root, EditText.class, "Работа");
            assertNotNull(title);
            assertTrue(title.isShown());
            title.setText("Офис");
            // No idle or pause here. A pending debounce must not swallow the final edit.
            find(root, Button.class, "Сохранить").performClick();
            assertTrue(SettingsEditSession.find(activity).isClosed());
            assertEquals("Домой", saved.load().get(0).title);
            assertEquals("Офис", saved.load().get(1).title);
            assertEquals(work.id, saved.load().get(1).id);
        }
    }

    @Test public void oneWindowOpensTilesAndMultipleWindowsOfferNames() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        PopupOverlayConfigStore windows = new PopupOverlayConfigStore(new Preferences(app));
        PopupOverlayConfig home = PopupOverlayConfig.create("home", "Дом", 0);
        PopupOverlayConfig work = PopupOverlayConfig.create("work", "Работа", 1);
        windows.save(java.util.Collections.singletonList(home));
        try (ActivityController<PopupSettingsActivity> owner =
                     Robolectric.buildActivity(PopupSettingsActivity.class)) {
            View root = owner.setup().visible().get().getWindow().getDecorView();
            layout(root);
            assertTrue(find(root, Button.class, "Плитки").isSelected());
            assertTrue(find(root, Button.class, "Добавить окно").isShown());
            assertTrue(find(root, Button.class, "Меню окна").isShown());
            assertTrue(find(root, Button.class, "+ MQTT").isShown());
        }
        windows.save(Arrays.asList(home, work));
        try (ActivityController<PopupSettingsActivity> owner =
                     Robolectric.buildActivity(PopupSettingsActivity.class)) {
            PopupSettingsActivity activity = owner.setup().visible().get();
            View root = activity.getWindow().getDecorView();
            layout(root);
            assertNull(find(root, Button.class, "+ MQTT"));
            assertTrue(find(root, Button.class, "Дом").isShown());
            find(root, Button.class, "Работа").performClick();
            Intent editor = Shadows.shadowOf(activity).getNextStartedActivity();
            assertEquals(work.id, editor.getStringExtra(PopupSettingsActivity.EXTRA_OVERLAY_ID));
        }
    }

    @Test public void emptyPreviewCollapsesAndReturnsWithTheLastEnabledRoute() {
        FavoriteRoutesConfigStore saved = new FavoriteRoutesConfigStore(new Preferences(RuntimeEnvironment.getApplication()));
        FavoriteRouteConfig route = saved.defaultNew();
        route.title = "Работа";
        saved.save(java.util.Collections.singletonList(route));
        try (ActivityController<FavoriteRoutesSettingsActivity> owner =
                     Robolectric.buildActivity(FavoriteRoutesSettingsActivity.class)) {
            FavoriteRoutesSettingsActivity activity = owner.setup().visible().get();
            View root = checkForm(activity);
            Button toggle = find(root, Button.class, "Показывать маршрут Работа");
            assertNotNull(toggle);
            toggle.performClick();
            layout(root);
            assertFalse(activity.settingsPreview().isShown());
            assertTrue(toggle.isShown());
            toggle.performClick();
            layout(root);
            assertTrue(activity.settingsPreview().isShown());
            find(root, Button.class, "Отмена").performClick();
            assertTrue(saved.load().get(0).enabled);
        }
    }

    @Test public void searchEditsTheRealStatusAndOuterCancelLeavesStorageUntouched() {
        Application app = RuntimeEnvironment.getApplication();
        InformationPanelConfigStore saved = new InformationPanelConfigStore(new Preferences(app));
        InformationPanelConfig source = new InformationPanelConfig();
        source.add(InformationPanelConfig.Item.system("clock", "Часы", "", "text"));
        saved.save(source);
        SharedPreferences disk = app.createDeviceProtectedStorageContext()
                .getSharedPreferences(app.getPackageName() + "_preferences", 0);
        String before = disk.getString("launcherInformationConfigJson", null);
        assertNotNull(before);
        Intent search = new Intent(app, InformationPanelSettingsActivity.class)
                .putExtra(SettingsAppearance.EXTRA_FOCUS, "Своя подпись")
                .putExtra(SettingsSearchNavigator.EXTRA_ROUTE, "editItem");
        try (ActivityController<InformationPanelSettingsActivity> owner =
                     Robolectric.buildActivity(InformationPanelSettingsActivity.class, search)) {
            InformationPanelSettingsActivity activity = owner.setup().visible().get();
            View root = checkForm(activity);
            AlertDialog dialog = (AlertDialog) ShadowAlertDialog.getLatestDialog();
            assertNotNull(dialog);
            View body = dialog.getWindow().getDecorView();
            layout(body);
            EditText name = find(body, EditText.class, "Своя подпись");
            assertNotNull(name);
            name.setText("Время");
            Button save = find(body, Button.class, "Сохранить");
            assertNotNull(save);
            assertTrue(save.isShown());
            save.performClick();
            idle();
            assertFalse(dialog.isShowing());
            InformationPanelConfigStore draft = new InformationPanelConfigStore(new Preferences(activity));
            assertEquals("Время", draft.load().items().get(0).displayLabel());
            assertEquals(before, disk.getString("launcherInformationConfigJson", null));
            find(root, Button.class, "Отмена").performClick();
            owner.pause().stop();
            assertEquals("Часы", saved.load().items().get(0).displayLabel());
        }
    }

    private static View checkForm(Activity activity) {
        View root = activity.findViewById(android.R.id.content);
        idle();
        layout(root);
        assertEquals(1, count(root, SettingsEditorLayout.class));
        assertEquals(1, count(root, ScrollView.class));
        View preview = ((SettingsPreviewProvider) activity).settingsPreview();
        assertNotNull(preview);
        assertTrue(preview.isShown());
        assertTrue(preview.getWidth() > 0);
        return root;
    }

    private static void layout(View view) {
        for (int i = 0; i < 2; i++) {
            view.measure(View.MeasureSpec.makeMeasureSpec(1760, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(656, View.MeasureSpec.EXACTLY));
            view.layout(0, 0, 1760, 656);
            idle();
        }
    }

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(32));
    }

    private static int count(View view, Class<?> type) {
        if (SettingsEditorLayout.PREVIEW_TAG.equals(view.getTag())) return 0;
        int n = type.isInstance(view) ? 1 : 0;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) n += count(group.getChildAt(i), type);
        }
        return n;
    }

    private static <T extends TextView> T find(View view, Class<T> type, String label) {
        if (SettingsEditorLayout.PREVIEW_TAG.equals(view.getTag())) return null;
        if (type.isInstance(view) && (label.equals(type.cast(view).getText().toString())
                || label.equals(view.getContentDescription()))) return type.cast(view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                T found = find(group.getChildAt(i), type, label);
                if (found != null) return found;
            }
        }
        return null;
    }
}
