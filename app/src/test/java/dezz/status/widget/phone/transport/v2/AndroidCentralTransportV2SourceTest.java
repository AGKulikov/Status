/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.Test;

/** Source-level gate for Route A where host-side tests cannot load android.jar. */
public final class AndroidCentralTransportV2SourceTest {
    private static final Path SOURCE = sourcePath(
            "app/src/main/java/dezz/status/widget/phone/transport/v2/android/"
                    + "AndroidCentralTransportV2.java");

    private static Path sourcePath(String relative) {
        Path root = Paths.get(System.getProperty("user.dir"));
        Path direct = root.resolve(relative);
        if (Files.exists(direct) || root.getParent() == null) return direct;
        return root.getParent().resolve(relative);
    }

    @Test public void allFrameworkCallbacksUseConditionalMainDispatchAndCloneValues()
            throws Exception {
        String source = source();
        String scanCallbacks = between(source,
                "private final class ScanAttempt extends ScanCallback",
                "private final Context context");
        assertTrue(scanCallbacks.contains(
                "dispatchMain(() -> handleScanResult(this, result))"));
        assertFalse(scanCallbacks.contains("main.post("));

        String callbacks = between(source,
                "private final BluetoothGattCallback gattCallback",
                "private void handleConnectionState");
        assertTrue(callbacks.contains("dispatchCallback(AncsCallbackDiagnosticsV2.Event.CONNECTION"));
        assertTrue(callbacks.contains("() -> handleConnectionState("));
        assertTrue(callbacks.contains("dispatchCallback(AncsCallbackDiagnosticsV2.Event.SERVICES"));
        assertTrue(callbacks.contains("() -> handleServicesDiscovered("));
        assertTrue(callbacks.contains("dispatchCallback(AncsCallbackDiagnosticsV2.Event.DESCRIPTOR"));
        assertTrue(callbacks.contains("() -> handleDescriptorWrite("));
        assertTrue(callbacks.contains("dispatchCallback(AncsCallbackDiagnosticsV2.Event.WRITE"));
        assertTrue(callbacks.contains("() -> handleCharacteristicWrite("));
        assertTrue(callbacks.contains("dispatchCallback(AncsCallbackDiagnosticsV2.Event.CHANGED"));
        assertTrue(callbacks.contains("() -> handleCharacteristicChanged("));
        assertTrue(callbacks.contains("dispatchCallback(AncsCallbackDiagnosticsV2.Event.READ"));
        assertTrue(callbacks.contains("() -> handleCharacteristicRead("));
        assertTrue(callbacks.contains(".clone()"));
        assertFalse(callbacks.contains("main.post("));

        String dispatcher = between(source,
                "private void dispatchMain(Runnable callbackBody)",
                "private boolean isCurrentScanAttempt");
        assertTrue(dispatcher.contains("Looper.myLooper() == main.getLooper()"));
        assertTrue(dispatcher.contains("callbackBody.run();"));
        assertTrue(dispatcher.contains("main.post(callbackBody);"));
    }

    @Test public void callbackObservationPreservesDispatchAndFailsOpenWithoutPlatformReads()
            throws Exception {
        String source = source();
        String observed = between(source, "private void dispatchCallback(",
                "private void recordCallbackHandling(");
        assertTrue(observed.contains("dispatchMain(() ->"));
        assertEquals(1, count(observed, "body.run();"));
        assertTrue(observed.indexOf("callbackDiagnostics.received(")
                < observed.indexOf("dispatchMain(() ->"));
        assertTrue(observed.contains("catch (RuntimeException ignored)"));
        String handling = between(source, "private void recordCallbackHandling(",
                "private void assertMain()");
        assertTrue(handling.contains("exact.gatt == gatt"));
        assertTrue(handling.contains("callback_owner="));
        assertTrue(handling.contains("current_epoch="));
        assertTrue(handling.contains("pending.characteristic == attribute"));
        assertFalse(handling.contains("getConnectionState("));
        assertFalse(handling.contains("getBondState("));
        assertFalse(handling.contains("getConnectedDevices("));
        assertFalse(handling.contains("connectGatt("));
        String remember = between(source, "private void rememberCallbackOwner(",
                "private BleRouteToken callbackOwner(");
        assertTrue(remember.contains("callbackOwners.size() >= 8"));
        assertTrue(source.contains("new java.lang.ref.WeakReference<>(gatt)"));
        String sink = between(source, "private void appendDiagnostic(",
                "private void diagnosticDecision(");
        assertTrue(sink.contains("catch (RuntimeException ignored)"));
        assertFalse(sink.contains(".getMessage()"));
    }

