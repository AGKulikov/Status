/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import android.app.Application;
import android.content.Context;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.diagnostics.MainThreadWatchdog;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowSystemClock;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class ManeuverCardLayoutJournalTest {
    private Context context;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        DiagnosticJournal.initialize(context, false);
        assertTrue(DiagnosticJournal.awaitPendingWrites());
        DiagnosticJournal.clear();
        ShadowSystemClock.advanceBy(Duration.ofSeconds(60));
        resetLayoutAdmission();
    }

    private static void resetLayoutAdmission() {
        // Robolectric resets its clock between methods but retains this process-static gate.
        // A previous method at the same +60s instant must not consume this method's budget.
        ManeuverCardDiagnosticGate gate = ReflectionHelpers.getStaticField(ManeuverCardDiagnostics.class, "GATE");
        synchronized (gate) {
            boolean[] emitted = ReflectionHelpers.getField(gate, "emitted");
            int[] keys = ReflectionHelpers.getField(gate, "keys");
            int[] suppressed = ReflectionHelpers.getField(gate, "suppressed");
            long[] times = ReflectionHelpers.getField(gate, "times");
            int slot = ManeuverCardDiagnosticGate.CLUSTER_LAYOUT_SLOT;
            assertEquals(8, slot);
            assertEquals(ManeuverCardDiagnosticGate.SLOT_COUNT, emitted.length);
            assertEquals(emitted.length, keys.length);
            assertEquals(emitted.length, suppressed.length);
            assertEquals(emitted.length, times.length);
            for (int layoutSlot = slot; layoutSlot < ManeuverCardDiagnosticGate.SLOT_COUNT; layoutSlot++) {
                emitted[layoutSlot] = false;
                keys[layoutSlot] = suppressed[layoutSlot] = 0;
                times[layoutSlot] = 0L;
                assertFalse(emitted[layoutSlot]);
                assertEquals(0, suppressed[layoutSlot]);
            }
        }
    }

    @After public void tearDown() {
        DiagnosticJournal.setEnabled(context, false);
        MainThreadWatchdog.setEnabled(false);
        DiagnosticJournal.awaitPendingWrites();
        DiagnosticJournal.clear();
    }

    private void enable() {
        DiagnosticJournal.setEnabled(context, true);
        MainThreadWatchdog.setEnabled(false);
    }

    private List<String> entries() {
        return entries("LAYOUT");
    }

    private List<String> entries(String stage) {
        assertTrue(DiagnosticJournal.awaitPendingWrites());
        return DiagnosticJournal.read().stream()
                .filter(e -> e.component.equals("maneuver-consumer") && e.message.contains("stage=" + stage))
                .map(e -> e.message).collect(Collectors.toList());
    }

    @Test public void realJournalKeepsFiniteMetadataWithOptInRateLimitAndHeartbeat() {
        ManeuverCardLayoutState state = new ManeuverCardLayoutState();
        state.setLayout(Integer.MAX_VALUE, Integer.MAX_VALUE);
        ManeuverCardDiagnostics.clusterLayout(state, true, true, true, false);
        assertTrue(entries().isEmpty());
        enable();
        ManeuverCardDiagnostics.clusterLayout(state, true, true, true, false);
        for (int i = 0; i < 1000; i++) {
            state.setLayout(3, 3); // Revision churn cannot defeat admission.
            ManeuverCardDiagnostics.clusterLayout(state, true, true, true, false);
        }
        List<String> first = entries();
        assertEquals(1, first.size());
        String text = first.get(0);
        assertTrue(text, text.contains("target=CLUSTER stage=LAYOUT"));
        assertTrue(text, text.contains("cards=2plus enabled_cards=2plus last_pass=NONE"));
        assertTrue(text, text.contains("last_visited=0 last_eligible=0 last_dispatched=0"));
        assertTrue(text, text.contains("last_draw_age_ms=-1"));
        assertTrue(text, text.contains("attached=true window_visible=true sized=true editor=0"));
        assertTrue(text, text.contains("physical_pixels=unverified"));
        assertTrue(text.length() < 512);
        assertFalse(text.contains("maneuverIdentity"));
        assertFalse(text.contains("\""));
        ShadowSystemClock.advanceBy(Duration.ofSeconds(30));
        ManeuverCardDiagnostics.clusterLayout(state, true, true, true, false);
        assertEquals(2, entries().size());
        assertTrue(entries().get(1).contains("suppressed=1000"));
    }

    @Test public void observationFailureIsIsolatedAndDoesNotConsumeLayoutAdmission() {
        enable();
        ManeuverCardDiagnostics.clusterLayout(null, true, true, true, true);
        assertTrue(entries().isEmpty());
        ManeuverCardLayoutState state = new ManeuverCardLayoutState();
        state.setLayout(0, 0);
        ManeuverCardDiagnostics.clusterLayout(state, false, false, false, true);
        assertEquals(1, entries().size());
        assertTrue(entries().get(0).contains("editor=1"));
        assertTrue(entries().get(0).contains("last_pass=NONE"));
    }

    @Test public void compositeJournalHasIndependentBudgetOptInAndFinitePrivacySafeEvidence() {
        ManeuverCardLayoutState composite = new ManeuverCardLayoutState();
        composite.setLayout(2, 1);
        composite.beginDraw(true, android.os.SystemClock.elapsedRealtime());
        composite.visit(true, false);
        composite.visit(false, false);
        composite.contentAvailable();
        composite.dispatch(false);
        composite.completeDraw();
        ManeuverCardDiagnostics.clusterCompositeLayout(composite, true, true, true, false);
        assertTrue(entries("COMPOSITE_LAYOUT").isEmpty());
        enable();
        ManeuverCardDiagnostics.clusterCompositeLayout(null, true, true, true, false);
        assertTrue(entries("COMPOSITE_LAYOUT").isEmpty());
        ManeuverCardDiagnostics.clusterCompositeLayout(composite, true, true, true, false);
        ManeuverCardLayoutState standalone = new ManeuverCardLayoutState();
        standalone.setLayout(0, 0);
        ManeuverCardDiagnostics.clusterLayout(standalone, true, true, true, false);
        assertEquals(1, entries().size());
        for (int i = 0; i < 1000; i++)
            ManeuverCardDiagnostics.clusterCompositeLayout(composite, true, true, true, false);
        List<String> records = entries("COMPOSITE_LAYOUT");
        assertEquals(1, records.size());
        String text = records.get(0);
        assertTrue(text, text.contains("containers=2plus enabled_details=1"));
        assertTrue(text, text.contains("last_visited=2plus last_content_available=1 last_details_dispatched=1"));
        assertTrue(text, text.contains("last_alpha_positive_dispatches=0"));
        assertTrue(text, text.contains("render_completion=unverified physical_pixels=unverified"));
        assertTrue(text.length() < 640);
        assertFalse(text.contains("maneuverIdentity"));
        assertFalse(text.contains("private-composite-id"));
        assertFalse(text.contains("\""));
        ShadowSystemClock.advanceBy(Duration.ofSeconds(30));
        ManeuverCardDiagnostics.clusterCompositeLayout(composite, true, true, true, false);
        assertEquals(2, entries("COMPOSITE_LAYOUT").size());
        assertTrue(entries("COMPOSITE_LAYOUT").get(1).contains("suppressed=1000"));
    }

    @Test public void geometryIsOptInRateLimitedAndContainsNoLabels() {
        StockManeuverCardState card = dezz.status.widget.hud.StockManeuverCardRenderer.EDITOR_PREVIEW;
        assertTrue(card.hasMain());
        Runnable emit = () -> ManeuverCardDiagnostics.drawn(ManeuverCardDiagnostics.Target.HUD, card,
                true, true, false, true, true, true, true, false, true,
                2, 0, 108, 86, 40, 0, 34, 8, 0, 2);
        emit.run();
        assertTrue(entries("CARD_LAYOUT").isEmpty());
        enable();
        for (int i = 0; i < 100; i++) emit.run();
        List<String> logs = entries("CARD_LAYOUT");
        assertEquals(1, logs.size());
        String entry = logs.get(0);
        assertTrue(entry, entry.contains("signs=2 following=0 sign_rows=2"));
        assertTrue(entry, entry.contains("rows_px=40/0/34/8/0"));
        assertFalse(entry.contains(card.nextRoad));
        assertFalse(entry.contains(card.signs.get(0).text));
        assertFalse(entry.contains(card.distance));
    }
}
