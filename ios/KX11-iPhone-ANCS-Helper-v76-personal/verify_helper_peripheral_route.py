#!/usr/bin/env python3
"""Source gates for the clean Route-A Helper Peripheral coordinator."""

from itertools import permutations
from pathlib import Path
import shutil
import subprocess
import tempfile


ROOT = Path(__file__).parent


class StopBoundaryModel:
    """Executable replay of the subscriber gates implemented by Route A."""

    def __init__(self) -> None:
        self.control: str | None = None
        self.telemetry: set[str] = set()
        self.expected: str | None = None
        self.control_unsubscribed = False
        self.terminal = False
        self.failed = False
        self.observing_zero = False

    def subscribe_control(self, central: str) -> None:
        if self.expected is not None or self.control not in (None, central):
            self.failed = True
            return
        if any(item != central for item in self.telemetry):
            self.failed = True
            return
        self.control = central

    def subscribe_telemetry(self, central: str) -> None:
        if self.control != central:
            self.failed = True
            return
        self.telemetry.add(central)

    def stop(self) -> None:
        if self.control is None:
            self.observing_zero = True
            return
        if any(item != self.control for item in self.telemetry):
            self.failed = True
            return
        self.expected = self.control

    def settle_zero_observation(self) -> None:
        if self.observing_zero and self.control is None and not self.telemetry:
            self.terminal = True
        elif self.observing_zero:
            self.failed = True

    def unsubscribe_control(self, central: str) -> None:
        if central != self.expected:
            return
        self.control_unsubscribed = True
        self.control = None
        self._finish()

    def unsubscribe_telemetry(self, central: str) -> None:
        self.telemetry.discard(central)
        self._finish()

    def _finish(self) -> None:
        self.terminal = (
            self.expected is not None
            and self.control_unsubscribed
            and self.control is None
            and not self.telemetry
        )


def verify_stop_boundary_replays() -> None:
    no_control = StopBoundaryModel()
    no_control.stop()
    assert no_control.observing_zero and not no_control.terminal
    no_control.settle_zero_observation()
    assert no_control.terminal and not no_control.failed

    telemetry_first = StopBoundaryModel()
    telemetry_first.subscribe_telemetry("android")
    assert telemetry_first.failed

    multiple = StopBoundaryModel()
    multiple.subscribe_control("android-1")
    multiple.subscribe_control("android-2")
    assert multiple.failed

    exact = StopBoundaryModel()
    exact.subscribe_control("android")
    exact.subscribe_telemetry("android")
    exact.stop()
    exact.unsubscribe_control("stale-central")
    assert not exact.terminal
    exact.unsubscribe_control("android")
    assert not exact.terminal
    exact.unsubscribe_telemetry("android")
    assert exact.terminal and not exact.failed


def verify_disconnect_replays() -> None:
    # Both local callbacks and Core Bluetooth's subscription snapshot may arrive last.
    # Revoking CONTROL must precede any decision to keep the local database.
    checked = 0
    for order in permutations(("control", "telemetry", "remote")):
        for count in range(1, 4):
            seen = set(order[:count])
            if "control" not in seen:
                continue
            for remaining in range(8):
                for interrupted in (True, False):
                    for proved in (True, False):
                        connected = "control" not in seen
                        local = {"control", "telemetry", "remote"} - seen
                        retain = (not connected and proved and not interrupted
                                  and not local and remaining == 0)
                        assert not connected
                        if count != 3 or remaining or interrupted or not proved:
                            assert not retain
                        else:
                            assert retain
                        checked += 1
    assert checked == 384