    @Test public void retiredBootstrapScanCallbackCannotRelabelFreshAttempt()
            throws Exception {
        String source = source();
        assertFalse(source.contains("private final ScanCallback scanCallback"));
        String start = between(source, "private void startBootstrapScan",
                "private void stopBootstrapScan");
        assertTrue(start.contains(
                "ScanAttempt attempt = new ScanAttempt(token, exactScanner)"));
        assertTrue(start.contains("exactScanner.startScan(filters, settings, attempt)"));

        String gate = between(source, "private boolean isCurrentScanAttempt",
                "private void retireScanAttempt");
        assertTrue(gate.contains("scanAttempt == attempt"));
        assertTrue(gate.contains("scanner == attempt.exactScanner"));
        assertTrue(gate.contains("scanToken.equals(attempt.token)"));
        String failed = between(source, "private void handleScanFailure",
                "private void handleScanResult");
        assertTrue(failed.contains("if (!isCurrentScanAttempt(attempt)) return;"));
        assertTrue(failed.contains("postRouteDeadline(token)"));
        assertFalse(failed.contains("postRouteDeadline(scanToken)"));

        String retained = between(source, "private boolean retainsEnrolledSystemOwner",
                "private void stopBootstrapScan");
        assertTrue(retained.contains("WAIT_SYSTEM_CONNECTION"));
        assertTrue(retained.contains("ENROLLED_LE_IDENTITY"));
        assertTrue(retained.contains("exact.ownerToken.sameOwner(token)"));

        String failure = between(source, "private void handleScanFailure",
                "private void handleScanResult");
        assertTrue(failure.contains("optional_presence_scan unavailable"));
        assertTrue(failure.contains("if (retainsEnrolledSystemOwner(token))"));
        assertTrue(failure.contains("postRouteDeadline(token)"));
    }

    @Test public void encryptedEnrollmentIsLoadedOffMainBeforeRouteCallbacks()
            throws Exception {
        String source = source();
        String start = between(source,
                "private void startRouteAfterEnrollmentLoad",
                "private void apply(BleRouteTransition");
        assertTrue(start.contains("enrollmentIo.execute("));
        assertTrue(start.contains("readEnrollmentRecords("));
        assertTrue(start.contains("main.post("));
        assertTrue(start.indexOf("readEnrollmentRecords(") < start.indexOf("main.post("));
        assertTrue(start.contains("installEnrollmentRecords(records)"));
        assertTrue(start.contains("apply(AndroidCentralRoute.start(request))"));

        String scan = between(source,
                "private void handleScanResult",
                "private final BluetoothGattCallback");
        assertTrue(scan.contains("IphoneLeEnrollmentRecordV2 record = enrollmentRecord;"));
        assertFalse(scan.contains("loadEnrollmentRecord"));
        assertFalse(scan.contains("phoneBleV2EnrollmentRecord"));
        assertFalse(scan.contains("phoneBleV2PendingEnrollmentRecord"));

        String connect = between(source,
                "private void connectSelectedBond",
                "private void connectMatchedBootstrap");
        assertTrue(connect.contains("IphoneLeEnrollmentRecordV2 record = enrollmentRecord;"));
        assertFalse(connect.contains("phoneBleV2EnrollmentRecord"));
    }

