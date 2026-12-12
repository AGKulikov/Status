package lab;
import android.app.Application;
import android.bluetooth.*;
import android.content.Context;
import android.widget.*;
import android.view.*;
import androidx.appcompat.app.AlertDialog;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import dezz.status.widget.PhoneConnectorSettingsActivity;
import dezz.status.widget.WidgetService;
import dezz.status.widget.Preferences;
import dezz.status.widget.R;
import dezz.status.widget.phone.PhoneConnectorController;
import dezz.status.widget.phone.transport.v2.android.AndroidIphoneLeEnrollmentV2;
import dezz.status.widget.phone.transport.v2.IphoneLeEnrollmentRecordV2;
import java.util.*;
import java.lang.reflect.*;

@RunWith(RobolectricTestRunner.class)
@Config(application=Application.class,sdk=28,shadows={RegUiTest.Widget.class,RegUiTest.Prefs.class,RegUiTest.Enrollment.class})
@LooperMode(LooperMode.Mode.PAUSED)
public class RegUiTest {
 static final String ONE="02:00:00:00:00:01",TWO="02:00:00:00:00:02",LE="02:00:00:00:00:03";
 @Implements(value=WidgetService.class,isInAndroidSdk=false)
 public static class Widget {
    static WidgetService svc;
    static List<PhoneConnectorController.LeEnrollmentListener> listeners=new ArrayList<>();
    static int cancels,confirmations;static PhoneConnectorController real;
    @Implementation public static WidgetService getInstance(){return svc;}
    @Implementation public List connectorValueSnapshot(){return Collections.emptyList();}
    @Implementation public void applyPreferences(){}
    @Implementation public boolean beginPhoneLeEnrollment(PhoneConnectorController.LeEnrollmentListener listener){listeners.add(listener);return real==null || real.beginSecureLeEnrollment(listener);}
    @Implementation public void cancelPhoneLeEnrollment(){cancels++;if(real!=null)real.cancelSecureLeEnrollment();}
    @Implementation public boolean confirmPhoneLeEnrollmentSas(boolean ok){confirmations++;return real==null || real.confirmSecureLeEnrollmentSas(ok);}
 }
 @Implements(value=Preferences.class,isInAndroidSdk=false)
 public static class Prefs {
    static String active="",pending="";
    @Implementation public String phoneBleV2EnrollmentRecord(){return active;}
    @Implementation public String phoneBleV2PendingEnrollmentRecord(){return pending;}
 }
 static String record(){
    byte[] k=new byte[32];k[0]=1;
    return new IphoneLeEnrollmentRecordV2(ONE,LE,UUID.randomUUID(),UUID.randomUUID(),k,123L).encode();
 }
 static AndroidIphoneLeEnrollmentV2.Snapshot sas(){
    return new AndroidIphoneLeEnrollmentV2.Snapshot(9L,AndroidIphoneLeEnrollmentV2.Phase.WAITING_FOR_SAS_CONFIRMATION,AndroidIphoneLeEnrollmentV2.ErrorKind.NONE,"12345678","");
 }
 static Object read(Object x,String field)throws Exception{Field f=x.getClass().getDeclaredField(field);f.setAccessible(true);return f.get(x);}
 static Object invoke(Object x,String method)throws Exception{Method f=x.getClass().getDeclaredMethod(method);f.setAccessible(true);return f.invoke(x);}
 @Before public void prep(){
    Prefs.active="";Prefs.pending="";Widget.listeners.clear();Widget.cancels=0;Widget.confirmations=0;Widget.real=null;Enrollment.device=null;Enrollment.starts.clear();Enrollment.closed.clear();Enrollment.confirmed.clear();
    var p=new Preferences(RuntimeEnvironment.getApplication());p.phoneDeviceAddress.set(ONE);p.phoneConnectorEnabled.set(true);
    var a=BluetoothAdapter.getDefaultAdapter();var v=Shadows.shadowOf(a);v.setEnabled(true);v.setState(BluetoothAdapter.STATE_ON);
    var one=a.getRemoteDevice(ONE);var two=a.getRemoteDevice(TWO);var le=a.getRemoteDevice(LE);
    for(BluetoothDevice d:List.of(one,two,le)){
       var z=Shadows.shadowOf(d);z.setBondState(BluetoothDevice.BOND_BONDED);z.setType(d==le?BluetoothDevice.DEVICE_TYPE_LE:BluetoothDevice.DEVICE_TYPE_CLASSIC);
       z.setName(d==one?"iPhone A":d==two?"iPhone B":"iPhone Helper");
    }
    v.setBondedDevices(new LinkedHashSet<>(List.of(one,two,le)));
    Widget.svc=org.robolectric.shadow.api.Shadow.newInstanceOf(WidgetService.class);
 }
 @Test public void choices()throws Exception{
    var c=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).setup();
    List<?> devices=(List<?>)invoke(c.get(),"bondedDevices");System.out.println("choices "+devices.size());
    assertEquals(3,devices.size());
    c.pause().stop().destroy();
 }
 @Test public void oldBinding()throws Exception{
    Prefs.active=record();new Preferences(RuntimeEnvironment.getApplication()).phoneDeviceAddress.set(TWO);
    var c=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).setup();
    assertEquals(TWO,read(c.get(),"selectedDeviceAddress"));
    String status=((TextView)read(c.get(),"leEnrollmentStatus")).getText().toString();
    System.out.println("selected=B validForB="+(IphoneLeEnrollmentRecordV2.validForSelectedClassic(Prefs.active,TWO)!=null)+" shown="+status);
    assertEquals(c.get().getString(R.string.phone_le_enrollment_configured),status);
    c.pause().stop().destroy();
 }
 @Test public void uiRecreate()throws Exception{
    var c=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).setup();
    var old=c.get();
    clickStart(old);
    assertEquals(1,Widget.listeners.size());
    Widget.listeners.get(0).onState(sas());
    AlertDialog d=(AlertDialog)read(old,"leEnrollmentSasDialog");
    assertTrue(d.isShowing());
    c.recreate();
    assertTrue(old.isDestroyed());assertFalse(d.isShowing());assertEquals(0,Widget.cancels);
    Widget.listeners.get(0).onState(sas());
    assertNull(read(c.get(),"leEnrollmentSasDialog"));
    System.out.println("recreated previousDestroyed="+old.isDestroyed()+" cancels="+Widget.cancels+" listeners="+Widget.listeners.size()+" newDialog=false");
    c.pause().stop().destroy();
 }
 @Test public void paused()throws Exception{
    var c=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).setup();
    clickStart(c.get());assertEquals(1,Widget.listeners.size());
    c.pause().stop();
    Widget.listeners.get(0).onState(sas());
    AlertDialog d=(AlertDialog)read(c.get(),"leEnrollmentSasDialog");
    System.out.println("paused cancels="+Widget.cancels+" dialogShowing="+d.isShowing());
    assertTrue(d.isShowing());assertEquals(0,Widget.cancels);c.destroy();
 }

 @Test public void doubleRequest()throws Exception{
    var c=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).setup();
    clickStart(c.get());clickStart(c.get());
    System.out.println("double-click UI requests="+Widget.listeners.size());
    assertEquals(2,Widget.listeners.size());c.pause().stop().destroy();
 }
 @Test public void leaving()throws Exception{
    var c=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).setup();
    clickStart(c.get());assertEquals(1,Widget.listeners.size());
    c.get().finish();assertTrue(c.get().isFinishing());
    c.pause().stop().destroy();assertEquals(1,Widget.cancels);
    System.out.println("finish cancels="+Widget.cancels);
 }
 @Test public void sameActivityNoRefresh()throws Exception{
    var c=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).setup();
    c.pause().stop();Prefs.active=record();c.restart().resume();
    String displayed=((TextView)read(c.get(),"leEnrollmentStatus")).getText().toString();
    String real=(String)invoke(c.get(),"leEnrollmentSummary");
    System.out.println("onResume UI stale="+!real.equals(displayed));assertNotEquals(real,displayed);
    c.pause().stop().destroy();
 }

 @Implements(value=AndroidIphoneLeEnrollmentV2.class,isInAndroidSdk=false)
 public static class Enrollment {
    @RealObject AndroidIphoneLeEnrollmentV2 instance;
    static String device;static List<AndroidIphoneLeEnrollmentV2> starts=new ArrayList<>(),closed=new ArrayList<>(),confirmed=new ArrayList<>();
    @Implementation public void start(String selected,UUID id){starts.add(instance);device=selected;}
    @Implementation public void close(){closed.add(instance);}
    @Implementation public void confirmMatchingSas(boolean matches){confirmed.add(instance);}
 }
 static void write(Object x,String field,Object value)throws Exception{Field f=x.getClass().getDeclaredField(field);f.setAccessible(true);f.set(x,value);}
 static void controller()throws Exception{
    var a=RuntimeEnvironment.getApplication();var p=new Preferences(a);
    var pc=new PhoneConnectorController(a,p,new dezz.status.widget.integration.ConnectorValueRegistry());
    Widget.real=pc;
    var cfg=Class.forName("dezz.status.widget.phone.PhoneConnectorController$Config").getDeclaredMethod("from",Preferences.class);
    cfg.setAccessible(true);
    write(pc,"config",cfg.invoke(null,p));write(pc,"running",true);
    write(pc,"worker",new android.os.Handler(android.os.Looper.getMainLooper()));
    write(pc,"selectedAddress",ONE);
    write(pc,"selectedDevice",BluetoothAdapter.getDefaultAdapter().getRemoteDevice(ONE));
    write(pc,"hfpConnected",true);
 }
 static void idle(){Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();}
 @Test public void delayedWorkerTwoClicks()throws Exception{
    var c=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).setup();
    controller();clickStart(c.get());clickStart(c.get());idle();
    System.out.println("delayed worker enrollment starts="+Enrollment.starts.size());assertEquals(2,Enrollment.starts.size());
    assertNotSame(Enrollment.starts.get(0),Enrollment.starts.get(1));
    AndroidIphoneLeEnrollmentV2.Listener first=(AndroidIphoneLeEnrollmentV2.Listener)read(Enrollment.starts.get(0),"listener");
    first.onEnrollmentState(sas());
    AlertDialog dialog=(AlertDialog)read(c.get(),"leEnrollmentSasDialog");assertTrue(dialog.isShowing());
    dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();idle();
    System.out.println("SAS first dialog forwarded to second object="+(Enrollment.confirmed.get(0)==Enrollment.starts.get(1)));
    assertSame(Enrollment.starts.get(1),Enrollment.confirmed.get(0));
    c.pause().stop().destroy();
 }
 @Test public void delayedWorkerFinish()throws Exception{
    var c=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).setup();
    controller();clickStart(c.get());
    c.get().finish();assertTrue(c.get().isFinishing());
    c.pause().stop().destroy();
    int atDestroy=Enrollment.starts.size();idle();
    System.out.println("destroy before worker cancels="+Widget.cancels+" startsBefore="+atDestroy+" startsAfter="+Enrollment.starts.size()+" closes="+Enrollment.closed.size());
    assertEquals(1,Widget.cancels);assertEquals(0,atDestroy);assertEquals(1,Enrollment.starts.size());assertEquals(0,Enrollment.closed.size());
 }

 static View button(View v,String title){
   if(v instanceof TextView && title.contentEquals(((TextView)v).getText()))return v;
   if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View x=button(g.getChildAt(i),title);if(x!=null)return x;}}
   return null;
 }
 static void clickStart(PhoneConnectorSettingsActivity a)throws Exception{
    View b=button(a.getWindow().getDecorView(),a.getString(R.string.phone_le_enrollment_start));assertNotNull(b);assertTrue(b.isEnabled());assertTrue(b.performClick());
 }
 @Test public void forgetOffline()throws Exception{
    Widget.svc=null;
    var a=RuntimeEnvironment.getApplication();var p=new Preferences(a);
    var disk=(android.content.SharedPreferences)read(p,"prefs");
    String key="phoneBleV2EnrollmentRecord";
    disk.edit().putString(key,"synthetic").commit();
    assertTrue(disk.contains(key));
    var c=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).setup();
    invoke(c.get(),"forgetLeEnrollment");
    var draft=(android.content.SharedPreferences)read(read(c.get(),"preferences"),"prefs");
    System.out.println("forgot without service draft="+draft.contains(key)+" saved="+disk.contains(key));
    assertFalse(draft.contains(key));assertTrue(disk.contains(key));
    c.pause().stop().destroy();
    assertTrue(disk.contains(key));
 }
 @Test public void serviceDeferredConfig()throws Exception{
    var c=Robolectric.buildActivity(PhoneConnectorSettingsActivity.class).setup();
    controller();
    write(c.get(),"selectedDeviceAddress",TWO);
    clickStart(c.get());idle();
    String saved=new Preferences(RuntimeEnvironment.getApplication()).phoneDeviceAddress.get();
    System.out.println("deferred reconfiguration savedNew="+TWO.equals(saved)+" startedOld="+ONE.equals(Enrollment.device));
    assertEquals(TWO,saved);assertEquals(ONE,Enrollment.device);
    c.pause().stop().destroy();
 }
}