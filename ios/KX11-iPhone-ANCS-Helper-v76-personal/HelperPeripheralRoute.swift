import CoreBluetooth
import CryptoKit
import Foundation

// BEGIN enrollment replay policy
enum EnrollmentReplayDecision {
    case rejectPeer, repeatResponse, requireNewWindow
    static func decide(sameCentral: Bool, sameInstallation: Bool, sameHello: Bool) -> Self {
        guard sameCentral && sameInstallation else { return .rejectPeer }
        return sameHello ? .repeatResponse : .requireNewWindow
    }
}
// END enrollment replay policy

// BEGIN routine proof recovery policy
/// A new challenge can replace an abandoned *unverified* proof only for the same
/// connection context after it was read. No authority or confirmation carries over.
enum RoutineHelloDecision: Equatable {
    case reject, replay, replace

    // CONFIRM retires RoutineSession. Its ACK and encrypted H now belong to
    // PreauthenticatedCentral and must survive even an identical HELLO.
    static func mustKeepConfirmation(now: UInt64, deadline: UInt64, sameGeneration: Bool,
                                     otherCentral: Bool, sameInstallation: Bool,
                                     ackRead: Bool, encryptedHRead: Bool) -> Bool {
        guard now < deadline else { return false }
        return !sameGeneration || otherCentral || !sameInstallation || !ackRead || !encryptedHRead
    }

    static func decide(sameGeneration: Bool, sameCentral: Bool, sameInstallation: Bool,
                       sameHello: Bool, proofRead: Bool, protectedExchange: Bool) -> Self {
        guard sameGeneration, sameCentral, sameInstallation, !protectedExchange else { return .reject }
        if sameHello { return .replay }
        return proofRead ? .replace : .reject
    }
}
// END routine proof recovery policy

// BEGIN publication recovery policy
/// A quiet publisher gets no periodic work. A lost authenticated owner, state
/// restoration or explicit foreground can request one inspection. Only a new
/// authenticated CONTROL session replenishes the budget across managers.
struct HelperPublicationRecovery {
    static let delaySeconds = 15
    private(set) var cause: String?
    private var needsCheck: Bool { cause != nil || foregroundPending }
    private var consumed = false
    private var waitingSince: UInt64?
    private var foregroundPending = false
    private(set) var deferred = false

    // A foreground event before didAdd / the end of the grace period is a single
    // outstanding request, not permission to cycle an owner over and over.
    mutating func delayNs(nowNs: UInt64, foreground: Bool) -> UInt64? {
        if foreground && !consumed { foregroundPending = true }
        guard !consumed, needsCheck,
              let since = waitingSince, nowNs >= since else { return nil }
        let grace = UInt64(Self.delaySeconds) * 1_000_000_000
        return grace - min(grace, nowNs - since)
    }

    // A retained manager can be reused across peers. Check the timer identity
    // as well as the owning manager and the switch generation.
    static func currentInspection(sameGeneration: Bool, sameManager: Bool, sameTicket: Bool) -> Bool {
        sameGeneration && sameManager && sameTicket
    }

    static func canRetain(verifiedSession: Bool, published: Bool, transitioning: Bool,
                          trackedSubscribers: Bool, liveSubscribers: Bool) -> Bool {
        verifiedSession && published && !transitioning && !trackedSubscribers && !liveSubscribers
    }

    mutating func noteAmbiguousRestoration() { cause = "ambiguous_restore" }
    mutating func noteRestoredWithoutPeer() { cause = "restored_without_peer" }
    mutating func notePeerLoss() { cause = "control_lost" }

    mutating func beginWait(nowNs: UInt64) -> Bool {
        waitingSince = nowNs
        return needsCheck && !consumed
    }

    // A new manager invalidates the timer, but cannot replenish the retry budget.
    mutating func invalidateWait() {
        waitingSince = nil
        foregroundPending = false
        deferred = false
    }

    mutating func authenticated() { self = Self() }

    mutating func claim(nowNs: UInt64, foreground: Bool, bound: Bool,
                        busy: Bool, subscribers: Bool) -> Bool {
        guard !consumed, needsCheck || foreground, bound, !subscribers,
              let since = waitingSince, nowNs >= since,
              nowNs - since >= UInt64(Self.delaySeconds) * 1_000_000_000 else { return false }
        deferred = busy
        guard !busy else { return false }
        consumed = true
        return true
    }
}
// END publication recovery policy

/// Route A only: iPhone Helper Peripheral / Android Central.
///
/// This namespace owns no Central-role manager and contains no Route-B state. Its manager, service,
/// characteristics, restoration record, subscribers, and callback generation are route-local.
public enum HelperPeripheralRoute {
    public static let serviceUUID = CBUUID(string: "D2D9E4C0-47F1-4E44-A8BB-A932FD5AF201")
    public static let peerProofUUID = CBUUID(string: "D2D9E4C1-47F1-4E44-A8BB-A932FD5AF200")
    public static let controlUUID = CBUUID(string: "D2D9E4C2-47F1-4E44-A8BB-A932FD5AF200")
    public static let telemetryUUID = CBUUID(string: "D2D9E4C3-47F1-4E44-A8BB-A932FD5AF200")
    /// Plain pre-SMP transport for ECDH/SAS enrollment and long-term-key routine proof only.
    /// H, CONTROL, telemetry and ANCS data are never exposed here.
    public static let enrollmentUUID = CBUUID(string: "D2D9E4C4-47F1-4E44-A8BB-A932FD5AF200")
    public static let carRemoteUUID = CBUUID(string: "D2D9E4C5-47F1-4E44-A8BB-A932FD5AF200")
    private static let legacyF04ServiceUUID = CBUUID(
        string: "D2D9E4B0-47F1-4E44-A8BB-A932FD5A2F04"
    )

    public enum RestorationDisposition: Equatable {
        case resumeSelectedRoute
        case drainInactiveRoute(epoch: BleRoleSwitchPolicy.Sequence)
        case drainLocalOnlyRestore(epoch: BleRoleSwitchPolicy.Sequence)
        case drainLegacyMigration(epoch: BleRoleSwitchPolicy.Sequence)
    }

    public enum Lifecycle: Equatable {
        case idle
        case waitingForRadio(generation: BleRoleSwitchPolicy.Sequence)
        case publishing(generation: BleRoleSwitchPolicy.Sequence)
        case advertising(generation: BleRoleSwitchPolicy.Sequence)
        case awaitingControlSubscription(generation: BleRoleSwitchPolicy.Sequence)
        case active(generation: BleRoleSwitchPolicy.Sequence)
        case migrationDrain(generation: BleRoleSwitchPolicy.Sequence, legacyUnprovable: Bool)
        case freezing(epoch: BleRoleSwitchPolicy.Sequence, generation: BleRoleSwitchPolicy.Sequence)
        case stopping(epoch: BleRoleSwitchPolicy.Sequence, generation: BleRoleSwitchPolicy.Sequence)
        case terminal(epoch: BleRoleSwitchPolicy.Sequence, generation: BleRoleSwitchPolicy.Sequence)
        case failed(generation: BleRoleSwitchPolicy.Sequence, reason: String)
    }

    public struct Configuration {
        public var restorationIdentifier: String
        public var installationDefaultsKey: String
        public var defaults: UserDefaults
        public var enrollmentStore: HelperEnrollmentKeychainStore

        public init(
            restorationIdentifier: String = "ru.natro.kx11ancshelper.peripheral.stable",
            installationDefaultsKey: String = "KX11ANCSHelper.v2.installationUUID",
            defaults: UserDefaults = .standard,
            enrollmentStore: HelperEnrollmentKeychainStore = .init()
        ) {
            self.restorationIdentifier = restorationIdentifier
            self.installationDefaultsKey = installationDefaultsKey
            self.defaults = defaults
            self.enrollmentStore = enrollmentStore
        }
    }

    public enum SetupError: Error, Equatable {
        case installationIdentityCouldNotBePersisted
        case enrollmentBindingCouldNotBeRead
    }

    public enum EnrollmentEvent: Equatable {
        case sessionStarted(expiresAt: Date, replacingExistingBinding: Bool)
        case sasReady(code: String, expiresAt: Date)
        case waitingForAndroidConfirmation(expiresAt: Date)
        case commitStaged
        case completed
        case cancelled
        case expired
        case failed(reason: String)
    }

    public enum EnrollmentBindingState: Equatable {
        case none
        case active
        case pendingRecovery
    }

    public protocol Observer: AnyObject {
        func helperPeripheralRoute(
            _ route: Coordinator,
            didBecomeReady generation: BleRoleSwitchPolicy.Sequence
        )
        /// The local GATT database is published and advertising is running. This is deliberately
        /// separate from didBecomeReady, which still requires one exact encrypted CONTROL owner.
        func helperPeripheralRoute(
            _ route: Coordinator,
            didBecomeOperational generation: BleRoleSwitchPolicy.Sequence
        )
        func helperPeripheralRoute(
            _ route: Coordinator,
            publicationCheck ticket: UUID, scheduled: Bool,
            generation: BleRoleSwitchPolicy.Sequence
        )
        func helperPeripheralRoute(
            _ route: Coordinator,
            didRequestPublicationRetry generation: BleRoleSwitchPolicy.Sequence
        )
        func helperPeripheralRoute(
            _ route: Coordinator,
            didEndPeerSession generation: BleRoleSwitchPolicy.Sequence
        )
        func helperPeripheralRoute(
            _ route: Coordinator,
            didFreeze epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence
        )
        func helperPeripheralRoute(
            _ route: Coordinator,
            didBecomeTerminal epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence
        )
        func helperPeripheralRoute(
            _ route: Coordinator,
            didObserveLocalOwnerCount count: Int,
            epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence
        )
        /// Freeze completed with no exact remote control owner after bounded restoration fencing.
        func helperPeripheralRoute(
            _ route: Coordinator,
            didFreezeWithoutRemoteOwner epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence
        )
        func helperPeripheralRoute(
            _ route: Coordinator,
            didLoseExactLink generation: BleRoleSwitchPolicy.Sequence
        )
        func helperPeripheralRoute(
            _ route: Coordinator,
            didLoseFrozenExactLink epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence
        )
        /// Legacy F04 was reclaimed locally, but cannot prove a v2 peer close/ACK.
        func helperPeripheralRoute(
            _ route: Coordinator,
            didEncounterUnprovableMigration epoch: BleRoleSwitchPolicy.Sequence?,
            legacyF04: Bool,
            generation: BleRoleSwitchPolicy.Sequence
        )
        /// Parsed C/A/R from the exact encrypted control owner. No ACK is sent here.
        func helperPeripheralRoute(
            _ route: Coordinator,
            didReceiveControl frame: IphoneBleWireProtocolV2.ControlFrame,
            generation: BleRoleSwitchPolicy.Sequence
        )
        /// C5 is delivered only for the exact encrypted CONTROL owner while Route A is active.
        func helperPeripheralRoute(
            _ route: Coordinator,
            didReceiveCarRemoteFrame frame: Data,
            generation: BleRoleSwitchPolicy.Sequence
        )
        /// Core Bluetooth accepted the exact outbound C/A indication for transmission.
        func helperPeripheralRoute(
            _ route: Coordinator,
            didAcceptOutboundControl frame: IphoneBleWireProtocolV2.ControlFrame,
            epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence,
            attempt: BleRoleSwitchPolicy.Sequence
        )
        func helperPeripheralRoute(
            _ route: Coordinator,
            didFail reason: String,
            generation: BleRoleSwitchPolicy.Sequence
        )
    }

    public final class Coordinator: NSObject {
        private static let restorationObservationGrace = DispatchTimeInterval.milliseconds(250)
        private static let managerStartupTimeout = DispatchTimeInterval.seconds(8)
        private static let publicationTimeout = DispatchTimeInterval.seconds(8)

        private enum RestoredTopology: Equatable {
            case exactV2
            case exactV52
            case legacyF04
            case incompatibleUnprovable
            case empty
        }

        private struct PendingControlNotification: Equatable {
            let data: Data
            let frame: IphoneBleWireProtocolV2.ControlFrame
            let epoch: BleRoleSwitchPolicy.Sequence
            let generation: BleRoleSwitchPolicy.Sequence
            let attempt: BleRoleSwitchPolicy.Sequence
        }

        private struct EnrollmentSession {
            let token: UUID
            let generation: BleRoleSwitchPolicy.Sequence
            let expiresAt: Date
            let deadlineUptimeNanoseconds: UInt64
            let helperPrivateKey: P256.KeyAgreement.PrivateKey
            let helperNonce: Data
            let onEvent: (EnrollmentEvent) -> Void
            var helloAttempts = 0
            var lastHelloUptimeNanoseconds: UInt64?
            var centralID: UUID?
            var exchange: HelperEnrollmentV1.EnrollmentExchange?
            var localSASConfirmed = false
            var acceptedConfirm: HelperEnrollmentV1.Confirm?
        }

        private struct RoutineSession {
            enum BindingSource {
                case active
                case pending(transactionID: Data)
            }

            let token: UUID
            let generation: BleRoleSwitchPolicy.Sequence
            let deadlineUptimeNanoseconds: UInt64
            let centralID: UUID
            let exchange: HelperEnrollmentV1.RoutineExchange
            let bindingSource: BindingSource
            var proofRead = false
        }

        private struct PendingEnrollmentResponse {
            let generation: BleRoleSwitchPolicy.Sequence
            let deadlineUptimeNanoseconds: UInt64
            let centralID: UUID
            let data: Data
        }

        private struct CompletedEnrollmentCommit {
            let generation: BleRoleSwitchPolicy.Sequence
            let deadlineUptimeNanoseconds: UInt64
            let centralID: UUID
            let commit: Data
        }

        private struct PreauthenticatedCentral {
            enum Source: Equatable {
                case enrollment
                case routine
                case restored
            }

            let token: UUID
            let generation: BleRoleSwitchPolicy.Sequence
            let centralID: UUID
            let androidInstallationID: UUID
            let source: Source
            var deadlineUptimeNanoseconds: UInt64
            var routineBindingSource: RoutineSession.BindingSource? = nil
            var didReadAuthenticatedC4Ack = false
            var didReadEncryptedH = false
            var permitsControl = false
        }

        public weak var observer: Observer?
        public var onDiagnostic: ((String) -> Void)?
        public let installationID: UUID

