"""Read-only static check. Python 3, Android Build Tools dexdump, two original KX11 captures."""
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tarfile
import tempfile
import zipfile


def audit(dx, bluetooth, cruise):
    results = {}
    with tempfile.TemporaryDirectory() as td:
        root = Path(td)
        wanted = {'Bluetooth.apk', 'XCSettings2.apk', 'ts-dm-foundation-lib.jar', 'ecarx.adaptapi.jar'}
        with tarfile.open(bluetooth, 'r|gz') as archive:
            for entry in archive:
                name = Path(entry.name).name
                if name in wanted and entry.isfile():
                    (root / name).write_bytes(archive.extractfile(entry).read())
                    wanted.remove(name)
        with zipfile.ZipFile(cruise) as z:
            for name in ('_system_framework_ts-carplay-adapter.jar', '_system_framework_ecarx.jar', 'CarService.apk'):
                path, = [s for s in z.namelist() if s.endswith('/' + name)]
                (root / name).write_bytes(z.read(path))

        def load(name):
            nonlocal dump, methods
            file = root / name
            methods = {}
            results[name] = dict(sha256=hashlib.sha256(file.read_bytes()).hexdigest(), code=methods)
            dump = subprocess.check_output([dx, '-d', file])

        def check(off, *ordered):
            start = dump.index(('|[' + off + '] ').encode())
            body = dump[start:dump.index(b'      catches', start)]
            methods[off] = body.split(b':(', 1)[0].decode().split('] ')[-1]
            pos = 0
            for piece in ordered:
                try:
                    pos = body.index(piece.encode(), pos) + len(piece)
                except ValueError as ex:
                    raise ValueError((off, piece)) from ex

        dump, methods = None, None
        load('ecarx.adaptapi.jar')
        check('11bb84', 'IEcarxBluetoothServiceExtension;.setBluetoothAutoConnect:(Ljava/lang/String;IZ)Z')
        check('11bbe4', 'IEcarxBluetoothServiceExtension;.setBluetoothPassiveConnect:(Ljava/lang/String;ZI)Z')
        load('_system_framework_ecarx.jar')
        check('009b50', 'setBluetoothAutoConnect:', 'writeString:', 'writeInt:', 'writeInt:', 'transact:')
        check('009be4', 'setBluetoothPassiveConnect:', 'writeString:', 'writeInt:', 'writeInt:', 'transact:')
        load('_system_framework_ts-carplay-adapter.jar')
        check('143c04', 'const/4 v1, #int 0', 'xor-int/lit8 v3, v8, #int 1', 'const/4 v4, #int 1',
              '{v2, v1, v4, v3}', 'setBluetoothAutoConnect:', 'AUTO_CONNECT_PROFILE_HFP',
              'const/4 v2, #int 2', 'xor-int/lit8 v3, v8, #int 1', '{v1, v7, v2, v3}',
              'setBluetoothAutoConnect:', 'AUTO_CONNECT_PROFILE_A2DP', 'setHfpAutoRejectConnStatus:',
              'enableProfileConnect:')
        check('142c84', 'const/4 v3, #int 0', '{v1, v3, v2, v7}', 'setBluetoothAutoConnect:',
              '{v1, v3, v4, v7}', 'setBluetoothAutoConnect:')
        check('1436ac', 'checkBluetoothAddress:', 'getRemoteDevice:', '#int 100', '#int 0',
              'BluetoothHeadsetClient;.setPriority:', 'BluetoothA2dpSink;.setPriority:')
        check('142870', 'enableProfileConnect:', 'BluetoothHeadsetClient;.connect:',
              'enableProfileConnect:', 'BluetoothA2dpSink;.connect:')
        load('XCSettings2.apk')
        for off, cls in [('416964', 'BluetoothA2dpSink'), ('416f18', 'BluetoothHeadsetClient')]:
            check(off, 'setPreferred:', '#int 100', cls + ';.setPriority:', '#int 0', cls + ';.setPriority:')
        load('Bluetooth.apk')
        for off, key in [('1932ac', 'getBluetoothA2dpSrcPriorityKey'), ('1e72f0', 'getBluetoothHeadsetPriorityKey')]:
            check(off, 'BLUETOOTH_ADMIN', 'getAddress:', key, 'putInt:')
        for off in ('192c98', '1e6580'):
            check(off, 'getPriority:', 'if-nez', 'PRIORITY_OFF', 'return', 'sendMessage:')
        for off in ('1957f0', '1eb3a0'):
            check(off, 'okToConnect:', 'getPriority:', 'if-gtz', '#int -1', 'getBondState:', '#int 10')
        check('194984', 'okToConnect:', 'Incoming A2DP rejected', 'disconnectA2dpNative:',
              'okToConnect:', 'Incoming A2DP rejected', 'disconnectA2dpNative:')
        check('1eab1c', 'okToConnect:', 'Incoming AG rejected', 'disconnectNative:')
        check('1c28dc', 'clearProfilePriority:', '#int -1', 'HeadsetClientService;.setPriority:',
              'A2dpSinkService;.setPriority:')
        load('ts-dm-foundation-lib.jar')
        check('0121d0', 'isEnabled:', '#int 100', 'setPriority:', 'connect:')
        load('CarService.apk')
        check('1e048c', 'android.bluetooth.device.action.UUID', 'const/16 v5, #int 100', 'access$1000:')
        check('1e2a9c', 'setProfilePriorities:')
        check('1e3608', 'setBluetoothProfilePriorityIfUuidFound:')
        check('1e34d8', 'Handsfree_AG', 'AudioSource', 'isUuidPresent:', 'setProfilePriority:')
        check('1e9104', 'BluetoothHeadsetClient;.setPriority:', 'BluetoothA2dpSink;.setPriority:')
    return results


if __name__ == '__main__':
    print(json.dumps(audit(*sys.argv[1:]), ensure_ascii=False, indent=2))
