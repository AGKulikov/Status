"""Run unmodified Android Pie GATT functions with a simulated lower link boundary."""
from pathlib import Path
import subprocess
import sys
import tempfile
here = Path(__file__).resolve().parent
sys.path.insert(0,str(here.parent/'address'/'native'))
from run import read, REV
def source(name, lo, hi):
    return '\n'.join(read(sys.argv[1], 'stack/gatt/'+name).splitlines()[lo-1:hi])
with tempfile.TemporaryDirectory() as tmp:
    path=Path(tmp)
    (path/'gatt.inc').write_text('\n'.join([
        source('gatt_int.h',35,36), source('gatt_int.h',228,232),
        source('gatt_main.cc',194,210), source('gatt_main.cc',349,394), source('gatt_api.cc',1103,1130),
        source('gatt_api.cc',1271,1284)])+'\n')
    subprocess.run(['g++','-std=c++17','-Wall','-Wextra','-Werror','-I',tmp,
                    str(here/'link.cpp'),'-o',str(path/'link')],check=True)
    print('system/bt',REV,flush=True)
    subprocess.run([str(path/'link')],check=True)
