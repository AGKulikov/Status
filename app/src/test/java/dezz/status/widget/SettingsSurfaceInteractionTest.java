/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.app.Application;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;
import dezz.status.widget.databinding.ActivityMainBinding;
import dezz.status.widget.launcher.vehicle.VehicleInfoPanelConfig;
import dezz.status.widget.settings.SettingsAppearance;
import dezz.status.widget.settings.SettingsEditSession;
import dezz.status.widget.settings.SettingsStyle;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class, qualifiers="sw656dp-w1760dp-h656dp-land-notnight-mdpi")
public class SettingsSurfaceInteractionTest {
    @Test public void wideDisplayUsesAllFourStatusSections() {
        ContextThemeWrapper context = new ContextThemeWrapper(
                RuntimeEnvironment.getApplication(), R.style.Theme_StatusWidget);
        ActivityMainBinding screen = ActivityMainBinding.inflate(LayoutInflater.from(context));
        assertNotNull(screen.sectionGeneral.statusExample);
        assertNotNull(screen.sectionPosition.widgetAlignRightSwitch);
        assertSame(screen.sectionGeneral.getRoot().getParent(), screen.sectionPosition.getRoot().getParent());
        assertSame(screen.sectionGeneral.getRoot().getParent(), screen.sectionAppearance.getRoot().getParent());
        assertSame(screen.sectionGeneral.getRoot().getParent(), screen.sectionLayout.getRoot().getParent());
    }

    @Test public void resetColorsAndSensorFieldsIndependently() {
        VehicleInfoPanelConfig.Metric m = new VehicleInfoPanelConfig().metric("ISensor.speed");
        assertNotNull(m);
        m.offset = 2.5;
        m.multiplier = 1.5;
        m.decimals = 3;
        m.labelOverride = "Моя скорость";
        m.unitOverride = "mph";
        m.valueColor = "#1308EA";
        m.labelColor = "#131113";
        m.warningColor = "#118811";
        m.speedLimitThresholdKmh = 14;
        VehicleInfoPanelSettingsActivity.resetMetricColors(m);
        assertEquals("#FFFFFF", m.valueColor);
        assertEquals("#AEB9C8", m.labelColor);
        assertEquals("#FF3B30", m.warningColor);
        assertEquals(3, m.decimals);
        assertEquals("Моя скорость", m.labelOverride);
        assertEquals("mph", m.unitOverride);
        assertEquals(2.5, m.offset, 0.0);
        assertEquals(1.5, m.multiplier, 0.0);
        m.valueColor = "#888888";
        VehicleInfoPanelSettingsActivity.resetMetricParameters(m);
        assertEquals("#888888", m.valueColor);
        assertEquals(14, m.speedLimitThresholdKmh);
        assertEquals("", m.labelOverride);
        assertEquals("", m.unitOverride);
        assertEquals(0, m.offset, 0.0);
        assertEquals(1, m.multiplier, 0.0);
    }

    @Test public void styleLibraryDoesNotOfferUserProfileManagement() {
        Application app = RuntimeEnvironment.getApplication();
        for (boolean builtin : new boolean[]{false, true}) {
            Intent intent = new Intent(app, PresetsActivity.class)
                    .putExtra(PresetsActivity.EXTRA_BUILTIN_STYLES, builtin);
            try (ActivityController<PresetsActivity> c = Robolectric.buildActivity(PresetsActivity.class, intent).setup()) {
                PresetsActivity a = c.get();
                RecyclerView list = a.findViewById(R.id.presetsList);
                assertEquals(builtin ? Presets.ALL.size() : UserPresets.list(a).size(), list.getAdapter().getItemCount());
                View actions = (View) a.findViewById(R.id.presetsSaveCurrentButton).getParent();
                assertEquals(builtin ? View.GONE : View.VISIBLE, actions.getVisibility());
            }
        }
    }

    @Test @SuppressWarnings({"rawtypes", "unchecked"})
    public void exclusionsFilterLateRowsKeepSelectionAndRespectForcedTheme() {
        Application app = RuntimeEnvironment.getApplication();
        Preferences saved = new Preferences(app);
        saved.hideInPackages.set(Collections.singleton("example.global"));
        for (int theme : new int[]{2, 1}) {
            SettingsAppearance.preferences(app).edit().putInt("theme", theme).putInt("textSp", 26).commit();
            Intent intent = new Intent(app, AppSelectionActivity.class)
                    .putExtra(AppSelectionActivity.EXTRA_PREF_KEY, saved.hideListKeyFor(BrickType.TIME));
            try (ActivityController<AppSelectionActivity> c = Robolectric.buildActivity(AppSelectionActivity.class, intent).setup()) {
                AppSelectionActivity a = c.get();
                SettingsEditSession session = SettingsEditSession.find(a);
                assertNotNull(session);
                EditText query = a.findViewById(R.id.appSearch);
                query.setText("НАВИ");
                a.showApps(Arrays.asList(new AppSelectionActivity.AppEntry("example.navi", "Навигатор", null),
                        new AppSelectionActivity.AppEntry("example.player", "Плеер", null)));
                RecyclerView list = a.findViewById(R.id.appList);
                RecyclerView.Adapter rows = list.getAdapter();
                assertEquals(1, rows.getItemCount());
                RecyclerView.ViewHolder holder = rows.createViewHolder(list, 0);
                rows.bindViewHolder(holder, 0);
                TextView name = holder.itemView.findViewById(R.id.appName);
                int background = ((ColorDrawable) a.findViewById(R.id.contentLayout).getBackground()).getColor();
                assertEquals(SettingsStyle.background(a), background);
                assertTrue(ColorUtils.calculateContrast(name.getCurrentTextColor(), background) >= 4.5);
                assertFalse(session.dirty());
                holder.itemView.performClick();
                assertTrue(session.dirty());
                query.setText("example.navi");
                rows.bindViewHolder(holder, 0);
                assertTrue(((CheckBox) holder.itemView.findViewById(R.id.appCheckBox)).isChecked());
                assertEquals(Collections.singleton("example.global"), new Preferences(a).hideInPackages.get());
                session.cancel(a);
            }
            assertEquals(Collections.singleton("example.global"), saved.hideInPackages.get());
            assertTrue(new Preferences.StringSet(saved, saved.hideListKeyFor(BrickType.TIME)).get().isEmpty());
        }
    }
}
