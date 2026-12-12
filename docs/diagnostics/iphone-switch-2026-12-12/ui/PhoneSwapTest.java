/* SPDX-License-Identifier: GPL-3.0-or-later */
package lab;
import android.app.Application;
import android.bluetooth.*;
import android.content.Context;
import android.os.*;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import dezz.status.widget.PhoneConnectorSettingsActivity;
import dezz.status.widget.Preferences;
import dezz.status.widget.WidgetService;
import dezz.status.widget.R;
import dezz.status.widget.phone.PhoneConnectorController;
import dezz.status.widget.phone.transport.v2.*;
import dezz.status.widget.phone.transport.v2.android.AndroidIphoneBleStateStoreV2;
import dezz.status.widget.phone.transport.v2.android.AndroidIphoneLeEnrollmentV2;
import static dezz.status.widget.phone.transport.v2.android.AndroidIphoneLeEnrollmentV2.*;
import java.util.*;
import java.lang.reflect.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.android.controller.ActivityController;

/** Characterization tests. No network, Android Keystore, system Bluetooth or user preferences. */
@RunWith(RobolectricTestRunner.class)
@Config(application=Application.class,sdk=28,qualifiers="ru-rRU",
        shadows={PhoneSwapTest.Widget.class,PhoneSwapTest.FakeVault.class})
@LooperMode(LooperMode.Mode.PAUSED)
public class PhoneSwapTest {
    static final String A="02:00:00:00:00:01", B="02:00:00:00:00:02", LE="02:00:00:00:00:03";
    static final UUID INSTALL=UUID.randomUUID();
    static final UUID HELPER_A=UUID.randomUUID();
    final Context app=RuntimeEnvironment.getApplication();
    final Preferences store=new Preferences(app);
    final BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
    final BluetoothDevice oldPhone=adapter.getRemoteDevice(A), newPhone=adapter.getRemoteDevice(B);
    ActivityController<PhoneConnectorSettingsActivity> screen;
    PhoneConnectorSettingsActivity activity;

    // Real Preferences, drafts, settings commit journal and backing SharedPreferences.
    // Replace only the AndroidKeyStore boundary. Store opaque references to test-only material.
    @Implements(className="dezz.status.widget.SecretStore",isInAndroidSdk=false)
    public static class FakeVault {
        static final Map<String,String> values=new HashMap<>();
        @Implementation public static String encrypt(Context c,String value){
            String key="v1:test:" + UUID.randomUUID(); values.put(key,value);return key;
        }
        @Implementation public static String decrypt(Context c,String key){return values.getOrDefault(key,"");}
    }
    @Implements(value=WidgetService.class,isInAndroidSdk=false)
    public static class Widget {
        static WidgetService svc;
        static PhoneConnectorController real;
        static PhoneConnectorController.LeEnrollmentListener submitted;
        static int starts, checks, cancels, forgets;
        static boolean accept;
        @Implementation public static WidgetService getInstance(){return svc;}
        @Implementation public List connectorValueSnapshot(){return Collections.emptyList();}
        @Implementation public void applyPreferences(){}
        @Implementation public boolean beginPhoneLeEnrollment(PhoneConnectorController.LeEnrollmentListener listener){
            starts++; submitted=listener;return accept;
        }
        @Implementation public boolean forgetPhoneLeEnrollment(){forgets++;return real.forgetSecureLeEnrollment();}
        @Implementation public boolean reconnectPhoneForDiagnostics(){checks++;return true;}
        @Implementation public void cancelPhoneLeEnrollment(){cancels++;}
    }