    @Test public void selectedBondUsesOneActiveOwnerAndBootstrapIsExplicitDirect()
            throws Exception {
        String source = source();
        String create = between(source,
                "private void createGattOwner",
                "private void reassertSameGatt");
        assertTrue(create.contains("if (owner != null)"));
        assertTrue(create.contains("second BluetoothGatt wrapper forbidden"));
        assertTrue(create.contains("device.connectGatt("));
        assertTrue(create.contains("context, autoConnect, gattCallback"));
        assertEquals(1, count(create, ".connectGatt("));

        String selected = between(source,
                "private void connectSelectedBond",
                "private void connectMatchedBootstrap");
        assertTrue(selected.contains("selectedSystemBondFacade("));
        assertTrue(selected.contains(
                "startRequest.acquisitionMode == IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY"));
        assertTrue(selected.contains("adapter.getRemoteDevice(record.leIdentityAddress)"));
        assertTrue(selected.indexOf("adapter.getRemoteDevice(record.leIdentityAddress)")
                < selected.indexOf("bondAttribution.begin("));
        assertTrue(source.contains("adapter.getBondedDevices()"));
        assertTrue(source.contains("device.getBondState() == BluetoothDevice.BOND_BONDED"));
        assertTrue(source.contains("samePublicAddress(device.getAddress(), selectedAddress)"));
        assertTrue(source.contains("matches++;"));
        assertTrue(source.contains("if (selected == null) selected = device;"));
        assertTrue(selected.contains(
                "createGattOwner(token, selected, false, attribution)"));
        assertTrue(selected.indexOf("if (!attribution.mayProceedToEncryptedProof())")
                < selected.indexOf("createGattOwner(token, selected, false, attribution)"));
        String bootstrap = between(source,
                "private void connectMatchedBootstrap",
                "private void createGattOwner");
        assertTrue(bootstrap.contains(
                "createGattOwner(token, device, false, attribution)"));

        String reassert = between(source,
                "private void reassertSameGatt",
                "private void closeGattOwner");
        assertTrue(reassert.contains("exact.gatt.connect()"));
        assertFalse(reassert.contains("connectGatt("));
        assertFalse(reassert.contains("new GattOwner("));

        String presence = between(source,
                "@Override public void selectedPhonePresent()",
                "/** Radio-off is terminal");
        assertTrue(presence.contains("selectedPhonePresencePending = true"));
        assertTrue(source.contains("applySelectedPhonePresenceIfPossible();"));
        assertTrue(source.contains("case CONNECTING:"));
        assertTrue(source.contains("AndroidCentralRoute.selectedPhonePresent(state)"));

        assertTrue(selected.contains(
                "createGattOwner(token, enrolled, false, null)"));
        assertFalse(selected.contains("passiveRetry"));
    }

    @Test public void selectedBondPlatformEvidenceIsBoundedAddressFreeAndSameWrapperOnly()
            throws Exception {
        String source = source();
        String selected = between(source,
                "private void connectSelectedBond",
                "private void connectMatchedBootstrap");
        assertTrue(selected.contains("selected_bond unique="));
        assertTrue(selected.contains("matches="));
        assertTrue(selected.contains("bonded="));
        assertFalse(selected.contains("device.getAddress()"));
        assertFalse(selected.contains("startBootstrapScan("));
        assertFalse(selected.contains("stopBootstrapScan("));
        assertFalse(selected.contains("radioReset("));
        assertFalse(selected.contains("removeBond("));

        String connect = between(source,
                "private void acquireProcessGateAndConnect",
                "private void cancelWaitingGattOwner");
        assertTrue(connect.contains("process_gate result=queued"));
        assertTrue(connect.contains("process_gate result=acquired"));
        assertTrue(connect.contains("connect_gatt returned="));
        assertTrue(connect.contains("autoConnect="));
        assertTrue(connect.contains("transport=LE"));
        assertEquals(1, count(connect, ".connectGatt("));

        String reassert = between(source,
                "private void reassertSameGatt",
                "private void closeGattOwner");
        assertTrue(reassert.contains("same_wrapper_reassert result="));
        assertEquals(1, count(reassert, "exact.gatt.connect()"));
        assertFalse(reassert.contains("connectGatt("));

        String callback = between(source,
                "private void handleConnectionState",
                "private void handleServicesDiscovered");
        assertTrue(callback.contains("connect_gatt callback elapsedMs="));
        assertTrue(callback.contains("status="));
        assertTrue(callback.contains("newState="));
        assertTrue(callback.contains("status == 133"));
        assertTrue(callback.contains("registeredConnectionError133("));

        String silent = between(source,
                "private boolean recoverRegisteredSilentGatt",
                "private static GattRegistrationProbeV2.Result registeredClientIf");
        String normalizedSilent = silent.replaceAll("\\s+", " ");
        String registeredCall = "AndroidCentralRoute.registeredSilentConnection(current, token, "
                + "exact.connectionAttempt.reassertCallsFor(token), replacementCheck)";
        assertTrue(normalizedSilent.contains(registeredCall));
        assertTrue(silent.contains("connectionTransitionDecision(retained)"));
        assertTrue(normalizedSilent.indexOf(registeredCall)
                < normalizedSilent.indexOf("connectionTransitionDecision(retained)"));
        for (String guard : new String[] {
                "!exact.ownerToken.sameOwner(token)",
                "!ProcessGattRegistrationGateV2.owns(exact)",
                "!currentConnectionAttemptExpired(current, token) && !replacementCheck",
                "replacementCheck && exact.connectionAttempt.firstResponseQueued()",
                "replacementCheck && !exact.connectionAttempt.advanceRegisteredRecovery(token,"}) {
            assertTrue(normalizedSilent.contains(guard));
            assertTrue(normalizedSilent.indexOf(guard) < normalizedSilent.indexOf(registeredCall));
        }
        assertFalse(silent.contains("action=retain_reassert_same_wrapper"));
        assertFalse(silent.contains("exact.callbackObserved"));
        assertFalse(silent.contains("cacheRefreshRequested = true"));
        assertFalse(silent.contains("retirementSettleRequested = true"));

        String reporter = between(source,
                "private void reportPlatformDiagnostic",
                "private void assertMain");
        assertTrue(source.contains("PLATFORM_DIAGNOSTIC_LIMIT = 2_048"));
        assertTrue(reporter.contains("bounded.substring(0, PLATFORM_DIAGNOSTIC_LIMIT)"));
        assertTrue(reporter.contains("listener.onPlatformDiagnostic("));
        assertTrue(reporter.contains("truncated_chars="));
    }

