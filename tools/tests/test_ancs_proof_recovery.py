"""Replay actual Android C4 proof and response association with the project's test vector."""
import json
import subprocess
import tempfile
import unittest
from pathlib import Path

from test_map_visibility_recovery import ROOT, JAVA, method


class ProofRecoveryTest(unittest.TestCase):
    def test_previous_step_cannot_complete_the_next_and_trust_is_preserved(self):
        package = "dezz.status.widget.phone.transport.v2.android"
        source = (JAVA / "phone/transport/v2/android/AndroidCentralTransportV2.java").read_text()
        settings = (JAVA / "PhoneConnectorSettingsActivity.java").read_text()
        for step in ["PROOF_READ", "CONFIRM_WRITE", "ACK_READ", "PROVEN"]:
            self.assertEqual(source.count("advanceRoutineStage(RoutineStage." + step + ");"), 1)
        bodies = [method(source, signature) for signature in [
            "private enum RawOperation", "private enum RoutineStage",
            "private static final class PendingGattOperation",
            "private static boolean samePublicAddress(", "private void handleRoutineProofRead(",
            "private IphoneLeEnrollmentProtocolV2.RoutineSession verifyRoutineProofForRecord(",
            "private void failRoutine(String detail)", "private boolean currentRoutineCallback(",
            "private void advanceRoutineStage(",
        ]]
        bodies.append(method(settings, "private int bindingSummaryResource("))
        replay = REPLAY.replace("/* PRODUCTION */", "\n".join(bodies))
        fixture = json.loads((ROOT / "ios/KX11-iPhone-ANCS-Helper-v76-personal/enrollment_v1_vectors.json").read_text())
        for key in ["android_installation_uuid", "helper_installation_uuid", "long_term_key_hex",
                    "routine_hello_hex", "routine_proof_hex", "routine_confirm_hex", "routine_ack_hex"]:
            replay = replay.replace("#" + key + "#", fixture[key])
        with tempfile.TemporaryDirectory() as temp:
            runner = Path(temp) / "ProofReplay.java"
            runner.write_text(replay)
            subprocess.run(["javac", "-encoding", "UTF-8", "-sourcepath", str(ROOT / "app/src/main/java"),
                            "-d", temp, str(runner)], check=True)
            subprocess.run(["java", "-ea", "-cp", temp, package + ".ProofReplay"], check=True)


