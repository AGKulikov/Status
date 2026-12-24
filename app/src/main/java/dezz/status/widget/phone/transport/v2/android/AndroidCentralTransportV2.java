/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dezz.status.widget.phone.transport.v2.android;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.HandlerThread;
import android.os.Build;
import android.os.ParcelUuid;
import android.os.SystemClock;

import dezz.status.widget.Preferences;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.phone.PackageReplaceBleRecoveryGate;
import dezz.status.widget.phone.PhoneConnectionJournal;
import dezz.status.widget.phone.transport.AncsProtocol;
import dezz.status.widget.phone.PhoneConnectorPolicy;
import dezz.status.widget.phone.transport.v2.AncsDeliveryTraceV2;
import dezz.status.widget.phone.transport.v2.AncsConnectionAttemptV2;
import dezz.status.widget.phone.transport.v2.AncsRouteTimingV2;
import dezz.status.widget.phone.transport.v2.AncsCallbackDiagnosticsV2;
import dezz.status.widget.phone.transport.v2.AncsDiagnosticRateLimitV2;
import dezz.status.widget.phone.transport.v2.GattRegistrationProbeV2;
import dezz.status.widget.phone.transport.v2.AncsConsumerCoreV2;
import dezz.status.widget.phone.transport.v2.AncsConsumerEffectV2;
import dezz.status.widget.phone.transport.v2.AncsRequestTokenV2;
import dezz.status.widget.phone.transport.v2.AncsRequestDiagnosticsV2;
import dezz.status.widget.phone.transport.v2.AncsSessionTokenV2;
import dezz.status.widget.phone.transport.v2.AndroidCentralRoute;
import dezz.status.widget.phone.transport.v2.EnrolledConnectionRecoveryV2;
import dezz.status.widget.phone.transport.v2.RecoveryPresenceBudgetV2;
import dezz.status.widget.phone.transport.v2.BlePeerRole;
import dezz.status.widget.phone.transport.v2.BleRouteEffect;
import dezz.status.widget.phone.transport.v2.BleRouteEpoch;
import dezz.status.widget.phone.transport.v2.BleRouteToken;
import dezz.status.widget.phone.transport.v2.BleRouteTransition;
import dezz.status.widget.phone.transport.v2.CarRemoteFrameQueueV1;
import dezz.status.widget.phone.transport.v2.IphoneCarRemoteProtocolV1;
import dezz.status.widget.phone.transport.v2.ExactCallbackAttemptFenceV2;
import dezz.status.widget.phone.transport.v2.IphoneBleAdvertisement;
import dezz.status.widget.phone.transport.v2.IphoneBleControlProtocolV2;
import dezz.status.widget.phone.transport.v2.IphoneBleMode;
import dezz.status.widget.phone.transport.v2.IphoneBlePeerProof;
import dezz.status.widget.phone.transport.v2.IphoneBleProtocolV2;
import dezz.status.widget.phone.transport.v2.IphoneGattInventoryV2;
import dezz.status.widget.phone.transport.v2.IphoneAcquisitionModeV2;
import dezz.status.widget.phone.transport.v2.IphoneLeEnrollmentProtocolV2;
import dezz.status.widget.phone.transport.v2.IphoneLeEnrollmentRecordV2;
import dezz.status.widget.phone.transport.v2.IphoneTelemetryProtocolV2;
import dezz.status.widget.phone.transport.v2.IphoneTelemetryV2;
import dezz.status.widget.phone.transport.v2.IphoneTransportErrorV2;
import dezz.status.widget.phone.transport.v2.IphoneTransportLifecycle;
import dezz.status.widget.phone.transport.v2.IphoneTransportRecoveryStateV2;
import dezz.status.widget.phone.transport.v2.IphoneTransportSessionListenerV2;
import dezz.status.widget.phone.transport.v2.IphoneTransportStartRequest;
import dezz.status.widget.phone.transport.v2.IphoneTransportStatusV2;
import dezz.status.widget.phone.transport.v2.IphoneTransportStopReason;
import dezz.status.widget.phone.transport.v2.IphoneTransportV2;
import dezz.status.widget.phone.transport.v2.IphoneSwitchTransportV2;
import dezz.status.widget.phone.transport.v2.GattResultV2;
import dezz.status.widget.phone.transport.v2.MonotonicSessionCursorV2;
import dezz.status.widget.phone.transport.v2.IphoneRoleControlV2;
import dezz.status.widget.phone.transport.v2.SelectedBondIdentityResolverV2;
import dezz.status.widget.phone.transport.v2.SelectedBondLeCapabilityV2;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchCoordinator.ControlTransmit;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchCoordinator.Owner;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchReducer.ControlFrame;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchReducer.ControlTransmitResult;
import dezz.status.widget.phone.transport.switching.BleRoleSwitchReducer.Role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

/**
 * Android framework adapter for Route A (Helper Peripheral / Android Central).
 *
 * <p>All public calls, framework callbacks, reducer inputs, GATT operations, and listener calls
 * are serialized on a process-wide Route-A worker looper. Listener adapters marshal into the
 * runtime's own scheduler; blocking Android-P GATT/scan IPC never runs on the UI looper.
 * There is at most one {@link BluetoothGatt} wrapper. A
 * silent asynchronous client registration is retained while it is unprovable. Once a positive
 * clientIf proves registration, that exact wrapper may be retired behind a bounded process-wide
 * settle fence; this adapter never creates a second simultaneous wrapper.</p>
 */
public final class AndroidCentralTransportV2 implements IphoneSwitchTransportV2 {
    private static final class RouteWorker {
        static final HandlerThread THREAD = create();
        private static HandlerThread create() {
            HandlerThread thread = new HandlerThread("NatroAncsRouteA");
            thread.start();
            return thread;
        }
    }
    // Runtime recovery may construct a new adapter in the same process after a failed epoch.
    // Access is confined to the process-wide Route A worker.
    private static final EnrolledConnectionRecoveryV2 enrolledRecovery = new EnrolledConnectionRecoveryV2();
    private static final long CONTROL_RETRY_DELAY_MS = 150L;
    private static final long IDENTITY_COMMIT_TIMEOUT_MS = 5_000L;
    private static final long BATTERY_PROBE_RETRY_MS = 500L;
    private static final int BATTERY_PROBE_RETRY_LIMIT = 60;
    private static final int ROUTINE_REQUESTED_MTU = 185;
    private static final int ROUTINE_REQUIRED_MTU = 69;
    private static final long TELEMETRY_REFRESH_QUIET_MS = 30_000L;
    private static final long TELEMETRY_REFRESH_RETRY_MS = 5_000L;
    /** Ask Helper 69 for one fresh frame as soon as ANCS reaches READY. */
    private static final long TELEMETRY_INITIAL_REFRESH_MS = 100L;
    /** Android P unregisters clientIf asynchronously after close(); keep the process lease fenced. */
    private static final long REGISTERED_GATT_RETIRE_SETTLE_MS = 2_000L;
    /** Passive teardown observation only; never issues another connect or resets its deadline. */
    private static final long QUARANTINED_REGISTRATION_PROBE_INTERVAL_MS = 1_000L;
    private static final long ANCS_CONTROL_WRITE_RETRY_BASE_MS = 80L;
    private static final long ANCS_CONTROL_WRITE_RETRY_MAX_MS = 640L;
    /**
     * C5 is an optional bulk channel.  Helper 68 exposes write-without-response so Android 9
     * never waits for the callback which the ECARX stack occasionally drops.  A short local
     * settle window preserves the single ATT slot while keeping ANCS strictly higher priority.
     */
    private static final long CAR_REMOTE_NO_RESPONSE_SETTLE_MS = 60L;
    private static final long CAR_REMOTE_INTER_FRAME_MS = 40L;
    private static final long CAR_REMOTE_CATALOG_GAP_MS = 140L;
    private static final long CAR_REMOTE_RECENT_PULSE_MS = 1_000L;
    private static final long CAR_REMOTE_ANCS_PAUSE_MS = 250L;
    private static final int CAR_REMOTE_REJECT_LIMIT = 5;
    private static final long CAR_REMOTE_RETRY_BASE_MS = 80L;
    private static final long CAR_REMOTE_BACKOFF_MIN_MS = 2_000L;
    private static final long CAR_REMOTE_BACKOFF_MAX_MS = 30_000L;
    private static final long CAR_REMOTE_SYNC_GRACE_MS = 2_000L;
    private static final long CAR_REMOTE_SLOW_MS = 250L;
    private static final int PLATFORM_DIAGNOSTIC_LIMIT = 2_048;
    private static final int RETRY_JITTER_PERCENT = 20;
    private static final int CACHE_REFRESH_FAILURE_THRESHOLD = 2;
    private static final UUID GENERIC_ATTRIBUTE_SERVICE =
            UUID.fromString("00001801-0000-1000-8000-00805f9b34fb");
    private static final UUID SERVICE_CHANGED =
            UUID.fromString("00002a05-0000-1000-8000-00805f9b34fb");
    private static final UUID BATTERY_SERVICE =
            UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb");
    private static final UUID BATTERY_LEVEL =
            UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb");
    private static final UUID BATTERY_LEVEL_STATUS =
            UUID.fromString("00002bed-0000-1000-8000-00805f9b34fb");

    private enum RawOperation {
        DISCOVER,
        READ_PEER_PROOF,
        READ_BATTERY_STATUS,
        READ_BATTERY_LEVEL,
        SUBSCRIBE_BATTERY_STATUS,
        SUBSCRIBE_BATTERY_LEVEL,
        SUBSCRIBE_ROUTE_CONTROL,
        SUBSCRIBE_TELEMETRY,
        SUBSCRIBE_SERVICE_CHANGED,
        SUBSCRIBE_NOTIFICATION_SOURCE,
        SUBSCRIBE_DATA_SOURCE,
        WRITE_CONTROL_POINT,
        WRITE_ROUTE_CONTROL,
        /** Helper 52 R request; appended so historical operation ordinals stay stable. */
        REQUEST_TELEMETRY,
        /** Helper 53 C5 subscription and Android-to-Helper response write. */
        SUBSCRIBE_CAR_REMOTE,
        WRITE_CAR_REMOTE
    }

    private enum RoutineStage {
        NONE,
        HELLO_WRITE,
        PROOF_READ,
        CONFIRM_WRITE,
        ACK_READ,
        PROVEN
    }

    private static final class PendingGattOperation {
        final RawOperation type;
        final BleRouteToken routeToken;
        final AncsRequestTokenV2 ancsRequest;
        final BluetoothGattCharacteristic characteristic;
        final BluetoothGattDescriptor descriptor;
        final ControlTransmit controlTransmit;
        final ControlCompletion controlCompletion;
        final byte[] carRemoteFrame;
        final long startedElapsedMs = SystemClock.elapsedRealtime();

        PendingGattOperation(RawOperation type, BleRouteToken routeToken,
                             AncsRequestTokenV2 ancsRequest,
                             BluetoothGattCharacteristic characteristic,
                             BluetoothGattDescriptor descriptor) {
            this.type = type;
            this.routeToken = routeToken;
            this.ancsRequest = ancsRequest;
            this.characteristic = characteristic;
            this.descriptor = descriptor;
            this.controlTransmit = null;
            this.controlCompletion = null;
            this.carRemoteFrame = null;
        }

        PendingGattOperation(ControlTransmit controlTransmit,
                             ControlCompletion controlCompletion,
                             BluetoothGattCharacteristic characteristic) {
            this.type = RawOperation.WRITE_ROUTE_CONTROL;
            this.routeToken = null;
            this.ancsRequest = null;
            this.characteristic = characteristic;
            this.descriptor = null;
            this.controlTransmit = Objects.requireNonNull(controlTransmit, "controlTransmit");
            this.controlCompletion = Objects.requireNonNull(controlCompletion,
                    "controlCompletion");
            this.carRemoteFrame = null;
        }

        PendingGattOperation(byte[] carRemoteFrame,
                             BluetoothGattCharacteristic characteristic) {
            this.type = RawOperation.WRITE_CAR_REMOTE;
            this.routeToken = null;
            this.ancsRequest = null;
            this.characteristic = characteristic;
            this.descriptor = null;
            this.controlTransmit = null;
            this.controlCompletion = null;
            this.carRemoteFrame = Objects.requireNonNull(carRemoteFrame, "carRemoteFrame");
        }
    }

    private static final class GattOwner {
        final BleRouteToken ownerToken;
        final BluetoothDevice device;
        SelectedBondIdentityResolverV2.Candidate bondAttribution;
        volatile BluetoothGatt gatt;
        long connectGattStartedAtMillis;
        long diagnosticClockOffset;
        final AncsBluetoothCaptureV2.Samples evidenceSamples = new AncsBluetoothCaptureV2.Samples();
        final AncsConnectionAttemptV2 connectionAttempt = new AncsConnectionAttemptV2();
        long disconnectRequestedAtMillis;
        boolean callbackObserved;
        /** A positive Android clientIf proves that close() can unregister this exact owner. */
        boolean registrationProven;
        boolean connected;
        boolean closing;
        boolean waitingForProcessGate;
        boolean quarantinedBeforeRegistration;
        boolean cacheRefreshRequested;
        // Discovery may succeed with stale handles. Count actual failed C4/H accesses on
        // this client until proof succeeds, independently of service-list completeness.
        int routineInvalidHandles;
        boolean retirementSettleRequested;
        boolean replayBoostAttempted;
        Runnable replayBoostReset;
        long manualPublicationAt = -1L;
        boolean registrationProbeStarted;
        long registrationProbeDeadlineMillis;
        int registrationProbeReads;
        Runnable registrationProbeTask;

        GattOwner(BleRouteToken ownerToken, BluetoothDevice device,
                  SelectedBondIdentityResolverV2.Candidate bondAttribution) {
            this.ownerToken = ownerToken;
            this.device = device;
            this.bondAttribution = bondAttribution;
        }
    }

    /** Immutable result of the only Keystore-backed enrollment read for one route epoch. */
    private static final class EnrollmentRecords {
        final IphoneLeEnrollmentRecordV2 pending;
        final IphoneLeEnrollmentRecordV2 active;
        final String failure;

        EnrollmentRecords(IphoneLeEnrollmentRecordV2 pending,
                          IphoneLeEnrollmentRecordV2 active, String failure) {
            this.pending = pending;
            this.active = active;
            this.failure = failure == null ? "" : failure;
        }
    }

    private static final class PendingHelperIdentity {
        final BleRouteToken token;
        final IphoneBlePeerProof proof;
        final BleRouteTransition<AndroidCentralRoute.State> acceptedTransition;
        final IphoneTransportSessionListenerV2 sessionListener;
        Runnable deadline;

        PendingHelperIdentity(
                BleRouteToken token,
                IphoneBlePeerProof proof,
                BleRouteTransition<AndroidCentralRoute.State> acceptedTransition,
                IphoneTransportSessionListenerV2 sessionListener) {
            this.token = token;
            this.proof = proof;
            this.acceptedTransition = acceptedTransition;
            this.sessionListener = sessionListener;
        }
    }

    /** One immutable scan callback identity per explicit-bootstrap owner generation. */
    private final class ScanAttempt extends ScanCallback {
        final BleRouteToken token;
        final BluetoothLeScanner exactScanner;
        final EnrolledScanStatsV2 stats = new EnrolledScanStatsV2();
        final long startedNanos = SystemClock.elapsedRealtimeNanos();
        boolean retired;

        ScanAttempt(BleRouteToken token, BluetoothLeScanner exactScanner) {
            this.token = token;
            this.exactScanner = exactScanner;
        }

        @Override public void onScanResult(int callbackType, ScanResult result) {
            dispatchMain(() -> handleScanResult(this, result));
        }

        @Override public void onBatchScanResults(List<ScanResult> results) {
            if (results == null) return;
            for (ScanResult result : results) {
                dispatchMain(() -> handleScanResult(this, result));
            }
        }

        @Override public void onScanFailed(int errorCode) {
            long received = SystemClock.elapsedRealtime();
            dispatchMain(() -> {
                try {
                    long now = SystemClock.elapsedRealtime();
                    boolean current = isCurrentScanAttempt(this);
                    long skipped = diagnosticRate.acquire("scan_error:" + current, now, 1000L);
                    if (skipped >= 0L) {
                        appendDiagnostic("ancs-bt-error", "event=SCAN, status=" + errorCode
                                + ", status_name=" + AncsBluetoothErrorV2.scanName(errorCode)
                                + ", received_ms=" + received + ", queue_delay_ms=" + Math.max(0L, now - received)
                                + ", scan_age_ms=" + Math.max(0L, received - startedNanos / 1_000_000L)
                                + ", scan_ref=" + token + ", current_scan=" + current
                                + ", suppressed=" + skipped + ", cause=unknown");
                    }
                } catch (RuntimeException ignored) {
                    diagnosticSinkFailures.incrementAndGet();
                }
                handleScanFailure(this, errorCode);
            });
        }
    }

