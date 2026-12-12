"""Audit Natro's change-of-phone contract. Python 3.10+, no real devices or user data.

python3 -B helper_swap.py /path/to/Status [Natro-Helper-71-Xcode.zip] > cases.csv
The simulated stages are observations at a protocol boundary. No radio, Swift, or iOS UI is executed.
"""
from pathlib import Path
import csv
import hashlib
import sys
import zipfile

root = Path(sys.argv[1]).resolve()
ios = root / 'ios/KX11-iPhone-ANCS-Helper-v70-personal'
android = root / 'app/src/main/java/dezz/status/widget'
java = android / 'phone/transport/v2/android/AndroidIphoneLeEnrollmentV2.java'
parts = ['HelperEnrollmentV1.swift', 'HelperPeripheralRoute.swift', 'HelperSwitchRuntimeCoordinator.swift',
         'KX11ANCSHelper/ViewController.swift', 'KX11ANCSHelper/CarControlUI.swift',
         'KX11ANCSHelper/AppDelegate.swift', 'enrollment_v1_vectors.json']
if len(sys.argv) > 2:
    release = Path(sys.argv[2])
    assert hashlib.sha256(release.read_bytes()).hexdigest() == '25e4497ea58dff864b906bd748c0d76ec2b12f08ef3e92db4e3e0f84f312dc5a'
    with zipfile.ZipFile(release) as z:
        for path in parts:
            assert z.read(path) == (ios / path).read_bytes(), path
    print('Compared six Swift files and shared vectors against Helper 71 archive.', file=sys.stderr)

def order(text, *tokens):
    i = 0
    for t in tokens:
        i = text.index(t, i) + len(t)

proto, route, coord, ui, tabs, app = [(ios / n).read_text() for n in parts[:-1]]
a = java.read_text()
for v in range(52, 71):
    old, = (root / 'ios').glob(f'KX11-iPhone-ANCS-Helper-v{v}*')
    assert (old / parts[0]).read_text() == proto
    if v >= 53:
        assert 'selectedIndex = 0' in (old / parts[4]).read_text()
assert proto.count('kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly') == 2
assert 'kSecAttrSynchronizable' not in proto
order(proto, 'func loadOrCreateInstallationID', 'return existing', 'guard status == errSecItemNotFound',
      'var candidate = UUID()', 'kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly',
      'legacyDefaults.removeObject', 'return candidate')
order(route, 'loadOrCreateInstallationID', 'loadState()', 'installationIdentityCouldNotBePersisted')
order(tabs, '_ = settingsController.view', 'navigationController(for: dashboardController)',
      'navigationController(for: settingsController)', 'selectedIndex = 0')
assert '_ = rootViewController.view' in app
order(ui, 'runtime.start()', 'startEnrollmentButton.setTitle', 'sasLabel, startEnrollmentButton',
      'private func startEnrollment()', 'UIApplication.shared.applicationState == .active',
      'switchRuntime?.beginEnrollment()', 'private func applicationDidEnterBackground()',
      'switchRuntime?.cancelEnrollment()', 'clearEnrollmentPresentation()', 'case .sasReady',
      'sasLabel.text = code', 'startEnrollmentButton.isHidden = snapshot.phase != .active')
order(coord, 'public func beginEnrollment()', 'self.started', 'self.runtimeFailure == nil',
      'self.policy.state.phase == .active', 'self.policy.state.activeRole == .helperPeripheralAndroidCentral',
      'self.routes.beginRouteAEnrollment')
order(route, 'public func beginEnrollment(', 'self.acceptingIngress', 'self.controlSubscriberID == nil',
      'self.enrollmentSession == nil', 'self.routineSession == nil', 'self.preauthenticatedCentral == nil',
      'self.pendingEnrollmentBinding == nil', 'self.enrollmentSession = EnrollmentSession(',
      'current.onEvent(.expired)', 'self.clearEnrollmentSession()')
ad = route[route.index('private func startUUIDOnlyAdvertisement'):route.index('private func bindRestoredService')]
assert 'enrollmentSession' not in ad
assert 'CBAdvertisementDataServiceUUIDsKey: [HelperPeripheralRoute.serviceUUID]' in ad
assert 'case .unauthorized:' in route
order(route, 'private func handleEnrollmentWrite', 'guard var session = enrollmentSession',
      'Self.monotonicNow() < session.deadlineUptimeNanoseconds', '.requestNotSupported',
      'private func handleEnrollmentHello', 'if let existing = session.exchange',
      'session.centralID == centralID', 'existing.hello == hello', '.requestNotSupported',
      'data: existing.response', 'session.exchange = exchange', 'data: exchange.response',
      'session.onEvent(.sasReady', 'pending.centralID == request.central.identifier',
      'Self.monotonicNow() < pending.deadlineUptimeNanoseconds')
order(a, 'exactSelectedClassicHfpActive(', 'beginScan()', 'setServiceUuid(', 'this.candidates.size() > 1',
      'MULTIPLE_CANDIDATES', 'generateEphemeralKeyPair(this.random)', 'randomNonce(this.random)',
      'Helper rejected an authenticated enrollment frame', 'reading Helper ephemeral response',
      'Helper C4 response unavailable', 'establishSession(bArr)', 'WAITING_FOR_SAS_CONFIRMATION',
      'this.encryptedHVerified', 'stageAndSendFinalCommit();', 'existing binding belongs to a different',
      'beginPhoneBleV2EnrollmentCommit(')