    @Test public void selectedClassicPresenceCanOnlyPromptTheRetainedGattWrapper()
            throws Exception {
        String source = source();
        String prompt = between(source,
                "@Override public void selectedPhonePresent",
                "/** Radio-off is terminal");
        assertTrue(prompt.contains("main.post("));
        assertTrue(prompt.contains("closed || ingressFrozen || state == null"));
        assertTrue(prompt.contains("selectedPhonePresencePending = true"));
        assertTrue(prompt.contains("applySelectedPhonePresenceIfPossible()"));
        assertFalse(prompt.contains("connectGatt("));
        assertFalse(prompt.contains("new GattOwner("));

        String retained = between(source,
                "private void applySelectedPhonePresenceIfPossible",
                "private void execute");
        assertTrue(retained.contains("AndroidCentralRoute.selectedPhonePresent(state)"));
        assertTrue(retained.contains("case CONNECTING:"));
        assertTrue(retained.contains("case WAIT_REASSERT:"));
        assertTrue(retained.contains("case WAIT_SYSTEM_CONNECTION:"));
        assertFalse(retained.contains("connectGatt("));
        assertFalse(retained.contains("new GattOwner("));

        String reassert = between(source,
                "private void reassertSameGatt",
                "private void closeGattOwner");
        assertEquals(1, count(reassert, "exact.gatt.connect()"));
        assertFalse(reassert.contains("connectGatt("));
    }

    @Test public void freshPresenceIsGatedBeforeBothRecoveryPathsAndEveryCallHasNewClock()
            throws Exception {
        String source = source();
        String presence = between(source, "private void applySelectedPhonePresenceIfPossible",
                "private void execute");
        int guard = presence.indexOf("!currentConnectionAttemptExpired(state, state.expected)");
        assertTrue(guard >= 0);
        assertTrue(guard < presence.indexOf("recoverRegisteredSilentGatt(state, state.expected)"));
        assertTrue(guard < presence.indexOf("AndroidCentralRoute.selectedPhonePresent(state, true)"));
        assertTrue(presence.indexOf("return;", guard) < presence.indexOf("selectedPhonePresencePending = false"));
        assertTrue(presence.contains("case DISCOVERING:"));
        String initial = between(source, "private void acquireProcessGateAndConnect",
                "private void cancelWaitingGattOwner");
        assertTrue(initial.indexOf("candidate.connectionAttempt.started(") < initial.indexOf(".connectGatt("));
        String reassert = between(source, "private void reassertSameGatt", "private void closeGattOwner");
        assertTrue(reassert.indexOf("exact.connectionAttempt.started(") < reassert.indexOf(".gatt.connect()"));
        String silent = between(source, "private boolean recoverRegisteredSilentGatt",
                "private static GattRegistrationProbeV2.Result registeredClientIf");
        assertTrue(silent.indexOf("!currentConnectionAttemptExpired(current, token)")
                < silent.indexOf("registeredClientIf(exact.gatt)"));
        assertTrue(silent.contains("callbackProof ? null : registeredClientIf"));
    }

