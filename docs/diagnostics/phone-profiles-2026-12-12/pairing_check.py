"""Read-only checks on the two August archives listed in evidence.json (Android build-tools 36)."""
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tarfile
import tempfile
import zipfile

from check import body, require

tools, bluetooth, cruise = map(Path, sys.argv[1:])
sha = json.loads(Path(__file__).with_name('evidence.json').read_text())['sha256']
sha['framework-res.apk'] = 'b2b6f89154eefa73179e8d3e1e58ee8958f47b58eaf088f698bd6d0354c8f89c'
sha['nForeBluetooth.properties'] = '6d36296125b206d603860a0afeba5a6dcee74b5f4a7db84faa8b8c3083160f32'
wanted = {'nForeBluetooth.properties', 'framework-res.apk', 'Bluetooth.apk', 'ts-dm-foundation-lib.jar', 'ecarx.adaptapi.jar'}
with tempfile.TemporaryDirectory() as tmp:
    root = Path(tmp)

    def store(name, data):
        require(hashlib.sha256(data).hexdigest() == sha[name], name)
        (root / name).write_bytes(data)

    def dex(name):
        return subprocess.check_output([tools / 'dexdump', '-d', root / name])

    with tarfile.open(bluetooth, 'r|gz') as archive:
        for entry in archive:
            name = Path(entry.name).name
            if name in wanted and entry.isfile():
                require(entry.size < 50000000, name)
                store(name, archive.extractfile(entry).read())
                wanted.remove(name)
    require(not wanted, 'incomplete archive')
    with zipfile.ZipFile(cruise) as z:
        member, = [name for name in z.namelist() if name.endswith('/ts-dm-service.apk')]
        store('ts-dm-service.apk', z.read(member))

    platform = subprocess.check_output([tools / 'aapt', 'dump', 'xmltree',
                                       root / 'framework-res.apk', 'AndroidManifest.xml'])
    app = Path('app/src/main/AndroidManifest.xml').read_bytes()
    admin = b'android.permission.BLUETOOTH_ADMIN'
    privileged = b'android.permission.BLUETOOTH_PRIVILEGED'
    require(admin in app and privileged not in app, 'Natro manifest')
    for perm, level in [(admin, b'0x0'), (privileged, b'0x12')]:
        element = platform.split(b'="' + perm + b'"', 1)[1].split(b'E: permission', 1)[0]
        require(b'android:protectionLevel(0x01010009)=(type 0x11)' + level + b'\n' in element, perm)

    bt = dex('Bluetooth.apk')
    adapter = 'com.android.bluetooth.btservice.AdapterService.'
    for method in ('startDiscovery', 'createBond', 'cancelBondProcess', 'removeBond',
                   'setPairingConfirmation'):
        perm = privileged if method == 'setPairingConfirmation' else admin
        code = body(bt, adapter + method)
        require(perm in code and b'enforceCallingOrSelfPermission' in code, method)
    bond = body(bt, adapter + 'createBond')
    order = [b'.getBondState:', b'#int 10 ', b'return v1', b'.isBondingNative:()Z',
             b'now is in bonding', b'return v1', b'.cancelDiscoveryNative:', b'.sendMessage:']
    pos = 0
    for part in order:
        pos = bond.index(part, pos) + len(part)
    settings = (root / 'nForeBluetooth.properties').read_bytes()
    require(b'MaxBondedDevice' not in settings and b'AutoAcceptPairEnable' not in settings, 'nFore')
    config = body(bt, adapter + 'loadProperties')
    require(b'const/16 v5, #int 20' in config and b'mMaxBondedDevice:I' in config, 'pair limit')
    display = body(bt, 'com.android.bluetooth.btservice.BondStateMachine.sendDisplayPinIntent')
    pos = 0
    for part in (b'getBondedDevices:', b'mMaxBondedDevice:I', b'if-lt ', b'setPairingConfirmation:',
                 b'return-void', b'android.bluetooth.device.action.PAIRING_REQUEST', b'sendOrderedBroadcast:'):
        pos = display.index(part, pos) + len(part)
    print('KX11 permission checks, busy branch and pairing request markers verified')

    api = dex('ecarx.adaptapi.jar')
    for name, target in [('startBtDiscovery', 'startDiscovery'), ('cancelBtDiscovery', 'cancelDiscovery'),
                         ('reqBtPairedDevices', 'getBondedInfoList'), ('reqBtPair', 'requestConnect'),
                         ('reqBtUnpair', 'requestUnboundPair')]:
        code = body(api, 'com.ecarx.xui.adaptapi.device.ext.BtExtension.' + name)
        require(b'PSDBluetoothManager;.' + target.encode() + b':' in code, name)
    dm = dex('ts-dm-service.apk')
    for method in ('getDeviceList', 'getOnlineDeviceList', 'deleteDevice'):
        perm = b'CHANGE_DM_STATE' if method == 'deleteDevice' else b'ACCESS_DM_STATE'
        require(b'car.permission.' + perm in body(dm, 'com.ts.dm.service.d.' + method), method)
    for offset, terms in [('059bc4', ['setDelete', 'getDeviceUuid']), ('05ab10', ['disconnectProjection']),
                          ('05c104', ['isDeleted', 'isDeviceInProjection', 'isPaired']),
                          ('05c210', ['getMacAddress', 'removeBond']), ('05df50', ['removeBond'])]:
        start = dm.index(b'|[' + offset.encode() + b']')
        code = dm[start:dm.index(b'      catches', start)]
        require(all(term.encode() in code for term in terms), offset)
    manager = body(dex('ts-dm-foundation-lib.jar'), 'com.ts.car.dm.fsdk.bluetooth.BluetoothManager.removeBond')
    require(b'BluetoothDevice;.removeBond:()Z' in manager, 'foundation removal')
    print('ECARX, Device Manager and foundation method markers verified. No live calls.')