assert 'sessionSeconds: TimeInterval = 60' in proto and 'SESSION_TIMEOUT_MS = 60000' in a
assert 'CANDIDATE_SETTLE_MS = 2000' in a and 'requiredATTMTU = 103' in proto
print('Source ordering checked. Same HelperEnrollmentV1.swift in v52 through v70.', file=sys.stderr)

class Window:
    """One Helper on the new phone. Times in seconds, one explicitly scheduled opening."""
    def __init__(self):
        self.until = None
        self.exchange = None

    def begin(self, t, *, control=False, in_progress=False, pending=False):
        if control or in_progress or pending or self.until is not None and t < self.until:
            return False
        self.until = t + 60
        self.exchange = None
        return True

    def cancel(self):
        self.until = self.exchange = None

    def request(self, start, hello, read, *, hfp=True, ads=((0, 'new'),),
                mtu=103, old_active=False, nonce='first', read_ok=True):
        # Ad times relative to Android start. ads are F201 results *seen by Android*.
        if not hfp:
            return 'HFP_REQUIRED'
        if not ads or ads[0][0] >= 60:
            return 'NO_CANDIDATE'
        if len({peer for dt, peer in ads if dt < min(ads[0][0] + 2, 60)}) > 1:
            return 'MULTIPLE_CANDIDATES'
        if start + 60 <= hello or ads[0][0] + 2 >= 60:
            return 'ANDROID_TIMEOUT'
        assert hello >= start + ads[0][0] + 2 and read >= hello
        if mtu < 103:
            return 'MTU_TOO_SMALL'
        if ads[0][1] == 'old':
            # Old phone advertises F201 but has no open manual enrollment window.
            return 'OLD_HELPER_NO_WINDOW'
        if self.until is None or not self.until - 60 <= hello < self.until:
            return 'NO_OPEN_WINDOW'
        if self.exchange is not None and nonce != self.exchange:
            return 'OLD_WINDOW_NEW_HELLO'
        self.exchange = nonce
        if not read_ok or read >= min(self.until, start + 60):
            return 'HELPER_SAS_ONLY_EVENT'
        # Assume both confirmations, valid encrypted proof H and system bond after this step.
        if old_active:
            return 'BOTH_SAS_OLD_BINDING_BLOCKS_COMMIT'
        return 'BOTH_SAS_REACH_COMMIT'

out = csv.writer(sys.stdout, lineterminator='\n')
out.writerow(['scenario','modeled_outcome'])
count = 0

def check(label, actual, expected):
    global count
    assert actual == expected, label
    out.writerow([label, actual])
    count += 1

def opened(t=0):
    w = Window()
    assert w.begin(t)
    return w

check('only_dashboard_open', Window().request(0, 3, 4), 'NO_OPEN_WINDOW')
check('helper_opened_too_late', opened(5).request(0, 3, 4), 'NO_OPEN_WINDOW')
check('helper_armed_before_hello', opened(1).request(0, 3, 4), 'BOTH_SAS_REACH_COMMIT')
check('missing_selected_hfp', opened().request(0, 3, 4, hfp=False), 'HFP_REQUIRED')
check('no_visible_f201', opened().request(0, 3, 4, ads=()), 'NO_CANDIDATE')
check('old_and_new_visible', opened().request(0, 3, 4, ads=((0,'old'),(1,'new'))), 'MULTIPLE_CANDIDATES')
check('old_visible_first_new_after_cutoff', opened().request(0, 3, 4, ads=((0,'old'),(2.5,'new'))), 'OLD_HELPER_NO_WINDOW')
check('insufficient_mtu', opened().request(0, 3, 4, mtu=102), 'MTU_TOO_SMALL')
check('helper_expires_before_hello', opened().request(57, 60, 61), 'NO_OPEN_WINDOW')
check('helper_expires_before_read', opened().request(56, 59, 60), 'HELPER_SAS_ONLY_EVENT')
check('android_timeout_before_hello', opened(55).request(0, 61, 62, ads=((59,'new'),)), 'ANDROID_TIMEOUT')
check('helper_reply_lost', opened().request(0, 3, 4, read_ok=False), 'HELPER_SAS_ONLY_EVENT')
for flag in ('control','pending','in_progress'):
    check('start_blocked_'+flag, Window().begin(0, **{flag:True}), False)
w = opened()
w.cancel()
check('helper_background_before_hello', w.request(0, 3, 4), 'NO_OPEN_WINDOW')
# Consecutive attempts. No Android-to-iOS enrollment cancel assumed after local failure.
w = opened()
check('migration_1_old_record', w.request(1, 4, 5, old_active=True), 'BOTH_SAS_OLD_BINDING_BLOCKS_COMMIT')
check('migration_2_android_only_retry', w.request(22, 25, 26, nonce='second'), 'OLD_WINDOW_NEW_HELLO')
w.cancel()
assert w.begin(30)
check('migration_3_fresh_both_eligible', w.request(31, 34, 35, nonce='third'), 'BOTH_SAS_REACH_COMMIT')
print(f'{count} synthetic scenarios checked. No iOS execution.', file=sys.stderr)
