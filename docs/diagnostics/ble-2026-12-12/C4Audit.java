package lab;
import android.app.Application;
import android.bluetooth.*;
import android.os.*;
import java.util.UUID;
import java.lang.reflect.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import static org.junit.Assert.*;
import dezz.status.widget.phone.transport.v2.*;
import dezz.status.widget.phone.transport.v2.android.AndroidCentralTransportV2;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,manifest=Config.NONE)
public class C4Audit {
 static Field field(Object t,String name)throws Exception{Field f=t.getClass().getDeclaredField(name);f.setAccessible(true);return f;}
 static void set(Object t,String name,Object v)throws Exception{field(t,name).set(t,v);}
 static Object get(Object t,String name)throws Exception{return field(t,name).get(t);}
 @Test public void delayedCallback() throws Exception{
  for (String stage:new String[]{"HELLO_WRITE","PROOF_READ","CONFIRM_WRITE","ACK_READ"}) for(boolean isC4:new boolean[]{false,true}){
    AndroidCentralTransportV2 t=new AndroidCentralTransportV2(RuntimeEnvironment.getApplication());
    set(t,"main",new Handler(Looper.getMainLooper()));
    IphoneTransportStartRequest req=new IphoneTransportStartRequest(new BleRouteEpoch(11,10),
        "AA:BB:CC:DD:EE:FF","11111111-1111-1111-1111-111111111111",true,0,IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY);
    AndroidCentralRoute.State s=AndroidCentralRoute.start(req).state;
    if(s.phase==AndroidCentralRoute.Phase.STARTUP_QUIET)s=AndroidCentralRoute.startupQuietElapsed(s,s.expected,true).state;
    if(s.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE)s=AndroidCentralRoute.deadline(s,s.expected).state;
    assertEquals("CONNECTING",s.phase.name());
    BleRouteToken token=s.expected;
    s=AndroidCentralRoute.connected(s,s.expected,true).state;
    s=AndroidCentralRoute.servicesDiscovered(s,s.expected,new IphoneGattInventoryV2(true,true,true,true,true,true,true,true,true,false)).state;
    set(t,"state",s);set(t,"startRequest",req);
    BluetoothGatt current=Shadow.newInstanceOf(BluetoothGatt.class),old=Shadow.newInstanceOf(BluetoothGatt.class);
    Constructor<?> ctr=field(t,"owner").getType().getDeclaredConstructors()[0];ctr.setAccessible(true);
    Object o=ctr.newInstance(token,null,null);set(o,"gatt",current);set(o,"connected",true);set(o,"registrationProven",true);set(t,"owner",o);
    byte[] key=new byte[32];java.util.Arrays.fill(key,(byte)1);
    set(t,"enrollmentRecord",new IphoneLeEnrollmentRecordV2("AA:BB:CC:DD:EE:FF","11:22:33:44:55:66",
            UUID.fromString("11111111-1111-1111-1111-111111111111"),UUID.fromString("22222222-2222-2222-2222-222222222222"),key,7L));
    BluetoothGattCharacteristic h=new BluetoothGattCharacteristic(IphoneBleProtocolV2.PEER_PROOF_CHARACTERISTIC,0,0);
    for(Constructor<?> ctor:field(t,"pendingGatt").getType().getDeclaredConstructors()){
      if(ctor.getParameterCount()!=5)continue;
      ctor.setAccessible(true);
      Object op=Enum.valueOf((Class)ctor.getParameterTypes()[0],"READ_PEER_PROOF");
      set(t,"pendingGatt",ctor.newInstance(op,s.expected,null,h,null));
    }
    assertNotNull(get(t,"pendingGatt"));
    set(t,"routineStage",Enum.valueOf((Class)field(t,"routineStage").getType(),stage));set(t,"routineRouteToken",s.expected);
    BluetoothGattCharacteristic c=new BluetoothGattCharacteristic(isC4?IphoneBleProtocolV2.ENROLLMENT_CHARACTERISTIC:IphoneBleProtocolV2.PEER_PROOF_CHARACTERISTIC,0,0);
    c.setValue(new byte[]{1,2});
    BluetoothGattCallback cb=(BluetoothGattCallback)get(t,"gattCallback");
    if(stage.endsWith("WRITE"))cb.onCharacteristicWrite(old,c,0);else cb.onCharacteristicRead(old,c,0);
    AndroidCentralRoute.State after=(AndroidCentralRoute.State)get(t,"state");
    System.out.println("STALE "+(isC4?"C4":"CTRL")+" status=0 stage="+stage+" -> "+get(t,"routineStage")+" phase="+s.phase+" -> "+after.phase+" closing="+get(o,"closing"));
    assertEquals(isC4?"NONE":stage,get(t,"routineStage").toString());
    assertEquals(isC4,after.phase!=s.phase);
  }
 }

