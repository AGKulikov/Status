"""Evaluate the selected-record filter, helper identity lookup and registry acceptance.
Run with python3 -B identity_selection.py /path/to/Status and JDK 21. Synthetic IDs only.
No application preferences, keychain, radio, or actual devices are read or changed.
"""
import subprocess,sys,tempfile
from pathlib import Path
src=Path(sys.argv[1]).resolve()/'app/src/main/java'
p=src/'dezz/status/widget'
v=p/'phone/transport/v2'
a=v/'android'
def method(file,sig):
    s=file.read_text()
    i=s.index(sig)
    end=s.index('{',i)+1; depth=1
    while depth:
        depth+=int(s[end]=='{')-int(s[end]=='}');end+=1
    return s[i:end]
adapter=a/'AndroidIphoneBleStateStoreV2.java'
runtime=(v/'IphoneDualTransportRuntimeV2.java').read_text()
assert 'String helperId = enrolled || helper == null ? "" : helper.toString();' in runtime
assert 'UUID accepted = identities.acceptHelperIdentity(' in runtime
assert 'IphoneTransportErrorV2.Kind.PEER_PROOF_REJECTED' in runtime
transport=(a/'AndroidCentralTransportV2.java').read_text()
assert 'clearStalePendingAfterActiveProof = !enrollmentRecordPending\n                && pendingEnrollmentRecord != null;' in transport
assert 'if (current.helperInstallationId.isEmpty()' in transport or '&& current.helperInstallationId.isEmpty()' in transport
probe="""
import dezz.status.widget.phone.transport.v2.*;
import java.util.UUID;
class IdentitySelection implements IphoneBleIdentityRegistryV2.Store {
    final String first="AA:BB:CC:DD:EE:01", second="AA:BB:CC:DD:EE:02";
    final UUID car=new UUID(0,1), helperA=new UUID(0,2), helperB=new UUID(0,3);
    String active="",pending="";
    final IdentitySelection preferences=this;
    final String PHONE_BLE_V2_HELPER_INSTALLATION_ID_KEY="helper";
    final FakePrefs prefs=new FakePrefs(); static class FakePrefs {
        public String getString(String k,String defaultValue){return defaultValue;}
    };
    public String androidInstallationId(){return car.toString();}
    public boolean commitAndroidInstallationId(String id){throw new AssertionError();}
    public boolean commitHelperInstallationId(String id){throw new AssertionError();}
    public String phoneBleV2PendingEnrollmentRecord(){return pending;}
    public String phoneBleV2EnrollmentRecord(){return active;}
"""
probe+=method(p/'Preferences.java','public String phoneBleV2HelperInstallationId()')
probe+=method(adapter,'public String helperInstallationId()')
probe+=method(adapter,'public boolean hasRouteAEnrollment(')
probe+=method(a/'AndroidCentralTransportV2.java','private static boolean recordMatchesEnrollmentContext(')
probe+="""
    String make(String selected,UUID helper){
        byte[] fixture=new byte[32]; fixture[0]=1;
        return new IphoneLeEnrollmentRecordV2(selected,selected,helper,car,fixture,1L).encode();
    }
    void run(String name,String address,UUID proof,boolean expectedConflict) {
        boolean enrolled=hasRouteAEnrollment(address,androidInstallationId());
        if (!enrolled) throw new AssertionError(name);
        IphoneBleIdentityRegistryV2 ids=new IphoneBleIdentityRegistryV2(this);
        String filter=enrolled?"":ids.learnedHelperIdentity().toString();
        IphoneLeEnrollmentRecordV2 selectedPending=IphoneLeEnrollmentRecordV2.validForSelectedClassic(pending,address);
        if (!recordMatchesEnrollmentContext(selectedPending,address,filter,androidInstallationId())) selectedPending=null;
        IphoneLeEnrollmentRecordV2 selectedActive=IphoneLeEnrollmentRecordV2.validForSelectedClassic(active,address);
        if (!recordMatchesEnrollmentContext(selectedActive,address,filter,androidInstallationId())) selectedActive=null;
        // A successful encrypted peer proof is assumed. The selected-device lookup must match.
        if (selectedPending==null && (selectedActive==null||!selectedActive.helperInstallationId.equals(proof))) throw new AssertionError(name);
        if (selectedPending!=null&&!selectedPending.helperInstallationId.equals(proof)) throw new AssertionError(name);
        boolean conflict=false;
        try { ids.acceptHelperIdentity(proof.toString(),false); }
        catch(IllegalStateException ex) {
            if (!"Helper installation identity conflict".equals(ex.getMessage())) throw ex;
            conflict=true;
        }
        if(conflict!=expectedConflict)throw new AssertionError(name);
        System.out.println(name+" selected_enrollment=true selected_pending="+(selectedPending!=null)+" helper_identity_conflict="+conflict);
    }
    void inspect(){
        active=make(first,helperA);
        run("active_A_only_select_A",first,helperA,false);
        pending=make(first,helperA);
        run("same_phone_A_reenrollment",first,helperA,false);
        pending=make(second,helperB);
        run("active_A_pending_B_select_A",first,helperA,true);
        run("active_A_pending_B_select_B",second,helperB,false);
    }
    public static void main(String[] args){new IdentitySelection().inspect();}
}
"""
with tempfile.TemporaryDirectory(dir=Path(__file__).parent) as d:
    f=Path(d)/'IdentitySelection.java';f.write_text(probe)
    subprocess.run(['javac','-proc:none','-d',d,'-sourcepath',src,str(f)],check=True)
    subprocess.run(['java','-cp',d,'IdentitySelection'],check=True)
