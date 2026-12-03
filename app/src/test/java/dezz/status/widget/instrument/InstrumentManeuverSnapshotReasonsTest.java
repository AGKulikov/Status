/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import android.app.Application;
import dezz.status.widget.car.CarIntegration;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.navigation.ManeuverCardDiagnostics.SnapshotRejection;
import dezz.status.widget.navigation.NavigationBridgeStateStore;
import dezz.status.widget.navigation.NavigationSnapshotV2;
import dezz.status.widget.navigation.StockManeuverCardState;
import java.lang.reflect.Proxy;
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
public class InstrumentManeuverSnapshotReasonsTest {
    private Object previousIntegration, previousTelemetry;
    private String previousSession;
    private NavigationSnapshotV2 previousSnapshot;
    private InstrumentClusterView view;
    private long sequence;

    @Before public void setUp() {
        previousIntegration = ReflectionHelpers.getStaticField(CarIntegrations.class, "instance");
        previousTelemetry = ReflectionHelpers.getStaticField(InstrumentTelemetryRepository.class, "instance");
        CarIntegration fake = (CarIntegration) Proxy.newProxyInstance(CarIntegration.class.getClassLoader(),
                new Class<?>[]{CarIntegration.class}, (proxy, method, args) ->
                        method.getReturnType() == boolean.class ? false : null);
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", fake);
        ReflectionHelpers.setStaticField(InstrumentTelemetryRepository.class, "instance", null);
        previousSession = NavigationBridgeStateStore.sessionId();
        previousSnapshot = NavigationBridgeStateStore.snapshot();
        NavigationBridgeStateStore.beginSession("card_reason_test");
        view = new InstrumentClusterView(RuntimeEnvironment.getApplication(), new InstrumentPanelConfig(), false, null);
    }

    @After public void tearDown() {
        NavigationBridgeStateStore.beginSession(previousSession);
        if (previousSnapshot != null) NavigationBridgeStateStore.publishSnapshot(previousSession, previousSnapshot);
        ReflectionHelpers.setStaticField(InstrumentTelemetryRepository.class, "instance", previousTelemetry);
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", previousIntegration);
    }

    private NavigationSnapshotV2 publish(boolean active, long ageMs) {
        NavigationSnapshotV2 snapshot = new NavigationSnapshotV2(++sequence, 3,
                System.currentTimeMillis() - ageMs, active,
                Double.NaN, Double.NaN, Double.NaN, Double.NaN,
                "", "", "", "", "", -1, -1, -1, 0L, 0, "[]", "[]");
        assertTrue(NavigationBridgeStateStore.publishSnapshot("card_reason_test", snapshot));
        return snapshot;
    }

    private void refresh() {
        ReflectionHelpers.callInstanceMethod(view, "refreshNavigationSnapshot");
    }

    private void assertRejected(SnapshotRejection reason) {
        refresh();
        assertNull(ReflectionHelpers.getField(view, "navigationSnapshot"));
        assertSame(StockManeuverCardState.HIDDEN, ReflectionHelpers.getField(view, "commandCard"));
        assertEquals(reason, ReflectionHelpers.getField(view, "commandSnapshotRejection"));
    }

    @Test public void noSnapshotAndInactiveRouteAreDifferentWithoutRevivingFreeDrive() {
        assertRejected(SnapshotRejection.SNAPSHOT_ABSENT);
        publish(false, 0);
        assertRejected(SnapshotRejection.ROUTE_INACTIVE);
        // Existing ordering rejects inactivity before freshness, even when both are false.
        publish(false, 100_000);
        assertRejected(SnapshotRejection.ROUTE_INACTIVE);
    }

    @Test public void expiredAndFutureSnapshotsStayHiddenAndCurrentSnapshotStaysAccepted() {
        publish(true, 10_000);
        assertRejected(SnapshotRejection.SNAPSHOT_STALE);
        publish(true, -10_000);
        assertRejected(SnapshotRejection.SNAPSHOT_STALE);
        NavigationSnapshotV2 current = publish(true, 0);
        refresh();
        assertSame(current, ReflectionHelpers.getField(view, "navigationSnapshot"));
        assertNull(ReflectionHelpers.getField(view, "commandSnapshotRejection"));
        assertSame(StockManeuverCardState.LEGACY, ReflectionHelpers.getField(view, "commandCard"));
    }

    @Test public void expiryClearsExactlyTheSameCardAndUpdatesDiagnosticOnly() {
        NavigationSnapshotV2 current = publish(true, 0);
        refresh();
        assertSame(current, ReflectionHelpers.getField(view, "navigationSnapshot"));
        Runnable expiry = ReflectionHelpers.getField(view, "navigationExpiry");
        expiry.run();
        assertNull(ReflectionHelpers.getField(view, "navigationSnapshot"));
        assertSame(StockManeuverCardState.HIDDEN, ReflectionHelpers.getField(view, "commandCard"));
        assertEquals(SnapshotRejection.SNAPSHOT_STALE, ReflectionHelpers.getField(view, "commandSnapshotRejection"));
    }
}