 @Test public void disappearedUid() throws Exception{
  for(int status:new int[]{0,162,133}){
    AndroidCentralTransportV2 t=new AndroidCentralTransportV2(RuntimeEnvironment.getApplication());
    set(t,"main",new Handler(Looper.getMainLooper()));
    IphoneTransportStartRequest req=new IphoneTransportStartRequest(new BleRouteEpoch(11,10),
        "AA:BB:CC:DD:EE:FF","11111111-1111-1111-1111-111111111111",true,0,IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY);
    AndroidCentralRoute.State s=AndroidCentralRoute.start(req).state;
    if(s.phase==AndroidCentralRoute.Phase.STARTUP_QUIET)s=AndroidCentralRoute.startupQuietElapsed(s,s.expected,true).state;
    if(s.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE)s=AndroidCentralRoute.deadline(s,s.expected).state;
    assertEquals("CONNECTING",s.phase.name());
    BleRouteToken token=s.expected;
    s=AndroidCentralRoute.connected(s,s.expected,true).state;
    s=AndroidCentralRoute.servicesDiscovered(s,s.expected,new IphoneGattInventoryV2(true,true,true,true,true,true,true,true,true,false)).state;
    set(t,"state",s);set(t,"startRequest",req);
    BluetoothGatt current=Shadow.newInstanceOf(BluetoothGatt.class),old=Shadow.newInstanceOf(BluetoothGatt.class);
    Constructor<?> ctr=field(t,"owner").getType().getDeclaredConstructors()[0];ctr.setAccessible(true);
    Object o=ctr.newInstance(token,null,null);set(o,"gatt",current);set(o,"connected",true);set(o,"registrationProven",true);set(t,"owner",o);

    GattResultV2 ok=GattResultV2.SUCCESS;
    s=AndroidCentralRoute.peerProof(s,s.expected,new IphoneBlePeerProof(IphoneBleProtocolV2.VERSION,IphoneBleMode.ANDROID_CENTRAL,BlePeerRole.IPHONE_HELPER_PERIPHERAL,"11111111-1111-1111-1111-111111111111",true,true,true),ok).state;
    s=AndroidCentralRoute.routeControlSubscribed(s,s.expected,ok).state;
    s=AndroidCentralRoute.telemetrySubscribed(s,s.expected,ok).state;
    s=AndroidCentralRoute.notificationSourceSubscribed(s,s.expected,ok).state;
    s=AndroidCentralRoute.dataSourceSubscribed(s,s.expected,ok).state;
    assertEquals("READY",s.phase.name());set(t,"state",s);
    AncsConsumerCoreV2 core=(AncsConsumerCoreV2)get(t,"ancs");
    AncsSessionTokenV2 session=new AncsSessionTokenV2(token.epoch,token.ownerId,1);
    set(t,"ancsSession",session);core.begin(session);core.subscriptionsReady(session);
    AncsRequestTokenV2 ancsRequest=null;
    for(AncsConsumerEffectV2 e:core.notificationSource(session,new byte[]{0,0,1,1,1,0,0,0},10)){
      if(e.type==AncsConsumerEffectV2.Type.WRITE_CONTROL_POINT)ancsRequest=e.request;
    }
    assertNotNull(ancsRequest);
    core.notificationSource(session,new byte[]{2,0,1,1,1,0,0,0},11);
    core.notificationSource(session,new byte[]{0,0,1,1,2,0,0,0},12);
    assertEquals(1,core.diagnosticSnapshot().notifications);
    BluetoothGattCharacteristic c=new BluetoothGattCharacteristic(dezz.status.widget.phone.AncsProtocol.CONTROL_POINT,0,0);
    for(Constructor<?> ctor:field(t,"pendingGatt").getType().getDeclaredConstructors()){
      if(ctor.getParameterCount()!=5)continue;
      ctor.setAccessible(true);
      Object op=Enum.valueOf((Class)ctor.getParameterTypes()[0],"WRITE_CONTROL_POINT");
      set(t,"pendingGatt",ctor.newInstance(op,null,ancsRequest,c,null));
    }
    assertNotNull(get(t,"pendingGatt"));
    ((BluetoothGattCallback)get(t,"gattCallback")).onCharacteristicWrite(current,c,status);
    AndroidCentralRoute.State after=(AndroidCentralRoute.State)get(t,"state");
    System.out.println("UID_REMOVED status="+status+" phase="+s.phase+" -> "+after.phase+" closing="+get(o,"closing")+" pendingNotifications="+core.diagnosticSnapshot().notifications);
    assertEquals(status!=0,after.phase!=s.phase);
  }
 }