        private let queue: DispatchQueue
        private let configuration: Configuration
        private let enrollmentStore: HelperEnrollmentKeychainStore
        private let peerProof: Data
        private var lifecycle: Lifecycle = .idle
        private var generation: BleRoleSwitchPolicy.Sequence?
        private var restorationDisposition: RestorationDisposition = .resumeSelectedRoute
        private var manager: CBPeripheralManager?
        private var service: CBMutableService?
        private var peerProofCharacteristic: CBMutableCharacteristic?
        private var controlCharacteristic: CBMutableCharacteristic?
        private var telemetryCharacteristic: CBMutableCharacteristic?
        private var enrollmentCharacteristic: CBMutableCharacteristic?
        private var carRemoteCharacteristic: CBMutableCharacteristic?
        private var enrollmentBinding: HelperEnrollmentV1.Binding?
        private var pendingEnrollmentBinding: HelperEnrollmentKeychainStore.PendingBinding?
        private var enrollmentSession: EnrollmentSession?
        private var routineSession: RoutineSession?
        private var pendingEnrollmentResponse: PendingEnrollmentResponse?
        private var completedEnrollmentCommit: CompletedEnrollmentCommit?
        private var pendingPromotionEvent: ((EnrollmentEvent) -> Void)?
        private var preauthenticatedCentral: PreauthenticatedCentral?
        private var lastRoutineHelloUptimeNanoseconds: UInt64?
        private var currentTelemetry: Data?
        private var pendingTelemetry: Data?
        private var pendingControlNotification: PendingControlNotification?
        private var lastAcceptedControlNotification: PendingControlNotification?
        private var inboundCloseIntent: IphoneBleWireProtocolV2.ControlFrame?
        private var acceptingIngress = false
        private var controlSubscriberID: UUID?
        private var telemetrySubscribers = Set<UUID>()
        private var carRemoteSubscribers = Set<UUID>()
        private var pendingCarRemoteFrames: [Data] = []
        private var expectedControlUnsubscribeID: UUID?
        private var exactControlUnsubscribeObserved = false
        private var earlyControlUnsubscribeID: UUID?
        private var earlyControlUnsubscribeEpoch: BleRoleSwitchPolicy.Sequence?
        private var restorationCallbackObserved = false
        private var restorationObservationToken: UUID?
        private var restorationWasExactV2 = false
        private var restorationWasLegacy = false
        private var pendingRestoredTopology: RestoredTopology?
        private var servicePublicationIssued = false
        private var liveZeroControlEpoch: BleRoleSwitchPolicy.Sequence?
        private var liveZeroObservationSettled = false
        private var readyEmittedGeneration: BleRoleSwitchPolicy.Sequence?
        private var operationalEmittedGeneration: BleRoleSwitchPolicy.Sequence?
        private var managerStartupTimerToken: UUID?
        private var publicationTimerToken: UUID?
        private var publicationRecovery = HelperPublicationRecovery()
        private var preHelloDiagnostics = 0
        private var publicationCheckToken: UUID?
        private var peerReleaseToken: UUID?
        private var didPublishCurrentService = false

        /// Only HelperBleRuntimeCoordinator can mint the owner token accepted here.
        internal init(
            ownerToken: HelperBleRuntimeCoordinator.RouteOwnerToken,
            configuration: Configuration
        ) throws {
            _ = ownerToken
            self.configuration = configuration
            self.enrollmentStore = configuration.enrollmentStore
            self.queue = DispatchQueue(
                label: "ru.natro.kx11ancshelper.v54.routeA.peripheral",
                qos: .userInitiated
            )
            do {
                self.installationID = try configuration.enrollmentStore.loadOrCreateInstallationID(
                    legacyDefaults: configuration.defaults,
                    legacyDefaultsKey: configuration.installationDefaultsKey
                )
                let enrollmentState = try configuration.enrollmentStore.loadState()
                self.enrollmentBinding = enrollmentState.active
                self.pendingEnrollmentBinding = enrollmentState.pending
            } catch {
                throw SetupError.installationIdentityCouldNotBePersisted
            }
            let installationBytes = Self.canonicalBytes(installationID)
            self.peerProof = Data(try IphoneBleWireProtocolV2.encodePeerProof(
                mode: .androidCentral,
                installationID: installationBytes,
                telemetrySupported: true,
                ancsSupported: true
            ))
            super.init()
        }

        public func checkPublicationAfterForeground(generation: BleRoleSwitchPolicy.Sequence) {
            queue.async { [weak self] in
                self?.settlePublicationCheck(generation: generation, foreground: true)
            }
        }

        public func start(
            generation: BleRoleSwitchPolicy.Sequence,
            restoration: RestorationDisposition = .resumeSelectedRoute
        ) {
            precondition(!generation.isZero, "a live route generation must be non-zero")
            queue.async { [weak self] in
                self?.startOnQueue(generation: generation, restoration: restoration)
            }
        }

        /// Opens one explicit, foreground-owned 60-second enrollment window. The old durable
        /// binding is retained until Android later proves encrypted H + BOND_BONDED and sends the
        /// authenticated final COMMIT. This method never returns or logs key material.
        public func beginEnrollment(
            generation: BleRoleSwitchPolicy.Sequence,
            onEvent: @escaping (EnrollmentEvent) -> Void
        ) {
            queue.async { [weak self] in
                guard let self else {
                    onEvent(.failed(reason: "Привязка недоступна в текущем состоянии BLE"))
                    return
                }
                guard self.generation == generation,
                      self.acceptingIngress,
                      self.controlSubscriberID == nil,
                      self.enrollmentSession == nil,
                      (self.routineSession == nil || (self.routineSession?.proofRead == true
                        && self.routineSession?.generation == generation)),
                      self.preauthenticatedCentral == nil,
                      self.pendingEnrollmentBinding == nil else {
                    self.diagnostic("запрос привязки отклонён текущим состоянием BLE")
                    onEvent(.failed(reason: "Привязка недоступна в текущем состоянии BLE"))
                    return
                }
                do {
                    let token = UUID()
                    let expiresAt = Date().addingTimeInterval(
                        HelperEnrollmentV1.sessionSeconds
                    )
                    let deadline = Self.monotonicDeadline(
                        after: HelperEnrollmentV1.sessionSeconds
                    )
                    self.routineSession = nil
                    self.pendingEnrollmentResponse = nil
                    self.completedEnrollmentCommit = nil
                    self.preauthenticatedCentral = nil
                    self.enrollmentSession = EnrollmentSession(
                        token: token,
                        generation: generation,
                        expiresAt: expiresAt,
                        deadlineUptimeNanoseconds: deadline,
                        helperPrivateKey: P256.KeyAgreement.PrivateKey(),
                        helperNonce: try HelperEnrollmentV1.randomNonce(),
                        onEvent: onEvent
                    )
                    self.diagnostic("открыто 60-секундное окно защищённой привязки")
                    onEvent(.sessionStarted(
                        expiresAt: expiresAt,
                        replacingExistingBinding: self.enrollmentBinding != nil
                    ))
                    self.queue.asyncAfter(
                        deadline: .now() + HelperEnrollmentV1.sessionSeconds
                    ) { [weak self] in
                        guard let self, let current = self.enrollmentSession,
                              current.token == token,
                              current.generation == generation else { return }
                        let proof = self.preauthenticatedCentral
                        let ack = proof?.token == token && proof?.didReadAuthenticatedC4Ack == true
                        let encrypted = proof?.token == token && proof?.didReadEncryptedH == true
                        self.diagnostic("истекло окно привязки: код подтверждён=\(current.localSASConfirmed), C4 ACK=\(ack), H=\(encrypted)")
                        current.onEvent(.expired)
                        self.clearEnrollmentSession()
                    }
                } catch {
                    self.diagnostic("не удалось создать криптографическую сессию привязки")
                    onEvent(.failed(reason: "Не удалось создать защищённую сессию привязки"))
                }
            }
        }

        /// The Helper user confirms that the eight-digit SAS exactly matches Android. Android's
        /// authenticated CONFIRM is still mandatory before pre-SMP access is opened.
        public func confirmEnrollmentSAS(generation: BleRoleSwitchPolicy.Sequence) {
            queue.async { [weak self] in
                guard let self, var session = self.enrollmentSession,
                      session.generation == generation,
                      Self.monotonicNow() < session.deadlineUptimeNanoseconds,
                      session.exchange != nil else { return }
                session.localSASConfirmed = true
                self.enrollmentSession = session
                self.diagnostic("SAS подтверждён пользователем на iPhone; ждём Natro")
                session.onEvent(.waitingForAndroidConfirmation(expiresAt: session.expiresAt))
                self.completeEnrollmentPreauthenticationIfReady()
            }
        }

        public func cancelEnrollment(generation: BleRoleSwitchPolicy.Sequence) {
            queue.async { [weak self] in
                guard let self, let session = self.enrollmentSession,
                      session.generation == generation else { return }
                self.diagnostic("привязка отменена пользователем")
                session.onEvent(.cancelled)
                self.clearEnrollmentSession()
            }
        }

        public func enrollmentBindingState(
            _ completion: @escaping (EnrollmentBindingState) -> Void
        ) {
            queue.async { [weak self] in
                guard let self else {
                    completion(.none)
                    return
                }
                if self.pendingEnrollmentBinding != nil {
                    completion(.pendingRecovery)
                } else if self.enrollmentBinding != nil {
                    completion(.active)
                } else {
                    completion(.none)
                }
            }
        }

        /// Called only after a destructive confirmation in the foreground UI. No key bytes leave
        /// Keychain. A live CONTROL owner or in-memory handshake makes reset fail closed. An
        /// explicitly confirmed recovery reset atomically removes both active and pending Natro
        /// records, but never touches the system Classic pair or Helper installation identity.
        public func resetEnrollmentBinding(
            generation: BleRoleSwitchPolicy.Sequence,
            completion: @escaping (Result<Void, Error>) -> Void
        ) {
            queue.async { [weak self] in
                guard let self, self.generation == generation,
                      self.controlSubscriberID == nil,
                      self.peerReleaseToken == nil,
                      self.enrollmentSession == nil,
                      self.routineSession == nil,
                      self.preauthenticatedCentral == nil else {
                    completion(.failure(HelperEnrollmentV1.ProtocolError.invalidBinding))
                    return
                }
                do {
                    try self.enrollmentStore.delete()
                    self.enrollmentBinding = nil
                    self.pendingEnrollmentBinding = nil
                    self.routineSession = nil
                    self.pendingEnrollmentResponse = nil
                    self.completedEnrollmentCommit = nil
                    self.pendingPromotionEvent = nil
                    self.preauthenticatedCentral = nil
                    completion(.success(()))
                } catch {
                    completion(.failure(error))
                }
            }
        }

        public func freezeIngress(
            epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            queue.async { [weak self] in
                guard let self, self.generation == generation else { return }
                self.cancelPublicationWork()
                guard let manager = self.manager else {
                    self.lifecycle = .terminal(epoch: epoch, generation: generation)
                    self.observer?.helperPeripheralRoute(
                        self,
                        didFreezeWithoutRemoteOwner: epoch,
                        generation: generation
                    )
                    self.observer?.helperPeripheralRoute(
                        self,
                        didBecomeTerminal: epoch,
                        generation: generation
                    )
                    self.observer?.helperPeripheralRoute(
                        self,
                        didObserveLocalOwnerCount: 0,
                        epoch: epoch,
                        generation: generation
                    )
                    return
                }
                if case .freezing(let frozenEpoch, let frozenGeneration) = self.lifecycle,
                   frozenEpoch == epoch, frozenGeneration == generation {
                    return
                }
                if case .active(let activeGeneration) = self.lifecycle,
                   activeGeneration == generation,
                   self.controlSubscriberID != nil {
                    self.acceptingIngress = false
                    manager.stopAdvertising()
                    self.pendingTelemetry = nil
                    self.pendingCarRemoteFrames.removeAll(keepingCapacity: false)
                    self.lifecycle = .freezing(epoch: epoch, generation: generation)
                    self.observer?.helperPeripheralRoute(
                        self,
                        didFreeze: epoch,
                        generation: generation
                    )
                    return
                }

                // The selected route may still be advertising/waiting for its first exact control
                // owner. A role selection must remain possible in that state. Fence every ingress
                // path first, then use the bounded zero-owner observation; it emits the atomic
                // frozen-without-owner callback and releases this manager itself.
                guard self.controlSubscriberID == nil else {
                    self.fail("freeze found a control owner outside active", generation: generation)
                    return
                }
                if self.restorationObservationToken != nil,
                   self.liveZeroControlEpoch == nil {
                    // An ordinary owner-loss observation was already fenced. Attach this exact
                    // switch epoch so its completion becomes the atomic no-owner freeze instead
                    // of starting a second observation or timing out silently.
                    self.liveZeroControlEpoch = epoch
                    return
                }
                self.acceptingIngress = false
                manager.stopAdvertising()
                self.pendingTelemetry = nil
                self.pendingCarRemoteFrames.removeAll(keepingCapacity: false)
                if manager.state == .poweredOn {
                    self.beginLiveZeroControlObservation(epoch: epoch, generation: generation)
                } else {
                    self.lifecycle = .freezing(epoch: epoch, generation: generation)
                    self.observer?.helperPeripheralRoute(
                        self,
                        didFreezeWithoutRemoteOwner: epoch,
                        generation: generation
                    )
                    self.releaseAllOwners(epoch: epoch, generation: generation)
                }
            }
        }

        public func stop(
            epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            queue.async { [weak self] in
                guard let self, self.generation == generation else { return }
                if self.liveZeroControlEpoch == epoch,
                   self.restorationObservationToken != nil {
                    return
                }
                guard case .freezing(let frozenEpoch, let frozenGeneration) = self.lifecycle,
                      frozenEpoch == epoch,
                      frozenGeneration == generation else {
                    self.fail("stop before exact ingress-frozen barrier", generation: generation)
                    return
                }
                guard let controlID = self.controlSubscriberID else {
                    if self.earlyControlUnsubscribeEpoch == epoch,
                       let earlyID = self.earlyControlUnsubscribeID {
                        guard self.pendingControlNotification == nil else {
                            self.fail(
                                "early peer close raced an unaccepted outbound C/A",
                                generation: generation
                            )
                            return
                        }
                        self.lifecycle = .stopping(epoch: epoch, generation: generation)
                        self.expectedControlUnsubscribeID = earlyID
                        self.exactControlUnsubscribeObserved = true
                        self.finishStopIfExactBoundaryReached()
                        return
                    }
                    self.beginLiveZeroControlObservation(
                        epoch: epoch,
                        generation: generation
                    )
                    return
                }
                guard self.telemetrySubscribers.allSatisfy({ $0 == controlID }) else {
                    self.fail(
                        "telemetry subscriber does not own the control channel",
                        generation: generation
                    )
                    return
                }
                guard self.carRemoteSubscribers.allSatisfy({ $0 == controlID }) else {
                    self.fail(
                        "car remote subscriber does not own the control channel",
                        generation: generation
                    )
                    return
                }
                guard self.pendingControlNotification == nil else {
                    self.fail(
                        "stop attempted before outbound C/A acceptance",
                        generation: generation
                    )
                    return
                }
                self.lifecycle = .stopping(epoch: epoch, generation: generation)
                self.expectedControlUnsubscribeID = controlID
                self.exactControlUnsubscribeObserved = false
                // Android is the deterministic first closer. Keep the ATT server alive until the
                // exact control CCCD disappears and every telemetry subscription is gone. The
                // reducer's inclusive stop deadline fails closed if either callback never comes.
            }
        }

