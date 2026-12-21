/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import static dezz.status.widget.phone.transport.switching.BleRoleSwitchReducer.ControlTransmitResult.ACCEPTED;
import static dezz.status.widget.phone.transport.switching.BleRoleSwitchReducer.Phase.ACTIVE;
import static dezz.status.widget.phone.transport.switching.BleRoleSwitchReducer.Phase.FAILED;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import dezz.status.widget.phone.transport.switching.BleRoleSwitchCoordinator.ControlTransmit;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchCoordinator.Owner;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchCoordinator.WireSwitchToken;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchOrigin;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchReducer.ControlFrame;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchReducer.Failure;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchReducer.Phase;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchReducer.Role;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchReducer.Sequence;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchSnapshotCodec;
import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.junit.Test;

public final class IphoneDualTransportRuntimeV2Test {
    private static final long PROCESS = 0x1234L;

    @Test public void timedOutRestorationUsesFreshAdapterForNextSwitchEpoch() {
        Fixture fixture = new Fixture(false, "");
        fixture.factory.dropNextRestorationTerminal = true;
        fixture.startProduction();
        FakeTransport first = fixture.factory.created.get(0);
        assertTrue(first.preparedRestoration);
        fixture.scheduler.advanceBy(101L);
        assertEquals(FAILED, fixture.listener.lastDual.switchPhase);
        fixture.runtime.requestSameModeRecovery();
        fixture.scheduler.drain();
        assertEquals(2, fixture.factory.created.size());
        assertEquals(1, first.closeCount);
        FakeTransport second = fixture.factory.created.get(1);
        assertTrue(second.preparedRestoration);
        assertFalse(first.restorationOwner.equals(second.restorationOwner));
        assertEquals(0, second.startCount);
        fixture.scheduler.advanceBy(10L);
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
        assertEquals(3, fixture.factory.created.size());
        assertEquals(1, fixture.factory.created.get(2).startCount);
    }

    @Test public void selectedBluetoothAddressUsesAndroidUppercaseCanonicalForm() {
        IphoneDualTransportRuntimeV2.Config config = new IphoneDualTransportRuntimeV2.Config(
                " aa:bb:cc:dd:ee:ff ", IphoneBleMode.ANDROID_CENTRAL,
                true, true);
        IphoneTransportStartRequest request = new IphoneTransportStartRequest(
                new BleRouteEpoch(1L, 1L), config.selectedSystemBondAddress,
                "34f9515d-8d8d-4ef5-8b42-c052fdbe4e6f", true, 0L,
                IphoneAcquisitionModeV2.SELECTED_BOND);
        IphoneTransportStatusV2 status = new IphoneTransportStatusV2(
                IphoneBleMode.ANDROID_CENTRAL, new BleRouteEpoch(1L, 1L),
                IphoneTransportLifecycle.CONNECTING, "aa:bb:cc:dd:ee:ff",
                request.helperInstallationId, "probe", 0);

        assertEquals("AA:BB:CC:DD:EE:FF", config.selectedSystemBondAddress);
        assertEquals("AA:BB:CC:DD:EE:FF", request.selectedSystemBondAddress);
        assertEquals("AA:BB:CC:DD:EE:FF", status.selectedSystemBondAddress);
        assertEquals("34f9515d-8d8d-4ef5-8b42-c052fdbe4e6f",
                request.helperInstallationId);
    }

    @Test public void exactRoutePlatformDiagnosticCrossesRuntimeBoundary() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport active = fixture.factory.created.get(1);

        active.deliverPlatformDiagnostic(
                "connect_gatt callback elapsedMs=37, status=0, newState=2");
        fixture.scheduler.drain();