 @Test public void earlyNotification() {
    AncsConsumerCoreV2 core=new AncsConsumerCoreV2();
    AncsSessionTokenV2 session=new AncsSessionTokenV2(new BleRouteEpoch(1,1),1,1);
    core.begin(session);
    byte[] uid1=new byte[]{0,0,1,1,1,0,0,0};
    assertFalse(core.notificationSource(session,uid1,10).stream().anyMatch(e->e.type==AncsConsumerEffectV2.Type.WRITE_CONTROL_POINT));
    assertEquals(1,core.diagnosticSnapshot().early);
    assertTrue(core.subscriptionsReady(session).stream().anyMatch(e->e.type==AncsConsumerEffectV2.Type.WRITE_CONTROL_POINT));
    assertEquals(0,core.diagnosticSnapshot().early);
    System.out.println("EARLY queued=1 writes_before_both=0 dispatched_after_both=true");
 }

 @Test public void descriptorStatus() {
    IphoneTransportStartRequest req=new IphoneTransportStartRequest(new BleRouteEpoch(11,10),
        "AA:BB:CC:DD:EE:FF","11111111-1111-1111-1111-111111111111",true,0,IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY);
    AndroidCentralRoute.State s=AndroidCentralRoute.start(req).state;
    if(s.phase==AndroidCentralRoute.Phase.STARTUP_QUIET)s=AndroidCentralRoute.startupQuietElapsed(s,s.expected,true).state;
    if(s.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE)s=AndroidCentralRoute.deadline(s,s.expected).state;
    assertEquals("CONNECTING",s.phase.name());
    BleRouteToken token=s.expected;
    s=AndroidCentralRoute.connected(s,s.expected,true).state;
    s=AndroidCentralRoute.servicesDiscovered(s,s.expected,new IphoneGattInventoryV2(true,true,true,true,true,true,true,true,true,false)).state;
    GattResultV2 ok=GattResultV2.SUCCESS;
    s=AndroidCentralRoute.peerProof(s,s.expected,new IphoneBlePeerProof(IphoneBleProtocolV2.VERSION,IphoneBleMode.ANDROID_CENTRAL,BlePeerRole.IPHONE_HELPER_PERIPHERAL,"11111111-1111-1111-1111-111111111111",true,true,true),ok).state;
    s=AndroidCentralRoute.routeControlSubscribed(s,s.expected,ok).state;
    s=AndroidCentralRoute.telemetrySubscribed(s,s.expected,ok).state;

    for(boolean ns:new boolean[]{true,false}){
     AndroidCentralRoute.State initial=ns?s:AndroidCentralRoute.notificationSourceSubscribed(s,s.expected,ok).state;
     for(int status:new int[]{5,8,15,12,133}){
      long total=0;int attempts=0;
      GattResultV2 value=GattResultV2.fromAndroidStatus(status);
      AndroidCentralRoute.State current=initial;
      while(attempts<10){
        attempts++;
        BleRouteTransition<AndroidCentralRoute.State> failure=ns?AndroidCentralRoute.notificationSourceSubscribed(current,current.expected,value)
              :AndroidCentralRoute.dataSourceSubscribed(current,current.expected,value);
        current=failure.state;
        if(current.phase==AndroidCentralRoute.Phase.WAIT_AUTHORIZATION)break;
        assertEquals(AndroidCentralRoute.Phase.WAIT_ANCS_RETRY,current.phase);
        for(BleRouteEffect e:failure.effects) if(e.type==BleRouteEffect.Type.ARM_DEADLINE)total+=e.delayMillis;
        current=AndroidCentralRoute.deadline(current,current.expected).state;
        assertEquals(initial.activeOwnerId,current.activeOwnerId);
        assertEquals(initial.phase,current.phase);
      }
      System.out.println("CCCD "+(ns?"NS":"DS")+" status="+status+" result="+value+" responses="+attempts+" elapsed_timer_ms="+total+" phase="+current.phase);
      assertEquals(status==12||status==133?10:1,attempts);
     }
    }
 }
}
