/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.app.Application;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import dezz.status.widget.SettingsHubActivity;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.NoCarIntegration;
import java.util.ArrayList;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,qualifiers="w1760dp-h656dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsHubLayoutRegressionTest {
    @Test public void renewalOnlyOpensOnTapAndNeverForwardsIncomingExtras() throws Exception {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", new NoCarIntegration());
        Application app = RuntimeEnvironment.getApplication();
        Intent incoming = SettingsHubActivity.intent(app, SettingsDestinationCatalog.Group.PHONE)
                .putExtra("destination", "iphone_renewal").putExtra("install", true);
        try (ActivityController<SettingsHubActivity> controller =
                     Robolectric.buildActivity(SettingsHubActivity.class, incoming)) {
            SettingsHubActivity activity = controller.setup().visible().get();
            ComponentName target = new ComponentName(activity, "ru.natro.renewallab.Lab");
            ActivityInfo info = activity.getPackageManager().getActivityInfo(target, 0);
            assertFalse(info.exported);
            assertTrue(info.launchMode == ActivityInfo.LAUNCH_SINGLE_TOP
                    || info.launchMode == ActivityInfo.LAUNCH_SINGLE_TASK);
            EditText search = ReflectionHelpers.getField(activity, "search");
            for (String query : new String[]{"", "mobileprovision"}) {
                search.setText(query);
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(160));
                View decor = activity.getWindow().getDecorView();
                SettingsScreensInteractionTest.measure(decor);
                ArrayList<View> rows = new ArrayList<>();
                decor.findViewsWithText(rows, "Продление приложений iPhone", View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
                assertEquals(1, rows.size());
                assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
                assertTrue(rows.get(0).performClick());
                Intent launched = Shadows.shadowOf(activity).getNextStartedActivity();
                assertNotNull(launched);
                assertEquals(target, launched.getComponent());
                assertNull(launched.getExtras());
                assertNull(launched.getData());
                controller.pause().resume();
                assertEquals(query, search.getText().toString());
                assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
            }
        }
    }

    @Test public void hubKeepsItsOwnCategoriesAndNeverAddsEditorRails() throws Exception {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        ReflectionHelpers.setStaticField(CarIntegrations.class,"instance",new NoCarIntegration());
        for(int theme : new int[]{1,2}) {
            SettingsAppearance.preferences(RuntimeEnvironment.getApplication()).edit()
                    .putInt("theme",theme).putInt("textSp",26).commit();
            try(ActivityController<SettingsHubActivity> controller=Robolectric.buildActivity(SettingsHubActivity.class)) {
                SettingsHubActivity activity=controller.setup().visible().get();
                View decor=activity.getWindow().getDecorView();
                SettingsScreensInteractionTest.measure(decor);
                SettingsScreensInteractionTest.idle();
                SettingsScreensInteractionTest.measure(decor);
                SettingsScreensInteractionTest.snapshot(decor,"SettingsHub-"+theme);
                assertNoEditorRail(activity.getWindow().getDecorView());
                Map<?,?> categories=ReflectionHelpers.getField(activity,"categoryViews");
                assertEquals(SettingsDestinationCatalog.Group.values().length,categories.size());
                for(Object category:categories.values()) {
                    View row=ReflectionHelpers.getField(category,"row");
                    assertEquals(View.VISIBLE,row.getVisibility());
                    row.performClick();
                    assertNoEditorRail(activity.getWindow().getDecorView());
                }
                controller.pause().resume();
                assertNoEditorRail(activity.getWindow().getDecorView());
            }
        }
    }
    @Test public void searchReturnsToSectionAndUsesOnlyOneVisibleBack() throws Exception {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", new NoCarIntegration());
        try (ActivityController<SettingsHubActivity> controller = Robolectric.buildActivity(SettingsHubActivity.class,
                SettingsHubActivity.intent(RuntimeEnvironment.getApplication(), SettingsDestinationCatalog.Group.PHONE))) {
            SettingsHubActivity a = controller.setup().visible().get();
            View root = a.getWindow().getDecorView();
            SettingsScreensInteractionTest.measure(root);
            EditText search = ReflectionHelpers.getField(a,"search");
            search.setText("HUD между строками");
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(180));
            SettingsScreensInteractionTest.measure(root);
            ArrayList<View> matches = new ArrayList<>();
            root.findViewsWithText(matches, "Между строками", View.FIND_VIEWS_WITH_TEXT);
            assertFalse(matches.isEmpty());
            assertNull(Shadows.shadowOf(a).getNextStartedActivity());
            a.findViewById(dezz.status.widget.R.id.settings_back_button).performClick();
            assertEquals(0, search.length());
            assertEquals(SettingsDestinationCatalog.Group.PHONE, ReflectionHelpers.getField(a,"selectedGroup"));
            assertFalse(a.isFinishing());
            assertNotNull(root.findViewWithTag("connector_phone"));
        }
    }

    @Test @Config(qualifiers="w480dp-h720dp-port-mdpi")
    public void compactMenuUsesOneFullWidthListAndBackReturnsToAllCategories() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", new NoCarIntegration());
        try (ActivityController<SettingsHubActivity> c = Robolectric.buildActivity(SettingsHubActivity.class)) {
            SettingsHubActivity a = c.setup().visible().get();
            View index = ReflectionHelpers.getField(a,"categoryScroll");
            View detail = ReflectionHelpers.getField(a,"contentScroll");
            assertTrue(index.isShown());
            assertFalse(detail.isShown());
            Map<?,?> entries = ReflectionHelpers.getField(a,"categoryViews");
            View item = ReflectionHelpers.getField(entries.get(SettingsDestinationCatalog.Group.HUD),"row");
            item.performClick();
            assertTrue(detail.isShown());
            assertFalse(index.isShown());
            assertNotNull(detail.findViewWithTag("panel_hud"));
            a.getOnBackPressedDispatcher().onBackPressed();
            assertTrue(index.isShown());
            assertFalse(detail.isShown());
            assertFalse(a.isFinishing());
        }
    }
    private static void assertNoEditorRail(View view) {
        assertFalse("Hub sidebar and content must not be regrouped",view instanceof SettingsEditorLayout);
        if(view instanceof ViewGroup) for(int i=0;i<((ViewGroup)view).getChildCount();i++)
            assertNoEditorRail(((ViewGroup)view).getChildAt(i));
    }
}
