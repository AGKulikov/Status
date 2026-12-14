/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import dezz.status.widget.phone.transport.v2.IphoneTransportLifecycle;
import dezz.status.widget.phone.transport.v2.BleRouteEpoch;

public final class AncsReadinessGateV2Test {
    private static final BleRouteEpoch FIRST = new BleRouteEpoch(7L, 1L);
    private static final BleRouteEpoch NEXT = new BleRouteEpoch(7L, 2L);
    @Test public void diagnosticExplainsRadioRetirementAndMismatchedEpochWithoutMutation() {
        AncsReadinessGateV2 gate = readyGate();
        assertTrue(gate.diagnosticState(FIRST).contains("reason=accepted"));
        gate.onRadioChanged(false);
        assertTrue(gate.diagnosticState(FIRST).contains("reason=radio_off"));
        gate.onRadioChanged(true);
        assertTrue(gate.diagnosticState(FIRST).contains("reason=retired_epoch"));
        gate.onRouteLifecycle(NEXT, IphoneTransportLifecycle.READY);
        assertTrue(gate.diagnosticState(NEXT).contains("coordinator_active=false"));
        assertFalse(gate.isReady());
        assertTrue(gate.onCoordinatorActive(true, NEXT));
        assertTrue(gate.diagnosticState(NEXT).contains("delivery_ready=true"));
        assertTrue(gate.isReady());
    }
    @Test public void normalReadyThenActiveOrderOpensDelivery() {
        AncsReadinessGateV2 gate = new AncsReadinessGateV2();

        assertFalse(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.READY));
        assertTrue(gate.onCoordinatorActive(true, FIRST));
        assertTrue(gate.isReady());
    }

    @Test public void reverseCallbackOrderAlsoOpensDelivery() {
        AncsReadinessGateV2 gate = new AncsReadinessGateV2();

        assertFalse(gate.onCoordinatorActive(true, FIRST));
        assertTrue(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.READY));
    }

    @Test public void freezeAndRouteLossCloseDeliveryImmediately() {
        AncsReadinessGateV2 gate = readyGate();
        assertFalse(gate.onCoordinatorActive(false, FIRST));
        gate.reset();
        assertFalse(gate.onCoordinatorActive(true, FIRST));
        assertFalse(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.RETRY_WAIT));
        assertFalse(gate.isReady());
    }

    @Test public void resetCannotRetainEitherHalfOfOldOwner() {
        AncsReadinessGateV2 gate = readyGate();
        gate.reset();

        assertFalse(gate.isReady());
        assertFalse(gate.onCoordinatorActive(true, FIRST));
    }

    private static AncsReadinessGateV2 readyGate() {
        AncsReadinessGateV2 gate = new AncsReadinessGateV2();
        gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.READY);
        gate.onCoordinatorActive(true, FIRST);
        return gate;
    }

    @Test public void radioOffRejectsRetainedAndQueuedReadyThroughRadioOn() {
        AncsReadinessGateV2 gate = readyGate();
        gate.onRadioChanged(false);
        assertFalse(gate.isReady());
        assertFalse(gate.onCoordinatorActive(true, FIRST));
        assertFalse(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.READY));
        gate.onRadioChanged(true);
        assertFalse(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.READY));
        assertFalse(gate.onCoordinatorActive(true, FIRST));
        assertFalse(gate.onRouteLifecycle(NEXT, IphoneTransportLifecycle.READY));
        assertTrue(gate.onCoordinatorActive(true, NEXT));
    }

    @Test public void routeAndCoordinatorMustBelongToSameEpochInEitherOrder() {
        AncsReadinessGateV2 gate = readyGate();
        assertFalse(gate.onRouteLifecycle(NEXT, IphoneTransportLifecycle.READY));
        assertFalse(gate.onCoordinatorActive(true, FIRST));
        assertTrue(gate.onCoordinatorActive(true, NEXT));
        AncsReadinessGateV2 reverse = readyGate();
        assertFalse(reverse.onCoordinatorActive(true, NEXT));
        assertTrue(reverse.onRouteLifecycle(NEXT, IphoneTransportLifecycle.READY));
    }

    @Test public void staleLossCannotEraseFreshReadiness() {
        AncsReadinessGateV2 gate = readyGate();
        gate.onRouteLifecycle(NEXT, IphoneTransportLifecycle.READY);
        gate.onCoordinatorActive(true, NEXT);
        assertFalse(gate.acceptsRoute(FIRST));
        assertTrue(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.WAIT_RADIO));
        assertTrue(gate.isReady());
    }

    @Test public void radioOffBeforeAnyStatusStillRetiresQueuedEpoch() {
        AncsReadinessGateV2 gate = new AncsReadinessGateV2();
        gate.onRadioChanged(false);
        assertFalse(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.READY));
        gate.onRadioChanged(true);
        assertFalse(gate.onCoordinatorActive(true, FIRST));
        assertFalse(gate.onCoordinatorActive(true, NEXT));
        assertTrue(gate.onRouteLifecycle(NEXT, IphoneTransportLifecycle.READY));
    }

    @Test public void resetAllowsOnlySuccessorButKeepsNormalRetryInSameEpoch() {
        AncsReadinessGateV2 gate = readyGate();
        assertFalse(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.RETRY_WAIT));
        assertTrue(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.READY));
        gate.reset();
        assertFalse(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.READY));
        gate.onRouteLifecycle(NEXT, IphoneTransportLifecycle.READY);
        assertTrue(gate.onCoordinatorActive(true, NEXT));
    }

    @Test public void limitedModeCannotBootstrapOrOutliveAProvenConnection() {
        AncsReadinessGateV2 fresh = new AncsReadinessGateV2();
        assertFalse(fresh.onCoordinatorActive(true, FIRST));
        assertFalse(fresh.onRouteLifecycle(FIRST, IphoneTransportLifecycle.NOTIFICATIONS_ONLY));
        AncsReadinessGateV2 gate = readyGate();
        assertFalse(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.AUTHENTICATING));
        assertFalse(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.SUBSCRIBING));
        assertTrue(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.NOTIFICATIONS_ONLY));
        assertFalse(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.RETRY_WAIT));
        assertFalse(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.NOTIFICATIONS_ONLY));
        gate.onRadioChanged(false);
        gate.onRadioChanged(true);
        assertFalse(gate.onRouteLifecycle(FIRST, IphoneTransportLifecycle.NOTIFICATIONS_ONLY));
        assertFalse(gate.onCoordinatorActive(true, NEXT));
        assertFalse(gate.onRouteLifecycle(NEXT, IphoneTransportLifecycle.NOTIFICATIONS_ONLY));
    }
}