        /// CLOSED-tombstone escape hatch. No target can follow this operation, so after the
        /// bounded restoration window the local manager is force-released even if an old central
        /// never delivers its unsubscribe callback.
        public func forceCloseRestorationNamespace(
            epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            queue.async { [weak self] in
                guard let self, self.generation == generation else { return }
                self.releaseAllOwners(epoch: epoch, generation: generation)
            }
        }

        public func publishTelemetry(
            _ telemetry: IphoneBleWireProtocolV2.Telemetry,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            queue.async { [weak self] in
                guard let self, self.generation == generation, self.acceptingIngress,
                      self.controlSubscriberID != nil,
                      self.lifecycle == .active(generation: generation) else { return }
                do {
                    let frame = try IphoneBleWireProtocolV2.encodeTelemetry(
                        batteryPercent: telemetry.batteryPercent,
                        externalPower: telemetry.externalPower,
                        chargeState: telemetry.chargeState,
                        network: telemetry.network,
                        locked: telemetry.locked,
                        sequence: telemetry.sequence
                    )
                    let data = Data(frame)
                    self.currentTelemetry = data
                    self.pendingTelemetry = data
                    self.drainNotifications()
                } catch {
                    self.fail("invalid telemetry: \(error)", generation: generation)
                }
            }
        }

        public func sendCarRemoteFrame(
            _ frame: Data,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            queue.async { [weak self] in
                guard let self, frame.count == CarRemoteProtocolV1.frameBytes,
                      AuthenticatedC5FrameV1.isValid(frame),
                      self.generation == generation, self.acceptingIngress,
                      case .active(let activeGeneration) = self.lifecycle,
                      activeGeneration == generation,
                      let owner = self.controlSubscriberID,
                      self.carRemoteSubscribers.contains(owner) else { return }
                guard self.pendingCarRemoteFrames.count < 64 else {
                    self.diagnostic("C5: очередь заполнена, новый пакет отклонён без повтора")
                    return
                }
                self.pendingCarRemoteFrames.append(frame)
                self.drainNotifications()
            }
        }

        public func sendRoleClose(
            targetMode: IphoneBleWireProtocolV2.Mode,
            switchToken: [UInt8],
            epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence,
            attempt: BleRoleSwitchPolicy.Sequence
        ) {
            enqueueRoleControl(
                type: .roleClose,
                targetMode: targetMode,
                switchToken: switchToken,
                epoch: epoch,
                generation: generation,
                attempt: attempt
            )
        }

        public func sendRoleCloseAck(
            targetMode: IphoneBleWireProtocolV2.Mode,
            switchToken: [UInt8],
            epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence,
            attempt: BleRoleSwitchPolicy.Sequence
        ) {
            enqueueRoleControl(
                type: .roleCloseAck,
                targetMode: targetMode,
                switchToken: switchToken,
                epoch: epoch,
                generation: generation,
                attempt: attempt
            )
        }

        private func enqueueRoleControl(
            type: IphoneBleWireProtocolV2.ControlType,
            targetMode: IphoneBleWireProtocolV2.Mode,
            switchToken: [UInt8],
            epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence,
            attempt: BleRoleSwitchPolicy.Sequence
        ) {
            queue.async { [weak self] in
                guard let self, self.generation == generation, !attempt.isZero else { return }
                let isFrozenOwner: Bool
                if case .freezing(let frozenEpoch, let frozenGeneration) = self.lifecycle {
                    isFrozenOwner = frozenEpoch == epoch && frozenGeneration == generation
                } else if case .stopping(let stoppingEpoch, let stoppingGeneration) = self.lifecycle {
                    isFrozenOwner = stoppingEpoch == epoch &&
                        stoppingGeneration == generation && type == .roleCloseAck
                } else {
                    isFrozenOwner = false
                }
                guard isFrozenOwner, targetMode == .androidPeripheral,
                      self.controlSubscriberID != nil else {
                    self.fail(
                        "outbound C/A requires exact frozen Route-A control owner",
                        generation: generation
                    )
                    return
                }
                do {
                    let bytes: [UInt8]
                    switch type {
                    case .roleClose:
                        bytes = try IphoneBleWireProtocolV2.encodeRoleClose(
                            targetMode: targetMode,
                            switchToken: switchToken
                        )
                    case .roleCloseAck:
                        bytes = try IphoneBleWireProtocolV2.encodeRoleCloseAck(
                            targetMode: targetMode,
                            switchToken: switchToken
                        )
                    case .peerProof:
                        preconditionFailure("peer proof is read-only on Route A")
                    case .telemetryRefresh:
                        preconditionFailure("R is inbound-only on Route A")
                    }
                    guard let frame = IphoneBleWireProtocolV2.decodeControl(bytes) else {
                        self.fail("locally encoded C/A failed strict decode", generation: generation)
                        return
                    }
                    if case .stopping = self.lifecycle {
                        guard let accepted = self.lastAcceptedControlNotification,
                              accepted.frame.type == .roleCloseAck,
                              accepted.frame.mode == frame.mode,
                              accepted.frame.payload == frame.payload else {
                            self.fail(
                                "stopping Route A permits only exact idempotent A",
                                generation: generation
                            )
                            return
                        }
                    }
                    let pending = PendingControlNotification(
                        data: Data(bytes),
                        frame: frame,
                        epoch: epoch,
                        generation: generation,
                        attempt: attempt
                    )
                    if let existing = self.pendingControlNotification {
                        guard existing == pending else {
                            self.fail("conflicting outbound C/A while one is pending", generation: generation)
                            return
                        }
                        return
                    }
                    self.pendingControlNotification = pending
                    self.drainNotifications()
                } catch {
                    self.fail("invalid outbound C/A: \(error)", generation: generation)
                }
            }
        }

        // C4 is available before authentication. Bound input-driven journal volume and
        // report only fixed categories, never peer IDs, packet bytes or proof material.
        private func tracePreHello(_ reason: String) {
            guard preHelloDiagnostics < 8 else { return }
            preHelloDiagnostics += 1
            diagnostic("C4 pre-HELLO: \(reason)")
        }

        private func handleEnrollmentWrite(
            _ request: CBATTRequest,
            peripheral: CBPeripheralManager,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            guard acceptingIngress, request.offset == 0, let value = request.value else {
                tracePreHello("write blocked or malformed")
                peripheral.respond(to: request, withResult: .writeNotPermitted)
                return
            }
            if value.count == HelperEnrollmentV1.enrollmentHelloBytes,
               value[0] == HelperEnrollmentV1.version,
               value[1] == HelperEnrollmentV1.Kind.enrollmentHello.rawValue {
                guard var session = enrollmentSession,
                      session.generation == generation,
                      Self.monotonicNow() < session.deadlineUptimeNanoseconds else {
                    peripheral.respond(to: request, withResult: .requestNotSupported)
                    return
                }
                if session.exchange == nil {
                    let now = Self.monotonicNow()
                    guard session.helloAttempts <
                            HelperEnrollmentV1.maximumEnrollmentHelloAttempts,
                          session.lastHelloUptimeNanoseconds.map({
                              now >= $0 &+ UInt64(
                                HelperEnrollmentV1.minimumEnrollmentHelloInterval *
                                    1_000_000_000
                              )
                          }) ?? true else {
                        peripheral.respond(to: request, withResult: .requestNotSupported)
                        return
                    }
                    session.helloAttempts += 1
                    session.lastHelloUptimeNanoseconds = now
                    enrollmentSession = session
                }
            }
            if let hello = HelperEnrollmentV1.decodeHello(value) {
                switch hello.kind {
                case .enrollmentHello:
                    handleEnrollmentHello(
                        hello,
                        centralID: request.central.identifier,
                        peripheral: peripheral,
                        request: request,
                        generation: generation
                    )
                case .routineHello:
                    handleRoutineHello(
                        hello,
                        centralID: request.central.identifier,
                        peripheral: peripheral,
                        request: request,
                        generation: generation
                    )
                default:
                    peripheral.respond(to: request, withResult: .invalidAttributeValueLength)
                }
                return
            }
            guard let frame = HelperEnrollmentV1.decodeConfirm(value) else {
                tracePreHello("invalid frame")
                peripheral.respond(to: request, withResult: .invalidAttributeValueLength)
                return
            }
            switch frame.kind {
            case .enrollmentConfirm:
                handleEnrollmentConfirm(
                    frame,
                    centralID: request.central.identifier,
                    peripheral: peripheral,
                    request: request,
                    generation: generation
                )
            case .enrollmentCommit:
                handleEnrollmentCommit(
                    frame,
                    centralID: request.central.identifier,
                    peripheral: peripheral,
                    request: request,
                    generation: generation
                )
            case .routineConfirm:
                handleRoutineConfirm(
                    frame,
                    centralID: request.central.identifier,
                    peripheral: peripheral,
                    request: request,
                    generation: generation
                )
            default:
                peripheral.respond(to: request, withResult: .invalidAttributeValueLength)
            }
        }

        private func handleEnrollmentHello(
            _ hello: HelperEnrollmentV1.Hello,
            centralID: UUID,
            peripheral: CBPeripheralManager,
            request: CBATTRequest,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            guard var session = enrollmentSession,
                  session.generation == generation,
                  Self.monotonicNow() < session.deadlineUptimeNanoseconds else {
                peripheral.respond(to: request, withResult: .requestNotSupported)
                return
            }
            if let existing = session.exchange {
                switch EnrollmentReplayDecision.decide(
                    sameCentral: session.centralID == centralID,
                    sameInstallation: existing.hello.androidInstallationID == hello.androidInstallationID,
                    sameHello: existing.hello == hello
                ) {
                case .rejectPeer:
                    peripheral.respond(to: request, withResult: .requestNotSupported)
                    diagnostic("C4: сторонний запрос отклонён, текущая попытка сохранена")
                    return
                case .requireNewWindow:
                    // A different transcript must never inherit the old SAS or its confirmation.
                    // Clear only volatile state. Neither the Keychain nor the OS bond is touched.
                    peripheral.respond(to: request, withResult: .requestNotSupported)
                    clearEnrollmentSession()
                    diagnostic("C4: Natro сменил попытку, прежний код аннулирован")
                    session.onEvent(.failed(reason: "Natro начал другую попытку. Начните привязку заново здесь, затем в Natro. Сверьте новый код."))
                    return
                case .repeatResponse:
                    break
                }
                pendingEnrollmentResponse = PendingEnrollmentResponse(
                    generation: generation,
                    deadlineUptimeNanoseconds: session.deadlineUptimeNanoseconds,
                    centralID: centralID,
                    data: existing.response
                )
                peripheral.respond(to: request, withResult: .success)
                return
            }
            do {
                let exchange = try HelperEnrollmentV1.makeEnrollmentExchange(
                    hello: hello,
                    helperInstallationID: installationID,
                    helperPrivateKey: session.helperPrivateKey,
                    helperNonce: session.helperNonce
                )
                session.centralID = centralID
                session.exchange = exchange
                enrollmentSession = session
                pendingEnrollmentResponse = PendingEnrollmentResponse(
                    generation: generation,
                    deadlineUptimeNanoseconds: session.deadlineUptimeNanoseconds,
                    centralID: centralID,
                    data: exchange.response
                )
                peripheral.respond(to: request, withResult: .success)
                session.onEvent(.sasReady(code: exchange.sas, expiresAt: session.expiresAt))
            } catch {
                enrollmentSession = session
                peripheral.respond(to: request, withResult: .unlikelyError)
            }
        }

        private func handleRoutineHello(
            _ hello: HelperEnrollmentV1.Hello,
            centralID: UUID,
            peripheral: CBPeripheralManager,
            request: CBATTRequest,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            tracePreHello("routine HELLO received")
            guard enrollmentSession == nil else {
                tracePreHello("routine HELLO rejected: enrollment active")
                peripheral.respond(to: request, withResult: .requestNotSupported)
                return
            }
            // Check before consulting routineSession, which is nil after CONFIRM.
            if let proof = preauthenticatedCentral,
               RoutineHelloDecision.mustKeepConfirmation(
                   now: Self.monotonicNow(), deadline: proof.deadlineUptimeNanoseconds,
                   sameGeneration: proof.generation == generation,
                   otherCentral: proof.centralID != centralID,
                   sameInstallation: proof.androidInstallationID == hello.androidInstallationID,
                   ackRead: proof.didReadAuthenticatedC4Ack, encryptedHRead: proof.didReadEncryptedH
               ) {
                tracePreHello("C4 exchange busy")
                peripheral.respond(to: request, withResult: .requestNotSupported)
                return
            }
            let binding: HelperEnrollmentV1.Binding
            let bindingSource: RoutineSession.BindingSource
            if let pending = pendingEnrollmentBinding,
               pending.binding.androidInstallationID == hello.androidInstallationID {
                binding = pending.binding
                bindingSource = .pending(transactionID: pending.transactionID)
            } else if let active = enrollmentBinding,
                      active.androidInstallationID == hello.androidInstallationID {
                binding = active
                bindingSource = .active
            } else {
                tracePreHello("routine HELLO rejected: binding absent or different")
                peripheral.respond(to: request, withResult: .requestNotSupported)
                return
            }
            let now = Self.monotonicNow()
            if let existing = routineSession, now < existing.deadlineUptimeNanoseconds {
                switch RoutineHelloDecision.decide(
                    sameGeneration: existing.generation == generation,
                    sameCentral: existing.centralID == centralID,
                    sameInstallation: existing.exchange.hello.androidInstallationID == hello.androidInstallationID,
                    sameHello: existing.exchange.hello == hello,
                    proofRead: existing.proofRead,
                    protectedExchange: preauthenticatedCentral != nil || controlSubscriberID != nil
                ) {
                case .reject:
                    tracePreHello("routine HELLO rejected: conflicting exchange")
                    peripheral.respond(to: request, withResult: .requestNotSupported)
                    return
                case .replay:
                    pendingEnrollmentResponse = PendingEnrollmentResponse(
                        generation: generation,
                        deadlineUptimeNanoseconds: existing.deadlineUptimeNanoseconds,
                        centralID: centralID,
                        data: existing.exchange.response
                    )
                    tracePreHello("routine response replayed")
                    peripheral.respond(to: request, withResult: .success)
                    return
                case .replace:
                    // Keep the current session until rate limiting and construction have
                    // succeeded. A new token also invalidates the previous expiry task.
                    tracePreHello("routine HELLO after unconfirmed proof")
                }
            }
            guard lastRoutineHelloUptimeNanoseconds.map({ now >= $0 &+ 1_000_000_000 }) ?? true else {
                tracePreHello("routine HELLO rejected: rate limited")
                peripheral.respond(to: request, withResult: .requestNotSupported)
                return
            }
            do {
                let exchange = try HelperEnrollmentV1.makeRoutineExchange(
                    hello: hello,
                    helperInstallationID: installationID,
                    longTermKey: binding.longTermKey,
                    helperNonce: HelperEnrollmentV1.randomNonce()
                )
                let deadline = Self.monotonicDeadline(after: 20)
                let token = UUID()
                lastRoutineHelloUptimeNanoseconds = now
                preauthenticatedCentral = nil
                routineSession = RoutineSession(
                    token: token,
                    generation: generation,
                    deadlineUptimeNanoseconds: deadline,
                    centralID: centralID,
                    exchange: exchange,
                    bindingSource: bindingSource
                )
                diagnostic("принят routine HELLO; проверяем сохранённую привязку")
                pendingEnrollmentResponse = PendingEnrollmentResponse(
                    generation: generation,
                    deadlineUptimeNanoseconds: deadline,
                    centralID: centralID,
                    data: exchange.response
                )
                peripheral.respond(to: request, withResult: .success)
                queue.asyncAfter(
                    deadline: DispatchTime(uptimeNanoseconds: deadline)
                ) { [weak self] in
                    guard let self, let current = self.routineSession,
                          current.token == token,
                          current.generation == generation else { return }
                    self.routineSession = nil
                    defer { self.revisitIdlePublication() }
                    if self.pendingEnrollmentResponse?.generation == generation,
                       self.pendingEnrollmentResponse?.centralID == centralID {
                        self.pendingEnrollmentResponse = nil
                    }
                }
            } catch {
                tracePreHello("routine exchange failed")
                peripheral.respond(to: request, withResult: .unlikelyError)
            }
        }

