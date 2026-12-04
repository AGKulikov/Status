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
        assertTrue(DiagnosticJournal.awaitPendingWrites());
        return DiagnosticJournal.read().stream()
                .filter(e -> e.component.equals("maneuver-consumer") && e.message.contains("stage=LAYOUT"))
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
}
