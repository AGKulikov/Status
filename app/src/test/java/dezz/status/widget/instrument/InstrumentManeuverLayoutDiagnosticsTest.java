/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import dezz.status.widget.car.CarIntegration;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.navigation.ManeuverCardLayoutState;
import dezz.status.widget.navigation.NavigationBridgeStateStore;
import dezz.status.widget.navigation.NavigationSnapshotV2;
import dezz.status.widget.navigation.StockManeuverCardState;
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
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class InstrumentManeuverLayoutDiagnosticsTest {
    private Object previousIntegration, previousTelemetry;
    private String previousSession;
    private NavigationSnapshotV2 previousSnapshot;
    private boolean previousDebug;
    private InstrumentClusterView view;
    private final InstrumentPanelConfig config = new InstrumentPanelConfig();

    @Before public void setUp() {
        previousIntegration = ReflectionHelpers.getStaticField(CarIntegrations.class, "instance");
        previousTelemetry = ReflectionHelpers.getStaticField(InstrumentTelemetryRepository.class, "instance");
        CarIntegration fake = (CarIntegration) Proxy.newProxyInstance(CarIntegration.class.getClassLoader(),
                new Class<?>[]{CarIntegration.class}, (proxy, method, args) ->
                        method.getReturnType() == boolean.class ? false : null);
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", fake);
        ReflectionHelpers.setStaticField(InstrumentTelemetryRepository.class, "instance", null);
        previousDebug = DiagnosticJournal.isEnabled();
        ReflectionHelpers.setStaticField(DiagnosticJournal.class, "enabled", false);
        previousSession = NavigationBridgeStateStore.sessionId();
        previousSnapshot = NavigationBridgeStateStore.snapshot();
        NavigationBridgeStateStore.beginSession("card_layout_test");
        view = new InstrumentClusterView(RuntimeEnvironment.getApplication(), config, false, null);
    }

    @After public void tearDown() {
        view.onDetachedFromWindow();
        NavigationBridgeStateStore.beginSession(previousSession);
        if (previousSnapshot != null) NavigationBridgeStateStore.publishSnapshot(previousSession, previousSnapshot);
        ReflectionHelpers.setStaticField(DiagnosticJournal.class, "enabled", previousDebug);
        ReflectionHelpers.setStaticField(InstrumentTelemetryRepository.class, "instance", previousTelemetry);
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", previousIntegration);
    }

    private InstrumentElementConfig card(boolean enabled) {
        InstrumentElementConfig card = new InstrumentElementConfig("private-layout-id",
                InstrumentElementType.NAV_MANEUVER_CARD, InstrumentStyleFamily.SLATE_HORIZON);
        card.enabled = enabled;
        config.elements.add(card);
        view.setConfig(config);
        return card;
    }

    private Object state(String name) {
        Object layout = ReflectionHelpers.getField(view, "commandLayout");
        return ReflectionHelpers.getField(layout, name);
    }

    private void draw(boolean sized) {
        view.layout(0, 0, sized ? 480 : 0, sized ? 180 : 0);
        Bitmap image = Bitmap.createBitmap(480, 180, Bitmap.Config.ARGB_8888);
        try { view.onDraw(new Canvas(image)); }
        finally { image.recycle(); }
    }

    private void publishAcceptedCommand() throws Exception {
        JSONObject command = new JSONObject().put("schema", 1).put("routeEpoch", 3)
                .put("visible", true).put("package", "ru.yandex.yandexnavi")
                .put("generation", 7).put("revision", 9)
                .put("main", new JSONObject().put("image", "context_ra_turn_right")
                        .put("imageVisible", true).put("distance", "600").put("unit", "м"))
                .put("auxiliary", new JSONObject());
        NavigationSnapshotV2 snapshot = new NavigationSnapshotV2(1, 3,
                System.currentTimeMillis(), true, Double.NaN, Double.NaN, Double.NaN, Double.NaN,
                "", "", "", "", "", -1, -1, -1, 0L, 0, "[]", "[]");
        snapshot = NavigationSnapshotV2.fromJson(snapshot.toJson()
                .put("maneuverCardJson", command.toString()).toString());
        assertTrue(NavigationBridgeStateStore.publishSnapshot("card_layout_test", snapshot));
        ReflectionHelpers.callInstanceMethod(view, "refreshNavigationSnapshot");
        StockManeuverCardState accepted = ReflectionHelpers.getField(view, "commandCard");
        assertTrue(accepted.visible && accepted.hasMain());
    }

    @Test public void acceptedParserWithoutCardElementStillReportsAbsentLayout() throws Exception {
        publishAcceptedCommand();
        assertEquals(0, state("configured"));
        assertEquals(ManeuverCardLayoutState.Pass.NONE, state("pass"));
        draw(true);
        assertEquals(ManeuverCardLayoutState.Pass.COMPLETE, state("pass"));
        assertEquals(0, state("visited"));
        assertEquals(0, state("dispatched"));
    }

    @Test public void zeroSizedViewDoesNotPretendItTraversedAnEnabledCard() {
        card(true);
        draw(false);
        assertEquals(1, state("configured"));
        assertEquals(1, state("enabled"));
        assertEquals(ManeuverCardLayoutState.Pass.EMPTY_VIEW, state("pass"));
        assertEquals(0, state("visited"));
        assertEquals(0, state("dispatched"));
    }

    @Test public void disabledCardIsVisitedButNotEligibleOrDispatchedEvenWithAcceptedData() throws Exception {
        InstrumentElementConfig card = card(false);
        publishAcceptedCommand();
        draw(true);
        assertFalse(card.enabled);
        assertEquals(1, state("configured"));
        assertEquals(0, state("enabled"));
        assertEquals(1, state("visited"));
        assertEquals(0, state("eligible"));
        assertEquals(0, state("dispatched"));
    }

    @Test public void currentAndMissingSnapshotsRetainTheirExistingDrawDispatchDecisions() throws Exception {
        card(true);
        draw(true);
        assertEquals(1, state("visited"));
        assertEquals(0, state("eligible"));
        // Existing drawDynamicElement handles absent navigation; dispatch does not claim output.
        assertEquals(1, state("dispatched"));
        publishAcceptedCommand();
        draw(true);
        assertEquals(1, state("eligible"));
        assertEquals(1, state("dispatched"));
        assertEquals(ManeuverCardLayoutState.Pass.COMPLETE, state("pass"));
        // Navigator's drawable package is not installed in this test; no renderer success is claimed.
    }

    @Test public void replacementAndLifecycleChangesResetPreviousTraversal() throws Exception {
        card(true);
        publishAcceptedCommand();
        draw(true);
        int revision = (Integer) state("layoutRevision");
        view.setConfig(config.copy());
        assertEquals(revision + 1, state("layoutRevision"));
        assertEquals(ManeuverCardLayoutState.Pass.NONE, state("pass"));
        assertEquals(0, state("dispatched"));
        draw(true);
        view.onWindowVisibilityChanged(View.INVISIBLE);
        assertEquals(ManeuverCardLayoutState.Pass.NONE, state("pass"));
        assertEquals(-1L, state("drawElapsed"));
        view.onWindowVisibilityChanged(View.VISIBLE);
        draw(true);
        view.layout(0, 0, 240, 90);
        assertEquals(ManeuverCardLayoutState.Pass.NONE, state("pass"));
        draw(true);
        view.onDetachedFromWindow();
        assertEquals(ManeuverCardLayoutState.Pass.NONE, state("pass"));
        assertEquals(0, state("visited"));
    }

    @Test public void inPlaceEnabledEditsAreReflectedByExistingTraversal() throws Exception {
        InstrumentElementConfig card = card(true);
        publishAcceptedCommand();
        draw(true);
        card.enabled = false;
        draw(true);
        assertEquals(1, state("configured"));
        assertEquals(0, state("enabled"));
        assertEquals(0, state("eligible"));
        assertEquals(0, state("dispatched"));
    }
}
