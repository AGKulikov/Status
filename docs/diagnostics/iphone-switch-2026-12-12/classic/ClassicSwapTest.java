/* SPDX-License-Identifier: GPL-3.0-or-later */
package lab;
import android.app.Application;
import android.bluetooth.*;
import android.content.Intent;
import android.os.*;
import dezz.status.widget.R;
import dezz.status.widget.phone.transport.v2.android.AndroidIphoneLeEnrollmentV2.ErrorKind;
import dezz.status.widget.phone.transport.v2.android.AndroidIphoneLeEnrollmentV2.Snapshot;
import dezz.status.widget.PhoneConnectorSettingsActivity;
import dezz.status.widget.Preferences;
import dezz.status.widget.integration.ConnectorValueRegistry;
import dezz.status.widget.phone.PhoneConnectorController;
import dezz.status.widget.phone.transport.v2.android.AndroidIphoneLeEnrollmentV2.Phase;
import java.lang.reflect.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowBluetoothDevice;
import static org.junit.Assert.*;

/** API 28. Synthetic inventory, profile broadcasts and profile service. No car or iPhone. */
@RunWith(RobolectricTestRunner.class)
@Config(application=Application.class,sdk=28,shadows=ClassicSwapTest.Phone.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class ClassicSwapTest {
    private static final String A="02:00:00:00:00:11",B="02:00:00:00:00:22";
    private static final String HFP="android.bluetooth.headsetclient.profile.action.";
    private static final int CLIENT=16;
    private static String broken;
    private BluetoothAdapter adapter;
    private BluetoothDevice old,fresh;
    private PhoneConnectorController controller;
    private Method broadcast;

    @Implements(BluetoothDevice.class)
    public static class Phone extends ShadowBluetoothDevice {
        @RealObject BluetoothDevice real;
        @Override @Implementation public String getName() {
            if (real.getAddress().equals(broken)) throw new IllegalStateException("test name unavailable");
            return super.getName();
        }
    }
    private static Field field(Object obj,String name)throws Exception {
        Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f;
    }
    private void set(String name,Object value)throws Exception {field(controller,name).set(controller,value);}
    private Object get(String name)throws Exception {return field(controller,name).get(controller);}
    private static void idle(){Shadows.shadowOf(Looper.getMainLooper()).idle();}
    private static void name(BluetoothDevice d, String name,int type)throws Exception {
        var shadow=Shadows.shadowOf(d);
        shadow.setName(name);
        shadow.setType(BluetoothDevice.DEVICE_TYPE_CLASSIC);
        shadow.setBondState(BluetoothDevice.BOND_BONDED);
        var constructor=BluetoothClass.class.getDeclaredConstructor(int.class);
        constructor.setAccessible(true);
        shadow.setBluetoothClass(type<0?null:constructor.newInstance(type));
    }
    private List<?> choices()throws Exception{
        var a=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).get();
        var m=PhoneConnectorSettingsActivity.class.getDeclaredMethod("bondedDevices");
        m.setAccessible(true);
        return (List<?>)m.invoke(a);
    }
    @Before public void init()throws Exception{
        broken="";
        adapter=BluetoothAdapter.getDefaultAdapter();
        old=adapter.getRemoteDevice(A);fresh=adapter.getRemoteDevice(B);
        name(old,"iPhone A",BluetoothClass.Device.Major.PHONE);
        name(fresh,"iPhone B",BluetoothClass.Device.Major.PHONE);
        Shadows.shadowOf(adapter).setEnabled(true);
        Shadows.shadowOf(adapter).setBondedDevices(new LinkedHashSet<>(List.of(fresh,old)));
        var context=RuntimeEnvironment.getApplication();
        var prefs=new Preferences(context);prefs.phoneDeviceAddress.set(B);prefs.phoneConnectorEnabled.set(true);
        controller=new PhoneConnectorController(context,prefs,new ConnectorValueRegistry());
        var cfg=Class.forName("dezz.status.widget.phone.PhoneConnectorController$Config").getDeclaredMethod("from",Preferences.class);
        cfg.setAccessible(true);set("config",cfg.invoke(null,prefs));
        set("selectedDevice",fresh);set("selectedAddress",B);set("running",true);
        set("worker",new Handler(Looper.getMainLooper()));set("generation",2L);
        broadcast=PhoneConnectorController.class.getDeclaredMethod("handleBluetoothBroadcast",long.class,Intent.class);
        broadcast.setAccessible(true);
    }
    private void send(BluetoothDevice d,String event,int state)throws Exception{
        Intent intent=new Intent(event).putExtra(BluetoothDevice.EXTRA_DEVICE,d)
                .putExtra(BluetoothProfile.EXTRA_STATE,state);
        broadcast.invoke(controller,2L,intent);
    }
    private void enroll(Phase expected)throws Exception {
        var phases=new ArrayList<Phase>();
        assertTrue(controller.beginSecureLeEnrollment(s->phases.add(s.phase)));idle();
        assertEquals(List.of(expected),phases);
        controller.cancelSecureLeEnrollment();idle();
    }
    @Test public void pairedRenamedNoClassIsHidden()throws Exception{
        assertEquals(2,choices().size());
        name(fresh,"Personal",-1);
        assertEquals(2,adapter.getBondedDevices().size());
        var shown=choices();assertEquals(1,shown.size());
        assertEquals(A,field(shown.get(0),"address").get(shown.get(0)));
        name(fresh,"Personal",BluetoothClass.Device.Major.PHONE);
        assertEquals(2,choices().size());
    }
    @Test public void missingNameAndClassIsNotUnpaired()throws Exception{
        name(fresh,null,-1);
        Shadows.shadowOf(adapter).setBondedDevices(Set.of(fresh));
        assertEquals(1,adapter.getBondedDevices().size());
        assertEquals(0,choices().size());
        name(fresh,"iPhone",-1);
        assertEquals(1,choices().size());
    }
    @Test public void exceptionReadingOldNameHidesPairedNewPhoneToo()throws Exception {
        assertEquals(2,choices().size());
        broken=A;
        assertTrue(choices().isEmpty());
    }
    @Test public void oldHandsFreeAndNewMusicDoNotQualifyNewPhone()throws Exception {
        send(old,HFP+"CONNECTION_STATE_CHANGED",2);
        send(fresh,"android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED",2);
        assertEquals(true,get("a2dpConnected"));
        assertEquals(true,get("connected"));
        assertEquals(false,get("hfpConnected"));
        enroll(Phase.FAILED);
    }
    @Test public void newHandsFreeAndOldDisconnectQualifyNewPhone()throws Exception{
        send(fresh,HFP+"CONNECTION_STATE_CHANGED",2);
        send(old,HFP+"CONNECTION_STATE_CHANGED",0);
        assertEquals(true,get("hfpConnected"));
        enroll(Phase.SCANNING);
    }
    @Test public void lateAudioDisconnectedAllowsEnrollmentAfterProfileLost()throws Exception {
        send(fresh,HFP+"CONNECTION_STATE_CHANGED",0);
        assertEquals(false,get("hfpConnected"));
        send(fresh,HFP+"AUDIO_STATE_CHANGED",0);
        assertEquals(true,get("hfpConnected"));
        enroll(Phase.SCANNING);
    }
    @Test public void lateAgEventAllowsEnrollmentAfterProfileLost()throws Exception {
        send(fresh,HFP+"CONNECTION_STATE_CHANGED",0);
        assertEquals(false,get("hfpConnected"));
        send(fresh,HFP+"AG_EVENT",0);
        assertEquals(true,get("hfpConnected"));
        enroll(Phase.SCANNING);
    }
    @Test public void profileRecheckSeeingOnlyOldDoesNotInvalidateStaleHfp()throws Exception {
        send(fresh,HFP+"CONNECTION_STATE_CHANGED",0);
        send(fresh,HFP+"AUDIO_STATE_CHANGED",0);
        final int[] reads={0};
        BluetoothProfile profile=new BluetoothProfile() {
            @Override public List<BluetoothDevice> getConnectedDevices(){reads[0]++;return List.of(old);}
            @Override public int getConnectionState(BluetoothDevice d){return d.equals(old)?2:0;}
            @Override public List<BluetoothDevice> getDevicesMatchingConnectionStates(int[] states){return List.of(old);}
        };
        Shadows.shadowOf(adapter).setProfileProxy(CLIENT,profile);
        var m=controller.getClass().getDeclaredMethod("queryInitialProfileState",long.class,BluetoothAdapter.class,int.class);
        m.setAccessible(true);m.invoke(controller,2L,adapter,CLIENT);idle();
        assertTrue(reads[0]>0);assertEquals(true,get("hfpConnected"));
        enroll(Phase.SCANNING);
    }
    private void checkLabel(int stringId,Phase... phases)throws Exception {
        var a=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).get();
        var m=PhoneConnectorSettingsActivity.class.getDeclaredMethod("enrollmentPhaseText",Snapshot.class);
        m.setAccessible(true);
        for (var phase:phases) {
            var snapshot=new Snapshot(1L,phase,ErrorKind.NONE,"","different phase "+phase);
            assertEquals(phase.name(),a.getString(stringId),m.invoke(a,snapshot));
        }
    }
    @Test public void searchLabelStillDisplayedAfterConnection()throws Exception{
        checkLabel(R.string.phone_le_enrollment_scanning, Phase.SCANNING, Phase.CONNECTING,
                Phase.NEGOTIATING_MTU, Phase.DISCOVERING, Phase.SENDING_HELLO, Phase.READING_RESPONSE);
    }
    @Test public void bondLabelStillDisplayedDuringCredentialPromotion()throws Exception{
        checkLabel(R.string.phone_le_enrollment_bonding, Phase.READING_ENCRYPTED_H, Phase.WAITING_FOR_BOND,
                Phase.STAGING_FINAL_COMMIT, Phase.SENDING_FINAL_COMMIT, Phase.READING_FINAL_ACK,
                Phase.SENDING_PENDING_ROUTINE_HELLO, Phase.READING_PENDING_ROUTINE_PROOF,
                Phase.SENDING_PENDING_ROUTINE_CONFIRM, Phase.READING_PENDING_ROUTINE_ACK, Phase.READING_PENDING_ROUTINE_H);
    }
    @Test public void waitingForGattShowsGenericStartup()throws Exception{
        checkLabel(R.string.phone_le_enrollment_starting, Phase.WAITING_FOR_GATT_OWNER);
    }
    @Test public void nameOnlyIsNotValidatedAsClassic()throws Exception{
        name(fresh,"iPhone Helper",-1);
        Shadows.shadowOf(fresh).setType(BluetoothDevice.DEVICE_TYPE_LE);
        Shadows.shadowOf(adapter).setBondedDevices(Set.of(fresh));
        assertEquals(1,choices().size());
        send(old,HFP+"CONNECTION_STATE_CHANGED",2);
        enroll(Phase.FAILED);
    }
}