        assertEquals(IphoneBleMode.ANDROID_CENTRAL,
                fixture.listener.lastPlatformDiagnosticMode);
        assertEquals(active.startRequest.epoch,
                fixture.listener.lastPlatformDiagnosticEpoch);
        assertEquals("connect_gatt callback elapsedMs=37, status=0, newState=2",
                fixture.listener.lastPlatformDiagnostic);
    }

    @Test public void exactClassicPresenceWaitsForFreshTargetAndSkipsRestorationDrain() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        FakeTransport restorationDrain = fixture.factory.created.get(0);

        fixture.runtime.selectedPhonePresent();
        fixture.scheduler.drain();
        assertEquals(0, restorationDrain.selectedPhonePresentCount);

        fixture.scheduler.advanceBy(10L);
        FakeTransport active = fixture.factory.created.get(1);
        assertEquals(1, active.selectedPhonePresentCount);
        fixture.runtime.selectedPhonePresent();
        fixture.scheduler.drain();

        assertEquals(2, active.selectedPhonePresentCount);
        assertEquals(0, restorationDrain.selectedPhonePresentCount);
    }

    @Test public void absentSnapshotRunsDrainOnlyMigrationBeforeFreshTarget() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);

        assertEquals(1, fixture.factory.created.size());
        FakeTransport drain = fixture.factory.created.get(0);
        assertTrue(drain.preparedRestoration);
        assertEquals(0, drain.startCount);
        assertEquals(1, drain.stopCount);

        fixture.scheduler.advanceBy(10L);
        assertEquals(2, fixture.factory.created.size());
        FakeTransport active = fixture.factory.created.get(1);
        assertFalse(active.preparedRestoration);
        assertEquals(1, active.startCount);
        assertEquals(IphoneBleMode.ANDROID_CENTRAL, active.mode());
        assertEquals(IphoneAcquisitionModeV2.SELECTED_BOND,
                active.startRequest.acquisitionMode);
        assertTrue(active.startRequest.helperInstallationId.isEmpty());
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
        assertEquals(IphoneBleMode.ANDROID_CENTRAL, fixture.listener.lastDual.activeMode);
        assertTrue(fixture.store.hasSwitchSnapshot());
    }

    @Test public void connectedSwitchWaitsExactAckTerminalZeroAndDrainBeforeNewRoute() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport source = fixture.factory.created.get(1);
        source.remoteControl = true;

        fixture.runtime.requestMode(IphoneBleMode.ANDROID_PERIPHERAL);
        fixture.scheduler.drain();
        assertNotNull(source.lastTransmit);
        assertEquals(ControlFrame.CLOSE_REQUEST, source.lastTransmit.frame());
        assertEquals(2, fixture.factory.created.size());

        source.deliverControl(new IphoneRoleControlV2(
                IphoneRoleControlV2.Type.CLOSE_ACK,
                IphoneBleMode.ANDROID_PERIPHERAL,
                source.lastTransmit.wireToken().bytes()));
        fixture.scheduler.drain();
        assertEquals(1, source.stopCount);
        assertTrue(source.terminalDelivered);
        assertEquals(2, fixture.factory.created.size());

        fixture.scheduler.advanceBy(10L);
        assertEquals(3, fixture.factory.created.size());
        FakeTransport target = fixture.factory.created.get(2);
        assertEquals(IphoneBleMode.ANDROID_PERIPHERAL, target.mode());
        assertEquals(1, target.startCount);
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
        assertEquals(IphoneBleMode.ANDROID_PERIPHERAL, fixture.listener.lastDual.activeMode);
        assertEquals(1, source.closeCount);
    }

    @Test public void typedNoRemoteSwitchSkipsControlAndStillNeverOverlaps() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport source = fixture.factory.created.get(1);
        source.remoteControl = false;
        source.ownerCount = 0;

        fixture.runtime.requestMode(IphoneBleMode.ANDROID_PERIPHERAL);
        fixture.scheduler.drain();
        assertNull(source.lastTransmit);
        assertEquals(1, source.stopCount);
        assertEquals(2, fixture.factory.created.size());

        fixture.scheduler.advanceBy(10L);
        assertEquals(3, fixture.factory.created.size());
        assertEquals(IphoneBleMode.ANDROID_PERIPHERAL,
                fixture.factory.created.get(2).mode());
    }

    @Test public void ordinaryTerminalUsesSameRoleFreshGenerationWithoutControl() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport source = fixture.factory.created.get(1);

        source.deliverOrdinaryTerminal();
        fixture.scheduler.drain();
        assertNull(source.lastTransmit);
        assertEquals(2, fixture.factory.created.size());
        fixture.scheduler.advanceBy(10L);

        assertEquals(3, fixture.factory.created.size());
        FakeTransport replacement = fixture.factory.created.get(2);
        assertEquals(source.mode(), replacement.mode());
        assertFalse(source.startRequest.epoch.equals(replacement.startRequest.epoch));
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
    }

    @Test public void exhaustedRouteStatusEscalatesToFreshTopLevelEpochAndFullDrain() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport exhausted = fixture.factory.created.get(1);
        BleRouteEpoch failedEpoch = exhausted.startRequest.epoch;

        exhausted.deliverFailedStatus("route-local fresh-owner budget exhausted");
        fixture.scheduler.drain();

        assertEquals(1, exhausted.stopCount);
        assertTrue(exhausted.terminalDelivered);
        assertEquals(2, fixture.factory.created.size());
        exhausted.deliverFailedStatus("stale failed generation replay");
        fixture.scheduler.drain();
        assertEquals(2, fixture.factory.created.size());

        fixture.scheduler.advanceBy(10L);
        assertEquals(3, fixture.factory.created.size());
        FakeTransport replacement = fixture.factory.created.get(2);
        assertFalse(failedEpoch.equals(replacement.startRequest.epoch));
        assertEquals(exhausted.mode(), replacement.mode());
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
    }

    @Test public void explicitRetryFromFailedTargetUsesFreshRestorationEpoch() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport source = fixture.factory.created.get(1);
        source.remoteControl = false;
        source.ownerCount = 0;
        fixture.factory.failNextStart = true;

        fixture.runtime.requestMode(IphoneBleMode.ANDROID_PERIPHERAL);
        fixture.scheduler.drain();
        fixture.scheduler.advanceBy(10L);
        FakeTransport failedTarget = fixture.factory.created.get(2);
        assertEquals(FAILED, fixture.listener.lastDual.switchPhase);
        BleRouteEpoch failedEpoch = failedTarget.startRequest.epoch;
        assertTrue(fixture.listener.lastDual.detail.contains("route failed: start failed"));

        fixture.runtime.requestSameModeRecovery();
        fixture.scheduler.drain();
        assertEquals(4, fixture.factory.created.size());
        assertTrue(fixture.factory.created.get(3).preparedRestoration);
        assertEquals(1, failedTarget.closeCount);
        failedTarget.deliverFailedStatus("stale FAILED target callback");
        fixture.scheduler.drain();
        assertEquals(4, fixture.factory.created.size());

        fixture.scheduler.advanceBy(10L);
        assertEquals(5, fixture.factory.created.size());
        FakeTransport replacement = fixture.factory.created.get(4);
        assertFalse(failedEpoch.equals(replacement.startRequest.epoch));
        assertEquals(IphoneBleMode.ANDROID_PERIPHERAL, replacement.mode());
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
    }

    @Test public void failedTargetPreservesTypedRootCauseInDualStatus() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport source = fixture.factory.created.get(1);
        source.remoteControl = false;
        source.ownerCount = 0;
        fixture.factory.errorNextStart = true;

        fixture.runtime.requestMode(IphoneBleMode.ANDROID_PERIPHERAL);
        fixture.scheduler.drain();
        fixture.scheduler.advanceBy(10L);

        assertEquals(FAILED, fixture.listener.lastDual.switchPhase);
        assertTrue(fixture.listener.lastDual.detail.contains("TARGET_START_FAILED"));
        assertTrue(fixture.listener.lastDual.detail.contains("PEER_PROOF_REJECTED"));
        assertTrue(fixture.listener.lastDual.detail.contains(
                "selected bond absent or ambiguous"));
        assertTrue(fixture.listener.events.indexOf("error:PEER_PROOF_REJECTED")
                < fixture.listener.events.lastIndexOf("dual:FAILED"));
    }

    @Test public void synchronousFactoryFailureDoesNotReusePriorDiagnostic() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport source = fixture.factory.created.get(1);
        source.remoteControl = false;
        source.ownerCount = 0;
        fixture.factory.throwNextCreate = true;

        fixture.runtime.requestMode(IphoneBleMode.ANDROID_PERIPHERAL);
        fixture.scheduler.drain();
        fixture.scheduler.advanceBy(10L);

        assertEquals(FAILED, fixture.listener.lastDual.switchPhase);
        assertTrue(fixture.listener.lastDual.detail.contains("target factory failed"));
        assertTrue(fixture.listener.lastDual.detail.contains("factory probe"));
        assertFalse(fixture.listener.lastDual.detail.contains("selected bond absent"));
    }

    @Test public void synchronousTransportStartFailurePreservesRootCause() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport source = fixture.factory.created.get(1);
        source.remoteControl = false;
        source.ownerCount = 0;
        fixture.factory.throwNextStart = true;

        fixture.runtime.requestMode(IphoneBleMode.ANDROID_PERIPHERAL);
        fixture.scheduler.drain();
        fixture.scheduler.advanceBy(10L);

        assertEquals(FAILED, fixture.listener.lastDual.switchPhase);
        assertTrue(fixture.listener.lastDual.detail.contains("target start failed"));
        assertTrue(fixture.listener.lastDual.detail.contains("start probe"));
    }

    @Test public void explicitRetryDrainsStillAttachedFailedSourceInsteadOfReplacingIt() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport source = fixture.factory.created.get(1);
        source.freezeResultOverride = IphoneSwitchTransportV2.FreezeResult.FAILED;

        fixture.runtime.requestMode(IphoneBleMode.ANDROID_PERIPHERAL);
        fixture.scheduler.drain();
        assertEquals(FAILED, fixture.listener.lastDual.switchPhase);
        assertEquals(1, source.freezeCount);
        assertEquals(0, source.closeCount);

        source.freezeResultOverride =
                IphoneSwitchTransportV2.FreezeResult.FROZEN_NO_REMOTE_OWNER;
        source.ownerCount = 0;
        fixture.runtime.requestSameModeRecovery();
        fixture.scheduler.drain();

        assertEquals(2, source.freezeCount);
        assertEquals(2, fixture.factory.created.size());
        assertEquals(1, source.stopCount);
        fixture.scheduler.advanceBy(10L);
        assertEquals(3, fixture.factory.created.size());
        assertEquals(IphoneBleMode.ANDROID_PERIPHERAL,
                fixture.factory.created.get(2).mode());
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
    }

    @Test public void explicitRetryKeepsAmbiguousFailedOwnerFailClosedAndAttached() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport ambiguous = fixture.factory.created.get(1);
        ambiguous.forcedOwnerCount = 2;

        fixture.runtime.requestSameModeRecovery();
        fixture.scheduler.drain();
        assertEquals(FAILED, fixture.listener.lastDual.switchPhase);
        assertEquals(0, ambiguous.closeCount);
        assertEquals(2, fixture.factory.created.size());

        fixture.runtime.requestSameModeRecovery();
        fixture.scheduler.drain();
        assertEquals(FAILED, fixture.listener.lastDual.switchPhase);
        assertEquals(0, ambiguous.closeCount);
        assertEquals(2, fixture.factory.created.size());
    }

    @Test public void presentCorruptSnapshotFailsClosedAndStartsNothing() {
        Fixture fixture = new Fixture(true, "not-a-BRS2-snapshot");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);

        assertTrue(fixture.factory.created.isEmpty());
        assertNotNull(fixture.listener.lastError);
        assertEquals(FAILED, fixture.listener.lastDual.switchPhase);
        assertNull(fixture.listener.lastDual.activeMode);
    }

    @Test public void radioOffDrainsAndRadioOnStartsFreshSameRoleOwner() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport first = fixture.factory.created.get(1);

        fixture.runtime.radioChanged(false);
        fixture.scheduler.drain();
        assertTrue(first.terminalDelivered);
        fixture.scheduler.advanceBy(10L);
        assertEquals(2, fixture.factory.created.size());

        fixture.runtime.radioChanged(true);
        fixture.scheduler.drain();
        assertEquals(3, fixture.factory.created.size());
        FakeTransport replacement = fixture.factory.created.get(2);
        assertEquals(first.mode(), replacement.mode());
        assertFalse(first.startRequest.epoch.equals(replacement.startRequest.epoch));
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
    }

    @Test public void ordinaryControllerCloseRetainsDurableRestorationIntent() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        String before = fixture.store.snapshot;
        FakeTransport active = fixture.factory.created.get(1);

        fixture.runtime.close();
        fixture.scheduler.drain();

        assertEquals(before, fixture.store.snapshot);
        assertEquals(1, active.closeCount);
    }

    @Test public void radioLossDuringAuthenticationAllowsControllerRecoveryAfterFreshDrain() {
        Fixture fixture = new Fixture(false, "");
        fixture.startProduction();
        fixture.factory.nextStartLifecycle = IphoneTransportLifecycle.AUTHENTICATING;
        fixture.scheduler.advanceBy(10L);
        FakeTransport interrupted = fixture.factory.created.get(1);
        assertEquals(Phase.STARTING, fixture.listener.lastDual.switchPhase);

        fixture.runtime.radioChanged(false);
        fixture.scheduler.drain();
        assertTrue(interrupted.terminalDelivered);
        assertEquals(FAILED, fixture.listener.lastDual.switchPhase);
        assertTrue(fixture.listener.lastDual.detail.contains("terminated before READY"));
        assertEquals(2, fixture.factory.created.size());

        // Production recovery is commanded by the controller's bounded policy. Even a command
        // while radio is off must cross restoration/owner=0/drain and wait before starting GATT.
        fixture.runtime.requestSameModeRecovery();
        fixture.scheduler.drain();
        FakeTransport drain = fixture.factory.created.get(2);
        assertTrue(drain.preparedRestoration);
        assertEquals(0, drain.startCount);
        fixture.scheduler.advanceBy(10L);
        assertEquals(3, fixture.factory.created.size());

        fixture.runtime.radioChanged(true);
        fixture.scheduler.drain();
        FakeTransport replacement = fixture.factory.created.get(3);
        assertEquals(1, replacement.startCount);
        assertFalse(interrupted.startRequest.epoch.equals(replacement.startRequest.epoch));
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
        assertEquals(1, interrupted.closeCount);

        // A late status or terminal callback from the retired epoch cannot affect its successor.
        interrupted.deliverOrdinaryTerminal();
        interrupted.deliverFailedStatus("late prior epoch");
        fixture.runtime.radioChanged(true);
        fixture.scheduler.drain();
        assertEquals(4, fixture.factory.created.size());
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
    }

    @Test public void radioOnBeforeDelayedStartupTerminalStillAllowsManualRecovery() {
        Fixture fixture = new Fixture(false, "");
        fixture.startProduction();
        fixture.factory.nextStartLifecycle = IphoneTransportLifecycle.SUBSCRIBING;
        fixture.scheduler.advanceBy(10L);
        FakeTransport interrupted = fixture.factory.created.get(1);
        interrupted.deferRadioTerminal = true;

        fixture.runtime.radioChanged(false);
        fixture.runtime.radioChanged(true);
        fixture.scheduler.drain();
        assertEquals(Phase.STARTING, fixture.listener.lastDual.switchPhase);
        assertEquals(2, fixture.factory.created.size());
        interrupted.deliverOrdinaryTerminal();
        fixture.scheduler.drain();
        assertEquals(FAILED, fixture.listener.lastDual.switchPhase);

        fixture.runtime.requestSameModeRecovery();
        fixture.runtime.requestSameModeRecovery();
        fixture.scheduler.drain();
        assertTrue(fixture.factory.created.get(2).preparedRestoration);
        assertEquals(3, fixture.factory.created.size());
        fixture.scheduler.advanceBy(10L);
        assertEquals(4, fixture.factory.created.size());
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
    }

    @Test public void manualProbeOnlyTargetsCurrentWaitingHelper() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.factory.nextStartLifecycle = IphoneTransportLifecycle.CONNECTING;
        fixture.scheduler.advanceBy(10L);
        FakeTransport target = fixture.factory.created.get(1);
        IphoneTransportStatusV2 missing = new IphoneTransportStatusV2(target.mode(),
                target.startRequest.epoch, IphoneTransportLifecycle.WAIT_HELPER_PUBLICATION,
                target.startRequest.selectedSystemBondAddress, "", "waiting", 1,
                IphoneTransportRecoveryStateV2.PROGRESSING, false, true, true);
        target.listener.onStatus(missing);
        fixture.scheduler.drain();
        assertEquals(Phase.STARTING, fixture.listener.lastDual.switchPhase);
        assertTrue(fixture.listener.lastDual.routeStatus.helperMissingAfterRetry);
        fixture.runtime.checkHelperPublication(missing);
        fixture.scheduler.drain();
        assertEquals(1, target.publicationProbes);
        assertEquals(2, fixture.factory.created.size());
        target.listener.onStatus(new IphoneTransportStatusV2(target.mode(),
                target.startRequest.epoch, IphoneTransportLifecycle.AUTHENTICATING,
                target.startRequest.selectedSystemBondAddress, "", "verifying", 1));
        fixture.runtime.checkHelperPublication(missing);
        fixture.scheduler.drain();
        assertEquals(1, target.publicationProbes);
        assertEquals(0, target.closeCount);
    }

    @Test public void autonomousRuntimeRecoversStartupTerminalOnRadioReturn() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.factory.nextStartLifecycle = IphoneTransportLifecycle.CONNECTING;
        fixture.scheduler.advanceBy(10L);

        fixture.runtime.radioChanged(false);
        fixture.scheduler.drain();
        assertEquals(FAILED, fixture.listener.lastDual.switchPhase);
        assertEquals(2, fixture.factory.created.size());
        fixture.runtime.radioChanged(true);
        fixture.scheduler.drain();
        assertTrue(fixture.factory.created.get(2).preparedRestoration);
        fixture.scheduler.advanceBy(10L);
        assertEquals(4, fixture.factory.created.size());
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
    }

    @Test public void permanentCloseIsAnExplicitDurableTombstone() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);

        fixture.runtime.closePermanently();
        fixture.scheduler.drain();

        assertTrue(fixture.store.snapshot.contains("CLOSED"));
        assertEquals(1, fixture.factory.created.get(1).closeCount);
    }

    @Test public void postInitializePersistenceFailureIsContainedAndClosesExactOwner() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport active = fixture.factory.created.get(1);
        fixture.store.failSwitchCommit = true;

        fixture.runtime.requestMode(IphoneBleMode.ANDROID_PERIPHERAL);
        fixture.scheduler.drain();

        assertNotNull(fixture.listener.lastError);
        assertFalse(fixture.listener.lastError.retryable);
        assertEquals(IphoneTransportErrorV2.Kind.TEARDOWN,
                fixture.listener.lastError.kind);
        assertEquals(FAILED, fixture.listener.lastDual.switchPhase);
        assertEquals(1, active.closeCount);
    }

    @Test public void helperIdentityOfferCompletesOnlyAfterDurableCommitAndReread() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        FakeTransport active = fixture.factory.created.get(1);

        active.offerHelper("8f04fe8d-11c2-4b3a-9ab7-f4512aa2a21d");
        fixture.scheduler.drain();

        assertTrue(active.identityAccepted);
        assertEquals("8f04fe8d-11c2-4b3a-9ab7-f4512aa2a21d", fixture.store.helperId);
        assertEquals(fixture.store.helperId, fixture.listener.learnedHelperId);
    }

    @Test public void conflictingInFlightRoleRequestDoesNotOverwriteCommittedTarget() {
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.advanceBy(10L);
        fixture.factory.created.get(1).remoteControl = true;

        fixture.runtime.requestMode(IphoneBleMode.ANDROID_PERIPHERAL);
        fixture.scheduler.drain();
        fixture.runtime.requestMode(IphoneBleMode.ANDROID_CENTRAL);
        fixture.scheduler.drain();

        assertEquals(IphoneBleMode.ANDROID_PERIPHERAL,
                fixture.listener.lastDual.desiredMode);
        assertEquals(2, fixture.factory.created.size());
    }

    @Test public void modeRequestQueuedBeforeStartBecomesInitialRestorationRole() {
        Fixture fixture = new Fixture(false, "");

        fixture.runtime.requestMode(IphoneBleMode.ANDROID_PERIPHERAL);
        fixture.runtime.start(new IphoneDualTransportRuntimeV2.Config(
                "11:22:33:44:55:66",
                IphoneBleMode.ANDROID_CENTRAL,
                true,
                true), fixture.listener);
        fixture.scheduler.drain();

        assertEquals(1, fixture.factory.created.size());
        assertEquals(IphoneBleMode.ANDROID_PERIPHERAL,
                fixture.factory.created.get(0).mode());
        fixture.scheduler.advanceBy(10L);
        assertEquals(IphoneBleMode.ANDROID_PERIPHERAL,
                fixture.factory.created.get(1).mode());
        assertEquals(IphoneBleMode.ANDROID_PERIPHERAL,
                fixture.listener.lastDual.desiredMode);
    }

    @Test public void radioOffQueuedBeforeStartCannotStartAPlatformOwner() {
        Fixture fixture = new Fixture(false, "");

        fixture.runtime.radioChanged(false);
        fixture.runtime.start(new IphoneDualTransportRuntimeV2.Config(
                "11:22:33:44:55:66",
                IphoneBleMode.ANDROID_CENTRAL,
                true,
                true), fixture.listener);
        fixture.scheduler.drain();

        assertEquals(1, fixture.factory.created.size());
        assertTrue(fixture.factory.created.get(0).preparedRestoration);
        fixture.scheduler.advanceBy(10L);
        // The restoration owner was drained, but radio=false prevents a target adapter from
        // being constructed.  A later radio-on event is the sole start trigger.
        assertEquals(1, fixture.factory.created.size());

        fixture.runtime.radioChanged(true);
        fixture.scheduler.drain();
        assertEquals(2, fixture.factory.created.size());
        assertEquals(1, fixture.factory.created.get(1).startCount);
    }

    @Test public void unreadableSavedRecordStillRequiresPinnedRouteAfterReplacement() {
        Fixture fixture = new Fixture(false, "");
        fixture.store.requireEnrollmentCheck = true;
        fixture.startProduction();
        fixture.scheduler.advanceBy(10L);
        FakeTransport target = fixture.factory.created.get(1);
        assertEquals(IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY,
                target.startRequest.acquisitionMode);
        assertEquals("", target.startRequest.helperInstallationId);
        assertEquals(0, fixture.store.helperReads);
    }

    @Test public void productionRejectsRouteBQueuedBeforeStart() {
        Fixture fixture = new Fixture(false, "");

        fixture.runtime.requestMode(IphoneBleMode.ANDROID_PERIPHERAL);
        fixture.runtime.start(new IphoneDualTransportRuntimeV2.Config(
                "11:22:33:44:55:66",
                IphoneBleMode.ANDROID_CENTRAL,
                true,
                true,
                true,
                false), fixture.listener);
        fixture.scheduler.drain();

        assertEquals(IphoneBleMode.ANDROID_CENTRAL,
                fixture.factory.created.get(0).mode());
        fixture.scheduler.advanceBy(10L);
        assertEquals(IphoneBleMode.ANDROID_CENTRAL,
                fixture.factory.created.get(1).mode());
        assertEquals(IphoneBleMode.ANDROID_CENTRAL,
                fixture.listener.lastDual.activeMode);
    }

    @Test public void externallyManagedTerminalWaitsForBoundedControllerCommand() {
        Fixture fixture = new Fixture(false, "");
        fixture.startProduction();
        fixture.scheduler.advanceBy(10L);
        FakeTransport terminal = fixture.factory.created.get(1);

        terminal.deliverFailedStatus("route terminal");
        fixture.scheduler.drain();
        assertEquals(0, terminal.stopCount);
        assertEquals(2, fixture.factory.created.size());

        fixture.runtime.requestSameModeRecovery();
        fixture.scheduler.drain();
        assertEquals(1, terminal.stopCount);
        fixture.scheduler.advanceBy(10L);
        assertEquals(3, fixture.factory.created.size());
        assertEquals(IphoneBleMode.ANDROID_CENTRAL,
                fixture.factory.created.get(2).mode());
    }

    @Test public void productionRuntimeRejectsLocalAndRemoteRouteB() {
        Fixture fixture = new Fixture(false, "");
        fixture.startProduction();
        fixture.scheduler.advanceBy(10L);
        FakeTransport active = fixture.factory.created.get(1);

        fixture.runtime.requestMode(IphoneBleMode.ANDROID_PERIPHERAL);
        fixture.scheduler.drain();
        assertEquals(IphoneBleMode.ANDROID_CENTRAL,
                fixture.listener.lastDual.activeMode);
        assertEquals(2, fixture.factory.created.size());

        byte[] token = new byte[IphoneBleControlProtocolV2.PAYLOAD_BYTES];
        token[0] = 1;
        active.deliverControl(new IphoneRoleControlV2(
                IphoneRoleControlV2.Type.CLOSE_REQUEST,
                IphoneBleMode.ANDROID_PERIPHERAL,
                token));
        fixture.scheduler.drain();
        assertNotNull(fixture.listener.lastError);
        assertEquals(IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED,
                fixture.listener.lastError.kind);
        assertEquals(2, fixture.factory.created.size());
    }

    @Test public void productionMigratesPersistedActiveRouteBWithoutStartingIt() {
        BleRoleSwitchSnapshotCodec codec = new BleRoleSwitchSnapshotCodec();
        String snapshot = codec.encode(BleRoleSwitchSnapshotCodec.Snapshot.active(
                PROCESS + 1L,
                Sequence.zero(),
                Role.HELPER_CENTRAL_ANDROID_PERIPHERAL,
                Sequence.of(1L)));

        assertProductionMigrationStartsOnlyRouteA(snapshot);
    }

    @Test public void productionMigratesPersistedDrainToRouteBWithoutStartingIt() {
        BleRoleSwitchSnapshotCodec codec = new BleRoleSwitchSnapshotCodec();
        byte[] token = new byte[16];
        token[0] = 7;
        String snapshot = codec.encode(BleRoleSwitchSnapshotCodec.Snapshot.drain(
                PROCESS + 1L,
                BleRoleSwitchOrigin.LOCAL,
                Phase.FREEZING,
                Sequence.of(2L),
                Role.HELPER_CENTRAL_ANDROID_PERIPHERAL,
                Role.HELPER_PERIPHERAL_ANDROID_CENTRAL,
                Sequence.of(1L),
                Role.HELPER_CENTRAL_ANDROID_PERIPHERAL,
                Sequence.of(2L),
                new WireSwitchToken(token),
                Failure.NONE));

        assertProductionMigrationStartsOnlyRouteA(snapshot);
    }

    private static void assertProductionMigrationStartsOnlyRouteA(String snapshot) {
        Fixture fixture = new Fixture(true, snapshot);
        fixture.startProduction();
        fixture.scheduler.advanceBy(10L);
        fixture.scheduler.advanceBy(10L);
        fixture.scheduler.advanceBy(10L);

        FakeTransport active = fixture.factory.created.get(
                fixture.factory.created.size() - 1);
        assertEquals(IphoneBleMode.ANDROID_CENTRAL, active.mode());
        assertEquals(1, active.startCount);
        for (FakeTransport candidate : fixture.factory.created) {
            if (candidate.mode() == IphoneBleMode.ANDROID_PERIPHERAL) {
                assertEquals(0, candidate.startCount);
                assertTrue(candidate.preparedRestoration);
            }
        }
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
        assertEquals(IphoneBleMode.ANDROID_CENTRAL,
                fixture.listener.lastDual.activeMode);
        BleRoleSwitchSnapshotCodec codec = new BleRoleSwitchSnapshotCodec();
        boolean logicalBCheckpoint = false;
        boolean drainToProductionA = false;
        for (String written : fixture.store.writes) {
            BleRoleSwitchSnapshotCodec.Snapshot decoded = codec.decode(written);
            logicalBCheckpoint |= decoded.kind() ==
                    BleRoleSwitchSnapshotCodec.Kind.ACTIVE
                    && decoded.activeRole() == Role.HELPER_CENTRAL_ANDROID_PERIPHERAL;
            drainToProductionA |= decoded.kind() ==
                    BleRoleSwitchSnapshotCodec.Kind.DRAIN
                    && decoded.desiredRole() == Role.HELPER_PERIPHERAL_ANDROID_CENTRAL;
        }
        assertTrue(logicalBCheckpoint);
        assertTrue(drainToProductionA);
    }

    private static final class Fixture {
        final FakeScheduler scheduler = new FakeScheduler();
        final FakeStore store;
        final FakeFactory factory = new FakeFactory(scheduler);
        final FakeListener listener = new FakeListener();
        final IphoneDualTransportRuntimeV2 runtime;

        Fixture(boolean present, String snapshot) {
            store = new FakeStore(present, snapshot);
            runtime = new IphoneDualTransportRuntimeV2(
                    PROCESS, scheduler, store, factory, new SecureRandom(new byte[]{1, 2, 3}),
                    100L, 10L);
        }

        void start(IphoneBleMode mode) {
            runtime.start(new IphoneDualTransportRuntimeV2.Config(
                    "11:22:33:44:55:66", mode, true, true), listener);
            scheduler.drain();
        }

        void startProduction() {
            runtime.start(new IphoneDualTransportRuntimeV2.Config(
                    "11:22:33:44:55:66",
                    IphoneBleMode.ANDROID_CENTRAL,
                    true,
                    true,
                    true,
                    false), listener);
            scheduler.drain();
        }
    }

    @Test public void restorationReportsOwnerEvidenceAndBothTimerStages(){
        Fixture fixture = new Fixture(false, "");
        fixture.start(IphoneBleMode.ANDROID_CENTRAL);
        assertTrue(fixture.listener.platformDiagnostics.stream().anyMatch(s -> s.startsWith("switch_timer_armed kind=stop")));
        assertTrue(fixture.listener.platformDiagnostics.stream().anyMatch(s -> s.startsWith("local_owners_checked count=0")));
        assertTrue(fixture.listener.platformDiagnostics.stream().anyMatch(s -> s.startsWith("local_owners_applied outcome=APPLIED")));
        assertTrue(fixture.listener.platformDiagnostics.stream().anyMatch(s -> s.startsWith("switch_timer_armed kind=drain")));
        fixture.scheduler.advanceBy(10L);
        assertTrue(fixture.listener.platformDiagnostics.stream().anyMatch(s -> s.startsWith("switch_timer_fired kind=drain")));
        assertEquals(ACTIVE, fixture.listener.lastDual.switchPhase);
    }

    private static final class FakeScheduler
            implements IphoneDualTransportRuntimeV2.SerializedScheduler {
        private static final class Timer implements IphoneDualTransportRuntimeV2.Cancellable {
            final long deadline;
            final Runnable action;
            boolean canceled;

            Timer(long deadline, Runnable action) {
                this.deadline = deadline;
                this.action = action;
            }

            @Override public void cancel() { canceled = true; }
        }

        final ArrayDeque<Runnable> queue = new ArrayDeque<>();
        final List<Timer> timers = new ArrayList<>();
        long now = 1_000L;
        boolean current;

        @Override public long nowMillis() { return now; }
        @Override public boolean isCurrent() { return current; }
        @Override public void execute(Runnable action) { queue.add(action); }
        @Override public IphoneDualTransportRuntimeV2.Cancellable scheduleAt(
                long deadline, Runnable action) {
            Timer timer = new Timer(deadline, action);
            timers.add(timer);
            return timer;
        }

        void drain() {
            boolean prior = current;
            current = true;
            try {
                while (!queue.isEmpty()) queue.removeFirst().run();
            } finally {
                current = prior;
            }
        }

        void advanceBy(long delta) {
            now += delta;
            timers.sort(Comparator.comparingLong(value -> value.deadline));
            for (Timer timer : new ArrayList<>(timers)) {
                if (!timer.canceled && timer.deadline <= now) {
                    timer.canceled = true;
                    queue.add(timer.action);
                }
            }
            drain();
        }
    }

    private static final class FakeStore implements IphoneDualTransportStateStoreV2 {
        boolean present;
        String snapshot;
        String androidId = "";
        String helperId = "";
        final List<String> writes = new ArrayList<>();
        boolean failSwitchCommit;
        boolean requireEnrollmentCheck;
        int helperReads;

        @Override public boolean requiresRouteAEnrollmentCheck(String selected, String localId) {
            return requireEnrollmentCheck;
        }

        FakeStore(boolean present, String snapshot) {
            this.present = present;
            this.snapshot = snapshot;
        }

        @Override public boolean hasSwitchSnapshot() { return present; }
        @Override public String switchSnapshot() { return snapshot; }
        @Override public void persistSwitchSnapshot(String encodedSnapshot) {
            if (failSwitchCommit) throw new IllegalStateException("durable write failed");
            present = true;
            snapshot = encodedSnapshot;
            writes.add(encodedSnapshot);
        }
        @Override public String androidInstallationId() { return androidId; }
        @Override public boolean commitAndroidInstallationId(String value) {
            androidId = value;
            return true;
        }
        @Override public String helperInstallationId() { helperReads++; return helperId; }
        @Override public boolean commitHelperInstallationId(String value) {
            helperId = value;
            return true;
        }
    }

    private static final class FakeFactory
            implements IphoneDualTransportRuntimeV2.TransportFactory {
        final FakeScheduler scheduler;
        final List<FakeTransport> created = new ArrayList<>();
        boolean dropNextRestorationTerminal;
        boolean failNextStart;
        boolean errorNextStart;
        boolean throwNextCreate;
        boolean throwNextStart;
        IphoneTransportLifecycle nextStartLifecycle = IphoneTransportLifecycle.READY;

        FakeFactory(FakeScheduler scheduler) { this.scheduler = scheduler; }

        @Override public IphoneSwitchTransportV2 create(
                IphoneBleMode mode, java.util.UUID androidInstallationId) {
            assertNotNull(androidInstallationId);
            if (throwNextCreate) {
                throwNextCreate = false;
                throw new IllegalStateException("factory probe");
            }
            FakeTransport transport = new FakeTransport(mode, scheduler);
            transport.dropRestorationTerminal = dropNextRestorationTerminal;
            dropNextRestorationTerminal = false;
            transport.failOnStart = failNextStart;
            transport.errorOnStart = errorNextStart;
            transport.throwOnStart = throwNextStart;
            transport.startLifecycle = nextStartLifecycle;
            nextStartLifecycle = IphoneTransportLifecycle.READY;
            failNextStart = false;
            errorNextStart = false;
            throwNextStart = false;
            created.add(transport);
            return transport;
        }
    }

    private static final class FakeTransport implements IphoneSwitchTransportV2 {
        final IphoneBleMode mode;
        final FakeScheduler scheduler;
        IphoneTransportSessionListenerV2 listener;
        IphoneTransportStartRequest startRequest;
        boolean dropRestorationTerminal;
        Owner restorationOwner;
        RestorationDrainCompletion restorationCompletion;
        boolean preparedRestoration;
        boolean remoteControl = true;
        int ownerCount;
        int startCount;
        int stopCount;
        int closeCount;
        boolean terminalDelivered;
        boolean identityAccepted;
        boolean failOnStart;
        boolean errorOnStart;
        boolean throwOnStart;
        boolean deferRadioTerminal;
        IphoneTransportLifecycle startLifecycle = IphoneTransportLifecycle.READY;
        Integer forcedOwnerCount;
        FreezeResult freezeResultOverride;
        int freezeCount;
        int selectedPhonePresentCount;
        int publicationProbes;
        @Override public void checkHelperPublication(IphoneTransportStatusV2 observed) {
            publicationProbes++;
        }
        ControlTransmit lastTransmit;

        FakeTransport(IphoneBleMode mode, FakeScheduler scheduler) {
            this.mode = mode;
            this.scheduler = scheduler;
        }

        @Override public IphoneBleMode mode() { return mode; }
        @Override public void selectedPhonePresent() { selectedPhonePresentCount++; }
        @Override public void radioOff(BleRouteEpoch epoch) {
            if (startRequest != null && startRequest.epoch.equals(epoch)) {
                scheduler.execute(() -> listener.onStatus(new IphoneTransportStatusV2(
                        mode, epoch, IphoneTransportLifecycle.WAIT_RADIO,
                        startRequest.selectedSystemBondAddress, startRequest.helperInstallationId,
                        "fresh epoch required after radio on", 0)));
                if (!deferRadioTerminal) deliverOrdinaryTerminal();
            }
        }
        @Override public void start(IphoneTransportStartRequest request,
                                    IphoneTransportSessionListenerV2 listener) {
            this.startRequest = request;
            this.listener = listener;
            startCount++;
            ownerCount = 1;
            if (throwOnStart) throw new IllegalStateException("start probe");
            scheduler.execute(() -> {
                if (errorOnStart) {
                    listener.onError(new IphoneTransportErrorV2(
                            mode,
                            request.epoch,
                            IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED,
                            "selected bond absent or ambiguous",
                            false));
                    return;
                }
                listener.onStatus(new IphoneTransportStatusV2(
                        mode, request.epoch,
                        failOnStart ? IphoneTransportLifecycle.FAILED
                                : startLifecycle,
                        request.selectedSystemBondAddress, request.helperInstallationId,
                        failOnStart ? "start failed" : "ready", 0));
            });
        }
        @Override public void stop(BleRouteEpoch epoch, IphoneTransportStopReason reason) {
            ownerCount = 0;
            deliverOrdinaryTerminal();
        }
        @Override public IphoneTransportStatusV2 status() { return null; }
        @Override public void close() { closeCount++; ownerCount = 0; }
        @Override public void prepareRestorationDrain(
                Owner source, RestorationDrainCompletion completion) {
            preparedRestoration = true;
            restorationOwner = source;
            restorationCompletion = completion;
            ownerCount = 0;
            scheduler.execute(() -> completion.onPrepared(source, true));
        }
        @Override public void freezeIngress(Owner source, FreezeCompletion completion) {
            freezeCount++;
            if (preparedRestoration && !source.equals(restorationOwner)) {
                scheduler.execute(() -> completion.onFrozen(source, FreezeResult.FAILED));
                return;
            }
            FreezeResult result = freezeResultOverride != null
                    ? freezeResultOverride : remoteControl && ownerCount > 0
                    ? FreezeResult.FROZEN_WITH_REMOTE_CONTROL
                    : FreezeResult.FROZEN_NO_REMOTE_OWNER;
            scheduler.execute(() -> completion.onFrozen(source, result));
        }
        @Override public void transmitControl(
                ControlTransmit transmit, ControlCompletion completion) {
            lastTransmit = transmit;
            scheduler.execute(() -> completion.onComplete(transmit, ACCEPTED));
        }
        @Override public void scheduleControlRetry(ControlTransmit transmit, RetryDue callback) {
            scheduler.execute(() -> callback.onDue(transmit));
        }
        @Override public void cancelControlRetry(ControlTransmit transmit) { }
        @Override public void beginConfirmedModeSwitchStop(Owner source) {
            stopCount++;
            if (preparedRestoration && dropRestorationTerminal) return;
            ownerCount = 0;
            scheduler.execute(() -> {
                terminalDelivered = true;
                if (preparedRestoration) restorationCompletion.onLocalTerminal(source);
                else listener.onLocalTerminal(mode, startRequest.epoch);
            });
        }
        @Override public int appOwnedOwnerCount(Owner source) {
            return forcedOwnerCount == null ? ownerCount : forcedOwnerCount;
        }

        void deliverControl(IphoneRoleControlV2 control) {
            scheduler.execute(() -> listener.onRoleControl(control));
        }

        void offerHelper(String helperId) {
            scheduler.execute(() -> listener.offerHelperInstallationId(
                    helperId, accepted -> identityAccepted = accepted));
        }

        void deliverOrdinaryTerminal() {
            ownerCount = 0;
            scheduler.execute(() -> {
                terminalDelivered = true;
                listener.onLocalTerminal(mode, startRequest.epoch);
            });
        }

        void deliverFailedStatus(String detail) {
            IphoneTransportSessionListenerV2 exact = listener;
            IphoneTransportStartRequest request = startRequest;
            scheduler.execute(() -> exact.onStatus(new IphoneTransportStatusV2(
                    mode, request.epoch, IphoneTransportLifecycle.FAILED,
                    request.selectedSystemBondAddress, request.helperInstallationId,
                    detail, 0)));
        }

        void deliverPlatformDiagnostic(String detail) {
            IphoneTransportSessionListenerV2 exact = listener;
            IphoneTransportStartRequest request = startRequest;
            scheduler.execute(() -> exact.onPlatformDiagnostic(
                    mode, request.epoch, detail));
        }

    }

    private static final class FakeListener implements IphoneDualTransportListenerV2 {
        IphoneDualTransportStatusV2 lastDual;
        IphoneTransportErrorV2 lastError;
        IphoneBleMode lastPlatformDiagnosticMode;
        BleRouteEpoch lastPlatformDiagnosticEpoch;
        String lastPlatformDiagnostic = "";
        final List<String> platformDiagnostics = new ArrayList<>();
        String learnedHelperId = "";
        final List<String> events = new ArrayList<>();
        @Override public void onDualTransportStatus(IphoneDualTransportStatusV2 status) {
            lastDual = status;
            events.add("dual:" + status.switchPhase);
        }
        @Override public void onStatus(IphoneTransportStatusV2 status) { }
        @Override public void onPlatformDiagnostic(
                IphoneBleMode mode, BleRouteEpoch epoch, String detail) {
            lastPlatformDiagnosticMode = mode;
            lastPlatformDiagnosticEpoch = epoch;
            lastPlatformDiagnostic = detail;
            platformDiagnostics.add(detail);
        }
        @Override public void onTelemetry(IphoneTelemetryV2 telemetry) { }
        @Override public void onNotificationEvent(IphoneNotificationEventV2 event) { }
        @Override public void onNotification(IphoneNotificationV2 notification) { }
        @Override public void onAppName(IphoneAppNameV2 appName) { }
        @Override public void onHelperInstallationIdLearned(String helperInstallationId) {
            learnedHelperId = helperInstallationId;
        }
        @Override public void onRoleControl(IphoneRoleControlV2 control) { }
        @Override public void onRoleControlWriteResult(
                IphoneRoleControlV2 control, boolean success) { }
        @Override public void onLocalTerminal(IphoneBleMode mode, BleRouteEpoch epoch) { }
        @Override public void onError(IphoneTransportErrorV2 error) {
            lastError = error;
            events.add("error:" + error.kind);
        }
    }
}
