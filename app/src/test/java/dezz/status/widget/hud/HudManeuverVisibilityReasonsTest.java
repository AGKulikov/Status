/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.hud;

import android.app.Application;
import android.os.SystemClock;
import dezz.status.widget.automation.AutomationContract;
import dezz.status.widget.automation.AutomationStateStore;
import dezz.status.widget.car.CarIntegration;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.navigation.ManeuverCardDiagnostics.Visibility;
import java.lang.reflect.Proxy;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;
import static org.junit.Assert.*;

/** Exercise the real ordered view guards, including the boolean used by draw and hit testing. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class HudManeuverVisibilityReasonsTest {
    private Object previousIntegration;
    private HudPanelConfig panel;
    private HudRuntimeData data;
    private HudElementConfig card;
    private HudCanvasView live, editor;

    @Before public void setUp() {
        previousIntegration = ReflectionHelpers.getStaticField(CarIntegrations.class, "instance");
        CarIntegration fake = (CarIntegration) Proxy.newProxyInstance(CarIntegration.class.getClassLoader(),
                new Class<?>[]{CarIntegration.class}, (proxy, method, args) ->
                        method.getReturnType() == boolean.class ? false : null);
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", fake);
        panel = new HudPanelConfig();
        card = new HudElementConfig("test_card", HudElementType.NAV_COMBINED);
        panel.elements.add(card);
        data = new HudRuntimeData(RuntimeEnvironment.getApplication(), panel, () -> { });
        live = new HudCanvasView(RuntimeEnvironment.getApplication(), panel, data, false, null);
        editor = new HudCanvasView(RuntimeEnvironment.getApplication(), panel, data, true, null);
    }

    @After public void tearDown() {
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", previousIntegration);
    }

    private void assertReason(HudCanvasView view, HudElementConfig item, Visibility expected) {
        Visibility reason = ReflectionHelpers.callInstanceMethod(view, "drawVisibility",
                ClassParameter.from(HudElementConfig.class, item));
        assertEquals(expected, reason);
        boolean draws = ReflectionHelpers.callInstanceMethod(view, "shouldDraw",
                ClassParameter.from(HudElementConfig.class, item));
        assertEquals(expected == Visibility.ELIGIBLE, draws);
    }

    private void automation(JSONObject patch) throws Exception {
        AutomationStateStore state = ReflectionHelpers.getField(data, "retainedAutomation");
        state.apply(AutomationContract.SCOPE_HUD, card.automationId, patch);
    }

    private HudVolumeVisibility showVolume() {
        HudVolumeVisibility volume = ReflectionHelpers.getField(data, "volumeVisibility");
        volume.sample(3, SystemClock.elapsedRealtime());
        volume.sample(4, SystemClock.elapsedRealtime());
        return volume;
    }

    @Test public void firstActualGuardWinsWithoutChangingLiveDrawEligibility() throws Exception {
        card.enabled = false;
        card.options.put("hideDuringVolume", true);
        HudVolumeVisibility volume = showVolume();
        automation(new JSONObject().put("visible", false));
        assertReason(live, card, Visibility.DISABLED);
        card.enabled = true;
        assertReason(live, card, Visibility.TRANSIENT_HIDDEN);
        volume.reset();
        assertReason(live, card, Visibility.AUTOMATION_HIDDEN);
        automation(new JSONObject().put("visible", true));
        assertReason(live, card, Visibility.NAVIGATION_UNAVAILABLE);
        ReflectionHelpers.setField(data, "navigation", HudNavigationState.editorManeuverCardPreview());
        assertReason(live, card, Visibility.ELIGIBLE);
    }

    @Test public void editorKeepsSourceLessCardSelectableButRespectsDisabledAndAutomation() throws Exception {
        card.options.put("hideDuringVolume", true).put("hideWhenInactive", true).put("hideWhenEmpty", true);
        showVolume();
        assertReason(editor, card, Visibility.ELIGIBLE);
        assertReason(live, card, Visibility.TRANSIENT_HIDDEN);
        automation(new JSONObject().put("visible", false));
        assertReason(editor, card, Visibility.AUTOMATION_HIDDEN);
        card.enabled = false;
        assertReason(editor, card, Visibility.DISABLED);
    }

    @Test public void absentNavigationPrecedesGenericInactiveAndEmptyGuards() throws Exception {
        card.options.put("hideWhenInactive", true).put("hideWhenEmpty", true);
        assertReason(live, card, Visibility.NAVIGATION_UNAVAILABLE);
        assertReason(editor, card, Visibility.ELIGIBLE);
    }

    @Test public void explicitEmptyTextHasItsOwnReasonAndEditorStillIgnoresIt() throws Exception {
        ReflectionHelpers.setField(data, "navigation", HudNavigationState.editorManeuverCardPreview());
        card.options.put("hideWhenInactive", true).put("hideWhenEmpty", true);
        automation(new JSONObject().put("visible", true).put("text", ""));
        assertReason(live, card, Visibility.EMPTY);
        assertReason(editor, card, Visibility.ELIGIBLE);
        automation(new JSONObject().put("text", "test"));
        assertReason(live, card, Visibility.ELIGIBLE);
    }

    @Test public void sharedNonCardGuardsKeepTheirBooleanContract() throws Exception {
        HudElementConfig title = new HudElementConfig("test_media", HudElementType.MEDIA_TITLE);
        assertReason(live, title, Visibility.MEDIA_UNAVAILABLE);
        assertReason(editor, title, Visibility.ELIGIBLE);
        ReflectionHelpers.setField(data, "navigation", HudNavigationState.editorManeuverCardPreview());
        HudElementConfig speed = new HudElementConfig("test_speed", HudElementType.NAV_SPEED);
        speed.options.put("hideAboveThreshold", true).put("yellowThreshold", 71);
        assertReason(live, speed, Visibility.ABOVE_THRESHOLD);
        speed.options.put("yellowThreshold", 72);
        assertReason(live, speed, Visibility.ELIGIBLE);
    }
}
