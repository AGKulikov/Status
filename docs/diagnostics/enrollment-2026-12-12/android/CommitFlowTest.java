/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import android.app.Application;
import android.bluetooth.*;
import android.content.Context;
import dezz.status.widget.Preferences;
import dezz.status.widget.phone.transport.v2.*;
import java.math.BigInteger;
import java.nio.file.*;
import java.security.*;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECPrivateKeySpec;
import java.util.*;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static dezz.status.widget.phone.transport.v2.android.AndroidIphoneLeEnrollmentV2.*;
import static dezz.status.widget.phone.transport.v2.android.RegistrationAudit.*;
import static dezz.status.widget.phone.transport.v2.IphoneLeEnrollmentProtocolV2.*;
import static org.junit.Assert.*;

/** Real Android enrollment state machine with fake transport, public interop fixture and in-memory storage. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,manifest=Config.NONE,
        shadows={CommitFlowTest.Phone.class,RegistrationAudit.GattShadow.class})
@LooperMode(LooperMode.Mode.PAUSED)
public class CommitFlowTest {
    private final RegistrationAudit env = new RegistrationAudit();
    private AndroidIphoneLeEnrollmentV2 client;
    private JSONObject fixture;
    private Memory store;
    private UUID helper, android;
    private static boolean bonded;
    private boolean routine;

    @Implements(BluetoothDevice.class)
    public static class Phone {
        @RealObject BluetoothDevice real;
        @Implementation public int getType() {return real.getAddress().endsWith("A1") ? 1 : 2;}
        @Implementation public int getBondState() {return getType()==1 || bonded ? 12 : 10;}
        @Implementation public boolean createBond() {bonds++; return true;}
        @Implementation public BluetoothGatt connectGatt(Context c, boolean auto, BluetoothGattCallback cb, int tr) {
            connects++; selected=real; return gatt;
        }
    }

    private static final class Memory extends Preferences {
        String active="", pending="";
        boolean writable=true;
        Memory(Context c){super(c);}
        @Override public String phoneBleV2EnrollmentRecord(){return active;}
        @Override public String phoneBleV2PendingEnrollmentRecord(){return pending;}
        @Override public boolean beginPhoneBleV2EnrollmentCommit(String value){
            if (!writable) return false;
            pending=value;
            return true;
        }
        @Override public boolean completePhoneBleV2EnrollmentCommit(String value){
            if (!writable || pending.isEmpty() || !pending.equals(value)) return false;
            active=value;
            pending="";
            return true;
        }
        @Override public boolean clearPhoneBleV2PendingEnrollmentRecord(){pending=""; return true;}
    }

    private byte[] vec(String name) {
        return HexFormat.of().parseHex(fixture.optString(name+"_hex"));
    }
    private void frame(String name) {assertTrue(name,Arrays.equals(vec(name),last));}
    private void ackWrite(){client.handleCharacteristicWrite(gatt,env.c4,0);}
    private void reply(String name){client.handleCharacteristicRead(gatt,env.c4,vec(name),0);}
    private void proof(UUID id){
        client.handleCharacteristicRead(gatt,env.h,
            IphoneBleControlProtocolV2.encodePeerProof(IphoneBleMode.ANDROID_CENTRAL,id,true,true),0);
    }

    @Before public void init() throws Exception {
        env.setup();
        bonded=false;
        fixture=new JSONObject(Files.readString(Path.of(System.getProperty("fixture"))));
        helper=UUID.fromString(fixture.getString("helper_installation_uuid"));
        android=UUID.fromString(fixture.getString("android_installation_uuid"));
        store=new Memory(env.context);
        client=env.e=new AndroidIphoneLeEnrollmentV2(env.context,store,
            address -> hfp && address.equals(env.active),s->{},new SecureRandom(){
                @Override public void nextBytes(byte[] b) {
                    if(!routine){super.nextBytes(b);return;}
                    byte[] nonce=vec("routine_android_nonce");
                    assertEquals(nonce.length,b.length);
                    System.arraycopy(nonce,0,b,0,b.length);
                }
            });
        client.start(env.active,android);
        idle(1);
        env.ad(env.a,true,0);
        idle(2001);
        env.phase(Phase.CONNECTING);
        client.handleConnectionState(gatt,0,2);
        client.handleMtuChanged(gatt,103,0);
        client.handleServicesDiscovered(gatt,0);
        env.phase(Phase.SENDING_HELLO);
        // Substitute only the initial random transcript to replay the existing cross-platform vector.
        ECPublicKey pub=(ECPublicKey)decodeUncompressedP256(vec("android_public_x963"));
        PrivateKey key=KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(
                new BigInteger(1,vec("android_private_scalar")),pub.getParams()));
        byte[] hello=encodeEnrollmentHello(android,vec("android_nonce"),pub);
        assertTrue(Arrays.equals(hello,vec("enrollment_hello")));
        put(client,"ephemeral",new KeyPair(pub,key));
        put(client,"hello",hello);
        ackWrite();
        reply("enrollment_response");
        env.phase(Phase.WAITING_FOR_SAS_CONFIRMATION);
        assertTrue(fixture.getString("sas_8_digits").equals(client.snapshot().sas));
        assertEquals(0,bonds);
    }
    @After public void cleanup(){env.cleanup();}

    private void confirmed(){
        client.confirmMatchingSas(true);
        idle(1);
        frame("enrollment_confirm");
        ackWrite();
        env.phase(Phase.WAITING_FOR_HELPER_SAS_CONFIRMATION);
        reply("enrollment_waiting_sas");
        int before=reads;
        idle(401);
        assertEquals(before+1,reads);
        assertEquals(0,bonds);
        assertTrue(store.pending.isEmpty());
        reply("enrollment_pre_auth_ack");
        env.phase(Phase.READING_ENCRYPTED_H);
    }
    private void newBond(){
        client.handleCharacteristicRead(gatt,env.h,null,5);
        env.phase(Phase.WAITING_FOR_BOND);
        assertEquals(1,bonds);
        assertTrue(store.pending.isEmpty());
        bonded=true;
        Shadows.shadowOf(BluetoothAdapter.getDefaultAdapter()).setBondedDevices(Set.of(env.classic,env.a));
        client.handleBondEvent(env.a,BluetoothDevice.BOND_BONDED);
        env.phase(Phase.READING_ENCRYPTED_H);
    }
    private void stage(){
        confirmed();
        newBond();
        proof(helper);
        env.phase(Phase.SENDING_FINAL_COMMIT);
        frame("enrollment_commit");
        assertFalse(store.pending.isEmpty());
    }
    private void verifyPending(){
        stage();
        ackWrite();
        routine=true;
        reply("enrollment_commit_ack");
        frame("routine_hello");
        ackWrite();
        reply("routine_proof");
        frame("routine_confirm");
        ackWrite();
        reply("routine_ack");
        env.phase(Phase.READING_PENDING_ROUTINE_H);
        assertTrue(store.active.isEmpty() && !store.pending.isEmpty());
    }
    private String record(String classic) {
        return new IphoneLeEnrollmentRecordV2(classic,env.a.getAddress(),helper,android,
                vec("long_term_key"),1).encode();
    }

    @Test public void twoSasConfirmationsAndTwoMatchingHRequired(){
        verifyPending();
        proof(helper);
        env.phase(Phase.SUCCEEDED);
        IphoneLeEnrollmentRecordV2 r=IphoneLeEnrollmentRecordV2.parse(store.active);
        assertNotNull(r);
        assertEquals(env.a.getAddress(),r.leIdentityAddress);
        assertEquals(env.active,r.selectedClassicAddress);
        assertEquals(helper,r.helperInstallationId);
        assertEquals(android,r.androidInstallationId);
        assertTrue(store.pending.isEmpty());
    }
    @Test public void oldClassicCannotBeReplacedByAnotherPhoneEvenAfterSas(){
        String old=record(env.b.getAddress());
        store.active=old;
        confirmed(); newBond(); proof(helper);
        env.phase(Phase.FAILED);
        assertEquals(ErrorKind.HELPER_ID_CONFLICT,client.snapshot().error);
        assertTrue(store.pending.isEmpty() && old.equals(store.active));
    }
    @Test public void wrongFirstHDoesNotStage(){
        confirmed(); newBond(); proof(UUID.randomUUID());
        env.phase(Phase.FAILED);
        assertTrue(store.pending.isEmpty() && store.active.isEmpty());
    }
    @Test public void lossBeforeCommitLeavesOldBinding(){
        store.active=record(env.active);
        confirmed();
        client.handleConnectionState(gatt,133,0);
        env.phase(Phase.FAILED);
        assertTrue(store.pending.isEmpty() && !store.active.isEmpty());
    }
    @Test public void lossAfterCommitSentPreservesBothSlots(){
        String old=record(env.active);
        store.active=old;
        stage();
        client.handleConnectionState(gatt,133,0);
        env.phase(Phase.FAILED);
        assertTrue(!store.pending.isEmpty() && old.equals(store.active));
    }
    @Test public void wrongFinalHDoesNotPromote(){
        verifyPending(); proof(UUID.randomUUID());
        env.phase(Phase.FAILED);
        assertTrue(!store.pending.isEmpty() && store.active.isEmpty());
    }
    @Test public void failureToStoreDoesNotSendCommit(){
        confirmed(); newBond(); store.writable=false;
        int n=writes;
        proof(helper);
        env.phase(Phase.FAILED);
        assertEquals(n,writes);
        assertTrue(store.pending.isEmpty() && store.active.isEmpty());
    }
    @Test public void lateHfpLossDoesNotPromote(){
        verifyPending(); hfp=false; proof(helper);
        env.phase(Phase.FAILED);
        assertTrue(!store.pending.isEmpty() && store.active.isEmpty());
    }
    @Test public void repeatedConnectedRestartsMtuAtSas(){
        int n=mtus;
        client.handleConnectionState(gatt,0,2);
        env.phase(Phase.NEGOTIATING_MTU);
        assertEquals(n+1,mtus);
        assertTrue(store.pending.isEmpty() && store.active.isEmpty());
    }
    @Test public void noHfpAtSmpErrorStillStartsBond(){
        confirmed(); hfp=false;
        client.handleCharacteristicRead(gatt,env.h,null,5);
        env.phase(Phase.WAITING_FOR_BOND);
        assertEquals(1,bonds);
        assertTrue(store.pending.isEmpty() && store.active.isEmpty());
    }
    @Test public void sameClassicDifferentHelperCannotReplaceActiveRecord(){
        String old=new IphoneLeEnrollmentRecordV2(env.active,env.a.getAddress(),UUID.randomUUID(),
                android,vec("long_term_key"),1).encode();
        store.active=old;
        confirmed(); newBond(); proof(helper);
        env.phase(Phase.FAILED);
        assertEquals(ErrorKind.HELPER_ID_CONFLICT,client.snapshot().error);
        assertTrue(store.pending.isEmpty() && old.equals(store.active));
    }
    @Test public void cancelAtSasIgnoresDelayedAcceptance(){
        int n=writes;
        client.close(); client.confirmMatchingSas(true); idle(1);
        env.phase(Phase.CANCELLED);
        assertEquals(n,writes);
        assertEquals(0,bonds);
        assertTrue(store.pending.isEmpty() && store.active.isEmpty());
    }
    @Test public void cancelAfterCommitPreservesRecoveryData(){
        stage(); client.close(); idle(1);
        ackWrite(); reply("enrollment_commit_ack");
        env.phase(Phase.CANCELLED);
        assertTrue(!store.pending.isEmpty() && store.active.isEmpty());
    }
    @Test public void nativeBondRejectionLeavesNoNewRecord(){
        confirmed();
        client.handleCharacteristicRead(gatt,env.h,null,5);
        env.phase(Phase.WAITING_FOR_BOND);
        client.handleBondEvent(env.a,BluetoothDevice.BOND_NONE);
        env.phase(Phase.FAILED);
        assertEquals(ErrorKind.BOND_FAILED,client.snapshot().error);
        assertTrue(store.pending.isEmpty() && store.active.isEmpty());
    }
    @Test public void pendingPromotionTimesOutAndLateHDoesNotPromote(){
        verifyPending(); idle(60001);
        env.phase(Phase.FAILED);
        assertEquals(ErrorKind.TIMEOUT,client.snapshot().error);
        proof(helper);
        assertTrue(!store.pending.isEmpty() && store.active.isEmpty());
    }
}
