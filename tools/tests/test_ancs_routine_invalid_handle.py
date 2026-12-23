"""Replay Android C4 callbacks, route, process lease and cache policy without an Android radio."""
import re
import subprocess
import tempfile
import unittest
from pathlib import Path

from test_map_visibility_recovery import JAVA, ROOT, method


class InvalidRoutineHandleTest(unittest.TestCase):
    def test_stale_completed_and_repeated_c4_callbacks(self):
        source = (JAVA / "phone/transport/v2/android/AndroidCentralTransportV2.java").read_text()
        bodies = [method(source, sig) for sig in (
            "private enum RawOperation", "private enum RoutineStage",
            "private static final class PendingGattOperation",
            "private boolean readyForGattOperation(", "private boolean owns(",
            "private boolean currentEpoch(", "private static boolean isRoutineC4(",
            "private boolean currentRoutineCallback(", "private boolean recoverRoutineInvalidHandle(",
            "private void resetRoutineExchange(", "private void resetRoutineConnectionState(",
            "private void advanceRoutineStage(", "private void discoverServices(", "private void deferHelper(",
            "private void noteServiceInventory(", "private void noteCacheSensitiveFailure(",
            "private void maybeRefreshGattCache(")]
        bodies.append(re.search(r"private static final int CACHE_REFRESH_FAILURE_THRESHOLD = \d+;", source)[0])
        # Compile the real top-level C4 paths. A fall-through to a non-C4 path fails.
        for start, stop in (("private void handleCharacteristicRead(", "noteCacheSensitiveFailure("),
                            ("private void handleCharacteristicWrite(", "&& characteristic == carRemoteCharacteristic"),
                            ("private void handleDescriptorWrite(", "reportPlatformDiagnostic(")):
            part = method(source, start)
            end = part.index(stop)
            if "Write(" in start and "Characteristic" in start:
                end = part.rindex("if (owner != null", 0, end)
            bodies.append(part[:end] + 'throw new AssertionError("unexpected fall-through");}')
        reset = source[source.index("case RESET_SESSION_STATE:"):].split("case ARM_DEADLINE:")[0]
        java = REPLAY.replace("/* METHODS */", "\n".join(bodies)).replace("/* RESET */", reset)
        with tempfile.TemporaryDirectory() as temp:
            harness = Path(temp) / "InvalidHandleReplay.java"
            harness.write_text(java)
            subprocess.run(["javac", "-encoding", "UTF-8", "-sourcepath", str(ROOT / "app/src/main/java"),
                            "-d", temp, str(harness)], check=True)
            subprocess.run(["java", "-ea", "-cp", temp,
                            "dezz.status.widget.phone.transport.v2.android.InvalidHandleReplay"], check=True)


