"""Standalone extraction for 3fea6e8. Use repeat.sh to isolate the generated Java fixture."""
import os,subprocess
from pathlib import Path
src=Path(os.environ['P']);v2=Path(os.environ['V'])
ctrl=(src/'PhoneConnectorController.java').read_text()
transport=(v2/'android/AndroidCentralTransportV2.java').read_text()
runtime=(v2/'IphoneDualTransportRuntimeV2.java').read_text()
def method(text,sig):
    a=text.index(sig);b=text.find('{',a);n=1
    while n:
        b+=1;n+=(text[b]=='{')-(text[b]=='}')
    return text[a:b+1]
home = Path(__file__).parent
tmp=home/'Radio.java'
txt="""
package dezz.status.widget.phone.transport.v2.android;
import java.util.Objects;
public class Radio {
record BleRouteEpoch(int e){}
record Intent(int state){int getIntExtra(String a,int def){return state<0?def:state;}}
static class BluetoothAdapter {static final int STATE_OFF=10,STATE_ON=12;
 static final String ACTION_STATE_CHANGED="STATE_CHANGED",EXTRA_STATE="X";}
static class Stub {void onRadioChanged(boolean b){} void routeUnavailable(){}void clearFor(BleRouteEpoch e){}void post(Runnable r){r.run();}}
Stub v2ReadinessGate=new Stub(), carRemote=new Stub(),enrolledRecovery=new Stub(),main=new Stub();
Object latestV2RouteStatus,selectedDevice,owner;int closeCount;
void selectAndConnect(long t){} void resetAncsSession(long t,String s){} void updateAncsPresenceLocked(boolean b){}
void invalidateSelectedPhone(long t,String s,boolean b){}
void cancelAllTimers(){}void stopBootstrapScanForFreeze(){}void finishGattClose(){closeCount++;}void maybeCompleteTeardown(){}
boolean ingressFrozen,radioResetProven,selectedPhonePresencePending;
BleRouteEpoch radioOffTerminalEpoch,deferredStopTerminalEpoch;
static class BleRouteTransition<T> {boolean accepted=true;}
static class AndroidCentralRoute {
 static class State{BleRouteEpoch epoch=new BleRouteEpoch(1);}
 static BleRouteTransition<State> radioOff(State s,BleRouteEpoch epoch){return new BleRouteTransition<>();}
}
AndroidCentralRoute.State state=new AndroidCentralRoute.State();
void apply(BleRouteTransition<?> tr){}
IphoneDualTransportRuntimeV2 ancsRuntimeV2=new IphoneDualTransportRuntimeV2();
class IphoneDualTransportRuntimeV2{
 class Config {boolean externallyManagedRecovery=true;Config withRadioEnabled(boolean b){return this;}}
 class Slot {Radio transport=Radio.this;int routeOwner=1;boolean terminalObserved;}
 class Owner{}
 enum Phase {ACTIVE,STARTING,FAILED}
 class Coord {Coord state(){return this;} Phase phase(){return Phase.ACTIVE;}
 Owner sourceOwner(){return null;}Owner targetOwner(){return null;}
 void onRadioOrPowerLoss(Owner o,long millis){} boolean canRetryFailed(){return false;}}
 boolean closed,initialized=true,pendingPreInitializeRadioEnabled,pendingSelectedPhonePresence;
 Config config=new Config();Coord coordinator=new Coord();Slot slot=new Slot();
 void enqueue(Runnable r){r.run();}long now(){return 0;}
 BleRouteEpoch routeEpoch(int e){return new BleRouteEpoch(e);}
 void requestSameModeRecoveryOnSerialized(){}void publishDualStatus(String s){}void startTarget(Owner o){}
 """+method(runtime,'public void radioChanged(boolean enabled)')+"""
}
"""+method(transport,'public void radioOff(BleRouteEpoch epoch)')+"""
void adapterIntent(Intent intent){
 long token=1;String action="STATE_CHANGED";
"""+method(ctrl,'if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(action))')+"""
}
public static void main(String[] args){
 for(int s:new int[]{12,10,11,13,-1,99}){
   ProcessGattRegistrationGateV2.radioReset();
   Radio r=new Radio();r.owner=new Object();
   if(!ProcessGattRegistrationGateV2.tryAcquire(r.owner))throw new AssertionError();
   if(s==99)r.radioOff(new BleRouteEpoch(0));else r.adapterIntent(new Intent(s));
   boolean held=ProcessGattRegistrationGateV2.owns(r.owner);
   System.out.println("state="+s+" held="+held+" resetProven="+r.radioResetProven+" closing="+r.closeCount);
   if(held!=(s==12))throw new AssertionError();
 }
}
}
"""
tmp.write_text(txt)
subprocess.run(['javac','-d',str(home),str(tmp),str(v2/'android/ProcessGattRegistrationGateV2.java')],check=True)
subprocess.run(['java','-cp',str(home),'dezz.status.widget.phone.transport.v2.android.Radio'],check=True)