    private final Context context;
    private final Preferences preferences;
    private final Handler main;
    /** Android Keystore can block for seconds on KX11; it must never run in a BLE/UI callback. */
    private final ExecutorService enrollmentIo = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "NatroAncsEnrollment");
        thread.setDaemon(true);
        return thread;
    });
    private final BluetoothManager manager;
    private final BluetoothAdapter adapter;
    private final SelectedBondAttributionV2 bondAttribution;
    private final AncsConsumerCoreV2 ancs = new AncsConsumerCoreV2();
    private final AncsDeliveryTraceV2 ancsTrace = new AncsDeliveryTraceV2();
    private final AncsRequestDiagnosticsV2 ancsRequestTrace =
            new AncsRequestDiagnosticsV2(this::reportAncsRequestDiagnostic);
    private final AncsCallbackDiagnosticsV2 callbackDiagnostics = new AncsCallbackDiagnosticsV2();
    private final AncsDiagnosticRateLimitV2 diagnosticRate = new AncsDiagnosticRateLimitV2();
    private final java.util.concurrent.atomic.AtomicLong diagnosticSinkFailures =
            new java.util.concurrent.atomic.AtomicLong();
    // Weak, diagnostic-only attribution: no retained wrapper, registration lease or trust grant.
    private static final class CallbackOwnerRecord {
        final java.lang.ref.WeakReference<BluetoothGatt> wrapper;
        final BleRouteToken token;
        CallbackOwnerRecord(BluetoothGatt gatt, BleRouteToken token) {
            this.wrapper = new java.lang.ref.WeakReference<>(gatt); this.token = token;
        }
    }
    private final java.util.ArrayDeque<CallbackOwnerRecord> callbackOwners =
            new java.util.ArrayDeque<>();
    private long diagnosticCallbackId;
    private final SecureRandom enrollmentRandom = new SecureRandom();
    private final Map<BleRouteToken, Runnable> routeTimers = new HashMap<>();
    private final Map<AncsRequestTokenV2, Runnable> requestTimers = new HashMap<>();
    private final Map<ControlTransmit, Runnable> controlRetryTimers = new HashMap<>();
    private final ExactCallbackAttemptFenceV2<ScanAttempt> scanAttemptFence =
            new ExactCallbackAttemptFenceV2<>();

    private volatile AndroidCentralRoute.State state;
    private volatile IphoneTransportSessionListenerV2 listener;
    private IphoneTransportStartRequest startRequest;
    private BluetoothLeScanner scanner;
    private BleRouteToken scanToken;
    private boolean scanRunning;
    private ScanAttempt scanAttempt;
    private BluetoothDevice matchedBootstrapDevice;
    private SelectedBondIdentityResolverV2.Candidate matchedBootstrapAttribution;
    private volatile GattOwner owner;
    // Only the route FIFO changes the slot. Binder may snapshot its identity on receipt.
    private volatile PendingGattOperation pendingGatt;
    private BluetoothGattCharacteristic telemetryCharacteristic;
    private BleRouteToken telemetrySubscriptionToken;
    private BluetoothGattCharacteristic carRemoteCharacteristic;
    private BleRouteToken carRemoteSubscriptionToken;
    private final CarRemoteFrameQueueV1 carRemoteWrites = new CarRemoteFrameQueueV1();
    private Runnable carRemoteSubscribeTimer;
    private Runnable carRemoteDrainTimer;
    private Runnable carRemoteWriteSettleTimer;
    private int carRemoteWriteTimeouts;
    private long carRemoteRetryNotBeforeMillis;
    private long carRemoteNoResponseWrites;
    // Route-worker timestamps. No-response callbacks are hints about Android's local
    // queue only. Neither absence nor arrival acknowledges a command at the peer.
    private long carRemoteSubmittedAt = -1L;
    private long carRemoteLastPulseAt = -1L;
    private long carRemoteRejectedStateAt = -1L;
    private boolean carRemotePulseUsed;
    private Runnable telemetryRefreshTimer;
    private AncsRequestTokenV2 deferredAncsRequest;
    private byte[] deferredAncsValue;
    private Runnable deferredAncsDrainTimer;
    private int ancsControlSynchronousRejects;
    private BluetoothGattCharacteristic batteryStatusCharacteristic;
    private BluetoothGattCharacteristic batteryLevelCharacteristic;
    private int batteryProbeStage;
    private int batteryProbeRetries;
    private int cacheSensitiveFailures;
    private Runnable batteryProbeTimer;
    private IphoneLeEnrollmentRecordV2 enrollmentRecord;
    private IphoneLeEnrollmentRecordV2 pendingEnrollmentRecord;
    private IphoneLeEnrollmentRecordV2 activeEnrollmentRecord;
    private boolean enrollmentRecordPending;
    private boolean clearStalePendingAfterActiveProof;
    private IphoneLeEnrollmentProtocolV2.RoutineSession routineSession;
    private BluetoothGattCharacteristic routineCharacteristic;
    private byte[] routineHello;
    private byte[] routineConfirm;
    private BleRouteToken routineRouteToken;
    private BleRouteToken pendingMtuDiscoveryToken;
    private RoutineStage routineStage = RoutineStage.NONE;
    private boolean routineMtuReady;
    private AncsSessionTokenV2 ancsSession;
    private final MonotonicSessionCursorV2 ancsSessionCursor =
            new MonotonicSessionCursorV2();
    private Runnable replayQuietTimer;
    private long replayQuietGeneration;
    private boolean ingressFrozen;
    private IphoneRoleControlV2 lastInboundCloseRequest;
    private IphoneRoleControlV2 lastOutboundControl;
    private Owner restorationOwner;
    private RestorationDrainCompletion restorationCompletion;
    private boolean restorationTerminalReported;
    private BleRouteEpoch radioOffTerminalEpoch;
    private boolean radioResetProven;
    private BleRouteEpoch deferredStopTerminalEpoch;
    private final Object processGateDrainWaiter = new Object();
    private final Object restorationGateWaiter = new Object();
    private boolean processGateDrainRetained;
    private PendingHelperIdentity pendingHelperIdentity;
    private boolean selectedPhonePresencePending;
    // Classic may be reported after start() but before the background enrollment read returns.
    // This is only a short-lived liveness hint, never enrollment or permission to connect.
    private boolean enrollmentReadPending;
    private long enrollmentPresenceAt = -1L;
    private final RecoveryPresenceBudgetV2 recoveryPresenceBudget = new RecoveryPresenceBudgetV2();
    private long enrollmentLoadGeneration;
    private boolean closed;

    public AndroidCentralTransportV2(Context context) {
        this(context, new Preferences(context), SelectedBondAttributionV2.STRICT_PUBLIC_API);
    }

    public AndroidCentralTransportV2(Context context, Preferences preferences) {
        this(context, preferences, SelectedBondAttributionV2.STRICT_PUBLIC_API);
    }

    public AndroidCentralTransportV2(Context context,
                                     SelectedBondAttributionV2 bondAttribution) {
        this(context, new Preferences(context), bondAttribution);
    }

    public AndroidCentralTransportV2(Context context, Preferences preferences,
                                     SelectedBondAttributionV2 bondAttribution) {
        this.context = Objects.requireNonNull(context, "context").getApplicationContext();
        this.preferences = Objects.requireNonNull(preferences, "preferences");
        this.bondAttribution = Objects.requireNonNull(bondAttribution, "bondAttribution");
        // Shared across adapter replacements: no leaked looper per reconnect/epoch.
        this.main = new Handler(RouteWorker.THREAD.getLooper());
        this.manager =
                (BluetoothManager) this.context.getSystemService(Context.BLUETOOTH_SERVICE);
        this.adapter = manager == null ? null : manager.getAdapter();
    }

    @Override public IphoneBleMode mode() {
        return IphoneBleMode.ANDROID_CENTRAL;
    }

    @Override public void start(IphoneTransportStartRequest request,
                                IphoneTransportSessionListenerV2 listener) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(listener, "listener");
        main.post(() -> startOnMain(request, listener));
    }

    @Override public void stop(BleRouteEpoch epoch, IphoneTransportStopReason reason) {
        Objects.requireNonNull(epoch, "epoch");
        Objects.requireNonNull(reason, "reason");
        main.post(() -> {
            retirePendingEnrollmentLoad(epoch);
            stopOnMain(epoch, reason);
        });
    }

    @Override public void sendCarRemoteFrame(byte[] frame) {
        if (frame == null || frame.length != 20) return;
        byte[] exact = frame.clone();
        main.post(() -> {
            if (closed || ingressFrozen || state == null || !state.isReady()) return;
            CarRemoteFrameQueueV1.OfferResult result = carRemoteWrites.offer(exact);
            if (result == CarRemoteFrameQueueV1.OfferResult.REJECTED_INVALID) return;
            if (result == CarRemoteFrameQueueV1.OfferResult.REJECTED_PRESSURE) {
                reportError(IphoneTransportErrorV2.Kind.PROTOCOL,
                        "C5 protected output queue reached its hard limit", true);
                return;
            }
            long quarantineRemaining = Math.max(0L, carRemoteRetryNotBeforeMillis
                    - SystemClock.elapsedRealtime());
            scheduleCarRemoteDrain(quarantineRemaining);
        });
    }

    @Override public void checkHelperPublication(IphoneTransportStatusV2 observed) {
        main.post(() -> {
            GattOwner exact = owner;
            if (closed || ingressFrozen || state == null || exact == null || exact.closing
                    || observed == null || observed != publishedStatus || !state.helperServiceMissing()
                    || pendingGatt != null || !exact.connected || !exact.registrationProven
                    || !ProcessGattRegistrationGateV2.owns(exact)
                    || !exact.ownerToken.sameOwner(state.expected)) return;
            long now = SystemClock.elapsedRealtime();
            if (exact.manualPublicationAt >= 0 && now - exact.manualPublicationAt < 2_000L) return;
            BleRouteTransition<AndroidCentralRoute.State> probe =
                    AndroidCentralRoute.manualPublicationCheck(state, state.expected);
            if (probe.accepted) {
                exact.manualPublicationAt = now;
                apply(probe);
            }
        });
    }

    @Override public void selectedPhonePresent() {
        long observedAt = SystemClock.elapsedRealtime();
        main.post(() -> {
            if (closed || ingressFrozen || state == null) {
                if (!closed && !ingressFrozen && enrollmentReadPending && state == null) {
                    enrollmentPresenceAt = observedAt;
                    diagnosticDecision("presence_deferred", "enrollment_loading", "pending=true");
                    return;
                }
                diagnosticDecision("presence_ignored", closed ? "closed"
                        : ingressFrozen ? "frozen" : "no_state", "");
                return;
            }
            if (state.isReady()) {
                diagnosticDecision("presence_ignored", "already_ready", "");
                return;
            }
            selectedPhonePresencePending = true;
            applySelectedPhonePresenceIfPossible();
        });
    }

    /** Radio-off is terminal for this activation; radio-on must call start with a fresh epoch. */
    @Override public void radioOff(BleRouteEpoch epoch) {
        Objects.requireNonNull(epoch, "epoch");
        main.post(() -> {
            if (startRequest != null && !epoch.equals(startRequest.epoch)) return;
            retirePendingEnrollmentLoad(epoch);
            enrolledRecovery.clearFor(epoch);
            radioResetProven = true;
            ingressFrozen = true;
            selectedPhonePresencePending = false;
            cancelAllTimers();
            stopBootstrapScanForFreeze();
            ProcessGattRegistrationGateV2.radioReset();
            if (state != null && state.epoch.equals(epoch)) {
                BleRouteTransition<AndroidCentralRoute.State> transition =
                        AndroidCentralRoute.radioOff(state, epoch);
                if (transition.accepted) {
                    radioOffTerminalEpoch = epoch;
                    apply(transition);
                } else {
                    deferredStopTerminalEpoch = epoch;
                }
            }
            if (owner != null) finishGattClose();
            maybeCompleteTeardown();
        });
    }

    /** Called only from an explicit bond/authorization state change observation. */
    public void authorizationChanged(BleRouteEpoch epoch) {
        Objects.requireNonNull(epoch, "epoch");
        main.post(() -> {
            if (state != null && state.epoch.equals(epoch) && state.expected != null) {
                apply(AndroidCentralRoute.authorizationChanged(state, state.expected));
            }
        });
    }

    @Override public IphoneTransportStatusV2 status() {
        AndroidCentralRoute.State snapshot = state;
        if (snapshot == null) return null;
        return toStatus(snapshot);
    }

    @Override public void close() {
        main.post(() -> {
            closed = true;
            enrollmentLoadGeneration++;
            enrollmentIo.shutdownNow();
            selectedPhonePresencePending = false;
            ProcessGattRegistrationGateV2.cancelWaiter(restorationGateWaiter);
            ProcessGattRegistrationGateV2.cancelWaiter(processGateDrainWaiter);
            processGateDrainRetained = false;
            if (state != null) {
                stopOnMain(state.epoch, IphoneTransportStopReason.APP_SHUTDOWN);
            } else {
                cancelAllTimers();
            }
        });
    }

    /** Number consumed by the role-switch coordinator's independent localOwnersZero gate. */
    public int appOwnedGattCount() {
        return owner == null && !ProcessGattRegistrationGateV2.isHeld() ? 0 : 1;
    }

    @Override public void prepareRestorationDrain(
            Owner source, RestorationDrainCompletion completion) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(completion, "completion");
        main.post(() -> {
            boolean success = source.role() == Role.HELPER_PERIPHERAL_ANDROID_CENTRAL
                    && state == null && owner == null && !scanRunning
                    && restorationOwner == null && !closed;
            if (success) {
                restorationOwner = source;
                restorationCompletion = completion;
                restorationTerminalReported = false;
                ingressFrozen = true;
                ProcessGattRegistrationGateV2.whenFreeForDrain(
                        restorationGateWaiter,
                        () -> dispatchMain(() -> completeRestorationPrepared(
                                source, completion)));
                return;
            }
            main.post(() -> completion.onPrepared(source, success));
        });
    }

    private void completeRestorationPrepared(
            Owner source, RestorationDrainCompletion completion) {
        if (!source.equals(restorationOwner) || restorationCompletion != completion
                || closed) return;
        if (!ProcessGattRegistrationGateV2.ownsDrainReservation(
                restorationGateWaiter)) return;
        main.post(() -> completion.onPrepared(source, true));
    }

    @Override public void freezeIngress(Owner source, FreezeCompletion completion) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(completion, "completion");
        main.post(() -> {
            FreezeResult result = FreezeResult.FAILED;
            if (ownsSwitchSource(source)) {
                ingressFrozen = true;
                cancelAllTimers();
                stopBootstrapScanForFreeze();
                clearTelemetrySubscription();
                clearCarRemoteChannel();
                closeAncsSession();
                if (owner != null && owner.connected
                        && state != null && state.isReady()) {
                    result = FreezeResult.FROZEN_WITH_REMOTE_CONTROL;
                } else {
                    // A disconnected/reconnecting wrapper is local drainable state, not a
                    // proven remote owner. Let same-role recovery retire it cleanly.
                    result = FreezeResult.FROZEN_NO_REMOTE_OWNER;
                }
            }
            FreezeResult exactResult = result;
            main.post(() -> completion.onFrozen(source, exactResult));
        });
    }

    @Override public void transmitControl(ControlTransmit transmit,
                                          ControlCompletion completion) {
        Objects.requireNonNull(transmit, "transmit");
        Objects.requireNonNull(completion, "completion");
        main.post(() -> transmitControlOnMain(transmit, completion));
    }

    @Override public void scheduleControlRetry(ControlTransmit transmit,
                                               RetryDue callback) {
        Objects.requireNonNull(transmit, "transmit");
        Objects.requireNonNull(callback, "callback");
        main.post(() -> {
            cancelControlRetryOnMain(transmit);
            long now = android.os.SystemClock.elapsedRealtime();
            long remaining = Math.max(0L, transmit.stopDeadlineMillis() - now);
            long delay = Math.min(CONTROL_RETRY_DELAY_MS, remaining);
            Runnable due = () -> {
                controlRetryTimers.remove(transmit);
                callback.onDue(transmit);
            };
            controlRetryTimers.put(transmit, due);
            main.postDelayed(due, delay);
        });
    }

    @Override public void cancelControlRetry(ControlTransmit transmit) {
        Objects.requireNonNull(transmit, "transmit");
        main.post(() -> cancelControlRetryOnMain(transmit));
    }

    @Override public void beginConfirmedModeSwitchStop(Owner source) {
        Objects.requireNonNull(source, "source");
        main.post(() -> {
            if (source.equals(restorationOwner) && restorationCompletion != null) {
                if (!restorationTerminalReported && owner == null && !scanRunning) {
                    restorationTerminalReported = true;
                    RestorationDrainCompletion exact = restorationCompletion;
                    main.post(() -> exact.onLocalTerminal(source));
                }
                return;
            }
            if (ownsSwitchSource(source) && state != null) {
                stopOnMain(state.epoch, IphoneTransportStopReason.MODE_SWITCH);
                maybeCompleteTeardown();
            }
        });
    }

    @Override public int appOwnedOwnerCount(Owner source) {
        return ownsSwitchSource(source) ? appOwnedGattCount() : 1;
    }

    private void stopOnMain(BleRouteEpoch epoch, IphoneTransportStopReason reason) {
        diagnosticDecision("route_stop", reason.name(), callbackDiagnostics.snapshot());
        if (state == null || !state.epoch.equals(epoch)) return;
        BleRouteTransition<AndroidCentralRoute.State> transition =
                AndroidCentralRoute.stop(state, epoch, reason.name());
        apply(transition);
        if (transition.accepted && transition.state.phase == AndroidCentralRoute.Phase.STOPPING) {
            // A FAILED attempt can already have no scan/GATT owner. No platform callback is
            // coming in that case; complete only through the existing exact-owner/drain proof.
            maybeCompleteTeardown();
            return;
        }
        if (!transition.accepted
                || transition.state.phase != AndroidCentralRoute.Phase.FAILED) return;

        // CONNECTING/WAIT_* may still have private clientIf==0. Keep the exact wrapper and the
        // process lease quarantined until a callback or bounded positive-clientIf probe proves
        // that close() can unregister this exact wrapper.
        deferredStopTerminalEpoch = epoch;
        cancelAllTimers();
        GattOwner exact = owner;
        if (exact == null) {
            maybeCompleteTeardown();
            return;
        }
        if (exact.waitingForProcessGate
                && !ProcessGattRegistrationGateV2.owns(exact)) {
            ProcessGattRegistrationGateV2.cancelWaiter(exact);
            owner = null;
            maybeCompleteTeardown();
            return;
        }
        exact.closing = true;
        if (!exact.registrationProven) {
            exact.quarantinedBeforeRegistration = true;
            armQuarantinedRegistrationProbe(exact);
        } else {
            retireRegisteredGattOwner(exact);
        }
    }

    private void startOnMain(IphoneTransportStartRequest request,
                             IphoneTransportSessionListenerV2 newListener) {
        assertMain();
        if (closed) {
            newListener.onError(new IphoneTransportErrorV2(mode(), request.epoch,
                    IphoneTransportErrorV2.Kind.TEARDOWN,
                    "transport instance is closed", false));
            return;
        }
        if (restorationOwner != null) {
            newListener.onError(new IphoneTransportErrorV2(mode(), request.epoch,
                    IphoneTransportErrorV2.Kind.TEARDOWN,
                    "restoration drain owns this adapter instance", false));
            return;
        }
        if (processGateDrainRetained) {
            newListener.onError(new IphoneTransportErrorV2(mode(), request.epoch,
                    IphoneTransportErrorV2.Kind.TEARDOWN,
                    "terminal drain adapter must be disposed before a fresh activation", false));
            return;
        }
        boolean reusableTerminal = state == null
                || state.phase == AndroidCentralRoute.Phase.STOPPED
                || ((state.phase == AndroidCentralRoute.Phase.FAILED
                        || state.phase == AndroidCentralRoute.Phase.WAIT_RADIO)
                    && owner == null && !scanRunning);
        if (!reusableTerminal) {
            newListener.onError(new IphoneTransportErrorV2(mode(), request.epoch,
                    IphoneTransportErrorV2.Kind.PROTOCOL,
                    "start rejected while another route epoch owns the adapter", false));
            return;
        }
        this.listener = newListener;
        this.startRequest = request;
        enrolledRecovery.activate(request.epoch, request.acquisitionMode,
                PackageReplaceBleRecoveryGate::claimRecentReplacement);
        resetRoutineAuthState();
        this.ingressFrozen = false;
        clearTelemetrySubscription();
        clearCarRemoteChannel();
        this.lastInboundCloseRequest = null;
        this.lastOutboundControl = null;
        this.radioOffTerminalEpoch = null;
        this.radioResetProven = false;
        this.deferredStopTerminalEpoch = null;
        this.selectedPhonePresencePending = false;
        cancelHelperIdentityCommit();
        startRouteAfterEnrollmentLoad(request, newListener);
    }

    /**
     * Loads one validated snapshot on a private worker. Only a temporarily unavailable
     * encrypted slot is reread, before any GATT or proof has been attempted.
     *
     * <p>The field log captured Android Keystore blocking the main looper for eight seconds from
     * {@code handleScanResult}. Besides freezing the UI, that also delayed GATT deadlines. Route
     * state therefore starts only after an immutable snapshot has returned to the main FIFO; all
     * later connect and scan callbacks consume that snapshot without touching preferences.</p>
     */
    private void startRouteAfterEnrollmentLoad(
            IphoneTransportStartRequest request,
            IphoneTransportSessionListenerV2 exactListener) {
        long generation = ++enrollmentLoadGeneration;
        enrollmentPresenceAt = -1L;
        enrollmentReadPending = false;
        if (request.acquisitionMode != IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) {
            apply(AndroidCentralRoute.start(request));
            return;
        }
        enrollmentReadPending = true;
        loadEnrollmentAttempt(request, exactListener, generation, 0);
    }

    private void loadEnrollmentAttempt(IphoneTransportStartRequest request,
                                       IphoneTransportSessionListenerV2 exactListener,
                                       long generation, int attempt) {
        if (!currentEnrollmentLoad(request, exactListener, generation)) return;
        try {
            enrollmentIo.execute(() -> {
                EnrollmentRecords records = readEnrollmentRecords(
                        request.selectedSystemBondAddress, request.helperInstallationId);
                main.post(() -> {
                    if (!currentEnrollmentLoad(request, exactListener, generation)) return;
                    long delay = EnrolledHelperRecovery.retryDelay(records.failure, attempt);
                    try {
                        exactListener.onPlatformDiagnostic(mode(), request.epoch,
                                "enrollment_load attempt=" + (attempt + 1)
                                + ", result=" + (records.failure.isEmpty() ? "available" : records.failure)
                                + ", retry_ms=" + delay);
                    } catch (RuntimeException ignored) {
                        diagnosticSinkFailures.incrementAndGet();
                    }
                    if (delay > 0L && main.postDelayed(
                            () -> loadEnrollmentAttempt(request, exactListener, generation, attempt + 1),
                            delay)) return;
                    enrollmentReadPending = false;
                    if (!records.failure.isEmpty()) {
                        enrollmentLoadFailed(request, exactListener, records.failure);
                        return;
                    }
                    installEnrollmentRecords(records);
                    apply(AndroidCentralRoute.start(request));
                });
            });
        } catch (RuntimeException unavailable) {
            enrollmentReadPending = false;
            enrollmentLoadFailed(request, exactListener, EnrolledHelperRecovery.UNAVAILABLE);
        }
    }

    private boolean currentEnrollmentLoad(IphoneTransportStartRequest request,
                                          IphoneTransportSessionListenerV2 exactListener,
                                          long generation) {
        return !closed && !ingressFrozen && enrollmentReadPending && generation == enrollmentLoadGeneration
                && startRequest == request && listener == exactListener;
    }

    private void enrollmentLoadFailed(IphoneTransportStartRequest request,
                                      IphoneTransportSessionListenerV2 exactListener, String reason) {
        enrollmentPresenceAt = -1L;
        // The coordinator treats a terminal error from the current STARTING slot as a
        // failed target. Never create a GATT, perform a blind scan or replace either slot.
        exactListener.onError(new IphoneTransportErrorV2(mode(), request.epoch,
                EnrolledHelperRecovery.UNAVAILABLE.equals(reason)
                        ? IphoneTransportErrorV2.Kind.ENROLLMENT_UNAVAILABLE
                        : IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED,
                "enrollment_load " + reason, false));
    }

    private void retirePendingEnrollmentLoad(BleRouteEpoch epoch) {
        if (!enrollmentReadPending || startRequest == null || !epoch.equals(startRequest.epoch)) return;
        enrollmentLoadGeneration++;
        enrollmentReadPending = false;
        enrollmentPresenceAt = -1L;
        // No route effects have run yet. Supply just the reducer state so the ordinary
        // stop/radio-off path can still prove zero owners and terminate this exact slot.
        state = AndroidCentralRoute.start(startRequest).state;
    }

    private void apply(BleRouteTransition<AndroidCentralRoute.State> transition) {
        assertMain();
        if (transition == null || !transition.accepted) {
            diagnosticDecision("transition_ignored", transition == null ? "null_transition"
                    : "stale_duplicate_or_invalid_phase", "result_phase="
                    + (transition == null ? "none" : transition.state.phase));
            return;
        }
        AndroidCentralRoute.Phase previous = state == null ? null : state.phase;
        state = transition.state;
        journalTransition(previous, transition);
        publishStatus();
        for (BleRouteEffect effect : transition.effects) execute(effect);
        applySelectedPhonePresenceIfPossible();
    }

    private final AncsRouteTimingV2 routeTiming = new AncsRouteTimingV2();

    private void journalTransition(
            AndroidCentralRoute.Phase previous,
            BleRouteTransition<AndroidCentralRoute.State> transition) {
        try {
            StringBuilder effects = new StringBuilder();
            for (BleRouteEffect effect : transition.effects) {
                if (effects.length() > 0) effects.append(',');
                effects.append(effect.type);
                if (effect.delayMillis > 0) effects.append('@').append(effect.delayMillis).append("ms");
            }
            AndroidCentralRoute.State next = transition.state;
            long now = SystemClock.elapsedRealtime();
            routeTiming.observe(next.epoch, next.phase, now);
            PhoneConnectionJournal.append("route-a-step",
                    "epoch=" + next.epoch + ", acquisition=" + next.acquisitionMode
                        + ", phase=" + String.valueOf(previous) + "→" + next.phase
                        + ", recovery=" + recoveryState(next.phase)
                        + ", owner=" + next.activeOwnerId
                        + ", operation=" + (next.expected == null
                                ? 0L : next.expected.operationId)
                        + ", failures=" + next.consecutiveFailures
                        + ", effects=" + (effects.length() == 0 ? "none" : effects)
                        + ", detail=" + next.detail + ", " + routeTiming.snapshot(now));
            if (next.phase == AndroidCentralRoute.Phase.READY && previous != next.phase)
                traceLifecycle("route_ready", "ready_is_not_notification_submission=true");
        } catch (RuntimeException unavailable) {
            diagnosticSinkFailures.incrementAndGet();
        }
    }

    /** Retains a pre-start Classic hint until the sole public wrapper can consume it. */
    private void applySelectedPhonePresenceIfPossible() {
        if (!selectedPhonePresencePending) return;
        if (state == null || closed || ingressFrozen) {
            diagnosticDecision("presence_deferred", closed ? "closed"
                    : ingressFrozen ? "frozen" : "no_state", "pending=true");
            return;
        }
        if (owner != null && owner.connectionAttempt.connectedReceiptPending()) {
            diagnosticDecision("presence_deferred", "connected_callback_queued", "");
            return;
        }
        switch (state.phase) {
            case CONNECTING:
                // A Classic edge may predate connectGatt. Positive registration is normal
                // progress; neither the failure probe nor the fallback may reassert a fresh call.
                if (!currentConnectionAttemptExpired(state, state.expected)) {
                    diagnosticDecision("presence_deferred", "current_connect_in_flight",
                            connectionRecoverySnapshot(SystemClock.elapsedRealtime()));
                    return;
                }
                // An expired attempt can use the same bounded recovery as its deadline.
            case WAIT_REASSERT:
            case WAIT_SYSTEM_CONNECTION:
                selectedPhonePresencePending = false;
                if (owner != null && state.phase == AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION
                        && owner.connectionAttempt.replacementScan(state.expected)) {
                    // On KX11 the queued Classic edge stopped the scan within milliseconds.
                    // Leave the original timer and exact LE wake active. Never replay this edge.
                    diagnosticDecision("presence_deferred", "replacement_waiting_for_le", "");
                    return;
                }
                if (owner != null && owner.connectionAttempt.waitingForPresence(state.expected)) {
                    // HFP stayed connected throughout the 3.8.9 failure series. In this
                    // window only fresh, connectable, enrolled LE presence can advance it.
                    diagnosticDecision("presence_deferred", "slow_series_waiting_for_le", "");
                    return;
                }
                if (!recoverRegisteredSilentGatt(state, state.expected)) {
                    BleRouteTransition<AndroidCentralRoute.State> prompt =
                            state.phase == AndroidCentralRoute.Phase.CONNECTING
                                    ? AndroidCentralRoute.selectedPhonePresent(state, true)
                                    : AndroidCentralRoute.selectedPhonePresent(state);
                    if (!prompt.accepted
                            && state.phase == AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION) {
                        long now = SystemClock.elapsedRealtime();
                        if (recoveryPresenceBudget.acquire(state.expected, now)) {
                            prompt = AndroidCentralRoute.systemConnectionRecoveryElapsed(
                                    state, state.expected);
                            reportPlatformDiagnostic(state.expected,
                                    "presence_wake after_fast_budget=true; sole wrapper retained");
                        } else {
                            diagnosticDecision("presence_suppressed", "recovery_budget",
                                    "remaining_ms=" + recoveryPresenceBudget.remainingMillis(
                                            state.expected, now));
                        }
                    }
                    diagnosticDecision("presence_decision", prompt.accepted ? "accepted"
                            : "phase_or_fast_budget", "next_phase=" + prompt.state.phase);
                    apply(prompt);
                }
                break;
            case WAIT_LATE_133:
            case DISCOVERING:
            case READY:
            case WAIT_RADIO:
            case STOPPING:
            case STOPPED:
            case FAILED:
                diagnosticDecision("presence_ignored", "progress_terminal_radio_or_ready", "");
                selectedPhonePresencePending = false;
                break;
            default:
                diagnosticDecision("presence_deferred", "acquisition_or_drain", "pending=true");
                // STARTUP_QUIET and the bounded drain/retry phases retain the liveness hint.
                break;
        }
    }

    private void execute(BleRouteEffect effect) {
        switch (effect.type) {
            case START_SCAN:
                startBootstrapScan(effect.token);
                break;
            case STOP_SCAN:
                stopBootstrapScan(effect.token);
                break;
            case CONNECT_SELECTED_BOND:
                connectSelectedBond(effect.token);
                break;
            case CONNECT_GATT:
                connectMatchedBootstrap(effect.token);
                break;
            case REASSERT_SAME_GATT:
                reassertSameGatt(effect.token);
                break;
            case CLOSE_GATT:
                closeGattOwner(effect.token, effect.detail);
                break;
            case DISCOVER_SERVICES:
                discoverServices(effect.token);
                break;
            case READ_PEER_PROOF:
                readPeerProof(effect.token);
                break;
            case SUBSCRIBE_ROUTE_CONTROL:
                subscribe(effect.token, RawOperation.SUBSCRIBE_ROUTE_CONTROL,
                        IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                        IphoneBleProtocolV2.CONTROL_CHARACTERISTIC, true);
                break;
            case SUBSCRIBE_TELEMETRY:
                subscribe(effect.token, RawOperation.SUBSCRIBE_TELEMETRY,
                        IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                        IphoneBleProtocolV2.TELEMETRY_CHARACTERISTIC, false);
                break;
            case SUBSCRIBE_GATT_SERVICE_CHANGED:
                subscribe(effect.token, RawOperation.SUBSCRIBE_SERVICE_CHANGED,
                        GENERIC_ATTRIBUTE_SERVICE, SERVICE_CHANGED, true);
                break;
            case SUBSCRIBE_ANCS_NOTIFICATION_SOURCE:
                subscribe(effect.token, RawOperation.SUBSCRIBE_NOTIFICATION_SOURCE,
                        AncsProtocol.SERVICE, AncsProtocol.NOTIFICATION_SOURCE, false);
                break;
            case SUBSCRIBE_ANCS_DATA_SOURCE:
                subscribe(effect.token, RawOperation.SUBSCRIBE_DATA_SOURCE,
                        AncsProtocol.SERVICE, AncsProtocol.DATA_SOURCE, false);
                break;
            case ARM_ANCS_PARSER:
                beginAncsSession(effect.token);
                break;
            case RESET_SESSION_STATE:
                clearTelemetrySubscription();
                clearCarRemoteChannel();
                closeAncsSession();
                // Only the attribute graph has expired. A connected owner's negotiated
                // MTU remains valid and Android need not emit a second MTU callback.
                if (state.phase == AndroidCentralRoute.Phase.DISCOVERING
                        && state.invalidHandleRediscoveries != 0
                        && readyForGattOperation(effect.token) && !owner.closing) {
                    resetRoutineExchange();
                } else {
                    resetRoutineConnectionState();
                }
                if (pendingGatt == null
                        || pendingGatt.type != RawOperation.WRITE_ROUTE_CONTROL) {
                    pendingGatt = null;
                }
                break;
            case ARM_DEADLINE:
                armRouteTimer(effect.token, effect.delayMillis);
                break;
            case ARM_RETRY:
                armRouteTimer(effect.token, jitterRetryDelay(effect.delayMillis));
                break;
            case CANCEL_DEADLINE:
                cancelRouteTimer(effect.token);
                break;
            case REPORT_NOTIFICATIONS_ONLY:
                if (ancsSession != null) applyAncsEffects(ancs.subscriptionsReady(ancsSession));
                traceLifecycle("notifications_only", "same_verified_link=true, helper_ready=false");
                break;
            case REPORT_READY:
                cacheSensitiveFailures = 0;
                if (ancsSession != null) {
                    applyAncsEffects(ancs.subscriptionsReady(ancsSession));
                }
                scheduleTelemetryRefreshAfter(TELEMETRY_INITIAL_REFRESH_MS);
                // The one-shot telemetry request owns the acknowledged ATT slot first. C5 is
                // optional and starts a fraction later without delaying ANCS readiness.
                scheduleCarRemoteSubscribe(effect.token, 250L);
                scheduleStandardBatteryMonitoring(1_500L);
                break;
            case REPORT_HELPER_ID_LEARNED:
                if (listener != null) listener.onHelperInstallationIdLearned(effect.detail);
                break;
            case REPORT_LOCAL_TERMINAL:
                if (listener != null && state != null) {
                    listener.onLocalTerminal(mode(), state.epoch);
                }
                break;
            case REPORT_ERROR:
                reportError(IphoneTransportErrorV2.Kind.GATT, effect.detail, true);
                break;
            case REPORT_DOWN:
            case OPEN_GATT_SERVER:
            case ADD_V2_SERVER_SERVICE:
            case CLOSE_GATT_SERVER:
            case START_ADVERTISING:
            case STOP_ADVERTISING:
            case BIND_INBOUND_PEER:
            case DISCONNECT_INBOUND_PEER:
            case OBSERVE_REVERSE_CLIENT:
            case CLOSE_REVERSE_CLIENT:
            case DISCOVER_ANCS:
                // Not a Route-A framework operation.
                break;
        }
    }

    private void startBootstrapScan(BleRouteToken token) {
        if (ingressFrozen || !currentEpoch(token) || adapter == null
                || !adapter.isEnabled() || scanRunning) {
            if (!optionalEnrolledScan(token)) postRouteDeadline(token);
            return;
        }
        BluetoothLeScanner exactScanner;
        try {
            exactScanner = adapter.getBluetoothLeScanner();
        } catch (RuntimeException unavailable) {
            reportPlatformDiagnostic(token, "BLE scanner unavailable: " + unavailable.getClass().getSimpleName());
            if (!optionalEnrolledScan(token)) postRouteDeadline(token);
            return;
        }
        if (exactScanner == null) {
            reportPlatformDiagnostic(token, "scan_not_started reason=scanner_unavailable");
            if (!optionalEnrolledScan(token)) postRouteDeadline(token);
            return;
        }
        boolean enrolledRecovery = state != null
                && state.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY;
        List<ScanFilter> filters = new ArrayList<>();
        if (!enrolledRecovery) {
            filters.add(new ScanFilter.Builder()
                    .setServiceUuid(new ParcelUuid(IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE))
                    .build());
        }
        ScanSettings settings = new ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build();
        ScanAttempt attempt = new ScanAttempt(token, exactScanner);
        attempt.stats.enrolled = enrolledRecovery;
        if (!scanAttemptFence.begin(attempt)) {
            reportPlatformDiagnostic(token, "scan_not_started reason=existing_scan_lease");
            if (!optionalEnrolledScan(token)) postRouteDeadline(token);
            return;
        }
        scanner = exactScanner;
        scanToken = token;
        scanAttempt = attempt;
        scanRunning = true;
        reportPlatformDiagnostic(token,
                enrolledRecovery
                        ? "scan_start mode=unfiltered_enrolled_identity, filterCount=0"
                        : "scan_start mode=bootstrap_f201, filterCount=1");
        try {
            exactScanner.startScan(filters, settings, attempt);
            attempt.stats.returned = true;
            if (owner != null && isCurrentScanAttempt(attempt)) {
                owner.connectionAttempt.presenceScanStarted(token, SystemClock.elapsedRealtime());
            }
        } catch (RuntimeException error) {
            if (scanAttempt == attempt) {
                attempt.stats.threw = true;
                retireScanAttempt(attempt);
                reportError(IphoneTransportErrorV2.Kind.GATT,
                        "bootstrap scan start failed: " + error.getClass().getSimpleName(), true);
                if (!optionalEnrolledScan(token)) postRouteDeadline(token);
            }
        }
    }

    /**
     * A failed optional presence scan must not consume the already-armed recovery timer or
     * advance an unproven sole GATT wrapper into drain.  Only a real owner callback may prove
     * that wrapper terminal; until then recovery is same-wrapper-only.
     */
    private boolean optionalEnrolledScan(BleRouteToken token) {
        return (state != null && state.phase == AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE
                && token != null && token.equals(state.expected)) || retainsEnrolledSystemOwner(token);
    }

    private boolean retainsEnrolledSystemOwner(BleRouteToken token) {
        AndroidCentralRoute.State current = state;
        GattOwner exact = owner;
        return token != null && current != null && current.expected != null
                && current.expected.equals(token)
                && current.phase == AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION
                && current.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY
                && exact != null && exact.ownerToken.sameOwner(token);
    }

    private void stopBootstrapScan(BleRouteToken token) {
        if (!scanRunning || scanToken == null) {
            maybeCompleteTeardown();
            return;
        }
        if (!scanToken.sameOwner(token)) return;
        ScanAttempt attempt = scanAttempt;
        try {
            if (attempt != null) attempt.exactScanner.stopScan(attempt);
        } catch (RuntimeException ignored) {
            // The exact scan owner is invalidated below even if the radio changed concurrently.
        }
        retireScanAttempt(attempt);
        maybeCompleteTeardown();
    }

    private void stopBootstrapScanForFreeze() {
        ScanAttempt attempt = scanAttempt;
        try {
            if (attempt != null) attempt.exactScanner.stopScan(attempt);
        } catch (RuntimeException ignored) {
            // The frozen generation will reject every late callback.
        }
        retireScanAttempt(attempt);
        matchedBootstrapDevice = null;
        matchedBootstrapAttribution = null;
    }

    private void connectSelectedBond(BleRouteToken token) {
        if (ingressFrozen || !currentEpoch(token) || startRequest == null || adapter == null
                || !adapter.isEnabled()) {
            postConnected(token, false);
            return;
        }
        // Use the exact facade exposed by Android's bonded-device inventory. Besides avoiding a
        // second synthetic wrapper, this keeps the public-address API boundary deterministic on
        // Android 9 (which rejects lower-case A-F in Bluetooth addresses).
        SelectedBondFacade selectedBond = selectedSystemBondFacade(
                startRequest.selectedSystemBondAddress);
        reportPlatformDiagnostic(token,
                "selected_bond unique=" + (selectedBond.matches == 1)
                        + ", matches=" + selectedBond.matches
                        + ", bonded=" + (selectedBond.device != null));
        BluetoothDevice selected = selectedBond.device;
        if (startRequest.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) {
            if (selected == null || selectedBond.matches != 1
                    || selected.getBondState() != BluetoothDevice.BOND_BONDED) {
                failEnrolledRoute(token, IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED,
                        "selected Classic bond is not uniquely present; enrollment blocked");
                return;
            }
            // The encrypted record was loaded before this route epoch started. Never ask
            // Android Keystore from a connection or scan callback on the main looper.
            IphoneLeEnrollmentRecordV2 record = enrollmentRecord;
            if (record == null) {
                failEnrolledRoute(token, IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED,
                        "no exact device-local LE enrollment record; explicit enrollment required");
                return;
            }
            try {
                BluetoothDevice enrolled = adapter.getRemoteDevice(record.leIdentityAddress);
                if (enrolled == null
                        || enrolled.getBondState() != BluetoothDevice.BOND_BONDED) {
                    failEnrolledRoute(token,
                            IphoneTransportErrorV2.Kind.BOND_TRANSPORT_UNAVAILABLE,
                            "saved post-bond LE facade is not bonded; explicit re-enroll required");
                    return;
                }
                reportPlatformDiagnostic(token,
                        "enrolled_le exact_record=true, pending_recovery="
                                + enrollmentRecordPending + ", direct_locator=true");
                // Android P/KX11 field evidence shows that autoConnect=true can retain a silent
                // wrapper forever after a live ANCS link fails.  Every retry therefore uses the
                // exact saved LE identity actively; the preceding registered owner is still
                // drained before this sole replacement is allocated.
                createGattOwner(token, enrolled, false, null);
                return;
            } catch (RuntimeException unavailable) {
                failEnrolledRoute(token, IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED,
                        "saved post-bond LE locator is unavailable; explicit re-enroll required");
                return;
            }
        }
        SelectedBondIdentityResolverV2.Candidate attribution = bondAttribution.begin(
                selected, startRequest.selectedSystemBondAddress,
                selectedBond.matches,
                startRequest.helperInstallationId);
        if (!attribution.mayProceedToEncryptedProof()) {
            reportError(IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED,
                    "selected-bond attribution failed: " + attribution.detail, false);
            postConnected(token, false);
            return;
        }
        SelectedBondLeCapabilityV2.Result capability;
        try {
            capability = SelectedBondLeCapabilityV2.classify(selected.getType());
        } catch (RuntimeException unknown) {
            capability = SelectedBondLeCapabilityV2.Result.UNKNOWN;
        }
        reportPlatformDiagnostic(token, SelectedBondLeCapabilityV2.diagnostic(capability));
        if (capability != SelectedBondLeCapabilityV2.Result.LE_CAPABLE) {
            String detail = SelectedBondLeCapabilityV2.terminalDetail(capability);
            reportError(IphoneTransportErrorV2.Kind.BOND_TRANSPORT_UNAVAILABLE,
                    detail, false);
            apply(AndroidCentralRoute.selectedBondLeUnavailable(state, token, detail));
            return;
        }
        // Android P/KX11 field captures showed the passive autoConnect=true registration staying
        // silent for 15-40 seconds.  The first exact selected-bond attempt is therefore active.
        // This is a directed platform fix, not a guarantee: the same wrapper is still retained
        // and reasserted if Android never supplies its first registration callback.
        createGattOwner(token, selected, false, attribution);
    }

    private void connectMatchedBootstrap(BleRouteToken token) {
        if (ingressFrozen) {
            matchedBootstrapDevice = null;
            matchedBootstrapAttribution = null;
            return;
        }
        BluetoothDevice device = matchedBootstrapDevice;
        SelectedBondIdentityResolverV2.Candidate attribution =
                matchedBootstrapAttribution;
        matchedBootstrapDevice = null;
        matchedBootstrapAttribution = null;
        boolean enrolled = state != null
                && state.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY;
        if (device == null || (!enrolled && (attribution == null
                || !attribution.mayProceedToEncryptedProof()))) {
            postConnected(token, false);
            return;
        }
        createGattOwner(token, device, false, attribution);
    }

    private void createGattOwner(BleRouteToken token, BluetoothDevice device,
                                 boolean autoConnect,
                                 SelectedBondIdentityResolverV2.Candidate attribution) {
        if (ingressFrozen) return;
        if (owner != null) {
            reportError(IphoneTransportErrorV2.Kind.GATT,
                    "second BluetoothGatt wrapper forbidden", false);
            return;
        }
        GattOwner candidate = new GattOwner(token, device, attribution);
        owner = candidate;
        acquireProcessGateAndConnect(candidate, autoConnect);
    }

    private void acquireProcessGateAndConnect(GattOwner candidate, boolean autoConnect) {
        if (owner != candidate) return;
        if (ingressFrozen || closed || !currentEpoch(candidate.ownerToken)) {
            cancelWaitingGattOwner(candidate);
            return;
        }
        if (adapter == null || !adapter.isEnabled()) {
            cancelWaitingGattOwner(candidate);
            postConnected(candidate.ownerToken, false);
            return;
        }
        if (!ProcessGattRegistrationGateV2.tryAcquire(candidate)) {
            if (!candidate.waitingForProcessGate) {
                reportPlatformDiagnostic(candidate.ownerToken,
                        "process_gate result=queued");
            }
            candidate.waitingForProcessGate = true;
            ProcessGattRegistrationGateV2.whenFree(candidate,
                    () -> dispatchMain(
                            () -> acquireProcessGateAndConnect(candidate, autoConnect)));
            return;
        }
        candidate.waitingForProcessGate = false;
        reportPlatformDiagnostic(candidate.ownerToken,
                "process_gate result=acquired");
        candidate.connectGattStartedAtMillis = android.os.SystemClock.elapsedRealtime();
        candidate.connectionAttempt.started(candidate.ownerToken,
                candidate.connectGattStartedAtMillis, false);
        traceLifecycle("connect_call_started", "kind=initial, auto_connect=" + autoConnect);
        try {
            candidate.gatt = candidate.device.connectGatt(
                    context, autoConnect, gattCallback, BluetoothDevice.TRANSPORT_LE);
            candidate.connectionAttempt.returned(candidate.gatt != null, SystemClock.elapsedRealtime());
            rememberCallbackOwner(candidate);
        } catch (RuntimeException error) {
            candidate.connectionAttempt.threw(SystemClock.elapsedRealtime());
            reportPlatformDiagnostic(candidate.ownerToken,
                    "connect_gatt returned=exception, type="
                            + error.getClass().getSimpleName() + ", "
                            + candidate.connectionAttempt.snapshot(SystemClock.elapsedRealtime()));
            owner = null;
            ProcessGattRegistrationGateV2.release(candidate);
            reportError(IphoneTransportErrorV2.Kind.GATT,
                    "connectGatt rejected: " + error.getClass().getSimpleName(), true);
            postConnected(candidate.ownerToken, false);
            return;
        }
        if (candidate.gatt != null && !autoConnect
                && state.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY
                && enrolledRecovery.takeSingleCallProbe(enrollmentRecord, candidate.ownerToken,
                        candidate.connectGattStartedAtMillis)) {
            candidate.connectionAttempt.beginSingleCallProbe();
            diagnosticDecision("single_call_probe", "two_slow_first_responses",
                    connectionRecoverySnapshot(SystemClock.elapsedRealtime()));
        } else if (candidate.gatt != null && !autoConnect && enrollmentRecord != null
                && !enrollmentRecordPending
                && state.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY
                && ((state.consecutiveFailures == 0
                        && enrolledRecovery.takeInitialReplacementCheck(candidate.ownerToken.epoch))
                    || (state.consecutiveFailures == 1
                        && enrolledRecovery.takeReplacementRetryCheck(enrollmentRecord,
                                candidate.ownerToken, candidate.connectGattStartedAtMillis)))) {
            candidate.connectionAttempt.beginReplacementCheck();
            // A gate waiter can acquire its lease after the route timer was already armed.
            if (routeTimers.containsKey(candidate.ownerToken)) {
                armRouteTimer(candidate.ownerToken, AndroidCentralRoute.CONNECT_TIMEOUT_MS);
            }
        }
        reportPlatformDiagnostic(candidate.ownerToken,
                "connect_gatt returned=" + (candidate.gatt == null ? "null" : "wrapper")
                        + ", autoConnect=" + autoConnect + ", transport=LE, "
                        + candidate.connectionAttempt.snapshot(SystemClock.elapsedRealtime()));
        if (candidate.gatt == null) {
            owner = null;
            ProcessGattRegistrationGateV2.release(candidate);
            reportError(IphoneTransportErrorV2.Kind.GATT,
                    "connectGatt returned null", true);
            postConnected(candidate.ownerToken, false);
        }
    }

    private void cancelWaitingGattOwner(GattOwner candidate) {
        cancelWaitingGattOwner(candidate, true);
    }

    private void cancelWaitingGattOwner(GattOwner candidate, boolean notifyTeardown) {
        if (candidate == null || owner != candidate || !candidate.waitingForProcessGate) return;
        ProcessGattRegistrationGateV2.cancelWaiter(candidate);
        candidate.waitingForProcessGate = false;
        owner = null;
        if (notifyTeardown) maybeCompleteTeardown();
    }

    private void reassertSameGatt(BleRouteToken token) {
        if (!owns(token) || owner.gatt == null || owner.closing || closed || ingressFrozen
                || !ProcessGattRegistrationGateV2.owns(owner)) {
            diagnosticDecision("reassert_skipped", "owner_unavailable_or_closing", "requested=" + token);
            return;
        }
        GattOwner exact = owner;
        if (exact.connectionAttempt.firstResponseQueued()) {
            diagnosticDecision("reassert_skipped", "first_callback_queued", "requested=" + token);
            return;
        }
        try {
            traceLifecycle("connect_call_pending", "kind=reassert, dispatched=false");
        } catch (RuntimeException ignored) {
            diagnosticSinkFailures.incrementAndGet();
        }
        // A Binder receipt can race the diagnostic sink. Commit the actual attempt only here.
        if (!exact.connectionAttempt.tryStartReassert(token, SystemClock.elapsedRealtime())) {
            diagnosticDecision("reassert_skipped", "first_callback_queued", "requested=" + token);
            return;
        }
        boolean accepted = false;
        RuntimeException failure = null;
        exact.evidenceSamples.beforeReassert();
        try {
            accepted = exact.gatt.connect();
        } catch (RuntimeException error) {
            failure = error;
        }
        // Only the API call determines its outcome. A diagnostic/listener exception cannot
        // turn an accepted connect into a rejected call and request premature retirement.
        if (failure == null) {
            exact.connectionAttempt.returned(accepted, SystemClock.elapsedRealtime());
        } else {
            exact.connectionAttempt.threw(SystemClock.elapsedRealtime());
        }
        if (!accepted) postRejectedReassert(exact, token, failure != null);
        try {
            reportPlatformDiagnostic(token,
                    "same_wrapper_reassert result=" + (failure == null ? String.valueOf(accepted)
                            : "exception, type=" + failure.getClass().getSimpleName()) + ", "
                            + exact.connectionAttempt.snapshot(SystemClock.elapsedRealtime()));
        } catch (RuntimeException ignored) {
            diagnosticSinkFailures.incrementAndGet();
        }
        if (!accepted) {
            try {
                reportError(IphoneTransportErrorV2.Kind.GATT,
                        failure == null ? "same BluetoothGatt.connect() reassert returned false"
                                : "same-owner reassert failed: " + failure.getClass().getSimpleName(),
                        true);
            } catch (RuntimeException ignored) {
                diagnosticSinkFailures.incrementAndGet();
            }
        }
    }

    private void postRejectedReassert(GattOwner exact, BleRouteToken token,
                                       boolean exception) {
        // Execute after the enclosing transition has installed its effects/deadline. A false
        // return or exception is an actual call outcome, unlike silence during an accepted call.
        // Only a replacement wake issued ahead of the normal schedule waits for its old slot.
        long delay = exact.connectionAttempt.rejectedWakeDelayMillis(token,
                SystemClock.elapsedRealtime(), AndroidCentralRoute.CONNECT_TIMEOUT_MS);
        main.postDelayed(() -> {
            AndroidCentralRoute.State current = state;
            if (closed || ingressFrozen || owner != exact || exact.gatt == null
                    || exact.closing || !exact.registrationProven
                    || !ProcessGattRegistrationGateV2.owns(exact)
                    || !exact.ownerToken.sameOwner(token)
                    || !exact.connectionAttempt.startedFor(token)
                    || current == null || current.phase != AndroidCentralRoute.Phase.CONNECTING
                    || !token.equals(current.expected)) return;
            BleRouteTransition<AndroidCentralRoute.State> failed =
                    AndroidCentralRoute.registeredReassertRejected(current, token, exception,
                            exact.connectionAttempt.reassertCallsFor(token));
            diagnosticDecision("reassert_call_failed", exception ? "exception" : "rejected",
                    connectionTransitionDecision(failed) + ", "
                            + connectionRecoverySnapshot(SystemClock.elapsedRealtime()));
            if (failed.accepted) apply(failed);
        }, delay);
    }

    private void closeGattOwner(BleRouteToken token, String reason) {
        traceLifecycle("close_requested", "requested_owner="+token.ownerId+", same_owner="+(owner!=null&&owner.ownerToken.sameOwner(token)));
        if (owner == null) {
            dispatchMain(this::maybeCompleteTeardown);
            return;
        }
        if (!owner.ownerToken.sameOwner(token)) return;
        if (owner.waitingForProcessGate
                && !ProcessGattRegistrationGateV2.owns(owner)) {
            cancelWaitingGattOwner(owner);
            return;
        }
        if (!owner.registrationProven && !radioResetProven
                && adapter != null && adapter.isEnabled()) {
            GattOwner exact = owner;
            exact.closing = true;
            exact.quarantinedBeforeRegistration = true;
            failPendingRouteControl();
            closeAncsSession();
            armQuarantinedRegistrationProbe(exact);
            if (owner == exact && !exact.registrationProven) {
                reportError(IphoneTransportErrorV2.Kind.TEARDOWN,
                        "OWNER_UNPROVABLE retained; close/new-wrapper churn forbidden", false);
            }
            return;
        }
        // A proven but silent Android-P registration is safe to close, yet native clientIf
        // release can trail BluetoothGatt.close(). Hold the process gate for one bounded settle
        // interval so the replacement owner cannot overlap it.
        if (owner.registrationProven && !owner.connected) {
            owner.retirementSettleRequested = true;
        }
        owner.closing = true;
        failPendingRouteControl();
        closeAncsSession();
        if (radioResetProven) {
            finishGattClose();
            return;
        }
        retireRegisteredGattOwner(owner);
    }

    /**
     * A cancelled route still observes late registration of its exact quarantined wrapper.
     * The separate teardown budget permits at most nine passive reads over eight seconds;
     * repeated stop requests cannot renew it or authorize a new GATT without positive proof.
     */
    private void armQuarantinedRegistrationProbe(GattOwner exact) {
        if (owner != exact || exact.gatt == null || !exact.closing
                || exact.registrationProven || exact.registrationProbeStarted
                || !currentEpoch(exact.ownerToken)
                || !ProcessGattRegistrationGateV2.owns(exact) || radioResetProven) return;
        exact.registrationProbeStarted = true;
        exact.registrationProbeDeadlineMillis = SystemClock.elapsedRealtime()
                + AndroidCentralRoute.CONNECT_TIMEOUT_MS;
        reportPlatformDiagnostic(exact.ownerToken,
                "registration_retirement_probe phase=armed, window_ms="
                        + AndroidCentralRoute.CONNECT_TIMEOUT_MS);
        probeQuarantinedRegistration(exact);
    }

    private void probeQuarantinedRegistration(GattOwner exact) {
        if (owner != exact || exact.gatt == null || !exact.closing
                || exact.registrationProven || !currentEpoch(exact.ownerToken)
                || !ProcessGattRegistrationGateV2.owns(exact) || radioResetProven) {
            cancelQuarantinedRegistrationProbe(exact);
            return;
        }
        long now = SystemClock.elapsedRealtime();
        long maxReads = 1L + AndroidCentralRoute.CONNECT_TIMEOUT_MS
                / QUARANTINED_REGISTRATION_PROBE_INTERVAL_MS;
        if (now > exact.registrationProbeDeadlineMillis
                || exact.registrationProbeReads >= maxReads) {
            reportPlatformDiagnostic(exact.ownerToken,
                    "registration_retirement_probe phase=expired, owner_retained=true, reads="
                            + exact.registrationProbeReads);
            return;
        }
        exact.registrationProbeReads++;
        GattRegistrationProbeV2.Result probe = registeredClientIf(exact.gatt);
        if (probe.clientIf != null && probe.clientIf > 0) {
            exact.registrationProven = true;
            exact.quarantinedBeforeRegistration = false;
            exact.retirementSettleRequested = true;
            cancelQuarantinedRegistrationProbe(exact);
            reportPlatformDiagnostic(exact.ownerToken,
                    "registration_retirement_probe phase=registered, reads="
                            + exact.registrationProbeReads);
            retireRegisteredGattOwner(exact);
            return;
        }
        long remaining = exact.registrationProbeDeadlineMillis - SystemClock.elapsedRealtime();
        if (remaining <= 0L || exact.registrationProbeReads >= maxReads) {
            reportPlatformDiagnostic(exact.ownerToken,
                    "registration_retirement_probe phase=expired, owner_retained=true, reads="
                            + exact.registrationProbeReads);
            return;
        }
        Runnable next = () -> {
            exact.registrationProbeTask = null;
            probeQuarantinedRegistration(exact);
        };
        exact.registrationProbeTask = next;
        main.postDelayed(next, Math.min(QUARANTINED_REGISTRATION_PROBE_INTERVAL_MS, remaining));
    }

    private void cancelQuarantinedRegistrationProbe(GattOwner exact) {
        if (exact.registrationProbeTask != null) main.removeCallbacks(exact.registrationProbeTask);
        exact.registrationProbeTask = null;
    }

    private void retireRegisteredGattOwner(GattOwner exact) {
        if (owner != exact) return;
        if (exact.connected && exact.gatt != null && adapter != null && adapter.isEnabled()) {
            // A lost disconnect callback must not strand a registration-proven wrapper forever.
            // Keep the exact process lease until close returns and the native settle completes.
            if (exact.disconnectRequestedAtMillis != 0L) return;
            try {
                traceLifecycle("disconnect_call", "");
                exact.disconnectRequestedAtMillis=SystemClock.elapsedRealtime();
                main.postDelayed(() -> closeAfterDisconnectTimeout(exact), 1_000L);
                exact.gatt.disconnect();
                traceLifecycle("disconnect_returned", "callback_confirmed=false");
                return;
            } catch (RuntimeException ignored) {
                traceLifecycle("disconnect_exception", "error="+ignored.getClass().getSimpleName());
                // Close the now-invalid Java wrapper below.
            }
        }
        finishGattClose();
    }

    private void closeAfterDisconnectTimeout(GattOwner exact) {
        if (owner != exact || !exact.closing || !exact.registrationProven
                || exact.quarantinedBeforeRegistration
                || !ProcessGattRegistrationGateV2.owns(exact)) return;
        traceLifecycle("disconnect_callback_timeout", "registration_proven=true");
        exact.retirementSettleRequested = true;
        finishGattClose();
    }

    private void finishGattClose() {
        traceLifecycle("gatt_close_started", "");
        GattOwner closing = owner;
        if (closing == null) {
            dispatchMain(this::maybeCompleteTeardown);
            return;
        }
        cancelQuarantinedRegistrationProbe(closing);
        owner = null;
        clearTelemetrySubscription();
        clearCarRemoteChannel();
        failPendingRouteControl();
        maybeRefreshGattCache(closing);
        try {
            if (closing.gatt != null) closing.gatt.close();
            traceLifecycle("gatt_close_returned", "closed_owner="+closing.ownerToken.ownerId+", native_release=unobserved");
        } catch (RuntimeException ignored) {
            traceLifecycle("gatt_close_exception", "closed_owner="+closing.ownerToken.ownerId+", error="+ignored.getClass().getSimpleName());
            // An exception is not evidence that the registration was released. Preserve the
            // exact owner/lease; a later callback or radio reset can still complete its teardown.
            owner = closing;
            reportError(IphoneTransportErrorV2.Kind.TEARDOWN,
                    "GATT close failed; exact registration retained", false);
            return;
        }
        ProcessGattRegistrationGateV2.cancelWaiter(closing);
        boolean settle = closing.retirementSettleRequested && !radioResetProven
                && adapter != null && adapter.isEnabled();
        if (!settle) {
            ProcessGattRegistrationGateV2.release(closing);
            dispatchMain(this::maybeCompleteTeardown);
            return;
        }
        reportPlatformDiagnostic(closing.ownerToken,
                "gatt_retirement_settle phase=armed, delayMs="
                        + REGISTERED_GATT_RETIRE_SETTLE_MS);
        main.postDelayed(() -> {
            ProcessGattRegistrationGateV2.release(closing);
            reportPlatformDiagnostic(closing.ownerToken,
                    "gatt_retirement_settle phase=complete");
            maybeCompleteTeardown();
        }, REGISTERED_GATT_RETIRE_SETTLE_MS);
    }

    private void noteCacheSensitiveFailure(GattOwner exact, int status, String stage) {
        if (exact == null || status == BluetoothGatt.GATT_SUCCESS) return;
        // handleConnectionState still exposes the previous link state here. A timeout
        // before connection says nothing about the remote service database.
        if (status == 133 && !exact.connected && "connection".equals(stage)) return;
        GattResultV2 result = GattResultV2.fromAndroidStatus(status);
        if (status != 133 && result != GattResultV2.INVALID_HANDLE) return;
        cacheSensitiveFailures = Math.min(Integer.MAX_VALUE, cacheSensitiveFailures + 1);
        // A subsequent disconnect callback cannot revoke an already armed C4 repair.
        exact.cacheRefreshRequested |= cacheSensitiveFailures >= CACHE_REFRESH_FAILURE_THRESHOLD;
        reportPlatformDiagnostic(exact.ownerToken,
                "gatt_cache_candidate stage=" + stage + ", status=" + status
                        + ", count=" + cacheSensitiveFailures
                        + ", refreshOnClose=" + exact.cacheRefreshRequested);
    }

    private void noteServiceInventory(GattOwner exact, int status,
                                      IphoneGattInventoryV2 inventory) {
        if (exact == null) return;
        boolean helperComplete = inventory != null && inventory.completeHelperV2();
        boolean ancsComplete = inventory != null && inventory.completeAncs();
        if (status == BluetoothGatt.GATT_SUCCESS) {
            // ANCS may legitimately appear later and is covered by Service Changed while this
            // exact owner stays live. Only an incomplete stable Helper F201 graph is evidence of
            // the Android 9 cache fault that merits a guarded refresh on owner close.
            if (helperComplete) {
                cacheSensitiveFailures = 0;
            } else {
                cacheSensitiveFailures = Math.min(
                        Integer.MAX_VALUE, cacheSensitiveFailures + 1);
                exact.cacheRefreshRequested =
                        cacheSensitiveFailures >= CACHE_REFRESH_FAILURE_THRESHOLD;
            }
        }
        reportPlatformDiagnostic(exact.ownerToken,
                "service_inventory status=" + status
                        + ", helperComplete=" + helperComplete
                        + ", ancsComplete=" + ancsComplete
                        + ", capabilities=" + (inventory == null ? "unavailable" : inventory.diagnosticCapabilities())
                        + ", serviceChanged="
                        + (inventory != null && inventory.serviceChangedIndicatable)
                        + ", cacheCount=" + cacheSensitiveFailures
                        + ", refreshOnClose=" + exact.cacheRefreshRequested);
    }

    private void maybeRefreshGattCache(GattOwner exact) {
        if (exact == null || exact.gatt == null || !exact.cacheRefreshRequested
                || !exact.registrationProven || Build.VERSION.SDK_INT > Build.VERSION_CODES.P) {
            return;
        }
        // A throwing close() may be retried. Do not repeat the platform refresh.
        exact.cacheRefreshRequested = false;
        boolean refreshed = false;
        String outcome;
        try {
            java.lang.reflect.Method refresh = exact.gatt.getClass().getMethod("refresh");
            Object result = refresh.invoke(exact.gatt);
            refreshed = result instanceof Boolean && (Boolean) result;
            outcome = refreshed ? "accepted" : "returned_false";
        } catch (ReflectiveOperationException | RuntimeException error) {
            outcome = "unavailable_" + error.getClass().getSimpleName();
        }
        reportPlatformDiagnostic(exact.ownerToken,
                "gatt_cache_refresh guarded=true, outcome=" + outcome);
        if (refreshed) cacheSensitiveFailures = 0;
    }

    private void failPendingRouteControl() {
        PendingGattOperation pending = pendingGatt;
        pendingGatt = null;
        if (pending != null && pending.type == RawOperation.WRITE_ROUTE_CONTROL
                && pending.controlTransmit != null && pending.controlCompletion != null) {
            completeControlTransmit(pending.controlTransmit, pending.controlCompletion,
                    ControlTransmitResult.TERMINAL_FAILURE,
                    roleControl(pending.controlTransmit));
        }
    }

    private void discoverServices(BleRouteToken token) {
        traceLifecycle("discovery_requested", "requested_owner="+token.ownerId+", operation="+token.operationId);
        if (!readyForGattOperation(token) || pendingGatt != null) {
            postServices(token, null);
            return;
        }
        if (state != null
                && state.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY
                && !routineMtuReady) {
            pendingMtuDiscoveryToken = token;
            boolean requested;
            try {
                requested = owner.gatt.requestMtu(ROUTINE_REQUESTED_MTU);
            } catch (RuntimeException rejected) {
                requested = false;
            }
            if (requested) return;
            failRoutineTransport("routine C4 MTU request was not queued");
            return;
        }
        pendingGatt = new PendingGattOperation(
                RawOperation.DISCOVER, token, null, null, null);
        boolean started;
        try {
            started = owner.gatt.discoverServices();
            traceLifecycle("discovery_returned", "accepted="+started+", callback_confirmed=false");
        } catch (RuntimeException error) {
            traceLifecycle("discovery_exception", "error="+error.getClass().getSimpleName());
            started = false;
        }
        if (!started) {
            pendingGatt = null;
            postServices(token, null);
        }
    }

    private void readPeerProof(BleRouteToken token) {
        if (!readyForGattOperation(token) || pendingGatt != null) {
            postPeerProof(token, null);
            return;
        }
        BluetoothGattCharacteristic characteristic = characteristic(
                IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                IphoneBleProtocolV2.PEER_PROOF_CHARACTERISTIC);
        if (characteristic == null) {
            postPeerProof(token, null);
            return;
        }
        pendingGatt = new PendingGattOperation(
                RawOperation.READ_PEER_PROOF, token, null, characteristic, null);
        if (state != null
                && state.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) {
            beginRoutineAuthentication(token);
            return;
        }
        boolean started;
        try {
            started = owner.gatt.readCharacteristic(characteristic);
        } catch (RuntimeException error) {
            started = false;
        }
        if (!started) {
            pendingGatt = null;
            postPeerProof(token, null);
        }
    }

    private void beginRoutineAuthentication(BleRouteToken token) {
        BluetoothGattCharacteristic c4 = characteristic(
                IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                IphoneBleProtocolV2.ENROLLMENT_CHARACTERISTIC);
        if (enrollmentRecord == null) {
            pendingGatt = null;
            failEnrolledRoute(token, IphoneTransportErrorV2.Kind.PROTOCOL,
                    "missing exact enrollment for routine C4");
            return;
        }
        if (c4 == null || !readable(c4) || !writable(c4)) {
            deferHelper(token, AndroidCentralRoute.HelperBlock.ROUTINE_UNAVAILABLE);
            return;
        }
        try {
            routineHello = IphoneLeEnrollmentProtocolV2.encodeRoutineHello(
                    UUID.fromString(preferences.phoneBleV2AndroidInstallationId()),
                    IphoneLeEnrollmentProtocolV2.randomNonce(enrollmentRandom));
            routineCharacteristic = c4;
            routineRouteToken = token;
            routineStage = RoutineStage.HELLO_WRITE;
            if (writeRoutineC4(c4, routineHello)) return;
        } catch (RuntimeException invalidIdentity) {
            pendingGatt = null;
            failEnrolledRoute(token, IphoneTransportErrorV2.Kind.PROTOCOL,
                    "routine C4 hello construction failed; explicit re-enroll required");
            return;
        }
        failRoutineTransport("routine C4 hello write was not queued");
    }

    private boolean writeRoutineC4(BluetoothGattCharacteristic c4, byte[] frame) {
        if (owner == null || owner.gatt == null) return false;
        try {
            c4.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            c4.setValue(frame);
            return owner.gatt.writeCharacteristic(c4);
        } catch (RuntimeException rejected) {
            return false;
        }
    }

    private boolean readRoutineC4(BluetoothGattCharacteristic c4) {
        if (owner == null || owner.gatt == null) return false;
        try {
            return owner.gatt.readCharacteristic(c4);
        } catch (RuntimeException rejected) {
            return false;
        }
    }

    private void subscribe(BleRouteToken token, RawOperation operation,
                           UUID serviceUuid, UUID characteristicUuid, boolean indication) {
        if (!readyForGattOperation(token) || pendingGatt != null) {
            reportPlatformDiagnostic(token, "cccd_not_queued operation=" + operation
                    + ", ownerReady=" + readyForGattOperation(token)
                    + ", pending=" + (pendingGatt == null ? "none" : pendingGatt.type)
                    + ", pendingAgeMs=" + (pendingGatt == null ? 0L
                        : Math.max(0L, SystemClock.elapsedRealtime() - pendingGatt.startedElapsedMs)));
            postSubscription(token, operation, GattResultV2.TRANSIENT_FAILURE);
            return;
        }
        BluetoothGattCharacteristic characteristic = characteristic(serviceUuid,
                characteristicUuid);
        BluetoothGattDescriptor descriptor = characteristic == null ? null
                : characteristic.getDescriptor(AncsProtocol.CLIENT_CONFIGURATION);
        if (characteristic == null || descriptor == null) {
            reportPlatformDiagnostic(token, "cccd_not_queued operation=" + operation
                    + ", reason=" + (characteristic == null ? "characteristic_missing" : "descriptor_missing"));
            postSubscription(token, operation, GattResultV2.TRANSIENT_FAILURE);
            return;
        }
        boolean notificationSet;
        try {
            notificationSet = owner.gatt.setCharacteristicNotification(characteristic, true);
        } catch (RuntimeException error) {
            notificationSet = false;
        }
        if (!notificationSet) {
            reportPlatformDiagnostic(token, "cccd_not_queued operation=" + operation
                    + ", reason=setCharacteristicNotification_rejected");
            postSubscription(token, operation, GattResultV2.TRANSIENT_FAILURE);
            return;
        }
        descriptor.setValue(indication
                ? BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                : BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
        pendingGatt = new PendingGattOperation(operation, token, null,
                characteristic, descriptor);
        boolean started;
        try {
            started = owner.gatt.writeDescriptor(descriptor);
        } catch (RuntimeException error) {
            started = false;
        }
        if (!started) {
            pendingGatt = null;
            reportPlatformDiagnostic(token, "cccd_not_queued operation=" + operation
                    + ", reason=writeDescriptor_rejected");
            postSubscription(token, operation, GattResultV2.TRANSIENT_FAILURE);
        } else {
            reportPlatformDiagnostic(token, "cccd_queued operation=" + operation
                    + ", indication=" + indication);
        }
    }

    private void armRouteTimer(BleRouteToken token, long delayMillis) {
        cancelRouteTimer(token);
        long armedAt = SystemClock.elapsedRealtime();
        GattOwner armedOwner = owner;
        if (armedOwner != null && state != null
                && (state.phase == AndroidCentralRoute.Phase.CONNECTING
                    || state.phase == AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION)) {
            delayMillis = armedOwner.connectionAttempt.timerDelayMillis(token, armedAt, delayMillis);
            if (scanRunning && retainsEnrolledSystemOwner(token) && armedOwner.registrationProven
                    && !enrollmentRecordPending && !closed && !ingressFrozen
                    && enrolledRecovery.preferReplacementPresence(token)) {
                long requested = delayMillis;
                delayMillis = armedOwner.connectionAttempt.preferEnrolledPresence(token, armedAt, requested);
                if (delayMillis > requested) diagnosticDecision("replacement_presence", "classic_without_le",
                        "scan_budget_ms=" + delayMillis + ", fallback_ms=" + requested);
            }
        } else if (state != null && state.phase == AndroidCentralRoute.Phase.WAIT_LATE_133) {
            // Publishing status and stopping the scan may already have consumed the allowance.
            delayMillis = armedOwner == null ? 0L : Math.min(delayMillis,
                    armedOwner.connectionAttempt.lateSuccessRemainingMillis(token, armedAt));
        }
        long boundedDelay = Math.max(0L, delayMillis);
        long deadlineAt = armedAt + boundedDelay;
        AndroidCentralRoute.State armedState = state;
        String armedPhase = armedState == null ? "none" : armedState.phase.name();
        reportPlatformDiagnostic(token,
                "route_timer_armed phase=" + armedPhase
                        + ", delayMs=" + boundedDelay
                        + ", elapsed=" + armedAt);
        Runnable timer = () -> {
            routeTimers.remove(token);
            long firedAt = SystemClock.elapsedRealtime();
            AndroidCentralRoute.State current = state;
            if (current == null || current.expected == null
                    || !current.expected.equals(token)) {
                reportPlatformDiagnostic(token,
                        "route_timer_stale armedPhase=" + armedPhase
                                + ", actualMs=" + Math.max(0L, firedAt - armedAt));
                return;
            }
            reportPlatformDiagnostic(token,
                    "route_timer_fired armedPhase=" + armedPhase
                            + ", currentPhase=" + current.phase.name()
                            + ", plannedMs=" + boundedDelay
                            + ", actualMs=" + Math.max(0L, firedAt - armedAt)
                            + ", latenessMs=" + Math.max(0L, firedAt - deadlineAt));
            traceLifecycle("route_deadline", "armed_phase="+armedPhase+", planned_ms="+boundedDelay+", actual_ms="+Math.max(0L,firedAt-armedAt));
            switch (current.phase) {
                case STARTUP_QUIET:
                case RETRY_WAIT:
                    long presenceMs = enrolledRecovery.remaining(current.epoch, enrollmentRecord, firedAt);
                    boolean enabled = radioEnabled();
                    if (enabled && presenceMs > 0L
                            && enrolledRecovery.consumeShortReplacementScan(current.epoch)) {
                        diagnosticDecision("enrolled_presence_window", "package_replaced_slow_133",
                                "delay_ms=" + presenceMs);
                    } else if (enabled && current.phase == AndroidCentralRoute.Phase.RETRY_WAIT
                            && !enrollmentRecordPending && !ingressFrozen && !closed && owner == null
                            && current.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) {
                        long previous = presenceMs;
                        presenceMs = enrolledRecovery.takeSeriesScan(current.epoch, enrollmentRecord,
                                firedAt, previous);
                        if (presenceMs == 0L && current.consecutiveFailures == 1
                                && !enrollmentReadPending && !scanRunning && !radioResetProven) {
                            presenceMs = enrolledRecovery.takeFirstRetryPresence(current.epoch,
                                    enrollmentRecord, firedAt);
                            if (presenceMs > 0L) diagnosticDecision("enrolled_presence_window",
                                    "classic_then_slow_133", "delay_ms=" + presenceMs
                                            + ", fresh_connectable_le_only=true");
                        }
                        if (presenceMs < previous) diagnosticDecision("enrolled_presence_window",
                                "verified_timeout_series", "delay_ms=" + presenceMs
                                        + ", prior_delay_ms=" + previous);
                    }
                    apply(AndroidCentralRoute.acquisitionTimerElapsed(current, token, enabled, presenceMs));
                    break;
                case CONNECTING:
                    GattOwner exact = owner;
                    long remaining = exact == null || exact.gatt == null || exact.closing
                            || !exact.ownerToken.sameOwner(token) ? -1L
                            : exact.connectionAttempt.remainingMillis(token, firedAt,
                                    AndroidCentralRoute.CONNECT_TIMEOUT_MS);
                    if (remaining > 0L) {
                        if (exact.connectionAttempt.takeReplacementCheck(token, firedAt)
                                && !closed && !ingressFrozen && !current.connectionError133
                                && !exact.connected && radioEnabled()
                                && recoverRegisteredSilentGatt(current, token, true)) break;
                        diagnosticDecision("connect_deadline_deferred", "current_connect_in_flight",
                                "remaining_ms=" + remaining + ", " + connectionRecoverySnapshot(firedAt));
                        // Preserve the original deadline, including the one bounded single-call probe.
                        armRouteTimer(token, exact.connectionAttempt.remainingMillis(token,
                                SystemClock.elapsedRealtime(), AndroidCentralRoute.CONNECT_TIMEOUT_MS));
                        break;
                    }
                    if (remaining == 0L && !closed && !ingressFrozen && !radioResetProven
                            && ProcessGattRegistrationGateV2.owns(exact)
                            && exact.connectionAttempt.yieldToQueuedSuccess(token, deadlineAt)) {
                        // One short worker turn for the CONNECTED event already received by
                        // Binder. An orphaned dispatch still expires on the same token.
                        armRouteTimer(token, 100L);
                        diagnosticDecision("connect_deadline_deferred", "connected_callback_queued",
                                "yield_ms=100");
                        break;
                    }
                    if (remaining == 0L && exact.connectionAttempt.probeFailurePending()
                            && exact.registrationProven && ProcessGattRegistrationGateV2.owns(exact)) {
                        diagnosticDecision(exact.connectionAttempt.repeatedTimeoutSeries()
                                        ? "slow_series" : "single_call_probe", "slow_133_without_progress",
                                connectionRecoverySnapshot(firedAt));
                        apply(AndroidCentralRoute.linkLost(current, exact.ownerToken,
                                "slow 133 without progress; await proven teardown before retry"));
                        break;
                    }
                    if (exact != null && exact.ownerToken.sameOwner(token)
                            && exact.waitingForProcessGate && exact.gatt == null
                            && !exact.connectionAttempt.hasStarted()
                            && !ProcessGattRegistrationGateV2.owns(exact)) {
                        diagnosticDecision("connect_acquisition_failed", "process_gate_wait_timeout",
                                connectionRecoverySnapshot(firedAt));
                        // Only this never-dispatched waiter is ours to cancel. A different native
                        // registration/drain reservation remains untouched, even if still stuck.
                        cancelWaitingGattOwner(exact, false);
                        apply(AndroidCentralRoute.connectionAttemptNotStarted(current, token));
                        break;
                    }
                    if (remaining < 0L) {
                        diagnosticDecision("connect_deadline", "attempt_not_started_or_unmatched",
                                connectionRecoverySnapshot(firedAt));
                    }
                    if (!recoverRegisteredSilentGatt(current, token)) {
                        apply(AndroidCentralRoute.deadline(current, token));
                    }
                    break;
                case WAIT_REASSERT:
                    if (!recoverRegisteredSilentGatt(current, token)) {
                        apply(AndroidCentralRoute.sameOwnerReassertElapsed(current, token));
                    }
                    break;
                case WAIT_SYSTEM_CONNECTION:
                    GattOwner seriesOwner = owner;
                    if (seriesOwner != null && seriesOwner.connectionAttempt.waitingForPresence(token)
                            && seriesOwner.connectionAttempt.probeFailurePending()
                            && seriesOwner.registrationProven && ProcessGattRegistrationGateV2.owns(seriesOwner)) {
                        diagnosticDecision("slow_series", "no_progress_after_133",
                                connectionRecoverySnapshot(firedAt));
                        apply(AndroidCentralRoute.linkLost(current, seriesOwner.ownerToken,
                                "slow 133 after enrolled presence window; drain before retry"));
                        break;
                    }
                    if (!recoverRegisteredSilentGatt(current, token)) {
                        apply(AndroidCentralRoute.systemConnectionRecoveryElapsed(current, token));
                    }
                    break;

                case WAIT_ANCS_RETRY:
                    PendingGattOperation pending = pendingGatt;
                    if (pending != null && (pending.type == RawOperation.SUBSCRIBE_NOTIFICATION_SOURCE
                            || pending.type == RawOperation.SUBSCRIBE_DATA_SOURCE)) {
                        BleRouteTransition<AndroidCentralRoute.State> stalled =
                                AndroidCentralRoute.stalledAncsAttSlot(current, pending.routeToken,
                                        Math.max(0L, firedAt - pending.startedElapsedMs));
                        if (stalled.accepted) { apply(stalled); break; }
                    }
                    apply(AndroidCentralRoute.deadline(current, token));
                    break;
                default:
                    apply(AndroidCentralRoute.deadline(current, token));
                    break;
            }
        };
        routeTimers.put(token, timer);
        main.postDelayed(timer, armedState != null && armedState.phase == AndroidCentralRoute.Phase.WAIT_LATE_133
                ? Math.max(0L, deadlineAt - SystemClock.elapsedRealtime()) : boundedDelay);
    }

    private long jitterRetryDelay(long baseMillis) {
        if (baseMillis <= 1L) return baseMillis;
        int signedPercent = enrollmentRandom.nextInt(RETRY_JITTER_PERCENT * 2 + 1)
                - RETRY_JITTER_PERCENT;
        long delta = (baseMillis / 100L) * signedPercent;
        long jittered = baseMillis + delta;
        return Math.max(1L, jittered);
    }

    private void cancelRouteTimer(BleRouteToken token) {
        Runnable timer = routeTimers.remove(token);
        if (timer != null) main.removeCallbacks(timer);
    }

    /**
     * Android 9 can finish native GATT client registration yet withhold the public connection
     * callback. Once {@code mClientIf > 0} is observable, the wrapper is a proven public owner.
     * This remains true after a late status-133 callback: excluding callback-observed wrappers
     * here left them in an endless CONNECTING/WAIT_SYSTEM_CONNECTION loop. The reducer keeps the
     * same owner for its bounded ladder, then retires it before one replacement is allocated.
     */
    private boolean currentConnectionAttemptExpired(AndroidCentralRoute.State current,
                                                     BleRouteToken token) {
        GattOwner exact = owner;
        return current != null && current.phase == AndroidCentralRoute.Phase.CONNECTING
                && exact != null && exact.gatt != null && !exact.closing
                && exact.ownerToken.sameOwner(token)
                && !exact.connectionAttempt.probeFailurePending()
                && exact.connectionAttempt.expired(token, SystemClock.elapsedRealtime(),
                        AndroidCentralRoute.CONNECT_TIMEOUT_MS);
    }

    private String connectionRecoverySnapshot(long now) {
        AndroidCentralRoute.State current = state;
        GattOwner exact = owner;
        return "known_133_recovery_active=" + (current != null && current.connectionError133)
                + ", post133_reasserts_issued=" + (current == null ? 0 : current.post133Reassertions)
                + ", known133_budget_remaining="
                    + AndroidCentralRoute.registered133RetryBudgetRemaining(current,
                        exact == null || current == null ? -1
                            : exact.connectionAttempt.reassertCallsFor(current.expected))
                + ", scheduled_reasserts=" + (current == null ? 0 : current.sameOwnerReassertions)
                + ", connect_deadline_remaining_ms=" + (exact == null || current == null
                    || current.phase != AndroidCentralRoute.Phase.CONNECTING ? -1
                    : exact.connectionAttempt.remainingMillis(current.expected, now,
                        AndroidCentralRoute.CONNECT_TIMEOUT_MS))
                + ", " + (exact == null ? "attempt=none" : exact.connectionAttempt.snapshot(now));
    }

    private static String connectionTransitionDecision(
            BleRouteTransition<AndroidCentralRoute.State> transition) {
        String action = "ignored";
        if (transition.accepted) {
            action = transition.state.phase == AndroidCentralRoute.Phase.WAIT_LATE_133
                    ? "await_late_success" : "retain_no_action";
            for (BleRouteEffect effect : transition.effects) {
                if (effect.type == BleRouteEffect.Type.CLOSE_GATT) { action = "retire"; break; }
                if (effect.type == BleRouteEffect.Type.REASSERT_SAME_GATT) action = "reassert";
                else if (effect.type == BleRouteEffect.Type.START_SCAN) action = "presence_scan";
                else if (effect.type == BleRouteEffect.Type.ARM_RETRY
                        && !"reassert".equals(action) && !"presence_scan".equals(action)) {
                    action = "schedule_reassert";
                }
            }
        }
        return "accepted=" + transition.accepted + ", action=" + action
                + ", next_phase=" + transition.state.phase;
    }

    private boolean recoverRegisteredSilentGatt(AndroidCentralRoute.State current,
                                                 BleRouteToken token) {
        return recoverRegisteredSilentGatt(current, token, false);
    }

    private boolean recoverRegisteredSilentGatt(AndroidCentralRoute.State current,
                                                 BleRouteToken token, boolean replacementCheck) {
        GattOwner exact = owner;
        if (exact == null || exact.gatt == null || exact.closing
                || !exact.ownerToken.sameOwner(token)
                || !ProcessGattRegistrationGateV2.owns(exact)) return false;
        if (replacementCheck && exact.connectionAttempt.firstResponseQueued()) return false;
        if (current.phase == AndroidCentralRoute.Phase.CONNECTING
                && !currentConnectionAttemptExpired(current, token) && !replacementCheck) {
            diagnosticDecision("silent_probe_skipped", "current_connect_in_flight",
                    connectionRecoverySnapshot(SystemClock.elapsedRealtime()));
            return false;
        }
        // A scheduled retry for an already-proven registration must actually call connect();
        // re-running its failure reducer here would consume the budget without an attempt.
        if (exact.registrationProven && current.phase != AndroidCentralRoute.Phase.CONNECTING) {
            return false;
        }
        boolean callbackProof = current.connectionError133 && exact.registrationProven;
        GattRegistrationProbeV2.Result probe = callbackProof ? null : registeredClientIf(exact.gatt);
        Integer clientIf = probe == null ? null : probe.clientIf;
        if (replacementCheck && exact.connectionAttempt.firstResponseQueued()) return false;
        if (!callbackProof && (clientIf == null || clientIf <= 0)) {
            reportPlatformDiagnostic(token,
                    "silent_registration_probe result="
                            + (clientIf == null ? "unavailable" : "not_registered")
                            + ", reason=" + probe.reason + ", exception=" + probe.exceptionClass
                            + ", owner=" + token.ownerId + ", phase=" + current.phase
                            + silentEvidence(current, exact));
            return false;
        }
        if (replacementCheck && !exact.connectionAttempt.advanceRegisteredRecovery(token,
                SystemClock.elapsedRealtime(), AndroidCentralRoute.CONNECT_TIMEOUT_MS)) return false;
        exact.registrationProven = true;
        BleRouteTransition<AndroidCentralRoute.State> retained =
                AndroidCentralRoute.registeredSilentConnection(current, token,
                        exact.connectionAttempt.reassertCallsFor(token), replacementCheck);
        long observed = SystemClock.elapsedRealtime();
        if (retained.accepted && retained.state.phase == AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION
                && current.phase == AndroidCentralRoute.Phase.CONNECTING && !current.connectionError133
                && current.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY
                && !enrollmentRecordPending && !replacementCheck
                && enrolledRecovery.repeatedTimeouts(enrollmentRecord, exact.ownerToken, observed)
                && exact.connectionAttempt.beginPresenceWindow(retained.state.expected, observed)) {
            diagnosticDecision("slow_series", "fresh_le_or_absolute_deadline",
                    connectionRecoverySnapshot(observed));
        }
        diagnosticDecision("silent_registration_probe", "registered",
                "registration_proof=" + (callbackProof ? "connection_133_callback" : "positive_client_if")
                        + silentEvidence(current, exact)
                        + ", " + connectionTransitionDecision(retained)
                        + ", " + connectionRecoverySnapshot(SystemClock.elapsedRealtime()));
        if (!retained.accepted) return false;
        // The update-specific positive registration check has already preserved the
        // original late-success budget. Remember an early Classic hint only in this
        // exact wait for a possible later 133. It cannot preempt the early LE scan.
        if (replacementCheck && enrollmentPresenceAt >= 0L) {
            long age = SystemClock.elapsedRealtime() - enrollmentPresenceAt;
            enrollmentPresenceAt = -1L;
            boolean usable = age >= 0L && age < AndroidCentralRoute.CONNECT_TIMEOUT_MS
                    && !closed && !ingressFrozen && !enrollmentReadPending
                    && enrollmentRecord != null && !enrollmentRecordPending
                    && current.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY
                    && !current.connectionError133 && current.sameOwnerReassertions == 0
                    && retained.state.phase == AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION
                    && !exact.connectionAttempt.firstResponseQueued();
            if (usable) {
                selectedPhonePresencePending = true;
                enrolledRecovery.earlyClassicPrompt(exact.ownerToken);
            }
            diagnosticDecision("enrollment_presence", usable ? "registered" : "discarded",
                    "age_ms=" + age);
        }
        apply(retained);
        return true;
    }

    private static GattRegistrationProbeV2.Result registeredClientIf(BluetoothGatt gatt) {
        return GattRegistrationProbeV2.read(gatt);
    }

    private void postRouteDeadline(BleRouteToken token) {
        dispatchMain(() -> {
            AndroidCentralRoute.State current = state;
            if (current == null) return;
            if (current.phase == AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION) {
                apply(AndroidCentralRoute.systemConnectionRecoveryElapsed(current, token));
            } else {
                apply(AndroidCentralRoute.deadline(current, token));
            }
        });
    }

    private void postConnected(BleRouteToken token, boolean success) {
        dispatchMain(() -> {
            AndroidCentralRoute.State current = state;
            if (current != null) apply(AndroidCentralRoute.connected(current, token, success));
        });
    }

    private void postServices(BleRouteToken token, IphoneGattInventoryV2 inventory) {
        dispatchMain(() -> {
            AndroidCentralRoute.State current = state;
            if (current != null) {
                apply(AndroidCentralRoute.servicesDiscovered(current, token, inventory));
            }
        });
    }

    private void postPeerProof(BleRouteToken token, IphoneBlePeerProof proof) {
        dispatchMain(() -> {
            AndroidCentralRoute.State current = state;
            if (current != null) apply(AndroidCentralRoute.peerProof(
                    current, token, proof, proof == null
                            ? GattResultV2.TRANSIENT_FAILURE : GattResultV2.SUCCESS));
        });
    }

    private void postSubscription(BleRouteToken token, RawOperation operation,
                                  GattResultV2 result) {
        dispatchMain(() -> completeSubscription(token, operation, result, null));
    }

    private void completeSubscription(BleRouteToken token, RawOperation operation,
                                      GattResultV2 result,
                                      BluetoothGattCharacteristic characteristic) {
        AndroidCentralRoute.State current = state;
        if (current == null) return;
        if (current.requiresLiveBond() && !exactEnrolledBondLive()) {
            resetCurrentOwner("enrolled link no longer attributable during ANCS subscription");
            return;
        }
        switch (operation) {
            case SUBSCRIBE_SERVICE_CHANGED:
                apply(AndroidCentralRoute.serviceChangedSubscribed(current, token, result));
                break;
            case SUBSCRIBE_ROUTE_CONTROL:
                apply(AndroidCentralRoute.routeControlSubscribed(current, token, result));
                break;
            case SUBSCRIBE_TELEMETRY:
                BleRouteTransition<AndroidCentralRoute.State> telemetry =
                        AndroidCentralRoute.telemetrySubscribed(current, token, result);
                if (telemetry.accepted && result == GattResultV2.SUCCESS
                        && characteristic != null) {
                    telemetryCharacteristic = characteristic;
                    telemetrySubscriptionToken = token;
                    scheduleTelemetryRefresh();
                }
                apply(telemetry);
                break;
            case SUBSCRIBE_CAR_REMOTE:
                if (result == GattResultV2.SUCCESS && characteristic != null) {
                    carRemoteCharacteristic = characteristic;
                    carRemoteSubscriptionToken = token;
                    drainDeferredAncsAfterGatt();
                    scheduleCarRemoteDrain(0L);
                } else {
                    drainDeferredAncsAfterGatt();
                    scheduleCarRemoteSubscribe(token, 250L);
                }
                break;
            case SUBSCRIBE_NOTIFICATION_SOURCE:
                apply(AndroidCentralRoute.notificationSourceSubscribed(current, token, result));
                break;
            case SUBSCRIBE_DATA_SOURCE:
                apply(AndroidCentralRoute.dataSourceSubscribed(current, token, result));
                break;
            default:
                break;
        }
    }

    private void beginAncsSession(BleRouteToken token) {
        closeAncsSession();
        long sessionId;
        try {
            sessionId = ancsSessionCursor.next();
        } catch (IllegalStateException exhausted) {
            reportError(IphoneTransportErrorV2.Kind.PROTOCOL,
                    exhausted.getMessage(), false);
            poisonCurrentAncsOwner(exhausted.getMessage());
            return;
        }
        ancsSession = new AncsSessionTokenV2(token.epoch, token.ownerId, sessionId);
        ancsRequestTrace.reset();
        ancsTrace.begin(sessionId);
        ancs.begin(ancsSession);
    }

    private void closeAncsSession() {
        finishReplayBoost(owner);
        cancelHelperIdentityCommit();
        if (ancsSession != null) {
            applyAncsEffects(ancs.close(ancsSession));
            ancsSession = null;
        }
        // A raw write remains in the Android FIFO until its callback. C/A retries rather than
        // overlapping it after ingress freeze.
    }

    private void clearTelemetrySubscription() {
        cancelTelemetryRefresh();
        clearDeferredAncsRequest(null);
        if (pendingGatt != null && pendingGatt.type == RawOperation.REQUEST_TELEMETRY) {
            pendingGatt = null;
        }
        telemetryCharacteristic = null;
        telemetrySubscriptionToken = null;
        clearStandardBatteryMonitoring();
    }

    /** C5 is optional for Helper 52 compatibility and never participates in ANCS readiness. */
    private void subscribeCarRemoteIfPresent(BleRouteToken token) {
        long backoff = Math.max(0L, carRemoteRetryNotBeforeMillis
                - android.os.SystemClock.elapsedRealtime());
        if (backoff > 0L) {
            scheduleCarRemoteSubscribe(token, backoff);
            return;
        }
        BluetoothGattCharacteristic characteristic = characteristic(
                IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                IphoneBleProtocolV2.CAR_REMOTE_CHARACTERISTIC);
        if (characteristic == null
                || (!indicatable(characteristic) && !notifiable(characteristic))) return;
        if (!writableWithoutResponse(characteristic)) {
            // Helper 67 and older require an acknowledged C5 write.  On this Android 9 stack a
            // missing optional callback poisons the shared ATT FIFO, so leave C5 off rather than
            // sacrificing a healthy ANCS owner.  Installing Helper 68 enables the safe path.
            reportPlatformDiagnostic(token,
                    "c5_disabled reason=no_write_without_response ancs_preserved=true");
            return;
        }
        // An ANCS transaction owns priority through its Data Source response, not only until
        // the Control Point write callback releases Android's raw ATT slot.  Optional C5
        // setup must follow the same rule as C5 data, telemetry and battery probes; otherwise
        // a slow initial iOS replay can interleave a new CCCD write with the pending response.
        if (pendingGatt != null || deferredAncsRequest != null || !requestTimers.isEmpty()
                || !controlRetryTimers.isEmpty()) {
            scheduleCarRemoteSubscribe(token, 150L);
            return;
        }
        subscribe(token, RawOperation.SUBSCRIBE_CAR_REMOTE,
                IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                IphoneBleProtocolV2.CAR_REMOTE_CHARACTERISTIC,
                indicatable(characteristic));
    }

    private void scheduleCarRemoteSubscribe(BleRouteToken token, long delayMillis) {
        if (carRemoteSubscribeTimer != null || token == null) return;
        carRemoteSubscribeTimer = () -> {
            carRemoteSubscribeTimer = null;
            if (closed || ingressFrozen || state == null || !state.isReady()
                    || owner == null || !token.sameOwner(owner.ownerToken)
                    || carRemoteSubscriptionToken != null) return;
            subscribeCarRemoteIfPresent(token);
        };
        main.postDelayed(carRemoteSubscribeTimer, Math.max(0L, delayMillis));
    }

    private void clearCarRemoteChannel() {
        if (carRemoteSubscribeTimer != null) main.removeCallbacks(carRemoteSubscribeTimer);
        if (carRemoteDrainTimer != null) main.removeCallbacks(carRemoteDrainTimer);
        if (carRemoteWriteSettleTimer != null) {
            main.removeCallbacks(carRemoteWriteSettleTimer);
        }
        carRemoteSubscribeTimer = null;
        carRemoteDrainTimer = null;
        carRemoteWriteSettleTimer = null;
        carRemoteWrites.clear();
        carRemoteCharacteristic = null;
        carRemoteSubscriptionToken = null;
        carRemoteWriteTimeouts = 0;
        carRemoteRetryNotBeforeMillis = 0L;
        carRemoteNoResponseWrites = 0L;
        carRemoteSubmittedAt = -1L;
        carRemoteLastPulseAt = -1L;
        carRemoteRejectedStateAt = -1L;
        carRemotePulseUsed = false;
        if (pendingGatt != null && (pendingGatt.type == RawOperation.WRITE_CAR_REMOTE
                || pendingGatt.type == RawOperation.SUBSCRIBE_CAR_REMOTE)) {
            pendingGatt = null;
        }
    }

    private void carRemoteWritePulse(long receivedAt, PendingGattOperation atReceipt) {
        if (carRemoteSubmittedAt < 0L || receivedAt < carRemoteSubmittedAt) return;
        carRemoteSubmittedAt = -1L;
        carRemoteLastPulseAt = receivedAt;
        if (atReceipt != null || carRemoteRejectedStateAt < 0L || receivedAt <= carRemoteRejectedStateAt
                || carRemotePulseUsed || carRemoteDrainTimer == null
                || !carRemoteWrites.singleStatePending() || pendingGatt != null
                || closed || ingressFrozen || owner == null || owner.closing
                || !owner.connected || !owner.registrationProven
                || !ProcessGattRegistrationGateV2.owns(owner)
                || state == null || !state.isReady() || carRemoteSubscriptionToken == null
                || !carRemoteSubscriptionToken.sameOwner(owner.ownerToken)
                || deferredAncsRequest != null || !requestTimers.isEmpty()
                || !controlRetryTimers.isEmpty()) return;
        // Advance one already-budgeted retry only. A delayed pulse never retires a
        // newer slot, resends an accepted frame, or clears the reject counter.
        carRemotePulseUsed = true;
        carRemoteRetryNotBeforeMillis = 0L;
        main.removeCallbacks(carRemoteDrainTimer);
        carRemoteDrainTimer = null;
        scheduleCarRemoteDrain(0L);
        reportPlatformDiagnostic(owner.ownerToken,
                "c5_state_retry_ready after_ms=" + (receivedAt - carRemoteRejectedStateAt)
                        + ", rejects=" + carRemoteWriteTimeouts + ", peer_ack=unobserved");
    }

    private void scheduleCarRemoteDrain(long delayMillis) {
        if (carRemoteDrainTimer != null) return;
        carRemoteDrainTimer = new Runnable() {
            @Override public void run() {
                if (carRemoteDrainTimer != this) return;
                carRemoteDrainTimer = null;
                drainCarRemoteWrites();
            }
        };
        main.postDelayed(carRemoteDrainTimer, Math.max(0L, delayMillis));
    }

    private void drainCarRemoteWrites() {
        GattOwner exactOwner = owner;
        BluetoothGattCharacteristic characteristic = carRemoteCharacteristic;
        BleRouteToken subscription = carRemoteSubscriptionToken;
        if (closed || ingressFrozen || exactOwner == null || exactOwner.gatt == null
                || exactOwner.closing || !exactOwner.registrationProven
                || !ProcessGattRegistrationGateV2.owns(exactOwner)
                || !exactOwner.connected || state == null || !state.isReady()
                || characteristic == null || subscription == null
                || !subscription.sameOwner(exactOwner.ownerToken)) {
            carRemoteWrites.clear();
            return;
        }
        if (carRemoteWrites.isEmpty()) return;
        long quarantineRemaining = Math.max(0L, carRemoteRetryNotBeforeMillis
                - SystemClock.elapsedRealtime());
        if (quarantineRemaining > 0L) {
            scheduleCarRemoteDrain(quarantineRemaining);
            return;
        }
        if (carRemoteWrites.expirePausedState(SystemClock.elapsedRealtime())) {
            reportPlatformDiagnostic(exactOwner.ownerToken, "c5_state_expired ancsPreserved=true");
            if (carRemoteWrites.isEmpty()) return;
        }
        if (carRemoteWrites.expirePausedSync(SystemClock.elapsedRealtime())) {
            reportPlatformDiagnostic(exactOwner.ownerToken,
                    "c5_catalog_expired ancsPreserved=true");
            if (!carRemoteWrites.isEmpty()) scheduleCarRemoteDrain(CAR_REMOTE_INTER_FRAME_MS);
            return;
        }
        if (pendingGatt != null || deferredAncsRequest != null || !requestTimers.isEmpty()
                || !controlRetryTimers.isEmpty()) {
            scheduleCarRemoteDrain(CAR_REMOTE_ANCS_PAUSE_MS);
            return;
        }
        // If this stack recently emitted WRITE callbacks but the preceding accepted write
        // is still silent, leave a short gap before CATALOG only. No pending ATT slot,
        // no assumption of remote delivery and no renewable timer on a missing callback.
        if (carRemoteWriteTimeouts == 0 && carRemoteSubmittedAt >= 0L && carRemoteLastPulseAt >= 0L
                && carRemoteLastPulseAt <= carRemoteSubmittedAt
                && carRemoteSubmittedAt - carRemoteLastPulseAt < CAR_REMOTE_RECENT_PULSE_MS
                && carRemoteWrites.catalogAtHead()) {
            long elapsed = SystemClock.elapsedRealtime() - carRemoteSubmittedAt;
            if (elapsed >= 0L && elapsed < CAR_REMOTE_CATALOG_GAP_MS) {
                scheduleCarRemoteDrain(CAR_REMOTE_CATALOG_GAP_MS - elapsed);
                return;
            }
        }
        byte[] frame = carRemoteWrites.poll();
        if (frame == null) return;
        if (!writableWithoutResponse(characteristic)) {
            carRemoteWrites.clear();
            reportPlatformDiagnostic(exactOwner.ownerToken,
                    "c5_disabled reason=write_without_response_lost ancs_preserved=true");
            return;
        }
        characteristic.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
        characteristic.setValue(frame);
        PendingGattOperation pending = new PendingGattOperation(frame, characteristic);
        pendingGatt = pending;
        boolean started;
        boolean threw = false;
        long startedAt = SystemClock.elapsedRealtime();
        try {
            started = exactOwner.gatt.writeCharacteristic(characteristic);
        } catch (RuntimeException rejected) {
            started = false;
            threw = true;
        }
        long returnedAt = SystemClock.elapsedRealtime();
        long callMs = Math.max(0L, returnedAt - startedAt);
        if (callMs >= CAR_REMOTE_SLOW_MS) {
            reportPlatformDiagnostic(exactOwner.ownerToken, "c5_platform_slow call_ms=" + callMs
                    + ", frame=" + IphoneCarRemoteProtocolV1.decode(frame).type
                    + ", local_accept=" + started + ", threw=" + threw + ", peer_ack=unobserved");
        }
        if (!started) {
            pendingGatt = null;
            int rejects = carRemoteWriteTimeouts == Integer.MAX_VALUE
                    ? Integer.MAX_VALUE : carRemoteWriteTimeouts + 1;
            carRemoteWriteTimeouts = rejects;
            boolean isolatedState = !threw && rejects <= CAR_REMOTE_REJECT_LIMIT
                    && carRemoteWrites.isEmpty()
                    && IphoneCarRemoteProtocolV1.decode(frame).type == IphoneCarRemoteProtocolV1.Type.STATE;
            carRemoteRejectedStateAt = isolatedState ? returnedAt : -1L;
            if (rejects >= CAR_REMOTE_REJECT_LIMIT) {
                int queued = carRemoteWrites.size();
                int shift = Math.max(0, Math.min(3, rejects - CAR_REMOTE_REJECT_LIMIT));
                long backoff = Math.min(CAR_REMOTE_BACKOFF_MAX_MS,
                        CAR_REMOTE_BACKOFF_MIN_MS << shift);
                // On KX11 the preceding Android WRITE callback arrived 30 ms after the
                // final retry. Allow one extra pacing interval for a busy local slot,
                // without raising the attempt limit or holding the slot for ANCS.
                if (isolatedState && carRemoteSubmittedAt >= 0L && !carRemotePulseUsed) {
                    backoff += CAR_REMOTE_ANCS_PAUSE_MS;
                }
                carRemoteRetryNotBeforeMillis = android.os.SystemClock.elapsedRealtime()
                        + backoff;
                // A false return means this write never entered the Android queue.
                // Keep the ordered bootstrap once, with no ATT slot held. A throw
                // or another rejection must not schedule an indefinite retry.
                if (!threw && rejects == CAR_REMOTE_REJECT_LIMIT
                        && carRemoteWrites.pauseRejectedSync(frame,
                                carRemoteRetryNotBeforeMillis + CAR_REMOTE_SYNC_GRACE_MS)) {
                    scheduleCarRemoteDrain(backoff);
                    reportPlatformDiagnostic(exactOwner.ownerToken,
                            "c5_catalog_paused queued=" + carRemoteWrites.size()
                                    + ", backoffMs=" + backoff + ", ancsPreserved=true");
                    return;
                }
                if (!threw && rejects == CAR_REMOTE_REJECT_LIMIT
                        && carRemoteWrites.pauseRejectedState(frame,
                                carRemoteRetryNotBeforeMillis + CAR_REMOTE_SYNC_GRACE_MS)) {
                    scheduleCarRemoteDrain(backoff);
                    reportPlatformDiagnostic(exactOwner.ownerToken,
                            "c5_state_paused synchronousRejects=" + rejects + ", backoffMs=" + backoff
                                    + ", ancsPreserved=true");
                    return;
                }
                carRemoteWrites.clear();
                reportPlatformDiagnostic(exactOwner.ownerToken,
                        "c5_quarantined synchronousRejects=" + rejects
                                + ", backoffMs=" + backoff
                                + ", queued_before_clear=" + queued + ", threw=" + threw
                                + ", frame=" + IphoneCarRemoteProtocolV1.decode(frame).type
                                + ", ancsPreserved=true");
                return;
            }
            // Android rejected this operation synchronously. Leave the ATT slot free for
            // ANCS and spread the same four retries over 1.2 s rather than a 400 ms burst.
            // The frame queue coalesces fresher state before the next drain.
            long retryMs = CAR_REMOTE_RETRY_BASE_MS << (rejects - 1);
            carRemoteWrites.offerFirst(frame);
            scheduleCarRemoteDrain(retryMs);
            if (rejects == 1) reportPlatformDiagnostic(exactOwner.ownerToken,
                    "c5_retry first_delay_ms=" + retryMs + ", threw=" + threw
                            + ", frame=" + IphoneCarRemoteProtocolV1.decode(frame).type
                            + ", prior_write_silent=" + (carRemoteSubmittedAt >= 0L)
                            + ", ancsPreserved=true");
            return;
        }
        if (carRemoteWriteTimeouts > 0) reportPlatformDiagnostic(exactOwner.ownerToken,
                "c5_write_accepted_after_rejects count=" + carRemoteWriteTimeouts
                        + ", frame=" + IphoneCarRemoteProtocolV1.decode(frame).type
                        + ", peer_ack=unobserved");
        carRemoteSubmittedAt = returnedAt;
        carRemoteRejectedStateAt = -1L;
        carRemotePulseUsed = false;
        // The local write was accepted even if ANCS preempts the pacing timer.
        // A busy slot on the next frame must start a new rejection sequence.
        carRemoteWriteTimeouts = 0;
        carRemoteRetryNotBeforeMillis = 0L;
        carRemoteWriteSettleTimer = () -> {
            carRemoteWriteSettleTimer = null;
            if (pendingGatt != pending || owner != exactOwner) return;
            // WRITE_TYPE_NO_RESPONSE has no remote acknowledgement to wait for.  Release only
            // the local pacing slot, then service a deferred ANCS request before the next C5
            // frame.  A C5 fault can therefore never tear down the exact ANCS GATT owner.
            pendingGatt = null;
            carRemoteNoResponseWrites = carRemoteNoResponseWrites == Long.MAX_VALUE
                    ? 1L : carRemoteNoResponseWrites + 1L;
            int queued = carRemoteWrites.size();
            long afterReturn = Math.max(0L, SystemClock.elapsedRealtime() - returnedAt);
            long lateMs = Math.max(0L, afterReturn - CAR_REMOTE_NO_RESPONSE_SETTLE_MS);
            if (lateMs >= CAR_REMOTE_SLOW_MS || carRemoteNoResponseWrites == 1L
                    || carRemoteNoResponseWrites % 64L == 0L) {
                reportPlatformDiagnostic(exactOwner.ownerToken,
                        "c5_no_response_drain writes=" + carRemoteNoResponseWrites
                                + ", queued=" + queued
                                + ", settleMs=" + CAR_REMOTE_NO_RESPONSE_SETTLE_MS
                                + ", call_ms=" + callMs + ", settle_late_ms=" + lateMs
                                + ", frame=" + IphoneCarRemoteProtocolV1.decode(frame).type
                                + ", peer_ack=unobserved, ancsPreserved=true");
            }
            boolean ancsWaiting = deferredAncsRequest != null;
            drainDeferredAncsAfterGatt();
            scheduleCarRemoteDrain(ancsWaiting
                    ? CAR_REMOTE_NO_RESPONSE_SETTLE_MS : CAR_REMOTE_INTER_FRAME_MS);
        };
        // Diagnostics can themselves take time. Pace from the local Android return.
        main.postDelayed(carRemoteWriteSettleTimer, Math.max(0L,
                CAR_REMOTE_NO_RESPONSE_SETTLE_MS - (SystemClock.elapsedRealtime() - returnedAt)));
    }

    private void cancelTelemetryRefresh() {
        Runnable timer = telemetryRefreshTimer;
        telemetryRefreshTimer = null;
        if (timer != null) main.removeCallbacks(timer);
    }

    private void scheduleTelemetryRefresh() {
        scheduleTelemetryRefreshAfter(TELEMETRY_REFRESH_QUIET_MS);
    }

    private void scheduleTelemetryRefreshAfter(long delayMillis) {
        cancelTelemetryRefresh();
        if (telemetryCharacteristic == null || telemetrySubscriptionToken == null) return;
        Runnable timer = this::runTelemetryRefresh;
        telemetryRefreshTimer = timer;
        main.postDelayed(timer, Math.max(1L, delayMillis));
    }

    /** Helper 52 refresh request; serialized behind ANCS and never treated as ANCS failure. */
    private void runTelemetryRefresh() {
        telemetryRefreshTimer = null;
        GattOwner exactOwner = owner;
        AndroidCentralRoute.State current = state;
        BleRouteToken subscription = telemetrySubscriptionToken;
        if (closed || ingressFrozen || exactOwner == null || current == null
                || subscription == null || telemetryCharacteristic == null
                || exactOwner.gatt == null || !exactOwner.connected
                || !subscription.sameOwner(exactOwner.ownerToken)
                || !AndroidCentralRoute.acceptsTelemetry(current, subscription)) return;
        if (pendingGatt != null) {
            if (pendingGatt.type == RawOperation.REQUEST_TELEMETRY) {
                pendingGatt = null;
                scheduleTelemetryRefreshAfter(TELEMETRY_REFRESH_RETRY_MS);
                drainDeferredAncsAfterGatt();
            } else {
                scheduleTelemetryRefreshAfter(TELEMETRY_REFRESH_RETRY_MS);
            }
            return;
        }
        if (!requestTimers.isEmpty() || !controlRetryTimers.isEmpty()) {
            scheduleTelemetryRefreshAfter(TELEMETRY_REFRESH_RETRY_MS);
            return;
        }
        BluetoothGattCharacteristic control = characteristic(
                IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                IphoneBleProtocolV2.CONTROL_CHARACTERISTIC);
        if (control == null || !writable(control)) {
            // Helper 51 has no R contract. Keep the route alive and retry only at quiet cadence.
            scheduleTelemetryRefresh();
            return;
        }
        byte[] request = new byte[20];
        request[0] = 0x52;
        request[1] = (byte) IphoneBleProtocolV2.VERSION;
        request[2] = 1; // Android-central route.
        byte[] token = IphoneBleControlProtocolV2.newSwitchToken(enrollmentRandom);
        System.arraycopy(token, 0, request, 4, token.length);
        control.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
        control.setValue(request);
        PendingGattOperation pending = new PendingGattOperation(
                RawOperation.REQUEST_TELEMETRY, subscription, null, control, null);
        pendingGatt = pending;
        boolean started;
        try {
            started = exactOwner.gatt.writeCharacteristic(control);
        } catch (RuntimeException rejected) {
            started = false;
        }
        if (!started) pendingGatt = null;
        // This watchdog also handles old Helper 51 rejecting/ignoring R without harming ANCS.
        scheduleTelemetryRefreshAfter(TELEMETRY_REFRESH_RETRY_MS);
        if (!started) drainDeferredAncsAfterGatt();
    }

    private void drainDeferredAncsAfterGatt() {
        Runnable scheduled = deferredAncsDrainTimer;
        deferredAncsDrainTimer = null;
        if (scheduled != null) main.removeCallbacks(scheduled);
        if (pendingGatt != null) {
            scheduleDeferredAncsDrain(ANCS_CONTROL_WRITE_RETRY_BASE_MS);
            return;
        }
        AncsRequestTokenV2 request = deferredAncsRequest;
        byte[] value = deferredAncsValue;
        deferredAncsRequest = null;
        deferredAncsValue = null;
        if (request != null && value != null && requestTimers.containsKey(request)) {
            writeControlPoint(request, value);
        } else if (telemetryRefreshTimer == null) {
            scheduleTelemetryRefresh();
        }
    }

    private void deferAncsWrite(AncsRequestTokenV2 request, byte[] value,
                                long delayMillis, String reason) {
        if (request == null || value == null) return;
        if (deferredAncsRequest != null && !deferredAncsRequest.equals(request)) {
            // The platform-neutral core permits one request only. Retain its oldest exact token;
            // a second token would indicate a core invariant violation and will hit its watchdog.
            reportPlatformDiagnostic(owner.ownerToken,
                    "ancs_control_defer_collision retained=" + deferredAncsRequest
                            + ", rejected=" + request);
            return;
        }
        deferredAncsRequest = request;
        deferredAncsValue = value.clone();
        traceAncsRequest(AncsRequestDiagnosticsV2.Stage.DEFERRED,
                request, ancsControlSynchronousRejects);
        scheduleDeferredAncsDrain(delayMillis);
    }

    private void scheduleDeferredAncsDrain(long delayMillis) {
        if (deferredAncsDrainTimer != null) return;
        deferredAncsDrainTimer = () -> {
            deferredAncsDrainTimer = null;
            drainDeferredAncsAfterGatt();
        };
        main.postDelayed(deferredAncsDrainTimer, Math.max(0L, delayMillis));
    }

    /** Cancels only a local retry; the ANCS core remains the owner of request completion. */
    private void clearDeferredAncsRequest(AncsRequestTokenV2 exactRequest) {
        if (exactRequest != null && deferredAncsRequest != null
                && !exactRequest.equals(deferredAncsRequest)) return;
        deferredAncsRequest = null;
        deferredAncsValue = null;
        ancsControlSynchronousRejects = 0;
        Runnable timer = deferredAncsDrainTimer;
        deferredAncsDrainTimer = null;
        if (timer != null) main.removeCallbacks(timer);
    }

    /** A no-response C5 write is already on the wire; release its local pacing slot for ANCS. */
    private void preemptCarRemoteWriteForAncs() {
        PendingGattOperation pending = pendingGatt;
        if (pending == null || pending.type != RawOperation.WRITE_CAR_REMOTE) return;
        if (carRemoteWriteSettleTimer != null) {
            main.removeCallbacks(carRemoteWriteSettleTimer);
            carRemoteWriteSettleTimer = null;
        }
        pendingGatt = null;
        carRemoteNoResponseWrites = carRemoteNoResponseWrites == Long.MAX_VALUE
                ? 1L : carRemoteNoResponseWrites + 1L;
        scheduleCarRemoteDrain(CAR_REMOTE_NO_RESPONSE_SETTLE_MS);
    }

    /**
     * Restores HA1159's standard Battery Service path after the v2 ANCS graph is ready.
     * ANCS remains strictly higher priority: this optional probe never starts while a control
     * request or another ATT operation is active.
     */
    private void scheduleStandardBatteryMonitoring(long delayMillis) {
        if (batteryProbeStage >= 4 || ingressFrozen || owner == null || owner.gatt == null) return;
        if (batteryProbeTimer != null) main.removeCallbacks(batteryProbeTimer);
        batteryProbeTimer = () -> {
            batteryProbeTimer = null;
            advanceStandardBatteryMonitoring();
        };
        main.postDelayed(batteryProbeTimer, Math.max(0L, delayMillis));
    }

    private void advanceStandardBatteryMonitoring() {
        if (ingressFrozen || owner == null || owner.gatt == null || !owner.connected
                || state == null || state.phase != AndroidCentralRoute.Phase.READY) return;
        if (batteryStatusCharacteristic == null && batteryLevelCharacteristic == null) {
            BluetoothGattService service = owner.gatt.getService(BATTERY_SERVICE);
            if (service != null) {
                batteryStatusCharacteristic = service.getCharacteristic(BATTERY_LEVEL_STATUS);
                batteryLevelCharacteristic = service.getCharacteristic(BATTERY_LEVEL);
            }
        }
        if (pendingGatt != null || !requestTimers.isEmpty()) {
            if (++batteryProbeRetries <= BATTERY_PROBE_RETRY_LIMIT) {
                scheduleStandardBatteryMonitoring(BATTERY_PROBE_RETRY_MS);
            }
            return;
        }
        batteryProbeRetries = 0;
        while (batteryProbeStage < 4) {
            RawOperation operation;
            BluetoothGattCharacteristic characteristic;
            boolean read;
            switch (batteryProbeStage) {
                case 0:
                    operation = RawOperation.READ_BATTERY_STATUS;
                    characteristic = batteryStatusCharacteristic;
                    read = true;
                    break;
                case 1:
                    operation = RawOperation.READ_BATTERY_LEVEL;
                    characteristic = batteryLevelCharacteristic;
                    read = true;
                    break;
                case 2:
                    operation = RawOperation.SUBSCRIBE_BATTERY_STATUS;
                    characteristic = batteryStatusCharacteristic;
                    read = false;
                    break;
                default:
                    operation = RawOperation.SUBSCRIBE_BATTERY_LEVEL;
                    characteristic = batteryLevelCharacteristic;
                    read = false;
                    break;
            }
            if (characteristic == null || (read ? !readable(characteristic)
                    : !notifiable(characteristic))) {
                batteryProbeStage++;
                continue;
            }
            boolean started = read
                    ? startStandardBatteryRead(operation, characteristic)
                    : startStandardBatterySubscription(operation, characteristic);
            if (started) return;
            batteryProbeStage++;
        }
    }

    private boolean startStandardBatteryRead(RawOperation operation,
                                             BluetoothGattCharacteristic characteristic) {
        PendingGattOperation pending = new PendingGattOperation(operation,
                owner.ownerToken, null, characteristic, null);
        pendingGatt = pending;
        boolean started;
        try {
            started = owner.gatt.readCharacteristic(characteristic);
        } catch (RuntimeException error) {
            started = false;
        }
        if (!started) {
            pendingGatt = null;
            return false;
        }
        armStandardBatteryOperationWatchdog(pending);
        return true;
    }

    private boolean startStandardBatterySubscription(
            RawOperation operation, BluetoothGattCharacteristic characteristic) {
        BluetoothGattDescriptor descriptor =
                characteristic.getDescriptor(AncsProtocol.CLIENT_CONFIGURATION);
        if (descriptor == null) return false;
        boolean notificationSet;
        try {
            notificationSet = owner.gatt.setCharacteristicNotification(characteristic, true);
        } catch (RuntimeException error) {
            notificationSet = false;
        }
        if (!notificationSet) return false;
        descriptor.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
        PendingGattOperation pending = new PendingGattOperation(operation,
                owner.ownerToken, null, characteristic, descriptor);
        pendingGatt = pending;
        boolean started;
        try {
            started = owner.gatt.writeDescriptor(descriptor);
        } catch (RuntimeException error) {
            started = false;
        }
        if (!started) {
            pendingGatt = null;
            return false;
        }
        armStandardBatteryOperationWatchdog(pending);
        return true;
    }

    private void armStandardBatteryOperationWatchdog(PendingGattOperation expected) {
        if (batteryProbeTimer != null) main.removeCallbacks(batteryProbeTimer);
        batteryProbeTimer = () -> {
            batteryProbeTimer = null;
            if (pendingGatt != expected || !isStandardBatteryOperation(expected.type)) return;
            pendingGatt = null;
            batteryProbeStage++;
            scheduleStandardBatteryMonitoring(BATTERY_PROBE_RETRY_MS);
        };
        main.postDelayed(batteryProbeTimer, 3_000L);
    }

    private void cancelStandardBatteryOperationWatchdog() {
        if (batteryProbeTimer != null) main.removeCallbacks(batteryProbeTimer);
        batteryProbeTimer = null;
    }

    private void clearStandardBatteryMonitoring() {
        cancelStandardBatteryOperationWatchdog();
        batteryStatusCharacteristic = null;
        batteryLevelCharacteristic = null;
        batteryProbeStage = 0;
        batteryProbeRetries = 0;
        if (pendingGatt != null && isStandardBatteryOperation(pendingGatt.type)) {
            pendingGatt = null;
        }
    }

    private static boolean isStandardBatteryOperation(RawOperation operation) {
        return operation == RawOperation.READ_BATTERY_STATUS
                || operation == RawOperation.READ_BATTERY_LEVEL
                || operation == RawOperation.SUBSCRIBE_BATTERY_STATUS
                || operation == RawOperation.SUBSCRIBE_BATTERY_LEVEL;
    }

    private void acceptStandardBatteryValue(BluetoothGattCharacteristic characteristic,
                                            byte[] value) {
        if (value == null || value.length == 0 || listener == null) return;
        Integer percentage = null;
        String source = "";
        if (characteristic == batteryStatusCharacteristic) {
            percentage = PhoneConnectorPolicy.decodeBatteryLevelStatusLevel(value);
            source = "ble_bas_level_status";
        } else if (characteristic == batteryLevelCharacteristic) {
            int raw = value[0] & 0xff;
            if (raw <= 100) percentage = raw;
            source = "ble_bas";
        }
        if (percentage != null) {
            listener.onStandardBatteryPercentage(percentage, source);
        }
    }

    private void beginHelperIdentityCommit(
            BleRouteToken token,
            IphoneBlePeerProof proof,
            BleRouteTransition<AndroidCentralRoute.State> acceptedTransition) {
        if (pendingHelperIdentity != null || listener == null) {
            AndroidCentralRoute.State current = state;
            if (current != null) {
                apply(AndroidCentralRoute.peerProof(
                        current, token, null, GattResultV2.SUCCESS));
            }
            return;
        }
        cancelRouteTimer(token);
        IphoneTransportSessionListenerV2 exactListener = listener;
        PendingHelperIdentity gate = new PendingHelperIdentity(
                token, proof, acceptedTransition, exactListener);
        gate.deadline = () -> finishHelperIdentityCommit(gate, false);
        pendingHelperIdentity = gate;
        main.postDelayed(gate.deadline, IDENTITY_COMMIT_TIMEOUT_MS);
        try {
            exactListener.offerHelperInstallationId(
                    proof.peerId,
                    accepted -> dispatchMain(
                            () -> finishHelperIdentityCommit(gate, accepted)));
        } catch (RuntimeException rejected) {
            finishHelperIdentityCommit(gate, false);
        }
    }

    private void finishHelperIdentityCommit(PendingHelperIdentity gate, boolean accepted) {
        if (pendingHelperIdentity != gate) return;
        pendingHelperIdentity = null;
        if (gate.deadline != null) main.removeCallbacks(gate.deadline);
        AndroidCentralRoute.State current = state;
        if (current == null || listener != gate.sessionListener || ingressFrozen
                || current.expected == null || !current.expected.equals(gate.token)) {
            return;
        }
        if (accepted) {
            apply(gate.acceptedTransition);
        } else {
            apply(AndroidCentralRoute.peerProof(
                    current, gate.token, null, GattResultV2.SUCCESS));
        }
    }

    private void cancelHelperIdentityCommit() {
        PendingHelperIdentity gate = pendingHelperIdentity;
        pendingHelperIdentity = null;
        if (gate != null && gate.deadline != null) main.removeCallbacks(gate.deadline);
    }

    private void applyAncsEffects(List<AncsConsumerEffectV2> effects) {
        if (effects == null) return;
        for (AncsConsumerEffectV2 effect : effects) {
            switch (effect.type) {
                case WRITE_CONTROL_POINT:
                    try {
                        ancsRequestTrace.begin(effect.request, ancs.diagnosticSnapshot(),
                                SystemClock.elapsedRealtime());
                    } catch (Throwable ignored) {
                        diagnosticSinkFailures.incrementAndGet();
                    }
                    writeControlPoint(effect.request, effect.value);
                    break;
                case ARM_REQUEST_DEADLINE:
                    armRequestDeadline(effect.request);
                    break;
                case CANCEL_REQUEST_DEADLINE:
                    traceAncsRequest("response complete".equals(effect.detail)
                                    ? AncsRequestDiagnosticsV2.Stage.COMPLETED
                                    : AncsRequestDiagnosticsV2.Stage.CANCELLED,
                            effect.request, 0);
                    cancelRequestDeadline(effect.request);
                    break;
                case INVALID_PARAMETER:
                    diagnosticDecision("request_rejected", "ANCS_INVALID_PARAMETER",
                            "status=" + AncsProtocol.ERROR_INVALID_PARAMETER + ", request="
                                    + effect.request + ", " + effect.detail + ", action=continue_queue");
                    break;
                case ARM_REPLAY_QUIET:
                    armReplayQuiet(effect.generation);
                    break;
                case CANCEL_REPLAY_QUIET:
                    cancelReplayQuiet();
                    break;
                case NOTIFICATION_EVENT:
                    if (listener != null) listener.onNotificationEvent(effect.event);
                    break;
                case NOTIFICATION:
                    if (owner != null) {
                        reportPlatformDiagnostic(owner.ownerToken,
                                ancsTrace.decodedNotification());
                    }
                    if (listener != null) listener.onNotification(effect.notification);
                    break;
                case APP_NAME:
                    if (listener != null) listener.onAppName(effect.appName);
                    break;
                case TERMINATE_SESSION:
                    reportError(IphoneTransportErrorV2.Kind.PROTOCOL, effect.detail, true);
                    poisonCurrentAncsOwner(effect.detail);
                    break;
                case MALFORMED_SOURCE:
                case QUEUE_DROPPED:
                    reportError(IphoneTransportErrorV2.Kind.PROTOCOL, effect.detail, true);
                    break;
                case REPLAY_CHECKPOINT:
                case REPLAY_SUMMARY:
                    // Kept in the shared core for a journal adapter; not a user-visible error.
                    break;
            }
        }
    }

    private void writeControlPoint(AncsRequestTokenV2 request, byte[] value) {
        if (request == null || ancsSession == null || !request.session.equals(ancsSession)
                || owner == null || owner.gatt == null
                || ingressFrozen || state == null
                || !state.notificationsReady()
                || (state.requiresLiveBond() && !exactEnrolledBondLive())) {
            if (request != null) {
                applyAncsEffects(ancs.controlPointWriteResult(request, false));
            }
            return;
        }
        preemptCarRemoteWriteForAncs();
        if (pendingGatt != null) {
            // ANCS is the primary channel. A Notification Source edge may arrive while an
            // optional telemetry, battery or C5 operation owns the one Android ATT slot. Keep
            // the exact request pending behind that slot instead of falsely reporting a Control
            // Point rejection. Its existing 15-second request watchdog remains the hard bound.
            deferAncsWrite(request, value, ANCS_CONTROL_WRITE_RETRY_BASE_MS,
                    "att_slot_" + pendingGatt.type);
            return;
        }
        BluetoothGattCharacteristic control = characteristic(
                AncsProtocol.SERVICE, AncsProtocol.CONTROL_POINT);
        if (control == null) {
            applyAncsEffects(ancs.controlPointWriteResult(request, false));
            return;
        }
        control.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
        control.setValue(value);
        pendingGatt = new PendingGattOperation(RawOperation.WRITE_CONTROL_POINT,
                null, request, control, null);
        boolean started;
        try {
            started = owner.gatt.writeCharacteristic(control);
        } catch (RuntimeException error) {
            started = false;
        }
        if (!started) {
            pendingGatt = null;
            int rejects = Math.min(8, ancsControlSynchronousRejects + 1);
            ancsControlSynchronousRejects = rejects;
            long retry = Math.min(ANCS_CONTROL_WRITE_RETRY_MAX_MS,
                    ANCS_CONTROL_WRITE_RETRY_BASE_MS << Math.min(3, rejects - 1));
            // Android returns false when its local ATT queue is momentarily busy. No packet
            // reached iOS, so treating this as a protocol rejection needlessly tears down a
            // healthy ANCS owner. The existing request watchdog remains the terminal bound.
            deferAncsWrite(request, value, retry,
                    "android_gatt_busy_" + rejects);
        } else {
            ancsControlSynchronousRejects = 0;
            try { ancsTrace.noteControlPointWrite(); }
            catch (Throwable ignored) { diagnosticSinkFailures.incrementAndGet(); }
            traceAncsRequest(AncsRequestDiagnosticsV2.Stage.DISPATCHED, request, 0);
        }
    }

    private void transmitControlOnMain(ControlTransmit transmit,
                                       ControlCompletion completion) {
        if (!ownsSwitchSource(transmit.owner()) || !ingressFrozen
                || owner == null || owner.gatt == null || !owner.connected) {
            completeControlTransmit(transmit, completion,
                    ControlTransmitResult.TERMINAL_FAILURE, null);
            return;
        }
        if (pendingGatt != null) {
            completeControlTransmit(transmit, completion,
                    ControlTransmitResult.RETRYABLE_FAILURE, null);
            return;
        }
        BluetoothGattCharacteristic control = characteristic(
                IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                IphoneBleProtocolV2.CONTROL_CHARACTERISTIC);
        if (control == null || (control.getProperties()
                & BluetoothGattCharacteristic.PROPERTY_WRITE) == 0) {
            completeControlTransmit(transmit, completion,
                    ControlTransmitResult.TERMINAL_FAILURE, null);
            return;
        }
        IphoneRoleControlV2 roleControl = roleControl(transmit);
        if (roleControl == null) {
            completeControlTransmit(transmit, completion,
                    ControlTransmitResult.TERMINAL_FAILURE, null);
            return;
        }
        byte[] frame = roleControl.type == IphoneRoleControlV2.Type.CLOSE_REQUEST
                ? IphoneBleControlProtocolV2.encodeRoleClose(
                        roleControl.targetMode, roleControl.switchToken())
                : IphoneBleControlProtocolV2.encodeRoleCloseAck(
                        roleControl.targetMode, roleControl.switchToken());
        control.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
        control.setValue(frame);
        pendingGatt = new PendingGattOperation(transmit, completion, control);
        boolean started;
        try {
            started = owner.gatt.writeCharacteristic(control);
        } catch (RuntimeException error) {
            started = false;
        }
        if (!started) {
            pendingGatt = null;
            completeControlTransmit(transmit, completion,
                    ControlTransmitResult.RETRYABLE_FAILURE, roleControl);
        } else {
            lastOutboundControl = roleControl;
        }
    }

    private void completeControlTransmit(ControlTransmit transmit,
                                         ControlCompletion completion,
                                         ControlTransmitResult result,
                                         IphoneRoleControlV2 roleControl) {
        main.post(() -> {
            if (roleControl != null && listener != null) {
                listener.onRoleControlWriteResult(
                        roleControl, result == ControlTransmitResult.ACCEPTED);
            }
            completion.onComplete(transmit, result);
        });
    }

    private void cancelControlRetryOnMain(ControlTransmit transmit) {
        Runnable timer = controlRetryTimers.remove(transmit);
        if (timer != null) main.removeCallbacks(timer);
    }

    private IphoneRoleControlV2 roleControl(ControlTransmit transmit) {
        IphoneBleMode target;
        if (transmit.desiredRole()
                == Role.HELPER_CENTRAL_ANDROID_PERIPHERAL) {
            target = IphoneBleMode.ANDROID_PERIPHERAL;
        } else if (transmit.desiredRole()
                == Role.HELPER_PERIPHERAL_ANDROID_CENTRAL) {
            target = IphoneBleMode.ANDROID_CENTRAL;
        } else {
            return null;
        }
        IphoneRoleControlV2.Type type = transmit.frame() == ControlFrame.CLOSE_REQUEST
                ? IphoneRoleControlV2.Type.CLOSE_REQUEST
                : IphoneRoleControlV2.Type.CLOSE_ACK;
        return new IphoneRoleControlV2(
                type, target, transmit.wireToken().bytes());
    }

    private void armRequestDeadline(AncsRequestTokenV2 request) {
        // WRITE_CONTROL_POINT is emitted before ARM_REQUEST_DEADLINE. Do not clear a local
        // synchronous-busy retry which may already have been staged by that preceding effect.
        Runnable previous = requestTimers.remove(request);
        if (previous != null) main.removeCallbacks(previous);
        Runnable timer = () -> {
            requestTimers.remove(request);
            traceAncsRequest(AncsRequestDiagnosticsV2.Stage.DEADLINE, request, 0);
            clearDeferredAncsRequest(request);
            applyAncsEffects(ancs.requestDeadline(request));
        };
        requestTimers.put(request, timer);
        main.postDelayed(timer, AncsConsumerCoreV2.REQUEST_TIMEOUT_MS);
    }

    private void cancelRequestDeadline(AncsRequestTokenV2 request) {
        Runnable timer = requestTimers.remove(request);
        if (timer != null) main.removeCallbacks(timer);
        clearDeferredAncsRequest(request);
    }

    /**
     * Link interval hint only. Android's public priority API neither writes an ATT
     * characteristic nor completes a request. Wait for a live message competing with
     * initial history and a free raw slot. Never issue another hint on the same client.
     */
    private void maybeBoostReplay() {
        GattOwner exact = owner;
        if (exact == null || exact.replayBoostAttempted || exact.closing || closed
                || pendingGatt != null || !readyForGattOperation(exact.ownerToken)
                || ancsSession == null || ancsSession.ownerId != exact.ownerToken.ownerId
                || !ancsSession.routeEpoch.equals(exact.ownerToken.epoch)
                || !ancs.liveRequestDuringReplay(ancsSession)
                || !ProcessGattRegistrationGateV2.owns(exact)) return;
        exact.replayBoostAttempted = true;
        exact.replayBoostReset = () -> finishReplayBoost(exact);
        // Independent absolute cap. History arriving continuously cannot renew this lease.
        if (!main.postDelayed(exact.replayBoostReset, 6_000L)) {
            exact.replayBoostReset = null;
            return;
        }
        if (!replayPriority(exact, BluetoothGatt.CONNECTION_PRIORITY_HIGH)) {
            main.removeCallbacks(exact.replayBoostReset);
            exact.replayBoostReset = null;
        }
    }

    private void finishReplayBoost(GattOwner exact) {
        if (exact == null || exact.replayBoostReset == null) return;
        main.removeCallbacks(exact.replayBoostReset);
        exact.replayBoostReset = null;
        if (exact == owner && exact.connected && exact.gatt != null
                && ProcessGattRegistrationGateV2.owns(exact)) {
            replayPriority(exact, BluetoothGatt.CONNECTION_PRIORITY_BALANCED);
        }
    }

    private boolean replayPriority(GattOwner exact, int priority) {
        boolean queued;
        try {
            queued = exact.gatt.requestConnectionPriority(priority);
        } catch (RuntimeException unavailable) {
            queued = false;
        }
        reportPlatformDiagnostic(exact.ownerToken, "ancs_replay_priority high="
                + (priority == BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                + ", queued=" + queued + ", interval_confirmed=false");
        return queued;
    }

    private void armReplayQuiet(long generation) {
        cancelReplayQuiet();
        replayQuietGeneration = generation;
        AncsSessionTokenV2 session = ancsSession;
        replayQuietTimer = () -> {
            if (session != ancsSession || replayQuietGeneration != generation) return;
            finishReplayBoost(owner);
            replayQuietTimer = null;
            if (ancsSession != null) {
                applyAncsEffects(ancs.replayQuiet(ancsSession, generation));
            }
        };
        main.postDelayed(replayQuietTimer, AncsConsumerCoreV2.REPLAY_QUIET_MS);
    }

    private void cancelReplayQuiet() {
        if (replayQuietTimer != null) main.removeCallbacks(replayQuietTimer);
        replayQuietTimer = null;
        replayQuietGeneration = 0L;
    }

    private void poisonCurrentAncsOwner(String reason) {
        resetCurrentOwner("terminal ANCS stream: " + reason);
    }

    private void resetCurrentOwner(String reason) {
        AndroidCentralRoute.State current = state;
        if (current == null || owner == null) return;
        apply(AndroidCentralRoute.linkLost(current, owner.ownerToken, reason));
    }

    private BluetoothGattCharacteristic characteristic(UUID serviceUuid,
                                                        UUID characteristicUuid) {
        if (owner == null || owner.gatt == null) return null;
        BluetoothGattService service = IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE.equals(serviceUuid)
                ? HelperServiceInventory.uniqueHelper(owner.gatt) : owner.gatt.getService(serviceUuid);
        return service == null ? null : service.getCharacteristic(characteristicUuid);
    }

    private IphoneGattInventoryV2 inventory(BluetoothGatt gatt, BluetoothGattService helper) {
        BluetoothGattCharacteristic proof = helper == null ? null
                : helper.getCharacteristic(IphoneBleProtocolV2.PEER_PROOF_CHARACTERISTIC);
        BluetoothGattCharacteristic telemetry = helper == null ? null
                : helper.getCharacteristic(IphoneBleProtocolV2.TELEMETRY_CHARACTERISTIC);
        BluetoothGattCharacteristic routeControl = helper == null ? null
                : helper.getCharacteristic(IphoneBleProtocolV2.CONTROL_CHARACTERISTIC);
        BluetoothGattService ancsService = gatt.getService(AncsProtocol.SERVICE);
        BluetoothGattCharacteristic notificationSource = ancsService == null ? null
                : ancsService.getCharacteristic(AncsProtocol.NOTIFICATION_SOURCE);
        BluetoothGattCharacteristic controlPoint = ancsService == null ? null
                : ancsService.getCharacteristic(AncsProtocol.CONTROL_POINT);
        BluetoothGattCharacteristic dataSource = ancsService == null ? null
                : ancsService.getCharacteristic(AncsProtocol.DATA_SOURCE);
        BluetoothGattService generic = gatt.getService(GENERIC_ATTRIBUTE_SERVICE);
        BluetoothGattCharacteristic serviceChanged = generic == null ? null
                : generic.getCharacteristic(SERVICE_CHANGED);
        return new IphoneGattInventoryV2(
                helper != null,
                proof != null && readable(proof),
                telemetry != null && notifiable(telemetry),
                routeControl != null && writable(routeControl),
                routeControl != null && indicatable(routeControl),
                ancsService != null,
                notificationSource != null && notifiable(notificationSource),
                controlPoint != null && writable(controlPoint),
                dataSource != null && notifiable(dataSource),
                serviceChanged != null && indicatable(serviceChanged));
    }

    private IphoneBlePeerProof decodePeerProof(BluetoothGatt callbackGatt, byte[] value) {
        IphoneBleControlProtocolV2.Frame frame = IphoneBleControlProtocolV2.decode(value);
        if (frame == null || frame.type != IphoneBleControlProtocolV2.Type.PEER_PROOF
                || frame.mode != IphoneBleMode.ANDROID_CENTRAL || owner == null
                || owner.gatt != callbackGatt || !owner.connected
                || !ProcessGattRegistrationGateV2.owns(owner)
                || owner.device.getBondState() != BluetoothDevice.BOND_BONDED) {
            return null;
        }
        UUID installation = IphoneBleControlProtocolV2.installationUuid(frame);
        if (installation == null) return null;
        if (state != null
                && state.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) {
            if (routineStage != RoutineStage.PROVEN || enrollmentRecord == null
                    || startRequest == null
                    || selectedSystemBondMatchCount(
                    startRequest.selectedSystemBondAddress) != 1
                    || !samePublicAddress(owner.device.getAddress(),
                    enrollmentRecord.leIdentityAddress)
                    || !installation.equals(enrollmentRecord.helperInstallationId)) {
                return null;
            }
        }
        SelectedBondIdentityResolverV2.Decision attribution = bondAttribution.complete(
                owner.bondAttribution, installation.toString(),
                selectedSystemBondMatchCount(
                        owner.bondAttribution.selectedSystemBondAddress),
                1 /* exact connected callbackGatt plus the sole process-wide GATT lease */,
                true /* successful read of the Helper's encryption-required H attribute */);
        if (!attribution.proven) {
            reportError(IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED,
                    "selected-bond attribution failed: " + attribution.detail, false);
            return null;
        }
        return new IphoneBlePeerProof(IphoneBleProtocolV2.VERSION,
                IphoneBleMode.ANDROID_CENTRAL,
                BlePeerRole.IPHONE_HELPER_PERIPHERAL, attribution.helperInstallationId,
                frame.telemetrySupported(), frame.ancsSupported(), true);
    }

    private EnrollmentRecords readEnrollmentRecords(
            String selectedClassicAddress, String helperInstallationId) {
        try {
            String androidInstallationId = preferences.phoneBleV2AndroidInstallationId();
            boolean hasPending = preferences.hasPhoneBleV2PendingEnrollmentRecord();
            boolean hasActive = preferences.hasPhoneBleV2EnrollmentRecord();
            String pendingValue = hasPending ? preferences.phoneBleV2PendingEnrollmentRecord() : "";
            String activeValue = hasActive ? preferences.phoneBleV2EnrollmentRecord() : "";
            if (hasPending != preferences.hasPhoneBleV2PendingEnrollmentRecord()
                    || hasActive != preferences.hasPhoneBleV2EnrollmentRecord()) {
                return new EnrollmentRecords(null, null, EnrolledHelperRecovery.UNAVAILABLE);
            }
            String issue = EnrolledHelperRecovery.readIssue(hasPending, pendingValue, hasActive, activeValue);
            if (!issue.isEmpty()) return new EnrollmentRecords(null, null, issue);
            IphoneLeEnrollmentRecordV2 pending = IphoneLeEnrollmentRecordV2.parse(pendingValue);
            IphoneLeEnrollmentRecordV2 active = IphoneLeEnrollmentRecordV2.parse(activeValue);
            if (pending != null && !recordMatchesEnrollmentContext(pending, selectedClassicAddress,
                    helperInstallationId, androidInstallationId)) {
                return new EnrollmentRecords(null, null, EnrolledHelperRecovery.CONTEXT);
            }
            if (!recordMatchesEnrollmentContext(active, selectedClassicAddress,
                    helperInstallationId, androidInstallationId)) active = null;
            return new EnrollmentRecords(pending, active, pending == null && active == null
                    ? EnrolledHelperRecovery.CONTEXT : "");
        } catch (RuntimeException failure) {
            return new EnrollmentRecords(null, null, EnrolledHelperRecovery.UNAVAILABLE);
        }
    }

    private void installEnrollmentRecords(EnrollmentRecords records) {
        pendingEnrollmentRecord = records.pending;
        activeEnrollmentRecord = records.active;
        enrollmentRecord = records.pending != null ? records.pending : records.active;
        enrollmentRecordPending = enrollmentRecord != null
                && enrollmentRecord == records.pending;
        clearStalePendingAfterActiveProof = false;
    }

    private static boolean recordMatchesEnrollmentContext(
            IphoneLeEnrollmentRecordV2 record, String selectedClassicAddress,
            String helperInstallationId, String androidInstallationId) {
        if (record == null || selectedClassicAddress == null || androidInstallationId == null
                || !record.selectedClassicAddress.equalsIgnoreCase(
                selectedClassicAddress.trim())) return false;
        try {
            if (!record.androidInstallationId.equals(
                    UUID.fromString(androidInstallationId.trim()))) return false;
            if (helperInstallationId == null || helperInstallationId.trim().isEmpty()) {
                return true;
            }
            return record.helperInstallationId.equals(
                    UUID.fromString(helperInstallationId.trim()));
        } catch (RuntimeException invalid) {
            return false;
        }
    }

    private void failEnrolledRoute(BleRouteToken token,
                                   IphoneTransportErrorV2.Kind kind, String detail) {
        reportError(kind, detail, false);
        AndroidCentralRoute.State current = state;
        if (current != null) {
            apply(AndroidCentralRoute.enrolledLeUnavailable(current, token, detail));
        }
    }

    private void resetRoutineAuthState() {
        resetRoutineConnectionState();
        enrollmentRecord = null;
        pendingEnrollmentRecord = null;
        activeEnrollmentRecord = null;
        enrollmentRecordPending = false;
        clearStalePendingAfterActiveProof = false;
    }

    /** A GATT retry ends the handshake, not the validated enrollment snapshot for this epoch. */
    private void resetRoutineConnectionState() {
        pendingMtuDiscoveryToken = null;
        routineMtuReady = false;
        resetRoutineExchange();
    }

    private void resetRoutineExchange() {
        if (routineSession != null) routineSession.destroy();
        routineCharacteristic = null;
        routineSession = null;
        routineHello = null;
        routineConfirm = null;
        routineRouteToken = null;
        routineStage = RoutineStage.NONE;
        clearStalePendingAfterActiveProof = false;
        // An interrupted proof must not change which durable record is tried first.
        enrollmentRecord = pendingEnrollmentRecord != null ? pendingEnrollmentRecord : activeEnrollmentRecord;
        enrollmentRecordPending = pendingEnrollmentRecord != null;
    }

    private static boolean samePublicAddress(String left, String right) {
        return left != null && right != null && left.equalsIgnoreCase(right);
    }

    private void maybeCompleteTeardown() {
        traceLifecycle("teardown_check", "");
        boolean ownsDrain = ProcessGattRegistrationGateV2.ownsDrainReservation(
                processGateDrainWaiter);
        if (processGateDrainRetained) return;
        if (scanRunning || owner != null || state == null) {
            if (ownsDrain) {
                ProcessGattRegistrationGateV2.releaseDrainReservation(
                        processGateDrainWaiter);
            }
            return;
        }
        if (!ownsDrain) {
            ProcessGattRegistrationGateV2.whenFreeForDrain(processGateDrainWaiter,
                    () -> dispatchMain(this::maybeCompleteTeardown));
            return;
        }
        if (radioOffTerminalEpoch != null && state.phase == AndroidCentralRoute.Phase.WAIT_RADIO) {
            BleRouteEpoch exact = radioOffTerminalEpoch;
            radioOffTerminalEpoch = null;
            if (listener != null) listener.onLocalTerminal(mode(), exact);
            retainOrReleaseProcessDrain();
            return;
        }
        if (deferredStopTerminalEpoch != null) {
            BleRouteEpoch exact = deferredStopTerminalEpoch;
            deferredStopTerminalEpoch = null;
            if (listener != null) listener.onLocalTerminal(mode(), exact);
            retainOrReleaseProcessDrain();
            return;
        }
        if (state.expected == null) {
            ProcessGattRegistrationGateV2.releaseDrainReservation(processGateDrainWaiter);
            return;
        }
        if (state.phase == AndroidCentralRoute.Phase.RETRY_DRAINING) {
            ProcessGattRegistrationGateV2.releaseDrainReservation(processGateDrainWaiter);
            apply(AndroidCentralRoute.attemptTeardownComplete(state, state.expected));
        } else if (state.phase == AndroidCentralRoute.Phase.STOPPING) {
            apply(AndroidCentralRoute.localTeardownComplete(state, state.expected));
            retainOrReleaseProcessDrain();
        } else {
            ProcessGattRegistrationGateV2.releaseDrainReservation(processGateDrainWaiter);
        }
    }

    /** Keep zero-owner proof across the coordinator callback until this source slot is disposed. */
    private void retainOrReleaseProcessDrain() {
        if (closed) {
            ProcessGattRegistrationGateV2.releaseDrainReservation(processGateDrainWaiter);
        } else {
            processGateDrainRetained = true;
        }
    }

    private void cancelAllTimers() {
        cancelHelperIdentityCommit();
        if (owner != null && owner.waitingForProcessGate
                && !ProcessGattRegistrationGateV2.owns(owner)) {
            cancelWaitingGattOwner(owner);
        }
        for (Runnable timer : routeTimers.values()) main.removeCallbacks(timer);
        routeTimers.clear();
        for (Runnable timer : requestTimers.values()) main.removeCallbacks(timer);
        requestTimers.clear();
        clearDeferredAncsRequest(null);
        for (Runnable timer : controlRetryTimers.values()) main.removeCallbacks(timer);
        controlRetryTimers.clear();
        cancelReplayQuiet();
        cancelTelemetryRefresh();
        cancelStandardBatteryOperationWatchdog();
        resetRoutineAuthState();
    }

    private boolean readyForGattOperation(BleRouteToken token) {
        return !ingressFrozen && owns(token) && owner.gatt != null && owner.connected;
    }

    private boolean owns(BleRouteToken token) {
        return token != null && owner != null && owner.ownerToken.sameOwner(token)
                && currentEpoch(token);
    }

    private boolean currentEpoch(BleRouteToken token) {
        return token != null && token.mode == mode() && state != null
                && state.epoch.equals(token.epoch);
    }

    private boolean ownsSwitchSource(Owner source) {
        if (source != null && source.equals(restorationOwner)) return true;
        return source != null && state != null
                && source.role() == Role.HELPER_PERIPHERAL_ANDROID_CENTRAL
                && state.epoch.processNonce == source.processNonce()
                && state.epoch.sequence.equals(source.generation().asBigInteger());
    }

    private boolean radioEnabled() {
        return adapter != null && adapter.isEnabled();
    }

    /** Exact count is evidence: zero and non-unique selected bond records both fail closed. */
    private static final class SelectedBondFacade {
        final BluetoothDevice device;
        final int matches;

        SelectedBondFacade(BluetoothDevice device, int matches) {
            this.device = device;
            this.matches = matches;
        }
    }

    private SelectedBondFacade selectedSystemBondFacade(String selectedAddress) {
        if (adapter == null || selectedAddress == null) return new SelectedBondFacade(null, 0);
        try {
            java.util.Set<BluetoothDevice> bonded = adapter.getBondedDevices();
            if (bonded == null) return new SelectedBondFacade(null, 0);
            int matches = 0;
            BluetoothDevice selected = null;
            for (BluetoothDevice device : bonded) {
                if (device != null && device.getBondState() == BluetoothDevice.BOND_BONDED
                        && samePublicAddress(device.getAddress(), selectedAddress)) {
                    matches++;
                    if (selected == null) selected = device;
                }
            }
            return new SelectedBondFacade(selected, matches);
        } catch (RuntimeException unavailable) {
            return new SelectedBondFacade(null, 0);
        }
    }

    private int selectedSystemBondMatchCount(String selectedAddress) {
        return selectedSystemBondFacade(selectedAddress).matches;
    }

    private IphoneTransportStatusV2 publishedStatus;

    private void publishStatus() {
        if (listener != null && state != null) {
            publishedStatus = toStatus(state);
            listener.onStatus(publishedStatus);
        }
    }

    private IphoneTransportStatusV2 toStatus(AndroidCentralRoute.State route) {
        return new IphoneTransportStatusV2(mode(), route.epoch, lifecycle(route.phase),
                route.selectedSystemBondAddress, route.helperInstallationId,
                route.detail, route.consecutiveFailures, recoveryState(route.phase),
                route.retiringAfter133, route.helperServiceMissing(), route.helperMissingAfterRetry());
    }

    private static IphoneTransportRecoveryStateV2 recoveryState(
            AndroidCentralRoute.Phase phase) {
        switch (phase) {
            case WAIT_RADIO:
                return IphoneTransportRecoveryStateV2.NO_OWNER;
            case WAIT_ANCS:
                return IphoneTransportRecoveryStateV2.WAIT_SERVICE_CHANGED;
            case WAIT_ANCS_RETRY:
                return IphoneTransportRecoveryStateV2.PROGRESSING;
            case WAIT_AUTHORIZATION:
                return IphoneTransportRecoveryStateV2.WAIT_AUTHORIZATION;
            case READY:
                return IphoneTransportRecoveryStateV2.READY;
            case NEEDS_FRESH_LINK:
            case STOPPED:
            case FAILED:
                return IphoneTransportRecoveryStateV2.OWNER_DOWN;
            default:
                return IphoneTransportRecoveryStateV2.PROGRESSING;
        }
    }

    private static IphoneTransportLifecycle lifecycle(AndroidCentralRoute.Phase phase) {
        switch (phase) {
            case WAIT_RADIO: return IphoneTransportLifecycle.WAIT_RADIO;
            case STARTUP_QUIET:
            case WAIT_ENROLLED_PRESENCE:
            case SCANNING: return IphoneTransportLifecycle.STARTING;
            case CONNECTING:
            case WAIT_REASSERT:
            case WAIT_LATE_133:
            case WAIT_SYSTEM_CONNECTION: return IphoneTransportLifecycle.CONNECTING;
            case DISCOVERING:
            case WAIT_HELPER_REDISCOVERY:
            case SUBSCRIBING_SERVICE_CHANGED:
            case WAIT_SERVICE_CHANGED_RETRY:
            case VERIFYING_PEER:
            case WAIT_ANCS: return IphoneTransportLifecycle.AUTHENTICATING;
            case NEEDS_FRESH_LINK: return IphoneTransportLifecycle.FAILED;
            case WAIT_AUTHORIZATION: return IphoneTransportLifecycle.AUTHENTICATING;
            case SUBSCRIBING_ROUTE_CONTROL: return IphoneTransportLifecycle.SUBSCRIBING;
            case SUBSCRIBING_TELEMETRY: return IphoneTransportLifecycle.SUBSCRIBING;
            case SUBSCRIBING_NOTIFICATION_SOURCE:
            case WAIT_ANCS_RETRY:
            case SUBSCRIBING_DATA_SOURCE: return IphoneTransportLifecycle.SUBSCRIBING;
            case WAIT_HELPER_PUBLICATION: return IphoneTransportLifecycle.WAIT_HELPER_PUBLICATION;
            case NOTIFICATIONS_ONLY: return IphoneTransportLifecycle.NOTIFICATIONS_ONLY;
            case READY: return IphoneTransportLifecycle.READY;
            case RETRY_DRAINING:
            case RETRY_WAIT: return IphoneTransportLifecycle.RETRY_WAIT;
            case STOPPING: return IphoneTransportLifecycle.STOPPING;
            case STOPPED: return IphoneTransportLifecycle.STOPPED;
            case FAILED: return IphoneTransportLifecycle.FAILED;
            default: throw new AssertionError(phase);
        }
    }

    private void reportError(IphoneTransportErrorV2.Kind kind, String detail,
                             boolean retryable) {
        diagnosticDecision("route_error", kind.name(), callbackDiagnostics.snapshot());
        if (listener == null || state == null) return;
        listener.onError(new IphoneTransportErrorV2(
                mode(), state.epoch, kind, detail, retryable));
    }

    /** Passive snapshot only: no Binder calls, retries, gate acquisition or peer content. */
    private void traceLifecycle(String event, String detail) {
        try {
            if (!dezz.status.widget.diagnostics.DiagnosticJournal.isEnabled()) return;
            GattOwner exact=owner;
            PendingGattOperation pending=pendingGatt;
            AndroidCentralRoute.State current=state;
            long now=SystemClock.elapsedRealtime();
            dezz.status.widget.diagnostics.DiagnosticJournal.infoAsync("ancs-lifecycle",
                    "event="+event+", epoch="+(current==null?"none":current.epoch)
                    +", phase="+(current==null?"none":current.phase)
                    +", expected="+(current==null?"none":current.expected)
                    +", owner="+(exact==null?0:exact.ownerToken.ownerId)
                    +", registered="+(exact!=null&&exact.registrationProven)
                    +", connected="+(exact!=null&&exact.connected)
                    +", closing="+(exact!=null&&exact.closing)
                    +", waiting_gate="+(exact!=null&&exact.waitingForProcessGate)
                    +", quarantined="+(exact!=null&&exact.quarantinedBeforeRegistration)
                    +", disconnect_wait_ms="+(exact==null||exact.disconnectRequestedAtMillis==0?-1:
                    Math.max(0,now-exact.disconnectRequestedAtMillis))
                    +", pending="+(pending==null?"none":pending.type)
                    +", pending_age_ms="+(pending==null?-1:Math.max(0,now-pending.startedElapsedMs))
                    +", scan="+scanRunning+", frozen="+ingressFrozen
                    +", drain_retained="+processGateDrainRetained
                    +", deferred_stop="+(deferredStopTerminalEpoch!=null)
                    +", "+connectionRecoverySnapshot(now)+", "+routeTiming.snapshot(now)+", "+detail);
        } catch (Throwable ignored) {
            diagnosticSinkFailures.incrementAndGet();
        }
    }

    private void reportPlatformDiagnostic(BleRouteToken token, String detail) {
        try {
            if (listener == null || state == null || !currentEpoch(token)) return;
            String bounded = detail == null ? "" : detail.trim();
            if (bounded.length() > PLATFORM_DIAGNOSTIC_LIMIT) {
                int omitted = bounded.length() - PLATFORM_DIAGNOSTIC_LIMIT;
                bounded = bounded.substring(0, PLATFORM_DIAGNOSTIC_LIMIT)
                        + "; truncated_chars=" + omitted;
            }
            listener.onPlatformDiagnostic(mode(), state.epoch, bounded);
        } catch (Throwable ignored) {
            diagnosticSinkFailures.incrementAndGet();
        }
    }

    private void reportAncsRequestDiagnostic(AncsRequestDiagnosticsV2.Stage stage, String detail) {
        GattOwner exact = owner;
        if (exact == null) return;
        PendingGattOperation pending = pendingGatt;
        try {
            reportPlatformDiagnostic(exact.ownerToken, detail
                    + ", att_pending=" + (pending == null ? "none" : pending.type)
                    + ", c5_queued=" + carRemoteWrites.size()
                    + (stage == AncsRequestDiagnosticsV2.Stage.DEFERRED
                        ? ", ancs_control_deferred reason=" + (pending == null
                            ? "android_gatt_busy" : "att_slot_" + pending.type) : ""));
        } catch (Throwable failure) {
            diagnosticSinkFailures.incrementAndGet();
            throw failure;
        }
    }

    private void traceAncsRequest(AncsRequestDiagnosticsV2.Stage stage,
                                  AncsRequestTokenV2 request, int value) {
        try {
            ancsRequestTrace.record(stage, request, value, ancs.diagnosticSnapshot(),
                    SystemClock.elapsedRealtime());
        } catch (Throwable ignored) {
            diagnosticSinkFailures.incrementAndGet();
        }
    }

    /** New observations fail open: diagnostic failures cannot alter transport control flow. */
    private void appendDiagnostic(String component, String detail) {
        try {
            PhoneConnectionJournal.append(component, detail
                    + ", diagnostic_sink_failures=" + diagnosticSinkFailures.get());
        } catch (RuntimeException ignored) {
            diagnosticSinkFailures.incrementAndGet();
        }
    }

    private void diagnosticDecision(String event, String reason, String detail) {
        try {
            long suppressed = diagnosticRate.acquire(event + ":" + reason,
                    SystemClock.elapsedRealtime(), 5_000L);
            if (suppressed < 0L) return;
            AndroidCentralRoute.State current = state;
            GattOwner exact = owner;
            appendDiagnostic("ancs-decision", "event=" + event + ", reason=" + reason
                    + ", callback_id=" + diagnosticCallbackId + ", epoch=" + (current == null ? "none" : current.epoch)
                    + ", phase=" + (current == null ? "none" : current.phase)
                    + ", expected=" + (current == null ? "none" : current.expected)
                    + ", owner=" + (exact == null ? 0L : exact.ownerToken.ownerId)
                    + ", frozen=" + ingressFrozen + ", closed=" + closed
                    + ", suppressed=" + suppressed + ", evicted_suppressed="
                    + diagnosticRate.evictedSuppressed() + ", " + detail);
        } catch (RuntimeException ignored) {
            diagnosticSinkFailures.incrementAndGet();
        }
    }

    private void rememberCallbackOwner(GattOwner exact) {
        try {
            if (exact.gatt == null) return;
            exact.diagnosticClockOffset = System.currentTimeMillis() - SystemClock.elapsedRealtime();
            while (callbackOwners.size() >= 8) callbackOwners.removeFirst();
            callbackOwners.addLast(new CallbackOwnerRecord(exact.gatt, exact.ownerToken));
        } catch (RuntimeException ignored) {
            diagnosticSinkFailures.incrementAndGet();
        }
    }

    private BleRouteToken callbackOwner(BluetoothGatt gatt) {
        for (CallbackOwnerRecord record : callbackOwners) {
            if (gatt != null && record.wrapper.get() == gatt) return record.token;
        }
        return null;
    }

    private static String diagnosticObject(Object object) {
        return object == null ? "none" : Integer.toHexString(System.identityHashCode(object));
    }

    private void dispatchCallback(AncsCallbackDiagnosticsV2.Event event, BluetoothGatt gatt,
                                  Object attribute, int status, int length, int argument,
                                  long receivedAt, Runnable body) {
        final PendingGattOperation descriptorAtReceipt =
                event == AncsCallbackDiagnosticsV2.Event.DESCRIPTOR && status != 0 ? pendingGatt : null;
        AncsCallbackDiagnosticsV2.Ticket observed = null;
        long recording = -1L, wall = 0L;
        try {
            if (status != 0 && (event == AncsCallbackDiagnosticsV2.Event.CONNECTION
                    || event == AncsCallbackDiagnosticsV2.Event.DESCRIPTOR)) {
                recording = DiagnosticJournal.recordingGeneration();
                wall = System.currentTimeMillis() - (SystemClock.elapsedRealtime() - receivedAt);
            }
            observed = callbackDiagnostics.received(event, receivedAt, status, length);
            if (observed.logReceipt) appendDiagnostic("ancs-callback-in", observed.receipt()
                    + ", wrapper=" + diagnosticObject(gatt)
                    + ", attribute=" + diagnosticObject(attribute) + ", argument=" + argument);
        } catch (RuntimeException ignored) {
            diagnosticSinkFailures.incrementAndGet();
        }
        final AncsCallbackDiagnosticsV2.Ticket ticket = observed;
        final long generation = recording, wallAtReceipt = wall;
        // Preserve the original conditional dispatch and exact FIFO/inline behavior.
        dispatchMain(() -> {
            long handledAt = SystemClock.elapsedRealtime();
            recordCallbackHandling(ticket, gatt, attribute, handledAt, argument, generation, wallAtReceipt,
                    descriptorAtReceipt);
            long previousCallbackId = diagnosticCallbackId;
            diagnosticCallbackId = ticket == null ? 0L : ticket.id;
            try {
                body.run();
            } finally {
                long duration = Math.max(0L, SystemClock.elapsedRealtime() - handledAt);
                if (duration >= AncsCallbackDiagnosticsV2.SLOW_QUEUE_MS) {
                    diagnosticDecision("callback_work_slow", event.name(),
                            "callback_id=" + (ticket == null ? 0L : ticket.id)
                                    + ", work_ms=" + duration);
                }
                diagnosticCallbackId = previousCallbackId;
            }
        });
    }

    private void recordCallbackHandling(AncsCallbackDiagnosticsV2.Ticket ticket,
                                        BluetoothGatt gatt, Object attribute, long handledAt,
                                        int argument, long generation, long wallAtReceipt,
                                        PendingGattOperation descriptorAtReceipt) {
        if (ticket == null) return;
        try {
            GattOwner exact = owner;
            boolean exactWrapper = exact != null && exact.gatt == gatt;
            AncsCallbackDiagnosticsV2.Handled timing =
                    callbackDiagnostics.handled(ticket, handledAt, exactWrapper);
            if (!timing.log) return;
            BleRouteToken original = callbackOwner(gatt);
            AndroidCentralRoute.State current = state;
            PendingGattOperation pending = pendingGatt;
            String disposition = !exactWrapper ? "stale_wrapper"
                    : ingressFrozen ? "frozen_check_required" : "handler_check_required";
            appendDiagnostic("ancs-callback-run", timing.detail
                    + ", wrapper=" + diagnosticObject(gatt)
                    + ", callback_owner=" + (original == null ? "unknown" : original)
                    + ", current_epoch=" + (current == null ? "none" : current.epoch)
                    + ", current_owner=" + (exact == null ? 0L : exact.ownerToken.ownerId)
                    + ", phase=" + (current == null ? "none" : current.phase)
                    + ", pending=" + (pending == null ? "none" : pending.type)
                    + ", operation=" + (pending == null ? "none" : pending.routeToken)
                    + ", pending_age_ms=" + (pending == null ? -1L
                            : Math.max(0L, handledAt - pending.startedElapsedMs))
                    + ", exact_attribute=" + (pending != null && attribute != null
                            && (pending.characteristic == attribute || pending.descriptor == attribute))
                    + ", disposition=" + disposition);
            if (timing.queueDelay >= 2_000L) {
                PhoneConnectionJournal.captureIncident("ancs_callback_queue_" + ticket.event
                        + " callback_id=" + ticket.id + " delay_ms=" + timing.queueDelay);
            }
            if (ticket.status != 0) {
                recordBluetoothError(ticket, argument, generation, wallAtReceipt, timing.queueDelay,
                        original, exactWrapper && gatt != null ? exact : null, current, pending,
                        pending != null && pending.type == RawOperation.WRITE_CONTROL_POINT
                                && attribute != null && pending.characteristic == attribute,
                        pending != null && pending == descriptorAtReceipt && attribute != null
                                && pending.descriptor == attribute && ticket.receivedAt >= pending.startedElapsedMs
                                && (pending.routeToken == null || pending.routeToken.sameOwner(original)));
            }
        } catch (RuntimeException ignored) {
            diagnosticSinkFailures.incrementAndGet();
        }
    }

    private String silentEvidence(AndroidCentralRoute.State current, GattOwner exact) {
        try {
            if (closed || ingressFrozen || exact.closing || exact.callbackObserved || exact.connected
                    || current.phase != AndroidCentralRoute.Phase.CONNECTING || current.connectionError133
                    || exact.connectionAttempt.firstResponseQueued()) return ", stack=ineligible";
            long generation = DiagnosticJournal.recordingGeneration();
            long now = SystemClock.elapsedRealtime();
            String id = "probe_ms=" + now + ", callback_owner=" + exact.ownerToken;
            return ", probe_ms=" + now + ", stack=" + requestEvidence(current, exact,
                    AncsBluetoothCaptureV2.Trigger.SILENT, id, generation, -1, now, System.currentTimeMillis());
        } catch (RuntimeException ignored) {
            diagnosticSinkFailures.incrementAndGet();
            return ", stack=observer_failed";
        }
    }

    private String requestEvidence(AndroidCentralRoute.State current, GattOwner exact,
                                   AncsBluetoothCaptureV2.Trigger trigger, String id, long generation,
                                   int status, long observed, long wall) {
        try {
            // Use the existing locator in RAM only. Never query the controller or enumerate peers.
            String peer = exact.bondAttribution != null ? exact.bondAttribution.observedAddress
                    : current.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY
                            && enrollmentRecord != null ? enrollmentRecord.leIdentityAddress : null;
            return AncsBluetoothCaptureV2.request(context, trigger, exact.evidenceSamples, id, generation,
                    peer, status, exact.connectGattStartedAtMillis, observed, wall, exact.diagnosticClockOffset);
        } catch (RuntimeException ignored) {
            diagnosticSinkFailures.incrementAndGet();
            return "observer_failed";
        }
    }

    // Take only the pre-reducer snapshot. The observer never owns or retains a Bluetooth object.
    private void recordBluetoothError(AncsCallbackDiagnosticsV2.Ticket ticket, int argument,
                                      long generation, long wallAtReceipt, long queueMs,
                                      BleRouteToken original, GattOwner exact,
                                      AndroidCentralRoute.State current, PendingGattOperation pending,
                                      boolean controlPoint, boolean exactDescriptor) {
        boolean same = exact != null && original != null && exact.ownerToken.sameOwner(original);
        boolean live = same && current != null && original.epoch.equals(current.epoch);
        String scope = AncsBluetoothErrorV2.scope(same, live, live && exact.closing,
                closed || ingressFrozen, live && exact.connectionAttempt.callbackPredatesAttempt(ticket.receivedAt));
        String id = "callback_id=" + ticket.id + ", received_ms=" + ticket.receivedAt
                + ", callback_owner=" + (original == null ? "unknown" : original);
        String capture = "not_connection";
        boolean descriptor = ticket.event == AncsCallbackDiagnosticsV2.Event.DESCRIPTOR;
        if (ticket.event == AncsCallbackDiagnosticsV2.Event.CONNECTION || descriptor) {
            if (!"current_wrapper".equals(scope)) capture = "ineligible";
            else if (descriptor && (!exactDescriptor || !exact.connected)) capture = "stale_operation";
            else {
                AncsBluetoothCaptureV2.Trigger trigger = descriptor
                        ? AncsBluetoothCaptureV2.Trigger.DESCRIPTOR : AncsBluetoothCaptureV2.Trigger.CONNECTION;
                capture = requestEvidence(current, exact, trigger, id + ", status=" + ticket.status
                        + (descriptor ? ", operation=" + pending.type : ""), generation,
                        ticket.status, ticket.receivedAt, wallAtReceipt);
            }
        }
        appendDiagnostic("ancs-bt-error", id + ", "
                + AncsBluetoothErrorV2.describe(ticket.event, ticket.status, argument,
                        controlPoint && "current_wrapper".equals(scope))
                + ", queue_delay_ms=" + queueMs + ", scope=" + scope + ", stack=" + capture
                + (live ? ", phase_before=" + current.phase + ", pending_before="
                        + (pending == null ? "none" : pending.type) + ", connected_before=" + exact.connected
                        + ", registration_proven_before=" + exact.registrationProven
                        + ", " + exact.connectionAttempt.failureTiming(ticket.receivedAt) : ""));
    }

    private void assertMain() {
        if (Looper.myLooper() != main.getLooper()) {
            throw new IllegalStateException("Route-A adapter must run on its worker FIFO");
        }
    }

    /** Avoids placing callback body behind a deadline already queued on the main looper. */
    private void dispatchMain(Runnable callbackBody) {
        if (Looper.myLooper() == main.getLooper()) {
            callbackBody.run();
        } else {
            main.post(callbackBody);
        }
    }

    private boolean isCurrentScanAttempt(ScanAttempt attempt) {
        return attempt != null && !attempt.retired && scanAttempt == attempt
                && scanAttemptFence.owns(attempt)
                && scanner == attempt.exactScanner && scanRunning
                && scanToken != null && scanToken.equals(attempt.token)
                && currentEpoch(attempt.token);
    }

    private void retireScanAttempt(ScanAttempt attempt) {
        boolean report = attempt != null && !attempt.retired && attempt.stats.enrolled;
        if (attempt != null) attempt.retired = true;
        scanAttemptFence.retire(attempt);
        if (scanAttempt == attempt) scanAttempt = null;
        scanRunning = false;
        scanToken = null;
        scanner = null;
        if (report) reportPlatformDiagnostic(attempt.token, attempt.stats.summary(
                SystemClock.elapsedRealtimeNanos() - attempt.startedNanos));
    }

    private void handleScanFailure(ScanAttempt attempt, int errorCode) {
        if (!isCurrentScanAttempt(attempt)) return;
        BleRouteToken token = attempt.token;
        attempt.stats.failure = errorCode;
        retireScanAttempt(attempt);
        if (retainsEnrolledSystemOwner(token)) {
            long restore = owner.connectionAttempt.scannerFailureDelay(token, SystemClock.elapsedRealtime());
            if (restore >= 0 && !ingressFrozen && !closed && routeTimers.containsKey(token))
                armRouteTimer(token, restore);
            // Presence scanning is optional once the exact registered GATT owner is retained.
            // Android P commonly returns SCAN_FAILED_APPLICATION_REGISTRATION_FAILED while that
            // owner still holds native clientIf; rendering this expected side-channel failure as
            // a red transport error obscures the actual registered-owner recovery state.
            reportPlatformDiagnostic(token,
                    "optional_presence_scan unavailable code=" + errorCode
                            + "; retained GATT recovery continues");
        } else if (optionalEnrolledScan(token)) {
            reportPlatformDiagnostic(token, "enrolled_presence_scan unavailable code=" + errorCode
                    + "; timed fallback remains armed");
        } else {
            reportError(IphoneTransportErrorV2.Kind.GATT,
                    "bootstrap scan failed: " + errorCode, true);
            postRouteDeadline(token);
        }
        maybeCompleteTeardown();
    }

    private void handleScanResult(ScanAttempt attempt, ScanResult result) {
        if (ingressFrozen || !isCurrentScanAttempt(attempt)
                || result == null || state == null) return;
        if (state.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) {
            // Immutable epoch snapshot: scan callbacks must never block the main looper in
            // SecretStore/Android Keystore while the route deadline is armed.
            IphoneLeEnrollmentRecordV2 record = enrollmentRecord;
            BluetoothDevice device = result.getDevice();
            EnrolledScanStatsV2 stats = attempt.stats;
            stats.results++;
            if (record == null || device == null) { stats.missing++; return; }
            if (!samePublicAddress(device.getAddress(), record.leIdentityAddress)) {
                stats.other++;
                return;
            }
            long observed = result.getTimestampNanos();
            long now = SystemClock.elapsedRealtimeNanos();
            long maxAdvertisementAgeNanos = 3_000_000_000L;
            if (observed < attempt.startedNanos || observed > now
                    || now - observed > maxAdvertisementAgeNanos) {
                stats.stale++;
                diagnosticDecision("enrolled_scan_result", "stale_timestamp",
                        "exact_saved_identity=true; waiting for fresh advertisement");
                return;
            }
            if (!result.isConnectable()) {
                stats.nonConnectable++;
                diagnosticDecision("enrolled_scan_result", "non_connectable",
                        "exact_saved_identity=true; waiting for connectable advertisement");
                return;
            }
            IphoneTransportStartRequest request = startRequest;
            if (request == null || device.getBondState() != BluetoothDevice.BOND_BONDED) {
                stats.bondRejected++;
                return;
            }
            SelectedBondFacade selected = selectedSystemBondFacade(request.selectedSystemBondAddress);
            if (selected.matches != 1 || selected.device == null
                    || selected.device.getBondState() != BluetoothDevice.BOND_BONDED) {
                stats.selectionRejected++;
                return;
            }
            stats.qualified++;
            // iOS can omit the Helper UUID from the public scan payload in the background.
            // Connectability qualifies the retry only. GATT still authenticates the peer.
            ScanRecord advertisedRecord = result.getScanRecord();
            List<ParcelUuid> advertisedServices = advertisedRecord == null
                    ? null : advertisedRecord.getServiceUuids();
            boolean helperServiceAdvertised = advertisedServices != null && advertisedServices.contains(
                    new ParcelUuid(IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE));
            diagnosticDecision("enrolled_scan_result", "connectable",
                    "exact_saved_identity=true, bonded=true, unique_selected_classic=true, "
                            + "helper_service_advertised=" + helperServiceAdvertised
                            + ", advertisement_untrusted=true");
            if (state.phase == AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION) {
                if (owner != null && owner.connectionAttempt.waitingForPresence(attempt.token)
                        && (owner.connectionAttempt.probeFailurePending()
                            || owner.connectionAttempt.firstResponseQueued())) {
                    diagnosticDecision("slow_series", "callback_already_received", "");
                    return;
                }
                BleRouteTransition<AndroidCentralRoute.State> wake =
                        AndroidCentralRoute.systemConnectionAdvertisement(state, attempt.token);
                if (wake.accepted && owner != null && !enrollmentRecordPending) {
                    owner.connectionAttempt.presenceWake(attempt.token, wake.state.expected,
                            observed / 1_000_000L);
                }
                apply(wake);
                return;
            }
            matchedBootstrapDevice = device;
            matchedBootstrapAttribution = null;
            BleRouteTransition<AndroidCentralRoute.State> transition =
                    AndroidCentralRoute.enrolledConnectableAdvertisement(state, attempt.token);
            if (!transition.accepted) matchedBootstrapDevice = null;
            else apply(transition);
            return;
        }
        ScanRecord record = result.getScanRecord();
        if (record == null || record.getServiceUuids() == null
                || !record.getServiceUuids().contains(
                        new ParcelUuid(IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE))) {
            return;
        }
        SelectedBondIdentityResolverV2.Candidate attribution = bondAttribution.begin(
                result.getDevice(), state.selectedSystemBondAddress,
                selectedSystemBondMatchCount(state.selectedSystemBondAddress),
                state.helperInstallationId);
        if (!attribution.mayProceedToEncryptedProof()) {
            if (attribution.failure
                    == SelectedBondIdentityResolverV2.Failure
                            .ROTATED_ADDRESS_BOOTSTRAP_UNPROVABLE
                    || attribution.failure
                    == SelectedBondIdentityResolverV2.Failure
                            .ROTATED_ADDRESS_PUBLIC_IDENTITY_UNPROVABLE
                    || attribution.failure
                    == SelectedBondIdentityResolverV2.Failure.SELECTED_BOND_MISSING
                    || attribution.failure
                    == SelectedBondIdentityResolverV2.Failure.SELECTED_BOND_AMBIGUOUS) {
                reportError(IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED,
                        "selected-bond attribution failed: " + attribution.detail, false);
            }
            return;
        }
        IphoneBleAdvertisement advertisement = new IphoneBleAdvertisement(
                IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE,
                IphoneBleProtocolV2.VERSION, BlePeerRole.IPHONE_HELPER_PERIPHERAL,
                true, true);
        matchedBootstrapDevice = result.getDevice();
        matchedBootstrapAttribution = attribution;
        BleRouteTransition<AndroidCentralRoute.State> transition =
                AndroidCentralRoute.advertisement(state, attempt.token, advertisement);
        if (!transition.accepted) {
            matchedBootstrapDevice = null;
            matchedBootstrapAttribution = null;
            return;
        }
        apply(transition);
    }

    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt gatt, int status,
                                                       int newState) {
            long receivedAt = SystemClock.elapsedRealtime();
            // Only signal receipt across threads. All connection decisions stay on the worker.
            GattOwner exact = owner;
            if (exact != null && gatt != null && exact.gatt == gatt) {
                if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                    exact.connectionAttempt.noteConnectedReceipt(receivedAt);
                } else {
                    exact.connectionAttempt.noteConnectionReceipt();
                }
            }
            dispatchCallback(AncsCallbackDiagnosticsV2.Event.CONNECTION, gatt, null,
                    status, -1, newState, receivedAt,
                    () -> handleConnectionState(gatt, status, newState, receivedAt));
        }

        @Override public void onServicesDiscovered(BluetoothGatt gatt, int status) {
            PendingGattOperation slot = pendingGatt;
            long receivedAt = SystemClock.elapsedRealtime();
            dispatchCallback(AncsCallbackDiagnosticsV2.Event.SERVICES, gatt, null,
                    status, -1, 0, receivedAt, () -> handleServicesDiscovered(gatt, status, slot));
        }

        @Override public void onMtuChanged(BluetoothGatt gatt, int mtu, int status) {
            long receivedAt = SystemClock.elapsedRealtime();
            dispatchCallback(AncsCallbackDiagnosticsV2.Event.MTU, gatt, null,
                    status, -1, mtu, receivedAt, () -> handleMtuChanged(gatt, mtu, status));
        }

        @Override public void onCharacteristicRead(BluetoothGatt gatt,
                                                    BluetoothGattCharacteristic characteristic,
                                                    int status) {
            long receivedAt = SystemClock.elapsedRealtime();
            PendingGattOperation slot = pendingGatt;
            byte[] raw = characteristic == null ? null : characteristic.getValue();
            byte[] value = raw == null ? null : raw.clone();
            dispatchCallback(AncsCallbackDiagnosticsV2.Event.READ, gatt, characteristic,
                    status, value == null ? -1 : value.length, 0, receivedAt,
                    () -> handleCharacteristicRead(gatt, characteristic, value, status, slot));
        }

        @Override public void onCharacteristicRead(BluetoothGatt gatt,
                                                    BluetoothGattCharacteristic characteristic,
                                                    byte[] value, int status) {
            long receivedAt = SystemClock.elapsedRealtime();
            PendingGattOperation slot = pendingGatt;
            byte[] exactValue = value == null ? null : value.clone();
            dispatchCallback(AncsCallbackDiagnosticsV2.Event.READ, gatt, characteristic,
                    status, exactValue == null ? -1 : exactValue.length, 0, receivedAt,
                    () -> handleCharacteristicRead(gatt, characteristic, exactValue, status, slot));
        }

        @Override public void onDescriptorWrite(BluetoothGatt gatt,
                                                 BluetoothGattDescriptor descriptor,
                                                 int status) {
            PendingGattOperation slot = pendingGatt;
            long receivedAt = SystemClock.elapsedRealtime();
            dispatchCallback(AncsCallbackDiagnosticsV2.Event.DESCRIPTOR, gatt, descriptor,
                    status, -1, 0, receivedAt, () -> handleDescriptorWrite(gatt, descriptor, status, slot));
        }

        @Override public void onCharacteristicWrite(BluetoothGatt gatt,
                                                     BluetoothGattCharacteristic characteristic,
                                                     int status) {
            PendingGattOperation receivedSlot = pendingGatt;
            long receivedAt = SystemClock.elapsedRealtime();
            dispatchCallback(AncsCallbackDiagnosticsV2.Event.WRITE, gatt, characteristic,
                    status, -1, 0, receivedAt,
                    () -> handleCharacteristicWrite(gatt, characteristic, status, receivedSlot, receivedAt));
        }

        @Override public void onCharacteristicChanged(BluetoothGatt gatt,
                                                       BluetoothGattCharacteristic characteristic) {
            long receivedAt = SystemClock.elapsedRealtime();
            byte[] value = characteristic == null || characteristic.getValue() == null
                    ? null : characteristic.getValue().clone();
            dispatchCallback(AncsCallbackDiagnosticsV2.Event.CHANGED, gatt, characteristic,
                    0, value == null ? -1 : value.length, 0, receivedAt,
                    () -> handleCharacteristicChanged(gatt, characteristic, value));
        }

        @Override public void onCharacteristicChanged(BluetoothGatt gatt,
                                                       BluetoothGattCharacteristic characteristic,
                                                       byte[] value) {
            long receivedAt = SystemClock.elapsedRealtime();
            byte[] exactValue = value == null ? null : value.clone();
            dispatchCallback(AncsCallbackDiagnosticsV2.Event.CHANGED, gatt, characteristic,
                    0, exactValue == null ? -1 : exactValue.length, 0, receivedAt,
                    () -> handleCharacteristicChanged(gatt, characteristic, exactValue));
        }
    };

    private void handleConnectionState(BluetoothGatt callbackGatt, int status, int newState,
                                       long receivedAt) {
        if (owner == null || owner.gatt != callbackGatt) {
            traceLifecycle("connection_callback", "status="+status+", new_state="+newState+", exact_wrapper=false");
            return;
        }
        GattOwner exact = owner;
        boolean registeredBeforeCallback = exact.registrationProven;
        exact.connectionAttempt.callback(status, receivedAt, SystemClock.elapsedRealtime());
        traceLifecycle("connection_callback", "status="+status+", new_state="+newState+", exact_wrapper=true");
        long elapsed = exact.connectGattStartedAtMillis <= 0L ? 0L
                : Math.max(0L, android.os.SystemClock.elapsedRealtime()
                        - exact.connectGattStartedAtMillis);
        reportPlatformDiagnostic(exact.ownerToken,
                "connect_gatt callback elapsedMs=" + elapsed + ", status=" + status
                        + ", newState=" + newState);
        noteCacheSensitiveFailure(exact, status, "connection");
        owner.callbackObserved = true;
        owner.registrationProven = true;
        owner.connected = newState == BluetoothProfile.STATE_CONNECTED;
        if (!ProcessGattRegistrationGateV2.owns(exact)) {
            // A process-wide radio reset already proved the old registration terminal.
            owner = null;
            try {
                callbackGatt.close();
            } catch (RuntimeException ignored) {
                // The reset fence, not this late callback, is terminal evidence.
            }
            maybeCompleteTeardown();
            return;
        }
        if (owner.closing) {
            cancelQuarantinedRegistrationProbe(exact);
            if (owner.quarantinedBeforeRegistration) {
                // A late callback proves registration, not completion of native unregister.
                owner.retirementSettleRequested = true;
            }
            if (owner.quarantinedBeforeRegistration
                    || newState == BluetoothProfile.STATE_DISCONNECTED) {
                finishGattClose();
            } else {
                retireRegisteredGattOwner(exact);
            }
            return;
        }
        if (ingressFrozen) return;
        AndroidCentralRoute.State current = state;
        if (current == null) return;
        if (current.phase == AndroidCentralRoute.Phase.WAIT_LATE_133) {
            if (exact.connectionAttempt.lateSuccessRemainingMillis(current.expected, receivedAt) == 0L
                    || !eligibleLateOwner(exact, current)) {
                apply(AndroidCentralRoute.deadline(current, current.expected));
                return;
            }
            if (status == 133 && newState == BluetoothProfile.STATE_DISCONNECTED) {
                diagnosticDecision("connection_133_ignored", "late_window_already_armed", "");
                return;
            }
        }
        if (status == 133) {
            // A binder receipt already queued before this new connect cannot fail that fresh
            // attempt. Retain its diagnostic cause, but do not spend its recovery budget.
            if (current.phase == AndroidCentralRoute.Phase.CONNECTING
                    && exact.connectionAttempt.callbackPredatesAttempt(receivedAt)) {
                diagnosticDecision("connection_133_ignored", "received_before_current_attempt",
                        connectionRecoverySnapshot(SystemClock.elapsedRealtime()));
                return;
            }
            boolean waitingForPresence = current.phase == AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION
                    && exact.connectionAttempt.waitingForPresence(current.expected);
            if ((current.phase == AndroidCentralRoute.Phase.CONNECTING || waitingForPresence)
                    && newState == BluetoothProfile.STATE_DISCONNECTED
                    && exact.connectionAttempt.holdProbeFailure()) {
                enrolledRecovery.failed(enrollmentRecord, exact.ownerToken, receivedAt, true,
                        exact.connectionAttempt, current.expected, scanRunning);
                diagnosticDecision(exact.connectionAttempt.repeatedTimeoutSeries()
                                ? "slow_series" : "single_call_probe",
                        "awaiting_deadline_after_133",
                        connectionRecoverySnapshot(SystemClock.elapsedRealtime()));
                return;
            }
            long lateSuccessMs = current.phase == AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION
                    && registeredBeforeCallback && newState == BluetoothProfile.STATE_DISCONNECTED
                    && exact.connectionAttempt.firstResponseIsSlow133() && eligibleLateOwner(exact, current)
                    ? exact.connectionAttempt.slow133WaitMillis(current.expected, SystemClock.elapsedRealtime())
                    : 0L;
            BleRouteTransition<AndroidCentralRoute.State> retained =
                    AndroidCentralRoute.registeredConnectionError133(
                            current, owner.ownerToken,
                            exact.connectionAttempt.reassertCallsFor(current.expected), lateSuccessMs);
            diagnosticDecision("connection_133_decision", retained.accepted ? "accepted" : "ignored",
                    connectionTransitionDecision(retained) + ", "
                            + connectionRecoverySnapshot(SystemClock.elapsedRealtime()));
            if (retained.accepted) {
                if (!current.connectionError133
                        && current.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) {
                    enrolledRecovery.failed(enrollmentRecord, exact.ownerToken, receivedAt,
                            newState == BluetoothProfile.STATE_DISCONNECTED
                                    && exact.connectionAttempt.firstResponseIsSlow133(),
                            newState == BluetoothProfile.STATE_DISCONNECTED
                                    ? exact.connectionAttempt : null,
                            current.expected, scanRunning);
                }
                apply(retained);
                return;
            }
        }
        if (current.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY
                && status != BluetoothGatt.GATT_SUCCESS) {
            BleRouteTransition<AndroidCentralRoute.State> loss =
                    AndroidCentralRoute.linkLost(current, exact.ownerToken, "enrolled connection status=" + status);
            if (loss.accepted && status == 22 && newState == BluetoothProfile.STATE_DISCONNECTED
                    && current.phase == AndroidCentralRoute.Phase.WAIT_HELPER_PUBLICATION
                    && current.consecutiveFailures == 0 && !enrollmentRecordPending
                    && enrollmentRecord != null && !closed && !radioResetProven) {
                // The old GATT is terminal. The first retry used to dial immediately
                // after drain. Prefer fresh exact LE presence, with a short fallback.
                enrolledRecovery.publicationDisconnected(current.epoch, enrollmentRecord);
                diagnosticDecision("enrolled_presence_window", "publication_disconnect_22",
                        "after_drain=true");
            }
            apply(loss);
            return;
        }
        if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
            BleRouteTransition<AndroidCentralRoute.State> progress =
                    AndroidCentralRoute.connected(current, owner.ownerToken, true);
            if (progress.accepted) enrolledRecovery.clearFor(current.epoch);
            apply(progress);
        } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
            if (current.phase == AndroidCentralRoute.Phase.CONNECTING
                    || current.phase == AndroidCentralRoute.Phase.WAIT_REASSERT
                    || current.phase == AndroidCentralRoute.Phase.WAIT_SYSTEM_CONNECTION) {
                apply(AndroidCentralRoute.connected(current, owner.ownerToken, false));
            } else {
                apply(AndroidCentralRoute.linkLost(current, owner.ownerToken,
                        "status=" + status));
            }
        }
    }

    private boolean eligibleLateOwner(GattOwner exact, AndroidCentralRoute.State current) {
        return !closed && !ingressFrozen && !radioResetProven && owner == exact
                && exact.gatt != null && !exact.closing && exact.registrationProven
                && ProcessGattRegistrationGateV2.owns(exact) && exact.ownerToken.sameOwner(current.expected)
                && current.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY
                && !enrollmentRecordPending && enrollmentRecord != null
                && enrollmentRecord.selectedClassicAddress.equalsIgnoreCase(current.selectedSystemBondAddress)
                && radioEnabled();
    }

    private void handleServicesDiscovered(BluetoothGatt callbackGatt, int status,
                                          PendingGattOperation receivedSlot) {
        traceLifecycle("discovery_callback", "status="+status+", exact_wrapper="+(owner!=null&&owner.gatt==callbackGatt));
        if (ingressFrozen) {
            diagnosticDecision("callback_ignored", "services_frozen", "");
            return;
        }
        PendingGattOperation pending = pendingGatt;
        if (owner == null || owner.gatt != callbackGatt || pending == null
                || pending != receivedSlot || pending.type != RawOperation.DISCOVER) {
            diagnosticDecision("callback_ignored", "services_" + (owner == null ? "no_owner"
                    : owner.gatt != callbackGatt ? "stale_wrapper" : pending == null
                        ? "no_pending" : "operation_or_attribute_mismatch"),
                    "status=" + status + ", pending=" + (pending == null ? "none" : pending.type));
            return;
        }
        pendingGatt = null;
        noteCacheSensitiveFailure(owner, status, "service_discovery");
        HelperServiceInventory helpers = status == BluetoothGatt.GATT_SUCCESS
                ? HelperServiceInventory.inspect(callbackGatt) : null;
        if (helpers != null) {
            reportPlatformDiagnostic(pending.routeToken, "helper_service_count=" + helpers.count);
            if (helpers.count > 1 && state != null
                    && state.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) {
                deferHelper(pending.routeToken, AndroidCentralRoute.HelperBlock.MULTIPLE_SERVICES);
                return;
            }
        }
        IphoneGattInventoryV2 discovered = helpers != null && helpers.count >= 0
                ? inventory(callbackGatt, helpers.unique) : null;
        if (discovered != null && !discovered.helperV2Service && discovered.completeAncs()
                && state != null && state.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) {
            // Missing an optional publication is not a failed cache read.
            reportPlatformDiagnostic(owner.ownerToken, "service_inventory status=0, helperComplete=false, "
                    + "ancsComplete=true, capabilities=" + discovered.diagnosticCapabilities()
                    + ", serviceChanged=" + discovered.serviceChangedIndicatable
                    + ", publication_wait=true, cache_failure_inferred=false");
        } else {
            noteServiceInventory(owner, status, discovered);
        }
        AndroidCentralRoute.State current = state;
        if (current != null) {
            apply(AndroidCentralRoute.servicesDiscovered(
                    current, pending.routeToken, discovered, discovered != null
                            && !discovered.helperV2Service && exactEnrolledBondLive()));
        }
    }

    // This is an additional revocation check, never a substitute for the original C4 + H.
    private boolean exactEnrolledBondLive() {
        GattOwner exact = owner;
        IphoneLeEnrollmentRecordV2 record = enrollmentRecord;
        try {
            return !closed && !ingressFrozen && exact != null && exact.connected && !exact.closing
                    && exact.registrationProven && ProcessGattRegistrationGateV2.owns(exact)
                    && exact.gatt != null && record != null && !enrollmentRecordPending
                    && record == activeEnrollmentRecord && startRequest != null && state != null
                    && state.activeOwnerId == exact.ownerToken.ownerId && state.epoch.equals(exact.ownerToken.epoch)
                    && record.helperInstallationId.toString().equalsIgnoreCase(state.helperInstallationId)
                    && record.selectedClassicAddress.equalsIgnoreCase(startRequest.selectedSystemBondAddress)
                    && selectedSystemBondMatchCount(record.selectedClassicAddress) == 1
                    && exact.device.getBondState() == BluetoothDevice.BOND_BONDED
                    && samePublicAddress(exact.device.getAddress(), record.leIdentityAddress)
                    && samePublicAddress(exact.gatt.getDevice().getAddress(), record.leIdentityAddress);
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    private void handleMtuChanged(BluetoothGatt callbackGatt, int mtu, int status) {
        BleRouteToken token = pendingMtuDiscoveryToken;
        if (owner == null || owner.gatt != callbackGatt || token == null) {
            diagnosticDecision("callback_ignored", "mtu_" + (owner == null ? "no_owner"
                    : owner.gatt != callbackGatt ? "stale_wrapper" : "no_pending"), "status=" + status);
            return;
        }
        pendingMtuDiscoveryToken = null;
        if (status != BluetoothGatt.GATT_SUCCESS) {
            failRoutineTransport("routine C4 MTU negotiation failed: status=" + status);
            return;
        }
        if (mtu < ROUTINE_REQUIRED_MTU) {
            failEnrolledRoute(token, IphoneTransportErrorV2.Kind.PROTOCOL,
                    "routine C4 requires negotiated MTU >=69 before H; "
                            + "explicit re-enroll required");
            return;
        }
        routineMtuReady = true;
        discoverServices(token);
    }

    private static boolean isRoutineC4(BluetoothGattCharacteristic characteristic) {
        return characteristic != null
                && IphoneBleProtocolV2.ENROLLMENT_CHARACTERISTIC.equals(
                characteristic.getUuid());
    }

    private void handleRoutineProofRead(BluetoothGatt callbackGatt,
                                        BluetoothGattCharacteristic c4,
                                        byte[] value, int status) {
        if (owner == null || owner.gatt != callbackGatt || enrollmentRecord == null
                || status != BluetoothGatt.GATT_SUCCESS || value == null) {
            failRoutineTransport("routine C4 Helper proof read failed: status=" + status);
            return;
        }
        IphoneLeEnrollmentProtocolV2.RoutineSession verified =
                verifyRoutineProofForRecord(value, pendingEnrollmentRecord);
        IphoneLeEnrollmentRecordV2 matching = verified == null
                ? null : pendingEnrollmentRecord;
        if (verified == null) {
            verified = verifyRoutineProofForRecord(value, activeEnrollmentRecord);
            matching = verified == null ? null : activeEnrollmentRecord;
        }
        if (verified == null || matching == null) {
            String reason = EnrolledHelperRecovery.rejection(value, owner.device.getAddress(),
                    pendingEnrollmentRecord, activeEnrollmentRecord);
            reportPlatformDiagnostic(routineRouteToken, "routine_proof rejected=" + reason
                    + ", pending=" + (pendingEnrollmentRecord != null)
                    + ", active=" + (activeEnrollmentRecord != null));
            failRoutine("routine C4 Helper key/identity proof rejected: " + reason);
            return;
        }
        routineSession = verified;
        enrollmentRecord = matching;
        enrollmentRecordPending = matching == pendingEnrollmentRecord;
        clearStalePendingAfterActiveProof = !enrollmentRecordPending
                && pendingEnrollmentRecord != null;
        try {
            routineConfirm = verified.encodeConfirm();
            advanceRoutineStage(RoutineStage.CONFIRM_WRITE);
            if (writeRoutineC4(c4, routineConfirm)) return;
        } catch (RuntimeException | GeneralSecurityException rejected) {
            failRoutine("routine C4 confirmation construction failed");
            return;
        }
        failRoutineTransport("routine C4 confirmation write was not queued");
    }

    private IphoneLeEnrollmentProtocolV2.RoutineSession verifyRoutineProofForRecord(
            byte[] value, IphoneLeEnrollmentRecordV2 record) {
        // Never roll a replacement back just because another installed Helper answered.
        if (record == null || owner == null
                || !samePublicAddress(owner.device.getAddress(), record.leIdentityAddress)
                || (pendingEnrollmentRecord != null && !record.helperInstallationId.equals(
                        pendingEnrollmentRecord.helperInstallationId))) return null;
        try {
            IphoneLeEnrollmentProtocolV2.RoutineSession verified =
                    IphoneLeEnrollmentProtocolV2.verifyRoutineProof(
                    routineHello, value, record.copyLongTermKey());
            if (record.helperInstallationId.equals(verified.helperInstallationId)) {
                return verified;
            }
            verified.destroy();
        } catch (RuntimeException | GeneralSecurityException rejected) {
            // Try the other durable record, if any.
        }
        return null;
    }

    private void handleRoutineAckRead(BluetoothGatt callbackGatt,
                                      BluetoothGattCharacteristic c4,
                                      byte[] value, int status) {
        if (owner == null || owner.gatt != callbackGatt
                || status != BluetoothGatt.GATT_SUCCESS || value == null) {
            failRoutineTransport("routine C4 Helper ACK read failed: status=" + status);
            return;
        }
        boolean verified = false;
        if (routineSession != null) {
            try {
                verified = routineSession.verifyAck(routineConfirm, value);
            } catch (RuntimeException | GeneralSecurityException rejected) {
                verified = false;
            }
        }
        if (!verified || enrollmentRecord == null || routineRouteToken == null
                || startRequest == null) {
            failRoutine("routine C4 Helper ACK rejected");
            return;
        }
        routineSession.destroy();
        routineSession = null;
        advanceRoutineStage(RoutineStage.PROVEN);
        owner.bondAttribution = SelectedBondIdentityResolverV2.beginEnrolled(
                startRequest.selectedSystemBondAddress,
                selectedSystemBondMatchCount(startRequest.selectedSystemBondAddress),
                enrollmentRecord.leIdentityAddress,
                owner.device.getAddress(),
                owner.device.getBondState() == BluetoothDevice.BOND_BONDED,
                enrollmentRecord.helperInstallationId.toString(), true);
        if (!owner.bondAttribution.mayProceedToEncryptedProof()) {
            failRoutine("routine C4 succeeded but enrolled facade attribution failed");
            return;
        }
        PendingGattOperation pending = pendingGatt;
        BluetoothGattCharacteristic encryptedH = pending == null
                ? null : pending.characteristic;
        boolean started = false;
        if (encryptedH != null) {
            try {
                started = owner.gatt.readCharacteristic(encryptedH);
            } catch (RuntimeException rejected) {
                started = false;
            }
        }
        if (!started) {
            failRoutineTransport("encrypted H read was not queued after routine proof");
        }
    }

    private void failRoutine(String detail) {
        BleRouteToken token = routineRouteToken;
        resetRoutineExchange();
        pendingGatt = null;
        if (token != null) {
            failEnrolledRoute(token, IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED,
                    detail + "; manual check required");
        }
    }

    /**
     * A framework queue/callback failure is not evidence that the enrolled key was rejected.
     * Retire the exact GATT owner and let the reducer retry while preserving enrollment.
     */
    private void failRoutineTransport(String detail) {
        resetRoutineExchange();
        pendingMtuDiscoveryToken = null;
        pendingGatt = null;
        reportError(IphoneTransportErrorV2.Kind.GATT, detail, true);
        resetCurrentOwner(detail);
    }

    private void deferHelper(BleRouteToken token, AndroidCentralRoute.HelperBlock block) {
        BleRouteTransition<AndroidCentralRoute.State> wait =
                AndroidCentralRoute.helperPublicationBlocked(state, token, block);
        if (!wait.accepted) return;
        pendingGatt = null;
        resetRoutineExchange(); // Keep the negotiated MTU and the validated enrollment.
        reportPlatformDiagnostic(token, "helper_recheck reason=" + block
                + (block == AndroidCentralRoute.HelperBlock.HELLO_REJECTED
                    ? ", stage=routine_hello_write, status=6, cause=unknown"
                    : block == AndroidCentralRoute.HelperBlock.HELLO_STATUS_242
                    ? ", stage=routine_hello_write, status=242, cause=unknown"
                    : block == AndroidCentralRoute.HelperBlock.HELLO_STATUS_133
                    ? ", stage=routine_hello_write, status=133, cause=unknown, next=" + wait.state.phase
                    : ""));
        apply(wait);
    }

    /**
     * C4 HELLO, proof, confirm, ACK and encrypted H share a route deadline and owner.
     * Give each step its own callback identity. A duplicate queued during proof must
     * never be consumed as an ACK after the handler advances, even on the same GATT.
     */
    private void advanceRoutineStage(RoutineStage next) {
        PendingGattOperation pending = pendingGatt;
        routineStage = next;
        pendingGatt = new PendingGattOperation(RawOperation.READ_PEER_PROOF,
                pending.routeToken, null, pending.characteristic, null);
    }

    private boolean currentRoutineCallback(BluetoothGatt callbackGatt,
                                           BluetoothGattCharacteristic characteristic,
                                           PendingGattOperation receivedSlot) {
        return receivedSlot != null && receivedSlot == pendingGatt
                && receivedSlot.type == RawOperation.READ_PEER_PROOF
                && receivedSlot.routeToken.equals(routineRouteToken)
                && readyForGattOperation(routineRouteToken) && !owner.closing
                && owner.gatt == callbackGatt && routineCharacteristic == characteristic
                && state.phase == AndroidCentralRoute.Phase.VERIFYING_PEER
                && routineRouteToken.equals(state.expected);
    }

    /**
     * Called only for an exact C4/H callback in the matching read/write stage. ATT 1
     * completes the slot, unlike a missing callback or timeout. Reuse the route's
     * invalid-handle budget, never replay a CONFIRM or continue the old exchange.
     */
    private boolean recoverRoutineInvalidHandle(PendingGattOperation slot, int status) {
        GattResultV2 result = GattResultV2.fromAndroidStatus(status);
        if (result != GattResultV2.INVALID_HANDLE) return false;
        GattOwner exact = owner;
        if (closed || radioResetProven || exact == null || !exact.registrationProven
                || !ProcessGattRegistrationGateV2.owns(exact)
                || state.acquisitionMode != IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) {
            diagnosticDecision("callback_ignored", "routine_invalid_handle_inactive", "");
            return true;
        }
        BleRouteTransition<AndroidCentralRoute.State> recovery =
                AndroidCentralRoute.peerProof(state, slot.routeToken, null, result);
        if (!recovery.accepted) return true;
        // Only repeated ATT evidence on this exact owner can request the existing
        // Android P refresh at close. A single error never refreshes a live client.
        if (++exact.routineInvalidHandles >= CACHE_REFRESH_FAILURE_THRESHOLD) {
            exact.cacheRefreshRequested = true;
        }
        traceLifecycle("routine_invalid_handle", "stage=" + routineStage
                + ", status=" + status + ", count=" + exact.routineInvalidHandles
                + ", next=" + recovery.state.phase + ", refreshOnClose="
                + exact.cacheRefreshRequested + ", cause=unknown");
        pendingGatt = null;
        apply(recovery);
        return true;
    }

    private void handleCharacteristicRead(BluetoothGatt callbackGatt,
                                          BluetoothGattCharacteristic characteristic,
                                          byte[] value, int status,
                                          PendingGattOperation receivedSlot) {
        if (ingressFrozen) {
            diagnosticDecision("callback_ignored", "read_frozen", "");
            return;
        }
        if (isRoutineC4(characteristic)
                && !currentRoutineCallback(callbackGatt, characteristic, receivedSlot)) {
            diagnosticDecision("callback_ignored", "stale_routine_read", "");
            return;
        }
        if (isRoutineC4(characteristic) && routineStage == RoutineStage.PROOF_READ) {
            if (recoverRoutineInvalidHandle(receivedSlot, status)) return;
            handleRoutineProofRead(callbackGatt, characteristic, value, status);
            return;
        }
        if (isRoutineC4(characteristic) && routineStage == RoutineStage.ACK_READ) {
            if (recoverRoutineInvalidHandle(receivedSlot, status)) return;
            handleRoutineAckRead(callbackGatt, characteristic, value, status);
            return;
        }
        PendingGattOperation pending = pendingGatt;
        if (owner == null || owner.gatt != callbackGatt || pending == null
                || pending != receivedSlot || characteristic == null
                || pending.characteristic != characteristic) {
            diagnosticDecision("callback_ignored", "read_" + (owner == null ? "no_owner"
                    : owner.gatt != callbackGatt ? "stale_wrapper" : pending == null
                        ? "no_pending" : "operation_or_attribute_mismatch"),
                    "status=" + status + ", pending=" + (pending == null ? "none" : pending.type));
            return;
        }
        // The pending proof slot carries H even while the four C4 steps are running.
        // An old H callback must not invalidate a newly started C4 exchange.
        if (pending.type == RawOperation.READ_PEER_PROOF && state != null
                && state.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) {
            if (routineStage != RoutineStage.PROVEN || !pending.routeToken.equals(routineRouteToken)
                    || !pending.routeToken.equals(state.expected)
                    || !readyForGattOperation(pending.routeToken) || owner.closing) {
                diagnosticDecision("callback_ignored", "stale_encrypted_proof", "");
                return;
            }
            if (recoverRoutineInvalidHandle(receivedSlot, status)) return;
        }
        noteCacheSensitiveFailure(owner, status, "characteristic_read");
        if (pending.type == RawOperation.READ_BATTERY_STATUS
                || pending.type == RawOperation.READ_BATTERY_LEVEL) {
            cancelStandardBatteryOperationWatchdog();
            pendingGatt = null;
            if (status == BluetoothGatt.GATT_SUCCESS) {
                acceptStandardBatteryValue(characteristic, value);
            }
            batteryProbeStage++;
            drainDeferredAncsAfterGatt();
            scheduleStandardBatteryMonitoring(0L);
            return;
        }
        if (pending.type != RawOperation.READ_PEER_PROOF
                || state == null || state.phase != AndroidCentralRoute.Phase.VERIFYING_PEER
                || !pending.routeToken.equals(state.expected)) {
            diagnosticDecision("callback_ignored", "read_operation_mismatch", "pending=" + pending.type);
            return;
        }
        pendingGatt = null;
        GattResultV2 result = GattResultV2.fromAndroidStatus(status);
        IphoneBlePeerProof proof = result == GattResultV2.SUCCESS
                ? decodePeerProof(callbackGatt, value) : null;
        AndroidCentralRoute.State current = state;
        BleRouteTransition<AndroidCentralRoute.State> transition =
                AndroidCentralRoute.peerProof(current, pending.routeToken, proof, result);
        // A decoded H alone is insufficient. Only commit after all route identity and
        // capability checks succeed. Hold the subscription effects until storage agrees.
        if (!transition.accepted || proof == null
                || transition.state.phase != AndroidCentralRoute.Phase.SUBSCRIBING_ROUTE_CONTROL) {
            apply(transition);
            return;
        }
        owner.routineInvalidHandles = 0;
        if (enrollmentRecordPending) {
            if (enrollmentRecord != pendingEnrollmentRecord || pendingEnrollmentRecord == null
                    || !preferences.promoteExactPhoneEnrollment(
                            activeEnrollmentRecord == null ? "" : activeEnrollmentRecord.encode(),
                            pendingEnrollmentRecord.encode())) {
                failEnrolledRoute(pending.routeToken,
                        IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED,
                        "pending routine/H succeeded but local binding promotion failed");
                return;
            }
            installEnrollmentRecords(new EnrollmentRecords(null, enrollmentRecord, ""));
            reportPlatformDiagnostic(pending.routeToken, "enrollment_recovery=promoted");
        } else if (clearStalePendingAfterActiveProof) {
            if (enrollmentRecord != activeEnrollmentRecord || pendingEnrollmentRecord == null
                    || activeEnrollmentRecord == null
                    || !preferences.revertPhoneBleV2EnrollmentCommit(
                            pendingEnrollmentRecord.encode(), activeEnrollmentRecord.encode())) {
                failEnrolledRoute(pending.routeToken,
                        IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED,
                        "active routine/H succeeded but stale pending cleanup failed");
                return;
            }
            installEnrollmentRecords(new EnrollmentRecords(null, enrollmentRecord, ""));
            reportPlatformDiagnostic(pending.routeToken, "enrollment_recovery=reverted");
        }
        if (current.helperInstallationId.isEmpty() && !transition.state.helperInstallationId.isEmpty()) {
            beginHelperIdentityCommit(pending.routeToken, proof, transition);
        } else {
            apply(transition);
        }
    }

    private void handleDescriptorWrite(BluetoothGatt callbackGatt,
                                       BluetoothGattDescriptor descriptor, int status,
                                       PendingGattOperation receivedSlot) {
        if (ingressFrozen) {
            diagnosticDecision("callback_ignored", "descriptor_frozen", "");
            return;
        }
        PendingGattOperation pending = pendingGatt;
        if (owner == null || owner.gatt != callbackGatt || pending == null
                || pending != receivedSlot || descriptor == null || pending.descriptor != descriptor) {
            diagnosticDecision("callback_ignored", "descriptor_" + (owner == null ? "no_owner"
                    : owner.gatt != callbackGatt ? "stale_wrapper" : pending == null
                        ? "no_pending" : "operation_or_attribute_mismatch"),
                    "status=" + status + ", pending=" + (pending == null ? "none" : pending.type));
            return;
        }
        reportPlatformDiagnostic(pending.routeToken == null ? owner.ownerToken : pending.routeToken,
                "cccd_result operation=" + pending.type + ", androidStatus=" + status
                        + ", result=" + GattResultV2.fromAndroidStatus(status)
                        + ", elapsedMs=" + Math.max(0L,
                                SystemClock.elapsedRealtime() - pending.startedElapsedMs));
        noteCacheSensitiveFailure(owner, status, "descriptor_write");
        if (pending.type == RawOperation.SUBSCRIBE_BATTERY_STATUS
                || pending.type == RawOperation.SUBSCRIBE_BATTERY_LEVEL) {
            cancelStandardBatteryOperationWatchdog();
            pendingGatt = null;
            batteryProbeStage++;
            drainDeferredAncsAfterGatt();
            scheduleStandardBatteryMonitoring(0L);
            return;
        }
        if (pending.type != RawOperation.SUBSCRIBE_ROUTE_CONTROL
                && pending.type != RawOperation.SUBSCRIBE_TELEMETRY
                && pending.type != RawOperation.SUBSCRIBE_CAR_REMOTE
                && pending.type != RawOperation.SUBSCRIBE_SERVICE_CHANGED
                && pending.type != RawOperation.SUBSCRIBE_NOTIFICATION_SOURCE
                && pending.type != RawOperation.SUBSCRIBE_DATA_SOURCE) return;
        pendingGatt = null;
        completeSubscription(pending.routeToken, pending.type,
                GattResultV2.fromAndroidStatus(status), pending.characteristic);
    }

    private void handleCharacteristicWrite(BluetoothGatt callbackGatt,
                                            BluetoothGattCharacteristic characteristic,
                                            int status, PendingGattOperation receivedSlot, long receivedAt) {
        if (isRoutineC4(characteristic)
                && !currentRoutineCallback(callbackGatt, characteristic, receivedSlot)) {
            diagnosticDecision("callback_ignored", "stale_routine_write", "");
            return;
        }
        if (isRoutineC4(characteristic) && routineStage == RoutineStage.HELLO_WRITE) {
            if (recoverRoutineInvalidHandle(receivedSlot, status)) return;
            // This is the completed, exact HELLO write. A connection 133, a missing
            // callback, CONFIRM or an enrollment in progress must never take this path.
            if (status == 133 && state.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY
                    && !enrollmentRecordPending && enrollmentRecord != null) {
                if (closed || radioResetProven || !owner.registrationProven
                        || !ProcessGattRegistrationGateV2.owns(owner)) {
                    diagnosticDecision("callback_ignored", "routine_hello_133_inactive", "");
                    return;
                }
                deferHelper(routineRouteToken, AndroidCentralRoute.HelperBlock.HELLO_STATUS_133);
                return;
            }
            if (status == BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED) {
                deferHelper(routineRouteToken, AndroidCentralRoute.HelperBlock.HELLO_REJECTED);
                return;
            }
            // A completed HELLO with raw 242 coincided with Helper republication on Android P.
            // It proves neither identity nor link loss. Never retry CONFIRM or a timed-out write here.
            if (status == 242 && state.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) {
                deferHelper(routineRouteToken, AndroidCentralRoute.HelperBlock.HELLO_STATUS_242);
                return;
            }
            if (owner != null && owner.gatt == callbackGatt
                    && status == BluetoothGatt.GATT_SUCCESS) {
                advanceRoutineStage(RoutineStage.PROOF_READ);
                if (readRoutineC4(characteristic)) return;
                failRoutineTransport("routine C4 proof read was not queued");
                return;
            }
            failRoutineTransport("routine C4 hello write failed: status=" + status);
            return;
        }
        if (isRoutineC4(characteristic) && routineStage == RoutineStage.CONFIRM_WRITE) {
            if (recoverRoutineInvalidHandle(receivedSlot, status)) return;
            if (owner != null && owner.gatt == callbackGatt
                    && status == BluetoothGatt.GATT_SUCCESS) {
                advanceRoutineStage(RoutineStage.ACK_READ);
                if (readRoutineC4(characteristic)) return;
                failRoutineTransport("routine C4 ACK read was not queued");
                return;
            }
            failRoutineTransport("routine C4 confirm write failed: status=" + status);
            return;
        }
        if (owner != null && owner.gatt == callbackGatt && characteristic != null
                && characteristic == carRemoteCharacteristic
                && characteristic.getWriteType()
                    == BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) {
            // Some Android stacks still emit a callback for a command write, while others omit
            // it.  Completion is intentionally governed by the local settle timer; accepting a
            // late callback here could accidentally complete a newer C5 frame on the same
            // characteristic object. A local pulse can only advance an unsent STATE.
            if (status == BluetoothGatt.GATT_SUCCESS) carRemoteWritePulse(receivedAt, receivedSlot);
            return;
        }
        PendingGattOperation pending = pendingGatt;
        if (owner == null || owner.gatt != callbackGatt || pending == null
                || pending.characteristic != characteristic) {
            diagnosticDecision("callback_ignored", "write_" + (owner == null ? "no_owner"
                    : owner.gatt != callbackGatt ? "stale_wrapper" : pending == null
                        ? "no_pending" : "operation_or_attribute_mismatch"),
                    "status=" + status + ", pending=" + (pending == null ? "none" : pending.type));
            return;
        }
        // A preceding callback may already have advanced the queue on the same characteristic.
        // Do not complete its successor with a second callback queued for the original slot.
        if (pending.type == RawOperation.WRITE_CONTROL_POINT && pending != receivedSlot) {
            diagnosticDecision("callback_ignored", "write_stale_request", "status=" + status);
            return;
        }
        noteCacheSensitiveFailure(owner, status, "characteristic_write");
        if (ingressFrozen && pending.type != RawOperation.WRITE_ROUTE_CONTROL) {
            diagnosticDecision("callback_ignored", "write_frozen", "pending=" + pending.type);
            if (pending.type == RawOperation.WRITE_CONTROL_POINT
                    || pending.type == RawOperation.REQUEST_TELEMETRY
                    || pending.type == RawOperation.WRITE_CAR_REMOTE) {
                pendingGatt = null;
                if (pending.type == RawOperation.REQUEST_TELEMETRY) {
                    cancelTelemetryRefresh();
                    deferredAncsRequest = null;
                    deferredAncsValue = null;
                }
            }
            return;
        }
        pendingGatt = null;
        if (pending.type == RawOperation.WRITE_CONTROL_POINT) {
            clearDeferredAncsRequest(pending.ancsRequest);
            traceAncsRequest(AncsRequestDiagnosticsV2.Stage.WRITE_RESULT,
                    pending.ancsRequest, status);
            if (status == BluetoothGatt.GATT_SUCCESS
                    || status == AncsProtocol.ERROR_INVALID_PARAMETER) {
                applyAncsEffects(status == BluetoothGatt.GATT_SUCCESS
                        ? ancs.controlPointWriteResult(pending.ancsRequest, true)
                        : ancs.controlPointInvalidParameter(pending.ancsRequest));
                if (telemetryRefreshTimer == null) scheduleTelemetryRefresh();
            } else {
                // Preserve transport recovery for other errors, including 133.
                String detail = "ANCS Control Point transport write failed: status=" + status;
                reportError(IphoneTransportErrorV2.Kind.GATT, detail, true);
                resetCurrentOwner(detail);
            }
        } else if (pending.type == RawOperation.REQUEST_TELEMETRY) {
            // Keep the request as the one in-flight telemetry waiter until a fresh T arrives.
            if (deferredAncsRequest == null) {
                pendingGatt = pending;
            } else {
                scheduleTelemetryRefreshAfter(TELEMETRY_REFRESH_RETRY_MS);
                drainDeferredAncsAfterGatt();
            }
        } else if (pending.type == RawOperation.WRITE_ROUTE_CONTROL) {
            IphoneRoleControlV2 control = roleControl(pending.controlTransmit);
            completeControlTransmit(pending.controlTransmit, pending.controlCompletion,
                    status == BluetoothGatt.GATT_SUCCESS
                            ? ControlTransmitResult.ACCEPTED
                            : owner.connected
                                ? ControlTransmitResult.RETRYABLE_FAILURE
                                : ControlTransmitResult.TERMINAL_FAILURE,
                    control);
        } else if (pending.type == RawOperation.WRITE_CAR_REMOTE) {
            if (carRemoteWriteSettleTimer != null) {
                main.removeCallbacks(carRemoteWriteSettleTimer);
                carRemoteWriteSettleTimer = null;
            }
            carRemoteWriteTimeouts = 0;
            carRemoteRetryNotBeforeMillis = 0L;
            if (status != BluetoothGatt.GATT_SUCCESS) {
                carRemoteWrites.offerFirst(pending.carRemoteFrame);
                reportError(IphoneTransportErrorV2.Kind.GATT,
                        "C5 response write failed: status=" + status, true);
            }
            drainDeferredAncsAfterGatt();
            scheduleCarRemoteDrain(status == BluetoothGatt.GATT_SUCCESS ? 0L : 150L);
        }
    }

    private void handleCharacteristicChanged(BluetoothGatt callbackGatt,
                                              BluetoothGattCharacteristic characteristic,
                                              byte[] value) {
        if (owner == null || owner.gatt != callbackGatt || characteristic == null
                || state == null) return;
        UUID uuid = characteristic.getUuid();
        if (state.requiresLiveBond()) {
            if (ingressFrozen || !exactEnrolledBondLive()) return;
            if (!SERVICE_CHANGED.equals(uuid)
                    && !AncsProtocol.NOTIFICATION_SOURCE.equals(uuid)
                    && !AncsProtocol.DATA_SOURCE.equals(uuid)) return;
            if (!SERVICE_CHANGED.equals(uuid)
                    && characteristic != characteristic(AncsProtocol.SERVICE, uuid)) return;
        }
        if (characteristic == batteryStatusCharacteristic
                || characteristic == batteryLevelCharacteristic) {
            if (!ingressFrozen) acceptStandardBatteryValue(characteristic, value);
        } else if (SERVICE_CHANGED.equals(uuid)) {
            if (ingressFrozen) return;
            if (state.phase == AndroidCentralRoute.Phase.WAIT_ANCS_RETRY && pendingGatt != null) {
                resetCurrentOwner("Service Changed invalidated a timed-out raw ATT operation");
                return;
            }
            pendingGatt = null;
            apply(AndroidCentralRoute.serviceChanged(state, owner.ownerToken));
        } else if (AncsProtocol.NOTIFICATION_SOURCE.equals(uuid) && ancsSession != null) {
            if (ingressFrozen) return;
            String trace = ancsTrace.notificationSource(value);
            if (trace != null) reportPlatformDiagnostic(owner.ownerToken, trace);
            applyAncsEffects(ancs.notificationSource(
                    ancsSession, value, android.os.SystemClock.elapsedRealtime()));
            if (replayQuietTimer != null) maybeBoostReplay();
        } else if (AncsProtocol.DATA_SOURCE.equals(uuid) && ancsSession != null) {
            if (ingressFrozen) return;
            try {
                ancsTrace.noteDataSource(value == null ? 0 : value.length);
                ancsRequestTrace.fragment(ancsSession, value == null ? 0 : value.length,
                        ancs.diagnosticSnapshot(), SystemClock.elapsedRealtime());
            } catch (Throwable ignored) {
                diagnosticSinkFailures.incrementAndGet();
            }
            applyAncsEffects(ancs.dataSource(ancsSession, value));
        } else if (IphoneBleProtocolV2.TELEMETRY_CHARACTERISTIC.equals(uuid)) {
            handleTelemetryChanged(characteristic, value);
        } else if (IphoneBleProtocolV2.CONTROL_CHARACTERISTIC.equals(uuid)) {
            handleInboundRoleControl(value);
        } else if (IphoneBleProtocolV2.CAR_REMOTE_CHARACTERISTIC.equals(uuid)) {
            handleInboundCarRemote(characteristic, value);
        }
    }

    private void handleInboundCarRemote(BluetoothGattCharacteristic characteristic,
                                        byte[] value) {
        if (ingressFrozen || state == null || !state.isReady()
                || owner == null || characteristic != carRemoteCharacteristic
                || carRemoteSubscriptionToken == null
                || !carRemoteSubscriptionToken.sameOwner(owner.ownerToken)
                || value == null || value.length != 20 || listener == null) return;
        listener.onCarRemoteFrame(value.clone());
    }

    private void handleTelemetryChanged(BluetoothGattCharacteristic characteristic,
                                        byte[] value) {
        AndroidCentralRoute.State current = state;
        GattOwner exactOwner = owner;
        BleRouteToken exactSubscription = telemetrySubscriptionToken;
        if (ingressFrozen || current == null || exactOwner == null
                || characteristic != telemetryCharacteristic
                || exactSubscription == null
                || !exactSubscription.sameOwner(exactOwner.ownerToken)
                || !AndroidCentralRoute.acceptsTelemetry(current, exactSubscription)) {
            return;
        }
        IphoneTelemetryV2 telemetry = IphoneTelemetryProtocolV2.decode(value);
        if (telemetry == null) {
            reportError(IphoneTransportErrorV2.Kind.PROTOCOL,
                    "malformed Route-A telemetry frame", true);
            return;
        }
        if (listener != null) listener.onTelemetry(telemetry);
        PendingGattOperation pending = pendingGatt;
        if (pending != null && pending.type == RawOperation.REQUEST_TELEMETRY) {
            pendingGatt = null;
            cancelTelemetryRefresh();
            drainDeferredAncsAfterGatt();
        } else {
            scheduleTelemetryRefresh();
        }
    }

    private void handleInboundRoleControl(byte[] value) {
        IphoneBleControlProtocolV2.Frame frame =
                IphoneBleControlProtocolV2.decode(value);
        if (frame == null || frame.type == IphoneBleControlProtocolV2.Type.PEER_PROOF
                || frame.mode != IphoneBleMode.ANDROID_PERIPHERAL
                || listener == null) return;
        IphoneRoleControlV2.Type type =
                frame.type == IphoneBleControlProtocolV2.Type.ROLE_CLOSE
                        ? IphoneRoleControlV2.Type.CLOSE_REQUEST
                        : IphoneRoleControlV2.Type.CLOSE_ACK;
        IphoneRoleControlV2 control = new IphoneRoleControlV2(
                type, frame.mode, frame.payload());
        if (ingressFrozen && !acceptsFrozenControl(control)) return;
        if (control.type == IphoneRoleControlV2.Type.CLOSE_REQUEST
                && lastInboundCloseRequest == null) {
            lastInboundCloseRequest = control;
        }
        listener.onRoleControl(control);
    }

    private boolean acceptsFrozenControl(IphoneRoleControlV2 control) {
        if (control.type == IphoneRoleControlV2.Type.CLOSE_REQUEST) {
            return lastInboundCloseRequest != null
                    && lastInboundCloseRequest.sameTransaction(control);
        }
        return lastOutboundControl != null
                && lastOutboundControl.type == IphoneRoleControlV2.Type.CLOSE_REQUEST
                && lastOutboundControl.sameTransaction(control);
    }

    private static boolean readable(BluetoothGattCharacteristic characteristic) {
        return (characteristic.getProperties()
                & BluetoothGattCharacteristic.PROPERTY_READ) != 0;
    }

    private static boolean writable(BluetoothGattCharacteristic characteristic) {
        return (characteristic.getProperties()
                & (BluetoothGattCharacteristic.PROPERTY_WRITE
                    | BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0;
    }

    private static boolean writableWithoutResponse(
            BluetoothGattCharacteristic characteristic) {
        return characteristic != null && (characteristic.getProperties()
                & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0;
    }

    private static boolean notifiable(BluetoothGattCharacteristic characteristic) {
        return (characteristic.getProperties()
                & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0;
    }

    private static boolean indicatable(BluetoothGattCharacteristic characteristic) {
        return (characteristic.getProperties()
                & BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0;
    }
}
