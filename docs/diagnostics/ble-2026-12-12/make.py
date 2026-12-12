"""Standalone extraction for 3fea6e8. Use repeat.sh to isolate the generated Java fixture."""
import os,subprocess
from pathlib import Path
src=Path(os.environ['P'])
v2=Path(os.environ['V'])
ctrl=(src/'PhoneConnectorController.java').read_text()
def method(sig):
    a=ctrl.index(sig)
    b=ctrl.find('{',a)
    n=1
    while n:
        b+=1;n+=(ctrl[b]=='{')-(ctrl[b]=='}')
    return ctrl[a:b+1]
home = Path(__file__).parent
tmp=home/'Order.java'
txt="""
import dezz.status.widget.phone.transport.v2.*;
import dezz.status.widget.phone.PhoneConnectorPolicy;
import java.util.*;
public class Order {
 @interface NonNull {}
 static class SystemClock {static long elapsedRealtime(){return now;}}
 static class Handler {
    Handler(){} Handler(Object o){}
    void post(Runnable r){postDelayed(r,0);}void postDelayed(Runnable r,long ms){q.add(new Event(now+ms,serial++,r));}
    void removeCallbacks(Runnable t){q.removeIf(e->e.r==t);}
 }
 record Event(long t,long s,Runnable r){}
 static long now,serial;static PriorityQueue<Event> q=new PriorityQueue<>(Comparator.comparingLong(Event::t).thenComparingLong(Event::s));
 static void process(long until){while(!q.isEmpty()&&q.peek().t<=until){Event e=q.remove();now=e.t;e.r.run();}now=until;}
 static void log(String s){System.out.println(now+" "+s);}
 static class HandlerThread{HandlerThread(String s){} void start(){} Object getLooper(){return this;}}
 static class BluetoothProfile{static final int A2DP=2;}
 static class BluetoothDevice{}
 static class BluetoothAdapter {boolean isEnabled(){return true;}}
 static class PhoneConnectionJournal{static void append(String k,String s){if(k.equals("classic-ancs")||k.equals("controller"))log(k+" "+s);}}
 static class PhoneBleRole {static int IPHONE_PERIPHERAL=0;static String diagnosticName(int i){return ""+i;}}
 static class PhoneOemConnectionBridge {
  static int fails;
  static class RequestResult{
   boolean ok=--fails<0;
   String diagnosticCode(){return ""+ok;}
   boolean accepted(){return ok;}boolean retryable(){return true;}
  }
  static RequestResult requestStockConnection(Object ctx,String a){var result=new RequestResult();log("ECARX accepted="+result.ok);return result;}
 }
 static int PROFILE_HEADSET_CLIENT,PROFILE_MAP_CLIENT;
 static class Preferences{Preferences(Object o){} Flag adbBluetoothReconnect=new Flag();static class Flag{boolean get(){return true;}}}
 static class Config {boolean enabled=true,messagesEnabled=false,experimentalRouteBEnabled=true;String deviceAddress="test";
    int bleRole=0;boolean transportNeeded(){return enabled;}String signature(){return ""+bleRole;}
    String signatureWithoutBleRole(){return "-";}
    static Config from(Object p){return (Config)p;}}
 static class IphoneDualTransportRuntimeV2{void requestSameModeRecovery(){} void selectedPhonePresent(){}void requestMode(int i){}}
 static class Fake {
    void credentialsChanged(){}void setLiveActivityProviderReady(boolean b){}boolean isReady(){return true;}
    void onClassicConnectionChanged(boolean b){}void onRadioChanged(boolean b){}
 }
 static class PackageReplaceBleRecoveryGate{static long wait;static long remainingQuietMillis(Object ctx){return wait;}}
 static class AncsStartupTrace{enum Event{CONTROLLER_RECONFIGURE,SESSION_QUEUED,SESSION_STARTED,SESSION_CANCELLED}}
 static class AncsStartupDiagnostics{static void mark(Object...a){}}
 Object lifecycleLock=new Object(),context=new Object();
 Fake carRemote=new Fake(),liveActivityPush=new Fake(),v2ReadinessGate=new Fake();
 String selectedAddress="",selectedName="",smsStatus="",ancsStatus="",stockConnectionStatus="",lastTypedV2Error="",nonRetryableEnrollmentAddress="",signature="",lastError="";
 boolean stockConnectionRequestInProgress,running,ancsReady,v2SwitchInProgress,aclConnected,a2dpConnected,hfpConnected,mapConnected,gattConnected,connected,bredrAclConnected,leEnrollmentActive,nonRetryableEnrollmentRequired,ancsTransportStartPending;
 Handler mainHandler=new Handler(),worker;
 HandlerThread workerThread;
 Runnable stockConnectionTask;
 BluetoothDevice selectedDevice;
 Config config,prefs=new Config();
 IphoneDualTransportRuntimeV2 ancsRuntimeV2;
 IphoneTransportRecoveryStateV2 ancsRecoveryRoute=IphoneTransportRecoveryStateV2.NO_OWNER;
 ClassicAncsRecoveryPolicy.State classicAncsRecovery=ClassicAncsRecoveryPolicy.State.initial();
 int reconnectAttempt,stockConnectionAttempt;
 long generation,nextAncsTransportSession,activeAncsTransportSession,lastTypedV2ErrorTransportSession,startedAt=-1;int startedRole=-1;
 boolean isCurrent(long t){return isCurrentLocked(t);}
 void runIfCurrent(long t,Runnable r){synchronized(lifecycleLock){if(isCurrentLocked(t))r.run();}}
 void closeAncsTransport(){ancsRuntimeV2=null;ancsTransportStartPending=false;ancsRecoveryRoute=IphoneTransportRecoveryStateV2.NO_OWNER;}
 void stopLocked(String s){generation++;running=false;}
 void startV2RuntimeOnMain(long token,long s,String address,int role,boolean allow){log("START_V2_ENTER with stock pending="+stockConnectionRequestInProgress+" role="+role);startedAt=now;startedRole=role;ancsRuntimeV2=new IphoneDualTransportRuntimeV2();}
 void clearRuntimeState(String s){selectedDevice=null;classicAncsRecovery=ClassicAncsRecoveryPolicy.State.initial();ancsRecoveryRoute=IphoneTransportRecoveryStateV2.NO_OWNER;cancelStockConnectionRequest();}
 void clearHelperTelemetry(){} void refreshBatteryValues(){} void select(){}void publishSnapshot(long t){} void resetAncsSession(long t,String s){} void ensureNotificationChannel(){}
 void persistCurrentTelemetry(){}void registerBluetoothReceiver(long t){} void cancelDeviceRescan(){}void scheduleDeviceRescan(long token){}
 void restoreRetainedTelemetry(String s){} void readInitialDeviceBattery(BluetoothDevice d){}
 void startOemPowerObservation(long t,String a){}void queryInitialProfileState(long t,BluetoothAdapter b,int p){}void restartHfpStateBackfill(long t){}
 void clearDisconnectedData(long t){}void updatePresenceLocked(boolean n){}void updateMessageAvailability(){}
 void scheduleClassicAncsRecoveryWakeup(long t,long g,long d){} void cancelClassicAncsRecoveryWakeup(){}
 long jitterRecoveryDelay(long m){return m;}
 int v2Mode(int i){return i;}
 BluetoothAdapter bluetoothAdapter(){return new BluetoothAdapter();}
 BluetoothDevice selectBondedPhone(BluetoothAdapter a,String d){return new BluetoothDevice();}
 String maskedAddress(String s){return "";}String safeAddress(BluetoothDevice d){return "test";} String safeName(BluetoothDevice d){return "test";}
 """
