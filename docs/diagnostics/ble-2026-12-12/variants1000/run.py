#!/usr/bin/env python3
"""Build a standalone test runner in a temporary directory, using the checked Natro tree."""
import ast,hashlib,sys,subprocess,tempfile
from pathlib import Path
home=Path(__file__).resolve().parent
src=Path(sys.argv[1]).resolve()
files=src/'tools/tests'
java=src/'app/src/main/java'
phone=java/'dezz/status/widget/phone'
v2=phone/'transport/v2'
transport=v2/'android/AndroidCentralTransportV2.java'
def digest(path): return hashlib.sha256(path.read_bytes()).hexdigest()
if digest(transport)!='3936a39648b82e06b4a158c8fbe1bc4d2797783d4d818a5922a2ebf06b8fec76':
    raise ValueError('This test needs Natro fix/ancs-package-update-133 at 60bf7fc. See README.md.')
out=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else home/'results'
out.mkdir(parents=True,exist_ok=True)
def getvar(path,name):
    tree=ast.parse(path.read_text())
    for node in ast.walk(tree):
        if isinstance(node,ast.Assign) and getattr(node.targets[0],'id',None)==name:
            return ast.literal_eval(node.value)
    raise ValueError(name)
def method(s,sig):
    i=s.index(sig);j=s.index('{',i);n=1
    while n:
        j+=1;n+=(s[j]=='{')-(s[j]=='}')
    return s[i:j+1]
def write(path,s):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(s)
def rep(s,old,new):
    assert s.count(old)==1,old
    return s.replace(old,new)
with tempfile.TemporaryDirectory() as d:
    p=Path(d)
    # The per-epoch ceiling is only lifted for external policy ports. Base arm stays at 6.
    route=v2/'AndroidCentralRoute.java'
    test_route=rep(route.read_text(),'state.consecutiveFailures >= MAX_ATTEMPTS_PER_EPOCH',
                   'state.consecutiveFailures >= labBudget')
    test_route=test_route.rstrip()[:-1]+'public static int labBudget=MAX_ATTEMPTS_PER_EPOCH;}'
    write(p/'AndroidCentralRoute.java',test_route)
    gate=(phone/'AncsReadinessGateV2.java').read_text().replace('final class AncsReadinessGateV2','public final class AncsReadinessGateV2')
    gate=gate.replace('    boolean onRouteLifecycle(', '    public boolean onRouteLifecycle(').replace('    boolean onCoordinatorActive(', '    public boolean onCoordinatorActive(')
    write(p/'AncsReadinessGateV2.java',gate)
    write(p/'androidx/annotation/Nullable.java','package androidx.annotation; public @interface Nullable {}')
    f=files/'test_ancs_attempt_recovery.py'
    raw=f.read_text()
    fixture=raw.split("harness = r'''")[1].split(' static void earlyRegisteredScanUsesExistingRetryTimer')[0]
    chunks=getvar(f,'signatures')
    original=transport.read_text()
    if 'private void cancelQuarantinedRegistrationProbe(' in original:
        chunks.append('private void cancelQuarantinedRegistrationProbe(')
    methods='\n'.join(method(original,x) for x in chunks)
    methods=methods.replace('private void ','final void ')  # expose to test subclass
    methods=rep(methods, "token, enabled, presenceMs));","token, enabled, presencePlan(presenceMs)));")
    methods+=" long presencePlan(long original){return original;} "
    # Modify only the extracted lab adapter. Production files and stock arm stay unchanged.
    methods+=" boolean alternate(){return false;} "
    methods=rep(methods, "        if (status == 133) {", """
        if (status==133 && alternate() && current.phase==AndroidCentralRoute.Phase.CONNECTING
                    && newState==BluetoothProfile.STATE_DISCONNECTED) {
            apply(AndroidCentralRoute.linkLost(current, owner.ownerToken, "comparison policy 133"));
            return;
        }
        if (status == 133) {""")
    methods+=method(original,'private long jitterRetryDelay(').replace('private long','final long')
    methods+=' static final int RETRY_JITTER_PERCENT=20;java.util.Random enrollmentRandom=new java.util.Random(1);'
    fixture=rep(fixture,'  METHODS','  \n'+methods)
    fixture+=method(raw,'static IphoneTransportStartRequest enrolledRequest(')+'\n'+method(raw,'static IphoneLeEnrollmentRecordV2 enrolledRecord(')+'\n'
    fixture+=(home/'Lab.java.inc').read_text()+'\n}'
    write(p/'AncsAttemptReplay.java',fixture)
    startup=files/'test_ancs_startup.py'
    sources=getvar(startup,'sources')
    for name,s in sources.items():
        if name.endswith('StartupReplay.java'):continue
        if name.endswith('SystemClock.java'):
            s=s.replace('public static long now=448346L;', 'public static long now;public static long elapsedRealtimeNanos(){return now*1_000_000L;}')
        write(p/name,s)
    write(p/'android/os/Handler.java',getvar(files/'test_311_recovery.py','HANDLER'))
    write(p/'android/os/Looper.java','package android.os; public class Looper {}')
    subprocess.run(['javac','-encoding','UTF-8','-d',str(p),'-sourcepath',str(java),*[str(x) for x in p.rglob('*.java')],
        *[str(phone/x) for x in ('AncsStartupTrace.java','AncsStartupDiagnostics.java')]],check=True)
    with (out/"runs.csv").open("w") as log:
        subprocess.run(["java","-Xmx768m","-cp",str(p),"dezz.status.widget.phone.transport.v2.android.AncsAttemptReplay",str(out),*sys.argv[3:]],stdout=log,check=True)
    touched=[phone/'PackageReplaceBleRecoveryGate.java',v2/'AndroidCentralRoute.java',transport,phone/'AncsReadinessGateV2.java',phone/'AncsProtocol.java',
        v2/'AncsConnectionAttemptV2.java',v2/'EnrolledConnectionRecoveryV2.java',v2/'android/ProcessGattRegistrationGateV2.java',startup,f,files/'test_311_recovery.py']
    write(out/'source-sha256.txt',''.join(digest(x)+'  '+str(x.relative_to(src))+'\n' for x in touched))
subprocess.run([sys.executable,str(home/"check.py"),str(out)],check=True)