        private func handleEnrollmentConfirm(
            _ confirm: HelperEnrollmentV1.Confirm,
            centralID: UUID,
            peripheral: CBPeripheralManager,
            request: CBATTRequest,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            guard var session = enrollmentSession,
                  session.generation == generation,
                  Self.monotonicNow() < session.deadlineUptimeNanoseconds,
                  session.centralID == centralID,
                  let exchange = session.exchange,
                  HelperEnrollmentV1.validateEnrollmentConfirm(confirm, exchange: exchange) else {
                peripheral.respond(to: request, withResult: .requestNotSupported)
                return
            }
            if let existing = session.acceptedConfirm, existing != confirm {
                peripheral.respond(to: request, withResult: .requestNotSupported)
                return
            }
            session.acceptedConfirm = confirm
            enrollmentSession = session
            diagnostic("получено подтверждение SAS от Natro")
            pendingEnrollmentResponse = PendingEnrollmentResponse(
                generation: generation,
                deadlineUptimeNanoseconds: session.deadlineUptimeNanoseconds,
                centralID: centralID,
                data: HelperEnrollmentV1.makeEnrollmentWaitingSAS(
                    exchange: exchange,
                    confirm: confirm,
                    helperInstallationID: installationID
                )
            )
            peripheral.respond(to: request, withResult: .success)
            completeEnrollmentPreauthenticationIfReady()
        }

        private func completeEnrollmentPreauthenticationIfReady() {
            guard let session = enrollmentSession,
                  session.localSASConfirmed,
                  let exchange = session.exchange,
                  let acceptedConfirm = session.acceptedConfirm,
                  let centralID = session.centralID,
                  Self.monotonicNow() < session.deadlineUptimeNanoseconds else { return }
            if preauthenticatedCentral?.token != session.token {
                preauthenticatedCentral = PreauthenticatedCentral(
                    token: session.token,
                    generation: session.generation,
                    centralID: centralID,
                    androidInstallationID: exchange.hello.androidInstallationID,
                    source: .enrollment,
                    deadlineUptimeNanoseconds: session.deadlineUptimeNanoseconds
                )
                armPreauthenticationExpiry(
                    token: session.token,
                    centralID: centralID,
                    deadlineUptimeNanoseconds: session.deadlineUptimeNanoseconds
                )
                diagnostic("обе стороны подтвердили SAS; открыт ограниченный pre-auth этап")
            }
            pendingEnrollmentResponse = PendingEnrollmentResponse(
                generation: session.generation,
                deadlineUptimeNanoseconds: session.deadlineUptimeNanoseconds,
                centralID: centralID,
                data: HelperEnrollmentV1.makeEnrollmentAck(
                    exchange: exchange,
                    confirm: acceptedConfirm,
                    helperInstallationID: installationID
                )
            )
        }

        private func handleEnrollmentCommit(
            _ commit: HelperEnrollmentV1.Confirm,
            centralID: UUID,
            peripheral: CBPeripheralManager,
            request: CBATTRequest,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            if let completed = completedEnrollmentCommit,
               completed.generation == generation,
               completed.centralID == centralID,
               Self.monotonicNow() < completed.deadlineUptimeNanoseconds,
               completed.commit == commit.encoded {
                peripheral.respond(to: request, withResult: .success)
                return
            }
            guard let session = enrollmentSession,
                  session.generation == generation,
                  Self.monotonicNow() < session.deadlineUptimeNanoseconds,
                  session.centralID == centralID,
                  let exchange = session.exchange,
                  let acceptedConfirm = session.acceptedConfirm,
                  let preauthenticated = preauthenticatedCentral,
                  preauthenticated.token == session.token,
                  preauthenticated.generation == generation,
                  preauthenticated.centralID == centralID,
                  preauthenticated.androidInstallationID ==
                    exchange.hello.androidInstallationID,
                  preauthenticated.source == .enrollment,
                  preauthenticated.didReadAuthenticatedC4Ack,
                  preauthenticated.didReadEncryptedH,
                  HelperEnrollmentV1.validateEnrollmentCommit(
                    commit,
                    exchange: exchange,
                    acceptedConfirm: acceptedConfirm
                  ) else {
                peripheral.respond(to: request, withResult: .requestNotSupported)
                return
            }
            let binding = HelperEnrollmentV1.Binding(
                androidInstallationID: exchange.hello.androidInstallationID,
                longTermKey: exchange.longTermKey
            )
            do {
                let transactionID = HelperEnrollmentV1.enrollmentTransactionID(
                    exchange: exchange,
                    acceptedConfirm: acceptedConfirm,
                    commit: commit
                )
                // Stage a crash-safe dual-key WAL. The prior active binding is retained. Android
                // durably stages the same pending key before COMMIT and reconciles by routine C4
                // auth; only that authenticated routine confirmation promotes pending -> active.
                let state = try enrollmentStore.stagePending(
                    binding,
                    transactionID: transactionID
                )
                enrollmentBinding = state.active
                pendingEnrollmentBinding = state.pending
                let ack = HelperEnrollmentV1.makeEnrollmentCommitAck(
                    exchange: exchange,
                    acceptedConfirm: acceptedConfirm,
                    commit: commit,
                    helperInstallationID: installationID
                )
                pendingEnrollmentResponse = PendingEnrollmentResponse(
                    generation: generation,
                    deadlineUptimeNanoseconds: session.deadlineUptimeNanoseconds,
                    centralID: centralID,
                    data: ack
                )
                completedEnrollmentCommit = CompletedEnrollmentCommit(
                    generation: generation,
                    deadlineUptimeNanoseconds: session.deadlineUptimeNanoseconds,
                    centralID: centralID,
                    commit: commit.encoded
                )
                enrollmentSession = nil
                routineSession = nil
                pendingPromotionEvent = session.onEvent
                peripheral.respond(to: request, withResult: .success)
                diagnostic("новая привязка записана в crash-safe pending состояние")
                session.onEvent(.commitStaged)
            } catch {
                peripheral.respond(to: request, withResult: .unlikelyError)
                session.onEvent(.failed(reason: "Не удалось безопасно сохранить привязку"))
                clearEnrollmentSession()
            }
        }

        private func handleRoutineConfirm(
            _ confirm: HelperEnrollmentV1.Confirm,
            centralID: UUID,
            peripheral: CBPeripheralManager,
            request: CBATTRequest,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            guard let session = routineSession,
                  session.generation == generation,
                  Self.monotonicNow() < session.deadlineUptimeNanoseconds,
                  session.centralID == centralID,
                  HelperEnrollmentV1.validateRoutineConfirm(
                    confirm,
                    exchange: session.exchange
                  ) else {
                peripheral.respond(to: request, withResult: .requestNotSupported)
                return
            }
            preauthenticatedCentral = PreauthenticatedCentral(
                token: session.token,
                generation: generation,
                centralID: centralID,
                androidInstallationID: session.exchange.hello.androidInstallationID,
                source: .routine,
                deadlineUptimeNanoseconds: session.deadlineUptimeNanoseconds,
                routineBindingSource: session.bindingSource,
                didReadEncryptedH: false,
                permitsControl: false
            )
            diagnostic("routine proof принят; ждём encrypted H и CONTROL подписку")
            armPreauthenticationExpiry(
                token: session.token,
                centralID: centralID,
                deadlineUptimeNanoseconds: session.deadlineUptimeNanoseconds
            )
            pendingEnrollmentResponse = PendingEnrollmentResponse(
                generation: generation,
                deadlineUptimeNanoseconds: session.deadlineUptimeNanoseconds,
                centralID: centralID,
                data: HelperEnrollmentV1.makeRoutineAck(
                    exchange: session.exchange,
                    confirm: confirm,
                    helperInstallationID: installationID
                )
            )
            routineSession = nil
            peripheral.respond(to: request, withResult: .success)
        }

        private func clearEnrollmentSession() {
            defer { revisitIdlePublication() }
            enrollmentSession = nil
            routineSession = nil
            pendingEnrollmentResponse = nil
            completedEnrollmentCommit = nil
            pendingPromotionEvent = nil
            preauthenticatedCentral = nil
        }

        private static func monotonicNow() -> UInt64 {
            DispatchTime.now().uptimeNanoseconds
        }

        private static func monotonicDeadline(after seconds: TimeInterval) -> UInt64 {
            monotonicNow() &+ UInt64(seconds * 1_000_000_000)
        }

        private func armPreauthenticationExpiry(
            token: UUID,
            centralID: UUID,
            deadlineUptimeNanoseconds: UInt64
        ) {
            queue.asyncAfter(
                deadline: DispatchTime(uptimeNanoseconds: deadlineUptimeNanoseconds)
            ) { [weak self] in
                guard let self, let preauthenticated = self.preauthenticatedCentral,
                      preauthenticated.token == token,
                      preauthenticated.centralID == centralID,
                      self.controlSubscriberID != centralID else { return }
                self.preauthenticatedCentral = nil
                defer { self.revisitIdlePublication() }
                if self.pendingEnrollmentResponse?.centralID == centralID {
                    self.pendingEnrollmentResponse = nil
                }
            }
        }

        private func startOnQueue(
            generation: BleRoleSwitchPolicy.Sequence,
            restoration: RestorationDisposition
        ) {
            guard manager == nil else {
                if self.generation == generation { return }
                fail("second CBPeripheralManager owner denied", generation: generation)
                return
            }
            if let stale = enrollmentSession {
                stale.onEvent(.failed(reason: "Поколение BLE изменилось; привязка отменена"))
            }
            clearEnrollmentSession()
            self.generation = generation
            self.cancelPublicationWork()
            self.didPublishCurrentService = false
            self.preHelloDiagnostics = 0
            self.restorationDisposition = restoration
            self.restorationCallbackObserved = false
            self.restorationObservationToken = nil
            self.restorationWasExactV2 = false
            self.restorationWasLegacy = false
            self.pendingRestoredTopology = nil
            self.servicePublicationIssued = false
            self.liveZeroControlEpoch = nil
            self.liveZeroObservationSettled = false
            self.readyEmittedGeneration = nil
            self.operationalEmittedGeneration = nil
            self.managerStartupTimerToken = nil
            self.publicationTimerToken = nil
            self.currentTelemetry = nil
            self.pendingTelemetry = nil
            self.pendingControlNotification = nil
            self.lastAcceptedControlNotification = nil
            self.inboundCloseIntent = nil
            self.controlSubscriberID = nil
            self.telemetrySubscribers.removeAll(keepingCapacity: false)
            self.carRemoteSubscribers.removeAll(keepingCapacity: false)
            self.pendingCarRemoteFrames.removeAll(keepingCapacity: false)
            self.expectedControlUnsubscribeID = nil
            self.exactControlUnsubscribeObserved = false
            self.earlyControlUnsubscribeID = nil
            self.earlyControlUnsubscribeEpoch = nil
            // No ATT ingress until the service and advertising are both confirmed.
            self.acceptingIngress = false
            self.lifecycle = .waitingForRadio(generation: generation)
            diagnostic("создан Peripheral-владелец; ожидаем состояние Bluetooth и восстановление")
            let options: [String: Any] = [
                CBPeripheralManagerOptionRestoreIdentifierKey: configuration.restorationIdentifier,
                CBPeripheralManagerOptionShowPowerAlertKey: true
            ]
            manager = CBPeripheralManager(delegate: self, queue: queue, options: options)
            armManagerStartupWatchdog(generation: generation)
        }

        private func publishFreshService(on manager: CBPeripheralManager) {
            guard !servicePublicationIssued else { return }
            servicePublicationIssued = true
            diagnostic("публикуем F201: H, CONTROL, telemetry, enrollment и C5")
            let proof = CBMutableCharacteristic(
                type: HelperPeripheralRoute.peerProofUUID,
                properties: [.read],
                value: nil,
                permissions: [.readEncryptionRequired]
            )
            let control = CBMutableCharacteristic(
                type: HelperPeripheralRoute.controlUUID,
                properties: [.write, .indicate],
                value: nil,
                permissions: [.writeEncryptionRequired]
            )
            let telemetry = CBMutableCharacteristic(
                type: HelperPeripheralRoute.telemetryUUID,
                properties: [.read, .notify],
                value: nil,
                permissions: [.readEncryptionRequired]
            )
            let enrollment = CBMutableCharacteristic(
                type: HelperPeripheralRoute.enrollmentUUID,
                properties: [.read, .write],
                value: nil,
                permissions: [.readable, .writeable]
            )
            let carRemote = CBMutableCharacteristic(
                type: HelperPeripheralRoute.carRemoteUUID,
                // C5 is an optional high-volume catalog/state channel.  Android 9 must not wait
                // for a response callback which the ECARX stack can lose; encryption and the
                // authenticated CONTROL owner remain mandatory in didReceiveWrite.
                properties: [.write, .writeWithoutResponse, .indicate],
                value: nil,
                permissions: [.writeEncryptionRequired]
            )
            let service = CBMutableService(type: HelperPeripheralRoute.serviceUUID, primary: true)
            service.characteristics = [proof, control, telemetry, enrollment, carRemote]
            self.service = service
            self.peerProofCharacteristic = proof
            self.controlCharacteristic = control
            self.telemetryCharacteristic = telemetry
            self.enrollmentCharacteristic = enrollment
            self.carRemoteCharacteristic = carRemote
            if let generation { lifecycle = .publishing(generation: generation) }
            manager.removeAllServices()
            manager.add(service)
            armPublicationWatchdog(
                generation: generation,
                reason: "Core Bluetooth did not confirm F201 service publication"
            )
        }

