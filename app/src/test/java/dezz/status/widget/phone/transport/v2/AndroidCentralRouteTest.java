/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.UUID;

public final class AndroidCentralRouteTest {
    private static AndroidCentralRoute.State serviceChangedPending() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(71L, 1L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        state = AndroidCentralRoute.connected(state, state.expected, true).state;
        return AndroidCentralRoute.servicesDiscovered(state, state.expected,
                new IphoneGattInventoryV2(true, true, true, true, true,
                        true, true, true, true, true)).state;
    }

    @Test public void transientServiceChangedRetriesDoNotConsumeAuthorizationRecovery() {
        AndroidCentralRoute.State state = serviceChangedPending();
        for (int i = 0; i < 2; i++) {
            state = AndroidCentralRoute.serviceChangedSubscribed(state, state.expected, GattResultV2.TRANSIENT_FAILURE).state;
            state = AndroidCentralRoute.deadline(state, state.expected).state;
        }
        state = AndroidCentralRoute.serviceChangedSubscribed(state, state.expected, GattResultV2.AUTHENTICATION_REQUIRED).state;
        assertEquals(AndroidCentralRoute.Phase.WAIT_AUTHORIZATION, state.phase);
        state = AndroidCentralRoute.authorizationChanged(state, state.expected).state;
        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_SERVICE_CHANGED, state.phase);
        assertEquals(2, state.serviceChangedRetries);
        assertEquals(1, state.authorizationRetries);
    }

    @Test public void completedTransientServiceChangedFailureRetainsOwnerAndRetriesTwice() {
        AndroidCentralRoute.State state = serviceChangedPending();
        long owner = state.activeOwnerId;
        for (int attempt = 0; attempt < 2; attempt++) {
            BleRouteToken old = state.expected;
            BleRouteTransition<AndroidCentralRoute.State> failed =
                    AndroidCentralRoute.serviceChangedSubscribed(state, old, GattResultV2.TRANSIENT_FAILURE);
            assertEquals(AndroidCentralRoute.Phase.WAIT_SERVICE_CHANGED_RETRY, failed.state.phase);
            assertEquals(owner, failed.state.activeOwnerId);
            assertFalse(hasEffect(failed, BleRouteEffect.Type.CLOSE_GATT));
            assertEquals(failed.state, AndroidCentralRoute.serviceChangedSubscribed(
                    failed.state, old, GattResultV2.SUCCESS).state);
            BleRouteTransition<AndroidCentralRoute.State> retry = AndroidCentralRoute.deadline(
                    failed.state, failed.state.expected);
            assertTrue(hasEffect(retry, BleRouteEffect.Type.SUBSCRIBE_GATT_SERVICE_CHANGED));
            assertEquals(owner, retry.state.activeOwnerId);
            state = retry.state;
        }
        BleRouteTransition<AndroidCentralRoute.State> exhausted =
                AndroidCentralRoute.serviceChangedSubscribed(state, state.expected, GattResultV2.TRANSIENT_FAILURE);
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, exhausted.state.phase);
        assertTrue(hasEffect(exhausted, BleRouteEffect.Type.CLOSE_GATT));
    }

    @Test public void successfulSameOwnerServiceChangedRetryStillRequiresPeerProof() {
        AndroidCentralRoute.State state = serviceChangedPending();
        long owner = state.activeOwnerId;
        state = AndroidCentralRoute.serviceChangedSubscribed(state, state.expected, GattResultV2.TRANSIENT_FAILURE).state;
        state = AndroidCentralRoute.deadline(state, state.expected).state;
        state = AndroidCentralRoute.serviceChangedSubscribed(state, state.expected, GattResultV2.SUCCESS).state;
        assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER, state.phase);
        assertEquals(owner, state.activeOwnerId);
    }

    @Test public void disconnectDuringServiceChangedRetryCannotLeaveAnOwnedGattBehind() {
        AndroidCentralRoute.State state = serviceChangedPending();
        state = AndroidCentralRoute.serviceChangedSubscribed(state, state.expected, GattResultV2.TRANSIENT_FAILURE).state;
        BleRouteTransition<AndroidCentralRoute.State> stopped = AndroidCentralRoute.stop(state, state.epoch, "stop");
        assertTrue(hasEffect(stopped, BleRouteEffect.Type.CLOSE_GATT));
    }

    @Test public void unprovenOwnerEntersCooldownAndPresenceCannotBypassIt() {
        AndroidCentralRoute.State state = startEnrolled(new BleRouteEpoch(42L, 3L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        long owner = state.activeOwnerId;
        for (int i = 0; i < 16; i++) {
            BleRouteTransition<AndroidCentralRoute.State> wait = AndroidCentralRoute.deadline(state, state.expected);
            state = wait.state;
            assertEquals(owner, state.activeOwnerId);
            assertFalse(hasEffect(wait, BleRouteEffect.Type.CLOSE_GATT));
            if (state.sameOwnerReassertions >= AndroidCentralRoute.MAX_FAST_UNPROVEN_REASSERTIONS) {
                assertEquals(AndroidCentralRoute.UNPROVEN_OWNER_COOLDOWN_MS,
                        firstEffect(wait, BleRouteEffect.Type.ARM_RETRY).delayMillis);
                assertFalse(hasEffect(wait, BleRouteEffect.Type.START_SCAN));
                assertFalse(AndroidCentralRoute.selectedPhonePresent(state).accepted);
                assertFalse(AndroidCentralRoute.systemConnectionAdvertisement(state, state.expected).accepted);
            }
            state = AndroidCentralRoute.systemConnectionRecoveryElapsed(state, state.expected).state;
        }
        assertEquals(owner, state.activeOwnerId);
    }
    private static final String BOND = "AA:BB:CC:DD:EE:FF";
    private static final String HELPER = "helper-installation-7";

    @Test public void selectedBondSilenceReassertsSameOwnerThenWaitsWithoutWrapperChurn() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(11L, 1L));
        BleRouteToken quiet = state.expected;
        BleRouteTransition<AndroidCentralRoute.State> firstConnect =
                AndroidCentralRoute.startupQuietElapsed(state, quiet, true);
        assertEquals(1, countEffects(firstConnect, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertTrue(firstConnect.effects.get(0).detail.contains("autoConnect=false"));
        state = firstConnect.state;
        assertEquals(AndroidCentralRoute.Phase.CONNECTING, state.phase);
        long soleOwner = state.expected.ownerId;

        for (int attempt = 0; attempt < 3; attempt++) {
            BleRouteTransition<AndroidCentralRoute.State> silence =
                    AndroidCentralRoute.deadline(state, state.expected);
            state = silence.state;
            assertEquals(AndroidCentralRoute.Phase.WAIT_REASSERT, state.phase);
            assertEquals(soleOwner, state.expected.ownerId);
            assertTrue(hasEffect(silence, BleRouteEffect.Type.ARM_RETRY));
            assertFalse(hasEffect(silence, BleRouteEffect.Type.CLOSE_GATT));
            assertFalse(hasEffect(silence, BleRouteEffect.Type.CONNECT_SELECTED_BOND));

            BleRouteTransition<AndroidCentralRoute.State> reassert =
                    AndroidCentralRoute.sameOwnerReassertElapsed(state, state.expected);
            state = reassert.state;
            assertEquals(AndroidCentralRoute.Phase.CONNECTING, state.phase);
            assertEquals(soleOwner, state.expected.ownerId);
            assertTrue(hasEffect(reassert, BleRouteEffect.Type.REASSERT_SAME_GATT));
        }

        BleRouteTransition<AndroidCentralRoute.State> exhausted =
                AndroidCentralRoute.deadline(state, state.expected);
        assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION, exhausted.state.phase);
        assertEquals(soleOwner, exhausted.state.activeOwnerId);
        assertTrue(hasEffect(exhausted, BleRouteEffect.Type.ARM_RETRY));
        assertFalse(hasEffect(exhausted, BleRouteEffect.Type.START_SCAN));
        assertFalse(hasEffect(exhausted, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(exhausted, BleRouteEffect.Type.CONNECT_SELECTED_BOND));

        BleRouteTransition<AndroidCentralRoute.State> autonomous =
                AndroidCentralRoute.systemConnectionRecoveryElapsed(
                        exhausted.state, exhausted.state.expected);
        assertEquals(AndroidCentralRoute.Phase.CONNECTING, autonomous.state.phase);
        assertEquals(soleOwner, autonomous.state.activeOwnerId);
        assertTrue(hasEffect(autonomous, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertFalse(hasEffect(autonomous, BleRouteEffect.Type.STOP_SCAN));
        assertFalse(hasEffect(autonomous, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
    }

    @Test public void enrolledSilentOwnerUsesPresenceScanThenReassertsSameWrapper() {
        AndroidCentralRoute.State state = startEnrolled(new BleRouteEpoch(11L, 4L));
        state = AndroidCentralRoute.startupQuietElapsed(
                state, state.expected, true).state;
        long soleOwner = state.activeOwnerId;
        int failures = state.consecutiveFailures;
        BleRouteTransition<AndroidCentralRoute.State> exhausted =
                AndroidCentralRoute.deadline(state, state.expected);
        assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION,
                exhausted.state.phase);
        assertTrue(hasEffect(exhausted, BleRouteEffect.Type.START_SCAN));
        assertFalse(hasEffect(exhausted, BleRouteEffect.Type.CLOSE_GATT));
        assertEquals(failures, exhausted.state.consecutiveFailures);

        BleRouteTransition<AndroidCentralRoute.State> observed =
                AndroidCentralRoute.systemConnectionAdvertisement(
                        exhausted.state, exhausted.state.expected);
        assertEquals(AndroidCentralRoute.Phase.CONNECTING, observed.state.phase);
        assertEquals(soleOwner, observed.state.activeOwnerId);
        assertTrue(hasEffect(observed, BleRouteEffect.Type.STOP_SCAN));
        assertTrue(hasEffect(observed, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertFalse(hasEffect(observed, BleRouteEffect.Type.CONNECT_GATT));
    }

    @Test public void enrolledSilentRetainedOwnerNeverDrainsWithoutTerminalCallback() {
        AndroidCentralRoute.State state = startEnrolled(new BleRouteEpoch(11L, 40L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;

        BleRouteTransition<AndroidCentralRoute.State> firstDeadline =
                AndroidCentralRoute.deadline(state, state.expected);
        assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION,
                firstDeadline.state.phase);
        BleRouteEffect timer = firstEffect(
                firstDeadline, BleRouteEffect.Type.ARM_RETRY);
        assertEquals(AndroidCentralRoute.ENROLLED_WAIT_SYSTEM_RECOVERY_MS,
                timer.delayMillis);

        BleRouteTransition<AndroidCentralRoute.State> retainedReassert =
                AndroidCentralRoute.systemConnectionRecoveryElapsed(
                        firstDeadline.state, firstDeadline.state.expected);
        assertEquals(AndroidCentralRoute.Phase.CONNECTING, retainedReassert.state.phase);
        assertTrue(hasEffect(retainedReassert, BleRouteEffect.Type.REASSERT_SAME_GATT));

        BleRouteTransition<AndroidCentralRoute.State> secondDeadline =
                AndroidCentralRoute.deadline(
                        retainedReassert.state, retainedReassert.state.expected);
        assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION,
                secondDeadline.state.phase);
        BleRouteTransition<AndroidCentralRoute.State> repeatedRecovery =
                AndroidCentralRoute.systemConnectionRecoveryElapsed(
                        secondDeadline.state, secondDeadline.state.expected);
        assertEquals(AndroidCentralRoute.Phase.CONNECTING, repeatedRecovery.state.phase);
        assertEquals(firstDeadline.state.activeOwnerId,
                repeatedRecovery.state.activeOwnerId);
        assertTrue(hasEffect(repeatedRecovery, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertFalse(hasEffect(repeatedRecovery, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(repeatedRecovery, BleRouteEffect.Type.CONNECT_GATT));
        assertFalse(hasEffect(repeatedRecovery, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
    }

    @Test public void exactClassicPresencePromptsRetainedOwnerWithoutWrapperReplacement() {
        AndroidCentralRoute.State state = waitSystemConnection(new BleRouteEpoch(11L, 2L));
        long soleOwner = state.activeOwnerId;

        BleRouteTransition<AndroidCentralRoute.State> prompt =
                AndroidCentralRoute.selectedPhonePresent(state);

        assertTrue(prompt.accepted);
        assertEquals(AndroidCentralRoute.Phase.CONNECTING, prompt.state.phase);
        assertEquals(soleOwner, prompt.state.activeOwnerId);
        assertEquals(soleOwner, prompt.state.expected.ownerId);
        assertTrue(hasEffect(prompt, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertTrue(hasEffect(prompt, BleRouteEffect.Type.ARM_DEADLINE));
        assertFalse(hasEffect(prompt, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(prompt, BleRouteEffect.Type.CONNECT_SELECTED_BOND));

        BleRouteTransition<AndroidCentralRoute.State> repeatedPresence =
                AndroidCentralRoute.selectedPhonePresent(prompt.state);
        assertFalse(repeatedPresence.accepted);
        assertEquals(soleOwner, repeatedPresence.state.activeOwnerId);
        assertFalse(hasEffect(repeatedPresence, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertFalse(hasEffect(repeatedPresence, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
    }

    @Test public void enrolledLinkLossRetriesDirectOnceThenUsesExactIdentityScan() {
        AndroidCentralRoute.State state = startEnrolled(new BleRouteEpoch(11L, 3L));
        state = AndroidCentralRoute.startupQuietElapsed(
                state, state.expected, true).state;

        BleRouteTransition<AndroidCentralRoute.State> failed =
                AndroidCentralRoute.linkLost(state, state.expected,
                        "enrolled locator status failure; retry exact saved owner");
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, failed.state.phase);
        assertTrue(hasEffect(failed, BleRouteEffect.Type.CLOSE_GATT));

        state = AndroidCentralRoute.attemptTeardownComplete(
                failed.state, failed.state.expected).state;
        BleRouteTransition<AndroidCentralRoute.State> retry =
                AndroidCentralRoute.retryElapsed(state, state.expected, true);

        assertEquals(AndroidCentralRoute.Phase.CONNECTING, retry.state.phase);
        assertTrue(hasEffect(retry, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertFalse(hasEffect(retry, BleRouteEffect.Type.START_SCAN));

        BleRouteTransition<AndroidCentralRoute.State> secondFailure =
                AndroidCentralRoute.connected(retry.state, retry.state.expected, false);
        state = AndroidCentralRoute.attemptTeardownComplete(
                secondFailure.state, secondFailure.state.expected).state;
        BleRouteTransition<AndroidCentralRoute.State> scan =
                AndroidCentralRoute.retryElapsed(state, state.expected, true);
        assertEquals(AndroidCentralRoute.Phase.SCANNING, scan.state.phase);
        assertFalse(hasEffect(scan, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertTrue(hasEffect(scan, BleRouteEffect.Type.START_SCAN));
        assertTrue(scan.effects.get(0).detail.contains("unfiltered scan"));
        assertTrue(scan.effects.get(0).detail.contains("exact saved public identity"));
    }

    @Test public void registered133ReassertsThenRetiresExactlyOneSilentWrapper() {
        AndroidCentralRoute.State state = startEnrolled(new BleRouteEpoch(11L, 31L));
        state = AndroidCentralRoute.startupQuietElapsed(
                state, state.expected, true).state;
        long owner = state.activeOwnerId;
        BleRouteToken ownerCallback = state.expected;

        BleRouteTransition<AndroidCentralRoute.State> first =
                AndroidCentralRoute.registeredConnectionError133(state, ownerCallback);
        assertEquals(AndroidCentralRoute.Phase.WAIT_REASSERT, first.state.phase);
        assertEquals(owner, first.state.activeOwnerId);
        assertTrue(hasEffect(first, BleRouteEffect.Type.ARM_RETRY));
        assertEquals(1_000L,
                firstEffect(first, BleRouteEffect.Type.ARM_RETRY).delayMillis);
        assertFalse(hasEffect(first, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(first, BleRouteEffect.Type.CONNECT_GATT));

        state = AndroidCentralRoute.sameOwnerReassertElapsed(
                first.state, first.state.expected).state;
        assertEquals(AndroidCentralRoute.Phase.CONNECTING, state.phase);
        assertTrue(state.expected.sameOwner(ownerCallback));

        assertEquals(1, state.post133Reassertions);
        BleRouteTransition<AndroidCentralRoute.State> retired =
                AndroidCentralRoute.registeredConnectionError133(state, ownerCallback);
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, retired.state.phase);
        assertTrue(hasEffect(retired, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(retired, BleRouteEffect.Type.CONNECT_GATT));
        assertFalse(hasEffect(retired, BleRouteEffect.Type.CONNECT_SELECTED_BOND));

        AndroidCentralRoute.State draining = AndroidCentralRoute.attemptTeardownComplete(
                retired.state, retired.state.expected).state;
        assertEquals(AndroidCentralRoute.Phase.RETRY_WAIT, draining.phase);
        BleRouteTransition<AndroidCentralRoute.State> replacement =
                AndroidCentralRoute.retryElapsed(draining, draining.expected, true);
        assertNotEquals(owner, replacement.state.activeOwnerId);
        assertEquals(1, countEffects(replacement,
                BleRouteEffect.Type.CONNECT_SELECTED_BOND));
    }

    @Test public void provenSilentRegistrationReassertsSameWrapperWithoutClientChurn() {
        AndroidCentralRoute.State state = startEnrolled(new BleRouteEpoch(11L, 32L));
        state = AndroidCentralRoute.startupQuietElapsed(
                state, state.expected, true).state;
        long owner = state.activeOwnerId;

        BleRouteTransition<AndroidCentralRoute.State> retained =
                AndroidCentralRoute.registeredSilentConnection(state, state.expected);

        assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION, retained.state.phase);
        assertTrue(hasEffect(retained, BleRouteEffect.Type.START_SCAN));
        assertEquals(owner, retained.state.activeOwnerId);
        assertTrue(hasEffect(retained, BleRouteEffect.Type.ARM_RETRY));
        assertTrue(hasEffect(retained, BleRouteEffect.Type.REPORT_ERROR));
        assertFalse(hasEffect(retained, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(retained, BleRouteEffect.Type.CONNECT_GATT));
        assertTrue(retained.state.detail.contains("withheld its callback"));
    }

    @Test public void advertisementsCannotStarveProvenRegisteredOwnerRetirement() {
        AndroidCentralRoute.State state = registeredPresenceWait();
        long owner = state.activeOwnerId;
        BleRouteToken scan = state.expected;
        BleRouteTransition<AndroidCentralRoute.State> advertised =
                AndroidCentralRoute.systemConnectionAdvertisement(state, scan);
        assertTrue(advertised.accepted);
        assertEquals(owner, advertised.state.activeOwnerId);
        assertTrue(hasEffect(advertised, BleRouteEffect.Type.STOP_SCAN));
        assertTrue(hasEffect(advertised, BleRouteEffect.Type.REASSERT_SAME_GATT));
        assertFalse(AndroidCentralRoute.systemConnectionRecoveryElapsed(
                advertised.state, scan).accepted);
        assertFalse(AndroidCentralRoute.systemConnectionAdvertisement(
                advertised.state, scan).accepted);

        BleRouteTransition<AndroidCentralRoute.State> retired =
                AndroidCentralRoute.registeredSilentConnection(
                        advertised.state, advertised.state.expected);
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, retired.state.phase);
        assertEquals(1, countEffects(retired, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(retired, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertFalse(AndroidCentralRoute.retryElapsed(
                retired.state, retired.state.expected, true).accepted);

        state = AndroidCentralRoute.attemptTeardownComplete(
                retired.state, retired.state.expected).state;
        BleRouteTransition<AndroidCentralRoute.State> replacement =
                AndroidCentralRoute.retryElapsed(state, state.expected, true);
        assertEquals(1, countEffects(replacement, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertNotEquals(owner, replacement.state.activeOwnerId);
    }

    @Test public void classicPromptCannotStarveProvenRegisteredOwnerRetirement() {
        AndroidCentralRoute.State state = registeredPresenceWait();
        BleRouteTransition<AndroidCentralRoute.State> prompted =
                AndroidCentralRoute.selectedPhonePresent(state);
        assertEquals(state.activeOwnerId, prompted.state.activeOwnerId);
        BleRouteTransition<AndroidCentralRoute.State> retired =
                AndroidCentralRoute.registeredSilentConnection(
                        prompted.state, prompted.state.expected);
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, retired.state.phase);
        assertTrue(hasEffect(retired, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(retired, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
    }

    @Test public void repeatedAdvertisementsNeverAuthorizeClosingAnUnprovenOwner() {
        AndroidCentralRoute.State state = startEnrolled(new BleRouteEpoch(11L, 44L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        long owner = state.activeOwnerId;
        for (int i = 0; i < 12; i++) {
            BleRouteTransition<AndroidCentralRoute.State> silence =
                    AndroidCentralRoute.deadline(state, state.expected);
            assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION, silence.state.phase);
            assertFalse(hasEffect(silence, BleRouteEffect.Type.CLOSE_GATT));
            BleRouteTransition<AndroidCentralRoute.State> advertised =
                    AndroidCentralRoute.systemConnectionAdvertisement(
                            silence.state, silence.state.expected);
            assertFalse(hasEffect(advertised, BleRouteEffect.Type.CLOSE_GATT));
            assertFalse(hasEffect(advertised, BleRouteEffect.Type.CONNECT_GATT));
            assertFalse(hasEffect(advertised, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
            if (silence.state.sameOwnerReassertions >= AndroidCentralRoute.MAX_FAST_UNPROVEN_REASSERTIONS) {
                assertFalse(advertised.accepted);
                assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION, advertised.state.phase);
                assertEquals(AndroidCentralRoute.UNPROVEN_OWNER_COOLDOWN_MS,
                        firstEffect(silence, BleRouteEffect.Type.ARM_RETRY).delayMillis);
                // Only the cooldown timer may resume this owner. A connect deadline cannot
                // be delivered while no connect attempt is in progress.
                advertised = AndroidCentralRoute.systemConnectionRecoveryElapsed(
                        advertised.state, advertised.state.expected);
                assertTrue(advertised.accepted);
                assertTrue(hasEffect(advertised, BleRouteEffect.Type.REASSERT_SAME_GATT));
                assertFalse(hasEffect(advertised, BleRouteEffect.Type.CLOSE_GATT));
                assertFalse(hasEffect(advertised, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
            } else {
                assertTrue(advertised.accepted);
            }
            state = advertised.state;
            assertEquals(AndroidCentralRoute.Phase.CONNECTING, state.phase);
            assertEquals(owner, state.activeOwnerId);
        }
    }

    private static AndroidCentralRoute.State registeredPresenceWait() {
        AndroidCentralRoute.State state = startEnrolled(new BleRouteEpoch(11L, 43L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        for (int i = 0; i < 2; i++) {
            state = AndroidCentralRoute.registeredSilentConnection(state, state.expected).state;
            assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION, state.phase);
            state = AndroidCentralRoute.systemConnectionRecoveryElapsed(state, state.expected).state;
        }
        state = AndroidCentralRoute.registeredSilentConnection(state, state.expected).state;
        assertEquals(AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION, state.phase);
        return state;
    }

    @Test public void alphabeticSelectedBondCanonicalizesBeforeSingleOwnerAllocation() {
        IphoneTransportStartRequest request = new IphoneTransportStartRequest(
                new BleRouteEpoch(11L, 2L), " aa:bC:dE:f0:A1:b2 ", HELPER, true, 0L,
                IphoneAcquisitionModeV2.SELECTED_BOND);
        assertEquals("AA:BC:DE:F0:A1:B2", request.selectedSystemBondAddress);

        AndroidCentralRoute.State state = AndroidCentralRoute.start(request).state;
        BleRouteTransition<AndroidCentralRoute.State> connect =
                AndroidCentralRoute.startupQuietElapsed(state, state.expected, true);
        assertEquals("AA:BC:DE:F0:A1:B2", connect.state.selectedSystemBondAddress);
        assertEquals(1, countEffects(connect, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertFalse(hasEffect(connect, BleRouteEffect.Type.START_SCAN));
        assertFalse(hasEffect(connect, BleRouteEffect.Type.CLOSE_GATT));
    }

    @Test public void unprovableOwnerBlocksRoleSwitchAndNeverClaimsLocalTerminal() {
        AndroidCentralRoute.State state = waitSystemConnection(new BleRouteEpoch(12L, 1L));
        BleRouteTransition<AndroidCentralRoute.State> stop =
                AndroidCentralRoute.stop(state, state.epoch, "mode switch");

        assertEquals(AndroidCentralRoute.Phase.FAILED, stop.state.phase);
        assertTrue(hasEffect(stop, BleRouteEffect.Type.REPORT_ERROR));
        assertFalse(hasEffect(stop, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(stop, BleRouteEffect.Type.REPORT_LOCAL_TERMINAL));
    }

    @Test public void aRealFailureCallbackAllowsTerminalThenReplacementOwner() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(13L, 1L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        long oldOwner = state.expected.ownerId;

        BleRouteTransition<AndroidCentralRoute.State> failed =
                AndroidCentralRoute.connected(state, state.expected, false);
        state = failed.state;
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, state.phase);
        assertTrue(hasEffect(failed, BleRouteEffect.Type.CLOSE_GATT));

        BleRouteToken drain = state.expected;
        state = AndroidCentralRoute.attemptTeardownComplete(state, drain).state;
        assertEquals(AndroidCentralRoute.Phase.RETRY_WAIT, state.phase);
        state = AndroidCentralRoute.retryElapsed(state, state.expected, true).state;
        assertEquals(AndroidCentralRoute.Phase.CONNECTING, state.phase);
        assertNotEquals(oldOwner, state.expected.ownerId);
    }

    @Test public void authenticatedControlThenTelemetryThenParserAndAncsBecomeReady() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(14L, 1L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        state = AndroidCentralRoute.connected(state, state.expected, true).state;
        state = AndroidCentralRoute.servicesDiscovered(state, state.expected, complete()).state;
        BleRouteTransition<AndroidCentralRoute.State> proof = AndroidCentralRoute.peerProof(
                state, state.expected, helperProof(HELPER), GattResultV2.SUCCESS);
        state = proof.state;

        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_ROUTE_CONTROL, state.phase);
        BleRouteTransition<AndroidCentralRoute.State> control =
                AndroidCentralRoute.routeControlSubscribed(
                        state, state.expected, GattResultV2.SUCCESS);
        state = control.state;

        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_TELEMETRY, state.phase);
        assertTrue(hasEffect(control, BleRouteEffect.Type.SUBSCRIBE_TELEMETRY));
        assertFalse(AndroidCentralRoute.acceptsTelemetry(state, state.expected));
        BleRouteToken telemetryToken = state.expected;
        BleRouteTransition<AndroidCentralRoute.State> telemetry =
                AndroidCentralRoute.telemetrySubscribed(
                        state, telemetryToken, GattResultV2.SUCCESS);
        state = telemetry.state;

        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_NOTIFICATION_SOURCE, state.phase);
        assertTrue(indexOf(telemetry, BleRouteEffect.Type.ARM_ANCS_PARSER)
                < indexOf(telemetry, BleRouteEffect.Type.SUBSCRIBE_ANCS_NOTIFICATION_SOURCE));
        assertFalse(hasEffect(proof, BleRouteEffect.Type.SUBSCRIBE_TELEMETRY));
        assertTrue(AndroidCentralRoute.acceptsTelemetry(state, telemetryToken));
        assertFalse(AndroidCentralRoute.acceptsTelemetry(state,
                new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL,
                        new BleRouteEpoch(99L, 1L), telemetryToken.ownerId,
                        telemetryToken.operationId)));

        state = AndroidCentralRoute.notificationSourceSubscribed(
                state, state.expected, GattResultV2.SUCCESS).state;
        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_DATA_SOURCE, state.phase);
        state = AndroidCentralRoute.dataSourceSubscribed(
                state, state.expected, GattResultV2.SUCCESS).state;
        assertTrue(state.isReady());
        assertTrue(AndroidCentralRoute.acceptsTelemetry(state, telemetryToken));
    }

    @Test public void firstDataSource133RetriesOnSameOwnerWithoutClosingControl() {
        AndroidCentralRoute.State state = dataSourceState(new BleRouteEpoch(14L, 11L));
        long owner = state.activeOwnerId;
        BleRouteToken first = state.expected;

        BleRouteTransition<AndroidCentralRoute.State> retry =
                AndroidCentralRoute.dataSourceSubscribed(
                        state, first, GattResultV2.TRANSIENT_FAILURE);

        assertEquals(AndroidCentralRoute.Phase.WAIT_ANCS_RETRY, retry.state.phase);
        assertEquals(owner, retry.state.activeOwnerId);
        assertEquals(owner, retry.state.expected.ownerId);
        assertTrue(retry.state.expected.operationId > first.operationId);
        assertEquals(AndroidCentralRoute.AuthorizationStep.DATA_SOURCE_CCCD,
                retry.state.authorizationStep);
        assertEquals(1, retry.state.authorizationRetries);
        assertFalse(hasEffect(retry, BleRouteEffect.Type.SUBSCRIBE_ANCS_DATA_SOURCE));
        assertTrue(hasEffect(retry, BleRouteEffect.Type.ARM_DEADLINE));
        assertFalse(hasEffect(retry, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(retry, BleRouteEffect.Type.RESET_SESSION_STATE));
        assertFalse(hasEffect(retry, BleRouteEffect.Type.REPORT_READY));
        assertTrue(AndroidCentralRoute.acceptsTelemetry(retry.state, retry.state.expected));
    }

    @Test public void notificationSourceTransientFailureRetriesOnSameOwner() {
        AndroidCentralRoute.State state = notificationSourceState(
                new BleRouteEpoch(14L, 15L));
        long owner = state.activeOwnerId;

        BleRouteTransition<AndroidCentralRoute.State> retry =
                AndroidCentralRoute.notificationSourceSubscribed(
                        state, state.expected, GattResultV2.TRANSIENT_FAILURE);

        assertEquals(AndroidCentralRoute.Phase.WAIT_ANCS_RETRY,
                retry.state.phase);
        assertEquals(owner, retry.state.activeOwnerId);
        assertEquals(AndroidCentralRoute.AuthorizationStep.NOTIFICATION_SOURCE_CCCD,
                retry.state.authorizationStep);
        assertEquals(1, retry.state.authorizationRetries);
        assertFalse(hasEffect(retry,
                BleRouteEffect.Type.SUBSCRIBE_ANCS_NOTIFICATION_SOURCE));
        assertFalse(hasEffect(retry, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(retry, BleRouteEffect.Type.RESET_SESSION_STATE));
        assertFalse(hasEffect(retry, BleRouteEffect.Type.REPORT_READY));
        assertTrue(AndroidCentralRoute.acceptsTelemetry(retry.state, retry.state.expected));
    }

    @Test public void repeatedNotificationSourceFailureKeepsControlAndAncsDown() {
        AndroidCentralRoute.State state = notificationSourceState(
                new BleRouteEpoch(14L, 16L));
        state = AndroidCentralRoute.notificationSourceSubscribed(
                state, state.expected, GattResultV2.TRANSIENT_FAILURE).state;
        state = AndroidCentralRoute.deadline(state, state.expected).state;
        long owner = state.activeOwnerId;

        BleRouteTransition<AndroidCentralRoute.State> waiting =
                AndroidCentralRoute.notificationSourceSubscribed(
                        state, state.expected, GattResultV2.TRANSIENT_FAILURE);

        assertEquals(AndroidCentralRoute.Phase.WAIT_ANCS_RETRY, waiting.state.phase);
        assertEquals(owner, waiting.state.activeOwnerId);
        assertTrue(hasEffect(waiting, BleRouteEffect.Type.REPORT_ERROR));
        assertTrue(hasEffect(waiting, BleRouteEffect.Type.REPORT_DOWN));
        assertFalse(hasEffect(waiting, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(waiting, BleRouteEffect.Type.RESET_SESSION_STATE));
        assertFalse(hasEffect(waiting, BleRouteEffect.Type.REPORT_READY));
    }

    @Test public void repeatedDataSource133KeepsOwnerAndReportsAncsDown() {
        AndroidCentralRoute.State state = dataSourceState(new BleRouteEpoch(14L, 12L));
        state = AndroidCentralRoute.dataSourceSubscribed(
                state, state.expected, GattResultV2.TRANSIENT_FAILURE).state;
        state = AndroidCentralRoute.deadline(state, state.expected).state;
        long owner = state.activeOwnerId;

        BleRouteTransition<AndroidCentralRoute.State> waiting =
                AndroidCentralRoute.dataSourceSubscribed(
                        state, state.expected, GattResultV2.TRANSIENT_FAILURE);

        assertEquals(AndroidCentralRoute.Phase.WAIT_ANCS_RETRY, waiting.state.phase);
        assertEquals(owner, waiting.state.activeOwnerId);
        assertNotNull(waiting.state.expected);
        assertTrue(hasEffect(waiting, BleRouteEffect.Type.ARM_DEADLINE));
        assertTrue(hasEffect(waiting, BleRouteEffect.Type.REPORT_ERROR));
        assertTrue(hasEffect(waiting, BleRouteEffect.Type.REPORT_DOWN));
        assertFalse(hasEffect(waiting, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(waiting, BleRouteEffect.Type.RESET_SESSION_STATE));
        assertFalse(hasEffect(waiting, BleRouteEffect.Type.CONNECT_GATT));
        assertFalse(hasEffect(waiting, BleRouteEffect.Type.REPORT_READY));
        assertTrue(AndroidCentralRoute.acceptsTelemetry(
                waiting.state, new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL,
                        waiting.state.epoch, owner, 1L)));
    }

    @Test public void dataSourceRetryCanCompleteReadyOnSameOwner() {
        AndroidCentralRoute.State state = dataSourceState(new BleRouteEpoch(14L, 13L));
        state = AndroidCentralRoute.dataSourceSubscribed(
                state, state.expected, GattResultV2.TRANSIENT_FAILURE).state;
        state = AndroidCentralRoute.deadline(state, state.expected).state;
        long owner = state.activeOwnerId;

        BleRouteTransition<AndroidCentralRoute.State> ready =
                AndroidCentralRoute.dataSourceSubscribed(
                        state, state.expected, GattResultV2.SUCCESS);

        assertTrue(ready.state.isReady());
        assertEquals(owner, ready.state.activeOwnerId);
        assertTrue(hasEffect(ready, BleRouteEffect.Type.REPORT_READY));
        assertFalse(hasEffect(ready, BleRouteEffect.Type.CLOSE_GATT));
    }

    @Test public void repeatedDataSourceDeadlineAlsoRetainsWorkingOwner() {
        AndroidCentralRoute.State state = dataSourceState(new BleRouteEpoch(14L, 14L));
        state = AndroidCentralRoute.deadline(state, state.expected).state;
        state = AndroidCentralRoute.deadline(state, state.expected).state;

        BleRouteTransition<AndroidCentralRoute.State> waiting =
                AndroidCentralRoute.deadline(state, state.expected);

        assertEquals(AndroidCentralRoute.Phase.WAIT_ANCS_RETRY, waiting.state.phase);
        assertTrue(hasEffect(waiting, BleRouteEffect.Type.REPORT_DOWN));
        assertFalse(hasEffect(waiting, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(waiting, BleRouteEffect.Type.RESET_SESSION_STATE));
    }

    @Test public void repeatedCccdFailuresRecoverWithoutServiceChangedOrNewOwner() {
        AndroidCentralRoute.State state = notificationSourceState(new BleRouteEpoch(14L, 17L));
        long owner = state.activeOwnerId;
        BleRouteToken first = state.expected;
        long[] delays = {1000L, 3000L, 10000L, 30000L, 60000L, 60000L};
        for (long delay : delays) {
            BleRouteTransition<AndroidCentralRoute.State> waiting =
                    AndroidCentralRoute.notificationSourceSubscribed(
                            state, state.expected, GattResultV2.TRANSIENT_FAILURE);
            assertEquals(AndroidCentralRoute.Phase.WAIT_ANCS_RETRY, waiting.state.phase);
            assertEquals(delay, firstEffect(waiting, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
            assertFalse(hasEffect(waiting, BleRouteEffect.Type.CONNECT_GATT));
            assertFalse(hasEffect(waiting, BleRouteEffect.Type.CLOSE_GATT));
            assertFalse(hasEffect(waiting, BleRouteEffect.Type.REPORT_READY));
            assertTrue(AndroidCentralRoute.acceptsTelemetry(waiting.state, first));
            assertFalse(AndroidCentralRoute.notificationSourceSubscribed(
                    waiting.state, state.expected, GattResultV2.SUCCESS).accepted);
            state = AndroidCentralRoute.deadline(waiting.state, waiting.state.expected).state;
            assertEquals(owner, state.activeOwnerId);
            assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_NOTIFICATION_SOURCE, state.phase);
            assertFalse(AndroidCentralRoute.deadline(state, waiting.state.expected).accepted);
        }
        state = AndroidCentralRoute.notificationSourceSubscribed(
                state, state.expected, GattResultV2.SUCCESS).state;
        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_DATA_SOURCE, state.phase);
        assertFalse(state.isReady());
        state = AndroidCentralRoute.dataSourceSubscribed(
                state, state.expected, GattResultV2.SUCCESS).state;
        assertTrue(state.isReady());
        assertEquals(owner, state.activeOwnerId);
    }

    @Test public void subscriptionRecoveryIsCancelledByServiceChangedAndStop() {
        AndroidCentralRoute.State subscribed = notificationSourceState(new BleRouteEpoch(14L, 18L));
        AndroidCentralRoute.State waiting = AndroidCentralRoute.notificationSourceSubscribed(
                subscribed, subscribed.expected, GattResultV2.TRANSIENT_FAILURE).state;
        BleRouteTransition<AndroidCentralRoute.State> changed = AndroidCentralRoute.serviceChanged(
                waiting, subscribed.expected);
        assertEquals(AndroidCentralRoute.Phase.DISCOVERING, changed.state.phase);
        assertEquals(waiting.expected, firstEffect(changed, BleRouteEffect.Type.CANCEL_DEADLINE).token);
        assertFalse(AndroidCentralRoute.deadline(changed.state, waiting.expected).accepted);
        BleRouteTransition<AndroidCentralRoute.State> stopped = AndroidCentralRoute.stop(
                waiting, waiting.epoch, "user disabled");
        assertEquals(waiting.expected, firstEffect(stopped, BleRouteEffect.Type.CANCEL_DEADLINE).token);
        assertFalse(AndroidCentralRoute.deadline(stopped.state, waiting.expected).accepted);
    }

    @Test public void lostDescriptorCallbackRetiresOnlyItsExactOwnerAfterGrace() {
        AndroidCentralRoute.State subscribed = notificationSourceState(new BleRouteEpoch(14L, 19L));
        AndroidCentralRoute.State waiting = AndroidCentralRoute.deadline(subscribed, subscribed.expected).state;
        assertFalse(AndroidCentralRoute.stalledAncsAttSlot(waiting, subscribed.expected, 29_999L).accepted);
        BleRouteToken other = new BleRouteToken(subscribed.expected.mode, subscribed.epoch,
                subscribed.activeOwnerId + 1, subscribed.expected.operationId);
        assertFalse(AndroidCentralRoute.stalledAncsAttSlot(waiting, other, 60_000L).accepted);
        BleRouteTransition<AndroidCentralRoute.State> drained = AndroidCentralRoute.stalledAncsAttSlot(
                waiting, subscribed.expected, 30_000L);
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, drained.state.phase);
        assertTrue(hasEffect(drained, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(drained, BleRouteEffect.Type.CONNECT_GATT));
        assertFalse(hasEffect(drained, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertFalse(AndroidCentralRoute.notificationSourceSubscribed(
                drained.state, subscribed.expected, GattResultV2.SUCCESS).accepted);
    }

    @Test public void telemetryCccdFailureIsSerializedOptionalAndStaleCannotAdvanceRoute() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(14L, 2L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        state = AndroidCentralRoute.connected(state, state.expected, true).state;
        state = AndroidCentralRoute.servicesDiscovered(state, state.expected, complete()).state;
        state = AndroidCentralRoute.peerProof(
                state, state.expected, helperProof(HELPER), GattResultV2.SUCCESS).state;
        BleRouteToken controlToken = state.expected;
        state = AndroidCentralRoute.routeControlSubscribed(
                state, controlToken, GattResultV2.SUCCESS).state;
        BleRouteToken telemetryToken = state.expected;

        assertFalse(AndroidCentralRoute.telemetrySubscribed(
                state, controlToken, GattResultV2.SUCCESS).accepted);
        BleRouteTransition<AndroidCentralRoute.State> denied =
                AndroidCentralRoute.telemetrySubscribed(
                        state, telemetryToken, GattResultV2.AUTHORIZATION_DENIED);
        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_NOTIFICATION_SOURCE,
                denied.state.phase);
        assertTrue(hasEffect(denied,
                BleRouteEffect.Type.SUBSCRIBE_ANCS_NOTIFICATION_SOURCE));
        assertTrue(hasEffect(denied, BleRouteEffect.Type.REPORT_ERROR));
    }

    @Test public void hotUpdateLateCallbackCannotAdvanceNewEpoch() {
        AndroidCentralRoute.State oldState = startSelected(new BleRouteEpoch(15L, 1L));
        oldState = AndroidCentralRoute.startupQuietElapsed(
                oldState, oldState.expected, true).state;
        BleRouteToken oldConnect = oldState.expected;

        AndroidCentralRoute.State replacement = startSelected(new BleRouteEpoch(16L, 1L));
        BleRouteTransition<AndroidCentralRoute.State> stale =
                AndroidCentralRoute.connected(replacement, oldConnect, true);
        assertFalse(stale.accepted);
        assertEquals(AndroidCentralRoute.Phase.STARTUP_QUIET, stale.state.phase);
    }

    @Test public void bootstrapScanRequiresRoleProtocolServiceAndBondAttribution() {
        IphoneTransportStartRequest request = new IphoneTransportStartRequest(
                new BleRouteEpoch(17L, 1L), BOND, "", true, 0L,
                IphoneAcquisitionModeV2.EXPLICIT_BOOTSTRAP_SCAN);
        AndroidCentralRoute.State state = AndroidCentralRoute.start(request).state;
        assertEquals(AndroidCentralRoute.Phase.SCANNING, state.phase);

        IphoneBleAdvertisement notAttributed = new IphoneBleAdvertisement(
                IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                IphoneBleProtocolV2.VERSION, BlePeerRole.IPHONE_HELPER_PERIPHERAL,
                true, false);
        assertFalse(AndroidCentralRoute.advertisement(
                state, state.expected, notAttributed).accepted);

        IphoneBleAdvertisement exact = new IphoneBleAdvertisement(
                IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                IphoneBleProtocolV2.VERSION, BlePeerRole.IPHONE_HELPER_PERIPHERAL,
                true, true);
        BleRouteTransition<AndroidCentralRoute.State> match =
                AndroidCentralRoute.advertisement(state, state.expected, exact);
        assertTrue(match.accepted);
        assertEquals(AndroidCentralRoute.Phase.CONNECTING, match.state.phase);
    }

    @Test public void productionBootstrapTargetsSelectedBondWithoutDependingOnScan() {
        IphoneTransportStartRequest request = new IphoneTransportStartRequest(
                new BleRouteEpoch(17L, 2L), BOND, "", true, 0L,
                IphoneAcquisitionModeV2.SELECTED_BOND);
        AndroidCentralRoute.State state = AndroidCentralRoute.start(request).state;
        assertEquals(AndroidCentralRoute.Phase.STARTUP_QUIET, state.phase);
        assertFalse(hasEffect(
                AndroidCentralRoute.start(request), BleRouteEffect.Type.START_SCAN));

        BleRouteTransition<AndroidCentralRoute.State> connect =
                AndroidCentralRoute.startupQuietElapsed(state, state.expected, true);
        assertEquals(AndroidCentralRoute.Phase.CONNECTING, connect.state.phase);
        assertTrue(hasEffect(connect, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertFalse(hasEffect(connect, BleRouteEffect.Type.START_SCAN));

        state = connect.state;
        state = AndroidCentralRoute.connected(state, state.expected, true).state;
        state = AndroidCentralRoute.servicesDiscovered(state, state.expected, complete()).state;
        BleRouteTransition<AndroidCentralRoute.State> learned = AndroidCentralRoute.peerProof(
                state, state.expected, helperProof(HELPER), GattResultV2.SUCCESS);
        assertEquals(HELPER, learned.state.helperInstallationId);
        assertTrue(hasEffect(learned, BleRouteEffect.Type.REPORT_HELPER_ID_LEARNED));
    }

    @Test public void bootstrapLearnsHelperIdOnlyOnEncryptedExactBondOwner() {
        IphoneTransportStartRequest request = new IphoneTransportStartRequest(
                new BleRouteEpoch(18L, 1L), BOND, "", true, 0L,
                IphoneAcquisitionModeV2.EXPLICIT_BOOTSTRAP_SCAN);
        AndroidCentralRoute.State state = AndroidCentralRoute.start(request).state;
        IphoneBleAdvertisement exact = new IphoneBleAdvertisement(
                IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                2, BlePeerRole.IPHONE_HELPER_PERIPHERAL, true, true);
        state = AndroidCentralRoute.advertisement(state, state.expected, exact).state;
        state = AndroidCentralRoute.connected(state, state.expected, true).state;
        state = AndroidCentralRoute.servicesDiscovered(state, state.expected, complete()).state;

        IphoneBlePeerProof unencrypted = new IphoneBlePeerProof(2,
                IphoneBleMode.ANDROID_CENTRAL,
                BlePeerRole.IPHONE_HELPER_PERIPHERAL, HELPER, true, true, false);
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING,
                AndroidCentralRoute.peerProof(state, state.expected, unencrypted,
                        GattResultV2.SUCCESS).state.phase);

        // Rebuild the exact pre-proof state because reducers are immutable.
        AndroidCentralRoute.State again = AndroidCentralRoute.start(request).state;
        again = AndroidCentralRoute.advertisement(again, again.expected, exact).state;
        again = AndroidCentralRoute.connected(again, again.expected, true).state;
        again = AndroidCentralRoute.servicesDiscovered(again, again.expected, complete()).state;
        BleRouteTransition<AndroidCentralRoute.State> learned = AndroidCentralRoute.peerProof(
                again, again.expected, helperProof(HELPER), GattResultV2.SUCCESS);
        assertEquals(HELPER, learned.state.helperInstallationId);
        assertTrue(hasEffect(learned, BleRouteEffect.Type.REPORT_HELPER_ID_LEARNED));
    }

    @Test public void absentAncsWaitsForOneServiceChangedRediscoveryWithoutOwnerReplacement() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(19L, 1L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        state = AndroidCentralRoute.connected(state, state.expected, true).state;
        long owner = state.expected.ownerId;
        IphoneGattInventoryV2 noAncs = new IphoneGattInventoryV2(
                true, true, true, true, true,
                false, false, false, false, true);
        state = AndroidCentralRoute.servicesDiscovered(state, state.expected, noAncs).state;
        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_SERVICE_CHANGED, state.phase);
        state = AndroidCentralRoute.serviceChangedSubscribed(
                state, state.expected, GattResultV2.SUCCESS).state;
        BleRouteToken proofToken = state.expected;
        state = AndroidCentralRoute.peerProof(state, proofToken, helperProof(HELPER),
                GattResultV2.SUCCESS).state;
        state = AndroidCentralRoute.routeControlSubscribed(
                state, state.expected, GattResultV2.SUCCESS).state;
        state = AndroidCentralRoute.telemetrySubscribed(
                state, state.expected, GattResultV2.SUCCESS).state;
        assertEquals(AndroidCentralRoute.Phase.WAIT_ANCS, state.phase);
        assertEquals(owner, state.activeOwnerId);

        BleRouteTransition<AndroidCentralRoute.State> indication =
                AndroidCentralRoute.serviceChanged(state, proofToken);
        assertEquals(AndroidCentralRoute.Phase.DISCOVERING, indication.state.phase);
        assertEquals(owner, indication.state.activeOwnerId);
        assertTrue(hasEffect(indication, BleRouteEffect.Type.DISCOVER_SERVICES));
        assertFalse(hasEffect(indication, BleRouteEffect.Type.CLOSE_GATT));
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING,
                AndroidCentralRoute.serviceChanged(
                        indication.state, proofToken).state.phase);
    }

    @Test public void incompleteHelperGraphRediscoveredOnceOnSameOwnerBeforeReplacement() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(19L, 4L));
        state = AndroidCentralRoute.startupQuietElapsed(
                state, state.expected, true).state;
        state = AndroidCentralRoute.connected(state, state.expected, true).state;
        long owner = state.activeOwnerId;
        IphoneGattInventoryV2 incomplete = new IphoneGattInventoryV2(
                true, true, true, false, false,
                false, false, false, false, true);

        BleRouteTransition<AndroidCentralRoute.State> rediscover =
                AndroidCentralRoute.servicesDiscovered(
                        state, state.expected, incomplete);
        assertEquals(AndroidCentralRoute.Phase.WAIT_HELPER_REDISCOVERY, rediscover.state.phase);
        assertEquals(owner, rediscover.state.activeOwnerId);
        assertTrue(hasEffect(rediscover, BleRouteEffect.Type.RESET_SESSION_STATE));
        assertFalse(hasEffect(rediscover, BleRouteEffect.Type.DISCOVER_SERVICES));
        assertEquals(2_000L, firstEffect(rediscover, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
        BleRouteToken oldDiscovery = state.expected;
        assertFalse(AndroidCentralRoute.servicesDiscovered(rediscover.state, oldDiscovery, incomplete).accepted);
        rediscover = AndroidCentralRoute.deadline(rediscover.state, rediscover.state.expected);
        assertEquals(AndroidCentralRoute.Phase.DISCOVERING, rediscover.state.phase);
        assertTrue(hasEffect(rediscover, BleRouteEffect.Type.DISCOVER_SERVICES));
        assertFalse(hasEffect(rediscover, BleRouteEffect.Type.CLOSE_GATT));

        BleRouteTransition<AndroidCentralRoute.State> exhausted =
                AndroidCentralRoute.servicesDiscovered(
                        rediscover.state, rediscover.state.expected, incomplete);
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, exhausted.state.phase);
        assertTrue(hasEffect(exhausted, BleRouteEffect.Type.CLOSE_GATT));
    }

    @Test public void absentAncsAndTelemetryFailureStillWaitsForServiceChanged() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(19L, 3L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        state = AndroidCentralRoute.connected(state, state.expected, true).state;
        IphoneGattInventoryV2 noAncs = new IphoneGattInventoryV2(
                true, true, true, true, true,
                false, false, false, false, true);
        state = AndroidCentralRoute.servicesDiscovered(state, state.expected, noAncs).state;
        state = AndroidCentralRoute.serviceChangedSubscribed(
                state, state.expected, GattResultV2.SUCCESS).state;
        state = AndroidCentralRoute.peerProof(
                state, state.expected, helperProof(HELPER), GattResultV2.SUCCESS).state;
        state = AndroidCentralRoute.routeControlSubscribed(
                state, state.expected, GattResultV2.SUCCESS).state;

        BleRouteTransition<AndroidCentralRoute.State> telemetryFailure =
                AndroidCentralRoute.telemetrySubscribed(
                        state, state.expected, GattResultV2.TRANSIENT_FAILURE);
        assertEquals(AndroidCentralRoute.Phase.WAIT_ANCS, telemetryFailure.state.phase);
        assertTrue(hasEffect(telemetryFailure, BleRouteEffect.Type.REPORT_DOWN));
        assertTrue(hasEffect(telemetryFailure, BleRouteEffect.Type.REPORT_ERROR));
        assertFalse(hasEffect(telemetryFailure,
                BleRouteEffect.Type.SUBSCRIBE_ANCS_NOTIFICATION_SOURCE));
    }

    @Test public void immediateSwitchWhileClientRegistrationUnknownFailsClosed() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(20L, 1L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        BleRouteTransition<AndroidCentralRoute.State> stop =
                AndroidCentralRoute.stop(state, state.epoch, "1ms mode switch");
        assertEquals(AndroidCentralRoute.Phase.FAILED, stop.state.phase);
        assertFalse(hasEffect(stop, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(stop, BleRouteEffect.Type.REPORT_LOCAL_TERMINAL));
    }

    @Test public void absentAncsWithoutServiceChangedRequiresFreshLink() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(19L, 2L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        state = AndroidCentralRoute.connected(state, state.expected, true).state;
        IphoneGattInventoryV2 noAncsNoServiceChanged = new IphoneGattInventoryV2(
                true, true, true, true, true,
                false, false, false, false, false);
        state = AndroidCentralRoute.servicesDiscovered(
                state, state.expected, noAncsNoServiceChanged).state;
        state = AndroidCentralRoute.peerProof(
                state, state.expected, helperProof(HELPER), GattResultV2.SUCCESS).state;
        state = AndroidCentralRoute.routeControlSubscribed(
                state, state.expected, GattResultV2.SUCCESS).state;
        BleRouteTransition<AndroidCentralRoute.State> blocked =
                AndroidCentralRoute.telemetrySubscribed(
                        state, state.expected, GattResultV2.SUCCESS);
        assertEquals(AndroidCentralRoute.Phase.NEEDS_FRESH_LINK, blocked.state.phase);
        assertTrue(hasEffect(blocked, BleRouteEffect.Type.REPORT_DOWN));
        assertFalse(hasEffect(blocked, BleRouteEffect.Type.DISCOVER_SERVICES));
        assertEquals(null, blocked.state.expected);
    }

    @Test public void lateInitialCallbackAfterSameOwnerReassertCompletesCurrentOperation() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(20L, 2L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        BleRouteToken initialOwnerToken = state.expected;
        state = AndroidCentralRoute.deadline(state, state.expected).state;
        state = AndroidCentralRoute.sameOwnerReassertElapsed(state, state.expected).state;
        assertTrue(state.expected.operationId > initialOwnerToken.operationId);
        BleRouteTransition<AndroidCentralRoute.State> lateSuccess =
                AndroidCentralRoute.connected(state, initialOwnerToken, true);
        assertTrue(lateSuccess.accepted);
        assertEquals(AndroidCentralRoute.Phase.DISCOVERING, lateSuccess.state.phase);
    }

    @Test public void authorizationWaitRetainsOwnerAndRetriesExactOperationOnlyOnce() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(20L, 3L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        state = AndroidCentralRoute.connected(state, state.expected, true).state;
        state = AndroidCentralRoute.servicesDiscovered(state, state.expected, complete()).state;
        BleRouteTransition<AndroidCentralRoute.State> denied = AndroidCentralRoute.peerProof(
                state, state.expected, null, GattResultV2.AUTHORIZATION_DENIED);
        state = denied.state;
        assertEquals(AndroidCentralRoute.Phase.WAIT_AUTHORIZATION, state.phase);
        assertFalse(hasEffect(denied, BleRouteEffect.Type.CLOSE_GATT));
        BleRouteToken blocked = state.expected;
        state = AndroidCentralRoute.authorizationChanged(state, blocked).state;
        assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER, state.phase);
        state = AndroidCentralRoute.peerProof(state, state.expected, null,
                GattResultV2.AUTHORIZATION_DENIED).state;
        assertEquals(AndroidCentralRoute.Phase.WAIT_AUTHORIZATION, state.phase);
        assertFalse(AndroidCentralRoute.authorizationChanged(
                state, state.expected).accepted);
    }

    @Test public void serviceChangedDuringRawOperationDrainsInsteadOfParallelDiscovery() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(20L, 4L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        state = AndroidCentralRoute.connected(state, state.expected, true).state;
        state = AndroidCentralRoute.servicesDiscovered(state, state.expected, complete()).state;
        assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER, state.phase);
        BleRouteTransition<AndroidCentralRoute.State> changed =
                AndroidCentralRoute.serviceChanged(state, state.expected);
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, changed.state.phase);
        assertTrue(hasEffect(changed, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(changed, BleRouteEffect.Type.DISCOVER_SERVICES));
    }

    @Test public void ownerCursorExhaustionFailsClosedWithoutAllocatingGatt() {
        IphoneTransportStartRequest request = new IphoneTransportStartRequest(
                new BleRouteEpoch(20L, 5L), BOND, HELPER, true, 0L,
                IphoneAcquisitionModeV2.EXPLICIT_BOOTSTRAP_SCAN);
        AndroidCentralRoute.State state = AndroidCentralRoute.start(request).state;
        state = AndroidCentralRoute.withCursorsForTesting(
                state, Long.MAX_VALUE, state.expected.operationId);
        IphoneBleAdvertisement exact = new IphoneBleAdvertisement(
                IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                IphoneBleProtocolV2.VERSION, BlePeerRole.IPHONE_HELPER_PERIPHERAL,
                true, true);
        BleRouteTransition<AndroidCentralRoute.State> exhausted =
                AndroidCentralRoute.advertisement(state, state.expected, exact);
        assertCounterFailure(exhausted, BleRouteEffect.Type.CONNECT_GATT);
    }

    @Test public void operationCursorExhaustionFailsClosedWithoutDiscovery() {
        AndroidCentralRoute.State state = startSelected(new BleRouteEpoch(20L, 6L));
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        state = AndroidCentralRoute.withCursorsForTesting(
                state, state.nextOwnerId, Long.MAX_VALUE - 1L);
        BleRouteTransition<AndroidCentralRoute.State> exhausted =
                AndroidCentralRoute.connected(state, state.expected, true);
        assertCounterFailure(exhausted, BleRouteEffect.Type.DISCOVER_SERVICES);
    }

    @Test public void lastOwnerIsMaxMinusOneAndMaxRemainsSentinelOnly() {
        IphoneTransportStartRequest request = new IphoneTransportStartRequest(
                new BleRouteEpoch(20L, 7L), BOND, HELPER, true, 0L,
                IphoneAcquisitionModeV2.EXPLICIT_BOOTSTRAP_SCAN);
        AndroidCentralRoute.State state = AndroidCentralRoute.start(request).state;
        state = AndroidCentralRoute.withCursorsForTesting(
                state, Long.MAX_VALUE - 1L, state.expected.operationId);
        IphoneBleAdvertisement exact = new IphoneBleAdvertisement(
                IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                IphoneBleProtocolV2.VERSION, BlePeerRole.IPHONE_HELPER_PERIPHERAL,
                true, true);
        state = AndroidCentralRoute.advertisement(state, state.expected, exact).state;
        assertEquals(Long.MAX_VALUE - 1L, state.expected.ownerId);
        assertEquals(Long.MAX_VALUE, state.nextOwnerId);
        BleRouteTransition<AndroidCentralRoute.State> exhausted =
                AndroidCentralRoute.connected(state, state.expected, false);
        assertCounterFailure(exhausted, BleRouteEffect.Type.CONNECT_GATT);
        for (BleRouteEffect effect : exhausted.effects) {
            assertNotEquals(Long.MAX_VALUE, effect.token.ownerId);
        }
    }

    private static AndroidCentralRoute.State startSelected(BleRouteEpoch epoch) {
        return AndroidCentralRoute.start(new IphoneTransportStartRequest(
                epoch, BOND, HELPER, true, 0L,
                IphoneAcquisitionModeV2.SELECTED_BOND)).state;
    }

    private static AndroidCentralRoute.State startEnrolled(BleRouteEpoch epoch) {
        return AndroidCentralRoute.start(new IphoneTransportStartRequest(
                epoch, BOND, HELPER, true, 0L,
                IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY)).state;
    }

    private static AndroidCentralRoute.State waitSystemConnection(BleRouteEpoch epoch) {
        AndroidCentralRoute.State state = startSelected(epoch);
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        for (int index = 0; index < 3; index++) {
            state = AndroidCentralRoute.deadline(state, state.expected).state;
            state = AndroidCentralRoute.sameOwnerReassertElapsed(
                    state, state.expected).state;
        }
        return AndroidCentralRoute.deadline(state, state.expected).state;
    }

    private static AndroidCentralRoute.State dataSourceState(BleRouteEpoch epoch) {
        AndroidCentralRoute.State state = notificationSourceState(epoch);
        state = AndroidCentralRoute.notificationSourceSubscribed(
                state, state.expected, GattResultV2.SUCCESS).state;
        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_DATA_SOURCE, state.phase);
        return state;
    }

    private static AndroidCentralRoute.State notificationSourceState(BleRouteEpoch epoch) {
        AndroidCentralRoute.State state = startSelected(epoch);
        state = AndroidCentralRoute.startupQuietElapsed(state, state.expected, true).state;
        state = AndroidCentralRoute.connected(state, state.expected, true).state;
        state = AndroidCentralRoute.servicesDiscovered(state, state.expected, complete()).state;
        state = AndroidCentralRoute.peerProof(
                state, state.expected, helperProof(HELPER), GattResultV2.SUCCESS).state;
        state = AndroidCentralRoute.routeControlSubscribed(
                state, state.expected, GattResultV2.SUCCESS).state;
        state = AndroidCentralRoute.telemetrySubscribed(
                state, state.expected, GattResultV2.SUCCESS).state;
        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_NOTIFICATION_SOURCE, state.phase);
        return state;
    }

    private static IphoneGattInventoryV2 complete() {
        return new IphoneGattInventoryV2(true, true, true, true, true,
                true, true, true, true, false);
    }

    private static IphoneBlePeerProof helperProof(String helperId) {
        return new IphoneBlePeerProof(IphoneBleProtocolV2.VERSION,
                IphoneBleMode.ANDROID_CENTRAL,
                BlePeerRole.IPHONE_HELPER_PERIPHERAL, helperId,
                true, true, true);
    }

    private static boolean hasEffect(BleRouteTransition<?> transition,
                                     BleRouteEffect.Type type) {
        return indexOf(transition, type) >= 0;
    }

    private static int indexOf(BleRouteTransition<?> transition, BleRouteEffect.Type type) {
        for (int index = 0; index < transition.effects.size(); index++) {
            if (transition.effects.get(index).type == type) return index;
        }
        return -1;
    }

    private static BleRouteEffect firstEffect(BleRouteTransition<?> transition,
                                              BleRouteEffect.Type type) {
        int index = indexOf(transition, type);
        if (index < 0) throw new AssertionError("Missing effect " + type);
        return transition.effects.get(index);
    }

    private static int countEffects(BleRouteTransition<?> transition,
                                    BleRouteEffect.Type type) {
        int count = 0;
        for (BleRouteEffect effect : transition.effects) {
            if (effect.type == type) count++;
        }
        return count;
    }

    private static void assertCounterFailure(BleRouteTransition<?> transition,
                                             BleRouteEffect.Type forbiddenAllocation) {
        assertTrue(transition.accepted);
        assertEquals(AndroidCentralRoute.Phase.FAILED,
                ((AndroidCentralRoute.State) transition.state).phase);
        assertTrue(hasEffect(transition, BleRouteEffect.Type.REPORT_ERROR));
        assertFalse(hasEffect(transition, forbiddenAllocation));
        for (BleRouteEffect effect : transition.effects) {
            assertTrue(effect.token.ownerId > 0L);
            assertTrue(effect.token.operationId > 0L);
        }
    }

    private static IphoneGattInventoryV2 appleOnly(boolean changed) {
        return new IphoneGattInventoryV2(false, false, false, false, false,
                true, true, true, true, changed);
    }

    private static AndroidCentralRoute.State enrolledDiscovery() {
        AndroidCentralRoute.State s = AndroidCentralRoute.start(new IphoneTransportStartRequest(
                new BleRouteEpoch(391L, 1L), BOND, "", true, 0L,
                IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY)).state;
        s = AndroidCentralRoute.startupQuietElapsed(s, s.expected, true).state;
        return AndroidCentralRoute.connected(s, s.expected, true).state;
    }

    private static AndroidCentralRoute.State fullRouteWithChanges() {
        AndroidCentralRoute.State s = enrolledDiscovery();
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected,
                new IphoneGattInventoryV2(true,true,true,true,true,true,true,true,true,true)).state;
        s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.peerProof(s, s.expected, helperProof(HELPER), GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.routeControlSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.telemetrySubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.notificationSourceSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.dataSourceSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertTrue(s.isReady());
        return s;
    }

    @Test public void coldAppleOnlyDoesNotLeakOrCloseAndLateHelperRequiresProof() {
        AndroidCentralRoute.State s = enrolledDiscovery();
        BleRouteToken owner = s.expected;
        long[] startup = {2_000L, 4_000L, 6_000L, 9_000L, 15_000L, 20_000L};
        for (int i = 0; i < 56; i++) {
            BleRouteTransition<AndroidCentralRoute.State> found =
                    AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(true), true);
            assertTrue(hasEffect(found, BleRouteEffect.Type.SUBSCRIBE_GATT_SERVICE_CHANGED));
            assertFalse(hasEffect(found, BleRouteEffect.Type.CLOSE_GATT));
            s = found.state;
            BleRouteTransition<AndroidCentralRoute.State> wait =
                    AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS);
            assertFalse(hasEffect(wait, BleRouteEffect.Type.ARM_ANCS_PARSER));
            assertFalse(hasEffect(wait, BleRouteEffect.Type.CLOSE_GATT));
            assertFalse(hasEffect(wait, BleRouteEffect.Type.SUBSCRIBE_ANCS_NOTIFICATION_SOURCE));
            assertEquals(AndroidCentralRoute.Phase.WAIT_HELPER_PUBLICATION, wait.state.phase);
            assertFalse(wait.state.notificationsReady());
            assertEquals(owner.ownerId, wait.state.activeOwnerId);
            assertEquals(0, wait.state.consecutiveFailures);
            // Odd waits are superseded. After each additional check one ordinary
            // timer must actually fire before another indication can add a check.
            int fired = (i + 3) / 4;
            long delay = i % 4 == 2 ? 2_200L : fired < startup.length ? startup[fired] : 30_000L;
            assertEquals(delay, firstEffect(wait, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
            assertTrue(wait.state.helperServiceMissing());
            assertTrue(wait.state.detail.contains("retry_ms=" + delay));
            s = (i%2 == 0 ? AndroidCentralRoute.deadline(wait.state, wait.state.expected)
                    : AndroidCentralRoute.serviceChanged(wait.state, owner)).state;
            assertFalse(AndroidCentralRoute.deadline(s, wait.state.expected).accepted);
            assertEquals(AndroidCentralRoute.Phase.DISCOVERING, s.phase);
        }
        BleRouteTransition<AndroidCentralRoute.State> late =
                AndroidCentralRoute.servicesDiscovered(s, s.expected, complete(), true);
        assertTrue(hasEffect(late, BleRouteEffect.Type.READ_PEER_PROOF));
        assertEquals(owner.ownerId, late.state.activeOwnerId);
        assertFalse(late.state.notificationsReady());
    }

    private static BleRouteTransition<AndroidCentralRoute.State> appleOnlyWait(AndroidCentralRoute.State s) {
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(true), true).state;
        return AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS);
    }

    @Test public void serviceChangeDuringTwentySecondWaitCoalescesAndPreservesUnusedCheck() {
        AndroidCentralRoute.State s = enrolledDiscovery();
        BleRouteToken owner = s.expected;
        for (long delay : new long[]{2_000, 4_000, 6_000, 9_000, 15_000}) {
            BleRouteTransition<AndroidCentralRoute.State> wait = appleOnlyWait(s);
            assertEquals(delay, firstEffect(wait, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
            s = AndroidCentralRoute.deadline(wait.state, wait.state.expected).state;
        }
        BleRouteTransition<AndroidCentralRoute.State> previous = appleOnlyWait(s);
        assertEquals(20_000L, firstEffect(previous, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
        s = AndroidCentralRoute.serviceChanged(previous.state, owner).state;
        assertFalse(AndroidCentralRoute.deadline(s, previous.state.expected).accepted);
        BleRouteTransition<AndroidCentralRoute.State> bonus = appleOnlyWait(s);
        assertEquals(2_200L, firstEffect(bonus, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
        assertTrue(bonus.state.detail.contains("change_recheck=true"));
        assertFalse(bonus.state.notificationsReady());
        for (int n = 0; n < 20; n++) {
            BleRouteTransition<AndroidCentralRoute.State> duplicate =
                    AndroidCentralRoute.serviceChanged(bonus.state, owner);
            assertFalse(duplicate.accepted);
            assertTrue(duplicate.effects.isEmpty());
        }
        BleRouteTransition<AndroidCentralRoute.State> check =
                AndroidCentralRoute.deadline(bonus.state, bonus.state.expected);
        assertEquals(1, countEffects(check, BleRouteEffect.Type.DISCOVER_SERVICES));
        assertFalse(hasEffect(check, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(AndroidCentralRoute.deadline(check.state, bonus.state.expected).accepted);
        assertEquals(owner.ownerId, check.state.activeOwnerId);
        BleRouteTransition<AndroidCentralRoute.State> resumed = appleOnlyWait(check.state);
        assertEquals(20_000L, firstEffect(resumed, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
        s = AndroidCentralRoute.deadline(resumed.state, resumed.state.expected).state;
        BleRouteTransition<AndroidCentralRoute.State> slow = appleOnlyWait(s);
        assertEquals(30_000L, firstEffect(slow, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
        s = AndroidCentralRoute.serviceChanged(slow.state, owner).state;
        bonus = appleOnlyWait(s);
        assertEquals(2_200L, firstEffect(bonus, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
        s = AndroidCentralRoute.radioOff(bonus.state, owner.epoch).state;
        assertFalse(AndroidCentralRoute.deadline(s, bonus.state.expected).accepted);
    }

    @Test public void changedAfterHello242CannotPromoteAnEmptyGraphOrForgetRefusal() {
        AndroidCentralRoute.State s = enrolledDiscovery();
        BleRouteToken owner = s.expected;
        IphoneGattInventoryV2 all = new IphoneGattInventoryV2(
                true,true,true,true,true,true,true,true,true,true);
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, all).state;
        s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.helperPublicationBlocked(s, s.expected,
                AndroidCentralRoute.HelperBlock.HELLO_STATUS_242).state;
        BleRouteToken cancelled = s.expected;
        s = AndroidCentralRoute.serviceChanged(s, owner).state;
        BleRouteTransition<AndroidCentralRoute.State> wait = appleOnlyWait(s);
        assertEquals(2_200L, firstEffect(wait, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
        assertFalse(AndroidCentralRoute.deadline(wait.state, cancelled).accepted);
        assertFalse(wait.state.notificationsReady());
        s = AndroidCentralRoute.deadline(wait.state, wait.state.expected).state;
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
        assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER, s.phase);
        assertFalse(s.notificationsReady());
        wait = AndroidCentralRoute.helperPublicationBlocked(s, s.expected,
                AndroidCentralRoute.HelperBlock.HELLO_STATUS_242);
        assertEquals(20_000L, firstEffect(wait, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
    }

    @Test public void restoredHelperAfter242SplitsOneGapAndStillRequiresProof() {
        for (boolean restored : new boolean[]{false, true}) {
            AndroidCentralRoute.State s = enrolledDiscovery();
            BleRouteToken owner = s.expected;
            IphoneGattInventoryV2 all = new IphoneGattInventoryV2(
                    true,true,true,true,true,true,true,true,true,true);
            s = AndroidCentralRoute.servicesDiscovered(s, s.expected, all).state;
            s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
            BleRouteToken oldProof = s.expected;
            s = AndroidCentralRoute.helperPublicationBlocked(s, oldProof,
                    AndroidCentralRoute.HelperBlock.HELLO_STATUS_242).state;
            s = AndroidCentralRoute.serviceChanged(s, owner).state;
            int fired = 0;
            for (long delay : new long[]{2_200, 2_000, 4_000, 6_000, 4_500, 4_500, 15_000, 20_000, 30_000}) {
                BleRouteTransition<AndroidCentralRoute.State> wait = appleOnlyWait(s);
                assertEquals(delay, firstEffect(wait, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
                assertFalse(wait.state.notificationsReady());
                assertFalse(hasEffect(wait, BleRouteEffect.Type.CLOSE_GATT));
                assertEquals(owner.ownerId, wait.state.activeOwnerId);
                s = AndroidCentralRoute.deadline(wait.state, wait.state.expected).state;
                assertEquals(AndroidCentralRoute.Phase.DISCOVERING, s.phase);
                assertFalse(AndroidCentralRoute.deadline(s, wait.state.expected).accepted);
                if (++fired == 5 && restored) break;
            }
            s = AndroidCentralRoute.servicesDiscovered(s, s.expected, all).state;
            s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
            assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER, s.phase);
            assertFalse(s.notificationsReady());
            assertFalse(AndroidCentralRoute.peerProof(s, oldProof, helperProof(HELPER),
                    GattResultV2.SUCCESS).accepted);
            BleRouteTransition<AndroidCentralRoute.State> refused = AndroidCentralRoute.helperPublicationBlocked(
                    s, s.expected, AndroidCentralRoute.HelperBlock.HELLO_STATUS_242);
            assertEquals(20_000L, firstEffect(refused, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
        }
    }

    @Test public void missingHelperAfter242AndTwoChangesRetiresOnceAfterQuietDiscovery() {
        // 25 Dec, 11:37. F201 disappeared after the HELLO. Two indications cancelled
        // the refusal timer and the first half of the split wait, respectively.
        AndroidCentralRoute.State s = enrolledDiscovery();
        BleRouteToken owner = s.expected;
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected,
                new IphoneGattInventoryV2(true,true,true,true,true,true,true,true,true,true)).state;
        s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        BleRouteToken oldProof = s.expected;
        s = AndroidCentralRoute.helperPublicationBlocked(s, oldProof,
                AndroidCentralRoute.HelperBlock.HELLO_STATUS_242).state;
        s = AndroidCentralRoute.serviceChanged(s, owner).state;
        int index = 0;
        for (long delay : new long[]{2_200, 2_000, 4_000, 6_000, 4_500, 2_200,
                4_500, 4_500, 15_000, 20_000, 30_000, 30_000, 30_000}) {
            BleRouteTransition<AndroidCentralRoute.State> wait = appleOnlyWait(s);
            assertEquals(delay, firstEffect(wait, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
            assertFalse(wait.state.notificationsReady());
            assertEquals(owner.ownerId, wait.state.activeOwnerId);
            s = (++index == 5 ? AndroidCentralRoute.serviceChanged(wait.state, owner)
                    : AndroidCentralRoute.deadline(wait.state, wait.state.expected)).state;
            assertFalse(AndroidCentralRoute.deadline(s, wait.state.expected).accepted);
        }
        BleRouteTransition<AndroidCentralRoute.State> retire =
                AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(true));
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, retire.state.phase);
        assertEquals(1, countEffects(retire, BleRouteEffect.Type.CLOSE_GATT));
        assertTrue(hasEffect(retire, BleRouteEffect.Type.RESET_SESSION_STATE));
        assertFalse(hasEffect(retire, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertFalse(AndroidCentralRoute.retryElapsed(retire.state, retire.state.expected, true).accepted);
        assertFalse(AndroidCentralRoute.attemptTeardownComplete(retire.state, owner).accepted);
        s = AndroidCentralRoute.attemptTeardownComplete(retire.state, retire.state.expected).state;
        s = AndroidCentralRoute.retryElapsed(s, s.expected, true).state;
        assertNotEquals(owner.ownerId, s.activeOwnerId);
        s = AndroidCentralRoute.connected(s, s.expected, true).state;
        for (int i = 0; i < 16; ++i) {
            s = appleOnlyWait(s).state;
            assertTrue(s.helperMissingAfterRetry());
            assertFalse(s.notificationsReady());
            s = AndroidCentralRoute.deadline(s, s.expected).state;
        }
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
        assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER, s.phase);
        assertFalse(AndroidCentralRoute.peerProof(s, oldProof, helperProof(HELPER),
                GattResultV2.SUCCESS).accepted);
        assertFalse(s.notificationsReady());
        s = AndroidCentralRoute.peerProof(s, s.expected, helperProof(HELPER), GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.routeControlSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.telemetrySubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.notificationSourceSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertFalse(s.notificationsReady());
        assertTrue(AndroidCentralRoute.dataSourceSubscribed(s, s.expected, GattResultV2.SUCCESS).state.isReady());
    }

    @Test public void missingServiceAfter242WithoutIndicationKeepsOtherRefusalsSeparate() {
        for (AndroidCentralRoute.HelperBlock block : AndroidCentralRoute.HelperBlock.values()) {
            AndroidCentralRoute.State s = enrolledDiscovery();
            BleRouteToken owner = s.expected;
            if (block != AndroidCentralRoute.HelperBlock.MULTIPLE_SERVICES) {
                s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
            }
            s = AndroidCentralRoute.helperPublicationBlocked(s, s.expected, block).state;
            s = AndroidCentralRoute.deadline(s, s.expected).state;
            for (int i = 0; i < 6; ++i) {
                s = AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(false)).state;
                assertTrue(s.helperServiceMissing());
                assertEquals(owner.ownerId, s.activeOwnerId);
                assertFalse(s.notificationsReady());
                s = AndroidCentralRoute.deadline(s, s.expected).state;
            }
            s = AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(false)).state;
            assertEquals(block == AndroidCentralRoute.HelperBlock.HELLO_STATUS_242
                    ? AndroidCentralRoute.Phase.RETRY_DRAINING
                    : AndroidCentralRoute.Phase.WAIT_HELPER_PUBLICATION, s.phase);
        }
    }

    @Test public void repeated242RequiresSlowAbsenceAndCannotOverrideAnotherRefusal() {
        for (int rejectedAt : new int[]{-1, 0, 1}) {
            AndroidCentralRoute.State s = enrolledDiscovery();
            for (int i = 0; i < 2; i++) {
                s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
                BleRouteTransition<AndroidCentralRoute.State> wait = AndroidCentralRoute.helperPublicationBlocked(
                        s, s.expected, i == rejectedAt ? AndroidCentralRoute.HelperBlock.HELLO_REJECTED
                                : AndroidCentralRoute.HelperBlock.HELLO_STATUS_242);
                assertEquals(i == 0 ? 2_000L : 20_000L,
                        firstEffect(wait, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
                s = AndroidCentralRoute.deadline(wait.state, wait.state.expected).state;
            }
            for (int i = 0; i < 6; ++i) {
                s = appleOnlyWait(s).state;
                assertTrue(s.helperServiceMissing());
                assertFalse(s.notificationsReady());
                s = AndroidCentralRoute.deadline(s, s.expected).state;
            }
            s = AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(true)).state;
            assertEquals(rejectedAt < 0 ? AndroidCentralRoute.Phase.RETRY_DRAINING
                    : AndroidCentralRoute.Phase.SUBSCRIBING_SERVICE_CHANGED, s.phase);
        }
    }

    private static AndroidCentralRoute.State replacementDiscovery(boolean changes) {
        AndroidCentralRoute.State s = enrolledDiscovery();
        BleRouteToken old = s.expected;
        long nominal = 0;
        for (int i = 0; i < 6; ++i) {
            BleRouteTransition<AndroidCentralRoute.State> wait = changes ? appleOnlyWait(s)
                    : AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(false));
            assertTrue(wait.state.helperServiceMissing());
            assertFalse(wait.state.helperMissingAfterRetry());
            assertFalse(hasEffect(wait, BleRouteEffect.Type.CLOSE_GATT));
            nominal += firstEffect(wait, BleRouteEffect.Type.ARM_DEADLINE).delayMillis;
            s = AndroidCentralRoute.deadline(wait.state, wait.state.expected).state;
            assertEquals(old.ownerId, s.activeOwnerId);
        }
        assertEquals(changes ? 56_000L : 51_000L, nominal);
        BleRouteToken lastRead = s.expected;
        BleRouteTransition<AndroidCentralRoute.State> retire =
                AndroidCentralRoute.servicesDiscovered(s, lastRead, appleOnly(changes));
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, retire.state.phase);
        assertEquals(1, countEffects(retire, BleRouteEffect.Type.CLOSE_GATT));
        assertEquals(old.ownerId, firstEffect(retire, BleRouteEffect.Type.CLOSE_GATT).token.ownerId);
        assertTrue(hasEffect(retire, BleRouteEffect.Type.RESET_SESSION_STATE));
        assertFalse(hasEffect(retire, BleRouteEffect.Type.CONNECT_SELECTED_BOND));
        assertFalse(hasEffect(retire, BleRouteEffect.Type.ARM_RETRY));
        assertFalse(AndroidCentralRoute.serviceChanged(retire.state, old).accepted);
        assertFalse(AndroidCentralRoute.servicesDiscovered(retire.state, lastRead, complete()).accepted);
        assertFalse(AndroidCentralRoute.attemptTeardownComplete(retire.state, lastRead).accepted);
        assertFalse(AndroidCentralRoute.retryElapsed(retire.state, retire.state.expected, true).accepted);
        s = AndroidCentralRoute.attemptTeardownComplete(retire.state, retire.state.expected).state;
        assertEquals(AndroidCentralRoute.Phase.RETRY_WAIT, s.phase);
        assertFalse(AndroidCentralRoute.attemptTeardownComplete(s, retire.state.expected).accepted);
        s = AndroidCentralRoute.retryElapsed(s, s.expected, true).state;
        assertEquals(AndroidCentralRoute.Phase.CONNECTING, s.phase);
        assertNotEquals(old.ownerId, s.activeOwnerId);
        assertFalse(AndroidCentralRoute.connected(s, old, true).accepted);
        return AndroidCentralRoute.connected(s, s.expected, true).state;
    }

    @Test public void quietMissingHelperReplacesOnceThenLateProofRecovers() {
        AndroidCentralRoute.State s = replacementDiscovery(true);
        BleRouteToken replacement = s.expected;
        for (int i = 0; i < 40; ++i) {
            BleRouteTransition<AndroidCentralRoute.State> wait = appleOnlyWait(s);
            assertTrue(wait.state.helperMissingAfterRetry());
            assertFalse(wait.state.notificationsReady());
            assertFalse(hasEffect(wait, BleRouteEffect.Type.CLOSE_GATT));
            s = AndroidCentralRoute.deadline(wait.state, wait.state.expected).state;
            assertEquals(replacement.ownerId, s.activeOwnerId);
        }
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
        assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER, s.phase);
        assertFalse(s.notificationsReady());
        s = AndroidCentralRoute.peerProof(s, s.expected, helperProof(HELPER), GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.routeControlSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.telemetrySubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.notificationSourceSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertFalse(s.notificationsReady());
        s = AndroidCentralRoute.dataSourceSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertTrue(s.isReady());
    }

    @Test public void serviceChangedRestartsQuietWindowAndRefusalKeepsItsOwnBackoff() {
        AndroidCentralRoute.State s = enrolledDiscovery();
        BleRouteToken owner = s.expected;
        for (int i = 0; i < 5; i++) {
            s = appleOnlyWait(s).state;
            s = AndroidCentralRoute.deadline(s, s.expected).state;
        }
        s = appleOnlyWait(s).state;
        s = AndroidCentralRoute.serviceChanged(s, owner).state;
        for (int i = 0; i < 6; i++) {
            s = appleOnlyWait(s).state;
            assertTrue(s.helperServiceMissing());
            assertFalse(s.helperMissingAfterRetry());
            s = AndroidCentralRoute.deadline(s, s.expected).state;
        }
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
        s = AndroidCentralRoute.helperPublicationBlocked(s, s.expected,
                AndroidCentralRoute.HelperBlock.HELLO_REJECTED).state;
        s = AndroidCentralRoute.deadline(s, s.expected).state;
        for (int i = 0; i < 20; i++) {
            s = appleOnlyWait(s).state;
            assertTrue(s.helperServiceMissing());
            assertEquals(owner.ownerId, s.activeOwnerId);
            assertFalse(s.notificationsReady());
            assertEquals(i >= 6, s.helperMissingAfterRetry());
            s = AndroidCentralRoute.deadline(s, s.expected).state;
        }
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
        BleRouteTransition<AndroidCentralRoute.State> next = AndroidCentralRoute.helperPublicationBlocked(
                s, s.expected, AndroidCentralRoute.HelperBlock.HELLO_REJECTED);
        assertEquals(20_000L, firstEffect(next, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
        assertEquals(owner.ownerId, next.state.activeOwnerId);
    }

    @Test public void manualPublicationProbeNeverConsumesTimersOrBypassesRefusal() {
        AndroidCentralRoute.State s = enrolledDiscovery();
        BleRouteToken owner = s.expected;
        for (int i = 0; i < 12; ++i) {
            AndroidCentralRoute.State wait = appleOnlyWait(s).state;
            BleRouteTransition<AndroidCentralRoute.State> user =
                    AndroidCentralRoute.manualPublicationCheck(wait, wait.expected);
            assertEquals(1, countEffects(user, BleRouteEffect.Type.DISCOVER_SERVICES));
            assertEquals(owner.ownerId, user.state.activeOwnerId);
            assertFalse(AndroidCentralRoute.deadline(user.state, wait.expected).accepted);
            assertFalse(AndroidCentralRoute.manualPublicationCheck(user.state, wait.expected).accepted);
            s = user.state;
        }
        s = appleOnlyWait(s).state;
        s = AndroidCentralRoute.serviceChanged(s, owner).state;
        s = appleOnlyWait(s).state;
        assertFalse(AndroidCentralRoute.manualPublicationCheck(s, s.expected).accepted);
        s = AndroidCentralRoute.deadline(s, s.expected).state;
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
        s = AndroidCentralRoute.helperPublicationBlocked(s, s.expected,
                AndroidCentralRoute.HelperBlock.HELLO_REJECTED).state;
        assertFalse(AndroidCentralRoute.manualPublicationCheck(s, s.expected).accepted);
    }

    @Test public void absentServiceChangedUsesSameOwnerTimerAndRadioOffClosesIt() {
        AndroidCentralRoute.State s = replacementDiscovery(false);
        BleRouteTransition<AndroidCentralRoute.State> wait;
        for (long delay : new long[]{2_000L, 4_000L, 6_000L, 9_000L, 15_000L, 15_000L, 15_000L}) {
            wait = AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(false));
            assertTrue(wait.state.helperServiceMissing());
            assertEquals(delay, firstEffect(wait, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
            s = AndroidCentralRoute.deadline(wait.state, wait.state.expected).state;
        }
        wait = AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(false));
        assertEquals(15_000L, firstEffect(wait, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
        assertFalse(wait.state.notificationsReady());
        BleRouteTransition<AndroidCentralRoute.State> off =
                AndroidCentralRoute.radioOff(wait.state, s.epoch);
        assertTrue(hasEffect(off, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(AndroidCentralRoute.deadline(off.state, wait.state.expected).accepted);
    }

    @Test public void afterLiveProofOnlyNsAndDsCanReopenLimitedDelivery() {
        AndroidCentralRoute.State s = fullRouteWithChanges();
        BleRouteToken owner = new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL, s.epoch, s.activeOwnerId, 1);
        s = AndroidCentralRoute.serviceChanged(s, owner).state;
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(true), true).state;
        s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_NOTIFICATION_SOURCE, s.phase);
        assertFalse(AndroidCentralRoute.acceptsTelemetry(s, owner));
        assertFalse(s.notificationsReady());
        s = AndroidCentralRoute.notificationSourceSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertFalse(s.notificationsReady());
        BleRouteTransition<AndroidCentralRoute.State> limited =
                AndroidCentralRoute.dataSourceSubscribed(s, s.expected, GattResultV2.SUCCESS);
        assertTrue(limited.state.notificationsReady());
        assertFalse(limited.state.isReady());
        assertFalse(hasEffect(limited, BleRouteEffect.Type.REPORT_READY));
        assertTrue(hasEffect(limited, BleRouteEffect.Type.REPORT_NOTIFICATIONS_ONLY));
        assertFalse(AndroidCentralRoute.acceptsTelemetry(limited.state, owner));
        s = AndroidCentralRoute.serviceChanged(limited.state, owner).state;
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete(), true).state;
        assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER, s.phase);
        assertFalse(s.notificationsReady());
    }

    @Test public void continuityFailsClosedAfterLostBondOrOwnerReplacement() {
        AndroidCentralRoute.State s = fullRouteWithChanges();
        BleRouteToken owner = new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL, s.epoch, s.activeOwnerId, 1);
        s = AndroidCentralRoute.serviceChanged(s, owner).state;
        for (boolean replace : new boolean[]{false,true}) {
            AndroidCentralRoute.State next = s;
            if (replace) {
                next = AndroidCentralRoute.linkLost(next, owner, "lost").state;
                next = AndroidCentralRoute.attemptTeardownComplete(next, next.expected).state;
                next = AndroidCentralRoute.retryElapsed(next, next.expected, true).state;
                next = AndroidCentralRoute.connected(next, next.expected, true).state;
                assertFalse(AndroidCentralRoute.serviceChanged(next, owner).accepted);
            }
            next = AndroidCentralRoute.servicesDiscovered(next, next.expected, appleOnly(true), replace).state;
            next = AndroidCentralRoute.serviceChangedSubscribed(next,next.expected,GattResultV2.SUCCESS).state;
            assertEquals(AndroidCentralRoute.Phase.WAIT_HELPER_PUBLICATION, next.phase);
            assertFalse(next.notificationsReady());
        }
    }

    @Test public void post133FastWakeRequiresTerminalDrainOfLastAttempt() {
        AndroidCentralRoute.State s = startEnrolled(new BleRouteEpoch(391L, 2L));
        s = AndroidCentralRoute.startupQuietElapsed(s, s.expected, true).state;
        for (int i = 1; i <= AndroidCentralRoute.MAX_ATTEMPTS_PER_EPOCH; i++) {
            if (s.phase == AndroidCentralRoute.Phase.SCANNING)
                s = AndroidCentralRoute.enrolledConnectableAdvertisement(s, s.expected).state;
            s = AndroidCentralRoute.registeredConnectionError133(s, s.expected).state;
            s = AndroidCentralRoute.sameOwnerReassertElapsed(s, s.expected).state;
            s = AndroidCentralRoute.registeredSilentConnection(s, s.expected).state;
            assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, s.phase);
            assertFalse(AndroidCentralRoute.deadline(s, s.expected).state.retiringAfter133);
            s = AndroidCentralRoute.attemptTeardownComplete(s, s.expected).state;
            if (i < AndroidCentralRoute.MAX_ATTEMPTS_PER_EPOCH) {
                assertFalse(s.retiringAfter133);
                s = AndroidCentralRoute.retryElapsed(s, s.expected, true).state;
            }
        }
        assertEquals(AndroidCentralRoute.Phase.FAILED, s.phase);
        assertTrue(s.retiringAfter133);
        assertEquals(0L, s.activeOwnerId);
    }

    @Test public void hello242ThenAppleOnlyThenRestoredHelperNeedsFreshProofBeforeDelivery() {
        AndroidCentralRoute.State s = enrolledDiscovery();
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
        BleRouteToken oldProof = s.expected;
        BleRouteTransition<AndroidCentralRoute.State> wait =
                AndroidCentralRoute.helperPublicationBlocked(s, oldProof,
                        AndroidCentralRoute.HelperBlock.HELLO_STATUS_242);
        assertTrue(wait.accepted);
        assertFalse(wait.state.helperServiceMissing());
        assertTrue(wait.state.detail.contains("HELLO_STATUS_242"));
        long elapsed = 0L;
        // No Service Changed indication arrives. Helper becomes visible at 17 seconds.
        for (long probe : new long[]{2_000L, 6_000L, 12_000L, 21_000L}) {
            assertEquals(AndroidCentralRoute.Phase.WAIT_HELPER_PUBLICATION, wait.state.phase);
            assertFalse(wait.state.notificationsReady());
            assertFalse(hasEffect(wait, BleRouteEffect.Type.ARM_ANCS_PARSER));
            assertFalse(hasEffect(wait, BleRouteEffect.Type.CLOSE_GATT));
            assertEquals(oldProof.ownerId, wait.state.activeOwnerId);
            assertEquals(0, wait.state.consecutiveFailures);
            elapsed += firstEffect(wait, BleRouteEffect.Type.ARM_DEADLINE).delayMillis;
            assertEquals(probe, elapsed);
            assertFalse(AndroidCentralRoute.peerProof(wait.state, oldProof, helperProof(HELPER),
                    GattResultV2.SUCCESS).accepted);
            s = AndroidCentralRoute.deadline(wait.state, wait.state.expected).state;
            assertEquals(AndroidCentralRoute.Phase.DISCOVERING, s.phase);
            if (elapsed < 17_000L) {
                s = AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(true), true).state;
                wait = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS);
                assertTrue(wait.state.helperServiceMissing());
            }
        }
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected,
                new IphoneGattInventoryV2(true,true,true,true,true,true,true,true,true,true), true).state;
        s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertFalse(s.helperServiceMissing());
        assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER, s.phase);
        assertFalse(s.notificationsReady());
        assertFalse(AndroidCentralRoute.peerProof(s, oldProof, helperProof(HELPER),
                GattResultV2.SUCCESS).accepted);
        s = AndroidCentralRoute.peerProof(s, s.expected, helperProof(HELPER), GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.routeControlSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.telemetrySubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.notificationSourceSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertFalse(s.notificationsReady());
        s = AndroidCentralRoute.dataSourceSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertTrue(s.isReady());
        assertEquals(oldProof.ownerId, s.activeOwnerId);
    }

    @Test public void lateHelloRefusalHasSeparateBudgetEvenWhenPublicationComesAndGoes() {
        AndroidCentralRoute.State s = replacementDiscovery(true);
        BleRouteToken owner = s.expected;
        for (int i = 0; i < 20; i++) {
            s = AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(true)).state;
            s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
            s = AndroidCentralRoute.deadline(s, s.expected).state;
        }
        for (long delay : new long[]{2_000L, 20_000L, 60_000L, 60_000L}) {
            s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
            BleRouteTransition<AndroidCentralRoute.State> blocked =
                    AndroidCentralRoute.helperPublicationBlocked(s, s.expected,
                            AndroidCentralRoute.HelperBlock.HELLO_STATUS_242);
            assertEquals(delay, firstEffect(blocked, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
            assertFalse(blocked.state.helperServiceMissing());
            assertFalse(blocked.state.notificationsReady());
            s = AndroidCentralRoute.deadline(blocked.state, blocked.state.expected).state;
            s = AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(true)).state;
            BleRouteTransition<AndroidCentralRoute.State> absent =
                    AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS);
            assertTrue(absent.state.helperServiceMissing());
            assertEquals(30_000L, firstEffect(absent, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
            assertEquals(owner.ownerId, absent.state.activeOwnerId);
            s = AndroidCentralRoute.serviceChanged(absent.state, owner).state;
            assertFalse(AndroidCentralRoute.deadline(s, absent.state.expected).accepted);
        }
    }

    @Test public void hello242CannotHideRealLinkLossOrReopenWithAnOldTimer() {
        AndroidCentralRoute.State s = enrolledDiscovery();
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
        BleRouteToken owner = s.expected;
        s = AndroidCentralRoute.helperPublicationBlocked(s, owner,
                AndroidCentralRoute.HelperBlock.HELLO_STATUS_242).state;
        BleRouteTransition<AndroidCentralRoute.State> lost =
                AndroidCentralRoute.linkLost(s, owner, "actual disconnect");
        assertTrue(hasEffect(lost, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(AndroidCentralRoute.deadline(lost.state, s.expected).accepted);
        assertFalse(lost.state.notificationsReady());
    }

    @Test public void routineHelloRefusalBacksOffOnSameOwnerUntilNewProofSucceeds() {
        AndroidCentralRoute.State s = enrolledDiscovery();
        BleRouteToken owner = s.expected;
        for (long delay : new long[]{2_000L, 20_000L, 60_000L, 60_000L}) {
            s = AndroidCentralRoute.servicesDiscovered(s, s.expected,
                    new IphoneGattInventoryV2(true,true,true,true,true,true,true,true,true,true)).state;
            s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
            BleRouteToken oldProof = s.expected;
            BleRouteTransition<AndroidCentralRoute.State> wait =
                    AndroidCentralRoute.helperPublicationBlocked(s, oldProof,
                            AndroidCentralRoute.HelperBlock.HELLO_REJECTED);
            assertTrue(wait.accepted);
            assertEquals(AndroidCentralRoute.Phase.WAIT_HELPER_PUBLICATION, wait.state.phase);
            assertEquals(owner.ownerId, wait.state.activeOwnerId);
            assertEquals(0, wait.state.consecutiveFailures);
            assertFalse(wait.state.notificationsReady());
            assertFalse(hasEffect(wait, BleRouteEffect.Type.CLOSE_GATT));
            assertFalse(hasEffect(wait, BleRouteEffect.Type.SUBSCRIBE_ANCS_NOTIFICATION_SOURCE));
            assertEquals(delay, firstEffect(wait, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
            assertFalse(AndroidCentralRoute.peerProof(wait.state, oldProof,
                    helperProof(HELPER), GattResultV2.SUCCESS).accepted);
            assertFalse(AndroidCentralRoute.deadline(wait.state, oldProof).accepted);
            s = AndroidCentralRoute.deadline(wait.state, wait.state.expected).state;
            assertEquals(AndroidCentralRoute.Phase.DISCOVERING, s.phase);
        }
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
        assertFalse(s.notificationsReady());
        s = AndroidCentralRoute.peerProof(s, s.expected, helperProof(HELPER), GattResultV2.SUCCESS).state;
        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_ROUTE_CONTROL, s.phase);
        assertEquals(owner.ownerId, s.activeOwnerId);
    }

    @Test public void duplicateHelperNeverGrantsNotificationsOnlyEvenAfterVerifiedLink() {
        AndroidCentralRoute.State s = fullRouteWithChanges();
        BleRouteToken owner = new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL, s.epoch, s.activeOwnerId, 1);
        s = AndroidCentralRoute.serviceChanged(s, owner).state;
        BleRouteTransition<AndroidCentralRoute.State> wait =
                AndroidCentralRoute.helperPublicationBlocked(s, s.expected,
                        AndroidCentralRoute.HelperBlock.MULTIPLE_SERVICES);
        assertTrue(wait.accepted);
        assertFalse(wait.state.notificationsReady());
        assertFalse(hasEffect(wait, BleRouteEffect.Type.READ_PEER_PROOF));
        assertFalse(hasEffect(wait, BleRouteEffect.Type.CLOSE_GATT));
        s = AndroidCentralRoute.serviceChanged(wait.state, owner).state;
        assertFalse(AndroidCentralRoute.deadline(s, wait.state.expected).accepted);
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(true), true).state;
        s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertEquals(AndroidCentralRoute.Phase.WAIT_HELPER_PUBLICATION, s.phase);
        s = AndroidCentralRoute.serviceChanged(s, owner).state;
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete(), true).state;
        assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER, s.phase);
        assertFalse(s.notificationsReady());
    }

    @Test public void onlyCurrentEnrolledOperationCanDeferProofAndRadioOffStillDrains() {
        AndroidCentralRoute.State s = enrolledDiscovery();
        BleRouteToken discovery = s.expected;
        assertFalse(AndroidCentralRoute.helperPublicationBlocked(s, discovery,
                AndroidCentralRoute.HelperBlock.HELLO_REJECTED).accepted);
        s = AndroidCentralRoute.servicesDiscovered(s, discovery, complete()).state;
        assertFalse(AndroidCentralRoute.helperPublicationBlocked(s, discovery,
                AndroidCentralRoute.HelperBlock.HELLO_REJECTED).accepted);
        assertFalse(AndroidCentralRoute.helperPublicationBlocked(s, s.expected,
                AndroidCentralRoute.HelperBlock.MULTIPLE_SERVICES).accepted);
        s = AndroidCentralRoute.helperPublicationBlocked(s, s.expected,
                AndroidCentralRoute.HelperBlock.ROUTINE_UNAVAILABLE).state;
        BleRouteTransition<AndroidCentralRoute.State> off = AndroidCentralRoute.radioOff(s, s.epoch);
        assertTrue(hasEffect(off, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(AndroidCentralRoute.deadline(off.state, s.expected).accepted);
        s = serviceChangedPending();
        s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertFalse(AndroidCentralRoute.helperPublicationBlocked(s, s.expected,
                AndroidCentralRoute.HelperBlock.HELLO_REJECTED).accepted);
    }

    @Test public void invalidC4RediscoveryRenewsProofAndRequiresAllSubscriptions() {
        AndroidCentralRoute.State s = enrolledDiscovery();
        IphoneGattInventoryV2 both = new IphoneGattInventoryV2(
                true, true, true, true, true, true, true, true, true, true);
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, both).state;
        s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        BleRouteToken old = s.expected;
        assertTrue(s.ancsAvailable && s.serviceChangedArmed);
        BleRouteTransition<AndroidCentralRoute.State> first = AndroidCentralRoute.peerProof(
                s, old, null, GattResultV2.fromAndroidStatus(1));
        assertTrue(first.accepted);
        assertEquals(AndroidCentralRoute.Phase.DISCOVERING, first.state.phase);
        assertFalse(first.state.ancsAvailable || first.state.serviceChangedArmed);
        assertEquals(1, first.state.invalidHandleRediscoveries);
        assertEquals(0, first.state.consecutiveFailures);
        assertTrue(first.state.expected.sameOwner(old));
        assertTrue(first.state.expected.operationId > old.operationId);
        assertEquals(old, firstEffect(first, BleRouteEffect.Type.CANCEL_DEADLINE).token);
        assertEquals(first.state.expected, firstEffect(first, BleRouteEffect.Type.DISCOVER_SERVICES).token);
        assertEquals(AndroidCentralRoute.DISCOVERY_TIMEOUT_MS,
                firstEffect(first, BleRouteEffect.Type.ARM_DEADLINE).delayMillis);
        assertTrue(hasEffect(first, BleRouteEffect.Type.RESET_SESSION_STATE));
        assertTrue(indexOf(first, BleRouteEffect.Type.RESET_SESSION_STATE)
                < indexOf(first, BleRouteEffect.Type.DISCOVER_SERVICES));
        assertFalse(hasEffect(first, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(first.state.notificationsReady());
        assertFalse(AndroidCentralRoute.acceptsTelemetry(first.state, old));
        assertFalse(AndroidCentralRoute.deadline(first.state, old).accepted);
        s = AndroidCentralRoute.servicesDiscovered(first.state, first.state.expected, both).state;
        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_SERVICE_CHANGED, s.phase);
        s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER, s.phase);
        assertFalse(AndroidCentralRoute.peerProof(s, old, null, GattResultV2.INVALID_HANDLE).accepted);
        assertFalse(AndroidCentralRoute.peerProof(s, old, helperProof(HELPER), GattResultV2.SUCCESS).accepted);
        assertFalse(s.notificationsReady());
        assertEquals("", s.helperInstallationId);
        s = AndroidCentralRoute.peerProof(s, s.expected, helperProof(HELPER), GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.routeControlSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.telemetrySubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        s = AndroidCentralRoute.notificationSourceSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertFalse(s.notificationsReady());
        s = AndroidCentralRoute.dataSourceSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertTrue(s.isReady());
        assertEquals(old.ownerId, s.activeOwnerId);
        assertEquals(0, s.invalidHandleRediscoveries);
    }

    @Test public void invalidC4CannotRefillFromMissingHelperOrServiceChanged() {
        AndroidCentralRoute.State s = enrolledDiscovery();
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
        BleRouteToken old = s.expected;
        s = AndroidCentralRoute.peerProof(s, old, null, GattResultV2.INVALID_HANDLE).state;
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, appleOnly(true), true).state;
        s = AndroidCentralRoute.serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS).state;
        assertTrue(s.helperServiceMissing());
        assertFalse(s.notificationsReady());
        BleRouteTransition<AndroidCentralRoute.State> manual =
                AndroidCentralRoute.manualPublicationCheck(s, s.expected);
        assertTrue(manual.accepted);
        assertEquals(1, manual.state.invalidHandleRediscoveries);
        assertFalse(manual.state.notificationsReady());
        assertFalse(AndroidCentralRoute.deadline(manual.state, s.expected).accepted);
        s = AndroidCentralRoute.serviceChanged(s, old).state;
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
        assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER, s.phase);
        assertEquals(1, s.invalidHandleRediscoveries);
        BleRouteTransition<AndroidCentralRoute.State> second = AndroidCentralRoute.peerProof(
                s, s.expected, null, GattResultV2.INVALID_HANDLE);
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, second.state.phase);
        assertTrue(hasEffect(second, BleRouteEffect.Type.CLOSE_GATT));
        assertFalse(hasEffect(second, BleRouteEffect.Type.DISCOVER_SERVICES));
        assertFalse(AndroidCentralRoute.retryElapsed(second.state, second.state.expected, true).accepted);
        assertFalse(AndroidCentralRoute.attemptTeardownComplete(second.state, old).accepted);
        s = AndroidCentralRoute.attemptTeardownComplete(second.state, second.state.expected).state;
        s = AndroidCentralRoute.retryElapsed(s, s.expected, true).state;
        assertEquals(AndroidCentralRoute.Phase.CONNECTING, s.phase);
        assertNotEquals(old.ownerId, s.activeOwnerId);
        assertEquals(0, s.invalidHandleRediscoveries);
    }

    @Test public void invalidC4RecoveryStopsForTimeoutRadioOffAndDisconnect() {
        AndroidCentralRoute.State s = enrolledDiscovery();
        s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
        BleRouteToken old = s.expected;
        s = AndroidCentralRoute.peerProof(s, old, null, GattResultV2.INVALID_HANDLE).state;
        for (BleRouteTransition<AndroidCentralRoute.State> retired : java.util.Arrays.asList(
                AndroidCentralRoute.deadline(s, s.expected),
                AndroidCentralRoute.radioOff(s, s.epoch),
                AndroidCentralRoute.linkLost(s, old, "lost"),
                AndroidCentralRoute.stop(s, s.epoch, "manual"))) {
            assertTrue(retired.accepted);
            assertTrue(hasEffect(retired, BleRouteEffect.Type.CLOSE_GATT));
            assertFalse(hasEffect(retired, BleRouteEffect.Type.DISCOVER_SERVICES));
            assertFalse(AndroidCentralRoute.servicesDiscovered(retired.state, s.expected, complete()).accepted);
            assertFalse(AndroidCentralRoute.peerProof(retired.state, old, null, GattResultV2.INVALID_HANDLE).accepted);
            assertFalse(retired.state.notificationsReady());
        }
    }

    @Test public void invalidC4RefusalAndRecheckDoNotRenewRediscovery() {
        for (AndroidCentralRoute.HelperBlock reason : new AndroidCentralRoute.HelperBlock[]{
                AndroidCentralRoute.HelperBlock.HELLO_REJECTED,
                AndroidCentralRoute.HelperBlock.HELLO_STATUS_242}) {
            AndroidCentralRoute.State s = enrolledDiscovery();
            s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
            s = AndroidCentralRoute.peerProof(s, s.expected, null, GattResultV2.INVALID_HANDLE).state;
            s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
            s = AndroidCentralRoute.helperPublicationBlocked(s, s.expected, reason).state;
            s = AndroidCentralRoute.deadline(s, s.expected).state;
            s = AndroidCentralRoute.servicesDiscovered(s, s.expected, complete()).state;
            s = AndroidCentralRoute.peerProof(s, s.expected, null, GattResultV2.INVALID_HANDLE).state;
            assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING, s.phase);
        }
    }
}