    @Test public void callbackReceiptAgeAndActualDecisionArePreserved() throws Exception {
        String source = source();
        String callback = between(source, "private void handleConnectionState", "private void handleServicesDiscovered");
        assertTrue(callback.contains("connectionAttempt.callback(status, receivedAt"));
        assertTrue(callback.contains("callbackPredatesAttempt(receivedAt)"));
        assertTrue(callback.contains("connectionTransitionDecision(retained)"));
        assertTrue(callback.indexOf("if (retained.accepted)") < callback.indexOf("AndroidCentralRoute.linkLost("));
        String decision = between(source, "private static String connectionTransitionDecision",
                "private boolean recoverRegisteredSilentGatt");
        assertTrue(decision.contains("transition.accepted"));
        assertTrue(decision.contains("BleRouteEffect.Type.CLOSE_GATT"));
        assertTrue(decision.contains("action = \"retire\""));
        assertFalse(decision.contains("getAddress()"));
    }

    @Test public void selectedBondAttributionNeverGuessesRotatedFacade() throws Exception {
        String source = source();
        String selected = between(source,
                "private void connectSelectedBond",
                "private void connectMatchedBootstrap");
        assertTrue(selected.contains("startRequest.selectedSystemBondAddress"));
        assertTrue(selected.contains("selectedBond.matches"));
        assertTrue(selected.contains("bondAttribution.begin("));

        String scan = between(source,
                "private void handleScanResult",
                "private final BluetoothGattCallback gattCallback");
        assertTrue(scan.contains("state.selectedSystemBondAddress"));
        assertTrue(scan.contains("state.helperInstallationId"));
        assertTrue(scan.contains("ROTATED_ADDRESS_BOOTSTRAP_UNPROVABLE"));
        assertTrue(scan.contains("ROTATED_ADDRESS_PUBLIC_IDENTITY_UNPROVABLE"));
        assertTrue(scan.contains("PEER_PROOF_REJECTED"));

        String proof = between(source,
                "private IphoneBlePeerProof decodePeerProof",
                "private void maybeCompleteTeardown");
        assertTrue(proof.contains("bondAttribution.complete("));
        assertTrue(proof.contains("owner.gatt != callbackGatt"));
        assertTrue(proof.contains("!owner.connected"));
        assertTrue(proof.contains("!ProcessGattRegistrationGateV2.owns(owner)"));
        assertTrue(proof.contains("selectedSystemBondMatchCount("));
        assertTrue(proof.contains("if (!attribution.proven)"));
        assertFalse(proof.contains("manager.getConnectedDevices("));
        assertTrue(source.contains("decodePeerProof(callbackGatt, value)"));
        assertTrue(proof.indexOf("owner.gatt != callbackGatt")
                < proof.indexOf("bondAttribution.complete("));
        assertTrue(proof.indexOf("!ProcessGattRegistrationGateV2.owns(owner)")
                < proof.indexOf("bondAttribution.complete("));
    }

    @Test public void controlOwnershipUsesIndicationsBeforeAncs() throws Exception {
        String source = source();
        String execute = between(source,
                "private void execute(BleRouteEffect effect)",
                "private void startBootstrapScan");
        assertTrue(execute.contains("case SUBSCRIBE_ROUTE_CONTROL:"));
        assertTrue(execute.contains(
                "IphoneBleProtocolV2.CONTROL_CHARACTERISTIC, true"));

        String inventory = between(source,
                "private IphoneGattInventoryV2 inventory",
                "private IphoneBlePeerProof decodePeerProof");
        assertTrue(inventory.contains("routeControl != null && writable(routeControl)"));
        assertTrue(inventory.contains("routeControl != null && indicatable(routeControl)"));
        assertFalse(inventory.contains("routeControl != null && notifiable(routeControl)"));
    }