    static String record(String classic,UUID helper){
        byte[] key=new byte[32]; key[0]=1;
        return new IphoneLeEnrollmentRecordV2(classic, LE, helper, INSTALL, key, 123L).encode();
    }
    static Object read(Object x,String field)throws Exception{
        Field f=x.getClass().getDeclaredField(field); f.setAccessible(true);return f.get(x);
    }
    static void idle(){Shadows.shadowOf(Looper.getMainLooper()).idle();}
    void open(){
        screen=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).setup();
        activity=screen.get();
    }
    void leave(){activity.finish();screen.pause().stop().destroy();screen=null;idle();}
    static View find(View v,String title){
        if(v instanceof TextView && title.contentEquals(((TextView)v).getText()))return v;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                View found=find(g.getChildAt(i),title); if(found!=null)return found;
            }
        }
        return null;
    }
    void press(int message){
        View b=find(activity.getWindow().getDecorView(),activity.getString(message));
        assertNotNull(b);assertTrue(b.isEnabled());assertTrue(b.performClick());idle();
    }
    AlertDialog dialog(){
        AlertDialog d=(AlertDialog)ShadowDialog.getLatestDialog();assertTrue(d.isShowing());return d;
    }
    String status() throws Exception {return ((TextView)read(activity,"leEnrollmentStatus")).getText().toString();}
    String name() throws Exception {return ((TextView)read(activity,"selectedDeviceValue")).getText().toString();}
    void reported(Phase phase){
        Widget.submitted.onState(new Snapshot(1L,phase,ErrorKind.NONE,"","test"));
        idle();
    }
    ListView picker(){press(R.string.phone_choose_device);return dialog().getListView();}
    void selectB()throws Exception{
        ListView list=picker();int n=list.getCount();assertTrue(n==1||n==2);
        String label=list.getItemAtPosition(n-1).toString();assertTrue(label.endsWith("00:00:02"));
        assertTrue(list.performItemClick(null,n-1,n-1));idle();
        assertEquals(B,read(activity,"selectedDeviceAddress"));
    }
    void forget(){
        press(R.string.phone_le_enrollment_forget);
        assertTrue(dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick());idle();
    }
    boolean validFor(String selected){
        return IphoneLeEnrollmentRecordV2.validForSelectedClassic(store.phoneBleV2EnrollmentRecord(),selected)!=null;
    }
    void pair(BluetoothDevice d,String name){
        var s=Shadows.shadowOf(d);s.setBondState(BluetoothDevice.BOND_BONDED);
        s.setName(name);s.setType(BluetoothDevice.DEVICE_TYPE_DUAL);
    }

    @Before public void prep(){
        Widget.svc=org.robolectric.shadow.api.Shadow.newInstanceOf(WidgetService.class);
        Widget.real=new PhoneConnectorController(app,store,new dezz.status.widget.integration.ConnectorValueRegistry());
        Widget.starts=Widget.checks=Widget.forgets=Widget.cancels=0;Widget.accept=true;
        Widget.submitted=null;
        FakeVault.values.clear();
        store.phoneDeviceAddress.set(A);store.phoneConnectorEnabled.set(true);
        assertTrue(store.commitPhoneBleV2AndroidInstallationId(INSTALL.toString()));
        assertTrue(store.commitPhoneBleV2HelperInstallationId(HELPER_A.toString()));
        assertTrue(store.commitPhoneBleV2EnrollmentRecord(record(A,HELPER_A)));
        assertTrue(validFor(A));
        var s=Shadows.shadowOf(adapter);s.setEnabled(true);s.setState(BluetoothAdapter.STATE_ON);
        pair(oldPhone,"iPhone");pair(newPhone,"iPhone");
        s.setBondedDevices(new LinkedHashSet<>(List.of(newPhone,oldPhone)));
    }
    @After public void cleanup(){if(screen!=null)leave();}
    @Test public void sameNameSortedByMaskedSuffix()throws Exception{
        open(); ListView list=picker();assertEquals(2,list.getCount());
        assertEquals(0,list.getCheckedItemPosition());
        assertTrue(list.getItemAtPosition(0).toString().endsWith("00:00:01"));
        assertTrue(list.getItemAtPosition(1).toString().endsWith("00:00:02"));
        assertTrue(list.performItemClick(null,1,1));idle();
        assertTrue(name().endsWith("00:00:02"));assertEquals(A,store.phoneDeviceAddress.get());
        assertEquals(B,read(activity,"selectedDeviceAddress"));
    }
    @Test public void chooseAndLeaveWithoutApplyingKeepsA()throws Exception{
        open();selectB();leave();open();
        assertEquals(A,read(activity,"selectedDeviceAddress"));assertTrue(validFor(A));
    }
    @Test public void enrollmentRefusedAfterSaveStillTargetsB()throws Exception{
        open();selectB();Widget.accept=false;press(R.string.phone_le_enrollment_start);
        assertEquals(1,Widget.starts);leave();open();
        assertEquals(B,store.phoneDeviceAddress.get());assertTrue(validFor(A));assertFalse(validFor(B));
        assertEquals(activity.getString(R.string.phone_le_enrollment_configured),status());
    }
    @Test public void failureThenReopenShowsActiveForB()throws Exception{
        open();selectB();press(R.string.phone_le_enrollment_start);
        Widget.submitted.onState(new Snapshot(1L,Phase.FAILED,ErrorKind.PREREQUISITE,"","test"));
        idle();
        assertEquals(activity.getString(R.string.phone_le_enrollment_failed,"test"),status());
        leave();open();assertEquals(B,store.phoneDeviceAddress.get());assertTrue(validFor(A));
        assertEquals(activity.getString(R.string.phone_le_enrollment_configured),status());
    }
    @Test public void selectBThenForgetBeforeSavingRemovesA()throws Exception{
        open();selectB();assertEquals(A,store.phoneDeviceAddress.get());forget();assertEquals(1,Widget.forgets);
        assertEquals(A,store.phoneDeviceAddress.get());assertFalse(validFor(A));
        assertEquals(A,read(Widget.real,"nonRetryableEnrollmentAddress"));
        assertEquals(activity.getString(R.string.phone_le_enrollment_not_configured),status());
        leave();open();assertEquals(A,read(activity,"selectedDeviceAddress"));assertFalse(validFor(A));
    }
    @Test public void forgetAfterSavingBRemovesAAndFlagsB()throws Exception{
        open();selectB();Widget.accept=false;press(R.string.phone_le_enrollment_start);forget();
        assertEquals(B,store.phoneDeviceAddress.get());assertFalse(validFor(A));
        assertEquals(B,read(Widget.real,"nonRetryableEnrollmentAddress"));
        assertEquals(Boolean.TRUE,read(Widget.real,"nonRetryableEnrollmentRequired"));
        assertEquals(INSTALL.toString(),store.phoneBleV2AndroidInstallationId());
        assertTrue(store.phoneBleV2HelperInstallationId().isEmpty());
        assertEquals(2,adapter.getBondedDevices().size());
    }
    @Test public void forgetThenChooseB()throws Exception{
        open();forget();selectB();press(R.string.phone_le_enrollment_start);
        assertEquals(B,store.phoneDeviceAddress.get());assertEquals(1,Widget.starts);
        assertTrue(store.phoneBleV2EnrollmentRecord().isEmpty());assertTrue(store.phoneBleV2PendingEnrollmentRecord().isEmpty());
    }
    @Test public void bothRecordsClearedByOneForget()throws Exception{
        assertTrue(store.beginPhoneBleV2EnrollmentCommit(record(A,HELPER_A)));
        open();selectB();assertEquals(activity.getString(R.string.phone_le_enrollment_pending),status());
        forget();assertTrue(store.phoneBleV2EnrollmentRecord().isEmpty());
        assertTrue(store.phoneBleV2PendingEnrollmentRecord().isEmpty());
    }
    @Test public void staleSelectedOldMissingButStartSubmits()throws Exception{
        Shadows.shadowOf(adapter).setBondedDevices(Set.of(newPhone));open();
        assertEquals(activity.getString(R.string.phone_device_unavailable,"••:••:••:00:00:01"),name());
        press(R.string.phone_le_enrollment_start);assertEquals(1,Widget.starts);
    }
    @Test public void staleSelectedOldMissingStopsDiagnostics()throws Exception{
        Shadows.shadowOf(adapter).setBondedDevices(Set.of(newPhone));open();
        press(R.string.phone_test_ancs);assertEquals(0,Widget.checks);dialog();
    }
    @Test public void sixStagesLookLikeScanning()throws Exception{
        open();selectB();press(R.string.phone_le_enrollment_start);
        for(Phase phase:List.of(Phase.SCANNING,Phase.CONNECTING,Phase.NEGOTIATING_MTU,
                Phase.DISCOVERING,Phase.SENDING_HELLO,Phase.READING_RESPONSE)){
            reported(phase);assertEquals(activity.getString(R.string.phone_le_enrollment_scanning),status());
        }
    }

    // Reuse only the project's deterministic clock, adapter factory and listener. The
    // runtime and its settings adapter below are the product implementations.
    IphoneTransportStartRequest nextColdRequest()throws Exception{
        Class<?> fixtureType=Class.forName(
                "dezz.status.widget.phone.transport.v2.IphoneDualTransportRuntimeV2Test$Fixture");
        Constructor<?> create=fixtureType.getDeclaredConstructor(boolean.class,String.class);
        create.setAccessible(true);
        Object fixture=create.newInstance(false,"");
        var scheduler=(IphoneDualTransportRuntimeV2.SerializedScheduler)read(fixture,"scheduler");
        var factory=(IphoneDualTransportRuntimeV2.TransportFactory)read(fixture,"factory");
        var listener=(IphoneDualTransportListenerV2)read(fixture,"listener");
        var runtime=new IphoneDualTransportRuntimeV2(10L,scheduler,new AndroidIphoneBleStateStoreV2(store),
                factory,new java.security.SecureRandom());
        runtime.start(new IphoneDualTransportRuntimeV2.Config(store.phoneDeviceAddress.get(),
                IphoneBleMode.ANDROID_CENTRAL,true,false,true,false),listener);
        Method drain=scheduler.getClass().getDeclaredMethod("drain");drain.setAccessible(true);
        Method advance=scheduler.getClass().getDeclaredMethod("advanceBy",long.class);advance.setAccessible(true);
        drain.invoke(scheduler); advance.invoke(scheduler,500L);
        List<?> created=(List<?>)read(factory,"created");
        assertFalse(created.isEmpty());
        var request=(IphoneTransportStartRequest)read(created.get(created.size()-1),"startRequest");
        assertNotNull(request);
        return request;
    }
    // Feed the captured request into the real route with a simulated valid peer on B.
    AndroidCentralRoute.Phase proofStep(IphoneTransportStartRequest req,UUID peer){
        assertEquals(SelectedBondLeCapabilityV2.Result.LE_CAPABLE,
                SelectedBondLeCapabilityV2.classify(newPhone.getType()));
        var candidate=SelectedBondIdentityResolverV2.begin(req.selectedSystemBondAddress,1,
                newPhone.getAddress(),newPhone.getBondState()==BluetoothDevice.BOND_BONDED,
                req.helperInstallationId);
        assertTrue(candidate.mayProceedToEncryptedProof());
        var decision=SelectedBondIdentityResolverV2.complete(candidate,peer.toString(),1,1,true);
        if(req.helperInstallationId.isEmpty()) assertTrue(decision.proven);
        else assertEquals(SelectedBondIdentityResolverV2.Failure.HELPER_ID_CONFLICT,decision.failure);
        var s=AndroidCentralRoute.start(req).state;
        s=AndroidCentralRoute.startupQuietElapsed(s,s.expected,true).state;
        s=AndroidCentralRoute.connected(s,s.expected,true).state;
        s=AndroidCentralRoute.servicesDiscovered(s,s.expected,new IphoneGattInventoryV2(
                true,true,true,true,true,true,true,true,true,false)).state;
        assertEquals(AndroidCentralRoute.Phase.VERIFYING_PEER,s.phase);
        // AndroidCentralTransportV2.decodePeerProof returns null on denied attribution.
        var h=decision.proven ? new IphoneBlePeerProof(IphoneBleProtocolV2.VERSION,IphoneBleMode.ANDROID_CENTRAL,
                BlePeerRole.IPHONE_HELPER_PERIPHERAL,peer.toString(),true,true,true) : null;
        return AndroidCentralRoute.peerProof(s,s.expected,h,GattResultV2.SUCCESS).state.phase;
    }
    @Test public void retainedOldRecordConstrainsNewClassicWithOldHelperId()throws Exception{
        open();selectB(); Widget.accept=false;press(R.string.phone_le_enrollment_start);
        leave();
        // Reject any secondary ID explanation. The encrypted A record alone supplies this ID.
        assertTrue(store.commitPhoneBleV2HelperInstallationId(""));
        var req=nextColdRequest();
        assertEquals(B,req.selectedSystemBondAddress);
        assertEquals(IphoneAcquisitionModeV2.SELECTED_BOND,req.acquisitionMode);
        assertTrue(HELPER_A.toString().equalsIgnoreCase(req.helperInstallationId));
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING,proofStep(req,UUID.randomUUID()));
    }
    @Test public void forgottenRecordDoesNotConstrainNewPhone()throws Exception{
        open();forget();selectB(); Widget.accept=false;press(R.string.phone_le_enrollment_start);leave();
        var req=nextColdRequest();
        assertEquals(B,req.selectedSystemBondAddress);
        assertEquals(IphoneAcquisitionModeV2.SELECTED_BOND,req.acquisitionMode);
        assertTrue(req.helperInstallationId.isEmpty());
        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_ROUTE_CONTROL,proofStep(req,UUID.randomUUID()));
    }
    @Test public void reselectingAReusesSavedRecord()throws Exception{
        open();selectB();Widget.accept=false;press(R.string.phone_le_enrollment_start);
        ListView list=picker(); assertTrue(list.performItemClick(null,0,0));idle();
        press(R.string.phone_le_enrollment_start);leave();
        var req=nextColdRequest();
        assertEquals(A,req.selectedSystemBondAddress);
        assertEquals(IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY,req.acquisitionMode);
    }

    @Test public void diagnosticsAloneCanCommitBAndRetainA()throws Exception{
        open();selectB();press(R.string.phone_test_ancs);
        assertEquals(0,Widget.starts);assertEquals(1,Widget.checks);
        assertEquals(B,store.phoneDeviceAddress.get());assertTrue(validFor(A));assertFalse(validFor(B));
        dialog().dismiss();leave();
        var req=nextColdRequest();
        assertEquals(B,req.selectedSystemBondAddress);
        assertTrue(HELPER_A.toString().equalsIgnoreCase(req.helperInstallationId));
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING,proofStep(req,UUID.randomUUID()));
    }
    @Test public void classicOnlyCannotUseDirectLeBeforeExplicitEnrollment()throws Exception{
        Shadows.shadowOf(newPhone).setType(BluetoothDevice.DEVICE_TYPE_CLASSIC);
        open();selectB();press(R.string.phone_test_ancs);
        assertEquals(1,Widget.checks);dialog().dismiss();leave();
        var req=nextColdRequest();
        assertEquals(B,req.selectedSystemBondAddress);
        assertEquals(IphoneAcquisitionModeV2.SELECTED_BOND,req.acquisitionMode);
        var s=AndroidCentralRoute.start(req).state;
        s=AndroidCentralRoute.startupQuietElapsed(s,s.expected,true).state;
        var capability=SelectedBondLeCapabilityV2.classify(newPhone.getType());
        assertEquals(SelectedBondLeCapabilityV2.Result.CLASSIC_ONLY,capability);
        s=AndroidCentralRoute.selectedBondLeUnavailable(s,s.expected,
                SelectedBondLeCapabilityV2.terminalDetail(capability)).state;
        assertEquals(AndroidCentralRoute.Phase.FAILED,s.phase);
    }
    @Test public void afterFailedBWithPendingAOldHelperIdStillOffered()throws Exception{
        assertTrue(store.beginPhoneBleV2EnrollmentCommit(record(A,HELPER_A)));
        open();selectB();press(R.string.phone_le_enrollment_start);
        Widget.submitted.onState(new Snapshot(1L,Phase.FAILED,ErrorKind.PREREQUISITE,"","test"));
        idle();leave();
        var req=nextColdRequest();
        assertEquals(B,req.selectedSystemBondAddress);
        assertTrue(HELPER_A.toString().equalsIgnoreCase(req.helperInstallationId));
        assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING,proofStep(req,UUID.randomUUID()));
    }
}
