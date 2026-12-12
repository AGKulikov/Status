"""Standalone extraction for 3fea6e8. Use repeat.sh to isolate the generated Java fixture."""
import os,subprocess
from pathlib import Path
src=Path(os.environ['P']);v2=Path(os.environ['V']);home=Path(__file__).parent
ctrl=(src/'PhoneConnectorController.java').read_text()
def method(text,sig):
    a=text.index(sig);b=text.find('{',a);n=1
    while n:
        b+=1;n+=(text[b]=='{')-(text[b]=='}')
    return text[a:b+1]
old=(home/'Order.java').read_text().split('public static void main(')[0]
old=old.replace('static int IPHONE_PERIPHERAL=0;', 'static int IPHONE_PERIPHERAL=0,IPHONE_CENTRAL=1;').replace('static class Config {','static class Config {RoleHolder phoneBleRole=new RoleHolder();').replace('void requestSameModeRecovery(){}','int retry;void requestSameModeRecovery(){retry++;}').replace('static class Fake {','static class Fake {void reset(){}boolean onCoordinatorActive(boolean a,Object o){return false;}')
txt=old+"""
 @interface Nullable {}
 static class RoleHolder{int get(){return 0;}void set(int n){}}
 static class IphoneTransportErrorV2{ enum Kind{BOND_TRANSPORT_UNAVAILABLE,PEER_PROOF_REJECTED} Kind kind;boolean retryable=false;}
 static class IphoneDualTransportStatusV2 {Object desiredMode,activeMode,switchFailure;String detail="TARGET_START_FAILED";IphoneTransportStatusV2 routeStatus;BleRoleSwitchReducer.Phase switchPhase=BleRoleSwitchReducer.Phase.FAILED;}
 static class IphoneTransportStatusV2{Object epoch,lifecycle;}
 static class IphoneTransportLifecycle{static final int READY=1;}
 static class IphoneBleMode{static final int ANDROID_PERIPHERAL=1;}
 static class BleRoleSwitchReducer {enum Phase{ACTIVE,CLOSED,FAILED,FREEZING}}
 IphoneTransportStatusV2 latestV2RouteStatus;
 String redactedDiagnostic(String s){return s;}
 String preserveTypedV2Failure(long l,String s){return s;}
 void updateAncsPresenceLocked(boolean b){}
 void applyV2RouteStatus(long t,IphoneTransportStatusV2 x){}
 void onError(IphoneTransportErrorV2 error) {
 """+method(ctrl,"if (!error.retryable)")+"}\n"+method(ctrl,'private void applyV2DualStatus(').replace('dezz.status.widget.phone.transport.switching.BleRoleSwitchReducer.Phase','BleRoleSwitchReducer.Phase')+"""
 public static void main(String[] args){
  for(var kind:IphoneTransportErrorV2.Kind.values()){
    Order o=new Order();o.running=true;o.generation=1;o.config=o.prefs;o.ancsRuntimeV2=new IphoneDualTransportRuntimeV2();
    o.ancsRecoveryRoute=IphoneTransportRecoveryStateV2.PROGRESSING;
    o.classicAncsRecovery=ClassicAncsRecoveryPolicy.observe(o.classicAncsRecovery,true,o.ancsRecoveryRoute,0).state;
    o.hfpConnected=true;
    IphoneTransportErrorV2 e=new IphoneTransportErrorV2();e.kind=kind;
    o.onError(e);
    String init=o.ancsStatus;
    o.applyV2DualStatus(1,1,new IphoneDualTransportStatusV2());
    log("kind="+kind+" retryable="+e.retryable+" initial="+init+" required="+o.nonRetryableEnrollmentRequired+" final="+o.ancsStatus+" recoveryCalls="+o.ancsRuntimeV2.retry);
    if(o.ancsRuntimeV2.retry!=1)throw new AssertionError();
  }
 }
}
"""
tmp=home/'Order.java';tmp.write_text(txt.replace('Object desiredMode,activeMode,switchFailure;', 'int desiredMode,activeMode,switchFailure;').replace('Object epoch,lifecycle;', 'Object epoch;int lifecycle;'))
subprocess.run(['javac','-cp',str(home),'-d',str(home),str(tmp)],check=True)
subprocess.run(['java','-cp',str(home),'Order'],check=True)