    @Test public void telemetryUsesSerializedCccdExactCharacteristicAndSharedDecoder()
            throws Exception {
        String source = source();
        String execute = between(source,
                "private void execute(BleRouteEffect effect)",
                "private void startBootstrapScan");
        assertTrue(execute.contains("case SUBSCRIBE_TELEMETRY:"));
        assertTrue(execute.contains(
                "IphoneBleProtocolV2.TELEMETRY_CHARACTERISTIC, false"));

        String descriptor = between(source,
                "private void handleDescriptorWrite",
                "private void handleCharacteristicWrite");
        assertTrue(descriptor.contains("RawOperation.SUBSCRIBE_TELEMETRY"));
        assertTrue(descriptor.contains("pending.characteristic"));

        String changed = between(source,
                "private void handleTelemetryChanged",
                "private void handleInboundRoleControl");
        assertTrue(changed.contains("characteristic != telemetryCharacteristic"));
        assertTrue(changed.contains(
                "!exactSubscription.sameOwner(exactOwner.ownerToken)"));
        assertTrue(changed.contains(
                "AndroidCentralRoute.acceptsTelemetry(current, exactSubscription)"));
        assertTrue(changed.contains("IphoneTelemetryProtocolV2.decode(value)"));
        assertTrue(changed.contains("listener.onTelemetry(telemetry)"));

        String freeze = between(source, "@Override public void freezeIngress",
                "@Override public void transmitControl");
        assertTrue(freeze.contains("clearTelemetrySubscription()"));
        String reset = between(source, "case RESET_SESSION_STATE:", "case ARM_DEADLINE:");
        assertTrue(reset.contains("clearTelemetrySubscription()"));
    }

    @Test public void exactBatteryUsesStandardBasBelowAncsPriority() throws Exception {
        String source = source();
        assertTrue(source.contains(
                "UUID.fromString(\"0000180f-0000-1000-8000-00805f9b34fb\")"));
        assertTrue(source.contains(
                "UUID.fromString(\"00002a19-0000-1000-8000-00805f9b34fb\")"));
        assertTrue(source.contains(
                "UUID.fromString(\"00002bed-0000-1000-8000-00805f9b34fb\")"));

        String advance = between(source,
                "private void advanceStandardBatteryMonitoring",
                "private boolean startStandardBatteryRead");
        assertTrue(advance.contains("pendingGatt != null || !requestTimers.isEmpty()"));
        assertTrue(advance.contains("READ_BATTERY_STATUS"));
        assertTrue(advance.contains("READ_BATTERY_LEVEL"));
        assertTrue(advance.contains("SUBSCRIBE_BATTERY_STATUS"));
        assertTrue(advance.contains("SUBSCRIBE_BATTERY_LEVEL"));

        String accept = between(source,
                "private void acceptStandardBatteryValue",
                "private void beginHelperIdentityCommit");
        assertTrue(accept.contains("PhoneConnectorPolicy.decodeBatteryLevelStatusLevel(value)"));
        assertTrue(accept.contains("listener.onStandardBatteryPercentage(percentage, source)"));

        String read = between(source, "private void handleCharacteristicRead",
                "private void handleDescriptorWrite");
        assertTrue(read.contains("acceptStandardBatteryValue(characteristic, value)"));
        String changed = between(source, "private void handleCharacteristicChanged",
                "private void handleTelemetryChanged");
        assertTrue(changed.contains("acceptStandardBatteryValue(characteristic, value)"));
    }

    @Test public void adapterHasNoNameMatchBondMutationOrTopologyFallback()
            throws Exception {
        String source = source();
        assertFalse(source.contains("getName("));
        assertFalse(source.contains("setName("));
        assertFalse(source.contains("removeBond("));
        assertFalse(source.contains("ANDROID_PERIPHERAL_SERVICE"));
        assertTrue(source.contains("CACHE_REFRESH_FAILURE_THRESHOLD = 2"));
        assertTrue(source.contains("Build.VERSION.SDK_INT > Build.VERSION_CODES.P"));
        assertTrue(source.contains("owner.callbackObserved"));
        assertTrue(source.contains("gatt_cache_refresh guarded=true"));
    }

    @Test public void freezeStopsAcquisitionAndRestorationDrainAllocatesNoGattOwner()
            throws Exception {
        String source = source();
        String freeze = between(source, "@Override public void freezeIngress",
                "@Override public void transmitControl");
        assertTrue(freeze.contains("ingressFrozen = true"));
        assertTrue(freeze.contains("cancelAllTimers()"));
        assertTrue(freeze.contains("stopBootstrapScanForFreeze()"));
        assertTrue(freeze.contains("FROZEN_NO_REMOTE_OWNER"));
        assertFalse(freeze.contains("owner == null && !scanRunning"));

        String prepare = between(source, "@Override public void prepareRestorationDrain",
                "@Override public void freezeIngress");
        assertFalse(prepare.contains("connectGatt"));
        assertFalse(prepare.contains("startScan"));
        assertTrue(source.contains("source.equals(restorationOwner)"));
        assertFalse(source.contains("source == restorationOwner"));
    }

