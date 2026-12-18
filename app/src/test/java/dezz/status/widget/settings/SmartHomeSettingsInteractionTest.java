/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;

import dezz.status.widget.AboutActivity;
import dezz.status.widget.HomeAssistantSettingsActivity;
import dezz.status.widget.Preferences;
import dezz.status.widget.SprutHubSettingsActivity;
import dezz.status.widget.UpdateActivity;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.CarSprutBinding;
import dezz.status.widget.car.CarSprutBindingStore;
import dezz.status.widget.car.NoCarIntegration;
import dezz.status.widget.sprut.SprutPath;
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

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,qualifiers="w1760dp-h656dp-land-mdpi")
public class SmartHomeSettingsInteractionTest {
    @Before public void setUp() {
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", new NoCarIntegration());
    }

    @Test public void removeWithNoCatalogAndNoLiveMetricHonorsCancelAndPreservesOtherTargets() throws Exception {
        CarSprutBindingStore published = new CarSprutBindingStore(new Preferences(RuntimeEnvironment.getApplication()));
        published.save(Arrays.asList(CarSprutBinding.create("demo.old", new SprutPath(1,2,3)),
                CarSprutBinding.create("demo.other", new SprutPath(4,5,6))));
        for (boolean apply : new boolean[]{false, true}) {
            try (ActivityController<SprutHubSettingsActivity> owner =
                         Robolectric.buildActivity(SprutHubSettingsActivity.class)) {
                SprutHubSettingsActivity activity = owner.setup().visible().get();
                View root = activity.findViewById(android.R.id.content);
                assertTrue(SettingsAppearance.focus(root, "Обновить показания автомобиля"));
                Button remove = find(root, "Удалить привязку · demo.old");
                assertNotNull(remove);
                remove.performClick();
                AlertDialog prompt = (AlertDialog) ShadowAlertDialog.getLatestDialog();
                assertTrue(prompt.isShowing());
                prompt.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                Shadows.shadowOf(Looper.getMainLooper()).idle();
                assertEquals(1, new CarSprutBindingStore(new Preferences(activity)).load().size());
                assertEquals(2, published.load().size());
                SettingsEditSession draft = SettingsEditSession.find(activity);
                if (apply) assertTrue(draft.apply(activity));
                draft.cancel(activity);
                assertEquals(apply ? 1 : 2, published.load().size());
            }
        }
        assertEquals("demo.other", published.load().get(0).metricId);
        assertEquals(new SprutPath(4,5,6), published.load().get(0).targetPath);
    }

    @Test public void addingToStatusBarCanOpenDeviceSearchInsteadOfConnection() {
        for (Class<? extends Activity> editor : Arrays.asList(HomeAssistantSettingsActivity.class,
                SprutHubSettingsActivity.class)) {
            Intent intent = new Intent(RuntimeEnvironment.getApplication(), editor)
                    .putExtra("dezz.status.widget.PICK_STATUS_DEVICE", true);
            try (ActivityController<?> owner = Robolectric.buildActivity(editor, intent)) {
                Activity activity = owner.setup().visible().get();
                EditText search = ReflectionHelpers.getField(activity, "search");
                View enabled = ReflectionHelpers.getField(activity, "enabled");
                assertTrue(search.isShown());
                assertFalse(enabled.isShown());
                SettingsEditorLayout.showField(enabled);
                assertTrue(enabled.isShown());
                assertFalse(search.isShown());
            }
        }
    }

    @Test public void aboutOnlyOpensUpdatesInResponseToExplicitAction() {
        try (ActivityController<AboutActivity> owner = Robolectric.buildActivity(AboutActivity.class)) {
            AboutActivity screen = owner.setup().visible().get();
            View root = screen.findViewById(android.R.id.content);
            assertNotNull(find(root, "Текст лицензии GNU GPL v3"));
            assertNull(find(root, "Обновить показания автомобиля"));
            assertNull(Shadows.shadowOf(screen).getNextStartedActivity());
            find(root, "Проверить обновления").performClick();
            assertEquals(UpdateActivity.class.getName(),
                    Shadows.shadowOf(screen).getNextStartedActivity().getComponent().getClassName());
        }
    }

    private static Button find(View root, String text) {
        if (root instanceof Button && (text.contentEquals(((TextView) root).getText())
                || text.equals(root.getContentDescription()))) return (Button) root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                Button result = find(group.getChildAt(i), text);
                if (result != null) return result;
            }
        }
        return null;
    }
}