for sig in ['public void reconfigure(', 'private void startSession(', 'public boolean reconnectForDiagnostics(', 'private void selectAndConnect(', 'private void updateConnected(', 'private void reconcileClassicAncsRecovery(', 'private boolean classicProfileConnected(', 'private void applyClassicAncsRecoveryTransition(', 'private void ensureGatt(', 'private void ensureV2Runtime(', 'private void beginStockConnectionRequest(', 'private void performStockConnectionRequest(', 'private void cancelStockConnectionRequest(', 'private boolean isCurrentLocked(']:
    txt+=method(sig)+'\n'
txt+="""
 public static void main(String[] args){
  for(int m=0;m<4;m++){
   System.out.println("case"+m);
   Order o=new Order();q.clear();now=0;PhoneOemConnectionBridge.fails=m==0?2:0;PackageReplaceBleRecoveryGate.wait=m==0?0:8000;
   o.reconfigure();
   if(m==2){process(1000);o.reconnectForDiagnostics();}
   if(m==3){process(1000);o.prefs=new Config();o.prefs.bleRole=1;o.reconfigure();}
   process(6100);log("started="+o.startedAt+" stock_in_progress="+o.stockConnectionRequestInProgress);
   if(m==0&&o.startedAt!=0||m==1&&o.startedAt!=-1||m==2&&o.startedAt!=3500)throw new AssertionError();
   process(8100);log("requested="+o.prefs.bleRole+" startedRole="+o.startedRole+" config="+o.config.bleRole+" signature="+o.signature);
   if(m==3&&o.startedRole!=0)throw new AssertionError();
  }
 }
}
"""
tmp.write_text(txt)
anno=home/'Nullable.java';anno.write_text('package androidx.annotation; public @interface Nullable {}')
subprocess.run(['javac','-d',str(home),str(tmp),str(anno),str(src/'PhoneConnectorPolicy.java'),str(v2/'ClassicAncsRecoveryPolicy.java'),str(v2/'IphoneTransportRecoveryStateV2.java')],check=True)
subprocess.run(['java','-cp',str(home),'Order'],check=True)
