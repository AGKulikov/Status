"""Offline JVM and Pie replay. Run with repository root, pinned system/bt and fresh output directory."""
import hashlib, subprocess, sys, tempfile
from pathlib import Path
here=Path(__file__).resolve().parent
prior=here.parent/'variants1000'
src,pie,out=map(lambda s:Path(s).resolve(),sys.argv[1:])
out.mkdir(parents=True,exist_ok=True)

def checked(path,h):
    assert hashlib.sha256(path.read_bytes()).hexdigest()==h,path
    return path.read_text()

def edit(s,a,b):
    if s.count(a)!=1: raise ValueError(a)
    return s.replace(a,b)

with tempfile.TemporaryDirectory() as tmp:
    temp=Path(tmp)
    # This project-owned extractor verifies hashes of the AOSP files before compiling.
    native=edit((here/'pie_control.py').read_text(),
                '    src.write_text(cpp)',"    src.write_text(cpp.split('int main(){')[0]+Path(sys.argv[2]).read_text())")
    native=edit(native,'subprocess.run([str(exe)],check=True)','subprocess.run([str(exe),*sys.argv[3:]],check=True)')
    (temp/'native.py').write_text(native)
    for name in ['registry','ceiling','sweep','pie_control']:
        with (out/(name+'.tsv' if name=='pie_control' else name+'.csv')).open('w') as f:
            cmd=([here/'pie_control.py',pie] if name=='pie_control'
                 else [temp/'native.py',pie,here/'registry.cpp',('all_old' if name=='ceiling' else name)])
            subprocess.run([sys.executable,'-B',*cmd],stdout=f,check=True)
    lib=checked(prior/'Lab.java.inc','cf632a182e58a8ce7379f3cdb7b01ac1846313c0b926697f1525ce6e5600bac4')
    lib=lib[:lib.index(' static void run(String suite,')]+(here/'OwnerRun.java.inc').read_text()
    lib=edit(lib,'    Case c;String arm;', '    long offset; Case c;String arm;')
    lib=edit(lib,'Handler.reset();SystemClock.now=ORIGIN+START-', 'Handler.reset();SystemClock.now=ORIGIN+START+offset-')
    lib=edit(lib,'check(firstOpen==0||Set.of(', 'check(firstOpen==offset||Set.of(')
    build=checked(prior/'run.py','79dc12e68b8a74bc46c3c3cc4bc3667e2e5d92b60df9d95c02b31c6ed035c746')
    build=build[:build.index('subprocess.run([sys.executable,str(home/"check.py")')]
    (temp/'Lab.java.inc').write_text(lib)
    (temp/'build.py').write_text(build)
    subprocess.run([sys.executable,'-B',temp/'build.py',src,out],check=True)
subprocess.run([sys.executable,'-B',here/'check.py',out],check=True)