        private func startUUIDOnlyAdvertisement(on manager: CBPeripheralManager) {
            guard case .resumeSelectedRoute = restorationDisposition else { return }
            if manager.isAdvertising {
                if let generation { completeAdvertising(on: manager, generation: generation) }
                return
            }
            if let generation { lifecycle = .advertising(generation: generation) }
            diagnostic("запускаем рекламу F201 без имени и идентификаторов устройства")
            // F201 is the only protocol identity placed in the advertisement. Do not add a local
            // name, manufacturer alias, Route-B UUID, or address-derived token: iOS may rotate its
            // BLE address and identity is proven later by encrypted H/CONTROL ownership.
            manager.startAdvertising([
                CBAdvertisementDataServiceUUIDsKey: [HelperPeripheralRoute.serviceUUID]
            ])
            armPublicationWatchdog(
                generation: generation,
                reason: "Core Bluetooth did not confirm F201 advertising"
            )
        }

        // didAdd and didStartAdvertising can arrive in either order during radio recovery.
        // A resumed advertisement alone never establishes a peer or a published database.
        private func completeAdvertising(on peripheral: CBPeripheralManager,
                                         generation: BleRoleSwitchPolicy.Sequence) {
            guard peripheral === manager, self.generation == generation, peripheral.state == .poweredOn,
                  restorationDisposition == .resumeSelectedRoute, peerReleaseToken == nil,
                  didPublishCurrentService, service != nil, restorationObservationToken == nil else { return }
            switch lifecycle {
            case .publishing, .advertising, .active, .awaitingControlSubscription: break
            default: return
            }
            publicationTimerToken = nil
            acceptingIngress = true
            lifecycle = controlSubscriberID == nil
                ? .awaitingControlSubscription(generation: generation) : .active(generation: generation)
            emitOperationalOnce(generation: generation)
            if controlSubscriberID != nil {
                diagnostic("реклама F201 подтверждена, CONTROL восстановлен")
                emitReadyOnce(generation: generation)
            } else {
                diagnostic("реклама F201 подтверждена; ждём аутентифицированную CONTROL подписку")
            }
        }

        private func bindRestoredService(from dictionary: [String: Any]) -> RestoredTopology {
            guard let services = dictionary[CBPeripheralManagerRestoredStateServicesKey]
                    as? [CBMutableService], !services.isEmpty else {
                return .empty
            }
            if services.contains(where: { $0.uuid == HelperPeripheralRoute.legacyF04ServiceUUID }) {
                return .legacyF04
            }
            guard services.count == 1,
                  let restored = services.first,
                  restored.uuid == HelperPeripheralRoute.serviceUUID else {
                diagnostic("F201 restore rejected: service-set")
                return .incompatibleUnprovable
            }
            let characteristics = restored.characteristics ?? []
            let carRemoteCount = characteristics.filter({
                $0.uuid == HelperPeripheralRoute.carRemoteUUID
            }).count
            guard (characteristics.count == 4 || characteristics.count == 5),
                  let proof = characteristics.first(where: {
                      $0.uuid == HelperPeripheralRoute.peerProofUUID
                  })
                    as? CBMutableCharacteristic,
                  let control = characteristics.first(where: {
                      $0.uuid == HelperPeripheralRoute.controlUUID
                  })
                    as? CBMutableCharacteristic,
                  let telemetry = characteristics.first(where: {
                      $0.uuid == HelperPeripheralRoute.telemetryUUID
                  })
                    as? CBMutableCharacteristic,
                  let enrollment = characteristics.first(where: {
                      $0.uuid == HelperPeripheralRoute.enrollmentUUID
                  })
                    as? CBMutableCharacteristic,
                  characteristics.filter({
                      $0.uuid == HelperPeripheralRoute.peerProofUUID
                  }).count == 1,
                  characteristics.filter({
                      $0.uuid == HelperPeripheralRoute.controlUUID
                  }).count == 1,
                  characteristics.filter({
                      $0.uuid == HelperPeripheralRoute.telemetryUUID
                  }).count == 1,
                  characteristics.filter({
                      $0.uuid == HelperPeripheralRoute.enrollmentUUID
                  }).count == 1,
                  carRemoteCount <= 1,
                  characteristics.count == 4 + carRemoteCount else {
                diagnostic("F201 restore rejected: characteristic-set")
                return .incompatibleUnprovable
            }
            let carRemote = characteristics.first(where: {
                $0.uuid == HelperPeripheralRoute.carRemoteUUID
            }) as? CBMutableCharacteristic
            guard proof.properties == [.read],
                  proof.permissions == [.readEncryptionRequired],
                  control.properties == [.write, .indicate],
                  control.permissions == [.writeEncryptionRequired],
                  telemetry.properties == [.read, .notify],
                  telemetry.permissions == [.readEncryptionRequired],
                  enrollment.properties == [.read, .write],
                  enrollment.permissions == [.readable, .writeable] else {
                diagnostic("F201 restore rejected: permissions")
                return .incompatibleUnprovable
            }
            if let carRemote {
                let validProperties = carRemote.properties == [
                    .write, .writeWithoutResponse, .indicate
                ] || carRemote.properties == [
                    .write, .writeWithoutResponse, .notify
                ]
                guard validProperties,
                      carRemote.permissions == [.writeEncryptionRequired] else {
                    diagnostic("F201 restore rejected: C5-properties")
                    return .incompatibleUnprovable
                }
            }
            let restoredControlIDs = Set(
                (control.subscribedCentrals ?? []).map(\.identifier)
            )
            let restoredTelemetryIDs = Set(
                (telemetry.subscribedCentrals ?? []).map(\.identifier)
            )
            let restoredCarRemoteIDs = Set(
                (carRemote?.subscribedCentrals ?? []).map(\.identifier)
            )
            guard restoredControlIDs.count <= 1,
                  restoredTelemetryIDs.isSubset(of: restoredControlIDs),
                  restoredCarRemoteIDs.isSubset(of: restoredControlIDs) else {
                if let generation {
                    fail(
                        "restored telemetry owner lacks one exact control subscription",
                        generation: generation
                    )
                }
                diagnostic("F201 restore rejected: subscriber-set")
                return .incompatibleUnprovable
            }
            service = restored
            peerProofCharacteristic = proof
            controlCharacteristic = control
            telemetryCharacteristic = telemetry
            enrollmentCharacteristic = enrollment
            carRemoteCharacteristic = carRemote
            controlSubscriberID = restoredControlIDs.first
            telemetrySubscribers = restoredTelemetryIDs
            carRemoteSubscribers = restoredCarRemoteIDs
            if let restoredOwner = controlSubscriberID {
                guard let binding = enrollmentBinding, let generation else {
                    diagnostic("F201 restore rejected: owner-binding")
                    return .incompatibleUnprovable
                }
                // Core Bluetooth restoration returned the exact encrypted v51 CONTROL CCCD from
                // the previous process. A durable binding plus that live restored owner is the
                // only case allowed to reconstruct preauth without a fresh C4 round trip.
                preauthenticatedCentral = PreauthenticatedCentral(
                    token: UUID(),
                    generation: generation,
                    centralID: restoredOwner,
                    androidInstallationID: binding.androidInstallationID,
                    source: .restored,
                    deadlineUptimeNanoseconds: UInt64.max,
                    didReadAuthenticatedC4Ack: true,
                    didReadEncryptedH: true,
                    permitsControl: true
                )
            }
            servicePublicationIssued = true
            restorationWasExactV2 = true
            didPublishCurrentService = true
            return carRemote == nil ? .exactV52 : .exactV2
        }

        private var restorationDrainEpoch: BleRoleSwitchPolicy.Sequence? {
            if case let .drainInactiveRoute(epoch) = restorationDisposition { return epoch }
            if case let .drainLocalOnlyRestore(epoch) = restorationDisposition { return epoch }
            if case let .drainLegacyMigration(epoch) = restorationDisposition { return epoch }
            return nil
        }

        private var permitsEmptyLocalOnlyDrain: Bool {
            if case .drainLocalOnlyRestore = restorationDisposition { return true }
            if case .drainLegacyMigration = restorationDisposition { return true }
            return false
        }

        private var permitsLegacyMigrationDrain: Bool {
            if case .drainLegacyMigration = restorationDisposition { return true }
            return false
        }

        /// A new Helper process owns no still-executable local manager. When Route A restores its
        /// own namespace, an incompatible service can be stopped, removed and fenced as one
        /// local-only drain. Explicit role switches and Route B remain fail-closed.
        private var permitsUnprovableLocalOnlyDrain: Bool {
            if case .drainLocalOnlyRestore = restorationDisposition { return true }
            return false
        }

        private func beginRestorationMigrationDrain(
            on peripheral: CBPeripheralManager,
            topology: RestoredTopology
        ) {
            guard restorationObservationToken == nil, let generation else { return }
            guard peripheral.state == .poweredOn else {
                pendingRestoredTopology = topology
                lifecycle = .waitingForRadio(generation: generation)
                return
            }
            pendingRestoredTopology = nil
            let exactV2 = topology == .exactV2 || topology == .exactV52
            let legacyF04 = topology == .legacyF04
            let emptyLocalOnly = topology == .empty && permitsEmptyLocalOnlyDrain
            let legacyLocalOnly = !exactV2 && topology != .empty && permitsLegacyMigrationDrain
            let unprovableLocalOnly = !exactV2
                && topology != .empty
                && permitsUnprovableLocalOnlyDrain
            restorationWasExactV2 = exactV2
            restorationWasLegacy = legacyF04
            lifecycle = .migrationDrain(
                generation: generation,
                legacyUnprovable: !exactV2
            )
            acceptingIngress = false
            peripheral.stopAdvertising()
            peripheral.removeAllServices()
            service = nil
            peerProofCharacteristic = nil
            controlCharacteristic = nil
            telemetryCharacteristic = nil
            enrollmentCharacteristic = nil
            carRemoteCharacteristic = nil
            carRemoteSubscribers.removeAll(keepingCapacity: false)
            pendingCarRemoteFrames.removeAll(keepingCapacity: false)
            pendingControlNotification = nil
            servicePublicationIssued = false
            invalidatePublication("restoration")

            if !exactV2 && !emptyLocalOnly && !unprovableLocalOnly {
                observer?.helperPeripheralRoute(
                    self,
                    didEncounterUnprovableMigration: restorationDrainEpoch,
                    legacyF04: legacyF04,
                    generation: generation
                )
            }

            let token = UUID()
            restorationObservationToken = token
            queue.asyncAfter(deadline: .now() + Self.restorationObservationGrace) {
                [weak self, weak peripheral] in
                guard let self, let peripheral,
                      self.manager === peripheral,
                      self.generation == generation,
                      self.restorationObservationToken == token else {
                    return
                }
                self.restorationObservationToken = nil

                // Only a byte-exact restored F201 service with no control CCCD before and after
                // stop/remove earns NO_ESTABLISHED_V2_OWNER. Legacy F04 never earns this proof.
                if exactV2 {
                    guard self.controlSubscriberID == nil,
                          self.telemetrySubscribers.isEmpty else {
                        self.fail(
                            "restored v2 owner changed during the observation grace",
                            generation: generation
                        )
                        return
                    }
                    if let epoch = self.restorationDrainEpoch {
                        self.observer?.helperPeripheralRoute(
                            self,
                            didFreezeWithoutRemoteOwner: epoch,
                            generation: generation
                        )
                    }
                }

                if emptyLocalOnly, let epoch = self.restorationDrainEpoch {
                    self.observer?.helperPeripheralRoute(
                        self,
                        didFreezeWithoutRemoteOwner: epoch,
                        generation: generation
                    )
                }

                if legacyLocalOnly, let epoch = self.restorationDrainEpoch {
                    self.observer?.helperPeripheralRoute(
                        self,
                        didFreezeWithoutRemoteOwner: epoch,
                        generation: generation
                    )
                }


                // The restored local namespace has been stopped and removed for the full grace
                // interval. Continue Route-A recovery automatically instead of parking the UI on
                // ingressFreezeFailed until the user presses Retry.
                if unprovableLocalOnly, let epoch = self.restorationDrainEpoch {
                    self.observer?.helperPeripheralRoute(
                        self,
                        didFreezeWithoutRemoteOwner: epoch,
                        generation: generation
                    )
                }

                if let epoch = self.restorationDrainEpoch {
                    self.releaseAllOwners(epoch: epoch, generation: generation)
                } else if peripheral.state == .poweredOn {
                    // Same-topology recovery is allowed only after the migration settle turn.
                    self.publishFreshService(on: peripheral)
                } else {
                    self.lifecycle = .waitingForRadio(generation: generation)
                }
            }
        }

        private func freezeRestoredOwnerForDrain(
            on peripheral: CBPeripheralManager,
            epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            guard peripheral.state == .poweredOn else {
                pendingRestoredTopology = .exactV2
                lifecycle = .waitingForRadio(generation: generation)
                return
            }
            if case .freezing(let frozenEpoch, let frozenGeneration) = lifecycle,
               frozenEpoch == epoch, frozenGeneration == generation {
                return
            }
            guard controlSubscriberID != nil else {
                beginRestorationMigrationDrain(on: peripheral, topology: .exactV2)
                return
            }
            acceptingIngress = false
            peripheral.stopAdvertising()
            lifecycle = .freezing(epoch: epoch, generation: generation)
            observer?.helperPeripheralRoute(self, didFreeze: epoch, generation: generation)
        }