REPLAY = r"""
package dezz.status.widget.phone.transport.v2.android;
import java.util.*;
import java.security.GeneralSecurityException;
import dezz.status.widget.phone.transport.v2.*;

public class ProofReplay {
    static final String PHONE = "11:22:33:44:55:66", LOCATOR = "22:33:44:55:66:77";
    static final UUID ANDROID = UUID.fromString("#android_installation_uuid#");
    static final UUID HELPER = UUID.fromString("#helper_installation_uuid#");
    static byte[] bytes(String text) {
        byte[] data = new byte[text.length()/2];
        for (int i=0; i<data.length; i++) data[i] = (byte)Integer.parseInt(text.substring(i*2,i*2+2),16);
        return data;
    }
    static IphoneLeEnrollmentRecordV2 record(UUID helper, boolean matching) {
        byte[] key = bytes("#long_term_key_hex#");
        if (!matching) Arrays.fill(key, (byte) 1);
        return new IphoneLeEnrollmentRecordV2(PHONE,LOCATOR,helper,ANDROID,key,1L);
    }
    static class SystemClock { static long elapsedRealtime() { return 1; } }
    static class ControlTransmit {}
    static class ControlCompletion {}
    static class AncsRequestTokenV2 {}
    static class BluetoothGattDescriptor {}
    static class BluetoothGattCharacteristic {}
    static class BluetoothGatt { static final int GATT_SUCCESS=0; }
    static class Device { String address=LOCATOR; String getAddress(){return address;} }
    static class BleRouteToken {}
    static class Owner { Device device=new Device(); BluetoothGatt gatt=new BluetoothGatt(); boolean closing; }
    static class AndroidCentralRoute {
        enum Phase { VERIFYING_PEER, READY }
        Phase phase=Phase.VERIFYING_PEER;
        BleRouteToken expected=new BleRouteToken();
    }
    Owner owner=new Owner();
    AndroidCentralRoute state=new AndroidCentralRoute();
    BleRouteToken routineRouteToken=state.expected;
    BluetoothGattCharacteristic routineCharacteristic=new BluetoothGattCharacteristic();
    BluetoothGattCharacteristic encryptedH=new BluetoothGattCharacteristic();
    PendingGattOperation pendingGatt=new PendingGattOperation(RawOperation.READ_PEER_PROOF,
        routineRouteToken,null,encryptedH,null);
    RoutineStage routineStage=RoutineStage.HELLO_WRITE;
    boolean readyForGattOperation(BleRouteToken t){ return t==state.expected; }
    IphoneLeEnrollmentRecordV2 activeEnrollmentRecord=record(HELPER,true), pendingEnrollmentRecord;
    IphoneLeEnrollmentRecordV2 enrollmentRecord=activeEnrollmentRecord;
    boolean enrollmentRecordPending,clearStalePendingAfterActiveProof;
    byte[] routineHello=bytes("#routine_hello_hex#"), routineConfirm;
    IphoneLeEnrollmentProtocolV2.RoutineSession routineSession;
    boolean current(PendingGattOperation slot){
        return currentRoutineCallback(owner.gatt,routineCharacteristic,slot);
    }
    int writes,failures;
    String reason="";
    void reportPlatformDiagnostic(BleRouteToken t,String info) {
        assert !info.contains(PHONE) && !info.contains(LOCATOR) && !info.contains(HELPER.toString());
    }
    boolean writeRoutineC4(BluetoothGattCharacteristic c, byte[] packet) {
        writes++;
        assert c==routineCharacteristic && Arrays.equals(packet,bytes("#routine_confirm_hex#"));
        return true;
    }
    void resetRoutineExchange(){routineStage=RoutineStage.NONE;}
    void failEnrolledRoute(BleRouteToken token, IphoneTransportErrorV2.Kind kind, String detail) {
        assert token==state.expected && kind==IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED;
        assert detail.contains("manual check required");
        reason=detail;
        failures++;
    }
    void failRoutineTransport(String detail) {throw new AssertionError(detail);}
    void proof() {
        handleRoutineProofRead(owner.gatt,routineCharacteristic,bytes("#routine_proof_hex#"),0);
    }
    static class R {
        static class string {
            static final int phone_le_enrollment_not_configured=1,phone_diag_ancs_storage_unavailable=2,
              phone_binding_other_owner=3,phone_le_enrollment_pending=4,phone_binding_saved=5;
        }
    }
    static class Prefs {
        String active,pending,android=ANDROID.toString();
        boolean hasPhoneBleV2PendingEnrollmentRecord(){return pending!=null;}
        boolean hasPhoneBleV2EnrollmentRecord(){return active!=null;}
        String phoneBleV2PendingEnrollmentRecord(){return pending;}
        String phoneBleV2EnrollmentRecord(){return active;}
        String phoneBleV2AndroidInstallationId(){return android;}
    }
    Prefs preferences=new Prefs();

    /* PRODUCTION */

    public static void main(String[] args) throws Exception {
        for(int mode=0;mode<3;mode++) {
            ProofReplay t=new ProofReplay();
            if(mode!=0) t.pendingEnrollmentRecord=record(HELPER,mode==1);
            PendingGattOperation hello=t.pendingGatt;
            assert t.current(hello);
            t.advanceRoutineStage(RoutineStage.PROOF_READ);
            PendingGattOperation proof=t.pendingGatt;
            assert !t.current(hello)&&t.current(proof);
            t.proof();
            PendingGattOperation confirm=t.pendingGatt;
            assert t.writes==1&&t.failures==0&&t.current(confirm)&&!t.current(hello)&&!t.current(proof);
            assert t.routineStage==RoutineStage.CONFIRM_WRITE;
            assert t.enrollmentRecordPending==(mode==1);
            assert t.clearStalePendingAfterActiveProof==(mode==2);
            t.advanceRoutineStage(RoutineStage.ACK_READ);
            PendingGattOperation ack=t.pendingGatt;
            assert !t.current(hello)&&!t.current(proof)&&!t.current(confirm)&&t.current(ack);
            t.owner.closing=true;
            assert !t.current(ack);
            t.owner.closing=false;
            assert !t.currentRoutineCallback(new BluetoothGatt(),t.routineCharacteristic,ack);
            assert t.routineSession.verifyAck(t.routineConfirm,bytes("#routine_ack_hex#"));
            t.advanceRoutineStage(RoutineStage.PROVEN);
            assert !t.current(ack)&&t.pendingGatt.characteristic==t.encryptedH;
        }
        for(int mode=0;mode<4;mode++) {
            ProofReplay t=new ProofReplay();
            if(mode==0) t.activeEnrollmentRecord=record(HELPER,false);
            if(mode==1) t.pendingEnrollmentRecord=record(UUID.randomUUID(),false);
            if(mode==2) t.owner.device.address=PHONE;
            if(mode==3) t.activeEnrollmentRecord=record(UUID.randomUUID(),true);
            t.enrollmentRecord=t.pendingEnrollmentRecord!=null?t.pendingEnrollmentRecord:t.activeEnrollmentRecord;
            t.advanceRoutineStage(RoutineStage.PROOF_READ);
            t.proof();
            assert t.writes==0&&t.failures==1&&t.pendingGatt==null&&t.routineSession==null;
            assert t.reason.contains(new String[]{"proof_not_verified","previous_helper_claim_during_replacement",
                "locator_mismatch","other_helper_claim"}[mode]);
        }
        ProofReplay t=new ProofReplay();
        assert t.bindingSummaryResource(PHONE)==1;
        t.preferences.active=record(HELPER,true).encode();
        assert t.bindingSummaryResource(PHONE)==5;
        assert t.bindingSummaryResource(LOCATOR)==3;
        t.preferences.pending="";
        assert t.bindingSummaryResource(PHONE)==2;
        t.preferences.pending=record(HELPER,true).encode();
        assert t.bindingSummaryResource(PHONE)==4;
        t.preferences.android=UUID.randomUUID().toString();
        assert t.bindingSummaryResource(PHONE)==3;
    }
}
"""