    @Test public void frozenServiceChangedCannotEraseInflightCloseWrite()
            throws Exception {
        String source = source();
        String changed = between(source, "private void handleCharacteristicChanged",
                "private void handleInboundRoleControl");
        int serviceChanged = changed.indexOf("if (SERVICE_CHANGED.equals(uuid))");
        int frozen = changed.indexOf("if (ingressFrozen) return;", serviceChanged);
        int clear = changed.indexOf("pendingGatt = null;", serviceChanged);
        assertTrue(serviceChanged >= 0 && frozen > serviceChanged && frozen < clear);

        String write = between(source, "private void handleCharacteristicWrite",
                "private void handleCharacteristicChanged");
        assertTrue(write.contains(
                "ingressFrozen && pending.type != RawOperation.WRITE_ROUTE_CONTROL"));
    }

    @Test public void duplicateCloseAndMatchingAckRemainAcceptedDuringStopping()
            throws Exception {
        String source = source();
        String inbound = between(source, "private void handleInboundRoleControl",
                "private boolean acceptsFrozenControl");
        assertTrue(inbound.contains("ingressFrozen && !acceptsFrozenControl(control)"));
        String gate = between(source, "private boolean acceptsFrozenControl",
                "private static boolean readable");
        assertTrue(gate.contains("lastInboundCloseRequest.sameTransaction(control)"));
        assertTrue(gate.contains("lastOutboundControl.sameTransaction(control)"));
    }

    @Test public void learnedHelperIdentityWaitsForBoundedDurableSessionGate()
            throws Exception {
        String source = source();
        String read = between(source, "private void handleCharacteristicRead",
                "private void handleDescriptorWrite");
        assertTrue(read.contains("beginHelperIdentityCommit("));

        String begin = between(source, "private void beginHelperIdentityCommit",
                "private void finishHelperIdentityCommit");
        assertTrue(begin.contains("cancelRouteTimer(token)"));
        assertTrue(begin.contains("offerHelperInstallationId("));
        assertTrue(begin.contains("main.postDelayed(gate.deadline, IDENTITY_COMMIT_TIMEOUT_MS)"));

        String finish = between(source, "private void finishHelperIdentityCommit",
                "private void cancelHelperIdentityCommit");
        assertTrue(finish.contains("listener != gate.sessionListener"));
        assertTrue(finish.contains("current.expected.equals(gate.token)"));
        assertTrue(finish.indexOf("if (accepted)") < finish.indexOf("apply(gate.acceptedTransition)"));
    }

    @Test public void publicGattRegistrationIsQuarantinedAcrossRuntimeRecreation()
            throws Exception {
        String source = source();
        String acquire = between(source, "private void acquireProcessGateAndConnect",
                "private void cancelWaitingGattOwner");
        assertTrue(acquire.indexOf("ProcessGattRegistrationGateV2.tryAcquire(candidate)")
                < acquire.indexOf("candidate.device.connectGatt("));
        assertTrue(acquire.contains("ProcessGattRegistrationGateV2.whenFree(candidate"));
        assertTrue(acquire.contains("ProcessGattRegistrationGateV2.release(candidate)"));

        String close = between(source, "private void closeGattOwner",
                "private void retireRegisteredGattOwner");
        assertTrue(close.contains("owner.closing = true"));
        assertTrue(close.contains("OWNER_UNPROVABLE retained"));
        assertFalse(close.substring(close.indexOf("OWNER_UNPROVABLE retained"))
                .contains("owner = null"));

        String terminal = between(source, "private void finishGattClose",
                "private void failPendingRouteControl");
        assertTrue(terminal.contains("ProcessGattRegistrationGateV2.release(closing)"));

        String prepare = between(source, "@Override public void prepareRestorationDrain",
                "private void completeRestorationPrepared");
        assertTrue(prepare.contains("ProcessGattRegistrationGateV2.whenFreeForDrain("));
        String complete = between(source, "private void completeRestorationPrepared",
                "@Override public void freezeIngress");
        assertTrue(complete.contains(
                "ProcessGattRegistrationGateV2.ownsDrainReservation("));

        String teardown = between(source, "private void maybeCompleteTeardown",
                "private void cancelAllTimers");
        assertTrue(teardown.contains(
                "ProcessGattRegistrationGateV2.ownsDrainReservation("));
        assertTrue(teardown.contains("processGateDrainRetained = true"));
        assertTrue(teardown.contains(
                "ProcessGattRegistrationGateV2.releaseDrainReservation("));
        assertTrue(source.contains("ProcessGattRegistrationGateV2.radioReset()"));
    }

