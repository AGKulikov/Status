"""Portable enrollment audit, no radios. Run with the Status tree and optional original Helper 71 Xcode ZIP.
Rows are deterministic state-model examples, not iOS executions or recovery rates.
"""
from pathlib import Path
import csv,sys,hashlib,subprocess,tempfile,zipfile
from dataclasses import dataclass
repo=Path(sys.argv[1]).resolve()
ios=repo/'ios/KX11-iPhone-ANCS-Helper-v70-personal'
java=repo/'app/src/main/java/dezz/status/widget/phone/transport/v2/android'
release='25e4497ea58dff864b906bd748c0d76ec2b12f08ef3e92db4e3e0f84f312dc5a'
files=['HelperEnrollmentV1.swift','HelperPeripheralRoute.swift','KX11ANCSHelper/ViewController.swift',
       'HelperBleRuntimeCoordinator.swift','HelperSwitchRuntimeCoordinator.swift','enrollment_v1_vectors.json']
if len(sys.argv)>2:
    path=Path(sys.argv[2])
    assert hashlib.sha256(path.read_bytes()).hexdigest()==release
    with zipfile.ZipFile(path) as z, tempfile.TemporaryDirectory(dir=Path(__file__).parent) as tmp:
        for f in files:
            assert z.read(f)==(ios/f).read_bytes(),f
            z.extract(f,tmp)
        z.extract('verify_enrollment_v1.py',tmp)
        subprocess.run([sys.executable,'-B','verify_enrollment_v1.py'],cwd=tmp,check=True)
    print('Release archive and enrollment sources matched.')
else:
    subprocess.run([sys.executable,'-B','verify_enrollment_v1.py'],cwd=ios,check=True)

def ordered(s,*tokens):
    i=0
    for t in tokens:
        i=s.index(t,i)+len(t)
r=(ios/files[1]).read_text()
ui=(ios/files[2]).read_text()
p=(ios/files[0]).read_text()
a=(java/'AndroidIphoneLeEnrollmentV2.java').read_text()
b=(java/'AndroidCentralTransportV2.java').read_text()
ordered(r,'private func handleEnrollmentHello','if let existing = session.exchange','session.centralID == centralID','existing.hello == hello','requestNotSupported','session.onEvent(.sasReady')
ordered(r,'private func completeEnrollmentPreauthenticationIfReady','session.localSASConfirmed','let acceptedConfirm','private func handleEnrollmentCommit','preauthenticated.didReadEncryptedH','enrollmentStore.stagePending','pendingPromotionEvent = session.onEvent','session.onEvent(.commitStaged)')
ordered(r,'private func clearEnrollmentSession','pendingPromotionEvent = nil','private func startOnQueue','clearEnrollmentSession()')
ordered(r,'case .pending(let transactionID):','enrollmentStore.promotePending','pendingPromotionEvent?(.completed)','request.value = peerProof')
ordered(r,'public func beginEnrollment','self.controlSubscriberID == nil','self.pendingEnrollmentBinding == nil','current.onEvent(.expired)')
ordered(r,'private func handleRoutineHello','guard enrollmentSession == nil','if let pending = pendingEnrollmentBinding','else if let active = enrollmentBinding')
ordered(ui,'runtime.start()','refreshBindingState()','applicationDidEnterBackground()', 'switchRuntime?.cancelEnrollment()', 'case .commitStaged:', 'refreshBindingState()', 'case .completed:', 'refreshBindingState()')
assert ui.count('refreshBindingState()')==5 # definition plus 4 callers
assert 'sessionSeconds: TimeInterval = 60' in p and 'SESSION_TIMEOUT_MS = 60000' in a
assert 'let next = State(active: pending.binding, pending: nil)' in p
ordered(a,'beginPhoneBleV2EnrollmentCommit','this.commitMayHaveReachedHelper = true','startPendingRoutinePromotion()','private void finishPendingRoutineH','completePhoneBleV2EnrollmentCommit')
ordered(b,'verifyRoutineProofForRecord(value, pendingEnrollmentRecord)','verifyRoutineProofForRecord(value, activeEnrollmentRecord)','if (proof != null && enrollmentRecordPending)','completePhoneBleV2EnrollmentCommit','clearStalePendingAfterActiveProof','clearPhoneBleV2PendingEnrollmentRecord()')
print('Source ordering and notification paths checked.')
# Same installations and radio identity throughout, accessible Keychain, successful writes.
# After restarts, the model permits standard authenticated routine/H only when the two
# sides still have the same credential. No actual keys are read or created here.
@dataclass
class Store:
    active:str
    pending:str=''
    @property
    def state(self):
        return 'pending' if self.pending else ('active' if self.active else 'none')
    def promote(self):
        assert self.pending
        self.active,self.pending=self.pending,''
    @property
    def detail(self):
        return (self.active or '-')+'/'+(self.pending or '-')
def restore(iphone,android):
    material=iphone.pending or iphone.active
    if not material or material not in (android.pending,android.active):
        return 'repeat_enrollment'
    if iphone.pending:iphone.promote()
    if android.pending and android.pending==material:android.promote()
    else:android.pending=''
    return 'old_binding' if material=='old' else 'new_binding'
states=['opened','SAS_on_both','C4_ack_and_H','android_staged','iOS_staged','commit_ack','routine_ack','iOS_promoted','android_promoted']
out=[]
for old in ('','old'):
    for idx,at in enumerate(states):
        phone=Store(old)
        android=Store(old)
        # Inject a full app restart at each cut. No in-memory continuation survives.
        if idx>=3:android.pending='new'
        if idx>=4:phone.pending='new'
        if idx>=7:phone.promote()
        if idx>=8:android.promote()
        left,right=phone.detail,android.detail
        display=phone.state # Helper reads initial status before any BLE recovery
        status=restore(phone,android)
        assert status==('new_binding' if idx>=4 else ('old_binding' if old else 'repeat_enrollment'))
        if idx>=4:assert phone.active==android.active=='new'
        stale=display!=phone.state
        assert stale==(4<=idx<7)
        out.append(['replacement' if old else 'first',at,left,right,status,display,phone.state,int(stale)])
with Path(__file__).with_name('registration_ios.csv').open('w',newline='') as f:
    w=csv.writer(f,lineterminator="\n")
    w.writerow(['binding','cut_after','ios_active/pending','android_active/pending','model_after_restart','initial_ui','actual_ios','ui_stale_if_no_refresh'])
    w.writerows(out)
print(len(out),'restart cuts. UI stale scenarios:',sum(row[-1] for row in out))
print('Model assumes the same selected phone, accessible storage, timely reconnect and successful routine authentication whenever keys agree.')