        /// Keep only the local F201 database following an ordinary authenticated disconnect.
        /// A restored owner, role change or pending enrollment still takes the full release path.
        private func settleVerifiedDisconnect(
            on peripheral: CBPeripheralManager, central: CBCentral, characteristic: CBCharacteristic,
            generation: BleRoleSwitchPolicy.Sequence
        ) -> Bool {
            guard lifecycle == .active(generation: generation), acceptingIngress,
                  readyEmittedGeneration == generation, operationalEmittedGeneration == generation,
                  restorationDisposition == .resumeSelectedRoute, restorationObservationToken == nil,
                  peerReleaseToken == nil, expectedControlUnsubscribeID == nil,
                  peripheral.state == .poweredOn, peripheral.isAdvertising, didPublishCurrentService,
                  let service, let control = controlCharacteristic, characteristic === control,
                  let telemetry = telemetryCharacteristic, let remote = carRemoteCharacteristic,
                  let proof = preauthenticatedCentral, proof.source == .routine,
                  proof.centralID == central.identifier, proof.generation == generation,
                  proof.didReadAuthenticatedC4Ack, proof.didReadEncryptedH, proof.permitsControl,
                  enrollmentBinding?.androidInstallationID == proof.androidInstallationID,
                  pendingEnrollmentBinding == nil, pendingPromotionEvent == nil, enrollmentSession == nil,
                  routineSession == nil, inboundCloseIntent == nil, pendingControlNotification == nil,
                  telemetrySubscribers.allSatisfy({ $0 == central.identifier }),
                  carRemoteSubscribers.allSatisfy({ $0 == central.identifier }) else { return false }

            // Revoke the peer first. Do not discard any pending CCCD evidence.
            acceptingIngress = false
            controlSubscriberID = nil
            clearEnrollmentSession()
            currentTelemetry = nil
            pendingTelemetry = nil
            pendingCarRemoteFrames.removeAll(keepingCapacity: false)
            lastAcceptedControlNotification = nil
            preHelloDiagnostics = 0
            let token = UUID()
            peerReleaseToken = token
            observer?.helperPeripheralRoute(self, didEndPeerSession: generation)
            diagnostic("CONTROL отключён, доступ отозван, проверяем остаточные подписки")

            queue.asyncAfter(deadline: .now() + Self.restorationObservationGrace) {
                [weak self, weak peripheral] in
                guard let self, let peripheral, self.peerReleaseToken == token,
                      self.manager === peripheral, self.generation == generation,
                      self.lifecycle == .active(generation: generation) else { return }
                let verified = self.readyEmittedGeneration == generation
                    && self.enrollmentBinding?.androidInstallationID == proof.androidInstallationID
                let published = self.didPublishCurrentService && self.service === service
                    && peripheral.state == .poweredOn && peripheral.isAdvertising
                let transitioning = self.restorationDisposition != .resumeSelectedRoute
                    || self.expectedControlUnsubscribeID != nil || self.inboundCloseIntent != nil
                    || self.enrollmentSession != nil || self.pendingEnrollmentBinding != nil
                    || self.routineSession != nil || self.preauthenticatedCentral != nil
                let tracked = self.controlSubscriberID != nil || !self.telemetrySubscribers.isEmpty
                    || !self.carRemoteSubscribers.isEmpty
                let live = [control, telemetry, remote].contains { !($0.subscribedCentrals ?? []).isEmpty }
                guard HelperPublicationRecovery.canRetain(
                    verifiedSession: verified, published: published, transitioning: transitioning,
                    trackedSubscribers: tracked, liveSubscribers: live
                ) else {
                    self.abandonPeerRetention(generation: generation)
                    return
                }
                self.peerReleaseToken = nil
                self.readyEmittedGeneration = nil
                self.operationalEmittedGeneration = nil
                self.lifecycle = .awaitingControlSubscription(generation: generation)
                self.acceptingIngress = true
                self.diagnostic("F201 сохранён без подписчиков, необходимы новые C4, H и CONTROL")
                self.emitOperationalOnce(generation: generation)
            }
            return true
        }

        private func abandonPeerRetention(generation: BleRoleSwitchPolicy.Sequence) {
            peerReleaseToken = nil
            diagnostic("F201 не сохранён, требуется полное освобождение BLE-владельца")
            beginLiveZeroControlObservation(epoch: nil, generation: generation)
            observer?.helperPeripheralRoute(self, didLoseExactLink: generation)
        }

        /// A real control unsubscribe proves that the live v2 ATT owner disappeared, but Core
        /// Bluetooth can deliver the telemetry unsubscribe one callback later. Reclaim the
        /// service and observe one bounded settle window. Recovery always releases the old manager
        /// and lets the top-level same-role reducer allocate a fresh generation.
        private func beginLiveZeroControlObservation(
            epoch: BleRoleSwitchPolicy.Sequence?,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            guard self.generation == generation,
                  restorationObservationToken == nil,
                  let peripheral = manager else { return }
            liveZeroControlEpoch = epoch
            liveZeroObservationSettled = false
            lifecycle = .migrationDrain(generation: generation, legacyUnprovable: false)
            acceptingIngress = false
            peripheral.stopAdvertising()
            peripheral.removeAllServices()
            service = nil
            peerProofCharacteristic = nil
            controlCharacteristic = nil
            telemetryCharacteristic = nil
            enrollmentCharacteristic = nil
            carRemoteCharacteristic = nil
            carRemoteSubscribers.removeAll(keepingCapacity: false)
            pendingCarRemoteFrames.removeAll(keepingCapacity: false)
            pendingControlNotification = nil
            servicePublicationIssued = false
            invalidatePublication("owner_loss")

            let token = UUID()
            restorationObservationToken = token
            queue.asyncAfter(deadline: .now() + Self.restorationObservationGrace) {
                [weak self, weak peripheral] in
                guard let self, let peripheral,
                      self.manager === peripheral,
                      self.generation == generation,
                      self.restorationObservationToken == token else { return }
                self.restorationObservationToken = nil
                guard self.controlSubscriberID == nil else {
                    self.fail(
                        "v2 control owner reappeared during bounded teardown",
                        generation: generation
                    )
                    return
                }
                // The bounded turn proves that no new control owner was adopted. Releasing this
                // manager below invalidates any telemetry CCCD whose unsubscribe callback vanished.
                self.liveZeroObservationSettled = true
                self.finishLiveZeroControlObservationIfReady(
                    on: peripheral,
                    generation: generation
                )
            }
        }

        private func finishLiveZeroControlObservationIfReady(
            on _: CBPeripheralManager,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            guard liveZeroObservationSettled,
                  controlSubscriberID == nil else { return }
            if let epoch = liveZeroControlEpoch {
                // This observation began after the exact control owner disappeared. Releasing the
                // manager is the authoritative local owner-zero boundary even if Core Bluetooth
                // omits the now-stale telemetry CCCD callback.
                observer?.helperPeripheralRoute(
                    self,
                    didFreezeWithoutRemoteOwner: epoch,
                    generation: generation
                )
                releaseAllOwners(epoch: epoch, generation: generation)
            } else {
                releaseUnexpectedOwner(generation: generation)
            }
        }

        private func releaseUnexpectedOwner(generation: BleRoleSwitchPolicy.Sequence) {
            if let session = enrollmentSession {
                session.onEvent(.failed(reason: "BLE-соединение потеряно; привязка отменена"))
            }
            cancelPublicationWork()
            invalidatePublication("manager_release")
            clearEnrollmentSession()
            managerStartupTimerToken = nil
            publicationTimerToken = nil
            let retiring = manager
            retiring?.stopAdvertising()
            retiring?.removeAllServices()
            retiring?.delegate = nil
            manager = nil
            service = nil
            peerProofCharacteristic = nil
            controlCharacteristic = nil
            telemetryCharacteristic = nil
            enrollmentCharacteristic = nil
            carRemoteCharacteristic = nil
            pendingTelemetry = nil
            pendingCarRemoteFrames.removeAll(keepingCapacity: false)
            currentTelemetry = nil
            pendingControlNotification = nil
            lastAcceptedControlNotification = nil
            inboundCloseIntent = nil
            controlSubscriberID = nil
            telemetrySubscribers.removeAll(keepingCapacity: false)
            carRemoteSubscribers.removeAll(keepingCapacity: false)
            restorationObservationToken = nil
            liveZeroControlEpoch = nil
            liveZeroObservationSettled = false
            acceptingIngress = false
            lifecycle = .idle
        }

        private func releaseAllOwners(
            epoch: BleRoleSwitchPolicy.Sequence,
            generation: BleRoleSwitchPolicy.Sequence
        ) {
            if let session = enrollmentSession {
                session.onEvent(.failed(reason: "BLE-маршрут остановлен; привязка отменена"))
            }
            cancelPublicationWork()
            invalidatePublication("manager_release")
            clearEnrollmentSession()
            managerStartupTimerToken = nil
            publicationTimerToken = nil
            let retiring = manager
            retiring?.stopAdvertising()
            retiring?.removeAllServices()
            retiring?.delegate = nil
            manager = nil
            service = nil
            peerProofCharacteristic = nil
            controlCharacteristic = nil
            telemetryCharacteristic = nil
            enrollmentCharacteristic = nil
            carRemoteCharacteristic = nil
            pendingTelemetry = nil
            pendingCarRemoteFrames.removeAll(keepingCapacity: false)
            currentTelemetry = nil
            pendingControlNotification = nil
            lastAcceptedControlNotification = nil
            inboundCloseIntent = nil
            controlSubscriberID = nil
            telemetrySubscribers.removeAll(keepingCapacity: false)
            carRemoteSubscribers.removeAll(keepingCapacity: false)
            expectedControlUnsubscribeID = nil
            exactControlUnsubscribeObserved = false
            earlyControlUnsubscribeID = nil
            earlyControlUnsubscribeEpoch = nil
            restorationObservationToken = nil
            liveZeroControlEpoch = nil
            liveZeroObservationSettled = false
            acceptingIngress = false

            // A queue turn separates object release from the two independent reducer evidences.
            queue.async { [weak self] in
                guard let self, self.generation == generation else { return }
                self.lifecycle = .terminal(epoch: epoch, generation: generation)
                self.observer?.helperPeripheralRoute(
                    self,
                    didBecomeTerminal: epoch,
                    generation: generation
                )
                self.observer?.helperPeripheralRoute(
                    self,
                    didObserveLocalOwnerCount: self.manager == nil ? 0 : 1,
                    epoch: epoch,
                    generation: generation
                )
            }
        }

        private func finishStopIfExactBoundaryReached() {
            guard case .stopping(let epoch, let stoppingGeneration) = lifecycle,
                  generation == stoppingGeneration,
                  exactControlUnsubscribeObserved,
                  controlSubscriberID == nil,
                  telemetrySubscribers.isEmpty,
                  carRemoteSubscribers.isEmpty else {
                return
            }
            releaseAllOwners(epoch: epoch, generation: stoppingGeneration)
        }

        private func drainNotifications() {
            guard let manager, let controlID = controlSubscriberID else { return }
            if let pending = pendingControlNotification,
               let controlCharacteristic {
                let exactCentrals = (controlCharacteristic.subscribedCentrals ?? []).filter {
                    $0.identifier == controlID
                }
                guard exactCentrals.count == 1 else { return }
                if manager.updateValue(
                    pending.data,
                    for: controlCharacteristic,
                    onSubscribedCentrals: exactCentrals
                ) {
                    pendingControlNotification = nil
                    lastAcceptedControlNotification = pending
                    observer?.helperPeripheralRoute(
                        self,
                        didAcceptOutboundControl: pending.frame,
                        epoch: pending.epoch,
                        generation: pending.generation,
                        attempt: pending.attempt
                    )
                }
                return
            }
            if let carRemoteCharacteristic,
               carRemoteSubscribers == [controlID],
               let frame = pendingCarRemoteFrames.first {
                let exactCentrals = (carRemoteCharacteristic.subscribedCentrals ?? []).filter {
                    $0.identifier == controlID
                }
                guard exactCentrals.count == 1 else { return }
                if manager.updateValue(
                    frame,
                    for: carRemoteCharacteristic,
                    onSubscribedCentrals: exactCentrals
                ) {
                    pendingCarRemoteFrames.remove(at: 0)
                    drainNotifications()
                }
                return
            }
            guard let telemetryCharacteristic,
                  telemetrySubscribers == [controlID], let telemetry = pendingTelemetry else {
                return
            }
            let exactCentrals = (telemetryCharacteristic.subscribedCentrals ?? []).filter {
                $0.identifier == controlID
            }
            guard exactCentrals.count == 1 else { return }
            if manager.updateValue(
                telemetry,
                for: telemetryCharacteristic,
                onSubscribedCentrals: exactCentrals
            ) {
                pendingTelemetry = nil
            }
        }

        private func fail(_ reason: String, generation: BleRoleSwitchPolicy.Sequence) {
            diagnostic("ошибка: \(reason)")
            cancelPublicationWork()
            managerStartupTimerToken = nil
            publicationTimerToken = nil
            lifecycle = .failed(generation: generation, reason: reason)
            acceptingIngress = false
            restorationObservationToken = nil
            pendingRestoredTopology = nil
            manager?.stopAdvertising()
            observer?.helperPeripheralRoute(self, didFail: reason, generation: generation)
        }

        private func emitReadyOnce(generation: BleRoleSwitchPolicy.Sequence) {
            guard readyEmittedGeneration != generation else { return }
            readyEmittedGeneration = generation
            finishScheduledCheck()
            publicationRecovery.authenticated()
            diagnostic("CONTROL owner прошёл аутентификацию; защищённый маршрут готов")
            observer?.helperPeripheralRoute(self, didBecomeReady: generation)
        }

        private func emitOperationalOnce(generation: BleRoleSwitchPolicy.Sequence) {
            guard operationalEmittedGeneration != generation else { return }
            operationalEmittedGeneration = generation
            managerStartupTimerToken = nil
            publicationTimerToken = nil
            diagnostic("локальный BLE-сервис работает; ждём Natro")
            observer?.helperPeripheralRoute(self, didBecomeOperational: generation)
            guard readyEmittedGeneration != generation,
                  publicationRecovery.beginWait(nowNs: Self.monotonicNow()) else { return }
            diagnostic("F201: проверка после события " + (publicationRecovery.cause ?? "foreground"))
            settlePublicationCheck(generation: generation, foreground: false)
        }

        private func settlePublicationCheck(
            generation: BleRoleSwitchPolicy.Sequence, foreground: Bool
        ) {
            guard self.generation == generation, let manager,
                  readyEmittedGeneration != generation || peerReleaseToken != nil,
                  let remaining = publicationRecovery.delayNs(
                    nowNs: Self.monotonicNow(), foreground: foreground
                  ), publicationCheckToken == nil, enrollmentBinding != nil,
                  pendingEnrollmentBinding == nil else { return }
            let token = UUID()
            publicationCheckToken = token
            observer?.helperPeripheralRoute(self, publicationCheck: token,
                                            scheduled: true, generation: generation)
            let scheduledAt = Self.monotonicNow()
            // Never poll. Re-evaluate once after the grace and pending ATT callbacks.
            let delay = DispatchTimeInterval.nanoseconds(Int(remaining + 500_000_000))
            diagnostic("F201 check scheduled foreground=\(foreground) delayMs=\(remaining / 1_000_000 + 500)")
            queue.asyncAfter(deadline: .now() + delay) { [weak self, weak manager] in
                guard let self, let manager, HelperPublicationRecovery.currentInspection(
                    sameGeneration: self.generation == generation, sameManager: self.manager === manager,
                    sameTicket: self.publicationCheckToken == token
                ) else { return }
                let now = Self.monotonicNow()
                let elapsed = now >= scheduledAt ? (now - scheduledAt) / 1_000_000 : 0
                self.diagnostic("F201 check fired elapsedMs=\(elapsed)")
                // The retry event precedes completion so that freeze can take over
                // the existing short background task without a protection gap.
                self.checkIdlePublication(generation: generation, foreground: foreground)
                self.finishScheduledCheck()
            }
        }

        private func revisitIdlePublication() {
            guard publicationRecovery.deferred, let generation,
                  lifecycle == .awaitingControlSubscription(generation: generation) else { return }
            settlePublicationCheck(generation: generation, foreground: false)
        }

        private func invalidatePublication(_ reason: String) {
            if didPublishCurrentService { diagnostic("F201 снятие публикации, причина=\(reason)") }
            didPublishCurrentService = false
        }

        private func finishScheduledCheck() {
            guard let token = publicationCheckToken else { return }
            publicationCheckToken = nil
            if let generation {
                observer?.helperPeripheralRoute(self, publicationCheck: token,
                                                scheduled: false, generation: generation)
            }
        }

