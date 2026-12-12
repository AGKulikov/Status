"""Portable replay of Natro enrollment record selection and recovery with synthetic test inputs only."""
from pathlib import Path
import tempfile,subprocess,sys,hashlib
home=Path(__file__).resolve().parent
root=Path(sys.argv[1]).resolve()
src=root/'app/src/main/java'
widget=src/'dezz/status/widget'
v=widget/'phone/transport/v2'
a=v/'android/AndroidCentralTransportV2.java'
store=v/'android/AndroidIphoneBleStateStoreV2.java'
prefs=widget/'Preferences.java'
paths=[a,store,prefs,v/'IphoneLeEnrollmentProtocolV2.java',v/'IphoneLeEnrollmentRecordV2.java']
digest=''.join(hashlib.sha256(f.read_bytes()).hexdigest()+'  '+f.relative_to(root).as_posix()+'\n' for f in paths)
if (home/'inputs.sha256').exists():assert digest==(home/'inputs.sha256').read_text()
else:(home/'inputs.sha256').write_text(digest)
def method(f,sig):
 s=f.read_text();i=s.index(sig);j=s.index('{',i);n=1
 while n:
  j+=1;n+=(s[j]=='{')-(s[j]=='}')
 return s[i:j+1]
def between(f,left,right):
 s=f.read_text();i=s.index(left);j=s.index(right,i);return s[i:j]
java=(home/'StoreCheck.java.inc').read_text()
ps=between(prefs,'private static final String TAG =','private static final String SYSTEM_UI_PENDING_ACTIVE')
ps+='\n'.join(method(prefs,sig) for sig in ['public String phoneBleV2HelperInstallationId(', 'public boolean commitPhoneBleV2HelperInstallationId(', 'public String phoneBleV2AndroidInstallationId(', 'public boolean commitPhoneBleV2AndroidInstallationId(', 'public String phoneBleV2EnrollmentRecord(', 'public boolean commitPhoneBleV2EnrollmentRecord(', 'public String phoneBleV2PendingEnrollmentRecord(', 'public boolean beginPhoneBleV2EnrollmentCommit(', 'public boolean completePhoneBleV2EnrollmentCommit(', 'public boolean clearPhoneBleV2PendingEnrollmentRecord(', 'public boolean clearPhoneBleV2EnrollmentRecord(', 'private String readEncryptedEnrollmentRecord('])
ts=method(store,'public boolean hasRouteAEnrollment(')+'\n'+'\n'.join(method(a,x) for x in ['private static final class EnrollmentRecords', 'private EnrollmentRecords readEnrollmentRecords(', 'private void installEnrollmentRecords(', 'private static boolean recordMatchesEnrollmentContext(', 'private void resetRoutineConnectionState(', 'private void handleRoutineProofRead(', 'private IphoneLeEnrollmentProtocolV2.RoutineSession verifyRoutineProofForRecord('])
block=between(a,'if (proof != null && enrollmentRecordPending)', 'AndroidCentralRoute.State current = state;')
for needle,s in [('/*PREFERENCES*/',ps),('/*ROUTE*/',ts),('/*PROMOTE*/',block)]:
 assert java.count(needle)==1
 java=java.replace(needle,s)
with tempfile.TemporaryDirectory() as temp:
 p=Path(temp)/'StoreCheck.java';p.write_text(java)
 subprocess.run(['javac','-J-XX:-UsePerfData','-encoding','UTF-8','-d',temp,'-sourcepath',str(src),str(p)],check=True)
 subprocess.run(['java','-XX:-UsePerfData','-cp',temp,'StoreCheck'],check=True)
