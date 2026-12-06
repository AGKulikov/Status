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

    private Object compositeState(String name) {
        Object layout = ReflectionHelpers.getField(view, "compositeCommandLayout");
        return ReflectionHelpers.getField(layout, name);
    }

    private InstrumentElementConfig composite(InstrumentElementType type, boolean enabled,
                                               boolean details) throws Exception {
        InstrumentElementConfig value = new InstrumentElementConfig("private-composite-id", type,
                InstrumentStyleFamily.SLATE_HORIZON);
        value.enabled = enabled;
        value.options.put("showManeuverDetails", details);
        config.elements.add(value);
        view.setConfig(config);
        return value;
    }

    private void publishLegacyDetails() throws Exception {
        NavigationSnapshotV2 snapshot = new NavigationSnapshotV2(1, 3,
                System.currentTimeMillis(), true, Double.NaN, Double.NaN, Double.NaN, Double.NaN,
                "", "", "", "", "", 300, 1500, 600, System.currentTimeMillis() + 600000,
                0, "[]", "[]");
        assertTrue(NavigationBridgeStateStore.publishSnapshot("card_layout_test", snapshot));
        ReflectionHelpers.callInstanceMethod(view, "refreshNavigationSnapshot");
        StockManeuverCardState state = ReflectionHelpers.getField(view, "commandCard");
        assertFalse(state.enabled);
    }

    private void draw(boolean sized) {
        view.layout(0, 0, sized ? 480 : 0, sized ? 180 : 0);
        Bitmap image = Bitmap.createBitmap(480, 180, Bitmap.Config.ARGB_8888);
        try { view.onDraw(new Canvas(image)); }
        finally { image.recycle(); }
    }

    private void publishAcceptedCommand() throws Exception {
        JSONObject command = acceptedCommand();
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

    private JSONObject acceptedCommand() throws Exception {
        return new JSONObject().put("schema", 1).put("routeEpoch", 3)
                .put("visible", true).put("package", "ru.yandex.yandexnavi")
                .put("generation", 7).put("revision", 9)
                .put("main", new JSONObject().put("image", "context_ra_turn_right")
                        .put("imageVisible", true).put("distance", "600").put("unit", "м"))
                .put("auxiliary", new JSONObject());
    }

    private void publishArrowSnapshot(long sequence, String command) throws Exception {
        NavigationSnapshotV2 snapshot = new NavigationSnapshotV2(sequence, 3,
                System.currentTimeMillis(), true, Double.NaN, Double.NaN, Double.NaN, Double.NaN,
                "TURN_RIGHT", "", "", "", "", 600, -1, -1, 0L, 0, "[]", "[]");
        snapshot = NavigationSnapshotV2.fromJson(snapshot.toJson()
                .put("maneuverIdentity", "synthetic-current-turn")
                .put("maneuverCardJson", command).toString());
        assertTrue(NavigationBridgeStateStore.publishSnapshot("card_layout_test", snapshot));
        ReflectionHelpers.callInstanceMethod(view, "refreshNavigationSnapshot");
    }

    private static final class ArrowCanvas extends Canvas {
        int paths, sourceBitmaps, protectedCount = -1;
        android.graphics.RectF sourceTarget;
        float[] protectedRects;
        ArrowCanvas(Bitmap target) { super(target); }
        @Override public void drawPath(android.graphics.Path path, android.graphics.Paint paint) {
            paths++;
            super.drawPath(path, paint);
        }
        @Override public void drawBitmap(Bitmap bitmap, android.graphics.Rect source,
                                         android.graphics.RectF target, android.graphics.Paint paint) {
            sourceBitmaps++;
            sourceTarget = new android.graphics.RectF(target);
            super.drawBitmap(bitmap, source, target, paint);
        }
    }

    private ArrowCanvas drawArrow() {
        view.layout(0, 0, 480, 180);
        Bitmap target = Bitmap.createBitmap(480, 180, Bitmap.Config.ARGB_8888);
        ArrowCanvas canvas = new ArrowCanvas(target);
        view.setProtectedAreasListener((rects, count, l, t, r, b) -> {
            canvas.protectedCount = count;
            canvas.protectedRects = java.util.Arrays.copyOf(rects, count * 4);
        });
        try { view.onDraw(canvas); }
        finally { target.recycle(); }
        return canvas;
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

    @Test public void compositeDetailsDrawWithoutAnyStandaloneCard() throws Exception {
        composite(InstrumentElementType.NAVIGATION_INFO, true, true);
        publishLegacyDetails();
        draw(true);
        assertEquals(0, state("configured"));
        assertEquals(0, state("dispatched"));
        assertEquals(1, compositeState("configured"));
        assertEquals(1, compositeState("enabled"));
        assertEquals(1, compositeState("visited"));
        assertEquals(1, compositeState("eligible"));
        assertEquals(1, compositeState("dispatched"));
        assertEquals(1, compositeState("alphaPositiveDispatched"));
    }

    @Test public void configuredCompositeIsNotEvidenceOfSourceOrDrawableAvailability() throws Exception {
        composite(InstrumentElementType.NAVIGATION_INFO, true, true);
        draw(true);
        assertEquals(1, compositeState("enabled"));
        assertEquals(0, compositeState("eligible"));
        assertEquals(0, compositeState("dispatched"));
        publishAcceptedCommand();
        draw(true);
        // The native drawable package is absent; parser acceptance must not pretend details drew.
        assertEquals(1, compositeState("enabled"));
        assertEquals(0, compositeState("eligible"));
        assertEquals(0, compositeState("dispatched"));
    }

    @Test public void compositeDetailsFollowExistingEnabledAndDetailsOptions() throws Exception {
        InstrumentElementConfig value = composite(InstrumentElementType.NAVIGATION_INFO, false, true);
        publishLegacyDetails();
        draw(true);
        assertEquals(1, compositeState("configured"));
        assertEquals(0, compositeState("enabled"));
        assertEquals(0, compositeState("dispatched"));
        value.enabled = true;
        value.options.put("showManeuverDetails", false);
        draw(true);
        assertEquals(1, compositeState("visited"));
        assertEquals(0, compositeState("enabled"));
        assertEquals(0, compositeState("eligible"));
        value.options.put("showManeuverDetails", true);
        draw(true);
        assertEquals(1, compositeState("enabled"));
        assertEquals(1, compositeState("dispatched"));
    }

    @Test public void compositeDispatchDoesNotClaimPositiveAlphaOrNonemptyContent() throws Exception {
        InstrumentElementConfig value = composite(InstrumentElementType.NAVIGATION_INFO, true, true);
        publishLegacyDetails();
        value.opacityPercent = 0;
        draw(true);
        assertEquals(1, compositeState("dispatched"));
        assertEquals(0, compositeState("alphaPositiveDispatched"));
        value.options.put("contentPaddingLeftPx", 10000);
        draw(true);
        assertEquals(0, compositeState("eligible"));
        assertEquals(0, compositeState("dispatched"));
    }

    @Test public void routeSummaryKeepsDetailsDisabledAndLifecycleClearsCompositeDraw() throws Exception {
        InstrumentElementConfig summary = composite(InstrumentElementType.NAVIGATION_ROUTE_SUMMARY,
                true, true);
        assertFalse(summary.options.optBoolean("showManeuverDetails"));
        publishLegacyDetails();
        draw(true);
        assertEquals(1, compositeState("configured"));
        assertEquals(0, compositeState("enabled"));
        assertEquals(0, compositeState("dispatched"));
        composite(InstrumentElementType.NAVIGATION_INFO, true, true);
        draw(true);
        assertEquals(1, compositeState("dispatched"));
        view.onWindowVisibilityChanged(View.INVISIBLE);
        assertEquals(ManeuverCardLayoutState.Pass.NONE, compositeState("pass"));
        assertEquals(0, compositeState("dispatched"));
        assertEquals(-1L, compositeState("drawElapsed"));
        view.onWindowVisibilityChanged(View.VISIBLE);
        draw(false);
        assertEquals(ManeuverCardLayoutState.Pass.EMPTY_VIEW, compositeState("pass"));
        assertEquals(2, compositeState("configured"));
        assertEquals(0, compositeState("visited"));
        assertEquals(0, compositeState("dispatched"));
    }

    @Test public void transparentReservedIconDoesNotBlockMapButPaintedIconAndBackgroundDo() throws Exception {
        InstrumentElementConfig value = composite(InstrumentElementType.NAVIGATION_INFO, true, false);
        publishLegacyDetails();
        value.options.put("showFace", false).put("showDistance", false)
                .put("showEta", false).put("showDuration", false).put("showRouteProgress", false)
                .put("showManeuverIcon", true).put("reserveManeuverIconSpace", true)
                .put("maneuverIconBackgroundColor", "#00000000")
                .put("maneuverIconBackgroundOpacityPercent", 100);
        final int[] areas = {-1};
        final float[][] rectangles = {null};
        view.setProtectedAreasListener((rects, count, l, t, r, b) -> {
            areas[0] = count;
            rectangles[0] = java.util.Arrays.copyOf(rects, count * 4);
        });
        draw(true);
        assertEquals("Reserved space without bitmap or paint is not an obstacle", 0, areas[0]);
        value.options.put("maneuverIconBackgroundColor", "#FF203040")
                .put("maneuverIconBackgroundOpacityPercent", 0);
        draw(true);
        assertEquals(0, areas[0]);
        value.options.put("maneuverIconBackgroundOpacityPercent", 100);
        draw(true);
        assertEquals(1, areas[0]);
        float[] background = rectangles[0].clone();
        value.options.put("maneuverIconBackgroundOpacityPercent", 0);
        Bitmap icon = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888);
        icon.eraseColor(android.graphics.Color.WHITE);
        ReflectionHelpers.setField(view, "navigationManeuverImage", icon);
        try {
            draw(true);
            assertEquals(1, areas[0]);
            float[] image = rectangles[0];
            assertTrue("Transparent horizontal padding must stay free", image[0] > background[0]);
            assertTrue(image[2] < background[2]);
            assertTrue("Aspect-fit image must not reserve empty vertical space", image[1] > background[1]);
            assertTrue(image[3] < background[3]);
            value.options.put("maneuverIconPaddingLeftPx", 10000);
            draw(true);
            assertEquals("Collapsed image target paints nothing", 0, areas[0]);
            value.options.put("maneuverIconPaddingLeftPx", 5);
            value.opacityPercent = 0;
            draw(true);
            assertEquals(0, areas[0]);
        } finally {
            ReflectionHelpers.setField(view, "navigationManeuverImage", null);
            icon.recycle();
        }
    }

    @Test public void liveArrowWithoutOriginalImageDoesNotSynthesizeOrReserveAnArrow() throws Exception {
        composite(InstrumentElementType.NAV_MANEUVER_ARROW, true, false);
        publishArrowSnapshot(1, "");
        ArrowCanvas canvas = drawArrow();
        assertEquals("Semantic action must not draw a live substitute", 0, canvas.paths);
        assertEquals(0, canvas.sourceBitmaps);
        assertEquals(0, canvas.protectedCount);
    }

    @Test public void editorArrowRetainsSemanticPreviewWithoutProtectingLiveMap() throws Exception {
        view.onDetachedFromWindow();
        view = new InstrumentClusterView(RuntimeEnvironment.getApplication(), config, true, null);
        composite(InstrumentElementType.NAV_MANEUVER_ARROW, true, false);
        publishArrowSnapshot(1, "");
        ArrowCanvas canvas = drawArrow();
        assertTrue("Editor retains its existing arrow preview", canvas.paths > 0);
        assertEquals(0, canvas.sourceBitmaps);
        assertEquals(0, canvas.protectedCount);
    }

    @Test public void enabledUnavailableArrowCommandCannotFallBackToLegacyArtwork() throws Exception {
        composite(InstrumentElementType.NAV_MANEUVER_ARROW, true, false);
        Bitmap icon = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888);
        try {
            String[] commands = {acceptedCommand().toString(), "{invalid-command"};
            for (int i = 0; i < commands.length; i++) {
                publishArrowSnapshot(i + 1, commands[i]);
                assertTrue(NavigationBridgeStateStore.publishManeuverArtwork("card_layout_test",
                        i + 1, "synthetic-current-turn", icon));
                ReflectionHelpers.callInstanceMethod(view, "refreshNavigationSnapshot");
                StockManeuverCardState command = ReflectionHelpers.getField(view, "commandCard");
                assertTrue(command.enabled);
                assertSame(icon, ReflectionHelpers.getField(view, "navigationManeuverImage"));
                ArrowCanvas canvas = drawArrow();
                assertEquals("Unavailable command must not fall through to a bitmap", 0, canvas.sourceBitmaps);
                assertEquals(0, canvas.paths);
                assertEquals(0, canvas.protectedCount);
            }
        } finally { icon.recycle(); }
    }

    @Test public void legacyArrowStillDrawsCurrentIdentityArtwork() throws Exception {
        InstrumentElementConfig arrow = composite(InstrumentElementType.NAV_MANEUVER_ARROW, true, false);
        arrow.width = 40;
        arrow.height = 10;
        publishArrowSnapshot(1, "");
        Bitmap icon = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888);
        try {
            assertTrue(NavigationBridgeStateStore.publishManeuverArtwork("card_layout_test",
                    1, "synthetic-current-turn", icon));
            ReflectionHelpers.callInstanceMethod(view, "refreshNavigationSnapshot");
            ArrowCanvas canvas = drawArrow();
            assertEquals(1, canvas.sourceBitmaps);
            assertEquals(0, canvas.paths);
            assertEquals(1, canvas.protectedCount);
            android.graphics.RectF target = canvas.sourceTarget;
            assertEquals(target.width(), target.height(), .001f);
            assertArrayEquals("Protect only the actual aspect-fit bitmap, without empty padding",
                    new float[]{target.left, target.top, target.right, target.bottom},
                    canvas.protectedRects, .001f);
            arrow.opacityPercent = 0;
            assertEquals(0, drawArrow().protectedCount);
        } finally { icon.recycle(); }
    }

    @Test public void availableNativeArrowStillDrawsTheSelectedResource() throws Exception {
        composite(InstrumentElementType.NAV_MANEUVER_ARROW, true, false);
        publishArrowSnapshot(1, acceptedCommand().toString());
        Object renderer = ReflectionHelpers.callInstanceMethod(view, "commandCardRenderer");
        Object resources = ReflectionHelpers.getField(renderer, "resources");
        // Supply an already resolved synthetic drawable; package trust is tested separately.
        android.content.res.Resources appResources = RuntimeEnvironment.getApplication().getResources();
        ReflectionHelpers.setField(resources, "resources", appResources);
        ReflectionHelpers.setField(resources, "configuration", appResources.getConfiguration().hashCode());
        ReflectionHelpers.setField(resources, "checkedAt", android.os.SystemClock.elapsedRealtime());
        android.util.LruCache<String, android.graphics.drawable.Drawable> cache =
                ReflectionHelpers.getField(resources, "cache");
        final int[] nativeDraws = {0};
        cache.put("context_ra_turn_right", new android.graphics.drawable.ColorDrawable(0xFFFFFFFF) {
            @Override public void draw(Canvas canvas) {
                nativeDraws[0]++;
                super.draw(canvas);
            }
        });
        ArrowCanvas canvas = drawArrow();
        assertEquals(1, nativeDraws[0]);
        assertEquals(0, canvas.paths);
        assertEquals(0, canvas.sourceBitmaps);
        assertEquals(1, canvas.protectedCount);
    }
}