        private func cancelPublicationWork() {
            finishScheduledCheck()
            peerReleaseToken = nil
            publicationRecovery.invalidateWait()
        }

        private func checkIdlePublication(
            generation: BleRoleSwitchPolicy.Sequence, foreground: Bool
        ) {
            guard self.generation == generation,
                  lifecycle == .awaitingControlSubscription(generation: generation),
                  restorationDisposition == .resumeSelectedRoute,
                  servicePublicationIssued, didPublishCurrentService, acceptingIngress,
                  peerReleaseToken == nil, readyEmittedGeneration != generation, operationalEmittedGeneration == generation,
                  restorationObservationToken == nil, publicationTimerToken == nil,
                  let manager, manager.state == .poweredOn,
                  let controlCharacteristic, let telemetryCharacteristic,
                  let carRemoteCharacteristic else { return }
            let busy = enrollmentSession != nil || pendingEnrollmentBinding != nil
                || pendingEnrollmentResponse != nil || pendingPromotionEvent != nil
                || preauthenticatedCentral != nil || routineSession != nil
                || pendingControlNotification != nil || expectedControlUnsubscribeID != nil
                || inboundCloseIntent != nil || !pendingCarRemoteFrames.isEmpty
            let subscribers = controlSubscriberID != nil || !telemetrySubscribers.isEmpty
                || !carRemoteSubscribers.isEmpty
                || [controlCharacteristic, telemetryCharacteristic, carRemoteCharacteristic]
                    .contains { !($0.subscribedCentrals ?? []).isEmpty }
            let retry = publicationRecovery.claim(
                nowNs: Self.monotonicNow(), foreground: foreground, bound: enrollmentBinding != nil,
                busy: busy, subscribers: subscribers
            )
            diagnostic("F201 check foreground=\(foreground) advertising=\(manager.isAdvertising) "
                + "busy=\(busy) subscribers=\(subscribers) retry=\(retry)")
            guard retry else { return }
            // Fence synchronously. Only the switch coordinator may release this generation
            // and start its successor after the existing owner-zero and drain barriers.
            acceptingIngress = false
            manager.stopAdvertising()
            observer?.helperPeripheralRoute(self, didRequestPublicationRetry: generation)
        }

        private func diagnostic(_ message: String) {
            onDiagnostic?(message)
        }

        private func armManagerStartupWatchdog(generation: BleRoleSwitchPolicy.Sequence) {
            let token = UUID()
            managerStartupTimerToken = token
            queue.asyncAfter(deadline: .now() + Self.managerStartupTimeout) { [weak self] in
                guard let self, self.managerStartupTimerToken == token,
                      self.generation == generation else { return }
                self.managerStartupTimerToken = nil
                self.fail(
                    "Core Bluetooth peripheral manager did not become responsive (possible XPC reset)",
                    generation: generation
                )
            }
        }

        private func armPublicationWatchdog(
            generation: BleRoleSwitchPolicy.Sequence?,
            reason: String
        ) {
            guard let generation else { return }
            let token = UUID()
            publicationTimerToken = token
            queue.asyncAfter(deadline: .now() + Self.publicationTimeout) { [weak self] in
                guard let self, self.publicationTimerToken == token,
                      self.generation == generation else { return }
                self.publicationTimerToken = nil
                self.fail(reason, generation: generation)
            }
        }

        private func prepareServiceForRadioRecovery() {
            cancelPublicationWork()
            operationalEmittedGeneration = nil
            if let session = enrollmentSession {
                session.onEvent(.failed(reason: "Bluetooth недоступен; привязка отменена"))
            }
            clearEnrollmentSession()
            publicationTimerToken = nil
            acceptingIngress = false
            service = nil
            peerProofCharacteristic = nil
            controlCharacteristic = nil
            telemetryCharacteristic = nil
            enrollmentCharacteristic = nil
            carRemoteCharacteristic = nil
            servicePublicationIssued = false
            invalidatePublication("radio")
            pendingRestoredTopology = nil
            currentTelemetry = nil
            pendingTelemetry = nil
            pendingControlNotification = nil
            controlSubscriberID = nil
            telemetrySubscribers.removeAll(keepingCapacity: false)
            carRemoteSubscribers.removeAll(keepingCapacity: false)
            pendingCarRemoteFrames.removeAll(keepingCapacity: false)
        }

        private static func canonicalBytes(_ uuid: UUID) -> [UInt8] {
            var raw = uuid.uuid
            return withUnsafeBytes(of: &raw) { Array($0) }
        }
    }
}

extension HelperPeripheralRoute.Coordinator: CBPeripheralManagerDelegate {
    public func peripheralManagerDidUpdateState(_ peripheral: CBPeripheralManager) {
        guard peripheral === manager, let generation else { return }
        switch peripheral.state {
        case .poweredOn:
            diagnostic("Bluetooth включён; проверяем восстановленную топологию")
            managerStartupTimerToken = nil
            guard restorationObservationToken == nil,
                  lifecycle == .waitingForRadio(generation: generation) else { return }
            if let pendingTopology = pendingRestoredTopology {
                pendingRestoredTopology = nil
                if (pendingTopology == .exactV2 || pendingTopology == .exactV52),
                   controlSubscriberID != nil {
                    if let epoch = restorationDrainEpoch {
                        freezeRestoredOwnerForDrain(
                            on: peripheral,
                            epoch: epoch,
                            generation: generation
                        )
                    } else {
                        lifecycle = .active(generation: generation)
                        acceptingIngress = true
                        emitReadyOnce(generation: generation)
                        startUUIDOnlyAdvertisement(on: peripheral)
                        drainNotifications()
                    }
                } else {
                    beginRestorationMigrationDrain(on: peripheral, topology: pendingTopology)
                }
                return
            }
            if let epoch = restorationDrainEpoch {
                if restorationWasExactV2, service != nil {
                    freezeRestoredOwnerForDrain(
                        on: peripheral,
                        epoch: epoch,
                        generation: generation
                    )
                } else if !restorationCallbackObserved {
                    // Give willRestoreState one serialized callback turn before concluding that
                    // this process owns only a fresh, empty manager. This is local cleanup only;
                    // it is never promoted to remote-owner evidence.
                    queue.async { [weak self, weak peripheral] in
                        guard let self, let peripheral,
                              self.manager === peripheral,
                              !self.restorationCallbackObserved else { return }
                        self.beginRestorationMigrationDrain(on: peripheral, topology: .empty)
                    }
                }
            } else if service == nil {
                if !restorationCallbackObserved {
                    // Give Core Bluetooth's one-shot restoration callback a serialized turn before
                    // publishing fresh F201 objects. A delayed callback can never be merged beside
                    // an already-published service graph.
                    queue.async { [weak self, weak peripheral] in
                        guard let self, let peripheral,
                              self.manager === peripheral,
                              self.generation == generation,
                              !self.restorationCallbackObserved,
                              self.service == nil,
                              case .waitingForRadio(let waitingGeneration) = self.lifecycle,
                              waitingGeneration == generation else { return }
                        self.publishFreshService(on: peripheral)
                    }
                } else {
                    publishFreshService(on: peripheral)
                }
            } else if didPublishCurrentService {
                startUUIDOnlyAdvertisement(on: peripheral)
            }
        case .unauthorized:
            fail("Bluetooth peripheral role is unauthorized", generation: generation)
        case .unsupported:
            fail("Bluetooth peripheral role is unsupported", generation: generation)
        case .poweredOff, .resetting:
            diagnostic(peripheral.state == .resetting
                ? "Core Bluetooth перезапускается; сохраняем безопасные границы владельца"
                : "Bluetooth выключен; защищённый владелец недоступен")
            let frozenEpoch: BleRoleSwitchPolicy.Sequence?
            switch lifecycle {
            case .freezing(let epoch, let frozenGeneration) where frozenGeneration == generation:
                frozenEpoch = epoch
            case .stopping(let epoch, let stoppingGeneration) where stoppingGeneration == generation:
                frozenEpoch = epoch
            case .migrationDrain where liveZeroControlEpoch != nil:
                frozenEpoch = liveZeroControlEpoch
            case .migrationDrain where restorationDrainEpoch != nil:
                frozenEpoch = restorationDrainEpoch
            default:
                frozenEpoch = restorationDrainEpoch
            }
            if let epoch = frozenEpoch {
                observer?.helperPeripheralRoute(
                    self,
                    didLoseFrozenExactLink: epoch,
                    generation: generation
                )
                releaseAllOwners(epoch: epoch, generation: generation)
            } else if case .active = lifecycle {
                if readyEmittedGeneration == generation { publicationRecovery.notePeerLoss() }
                releaseUnexpectedOwner(generation: generation)
                observer?.helperPeripheralRoute(self, didLoseExactLink: generation)
            } else {
                prepareServiceForRadioRecovery()
                lifecycle = .waitingForRadio(generation: generation)
                if peripheral.state == .resetting {
                    armManagerStartupWatchdog(generation: generation)
                } else {
                    // A powered-off callback proves that the daemon answered. The top-level
                    // target watchdog remains the bounded, visible wait for the user to restore
                    // Bluetooth; do not mislabel this as an XPC failure.
                    managerStartupTimerToken = nil
                }
            }
        case .unknown:
            diagnostic("состояние Bluetooth пока неизвестно")
            break
        @unknown default:
            fail("unknown peripheral manager state", generation: generation)
        }
    }

    public func peripheralManager(
        _ peripheral: CBPeripheralManager,
        willRestoreState dict: [String: Any]
    ) {
        guard peripheral === manager, let generation,
              case .waitingForRadio(let waitingGeneration) = lifecycle,
              waitingGeneration == generation else { return }
        restorationCallbackObserved = true
        let topology = bindRestoredService(from: dict)
        if controlSubscriberID == nil, restorationDisposition == .resumeSelectedRoute {
            publicationRecovery.noteRestoredWithoutPeer()
        }
        switch topology {
        case .exactV2:
            diagnostic("Core Bluetooth восстановил точную F201 v2 топологию")
        case .exactV52:
            diagnostic("Core Bluetooth восстановил совместимую F201 топологию с C5")
        case .legacyF04:
            diagnostic("обнаружена legacy F04 топология; запускаем безопасный drain")
        case .incompatibleUnprovable:
            publicationRecovery.noteAmbiguousRestoration()
            diagnostic("восстановленная топология не доказуема; запускаем безопасный drain")
        case .empty:
            diagnostic("восстановленного BLE-владельца нет; создаём свежий F201")
        }
        if case .failed = lifecycle { return }
        if peripheral.state != .poweredOn {
            pendingRestoredTopology = topology
            lifecycle = .waitingForRadio(generation: generation)
            return
        }
        switch topology {
        case .exactV2, .exactV52:
            if let epoch = restorationDrainEpoch {
                freezeRestoredOwnerForDrain(
                    on: peripheral,
                    epoch: epoch,
                    generation: generation
                )
            } else if controlSubscriberID == nil {
                beginRestorationMigrationDrain(on: peripheral, topology: .exactV2)
            } else {
                lifecycle = .active(generation: generation)
                acceptingIngress = true
                emitReadyOnce(generation: generation)
                startUUIDOnlyAdvertisement(on: peripheral)
                drainNotifications()
            }
        case .legacyF04, .incompatibleUnprovable:
            beginRestorationMigrationDrain(on: peripheral, topology: topology)
        case .empty:
            if restorationDrainEpoch != nil {
                beginRestorationMigrationDrain(on: peripheral, topology: .empty)
            } else if peripheral.state == .poweredOn {
                publishFreshService(on: peripheral)
            }
        }
    }

    public func peripheralManager(
        _ peripheral: CBPeripheralManager,
        didAdd service: CBService,
        error: Error?
    ) {
        guard peripheral === manager,
              let expectedService = self.service,
              service === expectedService, let generation,
              lifecycle == .publishing(generation: generation) else { return }
        guard error == nil else {
            fail("service publication failed: \(String(describing: error))", generation: generation)
            return
        }
        publicationTimerToken = nil
        didPublishCurrentService = true
        diagnostic("Core Bluetooth подтвердил публикацию F201 сервиса")
        startUUIDOnlyAdvertisement(on: peripheral)
    }

    public func peripheralManagerDidStartAdvertising(
        _ peripheral: CBPeripheralManager,
        error: Error?
    ) {
        guard peripheral === manager, let generation else { return }
        guard case .advertising(let issuedGeneration) = lifecycle,
              issuedGeneration == generation else {
            // stopAdvertising has no completion callback. Lifecycle+generation is the exact
            // attempt token, so a delayed start completion cannot reopen frozen ingress.
            return
        }
        guard error == nil else {
            fail("advertising failed: \(String(describing: error))", generation: generation)
            return
        }
        completeAdvertising(on: peripheral, generation: generation)
    }