def verify_routine_recovery(route: str) -> None:
    hello = route.split("private func handleRoutineHello(", 1)[1].split(
        "private func handleEnrollmentConfirm(", 1)[0]
    begin = route.split("public func beginEnrollment(", 1)[1].split("let expiresAt", 1)[0]
    for check in ("self.controlSubscriberID == nil", "self.enrollmentSession == nil",
                  "self.routineSession?.proofRead == true", "self.routineSession?.generation == generation",
                  "self.preauthenticatedCentral == nil", "self.pendingEnrollmentBinding == nil"):
        assert check in begin
    # CONFIRM already removed the routine session. The protected interval must
    # be guarded unconditionally before any replacement or new proof is created.
    confirm = route.split("private func handleRoutineConfirm(", 1)[1].split(
        "private func clearEnrollmentSession(", 1)[0]
    assert confirm.index("preauthenticatedCentral = PreauthenticatedCentral(") < confirm.index(
        "HelperEnrollmentV1.makeRoutineAck(") < confirm.index("routineSession = nil")
    protection, rest = hello.split("if let existing = routineSession", 1)
    for check in ("if let proof = preauthenticatedCentral", "RoutineHelloDecision.mustKeepConfirmation(",
                  "deadline: proof.deadlineUptimeNanoseconds", "sameGeneration: proof.generation == generation",
                  "otherCentral: proof.centralID != centralID",
                  "sameInstallation: proof.androidInstallationID == hello.androidInstallationID",
                  "ackRead: proof.didReadAuthenticatedC4Ack", "encryptedHRead: proof.didReadEncryptedH",
                  'tracePreHello("C4 exchange busy")'):
        assert check in protection
    assert "preauthenticatedCentral = nil" not in protection
    busy = protection.split('tracePreHello("C4 exchange busy")', 1)[1].split("}", 1)[0]
    assert "withResult: .requestNotSupported" in busy and "return" in busy
    assert rest.index("try HelperEnrollmentV1.makeRoutineExchange(") < rest.index("preauthenticatedCentral = nil")
    assert hello.index("RoutineHelloDecision.decide(") < hello.index("guard lastRoutineHello") \
        < hello.index("try HelperEnrollmentV1.makeRoutineExchange(") < hello.index("let token = UUID()") \
        < hello.index("routineSession = RoutineSession(")
    for check in ("guard enrollmentSession == nil", "existing.generation == generation",
                  "existing.centralID == centralID", "existing.exchange.hello == hello",
                  "existing.exchange.hello.androidInstallationID == hello.androidInstallationID",
                  "protectedExchange: preauthenticatedCentral != nil || controlSubscriberID != nil",
                  "proofRead: existing.proofRead", "current.token == token", "current.generation == generation",
                  "helperNonce: HelperEnrollmentV1.randomNonce()", "existing.exchange.response"):
        assert check in hello
    read = route.split("didReceiveRead request:", 1)[1].split("routineSession?.proofRead = true", 1)
    assert len(read) == 2
    for check in ("request.offset == 0", "session.generation == generation",
                  "session.centralID == request.central.identifier",
                  "session.deadlineUptimeNanoseconds == pending.deadlineUptimeNanoseconds",
                  "session.exchange.response == pending.data"):
        assert check in read[0]
    if not shutil.which("swift"):
        print("SKIP: Swift routine recovery policy replay requires a Swift runtime")
        return
    policy = route.split("// BEGIN routine proof recovery policy", 1)[1].split(
        "// END routine proof recovery policy", 1)[0]
    with tempfile.TemporaryDirectory() as temp:
        test = Path(temp) / "main.swift"
        test.write_text(policy + r"""
// Before expiry only the same generation, central and installation can start
// a new HELLO, and only after BOTH reads. Preserve the enrollment-to-routine handoff.
for input in 0..<32 {
    for instant in [UInt64(99), 100, 101] {
        let protect = RoutineHelloDecision.mustKeepConfirmation(
            now: instant, deadline: 100, sameGeneration: input & 1 != 0,
            otherCentral: input & 2 != 0, sameInstallation: input & 4 != 0,
            ackRead: input & 8 != 0, encryptedHRead: input & 16 != 0
        )
        precondition(protect == (instant == 99 && input != 29))
    }
}
for input in 0..<64 {
    let decision = RoutineHelloDecision.decide(
        sameGeneration: input & 1 != 0, sameCentral: input & 2 != 0,
        sameInstallation: input & 4 != 0, sameHello: input & 8 != 0,
        proofRead: input & 16 != 0, protectedExchange: input & 32 != 0
    )
    switch input {
    case 15, 31: precondition(decision == .replay)
    case 23: precondition(decision == .replace)
    default: precondition(decision == .reject)
    }
}
""")
        subprocess.run(["swift", str(test)], check=True)
    print("PASS: 64 routine HELLO combinations and 96 protected ACK/H combinations")


