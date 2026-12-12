import java.util.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import dezz.status.widget.phone.transport.v2.*;
import static dezz.status.widget.phone.transport.v2.IphoneLeEnrollmentProtocolV2.*;

public class StoreCheck {
 @interface NonNull {}
 static class Log {static void e(String t,String s,Exception x){} static void w(String t,String s,Exception x){}}
 static class SecretStore {
    static boolean locked;
    static String encrypt(Object c,String s){return "v1:"+s;}
    static String decrypt(Object c,String s){if(locked)throw new IllegalStateException();return s.substring(3);}
 }
 // Deliberately model only storage state transitions. No real preferences or Keystore access.
 static class Memory {
    Map<String,String> values=new HashMap<>();
    String getString(String k,String d){return values.getOrDefault(k,d);}
    Edit edit(){return new Edit();}
    class Edit {
      Map<String,String> writes=new HashMap<>();
      Edit putString(String k,String v){writes.put(k,v);return this;}
      Edit remove(String k){writes.put(k,null);return this;}
      boolean commit(){writes.forEach((k,v)->{if(v==null)values.remove(k);else values.put(k,v);});return true;}
    }
 }
 static class Preferences {
    Memory prefs=new Memory(); Object appContext;
    /*PREFERENCES*/
 }
 static class BluetoothGatt {static final int GATT_SUCCESS=0;}
 static class BluetoothGattCharacteristic {}
 static class Owner {BluetoothGatt gatt=new BluetoothGatt();}
 static class Pending {Object routeToken;}
 static class IphoneTransportErrorV2 {enum Kind {PEER_PROOF_REJECTED}}
 enum RoutineStage {NONE,CONFIRM_WRITE}
 static class Route {
    Preferences preferences;
    Owner owner=new Owner();
    Pending pending=new Pending();
    IphoneLeEnrollmentRecordV2 pendingEnrollmentRecord,activeEnrollmentRecord,enrollmentRecord;
    boolean enrollmentRecordPending,clearStalePendingAfterActiveProof,routineMtuReady;
    RoutineSession routineSession; RoutineStage routineStage;
    Object routineRouteToken,pendingMtuDiscoveryToken;
    byte[] routineHello,routineConfirm;
    String result;
    Route(Preferences p,String classic,String helper) {
        preferences=p;installEnrollmentRecords(readEnrollmentRecords(classic,helper));
    }
    boolean writeRoutineC4(BluetoothGattCharacteristic c,byte[] challenge){return true;}
    void failRoutine(String reason){result="BAD_PROOF";}
    void failRoutineTransport(String reason){result="BAD_TRANSPORT";}
    void failEnrolledRoute(Object token,IphoneTransportErrorV2.Kind kind,String detail){result=kind.name();}
    /*ROUTE*/
    void finish(Object proof){
        /*PROMOTE*/
        result=(proof==null?"NO_H":"OK");
    }
    // C4 uses synthetic test identities only, no Bluetooth or network. Success of the H read is an input.
    String cycle(IphoneLeEnrollmentRecordV2 helper,boolean h, Runnable between) throws Exception {
       resetRoutineConnectionState();result="NO_RECORD";owner=new Owner();
       if(enrollmentRecord==null)return result;
       routineHello=encodeRoutineHello(UUID.fromString(preferences.phoneBleV2AndroidInstallationId()),testNonce());
       byte[] n=testNonce(),data=authCore(KIND_ROUTINE_PROOF,helper.helperInstallationId,n);
       byte[] reply=concat(data,hmacSha256(helper.copyLongTermKey(),domain,routineHello,data,ascii("routine-proof")));
       handleRoutineProofRead(owner.gatt,new BluetoothGattCharacteristic(),reply,0);
       if(routineSession==null)return result;
       byte[] header=authCore(KIND_ROUTINE_ACK,helper.helperInstallationId,n);
       byte[] ack=concat(header,hmacSha256(helper.copyLongTermKey(),domain,routineHello,reply,routineConfirm,header,ascii("helper-ack")));
       if(!routineSession.verifyAck(routineConfirm,ack))throw new AssertionError("ack");
       routineSession.destroy();routineSession=null;
       if(between!=null)between.run();
       finish(h?new Object():null);return result;
    }
 }
 static final byte[] domain=ascii("NATRO-F201-ENROLLMENT-V1");
 static byte[] ascii(String s){return s.getBytes(StandardCharsets.US_ASCII);}
 static int nonceCounter=0;
 static byte[] testNonce(){byte[] n=new byte[16];Arrays.fill(n,(byte)++nonceCounter);return n;}
 static String car="00:00:00:00:01:01",other="00:00:00:00:01:02",le="00:00:00:00:02:01";
 static UUID android=new UUID(1,1),app=new UUID(1,2),helper=new UUID(1,3),alt=new UUID(1,4);
 static IphoneLeEnrollmentRecordV2 record(int i) {
    byte[] key=new byte[32];Arrays.fill(key,(byte)i);
    return new IphoneLeEnrollmentRecordV2(car,le,helper,android,key,i);
 }
 static Preferences initial(){Preferences p=new Preferences();p.commitPhoneBleV2AndroidInstallationId(android.toString());return p;}
 static Route fresh(Preferences p){return new Route(p,car,"");}
 static int count=0;
 static void expect(String name,boolean check,String detail){
   if(!check)throw new AssertionError(name);count++;System.out.println(name+","+detail);
 }
 public static void main(String[] args)throws Exception{
    var a=record(1);var b=record(2);var c=record(3);
    Preferences p=initial();
    System.out.println("case,observation");
    expect("empty",!fresh(p).hasRouteAEnrollment(car,android.toString()),"no_enrollment");
    expect("first_stage",p.beginPhoneBleV2EnrollmentCommit(a.encode())&&p.phoneBleV2EnrollmentRecord().isEmpty(),"pending_only");
    expect("mismatch_commit",!p.completePhoneBleV2EnrollmentCommit(b.encode())&&p.phoneBleV2EnrollmentRecord().isEmpty(),"rejected");
    expect("normal_commit",p.completePhoneBleV2EnrollmentCommit(a.encode())&&a.encode().equals(p.phoneBleV2EnrollmentRecord())&&p.phoneBleV2PendingEnrollmentRecord().isEmpty(),"active_only");
    Route r=fresh(p);
    expect("normal_restart",r.hasRouteAEnrollment(car,android.toString())&&r.cycle(a,true,null).equals("OK"),"ok");
    expect("normal_retry",r.cycle(a,true,null).equals("OK"),"ok");
    expect("wrong_classic",!r.hasRouteAEnrollment(other,android.toString())&&new Route(p,other,"").enrollmentRecord==null,"rejected");
    expect("wrong_installation",!r.hasRouteAEnrollment(car,app.toString())&&!Route.recordMatchesEnrollmentContext(a,car,"",app.toString()),"rejected");
    expect("conflicting_helper",new Route(p,car,alt.toString()).enrollmentRecord==null,"rejected");
    expect("wrong_proof",r.cycle(c,true,null).equals("BAD_PROOF"),"rejected");
    p.beginPhoneBleV2EnrollmentCommit(b.encode());
    r=fresh(p);
    expect("failed_H",r.cycle(b,false,null).equals("NO_H")&&b.encode().equals(p.phoneBleV2PendingEnrollmentRecord())&&a.encode().equals(p.phoneBleV2EnrollmentRecord()),"pending_retained");
    expect("rollback_active",r.cycle(a,true,null).equals("OK")&&a.encode().equals(p.phoneBleV2EnrollmentRecord())&&p.phoneBleV2PendingEnrollmentRecord().isEmpty(),"active_restored");
    expect("rollback_cache",r.pendingEnrollmentRecord!=null,"stale_pending_in_memory");
    p.beginPhoneBleV2EnrollmentCommit(b.encode());
    r=fresh(p);
    expect("recover_pending",r.cycle(b,true,null).equals("OK")&&b.encode().equals(p.phoneBleV2EnrollmentRecord())&&p.phoneBleV2PendingEnrollmentRecord().isEmpty(),"active_promoted");
    expect("promoted_cache",b.equals(r.pendingEnrollmentRecord)&&a.equals(r.activeEnrollmentRecord),"stale_both_slots");
    String retry=r.cycle(b,true,null);
    expect("second_link_same_epoch",retry.equals("PEER_PROOF_REJECTED")&&b.encode().equals(p.phoneBleV2EnrollmentRecord()),retry);
    expect("second_link_new_epoch",fresh(p).cycle(b,true,null).equals("OK"),"ok");
    Preferences pristine=initial();pristine.beginPhoneBleV2EnrollmentCommit(a.encode());
    r=fresh(pristine);
    expect("interrupted_first_enrollment",r.cycle(a,true,null).equals("OK")&&r.cycle(a,true,null).equals("PEER_PROOF_REJECTED"),"second_link_rejected");
    // Separate hypothetical control. Only the test synchronizes the in-memory snapshot after success.
    Preferences fixed=initial();fixed.beginPhoneBleV2EnrollmentCommit(a.encode());
    Route x=fresh(fixed);
    if(!x.cycle(a,true,null).equals("OK"))throw new AssertionError("control promotion");
    x.installEnrollmentRecords(new Route.EnrollmentRecords(null,x.enrollmentRecord,""));
    expect("model_sync_snapshot",x.cycle(a,true,null).equals("OK")&&x.activeEnrollmentRecord.equals(a)&&x.pendingEnrollmentRecord==null,"same_epoch_retry_ok");
    fixed.beginPhoneBleV2EnrollmentCommit(b.encode());
    x=fresh(fixed);
    if(!x.cycle(a,true,null).equals("OK"))throw new AssertionError("control rollback");
    x.installEnrollmentRecords(new Route.EnrollmentRecords(null,x.enrollmentRecord,""));
    expect("model_sync_rollback",x.cycle(a,true,null).equals("OK")&&x.cycle(b,true,null).equals("BAD_PROOF"),"active_only_after_rollback");
    SecretStore.locked=true;
    expect("key_unavailable",!fresh(p).hasRouteAEnrollment(car,android.toString())&&fresh(p).enrollmentRecord==null,"looks_absent");
    SecretStore.locked=false;
    expect("key_available",fresh(p).hasRouteAEnrollment(car,android.toString())&&fresh(p).cycle(b,true,null).equals("OK"),"valid_after_reload");
    p.commitPhoneBleV2HelperInstallationId(helper.toString());
    p.beginPhoneBleV2EnrollmentCommit(a.encode());
    expect("forget",p.clearPhoneBleV2EnrollmentRecord()&&p.phoneBleV2HelperInstallationId().isEmpty()&&p.phoneBleV2PendingEnrollmentRecord().isEmpty()&&p.phoneBleV2EnrollmentRecord().isEmpty()&&p.phoneBleV2AndroidInstallationId().equals(android.toString()),"both_cleared_android_id_retained");
    System.out.println("total,"+count);
 }
}
