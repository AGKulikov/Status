/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import org.junit.Test;
import static org.junit.Assert.*;

public class ManeuverCardLayoutStateTest {
    @Test public void configuredCardIsNotEvidenceOfDrawOrPixels() {
        ManeuverCardLayoutState state = new ManeuverCardLayoutState();
        state.setLayout(1, 1);
        assertEquals(1, state.configured);
        assertEquals(1, state.enabled);
        assertEquals(ManeuverCardLayoutState.Pass.NONE, state.pass);
        assertEquals(0, state.visited);
        assertEquals(0, state.eligible);
        assertEquals(0, state.dispatched);
        assertEquals(-1L, state.drawAge(100));
    }

    @Test public void emptySizeIsAnAttemptButNotATraversal() {
        ManeuverCardLayoutState state = new ManeuverCardLayoutState();
        state.setLayout(1, 1);
        state.beginDraw(false, 100);
        assertEquals(ManeuverCardLayoutState.Pass.EMPTY_VIEW, state.pass);
        assertEquals(1, state.configured);
        assertEquals(0, state.visited);
        assertEquals(15L, state.drawAge(115));
    }

    @Test public void absentAndDisabledCardsHaveDifferentCompletedPasses() {
        ManeuverCardLayoutState state = new ManeuverCardLayoutState();
        state.setLayout(0, 0);
        state.beginDraw(true, 100);
        state.completeDraw();
        int absent = state.key(true, true, true, false);
        assertEquals(0, state.configured);
        assertEquals(0, state.visited);
        state.setLayout(1, 0);
        state.beginDraw(true, 120);
        state.visit(false, false);
        state.completeDraw();
        assertEquals(1, state.configured);
        assertEquals(0, state.enabled);
        assertEquals(1, state.visited);
        assertEquals(0, state.eligible);
        assertEquals(0, state.dispatched);
        assertNotEquals(absent, state.key(true, true, true, false));
    }

    @Test public void eligibilityAndViewDispatchDoNotClaimRendererCompletion() {
        ManeuverCardLayoutState state = new ManeuverCardLayoutState();
        state.setLayout(1, 1);
        state.beginDraw(true, 120);
        state.visit(true, false);
        state.dispatch();
        assertEquals(ManeuverCardLayoutState.Pass.ENTERED, state.pass);
        assertEquals(0, state.eligible);
        assertEquals(1, state.dispatched);
        state.completeDraw();
        state.beginDraw(true, 130);
        state.visit(true, true);
        state.dispatch();
        state.completeDraw();
        assertEquals(ManeuverCardLayoutState.Pass.COMPLETE, state.pass);
        assertEquals(1, state.eligible);
        assertEquals(1, state.dispatched);
    }

    @Test public void configurationReplacementCannotInheritAnOldDrawEvenWithSameCounts() {
        ManeuverCardLayoutState state = new ManeuverCardLayoutState();
        state.setLayout(1, 1);
        state.beginDraw(true, 100);
        state.visit(true, true);
        state.dispatch();
        state.completeDraw();
        int revision = state.layoutRevision;
        state.setLayout(1, 1);
        assertEquals(revision + 1, state.layoutRevision);
        assertEquals(ManeuverCardLayoutState.Pass.NONE, state.pass);
        assertEquals(0, state.visited);
        assertEquals(0, state.eligible);
        assertEquals(0, state.dispatched);
        assertEquals(-1L, state.drawAge(200));
    }

    @Test public void lifecycleResetAndMutableEnabledStateAreReflectedWithoutChangingLayout() {
        ManeuverCardLayoutState state = new ManeuverCardLayoutState();
        state.setLayout(1, 1);
        state.beginDraw(true, 100);
        state.visit(false, false);
        state.completeDraw();
        assertEquals(0, state.enabled);
        state.clearTraversal();
        assertEquals(1, state.layoutRevision);
        assertEquals(1, state.configured);
        assertEquals(ManeuverCardLayoutState.Pass.NONE, state.pass);
        assertEquals(-1, state.drawAge(100));
    }

    @Test public void countersAndRevisionAreBoundedAndNoClockResetCreatesNegativeAge() {
        ManeuverCardLayoutState state = new ManeuverCardLayoutState();
        state.layoutRevision = Integer.MAX_VALUE;
        state.setLayout(Integer.MAX_VALUE, Integer.MAX_VALUE);
        assertEquals(Integer.MAX_VALUE, state.layoutRevision);
        assertEquals("2plus", ManeuverCardLayoutState.count(state.configured));
        state.beginDraw(true, 100);
        for (int i = 0; i < 10000; i++) { state.visit(true, true); state.dispatch(); }
        state.completeDraw();
        assertEquals(2, state.visited);
        assertEquals(2, state.eligible);
        assertEquals(2, state.dispatched);
        assertEquals(-1L, state.drawAge(99));
        assertEquals(0L, state.drawAge(100));
    }

    @Test public void layoutSlotCannotConsumeConsumerBudgetAndRevisionCannotBypassRateLimit() {
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        ManeuverCardLayoutState state = new ManeuverCardLayoutState();
        state.setLayout(1, 1);
        int slot = ManeuverCardDiagnosticGate.CLUSTER_LAYOUT_SLOT;
        assertEquals(8, slot);
        assertEquals(0, gate.admit(slot, state.key(true, true, true, false), 0));
        for (int i = 0; i < 8; i++) assertEquals(0, gate.admit(i, 0, 0));
        for (int i = 1; i <= 29999; i++) {
            state.setLayout(1, 1);
            assertEquals(-1, gate.admit(slot, state.key(true, true, true, false), i));
        }
        assertEquals(29999, gate.admit(slot, state.key(true, true, true, false), 30000));
        assertEquals(-1, gate.admit(slot, state.key(true, false, true, false), 30001));
        assertEquals(1, gate.admit(slot, state.key(true, false, true, false), 32000));
        assertNotEquals(state.key(true, true, true, false), state.key(true, true, true, true));
    }

    @Test public void compositeContentAndPositiveAlphaHaveIndependentBoundedEvidence() {
        ManeuverCardLayoutState state = new ManeuverCardLayoutState();
        state.setLayout(1, 1);
        state.beginDraw(true, 100);
        state.visit(true, false);
        int missing = state.key(true, true, true, false);
        state.contentAvailable();
        state.dispatch(false);
        int transparent = state.key(true, true, true, false);
        assertNotEquals(missing, transparent);
        state.dispatch(true);
        assertNotEquals(transparent, state.key(true, true, true, false));
        for (int i = 0; i < 10000; i++) { state.contentAvailable(); state.dispatch(true); }
        assertEquals(2, state.eligible);
        assertEquals(2, state.alphaPositiveDispatched);
        ManeuverCardDiagnosticGate gate = new ManeuverCardDiagnosticGate();
        assertEquals(0, gate.admit(ManeuverCardDiagnosticGate.CLUSTER_LAYOUT_SLOT, missing, 0));
        assertEquals(0, gate.admit(ManeuverCardDiagnosticGate.CLUSTER_COMPOSITE_LAYOUT_SLOT, missing, 0));
        assertEquals(-1, gate.admit(ManeuverCardDiagnosticGate.CLUSTER_COMPOSITE_LAYOUT_SLOT, transparent, 1));
        assertEquals(1, gate.admit(ManeuverCardDiagnosticGate.CLUSTER_COMPOSITE_LAYOUT_SLOT, transparent, 2000));
        state.clearTraversal();
        assertEquals(0, state.alphaPositiveDispatched);
    }
}