    private static String source() throws Exception {
        return new String(Files.readAllBytes(SOURCE), StandardCharsets.UTF_8);
    }

    private static String between(String value, String start, String end) {
        int from = value.indexOf(start);
        int to = value.indexOf(end, from + start.length());
        if (from < 0 || to < 0) {
            throw new AssertionError("missing source markers: " + start + " / " + end);
        }
        return value.substring(from, to);
    }

    private static int count(String value, String needle) {
        int count = 0;
        int at = 0;
        while ((at = value.indexOf(needle, at)) >= 0) {
            count++;
            at += needle.length();
        }
        return count;
    }

    @Test public void exactEnrollmentRecoveryUpdatesBothInMemorySlotsOnlyAfterCommit() throws Exception {
        String read = between(source(), "private void handleCharacteristicRead(",
                "private void handleDescriptorWrite(");
        assertFalse(read.contains("preferences.phoneBleV2PendingEnrollmentRecord()"));
        assertFalse(read.contains("preferences.clearPhoneBleV2PendingEnrollmentRecord()"));
        int verified = read.indexOf("transition.state.phase != AndroidCentralRoute.Phase.SUBSCRIBING_ROUTE_CONTROL");
        assertTrue(verified > 0 && verified < read.indexOf("preferences.promoteExactPhoneEnrollment("));
        assertTrue(read.contains("preferences.revertPhoneBleV2EnrollmentCommit("));
        String install = "installEnrollmentRecords(new EnrollmentRecords(null, enrollmentRecord, \"\"))";
        assertEquals(2, count(read, install));
        assertTrue(read.indexOf(install) > read.indexOf("preferences.promoteExactPhoneEnrollment("));
        assertTrue(read.lastIndexOf(install) > read.indexOf("preferences.revertPhoneBleV2EnrollmentCommit("));
        assertTrue(read.contains("pendingEnrollmentRecord.encode(), activeEnrollmentRecord.encode()"));
    }

    @Test public void onlyAnExactRoutineHelloWriteRefusalGetsPublicationBackoff() throws Exception {
        String source = source();
        String write = between(source, "private void handleCharacteristicWrite(",
                "private void handleCharacteristicChanged(");
        int status = write.indexOf("status == BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED");
        assertTrue(status > write.indexOf("routineStage == RoutineStage.HELLO_WRITE"));
        assertTrue(status < write.indexOf("routineStage == RoutineStage.CONFIRM_WRITE"));
        assertTrue(write.contains("deferHelper(routineRouteToken, AndroidCentralRoute.HelperBlock.HELLO_REJECTED)"));
        int status242 = write.indexOf("status == 242");
        assertTrue(status242 > write.indexOf("routineStage == RoutineStage.HELLO_WRITE"));
        assertTrue(status242 < write.indexOf("routineStage == RoutineStage.CONFIRM_WRITE"));
        assertEquals(status242, write.lastIndexOf("status == 242"));
        assertTrue(write.contains("deferHelper(routineRouteToken, AndroidCentralRoute.HelperBlock.HELLO_STATUS_242)"));
        assertTrue(source.contains("stage=routine_hello_write, status=242, cause=unknown"));
        String check = between(source, "private boolean currentRoutineCallback(",
                "private void handleCharacteristicRead(");
        assertTrue(check.contains("receivedSlot == pendingGatt"));
        assertTrue(check.contains("owner.gatt == callbackGatt"));
        assertTrue(check.contains("routineCharacteristic == characteristic"));
        assertTrue(check.contains("routineRouteToken.equals(state.expected)"));
        assertTrue(source.contains("HelperServiceInventory.uniqueHelper(owner.gatt)"));
        assertTrue(source.contains("helpers.count > 1"));
    }
}