    public func peripheralManager(
        _ peripheral: CBPeripheralManager,
        didReceiveRead request: CBATTRequest
    ) {
        guard peripheral === manager, acceptingIngress else {
            peripheral.respond(to: request, withResult: .unlikelyError)
            return
        }
        if request.characteristic.uuid == HelperPeripheralRoute.enrollmentUUID {
            guard let generation,
                  let pending = pendingEnrollmentResponse,
                  pending.generation == generation,
                  pending.centralID == request.central.identifier,
                  Self.monotonicNow() < pending.deadlineUptimeNanoseconds else {
                // C4 is deliberately plain. Never return an ATT auth/encryption error here:
                // Android 9 may treat it as an instruction to start SMP before SAS agreement.
                peripheral.respond(to: request, withResult: .requestNotSupported)
                return
            }
            guard request.offset <= pending.data.count else {
                peripheral.respond(to: request, withResult: .invalidOffset)
                return
            }
            let isAuthenticatedPreauthAck = request.offset == 0 &&
                pending.data.count == HelperEnrollmentV1.proofBytes &&
                pending.data[0] == HelperEnrollmentV1.version &&
                (pending.data[1] == HelperEnrollmentV1.Kind.enrollmentAck.rawValue ||
                    pending.data[1] == HelperEnrollmentV1.Kind.routineAck.rawValue)
            request.value = pending.data.subdata(in: request.offset..<pending.data.count)
            peripheral.respond(to: request, withResult: .success)
            if request.offset == 0, let session = routineSession,
               session.generation == generation, session.centralID == request.central.identifier,
               session.deadlineUptimeNanoseconds == pending.deadlineUptimeNanoseconds,
               session.exchange.response == pending.data {
                routineSession?.proofRead = true
            }
            if isAuthenticatedPreauthAck,
               var preauthenticated = preauthenticatedCentral,
               preauthenticated.generation == generation,
               preauthenticated.centralID == request.central.identifier,
               Self.monotonicNow() < preauthenticated.deadlineUptimeNanoseconds {
                if !preauthenticated.didReadAuthenticatedC4Ack {
                    diagnostic("Natro запросил подтверждение C4, ожидается защищённое чтение H")
                }
                preauthenticated.didReadAuthenticatedC4Ack = true
                if preauthenticated.source == .routine,
                   preauthenticated.didReadEncryptedH,
                   enrollmentBinding?.androidInstallationID ==
                    preauthenticated.androidInstallationID {
                    preauthenticated.permitsControl = true
                }
                preauthenticatedCentral = preauthenticated
            }
            return
        }
        if request.characteristic.uuid == HelperPeripheralRoute.peerProofUUID {
            guard var preauthenticated = preauthenticatedCentral,
                  let generation,
                  preauthenticated.generation == generation,
                  preauthenticated.centralID == request.central.identifier,
                  Self.monotonicNow() < preauthenticated.deadlineUptimeNanoseconds,
                  preauthenticated.didReadAuthenticatedC4Ack,
                  request.offset == 0,
                  !peerProof.isEmpty else {
                if enrollmentSession != nil { diagnostic("чтение H отклонено до подтверждения текущей сессии") }
                peripheral.respond(to: request, withResult: .insufficientAuthorization)
                return
            }
            if preauthenticated.source == .routine {
                guard let bindingSource = preauthenticated.routineBindingSource else {
                    peripheral.respond(to: request, withResult: .unlikelyError)
                    preauthenticatedCentral = nil
                    return
                }
                switch bindingSource {
                case .pending(let transactionID):
                    do {
                        // The pending key is not made permanent merely because 0x04 was valid.
                        // Promotion is atomic only after Android actually read authenticated 0x84
                        // and reached this exact encrypted H read. If the H response is lost after
                        // promotion, the same key is now active and the next routine proof remains
                        // recoverable; the previous active key survived until this point.
                        let state = try enrollmentStore.promotePending(
                            transactionID: transactionID
                        )
                        enrollmentBinding = state.active
                        pendingEnrollmentBinding = state.pending
                        preauthenticated.routineBindingSource = .active
                        pendingPromotionEvent?(.completed)
                        pendingPromotionEvent = nil
                    } catch {
                        peripheral.respond(to: request, withResult: .unlikelyError)
                        preauthenticatedCentral = nil
                        return
                    }
                case .active:
                    break
                }
                guard enrollmentBinding?.androidInstallationID ==
                        preauthenticated.androidInstallationID else {
                    peripheral.respond(to: request, withResult: .insufficientAuthorization)
                    preauthenticatedCentral = nil
                    return
                }
            }
            // Core Bluetooth reaches this callback only after satisfying readEncryptionRequired.
            // Mark H only after an exact non-empty offset-zero value was successfully returned.
            // Invalid/partial reads can never satisfy FINAL_COMMIT or CONTROL ownership.
            request.value = peerProof
            peripheral.respond(to: request, withResult: .success)
            preauthenticated.didReadEncryptedH = true
            if preauthenticated.source == .enrollment {
                diagnostic("защищённое чтение H обработано, ожидается подтверждение Natro")
            } else {
                diagnostic("защищённое чтение H обработано, ожидается подписка CONTROL")
            }
            if preauthenticated.source != .enrollment,
               enrollmentBinding?.androidInstallationID ==
                preauthenticated.androidInstallationID {
                preauthenticated.permitsControl = true
            }
            preauthenticatedCentral = preauthenticated
            return
        }
        let value: Data?
        if request.characteristic.uuid == HelperPeripheralRoute.telemetryUUID {
            guard controlSubscriberID == request.central.identifier else {
                peripheral.respond(to: request, withResult: .insufficientAuthorization)
                return
            }
            value = currentTelemetry
        } else {
            peripheral.respond(to: request, withResult: .readNotPermitted)
            return
        }
        guard let value, request.offset <= value.count else {
            peripheral.respond(to: request, withResult: .invalidOffset)
            return
        }
        request.value = value.subdata(in: request.offset..<value.count)
        peripheral.respond(to: request, withResult: .success)
    }

    public func peripheralManager(
        _ peripheral: CBPeripheralManager,
        didReceiveWrite requests: [CBATTRequest]
    ) {
        guard peripheral === manager, let generation else { return }
        guard requests.count == 1, let request = requests.first else {
            if requests.contains(where: { $0.characteristic.uuid == HelperPeripheralRoute.enrollmentUUID }) {
                tracePreHello("batch rejected")
            }
            // Core Bluetooth accepts exactly one response for the entire ATT batch.
            if let first = requests.first {
                peripheral.respond(to: first, withResult: .unlikelyError)
            }
            return
        }
        if request.characteristic.uuid == HelperPeripheralRoute.enrollmentUUID {
            guard didPublishCurrentService, acceptingIngress, peerReleaseToken == nil,
                  enrollmentCharacteristic != nil, controlSubscriberID == nil else {
                tracePreHello("C4 not ready")
                peripheral.respond(to: request, withResult: .requestNotSupported)
                return
            }
            handleEnrollmentWrite(
                request,
                peripheral: peripheral,
                generation: generation
            )
            return
        }
        if request.characteristic.uuid == HelperPeripheralRoute.carRemoteUUID {
            guard case .active(let activeGeneration) = lifecycle,
                  activeGeneration == generation,
                  request.central.identifier == controlSubscriberID,
                  carRemoteSubscribers.contains(request.central.identifier),
                  let preauthenticated = preauthenticatedCentral,
                  preauthenticated.generation == generation,
                  preauthenticated.centralID == request.central.identifier,
                  preauthenticated.didReadAuthenticatedC4Ack,
                  preauthenticated.didReadEncryptedH,
                  preauthenticated.permitsControl,
                  enrollmentBinding?.androidInstallationID ==
                    preauthenticated.androidInstallationID,
                  request.offset == 0,
                  let value = request.value,
                  AuthenticatedC5FrameV1.isValid(value) else {
                peripheral.respond(to: request, withResult: .writeNotPermitted)
                return
            }
            peripheral.respond(to: request, withResult: .success)
            observer?.helperPeripheralRoute(
                self,
                didReceiveCarRemoteFrame: value,
                generation: generation
            )
            return
        }
        guard request.characteristic.uuid == HelperPeripheralRoute.controlUUID,
              request.central.identifier == controlSubscriberID,
              let preauthenticated = preauthenticatedCentral,
              preauthenticated.generation == generation,
              preauthenticated.centralID == request.central.identifier,
              Self.monotonicNow() < preauthenticated.deadlineUptimeNanoseconds,
              preauthenticated.didReadAuthenticatedC4Ack,
              preauthenticated.didReadEncryptedH,
              preauthenticated.permitsControl,
              enrollmentBinding?.androidInstallationID ==
                preauthenticated.androidInstallationID else {
            peripheral.respond(to: request, withResult: .writeNotPermitted)
            return
        }
        guard request.offset == 0, let value = request.value,
              let frame = IphoneBleWireProtocolV2.decodeControl(Array(value)),
              frame.type != .peerProof else {
            peripheral.respond(to: request, withResult: .invalidAttributeValueLength)
            return
        }
        let validMode = frame.type == .telemetryRefresh
            ? frame.mode == .androidCentral
            : frame.mode == .androidPeripheral
        guard validMode else {
            peripheral.respond(to: request, withResult: .unlikelyError)
            return
        }
        switch lifecycle {
        case .active(let activeGeneration) where activeGeneration == generation:
            if frame.type == .roleClose {
                if let existing = inboundCloseIntent, existing != frame {
                    peripheral.respond(to: request, withResult: .unlikelyError)
                    fail("conflicting inbound Route-A C", generation: generation)
                    return
                }
                inboundCloseIntent = frame
            }
            peripheral.respond(to: request, withResult: .success)
            observer?.helperPeripheralRoute(
                self,
                didReceiveControl: frame,
                generation: generation
            )
        case .freezing(_, let frozenGeneration) where frozenGeneration == generation:
            guard frame.type != .telemetryRefresh else {
                peripheral.respond(to: request, withResult: .unlikelyError)
                return
            }
            if frame.type == .roleClose {
                if let existing = inboundCloseIntent, existing != frame {
                    peripheral.respond(to: request, withResult: .unlikelyError)
                    fail("conflicting inbound Route-A C", generation: generation)
                    return
                }
                inboundCloseIntent = frame
            }
            peripheral.respond(to: request, withResult: .success)
            observer?.helperPeripheralRoute(
                self,
                didReceiveControl: frame,
                generation: generation
            )
        case .stopping(_, let stoppingGeneration) where stoppingGeneration == generation:
            guard frame.type == .roleClose, inboundCloseIntent == frame else {
                peripheral.respond(to: request, withResult: .unlikelyError)
                return
            }
            peripheral.respond(to: request, withResult: .success)
            observer?.helperPeripheralRoute(
                self,
                didReceiveControl: frame,
                generation: generation
            )
        default:
            peripheral.respond(to: request, withResult: .unlikelyError)
        }
    }

    public func peripheralManager(
        _ peripheral: CBPeripheralManager,
        central: CBCentral,
        didSubscribeTo characteristic: CBCharacteristic
    ) {
        guard peripheral === manager, let generation else { return }
        guard peerReleaseToken == nil else {
            abandonPeerRetention(generation: generation)
            return
        }
        if characteristic.uuid == HelperPeripheralRoute.controlUUID {
            switch lifecycle {
            case .awaitingControlSubscription, .advertising, .active:
                break
            case .freezing, .stopping, .migrationDrain, .terminal, .failed:
                // A late/duplicate CCCD callback cannot reopen ingress after the freeze barrier.
                return
            default:
                fail("control subscribed before Route-A publication was ready", generation: generation)
                return
            }
            guard expectedControlUnsubscribeID == nil else {
                fail("control subscribed while exact stop was pending", generation: generation)
                return
            }
            if let existing = controlSubscriberID, existing != central.identifier {
                fail("multiple v2 control subscribers violate single owner", generation: generation)
                return
            }
            guard telemetrySubscribers.allSatisfy({ $0 == central.identifier }) else {
                fail("control owner conflicts with telemetry owner", generation: generation)
                return
            }
            guard let preauthenticated = preauthenticatedCentral,
                  preauthenticated.generation == generation,
                  preauthenticated.centralID == central.identifier,
                  Self.monotonicNow() < preauthenticated.deadlineUptimeNanoseconds,
                  preauthenticated.didReadAuthenticatedC4Ack,
                  preauthenticated.didReadEncryptedH,
                  preauthenticated.permitsControl,
                  enrollmentBinding?.androidInstallationID ==
                    preauthenticated.androidInstallationID else {
                fail("control subscription arrived before authenticated C4 proof", generation: generation)
                return
            }
            let wasReady = readyEmittedGeneration == generation
            var livePreauthentication = preauthenticated
            livePreauthentication.deadlineUptimeNanoseconds = UInt64.max
            preauthenticatedCentral = livePreauthentication
            controlSubscriberID = central.identifier
            lifecycle = .active(generation: generation)
            acceptingIngress = true
            diagnostic("аутентифицированная CONTROL подписка активна")
            if !wasReady { emitReadyOnce(generation: generation) }
        } else if characteristic.uuid == HelperPeripheralRoute.telemetryUUID {
            switch lifecycle {
            case .active:
                break
            case .freezing, .stopping, .migrationDrain, .terminal, .failed:
                return
            default:
                fail("telemetry subscribed outside active Route A", generation: generation)
                return
            }
            guard controlSubscriberID == central.identifier else {
                fail("telemetry subscription arrived without its control owner", generation: generation)
                return
            }
            telemetrySubscribers.insert(central.identifier)
            diagnostic("telemetry подписка активна")
        } else if characteristic.uuid == HelperPeripheralRoute.carRemoteUUID {
            guard case .active(let activeGeneration) = lifecycle,
                  activeGeneration == generation,
                  controlSubscriberID == central.identifier,
                  let preauthenticated = preauthenticatedCentral,
                  preauthenticated.centralID == central.identifier,
                  preauthenticated.permitsControl else {
                fail("car remote subscribed without its authenticated control owner",
                     generation: generation)
                return
            }
            carRemoteSubscribers.insert(central.identifier)
            diagnostic("C5 подписка управления автомобилем активна")
        }
        drainNotifications()
    }

    public func peripheralManager(
        _ peripheral: CBPeripheralManager,
        central: CBCentral,
        didUnsubscribeFrom characteristic: CBCharacteristic
    ) {
        guard peripheral === manager, let generation else { return }
        if characteristic.uuid == HelperPeripheralRoute.controlUUID {
            if let expected = expectedControlUnsubscribeID {
                guard central.identifier == expected else { return }
                exactControlUnsubscribeObserved = true
                controlSubscriberID = nil
                if preauthenticatedCentral?.centralID == central.identifier {
                    preauthenticatedCentral = nil
                }
                finishStopIfExactBoundaryReached()
                return
            }
            guard controlSubscriberID == central.identifier else { return }
            if characteristic === controlCharacteristic,
               lifecycle == .active(generation: generation), readyEmittedGeneration == generation {
                publicationRecovery.notePeerLoss()
            }
            if settleVerifiedDisconnect(on: peripheral, central: central,
                                        characteristic: characteristic, generation: generation) {
                return
            }
            controlSubscriberID = nil
            if preauthenticatedCentral?.centralID == central.identifier {
                preauthenticatedCentral = nil
            }
            acceptingIngress = false
            diagnostic("CONTROL подписка потеряна; защищённый канал остановлен")
            switch lifecycle {
            case .freezing(let epoch, let frozenGeneration) where frozenGeneration == generation:
                // The client-first close may beat the serialized STOP effect. Preserve the exact
                // unsubscribe and wait for STOP plus telemetry-owner zero up to the reducer's
                // absolute stop deadline; no arbitrary short grace can invalidate this path.
                earlyControlUnsubscribeID = central.identifier
                earlyControlUnsubscribeEpoch = epoch
                exactControlUnsubscribeObserved = true
            case .active, .awaitingControlSubscription, .advertising:
                beginLiveZeroControlObservation(epoch: nil, generation: generation)
                observer?.helperPeripheralRoute(self, didLoseExactLink: generation)
            default:
                fail("control owner disappeared in an invalid lifecycle", generation: generation)
            }
        } else if characteristic.uuid == HelperPeripheralRoute.telemetryUUID {
            guard telemetrySubscribers.contains(central.identifier) else { return }
            telemetrySubscribers.remove(central.identifier)
            diagnostic("telemetry подписка снята")
            finishStopIfExactBoundaryReached()
            if case .migrationDrain = lifecycle, let manager {
                finishLiveZeroControlObservationIfReady(
                    on: manager,
                    generation: generation
                )
            }
        } else if characteristic.uuid == HelperPeripheralRoute.carRemoteUUID {
            guard carRemoteSubscribers.contains(central.identifier) else { return }
            carRemoteSubscribers.remove(central.identifier)
            diagnostic("C5 подписка снята")
            pendingCarRemoteFrames.removeAll(keepingCapacity: false)
            finishStopIfExactBoundaryReached()
        }
    }

    public func peripheralManagerIsReady(toUpdateSubscribers peripheral: CBPeripheralManager) {
        guard peripheral === manager else { return }
        drainNotifications()
    }
}