REPLAY = r"""
package dezz.status.widget.phone.transport.v2.android;
import java.util.*;
import dezz.status.widget.phone.transport.v2.*;

public class InvalidHandleReplay {
    static class SystemClock { static long elapsedRealtime() { return 1; } }
    static class Build {
        static class VERSION { static int SDK_INT=28; }
        static class VERSION_CODES { static final int P=28; }
    }
    static class ControlTransmit {}
    static class ControlCompletion {}
    static class BluetoothGattDescriptor {}
    static class BluetoothGattCharacteristic {
        boolean proof;
        UUID getUuid(){ return proof ? IphoneBleProtocolV2.PEER_PROOF_CHARACTERISTIC
                                     : IphoneBleProtocolV2.ENROLLMENT_CHARACTERISTIC; }
    }
    public static class BluetoothGatt {
        static final int GATT_SUCCESS=0, GATT_REQUEST_NOT_SUPPORTED=6;
        int refreshes, discoveries;
        boolean requestMtu(int unused){throw new AssertionError("MTU already negotiated");}
        boolean discoverServices(){discoveries++; return true;}
        public boolean refresh(){refreshes++; return true;}
    }
    static class GattOwner {
        BluetoothGatt gatt=new BluetoothGatt();
        BleRouteToken ownerToken;
        boolean registrationProven=true,connected=true,closing,cacheRefreshRequested;
        int routineInvalidHandles;
    }
    static class Session {
        boolean destroyed;
        void destroy(){destroyed=true;}
    }
    GattOwner owner=new GattOwner();
    AndroidCentralRoute.State state;
    boolean closed,ingressFrozen,radioResetProven,routineMtuReady=true;
    boolean enrollmentRecordPending,clearStalePendingAfterActiveProof;
    int ROUTINE_REQUESTED_MTU=100,cacheSensitiveFailures,closures,decisions;
    PendingGattOperation pendingGatt;
    RoutineStage routineStage;
    BleRouteToken routineRouteToken,pendingMtuDiscoveryToken;
    BluetoothGattCharacteristic routineCharacteristic;
    Session routineSession;
    Object routineHello,routineConfirm,enrollmentRecord,pendingEnrollmentRecord;
    final Object activeEnrollmentRecord=new Object();
    IphoneBleMode mode(){return IphoneBleMode.ANDROID_CENTRAL;}
    void clearTelemetrySubscription(){}
    void clearCarRemoteChannel(){}
    void closeAncsSession(){}
    void diagnosticDecision(String a,String b,String c){decisions++;}
    void reportPlatformDiagnostic(BleRouteToken t,String d){}
    void traceLifecycle(String e,String d){
        if ("routine_invalid_handle".equals(e)) {
            assert d.contains("stage="+routineStage) && d.contains("status=1");
            assert !d.contains(state.selectedSystemBondAddress);
        }
    }
    void handleRoutineProofRead(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] v,int s){throw new AssertionError();}
    void handleRoutineAckRead(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] v,int s){throw new AssertionError();}
    boolean readRoutineC4(BluetoothGattCharacteristic c){throw new AssertionError();}
    void postServices(BleRouteToken t,Object o){throw new AssertionError();}
    void failRoutineTransport(String detail){throw new AssertionError(detail);}
    long deadline;
    boolean hello133;
    void apply(BleRouteTransition<AndroidCentralRoute.State> transition) {
        state=transition.state;
        for (BleRouteEffect effect:transition.effects) switch(effect.type) {
            /* RESET */
            case DISCOVER_SERVICES: discoverServices(effect.token); break;
            case CLOSE_GATT:
                closures++;
                if (hello133) { assert !owner.cacheRefreshRequested; break; }
                assert owner.cacheRefreshRequested;
                noteCacheSensitiveFailure(owner,133,"connection");
                maybeRefreshGattCache(owner);
                break;
            case ARM_DEADLINE: deadline=effect.delayMillis; break;
            case CANCEL_DEADLINE: case REPORT_ERROR: break;
            default: throw new AssertionError(effect.type);
        }
    }

    /* METHODS */

    InvalidHandleReplay() {
        state=AndroidCentralRoute.start(new IphoneTransportStartRequest(
            new BleRouteEpoch(25,1),"11:22:33:44:55:66","",true,0,
            IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY)).state;
        state=AndroidCentralRoute.startupQuietElapsed(state,state.expected,true).state;
        owner.ownerToken=state.expected;
        state=AndroidCentralRoute.connected(state,state.expected,true).state;
    }

    void begin(RoutineStage stage) {
        IphoneGattInventoryV2 full=new IphoneGattInventoryV2(
                true,true,true,true,true,true,true,true,true,false);
        noteServiceInventory(owner,0,full);
        state=AndroidCentralRoute.servicesDiscovered(state,state.expected,full).state;
        assert state.phase==AndroidCentralRoute.Phase.VERIFYING_PEER;
        routineRouteToken=state.expected;
        routineCharacteristic=new BluetoothGattCharacteristic();
        routineHello=new Object(); routineConfirm=new Object();
        enrollmentRecord=activeEnrollmentRecord;
        pendingGatt=new PendingGattOperation(RawOperation.READ_PEER_PROOF,routineRouteToken,
            null,new BluetoothGattCharacteristic(),null);
        pendingGatt.characteristic.proof=true;
        routineStage=stage; routineSession=new Session();
    }
    void fail(RoutineStage stage, BluetoothGatt gatt, BluetoothGattCharacteristic c, PendingGattOperation slot) {
        if(stage==RoutineStage.HELLO_WRITE || stage==RoutineStage.CONFIRM_WRITE)
            handleCharacteristicWrite(gatt,c,1,slot,0L);
        else handleCharacteristicRead(gatt,c,null,1,slot);
    }
    BluetoothGattCharacteristic attribute(){
        return routineStage==RoutineStage.PROVEN ? pendingGatt.characteristic : routineCharacteristic;
    }
    void run(RoutineStage first, RoutineStage second) {
        begin(first);
        BluetoothGatt g=owner.gatt;
        BluetoothGattCharacteristic c=attribute();
        Session secret=routineSession;
        PendingGattOperation original=pendingGatt;
        fail(first,g,c,original); // No process lease yet.
        assert ProcessGattRegistrationGateV2.tryAcquire(owner);
        try {
            fail(first,new BluetoothGatt(),c,original);
            fail(first,g,new BluetoothGattCharacteristic(),original);
            owner.closing=true; fail(first,g,c,original); owner.closing=false;
            ingressFrozen=true; fail(first,g,c,original); ingressFrozen=false;
            owner.registrationProven=false; fail(first,g,c,original); owner.registrationProven=true;
            radioResetProven=true; fail(first,g,c,original); radioResetProven=false;
            assert decisions==7 && pendingGatt==original && owner.routineInvalidHandles==0;
            if(first!=RoutineStage.PROVEN) {
                handleCharacteristicRead(g,original.characteristic,null,1,original);
                assert pendingGatt==original && owner.routineInvalidHandles==0;
            }
            fail(first,g,c,original);
            assert g.discoveries==1 && closures==0 && g.refreshes==0 && !owner.cacheRefreshRequested;
            assert routineMtuReady && secret.destroyed && enrollmentRecord==activeEnrollmentRecord;
            assert routineHello==null && routineConfirm==null && routineRouteToken==null;
            assert pendingGatt.type==RawOperation.DISCOVER && pendingGatt.routeToken.equals(state.expected);
            assert state.invalidHandleRediscoveries==1 && !state.notificationsReady();
            begin(second);
            fail(first,g,c,original);
            fail(second,g,attribute(),original);
            assert owner.routineInvalidHandles==1 && closures==0;
            fail(second,g,attribute(),pendingGatt);
            maybeRefreshGattCache(owner); // Simulated retry of close() after an exception.
            assert !owner.cacheRefreshRequested && g.refreshes==1 && closures==1 && g.discoveries==1;
            assert state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING && !state.notificationsReady();
        } finally {
            ProcessGattRegistrationGateV2.release(owner);
        }
    }
    void completedHello133(boolean disconnect) {
        hello133=true;
        begin(RoutineStage.HELLO_WRITE);
        BluetoothGatt g=owner.gatt;
        BluetoothGattCharacteristic c=attribute();
        PendingGattOperation initial=pendingGatt;
        Session first=routineSession;
        handleCharacteristicWrite(g,c,133,initial,0L);
        assert pendingGatt==initial; // No lease.
        assert ProcessGattRegistrationGateV2.tryAcquire(owner);
        try {
            owner.registrationProven=false;
            handleCharacteristicWrite(g,c,133,initial,0L);
            owner.registrationProven=true;
            handleCharacteristicWrite(new BluetoothGatt(),c,133,initial,0L);
            handleCharacteristicWrite(g,new BluetoothGattCharacteristic(),133,initial,0L);
            radioResetProven=true;
            handleCharacteristicWrite(g,c,133,initial,0L);
            radioResetProven=false;
            assert pendingGatt==initial && !first.destroyed;
            handleCharacteristicWrite(g,c,133,initial,0L);
            assert first.destroyed && routineSession==null && pendingGatt==null;
            assert state.phase==AndroidCentralRoute.Phase.WAIT_HELPER_PUBLICATION;
            assert deadline==2000 && !state.notificationsReady() && !state.helperServiceMissing();
            assert closures==0 && owner.routineInvalidHandles==0 && !owner.cacheRefreshRequested;
            assert routineMtuReady && enrollmentRecord==activeEnrollmentRecord;
            BleRouteToken timer=state.expected;
            assert !AndroidCentralRoute.manualPublicationCheck(state,timer).accepted;
            if(disconnect) {
                apply(AndroidCentralRoute.linkLost(state,owner.ownerToken,"status=22"));
                assert !AndroidCentralRoute.deadline(state,timer).accepted && g.discoveries==0;
            } else {
                apply(AndroidCentralRoute.deadline(state,timer));
                assert g.discoveries==1 && state.phase==AndroidCentralRoute.Phase.DISCOVERING;
                begin(RoutineStage.HELLO_WRITE);
                handleCharacteristicWrite(g,c,133,initial,0L);
                assert state.phase==AndroidCentralRoute.Phase.VERIFYING_PEER;
                handleCharacteristicWrite(g,attribute(),133,pendingGatt,0L);
            }
            assert state.phase==AndroidCentralRoute.Phase.RETRY_DRAINING;
            assert !state.notificationsReady() && closures==1 && g.refreshes==0;
        } finally { ProcessGattRegistrationGateV2.release(owner); }
    }

    public static void main(String[] args){
        new InvalidHandleReplay().completedHello133(true);
        new InvalidHandleReplay().completedHello133(false);
        RoutineStage[] stages={RoutineStage.HELLO_WRITE,RoutineStage.PROOF_READ,
            RoutineStage.CONFIRM_WRITE,RoutineStage.ACK_READ,RoutineStage.PROVEN};
        for(RoutineStage a:stages) for(RoutineStage b:stages) new InvalidHandleReplay().run(a,b);
        InvalidHandleReplay t=new InvalidHandleReplay();
        BluetoothGattDescriptor descriptor=new BluetoothGattDescriptor();
        PendingGattOperation old=new PendingGattOperation(RawOperation.SUBSCRIBE_SERVICE_CHANGED,
            t.state.expected,null,null,descriptor);
        t.pendingGatt=new PendingGattOperation(RawOperation.SUBSCRIBE_SERVICE_CHANGED,
            t.state.expected,null,null,descriptor);
        t.handleDescriptorWrite(t.owner.gatt,descriptor,1,old);
        assert t.decisions==1 && t.pendingGatt!=null;
    }
}
"""
