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

/** Local synthetic migration A -> B. Actual Android enrollment and Preferences.
 * System bond inventory, radios, secure storage and callbacks from iOS are simulated.
 * Observations describe 601f02b, including existing defects. No device I/O.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,manifest=Config.NONE,
        shadows={SwitchFlow.Device.class,RegistrationAudit.GattShadow.class,SwitchFlow.Vault.class})
@LooperMode(LooperMode.Mode.PAUSED)
public class SwitchFlow {
    private static final String OLD="02:00:00:00:01:A1";
    private static final String OLD_LE="02:00:00:00:02:A1";
    private final RegistrationAudit env=new RegistrationAudit();
    private final List<Phase> history=new ArrayList<>();
    private AndroidIphoneLeEnrollmentV2 client;
    private Preferences prefs;
    private BluetoothDevice old;
    private JSONObject fixture;
    private UUID helper,install;
    private String previous;
    private boolean routine;
    private static boolean bonded,alternateBond;

    @Implements(className="dezz.status.widget.SecretStore",isInAndroidSdk=false)
    public static class Vault {
        // Test-only surrogate. All material is synthetic and local to Robolectric.
        @Implementation public static String encrypt(Context context, String input){return "v1:"+input;}
        @Implementation public static String decrypt(Context context, String input){return input.substring(3);}
    }
    @Implements(BluetoothDevice.class)
    public static class Device {
        @RealObject BluetoothDevice device;
        @Implementation public int getType(){return device.getAddress().endsWith("A1")?1:2;}
        @Implementation public int getBondState(){return getType()==1 || (device.getAddress().endsWith("B2") ? alternateBond : bonded) ? 12 : 10;}
        @Implementation public boolean createBond(){bonds++; return true;}
        @Implementation public BluetoothGatt connectGatt(Context c,boolean auto,BluetoothGattCallback cb,int tr){
            selected=device; connects++;
            try {
                var ctor=BluetoothGatt.class.getDeclaredConstructor(
                        Class.forName("android.bluetooth.IBluetoothGatt"),BluetoothDevice.class,
                        int.class,boolean.class,int.class);
                ctor.setAccessible(true);
                gatt=ctor.newInstance(null,device,tr,false,1);
                return gatt;
            } catch (ReflectiveOperationException error){throw new AssertionError(error);}
        }
    }

    private byte[] bytes(String name){return HexFormat.of().parseHex(fixture.optString(name+"_hex"));}
    private String active(){return prefs.phoneBleV2EnrollmentRecord();}
    private String pending(){return prefs.phoneBleV2PendingEnrollmentRecord();}
    private void saveOld(){assertTrue(prefs.commitPhoneBleV2EnrollmentRecord(previous));}
    private void installNewClient(){
        routine=false;
        client=env.e=new AndroidIphoneLeEnrollmentV2(env.context,prefs,
                address -> hfp && address.equals(env.active),
                s -> history.add(s.phase),new SecureRandom(){
                    @Override public void nextBytes(byte[] b){
                        if(!routine){super.nextBytes(b);return;}
                        byte[] nonce=bytes("routine_android_nonce");
                        assertEquals(nonce.length,b.length);
                        System.arraycopy(nonce,0,b,0,b.length);
                    }
                });
    }
    @Before public void setup() throws Exception {
        env.setup();
        bonded=alternateBond=false;
        BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
        old=adapter.getRemoteDevice(OLD);
        Shadows.shadowOf(adapter).setBondedDevices(Set.of(env.classic,old));
        fixture=new JSONObject(Files.readString(Path.of(System.getProperty("fixture"))));
        helper=UUID.fromString(fixture.getString("helper_installation_uuid"));
        install=UUID.fromString(fixture.getString("android_installation_uuid"));
        prefs=new Preferences(env.context);
        assertTrue(prefs.clearPhoneBleV2EnrollmentRecord());
        assertTrue(prefs.commitPhoneBleV2AndroidInstallationId(install.toString()));
        byte[] synthetic=new byte[32];new SecureRandom().nextBytes(synthetic);
        previous=new IphoneLeEnrollmentRecordV2(OLD,OLD_LE,UUID.randomUUID(),install,synthetic,10).encode();
        installNewClient();
    }
    @After public void cleanup(){env.cleanup();}
    private void start(){
        client.start(env.active,install);idle(1);
    }
    private void sawOne(){
        start();env.phase(Phase.SCANNING);env.ad(env.a,true,0);idle(2001);
    }
    private void gattReady(){
        env.phase(Phase.CONNECTING);
        client.handleConnectionState(gatt,0,BluetoothProfile.STATE_CONNECTED);
        client.handleMtuChanged(gatt,103,0);
        client.handleServicesDiscovered(gatt,0);
        env.phase(Phase.SENDING_HELLO);
    }
    private void hello(){sawOne();gattReady();}
    private void writeOk(){client.handleCharacteristicWrite(gatt,env.c4,0);}
    private void answer(String field){client.handleCharacteristicRead(gatt,env.c4,bytes(field),0);}
    private void h(){
        client.handleCharacteristicRead(gatt,env.h,
            IphoneBleControlProtocolV2.encodePeerProof(IphoneBleMode.ANDROID_CENTRAL,helper,true,true),0);
    }
    private void replayFixture() throws Exception {
        // Use the existing cross-platform vector in place of random ephemeral input.
        ECPublicKey pub=(ECPublicKey)decodeUncompressedP256(bytes("android_public_x963"));
        PrivateKey key=KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(
                new BigInteger(1,bytes("android_private_scalar")),pub.getParams()));
        put(client,"ephemeral",new KeyPair(pub,key));
        put(client,"hello",encodeEnrollmentHello(install,bytes("android_nonce"),pub));
        writeOk();answer("enrollment_response");
        env.phase(Phase.WAITING_FOR_SAS_CONFIRMATION);
        assertTrue(fixture.getString("sas_8_digits").equals(client.snapshot().sas));
    }
    private void bothConfirmed() throws Exception {
        replayFixture();
        client.confirmMatchingSas(true);idle(1);
        writeOk();answer("enrollment_pre_auth_ack");
        env.phase(Phase.READING_ENCRYPTED_H);
    }
    private void bond() {
        client.handleCharacteristicRead(gatt,env.h,null,5);
        env.phase(Phase.WAITING_FOR_BOND);
        assertEquals(1,bonds);
        bonded=true;
        Shadows.shadowOf(BluetoothAdapter.getDefaultAdapter()).setBondedDevices(Set.of(env.classic,old,env.a));
        client.handleBondEvent(env.a,BluetoothDevice.BOND_BONDED);
        env.phase(Phase.READING_ENCRYPTED_H);h();
    }
    private void finishB(){ finishB(env.a); }
    private void finishB(BluetoothDevice expected){
        env.phase(Phase.SENDING_FINAL_COMMIT);
        assertTrue(Arrays.equals(last,bytes("enrollment_commit")));
        writeOk();routine=true;answer("enrollment_commit_ack");
        writeOk();answer("routine_proof");writeOk();answer("routine_ack");
        env.phase(Phase.READING_PENDING_ROUTINE_H);h();env.phase(Phase.SUCCEEDED);
        IphoneLeEnrollmentRecordV2 b=IphoneLeEnrollmentRecordV2.parse(active());
        assertNotNull(b);assertEquals(env.active,b.selectedClassicAddress);
        assertEquals(expected.getAddress(),b.leIdentityAddress);
        assertEquals(helper,b.helperInstallationId);
        assertEquals(install,b.androidInstallationId);assertTrue(pending().isEmpty());
    }
    private void failedBeforeCode(ErrorKind expected){
        env.phase(Phase.FAILED);assertEquals(expected,client.snapshot().error);
        assertFalse(history.contains(Phase.WAITING_FOR_SAS_CONFIRMATION));
        assertEquals(0,bonds);
    }
    @Test public void oldClassicRetainedAfterLocalForgetIsCompatibleWithNewHelper() throws Exception {
        saveOld();assertTrue(prefs.clearPhoneBleV2EnrollmentRecord());
        assertEquals(install.toString(),prefs.phoneBleV2AndroidInstallationId());
        hello();bothConfirmed();bond();finishB();
        assertTrue(BluetoothAdapter.getDefaultAdapter().getBondedDevices().containsAll(Set.of(old,env.classic)));
    }
    @Test public void oldActiveRecordRejectsBOnlyAfterBothCodesAndBond() throws Exception {
        saveOld();hello();bothConfirmed();bond();
        env.phase(Phase.FAILED);assertEquals(ErrorKind.HELPER_ID_CONFLICT,client.snapshot().error);
        assertTrue(previous.equals(active()) && pending().isEmpty());
        assertFalse(history.contains(Phase.SENDING_FINAL_COMMIT));
    }
    @Test public void pendingOnlyForAIsReplacedBeforeBAcknowledges() throws Exception {
        assertTrue(prefs.beginPhoneBleV2EnrollmentCommit(previous));
        assertTrue(previous.equals(pending()) && active().isEmpty());
        hello();bothConfirmed();bond();
        env.phase(Phase.SENDING_FINAL_COMMIT);
        client.handleConnectionState(gatt,133,0);env.phase(Phase.FAILED);
        assertTrue(active().isEmpty());
        assertEquals(helper,IphoneLeEnrollmentRecordV2.parse(pending()).helperInstallationId);
        assertFalse(previous.equals(pending()));
    }
    @Test public void oldActiveAndPendingBothPreservedWhenBConflicts() throws Exception {
        saveOld();assertTrue(prefs.beginPhoneBleV2EnrollmentCommit(previous));
        hello();bothConfirmed();bond();
        env.phase(Phase.FAILED);assertEquals(ErrorKind.HELPER_ID_CONFLICT,client.snapshot().error);
        assertTrue(previous.equals(active()) && previous.equals(pending()));
    }
    @Test public void oldHfpOnlyStopsBeforeScanning(){
        saveOld();hfp=false;start();failedBeforeCode(ErrorKind.PREREQUISITE);
        assertFalse(history.contains(Phase.SCANNING));assertTrue(previous.equals(active()));
    }
    @Test public void bothHelpersVisibleWithinWindow(){
        saveOld();start();env.ad(env.b,true,0);idle(1500);env.ad(env.a,true,0);
        failedBeforeCode(ErrorKind.MULTIPLE_CANDIDATES);assertEquals(0,connects);
    }
    @Test public void firstHelperWithoutWindowWinsOverLateNewAdvertisement(){
        saveOld();start();env.ad(env.b,true,0);idle(2001);env.ad(env.a,true,0);
        assertEquals(env.b,selected);
        // Only model the HELLO rejection from the peripheral selected first.
        gattReady();client.handleCharacteristicWrite(gatt,env.c4,6);
        failedBeforeCode(ErrorKind.PROTOCOL);assertEquals(1,connects);
    }
    @Test public void missingForegroundAnnouncement(){
        saveOld();start();idle(60001);
        failedBeforeCode(ErrorKind.NO_CANDIDATE);assertEquals(0,connects);
    }
    @Test public void runningButWindowNotOpen(){
        saveOld();hello();
        // HelperPeripheralRoute responds requestNotSupported when no session exists.
        client.handleCharacteristicWrite(gatt,env.c4,6);
        failedBeforeCode(ErrorKind.PROTOCOL);assertTrue(previous.equals(active()));
    }
    @Test public void acceptedHelloButResponseUnavailable(){
        hello();writeOk();env.phase(Phase.READING_RESPONSE);
        client.handleCharacteristicRead(gatt,env.c4,null,133);
        failedBeforeCode(ErrorKind.PROTOCOL);
    }
    @Test public void previousOwnerConsumesRemainingTimeOnIphone(){
        Object owner=new Object();assertTrue(ProcessGattRegistrationGateV2.tryAcquire(owner));
        // At Android start the phone has 6 seconds left. Android uses its own 60-second clock.
        sawOne();env.phase(Phase.WAITING_FOR_GATT_OWNER);idle(5000);
        ProcessGattRegistrationGateV2.release(owner);idle(1);
        gattReady();client.handleCharacteristicWrite(gatt,env.c4,6);
        failedBeforeCode(ErrorKind.PROTOCOL);
    }
    @Test public void freshAndroidAttemptUsesDifferentHelloIfOldSessionOnPhoneRemains() throws Exception {
        hello();byte[] before=last.clone();writeOk();
        client.handleConnectionState(gatt,133,0);failedBeforeCode(ErrorKind.GATT);
        history.clear();installNewClient();
        hello();assertFalse(Arrays.equals(before,last));
        // Swift requires the original HELLO for any retry within its open exchange.
        client.handleCharacteristicWrite(gatt,env.c4,6);failedBeforeCode(ErrorKind.PROTOCOL);
    }
    @Test public void visibleCodesDoNotGuaranteeCompletedSystemBond() throws Exception {
        hello();bothConfirmed();
        client.handleCharacteristicRead(gatt,env.h,null,5);
        env.phase(Phase.WAITING_FOR_BOND);
        assertEquals(1,bonds);
        client.handleBondEvent(env.a,BluetoothDevice.BOND_NONE);
        env.phase(Phase.FAILED);assertEquals(ErrorKind.BOND_FAILED,client.snapshot().error);
        assertTrue(active().isEmpty() && pending().isEmpty());
    }
    @Test public void threeTriesOneAndroidInstallationOldRecordThenStaleWindowThenRecovery() throws Exception {
        saveOld();
        // A still owns the durable record. B has an open enrollment window.
        hello();bothConfirmed();bond();
        env.phase(Phase.FAILED);
        assertEquals(ErrorKind.HELPER_ID_CONFLICT,client.snapshot().error);
        assertTrue(previous.equals(active()) && pending().isEmpty());
        BluetoothGatt first=gatt;

        // B still remembers the first exchange. Only Android was restarted.
        history.clear();installNewClient();hello();
        assertNotSame(first,gatt);
        assertFalse(Arrays.equals(last,bytes("enrollment_hello")));
        client.handleCharacteristicWrite(gatt,env.c4,6); // injected iOS rejection
        env.phase(Phase.FAILED);
        assertEquals(ErrorKind.PROTOCOL,client.snapshot().error);
        assertFalse(history.contains(Phase.WAITING_FOR_SAS_CONFIRMATION));
        assertTrue(previous.equals(active()));

        // Explicit local forget and a new window on B. No radio or pairing reset.
        assertTrue(prefs.clearPhoneBleV2EnrollmentRecord());
        history.clear();installNewClient();hello();bothConfirmed();
        assertTrue(bonded);
        h();finishB();
        assertEquals(1,bonds);
        assertEquals(3,connects);
        assertEquals(install.toString(),prefs.phoneBleV2AndroidInstallationId());
        assertTrue(BluetoothAdapter.getDefaultAdapter().getBondedDevices().containsAll(Set.of(old,env.classic,env.a)));
    }
    private void inventory(BluetoothDevice device){
        Shadows.shadowOf(BluetoothAdapter.getDefaultAdapter()).setBondedDevices(Set.of(env.classic,old,device));
    }
    private void awaitingAssociation() throws Exception {
        hello();bothConfirmed();h();
        env.phase(Phase.WAITING_FOR_BOND);
        assertTrue((boolean)get(client,"encryptedHVerified"));
    }
    @Test public void provisionalReportsBondedButListNeverCatchesUp() throws Exception {
        hello();bothConfirmed();bonded=true;h();
        env.phase(Phase.WAITING_FOR_BOND);
        idle(17500);
        assertEquals(36,Collections.frequency(history,Phase.WAITING_FOR_BOND));
        idle(45000);
        env.phase(Phase.FAILED);assertEquals(ErrorKind.TIMEOUT,client.snapshot().error);
        assertTrue(active().isEmpty() && pending().isEmpty());
    }
    @Test public void delayedSameAddressAvailableAtPoll() throws Exception {
        awaitingAssociation();
        idle(120);bonded=true;inventory(env.a);
        idle(501);finishB();
    }
    @Test public void differentAddressAlreadyVisibleAtEvent() throws Exception {
        awaitingAssociation();
        alternateBond=true;inventory(env.b);
        client.handleBondEvent(env.b,BluetoothDevice.BOND_BONDED);
        finishB(env.b);
    }
    private void eventThenInventory() throws Exception {
        awaitingAssociation();
        alternateBond=true;
        client.handleBondEvent(env.b,BluetoothDevice.BOND_BONDED);
        env.phase(Phase.WAITING_FOR_BOND);
        idle(120);inventory(env.b);idle(1100);
        assertEquals(BluetoothDevice.BOND_NONE,env.a.getBondState());
        assertEquals(BluetoothDevice.BOND_BONDED,env.b.getBondState());
        assertTrue(BluetoothAdapter.getDefaultAdapter().getBondedDevices().contains(env.b));
        env.phase(Phase.WAITING_FOR_BOND);
    }
    @Test public void differentAddressListedAfterEventNeverReevaluatedOnTimer() throws Exception {
        eventThenInventory();idle(60000);
        env.phase(Phase.FAILED);assertEquals(ErrorKind.TIMEOUT,client.snapshot().error);
        assertTrue(active().isEmpty() && pending().isEmpty());
    }
    @Test public void secondEventAfterInventoryUnblocksSameTransaction() throws Exception {
        eventThenInventory();
        client.handleBondEvent(env.b,BluetoothDevice.BOND_BONDED);
        finishB(env.b);
    }
    @Test public void preexistingOtherBondDoesNotBecomeIdentityOnCoincidence() throws Exception {
        alternateBond=true;inventory(env.b);
        awaitingAssociation();
        client.handleBondEvent(env.b,BluetoothDevice.BOND_BONDED);
        env.phase(Phase.WAITING_FOR_BOND);idle(60000);
        env.phase(Phase.FAILED);assertEquals(ErrorKind.TIMEOUT,client.snapshot().error);
        assertTrue(active().isEmpty() && pending().isEmpty());
    }
}