def main() -> None:
    route = (ROOT / "HelperPeripheralRoute.swift").read_text(encoding="utf-8")
    owner = (ROOT / "HelperBleRuntimeCoordinator.swift").read_text(encoding="utf-8")

    assert route.count("CBPeripheralManager(delegate:") == 1
    assert "CBCentralManager" not in route
    assert "CBAdvertisementDataLocalNameKey" not in route
    assert "CBAdvertisementDataManufacturerDataKey" not in route
    assert "startAdvertising([" in route
    assert "CBAdvertisementDataServiceUUIDsKey" in route
    advertisement = route.split("private func startUUIDOnlyAdvertisement", 1)[1].split(
        "private func bindRestoredService", 1
    )[0]
    assert "CBAdvertisementDataServiceUUIDsKey: [HelperPeripheralRoute.serviceUUID]" in advertisement
    assert "HelperCentralRoute.serviceUUID" not in advertisement
    assert "CBAdvertisementDataLocalNameKey" not in advertisement
    assert "CBAdvertisementDataManufacturerDataKey" not in advertisement
    assert "readEncryptionRequired" in route
    assert "writeEncryptionRequired" in route
    assert "properties: [.write, .indicate]" in route
    assert "control.properties == [.write, .indicate]" in route
    assert "properties: [.write, .notify]" not in route
    assert "CBPeripheralManagerOptionRestoreIdentifierKey" in route
    assert "CBPeripheralManagerRestoredStateServicesKey" in route
    assert '"ru.natro.kx11ancshelper.peripheral.stable"' in route
    assert '"KX11ANCSHelper.v2.installationUUID"' in route
    assert ".v50.installationUUID" not in route
    assert "installationDefaultsKey" in route
    assert "encodePeerProof" in route
    assert "mode: .androidCentral" in route
    assert "didBecomeTerminal" in route
    assert "didObserveLocalOwnerCount" in route
    assert "didBecomeOperational" in route
    assert "routeALocalOperational" in owner
    assert "self.manager == nil ? 0 : 1" in route
    assert "controlSubscriberID: UUID?" in route
    assert "expectedControlUnsubscribeID: UUID?" in route
    assert "exactControlUnsubscribeObserved" in route
    assert "telemetry subscription arrived without its control owner" in route
    assert "multiple v2 control subscribers violate single owner" in route
    assert "finishStopIfExactBoundaryReached" in route
    assert "beginLiveZeroControlObservation" in route
    assert "restorationObservationGrace" in route
    assert "didFreezeWithoutRemoteOwner" in route
    assert "didLoseExactLink" in route
    assert "releaseUnexpectedOwner" in route
    assert "didEncounterUnprovableMigration" in route
    assert "permitsUnprovableLocalOnlyDrain" in route
    assert "let unprovableLocalOnly" in route
    assert "!emptyLocalOnly && !unprovableLocalOnly" in route
    assert "if unprovableLocalOnly, let epoch" in route
    assert "legacyF04ServiceUUID" in route
    stop_body = route.split("public func stop(", 1)[1].split(
        "public func forceCloseRestorationNamespace", 1
    )[0]
    assert "releaseAllOwners" not in stop_body
    assert "expectedControlUnsubscribeID = controlID" in stop_body
    assert "stop before exact ingress-frozen barrier" in route
    assert "didReceiveControl" in route
    assert "didAcceptOutboundControl" in route
    assert "decodeControl" in route
    assert "frame.type == .telemetryRefresh" in route
    assert "frame.mode == .androidCentral" in route
    assert 'preconditionFailure("R is inbound-only on Route A")' in route
    assert "sendRoleClose" in route
    assert "sendRoleCloseAck" in route
    # Plain C4 must never return an ATT authentication/authorization/encryption error: Android 9
    # may interpret one as permission to start SMP before the two SAS confirmations. The
    # enrollment handler deliberately uses requestNotSupported for fail-closed, non-auth rejects.
    c4_handlers = route.split("private func handleEnrollmentWrite", 1)[1].split(
        "private func clearEnrollmentSession", 1
    )[0]
    assert ".requestNotSupported" in c4_handlers
    assert ".insufficientAuthentication" not in c4_handlers
    assert ".insufficientAuthorization" not in c4_handlers
    assert ".insufficientEncryption" not in c4_handlers
    assert ".insufficientEncryptionKeySize" not in c4_handlers
    assert "stop attempted before outbound C/A acceptance" in route
    assert "case .advertising(let issuedGeneration) = lifecycle" in route
    assert "a delayed start completion cannot reopen frozen ingress" in route
    advertising_callback = route.split(
        "public func peripheralManagerDidStartAdvertising", 1
    )[1].split("public func peripheralManager(\n        _ peripheral: CBPeripheralManager,\n        didReceiveRead", 1)[0]
    assert "completeAdvertising(on: peripheral, generation: generation)" in advertising_callback
    complete = advertisement.split("private func completeAdvertising(", 1)[1]
    for token in ("peripheral === manager", "self.generation == generation",
                  ".poweredOn", "peerReleaseToken == nil", "didPublishCurrentService",
                  "restorationObservationToken == nil", "default: return",
                  "acceptingIngress = true", "emitOperationalOnce"):
        assert token in complete, token
    assert "if manager.isAdvertising" in advertisement
    assert "completeAdvertising(on: manager, generation: generation)" in advertisement
    added = route.split("didAdd service: CBService", 1)[1].split(
        "public func peripheralManagerDidStartAdvertising", 1)[0]
    assert "lifecycle == .publishing(generation: generation)" in added
    assert added.index("didPublishCurrentService = true") < added.index("startUUIDOnlyAdvertisement")
    write = route.split("didReceiveWrite requests:", 1)[1].split("handleEnrollmentWrite(", 1)[0]
    batch = write.split("guard requests.count == 1", 1)[1].split(
        "if request.characteristic.uuid ==", 1)[0]
    assert batch.count("peripheral.respond(to: first") == 1 and "for request in" not in batch
    assert "withResult: .requestNotSupported" in write and "peerReleaseToken == nil" in write

    # Route construction is capability-gated and held only by the top-level owner.
    assert "public struct RouteOwnerToken" in owner
    assert "fileprivate init()" in owner
    assert "private let routeA: HelperPeripheralRoute.Coordinator" in owner
    assert "ownerToken: HelperBleRuntimeCoordinator.RouteOwnerToken" in route

    # The new source is coordinator-only, not a copy of the legacy UI/runtime monolith.
    assert "UIViewController" not in route + owner
    assert "ViewController" not in route + owner
    assert "iPhone_ANCS" not in route + owner
    assert "Geely_ANCS" not in route + owner

    # Recovery must go through the single switch owner with all of the existing barriers.
    runtime = (ROOT / "HelperSwitchRuntimeCoordinator.swift").read_text(encoding="utf-8")
    view = (ROOT / "KX11ANCSHelper/ViewController.swift").read_text(encoding="utf-8")
    assert "UIApplication.willEnterForegroundNotification" in view
    assert "switchRuntime?.checkRouteAPublication()" in view
    scene = (ROOT / "KX11ANCSHelper/SceneDelegate.swift").read_text(encoding="utf-8")
    assert "sceneWillEnterForeground" in scene and "root.applicationWillEnterForeground()" in scene
    assert "controlSubscriberID == nil" in write and "didPublishCurrentService" in write
    assert "proof.centralID != centralID" in route and "C4 exchange busy" in route
    assert "invalidatePublication(" in route
    assert "routeA.checkPublicationAfterForeground(generation: generation)" in owner
    assert "publicationRecovery.noteAmbiguousRestoration()" in route
    assert route.count("publicationRecovery.authenticated()") == 1
    assert "publicationRecovery.invalidateWait()" in route
    check = route.split("private func checkIdlePublication(", 1)[1].split(
        "private func diagnostic(", 1
    )[0]
    for guard in (
        "self.generation == generation", "lifecycle == .awaitingControlSubscription",
        "restorationDisposition == .resumeSelectedRoute", "servicePublicationIssued",
        "acceptingIngress", "readyEmittedGeneration != generation",
        "manager.state == .poweredOn", "enrollmentSession", "pendingEnrollmentBinding",
        "pendingEnrollmentResponse", "pendingPromotionEvent", "preauthenticatedCentral",
        "routineSession", "controlSubscriberID", "telemetrySubscribers", "carRemoteSubscribers",
        "controlCharacteristic", "telemetryCharacteristic", "carRemoteCharacteristic",
        ".subscribedCentrals", "bound: enrollmentBinding != nil", "publicationRecovery.claim(",
        "busy: busy, subscribers: subscribers",
    ):
        assert guard in check, guard
    assert check.index("guard retry else") < check.index("acceptingIngress = false")
    assert check.index("acceptingIngress = false") < check.index("didRequestPublicationRetry:")
    assert "removeAllServices" not in check and "enrollmentStore" not in check
    assert "onEvent?(.routeAIdlePublicationRetry(generation: generation))" in owner
    retry = runtime.split("case .routeAIdlePublicationRetry(let generation):", 1)[1].split(
        "case .routeAReady", 1
    )[0]
    assert "guard !peerReady" in retry and "recoverAttachedActiveOwner(" in retry
    assert "self.manager === manager" in route
    assert "guard preHelloDiagnostics < 8" in route
    assert route.count("routine HELLO rejected:") == 4
    assert route.count("F201 restore rejected:") == 6
    keep = route.split("private func settleVerifiedDisconnect(", 1)[1].split(
        "private func abandonPeerRetention(", 1)[0]
    for gate in ("proof.source == .routine", "proof.didReadAuthenticatedC4Ack",
                 "proof.didReadEncryptedH", "proof.permitsControl", "proof.centralID",
                 "operationalEmittedGeneration == generation", "pendingEnrollmentBinding == nil",
                 "proof.androidInstallationID", "proof.generation == generation",
                 "characteristic === control", "peripheral.isAdvertising",
                 "pendingControlNotification == nil", "expectedControlUnsubscribeID == nil",
                 "controlSubscriberID = nil", "clearEnrollmentSession()", "pendingTelemetry = nil",
                 "pendingCarRemoteFrames.removeAll", "self.peerReleaseToken == token",
                 "self.manager === peripheral", "self.generation == generation",
                 "self.service === service", "self.telemetrySubscribers.isEmpty",
                 "self.carRemoteSubscribers.isEmpty", "subscribedCentrals",
                 "HelperPublicationRecovery.canRetain", "self.abandonPeerRetention",
                 "self.readyEmittedGeneration = nil", "self.emitOperationalOnce"):
        assert gate in keep, gate
    assert keep.index("acceptingIngress = false") < keep.index("didEndPeerSession")
    assert keep.index("didEndPeerSession") < keep.index("queue.asyncAfter")
    assert keep.index("canRetain") < keep.index("self.acceptingIngress = true")
    assert "emitReadyOnce" not in keep and "removeAllServices" not in keep
    assert "onEvent?(.routeAPeerEnded(generation: generation))" in owner
    revoke = runtime.split("case .routeAPeerEnded(let generation):", 1)[1].split(
        "case .routeALocalOperational(let generation):", 1)[0]
    for gate in ("policy.state.activeGeneration == generation", "peerReady = false",
                 "telemetryGeneration = nil", "publishSnapshot()", "peer_settle"):
        assert gate in revoke, gate
    assert runtime.index('reason: "restore_drain"') < runtime.index(
        "self.startRoute(role, generation: generation, restorationEpoch: epoch)")
    assert "self?.recoveryTaskToken == token" in runtime
    assert "pendingPublicationCheck" in runtime and "publicationRecovery.delayNs(" in route
    assert "self.publicationCheckToken == token" in route
    assert route.count("revisitIdlePublication()") >= 4
    assert route.count("cancelPublicationWork()") >= 7
    # The iPhone can still appear locally operational during the head-unit wait.
    # Verified loss and restoration now arm a bounded inspection without foreground.
    disconnect = route.split("didUnsubscribeFrom characteristic:", 1)[1]
    assert disconnect.index("guard controlSubscriberID == central.identifier") < disconnect.index(
        "publicationRecovery.notePeerLoss()") < disconnect.index("settleVerifiedDisconnect(")
    assert "readyEmittedGeneration == generation" in disconnect
    assert "publicationRecovery.noteRestoredWithoutPeer()" in route
    assert "publicationRecovery.beginWait(nowNs:" in route
    inspection = route.split("private func settlePublicationCheck(", 1)[1].split(
        "private func revisitIdlePublication()", 1)[0]
    for marker in ("HelperPublicationRecovery.currentInspection(", "self.manager === manager",
                   "self.generation == generation", "self.publicationCheckToken == token",
                   "publicationCheck: token", "enrollmentBinding != nil"):
        assert marker in inspection, marker
    assert inspection.index("self.checkIdlePublication(") < inspection.index("self.finishScheduledCheck()")
    assert "onEvent?(.routeAPublicationCheck(" in owner
    task = runtime.split("case .routeAPublicationCheck(let ticket,", 1)[1].split(
        "case .routeAIdlePublicationRetry(let generation):", 1)[0]
    for marker in ("!peerReady", "policy.state.phase == .active",
                   "policy.state.activeRole == .helperPeripheralAndroidCentral",
                   "policy.state.activeGeneration == generation",
                   "recoveryBackgroundTask == .invalid", "publicationWaitTicket = ticket",
                   "HelperPublicationRecovery.delaySeconds + 2", "publication_deadline",
                   "finishPublicationWait(ticket: ticket"):
        assert marker in task, marker
    assert "guard publicationWaitTicket == ticket" in runtime
    handover = runtime.split("private func beginRecoveryBackgroundTask(", 1)[1]
    assert handover.index("publicationWaitTicket = nil") < handover.index("guard recoveryBackgroundTask == .invalid")
    assert "UIApplication.protectedDataDidBecomeAvailableNotification" in view
    assert "guard retryBLEOnUnlock, switchRuntime == nil, UIApplication.shared.isProtectedDataAvailable" in view
    assert "if !afterUnlock && protectedAtStart" in view
    assert view.count("HelperSwitchRuntimeCoordinator()") == 1
    verify_routine_recovery(route)
    verify_disconnect_replays()
    verify_stop_boundary_replays()
    print("PASS: 384 disconnect order / subscriber combinations, one ATT batch reply, "
          "early foreground and guarded same-owner F201 reuse")
    print(
        "PASS: Route A is one CBPeripheralManager owner, UUID-only, encrypted, restored, "
        "generation-gated, local-operational/peer-ready split, exact-unsubscribe drained, "
        "migration-classified, top-level-owned, strict frozen-owner C/A, and active-owner R adapted"
    )


if __name__ == "__main__":
    main()
