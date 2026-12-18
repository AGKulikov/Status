/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.ColorUtils;
import dezz.status.widget.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class, qualifiers = "w1760dp-h656dp-land-mdpi")
public class SettingsStyleInteractionTest {
    @Test public void activeLabelsAndActionsRemainLegibleInBothThemes() {
        Context base = RuntimeEnvironment.getApplication();
        for (int night : new int[]{Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES}) {
            Configuration configuration = new Configuration(base.getResources().getConfiguration());
            configuration.uiMode = (configuration.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | night;
            Context c = base.createConfigurationContext(configuration);
            assertTrue(ColorUtils.calculateContrast(SettingsStyle.onAccent(c), SettingsStyle.accent(c)) >= 4.5);
            assertTrue(ColorUtils.calculateContrast(SettingsStyle.accent(c), SettingsStyle.selected(c)) >= 4.5);
            assertTrue(ColorUtils.calculateContrast(SettingsStyle.muted(c), SettingsStyle.input(c)) >= 4.5);
            assertTrue(ColorUtils.calculateContrast(SettingsStyle.ink(c), SettingsStyle.surface(c)) >= 4.5);
        }
    }

    @Test public void themeAppliesToLateRowsButLeavesPreviewsAndSelectionAlone() {
        try (ActivityController<AppCompatActivity> controller = activity()) {
            AppCompatActivity c = controller.get();
            SettingsAppearance.preferences(c).edit().putInt("textSp", 26).commit();
            LinearLayout form = new LinearLayout(c);
            TextView preview = new TextView(c);
            preview.setTag(SettingsEditorLayout.PREVIEW_TAG);
            preview.setTextColor(Color.MAGENTA);
            preview.setTextSize(11);
            form.addView(preview);
            Button tab = new Button(c);
            SettingsStyle.tab(tab, true);
            form.addView(tab);
            c.setContentView(form);
            SettingsAppearance.attach(c);
            Switch late = new Switch(c);
            late.setText("Показывать на карте");
            late.setChecked(true);
            form.addView(late, new LinearLayout.LayoutParams(-1, 32));
            Button action = new Button(c);
            form.addView(action);
            form.getViewTreeObserver().dispatchOnGlobalLayout();
            assertEquals(SettingsStyle.dp(c, 6), ((LinearLayout.LayoutParams) action.getLayoutParams()).getMarginStart());
            assertEquals(Color.MAGENTA, preview.getCurrentTextColor());
            assertEquals(11f, preview.getTextSize(), .01f);
            assertTrue(tab.isSelected());
            assertEquals(SettingsStyle.accent(c), tab.getCurrentTextColor());
            assertTrue(late.isChecked());
            assertEquals(ViewGroup.LayoutParams.WRAP_CONTENT, late.getLayoutParams().height);
            assertTrue(late.getMinHeight() >= SettingsStyle.dp(c, 52));
            assertEquals(26f, late.getTextSize(), .01f);
        }
    }

    @Test public void filledFieldHintWinsOverHeaderPreviewAndPartialMatch() {
        try (ActivityController<AppCompatActivity> controller = activity()) {
            AppCompatActivity c = controller.get();
            LinearLayout form = new LinearLayout(c);
            form.setOrientation(LinearLayout.VERTICAL);
            Button header = new Button(c);
            header.setText("Адрес");
            header.setId(R.id.settings_header);
            form.addView(header);
            TextView preview = new TextView(c);
            preview.setTag(SettingsEditorLayout.PREVIEW_TAG);
            preview.setText("Адрес");
            form.addView(preview);
            EditText partial = new EditText(c);
            partial.setHint("Адрес сервера");
            form.addView(partial);
            EditText field = new EditText(c);
            field.setText("example.test");
            field.setHint("Адрес");
            form.addView(field);
            c.setContentView(form);
            assertTrue(SettingsAppearance.focus(form, "АДРЕС"));
            assertTrue(field.hasFocus());
            assertEquals("example.test", field.getText().toString());
        }
    }

    @Test public void dialogKeepsItsListenerAndStylesTheActualPositiveButton() {
        try (ActivityController<AppCompatActivity> controller = activity()) {
            AppCompatActivity c = controller.get();
            boolean[] confirmed = {false};
            AlertDialog dialog = new SettingsDialogBuilder(c)
                    .setTitle("Изменения")
                    .setPositiveButton("Сохранить", (d, which) -> confirmed[0] = true)
                    .setNegativeButton("Отмена", null).show();
            SettingsScreensInteractionTest.idle();
            Button apply = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            assertEquals(SettingsStyle.onAccent(c), apply.getCurrentTextColor());
            assertTrue(apply.getMinHeight() >= SettingsStyle.dp(c, 48));
            apply.performClick();
            SettingsScreensInteractionTest.idle();
            assertTrue(confirmed[0]);
            assertFalse(dialog.isShowing());
        }
    }

    private static ActivityController<AppCompatActivity> activity() {
        ActivityController<AppCompatActivity> controller = Robolectric.buildActivity(AppCompatActivity.class);
        controller.get().setTheme(R.style.Theme_StatusWidget);
        return controller.create().start().resume().visible();
    }
}
